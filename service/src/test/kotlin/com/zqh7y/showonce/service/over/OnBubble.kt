package com.zqh7y.showonce.service.over

import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import com.zqh7y.showonce.model.Box

/** What somebody finds on the bubble: only what can be seen counts. */
internal val Overlays.bubbles: List<BubbleView> get() = views.filterIsInstance<BubbleView>()

/** This view and everything in it that isn't hidden. */
internal fun View.seen(): List<View> = when {
    visibility != View.VISIBLE -> emptyList()
    this is ViewGroup -> listOf(this) + (0 until childCount).flatMap { getChildAt(it).seen() }
    else -> listOf(this)
}

internal fun View.said(): List<String> = seen().filterIsInstance<TextView>().map { it.text.toString() }.filter { it.isNotEmpty() }

/** Something to press, by its word or by what TalkBack calls it. */
internal fun View.button(word: String): View? =
    seen().firstOrNull { it.isClickable && (it.contentDescription?.toString() == word || (it as? TextView)?.text?.toString() == word) }

/** Where it lies on the phone, whether Android has laid it out already or not. */
internal fun Overlays.placeOf(v: View): Box {
    val area = area()
    v.measure(View.MeasureSpec.makeMeasureSpec(area.width, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(area.height, View.MeasureSpec.AT_MOST))
    val p = v.layoutParams as WindowManager.LayoutParams
    return Box(p.x, p.y, p.x + v.measuredWidth, p.y + v.measuredHeight)
}
