package io.github.taitungsun.livetranscribe

/** The text on screen: finished paragraphs and the sentence still being recognised. Kept in memory only. */
class Captions {
    class Line(val done: String, val live: String)

    private val paragraphs = ArrayList<String>()
    private var live = ""
    private var liveIsNew = false
    private var lastFinal = 0L

    val isEmpty get() = paragraphs.isEmpty() && live.isEmpty()
    val size get() = paragraphs.size + if (live.isNotEmpty() && liveIsNew) 1 else 0

    fun line(i: Int): Line {
        if (i == paragraphs.size) return Line("", live)
        val done = paragraphs[i]
        val last = i == paragraphs.lastIndex && live.isNotEmpty() && !liveIsNew
        return Line(done, if (last) gap(done, live) + live else "")
    }

    fun put(text: String, isFinal: Boolean, now: Long) {
        // Decided when the sentence begins, so it does not jump while it grows.
        if (live.isEmpty()) liveIsNew = paragraphs.isEmpty() || now - lastFinal > PARAGRAPH_GAP_MS
        if (!isFinal) {
            live = text
            return
        }
        live = ""
        lastFinal = now
        if (text.isEmpty()) return
        if (liveIsNew) paragraphs += text
        else paragraphs[paragraphs.lastIndex] += gap(paragraphs.last(), text) + text
    }

    fun clear() {
        paragraphs.clear()
        live = ""
    }

    private fun gap(before: String, after: String): String {
        val a = before.last()
        return if (a.code in 33..126 && after[0].code < 128) " " else ""
    }

    private companion object {
        const val PARAGRAPH_GAP_MS = 2500L   // a silence this long starts a new paragraph
    }
}
