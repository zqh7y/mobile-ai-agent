package com.zqh7y.showonce.gym.kit.canvas

import android.graphics.Canvas
import android.graphics.Rect
import androidx.core.graphics.withClip
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.drawMap

/** A thing and the part of it that can be seen. */
internal class Spot(val thing: Thing, val box: Rect)

/** Something that can be pressed: its content in the middle of its paper. */
internal class ThingCell(
    private val thing: Thing,
    private val inner: Cell,
    private val margin: Int,
    /** In pixels. Large letters may need more. */
    private val least: Int,
    private val paper: (Canvas, Rect) -> Unit = { _, _ -> },
) : Cell() {
    override fun measure(space: Int, wide: Boolean) {
        inner.measure(space - 2 * margin, wide)
        val own = inner.width + 2 * margin
        width = when {
            wide -> space
            thing.kind == Kind.ICON -> maxOf(own, least)
            else -> own
        }
        height = maxOf(least, inner.height + margin / 2)
    }

    override fun stretch(height: Int) {
        super.stretch(height)
        inner.stretch(height)
    }

    override fun place(x: Int, y: Int, clip: Rect, seen: Seen) {
        super.place(x, y, clip, seen)
        val visible = Rect(box)
        if (visible.intersect(clip)) seen.spots += Spot(thing, visible)
        // Something as tall as a letter is written from the top.
        val above = if (thing.kind == Kind.FIELD && thing.height > 100) margin / 2 else (height - inner.height) / 2
        inner.place(x + (width - inner.width) / 2, y + above, clip, seen)
    }

    override fun draw(canvas: Canvas) {
        paper(canvas, box)
        inner.draw(canvas)
    }
}

/** Makes the cells for everything pressable. */
internal class ThingCells(private val pen: Pen, private val typist: Typist) {
    private val look = pen.look

    fun of(thing: Thing): Cell = when (thing.kind) {
        Kind.BUTTON -> button(thing)
        Kind.LINK -> thing(thing, 0, words(thing.say?.text, TextSize.BODY, look.accent))
        Kind.ICON -> thing(thing, 0, sign(thing.icon, ink(thing, look.accent, look.ink, look.soft)))
        Kind.ROW, Kind.SWITCH -> row(thing)
        Kind.CHECK, Kind.RADIO -> check(thing)
        Kind.TAB -> tab(thing)
        Kind.DAY -> day(thing)
        Kind.FIELD -> field(thing)
        Kind.AREA -> thing(thing, 0, map(thing))
    }

    private fun thing(thing: Thing, margin: Int, inner: Cell, paper: (Canvas, Rect) -> Unit = { _, _ -> }) =
        ThingCell(thing, inner, pen.px(margin), pen.px(thing.height), paper)

    private fun words(text: String?, size: TextSize, color: Int, centered: Boolean = false) =
        WordsCell(pen, text.orEmpty(), size, color, centered)

    private fun sign(icon: Icon?, color: Int, size: Int = Measures.ICON) =
        DrawnCell(pen.px(size), pen.px(size)) { canvas, box -> icon?.let { pen.icon(canvas, it, color, box) } }

    private fun ink(thing: Thing, on: Int, usual: Int, off: Int) = when {
        thing.on -> on
        thing.enabled -> usual
        else -> off
    }

    private fun button(thing: Thing): Cell {
        val filled = thing.loud == Loud.FILLED
        val ink = when {
            !thing.enabled -> look.soft
            filled -> look.onAccent
            else -> look.accent
        }
        val inner = words(thing.say?.text, TextSize.BODY, ink, centered = true)
        return thing(thing, Measures.SIDE, inner) { canvas, box ->
            val paper = if (thing.enabled) look.accent else look.line
            if (filled) pen.fill(canvas, box, paper, Measures.BUTTON_CORNER)
            if (thing.loud == Loud.OUTLINED) pen.frame(canvas, box, look.soft, Measures.BUTTON_CORNER)
        }
    }

    private fun row(thing: Thing): Cell {
        val ink = if (thing.enabled) look.ink else look.soft
        val texts = listOfNotNull(
            thing.say?.let { words(it.text, TextSize.BODY, ink) },
            thing.sub?.let { words(it.text, TextSize.SMALL, look.soft) },
        )
        val gap = pen.px(Measures.SMALL_GAP)
        val icon = thing.icon?.let { sign(it, if (thing.on) look.accent else look.soft, 32) }
        val items = listOfNotNull(
            icon?.let { LineCell.Item(it) },
            LineCell.Item(
                ColumnCell(look.rtl, texts.map { ColumnCell.Item(it) }),
                before = if (icon == null) 0 else 2 * gap,
                grow = true,
            ),
            thing.side?.let { LineCell.Item(words(it.text, TextSize.SMALL, look.soft), gap) },
            if (thing.kind == Kind.SWITCH) LineCell.Item(switch(thing.on), gap) else null,
            thing.end?.let { LineCell.Item(of(it), gap) },
        )
        return thing(thing, Measures.SIDE, LineCell(look.rtl, items))
    }

    private fun switch(on: Boolean) = DrawnCell(pen.px(44), pen.px(24)) { canvas, box ->
        pen.fill(canvas, box, if (on) look.accent else look.line, corner = 12)
        val knob = Rect(box).apply { inset(pen.px(3), pen.px(3)) }
        if (on != look.rtl) knob.left = knob.right - knob.height() else knob.right = knob.left + knob.height()
        pen.fill(canvas, knob, look.page, corner = 9)
    }

    private fun check(thing: Thing): Cell {
        val round = thing.kind == Kind.RADIO
        val corner = if (round) 10 else 3
        val mark = DrawnCell(pen.px(20), pen.px(20)) { canvas, box ->
            pen.frame(canvas, box, if (thing.on) look.accent else look.soft, corner, thick = 2)
            val inner = Rect(box).apply { inset(pen.px(if (round) 5 else 2), pen.px(if (round) 5 else 2)) }
            if (thing.on && round) pen.fill(canvas, inner, look.accent, corner = 5)
            if (thing.on && !round) pen.icon(canvas, Icon.CHECK, look.accent, inner)
        }
        val text = words(thing.say?.text, TextSize.BODY, look.ink)
        val items = listOf(LineCell.Item(mark), LineCell.Item(text, pen.px(Measures.GAP), grow = true))
        return thing(thing, 0, LineCell(look.rtl, items))
    }

    private fun tab(thing: Thing): Cell {
        val ink = if (thing.on) look.accent else look.soft
        val items = listOfNotNull(
            thing.icon?.let { ColumnCell.Item(sign(it, ink), wide = false, centered = true) },
            thing.say?.let { ColumnCell.Item(words(it.text, TextSize.SMALL, ink, centered = true)) },
        )
        return thing(thing, 0, ColumnCell(look.rtl, items))
    }

    private fun day(thing: Thing): Cell {
        val ink = ink(thing, look.onAccent, look.ink, look.line)
        val icon = thing.icon
        val inner = if (icon == null) words(thing.say?.text, TextSize.BODY, ink, centered = true) else sign(icon, ink)
        return thing(thing, 0, inner) { canvas, box ->
            if (thing.on) pen.fill(canvas, box, look.accent, corner = 8)
        }
    }

    /** The text, or the hint while there is none, and a cursor when the field has it. */
    private fun field(thing: Thing): Cell {
        val typed = typist.textOf(thing)
        val shown = if (thing.password) "•".repeat(typed.length) else typed
        val text = if (typed.isEmpty()) {
            words(thing.say?.text, TextSize.BODY, look.soft)
        } else {
            words(shown + if (typist.isAt(thing.id)) "|" else "", TextSize.BODY, look.ink)
        }
        return thing(thing, Measures.SIDE, text) { canvas, box ->
            pen.frame(canvas, box, if (typist.isAt(thing.id)) look.accent else look.soft, corner = 8)
        }
    }

    private fun map(thing: Thing) = DrawnCell(null, pen.px(thing.height)) { canvas, box ->
        canvas.withClip(box) {
            translate(box.left.toFloat(), box.top.toFloat())
            val zoom = thing.value.toIntOrNull() ?: 1
            drawMap(this, box.width().toFloat(), box.height().toFloat(), look, zoom, pen.density)
        }
    }
}
