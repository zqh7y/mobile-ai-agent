package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import kotlin.math.abs

/**
 * Many web pages show people, chats or offers as links below each other and never say that this is a list. Then "Anna, where are you?,
 * 15:21" was a button with a long name, that is called something else tomorrow. So the box around them is made a list here, once, for
 * everybody who looks at the page.
 */
internal object WebLists {
    private const val ROWS = 3

    fun named(s: Screen): Screen {
        if (s.nodes.none { it.role == Role.WEB }) return s
        val inWeb = BooleanArray(s.nodes.size)
        val kids = HashMap<Int, MutableList<Int>>()
        // Parents always come before their children.
        for ((i, n) in s.nodes.withIndex()) {
            inWeb[i] = n.role == Role.WEB || n.parent >= 0 && inWeb[n.parent]
            if (inWeb[i] && n.visible && !n.box.isEmpty) kids.getOrPut(n.parent) { ArrayList() } += i
        }
        val lists = kids.filter { (box, rows) -> box >= 0 && s.nodes[box].role in plain && rows.size >= ROWS && isList(s, rows) }.keys
        return if (lists.isEmpty()) s else s.copy(nodes = s.nodes.mapIndexed { i, n -> if (i in lists) n.copy(role = Role.LIST) else n })
    }

    /** All of the same kind and width, one below the other, and each a link with several things written in it. */
    private fun isList(s: Screen, rows: List<Int>): Boolean {
        val first = s.nodes[rows[0]]
        return rows.all { r ->
            val n = s.nodes[r]
            n.role == first.role && abs(n.box.left - first.box.left) <= SLACK && abs(n.box.width - first.box.width) <= SLACK && isLink(s, r) &&
                s.below(r).count { !s.nodes[it].text.isNullOrBlank() } >= 2
        } && rows.zipWithNext().all { (a, b) -> s.nodes[b].box.centerY > s.nodes[a].box.bottom }
    }

    /** The row itself is pressed, or the only link in it, that fills it. */
    private fun isLink(s: Screen, row: Int): Boolean {
        if (s.nodes[row].clickable) return true
        val link = s.below(row).filter { s.nodes[it].clickable && s.nodes[it].visible }.take(2).toList().singleOrNull() ?: return false
        return s.nodes[link].box.area * 10 >= s.nodes[row].box.area * 7
    }

    private const val SLACK = 8
    private val plain = setOf(Role.GROUP, Role.WEB)
}
