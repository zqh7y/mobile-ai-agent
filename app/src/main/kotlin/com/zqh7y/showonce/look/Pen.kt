package com.zqh7y.showonce.look

import android.animation.ValueAnimator
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.pen.Dot
import com.zqh7y.showonce.pen.Stroke
import androidx.compose.ui.graphics.drawscope.Stroke as Line

/** The user can switch off all movement in the phone. Then everything simply appears. */
internal val moves: Boolean get() = ValueAnimator.areAnimatorsEnabled()

/** A pen stroke as something Compose can draw. */
internal fun Stroke.path(scale: Float = 1f, at: Offset = Offset.Zero): Path = Path().also { p ->
    fun x(d: Dot) = d.x * scale + at.x
    fun y(d: Dot) = d.y * scale + at.y
    p.moveTo(x(from), y(from))
    for (b in bends) p.cubicTo(x(b.c1), y(b.c1), x(b.c2), y(b.c2), x(b.to), y(b.to))
}

internal fun DrawScope.pen(width: Dp): Line = pen(width.toPx())

internal fun pen(width: Float): Line = Line(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** A line under words, drawn by hand: almost straight. */
internal fun DrawScope.under(color: Color, width: Dp = 2.dp) {
    val y = size.height - width.toPx() / 2
    val bow = 0.7.dp.toPx()
    val w = size.width
    val line = Stroke.through(listOf(Dot(0f, y), Dot(w * 0.3f, y - bow), Dot(w * 0.72f, y + bow * 0.5f), Dot(w, y - bow * 0.6f)))
    drawPath(line.path(), color, style = pen(width))
}
