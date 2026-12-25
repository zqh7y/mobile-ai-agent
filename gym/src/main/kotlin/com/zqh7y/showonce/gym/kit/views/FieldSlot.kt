package com.zqh7y.showonce.gym.kit.views

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.EditText
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import kotlin.math.abs

/** A text field. The hint says what belongs in, there is no label next to it. */
internal class FieldSlot(slots: Slots) : ThingSlot(slots, PressableEditText(slots.style.context)) {
    private val field = view as PressableEditText

    /**
     * Text that comes from the page and not from a finger is nothing to tell. Nor is it when Android writes the same
     * text again, which it does whenever the type of a field changes.
     */
    private var filling = false

    init {
        field.pressed = { desk.press(id) }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(text: Editable) {
                if (!filling) desk.type(id, text.toString())
            }
        })
        val side = style.px(Measures.SIDE)
        field.setPadding(side, style.px(8), side, style.px(8))
        field.background = style.shape(style.look.page, corner = 8, line = style.look.soft)
    }

    override fun draw(thing: Thing) {
        filling = true
        fill(thing)
        filling = false
    }

    private fun fill(thing: Thing) {
        val tall = thing.height > 100
        val kind =
            if (thing.password) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        val lines = if (tall) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0
        val type = InputType.TYPE_CLASS_TEXT or kind or lines
        // Setting the same type again would reset the keyboard while somebody types.
        if (field.inputType != type) field.inputType = type
        field.gravity = Gravity.START or if (tall) Gravity.TOP else Gravity.CENTER_VERTICAL
        style.write(field, TextSize.BODY, style.look.ink)
        field.setHintTextColor(style.look.soft)
        field.hint = thing.say?.text
        if (field.text.toString() != thing.value) field.setText(thing.value)
    }
}

/** Tells every press, also the first one that only moves the cursor into the field. */
internal class PressableEditText(context: Context) : EditText(context, null, 0) {
    var pressed: () -> Unit = {}
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = true
        isCursorVisible = true
    }

    @SuppressLint("ClickableViewAccessibility") // The click for accessibility services is handled below.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = event.x
            downY = event.y
        }
        val still = abs(event.x - downX) <= slop && abs(event.y - downY) <= slop
        if (event.actionMasked == MotionEvent.ACTION_UP && still && isEnabled) pressed()
        return super.onTouchEvent(event)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        if (action == AccessibilityNodeInfo.ACTION_CLICK && isEnabled) pressed()
        return super.performAccessibilityAction(action, arguments)
    }
}
