package io.github.taitungsun.livetranscribe

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Feeds a recorded lesson through the real engine, using the Windows library in tools/win-jni. */
abstract class EngineTest {
    private val assets = File("src/main/assets")
    private val fix = TextFix { File(assets, it).inputStream() }

    protected fun run(maxSegment: Int, tail: Int): List<Pair<String, Boolean>> {
        // By full path: otherwise Windows loads its own, older copy from System32.
        System.load(File("../tools/win-jni/onnxruntime.dll").canonicalPath)
        val out = java.util.Collections.synchronizedList(ArrayList<Pair<String, Boolean>>())
        val ready = CountDownLatch(1)
        val closed = CountDownLatch(1)
        var error: Throwable? = null
        val audio = java.util.concurrent.LinkedBlockingQueue<FloatArray>()
        val r = Recognizer(null, File(assets, "models/silero_vad.onnx").path, "models/model.int8.onnx",
            File(assets, "models/tokens.txt").path, { fix }, audio, 350, maxSegment, tail, object : Recognizer.Listener {
            override fun ready() = ready.countDown()
            override fun failed(error_: Throwable) { error = error_; ready.countDown() }
            override fun text(text: String, isFinal: Boolean) { out += text to isFinal }
            override fun closed() = closed.countDown()
        })
        r.start()
        assertTrue(ready.await(60, TimeUnit.SECONDS))
        error?.let { throw it }
        val bytes = File("src/test/resources/lesson.wav").readBytes().drop(44).toByteArray()
        val x = FloatArray(bytes.size / 2) { ((bytes[2 * it + 1].toInt() shl 8) or (bytes[2 * it].toInt() and 255)) / 32768f }
        for (i in 0..x.size - WINDOW step WINDOW) audio.put(x.copyOfRange(i, i + WINDOW))
        audio.put(Recognizer.END)
        var last = -1
        while (audio.isNotEmpty() || out.size != last) { last = out.size; Thread.sleep(1500) }
        r.stop()
        assertTrue(closed.await(10, TimeUnit.SECONDS))
        out.forEach { println(it) }
        return out
    }

    protected fun letters(out: List<Pair<String, Boolean>>) = out.filter { it.second }.joinToString("") { it.first }.count(Char::isLetterOrDigit)
}

class LessonTest : EngineTest() {
    @Test fun lesson() {
        val out = run(12 * RATE, 3 * RATE)
        assertTrue(out.any { it.second && "葡萄糖" in it.first })
        assertTrue(letters(out) in 61..73)
    }
}

/** Speech without a pause must be cut into pieces without losing words. */
class NonstopTest : EngineTest() {
    @Test fun nonstop() {
        val out = run(4 * RATE, 2 * RATE)
        assertTrue(out.count { it.second } >= 5)
        assertTrue(letters(out) in 61..73)
    }
}
