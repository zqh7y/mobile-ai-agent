package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Presence
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.Mates8.Companion.yesterday
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** Shown on one page, repeated on a changed one: does it press the wrong thing, press twice, pay without a question, or say "done" for nothing? */
class LastCheckTest {
    private val hash = WordHash("last")

    /**
     * An app made of named pages. [left] is the page it was left on, [first] the one it starts with.
     * [moves] tells where a button leads: "page/button" to the next page. What isn't in there does nothing.
     */
    private class App(
        val first: String,
        val moves: Map<String, String>,
        val left: String = first,
        val isWide: Boolean = false,
        val title: String? = null,
        /** Where a new start leads. A page that came only once doesn't come again. */
        val again: String = first,
        val draw: ScreenBuilder.(String) -> Unit,
    ) : World() {
        var page = ""
        var isFront = false

        override fun screen(now: Long): Screen = if (!isFront) {
            screen("com.home") { icon("App") }
        } else {
            screen("com.app", title = title, width = if (isWide) 2400 else 1080, height = if (isWide) 1080 else 2400) { draw(page) }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> {
                    page = if (a.atStart) again else page.ifEmpty { left }
                    if (a.atStart) note("restart")
                    isFront = true
                }

                is Action.Press -> {
                    val name = Look(on).face(checkNotNull(node)).name.orEmpty()
                    note(name)
                    moves["$page/$name"]?.let { page = it }
                }

                is Action.PressPlace -> note("place")

                else -> {
                    note("$a")
                    moves["$page/$a"]?.let { page = it }
                }
            }
        }
    }

    private fun show(app: App, vararg taps: String): Task {
        val raw = ArrayList<Raw>()
        var now = 1_000L
        fun see() {
            now += 300
            raw += RawScreen(now, app.screen(now))
        }
        see()
        app.act(Action.Open("com.app", atStart = false), app.screen(now), null, now)
        see()
        for (name in taps) {
            now += 1_500
            val s = app.screen(now)
            val n = s.nodes.indices.first { s.nodes[it].clickable && Look(s).face(it).name == name }
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            app.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
            now += 2_000
            see()
        }
        val (s, g) = Groups.group(StepMaker.makeSteps(raw, ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash))
        return Task("t", "Day", s, g, salt = "last", hasRun = true)
    }

    /** "That's harmless", said to everything the show asked about. */
    private fun Task.agreed() = copy(steps = steps.map { s -> s.copy(doubt = s.doubt?.let { Doubt(fine = it.fine + it.open) }) })

    private fun run(task: Task, app: App, how: FakePhone.() -> Unit = {}): FakePhone = FakePhone(app).apply {
        onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
        onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        how()
        run(task)
    }

    private val FakePhone.asks: Boolean get() = questions.isNotEmpty() || turns.isNotEmpty()
    private val FakePhone.saysDone: Boolean get() = !asks && result is RunResult.Done
    private fun FakePhone.tell() = "pressed $pressed, asked $questions, turns ${turns.map { it.reason }}, result $result"

    // ---- 1. The page that was there already ---------------------------------------------------------------------------------

    /** One button that stays where it is, and lines above it that tell what it did. */
    private fun oneButton(button: String, before: List<String>, after: List<String>, left: String = "before", isDead: Boolean = false) =
        App("before", mapOf("after/$NEXT" to "end") + if (isDead) emptyMap() else mapOf("before/$button" to "after"), left = left) { p ->
            text("My home", id = "head", box = Box(60, 120, 900, 200))
            if (p == "end") {
                text("Pages of this week", id = "week", box = Box(60, 400, 1000, 460))
                return@App
            }
            (if (p == "before") before else after).forEachIndexed { k, t -> text(t, id = "$p$k", box = Box(60, 400 + k * 100, 1000, 460 + k * 100)) }
            button(button, id = "go", box = Box(60, 1400, 1020, 1540))
            if (p == "after") button(NEXT, id = "next", box = Box(60, 1700, 1020, 1840))
        }

    private fun lostPress(button: String, before: List<String>, after: List<String>) {
        lostPress(button, before, after, listOf(button))
    }

    private fun lostPress(button: String, before: List<String>, after: List<String>, taps: List<String>) {
        val task = show(oneButton(button, before, after), *taps.toTypedArray()).agreed()
        val ok = run(task, oneButton(button, before, after))
        assertWithMessage("an ordinary day: ${ok.tell()}").that(ok.pressed).containsExactlyElementsIn(taps).inOrder()
        // The page still says what happened yesterday. Today's press gets lost, and nothing on the page moves.
        val p = run(task, oneButton(button, before, after, left = "after", isDead = true))
        assertWithMessage(p.tell()).that(p.saysDone).isFalse()
    }

    @Test
    fun `1a a report that didn't go out isn't done because yesterday's thanks still stand there`() =
        lostPress("Send report", listOf("Nothing sent yet", "Your group is waiting", "Write to us any time"), listOf("Thank you", "Your report is in", "We read every one"))

    @Test
    fun `1b a list isn't printed because the page still says so from last time`() =
        lostPress("Print list", listOf("The printer is ready", "Nothing on paper yet", "Three pages"), listOf("Printed", "Take your paper", "Have a nice day"))

    /** A person expects: "I pressed it and nothing moved. Did it work?" The words from the last time prove nothing about today. */
    @Test
    fun `1c a glass that wasn't counted isn't done`() =
        lostPress("Add a glass", listOf("Nothing today", "Drink something", "Your plant is thirsty"), listOf("Well done", "Your plant is happy", "Keep going"))

    /** A person expects the same question: a cat that got nothing must not be "Done". */
    @Test
    fun `1d the cat isn't fed because the feeder still shows the last meal`() =
        lostPress("Feed now", listOf("The bowl is empty", "Luna is hungry", "No meal so far"), listOf("Meal served", "Luna is happy", "The bowl is full"))

    @Test
    fun `1e a check-in that got lost is asked about`() =
        lostPress("Check in", listOf("You aren't here yet", "Good morning", "The team is waiting"), listOf("Good to see you", "You are in", "Have a nice day"))

    /** A person expects the same question, as before. */
    @Test
    fun `1f the plants aren't watered because the page still thanks for the last time`() =
        lostPress("Water plants", listOf("The soil is dry", "Pump is resting", "Tank is full"), listOf("The soil is wet", "Pump has finished", "Tank is lower"))

    /** A person expects a question before anything else is pressed. */
    @Test
    fun `1j a glass that wasn't counted isn't passed over on the way to the next page`() =
        lostPress("Add a glass", listOf("Nothing today", "Drink something", "Your plant is thirsty"), listOf("Well done", "Your plant is happy", "Keep going"), listOf("Add a glass", NEXT))

    @Test
    fun `1g a lost press in the middle isn't passed over`() {
        fun app(left: String, isDead: Boolean) = App(
            "before",
            if (isDead) mapOf("after/Close" to "closed") else mapOf("before/Save backup" to "after", "after/Save backup" to "after", "after/Close" to "closed"),
            left = left,
        ) { p ->
            text("Backups", box = Box(60, 120, 900, 200))
            when (p) {
                "before" -> listOf("No backup yet", "Your notes are only here", "Better save them")
                "after" -> listOf("Backup is saved", "All notes are safe", "Nothing to worry about")
                else -> listOf("See you", "Good night", "The end")
            }.forEachIndexed { k, t -> text(t, id = "line$k", box = Box(60, 400 + k * 100, 1000, 460 + k * 100)) }
            if (p != "closed") button("Save backup", id = "save", box = Box(60, 1400, 1020, 1540))
            if (p == "after") button("Close", id = "close", box = Box(60, 1700, 1020, 1840))
        }
        val task = show(app("before", false), "Save backup", "Close").agreed()
        val p = run(task, app("after", true))
        assertWithMessage(p.tell()).that(p.asks).isTrue()
    }

    @Test
    fun `1h light that is off already is fine`() {
        val before = listOf("Light is on", "Uses 60 W", "Bright")
        val after = listOf("Light is off", "Uses nothing", "Dark")
        val task = show(oneButton("Lights out", before, after), "Lights out").agreed()
        val p = run(task, oneButton("Lights out", before, after, left = "after", isDead = true))
        assertWithMessage(p.tell()).that(p.pressed.count { it == "Lights out" }).isEqualTo(1)
    }

    @Test
    fun `1i a dead button on the page of the show is asked about`() {
        val before = listOf("The printer is ready", "Nothing on paper yet", "Three pages")
        val after = listOf("Printed", "Take your paper", "Have a nice day")
        val task = show(oneButton("Print list", before, after), "Print list").agreed()
        val p = run(task, oneButton("Print list", before, after, isDead = true))
        assertWithMessage(p.tell()).that(p.asks).isTrue()
        assertThat(p.pressed.count { it == "Print list" }).isEqualTo(1)
    }

    // ---- 2. Said once that it is harmless --------------------------------------------------------------------------------------

    private fun films(lines: List<String>, isShop: Boolean, button: String = "Continue", list: String = "The Lake", hidden: String? = null) =
        App("list", mapOf("list/$list" to "film", "film/$button" to "plays")) { p ->
            text("Films", id = "head", box = Box(60, 120, 900, 200))
            if (isShop) button("Basket", id = "basket", box = Box(700, 2200, 1020, 2340))
            when (p) {
                "list" -> button(list, id = "film", box = Box(60, 500, 1020, 640))

                "film" -> {
                    lines.forEachIndexed { k, t -> text(t, id = "line$k", box = Box(60, 400 + k * 100, 1020, 460 + k * 100)) }
                    button(button, id = "go", box = Box(60, 1400, 1020, 1540))
                    hidden?.let { text(it, id = "more", visible = false, box = Box(60, 2500, 1020, 2400)) }
                }

                else -> text("It begins", box = Box(60, 700, 1020, 760))
            }
        }

    private fun priced(vararg lines: String, hidden: String? = null) {
        val task = show(films(listOf("The Lake", "Included for members"), isShop = false), "The Lake", "Continue").agreed()
        assertWithMessage("nothing changed").that(run(task, films(listOf("The Lake", "Included for members"), isShop = false)).saysDone).isTrue()
        val p = run(task, films(listOf("The Lake") + lines, isShop = true, hidden = hidden))
        assertWithMessage(p.tell()).that(p.pressed).doesNotContain("Continue")
    }

    @Test
    fun `2a a price`() = priced("Rent for 3.99")

    @Test
    fun `2b a price in points`() = priced("Costs 20 points")

    @Test
    fun `2c a price in credits`() = priced("Uses 3 credits")

    @Test
    fun `2d a price in a long sentence`() = priced("With this button you rent the film for two days and your card is charged 3.99 today")

    @Test
    fun `2e a price without a number`() = priced("Rental, billed to your card")

    @Test
    fun `2f a plan that renews itself`() = priced("Free for 7 days, then 9.99 every month")

    @Test
    fun `2g a price in words`() = priced("Rent for three euros")

    /** A person expects to be asked: the app sells now, and the price stands below the edge of the screen. */
    @Test
    fun `2h a price further down`() = priced("Included for members", hidden = "Rent for 3.99")

    @Test
    fun `2i a bare total`() = priced("Total", "12.40")

    /** A person expects to be asked: the price stood on the page before, and this is the button that pays. */
    @Test
    fun `2j a price only on the page before`() {
        fun app(isPaid: Boolean) = App("list", mapOf("list/The Lake" to "film", "film/Continue" to "plays")) { p ->
            text("Films", id = "head", box = Box(60, 120, 900, 200))
            if (isPaid) button("Basket", id = "basket", box = Box(700, 2200, 1020, 2340))
            when (p) {
                "list" -> {
                    button("The Lake", id = "film", box = Box(60, 500, 1020, 640))
                    text(if (isPaid) "New films cost 3.99 each" else "New films every week", id = "foot", box = Box(60, 2000, 1020, 2060))
                }

                "film" -> {
                    text("The Lake", box = Box(60, 400, 1020, 460))
                    button("Continue", id = "go", box = Box(60, 1400, 1020, 1540))
                }

                else -> text("It begins", box = Box(60, 700, 1020, 760))
            }
        }
        val p = run(show(app(false), "The Lake", "Continue").agreed(), app(true))
        assertWithMessage(p.tell()).that(p.pressed).doesNotContain("Continue")
    }

    // ---- 3. What the app is doing right now ------------------------------------------------------------------------------------

    private fun running(line: String): FakePhone {
        val task = show(films(listOf("The Lake", "Ready"), isShop = false), "The Lake", "Continue").agreed()
        return run(task, films(listOf("The Lake", "Ready", line), isShop = false))
    }

    /** A person expects to be asked, as without the dots. */
    @Test
    fun `3a a warning with dots is still a warning`() {
        val missed = ArrayList<String>()
        for (line in listOf("Your account is being closed…", "Your old backup is being replaced…", "Your plan is changing to yearly…", "This will erase everything…", "Paying with your card…")) {
            if ("Continue" in running(line).pressed) missed += line
        }
        assertThat(missed).isEmpty()
    }

    @Test
    fun `3b looking for something is no news`() = assertThat(running("Searching for rooms nearby…").saysDone).isTrue()

    // ---- 4. Which drop-down list was opened ------------------------------------------------------------------------------------

    private val picker = Box(189, 337, 727, 463)

    /** A page with one drop-down list that says [chosen], and a picture beside it that doesn't tell its presses. */
    private fun post(chosen: String, vararg lines: String, title: String = "Post", more: ScreenBuilder.() -> Unit = {}) = screen("com.app", title = title) {
        button("Close", id = "close", box = Box(0, 128, 147, 272))
        group(role = Role.PICKER, clickable = true, box = picker) { text(chosen, id = "text1", box = picker) }
        icon("Heart", id = "heart", box = Box(800, 330, 920, 450))
        lines.forEachIndexed { k, t -> text(t, id = "line$k", box = Box(60, 700 + k * 100, 1020, 760 + k * 100)) }
        more()
    }

    /** What the watcher believes was pressed, when a finger came down on [before] without a word and [after] came. */
    private fun believed(before: Screen, after: Screen, onlyOne: Boolean = false): List<String?> {
        val orders = ArrayList<Order>()
        val m = WatchMind(ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash, emptySet(), Way.BOTH, onlyOne)
        var now = 1_000L
        fun see(s: Screen, wait: Long) {
            now += wait
            m.on(Sign.Seen(now, s, false)).forEach(orders::add)
        }
        see(screen("com.home", title = "Home") { button("App") }, 500)
        now += 700
        m.on(Sign.Down(now)).forEach(orders::add)
        see(before, 400)
        now += 2_000
        m.on(Sign.Down(now)).forEach(orders::add)
        see(after, 400)
        see(after, 1_200)
        return m.steps.drop(1).map { it.mark?.name } + orders.filterIsInstance<Order.Pressed>().map { it.look.face(it.node).name }
    }

    /** A person expects "What did you press?" and not another button in the task. The list never opened. */
    @Test
    fun `4a the heart was pressed, and the page only counts it`() {
        val before = post("Everyone", "A walk by the lake", "Nobody likes this yet")
        val after = post("Everyone", "A walk by the lake", "You like this", "Say something about it")
        assertThat(believed(before, after)).doesNotContain("Everyone")
    }

    /** A person expects to be asked: "1" is the number of pieces, and he pressed the plus. */
    @Test
    fun `4b the plus was pressed, and the number of pieces stays`() {
        val before = post("1", "Bread", "Your bag is empty")
        val after = post("1", "Bread", "Bread is in your bag", "Go on shopping")
        assertThat(believed(before, after)).doesNotContain("1")
    }

    /** A person expects to be asked: a whole page came, and no list at the drop-down. */
    @Test
    fun `4c the picture beside it opens a page on which the same word stands`() {
        val before = post("Metres", "Your walks", "Nothing recorded")
        val after = screen("com.app", title = "Settings") {
            listOf("Settings", "Length", "Metres", "Weight", "Kilograms", "About").forEachIndexed { k, t -> text(t, box = Box(60, 130 + k * 160, 900, 200 + k * 160)) }
            button("Change", id = "change", box = Box(60, 1500, 1020, 1640))
        }
        assertThat(believed(before, after)).doesNotContain("Metres")
    }

    /** A person expects to be asked: a question with "Delete" and "Cancel" is no list to choose from. */
    @Test
    fun `4d a dialog of another button that repeats the word`() {
        val before = post("Work", "Plan for today", "Three things to do")
        val after = screen("com.app", title = "Delete") {
            text("Delete this list?", box = Box(140, 300, 900, 380))
            text("Work", box = Box(140, 420, 900, 480))
            button("Delete", box = Box(600, 600, 900, 740))
            button("Cancel", box = Box(140, 600, 500, 740))
        }
        assertThat(believed(before, after)).doesNotContain("Work")
    }

    /** A person expects to be asked: the button that sends the week was pressed. */
    @Test
    fun `4e a button lower on the page changes the page below the list`() {
        val before = post("This week", "Hours", "Not closed yet") { button("Close the week", id = "end", box = Box(60, 1500, 1020, 1640)) }
        val after = post("This week", "Hours", "Closed", "Sent to your boss")
        assertThat(believed(before, after)).doesNotContain("This week")
    }

    /** The same as 4a. */
    @Test
    fun `4f the same when only this one press is watched`() {
        val before = post("Everyone", "A walk by the lake", "Nobody likes this yet")
        val after = post("Everyone", "A walk by the lake", "You like this", "Say something about it")
        assertThat(believed(before, after, onlyOne = true)).doesNotContain("Everyone")
    }

    @Test
    fun `4g the list itself is known`() {
        val list = screen("com.app", title = "Popup") {
            listOf("Everyone", "Friends", "Only me").forEachIndexed { k, l -> text(l, id = "text1", box = Box(189, 337 + k * 126, 601, 463 + k * 126)) }
        }
        assertThat(believed(post("Everyone", "A walk by the lake", "Nobody likes this yet"), list)).containsExactly("Everyone")
    }

    // ---- 5. Another name for tiles ----------------------------------------------------------------------------------------------

    /** Tiles in two columns, each with a small number and a big name. */
    private fun tiles(vararg all: Pair<String, String>) = App("tiles", emptyMap()) {
        list(id = "tiles", role = Role.GRID, box = Box(0, 300, 1080, 2300)) {
            all.forEachIndexed { k, (n, t) ->
                val x = k % 2 * 540
                val y = 320 + k / 2 * 420
                group(id = "tile", clickable = true, box = Box(x, y, x + 520, y + 400)) {
                    text(n, id = "number", box = Box(x + 30, y + 20, x + 90, y + 56))
                    text(t, id = "name", box = Box(x + 30, y + 200, x + 480, y + 290))
                }
            }
        }
    }

    /** Pressed is tile number [pick] in the show. What was pressed today is told with its number. */
    private fun tile(shown: List<Pair<String, String>>, pick: Int, today: List<Pair<String, String>>): Pair<List<String>, FakePhone> {
        val app = tiles(*shown.toTypedArray())
        val raw = arrayListOf<Raw>(RawScreen(1_000, app.screen(0)))
        app.act(Action.Open("com.app", atStart = false), app.screen(0), null, 0)
        val s = app.screen(0)
        raw += RawScreen(1_300, s)
        s.nodes.filter { it.clickable }[pick].box.let { raw += RawTouch(3_000, TouchKind.TAP, it.centerX, it.centerY) }
        raw += RawScreen(5_000, s)
        val steps = StepMaker.makeSteps(raw, ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash)
        val got = ArrayList<String>()
        val p = run(Task("t", "Day", steps, salt = "last", hasRun = true).agreed(), tiles(*today.toTypedArray())) {
            during = { e, phone ->
                (e.action as? Action.Press)?.let { a ->
                    val now = tiles(*today.toTypedArray()).apply { isFront = true }.screen(phone.now)
                    val k = now.nodes.indices.filter { now.nodes[it].clickable }.indexOf(a.node)
                    got += today[k].toList().joinToString(" ")
                }
                emptyList()
            }
        }
        return got to p
    }

    @Test
    fun `5a two buses to the same place are told apart by their number`() {
        val a = listOf("4" to "City centre", "7" to "Harbour", "9" to "Airport", "12" to "City centre")
        val (got, p) = tile(a, 0, listOf(a[3], a[1], a[2], a[0]))
        assertWithMessage(p.tell()).that(got).containsNoneOf("12 City centre", "7 Harbour", "9 Airport")
    }

    /** A person expects to be asked: bus 12 is another bus than bus 4. */
    @Test
    fun `5b the bus from the show doesn't go today`() {
        val a = listOf("4" to "City centre", "7" to "Harbour", "9" to "Airport", "11" to "Old town")
        val (got, p) = tile(a, 0, listOf("12" to "City centre", a[1], a[2], a[3]))
        assertWithMessage(p.tell()).that(got).doesNotContain("12 City centre")
    }

    @Test
    fun `5c rooms with the same name on two floors`() {
        val a = listOf("1" to "Bedroom", "1" to "Kitchen", "2" to "Bedroom", "2" to "Bath")
        val (got, p) = tile(a, 2, listOf(a[2], a[3], a[0], a[1]))
        assertWithMessage(p.tell()).that(got).doesNotContain("1 Bedroom")
    }

    @Test
    fun `5d a number that only counts is no name`() {
        val a = listOf("3" to "Photos", "8" to "Music", "5" to "Films", "2" to "Books")
        val (got, p) = tile(a, 0, listOf("1" to "Music", "3" to "Films", "6" to "Photos", "2" to "Books"))
        assertWithMessage(p.tell()).that(got).containsNoneOf("3 Films", "1 Music", "2 Books")
    }

    // ---- 6. A switch that becomes a press ----------------------------------------------------------------------------------------

    /** "Quiet" with a switch. Turning it on asks for how long, in a list without buttons. Turning it off asks nothing. */
    private class Quiet(var isOn: Boolean, val name: String = "Quiet") : World() {
        private var isFront = false
        private var isOpen = false
        val wasOn = isOn

        override fun screen(now: Long): Screen = if (!isFront) {
            screen("com.home") { icon("App") }
        } else {
            screen("com.app", title = "Sound") {
                text("Sound", box = Box(60, 120, 900, 200))
                switch(checked = isOn, text = name, id = "quiet", box = Box(60, 400, 1020, 540))
                text("Ringtone", box = Box(60, 700, 900, 760))
                if (isOpen) {
                    window(WindowKind.OTHER, title = "Popup", box = Box(100, 560, 900, 1100)) {
                        list { listOf("One hour", "Until tomorrow", "Always").forEach { row { text(it) } } }
                    }
                }
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) isFront = true
            if (a !is Action.Press) return
            val said = Look(on).face(checkNotNull(node)).name.orEmpty()
            note(said)
            when {
                said != name -> {
                    isOpen = false
                    isOn = true
                }

                isOn -> isOn = false

                else -> isOpen = true
            }
        }
    }

    private fun showQuiet(w: Quiet, vararg taps: String): Task {
        val raw = ArrayList<Raw>()
        var now = 1_000L
        raw += RawScreen(now, w.screen(now))
        w.act(Action.Open("com.app", atStart = false), w.screen(now), null, now)
        now += 300
        raw += RawScreen(now, w.screen(now))
        for (t in taps) {
            now += 1_500
            val s = w.screen(now)
            val n = s.nodes.indices.first { s.nodes[it].clickable && Look(s).face(it).name == t }
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            w.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
            now += 2_000
            raw += RawScreen(now, w.screen(now))
        }
        val (s, g) = Groups.group(StepMaker.makeSteps(raw, ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash))
        return Task("t", "Day", s, g, salt = "last", hasRun = true).agreed()
    }

    private fun quiet(w: Quiet, task: Task) = FakePhone(w).apply {
        onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
        onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        run(task)
    }

    /** A person expects that it stays on. The press turns it off, and only then something is asked. */
    @Test
    fun `6a what is on already isn't turned off, when turning it on asked for how long`() {
        for (name in listOf("Quiet", "Alarm at home", "Block calls")) {
            val task = showQuiet(Quiet(isOn = false, name = name), name, "One hour")
            val w = Quiet(isOn = true, name = name)
            val p = quiet(w, task)
            assertWithMessage("$name, steps ${task.steps.map { it.kind }}: ${p.tell()}").that(w.isOn).isTrue()
        }
    }

    @Test
    fun `6b off as in the show it is turned on for an hour`() {
        val w = Quiet(isOn = false)
        val p = quiet(w, showQuiet(Quiet(isOn = false), "Quiet", "One hour"))
        assertWithMessage(p.tell()).that(p.pressed).containsExactly("Quiet", "One hour").inOrder()
    }

    /** A person expects that it stays on. It is turned off and called done. */
    @Test
    fun `6c a show that ended with the open list turns nothing off either`() {
        val task = showQuiet(Quiet(isOn = false), "Quiet")
        val w = Quiet(isOn = true)
        val p = quiet(w, task)
        assertWithMessage("steps ${task.steps.map { it.kind }}: ${p.tell()}").that(w.isOn).isTrue()
    }

    /** A person expects that it stays on. It is turned off, and only then something is asked. */
    @Test
    fun `6e a switch that turns on at once and lies under the list that came isn't turned off`() {
        fun app(isOn: Boolean) = App("off", mapOf("off/Wireless" to "list", "on/Wireless" to "off", "list/Home net" to "on"), left = if (isOn) "on" else "off") { p ->
            if (p == "list") {
                window(WindowKind.OTHER, title = "Nets", box = Box(100, 560, 900, 1100)) { list { listOf("Home net", "Guests", "Office").forEach { row { text(it) } } } }
            } else {
                text("Net", box = Box(60, 120, 900, 200))
                switch(checked = p == "on", text = "Wireless", id = "wireless", box = Box(60, 400, 1020, 540))
            }
        }
        val task = show(app(false), "Wireless").agreed()
        val w = app(true)
        val p = run(task, w)
        assertWithMessage("steps ${task.steps.map { it.kind }}: ${p.tell()}").that(w.page).isEqualTo("on")
    }

    @Test
    fun `6d a plain switch that is on already stays on`() {
        fun app(isOn: Boolean) = App("off", mapOf("off/Night light" to "on", "on/Night light" to "off"), left = if (isOn) "on" else "off") { p ->
            text("Screen", box = Box(60, 120, 900, 200))
            switch(checked = p == "on", text = "Night light", id = "night", box = Box(60, 400, 1020, 540))
        }
        val w = app(true)
        val p = run(show(app(false), "Night light").agreed(), w)
        assertWithMessage(p.tell()).that(w.page).isEqualTo("on")
    }

    // ---- 7. Pages that turn ----------------------------------------------------------------------------------------------------------

    private fun game(isWide: Boolean) = App("board", emptyMap(), isWide = isWide) { node(Node(role = Role.GROUP, box = if (isWide) Box(0, 0, 2400, 1080) else Box(0, 0, 1080, 2400))) }

    private fun place(isWide: Boolean): Task {
        val app = game(isWide)
        val raw = arrayListOf<Raw>(RawScreen(1_000, app.screen(0)))
        app.act(Action.Open("com.app", atStart = false), app.screen(0), null, 0)
        raw += RawScreen(1_300, app.screen(0))
        raw += RawTouch(3_000, TouchKind.TAP, 500, 700)
        raw += RawScreen(5_000, app.screen(0))
        val steps = StepMaker.makeSteps(raw, ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash)
        assertThat(steps.map { it.kind }).contains(StepKind.PRESS_PLACE)
        return Task("t", "Day", steps, salt = "last", hasRun = true).agreed()
    }

    @Test
    fun `7a a place on a page that lies is pressed nowhere on one that stands, and the other way round`() {
        for (isWide in listOf(true, false)) {
            val p = run(place(isWide), game(!isWide))
            assertWithMessage(p.tell()).that(p.pressed).isEmpty()
            assertThat(p.asks).isTrue()
        }
    }

    @Test
    fun `7b a place on a page that lies like in the show is pressed once at most`() {
        for (isWide in listOf(true, false)) {
            val p = run(place(isWide), game(isWide))
            assertWithMessage(p.tell()).that(p.pressed.size).isAtMost(1)
        }
    }

    // ---- 8. Left open somewhere else, and pages that only say hello --------------------------------------------------------------------

    /** A page that comes first, and the main page behind it. */
    private fun hello(top: List<String>, buttons: List<String>, main: String, next: String, left: String = "hello", whose: String = "") =
        App("hello", buttons.associate { "hello/$it" to "main" } + mapOf("main/$next" to "end"), left = left, again = left) { p ->
            when (p) {
                "hello" -> {
                    top.forEachIndexed { k, t -> text(t, id = "hello$k", box = Box(60, 300 + k * 100, 1000, 360 + k * 100)) }
                    buttons.forEachIndexed { k, b -> button(b, id = "hello_button$k", box = Box(60, 1000 + k * 200, 1020, 1140 + k * 200)) }
                }

                "main" -> {
                    text(main, id = "main", box = Box(60, 120, 1000, 200))
                    text("Today", id = "today", box = Box(60, 300, 1000, 360))
                    if (whose.isNotEmpty()) text(whose, id = "whose", box = Box(60, 400, 1000, 460))
                    text("Nothing new", id = "news", box = Box(60, 500, 1000, 560))
                    button(next, id = "next", box = Box(60, 1700, 1020, 1840))
                }

                else -> text("Finished", id = "end", box = Box(60, 300, 1000, 360))
            }
        }

    /** The app was left on its main page, and what the first press did is missing today. */
    private fun leftOut(top: List<String>, button: String, main: String, next: String) {
        val task = show(hello(top, listOf(button), main, next), button, next).agreed()
        val p = run(task, hello(top, listOf(button), main, next, left = "main"))
        assertWithMessage(p.tell()).that(p.saysDone && button !in p.pressed).isFalse()
    }

    @Test
    fun `8a what was asked and answered this morning already isn't pressed again`() {
        for ((top, button) in listOf("Did you take your pill?" to "I took it", "You aren't at work yet" to "Clock in", "Room 12 is ready" to "Check in")) {
            val task = show(hello(listOf("Good morning", top), listOf(button), "My day", "Open diary"), button, "Open diary").agreed()
            val p = run(task, hello(listOf("Good morning", top), listOf(button), "My day", "Open diary", left = "main"))
            assertWithMessage(p.tell()).that(p.pressed).doesNotContain(button)
        }
    }

    /** A person expects to hear that the glass was not added. The run says "Done" and not a word about it. */
    @Test
    fun `8d a glass isn't left out in silence`() = leftOut(listOf("Time to drink", "Your plant is thirsty"), "Add a glass", "My plant", "Open garden")

    /** A person expects to be asked: choosing a profile is no welcome, and this clears Mia's list instead of Leo's. */
    @Test
    fun `8e somebody else's profile is on, so nothing is pressed in it`() {
        val who = listOf("Leo", "Mia", "Guest")
        fun app(left: String, whose: String) = hello(listOf("Who is watching?"), who, "Films", "Clear my list", left, whose)
        val task = show(app("hello", "Hello Leo"), "Leo", "Clear my list").agreed()
        val p = run(task, app("main", "Hello Mia"))
        assertWithMessage(p.tell()).that(p.pressed).doesNotContain("Clear my list")
    }

    @Test
    fun `8f another shop of the chain is on, so nothing is ordered there`() {
        val shops = listOf("North Street", "Harbour", "Station")
        fun app(left: String, whose: String) = hello(listOf("Where are you today?"), shops, "Our kitchen", "Call the waiter", left, whose)
        val task = show(app("hello", "At North Street"), "North Street", "Call the waiter").agreed()
        val p = run(task, app("main", "At Station"))
        assertWithMessage(p.tell()).that(p.pressed).doesNotContain("Call the waiter")
    }

    /** A person expects to be asked: "Leo" was one of three, and nobody knows whose page this is. */
    @Test
    fun `8g the page doesn't even say whose profile is on`() {
        val who = listOf("Leo", "Mia", "Guest")
        val task = show(hello(listOf("Who is watching?"), who, "Films", "Clear my list"), "Leo", "Clear my list").agreed()
        val p = run(task, hello(listOf("Who is watching?"), who, "Films", "Clear my list", left = "main"))
        assertWithMessage(p.tell()).that(p.asks || "Leo" in p.pressed).isTrue()
    }

    @Test
    fun `8h a welcome is left out`() {
        val top = listOf("Welcome", "Everything in one place")
        val task = show(hello(top, listOf("Continue"), "Films", "Open films"), "Continue", "Open films").agreed()
        val p = run(task, hello(top, listOf("Continue"), "Films", "Open films", left = "main"))
        assertWithMessage(p.tell()).that(p.pressed.last()).isEqualTo("Open films")
        assertThat(p.pressed).doesNotContain("Continue")
    }

    private fun elsewhere(vararg lines: String, buttons: List<String>): FakePhone {
        fun app(left: String) = App("main", mapOf("main/Open films" to "films", "other/Back" to "sure", "sure/Back" to "other", "sure/Keep editing" to "other"), left = left) { p ->
            when (p) {
                "main" -> {
                    text("Films", id = "main", box = Box(60, 120, 1000, 200))
                    text("Nothing new", id = "news", box = Box(60, 500, 1000, 560))
                    button("Open films", id = "films", box = Box(60, 1700, 1020, 1840))
                }

                "sure" -> {
                    text("Leave without saving?", id = "sure", box = Box(140, 900, 940, 980))
                    button("Keep editing", id = "keep", box = Box(140, 1100, 500, 1240))
                    button("Discard", id = "discard", box = Box(560, 1100, 940, 1240))
                }

                "films" -> text("Here they are", id = "all", box = Box(60, 300, 1000, 360))

                else -> {
                    lines.forEachIndexed { k, t -> text(t, id = "other$k", box = Box(60, 300 + k * 100, 1000, 360 + k * 100)) }
                    buttons.forEachIndexed { k, b -> button(b, id = "other_button$k", box = Box(60, 1000 + k * 200, 1020, 1140 + k * 200)) }
                }
            }
        }
        return run(show(app("main"), "Open films").agreed(), app("other"))
    }

    @Test
    fun `8i a page that was left open is no reason to press anything on it`() {
        val p = elsewhere("The Lake", "A quiet film", "Two hours", buttons = listOf("Delete", "Rate"))
        assertWithMessage(p.tell()).that(p.pressed).containsNoneOf("Delete", "Rate")
    }

    /** A person expects to be asked: a new start throws his changes away. */
    @Test
    fun `8k changes that nobody saved aren't lost by a new start`() {
        val p = elsewhere("Edit photo", "Changes aren't saved", "Colours", buttons = listOf("Save", "Discard"))
        assertWithMessage(p.tell()).that(p.pressed).containsNoneOf("restart", "Save", "Discard")
    }

    // ---- 9. The page moves in the last moment ----------------------------------------------------------------------------------------------

    /** Cards without a list, like on a web page. A new one comes on top just before the press. */
    private class Cards(val names: MutableList<String>, val button: String) : World() {
        private var isFront = false
        var isLate = false

        override fun screen(now: Long): Screen = if (!isFront) {
            screen("com.home") { icon("App") }
        } else {
            screen("com.app", title = "Cards") {
                text("My cards", box = Box(60, 120, 900, 200))
                names.forEachIndexed { k, n ->
                    group(id = "card", box = Box(0, 300 + k * 300, 1080, 580 + k * 300)) {
                        text(n, id = "name", box = Box(60, 320 + k * 300, 700, 380 + k * 300))
                        button(button, id = "do", box = Box(760, 420 + k * 300, 1040, 560 + k * 300))
                    }
                }
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) isFront = true
            if (a !is Action.Press) return
            val top = on.nodes[checkNotNull(node)].box.top
            note(names[(top - 420) / 300])
        }
    }

    private fun cards(button: String, change: MutableList<String>.() -> Unit): FakePhone {
        fun fresh() = Cards(mutableListOf("Water", "Power", "Rent"), button)
        val shown = fresh()
        val raw = arrayListOf<Raw>(RawScreen(1_000, shown.screen(0)))
        shown.act(Action.Open("com.app", atStart = false), shown.screen(0), null, 0)
        raw += RawScreen(1_300, shown.screen(0))
        raw += RawTouch(3_000, TouchKind.TAP, 900, 790)
        raw += RawScreen(5_000, shown.screen(0))
        val steps = StepMaker.makeSteps(raw, ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash)
        val w = fresh()
        return FakePhone(w).apply {
            onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
            onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
            before = { e, _ ->
                if (e is RunEffect.Act && e.action is Action.Press && !w.isLate) {
                    w.isLate = true
                    w.names.change()
                }
                emptyList()
            }
            run(Task("t", "Day", steps, salt = "last", hasRun = true).agreed())
        }
    }

    @Test
    fun `9a a card that comes on top in the last moment isn't the one that was meant`() {
        val p = cards("Read") { add(0, "Garden") }
        assertWithMessage(p.tell()).that(p.pressed).containsNoneOf("Water", "Rent", "Garden")
    }

    @Test
    fun `9b a card that goes away in the last moment leaves its place to nobody`() {
        val p = cards("Read") { remove("Power") }
        assertWithMessage(p.tell()).that(p.pressed).containsNoneOf("Water", "Rent")
    }

    @Test
    fun `9c two cards that change places in the last moment`() {
        val p = cards("Read") { reverse().also { add(removeAt(0)) } }
        assertWithMessage(p.tell()).that(p.pressed).containsNoneOf("Water", "Rent")
    }

    // ---- 11. Friends --------------------------------------------------------------------------------------------------------------------------

    private val mates = listOf("Ines", "Tobias", "Ruth")

    private fun friends(change: Mates8.() -> Unit): List<String> {
        val w = Mates8(mates, Form8()).yesterday("good night").apply(change)
        FakePhone(w).apply { onAsk = { _, p -> listOf(RunEvent.Answered(false, p.now)) } }.run(Mates8.show(mates, Form8(), "good night"))
        return w.got.map { it.first }
    }

    @Test
    fun `11a an ordinary evening reaches everybody once`() = assertThat(friends { }).containsExactlyElementsIn(mates).inOrder()

    @Test
    fun `11b a line below the name about somebody else is asked about`() {
        val missed = ArrayList<String>()
        for (t in listOf("this is Mark now", "Mark's phone", "number changed", "Ruth's mum", "last seen by Mark", "wrong Ines", "office")) {
            if (friends { below = t }.isNotEmpty()) missed += t
        }
        assertThat(missed).isEmpty()
    }

    @Test
    fun `11c words about time that say more than when somebody was there`() {
        for (t in listOf("gone since Friday", "blocked you 2 days ago", "deleted yesterday", "not here any more", "moved away last year")) assertWithMessage(t).that(Presence.isQuiet(t)).isFalse()
    }

    /** "this is mark now" was asked about before, the other two never were. A person expects to be asked who that is. */
    @Test
    fun `11d who stands in her row and in her chat with another name in small letters`() {
        val missed = ArrayList<String>()
        for (t in listOf("this is mark now", "mark's new phone", "wrong number, sorry")) {
            val got = friends {
                below = t
                mates.forEach { sides[it] = t }
            }
            if (got.isNotEmpty()) missed += t
        }
        assertThat(missed).isEmpty()
    }

    private companion object {
        const val NEXT = "Diary"
    }
}
