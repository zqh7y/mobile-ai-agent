package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** "I look at your screen only while you show me something and while I work." Asleep means asleep. */
class SleepTest {
    /** Somebody uses another app: presses, scrolls, writes, changes pages. */
    private fun use(millis: Long): Int {
        val end = SystemClock.uptimeMillis() + millis
        var fingers = 0
        var i = 0
        while (SystemClock.uptimeMillis() < end) {
            Gym.open(SCREENS[i % SCREENS.size], listOf("views", "compose", "web")[i % 3], seed = i)
            i++
            repeat(4) {
                val t = Gym.quietPage().things.filter { it.enabled }.randomOrNull() ?: return@repeat
                Phone.tap(t.box.centerX(), t.box.centerY())
                fingers++
                SystemClock.sleep(400)
            }
            Phone.shell("input text hello")
            Phone.swipe(Phone.size.x / 2, Phone.size.y * 3 / 4, Phone.size.x / 2, Phone.size.y / 3)
            fingers++
        }
        return fingers
    }

    @Test
    fun hearsAndReadsNothing() {
        val minutes = Phone.args.getString("minutes", "10").toLong()
        val s = OurApp.service
        sleeps("after it was switched on", minutes * 60_000)

        // It wakes up for a show, or the numbers above would mean nothing. Afterwards it sleeps again.
        val events = s.events
        val read = s.screensRead
        OurApp.show()
        use(5_000)
        // Fingers that hit anything at random don't make a task. Only waking up and falling asleep counts here.
        OurApp.endAnyhow()
        assertWithMessage("events during a show").that(s.events).isGreaterThan(events)
        assertWithMessage("screens read during a show").that(s.screensRead).isGreaterThan(read)
        SystemClock.sleep(1_000)
        sleeps("after a show", 60_000)
    }

    private fun sleeps(whenever: String, millis: Long) {
        val s = OurApp.service
        val events = s.events
        val read = s.screensRead
        val fingers = use(millis)
        println("$whenever: ${millis / 1000} s, $fingers fingers, ${s.events - events} events, ${s.screensRead - read} screens read")
        assertWithMessage("$whenever, events").that(s.events - events).isEqualTo(0)
        assertWithMessage("$whenever, screens read").that(s.screensRead - read).isEqualTo(0)
    }

    private companion object {
        val SCREENS = listOf("go_online", "messages", "form", "chat_open", "feed", "settings", "tabs")
    }
}
