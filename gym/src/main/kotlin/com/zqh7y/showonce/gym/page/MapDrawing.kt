package com.zqh7y.showonce.gym.page

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.roundToInt

/** Draws something that looks like a city map: streets, a river, some parks. A higher [zoom] shows less of it. */
internal fun drawMap(canvas: Canvas, width: Float, height: Float, look: Look, zoom: Int, density: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = look.card
    canvas.drawRect(0f, 0f, width, height, paint)
    val block = (24 + zoom * 16) * density
    paint.color = if (look.dark) 0xFF2F4A36.toInt() else 0xFFCFE8D2.toInt()
    for (x in 0..(width / block).roundToInt()) {
        for (y in 0..(height / block).roundToInt()) {
            if ((x * 7 + y * 3) % 11 ==
                0
            ) {
                canvas.drawRect(x * block, y * block, (x + 1) * block, (y + 1) * block, paint)
            }
        }
    }
    paint.color = if (look.dark) 0xFF2B4560.toInt() else 0xFFBFDDF7.toInt()
    paint.strokeWidth = block / 2
    canvas.drawLine(0f, height * 0.7f, width, height * 0.35f, paint)
    paint.color = look.line
    paint.strokeWidth = 3 * density
    var x = block
    while (x < width) {
        canvas.drawLine(x, 0f, x, height, paint)
        x += block
    }
    var y = block
    while (y < height) {
        canvas.drawLine(0f, y, width, y, paint)
        y += block
    }
}
