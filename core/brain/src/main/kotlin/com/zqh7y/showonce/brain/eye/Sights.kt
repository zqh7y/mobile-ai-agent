package com.zqh7y.showonce.brain.eye

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Face
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Sight
import kotlin.math.abs
import kotlin.math.min

/** Describes the things of a page the way the small net wants them. */
internal class Sights(private val look: Look, private val hash: WordHash) {
    private val s = look.screen

    /** Everything that could be pressed or filled in. */
    val things: List<Int> = s.nodes.indices.filter(::isThing)

    /** Something to read, and everything around it. */
    private class Line(val node: Int, val box: Box, val above: IntArray)

    private val texts: List<Line> by lazy(LazyThreadSafetyMode.NONE) {
        s.nodes.indices.filter { j -> look.visible(j) && s.nodes[j].let { !it.password && !it.editable && !(it.text ?: it.description).isNullOrBlank() } }
            .map { j -> Line(j, s.nodes[j].box, s.upwards(j).drop(1).toList().toIntArray()) }
    }

    // Each of these lines stands beside many things, and reading one takes a while.
    private val names = HashMap<Int, String>()
    private val lines = HashMap<Int, Long>()
    private val read = HashMap<String, List<Long>>()
    private val called: Map<String, List<Int>> by lazy(LazyThreadSafetyMode.NONE) { things.groupBy(::nameOf) }

    fun nameOf(i: Int): String = names.getOrPut(i) { name(look.face(i)) }

    private fun isThing(i: Int): Boolean = s.nodes[i].let { n ->
        (n.clickable || n.longClickable || n.checkable || n.editable) && look.inApp(i) && look.visible(i) && !n.box.isEmpty
    }

    fun of(i: Int): Sight {
        val n = s.nodes[i]
        val c = n.box
        val around = around(i)
        val row = look.rowOf(i)
        return Sight(
            words = look.face(i).let { f -> listOfNotNull(f.text, f.description, f.hint, f.label) }.distinct().flatMap(::words).distinct().take(MOST_WORDS),
            near = around.near.map { j -> lines.getOrPut(j) { line(said(j)) } },
            left = around.left.words(),
            right = around.right.words(),
            above = around.above.words(),
            below = around.below.words(),
            row = row?.second?.takeIf { it != i }?.let { words(look.face(it).name) }.orEmpty(),
            holder = s.upwards(i).drop(1).firstNotNullOfOrNull { s.nodes[it].viewId }?.let(hash::of),
            x = c.centerX / s.width.toFloat(),
            y = c.centerY / s.height.toFloat(),
            fromBottom = 1 - c.bottom / s.height.toFloat(),
            width = c.width / s.width.toFloat(),
            height = c.height / s.height.toFloat(),
            path = s.upwards(i).map { s.nodes[it].role.ordinal * BROTHERS + min(s.nodes[it].child, BROTHERS - 1) }.take(DEEP).toList(),
            place = row?.let { (list, r) -> s.children(list).indexOf(r) } ?: -1,
            order = things.count { it < i && s.nodes[it].role == n.role },
            things = things.size,
            twins = twins(i),
            can = listOf(n.clickable, n.longClickable, n.checkable, n.editable, n.enabled, n.selected)
                .foldIndexed(0) { b, all, yes -> if (yes) all or (1 shl b) else all },
        )
    }

    /** So many others have the same name. The frame around a button and the word on it are the button itself. */
    fun twins(i: Int): Int {
        val name = nameOf(i)
        if (name.isEmpty()) return 0
        return called[name].orEmpty().count { it != i && !s.isAbove(it, i) && !s.isAbove(i, it) }
    }

    private fun said(j: Int): String = s.nodes[j].let { it.text ?: it.description }.orEmpty()

    private fun Line?.words(): List<Long> = this?.let { words(said(it.node)) }.orEmpty()

    private class Around(val near: List<Int>, val left: Line?, val right: Line?, val above: Line?, val below: Line?)

    /**
     * The [NEAR] lines nearest to it, and the next one on each side. Of two that are as near it is the first one on the page. On a long page
     * this is asked for hundreds of things with hundreds of lines around them, so it goes over the lines only once.
     */
    private fun around(i: Int): Around {
        val c = s.nodes[i].box
        val x = c.centerX
        val y = c.centerY
        val own = s.upwards(i).toSet()
        val isEmpty = s.children(i).isEmpty()
        val near = IntArray(NEAR)
        val far = IntArray(NEAR) { Int.MAX_VALUE }
        var left: Line? = null
        var right: Line? = null
        var above: Line? = null
        var below: Line? = null
        for (t in texts) {
            if (t.node in own || !isEmpty && i in t.above) continue
            val b = t.box
            val d = abs(b.centerX - x) + 2 * abs(b.centerY - y)
            if (d < far[NEAR - 1]) {
                var k = NEAR - 1
                while (k > 0 && far[k - 1] > d) {
                    far[k] = far[k - 1]
                    near[k] = near[k - 1]
                    k--
                }
                far[k] = d
                near[k] = t.node
            }
            if (b.top < c.bottom && b.bottom > c.top) {
                if (b.centerX < x && b.right > (left?.box?.right ?: Int.MIN_VALUE)) left = t
                if (b.centerX > x && b.left < (right?.box?.left ?: Int.MAX_VALUE)) right = t
            }
            if (b.left < c.right && b.right > c.left) {
                if (b.bottom <= y && b.bottom > (above?.box?.bottom ?: Int.MIN_VALUE)) above = t
                if (b.top >= y && b.top < (below?.box?.top ?: Int.MAX_VALUE)) below = t
            }
        }
        return Around(near.take(far.count { it != Int.MAX_VALUE }), left, right, above, below)
    }

    /** A text that is only a number, a price or an hour counts as just that. */
    private fun words(t: String?): List<Long> =
        if (t.isNullOrBlank()) emptyList() else read.getOrPut(t) { hash.words(look.plain(t)).take(MOST_WORDS).ifEmpty { listOf(hash.of(NUMBER)) } }

    private fun line(t: String): Long = hash.line(look.plain(t)) ?: hash.of(NUMBER)

    companion object {
        private const val NEAR = 6
        private const val MOST_WORDS = 12
        private const val DEEP = 12
        private const val BROTHERS = 64
        private const val NUMBER = "#"

        /** What a person would call it. */
        fun name(f: Face): String = Clean.text(f.title ?: f.name).take(120)
    }
}
