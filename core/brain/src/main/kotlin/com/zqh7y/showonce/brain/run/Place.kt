package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.WindowKind

/** A place was learned where nothing had a name: in a game, on a map, on a drawing. */
internal object Place {
    /** Does something lie there today that wasn't there during the show: a small button, or a window on top of the page? */
    fun isCovered(look: Look, x: Int, y: Int): Boolean {
        val s = look.screen
        val hit = look.at(x, y) ?: return false
        // A web page has names. If it told none during the show, it was slow or failed to, and nobody knows what lay there.
        if (s.nodes[hit].role == Role.WEB || s.upwards(hit).any { s.nodes[it].role == Role.WEB }) return true
        val n = look.pressable(hit) ?: hit
        val apps = s.windows.filter { it.kind == WindowKind.APP }
        val window = s.windows.getOrNull(s.nodes[n].window)
        val onTop = window != null && apps.any { it.layer < window.layer } && window.box.area * 10 < look.area.area * 9
        if (onTop) return true
        val node = s.nodes[n]
        // One big thing that fills the page is the drawing itself, whatever it calls itself today.
        if (!node.clickable || node.box.area * 3 > look.area.area) return false
        return look.face(n).let { it.hasName || it.label != null } || node.viewId != null
    }
}
