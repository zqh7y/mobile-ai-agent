package com.zqh7y.showonce.gym.kit.views

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.core.graphics.withMatrix
import com.zqh7y.showonce.gym.page.Icon

/** A sign in one colour. */
internal class IconDrawable(icon: Icon, color: Int, private val size: Int, private val mirrored: Boolean) : Drawable() {
    private val path = icon.path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color }

    override fun draw(canvas: Canvas) {
        val scale = minOf(bounds.width(), bounds.height()) / Icon.BOX
        val matrix = Matrix()
        if (mirrored) matrix.setScale(-1f, 1f, Icon.BOX / 2, 0f)
        matrix.postScale(scale, scale)
        matrix.postTranslate(
            bounds.exactCenterX() - Icon.BOX * scale / 2,
            bounds.exactCenterY() - Icon.BOX * scale / 2,
        )
        canvas.withMatrix(matrix) { drawPath(path, paint) }
    }

    override fun getIntrinsicWidth() = size

    override fun getIntrinsicHeight() = size

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(filter: ColorFilter?) {
        paint.colorFilter = filter
    }

    @Deprecated("The system still asks for it")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
