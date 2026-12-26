package com.zqh7y.showonce.pen

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * All colours of the app, as ARGB numbers. There are no others.
 * Red means that the app is watching, blue that it is working. Nothing else is ever red or blue.
 */
data class Ink(
    val page: Int,
    /** Words, and what matters most on a page. */
    val ink: Int,
    /** Words that matter less. */
    val soft: Int,
    /** Thin lines and what isn't done yet. Never for text. */
    val pale: Int,
    /** What can be pressed or written on. */
    val paper: Int,
    /** Behind what the user said or picked. */
    val mine: Int,
    /** A band from one edge of the screen to the other, for something to look at. */
    val band: Int,
    /** The cursor, and the finger in a picture of a task. Never for text. */
    val accent: Int,
    val works: Int,
    val onWorks: Int,
    val watches: Int,
    val onWatches: Int,
    /** The body of the slime while it does nothing, and the lines on it. */
    val slime: Int,
    val onSlime: Int,
    val isDark: Boolean,
) {
    companion object {
        val LIGHT = Ink(
            page = argb(0xFFE6ED), ink = argb(0x2B0D1B), soft = argb(0x74495A), pale = argb(0xF2B9C8), paper = argb(0xFFFFFF), mine = argb(0xFFCDD9),
            band = argb(0xFFD0DC),
            accent = argb(0xE84870), works = argb(0x2A4FE0), onWorks = argb(0xFFFFFF), watches = argb(0xD0291A), onWatches = argb(0xFFFFFF),
            slime = argb(0x2B0D1B), onSlime = argb(0xFFFFFF), isDark = false,
        )
        val DARK = Ink(
            page = argb(0x170A10), ink = argb(0xFFEAF0), soft = argb(0xC195A3), pale = argb(0x5A3644), paper = argb(0x2F1822), mine = argb(0x4B2231),
            band = argb(0x28131C),
            accent = argb(0xE84870), works = argb(0x2A4FE0), onWorks = argb(0xFFFFFF), watches = argb(0xD0291A), onWatches = argb(0xFFFFFF),
            slime = argb(0xFF9DB8), onSlime = argb(0x2B0D1B), isDark = true,
        )

        /** The white and the dark of the eye, and the red of the winter hat. The same by day and by night. */
        val WHITE = argb(0xFFFFFF)
        val EYE = argb(0x1F0D16)
        val HAT = argb(0xE0243A)

        /** The bubble on top of other apps is dark by day and by night. On it red and blue have to be brighter. */
        val NIGHT = argb(0x1F0D16)
        val ON_NIGHT = argb(0xFFFFFF)
        val SOFT_NIGHT = argb(0x8D7A84)
        val PALE_NIGHT = argb(0x5B4550)
        val WATCHES_NIGHT = argb(0xE23A23)
        val WORKS_NIGHT = argb(0x4D70FF)

        /** What is not done yet, on blue. */
        const val PALE_ON_WORKS: Int = 0xFF8199F2.toInt()

        private fun argb(rgb: Int): Int = rgb or (0xFF shl 24)

        /** [part] of [b] mixed into [a]. */
        fun mix(a: Int, b: Int, part: Float): Int {
            fun one(shift: Int): Int {
                val x = a shr shift and 255
                val y = b shr shift and 255
                return (x + (y - x) * part + 0.5f).toInt() shl shift
            }
            return one(16) or one(8) or one(0) or (0xFF shl 24)
        }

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
