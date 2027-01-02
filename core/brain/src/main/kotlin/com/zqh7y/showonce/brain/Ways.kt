package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.run.Place
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Spot
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import kotlin.math.hypot
import kotlin.math.min

/** Nothing but a place is known of it: a press or a pull on a drawing, a game, a map. */
internal val Step.isByPlace: Boolean get() = kind == StepKind.PRESS_PLACE || kind == StepKind.SWIPE && values.toX != null

/**
 * The way of a finger over a drawing: a letter, a line around something, the words in a puzzle. Nobody needs every point of it, only
 * those where it turns. What counts is where the finger is and when, so a way that goes there and back again is not a straight one.
 */
object Ways {
    /** From the first place to the last, with everything that the glass noted between them. */
    fun of(t: RawTouch): List<Pair<Float, Float>> =
        listOf(t.x.toFloat() to t.y.toFloat()) + t.via.map { it.x.toFloat() to it.y.toFloat() } + (t.toX.toFloat() to t.toY.toFloat())

    /** The places between the first one and the last, as parts of the page. Empty when the finger went straight there. */
    fun between(t: RawTouch, width: Int, height: Int): List<Spot> {
        if (t.via.isEmpty() || width <= 0 || height <= 0) return emptyList()
        val all = of(t)
        val short = min(width, height)
        // Nobody pulls with a ruler.
        val straight = maxOf(short * SHAKES, far(all.first(), all.last()) * BENDS)
        if (thin(all, straight).size <= 2) return emptyList()
        var fine = short * FINE
        var out = thin(all, fine)
        while (out.size > StepValues.MOST_SPOTS) {
            fine *= COARSER
            out = thin(all, fine)
        }
        return out.subList(1, out.lastIndex).map { (x, y) -> Spot((x / width).coerceIn(0f, 1f), (y / height).coerceIn(0f, 1f)) }
    }

    /** Is there nothing but a drawing at this place? Then it counts where the finger goes, and how long it takes for that. */
    fun isOnDrawing(
        screen: Screen,
        x: Int,
        y: Int,
    ): Boolean = Look(screen).let { l ->
        l.at(x, y)?.let { i -> l.moverAt(x, y) == null && Place.isDrawing(l, i) } ==
            true
    }

    /** The same, and it is no page that only hasn't told its buttons. */
    fun isOnSurface(l: Look, x: Int, y: Int): Boolean = isOnDrawing(l.screen, x, y) && l.at(x, y)?.let { Place.isSurface(l, it) } == true

    fun length(way: List<Pair<Float, Float>>): Float = way.zipWithNext(::far).sum()

    private fun far(a: Pair<Float, Float>, b: Pair<Float, Float>): Float = hypot(b.first - a.first, b.second - a.second)

    /** Leaves out every point that the finger would pass anyway, at about the same moment, on its straight way between two others. */
    private fun thin(all: List<Pair<Float, Float>>, most: Float): List<Pair<Float, Float>> {
        val gone = FloatArray(all.size)
        for (i in 1 until all.size) gone[i] = gone[i - 1] + far(all[i - 1], all[i])
        val keep = BooleanArray(all.size)
        keep[0] = true
        keep[all.lastIndex] = true
        val open = ArrayDeque(listOf(0 to all.lastIndex))
        while (open.isNotEmpty()) {
            val (a, b) = open.removeLast()
            val long = gone[b] - gone[a]
            var worst = -1
            var off = most
            for (i in a + 1 until b) {
                val part = if (long > 0) (gone[i] - gone[a]) / long else 0f
                val there = all[a].first + (all[b].first - all[a].first) * part to all[a].second + (all[b].second - all[a].second) * part
                val d = far(all[i], there)
                if (d > off) {
                    off = d
                    worst = i
                }
            }
            if (worst < 0) continue
            keep[worst] = true
            open += a to worst
            open += worst to b
        }
        return all.filterIndexed { i, _ -> keep[i] }
    }

    /** Parts of the shorter side of the page, and of the way. */
    private const val SHAKES = 0.02f
    private const val BENDS = 0.05f
    private const val FINE = 0.01f
    private const val COARSER = 1.3f
}
