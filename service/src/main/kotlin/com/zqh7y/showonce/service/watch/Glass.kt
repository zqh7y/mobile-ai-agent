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
) : View(context) {
    private class Finger(val id: Int, val began: Long) {
        val points = ArrayList<Pair<Float, Float>>()
        var last = began
        var stoodSince = began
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

            MotionEvent.ACTION_POINTER_UP -> go(e, e.actionIndex, now)

            MotionEvent.ACTION_UP -> {
                go(e, 0, now)
                whole(now)?.let(::tell)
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
            main.postDelayed(alone, ViewConfiguration.getDoubleTapTimeout().toLong())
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

    override fun onDetachedFromWindow() {
        main.removeCallbacks(alone)
        super.onDetachedFromWindow()
    }

    private fun add(e: MotionEvent, i: Int, now: Long) {
        fingers += Finger(e.getPointerId(i), now)
        go(e, i, now)
    }

    private fun go(e: MotionEvent, i: Int, now: Long) {
        val f = fingers.firstOrNull { it.id == e.getPointerId(i) } ?: return
        val dx = e.rawX - e.x
        val dy = e.rawY - e.y
        val p = e.getX(i) + dx to e.getY(i) + dy
        val last = f.points.lastOrNull()
        if (last == null || hypot(p.first - last.first, p.second - last.second) >= 2f) {
            f.points += p
            f.stoodSince = now
        }
        f.last = now
    }

    private fun whole(now: Long): Touch? {
        val first = fingers.firstOrNull() ?: return null
        val a = first.points.first()
        val b = first.points.last()
        val moved = first.points.any { hypot(it.first - a.first, it.second - a.second) > slop }
        val millis = now - began
        val kind = when {
            fingers.size > 1 -> TouchKind.PINCH
            moved -> TouchKind.MOVE
            millis >= ViewConfiguration.getLongPressTimeout() -> TouchKind.HOLD
            else -> TouchKind.TAP
        }
        val tracks = when (kind) {
            TouchKind.TAP -> listOf(Track(listOf(a), 0, Press.TAP_MILLIS))

            TouchKind.HOLD -> listOf(Track(listOf(a), 0, millis.coerceIn(Press.HOLD_MILLIS, 3_000)))

            else -> fingers.map { f ->
                val points = if (f.points.size >
                    MOST_POINTS
                ) {
                    f.points.filterIndexed { i, _ -> i % (f.points.size / MOST_POINTS + 1) == 0 } + f.points.last()
                } else {
                    f.points
                }
                // A finger that stood still before it went up was dragging, not throwing. Passed on slowly it doesn't throw either.
                val stood = f.last - f.stoodSince > STOOD
                val length = (f.last - f.began).coerceIn(SHORTEST, LONGEST)
                Track(points.toList(), (f.began - began).coerceAtMost(LONGEST), if (stood) length.coerceAtLeast(SLOW) else length)
            }
        }
        return Touch(kind, a.first, a.second, b.first, b.second, began, millis, tracks, finger)
    }

    private companion object {
        const val MOST_POINTS = 60
        const val STOOD = 90L
        const val SHORTEST = 40L
        const val SLOW = 450L
        const val LONGEST = 900L
        const val MOST_BETWEEN = 320L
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
