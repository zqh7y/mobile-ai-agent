package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role

/** Presses that show by what came of them that they did something small: a lamp is on now, a note is written, a line of a list has its page. */
internal object InPlace {
    /** The same page, and only in the row of this button a short word or a little number became another one. */
    fun isOnlyState(before: Look, node: Int, now: Look): Boolean {
        val row = rowAround(before, node) ?: return false
        val old = texts(before)
        val new = texts(now)
        if (old.size != new.size || old.size < 2) return false
        val changed = old.indices.filter { old[it].second != new[it].second }
        val at = changed.singleOrNull() ?: return false
        val isInRow = old[at].first.let { it == row || before.screen.isAbove(row, it) }
        val was = old[at].second
        val isNow = new[at].second
        if (!isInRow || listOf(was, isNow).any { t -> Clean.words(t).size > 2 || Prices.has(t) }) return false
        // "On" stands in the row of the other lamp, too. "Yours" stood nowhere before.
        val isOneMore = was.toIntOrNull()?.let { n -> isNow.toIntOrNull()?.let { kotlin.math.abs(it - n) == 1 } } == true
        return isOneMore || old.any { (i, t) -> i != old[at].first && t == isNow }
    }

    private fun rowAround(look: Look, node: Int): Int? = look.rowOf(node)?.second
        ?: look.screen.upwards(node).take(3).firstOrNull { i ->
            look.screen.nodes[i].clickable && look.screen.nodes[i].role != Role.BUTTON &&
                look.screen.below(i).count { look.screen.nodes[it].text.usable() != null } >= 2
        }

    private fun texts(look: Look): List<Pair<Int, String>> = look.screen.nodes.indices.filter {
        look.inApp(it) && look.visible(it) &&
            !look.screen.nodes[it].editable
    }
        .mapNotNull { i -> look.screen.nodes[i].text.usable()?.let { i to Clean.text(it) } }

    /** "Dentist" was typed into a field, and "Dentist" is an entry of the page now. */
    fun isWritten(before: Look, node: Int, now: Look): Boolean {
        val nodes = before.screen.nodes
        val typed = nodes.indices.filter {
            nodes[it].editable && !nodes[it].password && nodes[it].window == nodes[node].window && before.visible(it) &&
                !SentText.isSearch(before, it)
        }
            .mapNotNull { nodes[it].text.usable()?.let(Clean::text) }.filter { t -> t.count(Char::isLetter) >= 3 }
        val all = texts(now)
        return typed.isNotEmpty() && typed.all { t -> all.any { it.second == t } } && texts(before).none { it.second in typed }
    }

    /**
     * Friends have a tick, and the page has no field: "Send" sends what he saw a moment ago to them. A tick beside a whole sentence isn't a friend,
     * and neither is one of two answers.
     */
    fun sendsToTicked(look: Look, node: Int): Boolean {
        val nodes = look.screen.nodes
        val all = nodes.indices.filter { nodes[it].checkable && nodes[it].role != Role.RADIO && nodes[it].window == nodes[node].window && look.visible(it) }
        if (all.none { nodes[it].checked == true } || nodes.indices.any { nodes[it].editable && look.visible(it) && !SentText.isSearch(look, it) }) return false
        return all.all { i ->
            look.namesOf(i).ifEmpty { listOfNotNull(look.face(i).label) }.let { n ->
                n.isNotEmpty() &&
                    n.all { NewLines.size(Clean.text(it)) <= NAME }
            }
        }
    }

    /** "24 to Hampstead Heath" is the page of "24 | Hampstead Heath". */
    fun isAbout(title: String, name: String, entry: Entry?, page: Set<String>): Boolean {
        if (!title.startsWith(name) || title.getOrNull(name.length)?.isLetterOrDigit() != false) return false
        return entry != null &&
            entry.lines.drop(1).any { l -> l.any(Char::isLetter) && !Numbers.hasTime(l) && Clean.words(l).size <= NAME && page.any { it != l && l in it } }
    }

    private const val NAME = 3
}
