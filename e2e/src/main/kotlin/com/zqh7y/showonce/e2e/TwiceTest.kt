package com.zqh7y.showonce.e2e

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Way
import org.junit.After
import org.junit.Test

/** Two quick presses on a film, as people do it to give a heart. */
class TwiceTest {
    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    @Test
    fun twoQuickPressesAreRepeatedAsSuch() {
        Gym.openFilm()
        OurApp.show(Way.GLASS)
        val (x, y) = Phone.context.resources.displayMetrics.let { it.widthPixels / 2 to it.heightPixels / 3 }
        Phone.twice(x, y)
        val got = Phone.until(20_000) { twice() == 1 }
        assertWithMessage("${Gym.all()}\n${OurApp.signsInWords()}").that(got).isTrue()
        val task = OurApp.done()
        println(OurApp.words(task))
        assertWithMessage(OurApp.signsInWords()).that(task.steps.map { it.values.twice }).containsExactly(false, true).inOrder()

        // Its icon opens another page of this app. So the film is left open.
        Gym.openFilm()
        Gym.forget()
        val r = OurApp.run(task)
        assertWithMessage(OurApp.log.joinToString("\n")).that(r).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage(OurApp.log.joinToString("\n")).that(twice()).isEqualTo(1)
    }

    private fun twice() = Gym.truth().count { it.id == "video.heart" }
}
