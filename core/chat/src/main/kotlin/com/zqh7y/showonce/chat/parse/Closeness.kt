package com.zqh7y.showonce.chat.parse

import kotlin.math.abs

/**
 * How near a typed word is to a word we know: the same, another form of it, or a typo. Short words have to be right,
 * because "now" is no typo of "new".
 */
internal class Closeness(private val isKnown: (String) -> Boolean) {
    /** The same few words are compared with thousands of phrases again and again. */
    private val seen = HashMap<String, HashMap<String, Int>>()

    /** What it costs to take [typed] for [known], or null when it is another word. */
    fun of(typed: String, known: String): Int? =
        if (typed == known) SAME else seen.getOrPut(typed) { HashMap() }.getOrPut(known) { compare(typed, known) ?: NEVER }.takeIf { it != NEVER }

    private fun compare(typed: String, known: String): Int? = when {
        isSameForm(typed, known) -> FORM

        // "Safe" is a word of its own and no typo of "save".
        isKnown(typed) -> null

        // «Рабоут» is a typo of «работу», and that is another form of «работа».
        else -> typo(typed, known) ?: if (isRussian(typed) && isRussian(known)) typo(stem(typed), stem(known)) else null
    }

    fun best(typed: String, known: Collection<String>): Int? = if (typed in known) SAME else known.mapNotNull { of(typed, it) }.minOrNull()

    private fun typo(typed: String, known: String): Int? {
        if (known.length < SHORTEST || typed.length < SHORTEST || abs(typed.length - known.length) > 2) return null
        if (typed.any { it.isDigit() } || known.any { it.isDigit() }) return null
        // The first letter is almost always right, or the first two changed places. A long word may have lost its first
        // letter or got one in front, but "Karina" is no typo of "Marina".
        val sameStart = typed[0] == known[0] || typed[0] == known[1] && typed[1] == known[0] ||
            known.length >= SURE && (typed == known.drop(1) || typed.drop(1) == known)
        if (!sameStart) return null
        val letters = distance(typed, known)
        return when {
            letters == 1 && (known.length > SHORTEST || isSlip(typed, known)) -> TYPO
            letters == 2 && known.length >= LONG -> TYPO * 2
            else -> null
        }
    }

    /** In a word of four letters only what a finger does by accident counts: two letters swapped, or one typed twice. */
    private fun isSlip(typed: String, known: String): Boolean =
        typed.length == known.length && typed.toSet() == known.toSet() ||
            typed.length == known.length + 1 && (1 until typed.length).any { typed[it] == typed[it - 1] && typed.removeRange(it, it + 1) == known }

    companion object {
        const val SAME = 0
        const val FORM = 1
        const val TYPO = 10
        private const val NEVER = -1
        private const val SHORTEST = 4
        private const val SURE = 6
        private const val LONG = 8

        /** An "s" at the end that isn't the plural: "news" isn't "new". */
        private val whole = setOf("news", "this", "yes", "always")

        /** The same word in another case or number: «утро» and «утра», "streak" and "streaks", «запусти» and «запустите». */
        fun isSameForm(a: String, b: String): Boolean {
            if (a == b) return true
            if (minOf(a.length, b.length) < 3 || a.any { it.isDigit() } || b.any { it.isDigit() }) return false
            return stem(a) == stem(b)
        }

        private val endings = listOf(
            "иями", "ями", "ами", "ого", "его", "ому", "ему", "ыми", "ими", "иях", "ах", "ях", "ов", "ев", "ей", "ий",
            "ый", "ой", "ая", "яя", "ое", "ее", "ые", "ие", "ию", "ия", "ам", "ям", "ом", "ем", "ую", "юю", "а", "я", "ы", "и",
            "у", "ю", "е", "о",
        )

        private fun isRussian(w: String) = w.any { it in 'а'..'я' }

        private fun stem(w: String): String {
            if (isRussian(w)) {
                val one = polite(w)
                val cut = endings.firstOrNull { one.length - it.length >= 3 && one.endsWith(it) }?.let(one::removeSuffix) ?: one
                return if (cut.length > 3) cut.trimEnd('и', 'ь', 'й') else cut
            }
            return if (w.length > 3 && w.endsWith('s') && !w.endsWith("ss") && w !in whole) w.dropLast(1) else w
        }

        /** «Запустите» is «запусти» said politely, «выключитесь» is «выключись». */
        private fun polite(w: String): String = when {
            w.length > 6 && listOf("итесь", "йтесь", "ьтесь").any(w::endsWith) -> w.removeSuffix("тесь") + "сь"
            w.length > 5 && listOf("ите", "йте", "ьте").any(w::endsWith) -> w.removeSuffix("те")
            else -> w
        }

        /** How many letters have to be changed, added, left out or swapped with the next one. */
        fun distance(a: String, b: String): Int {
            val d = Array(a.length + 1) { IntArray(b.length + 1) }
            for (i in 0..a.length) d[i][0] = i
            for (j in 0..b.length) d[0][j] = j
            for (i in 1..a.length) {
                for (j in 1..b.length) {
                    d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
                }
            }
            return d[a.length][b.length]
        }
    }
}
