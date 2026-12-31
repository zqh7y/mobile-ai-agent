package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen

/**
 * In some lists what takes the press is an empty sheet, and the name, the hour and the last message lie on it as pieces of the list itself. For a
 * person each sheet is a row with those words in it. Without that the last message is taken for the name.
 */
internal object Sheets {
    fun joined(s: Screen): Screen {
        val to = HashMap<Int, Int>()
        for (list in s.nodes.indices) {
            if (!s.nodes[list].role.holdsRows) continue
            val all = s.children(list)
            // A button on it belongs to a post or a card, and there the words around the button tell which one it is.
            val sheets = all.filter { c -> isSheet(s, c, list) && all.none { k -> k != c && s.nodes[k].clickable && s.nodes[c].box.contains(s.nodes[k].box) } }
            if (sheets.size < 2) continue
            val own = sheets.associateWith { c -> all.filter { k -> k > c && lies(s.nodes[k], s.nodes[c]) } }
            // Not where anything lies on two of them.
            if (own.values.sumOf { it.size } != own.values.flatten().toSet().size || own.values.count { p -> p.any { s.nodes[it].text != null } } < 2) continue
            own.forEach { (c, pieces) -> pieces.forEach { to[it] = c } }
        }
        return if (to.isEmpty()) s else s.copy(nodes = s.nodes.mapIndexed { i, n -> to[i]?.let { n.copy(parent = it) } ?: n })
    }

    /** What lies on an empty sheet and can't be pressed itself is what is written on it, and covers nothing. */
    fun isWrittenOn(s: Screen, sheet: Int, i: Int): Boolean {
        val n = s.nodes[sheet]
        return isEmpty(s, sheet) && n.parent >= 0 && s.isAbove(n.parent, i) && lies(s.nodes[i], n) && s.below(i).none { s.nodes[it].clickable }
    }

    private fun isSheet(s: Screen, i: Int, list: Int): Boolean {
        val b = s.nodes[i].box
        return s.nodes[i].visible && isEmpty(s, i) && b.width * 10 >= s.nodes[list].box.width * 6 && b.height * 3 < s.height
    }

    private fun isEmpty(s: Screen, i: Int): Boolean =
        s.nodes[i].let { it.clickable && !it.editable && it.text.isNullOrBlank() && it.description.isNullOrBlank() } && s.children(i).isEmpty()

    private fun lies(n: Node, on: Node): Boolean = !n.clickable && !n.editable && n.window == on.window && !n.box.isEmpty && on.box.contains(n.box)
}
