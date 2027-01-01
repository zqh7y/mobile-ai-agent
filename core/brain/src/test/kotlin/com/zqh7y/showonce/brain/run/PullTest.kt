package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import org.junit.Test
import kotlin.math.roundToInt

/** Games and maps: a finger pulls something from here to there, and nothing on the page has a name. */
class PullTest {
    private fun board(day: Int, board: Box = Box(0, 300, 1_080, 1_700)) = Made(Day(day)) {
        page("home", "Tiles") {
            text("Tiles", id = "title", box = Box(40, 100, 500, 180))
            text("Score ${120 * (day + 1)}", id = "score", box = Box(600, 100, 1_000, 180))
            node(Node(viewId = "board", box = board))
            big("New game", id = "new", top = 1_740)
        }
        press { what, _ -> got += what }
    }

    private fun pulls(phone: FakePhone) = phone.effects.filterIsInstance<RunEffect.Act>().mapNotNull { it.action as? Action.SwipeOver }

    @Test
    fun `pieces are pulled from the same place to the same place, and the press after it still counts`() {
        val task = shown(board(0)) {
            pull(200, 600, 700, 620)
            pull(540, 1_500, 540, 900, millis = 700)
            tap("New game")
        }
        assertThat(task.flat.map { it.step.kind }).containsExactly(StepKind.OPEN_APP, StepKind.SWIPE, StepKind.SWIPE, StepKind.PRESS).inOrder()
        val next = board(1)
        val phone = FakePhone(next, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(next.got).hasSize(1)
        val (a, b) = pulls(phone)
        assertThat(a.swipe).isEqualTo(Swipe.RIGHT)
        assertThat(a.way(1_080, 2_400).map { (x, y) -> x.roundToInt() to y.roundToInt() }).isEqualTo(listOf(200 to 600, 700 to 620))
        assertThat(b.millis).isEqualTo(700)
    }

    @Test
    fun `a finger on a page with names pulls nothing`() {
        val page = Made(Day(0)) {
            page("home", "News") {
                text("News", id = "title", box = Box(40, 100, 500, 180))
                group(id = "card", clickable = true, box = Box(0, 300, 1_080, 1_700)) { text("Rain tomorrow", box = Box(40, 320, 800, 400)) }
                big("Save", id = "save", top = 1_740)
            }
            press { what, _ -> got += what }
        }
        val task = shown(page) {
            pull(540, 1_500, 540, 900)
            tap("Save")
        }
        assertThat(task.flat.map { it.step.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()
    }
}
