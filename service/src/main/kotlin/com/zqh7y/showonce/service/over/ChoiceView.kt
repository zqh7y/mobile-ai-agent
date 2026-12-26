package com.zqh7y.showonce.service.over

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Path
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.TextView
import androidx.core.view.isGone
import com.zqh7y.showonce.pen.PenCircle

/** A word with a pen line around it. [acts]: the phone will press something, so it is filled with yellow. */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
internal class ChoiceView(private val paper: Paper, word: String, private val acts: Boolean, color: Int = paper.ink.ink, private val pressed: () -> Unit) :
    TextView(paper.context) {
    private val size = paper.text(20f, 26f, bold = true, color).textSize
    private val line = paper.pen(if (acts) paper.ink.onWorks else color, LINE)
    private val inside = paper.fill(paper.ink.works)
    private val path = Path()
    private var circle = PenCircle.around(word, 1f, 1f)
    private var drawn = 1f
    private var aimed = false

    init {
        val like = paper.text(20f, 26f, bold = true, color = if (acts) paper.ink.onWorks else color)
        typeface = like.typeface
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, like.textSize)
        setTextColor(like.textColors)
        includeFontPadding = false
        gravity = Gravity.CENTER
        text = word
        minHeight = paper.px(HEIGHT)
        minWidth = paper.px(HEIGHT + 12f)
        setPadding(paper.px(BESIDE), paper.px(ABOVE), paper.px(BESIDE), paper.px(ABOVE))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            pressed()
            again()
        }
    }

    /** 1 is what the phone asks for. */
    fun scale(part: Float) {
        if (textSize != size * part) setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * part)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val air = paper.dp(LINE)
        circle = PenCircle.around(text.toString(), w - 2 * air, h - 2 * air, paper.dp(BESIDE - 2 * LINE), paper.dp(ABOVE - 2 * LINE))
    }

    override fun onDraw(canvas: Canvas) {
        val air = paper.dp(LINE)
        if (acts) canvas.drawPath(circle.into(path, air, air), inside)
        line.strokeWidth = paper.dp(if (isPressed || drawn < 1f) LINE * 1.8f else LINE)
        canvas.drawPath(circle.part(drawn).into(path, air, air), line)
        super.onDraw(canvas)
    }

    /**
     * Android presses a view after the next picture is drawn. "Stop" can't wait for a picture, so a word is pressed the moment
     * the finger goes up.
     */
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        invalidate()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> aimed = true
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> if (!isOver(event)) aimed = false
        }
        if (event.actionMasked != MotionEvent.ACTION_UP || !aimed) return super.onTouchEvent(event)
        val over = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
        super.onTouchEvent(over)
        over.recycle()
        performClick()
        return true
    }

    private fun isOver(e: MotionEvent): Boolean {
        val near = ViewConfiguration.get(context).scaledTouchSlop
        return e.x >= -near && e.y >= -near && e.x < width + near && e.y < height + near
    }

    /** The line draws itself again. */
    private fun again() {
        if (!Paper.moves || !isAttachedToWindow) return
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 180
            addUpdateListener {
                drawn = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = Button::class.java.name
    }

    private companion object {
        const val LINE = 2f
        const val HEIGHT = 48f
        const val BESIDE = 20f
        const val ABOVE = 9f
    }
}

/** Puts words next to each other and goes on in the next line when there is no more room. */
@SuppressLint("ViewConstructor")
internal class Flow(paper: Paper, gap: Float = 12f, under: Float = gap) : ViewGroup(paper.context) {
    private val gap = paper.px(gap)
    private val under = paper.px(under)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val room = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE else MeasureSpec.getSize(widthMeasureSpec)
        var wide = 0
        val high = place(room) { v, _, _ -> v.measure(MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED) }
        place(room) { v, x, _ -> wide = maxOf(wide, x + v.measuredWidth) }
        setMeasuredDimension(resolveSize(wide, widthMeasureSpec), resolveSize(high, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        place(r - l) { v, x, y ->
            val left = if (rtl) r - l - x - v.measuredWidth else x
            v.layout(left, y, left + v.measuredWidth, y + v.measuredHeight)
        }
    }

    /** Goes through all children and tells where each one belongs. Returns the height of all rows. */
    private fun place(room: Int, at: (View, Int, Int) -> Unit): Int {
        var x = 0
        var y = 0
        var row = 0
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            if (v.isGone) continue
            at(v, x, y)
            if (x > 0 && x + v.measuredWidth > room) {
                x = 0
                y += row + under
                row = 0
                at(v, x, y)
            }
            x += v.measuredWidth + gap
            row = maxOf(row, v.measuredHeight)
        }
        return y + row
    }
}
