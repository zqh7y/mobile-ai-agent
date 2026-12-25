package com.zqh7y.showonce.pages

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/** Another app that lies on top of this page can't lead the finger to "Agree". */
@Composable
internal fun Uncovered() {
    // Compose's own view never asks Android whether something lies on top. The one around it does.
    val around = LocalView.current.parent as View
    DisposableEffect(around) {
        around.filterTouchesWhenObscured = true
        onDispose { around.filterTouchesWhenObscured = false }
    }
}
