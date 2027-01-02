package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen

/** What an app says about a press: the words inside of the thing in their order. */
object Spoken {
    /** Does all of this stand on the node, and nothing else? Of a picture or a switch an app may or may not tell the description and the state. */
    fun says(screen: Screen, node: Int, said: List<String>): Boolean = saysInOrder(screen, node, said) || saysMixed(screen, node, said)

    /** An app tells the words as it put them there, and the page tells them from the top to the bottom. */
    private fun saysMixed(screen: Screen, node: Int, said: List<String>): Boolean =
        said.size > 1 && inside(screen, node).mapNotNull { i -> screen.nodes[i].text?.takeIf { it.isNotBlank() } }.sorted() == said.sorted()

    private fun saysInOrder(screen: Screen, node: Int, said: List<String>): Boolean {
        var next = 0
        for (i in inside(screen, node)) {
            val n = screen.nodes[i]
            val text = n.text?.takeIf { it.isNotBlank() }
            val word = said.getOrNull(next)
            when {
                text != null -> if (word != text) return false else next++
                word != null && (word == n.description || word == n.state) -> next++
            }
        }
        return next == said.size
    }

    /** The node and what is visible inside of it, in the order it is drawn. */
    private fun inside(screen: Screen, node: Int): List<Int> =
        listOf(node) + screen.children(node).filter { screen.nodes[it].visible }.flatMap { inside(screen, it) }
}

/**
 * An app does its own work first and tells of the press after that. By then "Send" says "Sent", and the switch is on. What the app
 * tells doesn't fit the page before the press any more. It is still sure which one it was when nothing else on the page changed.
 *
 * The same happens when a list uses its row for somebody else between our look and the finger. That must never pass for an answer:
 * then the name in the row is another one, or more than one thing changed.
 */
internal object OwnAnswer {
    /** @param isFresh nothing changed between the look [before] and the finger. So that is the page the finger met. */
    fun which(before: Look, now: Look, told: Sign.Clicked, isFresh: Boolean = false): Int? {
        val a = before.screen
        val b = now.screen
        if (a.cut || b.cut || a.packageName != b.packageName || a.title != b.title || a.nodes.size != b.nodes.size) return null
        if (a.nodes.indices.any { !isSameThing(a, b, it) }) return null
        val changed = a.nodes.indices.filter { !hasSameWords(a.nodes[it], b.nodes[it]) || !hasSameState(a.nodes[it], b.nodes[it]) }
        val (mine, others) = changed.partition { before.pressable(it) != null }
        val i = mine.mapNotNull(before::pressable).distinct().singleOrNull() ?: return null
        val source = told.other ?: i
        if (source != i && !a.isAbove(source, i) && !a.isAbove(i, source)) return null
        if (b.nodes[source].description != told.description || !Spoken.says(b, source, told.said)) return null
        if (mine.any { a.nodes[it].editable || a.nodes[it].password }) return null
        val sameWords = mine.all { hasSameWords(a.nodes[it], b.nodes[it]) }
        val row = before.rowOf(i)?.second
        if (row == i && !sameWords) {
            // The words of a row say who it is. "Off" below "Wi-Fi" may become "On" together with its switch.
            val flips = mine.any { a.nodes[it].checked != b.nodes[it].checked }
            if (!flips || before.face(i).name != now.face(i).name) return null
        }
        // "You are offline" says something else, too, as soon as "Go online" was pressed. In a list it could be somebody else's row.
        if (isFresh && told.other != null && row == null && others.all { before.rowOf(it) == null }) {
            return i.takeUnless { turnedRisky(before, now, i) }
        }
        // A clock may go on meanwhile. But next to a button that says something else a number could be the name.
        if (others.any { !isTicking(before, now, it) } || others.isNotEmpty() && !sameWords && row == null) return null
        return i.takeUnless { turnedRisky(before, now, i) }
    }

    /** "Next" that became "Pay" has to be asked about. "Send" that became "Sent" has not: what counts is what he pressed. */
    private fun turnedRisky(before: Look, now: Look, i: Int): Boolean = Guard.press(now, i).let { it != null && it != Guard.press(before, i) }

    /**
     * A switch tells its new word, "on", while our look still says "off". On a page with a clock that is never the same page again. But
     * the app names the very switch, and now the one with the same name next to it is the other way round.
     */
    fun flipped(before: Look, now: Look, told: Sign.Clicked): Int? {
        val i = told.other ?: return null
        val switch = before.screen.nodes[i]
        if (switch.role !in switches || before.screen.packageName != now.screen.packageName) return null
        val name = nameOf(before.screen, i) ?: return null
        fun alike(s: Screen) = s.nodes.indices.filter { k -> s.nodes[k].role == switch.role && s.nodes[k].viewId == switch.viewId && nameOf(s, k) == name }
        // Two alarms at 7:00 are nobody in particular.
        if (alike(before.screen).size != 1) return null
        val new = alike(now.screen).singleOrNull() ?: return null
        return if (now.screen.nodes[new].checked != switch.checked) i else null
    }

    /**
     * The app told that something was pressed, and not what, and now there is another page. It is about one row of the page before, and
     * about no other: then that row was pressed. A row with a button of its own could mean two things.
     * @param place where the finger was, if anybody knows. Then only what was there can be meant.
     */
    fun opened(before: Look, now: Look, told: Sign.Clicked, place: RawTouch?): Int? {
        val a = before.screen
        val b = now.screen
        if (told.other != null || a.cut || a.packageName != b.packageName) return null
        val old = a.nodes.indices.flatMap { k -> words(a.nodes[k]).distinct() }.groupingBy { it }.eachCount()
        // What stands where it stood says nothing about the press.
        val stays = a.nodes.flatMap { n -> words(n).map { it to n.box } }.toSet()
        val new = b.nodes.indices.filter(now::visible).flatMap { k -> words(b.nodes[k]).map { it to b.nodes[k].box } }.filter { it !in stays }
        val there = new.map { it.first }.toSet()
        val about = a.nodes.indices.filter { i ->
            a.nodes[i].clickable && !a.nodes[i].editable && before.visible(i) && before.pressable(i) == i &&
                ownWords(a, i).any { it in there && old[it] == 1 && it.count(Char::isLetter) >= ENOUGH }
        }
        // A row lies in nothing else that can be pressed, except the whole page.
        val i = about.singleOrNull { k -> about.none { it != k && a.isAbove(k, it) } } ?: return null
        if (place != null) return i.takeIf { before.pressedAt(place.x, place.y) == it }
        if (before.rowOf(i)?.second != i || a.below(i).any { a.nodes[it].clickable }) return null
        val title = new.filter { (w, _) -> w in ownWords(a, i) && old[w] == 1 }.minOf { it.second.top }
        val isSaid = told.said.isNotEmpty() || told.description != null
        val fits = if (isSaid) a.nodes[i].description == told.description && Spoken.says(a, i, told.said) else ownWords(a, i).count { it in there } >= 2
        return i.takeIf { fits && title < b.height / 3 }
    }

    private fun words(n: Node): List<String> =
        if (n.password || n.editable) emptyList() else listOfNotNull(n.text, n.description).map(String::trim).filter(String::isNotEmpty)

    private fun ownWords(s: Screen, i: Int): Set<String> = (listOf(i) + s.below(i)).flatMap { words(s.nodes[it]) }.toSet()

    private const val ENOUGH = 4

    /** The first words next to it, in the smallest thing that has some. */
    private fun nameOf(s: Screen, i: Int): String? {
        val own = s.nodes[i].text?.takeIf { it.isNotBlank() } ?: s.nodes[i].description
        if (!own.isNullOrBlank()) return own
        val row = s.nodes[i].parent.takeIf { it in s.nodes.indices } ?: return null
        return s.below(row).firstNotNullOfOrNull { k -> s.nodes[k].text?.takeIf { k != i && it.isNotBlank() } }
    }

    private val switches = setOf(Role.SWITCH, Role.CHECKBOX)

    /** Our own bar may have come since, so the number of a window says nothing. */
    private fun isSameThing(a: Screen, b: Screen, i: Int): Boolean {
        val x = a.nodes[i]
        val y = b.nodes[i]
        return a.windows.getOrNull(x.window).let { it?.kind to it?.packageName } == b.windows.getOrNull(y.window).let { it?.kind to it?.packageName } &&
            x.parent == y.parent && x.role == y.role && x.viewId == y.viewId && x.row == y.row && x.visible == y.visible
    }

    private fun hasSameWords(x: Node, y: Node): Boolean = x.text == y.text && x.description == y.description

    private fun hasSameState(x: Node, y: Node): Boolean =
        x.state == y.state && x.checked == y.checked && x.selected == y.selected && x.enabled == y.enabled

    private fun isTicking(before: Look, now: Look, i: Int): Boolean {
        val x = before.screen.nodes[i]
        val y = now.screen.nodes[i]
        return before.rowOf(i) == null && hasSameState(x, y) && withoutNumbers(x.text) == withoutNumbers(y.text) &&
            withoutNumbers(x.description) == withoutNumbers(y.description)
    }

    private fun withoutNumbers(t: String?): String? = t?.replace(numbers, "0")

    private val numbers = Regex("\\p{Nd}+")
}
