package com.zqh7y.showonce.gym.kit.views

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing

/**
 * A line with a sign, one or two texts and something at the end. In a list the list takes the touch, alone the line
 * does it itself. The switch at the end is only a picture of the state, like in the settings of Android.
 */
internal class RowSlot(private val slots: Slots, kind: Kind, private val inList: Boolean) : ThingSlot(slots, LinearLayout(slots.style.context)) {
    private val group = view as LinearLayout
    private val image = ImageView(style.context)
    private val texts = LinearLayout(style.context)
    private val title = TextView(style.context)
    private val sub = TextView(style.context)
    private val side = TextView(style.context)
    private val switch = if (kind == Kind.SWITCH) Switch(style.context) else null
    private var end: Slot? = null

    init {
        group.gravity = Gravity.CENTER_VERTICAL
        group.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        group.setPadding(style.px(Measures.SIDE), style.px(4), style.px(Measures.SIDE), style.px(4))
        texts.orientation = LinearLayout.VERTICAL
        texts.addView(title)
        texts.addView(sub)
        group.addView(image)
        group.addView(texts)
        group.addView(side)
        texts.placed(0, WRAP_CONTENT, weight = 1f)
        side.placed(WRAP_CONTENT, WRAP_CONTENT, start = style.px(Measures.SMALL_GAP))
        image.placed(WRAP_CONTENT, WRAP_CONTENT, end = style.px(Measures.SIDE))
        switch?.let {
            it.isClickable = false
            it.isFocusable = false
            group.addView(it)
            it.placed(WRAP_CONTENT, WRAP_CONTENT, start = style.px(Measures.SMALL_GAP))
        }
        if (!inList) {
            pressable()
            group.background = style.pressable()
        }
    }

    override fun draw(thing: Thing) {
        val ink = if (thing.enabled) style.look.ink else style.look.soft
        // A line that can be held takes the whole touch, and then the list would never notice a press.
        if (!inList) holdable(thing)
        group.isActivated = thing.on
        image.named(thing.rowIds.icon)
        image.setImageDrawable(
            thing.icon?.let {
                style.icon(it, if (thing.on) style.look.accent else style.look.soft, 32)
            },
        )
        image.visibility = if (thing.icon == null) View.GONE else View.VISIBLE
        title.fill(thing.say, thing.rowIds.title, TextSize.BODY, ink)
        sub.fill(thing.sub, thing.rowIds.sub, TextSize.SMALL, style.look.soft)
        side.fill(thing.side, thing.rowIds.side, TextSize.SMALL, style.look.soft)
        switch?.let {
            it.named(thing.rowIds.switch)
            it.isEnabled = thing.enabled
            it.isChecked = thing.on
        }
        showEnd(thing.end)
    }

    private fun TextView.fill(say: Say?, viewId: Int, size: TextSize, ink: Int) {
        named(viewId)
        visibility = if (say == null) View.GONE else View.VISIBLE
        style.write(this, size, ink)
        text = say?.text
    }

    private fun showEnd(thing: Thing?) {
        val old = end
        val new = thing?.let { slots.fit(old, it) }
        if (new === old) return
        old?.let { group.removeView(it.view) }
        new?.let { group.addView(it.view) }
        end = new
    }
}
