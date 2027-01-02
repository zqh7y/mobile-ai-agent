package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.WindowKind

/** How the page lies on the glass. When a game turns it on its side, Android moves it there, and that takes its time on a busy phone. */
internal class Frame {
    private var now: Box? = null
    private var since = 0L

    /** It was turned or moved since the first look. Before that nothing is known, and nothing has to be waited for. */
    private var hasMoved = false

    /** What the game draws on. It can come later than its window, and grow once more. */
    private var surface: Box? = null

    /** A part of the page is still outside of the glass. */
    private var isOut = false

    fun look(look: Look, at: Long) {
        val s = look.screen
        val page = s.windows.firstOrNull { it.kind == WindowKind.APP && it.active } ?: s.windows.firstOrNull { it.kind == WindowKind.APP } ?: return
        val whole = Box(page.box.left, page.box.top, s.width, s.height)
        val isOther = now != null && whole != now
        if (isOther || now == null) since = at
        if (isOther) hasMoved = true
        now = whole
        val drawing = Place.surface(look)
        if (drawing != null && surface != null && drawing != surface) {
            since = at
            hasMoved = true
        }
        if (drawing != null) surface = drawing
        isOut = page.box.right > s.width || page.box.bottom > s.height
    }

    fun isTurning(at: Long): Boolean = isOut || hasMoved && at - since < SETTLES

    private companion object {
        /** So long it has to lie still. Android's own turning takes half a second on a quick phone. */
        const val SETTLES = 1_500L
    }
}
