package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role

/** Bread, milk and cheese with a box to tick, and nothing on the page that a list doesn't have. */
internal object ShoppingPage {
    /** Something this high is no line of a list any more. */
    private const val LINES = 5
    private val around = setOf(
        Meaning.BACK, Meaning.CANCEL, Meaning.CLOSE, Meaning.HELP, Meaning.EDIT, Meaning.REMOVE, Meaning.DELETE, Meaning.SETTINGS, Meaning.HOME,
        Meaning.PROFILE, Meaning.SEARCH, Meaning.SHARE, Meaning.COPY,
        Meaning.LESS, Meaning.MORE, Meaning.MENU, Meaning.OPTIONS, Meaning.INFO, Meaning.SORT, Meaning.SHOW, Meaning.HIDE, Meaning.EXPAND, Meaning.COLLAPSE,
    )

    fun isList(look: Look, node: Int, names: List<String>): Boolean {
        if (!isTick(look, node) && !means(names, setOf(Meaning.ADD)) && !means(names, around)) return false
        val s = look.screen
        val window = s.nodes[node].window
        val top = look.windowBox(node).let { it.top + it.height * 0.14f }
        val all = s.nodes.indices.filter { s.nodes[it].window == window && look.visible(it) && (s.nodes[it].clickable || s.nodes[it].checkable) }
        val known = all.filter { isTick(look, it) || means(look.namesOf(it), setOf(Meaning.ADD)) }
        return known.isNotEmpty() && all.all { i ->
            i in known || s.nodes[i].box.top < top || s.nodes[i].role == Role.TAB || !look.face(i).hasName && look.namesOf(i).all(String::isBlank) ||
                means(look.namesOf(i), around) || s.upwards(i).any { it in known }
        }
    }

    private fun means(names: List<String>, what: Set<Meaning>): Boolean = names.any { it.isNotBlank() } && names.filter { it.isNotBlank() }.all { n ->
        Label(Clean.text(n)).reading.meanings.let { m -> m.isNotEmpty() && m.all { it in what } }
    }

    private fun isTick(look: Look, i: Int): Boolean {
        val s = look.screen
        if (s.nodes[i].box.height * LINES > look.area.height) return false
        return (sequenceOf(i) + s.below(i)).any { s.nodes[it].role == Role.CHECKBOX && s.nodes[it].visible }
    }
}
