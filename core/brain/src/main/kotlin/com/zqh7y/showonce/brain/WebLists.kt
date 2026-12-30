package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import kotlin.math.abs

/**
 * Many web pages show people, chats or offers as links below each other and never say that this is a list. Then "Anna, where are you?,
 * 15:21" was a button with a long name, that is called something else tomorrow. Some toolkits draw such a page in an app as well, and tell
 * only that it can be scrolled. So the box around them is made a list here, once, for everybody who looks at the page.
 */
internal object WebLists {
    private const val ROWS = 3

    fun named(raw: Screen): Screen {
        val s = gathered(worded(raw))
        if (s.nodes.none { it.role == Role.WEB || it.scrollable && it.role in plain }) return s
        val inWeb = BooleanArray(s.nodes.size)
        val kids = HashMap<Int, MutableList<Int>>()
        // Parents always come before their children.
        for ((i, n) in s.nodes.withIndex()) {
            inWeb[i] = n.role == Role.WEB || n.parent >= 0 && inWeb[n.parent]
            val isHeap = n.parent >= 0 && s.nodes[n.parent].let { it.scrollable && it.role in plain }
            if ((inWeb[i] || isHeap) && n.visible && !n.box.isEmpty) kids.getOrPut(n.parent) { ArrayList() } += i
        }
        val lists = kids.filter { (box, rows) ->
            box >= 0 && s.nodes[box].role in plain && rows.size >= ROWS && if (inWeb[box]) isList(s, rows) else isHeapOfRows(s, box, rows)
        }.keys
        return if (lists.isEmpty()) s else s.copy(nodes = s.nodes.mapIndexed { i, n -> if (i in lists) n.copy(role = Role.LIST) else n })
    }

    /**
     * In some rows the part that takes the press is empty, and the words lie beside it and on top of it. They take no press of their own, so
     * a finger on them lands in the row, and they belong to it.
     */
    private fun worded(s: Screen): Screen {
        val moved = HashMap<Int, Int>()
        for (i in 0 until s.nodes.size - 1) {
            val n = s.nodes[i]
            val w = s.nodes[i + 1]
            // What comes right after it and isn't in it has the same parent. So the order stays as it was.
            if (!n.clickable || n.editable || !n.visible || w.parent != n.parent || n.box.height * ROWS >= s.height || !saysNothing(n)) continue
            if (n.box.intersect(w.box) != w.box || w.box.area * 2 < n.box.area) continue
            val all = sequenceOf(i + 1) + s.below(i + 1)
            if (all.none { !s.nodes[it].text.isNullOrBlank() } ||
                all.any { k -> s.nodes[k].let { it.clickable || it.checkable || it.editable || it.scrollable } }
            ) {
                continue
            }
            moved[i + 1] = i
        }
        return if (moved.isEmpty()) s else s.copy(nodes = s.nodes.mapIndexed { i, n -> moved[i]?.let { n.copy(parent = it) } ?: n })
    }

    private fun saysNothing(n: Node): Boolean = n.text.isNullOrBlank() && n.description.isNullOrBlank()

    /** A few toolkits lay the rows beside the box they are scrolled in, and not into it. They go where they are seen. */
    private fun gathered(s: Screen): Screen {
        val empty = s.nodes.indices.filter { i -> s.nodes[i].let { it.scrollable && it.visible && it.role in plain } && s.children(i).isEmpty() }
        if (empty.isEmpty()) return s
        val nodes = s.nodes.toMutableList()
        for (e in empty) {
            val box = nodes[e].box
            val beside = (e + 1 until nodes.size).filter { nodes[it].parent == nodes[e].parent }
                .takeWhile { nodes[it].box.let { b -> b.left >= box.left && b.right <= box.right && b.top >= box.top && b.bottom <= box.bottom } }
            if (beside.count { isWide(s, it, e) } >= ROWS) beside.forEach { nodes[it] = nodes[it].copy(parent = e) }
        }
        return s.copy(nodes = nodes)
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

    /** The same in an app: as wide as the page, and each with a name and something more, all in one text or beside each other. */
    private fun isHeapOfRows(s: Screen, box: Int, all: List<Int>): Boolean {
        // "Pinned", "Today" or "Archived" may stand between them.
        val rows = all.filter { isWide(s, it, box) && isFull(s, it) }
        val others = all.filter { it !in rows && (s.nodes[it].clickable || s.below(it).any { k -> s.nodes[k].clickable || s.nodes[k].editable }) }
        if (rows.size < ROWS || others.size * ROWS > rows.size || others.any { !isWide(s, it, box) }) return false
        val first = s.nodes[rows[0]]
        return rows.all { s.nodes[it].role == first.role && s.nodes[it].clickable == first.clickable } &&
            rows.zipWithNext().all { (a, b) -> s.nodes[b].box.centerY > s.nodes[a].box.bottom }
    }

    private fun isWide(s: Screen, row: Int, box: Int): Boolean = s.nodes[row].box.width * 10 >= s.nodes[box].box.width * 8

    private fun isFull(s: Screen, row: Int): Boolean {
        val n = s.nodes[row]
        if (n.editable || n.role in plain && !n.clickable && s.children(row).isEmpty()) return false
        val own = (n.text ?: n.description).orEmpty()
        val inside = s.below(row).filter { s.nodes[it].visible }.toList()
        return if (inside.isEmpty()) {
            n.clickable && parts.containsMatchIn(own)
        } else {
            inside.count { k ->
                !(s.nodes[k].text ?: s.nodes[k].description).isNullOrBlank() ||
                    s.nodes[k].checkable ||
                    s.nodes[k].selected
            } >=
                2 &&
                (n.clickable || inside.any { b -> s.nodes[b].clickable && inside.any { it != b && isBeside(s, it, b) } })
        }
    }

    /** In a row the button stands beside the name. On a card it stands below it. */
    private fun isBeside(s: Screen, name: Int, button: Int): Boolean {
        val a = s.nodes[name].box
        val b = s.nodes[button].box
        return !s.nodes[name].clickable && !s.nodes[name].text.isNullOrBlank() && a.centerY in b.top..b.bottom && (a.right <= b.left || b.right <= a.left)
    }

    /** The row itself is pressed, or the only link in it, that fills it. */
    private fun isLink(s: Screen, row: Int): Boolean {
        if (s.nodes[row].clickable) return true
        val link = s.below(row).filter { s.nodes[it].clickable && s.nodes[it].visible }.take(2).toList().singleOrNull() ?: return false
        return s.nodes[link].box.area * 10 >= s.nodes[row].box.area * 7
    }

    private const val SLACK = 8
    private val parts = Regex("\\n|[,;]\\s+")
    private val plain = setOf(Role.GROUP, Role.WEB)
}
