package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** Something on the way of a finger that the app must not touch. */
class Hit(
    val node: Int,
    val rule: Rule,
    /** It is pulled and not pressed, so there is no way around it: who moves here means the slider. */
    val isSlider: Boolean,
)

/**
 * One finger on a page. A press isn't the only thing that does something there: sliders are pulled, and a finger that
 * comes down and goes up on the same button has pressed it, however far it went in between.
 *
 * @param list what is scrolled with it, if that is known
 */
internal class Finger(private val look: Look, way: List<Pair<Float, Float>>, list: Int? = null) {
    private class Point(val x: Int, val y: Int, val window: Int?)

    private val nodes = look.screen.nodes
    private val points = walk(way).map { (x, y) -> Point(x, y, look.windowAt(x, y)) }
    private val from = points.first()
    private val to = points.last()
    private val isTap = way.all { it == way.first() }
    private val moved: Int? = list ?: look.moverAt(from.x, from.y)

    /** So many points that nothing worth touching lies between two of them. */
    private fun walk(way: List<Pair<Float, Float>>): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        way.zipWithNext { (ax, ay), (bx, by) ->
            val parts = (hypot(bx - ax, by - ay) / STEP).toInt().coerceAtLeast(1)
            for (k in 0 until parts) out += (ax + (bx - ax) * k / parts).toInt() to (ay + (by - ay) * k / parts).toInt()
        }
        return out + way.last().let { (x, y) -> x.toInt() to y.toInt() }
    }

    private fun Point.isOn(i: Int, box: Box = nodes[i].box): Boolean = (window == null || nodes[i].window == window) && box.contains(x, y)

    private fun isThere(i: Int): Boolean = nodes[i].let { it.visible && !it.box.isEmpty && !it.editable } && look.inApp(i)

    // ---- Things that are pulled -------------------------------------------------------------------------------------

    /** Every slider the finger meets, a whole one before its words. */
    val sliders: List<Int> get() = nodes.indices.filter { i ->
        isThere(i) && reach(i).let { box -> points.any { it.isOn(i, box) } } && Slides.isSlider(look, i)
    }

    /** The sliders it really pulled: it came down on them and went their way, not across them like somebody who scrolls. */
    val pulled: List<Int> get() = sliders.filter { from.isOn(it, reach(it)) && wentAlong(it) }

    /** Some apps only tell about the words. They stand in the middle of the slider, which is higher and as wide as the page. */
    private fun reach(i: Int): Box {
        val n = nodes[i]
        if (isTap || n.clickable || n.role == Role.SLIDER || n.text == null || look.screen.children(i).isNotEmpty()) return n.box
        val page = look.windowBox(i)
        val more = min(n.box.height, page.height / 30)
        return Box(min(page.left, n.box.left), n.box.top - more, maxOf(page.right, n.box.right), n.box.bottom + more)
    }

    private fun wentAlong(i: Int): Boolean {
        val across = abs(to.x - from.x)
        val up = abs(to.y - from.y)
        val box = nodes[i].box
        val face = look.face(i)
        val isUpright = box.height > box.width || listOf(face.text, face.description, face.label).any(Slides::goesUp)
        return if (isUpright) up > across && up * 10 >= look.area.height else across > up && across * 4 >= look.area.width
    }

    /** The part of a slider that is found again in a run: what the app says can be pressed, or else its words. */
    fun sign(i: Int): Int {
        val own = (sequenceOf(i) + look.screen.below(i)).firstOrNull { Slides.says(nodes[it].text) || Slides.says(nodes[it].description) }
        val beside = look.face(i).label?.let { label -> nodes.indices.firstOrNull { look.visible(it) && nodes[it].text == label } }
        val words = own ?: beside ?: i
        return look.pressable(words) ?: words
    }

    // ---- Things that are pressed ------------------------------------------------------------------------------------

    /** Everything that may be pressed by this finger. */
    val buttons: List<Int>
        get() = if (isTap) under() else nodes.indices.filter { i -> isThere(i) && points.any { it.isOn(i) } && mayPress(i) }

    /** Without a move: the deepest thing at this place, and what it lies in. */
    private fun under(): List<Int> {
        val deepest = look.at(from.x, from.y) ?: return emptyList()
        val pressed = look.pressedAt(from.x, from.y) ?: deepest
        return (look.screen.upwards(deepest) + pressed).distinct().filter { nodes[it].clickable || look.screen.children(it).isEmpty() }.toList()
    }

    private fun mayPress(i: Int): Boolean {
        val stays = from.isOn(i) && to.isOn(i)
        return when {
            // Only words. Nobody said that they can be pressed, but a finger that stays on them would do it.
            !nodes[i].clickable -> stays && look.screen.children(i).isEmpty() && look.at(from.x, from.y) == i && look.pressable(i) == null

            goesAlong(i) -> false

            isRow(i) -> stays

            else -> true
        }
    }

    /** It moves with the finger instead of being pressed: the list, what the list lies in, and a page that fills it. */
    private fun goesAlong(i: Int): Boolean {
        val m = moved ?: return false
        if (i == m || look.screen.isAbove(i, m)) return true
        return look.screen.isAbove(m, i) && (nodes[i].box.intersect(nodes[m].box)?.area ?: 0) * 10 >= nodes[m].box.area * 7
    }

    /** A row of the list that is scrolled. "Pay" stays a button, also in a list. */
    private fun isRow(i: Int): Boolean = nodes[i].role != Role.BUTTON && look.rowOf(i)?.let { (list, row) -> list == moved && look.isWholeRow(i, row) } == true

    private companion object {
        const val STEP = 10f
    }
}
