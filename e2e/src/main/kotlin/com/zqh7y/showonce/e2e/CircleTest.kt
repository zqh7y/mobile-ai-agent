package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.model.StepKind
import org.junit.After
import org.junit.Test

/** Show something once, let the phone repeat it. */
class CircleTest {
    @After
    fun tidy() {
        if (Rerun.isBusy) Rerun.stop()
    }

    private fun press(id: String) {
        val t = checkNotNull(Gym.quietPage()[id]) { "$id isn't on the page" }
        Phone.tap(t.box.centerX(), t.box.centerY())
        check(Phone.until(10_000) { Gym.truth().any { it.id == id } }) { "the gym didn't notice the finger on $id" }
        Rerun.seenAfter(SystemClock.elapsedRealtime())
    }

    @Test
    fun showAndRepeat() {
        for (kit in Phone.args.getString("kits", "views").split(",")) {
            Gym.open("go_online", kit)
            Gym.quietPage()
            Rerun.show()
            press("shift.go")
            val task = Rerun.done()
            println("$kit: ${Rerun.words(task)}")
            assertWithMessage(Rerun.signsInWords()).that(task.steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()

            // Another day: the same page, a little different.
            Gym.open("go_online", kit, changes = "moved,counters_changed", seed = 2)
            Phone.home()
            Gym.forget()
            val r = Rerun.run(task)
            println("$kit: $r")
            assertWithMessage(Rerun.log.joinToString("\n")).that(r).isInstanceOf(RunResult.Done::class.java)
            assertThat(Gym.truth().map { it.id }).containsExactly("shift.go")
        }
    }
}
