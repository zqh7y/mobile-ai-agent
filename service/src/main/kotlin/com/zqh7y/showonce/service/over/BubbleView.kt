package com.zqh7y.showonce.service.over

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import androidx.core.graphics.withClip
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.R
import kotlin.math.hypot

/** What the bubble on top of other apps shows. */
sealed interface Bubble {
    /** A show goes on. [steps] are seen so far. */
    class Watching(val steps: Int, val pause: () -> Unit, val again: () -> Unit, val done: () -> Unit) : Bubble

    /** Nothing of the show is seen now. */
    class Paused(val steps: Int, val goOn: () -> Unit, val done: () -> Unit) : Bubble

    /** The app presses. [words] are short, like "4 of 6". [aloud] false when it only counts down. */
    class Working(val words: String, val share: Float, val aloud: Boolean = true, val stop: () -> Unit) : Bubble

    /**
     * Something the user should read, with words to press. [works] false when nothing goes on meanwhile.
     * @property stop stays where it is while the app works, so a finger that is just pressing it doesn't lose it.
     * @property aloud false when only the time in it has changed. Then it is nothing new to read.
     */
    class Asking(val words: String, val answers: List<Answer>, val works: Boolean = true, val aloud: Boolean = true, val stop: (() -> Unit)? = null) :
        Bubble
}

/**
 * The small dark bubble at the top of the screen, with the slime in it. It only draws and says what was pressed. Where it
 * is, others decide. Nothing on it moves except when something changes, for every picture of it is a change for other apps.
 * @param hand hears when a finger comes down on it.
 * @param toEnd TalkBack wants it at the top, or at the bottom.
 * @param dragged a finger moves it by so much.
 */
@SuppressLint("ViewConstructor")
class BubbleView(
    private val paper: Paper,
    private val hand: Hand? = null,
    private val toEnd: (top: Boolean) -> Unit = {},
    private val dragged: (Float, Float) -> Unit = { _, _ -> },
) : LinearLayout(paper.context) {
    /** So much height is there for it, for example above the keyboard. */
    var most = Int.MAX_VALUE

    private var now: Bubble? = null
    private val face = FaceView(paper)
    private val count = CountView(paper)
    private val going = GoingView(paper)
    private val first = SignView(paper)
    private val last = SignView(paper)
    private val head = LinearLayout(paper.context)
    private val words = paper.text(16f, 23f, bold = false, color = Ink.ON_NIGHT)
    private val scroller = Scroller(paper.context)

    /** The same words between the slime and "Stop", when the answers need all the room below. */
    private val lead = paper.text(16f, 23f, bold = false, color = Ink.ON_NIGHT)
    private val above = Scroller(paper.context)
    private val pills = Scroller(paper.context)
    private val answers = Flow(paper, gap = 8f, under = 0f)
    private val card = LinearLayout(paper.context)

    /** A finger that comes down twice must not answer a question nobody has read yet. "Stop" doesn't wait. */
    private var isUnread = false
    private val read = Runnable { isUnread = false }

    /** Nobody wants to aim at something that jumps away. */
    var isHeld = false
        private set
    private var chose = false
    private var moving = false

    /** Where "Stop" was a moment ago, before the bubble got another size. */
    private var stopWas: Rect? = null
    private val left = Runnable { stopWas = null }
    private var isAimed = false
    private var fromX = 0f
    private var fromY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private val slop = ViewConfiguration.get(paper.context).scaledTouchSlop

    private val back = paper.fill(Ink.NIGHT)
    private val rim = paper.pen(Ink.PALE_NIGHT, 1f)
    private val shape = Path()
    private val old = RectF()
    private var grown = 1f

    init {
        orientation = VERTICAL
        setWillNotDraw(false)
        head.gravity = Gravity.CENTER_VERTICAL
        val big = paper.px(FINGER)
        head.addView(face, LayoutParams(big, big))
        head.addView(count, LayoutParams(LayoutParams.WRAP_CONTENT, big))
        head.addView(going, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        head.addView(above, LayoutParams(0, big, 1f))
        // "Show one more" and "Done" are too different to be mixed up.
        head.addView(first, LayoutParams(big, big).apply { marginEnd = paper.px(8f) })
        head.addView(last, LayoutParams(big, big))
        addView(head, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        card.orientation = VERTICAL
        card.setPadding(paper.px(20f), 0, paper.px(16f), paper.px(12f))
        lead.gravity = Gravity.CENTER_VERTICAL
        lead.minimumHeight = big
        for ((text, place) in listOf(words to scroller, lead to above)) {
            text.accessibilityDelegate = Mover()
            place.addView(text)
        }
        pills.addView(answers)
        above.visibility = GONE
        card.addView(scroller, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        card.addView(pills, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = paper.px(4f) })
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun show(new: Bubble) {
        val before = now
        if (before?.canStop == true && stopWas == null) {
            stopWas = place(last)
            postDelayed(left, AIMED_MILLIS)
        }
        now = new
        val isOther = before == null || before::class != new::class
        if (isOther) old.set(0f, 0f, width.toFloat(), height.toFloat())
        val asks = new is Bubble.Asking
        card.visibility = if (asks) VISIBLE else GONE
        if (!asks) above.visibility = GONE
        head.setPaddingRelative(paper.px(if (asks) 9f else 4f), 0, paper.px(if (asks) 4f else 1f), 0)
        head.layoutParams = head.layoutParams.apply { width = if (asks) LayoutParams.MATCH_PARENT else LayoutParams.WRAP_CONTENT }
        when (new) {
            is Bubble.Watching -> watching(new, before)
            is Bubble.Paused -> paused(new)
            is Bubble.Working -> working(new)
            is Bubble.Asking -> asking(new, before as? Bubble.Asking)
        }
        if (isOther) grow()
        requestLayout()
        invalidate()
    }

    private fun watching(b: Bubble.Watching, before: Bubble?) {
        face.wear(Ink.WATCHES_NIGHT, awake = true, name = context.getString(R.string.choice_pause)) { (now as? Bubble.Watching)?.pause?.invoke() }
        steps(b.steps, Ink.WATCHES_NIGHT, pops = before is Bubble.Watching && before.steps != b.steps)
        first.become(SignView.Sign.AGAIN, Ink.ON_NIGHT, context.getString(R.string.bubble_more)) { (now as? Bubble.Watching)?.again?.invoke() }
        last.become(SignView.Sign.STOP, Ink.WATCHES_NIGHT, context.getString(R.string.choice_done)) { (now as? Bubble.Watching)?.done?.invoke() }
    }

    private fun paused(b: Bubble.Paused) {
        val goOn = { (now as? Bubble.Paused)?.goOn?.invoke() ?: Unit }
        face.wear(Ink.SOFT_NIGHT, awake = false, name = null, press = goOn)
        // Whoever comes back later must be able to read it, too. A sleeping slime alone doesn't say it.
        steps(b.steps, Ink.SOFT_NIGHT, pops = false, instead = context.getString(R.string.paused))
        first.become(SignView.Sign.GO_ON, Ink.NIGHT, context.getString(R.string.choice_go_on), goOn)
        last.become(SignView.Sign.STOP, Ink.SOFT_NIGHT, context.getString(R.string.choice_done)) { (now as? Bubble.Paused)?.done?.invoke() }
    }

    private fun steps(n: Int, color: Int, pops: Boolean, instead: String? = null) {
        count.visibility = VISIBLE
        going.visibility = GONE
        count.say(n, color, instead)
        if (pops) count.pop()
    }

    private fun working(b: Bubble.Working) {
        face.wear(Ink.WORKS_NIGHT, awake = true, name = null, press = null)
        count.visibility = GONE
        first.visibility = GONE
        going.visibility = VISIBLE
        going.say(b.words, b.share, b.aloud)
        stop()
    }

    private fun stop() = last.become(SignView.Sign.STOP, Ink.LIGHT.works, context.getString(R.string.choice_stop), ::stopNow)

    private fun stopNow() {
        when (val b = now) {
            is Bubble.Working -> b.stop()
            is Bubble.Asking -> b.stop?.invoke()
            else -> Unit
        }
    }

    private val Bubble.canStop: Boolean get() = this is Bubble.Working || this is Bubble.Asking && stop != null

    private fun place(v: View): Rect? {
        if (!v.isShown || !v.isLaidOut) return null
        val at = IntArray(2).also(v::getLocationOnScreen)
        return Rect(at[0], at[1], at[0] + v.width, at[1] + v.height)
    }

    /** His finger was on its way to "Stop" when "Stop" went somewhere else. */
    private fun aimedAtStop(e: MotionEvent): Boolean =
        now?.canStop == true && stopWas?.contains(e.rawX.toInt(), e.rawY.toInt()) == true

    private fun asking(b: Bubble.Asking, before: Bubble.Asking?) {
        face.wear(if (b.works) Ink.WORKS_NIGHT else Ink.SOFT_NIGHT, awake = true, name = null, press = null)
        count.visibility = GONE
        first.visibility = GONE
        going.visibility = GONE
        if (b.stop == null) last.visibility = GONE else stop()
        for (t in listOf(words, lead)) t.accessibilityLiveRegion = if (b.aloud) ACCESSIBILITY_LIVE_REGION_POLITE else ACCESSIBILITY_LIVE_REGION_NONE
        if (before != null && !b.aloud) {
            words.text = b.words
        } else if (before == null || before.words != b.words) {
            for (s in listOf(scroller, above, pills)) s.scrollTo(0, 0)
            words.text = b.words
            isUnread = true
            removeCallbacks(read)
            postDelayed(read, UNREAD_MILLIS)
        }
        // A word stays where it is as long as it says the same. Otherwise a finger that is just pressing it loses it.
        if (before != null && before.answers.map { it.word } == b.answers.map { it.word }) return
        answers.removeAllViews()
        b.answers.forEachIndexed { i, a -> answers.addView(PillView(paper, a.word) { (now as? Bubble.Asking)?.answers?.getOrNull(i)?.pressed?.invoke() }) }
    }

    /** From the size it had to the one it needs now. */
    private fun grow() {
        if (!Paper.moves || !isAttachedToWindow) return
        grown = 0f
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = GROWS
            interpolator = OvershootInterpolator(1.1f)
            addUpdateListener {
                grown = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        face.pop()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val screen = resources.displayMetrics
        val room = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) screen.widthPixels else MeasureSpec.getSize(widthMeasureSpec)
        val widest = minOf(room, screen.widthPixels - paper.px(2 * BESIDE), paper.px(WIDEST))
        if (now !is Bubble.Asking) return super.onMeasure(MeasureSpec.makeMeasureSpec(widest, MeasureSpec.AT_MOST), heightMeasureSpec)
        // The words to press get their place first. The bubble covers at most half of the screen.
        val inside = MeasureSpec.makeMeasureSpec(widest - card.paddingLeft - card.paddingRight, MeasureSpec.AT_MOST)
        val high = minOf(most, screen.heightPixels)
        val line = words.lineHeight * 3 / 2
        // Only when there is no other way they get smaller, but never smaller than on a phone with usual letters.
        val smallest = 1 / resources.configuration.fontScale
        var part = 1f
        do {
            (0 until answers.childCount).forEach { (answers.getChildAt(it) as PillView).scale(part) }
            answers.measure(inside, MeasureSpec.UNSPECIFIED)
            part -= 0.05f
        } while (part >= smallest && high - paper.px(FINGER + 16f) - answers.measuredHeight < line)
        val free = maxOf(high - paper.px(FINGER + 16f), paper.px(FINGER))
        val rest = free - answers.measuredHeight
        // Above a keyboard there may be no room for the words. Then they stand next to "Stop", at least one line of them.
        val isTight = rest < words.lineHeight
        above.visibility = if (isTight) VISIBLE else INVISIBLE
        val short = if (isTight) words.text else ""
        if (!TextUtils.equals(lead.text, short)) lead.text = short
        scroller.visibility = if (isTight) GONE else VISIBLE
        pills.most = free
        if (!isTight) scroller.most = minOf(maxOf(rest - maxOf(high - screen.heightPixels / 2, 0), line), rest)
        super.onMeasure(MeasureSpec.makeMeasureSpec(widest, MeasureSpec.EXACTLY), heightMeasureSpec)
    }

    override fun draw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val line = rim.strokeWidth / 2
        // While it grows it begins in the middle of the top edge, where it was.
        val left = w / 2 - (old.width() + (w - old.width()) * grown) / 2
        val bottom = old.height() + (h - old.height()) * grown
        shape.rewind()
        shape.addRoundRect(
            maxOf(left, 0f) + line,
            line,
            minOf(w - left, w) - line,
            minOf(bottom, h) - line,
            paper.dp(ROUND),
            paper.dp(ROUND),
            Path.Direction.CW,
        )
        canvas.drawPath(shape, back)
        canvas.withClip(shape) { super.draw(this) }
        canvas.drawPath(shape, rim)
    }

    // ---- The finger -------------------------------------------------------------------------------------------------

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            isHeld = true
            chose = false
            moving = false
            isAimed = aimedAtStop(e)
            hand?.down()
        }
        super.dispatchTouchEvent(e)
        if (e.actionMasked == MotionEvent.ACTION_UP && isAimed && !chose && !moving) {
            chosen()
            stopNow()
        }
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) letGo()
        return true
    }

    /** Tells that something was pressed, before it happens. */
    internal fun chosen() {
        chose = true
    }

    private fun letGo() {
        if (!isHeld) return
        isHeld = false
        hand?.up(chose)
    }

    /** Views that are taken away don't hear when the finger goes up. */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        letGo()
    }

    private fun isLong(s: Scroller) = s.isShown && (s.canScrollVertically(1) || s.canScrollVertically(-1))

    /** Whether the finger is on something that is longer than its place. */
    private fun scrolls(e: MotionEvent): Boolean = if (e.y >
        head.bottom
    ) {
        isLong(scroller) || isLong(pills)
    } else {
        isLong(above) && e.x.toInt() in above.left..above.right
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fromX = e.rawX
                fromY = e.rawY
                lastX = fromX
                lastY = fromY
                moving = false
                return isUnread && now is Bubble.Asking && e.y > head.bottom
            }

            // Long words are moved up and down with the same finger.
            MotionEvent.ACTION_MOVE -> if (!moving && hypot(e.rawX - fromX, e.rawY - fromY) > slop && !scrolls(e)) moving = true
        }
        return moving
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_MOVE) {
            if (!moving && hypot(e.rawX - fromX, e.rawY - fromY) > slop) moving = true
            if (!moving) return true
            dragged(e.rawX - lastX, e.rawY - lastY)
            lastX = e.rawX
            lastY = e.rawY
        }
        return true
    }

    /** What the finger does, for people who can't see where it lies. */
    private inner class Mover : AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.move_to_top, resources.getString(R.string.move_to_top)))
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.move_to_bottom, resources.getString(R.string.move_to_bottom)))
        }

        override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
            if (action != R.id.move_to_top && action != R.id.move_to_bottom) return super.performAccessibilityAction(host, action, args)
            toEnd(action == R.id.move_to_top)
            return true
        }
    }

    companion object {
        /** So big is everything that can be pressed, and so high is the bubble at least. */
        const val FINGER = 48f

        /** Between a question and the edges of the screen. */
        const val BESIDE = 16f
        private const val WIDEST = 420f
        private const val ROUND = 24f
        private const val GROWS = 320L
        private const val UNREAD_MILLIS = 500L

        /** So long a finger is on its way to a place it has seen. */
        private const val AIMED_MILLIS = 1_000L
    }
}
