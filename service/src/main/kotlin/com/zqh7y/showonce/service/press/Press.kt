package com.zqh7y.showonce.service.press

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.view.accessibility.AccessibilityNodeInfo
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Ticks
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.read.idOf
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Who wants this press. */
enum class Reason {
    /** A step of a task the user started. */
    RUN,

    /** The user pressed it himself, and the glass passes it on. */
    PASSED_ON,

    /** The user pressed "Show something new": then the show begins on the home screen. */
    ASKED,
}

/**
 * One finger on its way. A finger that stands still has one point.
 * @property stands so long it rests on the first point before it goes, and the phone takes that for a long press
 * @property rests so long it stays on the last point before it goes up, so that nothing is thrown
 * @property turns does every point in between count? Of a finger on the glass they are only what Android told, and a throw stays a throw
 */
class Track(
    val points: List<Pair<Float, Float>>,
    val startsAfter: Long,
    val millis: Long,
    val stands: Long = 0,
    val rests: Long = 0,
    val turns: Boolean = false,
)

/** Everything that can be pressed. */
sealed interface Target {
    /** @param spot where in it, from 0 to 1. Null means anywhere. */
    class Thing(
        val at: Snapshot,
        val look: Look,
        val node: Int,
        val hold: Boolean = false,
        val byFinger: Boolean = false,
        val spot: Pair<Float, Float>? = null,
        val twice: Boolean = false,
    ) : Target

    class Field(val at: Snapshot, val look: Look, val node: Int, val text: String) : Target
    class EnterKey(val at: Snapshot, val look: Look, val node: Int) : Target
    class Scroller(val at: Snapshot, val look: Look, val node: Int, val forward: Boolean) : Target

    /** Just a place, in an app that has no buttons. */
    class Place(val look: Look, val x: Float, val y: Float, val twice: Boolean = false) : Target

    /** @param look the page it is on. Only what the user did himself is passed on without one. */
    class Fingers(val tracks: List<Track>, val look: Look? = null) : Target

    /**
     * Holds something and brings it somewhere else in one go.
     * @param onto what it is put down on, or null when only the place counts
     */
    class Carry(val at: Snapshot, val look: Look, val node: Int, val onto: Int?, val way: List<Pair<Float, Float>>, val stands: Long, val millis: Long) : Target
    data object Back : Target
    data object Home : Target
}

/**
 * The only place in the whole app that presses anything. Everything is checked here once more, in the last
 * moment: is the run still going, is it still the same button, does a rule forbid it. `verify` fails when there is a
 * second way.
 */
class Press(
    private val service: AccessibilityService,
    private val main: Handler,
    private val clock: Clock,
    /** Is the run still going? False from the moment the user presses Stop or puts a finger on the screen. */
    private val mayPress: () -> Boolean,
    /** Apps the user told us never to touch. */
    private val noTouch: () -> Set<String>,
    /** Moves our own bar out of the way of a finger. */
    private val makeRoom: (Box) -> Unit,
    /** Is the screen read aloud? Then a drawn finger only explores the page, and Android says all the same that it was done. */
    private val explores: () -> Boolean = { false },
) {
    /** How many things were pressed since the service started. */
    @Volatile
    var count = 0L
        private set

    /** Why the last press came to nothing: which part of the button was different. Never a word from the screen. */
    @Volatile
    var why: String? = null
        private set

    /** One press of ours, and everybody who has heard its touch already. The run and an open question both listen. */
    private class Own(@Volatile var until: Long, private val touches: Int) {
        private val heard = ConcurrentHashMap<Any, Int>()

        /** False when [by] has heard all of it before. Two quick presses are two touches. */
        fun isNews(by: Any): Boolean = (heard.merge(by, 1, Int::plus) ?: 1) <= touches

        fun isOver(by: Any) {
            heard[by] = touches
        }
    }

    /** The presses whose touch may still be on its way, oldest first. */
    private val own = CopyOnWriteArrayList<Own>()

    /**
     * Was this touch ours, and not the user's? Comes on the main thread. Everybody hears each touch once. What the same one hears after
     * that was the user.
     * @param finger true when it surely was a finger.
     * @param by who heard it.
     */
    fun isOwnTouch(at: Long, finger: Boolean, by: Any): Boolean = !finger && own.any { at <= it.until && it.isNews(by) }

    /** From now on [by] listens for touches. Android tells nobody about a press from before that. */
    fun listens(by: Any) = own.forEach { it.isOver(by) }

    /** From now on so many more [touches] are ours. */
    private fun expect(until: Long, touches: Int = 1): Own {
        val now = clock.running()
        // Before Android 12 a finger looks like a touch of ours. There only the last press counts, so that no finger gets lost.
        own.removeAll { it.until < now || !knowsFingers }
        return Own(until, touches).also(own::add)
    }

    /** Waits until it is done. Never call it on the main thread. */
    fun press(target: Target, reason: Reason): Outcome {
        why = null
        if (reason == Reason.RUN && (!mayPress() || isOffLimits(target))) return Outcome.CHANGED
        return when (target) {
            is Target.Thing -> thing(target, reason)
            is Target.Field -> field(target, reason)
            is Target.EnterKey -> enter(target, reason)
            is Target.Scroller -> scroll(target, reason)
            is Target.Place -> place(target, reason)
            is Target.Carry -> carry(target, reason)
            is Target.Fingers -> if (reason == Reason.RUN && !mayMove(target)) Outcome.CHANGED else fingers(target.tracks, reason)
            Target.Back -> global(AccessibilityService.GLOBAL_ACTION_BACK, reason)
            Target.Home -> global(AccessibilityService.GLOBAL_ACTION_HOME, reason)
        }
    }

    // ---- The last look ----------------------------------------------------------------------------------------------

    /** Banks, wallets, whatever the user told us never to touch, and pages that hide from us. */
    private fun isOffLimits(t: Target): Boolean {
        val look = when (t) {
            is Target.Thing -> t.look
            is Target.Field -> t.look
            is Target.EnterKey -> t.look
            is Target.Scroller -> t.look
            is Target.Place -> t.look
            is Target.Carry -> t.look
            is Target.Fingers -> t.look ?: return true
            Target.Back, Target.Home -> return false
        }
        return Guard.screen(look.screen, noTouch()) != null
    }

    /**
     * Android's own thing for this node, if it is still the one we looked at and no rule forbids it.
     * @param exactly a button that breathes is still the same one. But where a place inside it counts, nothing may have moved at all
     */
    private fun allowed(at: Snapshot, look: Look, node: Int, reason: Reason, enter: Boolean = false, exactly: Boolean = false): AccessibilityNodeInfo? {
        if (reason == Reason.RUN && Guard.press(look, node, enter) != null) return null.also { why = "rule" }
        val live = at.live(node) ?: return null.also { why = "gone" }
        val old = look.screen.nodes[node]
        val still = try {
            if (live.refresh()) isSame(live, old, exactly) && isStillCalledSo(at, look, node) else false.also { why = "gone" }
        } catch (_: RuntimeException) {
            false
        }
        if (!still) return null
        return if (reason == Reason.RUN && !mayPress()) null else live
    }

    /** A list puts other people into its rows while we look. The row itself stays the same then, and so does every "Call" in it. */
    private fun isStillCalledSo(at: Snapshot, look: Look, node: Int): Boolean = look.namedBy(node).all { k ->
        val live = at.live(k)
        val old = look.screen.nodes[k]
        live != null && live.refresh() && Ticks.isSame(live.text?.toString(), old.text) &&
            Ticks.isSame(live.contentDescription?.toString(), old.description)
    }.also { if (!it) why = "its name" }

    private fun isSame(live: AccessibilityNodeInfo, old: Node, exactly: Boolean): Boolean {
        why = difference(live, old, exactly)
        return why == null
    }

    private fun difference(live: AccessibilityNodeInfo, old: Node, exactly: Boolean): String? {
        val r = Rect().also(live::getBoundsInScreen)
        val moved = listOf(r.left - old.box.left, r.top - old.box.top, r.right - old.box.right, r.bottom - old.box.bottom)
        when {
            !Box(r.left, r.top, r.right, r.bottom).let { if (exactly) it == old.box else it.isAt(old.box) } -> return "moved $moved"
            !live.isVisibleToUser -> return "hidden"
            live.isEnabled != old.enabled -> return "enabled"
            idOf(live) != old.viewId -> return "id"
        }
        if (old.password || live.isPassword) return "password".takeIf { old.password != live.isPassword }
        // On a web page a button can say its hint in place of a text. The look has kept that apart, too.
        val text = live.text?.toString().takeUnless { live.isShowingHintText }
        return when {
            old.editable -> null
            !Ticks.isSame(text, old.text) -> "text"
            !Ticks.isSame(live.contentDescription?.toString(), old.description) -> "description"
            else -> null
        }
    }

    // ---- Pressing ---------------------------------------------------------------------------------------------------

    private fun thing(t: Target.Thing, reason: Reason): Outcome {
        // Our own things take a moment to leave the place. So they go first, and only then comes the last look.
        if (t.byFinger && reason == Reason.RUN) free(t.look, t.node, t.spot)?.let(::leave)
        val live = allowed(t.at, t.look, t.node, reason, exactly = t.spot != null) ?: return Outcome.CHANGED
        if (t.byFinger) {
            val (x, y) = free(t.look, t.node, t.spot) ?: return Outcome.REFUSED
            // "Slide to pay" pays at its end.
            if (t.spot != null && reason == Reason.RUN && Guard.finger(t.look, listOf(x to y)) != null) return Outcome.CHANGED
            return fingers(if (t.hold) listOf(Track(listOf(x to y), 0, HOLD_MILLIS)) else taps(x to y, t.twice), reason)
        }
        val action = if (t.hold) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK
        return act(live, action, null, reason)
    }

    private fun act(live: AccessibilityNodeInfo, action: Int, with: Bundle?, reason: Reason): Outcome {
        if (reason == Reason.RUN && !mayPress()) return Outcome.CHANGED
        count++
        val isPress = action == AccessibilityNodeInfo.ACTION_CLICK || action == AccessibilityNodeInfo.ACTION_LONG_CLICK
        // When a button is pressed without a finger, Android makes up one touch for everybody who listens for touches.
        val echo = if (isPress && makesEcho) expect(clock.running() + ECHO) else null
        val from = clock.running()
        val done = try {
            live.performAction(action, with)
        } catch (_: RuntimeException) {
            false
        }
        echo?.let(::waitForEcho)
        return when {
            done -> Outcome.DONE

            // Android waits five seconds for the app and then says "no". The app may still do it.
            clock.running() - from >= NO_ANSWER -> Outcome.UNSURE

            else -> Outcome.REFUSED
        }
    }

    /**
     * Before Android 12 a finger of the user looks like an echo. So there the echo is only waited for a moment, but as
     * long as the main thread is busy. From Android 12 on a finger is known as one, and a busy phone may take its time.
     */
    private fun waitForEcho(echo: Own) {
        if (!knowsFingers) main.postDelayed({ own.remove(echo) }, ECHO_BEHIND)
    }

    /** A place inside the button where nothing else lies on top. The middle, if possible. A slider takes only the one that is wanted. */
    private fun free(look: Look, node: Int, spot: Pair<Float, Float>?): Pair<Float, Float>? {
        val s = look.screen
        val box = s.nodes[node].box.intersect(look.area) ?: return null
        val window = look.windowBox(node)
        val seen = box.intersect(window) ?: return null
        val whole = if (spot == null) seen else s.nodes[node].box
        for ((fx, fy) in spot?.let(::listOf) ?: places) {
            val x = whole.left + (whole.width * fx).toInt()
            val y = whole.top + (whole.height * fy).toInt()
            if (!seen.contains(x, y)) continue
            val hit = look.at(x, y) ?: continue
            val covered = s.windows.any { w -> w.kind == com.zqh7y.showonce.model.WindowKind.KEYBOARD && w.box.contains(x, y) }
            if (!covered && look.noticeAt(x, y) == null && takesPress(look, node, hit)) return x.toFloat() to y.toFloat()
        }
        return null
    }

    /** Is it the button itself that is pressed here, and not a "Call" that lies in it? */
    private fun takesPress(look: Look, node: Int, hit: Int): Boolean {
        val s = look.screen
        if (hit == node || s.isAbove(hit, node)) return true
        if (!s.isAbove(node, hit)) return false
        return s.upwards(hit).takeWhile { it != node }.filter { s.nodes[it].clickable || s.nodes[it].role == Role.SLIDER }.none { inside ->
            // A frame inside that is nearly as big is the same button, and a slider in a slider is its knob.
            val isPart = s.nodes[inside].box.area * 10 >= s.nodes[node].box.area * 7 ||
                s.nodes[node].role == Role.SLIDER && s.nodes[inside].role == Role.SLIDER
            !isPart || Guard.press(look, inside) != null
        }
    }

    // ---- Typing -----------------------------------------------------------------------------------------------------

    private fun field(t: Target.Field, reason: Reason): Outcome {
        val live = allowed(t.at, t.look, t.node, reason) ?: return Outcome.CHANGED
        val text = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t.text) }
        write(live, text, t.text, reason)?.let { return it }
        // Some fields only take a text after they were pressed.
        if (act(live, AccessibilityNodeInfo.ACTION_CLICK, null, reason) == Outcome.REFUSED) act(live, AccessibilityNodeInfo.ACTION_FOCUS, null, reason)
        pause(AFTER_FOCUS)
        return write(live, text, t.text, reason) ?: Outcome.REFUSED
    }

    /** Null when the field didn't take the text. */
    private fun write(live: AccessibilityNodeInfo, bundle: Bundle, text: String, reason: Reason): Outcome? =
        when (val how = act(live, AccessibilityNodeInfo.ACTION_SET_TEXT, bundle, reason)) {
            Outcome.DONE, Outcome.UNSURE -> Outcome.DONE.takeIf { arrived(live, text) }
            Outcome.CHANGED -> how
            else -> null
        }

    /** Is the text really there? */
    private fun arrived(live: AccessibilityNodeInfo, text: String): Boolean {
        repeat(TEXT_LOOKS) {
            if (live.refresh() && isWritten(text, live.text?.toString().orEmpty())) return true
            pause(TEXT_PAUSE)
        }
        why = if (live.text.isNullOrEmpty()) "the field stays empty" else "other text in the field"
        return false
    }

    /**
     * A field for a number often writes it in its own way: "+1 (555) 010-99". So signs in between are no other text, but every sign that
     * was wanted has to be there. A dot or a comma isn't one of them, for it makes another amount.
     */
    private fun isWritten(wanted: String, there: String): Boolean {
        fun String.seen() = filterNot { it.isWhitespace() || it.category == CharCategory.FORMAT }
        val text = wanted.seen()
        var next = 0
        for (c in there.seen()) {
            if (next < text.length && c == text[next]) {
                next++
            } else if (text.none(Char::isDigit) || c !in beforeDigits && (next == 0 || c !in betweenDigits)) {
                return false
            }
        }
        return next == text.length
    }

    private fun enter(t: Target.EnterKey, reason: Reason): Outcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return Outcome.REFUSED
        var live = allowed(t.at, t.look, t.node, reason, enter = true) ?: return Outcome.CHANGED
        // A text can be written into a field that was never pressed. Such a field says "done" to this key and does nothing.
        if (!live.isFocused) {
            val how = act(live, AccessibilityNodeInfo.ACTION_FOCUS, null, reason)
            if (how == Outcome.REFUSED) act(live, AccessibilityNodeInfo.ACTION_CLICK, null, reason)
            pause(AFTER_FOCUS)
            live = allowed(t.at, t.look, t.node, reason, enter = true) ?: return Outcome.CHANGED
        }
        return act(live, AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id, null, reason)
    }

    // ---- Scrolling and swiping --------------------------------------------------------------------------------------

    private fun scroll(t: Target.Scroller, reason: Reason): Outcome {
        val live = t.at.live(t.node) ?: return Outcome.CHANGED
        val action = if (t.forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val how = act(live, action, null, reason)
        if (how != Outcome.REFUSED) return how
        val b = t.look.screen.nodes[t.node].box.intersect(t.look.area) ?: return Outcome.REFUSED
        val low = b.top + b.height * 0.75f
        val high = b.top + b.height * 0.3f
        // A strip of buttons goes sideways.
        val isStrip = t.look.isStrip(t.node)
        val right = b.left + b.width * 0.8f
        val left = b.left + b.width * 0.2f
        val side = listOf(right to b.centerY.toFloat(), left to b.centerY.toFloat()).let { if (t.forward != t.look.screen.rtl) it else it.reversed() }
        val ways = if (isStrip) {
            listOf(side)
        } else {
            columns.map { b.left + b.width * it }.map { x ->
                if (t.forward) {
                    listOf(x to low, x to high)
                } else {
                    listOf(x to high, x to low)
                }
            }
        }
        val way =
            ways.firstOrNull { reason != Reason.RUN || Guard.finger(t.look, it, list = t.node) == null && !meetsNotice(t.look, it) } ?: return Outcome.CHANGED
        return fingers(listOf(Track(way, 0, SCROLL_MILLIS)), reason)
    }

    private fun global(action: Int, reason: Reason): Outcome {
        if (reason == Reason.RUN && !mayPress()) return Outcome.CHANGED
        count++
        return if (service.performGlobalAction(action)) Outcome.DONE else Outcome.REFUSED
    }

    // ---- Fingers ----------------------------------------------------------------------------------------------------

    /** The rules also count for a place: today there may be a "Buy" where yesterday was nothing. */
    private fun place(t: Target.Place, reason: Reason): Outcome {
        val here = listOf(t.x to t.y)
        if (Guard.finger(t.look, here) != null || meetsNotice(t.look, here)) return Outcome.CHANGED
        return fingers(taps(t.x to t.y, t.twice), reason)
    }

    /** And for a finger that moves, all along its way: "Slide to pay" isn't pressed, but it pays. */
    private fun mayMove(t: Target.Fingers): Boolean =
        t.look?.let { look -> t.tracks.all { Guard.finger(look, it.points) == null && !meetsNotice(look, it.points) } } == true

    /** A notification that slid in would get the finger, and with it whatever it opens. */
    private fun meetsNotice(look: Look, way: List<Pair<Float, Float>>): Boolean = way.any { (x, y) -> look.noticeAt(x.toInt(), y.toInt()) != null }

    /** Both have to be the ones that were seen, and nothing else may lie where the finger comes down. */
    private fun carry(t: Target.Carry, reason: Reason): Outcome {
        allowed(t.at, t.look, t.node, reason, exactly = true) ?: return Outcome.CHANGED
        if (t.onto != null) allowed(t.at, t.look, t.onto, reason, exactly = true) ?: return Outcome.CHANGED
        val s = t.look.screen
        val (x, y) = t.way.first().let { (x, y) -> x.toInt() to y.toInt() }
        val hit = t.look.at(x, y)
        val isIn =
            hit != null &&
                (
                    takesPress(t.look, t.node, hit) ||
                        t.look.rowOf(t.node)?.second?.let { it == hit || s.isAbove(it, hit) && t.look.pressable(hit) == null } == true
                    )
        if (!isIn || t.way.any { (a, b) -> !t.look.area.contains(a.toInt(), b.toInt()) || isOnKeys(t.look, a.toInt(), b.toInt()) }) return Outcome.CHANGED
        val track = Track(t.way, 0, t.millis.coerceIn(SLOWLY, SLOWEST), t.stands.coerceIn(HOLD_MILLIS, LONG_HOLD), REST_MILLIS)
        val fingers = Target.Fingers(listOf(track), t.look)
        if (reason == Reason.RUN && !mayMove(fingers) || Guard.bar(t.look, t.way) != null) return Outcome.CHANGED
        return fingers(fingers.tracks, reason)
    }

    private fun isOnKeys(look: Look, x: Int, y: Int): Boolean = look.screen.keyboard?.box?.contains(x, y) == true

    private fun taps(at: Pair<Float, Float>, twice: Boolean): List<Track> =
        listOfNotNull(Track(listOf(at), 0, TAP_MILLIS), Track(listOf(at), SECOND_TAP, TAP_MILLIS).takeIf { twice })

    private fun fingers(tracks: List<Track>, reason: Reason): Outcome {
        if (reason == Reason.RUN && explores()) return Outcome.HIS
        if (reason == Reason.RUN) {
            tracks.forEach { leave(it.points.first()) }
        }
        val strokes = tracks.map { Stroke.of(it) }
        val gesture = GestureDescription.Builder().apply {
            for (s in strokes) addStroke(GestureDescription.StrokeDescription(s.path, s.startsAfter, s.millis.coerceAtLeast(1)))
        }.build()
        val whole = strokes.maxOf { it.startsAfter + it.millis }
        val end = CountDownLatch(1)
        var result = Outcome.REFUSED
        val callback = object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) {
                result = Outcome.DONE
                end.countDown()
            }

            override fun onCancelled(g: GestureDescription?) {
                result = Outcome.CANCELLED
                end.countDown()
            }
        }
        if (reason == Reason.RUN && !mayPress()) return Outcome.CHANGED
        val touch = expect(Long.MAX_VALUE, touches(strokes))
        count++
        if (!service.dispatchGesture(gesture, callback, main)) {
            own.remove(touch)
            return Outcome.REFUSED
        }
        try {
            // The phone is busy. The finger may still come.
            if (!end.await(whole + LATE_MILLIS, TimeUnit.MILLISECONDS)) result = Outcome.UNSURE
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        touch.until = clock.running() + AFTER_TOUCH
        return result
    }

    private fun leave(place: Pair<Float, Float>) = place.let { (x, y) -> makeRoom(Box(x.toInt() - 1, y.toInt() - 1, x.toInt() + 1, y.toInt() + 1)) }

    /** A finger that comes down after the one before went up is a touch of its own. Two at once are one. */
    private fun touches(strokes: List<Stroke>): Int {
        var end = -1L
        var n = 0
        for (s in strokes.sortedBy { it.startsAfter }) {
            if (s.startsAfter > end) n++
            end = maxOf(end, s.startsAfter + s.millis)
        }
        return n
    }

    private fun pause(millis: Long) {
        try {
            Thread.sleep(millis)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    companion object {
        const val TAP_MILLIS = 60L

        /** Android takes two presses for one thing when the second begins 40 to 300 milliseconds after the first ended. */
        const val SECOND_TAP = 190L
        const val HOLD_MILLIS = 750L

        /** A phone that is busy notices a long press a little later. */
        const val HOLD_MORE = 150L
        const val REST_MILLIS = 200L
        private const val LONG_HOLD = 3_000L
        private const val SLOWLY = 400L
        private const val SLOWEST = 3_000L
        private const val SCROLL_MILLIS = 320L

        /** Android tells about a touch a little later than it happens. */
        private const val AFTER_TOUCH = 120L
        private const val LATE_MILLIS = 1_500L

        /** Android gives up after five seconds. A real "no" of an app never takes so long. */
        private const val NO_ANSWER = 4_500L
        private const val ECHO = 3_000L

        /** Android 8 makes no touch for a press by name. There every touch is the user, or a finger of ours. */
        private val makesEcho = Build.VERSION.SDK_INT > Build.VERSION_CODES.O

        /** Since then every touch says whether a finger made it. */
        private val knowsFingers = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        private const val ECHO_BEHIND = 300L
        private const val AFTER_FOCUS = 250L
        private const val TEXT_LOOKS = 6

        /** What a field puts between the digits of a number or a date. */
        private const val beforeDigits = "(+"
        private const val betweenDigits = ")-/:\u2010\u2011\u2013"
        private const val TEXT_PAUSE = 60L

        /** Where a finger goes through a list, best first. */
        private val columns = listOf(0.5f, 0.3f, 0.7f, 0.1f, 0.9f)
        private val places = listOf(0.5f, 0.25f, 0.75f, 0.1f, 0.9f).let { l -> l.flatMap { y -> l.map { x -> x to y } } }.sortedBy { (x, y) ->
            (x - 0.5f) * (x - 0.5f) + (y - 0.5f) * (y - 0.5f)
        }
    }
}
