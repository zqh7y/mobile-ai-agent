package com.zqh7y.showonce.gym.kit.views

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import kotlin.math.abs

/** Pages next to each other. The platform has no pager, so this is a row that always comes to rest at a page. */
internal class PagerView(context: Context) : HorizontalScrollView(context) {
    var turned: (Int) -> Unit = {}
    private val row = LinearLayout(context)
    private var open = 0
    private var flung = false

    init {
        addView(row)
        isFillViewport = true
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
    }

    fun addPage(page: View) = row.addView(page, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT))

    fun open(page: Int) {
        if (page == open) return
        open = page
        if (width > 0) smoothScrollTo(row.getChildAt(page).left, 0)
    }

    /** Every page is as wide as the pager. */
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = MeasureSpec.getSize(widthSpec)
        for (i in 0 until row.childCount) row.getChildAt(i).layoutParams.width = width
        super.onMeasure(widthSpec, heightSpec)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (changed) row.getChildAt(open)?.let { scrollTo(it.left, 0) }
    }

    @SuppressLint("ClickableViewAccessibility") // Nothing is clicked here, the finger was only lifted.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        flung = false
        val used = super.onTouchEvent(event)
        val lifted = event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL
        if (lifted && !flung) rest(nearest())
        return used
    }

    /** A quick swipe turns one page, however quick it is. */
    override fun fling(speed: Int) {
        flung = true
        val order = if (layoutDirection == LAYOUT_DIRECTION_RTL) -1 else 1
        rest((if (speed > 0) open + order else open - order).coerceIn(0, row.childCount - 1))
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val next = when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> open + 1
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> open - 1
            else -> return super.performAccessibilityAction(action, arguments)
        }
        if (next !in 0 until row.childCount) return false
        rest(next)
        return true
    }

    private fun nearest(): Int =
        (0 until row.childCount).minByOrNull { abs(row.getChildAt(it).left - scrollX) } ?: open

    private fun rest(page: Int) {
        smoothScrollTo(row.getChildAt(page).left, 0)
        if (page != open) {
            open = page
            turned(page)
        }
    }

    /** What the pager of the usual library calls itself. */
    override fun getAccessibilityClassName(): CharSequence = "androidx.viewpager.widget.ViewPager"
}
