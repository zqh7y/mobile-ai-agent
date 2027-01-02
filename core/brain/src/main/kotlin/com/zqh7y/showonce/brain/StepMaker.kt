package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.run.Place
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawClick
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WaitProfile
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason
import java.time.LocalDate
import kotlin.math.abs

/** What the step maker has to know about this phone. */
class ShowContext(
    val ownPackage: String,
    /** Home screens, the recent apps page, the notification shade. Presses there only open apps. */
    val launchers: Set<String>,
    val today: LocalDate,
    val noTouch: Set<String> = emptySet(),
    val appName: (String) -> String = { it.substringAfterLast('.') },
    val signer: (String) -> String? = { null },
    /** Only one step is shown again or added. What is on the page then, the task has opened and written. */
    val inMiddle: Boolean = false,
    /** Android itself calls this app a game. */
    val isGame: (String) -> Boolean = { false },
    /** Android never lets this app go online, bill, call or send a text message, or it is a game that can't bill. Nothing in it can cost anything. */
    val isFree: (String) -> Boolean = { false },
)

/** Why watching has to end by itself. */
enum class WatchStop { OFF_LIMITS, HIDDEN_SCREEN, DANGER, TOO_LONG }

/**
 * Turns what was noticed during a show into steps. Feed it everything in order with [add].
 *
 * It is one plain piece of logic without Android, so recorded traces from a virtual phone are its tests.
 */
class StepMaker(private val context: ShowContext, private val hash: WordHash) {
    /** A step that may still change: what happens after a press belongs to the press. */
    private class Open(val step: Step, val at: Long, val before: Look?, val node: Int?, val fieldKey: String? = null)

    private val done = ArrayList<Step>()

    /** Presses on a place after which the page was another one. */
    private val reacted = HashSet<String>()

    /** Since when a page of the phone itself is in front. */
    private var betweenSince: Long? = null

    /** Opens the app that came up without the user, in case he does something there. */
    private var cameUp: Step? = null
    private val secrets = Secrecy()
    private val money = MoneyApps(context.isGame)

    /** What the part of the page said that was scrolled out of view, by the step pressed there. */
    private val outOfView = HashMap<String, Set<String>>()

    /** "To: Ruth", by the step that sends there. Ruth is the one he picked or typed before. */
    private val addressed = HashMap<String, String>()

    /** The groups that were opened, as far as their rows told that others write there. */
    private val groups = LinkedHashSet<String>()

    /** Entries with a price in them, by the step that pressed one. */
    private val priced = HashSet<String>()

    /** What stood around each press, by its step. */
    private val proofs = HashMap<String, LastPress.Proof>()

    /** The last password or code. Of the text itself nothing is known here. */
    private class Typed(val step: String, val look: Look, val node: Int, val key: String)

    private var typedSecret: Typed? = null

    /** The password step that so far is only a finger on the field. No letter was told. */
    private var onlyTouched: String? = null
    private var typedText: Typed? = null
    private var open: Open? = null
    private var look: Look? = null
    private var lookAt = 0L
    private var lastTouch: RawTouch? = null

    /** What the page looked like right before it. */
    private var touchedOn: ScreenPrint? = null

    /** The page after the last press, as far as the finger only scrolled it since then. */
    private var scrolledOn: Look? = null
    private var lastPressAt = Long.MIN_VALUE / 2
    private var lastPressNode: Int? = null
    private var usedTouchAt = Long.MIN_VALUE
    private var lastStepAt = 0L

    /** Since then the page stands there as it is. */
    private var cameAt = 0L

    /** The last press that could choose something. Typing only ends with the press after it, so it doesn't count. */
    private var lastChoiceAt = 0L
    private var front: String? = null
    private var typedSincePress = false

    /** The typing during which the keyboard was seen on the page. */
    private var keysSeen: String? = null

    /** A field was emptied in one go: by the user, by the app after "Send", or by Enter. What comes next tells. */
    private class Emptied(val at: Long, val look: Look, val node: Int)

    private var emptied: Emptied? = null

    /** A press while something stood in a text field. The page will show if the text went along. */
    private class Carried(val id: String, val at: Long, val before: Look, val texts: List<SentText.Typed>, val leadsAway: Boolean, val name: String?) {
        /** The page was seen since then, and the text still stood in its field. */
        var didNothing = false

        fun tookIt(now: Look): Boolean =
            now.screen.packageName == before.screen.packageName && texts.any { !isFound(it, now) && SentText.wentWithPress(before, now, it, leadsAway) }

        /** "Anna" was typed, "Anna" was pressed, and now her page is open. The name was only looked up, whatever the field is called. */
        private fun isFound(t: SentText.Typed, now: Look): Boolean =
            name != null && Clean.text(name) == Clean.text(t.text) && Persons.isCalled(now, name) && Persons.isChat(now)
    }

    private val carried = ArrayList<Carried>()

    /** All of these presses by their steps, and who would get the text. */
    private val carriers = HashMap<String, String?>()

    /** What went along with these goes to somebody whose name was never told. */
    private val nobodyKnows = HashSet<String>()

    /** What stood in the title before the last blind press. */
    private var knownTitles = emptySet<String>()

    /** The app chose this page itself, by coming back where it was left. Nothing that was pressed led here. */
    private var asLeft = false

    /** Something with a check mark was pressed on this page. */
    private var hasChecked = false

    /** A row of a chat was pushed aside, and the page didn't answer yet. */
    private var pushed: Look? = null
    private var pushedAt = Long.MIN_VALUE

    /** That was the way to answer one message. The app can't push a row, so whatever goes out next would be no answer. */
    private var isAnswering = false

    /** Steps that send such an answer. */
    private val answers = HashSet<String>()
    private var pendingSwipes = ArrayList<Swiped>()

    /** These wheels are being turned, and the page was like this when the finger came. */
    private val wheels = ArrayList<Swiped>()

    /** A sheet that was dragged to another height. It doesn't scroll, so nobody finds what lies in it without the same swipe. */
    private var sheet: Swiped? = null

    /** When the finger met a little picture inside a big button. */
    private var innerAt = Long.MIN_VALUE

    /** @property on the page before it. */
    private class Swiped(val swipe: Swipe, val touch: RawTouch, val on: Look)

    /** The finger rested on it and then moved. Nobody knows yet whether it came along. */
    private var held: Held? = null
    private var ids = 0

    var stop: WatchStop? = null
        private set

    val steps: List<Step> get() = done + listOfNotNull(open?.step)

    /** Something may have been carried away, and only the next looks at the page tell. */
    val isHolding: Boolean get() = held != null

    fun add(e: Raw) {
        if (stop != null) return
        // Whatever he does next, he does on the page as it is now. But many apps tell about the long press while the thing is still carried.
        if (e !is RawScreen && e !is RawClick) putDown()
        when (e) {
            is RawScreen -> seen(e.at, e.screen)
            is RawTouch -> touched(e)
            is RawClick -> clicked(e)
            is RawText -> typed(e)
            is RawKey -> key(e)
        }
        if (steps.size > Task.MAX_STEPS) {
            open = null
            while (done.size > Task.MAX_STEPS) done.removeAt(done.lastIndex)
            stop = WatchStop.TOO_LONG
        }
    }

    fun undo() {
        emptied = null
        carried.clear()
        val isCarrying = held?.let { h -> look?.let(h::isMoved) } == true
        held = null
        if (isCarrying) return
        if (open != null) {
            open = null
        } else if (done.isNotEmpty()) {
            done.removeAt(done.lastIndex)
        }
        pendingSwipes.clear()
        sheet = null
        wheels.clear()
    }

    /** The show is over. */
    fun finish(): List<Step> {
        putDown()
        letGo()
        // A feed that was only swiped: then swiping was the task.
        flushSwipes()
        takeOut()
        close()
        // The finger only looked what is behind the field, and nothing came of it. Nobody has to type a password for that every day.
        if (done.size > 2) done.lastOrNull()?.takeIf { it.id == onlyTouched && !it.expected.newScreen && it.expected.shows.isEmpty() }?.let { done.remove(it) }
        done.replaceAll { s -> if (s.kind == StepKind.SET_SWITCH && menus[s.id]?.isStill == true) s.copy(kind = StepKind.PRESS, values = StepValues()) else s }
        // He was done before the page could show anything. In doubt it went out.
        carried.filter { it.at >= lookAt && !it.leadsAway }.forEach { sends(it.id) }
        // Now and then the user is quicker than the page. The same button sends every time.
        val senders = done.filter { it.once }.map { it.copy(once = false) }
        done.filter { s -> !s.once && s.id in carriers && senders.any { Groups.alike(it, s) } }.forEach { sends(it.id) }
        // Going home at the very end only leads back to us.
        while (done.lastOrNull()?.kind == StepKind.HOME) done.removeAt(done.lastIndex)
        weigh()
        val out = ArrayList<Step>()
        for ((i, s) in done.withIndex()) {
            // Home is on the way to the next app and says nothing.
            if (s.kind == StepKind.HOME && done.getOrNull(i + 1)?.kind == StepKind.OPEN_APP) continue
            out += s
        }
        return out
    }

    /**
     * In an app that takes money he is asked about the press that everything before it led to. All others remember that
     * they were looked at, so an offer on another day changes nothing about them.
     */
    private fun weigh() {
        done.replaceAll { s -> if (s.id in priced && !onlyOpened(s)) paid(s) else s }
        val last = LastPress.among(done, proofs)
        val unknown = Harmless.unknown(done, proofs, money)
        done.replaceAll { s ->
            val app = s.mark?.packageName ?: s.values.appPackage
            if (s.doer != Doer.APP || app == null || s.id !in last && !LastPress.isPress(s)) return@replaceAll s
            val isOpened = justOpened(s) || context.isFree(app) && endsNothing(s)
            val known = (s.doubt ?: Doubt()).let { if (isOpened) Doubt(fine = it.open + it.fine) else it }
            val takes = s.id in last && money.takes(app) && !isOpened
            val asks = takes || s.id in unknown && !isOpened
            val hidden = outOfView[s.id].orEmpty().map(hash::of) + addressed[s.id]?.let { Addressed.signs(it) }.orEmpty().map(hash::of) +
                groups.map { hash.of(Kinds.signOfOthers(it)) }
            // He is asked about the button, so his answer is about the whole page.
            val open = known.open + (if (asks) setOf(hash.of(if (takes) MoneyApps.TAKES else MoneyApps.UNKNOWN)) else emptySet())
            s.copy(
                doubt = if (open.isEmpty()) {
                    known.copy(fine = known.fine + hidden + hash.of(MoneyApps.LOOKED))
                } else {
                    known.copy(open = open + hidden, fine = if (asks) known.fine else known.fine + hash.of(MoneyApps.LOOKED))
                },
            )
        }
    }

    /** Nothing is lost by it either, as far as the button and the page tell. */
    private fun endsNothing(s: Step): Boolean = s.doubt?.open.isNullOrEmpty() &&
        LastPress.namesOf(s).none { Words.erasing.matches(it) } && proofs[s.id]?.let { it.endsHere || it.endsIts || it.isBinding } != true

    /** An entry with a price led to a page about it, and nothing there says that it was bought. */
    private fun onlyOpened(s: Step): Boolean = s.expected.newScreen && proofs[s.id]?.let { it.isOpened && !it.isTaken && !it.isPaid && !it.isTold } == true

    /** A row or a card without a sum in it led to a page with its name on it. Whatever else is sold there, it wasn't this press. */
    private fun justOpened(s: Step): Boolean =
        onlyOpened(s) && proofs[s.id]?.let { p -> p.entry?.hasPrice == false && !p.endsHere && !p.asksHere && !p.isBinding } == true

    private fun paid(s: Step): Step =
        s.copy(kind = StepKind.YOUR_TURN, doer = Doer.USER, values = s.values.copy(yourTurn = YourTurnReason.MONEY), doubt = null, once = false)

    // ---- What was noticed -------------------------------------------------------------------------------------------

    private fun seen(at: Long, screen: Screen) {
        if (screen.packageName == context.ownPackage) return
        when (Guard.screen(screen, context.noTouch)) {
            Rule.OFF_LIMITS_APP -> {
                // Opening the bank was the last thing the user did. It isn't part of the task.
                dropLeadingTo(screen.packageName, at)
                stop = WatchStop.OFF_LIMITS
                return
            }

            Rule.HIDDEN_SCREEN -> {
                stop = WatchStop.HIDDEN_SCREEN
                return
            }

            else -> Unit
        }
        val now = Look(screen)
        secrets.seen(now)
        sentWithEnter(at, now)
        entered(at, now)
        sentWithPress(at, now)
        if (now.still != look?.still) cameAt = at
        look = now
        lookAt = at
        held?.let { if (at >= it.endsAt || at >= it.settlesAt && it.isMoved(now)) putDown() }
        wheels.toList().forEach { turnedWheel(it, now) }
        menus.values.forEach { it.see(now) }
        money.seen(now)
        pushed?.let { if (quotes(it, now)) isAnswering = true }
        if (isAnswering) pushed = null
        settle(now)
        val pkg = screen.packageName
        if (isBetween(pkg)) {
            betweenSince = betweenSince ?: at
            return
        }
        if (pkg != front) appChanged(at, front, pkg, betweenSince)
        front = pkg
        betweenSince = null
    }

    /** Another app came to the front. Opened from the home screen, reached through a press inside the last one, or on its own? */
    private fun appChanged(at: Long, old: String?, new: String, between: Long?) {
        cameUp = null
        if (new in context.launchers) return
        val o = open
        val finger = lastTouch?.at ?: Long.MIN_VALUE
        // Coming back to the app that was already open, for example after a look at the recent apps.
        val last = steps.lastOrNull { it.kind == StepKind.OPEN_APP || it.mark != null }
        val lastPackage = last?.values?.appPackage ?: last?.mark?.packageName
        if (steps.isNotEmpty() && lastPackage == new && steps.last().kind != StepKind.HOME) return
        val byUser = old == null || old in context.launchers || between != null && finger >= between
        if (!byUser) {
            if (o?.step?.kind == StepKind.BACK && isNoWayBackTo(new, old)) {
                open = null
                start(openStep(at, new), at, null, null)
                return
            }
            // On a slow phone it takes long until the other app is there. But then no finger did anything in between.
            val led = o != null && o.step.kind in leading && at - o.at < if (finger <= o.at) SLOW_APP_MILLIS else APP_OPENS_MILLIS
            // A call comes in. Only if he does something there, the app has to be opened first.
            if (!led) cameUp = openStep(at, new)
            return
        }
        // Back or home that led to the home screen only served to get to the next app.
        while (steps.lastOrNull()?.kind == StepKind.HOME) undo()
        start(openStep(at, new), at, null, null)
    }

    /**
     * A quick swipe along the edge from one app to another looks like "back". But "back" leads out of an app to the one that opened it, and
     * this one was opened by hand: from there it would lead to the home screen. So the other app was fetched.
     */
    private fun isNoWayBackTo(new: String, old: String): Boolean {
        fun app(s: Step) = s.mark?.packageName ?: s.values.appPackage
        val k = done.indexOfLast { it.kind == StepKind.OPEN_APP }
        if (k < 0 || app(done[k]) != old || done.drop(k).any { s -> app(s).let { it != null && it != old } }) return false
        return done.zipWithNext().none { (a, b) -> app(a) == new && app(b) == old && b.kind != StepKind.OPEN_APP }
    }

    /** A place has no button that could be missing on another page. So at least it is kept which page the app opened with. */
    private fun firstPage(l: Look) {
        val s = done.lastOrNull()?.takeIf { it.kind == StepKind.OPEN_APP && it.values.appPackage == l.screen.packageName && it.expected.screen == null }
        val page = l.print(hash)
        // A game that tells nothing is known by just that: whatever has words there tomorrow is something else.
        if (s != null) done[done.lastIndex] = s.copy(expected = s.expected.copy(screen = page))
    }

    private fun openStep(at: Long, app: String): Step =
        Step(
            nextId(),
            StepKind.OPEN_APP,
            values = StepValues(appPackage = app, appName = context.appName(app).ifBlank { app }, signer = context.signer(app)),
            wait = waited(at),
        )

    /** Pages of the phone come between two apps, or on top of one: a question, the notifications, an empty page for a moment, or no page of anybody. */
    private fun isBetween(pkg: String): Boolean = pkg.isBlank() || isSystem(pkg) || pkg in Guard.systemDialogs

    private fun touched(e: RawTouch) {
        // What the press did was seen before the finger moved on.
        scrolledOn = look?.takeIf { e.kind == TouchKind.MOVE && open?.let { o -> lookAt > o.at && !o.step.once } == true }
            ?.takeIf { scrolledOn != null || open?.step?.expected?.newScreen == false }
        lastTouch = e
        touchedOn = look?.print(hash)
        val l = look ?: return
        when (e.kind) {
            TouchKind.TAP -> {
                val inner = l.at(e.x, e.y)?.takeIf { Inner.isOne(l, it) }
                press(e.at, l, inner ?: l.pressedAt(e.x, e.y), e.x, e.y, hold = false)
                if (inner != null) innerAt = e.at
            }

            TouchKind.TWICE -> press(e.at, l, l.pressedAt(e.x, e.y), e.x, e.y, hold = false, twice = true)

            TouchKind.HOLD -> press(e.at, l, l.pressedAt(e.x, e.y), e.x, e.y, hold = true)

            TouchKind.MOVE -> moved(l, e)

            TouchKind.PINCH, TouchKind.OUTSIDE -> Unit
        }
    }

    private fun clicked(e: RawClick) {
        val l = look ?: return
        // An app can press its own buttons. Only a press with a finger shortly before counts.
        val touch = lastTouch
        // The glass gives a long press on only when the finger is gone, and then it takes its time once more.
        if (touch?.kind == TouchKind.HOLD && !e.hold && wasShort(e, l, HOLD_AGAIN_MILLIS)) return
        if (touch == null || e.at - touch.at > FINGER_MILLIS) return
        // With the glass on, the finger already told us. The event only repeats it.
        if (touch.kind != TouchKind.OUTSIDE) {
            // The big button says that it took the finger, and not the little picture in it.
            if (!e.hold) if (touch.at == innerAt) tookIt(e) else tookInstead(e, touch)
            return
        }
        // An app that has nothing for a long press lets the phone make a short one of it as soon as the finger is gone.
        if (!e.hold && touch.at == usedTouchAt && wasShort(e, l, HOLD_ENDS_MILLIS)) return
        // One finger, one press. A row that presses its own switch tells about both.
        if (touch.at == usedTouchAt) return
        val node = e.node ?: return
        if (e.at - lastPressAt < SAME_PRESS_MILLIS &&
            lastPressNode?.let { it == node || l.screen.isAbove(it, node) || l.screen.isAbove(node, it) } == true
        ) {
            return
        }
        val b = l.screen.nodes[node].box
        usedTouchAt = touch.at
        press(e.at, l, if (e.hold) node else l.pressable(node) ?: node, b.centerX, b.centerY, e.hold)
    }

    private fun tookIt(e: RawClick) {
        innerAt = Long.MIN_VALUE
        val o = open?.takeIf { it.at == lastPressAt } ?: return
        val before = o.before ?: return
        val outer = before.pressable(o.node ?: return) ?: return
        if (look !== before || e.node != outer) return
        open = null
        before.screen.nodes[outer].box.let { press(o.at, before, outer, it.centerX, it.centerY, hold = false) }
    }

    /**
     * The frame around a list lay over the field, or a message over a button. They can't be pressed, the finger went through them, and the app
     * says which button at this very point got it.
     */
    private fun tookInstead(e: RawClick, touch: RawTouch) {
        val o = open?.takeIf { it.at == lastPressAt && it.step.kind != StepKind.HOLD && !it.step.values.twice } ?: return
        val before = o.before?.takeIf { it === look } ?: return
        val node = e.node?.takeIf { it != lastPressNode && before.visible(it) && before.screen.nodes[it].clickable } ?: return
        if (lastPressNode?.let(before::pressable) != null) return
        if (before.screen.nodes[node].box.let { touch.x !in it.left..it.right || touch.y !in it.top..it.bottom }) return
        open = null
        press(o.at, before, node, touch.x, touch.y, hold = false)
    }

    /** The long press of the same finger on the same button was none. @return whether it was put right */
    private fun wasShort(e: RawClick, l: Look, millis: Long): Boolean {
        val o = open?.takeIf { it.step.kind == StepKind.HOLD && it.at == lastPressAt && e.at - it.at <= millis } ?: return false
        val before = o.before ?: return false
        val node = e.node ?: return false
        val held = o.node ?: return false
        if (o.step.expected.newScreen || l.screen.packageName != before.screen.packageName) return false
        val twin = l.screen.nodes[node]
        if (before.screen.nodes[held].let {
                it.box != twin.box || it.viewId != twin.viewId || it.text != twin.text || it.description != twin.description
            }
        ) {
            return false
        }
        open = null
        val b = twin.box
        press(o.at, before, before.pressable(held) ?: held, b.centerX, b.centerY, hold = false)
        return true
    }

    private fun press(at: Long, l: Look, node: Int?, x: Int, y: Int, hold: Boolean, twice: Boolean = false) {
        letGo()
        lastPressAt = at
        lastPressNode = node
        typedSincePress = false
        // "Send" empties the field before anybody hears of the press.
        val byPress = emptied?.let { e -> (lastTouch?.at ?: at) <= e.at && at - e.at < APP_FILLS_MILLIS } == true
        if (byPress) emptied = null else takeOut()
        if (isOutside(l, node)) return
        // A finger that only waits. The page comes by itself, today and tomorrow.
        if (node != null && l.isLoading && isWaitingCircle(l, node)) return
        if (isForbiddenApp(l, node?.let { l.screen.nodes[it].window } ?: l.windowAt(x, y))) return
        val pkg = l.screen.packageName
        val s = l.screen
        // Nothing says tomorrow that the pages have to be turned first, and the same button on the first one would be pressed.
        val on = pendingSwipes.firstOrNull()?.on
        if (on != null && node != null && l.openTab(hash) == null && Pagers.turned(on, l) && Pagers.hadSame(on, l, node)) flushSwipes()
        pendingSwipes.clear()
        sheet?.let { if (node != null && Pagers.cameWithSheet(it.on, l, node)) pendingSwipes += it }
        flushSwipes()
        sheet = null

        if (!hold && !twice && isSecondTap(at, l, x, y)) return
        val rule = node?.let { Guard.press(l, it) }
        if (node == null || rule == null && (isEmptyFrame(l, node) || twice && Place.isFilm(l, node))) {
            val isOnSurface = Ways.isOnSurface(l, x, y)
            val step =
                Step(
                    nextId(),
                    StepKind.PRESS_PLACE,
                    values = StepValues(
                        x = x.toFloat() / s.width,
                        y = y.toFloat() / s.height,
                        isWide = s.width > s.height,
                        appPackage = pkg,
                        twice = twice,
                        stood = if (hold && isOnSurface) lastTouch?.millis?.coerceIn(SHORT_HOLD, SLOW_DRAWING) else null,
                    ),
                    wait = waited(at, isBlind = true),
                    // In a web page only the names are missing, and nobody knows what opens when something without a name is held.
                    // A game that is one big picture has no names to miss.
                    doer = if (hold && !isOnSurface || l.at(x, y)?.let(s::isInWeb) == true && node?.let { Place.isPicture(l, it) } != true) {
                        Doer.USER
                    } else {
                        Doer.APP
                    },
                )
            start(step, at, l, null)
            firstPage(l)
            return
        }
        if ((rule == Rule.PASSWORD || rule == Rule.CODE) && isTypedAlready(l, node, fieldKey(l, node))) return
        if (rule !=
            null
        ) {
            forbidden(rule, at, l, node)
        } else {
            start(pressStep(at, l, node, MarkMaker.mark(l, node, hash, context.signer(pkg)), hold, twice).copy(doubt = doubt(l, node)), at, l, node)
        }
    }

    /**
     * In a game the glass doesn't wait for a second tap, so two quick ones come as two presses. Pressed one after the other with a look at the
     * page in between they would be no double tap any more.
     */
    private fun isSecondTap(at: Long, l: Look, x: Int, y: Int): Boolean {
        val o = open?.takeIf { it.step.kind == StepKind.PRESS_PLACE && it.step.doer == Doer.APP && it.node == null } ?: return false
        val v = o.step.values
        if (v.twice || v.stood != null || at - o.at !in 1..SECOND_TAP || !Ways.isOnSurface(l, x, y)) return false
        val near = l.screen.width.coerceAtMost(l.screen.height) * NEAR
        if (abs((v.x ?: return false) * l.screen.width - x) > near || abs((v.y ?: return false) * l.screen.height - y) > near) return false
        open = Open(o.step.copy(values = v.copy(twice = true)), o.at, o.before, null)
        return true
    }

    /** Nothing forbids it, but the page speaks of money or of an end. He is asked about it after the show. */
    private fun doubt(l: Look, node: Int, enter: Boolean = false): Doubt? =
        Guard.perhaps(l, node, enter).takeIf { it.isNotEmpty() }?.let { signs -> Doubt(open = signs.mapTo(HashSet(), hash::of)) }

    /** On another day the page may stand further down. What it says there today is no news then. */
    private fun unrolled(l: Look, node: Int, s: Step) {
        val whole = l.unrolled() ?: return
        val isEnter = s.kind == StepKind.ENTER
        val signs = Guard.perhaps(whole, node, isEnter) - Guard.perhaps(l, node, isEnter)
        if (signs.isEmpty()) return
        outOfView[s.id] = signs
        if (signs.any(MoneyApps.signs::contains)) money.thanked(l.screen.packageName)
    }

    private fun isWaitingCircle(l: Look, node: Int): Boolean =
        l.screen.nodes[node].role.let { it == Role.PROGRESS || it == Role.METER } && l.pressable(node) == null

    /** On the home screen or in our own app. What is done there is no part of the task. */
    private fun isOutside(l: Look, node: Int?): Boolean {
        val pkg = l.screen.packageName
        if (pkg == context.ownPackage || pkg in context.launchers || isSystem(pkg)) return true
        val window = node?.let { l.screen.windows.getOrNull(l.screen.nodes[it].window)?.packageName } ?: return false
        return window in context.launchers || window == context.ownPackage
    }

    /** A rule keeps the app from doing this. So it is the user's turn in every run, or the show ends here. */
    private fun forbidden(rule: Rule, at: Long, l: Look, node: Int) {
        when (rule) {
            // "Allow Taxi to use the microphone?" comes once and never again. It isn't part of the task.
            Rule.SYSTEM_DIALOG -> Unit

            Rule.EMERGENCY, Rule.HEALTH -> stop = WatchStop.DANGER

            else -> {
                val mark = MarkMaker.mark(l, node, hash, context.signer(l.screen.packageName))
                val step = Step(nextId(), StepKind.YOUR_TURN, mark, values = StepValues(yourTurn = rule.yourTurn), wait = waited(at), doer = Doer.USER)
                start(step, at, l, node)
                // A second finger on this field, before or after the first letter, is the same password.
                if (rule == Rule.PASSWORD || rule == Rule.CODE) {
                    typedSecret = Typed(step.id, l, node, fieldKey(l, node))
                    onlyTouched = step.id
                }
            }
        }
    }

    private fun pressStep(at: Long, l: Look, node: Int, mark: Mark, hold: Boolean, twice: Boolean): Step {
        val s = l.screen
        val n = s.nodes[node]
        val once = Danger.isOnce(l, node)
        val base = Step(nextId(), StepKind.PRESS, mark, wait = waited(at), once = once)
        if (hold) return base.copy(kind = StepKind.HOLD)
        if (twice) return base.copy(values = StepValues(twice = true))
        val holder = l.stateHolder(node)
        if (holder != null && s.nodes[holder].role != Role.RADIO) {
            // Until we see what it became, assume that it flipped.
            return base.copy(kind = StepKind.SET_SWITCH, values = StepValues(switchOn = !s.nodes[holder].checked))
        }
        CalendarPage.dateOf(l, node, context.today)?.let { date ->
            return base.copy(kind = StepKind.PICK_DATE, values = StepValues(date = date.toString(), dateLabel = date.dayOfMonth.toString()))
        }
        if (n.role == Role.SLIDER) {
            val at = lastTouch?.takeIf { it.kind != TouchKind.OUTSIDE && at - it.at <= FINGER_MILLIS }?.let { Sliders.within(n.box, it.x, it.y) }
            return base.copy(values = StepValues(x = at?.first, y = at?.second))
        }
        return pressOrPick(base)
    }

    /** A field that fills its row of the page, like a search above the things to find, is still a field. */
    private fun pressOrPick(s: Step): Step = if (s.mark?.role != Role.FIELD &&
        s.mark?.row?.let { it.whole && it.name != null } == true
    ) {
        s.copy(kind = StepKind.PICK_IN_LIST)
    } else {
        s
    }

    /**
     * An alarm: the switch in its row turns it on, and the row itself opens its page. The switch never moved, so it wasn't meant.
     * A question on top is something else: "Turn it on?" belongs to the switch.
     */
    private fun withoutSwitch(o: Open): Step {
        val s = o.step
        val before = o.before
        if (s.kind != StepKind.SET_SWITCH || before == null || o.node == null) return s
        val state = before.stateHolder(o.node) ?: return s
        val moved = s.mark?.after?.checked.let { it != null && it != before.screen.nodes[state].checked }
        if (!moved && look?.let { opensMenu(before, it) } == true) {
            // Inside of a field it can only be the arrow for its list.
            val arrow = before.screen.nodes[state].box
            val isInField = before.screen.nodes.indices.any { k ->
                before.screen.nodes[k].let { it.editable || it.role == Role.PICKER } && before.visible(k) && k != state &&
                    before.screen.nodes[k].box.contains(arrow)
            }
            if (isInField) return s.copy(kind = StepKind.PRESS, values = StepValues())
            menus[s.id] = Menu(before, state)
        }
        if (!s.expected.newScreen || state == o.node || !before.screen.nodes[state].clickable) return s
        if (moved || look?.let { appWindows(it) > appWindows(before) } == true) return s
        return pressOrPick(s.copy(kind = StepKind.PRESS, values = StepValues()))
    }

    /**
     * The little arrow of a drop-down list calls itself a switch, and it only opens the list. "Quiet" opens one as well and asks for how long, and
     * then it is on. Only the page after the choice tells: what never moved is no switch.
     */
    private class Menu(val before: Look, val state: Int) {
        var isStill = false

        fun see(now: Look) {
            val was = before.screen.nodes[state]
            val name = before.face(state).name
            if (now.screen.packageName != before.screen.packageName || now.screen.windows.size != before.screen.windows.size) return
            val same = now.screen.nodes.indices.filter { i ->
                now.screen.nodes[i].let { it.checkable && it.viewId == was.viewId && it.role == was.role } && now.visible(i) && now.face(i).name == name
            }
            val it = same.singleOrNull() ?: same.singleOrNull { now.screen.nodes[it].box == was.box } ?: return
            isStill = now.screen.nodes[it].checked == was.checked
        }
    }

    private val menus = HashMap<String, Menu>()

    /** A window came that is nothing but a list to choose from. "Turn it on?" has buttons. */
    private fun opensMenu(before: Look, now: Look): Boolean {
        val s = now.screen
        val kinds = setOf(WindowKind.APP, WindowKind.OTHER)
        val old = before.screen.windows.filter { it.kind in kinds }.map { it.box }
        val top = s.windows.indices.singleOrNull { s.windows[it].kind in kinds && s.windows[it].box !in old } ?: return false
        if (s.packageName != before.screen.packageName) return false
        val inside = s.nodes.indices.filter { s.nodes[it].window == top && now.visible(it) }
        return inside.any { s.nodes[it].role.holdsRows } && inside.count { s.nodes[it].text != null } > 1 &&
            inside.none { s.nodes[it].let { n -> n.role == Role.BUTTON || n.checkable || n.editable } }
    }

    private fun moved(l: Look, e: RawTouch) {
        val ends = listOf(e.x.toFloat() to e.y.toFloat(), e.toX.toFloat() to e.toY.toFloat())
        Guard.slide(l, ends)?.let { return slid(it, l, e.at) }
        if (e.stood >= Held.HOLDS) {
            Guard.bar(l, ends)?.let { return pulledKnob(it, l, e.at) }
            held = Held.of(l, e)
        }
        val dx = e.toX - e.x
        val dy = e.toY - e.y
        val swipe = Held.wayOf(dx, dy)
        val node = l.at(e.x, e.y) ?: return
        if (abs(dy) > abs(dx) && Wheels.at(l, node) != null) {
            wheels += Swiped(swipe, e, l)
            return
        }
        val container = l.screen.upwards(node).firstOrNull { l.screen.nodes[it].scrollable || l.screen.nodes[it].role == Role.PAGER }
        val isPages = container != null && (l.screen.nodes[container].role == Role.PAGER || bigPages(l, container))
        if (abs(dx) > abs(dy) && !isPages && l.rowOf(node) != null && Persons.isChat(l)) {
            pushed = l
            pushedAt = e.at
        }
        if (isPages) {
            pendingSwipes += Swiped(swipe, e, l)
        } else if (container == null && Place.isDrawing(l, node)) {
            held = null
            pulled(swipe, l, e, node)
        } else if (container == null && abs(dy) > abs(dx)) {
            sheet = Swiped(swipe, e, l)
        }
    }

    /**
     * A wheel was turned. Without this the run would press "OK" with whatever the wheel stands at that day. A number in a field is written there,
     * and any other wheel is his.
     */
    private fun turnedWheel(w: Swiped, now: Look) {
        val old = w.on.at(w.touch.x, w.touch.y)?.let { Wheels.at(w.on, it) } ?: return
        if (!Wheels.isTurned(w.on, old, now)) return
        val new = Wheels.same(w.on, old, now) ?: return
        val value = Wheels.value(now, new) ?: return
        val at = w.touch.at
        if (now.screen.nodes[value].editable) return typed(RawText(at, now.screen.packageName, value, now.screen.nodes[value].text))
        wheels -= w
        hisWheel(w, old)
    }

    /** Turned twice is still one wheel. */
    private fun hisWheel(w: Swiped, node: Int) {
        val last = open?.takeIf { it.step.kind == StepKind.YOUR_TURN }
        val n = w.on.screen.nodes[node]
        if (last?.node?.let { last.before?.screen?.nodes?.get(it) }?.let { it.viewId == n.viewId && it.box == n.box } == true) return
        // What it stood at that day is not its name.
        pulledKnob(node, w.on, w.touch.at) { it.copy(title = null, text = null, description = null, row = null) }
    }

    /** He goes on. Where a wheel stands that nobody has looked at since, only he knows. */
    private fun letGo() {
        val all = wheels.toList()
        wheels.clear()
        for (w in all.filter { it.touch.at > lookAt }) w.on.at(w.touch.x, w.touch.y)?.let { Wheels.at(w.on, it) }?.let { hisWheel(w, it) }
    }

    /** Nothing says what this knob is for. So it stays his, and he sees that after the show. */
    private fun pulledKnob(node: Int, l: Look, at: Long, named: (Mark) -> Mark = { it }) {
        if (isOutside(l, node) || isForbiddenApp(l, l.screen.nodes[node].window)) return
        lastPressAt = at
        pendingSwipes.clear()
        val mark = named(MarkMaker.mark(l, node, hash, context.signer(l.screen.packageName)))
        val values = StepValues(yourTurn = YourTurnReason.CHOSEN)
        start(Step(nextId(), StepKind.YOUR_TURN, mark, values = values, wait = waited(at), doer = Doer.USER), at, l, node)
    }

    /** The page has settled, or he goes on. If what he held stands somewhere else now, he carried it there. Otherwise he only scrolled. */
    private fun putDown() {
        val h = held ?: return
        held = null
        val now = look ?: return
        if (!h.isMoved(now)) return
        val l = h.look
        val e = h.touch
        val s = l.screen
        if (isOutside(l, h.node) || isForbiddenApp(l, s.nodes[h.node].window)) return
        pendingSwipes.clear()
        for (n in listOfNotNull(h.node, h.onto)) Guard.press(l, n)?.let { return forbidden(it, e.at, l, n) }
        val signer = context.signer(s.packageName)
        val signs = listOfNotNull(h.node, h.onto).mapNotNull { doubt(l, it) }.flatMapTo(HashSet()) { it.open }
        val step = Step(
            nextId(),
            StepKind.HOLD,
            MarkMaker.mark(l, h.node, hash, signer),
            values = placed(h.swipe, l, e).copy(way = emptyList()),
            wait = waited(e.at),
            once = Danger.isOnce(l, h.node) || h.onto?.let { Danger.isOnce(l, it) } == true,
            doubt = if (signs.isEmpty()) null else Doubt(open = signs),
            onto = h.onto?.let { MarkMaker.mark(l, it, hash, signer) },
        )
        start(step, e.at, l, h.node)
        settle(now)
    }

    /** From where to where a finger went, and how. */
    private fun placed(swipe: Swipe, l: Look, e: RawTouch): StepValues {
        val s = l.screen
        val way = Ways.between(e, s.width, s.height)
        return StepValues(
            swipe = swipe,
            x = e.x.toFloat() / s.width,
            y = e.y.toFloat() / s.height,
            toX = (e.toX.toFloat() / s.width).coerceIn(0f, 1f),
            toY = (e.toY.toFloat() / s.height).coerceIn(0f, 1f),
            millis = (e.millis - e.stood).coerceIn(QUICK_PULL, if (way.isEmpty()) SLOW_PULL else SLOW_DRAWING),
            isWide = s.width > s.height,
            appPackage = s.packageName,
            stood = e.stood.takeIf { it >= Held.HOLDS }?.coerceAtMost(LONG_HOLD),
            way = way,
        )
    }

    /** On a drawing nothing scrolls. The finger pulled something from here to there, or the game wants to know which way it went. */
    private fun pulled(swipe: Swipe, l: Look, e: RawTouch, node: Int) {
        if (isOutside(l, node) || isForbiddenApp(l, l.screen.nodes[node].window)) return
        lastPressAt = e.at
        // The line between the dots opens something. It isn't kept, just like a password.
        if (LockPattern.isAsked(l, node)) return forbidden(Rule.PASSWORD, e.at, l, node)
        start(Step(nextId(), StepKind.SWIPE, values = placed(swipe, l, e), wait = waited(e.at, isBlind = true)), e.at, l, null)
        firstPage(l)
    }

    /** "Slide to pay" is done like a press: the page answers, and in a run it is the user's turn. */
    private fun slid(hit: Hit, l: Look, at: Long) {
        lastPressAt = at
        lastPressNode = hit.node
        typedSincePress = false
        takeOut()
        if (isOutside(l, hit.node)) return
        pendingSwipes.clear()
        // Let go too early and pulled once more: that is still one slide.
        val again = open?.takeIf { it.step.kind == StepKind.YOUR_TURN && it.before != null && it.node != null && isSame(it.before, it.node, l, hit.node) }
        if (again == null) forbidden(hit.rule, at, l, hit.node)
    }

    private fun isSame(a: Look, x: Int, b: Look, y: Int): Boolean =
        a.screen.nodes[x].viewId == b.screen.nodes[y].viewId && a.screen.nodes[x].box == b.screen.nodes[y].box && a.face(x).name == b.face(y).name

    /** A feed where one entry fills the screen, like short videos. */
    private fun bigPages(l: Look, container: Int): Boolean {
        val box = l.screen.nodes[container].box
        return box.height * 10 > l.area.height * 7 &&
            l.screen.children(container).any { l.screen.nodes[it].box.height * 10 > box.height * 8 }
    }

    /** The message that is answered stands above the field now, outside of the list. */
    private fun quotes(before: Look, now: Look): Boolean {
        val s = now.screen
        if (s.packageName != before.screen.packageName || !Persons.isChat(now)) return false
        val known = before.screen.nodes.mapNotNullTo(HashSet()) { it.text }
        val field = s.nodes.indices.filter { s.nodes[it].editable && now.visible(it) }.maxOfOrNull { s.nodes[it].box.top } ?: return false
        return s.nodes.indices.any { i ->
            val n = s.nodes[i]
            n.text != null && !n.editable && !n.clickable && now.visible(i) && now.rowOf(i) == null && n.box.bottom <= field + n.box.height &&
                n.box.top * 3 > field * 2 && (n.text !in known || before.screen.nodes.none { it.text == n.text && it.box == n.box })
        }
    }

    private fun flushSwipes() {
        for (p in pendingSwipes.toList()) {
            val touch = p.touch
            val s = look?.screen ?: break
            start(
                Step(
                    nextId(),
                    StepKind.SWIPE,
                    values = StepValues(swipe = p.swipe, x = touch.x.toFloat() / s.width, y = touch.y.toFloat() / s.height, appPackage = s.packageName),
                    wait = waited(touch.at),
                ),
                touch.at,
                look,
                null,
            )
        }
        pendingSwipes.clear()
    }

    private fun typed(e: RawText) {
        val l = look ?: return
        val node = e.node ?: return
        val s = l.screen
        if (s.packageName in context.launchers || s.packageName == context.ownPackage) return
        if (isForbiddenApp(l, s.nodes[node].window)) return
        val o = open
        val key = o?.takeIf { goesOnWriting(it, l, node, e.text) }?.fieldKey ?: fieldKey(l, node)
        val sameField =
            o != null && o.fieldKey == key &&
                (o.step.kind == StepKind.TYPE || o.step.values.yourTurn == YourTurnReason.PASSWORD || o.step.values.yourTurn == YourTurnReason.CODE)
        // Apps empty or fill a field by themselves right after a press: a sent message, a chosen suggestion.
        // Then no finger touched anything in between.
        val untouched = (lastTouch?.at ?: Long.MIN_VALUE) <= (o?.at ?: Long.MIN_VALUE)
        // Whoever takes a text out with the keyboard touched it right before. An app empties its field whenever it is ready.
        val byKey = !untouched && lastTouch?.let { e.at - it.at < KEY_MILLIS } == true
        if (byKey && e.text.isNullOrEmpty()) carried.clear()
        if (o != null && !sameField && o.step.kind in pressing && o.fieldKey != key && untouched && e.at - o.at < APP_FILLS_MILLIS) return
        // "Who picks the movie?" was pressed, and now it stands in the field. However slow the app is, nobody has typed that.
        if (o != null && !sameField && o.step.kind in pressing && o.fieldKey != key && untouched && saysIt(o.step, e.text)) return
        // Some apps tell the text of a field again when the cursor comes into it. Nobody typed what stood there before the finger came.
        if (o != null && !sameField && !e.password && o.step.kind in pressing && untouched && stoodThere(o, s.nodes[node], e.text)) return
        // Some editors put an empty line into a new page by themselves. Nobody typed that.
        if (!sameField && e.text.isNullOrBlank() && !e.password) return
        typedSincePress = true
        val mark = MarkMaker.mark(l, node, hash, context.signer(s.packageName))
        val secret = secrets.reason(l, node, e.password)
        if (secret != null) onlyTouched = null
        if (secret != null && !sameField && isTypedAlready(l, node, key)) return
        val step = if (secret != null) {
            Step(nextId(), StepKind.YOUR_TURN, mark, values = StepValues(yourTurn = secret), wait = waited(e.at), doer = Doer.USER)
        } else {
            val before = s.nodes[node].let { n -> n.text.orEmpty().takeIf { it != n.hint }.orEmpty() }
            Step(nextId(), StepKind.TYPE, mark, values = StepValues(text = e.text.orEmpty(), intoEmpty = before.isBlank()), wait = waited(e.at))
        }
        if (sameField && secret == null && e.text.isNullOrEmpty() && o.step.values.text.orEmpty().isNotEmpty() && !untouched) {
            emptied = emptied ?: Emptied(e.at, l, node)
            return
        }
        if (sameField) {
            emptied = null
            // Letter by letter, but one step.
            val more = when {
                o.step.kind == StepKind.YOUR_TURN -> o.step

                // Now we know what it is. What was noticed until here goes away, too.
                secret != null -> step.copy(id = o.step.id, wait = o.step.wait)

                else -> o.step.copy(values = o.step.values.copy(text = e.text.orEmpty()))
            }
            open = Open(more, e.at, o.before, o.node, key)
            if (secret != null) typedSecret = Typed(more.id, l, node, key)
            return
        }
        // Pressing the field only opened the keyboard. Typing includes that.
        if (o != null && o.fieldKey == key && (o.step.kind == StepKind.PRESS)) open = null
        val first = typedText
        if (secret == null && open == null && first != null && first.key == key && done.lastOrNull()?.id == first.step) {
            // A finger in the text puts the cursor there. It is still the same text, with a letter corrected.
            open = Open(done.removeAt(done.lastIndex).let { it.copy(values = it.values.copy(text = e.text.orEmpty())) }, e.at, first.look, first.node, key)
            return
        }
        start(step, e.at, l, node, key)
        val typed = Typed(step.id, l, node, key)
        if (secret != null) typedSecret = typed else typedText = typed
    }

    private fun saysIt(step: Step, text: String?): Boolean {
        val clean = Clean.text(text).ifEmpty { return false }
        val m = step.mark ?: return false
        return listOf(m.text, m.title, m.description, m.row?.name).any { Clean.text(it) == clean }
    }

    /**
     * The user types the whole password in one go, and the whole code. Pressing the little eye in between, or going to the next
     * small box, isn't a second time.
     */
    private fun stoodThere(o: Open, field: Node, text: String?): Boolean {
        val before = o.before ?: return false
        return !text.isNullOrBlank() && SentText.field(before, field)?.let { before.screen.nodes[it].text } == text
    }

    private fun isTypedAlready(l: Look, node: Int, key: String): Boolean {
        val t = typedSecret ?: return false
        val after = steps.takeLastWhile { it.id != t.step }
        if (after.size == steps.size ||
            after.any { it.kind != StepKind.PRESS && it.kind != StepKind.SET_SWITCH || it.once || it.expected.newScreen }
        ) {
            return false
        }
        val isNextBox =
            l.screen.packageName == t.look.screen.packageName && SecretFields.boxes(l, node).any { l.screen.nodes[it].box == t.look.screen.nodes[t.node].box }
        if (t.key != key && !isNextBox) return false
        // Pressing the field only opened the keyboard.
        if (open?.fieldKey == key && open?.step?.kind == StepKind.PRESS) open = null
        return true
    }

    private fun key(e: RawKey) {
        val pkg = front
        when (e.key) {
            Key.HOME -> {
                flushSwipes()
                if (steps.isNotEmpty() && steps.last().kind != StepKind.HOME) start(Step(nextId(), StepKind.HOME, wait = waited(e.at)), e.at, look, null)
            }

            Key.BACK -> {
                if (pkg == null || pkg in context.launchers || pkg == context.ownPackage) return
                flushSwipes()
                // That was the answer to a question of the phone.
                if (betweenSince != null) return
                // The first back often only hides the keyboard.
                if (look?.screen?.keyboard != null) return
                start(Step(nextId(), StepKind.BACK, wait = waited(e.at)), e.at, look, null)
            }
        }
    }

    /** The text is gone from the field and stands on the page now: Enter sent it. Otherwise the user took it out. */
    private fun sentWithEnter(at: Long, now: Look) {
        val e = emptied ?: return
        val o = open
        // Some keyboards write a new line first. That was the key and not the text.
        val text = o?.step?.values?.text?.trimEnd('\n', '\r')
        if (o == null || o.step.kind != StepKind.TYPE || text.isNullOrBlank() || now.screen.packageName != e.look.screen.packageName) return takeOut()
        if (!SentText.wentOut(e.look, now, text)) {
            // Some chats show a message only when it has arrived.
            if (at - e.at >= ARRIVES_MILLIS) takeOut()
            return
        }
        open = Open(o.step.copy(values = o.step.values.copy(text = text)), o.at, o.before, o.node, o.fieldKey)
        enter(o.step.mark, e.at, e.look, e.node, sends(text, e.look, e.node, now))
    }

    /** Did Enter send it to somebody? Then it counts like the button "Send". */
    private fun sends(text: String, before: Look, node: Int, now: Look): Boolean {
        if (SentText.isSearch(before, node)) return false
        val field = SentText.field(now, before.screen.nodes[node]) ?: return true
        return !SentText.staysInLine(now, now.screen.nodes[field], text)
    }

    private fun enter(field: Mark?, at: Long, before: Look, node: Int?, once: Boolean) {
        emptied = null
        typedSincePress = false
        val step = Step(nextId(), StepKind.ENTER, field, wait = waited(at), once = once)
        val turn = node?.let { Guard.press(before, it, enter = true) }?.yourTurn
        start(
            if (turn ==
                null
            ) {
                step.copy(doubt = node?.let { doubt(before, it, enter = true) })
            } else {
                step.copy(kind = StepKind.YOUR_TURN, values = StepValues(yourTurn = turn), doer = Doer.USER)
            },
            at,
            before,
            node,
        )
    }

    /** Whatever the button is called: if the text went along with the press, it counts like "Send". */
    private fun sentWithPress(at: Long, now: Look) {
        val all = carried.filter { it.tookIt(now) }
        // First "Send", then "Yes" in a question: the last one did it.
        val took = all.filter { it === all.last() || !it.didNothing }
        carried.removeAll { took.isNotEmpty() || it.id != open?.step?.id && at - it.at >= ARRIVES_MILLIS }
        took.forEach { sends(it.id) }
    }

    /** Something is pressed while a text stands in a field. */
    private fun mayTake(step: Step, at: Long, before: Look, node: Int?, texts: List<SentText.Typed>) {
        // What was typed is only what he looked for, and he took what it found.
        if (node != null && texts.all { isLookedFor(before, node, it) }) return
        val leadsAway = Danger.leadsAway(before, node)
        carried.filter { it.at < lookAt }.forEach { it.didNothing = true }
        // Whoever goes back is only quicker than the page.
        if (!leadsAway) carried.removeAll { it.didNothing }
        val picked = whose(before)
        val isUnnamed = (picked ?: openedByName(before))?.let { isUnnamed(step, before, it, hasText = true) } == true
        carriers[step.id] = if (isUnnamed) null else picked ?: leftOpen(before)
        if (carriers[step.id] == null && !isUnnamed && isForSomebody(step, before, texts) && !isOnlyTheApp(before) && !isAddressed(step, before)) {
            nobodyKnows += step.id
        }
        if (!step.once) carried += Carried(step.id, at, before, texts, leadsAway, step.mark?.let { it.row?.name ?: it.title ?: it.text ?: it.description })
    }

    /** The row that was pressed is called like the words in a field above the list. In a chat the field is below. */
    private fun isLookedFor(before: Look, node: Int, t: SentText.Typed): Boolean {
        val wanted = Clean.words(Clean.text(t.text)).ifEmpty { return false }
        if (Persons.isChat(before) || t.field.box.top >= before.screen.nodes[node].box.top) return false
        val row = before.rowOf(node)?.let { (list, row) -> before.rows(list).firstOrNull { it.node == row } }
        // With a single thing found there is no list any more.
        val names = listOfNotNull(row?.name ?: before.face(node).name?.lineSequence()?.first()) + row?.let(CalledToday::namesOf).orEmpty()
        return names.map { Clean.words(Clean.text(it)).take(wanted.size) }.any { n ->
            n.size == wanted.size && n.dropLast(1) == wanted.dropLast(1) && n.last().startsWith(wanted.last())
        }
    }

    private fun leftOpen(before: Look): String? = context.appName(before.screen.packageName).let { app ->
        // The app is nobody. Whoever was led here has the name of the page as the first title, or none.
        if (asLeft) Persons.leftOpen(before, app) else calledLikeOpener(before) ?: Persons.leftOpen(before)?.takeUnless { Compare.names(it, app) }
    }

    /** "Anna" was pressed, in no list that anybody knows as one, and the page that came is called "Anna". A word beside it in the bar is nobody. */
    private fun calledLikeOpener(before: Look): String? = done.takeLastWhile { it.kind !in opens && !it.onlyLeaves }.asReversed().asSequence()
        .filter { it.expected.newScreen && it.kind in pressing && it.person == null && it.mark?.row?.whole != false }
        .mapNotNull { s -> s.mark?.let { it.row?.name ?: it.title ?: it.text ?: it.description } }
        .filter { Label(it).reading.meanings.isEmpty() }.firstOrNull { Persons.isCalled(before, it) }

    /** The one on whose page the last thing was done, when that page was opened by something that is called like him. */
    private fun openedByName(before: Look): String? {
        // The page of the next one.
        if (calledLikeOpener(before) != null) return null
        val here = steps.takeLastWhile { it.kind !in opens && !it.onlyLeaves }
        val name = here.lastOrNull { it.person != null }?.person ?: return null
        return name.takeIf {
            here.any { s ->
                s.kind in pressing && s.person == null && s.expected.newScreen &&
                    (s.mark?.title ?: s.mark?.text ?: s.mark?.description) == name
            }
        }
    }

    /** The show led here, and the page is only called like the app. Or it begins with the name of its first field, like the form for a new note. */
    private fun isOnlyTheApp(before: Look): Boolean = !asLeft && leftOpen(before) == null && Persons.leftOpen(before) != null || Persons.isForm(before)

    /**
     * Whose chat it is was checked a moment ago, and this page says nothing about it: a bar for the message that was held, "1 selected",
     * or the page with the photo. Then nothing about it can be asked for on another day either.
     */
    private fun isUnnamed(step: Step, before: Look, picked: String, hasText: Boolean): Boolean {
        val inChat = steps.takeLastWhile { !(it.kind == StepKind.PICK_IN_LIST && it.person == null) && it.kind !in opens && !it.onlyLeaves }
        val at = inChat.indexOfLast { it.person != null }
        val known = inChat.getOrNull(at)?.person ?: return false
        if (Persons.isOpen(before, known) || Persons.isOpen(before, picked) && picked.none(Char::isDigit)) return false
        // The same page without its title for a moment isn't enough for a text.
        return !hasText && step.kind !in writing || inChat.drop(at).any { it.expected.newScreen }
    }

    /**
     * Outside of a chat, most texts are for the app itself. That is sure when it can't go online and can't send anything,
     * and when only a number was written, like "72.5".
     */
    private fun isForSomebody(step: Step, before: Look, texts: List<SentText.Typed>): Boolean {
        // "62" under "Ratio:" and the name of the player are for the app, wherever on the page their fields are.
        if (texts.isNotEmpty() && texts.all { FormField.isFilled(before, it) } && isOfForm(step, before, texts)) return false
        if (Persons.isChat(before)) return true
        return !(step.kind != StepKind.ENTER && !Danger.goesOut(step.mark) && FormField.isOnForm(before)) &&
            !context.isFree(before.screen.packageName.orEmpty()) && texts.any { t -> t.text.none(Char::isDigit) || t.text.any(Char::isLetter) }
    }

    /**
     * "18:30" above "Send" goes to somebody, whatever the field says. Below a list of lines, or with a little arrow without a word or the Enter
     * key, the same may happen in a language nobody here can read. Then only "Host" or "Weight" are sure.
     */
    private fun isOfForm(step: Step, before: Look, texts: List<SentText.Typed>): Boolean {
        if (step.once) return false
        val name = step.mark?.takeIf { step.kind != StepKind.ENTER }?.let { it.title ?: it.text ?: it.description }
        return texts.all { t ->
            val isSure = FormField.isOne(FormField.hintOf(before, t))
            if (FormField.isBelowLines(before, t)) isSure && name != null else isSure || name != null
        }
    }

    private fun whose(before: Look): String? = Persons.whose(before, done, hash, knownTitles)?.takeUnless(::isMoment)

    /** Behind a blind press and without a name on the page nobody can tell tomorrow who gets it. So the user does that himself. */
    private fun forPerson(step: Step, before: Look, texts: List<SentText.Typed>): Step {
        // "Host" on a page called "Ping" is no message to somebody called Ping.
        if (step.kind == StepKind.TYPE && !step.once && FormField.isOne(step.mark?.hint)) return step
        // What is looked for on a page goes to nobody, whatever stands at the top of it.
        if (step.kind == StepKind.TYPE && !step.once && step.mark?.let(SentText::isSearch) == true && !Persons.isChat(before)) return step
        val hasText = texts.isNotEmpty()
        val picked = whose(before)
        (picked ?: openedByName(before))?.let { if (isUnnamed(step, before, it, hasText)) return step }
        // Above a list with a button for everybody stands "Chats", and that is nobody.
        val m = step.mark
        if (m?.row?.let { it.name != null && !it.whole } == true && picked == null && !Persons.isChat(before)) {
            return step.copy(person = null)
        }
        val isBlind = Persons.isBehindBlind(before, done)
        val person =
            picked
                ?: if (!isBlind &&
                    (step.once || step.kind !in writing)
                ) {
                    leftOpen(before)?.takeIf { !isMoment(it) && (step.once || it.none(Char::isDigit) && !Compare.makesOne(it)) }
                } else {
                    null
                }
        val nobodyKnows =
            person == null &&
                (isBlind && step.isCareful || step.once && hasText && isForSomebody(step, before, texts) && !isOnlyTheApp(before) && !isAddressed(step, before))
        return step.copy(person = person, doer = if (nobodyKnows) Doer.USER else step.doer)
    }

    /** "Photo taken on Dec 25, 2026 9:10 PM" is open, and nobody is called like a day with its hour. */
    private fun isMoment(name: String): Boolean = Clean.text(name).let { Numbers.hasDay(it) && clock.containsMatchIn(it) }

    /** A mail has no title with a name, but a line that says to whom it goes. */
    private fun isAddressed(step: Step, before: Look): Boolean =
        Addressed.line(before, steps.filter { it.id != step.id })?.let { addressed[step.id] = it } != null

    /** "mi" and then "milk" at the same place is one text, also when the field says something else about itself in between. */
    private fun goesOnWriting(o: Open, l: Look, node: Int, text: String?): Boolean {
        val old = o.before?.takeIf { it.screen.packageName == l.screen.packageName }?.let { b -> o.node?.let { b.screen.nodes[it] } } ?: return false
        val written = o.step.values.text.orEmpty()
        val box = l.screen.nodes[node].box
        return o.step.kind == StepKind.TYPE && written.isNotEmpty() && text.orEmpty().startsWith(written) && l.screen.nodes[node].role == old.role &&
            box.centerX in old.box.left..old.box.right && box.centerY in old.box.top..old.box.bottom
    }

    /** What was typed for it belongs to the same person. */
    private fun typedFor(person: String?) {
        if (person == null) return
        for (i in done.indices.reversed()) {
            if (done[i].kind != StepKind.TYPE || done[i].person != null) break
            done[i] = done[i].copy(person = person)
        }
    }

    private fun sends(id: String) {
        fun sending(s: Step) = if (s.id == id) {
            s.copy(once = true, person = carriers[id], doer = if (id in nobodyKnows) Doer.USER else s.doer).let { if (id in answers) his(it) else it }
        } else {
            s
        }
        open = open?.let { Open(sending(it.step), it.at, it.before, it.node, it.fieldKey) }
        done.replaceAll(::sending)
        if (open?.step?.id == id) typedFor(carriers[id])
    }

    /** What stands in the text fields before a press. The last letters may be newer than our last look. */
    private fun typedOn(l: Look): List<SentText.Typed> {
        val all = SentText.typed(l)
        val o = open?.takeIf { it.step.kind == StepKind.TYPE } ?: return all
        val field = o.before?.let { b -> o.node?.let { SentText.field(l, b.screen.nodes[it]) } } ?: return all
        val text = o.step.values.text.orEmpty()
        val others = all.filter { it.field != l.screen.nodes[field] }
        return if (text.isBlank() || SentText.isSearch(l, field)) others else others + SentText.Typed(text, l.screen.nodes[field])
    }

    private fun takeOut() {
        val e = emptied ?: return
        emptied = null
        val o = open ?: return
        if (o.step.kind == StepKind.TYPE) open = Open(o.step.copy(values = o.step.values.copy(text = "")), e.at, o.before, o.node, o.fieldKey)
    }

    /** The keyboard's Search or Enter key can't be seen. A page that changes right after typing gives it away. */
    private fun entered(at: Long, now: Look) {
        val o = open ?: return
        if (o.step.kind == StepKind.TYPE && now.screen.keyboard != null) keysSeen = o.step.id
        val touch = lastTouch ?: return
        if (emptied != null || o.step.kind != StepKind.TYPE || !typedSincePress || touch.kind != TouchKind.OUTSIDE || touch.at < o.at ||
            at - touch.at > 3_000
        ) {
            return
        }
        val before = o.before ?: return
        val last = look ?: return
        val pkg = before.screen.packageName
        if (now.screen.packageName != pkg || last.screen.packageName != pkg) return
        val typedIn = o.node ?: return
        val field = before.screen.nodes[typedIn]
        val still = SentText.field(now, field)?.let { now.screen.nodes[it] }
        val gone = still == null || still.text.isNullOrEmpty() || still.text == still.hint
        // The results may come some looks after the keyboard has gone. Whoever types into a search field waits for nothing else.
        val hadKeys = last.screen.keyboard != null || keysSeen == o.step.id && SentText.isSearch(before, typedIn)
        val keyboardGone = hadKeys && now.screen.keyboard == null
        val isNow = now.print(hash)
        fun isOther(than: ScreenPrint) = isNow.texts.count { it !in than.texts }.let { it >= 3 && it * 2 > isNow.texts.size }
        val otherPage = isOther(before.print(hash))
        // If the page came while he was still typing, the last key only took the keyboard away.
        val byKey = otherPage && touchedOn?.let(::isOther) != false
        val text = o.step.values.text.orEmpty()
        // Not every app tells that it emptied the field.
        val sent = still != null && gone && SentText.wentOut(last, now, text)
        if (!sent && !(keyboardGone && (gone || byKey)) && !(gone && otherPage)) return
        val node = SentText.field(last, field)
        enter(o.step.mark, touch.at, last, node, once = sent && node != null && sends(text, last, node, now))
    }

    // ---- Steps ------------------------------------------------------------------------------------------------------

    private fun start(step: Step, at: Long, before: Look?, node: Int?, key: String? = null) {
        cameUp?.takeIf { it.values.appPackage == (step.mark?.packageName ?: step.values.appPackage) }?.let {
            cameUp = null
            if (step.kind != StepKind.OPEN_APP) start(it, at, null, null)
        }
        val texts = if (before != null && step.kind in taking) typedOn(before) else emptyList()
        close()
        // In a chat a sticker or a photo goes to somebody, too.
        val inChat = before != null && step.kind in pressing && !step.onlyLeaves && Persons.isChat(before)
        val careful = step.isCareful || inChat
        if (before != null && Persons.isBlind(step.copy(expected = Expected(newScreen = true)))) knownTitles = Persons.windowTitles(before)
        val checked = (
            if (careful &&
                before != null
            ) {
                forPerson(step, before, texts)
            } else {
                step
            }
            ).let { if (before == null) it else noted(it, before, node) }
        if (before != null && node != null && before.stateHolder(node) != null) hasChecked = true
        if (checked.once) typedFor(checked.person)
        val field = key ?: node?.takeIf { before != null && before.screen.nodes[it].editable }?.let { fieldKey(before ?: return@let null, it) }
        open = Open(checked, at, before, node, field)
        if (before != null) knowsChat(before)
        if (before != null && node != null && checked.kind == StepKind.PICK_IN_LIST && Kinds.hasOthers(before, node)) {
            checked.mark?.row?.name?.let { groups += it }
        }
        if (before != null && node != null) {
            proofs[checked.id] = LastPress.proof(before, node)
            if (checked.doer == Doer.APP && Guard.isPricedEntry(before, node)) priced += checked.id
            if (checked.doer == Doer.APP && LastPress.isPress(checked)) unrolled(before, node, checked)
        }
        lastStepAt = at
        // Opening the app chooses nothing, and its first page may come so quickly that nobody sees the one before.
        if (step.kind != StepKind.TYPE && step.kind != StepKind.OPEN_APP) lastChoiceAt = at
        // Whatever is typed from here on goes along with the next press.
        if (key != null) carried.clear()
        if (before != null && texts.isNotEmpty()) mayTake(step, at, before, node, texts)
    }

    private val Step.isCareful: Boolean get() = kind in writing || once

    /** The first time anything is done in a chat, before anything goes out: what tells it from the chat of somebody else with the same name. */
    private fun knowsChat(before: Look) {
        val k = done.indexOfLast { it.kind in opens || it.onlyLeaves || it.mark?.row?.name != null && it.person == null && it.expected.newScreen }
        val pick = done.getOrNull(k)?.takeIf { it.kind == StepKind.PICK_IN_LIST } ?: return
        val mark = pick.mark ?: return
        val whose = mark.row?.whose ?: Kinds.ofPage(before)
        val own =
            mark.own
                ?: if (Persons.isChat(before) &&
                    done.drop(k + 1).none { it.once }
                ) {
                    SentText.ownLines(before, hash, isProof = true).take(MOST_OWN).toSet()
                } else {
                    null
                }
        if (whose != mark.row?.whose || own != mark.own) done[k] = pick.copy(mark = mark.copy(own = own, row = mark.row?.copy(whose = whose)))
    }

    /** What stands there since the press: a sticker, "Voice message", "Checked in today". The words that were typed are known anyway. */
    private fun came(o: Open, before: Look, now: Look, newScreen: Boolean): Set<Long>? {
        if (o.step.kind !in pressing || o.step.onlyLeaves) return null
        val isToAll = o.step.kind == StepKind.PRESS && done.lastOrNull().let { it?.kind == StepKind.SET_SWITCH && it.values.switchOn != false }
        // A button that nobody knows closed the page on which something had been written.
        val isWritten =
            o.step.kind == StepKind.PRESS &&
                done.takeLastWhile { !it.expected.newScreen && it.kind !in opens && !it.onlyLeaves }.any { it.kind == StepKind.TYPE }
        val told = if ((o.step.once || isToAll || isWritten) && newScreen) told(before, now) else emptySet()
        val text = done.takeLastWhile { !it.once }.lastOrNull { it.kind == StepKind.TYPE }?.values?.text
        val stands = o.step.once && text != null && Persons.isChat(before) && SentText.typed(before).any { it.text == text } && Persons.isChat(now) &&
            SentText.wentOut(before, now, text)
        return (stood(o, before, now, newScreen).orEmpty() + told + setOfNotNull(hash.of(SentText.STANDS).takeIf { stands })).ifEmpty { null }
    }

    /** "Message sent" comes up when the page of the message is closed already. With a name in it, it is another line for each friend. */
    private fun told(before: Look, now: Look): Set<Long> {
        val known = done.flatMapTo(HashSet()) { it.mark?.screen?.texts.orEmpty() }
        val names = done.mapNotNull { it.mark?.row?.name ?: it.mark?.name.takeIf { _ -> it.kind == StepKind.SET_SWITCH } }
        // The line about the first friend was still there when he went on to the second one. It is no part of that page.
        val passed = done.flatMapTo(HashSet()) { s -> s.mark?.came.orEmpty().filter(hash::isPassing) }
        val stood = before.lines(hash)
        return SentText.passing(now, stood, hash).filter { t ->
            hash.line(t) !in known || hash.passing(t) in passed
        }.filter { t -> names.none { it in t } }.mapNotNull(hash::passing).take(2).toSet()
    }

    private fun stood(o: Open, before: Look, now: Look, newScreen: Boolean): Set<Long>? {
        val k = done.indexOfLast { it.kind in opens || it.onlyLeaves || it.kind == StepKind.PICK_IN_LIST && it.person == null }
        val pick = done.getOrNull(k)?.takeIf { it.mark?.row?.name != null || it.mark?.line != null } ?: return null
        val typed = done.drop(k + 1).filter { it.kind == StepKind.TYPE }.mapNotNull { hash.line(it.values.text) }
        val isPost = pick.kind == StepKind.PRESS || pick.mark?.row?.whole == false
        val new = if (Persons.isChat(now) && !isPost) {
            SentText.ownLines(now, hash, isProof = false) - SentText.ownLines(before, hash, isProof = false) - pick.mark?.own.orEmpty()
        } else if (newScreen) {
            return o.step.mark?.came
        } else {
            now.lines(hash) - before.lines(hash)
        }
        val came = (new - typed.toSet()).ifEmpty {
            if (Persons.isChat(now) && !isPost && Persons.isChat(before)) setOfNotNull(SentText.oneMore(before, now, hash)) - typed.toSet() else emptySet()
        }
        return (o.step.mark?.came.orEmpty() + came).take(MOST_OWN).toSet().ifEmpty { null }
    }

    /** What has to be the same on the page before this is done again. */
    private fun noted(step: Step, before: Look, node: Int?): Step {
        val mark = step.mark ?: return step
        val filled = if (!step.once && !(node != null && Danger.ends(step, before, node))) {
            null
        } else if (!context.inMiddle) {
            SentText.strange(before, steps.mapNotNull { it.values.text })
        } else {
            0
        }
        val isAnswer = isAnswering && step.kind != StepKind.TYPE
        if (isAnswer) answers += step.id
        val ticks = done.takeLastWhile { it.kind == StepKind.SET_SWITCH && it.values.switchOn != false }.size
        val new = mark.copy(
            heading = if (asLeft && !step.onlyLeaves) hash.line(Persons.heading(before)) else null,
            filled = filled,
            checks = if (step.once && hasChecked || step.kind == StepKind.PRESS && (ticks > 0 || !step.once && before.ticked().isNotEmpty())) {
                before.checks(hash) + Crowd.counters(before, ticks, hash)
            } else {
                null
            },
            chips = if (step.once) Persons.chips(before).mapTo(HashSet()) { hash.of(Clean.text(it)) } else null,
            account = hash.exactly(Persons.account(before)),
            // Whoever is quick presses "OK" before anybody could see what he chose. Then nothing is known.
            chosen = if (node != null && lookAt > lastChoiceAt && Danger.ends(step, before, node)) listOf(before.chosenAround(node, hash)) else null,
        )
        // Only "Send" was shown. What stood in the chat isn't known, and today it is something else.
        val isUnknown = step.once && filled != null && filled > 0 && step.doer == Doer.APP && Persons.isChat(before) && !hasTypedHere()
        return step.copy(mark = new).let { if (isUnknown || isAnswer && step.once) his(it) else it }
    }

    /** Then he saw what stood in the other fields, for example his own name in a form. */
    private fun hasTypedHere(): Boolean = done.takeLastWhile {
        !it.once && !it.expected.newScreen && it.kind !in opens && !it.onlyLeaves && !(it.kind == StepKind.PICK_IN_LIST && it.person == null)
    }.any { it.kind == StepKind.TYPE }

    /** His turn, until he says that the app shall do it. */
    private fun his(step: Step): Step =
        if (step.doer == Doer.USER) step else step.copy(doer = Doer.USER, values = step.values.copy(yourTurn = YourTurnReason.CHOSEN))

    /** What the screen became after the press belongs to the press: the state of a switch, the new label, the new page. */
    private fun settle(now: Look) {
        val o = open ?: return
        val before = o.before ?: return
        if (o.step.kind == StepKind.PRESS_PLACE && now.signature != before.signature) reacted += o.step.id
        if (o.node == null || o.step.kind == StepKind.TYPE) return
        val mark = o.step.mark ?: return
        proofs[o.step.id]?.let { p ->
            LastPress.after(p, before, o.node, now).let { if (it != p) proofs[o.step.id] = it }
            val told = proofs.getValue(o.step.id)
            if (told.isPaid) {
                money.paid(before.screen.packageName)
            } else if (told.isTold && told.hadPrice) {
                money.thanked(before.screen.packageName)
            }
        }
        // A long page that is scrolled soon says nothing any more of what it said before. It is the same page all the same.
        scrolledOn = scrolledOn?.let { on -> now.takeIf { Scrolled.isOnly(on, it) } }
        if (scrolledOn != null) return
        val after = MarkMaker.mark(before, o.node, hash, mark.signer, now.screen).after
        val isOther = now.screen.packageName != before.screen.packageName || changed(before, now) || isOtherChatBeside(mark, before, now)
        val isTab = isOther && isTab(before, o.node, now)
        val named = if (!isTab && o.step.kind in rowKinds) MarkMaker.named(mark, before, o.node, now, isBeside = !isOther) else null
        // The list stands beside the chat, and only by the name of the row it can be told that the chat is another one.
        val newScreen = isOther || named != null
        // He scrolled on in the meantime, and that is no work of the press.
        val moves = now.signature != before.signature && (lastTouch?.at ?: o.at) <= o.at
        var s = o.step.copy(
            kind = if (named == null) o.step.kind else StepKind.PICK_IN_LIST,
            mark = SameFriend.shown((named ?: mark).copy(after = after, came = came(o, before, now, newScreen)), before, o.node, now),
            expected = Expected(
                newScreen = newScreen,
                anyChange = o.step.expected.anyChange || newScreen || moves,
                silent = if (o.step.kind == StepKind.SET_SWITCH) {
                    after == null && !newScreen && staysAsItIs(o, before, now)
                } else {
                    !newScreen && (o.step.expected.silent || !o.step.expected.anyChange) && moves && now.says == before.says
                },
                screen = if (newScreen) now.print(hash) else null,
                title = if (newScreen) hash.line(now.screen.title) else null,
                shows = if (newScreen || !moves) emptySet() else (now.print(hash).texts - before.print(hash).texts).take(MOST_SHOWS).toSet(),
                hides = if (newScreen || !moves || counts(before, now)) null else (before.print(hash).texts - now.print(hash).texts).take(MOST_SHOWS).toSet(),
            ),
        )
        // Behind "Bonds" at the bottom is a page of the app, and nobody called Bonds.
        if (isTab && s.kind == StepKind.PICK_IN_LIST) s = s.copy(kind = StepKind.PRESS)
        if (isTab) s = s.copy(mark = s.mark?.copy(row = null))
        if (newScreen && !s.once && s.kind == StepKind.PRESS) {
            val way = done.takeLastWhile { it.kind !in opens }.mapNotNull { it.mark?.screen }
            // Whoever leaves can do that in anybody's chat.
            if (s.mark?.leadsBack(now.print(hash), way, hash) == true) s = s.copy(mark = s.mark?.copy(ledBack = true), person = null)
        }
        val state = after?.checked
        if (s.kind == StepKind.SET_SWITCH && state != null) s = s.copy(values = s.values.copy(switchOn = state))
        open = Open(s, o.at, o.before, o.node, o.fieldKey)
    }

    /** "3 glasses" became "4 glasses". The next day the same press makes five of them. */
    private fun counts(before: Look, now: Look): Boolean {
        fun lines(l: Look) = l.screen.nodes.indices.filter(l::visible).mapNotNull { l.face(it).name?.let(Clean::text) }.toSet()
        val was = lines(before)
        val isNow = lines(now)
        return (was - isNow + (isNow - was)).any { it.any(Char::isDigit) }
    }

    /** Some switches never tell that they were moved. That counts only when the app had its time, and nothing else on the page is new. */
    private fun staysAsItIs(o: Open, before: Look, now: Look): Boolean {
        val n = o.node ?: return false
        val a = before.screen.nodes
        val b = now.screen.nodes
        if (lookAt - o.at < A_WHILE || a.size != b.size || before.says != now.says) return false
        return a[n].box == b[n].box && a[n].checked == b[n].checked && a[n].state == b[n].state
    }

    /** The button was off when he pressed it, and it still is. He found out that it does nothing, and the phone needn't. */
    private fun wasOff(o: Open): Boolean {
        val before = o.before ?: return false
        val now = look ?: return false
        val a = before.screen.nodes.getOrNull(o.node ?: return false) ?: return false
        val b = now.screen.nodes.getOrNull(o.node) ?: return false
        return !a.enabled && !b.enabled && a.box == b.box && a.role == b.role && before.says == now.says && before.signature == now.signature &&
            lookAt - o.at >= A_WHILE
    }

    /** In a bar of three or more another one was open before, and now it is this one. Friends to share with are ticked one after the other. */
    private fun isTab(before: Look, node: Int, now: Look): Boolean {
        val old = before.openInBar ?: return false
        val new = now.openInBar ?: return false
        val name = before.face(node).name
        return node in before.tabsBeside(old) && old != node && name != null && now.face(new).name == name && before.face(old).name != name &&
            now.screen.nodes[new].box.let { b ->
                before.screen.nodes[node].box.let {
                    abs(it.top - b.top) * 5 <= it.height &&
                        abs(it.left - b.left) * 5 <= it.width
                }
            }
    }

    private fun changed(before: Look, now: Look): Boolean {
        // The keyboard comes and goes, that isn't a new page.
        if (before.screen.title != now.screen.title || appWindows(before) != appWindows(now)) return true
        val a = before.print(hash)
        val b = now.print(hash)
        val all = a.ids.union(b.ids).size + a.texts.union(b.texts).size
        val same = a.ids.intersect(b.ids).size + a.texts.intersect(b.texts).size
        return all > 0 && same * 2 < all
    }

    /** On a wide page the list stays, and the chat beside it is his now. */
    private fun isOtherChatBeside(mark: Mark, before: Look, now: Look): Boolean {
        val called = (mark.title ?: mark.text ?: mark.description)?.takeIf { mark.row == null && Label(it).reading.meanings.isEmpty() }
        val name = mark.row?.takeIf { it.whole }?.name ?: called ?: return false
        return mark.after?.checked == null && Persons.isChat(now) && Persons.isOpen(now, name) && !Persons.isOpen(before, name)
    }

    /** The finger met the gap between two entries of a list, and the page stayed as it was. That happens to everybody and is no part of a task. */
    private fun isBetweenEntries(l: Look, s: Step): Boolean {
        if (s.id in reacted || l.screen.cut || l.isLoading) return false
        val x = ((s.values.x ?: return false) * l.screen.width).toInt()
        val y = ((s.values.y ?: return false) * l.screen.height).toInt()
        val list = l.at(x, y)?.takeIf { i -> l.screen.nodes[i].let { it.role.holdsRows && !l.screen.isInWeb(i) } } ?: return false
        return l.rows(list).count { it.name != null && l.visible(it.node) } >= ENTRIES
    }

    private fun appWindows(l: Look): Int = l.screen.windows.count { it.kind == WindowKind.APP }

    private fun close() {
        takeOut()
        val o = open ?: return
        open = null
        val s = withoutSwitch(o)
        // Nothing stood in the field before, and nothing stands in it now.
        if (s.kind == StepKind.TYPE && s.values.text.isNullOrEmpty() && s.values.intoEmpty) return
        // A press on a field without typing, and nothing happened: only the keyboard opened.
        if (s.kind == StepKind.PRESS && s.mark?.role == Role.FIELD && !s.expected.newScreen) return
        if (s.kind == StepKind.PRESS && !s.expected.newScreen && wasOff(o)) return
        if (s.kind == StepKind.PRESS_PLACE && o.before != null && isBetweenEntries(o.before, s)) return
        val led = s.kind == StepKind.OPEN_APP || s.expected.newScreen
        val slip = slipped(s, o)
        if (slip == Slip.SECOND) return
        if (slip == Slip.FIRST) done.removeAt(done.lastIndex)
        closed = o
        if (s.kind == StepKind.OPEN_APP) {
            asLeft = !context.inMiddle
        } else if (led && !s.onlyLeaves) {
            asLeft = false
        }
        if (led) hasChecked = false
        if (o.at > pushedAt && (led || s.once || s.onlyLeaves)) {
            pushed = null
            isAnswering = false
        }
        // Whoever holds a message gets a bar in place of the name, and no other chat.
        done += (if (s.person != null && !s.isCareful && s.kind != StepKind.HOLD && leadsToAnother(s.person)) s.copy(person = null) else drawn(s))
            .let { if (it.values.twice && it.isOneEnough) it.copy(values = it.values.copy(twice = false)) else it }
    }

    /** What was closed last, and when it was pressed. */
    private var closed: Open? = null

    private fun slipped(s: Step, o: Open): Slip? {
        val old = closed?.takeIf { o.at - it.at in 0..Slip.MILLIS } ?: return null
        return done.lastOrNull()?.takeIf { it.id == old.step.id }?.let { Slip.of(it, s) }
    }

    /** What the page told before the next finger came. It is how tomorrow's page is known, also when it told nothing at all. */
    private fun drawn(s: Step): Step {
        val l = look?.takeIf { s.isByPlace && it.screen.packageName == s.values.appPackage } ?: return s
        return s.copy(expected = s.expected.copy(screen = l.print(hash)))
    }

    /** The list stands next to the chat, and somebody else was picked there. */
    private fun leadsToAnother(person: String?): Boolean = look?.let { person != null && Persons.isChat(it) && !Persons.isOpen(it, person) } == true

    private fun dropLeadingTo(packageName: String, at: Long) {
        val o = open ?: return
        val led = o.step.kind in leading && at - o.at < APP_OPENS_MILLIS
        if (o.step.values.appPackage == packageName || o.step.expected.newScreen || led) open = null
    }

    /** Two apps share the screen, and one of them is a bank. Nothing of it is written down, not even that something was pressed. */
    private fun isForbiddenApp(l: Look, window: Int?): Boolean {
        val pkg = window?.let { l.screen.windows.getOrNull(it) }?.packageName ?: return false
        if (pkg !in context.noTouch && !OffLimits.isOffLimits(pkg)) return false
        stop = WatchStop.OFF_LIMITS
        return true
    }

    private fun nextId(): String = "s${++ids}"

    /**
     * Until the page was there. How long he thought about it after that says nothing about the app. But a drawing never tells when it is
     * ready, neither before a finger on it nor after one. There the whole pause is the only thing that is known.
     */
    private fun waited(at: Long, isBlind: Boolean = false): WaitProfile {
        val isDark = look?.let { Place.surface(it) != null || Place.isUntold(it) } == true
        val until = if (isDark && (isBlind || (open?.step ?: done.lastOrNull())?.isByPlace == true)) at else minOf(at, cameAt)
        return WaitProfile(if (lastStepAt == 0L) 0 else (until - lastStepAt).coerceIn(0, 60_000))
    }

    private fun fieldKey(l: Look, node: Int): String = l.screen.nodes[node].let { n -> n.viewId ?: "${l.face(node).hint}@${n.box.left},${n.box.width}" }

    private fun isSystem(pkg: String): Boolean = pkg == "com.android.systemui" || pkg == "android"

    /**
     * A game, a map, a drawing: one big thing without parts. Where the finger was says more than what it is called. But "Start shift"
     * is a button, however big it is, and a card in a list is one of many.
     */
    private fun isEmptyFrame(l: Look, node: Int): Boolean {
        val n = l.screen.nodes[node]
        // A page to write on is big and empty, too.
        if (n.editable) return false
        val face = l.face(node)
        val big = n.box.area * 3 > l.area.area
        val nameless = !face.hasName && n.viewId == null && face.label == null
        if (Place.isPicture(l, node)) return true
        if (n.clickable) {
            val isCalled = l.rowOf(node) != null || face.text != null || n.role == Role.BUTTON && face.hasName
            return big && l.screen.children(node).isEmpty() && !isCalled
        }
        return big || nameless
    }

    companion object {
        private val clock = Regex("(?<!\\d)\\d{1,2}[.:]\\d{2}(?!\\d)")

        /** What can bring another app to the front. */
        private val rowKinds = setOf(StepKind.PRESS, StepKind.PICK_IN_LIST)
        private val leading = setOf(StepKind.PRESS, StepKind.PICK_IN_LIST, StepKind.HOLD, StepKind.ENTER, StepKind.PRESS_PLACE, StepKind.BACK)
        private const val APP_OPENS_MILLIS = 4_000L
        private const val SLOW_APP_MILLIS = 15_000L

        const val FINGER_MILLIS = 2_500L

        /** A finger that pulls something is never quicker and never slower than this. */
        private const val QUICK_PULL = 80L
        private const val SLOW_PULL = 3_000L

        /** A whole letter takes longer than a pull. */
        private const val SLOW_DRAWING = 8_000L
        private const val LONG_HOLD = 3_000L

        /** Whatever is shorter would be taken for a press. */
        private const val SHORT_HOLD = 750L

        /** Two taps at the same place, so soon one after the other, are a double tap. As a part of the shorter side. */
        private const val SECOND_TAP = 320L
        private const val NEAR = 0.06f
        const val SAME_PRESS_MILLIS = 120L

        /** From the word about a long press to the end of the finger. A slow phone needs about half a second. */
        private const val HOLD_ENDS_MILLIS = 1_200L
        private const val HOLD_AGAIN_MILLIS = 4_000L
        const val APP_FILLS_MILLIS = 900L

        /** So many lines tell enough about what a press brought. */
        const val MOST_SHOWS = 12
        const val KEY_MILLIS = 500L
        const val ARRIVES_MILLIS = 5_000L
        private const val MOST_OWN = 12
        private const val A_WHILE = 1_500L

        /** So many entries with a name make it a list for sure. */
        private const val ENTRIES = 3
        private val writing = setOf(StepKind.TYPE, StepKind.ENTER)
        private val opens = setOf(StepKind.OPEN_APP, StepKind.HOME)
        private val pressing =
            setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PICK_IN_LIST, StepKind.PRESS_PLACE, StepKind.ENTER, StepKind.PICK_DATE, StepKind.SET_SWITCH)

        /** These may take a text along. A row that is picked leaves it where it is, or chooses what was found with it. */
        internal val taking = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PRESS_PLACE)

        fun makeSteps(trace: List<Raw>, context: ShowContext, hash: WordHash): List<Step> =
            StepMaker(context, hash).apply { trace.forEach(::add) }.finish()
    }
}

/** Presses that must never happen twice: they send, post, order, call or delete. */
object Danger {
    /** The Enter key sends whatever stands in this field, as a button would. Only in a search it doesn't. */
    fun isSentWithEnter(field: Mark?): Boolean = field == null || !SentText.isSearch(field)

    private val meanings = setOf(
        Meaning.SEND, Meaning.DELETE, Meaning.REMOVE, Meaning.CALL, Meaning.VIDEO_CALL, Meaning.VOICE_CALL, Meaning.REPLY, Meaning.FORWARD, Meaning.SHARE,
        Meaning.JOIN, Meaning.LEAVE, Meaning.BLOCK, Meaning.UNINSTALL, Meaning.APPROVE, Meaning.BUY, Meaning.SELL,
    )
    private val words = WordList(
        "post", "publish", "tweet", "submit", "report", "comment", "invite", "apply", "book", "reserve", "request", "hail", "вызвать", "вызови",
        "опубликовать", "запостить", "разместить",
        "пригласить", "комментировать",
        "отправить отчет", "сдать", "забронировать", "записаться", "фортпост", "פרסם", "פרסום", "הזמן", "הגש", "הגשה", "דווח", "הגב", "опублікувати",
        "publicar", "publier", "veröffentlichen", "anfordern", "solicitar", "demander", "chiamare", "викликати", "paylaş", "pubblica", "opublikuj",
    )

    /** Whatever stands in a text field, these rarely give it to anybody. */
    private val leading =
        setOf(Meaning.NEXT, Meaning.BACK, Meaning.CLOSE, Meaning.CANCEL, Meaning.UNDO, Meaning.SKIP, Meaning.SEARCH, Meaning.LOGIN)
    private val clearing =
        WordList("clear", "reset", "очистить", "сбросить", "стереть", "נקה", "איפוס", "очистити", "effacer", "limpiar", "temizle", "cancella", "wyczyść")

    /** Written on it is "OK" or "SMS", or a word in a language nobody here knows. What the makers call it is still "send". */
    private val sendingId = Regex("send(?!er|ing)|submit(?!t)|publish(?!e)")
    private val otherId = Regex("(?<!un)delete(?!d)|(?<![a-z])(?:btn|button|fab)?dial(?:btn|button)?(?![a-z])")

    /** "Post" and "call" are things as well: `post_title`, `call_item`. So with a name, nothing else may stand in the id but words for a button. */
    private val perhapsId = Regex("(?:btn|button|fab|re|video|voice|audio)?(?:post|call)(?:btn|button)?")
    private val buttonWords = setOf(
        "btn", "button", "bt", "fab", "img", "image", "icon", "ic", "iv", "action", "menu", "bar", "toolbar", "composer", "floating", "primary",
        "make", "start", "video", "voice", "audio", "phone",
    )
    private val leadingId = setOf(
        "next", "back", "close", "cancel", "undo", "skip", "search", "query", "clear", "reset", "login", "option", "options", "setting", "settings",
        "help", "info", "tab",
    )

    fun isOnce(look: Look, node: Int): Boolean {
        if (CalledToday.isSpokenChat(look, node)) return false
        // "Book club" is a group, and books nothing. "Call Anna" calls, wherever it stands.
        val isPerson = People.isRow(look, node)
        val face = look.face(node)
        val names = (look.namesOf(node) + listOfNotNull(face.label)).filterNot(::asks)
        if (names.any { Label(it).reading.meanings.any { m -> m in meanings } || !isPerson && words.matches(Clean.text(it)) }) return true
        if (isPerson) return false
        val id = idOf(look, node)
        if (leadsAway(look, node) || id.any { it in leadingId }) return false
        val whole = id.joinToString("_")
        if (sendingId.containsMatchIn(whole) || otherId.containsMatchIn(whole)) return true
        val (perhaps, rest) = id.partition(perhapsId::matches)
        return perhaps.isNotEmpty() && (!face.hasName || rest.all { it in buttonWords })
    }

    private val ending = setOf(Meaning.OK, Meaning.SAVE, Meaning.DONE, Meaning.YES, Meaning.ACCEPT, Meaning.APPROVE, Meaning.SEND, Meaning.START)
    private val endingWords = WordList(
        "set", "apply", "применить", "установить", "задать", "הגדר", "קבע", "החל", "застосувати", "встановити", "aplicar", "appliquer", "anwenden",
        "übernehmen", "uygula", "ayarla", "applica", "imposta", "zastosuj", "ustaw",
    )

    /** "OK", "Save", "Set", "Post": whatever is chosen on the page goes along with it. */
    internal fun ends(step: Step, look: Look, node: Int): Boolean {
        if (step.once) return step.kind != StepKind.ENTER
        if (step.kind != StepKind.PRESS) return false
        return look.namesOf(node).any { n ->
            Label(n).let { it.words.size <= 4 && it.reading.meanings.any { m -> m in ending } } ||
                endingWords.matches(Clean.text(n))
        }
    }

    /** "When to send", "How to call us": a page that tells or sets it, and nothing goes out. */
    private val asking = Regex(
        "(?:when|where|how|what|whom?|which) (?:to|can|may|should) .+|" +
            "(?:когда|как|куда|кому|что|где|коли|як|куди|кому|що|де) \\S+(?:ть|ти|ться|тись|тися)(?: .*)?|" +
            "(?:מתי|איך|כיצד|לאן|למי|מה|איפה) ל\\S+(?: .*)?|" +
            "(?:wann|wie|wohin|wem|was) (?:.+ )?\\S+en|" +
            "(?:cu[aá]ndo|c[oó]mo|d[oó]nde|a qui[eé]n|qu[eé]) \\S+r(?: .*)?|" +
            "(?:quand|comment|où|à qui|quoi) \\S+(?:er|ir|re)(?: .*)?",
    )

    private fun asks(name: String): Boolean = asking.matches(Clean.text(name))

    /** What stands on it, or what its makers call it, says that others get it. */
    internal fun goesOut(m: Mark?): Boolean {
        if (m == null) return true
        val said = listOfNotNull(m.title, m.text, m.description, m.label)
        if (said.any { s -> Label(s).reading.meanings.any { it in meanings } || words.matches(Clean.text(s)) }) return true
        val id = m.viewId?.let(Ids::words).orEmpty()
        return sendingId.containsMatchIn(id.joinToString("_")) || id.any(perhapsId::matches)
    }

    /** Does a text go out with this one? */
    internal fun sends(look: Look, node: Int): Boolean {
        if (look.namesOf(node).filterNot(::asks).any {
                Label(it).reading.meanings.any { m -> m == Meaning.SEND || m == Meaning.REPLY } || words.matches(Clean.text(it))
            }
        ) {
            return true
        }
        val id = idOf(look, node)
        return !leadsAway(look, node) && id.none { it in leadingId } && sendingId.containsMatchIn(id.joinToString("_"))
    }

    /** "Next", "Cancel", "Clear": nearly always it only leads on, back or out of it. What stands next to a button without a name says nothing. */
    internal fun leadsAway(look: Look, node: Int?): Boolean {
        if (look.namesOf(node ?: return false).any { Label(it).reading.meanings.any { m -> m in leading } || clearing.matches(Clean.text(it)) }) return true
        val id = idOf(look, node)
        return id.any { it in leadingId } && !sendingId.containsMatchIn(id.joinToString("_"))
    }

    private fun idOf(look: Look, node: Int): List<String> = look.screen.nodes[node].viewId?.let(Ids::words).orEmpty()
}
