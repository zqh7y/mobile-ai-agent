package com.zqh7y.showonce.e2e

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import org.junit.After
import org.junit.Before
import org.junit.Test

/** What fingers do on a film: two quick presses for a heart, a pull to wind it. */
class TwiceTest {
    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    /** Our app comes to the front when it connects. So it connects before the film is opened. */
    @Before
    fun connect() {
        OurApp.service
    }

    @Test
    fun twoQuickPressesAreRepeatedAsSuch() {
        val (x, y) = Phone.context.resources.displayMetrics.let { it.widthPixels / 2 to it.heightPixels / 3 }
        // A busy virtual phone gets the second press half a second late, and then they are two. Two quick ones have to count at once.
        val got = (1..TRIES).any {
            if (OurApp.isBusy) OurApp.stop()
            Gym.openFilm()
            OurApp.show(Way.GLASS)
            Phone.twice(x, y)
            Phone.until(20_000) { twice() == 1 } ||
                fingers().let { it.size == 2 && it[1] - it[0] <= QUICK }.also { wasQuick -> if (!wasQuick) println("The finger was too slow") }
        }
        assertWithMessage("${Gym.all()}\n${OurApp.signsInWords()}").that(got && twice() == 1).isTrue()
        val task = OurApp.done()
        println(OurApp.words(task))
        assertWithMessage(OurApp.signsInWords()).that(task.steps.map { it.values.twice }).containsExactly(false, true).inOrder()

        val r = runOnFilm(task)
        assertWithMessage(OurApp.log.joinToString("\n")).that(r).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage(OurApp.log.joinToString("\n")).that(twice()).isEqualTo(1)
    }

    @Test
    fun aPullIsRepeatedFromPlaceToPlace() {
        Gym.openFilm()
        OurApp.show(Way.GLASS)
        val (wide, y) = Phone.context.resources.displayMetrics.let { it.widthPixels to it.heightPixels / 3 }
        Phone.swipe(wide / 4, y, wide * 3 / 4, y, 400)
        assertWithMessage("${Gym.all()}\n${OurApp.signsInWords()}").that(Phone.until(20_000) { wound() == listOf("video.on") }).isTrue()
        val task = OurApp.done()
        println(OurApp.words(task))
        assertWithMessage(OurApp.signsInWords()).that(task.steps.map { it.values.toX != null }).containsExactly(false, true).inOrder()

        val r = runOnFilm(task)
        assertWithMessage(OurApp.log.joinToString("\n")).that(r).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage(OurApp.log.joinToString("\n")).that(wound()).containsExactly("video.on")
    }

    /** The icon opens another page of this app. So the film lies open already, and the task begins on it. */
    private fun runOnFilm(task: Task): RunResult {
        Gym.openFilm()
        Gym.forget()
        return OurApp.run(task.copy(steps = task.steps.drop(1)))
    }

    /** When the single presses on the glass began. Two quick ones are told as one. */
    private fun fingers(): List<Long> = OurApp.signs.filterIsInstance<Sign.OnGlass>().filter { it.touch.kind == TouchKind.TAP }.map { it.touch.at }

    private fun twice() = Gym.truth().count { it.id == "video.heart" }

    private fun wound() = Gym.truth().map { it.id }.filter { it == "video.on" || it == "video.back" }

    private companion object {
        const val TRIES = 5

        /** So long after the first one the second one may begin, and a phone still takes them for two quick ones. */
        const val QUICK = 300L
    }
}
