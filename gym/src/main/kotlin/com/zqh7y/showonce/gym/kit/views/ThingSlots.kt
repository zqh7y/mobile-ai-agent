package com.zqh7y.showonce.gym.kit.views

import android.annotation.SuppressLint
import android.text.TextUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.stage.GymLog

/**
 * A view that can be pressed. The secret id is kept in a tag, which stays inside this app: accessibility services see
 * the text, the description and the view id, but never the tags of a view.
 */
internal abstract class ThingSlot(slots: Slots, view: View) : Slot(view) {
    protected val style: Style = slots.style
    protected val desk: Desk = slots.desk
    protected var id = ""
        private set

    final override fun show(part: Part) {
        part as Thing
        id = part.id
        view.setTag(R.id.gym_thing, part.id)
        view.named(part.viewId)
        view.isEnabled = part.enabled
        view.contentDescription = part.description?.text
        view.minimumHeight = style.px(part.height)
        draw(part)
    }

    abstract fun draw(thing: Thing)

    protected fun pressable() = view.setOnClickListener { desk.press(id) }

    protected fun holdable(thing: Thing) {
        if (thing.hold == null) return
        view.setOnLongClickListener {
            desk.hold(id)
            true
        }
    }
}

/** Buttons with words, and links. */
internal class ButtonSlot(slots: Slots, private val kind: Kind) :
    ThingSlot(
        slots,
        if (kind == Kind.LINK) TextView(slots.style.context) else Button(slots.style.context, null, 0),
    ) {
    private val button = view as TextView

    init {
        pressable()
        button.gravity = if (kind == Kind.LINK) Gravity.CENTER_VERTICAL else Gravity.CENTER
    }

    override fun draw(thing: Thing) {
        val loud = if (kind == Kind.LINK) Loud.QUIET else thing.loud
        button.minHeight = style.px(thing.height)
        style.write(button, TextSize.BODY, style.buttonInk(loud, thing.enabled))
        button.background = if (kind == Kind.LINK) style.pressable() else style.button(loud, thing.enabled)
        button.setPadding(style.px(if (kind == Kind.LINK) 0 else Measures.SIDE), 0, style.px(Measures.SIDE), 0)
        button.text = thing.say?.text
    }
}

internal class IconSlot(slots: Slots) : ThingSlot(slots, ImageButton(slots.style.context, null, 0)) {
    private val button = view as ImageButton

    init {
        pressable()
        button.scaleType = ImageView.ScaleType.CENTER
    }

    override fun draw(thing: Thing) {
        val ink = if (thing.on) {
            style.look.accent
        } else if (thing.enabled) {
            style.look.ink
        } else {
            style.look.soft
        }
        button.minimumWidth = style.px(thing.height)
        button.background = style.pressable(corner = thing.height / 2)
        button.setImageDrawable(thing.icon?.let { style.icon(it, ink) })
        // Next to others in a line of a list it must not take the touch away from the line.
        button.isFocusable = false
    }
}

/** A day of a calendar: a number, and a description that says more. */
internal class DaySlot(slots: Slots) : ThingSlot(slots, TextView(slots.style.context)) {
    private val text = view as TextView

    init {
        pressable()
        text.gravity = Gravity.CENTER
    }

    override fun draw(thing: Thing) {
        val ink = if (thing.on) {
            style.look.onAccent
        } else if (thing.enabled) {
            style.look.ink
        } else {
            style.look.line
        }
        style.write(text, TextSize.BODY, ink)
        text.minHeight = style.px(thing.height)
        text.isSelected = thing.on
        text.background = style.pressable(if (thing.on) style.look.accent else 0, corner = 8)
        text.text = thing.say?.text
        text.setCompoundDrawablesRelativeWithIntrinsicBounds(null, thing.icon?.let { style.icon(it, ink) }, null, null)
    }
}

internal class CheckSlot(slots: Slots, kind: Kind) :
    ThingSlot(
        slots,
        if (kind == Kind.CHECK) CheckBox(slots.style.context) else RadioButton(slots.style.context),
    ) {
    private val box = view as CompoundButton

    init {
        pressable()
    }

    override fun draw(thing: Thing) {
        style.write(box, TextSize.BODY, style.look.ink)
        box.text = thing.say?.text
        box.isChecked = thing.on
    }
}

internal class TabSlot(slots: Slots) : ThingSlot(slots, LinearLayout(slots.style.context)) {
    private val group = view as LinearLayout
    private val image = ImageView(style.context)
    private val text = TextView(style.context)

    init {
        pressable()
        group.orientation = LinearLayout.VERTICAL
        group.gravity = Gravity.CENTER
        group.addView(image, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        group.addView(text, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        text.isSingleLine = true
        text.ellipsize = TextUtils.TruncateAt.END
    }

    override fun draw(thing: Thing) {
        val ink = if (thing.on) style.look.accent else style.look.soft
        group.isSelected = thing.on
        group.background = style.pressable()
        style.write(text, TextSize.SMALL, ink)
        text.text = thing.say?.text
        image.setImageDrawable(thing.icon?.let { style.icon(it, ink) })
        image.visibility = if (thing.icon == null) View.GONE else View.VISIBLE
    }
}

/** A drawn map. It says nothing about itself. */
internal class AreaSlot(slots: Slots) : ThingSlot(slots, MapView(slots.style)) {
    init {
        pressable()
        listenForTwo()
    }

    /** Two quick presses, as on every map. Each of them is a press as well. */
    @SuppressLint("ClickableViewAccessibility")
    private fun listenForTwo() {
        val listener = object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                GymLog.tell("press", "id" to "map.twice")
                return true
            }
        }
        val fingers = GestureDetector(view.context, listener)
        view.setOnTouchListener { _, e ->
            fingers.onTouchEvent(e)
            false
        }
    }

    override fun draw(thing: Thing) = (view as MapView).zoom(thing.value.toIntOrNull() ?: 1)
}
