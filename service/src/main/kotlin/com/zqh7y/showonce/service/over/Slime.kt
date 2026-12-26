package com.zqh7y.showonce.service.over

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import com.zqh7y.showonce.pen.Ink

/** What the slime wears. Every version of the app brings its own, nobody chooses it. Two flat colours each. */
enum class Hat(internal val parts: List<Pair<Int, String>>) {
    NONE(emptyList()),
    CHRISTMAS(
        listOf(
            0xFFE0243A.toInt() to "M-29 4C-26 -20 -14 -43 9 -43C31 -43 46 -30 51 -12L41 -8C37 -16 31 -20 24 -20C27 -12 29 -4 29 4Z",
            0xFFFFFFFF.toInt() to "M-28 -3H28A7 7 0 0 1 28 11H-28A7 7 0 0 1 -28 -3Z",
            0xFFFFFFFF.toInt() to "M38.5 -9A9.5 9.5 0 1 1 57.5 -9A9.5 9.5 0 1 1 38.5 -9Z",
        ),
    ),
    ;

    companion object {
        val NOW = CHRISTMAS
    }
}

/**
 * The slime, the face of the app. One eye, and it is only open while the app looks at something. Drawn in a box that is
 * [BOX] wide and high; the hat stands out at the top, by [ABOVE].
 *
 * It knows nothing about time. Whoever moves it changes [open], [smile], [x] and [y] and draws it again.
 */
class Slime(private val hat: Hat = Hat.NOW) {
    /** 0 is asleep, 1 is wide awake. */
    var open = 0f

    /** 1 is happy: the eye is squeezed from below. */
    var smile = 0f

    /** Where it looks, each from -1 to 1. */
    var x = 0f
    var y = 0f

    private val body = path("M50 6C81 6 95 21 95 51S81 96 50 96S5 81 5 51S19 6 50 6Z")
    private val eye = Path().apply { addCircle(EYE_X, EYE_Y, EYE, Path.Direction.CW) }
    private val high = path("M18 -12H82V53Q50 59.5 18 53Z")
    private val low = path("M18 112H82V52Q50 58.5 18 52Z")
    private val seam = path("M27.5 54.5Q50 60 72.5 54.5")
    private val wears = hat.parts.map { (color, shape) -> color to path(shape) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 5f
    }

    /**
     * @param size how wide the slime is, in pixels. @param color its body. @param on the lines on its body.
     */
    fun draw(canvas: Canvas, left: Float, top: Float, size: Float, color: Int, on: Int) = canvas.withTranslation(left, top) {
        scale(size / BOX, size / BOX)
        fill.color = color
        drawPath(body, fill)
        withSave {
            clipPath(eye)
            fill.color = WHITE
            drawPaint(fill)
            fill.color = BLACK
            val px = EYE_X + x * FAR
            val py = EYE_Y + y * FAR
            drawCircle(px, py, 14f, fill)
            fill.color = WHITE
            drawCircle(px + 5f, py - 5.5f, 4f, fill)
            fill.color = Ink.mix(color, on, if (smile > 0.5f) 0f else 0.2f)
            withTranslation(y = open * LOW - smile * open * SQUEEZE) { drawPath(low, fill) }
            withTranslation(y = -open * HIGH) { drawPath(high, fill) }
        }
        if (open < SHUT) {
            line.color = on
            line.alpha = (255 * (1 - open / SHUT)).toInt()
            drawPath(seam, line)
        }
        withSave {
            translate(49f, 10f)
            rotate(-6f)
            scale(0.98f, 0.98f)
            for ((c, p) in wears) {
                fill.color = c
                drawPath(p, fill)
            }
        }
    }

    companion object {
        const val BOX = 100f

        /** So far the hat stands out over the box. */
        const val ABOVE = 34f

        const val EYE_X = 50f
        const val EYE_Y = 52f
        private const val EYE = 25f

        /** How far the black of the eye goes from the middle. */
        private const val FAR = 10f
        private const val HIGH = 35f
        private const val LOW = 27f
        private const val SQUEEZE = 15f
        private const val SHUT = 0.12f
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val BLACK = 0xFF1F0D16.toInt()

        private fun path(d: String): Path = PathParser.createPathFromPathData(d)
    }
}
