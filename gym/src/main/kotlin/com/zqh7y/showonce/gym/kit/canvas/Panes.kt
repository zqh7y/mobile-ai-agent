package com.zqh7y.showonce.gym.kit.canvas

import android.graphics.Canvas
import android.graphics.Rect
import androidx.core.graphics.withClip
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Rows

/** A window onto something longer. It moves when a finger drags it. */
internal class Pane(
    val key: String,
    val box: Rect,
    val vertical: Boolean,
    /** How far it can move. */
    val max: Int,
    /** The other way round: a chat that starts at its end, or a shelf that starts at the right. */
    val backwards: Boolean = false,
    /** Set when it doesn't stop anywhere but at the next page. */
    val pages: Pages? = null,
    val rows: Rows? = null,
)

/** How far every pane was moved. */
internal class Offsets {
    private val all = mutableMapOf<String, Int>()

    operator fun get(key: String): Int = all[key] ?: 0

    operator fun set(key: String, value: Int) {
        all[key] = value
    }

    fun clear() = all.clear()
}

/** Everything that can be touched, in the order it was drawn. */
internal class Seen {
    val panes = mutableListOf<Pane>()
    val spots = mutableListOf<Spot>()
}

/** Scrolls up and down. */
internal class ScrollCell(private val offsets: Offsets, private val key: String, private val inner: Cell, private val rows: Rows? = null) : Cell() {
    private val window = Rect()

    override fun measure(space: Int, wide: Boolean) {
        inner.measure(space, wide = true)
        width = space
        height = inner.height
    }

    override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
        super.place(x, y, clip, seen)
        val fromEnd = rows?.fromEnd == true
        val max = (inner.height - height).coerceAtLeast(0)
        val offset = offsets[key].coerceIn(0, max)
        window.set(box)
        if (!window.intersect(clip)) window.setEmpty()
        seen.panes += Pane(key, Rect(window), vertical = true, max, backwards = fromEnd, rows = rows)
        // The end of a short chat is at the bottom too.
        val top = if (fromEnd) y + height - inner.height + offset else y - offset
        inner.place(x, top, Rect(window), seen)
    }

    override fun draw(canvas: Canvas) = canvas.withClip(window) { inner.draw(this) }
}

/** Cards next to each other that scroll sideways. */
internal class ShelfCell(private val offsets: Offsets, private val key: String, private val rtl: Boolean, private val inner: Cell) : Cell() {
    private val window = Rect()

    override fun measure(space: Int, wide: Boolean) {
        // As long as it wants to be.
        inner.measure(space, wide = false)
        width = space
        height = inner.height
    }

    override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
        super.place(x, y, clip, seen)
        val max = (inner.width - width).coerceAtLeast(0)
        val offset = offsets[key].coerceIn(0, max)
        window.set(box)
        if (!window.intersect(clip)) window.setEmpty()
        seen.panes += Pane(key, Rect(window), vertical = false, max, backwards = rtl)
        inner.place(if (rtl) x + width - inner.width + offset else x - offset, y, Rect(window), seen)
    }

    override fun draw(canvas: Canvas) = canvas.withClip(window) { inner.draw(this) }
}

/** Pages side by side. Only the open one and what the finger pulls into view is there. */
internal class PagesCell(private val offsets: Offsets, private val pages: Pages, private val rtl: Boolean, private val inner: List<Cell>) : Cell() {
    private val window = Rect()

    override fun measure(space: Int, wide: Boolean) {
        inner.forEach { it.measure(space, wide = true) }
        width = space
        height = inner.maxOfOrNull { it.height } ?: 0
    }

    override fun stretch(height: Int) {
        super.stretch(height)
        inner.forEach { it.stretch(height) }
    }

    override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
        super.place(x, y, clip, seen)
        window.set(box)
        if (!window.intersect(clip)) window.setEmpty()
        val key = "pages:${pages.key}"
        seen.panes += Pane(key, Rect(window), vertical = false, max = width, backwards = rtl, pages = pages)
        inner.forEachIndexed { i, cell ->
            val ahead = (i - pages.open) * width - offsets[key]
            cell.place(if (rtl) x - ahead else x + ahead, y, Rect(window), seen)
        }
    }

    override fun draw(canvas: Canvas) = canvas.withClip(window) {
        inner.forEach { if (Rect.intersects(it.box, window)) it.draw(this) }
    }
}
