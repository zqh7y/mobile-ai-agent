package com.zqh7y.showonce.pen

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** A point on the paper. */
data class Dot(val x: Float, val y: Float) {
    operator fun plus(o: Dot): Dot = Dot(x + o.x, y + o.y)
    operator fun minus(o: Dot): Dot = Dot(x - o.x, y - o.y)
    operator fun times(f: Float): Dot = Dot(x * f, y * f)
    fun far(o: Dot): Float = hypot(x - o.x, y - o.y)
    fun mix(o: Dot, t: Float): Dot = Dot(x + (o.x - x) * t, y + (o.y - y) * t)
}

/** One smooth piece of a line (a cubic Bézier curve). It begins where the last piece ended. */
data class Bend(val c1: Dot, val c2: Dot, val to: Dot)

/** One pen stroke. Knows nothing about screens: the app and the overlays draw it with their own tools. */
class Stroke(val from: Dot, val bends: List<Bend>) {
    val to: Dot get() = bends.lastOrNull()?.to ?: from

    private val lengths: FloatArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
        var at = from
        FloatArray(bends.size) { i ->
            val b = bends[i]
            var sum = 0f
            var last = at
            for (k in 1..STEPS) {
                val p = point(at, b, k / STEPS.toFloat())
                sum += last.far(p)
                last = p
            }
            at = b.to
            sum
        }
    }
    val length: Float get() = lengths.sum()

    fun map(f: (Dot) -> Dot): Stroke = Stroke(f(from), bends.map { Bend(f(it.c1), f(it.c2), f(it.to)) })

    /** The first part of the stroke, for a line that is being drawn. [share] is 0 to 1. */
    fun part(share: Float): Stroke {
        if (share >= 1f || bends.isEmpty()) return this
        var left = length * share.coerceAtLeast(0f)
        val out = ArrayList<Bend>()
        var at = from
        for ((i, b) in bends.withIndex()) {
            if (lengths[i] <= left) {
                out += b
                left -= lengths[i]
                at = b.to
                continue
            }
            if (left > 0f) out += cut(at, b, timeAt(at, b, left))
            break
        }
        return Stroke(from, out)
    }

    /** How much of the whole length lies before the end of piece [bend]. */
    fun shareAfter(bend: Int): Float = if (length == 0f) 0f else lengths.take(bend + 1).sum() / length

    fun points(perBend: Int = STEPS): List<Dot> {
        val out = arrayListOf(from)
        var at = from
        for (b in bends) {
            for (k in 1..perBend) out += point(at, b, k / perBend.toFloat())
            at = b.to
        }
        return out
    }

    private fun point(a: Dot, b: Bend, t: Float): Dot {
        val s = 1 - t
        return a * (s * s * s) + b.c1 * (3 * s * s * t) + b.c2 * (3 * s * t * t) + b.to * (t * t * t)
    }

    /** Where on the piece a pen is that has drawn [way]. A curve isn't drawn at an even speed. */
    private fun timeAt(a: Dot, b: Bend, way: Float): Float {
        var sum = 0f
        var last = a
        for (k in 1..STEPS) {
            val p = point(a, b, k / STEPS.toFloat())
            val d = last.far(p)
            if (sum + d >= way) return (k - 1 + if (d > 0f) (way - sum) / d else 0f) / STEPS
            sum += d
            last = p
        }
        return 1f
    }

    private fun cut(a: Dot, b: Bend, t: Float): Bend {
        val p = a.mix(b.c1, t)
        val q = b.c1.mix(b.c2, t)
        val r = b.c2.mix(b.to, t)
        val pq = p.mix(q, t)
        val qr = q.mix(r, t)
        return Bend(p, pq, pq.mix(qr, t))
    }

    companion object {
        private const val STEPS = 16

        /** A straight stroke. */
        fun line(a: Dot, b: Dot): Stroke = Stroke(a, listOf(Bend(a.mix(b, 1 / 3f), a.mix(b, 2 / 3f), b)))

        /**
         * One smooth stroke through all points (centripetal Catmull-Rom). It never makes loops or corners of its own
         * between two points, however uneven they are.
         */
        fun through(points: List<Dot>): Stroke {
            val p = points.filterIndexed { i, d -> i == 0 || d.far(points[i - 1]) > 1e-4f }
            if (p.size < 2) return Stroke(p.firstOrNull() ?: Dot(0f, 0f), emptyList())
            if (p.size == 2) return line(p[0], p[1])
            val bends = ArrayList<Bend>(p.size - 1)
            for (i in 0 until p.size - 1) {
                val p1 = p[i]
                val p2 = p[i + 1]
                val p0 = if (i > 0) p[i - 1] else p1 + (p1 - p2)
                val p3 = if (i + 2 < p.size) p[i + 2] else p2 + (p2 - p1)
                val d1 = sqrt(p0.far(p1)).coerceAtLeast(1e-3f)
                val d2 = sqrt(p1.far(p2)).coerceAtLeast(1e-3f)
                val d3 = sqrt(p2.far(p3)).coerceAtLeast(1e-3f)
                val c1 = (p2 * d1.pow(2) - p0 * d2.pow(2) + p1 * (2 * d1.pow(2) + 3 * d1 * d2 + d2.pow(2))) * (1 / (3 * d1 * (d1 + d2)))
                val c2 = (p1 * d3.pow(2) - p3 * d2.pow(2) + p2 * (2 * d3.pow(2) + 3 * d3 * d2 + d2.pow(2))) * (1 / (3 * d3 * (d3 + d2)))
                bends += Bend(c1, c2, p2)
            }
            return Stroke(p[0], bends)
        }

        /** Moves and scales points into a box, keeps the proportions and leaves [air] on every side. */
        internal fun fit(points: List<Dot>, width: Float, height: Float, air: Float): (Dot) -> Dot {
            val left = points.minOf { it.x }
            val top = points.minOf { it.y }
            val w = points.maxOf { it.x } - left
            val h = points.maxOf { it.y } - top
            val roomX = width * (1 - 2 * air)
            val roomY = height * (1 - 2 * air)
            val scale = min(roomX / max(w, 1e-3f), roomY / max(h, 1e-3f)).coerceAtMost(max(width, height) * 1.6f)
            val dx = (width - w * scale) / 2
            val dy = (height - h * scale) / 2
            return { Dot((it.x - left) * scale + dx, (it.y - top) * scale + dy) }
        }
    }
}
