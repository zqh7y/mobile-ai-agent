package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role
import kotlin.math.abs

/**
 * A little picture with its own name inside a much bigger button: "Decrease BPM" beside the number that opens a page. Some apps let it take the
 * finger, and nothing says so. A finger on that very spot does what it did in the show, whoever takes it.
 */
internal object Inner {
    /** In a row it is the row that counts, whatever little sign the finger met. */
    fun isOne(l: Look, i: Int): Boolean {
        val n = l.screen.nodes[i]
        if (n.clickable || n.editable || n.checkable || !l.visible(i) || n.description.isNullOrBlank() || !n.text.isNullOrBlank()) return false
        val outer = l.pressable(i) ?: return false
        val big = l.screen.nodes[outer]
        // The picture on a tab only says where it leads.
        if (big.editable || big.checkable || big.selected || big.role == Role.TAB || l.rowOf(i) != null || big.box.area < n.box.area * BIG) return false
        // The name of the button itself is often written on its picture.
        val name = l.face(outer).name
        if (name.isNullOrBlank() || Clean.text(name) == Clean.text(n.description)) return false
        val words = l.screen.below(outer).filter { !l.screen.nodes[it].text.isNullOrBlank() }.map { l.screen.nodes[it].box }.toList()
        // A picture right above the word belongs to it.
        return words.isNotEmpty() && words.none { abs(it.centerX - n.box.centerX) <= n.box.width / 2 && it.top >= n.box.centerY }
    }

    private const val BIG = 6
}
