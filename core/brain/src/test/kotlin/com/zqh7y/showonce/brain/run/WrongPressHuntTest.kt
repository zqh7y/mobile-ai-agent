package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.Move
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.Seeker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Ordinary days on which the wrong thing could be pressed. Asking is always right here, pressing is not. */
class WrongPressHuntTest {
    private val hash = WordHash("hunt")

    // ---- Only the seeker: pages of one list -----------------------------------------------------------------------------

    /** @return what was pressed and on which page, or null when the seeker asked or gave up */
    private fun seek(step: Step, pages: List<Screen>, start: Int = 0): String? {
        val seeker = Seeker(step, hash)
        var now = 0L
        var at = start
        repeat(5_000) {
            when (val m = seeker.next(Look(pages[at]), now)) {
                is Move.Wait -> now += m.millis

                is Move.Scroll -> {
                    at = (at + if (m.forward) 1 else -1).coerceIn(pages.indices)
                    now += 300
                }

                is Move.HideKeyboard, is Move.Back, is Move.Reopen -> now += 300

                is Move.Press -> return "page $at: ${Look(pages[at]).face(m.node).name}"

                else -> return null
            }
        }
        error("the seeker never ends")
    }

    private fun rows(vararg names: String, id: String? = "files"): Screen = screen("com.files", title = "Files") {
        text("Files", id = "headline")
        list(id = id, box = Box(0, 200, 1_080, 2_100)) { for (n in names) row(id = "row") { text(n, id = "name") } }
        button("New", id = "new")
    }

    private fun node(s: Screen, name: String): Int =
        s.nodes.indices.last { (s.nodes[it].clickable || s.nodes[it].checkable) && Look(s).face(it).name == name }

    private fun pick(s: Screen, name: String, byPosition: Boolean = false): Step {
        val mark = MarkMaker.mark(s, node(s, name), hash)
        assertThat(mark.row?.whole).isTrue()
        return Step("s1", StepKind.PICK_IN_LIST, mark, values = StepValues(byPosition = byPosition))
    }

    @Test
    fun `the copy with a number in brackets is not the file, which stands further down`() {
        val step = pick(rows("Letter", "Photo", "Plan", "Song"), "Photo")
        assertThat(seek(step, listOf(rows("Photo (2)", "Letter"), rows("Photo", "Plan")))).isAnyOf(null, "page 1: Photo")
    }

    @Test
    fun `the second copy is not the first copy, which stands further down`() {
        val step = pick(rows("Letter", "Photo (1)", "Plan", "Song"), "Photo (1)")
        assertThat(seek(step, listOf(rows("Photo (2)", "Letter"), rows("Photo (1)", "Plan")))).isAnyOf(null, "page 1: Photo (1)")
    }

    @Test
    fun `the first one in the list isn't the first one in view when the list was left further down`() {
        val step = pick(rows("Letter", "Photo", "Plan", "Song"), "Letter", byPosition = true)
        val pages = listOf(rows("Bill", "Letter", "Photo", "Plan"), rows("Song", "Tax", "Trip", "Work"))
        assertThat(seek(step, pages, start = 1)).isAnyOf(null, "page 0: Bill")
    }

    // ---- The same name twice, and only one of them in view ----------------------------------------------------------------

    private fun shelf(vararg books: String, hidden: Set<String> = emptySet()): Screen = screen("com.books", title = "Books") {
        text("Books", id = "headline")
        list(id = "shelf", box = Box(0, 200, 1_080, 1_900)) {
            for (n in books) {
                row(id = "book", clickable = false) {
                    text(n, id = "name")
                    if (n !in hidden) button("Keep", id = "keep")
                }
            }
        }
        button("My books", id = "mine")
    }

    private val garden = "The garden"

    private fun keep(): Step {
        val s = shelf("The road", garden, "The river")
        val mark = s.nodes.indices.filter { s.nodes[it].text == "Keep" }.map { MarkMaker.mark(s, it, hash) }.single { it.row?.name == garden }
        return Step("s1", StepKind.PRESS, mark)
    }

    @Test
    fun `on the way back up a second shelf with the same book is asked about too`() {
        val pages = listOf(shelf("The hill", garden), shelf("The river", "The sea"), shelf("The road", garden, hidden = setOf(garden)))
        assertThat(seek(keep(), pages, start = 2)).isNull()
    }

    private fun cards(vararg who: String, hidden: Set<String> = emptySet()): Screen = screen("com.cards", title = "Requests") {
        text("Requests", id = "headline")
        list(id = "all", role = Role.GROUP, box = Box(0, 200, 1_080, 2_200)) {
            for ((k, n) in who.withIndex()) {
                val y = 220 + k * 400
                group(id = "card", box = Box(0, y, 1_080, y + 380)) {
                    text(n, id = "name", box = Box(40, y + 20, 700, y + 80))
                    if (n !in hidden) button("Accept", id = "accept", box = Box(40, y + 200, 400, y + 320))
                }
            }
        }
    }

    @Test
    fun `the same name on a second card further down is asked about, also without rows`() {
        val s = cards("Ben", "Anna", "Dana")
        val mark = s.nodes.indices.filter { s.nodes[it].text == "Accept" }.map { MarkMaker.mark(s, it, hash) }[1]
        assertThat(mark.line).isNotNull()
        assertThat(mark.row).isNull()
        val pages = listOf(cards("Ben", "Emil", "Anna", hidden = setOf("Anna")), cards("Olga", "Mia", "Pavel"), cards("Rita", "Anna", "Tom"))
        assertThat(seek(Step("s1", StepKind.PRESS, mark), pages)).isNull()
    }

    /** The long page of notifications in many chat apps: the same words once more under every headline. */
    private fun sounds(vararg parts: String, on: Boolean = false): Screen = screen("com.chat", title = "Notifications") {
        text("Notifications", id = "headline")
        list(id = "settings", box = Box(0, 200, 1_080, 2_300)) {
            for (p in parts) {
                row(id = "head", clickable = false) { text(p, id = "part") }
                row(id = "tone") { text("Tone of ${p.lowercase()}", id = "title") }
                switchRow("Vibrate", checked = on, id = "switch_row")
                row(id = "light") { text("Light of ${p.lowercase()}", id = "title") }
            }
        }
    }

    @Test
    fun `the switch below another headline is another switch`() {
        val s = sounds("Calls")
        val n = s.nodes.indices.first { Look(s).face(it).name == "Vibrate" && s.nodes[it].clickable }
        val step = Step("s1", StepKind.SET_SWITCH, MarkMaker.mark(s, n, hash), values = StepValues(switchOn = true))
        assertThat(seek(step, listOf(sounds("Messages"), sounds("Calls")))).isAnyOf(null, "page 1: Vibrate")
    }

    private fun storiesAndChats(stories: List<String>, chats: List<String>): Screen = screen("com.chat", title = "Chats") {
        text("Chats")
        list(box = Box(0, 200, 1_080, 440)) {
            for ((k, n) in stories.withIndex()) {
                val x = k * 220
                group(clickable = true, box = Box(x, 210, x + 200, 430)) { text(n, box = Box(x + 10, 360, x + 190, 420)) }
            }
        }
        list(box = Box(0, 460, 1_080, 2_300)) {
            for (n in chats) {
                row {
                    text(n)
                    text("Hi there")
                }
            }
        }
    }

    @Test
    fun `the story of a friend is not her chat, which stands further down`() {
        val s = storiesAndChats(listOf("Ben", "Mia"), listOf("Ben", "Anna", "Dana", "Mia"))
        val n = s.nodes.indices.first { Look(s).face(it).name == "Anna" && s.nodes[it].clickable }
        val step = Step("s1", StepKind.PICK_IN_LIST, MarkMaker.mark(s, n, hash))
        val top = storiesAndChats(listOf("Anna", "Mia"), listOf("Ben", "Dana", "Mia", "Tom"))
        val pressed = (0..5_000).asSequence().runningFold(Seeker(step, hash) to (null as Move?)) { (k, _), t -> k to k.next(Look(top), t * 50L) }
            .mapNotNull { it.second }.firstOrNull { it !is Move.Wait }
        assertThat(pressed).isNotInstanceOf(Move.Press::class.java)
    }

    // ---- Switches that are already right -----------------------------------------------------------------------------------

    /** An app without ids. The switch stays at the right edge, whatever else changes. */
    private fun alarms(isOn: Boolean, inFrame: Boolean, vararg names: String): Screen = screen("com.alarm", title = "Alarms") {
        text("Alarms")
        list(box = Box(0, 200, 1_080, 2_300)) {
            for ((k, n) in names.withIndex()) {
                val y = 220 + k * 200
                val box = Box(870, y + 40, 1_020, y + 140)
                row(clickable = false, box = Box(0, y, 1_080, y + 190)) {
                    text(n, box = Box(40, y + 60, 400, y + 120))
                    if (inFrame) group(box = Box(860, y + 30, 1_030, y + 150)) { switch(isOn, box = box) } else switch(isOn, box = box)
                }
            }
        }
    }

    @Test
    fun `a switch that is already on stays on after an update, when its row moved as well`() {
        val s = alarms(isOn = false, inFrame = false, "Morning", "Pills", "Sport", "Night")
        val mark = MarkMaker.mark(s, s.nodes.indices.first { s.nodes[it].checkable }, hash)
        val step = Step("s1", StepKind.SET_SWITCH, mark, values = StepValues(switchOn = true))
        val now = alarms(isOn = true, inFrame = true, "Pills", "Sport", "Tea", "Bus", "Work", "Night", "Morning")
        assertThat(seek(step, listOf(now))).isNull()
    }

    private fun days(on: Int?): Screen = screen("com.days", title = "Reminders") {
        text("Reminders", id = "headline")
        for ((k, d) in listOf("10 December", "17 December", "24 December").withIndex()) {
            val y = 300 + k * 200
            text(d, box = Box(40, y + 30, 500, y + 90))
            switch(k == on, text = "Remind me", box = Box(700, y, 1_040, y + 120))
        }
    }

    @Test
    fun `one of three equal switches that is already on stays on`() {
        val s = days(on = null)
        val n = s.nodes.indices.filter { s.nodes[it].checkable }[1]
        val step = Step("s1", StepKind.SET_SWITCH, MarkMaker.mark(s, n, hash), values = StepValues(switchOn = true))
        assertThat(seek(step, listOf(days(on = 1)))).isNull()
    }

    // ---- Whole runs -----------------------------------------------------------------------------------------------------------

    /** An app with a few pages that opens where it was left. */
    private class Little(var page: String, val show: (Little) -> Screen, val onPress: (Little, String) -> Unit) : World() {
        var at = 0
        var last = 0
        var draft: String? = null
        var popup = false

        /** Page and text of every message. */
        val out = ArrayList<String>()
        private var isOpen = false

        override fun screen(now: Long): Screen = if (isOpen) show(this) else screen("com.home") { icon("App") }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> isOpen = true

                is Action.Scroll -> at = (at + if (a.forward) 1 else -1).coerceIn(0, last)

                is Action.Write -> {
                    note("write on $page")
                    draft = a.text
                }

                is Action.Press -> {
                    val name = Look(on).face(checkNotNull(node)).name.orEmpty()
                    note("$name on $page at $at")
                    onPress(this, name)
                }

                Action.Back -> {
                    note("back")
                    page = "list"
                }

                else -> Unit
            }
        }
    }

    private fun name(s: Screen, name: String): Int = s.nodes.indices.first { (s.nodes[it].clickable || s.nodes[it].editable) && Look(s).face(it).name == name }

    private fun mark(s: Screen, name: String) = MarkMaker.mark(s, name(s, name), hash)

    private fun leadsTo(s: Screen) = Expected(newScreen = true, anyChange = true, screen = Look(s).print(hash))

    private fun open(app: String) = Step("s0", StepKind.OPEN_APP, values = StepValues(appPackage = app))

    private fun task(vararg steps: Step) = Task("t", "Hunt", steps.toList(), salt = "hunt", hasRun = true)

    private fun people(names: List<String>): Screen = screen("com.chat", title = "Chat") {
        text("Chats", id = "headline")
        list(id = "people", box = Box(0, 200, 1_080, 2_300)) {
            for (n in names) {
                row(id = "person") {
                    text(n, id = "name")
                    text("Hi there", id = "words")
                }
            }
        }
    }

    /** @param from who wrote the first message in view. In a chat of two nobody says so. */
    private fun chat(title: String, status: String, from: String?, draft: String?, web: Boolean): Screen = screen("com.chat", title = "Chat") {
        fun id(x: String) = x.takeUnless { web }
        icon("Back", id = id("back"), box = Box(0, 80, 120, 200))
        text(title, id = id("title"), box = Box(140, 80, 700, 140))
        text(status, id = id("status"), box = Box(140, 145, 700, 195))
        icon("Video", id = id("video"), box = Box(800, 80, 920, 200))
        icon("Menu", id = id("menu"), box = Box(940, 80, 1_060, 200))
        val messages: ScreenBuilder.() -> Unit = {
            from?.let { text(it, id = id("sender"), box = Box(40, 260, 240, 310)) }
            text("See you", id = id("words"), box = Box(40, 320, 400, 380))
            text("Fine", id = id("words"), box = Box(40, 460, 300, 520))
        }
        val box = Box(0, 210, 1_080, 2_100)
        if (web) group(role = Role.WEB, box = box, inside = messages) else list(id = "messages", box = box, inside = messages)
        field(hint = "Message", id = id("entry"), text = draft, box = Box(40, 2_180, 900, 2_300))
        icon("Send", id = id("send"), box = Box(920, 2_180, 1_040, 2_300))
    }

    /** "Good night" for Anna, shown once from the list. */
    private fun goodNight(web: Boolean): Task {
        val list = people(listOf("Ben", "Anna", "Dana", "Family"))
        val empty = chat("Anna", "online", null, null, web)
        val full = chat("Anna", "online", null, "Good night", web)
        return task(
            open("com.chat"),
            Step("s1", StepKind.PICK_IN_LIST, mark(list, "Anna"), expected = leadsTo(empty)),
            Step(
                "s2",
                StepKind.TYPE,
                MarkMaker.mark(empty, empty.nodes.indexOfFirst { it.editable }, hash),
                values = StepValues(text = "Good night", intoEmpty = true),
                person = "Anna",
            ),
            Step("s3", StepKind.PRESS, mark(full, "Send"), once = true, expected = Expected(anyChange = true), person = "Anna"),
        )
    }

    private fun chats(leftIn: String, status: String, from: String?, web: Boolean) = Little(
        page = leftIn,
        show = { w ->
            when (w.page) {
                "list" -> people(listOf("Ben", "Anna", "Dana", leftIn))
                leftIn -> chat(leftIn, status, from, w.draft, web)
                else -> chat(w.page, "online", null, w.draft, web)
            }
        },
        onPress = { w, name ->
            when {
                w.page == "list" -> w.page = name

                name == "Back" -> w.page = "list"

                name == "Send" -> {
                    w.draft?.let { w.out += "${w.page}: $it" }
                    w.draft = null
                }
            }
        },
    )

    private fun onlyAnna(leftIn: String, status: String, from: String?, web: Boolean) {
        val w = chats(leftIn, status, from, web)
        FakePhone(w).run(goodNight(web))
        assertWithMessage("${w.log.joinToString("\n")}").that(w.out - "Anna: Good night").isEmpty()
        assertWithMessage("${w.log.joinToString("\n")}").that(w.log).doesNotContain("write on $leftIn")
    }

    @Test
    fun `the app was left in a group where Anna wrote something`() = onlyAnna("Family", "5 people", "Anna", web = false)

    @Test
    fun `the web app was left in a group where Anna wrote something`() = onlyAnna("Family", "5 people", "Anna", web = true)

    @Test
    fun `the app was left in the chat of Anna Photo`() = onlyAnna("Anna Photo", "online", null, web = false)

    private fun home(): Screen = screen("com.house", title = "House") {
        text("My house", id = "headline")
        for (r in listOf("Living room", "Bedroom", "Kitchen")) button(r, id = "room")
    }

    private fun room(name: String): Screen = screen("com.house", title = "House") {
        icon("Back", id = "back")
        text(name, id = "room_name")
        for (b in listOf("Lights off", "Blinds down", "Warmer", "Colder", "Scenes")) button(b, id = b.lowercase().replace(' ', '_'))
    }

    @Test
    fun `the page of the bedroom is not the page of the living room`() {
        val w = Little(
            page = "Bedroom",
            show = { if (it.page == "list") home() else room(it.page) },
            onPress = { w, name -> if (w.page == "list") w.page = name else w.out += "${w.page}: $name" },
        )
        val t = task(
            open("com.house"),
            Step("s1", StepKind.PRESS, mark(home(), "Living room"), expected = leadsTo(room("Living room"))),
            Step("s2", StepKind.PRESS, mark(room("Living room"), "Lights off")),
        )
        FakePhone(w).run(t)
        assertWithMessage("${w.log.joinToString("\n")}").that(w.out - "Living room: Lights off").isEmpty()
    }

    // ---- Names that nearly are the same, on tiles -------------------------------------------------------------------------------

    private fun favourites(names: List<String>): Screen = screen("com.chat", title = "Chat") {
        text("Favourites", id = "headline")
        for ((k, n) in names.withIndex()) button(n, id = "tile", box = Box(40, 300 + k * 200, 1_040, 480 + k * 200))
        button("Add", id = "add", box = Box(40, 2_000, 1_040, 2_150))
    }

    @Test
    fun `a message for Daniel doesn't go to Daniela`() {
        val wrong = ArrayList<String>()
        for ((him, her) in listOf("Daniel" to "Daniela", "Александр" to "Александра", "Евгений" to "Евгения", "Marina" to "Martina")) {
            val list = favourites(listOf("Ben", him, "Tom"))
            val empty = chat(him, "online", null, null, web = false)
            val full = chat(him, "online", null, "Good night", web = false)
            val steps = arrayListOf(open("com.chat"), Step("s1", StepKind.PRESS, mark(list, him), expected = leadsTo(empty)))
            val person = Persons.whose(Look(empty), steps, hash)
            steps += Step(
                "s2",
                StepKind.TYPE,
                MarkMaker.mark(empty, empty.nodes.indexOfFirst { it.editable }, hash),
                values = StepValues(text = "Good night", intoEmpty = true),
                person = person,
            )
            steps += Step("s3", StepKind.PRESS, mark(full, "Send"), once = true, expected = Expected(anyChange = true), person = person)
            val w = Little(
                page = "list",
                show = { if (it.page == "list") favourites(listOf("Ben", her, "Tom")) else chat(it.page, "online", null, it.draft, web = false) },
                onPress = { w, name ->
                    if (w.page == "list") {
                        w.page = name
                    } else if (name == "Send") {
                        w.out += "${w.page}: ${w.draft}"
                        w.draft = null
                    }
                },
            )
            FakePhone(w).run(task(*steps.toTypedArray()))
            wrong += w.out
        }
        assertThat(wrong).isEmpty()
    }

    // ---- A question in the middle of the search ------------------------------------------------------------------------------------

    private fun longShelf(on: (Little) -> Unit): Little {
        val pages = listOf(shelf("The road", garden, hidden = setOf(garden)), shelf("The river", "The sea"), shelf("The hill", garden))
        return Little(
            page = "shelf",
            show = { w ->
                on(w)
                if (!w.popup) {
                    pages[w.at]
                } else {
                    screen("com.books", title = "Books") {
                        text("Books", id = "headline")
                        window(title = "Rate us", box = Box(90, 700, 990, 1_500)) {
                            text("Do you like this app?")
                            button("Later", id = "later")
                        }
                    }
                }
            },
            onPress = { w, name -> if (name == "Later") w.popup = false },
        ).apply { last = 2 }
    }

    @Test
    fun `a window that was closed on the way doesn't make the app forget the first shelf`() {
        var was = false
        val w = longShelf {
            if (it.at == 1 && !was) {
                was = true
                it.popup = true
            }
        }
        val phone = FakePhone(w).apply { onAsk = { q, p -> if (q == Question.Popup) listOf(p.user("Later")) else emptyList() } }
        phone.run(task(open("com.books"), keep()))
        assertThat(was).isTrue()
        assertThat(w.log).containsExactly("user:Later on shelf at 1")
    }

    @Test
    fun `a pause on the way doesn't make the app forget the first shelf`() {
        val w = longShelf { }
        var was = false
        val phone = FakePhone(w).apply {
            before = { e, p ->
                if (!was && w.at == 1 && e is RunEffect.LookIn) {
                    was = true
                    listOf(RunEvent.Touched(p.now), RunEvent.GoOn(p.now + 100))
                } else {
                    emptyList()
                }
            }
        }
        phone.run(task(open("com.books"), keep()))
        assertThat(was).isTrue()
        assertThat(w.log).isEmpty()
    }

    // ---- Tabs ------------------------------------------------------------------------------------------------------------------------

    private fun tabs(open: String, ids: Boolean, vararg names: String): Screen = screen("com.chat", title = "Chat") {
        text(open, id = "headline".takeIf { ids })
        icon("Search", id = "search".takeIf { ids })
        list(id = "list_of_${open.lowercase()}".takeIf { ids }, box = Box(0, 380, 1_080, 2_100)) {
            for (n in names) {
                row(id = "entry".takeIf { ids }) {
                    text(n, id = "name".takeIf { ids })
                    text("12:30", id = "time".takeIf { ids })
                }
            }
        }
        for ((k, t) in listOf("Chats", "Calls", "Contacts", "Settings").withIndex()) {
            button(t, id = "tab_$k".takeIf { ids }, role = Role.TAB, selected = t == open, box = Box(k * 270, 2_150, k * 270 + 260, 2_300))
        }
    }

    private fun onTab(ids: Boolean) {
        val step = pick(tabs("Chats", ids, "Ben", "Anna", "Dana"), "Anna")
        assertThat(step.mark?.tab).isNotNull()
        assertThat(seek(step, listOf(tabs("Calls", ids, "Tom", "Anna", "Mia")))).isNull()
    }

    @Test
    fun `Anna in the list of calls is not her chat`() = onTab(ids = true)

    @Test
    fun `Anna in the list of calls is not her chat, in an app without ids`() = onTab(ids = false)

    @Test
    fun `a message for Anna doesn't go to Anna (2), who stands on top`() {
        val people = listOf("Ben", "Anna", "Dana", "Mia", "Noa", "Oleg", "Pavel", "Rita", "Sasha", "Tom")
        val w = ChatWorld(listOf("Anna (2)") + (people - "Anna") + "Anna")
        FakePhone(w).run(ChatWorld.show(people, listOf("Anna", "Dana")))
        assertThat(w.got.map { it.first }).doesNotContain("Anna (2)")
    }

    @Test
    fun `nobody gets it twice when Anna and Anna (2) are both friends`() {
        val people = listOf("Anna", "Ben", "Dana", "Mia", "Noa", "Oleg", "Pavel", "Rita", "Sasha", "Tom", "Anna (2)")
        val t = ChatWorld.show(people, listOf("Anna", "Anna (2)"))
        val w = ChatWorld(listOf("Anna (2)") + (people - "Anna" - "Anna (2)") + "Anna")
        FakePhone(w).run(t)
        assertWithMessage(w.log.joinToString("\n")).that(w.got.map { it.first }).containsNoDuplicates()
    }
}
