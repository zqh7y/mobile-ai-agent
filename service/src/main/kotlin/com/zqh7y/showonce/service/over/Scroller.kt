package com.zqh7y.showonce.service.over

import android.annotation.SuppressLint
import android.content.Context
import android.widget.ScrollView

/** What is too long for its place can be moved up and down. The bar at its side tells that there is more. */
@SuppressLint("ViewConstructor")
internal class Scroller(context: Context) : ScrollView(context) {
    /** Never higher than this. */
    var most = Int.MAX_VALUE
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    init {
        overScrollMode = OVER_SCROLL_NEVER
        isScrollbarFadingEnabled = false
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val room = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) most else minOf(most, MeasureSpec.getSize(heightMeasureSpec))
        super.onMeasure(widthMeasureSpec, if (room == Int.MAX_VALUE) heightMeasureSpec else MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST))
    }
}
