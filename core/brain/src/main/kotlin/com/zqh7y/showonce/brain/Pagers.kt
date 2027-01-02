package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role
import kotlin.math.abs

/** Pages that lie side by side, and a finger or an arrow next to them turns them. */
internal object Pagers {
    /** Another page of a big pager is open. A small one goes on by itself, so it says nothing about the finger. */
    fun turned(before: Look, now: Look): Boolean {
        if (before.screen.packageName != now.screen.packageName) return false
        val a = pager(before) ?: return false
        val b = pager(now) ?: return false
        val x = before.screen.nodes[a]
        val y = now.screen.nodes[b]
        if (x.viewId != y.viewId || x.box != y.box) return false
        val old = wordsIn(before, a)
        val new = wordsIn(now, b)
        return old.isNotEmpty() && new.isNotEmpty() && old.none { it in new }
    }

    /** "New game" below the pager, or "Choose" on each of its pages: the same button was there before the pager was turned. */
    fun hadSame(before: Look, now: Look, node: Int): Boolean {
        val n = now.screen.nodes[node]
        val name = now.face(node).name
        if (n.viewId == null && name == null) return false
        return before.screen.nodes.indices.any { i ->
            val o = before.screen.nodes[i]
            before.visible(i) && o.role == n.role && o.viewId == n.viewId && before.face(i).name == name
        }
    }

    /** What lay at the edge is somewhere else now with the same words, and this came into view with it. */
    fun cameWithSheet(before: Look, now: Look, node: Int): Boolean {
        if (before.screen.packageName != now.screen.packageName || before.screen.title != now.screen.title || hadSame(before, now, node)) return false
        val stood = before.screen.nodes.indices.filter { before.visible(it) && !before.screen.nodes[it].text.isNullOrBlank() }
            .groupBy { before.screen.nodes[it].text to before.screen.nodes[it].viewId }.filter { it.value.size == 1 }
            .mapValues { before.screen.nodes[it.value[0]].box }
        val shifts = now.screen.nodes.filter { it.visible }.mapNotNull { n -> stood[n.text to n.viewId]?.let { n.box.centerY - it.centerY } }
        return shifts.any { abs(it) * LOW > now.screen.height }
    }

    private fun pager(l: Look): Int? = l.screen.nodes.indices.filter { i ->
        l.screen.nodes[i].role == Role.PAGER && l.visible(i) && l.screen.nodes[i].box.area * LEAST > l.area.area
    }.singleOrNull()

    private fun wordsIn(l: Look, pager: Int): Set<String> {
        val box = l.screen.nodes[pager].box
        return l.screen.below(pager).filter { l.visible(it) && l.screen.nodes[it].box.centerX in box.left..box.right }
            .mapNotNull { l.screen.nodes[it].text ?: l.screen.nodes[it].description }.toSet()
    }

    /** Pictures that change by themselves take a smaller part of the page than this. */
    private const val LEAST = 3

    /** A sheet moves at least this part of the page. */
    private const val LOW = 10
}
