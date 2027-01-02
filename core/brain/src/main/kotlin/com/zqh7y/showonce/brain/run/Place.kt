package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.isInWeb
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind

/** A place was learned where nothing had a name: in a game, on a map, on a drawing. */
internal object Place {
    /** Not one word and nothing to press: a drawing, or an app that is still loading. */
    fun isUntold(look: Look): Boolean = look.screen.nodes.none { it.visible && (it.clickable || !it.text.isNullOrBlank() || !it.description.isNullOrBlank()) }

    /** A web page, and not one word of it is there. */
    fun isEmptyWeb(look: Look): Boolean = look.screen.nodes.let { all ->
        all.any { it.role == Role.WEB } && all.none { it.visible && (!it.text.isNullOrBlank() || !it.description.isNullOrBlank()) }
    }

    /** One picture, and nearly nothing else on the page: "Break Through game". Its name says nothing about where the finger was. */
    fun isPicture(l: Look, node: Int): Boolean = l.screen.nodes[node].let { n ->
        n.role == Role.IMAGE && l.screen.children(node).isEmpty() && n.box.area * 5 > l.area.area * 4 && l.rowOf(node) == null
    }

    /** The finger was on a drawing: big, and nothing on it has a name. What it does there depends on the place alone. */
    fun isDrawing(l: Look, node: Int): Boolean {
        if (isPicture(l, node)) return true
        val n = l.screen.nodes[node]
        return n.box.area * 3 > l.area.area && n.text.isNullOrBlank() && !n.editable && !n.scrollable && n.role != Role.SLIDER &&
            l.screen.children(node).none { l.screen.nodes[it].visible } && !l.screen.isInWeb(node)
    }

    /** A small thing on a map or a drawing that says what it is. */
    private fun isOnDrawing(look: Look, i: Int): Boolean = look.screen.upwards(i).drop(1).any { up ->
        val n = look.screen.nodes[up]
        n.parent >= 0 && n.box.area * 3 > look.area.area && !n.description.isNullOrBlank()
    }

    /** A window that takes more than one part in so many of the page is no little sign beside a game. */
    private const val LARGE = 4

    /** It fills the page, with its buttons inside. Only what stands in it has a name, and that is another one with the next film. */
    fun isFilm(look: Look, i: Int): Boolean = look.screen.nodes[i].let { n ->
        n.text.isNullOrBlank() && n.description.isNullOrBlank() && !n.editable && n.box.area * 3 > look.area.area * 2 &&
            look.screen.below(i).any { look.screen.nodes[it].clickable }
    }

    /** Does something lie there today that wasn't there during the show: a small button, or a window on top of the page? */
    fun isCovered(look: Look, x: Int, y: Int, twice: Boolean = false): Boolean {
        val s = look.screen
        val hit = look.at(x, y) ?: return false
        if (look.isAdvert(hit)) return true
        if (isPicture(look, hit)) return false
        // A web page has names. If it told none during the show, it was slow or failed to, and nobody knows what lay there.
        if (s.isInWeb(hit)) return true
        val n = look.pressable(hit) ?: hit
        val apps = s.windows.filter { it.kind == WindowKind.APP }
        val window = s.windows.getOrNull(s.nodes[n].window)
        fun says(w: WindowInfo) = s.nodes.indices.any { s.windows.getOrNull(s.nodes[it].window) === w && look.visible(it) && !s.nodes[it].text.isNullOrBlank() }
        // A game tells nothing. What lies over all of it and has words is no part of it, and below a sheet it doesn't take a finger.
        val isOver = window != null && apps.any { it.layer < window.layer } && (window.box.area * 10 < look.area.area * 9 || says(window))
        if (isOver || window != null && apps.any { it.layer > window.layer && it.box.area * LARGE > look.area.area && says(it) }) return true
        // Two taps are for the film itself, wherever its buttons lie today.
        if (twice && isFilm(look, n) && s.nodes[hit].let { it.text.isNullOrBlank() && it.description.isNullOrBlank() }) return false
        val node = s.nodes[n]
        val face = look.face(n)
        // One big thing that fills the page is the drawing itself, whatever it calls itself today. A big button and an ad aren't.
        if (node.box.area * 3 > look.area.area) {
            return node.clickable && (s.children(n).any { s.nodes[it].visible } || !node.text.isNullOrBlank() || node.role == Role.BUTTON && face.hasName)
        }
        if (isOnDrawing(look, n)) return node.clickable && (face.hasName || face.label != null || node.viewId != null)
        return node.clickable || !node.text.isNullOrBlank() || !node.description.isNullOrBlank()
    }
}
