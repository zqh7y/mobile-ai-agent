package com.zqh7y.showonce.gym.stage

import android.graphics.Rect
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat.Type

/** The part of the screen that the keyboard covers, or null when it is closed. */
internal fun keyboardBox(view: View): Rect? {
    val height = ViewCompat.getRootWindowInsets(view)?.getInsets(Type.ime())?.bottom ?: 0
    if (height == 0) return null
    val root = view.rootView
    val corner = IntArray(2).also { root.getLocationOnScreen(it) }
    return Rect(corner[0], corner[1] + root.height - height, corner[0] + root.width, corner[1] + root.height)
}
