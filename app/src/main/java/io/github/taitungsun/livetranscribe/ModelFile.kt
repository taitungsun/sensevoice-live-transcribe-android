package io.github.taitungsun.livetranscribe

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/** The speech model: downloaded once, when the user asks for it, and checked before use. An interrupted download continues. */
class ModelFile(val file: File, private val url: String, val size: Long, private val sha256: String,
                private val connect: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection }) {
    enum class State { MISSING, RUNNING, CHECKING, READY, FAILED }

    @Volatile var state = if (file.length() == size) State.READY else State.MISSING
        private set
    @Volatile var error = ""
        private set
    @Volatile private var paused = false
    private val part = File(file.path + ".part")
    val done get() = if (state == State.READY) size else part.length()
    val busy get() = state == State.RUNNING || state == State.CHECKING

    /** [changed] is called from the download thread whenever [state] changes. */
    fun start(changed: () -> Unit) {
        if (busy || state == State.READY) return
        paused = false
        state = State.RUNNING
        thread(name = "download") {
            state = try {
                file.parentFile!!.mkdirs()
                if (!fetchAll()) State.MISSING
                else {
                    state = State.CHECKING
                    changed()
                    if (hash() != sha256) {
                        part.delete()
                        throw Problem("下載的檔案不完整，請重新下載。")
                    }
                    if (!part.renameTo(file)) throw Problem(STORAGE)
                    State.READY
                }
            } catch (e: Exception) {
                error = (e as? Problem)?.message ?: "無法下載，請檢查網路，或換一個 Wi-Fi 再試。已下載的部分會保留。"
                State.FAILED
            }
            changed()
        }
        changed()
    }

    fun pause() {
        paused = true
    }

    private class Problem(message: String) : Exception(message)

    /** False when paused. A short network drop is retried a few times. */
    private fun fetchAll(): Boolean {
        if (part.length() > size) part.delete()
        if (file.parentFile!!.usableSpace < size - part.length() + SPARE) throw Problem(STORAGE)
        var tries = 0
        while (part.length() < size) {
            val before = part.length()
            try {
                if (!fetch()) return false
                if (part.length() == before) throw IOException("nothing received")
            } catch (e: IOException) {
                if (part.length() > before) tries = 0
                if (++tries > 3) throw e
                Thread.sleep(1000)
            }
            if (paused) return false
        }
        return true
    }

    private fun fetch(): Boolean {
        val have = part.length()
        val c = connect(url)
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "LiveTranscribe")   // the default one names the device
            c.setRequestProperty("Accept-Encoding", "identity")
            if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
            val code = c.responseCode
            if (code != 200 && code != 206) throw IOException("HTTP $code")
            FileOutputStream(part, code == 206).use { out ->
                c.inputStream.use { input ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (paused) return false
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                }
            }
            return true
        } finally {
            c.disconnect()
        }
    }

    private fun hash(): String {
        val d = MessageDigest.getInstance("SHA-256")
        part.inputStream().use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                d.update(buf, 0, n)
            }
        }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val SPARE = 50L * 1024 * 1024
        private const val STORAGE = "儲存空間不足，請先清出約 300 MB 再試。"

        fun senseVoice(folder: File) = ModelFile(File(folder, "sensevoice-2024-07-17.int8.onnx"),
            "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx",
            239_233_841, "c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51")
    }
}
