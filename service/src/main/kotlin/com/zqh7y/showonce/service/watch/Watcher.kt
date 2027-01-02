package com.zqh7y.showonce.service.watch

import android.os.Build
import android.view.Gravity
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.zqh7y.showonce.brain.Ways
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.brain.watch.InOrder
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Dot
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.service.Body
import com.zqh7y.showonce.service.Events
import com.zqh7y.showonce.service.Took
import com.zqh7y.showonce.service.over.DotPlace
import com.zqh7y.showonce.service.press.Reason
import com.zqh7y.showonce.service.press.Target
import com.zqh7y.showonce.service.read.Snapshot
import kotlin.math.abs

/**
 * Tells [WatchMind] what happens on the phone and does what it orders. No thinking here. Everything except the touches
 * themselves happens on the worker thread.
 */
internal class Watcher(private val body: Body, private val mind: WatchMind, private val tell: (Order) -> Unit) {
    private val clock = body.clock

    /** The last look that the mind took. What the app says about its buttons is about this one. */
    @Volatile
    private var snapshot: Snapshot? = null

    /** How much later than it happened we hear of something. A few milliseconds, or a second on a very slow phone. */
    private var lag = 0L

    /** How long reading the last page took. A phone that is slow at one thing is slow at the other. */
    private var reading = 0L

    /** What was heard but not told yet. */
    private val heard = InOrder<() -> Unit>()

    /** Pages that were read and wait for what was said before them. */
    private val pages = ArrayDeque<() -> Unit>()

    /** Something on the page changed since it was read. */
    private var dirty = true
    private var firstChange = 0L

    /** Since then the page looks different from what the mind knows. */
    private var changedAt = NEVER
    private var downAt = NEVER

    /** The last page that opened. */
    private var openedAt = -SLIDES

    /** Just after a touch the page is not read, so that what was there before the press isn't lost. */
    private var holdUntil = 0L
    private var ended = false

    private val sensor = Sensor(body.words.context, ready = { body.worker.now { hears = true } }) { time, finger ->
        downOutside(clock.ofEvent(time), finger)
    }

    /** From now on no finger gets lost. */
    private var hears = false
        set(value) {
            field = value
            tellReady()
        }

    /** The glass was ordered, and it is really there. */
    private var ordered = false
    private var covered = false
        set(value) {
            field = value
            tellReady()
        }

    /** The page the first press will be on is known. */
    private var sees = false
        set(value) {
            field = value
            tellReady()
        }
    private var ready: (() -> Unit)? = null
    private var glass: Glass? = null
    private var keyboardTop: Int? = null

    /** Since then the dot waits for a moment to go out of the way. */
    private var waitsSince = NEVER

    /** What was pressed by name the last time, and when. */
    private var lastNamed: Box? = null
    private var namedAt = Long.MIN_VALUE / 2

    /** The page on which that was, and since when an app changed something the last time. */
    private var namedOn: Screen? = null

    @Volatile
    private var lastChange = Long.MIN_VALUE / 2

    /** Apps that say "done" to a press by name and do nothing. There a finger has to do it. */
    private val deaf = HashSet<String>()

    /** Only for the one who looks for a mistake: what was passed on or told, and whether something came of it. */
    private var clickAt = NEVER
    private var isLost = false
    private var never = 0

    @Volatile
    private var passing = false

    /** Nobody knows yet what the touch is that is passed on, so what the app says about it counts. */
    @Volatile
    private var untold = false

    /** Our own finger, the last time a touch was passed on. */
    private class OwnFinger(val x: Float, val y: Float, val from: Long) {
        @Volatile
        var until = Long.MAX_VALUE
    }

    @Volatile
    private var ownFinger: OwnFinger? = null

    /** The glass got our own finger instead of the app below. */
    @Volatile
    private var cameBack = false
    private var returned = 0

    @Volatile
    var lastTouch = clock.running()
        private set

    /** [ready] comes once, on the worker. A press before that can be missed, so the user has to wait for it. */
    fun start(ready: () -> Unit) {
        this.ready = ready
        body.listen(Events.ALL)
        body.main.post {
            val p = body.overlays.window(1, 1, LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or LayoutParams.FLAG_NOT_TOUCH_MODAL)
            p.gravity = Gravity.TOP or Gravity.START
            if (!ended) {
                body.press.listens(this)
                body.overlays.add(sensor, p)
            }
        }
        body.worker.now(::look)
    }

    private fun tellReady() {
        if (!hears || !sees || ordered && !covered || ended) return
        ready?.invoke()
        ready = null
    }

    /**
     * Comes on the worker.
     * @param why the user may be done before the page has answered, and then one more look tells what he pressed last. After something
     * broke nobody is told anything any more: that would only break it again. Null when it is only paused.
     */
    fun end(why: ShowEnd? = null) {
        if (ended) return
        try {
            if (why != ShowEnd.BROKEN) tellAll()
            if (why == ShowEnd.DONE && mind.isWaiting) body.eyes.look()?.let { seen(it, hides(it)) }
        } finally {
            ended = true
            body.worker.forget(LOOK)
            body.worker.forget(TELL)
            body.worker.forget(DOT)
            body.main.post {
                body.overlays.remove(sensor)
                glass?.let(body.overlays::remove)
                glass = null
            }
        }
    }

    internal fun give(s: Sign) {
        if (ended) return
        body.listener?.invoke(s)
        mind.on(s).forEach(::order)
    }

    private fun order(o: Order) {
        body.listener?.invoke(o)
        when (o) {
            is Order.Glass -> {
                ordered = o.on
                covered = false
                body.main.post { glass(o.on) }
            }

            is Order.Again -> plan(o.millis)

            Order.Missed -> {
                body.note(
                    when {
                        ordered -> "missed: the page under the glass wasn't known"
                        clickAt == NEVER || downAt != NEVER && clickAt < downAt -> "missed: the app never said what was pressed"
                        isLost -> "missed: the app said what was pressed, but it isn't on the page we know"
                        else -> "missed: the page we know is too old, or cut off"
                    },
                )
                tell(o)
            }

            else -> tell(o)
        }
    }

    // ---- First things first ------------------------------------------------------------------------------------------

    /** Tells it a moment later, so that something older that is still on its way can come first. */
    private fun tellInOrder(at: Long, what: () -> Unit) {
        heard.add(at, what)
        tellOld()
    }

    private fun tellOld() {
        val wait = maxOf(lag, reading).coerceIn(SHORTEST_WAIT, LONGEST_LAG)
        while (!ended) (heard.next(clock.running() - wait) ?: break)()
        heard.oldest?.let { body.worker.later((it + wait - clock.running()).coerceAtLeast(1), TELL, ::tellOld) }
    }

    /**
     * Android tells everything on the main thread. When that one is busy for some seconds, the press that opened a page would
     * be heard after the page was read, and then nobody knows any more what the finger was on. So a page waits until the
     * main thread is through with everything older.
     */
    private fun tellPage(tell: () -> Unit) {
        pages += tell
        body.main.post { body.worker.now { if (pages.remove(tell)) tell() } }
    }

    /** When the glass caught a finger, nothing else can still be on its way: the app below doesn't know of it yet. */
    private fun tellAll() {
        while (!ended) (pages.removeFirstOrNull() ?: break)()
        while (!ended) (heard.next() ?: break)()
    }

    private fun late(at: Long) {
        lag = maxOf((clock.running() - at).coerceIn(0, LONGEST_LAG), lag * 4 / 5)
    }

    // ---- What Android tells -----------------------------------------------------------------------------------------

    /** Comes on the main thread. The event is only valid during this call, so a copy goes to the worker. */
    fun event(e: AccessibilityEvent) {
        @Suppress("DEPRECATION")
        val copy = AccessibilityEvent.obtain(e)
        val at = clock.ofEvent(e.eventTime)
        val ours = passing && !untold
        val from = e.packageName
        if (e.eventType in changes && from != null && from != body.words.context.packageName && from != SYSTEM_UI) lastChange = clock.running()
        body.worker.now {
            late(at)
            if (!ended) hear(copy, at, ours)
        }
    }

    /** @param ours the glass was passing a touch on, which was told already. */
    private fun hear(e: AccessibilityEvent, at: Long, ours: Boolean) {
        val pkg = e.packageName?.toString() ?: return
        if (pkg == body.words.context.packageName) return
        when (e.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED, AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> {
                // At once, because a moment later the button may be gone.
                val source = e.source
                if (!ours) tellInOrder(at) { click(e, source, pkg, at) }
                dirty = true
                holdUntil = 0
                plan(AFTER_CLICK)
            }

            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                val source = e.source
                tellInOrder(at) {
                    val node = source?.let { snapshot?.find(it) }
                    give(Sign.Typed(at, pkg, node, if (e.isPassword) null else e.text.joinToString(""), e.isPassword))
                }
                changed(at)
            }

            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                // A list also calls it scrolling when it only has new rows.
                val moved = Build.VERSION.SDK_INT < Build.VERSION_CODES.P || e.scrollDeltaX != 0 || e.scrollDeltaY != 0
                tellInOrder(at) { give(Sign.Scrolled(at, moved)) }
                changed(at, if (moved) AFTER_SCROLL else QUIET)
            }

            else -> {
                if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    body.main.post { body.overlays.newPage() }
                    openedAt = at
                    tellInOrder(at) { give(Sign.Opened(at, pkg)) }
                }
                changed(at)
            }
        }
    }

    private fun click(e: AccessibilityEvent, source: AccessibilityNodeInfo?, pkg: String, at: Long) {
        if (pkg == SYSTEM_UI) {
            systemKey(source?.viewIdResourceName)?.let { give(Sign.SystemKey(at, it)) }
        } else if (!isKeyboard(pkg)) {
            // What the press itself changed comes later than any finger can be.
            val changed = changedAt != NEVER && changedAt < downAt + STILL_DOWN
            val node = snapshot?.pressed(e, source, changed)
            clickAt = at
            isLost = node == null
            val hold = e.eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED
            // An app does its own work first. Then "Send" says "Sent" before we hear of the press, and the next look has to tell.
            val same = source?.let { snapshot?.same(it) }?.takeIf { it != node }
            val isSecret = e.isPassword || same?.let { i -> snapshot?.screen?.nodes?.get(i)?.let { it.password || it.editable } } == true
            if (isSecret || same == null && (node != null || source?.isEditable == true || source?.isPassword == true)) {
                give(Sign.Clicked(at, pkg, node, hold))
            } else {
                val said = e.text.mapNotNull { it?.toString() }.filter { it.isNotBlank() }
                give(Sign.Clicked(at, pkg, node, hold, same, said, e.contentDescription?.toString()))
            }
        }
    }

    private fun systemKey(id: String?): Key? = when (id?.substringAfterLast('/')) {
        "back" -> Key.BACK
        "home", "home_button" -> Key.HOME
        else -> null
    }

    private fun isKeyboard(pkg: String): Boolean = snapshot?.screen?.keyboard != null && pkg != snapshot?.screen?.packageName && pkg !in windowsOfApps()

    private fun windowsOfApps(): List<String?> = snapshot?.screen?.windows?.filter {
        it.kind == WindowKind.APP || it.kind == WindowKind.OTHER
    }?.map { it.packageName }.orEmpty()

    // ---- Looking ----------------------------------------------------------------------------------------------------

    private fun changed(at: Long, quiet: Long = QUIET) {
        dirty = true
        if (changedAt == NEVER && at > (snapshot?.at ?: 0)) changedAt = at
        if (firstChange == 0L) firstChange = at
        // As soon as the page is quiet, but not later than this.
        // A big page that never stands still would otherwise be read all the time, and a finger would wait for the end of it.
        // Just after a press everything that comes is news.
        val isCalm = at > maxOf(lastTouch, openedAt) + CALM
        val most = if (isCalm) maxOf(MOST, reading * REST).coerceAtMost(LONGEST_REST) else MOST
        val wait = minOf(quiet, (firstChange + most - at).coerceAtLeast(0))
        plan(maxOf(wait, holdUntil - clock.running()))
    }

    private fun plan(millis: Long) = body.worker.later(millis.coerceAtLeast(0), LOOK, ::look)

    private fun look() {
        if (ended) return
        never = if (firstChange != 0L && clock.running() - firstChange >= MOST) never + 1 else 0
        if (never == NEVER_QUIET) body.note("the page is never quiet")
        firstChange = 0
        dirty = false
        val s = body.eyes.look()
        if (s == null) {
            dirty = true
            plan(AGAIN)
            return
        }
        // An app that is still busy tells the rest only when somebody asks again.
        if (s.late) {
            dirty = true
            plan(BUSY)
        }
        reading = s.until - s.at
        val pkg = s.screen.packageName
        val top = s.screen.keyboard?.box?.takeIf { it.height > MIN_KEYBOARD }?.top
        val wanted = DotPlace.wanted(s.screen)
        body.main.post {
            body.overlays.below(wanted, top)
            glass?.let(::fit)
        }
        makeWay()
        if (top != keyboardTop) {
            keyboardTop = top
            // It may still be sliding, and Android doesn't always tell where it stops.
            if (!dirty) plan(SLIDES)
            body.main.post {
                glass?.let(::fit)
                tellFitted(MOST_FITS)
            }
        }
        val hides = hides(s)
        tellPage { tellInOrder(s.until) { seen(s, hides) } }
    }

    private fun hides(s: Snapshot): Boolean = s.screen.packageName.let { pkg ->
        s.hides || pkg !in body.phone.launchers && pkg != body.words.context.packageName && body.kinds.hides(pkg)
    }

    /** The dot goes out of the way when the page is quiet and no finger is on the screen, or on its way to it. */
    private fun makeWay() {
        if (waitsSince == NEVER) waitsSince = clock.running()
        body.worker.later(QUIET, DOT) {
            val now = clock.running()
            // A page that is never quiet doesn't have to be waited for.
            if (now < lastTouch + HOLD || dirty && now < waitsSince + BUSY) {
                makeWay()
            } else {
                waitsSince = NEVER
                val top = keyboardTop
                body.main.post { if (glass?.isTouched != true) body.overlays.keepAbove(top) }
            }
        }
    }

    private fun seen(s: Snapshot, hides: Boolean) {
        val sign = Sign.Seen(s.at, s.screen, hides, lag, s.until, changedAt.takeIf { it <= s.at })
        body.listener?.invoke(sign)
        val orders = mind.on(sign)
        val counts = orders.none { it is Order.Again }
        if (counts) {
            snapshot = s
            if (changedAt <= s.at) changedAt = NEVER
        }
        orders.forEach(::order)
        if (counts) body.listener?.invoke(Took(s.at))
        // An app that is just opening may not be in Android's list yet, and nothing tells when it is.
        // The same when nothing stands on it: then only the system is there so far, or a frame that is still empty. Some browsers
        // fill it and tell nobody.
        if (!dirty && (!sees || isBare(s) || mind.wantsLook)) {
            plan(BUSY)
        } else if (!dirty && s.at < openedAt + SLIDES) {
            // It still slides in, its buttons aren't in their places yet, and nobody tells when they are.
            plan(SLIDES)
        }
        sees = true
    }

    private fun isBare(s: Snapshot): Boolean = s.screen.nodes.none { !it.text.isNullOrBlank() || !it.description.isNullOrBlank() }

    // ---- Fingers ----------------------------------------------------------------------------------------------------

    /** A touch on the app, the keyboard or a system bar. Comes on the main thread. */
    private fun downOutside(at: Long, finger: Boolean) {
        if (body.press.isOwnTouch(at, finger, by = this)) return
        lastTouch = at
        body.overlays.newPage()
        body.worker.now {
            if (ended) return@now
            late(at)
            holdUntil = at + HOLD
            tellInOrder(at) {
                downAt = at
                give(Sign.Down(at))
            }
            // The finger is still down, so this is what the page looks like before the press.
            if (dirty && clock.running() - at < STILL_DOWN) look()
            plan(HOLD)
        }
    }

    /** Comes on the main thread, with the whole touch. */
    private fun onGlass(t: Touch) {
        if (isOurs(t)) {
            // The app below never got it.
            if (passing) cameBack = true else body.worker.now { if (!ended && ++returned < MOST_TRIES) byFinger(t) }
            return
        }
        lastTouch = clock.running()
        body.overlays.newPage()
        body.worker.now {
            if (ended) return@now
            returned = 0
            // What was bare a second ago may be full by now, and he pressed something he sees.
            val known = !dirty && snapshot?.let(::isBare) != true || lookNow(if (t.kind.isPress) UNTIL_READ else UNTIL_SCROLL)
            tellAll()
            val touch = RawTouch(t.downAt, t.kind, t.x.toInt(), t.y.toInt(), t.toX.toInt(), t.toY.toInt(), t.millis, t.stood, between(t))
            when {
                known && isRepeated(t) && helpedNow(t, touch) -> Unit

                known || stillKnows(t) -> {
                    give(Sign.OnGlass(t.downAt, touch))
                    passOn(t)
                }

                // The app gets it only now, and has to tell itself what it was.
                t.kind == TouchKind.TAP -> {
                    downAt = clock.running()
                    give(Sign.Down(downAt, caught = touch))
                    untold = true
                    byFinger(t)
                    untold = false
                }

                else -> {
                    if (t.kind == TouchKind.HOLD) order(Order.Missed)
                    passOn(t)
                }
            }
            dirty = true
            plan(AFTER_CLICK)
        }
    }

    /** Where a finger that moved came by. */
    private fun between(t: Touch): List<Dot> =
        if (t.kind != TouchKind.MOVE) emptyList() else t.tracks.single().points.drop(1).dropLast(1).map { (x, y) -> Dot(x.toInt(), y.toInt()) }

    private fun draws(x: Float, y: Float): Boolean = snapshot?.screen?.let { !it.hidden && Ways.isOnDrawing(it, x.toInt(), y.toInt()) } == true

    /**
     * Reads the page a finger on the glass is on. The app hasn't got the touch yet, so it may take a moment. False when
     * the app doesn't answer: then nobody knows what the finger is on, and the page before it would be a wrong guess.
     */
    private fun lookNow(most: Long): Boolean {
        val end = clock.running() + most
        while (true) {
            look()
            if (!dirty) return true
            if (clock.running() > end) return false
            pause(UNTIL_CLEAR)
        }
    }

    /** A page that never stands still, or an app that is always busy: the button under the finger can be the same all the time. */
    private fun stillKnows(t: Touch): Boolean {
        val newest = body.eyes.last?.takeIf { t.kind == TouchKind.TAP && it.at >= t.downAt && !it.screen.hidden } ?: return false
        return mind.stillKnows(t.x.toInt(), t.y.toInt(), newest.screen)
    }

    /**
     * A film, a picture, a whole post: two quick presses on it mean something else than one. A button does its work twice then, and a game
     * can't wait. So only here a press waits a moment for the next one.
     */
    private fun mayBeTwo(x: Float, y: Float): Boolean {
        val s = snapshot?.screen ?: return false
        if (s.hidden || body.kinds.isGame(s.packageName)) return false
        val small = s.nodes.indices.filter { i ->
            val n = s.nodes[i]
            n.visible && (n.clickable || n.checkable || n.editable) && n.box.contains(x.toInt(), y.toInt())
        }
        return small.none {
            s.nodes[it].let { n -> n.editable || n.checkable || n.box.height * BIG < s.height || n.role == Role.SLIDER || n.role == Role.PICKER }
        }
    }

    private fun isOurs(t: Touch): Boolean {
        t.finger?.let { return !it }
        val own = ownFinger ?: return false
        return t.downAt in own.from..own.until && abs(t.x - own.x) < 2 && abs(t.y - own.y) < 2
    }

    private fun taken() {
        if (passing) return
        val at = clock.running()
        lastTouch = at
        body.worker.now {
            if (ended) return@now
            tellInOrder(at) { give(Sign.Taken(at)) }
            dirty = true
            plan(AFTER_EDGE)
        }
    }

    private fun passOn(t: Touch) {
        val from = clock.running()
        if (t.kind != TouchKind.TAP || !byName(t)) byFinger(t)
        tellAnswer(from, t.downAt)
    }

    /** Whether the app did anything at all after that. */
    private fun tellAnswer(at: Long, downAt: Long) {
        if (body.listener == null) return
        body.worker.later(UNTIL_ANSWERED, ANSWER) {
            val how = if (lastChange >= at) "the app answered" else "nothing changed after it"
            body.note("passed on ${at - downAt} ms after the finger, $how")
        }
    }

    /** The same button once more on the very same page, and the app said nothing since: the first press by name never arrived. */
    private fun isRepeated(t: Touch): Boolean {
        val s = snapshot?.screen ?: return false
        if (t.kind != TouchKind.TAP || t.downAt - namedAt !in TWO_PRESSES..SOON || lastChange > namedAt || s != namedOn) return false
        val i = mind.page?.takeIf { it.isOf(s) }?.pressedAt(t.x.toInt(), t.y.toInt()) ?: return false
        return s.nodes[i].box == lastNamed
    }

    /**
     * Presses it with a finger and looks whether that did it. Then both presses are one, and the first of them was told already. An app
     * whose buttons simply show nothing got two presses.
     */
    private fun helpedNow(t: Touch, touch: RawTouch): Boolean {
        val s = snapshot ?: return false
        val from = clock.running()
        byFinger(t, isSecret = true)
        var waited = 0L
        while (lastChange < from && waited < UNTIL_HELPED) {
            pause(UNTIL_CLEAR)
            waited += UNTIL_CLEAR
        }
        val isDeaf = lastChange >= from || body.eyes.look()?.let { it.screen != s.screen } == true
        body.note("pressed again by finger: " + if (isDeaf) "the app doesn't hear presses by name" else "still nothing")
        lastNamed = null
        if (isDeaf) deaf += s.screen.packageName else give(Sign.OnGlass(t.downAt, touch))
        return true
    }

    /**
     * Presses the button itself, the same way a run does it later. That is quicker than a finger, and the glass stays
     * where it is, so that the next finger isn't lost. Only for things that are nothing but buttons.
     */
    private fun byName(t: Touch): Boolean {
        val s = snapshot ?: return false
        val l = mind.page?.takeIf { it.isOf(s.screen) } ?: return false
        val i = l.pressedAt(t.x.toInt(), t.y.toInt()) ?: return false
        val n = s.screen.nodes[i]
        if (!n.clickable || !n.enabled || n.editable || n.role in needFinger || s.screen.packageName in deaf) return false
        // Pressed again so soon? Then it didn't help the first time.
        val again = lastNamed == n.box && clock.running() - namedAt < SOON
        lastNamed = if (again) null else n.box
        namedAt = clock.running()
        namedOn = s.screen
        if (again) return false
        passing = true
        val how = body.press.press(Target.Thing(s, l, i), Reason.PASSED_ON)
        passing = false
        if (how != Outcome.DONE) body.note("pressed by name: $how ${body.press.why.orEmpty()}")
        // Without an answer in time the app may still do it. The finger mustn't press it a second time.
        return how == Outcome.DONE || how == Outcome.UNSURE
    }

    /**
     * Takes the glass away for a moment and repeats the touch at the same place.
     * @param isSecret nobody is told, because it isn't clear yet what this press was
     */
    private fun byFinger(t: Touch, isSecret: Boolean = false) {
        passing = true
        val from = clock.running()
        if (!isSecret) tellInOrder(from) { give(Sign.Covered(from, on = false)) }
        body.worker.onMain { touchable(false) }
        var tries = 0
        do {
            cameBack = false
            // Android needs a few frames until it knows that the glass takes no touches.
            pause(if (tries == 0) UNTIL_CLEAR else UNTIL_CLEAR * 2)
            val own = OwnFinger(t.x, t.y, clock.running()).also { ownFinger = it }
            val how = body.press.press(Target.Fingers(t.tracks), Reason.PASSED_ON)
            if (how != Outcome.DONE) body.note("passed on by finger: $how")
            own.until = clock.running()
            // After this the main thread has seen whatever landed on the glass.
            body.worker.onMain {}
            if (cameBack) body.note("the finger came back from the glass")
        } while (cameBack && ++tries < MOST_TRIES)
        body.worker.onMain { touchable(true) }
        passing = false
        val until = clock.running()
        if (!isSecret) tellInOrder(until) { give(Sign.Covered(until)) }
    }

    private fun pause(millis: Long) {
        try {
            Thread.sleep(millis)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    // ---- The glass --------------------------------------------------------------------------------------------------

    private fun glass(on: Boolean) {
        if (ended || on == (glass != null)) return
        if (!on) {
            val old = glass ?: return
            glass = null
            old.whenFree { body.overlays.remove(old) }
            return
        }
        val g = Glass(body.words.context, clock, ::onScreen, ::onGlass, ::taken, ::mayBeTwo, ::draws)
        val byHand = body.overlays.appArea() != null
        val p = body.overlays.window(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, LayoutParams.FLAG_NOT_TOUCH_MODAL, whole = byHand)
        p.gravity = Gravity.TOP or Gravity.START
        if (body.overlays.addBelow(g, p)) {
            glass = g
            g.turned = { if (glass === g) fit(g) }
            fit(g)
        }
    }

    private fun onScreen() {
        // Only now it is known where it begins.
        glass?.let(::fit)
        body.worker.now {
            if (!ordered) return@now
            val at = clock.running()
            tellInOrder(at) { give(Sign.Covered(at)) }
            covered = true
        }
    }

    /**
     * Ends where the keyboard begins, for a gap above it would be just where "Send" is. The bars of the system stay free, so
     * that he can pull down his messages and go home as always. Up to Android 11 it is kept off them, on 13 it lay on top.
     */
    private fun fit(g: Glass) {
        val app = body.overlays.appArea()
        if (app != null) {
            val end = maxOf(app.top + 1, minOf(app.bottom, keyboardTop ?: app.bottom))
            body.overlays.fit(g, Box(app.left, app.top, app.right, end))
            return
        }
        val height = keyboardTop?.let { top -> (top - g.begins()).coerceAtLeast(1) } ?: LayoutParams.MATCH_PARENT
        if (g.layoutParams?.height != height) body.overlays.change(g) { it.height = height }
    }

    private fun Glass.begins(): Int = if (isLaidOut) IntArray(2).also(::getLocationOnScreen)[1] else body.overlays.area().top

    /** From now on a finger beside the glass was on the keyboard. That has to be true, so the glass is asked. */
    private fun tellFitted(tries: Int) {
        body.worker.later(UNTIL_CLEAR, FITTED) {
            var fits = false
            body.worker.onMain { fits = glass?.let { g -> keyboardTop?.let { it == g.begins() + g.height } ?: true } == true }
            val at = clock.running()
            when {
                !covered || passing -> Unit
                fits -> tellInOrder(at) { give(Sign.Covered(at)) }
                tries > 0 -> tellFitted(tries - 1)
            }
        }
    }

    private fun touchable(on: Boolean) {
        glass?.let { g ->
            body.overlays.change(g) {
                it.flags = if (on) it.flags and LayoutParams.FLAG_NOT_TOUCHABLE.inv() else it.flags or LayoutParams.FLAG_NOT_TOUCHABLE
            }
        }
    }

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        const val LOOK = "look"
        const val FITTED = "fitted"
        const val TELL = "tell"
        const val DOT = "dot"
        const val ANSWER = "answer"
        const val QUIET = 120L

        /** For 200 ms after a page was scrolled, Android hands out every single thing on it on its own, and that takes many times as long. */
        const val AFTER_SCROLL = 220L
        const val MOST = 600L

        /** After reading it rests so many times as long, but never longer than this. */
        const val REST = 3
        const val LONGEST_REST = 2_000L
        const val CALM = 2_000L

        /** So often in a row it had to be read while it still changed. */
        const val NEVER_QUIET = 5
        const val HOLD = 400L
        const val STILL_DOWN = 60L
        const val AFTER_CLICK = 180L
        const val AFTER_EDGE = 450L
        const val UNTIL_CLEAR = 40L
        const val MOST_FITS = 25
        const val MOST_TRIES = 3
        const val MIN_KEYBOARD = 120
        const val AGAIN = 250L
        const val BUSY = 1_000L
        const val SLIDES = 400L

        /** So long a finger on the glass waits for a page that isn't there yet. */
        const val UNTIL_READ = 2_500L

        /** Whoever scrolls wants to see it move. What is under his finger matters less. */
        const val UNTIL_SCROLL = 600L

        /** An app shows that it was pressed within this time. */
        const val UNTIL_HELPED = 600L
        const val UNTIL_ANSWERED = 1_500L

        /** Faster than this nobody can know yet that the first press did nothing. */
        const val TWO_PRESSES = 500L
        const val NEVER = Long.MAX_VALUE
        const val SHORTEST_WAIT = 20L
        const val LONGEST_LAG = 1_500L

        /** Whoever presses the same button again within this time wasn't happy with the first press. */
        const val SOON = 3_000L

        /** A post with its picture is at least such a part of the page, and a button never is. */
        const val BIG = 6

        /** What an app says when something on its page became different. */
        val changes = setOf(
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
        )

        /** Where exactly the finger lands matters here. */
        val needFinger = setOf(Role.SLIDER, Role.PICKER, Role.WEB, Role.PAGER, Role.LIST, Role.GRID)
    }
}
