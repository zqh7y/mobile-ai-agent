package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WatchStop
import com.zqh7y.showonce.brain.Wheels
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.Key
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
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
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
     * @property caught the glass caught it, but the app was too busy to tell what is there now. The app gets it at [at]. What it says
     * then, or the page that comes, has to tell what it was.
     */
    @Serializable
    @SerialName("down")
    data class Down(override val at: Long, val inside: Boolean = false, val caught: RawTouch? = null) : Sign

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
     * @property other the very thing that was pressed is in that look, but it says something else by now. Then [node] is only a guess.
     * @property said what stands on it now, together with [description]. Empty for text fields and passwords.
     */
    @Serializable
    @SerialName("clicked")
    data class Clicked(
        override val at: Long,
        val packageName: String,
        val node: Int?,
        val hold: Boolean = false,
        val other: Int? = null,
        val said: List<String> = emptyList(),
        val description: String? = null,
    ) : Sign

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

    /** The notifications or the quick settings lie over everything, and Android shows nobody what is on them. */
    data object Panel : Order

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
open class WatchMind(
    private val context: ShowContext,
    private val hash: WordHash,
    /** From earlier shows: apps that hide their presses. */
    private val hiding: Set<String> = emptySet(),
    private val way: Way = Way.BOTH,
    /** Wait for one press only and tell it, instead of making steps. */
    private val onlyOne: Boolean = false,
    /** Is the screen read aloud? Then a double tap reaches an app without a finger, and to us it looks like a touch beside the glass. */
    private val explores: () -> Boolean = { false },
) {
    private val maker = StepMaker(context, hash)
    private var look: Look? = null

    /** The numbers of things in a [Sign] belong to this look. It isn't always [look]: our own page never becomes one. */
    private var numbered: Screen? = null
    private var numberedAt = NEVER

    /** Fingers that seem to have met our own page. A slow phone tells late that another app was in front again already. */
    private val onOwnPage = ArrayList<Doubtful>()

    private class Doubtful(val finger: Sign.OnGlass, val look: Look?, val steps: Int, val seenAt: Long)

    /** Do those numbers mean anything in [look]? If not, they would be somebody else's button. */
    private val hasNumbers: Boolean get() = numbered?.let { look?.isOf(it) == true } ?: true

    /** The last look that didn't count, and how many looks in a row were cut off. */
    private var glimpse: Pair<Sign.Seen, Look>? = null
    private var cuts = 0
    private var glass = false
    private var hidden = hiding.toMutableSet()

    /** Apps that told of a press, and nobody could say which of several alike it was. The next time the finger says it. */
    private val unplaced = HashSet<String>()
    private var said = HashSet<String>()

    /** Apps that told a press during this show. What they don't tell is gone from the page (see [Suspects]). */
    private val tells = HashSet<String>()

    /** Since when a big part of the page says nothing about itself. */
    private var drawnSince = NEVER

    /** What happened since a question that isn't answered yet, and further questions. */
    private val waiting = ArrayDeque<Waiting>()
    private var count = 0
    private var stopped = false

    /** The last touch nobody explained yet. */
    private var open: Touch? = null

    /** From here on the last press may have changed the page. */
    private var pressedAt = NEVER
    private val trail = ArrayList<Page>()

    /** When the page that is open came up. */
    private var cameAt = NEVER

    /** What the user typed last. */
    private var written = ""
    private var writtenOn: Page? = null

    /** Something was pressed since he typed, or a key of the phone. That explains a field that is empty now. */
    private var pressedSince = false
    private var vanished: Vanished? = null

    /** "What did you press?" was the last thing, and it was none of them. */
    private var refused = false

    /** Typed into a field we haven't seen on the page yet. */
    private var homeless: Sign.Typed? = null
    private var homelessBegan = ""

    /** A finger that moved over something, and the page it was on. */
    private var swiped: Pair<RawTouch, Look>? = null

    /** When he was on which page, told by its texts. The newest is the last. */
    private val pages = ArrayDeque<Pair<Long, Set<Long>>>()

    /** [text] stood in a field and was gone in one jump, and nobody said why. */
    private class Vanished(val text: String, val at: Long, val before: Look?, val byFinger: Boolean)

    /** When the last look that counts was taken, and when something was typed last. */
    private var lookedAt = NEVER
    private var typedAt = NEVER

    /** When a finger was noticed last, wherever it was. */
    private var fingerAt = NEVER

    /** We stopped waiting for what this finger did. If the app still tells of a press now, that was it. */
    private var silent: Touch? = null

    /** How late the phone told us things at the last look. */
    private var lag = 0L

    /** The last press that nobody could see. */
    private var miss: Miss? = null

    /** He seems to have gone back, and nothing but the page said so. */
    private var guessed: Guess? = null

    /** An app said that something was pressed, and before anybody could say what, the next finger came. */
    private var unknown: Touch? = null

    /** Apps whose buttons say "done" to a press by name and do nothing. Only a finger moves them. */
    private val deaf = HashSet<String>()

    /** The notifications or the quick settings were open at the last look. */
    private var underPanel = false

    /** How often we had to ask in this show. */
    private var asked = 0

    /** The glass is really on the screen, not only ordered. */
    private var covered = false

    /** Since when, and when the keyboard came up or got another height. In between a finger could get past the glass. */
    private var coveredAt = NEVER
    private var keysAt = NEVER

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
        /** And the glass had already made room for the keyboard. */
        val onKeys: Boolean = false,
        /** The glass was there, or on its way, and the screen is read aloud: it may have been anywhere. */
        val anywhere: Boolean = false,
        /** Where it was. Only known when the glass caught it while the app was too busy to be read. */
        val place: RawTouch? = null,
    ) {
        /** This stood in a text field, and all of it went away with this touch. */
        var emptied: String? = null

        /** The app didn't say that the field is empty now. Then it may have kept quiet about a press as well. */
        var isEmptiedInSilence = false

        /** It closed the page, and what was typed there is kept. */
        var keeps = false

        /** The page was looked at since, and there was no reason to ask. */
        var looked = false

        /** The app said that something was pressed, and we can't find it on the page as we know it. */
        var isPress = place != null

        /** What the app said about it, and the page it was on. */
        var told: Pair<Sign.Clicked, Look>? = null

        /** This was read while the finger was down or after it, and it was still the page from before. */
        var isSame = false

        /** The page moved. If nothing was pressed, the finger did that and nothing else. */
        var scrolled = false
    }

    /** @property on the page he was on. @property steps so many were there before. */
    private class Guess(val at: Long, val on: Look, val steps: Int)

    /**
     * A press that was missed. The user goes back and presses again, and that way back isn't part of the task.
     * @property on null when the finger was quicker than our first look at the app.
     * @property after where it led.
     * @property steps so many were there.
     */
    private class Miss(val on: Page?, val after: Page?, val steps: Int)

    private sealed interface Waiting {
        class Fact(val raw: Raw) : Waiting

        /** @property orEnter when it was none of them, it was the Enter key. */
        class Ask(val at: Long, val which: Order.Which, val orEnter: Boolean = false) : Waiting
    }

    private class Page(val packageName: String, val print: ScreenPrint, val look: Look) {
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

    open fun on(s: Sign): List<Order> {
        if (stopped) return emptyList()
        val out = ArrayList<Order>()
        when (s) {
            is Sign.Seen -> {
                val page = Panels.without(s.screen, SYSTEM_UI)
                seen(if (page === s.screen) s else s.copy(screen = page), out)
                if (out.none { it is Order.Again }) {
                    numbered = page
                    numberedAt = s.at
                }
            }

            is Sign.Down -> if (s.caught != null && onlyOne) {
                out += Order.Missed
            } else {
                nextFinger(out)
                fingerAt = s.at
                refused = false
                pressedAt = s.at + STILL_DOWN
                down(s)
            }

            is Sign.OnGlass -> onGlass(s, out)

            is Sign.Taken -> open = Touch(s.at, look, fromEdge = true, number = 1)

            is Sign.Clicked -> clicked(if (hasNumbers) s else s.copy(node = null, other = null), out)

            is Sign.Typed -> {
                typedAt = s.at
                typed(if (hasNumbers) s else s.copy(node = null), out)
            }

            is Sign.Scrolled -> if (s.moved) open?.scrolled = true

            is Sign.SystemKey -> systemKey(s)

            is Sign.Covered -> {
                covered = glass && s.on
                coveredAt = s.at
            }

            is Sign.Opened -> {
                if (s.packageName != context.ownPackage) wasInFront(s, out)
                if (opened?.packageName != s.packageName) opened = s
            }
        }
        if (!onlyOne) {
            maker.stop?.let {
                stopped = true
                out += Order.Stop(it)
            }
            counted(out)
            if (Order.Missed in out) missedAt = maker.steps.size
        }
        return out
    }

    /** What [undo] took back. While a question was open, there may have been one more press than the user knew of. */
    var undone: Step? = null
        private set

    fun undo(): List<Order> {
        forgetQuestions()
        undone = maker.steps.lastOrNull()
        maker.undo()
        return ArrayList<Order>().also(::counted)
    }

    /** The user says what it was, or null when it was something else. */
    fun answer(node: Int?): List<Order> {
        val ask = waiting.removeFirstOrNull() as? Waiting.Ask ?: return emptyList()
        val out = ArrayList<Order>()
        val look = ask.which.look
        val known = maker.steps.map { it.id }.toSet()
        if (node != null) maker.add(RawClick(ask.at, look.screen.packageName, node))
        // What came after it shows whether Enter did it.
        tellWaiting()
        refused = node == null && !(ask.orEnter && maker.steps.any { it.kind == StepKind.ENTER && it.id !in known })
        if (refused) {
            miss = Miss(page(look), null, known.size)
            out += Order.Missed
        }
        (waiting.firstOrNull() as? Waiting.Ask)?.let { out += it.which }
        counted(out)
        return out
    }

    /** A press was caught, and the app never got it. So it is no step, and he has to press again. */
    fun neverArrived(): List<Order> {
        if (stopped) return emptyList()
        missedAt = maker.steps.size
        return listOf(Order.Missed)
    }

    fun isDeaf(packageName: String): Boolean = packageName in deaf

    /**
     * One press with a finger did what none of those by name had done. So they all were one press, and only the first [steps] stay.
     */
    fun hearsOnlyFingers(packageName: String, steps: Int): List<Order> {
        deaf += packageName
        val out = ArrayList<Order>()
        if (!stopped && !onlyOne && maker.steps.size > steps) {
            forgetQuestions()
            while (maker.steps.size > steps) maker.undo()
            counted(out)
        }
        return out
    }

    /** A run has to know it from the start. Else it presses by name first, sees nothing happen, and has to ask. */
    private fun forFinger(s: Step): Step = if (s.mark?.packageName in deaf && s.kind in pressed) s.copy(byFinger = true) else s

    private fun onlyPressed(k: TouchKind): TouchKind = if (k == TouchKind.TWICE) k else TouchKind.TAP

    private fun tellWaiting() {
        while (true) {
            val f = waiting.firstOrNull() as? Waiting.Fact ?: return
            waiting.removeFirst()
            maker.add(f.raw)
        }
    }

    /** The show ended, and something he did last could not be understood. He has to hear that the end may be missing. */
    var isEndLost = false
        private set

    /** So many steps were there when he heard "Press it again". With as many at the end, he never did. */
    private var missedAt = -1

    /**
     * The finger was there, and neither the app nor the page has answered yet. Our own windows never tell of a finger, so it isn't the
     * one on "Done". One more look before [finish] may still tell what it was.
     */
    val isWaiting: Boolean
        get() = open?.let { t ->
            t.isPress || !t.fromEdge && !t.scrolled && typedAt < t.at && (glimpse != null || lookedAt < t.at + WAIT_FOR_EVENT + 2 * lag)
        } == true

    /** The show is over. */
    open fun finish(): List<Step> {
        settle()
        forgetQuestions()
        return maker.finish().map(::forFinger)
    }

    /** Nobody looks again after "Done". The last look has to do, although the app could still have said more. */
    private fun settle() {
        val out = ArrayList<Order>()
        val s = glimpse?.first
        val steps = maker.steps.size
        val waits = isWaiting
        val asks = waiting.any { it is Waiting.Ask }
        if (s != null && !stopped) seen(s, out, isLast = true)
        isEndLost =
            asks || refused || waits && maker.steps.size == steps || out.any { it is Order.Which || it == Order.Missed } || open?.isPress == true ||
            homeless != null ||
            unknown != null ||
            missedAt == maker.steps.size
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
        silent = null
        val last = open?.takeIf { s.at - it.at < LATE && !it.onlyScrolled }
        forget(open)
        val gap = look?.let(::gap) ?: 0
        val anywhere = glass && explores()
        open = Touch(
            s.at,
            look,
            fromEdge = false,
            number = (last?.number ?: 0) + 1,
            inside = s.inside || s.caught != null,
            beside = s.caught == null && covered && gap <= 0 && !anywhere,
            onKeys = s.caught == null && covered && coveredAt > keysAt && gap == 0 && !anywhere,
            anywhere = anywhere,
            place = s.caught,
        )
        guessed = null
        make(RawTouch(s.at, TouchKind.OUTSIDE))
    }

    /** So much room was between the glass and the keyboard. In there a finger on "Send" gets past the glass. Below zero: the glass was over the keys. */
    private fun gap(l: Look): Int {
        val keys = l.screen.keyboard?.box ?: return 0
        val glass = l.screen.windows.filter { it.kind == WindowKind.OURS && it.box.width >= keys.width * 9 / 10 }.maxOfOrNull { it.box.bottom } ?: return 0
        return keys.top - glass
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
        refused = false
        open = null
        silent = null
        // On our own page. It never becomes a step.
        if (!hasNumbers) {
            if (s.at > numberedAt && s.touch.kind.isPress) {
                onOwnPage += Doubtful(s, look, maker.steps.size, numberedAt)
            }
            return
        }
        met(s, out)
    }

    /**
     * The app is too busy to tell its whole page again. [newest] is what it told after the finger came down. That is enough when the
     * thing under the finger is still the one we know.
     */
    fun stillKnows(x: Int, y: Int, newest: Screen): Boolean {
        val old = look?.takeIf { hasNumbers && it.screen.packageName == newest.packageName } ?: return false
        val name = old.pressedAt(x, y)?.let { old.face(it).name }
        return !name.isNullOrBlank() && StillThere.at(x, y, old, Look(newest)) != null
    }

    /**
     * A message that slid in, or the whole panel, lies here over the page. The glass is above both and catches the finger, but it wasn't
     * meant for the button behind them.
     */
    fun isOnPanel(x: Int, y: Int): Boolean = look?.let { Panels.isAt(it, x, y, SYSTEM_UI) } == true

    /** Since [s] the other app was in front. Whoever pressed after that didn't press on our page. */
    private fun wasInFront(s: Sign.Opened, out: MutableList<Order>) {
        // Otherwise it was in front before our page.
        val known = onOwnPage.filter { s.at > it.seenAt }
        onOwnPage -= known.toSet()
        val steps = maker.steps.size
        for (d in known) {
            if (d.finger.at < s.at) continue
            // Later steps are there already, or another page: this one would come at the wrong place.
            if (d.look === look && d.steps == steps) {
                met(d.finger, out)
            } else if (!onlyOne) {
                out += Order.Missed
            }
        }
    }

    private fun met(s: Sign.OnGlass, out: MutableList<Order>) {
        val l = look
        if (s.touch.kind.isPress) {
            nextFinger(out)
            isExplained(out)
        }
        if (l == null && !onlyOne && s.touch.kind.isPress) {
            out += Order.Missed
        } else if (onlyOne) {
            val t = s.touch
            // The app is about to say which of the two it was. Otherwise the message is learned instead of the button below it.
            if (l != null && l.isUnsureAt(t.x, t.y)) return
            if (l != null && t.kind.isPress) l.pressedAt(t.x, t.y)?.let { out += Order.Pressed(l, it) }
        } else if (l != null && !knows(l, s.touch)) {
            missed(l)
            out += Order.Missed
        } else {
            val steps = maker.steps.size
            make(s.touch)
            // "Slide to pay" is a step already. Whatever comes after a press comes from the press.
            swiped = l?.takeIf { s.touch.kind == TouchKind.MOVE && maker.steps.size == steps && !maker.isHolding }?.let { s.touch to it }
        }
    }

    /** While an app is still starting, it doesn't say what is where. A place on such a page means nothing the next time. */
    private fun knows(l: Look, t: RawTouch): Boolean {
        if (!t.kind.isPress) return true
        if (l.screen.nodes.isEmpty()) return false
        return !l.screen.cut || l.pressedAt(t.x, t.y)?.let { l.screen.nodes[it].clickable } == true
    }

    private fun clicked(sign: Sign.Clicked, out: MutableList<Order>) {
        guessed = null
        val s = (open?.place?.let { checked(sign, it) } ?: sign).let(::still)
        if (s.packageName == context.ownPackage) return
        pressedAt = s.at
        if (s.packageName != SYSTEM_UI) isExplained(out)
        val touch = open
        val slow = silent
        silent = null
        val ofApp = s.packageName !in context.launchers && s.packageName != SYSTEM_UI
        // A press before we have seen a page.
        val l = look ?: return if (ofApp && !onlyOne) out += Order.Missed else Unit
        if (touch != null && ofApp) tells += s.packageName
        // Something was pressed that isn't there any more. The next look shows what is missing.
        if ((s.node == null || s.other != null) && touch != null && !touch.beside) {
            if (ofApp && touch.told == null) touch.told = s to l
            touch.isPress = touch.isPress || ofApp
            return
        }
        open = null
        if (!ofApp || s.node == null && slow == null) return
        val finger = touch ?: slow
        val late = finger?.takeIf { s.at - it.at > StepMaker.FINGER_MILLIS }
        when {
            onlyOne -> if (s.node != null && isHis(touch, s)) out += Order.Pressed(l, l.pressable(s.node) ?: s.node)

            // The app only confirmed it. Where the finger was says more than the middle of the thing.
            s.node != null && touch?.place != null -> make(
                touch.place.copy(at = touch.at, kind = if (s.hold) TouchKind.HOLD else onlyPressed(touch.place.kind)),
            )

            s.node != null && late == null -> make(RawClick(s.at, s.packageName, s.node, s.hold))

            // The phone is slow, and the page is still the one the finger was on.
            s.node != null && late != null && late === touch && s.at - late.at <= StepMaker.FINGER_MILLIS + 2 * lag ->
                make(RawClick(late.at + 1, s.packageName, s.node, s.hold))

            // Too late to be sure. An app can also press its own buttons.
            else -> {
                missed(finger?.before ?: l)
                out += Order.Missed
            }
        }
    }

    /** It is the very thing, and it says what it said before, only in another order. */
    private fun still(s: Sign.Clicked): Sign.Clicked {
        val i = s.other?.takeIf { s.node == null && s.said.isNotEmpty() } ?: return s
        val a = look?.screen ?: return s
        return if (i in a.nodes.indices && a.nodes[i].description == s.description && Spoken.says(a, i, s.said)) s.copy(node = i, other = null) else s
    }

    /** The app was too busy to be read, so the page may be another one by now. The finger and the app have to mean the same thing. */
    private fun checked(s: Sign.Clicked, place: RawTouch): Sign.Clicked {
        // The page changed, but it is the very button. In a list it could be somebody else's row.
        val same = s.other?.takeIf { s.node == null && s.said.isEmpty() && s.description == null && look?.rowOf(it) == null }
        val node = (s.node ?: same)?.takeIf { isOn(place, look, it) }
        return s.copy(node = node, other = s.other.takeIf { same == null })
    }

    private fun isOn(t: RawTouch, l: Look?, node: Int): Boolean =
        l != null && node in l.screen.nodes.indices && l.pressedAt(t.x, t.y) == (l.pressable(node) ?: node)

    /**
     * The one press he was asked for. With a screen reader a double tap has to come right before it. Without that it would be a press of
     * ours that is told late, or one the app made itself.
     */
    private fun isHis(t: Touch?, s: Sign.Clicked): Boolean =
        if (glass && explores()) t != null && s.at - t.at in 0..StepMaker.FINGER_MILLIS else !covered

    /** A press. Whatever vanishes from now on went with it, and what we couldn't place until now is lost. */
    private fun isExplained(out: MutableList<Order>) {
        pressedSince = true
        vanished = null
        if (homeless != null && !onlyOne) out += Order.Missed
        homeless = null
    }

    private fun typed(s: Sign.Typed, out: MutableList<Order>) {
        guessed = null
        if (s.packageName == context.ownPackage) return
        // The list scrolls to the new message first, and then the app tells that the field is empty.
        val emptiedNow = s.text.isNullOrEmpty() && !s.password && written.isNotEmpty()
        val touch = open?.takeIf { !it.onlyScrolled || emptiedNow && s.at - it.at < LATE }
        if (!s.text.isNullOrEmpty()) {
            vanished = null
            pressedSince = false
        } else if (touch == null && !s.password && written.isNotBlank() && !pressedSince) {
            vanished = Vanished(written, s.at, look, byFinger = s.at - fingerAt < WAIT_FOR_EVENT * 2)
        }
        val isPlaced = s.node != null || s.packageName in context.launchers || s.packageName == SYSTEM_UI
        if (homeless == null && !isPlaced) homelessBegan = s.text.orEmpty()
        when {
            isPlaced -> homeless = null

            !s.text.isNullOrEmpty() || s.password -> homeless = s

            // Typed and gone again, and we never saw where.
            homeless != null -> {
                homeless = null
                vanished = null
                written = ""
                if (!onlyOne) out += Order.Missed
            }
        }
        if (touch != null && s.text.isNullOrEmpty() && !s.password && written.isNotEmpty()) {
            // Taken out with the keyboard, or sent with a button that isn't there any more. The page will tell.
            touch.emptied = written
        } else {
            forget(open)
        }
        written = s.text.orEmpty()
        writtenOn = look?.let(::page)
        make(RawText(s.at, s.packageName, s.node, s.text, s.password))
    }

    private fun systemKey(s: Sign.SystemKey) {
        guessed = null
        open = null
        pressedSince = true
        vanished = null
        key(s.at, s.key)
    }

    private fun key(at: Long, k: Key) {
        make(RawKey(at, k))
    }

    // ---- Looks ------------------------------------------------------------------------------------------------------

    private fun seen(s: Sign.Seen, out: MutableList<Order>, isLast: Boolean = false) {
        if (s.screen.packageName == context.ownPackage) return
        // A slow phone also tells slowly what was pressed.
        val patience = if (isLast) 0 else WAIT_FOR_EVENT + 2 * s.lag
        lag = s.lag
        open?.let { seeSame(it, s) }
        if (s.at < pressedAt && s.until > pressedAt) {
            // Read while something was pressed: half of it is from before, half of it from after. Still better than nothing.
            open?.takeIf { t -> t.before?.let { it.screen.nodes.size < FEW && it.screen.packageName == s.screen.packageName } == true }?.before = Look(s.screen)
            out += Order.Again(patience)
            return
        }
        val now = Look(s.screen)
        if (!isLast && isWorse(now) || isTooEarly(s, now, patience, out)) {
            glimpse = s to now
            if (out.none { it is Order.Again }) out += Order.Again(LOOK_AGAIN)
            return
        }
        glimpse = null
        val last = look
        // A chat scrolls to the new message. Whoever sent it did more than scroll.
        open?.takeIf { it.onlyScrolled }?.let { t -> t.before?.let { seeEmptied(t, it, now) } }
        if (open?.onlyScrolled == true) {
            // Another tab is open now: in a pager the finger did that, and nobody saw it.
            val from = open?.before
            val wheel = if (onlyOne || from == null) null else Wheels.turned(from, now)
            if (wheel != null && from != null) {
                // Which way doesn't matter, only where it stands now.
                val b = from.screen.nodes[wheel].box
                open?.let { t ->
                    takeOver(from, t)
                    make(RawTouch(t.at, TouchKind.MOVE, b.centerX, b.bottom - 1, b.centerX, b.top))
                }
            } else if (!onlyOne && from != null && from.screen.packageName == now.screen.packageName && Swipes.turned(from, now, hash)) {
                out += Order.Missed
                // The next time the finger itself has to say it.
                unplaced += now.screen.packageName
            }
            open = null
        }
        swiped?.let { (touch, on) ->
            val press = if (open != null) null else Swipes.slipped(touch, on, now, pages.filter { it.first < touch.at }.map { it.second }, hash)
            press?.let(::make)
            // The row still slides away in the first look.
            val did = press == null && open == null && Swipes.didSomething(touch, on, now)
            if (did) Swipes.asPress(touch, on)?.let(::make) ?: out.add(Order.Missed)
            if (did || press != null || open != null || s.at - touch.at > SLIDES_AWAY) swiped = null
        }
        wasNoWayBack(s, now, out)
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
                    glimpse = s to now
                    out += Order.Again(patience - since)
                    return
                }

                // A slow phone may look much later. What counts is when the page began to change.
                (s.changed ?: s.at) - touch.at < LATE + patience -> explain(touch, s, now, out)

                else -> {
                    silent = touch
                    open = null
                }
            }
            tooQuick = isTooQuick(touch, s.screen.packageName)
            if (since >= STILL_DOWN && touch.isPress && known == facts to out.size) {
                // Nobody can say what it was. Better to hear that now than when the task runs.
                open = null
                if (!tooQuick) missed(touch.before ?: now)
                touch.told?.let { unplaced += it.first.packageName }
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
        if (last != null && last.screen.keyboard?.box?.top != now.screen.keyboard?.box?.top) keysAt = s.until
        look = now
        pages += s.at to now.print(hash).texts
        if (pages.size > MOST_PAGES) pages.removeFirst()
        lookedAt = s.at
        // While a page slides in there is nothing for a moment but the bars of the system.
        if (s.screen.packageName != SYSTEM_UI || opened?.packageName == SYSTEM_UI) opened = null
        makeWithText(s, now, last, out)
        vanished?.let { conclude(it, now, out) }
        if (tooQuick && Order.Missed in out) miss = Miss(null, page(now), maker.steps.size)
        forgetTheWayBack(page(now))
        remember(now, s.at)
        // Only a page that has settled tells whether something was carried, and then nothing else may happen for a long time.
        mayBeCarried = maker.isHolding
        putGlass(s, now, out)
    }

    /**
     * Something changed right before the finger, and nobody can see what: a line that moves along, or a clock. When the page still
     * says the same after the finger, it is the page the finger met. What Android tells may be a little old, so only later looks count.
     */
    private fun seeSame(t: Touch, s: Sign.Seen) {
        val before = t.told?.second ?: t.before ?: return
        if (s.at - t.at < STILL_DOWN) return
        if (!s.screen.cut && s.screen.packageName == before.screen.packageName && Look(s.screen).signature == before.signature) t.isSame = true
    }

    /** The app was too slow to tell the whole page. What we know of it is better than that, so we ask again. */
    private fun isWorse(now: Look): Boolean {
        val isPart = now.screen.cut && look?.let { !it.screen.cut && page(now).isPartOf(page(it)) } == true
        cuts = if (isPart) cuts + 1 else 0
        // Some pages never get done.
        return cuts in 1..MOST_CUTS
    }

    /** What was typed is gone, or it stands nowhere. The app may still say why. */
    private fun isTooEarly(s: Sign.Seen, now: Look, patience: Long, out: MutableList<Order>): Boolean {
        val at = vanished?.at ?: homeless?.takeIf { fieldOf(it, now, look) == null }?.at ?: return false
        if (s.at - at >= patience) return false
        out += Order.Again(patience - (s.at - at))
        return true
    }

    /** Where this was typed. Exactly one field may hold it, and not since before. */
    private fun fieldOf(t: Sign.Typed, now: Look, last: Look?): Int? {
        if (now.screen.packageName != t.packageName) return null
        val nodes = now.screen.nodes
        val fields = nodes.indices.filter { nodes[it].editable && now.visible(it) }
        if (t.password) return fields.singleOrNull { nodes[it].password }
        val same = fields.filter { nodes[it].text == t.text }
        val old = last?.screen?.nodes?.filter { it.editable }.orEmpty().map { it.viewId to it.text }
        return same.singleOrNull() ?: same.filter { (nodes[it].viewId to nodes[it].text) !in old }.singleOrNull()
    }

    /** Now the field is there, too, and in it stands what was typed a moment ago. If it isn't there, the text is lost, and he has to know. */
    private fun makeWithText(s: Sign.Seen, now: Look, last: Look?, out: MutableList<Order>) {
        val h = homeless ?: return make(RawScreen(s.at, s.screen))
        val field = fieldOf(h, now, last)
        if (field == null) {
            make(RawScreen(s.at, s.screen))
            // Whoever pulls down the notifications comes back.
            if (s.screen.cut || s.screen.packageName == SYSTEM_UI) return
            homeless = null
            if (!onlyOne && Order.Missed !in out) out += Order.Missed
            return
        }
        homeless = null
        // One letter came first, so there was nothing before it.
        if (homelessBegan.length == 1) {
            make(RawScreen(h.at, s.screen.copy(nodes = s.screen.nodes.mapIndexed { i, n -> if (i == field) n.copy(text = null) else n })))
        } else {
            make(RawScreen(h.at, s.screen))
        }
        make(RawText(h.at, h.packageName, field, h.text, h.password))
        make(RawScreen(s.at, s.screen))
    }

    /** A new finger explains nothing that was gone before it. */
    private fun nextFinger(out: MutableList<Order>) {
        val v = vanished ?: return
        val now = (glimpse?.second ?: look)?.takeIf { it !== v.before } ?: return
        conclude(v, now, out)
    }

    /**
     * What he typed is gone in one jump, and there was no press, no Enter and no key. Then a press was lost, most likely "Send", while
     * the clear window was away for a moment. Whoever took it all out himself is asked once more than needed.
     */
    private fun conclude(v: Vanished, now: Look, out: MutableList<Order>) {
        vanished = null
        if (onlyOne || now.screen.nodes.any { it.editable && it.text?.contains(v.text) == true }) return
        val sent = v.before?.let { SentText.wentOut(it, now, v.text) } == true
        // The last letter of a word that was taken out letter by letter, or everything with one key.
        if (!sent && (v.byFinger || v.text.length < 2)) return
        if (maker.steps.lastOrNull()?.kind == StepKind.ENTER) return
        val before = v.before
        if (before != null && before.screen.nodes.any { it.editable } && page(before).like(page(now)) < SAME_PAGE) missed(before)
        out += Order.Missed
    }

    /** The page changed, and nobody said why. */
    private fun explain(t: Touch, s: Sign.Seen, now: Look, out: MutableList<Order>) {
        val before = t.before ?: return
        val old = before.screen.packageName
        val new = s.screen.packageName
        // What changed just before the finger landed he can't have seen: he meant the page from before.
        if (isToldByPage(t, now, out, isFresh = t.isSame || s.changed?.let { it > t.at - STILL_DOWN } == true)) return
        // Nobody knows the page it was on, so nothing else can be made of it. He hears that he has to press again.
        if (t.place != null) return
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
        if (cameKeyboard(before, now) && new == old) {
            val door = doorOfField(before, now)
            if (door != null) {
                open = null
                if (onlyOne) {
                    out += Order.Pressed(before, door)
                } else {
                    takeOver(before, t)
                    make(RawClick(t.at + 1, old, door))
                }
                return
            }
            // A finger on a text field. The app only tells about the second one. Without a field on the page it was a button that brought one.
            if (here.isPartOf(was) && hasField(before)) {
                open = null
                return
            }
        }
        if (isClosedWithText(t, before, now, out)) return
        // The back button of the phone tells its own press, and nothing else proves here that he went back.
        if (!t.inside && !t.anywhere && wentBack(t, s, here, was)) return
        // Not every app tells that it emptied the field. The page shows it.
        if (t.emptied == null) seeEmptied(t, before, now)
        val keyboardWent = before.screen.keyboard != null && now.screen.keyboard == null
        if (t.fromEdge) {
            // Only the keyboard went away, or a page came that we haven't seen before.
            open = null
            if (!same && !keyboardWent) key(s.at, Key.BACK)
            return
        }
        if (isSentWithButton(t, before, now, out)) return
        if (isDroppedDown(t, before, now, out)) return
        // With an open keyboard the finger was on its keys. "Search" is found by the step maker.
        val isOnKeys = before.screen.keyboard != null && t.emptied == null && !t.keeps && (!t.anywhere || same && !keyboardWent)
        if (t.beside || isOnKeys) {
            open = null
            return
        }
        lost(t, before, now, same, out)
    }

    /** The old kind of drop-down list never tells that it was pressed. But the list that came lies at it, and what it says stands in there. */
    private fun isDroppedDown(t: Touch, before: Look, now: Look, out: MutableList<Order>): Boolean {
        if (t.fromEdge || t.told != null) return false
        val (on, i) = DropDown.opened(before, now)?.let { before to it } ?: shinesThrough(before, now) ?: return false
        open = null
        if (onlyOne) {
            out += Order.Pressed(on, i)
        } else {
            takeOver(on, t)
            make(RawClick(t.at + 1, on.screen.packageName, i, hold = false))
        }
        return true
    }

    /**
     * A side menu hides the page behind it from everybody who reads the screen, but where the menu is empty a finger still gets through.
     * The list that came lies on a drop-down list of the page before, so that one was pressed.
     */
    private fun shinesThrough(before: Look, now: Look): Pair<Look, Int>? {
        val here = page(before)
        val old = trail.lastOrNull { it.look !== before && it.packageName == here.packageName && it.like(here) < SAME_PAGE }?.look ?: return null
        val i = DropDown.opened(old, now) ?: return null
        val box = old.screen.nodes[i].box
        val isSameWindow = old.screen.title == before.screen.title && old.screen.width == before.screen.width
        return (old to i).takeIf { isSameWindow && before.pressedAt(box.centerX, box.centerY)?.let { k -> before.screen.nodes[k].clickable } != true }
    }

    /**
     * He typed into a dialog, and now it is closed. That was Enter, or "OK", or "Cancel", and the dialog was gone before the app could tell.
     * The way back would only have hidden the keyboard. With the glass over the dialog the finger was on the keys.
     */
    private fun isClosedWithText(t: Touch, before: Look, now: Look, out: MutableList<Order>): Boolean {
        val s = before.screen
        if (onlyOne || t.fromEdge || t.beside || t.anywhere || t.told != null || t.place != null || s.cut || now.screen.cut) return false
        if (s.keyboard == null || now.screen.keyboard != null || s.packageName != now.screen.packageName || !before.hasDialog && !isLow(before)) return false
        if (written.isBlank() || s.nodes.none { it.editable && it.text == written } || now.screen.nodes.any { it.editable && it.text == written }) return false
        val which = Suspects.gone(before, now, scrolled = false)
        val names = which.map { before.face(it).name.orEmpty() }
        if (which.size !in 1..MOST_SUSPECTS || names.any { it.isBlank() } || names.distinct().size < names.size) return false
        open = null
        takeOver(before, t)
        val q = Order.Which(before, which)
        if (waiting.isEmpty()) out += q
        waiting.addLast(Waiting.Ask(t.at + 1, q, orEnter = true))
        return true
    }

    private fun seeEmptied(t: Touch, before: Look, now: Look) {
        val gone = SentText.typed(before).singleOrNull { SentText.wentOut(before, now, it.text) && SentText.wentWithPress(before, now, it, leadsAway = false) }
        t.emptied = gone?.text ?: return
        t.isEmptiedInSilence = true
    }

    /** The app told of the press, but only the page now shows which one it was. */
    private fun isToldByPage(t: Touch, now: Look, out: MutableList<Order>, isFresh: Boolean): Boolean {
        val (told, on) = t.told ?: return false
        // A row that shows somebody else by now: her name stood in another row before.
        val row = told.node?.takeIf { on.rowOf(it)?.second == it }
        val i = OwnAnswer.which(on, now, told, isFresh) ?: OwnAnswer.flipped(on, now, told) ?: row ?: OwnAnswer.opened(on, now, told, t.place) ?: return false
        if (t.place?.let { isOn(it, on, i) } == false) return false
        open = null
        if (onlyOne) {
            out += Order.Pressed(on, i)
        } else {
            takeOver(on, t)
            make(t.place?.copy(at = t.at + 1) ?: RawClick(t.at + 1, told.packageName, i, told.hold))
        }
        return true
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
        if (!t.fromEdge && isKept(trail[back].look, s, was)) {
            t.keeps = true
            return false
        }
        open = null
        val pages = (trail.lastIndex - back).coerceAtMost(t.number)
        val steps = maker.steps.size
        // The way back to a page where a press was missed isn't part of the task.
        if (miss?.on?.let { it.like(here) >= KNOWN_PAGE } != true) repeat(pages) { key(s.at, Key.BACK) }
        if (!t.fromEdge && maker.steps.size > steps) t.before?.let { guessed = Guess(s.at, it, steps) }
        return true
    }

    /**
     * One page closed and the one below it shone through, until the next one was ready. So nobody went back: something was pressed on the
     * page that closed, and the app didn't tell.
     */
    private fun wasNoWayBack(s: Sign.Seen, now: Look, out: MutableList<Order>) {
        val g = guessed ?: return
        if (s.at - g.at > SHINES_THROUGH || open != null) {
            guessed = null
            return
        }
        val here = page(now)
        val from = look?.let(::page)
        if (now.screen.packageName != g.on.screen.packageName || from == null || from.isPartOf(here) || trail.any { it.like(here) >= KNOWN_PAGE }) return
        guessed = null
        while (maker.steps.size > g.steps) maker.undo()
        missed(g.on)
        out += Order.Missed
    }

    /**
     * The page he typed on is closed, and his words stand on the page before it now. Going back does that nowhere, "Save" does. Without
     * asking, a run would go back and lose the note.
     */
    private fun isKept(old: Look, s: Sign.Seen, was: Page): Boolean =
        written.isNotBlank() && writtenOn?.let { it.like(was) >= SAME_PAGE } == true && SentText.wentOut(old, Look(s.screen), written)

    /** A press the app didn't tell about. Which one was it? */
    private fun lost(t: Touch, before: Look, now: Look, same: Boolean, out: MutableList<Order>) {
        val pkg = before.screen.packageName
        val told = pkg in tells && !(now.screen.packageName == pkg && pkg in hidden)
        val gone = Suspects.gone(before, now, scrolled = t.emptied != null || t.scrolled)
        val counted = if (told || t.looked) null else Suspects.counted(before, now, t.number)
        val which = (if (told && !t.isPress) gone else (gone + Suspects.changed(before, now)).distinct())
            .ifEmpty { counted?.first.orEmpty() }
        val sent = t.emptied?.let { SentText.wentOut(before, now, it) } == true
        if (told && t.looked && !sent) {
            // What is gone because of the press is gone at once.
            silent = t
            open = null
            return
        }
        // The finger only swiped, and meanwhile the page got its rows. If it was a press after all, the app may still say so.
        if (now.screen.packageName == pkg && !t.isPress && !sent && pkg !in hidden && t.at - cameAt < STILL_LOADING + 4 * lag &&
            Suspects.isFilled(before, now, which)
        ) {
            silent = t
            open = null
            return
        }
        t.looked = true
        if (which.isEmpty()) {
            // Everything that could be pressed is still there, and this app would have told. It changed by itself.
            if (told || same && !isAnswer(before, now)) return
        }
        open = null
        val sender = which.singleOrNull { Danger.sends(before, it) }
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

            // Whoever is asked must find the right answer. On a page that was only read in part it may be missing.
            // One answer can't stand for three presses.
            (counted?.second ?: 1) == 1 && !onlyOne && !before.screen.cut && !now.screen.cut && which.size in 1..MOST_SUSPECTS && names.none { it.isBlank() } &&
                names.distinct().size == names.size -> {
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

    /**
     * The text went out, the button that sends still stands there, and the app doesn't tell its presses, or not this time. It could have been the Enter key,
     * too. But that sends in few apps, and the button does it in all of them. So Enter is only for fingers that were on the keyboard.
     */
    private fun isSentWithButton(t: Touch, before: Look, now: Look, out: MutableList<Order>): Boolean {
        val pkg = before.screen.packageName
        val text = t.emptied ?: return false
        if (onlyOne || t.onKeys || pkg in tells && pkg !in hidden && !t.isEmptiedInSilence || !SentText.wentOut(before, now, text)) return false
        val nodes = before.screen.nodes
        val field = SentText.typed(before).singleOrNull { it.text == text }?.field?.box ?: return false
        val senders = nodes.indices.filter { i ->
            val n = nodes[i]
            n.clickable && n.enabled && !n.editable && before.visible(i) && before.pressable(i) == i && Danger.sends(before, i) &&
                n.box.centerY in field.top - field.height..field.bottom + field.height
        }
        if (senders.isEmpty()) return false
        open = null
        takeOver(before, t)
        if (senders.size == 1) {
            make(RawClick(t.at + 1, pkg, senders[0]))
        } else {
            val q = Order.Which(before, senders.take(MOST_SUSPECTS))
            if (waiting.isEmpty()) out += q
            waiting.addLast(Waiting.Ask(t.at + 1, q))
        }
        return true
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
        // Nobody writes a note on the way back.
        if (maker.steps.drop(m.steps).any { it.once || it.kind == StepKind.TYPE || it.kind == StepKind.ENTER || it.kind == StepKind.YOUR_TURN }) {
            miss = null
            return
        }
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

    /** A magnifying glass made room for the field behind it. It is hidden before Android could tell that it was pressed. */
    private fun doorOfField(before: Look, now: Look): Int? {
        fun fields(l: Look) = l.screen.nodes.indices.filter { l.visible(it) && l.screen.nodes[it].editable }.map { l.screen.nodes[it] }
        val known = fields(before)
        if (fields(now).none { f -> known.none { it.viewId == f.viewId && it.hint == f.hint || it.box == f.box } }) return null
        return Suspects.gone(before, now, scrolled = false).singleOrNull { !before.screen.nodes[it].editable }
    }

    private fun hasField(l: Look): Boolean =
        l.screen.nodes.indices.any { l.visible(it) && (l.screen.nodes[it].editable || l.screen.nodes[it].role == Role.FIELD) }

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

    private fun page(l: Look): Page = Page(l.screen.packageName, l.print(hash), l)

    private fun remember(l: Look, at: Long) {
        val p = page(l)
        if (p.packageName in context.launchers) {
            trail.clear()
            return
        }
        val last = trail.lastOrNull()
        if (last == null || last.like(p) < SAME_PAGE) cameAt = at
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

    /**
     * The menu of a game may be made of real buttons that tell their presses, but its board is only a drawing and tells nothing. An app
     * that is loading looks the same, so the page has to stay like that for a moment.
     */
    private fun isDrawn(s: Sign.Seen, now: Look): Boolean {
        val drawn = (now.isBlank || now.hasBoard) && !s.screen.cut
        if (!drawn) {
            drawnSince = NEVER
        } else if (drawnSince == NEVER) {
            drawnSince = s.at
        }
        return drawn && s.at - drawnSince >= STAYS_DRAWN
    }

    /** The page may be a drawing, and nobody tells when it is time to be sure. Look again soon. */
    val wantsLook: Boolean get() = way == Way.BOTH && !glass && drawnSince != NEVER || mayBeCarried

    /** Read from another thread than the steps are made on. */
    @Volatile
    private var mayBeCarried = false

    /**
     * A dialog can be as wide as the screen. Then only the room above it shows that it is one. An app in the upper half of a divided screen
     * begins at the top, and below it there is another app.
     */
    private fun isLow(l: Look): Boolean {
        val s = l.screen
        val w = s.windows.filter { it.kind == WindowKind.APP }.singleOrNull()?.box ?: return false
        return w.top * 100 > s.height * LOW && w.height * 100 <= s.height * (100 - LOW)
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
            Way.BOTH -> secret || pkg in unplaced || now.hasDialog || isLow(now) || now.isBlank && pkg !in tells || place && isDrawn(s, now)
        }
        if (wanted && way == Way.BOTH && secret && pkg !in hiding && said.add(pkg)) out += Order.Hides(pkg)
        // A page that is still being built says nothing about what it will hide. And between two pages of an app there is nothing for a
        // moment but the bars of the system. Until the glass would be back, the next press is lost.
        // Over the notifications the glass would only be in the way: it lies above them, and knows nothing of what is there.
        val isPanel = Panels.isOne(s.screen, SYSTEM_UI)
        if (isPanel && !underPanel && !onlyOne) out += Order.Panel
        underPanel = isPanel
        if (wanted == glass || glass && !isPanel && (place && s.screen.nodes.size < FEW || pkg == SYSTEM_UI && s.screen.nodes.isEmpty())) return
        glass = wanted
        covered = false
        out += Order.Glass(wanted)
    }

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        const val NEVER = Long.MIN_VALUE / 2

        /** Steps that a finger can do. */
        val pressed = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.SET_SWITCH, StepKind.PICK_IN_LIST, StepKind.PICK_DATE)

        /** So often in a row a page may be cut off before we take what there is. */
        const val MOST_CUTS = 4
        const val LOOK_AGAIN = 500L

        /** No finger is faster than this. */
        const val STILL_DOWN = 60L

        /** An app says that something was pressed before the page changes. So long we wait for it. */
        const val WAIT_FOR_EVENT = 350L

        /** A page that changes later than this has its own reasons. */
        const val LATE = 3_000L

        /** So long the page below may be seen between two others. */
        const val SHINES_THROUGH = 3_000L

        /** So long a row may take to slide away after a swipe. */
        const val SLIDES_AWAY = 2_000L

        /** So many pages are remembered to know whether a finger only led back to one of them. */
        const val MOST_PAGES = 60
        const val SAME_PAGE = 0.5
        const val KNOWN_PAGE = 0.7
        const val MAX_TRAIL = 20
        const val FEW = 3

        /** A page that says nothing for so long isn't loading any more. */
        const val STAYS_DRAWN = 600L

        /** A page that came up a moment ago may still get its rows. */
        const val STILL_LOADING = 8_000L

        /** So much of the screen stays free above a dialog, in percent. The bar at the top takes less. */
        const val LOW = 10

        /** So many names fit into one question. */
        const val MOST_SUSPECTS = 4

        /** An app that makes us ask this often gets the glass. */
        const val MANY_QUESTIONS = 2

        /** Whoever does more than this after a missed press doesn't want to go back. */
        const val LONGEST_WAY_BACK = 3
    }
}
