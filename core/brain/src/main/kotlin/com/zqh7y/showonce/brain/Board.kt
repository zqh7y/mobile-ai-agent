package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box

/** Looks for a big part of a page that nothing on the page describes. */
internal object Board {
    /** The page is looked at in squares of this many columns and rows. */
    private const val COLUMNS = 12
    private const val ROWS = 24

    /** Three quarters of the width and a third of the height. Smaller ones are only gaps. */
    private const val WIDE = 9
    private const val HIGH = 8

    /** A name and a button or two. */
    private const val FEW = 3

    fun isIn(look: Look): Boolean {
        val area = look.area
        if (area.width < COLUMNS || area.height < ROWS) return false
        val full = Array(ROWS) { BooleanArray(COLUMNS) }
        val nodes = look.screen.nodes
        val described = nodes.indices.filter { look.visible(it) && look.describes(it) }
        for (i in described) full.fill(nodes[i].box, area)
        // Below the last row of most pages there is only empty paper. A page with next to nothing on it is something else.
        val last = if (described.size <= FEW) ROWS else full.indexOfLast { row -> row.any { it } }
        return hasHole(full.take(last))
    }

    /** Whatever says what it is, can be pressed, or moves. */
    private fun Look.describes(i: Int): Boolean {
        val n = screen.nodes[i]
        return n.clickable || n.longClickable || n.checkable || n.editable || n.scrollable || !n.text.isNullOrBlank()
    }

    private fun Array<BooleanArray>.fill(b: Box, area: Box) {
        val rows = (b.top - area.top) * ROWS / area.height..(b.bottom - 1 - area.top) * ROWS / area.height
        val columns = (b.left - area.left) * COLUMNS / area.width..(b.right - 1 - area.left) * COLUMNS / area.width
        for (r in rows) for (c in columns) getOrNull(r)?.let { if (c in it.indices) it[c] = true }
    }

    private fun hasHole(full: List<BooleanArray>): Boolean {
        for (from in 0..COLUMNS - WIDE) {
            var high = 0
            for (row in full) {
                high = if ((from until from + WIDE).none { row[it] }) high + 1 else 0
                if (high == HIGH) return true
            }
        }
        return false
    }
}
