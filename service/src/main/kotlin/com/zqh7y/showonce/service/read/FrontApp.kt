package com.zqh7y.showonce.service.read

import android.annotation.SuppressLint
import android.os.Build
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Whose page is in front, and nothing more. Only planned tasks ask for it, while the app neither watches nor works. So what
 * stands on that page must not come into our memory, not even by the way.
 */
internal object FrontApp {
    /** @param forget makes Android throw away its own copy of the page */
    // The list of allowed numbers has a name for everything that can come along, but none for "nothing".
    @SuppressLint("WrongConstant")
    fun of(windows: List<AccessibilityWindowInfo>, forget: () -> Unit): String? {
        val apps = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        val front = apps.firstOrNull { it.isActive } ?: apps.firstOrNull { it.isFocused } ?: return null
        try {
            // Android likes to send the whole page along with its frame. From version 13 on it can be told not to. Before that,
            // a window that is asked for its frame sends only the frame, and the service itself would send everything.
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) front.getRoot(NOTHING_ELSE) else front.root
            return frame?.packageName?.toString()
        } finally {
            forget()
        }
    }

    /** No flag for something that comes along. */
    private const val NOTHING_ELSE = 0
}
