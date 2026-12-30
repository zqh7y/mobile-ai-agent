package com.zqh7y.showonce.service

import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager

/** The only place that knows whether somebody has the screen read aloud (TalkBack), and how much time the user wants for a message. */
class Aloud(context: Context) {
    private val manager = context.getSystemService(AccessibilityManager::class.java)

    /** Fingers explore the screen. A double tap presses without a finger, and a finger drawn by us never reaches the app. */
    val isOn: Boolean get() = manager?.isTouchExplorationEnabled == true

    /**
     * So long something stays that goes away by itself. Android has a setting for it since version 10.
     * @param withButtons there is something to press on it.
     */
    fun time(millis: Long, withButtons: Boolean = false): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return millis
        val what = AccessibilityManager.FLAG_CONTENT_TEXT or if (withButtons) AccessibilityManager.FLAG_CONTENT_CONTROLS else 0
        return manager?.getRecommendedTimeoutMillis(millis.toInt(), what)?.toLong() ?: millis
    }
}
