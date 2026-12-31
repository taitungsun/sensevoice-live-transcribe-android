package io.github.taitungsun.livetranscribe

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.random.Random

class ModelFileTest {
    @get:org.junit.Rule val limit: org.junit.rules.Timeout = org.junit.rules.Timeout.seconds(8)
    private val data = Random(1).nextBytes(500_000)
    private val sha = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
    private val folder = Files.createTempDirectory("model").toFile()
    private val ranges = ArrayList<String?>()
    private var ignoreRange = false
    private var dropAt = 0        // break the first answer after this many bytes
    private var status = 0
    /** A made-up connection: real local ones get cut off by network filters on some PCs. */
    private inner class Fake : HttpURLConnection(URL("http://test/m")) {
        private val range by lazy { getRequestProperty("Range").also { ranges += it } }
        private val from get() = if (range == null || ignoreRange) 0 else range.removePrefix("bytes=").removeSuffix("-").toInt()
        override fun getResponseCode() = if (status != 0) status else if (from > 0) 206 else 200
        override fun getInputStream(): InputStream {
            val end = if (dropAt > 0) dropAt.also { dropAt = 0 } else data.size
            val body = ByteArrayInputStream(data, from, end - from)
            return object : InputStream() {
                override fun read() = throw UnsupportedOperationException()
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    val n = body.read(b, off, len)
                    if (n < 0 && end < data.size) throw IOException("connection lost")
                    return n
                }
            }
        }
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
    }

    @After fun end() {
        folder.deleteRecursively()
    }

    private fun model(hash: String = sha) = ModelFile(File(folder, "m.onnx"), "", data.size.toLong(), hash) { Fake() }

    private fun run(m: ModelFile): ModelFile {
        m.start {}
        while (m.busy) Thread.sleep(20)
        return m
    }

    @Test fun downloads() {
        val m = run(model())
        assertEquals(ModelFile.State.READY, m.state)
        assertArrayEquals(data, m.file.readBytes())
        assertEquals(ModelFile.State.READY, model().state)   // found again after a restart
    }

    @Test fun continuesAfterRestart() {
        File(folder, "m.onnx.part").writeBytes(data.copyOf(200_000))
        val m = run(model())
        assertEquals("bytes=200000-", ranges.single())
        assertArrayEquals(data, m.file.readBytes())
    }

    @Test fun startsAgainWhenServerCannotContinue() {
        ignoreRange = true
        File(folder, "m.onnx.part").writeBytes(data.copyOf(200_000))
        assertArrayEquals(data, run(model()).file.readBytes())
    }

    @Test fun survivesDrop() {
        dropAt = 300_000
        assertArrayEquals(data, run(model()).file.readBytes())
        assertEquals(2, ranges.size)
    }

    @Test fun refusesWrongFile() {
        val m = run(model("0".repeat(64)))
        assertEquals(ModelFile.State.FAILED, m.state)
        assertFalse(m.file.exists())
        assertEquals(0L, m.done)
    }

    @Test fun reportsBlockedSite() {
        status = 403
        val m = run(model())
        assertEquals(ModelFile.State.FAILED, m.state)
        assert("Wi-Fi" in m.error)
    }
}
