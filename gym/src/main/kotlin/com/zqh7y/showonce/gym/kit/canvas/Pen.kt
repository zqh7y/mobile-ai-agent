package com.zqh7y.showonce.gym.kit.canvas

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.TypedValue
import com.zqh7y.showonce.gym.kit.views.IconDrawable
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.TextSize
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Draws shapes, signs and texts. Sizes of the page are in dp, everything on the canvas is in pixels. */
internal class Pen(context: Context, val look: Look) {
    private val metrics = context.resources.displayMetrics
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val density: Float = metrics.density

    fun px(dp: Int): Int = (dp * density).roundToInt()

    fun fill(canvas: Canvas, box: Rect, color: Int, corner: Int = 0) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawRoundRect(RectF(box), corner * density, corner * density, paint)
    }

    fun frame(canvas: Canvas, box: Rect, color: Int, corner: Int = 0, thick: Int = Measures.STROKE) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = thick * density
        paint.color = color
        // Half of the line would be outside of the box.
        val inside = RectF(box).apply { inset(paint.strokeWidth / 2, paint.strokeWidth / 2) }
        canvas.drawRoundRect(inside, corner * density, corner * density, paint)
    }

    fun icon(canvas: Canvas, icon: Icon, color: Int, box: Rect) {
        val drawable = IconDrawable(icon, color, box.width(), icon.mirrors && look.rtl)
        drawable.bounds = box
        drawable.draw(canvas)
    }

    /** How wide a text is on one line. */
    fun width(text: String, size: TextSize): Int = ceil(Layout.getDesiredWidth(text, brush(size, 0))).toInt()

    fun text(text: String, size: TextSize, color: Int, width: Int, centered: Boolean): Layout {
        val direction = if (look.rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
        return StaticLayout.Builder.obtain(text, 0, text.length, brush(size, color), width)
            .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(direction)
            .build()
    }

    private fun brush(size: TextSize, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size.sp.toFloat(), metrics)
        typeface = if (size.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        this.color = color
    }
}
