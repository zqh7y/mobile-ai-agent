package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.TextMatch
import com.zqh7y.showonce.brain.Ticks

/**
 * Is this still the thing that was looked at a moment ago, and still for the same person? A list can put somebody else into a
 * row while the ring is on the screen, and "Call" says the same for everybody. What changes all the time doesn't count: the
 * last message, the hour, somebody who is typing.
 */
internal object SameThing {
    /** The same thing at the same place on the page as it is now, or null. */
    fun find(old: Look, node: Int, now: Look): Int? {
        if (old.screen.packageName != now.screen.packageName) return null
        val title = Compare.texts(old.screen.title, now.screen.title)
        if (old.screen.title != now.screen.title && title != TextMatch.SAME && title != TextMatch.COUNTER) return null
        val near = now.screen.nodes.indices.filter { now.visible(it) && looksAlike(old, node, now, it) }
        // A button that breathes is never in the very same box again.
        val box = old.screen.nodes[node].box
        val alike = near.filter { now.screen.nodes[it].box == box }.ifEmpty { near }
        // A tile of a web page can lie in a box of the same size that is pressed and called the same.
        val isInner = old.screen.upwards(node).any { old.screen.nodes[it].box == old.screen.nodes[node].box && old.screen.nodes[it].clickable }
        return (alike.firstOrNull { it == node } ?: if (isInner) alike.lastOrNull() else alike.firstOrNull())?.takeIf { isSameOwner(old, node, now, it) }
    }

    private fun looksAlike(old: Look, a: Int, now: Look, b: Int): Boolean {
        val x = old.screen.nodes[a]
        val y = now.screen.nodes[b]
        if (!y.box.isAt(x.box) || x.role != y.role || x.viewId != y.viewId || x.clickable != y.clickable) return false
        if (x.enabled != y.enabled || x.password != y.password || x.editable != y.editable) return false
        // A text somebody began to write belongs to him.
        if (x.editable) return x.text == y.text
        val names = names(old, a)
        if (names.isEmpty() && x.viewId == null && !isSamePage(old, now)) return false
        // In a list the bus of 12:31 moves to where the one of 12:30 stood. A clock that runs stands alone.
        return (if (old.rowOf(a) == null) areSame(names, names(now, b)) else names == names(now, b)) && isOn(old, a) == isOn(now, b)
    }

    /** For a thing without a name: does the page still say what it said? */
    private fun isSamePage(old: Look, now: Look): Boolean {
        fun said(l: Look) = l.screen.nodes.filter { it.visible && !it.editable }.mapNotNullTo(HashSet()) { n -> n.text?.takeIf { it.none(Char::isDigit) } }
        val a = said(old)
        val b = said(now)
        return a.intersect(b).size * 2 >= a.union(b).size
    }

    private fun isSameOwner(old: Look, a: Int, now: Look, b: Int): Boolean {
        if (words(old.owner(a)?.name) != words(now.owner(b)?.name) || beside(old, a) != beside(now, b)) return false
        // Two rows with the same name: then only the lines below tell them apart.
        return !hasNamesake(old, a) && !hasNamesake(now, b) || areSame(inside(old, a), inside(now, b))
    }

    private fun areSame(a: List<String>, b: List<String>): Boolean = a.size == b.size && a.indices.all { Ticks.isSame(a[it], b[it]) }

    private fun names(l: Look, i: Int): List<String> = l.namesOf(i).map(::words)

    private fun words(s: String?): String = Clean.text(s)

    private fun isOn(l: Look, i: Int): Boolean? = l.stateHolder(i)?.let { l.screen.nodes[it].checked }

    private fun hasNamesake(l: Look, i: Int): Boolean {
        val nodes = l.screen.nodes
        val name = l.face(i).title ?: return false
        return nodes.indices.any {
            it != i && nodes[it].role == nodes[i].role && nodes[it].viewId == nodes[i].viewId && l.visible(it) && l.face(it).title == name
        }
    }

    private fun inside(l: Look, i: Int): List<String> = l.screen.below(i).mapNotNull { l.screen.nodes[it].text }.toList()

    /** The first words on the line of a button. "Anna" in front of "Call" says whose it is, also when nobody else is on the page. */
    private fun beside(l: Look, i: Int): String? {
        val nodes = l.screen.nodes
        val box = nodes[i].box
        if (nodes[i].editable) return null
        return nodes.indices.filter { t ->
            val n = nodes[t]
            n.window == nodes[i].window && n.text != null && !n.editable && n.text.orEmpty().none(Char::isDigit) && n.box.centerY in box.top..box.bottom &&
                l.visible(t) && !l.screen.isAbove(i, t) && l.pressable(t).let { it == null || l.screen.isAbove(it, i) }
        }.minWithOrNull(compareBy({ nodes[it].box.top }, { nodes[it].box.left }))?.let { words(nodes[it].text) }
    }
}
