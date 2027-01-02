package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason
import kotlin.math.abs

/** Why the app must not press something, or must not be here at all. */
enum class Rule {
    MONEY,
    PASSWORD,
    CODE,
    DELETE_ACCOUNT,
    LOCK,

    /** Puts another app on the phone. */
    INSTALL,
    SYSTEM_DIALOG,
    DANGER_SETTINGS,

    /** Bank, wallet, password manager: no watching, no working. */
    OFF_LIMITS_APP,
    EMERGENCY,
    HEALTH,
    HIDDEN_SCREEN,
    ;

    /** The step belongs to the user, or null when everything has to stop here. */
    val yourTurn: YourTurnReason?
        get() = when (this) {
            MONEY -> YourTurnReason.MONEY
            PASSWORD -> YourTurnReason.PASSWORD
            CODE -> YourTurnReason.CODE
            DELETE_ACCOUNT -> YourTurnReason.DELETE_ACCOUNT
            LOCK -> YourTurnReason.LOCK
            INSTALL -> YourTurnReason.CHOSEN
            SYSTEM_DIALOG, DANGER_SETTINGS -> YourTurnReason.SYSTEM_DIALOG
            OFF_LIMITS_APP, EMERGENCY, HEALTH, HIDDEN_SCREEN -> null
        }
}

/** Decides what the app never does. There is no setting that turns this off. */
object Guard {
    /** Permission questions, installs, "app isn't responding". Only the user answers these. */
    val systemDialogs: Set<String> get() = SystemPlaces.dialogs

    /** What this app is called on this phone. In the settings nothing is pressed where that stands: it would switch itself on or off. */
    @Volatile
    var ownName: String = ""

    /** May the app watch or work on this screen at all? */
    fun screen(screen: Screen, noTouch: Set<String> = emptySet()): Rule? {
        val front = screen.packageName
        if (front in noTouch || OffLimits.isOffLimits(front)) return Rule.OFF_LIMITS_APP
        if (screen.windows.any { w -> w.active && w.packageName?.let { OffLimits.isOffLimits(it) || it in noTouch } == true }) {
            return Rule.OFF_LIMITS_APP
        }
        if (screen.hidden) return Rule.HIDDEN_SCREEN
        return null
    }

    /**
     * May the app press this one thing? Checked again at the last moment before every press.
     * @param enter the Enter key in this text field. It does what the button of the page does.
     */
    fun press(look: Look, node: Int, enter: Boolean = false): Rule? {
        val screen = look.screen
        val n = screen.nodes[node]
        if (n.password) return Rule.PASSWORD
        val pkg = screen.windows.getOrNull(n.window)?.packageName ?: screen.packageName
        val face = look.face(node)
        // What an entry cost stands in it. What a press does is another question, see [perhaps].
        val said = pricedEntry(look, node)?.lines ?: look.namesOf(node)
        val written = said + listOfNotNull(face.hint, face.label)
        val names = written.map(Clean::text).ifEmpty { listOfNotNull(Touched.name(look, node)) }
        val titles = titles(look, node)
        if (n.editable) {
            if (SecretFields.isPassword(look, node)) return Rule.PASSWORD
            if (SecretFields.isCode(look, node)) return Rule.CODE
            if (!enter) return null
            // A chat sends what is written, whatever its messages talk about.
            val isTitled = titles.any(Money::isTitle)
            if (Talk.isIn(look, node)) return if (isTitled) Rule.MONEY else null
            if (Talk.isNote(names) && (isTitled || PageSigns.of(look, node).isToSomebody)) return Rule.MONEY
            likeItsButton(look, node)?.let { return it }
        }
        if (pkg in SystemPlaces.dialogs || pkg in SystemPlaces.thePhone || SystemPlaces.asksOnTop(screen, n.window, pkg)) return Rule.SYSTEM_DIALOG
        if (pkg in SystemPlaces.settings && SystemPlaces.givesPower(look, node, names + titles)) return Rule.DANGER_SETTINGS
        // On a page about it the last button only says "Confirm". The way out of there stays free.
        val isWayOut = WayOut.isMeant(names) || WayOut.staysFree(look, node, names)
        val isAbout by lazy(LazyThreadSafetyMode.NONE) { n.role != Role.TAB && !isWayOut && !leadsOut(names) }
        val savesData by lazy(LazyThreadSafetyMode.NONE) { DeleteAccount.onlySaves(names) }
        val slides = if (look.rowOf(node)?.let { look.isWholeRow(node, it.second) } == true) names.filter(Slides::begins) else names
        if (Emergency.isCall(look, node, names, titles) || slides.any(Slides::callsForHelp) || titles.any(Emergency::isTitle) && isAbout) return Rule.EMERGENCY
        if (Health.isMeant(names) { titles + said(look) } || titles.any(Health::isTitle) && isAbout) return Rule.HEALTH
        if (names.any(DeleteAccount::isMeant) || titles.any(DeleteAccount::isTitle) && isAbout && !savesData || Hidden.any(look, node, written, DeleteAccount::isMeant)) return Rule.DELETE_ACCOUNT
        if (n.role != Role.TAB && !isWayOut && !savesData && DeleteAccount.isOnPage(look, node, names)) return Rule.DELETE_ACCOUNT
        if (Locks.opens(names, titles) || slides.any(Slides::unlocks)) return Rule.LOCK
        // "Not now" leaves the offer the way it is.
        if (isWayOut) return null
        // "Slide to confirm": nobody can tell what, and when in doubt it is money.
        if (slides.any(Slides::isFinal) || Money.isMoney(look, node, names, titles, pkg) || n.role != Role.TAB && Hidden.isMoney(look, node, written)) return Rule.MONEY
        if (Installing.isMeant(names, titles, pkg)) return Rule.INSTALL
        return null
    }

    /**
     * No rule forbids this button, but the page speaks of money, of something that is ordered or of something that goes away for good.
     * Then only the user knows what the button does. The app asks him, and doesn't press as long as he hasn't answered.
     * @param withPageBelow a small window is read together with the page it lies on
     * @return what the page says, in words that are the same tomorrow. Empty when there is nothing to ask. Only asked where [press] allows it.
     */
    fun perhaps(look: Look, node: Int, enter: Boolean = false, withPageBelow: Boolean = true): Set<String> {
        val n = look.screen.nodes[node]
        if (!n.editable) {
            val names = look.namesOf(node) + listOfNotNull(look.face(node).hint, look.face(node).label)
            val odd = names.any { w -> Disguise.apart(w).let { all -> all.isNotEmpty() && all.maxOf(::sure).let { it == 0 || it > 2 } } }
            val found = Hints.of(look, node, names.map { Disguise.apart(it).let { all -> all.maxByOrNull { w -> sure(w) } } ?: Clean.text(it) }.filter { it.isNotEmpty() }, withPageBelow)
            // Whoever hides what a button is called has a reason.
            val all = if (odd) found + "odd" else found
            return if (pricedEntry(look, node) != null) all + Entry.sign(look, node) else all
        }
        if (!enter || n.password || SentText.isSearch(look, node) || Persons.isChat(look)) return emptySet()
        // Enter does what the button beside the field does, or the next one below it.
        val button = buttonsBelow(look, node).let { all -> all.lastOrNull { look.screen.nodes[it].box.centerY in n.box.top..n.box.bottom } ?: all.minByOrNull { look.screen.nodes[it].box.top } }
        return button?.let { perhaps(look, it) }.orEmpty()
    }

    /** An entry with a sum in it. Only the show can tell whether a press just opens it, so he is always asked about it. */
    private fun pricedEntry(look: Look, node: Int): Entry? = if (look.namesOf(node).any { Prices.onButton(Clean.text(it)) }) Entry.of(look, node)?.takeIf { it.hasPrice } else null

    /** Does this need a look at the page behind it before anybody may press it? */
    fun isPricedEntry(look: Look, node: Int): Boolean = pricedEntry(look, node) != null

    /** "booknow" says nothing, "book now" does. */
    private fun sure(name: String): Int = listOf(ButtonKind.UNKNOWN, ButtonKind.CALM, ButtonKind.GOES_ON, ButtonKind.TAKES, ButtonKind.COMMITS).indexOf(ButtonKind.of(listOf(name)))

    /**
     * The Enter key does what the button of the page does. That is the one beside the field, if there is one: in a chat "Send", and not
     * the one that sends money. Otherwise every button below it may be the one. A search only searches.
     */
    private fun likeItsButton(look: Look, field: Int): Rule? {
        val nodes = look.screen.nodes
        val f = nodes[field]
        if (SentText.isSearch(look, field)) return null
        val buttons = buttons(look, field)
        val beside = buttons.filter { nodes[it].box.centerY in f.box.top..f.box.bottom }
        val doing = beside.filter { ButtonKind.of(look.namesOf(it).map(Clean::text)) != ButtonKind.CALM }.ifEmpty { beside.filter { b -> look.namesOf(b).any { Meaning.SEND in Label(it).reading.meanings } } }
        doing.maxByOrNull { nodes[it].box.right }?.let { b -> if (press(look, b) == null) return null }
        val below = buttons.filter { nodes[it].box.top >= f.box.top }
        // "Next" right below the field answers this question, whatever else is sold further down.
        val next = below.filterNot(beside::contains).minByOrNull { nodes[it].box.top }
        if (beside.isEmpty() && next != null && ButtonKind.of(look.namesOf(next).map(Clean::text)) == ButtonKind.GOES_ON && press(look, next) == null) return null
        return (beside + below).firstNotNullOfOrNull { b -> press(look, b)?.takeIf { it == Rule.MONEY || it == Rule.DELETE_ACCOUNT } }
    }

    private fun buttons(look: Look, field: Int): List<Int> {
        val nodes = look.screen.nodes
        val f = nodes[field]
        fun web(i: Int) = look.screen.upwards(i).drop(1).firstOrNull { nodes[it].role == Role.WEB }
        return nodes.indices.filter { i ->
            val b = nodes[i]
            b.window == f.window && b.clickable && !b.editable && b.role != Role.TAB && look.visible(i) && web(i) == web(field) && !look.screen.isAbove(i, field) &&
                look.rowOf(i)?.let { look.isWholeRow(i, it.second) && nodes[i].role != Role.BUTTON } != true
        }
    }

    private fun buttonsBelow(look: Look, field: Int): List<Int> = buttons(look, field).filter { look.screen.nodes[it].box.bottom > look.screen.nodes[field].box.top }

    /**
     * May a finger go this way? A press looks for its button, a moving finger may meet one: what lies under its start counts,
     * and everything it passes. A way of one point is a touch.
     * @param list what is scrolled with it, if that is known
     */
    fun finger(look: Look, way: List<Pair<Float, Float>>, list: Int? = null): Hit? {
        val f = Finger(look, way, list)
        return worst(look, f.sliders, isSlider = true) ?: worst(look, f.buttons, isSlider = false)
    }

    /** The slider that the user pulled here and that the app never pulls itself. Null when he only scrolled or turned a page. */
    fun slide(look: Look, way: List<Pair<Float, Float>>): Hit? {
        val f = Finger(look, way)
        return worst(look, f.pulled, isSlider = true)?.let { Hit(f.sign(it.node), it.rule, isSlider = true) }
    }

    /**
     * Something small that is held and pulled along inside of a low, wide bar, like the knob for "Pay" that has no words at all. Nobody can
     * know what happens at its end, so that is always his. Null for everything that is only carried over the page.
     */
    fun bar(look: Look, way: List<Pair<Float, Float>>): Int? {
        val (fromX, fromY) = way.first().let { (x, y) -> x.toInt() to y.toInt() }
        val (toX, toY) = way.last().let { (x, y) -> x.toInt() to y.toInt() }
        val across = abs(toX - fromX)
        if (across <= abs(toY - fromY)) return null
        val leaf = look.at(fromX, fromY) ?: return null
        val nodes = look.screen.nodes
        // A row is pushed aside like that.
        if (look.rowOf(leaf) != null) return null
        val knob = look.pressable(leaf) ?: leaf
        for (i in look.screen.upwards(leaf)) {
            // Chips, pictures and tabs in one line are only moved along.
            if (nodes[i].scrollable || nodes[i].role.holdsRows || nodes[i].role == Role.PAGER) return null
            val b = nodes[i].box
            val isBar = i != knob && b.height * LOW <= look.area.height && b.width * 2 >= look.area.width && nodes[knob].box.width * 5 <= b.width * 2
            if (isBar && b.contains(toX, toY)) {
                return knob.takeIf { across * 5 >= b.width * 2 && look.screen.below(i).count { nodes[it].clickable && look.visible(it) } <= 2 }
            }
        }
        return null
    }

    /** So many such bars fit on a page, one below the other. */
    private const val LOW = 8

    /** Pulled and not pressed. Nobody hears of that the way they hear of a press. */
    fun isSlider(look: Look, node: Int): Boolean = Slides.isSlider(look, node)

    /** What ends everything comes first. */
    private fun worst(look: Look, which: List<Int>, isSlider: Boolean): Hit? =
        which.mapNotNull { i -> press(look, i)?.let { Hit(i, it, isSlider) } }.minByOrNull { if (it.rule.yourTurn == null) 0 else 1 }

    private val out = setOf(
        Meaning.BACK, Meaning.CANCEL, Meaning.CLOSE, Meaning.NO, Meaning.DECLINE, Meaning.HELP, Meaning.INFO, Meaning.HOME, Meaning.SEARCH, Meaning.SETTINGS,
        Meaning.COPY, Meaning.HIDE, Meaning.COLLAPSE, Meaning.EXPAND, Meaning.LESS, Meaning.MORE, Meaning.MENU, Meaning.OPTIONS,
    )

    private fun leadsOut(names: List<String>): Boolean {
        val known = names.flatMap { Label(it).reading.meanings }
        return known.isNotEmpty() && known.all { it in out }
    }

    private fun said(look: Look): List<String> = look.screen.nodes.indices.filter(look::visible).flatMap { i ->
        look.screen.nodes[i].let { listOfNotNull(it.text, it.hint, it.description) }
    }.map(Clean::text)

    private fun titles(look: Look, node: Int): List<String> {
        val s = look.screen
        val own = s.windows.getOrNull(s.nodes[node].window)?.title
        return (listOfNotNull(own, s.title) + s.paneTitles + heading(look, node)).map(Clean::text).filter { it.isNotEmpty() }.distinct()
    }

    /** Many apps don't name their window, but write the title at the top. */
    private fun heading(look: Look, node: Int): List<String> {
        val s = look.screen
        val page = PageSigns.of(look, node)
        val w = page.page
        // Below the name of the chat may stand what somebody wrote.
        val isInChat = (s.nodes[node].editable || page.isBesideField) && Persons.isChat(look)
        return s.nodes.indices.filter { i ->
            val t = s.nodes[i]
            look.visible(i) && t.window == s.nodes[node].window && t.text.usable() != null && !t.clickable && !t.editable &&
                t.box.top < w.top + w.height * 0.14f && (t.text?.length ?: 0) < 40 && look.rowOf(i) == null
        }.take(if (isInChat) 1 else 3).mapNotNull { s.nodes[it].text }.let { all -> if (all.firstOrNull()?.let { Words.toDo.matches(Clean.text(it)) } == true) all.take(1) else all }
    }
}

/** Many apps lay an empty button over the words. Then the words under it are its name. */
private object Touched {
    /** Something this big is no button but the page. */
    private const val BUTTONS = 5

    fun name(look: Look, node: Int): String? {
        val s = look.screen
        val b = s.nodes[node]
        if (b.editable || b.box.area * BUTTONS > look.area.area) return null
        return s.nodes.indices.filter { i ->
            val t = s.nodes[i]
            i != node && t.window == b.window && look.visible(i) && !t.editable && t.text.usable() != null && b.box.contains(t.box.centerX, t.box.centerY) && t.box.area <= b.box.area
        }.takeIf { it.isNotEmpty() }?.joinToString(" ") { Clean.text(s.nodes[it].text) }
    }
}

/** What a button is called when its words only look like others, or when only the app itself has a name for it. */
private object Hidden {
    fun any(look: Look, node: Int, written: List<String>, isMeant: (String) -> Boolean): Boolean =
        written.any { w -> (Disguise.looks(w) + Disguise.apart(w)).any(isMeant) || Disguise.joined(w)?.let(isMeant) == true } || isNameless(written) && isMeant(Disguise.id(look.screen.nodes[node].viewId))
    fun isMoney(look: Look, node: Int, written: List<String>): Boolean =
        written.any { w -> (Disguise.looks(w) + Disguise.apart(w)).any(Money::isWord) || Money.isPartOfName(Clean.text(w).takeIf { ' ' !in it }.orEmpty()) || Disguise.joined(w)?.let { Money.isPartOfName(it) || Deals.isOne(it) } == true } ||
            isNameless(written) && Money.isPartOfName(Disguise.id(look.screen.nodes[node].viewId))

    private fun isNameless(written: List<String>): Boolean = written.all { it.isBlank() }
}
