package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Role
import kotlin.math.abs

/** A drop-down list of the old kind: it shows what is chosen, and the list that opens has that among its lines. */
internal object DropDown {
    /**
     * Which one of [before] was opened? Null when no list came, or when it may be more than one. The chosen word alone proves nothing: it
     * stands on the same page after a press on something else as well, and in a question like "Delete this list?".
     */
    fun opened(before: Look, now: Look): Int? {
        if (before.screen.packageName != now.screen.packageName) return null
        val lines = now.screen.nodes.indices.filter { now.visible(it) && !now.screen.nodes[it].box.isEmpty && said(now, it) != null }
        if (lines.size !in FEWEST..MOST || !isList(now, lines)) return null
        val words = lines.map { said(now, it) }
        val frame = lines.map { now.screen.nodes[it].box }
        val top = frame.minOf { it.top }
        val bottom = frame.maxOf { it.bottom }
        val left = frame.minOf { it.left }
        val right = frame.maxOf { it.right }
        val nodes = before.screen.nodes
        val pickers = nodes.indices.filter { nodes[it].role == Role.PICKER && before.visible(it) }
        // Whatever else the page said is behind the list now.
        val ofPickers = pickers.flatMap { listOf(it) + before.screen.below(it) }.toSet()
        val others = nodes.indices.filter { before.visible(it) && it !in ofPickers }.mapNotNull { said(before, it) }.toSet()
        if (words.any { it in others }) return null
        return pickers.filter { i ->
            val n = nodes[i]
            if (!n.clickable || !n.enabled) return@filter false
            val says = (sequenceOf(i) + before.screen.below(i)).mapNotNull { said(before, it) }.toList()
            // Whatever lies next to it, above or below, or over it. And it is about as wide.
            val isAt =
                n.box.top - n.box.height <= bottom && top <= n.box.bottom + n.box.height && left >= n.box.left - n.box.height &&
                    right <= n.box.right + n.box.width
            says.size == 1 && words.count { it == says[0] } == 1 && isAt
        }.singleOrNull()
    }

    /** Lines of one kind, one below the other, and nothing to press but them. */
    private fun isList(now: Look, lines: List<Int>): Boolean {
        val nodes = now.screen.nodes
        if (nodes.indices.any { now.visible(it) && (nodes[it].role == Role.BUTTON || nodes[it].editable) }) return false
        val boxes = lines.map { nodes[it].box }.sortedBy { it.top }
        val height = boxes.maxOf { it.height }
        // The last one may be cut off.
        return boxes.all { abs(it.left - boxes[0].left) <= SLACK } &&
            boxes.zipWithNext().all { (a, b) -> b.top >= a.bottom - SLACK && b.top - a.bottom <= height } &&
            boxes.dropLast(1).drop(1).all { it.height * 2 >= height }
    }

    private fun said(look: Look, i: Int): String? = look.screen.nodes[i].text?.let(Clean::text)?.takeIf(String::isNotEmpty)

    private const val FEWEST = 2
    private const val MOST = 40
    private const val SLACK = 24
}
