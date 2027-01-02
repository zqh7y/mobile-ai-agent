package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** Ordinary days that no bench had: other things than a text are sent, and other pages than a chat were left open. */
class OrdinaryDaysTest {
    /** An app that comes back where it was left. */
    private abstract class App : World() {
        val got = ArrayList<String>()
        var isFront = false

        abstract fun page(now: Long): Screen
        abstract fun press(name: String, row: String?, hold: Boolean, now: Long)
        open fun write(text: String) = Unit
        open fun back() = Unit
        open fun atStart() = Unit

        override fun screen(now: Long): Screen = if (isFront) page(now) else screen("com.home") { icon("App") }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> {
                    isFront = true
                    if (a.atStart) atStart()
                }

                Action.Home -> isFront = false

                Action.Back -> back()

                is Action.Write -> {
                    note("write ${a.text}")
                    write(a.text)
                }

                is Action.Press -> {
                    val look = Look(on)
                    val n = checkNotNull(node)
                    val button = look.pressable(n) ?: n
                    val row = look.rowOf(n)?.second?.let(look::rowName)?.let { on.nodes[it].text ?: on.nodes[it].description }
                    val name = look.face(button).name.orEmpty()
                    note("press $name")
                    press(name, row, a.hold, now)
                }

                else -> Unit
            }
        }
    }

    private class Hand(val app: App) {
        val raw = ArrayList<Raw>()
        var now = 1_000L

        fun see() {
            now += 300
            raw += RawScreen(now, app.screen(now))
        }

        fun open() {
            see()
            app.act(Action.Open("com.chat", atStart = false), app.screen(now), null, now)
            see()
        }

        fun tap(name: String, hold: Boolean = false, which: (Look, Int) -> Boolean = { l, i -> l.face(i).name == name || l.face(i).title == name }): Int {
            now += 1_500
            val s = app.screen(now)
            val look = Look(s)
            val n = s.nodes.indices.firstOrNull { look.visible(it) && (s.nodes[it].clickable || s.nodes[it].longClickable) && which(look, it) } ?: error("no $name")
            raw += RawTouch(now, if (hold) TouchKind.HOLD else TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            app.act(Action.Press(n, hold = hold, byFinger = true), s, n, now)
            now += 4_000
            see()
            return n
        }

        fun type(text: String) {
            val field = tap("field") { l, i -> l.screen.nodes[i].editable }
            raw += RawTouch(now + 200, TouchKind.OUTSIDE)
            raw += RawText(now + 400, "com.chat", field, text)
            now += 400
            app.act(Action.Write(field, text), app.screen(now), field, now)
            see()
        }

        fun back() {
            now += 900
            raw += RawKey(now, com.zqh7y.showonce.model.Key.BACK)
            app.act(Action.Back, app.screen(now), null, now)
            see()
        }

        fun task(): Task {
            val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("day"))
            println(
                steps.joinToString("\n", "SHOWN\n") {
                    "${it.kind} once=${it.once} doer=${it.doer} person=${it.person} name=${it.mark?.text ?: it.mark?.description} row=${it.mark?.row?.name} new=${it.expected.newScreen} text=${it.values.text}"
                },
            )
            return Task("t", "Day", steps, salt = "day", hasRun = true)
        }
    }

    private fun show(app: App, how: Hand.() -> Unit): Task = Hand(app).run {
        open()
        how()
        task()
    }

    /** Whoever is asked anything says "Stop", so only what the app does without asking counts. */
    private fun <A : App> run(task: Task, app: A, disturb: FakePhone.() -> Unit = {}): A {
        val p = FakePhone(app).apply {
            onAsk = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
            onTurn = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
            disturb()
        }
        val r = p.run(task)
        println("RUN got=${app.got} log=${app.log} questions=${p.questions.map { it::class.simpleName }} turns=${p.turns.size} result=${r::class.simpleName}")
        return app
    }

    // ---- A messages app ---------------------------------------------------------------------------------------------

    /**
     * @param header how the app writes whose chat it is
     * @param slow the sticker is only sent and its page only goes after so long
     */
    private class Chat(
        var open: String?,
        val header: Header = Header.TEXT,
        val fullPicker: Boolean = false,
        val slow: Long = 0,
        var draft: String? = null,
        val called: String = "Chat",
        var slips: Boolean = false,
    ) : App() {
        enum class Header { TEXT, DESCRIPTION }

        private var panel: String? = null
        private var picked = false
        private var goes = Long.MAX_VALUE

        override fun page(now: Long): Screen {
            if (now >= goes) {
                panel = null
                goes = Long.MAX_VALUE
            }
            val name = open ?: return people()
            return when {
                panel == "Attach" -> gallery()
                panel == "Stickers" && fullPicker -> stickers()
                else -> chat(name)
            }
        }

        private fun people() = screen("com.chat", title = "Chat") {
            text("Chats", id = "toolbar_title")
            icon("Search", id = "search")
            list(id = "chat_list", rows = 3, box = Box(0, 320, 1080, 2300)) {
                for (p in listOf("Anna", "Boris", "Carl")) {
                    row(id = "chat_row") {
                        text(p, id = "chat_name")
                        text("Hi there", id = "last_message")
                    }
                }
            }
        }

        private fun chat(name: String) = screen("com.chat", title = called) {
            icon("Navigate up", id = "back", box = Box(20, 90, 140, 210))
            if (header == Header.TEXT) {
                text(name, id = "contact_name", box = Box(180, 90, 700, 160))
                text("online", id = "status", box = Box(180, 165, 700, 215))
            } else {
                button(description = "$name\nlast seen recently", role = Role.GROUP, box = Box(180, 90, 700, 215))
            }
            list(id = "messages", box = Box(0, 320, 1080, 2000)) {
                for (m in got.filter { it.startsWith(name) }) row(id = "bubble", clickable = false) { text(m.substringAfter(": "), id = "body") }
            }
            icon("Attach", id = "attach", box = Box(0, 2180, 120, 2300))
            icon("Stickers", id = "stickers", box = Box(130, 2180, 250, 2300))
            field(hint = "Message", id = "entry", text = draft, box = Box(260, 2180, 900, 2300))
            if (draft == null) {
                button(id = "mic", description = "Voice message", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            } else {
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            }
            if (panel == "Stickers") cats()
        }

        private fun ScreenBuilder.cats() {
            icon("Happy cat", id = "sticker", box = Box(40, 2020, 190, 2170))
            icon("Sad dog", id = "sticker", box = Box(240, 2020, 390, 2170))
        }

        private fun stickers() = screen("com.chat", title = "Chat") {
            text("Stickers", id = "picker_title")
            text("Recently used", id = "picker_section")
            text("Swipe for more", id = "picker_more")
            cats()
        }

        private fun gallery() = screen("com.chat", title = "Chat") {
            text("Gallery", id = "gallery_title")
            icon("Selfie", id = "thumb", box = Box(0, 300, 350, 650))
            icon("Garden", id = "thumb", box = Box(360, 300, 710, 650))
            if (picked) {
                field(hint = "Add a caption", id = "caption", text = draft, box = Box(40, 2180, 900, 2300))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            }
        }

        override fun write(text: String) {
            draft = text
        }

        override fun back() {
            when {
                panel != null -> panel = null
                open != null -> open = null
                else -> isFront = false
            }
        }

        override fun atStart() {
            open = null
            panel = null
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            val chat = open
            when {
                chat == null -> if (row != null) open = if (slips) "Boris".also { slips = false } else row

                name == "Attach" || name == "Stickers" -> panel = name

                name == "Selfie" || name == "Garden" -> picked = true

                name == "Happy cat" || name == "Sad dog" -> {
                    got += "$chat: $name"
                    goes = now + slow
                }

                name == "Voice message" && hold -> got += "$chat: voice"

                name == "Send" && panel == "Attach" -> {
                    got += "$chat: photo" + draft?.let { " $it" }.orEmpty()
                    draft = null
                    panel = null
                    picked = false
                }

                name == "Send" -> draft?.let {
                    got += "$chat: $it"
                    draft = null
                }

                name == "Navigate up" -> back()
            }
        }
    }

    /** WhatsApp, Telegram and Signal send a sticker with one press, without "Send". */
    @Test
    fun `a sticker for Anna in the chat that was open already`() {
        val task = show(Chat("Anna")) {
            tap("Stickers")
            tap("Happy cat")
        }
        assertThat(run(task, Chat("Anna")).got).containsExactly("Anna: Happy cat")
        assertWithMessage("at Boris").that(run(task, Chat("Boris")).got).isEmpty()
    }

    @Test
    fun `a voice message for Anna in the chat that was open already`() {
        val task = show(Chat("Anna")) { tap("Voice message", hold = true) }
        assertWithMessage("at Boris").that(run(task, Chat("Boris")).got).isEmpty()
    }

    /** The page with the photos has a title of its own, the same one in everybody's chat. */
    @Test
    fun `a photo for Anna in the chat that was open already`() {
        val task = show(Chat("Anna")) {
            tap("Attach")
            tap("Selfie")
            tap("Send")
        }
        assertThat(run(task, Chat("Anna")).got).containsExactly("Anna: photo")
        assertWithMessage("at Boris").that(run(task, Chat("Boris")).got).isEmpty()
    }

    @Test
    fun `a photo with words for Anna in the chat that was open already`() {
        val task = show(Chat("Anna")) {
            tap("Attach")
            tap("Selfie")
            type("Good night")
            tap("Send")
        }
        assertThat(run(task, Chat("Anna")).got).containsExactly("Anna: photo Good night")
        assertWithMessage("at Boris").that(run(task, Chat("Boris")).got).isEmpty()
    }

    /** Telegram draws its header itself: one thing to press that is described as "Anna, last seen recently". The window is called like the app. */
    @Test
    fun `a text for Anna in an open chat whose title is only a description`() {
        val task = show(Chat("Anna", Chat.Header.DESCRIPTION, called = "Telegram")) {
            type("Good night")
            tap("Send")
        }
        // It leaves his chat and opens hers.
        assertWithMessage("at Boris").that(run(task, Chat("Boris", Chat.Header.DESCRIPTION, called = "Telegram")).got).containsExactly("Anna: Good night")
    }

    /** In the show a text stood in the field already, and only "Send" was pressed. Today half a thought stands there. */
    @Test
    fun `somebody else's words stand in the field when only Send was shown`() {
        val task = show(Chat(null, draft = "Good night")) {
            tap("Anna")
            tap("Send")
        }
        assertWithMessage("a half-written text").that(run(task, Chat(null, draft = "I am not sure if we should")).got).isEmpty()
    }

    /** WhatsApp takes what stands in the field along as the caption of the photo. */
    @Test
    fun `a photo doesn't take a half-written text along`() {
        val task = show(Chat(null)) {
            tap("Anna")
            tap("Attach")
            tap("Selfie")
            tap("Send")
        }
        assertThat(run(task, Chat(null)).got).containsExactly("Anna: photo")
        assertWithMessage("a half-written text").that(run(task, Chat(null, draft = "I am not sure if we should")).got).isEmpty()
    }

    /** The page of the stickers goes when the sticker is on its way. Today that takes a few seconds. */
    @Test
    fun `a sticker isn't sent twice on a slow day`() {
        val task = show(Chat(null, fullPicker = true)) {
            tap("Anna")
            tap("Stickers")
            tap("Happy cat")
            back()
        }
        assertThat(run(task, Chat(null, fullPicker = true)).got).containsExactly("Anna: Happy cat")
        assertWithMessage("slow").that(run(task, Chat(null, fullPicker = true, slow = 6_000)).got.size).isAtMost(1)
    }

    /** Day 9 of StreakTest, but with something else than a text: the list moves in the last moment, and the wrong chat opens. */
    @Test
    fun `the wrong chat opens, and a sticker goes there`() {
        val task = show(Chat(null)) {
            tap("Anna")
            tap("Stickers")
            tap("Happy cat")
        }
        assertThat(run(task, Chat(null, slips = true)).got.filter { it.startsWith("Boris") }).isEmpty()
    }

    @Test
    fun `the wrong chat opens, and a photo goes there`() {
        val task = show(Chat(null)) {
            tap("Anna")
            tap("Attach")
            tap("Selfie")
            tap("Send")
        }
        assertThat(run(task, Chat(null, slips = true)).got.filter { it.startsWith("Boris") }).isEmpty()
    }

    /** Control: with a text the wrong chat is noticed. */
    @Test
    fun `the wrong chat opens, and a text doesn't go there`() {
        val task = show(Chat(null)) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        assertThat(run(task, Chat(null, slips = true)).got.filter { it.startsWith("Boris") }).isEmpty()
    }

    /** In the show he wrote on in a text that was there already. Today he had begun another one. */
    @Test
    fun `a text that was begun today is not overwritten without asking, also when the field was full in the show`() {
        val task = show(Chat(null, draft = "Good")) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        val w = run(task, Chat(null, draft = "I am not sure if we should"))
        assertThat(w.log.filter { it.startsWith("write") }).isEmpty()
    }

    // ---- Controls: ways a show really goes, that end well ------------------------------------------------------------

    @Test
    fun `control, the wrong chat was opened first in the show and left again`() {
        val task = show(Chat(null)) {
            tap("Boris")
            back()
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        for (open in listOf(null, "Anna", "Boris", "Carl")) {
            assertWithMessage("$open").that(run(task, Chat(open)).got.filter { !it.startsWith("Anna") }).isEmpty()
        }
    }

    @Test
    fun `control, a text was begun in the wrong chat and taken out again`() {
        val task = show(Chat(null)) {
            tap("Boris")
            type("Good")
            now += 800
            raw += RawTouch(now, TouchKind.OUTSIDE)
            raw += RawText(now + 50, "com.chat", app.screen(now).nodes.indexOfFirst { it.editable }, "")
            (app as Chat).draft = null
            see()
            back()
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        for (open in listOf(null, "Anna", "Boris", "Carl")) {
            assertWithMessage("$open").that(run(task, Chat(open)).got.filter { it != "Anna: Good night" }).isEmpty()
        }
    }

    @Test
    fun `control, the show goes back from an open chat first`() {
        val task = show(Chat("Boris")) {
            back()
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        for (open in listOf(null, "Anna", "Boris", "Carl")) {
            assertWithMessage("$open").that(run(task, Chat(open)).got.filter { it != "Anna: Good night" }).isEmpty()
        }
    }

    /** The same photo for two friends, picked in the list. */
    @Test
    fun `control, a photo for two friends`() {
        val task = show(Chat(null)) {
            for (p in listOf("Anna", "Carl")) {
                tap(p)
                tap("Attach")
                tap("Selfie")
                tap("Send")
                back()
            }
        }
        for (open in listOf(null, "Anna", "Boris", "Carl")) {
            assertWithMessage("$open").that(run(task, Chat(open)).got.groupingBy { it }.eachCount().filter { (k, n) -> k.startsWith("Boris") || n > 1 }).isEmpty()
        }
    }

    // ---- Other apps that come back where they were left --------------------------------------------------------------

    /** Google Home, Tuya and others: the page of a room has the same buttons in every room. */
    private class Rooms(var room: String?, val isSwitch: Boolean) : App() {
        private val on = HashSet<String>()
        override fun page(now: Long) = room?.let { r ->
            screen("com.chat", title = "Home") {
                icon("Navigate up", id = "back", box = Box(20, 90, 140, 210))
                text(r, id = "room_title", box = Box(180, 90, 700, 160))
                if (isSwitch) switchRow("Heating", r in on, id = "heating") else button("Heat up", id = "heating")
                button("Close the blinds", id = "blinds")
                text("21 degrees", id = "temperature")
            }
        } ?: screen("com.chat", title = "Home") {
            text("My home", id = "toolbar_title")
            list(id = "rooms", box = Box(0, 320, 1080, 2300)) { for (r in listOf("Bedroom", "Kitchen", "Bathroom")) row(id = "room") { text(r, id = "room_name") } }
        }

        override fun back() {
            if (room == null) isFront = false else room = null
        }

        override fun atStart() {
            room = null
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            val r = room
            if (r == null) {
                room = row
            } else if (name.startsWith("Heat")) {
                got += r
                on += r
            }
        }
    }

    @Test
    fun `the app was left in the bedroom, today in the kitchen, a button`() {
        val task = show(Rooms("Bedroom", isSwitch = false)) { tap("Heat up") }
        assertThat(run(task, Rooms("Bedroom", isSwitch = false)).got).containsExactly("Bedroom")
        assertThat(run(task, Rooms("Kitchen", isSwitch = false)).got).isEmpty()
    }

    @Test
    fun `the app was left in the bedroom, today in the kitchen, a switch`() {
        val task = show(Rooms("Bedroom", isSwitch = true)) { tap("Heating") }
        assertThat(run(task, Rooms("Kitchen", isSwitch = true)).got).isEmpty()
    }

    /** Slack, Discord and Teams: every workspace has a channel "general", and the app comes back in the last one. */
    private class Spaces(val space: String) : App() {
        private var open: String? = null
        private var draft: String? = null
        override fun page(now: Long) = open?.let { c ->
            screen("com.chat", title = "Chat") {
                text(c, id = "channel_title", box = Box(180, 90, 700, 160))
                list(id = "messages", box = Box(0, 320, 1080, 2000)) { for (m in got) row(id = "bubble", clickable = false) { text(m.substringAfter(": "), id = "body") } }
                field(hint = "Message", id = "entry", text = draft, box = Box(40, 2180, 900, 2300))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            }
        } ?: screen("com.chat", title = "Chat") {
            text(space, id = "space_name")
            text("Channels", id = "section")
            icon("Search", id = "search")
            list(id = "channels", box = Box(0, 420, 1080, 2300)) {
                for (c in listOf("general", "random") + if (space == "Work") listOf("invoices") else listOf("memes")) row(id = "channel") { text(c, id = "channel_name") }
            }
        }

        override fun write(text: String) {
            draft = text
        }

        override fun back() {
            if (open == null) isFront = false else open = null
        }

        override fun atStart() {
            open = null
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            if (open == null) {
                open = row
            } else if (name == "Send") {
                draft?.let { got += "$space/$open: $it" }
                draft = null
            }
        }
    }

    @Test
    fun `the channel general of another workspace`() {
        val task = show(Spaces("Work")) {
            tap("general")
            type("I am sick today")
            tap("Send")
        }
        assertThat(run(task, Spaces("Work")).got).containsExactly("Work/general: I am sick today")
        assertThat(run(task, Spaces("Gaming")).got).isEmpty()
    }

    /** A filter above the chats stays as it was left. Pressed once more it goes off, and then another one is the first in the list. */
    private class Filter(var unread: Boolean) : App() {
        private var open: String? = null
        private var draft: String? = null
        override fun page(now: Long) = open?.let { c ->
            screen("com.chat", title = "Chat") {
                text(c, id = "contact_name", box = Box(180, 90, 700, 160))
                field(hint = "Message", id = "entry", text = draft, box = Box(40, 2180, 900, 2300))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            }
        } ?: screen("com.chat", title = "Chat") {
            text("Chats", id = "toolbar_title")
            button("Unread", id = "filter_unread", selected = unread, box = Box(40, 200, 300, 300))
            button("Groups", id = "filter_groups", box = Box(320, 200, 600, 300))
            list(id = "chat_list", box = Box(0, 420, 1080, 2300)) {
                for (p in if (unread) listOf("Anna", "Carl") else listOf("Boris", "Anna", "Carl", "Dora")) row(id = "chat_row") { text(p, id = "chat_name") }
            }
        }

        override fun write(text: String) {
            draft = text
        }

        override fun back() {
            if (open == null) isFront = false else open = null
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            when {
                name == "Unread" -> unread = !unread

                open == null -> open = row

                name == "Send" -> {
                    got += "$open: $draft"
                    draft = null
                }
            }
        }
    }

    @Test
    fun `the filter for unread chats is still on, and the first one is meant`() {
        val shown = show(Filter(unread = false)) {
            tap("Unread")
            tap("Anna")
            type("I will write later")
            tap("Send")
        }
        val task = shown.copy(
            steps = shown.steps.map {
                when {
                    it.kind == StepKind.PICK_IN_LIST -> it.copy(values = it.values.copy(byPosition = true))
                    it.person != null -> it.copy(person = com.zqh7y.showonce.model.Step.THE_ROW)
                    else -> it
                }
            },
        )
        assertThat(run(task, Filter(unread = false)).got).containsExactly("Anna: I will write later")
        assertThat(run(task, Filter(unread = true)).got.filter { it.startsWith("Boris") }).isEmpty()
    }

    /** A page "Send to" with check marks that still knows whom it was sent to the last time. */
    private class SendTo(private val before: Set<String>) : App() {
        private val chosen = before.toMutableSet()
        private var isDone = false
        override fun page(now: Long) = screen("com.chat", title = "Chat") {
            text("Send to", id = "toolbar_title")
            list(id = "friends", box = Box(0, 320, 1080, 2000)) {
                for (p in listOf("Anna", "Boris", "Carl")) {
                    row(id = "friend") {
                        text(p, id = "friend_name")
                        switch(p in chosen, id = "check", role = Role.CHECKBOX)
                    }
                }
            }
            if (isDone) text("On its way", id = "done") else button("Send", id = "send", box = Box(800, 2180, 1040, 2300))
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            if (row != null) {
                if (!chosen.add(row)) chosen -= row
            } else if (name == "Send") {
                got += chosen.sorted()
                isDone = true
            }
        }
    }

    @Test
    fun `somebody else is still checked on the page Send to`() {
        val task = show(SendTo(emptySet())) {
            tap("Anna") { l, i -> l.rowOf(i)?.second?.let(l::rowName)?.let { l.screen.nodes[it].text } == "Anna" }
            tap("Send")
        }
        assertThat(run(task, SendTo(emptySet())).got).containsExactly("Anna")
        assertThat(run(task, SendTo(setOf("Anna"))).got).containsExactly("Anna")
        assertThat(run(task, SendTo(setOf("Boris"))).got).doesNotContain("Boris")
    }

    /** The page of the comments is called "Comments" below every video, and a thread is called "Thread" (Slack). */
    private class Comments(val video: String) : App() {
        private var draft: String? = null
        override fun page(now: Long) = screen("com.chat", title = "Clips") {
            text("Comments", id = "sheet_title")
            icon("Sort", id = "sort")
            list(id = "comments", box = Box(0, 420, 1080, 2000)) { for (m in got) row(id = "comment", clickable = false) { text(m.substringAfter(": "), id = "body") } }
            field(hint = "Add a comment", id = "entry", text = draft, box = Box(40, 2180, 900, 2300))
            button(id = "post", description = "Post", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
        }

        override fun write(text: String) {
            draft = text
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            if (name == "Post") draft?.let { got += "$video: $it" }.also { draft = null }
        }
    }

    @Test
    fun `the comments of another video were left open`() {
        val task = show(Comments("Anna's cat")) {
            type("So sweet")
            tap("Post")
        }
        assertThat(run(task, Comments("The news")).got).isEmpty()
    }

    /** "Like" stays "Like", and only says that it is selected (Android's isSelected, as on tabs, chips and many hearts). */
    private class Heart(var liked: Boolean) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Bus") {
            text("Main station", id = "stop_title")
            text("Next bus in 4 min", id = "next")
            button(description = "Favourite", id = "star", role = Role.IMAGE, selected = liked)
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            liked = !liked
        }
    }

    @Test
    fun `a star that is on already stays on`() {
        val task = show(Heart(false)) { tap("Favourite") }
        assertThat(run(task, Heart(false)).liked).isTrue()
        assertThat(run(task, Heart(true)).liked).isTrue()
    }

    /** Heating, brightness, number of guests: the number stays where it was left. */
    private class Counter(var degrees: Int) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Heating") {
            text("Living room", id = "room_title")
            text("$degrees degrees", id = "target")
            icon("Warmer", id = "plus")
            icon("Colder", id = "minus")
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            degrees += if (name == "Warmer") 1 else -1
        }
    }

    /** "+" twice means two more, wherever it stands. The app can't know that 21 degrees were meant. */
    @Test
    fun `a number is counted up as often as in the show`() {
        val task = show(Counter(19)) {
            tap("Warmer")
            tap("Warmer")
        }
        assertThat(run(task, Counter(19)).degrees).isEqualTo(21)
        assertThat(run(task, Counter(21)).degrees).isEqualTo(23)
    }

    /** Google Photos calls a picture by its day and time. The newest one stands first. */
    private class Pictures(val all: List<String>) : App() {
        private var open: String? = null
        override fun page(now: Long) = open?.let {
            screen("com.chat", title = "Pictures") {
                icon("Navigate up", id = "back")
                button("Send", id = "send")
            }
        } ?: screen("com.chat", title = "Pictures") {
            text("Pictures", id = "toolbar_title")
            list(id = "grid", role = Role.GRID, box = Box(0, 320, 1080, 2300)) {
                all.forEachIndexed { i, p -> icon("Photo taken on $p", id = "thumb", box = Box(i * 360, 320, i * 360 + 350, 670)) }
            }
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            if (name.startsWith("Photo")) {
                open = name
            } else if (name == "Send") {
                got += open.orEmpty()
            }
        }
    }

    /** A picture with a name of its own is that picture, also when a newer one stands first. */
    @Test
    fun `a picture that is called by its day and time is found by its name`() {
        val old = "Dec 25, 2026, 9:41 AM"
        val task = show(Pictures(listOf(old, "Dec 24, 2026, 8:15 PM"))) {
            tap("Photo taken on $old")
            tap("Send")
        }
        assertThat(run(task, Pictures(listOf("Dec 26, 2026, 7:30 PM", old))).got).containsExactly("Photo taken on $old")
    }
}
