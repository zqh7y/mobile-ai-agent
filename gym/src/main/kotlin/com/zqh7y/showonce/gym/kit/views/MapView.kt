package com.zqh7y.showonce.gym.kit.views

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.view.View
import com.zqh7y.showonce.gym.page.drawMap

@SuppressLint("ViewConstructor") // Never comes from a layout file.
internal class MapView(private val style: Style) : View(style.context) {
    private var zoom = 1

    fun zoom(new: Int) {
        zoom = new
        invalidate()
    }

    override fun onDraw(canvas: Canvas) =
        drawMap(canvas, width.toFloat(), height.toFloat(), style.look, zoom, style.density)
}
