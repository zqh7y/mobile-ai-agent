package com.zqh7y.showonce.service.press

import android.graphics.Path
import android.os.Build
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * A way as Android wants it: one line and one time. Android moves the finger over the whole line at the same speed, so a finger that rests
 * goes a hair to the side and back, again and again. No app notices that, a real finger shakes more.
 */
internal class Stroke private constructor(val path: Path, val startsAfter: Long, val millis: Long) {
    private class Line(private val perMilli: Float) {
        val path = Path()

        fun to(p: Pair<Float, Float>) = path.lineTo(p.first, p.second)

        fun rest(p: Pair<Float, Float>, millis: Long) {
            val length = perMilli * millis
            if (length <= 0) return
            val step = (length / MOST_TURNS).coerceIn(LEAST, MOST)
            // There and back is one turn, and the last one ends where it began.
            val turns = ceil(length / (2 * step)).toInt()
            val side = length / (2 * turns)
            repeat(turns) {
                to(p.first + side to p.second)
                to(p)
            }
        }
    }

    companion object {
        fun of(t: Track): Stroke {
            val points = t.points.map { (x, y) -> x.coerceAtLeast(0f) to y.coerceAtLeast(0f) }
            val legs = points.zipWithNext { a, b -> hypot(b.first - a.first, b.second - a.second) }
            val long = legs.sum()
            val line = Line(if (t.millis > 0) long / t.millis else 0f)
            line.path.moveTo(points[0].first, points[0].second)
            if (long <= 0f) return Stroke(line.path.apply { points.drop(1).forEach { (x, y) -> lineTo(x, y) } }, t.startsAfter, t.millis + t.stands + t.rests)
            val waits = isSeldomSeen && t.turns
            line.rest(points[0], t.stands)
            var time = t.stands.toFloat()
            var more = 0L
            legs.forEachIndexed { i, leg ->
                line.to(points[i + 1])
                time += leg / long * t.millis
                if (waits && i < legs.lastIndex) {
                    val wait = (ceil(time / SEEN) * SEEN - time).toLong()
                    line.rest(points[i + 1], wait)
                    time += wait
                    more += wait
                }
            }
            line.rest(points.last(), t.rests)
            return Stroke(line.path, t.startsAfter, t.millis + t.stands + t.rests + more)
        }

        /** Older phones look only so often where the finger is by now, and go straight from there to there. A corner between two looks is cut off. */
        private const val SEEN = 100f
        private val isSeldomSeen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        private const val MOST_TURNS = 1_500f

        /** So many points to the side: far less than what counts as a move. */
        private const val LEAST = 0.5f
        private const val MOST = 3f
    }
}
