package com.zqh7y.showonce.gym.kit.canvas

import android.graphics.Canvas
import android.graphics.Rect
import android.text.Layout
import androidx.core.graphics.withTranslation
import com.zqh7y.showonce.gym.page.TextSize

/** A piece of the drawing. First it finds out its size, then it gets its place, then it draws itself. In pixels. */
internal abstract class Cell {
    val box = Rect()
    var width = 0
        protected set
    var height = 0
        protected set

    /** [wide]: it takes all the [space] there is, otherwise only what it needs. */
    abstract fun measure(space: Int, wide: Boolean)

    /** Gets another height than it asked for. Only for cells that take all the room, and for what scrolls. */
    open fun stretch(height: Int) {
        this.height = height
    }

    /** Only the part inside of [clip] can be seen and touched. */
    open fun place(x: Int, y: Int, clip: Rect, seen: Seen) = box.set(x, y, x + width, y + height)

    abstract fun draw(canvas: Canvas)
}

internal class WordsCell(
    private val pen: Pen,
    private val text: String,
    private val size: TextSize,
    private val color: Int,
    private val centered: Boolean = false,
) : Cell() {
    private var layout: Layout? = null

    override fun measure(space: Int, wide: Boolean) {
        width = if (wide) space else minOf(pen.width(text, size), space)
        layout = pen.text(text, size, color, width.coerceAtLeast(0), centered).also { height = it.height }
    }

    override fun draw(canvas: Canvas) =
        canvas.withTranslation(box.left.toFloat(), box.top.toFloat()) { layout?.draw(this) }
}

/** Something that is only drawn: a picture, a sign, a switch. Without [fixed] it is as wide as there is room. */
internal class DrawnCell(private val fixed: Int?, private val tall: Int, private val paint: (Canvas, Rect) -> Unit) : Cell() {
    override fun measure(space: Int, wide: Boolean) {
        width = fixed ?: space
        height = tall
    }

    override fun draw(canvas: Canvas) = paint(canvas, box)
}

/** Cells below each other. */
internal class ColumnCell(private val rtl: Boolean, private val items: List<Item>) : Cell() {
    /** [top] is the distance from the item above, [edge] the one from the sides. */
    class Item(val cell: Cell, val top: Int = 0, val edge: Int = 0, val wide: Boolean = true, val fills: Boolean = false, val centered: Boolean = false)

    override fun measure(space: Int, wide: Boolean) {
        items.forEach { it.cell.measure(space - 2 * it.edge, it.wide && wide) }
        width = if (wide) space else items.maxOfOrNull { it.cell.width + 2 * it.edge } ?: 0
        height = items.sumOf { it.top + it.cell.height }
    }

    /** The items that take all the room share what the others leave. */
    override fun stretch(height: Int) {
        super.stretch(height)
        val fillers = items.filter { it.fills }
        val others = items.sumOf { it.top + if (it.fills) 0 else it.cell.height }
        fillers.forEach { it.cell.stretch(((height - others) / fillers.size).coerceAtLeast(0)) }
    }

    override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
        super.place(x, y, clip, seen)
        var top = y
        for (item in items) {
            top += item.top
            val left = when {
                item.centered -> x + (width - item.cell.width) / 2
                rtl -> x + width - item.edge - item.cell.width
                else -> x + item.edge
            }
            item.cell.place(left, top, clip, seen)
            top += item.cell.height
        }
    }

    override fun draw(canvas: Canvas) = items.forEach { it.cell.draw(canvas) }
}

/** Cells next to each other, all in the middle of the line. */
internal class LineCell(private val rtl: Boolean, private val items: List<Item>) : Cell() {
    class Item(val cell: Cell, val before: Int = 0, val grow: Boolean = false)

    override fun measure(space: Int, wide: Boolean) {
        val (growing, others) = items.partition { it.grow }
        others.forEach { it.cell.measure(space, wide = false) }
        val used = items.sumOf { it.before } + others.sumOf { it.cell.width }
        growing.forEach { it.cell.measure(((space - used) / growing.size).coerceAtLeast(0), wide = true) }
        width = if (wide || growing.isNotEmpty()) space else used
        height = items.maxOfOrNull { it.cell.height } ?: 0
    }

    override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
        super.place(x, y, clip, seen)
        var at = 0
        for (item in items) {
            at += item.before
            val left = if (rtl) x + width - at - item.cell.width else x + at
            item.cell.place(left, y + (height - item.cell.height) / 2, clip, seen)
            at += item.cell.width
        }
    }

    override fun draw(canvas: Canvas) = items.forEach { it.cell.draw(canvas) }
}

/** Something with a margin and a paper behind it. */
internal class PaperCell(
    private val inner: Cell,
    private val margin: Int,
    /** Null means as wide as there is room. */
    private val fixed: Int? = null,
    private val paper: (Canvas, Rect) -> Unit,
) : Cell() {
    override fun measure(space: Int, wide: Boolean) {
        val room = fixed ?: space
        inner.measure(room - 2 * margin, wide || fixed != null)
        width = if (wide || fixed != null) room else inner.width + 2 * margin
        height = inner.height + 2 * margin
    }

    override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
        super.place(x, y, clip, seen)
        inner.place(x + margin, y + margin, clip, seen)
    }

    override fun draw(canvas: Canvas) {
        paper(canvas, box)
        inner.draw(canvas)
    }
}
