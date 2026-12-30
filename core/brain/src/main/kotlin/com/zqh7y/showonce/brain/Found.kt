package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Node

/** What stands around a row that came up while something was typed to find it. */
internal object Found {
    /** "Everybody else" above the rows: the next line over this one that is no row, is no button and stands below what was typed. */
    fun heading(look: Look, node: Int): String? {
        val nodes = look.screen.nodes
        val row = look.rowOf(node)?.second ?: node
        val box = nodes[row].box
        val field =
            nodes.indices.filter {
                nodes[it].editable && !nodes[it].text.isNullOrBlank() && look.visible(it) && nodes[it].box.bottom <= box.top
            }.maxOfOrNull { nodes[it].box.bottom }
                ?: return null
        return nodes.indices.filter { i ->
            val b = nodes[i].box
            look.visible(i) && !nodes[i].editable && says(nodes[i])?.any(Char::isLetter) == true && look.pressable(i) == null && b.top >= field &&
                b.bottom <= box.top &&
                b.left < box.right && b.right > box.left && nodes[i].window == nodes[row].window
        }.maxByOrNull { nodes[it].box.bottom }?.let { says(nodes[it]) }
    }

    /** Some apps draw everything themselves, and only say what it is. */
    private fun says(n: Node): String? = n.text?.ifBlank { null } ?: n.description?.ifBlank { null }
}
