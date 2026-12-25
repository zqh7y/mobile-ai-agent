package com.zqh7y.showonce.gym.kit.canvas

import android.graphics.Canvas
import android.graphics.Rect
import com.zqh7y.showonce.gym.kit.GymKit
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.OverStyle
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.touchesEdges

/** One page, laid out for one size of the view. It knows where everything is, because nobody else does. */
internal class Drawing(private val pen: Pen, private val cells: Cells, val page: Page, private val width: Int, private val height: Int) {
    private val screen = Rect(0, 0, width, height)
    private val root: Cell = frame()
    private val overs = page.overs.map { Cover(it) }

    /** What can be touched on every layer: 0 is the page, then what lies on top of it. */
    private var layers: List<Seen> = emptyList()

    init {
        root.measure(width, wide = true)
        root.stretch(height)
        place()
    }

    /** Everything goes to its place, again after every move of a finger. */
    fun place() {
        layers = listOf(Seen().also { root.place(0, 0, screen, it) }) + overs.map { it.place() }
    }

    fun draw(canvas: Canvas) {
        root.draw(canvas)
        overs.forEach { it.draw(canvas) }
    }

    /** What a finger would press here. */
    fun spotAt(x: Int, y: Int): Spot? = layerAt(x, y)?.spots?.lastOrNull { it.box.contains(x, y) }

    /** What a finger would move here. The innermost one that can move this way. */
    fun paneAt(x: Int, y: Int, vertical: Boolean): Pane? = layerAt(x, y)?.panes?.lastOrNull {
        it.vertical == vertical && it.max > 0 && it.box.contains(x, y)
    }

    /** The lists that show their end, or nearly. */
    fun endingLists(offsets: Offsets): List<Pane> = layers.first().panes.filter {
        it.rows?.onEnd != null && offsets[it.key] >= it.max - pen.px(200)
    }

    fun boxes(): Map<String, Rect> = buildMap {
        layers.forEach { layer -> layer.spots.forEach { put(it.thing.id, it.box) } }
        overs.forEach { put(GymKit.over(it.over.key), it.box) }
    }

    /** Nothing goes through what lies on top. What isn't covered can still be used below a short message. */
    private fun layerAt(x: Int, y: Int): Seen? {
        for (i in overs.indices.reversed()) {
            if (overs[i].box.contains(x, y)) return layers[i + 1]
            if (overs[i].over.modal) return null
        }
        return layers.first()
    }

    /** Title bar, tabs, content, and what sticks to the bottom. */
    private fun frame(): Cell {
        val edge = page.bottom?.takeUnless { it.touchesEdges() }?.let { pen.px(Measures.SMALL_GAP) } ?: 0
        val space = DrawnCell(null, edge) { _, _ -> }
        return ColumnCell(
            pen.look.rtl,
            listOfNotNull(
                ColumnCell.Item(titleBar(), edge = pen.px(4)),
                page.tabs.takeIf { it.isNotEmpty() }?.let { ColumnCell.Item(cells.line(it)) },
                ColumnCell.Item(Room(cells.body("body", page.body)), fills = true),
                ColumnCell.Item(space),
                page.bottom?.let { ColumnCell.Item(cells.column(listOf<Part>(it))) },
                ColumnCell.Item(space),
            ),
        )
    }

    private fun titleBar(): Cell {
        val title = WordsCell(pen, page.title.text, TextSize.HEADING, pen.look.ink)
        val tall = DrawnCell(0, pen.px(Measures.BAR)) { _, _ -> }
        return LineCell(
            pen.look.rtl,
            listOfNotNull(
                LineCell.Item(tall),
                page.start?.let { LineCell.Item(cells.of(it)) },
                LineCell.Item(title, before = pen.px(12), grow = true),
            ) + page.actions.map { LineCell.Item(cells.of(it)) },
        )
    }

    /** Gives the content all the room between the bars, however long it is. */
    private class Room(private val inner: Cell) : Cell() {
        override fun measure(space: Int, wide: Boolean) {
            inner.measure(space, wide)
            width = space
            height = 0
        }

        override fun stretch(height: Int) {
            super.stretch(height)
            inner.stretch(height)
        }

        override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
            super.place(x, y, clip, seen)
            inner.place(x, y, clip, seen)
        }

        override fun draw(canvas: Canvas) = inner.draw(canvas)
    }

    /** Something on top of the page. */
    private inner class Cover(val over: Over) {
        private val inner = cells.body("over:${over.key}", over.parts)
        private val margin = if (over.style == OverStyle.SHEET) 0 else pen.px(16)
        val box: Rect

        init {
            val dialog = over.style == OverStyle.DIALOG
            val wide = (width - 2 * margin).let { if (dialog) minOf(it, pen.px(340)) else it }
            inner.measure(wide, wide = true)
            inner.stretch(minOf(inner.height, height * 8 / 10))
            val left = (width - wide) / 2
            val middle = dialog || over.style == OverStyle.CARD
            val top = if (middle) (height - inner.height) / 2 else height - margin - inner.height
            box = Rect(left, top, left + wide, top + inner.height)
        }

        fun place() = Seen().also { inner.place(box.left, box.top, screen, it) }

        fun draw(canvas: Canvas) {
            val look = pen.look
            val message = over.style == OverStyle.MESSAGE
            if (!message) pen.fill(canvas, screen, look.scrim)
            pen.fill(canvas, box, if (message) look.card else look.page, corner = if (message) 8 else 20)
            if (message) pen.frame(canvas, box, look.soft, corner = 8)
            inner.draw(canvas)
        }
    }
}
