package com.zqh7y.showonce.gym

import com.zqh7y.showonce.gym.GymTarget.State

/**
 * Knows the gym by heart and does what a careful person would do: waits, closes what is in the way, scrolls, looks into
 * other tabs, leafs back in a calendar. If even this one can't get to the target, the screen is broken and not only
 * difficult.
 */
internal class Tester(private val phone: Phone<*>, private val screen: String, private val kit: Kit) {
    private val visited = mutableSetOf<String>()
    private var waited = 0L

    /** Brings the target onto the screen. Null when there is none, or no way to it. */
    fun reach(): GymThing? {
        repeat(ROUNDS) {
            when (GymScreen.target().state) {
                State.HERE -> return GymScreen.layout().first { it.target }
                State.GONE -> return null
                State.HIDDEN -> tryNext()
            }
        }
        return null
    }

    private fun tryNext() {
        val ids = GymScreen.layout().map { it.id }
        val door = DOORS.firstOrNull { it in ids }
        when {
            door != null -> open(door)

            waited < LONGEST_WAIT -> pause(1_500)

            scroll() -> Unit

            // The gym only pretends that it is later. So near the end of a month the right day is a page or two back.
            EARLIER in ids -> open(EARLIER)

            else -> ids.firstOrNull { it.isTab() && it !in visited }?.let { open(it) }
        }
    }

    /**
     * Shelves are special: first down to the right one, and then only this one sideways. Whoever pushes all of them
     * pushes the target out of sight on the other side.
     */
    private fun scroll(): Boolean {
        val shelf = GymScreen.layout().firstOrNull { it.id.startsWith(SHELF) }?.box
        return when {
            kit == Kit.CANVAS -> phone.pull(shelf)
            shelf != null -> phone.scroll(phone.lists().filter { it.box().contains(shelf) })
            screen == "nested" -> phone.scroll(phone.lists().takeLast(1))
            else -> phone.scroll()
        }
    }

    private fun open(id: String) {
        visited += id
        phone.tap(id)
        // The slowest app needs four seconds to show what a press did.
        pause(4_100)
    }

    private fun pause(millis: Long) {
        waited += millis
        phone.later(millis)
    }

    private fun String.isTab() = endsWith(".tab.1") || this == "tabs.week" || this == "tabs.saved"

    private companion object {
        const val ROUNDS = 60

        /** The slowest page needs twenty seconds. */
        const val LONGEST_WAIT = 24_000L
        val DOORS = listOf("popup.no", "logged_out.log_in")

        const val EARLIER = "calendar.previous"

        /** Everything on the shelf with the target. */
        const val SHELF = "nested.keep.1."
    }
}
