package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Role

/** A drop-down list of the old kind: it shows what is chosen, and the list that opens has that among its lines. */
internal object DropDown {
    /** Which one of [before] was opened? Null when no list came, or when it may be more than one. */
    fun opened(before: Look, now: Look): Int? {
        if (before.screen.packageName != now.screen.packageName) return null
        val list = now.screen
        val lines = list.nodes.indices.filter { now.visible(it) }.mapNotNull { i -> list.nodes[i].text?.let(Clean::text)?.takeIf(String::isNotEmpty) }
        if (lines.size !in FEWEST..MOST) return null
        val frame = list.nodes.filter { it.visible && !it.box.isEmpty && it.text != null }.map { it.box }
        val top = frame.minOf { it.top }
        val bottom = frame.maxOf { it.bottom }
        val nodes = before.screen.nodes
        return nodes.indices.filter { i ->
            val n = nodes[i]
            if (n.role != Role.PICKER || !n.clickable || !n.enabled || !before.visible(i)) return@filter false
            val says = (sequenceOf(i) + before.screen.below(i)).mapNotNull { nodes[it].text?.let(Clean::text)?.takeIf(String::isNotEmpty) }.toList()
            // Whatever lies next to it, above or below, or over it.
            val isAt = n.box.top - n.box.height <= bottom && top <= n.box.bottom + n.box.height && frame.any { it.left < n.box.right && n.box.left < it.right }
            says.size == 1 && lines.count { it == says[0] } == 1 && isAt
        }.singleOrNull()
    }

    private const val FEWEST = 2
    private const val MOST = 40
}
