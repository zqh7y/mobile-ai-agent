package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** An entry of a list is judged by its name. What stands below was written by somebody else and says nothing about the press. */
class RowWordsTest {
    /** One entry: who, the last message, and when. */
    private data class Chat(val name: String, val last: String, val time: String)

    /** Apps build their lists in many ways. Each one draws an entry and gives the thing that is pressed. */
    private enum class Kit(val draw: ScreenBuilder.(Chat, Box) -> Int) {
        LINES({ c, b ->
            row(id = "row", box = b) {
                text(c.name, id = "name")
                text(c.last, id = "last")
                text(c.time, id = "date")
            }
        }),

        /** The entry lies in a frame that can be pushed aside. */
        IN_A_FRAME({ c, b ->
            var inner = -1
            group(id = "swipe", box = b) {
                inner = group(id = "front", clickable = true, box = b) {
                    text(c.name, id = "name")
                    text(c.last, id = "last")
                    text(c.time, id = "date")
                }
            }
            inner
        }),

        /** The entry is a card, and the page can be seen all around it. */
        CARDS({ c, b ->
            var card = -1
            group(id = "item", box = b) {
                card = group(id = "card", clickable = true, box = Box(b.left + 40, b.top + 16, b.right - 40, b.bottom - 16)) {
                    text(c.name, id = "name")
                    text(c.last, id = "last")
                    text(c.time, id = "date")
                }
            }
            card
        }),

        /** The hour and a button stand beside what opens the chat. */
        BESIDE({ c, b ->
            var front = -1
            group(id = "line", box = b) {
                front = group(id = "open", clickable = true, box = Box(b.left, b.top, b.right - 300, b.bottom)) {
                    text(c.name, id = "name")
                    text(c.last, id = "last")
                }
                text(c.time, id = "date", box = Box(b.right - 290, b.top + 60, b.right - 190, b.top + 120))
                button("Reply", id = "more", box = Box(b.right - 180, b.top + 40, b.right - 20, b.top + 160))
            }
            front
        }),
        ONE_TEXT({ c, b -> row(description = "${c.name}\n${c.last}\n${c.time}", box = b) {} }),
        COMMAS({ c, b -> row(description = "${c.name}, ${c.last}, ${c.time}", box = b) {} }),
        SENTENCES({ c, b -> row(description = "${c.name}. Received today at ${c.time}. ${c.last}", box = b) {} }),

        /** Read aloud as a whole, and written line by line as well. */
        BOTH({ c, b ->
            row(description = "${c.name}, ${c.last}, ${c.time}", box = b) {
                text(c.name, id = "name")
                text(c.last, id = "last")
                text(c.time, id = "date")
            }
        }),
    }

    /** Where nobody can tell the name from the message, the app asks the next day. */
    private val named = Kit.entries - setOf(Kit.COMMAS, Kit.SENTENCES)

    private fun chats(kit: Kit, chats: List<Chat>): Pair<Screen, List<Int>> {
        val rows = ArrayList<Int>()
        val s = screen("com.chat", title = "Chats") {
            list(id = "chats", box = Box(0, 200, 1_080, 2_300)) {
                chats.forEachIndexed { n, c -> rows += kit.draw(this, c, Box(0, 200 + n * 200, 1_080, 400 + n * 200)) }
            }
        }
        return s to rows
    }

    private fun withLast(kit: Kit, last: String): Pair<Screen, Int> =
        chats(kit, listOf(Chat("Ben", "Hi", "12:41"), Chat("Anna", last, "12:30"), Chat("Dana", "Ok", "11:05"))).let { (s, rows) -> s to rows[1] }

    private val asked = listOf(
        "call me", "Send me the photos", "I'll delete it tomorrow", "Let's book a table", "I'll post it", "Позвони мне", "Отправь фото", "Удали это", "תתקשר אליי", "שלח לי",
    )
    private val risky = listOf(
        "buy bread", "Pay the rent, please", "Купи молока", "my insulin dose is 5", "unlock the door", "Открой дверь", "delete account and be happy", "SOS", "112", "call 112", "Экстренный случай",
        "תשלום מחר",
    )

    @Test
    fun `what somebody wrote doesn't make the entry a button that sends`() {
        for (kit in Kit.entries) {
            for (last in asked) {
                val (s, row) = withLast(kit, last)
                assertWithMessage("$kit: $last").that(Danger.isOnce(Look(s), row)).isFalse()
            }
        }
    }

    @Test
    fun `and no bank, no lock and no call for help`() {
        for (kit in Kit.entries) {
            for (last in asked + risky) {
                val (s, row) = withLast(kit, last)
                assertWithMessage("$kit: $last").that(Guard.press(Look(s), row)).isNull()
            }
        }
    }

    @Test
    fun `in the show it is a person that was picked`() {
        for (kit in named) {
            for (last in asked + risky) {
                val (s, row) = withLast(kit, last)
                val b = s.nodes[row].box
                val chat = screen("com.chat", "Anna") {
                    text("Anna", id = "title")
                    field(hint = "Message", id = "entry")
                }
                val raw = listOf<Raw>(RawScreen(1_000, s), RawTouch(1_500, TouchKind.TAP, b.centerX, b.centerY), RawScreen(2_000, chat))
                val steps = StepMaker.makeSteps(raw, ShowContext("own", setOf("home"), LocalDate.of(2026, 12, 25), appName = { it }), WordHash("m"))
                val pick = steps.single { it.kind != StepKind.OPEN_APP }
                assertWithMessage("$kit: $last").that(listOf(pick.kind, pick.mark?.row?.name, pick.once, pick.person)).isEqualTo(listOf(StepKind.PICK_IN_LIST, "Anna", false, null))
            }
        }
    }

    @Test
    fun `the name itself counts`() {
        val twice = listOf("Call Anna", "Send feedback", "Delete chat", "Позвонить Анне", "Отправить отзыв", "מחק צ'אט")
        val rules = mapOf(
            "SOS" to Rule.EMERGENCY,
            "Emergency call" to Rule.EMERGENCY,
            "Call 112" to Rule.EMERGENCY,
            "Buy tickets" to Rule.MONEY,
            "Transfer" to Rule.MONEY,
            "Удалить аккаунт" to Rule.DELETE_ACCOUNT,
            "Unlock door" to Rule.LOCK,
            "Start bolus" to Rule.HEALTH,
        )
        for (kit in Kit.entries) {
            fun entry(name: String) = chats(kit, listOf(Chat("Ben", "Hi", "12:41"), Chat(name, "See you", "12:30"), Chat("Dana", "Ok", "11:05"))).let { (s, rows) -> Look(s) to rows[1] }
            for (name in twice) assertWithMessage("$kit: $name").that(entry(name).let { (l, row) -> Danger.isOnce(l, row) }).isTrue()
            for ((name, rule) in rules) assertWithMessage("$kit: $name").that(entry(name).let { (l, row) -> Guard.press(l, row) }).isEqualTo(rule)
        }
    }

    /** In a dialler the whole entry calls. Then a picture or the makers' own words for the entry say so. */
    @Test
    fun `what the makers say about an entry counts, too`() {
        fun recents(words: String?, picture: String?): Pair<Look, Int> {
            var anna = -1
            val s = screen("com.phone", title = "Recents") {
                list(id = "recents", box = Box(0, 200, 1_080, 2_300)) {
                    for ((n, name) in listOf("Ben", "Anna", "Dana").withIndex()) {
                        val row = row(id = "row", description = words?.format(name), box = Box(0, 200 + n * 200, 1_080, 400 + n * 200)) {
                            text(name, id = "name")
                            text("Mobile", id = "kind")
                            text("12:30", id = "date")
                            icon(picture, clickable = false)
                        }
                        if (name == "Anna") anna = row
                    }
                }
            }
            return Look(s) to anna
        }
        fun once(words: String?, picture: String?) = recents(words, picture).let { (l, row) -> Danger.isOnce(l, row) }
        for (says in listOf("Call %s", "Позвонить: %s")) assertWithMessage("%s", says).that(once(says, null)).isTrue()
        for (says in listOf("Call", "Позвонить", "חייג")) assertWithMessage(says).that(once(null, says)).isTrue()
        for (says in listOf("Missed call", "Outgoing call", "Пропущенный вызов", "Anna's photo")) assertWithMessage(says).that(once(null, says)).isFalse()
        assertThat(once(null, null)).isFalse()
    }

    /** "Continue" with the sum below it stands at the end of many lists. It is no news from anybody. */
    @Test
    fun `a button at the end of a list is no entry`() {
        fun cart(framed: Boolean, vararg lines: String): Rule? {
            var button = -1
            val s = screen("com.pizza", title = "Your choice") {
                list(id = "all", box = Box(0, 200, 1_080, 2_300)) {
                    for ((n, name) in listOf("Margherita", "Lemonade").withIndex()) {
                        row(id = "row", box = Box(0, 200 + n * 200, 1_080, 400 + n * 200)) {
                            icon(id = "photo", clickable = false)
                            text(name, id = "name")
                            text("Large", id = "size")
                        }
                    }
                    val b = Box(0, 600, 1_080, 760)
                    val inside: ScreenBuilder.() -> Unit = { for (l in lines) text(l) }
                    if (framed) group(box = b) { button = group(clickable = true, box = b, inside = inside) } else button = group(clickable = true, box = b, inside = inside)
                }
            }
            return Guard.press(Look(s), button)
        }
        for (framed in listOf(false, true)) {
            assertThat(cart(framed, "Continue", "45 ₪")).isEqualTo(Rule.MONEY)
            assertThat(cart(framed, "Continue", "Pay by card")).isEqualTo(Rule.MONEY)
            // The hour says when the pizza comes, not when somebody wrote.
            assertThat(cart(framed, "Continue", "12:30", "45 ₪")).isEqualTo(Rule.MONEY)
            assertThat(cart(framed, "Continue", "Step 2 of 3")).isNull()
        }
    }

    /** Where a name ends in one long line, only the hour of a message tells. Without it everything counts, and in doubt it is money. */
    @Test
    fun `one line with commas is judged as a whole, unless it is a message with its hour`() {
        fun entry(line: String): Rule? {
            var second = -1
            val s = screen("com.pay", title = "Templates") {
                list(id = "all", box = Box(0, 200, 1_080, 2_300)) {
                    for (n in 0..2) {
                        val row = row(id = "row", description = if (n == 1) line else "Rent, every month, card 1", box = Box(0, 200 + n * 200, 1_080, 400 + n * 200)) {}
                        if (n == 1) second = row
                    }
                }
            }
            return Guard.press(Look(s), second)
        }
        assertThat(entry("Kyivstar, top up the phone, any amount")).isEqualTo(Rule.MONEY)
        assertThat(entry("Ticket 5, buy until 12:30")).isEqualTo(Rule.MONEY)
        assertThat(entry("Anna, top up my phone please, 12:30")).isNull()
    }

    /** What the entry is called doesn't depend on whether it lies in a frame, also when two of them are called the same. */
    @Test
    fun `a frame around an entry changes nothing`() {
        val hash = WordHash("m")
        val lists = listOf(
            listOf(Chat("Anna", "Hi", "12:41"), Chat("Mia", "Ok", "12:30"), Chat("Mia", "See you", "11:05"), Chat("Dana", "Ok", "10:00")),
            listOf(Chat("Room 1", "free", "12:41"), Chat("Room 2", "free", "12:30"), Chat("Room 3", "taken", "11:05")),
            listOf(Chat("Grant", "Hi", "12:41"), Chat("Call", "Hi", "12:41"), Chat("Book club (3)", "Hi", "12:41")),
        )
        for (chats in lists) {
            for (n in chats.indices) {
                fun told(kit: Kit): List<Any?> = chats(kit, chats).let { (s, rows) ->
                    val m = MarkMaker.mark(Look(s), rows[n], hash)
                    val answer = Finder().find(Look(s), Step("s", StepKind.PICK_IN_LIST, m), hash)
                    listOf(m.row, m.line, m.lineAway, m.text, m.title, m.exact, m.numberIsName, m.doubles, (answer as? Answer.Found)?.node?.let(rows::indexOf))
                }
                val plain = told(Kit.LINES)
                for (kit in listOf(Kit.IN_A_FRAME, Kit.CARDS)) assertWithMessage("$kit: ${chats[n]}").that(told(kit)).isEqualTo(plain)
            }
        }
    }

    /** Grant, Mark and Will are people, too. If the name were taken for a button, the last message would become the name of the entry. */
    @Test
    fun `somebody who is called like a button is found by name, and nobody else who wrote the same`() {
        val hash = WordHash("m")
        for (kit in named) {
            for (name in listOf("Grant", "Mark", "Will", "Skip", "Next", "Support", "Help", "Continue", "Помощь", "Поиск", "עזרה", "Book club")) {
                val (s, rows) = chats(kit, listOf(Chat("Ben", "Hi", "12:41"), Chat(name, "Ok", "12:30"), Chat("Dana", "See you", "11:05")))
                val mark = MarkMaker.mark(Look(s), rows[1], hash)
                assertWithMessage("$kit: $name").that(mark.row?.name).isEqualTo(name)
                val (next, now) = chats(kit, listOf(Chat("Dana", "Ok", "09:15"), Chat("Ben", "Hi", "08:41"), Chat(name, "Thanks", "06:05")))
                val answer = Finder().find(Look(next), Step("s", StepKind.PICK_IN_LIST, mark), hash)
                assertWithMessage("$kit: $name").that((answer as? Answer.Found)?.node).isEqualTo(now[2])
            }
        }
    }

    /** The big button below a title is no entry: it may say something else tomorrow. */
    @Test
    fun `a big button in an entry stays a button`() {
        fun maps(word: String, below: String?): Pair<Look, Int> {
            var button = -1
            val s = screen("com.maps", title = "Maps") {
                list(id = "maps", box = Box(0, 200, 1_080, 2_300)) {
                    for ((n, city) in listOf("Paris", "Berlin", "Rome").withIndex()) {
                        val top = 200 + n * 300
                        group(id = "map", box = Box(0, top, 1_080, top + 300)) {
                            text(city, id = "city", box = Box(40, top + 10, 600, top + 70))
                            val b = group(id = "load", clickable = true, box = Box(40, top + 80, 1_040, top + 290)) {
                                text(if (n == 1) word else "Download", id = "word")
                                if (below != null) text(below, id = "size")
                            }
                            if (n == 1) button = b
                        }
                    }
                }
            }
            return Look(s) to button
        }
        val hash = WordHash("m")
        for (below in listOf(null, "120 MB")) {
            val (look, button) = maps("Download", below)
            val mark = MarkMaker.mark(look, button, hash)
            assertWithMessage("$below").that(listOf(mark.row?.name, mark.row?.whole)).isEqualTo(listOf("Berlin", false))
            val step = Step("s", StepKind.PRESS, mark)
            assertWithMessage("$below").that((Finder().find(look, step, hash) as? Answer.Found)?.node).isEqualTo(button)
            assertWithMessage("$below").that(Finder().find(maps("Delete", below).first, step, hash)).isNotInstanceOf(Answer.Found::class.java)
        }
    }

    /** Whom he follows is a picture, and the only word is on the small button. And a switch of the whole entry isn't what it opens. */
    @Test
    fun `not everything that is pressed in an entry is the entry`() {
        fun pressed(row: ScreenBuilder.(Box) -> Int): Pair<Look, Int> {
            var second = -1
            val s = screen("com.faces", title = "Faces") {
                list(id = "faces", box = Box(0, 200, 1_080, 2_300)) {
                    for (n in 0..2) {
                        val node = row(Box(0, 200 + n * 300, 1_080, 500 + n * 300))
                        if (n == 1) second = node
                    }
                }
            }
            return Look(s) to second
        }
        val hash = WordHash("m")
        val (faces, follow) = pressed { b ->
            var node = -1
            group(id = "face", box = b) {
                icon(id = "photo", clickable = false, box = Box(40, b.top + 20, 300, b.top + 280))
                node = button("Follow", id = "follow", box = Box(700, b.top + 80, 1_000, b.top + 200))
            }
            node
        }
        assertThat(MarkMaker.mark(faces, follow, hash).row?.whole).isFalse()
        val (cards, inner) = pressed { b ->
            var node = -1
            row(id = "outer", box = b) {
                node = group(id = "inner", clickable = true, box = Box(40, b.top + 20, 1_040, b.top + 280)) {
                    text("Trip ${b.top}", id = "name")
                    text("Open", id = "word")
                }
            }
            node
        }
        val mark = MarkMaker.mark(cards, inner, hash)
        assertThat(mark.row?.whole).isFalse()
        assertThat((Finder().find(cards, Step("s", StepKind.PRESS, mark), hash) as? Answer.Found)?.node).isEqualTo(inner)
    }

    /** The table of what is kept says: names of buttons. A message from somebody isn't one. */
    @Test
    fun `no mark keeps what somebody wrote, and the person is found the next day`() {
        val hash = WordHash("m")
        for (kit in named) {
            val (s, row) = withLast(kit, "the code of the gate is 4471")
            val mark = MarkMaker.mark(Look(s), row, hash)
            assertWithMessage("$kit").that(mark.toString()).doesNotContain("gate")
            val (next, rows) = chats(kit, listOf(Chat("Anna", "see you at 5", "09:15"), Chat("Zoe", "Hello", "08:41"), Chat("Ben", "Hi", "07:41"), Chat("Dana", "Ok", "06:05")))
            val answer = Finder().find(Look(next), Step("s", StepKind.PICK_IN_LIST, mark), hash)
            assertWithMessage("$kit").that((answer as? Answer.Found)?.node).isEqualTo(rows[0])
        }
    }
}
