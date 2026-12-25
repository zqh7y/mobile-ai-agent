package com.zqh7y.showonce.gym.kit.canvas

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.text.Spanned
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import com.zqh7y.showonce.gym.page.Thing

/** Holds the text of the field that has the cursor, and takes what keyboards write into it. */
internal class Typist(private val context: Context, private val typed: (id: String, text: String) -> Unit) {
    private val text: Editable = Editable.Factory.getInstance().newEditable("")
    private var at: Thing? = null
    private var told = ""

    init {
        // Keyboards have many ways to write something. Watching the text itself notices all of them.
        text.setSpan(Watcher(), 0, 0, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
    }

    val isOpen: Boolean get() = at != null

    fun isAt(id: String): Boolean = at?.id == id

    fun textOf(thing: Thing): String = if (isAt(thing.id)) text.toString() else thing.value

    /** Puts the cursor into a field. */
    fun open(thing: Thing, view: View) {
        if (!isAt(thing.id)) {
            at = thing
            fill(thing.value)
            keyboard()?.restartInput(view)
        }
        view.requestFocus()
        keyboard()?.showSoftInput(view, 0)
    }

    /** The page is new. The field may have another text now, or it may be gone. */
    fun follow(things: List<Thing>, view: View) {
        val id = at?.id ?: return
        val now = things.firstOrNull { it.id == id }
        at = now
        if (now == null) {
            keyboard()?.hideSoftInputFromWindow(view.windowToken, 0)
        } else if (now.value != text.toString()) {
            fill(now.value)
            keyboard()?.restartInput(view)
        }
    }

    fun connect(view: View, info: EditorInfo): InputConnection? {
        val thing = at ?: return null
        val kind = if (thing.password) InputType.TYPE_TEXT_VARIATION_PASSWORD else 0
        info.inputType = InputType.TYPE_CLASS_TEXT or kind
        info.initialSelStart = text.length
        info.initialSelEnd = text.length
        return Connection(view)
    }

    /** Real keys, and `adb shell input text`. */
    fun key(event: KeyEvent): Boolean {
        if (!isOpen) return false
        val letter = event.unicodeChar
        when {
            event.keyCode == KeyEvent.KEYCODE_DEL -> if (text.isNotEmpty()) text.delete(text.length - 1, text.length)
            letter == 0 || Character.isISOControl(letter) -> return false
            else -> text.append(letter.toChar())
        }
        return true
    }

    /** The app itself changes the text. Nobody typed that. */
    private fun fill(value: String) {
        told = value
        text.replace(0, text.length, value)
        Selection.setSelection(text, text.length)
    }

    private fun keyboard(): InputMethodManager? = context.getSystemService(InputMethodManager::class.java)

    private inner class Connection(view: View) : BaseInputConnection(view, true) {
        override fun getEditable(): Editable = text
    }

    private inner class Watcher : TextWatcher {
        override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit

        override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit

        override fun afterTextChanged(text: Editable) {
            val now = text.toString()
            val id = at?.id
            if (now == told || id == null) return
            told = now
            typed(id, now)
        }
    }
}
