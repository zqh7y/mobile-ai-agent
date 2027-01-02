package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** The big button of many games and shops grows and shrinks without end, so that somebody presses it. */
class BreathingTest {
    private val hash = WordHash("m")
    private val rest = Box(240, 1_500, 840, 1_700)

    private fun page(box: Box) = screen("com.quiz", title = "Quiz") {
        text("Ready?", box = Box(40, 200, 1_040, 300))
        button("Play", id = "play", box = box)
        button("Shop", id = "shop", box = Box(240, 1_900, 840, 2_050))
    }

    private val next = screen("com.quiz", title = "Level 1") { text("What is the capital of France?") }

    private inner class Quiz(val where: (Long) -> Box) : World() {
        private var isPressed = false

        override fun screen(now: Long): Screen = if (isPressed) next else page(where(now))

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Press) note(Look(on).face(node!!).name.orEmpty())
            isPressed = true
        }
    }

    private fun task() = Task(
        "t",
        "Quiz",
        listOf(Step("s1", StepKind.PRESS, Marks(hash).of(page(rest), "Play", next), expected = Expected(newScreen = true, anyChange = true))),
        salt = "m",
        hasRun = true,
    )

    private fun breath(now: Long, percent: Int): Box {
        val grows = sin(now * 2 * PI / 900) * percent / 200
        val dx = (rest.width * grows).roundToInt()
        val dy = (rest.height * grows).roundToInt()
        return Box(rest.left - dx, rest.top - dy, rest.right + dx, rest.bottom + dy)
    }

    @Test
    fun `a button that breathes is pressed once`() {
        for (percent in listOf(2, 5)) {
            val quiz = Quiz { breath(it, percent) }
            val r = FakePhone(quiz).run(task())
            assertWithMessage("$percent").that(r).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage("$percent").that(quiz.log).containsExactly("Play")
        }
    }

    @Test
    fun `a button on its way somewhere is waited for`() {
        var from = -1L
        val quiz = Quiz { now ->
            if (from < 0) from = now
            rest.moved(0, maxOf(0, 400 - (now - from).toInt() / 5))
        }
        val phone = FakePhone(quiz)
        phone.before = { e, p ->
            if (e is RunEffect.Act && e.action is Action.Press) assertThat(p.now - from).isAtLeast(1_900L)
            emptyList()
        }
        assertThat(phone.run(task())).isInstanceOf(RunResult.Done::class.java)
        assertThat(quiz.log).containsExactly("Play")
    }

    @Test
    fun `the same place is never the one beside it`() {
        val a = Box(0, 500, 1_080, 620)
        assertThat(a.moved(0, 10).isAt(a)).isTrue()
        for (b in listOf(a.moved(0, 120), a.moved(0, 20), a.moved(40, 0), Box(0, 500, 1_080, 660), Box(0, 0, 0, 0))) {
            assertWithMessage("$b").that(b.isAt(a)).isFalse()
        }
        // Small things stand close together.
        val small = Box(500, 500, 540, 540)
        assertThat(small.moved(8, 0).isAt(small)).isFalse()
    }
}
