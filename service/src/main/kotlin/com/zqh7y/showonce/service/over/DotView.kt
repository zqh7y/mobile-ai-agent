package com.zqh7y.showonce.service.over

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.Button
import com.zqh7y.showonce.service.R
import kotlin.math.hypot

/** The red dot with the number of steps. Pressing it ends the show, dragging moves it out of the way. */
@SuppressLint("ViewConstructor")
internal class DotView(private val paper: Paper, private val pressed: () -> Unit, private val dragged: (Float, Float) -> Unit) : View(paper.context) {
    var count: Int = 0
        set(value) {
            field = value
            name()
        }

    var paused: Boolean = false
        set(value) {
            field = value
            name()
        }

    private fun name() {
        contentDescription = resources.getQuantityString(if (paused) R.plurals.dot_paused else R.plurals.dot_label, count, count)
        invalidate()
    }

    private val dot = paper.fill(paper.ink.watches)
    private val still = paper.fill(paper.ink.page)
    private val rim = paper.pen(paper.ink.onWatches, 1.5f)
    private val stillRim = paper.pen(paper.ink.ink, 2f)
    private val number = paper.fill(paper.ink.onWatches).apply {
        typeface = paper.letters(600)
        textAlign = Paint.Align.CENTER
    }
    private var fromX = 0f
    private var fromY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moving = false

    /** Nobody wants to aim at something that jumps away. */
    var isHeld = false
        private set
    private val slop = ViewConfiguration.get(paper.context).scaledTouchSlop

    init {
        count = 0
        isClickable = true
        isFocusable = true
        setOnClickListener { pressed() }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension(paper.px(SIZE), paper.px(SIZE))

    override fun onDraw(canvas: Canvas) {
        val r = width / 2f
        val pen = if (paused) stillRim else rim
        canvas.drawCircle(r, r, r, if (paused) still else dot)
        canvas.drawCircle(r, r, r - pen.strokeWidth, pen)
        number.color = if (paused) paper.ink.ink else paper.ink.onWatches
        number.textSize = paper.dp(if (count < 100) 24f else 18f)
        canvas.drawText(count.toString(), r, r - (number.ascent() + number.descent()) / 2, number)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        isHeld = e.actionMasked != MotionEvent.ACTION_UP && e.actionMasked != MotionEvent.ACTION_CANCEL
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fromX = e.rawX
                fromY = e.rawY
                lastX = fromX
                lastY = fromY
                moving = false
            }

            MotionEvent.ACTION_MOVE -> {
                if (!moving && hypot(e.rawX - fromX, e.rawY - fromY) > slop) moving = true
                if (moving) dragged(e.rawX - lastX, e.rawY - lastY)
                lastX = e.rawX
                lastY = e.rawY
            }

            MotionEvent.ACTION_UP -> if (!moving) performClick()
        }
        return true
    }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

    companion object {
        const val SIZE = 56f
    }
}
