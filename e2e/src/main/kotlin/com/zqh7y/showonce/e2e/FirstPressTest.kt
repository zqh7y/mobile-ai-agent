package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.service.Link
import org.junit.After
import org.junit.Test

/**
 * The first press in an app that has just started, again and again. On Android 13 one of them wasn't counted, and nothing was
 * said about it. Whatever is lost leaves behind what the watcher heard.
 */
class FirstPressTest {
    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    @Test
    fun theFirstPressIsCounted() {
        val n = Phone.args.getString("n", "60").toInt()
        val lost = ArrayList<String>()
        repeat(n) { i ->
            Phone.shell("am force-stop $GYM")
            OurApp.show()
            Gym.open("go_online", alone = true)
            val page = Gym.quietPage()
            val box = checkNotNull(page[checkNotNull(page.target)]).box
            check(Phone.until(LONG) { counted(1) }) { "$i: opening the app isn't counted\n${OurApp.signsInWords()}" }
            val before = OurApp.ordersSince(0).size
            val up = Phone.tap(box.centerX(), box.centerY())
            val isCounted = Phone.until(LONG) { counted(2) }
            if (!isCounted) {
                // Asking about it or saying so is not nice, but nothing is lost in silence.
                val said = OurApp.ordersSince(before)
                val signs = "$i: the press at $up isn't counted. Said: $said\nThe gym: ${Gym.truth()}\n${OurApp.signsInWords()}\n${OurApp.signsAsText()}"
                OurApp.keep("first-press", signs)
                lost += signs.take(MOST)
            }
            println("PRESS $i ${if (isCounted) "counted" else "LOST"}")
            OurApp.stop()
            check(Phone.until(LONG) { !OurApp.isBusy && Link.service.value != null }) { "$i: the show doesn't end" }
            SystemClock.sleep(SHORT)
        }
        assertWithMessage("${lost.size} of $n:\n${lost.joinToString("\n\n")}\n").that(lost).isEmpty()
    }

    private fun counted(steps: Int) = OurApp.ordered { it is Order.Count && it.steps >= steps }

    private companion object {
        const val GYM = "com.zqh7y.showonce.gym"
        const val LONG = 20_000L
        const val SHORT = 300L
        const val MOST = 3_000
    }
}
