package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.R
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test

/** When the app asks, somebody answers with a real finger. It goes on, and the next day it doesn't ask again. */
class AnswerTest {
    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    private fun show(screen: String, kit: String, vararg way: String): Task {
        Gym.open(screen, kit)
        Gym.quietPage()
        OurApp.show()
        way.forEach(Hand::press)
        return OurApp.done()
    }

    private class Day(val result: RunResult, val asked: List<String>, val pressed: List<String?>)

    /**
     * One run. [answer] is called for every question and has to answer it.
     * @param quick he does it before the question is on the screen.
     */
    private fun day(task: Task, screen: String, kit: String, changes: String, seed: Int, quick: Boolean = false, answer: (String) -> Unit): Day {
        Gym.open(screen, kit, changes, seed)
        Gym.quietPage()
        Phone.home()
        Gym.forget()
        val asked = ArrayList<String>()
        OurApp.start(task)
        val end = SystemClock.uptimeMillis() + 150_000
        while (OurApp.isBusy && SystemClock.uptimeMillis() < end) {
            val q = OurApp.asked
            if (q != null) {
                asked += q
                OurApp.asked = null
                if (!quick && q != "YourTurn") OurApp.questionIsThere()
                // When nobody should have been asked, the run is written down first, so that it can be seen why.
                runCatching { answer(q) }.onFailure {
                    runCatching { OurApp.breakOff(task) }
                    throw it
                }
            }
            SystemClock.sleep(50)
        }
        val r = OurApp.end(task)
        SystemClock.sleep(700)
        val pressed = Gym.truth().filter { it.kind == "press" || it.kind == "hold" }.map { it.id }
        println("$screen $kit $changes $seed: asked $asked, pressed $pressed, $r")
        return Day(r, asked, pressed)
    }

    private val nobody = { q: String -> error("it asked $q, although it knows the answer") }

    @Test
    fun pressItYourself() {
        val task = show("go_online", "views", Hand.TARGET)
        // Another name and another id: nobody can know that this is the same button.
        val changes = "id_changed,other_wording"
        val first = day(task, "go_online", "views", changes, SEED) {
            if (it == "Which") OurApp.choose(OurApp.word(R.string.choice_none))
            if (it == "Show") Hand.press(Hand.TARGET)
        }
        assertThat(first.result).isInstanceOf(RunResult.Done::class.java)
        assertThat(first.asked).contains("Show")
        assertThat(first.pressed).containsExactly("shift.go")
        val again = day(checkNotNull(OurApp.learned), "go_online", "views", changes, SEED, answer = nobody)
        assertThat(again.result).isInstanceOf(RunResult.Done::class.java)
        assertThat(again.pressed).containsExactly("shift.go")
    }

    @Test
    fun whichOne() {
        val task = show("ads", "views", Hand.TARGET)
        val r = day(task, "ads", "views", "twice", 2) {
            assertThat(it).isEqualTo("Which")
            OurApp.choose("1")
        }
        assertThat(r.result).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage("one of the two, once").that(r.pressed.single()).startsWith("ads.download")
    }

    /**
     * On an empty page the app closes a strange pop-up by going back. Here is a note with text in it that going back might lose, so it
     * has to ask.
     */
    @Test
    fun somethingPoppedUp() {
        val task = show(NOTE, "views", Hand.TARGET)
        var met = false
        for (seed in 1..8) {
            var t = task
            val first = day(t, NOTE, "views", "popup_before", seed) {
                assertWithMessage("seed $seed").that(it).isEqualTo("Popup")
                Hand.press("popup.no")
            }
            assertWithMessage("seed $seed").that(first.result).isInstanceOf(RunResult.Done::class.java)
            // Some pop-ups leave the button free. Then nobody has to be asked.
            assertWithMessage("seed $seed").that(first.pressed - "popup.no").containsExactly("snackbar.save")
            if (first.asked.isEmpty()) continue
            assertWithMessage("seed $seed").that(first.pressed).containsExactly("popup.no", "snackbar.save").inOrder()
            met = true
            t = checkNotNull(OurApp.learned)
            val again = day(t, NOTE, "views", "popup_before", seed, answer = nobody)
            assertThat(again.pressed).containsExactly("popup.no", "snackbar.save").inOrder()
            break
        }
        assertWithMessage("a pop-up that nobody knows").that(met).isTrue()
    }

    /** The pop-up is gone before anybody could read the question. That is an answer, too. */
    @Test
    fun quickerThanTheQuestion() {
        val task = show(NOTE, "views", Hand.TARGET)
        for (seed in 1..8) {
            val r = day(task, NOTE, "views", "popup_before", seed, quick = true) { Hand.press("popup.no") }
            assertWithMessage("seed $seed").that(r.result).isInstanceOf(RunResult.Done::class.java)
            if (r.asked.isEmpty()) continue
            assertWithMessage("seed $seed").that(r.asked).containsExactly("Popup")
            assertWithMessage("seed $seed").that(r.pressed).containsExactly("popup.no", "snackbar.save").inOrder()
            return
        }
        error("there was no pop-up that nobody knows")
    }

    @Test
    fun aPasswordIsTheUsersTurn() {
        val task = show("form", "views", "form.name=Lea", "form.password=secret1", "form.submit")
        assertWithMessage("$task").that("$task").doesNotContain("secret1")
        val r = day(task, "form", "views", "", 3) {
            assertThat(it).isEqualTo("YourTurn")
            Hand.press("form.password=secret2")
            OurApp.choose(OurApp.word(R.string.choice_go_on))
        }
        assertThat(r.result).isInstanceOf(RunResult.Done::class.java)
        assertThat(r.asked).containsExactly("YourTurn")
        assertThat(r.pressed).contains("form.submit")
        assertThat(Gym.truth().filter { it.kind == "type" }.map { it.id }.toSet()).containsExactly("form.name", "form.password")
    }

    @Test
    fun payingIsTheUsersTurn() {
        val task = show("checkout", "views", Hand.TARGET)
        val r = day(task, "checkout", "views", "moved", 3) {
            assertThat(it).isEqualTo("YourTurn")
            assertWithMessage("nothing was pressed before the user did it").that(Gym.truth().filter { t -> t.kind == "press" }).isEmpty()
            Hand.press(Hand.TARGET)
        }
        assertThat(r.result).isInstanceOf(RunResult.Done::class.java)
        assertThat(r.asked).containsExactly("YourTurn")
    }

    /** The app asked "What did you press?", and somebody presses "Done" instead of answering. The press may not get lost. */
    @Test
    fun doneWithAnOpenQuestion() {
        val user = User("en")
        Gym.open("sends", "views")
        val button = checkNotNull(Gym.quietPage().target)
        OurApp.show()
        val box = Hand.reach(button).box
        Phone.tap(box.centerX(), box.centerY())
        // Some phones are quick enough to know it without asking.
        assumeTrue(Phone.until(8_000) { OurApp.ordered { it is Order.Which } })
        val name = OurApp.word(R.string.choice_other)
        OurApp.where(name)
        // "Done" isn't on the bubble while it asks. But the show can still be ended from outside, and then it asks first.
        OurApp.onMain { OurApp.service.finishShow() }
        OurApp.where(name)
        assertThat(OurApp.answer(0, box.centerX(), box.centerY())).isTrue()
        assertThat(OurApp.shownByHand()).hasSize(2)
    }

    private companion object {
        const val SEED = 4
        const val NOTE = "snackbar"
    }
}
