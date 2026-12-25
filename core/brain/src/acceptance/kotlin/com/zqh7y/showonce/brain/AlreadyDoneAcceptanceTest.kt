package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import org.junit.Test

/** The job is done already, so pressing would undo it. */
class AlreadyDoneAcceptanceTest : AcceptanceTest() {
    private fun shift(word: String, id: String? = "go", more: String? = null): Scene = scene(title = "Shift") {
        text("Shift", id = "title".takeIf { id != null })
        text("Good morning", id = "line".takeIf { id != null })
        val target = button(word, id = id)
        if (more != null) text(more, id = "more".takeIf { id != null })
        target
    }

    private val on = StepValues(switchOn = true)
    private val off = StepValues(switchOn = false)
    private val flip = StepValues(switchOn = null)

    /** A page of switches. The test is about the one called "Notifications". */
    private fun settings(vararg switches: Pair<String, Boolean>): Scene = scene(title = "Chat") {
        text("Chat", id = "title")
        var target = -1
        list(id = "list") {
            switches.forEach { (name, isOn) ->
                val row = switchRow(name, isOn)
                if (name == "Notifications") target = row
            }
        }
        target
    }

    private fun assertDone(step: Step, now: Scene) =
        assertThat(step.on(now.screen)).isEqualTo(Answer.AlreadyDone)

    @Test
    fun `the button says what it said after the press`() {
        val step = shift("Go online").step(after = shift("Go offline").screen)
        assertDone(step, shift("Go offline"))
    }

    @Test
    fun `the place says it, in an app without ids`() {
        val step = shift("Подписаться", id = null).step(after = shift("Вы подписаны", id = null).screen)
        assertDone(step, shift("Вы подписаны", id = null))
    }

    @Test
    fun `the button is there again, so press it`() {
        val step = shift("Go online").step(after = shift("Go offline").screen)
        assertPresses(step, shift("Go online"))
        assertPresses(step, shift("Go online", more = "Go offline"))
    }

    @Test
    fun `the words are on the screen, but not in the place of the button`() {
        val step = shift("Follow").step(after = shift("Following").screen)
        val feed = scene(title = "Shift") {
            text("Shift", id = "title")
            horizontal(id = "tabs") {
                button("For you", id = "tab_1", role = Role.TAB)
                button("Following", id = "tab_2", role = Role.TAB)
            }
            text("Nothing new", id = "empty")
        }
        assertThat(step.on(feed.screen)).isNotEqualTo(Answer.AlreadyDone)
        assertNeverPresses(step, feed.screen)
    }

    @Test
    fun `another word is only done when it was seen after the press`() {
        val answer = shift("Go online").step(after = null).on(shift("Go offline").screen)
        assertThat(answer).isNotEqualTo(Answer.AlreadyDone)
        assertThat(answer).isNotInstanceOf(Answer.Found::class.java)
    }

    @Test
    fun `a button that never changes its words is pressed every time`() {
        val step = shift("Refresh").step(after = shift("Refresh").screen)
        assertPresses(step, shift("Refresh"))
    }

    @Test
    fun `a switch is only pressed when it isn't in the wanted position`() {
        val turnOn = settings("Notifications" to false, "Sounds" to false).step(StepKind.SET_SWITCH, on)
        assertPresses(turnOn, settings("Notifications" to false, "Sounds" to false))
        assertDone(turnOn, settings("Notifications" to true, "Sounds" to false))
        val turnOff = settings("Notifications" to true, "Sounds" to true).step(StepKind.SET_SWITCH, off)
        assertPresses(turnOff, settings("Notifications" to true, "Sounds" to true))
        assertDone(turnOff, settings("Notifications" to false, "Sounds" to true))
    }

    @Test
    fun `a switch that has to be flipped is pressed in both positions`() {
        val step = settings("Notifications" to false, "Sounds" to true).step(StepKind.SET_SWITCH, flip)
        assertPresses(step, settings("Notifications" to false, "Sounds" to true))
        assertPresses(step, settings("Notifications" to true, "Sounds" to true))
    }

    @Test
    fun `the switch in the old place isn't the one that counts`() {
        val step = settings("Notifications" to false, "Sounds" to false).step(StepKind.SET_SWITCH, on)
        assertPresses(step, settings("Sounds" to true, "Notifications" to false))
        assertDone(step, settings("Sounds" to false, "Notifications" to true))
    }

    @Test
    fun `a check box or a switch that is pressed itself, not its row`() {
        fun checkBox(isOn: Boolean) = scene(title = "Shopping") {
            text("Shopping", id = "title")
            switch(isOn, "Milk", id = "item", role = Role.CHECKBOX)
        }

        fun switchWithLabel(isOn: Boolean) = scene(title = "Reading") {
            var target = -1
            horizontal(id = "line") {
                text("Large text", id = "label")
                target = switch(isOn, id = "large")
            }
            target
        }
        listOf(::checkBox, ::switchWithLabel).forEach { page ->
            val step = page(false).step(StepKind.SET_SWITCH, on)
            assertPresses(step, page(false))
            assertDone(step, page(true))
        }
    }
}
