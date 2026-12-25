package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawClick
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/**
 * Nobody may get a message twice, so the app has to know which button sends one. Its name says it, or what the makers of the
 * app called it. If neither does, the page tells: the text went along with the press.
 */
class SendButtonTest {
    /** [text] for the eye, [says] for the ear, [id] for the people who made the app. */
    private class Button(val text: String? = null, val says: String? = null, val id: String? = null) {
        override fun toString() = "text $text, description $says, id $id"
    }

    private val sms = Button("SMS", "OK", "thread_send_message")
    private val hi = listOf("Hi there")
    private val good = "Good morning"
    private val home = screen("com.home") { icon("Chat") }

    private fun people(last: String = "Hi there", rows: List<String> = listOf("Anna", "Ben", "Dana")) = screen(PKG, title = "Chats") {
        text("Chats", id = "toolbar_title")
        list(id = "list", box = Box(0, 200, 1_080, 2_000)) {
            for (p in rows) {
                row(id = "row") {
                    text(p, id = "name")
                    text(if (p == "Anna") last else "See you", id = "last")
                }
            }
        }
    }

    /**
     * @param button null when nothing says that there is a button, like on a page that is only drawn
     * @param keys false when he has hidden the keyboard
     */
    private fun chat(button: Button?, typed: String?, messages: List<String>, name: String = "Anna", hint: String? = "Message", id: String? = "entry", keys: Boolean = true) =
        screen(PKG, title = "Chat") {
            icon("Navigate up", box = UP)
            text(name, id = "title", box = Box(180, 90, 700, 160))
            list(id = "messages", box = Box(0, 200, 1_080, 1_280)) { for (m in messages) row(id = "bubble", clickable = false) { text(m, id = "body") } }
            field(hint = hint, id = id, text = typed, box = Box(40, 1_300, 860, 1_420))
            if (button != null) button(button.text, id = button.id, description = button.says, box = SEND)
            if (keys) keyboard(top = 1_440)
        }

    /** What comes after the press: a page, or the way back. */
    private class Then(val wait: Long, val page: Screen? = null)

    /**
     * Anna's chat is opened, a text is typed, and [press] on the page is pressed.
     * @param glass the finger itself is seen. Otherwise the app tells
     * @param seen false when he is quicker than the page: no look shows the text in its field
     * @param second what he presses on the last of these pages, and what comes then
     */
    private fun shown(
        empty: Screen,
        full: Screen,
        press: Box,
        after: List<Then>,
        text: String = good,
        glass: Boolean = false,
        tells: Boolean = true,
        seen: Boolean = true,
        second: Pair<Box, List<Then>>? = null,
    ): List<Step> {
        val list = people()
        val row = list.nodes.indexOfFirst { it.viewId == "$PKG:id/row" }
        val events = arrayListOf<Raw>(RawScreen(1_000, home), RawScreen(1_400, list))
        fun tap(at: Long, s: Screen, node: Int?, box: Box, emptied: Boolean = false) {
            events += if (glass) RawTouch(at, TouchKind.TAP, box.centerX, box.centerY) else RawTouch(at, TouchKind.OUTSIDE)
            if (emptied) events += RawText(at + 40, PKG, s.nodes.indexOfFirst { it.editable && !it.text.isNullOrEmpty() }, "")
            if (!glass && node != null) events += RawClick(at + 60, PKG, node, false)
        }
        tap(2_000, list, row, list.nodes[row].box)
        events += RawScreen(2_400, empty)
        var now = 3_000L
        val field = full.nodes.indexOfFirst { it.editable && it.text == text }
        for (n in 1..text.length) {
            events += RawTouch(now, TouchKind.OUTSIDE)
            events += RawText(now + 30, PKG, field, text.take(n))
            now += 90
        }
        now += 400
        if (seen) events += RawScreen(now, full)
        now += 900
        val node = full.nodes.indices.lastOrNull { full.nodes[it].clickable && full.nodes[it].box == press }
        val leaves = after.firstOrNull { it.page != null }?.page?.nodes?.none { it.editable && it.text == text } == true
        tap(now, full, node, press, emptied = tells && leaves)
        for (t in after) events += t.page?.let { RawScreen(now + t.wait, it) } ?: RawKey(now + t.wait, Key.BACK)
        second?.let { (box, then) ->
            val page = checkNotNull(after.last().page)
            now += after.last().wait + 1_000
            tap(now, page, page.nodes.indices.last { page.nodes[it].box == box }, box)
            for (t in then) events += RawScreen(now + t.wait, checkNotNull(t.page))
        }
        return StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("t"))
            .also { m -> events.forEach(m::add) }.finish()
    }

    /** The usual chat: the field is empty at once, and the message stands there. */
    private fun sent(button: Button?, glass: Boolean = false, tells: Boolean = true, text: String = good, before: List<String> = hi): List<Step> =
        shown(chat(button, null, before), chat(button, text, before), SEND, listOf(Then(400, chat(button, null, before + text))), text, glass, tells)

    private fun line(steps: List<Step>): String = steps.joinToString(" ") { s ->
        when (s.kind) {
            StepKind.OPEN_APP -> "open"
            StepKind.PICK_IN_LIST -> "pick(${s.mark?.row?.name})"
            StepKind.TYPE -> "type(${s.values.text})"
            StepKind.PRESS_PLACE -> "place"
            else -> "${s.kind.name.lowercase()}(${s.mark?.name})"
        } + if (s.once) "!${s.person}" else ""
    }

    private fun task(steps: List<Step>) = Task("t", "Greet", steps, salt = "t", hasRun = true)

    // ---- What it is called ------------------------------------------------------------------------------------------

    /** A real app: "SMS" for the eye, "OK" for the ear, and only the id says that it sends. */
    @Test
    fun `the id of a button counts, whatever else it says`() {
        val steps = sent(sms)
        assertThat(line(steps)).isEqualTo("open pick(Anna) type(Good morning) press(SMS)!Anna")
        assertThat(task(steps).warnBeforeRun).isTrue()
        val sends = listOf(
            sms, Button("MMS", "OK", "thread_send_message"), Button(null, "OK", "btnSend"), Button("→", null, "send_button"), Button("Done", null, "sendbtn"),
            Button("ส่ง", null, "btn_send"), Button("OK", null, "btnSendMessage"), Button("Go", null, "row_composer_button_send"), Button("OK", null, "submit_answer"),
            Button("Готово", null, "publish_button"), Button("Done", null, "post_button"), Button("OK", null, "btnPost"), Button("Yes", null, "btn_delete"),
            Button(
                "OK",
                null,
                "delete_photo",
            ),
            Button("Tamam", null, "action_post"), Button("Anna", null, "call_button"), Button("054", null, "make_call"), Button("054", null, "btnCall"), Button("Anna", null, "dial_button"),
            Button(null, null, "send"), Button(null, null, "composer_post"), Button(null, null, "fabCall"),
        )
        for (b in sends) assertWithMessage("$b").that(isOnce(b)).isTrue()
    }

    /** Whoever is called twice wonders, with a picture as well as without. */
    @Test
    fun `a video call is a call`() {
        val calls = listOf(
            "Call", "Video call", "Voice call", "Audio call", "Видеозвонок", "Голосовой вызов", "Аудиозвонок", "Відеодзвінок", "שיחת וידאו", "שיחה קולית", "Videollamada", "Appel vidéo", "Videoanruf",
        )
        for (name in calls) for (b in listOf(Button(name), Button(null, name), Button("Anna", name))) assertWithMessage("$b").that(isOnce(b)).isTrue()
        for (name in listOf("Video", "Voice message", "Видео", "וידאו")) assertWithMessage(name).that(isOnce(Button(null, name))).isFalse()
    }

    /** One countdown more hurts nobody, but nobody wants it before every "OK". */
    @Test
    fun `an id that only sounds like it`() {
        val harmless = listOf(
            Button("OK", null, "dialog_button_ok"), Button("OK", null, "android:id/button1"), Button(null, null, "dialog_close"), Button("Anna", null, "sender_name"),
            Button("ZIP", null, "postal_code"), Button("First snow", null, "post_title"), Button("Comments", null, "post_comments_tab"), Button("Calls", null, "call_log"),
            Button("Radio", null, "radial_menu"), Button("Later", null, "postpone_button"), Button("Yours", null, "submitted_tab"), Button("Author", null, "publisher"),
            Button("Old ones", null, "deleted_items"), Button("First snow", null, "post_item"), Button("Anna, yesterday", null, "call_container"),
        )
        for (b in harmless) assertWithMessage("$b").that(isOnce(b)).isFalse()
        // The way out of it.
        val out = listOf(
            Button("Cancel", null, "send_cancel"),
            Button("Отмена", null, "delete_no"),
            Button("Back", null, "send_back"),
            Button("Close", null, "post_button_close"),
            Button("×", null, "close_send_sheet"),
            Button("Find", null, "search_submit"),
            Button("More", null, "send_options_button"),
        )
        for (b in out) assertWithMessage("$b").that(isOnce(b)).isFalse()
    }

    private fun isOnce(b: Button): Boolean = Look(chat(b, null, hi)).let { l -> Danger.isOnce(l, l.screen.nodes.indexOfFirst { it.box == SEND }) }

    // ---- What the page shows ----------------------------------------------------------------------------------------

    private val strange = listOf(
        Button("→"), Button("OK"), Button("Go"), Button("Done"), Button("✓"), Button("ส่ง"), Button("傳送"), Button(null, "ic_abc_24"), Button("SMS", "OK"), Button(null, null, "a1b"),
        Button("Готово", null, "fab"), Button(null, "Image"), Button(),
    )

    @Test
    fun `whatever the button is called, what went out went out`() {
        for (b in strange) {
            for (glass in listOf(false, true)) {
                for (tells in listOf(false, true)) {
                    val steps = sent(b, glass, tells)
                    val what = "$b, the finger is seen: $glass, the app tells that the field is empty: $tells: ${line(steps)}"
                    assertWithMessage(what).that(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PICK_IN_LIST, StepKind.TYPE, StepKind.PRESS).inOrder()
                    assertWithMessage(what).that(steps.map { it.once }).containsExactly(false, false, false, true).inOrder()
                    assertWithMessage(what).that(steps.last().person).isEqualTo("Anna")
                    assertWithMessage(what).that(steps[2].values.text).isEqualTo(good)
                }
            }
        }
    }

    @Test
    fun `whatever the page does then`() {
        val b = Button("→")
        val full = chat(b, good, hi)
        fun after(vararg then: Then) = shown(chat(b, null, hi), full, SEND, then.toList())
        fun ok(name: String) = Button("OK", null, name)
        val all = mapOf(
            "the message shows up only when it has arrived" to after(Then(400, chat(b, null, hi)), Then(7_000, chat(b, null, hi + good))),
            "nothing happens for a while" to after(Then(400, full), Then(4_000, full), Then(7_000, chat(b, null, hi + good))),
            "the messages are only drawn" to after(Then(400, chat(b, null, hi))),
            "the time stands in the same text" to after(Then(400, chat(b, null, hi + "$good 12:31"))),
            "he goes back before the message is there" to after(Then(200), Then(700, people("You: $good"))),
            "he goes back, and the chat was seen for a moment" to after(Then(200, full), Then(400), Then(800, people("You: $good"))),
            "he is back in the list, and it shows the message a moment later" to
                after(Then(200, chat(b, good, hi, keys = false)), Then(500), Then(900, people()), Then(2_000, people("You: $good"))),
            "an empty field shows its hint as a text" to after(Then(400, chat(b, "Message", hi + good))),
            "he was quicker than the page" to shown(chat(b, null, hi), full, SEND, listOf(Then(400, chat(b, null, hi + good))), tells = false, seen = false),
            "the same words since yesterday" to sent(b, before = listOf("Hi there", good, "You too")),
            "the same words every day" to sent(b, before = List(6) { good }),
            "a word that stands on the button, too" to sent(ok("b7"), text = "ok"),
            "only a heart" to sent(b, text = "❤️"),
        )
        for ((what, steps) in all) {
            val press = steps.last { it.kind == StepKind.PRESS }
            assertWithMessage("$what: ${line(steps)}").that(press.once).isTrue()
            assertWithMessage(what).that(press.person).isEqualTo("Anna")
        }
    }

    /** A comment, a new note, a thing to buy: twice is wrong there, too. */
    @Test
    fun `a page of its own for the text, that is gone then`() {
        fun editor(typed: String?, title: String? = "Trip") = screen(PKG, title = "New") {
            button("←", box = Box(20, 90, 120, 190))
            field(hint = "Title", id = "f1", text = title, box = Box(40, 300, 1_040, 420))
            field(hint = "What's new?", id = "f2", text = typed, box = Box(40, 500, 1_040, 900))
            button("✓", box = SEND)
        }
        val wall = screen(PKG, title = "Wall") { list(id = "wall") { for (m in listOf(good, "First snow", "New shoes")) row { text(m) } } }
        assertThat(line(shown(editor(null), editor(good), SEND, listOf(Then(500, wall)), tells = false))).isEqualTo("open pick(Anna) type(Good morning) press(✓)!New")
        fun shopping(typed: String?, things: List<String>) = screen(PKG, title = "Saturday") {
            list(id = "things", box = Box(0, 200, 1_080, 1_200)) { for (m in things) row { text(m) } }
            field(hint = "New thing", id = "new_thing", text = typed, box = Box(40, 1_300, 860, 1_420))
            button("+", box = SEND)
        }
        val milk = shown(shopping(null, listOf("Bread")), shopping("Milk", listOf("Bread")), SEND, listOf(Then(300, shopping(null, listOf("Milk", "Bread")))), "Milk")
        assertThat(line(milk)).isEqualTo("open pick(Anna) type(Milk) press(+)!Saturday")
    }

    /** The phone asks first, and what is typed still stands behind the question. "Continue" leads on nearly everywhere, but not here. */
    @Test
    fun `the last button before the text is gone sends it, also in a question`() {
        fun question(yes: String) = screen(PKG, title = "Chat") {
            text("Anna", id = "title", box = Box(180, 90, 700, 160))
            list(id = "messages", box = Box(0, 200, 1_080, 1_280)) { row(id = "bubble", clickable = false) { text("Hi there", id = "body") } }
            field(hint = "Message", id = "entry", text = good, box = Box(40, 1_300, 860, 1_420))
            button("→", box = SEND)
            window(WindowKind.APP, box = Box(100, 700, 980, 1_250)) {
                text("This message may cost money.", box = Box(140, 740, 940, 860))
                button("Cancel", id = "android:id/button2", box = Box(300, 1_100, 560, 1_220))
                button(yes, id = "android:id/button1", box = YES)
            }
        }
        for (yes in listOf("OK", "Yes", "Continue", "Далее", "ตกลง")) {
            val b = Button("→")
            val chat = chat(b, null, hi)
            val steps = shown(chat, chat(b, good, hi), SEND, listOf(Then(400, question(yes))), tells = false, second = YES to listOf(Then(500, chat(b, null, hi + good))))
            assertThat(line(steps)).isEqualTo("open pick(Anna) type(Good morning) press(→) press($yes)!Anna")
        }
    }

    /** The arrow on top isn't what sent it, he is only quicker than the page. */
    @Test
    fun `whoever leaves with the arrow on top before the message is there sent it with the button`() {
        val b = Button("→")
        val steps = shown(chat(b, null, hi), chat(b, good, hi), SEND, listOf(Then(400, chat(b, good, hi))), tells = false, second = UP to listOf(Then(500, people("You: $good"))))
        assertThat(line(steps)).isEqualTo("open pick(Anna) type(Good morning) press(→)!Anna press(Navigate up)")
    }

    /** He says "Done" to us before the page could show anything. In doubt it went out. */
    @Test
    fun `the show ends with the press`() {
        val b = Button("→")
        assertThat(line(shown(chat(b, null, hi), chat(b, good, hi), SEND, emptyList()))).isEqualTo("open pick(Anna) type(Good morning) press(→)!Anna")
        // Here the page had its time.
        val full = chat(b, good, hi)
        assertThat(line(shown(chat(b, null, hi), full, SEND, listOf(Then(400, full), Then(3_000, full)), tells = false)))
            .isEqualTo("open pick(Anna) type(Good morning) press(→)")
    }

    /** "B" makes the letters bold, and then he sends it. Only what sent it is never done twice. */
    @Test
    fun `whatever he pressed before didn't send it`() {
        val b = Button("B")
        fun page(typed: String?, messages: List<String>) = screen(PKG, title = "Chat") {
            text("Anna", id = "title", box = Box(180, 90, 700, 160))
            list(id = "messages", box = Box(0, 200, 1_080, 1_280)) { for (m in messages) row(id = "bubble", clickable = false) { text(m, id = "body") } }
            field(hint = "Message", id = "entry", text = typed, box = Box(40, 1_300, 700, 1_420))
            button("Send", id = "x1", box = YES)
            button(b.text, id = b.id, description = b.says, box = SEND)
        }
        val sent = listOf(Then(400, page(null, hi + good)))
        assertThat(line(shown(page(null, hi), page(good, hi), SEND, listOf(Then(400, page(good, hi))), tells = false, second = YES to sent)))
            .isEqualTo("open pick(Anna) type(Good morning) press(B) press(Send)!Anna")
        for (told in listOf(40L, 900L, null)) {
            assertWithMessage("$told").that(typedOn(b, told)).isEqualTo("open type(Good) press(B) type(Good morning) enter(Message)!null")
        }
    }

    /**
     * "Good", then [b], and " morning" comes after it. The Enter key sends it.
     * @param told so long after the key the app says that the field is empty. Null when it never does
     */
    private fun typedOn(b: Button, told: Long?): String {
        val events = arrayListOf<Raw>(RawScreen(1_000, home), RawScreen(1_400, chat(b, null, hi)))
        val field = chat(b, good, hi).nodes.indexOfFirst { it.editable }
        fun type(at: Long, text: String) {
            events += RawTouch(at, TouchKind.OUTSIDE)
            events += RawText(at + 40, PKG, field, text)
        }
        type(2_000, "Good")
        events += RawScreen(2_500, chat(b, "Good", hi))
        events += RawTouch(3_000, TouchKind.TAP, SEND.centerX, SEND.centerY)
        events += RawScreen(3_400, chat(b, "Good", hi))
        type(4_000, good)
        events += RawScreen(4_500, chat(b, good, hi))
        events += RawTouch(5_500, TouchKind.OUTSIDE)
        if (told != null) events += RawText(5_500 + told, PKG, field, "")
        events += RawScreen(6_500, chat(b, null, hi + good))
        return line(StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("t")).also { m -> events.forEach(m::add) }.finish())
    }

    // ---- What sends nothing -----------------------------------------------------------------------------------------

    private fun sendsNothing(what: String, steps: List<Step>) {
        assertWithMessage("$what: ${line(steps)}").that(steps.none { it.once }).isTrue()
        assertWithMessage(what).that(steps.size).isAtLeast(4)
    }

    @Test
    fun `a search is no message`() {
        fun shop(typed: String?, found: List<String>, hint: String?, id: String, button: Button) = screen(PKG, title = "Shop") {
            field(hint = hint, id = id, text = typed, box = Box(40, 100, 800, 240))
            button(button.text, id = button.id, description = button.says, box = SEND)
            if (found.isNotEmpty()) text("Results for milk")
            list(id = "results") { for (f in found) row { text(f) } }
        }
        val gone = screen(PKG, title = "milk") { list(id = "results") { for (f in listOf("milk", "milk 3%", "oat milk")) row { text(f) } } }
        for ((hint, id) in listOf("Search" to "f", "Поиск" to "f", "Shops, things" to "search_box", null to "query")) {
            for (b in listOf(Button("Go"), Button("→"), Button(null, null, "ic_1"), Button("OK", null, "submit"))) {
                val full = shop("milk", emptyList(), hint, id, b)
                for ((what, after) in listOf(
                    "the text stays" to shop("milk", listOf("milk 3%"), hint, id, b),
                    "the field is empty" to shop(null, listOf("milk 3%"), hint, id, b),
                    "the field is gone" to gone,
                )) {
                    val steps = shown(shop(null, emptyList(), hint, id, b), full, SEND, listOf(Then(500, after)), "milk")
                    // An id that says "submit" is taken at its word.
                    if (b.id != "submit") sendsNothing("$hint, $id, $b, $what", steps)
                }
            }
        }
    }

    @Test
    fun `a press that only leads on, back or out of it`() {
        fun form(typed: String?, button: Button) = screen(PKG, title = "Welcome") {
            text("What is your name?")
            field(hint = "Name", id = "name", text = typed, box = Box(40, 300, 1_040, 420))
            button(button.text, id = button.id, description = button.says, box = SEND)
        }
        val hello = screen(PKG, title = "Welcome") {
            text("Hello Dana")
            text("What do you like?")
            button("Music")
            button("Sports")
        }
        val on = listOf(Button("Next"), Button("Continue"), Button("Далее"), Button("הבא"), Button("→", "Next"), Button(null, null, "btn_next"), Button("Skip"), Button("Log in"))
        for (b in on) sendsNothing("$b", shown(form(null, b), form("Dana", b), SEND, listOf(Then(500, hello)), "Dana", tells = false))
        // The draft stays in the list.
        val out = listOf(Button(null, "Navigate up"), Button("Back"), Button("←", "Back"), Button("Cancel"), Button("Закрыть"), Button("×", "Close"), Button(null, null, "toolbar_back"))
        for (b in out) sendsNothing("$b", shown(chat(b, null, hi), chat(b, good, hi), SEND, listOf(Then(500, people("Draft: $good"))), tells = false))
        for (b in listOf(Button("Clear"), Button(null, "Clear text"), Button("Очистить"), Button(null, null, "clear_button"), Button("Undo"), Button("Cancel"))) {
            sendsNothing("$b", shown(chat(b, null, hi), chat(b, good, hi), SEND, listOf(Then(300, chat(b, null, hi)))))
        }
    }

    @Test
    fun `a text that stays, or only becomes a name in its line`() {
        val bold = Button("B")
        sendsNothing("bold", shown(chat(bold, null, hi), chat(bold, good, hi), SEND, listOf(Then(300, chat(bold, good, hi)), Then(3_000, chat(bold, good, hi + "What's up?")))))
        sendsNothing("a page that shows how it will look", shown(chat(bold, null, hi), chat(bold, good, hi), SEND, listOf(Then(300, chat(bold, good, hi + good)))))
        fun mail(typed: String?, chips: List<String>) = screen(PKG, title = "Compose") {
            var x = 140
            for (c in chips) {
                button(c, box = Box(x, 200, x + 400, 280))
                x += 420
            }
            field(hint = "To", id = "to", text = typed, box = Box(x, 200, 860, 280))
            button("+", box = Box(880, 200, 1_040, 280))
            field(hint = "Write something", id = "body", box = Box(40, 440, 1_040, 1_000))
        }
        val anna = "anna@example.com"
        sendsNothing("a chip", shown(mail(null, emptyList()), mail(anna, emptyList()), Box(880, 200, 1_040, 280), listOf(Then(400, mail(null, listOf(anna)))), anna))
    }

    /** The words he looks for stay in their field while he chooses what kind of thing it is. */
    @Test
    fun `what was typed into a search earlier is no message either`() {
        fun shop(typed: String?) = screen(PKG, title = "Shop") {
            field(hint = "Search", id = "f", text = typed, box = Box(40, 100, 800, 240))
            button("Bio", box = YES)
            button("→", box = SEND)
        }
        val found = screen(PKG, title = "milk") { list(id = "results") { for (f in listOf("milk", "milk 3%", "oat milk")) row { text(f) } } }
        sendsNothing("two presses", shown(shop(null), shop("milk"), YES, listOf(Then(400, shop("milk"))), "milk", tells = false, second = SEND to listOf(Then(500, found))))
    }

    /** "Translate" and "Share" take the text along, and nobody has got it by then. */
    @Test
    fun `another app that shows the text has sent nothing`() {
        val b = Button("⇪")
        val other = screen("com.words", title = "Words") {
            text(good)
            text("Guten Morgen")
            button("Copy")
        }
        sendsNothing("another app", shown(chat(b, null, hi), chat(b, good, hi), SEND, listOf(Then(600, other)), tells = false))
    }

    /** The draft stays in its field, and much later the list shows it. */
    @Test
    fun `whatever shows up much later has nothing to do with the press`() {
        val b = Button("B")
        val later = listOf(Then(200, chat(b, good, hi, keys = false)), Then(500), Then(900, people()), Then(5_500, people()), Then(9_000, people("Draft: $good")))
        sendsNothing("much later", shown(chat(b, null, hi), chat(b, good, hi), SEND, later, tells = false))
    }

    /** First the name and an arrow, then the password. "Hello Dana" says nothing about the arrow. */
    @Test
    fun `whatever comes after a password doesn't belong to the press before it`() {
        fun page(hint: String, typed: String?, secret: Boolean) = screen(PKG, title = "Hello") {
            field(hint = hint, id = "in", text = typed, password = secret, box = Box(40, 300, 1_040, 420))
            button("→", box = SEND)
        }
        val events = arrayListOf<Raw>(RawScreen(1_000, home), RawScreen(1_400, page("Name", null, false)))
        events += RawTouch(2_000, TouchKind.OUTSIDE)
        events += RawText(2_040, PKG, page("Name", "Dana", false).nodes.indexOfFirst { it.editable }, "Dana")
        events += RawScreen(2_400, page("Name", "Dana", false))
        events += RawTouch(3_000, TouchKind.TAP, SEND.centerX, SEND.centerY)
        val asks = screen(PKG, title = "Hello") {
            text("One moment")
            field(hint = "Password", id = "secret", password = true, box = Box(40, 700, 1_040, 820))
            button("OK", box = YES)
        }
        events += RawScreen(3_400, asks)
        events += RawTouch(4_000, TouchKind.OUTSIDE)
        events += RawText(4_040, PKG, asks.nodes.indexOfFirst { it.editable }, null, password = true)
        val hello = screen(PKG, title = "Hello") {
            text("Dana")
            button("Music")
        }
        events += RawScreen(4_800, hello)
        val steps = StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("t")).also { m -> events.forEach(m::add) }.finish()
        assertThat(line(steps)).isEqualTo("open type(Dana) press(→) your_turn(Password)")
    }

    /** What was found is chosen, and then it stands in the field, or above the next page. */
    @Test
    fun `something that was found is only chosen`() {
        fun map(typed: String?, found: List<String>) = screen(PKG, title = "Map") {
            field(hint = "Where to?", id = "to", text = typed, box = Box(40, 100, 1_040, 240))
            for ((k, f) in found.withIndex()) button(f, box = Box(40, 300 + k * 150, 1_040, 420 + k * 150))
        }
        val first = Box(40, 300, 1_040, 420)
        val full = map("Berlin", listOf("Berlin Zoo", "Berlin Mitte"))
        val route = screen(PKG, title = "Route") {
            text("Berlin Zoo")
            text("24 min")
            button("Start")
        }
        sendsNothing("it fills the field", shown(map(null, emptyList()), full, first, listOf(Then(400, map("Berlin Zoo", emptyList()))), "Berlin", tells = false))
        sendsNothing("the next page", shown(map(null, emptyList()), full, first, listOf(Then(400, route)), "Berlin", tells = false))
    }

    /** The text is typed, [b] is pressed, and for two seconds nothing happens. A finger comes down once more, and then the field is empty. */
    private fun emptiedLater(b: Button, touch: RawTouch, emptiedAt: Long, then: Screen): String {
        val full = chat(b, good, hi)
        val events = arrayListOf<Raw>(RawScreen(1_000, home), RawScreen(1_400, chat(b, null, hi)))
        val field = full.nodes.indexOfFirst { it.editable }
        events += RawTouch(2_000, TouchKind.OUTSIDE)
        events += RawText(2_040, PKG, field, good)
        events += RawScreen(2_500, full)
        events += RawTouch(3_000, TouchKind.TAP, SEND.centerX, SEND.centerY)
        events += RawScreen(3_400, full)
        events += touch
        events += RawText(emptiedAt, PKG, field, "")
        events += RawScreen(emptiedAt + 300, then)
        return line(StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("t")).also { m -> events.forEach(m::add) }.finish())
    }

    /** He pressed something else, and then he took the text out himself, with the keyboard. */
    @Test
    fun `a text the user takes out later went nowhere`() {
        val b = Button("B")
        assertThat(emptiedLater(b, RawTouch(5_000, TouchKind.OUTSIDE), 5_040, chat(b, null, hi))).isEqualTo("open type(Good morning) press(B)")
    }

    /** The app is slow. He moves the chat a little while he waits, and then the message goes out. */
    @Test
    fun `whoever does something else while he waits sent it all the same`() {
        val b = Button("→")
        for (touch in listOf(RawTouch(4_000, TouchKind.MOVE, 500, 900, 500, 700), RawTouch(4_000, TouchKind.OUTSIDE), RawTouch(4_000, TouchKind.PINCH, 500, 900))) {
            for (then in listOf(chat(b, null, hi + good), chat(b, null, hi))) {
                assertWithMessage("${touch.kind}").that(emptiedLater(b, touch, 5_200, then)).isEqualTo("open type(Good morning) press(→)!null")
            }
        }
    }

    // ---- The same button, several people ----------------------------------------------------------------------------

    /** Now and then he is back in the list before the page could show anything. The button is the same one. */
    @Test
    fun `whoever is quicker than the page now and then gets one group all the same`() {
        for (quick in listOf(listOf("Ben"), listOf("Dana"), listOf("Ben", "Dana"), listOf("Anna", "Ben", "Dana"))) {
            val steps = round(quick)
            assertWithMessage("$quick").that(steps.filter { it.once }.map { it.person }).containsExactly("Anna", "Ben", "Dana").inOrder()
            val (_, groups) = Groups.group(steps)
            assertWithMessage("$quick").that(groups.single().members.map { it.name }).containsExactly("Anna", "Ben", "Dana").inOrder()
        }
    }

    /** Anna, Ben and Dana get the same words. For these people he doesn't wait until the page shows them. */
    private fun round(quick: List<String>): List<Step> {
        val b = Button("→")
        val events = arrayListOf<Raw>(RawScreen(1_000, home), RawScreen(1_400, people()))
        var now = 1_400L
        for ((k, name) in listOf("Anna", "Ben", "Dana").withIndex()) {
            val list = people()
            val row = list.nodes.indices.filter { list.nodes[it].viewId == "$PKG:id/row" }[k]
            fun tap(box: Box) {
                now += 800
                events += RawTouch(now, TouchKind.TAP, box.centerX, box.centerY)
            }
            fun see(s: Screen) {
                now += 400
                events += RawScreen(now, s)
            }
            tap(list.nodes[row].box)
            see(chat(b, null, hi, name))
            now += 700
            events += RawTouch(now, TouchKind.OUTSIDE)
            events += RawText(now + 40, PKG, chat(b, null, hi, name).nodes.indexOfFirst { it.editable }, good)
            see(chat(b, good, hi, name))
            tap(SEND)
            if (name !in quick) see(chat(b, null, hi + good, name))
            now += 100
            events += RawKey(now, Key.BACK)
            see(people())
        }
        return StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("t")).also { m -> events.forEach(m::add) }.finish()
    }

    // ---- A page without buttons -------------------------------------------------------------------------------------

    @Test
    fun `a place that sends counts like a button`() {
        for (glass in listOf(true)) {
            val steps = sent(null, glass)
            assertThat(line(steps)).isEqualTo("open pick(Anna) type(Good morning) place!Anna")
        }
    }

    /** A chat whose button can't be seen, only pressed. [got] is the truth. */
    private inner class Drawn(val opens: Map<String, String> = emptyMap(), val silent: Boolean = false, val lost: Boolean = false) : World() {
        private var isOpen = false
        private var who: String? = null
        private var typed: String? = null
        private val messages = ArrayList<Pair<String, String>>()
        val got = ArrayList<String>()

        override fun screen(now: Long): Screen = when {
            !isOpen -> home
            who == null -> people()
            else -> chat(null, typed, hi + messages.filter { it.first == who }.map { it.second }, checkNotNull(who))
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            note(a::class.simpleName.orEmpty())
            when (a) {
                is Action.Open -> isOpen = true

                is Action.Back -> who = null

                is Action.Write -> typed = a.text

                is Action.Press -> if (who == null) {
                    val name = Look(on).let { l -> l.rowName(l.rowOf(checkNotNull(node))?.second ?: node) }?.let { on.nodes[it].text }
                    who = opens[name] ?: name
                }

                is Action.PressPlace -> if (typed != null && !lost) {
                    got += checkNotNull(who)
                    if (!silent) messages += checkNotNull(who) to typed.orEmpty().also { typed = null }
                }

                else -> Unit
            }
        }
    }

    @Test
    fun `a place that sends is pressed once, in the right chat, and never again`() {
        val task = task(sent(null, glass = true))
        assertThat(Drawn().let { w -> FakePhone(w).run(task) to w.got }.let { (r, got) -> (r is RunResult.Done) to got }).isEqualTo(true to listOf("Anna"))

        // The list moved, and Ben's chat is open. He gets nothing, and the text isn't even typed there.
        val wrong = Drawn(opens = mapOf("Anna" to "Ben"))
        assertThat(FakePhone(wrong).run(task)).isInstanceOf(RunResult.Failed::class.java)
        assertThat(wrong.got).isEmpty()

        // The phone didn't even let the finger go. That "no" is a sure one, and it is tried again.
        var lets = 0
        val shy = Drawn()
        val phone = FakePhone(shy).apply { outcome = { if (it is Action.PressPlace && lets++ == 0) Outcome.REFUSED else null } }
        assertThat(phone.run(task)).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(shy.got).containsExactly("Anna")

        // Only the place is left to do, and Ben's chat is open.
        val late = Drawn(opens = mapOf("Anna" to "Ben"))
        val typesNothing = task.copy(steps = task.steps.filter { it.kind != StepKind.TYPE })
        assertThat(FakePhone(late).run(typesNothing)).isInstanceOf(RunResult.Failed::class.java)
        assertThat(late.log).doesNotContain("PressPlace")

        // It went out, and the page shows nothing. So the user is asked, and whatever he says, the app doesn't press again.
        for (yes in listOf(true, false)) {
            val silent = Drawn(silent = true)
            val phone = FakePhone(silent).apply {
                onAsk = { _, p -> listOf(RunEvent.Answered(yes, p.now)) }
                onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) }
            }
            assertThat(phone.run(task)).isInstanceOf(RunResult.Done::class.java)
            assertThat(phone.questions.single()).isInstanceOf(Question.DidItWork::class.java)
            assertThat(silent.got).containsExactly("Anna")
        }
    }

    // ---- When nobody knew that it sends -----------------------------------------------------------------------------

    /** A page of its own for a message. It closes when the message is out. */
    private inner class Composer(val takes: Long) : World() {
        var typed: String? = null
        private var gone = Long.MAX_VALUE
        val got = ArrayList<String>()

        fun page(typed: String?) = screen(PKG, title = "New message") {
            text("To Anna")
            field(hint = "Write something", id = "f", text = typed, box = Box(40, 500, 1_040, 900))
            button("→", id = "x9", box = SEND)
        }

        fun wall() = screen(PKG, title = "Messages") {
            text("Messages")
            text("Anna")
            text("All of them")
            button("New", id = "new", box = Box(700, 2_000, 1_000, 2_120))
        }

        override fun screen(now: Long): Screen = if (now >= gone) wall() else page(typed)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Write) typed = a.text
            if (a !is Action.Press || Look(on).face(checkNotNull(node)).name != "→") return
            got += typed.orEmpty()
            if (gone == Long.MAX_VALUE) gone = now + takes
        }
    }

    /** The task comes from a file, or the user was too quick during the show. A second press could still send it twice. */
    @Test
    fun `a button is never pressed a second time while a text stands in a field`() {
        val w = Composer(takes = 5_000)
        val marks = Marks(WordHash("t"))
        val after = Expected(newScreen = true, anyChange = true, screen = Look(w.wall()).print(WordHash("t")))
        val steps = listOf(
            Step("a", StepKind.TYPE, marks.of(w.page(null), "To Anna"), values = StepValues(text = good, intoEmpty = true)),
            Step("b", StepKind.PRESS, marks.of(w.page(good), "→"), expected = after),
        )
        for (saysNo in listOf(false, true)) {
            val app = Composer(takes = 5_000)
            val phone = FakePhone(app).apply { says = { if (saysNo && it is Action.Press) Outcome.REFUSED else null } }
            val r = phone.run(task(steps))
            assertWithMessage("the app says no: $saysNo").that(app.got).containsExactly(good)
            assertWithMessage("the app says no: $saysNo").that(r).isInstanceOf(RunResult.Done::class.java)
        }
    }

    private companion object {
        const val PKG = "com.chat"
        val SEND = Box(880, 1_300, 1_040, 1_420)
        val UP = Box(20, 70, 140, 190)
        val YES = Box(620, 1_100, 940, 1_220)
    }
}
