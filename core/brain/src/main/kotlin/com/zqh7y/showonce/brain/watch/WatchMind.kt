package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Label
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Meaning
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WatchStop
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawClick
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.TouchKind
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What the phone tells the watcher. The Android side only translates, all the thinking is in [WatchMind]. [at] is when
 * it happened, not when we heard of it. Can be written down on a virtual phone and played again as a test.
 */
@Serializable
sealed interface Sign {
    val at: Long

    /**
     * A fresh look at the screen. [at] is when reading it began.
     * @property hides pages like this don't tell about presses.
     * @property lag how late the phone tells us things at the moment.
     * @property until when reading it was over.
     * @property changed when something on the page changed for the first time since the look before. Null when nobody knows.
     */
    @Serializable
    @SerialName("seen")
    data class Seen(
        override val at: Long,
        val screen: Screen,
        val hides: Boolean = false,
        val lag: Long = 0,
        val until: Long = at,
        val changed: Long? = null,
    ) : Sign

    /** A page or a window of this app came up. From now on a finger can press something in it. */
    @Serializable
    @SerialName("opened")
    data class Opened(override val at: Long, val packageName: String) : Sign

    /**
     * A finger came down somewhere outside our own windows. Android doesn't say where.
     * @property inside not at the edge of the screen, so it can't become a swipe that goes back. That would be [Taken].
     */
    @Serializable
    @SerialName("down")
    data class Down(override val at: Long, val inside: Boolean = false) : Sign

    /** A whole touch on the glass, from down to up. */
    @Serializable
    @SerialName("glass")
    data class OnGlass(override val at: Long, val touch: RawTouch) : Sign

    /** The system took a touch away from the glass: a swipe from the edge of the screen. */
    @Serializable
    @SerialName("taken")
    data class Taken(override val at: Long) : Sign

    /**
     * The app says that this was pressed. [node] is its index in the last [Seen] that wasn't answered with
     * [Order.Again], or null when it can't be found there.
     */
    @Serializable
    @SerialName("clicked")
    data class Clicked(override val at: Long, val packageName: String, val node: Int?, val hold: Boolean = false) : Sign

    @Serializable
    @SerialName("typed")
    data class Typed(override val at: Long, val packageName: String, val node: Int?, val text: String?, val password: Boolean = false) : Sign

    /** Something was scrolled. [moved] is false when a list only tells that it has new rows. */
    @Serializable
    @SerialName("scrolled")
    data class Scrolled(override val at: Long, val moved: Boolean = true) : Sign

    /** The glass that was ordered is on the screen, and no finger gets past it. Not [on] while it lets a touch through. */
    @Serializable
    @SerialName("covered")
    data class Covered(override val at: Long, val on: Boolean = true) : Sign

    /** A button of the system bar. */
    @Serializable
    @SerialName("system")
    data class SystemKey(override val at: Long, val key: Key) : Sign
}

/** What the watcher has to do next. */
sealed interface Order {
    /** Put the clear window over the app, or take it away. */
    data class Glass(val on: Boolean) : Order

    /** Two short buzzes and "Press it again". */
    data object Missed : Order

    /** The app didn't tell what was pressed, and it was one of these. Ask, and give the answer to [WatchMind.answer]. */
    data class Which(val look: Look, val nodes: List<Int>) : Order {
        val names: List<String> get() = nodes.map { look.face(it).name.orEmpty() }
    }

    /** This app hides its presses. Remember it, and say once that it may react slower. */
    data class Hides(val packageName: String) : Order

    /** Too early to understand this look, so it doesn't count. Look again after this time. */
    data class Again(val millis: Long) : Order

    /** So many steps are there now. */
    data class Count(val steps: Int) : Order

    data class Stop(val why: WatchStop) : Order

    /** The one press the user was asked for. */
    data class Pressed(val look: Look, val node: Int) : Order
}

/** How presses are noticed. Only [BOTH] is used, the others are there to be measured against it. */
enum class Way { EVENTS, GLASS, BOTH }

/**
 * Watches a show. Most apps say what was pressed. Others don't: then a clear window catches the finger. When
 * a page changes after a touch that nobody explained, it was the way back, the home screen, or a press the app hides.
 *
 * Pure logic, so whole shows are tested on the PC.
 */
class WatchMind(
    private val context: ShowContext,
    private val hash: WordHash,
    /** From earlier shows: apps that hide their presses. */
    private val hiding: Set<String> = emptySet(),
    private val way: Way = Way.BOTH,
    /** Wait for one press only and tell it, instead of making steps. */
    private val onlyOne: Boolean = false,
) {
    private val maker = StepMaker(context, hash)
    private var look: Look? = null
    private var glass = false
    private var hidden = hiding.toMutableSet()
    private var said = HashSet<String>()

    /** Apps that told a press during this show. What they don't tell is gone from the page (see [Suspects]). */
    private val tells = HashSet<String>()

    /** What happened since a question that isn't answered yet, and further questions. */
    private val waiting = ArrayDeque<Waiting>()
    private var count = 0
    private var stopped = false

    /** The last touch nobody explained yet. */
    private var open: Touch? = null

    /** From here on the last press may have changed the page. */
    private var pressedAt = NEVER
    private val trail = ArrayList<Page>()

    /** What the user typed last. */
    private var written = ""

    /** The last press that nobody could see. */
    private var miss: Miss? = null

    /** An app said that something was pressed, and before anybody could say what, the next finger came. */
    private var unknown: Touch? = null

    /** How often we had to ask in this show. */
    private var asked = 0

    /** The glass is really on the screen, not only ordered. */
    private var covered = false

    /** How many facts there were until now. */
    private var facts = 0

    /** The app that came up since the last look, and when. */
    private var opened: Sign.Opened? = null

    private class Touch(
        val at: Long,
        var before: Look?,
        val fromEdge: Boolean,
        val number: Int,
        val inside: Boolean = false,
        /** The glass was there and didn't get it. So it was on the keyboard or on a bar of the system. */
        val beside: Boolean = false,
    ) {
        /** This stood in a text field, and all of it went away with this touch. */
        var emptied: String? = null

        /** The page was looked at since, and there was no reason to ask. */
        var looked = false

        /** The app said that something was pressed, and we can't find it on the page as we know it. */
        var isPress = false

        /** The page moved. If nothing was pressed, the finger did that and nothing else. */
        var scrolled = false
    }

    /**
     * A press that was missed. The user goes back and presses again, and that way back isn't part of the task.
     * @property on null when the finger was quicker than our first look at the app.
     * @property after where it led.
     * @property steps so many were there.
     */
    private class Miss(val on: Page?, val after: Page?, val steps: Int)

    private sealed interface Waiting {
        class Fact(val raw: Raw) : Waiting
        class Ask(val at: Long, val which: Order.Which) : Waiting
    }

    private class Page(val packageName: String, val print: ScreenPrint) {
        fun like(o: Page): Double {
            if (packageName != o.packageName) return 0.0
            val all = print.ids.union(o.print.ids).size + print.texts.union(o.print.texts).size
            val same = print.ids.intersect(o.print.ids).size + print.texts.intersect(o.print.texts).size
            return if (all == 0) 1.0 else same.toDouble() / all
        }

        /** The same page, but less of it can be seen. */
        fun isPartOf(o: Page): Boolean {
            val mine = print.ids.size + print.texts.size
            return packageName == o.packageName && (print.ids.count { it in o.print.ids } + print.texts.count { it in o.print.texts }) * 10 >= mine * 7
        }
    }

    val steps: List<Step> get() = maker.steps

    /** The page as it was understood last. */
    val page: Look? get() = look

    fun on(s: Sign): List<Order> {
        if (stopped) return emptyList()
        val out = ArrayList<Order>()
        when (s) {
            is Sign.Seen -> seen(s, out)

            is Sign.Down -> {
                pressedAt = s.at + STILL_DOWN
                down(s)
            }

            is Sign.OnGlass -> onGlass(s, out)

            is Sign.Taken -> open = Touch(s.at, look, fromEdge = true, number = 1)

            is Sign.Clicked -> clicked(s, out)

            is Sign.Typed -> typed(s)

            is Sign.Scrolled -> if (s.moved) open?.scrolled = true

            is Sign.SystemKey -> systemKey(s)

            is Sign.Covered -> covered = glass && s.on

            is Sign.Opened -> if (opened?.packageName != s.packageName) opened = s
        }
        if (!onlyOne) {
            maker.stop?.let {
                stopped = true
                out += Order.Stop(it)
            }
            counted(out)
        }
        return out
    }

    fun undo(): List<Order> {
        forgetQuestions()
        maker.undo()
        return ArrayList<Order>().also(::counted)
    }

    /** The user says what it was, or null when it was something else. */
    fun answer(node: Int?): List<Order> {
        val ask = waiting.removeFirstOrNull() as? Waiting.Ask ?: return emptyList()
        val out = ArrayList<Order>()
        val look = ask.which.look
        if (node != null) {
            maker.add(RawClick(ask.at, look.screen.packageName, node))
        } else {
            missed(look)
            out += Order.Missed
        }
        tellWaiting()
        (waiting.firstOrNull() as? Waiting.Ask)?.let { out += it.which }
        counted(out)
        return out
    }

    private fun tellWaiting() {
        while (true) {
            val f = waiting.firstOrNull() as? Waiting.Fact ?: return
            waiting.removeFirst()
            maker.add(f.raw)
        }
    }

    /** The show is over. */
    fun finish(): List<Step> {
        forgetQuestions()
        return maker.finish()
    }

    private fun forgetQuestions() {
        while (waiting.isNotEmpty()) {
            if (waiting.first() is Waiting.Ask) waiting.removeFirst()
            tellWaiting()
        }
    }

    private fun counted(out: MutableList<Order>) {
        val n = maker.steps.size
        if (n != count) out += Order.Count(n)
        count = n
    }

    private fun make(e: Raw) {
        facts++
        if (onlyOne) return
        if (waiting.isEmpty()) maker.add(e) else waiting.addLast(Waiting.Fact(e))
    }

    // ---- Fingers ----------------------------------------------------------------------------------------------------

    private fun down(s: Sign.Down) {
        val last = open?.takeIf { s.at - it.at < LATE && !it.onlyScrolled }
        forget(open)
        open = Touch(s.at, look, fromEdge = false, number = (last?.number ?: 0) + 1, inside = s.inside, beside = covered)
        make(RawTouch(s.at, TouchKind.OUTSIDE))
    }

    /** Something else happened before the next look. A press the app told about is still missing in the task. */
    private fun forget(t: Touch?) {
        if (t != null && t.isPress && unknown == null) unknown = t
        open = null
    }

    /** After a message was sent the list scrolls by itself, and after some presses the page does. */
    private val Touch.onlyScrolled get() = scrolled && emptied == null && !isPress

    private fun onGlass(s: Sign.OnGlass, out: MutableList<Order>) {
        // The finger itself says what was pressed.
        open = null
        val l = look
        if (onlyOne) {
            val t = s.touch
            if (l != null && (t.kind == TouchKind.TAP || t.kind == TouchKind.HOLD)) l.pressedAt(t.x, t.y)?.let { out += Order.Pressed(l, it) }
        } else if (l != null && !knows(l, s.touch)) {
            missed(l)
            out += Order.Missed
        } else {
            make(s.touch)
        }
    }

    /** While an app is still starting, it doesn't say what is where. A place on such a page means nothing the next time. */
    private fun knows(l: Look, t: RawTouch): Boolean {
        if (t.kind != TouchKind.TAP && t.kind != TouchKind.HOLD) return true
        if (l.screen.nodes.isEmpty()) return false
        return !l.screen.cut || l.pressedAt(t.x, t.y)?.let { l.screen.nodes[it].clickable } == true
    }

    private fun clicked(s: Sign.Clicked, out: MutableList<Order>) {
        if (s.packageName == context.ownPackage) return
        pressedAt = s.at
        val touch = open
        val l = look ?: return
        val ofApp = s.packageName !in context.launchers && s.packageName != SYSTEM_UI
        if (touch != null && ofApp) tells += s.packageName
        // Something was pressed that isn't there any more. The next look shows what is missing.
        if (s.node == null && touch != null && !touch.beside) {
            touch.isPress = touch.isPress || ofApp
            return
        }
        open = null
        if (s.node == null || !ofApp) return
        if (onlyOne) {
            if (!covered) out += Order.Pressed(l, l.pressable(s.node) ?: s.node)
        } else {
            make(RawClick(s.at, s.packageName, s.node, s.hold))
        }
    }

    private fun typed(s: Sign.Typed) {
        if (s.packageName == context.ownPackage) return
        val touch = open?.takeIf { !it.onlyScrolled }
        if (touch != null && s.text.isNullOrEmpty() && !s.password && written.isNotEmpty()) {
            // Taken out with the keyboard, or sent with a button that isn't there any more. The page will tell.
            touch.emptied = written
        } else {
            forget(open)
        }
        written = s.text.orEmpty()
        make(RawText(s.at, s.packageName, s.node, s.text, s.password))
    }

    private fun systemKey(s: Sign.SystemKey) {
        open = null
        key(s.at, s.key)
    }

    private fun key(at: Long, k: Key) {
        make(RawKey(at, k))
    }

    // ---- Looks ------------------------------------------------------------------------------------------------------

    private fun seen(s: Sign.Seen, out: MutableList<Order>) {
        if (s.screen.packageName == context.ownPackage) return
        // A slow phone also tells slowly what was pressed.
        val patience = WAIT_FOR_EVENT + 2 * s.lag
        if (s.at < pressedAt && s.until > pressedAt) {
            // Read while something was pressed: half of it is from before, half of it from after. Still better than nothing.
            open?.takeIf { t -> t.before?.let { it.screen.nodes.size < FEW && it.screen.packageName == s.screen.packageName } == true }?.before = Look(s.screen)
            out += Order.Again(patience)
            return
        }
        val now = Look(s.screen)
        if (open?.onlyScrolled == true) open = null
        val touch = open
        // The finger was quicker than our first look at this app.
        var tooQuick = false
        if (touch != null) {
            val known = facts to out.size
            val since = s.at - touch.at
            when {
                // The finger is still down. This is what the page was like before the press.
                since < STILL_DOWN -> touch.before = now

                // The app may still say what it was.
                since < patience && !touch.fromEdge -> {
                    out += Order.Again(patience - since)
                    return
                }

                // A slow phone may look much later. What counts is when the page began to change.
                (s.changed ?: s.at) - touch.at < LATE + patience -> explain(touch, s, now, out)

                else -> open = null
            }
            tooQuick = isTooQuick(touch, s.screen.packageName)
            if (since >= STILL_DOWN && touch.isPress && known == facts to out.size) {
                // Nobody can say what it was. Better to hear that now than when the task runs.
                open = null
                if (!tooQuick) missed(touch.before ?: now)
                out += Order.Missed
            }
        }
        unknown?.let { t ->
            unknown = null
            if (Order.Missed !in out) {
                tooQuick = isTooQuick(t, s.screen.packageName)
                if (!tooQuick) missed(t.before ?: now)
                out += Order.Missed
            }
        }
        look = now
        opened = null
        make(RawScreen(s.at, s.screen))
        if (tooQuick && Order.Missed in out) miss = Miss(null, page(now), maker.steps.size)
        forgetTheWayBack(page(now))
        remember(now)
        putGlass(s, now, out)
    }

    /** The page changed, and nobody said why. */
    private fun explain(t: Touch, s: Sign.Seen, now: Look, out: MutableList<Order>) {
        val before = t.before ?: return
        val old = before.screen.packageName
        val new = s.screen.packageName
        if (old in context.launchers || old == SYSTEM_UI || old == context.ownPackage) {
            // Something was opened from the home screen, the recent apps or a notification.
            open = null
            // Unless the app was there already, and it doesn't tell its presses.
            if (isTooQuick(t, new) && (s.hides || new in hidden)) out += Order.Missed
            return
        }
        if (new in context.launchers) {
            open = null
            if (miss == null) key(s.at, Key.HOME)
            return
        }
        if (new == SYSTEM_UI) return
        val here = page(now)
        val was = page(before)
        val same = new == old && here.like(was) >= SAME_PAGE
        if (same && before.signature == now.signature) {
            t.looked = true
            return
        }
        if (cameKeyboard(before, now) && new == old && here.isPartOf(was)) {
            // A finger on a text field. The app only tells about the second one.
            open = null
            return
        }
        if (!t.inside && wentBack(t, s, here, was)) return
        val keyboardWent = before.screen.keyboard != null && now.screen.keyboard == null
        if (t.fromEdge) {
            // Only the keyboard went away, or a page came that we haven't seen before.
            open = null
            if (!same && !keyboardWent) key(s.at, Key.BACK)
            return
        }
        // With an open keyboard the finger was on its keys. "Search" is found by the step maker.
        if (t.beside || before.screen.keyboard != null && t.emptied == null) {
            open = null
            return
        }
        lost(t, before, now, same, out)
    }

    /** The app came up before the finger did, and we haven't looked at it yet. */
    private fun isTooQuick(t: Touch, app: String): Boolean =
        t.before?.screen?.packageName != app && opened?.let { it.packageName == app && t.at > it.at } == true

    /** A page from before is back. */
    private fun wentBack(t: Touch, s: Sign.Seen, here: Page, was: Page): Boolean {
        val back = trail.indices.reversed().drop(1).maxByOrNull { trail[it].like(here) }?.takeIf {
            trail[it].like(here) >= KNOWN_PAGE &&
                here.like(was) < trail[it].like(here)
        } ?: return false
        open = null
        val pages = (trail.lastIndex - back).coerceAtMost(t.number)
        // The way back to a page where a press was missed isn't part of the task.
        if (miss?.on?.let { it.like(here) >= KNOWN_PAGE } != true) repeat(pages) { key(s.at, Key.BACK) }
        return true
    }

    /** A press the app didn't tell about. Which one was it? */
    private fun lost(t: Touch, before: Look, now: Look, same: Boolean, out: MutableList<Order>) {
        val pkg = before.screen.packageName
        val told = pkg in tells && !(now.screen.packageName == pkg && pkg in hidden)
        val gone = Suspects.gone(before, now, scrolled = t.emptied != null || t.scrolled)
        val which = if (told) gone else (gone + Suspects.changed(before, now)).distinct()
        val sent = t.emptied?.let { now.shows(it) && !before.shows(it) } == true
        if (told && t.looked && !sent) {
            // What is gone because of the press is gone at once.
            open = null
            return
        }
        t.looked = true
        if (which.isEmpty()) {
            // Everything that could be pressed is still there, and this app would have told. It changed by itself.
            if (told || same && !isAnswer(before, now)) return
        }
        open = null
        val sender = which.singleOrNull { i -> Label(before.face(i).name).reading.meanings.any { it == Meaning.SEND || it == Meaning.REPLY } }
        val names = which.map { before.face(it).name.orEmpty() }
        when {
            // The text is on the page now, and the button that sends is gone.
            sent && sender != null -> {
                takeOver(before, t)
                make(RawClick(t.at + 1, pkg, sender))
                return
            }

            // Emptied with the keyboard, or sent with its Enter key. The step maker finds out.
            t.emptied != null && which.isEmpty() -> return

            !onlyOne && which.size in 1..MOST_SUSPECTS && names.none { it.isBlank() } && names.distinct().size == names.size -> {
                takeOver(before, t)
                val q = Order.Which(before, which)
                if (waiting.isEmpty()) out += q
                waiting.addLast(Waiting.Ask(t.at + 1, q))
                if (told && ++asked < MANY_QUESTIONS) return
            }

            else -> {
                if (!same) missed(before)
                out += Order.Missed
            }
        }
        hides(now.screen.packageName.takeIf { it == pkg } ?: pkg, out)
    }

    /** This page was only read halfway into the press. Now it is the one the press was on. */
    private fun takeOver(before: Look, t: Touch) {
        if (before !== look) make(RawScreen(t.at, before.screen))
    }

    private fun missed(l: Look) {
        miss = Miss(page(l), null, maker.steps.size)
    }

    /** Back on the page where a press was missed: whatever led there isn't part of the task. */
    private fun forgetTheWayBack(here: Page) {
        val m = miss ?: return
        val more = maker.steps.size - m.steps
        val isBack = when {
            m.on != null -> m.on.like(here) >= KNOWN_PAGE

            // Never seen before, but somebody went back to it.
            m.after != null -> more > 0 && m.after.packageName == here.packageName && m.after.like(here) < SAME_PAGE && maker.steps.last().onlyLeaves

            else -> false
        }
        if (isBack) {
            repeat(more) { maker.undo() }
            miss = null
        } else if (more > LONGEST_WAY_BACK) {
            miss = null
        }
    }

    private fun cameKeyboard(before: Look, now: Look): Boolean = before.screen.keyboard == null && now.screen.keyboard != null

    /** Something on the page reacted: another page, a switch that moved, a text that changed. Not just a page that scrolled. */
    private fun isAnswer(before: Look, now: Look): Boolean {
        val a = before.screen
        val b = now.screen
        if (page(before).like(page(now)) < SAME_PAGE || a.windows.size != b.windows.size) return true
        if (a.nodes.size != b.nodes.size) return true
        return a.nodes.indices.any { i ->
            val x = a.nodes[i]
            val y = b.nodes[i]
            x.box == y.box && (x.checked != y.checked || x.selected != y.selected || x.state != y.state || x.clickable && x.text != y.text)
        }
    }

    private fun hides(packageName: String, out: MutableList<Order>) {
        if (hidden.add(packageName)) out += Order.Hides(packageName)
        if (way == Way.BOTH && !glass) {
            glass = true
            covered = false
            out += Order.Glass(true)
        }
    }

    private fun page(l: Look): Page = Page(l.screen.packageName, l.print(hash))

    private fun remember(l: Look) {
        val p = page(l)
        if (p.packageName in context.launchers) {
            trail.clear()
            return
        }
        val last = trail.lastOrNull()
        val known = trail.indices.lastOrNull { it < trail.lastIndex && trail[it].like(p) >= KNOWN_PAGE && trail[it].like(p) > (last?.like(p) ?: 0.0) }
        when {
            known != null -> {
                while (trail.size > known + 1) trail.removeAt(trail.lastIndex)
                trail[known] = p
            }

            last != null && last.like(p) >= SAME_PAGE -> trail[trail.lastIndex] = p

            else -> trail += p
        }
        if (trail.size > MAX_TRAIL) trail.removeAt(0)
    }

    private fun putGlass(s: Sign.Seen, now: Look, out: MutableList<Order>) {
        val pkg = s.screen.packageName
        val place = pkg !in context.launchers && pkg != SYSTEM_UI && pkg != "android"
        val secret = s.hides || pkg in hidden
        val wanted = place && when (way) {
            Way.EVENTS -> false

            Way.GLASS -> true

            // A question closes at once when it is answered, and then nobody tells which answer it was. And whoever
            // draws everything himself never tells anything.
            Way.BOTH -> secret || now.hasDialog || now.isBlank && pkg !in tells
        }
        if (wanted && way == Way.BOTH && secret && pkg !in hiding && said.add(pkg)) out += Order.Hides(pkg)
        // A page that is still being built says nothing about what it will hide.
        if (wanted == glass || glass && place && s.screen.nodes.size < FEW) return
        glass = wanted
        covered = false
        out += Order.Glass(wanted)
    }

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        const val NEVER = Long.MIN_VALUE / 2

        /** No finger is faster than this. */
        const val STILL_DOWN = 60L

        /** An app says that something was pressed before the page changes. So long we wait for it. */
        const val WAIT_FOR_EVENT = 350L

        /** A page that changes later than this has its own reasons. */
        const val LATE = 3_000L
        const val SAME_PAGE = 0.5
        const val KNOWN_PAGE = 0.7
        const val MAX_TRAIL = 20
        const val FEW = 3

        /** So many names fit into one question. */
        const val MOST_SUSPECTS = 4

        /** An app that makes us ask this often gets the glass. */
        const val MANY_QUESTIONS = 2

        /** Whoever does more than this after a missed press doesn't want to go back. */
        const val LONGEST_WAY_BACK = 3
    }
}
