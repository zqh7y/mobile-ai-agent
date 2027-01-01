package com.zqh7y.showonce.brain

import kotlin.math.abs

/** A timer that runs says "24:53" now and "24:52" when the ring is on. It is still the same button. */
object Ticks {
    private val clock = Regex("(?<![0-9:.,])(?:([0-9]{1,2}):)?([0-9]{1,3}):([0-9]{2})(?![0-9:.,])")

    /** So much runs by between the look and the press, in seconds. "12:30" and "12:45" are two hours to choose from. */
    private const val MOST = 4

    /** Nothing but a running clock makes the difference, and it went on by a few seconds. */
    fun isSame(a: String?, b: String?): Boolean {
        if (a == b) return true
        if (a == null || b == null || ':' !in a || ':' !in b) return false
        val x = clock.findAll(a).toList()
        val y = clock.findAll(b).toList()
        if (x.size != y.size || x.count { it.value !in y.map(MatchResult::value) } != 1 || clock.replace(a, "0") != clock.replace(b, "0")) return false
        return x.zip(y).all { (p, q) -> abs(seconds(p) - seconds(q)) <= MOST }
    }

    private fun seconds(m: MatchResult): Int = m.groupValues.drop(1).fold(0) { all, part -> all * 60 + (part.toIntOrNull() ?: 0) }
}
