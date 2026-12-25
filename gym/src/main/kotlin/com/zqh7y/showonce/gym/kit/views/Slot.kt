package com.zqh7y.showonce.gym.kit.views

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Layers
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.page.isProgress

/** A view that shows one part of the page. It can take over the next version of it, like the views of real apps do. */
internal abstract class Slot(val view: View) {
    var shape: Any = ""

    abstract fun show(part: Part)
}

/** Makes the right slot for every part. */
internal class Slots(val style: Style, val desk: Desk) {
    /** Keeps the slot if the part still fits in, otherwise makes a new one. [inList]: the list takes the touch. */
    fun fit(old: Slot?, part: Part, inList: Boolean = false): Slot {
        val shape = shapeOf(part) to inList
        val slot = old?.takeIf { it.shape == shape } ?: make(part, inList).also { it.shape = shape }
        slot.show(part)
        return slot
    }

    private fun shapeOf(part: Part): Any = when (part) {
        is Words -> "words"
        is Picture -> if (part.isProgress) "progress" else "picture"
        is Stack -> "stack ${part.across} ${part.card}"
        is Rows -> "rows ${part.across}"
        is Pages -> "pages"
        is Layers -> "layers"
        is Thing -> part.kind
    }

    private fun make(part: Part, inList: Boolean): Slot = when (part) {
        is Words -> WordsSlot(this)

        is Picture -> if (part.isProgress) ProgressSlot(this) else PictureSlot(this)

        is Stack -> StackSlot(this, part.across, part.card)

        is Rows -> if (part.across) ShelfSlot(this) else ListSlot(this)

        is Pages -> PagesSlot(this)

        is Layers -> LayersSlot(this)

        is Thing -> when (part.kind) {
            Kind.BUTTON, Kind.LINK -> ButtonSlot(this, part.kind)
            Kind.ICON -> IconSlot(this)
            Kind.ROW, Kind.SWITCH -> RowSlot(this, part.kind, inList)
            Kind.CHECK, Kind.RADIO -> CheckSlot(this, part.kind)
            Kind.TAB -> TabSlot(this)
            Kind.FIELD -> FieldSlot(this)
            Kind.DAY -> DaySlot(this)
            Kind.AREA -> AreaSlot(this)
        }
    }
}

/** The slots of a group of views. The slot at each place stays there as long as the same kind of part comes back. */
internal class SlotList(private val slots: Slots, private val group: ViewGroup) {
    private val filled = mutableListOf<Slot>()

    fun show(parts: List<Part>, place: (i: Int, view: View) -> Unit) {
        parts.forEachIndexed { i, part ->
            val old = filled.getOrNull(i)
            val slot = slots.fit(old, part)
            if (slot !== old) {
                if (old == null) {
                    filled += slot
                } else {
                    filled[i] = slot
                    group.removeViewAt(i)
                }
                group.addView(slot.view, i)
            }
            place(i, slot.view)
        }
        while (filled.size > parts.size) {
            filled.removeAt(filled.lastIndex)
            group.removeViewAt(filled.size)
        }
    }
}

/** Sets the place of a view in a row or a column, and asks for a new layout only when it is another one. */
internal fun View.placed(width: Int, height: Int, weight: Float = 0f, start: Int = 0, top: Int = 0, end: Int = 0) {
    val old = layoutParams as? LinearLayout.LayoutParams
    val same = old != null && old.width == width && old.height == height && old.weight == weight &&
        old.marginStart == start && old.topMargin == top && old.marginEnd == end
    if (same) return
    layoutParams = LinearLayout.LayoutParams(width, height, weight).apply {
        marginStart = start
        topMargin = top
        marginEnd = end
    }
}
