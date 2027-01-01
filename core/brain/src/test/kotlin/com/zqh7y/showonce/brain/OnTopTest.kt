package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** A finger presses what lies on top, not the smallest thing somewhere below. And a big button is a button. */
class OnTopTest {
    private fun rows(count: Int = 10, below: com.zqh7y.showonce.model.ScreenBuilder.() -> Unit): Screen = screen(APP, title = "Chats") {
        list(id = "list", box = Box(0, 200, 1_080, 2_400)) {
            for (k in 0 until count) {
                row(id = "row", box = Box(0, 200 + k * 220, 1_080, 420 + k * 220)) {
                    text("Friend $k", id = "name", box = Box(200, 230 + k * 220, 700, 300 + k * 220))
                    text("12:3$k", id = "time", box = Box(900, 230 + k * 220, 1_040, 280 + k * 220))
                }
            }
        }
        below()
    }

    private fun Screen.pressed(x: Int, y: Int): Node? = Look(this).pressedAt(x, y)?.let { nodes[it] }

    @Test
    fun `a round button floats over the list`() {
        val page = rows { icon("New chat", id = "fab", box = Box(860, 2_120, 1_040, 2_300)) }
        for ((x, y) in listOf(950 to 2_225, 870 to 2_290, 950 to 2_130)) assertWithMessage("$x $y").that(page.pressed(x, y)?.description).isEqualTo("New chat")
        // Beside it the list is still the list.
        assertThat(page.pressed(300, 2_225)?.viewId).endsWith("row")
        assertThat(page.pressed(950, 600)?.viewId).endsWith("row")
    }

    @Test
    fun `nothing is pressed through a sheet`() {
        val page = rows {
            group(id = "sheet", box = Box(0, 1_500, 1_080, 2_400)) {
                text("We use cookies", box = Box(40, 1_540, 700, 1_600))
                button("Accept", id = "accept", box = Box(40, 1_760, 1_040, 1_980))
            }
        }
        assertThat(page.pressed(300, 1_850)?.text).isEqualTo("Accept")
        for ((x, y) in listOf(300 to 1_570, 950 to 1_570, 300 to 1_700, 300 to 2_200)) {
            assertWithMessage("$x $y").that(page.pressed(x, y)?.viewId.orEmpty()).doesNotContain("row")
        }
        assertThat(page.pressed(300, 1_300)?.viewId).endsWith("row")
    }

    @Test
    fun `an empty frame over everything hides nothing`() {
        val page = rows { group(box = Box(0, 0, 1_080, 2_400)) {} }
        assertThat(page.pressed(300, 600)?.viewId).endsWith("row")
    }

    /** Some apps lay a button called "Dismiss" over the whole window, and the window of their question lies on it. */
    @Test
    fun `a veil that closes a window hides nothing, and a real button over the page does`() {
        fun page(says: String) = rows {
            node(Node(role = Role.GROUP, clickable = true, description = says, box = Box(0, 0, 1_080, 2_400)))
        }
        for (says in listOf("Dismiss", "Close sheet", "Закрыть")) assertWithMessage(says).that(page(says).pressed(300, 600)?.viewId).endsWith("row")
        assertThat(page("Start the big game now").pressed(300, 600)?.description).isEqualTo("Start the big game now")
    }

    @Test
    fun `the word on a button lets the finger through`() {
        // The part that takes the press is empty, and the picture and the word are drawn over it.
        val page = screen(APP, title = "Page") {
            group(box = Box(0, 500, 1_080, 900)) {
                node(Node(role = Role.GROUP, clickable = true, viewId = "$APP:id/click", box = Box(0, 500, 1_080, 900)))
                group(box = Box(40, 540, 900, 860)) { text("Start", box = Box(60, 600, 600, 700)) }
            }
        }
        for ((x, y) in listOf(100 to 650, 1_000 to 650, 800 to 820)) assertWithMessage("$x $y").that(page.pressed(x, y)?.viewId).endsWith("click")
    }

    @Test
    fun `the header of a web page stays on top of what is scrolled below it`() {
        val page = screen(APP, title = "Page") {
            group(role = Role.WEB, box = Box(0, 0, 1_080, 2_400)) {
                button("Menu", id = "menu", box = Box(900, 80, 1_040, 200))
                button("A long story about a small town", id = "story", box = Box(0, 40, 1_080, 700))
            }
        }
        assertThat(page.pressed(960, 140)?.text).isEqualTo("Menu")
    }

    private fun steps(page: Screen, x: Int, y: Int): StepMaker {
        val maker = StepMaker(ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("x"))
        maker.add(RawScreen(1_000, page))
        maker.add(RawTouch(2_000, TouchKind.TAP, x, y))
        maker.add(RawScreen(2_500, screen(APP, title = "Next") { text("Something else") }))
        return maker
    }

    private fun last(page: Screen, x: Int = 540, y: Int = 1_200): Step = steps(page, x, y).finish().last()

    private fun big(role: Role, text: String? = null, description: String? = null) = screen(APP, title = "Work") {
        node(Node(role = role, clickable = true, text = text, description = description, box = Box(40, 400, 1_040, 2_000)))
    }

    @Test
    fun `a big button has a name, and the rules count for it`() {
        assertThat(last(big(Role.BUTTON, "Start shift")).let { it.kind to it.mark?.name }).isEqualTo(StepKind.PRESS to "Start shift")
        assertThat(last(big(Role.BUTTON, description = "Start shift")).kind).isEqualTo(StepKind.PRESS)
        for (role in listOf(Role.BUTTON, Role.GROUP, Role.IMAGE)) {
            assertThat(last(big(role, "Pay 45 ₪")).values.yourTurn).isEqualTo(YourTurnReason.MONEY)
            assertThat(last(big(role, description = "Pay 45 ₪")).values.yourTurn).isEqualTo(YourTurnReason.MONEY)
            assertThat(steps(big(role, "SOS"), 540, 1_200).stop).isEqualTo(WatchStop.DANGER)
        }
    }

    @Test
    fun `a map and a game are places`() {
        for (page in listOf(big(Role.GROUP), big(Role.GROUP, description = "Map of the town"), big(Role.IMAGE, description = "Drawing"), big(Role.BUTTON))) {
            assertThat(last(page).kind).isEqualTo(StepKind.PRESS_PLACE)
        }
    }

    @Test
    fun `a big card in a list is one of many and no place`() {
        val page = screen(APP, title = "Lessons") {
            list(id = "cards", box = Box(0, 200, 1_080, 2_400)) {
                for ((k, name) in listOf("Lesson 1: Hello", "Lesson 2: Food").withIndex()) {
                    node(Node(role = Role.GROUP, clickable = true, description = name, viewId = "$APP:id/card", box = Box(40, 220 + k * 1_000, 1_040, 1_200 + k * 1_000)))
                }
            }
        }
        assertThat(last(page, y = 1_700).kind).isEqualTo(StepKind.PICK_IN_LIST)
    }

    private companion object {
        const val APP = "com.example.app"
    }
}
