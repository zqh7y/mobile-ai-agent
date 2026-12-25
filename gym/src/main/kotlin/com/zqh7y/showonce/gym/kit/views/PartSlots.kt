package com.zqh7y.showonce.gym.kit.views

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.zqh7y.showonce.gym.page.Corner
import com.zqh7y.showonce.gym.page.Layers
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.page.fills
import com.zqh7y.showonce.gym.page.gapBeside
import com.zqh7y.showonce.gym.page.gapBetween
import com.zqh7y.showonce.gym.page.isWide
import com.zqh7y.showonce.gym.page.touchesEdges
import kotlin.math.roundToInt

/** Zero means the app gave no id. */
internal fun View.named(viewId: Int) {
    id = if (viewId == 0) View.NO_ID else viewId
}

internal class WordsSlot(slots: Slots) : Slot(TextView(slots.style.context)) {
    private val style = slots.style
    private val text = view as TextView

    override fun show(part: Part) {
        part as Words
        view.named(part.viewId)
        style.write(text, part.size, if (part.size.sp < 16) style.look.soft else style.look.ink)
        text.gravity = if (part.centered) Gravity.CENTER_HORIZONTAL else Gravity.START
        if (text.text.toString() != part.say.text) text.text = part.say.text
    }
}

internal class PictureSlot(slots: Slots) : Slot(ImageView(slots.style.context)) {
    private val style = slots.style
    private val image = view as ImageView

    override fun show(part: Part) {
        part as Picture
        val ink = if (part.strong) style.look.ink else style.look.soft
        image.background = style.shape(if (part.icon == null) style.look.line else style.look.card, corner = 8)
        image.scaleType = ImageView.ScaleType.CENTER
        image.setImageDrawable(part.icon?.let { style.icon(it, ink, if (part.height < 60) Measures.ICON else 48) })
        image.contentDescription = part.description?.text
        image.minimumHeight = style.px(part.height)
        part.width?.let { image.minimumWidth = style.px(it) }
    }
}

internal class ProgressSlot(slots: Slots) : Slot(ProgressBar(slots.style.context, null, android.R.attr.progressBarStyleHorizontal)) {
    override fun show(part: Part) {
        view as ProgressBar
        view.max = 1_000
        view.progress = ((part as Picture).share * 1_000).roundToInt()
    }
}

/** Parts below each other. [inCard] means that the card already keeps the distance from the sides. */
internal class Column(private val slots: Slots, private val group: LinearLayout, private val inCard: Boolean = false) {
    private val list = SlotList(slots, group)

    init {
        group.orientation = LinearLayout.VERTICAL
    }

    fun show(parts: List<Part>) = list.show(parts) { i, view ->
        val part = parts[i]
        val side = if (inCard || part.touchesEdges()) 0 else slots.style.px(Measures.SIDE)
        view.placed(
            width = widthOf(slots.style, part),
            height = if (part.fills()) 0 else WRAP_CONTENT,
            weight = if (part.fills()) 1f else 0f,
            start = side,
            top = slots.style.px(gapBetween(parts.getOrNull(i - 1), part)),
            end = side,
        )
    }
}

private fun widthOf(style: Style, part: Part): Int = when {
    part.isWide() -> MATCH_PARENT
    part is Stack && part.width != null -> style.px(part.width)
    part is Picture && part.width != null -> style.px(part.width)
    else -> WRAP_CONTENT
}

internal class StackSlot(private val slots: Slots, across: Boolean, card: Boolean) : Slot(LinearLayout(slots.style.context)) {
    private val group = view as LinearLayout
    private val column = if (across) null else Column(slots, group, inCard = true)
    private val row = if (across) SlotList(slots, group) else null

    init {
        group.isBaselineAligned = false
        group.gravity = if (across) Gravity.CENTER_VERTICAL else Gravity.TOP
        if (card) {
            group.background = slots.style.card()
            slots.style.px(Measures.SIDE).let { group.setPadding(it, it, it, it) }
        }
    }

    override fun show(part: Part) {
        part as Stack
        view.named(part.viewId)
        column?.show(part.parts)
        row?.show(part.parts) { i, child ->
            val piece = part.parts[i]
            child.placed(
                width = if (piece.grow) 0 else widthBeside(piece),
                height = WRAP_CONTENT,
                weight = if (piece.grow) 1f else 0f,
                start = slots.style.px(gapBeside(part.parts.getOrNull(i - 1), piece)),
            )
        }
    }

    /** Next to others only what has a width of its own keeps it. */
    private fun widthBeside(part: Part) = widthOf(slots.style, part).let {
        if (it ==
            MATCH_PARENT
        ) {
            WRAP_CONTENT
        } else {
            it
        }
    }
}

/** A map with small things in its corners. */
internal class LayersSlot(private val slots: Slots) : Slot(FrameLayout(slots.style.context)) {
    private val group = view as FrameLayout
    private var base: Slot? = null
    private val corners = mutableMapOf<Corner, Pair<FrameLayout, Slot>>()

    override fun show(part: Part) {
        part as Layers
        val new = slots.fit(base, part.base)
        if (new !== base) {
            base?.let { group.removeView(it.view) }
            group.addView(new.view, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            base = new
        }
        new.view.minimumHeight = slots.style.px(part.height ?: 0)
        for (corner in Corner.entries) {
            val wanted = part.corners[corner]
            val (frame, slot) = corners[corner] ?: (null to null)
            if (wanted == null) {
                frame?.let { group.removeView(it) }
                corners -= corner
            } else {
                corners[corner] = show(corner, wanted, frame, slot)
            }
        }
    }

    private fun show(corner: Corner, part: Part, frame: FrameLayout?, slot: Slot?): Pair<FrameLayout, Slot> {
        val plate = frame ?: FrameLayout(slots.style.context).also {
            it.background = slots.style.shape(slots.style.look.page, corner = 8, line = slots.style.look.line)
            slots.style.px(4).let { edge -> it.setPadding(edge, edge, edge, edge) }
            group.addView(it, at(corner))
        }
        val new = slots.fit(slot, part)
        if (new !== slot) {
            plate.removeAllViews()
            plate.addView(new.view, ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }
        return plate to new
    }

    private fun at(corner: Corner) = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
        val vertical = if (corner == Corner.TOP_START || corner == Corner.TOP_END) Gravity.TOP else Gravity.BOTTOM
        val side = if (corner == Corner.TOP_START || corner == Corner.BOTTOM_START) Gravity.START else Gravity.END
        gravity = vertical or side
        slots.style.px(Measures.GAP).let { setMargins(it, it, it, it) }
    }
}
