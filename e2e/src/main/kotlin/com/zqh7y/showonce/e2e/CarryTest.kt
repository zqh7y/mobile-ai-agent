package com.zqh7y.showonce.e2e

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Task
import org.junit.After
import org.junit.Before
import org.junit.Test

/** A finger that holds something and carries it away, and one that draws a line. */
class CarryTest {
    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    /** Our app comes to the front when it connects. So it connects before the list is opened. */
    @Before
    fun connect() {
        OurApp.service
    }

    @Test
    fun anEntryIsCarriedToItsPlaceInAnotherList() {
        Gym.openBoard("Milk,Bread,Apples,Cheese,Coffee")
        OurApp.show(Way.GLASS)
        val x = Phone.size.x / 2
        val at = entries()
        // A little below the middle of it, so that it goes behind it.
        Phone.carry(x, at.getValue("Bread"), x, at.getValue("Cheese") + (at.getValue("Cheese") - at.getValue("Apples")) / 3)
        val got = Phone.until(20_000) { order() == "Milk,Apples,Cheese,Bread,Coffee" }
        assertWithMessage("${Gym.all()}\n${OurApp.signsInWords()}").that(got).isTrue()
        // The page has to settle before anybody can see that it was carried.
        Thread.sleep(SETTLES)
        val task = OurApp.done()
        println(OurApp.words(task))
        assertWithMessage(OurApp.signsInWords()).that(task.steps.map { it.values.stood != null }).containsExactly(false, true).inOrder()

        repeated(task, "Eggs,Bread,Milk,Apples,Cheese,Coffee", "Eggs,Milk,Apples,Cheese,Bread,Coffee")
        repeated(task, "Coffee,Cheese,Milk,Apples,Bread", "Coffee,Cheese,Bread,Milk,Apples")
    }

    private fun repeated(task: Task, before: String, after: String) {
        Gym.openBoard(before)
        val r = OurApp.run(task.copy(steps = task.steps.drop(1)))
        val said = "$before\n${Gym.all()}\n${OurApp.log.joinToString("\n")}"
        assertWithMessage(said).that(r).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage(said).that(order()).isEqualTo(after)
    }

    @Test
    fun aLineIsDrawnAgainWithAllItsCorners() {
        Gym.openBoard("Milk,Bread")
        OurApp.show(Way.GLASS)
        val (left, top, right, bottom) = Gym.all().last { it.kind == "places" }.json.getString("sheet").split(",").map(String::toInt)

        fun at(x: Int, y: Int) = left + (right - left) * x / 6 to top + (bottom - top) * y / 6
        // Down, to the right and up again.
        Phone.draw(listOf(at(1, 1), at(1, 5), at(5, 5), at(5, 1)), DRAWS)
        assertWithMessage("${Gym.all()}\n${OurApp.signsInWords()}").that(Phone.until(20_000) { drawn() == listOf(AROUND) }).isTrue()
        Thread.sleep(SETTLES)
        val task = OurApp.done()
        println(OurApp.words(task))
        assertWithMessage(OurApp.signsInWords()).that(task.steps.map { it.values.way.isNotEmpty() }).containsExactly(false, true).inOrder()

        Gym.openBoard("Milk,Bread")
        val r = OurApp.run(task.copy(steps = task.steps.drop(1)))
        assertWithMessage(OurApp.log.joinToString("\n")).that(r).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage(OurApp.log.joinToString("\n")).that(drawn()).containsExactly(AROUND)
    }

    private fun entries(): Map<String, Int> =
        Gym.all().last { it.kind == "places" }.json.getString("entries").split(",").associate { it.substringBefore("=") to it.substringAfter("=").toInt() }

    private fun order(): String? = Gym.truth().lastOrNull { it.id == "board.order" }?.json?.getString("names")

    private fun drawn(): List<String> = Gym.truth().filter { it.id == "board.drawn" }.map { it.json.getString("parts") }

    private companion object {
        /** The nine parts of the sheet are numbered like the keys of a phone. */
        const val AROUND = "1478963"
        const val DRAWS = 1_200L
        const val SETTLES = 4_000L
    }
}
