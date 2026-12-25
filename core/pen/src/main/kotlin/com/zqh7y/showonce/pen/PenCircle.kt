package com.zqh7y.showonce.pen

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** A word with a pen line around it, like somebody circled it on paper. */
object PenCircle {
    private const val MAX_TILT = 1.5

    /**
     * The line around a box of [width] × [height]. The same [word] always gets the same line, another word a slightly
     * different one. It stays inside the box, apart from half the thickness of the pen.
     *
     * @param beside the room left and right of the letters, and [above] the room above and below them. The line stays in there,
     * also around large letters in many lines, where a round one would cut the corners.
     */
    fun around(word: String, width: Float, height: Float, beside: Float = width / 2, above: Float = height / 2): Stroke {
        var seed = word.fold(17) { a, c -> a * 31 + c.code }
        fun next(): Double {
            seed = seed * 1103515245 + 12345
            return (seed ushr 16 and 0x7FFF) / 32767.0
        }
        val a = width / 2.0
        val b = height / 2.0
        val tilt = (next() * 2 - 1) * minOf(MAX_TILT * PI / 180, above * 0.3 / a)
        val first = -PI * (0.80 + next() * 0.10)
        val turn = 2 * PI + 0.30 + next() * 0.22
        // How far a hand may miss the edge without touching a letter.
        val calm = minOf(1.0, minOf(beside / a, above / b) * 0.4 / (WOBBLE + TAIL))
        val wobble = List(POINTS + 1) { 1 - next() * WOBBLE * calm }
        val square = 2.0 / flatness(width, height, (a - beside) / a, (b - above) / b, 1 - (WOBBLE + TAIL) * calm)
        val points = (0..POINTS).map { i ->
            val angle = first + turn * i / POINTS
            // The end lies a little further inside, so the line passes its own start instead of meeting it.
            val r = wobble[i] * (1 - TAIL * calm * i / POINTS)
            val c = cos(angle)
            val s = sin(angle)
            val x = a * r * sign(c) * abs(c).pow(square)
            val y = b * r * sign(s) * abs(s).pow(square)
            Dot((a + x * cos(tilt) - y * sin(tilt)).toFloat().coerceIn(0f, width), (b + x * sin(tilt) + y * cos(tilt)).toFloat().coerceIn(0f, height))
        }
        return Stroke.through(points)
    }

    /** Wide words get a flatter line, so that it doesn't cut the letters. [x] and [y] are the corner of the letters, from 0 to 1. */
    private fun flatness(width: Float, height: Float, x: Double, y: Double, smallest: Double): Double {
        var n = 2.35 + (width / height).coerceAtMost(4f) * 0.12
        while (n < FLATTEST && (x / smallest).pow(n) + (y / smallest).pow(n) > 1) n += 0.1
        return n
    }

    private const val POINTS = 11
    private const val WOBBLE = 0.035
    private const val TAIL = 0.055
    private const val FLATTEST = 12.0
}

/** Tokens are the marks people make when they count: four strokes and one across. */
object Tally {
    const val PER_GROUP = 5
    const val GROUPS_PER_ROW = 5

    /** Width and height of one group. The strokes of group 0 lie in this box, the others to the right and below. */
    const val WIDTH = 1.35f
    const val HEIGHT = 1f
    const val GAP = 0.42f

    /** The [i]-th mark of all. */
    fun mark(i: Int): Stroke {
        val group = i / PER_GROUP
        val n = i % PER_GROUP
        val x = group % GROUPS_PER_ROW * (WIDTH + GAP)
        val y = group / GROUPS_PER_ROW * (HEIGHT + GAP)
        // Nobody makes two strokes exactly alike.
        val r = ((i * 7919 + 13) % 17) / 17f - 0.5f
        val a: Dot
        val b: Dot
        if (n < PER_GROUP - 1) {
            val at = x + 0.18f + n * 0.32f
            a = Dot(at + r * 0.07f, y + 0.02f + abs(r) * 0.08f)
            b = Dot(at - r * 0.06f - 0.03f, y + HEIGHT - 0.02f - abs(r) * 0.06f)
        } else {
            a = Dot(x, y + HEIGHT * 0.82f + r * 0.08f)
            b = Dot(x + WIDTH - 0.02f, y + HEIGHT * 0.2f - r * 0.08f)
        }
        val m = a.mix(b, 0.5f) + Dot(r * 0.05f, r * 0.03f)
        return Stroke.through(listOf(a, m, b))
    }

    fun width(marks: Int): Float = minOf(groups(marks), GROUPS_PER_ROW) * (WIDTH + GAP) - GAP

    fun height(marks: Int): Float = (groups(marks) + GROUPS_PER_ROW - 1) / GROUPS_PER_ROW * (HEIGHT + GAP) - GAP

    private fun groups(marks: Int): Int = (marks + PER_GROUP - 1) / PER_GROUP
}
