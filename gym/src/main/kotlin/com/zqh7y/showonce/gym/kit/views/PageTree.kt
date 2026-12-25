package com.zqh7y.showonce.gym.kit.views

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.fill
import com.zqh7y.showonce.gym.page.touchesEdges

/** The page itself: a title bar, maybe tabs, the content, and maybe something at the bottom edge. */
internal class PageTree(private val slots: Slots) {
    private val style = slots.style
    private val group = LinearLayout(style.context)
    private val bar = LinearLayout(style.context)
    private val start = LinearLayout(style.context)
    private val title = TextView(style.context)
    private val actions = LinearLayout(style.context)
    private val tabs = LinearLayout(style.context)
    private val middle = LinearLayout(style.context)
    private val bottom = LinearLayout(style.context)
    private val startList = SlotList(slots, start)
    private val actionList = SlotList(slots, actions)
    private val tabList = SlotList(slots, tabs)
    private val bottomColumn = Column(slots, bottom)
    private var body: Body? = null

    val view: View get() = group

    init {
        group.orientation = LinearLayout.VERTICAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.minimumHeight = style.px(Measures.BAR)
        bar.setPadding(style.px(4), 0, style.px(4), 0)
        bar.addView(start)
        bar.addView(title)
        bar.addView(actions)
        title.placed(0, WRAP_CONTENT, weight = 1f, start = style.px(12), end = style.px(8))
        listOf(bar, tabs, middle, bottom).forEach { group.addView(it) }
        middle.placed(MATCH_PARENT, 0, weight = 1f)
    }

    fun show(page: Page) {
        title.named(page.titleId)
        style.write(title, TextSize.HEADING, style.look.ink)
        title.text = page.title.text
        title.maxLines = 2
        startList.show(listOfNotNull(page.start)) { _, child -> child.placed(WRAP_CONTENT, WRAP_CONTENT) }
        actionList.show(page.actions) { _, child -> child.placed(WRAP_CONTENT, WRAP_CONTENT) }
        tabs.visibility = if (page.tabs.isEmpty()) View.GONE else View.VISIBLE
        tabList.show(page.tabs) { _, child -> child.placed(0, MATCH_PARENT, weight = 1f) }
        showBody(page.body)
        showBottom(page.bottom)
    }

    private fun showBody(parts: List<Part>) {
        val old = body
        val new = old?.takeIf { it.fills == parts.fill() } ?: Body(slots, parts.fill())
        new.show(parts)
        if (new === old) return
        middle.removeAllViews()
        middle.addView(new.view, LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        body = new
    }

    private fun showBottom(part: Part?) {
        bottom.visibility = if (part == null) View.GONE else View.VISIBLE
        // Tabs reach the edge, buttons keep a distance.
        val edge = if (part?.touchesEdges() == true) 0 else style.px(Measures.SMALL_GAP)
        bottom.setPadding(0, edge, 0, edge)
        bottomColumn.show(listOfNotNull(part))
    }
}

/** The content between the bars. It scrolls as a whole, unless something in it needs all the height for itself. */
private class Body(slots: Slots, val fills: Boolean) {
    private val group = LinearLayout(slots.style.context)
    private val column = Column(slots, group)
    val view: View = if (fills) group else ScrollView(slots.style.context).also { it.addView(group) }

    init {
        slots.style.px(Measures.GAP).let { group.setPadding(0, it, 0, it) }
    }

    fun show(parts: List<Part>) = column.show(parts)
}

/** Scrolls when its content is higher than most of the screen, for dialogs with a lot of text. */
@SuppressLint("ViewConstructor") // Never comes from a layout file.
internal class MaxHeightScroll(context: Context, content: View) : ScrollView(context) {
    init {
        addView(content)
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val most = resources.displayMetrics.heightPixels * 8 / 10
        val limit = MeasureSpec.getSize(heightSpec).let { if (it == 0) most else minOf(it, most) }
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST))
    }
}
