package com.zqh7y.showonce.service.watch

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.press.Track
import kotlin.math.hypot

/** A whole touch, from the first finger down to the last one up. */
class Touch(
    val kind: TouchKind,
    val x: Float,
    val y: Float,
    val toX: Float,
    val toY: Float,
    val downAt: Long,
    val millis: Long,
    val tracks: List<Track>,
    /** Did a real finger do it? Null when Android doesn't say. It only does since version 12. */
    val finger: Boolean?,
    /** So long one finger stood still on something before it moved on with it. 0 when it was too short to pick anything up. */
    val stood: Long = 0,
)

/**
 * The clear window over an app that hides its presses. It catches a touch, the watcher looks up what is below, and then
 * the touch is passed on.
 */
@SuppressLint("ViewConstructor")
internal class Glass(
    context: Context,
    private val clock: Clock,
    /** Comes once, as soon as every finger on the app lands here. */
    private val ready: () -> Unit,
    private val touched: (Touch) -> Unit,
    /** The system took the touch: a swipe from the edge, back or home. */
    private val taken: () -> Unit,
    /** May a second press belong to the one at this place? Then the first one waits for it. */
    private val mayBeTwo: (x: Float, y: Float) -> Boolean,
    /** Is there only a drawing at this place? Then a finger that moves slowly is passed on slowly. */
    private val draws: (x: Float, y: Float) -> Boolean = { _, _ -> false },
) : View(context) {
    private class Finger(val id: Int, val began: Long) {
        val points = ArrayList<Pair<Float, Float>>()
        var last = began
        var stoodSince = began

        /** When it began to move, and from which point on. */
        var leftAt = -1L
        var left = 0

        /** It is gone. Another finger may get its number. */
        var isUp = false
    }

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val fingers = ArrayList<Finger>()
    private var began = 0L
    private var finger: Boolean? = null
    private var free: (() -> Unit)? = null

    /** A short press that may still become two. */
    private var first: Touch? = null
    private val near = ViewConfiguration.get(context).scaledDoubleTapSlop
    private val main = Handler(Looper.getMainLooper())
    private val alone = Runnable { tellFirst() }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        whenShown(ready)
    }

    /** The phone was turned. */
    var turned: () -> Unit = {}

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        post { turned() }
    }

    val isTouched get() = fingers.isNotEmpty() || first != null

    /** Now, or when the finger that is on the glass went up. Otherwise its press would be lost for the app and for us. */
    fun whenFree(then: () -> Unit) {
        if (!isTouched) then() else free = then
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        // When it happened, not when a busy phone gets round to telling us. Otherwise a short press becomes a long one.
        val now = clock.ofEvent(e.eventTime)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                main.removeCallbacks(alone)
                fingers.clear()
                began = now
                finger = whose(e)
                add(e, 0, now)
            }

            MotionEvent.ACTION_POINTER_DOWN -> add(e, e.actionIndex, now)

            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) go(e, i, now)

            MotionEvent.ACTION_POINTER_UP -> {
                go(e, e.actionIndex, now)
                fingers.firstOrNull { !it.isUp && it.id == e.getPointerId(e.actionIndex) }?.isUp = true
            }

            MotionEvent.ACTION_UP -> {
                go(e, 0, now)
                (typed() ?: listOfNotNull(whole(now))).forEach(::tell)
                fingers.clear()
            }

            MotionEvent.ACTION_CANCEL -> {
                fingers.clear()
                tellFirst()
                taken()
            }
        }
        letGo()
        return true
    }

    private fun letGo() {
        if (isTouched) return
        free?.invoke()
        free = null
    }

    private fun tell(t: Touch) {
        val f = first
        val isSecond = f != null && t.kind == TouchKind.TAP && t.downAt - f.downAt - f.millis <= ViewConfiguration.getDoubleTapTimeout() &&
            hypot(t.x - f.x, t.y - f.y) <= near
        if (f != null && isSecond) {
            first = null
            val both = f.tracks + Track(listOf(f.x to f.y), (t.downAt - f.downAt).coerceIn(Press.SECOND_TAP, MOST_BETWEEN), Press.TAP_MILLIS)
            touched(Touch(TouchKind.TWICE, f.x, f.y, f.x, f.y, f.downAt, t.downAt + t.millis - f.downAt, both, t.finger))
            return
        }
        tellFirst()
        if (t.kind == TouchKind.TAP && t.finger != false && mayBeTwo(t.x, t.y)) {
            first = t
            // Not by the view: one that is just going away wouldn't do it any more, and the press would be lost.
            // A busy phone tells of the second press late. It is the time of the press that counts.
            main.postDelayed(alone, ViewConfiguration.getDoubleTapTimeout() + LATE)
        } else {
            touched(t)
        }
    }

    private fun tellFirst() {
        main.removeCallbacks(alone)
        val f = first ?: return
        first = null
        touched(f)
        if (fingers.isEmpty()) letGo()
    }

    /** No second press will come any more. */
    fun hurry() = tellFirst()

    override fun onDetachedFromWindow() {
        main.removeCallbacks(alone)
        super.onDetachedFromWindow()
    }

    private fun add(e: MotionEvent, i: Int, now: Long) {
        fingers += Finger(e.getPointerId(i), now)
        go(e, i, now)
    }

    private fun go(e: MotionEvent, i: Int, now: Long) {
        val f = fingers.firstOrNull { !it.isUp && it.id == e.getPointerId(i) } ?: return
        val dx = e.rawX - e.x
        val dy = e.rawY - e.y
        val p = e.getX(i) + dx to e.getY(i) + dy
        val last = f.points.lastOrNull()
        if (last == null || hypot(p.first - last.first, p.second - last.second) >= 2f) {
            f.points += p
            f.stoodSince = now
            if (f.leftAt < 0 && f.points[0].let { (x, y) -> hypot(p.first - x, p.second - y) } > slop) {
                f.leftAt = now
                f.left = f.points.lastIndex
            }
        }
        f.last = now
    }

    private fun isMoved(f: Finger): Boolean = f.points.any { hypot(it.first - f.points[0].first, it.second - f.points[0].second) > slop }

    /**
     * Two thumbs on a number pad are so quick that one comes down before the other is up. These are presses, one after the other. Two
     * fingers that mean one thing come down together, or go up in another order.
     */
    private fun typed(): List<Touch>? {
        val isTyped = fingers.size > 1 && fingers.none { isMoved(it) || it.last - it.began >= ViewConfiguration.getLongPressTimeout() } &&
            fingers.zipWithNext().all { (a, b) -> b.began - a.began >= TOGETHER && b.last > a.last }
        if (!isTyped) return null
        return fingers.map { f ->
            val (x, y) = f.points[0]
            Touch(TouchKind.TAP, x, y, x, y, f.began, f.last - f.began, listOf(Track(listOf(x to y), 0, Press.TAP_MILLIS)), finger)
        }
    }

    private fun whole(now: Long): Touch? {
        val first = fingers.firstOrNull() ?: return null
        val a = first.points.first()
        val b = first.points.last()
        val moved = isMoved(first)
        val millis = now - began
        val kind = when {
            fingers.size > 1 -> TouchKind.PINCH
            moved -> TouchKind.MOVE
            millis >= ViewConfiguration.getLongPressTimeout() -> TouchKind.HOLD
            else -> TouchKind.TAP
        }
        val stood = if (kind == TouchKind.MOVE) (first.leftAt - began).takeIf { it >= ViewConfiguration.getLongPressTimeout() } ?: 0 else 0
        val longest = if (kind == TouchKind.MOVE && millis > LONGEST && draws(a.first, a.second)) DRAWING else LONGEST
        val tracks = when (kind) {
            TouchKind.TAP -> listOf(Track(listOf(a), 0, Press.TAP_MILLIS))

            // In a game something fills up as long as the finger stays there.
            TouchKind.HOLD -> listOf(Track(listOf(a), 0, millis.coerceIn(Press.HOLD_MILLIS, if (draws(a.first, a.second)) DRAWING else LONGEST_HOLD)))

            else -> if (stood > 0) {
                listOf(carried(first, stood))
            } else {
                fingers.map { f ->
                    val points = few(f.points)
                    // A finger that stood still before it went up was dragging, not throwing. Passed on slowly it doesn't throw either.
                    val dragged = f.last - f.stoodSince > STOOD
                    val length = (f.last - f.began).coerceIn(SHORTEST, longest)
                    Track(points.toList(), (f.began - began).coerceAtMost(LONGEST), if (dragged) length.coerceAtLeast(SLOW) else length)
                }
            }
        }
        return Touch(kind, a.first, a.second, b.first, b.second, began, millis, tracks, finger, stood)
    }

    private fun few(all: List<Pair<Float, Float>>): List<Pair<Float, Float>> =
        if (all.size > MOST_POINTS) all.filterIndexed { i, _ -> i % (all.size / MOST_POINTS + 1) == 0 } + all.last() else all

    /** The app gets the whole rest, or it would scroll where he picked something up. */
    private fun carried(f: Finger, stood: Long): Track = Track(
        listOf(f.points[0]) + few(f.points.drop(f.left)),
        0,
        (f.last - f.leftAt).coerceIn(SLOW, DRAWING),
        stands = (stood + Press.HOLD_MORE).coerceAtMost(LONGEST_HOLD),
        rests = (f.last - f.stoodSince).coerceIn(0, Press.REST_MILLIS),
    )

    private companion object {
        const val MOST_POINTS = 60
        const val STOOD = 90L
        const val SHORTEST = 40L
        const val SLOW = 450L
        const val LONGEST = 900L

        /** A letter that is written by hand takes this long at most. */
        const val DRAWING = 8_000L
        const val LONGEST_HOLD = 3_000L
        const val MOST_BETWEEN = 320L
        const val LATE = 150L

        /** Fingers of one hand come down within this time when they mean one thing. */
        const val TOGETHER = 70L
    }
}

/**
 * One pixel that notices that something else was touched. Android doesn't tell where.
 * @param ready comes once, as soon as no touch gets lost any more.
 */
@SuppressLint("ViewConstructor")
internal class Sensor(
    context: Context,
    private val ready: () -> Unit,
    /** `finger` is true when it surely was one. */
    private val down: (time: Long, finger: Boolean) -> Unit,
) : View(context) {
    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        whenShown(ready)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        // Places are only told for our own windows. Those know themselves what to do.
        val inOurs = e.rawX != 0f || e.rawY != 0f
        if (e.actionMasked == MotionEvent.ACTION_OUTSIDE && !inOurs) down(e.eventTime, whose(e) == true)
        return false
    }
}

/** So Android marks touches that were made by an app like ours. */
private const val MADE_BY_AN_APP = 0x800

/** True for a real finger. Null when it can't be told: before Android 12 all touches lose their sender when we are on. */
private fun whose(e: MotionEvent): Boolean? = when {
    e.flags and MADE_BY_AN_APP != 0 -> false
    e.deviceId > 0 -> true
    else -> null
}

private const val AFTER_PICTURE = 60L
private const val BLIND_WAIT = 250L

/** A window hears nothing before its first picture is on the screen. That can take seconds on a slow phone. */
private fun View.whenShown(then: () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        viewTreeObserver.registerFrameCommitCallback { postDelayed(then, AFTER_PICTURE) }
    } else {
        postDelayed(then, BLIND_WAIT)
    }
}
