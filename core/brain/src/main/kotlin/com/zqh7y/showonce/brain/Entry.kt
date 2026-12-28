package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role

/**
 * Something with a name and more lines below it that is pressed as a whole: a stop, a station, an order from last week. Many apps don't
 * say that it is a row of a list. It mostly opens its own page, and a sum in one of its lines says what it cost and not what the press
 * costs. Whether that is so only shows on the page behind it.
 */
internal class Entry private constructor(val name: String, val lines: List<String>, val hasPrice: Boolean) {
    companion object {
        /** What stands here is an entry and no button. Null when any of its lines says that it orders or buys something. */
        fun of(look: Look, node: Int): Entry? {
            val nodes = look.screen.nodes
            val n = nodes[node]
            if (!n.clickable || n.editable || n.checkable || n.role == Role.BUTTON || n.role == Role.TAB || n.role.hasState || n.text.usable() != null) return null
            val below = look.screen.below(node).filter { nodes[it].visible }.toList()
            // Another button lies in it, or a picture that says something. Then nobody can tell which of the two was meant.
            if (below.any { nodes[it].clickable || nodes[it].editable || nodes[it].text.usable() == null && nodes[it].description.usable() != null }) return null
            val all = below.mapNotNull { nodes[it].text.usable() }.map(Clean::text).filter { it.isNotEmpty() }
            val isOneOfSome = look.rowOf(node) != null || look.isCardAmongOthers(node)
            val lines = if (isOneOfSome) all.take(1) + all.drop(1).filterNot { look.isPreview(it, all) } else all
            val isHeadline = isOneOfSome && NewLines.size(lines.firstOrNull().orEmpty()) >= HEADLINE
            val name = lines.firstOrNull()?.takeIf { l -> l.any(Char::isLetterOrDigit) && (isHeadline || !Prices.has(l)) } ?: return null
            val hasPrice = lines.drop(if (isHeadline) 1 else 0).any(Prices::onButton)
            // "Continue, 45 ₪" is a button, however it is drawn.
            if ((lines.size < 2 || hasPrice) && ButtonKind.of(listOf(name)) != ButtonKind.UNKNOWN) return null
            if (n.description.usable()?.let { d -> Clean.text(d).let { all -> lines.none(all::contains) } } == true) return null
            // "Order again" and "Buy now" say what a press does, whatever else stands there.
            if (lines.any(::buys)) return null
            return Entry(name, lines.filterNot(Prices::onButton), hasPrice)
        }

        private const val HEADLINE = 6

        private fun buys(line: String): Boolean {
            val said = if (Prices.has(line)) line.filterNot { it.isDigit() }.trim() else line
            val kind = ButtonKind.of(listOf(said))
            return kind == ButtonKind.TAKES || kind == ButtonKind.COMMITS || Money.isWord(said) || again.matches(said)
        }

        private val again = WordList(
            "again", "repeat", "reorder", "one tap", "one-tap", "tap to", "unlock", "get it", "еще раз", "снова", "повторить", "в один клик", "в одно касание", "открыть доступ", "שוב", "עוד פעם", "בלחיצה אחת", "ще раз", "повторити",
            "nochmal", "erneut", "wieder", "otra vez", "de nuevo", "repetir", "à nouveau", "encore", "di nuovo", "ancora", "de novo", "ponownie", "jeszcze raz", "tekrar", "yine", "مرة أخرى", loose = true,
        )

        /** Says the same on the same page tomorrow. Another page has another title, and then he is asked again. */
        fun sign(look: Look, node: Int): String {
            val s = look.screen
            val title = s.nodes.indices.firstOrNull { i -> look.visible(i) && s.nodes[i].window == s.nodes[node].window && s.nodes[i].text.usable() != null && look.pressable(i) == null }
            return "row with a price " + title?.let { Clean.text(s.nodes[it].text) }?.filterNot(Char::isDigit).orEmpty()
        }
    }
}
