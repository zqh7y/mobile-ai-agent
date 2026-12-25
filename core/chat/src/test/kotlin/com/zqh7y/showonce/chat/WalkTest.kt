package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import org.junit.Test

/** How far the app goes by itself before the user shows something in the middle. Nobody may hear from him on the way. */
class WalkTest {
    private fun task(what: Lab.User.() -> Unit): Task {
        val (steps, groups) = Edits.grouped(Lab().show(what = what).steps)
        return Task("t1", "Task", steps, groups, salt = Lab.SALT)
    }

    private fun streaks(vararg friends: String) = task {
        open("Chat")
        for (f in friends) {
            tap(f)
            send("hi")
            back()
        }
        open("Taxi")
        tap("Go o")
    }

    private val Walk.numbers get() = listOf(from, until, walked)

    /** What really happens on the way. */
    private fun Walk.go(t: Task) = Lab().also { it.run(RunRequest(t, from = from, until = until)) }

    @Test
    fun `what does no harm is done on the way`() {
        val t = task {
            open("Taxi")
            tap("Go o")
            open("Mail")
            tap("Meeting")
        }
        for (place in 0..t.steps.size) {
            val w = Walk.to(t, place)
            assertWithMessage("$place").that(w.numbers).containsExactly(0, place, place).inOrder()
            assertWithMessage("$place").that(w.isWhole).isTrue()
        }
        assertThat(Walk.to(t, 2).go(t).online).isTrue()
    }

    @Test
    fun `it stops in front of the first friend, wherever the place is`() {
        val one = streaks("Anna")
        val friend = one.steps.indexOfFirst { it.kind == StepKind.PICK_IN_LIST }
        val several = streaks("Anna", "Ben", "Dana")
        val group = several.steps.indexOfFirst { it.group != null }
        for ((t, first) in listOf(one to friend, several to group)) {
            for (place in 0..t.steps.size) {
                val w = Walk.to(t, place)
                assertWithMessage("$place").that(w.walked).isEqualTo(minOf(place, first))
                assertWithMessage("$place").that(w.isWhole).isEqualTo(place <= first)
                val lab = w.go(t)
                assertWithMessage("$place").that(lab.got).isEmpty()
                assertWithMessage("$place").that(lab.online).isFalse()
            }
        }
    }

    @Test
    fun `half a message isn't left behind in anybody's chat`() {
        val t = streaks("Anna")
        val send = t.steps.indexOfFirst { it.once }
        // The place is right in front of Send, and still nothing is typed.
        assertThat(Walk.to(t, send).go(t).done.map { it.toString() }.none { "Write" in it }).isTrue()
    }

    @Test
    fun `paying and unknown texts end the way, a password doesn't`() {
        val t = task {
            open("Taxi")
            tap("Go o")
            open("Mail")
        }
        fun with(s: Step.() -> Step) = Walk.to(t.copy(steps = t.steps.mapIndexed { i, s -> if (i == 1) s.s() else s }), 3)
        fun turn(why: YourTurnReason) = with { copy(kind = StepKind.YOUR_TURN, doer = Doer.USER, values = StepValues(yourTurn = why)) }
        for (why in YourTurnReason.entries) {
            val isTyped = why == YourTurnReason.PASSWORD || why == YourTurnReason.CODE || why == YourTurnReason.KEYBOARD
            assertWithMessage("$why").that(turn(why).isWhole).isEqualTo(isTyped)
            assertWithMessage("$why").that(turn(why).walked).isEqualTo(if (isTyped) 3 else 1)
        }
        val asks = with { copy(kind = StepKind.TYPE, values = StepValues(askText = true)) }
        assertThat(asks.walked).isEqualTo(1)
        // A text that is always the same is typed where nobody gets it.
        assertThat(with { copy(kind = StepKind.TYPE, values = StepValues(text = "milk")) }.isWhole).isTrue()
    }

    @Test
    fun `what only pops up sometimes isn't counted`() {
        val t = task {
            open("Taxi")
            tap("Go o")
            open("Mail")
        }
        val s = t.copy(steps = t.steps.mapIndexed { i, s -> if (i == 1) s.copy(sometimes = true) else s })
        assertThat(Walk.to(s, 3).numbers).containsExactly(0, 2, 3).inOrder()
    }

    @Test
    fun `where a run has just ended only the app comes to the front`() {
        val t = streaks("Anna", "Ben")
        val send = t.steps.indexOfFirst { it.once }
        assertThat(checkNotNull(Walk.backTo(t, send)).numbers).containsExactly(0, 1, 1).inOrder()
        val taxi = t.counted.indexOfLast { it.step.kind == StepKind.OPEN_APP }
        assertThat(checkNotNull(Walk.backTo(t, t.steps.lastIndex)).numbers).containsExactly(taxi, taxi + 1, t.steps.lastIndex).inOrder()
        // The app itself couldn't be opened, so there is no way back.
        assertThat(Walk.backTo(t, 0)).isNull()
    }
}
