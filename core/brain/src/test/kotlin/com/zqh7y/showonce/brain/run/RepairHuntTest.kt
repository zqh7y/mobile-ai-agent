package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Learner
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** Ordinary days on which the rules for chats did harm, asked for nothing, or missed something. */
class RepairHuntTest {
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
            raw += RawKey(now, Key.BACK)
            app.act(Action.Back, app.screen(now), null, now)
            see()
        }

        fun task(): Task {
            val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("day"))
            val (s, g) = Groups.group(steps)
            return Task("t", "Day", s, g, salt = "day", hasRun = true)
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
        p.run(task)
        return app
    }

    /** Day after day. Whoever is asked shows [button] again, and what was learned is kept. Returns the questions of every day. */
    private fun days(task: Task, days: List<App>, button: String): List<Int> {
        var t = task
        return days.map { app ->
            val p = FakePhone(app).apply {
                onAsk = { q, phone ->
                    if (q is Question.Show || q is Question.Which) listOf(phone.user(button)) else listOf(RunEvent.Stop(phone.now))
                }
                onTurn = { _, phone -> listOf(phone.user(button)) }
            }
            val r = p.run(t)
            t = p.saved ?: t
            p.questions.size + p.turns.size + if (r is RunResult.Done) 0 else 100
        }
    }

    // ---- Pages whose title is another one every day -------------------------------------------------------------------

    /** Any page with a title of the day. [field]: with a line to write in at the bottom. */
    private class Page(val title: String, val field: Boolean = false, val button: String = "Play", val below: String = "Library") : App() {
        override fun page(now: Long) = screen("com.chat", title = "App") {
            text(title, id = "title", box = Box(60, 120, 1000, 200))
            text(below, id = "section", box = Box(60, 700, 1000, 770))
            icon("Settings", id = "settings", box = Box(60, 800, 180, 920))
            icon("Share a link", id = "link", box = Box(260, 800, 380, 920))
            button(button, id = "main", box = Box(60, 1200, 1000, 1320))
            if (got.isNotEmpty()) text("On it", id = "state", box = Box(60, 1400, 1000, 1470))
            if (field) field(hint = "How was it?", id = "note", box = Box(40, 2000, 1000, 2150))
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            if (name == button) got += name
        }
    }

    /** A podcast app comes back on the page of the episode, a taxi app on the page with today's address. */
    @Test
    fun `an episode of the day is asked about once, then it plays by itself`() {
        val task = show(Page("The fall of Rome")) { tap("Play") }
        val asked = days(task, listOf("Why cats purr", "A walk on the moon", "Bread", "The last king", "Deep sea", "Old maps").map { Page(it) }, "Play")
        assertWithMessage("questions per day").that(asked.drop(3)).containsExactly(0, 0, 0)
    }

    @Test
    fun `a diary that is called like the day is never asked about`() {
        val task = show(Page("Sunday", field = true, button = "Happy")) { tap("Happy") }
        val asked = days(task, listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday").map { Page(it, field = true, button = "Happy") }, "Happy")
        assertWithMessage("questions per day").that(asked.drop(3)).containsExactly(0, 0)
    }

    @Test
    fun `a page with a title of the day and a line to write in stops asking`() {
        val task = show(Page("Autumn leaves", field = true, button = "Happy")) { tap("Happy") }
        val asked = days(task, listOf("First frost", "Warm tea", "Long night", "Snow", "Wind").map { Page(it, field = true, button = "Happy") }, "Happy")
        assertWithMessage("questions per day").that(asked.drop(3)).containsExactly(0, 0)
    }

    /** Only he knows if today's chat is the right one, however often he says so. */
    @Test
    fun `what sends is asked about under every other name`() {
        val task = show(Messenger("Anna")) {
            type("Good night")
            tap("Send")
        }
        val send = task.steps.last()
        val at = task.flat.last()
        var t = task
        for ((i, name) in listOf("Boris", "Carl", "Dora").withIndex()) {
            val s = Messenger(name).apply { isFront = true }.screen(0)
            val shown = Marks(WordHash("day")).of(s, "Send").copy(heading = i + 1L)
            t = Learner.learn(t, at.copy(step = t.steps.last()), shown, now = i + 1L)
        }
        assertThat(t.steps.last().person).isEqualTo("Anna")
        assertThat(t.steps.last().mark).isEqualTo(send.mark)
        assertThat(t.steps.last().learned.map { it.mark.heading }).doesNotContain(null)
    }

    // ---- A picture is nobody ----------------------------------------------------------------------------------------------

    /** The picture has a description. Another day it stands below the buttons, or the page looks a bit different. */
    private class Photo(val isFirst: Boolean, val note: Boolean = true) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Chat") {
            val picture = if (isFirst) Box(20, 200, 1060, 740) else Box(20, 700, 1060, 1240)
            val top = if (isFirst) 800 else 300
            icon("A lake in the evening", id = "picture", clickable = false, box = picture)
            button("Like", id = "like", box = Box(40, top, 300, top + 120))
            button("Share", id = "share", box = Box(340, top, 600, top + 120))
            if (note) field(hint = "Say something", id = "note", box = Box(40, 2000, 1000, 2150))
            if (got.isNotEmpty()) text("Shared", id = "state", box = Box(40, 1500, 500, 1570))
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            got += name
        }
    }

    @Test
    fun `the words of a big picture on a web page are nobody either`() {
        fun page(role: Role, height: Int) = screen("com.web", title = null) {
            node(Node(role = role, text = "A lake in the evening", box = Box(40, 260, 1040, 260 + height)))
            button("Share", id = "share", box = Box(340, 1_100, 1040, 1_230))
        }
        assertThat(Persons.leftOpen(Look(page(Role.IMAGE, 580)))).isNull()
        assertThat(Persons.leftOpen(Look(page(Role.TEXT, 70)))).isEqualTo("A lake in the evening")
    }

    @Test
    fun `what is on a big picture is not whose chat it is`() {
        assertThat(show(Photo(isFirst = true)) { tap("Share") }.steps.last().person).isNull()
        assertThat(run(show(Photo(isFirst = true)) { tap("Like") }, Photo(isFirst = true)).got).containsExactly("Like")
        assertThat(run(show(Photo(isFirst = true)) { tap("Like") }, Photo(isFirst = false)).got).containsExactly("Like")
    }

    @Test
    fun `the little picture beside a chat still says whose it is`() {
        val s = screen("com.chat", title = "Chat") {
            icon("Anna", id = "photo", clickable = false, box = Box(160, 90, 280, 210))
            field(hint = "Message", id = "entry", box = Box(260, 2180, 900, 2300))
        }
        assertThat(Persons.leftOpen(Look(s))).isEqualTo("Anna")
    }

    @Test
    fun `what stands above the first field of a form is nobody`() {
        fun form(label: String) = screen("com.files", title = null) {
            text(label, box = Box(68, 300, 1_012, 343))
            field(hint = "Title", id = "name", box = Box(68, 330, 744, 438))
            button("OK")
        }
        for (label in listOf("Name", "Name:", "Название", "שם")) assertThat(Persons.leftOpen(Look(form(label)))).isNull()
        assertThat(Persons.leftOpen(Look(form("Anna")))).isEqualTo("Anna")
    }

    @Test
    fun `the form for a new note is for nobody, although its name goes along with OK`() {
        class Notes : App() {
            var file: String? = null
            var isAsked = false
            override fun page(now: Long) = screen("com.files", title = null) {
                if (isAsked) {
                    text("Name", box = Box(60, 360, 1000, 420))
                    field(hint = "Title", id = "file", text = file, box = Box(60, 430, 1000, 560))
                    text("Files are not overwritten", box = Box(60, 700, 1000, 760))
                    button("Cancel", id = "button2", box = Box(500, 1200, 740, 1330))
                    button("OK", id = "button1", box = Box(760, 1200, 1000, 1330))
                } else {
                    text(file ?: "Notes", id = "title")
                    icon("New", id = "add", box = Box(880, 2100, 1040, 2260))
                }
            }

            override fun write(text: String) {
                file = text
            }

            override fun press(name: String, row: String?, hold: Boolean, now: Long) {
                if (name == "New") isAsked = true
                if (name == "OK") isAsked = false.also { got += "made $file" }
            }
        }
        val task = show(Notes()) {
            tap("New")
            typeIn("file", "plumber")
            tap("OK")
        }
        assertThat(task.steps.last().doer).isEqualTo(Doer.APP)
        assertThat(run(task, Notes()).got).containsExactly("made plumber")
    }

    @Test
    fun `a name that is gone from a page is asked about, and somebody else's chat still ends the run`() {
        val shown = show(Photo(isFirst = true, note = false)) { tap("Like") }
        val task = shown.copy(steps = shown.steps.map { if (it.kind == StepKind.PRESS) it.copy(person = "A lake in the evening", mark = it.mark?.copy(heading = null)) else it })
        fun ask(app: App): Pair<List<Question>, RunResult> {
            val p = FakePhone(app).apply { onAsk = { _, phone -> listOf(RunEvent.Stop(phone.now)) } }
            val r = p.run(task)
            assertThat(app.got).isEmpty()
            return p.questions to r
        }
        assertThat(ask(Photo(isFirst = false, note = false)).first.single()).isInstanceOf(Question.Show::class.java)
        val chat = show(Messenger("Anna")) { tap("Stickers") }.let { t -> t.copy(steps = t.steps.map { it.copy(mark = it.mark?.copy(heading = null)) }) }
        val p = FakePhone(Messenger("Boris"))
        assertThat(p.run(chat)).isInstanceOf(RunResult.Failed::class.java)
        assertThat(p.pressed).isEmpty()
    }

    // ---- Answering one message ----------------------------------------------------------------------------------------------

    /** Whoever pushes a message to the side answers that one. It stands above the field then. */
    private class Answering(val quotes: Boolean) : App() {
        var isPushed = false
        private var draft: String? = null
        override fun page(now: Long) = screen("com.chat", title = "Chat") {
            text("Anna", id = "contact_name", box = Box(180, 90, 700, 160))
            list(id = "messages", box = Box(0, 320, 1080, 1900)) {
                row(id = "bubble", clickable = false, box = Box(0, 1600, 1080, 1800)) { text("Are you coming?", id = "body", box = Box(40, 1640, 700, 1700)) }
            }
            if (isPushed && quotes) text("Are you coming?", id = "quote", box = Box(40, 2080, 900, 2150))
            field(hint = "Message", id = "entry", text = draft, box = Box(40, 2180, 900, 2300))
            button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
        }

        override fun write(text: String) {
            draft = text
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            if (name == "Send") draft?.let { got += it }
            if (name == "Send") draft = null
        }
    }

    private fun answering(quotes: Boolean): Task {
        val app = Answering(quotes)
        return show(app) {
            now += 1_000
            raw += RawTouch(now, TouchKind.MOVE, 200, 1_670, 700, 1_680)
            app.isPushed = true
            see()
            type("Yes")
            tap("Send")
        }
    }

    @Test
    fun `an answer to one message never goes out as a plain one`() {
        val send = answering(quotes = true).steps.last()
        assertThat(send.doer).isEqualTo(Doer.USER)
        assertThat(send.values.yourTurn).isEqualTo(YourTurnReason.CHOSEN)
        assertThat(run(answering(quotes = true), Answering(quotes = true)).got).isEmpty()
        // A finger that only slipped to the side means nothing.
        assertThat(run(answering(quotes = false), Answering(quotes = false)).got).containsExactly("Yes")
    }

    // ---- Forms ----------------------------------------------------------------------------------------------------------

    /** A list of things to keep track of, and a page for each with yesterday's value in its field. */
    private class Tracker(var value: String, val isLow: Boolean = false) : App() {
        private var open: String? = null
        override fun page(now: Long) = open?.let { c ->
            screen("com.chat", title = "Track") {
                text(c, id = "title", box = Box(180, 90, 700, 160))
                field(hint = "Value", id = "value", text = value, box = if (isLow) Box(40, 1800, 900, 1920) else Box(40, 500, 900, 620))
                button("Save", id = "save", box = Box(700, 2180, 1040, 2300))
            }
        } ?: screen("com.chat", title = "Track") {
            text("My values", id = "toolbar_title")
            list(id = "things", box = Box(0, 320, 1080, 2300)) { for (r in listOf("Weight", "Sleep", "Steps")) row(id = "thing") { text(r, id = "thing_name") } }
        }

        override fun write(text: String) {
            value = text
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
            } else if (name == "Save") {
                got += "$open=$value"
                open = null
            }
        }
    }

    @Test
    fun `the value of yesterday is replaced, as in the show`() {
        val task = show(Tracker("71")) {
            tap("Weight")
            type("72")
            tap("Save")
        }
        assertThat(run(task, Tracker("73")).got).containsExactly("Weight=72")
    }

    /** A daily form at work: the name is filled in, a comment is typed, "Fine" is chosen, and then it is sent. */
    private class Form(val name: String = "Adam Levi") : App() {
        private var note: String? = null
        private var fine = false
        override fun page(now: Long) = screen("com.chat", title = "Work") {
            text("Daily report", id = "title", box = Box(60, 120, 1000, 200))
            field(hint = "Name", id = "name", text = name, box = Box(40, 300, 1000, 420))
            field(hint = "Comment", id = "comment", text = note, box = Box(40, 1300, 1000, 1500))
            button("Fine", id = "fine", selected = fine, box = Box(40, 1600, 400, 1700))
            if (got.isEmpty()) button("Submit", id = "submit", box = Box(700, 2180, 1040, 2300)) else text("Thank you", id = "thanks")
        }

        override fun write(text: String) {
            note = text
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            if (name == "Fine") fine = !fine
            if (name == "Submit") got += "$note $fine"
        }
    }

    @Test
    fun `a form that fills in his name is sent without him`() {
        val task = show(Form()) {
            typeIn("comment", "All good")
            tap("Fine")
            tap("Submit")
        }
        assertThat(run(task, Form()).got).containsExactly("All good true")
    }

    // ---- A messages app with stickers in a grid, a bar for chosen messages, and a sheet ----------------------------------

    /**
     * @param sheet the stickers come in a window of their own, over the chat
     * @param named the stickers are rows of a grid, as with RecyclerView
     */
    private class Messenger(
        var open: String?,
        val sheet: Boolean = false,
        val slips: Map<String, String> = emptyMap(),
        var order: List<String> = listOf("Anna", "Boris", "Carl", "Dora"),
        val drafts: MutableMap<String, String> = HashMap(),
    ) : App() {
        private var panel = false
        private var chosen = false
        private var forward = false
        private val slid = HashSet<String>()

        override fun page(now: Long): Screen {
            if (forward) {
                return screen("com.chat", title = "Chat") {
                    text("Forward to", id = "forward_title")
                    list(id = "forward_list", box = Box(0, 320, 1080, 2300)) { for (p in order) row(id = "forward_row") { text(p, id = "forward_name") } }
                }
            }
            val name = open ?: return screen("com.chat", title = "Chat") {
                text("Chats", id = "toolbar_title")
                icon("Search", id = "search")
                list(id = "chat_list", box = Box(0, 320, 1080, 2300)) {
                    for (p in order) {
                        row(id = "chat_row") {
                            text(p, id = "chat_name")
                            text("Hi there", id = "last_message")
                        }
                    }
                }
            }
            return screen("com.chat", title = "Chat") {
                if (chosen) {
                    icon("Navigate up", id = "back", box = Box(20, 90, 140, 210))
                    text("1", id = "count", box = Box(180, 100, 260, 200))
                    icon("Star", id = "star", box = Box(600, 90, 720, 210))
                    icon("Forward", id = "forward", box = Box(740, 90, 860, 210))
                } else {
                    icon("Navigate up", id = "back", box = Box(20, 90, 140, 210))
                    text(name, id = "contact_name", box = Box(180, 90, 700, 160))
                    text("online", id = "status", box = Box(180, 165, 700, 215))
                }
                list(id = "messages", box = Box(0, 320, 1080, 1600)) {
                    row(id = "bubble", clickable = true, longClickable = true) { text("Good night", id = "body") }
                    for (m in got.filter { it.startsWith(name) }) row(id = "bubble", clickable = false) { text(m.substringAfter(": "), id = "body") }
                }
                icon("Stickers", id = "stickers", box = Box(130, 2180, 250, 2300))
                field(hint = "Message", id = "entry", text = drafts[name], box = Box(260, 2180, 900, 2300))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
                if (panel && sheet) {
                    window(title = "Stickers", box = Box(0, 1500, 1080, 2300)) { grid() }
                } else if (panel) {
                    grid()
                }
            }
        }

        private fun ScreenBuilder.grid() = list(id = "sticker_grid", role = Role.GRID, box = Box(0, 1650, 1080, 2150)) {
            for (c in listOf("Happy cat", "Sad dog")) row(id = "sticker") { image(c) }
        }

        private fun ScreenBuilder.image(c: String) = text(c, id = "sticker_name")

        override fun write(text: String) {
            open?.let { drafts[it] = text }
        }

        override fun back() {
            when {
                forward -> forward = false
                chosen -> chosen = false
                panel -> panel = false
                open != null -> open = null
                else -> isFront = false
            }
        }

        override fun atStart() {
            open = null
            panel = false
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            val chat = open
            when {
                forward -> {
                    got += "$row: forwarded"
                    forward = false
                    chosen = false
                }

                chat == null -> if (row != null) open = slips[row]?.takeIf { slid.add(row) } ?: row

                name == "Stickers" -> panel = true

                name == "Happy cat" || name == "Sad dog" || row == "Happy cat" || row == "Sad dog" -> {
                    got += "$chat: ${row ?: name}"
                    panel = false
                }

                hold -> chosen = true

                name == "Forward" -> forward = true

                name == "Star" -> {
                    got += "$chat: star"
                    chosen = false
                }

                name == "Send" -> drafts.remove(chat)?.let { got += "$chat: $it" }

                name == "Navigate up" -> back()
            }
        }
    }

    private fun Hand.sticker(to: String?) {
        if (to != null) tap(to)
        tap("Stickers")
        tap("Happy cat")
    }

    @Test
    fun `three friends get a sticker, and nobody else when one slips`() {
        for (sheet in listOf(false, true)) {
            val task = show(Messenger(null, sheet)) {
                sticker("Anna")
                back()
                sticker("Boris")
                back()
                sticker("Carl")
            }
            assertWithMessage("members, sheet $sheet").that(task.groups.flatMap { g -> g.members.map { it.name } }).containsExactly("Anna", "Boris", "Carl")
            assertThat(run(task, Messenger(null, sheet)).got).containsExactly("Anna: Happy cat", "Boris: Happy cat", "Carl: Happy cat")
            assertWithMessage("Boris slips").that(run(task, Messenger(null, sheet, slips = mapOf("Boris" to "Dora"))).got.filter { it.startsWith("Dora") }).isEmpty()
        }
    }

    @Test
    fun `one friend gets one sticker`() {
        for (sheet in listOf(false, true)) {
            val task = show(Messenger(null, sheet)) { sticker("Anna") }
            assertWithMessage("sheet $sheet").that(run(task, Messenger(null, sheet)).got).containsExactly("Anna: Happy cat")
        }
    }

    @Test
    fun `one friend gets a sticker and then a text`() {
        for (sheet in listOf(false, true)) {
            val task = show(Messenger(null, sheet)) {
                sticker("Anna")
                type("Sleep well")
                tap("Send")
            }
            assertWithMessage("sheet $sheet").that(run(task, Messenger(null, sheet)).got).containsExactly("Anna: Happy cat", "Anna: Sleep well")
        }
    }

    @Test
    fun `whoever is first gets the sticker only once`() {
        val shown = show(Messenger(null)) {
            sticker("Anna")
            type("Sleep well")
            tap("Send")
        }
        val task = shown.copy(
            steps = shown.steps.map {
                when {
                    it.kind == StepKind.PICK_IN_LIST && it.mark?.row?.name == "Anna" -> it.copy(values = it.values.copy(byPosition = true))
                    it.person != null -> it.copy(person = Step.THE_ROW)
                    else -> it
                }
            },
        )
        assertThat(run(task, Messenger(null, order = listOf("Carl", "Anna", "Boris"))).got).containsExactly("Carl: Happy cat", "Carl: Sleep well")
    }

    /** The app was still in Anna's chat when the show began, and then two more friends followed. */
    @Test
    fun `three friends get their message when the first chat was left open`() {
        val task = show(Messenger("Anna")) {
            type("Good night")
            tap("Send")
            back()
            tap("Boris")
            type("Good night")
            tap("Send")
            back()
            tap("Carl")
            type("Good night")
            tap("Send")
        }
        assertThat(run(task, Messenger("Anna")).got).containsExactly("Anna: Good night", "Boris: Good night", "Carl: Good night")
    }

    /** Whoever holds a message gets a bar with "1" where the name was. */
    @Test
    fun `a message gets its star though the bar has no name`() {
        val task = show(Messenger(null)) {
            tap("Anna")
            tap("Good night", hold = true)
            tap("Star")
        }
        assertThat(run(task, Messenger(null)).got).containsExactly("Anna: star")
    }

    /** Many buttons say that they can be held, and nothing comes of it when they are only told to. */
    @Test
    fun `what was held is held by a finger again, and told to only if no finger can reach it`() {
        val task = show(Messenger(null)) {
            tap("Anna")
            tap("Good night", hold = true)
            tap("Star")
        }
        for (reaches in listOf(true, false)) {
            val held = ArrayList<Boolean>()
            val app = Messenger(null)
            val phone = FakePhone(app).apply {
                outcome = { a ->
                    val isHeld = a is Action.Press && a.hold
                    if (isHeld) held += (a as Action.Press).byFinger
                    Outcome.REFUSED.takeIf { isHeld && !reaches && held.last() }
                }
            }
            assertThat(phone.run(task)).isInstanceOf(RunResult.Done::class.java)
            assertThat(held).isEqualTo(if (reaches) listOf(true) else listOf(true, false))
            assertThat(app.got).containsExactly("Anna: star")
        }
    }

    @Test
    fun `a message is forwarded though the bar has no name`() {
        val task = show(Messenger(null)) {
            tap("Anna")
            tap("Good night", hold = true)
            tap("Forward")
            tap("Carl")
        }
        assertThat(run(task, Messenger(null)).got).containsExactly("Carl: forwarded")
    }

    /** The user picks the person himself, and in that chat a text of his was waiting. */
    @Test
    fun `his draft stays when he picks the chat himself`() {
        val shown = show(Messenger(null)) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        val task = shown.copy(
            steps = shown.steps.map {
                if (it.kind == StepKind.PICK_IN_LIST) it.copy(doer = Doer.USER, values = it.values.copy(yourTurn = YourTurnReason.CHOSEN)) else it
            },
        )
        val app = Messenger(null, drafts = hashMapOf("Anna" to "I am not sure if we should"))
        run(task, app) { onTurn = { t, phone -> if (t.step.kind == StepKind.PICK_IN_LIST) listOf(phone.user("Anna")) else listOf(RunEvent.Stop(phone.now)) } }
        assertThat(app.log.filter { it.startsWith("write") }).isEmpty()
        assertThat(app.got).isEmpty()
    }

    // ---- A new message with somebody still in "To" -----------------------------------------------------------------------

    /** Mail and SMS apps come back on the page that was left. Whoever was chosen is a little chip, and the field beside it is empty. */
    private class Mail(var writing: Boolean, first: List<String> = emptyList()) : App() {
        private val to = first.toMutableList()
        private var typedTo: String? = null
        private var text: String? = null
        private var isDone = false
        private var field = ""

        override fun page(now: Long) = if (!writing) {
            screen("com.chat", title = "Mail") {
                text("Inbox", id = "toolbar_title")
                list(id = "mails", box = Box(0, 320, 1080, 1900)) { for (p in listOf("News", "Shop", "Bank card")) row(id = "mail") { text(p, id = "sender") } }
                if (isDone) text("Sent", id = "snack", box = Box(40, 1950, 700, 2020))
                button("Compose", id = "compose", box = Box(700, 2100, 1040, 2250))
            }
        } else {
            screen("com.chat", title = "Mail") {
                icon("Navigate up", id = "back", box = Box(20, 90, 140, 210))
                text("New message", id = "title", box = Box(180, 90, 700, 160))
                text("To", id = "to_label", box = Box(20, 260, 100, 330))
                to.forEachIndexed { i, p -> button(p, id = "chip", box = Box(120 + i * 200, 260, 310 + i * 200, 330)) }
                field(hint = "Add people", id = "to", text = typedTo, box = Box(120 + to.size * 200, 250, 1060, 340))
                if (typedTo != null) {
                    list(id = "suggestions", box = Box(0, 350, 1080, 800)) { for (p in listOf("Anna", "Annabel")) row(id = "suggestion") { text(p, id = "suggested") } }
                }
                field(hint = "Message", id = "body", text = text, box = Box(40, 900, 1040, 1500))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(900, 90, 1040, 210))
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Write) field = on.nodes[checkNotNull(node)].viewId.orEmpty()
            super.act(a, on, node, now)
        }

        override fun write(text: String) {
            if (field.endsWith("to")) typedTo = text else this.text = text
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            when {
                name == "Compose" -> writing = true

                row == "Anna" || row == "Annabel" -> {
                    to += row
                    typedTo = null
                }

                name == "Send" -> {
                    got += "$to: $text"
                    to.clear()
                    text = null
                    writing = false
                    isDone = true
                }
            }
        }

        override fun back() {
            if (writing) writing = false else isFront = false
        }

        override fun atStart() {
            writing = false
        }
    }

    private fun Hand.typeIn(id: String, text: String) {
        val field = tap("field") { l, i -> l.screen.nodes[i].viewId?.endsWith(id) == true && l.screen.nodes[i].editable }
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, "com.chat", field, text)
        now += 400
        app.act(Action.Write(field, text), app.screen(now), field, now)
        see()
    }

    @Test
    fun `nothing is sent when somebody else is still in To`() {
        val task = show(Mail(false)) {
            tap("Compose")
            typeIn("to", "Ann")
            tap("Anna")
            typeIn("body", "I am sick today")
            tap("Send")
        }
        assertWithMessage("control").that(run(task, Mail(false)).got).containsExactly("[Anna]: I am sick today")
        assertWithMessage("page left open").that(run(task, Mail(true, listOf("Boris"))).got.filter { "Boris" in it }).isEmpty()
        assertWithMessage("came back with Compose").that(run(task, Mail(false, listOf("Boris"))).got.filter { "Boris" in it }).isEmpty()
    }

    @Test
    fun `two people get a mail each, and nobody asks who is in To`() {
        val task = show(Mail(false)) {
            for ((letters, name) in listOf("Ann" to "Anna", "Annab" to "Annabel")) {
                tap("Compose")
                typeIn("to", letters)
                tap(name)
                typeIn("body", "I am sick today")
                tap("Send")
            }
        }
        assertThat(run(task, Mail(false)).got).containsExactly("[Anna]: I am sick today", "[Annabel]: I am sick today").inOrder()
    }

    @Test
    fun `everybody in To is seen, also on two lines and as a number`() {
        fun chips(build: ScreenBuilder.() -> Unit) = Persons.chips(Look(screen("com.chat", build = build)))
        val two = chips {
            button("Boris", id = "chip", box = Box(120, 260, 500, 330))
            button("+1 555 010 9999", id = "chip", box = Box(120, 340, 700, 410))
            field(hint = "Add people", id = "to", box = Box(120, 420, 1060, 510))
        }
        assertThat(two).containsExactly("Boris", "+1 555 010 9999")
        // In a chat other answers are offered every day.
        val chat = chips {
            text("Anna", id = "contact_name", box = Box(180, 90, 700, 160))
            button("See you soon", id = "suggestion", box = Box(120, 2090, 500, 2170))
            field(hint = "Message", id = "entry", box = Box(260, 2180, 900, 2300))
            button("Voice", id = "voice", box = Box(920, 2180, 1040, 2300))
        }
        assertThat(chat).isEmpty()
    }

    // ---- A camera opened from the row of a friend ------------------------------------------------------------------------

    /** Streaks: the little camera in the row of a friend opens the camera for this friend, and the page doesn't say for whom. */
    private class Streaks(var camera: String?, val says: Boolean = false) : App() {
        private var taken = false
        override fun page(now: Long) = camera?.let { c ->
            screen("com.chat", title = "Snap") {
                icon("Flash", id = "flash", box = Box(900, 90, 1040, 210))
                icon("Turn the camera", id = "turn", box = Box(900, 230, 1040, 350))
                icon("Music", id = "music", box = Box(900, 370, 1040, 490))
                if (says) text(c, id = "whom", box = Box(180, 90, 700, 160))
                if (!taken) button(id = "shutter", description = "Take a photo", role = Role.IMAGE, box = Box(440, 1900, 640, 2100))
                if (taken) button("Send", id = "send", box = Box(700, 2100, 1040, 2250))
            }
        } ?: screen("com.chat", title = "Snap") {
            text("Chat", id = "toolbar_title")
            list(id = "friends", box = Box(0, 320, 1080, 2300)) {
                for (p in listOf("Anna", "Boris", "Carl")) {
                    row(id = "friend") {
                        text(p, id = "friend_name")
                        icon("Camera", id = "camera")
                    }
                }
            }
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            when (name) {
                "Camera" -> camera = row

                "Take a photo" -> taken = true

                "Send" -> {
                    got += camera.orEmpty()
                    camera = null
                    taken = false
                }
            }
        }

        override fun back() {
            if (camera == null) isFront = false else camera = null
        }

        override fun atStart() {
            camera = null
        }
    }

    @Test
    fun `a photo never goes to the friend the camera was left open for`() {
        for (says in listOf(true, false)) {
            val task = show(Streaks(null, says)) {
                tap("Camera") { l, i -> l.face(i).name == "Camera" && l.rowOf(i)?.second?.let(l::rowName)?.let { l.screen.nodes[it].text } == "Anna" }
                tap("Take a photo")
                tap("Send")
            }
            assertWithMessage("control, says $says").that(run(task, Streaks(null, says)).got).containsExactly("Anna")
            assertWithMessage("left open, says $says").that(run(task, Streaks("Boris", says)).got.filter { it != "Anna" }).isEmpty()
        }
    }

    // ---- Two accounts, archived chats ---------------------------------------------------------------------------------------

    /** Mail: the picture at the top says who is signed in. */
    private class Accounts(val me: String) : App() {
        private var open: String? = null
        private var draft: String? = null
        override fun page(now: Long) = open?.let { c ->
            screen("com.chat", title = "Chat") {
                text(c, id = "contact_name", box = Box(180, 90, 700, 160))
                field(hint = "Message", id = "entry", text = draft, box = Box(40, 2180, 900, 2300))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            }
        } ?: screen("com.chat", title = "Chat") {
            text("Chats", id = "toolbar_title", box = Box(60, 90, 500, 160))
            icon("Signed in as $me", id = "account", box = Box(920, 90, 1040, 210))
            list(id = "chat_list", box = Box(0, 420, 1080, 2300)) { for (p in listOf("Anna", "Boris")) row(id = "chat_row") { text(p, id = "chat_name") } }
        }

        override fun write(text: String) {
            draft = text
        }

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            if (open == null) {
                open = row
            } else if (name == "Send") {
                got += "$me to $open: $draft"
                draft = null
            }
        }
    }

    @Test
    fun `nothing goes out from another account without a question`() {
        val task = show(Accounts("adam@home.com")) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        assertThat(run(task, Accounts("adam@home.com")).got).hasSize(1)
        assertThat(run(task, Accounts("office@work.com")).got).isEmpty()
    }

    /** He uses the other account from now on. */
    @Test
    fun `another account is asked about once`() {
        val task = show(Accounts("adam@home.com")) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        assertThat(days(task, List(3) { Accounts("office@work.com") }, "Anna")).containsExactly(1, 0, 0).inOrder()
    }

    // ---- Days, greetings and names -----------------------------------------------------------------------------------------

    /** Days, numbers and greetings don't count as a name. */
    @Test
    fun `days and greetings are no name of a page`() {
        for (t in listOf("Good morning", "good morning", "Monday", "monday", "Доброе утро", "доброе утро")) {
            val s = screen("com.chat", title = "App") {
                text(t, id = "title", box = Box(60, 120, 1000, 200))
                button("Play", id = "main", box = Box(60, 1200, 1000, 1320))
            }
            assertWithMessage(t).that(Persons.heading(Look(s))).isNull()
        }
    }

    @Test
    fun `what was shown in the morning runs in the evening`() {
        val task = show(Page("Good morning")) { tap("Play") }
        assertThat(run(task, Page("Good morning")).got).containsExactly("Play")
        assertThat(run(task, Page("Good evening")).got).containsExactly("Play")
    }

    /** Small letters, so that the bug with "Sunday" doesn't hide this one: the day counts as a person. */
    @Test
    fun `a day is never taken for a person`() {
        val task = show(Page("sunday", field = true, button = "Happy")) { tap("Happy") }
        assertThat(run(task, Page("monday", field = true, button = "Happy")).got).containsExactly("Happy")
    }

    @Test
    fun `six friends are never asked about again`() {
        val all = listOf("Anna", "Boris", "Carl", "Dora", "Emil", "Finn")
        var task = show(Messenger("Anna", order = all)) {
            all.forEachIndexed { i, p ->
                if (i > 0) {
                    back()
                    tap(p)
                }
                type("Good night")
                tap("Send")
            }
        }
        for (day in 1..6) {
            val app = Messenger("Anna", order = all)
            var asked = 0
            val p = FakePhone(app).apply {
                onAsk = { q, phone ->
                    asked++
                    val step = (q as? Question.Show)?.step
                    if (step?.kind == StepKind.TYPE) {
                        val s = app.screen(phone.now)
                        listOf(RunEvent.UserPressed(Look(s), s.nodes.indexOfFirst { it.editable }, phone.now))
                    } else if (step?.once == true) {
                        listOf(phone.user("Send"))
                    } else {
                        listOf(RunEvent.Stop(phone.now))
                    }
                }
            }
            val r = p.run(task)
            task = p.saved ?: task
            if (day == 6) assertWithMessage("day 6").that(asked).isEqualTo(0)
        }
    }

    /** WhatsApp keeps "Archived" above the first chat, in the same list. It leads to another list. */
    private class Archive(val hasArchive: Boolean, val order: List<String>) : App() {
        private var open: String? = null
        private var draft: String? = null
        override fun page(now: Long) = when (val c = open) {
            null -> screen("com.chat", title = "Chat") {
                text("Chats", id = "toolbar_title")
                icon("Search", id = "search")
                list(id = "chat_list", box = Box(0, 320, 1080, 2300)) {
                    if (hasArchive) {
                        row(id = "archived_row") {
                            icon(id = "archived_icon", clickable = false)
                            text("Archived", id = "archived_label")
                            text("3", id = "archived_count")
                        }
                    }
                    for (p in order) {
                        row(id = "chat_row") {
                            icon(id = "photo", clickable = false)
                            text(p, id = "chat_name")
                            text("Hi there", id = "last_message")
                        }
                    }
                }
            }

            "Archived" -> screen("com.chat", title = "Chat") {
                text("Archived", id = "toolbar_title")
                list(id = "chat_list", box = Box(0, 320, 1080, 2300)) { for (p in listOf("Old boss", "Shop")) row(id = "chat_row") { text(p, id = "chat_name") } }
            }

            else -> screen("com.chat", title = "Chat") {
                text(c, id = "contact_name", box = Box(180, 90, 700, 160))
                field(hint = "Message", id = "entry", text = draft, box = Box(40, 2180, 900, 2300))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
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
                draft?.let { got += "$open: $it" }
                draft = null
            }
        }
    }

    @Test
    fun `the first chat is opened, and not Archived above it`() {
        val shown = show(Archive(true, listOf("Anna", "Boris", "Carl"))) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        // As Edits.row does it.
        val task = shown.copy(
            steps = shown.steps.map {
                when {
                    it.kind == StepKind.PICK_IN_LIST -> it.copy(values = it.values.copy(byPosition = true), mark = it.mark?.copy(row = it.mark?.row?.copy(position = 0)))
                    it.person != null -> it.copy(person = Step.THE_ROW)
                    else -> it
                }
            },
        )
        assertThat(run(task, Archive(true, listOf("Carl", "Boris"))).got).containsExactly("Carl: Good night")
    }

    /** A sticker goes out, and then something in the chat isn't as expected. */
    @Test
    fun `a sticker goes out once though the next page has no name`() {
        val task = show(Messenger(null)) {
            tap("Anna")
            tap("Stickers")
            tap("Happy cat")
            tap("Good night", hold = true)
            tap("Star")
        }
        assertThat(run(task, Messenger(null)).got.count { it == "Anna: Happy cat" }).isEqualTo(1)
    }

    /** WhatsApp: the photo of the day is his own choice, and what stands in the chat goes along as its caption. */
    private class PhotoChat(var draft: String?) : App() {
        private var page = 0
        override fun page(now: Long) = when (page) {
            0 -> screen("com.chat", title = "Chat") {
                text("Chats", id = "toolbar_title")
                list(id = "chat_list", box = Box(0, 320, 1080, 2300)) { for (p in listOf("Anna", "Boris")) row(id = "chat_row") { text(p, id = "chat_name") } }
            }

            1 -> screen("com.chat", title = "Chat") {
                text("Anna", id = "contact_name", box = Box(180, 90, 700, 160))
                icon("Attach", id = "attach", box = Box(0, 2180, 120, 2300))
                field(hint = "Message", id = "entry", text = draft, box = Box(260, 2180, 900, 2300))
            }

            2 -> screen("com.chat", title = "Chat") {
                text("Gallery", id = "gallery_title")
                icon("Selfie", id = "thumb", box = Box(0, 300, 350, 650))
                icon("Garden", id = "thumb", box = Box(360, 300, 710, 650))
            }

            else -> screen("com.chat", title = "Chat") {
                icon("Crop", id = "crop", box = Box(900, 90, 1040, 210))
                image()
                field(hint = "Add a caption", id = "caption", text = draft, box = Box(40, 2180, 900, 2300))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            }
        }

        private fun ScreenBuilder.image() = text("Anna", id = "whom", box = Box(40, 2060, 400, 2140))

        override fun press(name: String, row: String?, hold: Boolean, now: Long) {
            when (name) {
                "Attach" -> page = 2

                "Selfie", "Garden" -> page = 3

                "Send" -> {
                    got += "Anna: $name photo ${draft.orEmpty()}".trim()
                    draft = null
                    page = 1
                }

                else -> if (page == 0) page = 1
            }
        }
    }

    @Test
    fun `a photo he picked himself goes out, and his half-written text doesn't`() {
        val shown = show(PhotoChat(null)) {
            tap("Anna")
            tap("Attach")
            tap("Selfie")
            tap("Send")
        }
        val task = shown.copy(
            steps = shown.steps.map {
                if (it.mark?.description == "Selfie") it.copy(doer = Doer.USER, values = it.values.copy(yourTurn = YourTurnReason.CHOSEN)) else it
            },
        )
        fun pick(app: PhotoChat) = run(task, app) { onTurn = { t, phone -> if (t.step.mark?.description == "Selfie") listOf(phone.user("Selfie")) else listOf(RunEvent.Stop(phone.now)) } }
        assertThat(pick(PhotoChat(null)).got).hasSize(1)
        assertWithMessage("half-written").that(pick(PhotoChat("I am not sure if we should")).got).isEmpty()
    }

    @Test
    fun `nothing is sent when the app brings back somebody in To`() {
        val task = show(Mail(false)) {
            tap("Compose")
            typeIn("to", "Ann")
            tap("Anna")
            typeIn("body", "I am sick today")
            tap("Send")
        }
        assertThat(run(task, Mail(false, listOf("Boris"))).got.filter { "Boris" in it }).isEmpty()
    }

    /** A notification with two lines slides in over the bar of the app. It is lower than what counts as a question of the system. */
    @Test
    fun `a button under a small notification is covered`() {
        val s = screen("com.chat", title = "Chat") {
            text("New message", id = "title", box = Box(180, 90, 700, 160))
            button(id = "send", description = "Send", role = Role.IMAGE, box = Box(900, 90, 1040, 210))
            text("Hello", id = "body", box = Box(40, 900, 1040, 1500))
            window(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 60, 1060, 350))
        }
        val send = s.nodes.indexOfFirst { it.description == "Send" }
        assertThat(Look(s).coveredBy(send)).isNotNull()
    }

    /** He only presses a sticker himself. What stood in the field then goes out with "Send". */
    @Test
    fun `his draft stays when his turn was only a sticker`() {
        for (turn in listOf(false, true)) {
            val shown = show(Messenger(null)) {
                tap("Anna")
                tap("Stickers")
                tap("Happy cat")
                type("Good night")
                tap("Send")
            }
            val task = shown.copy(
                steps = shown.steps.map {
                    if (turn && it.mark?.row?.name == "Happy cat") it.copy(doer = Doer.USER, values = it.values.copy(yourTurn = YourTurnReason.CHOSEN)) else it
                },
            )
            val app = Messenger(null, drafts = hashMapOf("Anna" to "I am not sure if we should"))
            run(task, app) { onTurn = { t, phone -> if (t.step.mark?.row?.name == "Happy cat") listOf(phone.user("Happy cat")) else listOf(RunEvent.Stop(phone.now)) } }
            assertWithMessage("turn $turn").that(app.log.filter { it.startsWith("write") }).isEmpty()
        }
    }

    // ---- A notification in the way of a finger ------------------------------------------------------------------------------

    @Test
    fun `the bars at the edges cover nothing`() {
        val s = screen("com.chat", title = "Chat") {
            button("Top", id = "top", box = Box(0, 0, 300, 60))
            button("Bottom", id = "bottom", box = Box(0, 2_300, 300, 2_400))
            window(WindowKind.SYSTEM, "com.android.systemui", null, Box(0, 0, 1080, 80))
            window(WindowKind.SYSTEM, "com.android.systemui", null, Box(0, 2_270, 1080, 2_400))
        }
        val look = Look(s)
        assertThat(s.nodes.indices.mapNotNull(look::coveredBy)).isEmpty()
    }

    /** A game: only a place is known, and there lies a notification for four seconds. */
    private class Game(val noticeUntil: Long) : World() {
        var open = false
        val at = ArrayList<Long>()

        override fun screen(now: Long): Screen = if (!open) {
            screen("com.home") { icon("Game") }
        } else {
            screen("com.game") {
                node(Node(role = Role.GROUP, box = Box(0, 0, 1080, 2400)))
                if (now < noticeUntil) window(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 60, 1060, 350))
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) open = true
            if (a is Action.PressPlace) at += now
        }
    }

    @Test
    fun `a finger waits until the notification is gone`() {
        fun step(id: String, kind: StepKind, values: StepValues) = Step(id, kind, values = values)
        val task = Task(
            "t",
            "Game",
            listOf(
                step("s1", StepKind.OPEN_APP, StepValues(appPackage = "com.game")),
                step("s2", StepKind.PRESS_PLACE, StepValues(x = 0.5f, y = 0.1f, appPackage = "com.game")),
            ),
        )
        for (until in listOf(0L, 6_000L)) {
            val game = Game(until)
            val p = FakePhone(game).apply { onAsk = { _, phone -> listOf(RunEvent.Answered(true, phone.now)) } }
            p.run(task)
            assertThat(game.at).hasSize(1)
            assertThat(game.at.single()).isAtLeast(until)
            assertThat(p.questions.filterIsInstance<Question.Show>()).isEmpty()
        }
    }

    // ---- Android draws its bars anew ----------------------------------------------------------------------------------------

    /** The phone got dark: for some seconds something of Android lies over everything, and there is nothing on it, or a question. */
    private class Redrawn(val until: Long, val says: String?) : World() {
        var open = false
        val got = ArrayList<Long>()

        override fun screen(now: Long): Screen = when {
            now < until -> screen("com.android.systemui") {
                window(WindowKind.SYSTEM, "com.android.systemui", null, Box(0, 0, 1080, 2400)) { says?.let { text(it) } }
            }

            !open -> screen("com.home") { icon("Notes") }

            else -> screen("com.notes", title = "Notes") { button("New", id = "new", box = Box(100, 400, 500, 520)) }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) open = true
            if (a is Action.Press) got += now
        }
    }

    @Test
    fun `an empty page of Android is no question, and goes away by itself`() {
        val page = Redrawn(0, null).apply { open = true }.screen(0)
        val task = Task(
            "t",
            "Notes",
            listOf(
                Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.notes")),
                Step("s2", StepKind.PRESS, Marks(WordHash("day")).of(page, "New")),
            ),
            salt = "day",
        )
        fun ends(w: Redrawn) = FakePhone(w).apply {
            onAsk = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
            onTurn = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
        }.run(task)
        val late = Redrawn(5_000, null)
        ends(late)
        assertThat(late.got).hasSize(1)
        assertThat(late.got.single()).isAtLeast(5_000L)
        // A question of Android is his at once, and an empty page that stays is his after a while.
        for (w in listOf(Redrawn(60_000, "The app isn't responding"), Redrawn(60_000, null))) {
            ends(w)
            assertThat(w.got).isEmpty()
        }
    }
}
