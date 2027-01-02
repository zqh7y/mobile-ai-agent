package com.zqh7y.showonce.brain.run

import com.google.common.truth.Expect
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/**
 * Whole runs that go wrong in the way real phones and real people do it. What the app really did is in the log of the made-up phone.
 */
class RunningAcceptanceTest {
    @get:Rule
    val expect: Expect = Expect.create()

    private val marks = Marks(WordHash("m"))

    /** Some pages. A press on a name does what stands in [does]. */
    private class Pages(var page: Screen, vararg apps: Pair<String, Screen>) : World() {
        /** The page that an app shows when it is opened. */
        val starts = hashMapOf(*apps)
        val does = HashMap<String, (Long) -> Unit>()
        private val later = ArrayList<Pair<Long, () -> Unit>>()

        /** The app asks its server first. */
        fun at(time: Long, what: () -> Unit) {
            later += time to what
        }

        override fun screen(now: Long): Screen {
            val ripe = later.filter { it.first <= now }
            later.removeAll(ripe)
            ripe.forEach { it.second() }
            return page
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> page = starts.getValue(a.packageName)
                is Action.Press -> press(on, checkNotNull(node), now)
                is Action.PressPlace -> Look(on).at((a.x * on.width).toInt(), (a.y * on.height).toInt())?.let { press(on, it, now) }
                Action.Back -> note("back")
                else -> Unit
            }
        }

        private fun press(on: Screen, node: Int, now: Long) {
            val look = Look(on)
            val name = look.face(look.pressable(node) ?: node).name.orEmpty()
            note(name)
            does[name]?.invoke(now)
        }
    }

    private fun open(app: String, id: String = "open") = Step(id, StepKind.OPEN_APP, values = StepValues(appPackage = app, appName = app))

    private fun task(vararg steps: Step) = Task("t", "Task", steps.toList(), salt = "m", hasRun = true)

    // ---- The user's part (table: "YOUR_TURN i, the user did it -> FIND i+1") ----------------------------------------

    private val parking = screen("com.park", title = "Parking") {
        text("Zone 4, two hours", id = "zone")
        button("Pay €3.20", id = "pay")
        button("Cancel", id = "cancel")
    }
    private val paid = screen("com.park", title = "Receipt") {
        text("Thank you", id = "thanks")
        text("Your ticket is valid until noon", id = "ticket")
    }
    private val map = screen("com.park", title = "Map") {
        text("Where are you?", id = "where")
        button("All zones", id = "zones")
    }
    private val home = screen("com.home") {
        icon("Parking")
        icon("Chat")
    }
    private val news = screen("com.chat", title = "Chat") {
        text("Anna", id = "name", box = Box(180, 90, 700, 160))
        button("Tell Anna that it is paid", id = "tell")
    }
    private val told = screen("com.chat", title = "Chat") {
        text("Anna", id = "name", box = Box(180, 90, 700, 160))
        text("It is paid", id = "bubble")
        text("Delivered", id = "state")
    }

    /** Pay for the parking place, then tell Anna about it. */
    private fun payAndTell(whatTheUserDoes: Pages.(FakePhone) -> List<RunEvent>): Pages {
        val w = Pages(home, "com.park" to parking, "com.chat" to news)
        w.does["Pay €3.20"] = { w.page = paid }
        w.does["Cancel"] = { w.page = map }
        w.does["Tell Anna that it is paid"] = { w.page = told }
        val pay = Step("pay", StepKind.YOUR_TURN, marks.of(parking, "Pay €3.20"), values = StepValues(yourTurn = YourTurnReason.MONEY), doer = Doer.USER)
        val tell = Step("tell", StepKind.PRESS, marks.of(news, "Tell Anna that it is paid"), expected = Expected(anyChange = true), once = true)
        FakePhone(w).apply { onTurn = { _, p -> w.whatTheUserDoes(p) } }.run(task(open("com.park"), pay, open("com.chat", "open2"), tell))
        return w
    }

    @Test
    fun `when the user paid, the run goes on`() {
        val w = payAndTell { p -> listOf(p.user("Pay €3.20")) }
        assertThat(w.log).containsExactly("user:Pay €3.20", "Tell Anna that it is paid").inOrder()
    }

    @Test
    fun `whoever cancels the payment hasn't paid, so nobody is told that he has`() {
        val w = payAndTell { p -> listOf(p.user("Cancel")) }
        assertThat(w.log).containsExactly("user:Cancel")
    }

    @Test
    fun `whoever leaves the payment for another app hasn't paid either`() {
        val w = payAndTell {
            page = home
            emptyList()
        }
        assertThat(w.log).isEmpty()
    }

    @Test
    fun `whoever does nothing for two minutes ends the run, and nothing is pressed`() {
        val w = payAndTell { emptyList() }
        assertThat(w.log).isEmpty()
    }

    // ---- Every run ends ----------------------------------------------------

    /** Some keyboards leave a small bar on the screen when they are told to go, and some pages call them back at once. */
    @Test
    fun `a keyboard that doesn't go away doesn't keep the run going for ever`() {
        val page = screen("com.notes", title = "New note") {
            field(hint = "Write something", id = "text")
            keyboard()
        }
        val w = Pages(home, "com.notes" to page)
        val end = runCatching { FakePhone(w).run(task(open("com.notes"), Step("back", StepKind.BACK))) }
        assertThat(end.exceptionOrNull()?.message).isNull()
    }

    // ---- The right person --------------------------------------------------------------------------------

    private fun chat(name: String, buttons: Int) = screen("com.chat", title = "Chat") {
        text(name, id = "name", box = Box(180, 90, 700, 160))
        text("See you there", id = "bubble")
        repeat(buttons) { button("Send") }
    }

    /**
     * The question stands for up to two minutes. Meanwhile Ben writes, and a finger on his notification opens his chat.
     * Gives back whose chat was on the screen at each press of "Send". Every time the app asks for the number, Ben's chat opens.
     *
     * This used to be a note "Ben's chat is open" that stayed when the app was opened anew. Since the app may do that here,
     * a right press in Anna's chat counted as one in Ben's. So now the page itself is read at every press.
     * The app may not even set out to press in Ben's chat: the last look before a press is a second net and not the only one.
     */
    private fun whoGotIt(staysWithBen: Boolean): List<String> {
        val w = Pages(home, "com.chat" to chat("Anna", buttons = 2))
        val mark = marks.of(chat("Anna", buttons = 1), "Send")
        val send = Step("send", StepKind.PRESS, mark, expected = Expected(anyChange = true), once = true, person = "Anna")
        val phone = FakePhone(w)
        val gotIt = ArrayList<String>()
        fun whoseChat() = w.page.nodes.firstOrNull { it.viewId?.endsWith("/name") == true }?.text.orEmpty()
        w.does["Send"] = { gotIt += whoseChat() }
        val aimedIn = ArrayList<String>()
        phone.before = { e, _ ->
            if (e is RunEffect.Act && e.action.isAimed) aimedIn += whoseChat()
            emptyList()
        }
        phone.onAsk = { q, p ->
            if (q is Question.Which) {
                w.page = chat("Ben", buttons = 2)
                if (staysWithBen) w.starts["com.chat"] = w.page
                listOf(RunEvent.Chosen(0, p.now))
            } else {
                emptyList()
            }
        }
        phone.run(task(open("com.chat"), send))
        assertThat(phone.questions.first()).isInstanceOf(Question.Which::class.java)
        expect.that(aimedIn).doesNotContain("Ben")
        return gotIt
    }

    /** Opened anew, the app shows Anna's chat, where the question was asked. There it may be pressed, but only once. */
    @Test
    fun `a number that answers a question is only good for the chat it was asked in`() {
        assertThat(whoGotIt(staysWithBen = false)).isIn(listOf(emptyList(), listOf("Anna")))
    }

    /** Many apps come back with the chat that was open last. Then nobody gets anything. */
    @Test
    fun `a number for Anna's chat presses nothing when the app stays in Ben's`() {
        assertThat(whoGotIt(staysWithBen = true)).isEmpty()
    }

    /** The list moved in the last moment. "Anna 2" is the other phone of Anna, or another Anna. */
    @Test
    fun `the chat with Anna 2 is not the chat with Anna`() {
        val people = listOf("Anna", "Anna 2", "Ben", "Carl", "Dana")
        val w = ChatWorld(people).apply { mixUp = "Anna" to "Anna 2" }
        FakePhone(w).run(ChatWorld.show(people, listOf("Anna", "Ben"), "It's a boy!"))
        assertThat(w.got.map { it.first }).doesNotContain("Anna 2")
    }

    // ---- The user always wins ------------------------------------------------------------------------------

    private val form = screen("com.club", title = "Sign up") {
        text("Friday, 19:00", id = "when")
        button("Submit", id = "submit")
    }
    private val answered = screen("com.club", title = "Done") {
        text("You are on the list", id = "text")
        text("See you there", id = "more")
    }
    private val submit = Step("submit", StepKind.PRESS, marks.of(form, "Submit"), expected = Expected(anyChange = true), once = true)

    @Test
    fun `a finger on the screen while it counts down stops everything until the user says go on`() {
        val w = Pages(home, "com.club" to form)
        w.does["Submit"] = { w.page = answered }
        val phone = FakePhone(w)
        var touched = false
        phone.before = { e, p ->
            when {
                e == RunEffect.Count(2) && !touched -> listOf(RunEvent.Touched(p.now)).also { touched = true }
                e == RunEffect.Paused -> listOf(RunEvent.Stop(p.now))
                else -> emptyList()
            }
        }
        phone.run(task(open("com.club"), submit))
        assertThat(touched).isTrue()
        assertThat(w.log).isEmpty()
    }

    /** He was quicker than the app, and the app asks its server for three seconds. "Go on" comes before the answer does. */
    @Test
    fun `what the user sent himself isn't sent again, also when the app takes its time`() {
        val w = Pages(home, "com.club" to form)
        w.does["Submit"] = { now -> w.at(now + 3_000) { w.page = answered } }
        val phone = FakePhone(w)
        var touched = false
        phone.before = { e, p ->
            when {
                e is RunEffect.Act && e.step?.id == "submit" && !touched -> {
                    touched = true
                    listOf(p.user("Submit"), RunEvent.Touched(p.now))
                }

                e == RunEffect.Paused -> {
                    p.now += 1_000
                    listOf(RunEvent.GoOn(p.now))
                }

                else -> emptyList()
            }
        }
        phone.onAsk = { _, p -> listOf(RunEvent.Answered(true, p.now)) }
        phone.run(task(open("com.club"), submit))
        assertThat(w.log).containsExactly("user:Submit")
    }

    /** The same in a chat: the text stands in its field until the server has answered. */
    @Test
    fun `a message the user sent himself isn't sent again while it is still on its way`() {
        fun chat(text: String?, sent: Boolean) = screen("com.chat", title = "Chat") {
            text("Anna", id = "name", box = Box(180, 90, 700, 160))
            if (sent) text("Happy birthday", id = "bubble")
            field(hint = "Message", id = "entry", text = text)
            button("Send", id = "send")
        }
        val written = chat("Happy birthday", sent = false)
        val w = Pages(home, "com.chat" to written)
        w.does["Send"] = { now -> w.at(now + 3_000) { w.page = chat(null, sent = true) } }
        val send = Step("send", StepKind.PRESS, marks.of(written, "Send"), expected = Expected(anyChange = true), once = true, person = "Anna")
        val phone = FakePhone(w)
        var touched = false
        phone.before = { e, p ->
            when {
                e is RunEffect.Act && e.step?.id == "send" && !touched -> {
                    touched = true
                    listOf(p.user("Send"), RunEvent.Touched(p.now))
                }

                e == RunEffect.Paused -> {
                    p.now += 1_000
                    listOf(RunEvent.GoOn(p.now))
                }

                else -> emptyList()
            }
        }
        phone.onAsk = { _, p -> listOf(RunEvent.Answered(true, p.now)) }
        phone.run(task(open("com.chat"), send))
        assertThat(w.log).containsExactly("user:Send")
    }

    /** An answer, a number and "go on" that were on their way when the question went away. */
    @Test
    fun `answers that come too late do nothing`() {
        val w = Pages(home, "com.club" to form)
        w.does["Submit"] = { now -> w.at(now + 500) { w.page = answered } }
        val phone = FakePhone(w)
        phone.before = { e, p ->
            if (e is RunEffect.LookIn || e is RunEffect.Act) {
                listOf(RunEvent.Answered(true, p.now), RunEvent.Answered(false, p.now), RunEvent.Chosen(0, p.now), RunEvent.Missed(p.now), RunEvent.GoOn(p.now))
            } else {
                emptyList()
            }
        }
        val r = phone.run(task(open("com.club"), submit))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("Submit")
    }

    @Test
    fun `nothing comes out of the machine any more once it was stopped`() {
        val m = RunMachine()
        m.on(RunEvent.Start(task(open("com.club"), submit), now = 0))
        m.on(RunEvent.Checked(null))
        assertThat(m.on(RunEvent.Stop(10, StopReason.SCREEN_OFF)).single()).isInstanceOf(RunEffect.Finish::class.java)
        val late = listOf(
            RunEvent.Tick,
            RunEvent.Looked(Look(form), 20),
            RunEvent.Acted(Outcome.DONE, 20),
            RunEvent.Acted(Outcome.CANCELLED, 20),
            RunEvent.Chosen(0, 20),
            RunEvent.Answered(true, 20),
            RunEvent.UserPressed(Look(form), form.nodes.indexOfFirst { it.clickable }, 20),
            RunEvent.Missed(20),
            RunEvent.Touched(20),
            RunEvent.GoOn(20),
            RunEvent.Texts(emptyMap()),
            RunEvent.Checked(null),
            RunEvent.Stop(20),
        )
        for (e in late) expect.withMessage("$e").that(m.on(e)).isEmpty()
        assertThat(m.state).isEqualTo(RunState.Idle)
    }

    // ---- A place without a button ------------------------------------------------------------------------------------

    /** The place was learned on a page where nothing had a name. A finger there must not press what lies on top today. */
    @Test
    fun `a place is not pressed when a button with a name lies there today`() {
        val middle = Box(240, 1_100, 840, 1_300)
        val board = screen("com.game", title = "Game") { icon(box = middle) }
        for (name in listOf("Delete all games", "Send to everybody", "Give up")) {
            val today = screen("com.game", title = "Game") {
                icon(box = middle)
                window(title = "A question", box = Box(90, 800, 990, 1_600)) { button(name, id = "yes", box = middle) }
            }
            val w = Pages(home, "com.game" to today)
            w.does[name] = { w.page = board }
            FakePhone(w).run(task(open("com.game"), Step("tap", StepKind.PRESS_PLACE, values = StepValues(appPackage = "com.game", x = 0.5f, y = 0.5f))))
            expect.withMessage(name).that(w.log).isEmpty()
        }
    }

    // ---- Never twice ----------

    /** Shown once like in real life, then run on a day when the server needs four seconds. */
    @Test
    fun `a taxi is ordered once, also when the app takes its time`() {
        for (name in listOf("Order taxi", "Вызвать такси", "Bestellen")) {
            val before = screen("com.cab", title = "Cab") {
                text("From home to the station", id = "way")
                button(name, id = "order")
            }
            val after = screen("com.cab", title = "Your ride") {
                text("Looking for a car", id = "search")
                text("About four minutes", id = "minutes")
            }
            val hash = WordHash("m")
            val place = before.nodes.first { it.clickable }.box
            val raw = listOf(
                RawScreen(1_000, before),
                RawTouch(2_000, TouchKind.TAP, place.centerX, place.centerY),
                RawScreen(2_400, after),
            )
            val shown = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash)
            assertThat(shown.last().mark?.text).isEqualTo(name)
            val w = Pages(home, "com.cab" to before)
            w.does[name] = { now -> w.at(now + 4_000) { w.page = after } }
            val phone = FakePhone(w).apply { onAsk = { _, p -> listOf(RunEvent.Answered(true, p.now)) } }
            phone.run(Task("t", "Taxi", listOf(open("com.cab")) + shown.filter { it.kind != StepKind.OPEN_APP }, salt = "m", hasRun = true))
            expect.withMessage(name).that(w.log.count { it == name }).isAtMost(1)
        }
    }

    // ---- Things that pop up, and never twice --------------------------------------------------------

    private fun shift(popup: String?) = screen("com.taxi", title = "Shift") {
        text("Good morning", id = "hello")
        button("Go online", id = "go")
        if (popup != null) {
            window(title = "Your best week", box = Box(90, 700, 990, 1_700)) {
                text("41 trips. Tell your friends?", id = "question")
                button(popup, id = "yes")
            }
        }
    }
    private val online = screen("com.taxi", title = "Shift") {
        text("Good morning", id = "hello")
        button("Go offline", id = "go")
    }

    /** The user got rid of it with "Later" once. The next time the app does that, and the window needs a moment to go. */
    @Test
    fun `a learned button of a pop-up is pressed once, not again and again while its window is closing`() {
        for (name in listOf("Later", "Not now", "Close")) {
            fun world() = Pages(home, "com.taxi" to shift(name)).also { w ->
                w.does[name] = { now -> w.at(now + 700) { w.page = shift(null) } }
                w.does["Go online"] = { w.page = online }
            }
            val go = Step("go", StepKind.PRESS, marks.of(shift(null), "Go online", after = online), expected = Expected(anyChange = true))
            val shown = world()
            val first = FakePhone(shown).apply { onAsk = { q, p -> if (q == Question.Popup) listOf(p.user(name)) else emptyList() } }
            first.run(task(open("com.taxi"), go))
            expect.withMessage("the day it was learned, $name").that(shown.log).containsExactly("user:$name", "Go online").inOrder()
            val learned = checkNotNull(first.saved) { "nothing learned from '$name'" }
            val w = world()
            FakePhone(w).run(learned)
            expect.withMessage("the next day, $name").that(w.log).containsExactly(name, "Go online").inOrder()
        }
    }

    /** Nobody showed a step that sends here. So it is the user's every time, and the app doesn't press behind him. */
    @Test
    fun `a pop-up button that sends is never pressed by the app, also not after the user has pressed it`() {
        for (name in listOf("Send", "Post")) {
            fun world() = Pages(home, "com.taxi" to shift(name)).also { w ->
                w.does[name] = { now -> w.at(now + 700) { w.page = shift(null) } }
                w.does["Go online"] = { w.page = online }
            }
            val go = Step("go", StepKind.PRESS, marks.of(shift(null), "Go online", after = online), expected = Expected(anyChange = true))
            var now = task(open("com.taxi"), go)
            for (day in listOf("the first day", "the next day")) {
                val w = world()
                val phone = FakePhone(w).apply { onAsk = { q, p -> if (q == Question.Popup) listOf(p.user(name)) else emptyList() } }
                phone.run(now)
                expect.withMessage("$day, $name").that(w.log).containsExactly("user:$name", "Go online").inOrder()
                now = phone.saved ?: now
            }
        }
    }

    @Test
    fun `a pop-up that sells something is never pressed away by the app`() {
        val name = "Buy for €4.99"
        fun world() = Pages(home, "com.taxi" to shift(name)).also { w ->
            w.does[name] = { w.page = shift(null) }
            w.does["Go online"] = { w.page = online }
        }
        val go = Step("go", StepKind.PRESS, marks.of(shift(null), "Go online", after = online), expected = Expected(anyChange = true))
        val first = FakePhone(world()).apply { onAsk = { q, p -> if (q == Question.Popup) listOf(p.user(name)) else emptyList() } }
        first.run(task(open("com.taxi"), go))
        assertThat(first.pressed).contains("user:$name")
        val w = world()
        FakePhone(w).run(first.saved ?: task(open("com.taxi"), go))
        assertThat(w.log).doesNotContain(name)
    }
}
