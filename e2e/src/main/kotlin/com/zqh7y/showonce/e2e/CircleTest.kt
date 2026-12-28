package com.zqh7y.showonce.e2e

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
        if (OurApp.isBusy) OurApp.stop()
    }

    @Test
    fun showAndRepeat() {
        for (kit in Phone.args.getString("kits", "views").split(",")) {
            Gym.open("go_online", kit)
            Gym.quietPage()
            OurApp.show()
            Hand.press("shift.go")
            val task = OurApp.done()
            println("$kit: ${OurApp.words(task)}")
            assertWithMessage(OurApp.signsInWords()).that(task.steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()

            // Another day: the same page, a little different.
            Gym.open("go_online", kit, changes = "moved,counters_changed", seed = 2)
            Phone.home()
            Gym.forget()
            val r = OurApp.run(task)
            println("$kit: $r")
            assertWithMessage(OurApp.log.joinToString("\n")).that(r).isInstanceOf(RunResult.Done::class.java)
            assertThat(Gym.truth().map { it.id }).containsExactly("shift.go")
        }
    }
}
