package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What the first button did in the show is done already, or its page never comes again. */
class SecondDayTest {
    private val hash = WordHash("m")
    private val marks = Marks(hash)

    /** @param lost so many presses the app doesn't hear */
    private class Pills(private val left: String, private var lost: Int = 0) : World() {
        private var page = ""

        fun at(name: String): Screen = if (name.isEmpty()) {
            screen("com.home") { icon("Pills") }
        } else {
            screen("com.pills") {
                when (name) {
                    "off", "on" -> {
                        text("Pills")
                        text("Tells you when it is time")
                        text("Every day")
                        button(if (name == "on") "Turn off" else "Turn on")
                        button("History")
                    }

                    "wait" -> {
                        text("Nothing is ready yet")
                        button("Retry")
                    }

                    "hello" -> {
                        text("Good to see you")
                        button("Get started")
                    }

                    "mine" -> {
                        text("You")
                        text("Nothing was taken so far")
                        text("Since Monday")
                        button("Coming up")
                    }

                    "kitchen" -> {
                        text("Two lamps")
                        text("Both are dark")
                        text("Since Monday")
                        button("Coming up")
                    }

                    "main" -> {
                        text("Today")
                        text("One in the morning")
                        text("One in the evening")
                        button("Me")
                        button("Kitchen")
                        button("History")
                    }

                    else -> {
                        text("All of them")
                        text("A long list")
                    }
                }
            }
        }

        override fun screen(now: Long) = at(page)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> page = left

                is Action.Press -> {
                    val name = Look(on).face(a.node).name
                    note("press $name")
                    if (lost-- <= 0) page = mapOf("Turn on" to "on", "Turn off" to "off", "Get started" to "main")[name] ?: "end"
                }

                else -> note("$a")
            }
        }
    }

    private val shown = Pills("main")
    private val open = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.pills", appName = "Pills"))

    private fun press(id: String, page: String, name: String, then: String) = Step(
        id,
        StepKind.PRESS,
        marks.of(shown.at(page), name),
        expected = Expected(newScreen = true, anyChange = true, screen = Look(shown.at(then)).print(hash)),
    )

    private val turnOn = Look(shown.at("off")).print(hash).texts.let { was ->
        val now = Look(shown.at("on")).print(hash).texts
        Step("s2", StepKind.PRESS, marks.of(shown.at("off"), "Turn on"), expected = Expected(anyChange = true, shows = now - was, hides = was - now))
    }

    private fun day(w: Pills, vararg s: Step): FakePhone {
        val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
        phone.run(Task("t", "Pills", listOf(open) + s, salt = "m", hasRun = true))
        return phone
    }

    @Test
    fun `what was turned on yesterday stays on`() {
        val w = Pills("on")
        assertThat(day(w, turnOn, press("s3", "on", "History", "end")).questions).isEmpty()
        assertThat(w.log.filter { it.startsWith("press") }).containsExactly("press History")
        // Without the words that came with it nobody knows whether it is on.
        val unsure = Pills("on")
        val told = turnOn.copy(expected = turnOn.expected.copy(shows = setOf(hash.of("resting"))))
        assertThat(day(unsure, told, press("s3", "on", "History", "end")).questions).hasSize(1)
        assertThat(unsure.log.filter { it.startsWith("press") }).isEmpty()
    }

    @Test
    fun `a page that only asked to try again is left out when what it led to is here`() {
        val w = Pills("main")
        assertThat(day(w, press("s2", "wait", "Retry", "main"), press("s3", "main", "History", "end")).questions).isEmpty()
        assertThat(w.log).containsExactly("press History")
    }

    @Test
    fun `the page about himself is open already, and one that may be another room's is asked about`() {
        val mine = Pills("mine")
        assertThat(day(mine, press("s2", "main", "Me", "mine"), press("s3", "mine", "Coming up", "end")).questions).isEmpty()
        assertThat(mine.log.filter { it.startsWith("press") }).containsExactly("press Coming up")
        val room = Pills("kitchen")
        assertThat(day(room, press("s2", "main", "Kitchen", "kitchen"), press("s3", "kitchen", "Coming up", "end")).questions).hasSize(1)
        assertThat(room.log.filter { it.startsWith("press") }).isEmpty()
    }

    @Test
    fun `the button that leads in is pressed once more when the app didn't hear it, and one that counts isn't`() {
        val w = Pills("hello", lost = 1)
        assertThat(day(w, press("s2", "hello", "Get started", "main"), press("s3", "main", "History", "end")).questions).isEmpty()
        assertWithMessage("${w.log}").that(w.log.count { it == "press Get started" }).isEqualTo(2)
        val counts = Pills("main", lost = 1)
        day(counts, press("s2", "main", "Kitchen", "kitchen"), press("s3", "kitchen", "Coming up", "end"))
        assertWithMessage("${counts.log}").that(counts.log.count { it == "press Kitchen" }).isEqualTo(1)
    }
}
