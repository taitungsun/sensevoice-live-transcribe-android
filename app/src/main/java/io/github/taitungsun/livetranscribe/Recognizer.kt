package io.github.taitungsun.livetranscribe

import android.content.res.AssetManager
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

const val RATE = 16000
const val WINDOW = 512   // Silero VAD frame

/** Sound -> voice detection -> SenseVoice, on its own thread. Same steps as engine.py in the PC version. */
class Recognizer(
    private val assets: AssetManager?,   // null: [silero] is a file on disk (tests)
    private val silero: String,
    private val model: String,           // files on disk
    private val tokens: String,
    private val fixer: () -> TextFix,
    private val audio: LinkedBlockingQueue<FloatArray>,
    private val minPartialMs: Int,
    private val maxSegment: Int = 12 * RATE,   // a speaker who never pauses is cut at this length
    private val tail: Int = 3 * RATE,          // ... at the quietest point of this last part
    private val listener: Listener,
) {
    interface Listener {
        fun ready()
        fun failed(error: Throwable)
        fun text(text: String, isFinal: Boolean)
        fun closed()   // after stop(): the model is out of memory
    }

    private lateinit var rec: OfflineRecognizer
    private lateinit var vad: Vad
    private lateinit var fix: TextFix
    private var slow = false   // long sentences would make the captions lag

    fun start() {
        thread(name = "recognizer") {
            try {
                load()
                decode(FloatArray(RATE), RATE)   // warm up
            } catch (e: Throwable) {
                listener.failed(e)
                return@thread
            }
            listener.ready()
            work()
            // Only here, on the thread that uses them: freeing them during a decode would crash the app.
            vad.release()
            rec.release()
            listener.closed()
        }
    }

    /** Finishes the sound already waiting, then frees the model. */
    fun stop() = audio.put(QUIT)

    private fun load() {
        // The native code ends the whole app when a file is missing, so look first.
        for (f in listOf(model, tokens)) File(f).inputStream().close()
        assets?.open(silero)?.close()
        fix = fixer()
        vad = Vad(assets, VadModelConfig().apply {
            sileroVadModelConfig = SileroVadModelConfig(silero, 0.4f, 0.5f, 0.2f, WINDOW, 60f)
            sampleRate = RATE
        })
        rec = OfflineRecognizer(null, OfflineRecognizerConfig().apply {
            featConfig = FeatureConfig(RATE, 80, 0f)
            modelConfig = OfflineModelConfig().apply {
                senseVoice = OfflineSenseVoiceModelConfig().apply {
                    this.model = this@Recognizer.model
                    language = "zh"
                    useInverseTextNormalization = true
                }
                this.tokens = this@Recognizer.tokens
                numThreads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
            }
        })
    }

    private fun decode(samples: FloatArray, size: Int): String {
        val s = rec.createStream()
        try {
            val t = System.nanoTime()
            s.acceptWaveform(samples.copyOf(size), RATE)
            rec.decode(s)
            // Speed only; what was said is never logged.
            val ms = (System.nanoTime() - t) / 1_000_000
            if (size > 2 * RATE) slow = ms * RATE / 1000 > size * 0.15
            Log.d("LiveTranscribe", "%.1f s of sound in %d ms, %d ms waiting".format(
                size / RATE.toFloat(), ms, audio.size * WINDOW * 1000 / RATE))
            return fix.clean(rec.getResult(s).text)
        } finally {
            s.release()
        }
    }

    private fun work() {
        val buf = FloatArray(maxSegment + WINDOW)
        var size = 0
        var speaking = false
        var nextPartial = 0

        fun final(n: Int) = listener.text(decode(buf, n), true)
        fun drop(n: Int) {
            System.arraycopy(buf, n, buf, 0, size - n)
            size -= n
        }

        while (true) {
            val frame = audio.take()
            if (frame === QUIT) return
            if (frame === END) {
                if (speaking) final(size)
                vad.reset()
                size = 0
                speaking = false
                continue
            }
            vad.acceptWaveform(frame)
            frame.copyInto(buf, size)
            size += WINDOW
            val now = vad.isSpeechDetected()
            while (!vad.empty()) vad.pop()
            if (now) {
                if (!speaking) {
                    speaking = true
                    nextPartial = 0
                }
                if (size >= if (slow) minOf(maxSegment, SLOW_SEGMENT) else maxSegment) {
                    val cut = quietPoint(buf, size)
                    final(cut)
                    drop(cut)
                    nextPartial = 0
                }
            } else if (speaking) {
                final(size)
                speaking = false
                size = 0
            } else if (size > PRE_ROLL) {
                drop(size - PRE_ROLL)
            }
            // Preview while the person is still talking; skipped when the device is behind.
            if (speaking && size >= nextPartial && audio.size < 10) {
                val t = System.nanoTime()
                val text = decode(buf, size)
                val tookMs = (System.nanoTime() - t) / 1_000_000
                if (text.isNotEmpty()) listener.text(text.trimEnd('。'), false)   // not finished yet
                nextPartial = size + (maxOf(minPartialMs.toLong(), 2 * tookMs) * RATE / 1000).toInt()
            }
        }
    }

    /** Middle of the quietest 0.2 s, long enough not to mistake a gap inside a word for a pause. */
    private fun quietPoint(buf: FloatArray, size: Int): Int {
        val step = RATE / 20
        val span = 4 * step
        return (size - tail..size - span step step).minByOrNull { i ->
            var sum = 0f
            for (k in i until i + span) sum += buf[k] * buf[k]
            sum
        }!! + span / 2
    }

    companion object {
        private const val SLOW_SEGMENT = 8 * RATE
        val END = FloatArray(0)                       // finish the sentence in progress
        private val QUIT = FloatArray(0)
        private const val PRE_ROLL = RATE * 6 / 10   // keep the start of the first word
    }
}
