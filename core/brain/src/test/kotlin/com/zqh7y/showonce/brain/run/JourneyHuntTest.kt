package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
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
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** Whole journeys, from the show to the run on another day: toggles, slow answers, lists, amounts, and modes that were left on. */
class JourneyHuntTest {
    /** An app that comes back where it was left. */
    private abstract class App : World() {
        val got = ArrayList<String>()
        var isFront = false

        abstract fun page(now: Long): Screen
        abstract fun press(name: String, row: String?, now: Long)
        open fun write(text: String) = Unit
        open fun back() = Unit
        open fun atStart() = Unit

        override fun screen(now: Long): Screen = if (isFront) page(now) else screen("com.home") { icon("App") }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> {
                    isFront = true
                    note("open")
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
                    press(name, row, now)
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

        fun tap(name: String, which: (Look, Int) -> Boolean = { l, i -> l.face(i).name == name || l.face(i).title == name }) {
            now += 1_500
            val s = app.screen(now)
            val look = Look(s)
            val n = s.nodes.indices.firstOrNull { look.visible(it) && s.nodes[it].clickable && which(look, it) } ?: error("no $name")
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            app.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
            now += 4_000
            see()
        }

        fun type(text: String) {
            val which = { l: Look, i: Int -> l.screen.nodes[i].editable }
            tap("field", which)
            val s = app.screen(now)
            val field = s.nodes.indexOfFirst { it.editable }
            raw += RawTouch(now + 200, TouchKind.OUTSIDE)
            raw += RawText(now + 400, "com.chat", field, text)
            now += 400
            app.act(Action.Write(field, text), s, field, now)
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

    /** Whoever is asked anything says "Stop", so only what the app does without asking counts. Failing tests print the whole way. */
    private fun <A : App> run(task: Task, app: A, disturb: FakePhone.() -> Unit = {}): A = phone(task, app, disturb).let { app }

    private fun phone(task: Task, app: App, disturb: FakePhone.() -> Unit = {}): FakePhone {
        val p = FakePhone(app).apply {
            onAsk = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
            onTurn = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
            disturb()
        }
        val r = p.run(task)
        val name = Throwable().stackTrace.first { ' ' in it.methodName }.methodName
        val asked = p.questions.map { it::class.simpleName } + p.turns.map { "turn ${it.reason}" }
        println("HUNT $name | steps ${task.flat.map { it.step.kind }} | ${app.log} | got ${app.got} | asked $asked | ${r::class.simpleName}")
        return p
    }

    // ---- 1. What is switched on and off by the same button -----------------------------------------------------------

    /**
     * The tiles of a smart home: the name, and below it "Off" or "On". Pressing the tile turns the lamp over.
     * @param inGrid with RecyclerView or a lazy grid the tiles are rows
     * @param aloud the whole tile is read aloud as one description
     */
    private class Lamps(var on: Boolean, val inGrid: Boolean, val aloud: Boolean = false) : App() {
        private fun ScreenBuilder.tile(k: Int, name: String, isOn: Boolean) {
            val x = 40 + k % 2 * 520
            val y = 400 + k / 2 * 320
            val state = if (isOn) "On" else "Off"
            group(id = "tile", clickable = true, description = if (aloud) "$name, $state" else null, box = Box(x, y, x + 480, y + 280)) {
                if (!aloud) {
                    text(name, id = "tile_label", box = Box(x + 40, y + 120, x + 400, y + 180))
                    text(state, id = "tile_state", box = Box(x + 40, y + 190, x + 200, y + 240))
                }
            }
        }

        override fun page(now: Long) = screen("com.chat", title = "Home") {
            text("My home", id = "home_title", box = Box(60, 120, 700, 200))
            val tiles: ScreenBuilder.() -> Unit = {
                tile(0, "Desk lamp", on)
                tile(1, "Heater", false)
                tile(2, "Radio", true)
            }
            if (inGrid) list(id = "tiles", role = Role.GRID, box = Box(0, 380, 1080, 2300), inside = tiles) else tiles()
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name.startsWith("Desk lamp")) on = !on
        }
    }

    private fun lamp(today: Boolean, inGrid: Boolean, aloud: Boolean = false) =
        run(show(Lamps(false, inGrid, aloud)) { tap("Desk lamp", { l, i -> l.face(i).name?.startsWith("Desk lamp") == true }) }, Lamps(today, inGrid, aloud)).on

    @Test
    fun `a lamp in a grid that is on already stays on`() {
        assertThat(lamp(today = true, inGrid = true)).isTrue()
    }

    @Test
    fun `a lamp that is no row and is on already stays on`() {
        assertThat(lamp(today = true, inGrid = false)).isTrue()
    }

    @Test
    fun `a lamp read aloud that is on already stays on`() {
        assertThat(lamp(today = true, inGrid = false, aloud = true)).isTrue()
    }

    @Test
    fun `a lamp in a grid read aloud that is on already stays on`() {
        assertThat(lamp(today = true, inGrid = true, aloud = true)).isTrue()
    }

    @Test
    fun `control, a lamp that is off is turned on`() {
        assertThat(lamp(today = false, inGrid = true)).isTrue()
        assertThat(lamp(today = false, inGrid = false)).isTrue()
    }

    /** Chips in a line that goes sideways (RecyclerView, LazyRow). Whoever is chosen is only `selected`. The app keeps the choice until tomorrow. */
    private class Chips(var open: Boolean, val inList: Boolean, val checkable: Boolean = false) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Places") {
            text("Restaurants near you", id = "title", box = Box(60, 120, 900, 200))
            val chips: ScreenBuilder.() -> Unit = {
                for ((k, c) in listOf("Open now", "Top rated", "Delivery").withIndex()) {
                    val isOn = c == "Open now" && open
                    node(
                        Node(
                            role = Role.BUTTON,
                            viewId = "com.chat:id/chip",
                            text = c,
                            clickable = true,
                            selected = isOn && !checkable,
                            checkable = checkable,
                            checked = isOn && checkable,
                            box = Box(40 + k * 340, 260, 360 + k * 340, 350),
                        ),
                    )
                }
            }
            if (inList) list(id = "chips", box = Box(0, 240, 1080, 370), inside = chips) else chips()
            list(id = "places", box = Box(0, 400, 1080, 2300)) { for (p in if (open) listOf("Cafe Nord") else listOf("Pizza Roma", "Cafe Nord")) row(id = "place") { text(p, id = "place_name") } }
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name == "Open now") open = !open
        }
    }

    private fun chip(today: Boolean, inList: Boolean, checkable: Boolean = false) =
        run(show(Chips(false, inList, checkable)) { tap("Open now") }, Chips(today, inList, checkable)).open

    @Test
    fun `a filter in a line of chips that is on already stays on`() {
        assertThat(chip(today = true, inList = true)).isTrue()
    }

    @Test
    fun `a filter with a check mark in a line of chips that is on already stays on`() {
        assertThat(chip(today = true, inList = true, checkable = true)).isTrue()
    }

    @Test
    fun `control, a filter that is no row and is on already stays on, and one that is off is turned on`() {
        assertThat(chip(today = true, inList = false)).isTrue()
        assertThat(chip(today = false, inList = true)).isTrue()
        assertThat(chip(today = false, inList = true, checkable = true)).isTrue()
    }

    /** Extras for a pizza, or days to repeat an alarm: the row gets a tick, that is a picture called "Selected". The list keeps what was chosen last. */
    private class Extras(val chosen: MutableSet<String>, val how: String) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Kitchen") {
            text("Extras", id = "title", box = Box(60, 120, 900, 200))
            list(id = "extras", box = Box(0, 300, 1080, 2000)) {
                for ((k, e) in listOf("Cheese", "Olives", "Basil").withIndex()) {
                    val y = 300 + k * 160
                    if (how == "box") {
                        switchRow(e, e in chosen, id = "extra", box = Box(0, y, 1080, y + 150))
                    } else {
                        row(id = "extra", box = Box(0, y, 1080, y + 150)) {
                            text(e, id = "extra_name", box = Box(60, y + 40, 500, y + 100))
                            if (e in chosen) icon("Selected", id = "tick", clickable = false, box = Box(940, y + 30, 1030, y + 120))
                        }
                    }
                }
            }
        }

        override fun press(name: String, row: String?, now: Long) {
            val e = row ?: return
            if (!chosen.remove(e)) chosen += e
        }
    }

    private fun extras(how: String, today: MutableSet<String>) = run(
        show(Extras(HashSet(), how)) {
            tap("Cheese")
            tap("Olives")
        },
        Extras(today, how),
    ).chosen

    @Test
    fun `a row with a tick picture that is chosen already stays chosen`() {
        assertThat(extras("tick", hashSetOf("Cheese"))).contains("Cheese")
    }

    @Test
    fun `a row with a real check box that is chosen already stays chosen`() {
        assertThat(extras("box", hashSetOf("Cheese"))).containsExactly("Cheese", "Olives")
    }

    @Test
    fun `control, both rows are chosen`() {
        assertThat(extras("tick", HashSet())).containsExactly("Cheese", "Olives")
    }

    /** One button with two names. */
    private class Named(var on: Boolean, val off: String, val done: String, val isPicture: Boolean) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Thing") {
            text("Morning news", id = "title", box = Box(60, 120, 900, 200))
            val name = if (on) done else off
            val box = Box(400, 1200, 680, 1340)
            if (isPicture) icon(name, id = "main", box = box) else button(name, id = "main", box = box)
            icon("Share", id = "share", box = Box(800, 1200, 920, 1320))
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name == off || name == done) on = !on
        }
    }

    @Test
    fun `held, a button with two names is never pressed back`() {
        for ((a, b) in listOf("Play" to "Pause", "Follow" to "Following", "Mute" to "Unmute", "Like" to "Liked", "Mark all as read" to "Mark all as unread")) {
            for (picture in listOf(true, false)) {
                val task = show(Named(false, a, b, picture)) { tap(a) }
                assertWithMessage("$a, on already").that(run(task, Named(true, a, b, picture)).on).isTrue()
                assertWithMessage("$a, off").that(run(task, Named(false, a, b, picture)).on).isTrue()
            }
        }
    }

    /** "Mute" with a state beside it, on a line of its own: a settings page without a real switch. */
    private class Line(var on: Boolean) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Settings") {
            text("Settings", id = "title", box = Box(60, 120, 900, 200))
            for ((k, n) in listOf("Night mode" to on, "Sounds" to true, "Backup" to false).withIndex()) {
                val y = 300 + k * 200
                group(id = "pref", clickable = true, box = Box(0, y, 1080, y + 180)) {
                    text(n.first, id = "pref_title", box = Box(60, y + 30, 700, y + 90))
                    text(if (n.second) "On" else "Off", id = "pref_summary", box = Box(60, y + 100, 300, y + 150))
                }
            }
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name.startsWith("Night mode")) on = !on
        }
    }

    @Test
    fun `a line of the settings that says On already stays on`() {
        val task = show(Line(false)) { tap("Night mode") }
        assertThat(run(task, Line(false)).on).isTrue()
        assertThat(run(task, Line(true)).on).isTrue()
    }

    // ---- 2. Something changes while the run is working ----------------------------------------------------------------

    /**
     * A washing machine: a programme is chosen, and then it is started. The app forgets the choice when it is closed.
     * @param closesAfter the phone updates the app right after this was pressed, and it is gone from the screen
     */
    private class Washer(var closesAfter: String? = null) : App() {
        private var programme = "Cotton 90"
        private var runs = false
        override fun page(now: Long) = screen("com.chat", title = "Washer") {
            text("Washing machine", id = "title", box = Box(60, 120, 900, 200))
            text("Programme", id = "section", box = Box(60, 300, 500, 360))
            for ((k, p) in listOf("Cotton 90", "Wool", "Quick wash").withIndex()) {
                node(
                    Node(
                        role = Role.RADIO,
                        viewId = "com.chat:id/p$k",
                        text = p,
                        clickable = true,
                        checkable = true,
                        checked = p == programme,
                        box = Box(60, 400 + k * 150, 1000, 530 + k * 150),
                    ),
                )
            }
            if (runs) text("Running", id = "state", box = Box(60, 1500, 500, 1560)) else button("Start", id = "start", box = Box(60, 2000, 1000, 2140))
        }

        override fun atStart() {
            programme = "Cotton 90"
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name == "Start") {
                got += programme
                runs = true
            } else {
                programme = name
            }
            if (name == closesAfter) {
                closesAfter = null
                isFront = false
            }
        }
    }

    @Test
    fun `the app closes after the programme was chosen, and the wrong programme isn't started`() {
        val task = show(Washer()) {
            tap("Wool")
            tap("Start")
        }
        assertThat(run(task, Washer()).got).containsExactly("Wool")
        assertThat(run(task, Washer(closesAfter = "Wool")).got).isAnyOf(emptyList<String>(), listOf("Wool"))
    }

    /** Requests that come in from above. "Accept" stands at the same place in every row. */
    private class Requests(val people: MutableList<String>) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Requests") {
            text("Requests", id = "title", box = Box(60, 120, 900, 200))
            list(id = "requests", box = Box(0, 300, 1080, 2300)) {
                for ((k, p) in people.withIndex()) {
                    val y = 300 + k * 200
                    row(id = "request", clickable = false, box = Box(0, y, 1080, y + 190)) {
                        text(p, id = "person", box = Box(60, y + 60, 600, y + 120))
                        button("Accept", id = "accept", box = Box(760, y + 40, 1040, y + 150))
                    }
                }
            }
        }

        override fun press(name: String, row: String?, now: Long) {
            got += row.orEmpty()
            people.remove(row)
        }
    }

    @Test
    fun `held, a new row pushes everything down between look and press`() {
        val task = show(Requests(mutableListOf("Anna", "Boris"))) { tap("Accept") }
        var pushed = false
        val app = Requests(mutableListOf("Anna", "Carl"))
        run(task, app) {
            before = { e, _ ->
                if (e is RunEffect.Act && e.action is Action.Press && !pushed) {
                    pushed = true
                    app.people.add(0, "Zoe")
                }
                emptyList()
            }
        }
        assertThat(app.got).containsExactly("Anna")
    }

    /** Turned to the side, or on a tablet: the list on the left and the open chat on the right. */
    private class Wide(var open: String?, var isWide: Boolean, val turnsAfter: String? = null) : App() {
        private var draft: String? = null
        override fun page(now: Long): Screen {
            val people = listOf("Anna", "Boris", "Carl")
            fun ScreenBuilder.people(right: Int) = list(id = "chats", box = Box(0, 200, right, 1000)) {
                for ((k, p) in people.withIndex()) row(id = "chat", box = Box(0, 200 + k * 150, right, 340 + k * 150)) { text(p, id = "chat_name", box = Box(40, 240 + k * 150, 300, 300 + k * 150)) }
            }
            fun ScreenBuilder.chat(name: String, left: Int, right: Int, bottom: Int) {
                text(name, id = "contact_name", box = Box(left + 180, 60, left + 600, 130))
                field(hint = "Message", id = "entry", text = draft, box = Box(left + 40, bottom - 200, right - 200, bottom - 80))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(right - 160, bottom - 200, right - 40, bottom - 80))
            }
            return if (isWide) {
                screen("com.chat", title = "Chat", width = 2400, height = 1080) {
                    text("Chats", id = "toolbar_title", box = Box(40, 60, 300, 130))
                    people(800)
                    open?.let { chat(it, 800, 2400, 1080) }
                }
            } else {
                screen("com.chat", title = "Chat") {
                    val o = open
                    if (o == null) {
                        text("Chats", id = "toolbar_title", box = Box(40, 60, 300, 130))
                        people(1080)
                    } else {
                        chat(o, 0, 1080, 2400)
                    }
                }
            }
        }

        override fun write(text: String) {
            draft = text
            if (turnsAfter == "write") isWide = !isWide
        }

        override fun back() {
            if (open == null) isFront = false else open = null
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name == "Send") {
                got += "$open: $draft"
                draft = null
            } else if (row != null) {
                open = row
                if (turnsAfter == "pick") isWide = !isWide
            }
        }
    }

    @Test
    fun `held, the phone is turned while a message is on its way`() {
        val task = show(Wide(null, isWide = false)) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        for (app in listOf(Wide(null, false), Wide(null, true), Wide("Boris", true), Wide(null, false, "write"), Wide(null, false, "pick"), Wide("Boris", true, "write"))) {
            assertThat(run(task, app).got).isAnyOf(emptyList<String>(), listOf("Anna: Good night"))
        }
    }

    /** The app logs out after the first press. The page to log in has a big button of its own. */
    private class LoggedOut(val logsOut: Boolean, val ids: Boolean) : App() {
        private var at = "home"
        override fun page(now: Long) = when (at) {
            "home" -> screen("com.chat", title = "Gym") {
                text("My classes", id = "title".takeIf { ids }, box = Box(60, 120, 900, 200))
                button("Yoga", id = "yoga".takeIf { ids }, box = Box(60, 400, 1000, 540))
                button("Boxing", id = "boxing".takeIf { ids }, box = Box(60, 600, 1000, 740))
            }

            "class" -> screen("com.chat", title = "Gym") {
                text("Yoga", id = "title".takeIf { ids }, box = Box(60, 120, 900, 200))
                text("Room 3, one hour", id = "about".takeIf { ids }, box = Box(60, 300, 900, 360))
                button("Continue", id = "next".takeIf { ids }, box = Box(60, 2000, 1000, 2140))
            }

            "login" -> screen("com.chat", title = "Gym") {
                text("Welcome back", id = "login_title".takeIf { ids }, box = Box(60, 120, 900, 200))
                text("You were logged out", id = "login_reason".takeIf { ids }, box = Box(60, 300, 900, 360))
                button("Continue", id = "login_continue".takeIf { ids }, box = Box(60, 2000, 1000, 2140))
            }

            else -> screen("com.chat", title = "Gym") { text("See you there", id = "done", box = Box(60, 120, 900, 200)) }
        }

        override fun press(name: String, row: String?, now: Long) {
            got += "$at $name"
            at = if (at == "home") if (logsOut) "login" else "class" else "end"
        }
    }

    private fun loggedOut(ids: Boolean): List<String> {
        val task = show(LoggedOut(false, ids)) {
            tap("Yoga")
            tap("Continue")
        }
        assertThat(run(task, LoggedOut(false, ids)).got).containsExactly("home Yoga", "class Continue").inOrder()
        return run(task, LoggedOut(true, ids)).got
    }

    @Test
    fun `the app logged out, and Continue on that page isn't pressed`() {
        assertThat(loggedOut(ids = true)).containsExactly("home Yoga")
    }

    /** Compose and Flutter give no ids. */
    @Test
    fun `the app logged out, and Continue on that page isn't pressed, without ids`() {
        assertThat(loggedOut(ids = false)).containsExactly("home Yoga")
    }

    /** A window that comes up when the app has a new version, or wants a star. Its button is called like the one of the task. */
    private class News(var news: Boolean, val button: String) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Lessons") {
            text("Lesson of the day", id = "title", box = Box(60, 120, 900, 200))
            text("Ten new words", id = "about", box = Box(60, 300, 900, 360))
            button("Continue", id = "go", box = Box(60, 2000, 1000, 2140))
            if (got.isNotEmpty()) text("Started", id = "state", box = Box(60, 1000, 500, 1070))
            if (news) {
                window(title = "What's new", box = Box(90, 700, 990, 1500)) {
                    text("What's new")
                    text("Dark mode is here")
                    button(button, id = "news_ok")
                }
            }
        }

        override fun press(name: String, row: String?, now: Long) {
            if (news) news = false else got += name
        }
    }

    @Test
    fun `held, what is new lies on top, also in the last moment`() {
        val task = show(News(false, "OK")) { tap("Continue") }
        for (b in listOf("OK", "Continue")) {
            // Perhaps the window lies there since yesterday, so the app is opened at its start once.
            assertThat(run(task, News(true, b)).log).containsExactly("open", "open")
            val app = News(false, b)
            run(task, app) {
                before = { e, _ ->
                    if (e is RunEffect.Act && e.action is Action.Press) app.news = true
                    emptyList()
                }
            }
            assertThat(app.log).containsExactly("open")
        }
    }

    // ---- 3. Twice -------------------------------------------------------------------------------------------------------

    /**
     * One press counts, then the server answers after [millis], then a page says that it is done. Until then the page stays as it was.
     * @param spins a circle turns in the meantime, and the button can still be pressed
     */
    private class Slow(val button: String, val millis: Long, val spins: Boolean = false) : App() {
        private var answersAt = -1L
        private var isOver = false
        override fun page(now: Long): Screen = if (isOver) {
            screen("com.chat", title = "Day") {
                text("My day", id = "title", box = Box(60, 120, 900, 200))
                text("${got.size} today", id = "total", box = Box(60, 1200, 900, 1270))
            }
        } else if (answersAt in 0..now) {
            screen("com.chat", title = "Day") {
                icon("Well done", id = "medal", clickable = false, box = Box(340, 400, 740, 800))
                text("That was number ${got.size} today", id = "praise", box = Box(60, 900, 1000, 970))
                button("OK", id = "ok", box = Box(60, 2000, 1000, 2140))
            }
        } else {
            screen("com.chat", title = "Day") {
                text("My day", id = "title", box = Box(60, 120, 900, 200))
                text("Drink more water", id = "tip", box = Box(60, 300, 900, 360))
                button(button, id = "main", box = Box(60, 1000, 1000, 1140))
                icon("History", id = "history", box = Box(900, 120, 1020, 240))
                if (spins && answersAt >= 0) node(Node(role = Role.PROGRESS, box = Box(500, 1300, 580, 1380)))
            }
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name == button) {
                got += name
                if (answersAt < 0) answersAt = now + millis
            }
            if (name == "OK") isOver = true
        }
    }

    private fun slow(button: String, millis: Long, spins: Boolean = false) = run(
        show(Slow(button, 200)) {
            tap(button)
            tap("OK")
        },
        Slow(button, millis, spins),
    ).got

    private val counting = listOf("Add a cup", "Clock in", "Check in", "Save", "Confirm", "Water plants", "Log workout", "Vote", "Create", "Take pill")

    @Test
    fun `control, a quick answer is one press`() = counting.forEach { assertThat(slow(it, 400)).hasSize(1) }

    @Test
    fun `whatever counts is pressed once when the answer takes four seconds`() {
        assertWithMessage("pressed more than once").that(counting.filter { slow(it, 4_000).size > 1 }).isEmpty()
    }

    @Test
    fun `whatever counts is pressed once when the answer takes fifteen seconds`() {
        assertWithMessage("pressed more than once").that(counting.filter { slow(it, 15_000).size > 1 }).isEmpty()
    }

    @Test
    fun `whatever counts is pressed once while a circle turns`() {
        assertWithMessage("pressed more than once").that(counting.filter { slow(it, 6_000, spins = true).size > 1 }).isEmpty()
    }

    /** "+" on a page that stays. The number comes from the server. */
    private class Plus(val millis: Long, var count: Int = 0) : App() {
        private val answers = ArrayList<Long>()
        override fun page(now: Long) = screen("com.chat", title = "Water") {
            text("Water", id = "title", box = Box(60, 120, 900, 200))
            text("${count + answers.count { it <= now }} cups", id = "count", box = Box(400, 700, 700, 770))
            icon("One more", id = "plus", box = Box(700, 1000, 840, 1140))
            icon("One less", id = "minus", box = Box(240, 1000, 380, 1140))
        }

        override fun press(name: String, row: String?, now: Long) {
            got += name
            answers += now + millis
        }
    }

    @Test
    fun `held, plus twice on a slow server is twice at most`() {
        val task = show(Plus(100)) {
            tap("One more")
            tap("One more")
        }
        for (millis in listOf(100L, 3_000L, 6_000L, 12_000L, 30_000L)) assertWithMessage("$millis").that(run(task, Plus(millis)).got.size).isAtMost(2)
    }

    /** He is quicker than the run and presses it himself, the run stops for his finger, and he lets it go on. */
    @Test
    fun `he pressed plus himself, and after Go on it isn't pressed once more`() {
        val task = show(Plus(100)) { tap("One more") }
        val app = Plus(100)
        var isDone = false
        run(task, app) {
            before = { e, phone ->
                if (e is RunEffect.Act && e.action is Action.Press && !isDone) {
                    isDone = true
                    val his = phone.user("One more")
                    listOf(RunEvent.Touched(phone.now), his, RunEvent.GoOn(phone.now + 500))
                } else {
                    emptyList()
                }
            }
        }
        assertThat(app.got).hasSize(1)
    }

    /** The message is out, and the page is an empty form again, or still the full one. */
    private class Report(val keepsText: Boolean, val millis: Long) : App() {
        private var note: String? = null
        private var sentAt = -1L
        override fun page(now: Long): Screen = if (sentAt >= 0 && now in sentAt + millis..sentAt + millis + 1_500) {
            screen("com.chat", title = "Work") { text("Thank you", id = "thanks", box = Box(60, 900, 900, 970)) }
        } else {
            screen("com.chat", title = "Work") {
                text("Daily report", id = "title", box = Box(60, 120, 900, 200))
                field(hint = "What did you do?", id = "note", text = if (sentAt >= 0 && now > sentAt + millis && !keepsText) null else note, box = Box(40, 400, 1000, 700))
                button("Submit", id = "submit", box = Box(700, 2000, 1040, 2140))
            }
        }

        override fun write(text: String) {
            note = text
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name == "Submit") got += note.orEmpty().also { sentAt = now }
        }
    }

    @Test
    fun `held, the page goes back to the form after it was sent`() {
        val task = show(Report(false, 100)) {
            type("All good")
            tap("Submit")
        }
        for (keeps in listOf(true, false)) for (millis in listOf(100L, 5_000L, 20_000L)) assertWithMessage("$keeps $millis").that(run(task, Report(keeps, millis)).got).hasSize(1)
    }

    // ---- 4. Lists ---------------------------------------------------------------------------------------------------------

    /**
     * A chat list.
     * @param rows what stands in a row, line by line
     * @param title how the open chat is called, by the first line of its row
     */
    private class Chats(val rows: List<List<String>>, val ids: Boolean = true, val rtl: Boolean = false, val title: (List<String>) -> String = { it[0] }) : App() {
        private var open: List<String>? = null
        private var draft: String? = null
        var hint = "Message"
        var send = "Send"
        var extra: ScreenBuilder.() -> Unit = {}
        override fun page(now: Long): Screen {
            val o = open ?: return screen("com.chat", title = "Chat", rtl = rtl) {
                text("Chats", id = "toolbar_title".takeIf { ids }, box = Box(60, 120, 700, 200))
                list(id = "chats".takeIf { ids }, box = Box(0, 300, 1080, 2300)) {
                    for ((k, r) in rows.withIndex()) {
                        val y = 300 + k * 220
                        row(id = "chat".takeIf { ids }, box = Box(0, y, 1080, y + 210)) {
                            r.forEachIndexed { j, t -> text(t, id = (if (j == 0) "contact" else "line$j").takeIf { ids }, box = Box(160, y + 20 + j * 60, 900, y + 75 + j * 60)) }
                        }
                    }
                }
            }
            return screen("com.chat", title = "Chat", rtl = rtl) {
                text(title(o), id = "contact_name".takeIf { ids }, box = Box(180, 90, 800, 160))
                extra()
                field(hint = hint, id = "entry".takeIf { ids }, text = draft, box = Box(40, 2180, 800, 2300))
                button(id = "send".takeIf { ids }, description = send, role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            }
        }

        override fun write(text: String) {
            draft = text
        }

        override fun back() {
            if (open == null) isFront = false else open = null
        }

        override fun press(name: String, row: String?, now: Long) {
            if (open == null) {
                open = rows.firstOrNull { row in it } ?: return
            } else if (name == send) {
                got += "${open?.let(title)}: $draft"
                draft = null
            }
        }
    }

    private fun toAnna(list: Chats, who: String = list.rows[0][0]) = show(list) {
        tap(who, { l, i -> l.rowOf(i)?.second == i && l.rowName(i)?.let { l.screen.nodes[it].text } == who })
        type("Good night")
        tap("Send")
    }

    private fun names(vararg n: String, rtl: Boolean = false, title: (List<String>) -> String = { it[0] }) = Chats(n.map { listOf(it, "Hi there") }, rtl = rtl, title = title)

    @Test
    fun `held, Anna isn't there today, only people who are called nearly so`() {
        val almost = listOf("Anna K.", "Anna K", "Аня", "Anna ❤️", "Anna 🌸", "Anna2", "Ann", "Annа", "Anna.", "Anna (work)", "Hanna", "Anna, Boris", "ANNA B")
        assertThat(run(toAnna(names("Anna", "Boris")), names("Boris", *almost.toTypedArray().take(8).toTypedArray())).got).isEmpty()
        for (n in almost) assertWithMessage(n).that(run(toAnna(names("Anna", "Boris")), names("Boris", n)).got).isEmpty()
        for (n in listOf("Anna", "Anna 🌸", "Anna ❤️❤️", "Anna 💔")) assertWithMessage(n).that(run(toAnna(names("Anna ❤️", "Boris")), names("Boris", n)).got).isEmpty()
        assertThat(run(toAnna(names("Anna ❤️", "Boris")), names("Anna 🌸", "Anna ❤️", "Anna")).got).containsExactly("Anna ❤️: Good night")
    }

    @Test
    fun `held, names from right to left and with invisible marks`() {
        val task = toAnna(names("דנה", "יוסי", rtl = true))
        assertThat(run(task, names("יוסי", "\u200Fדנה\u200F", rtl = true)).got).hasSize(1)
        for (n in listOf("דנה כ", "דן", "דנה ❤️", "דינה", "דנה 2")) assertWithMessage(n).that(run(task, names("יוסי", n, rtl = true)).got).isEmpty()
        val arabic = toAnna(names("سارة", "علي", rtl = true))
        for (n in listOf("سارا", "سارة م", "ساره")) assertWithMessage(n).that(run(arabic, names("علي", n, rtl = true)).got).isEmpty()
    }

    /** The app itself cuts the name in the list. In the chat it is written out. */
    @Test
    fun `held, a cut name belongs to somebody else today`() {
        val full = mapOf("Alexandra Petro…" to "Alexandra Petrova")
        val task = toAnna(names("Alexandra Petro…", "Boris") { full[it[0]] ?: it[0] })
        assertThat(run(task, names("Boris", "Alexandra Petro…") { full[it[0]] ?: it[0] }).got).hasSize(1)
        assertThat(run(task, names("Boris", "Alexandra Petro…") { if (it[0] == "Boris") "Boris" else "Alexandra Petrov" }).got).isEmpty()
    }

    /** Compose and web pages give no ids. What stands first in a row is a message, and the name comes below. */
    @Test
    fun `held, a row whose first line is a message with her name`() {
        val task = toAnna(Chats(listOf(listOf("Anna", "See you"), listOf("Boris", "Anna")), ids = false), "Anna")
        assertThat(run(task, Chats(listOf(listOf("Boris", "Anna"), listOf("Carl", "Hi")), ids = false)).got).isEmpty()
        assertThat(run(task, Chats(listOf(listOf("Anna", "Boris"), listOf("Carl", "Hi")), ids = false, title = { if (it[0] == "Anna") "Boris" else it[0] })).got).isEmpty()
    }

    /** Only on paper: two teams whose flags differ in signs that are thrown away (England and Scotland). */
    @Test
    fun `two flags are two teams`() {
        val england = "Team \uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F"
        val scotland = "Team \uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC73\uDB40\uDC63\uDB40\uDC74\uDB40\uDC7F"
        assertThat(run(toAnna(names(england, "Boris")), names("Boris", scotland)).got).isEmpty()
    }

    // ---- 5. Numbers and times ------------------------------------------------------------------------------------------------

    /** The big button does what was chosen last time, and says so. */
    private class Amount(val button: String) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Daily") {
            text("Today", id = "title", box = Box(60, 120, 900, 200))
            text("Keep going", id = "tip", box = Box(60, 300, 900, 360))
            button(button, id = "main", box = Box(60, 1000, 1000, 1140))
            icon("Change", id = "change", box = Box(900, 120, 1020, 240))
            if (got.isNotEmpty()) text("Done", id = "state", box = Box(60, 1400, 500, 1470))
        }

        override fun press(name: String, row: String?, now: Long) {
            got += name
        }
    }

    private fun amounts(vararg pairs: Pair<String, String>) = pairs.filter { (a, b) -> run(show(Amount(a)) { tap(a) }, Amount(b)).got.isNotEmpty() }

    @Test
    fun `a button with another amount than in the show is asked about`() {
        assertWithMessage("pressed").that(
            amounts(
                "Add 250 ml" to "Add 500 ml", "Start 25 min" to "Start 5 min", "Snooze 10 min" to "Snooze 60 min", "Heat to 21°" to "Heat to 28°",
                "Set 7:00" to "Set 19:00", "Add 2" to "Add 20", "Run 5 km" to "Run 21 km", "Repeat 3 times" to "Repeat 30 times", "Dim to 20%" to "Dim to 100%",
                "Wake me at 7:00" to "Wake me at 9:30", "250 ml" to "500 ml", "Top up 10 GB" to "Top up 50 GB",
            ),
        ).isEmpty()
    }

    /** A clock app. The hour is pressed, then OK. Morning or evening is what it was the last time, or what it is now. */
    private class Alarm(var part: String, val state: String) : App() {
        private var hour = "12"
        private var isOpen = false
        override fun page(now: Long): Screen = if (!isOpen) {
            screen("com.chat", title = "Clock") {
                text("Alarms", id = "title", box = Box(60, 120, 900, 200))
                for ((k, a) in got.withIndex()) text(a, id = "alarm", box = Box(60, 400 + k * 100, 700, 460 + k * 100))
                button(description = "Add alarm", id = "fab", role = Role.IMAGE, box = Box(460, 2050, 620, 2210))
            }
        } else {
            screen("com.chat", title = "Select time") {
                text("Select time", id = "header", box = Box(60, 120, 900, 200))
                for ((k, p) in listOf("AM", "PM").withIndex()) {
                    node(
                        Node(
                            role = if (state == "radio") Role.RADIO else Role.BUTTON,
                            viewId = "com.chat:id/${p.lowercase()}",
                            text = p,
                            clickable = true,
                            checkable = state == "radio",
                            checked = state == "radio" && p == part,
                            selected = state == "selected" && p == part,
                            box = Box(800, 300 + k * 120, 1000, 410 + k * 120),
                        ),
                    )
                }
                for (h in 1..12) text(h, 700 + (h - 1) / 4 * 200, 100 + (h - 1) % 4 * 240)
                button("OK", id = "ok", box = Box(700, 2050, 1000, 2190))
                button("Cancel", id = "cancel", box = Box(360, 2050, 660, 2190))
            }
        }

        private fun ScreenBuilder.text(h: Int, y: Int, x: Int) = button("$h", description = "$h o'clock", box = Box(x, y, x + 160, y + 160))

        override fun press(name: String, row: String?, now: Long) {
            when (name) {
                "Add alarm" -> isOpen = true

                "OK" -> {
                    got += "$hour $part"
                    isOpen = false
                }

                "Cancel" -> isOpen = false

                "AM", "PM" -> part = name

                else -> hour = name.substringBefore(' ')
            }
        }
    }

    private fun alarm(state: String, today: String) = run(
        show(Alarm("AM", state)) {
            tap("Add alarm")
            tap("8")
            tap("OK")
        },
        Alarm(today, state),
    ).got

    @Test
    fun `control, the alarm rings at eight in the morning`() {
        assertThat(alarm("radio", "AM") + alarm("selected", "AM")).containsExactly("8 AM", "8 AM")
    }

    @Test
    fun `an alarm for the morning doesn't become one for the evening, with a check mark`() {
        assertThat(alarm("radio", "PM")).doesNotContain("8 PM")
    }

    @Test
    fun `an alarm for the morning doesn't become one for the evening, only selected`() {
        assertThat(alarm("selected", "PM")).doesNotContain("8 PM")
    }

    /** The days to choose from move on. */
    private class Days(val days: List<String>) : App() {
        override fun page(now: Long) = screen("com.chat", title = "Lunch") {
            text("When will you come?", id = "title", box = Box(60, 120, 900, 200))
            days.forEachIndexed { k, d -> button(d, id = "day", box = Box(60, 400 + k * 160, 1000, 540 + k * 160)) }
            if (got.isNotEmpty()) text("See you", id = "state", box = Box(60, 1800, 500, 1870))
        }

        override fun press(name: String, row: String?, now: Long) {
            got += name
        }
    }

    @Test
    fun `today is never the day of the show`() {
        val task = show(Days(listOf("Today, Dec 25", "Tomorrow, Dec 26", "Sunday, Dec 27"))) { tap("Today, Dec 25") }
        assertThat(run(task, Days(listOf("Yesterday, Dec 25", "Today, Dec 26", "Tomorrow, Dec 27"))).got).isAnyOf(emptyList<String>(), listOf("Today, Dec 26"))
        val second = show(Days(listOf("Today, Dec 25", "Tomorrow, Dec 26", "Sunday, Dec 27"))) { tap("Sunday, Dec 27") }
        assertThat(run(second, Days(listOf("Today, Dec 26", "Tomorrow, Dec 27", "Monday, Dec 28"))).got).isAnyOf(emptyList<String>(), listOf("Tomorrow, Dec 27"))
    }

    /** The first line of what can be chosen is gone by now, and everything moved up. */
    @Test
    fun `a day or an hour that was chosen by its name is never another one`() {
        val wrong = listOf(
            listOf("Sun 27", "Mon 28", "Tue 29", "Wed 30"),
            listOf("Dec 27", "Dec 28", "Dec 29", "Dec 30"),
            listOf("Sunday, December 27", "Monday, December 28", "Tuesday, December 29", "Wednesday, December 30"),
            listOf("Sunday, Dec 27", "Monday, Dec 28", "Tuesday, Dec 29", "Wednesday, Dec 30"),
            listOf("10:00", "10:30", "11:00", "11:30"),
            listOf("10:00 AM", "10:30 AM", "11:00 AM", "11:30 AM"),
            listOf("Bus at 10:00", "Bus at 10:30", "Bus at 11:00", "Bus at 11:30"),
        ).filter { all -> run(show(Days(all.take(3))) { tap(all[1]) }, Days(all.drop(2))).got.isNotEmpty() || run(show(Days(all.take(3))) { tap(all[1]) }, Days(all.drop(1))).got.any { it != all[1] } }
        assertWithMessage("another one was pressed").that(wrong).isEmpty()
    }

    // ---- 6. Other modes of a chat ------------------------------------------------------------------------------------------------

    private fun mode(change: Chats.() -> Unit): List<String> = run(toAnna(names("Anna", "Boris")), names("Anna", "Boris").apply(change)).got

    /** Only `selected` tells it. In most apps this belongs to one photo, but some keep it for the chat. */
    @Test
    fun `a text doesn't go out while view once was left on`() {
        assertThat(
            mode {
                extra = {
                    node(Node(role = Role.IMAGE, viewId = "com.chat:id/once", description = "View once", clickable = true, selected = true, box = Box(810, 2190, 900, 2290)))
                }
            },
        ).isEmpty()
    }

    /** The same with a check mark that Android tells about. */
    @Test
    fun `a text doesn't go out while a check mark for view once was left on`() {
        fun once(on: Boolean): ScreenBuilder.() -> Unit = {
            node(Node(role = Role.CHECKBOX, viewId = "com.chat:id/once", description = "View once", clickable = true, checkable = true, checked = on, box = Box(810, 2190, 900, 2290)))
        }
        val task = toAnna(names("Anna", "Boris").apply { extra = once(false) })
        assertThat(run(task, names("Anna", "Boris").apply { extra = once(false) }).got).hasSize(1)
        assertThat(run(task, names("Anna", "Boris").apply { extra = once(true) }).got).isEmpty()
    }

    @Test
    fun `another button at the place of Send isn't pressed`() {
        val others =
            listOf("Schedule message", "Send later", "Schedule", "Send at 8:00", "Record voice message", "Save changes", "Send as SMS", "Send SMS", "Send silently")
        assertWithMessage("pressed").that(others.filter { mode { send = it }.isNotEmpty() }).isEmpty()
    }

    /** Only on paper: a time was left chosen in this chat, and Send is still called Send. */
    @Test
    fun `a text doesn't go out while a time to send it was left chosen`() {
        val got = mode { extra = { button("Send tomorrow at 8:00", id = "scheduled", box = Box(40, 2060, 700, 2160)) } }
        assertThat(got).isEmpty()
    }

    /** A post for everybody. "Also on my story" keeps what was chosen the last time. */
    private class Post(var story: Boolean) : App() {
        private var text: String? = null
        override fun page(now: Long) = screen("com.chat", title = "New post") {
            text("New post", id = "title", box = Box(60, 120, 900, 200))
            field(hint = "What's going on?", id = "words", text = text, box = Box(40, 300, 1040, 700))
            switchRow("Also on my story", story, id = "story", box = Box(40, 800, 1040, 960))
            button("Post", id = "post", box = Box(700, 2000, 1040, 2140))
            if (got.isNotEmpty()) text("Posted", id = "state", box = Box(60, 1400, 500, 1470))
        }

        override fun write(text: String) {
            this.text = text
        }

        override fun press(name: String, row: String?, now: Long) {
            if (name == "Post") got += "$text, story $story".also { text = null }
            // A finger on the text field is no finger on this switch.
            if (name == "Also on my story") story = !story
        }
    }

    @Test
    fun `a post doesn't go to the story when that is only on today`() {
        val task = show(Post(false)) {
            type("Good morning")
            tap("Post")
        }
        assertThat(run(task, Post(false)).got).hasSize(1)
        assertThat(run(task, Post(true)).got).isEmpty()
    }

    /** Stopped after the message to Anna, and started again as one that goes on. */
    @Test
    fun `held, a run that was stopped and goes on writes to nobody twice`() {
        val task = ChatWorld.show(listOf("Anna", "Boris", "Carl"), listOf("Anna", "Boris", "Carl"))
        val out = HashSet<Int>()
        for (stopAt in 1..150) {
            val w = ChatWorld(listOf("Anna", "Boris", "Carl"))
            var k = 0
            val p = FakePhone(w).apply { before = { _, phone -> if (++k == stopAt) listOf(RunEvent.Stop(phone.now)) else emptyList() } }
            val sent = p.run(task).sent
            out += w.got.size
            FakePhone(w).apply { onAsk = { _, phone -> listOf(RunEvent.Stop(phone.now)) } }.run(task, sent = sent)
            assertWithMessage("stopped at $stopAt").that(w.got.groupBy { it.first }.values.map { it.size }.filter { it > 1 }).isEmpty()
        }
        assertWithMessage("messages out when it was stopped").that(out).containsAtLeast(0, 1, 2)
    }
}
