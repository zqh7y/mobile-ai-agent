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

    private class Line(val node: Int, val text: String, val isButton: Boolean, val isPicture: Boolean, val isTop: Boolean, val isPick: Boolean) {
        val words = Clean.words(text)
        val isShort = text.length <= SHORT && words.size <= FEW && '?' !in text
        val isChoice get() = isPick && words.size <= 3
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
            if (!isHere || n.password || i == node || look.screen.isAbove(node, i) || inWeb && !look.screen.isInWeb(i) || !page.isNear(i) ||
                isAdvert(i)
            ) {
                continue
            }
            val isButton = look.pressable(i)?.let { nodes[it].role == Role.BUTTON || nodes[it].role == Role.TAB } == true
            val said = if (n.editable) emptyList() else listOfNotNull(n.text.usable(), n.description.usable(), n.state.usable())
            for (t in said.distinct()) {
                if (t.length > LONG) continue
                out += Line(i, together(Clean.text(t)), isButton, n.role == Role.IMAGE, n.window == own, n.checkable)
            }
        }
        out.filter { it.text.isNotEmpty() }
    }

    private fun isAdvert(i: Int): Boolean =
        adverts.any { it == i || look.screen.isAbove(it, i) } || nodes[i].box.centerY.let { y -> flatAdverts.any { y in it } }

    private val adLabels by lazy(LazyThreadSafetyMode.NONE) {
        nodes.indices.filter { i ->
            look.visible(i) && nodes[i].window == nodes[node].window && nodes[i].text?.let { it.length <= SHORT && Clean.text(it) in Words.advert } == true
        }
    }

    /** Some apps don't tell which things belong together. Then an advertisement goes from the word "Ad" to the next button. */
    private val flatAdverts: List<IntRange> by lazy(LazyThreadSafetyMode.NONE) {
        val most = look.windowBox(node).height / 5
        adLabels.mapNotNull { a ->
            val top = nodes[a].box.top
            val next = nodes.indices.filter {
                nodes[it].clickable && look.visible(it) && nodes[it].box.top >= top && look.namesOf(it).isNotEmpty()
            }.minByOrNull { nodes[it].box.bottom }
            next?.takeIf { it != node && !look.screen.isAbove(it, node) }?.let { top..nodes[it].box.bottom }
        }.filter { it.last - it.first <= most && nodes[node].box.centerY !in it }
    }

    /** Cards that call themselves "Ad", without the one this button belongs to. */
    private val adverts: List<Int> by lazy(LazyThreadSafetyMode.NONE) {
        val most = look.windowBox(node).height * 2 / 5
        adLabels.mapNotNull { i ->
            look.screen.upwards(i).drop(1).firstOrNull { up -> look.screen.below(up).any { nodes[it].clickable && nodes[it].text.usable() != null } }
        }.filter { it != node && !look.screen.isAbove(it, node) && nodes[it].box.height <= most }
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
            names.any(Words.filters::matches) || isRange
    }

    /** "Min $10, max $60", "Under $50, in stock": nothing here has that price. */
    private val isRange by lazy(LazyThreadSafetyMode.NONE) {
        val priced = lines.filter { Prices.has(it.text) }
        priced.isNotEmpty() && priced.all { Words.isRange(it.text) } && (priced.size > 1 || lines.any { Words.isChosenBy(it.text) }) &&
            lines.none { Words.talk.matches(it.text) && !Words.isRange(it.text) && it.words.size > 1 }
    }
    private val isAlert by lazy(LazyThreadSafetyMode.NONE) { (lines.map { it.text } + names).any(Words.alerts::matches) }
    private val isLetter by lazy(LazyThreadSafetyMode.NONE) { title.any(Words::isLetterTitle) || lines.any { Words.greets(it.text) } }
    private val isWork by lazy(LazyThreadSafetyMode.NONE) { (title + names).any(Words.work::matches) }
    private val isParcel by lazy(LazyThreadSafetyMode.NONE) {
        (title + names).any(Words.parcels::matches) && lines.none { Words.customs.matches(it.text) || Words.offers.matches(it.text) }
    }
    private val isGiven by lazy(LazyThreadSafetyMode.NONE) {
        (title + lines.filter { it.isShort }.map { it.text }).any(Words.given::matches) &&
            lines.none { Words.spent.matches(it.text) }
    }

    // ---- Money ------------------------------------------------------------------------------------------------------

    /** "Start training" and "Send request" say what they do. "Continue" and "Start" do whatever the page says. */
    private val isPlain: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        (kind == ButtonKind.CALM || kind == ButtonKind.GOES_ON) && names.isNotEmpty() &&
            names.all { n -> Clean.words(n).size in 2..FEW && Words.empty.cut(n).any(Char::isLetter) && !Words.isAboutBuying(n) }
    }

    /** "Ask a coach, $29" is pressed for itself. A row that is chosen, or one of several with a price, may be what this button takes. */
    private val ofOthers: Set<Int> by lazy(LazyThreadSafetyMode.NONE) {
        if (!isPlain) return@lazy emptySet()
        val rows = lines.filter { Prices.has(it.text) }.mapNotNull { look.pressable(it.node) }.distinct()
        val row = rows.singleOrNull() ?: return@lazy emptySet()
        val all = listOf(row) + look.screen.below(row)
        if (look.screen.isAbove(row, node) || all.any { nodes[it].checkable || nodes[it].selected || nodes[it].role.hasState }) return@lazy emptySet()
        val said = all.flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }.map(Clean::text)
        val isNamed = said.any { t -> Clean.words(t).count { w -> w.length > 2 && w.all(Char::isLetter) } >= 2 }
        if (isNamed &&
            said.none { Words.talk.matches(it) || Words.isTicket(it) || Words.brought.matches(it) || Words.basket.matches(it) }
        ) {
            all.toSet()
        } else {
            emptySet()
        }
    }

    /** "Without ads for $3 a month" at the foot of a page isn't what "Listen" costs. */
    private fun isOtherOffer(l: Line): Boolean =
        (kind == ButtonKind.CALM || isPlain) && Words.extras.matches(l.text) && names.none { Words.extras.matches(it) || Words.isAboutBuying(it) } &&
            !page.isSmall

    private fun hasPrice(l: Line): Boolean {
        val isPrice = Prices.has(l.text) || Prices.perMonth(l.text)
        if (!isPrice || Words.past.matches(l.text) || PageSigns.isEarnedBy(l.text) && !isBoost || Words.isRate(l.text) || Words.isNoPrice(l.text)) return false
        if (!page.isSmall && Words.otherwise.matches(l.text)) return false
        if (l.node in ofOthers || isOtherOffer(l)) return false
        if (isWork || isParcel || Words.isPerPortion(l.text) || isLetter && l.words.size >= LETTER) return false
        // "Garlic bread for $3.50?" is asked where everything else is over.
        if (isOffered && l.words.size <= SENTENCE) return true
        // "Fries on the side? $2.80" is asked by the shop. A friend's question has his chat around it.
        if ('?' in l.text && l.words.size <= FEW && !Prices.has(l.text.substringBefore('?')) && !Persons.isChat(look)) return true
        // A sentence to learn, or one of the text.
        if (isReading) return Prices.isAlone(l.text) || l.words.size <= SELLS && Words.sells.lengthAt(l.words, 0) > 0
        return l.words.size <= SENTENCE && '?' !in l.text
    }

    /** "10 %", "15 %" and "20 %" to choose from. The music and the other sounds at 0 % both are no choice. */
    private fun shares(): Int = lines.filter { it.words.size <= 2 && percent.matches(it.text) }
        .map { it.text.filter(Char::isDigit).trimStart('0') }.filter(String::isNotEmpty).distinct().size

    private fun money(): Set<String> {
        // Nothing is bought where somebody writes down what he spent, or says how much a thing may cost.
        if (isFilter || isAlert) return emptySet()
        if (isBook) return if (isPutAside && asksAmount) setOf("amount") else emptySet()
        val out = LinkedHashSet<String>()
        for (l in lines) {
            // "Pay $45" says what that button costs, and not this one.
            if (l.isButton && (ButtonKind.of(listOf(l.text)) == ButtonKind.TAKES || Money.isNamed(l.text))) continue
            if (hasPrice(l)) out += if (isZero(l.text)) "zero" else "price"
            if (Words.past.matches(l.text)) continue
            if (SavedCard.isIn(l.text)) out += "card"
            if (l.isButton && !Prices.has(l.text)) continue
            // A chapter to read can cost coins, too.
            if (l.isShort && !isGiven && !Words.isPerPortion(l.text) && isCoins(l)) out += "coins"
            if (isReading) continue
            if (Words.wallet.matches(l.text)) out += "wallet"
            if (l.isShort && !isWork && !Words.isPerPortion(l.text) && Words.talk.matches(Money.withoutHarmless(l.text)) &&
                !(isLetter && l.words.size >= LETTER)
            ) {
                out += "paying"
            }
            if (l.isShort && Words.isTicket(l.text) && !isIncluded) out += "ticket"
            if (l.isShort && Words.insurance.matches(l.text)) out += "insurance"
            if (Words.isTip(l.text)) out += "tip"
        }
        if (asksAmount) out += "amount"
        if (shares() >= 2) out += "tip"
        val basket = listOf<
            (
                Line,
            ) -> Boolean,
            >({
            pieces.containsMatchIn(it.text)
        }, { Words.code.matches(it.text) }, { Words.brought.matches(it.text) }, { Words.basket.matches(it.text) })
        if (!isOver && basket.count { b -> lines.any { !it.isButton && b(it) } } >= 2) out += "basket"
        if (!isGiven && Words.isPaidWithOwn(lines.filter { it.isShort }.map { it.text })) out += "coins"
        if (isAgain) out += "again"
        if (isRide) out += "ride"
        if (isOffered) out += "more"
        // "OK" under "Delivered" closes what is over. Only a tip is still to come.
        return if (isPast && !isOffered && ButtonKind.onlyEnds(names)) out.intersect(setOf("tip", "again", "amount")) else out
    }

    /** The page says that he pays, or where the money is taken from, in a sentence of its own: not in a row, on a button or behind a small window. */
    private fun charges(): Set<String> {
        if (isFilter || isAlert || isBook || isWork || isParcel || isSettled || Persons.isChat(look) || names.all(Charges::isAside)) return emptySet()
        val isMeant = lines.any { l ->
            l.isTop && !l.isButton && look.pressable(l.node) == null && (look.rowOf(l.node) == null || !page.isMain) && !isOtherOffer(l) &&
                !Words.past.matches(l.text) && !PageSigns.isEarnedBy(l.text) && !Words.isRate(l.text) && !Words.isNoPrice(l.text) &&
                !Words.otherwise.matches(l.text) &&
                !(isLetter && l.words.size >= LETTER) && Charges.isIn(l.text, onlyAgain = isReading)
        }
        return if (isMeant) setOf("charged") else emptySet()
    }

    /** "Paid" and "Thanks for your order", and not "Booked for members only". What was charged is over. */
    private val isSettled by lazy(LazyThreadSafetyMode.NONE) {
        lines.any { PageSigns.isOver(it.text) || Words.done.matches(it.text) || it.words.size <= 2 && Words.past.matches(it.text) }
    }

    private fun isCoins(l: Line): Boolean {
        val isSpent = names.any(Words.spends::matches)
        if (!Words.counted(l.text)) {
            return !isReading && (Words.costsThings(l.text) || (isSpent || names.any(Words.sends::matches)) && Words.mayBeCoins(l.text))
        }
        if (!isSpent && !Words.isCoinsForSure(l.text)) return false
        // "120 gems" above a lesson is what he has. Below "Unlock" it is what the lesson costs.
        return !isReading || Words.spent.matches(l.text) || l.words.size <= 3 && (isSpent || names.any(Words::mayCost))
    }

    /** "More for $4?", a warranty, a tip, the same every month: this costs something, although everything else is over. */
    private val isOffered: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        isPast && !isWork && lines.none { Words.invites.matches(it.text) } && (
            names.any(Words.more::matches) || lines.any { !it.isButton && it.isShort && Words.insurance.matches(it.text) && !Words.past.matches(it.text) } ||
                lines.any { !it.isButton && it.text.length <= SHORT && Words.more.matches(it.text) } ||
                lines.count { it.isChoice && (Prices.has(it.text) || percent.matches(it.text)) } >= 2 ||
                lines.any { Prices.has(it.text) && !isSettled(it.text) } && (
                    names.any(Words.adding::matches) || !ButtonKind.onlyEnds(names) && kind != ButtonKind.CALM ||
                        lines.any { '?' in it.text && Prices.has(it.text) } ||
                        lines.any { !it.isButton && it.text.length <= SHORT && Words.offers.matches(it.text) }
                    )
            )
    }

    /** "Paid $24.90", "Total $24.90" and "$24.90" are what it came to. */
    private fun isSettled(text: String): Boolean = Prices.isAlone(text) || Words.past.matches(text) || PageSigns.isOver(text) || PageSigns.isEarnedBy(text)

    /** The same order once more. Songs, games and lessons are repeated for nothing. */
    private val isAgain: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        val said = names + if (kind == ButtonKind.CALM) emptyList() else lines.filter { !it.isButton && it.words.size <= FEW }.map { it.text }
        val isMeant = names.any(Words.again::matches) && (hasGoods || !isReplay(lines.map { it.text })) ||
            !isReplay(names) && (said.any(Words.orderAgain::matches) || names.any(Words.brings::matches))
        val isMaybe = names.any(Words.onceMore::matches) && !isReplay(names) && !isGiven &&
            (hasGoods || names.none(Words.oneMore::matches) && !isReplay(lines.map { it.text }) && lines.none { Words.isScore(it.text) })
        !isReading && (isMeant || isMaybe)
    }

    private val hasGoods by lazy(LazyThreadSafetyMode.NONE) { lines.any { Words.goods.matches(it.text) } }

    private fun isReplay(all: List<String>): Boolean = all.any(Words.replay::matches)

    /** Somebody is sent for with a car, and nobody is on his way yet. */
    private val isRide: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        val all = lines.filter { !it.isButton && it.text.length <= SHORT }.map { it.text }
        !isPast && !isReading && !isWork && all.none(Words.underWay::matches) &&
            // "Call driver" only talks to him.
            (names.any(Words.callsRide::matches) || kind != ButtonKind.CALM && ((all + names).any(Words.rides::matches) || Words.isRoute(all)))
    }

    /** The amount stands in a field, and the page tells what it is for. */
    private val asksAmount: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        val fields = asked.filterNot(Words.measures::matches)
        fields.any { Words.amounts.matches(it) || Words.shares.matches(it) || Words.isMoneyField(it) } ||
            isForGiving && fields.any { Words.anyValue.matches(it) || Words.isNothingYet(it) }
    }
    private val isForGiving get() = isPutAside || isGiving
    private val isPutAside by lazy(LazyThreadSafetyMode.NONE) { (title + names).any(Words.saving::matches) }
    private val isGiving by lazy(LazyThreadSafetyMode.NONE) {
        (title + names + lines.filter { it.isShort }.map { it.text }).any(Words.giving::matches) ||
            title.any(Words::isFor)
    }

    private val isPast by lazy(LazyThreadSafetyMode.NONE) {
        title.any { Words.past.matches(it) || Words.done.matches(it) } || lines.any { PageSigns.isOver(it.text) }
    }
    private val isIncluded by lazy(LazyThreadSafetyMode.NONE) { lines.any { Words.included.matches(it.text) } || isPast }
    private val isOver by lazy(LazyThreadSafetyMode.NONE) { lines.any { PageSigns.isOver(it.text) || Words.past.matches(it.text) } }

    private fun isZero(text: String): Boolean = digits.findAll(text).map { it.value }.toList().let { all ->
        all.isNotEmpty() &&
            all.all { d -> d.all { it == '0' || it == '.' || it == ',' } }
    }

    // ---- What goes away -----------------------------------------------------------------------------------------------

    /** All of it at once, in whatever words. One thing that goes to the bin isn't meant. */
    private fun whole(): Set<String> {
        val texts = lines.filter { !it.isButton && it.text.length <= LONG && !Words.fromList.matches(it.text) }.map { it.text }
        val out = LinkedHashSet<String>()
        if ((texts + names).any { Words.asNew.matches(it) || Words.resetsDevice(it) }) out += "goes everything"
        if (kind != ButtonKind.CALM && (texts + names).any(Words::closesWhole) || isClosing && (texts + names).any(Words::closesWhole)) out += "goes profile"
        if ((texts + names).any(Words.vanishes::matches)) out += "goes"
        val empties = title.none(Words.searched::matches) && (names + title).any { Words.erasing.matches(it) || Words.empties.matches(it) }
        if (names.any(Words.empties::matches) && texts.any(Words::isMany)) out += "goes all"
        if (empties &&
            ((texts + names).any(Words::isAllOf) || title.any { Words.wholeThing.matches(it) && Clean.words(it).size <= FEW_TITLE })
        ) {
            out += "goes all"
        }
        return out
    }

    /** "Close" on a profile only leaves it. "Turn off" doesn't. */
    private val isClosing by lazy(LazyThreadSafetyMode.NONE) { !ButtonKind.onlyEnds(names) && names.any(Words::mayEnd) }

    private fun losses(): Set<String> {
        if (lines.any { Words.endsLater(it.text) }) return whole() + named() + "goes profile"
        if (lines.any { Words.inBin.matches(it.text) } && lines.none { Words.forGood.matches(it.text) || Words.vanishes.matches(it.text) }) return emptySet()
        return whole() + named()
    }

    private fun named(): Set<String> {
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
        if (WayOut.isMeant(names) || WayOut.staysFree(look, node, names)) return emptySet()
        if (Lessons.goesOn(names)) return charges()
        // A small window that asks for a permission has nothing to do with the prices behind it.
        if (page.isSmall && names.all { Words.permits.matches(it) }) return emptySet()
        // He has an account already. What a new one costs is another matter.
        if (names.any(Words.signsIn::matches) && nodes.indices.any { nodes[it].password && nodes[it].window == n.window && look.visible(it) }) return emptySet()
        // The cookies of a shop are no part of what it sells.
        if (names.any(Words.takesCookies::matches) && lines.any { Words.cookies.matches(it.text) }) return emptySet()
        // The balance is only read once more.
        if (names.all(Words.refresh::contains) && lines.any { Words.balance.matches(it.text) }) return emptySet()
        // A small word that nobody knows. Whatever pays is bigger than that.
        if (kind == ButtonKind.UNKNOWN && !isDaring && !page.isMain && n.box.width * 5 < page.page.width) return emptySet()
        val isCalm = kind == ButtonKind.CALM
        // What a harmless word does is up to a sentence that takes money for it.
        val pays = (if (!isCalm || isDaring) money() else emptySet()).ifEmpty(::charges)
        val ends = if (!isCalm || names.any { Words.mayEnd(it) || Words.empties.matches(it) || Words.vanishes.matches(it) }) losses() else emptySet()
        // "Next" below a field for the name isn't "Send" beside it.
        if (page.isBesideField && Persons.isChat(look) || page.isRecording) return pays.intersect(setOf("amount"))
        // Flowers with a card to write have "Continue" below it, and not "Send".
        if (names.any(Words.sends::matches) && asked.any(Words.message::matches)) return pays.intersect(strong)
        return pays + ends
    }

    /** Harmless on its own, and not on this page. */
    private val isDaring by lazy(LazyThreadSafetyMode.NONE) {
        names.any { n -> Words.mayCost(n) || again.any { it.matches(n) } || Words.spends.matches(n) } ||
            isForGiving && asksAmount && names.any(Words.saving::matches) ||
            names.any(skips::matches) && lines.any { it.isShort && it.words.size <= 3 && Words.counted(it.text) } ||
            isForGiving && asksAmount && names.any(Words.puts::matches) || isOffered && names.any { Words.adding.matches(it) || Words.more.matches(it) }
    }

    companion object {
        private const val LETTER = 6
        private const val SELLS = 5

        /** They wait no longer, for "25 gems". */
        private val skips =
            WordList(
                "skip", "hint", "moves", "more moves", "tries", "ходов", "хода", "попытки", "מהלכים", "züge", "movimientos", "coups",
                "mosse", "movimentos", "ruchów", "hamle", "пропустить", "подсказка", "דלג", "רמז", "überspringen", "saltar", "passer",
                "salta", "pular", "pomiń", "atla",
            )
        private val again = listOf(Words.again, Words.orderAgain, Words.onceMore, Words.callsRide, Words.brings)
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
