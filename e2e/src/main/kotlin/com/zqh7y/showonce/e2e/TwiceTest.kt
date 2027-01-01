package com.zqh7y.showonce.e2e

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Way
import org.junit.After
import org.junit.Test

/** Two quick presses on a map or a picture, as people do it to come closer or to give a heart. */
class TwiceTest {
    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    @Test
    fun twoQuickPressesAreRepeatedAsSuch() {
        Gym.open("map")
        val box = checkNotNull(Gym.quietPage()["map.area"]).box
        OurApp.show(Way.GLASS)
        Phone.twice(box.centerX(), box.centerY())
        assertWithMessage("the map got it").that(Phone.until(5_000) { twice() == 1 }).isTrue()
        val task = OurApp.done()
        println(OurApp.words(task))
        assertWithMessage(OurApp.signsInWords()).that(task.steps.map { it.values.twice }).containsExactly(false, true).inOrder()

        Gym.open("map", changes = "moved,counters_changed", seed = 2)
        Phone.home()
        Gym.forget()
        val r = OurApp.run(task)
        assertWithMessage(OurApp.log.joinToString("\n")).that(r).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage(OurApp.log.joinToString("\n")).that(twice()).isEqualTo(1)
    }

    private fun twice() = Gym.truth().count { it.id == "map.twice" }
}
