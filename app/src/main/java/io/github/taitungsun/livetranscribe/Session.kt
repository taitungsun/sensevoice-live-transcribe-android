package io.github.taitungsun.livetranscribe

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.util.concurrent.LinkedBlockingQueue

/**
 * Lives as long as the app process, so turning the tablet does not reload the model or lose captions.
 * The model (about 390 MB) is freed when the app has been out of sight for a while; the captions stay.
 */
object Session {
    interface Screen {
        fun changed()                                  // ready, failed, microphone state
        fun heard(text: String, isFinal: Boolean)
    }

    val captions = Captions()
    lateinit var mic: Mic
        private set
    var ready = false
        private set
    var failed = false
        private set
    var micOk = true
        private set
    var listening = false      // what the user wants
    var screen: Screen? = null
    private val main = Handler(Looper.getMainLooper())
    private val audio = LinkedBlockingQueue<FloatArray>()
    lateinit var model: ModelFile
        private set
    private var recognizer: Recognizer? = null   // set from load() until its memory is free again
    private var closing = false
    private var visible = false
    private val unload = Runnable {
        if (recognizer == null || closing) return@Runnable
        closing = true
        ready = false
        recognizer?.stop()
    }

    fun start(context: Context) {
        if (::model.isInitialized) return
        val app = context.applicationContext
        model = ModelFile.senseVoice(File(app.filesDir, "models"))
        mic = Mic(app, audio) { ok ->
            post {
                micOk = ok
                screen?.changed()
            }
        }
    }

    fun shown(context: Context) {
        visible = true
        main.removeCallbacks(unload)
        load(context.applicationContext)
    }

    fun hidden() {
        visible = false
        main.postDelayed(unload, IDLE_MS)
    }

    fun download(context: Context) {
        val app = context.applicationContext
        model.start {
            post {
                load(app)
                screen?.changed()
            }
        }
    }

    private fun load(app: Context) {
        // Still closing: closed() loads again, so there are never two models in memory.
        if (!visible || recognizer != null || model.state != ModelFile.State.READY) return
        val t = SystemClock.elapsedRealtime()
        val tokens = File(app.filesDir, "models/tokens.txt")
        app.assets.open("models/tokens.txt").use { from -> tokens.outputStream().use(from::copyTo) }
        recognizer = Recognizer(app.assets, "models/silero_vad.onnx", model.file.path, tokens.path, { TextFix(app.assets::open) },
            audio, minPartialMs = if (Look.EINK) 1000 else 350,
            listener = object : Recognizer.Listener {
                override fun ready() = post {
                    Log.i(TAG, "ready after ${SystemClock.elapsedRealtime() - t} ms")
                    if (closing) return@post
                    ready = true
                    screen?.changed()
                }

                override fun failed(error: Throwable) = post {
                    Log.e(TAG, "cannot load the model", error)
                    failed = true
                    screen?.changed()
                }

                override fun text(text: String, isFinal: Boolean) = post { screen?.heard(text, isFinal) }

                override fun closed() {
                    Memory.giveBack()
                    post {
                        Log.i(TAG, "model freed")
                        recognizer = null
                        closing = false
                        load(app)   // the user came back meanwhile
                    }
                }
            }).also { it.start() }
    }

    private fun post(run: () -> Unit) {
        main.post(run)
    }

    private const val TAG = "LiveTranscribe"
    private const val IDLE_MS = 2 * 60_000L
}
