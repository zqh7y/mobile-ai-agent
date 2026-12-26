package com.zqh7y.showonce.service.over

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isGone

/** Puts words next to each other and goes on in the next line when there is no more room. */
@SuppressLint("ViewConstructor")
internal class Flow(paper: Paper, gap: Float = 12f, under: Float = gap) : ViewGroup(paper.context) {
    private val gap = paper.px(gap)
    private val under = paper.px(under)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val room = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE else MeasureSpec.getSize(widthMeasureSpec)
        var wide = 0
        val high = place(room) { v, _, _ -> v.measure(MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED) }
        place(room) { v, x, _ -> wide = maxOf(wide, x + v.measuredWidth) }
        setMeasuredDimension(resolveSize(wide, widthMeasureSpec), resolveSize(high, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        place(r - l) { v, x, y ->
            val left = if (rtl) r - l - x - v.measuredWidth else x
            v.layout(left, y, left + v.measuredWidth, y + v.measuredHeight)
        }
    }

    /** Goes through all children and tells where each one belongs. Returns the height of all rows. */
    private fun place(room: Int, at: (View, Int, Int) -> Unit): Int {
        var x = 0
        var y = 0
        var row = 0
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            if (v.isGone) continue
            at(v, x, y)
            if (x > 0 && x + v.measuredWidth > room) {
                x = 0
                y += row + under
                row = 0
                at(v, x, y)
            }
            x += v.measuredWidth + gap
            row = maxOf(row, v.measuredHeight)
        }
        return y + row
    }
}
