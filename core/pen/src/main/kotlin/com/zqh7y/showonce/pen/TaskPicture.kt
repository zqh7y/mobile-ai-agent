package com.zqh7y.showonce.pen

import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The picture of a task: the path the finger made, as one black line. Measured in a box that is
 * [WIDTH] wide and [HEIGHT] high.
 *
 * @property stops how much of the line is drawn after each step, 0 to 1. During a run the line shows the progress.
 */
class TaskPicture(val stroke: Stroke, val stops: List<Float>) {
    val start: Dot get() = stroke.from
    val end: Dot get() = stroke.to

    companion object {
        const val WIDTH = 3f
        const val HEIGHT = 4f

        /** In the box: 3 dp when the picture is 72 dp wide. */
        const val PEN = 3f * WIDTH / 72f
        const val RING = PEN * 1.7f
        const val POINT = PEN * 1.35f

        private const val AIR = 0.08f
        private const val NEAR = 0.04f
        private const val MOST = 14
        private const val LOOP = 0.07f

        /** A phone is about twice as high as wide. */
        private const val TALL = 1.7f

        fun of(t: Task): TaskPicture = of(t.steps)

        fun of(steps: List<Step>): TaskPicture {
            val signs = ArrayList<Sign>()
            for ((i, s) in steps.withIndex()) sign(s, signs.lastOrNull()?.at)?.let { signs += it.also { x -> x.step = i } }
            return draw(shorten(signs), steps.size, steps.firstOrNull { it.kind == StepKind.OPEN_APP }?.values?.appPackage.orEmpty())
        }

        /** For the practice page and tests: only places, 0 to 1. */
        fun through(places: List<Dot>): TaskPicture {
            val signs = ArrayList<Sign>()
            for ((i, p) in places.withIndex()) signs += place(p, signs.lastOrNull()?.at).also { it.step = i }
            return draw(shorten(signs), places.size, "")
        }

        private enum class Shape { POINT, LOOP, LOOP_LEFT, LOOP_DOWN, WAVE }

        private class Sign(val at: Dot, val shape: Shape) {
            var step = 0
        }

        private fun sign(s: Step, last: Dot?): Sign? {
            val here = last ?: Dot(0.5f, 0.5f)
            val v = s.values
            return when (s.kind) {
                // Two tasks that press the same places in two apps still look different.
                StepKind.OPEN_APP -> Sign(from(v.appPackage.orEmpty()), Shape.POINT)

                StepKind.BACK -> Sign(here, Shape.LOOP_LEFT)

                StepKind.HOME -> Sign(Dot(here.x, 1f), Shape.LOOP_DOWN)

                StepKind.TYPE -> Sign(s.mark?.place?.let { Dot(it.centerX, it.centerY) } ?: here, Shape.WAVE)

                StepKind.SWIPE, StepKind.PRESS_PLACE -> {
                    val p = Dot(v.x ?: 0.5f, v.y ?: 0.5f)
                    val by = when (v.swipe) {
                        Swipe.UP -> Dot(0f, -0.25f)
                        Swipe.DOWN -> Dot(0f, 0.25f)
                        Swipe.LEFT -> Dot(-0.35f, 0f)
                        Swipe.RIGHT -> Dot(0.35f, 0f)
                        null -> Dot(0f, 0f)
                    }
                    place(p + by, last)
                }

                else -> s.mark?.place?.let { place(Dot(it.centerX, it.centerY), last) }
            }
        }

        private fun place(p: Dot, last: Dot?): Sign = Sign(p, if (last != null && last.far(p) < NEAR) Shape.LOOP else Shape.POINT)

        /** Always the same place for the same app, somewhere at the top. */
        private fun from(name: String): Dot {
            val h = number(name)
            return Dot(0.08f + h % 97 / 97f * 0.84f, 0.02f + h / 97 % 13 / 13f * 0.16f)
        }

        /** The first piece of the line swings out to one side, near or far. Every app has its own swing, like a signature. */
        private fun swing(name: String, from: Dot, to: Dot): Dot {
            val h = number(name) / 7
            val way = to - from
            val far = 0.12f + h % 101 / 100f * 0.26f
            return from.mix(to, 0.3f + h / 101 % 41 / 100f) + Dot(-way.y, way.x) * (if (h % 2 == 0) far else -far)
        }

        private fun number(name: String): Int = name.fold(7) { a, c -> a * 31 + c.code } and 0x7FFFFFFF

        /** Leaves out the places that change the line least. First and last always stay. */
        private fun shorten(signs: List<Sign>): List<Sign> {
            val l = signs.toMutableList()
            while (l.size > MOST) {
                val i = (1 until l.lastIndex).minBy { i -> area(l[i - 1].at, l[i].at, l[i + 1].at) + if (l[i].shape == Shape.POINT) 0f else 0.02f }
                l.removeAt(i)
            }
            return l
        }

        private fun area(a: Dot, b: Dot, c: Dot): Float = abs((b.x - a.x) * (c.y - a.y) - (c.x - a.x) * (b.y - a.y)) / 2

        private fun draw(signs: List<Sign>, steps: Int, app: String): TaskPicture {
            val points = ArrayList<Dot>()
            // Which step the point belongs to.
            val owner = ArrayList<Int>()
            for (s in signs) {
                val c = Dot(s.at.x, s.at.y * TALL)
                val more = when (s.shape) {
                    Shape.POINT -> listOf(c)
                    Shape.LOOP -> loop(c, Dot(0f, -LOOP))
                    Shape.LOOP_LEFT -> loop(c, Dot(-LOOP, 0f))
                    Shape.LOOP_DOWN -> loop(c, Dot(0f, LOOP))
                    Shape.WAVE -> listOf(c + Dot(-0.16f, 0f), c + Dot(-0.09f, -0.07f), c + Dot(0f, 0.05f), c + Dot(0.09f, -0.07f), c + Dot(0.16f, 0f))
                }
                val from = points.lastOrNull()
                if (points.size == 1 && from != null && app.isNotEmpty()) {
                    points += swing(app, from, more.first())
                    owner += s.step
                }
                points += more
                repeat(more.size) { owner += s.step }
            }
            if (points.isEmpty()) points += Dot(0.5f, 0.5f)
            if (points.size == 1) {
                // One press: a small curl, so that there is something to see.
                val c = points[0]
                points += loop(c, Dot(LOOP, -LOOP)).drop(1) + (c + Dot(0.1f, 0.12f))
                while (owner.size < points.size) owner += owner.lastOrNull() ?: 0
            }
            // All tasks are drawn as big as the box allows, but a tiny one doesn't become a giant.
            val around = points + listOf(center(points) + Dot(-0.15f, -0.2f), center(points) + Dot(0.15f, 0.2f))
            val fit = Stroke.fit(around, WIDTH, HEIGHT, AIR)
            val clean = points.filterIndexed { i, d -> i == 0 || d.far(points[i - 1]) > 1e-4f }
            val owners = owner.filterIndexed { i, _ -> i == 0 || points[i].far(points[i - 1]) > 1e-4f }
            val stroke = Stroke.through(clean.map(fit))
            val stops = (0 until steps.coerceAtLeast(1)).map { step ->
                val last = owners.indexOfLast { it <= step }
                if (step >= (owners.lastOrNull() ?: 0)) {
                    1f
                } else if (last <= 0) {
                    0f
                } else {
                    stroke.shareAfter(last - 1)
                }
            }
            return TaskPicture(stroke, stops)
        }

        private fun center(p: List<Dot>): Dot = Dot((p.minOf { it.x } + p.maxOf { it.x }) / 2, (p.minOf { it.y } + p.maxOf { it.y }) / 2)

        /** Once around a small circle that touches [c]. Its middle lies in the direction [to]. */
        private fun loop(c: Dot, to: Dot): List<Dot> {
            val m = c + to
            val r = c.far(m)
            val first = kotlin.math.atan2((c.y - m.y).toDouble(), (c.x - m.x).toDouble())
            return listOf(c) + (1..5).map { k ->
                val a = first + 2 * PI * k / 5.5
                Dot(m.x + (r * cos(a)).toFloat(), m.y + (r * sin(a)).toFloat())
            }
        }
    }
}
