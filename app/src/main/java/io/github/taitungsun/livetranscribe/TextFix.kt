package io.github.taitungsun.livetranscribe

import java.io.InputStream

/** Clean-up of the recognised text. Same rules as textfix.py in the PC version. */
class TextFix(open: (String) -> InputStream) {
    private val steps = listOf(
        Dict(open, "opencc/STCharacters.txt", "opencc/STPhrases.txt"),
        Dict(open, "opencc/TWVariants.txt"),
    )

    fun clean(raw: String): String {
        val text = tidy(englishCase(steps.fold(raw.trim()) { t, d -> d.convert(t) }))
        return if (text.any(Char::isLetterOrDigit)) text else ""   // noise often decodes to a lone mark
    }

    /**
     * OpenCC s2tw: characters only. s2twp would also swap vocabulary, and captions
     * must show the words that were really said.
     */
    private class Dict(open: (String) -> InputStream, vararg files: String) {
        private val map = HashMap<String, String>()
        private var longest = 1

        init {
            for (file in files) open(file).bufferedReader().useLines { lines ->
                for (line in lines) {
                    val tab = line.indexOf('\t')
                    if (tab <= 0) continue
                    map[line.substring(0, tab)] = line.substring(tab + 1).substringBefore(' ')
                    longest = maxOf(longest, tab)
                }
            }
        }

        fun convert(s: String): String = buildString(s.length) {
            var i = 0
            while (i < s.length) {
                val n = (minOf(longest, s.length - i) downTo 1).firstOrNull { s.substring(i, i + it) in map }
                append(if (n == null) s[i] else map[s.substring(i, i + n)])
                i += n ?: 1
            }
        }
    }

    companion object {
        private const val MARKS = "？！。；：，、"   // strongest first
        private val FILLER = Regex("(?<!打)呃+(?!逆)")   // keep 打呃 and 呃逆 (hiccup)
        private val MEETING = Regex("[$MARKS](?:\\s*[$MARKS])+")
        private val CAPITALS = Regex("[A-Z]{2}")
        private val LONE_I = Regex("(?<![\\p{L}\\p{N}_])i(?=$|[\\s'’,.?!])")

        fun tidy(text: String) = text.replace(FILLER, "")
            .replace(MEETING) { m -> m.value.filterNot(Char::isWhitespace).minByOrNull { MARKS.indexOf(it) }.toString() }
            .trimStart { it in MARKS || it == ' ' }.trimEnd()

        /** SenseVoice can write English in capitals; use normal sentence case. */
        fun englishCase(text: String): String {
            if (!CAPITALS.containsMatchIn(text)) return text
            var cap = true
            val out = buildString {
                for (ch in text.lowercase()) {
                    append(if (cap && ch in 'a'..'z') ch.uppercaseChar() else ch)
                    if (ch.isLetterOrDigit()) cap = false
                    if (ch in ".?!。？！") cap = true
                }
            }
            return out.replace(LONE_I, "I")
        }
    }
}
