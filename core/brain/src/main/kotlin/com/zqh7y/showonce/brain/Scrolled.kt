package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.WindowKind
import kotlin.math.abs

/** Is this the same page, only moved up or down by a finger? */
internal object Scrolled {
    /** Two lines or more moved by the same way inside one thing that scrolls, or nothing moved at all. */
    fun isOnly(before: Look, now: Look): Boolean {
        if (before.screen.packageName != now.screen.packageName || before.screen.title != now.screen.title || windows(before) != windows(now)) return false
        if (before.screen.cut || now.screen.cut) return false
        if (before.says == now.says) return true
        val was = lines(before)
        val moved = lines(now).mapNotNull { (key, top) -> was[key]?.let { top - it } }
        if (moved.isEmpty()) return false
        // Pages that slide in from below bring other words, and the bars that stay on all pages don't move.
        return moved.filter { it != 0 }.any { by -> moved.count { abs(it - by) <= ROUNDED } >= ENOUGH }
    }

    /** What stands exactly once in a part of the page that scrolls, by where that part is, and how far up it begins. */
    private fun lines(l: Look): Map<Pair<String, String>, Int> {
        val nodes = l.screen.nodes
        val all = nodes.indices.filter { l.visible(it) && !nodes[it].editable }.mapNotNull { i ->
            val said = nodes[i].text ?: nodes[i].description ?: return@mapNotNull null
            val part = l.screen.upwards(i).firstOrNull { it != i && nodes[it].scrollable } ?: return@mapNotNull null
            // What is cut off at the edge begins at the edge, and not where it would begin.
            if (nodes[i].box.top <= nodes[part].box.top || said.isBlank()) return@mapNotNull null
            ("${nodes[part].box}" to said) to nodes[i].box.top
        }
        return all.groupBy({ it.first }, { it.second }).filterValues { it.size == 1 }.mapValues { it.value.single() }
    }

    private fun windows(l: Look) = l.screen.windows.filter { it.kind == WindowKind.APP }.map { it.title to it.box }

    private const val ENOUGH = 2

    /** A page that is drawn larger or smaller moves its lines by parts of a dot. */
    private const val ROUNDED = 2
}
