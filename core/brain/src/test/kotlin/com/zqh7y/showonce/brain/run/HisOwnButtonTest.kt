package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** The user presses this button himself. When it has other words today, he doesn't need a question to find it. */
class HisOwnButtonTest {
    private val hash = WordHash("m")

    private class Shop(val buttons: List<String>) : World() {
        var isOpen = false
        var isLeft = false

        override fun screen(now: Long): Screen = if (!isOpen) {
            screen("com.home") { icon("Shop") }
        } else if (isLeft) {
            screen("com.shop", title = "Later") { text("See you", box = Box(40, 100, 700, 160)) }
        } else {
            screen("com.shop", title = "Basket") {
                text("Basket", box = Box(40, 100, 700, 160))
                text("Green tea", box = Box(40, 300, 700, 360))
                text("Blue cup", box = Box(40, 500, 700, 560))
                for ((k, b) in buttons.withIndex()) button(b, box = Box(40, 1_800 - k * 150, 1_040, 1_930 - k * 150))
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) isOpen = true else note("$a ${node?.let { Look(on).face(it).name }}")
            if (byUser) isLeft = true
        }
    }

    private fun run(doer: Doer, vararg buttons: String, press: String? = null): Pair<FakePhone, Shop> {
        val shown = Shop(listOf("Pay $94.20")).apply { isOpen = true }.screen(0)
        val mark = MarkMaker.mark(shown, shown.nodes.indexOfFirst { it.clickable }, hash)
        val open = Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = "com.shop", appName = "Shop"))
        val values = if (doer == Doer.USER) StepValues(yourTurn = YourTurnReason.MONEY) else StepValues()
        val pay = Step("pay", StepKind.PRESS, mark, values = values, doer = doer, expected = Expected(anyChange = true))
        val app = Shop(buttons.toList())
        val phone = FakePhone(app)
        if (press != null) phone.onTurn = { _, p -> listOf(p.user(press)) }
        phone.run(Task("t", "Shop", listOf(open, pay), salt = "m", hasRun = true))
        return phone to app
    }

    @Test
    fun `other words on the button he presses himself are no question, and nothing is pressed`() {
        val (phone, app) = run(Doer.USER, "Pay now $94.20")
        assertThat(phone.questions).isEmpty()
        assertThat(phone.turns).isNotEmpty()
        assertThat(app.log).isEmpty()
    }

    @Test
    fun `no ring stands around a button that only looks like his`() {
        val (phone, _) = run(Doer.USER, "Pay now $94.20")
        assertThat(phone.effects.filterIsInstance<RunEffect.YourTurn>().map { it.node }.distinct()).containsExactly(null)
    }

    @Test
    fun `a step of the app is never pressed for him because of it`() {
        val (phone, app) = run(Doer.APP, "Pay now $94.20")
        assertThat(phone.effects.filterIsInstance<RunEffect.Act>().map { it.step?.id }).doesNotContain("pay")
        assertThat(app.log).isEmpty()
    }

    @Test
    fun `two that look alike are still asked about`() {
        val (phone, app) = run(Doer.USER, "Pay $94.20", "Pay $94.20")
        assertThat(phone.questions.filterIsInstance<Question.Which>()).isNotEmpty()
        assertThat(app.log).isEmpty()
    }

    @Test
    fun `he presses it, and the run goes on without a question`() {
        val (phone, _) = run(Doer.USER, "Pay now $94.20", press = "Pay now $94.20")
        assertThat(phone.questions).isEmpty()
        assertThat(phone.result).isInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `he presses another button that pays, or leaves the page, and is asked if he did it`() {
        for ((buttons, press) in listOf(arrayOf("Buy it all") to "Buy it all", arrayOf("Pay now $94.20", "Not today") to "Not today")) {
            val (phone, app) = run(Doer.USER, *buttons, press = press)
            assertThat(phone.questions.filterIsInstance<Question.DidItWork>()).isNotEmpty()
            assertThat(app.log.filterNot { it.startsWith("user:") }).isEmpty()
        }
    }
}
