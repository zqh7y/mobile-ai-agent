package com.zqh7y.showonce.service.over

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import android.view.WindowInsets
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.pen.PenCircle
import com.zqh7y.showonce.pen.Stroke

/** The frame around the whole screen, the ring around a button and the numbers on buttons. Never takes a touch. */
@SuppressLint("ViewConstructor")
internal class FrameView(private val paper: Paper) : View(paper.context) {
    enum class Kind { NONE, WATCHES, WORKS }

    var kind: Kind = Kind.NONE
        set(value) {
            field = value
            invalidate()
        }

    private var ring: Stroke? = null
    private var ringAt = Box(0, 0, 0, 0)
    private var ringDrawn = 1f
    private var marks: List<Box> = emptyList()
    private val radii = FloatArray(8)

    private val watches = paper.pen(paper.ink.watches, FRAME).apply { strokeJoin = Paint.Join.MITER }
    private val works = paper.pen(paper.ink.works, FRAME).apply { strokeJoin = Paint.Join.MITER }
    private val edge = paper.pen(paper.ink.onWorks, 1f).apply { strokeJoin = Paint.Join.MITER }
    private val ringEdge = paper.pen(paper.ink.onWorks, RING + 3f)
    private val ringLine = paper.pen(paper.ink.works, RING)
    private val spot = paper.fill(paper.ink.works)
    private val number = paper.fill(paper.ink.onWorks).apply {
        typeface = paper.letters
        fontVariationSettings = "'wght' 700"
        textSize = paper.dp(20f)
        textAlign = Paint.Align.CENTER
    }
    private val path = Path()
    private val rect = RectF()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Draws a line around the button in [millis]. */
    fun ring(box: Box, millis: Long) {
        val air = paper.px(8f)
        val least = paper.px(52f)
        val w = maxOf(box.width + 2 * air, least)
        val h = maxOf(box.height + 2 * air, least)
        ringAt = Box(box.centerX - w / 2, box.centerY - h / 2, box.centerX - w / 2 + w, box.centerY - h / 2 + h)
        ring = PenCircle.around("${box.width}x${box.height}", w.toFloat(), h.toFloat())
        ringDrawn = 1f
        if (Paper.moves && millis > 120) {
            ringDrawn = 0f
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = (millis / 2).coerceIn(80, 260)
                addUpdateListener {
                    ringDrawn = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }
        invalidate()
    }

    fun number(boxes: List<Box>) {
        marks = boxes
        invalidate()
    }

    fun clean() {
        ring = null
        marks = emptyList()
        invalidate()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val places = intArrayOf(
                RoundedCorner.POSITION_TOP_LEFT,
                RoundedCorner.POSITION_TOP_RIGHT,
                RoundedCorner.POSITION_BOTTOM_RIGHT,
                RoundedCorner.POSITION_BOTTOM_LEFT,
            )
            places.forEachIndexed { i, p ->
                val r = insets.getRoundedCorner(p)?.radius?.toFloat() ?: 0f
                radii[2 * i] = r
                radii[2 * i + 1] = r
            }
            invalidate()
        }
        return super.onApplyWindowInsets(insets)
    }

    override fun onDraw(canvas: Canvas) {
        when (kind) {
            Kind.NONE -> Unit

            Kind.WATCHES -> frame(canvas, watches, 0f)

            Kind.WORKS -> {
                frame(canvas, works, 0f)
                frame(canvas, edge, paper.dp(FRAME) - edge.strokeWidth / 2)
            }
        }
        ring?.let {
            it.part(ringDrawn).into(path, ringAt.left.toFloat(), ringAt.top.toFloat())
            canvas.marker(path, ringEdge, ringLine)
        }
        val r = paper.dp(16f)
        marks.forEachIndexed { i, b ->
            PenCircle.around("$i", b.width + r, b.height + r).into(path, b.left - r / 2, b.top - r / 2)
            canvas.marker(path, ringEdge, ringLine)
            val x = (b.left.toFloat()).coerceIn(r * 1.4f, width - r * 1.4f)
            val y = (b.top.toFloat()).coerceIn(r * 1.4f, height - r * 1.4f)
            canvas.drawCircle(x, y, r, spot)
            canvas.drawCircle(x, y, r, edge.apply { strokeWidth = paper.dp(1.5f) })
            canvas.drawText("${i + 1}", x, y - (number.ascent() + number.descent()) / 2, number)
        }
        edge.strokeWidth = paper.dp(1f)
    }

    private fun frame(canvas: Canvas, pen: Paint, inset: Float) {
        val half = if (inset == 0f) pen.strokeWidth / 2 else inset
        rect.set(half, half, width - half, height - half)
        path.rewind()
        path.addRoundRect(rect, FloatArray(8) { (radii[it] - half).coerceAtLeast(0f) }, Path.Direction.CW)
        canvas.drawPath(path, pen)
    }

    private companion object {
        const val FRAME = 4f
        const val RING = 5f
    }
}
