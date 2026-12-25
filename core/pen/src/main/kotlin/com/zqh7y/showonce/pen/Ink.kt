package com.zqh7y.showonce.pen

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * All colours of the app, as ARGB numbers. There are no others.
 * Red means that the app is watching, yellow that it works or can do something. Nothing else is ever red or yellow.
 */
data class Ink(
    val page: Int,
    val ink: Int,
    val soft: Int,
    /** Lines that aren't done yet: the rest of a task's line, used tokens. Never for text. */
    val pale: Int,
    val works: Int,
    val onWorks: Int,
    val watches: Int,
    val onWatches: Int,
    val isDark: Boolean,
) {
    companion object {
        val LIGHT = Ink(
            page = 0xFFFFFFFF.toInt(), ink = 0xFF111111.toInt(), soft = 0xFF5C5C57.toInt(), pale = 0xFFD2D2CC.toInt(),
            works = 0xFFFFDD33.toInt(), onWorks = 0xFF111111.toInt(), watches = 0xFFD91E18.toInt(), onWatches = 0xFFFFFFFF.toInt(), isDark = false,
        )
        val DARK = Ink(
            page = 0xFF121212.toInt(), ink = 0xFFF4F4F0.toInt(), soft = 0xFFA6A69F.toInt(), pale = 0xFF484844.toInt(),
            works = 0xFFFFDD33.toInt(), onWorks = 0xFF111111.toInt(), watches = 0xFFE0322B.toInt(), onWatches = 0xFFFFFFFF.toInt(), isDark = true,
        )

        /** What is not done yet on a yellow stripe. */
        const val PALE_ON_WORKS: Int = 0xFFB39A22.toInt()

        /** How well two colours can be told apart, 1 to 21. Text needs at least 4.5. */
        fun contrast(a: Int, b: Int): Double {
            val x = light(a)
            val y = light(b)
            return (max(x, y) + 0.05) / (min(x, y) + 0.05)
        }

        private fun light(c: Int): Double {
            fun part(v: Int): Double = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * part(c shr 16 and 255) + 0.7152 * part(c shr 8 and 255) + 0.0722 * part(c and 255)
        }
    }
}
