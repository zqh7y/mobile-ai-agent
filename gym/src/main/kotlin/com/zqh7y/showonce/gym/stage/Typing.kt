package com.zqh7y.showonce.gym.stage

import android.os.Handler

/** Waits until nobody types any more, so that the log has one line per text and not one per letter. */
internal class Typing(private val handler: Handler, private val done: (id: String, text: String) -> Unit) {
    private var id: String? = null
    private var text = ""
    private val settle = Runnable { flush() }

    fun changed(id: String, text: String) {
        if (id != this.id) flush()
        this.id = id
        this.text = text
        handler.removeCallbacks(settle)
        handler.postDelayed(settle, SETTLES)
    }

    /** Something else happens now, so the text is finished. */
    fun flush() {
        handler.removeCallbacks(settle)
        val finished = id ?: return
        id = null
        done(finished, text)
    }

    private companion object {
        const val SETTLES = 300L
    }
}
