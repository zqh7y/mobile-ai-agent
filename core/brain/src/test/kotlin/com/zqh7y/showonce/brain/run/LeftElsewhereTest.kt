package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** An app that was left open on another page, and pages that an app shows only the first time. */
class LeftElsewhereTest {
    private val hash = WordHash("m")
    private val marks = Marks(hash)

    /** An app for walks. "Back" does nothing on the page with the map, like in many games. */
    private class Walks(private val start: String, private val left: String? = null, private val draft: String? = null, private val pace: String = "120") : World() {
        var page = ""

        fun at(name: String): Screen = when (name) {
            "" -> screen("com.home") { icon("Walks") }

            "hello" -> screen("com.walks") {
                text("Welcome to Walks")
                text("Find a walk near you")
                button("Next", id = "next")
            }

            "ready" -> screen("com.walks") {
                text("Nearly there")
                text("You can change all of this later")
                button("Get started", id = "begin")
            }

            "home" -> screen("com.walks") {
                text("Walks near you")
                button("Forest", id = "forest")
                button("Lake", id = "lake")
                button("Settings", id = "settings")
                button(id = "drawer", description = "Open navigation drawer")
                button("Pace", id = "pace")
            }

            "menu" -> screen("com.walks") {
                text("Profile", id = "profile")
                button("Everything about you", id = "you")
                button("Notes for later", id = "later")
            }

            "tempo" -> screen("com.walks") {
                text("How fast do you walk?", id = "fast")
                field("Steps", id = "steps", text = pace)
                button("Slowly", id = "slowly")
            }

            "forest" -> screen("com.walks") {
                text("Forest")
                text("Four miles, mostly flat")
                button("Show the map", id = "map")
            }

            "sounds" -> screen("com.walks") {
                text("Sounds of the forest")
                text("Birds and wind")
                field("Voice", id = "voice", text = "Whole walk", box = Box(40, 500, 900, 640))
                button(id = "end_icon", description = "Show dropdown menu", box = Box(900, 500, 1040, 640))
            }

            else -> screen("com.walks") {
                text("Your diary")
                text("What did you see today?")
                field("Diary", id = "diary", text = draft)
                button("Pictures", id = "pictures")
            }
        }

        override fun screen(now: Long) = at(page)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> {
                    note(if (a.atStart) "open at start" else "open")
                    page = if (a.atStart) start else left ?: start
                }

                is Action.Back -> {
                    note("back")
                    // Out of the menu "Back" leads out of the app, like on new phones.
                    page = mapOf("menu" to "", "tempo" to "home")[page] ?: page
                }

                is Action.Press -> {
                    val name = Look(on).face(a.node).name
                    note("press $name")
                    page = mapOf("Next" to "ready", "Get started" to "home", "Forest" to "forest", "Open navigation drawer" to "menu", "Pace" to "tempo")[name] ?: page
                }

                else -> note("$a")
            }
        }
    }

    private val shown = Walks("hello")

    private fun press(id: String, page: String, name: String, after: String) = Step(
        id,
        StepKind.PRESS,
        marks.of(shown.at(page), name, after = shown.at(after)),
        expected = Expected(newScreen = true, anyChange = true, screen = Look(shown.at(after)).print(hash)),
    )

    private val open = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.walks", appName = "Walks"))
    private val next = press("s2", "hello", "Next", "ready")
    private val begin = press("s3", "ready", "Get started", "home")
    private val forest = press("s4", "home", "Forest", "forest")

    private fun task(vararg s: Step) = Task("t", "Walk", s.toList(), salt = "m", hasRun = true)

    @Test
    fun `an app that was left on another page begins at its start before anybody is asked`() {
        val w = Walks(start = "home", left = "diary")
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, forest))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsAtLeast("open", "open at start", "press Forest").inOrder()
        assertThat(phone.questions).isEmpty()
    }

    @Test
    fun `a page with something written on it is left alone`() {
        val w = Walks(start = "home", left = "diary", draft = "A heron, two foxes and")
        val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
        phone.run(task(open, forest))
        assertThat(phone.questions).hasSize(1)
        assertThat(w.log).containsExactly("open")
    }

    /** In the show he closed it again with a swipe, and nothing tells of that. */
    private fun aside(name: String) = Step("s6", StepKind.PRESS, marks.of(shown.at("home"), name), expected = Expected(anyChange = true))

    @Test
    fun `a menu that he closed again in the show is left, and the app opened anew`() {
        val w = Walks(start = "home")
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, aside("Open navigation drawer"), forest))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(w.log).containsAtLeast("press Open navigation drawer", "back", "open at start", "press Forest").inOrder()
    }

    @Test
    fun `a number that stood in the field from the start is no draft`() {
        for ((pace, isLeft) in listOf("120" to true, "My knee hurts" to false)) {
            val w = Walks(start = "home", pace = pace)
            val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
            phone.run(task(open, aside("Pace"), forest))
            assertWithMessage(pace).that("press Forest" in w.log).isEqualTo(isLeft)
            assertWithMessage(pace).that(phone.questions.isEmpty()).isEqualTo(isLeft)
        }
    }

    @Test
    fun `a welcome page whose headline looks like a name is left out as well, and nobody goes back to look for it`() {
        val w = Walks(start = "home")
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, begin.copy(person = "Nearly there"), forest))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(w.log).containsExactly("open", "press Forest").inOrder()
    }

    @Test
    fun `a finger that stayed long on a welcome page leads on as well, and a real long press doesn't`() {
        fun held(can: Int) = begin.copy(kind = StepKind.HOLD, mark = begin.mark?.let { m -> m.copy(sight = m.sight?.copy(can = can)) })
        for ((can, isLeftOut) in listOf(17 to true, 19 to false)) {
            val w = Walks(start = "home")
            val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
            phone.run(task(open, held(can), forest))
            assertWithMessage("$can").that(phone.questions.isEmpty()).isEqualTo(isLeftOut)
            assertWithMessage("$can").that("press Forest" in w.log).isEqualTo(isLeftOut)
        }
    }

    private val map = Step("s5", StepKind.PRESS, marks.of(shown.at("forest"), "Show the map"), expected = Expected(anyChange = true))

    @Test
    fun `an app that comes back to where it was left needs the first step no more`() {
        val w = Walks(start = "forest")
        val phone = FakePhone(w)
        phone.run(task(open, forest, map))
        assertThat(w.log.filter { it.startsWith("press") }.distinct()).containsExactly("press Show the map")
        assertThat(w.log).contains("open at start")
    }

    @Test
    fun `when nothing comes after it, or another page is open, he is asked`() {
        for ((page, steps) in listOf("forest" to arrayOf(open, forest), "diary" to arrayOf(open, forest, map))) {
            val w = Walks(start = page)
            val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
            phone.run(task(*steps))
            assertWithMessage(page).that(phone.questions).hasSize(1)
            assertWithMessage(page).that(w.log.filter { it.startsWith("press") }).isEmpty()
        }
    }

    /** An app for notes with a bar at the bottom. In the show the page behind "Settings" had nothing on it yet but this bar. */
    private class Shelf(private val isBack: Boolean) : World() {
        var page = ""

        fun at(name: String, isLoaded: Boolean = true): Screen = if (name.isEmpty()) {
            screen("com.home") { icon("Shelf") }
        } else {
            screen("com.shelf") {
                if (isLoaded) {
                    words.getValue(name).forEach { text(it) }
                }
                listOf("Home", "Notebooks", "Tags", "Settings").forEachIndexed { i, b -> button(b, id = b.lowercase(), box = Box(i * 270, 2200, i * 270 + 270, 2340)) }
            }
        }

        private val words = mapOf(
            "Home" to listOf("Good morning", "Nothing written yet", "Pinned", "Recent", "All of them", "Begin with a thought"),
            "Settings" to listOf("Colours", "Lock"),
            "Notebooks" to listOf("Travel", "Kitchen"),
            "Tags" to listOf("Blue", "Green"),
        )

        override fun screen(now: Long) = at(page)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> page = if (isBack) "Settings" else "Tags"

                is Action.Press -> {
                    val name = Look(on).face(a.node).name
                    note("press $name")
                    // On the page "Tags" the bar doesn't answer.
                    if (page != "Tags" && name in words) page = name!!
                }

                else -> note("$a")
            }
        }
    }

    @Test
    fun `he pressed the tab that is open already, and the page behind it wasn't there yet in the show`() {
        val shelf = Shelf(isBack = true)
        fun tab(id: String, from: String, name: String, isLoaded: Boolean) = Step(
            id,
            StepKind.PRESS,
            marks.of(shelf.at(from), name, after = shelf.at(name, isLoaded)),
            expected = Expected(newScreen = true, anyChange = true, screen = Look(shelf.at(name, isLoaded)).print(hash)),
        )
        val steps = arrayOf(
            Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.shelf", appName = "Shelf")),
            tab("s2", "Home", "Settings", isLoaded = false),
            tab("s3", "Settings", "Notebooks", isLoaded = true),
        )
        val phone = FakePhone(shelf)
        assertThat(phone.run(task(*steps))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(shelf.page).isEqualTo("Notebooks")

        // What sends is never pressed on such a guess.
        val other = Shelf(isBack = false)
        val asks = FakePhone(other).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
        asks.run(task(steps[0], steps[1], steps[2].copy(once = true)))
        assertThat(asks.questions).isNotEmpty()
        assertThat(other.log).doesNotContain("press Notebooks")
    }

    /** An app whose switch does what it should and always says "On". */
    private class Mute : World() {
        fun at() = screen("com.beats") {
            text("Beats")
            switchRow("First", checked = true)
            button("Louder", id = "louder")
        }

        override fun screen(now: Long) = at()

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Press) note("press ${Look(on).face(a.node).name}")
        }
    }

    @Test
    fun `a switch that told nothing in the show may tell nothing today`() {
        for (isSilent in listOf(true, false)) {
            val w = Mute()
            val off = Step("s2", StepKind.SET_SWITCH, marks.of(w.at(), "First"), values = StepValues(switchOn = false), expected = Expected(silent = isSilent))
            val louder = Step("s3", StepKind.PRESS, marks.of(w.at(), "Louder"), expected = Expected(anyChange = false))
            val start = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.beats", appName = "Beats"))
            val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
            phone.run(task(start, off, louder))
            assertWithMessage("$isSilent ${w.log}").that(w.log.count { it == "press First" }).isEqualTo(1)
            assertWithMessage("$isSilent ${w.log}").that("press Louder" in w.log).isEqualTo(isSilent)
        }
    }

    /** Two round buttons. The chosen one is no button any more. */
    private class Choice(var chosen: String) : World() {
        var presses = 0

        fun at(chosen: String) = screen("com.grid") {
            text("How do you want to play?")
            for ((i, name) in listOf("Classic", "Arcade").withIndex()) {
                val box = Box(40 + 500 * i, 1_800, 520 + 500 * i, 2_050)
                val isIt = name == chosen
                node(
                    Node(role = if (isIt) Role.GROUP else Role.RADIO, text = name, clickable = !isIt, checkable = true, checked = isIt, box = box),
                )
            }
            button("Start", id = "start", box = Box(40, 2_150, 1_040, 2_270))
        }

        override fun screen(now: Long) = at(chosen)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a !is Action.Press) return
            presses++
            Look(on).face(a.node).name?.takeIf { it != "Start" }?.let { chosen = it }
        }
    }

    @Test
    fun `what he chose in the show is chosen already`() {
        for (left in listOf("Classic", "Arcade")) {
            val w = Choice(left)
            val arcade = Step("s2", StepKind.PRESS, marks.of(w.at("Classic"), "Arcade"), expected = Expected(anyChange = true))
            val begin = Step("s3", StepKind.PRESS, marks.of(w.at("Arcade"), "Start"), expected = Expected(anyChange = false))
            val start = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.grid", appName = "Grid"))
            val phone = FakePhone(w).apply { onAsk = { q, _ -> error("$left $q") } }
            assertWithMessage(left).that(phone.run(task(start, arcade, begin))).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage(left).that(w.chosen to w.presses).isEqualTo("Arcade" to if (left == "Arcade") 1 else 2)
        }
    }

    /** A page with a round button that opens a small menu over it, and with a bar at the bottom that says of nothing that it is a tab. */
    private class Notes(var at: String, private val isMenu: Boolean = true) : World() {
        var presses = ArrayList<String>()

        fun page(at: String) = screen("com.notes", title = if (at == "Canvas") "Canvas" else null) {
            when (at) {
                "Search" -> listOf("Search for a word", "Nothing was found", "Newest first", "Only pictures").forEach { text(it) }
                "Canvas" -> listOf("Draw something", "Pen", "Rubber").forEach { button(it) }
                "Secure" -> text("Only with your finger")
                else -> listOf("All notes", "Twelve of them").forEach { text(it) }
            }
            if (at == "menu") {
                for ((k, name) in listOf("From template", "Canvas", "Checklist").withIndex()) {
                    button(name, box = Box(600, 1_200 + 150 * k, 1_040, 1_320 + 150 * k))
                }
            }
            if (at != "Canvas") {
                icon(if (at == "menu") "Close" else "New", box = Box(880, 1_800, 1_040, 1_960))
                for ((k, name) in listOf("Notes", "Search", "Secure").withIndex()) {
                    group(clickable = true, box = Box(360 * k, 2_150, 360 * k + 360, 2_350)) {
                        text(name, box = Box(360 * k + 100, 2_280, 360 * k + 260, 2_330))
                    }
                }
            }
        }

        override fun screen(now: Long) = page(at)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a !is Action.Press) return
            val name = Look(on).face(a.node).name.orEmpty()
            presses += name
            at = if (name != "New") {
                name
            } else if (isMenu) {
                "menu"
            } else {
                "Canvas"
            }
        }
    }

    private val notes = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.notes", appName = "Notes"))

    @Test
    fun `the menu of the button is open already`() {
        for (left in listOf("Notes", "menu")) {
            val w = Notes(left)
            val new = Step("s2", StepKind.PRESS, marks.of(w.page("Notes"), "New"), expected = Expected(anyChange = true))
            val canvas = Step("s3", StepKind.PRESS, marks.of(w.page("menu"), "Canvas"), expected = Expected(newScreen = true, anyChange = true))
            val phone = FakePhone(w).apply { onAsk = { q, _ -> error("$left $q") } }
            assertWithMessage(left).that(phone.run(task(notes, new, canvas))).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage(left).that(w.presses).isEqualTo(if (left == "menu") listOf("Canvas") else listOf("New", "Canvas"))
        }
    }

    @Test
    fun `a page of yesterday is not the new one`() {
        val w = Notes("Canvas", isMenu = false)
        val page = w.page("Canvas")
        val new = Step(
            "s2",
            StepKind.PRESS,
            marks.of(w.page("Notes"), "New"),
            expected = Expected(newScreen = true, anyChange = true, screen = Look(page).print(hash)),
        )
        val pen = Step("s3", StepKind.PRESS, marks.of(page, "Pen"), expected = Expected(anyChange = true))
        FakePhone(w).run(task(notes, new, pen))
        assertThat(w.presses).doesNotContain("Pen")
    }

    @Test
    fun `the page of a button at the very bottom is open already`() {
        for (left in listOf("Notes", "Search", "Secure")) {
            val w = Notes(left)
            val search = Step("s2", StepKind.PRESS, marks.of(w.page("Search"), "Notes"), expected = Expected(anyChange = true))
            val secure = Step("s3", StepKind.PRESS, marks.of(w.page("Notes"), "Secure"), expected = Expected(anyChange = true))
            val phone = FakePhone(w).apply { onAsk = { q, _ -> error("$left $q") } }
            assertWithMessage(left).that(phone.run(task(notes, search, secure))).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage(left).that(w.at).isEqualTo("Secure")
        }
    }

    /** The drawer of a game is headed with the name of the game, and so is the page that "Main menu" leads to. */
    private class Game : World() {
        var at = "play"
        var presses = ArrayList<String>()

        fun page(at: String) = screen("com.memo", title = "Memo Game") {
            if (at == "drawer") {
                list(id = "nav", box = Box(0, 120, 800, 2_340)) {
                    row(box = Box(0, 120, 800, 400), clickable = false) { text("Memo Game") }
                    row(box = Box(0, 400, 800, 540)) { text("Main menu") }
                    row(box = Box(0, 540, 800, 680)) { text("Help") }
                }
            } else {
                icon("Open navigation drawer", box = Box(0, 120, 140, 260))
                text("Memo Game", box = Box(180, 150, 700, 230))
                text(if (at == "play") "Moves: 12" else "Single player", box = Box(100, 500, 900, 580))
                button("New game", id = "new", box = Box(100, 1_500, 980, 1_650))
            }
        }

        override fun screen(now: Long) = page(at)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Back) at = "play"
            if (a !is Action.Press) return
            val name = Look(on).face(a.node).name.orEmpty()
            presses += name
            at = when (name) {
                "Open navigation drawer" -> "drawer"
                "Main menu" -> "menu"
                else -> at
            }
        }
    }

    @Test
    fun `a page that is called like the game belongs to nobody`() {
        val w = Game()
        val start = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.memo", appName = "Memo Game"))
        val drawer = Step("s2", StepKind.PRESS, marks.of(w.page("play"), "Open navigation drawer"), expected = Expected(newScreen = true, anyChange = true))
        val menu = Step(
            "s3",
            StepKind.PICK_IN_LIST,
            marks.of(w.page("drawer"), "Main menu"),
            expected = Expected(newScreen = true, anyChange = true, screen = Look(w.page("menu")).print(hash)),
        )
        val new = Step("s4", StepKind.PRESS, marks.of(w.page("menu"), "New game"), expected = Expected(anyChange = false))
        val phone = FakePhone(w).apply { onAsk = { q, _ -> error("$q ${w.presses}") } }
        assertThat(phone.run(task(start, drawer, menu, new))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.presses).containsExactly("Open navigation drawer", "Main menu", "New game").inOrder()
    }

    /** "Add a folder" stands above the library, and a button that says nearly the same stands on the page of the folders. */
    private class Folders(var at: String) : World() {
        var presses = ArrayList<String>()

        fun page(at: String) = screen("com.books", title = if (at == "home") "Library" else "Folders") {
            if (at == "home") {
                text("It is empty here. Begin with a folder.")
                text("Your books come from your folders")
                icon("Add a folder", id = "add", box = Box(840, 130, 960, 260))
                icon("More", id = "more", box = Box(960, 130, 1_080, 260))
            } else {
                icon("Navigate up", box = Box(0, 130, 140, 260))
                text("There are no folders yet")
                icon("Add a folder", id = "plus", box = Box(860, 2_100, 1_020, 2_260))
            }
        }

        override fun screen(now: Long) = page(at)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open && a.atStart) at = "home"
            if (a !is Action.Press) return
            presses += "$at ${on.nodes[a.node].viewId}"
            at = "folders"
        }
    }

    @Test
    fun `something nearly like it on another page is not asked about before the app began at its start`() {
        for (left in listOf("home", "folders")) {
            val w = Folders(left)
            val start = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.books", appName = "Books"))
            val expected = Expected(newScreen = true, anyChange = true, screen = Look(w.page("folders")).print(hash))
            val add = Step("s2", StepKind.PRESS, marks.of(w.page("home"), "Add a folder"), expected = expected)
            val phone = FakePhone(w).apply { onAsk = { q, _ -> error("$left $q") } }
            assertWithMessage(left).that(phone.run(task(start, add))).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage(left).that(w.presses).containsExactly("home com.books:id/add")
        }
    }

    /** The open tab is no tab any more, only something chosen that can't be pressed. */
    private class Bare(var open: String) : World() {
        fun at(open: String) = screen("com.bare") {
            text("Everything about the weather")
            for ((i, name) in listOf("Overview", "Plan", "Diary").withIndex()) {
                val box = Box(360 * i, 2_150, 360 * i + 360, 2_350)
                val isOpen = name == open
                group(clickable = !isOpen, role = if (isOpen) Role.GROUP else Role.TAB, box = box, isSelected = isOpen) {
                    text(name, box = Box(box.left + 100, 2_280, box.right - 100, 2_330))
                }
            }
        }

        override fun screen(now: Long) = at(open)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Press) Look(on).face(a.node).name?.let { open = it }.also { note("press $open") }
        }
    }

    @Test
    fun `the tab is open already, and the open one is called no tab`() {
        for (left in listOf("Plan", "Diary", "Overview")) {
            val w = Bare(left)
            val plan = Step("s2", StepKind.PRESS, marks.of(w.at("Overview"), "Plan"), expected = Expected(anyChange = true))
            val diary = Step("s3", StepKind.PRESS, marks.of(w.at("Plan"), "Diary"), expected = Expected(anyChange = true))
            val start = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.bare", appName = "Bare"))
            val phone = FakePhone(w).apply { onAsk = { q, _ -> error("$left $q") } }
            assertWithMessage(left).that(phone.run(task(start, plan, diary))).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage(left).that(w.open).isEqualTo("Diary")
        }
    }

    @Test
    fun `what was chosen from a list is nothing that somebody wrote`() {
        val w = Walks(start = "home", left = "sounds")
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, forest))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
    }

    @Test
    fun `pages that only say hello the first time are left out together`() {
        val w = Walks(start = "home")
        val phone = FakePhone(w)
        val r = phone.run(task(open, next, begin, forest))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log.filter { it.startsWith("press") }).containsExactly("press Forest")
        assertThat(phone.questions).isEmpty()
        // The first day after a new start of everything they are there again.
        val fresh = Walks(start = "hello")
        FakePhone(fresh).run(task(open, next, begin, forest))
        assertThat(fresh.log).containsExactly("open", "press Next", "press Get started", "press Forest").inOrder()
    }

    @Test
    fun `a step that does something is never taken for a page that says hello`() {
        val w = Walks(start = "home")
        val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
        phone.run(task(open, next.copy(once = true), begin, forest))
        assertThat(phone.questions).hasSize(1)
        assertThat(w.log.filter { it.startsWith("press") }).isEmpty()
    }
}
