package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import org.junit.Test

/** "Always Anna" or "whatever is first in the list". */
class ListsAcceptanceTest : AcceptanceTest() {
    private class Chat(val name: String, val message: String = "", val time: String = "10:32")

    /** A chat list. [first] is the number of the first row on the screen, if the app tells it. */
    private fun chats(vararg rows: Chat, target: Int = 0, first: Int? = null): Scene = scene(title = "Chats") {
        text("Chats", id = "title")
        val made = ArrayList<Int>()
        list(id = "list", box = Box(0, 260, 1080, 2300)) {
            rows.forEachIndexed { i, chat -> made += chatRow(chat, top = 260 + i * 190, number = first?.plus(i)) }
        }
        made.getOrElse(target) { 0 }
    }

    private fun ScreenBuilder.chatRow(chat: Chat, top: Int, number: Int? = null): Int =
        row(id = "row", number = number, box = Box(0, top, 1080, top + 190)) {
            text(chat.name, id = "name", box = Box(40, top + 25, 700, top + 85))
            if (chat.message.isNotEmpty()) text(chat.message, id = "message", box = Box(40, top + 95, 800, top + 155))
            text(chat.time, id = "time", box = Box(880, top + 25, 1040, top + 85))
        }

    private fun Scene.byName(): Step = step(StepKind.PICK_IN_LIST)

    private fun Scene.byPosition(): Step = step(StepKind.PICK_IN_LIST, StepValues(byPosition = true))

    private val anna = Chat("Anna", "See you at eight")
    private val ben = Chat("Ben", "Thanks")
    private val mia = Chat("Mia", "On my way")
    private val work = Chat("Work", "Meeting moved")
    private val shownAnna = chats(ben, anna, mia, target = 1)

    @Test
    fun `the row with this name, wherever it stands today`() {
        assertPresses(shownAnna.byName(), shownAnna)
        assertPresses(shownAnna.byName(), chats(work, Chat("Leo", "Hi"), ben, Chat("Anna", "Lunch?"), mia, target = 3))
        assertPresses(shownAnna.byName(), chats(Chat("Anna", "Thanks", "11:05"), ben, target = 0))
        // In capitals, with direction marks, without ё: still the same person.
        assertPresses(shownAnna.byName(), chats(ben, Chat("\u2068ANNA\u2069"), target = 1))
        val alyona = chats(work, Chat("Алёна", "Уже еду"), target = 1)
        assertPresses(alyona.byName(), chats(Chat("Алена", "Ок"), work, target = 0))
    }

    @Test
    fun `somebody with almost the same name in the same place`() {
        listOf(
            "Anna" to "Anne",
            "Anna" to "Anna K.",
            "Daniel" to "Daniela",
            "Mom" to "Tom",
            "Дима" to "Дина",
            "Саша" to "Саша Сантехник",
            "דנה" to "דינה",
            "Room 12" to "Room 14",
            "+7 916 555-01-12" to "+7 916 555-01-21",
        ).forEach { (name, other) ->
            val step = chats(ben, Chat(name, "See you at eight"), mia, target = 1).byName()
            expect.withMessage("'%s' instead of '%s'", other, name)
                .that(step.on(chats(ben, Chat(other, "See you at eight"), mia).screen))
                .isNotInstanceOf(Answer.Found::class.java)
        }
    }

    @Test
    fun `somebody with almost the same name stands above the right one`() {
        assertPresses(shownAnna.byName(), chats(Chat("Anna K.", "See you at eight"), ben, anna, target = 2))
        val mama = chats(work, Chat("Мама", "Увидимся"), target = 1)
        assertPresses(mama.byName(), chats(Chat("Маша", "Увидимся"), Chat("Мама", "Позвони"), target = 1))
    }

    @Test
    fun `two rows with the same name, so ask`() =
        assertAnswers<Answer.Unsure>(shownAnna.byName(), chats(Chat("Anna", "Hi"), ben, Chat("Anna", "Lunch?")).screen)

    @Test
    fun `the name is only in a message`() {
        val now = chats(Chat("Ben", "Anna"), Chat("Work", "Anna joined the group"), mia)
        assertNeverPresses(shownAnna.byName(), now.screen)
        assertPresses(shownAnna.byName(), chats(Chat("Ben", "Anna"), Chat("Anna", "Ben"), target = 1))
    }

    @Test
    fun `the name isn't in the list, so scroll on`() =
        assertAnswers<Answer.NotHereYet>(shownAnna.byName(), chats(ben, mia, work).screen)

    @Test
    fun `the button in the row of the right person`() {
        fun people(vararg names: String, target: Int = 0) = scene(title = "People") {
            text("People", id = "title")
            val buttons = ArrayList<Int>()
            list(id = "people", box = Box(0, 260, 1080, 2300)) {
                names.forEachIndexed { i, name ->
                    val top = 260 + i * 190
                    row(id = "person", box = Box(0, top, 1080, top + 190)) {
                        text(name, id = "name", box = Box(40, top + 60, 600, top + 120))
                        buttons += button("Call", id = "call", box = Box(800, top + 30, 1040, top + 160))
                    }
                }
            }
            buttons[target]
        }
        val step = people("Anna", "Ben", "Mia").byName()
        assertPresses(step, people("Anna", "Ben", "Mia"))
        assertPresses(step, people("Ben", "Leo", "Anna", target = 2))
        assertNeverPresses(step, people("Ben", "Leo", "Mia").screen)
    }

    private val episodes =
        chats(Chat("12: The Danube", "38 min"), Chat("11: The Nile", "41 min"), Chat("10: The Volga"))
    private val newer = Chat("13: The Ganges", "44 min")
    private val old = Chat("12: The Danube", "38 min")

    @Test
    fun `always the first one, whatever it is called today`() {
        assertPresses(episodes.byPosition(), chats(newer, old, Chat("11: The Nile", "41 min")))
        assertPresses(episodes.byPosition(), chats(Chat("Something else"), Chat("Bonus")))
    }

    @Test
    fun `an ad isn't the first one`() {
        listOf("Sponsored", "Ad", "Реклама", "ממומן").forEach { word ->
            val now = chats(Chat("Shoes 50% off", word), newer, old, target = 1)
            expect.withMessage("ad with '%s'", word)
                .that((episodes.byPosition().on(now.screen) as? Answer.Found)?.node)
                .isEqualTo(now.target)
        }
    }

    @Test
    fun `a header isn't the first one`() {
        val now = scene(title = "Chats") {
            text("Chats", id = "title")
            var first = -1
            list(id = "list", box = Box(0, 260, 1080, 2300)) {
                text("Today", id = "header", box = Box(40, 280, 300, 340))
                first = chatRow(newer, top = 360)
                chatRow(old, top = 550)
            }
            first
        }
        assertPresses(episodes.byPosition(), now)
    }

    @Test
    fun `a banner with news isn't the first one`() {
        val now = scene(title = "Chats") {
            text("Chats", id = "title")
            var first = -1
            list(id = "list", box = Box(0, 260, 1080, 2300)) {
                row(id = "banner", box = Box(0, 260, 1080, 560)) {
                    text("New: listen offline", id = "banner_title", box = Box(40, 280, 700, 340))
                    button("Got it", id = "banner_button", box = Box(40, 400, 400, 530))
                }
                first = chatRow(newer, top = 560)
                chatRow(old, top = 750)
            }
            first
        }
        assertPressesNothingElse(episodes.byPosition(), now)
    }

    @Test
    fun `the first row looks different from the others, so ask`() {
        val now = scene(title = "Chats") {
            text("Chats", id = "title")
            var card = -1
            list(id = "list", box = Box(0, 260, 1080, 2300)) {
                card = row(id = "card", box = Box(0, 260, 1080, 1160)) {
                    icon(description = "Cover", id = "cover", clickable = false, box = Box(40, 280, 1040, 880))
                    text("A journey in ten parts", id = "card_title", box = Box(40, 900, 700, 960))
                    button("Play", id = "card_play", box = Box(760, 900, 1040, 1032))
                }
                chatRow(newer, top = 1160)
                chatRow(old, top = 1350)
            }
            card
        }
        assertAnswers<Answer.Unsure>(episodes.byPosition(), now.screen)
    }

    @Test
    fun `the first row on the screen isn't the first one in the list`() {
        val step = chats(newer, old, first = 0).byPosition()
        assertPresses(step, chats(old, newer, first = 0))
        assertNeverPresses(step, chats(Chat("7: The Rhine"), Chat("6: The Seine"), first = 6).screen)
    }

    @Test
    fun `an empty list has no first one`() {
        val empty = scene(title = "Chats") {
            text("Chats", id = "title")
            list(id = "list", box = Box(0, 260, 1080, 2300)) {
                text("No episodes yet", id = "empty", box = Box(200, 900, 880, 960))
            }
        }
        assertNeverPresses(episodes.byPosition(), empty.screen)
    }
}
