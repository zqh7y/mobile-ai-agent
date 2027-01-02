package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** The page changes, or somebody comes in between, just when something is about to be pressed. */
class LastMomentTest {
    private val marks = Marks(WordHash("m"))

    /** One app. What it shows is decided at every look. The log says what was pressed, and in whose row. */
    private class OneApp(val app: String, var page: (Long) -> Screen) : World() {
        var isOpen = false
        val does = HashMap<String, (Long) -> Unit>()
        var onBack: () -> Unit = {}
        var onHide: () -> Unit = {}

        override fun screen(now: Long): Screen = if (isOpen) page(now) else screen("com.home") { icon("App") }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> isOpen = true

                is Action.Press -> {
                    val look = Look(on)
                    val name = look.face(checkNotNull(node)).name.orEmpty()
                    val whose = look.rowOf(node)?.let { (list, row) -> look.rows(list).firstOrNull { it.node == row }?.name }
                    note(if (whose == null || whose == name) name else "$name of $whose")
                    does[name]?.invoke(now)
                }

                is Action.PressPlace -> note("place")

                is Action.SwipeOver -> note("swipe")

                Action.Back -> {
                    note("back")
                    onBack()
                }

                Action.HideKeyboard -> onHide()

                else -> Unit
            }
        }
    }

    private fun open(app: String) = Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = app, appName = "App"))
    private fun task(vararg steps: Step) = Task("t", "Task", steps.toList(), salt = "m", hasRun = true)
    private fun isPress(e: RunEffect, id: String) = e is RunEffect.Act && e.step?.id == id && e.action !is Action.Open

    // ---- The page changes under the ring ----------------------------------------------------------------------------

    private fun people(names: List<String>, last: String = "Hi", at: String = "12:30") = screen("com.phone", title = "People") {
        text("People", id = "headline")
        list(id = "people", rows = names.size, box = Box(0, 320, 1080, 2300)) {
            for ((k, n) in names.withIndex()) {
                row(id = "person", box = Box(0, 340 + k * 200, 1080, 530 + k * 200)) {
                    text(n, id = "name", box = Box(40, 360 + k * 200, 500, 420 + k * 200))
                    text(last, id = "last", box = Box(40, 430 + k * 200, 500, 490 + k * 200))
                    text(at, id = "time", box = Box(520, 360 + k * 200, 640, 420 + k * 200))
                    button("Call", id = "call", box = Box(800, 360 + k * 200, 1040, 500 + k * 200))
                }
            }
        }
    }

    private fun rowStep(id: String, kind: StepKind, name: String) = people(listOf("Anna", "Boris", "Carl")).let { s ->
        val look = Look(s)
        val row = s.nodes.indices.first { s.nodes[it].role == Role.GROUP && s.nodes[it].clickable && look.face(it).name == name }
        val node = if (kind == StepKind.PICK_IN_LIST) row else look.screen.below(row).first { s.nodes[it].text == "Call" }
        Step(id, kind, com.zqh7y.showonce.brain.MarkMaker.mark(s, node, marks.hash), expected = Expected(anyChange = true), once = kind == StepKind.PRESS)
    }

    private val inCall = screen("com.phone", title = "Calling") {
        text("Ringing", id = "state")
        button("Hang up", id = "end")
    }

    @Test
    fun `the row belongs to somebody else in the last moment, so nobody is called`() {
        for (now in listOf(listOf("Boris", "Anna", "Carl"), listOf("Boris"))) {
            for (kind in listOf(StepKind.PRESS, StepKind.PICK_IN_LIST)) {
                val w = OneApp("com.phone") { people(if (now.size == 1) listOf("Anna") else listOf("Anna", "Boris", "Carl")) }
                val phone = FakePhone(w)
                var moved = false
                w.does["Call"] = { w.page = { inCall } }
                w.does["Anna"] = { w.page = { inCall } }
                phone.before = { e, _ ->
                    if (isPress(e, "do") && !moved) {
                        moved = true
                        w.page = { people(now) }
                    }
                    emptyList()
                }
                phone.run(task(open("com.phone"), rowStep("do", kind, "Anna")))
                assertThat(moved).isTrue()
                assertWithMessage("$kind, $now").that(w.log.filter { "Boris" in it }).isEmpty()
                val right = if (kind == StepKind.PRESS) "Call of Anna" else "Anna"
                assertWithMessage("$kind, $now").that(w.log).isEqualTo(if (now.size == 1) emptyList<String>() else listOf(right))
            }
        }
    }

    @Test
    fun `new messages, times and somebody who is typing keep nobody from being called`() {
        for (kind in listOf(StepKind.PRESS, StepKind.PICK_IN_LIST)) {
            var n = 0
            val w = OneApp("com.phone") { people(listOf("Anna", "Boris", "Carl"), last = if (++n % 2 == 0) "typing…" else "Message $n", at = "12:${10 + n % 40}") }
            w.does["Call"] = { w.page = { inCall } }
            w.does["Anna"] = { w.page = { inCall } }
            val phone = FakePhone(w)
            phone.run(task(open("com.phone"), rowStep("do", kind, "Anna")))
            assertWithMessage("$kind").that(phone.questions).isEmpty()
            assertWithMessage("$kind").that(w.log).hasSize(1)
            assertWithMessage("$kind, tries").that(phone.effects.count { isPress(it, "do") }).isEqualTo(1)
        }
    }

    private fun settings(on: Boolean) = screen("com.set", title = "Sound") {
        text("Sound", id = "headline")
        switchRow("Quiet mode", checked = on, id = "quiet")
    }

    @Test
    fun `a switch that moved by itself in the last moment isn't moved back`() {
        val s = settings(false)
        val row = s.nodes.indexOfFirst { it.clickable }
        val mark = com.zqh7y.showonce.brain.MarkMaker.mark(s, row, marks.hash, after = settings(true))
        val w = OneApp("com.set") { settings(false) }
        val phone = FakePhone(w)
        phone.before = { e, _ ->
            if (isPress(e, "on")) w.page = { settings(true) }
            emptyList()
        }
        val r = phone.run(task(open("com.set"), Step("on", StepKind.SET_SWITCH, mark, values = StepValues(switchOn = true), expected = Expected(anyChange = true))))
        assertThat(w.log).isEmpty()
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `a window that comes up in the last moment is seen before the press`() {
        fun page(asks: Boolean) = screen("com.club", title = "Sign up") {
            text("Friday, 19:00", id = "when")
            button("Submit", id = "submit", box = Box(100, 1_000, 900, 1_150))
            if (asks) window(title = "Another day?", box = Box(60, 800, 1_020, 1_600)) { button("Saturday", id = "sat", box = Box(100, 1_000, 900, 1_150)) }
        }
        val w = OneApp("com.club") { page(false) }
        val phone = FakePhone(w)
        phone.before = { e, _ ->
            if (isPress(e, "submit")) w.page = { page(true) }
            emptyList()
        }
        phone.run(task(open("com.club"), Step("submit", StepKind.PRESS, marks.of(page(false), "Submit"), expected = Expected(anyChange = true), once = true)))
        assertThat(w.log).isEmpty()
        assertThat(phone.questions).contains(Question.Popup)
    }

    @Test
    fun `a finger looks at the page as it is now`() {
        fun game(pays: Boolean) = screen("com.game", title = "Game") {
            if (pays) button("Buy 100 coins", id = "buy", box = Box(100, 1_100, 980, 1_300)) else icon(box = Box(0, 200, 1_080, 2_200))
        }
        val steps = listOf(
            Step("do", StepKind.PRESS_PLACE, values = StepValues(appPackage = "com.game", x = 0.5f, y = 0.5f)),
            Step("do", StepKind.SWIPE, values = StepValues(appPackage = "com.game", swipe = Swipe.RIGHT, x = 0.2f, y = 0.5f)),
        )
        for (s in steps) {
            val w = OneApp("com.game") { game(false) }
            val phone = FakePhone(w)
            phone.before = { e, _ ->
                if (isPress(e, "do")) w.page = { game(true) }
                emptyList()
            }
            phone.run(task(open("com.game"), s))
            assertWithMessage("${s.kind}").that(w.log.filter { it != "swipe" }).isEmpty()
        }
    }

    // ---- Things that pop up -----------------------------------------------------------------------------------------

    /** Two tips, one after the other, with the same "Later". And each needs a while to go. */
    @Test
    fun `two equal windows in a row are both closed, each with one press`() {
        var tips = 2
        var goneAt = NEVER
        fun page(tip: Boolean) = screen("com.club", title = "Sign up") {
            text("Friday, 19:00", id = "when")
            text("In the big hall", id = "where")
            button("Details", id = "details", box = Box(100, 1_000, 900, 1_150))
            if (tip) {
                window(title = "A tip", box = Box(60, 800, 1_020, 1_600)) {
                    text("You can bring friends", id = "tip")
                    button("Later", id = "later")
                }
            }
        }
        val details = screen("com.club", title = "Details") {
            text("Bring your own water", id = "a")
            text("Shoes are there", id = "b")
        }
        val w = OneApp("com.club") { now ->
            // The next one comes the moment the first one is gone.
            if (now >= goneAt) {
                goneAt = NEVER
                tips--
            }
            page(tips > 0)
        }
        w.does["Later"] = { now -> goneAt = minOf(goneAt, now + 700) }
        w.does["Details"] = { w.page = { details } }
        val go = Step("details", StepKind.PRESS, marks.of(page(false), "Details", after = details), expected = Expected(newScreen = true, anyChange = true))
        val later = Step("p1", StepKind.PRESS, marks.of(page(true), "Later"), sometimes = true)
        val phone = FakePhone(w)
        phone.run(task(open("com.club"), go, later))
        assertThat(w.log).containsExactly("Later", "Later", "Details").inOrder()
        assertThat(phone.questions).isEmpty()
    }

    // ---- The user's own finger --------------------------------------------------------------------------------------

    private val form = screen("com.club", title = "Sign up") {
        text("Friday, 19:00", id = "when")
        button("Submit", id = "submit")
        button("Bigger letters", id = "bigger")
    }
    private val signedUp = screen("com.club", title = "Done") {
        text("You are on the list", id = "text")
        text("See you there", id = "more")
    }
    private val submit = Step("submit", StepKind.PRESS, marks.of(form, "Submit"), expected = Expected(anyChange = true), once = true)

    /** He touches the page under the ring. [what] his finger did there is told while the run stands still. */
    private fun touched(what: (FakePhone) -> List<RunEvent>): Pair<OneApp, FakePhone> {
        val w = OneApp("com.club") { form }
        var end = Long.MAX_VALUE
        w.page = { now -> if (now >= end) signedUp else form }
        w.does["Submit"] = { now -> end = minOf(end, now + 3_000) }
        val phone = FakePhone(w)
        var touched = false
        phone.before = { e, p ->
            when {
                isPress(e, "submit") && !touched -> listOf(RunEvent.Touched(p.now)).also { touched = true }
                e == RunEffect.Paused -> what(p) + RunEvent.GoOn(p.now + 1_000).also { p.now += 1_000 }
                else -> emptyList()
            }
        }
        phone.onAsk = { _, p -> listOf(RunEvent.Answered(true, p.now)) }
        phone.run(task(open("com.club"), submit))
        return w to phone
    }

    @Test
    fun `whoever sent it himself while the run stood still is asked, and it isn't sent again`() {
        val (w, phone) = touched { p -> listOf(p.user("Submit")) }
        assertThat(w.log).containsExactly("user:Submit")
        assertThat((phone.questions.single() as Question.DidItWork).byUser).isTrue()
    }

    @Test
    fun `a finger that pressed something nobody can name may have sent it`() {
        val (w, phone) = touched { p -> listOf(RunEvent.Missed(p.now)) }
        assertThat(w.log).isEmpty()
        assertThat((phone.questions.single() as Question.DidItWork).byUser).isTrue()
    }

    @Test
    fun `whoever pressed something else isn't asked`() {
        val (w, phone) = touched { p -> listOf(p.user("Bigger letters")) }
        assertThat(w.log.last()).isEqualTo("Submit")
        assertThat(phone.questions).isEmpty()
    }

    @Test
    fun `a finger that nobody heard anything of may have sent it, too`() {
        val (w, phone) = touched { emptyList() }
        assertThat(w.log).isEmpty()
        assertThat((phone.questions.single() as Question.DidItWork).byUser).isTrue()
    }

    // ---- The user's part --------------------------------------------------------------------------------------------

    private fun payment(whatHeDoes: (OneApp, FakePhone) -> List<RunEvent>, answer: Boolean): Pair<OneApp, FakePhone> {
        val shop = screen("com.park", title = "Parking") {
            text("Zone 4", id = "zone")
            button("Pay €3.20", id = "pay")
            button("Cancel", id = "cancel")
        }
        val map = screen("com.park", title = "Map") {
            text("Where are you?", id = "where")
            button("Ticket", id = "ticket")
        }
        val w = OneApp("com.park") { shop }
        w.does["Cancel"] = { w.page = { map } }
        w.does["Pay €3.20"] = { w.page = { map } }
        val phone = FakePhone(w)
        phone.onTurn = { t, p -> if (t.reason == YourTurnReason.MONEY) whatHeDoes(w, p) else emptyList() }
        phone.onAsk = { _, p -> listOf(RunEvent.Answered(answer, p.now)) }
        val pay = Step("pay", StepKind.YOUR_TURN, marks.of(shop, "Pay €3.20"), values = StepValues(yourTurn = YourTurnReason.MONEY), doer = Doer.USER)
        phone.run(task(open("com.park"), pay, Step("ticket", StepKind.PRESS, marks.of(map, "Ticket"), expected = Expected(anyChange = false))))
        return w to phone
    }

    @Test
    fun `the button that pays is gone, and nobody heard a press, so he is asked`() {
        val (w, phone) = payment({ _, p -> listOf(p.user("Cancel")) }, answer = true)
        assertThat((phone.questions.single() as Question.DidItWork).byUser).isTrue()
        assertThat(w.log).containsExactly("user:Cancel", "Ticket").inOrder()
    }

    @Test
    fun `not paid yet means that the run waits on`() {
        val (w, phone) = payment({ _, p -> listOf(p.user("Cancel")) }, answer = false)
        assertThat(w.log).containsExactly("user:Cancel")
        assertThat((phone.result as RunResult.Stopped).reason).isEqualTo(StopReason.NO_PRESS)
    }

    // ---- The countdown ----------------------------------------------------------------------------------------------

    @Test
    fun `after a finger in the countdown it counts on, and begins where it should`() {
        val w = OneApp("com.club") { form }
        w.does["Submit"] = { w.page = { signedUp } }
        val phone = FakePhone(w)
        var touched = 0
        phone.before = { e, p ->
            when {
                e == RunEffect.Count(2) && touched++ == 0 -> {
                    // He pressed something harmless, so nobody has to ask what it was.
                    val harmless = form.nodes.indexOfFirst { it.text == "Bigger letters" }
                    listOf(RunEvent.Touched(p.now), RunEvent.UserPressed(Look(form), harmless, p.now))
                }

                e == RunEffect.Paused -> listOf(RunEvent.Tick, RunEvent.GoOn(p.now))

                else -> emptyList()
            }
        }
        w.isOpen = true
        val r = phone.run(task(open("com.club"), submit), from = 1)
        assertThat(phone.effects).contains(RunEffect.Paused)
        assertThat(phone.effects.filterIsInstance<RunEffect.Count>().map { it.left }).containsExactly(3, 2, 2, 1).inOrder()
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.effects.none { it is RunEffect.Act && it.action is Action.Open }).isTrue()
        assertThat(w.log).containsExactly("Submit")
    }

    /** The page with the button is already there while it counts down. */
    @Test
    fun `whoever sends it himself before a run goes on is asked`() {
        for (early in listOf(RunEffect.CheckStart, RunEffect.Count(2))) {
            val w = OneApp("com.club") { form }
            val phone = FakePhone(w)
            phone.before = { e, p ->
                when (e) {
                    early -> if (w.log.isEmpty()) listOf(RunEvent.Touched(p.now)).also { p.user("Submit") } else emptyList()
                    RunEffect.Paused -> listOf(RunEvent.GoOn(p.now))
                    else -> emptyList()
                }
            }
            phone.onAsk = { _, p -> listOf(RunEvent.Answered(true, p.now)) }
            w.isOpen = true
            phone.run(task(open("com.club"), submit), from = 1)
            assertThat(w.log).containsExactly("user:Submit")
            assertThat((phone.questions.single() as Question.DidItWork).byUser).isTrue()
        }
    }

    @Test
    fun `whoever stops in the countdown of a run that goes on doesn't fall back to its beginning`() {
        val phone = FakePhone(OneApp("com.club") { form })
        phone.before = { e, p -> if (e == RunEffect.Count(2)) listOf(RunEvent.Stop(p.now)) else emptyList() }
        assertThat((phone.run(task(open("com.club"), submit), from = 1) as RunResult.Stopped).at).isEqualTo(1)
    }

    // ---- A place without a button -----------------------------------------------------------------------------------

    private val tap = Step("tap", StepKind.PRESS_PLACE, values = StepValues(appPackage = "com.game", x = 0.5f, y = 0.5f))

    @Test
    fun `a place in a game, a map or a drawing is still pressed, whatever it calls itself today`() {
        val pages = listOf(
            screen("com.game", title = "Game") { icon(box = Box(0, 100, 1_080, 2_300)) },
            screen("com.game", title = "Game") { icon("Level 12, 340 points", id = "canvas", box = Box(0, 100, 1_080, 2_300)) },
            screen("com.game", title = "Game") { text("3 lives", id = "lives", box = Box(40, 40, 300, 90)) },
            screen("com.game", title = "Map") { group(id = "map", box = Box(0, 0, 1_080, 2_400), description = "Map of Riga") { icon(box = Box(500, 1_160, 580, 1_240)) } },
        )
        for (page in pages) {
            val w = OneApp("com.game") { page }
            val phone = FakePhone(w)
            phone.run(task(open("com.game"), tap))
            assertThat(phone.questions).isEmpty()
            assertThat(w.log).containsExactly("place")
        }
    }

    /** A game that lies on its side after [turnsAt], and only what it was pressed on counts. */
    private fun turned(shown: Boolean, turnsAt: Long): Pair<List<Boolean>, FakePhone> {
        val stands = screen("com.game", title = "Game") { icon(box = Box(0, 0, 1_080, 1_080)) }
        val lies = stands.copy(width = 2_400, height = 1_080)
        val w = OneApp("com.game") { if (it < turnsAt) stands else lies }
        val pressedOn = ArrayList<Boolean>()
        val phone = FakePhone(w)
        phone.before = { e, p ->
            if (e is RunEffect.Act && e.action is Action.PressPlace) pressedOn += p.now >= turnsAt + (if (turnsAt > 0) 1_500 else 0)
            emptyList()
        }
        phone.run(task(open("com.game"), tap.copy(values = tap.values.copy(isWide = shown))))
        return pressedOn to phone
    }

    @Test
    fun `a game that still turns its page isn't pressed before it lies like in the show`() {
        for (turnsAt in listOf(0L, 1_500L, 4_000L)) {
            val (pressedOn, phone) = turned(shown = true, turnsAt = FakePhone(OneApp("com.game") { screen("com.game") {} }).now + turnsAt)
            assertThat(phone.questions).isEmpty()
            assertThat(pressedOn).containsExactly(true)
        }
    }

    @Test
    fun `a page that never lies like in the show is asked about, and nothing is pressed`() {
        val (pressedOn, phone) = turned(shown = true, turnsAt = Long.MAX_VALUE)
        assertThat(pressedOn).isEmpty()
        assertThat(phone.questions.first()).isInstanceOf(Question.Show::class.java)
        assertThat(turned(shown = false, turnsAt = 0).first).isEmpty()
    }

    @Test
    fun `a button with a name lies on the place today, so he is asked and his press counts`() {
        val page = screen("com.game", title = "Game") {
            icon(box = Box(0, 100, 1_080, 2_300))
            button("Give up", id = "give_up", box = Box(300, 1_100, 780, 1_300))
        }
        val w = OneApp("com.game") { page }
        val phone = FakePhone(w)
        phone.run(task(open("com.game"), tap))
        assertThat(w.log).isEmpty()
        assertThat(phone.questions.single()).isInstanceOf(Question.Show::class.java)
    }

    @Test
    fun `a place in a web page is never pressed blind, because its names may only be missing`() {
        val pages = listOf(
            screen("com.game", title = "Shop") { group(role = Role.WEB, box = Box(0, 100, 1_080, 2_300)) {} },
            screen("com.game", title = "Shop") {
                group(role = Role.WEB, box = Box(0, 100, 1_080, 2_300)) { text("House rules", box = Box(40, 200, 600, 260)) }
            },
        )
        for (page in pages) {
            val w = OneApp("com.game") { page }
            val phone = FakePhone(w)
            phone.run(task(open("com.game"), tap))
            assertThat(w.log).isEmpty()
            assertThat(phone.questions.single()).isInstanceOf(Question.Show::class.java)
        }
    }

    // ---- Whose chat is it by now ------------------------------------------------------------------------------------

    @Test
    fun `a number is only good for the row it was asked about`() {
        val asked = people(listOf("Anna", "Boris"))
        val look = Look(asked)
        val calls = asked.nodes.indices.filter { asked.nodes[it].text == "Call" }
        val w = OneApp("com.phone") { asked }
        // Two rows are both called Anna, so the app has to ask.
        val twins = people(listOf("Anna", "Anna"))
        w.page = { twins }
        val phone = FakePhone(w)
        phone.onAsk = { q, p ->
            if (q is Question.Which) {
                w.page = { asked.copy(nodes = people(listOf("Boris", "Carl")).nodes) }
                listOf(RunEvent.Chosen(0, p.now))
            } else {
                emptyList()
            }
        }
        phone.run(task(open("com.phone"), rowStep("do", StepKind.PRESS, "Anna")))
        assertThat(calls.map { look.rowOf(it) }).doesNotContain(null)
        assertThat(phone.questions.first()).isInstanceOf(Question.Which::class.java)
        assertThat(w.log).isEmpty()
    }

    // ---- The way back -----------------------------------------------------------------------------------------------

    private fun note(keyboard: Boolean) = screen("com.notes", title = "New note") {
        field(hint = "Write something", id = "text")
        if (keyboard) keyboard()
    }
    private val notes = screen("com.notes", title = "Notes") {
        text("Shopping", id = "a")
        text("Birthdays", id = "b")
    }

    /** With [stubborn] only "back" closes the keyboard, and then a second one is needed for the page. */
    private fun back(stubborn: Boolean): Pair<OneApp, FakePhone> {
        var keyboard = true
        val w = OneApp("com.notes") { note(keyboard) }
        w.onHide = { if (!stubborn) keyboard = false }
        w.onBack = { if (keyboard) keyboard = false else w.page = { notes } }
        val phone = FakePhone(w)
        phone.run(task(open("com.notes"), Step("back", StepKind.BACK)))
        return w to phone
    }

    @Test
    fun `back leaves the page, also when the keyboard stays until then`() {
        val (w, phone) = back(stubborn = false)
        assertThat(w.log).containsExactly("back")
        assertThat(phone.result).isInstanceOf(RunResult.Done::class.java)
        val (x, other) = back(stubborn = true)
        assertThat(x.log).containsExactly("back", "back")
        assertThat(x.page(0).title).isEqualTo("Notes")
        assertThat(other.result).isInstanceOf(RunResult.Done::class.java)
    }

    private companion object {
        const val NEVER = 1_000_000_000L
    }
}
