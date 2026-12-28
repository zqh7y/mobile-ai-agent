package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawClick
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** What goes out with the Enter key of the keyboard went out just like with the button "Send". */
class EnterTest {
    private val home = screen("com.home") { icon("Chat") }

    /** What happens after the Enter key: the pages that are seen then, each so many milliseconds later. */
    private fun shown(
        empty: Screen,
        full: Screen,
        after: List<Pair<Long, Screen>>,
        text: String,
        tells: Boolean = true,
        button: Int? = null,
        lastText: String = text,
    ): List<Step> {
        val field = empty.nodes.indexOfFirst { it.editable }
        var now = 2_000L
        val events = arrayListOf<Raw>(RawScreen(1_000, home), RawScreen(1_400, empty))
        for (n in 1..text.length) {
            events += RawTouch(now, TouchKind.OUTSIDE)
            events += RawText(now + 30, PKG, field, text.take(n))
            now += 90
        }
        if (lastText != text) events += RawText(now, PKG, field, lastText)
        events += RawScreen(now + 400, full)
        now += 1_200
        events += RawTouch(now, TouchKind.OUTSIDE)
        if (button != null) events += RawClick(now + 60, PKG, button, false)
        if (tells) events += RawText(now + 80, PKG, field, "")
        for ((wait, page) in after) events += RawScreen(now + wait, page)
        return StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("t"))
            .also { m -> events.forEach(m::add) }.finish()
    }

    private fun line(steps: List<Step>): String = steps.joinToString(" ") { s ->
        when (s.kind) {
            StepKind.OPEN_APP -> "open"
            StepKind.TYPE -> "type(${s.values.text})"
            else -> "${s.kind.name.lowercase()}(${s.mark?.name})"
        } + if (s.once) "!" else ""
    }

    private fun chat(typed: String?, messages: List<String>, keyboard: Boolean = true, hint: String? = "Message", id: String = "entry"): Screen =
        screen(PKG, title = "Chat") {
            text("Anna", id = "title")
            icon("Search", id = "search")
            list(id = "messages", box = Box(0, 200, 1080, if (keyboard) 1_280 else 2_080)) {
                for (m in messages.takeLast(if (keyboard) 5 else 9)) row(id = "bubble", clickable = false) { text(m, id = "body") }
            }
            val y = if (keyboard) 1_300 else 2_100
            field(hint = hint, id = id, text = typed, box = Box(40, y, 900, y + 120))
            icon("Send", id = "send", box = Box(920, y, 1_040, y + 120))
            if (keyboard) keyboard(top = 1_440)
        }

    private fun chatShown(text: String, before: List<String>, bubble: String = text, tells: Boolean = true, closes: Boolean = false, wait: Long = 480): List<Step> = shown(
        chat(null, before),
        chat(text, before),
        listOf(wait to chat(null, before + bubble, keyboard = !closes)),
        text,
        tells,
    )

    @Test
    fun `a message sent with Enter counts like one sent with the button`() {
        val text = "Good morning"
        val send = chat(text, listOf("Hi there")).nodes.indexOfFirst { it.viewId?.endsWith("send") == true }
        val withButton = shown(chat(null, listOf("Hi there")), chat(text, listOf("Hi there")), listOf(480L to chat(null, listOf("Hi there", text))), text, button = send)
        assertThat(line(withButton)).isEqualTo("open type(Good morning) press(Send)!")
        val withEnter = chatShown(text, listOf("Hi there"))
        assertThat(line(withEnter)).isEqualTo("open type(Good morning) enter(Message)!")
        assertThat(task(withEnter).warnBeforeRun).isTrue()
    }

    @Test
    fun `whatever the chat looks like`() {
        val hi = listOf("Hi there")
        val all = mapOf(
            "the field was emptied and nobody told" to chatShown("Good morning", hi, tells = false),
            "the keyboard closes, too" to chatShown("Good morning", hi, closes = true),
            "the keyboard closes, and nobody told" to chatShown("Good morning", hi, tells = false, closes = true),
            "the time stands in the same text" to chatShown("Good morning", hi, bubble = "Good morning\n12:31"),
            "a description for the blind" to chatShown("Good morning", hi, bubble = "You: Good morning, sent at 12:31"),
            "only a heart" to chatShown("❤️", hi),
            "a heart with the time" to chatShown("❤️", hi, bubble = "❤️ 12:31"),
            "Russian" to chatShown("Доброе утро", hi),
            "Hebrew" to chatShown("בוקר טוב", hi),
            "two lines" to chatShown("Good morning\nHow are you?", hi),
            "a long one is cut on the page" to chatShown(LONG, hi, bubble = LONG.take(200) + "… Read more"),
            "it shows up only after two seconds" to shown(
                chat(null, hi),
                chat("Good morning", hi),
                listOf(480L to chat(null, hi), 2_400L to chat(null, hi + "Good morning")),
                "Good morning",
            ),
            "the Enter key wrote a new line first" to shown(
                chat(null, hi),
                chat("Good morning", hi),
                listOf(480L to chat(null, hi + "Good morning")),
                "Good morning",
                lastText = "Good morning\n",
            ),
        )
        for ((what, steps) in all) {
            assertWithMessage("$what: ${line(steps)}").that(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.TYPE, StepKind.ENTER).inOrder()
            assertWithMessage(what).that(steps.map { it.once }).containsExactly(false, false, true).inOrder()
            assertWithMessage(what).that(steps[1].values.text).doesNotMatch("(?s).*\\n")
        }
    }

    /** Whoever keeps a streak writes the same every day. */
    @Test
    fun `the same words stand there since yesterday`() {
        val same = "Keep the streak"
        val all = mapOf(
            "it was the last message" to listOf("Hi there", same),
            "an answer came since" to listOf(same, "You too"),
            "every day" to List(3) { listOf("$same, ${10 + it}:0$it", "You too, ${11 + it}:1$it") }.flatten(),
            "every day, and the page is full" to List(5) { "$same, ${10 + it}:0$it" },
        )
        for ((what, before) in all) {
            val bubble = if (before.any { ':' in it }) "$same, 18:22" else same
            for (closes in listOf(false, true)) {
                val steps = chatShown(same, before, bubble, closes = closes)
                assertWithMessage("$what, the keyboard closes: $closes").that(line(steps)).isEqualTo("open type($same) enter(Message)!")
            }
        }
    }

    @Test
    fun `a text the user took out again is not sent, whatever stands on the page`() {
        val same = "Keep the streak"
        for (before in listOf(listOf("Hi there"), listOf("Hi there", same), listOf(same, "You too"), List(9) { "$same, ${10 + it}:00" })) {
            for (last in listOf(same, "Keep", "K")) {
                for (keyboard in listOf(true, false)) {
                    val steps = shown(
                        chat(null, before),
                        chat(last, before),
                        listOf(480L to chat(null, before, keyboard), 7_000L to chat(null, before, keyboard)),
                        same,
                        lastText = last,
                    )
                    assertWithMessage("$before, '$last' taken out, keyboard $keyboard").that(line(steps)).isEqualTo("open")
                }
            }
        }
    }

    @Test
    fun `an answer that comes in that moment is not the text`() {
        val same = "Keep the streak"
        for (before in listOf(listOf("Hi there", same), listOf(same, "You too"), listOf(same), listOf(same, "You too", same))) {
            for (keyboard in listOf(true, false)) {
                val after = before + "Are you there?"
                val steps = shown(chat(null, before), chat(same, before), listOf(480L to chat(null, after, keyboard), 7_000L to chat(null, after, keyboard)), same)
                assertWithMessage("$before, keyboard $keyboard").that(line(steps)).isEqualTo("open")
            }
        }
    }

    /** What Anna wrote stands right above the field. It is no name of the field. */
    @Test
    fun `a field without a name takes none from the last message`() {
        fun page(typed: String?, messages: List<String>) = screen(PKG, title = "Chat") {
            for (m in messages) text(m)
            field(id = "f1", text = typed)
            keyboard()
        }
        for (last in listOf("Find me at the station", "Search the bag", "Поиск билетов начался")) {
            val before = listOf("Hi there", last)
            assertWithMessage("the test is about that label").that(Look(page(null, before)).let { it.face(it.screen.nodes.indexOfFirst { n -> n.editable }).label }).isEqualTo(last)
            val steps = shown(page(null, before), page("On my way", before), listOf(480L to page(null, before + "On my way")), "On my way")
            assertWithMessage(last).that(steps.last().kind).isEqualTo(StepKind.ENTER)
            assertWithMessage(last).that(steps.last().once).isTrue()
        }
    }

    @Test
    fun `the page may change while something is typed`() {
        fun page(typed: String?, messages: List<String>, ideas: Int) = screen(PKG, title = "Chat") {
            for (n in 1..ideas) button("Idea $n", box = Box(n * 200, 80, n * 200 + 180, 160))
            list(id = "messages", box = Box(0, 200, 1080, 1_280)) { for (m in messages) row(id = "bubble", clickable = false) { text(m, id = "body") } }
            field(hint = "Message", id = "entry", text = typed, box = Box(40, 1_300, 900, 1_420))
            keyboard(top = 1_440)
        }
        val hi = listOf("Hi there")
        for (tells in listOf(true, false)) {
            val pages = listOf(page("G", hi, 4), page("Go", hi, 3), page("Good", hi, 4))
            val events = arrayListOf<Raw>(RawScreen(1_000, home), RawScreen(1_400, page(null, hi, 0)))
            var now = 2_000L
            for (p in pages) {
                val field = p.nodes.indexOfFirst { it.editable }
                events += RawTouch(now, TouchKind.OUTSIDE)
                events += RawText(now + 30, PKG, events.filterIsInstance<RawScreen>().last().screen.nodes.indexOfFirst { it.editable }, p.nodes[field].text)
                events += RawScreen(now + 400, p)
                now += 900
            }
            events += RawTouch(now, TouchKind.OUTSIDE)
            if (tells) events += RawText(now + 50, PKG, pages.last().nodes.indexOfFirst { it.editable }, "")
            events += RawScreen(now + 500, page(null, hi + "Good", 0))
            val steps = StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("t")).also { m -> events.forEach(m::add) }.finish()
            assertWithMessage("$tells").that(line(steps)).isEqualTo("open type(Good) enter(Message)!")
        }
    }

    @Test
    fun `what comes before the message shows up decides nothing`() {
        // Two fields, and only the first one was emptied by the user.
        fun form(first: String?, second: String?) = screen(PKG, title = "Notes") {
            field(hint = "Title", id = "title", text = first, box = Box(40, 200, 1_040, 320))
            field(hint = "Note", id = "note", text = second, box = Box(40, 400, 1_040, 900))
            keyboard(top = 1_440)
        }
        val a = form(null, null)
        val events = arrayListOf<Raw>(RawScreen(1_000, home), RawScreen(1_400, a))
        events += RawTouch(2_000, TouchKind.OUTSIDE)
        events += RawText(2_030, PKG, a.nodes.indexOfFirst { it.editable }, "Milk")
        events += RawScreen(2_400, form("Milk", null))
        events += RawTouch(3_000, TouchKind.OUTSIDE)
        events += RawText(3_030, PKG, a.nodes.indexOfFirst { it.editable }, "")
        events += RawScreen(3_400, form(null, null))
        events += RawTouch(4_000, TouchKind.OUTSIDE)
        events += RawText(4_030, PKG, a.nodes.indexOfLast { it.editable }, "Buy bread")
        events += RawScreen(4_400, form(null, "Buy bread"))
        val steps = StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("t")).also { m -> events.forEach(m::add) }.finish()
        assertThat(line(steps)).isEqualTo("open type(Buy bread)")
    }

    @Test
    fun `Enter in a search field sends nothing`() {
        fun results(found: String?, hint: String?, id: String?, label: String?, typed: String?) = screen(PKG, title = "Food") {
            if (label != null) text(label, box = Box(40, 40, 400, 95))
            field(hint = hint, id = id, text = typed, box = Box(40, 100, 1_040, 240))
            if (found != null) {
                text("Results for $found")
                text(found)
                list(id = "results") { for (n in listOf("Oven", "Stone")) row { text("$n $found") } }
            }
            keyboard(top = 1_440)
        }
        val fields = listOf(
            Triple("Search", "q", null),
            Triple("Find a restaurant", null, null),
            Triple("Поиск", null, null),
            Triple("Найти еду", "field", null),
            Triple("חיפוש", null, null),
            Triple("Restaurants, dishes", "search_src_text", null),
            Triple(null, null, "Search"),
            Triple(null, "searchField", null),
        )
        for ((hint, id, label) in fields) {
            for (tells in listOf(true, false)) {
                val steps = shown(
                    results(null, hint, id, label, null),
                    results(null, hint, id, label, "pizza"),
                    listOf(480L to results("pizza", hint, id, label, null)),
                    "pizza",
                    tells,
                )
                assertWithMessage("$hint, $id, $label").that(steps.none { it.once }).isTrue()
                if (tells) assertWithMessage("$hint, $id, $label").that(steps.last().kind).isEqualTo(StepKind.ENTER)
            }
        }
    }

    @Test
    fun `Enter in a form sends nothing`() {
        fun mail(typed: String?, chips: List<String>) = screen(PKG, title = "Compose") {
            text("To", box = Box(40, 210, 120, 270))
            var x = 140
            for (c in chips) {
                button(c, box = Box(x, 200, x + 400, 280))
                x += 420
            }
            field(hint = "To", id = "to", text = typed, box = Box(x, 200, 1_040, 280))
            field(hint = "Subject", id = "subject", box = Box(40, 300, 1_040, 420))
            field(hint = "Write something", id = "body", box = Box(40, 440, 1_040, 1_000))
            keyboard(top = 1_440)
        }
        val chip = shown(mail(null, emptyList()), mail("anna@example.com", emptyList()), listOf(480L to mail(null, listOf("anna@example.com"))), "anna@example.com")
        assertThat(line(chip)).isEqualTo("open type(anna@example.com) enter(To)")

        fun name(typed: String?) = screen(PKG, title = "Welcome") {
            text("What is your name?")
            field(hint = "Name", id = "name", text = typed)
            keyboard()
        }
        val next = screen(PKG, title = "Welcome") {
            text("Hello Dana")
            text("What do you like?")
            text("Choose three")
            button("Music")
            button("Sports")
        }
        val steps = shown(name(null), name("Dana"), listOf(480L to next), "Dana", tells = false)
        assertThat(line(steps)).isEqualTo("open type(Dana) enter(What is your name?)")
    }

    @Test
    fun `taking the keyboard away is no key, although the page has grown since the first letter`() {
        fun note(typed: String?, isReady: Boolean, keyboard: Boolean = true) = screen(PKG, title = "Note") {
            icon("Back")
            field(hint = "Title", text = typed, box = if (keyboard) Box(40, 200, 1_040, 320) else Box(40, 201, 1_040, 321))
            if (isReady) for (n in listOf("Bold", "Italic", "Code", "Math", "Ordered list", "Attach a file")) icon(n)
            if (keyboard) keyboard(top = 1_440)
        }
        val steps = shown(note(null, isReady = false), note("Garden", isReady = true), listOf(480L to note("Garden", isReady = true, keyboard = false)), "Garden", tells = false)
        assertThat(line(steps)).isEqualTo("open type(Garden)")
    }

    private fun task(steps: List<Step>) = Task("t", "Greet", steps, salt = "t", hasRun = true)

    /** A chat that sends with Enter. */
    private inner class ChatApp : World() {
        var typed: String? = null
        var isOpen = false
        val sent = ArrayList<String>()

        override fun screen(now: Long): Screen = if (isOpen) chat(typed, listOf("Hi there") + sent, keyboard = typed != null) else home

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> isOpen = true
                is Action.Write -> typed = a.text
                is Action.Enter -> typed?.let { sent += it }.also { typed = null }
                is Action.Press -> if (Look(on).face(checkNotNull(node)).name == "Send") typed?.let { sent += it }.also { typed = null }
                else -> Unit
            }
            note(a::class.simpleName.orEmpty())
        }
    }

    @Test
    fun `a run counts down before it, and tells that it went out`() {
        val app = ChatApp()
        val phone = FakePhone(app)
        val steps = chatShown("Good morning", listOf("Hi there"))
        val r = phone.run(task(steps))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(app.sent).containsExactly("Good morning")
        val key = task(steps).flat.last().key
        assertThat(r.sent).containsExactly(key)
        assertThat(phone.effects.filterIsInstance<RunEffect.Count>()).isNotEmpty()
        assertWithMessage("written down before it happened").that(phone.far?.sent).containsExactly(key)
    }

    private companion object {
        const val PKG = "com.chat"
        val LONG = "I wanted to tell you about the trip we made last summer. " + "First we went to the sea, then into the mountains. ".repeat(12).trim()
    }
}
