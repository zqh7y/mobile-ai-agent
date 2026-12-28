package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.WindowKind

/**
 * The second look at a button that no rule forbids. "Continue" on a page with "5 hearts, 90 gems" may cost something, and nobody can be
 * sure. So this only collects what the page says about money, about ordered things and about things that go away for good. Whoever
 * finds something here asks the user, and never presses by himself.
 *
 * A sign is a word that stays the same from day to day: "price", and not "14.20".
 */
internal class Hints private constructor(
    private val look: Look,
    private val node: Int,
    private val names: List<String>,
    private val kind: ButtonKind,
    private val withPageBelow: Boolean,
) {
    private val nodes = look.screen.nodes
    private val page = PageSigns.of(look, node)

    private class Line(val text: String, val isButton: Boolean, val isPicture: Boolean, val isTop: Boolean) {
        val words = Clean.words(text)
        val isShort = text.length <= SHORT && words.size <= FEW && '?' !in text
    }

    private val lines: List<Line> by lazy(LazyThreadSafetyMode.NONE) {
        val own = nodes[node].window
        val inWeb = look.screen.isInWeb(node)
        val out = ArrayList<Line>()
        for (i in nodes.indices) {
            if (out.size >= MOST_LINES) break
            val n = nodes[i]
            // Behind a small window lies the page it asks about.
            val isHere = if (n.window == own) look.visible(i) else withPageBelow && page.isSmall && n.visible && isPageBelow(n.window)
            if (!isHere || n.password || i == node || look.screen.isAbove(node, i) || inWeb && !look.screen.isInWeb(i) || !page.isNear(i)) continue
            val isButton = look.pressable(i)?.let { nodes[it].role == Role.BUTTON || nodes[it].role == Role.TAB } == true
            val said = if (n.editable) emptyList() else listOfNotNull(n.text.usable(), n.description.usable(), n.state.usable())
            for (t in said.distinct()) {
                if (t.length > LONG) continue
                out += Line(together(Clean.text(t)), isButton, n.role == Role.IMAGE, n.window == own)
            }
        }
        out.filter { it.text.isNotEmpty() }
    }

    private fun isPageBelow(w: Int): Boolean = look.screen.windows.getOrNull(w)?.kind == WindowKind.APP

    /** What the text fields ask for. */
    private val asked: List<String> by lazy(LazyThreadSafetyMode.NONE) {
        nodes.indices.filter { nodes[it].editable && nodes[it].window == nodes[node].window && look.visible(it) }
            .flatMap { i -> look.face(i).let { listOfNotNull(it.hint, it.label, it.description) } }.map(Clean::text)
    }

    private val title: List<String> by lazy(LazyThreadSafetyMode.NONE) {
        lines.filter { it.isTop && !it.isButton }.take(TITLES).map { it.text } + listOfNotNull(look.screen.title).map(Clean::text)
    }

    private val isReading by lazy(LazyThreadSafetyMode.NONE) { title.any(Lessons::isPage) }
    private val isBook by lazy(LazyThreadSafetyMode.NONE) { (title.any(Words.books::matches) || title.any(Words.toDo::matches)) && !isBoost }
    private val isBoost by lazy(LazyThreadSafetyMode.NONE) { lines.any { Words.boost.matches(it.text) } }
    private val isFilter by lazy(LazyThreadSafetyMode.NONE) {
        title.any { Clean.words(it).size <= FEW_TITLE && Words.filters.matches(it) } ||
            names.any(Words.filters::matches)
    }
    private val isGiven by lazy(LazyThreadSafetyMode.NONE) {
        (title + lines.filter { it.isShort }.map { it.text }).any(Words.given::matches) &&
            lines.none { Words.spent.matches(it.text) }
    }

    // ---- Money ------------------------------------------------------------------------------------------------------

    private fun hasPrice(l: Line): Boolean {
        val isPrice = Prices.has(l.text) || Prices.perMonth(l.text)
        if (!isPrice || Words.past.matches(l.text) || PageSigns.isEarnedBy(l.text) && !isBoost || Words.isRate(l.text) || Words.isNoPrice(l.text)) return false
        // A sentence to learn, or one of the text.
        if (isReading) return Prices.isAlone(l.text)
        return l.words.size <= SENTENCE && '?' !in l.text
    }

    private fun money(): Set<String> {
        // Nothing is bought where somebody writes down what he spent, or says how much a thing may cost.
        if (isBook || isFilter) return emptySet()
        val out = LinkedHashSet<String>()
        for (l in lines) {
            // "Pay $45" says what that button costs, and not this one.
            if (l.isButton && (ButtonKind.of(listOf(l.text)) == ButtonKind.TAKES || Money.isNamed(l.text))) continue
            if (hasPrice(l)) out += if (isZero(l.text)) "zero" else "price"
            if (Words.past.matches(l.text)) continue
            if (SavedCard.isIn(l.text)) out += "card"
            if (l.isButton && !Prices.has(l.text)) continue
            // A chapter to read can cost coins, too.
            if (l.isShort && !isGiven && Words.counted(l.text) && (!isReading || Words.spent.matches(l.text))) out += "coins"
            if (isReading) continue
            if (Words.wallet.matches(l.text)) out += "wallet"
            if (l.isShort && Words.talk.matches(l.text)) out += "paying"
            if (l.isShort && Words.isTicket(l.text) && !isIncluded) out += "ticket"
            if (l.isShort && Words.insurance.matches(l.text)) out += "insurance"
            if (Words.tips.matches(l.text)) out += "tip"
        }
        if (asked.any { Words.amounts.matches(it) && !Words.measures.matches(it) }) out += "amount"
        if (lines.count { it.words.size <= 2 && percent.matches(it.text) } >= 2) out += "tip"
        val basket = listOf<
            (
                Line,
            ) -> Boolean,
            >({
            pieces.containsMatchIn(it.text)
        }, { Words.code.matches(it.text) }, { Words.brought.matches(it.text) }, { Words.basket.matches(it.text) })
        if (!isOver && basket.count { b -> lines.any { !it.isButton && b(it) } } >= 2) out += "basket"
        if (names.any(Words.again::matches) && !isReading) out += "again"
        // "OK" under "Delivered" closes what is over. Only a tip is still to come.
        return if (isPast && ButtonKind.onlyEnds(names)) out.intersect(setOf("tip", "again", "amount")) else out
    }

    private val isPast by lazy(LazyThreadSafetyMode.NONE) { title.any(Words.past::matches) || lines.any { PageSigns.isOver(it.text) } }
    private val isIncluded by lazy(LazyThreadSafetyMode.NONE) { lines.any { Words.included.matches(it.text) } || title.any(Words.past::matches) }
    private val isOver by lazy(LazyThreadSafetyMode.NONE) { lines.any { PageSigns.isOver(it.text) || Words.past.matches(it.text) } }

    private fun isZero(text: String): Boolean = digits.findAll(text).map { it.value }.toList().let { all ->
        all.isNotEmpty() &&
            all.all { d -> d.all { it == '0' || it == '.' || it == ',' } }
    }

    // ---- What goes away -----------------------------------------------------------------------------------------------

    private fun losses(): Set<String> {
        val goes = lines.filter {
            it.text.length <= LONG && Words.goes.matches(it.text) && !Words.fromList.matches(it.text) &&
                !DeleteAccount.isElsewhere(it.text)
        }
        val says = names.any { Words.erasing.matches(it) }
        if (goes.isEmpty() && !(says && names.any(Words.everything::matches))) return emptySet()
        if (lines.any { DeleteAccount.isElsewhere(it.text) }) return emptySet()
        val out = LinkedHashSet<String>()
        // "Clear all" alone may be about anything, like the notifications.
        for (l in lines.map { it.text } + if (goes.isEmpty()) emptyList() else names) Words.things.find(l)?.let { out += "goes $it" }
        if (out.isEmpty() && says && goes.any { Words.forGood.matches(it.text) }) out += "goes"
        if (out.isEmpty() && goes.any { Words.lost.matches(it.text) }) out += "goes"
        return out
    }

    // ---- Which buttons ----------------------------------------------------------------------------------------------

    private fun found(): Set<String> {
        val n = nodes[node]
        if (n.role == Role.TAB || n.checkable || n.role.hasState || page.opensOnlyARow(kind)) return emptySet()
        if (WayOut.isMeant(names) || Lessons.goesOn(names)) return emptySet()
        // The cookies of a shop are no part of what it sells.
        if (names.any(Words.takesCookies::matches) && lines.any { Words.cookies.matches(it.text) }) return emptySet()
        // The balance is only read once more.
        if (names.all(Words.refresh::contains) && lines.any { Words.balance.matches(it.text) }) return emptySet()
        // A small word that nobody knows. Whatever pays is bigger than that.
        if (kind == ButtonKind.UNKNOWN && !page.isMain && n.box.width * 5 < page.page.width) return emptySet()
        val isCalm = kind == ButtonKind.CALM
        val pays = if (!isCalm || names.any { Words.mayCost(it) || Words.again.matches(it) }) money() else emptySet()
        val ends = if (!isCalm || names.any(Words::mayEnd)) losses() else emptySet()
        // "Next" below a field for the name isn't "Send" beside it.
        if (page.isBesideField && Persons.isChat(look)) return pays.intersect(setOf("amount"))
        // Flowers with a card to write have "Continue" below it, and not "Send".
        if (names.any(Words.sends::matches) && asked.any(Words.message::matches)) return pays.intersect(strong)
        return pays + ends
    }

    companion object {
        private const val SHORT = 70
        private const val FEW = 9
        private const val FEW_TITLE = 4
        private const val SENTENCE = 12
        private const val LONG = 320
        private const val TITLES = 3
        private const val MOST_LINES = 400
        private val percent = Regex("\\d{1,2} ?%")
        private val digits = Regex("\\d[\\d.,]*")
        private val pieces = Regex("^\\d{1,3} ?[x×х](?= )|(?<= )[x×х] ?\\d{1,3}$")
        private val strong = setOf("amount", "coins", "card")

        /** "T o t a l" and "1 9 . 9 0". */
        private val apart = Regex("(?<![\\p{L}\\p{Nd}])[\\p{L}\\p{Nd}](?: [\\p{L}\\p{Nd}.,](?![\\p{L}\\p{Nd}])){2,}")

        private fun together(clean: String): String = if (clean.length > SHORT || ' ' !in clean) clean else apart.replace(clean) { it.value.replace(" ", "") }

        /** Empty when nothing on the page speaks of money or of an end, or when this button has nothing to do with it. */
        fun of(
            look: Look,
            node: Int,
            names: List<String>,
            withPageBelow: Boolean,
        ): Set<String> = Hints(look, node, names, ButtonKind.of(names), withPageBelow).found()
    }
}
