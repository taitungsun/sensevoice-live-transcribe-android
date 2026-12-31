package io.github.taitungsun.livetranscribe

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.util.concurrent.LinkedBlockingQueue

/** Lives as long as the app process, so turning the tablet does not reload the model or lose captions. */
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
    private var loading = false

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
        if (model.state == ModelFile.State.READY) load(app)
    }

    fun download(context: Context) {
        val app = context.applicationContext
        model.start {
            post {
                if (model.state == ModelFile.State.READY) load(app)
                screen?.changed()
            }
        }
    }

    private fun load(app: Context) {
        if (loading) return
        loading = true
        val t = SystemClock.elapsedRealtime()
        val tokens = File(app.filesDir, "models/tokens.txt")
        app.assets.open("models/tokens.txt").use { from -> tokens.outputStream().use(from::copyTo) }
        Recognizer(app.assets, "models/silero_vad.onnx", model.file.path, tokens.path, { TextFix(app.assets::open) },
            audio, minPartialMs = if (Look.EINK) 1000 else 350,
            listener = object : Recognizer.Listener {
                override fun ready() = post {
                    Log.i(TAG, "ready after ${SystemClock.elapsedRealtime() - t} ms")
                    ready = true
                    screen?.changed()
                }

                override fun failed(error: Throwable) = post {
                    Log.e(TAG, "cannot load the model", error)
                    failed = true
                    screen?.changed()
                }

                override fun text(text: String, isFinal: Boolean) = post { screen?.heard(text, isFinal) }
            }).start()
    }

    private fun post(run: () -> Unit) {
        main.post(run)
    }

    private const val TAG = "LiveTranscribe"
}
