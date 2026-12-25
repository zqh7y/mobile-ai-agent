package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.brain.Clean

/** One word, number or time of a typed line. [start] and [end] are its place in the line, so names keep their capital letters. */
internal class Token(val word: String, val start: Int, val end: Int) {
    val isNumber: Boolean get() = word.all { it.isDigit() }

    override fun toString(): String = word

    companion object {
        /** «Запусти-ка» is «запусти». */
        private const val SOFT = "-ка(?!\\p{L})"
        private const val DATE = "\\d{4}-\\d{1,2}-\\d{1,2}|\\d{1,2}\\.\\d{1,2}\\.\\d{4}"
        private const val NUMBER = "\\d{1,2}[:.]\\d{2}(?!\\d)|\\d+[.,]\\d+|\\d+"
        private const val AM_PM = "[ap]\\.\\s?m(?!\\p{L})\\.?"
        private const val WORD = "[\\p{L}\\p{M}\\p{Cf}]+(?:['’ʼ`][\\p{L}\\p{M}\\p{Cf}]+)*"
        private val pieces = Regex("$SOFT|$DATE|$NUMBER|$AM_PM|$WORD|[-–—]", RegexOption.IGNORE_CASE)
        private val signs = Regex("['ʼ. ]")

        /** Commas, quotes, dots and little pictures are left out. A dash stays, because "mon-fri" is more than two days. */
        fun read(line: String): List<Token> = pieces.findAll(line).mapNotNull { m ->
            if (m.value.equals("-ка", ignoreCase = true)) return@mapNotNull null
            val raw = Clean.text(m.value)
            // "8:30" keeps its dots, "a.m." and "don't" become "am" and "dont".
            val word = if (raw.any { it.isDigit() }) raw else signs.replace(raw, "")
            if (word.isEmpty()) null else Token(word, m.range.first, m.range.last + 1)
        }.toList()
    }
}
