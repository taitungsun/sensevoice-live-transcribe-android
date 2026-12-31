package io.github.taitungsun.livetranscribe

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log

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
    private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        val t = SystemClock.elapsedRealtime()
        val recognizer = Recognizer(app.assets, "models", { TextFix(app.assets::open) },
            minPartialMs = if (Look.EINK) 1000 else 350,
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
            })
        mic = Mic(app, recognizer.audio) { ok ->
            post {
                micOk = ok
                screen?.changed()
            }
        }
        recognizer.start()
    }

    private fun post(run: () -> Unit) {
        main.post(run)
    }

    private const val TAG = "LiveTranscribe"
}
