package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Did the press do anything? Lists like to sort themselves again right then. */
class AftermathTest {
    private val hash = WordHash("a")

    private class Line(val name: String, val says: String = "Send", val works: Boolean = says == "Send")

    /** Things to send, each with its own small button. */
    private fun sends(vararg lines: Line, ids: Boolean = true, inList: Boolean = false, note: String? = null): Screen = screen("com.chat", title = "Send to Ben") {
        fun id(name: String) = name.takeIf { ids }
        fun ScreenBuilder.all() = lines.forEachIndexed { k, l ->
            val y = 160 + k * 220
            val inside: ScreenBuilder.() -> Unit = {
                text(l.name, id = id("card_title"), box = Box(160, y, 500, y + 50))
                text("Something about it", id = id("card_text"), box = Box(160, y + 70, 500, y + 110))
                button(l.says, id = id("btn_send"), enabled = l.works, box = Box(520, y + 10, 660, y + 110))
            }
            if (inList) row(box = Box(0, y - 10, 720, y + 200)) { inside() } else inside()
        }
        text("Send to Ben", id = id("title"), box = Box(120, 30, 700, 90))
        if (inList) list(id = id("list"), box = Box(0, 140, 720, 1500)) { all() } else all()
        if (note != null) text(note, id = id("note"), box = Box(0, 1600, 720, 1680))
    }

    private fun Screen.button(of: String): Int {
        val y = nodes.first { it.text == of }.box.centerY
        return nodes.indices.filter { nodes[it].clickable && nodes[it].text?.startsWith("Sen") == true }.minBy { kotlin.math.abs(nodes[it].box.centerY - y) }
    }

    private fun after(before: Screen, pressed: String, now: Screen, since: Long, once: Boolean = true): After {
        val old = Look(before)
        val node = before.button(pressed)
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(old, node, hash), once = once, expected = Expected(anyChange = true))
        return Aftermath(hash).check(step, old, node, Look(now), since)
    }

    private val kinds = listOf(true to false, true to true, false to false, false to true)

    @Test
    fun `sent, and the list sorted itself again`() {
        for ((ids, inList) in kinds) {
            val before = sends(Line("Photos"), Line("File"), Line("My place"), Line("Contact"), ids = ids, inList = inList)
            val now = sends(Line("Photos"), Line("My place", "Sent"), Line("Contact"), Line("File"), ids = ids, inList = inList)
            assertWithMessage("ids $ids, list $inList").that(after(before, "My place", now, 400)).isEqualTo(After.FINE)
        }
    }

    @Test
    fun `not sent, but something that was sent before stands there now`() {
        for ((ids, inList) in kinds) {
            val before = sends(Line("Photos"), Line("File", "Sent"), Line("My place"), ids = ids, inList = inList)
            val now = sends(Line("File", "Sent"), Line("Photos"), Line("My place"), ids = ids, inList = inList)
            assertWithMessage("ids $ids, list $inList").that(after(before, "Photos", now, 400)).isEqualTo(After.WAIT)
            assertWithMessage("ids $ids, list $inList").that(after(before, "Photos", now, 2_600)).isEqualTo(After.NOTHING)
        }
    }

    @Test
    fun `whoever is invited leaves the list`() {
        for ((ids, inList) in kinds) {
            val before = sends(Line("Anna"), Line("Ben"), Line("Lea"), ids = ids, inList = inList)
            val now = sends(Line("Anna"), Line("Lea"), ids = ids, inList = inList)
            assertWithMessage("ids $ids, list $inList").that(after(before, "Ben", now, 400)).isEqualTo(After.FINE)
        }
    }

    @Test
    fun `a new line between the name and its button is no sign`() {
        val before = sends(Line("Photos"), Line("File"))
        val now = screen("com.chat", title = "Send to Ben") {
            text("Send to Ben", id = "title", box = Box(120, 30, 700, 90))
            for ((k, name) in listOf("File", "Photos").withIndex()) {
                val y = 160 + k * 320
                text(name, id = "card_title", box = Box(160, y, 500, y + 50))
                text("Something about it", id = "card_text", box = Box(160, y + 70, 500, y + 110))
                if (name == "File") text("Not looked at for 2 days", id = "card_more", box = Box(160, y + 120, 500, y + 160))
                button("Send", id = "btn_send", box = Box(520, y + 10, 660, y + 110))
            }
        }
        // One more line on the page may be "Sent" somewhere. That is as much as can be known.
        assertThat(after(before, "File", now, 400)).isEqualTo(After.FINE)
        assertThat(Look(now).owner(now.button("File"))?.name).isEqualTo("File")
    }

    /** A chat with a field. [says] stands above it. */
    private fun chat(field: String, vararg says: String): Screen = screen("com.chat", title = "Ben") {
        text("Ben", id = "title")
        for (t in says) text(t)
        field("Message", id = "input", text = field)
        button("Send", id = "send")
    }

    private fun afterSend(before: Screen, now: Screen): After {
        val node = before.nodes.indexOfFirst { it.text == "Send" }
        val step = Step("s1", StepKind.PRESS, once = true, expected = Expected(anyChange = true))
        return Aftermath(hash).check(step, Look(before), node, Look(now), 700)
    }

    @Test
    fun `the page says that it didn't go out`() {
        val typed = chat("Good morning", "Hi")
        assertThat(afterSend(typed, chat("", "Hi", "Good morning"))).isEqualTo(After.FINE)
        for (bad in listOf("Not sent. Tap to try again", "No connection", "Не удалось отправить", "Нет подключения к интернету", "שגיאה, נסה שוב", "Nicht gesendet")) {
            assertWithMessage(bad).that(afterSend(typed, chat("", "Hi", "Good morning", bad))).isEqualTo(After.FAILED)
        }
        // A dialog on top of it.
        val dialog = screen("com.chat", title = "Ben") {
            text("Ben", id = "title")
            text("Hi")
            field("Message", id = "input", text = "Good morning")
            button("Send", id = "send")
            window(title = "Message failed", box = Box(80, 900, 1000, 1400)) {
                text("Message failed")
                button("OK")
            }
        }
        assertThat(afterSend(typed, dialog)).isEqualTo(After.FAILED)
    }

    @Test
    fun `words like these are no sign when they were there before or belong to the message`() {
        val own = "No connection yesterday, let's try again"
        assertThat(afterSend(chat(own, "Hi"), chat("", "Hi", own))).isEqualTo(After.FINE)
        assertThat(afterSend(chat("Good morning", "Not sent"), chat("", "Not sent", "Good morning"))).isEqualTo(After.FINE)
    }

    @Test
    fun `a switch in a list that sorts itself again`() {
        fun page(vararg s: Pair<String, Boolean>) = screen("com.set", title = "Alarms") { for ((name, on) in s) switchRow(name, checked = on, id = "row") }
        val before = page("Work" to false, "Sport" to true, "Bus" to false)
        val step = Step("s1", StepKind.SET_SWITCH, values = StepValues(switchOn = true))
        fun check(now: Screen) = before.nodes.indexOfFirst { it.text == "Work" || it.description == "Work" }.let { t ->
            val node = before.upwards(t).first { before.nodes[it].clickable }
            Aftermath(hash).check(step, Look(before), node, Look(now), 2_600)
        }
        assertThat(check(page("Sport" to true, "Work" to true, "Bus" to false))).isEqualTo(After.FINE)
        // The one that is on now is another one.
        assertThat(check(page("Sport" to true, "Work" to false, "Bus" to false))).isEqualTo(After.NOTHING)
    }

    /** Joplin: only the box has a name, and what is done moves below the rest. */
    @Test
    fun `a box with a name of its own moved away, and another one took its place`() {
        fun page(vararg s: Pair<String, Boolean>) = Screen(
            "com.todo",
            width = 1080,
            height = 2400,
            nodes = listOf(Node(box = Box(0, 0, 1080, 2400))) + s.mapIndexed { i, (name, on) ->
                Node(
                    parent = 0,
                    box = Box(0, 200 + 140 * i, 120, 340 + 140 * i),
                    role = Role.CHECKBOX,
                    description = "to-do: $name",
                    clickable = true,
                    checkable = true,
                    checked = on,
                )
            },
        )
        val before = Look(page("Flowers" to false, "Plumber" to false))
        val step = Step("s1", StepKind.SET_SWITCH, values = StepValues(switchOn = true))
        fun check(now: Screen) = Aftermath(hash).check(step, before, 1, Look(now), 2_600)
        assertThat(check(page("Plumber" to false, "Flowers" to true))).isEqualTo(After.FINE)
        assertThat(check(page("Plumber" to true, "Flowers" to false))).isEqualTo(After.NOTHING)
    }

    // ---- A new page that looks nearly like the old one --------------------------------------------------------------

    private fun next(before: Screen, pressed: String, now: Screen, since: Long): After {
        val old = Look(before)
        val node = before.nodes.indices.first { before.nodes[it].clickable && old.face(it).name == pressed }
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(old, node, hash), expected = Expected(newScreen = true, anyChange = true))
        return Aftermath(hash).check(step, old, node, Look(now), since)
    }

    /** From the virtual phone: "Copy link" worked, and the app would have pressed again. */
    @Test
    fun `a sheet that closes is change enough`() {
        fun photo(sheet: Boolean, note: String? = null) = screen("com.photos", title = "Photo") {
            icon("Back", id = "toolbar_back")
            text("Photo", id = "toolbar_title")
            icon("More options", id = "action_more")
            text("At the lake, 21 December", id = "photo_caption")
            text("48 people like this", id = "photo_likes")
            icon("Like", id = "btn_like")
            icon("Comment", id = "btn_comment")
            button("Share", id = "btn_share")
            text("Print it for $12.50")
            if (sheet) {
                text("Share the photo")
                for (t in listOf("Copy link", "Send to a friend", "Save to phone", "Cancel")) row(id = "share_row") { text(t, id = "row_title") }
            }
            note?.let { text(it, id = "message_bar") }
        }
        assertThat(next(photo(sheet = true), "Copy link", photo(sheet = false, note = "Link copied"), 300)).isEqualTo(After.FINE)
        assertThat(next(photo(sheet = true), "Copy link", photo(sheet = false), 300)).isEqualTo(After.FINE)
        assertThat(next(photo(sheet = true), "Copy link", photo(sheet = true), 2_600)).isEqualTo(After.NOTHING)
    }

    private fun question(number: Int, asks: String, clock: String = "8:01") = screen("com.form", title = "Sign up") {
        text(clock, id = "clock")
        icon("Back", id = "back")
        text("Sign up", id = "title")
        text("Step $number of 4", id = "step")
        text(asks, id = "question")
        field(hint = "Answer", id = "answer")
        text("You can change this later", id = "help")
        button("Skip", id = "skip")
        button("Next", id = "next")
    }

    @Test
    fun `the next question looks nearly the same, and Next is never pressed twice`() {
        val before = question(1, "What's your name?")
        val now = question(2, "Where do you live?")
        assertThat(next(before, "Next", now, 400)).isEqualTo(After.WAIT)
        assertThat(next(before, "Next", now, 2_600)).isEqualTo(After.FINE)
    }

    @Test
    fun `when only the clock went on, the press didn't arrive`() {
        val before = question(1, "What's your name?")
        assertThat(next(before, "Next", question(1, "What's your name?", clock = "8:02"), 2_600)).isEqualTo(After.NOTHING)
    }

    @Test
    fun `a button half behind the edge of its list says something else after the press`() {
        fun shelf(word: String): Pair<Screen, Int> {
            var keep = -1
            val s = screen("com.books", title = "Books") {
                list(id = "shelf", box = Box(40, 400, 1_040, 960)) {
                    text("Two rivers", id = "name", box = Box(1_010, 640, 1_040, 690))
                    keep = group(id = "keep", clickable = true, box = Box(1_010, 800, 1_080, 930)) { text(word, box = Box(1_052, 840, 1_136, 890), visible = false) }
                }
            }
            return s to keep
        }
        val (before, node) = shelf("Add")
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(before, node, hash), expected = Expected(anyChange = true))
        fun check(word: String) = Aftermath(hash).check(step, Look(before), node, Look(shelf(word).first), 700)
        assertThat(check("Remove")).isEqualTo(After.FINE)
        assertThat(check("Add")).isNotEqualTo(After.FINE)
    }

    /** "Apply" changed nothing that could be seen in the show. A message in its field is another matter. */
    @Test
    fun `what showed nothing in the show needs no question, as long as it is nobody's`() {
        fun page(vararg text: String) = screen("com.tool", title = "Look") {
            for ((k, t) in text.withIndex()) node(Node(role = Role.FIELD, text = t, editable = true, box = Box(0, 300 + k * 200, 720, 400 + k * 200)))
            button("Apply", box = Box(0, 900, 720, 1_000))
        }
        fun after(page: Screen, step: (Step) -> Step = { it }): After {
            val l = Look(page)
            val n = page.nodes.indexOfFirst { it.text == "Apply" }
            return Aftermath(hash).check(step(Step("s1", StepKind.PRESS, MarkMaker.mark(l, n, hash), once = true)), l, n, Look(page), 3_000)
        }
        assertThat(after(page())).isEqualTo(After.FINE)
        assertThat(after(page()) { it.copy(person = "Anna") }).isEqualTo(After.NOTHING)
        assertThat(after(page()) { it.copy(expected = Expected(anyChange = true)) }).isEqualTo(After.NOTHING)
        assertThat(after(page("See you at six"))).isEqualTo(After.NOTHING)
        assertThat(after(page("See you at six")) { it.copy(expected = Expected(silent = true)) }).isEqualTo(After.FINE)
    }
}
