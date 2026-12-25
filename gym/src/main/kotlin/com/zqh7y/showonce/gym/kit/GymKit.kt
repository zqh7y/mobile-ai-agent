package com.zqh7y.showonce.gym.kit

import android.graphics.Rect
import android.view.View
import android.view.Window
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Pages

/** Draws pages. A kit knows nothing about scenes and changes, it only tells the [Desk] what was touched. */
internal interface GymKit {
    val view: View

    /** Shows a page, or the next version of the page it is showing. */
    fun show(page: Page)

    /**
     * Finds what can be seen, in screen pixels, by secret id. Things that lie on top are there as a whole too, under
     * [over]. A web page needs a moment to answer.
     */
    fun boxes(done: (Map<String, Rect>) -> Unit)

    /** Puts the cursor into the first field. */
    fun focusField()

    fun close()

    companion object {
        fun over(key: String) = "over:$key"
    }
}

/** What people can do with a page. */
internal interface Desk {
    fun press(id: String)

    fun hold(id: String)

    /** Something was typed. [text] is all that stands in the field now. */
    fun type(id: String, text: String)

    fun turn(pages: Pages, to: Int)

    fun back(): Boolean

    /** A kit opened a window of its own. */
    fun opened(window: Window)
}
