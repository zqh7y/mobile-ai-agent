package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind

/** The notifications and the quick settings, pulled down over whatever was there. The bars, a message that slid in and the volume are much smaller. */
internal object Panels {
    fun isOne(s: Screen, system: String): Boolean = s.windows.any { it.covers(s, system) }

    private fun WindowInfo.covers(s: Screen, system: String): Boolean =
        kind == WindowKind.SYSTEM && packageName == system && box.height * 10 >= s.height * MOST && box.width * 10 >= s.width * MOST

    /**
     * Android may still name the app below as the one in front, with all of its buttons. But whatever is pressed now is pressed on the panel,
     * so it is the page of the system, and nothing is known of it.
     */
    fun without(s: Screen, system: String): Screen =
        if (s.packageName == system || !isOne(s, system)) s else s.copy(packageName = system, title = null, paneTitles = emptyList(), nodes = emptyList())

    /** Is this place under the panel, or under a message that slid in at the top? */
    fun isAt(l: Look, x: Int, y: Int, system: String): Boolean =
        l.noticeAt(x, y)?.let { l.screen.windows[it] }?.let { it.packageName == system && it.box.top * 10 < l.screen.height } == true

    /** So many tenths of the screen. */
    private const val MOST = 7
}
