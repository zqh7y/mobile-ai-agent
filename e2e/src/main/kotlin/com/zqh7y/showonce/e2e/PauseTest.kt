package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.service.R
import org.junit.After
import org.junit.Test

/** Pressing the signs on the bubble with a finger while somebody shows. Only a real phone says when a window can be seen. */
class PauseTest {
    @After
    fun tidy() {
        if (Rerun.isBusy) Rerun.stop()
        check(Phone.until(LONG) { !Rerun.isBusy }) { "it doesn't stop" }
    }

    /** What is pressed during a pause isn't seen, and what is pressed after "Go on" is. */
    @Test
    fun goesOnAfterAPause() {
        Rerun.show()
        val box = opened()
        repeat(3) { i ->
            Rerun.choose(Rerun.word(R.string.choice_pause))
            check(Phone.until(LONG) { Rerun.word(R.string.paused) in Rerun.said() }) { "$i: it doesn't say that it is paused: ${Rerun.said()}" }
            val before = Rerun.ordersSince(0).size
            Phone.tap(box.first, box.second)
            Rerun.choose(Rerun.word(R.string.choice_go_on))
            check(Phone.until(LONG) { Rerun.shows(Rerun.word(R.string.choice_pause)) }) { "$i: it doesn't go on: ${Rerun.said()}" }
            assertThat(Rerun.ordersSince(before).filterIsInstance<Order.Count>().map { it.steps }.distinct().size).isAtMost(1)
        }
        Phone.picture("pause-goes-on")
        val old = steps()
        Phone.tap(box.first, box.second)
        check(Phone.until(LONG) { steps() > old }) { "the press after the pause isn't counted\n${Rerun.signsInWords()}" }
    }

    /** "Start again": nothing of the old steps is left, and the next ones are seen. */
    @Test
    fun startsAgain() {
        Rerun.show()
        val box = opened()
        Phone.tap(box.first, box.second)
        check(Phone.until(LONG) { steps() >= 2 }) { "the first press isn't counted" }
        Rerun.choose(Rerun.word(R.string.bubble_more))
        Rerun.questionIsThere()
        Phone.picture("pause-more")
        Rerun.choose(Rerun.word(R.string.bubble_again))
        check(Phone.until(LONG) { Rerun.shows(Rerun.word(R.string.choice_pause)) && steps() <= 1 }) { "it doesn't start again: ${Rerun.said()}" }
        val before = Rerun.ordersSince(0).size
        Phone.tap(box.first, box.second)
        check(Phone.until(LONG) { Rerun.ordersSince(before).any { it is Order.Count } }) { "the press after it isn't counted\n${Rerun.signsInWords()}" }
        assertThat(steps()).isAtMost(2)
    }

    /** @return the middle of a button that can be pressed again and again. */
    private fun opened(): Pair<Int, Int> {
        Gym.open("go_online", alone = true)
        val page = Gym.quietPage()
        check(Phone.until(LONG) { steps() >= 1 }) { "opening the app isn't counted" }
        // The bubble goes out of the way of the button as soon as the page is quiet.
        SystemClock.sleep(1_500)
        return checkNotNull(page[checkNotNull(page.target)]).box.let { it.centerX() to it.centerY() }
    }

    private fun steps() = Rerun.ordersSince(0).filterIsInstance<Order.Count>().lastOrNull()?.steps ?: 0

    private companion object {
        const val LONG = 20_000L
    }
}
