package com.zqh7y.showonce.service.read

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen

/**
 * Reads the screen and knows when a look says nothing yet: an app that just starts has a window with nothing in it, and
 * a busy app doesn't answer in time. Only when it stays like that, the screen really hides from us.
 */
internal class Eyes(private val read: () -> Snapshot, private val clock: () -> Long) {
    private var strangeSince = NEVER

    /** The empty frame of a web page, and since when it is empty. */
    private var gap: Box? = null
    private var gapSince = NEVER

    /** Null means: look again in a moment. */
    fun look(): Snapshot? {
        val s = read()
        val empty = s.screen.webGap()
        if (empty != gap) {
            gap = empty
            gapSince = s.at
        }
        if (!s.screen.hidden && !s.late && empty == null) {
            strangeSince = NEVER
            return s
        }
        if (strangeSince == NEVER) strangeSince = s.at
        if (!s.screen.hidden && !s.late && clock() - gapSince >= UNTIL_FILLED) return s
        val patience = if (s.screen.hidden || s.screen.nodes.size < FEW) UNTIL_STARTED else UNTIL_READY
        return s.takeIf { clock() - strangeSince >= patience }
    }

    /**
     * A web page tells its frames first and what is in them a moment later. A big frame with nothing in it is a list whose names
     * are still to come. Or it is a drawing: then it stays like that.
     */
    private fun Screen.webGap(): Box? {
        if (nodes.none { it.role == Role.WEB }) return null
        val parents = nodes.mapTo(HashSet()) { it.parent }
        return nodes.indices.firstOrNull { i ->
            val n = nodes[i]
            i !in parents && n.visible && !n.clickable && !n.editable && n.text.isNullOrBlank() && n.description.isNullOrBlank() &&
                n.role in plain && n.box.area * GAP_PART > width.toLong() * height && upwards(i).any { nodes[it].role == Role.WEB }
        }?.let { nodes[it].box }
    }

    private companion object {
        const val NEVER = -1L
        const val UNTIL_FILLED = 2_000L
        const val GAP_PART = 5L
        val plain = setOf(Role.GROUP, Role.WEB)

        /**
         * A big app on a cheap phone can need ten seconds to start, and after an update of the phone much longer. Nothing gets
         * lost meanwhile: where there is nothing to read, there is nothing to press for the user either.
         */
        const val UNTIL_STARTED = 40_000L
        const val UNTIL_READY = 5_000L

        /** Every page has more than this. */
        const val FEW = 3
    }
}
