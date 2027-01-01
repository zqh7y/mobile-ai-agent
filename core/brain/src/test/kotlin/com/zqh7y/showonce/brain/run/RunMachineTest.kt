package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** One test for every arrow in `docs/run-machine.md`. */
class RunMachineTest {
    private val hash = WordHash("m")
    private val marks = Marks(hash)

    /** A taxi app with one page: a big button, a switch, a list and a pay button. */
    private open class Taxi : World() {
        var online = false
        var radio = false
        var button = "Go online"
        var offline = "Go offline"
        var deaf = 0

        /** Hears no presses of other apps, only fingers. */
        var onlyFingers = false

        /** Asks its server first: so long nothing is to be seen after a press. With [spins] a circle turns meanwhile. */
        var late = 0L
        var spins = false
        private val still = ArrayList<Pair<Long, () -> Unit>>()
        var question = 1
        var cups = 0
        var asleepUntil = 0L

        /** What stands in the middle of the page until then. */
        var asleep: (com.zqh7y.showonce.model.ScreenBuilder.() -> Unit)? = null
        var disabledUntil = 0L
        var extra: ScreenPart? = null
        var app = "com.home"
        var twins = false
        var hideButton = false
        var questions = false
        var help = false
        var helpName = "Help"
        var bank = false

        /** So many looks after the app was opened show nothing but the bars of the system. */
        var onlyBars = 0

        /** A notification with buttons lies at the top for so long after it was seen first. */
        var notice = 0L
        private var noticed = 0L

        private fun noticeOn(page: Screen, now: Long): Screen {
            if (notice == 0L || app == "com.home") return page
            if (noticed == 0L) noticed = now
            if (now - noticed > notice) return page
            return page.copy(windows = page.windows + WindowInfo(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 80, 1060, 460), layer = 9))
        }

        /** What the page says after a press, and for how long. */
        var complaint: String? = null
        private var complainsUntil = 0L
        var newButtonName: String? = null

        /** So many other pages lie on top of the first one. */
        var news = 0

        /** A circle on the page that never stops, like at a message that can't go out. */
        var turns = false

        /** The web view of the page lost all its words. They come back when the app starts anew, unless it is [mute] for good. */
        var wordless = false
        var mute = false

        /** After a big update no word and no id is what it was. */
        var renewed = false

        /** The same words as before, but an update gave everything another id. */
        var newIds = false

        /** "Back" on the first page leads out of the app, like on every real phone. */
        var backLeaves = false

        override fun screen(now: Long): Screen {
            still.filter { it.first <= now }.forEach { (_, what) -> what() }
            still.removeAll { it.first <= now }
            val page = noticeOn(page(now), now)
            return if (newIds) page.copy(nodes = page.nodes.map { n -> n.copy(viewId = n.viewId?.let { "$it.v2" }) }) else page
        }

        private fun page(now: Long): Screen = when {
            bank -> screen("com.chase.sig.android") { button("Accounts") }

            app == "com.home" -> screen("com.home") { icon("Taxi") }

            onlyBars > 0 -> screen("com.android.systemui") {}.also { onlyBars-- }

            wordless || mute -> screen("com.taxi", title = "Taxi") {
                node(com.zqh7y.showonce.model.Node(role = com.zqh7y.showonce.model.Role.WEB, clickable = true, box = Box(0, 121, 1080, 2337)))
            }

            news > 0 -> screen("com.taxi", title = "News") {
                text("Autumn prices, part $news")
                text("Written yesterday")
                button("Share", id = "share")
                if (turns) {
                    listOf("Petrol", "Tyres", "Oil", "Washing", "Parking").forEach { text(it) }
                    node(com.zqh7y.showonce.model.Node(role = com.zqh7y.showonce.model.Role.PROGRESS, box = Box(500, 1200, 580, 1280)))
                }
            }

            renewed -> screen("com.taxi", title = "Work") {
                text("Hello there", id = "a1")
                text("Ready when you are", id = "a2")
                button(if (online) "End my shift" else "Start my shift", id = "a3")
                button("More", id = "a4")
            }

            help -> screen("com.taxi", title = "Help") {
                text("How can we help?")
                button("Write to us", id = "write")
                button("Call us", id = "call")
            }

            now < asleepUntil && asleep != null -> screen("com.taxi", title = "Training") {
                icon("Menu", id = "menu")
                text("Training", id = "toolbar_title")
                icon("Settings", id = "settings")
                checkNotNull(asleep)()
            }

            now < asleepUntil -> screen("com.taxi", title = "Shift") { text("Loading") }

            else -> screen("com.taxi", title = "Shift") {
                text("Good morning")
                text("Your shift")
                if (!hideButton) button(newButtonName ?: if (online) offline else button, id = if (newButtonName == null) "go" else "x9", enabled = now >= disabledUntil)
                if (twins) button(button, id = "go2")
                switchRow("Radio", checked = radio, id = "radio_row")
                if (questions) {
                    text("Question $question of 9", id = "number")
                    text(ASKS[question % ASKS.size], id = "question")
                    field("Your answer", id = "answer")
                    button("Next", id = "next")
                    text("Water today: $cups", id = "water")
                    button("One cup more", id = "more")
                }
                button("Pay 45 ₪", id = "pay")
                button("SOS", id = "sos")
                button(helpName, id = if (helpName == "Help") "help" else "x8")
                if (now < complainsUntil) text(checkNotNull(complaint), id = "message")
                if (spins && still.isNotEmpty()) node(com.zqh7y.showonce.model.Node(role = com.zqh7y.showonce.model.Role.PROGRESS, box = Box(500, 1200, 580, 1280)))
                extra?.let { window(it.kind, it.packageName, it.title, Box(60, 600, 1020, 1900)) { for (b in it.buttons) button(b, id = "b") } }
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> {
                    note(if (a.atStart) "open at its start" else "open")
                    app = a.packageName
                    if (a.atStart) {
                        news = 0
                        wordless = false
                    }
                }

                Action.Back -> {
                    note("Back")
                    if (news > 0) {
                        news--
                    } else if (backLeaves) {
                        app = "com.home"
                    }
                }

                is Action.Press -> {
                    val name = Look(on).face(checkNotNull(node)).name
                    note((if (a.byFinger) "finger " else "press ") + name)
                    if (deaf > 0) {
                        deaf--
                        return
                    }
                    if (onlyFingers && !a.byFinger) return
                    if (complaint != null) complainsUntil = now + 3_000
                    if (late > 0) still += now + late to { does(name) } else does(name)
                }

                else -> note(a.toString())
            }
        }

        private fun does(name: String?) {
            when (name) {
                button, offline -> online = !online

                "Next" -> question++

                "One cup more" -> cups++

                helpName -> help = true

                "Start my shift" -> online = true

                newButtonName -> {
                    online = true
                    newButtonName = null
                }

                "Radio" -> radio = !radio

                "Later", "Allow" -> extra = null
            }
        }

        private companion object {
            val ASKS = listOf("What's your name?", "Where do you live?", "What do you like?", "Who is with you?")
        }
    }

    private class ScreenPart(
        val title: String,
        val buttons: List<String>,
        val packageName: String = "com.taxi",
        val kind: com.zqh7y.showonce.model.WindowKind = com.zqh7y.showonce.model.WindowKind.APP,
    )

    private fun shown(change: Taxi.() -> Unit = {}) = Taxi().apply {
        app = "com.taxi"
        change()
    }.screen(0)

    private val open = Step("s0", StepKind.OPEN_APP, values = StepValues(appPackage = "com.taxi", appName = "Taxi"))
    private val go = Step("s1", StepKind.PRESS, marks.of(shown(), "Go online", after = shown { online = true }), expected = Expected(anyChange = true))
    private val radio = Step("s2", StepKind.SET_SWITCH, marks.of(shown(), "Radio"), values = StepValues(switchOn = true))
    private val pay = Step("s3", StepKind.YOUR_TURN, marks.of(shown(), "Pay 45 ₪"), values = StepValues(yourTurn = YourTurnReason.MONEY), doer = Doer.USER)

    private fun task(vararg s: Step, hasRun: Boolean = true) = Task("t", "Taxi", s.toList(), salt = "m", hasRun = hasRun)

    @Test
    fun `everything fine`() {
        val w = Taxi()
        val r = FakePhone(w).run(task(open, go, radio))
        assertThat(w.log).containsExactly("open", "press Go online", "press Radio").inOrder()
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(r.steps).isEqualTo(3)
    }

    @Test
    fun `a problem before the start costs nothing and presses nothing`() {
        for (p in StartProblem.entries) {
            val w = Taxi()
            val r = FakePhone(w).run(task(open, go), problem = p) as RunResult.Failed
            assertThat(r.problem).isEqualTo(p)
            assertThat(w.log).isEmpty()
        }
    }

    @Test
    fun `texts that are asked each time are asked before the start`() {
        val field = Step("s5", StepKind.TYPE, marks.of(shown(), "Go online"), values = StepValues(askText = true))
        val m = RunMachine()
        m.on(RunEvent.Start(task(open, field), 0))
        val e = m.on(RunEvent.Checked(null))
        assertThat(e.single()).isInstanceOf(RunEffect.AskTexts::class.java)
        assertThat(m.state).isEqualTo(RunState.AskingTexts)
        m.on(RunEvent.Texts(mapOf("s5" to "hello")))
        assertThat(m.state).isEqualTo(RunState.Finding(0))
    }

    @Test
    fun `sending counts down first, other tasks start at once`() {
        val phone = FakePhone(Taxi())
        phone.run(task(open, go.copy(once = true)))
        assertThat(phone.effects.filterIsInstance<RunEffect.Count>().map { it.left }).containsExactly(3, 2, 1).inOrder()
        val calm = FakePhone(Taxi())
        calm.run(task(open, go))
        assertThat(calm.effects.filterIsInstance<RunEffect.Count>()).isEmpty()
    }

    @Test
    fun `a slow page is waited for and the user is told once`() {
        val w = Taxi().apply { asleepUntil = 8_000 }
        val phone = FakePhone(w)
        val r = phone.run(task(open, go))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.effects.count { it == RunEffect.StillLoading }).isEqualTo(1)
        assertThat(w.log).containsExactly("open", "press Go online").inOrder()
    }

    @Test
    fun `a page that says that it is loading isn't left`() {
        for (word in listOf("Loading…", "Please wait", "Загрузка…", "Пожалуйста, подождите", "טוען…", "Wird geladen")) {
            val w = Taxi().apply {
                asleepUntil = 32_000
                asleep = { text(word, id = "loading_text") }
            }
            val phone = FakePhone(w)
            assertWithMessage(word).that(phone.run(task(open, go.copy(wait = com.zqh7y.showonce.model.WaitProfile(5_600))))).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage(word).that(w.log).containsExactly("open", "press Go online").inOrder()
        }
    }

    @Test
    fun `a page that was left open is closed on the way`() {
        val w = Taxi().apply {
            news = 2
            backLeaves = true
        }
        assertThat(FakePhone(w).run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "Back", "Back", "press Go online").inOrder()
    }

    @Test
    fun `a page that was left open is closed although a circle turns on it for good`() {
        val w = Taxi().apply {
            news = 1
            turns = true
            backLeaves = true
        }
        val phone = FakePhone(w)
        val r = phone.run(task(open, go))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "Back", "press Go online").inOrder()
        assertThat(phone.now).isLessThan(20_000)
    }

    @Test
    fun `a page that lost its words is opened anew, without going back`() {
        val w = Taxi().apply {
            wordless = true
            backLeaves = true
        }
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "open at its start", "press Go online").inOrder()
        assertThat(phone.now).isLessThan(20_000)
    }

    @Test
    fun `a page that never says a word is opened anew only once, and then the user is asked`() {
        val w = Taxi().apply { mute = true }
        val phone = FakePhone(w)
        phone.onAsk = { _, _ -> listOf(RunEvent.Stop(phone.now, StopReason.USER)) }
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Stopped::class.java)
        assertThat(w.log).containsExactly("open", "open at its start").inOrder()
    }

    @Test
    fun `an app that looks completely new after an update is asked about soon`() {
        val w = Taxi().apply {
            renewed = true
            backLeaves = true
        }
        var asked = 0L
        val phone = FakePhone(w)
        phone.onAsk = { q, p ->
            asked = p.now
            assertThat(q).isInstanceOf(Question.Show::class.java)
            listOf(p.user("Start my shift"))
        }
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        // Something may lie on top of the page, so "Back" once. That led out of the app. When it starts anew, nothing lies on top.
        assertThat(w.log).containsExactly("open", "Back", "open at its start", "user:finger Start my shift").inOrder()
        assertThat(asked).isLessThan(12_000)
    }

    @Test
    fun `a page is known by its words when an update changed all ids`() {
        val w = Taxi().apply {
            newIds = true
            backLeaves = true
            newButtonName = "Start"
        }
        val phone = FakePhone(w).apply { onAsk = { _, p -> listOf(p.user("Start")) } }
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        // This is the page, only the button is new. Going back would lead away from it.
        assertThat(w.log).containsExactly("open", "user:finger Start").inOrder()
    }

    @Test
    fun `a page that only shows how far something is isn't loading`() {
        val w = Taxi().apply {
            asleepUntil = 100_000
            asleep = { node(com.zqh7y.showonce.model.Node(role = com.zqh7y.showonce.model.Role.METER, box = Box(40, 600, 1040, 640))) }
        }
        val phone = FakePhone(w)
        phone.onAsk = { _, p -> listOf(RunEvent.Stop(p.now, StopReason.USER)) }
        phone.run(task(open, go))
        // Another page than the one with the button: back to it soon.
        assertThat(w.log.take(2)).containsExactly("open", "Back").inOrder()
        assertThat(phone.now).isLessThan(45_000)
    }

    @Test
    fun `a grey button is waited for`() {
        val w = Taxi().apply { disabledUntil = 6_000 }
        assertThat(FakePhone(w).run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "press Go online").inOrder()
    }

    @Test
    fun `already online and already on are left alone`() {
        val w = Taxi().apply {
            online = true
            radio = true
        }
        val r = FakePhone(w).run(task(open, go, radio))
        assertThat(w.log).containsExactly("open")
        assertThat(r.notes.map { (it as RunNote.Already).step.id }).containsExactly("s1", "s2")
        assertThat(r.steps).isEqualTo(1)
    }

    // ---- When nothing is to be seen after a press ---------------------------------------------------------------------

    private fun opens(page: Taxi.() -> Unit) = Expected(newScreen = true, anyChange = true, screen = Look(shown(page)).print(hash))

    private val write = Step("w", StepKind.PRESS, marks.of(shown { help = true }, "Write to us"))
    private val help = Step("h", StepKind.PRESS, marks.of(shown(), "Help", after = shown { help = true }), expected = opens { help = true })
    private val second: Taxi.() -> Unit = {
        questions = true
        question = 2
    }
    private val next = Step("n", StepKind.PRESS, marks.of(shown { questions = true }, "Next", after = shown(second)), expected = Expected(anyChange = true))
    private val cup = Step("c", StepKind.PRESS, marks.of(shown { questions = true }, "One cup more"), expected = Expected(anyChange = true))

    /** On the virtual phone "Start training" was pressed a second time after 2.5 seconds, and that ended the training again. */
    @Test
    fun `a late answer is waited for, and nothing is pressed a second time`() {
        val steps = mapOf("Go online" to go, "Radio" to radio, "Next" to next, "Next " to next.copy(expected = opens(second)), "One cup more" to cup)
        for (millis in 0L..7_500L step 250) {
            for ((name, s) in steps) {
                val w = Taxi().apply {
                    questions = true
                    late = millis
                }
                val r = FakePhone(w).run(task(open, s))
                assertWithMessage("$name after $millis ms").that(w.log).containsExactly("open", "press ${name.trim()}").inOrder()
                assertThat(r).isInstanceOf(RunResult.Done::class.java)
            }
        }
    }

    @Test
    fun `as long as a circle turns, there is no question`() {
        val w = Taxi().apply {
            late = 20_000
            spins = true
        }
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "press Go online").inOrder()
        assertThat(phone.questions).isEmpty()
        assertThat(phone.effects).contains(RunEffect.StillLoading)
    }

    @Test
    fun `what opens another page is pressed once more with a finger, and that is remembered`() {
        val w = Taxi().apply { onlyFingers = true }
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, help, write))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "press Help", "finger Help", "press Write to us").inOrder()
        val tomorrow = Taxi().apply { onlyFingers = true }
        assertThat(FakePhone(tomorrow).run(checkNotNull(phone.saved))).isInstanceOf(RunResult.Done::class.java)
        assertThat(tomorrow.log).containsExactly("open", "finger Help", "press Write to us").inOrder()
    }

    @Test
    fun `a last press that did nothing is asked about, and never pressed again`() {
        for (late in listOf(0L, 3_000L, 12_000L)) {
            val w = Taxi().apply { if (late == 0L) deaf = 99 else this.late = late }
            val phone = FakePhone(w).apply { onAsk = { q, p -> listOf(if (q is Question.DidItWork) RunEvent.Stop(p.now, StopReason.USER) else p.user("Help")) } }
            val r = phone.run(task(open, help))
            assertWithMessage("$late").that(w.log).containsExactly("open", "press Help").inOrder()
            assertWithMessage("$late").that(phone.questions).hasSize(if (late == 3_000L) 0 else 1)
            assertWithMessage("$late").that(r is RunResult.Done).isEqualTo(late == 3_000L)
        }
    }

    @Test
    fun `a last press that changed nothing during the show is done`() {
        val w = Taxi().apply { deaf = 99 }
        val phone = FakePhone(w)
        // "Copy the link": nobody saw anything the first time, so nothing is missing now.
        assertThat(phone.run(task(open, help.copy(expected = Expected())))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "press Help").inOrder()
        assertThat(phone.questions).isEmpty()
    }

    @Test
    fun `a press that nobody hears is asked about, and from then on a finger does it`() {
        for (once in listOf(false, true)) {
            val w = Taxi().apply { onlyFingers = true }
            val phone = FakePhone(w).apply {
                onAsk = { q, _ -> if (q is Question.DidItWork) listOf(RunEvent.Answered(false, now)) else emptyList() }
                onTurn = { _, p -> listOf(p.user("Go online")) }
            }
            assertThat(phone.run(task(open, go.copy(once = once)))).isInstanceOf(RunResult.Done::class.java)
            assertThat(w.log).containsExactly("open", "press Go online", "user:finger Go online").inOrder()
            val tomorrow = Taxi().apply { onlyFingers = true }
            val again = FakePhone(tomorrow)
            assertThat(again.run(checkNotNull(phone.saved))).isInstanceOf(RunResult.Done::class.java)
            assertThat(tomorrow.log).containsExactly("open", "finger Go online").inOrder()
            assertThat(again.questions).isEmpty()
        }
    }

    @Test
    fun `it worked without any sign, and it is never asked again`() {
        // During the show something changed by chance, a clock for example.
        val w = Taxi().apply {
            questions = true
            deaf = 99
        }
        val phone = FakePhone(w).apply { onAsk = { q, _ -> if (q is Question.DidItWork) listOf(RunEvent.Answered(true, now)) else emptyList() } }
        assertThat(phone.run(task(open, cup))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).hasSize(1)
        val tomorrow = Taxi().apply {
            questions = true
            deaf = 99
        }
        val again = FakePhone(tomorrow)
        assertThat(again.run(checkNotNull(phone.saved))).isInstanceOf(RunResult.Done::class.java)
        assertThat(again.questions).isEmpty()
        assertThat(tomorrow.log).containsExactly("open", "press One cup more").inOrder()
    }

    @Test
    fun `something that sends is never pressed twice`() {
        val w = Taxi().apply { deaf = 5 }
        val phone = FakePhone(w).apply { onAsk = { q, _ -> if (q is Question.DidItWork) listOf(RunEvent.Answered(true, now)) else emptyList() } }
        assertThat(phone.run(task(open, go.copy(once = true)))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log.count { "Go online" in it }).isEqualTo(1)
        assertThat(phone.questions.single()).isInstanceOf(Question.DidItWork::class.java)
    }

    @Test
    fun `a refused press goes on with a finger`() {
        val w = Taxi()
        val phone = FakePhone(w).apply { outcome = { a -> if (a is Action.Press && !a.byFinger) Outcome.REFUSED else null } }
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "finger Go online").inOrder()
    }

    /** Android waits five seconds for the app. After that it says "no", although the app still does it later. */
    @Test
    fun `whatever Android says about a press, a message goes out once`() {
        for (answer in listOf(Outcome.UNSURE, Outcome.REFUSED)) {
            for (millis in listOf(0L, 1_000L, 3_000L, 7_000L)) {
                val w = Taxi().apply { late = millis }
                val phone = FakePhone(w).apply { says = { a -> answer.takeIf { a is Action.Press } } }
                val r = phone.run(task(open, go.copy(once = true)))
                assertWithMessage("$answer after $millis ms: ${phone.questions}").that(r).isInstanceOf(RunResult.Done::class.java)
                assertWithMessage("$answer after $millis ms").that(w.log).containsExactly("open", "press Go online").inOrder()
                assertThat(checkNotNull(phone.far).sent).containsExactly("s1")
            }
        }
    }

    @Test
    fun `an app that didn't answer in time isn't pressed a second time`() {
        val w = Taxi().apply { late = 3_000 }
        val phone = FakePhone(w).apply { says = { a -> Outcome.UNSURE.takeIf { a is Action.Press } } }
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "press Go online").inOrder()
    }

    @Test
    fun `without an Enter key it is the user's turn at once`() {
        val w = Taxi().apply { questions = true }
        val phone = FakePhone(w).apply {
            outcome = { a -> if (a is Action.Enter) Outcome.REFUSED else null }
            onTurn = { _, _ -> listOf(RunEvent.GoOn(now)) }
        }
        val page = shown { questions = true }
        val enter = Step("e", StepKind.ENTER, MarkMaker.mark(page, page.nodes.indexOfFirst { it.editable }, hash), once = true)
        assertThat(phone.run(task(open, enter))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.turns.single().reason).isEqualTo(YourTurnReason.KEYBOARD)
        assertThat(phone.now).isLessThan(6_000)
        assertThat(phone.questions).isEmpty()
    }

    @Test
    fun `a message that Android refused is asked about, and is not sent again`() {
        val w = Taxi()
        val phone = FakePhone(w).apply {
            outcome = { a -> if (a is Action.Press) Outcome.REFUSED else null }
            onAsk = { q, _ -> if (q is Question.DidItWork) listOf(RunEvent.Answered(false, now)) else emptyList() }
            onTurn = { _, p -> listOf(p.user("Go online")) }
        }
        assertThat(phone.run(task(open, go.copy(once = true)))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "user:finger Go online").inOrder()
        assertThat(phone.saved?.steps?.last()?.byFinger).isTrue()
    }

    @Test
    fun `a button that changed at the last moment is looked for again`() {
        val w = Taxi()
        var first = true
        val phone = FakePhone(w).apply { outcome = { a -> if (a is Action.Press && first) Outcome.CHANGED.also { first = false } else null } }
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "press Go online").inOrder()
    }

    @Test
    fun `two buttons with the same name need a question, and never again after the answer`() {
        val other = marks.of(shown { button = "Start" }, "Start")
        // The mark fits both buttons equally well.
        val step = go.copy(mark = other.copy(text = "Go online", viewId = null, idIsUnique = false, neighbours = emptyList(), path = emptyList(), after = null))
        val w = Taxi().apply { twins = true }
        val phone = FakePhone(w).apply { onAsk = { q, _ -> if (q is Question.Which) listOf(RunEvent.Chosen(0, now)) else emptyList() } }
        val r = phone.run(task(open, step))
        assertWithMessage("${phone.questions}\n${w.log}").that(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions.filterIsInstance<Question.Which>()).hasSize(1)
        assertThat(phone.saved?.steps?.last()?.learned).hasSize(1)
    }

    @Test
    fun `a button that is gone is shown by the user and learned`() {
        val w = Taxi().apply { newButtonName = "Begin my working day" }
        val phone = FakePhone(w).apply { onAsk = { _, p -> listOf(p.user("Begin my working day")) } }
        val r = phone.run(task(open, go))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "user:finger Begin my working day").inOrder()
        // The next day it is found without a question.
        val next = Taxi().apply { newButtonName = "Begin my working day" }
        val again = FakePhone(next)
        assertThat(again.run(checkNotNull(phone.saved))).isInstanceOf(RunResult.Done::class.java)
        assertThat(again.questions).isEmpty()
        assertThat(next.log).containsExactly("open", "press Begin my working day").inOrder()
    }

    // ---- Somebody answered, and nobody heard it ----------------------------------------------------------------------

    /** On the virtual phone a finger closed the window before the question was on the screen. Then the app waited for two minutes. */
    @Test
    fun `a pop-up that is gone needs no answer any more`() {
        val w = Taxi().apply { extra = ScreenPart("Rate us", listOf("Later", "Rate now")) }
        val phone = FakePhone(w).apply { onAsk = { _, p -> emptyList<RunEvent>().also { p.user("Later") } } }
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).containsExactly(Question.Popup)
        // It could have been left open. So the app began at its start once, and it was still there.
        assertThat(w.log).containsExactly("open", "open at its start", "user:finger Later", "press Go online").inOrder()
    }

    @Test
    fun `a window of yesterday goes away when the app begins at its start`() {
        val w = object : Taxi() {
            override fun act(a: Action, on: Screen, node: Int?, now: Long) {
                if (a is Action.Open && a.atStart) extra = null
                super.act(a, on, node, now)
            }
        }.apply { extra = ScreenPart("What is new", listOf("Later", "Read it")) }
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(w.log).containsExactly("open", "open at its start", "press Go online").inOrder()
    }

    @Test
    fun `a window where something could be lost stays open`() {
        val w = Taxi().apply { extra = ScreenPart("Your place", listOf("Cancel", "Save")) }
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, go))).isNotInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).contains(Question.Popup)
        assertThat(w.log).containsExactly("open")
    }

    @Test
    fun `a missed finger on a pop-up may press again, but only while the pop-up is there`() {
        for (gone in listOf(true, false)) {
            val w = Taxi().apply { extra = ScreenPart("Rate us", listOf("Later", "Rate now")) }
            val phone = FakePhone(w).apply {
                onAsk = { _, p ->
                    if (gone) p.user("Later")
                    listOf(RunEvent.Missed(p.now))
                }
            }
            val r = phone.run(task(open, go))
            assertThat(phone.effects.count { it == RunEffect.MissedIt }).isEqualTo(if (gone) 0 else 1)
            assertThat(r).isInstanceOf((if (gone) RunResult.Done::class else RunResult.Stopped::class).java)
        }
    }

    /** At eight in the morning nobody looks at the phone, and the net is slow. */
    @Test
    fun `a button that comes after the question is pressed when nobody else does it`() {
        for (seconds in listOf(20L, 40L, 90L)) {
            for (sends in listOf(false, true)) {
                val w = Taxi().apply {
                    asleepUntil = seconds * 1_000
                    asleep = { text("Your plan for today") }
                }
                val phone = FakePhone(w)
                assertThat(phone.run(task(open, go.copy(once = sends)))).isInstanceOf(RunResult.Done::class.java)
                assertThat(phone.questions.single()).isInstanceOf(Question.Show::class.java)
                assertThat(w.log.filter { "Go online" in it }).containsExactly("press Go online")
            }
        }
    }

    @Test
    fun `whoever was asked to press isn't overtaken`() {
        for (heard in listOf(true, false)) {
            val w = Taxi().apply {
                asleepUntil = 12_000
                asleep = { text("Your plan for today") }
            }
            var pressed = false
            val phone = FakePhone(w)
            // He reads the question and sees the button. A moment later he presses it.
            phone.before = { e, p ->
                if (e is RunEffect.LookIn && phone.questions.isNotEmpty() && !pressed && p.now > 15_500) {
                    pressed = true
                    val press = p.user("Go online")
                    listOf(RunEvent.Touched(p.now)) + if (heard) listOf(press) else emptyList()
                } else {
                    emptyList()
                }
            }
            assertThat(phone.run(task(open, go, radio))).isInstanceOf(RunResult.Done::class.java)
            assertThat(w.log.filter { "Go" in it }).containsExactly("user:finger Go online")
            assertThat(phone.questions).hasSize(1)
        }
    }

    /** "Press it again" would be the wrong thing to say when the first press sent it. */
    @Test
    fun `a finger we couldn't read is asked about, and nothing goes out twice`() {
        for (yes in listOf(true, false)) {
            val w = Taxi().apply { newButtonName = "Begin my working day" }
            val phone = FakePhone(w).apply {
                onAsk = { q, p ->
                    when (q) {
                        is Question.Show -> {
                            p.user("Begin my working day")
                            listOf(RunEvent.Touched(p.now), RunEvent.Missed(p.now))
                        }

                        is Question.DidItWork -> listOf(RunEvent.Answered(yes, p.now))

                        else -> emptyList()
                    }
                }
                onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) }
            }
            val r = phone.run(task(open, go.copy(once = true), radio))
            assertThat(r).isInstanceOf(RunResult.Done::class.java)
            assertThat((phone.questions.last() as Question.DidItWork).byUser).isTrue()
            assertThat(phone.turns).hasSize(if (yes) 0 else 1)
            assertThat(w.log.takeLast(2)).containsExactly("user:finger Begin my working day", "press Radio").inOrder()
            assertThat(r.sent).containsExactly("s1")
            assertThat(phone.effects).doesNotContain(RunEffect.MissedIt)
            // Only what the app did itself costs something.
            assertThat(r.steps).isEqualTo(2)
        }
    }

    @Test
    fun `the next page is there, and nobody heard the press that led to it`() {
        val write = Step("w", StepKind.PRESS, marks.of(shown { help = true }, "Write to us"))
        val w = Taxi().apply { helpName = "Questions and answers" }
        val phone = FakePhone(w).apply {
            onAsk = { q, p ->
                when (q) {
                    is Question.Show -> emptyList<RunEvent>().also { p.user("Questions and answers") }
                    is Question.DidItWork -> listOf(RunEvent.Answered(true, p.now))
                    else -> emptyList()
                }
            }
        }
        assertThat(phone.run(task(open, help, write))).isInstanceOf(RunResult.Done::class.java)
        assertThat((phone.questions.last() as Question.DidItWork).byUser).isTrue()
        assertThat(w.log.takeLast(2)).containsExactly("user:finger Questions and answers", "press Write to us").inOrder()
    }

    @Test
    fun `an answer of the app that comes after the question is still an answer`() {
        for (sends in listOf(false, true)) {
            for (seconds in listOf(9L, 20L, 100L)) {
                val w = Taxi().apply { late = seconds * 1_000 }
                val phone = FakePhone(w)
                val r = phone.run(task(open, go.copy(once = sends), radio))
                assertThat(r).isInstanceOf(RunResult.Done::class.java)
                // Once for each of the two buttons.
                assertThat(phone.questions.map { (it as Question.DidItWork).byUser }).containsExactly(false, false)
                assertThat(w.log).containsExactly("open", "press Go online", "press Radio").inOrder()
                assertThat(r.steps).isEqualTo(3)
            }
        }
    }

    @Test
    fun `when the page said that it failed, only the user can say that it worked`() {
        val w = Taxi().apply { complaint = "Couldn't send. Try again" }
        val phone = FakePhone(w)
        val r = phone.run(task(open, go.copy(once = true), radio))
        assertThat(phone.questions.single()).isInstanceOf(Question.DidItWork::class.java)
        assertThat((r as RunResult.Stopped).reason).isEqualTo(StopReason.NO_ANSWER)
    }

    /** The yellow ring is around the button, and the user is quicker. */
    @Test
    fun `whoever presses it himself in the last moment is asked, and nothing goes out twice`() {
        for (yes in listOf(true, false)) {
            val w = Taxi().apply { questions = true }
            val phone = FakePhone(w).apply {
                onAsk = { _, p -> listOf(RunEvent.Answered(yes, p.now)) }
                onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) }
            }
            phone.before = { e, p ->
                when {
                    e is RunEffect.Act && e.step?.id == "c" && w.cups == 0 -> listOf(RunEvent.Touched(p.now)).also { p.user("One cup more") }
                    e == RunEffect.Paused -> listOf(RunEvent.GoOn(p.now + 1_000))
                    else -> emptyList()
                }
            }
            val r = phone.run(task(open, cup.copy(once = true), radio))
            assertThat(r).isInstanceOf(RunResult.Done::class.java)
            assertThat(w.cups).isEqualTo(1)
            assertThat((phone.questions.single() as Question.DidItWork).byUser).isTrue()
            assertThat(r.sent).containsExactly("c")
        }
    }

    /** He touches the page once, under the ring. [fingers] is what is heard of it. */
    private fun fingerBefore(step: Step, answer: Boolean = true, fingers: (Taxi, FakePhone) -> List<RunEvent>): Pair<Taxi, FakePhone> {
        val w = Taxi().apply { questions = true }
        var touched = false
        val phone = FakePhone(w).apply {
            before = { e, p ->
                when {
                    e is RunEffect.Act && e.step?.id == step.id && !touched -> fingers(w, p).also { touched = true }
                    e == RunEffect.Paused -> listOf(RunEvent.GoOn(p.now + 1_000))
                    else -> emptyList()
                }
            }
            onAsk = { _, p -> listOf(RunEvent.Answered(answer, p.now)) }
            onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) }
        }
        assertThat(phone.run(task(open, step, radio))).isInstanceOf(RunResult.Done::class.java)
        assertThat(touched).isTrue()
        return w to phone
    }

    private fun heard(name: String, w: Taxi, p: FakePhone): RunEvent.UserPressed = Look(w.screen(p.now)).let { l ->
        RunEvent.UserPressed(l, l.screen.nodes.indices.first { l.face(it).name == name }, p.now)
    }

    /** Many pages never tell what was pressed, and look the same after it. */
    @Test
    fun `a finger that nobody can explain may have sent it, so he is asked`() {
        val silent = listOf<(Taxi, FakePhone) -> List<RunEvent>>(
            { _, p -> listOf(RunEvent.Touched(p.now)) },
            { _, p -> listOf(RunEvent.Touched(p.now), RunEvent.Missed(p.now)) },
            // Only the second finger is explained.
            { w, p -> listOf(RunEvent.Touched(p.now), RunEvent.Touched(p.now), heard("Radio", w, p)) },
            // For a moment there were two of them, and he pressed the other one.
            { w, p ->
                w.twins = true
                val other = Look(w.screen(p.now)).let { l -> RunEvent.UserPressed(l, l.screen.nodes.indexOfFirst { it.viewId?.endsWith("go2") == true }, p.now) }
                w.twins = false
                listOf(RunEvent.Touched(p.now), other)
            },
        )
        for (fingers in silent) {
            for (yes in listOf(true, false)) {
                val (w, phone) = fingerBefore(go.copy(once = true), yes, fingers)
                assertThat((phone.questions.single() as Question.DidItWork).byUser).isTrue()
                assertThat(phone.turns).hasSize(if (yes) 0 else 1)
                assertThat(w.log.filter { "Go online" in it }).isEmpty()
            }
        }
    }

    @Test
    fun `a finger that surely did no harm isn't asked about`() {
        val harmless = listOf<(Taxi, FakePhone) -> List<RunEvent>>(
            { w, p -> listOf(RunEvent.Touched(p.now), heard("Radio", w, p)) },
            // On our own bar.
            { _, p -> listOf(RunEvent.Touched(p.now, onPage = false)) },
            { _, p ->
                val field = Look(screen("com.taxi") { field(hint = "Note", id = "note") })
                listOf(RunEvent.Touched(p.now), RunEvent.UserPressed(field, field.screen.nodes.indexOfFirst { it.editable }, p.now))
            },
        )
        for (fingers in harmless) {
            val (w, phone) = fingerBefore(go.copy(once = true), fingers = fingers)
            assertThat(phone.questions).isEmpty()
            assertThat(w.log.count { it == "press Go online" }).isEqualTo(1)
        }
    }

    @Test
    fun `a finger before a step that sends nothing changes nothing`() {
        val (w, phone) = fingerBefore(go) { _, p -> listOf(RunEvent.Touched(p.now)) }
        assertThat(phone.questions).isEmpty()
        assertThat(w.log.count { it == "press Go online" }).isEqualTo(1)
    }

    /** One run in a chat, and a finger that nobody hears more of. [at] says when, [sends] if it presses the button that sends. */
    private fun quietFinger(button: SendButton, silent: Long, sends: Boolean, at: (RunEffect, ChatWorld, FakePhone) -> Boolean): Triple<ChatWorld, FakePhone, Boolean> {
        val w = ChatWorld(listOf("Anna", "Ben"), button).apply { silentMillis = silent }
        val phone = FakePhone(w)
        var touched = false
        phone.before = { e, p ->
            when {
                !touched && e !is RunEffect.Finish && at(e, w, p) -> {
                    touched = true
                    if (sends) p.user(button.name)
                    listOf(RunEvent.Touched(p.now))
                }

                e == RunEffect.Paused -> listOf(RunEvent.GoOn(p.now + 1_000))

                else -> emptyList()
            }
        }
        phone.onAsk = { q, p -> if (q is Question.DidItWork) listOf(RunEvent.Answered(true, p.now)) else emptyList() }
        phone.onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) }
        phone.run(ChatWorld.show(listOf("Anna", "Ben"), listOf("Anna"), button = button))
        return Triple(w, phone, touched)
    }

    /** The step before is still running, or already over: from the moment the text stands there he can be quicker. */
    @Test
    fun `whoever sends it himself before the step begins is asked, and it isn't sent again`() {
        for (button in listOf(SendButton(says = "Send", id = "send"), SendButton("OK", id = "b7"))) {
            for (silent in listOf(0L, 5_000L, 12_000L)) {
                var count = 0
                for (k in 1..30) {
                    var n = 0
                    val (w, phone, touched) = quietFinger(button, silent, sends = true) { _, w, p -> w.isWritten("keep the streak", p.now) && ++n == k }
                    if (!touched) break
                    count++
                    val where = "${button.name}, silent for $silent, moment $k\n${w.log.joinToString("\n")}"
                    assertWithMessage(where).that(w.got.map { it.first }).containsExactly("Anna")
                    assertWithMessage(where).that(w.again).isEmpty()
                    assertWithMessage(where).that(phone.questions.filter { (it as? Question.DidItWork)?.byUser == true }).hasSize(1)
                }
                assertThat(count).isAtLeast(3)
            }
        }
    }

    @Test
    fun `a finger before the text was typed can't have sent it, so nobody is asked`() {
        var count = 0
        for (k in 1..60) {
            var n = 0
            var typed = false
            val (w, phone, touched) = quietFinger(SendButton("OK", id = "b7"), 0, sends = false) { e, w, p ->
                typed = typed || w.isWritten("keep the streak", p.now)
                !typed && e !is RunEffect.Count && e !is RunEffect.CheckStart && ++n == k
            }
            if (!touched) break
            count++
            assertWithMessage("moment $k").that(phone.questions).isEmpty()
            assertWithMessage("moment $k").that(w.got.map { it.first }).containsExactly("Anna")
        }
        assertThat(count).isAtLeast(5)
    }

    /** Nothing is typed here. What he touched before the app opened its page did no harm, what he touched on that page may have. */
    @Test
    fun `without a text only a finger on the page counts`() {
        for (onPage in listOf(true, false)) {
            val w = Taxi()
            var touched = false
            var opened = false
            val phone = FakePhone(w)
            phone.before = { e, p ->
                val now = if (onPage) opened else e is RunEffect.Act
                opened = opened || w.log.isNotEmpty()
                when {
                    now && !touched -> listOf(RunEvent.Touched(p.now)).also { touched = true }
                    e == RunEffect.Paused -> listOf(RunEvent.GoOn(p.now + 1_000))
                    else -> emptyList()
                }
            }
            phone.onAsk = { _, p -> listOf(RunEvent.Answered(true, p.now)) }
            phone.run(task(open, go.copy(once = true), radio))
            assertThat(touched).isTrue()
            assertThat(phone.questions).hasSize(if (onPage) 1 else 0)
            assertThat(w.log.count { it == "press Go online" }).isEqualTo(if (onPage) 0 else 1)
        }
    }

    /** He always types himself, and the app sends. His fingers on the keyboard are no reason to ask. */
    @Test
    fun `whoever types himself is only asked when his text is gone`() {
        for (sends in listOf(true, false)) {
            val button = SendButton("OK", id = "b7")
            val shown = ChatWorld.show(listOf("Anna", "Ben"), listOf("Anna"), button = button)
            val his = shown.copy(steps = shown.steps.map { if (it.kind == StepKind.TYPE) it.copy(doer = Doer.USER) else it })
            val w = ChatWorld(listOf("Anna", "Ben"), button)
            val phone = FakePhone(w)
            phone.onTurn = { _, p ->
                w.drafts["Anna"] = "see you at eight"
                if (sends) p.user("OK")
                listOf(RunEvent.Touched(p.now), RunEvent.Touched(p.now), RunEvent.GoOn(p.now))
            }
            phone.onAsk = { _, p -> listOf(RunEvent.Answered(true, p.now)) }
            phone.run(his)
            assertThat(w.got).containsExactly("Anna" to "see you at eight")
            assertThat(w.again).isEmpty()
            assertThat(phone.questions).hasSize(if (sends) 1 else 0)
        }
    }

    @Test
    fun `a finger before the first step pauses the run as soon as that step would begin`() {
        val ask = Step("s5", StepKind.TYPE, marks.of(shown(), "Go online"), values = StepValues(askText = true))
        for (t in listOf(task(open, go), task(open, go, ask), task(open, go.copy(once = true)))) {
            for (inTexts in listOf(false, true)) {
                val m = RunMachine()
                m.on(RunEvent.Start(t, now = 0))
                val texts = ask in t.steps
                if (!inTexts) assertThat(m.on(RunEvent.Touched(10))).isEmpty()
                val out = m.on(RunEvent.Checked(null)).toMutableList()
                if (inTexts && texts) assertThat(m.on(RunEvent.Touched(10))).isEmpty()
                if (texts) out += m.on(RunEvent.Texts(emptyMap()))
                if (inTexts && !texts) continue
                assertThat(m.state).isInstanceOf(RunState.Paused::class.java)
                assertThat(out.last()).isEqualTo(RunEffect.Paused)
                assertThat(out.none { it is RunEffect.LookIn || it is RunEffect.Act || it is RunEffect.Count }).isTrue()
                assertThat(m.on(RunEvent.Looked(Look(shown()), 20))).isEmpty()
                val on = m.on(RunEvent.GoOn(30))
                assertThat(on.first()).isEqualTo(RunEffect.GoesOn)
                assertThat(on.any { it is RunEffect.LookIn || it == RunEffect.Count(3) }).isTrue()
                assertThat(on).doesNotContain(RunEffect.Paused)
            }
        }
    }

    /** He closed the window, as he was asked to. The next finger isn't an answer any more. */
    @Test
    fun `a finger after the window was closed is no yes for the next press`() {
        for (again in listOf(true, false)) {
            val w = ChatWorld(listOf("Anna", "Ben")).apply { popupIn = "Anna" }
            val phone = FakePhone(w)
            var closedAt = -1L
            var second = false
            phone.before = { e, p ->
                when {
                    e is RunEffect.LookIn && phone.questions.isNotEmpty() && closedAt < 0 -> {
                        closedAt = p.now
                        listOf(RunEvent.Touched(p.now)).also { p.user("Later") }
                    }

                    again && !second && closedAt >= 0 && p.now > closedAt + 700 -> listOf(RunEvent.Touched(p.now)).also { second = true }

                    e == RunEffect.Paused -> listOf(RunEvent.GoOn(p.now + 1_000))

                    else -> emptyList()
                }
            }
            phone.run(ChatWorld.show(listOf("Anna", "Ben"), listOf("Anna")))
            assertThat(closedAt).isAtLeast(0)
            assertThat(phone.effects.count { it == RunEffect.Paused }).isEqualTo(if (again) 1 else 0)
            assertThat(w.got.map { it.first }).containsExactly("Anna")
        }
    }

    /** "Did it work?" stands there, he lays a finger on the page, and only then the page says yes. */
    @Test
    fun `a finger during a question that the page answers itself pauses the run`() {
        for (touches in listOf(true, false)) {
            val w = Taxi().apply { late = 12_000 }
            val phone = FakePhone(w)
            var touched = false
            phone.before = { e, p ->
                if (phone.questions.isNotEmpty()) w.late = 0
                when {
                    touches && !touched && e is RunEffect.LookIn && phone.questions.isNotEmpty() -> listOf(RunEvent.Touched(p.now)).also { touched = true }
                    e == RunEffect.Paused -> listOf(RunEvent.GoOn(p.now + 1_000))
                    else -> emptyList()
                }
            }
            assertThat(phone.run(task(open, go, radio))).isInstanceOf(RunResult.Done::class.java)
            assertThat(phone.questions.single()).isInstanceOf(Question.DidItWork::class.java)
            assertThat(phone.effects.count { it == RunEffect.Paused }).isEqualTo(if (touches) 1 else 0)
            assertThat(w.log.last()).isEqualTo("press Radio")
        }
    }

    @Test
    fun `money is the user's turn, the app never presses it`() {
        val w = Taxi()
        val phone = FakePhone(w).apply { onTurn = { _, p -> listOf(p.user("Pay 45 ₪")) } }
        val r = phone.run(task(open, pay, radio))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.turns.single().reason).isEqualTo(YourTurnReason.MONEY)
        assertThat(w.log).containsExactly("open", "user:finger Pay 45 ₪", "press Radio").inOrder()
        // Only what the app did itself costs something.
        assertThat(r.steps).isEqualTo(2)
    }

    @Test
    fun `a button that became money since the show is the user's turn too`() {
        val w = Taxi().apply { button = "Go online for 45 ₪" }
        val phone = FakePhone(w)
        phone.run(task(open, go))
        assertThat(w.log.none { "Go online" in it }).isTrue()
    }

    @Test
    fun `nobody presses, the run ends after two minutes without an error`() {
        val w = Taxi()
        val r = FakePhone(w).run(task(open, pay)) as RunResult.Stopped
        assertThat(r.reason).isEqualTo(StopReason.NO_PRESS)
        assertThat(r.millis).isAtLeast(120_000)
        assertThat(r.millis).isLessThan(130_000)
    }

    @Test
    fun `emergency buttons end the run`() {
        val sos = Step("s9", StepKind.PRESS, marks.of(shown(), "SOS"))
        val w = Taxi()
        val r = FakePhone(w).run(task(open, sos, go)) as RunResult.Failed
        assertThat(r.reason).isEqualTo(FailReason.DANGER)
        assertThat(w.log).containsExactly("open")
    }

    @Test
    fun `a bank in front ends the run`() {
        val w = Taxi()
        val phone = FakePhone(w).apply {
            before = { e, _ ->
                if (e is RunEffect.Progress && e.done == 2) w.bank = true
                emptyList()
            }
        }
        val r = phone.run(task(open, go)) as RunResult.Failed
        assertThat(r.reason).isEqualTo(FailReason.OFF_LIMITS)
        assertThat(w.log).containsExactly("open")
    }

    @Test
    fun `between two pages there is nothing but the bars of the system, and that is no question`() {
        val w = Taxi().apply { onlyBars = 6 }
        val phone = FakePhone(w)
        val r = phone.run(task(open, go))
        assertThat(w.onlyBars).isEqualTo(0)
        assertThat(phone.turns).isEmpty()
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `a big notification goes away by itself, and only one that stays is for the user`() {
        val w = Taxi().apply { notice = 5_000 }
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.turns).isEmpty()
        assertThat(w.log).containsExactly("open", "press Go online").inOrder()

        val rings = Taxi().apply { notice = 60_000 }
        val other = FakePhone(rings).apply { onTurn = { _, _ -> emptyList<RunEvent>().also { rings.notice = 0 } } }
        assertThat(other.run(task(open, go))).isInstanceOf(RunResult.Done::class.java)
        assertThat(other.turns.single().reason).isEqualTo(YourTurnReason.SYSTEM_DIALOG)
    }

    @Test
    fun `a system question is answered by the user, then the run goes on`() {
        val w = Taxi().apply { extra = ScreenPart("Allow Taxi to use the microphone?", listOf("Allow", "Don't allow"), "com.android.permissioncontroller") }
        val phone = FakePhone(w).apply { onTurn = { _, _ -> emptyList<RunEvent>().also { w.extra = null } } }
        val r = phone.run(task(open, go))
        assertThat(phone.turns.single().reason).isEqualTo(YourTurnReason.SYSTEM_DIALOG)
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "press Go online").inOrder()
    }

    @Test
    fun `stop at every single moment, and nothing is pressed after it`() {
        val all = FakePhone(Taxi()).also { it.run(task(open, go, radio)) }.effects.size
        for (k in 1..all) {
            val w = Taxi()
            val phone = FakePhone(w)
            var n = 0
            var log = -1
            phone.before = { e, p ->
                if (++n == k && e !is RunEffect.Finish) {
                    log = w.log.size
                    listOf(RunEvent.Stop(p.now))
                } else {
                    emptyList()
                }
            }
            val r = phone.run(task(open, go, radio))
            if (log >= 0) {
                assertWithMessage("stop at $k").that(r).isInstanceOf(RunResult.Stopped::class.java)
                assertWithMessage("presses after stop at $k").that(w.log).hasSize(log)
            }
        }
    }

    @Test
    fun `screen off and calls stop the run`() {
        for (why in listOf(StopReason.SCREEN_OFF, StopReason.CALL, StopReason.SERVICE_GONE)) {
            val phone = FakePhone(Taxi()).apply { before = { e, p -> if (e is RunEffect.Progress && e.done == 2) listOf(RunEvent.Stop(p.now, why)) else emptyList() } }
            assertThat((phone.run(task(open, go, radio)) as RunResult.Stopped).reason).isEqualTo(why)
        }
    }

    @Test
    fun `a touch pauses, go on finishes`() {
        val w = Taxi()
        var touched = false
        val phone = FakePhone(w).apply {
            before = { e, p ->
                if (e is RunEffect.Act && e.step?.id == "s1" && !touched) {
                    touched = true
                    listOf(RunEvent.Touched(p.now), RunEvent.GoOn(p.now))
                } else {
                    emptyList()
                }
            }
        }
        val r = phone.run(task(open, go, radio))
        assertThat(phone.effects).contains(RunEffect.Paused)
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log.count { "Go online" in it }).isEqualTo(1)
    }

    @Test
    fun `a touch while the press is on its way doesn't make it happen twice`() {
        val w = Taxi()
        val phone = FakePhone(w).apply {
            during = { e, p -> if (e.step?.id == "s1") listOf(RunEvent.Touched(p.now)) else emptyList() }
            before = { e, p -> if (e == RunEffect.Paused) listOf(RunEvent.GoOn(p.now)) else emptyList() }
        }
        val r = phone.run(task(open, go.copy(once = true), radio))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(r.sent).containsExactly("s1")
        assertThat(w.log.count { "line" in it }).isEqualTo(1)
    }

    @Test
    fun `the first run is careful, later runs are fast`() {
        val rings = { t: Task, s: Speed -> FakePhone(Taxi()).also { it.run(t, s) }.effects.filterIsInstance<RunEffect.Act>().map { it.ring }.toSet() - 0L }
        assertThat(rings(task(open, go, hasRun = false), Speed.FAST)).containsExactly(700L)
        assertThat(rings(task(open, go), Speed.NORMAL)).containsExactly(250L)
        assertThat(rings(task(open, go), Speed.FAST)).containsExactly(80L)
    }

    @Test
    fun `run up to a step, so that the user can show something there`() {
        val w = Taxi()
        assertThat(FakePhone(w).run(task(open, go, radio), until = 2)).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsExactly("open", "press Go online").inOrder()
    }

    @Test
    fun `an app that never comes to the front fails with a reason`() {
        val w = Taxi()
        val phone = FakePhone(w).apply { outcome = { a -> if (a is Action.Open) Outcome.DONE else null } }
        assertThat((phone.run(task(open, go)) as RunResult.Failed).reason).isEqualTo(FailReason.NOT_OPENED)
    }

    /** While the screen is read aloud nothing of ours can touch the glass. */
    @Test
    fun `what only a real finger can do is the user's turn, and never counts as done before he did it`() {
        val swipe = Step("up", StepKind.SWIPE, values = StepValues(appPackage = "com.taxi", swipe = Swipe.UP, x = 0.9f, y = 0.6f))
        for (step in listOf(swipe, go.copy(byFinger = true))) {
            val w = Taxi()
            var answers = false
            val phone = FakePhone(w).apply {
                outcome = { a -> Outcome.HIS.takeIf { a is Action.SwipeOver || a is Action.Press && a.byFinger } }
                onTurn = { _, p ->
                    answers = true
                    listOf(if (step === swipe) RunEvent.GoOn(now) else p.user("Go online"))
                }
            }
            assertThat(phone.run(task(open, step))).isInstanceOf(RunResult.Done::class.java)
            assertThat(answers).isTrue()
            assertThat(phone.turns).hasSize(1)
            assertThat(phone.questions).isEmpty()
            assertThat(w.log.filterNot { it.startsWith("user:") }).containsExactly("open")
        }
    }
}
