package com.zqh7y.showonce.gym.kit.canvas

import android.content.Context
import android.graphics.Rect
import android.view.View
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.kit.GymKit
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Page

/** One view that draws everything by hand and tells nobody what it shows. */
internal class CanvasKit(context: Context, look: Look, desk: Desk) : GymKit {
    private val canvas = CanvasView(context, look, desk)

    override val view: View get() = canvas

    override fun show(page: Page) = canvas.show(page)

    override fun boxes(done: (Map<String, Rect>) -> Unit) {
        val corner = IntArray(2).also { canvas.getLocationOnScreen(it) }
        done(canvas.boxes().mapValues { (_, box) -> Rect(box).apply { offset(corner[0], corner[1]) } })
    }

    override fun focusField() = canvas.focusField()

    override fun close() = Unit
}
