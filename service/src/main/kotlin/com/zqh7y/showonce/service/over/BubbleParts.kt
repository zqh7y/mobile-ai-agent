package com.zqh7y.showonce.service.over

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.TextView
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.R
import java.text.NumberFormat

/**
 * Presses a view the moment the finger goes up. Android does it after the next picture is drawn, and "Stop" can't wait for a
 * picture.
 */
internal class Aim(private val view: View) {
    private var aimed = false

    fun feels(e: MotionEvent, otherwise: (MotionEvent) -> Boolean): Boolean {
        view.invalidate()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> aimed = true
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> if (!isOver(e)) aimed = false
        }
        if (e.actionMasked != MotionEvent.ACTION_UP || !aimed) return otherwise(e)
        val over = MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL }
        otherwise(over)
        over.recycle()
        generateSequence(view.parent) { it.parent }.filterIsInstance<BubbleView>().firstOrNull()?.chosen()
        view.performClick()
        return true
    }

    private fun isOver(e: MotionEvent): Boolean {
        val near = ViewConfiguration.get(view.context).scaledTouchSlop
        return e.x >= -near && e.y >= -near && e.x < view.width + near && e.y < view.height + near
    }
}

/** Jumps up a little and comes back. */
private fun View.jump(from: Float, millis: Long) {
    if (!Paper.moves || !isAttachedToWindow) return
    ValueAnimator.ofFloat(from, 1f).apply {
        duration = millis
        interpolator = OvershootInterpolator(2.2f)
        addUpdateListener {
            scaleX = it.animatedValue as Float
            scaleY = scaleX
        }
        start()
    }
}

/** The slime in the bubble. Red while it watches, blue while it works, grey and asleep when it does nothing. */
@SuppressLint("ViewConstructor")
internal class FaceView(private val paper: Paper) : View(paper.context) {
    private val slime = Slime().apply { y = 0.7f }
    private val aim = Aim(this)
    private var color = Ink.SOFT_NIGHT

    /** @param name what pressing it does. Null when another button says the same, or when nothing happens. */
    fun wear(color: Int, awake: Boolean, name: String?, press: (() -> Unit)?) {
        this.color = color
        slime.open = if (awake) 1f else 0f
        contentDescription = name
        importantForAccessibility = if (name == null) IMPORTANT_FOR_ACCESSIBILITY_NO else IMPORTANT_FOR_ACCESSIBILITY_YES
        setOnClickListener(press?.let { { _ -> it() } })
        isClickable = press != null
        isFocusable = press != null && name != null
        invalidate()
    }

    fun pop() = jump(0.6f, 420)

    override fun onDraw(canvas: Canvas) {
        val size = paper.dp(if (isPressed) SIZE * 0.88f else SIZE)
        // The hat needs room above it, so it sits a little lower than the middle.
        slime.draw(canvas, (width - size) / 2, (height - size) / 2 + paper.dp(4f), size, color, Ink.ON_NIGHT)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = if (isClickable) aim.feels(event) { super.onTouchEvent(it) } else false

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

    private companion object {
        const val SIZE = 28f
    }
}

/** A dot and the number of steps. */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
internal class CountView(private val paper: Paper) : TextView(paper.context) {
    private var dot = paper.fill(Ink.WATCHES_NIGHT)

    init {
        val like = paper.text(15f, 20f, bold = true, color = Ink.ON_NIGHT)
        typeface = like.typeface
        setTextSize(TypedValue.COMPLEX_UNIT_PX, like.textSize)
        setTextColor(Ink.ON_NIGHT)
        includeFontPadding = false
        gravity = Gravity.CENTER_VERTICAL
        minWidth = paper.px(42f)
        setPaddingRelative(paper.px(15f), 0, paper.px(6f), 0)
    }

    /** @param instead stands there in place of the number. Who can't see it hears both. */
    fun say(n: Int, color: Int, instead: String? = null) {
        dot = paper.fill(color)
        text = instead ?: NumberFormat.getIntegerInstance(resources.configuration.locales[0]).format(n)
        val steps = resources.getQuantityString(R.plurals.bubble_steps, n, n)
        contentDescription = if (instead == null) steps else "$instead. $steps"
        invalidate()
    }

    fun pop() = jump(1.25f, 260)

    override fun onDraw(canvas: Canvas) {
        val r = paper.dp(4f)
        canvas.drawCircle(if (layoutDirection == LAYOUT_DIRECTION_RTL) width - r else r, height / 2f, r, dot)
        super.onDraw(canvas)
    }
}

/** "4 of 6", and a thin bar under it. */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
internal class GoingView(private val paper: Paper) : TextView(paper.context) {
    private var share = 0f
    private val open = paper.fill(Ink.PALE_NIGHT)
    private val done = paper.fill(Ink.WORKS_NIGHT)

    init {
        val like = paper.text(15f, 20f, bold = true, color = Ink.ON_NIGHT)
        typeface = like.typeface
        setTextSize(TypedValue.COMPLEX_UNIT_PX, like.textSize)
        setTextColor(Ink.ON_NIGHT)
        includeFontPadding = false
        gravity = Gravity.CENTER_VERTICAL
        minWidth = paper.px(68f)
        maxLines = 2
        setPaddingRelative(0, paper.px(6f), paper.px(8f), paper.px(13f))
    }

    fun say(words: String, share: Float, aloud: Boolean) {
        accessibilityLiveRegion = if (aloud) ACCESSIBILITY_LIVE_REGION_POLITE else ACCESSIBILITY_LIVE_REGION_NONE
        if (text.toString() != words) text = words
        this.share = share.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val high = paper.dp(3f)
        val top = height - paper.dp(9f)
        val wide = width - paddingLeft - paddingRight
        val r = high / 2
        canvas.drawRoundRect(paddingLeft.toFloat(), top, (paddingLeft + wide).toFloat(), top + high, r, r, open)
        if (share <= 0f) return
        val part = wide * share
        val from = if (layoutDirection == LAYOUT_DIRECTION_RTL) paddingLeft + wide - part else paddingLeft.toFloat()
        canvas.drawRoundRect(from, top, from + part, top + high, r, r, done)
    }
}

/** A round button without a word. */
@SuppressLint("ViewConstructor")
internal class SignView(private val paper: Paper) : View(paper.context) {
    enum class Sign { AGAIN, GO_ON, STOP }

    private val aim = Aim(this)
    private var sign = Sign.STOP
    private var color = Ink.NIGHT
    private val white = paper.fill(Ink.ON_NIGHT)
    private val line = paper.pen(Ink.ON_NIGHT, 1.9f)
    private val path = Path()
    private val box = RectF()

    init {
        isFocusable = true
    }

    fun become(sign: Sign, color: Int, name: String, press: () -> Unit) {
        visibility = VISIBLE
        this.sign = sign
        this.color = color
        contentDescription = name
        setOnClickListener { press() }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val k = if (isPressed) 0.86f else 1f
        if (sign != Sign.AGAIN) canvas.drawCircle(x, y, paper.dp(15f) * k, white)
        when (sign) {
            Sign.STOP -> {
                val a = paper.dp(5f) * k
                canvas.drawRoundRect(x - a, y - a, x + a, y + a, paper.dp(2.5f), paper.dp(2.5f), paper.fill(color))
            }

            Sign.GO_ON -> {
                val a = paper.dp(5.5f) * k
                path.rewind()
                path.moveTo(x - a * 0.7f, y - a)
                path.lineTo(x + a, y)
                path.lineTo(x - a * 0.7f, y + a)
                path.close()
                canvas.drawPath(path, paper.fill(color))
            }

            Sign.AGAIN -> {
                val r = paper.dp(6.8f) * k
                box.set(x - r, y - r, x + r, y + r)
                canvas.drawArc(box, -150f, 300f, false, line)
                // The tip of the arrow, where the circle begins.
                val at = paper.dp(4f) * k
                val cx = x - r * 0.87f
                val cy = y - r * 0.5f
                path.rewind()
                path.moveTo(cx, cy - at)
                path.lineTo(cx, cy)
                path.lineTo(cx + at, cy)
                canvas.drawPath(path, line)
            }
        }
        if (isFocused) canvas.drawCircle(x, y, paper.dp(19f), line)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = aim.feels(event) { super.onTouchEvent(it) }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name
}

/** A word that can be pressed, on a white pill. */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
internal class PillView(private val paper: Paper, word: String, press: () -> Unit) : TextView(paper.context) {
    private val aim = Aim(this)
    private val white = paper.fill(Ink.ON_NIGHT)
    private val ring = paper.pen(Ink.WORKS_NIGHT, 3f)

    init {
        val like = paper.text(15f, 20f, bold = true, color = Ink.NIGHT)
        typeface = like.typeface
        setTextSize(TypedValue.COMPLEX_UNIT_PX, like.textSize)
        setTextColor(Ink.NIGHT)
        includeFontPadding = false
        gravity = Gravity.CENTER
        text = word
        minHeight = paper.px(BubbleView.FINGER)
        minWidth = paper.px(BubbleView.FINGER)
        setPadding(paper.px(17f), paper.px(AIR + 6f), paper.px(17f), paper.px(AIR + 6f))
        isFocusable = true
        setOnClickListener { press() }
    }

    fun scale(part: Float) {
        val size = paper.text(15f * part, 20f, bold = true, color = Ink.NIGHT).textSize
        if (size != textSize) setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }

    override fun onDraw(canvas: Canvas) {
        val air = paper.dp(AIR)
        val less = if (isPressed) paper.dp(2f) else 0f
        val r = (minOf(height.toFloat(), paper.dp(BubbleView.FINGER)) - 2 * air) / 2
        canvas.drawRoundRect(less, air + less, width - less, height - air - less, r, r, white)
        if (isFocused) canvas.drawRoundRect(ring.strokeWidth, air, width - ring.strokeWidth, height - air, r, r, ring)
        super.onDraw(canvas)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = aim.feels(event) { super.onTouchEvent(it) }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

    private companion object {
        /** The finger feels more than what is seen. */
        const val AIR = 6f
    }
}
