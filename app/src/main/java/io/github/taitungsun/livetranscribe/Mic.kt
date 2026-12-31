package io.github.taitungsun.livetranscribe

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import java.util.concurrent.BlockingQueue
import kotlin.concurrent.thread
import kotlin.math.abs

/** Keeps the microphone running while wanted; reconnects if it is unplugged. Nothing is stored. */
class Mic(context: Context, private val out: BlockingQueue<FloatArray>, private val onState: (Boolean) -> Unit) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val lock = Object()
    private var wanted = false
    private var reopen = false

    @Volatile var level = 0f
        private set

    /** Key of the chosen microphone; null = automatic. */
    var choice: String? = null
        set(value) {
            field = value
            devicesChanged()
        }

    init {
        thread(name = "mic", isDaemon = true) { loop() }
    }

    fun start() = signal { wanted = true }
    fun stop() = signal { wanted = false }
    fun devicesChanged() = signal { reopen = true }

    private fun signal(change: () -> Unit) = synchronized(lock) {
        change()
        lock.notifyAll()
    }

    fun devices(): List<AudioDeviceInfo> =
        manager.getDevices(AudioManager.GET_DEVICES_INPUTS).filter { it.type in NAMES }.distinctBy(::key)

    /** A plugged-in microphone is there for a reason, so automatic prefers it. */
    private fun pick(): AudioDeviceInfo? {
        val all = devices()
        return all.firstOrNull { key(it) == choice } ?: all.firstOrNull { it.type != AudioDeviceInfo.TYPE_BUILTIN_MIC }
    }

    @SuppressLint("MissingPermission")   // the screen asks before start(); a refusal lands in catch
    private fun open(): AudioRecord {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(min, RATE * 2))
        try {
            pick()?.let { r.preferredDevice = it }
            r.startRecording()
            check(r.recordingState == AudioRecord.RECORDSTATE_RECORDING)
        } catch (e: Exception) {
            r.release()
            throw e
        }
        return r
    }

    private fun loop() {
        var rec: AudioRecord? = null
        var ok = true
        var lastSound = 0L
        val raw = ShortArray(WINDOW)

        fun report(state: Boolean) {
            if (state != ok) {
                ok = state
                onState(state)
            }
        }

        fun close() {
            rec?.release()
            rec = null
            level = 0f
            out.put(Recognizer.END)
        }

        while (true) {
            val want = synchronized(lock) {
                while (!wanted && rec == null) {
                    report(true)
                    lock.wait()
                }
                if (reopen && rec != null) close()
                reopen = false
                wanted
            }
            if (!want) {
                if (rec != null) close()
                continue
            }
            if (rec == null) {
                try {
                    rec = open()
                    lastSound = SystemClock.elapsedRealtime()
                } catch (e: Exception) {
                    report(false)
                    synchronized(lock) { if (wanted) lock.wait(1500) }
                    continue
                }
            }
            var got = 0
            while (got < WINDOW) {
                val n = rec!!.read(raw, got, WINDOW - got)
                if (n <= 0) break
                got += n
            }
            if (got < WINDOW) {
                close()
                report(false)
                synchronized(lock) { if (wanted) lock.wait(500) }
                continue
            }
            val peak = raw.maxOf { abs(it.toInt()) }
            val now = SystemClock.elapsedRealtime()
            if (peak > 0) lastSound = now   // muted or blocked microphones send pure zeros
            level = maxOf(peak / 32768f, level * 0.8f)
            report(now - lastSound < 4000)
            out.put(FloatArray(WINDOW) { raw[it] / 32768f })
        }
    }

    companion object {
        private val NAMES = mapOf(
            AudioDeviceInfo.TYPE_BUILTIN_MIC to "內建麥克風",
            AudioDeviceInfo.TYPE_WIRED_HEADSET to "有線麥克風",
            AudioDeviceInfo.TYPE_USB_DEVICE to "USB 麥克風",
            AudioDeviceInfo.TYPE_USB_HEADSET to "USB 麥克風",
        )

        fun key(d: AudioDeviceInfo) = "${d.type}:${d.productName}"
        fun name(d: AudioDeviceInfo) =
            NAMES[d.type] + if (d.type == AudioDeviceInfo.TYPE_BUILTIN_MIC) "" else "（${d.productName}）"
    }
}
