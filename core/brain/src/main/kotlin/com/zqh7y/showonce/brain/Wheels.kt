package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import kotlin.math.abs

/** Wheels for a time, a date or a number. A finger turns them, and what ends up in the middle is chosen. */
internal object Wheels {
    /** The wheel under this thing. A calendar or a drop-down list is none. */
    fun at(l: Look, node: Int): Int? = l.screen.upwards(node).firstOrNull { isWheel(l, it) }

    /** The wheel of [before] that stands at another value [now]. Null when there is none, or more than one. */
    fun turned(before: Look, now: Look): Int? = before.screen.nodes.indices.filter { isWheel(before, it) && isTurned(before, it, now) }.singleOrNull()

    /** The same wheel as [wheel] stands at another value now. */
    fun isTurned(before: Look, wheel: Int, now: Look): Boolean {
        val w = same(before, wheel, now) ?: return false
        val old = value(before, wheel)?.let { before.screen.nodes[it].text } ?: return false
        return value(now, w)?.let { now.screen.nodes[it].text != old } == true
    }

    fun same(before: Look, wheel: Int, now: Look): Int? {
        val a = before.screen.nodes[wheel]
        if (before.screen.packageName != now.screen.packageName || before.screen.title != now.screen.title) return null
        return now.screen.nodes.indices.firstOrNull { i ->
            val b = now.screen.nodes[i]
            b.viewId == a.viewId && b.box == a.box && b.role == a.role && isWheel(now, i)
        }
    }

    /** What stands in the middle. */
    fun value(l: Look, wheel: Int): Int? {
        val box = l.screen.nodes[wheel].box
        return words(l, wheel).minByOrNull { abs(l.screen.nodes[it].box.centerY - box.centerY) }
            ?.takeIf { l.screen.nodes[it].box.let { b -> box.centerY in b.top..b.bottom } }
    }

    /** What stands on a wheel says nothing, so the one at the same place counts. */
    fun find(l: Look, m: Mark): Int? {
        if (m.pressable || listOf(m.title, m.text, m.description).any { it != null }) return null
        return l.screen.nodes.indices.filter { i ->
            val n = l.screen.nodes[i]
            n.role == m.role && n.viewId == m.viewId && m.place.centerX * l.screen.width in n.box.left.toFloat()..n.box.right.toFloat() && isWheel(l, i)
        }.minByOrNull { abs(l.screen.nodes[it].box.centerY - m.place.centerY * l.screen.height) }
    }

    fun isWheel(l: Look, i: Int): Boolean {
        val n = l.screen.nodes[i]
        if (!l.visible(i) || n.box.height * LOW > l.screen.height) return false
        if (n.role != Role.PICKER && n.role != Role.LIST && !n.scrollable) return false
        val words = words(l, i)
        if (words.size !in ROWS || !areBelowEachOther(l.screen, words)) return false
        // Beside the hours a wheel can also say "AM" or "March".
        return n.role == Role.PICKER || isNumbers(l, words) || l.screen.nodes.indices.any { k ->
            val o = l.screen.nodes[k]
            k != i && o.role == n.role && o.scrollable == n.scrollable && o.box.top == n.box.top && o.box.bottom == n.box.bottom && o.box.left != n.box.left &&
                l.visible(k) && words(l, k).let { it.size in ROWS && areBelowEachOther(l.screen, it) && isNumbers(l, it) }
        }
    }

    private fun isNumbers(l: Look, words: List<Int>) = words.all { i -> l.screen.nodes[i].text.orEmpty().let { it.length <= DIGITS && it.all(Char::isDigit) } }

    private fun words(l: Look, i: Int): List<Int> =
        l.screen.below(i).filter { l.visible(it) && !l.screen.nodes[it].text.isNullOrBlank() }.toList()

    private fun areBelowEachOther(s: Screen, words: List<Int>): Boolean {
        val boxes = words.map { s.nodes[it] }.sortedBy { it.box.top }
        return boxes.all { abs(it.box.centerX - boxes[0].box.centerX) <= s.width / SAME_COLUMN } &&
            boxes.zipWithNext().all { (a: Node, b: Node) -> b.box.centerY >= a.box.bottom }
    }

    /** A wheel is at most this part of the page. */
    private const val LOW = 3
    private const val DIGITS = 4
    private const val SAME_COLUMN = 50
    private val ROWS = 2..7
}
