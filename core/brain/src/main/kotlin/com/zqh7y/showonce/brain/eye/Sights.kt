package com.zqh7y.showonce.brain.eye

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Face
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Sight
import kotlin.math.abs
import kotlin.math.min

/** Describes the things of a page the way the small net wants them. */
internal class Sights(private val look: Look, private val hash: WordHash) {
    private val s = look.screen

    /** Everything that could be pressed or filled in. */
    val things: List<Int> = s.nodes.indices.filter(::isThing)

    private val texts: List<Int> by lazy(LazyThreadSafetyMode.NONE) {
        s.nodes.indices.filter { j -> look.visible(j) && s.nodes[j].let { !it.password && !it.editable && !(it.text ?: it.description).isNullOrBlank() } }
    }

    private fun isThing(i: Int): Boolean = s.nodes[i].let { n ->
        (n.clickable || n.longClickable || n.checkable || n.editable) && look.inApp(i) && look.visible(i) && !n.box.isEmpty
    }

    fun of(i: Int): Sight {
        val n = s.nodes[i]
        val c = n.box
        val around = texts.filter { it != i && !s.isAbove(i, it) && !s.isAbove(it, i) }
        fun box(j: Int) = s.nodes[j].box
        val level = around.filter { box(it).top < c.bottom && box(it).bottom > c.top }
        val over = around.filter { box(it).left < c.right && box(it).right > c.left }
        val row = look.rowOf(i)
        val name = name(look.face(i))
        return Sight(
            words = look.face(i).let { f -> listOfNotNull(f.text, f.description, f.hint, f.label) }.distinct().flatMap(::words).distinct().take(MOST_WORDS),
            near = around.sortedBy { j -> abs(box(j).centerX - c.centerX) + 2 * abs(box(j).centerY - c.centerY) }.take(NEAR).map { line(said(it)) },
            left = level.filter { box(it).centerX < c.centerX }.maxByOrNull { box(it).right }.words(),
            right = level.filter { box(it).centerX > c.centerX }.minByOrNull { box(it).left }.words(),
            above = over.filter { box(it).bottom <= c.centerY }.maxByOrNull { box(it).bottom }.words(),
            below = over.filter { box(it).top >= c.centerY }.minByOrNull { box(it).top }.words(),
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
        val name = name(look.face(i))
        if (name.isEmpty()) return 0
        return things.count { it != i && !s.isAbove(it, i) && !s.isAbove(i, it) && name(look.face(it)) == name }
    }

    private fun said(j: Int): String = s.nodes[j].let { it.text ?: it.description }.orEmpty()

    private fun Int?.words(): List<Long> = this?.let { words(said(it)) }.orEmpty()

    /** A text that is only a number, a price or an hour counts as just that. */
    private fun words(t: String?): List<Long> = if (t.isNullOrBlank()) emptyList() else hash.words(t).take(MOST_WORDS).ifEmpty { listOf(hash.of(NUMBER)) }

    private fun line(t: String): Long = hash.line(t) ?: hash.of(NUMBER)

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
