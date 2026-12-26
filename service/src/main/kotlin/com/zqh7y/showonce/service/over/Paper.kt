package com.zqh7y.showonce.service.over

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.TypedValue
import android.widget.TextView
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.pen.Stroke
import com.zqh7y.showonce.service.R
import java.util.concurrent.ConcurrentHashMap

/** Colours, typeface and sizes of everything that is drawn on top of other apps. */
class Paper(
    /** Speaks the language of our app, which may be another one than the phone's. */
    val context: Context,
    val ink: Ink,
) {
    private val metrics = context.resources.displayMetrics

    fun dp(v: Float): Float = v * metrics.density
    fun px(v: Float): Int = Math.round(dp(v))

    /** Simple black text. Sizes and weights are the ones from the look of the app. */
    fun text(size: Float, line: Float, bold: Boolean, color: Int): TextView = TextView(context).apply {
        typeface = letters(if (bold) 600 else 500)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        includeFontPadding = false
        val wanted = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, line, metrics)
        setLineSpacing(wanted - paint.fontMetrics.let { it.descent - it.ascent }, 1f)
    }

    /** @param weight 400 to 600, the font has no others. */
    fun letters(weight: Int): Typeface = loaded.getOrPut(weight) {
        Paint().apply {
            typeface = context.resources.getFont(R.font.geologica)
            fontVariationSettings = "'wght' $weight"
        }.typeface
    }

    fun pen(color: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = dp(width)
        this.color = color
    }

    fun fill(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    companion object {
        /**
         * Loaded once for as long as the app lives. Android keeps a copy of every typeface that has ever drawn a letter, and
         * asking a view for another weight makes a new one each time. That cost 100 KB a run.
         */
        private val loaded = ConcurrentHashMap<Int, Typeface>()

        /** The user may have switched off all movement in the phone. Then everything simply appears. */
        val moves: Boolean get() = ValueAnimator.areAnimatorsEnabled()
    }
}

/** Puts a pen stroke onto Android's canvas. */
internal fun Stroke.into(path: Path, dx: Float = 0f, dy: Float = 0f, scale: Float = 1f): Path {
    path.rewind()
    path.moveTo(from.x * scale + dx, from.y * scale + dy)
    for (b in bends) {
        path.cubicTo(
            b.c1.x * scale + dx,
            b.c1.y * scale + dy,
            b.c2.x * scale + dx,
            b.c2.y * scale + dy,
            b.to.x * scale + dx,
            b.to.y * scale + dy,
        )
    }
    return path
}

/** A blue line with a white edge. It can be seen on every background. */
internal fun Canvas.marker(path: Path, edge: Paint, line: Paint) {
    drawPath(path, edge)
    drawPath(path, line)
}
