package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.StepKind
import org.junit.Test

class TwiceTest {
    private fun films(day: Int, name: String) = Made(Day(day)) {
        page("home", "Films") {
            text("For you", id = "title", box = Box(40, 100, 500, 180))
            group(id = "film", clickable = true, box = Box(0, 200, 1_080, 2_000)) { text(name, box = Box(40, 1_800, 800, 1_880)) }
            nav("Home", "Home", "Search", "Me")
            big("Next", id = "next", top = 2_040)
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `two quick presses are one step and are done as such`() {
        val task = shown(films(0, "Cats")) {
            twice(500, 900)
            tap("Next")
        }
        val step = task.flat[1].step
        assertThat(step.values.twice).isTrue()
        assertThat(step.kind).isAnyOf(StepKind.PRESS, StepKind.PRESS_PLACE)
        val next = films(1, "Cats")
        val phone = FakePhone(next, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(next.got).hasSize(2)
        assertThat(phone.effects.count { it is RunEffect.Act && (it.action as? Action.Press)?.twice == true || it is RunEffect.Act && (it.action as? Action.PressPlace)?.twice == true }).isEqualTo(1)
    }
}
