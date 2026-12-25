package com.zqh7y.showonce.service.read

/**
 * Reads the screen and knows when a look says nothing yet: an app that just starts has a window with nothing in it, and
 * a busy app doesn't answer in time. Only when it stays like that, the screen really hides from us.
 */
internal class Eyes(private val read: () -> Snapshot, private val clock: () -> Long) {
    private var strangeSince = NEVER

    /** Null means: look again in a moment. */
    fun look(): Snapshot? {
        val s = read()
        if (!s.screen.hidden && !s.late) {
            strangeSince = NEVER
            return s
        }
        if (strangeSince == NEVER) strangeSince = s.at
        val patience = if (s.screen.hidden || s.screen.nodes.size < FEW) UNTIL_STARTED else UNTIL_READY
        return s.takeIf { clock() - strangeSince >= patience }
    }

    private companion object {
        const val NEVER = -1L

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
