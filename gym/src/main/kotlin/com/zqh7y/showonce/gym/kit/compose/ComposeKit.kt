package com.zqh7y.showonce.gym.kit.compose

import android.content.Context
import android.graphics.Rect
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.kit.GymKit
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Page

/** Jetpack Compose, only foundation. [tellsTags]: this app lets accessibility services read its test tags as ids. */
internal class ComposeKit(context: Context, look: Look, desk: Desk, tellsTags: Boolean) : GymKit {
    private val seen = Seen()
    private val ui = Ui(context.resources, look, desk, seen, tellsTags)
    private var shown by mutableStateOf<Shown?>(null)
    private var focus by mutableStateOf<String?>(null)

    override val view: View = ComposeView(context).apply {
        setContent { shown?.let { GymPage(ui, it, focus) } }
    }

    override fun show(page: Page) {
        shown = Shown(page, (shown?.version ?: 0) + 1)
    }

    override fun boxes(done: (Map<String, Rect>) -> Unit) = done(seen.boxes())

    override fun focusField() {
        focus = shown?.page?.things()?.firstOrNull { (thing, _) -> thing.kind == Kind.FIELD }?.first?.id
    }

    override fun close() {
        // Closes the dialogs too, they are part of the composition.
        shown = null
        (view as ComposeView).disposeComposition()
    }
}

/** A page and how many there were before it, so that fields notice when they are filled again. */
internal class Shown(val page: Page, val version: Int)
