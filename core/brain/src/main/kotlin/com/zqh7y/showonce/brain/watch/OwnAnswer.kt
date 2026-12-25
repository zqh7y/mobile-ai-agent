package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen

/** What an app says about a press: the words inside of the thing in their order. */
object Spoken {
    /** Does all of this stand on the node, and nothing else? Of a picture or a switch an app may or may not tell the description and the state. */
    fun says(screen: Screen, node: Int, said: List<String>): Boolean {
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
    fun which(before: Look, now: Look, told: Sign.Clicked): Int? {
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
        // A clock may go on meanwhile. But next to a button that says something else a number could be the name.
        if (others.any { !isTicking(before, now, it) } || others.isNotEmpty() && !sameWords && row == null) return null
        // "Next" that became "Pay" has to be asked about.
        return i.takeIf { Guard.press(before, i) == Guard.press(now, i) }
    }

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
