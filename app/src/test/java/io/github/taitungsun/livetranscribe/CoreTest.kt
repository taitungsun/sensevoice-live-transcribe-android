package io.github.taitungsun.livetranscribe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The PC version's text tests, run on the Android code. */
class CoreTest {
    private val assets = File("src/main/assets")
    private val fix = TextFix { File(assets, it).inputStream() }

    @Test fun cleanUp() {
        for ((raw, want) in listOf("。" to "", "最近發生什麼事情了？。沒事了" to "最近發生什麼事情了？沒事了", "呃。" to "",
            "對，呃，他可以呃離線" to "對，他可以離線", "呃呃最近好嗎" to "最近好嗎", "他一直打呃，呃逆很久" to "他一直打呃，呃逆很久",
            "好，。" to "好。", "圓周率是3.14……對" to "圓周率是3.14……對", "这里的软件" to "這裡的軟件",
            "THIS IS A TEST. I AM" to "This is a test. I am")) assertEquals(want, fix.clean(raw))
    }

    @Test fun paragraphs() {
        val c = Captions()
        c.put("你好", false, 0)
        assertEquals("你好", c.line(0).live)
        c.put("你好嗎？", true, 1000)
        c.put("很好", false, 2000)
        assertEquals(1, c.size)
        c.put("", true, 2100)                 // the preview was only noise
        assertEquals("你好嗎？", c.line(0).done)
        assertEquals("", c.line(0).live)
        c.put("OK", true, 2500)
        c.put("yes", true, 3000)
        assertEquals("你好嗎？OK yes", c.line(0).done)
        c.put("新的", false, 9000)
        assertEquals(2, c.size)
        c.put("新的一段", true, 9900)
        assertEquals("新的一段", c.line(1).done)
        c.clear()
        assertTrue(c.isEmpty)
        c.put("再來", false, 10000)
        assertEquals("再來", c.line(0).live)
    }
}
