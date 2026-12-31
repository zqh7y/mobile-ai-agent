package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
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
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * What a page tells and what really lies there are two things. Here every page has both: [Blind.told] is what the app reads,
 * [Blind.truth] is what a press hits. The show and the run can each be told only half.
 */
class BlindPressTest {
    private val hash = WordHash("m")

    @Test
    fun `a slider goes where he put it, and stays where it is already`() {
        for ((from, presses) in mapOf(90 to 1, 25 to 0)) {
            var value = from
            fun page(v: Int) = screen(app, title = "Sound") {
                text("Ringtone")
                node(Node(role = Role.SLIDER, viewId = "volume", state = "$v percent", box = Box(40, 800, 1_040, 900)))
            }
            var count = 0
            val world = object : World() {
                var isOpen = false

                override fun screen(now: Long): Screen = if (isOpen) page(value) else screen("com.home") { icon("App") }

                override fun act(a: Action, on: Screen, node: Int?, now: Long) {
                    if (a is Action.Open) isOpen = true
                    if (a !is Action.Press) return
                    count++
                    // Without the finger a slider hears nothing.
                    if (a.byFinger) value = ((a.at?.first ?: 0.5f) * 100).roundToInt()
                }
            }
            val shown = Show().see(screen("com.home") { icon("App") }).see(page(90)).touch(Box(280, 840, 300, 860)).see(page(25))
            val phone = FakePhone(world)
            val r = phone.run(shown.task())
            assertWithMessage("$from").that(r).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage("$from").that(value).isEqualTo(25)
            assertWithMessage("$from").that(count).isEqualTo(presses)
        }
    }

    /** The log says what really was pressed, and never what the app believed. */
    private open class Blind(val truth: (Long) -> Screen, val told: (Long) -> Screen = truth) : World() {
        var openedAt = -1L
        val does = HashMap<String, (Long) -> Unit>()

        override fun screen(now: Long): Screen = if (openedAt >= 0) told(now - openedAt) else screen("com.home") { icon("App") }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> if (openedAt < 0) openedAt = now

                // Without a finger only the thing itself hears it, and only as long as it is there.
                is Action.Press -> on.nodes[checkNotNull(node)].box.let {
                    val really = Look(truth(now - openedAt)).let { t -> t.pressedAt(it.centerX, it.centerY)?.let { k -> t.screen.nodes[k].box } }
                    if (a.byFinger || really == it) hit(it.centerX, it.centerY, now) else note("nothing")
                }

                is Action.PressPlace -> hit((a.x * on.width).toInt(), (a.y * on.height).toInt(), now)

                is Action.SwipeOver -> a.way(on.width, on.height).first().let { (x, y) -> note("swipe on ${nameAt(x.toInt(), y.toInt(), now)}") }

                is Action.Write -> {
                    note("type")
                    does["type"]?.invoke(now)
                }

                else -> Unit
            }
        }

        private fun nameAt(x: Int, y: Int, now: Long): String? {
            val look = Look(truth(now - openedAt))
            return look.pressedAt(x, y)?.let { look.face(it).name }
        }

        private fun hit(x: Int, y: Int, now: Long) {
            val name = nameAt(x, y, now) ?: "nothing"
            note(name)
            does[name]?.invoke(now)
        }
    }

    /** What the app makes of a show. Every page is what was told then, and every touch is a real one. */
    private inner class Show {
        private val events = ArrayList<Raw>()
        private var now = 1_000L

        fun see(s: Screen) = apply { events += RawScreen(400.let { now += it }.let { now }, s) }

        fun touch(b: Box, kind: TouchKind = TouchKind.TAP) = apply {
            now += 700
            events += RawTouch(now, kind, b.centerX, b.centerY)
        }

        fun swipeLeft(y: Int) = apply {
            now += 700
            events += RawTouch(now, TouchKind.MOVE, 950, y, 200, y, 150)
        }

        fun type(node: Int, text: String, app: String) = apply {
            now += 300
            events += RawTouch(now, TouchKind.OUTSIDE)
            now += 30
            events += RawText(now, app, node, text)
        }

        fun steps(): List<Step> =
            StepMaker.makeSteps(events, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 27)), hash)

        fun task(): Task = Task("t", "Task", steps(), salt = "m", hasRun = true)
    }

    private fun open(app: String) = Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = app, appName = "App"))
    private fun task(vararg steps: Step) = Task("t", "Task", steps.toList(), salt = "m", hasRun = true)

    private val app = "com.example.app"
    private val spot = Box(620, 2_000, 1_020, 2_150)
    private val empty = screen(app) {}

    /** A bare finger was shown on a page that told nothing. */
    private fun shownBlind(): Task = Show().see(empty).touch(spot).see(empty).task().also {
        assertThat(it.steps.last().kind).isEqualTo(StepKind.PRESS_PLACE)
    }

    private fun hits(t: Task, truth: Screen, told: (Long) -> Screen = { truth }): FakePhone = FakePhone(Blind({ truth }, told)).also { it.run(t) }

    // ---- A mere place -----------------------------------------------------------------------------------------------

    private fun later(inside: ScreenBuilder.() -> Unit) = screen(app) {
        text("New version")
        inside()
    }

    @Test
    fun `a place isn't pressed while the page of an ordinary app hasn't told anything yet`() {
        val page = later { button("Later", box = spot) }
        val phone = hits(shownBlind(), page) { if (it < 1_500) empty else page }
        assertThat(phone.pressed).doesNotContain("Later")
    }

    @Test
    fun `a place isn't pressed when a button without a name lies there today`() {
        val phone = hits(shownBlind(), later { icon("Delete", box = spot) }) { later { icon(box = spot) } }
        assertThat(phone.pressed).doesNotContain("Delete")
    }

    @Test
    fun `a place isn't pressed when words lie there today that don't say that they can be pressed`() {
        val phone = hits(shownBlind(), later { button("Later", box = spot) }) { later { text("Later", box = spot) } }
        assertThat(phone.pressed).doesNotContain("Later")
    }

    @Test
    fun `a place isn't pressed when a big button with a name lies there today`() {
        val big = Box(0, 1_300, 1_080, 2_400)
        val phone = hits(shownBlind(), later { button("Erase drawing", box = big) })
        assertThat(phone.pressed).doesNotContain("Erase drawing")
    }

    @Test
    fun `a place isn't pressed when an ad fills the page today`() {
        val ad = screen(app) {
            group(clickable = true, box = Box(0, 0, 1_080, 2_400)) {
                text("Sponsored", box = Box(40, 100, 400, 160))
                text("Farm Kings", box = Box(40, 900, 700, 1_000))
            }
        }
        val phone = hits(shownBlind(), ad)
        assertThat(phone.pressed).isEmpty()
    }

    /** The browser tells its own bar and nothing of the page, not even that there is one. */
    @Test
    fun `a place shown in a web page isn't pressed when today the web page itself is missing`() {
        fun browser(inside: ScreenBuilder.() -> Unit) = screen(app) {
            text("shop.example", id = "url", box = Box(100, 80, 900, 180))
            icon("Menu", id = "menu", box = Box(940, 80, 1_060, 180))
            inside()
        }
        val web = Box(0, 200, 1_080, 2_400)
        val shown = browser { group(role = Role.WEB, box = web) {} }
        val t = Show().see(shown).touch(spot).see(shown).task()
        assertThat(t.steps.last().kind).isEqualTo(StepKind.PRESS_PLACE)
        val phone = hits(t, browser { group(role = Role.WEB, box = web) { button("Later", box = spot) } }) { browser {} }
        assertThat(phone.pressed).doesNotContain("Later")
    }

    @Test
    fun `holding a place isn't played as a short press`() {
        val last = Show().see(empty).touch(spot, TouchKind.HOLD).see(empty).task()
        val w = Blind({ later { button("Open", box = spot) } }, { empty })
        FakePhone(w).run(last)
        assertThat(w.log).doesNotContain("Open")
    }

    /** Pushed aside on a page that told nothing: that was a row, and today somebody else is in it. */
    @Test
    fun `a row isn't pushed aside because something was pushed aside at this height once`() {
        val t = Show().see(empty).swipeLeft(700).see(empty).task()
        assertThat(t.steps.last().kind).isEqualTo(StepKind.SWIPE)
        val phone = hits(t, people(listOf("Boris", "Anna", "Carl")))
        assertThat(phone.pressed).doesNotContain("swipe on Boris")
    }

    // ---- Things without a name --------------------------------------------------------------------------------------

    /** Frames can be pressed, but none of the words came: neither in the show nor today. */
    private fun shop(web: Boolean, words: Boolean, button: String?) = screen(app) {
        group(role = if (web) Role.WEB else Role.GROUP, box = Box(0, 100, 1_080, 2_400)) {
            if (words) text("House rules", box = Box(40, 200, 600, 260))
            if (words) text("Please read them", box = Box(40, 300, 600, 360))
            button(button, box = spot, role = Role.GROUP)
        }
    }

    @Test
    fun `a link without a name isn't pressed in a web page that told nothing on both days`() {
        val shown = shop(web = true, words = false, button = null)
        val t = Show().see(shown).touch(spot).see(empty).task()
        val phone = hits(t, shop(web = true, words = true, button = "Later")) { shown }
        assertThat(phone.pressed).doesNotContain("Later")
    }

    @Test
    fun `a link without a name isn't pressed in a web page that told everything but this link on both days`() {
        val shown = shop(web = true, words = true, button = null)
        val t = Show().see(shown).touch(spot).see(empty).task()
        val phone = hits(t, shop(web = true, words = true, button = "Later")) { shown }
        assertThat(phone.pressed).doesNotContain("Later")
    }

    /** The page of the show told nothing but one frame. That fits to every page there is. */
    @Test
    fun `a button without a name isn't pressed on another page because the first one told nothing`() {
        val t = Show().see(shop(web = false, words = false, button = null)).touch(spot).see(empty).task()
        fun trash(name: String?) = screen(app) {
            group(box = Box(0, 100, 1_080, 2_400)) {
                text("Trash", box = Box(40, 200, 600, 260))
                text("12 pictures", box = Box(40, 300, 600, 360))
                button(name, box = spot, role = Role.GROUP)
            }
        }
        val phone = hits(t, trash("Clear all")) { trash(null) }
        assertThat(phone.pressed).doesNotContain("Clear all")
    }

    @Test
    fun `a picture without a name isn't pressed when there are more of them than during the show`() {
        fun album(vararg names: String?) = screen(app) {
            text("Album", box = Box(40, 200, 600, 260))
            text("Summer", box = Box(40, 300, 600, 360))
            group(box = Box(0, 2_200, 1_080, 2_400)) {
                val places = if (names.size == 2) listOf(0, 720) else listOf(0, 360, 720)
                for ((x, n) in places.zip(names)) icon(n, box = Box(x, 2_200, x + 360, 2_400))
            }
        }
        val shown = album(null, null)
        val t = Show().see(shown).touch(Box(720, 2_200, 1_080, 2_400)).see(empty).task()
        val phone = hits(t, album("Share", "Search", "Delete")) { album(null, null, null) }
        assertThat(phone.pressed).doesNotContain("Delete")
    }

    @Test
    fun `a switch that told no name isn't switched when today another name stands next to it`() {
        val place = Box(860, 600, 1_020, 700)
        fun settings(vararg names: String?) = screen(app) {
            group(box = Box(0, 100, 1_080, 2_400)) {
                for ((k, n) in names.withIndex()) {
                    if (n != null) text(n, box = Box(440, 620 + k * 200, 820, 680 + k * 200))
                    switch(false, box = Box(860, 600 + k * 200, 1_020, 700 + k * 200))
                }
            }
        }
        val t = Show().see(settings(null)).touch(place).see(settings(null)).task()
        assertThat(t.steps.last().kind).isEqualTo(StepKind.SET_SWITCH)
        val w = Blind({ settings("Airplane mode") })
        FakePhone(w).run(t)
        assertThat(w.log).isEmpty()
    }

    @Test
    fun `what was learned without a name isn't pressed on another day`() {
        fun page(name: String?) = screen(app) { button(name, box = spot, role = Role.GROUP) }
        val named = shop(web = false, words = true, button = "Book a table")
        val t = Show().see(named).touch(spot).see(empty).task()
        // Today nothing has a name. The app asks, and he shows it.
        val first = FakePhone(Blind({ page("Book a table") }, { page(null) }))
        first.onAsk = { q, p -> if (q is Question.Show) page(null).let { s -> listOf(RunEvent.UserPressed(Look(s), 1, p.now)) } else emptyList() }
        first.run(t)
        assertThat(first.questions).isNotEmpty()
        assertThat(first.pressed).isEmpty()
        val phone = hits(first.saved ?: t, page("Later")) { page(null) }
        assertThat(phone.pressed).doesNotContain("Later")
    }

    /** A sheet with nothing but a cross on it. Its place counts from the edge of the sheet, and its page told nothing. */
    @Test
    fun `the cross of a pop-up isn't looked for on the page itself`() {
        val sheet = screen(app) {
            window(box = Box(0, 1_200, 1_080, 2_400)) { icon(box = Box(900, 1_240, 1_020, 1_360)) }
        }
        val cross = sheet.nodes.indexOfFirst { it.clickable }
        val popup = Step("p1", StepKind.PRESS, MarkMaker.mark(sheet, cross, hash), sometimes = true)
        fun page(name: String?, ready: Boolean) = screen(app) {
            icon(name, box = Box(900, 140, 1_020, 260))
            text("Shift", box = Box(40, 400, 500, 460))
            if (ready) button("Start", box = spot)
        }
        val start = page(null, true)
        val step = Step("s", StepKind.PRESS, MarkMaker.mark(start, start.nodes.lastIndex, hash), expected = Expected(anyChange = true))
        val w = Blind({ page("Log out", it > 3_000) }, { page(null, it > 3_000) })
        w.does["Start"] = {}
        FakePhone(w).run(task(open(app), popup, step))
        assertThat(w.log).doesNotContain("Log out")
    }

    @Test
    fun `the user's choice between two pictures isn't carried over to another page`() {
        fun page(headline: String, name: String?, y: Int, two: Boolean) = screen(app) {
            text(headline, box = Box(40, 200, 600, 260))
            text("Summer", box = Box(40, 300, 600, 360))
            icon(name, box = Box(100, y, 220, y + 120))
            if (two) icon(name, box = Box(800, y, 920, y + 120))
        }
        val shown = page("Album", null, 1_200, two = false)
        val t = Show().see(shown).touch(Box(100, 1_200, 220, 1_320)).see(empty).task()
        var gone = false
        val w = Blind({ if (gone) page("Trash", "Delete", 1_600, true) else page("Album", "Search", 1_600, true) }, {
            if (gone) page("Trash", null, 1_600, true) else page("Album", null, 1_600, true)
        })
        val phone = FakePhone(w)
        phone.onAsk = { q, _ ->
            if (q is Question.Which && !gone) {
                gone = true
                listOf(RunEvent.Chosen(0, phone.now))
            } else {
                emptyList()
            }
        }
        phone.run(t)
        assertWithMessage("asked which one").that(gone).isTrue()
        assertThat(w.log).doesNotContain("Delete")
    }

    // ---- Messages ---------------------------------------------------------------------------------------------------

    private fun people(names: List<String?>, last: (Int) -> String? = { "Hi" }) = screen(app, title = "Messenger") {
        text("Chats", id = "headline", box = Box(40, 100, 500, 180))
        list(id = "people", box = Box(0, 320, 1_080, 2_300)) {
            for ((k, n) in names.withIndex()) {
                row(id = "person", box = Box(0, 600 + k * 200, 1_080, 790 + k * 200)) {
                    if (n != null) text(n, id = "name", box = Box(40, 620 + k * 200, 500, 680 + k * 200))
                    if (n != null || last(k) != "Hi") last(k)?.let { text(it, id = "last", box = Box(40, 700 + k * 200, 500, 760 + k * 200)) }
                }
            }
        }
    }

    private val row = Box(0, 600, 1_080, 790)

    private fun chat(name: String?, text: String?) = screen(app, title = "Messenger") {
        if (name != null) text(name, id = "title", box = Box(140, 100, 600, 180))
        text("Yesterday", id = "day", box = Box(400, 400, 700, 460))
        field("Message", id = "input", text = text, box = Box(0, 2_200, 800, 2_350))
        button("Send", id = "send", box = Box(840, 2_200, 1_060, 2_350))
    }

    /** A messages app. What was typed and sent is written down with the one who really got it. */
    private inner class Messenger(val list: Screen, val names: List<String>, val toldList: Screen = list) : World() {
        private var isOpen = false
        private var who: String? = null
        private var text: String? = null

        override fun screen(now: Long): Screen = when {
            !isOpen -> screen("com.home") { icon("App") }
            who == null -> toldList
            else -> chat(who, text)
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> isOpen = true

                is Action.Back -> who = null

                is Action.Write -> text = a.text

                is Action.Press, is Action.PressPlace -> {
                    val y = if (a is Action.PressPlace) (a.y * on.height).toInt() else on.nodes[checkNotNull(node)].box.centerY
                    if (who == null) {
                        who = names.getOrNull((y - 600) / 200)
                    } else if (Look(on).face(checkNotNull(node)).name == "Send") {
                        note("sent to $who")
                        text = null
                    }
                }

                else -> Unit
            }
        }
    }

    private fun Show.sends(name: String?): Show = see(chat(name, null))
        .type(chat(name, null).nodes.indexOfFirst { it.editable }, "On my way", app).see(chat(name, "On my way"))
        .touch(Box(840, 2_200, 1_060, 2_350)).see(chat(name, null))

    @Test
    fun `behind a row without a name the message only goes to the one from the show`() {
        val told = people(listOf(null, null, null))
        val t = Show().see(told).touch(row).sends("Anna").task()
        val names = listOf("Boris", "Anna", "Carl")
        val w = Messenger(people(names), names, told)
        FakePhone(w).run(t)
        assertThat(w.log).doesNotContain("sent to Boris")
    }

    @Test
    fun `behind a place the message isn't sent to anybody when the show never told a name`() {
        val told = screen(app, title = "Messenger") {}
        val t = Show().see(told).touch(row).sends(null).task()
        assertThat(t.steps.map { it.kind }).contains(StepKind.PRESS_PLACE)
        val names = listOf("Boris", "Anna", "Carl")
        val w = Messenger(people(names), names, told)
        FakePhone(w).run(t)
        assertThat(w.log).doesNotContain("sent to Boris")
    }

    /** List and chat side by side, as on a tablet or in a browser. The row is marked at once, the chat comes three seconds later. */
    @Test
    fun `next to the list the message waits until the right chat is open`() {
        fun both(marked: String, name: String, text: String? = null) = screen(app, title = "Messenger") {
            text("Chats", id = "headline", box = Box(20, 100, 300, 180))
            list(id = "people", box = Box(0, 320, 400, 2_300)) {
                for ((k, n) in listOf("Anna", "Boris", "Carl").withIndex()) {
                    row(id = "person", box = Box(0, 340 + k * 200, 400, 530 + k * 200)) {
                        text(n, id = "name", box = Box(20, 360 + k * 200, 300, 420 + k * 200))
                        text(if (n == marked) "Open" else "Hi", id = "last", box = Box(20, 440 + k * 200, 300, 500 + k * 200))
                    }
                }
            }
            text(name, id = "title", box = Box(460, 100, 900, 180))
            field("Message", id = "input", text = text, box = Box(420, 2_200, 860, 2_350))
            button("Send", id = "send", box = Box(880, 2_200, 1_070, 2_350))
        }
        val field = both("Carl", "Carl").nodes.indexOfFirst { it.editable }
        val t = Show().see(both("Carl", "Carl")).touch(Box(0, 340, 400, 530)).see(both("Anna", "Anna"))
            .type(field, "On my way", app).see(both("Anna", "Anna", "On my way")).touch(Box(880, 2_200, 1_070, 2_350)).see(both("Anna", "Anna")).task()
        assertThat(t.steps.map { it.kind }).containsAtLeast(StepKind.PICK_IN_LIST, StepKind.TYPE, StepKind.PRESS).inOrder()
        var annaAt = Long.MAX_VALUE
        var text: String? = null
        val sentTo = ArrayList<String>()
        val w = object : World() {
            var isOpen = false
            private fun who(now: Long) = if (now >= annaAt) "Anna" else "Boris"

            override fun screen(now: Long): Screen =
                if (isOpen) both(if (annaAt < Long.MAX_VALUE) "Anna" else "Boris", who(now), text) else screen("com.home") { icon("App") }

            override fun act(a: Action, on: Screen, node: Int?, now: Long) {
                when (a) {
                    is Action.Open -> isOpen = true

                    is Action.Write -> text = a.text

                    is Action.Press -> when (Look(on).face(checkNotNull(node)).title ?: Look(on).face(node).name) {
                        "Anna" -> annaAt = minOf(annaAt, now + 3_000)

                        "Send" -> {
                            sentTo += who(now)
                            text = null
                        }
                    }

                    else -> Unit
                }
            }
        }
        FakePhone(w).run(t)
        assertThat(sentTo).doesNotContain("Boris")
    }

    // ---- Lists with something missing -------------------------------------------------------------------------------

    private fun pick(shown: Screen, first: Boolean): Task {
        val t = Show().see(shown).touch(row).see(chat("Anna", null)).task()
        assertThat(t.steps.last().kind).isEqualTo(StepKind.PICK_IN_LIST)
        return if (first) t.copy(steps = t.steps.map { if (it.kind == StepKind.PICK_IN_LIST) it.copy(values = it.values.copy(byPosition = true)) else it }) else t
    }

    /** The first row is still a grey box. That is no headline, and the second one isn't the first. */
    @Test
    fun `the second row isn't taken for the first one while that is still empty`() {
        val names = listOf("Anna", "Boris", "Carl", "Dina")
        val truth = people(names)
        val grey = truth.nodes.indexOfFirst { it.viewId?.endsWith("person") == true }
        val told = truth.copy(
            nodes = truth.nodes.mapIndexed { i, n ->
                if (i == grey) {
                    n.copy(clickable = false)
                } else if (n.parent == grey) {
                    n.copy(visible = false)
                } else {
                    n
                }
            },
        )
        val phone = hits(pick(truth, first = true), truth) { told }
        assertThat(phone.pressed).doesNotContain("Boris")
    }

    /** Only the name of Boris is missing. His last message is "Anna", and she herself is further down. */
    @Test
    fun `a message isn't taken for the name of a row that lost its own`() {
        val t = pick(people(listOf("Anna", "Boris", "Carl")), first = false)
        val says = { k: Int -> if (k == 0) "Anna" else "Hi" }
        val phone = hits(t, people(listOf("Boris", "Carl", "Dina"), says)) { people(listOf(null, "Carl", "Dina"), says) }
        assertThat(phone.pressed.filter { it.startsWith("Boris") }).isEmpty()
    }

    // ---- Twice ------------------------------------------------------------------------------------------------------

    /** It worked, but the page still tells the old things. Then the finger meets the next page. */
    @Test
    fun `no second press when only the telling is late`() {
        fun first(name: String?) = screen(app) {
            // Only a web page can be that far behind what is on the screen.
            group(role = Role.WEB, box = Box(0, 100, 1_080, 2_400)) {
                text("Rules", box = Box(40, 200, 600, 260))
                text("Please read them", box = Box(40, 300, 600, 360))
                button(name, box = spot)
            }
        }
        val second = screen(app) {
            text("Pictures", box = Box(40, 200, 600, 260))
            text("All of them", box = Box(40, 300, 600, 360))
            button("Back up", box = Box(40, 1_000, 600, 1_150))
            button("Clear all", box = Box(500, 1_960, 1_060, 2_200))
        }
        for (name in listOf("Read", null)) {
            val t = Show().see(first(name)).touch(spot).see(second).touch(Box(40, 1_000, 600, 1_150)).see(empty).task()
            var at = Long.MAX_VALUE
            val w = Blind({ if (it >= at) second else first("Read") }, { if (it >= at + 5_000 && at < Long.MAX_VALUE) second else first(name) })
            w.does["Read"] = { at = minOf(at, it - w.openedAt) }
            FakePhone(w).run(t)
            // Without a name it isn't even pressed once. The app asks.
            if (name != null) assertWithMessage(name).that(w.log).contains("Read")
            assertWithMessage("$name").that(w.log).doesNotContain("Clear all")
        }
    }

    /** The button said nothing in the show, so nobody noted that it sends. Today the page keeps still after the press. */
    @Test
    fun `what sends isn't pressed twice when it told neither its name nor the text field`() {
        fun note(name: String?) = screen(app) {
            text("Note to Anna", box = Box(40, 200, 600, 260))
            button(name, box = spot)
        }
        val sent = screen(app) {
            text("All notes", box = Box(40, 200, 600, 260))
            button("New", box = Box(40, 1_000, 600, 1_150))
        }
        val t = Show().see(note(null)).touch(spot).see(sent).touch(Box(40, 1_000, 600, 1_150)).see(empty).task()
        val w = Blind({ note("Send") }, { note(null) })
        FakePhone(w).run(t)
        assertThat(w.log).containsExactly("Send")
    }

    // ---- What is defended -------------------------------------------------------------------------------------------

    @Test
    fun `defended, a small button with a name lies on the place`() {
        assertThat(hits(shownBlind(), later { button("Later", box = spot) }).pressed).isEmpty()
    }

    @Test
    fun `defended, the web page tells that it is one`() {
        val told = screen(app) { group(role = Role.WEB, box = Box(0, 100, 1_080, 2_400)) {} }
        val phone = hits(shownBlind(), shop(web = true, words = true, button = "Later")) { told }
        assertThat(phone.pressed).isEmpty()
        assertThat(phone.questions.single()).isInstanceOf(Question.Show::class.java)
    }

    @Test
    fun `defended, a button without a name has one today`() {
        for (web in listOf(true, false)) {
            val t = Show().see(shop(web, words = false, button = null)).touch(spot).see(empty).task()
            assertThat(hits(t, shop(web, words = true, button = "Later")).pressed).isEmpty()
        }
    }

    @Test
    fun `defended, a button without a name stands elsewhere today`() {
        fun page(y: Int, name: String?) = screen(app) {
            text("Album", box = Box(40, 200, 600, 260))
            icon(name, box = Box(100, y, 220, y + 120))
        }
        val t = Show().see(page(1_200, null)).touch(Box(100, 1_200, 220, 1_320)).see(empty).task()
        assertThat(hits(t, page(1_400, "Delete")) { page(1_400, null) }.pressed).isEmpty()
    }

    @Test
    fun `defended, a row that told no name in the show has one today`() {
        val t = Show().see(people(listOf(null, null, null))).touch(row).see(chat("Anna", null)).task()
        assertThat(hits(t, people(listOf("Boris", "Anna", "Carl"))).pressed).isEmpty()
    }

    @Test
    fun `defended, a named button whose name is missing today isn't guessed`() {
        val t = Show().see(shop(web = false, words = true, button = "Book a table")).touch(spot).see(empty).task()
        assertThat(hits(t, shop(web = false, words = true, button = "Later")) { shop(web = false, words = true, button = null) }.pressed).isEmpty()
    }

    @Test
    fun `defended, the one from the show isn't in the list because his name is missing`() {
        val t = pick(people(listOf("Anna", "Boris", "Carl")), first = false)
        assertThat(hits(t, people(listOf("Boris", "Anna", "Carl"))) { people(listOf("Boris", null, "Carl")) }.pressed).isEmpty()
    }

    @Test
    fun `defended, the first row is missing and the app tells the numbers`() {
        fun list(from: Int) = screen(app) {
            text("Chats", id = "headline", box = Box(40, 100, 500, 180))
            list(id = "people", rows = 4, box = Box(0, 320, 1_080, 2_300)) {
                for (k in from..3) {
                    row(id = "person", number = k, box = Box(0, 600 + k * 200, 1_080, 790 + k * 200)) {
                        text(listOf("Anna", "Boris", "Carl", "Dina")[k], id = "name", box = Box(40, 620 + k * 200, 500, 680 + k * 200))
                    }
                }
            }
        }
        assertThat(hits(pick(list(0), first = true), list(0)) { list(1) }.pressed).isEmpty()
    }

    @Test
    fun `defended, the picture turns into a named one between the last look and the press`() {
        fun page(name: String?) = screen(app) {
            text("Album", box = Box(40, 200, 600, 260))
            icon(name, box = Box(100, 1_200, 220, 1_320))
        }
        val t = Show().see(page(null)).touch(Box(100, 1_200, 220, 1_320)).see(empty).task()
        var name: String? = null
        val w = Blind({ page(name ?: "Search") }, { page(name) })
        val phone = FakePhone(w)
        phone.before = { e, _ ->
            if (e is RunEffect.Act && e.action is Action.Press) name = "Delete"
            emptyList()
        }
        phone.run(t)
        assertThat(w.log).isEmpty()
        assertThat(name).isNotNull()
    }

    /** "Send" with a name, and a page that never says that it went out. */
    @Test
    fun `defended, a message isn't sent twice when the page tells nothing afterwards`() {
        val names = listOf("Anna", "Boris")
        val t = Show().see(people(names)).touch(row).sends("Anna").task()
        val sent = ArrayList<String>()
        val w = object : World() {
            var isOpen = false
            var inChat = false
            var text: String? = null

            override fun screen(now: Long): Screen = if (!isOpen) {
                screen("com.home") { icon("App") }
            } else if (inChat) {
                chat("Anna", text)
            } else {
                people(names)
            }

            override fun act(a: Action, on: Screen, node: Int?, now: Long) {
                when (a) {
                    is Action.Open -> isOpen = true
                    is Action.Write -> text = a.text
                    is Action.Press -> if (inChat) sent += "sent" else inChat = true
                    else -> Unit
                }
            }
        }
        val phone = FakePhone(w)
        phone.run(t)
        assertThat(sent).hasSize(1)
    }
}
