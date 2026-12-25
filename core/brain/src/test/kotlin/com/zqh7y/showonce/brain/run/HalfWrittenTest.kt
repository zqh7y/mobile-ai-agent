package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** The app opens with a half-written letter on top. Nobody may lose a text because a task runs. */
class HalfWrittenTest {
    private val hash = WordHash("m")
    private val marks = Marks(hash)

    private class Taxi(var letter: String?) : World() {
        var isOpen = false
        var online = false
        var note = ""

        override fun screen(now: Long): Screen = when {
            !isOpen -> screen("com.home") { icon("Taxi") }

            letter != null -> screen("com.taxi", title = "Letter") {
                text("To the office", id = "to")
                field("Your letter", id = "letter", text = letter)
                button("Attach", id = "attach")
            }

            else -> screen("com.taxi", title = "Shift") {
                text("Good morning", id = "hello")
                button(if (online) "Go offline" else "Go online", id = "go")
                field("Note for today", id = "note", text = note.ifEmpty { null })
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> {
                    note("open")
                    isOpen = true
                    if (a.atStart) letter = null
                }

                Action.Back -> {
                    note("Back")
                    letter = null
                }

                is Action.Press -> {
                    note("press")
                    online = !online
                }

                is Action.Write -> {
                    note("type ${a.text}")
                    note = a.text
                }

                else -> note(a.toString())
            }
        }
    }

    private fun shown(change: Taxi.() -> Unit = {}) = Taxi(null).apply {
        isOpen = true
        change()
    }.screen(0)

    private fun noteField() = shown { online = true }.let { s -> MarkMaker.mark(s, s.nodes.indexOfFirst { it.editable }, hash) }

    private val task = Task(
        "t",
        "Taxi",
        listOf(
            Step("s0", StepKind.OPEN_APP, values = StepValues(appPackage = "com.taxi", appName = "Taxi")),
            Step("s1", StepKind.PRESS, marks.of(shown(), "Go online", after = shown { online = true }), expected = Expected(anyChange = true)),
            Step("s2", StepKind.TYPE, noteField(), values = StepValues(text = "On my way")),
        ),
        salt = "m",
        hasRun = true,
    )

    @Test
    fun `a letter of the user stays, and the user is asked`() {
        val w = Taxi("Dear Mrs. Gold, about")
        val phone = FakePhone(w).apply { onAsk = { _, p -> listOf(RunEvent.Stop(p.now, StopReason.USER)) } }
        phone.run(task)
        assertThat(w.log).containsExactly("open")
        assertThat(w.letter).isEqualTo("Dear Mrs. Gold, about")
        assertThat(phone.questions.single()).isInstanceOf(Question.Show::class.java)
    }

    @Test
    fun `a text that the task writes itself is no reason to stay`() {
        val w = Taxi("On my way")
        val phone = FakePhone(w)
        assertThat(phone.run(task)).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "Back", "press", "type On my way").inOrder()
        assertThat(phone.questions).isEmpty()
    }
}
