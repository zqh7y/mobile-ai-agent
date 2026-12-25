package com.zqh7y.showonce.phone

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import com.zqh7y.showonce.model.Theme

/**
 * Tells Android which look the user chose. It draws the start screen before the app is there, and it would be white in the
 * middle of the night. Android remembers this. Before version 12 it can't be told, and the start screen looks like the phone.
 */
fun Context.look(theme: Theme) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val mode = when (theme) {
        Theme.LIGHT -> UiModeManager.MODE_NIGHT_NO

        Theme.DARK -> UiModeManager.MODE_NIGHT_YES

        // For a single app this means: like the phone.
        Theme.PHONE -> UiModeManager.MODE_NIGHT_AUTO
    }
    getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
}
