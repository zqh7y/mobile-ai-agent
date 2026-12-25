package com.zqh7y.showonce.gym.kit.canvas

import android.graphics.Canvas
import android.graphics.Rect
import com.zqh7y.showonce.gym.page.Corner
import com.zqh7y.showonce.gym.page.Layers
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.page.fill
import com.zqh7y.showonce.gym.page.fills
import com.zqh7y.showonce.gym.page.gapBeside
import com.zqh7y.showonce.gym.page.gapBetween
import com.zqh7y.showonce.gym.page.isProgress
import com.zqh7y.showonce.gym.page.isWide
import com.zqh7y.showonce.gym.page.touchesEdges

/** Makes a cell for every part of a page. */
internal class Cells(private val pen: Pen, private val offsets: Offsets, typist: Typist) {
    private val look = pen.look
    private val things = ThingCells(pen, typist)

    fun of(part: Part): Cell = when (part) {
        is Words -> {
            val ink = if (part.size.sp < 16) look.soft else look.ink
            WordsCell(pen, part.say.text, part.size, ink, part.centered)
        }

        is Picture -> if (part.isProgress) progress(part) else picture(part)

        is Stack -> stack(part)

        is Rows -> if (part.across) shelf(part) else list(part)

        is Pages -> PagesCell(
            offsets,
            part,
            look.rtl,
            part.pages.mapIndexed { i, page -> body("page:${part.key}:$i", page) },
        )

        is Layers -> LayersCell(pen, part, things.of(part.base), part.corners.mapValues { of(it.value) })

        is Thing -> things.of(part)
    }

    /** Parts below each other. In a card the card already keeps the distance from the sides. */
    fun column(parts: List<Part>, inCard: Boolean = false) = ColumnCell(
        look.rtl,
        parts.mapIndexed { i, part ->
            ColumnCell.Item(
                of(part),
                top = pen.px(gapBetween(parts.getOrNull(i - 1), part)),
                edge = if (inCard || part.touchesEdges()) 0 else pen.px(Measures.SIDE),
                wide = part.isWide(),
                fills = part.fills(),
            )
        },
    )

    fun line(parts: List<Part>) = LineCell(
        look.rtl,
        parts.mapIndexed { i, part ->
            LineCell.Item(of(part), pen.px(gapBeside(parts.getOrNull(i - 1), part)), part.grow)
        },
    )

    /** The content of a page. It scrolls as a whole, unless something in it needs all the height for itself. */
    fun body(key: String, parts: List<Part>): Cell {
        val space = ColumnCell.Item(DrawnCell(null, pen.px(Measures.GAP)) { _, _ -> })
        val column = ColumnCell.Item(column(parts), fills = parts.fill())
        val padded = ColumnCell(look.rtl, listOf(space, column, space))
        return if (parts.fill()) padded else ScrollCell(offsets, key, padded)
    }

    private fun stack(stack: Stack): Cell {
        val inner = if (stack.across) line(stack.parts) else column(stack.parts, inCard = true)
        val width = stack.width?.let { pen.px(it) }
        if (!stack.card && width == null) return inner
        return PaperCell(inner, pen.px(if (stack.card) Measures.SIDE else 0), width) { canvas, box ->
            if (stack.card) pen.fill(canvas, box, look.card, Measures.CARD_CORNER)
        }
    }

    private fun list(rows: Rows): Cell {
        val items = rows.rows.map { row ->
            // A line is as wide as the list, everything else keeps its distance.
            val loose = row !is Thing
            val top = if (loose) pen.px(Measures.GAP) else 0
            ColumnCell.Item(of(row), top, edge = if (loose) pen.px(Measures.SIDE) else 0)
        }
        return ScrollCell(offsets, "rows:${rows.key}", ColumnCell(look.rtl, items), rows)
    }

    private fun shelf(rows: Rows): Cell {
        val items = rows.rows.mapIndexed { i, row -> LineCell.Item(of(row), if (i == 0) 0 else pen.px(Measures.GAP)) }
        return ShelfCell(offsets, "rows:${rows.key}", look.rtl, LineCell(look.rtl, items))
    }

    private fun picture(picture: Picture): Cell {
        val paper = if (picture.icon == null) look.line else look.card
        val size = pen.px(if (picture.height < 60) Measures.ICON else 48)
        return DrawnCell(picture.width?.let { pen.px(it) }, pen.px(picture.height)) { canvas, box ->
            pen.fill(canvas, box, paper, corner = 8)
            picture.icon?.let {
                val left = box.centerX() - size / 2
                val top = box.centerY() - size / 2
                val ink = if (picture.strong) look.ink else look.soft
                pen.icon(canvas, it, ink, Rect(left, top, left + size, top + size))
            }
        }
    }

    private fun progress(picture: Picture) = DrawnCell(null, pen.px(picture.height)) { canvas, box ->
        pen.fill(canvas, box, look.line)
        val filled = (box.width() * picture.share).toInt()
        val left = if (look.rtl) box.right - filled else box.left
        pen.fill(canvas, Rect(left, box.top, left + filled, box.bottom), look.accent)
    }
}

/** Something big with small things in its corners. */
private class LayersCell(private val pen: Pen, private val layers: Layers, private val base: Cell, corners: Map<Corner, Cell>) : Cell() {
    private val corners = corners.mapValues { (_, cell) ->
        PaperCell(cell, pen.px(4)) { canvas, box ->
            pen.fill(canvas, box, pen.look.page, corner = 8)
            pen.frame(canvas, box, pen.look.line, corner = 8)
        }
    }

    override fun measure(space: Int, wide: Boolean) {
        base.measure(space, wide = true)
        corners.values.forEach { it.measure(space, wide = false) }
        width = space
        height = base.height
        layers.height?.let { stretch(pen.px(it)) }
    }

    override fun stretch(height: Int) {
        super.stretch(height)
        base.stretch(height)
    }

    override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
        super.place(x, y, clip, seen)
        base.place(x, y, clip, seen)
        val gap = pen.px(Measures.GAP)
        for ((corner, cell) in corners) {
            val atStart = corner == Corner.TOP_START || corner == Corner.BOTTOM_START
            val atTop = corner == Corner.TOP_START || corner == Corner.TOP_END
            val left = if (atStart != pen.look.rtl) x + gap else x + width - gap - cell.width
            val top = if (atTop) y + gap else y + height - gap - cell.height
            cell.place(left, top, clip, seen)
        }
    }

    override fun draw(canvas: Canvas) {
        base.draw(canvas)
        corners.values.forEach { it.draw(canvas) }
    }
}
