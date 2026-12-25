package com.zqh7y.showonce.gym.kit.views

import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing

/** A list the classic way: the list itself takes the touch and tells which row it was. */
internal class ListSlot(private val slots: Slots) : Slot(ListView(slots.style.context)) {
    private val list = view as ListView
    private var shown: Rows? = null
    private val adapter = Adapter()

    init {
        list.divider = null
        list.adapter = adapter
        list.setOnItemClickListener { _, _, i, _ -> thing(i)?.let { slots.desk.press(it.id) } }
        list.setOnItemLongClickListener { _, _, i, _ ->
            val held = thing(i)?.takeIf { it.hold != null }
            held?.let { slots.desk.hold(it.id) }
            held != null
        }
        list.setOnScrollListener(EndListener())
    }

    private fun thing(i: Int): Thing? = shown?.rows?.getOrNull(i) as? Thing

    override fun show(part: Part) {
        part as Rows
        val first = shown == null
        val longer = part.rows.size > (shown?.rows?.size ?: 0)
        shown = part
        list.named(part.viewId)
        list.isStackFromBottom = part.fromEnd
        adapter.notifyDataSetChanged()
        // A new message comes into view, like in every chat.
        if (part.fromEnd && !first && longer) list.setSelection(part.rows.lastIndex)
    }

    private inner class Adapter : BaseAdapter() {
        override fun getCount() = shown?.rows?.size ?: 0

        override fun getItem(i: Int): Any? = shown?.rows?.getOrNull(i)

        override fun getItemId(i: Int) = i.toLong()

        override fun areAllItemsEnabled() = false

        override fun isEnabled(i: Int) = thing(i)?.enabled == true

        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val slot = old?.getTag(R.id.gym_slot) as? RowFrame ?: RowFrame(slots)
            shown?.rows?.getOrNull(i)?.let { slot.show(it) }
            return slot.frame
        }
    }

    private inner class EndListener : AbsListView.OnScrollListener {
        override fun onScrollStateChanged(view: AbsListView, state: Int) = Unit

        override fun onScroll(view: AbsListView, first: Int, visible: Int, total: Int) {
            val rows = shown ?: return
            if (visible > 0 && first + visible >= total - 1) rows.onEnd?.let { view.post(it) }
        }
    }
}

/** One line of a list. Lines that are a single thing are that thing, others keep their distance from the edges. */
private class RowFrame(private val slots: Slots) {
    val frame = FrameLayout(slots.style.context).also { it.setTag(R.id.gym_slot, this) }
    private var slot: Slot? = null

    fun show(part: Part) {
        val new = slots.fit(slot, part, inList = true)
        if (new !== slot) {
            frame.removeAllViews()
            frame.addView(new.view, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            slot = new
        }
        val side = if (part is Thing) 0 else slots.style.px(Measures.SIDE)
        val gap = if (part is Thing) 0 else slots.style.px(Measures.GAP / 2)
        frame.setPadding(side, gap, side, gap)
    }
}

/** A list that scrolls sideways. */
internal class ShelfSlot(private val slots: Slots) : Slot(HorizontalScrollView(slots.style.context)) {
    private val row = LinearLayout(slots.style.context)
    private val list = SlotList(slots, row)

    init {
        view as HorizontalScrollView
        view.addView(row)
        view.isHorizontalScrollBarEnabled = false
    }

    override fun show(part: Part) {
        part as Rows
        view.named(part.viewId)
        list.show(part.rows) { i, child ->
            val width = (part.rows[i] as? Stack)?.width?.let { slots.style.px(it) }
            child.placed(width ?: WRAP_CONTENT, WRAP_CONTENT, start = if (i == 0) 0 else slots.style.px(Measures.GAP))
        }
    }
}

/** Pages that a swipe turns. Each of them scrolls by itself. */
internal class PagesSlot(private val slots: Slots) : Slot(PagerView(slots.style.context)) {
    private val pager = view as PagerView
    private val columns = mutableListOf<Column>()

    override fun show(part: Part) {
        part as Pages
        view.named(part.viewId)
        while (columns.size < part.pages.size) {
            val group = LinearLayout(slots.style.context)
            slots.style.px(Measures.GAP).let { group.setPadding(0, it, 0, it) }
            columns += Column(slots, group)
            pager.addPage(ScrollView(slots.style.context).also { it.addView(group) })
        }
        part.pages.forEachIndexed { i, page -> columns[i].show(page) }
        pager.turned = { slots.desk.turn(part, it) }
        pager.open(part.open)
    }
}
