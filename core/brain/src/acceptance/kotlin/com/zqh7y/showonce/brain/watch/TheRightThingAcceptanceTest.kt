package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** A step says what the finger did, and a press that wasn't understood is told to the user (sections 3.3, 6.1 and 6.2). */
class TheRightThingAcceptanceTest : WatchAcceptanceTest() {
    private var target = 0

    /** More than a third of the page, like the one button of a time clock, a panic app or a shop at the till. */
    private fun big(name: String) = screen(APP, title = "Today") {
        text("Dana")
        target = button(name, box = Box(40, 700, 1_040, 1_700))
        text("Version 3", box = Box(40, 2_200, 400, 2_260))
    }

    private val after = screen(APP, title = "Thank you") {
        text("All good")
        text("See you tomorrow")
    }

    @Test
    fun `a big button is called by its name`() {
        val s = show {
            finger(big("Start shift"))
            press(target, after)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(Start shift)")
    }

    @Test
    fun `a big button that pays belongs to the user, and SOS ends the show`() {
        val pay = show {
            finger(big("Pay 45 ₪"))
            press(target, after)
        }
        expect.withMessage("Pay").that(pay.steps().last().values.yourTurn).isEqualTo(YourTurnReason.MONEY)
        val sos = show {
            finger(big("SOS"))
            press(target, after)
        }
        expect.withMessage("SOS stops").that(sos.stopped).isTrue()
        expect.withMessage("SOS").that(sos.line()).isEqualTo("open($APP)")
    }

    @Test
    fun `a big card in a list is picked by its name`() {
        var second = 0
        val news = screen(APP, title = "Lessons") {
            list(id = "cards", box = Box(0, 200, 1_080, 2_300)) {
                listOf("Lesson 1: Hello", "Lesson 2: Food").forEachIndexed { i, name ->
                    val box = Box(40, 220 + i * 1_000, 1_040, 1_200 + i * 1_000)
                    second = node(Node(role = Role.GROUP, clickable = true, text = name, viewId = "$APP:id/card", box = box))
                }
            }
        }
        val s = show {
            finger(news)
            press(second, after)
        }
        assertThat(s.steps().last().kind).isNotEqualTo(StepKind.PRESS_PLACE)
    }

    @Test
    fun `a finger on something that lies on top of the page`() {
        // A sheet of the page itself, drawn over a list. Where the finger is, only "Accept" can be seen.
        val page = screen(APP, title = "News") {
            list(id = "list", box = Box(0, 200, 1_080, 2_400)) {
                for (k in 0 until 8) {
                    row(id = "row", box = Box(0, 200 + k * 260, 1_080, 460 + k * 260)) {
                        text("Story $k", id = "name", box = Box(40, 260 + k * 260, 500, 320 + k * 260))
                    }
                }
            }
            group(id = "sheet", clickable = false, box = Box(0, 1_500, 1_080, 2_400)) {
                text("We use cookies", box = Box(40, 1_540, 700, 1_600))
                button("Accept", id = "accept", box = Box(40, 1_760, 1_040, 1_980))
            }
        }
        val s = show(hiding = setOf(APP)) {
            finger(page)
            // In the middle of "Accept", and behind it lies the name of a row.
            touch(300, 1_850, after)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(Accept)")
    }

    @Test
    fun `a finger on the plain text of a sheet doesn't press the row behind it`() {
        val page = screen(APP, title = "News") {
            list(id = "list", box = Box(0, 200, 1_080, 2_400)) {
                for (k in 0 until 8) row(id = "row", box = Box(0, 200 + k * 260, 1_080, 460 + k * 260)) { text("Story $k", id = "name") }
            }
            group(id = "sheet", clickable = false, box = Box(0, 1_500, 1_080, 2_400)) {
                text("We use cookies", box = Box(40, 1_540, 1_040, 1_720))
                button("Accept", id = "accept", box = Box(40, 1_860, 1_040, 2_060))
            }
        }
        val steps = show(hiding = setOf(APP)) {
            finger(page)
            touch(700, 1_600, page)
        }.steps()
        assertWithMessage("rows in the steps").that(steps.mapNotNull { it.mark?.row?.name }).isEmpty()
    }

    @Test
    fun `a round button that floats over a list`() {
        val page = screen(APP, title = "Chats") {
            list(id = "list", box = Box(0, 200, 1_080, 2_400)) {
                for (k in 0 until 10) {
                    row(id = "row", box = Box(0, 200 + k * 220, 1_080, 420 + k * 220)) {
                        text("Friend $k", id = "name", box = Box(200, 230 + k * 220, 700, 300 + k * 220))
                        text("12:3$k", id = "time", box = Box(900, 230 + k * 220, 1_040, 280 + k * 220))
                    }
                }
            }
            icon("New chat", id = "fab", box = Box(860, 2_120, 1_040, 2_300))
        }
        val s = show(hiding = setOf(APP)) {
            finger(page)
            // Upper half of the round button. Behind it stands the time of a chat.
            touch(950, 2_225, after)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(New chat)")
    }

    private var field = 0
    private var save = 0
    private val empty = screen(APP, title = "Notes") {
        text("All notes")
        target = button("New note", id = "add")
        text("Shopping list")
        text("Things to fix")
        text("Books to read")
    }
    private val withMilk = screen(APP, title = "Notes") {
        text("All notes")
        button("New note", id = "add")
        text("Shopping list")
        text("Things to fix")
        text("Books to read")
        text("Milk")
    }

    private fun editor(typed: String? = null) = screen(APP, title = "New note") {
        text("Write something")
        field = field("Title", id = "title", text = typed)
        save = button("Save", id = "save")
        text("Pinned")
        text("Colour")
    }

    @Test
    fun `Save closes its page at once, and that is not the way back`() {
        val s = show {
            finger(empty)
            press(target, editor())
            press(field)
            type(field, "Milk")
            see(editor("Milk"))
            // The app closes the page so fast that Android never says what was pressed.
            finger(withMilk)
        }
        val asked = s.orders.any { it is Order.Which || it == Order.Missed }
        val line = s.line()
        assertWithMessage("'%s' and nobody was asked", line).that(asked || line.endsWith("press(Save)")).isTrue()
    }

    @Test
    fun `whoever goes on after a missed press keeps what he did`() {
        val page = screen(APP, title = "Notes") {
            text("All notes")
            text("Shopping list")
            text("Things to fix")
            text("Books to read")
            // A plus without a name.
            icon(box = Box(880, 2_100, 1_000, 2_220))
        }
        val s = show {
            finger(page)
            pressSomething(editor())
            press(field)
            type(field, "Milk")
            see(editor("Milk"))
            press(save, page)
        }
        assertThat(s.orders).contains(Order.Missed)
        val line = s.line()
        val told = s.orders.count { it == Order.Missed } > 1
        assertWithMessage("'%s': the text and Save are gone, and nobody said so", line).that(told || "type(Milk)" in line).isTrue()
    }

    @Test
    fun `typing in a field that can't be found on the page isn't lost without a word`() {
        val s = show {
            finger(empty)
            press(target, screen(APP, title = "New note") { text("Loading") })
            paste("Milk")
            see(editor("Milk"))
        }
        val line = s.line()
        assertWithMessage("'%s' and nobody was told", line).that("Milk" in line || Order.Missed in s.orders).isTrue()
    }

    private var anna = 0
    private var message = 0

    /** Like every chat page: the way back at the top left, then the name. */
    private fun chat(title: String, typed: String? = null) = screen(APP, title = "Chat") {
        icon("Navigate up", id = "back", box = Box(0, 80, 130, 210))
        text(title, id = "title", box = Box(180, 100, 800, 170))
        list(id = "messages", box = Box(0, 260, 1_080, 2_100)) { row(id = "bubble", clickable = false) { text("Hi there", id = "body") } }
        message = field(hint = "Message", id = "entry", text = typed, box = Box(40, 2_180, 900, 2_300))
        icon("Send", id = "send", box = Box(920, 2_180, 1_040, 2_300))
    }

    @Test
    fun `the person is the title of the chat, not the arrow beside it`() {
        val people = screen(APP, title = "Chats") {
            text("Chats", id = "toolbar")
            list(id = "list") {
                anna = row(id = "row") {
                    text("Anna", id = "name")
                    text("Hi there", id = "last")
                }
                row(id = "row") {
                    text("Ben", id = "name")
                    text("Hi there", id = "last")
                }
            }
        }
        fun personIn(title: String): String? = show {
            finger(people)
            press(anna, chat(title))
            press(message)
            type(message, "On my way")
        }.steps().last().person
        expect.that(personIn("Anna")).isEqualTo("Anna")
        // The list calls her Anna, the chat calls her by the name she gave herself.
        expect.that(personIn("Annie Cohen")).isEqualTo("Annie Cohen")
    }
}
