package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/**
 * "I'll do this one myself." The app shows where, and waits. It never does such a step itself, whatever kind of step it is, and
 * whatever the user was asked before.
 */
class DoerTest {
    private val hash = WordHash("m")

    /** A page with something for every kind of step. Nothing has an id. The big button is there twice, and once during the show. */
    private class Everything(val twins: Boolean = true) : World() {
        var app = "com.home"
        var online = 0
        var radio = false
        var loadsUntil = 0L
        var draft: String? = null
        var typed = false
        var sent = false

        override fun screen(now: Long): Screen = when {
            app != "com.taxi" -> screen(app) { icon("Taxi") }

            now < loadsUntil -> screen("com.taxi", title = "Shift") { text("Loading…") }

            else -> screen("com.taxi", title = "Shift") {
                text("Good morning", box = Box(40, 100, 700, 160))
                if (!twins) button("Go online", box = Box(300, 200, 780, 320))
                if (twins) for (left in listOf(40, 560)) button("Go online", box = Box(left, 200, left + 480, 320))
                text("You were online $online times", box = Box(40, 340, 700, 390))
                switchRow("Radio", checked = radio, switchId = null, box = Box(40, 400, 1_040, 520))
                if (!sent) field("Your answer", text = draft, box = Box(40, 540, 1_040, 660))
                list(box = Box(0, 680, 1_080, 1_100)) {
                    for ((k, name) in listOf("Anna", "Ben", "Dana").withIndex()) row(box = Box(0, 680 + k * 140, 1_080, 820 + k * 140)) { text(name) }
                }
                text("December 2026", box = Box(300, 1_110, 800, 1_170))
                for (d in 1..31) button("$d", box = Box(40 + d % 7 * 140, 1_180 + d / 7 * 120, 180 + d % 7 * 140, 1_300 + d / 7 * 120))
                button("Finish", box = Box(40, 1_900, 1_040, 2_020))
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) app = a.packageName
            if (a !is Action.Press) return note("$a")
            val name = Look(on).face(checkNotNull(node)).name
            note("$name")
            if (name == "Go online") online++
            if (name == "Radio") radio = !radio
        }
    }

    private val page = Everything(twins = false).apply { app = "com.taxi" }.screen(0)
    private val open = Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = "com.taxi", appName = "Taxi"))
    private val finish = Step("finish", StepKind.PRESS, mark("Finish"))

    /** Nothing in it says which one of two equal buttons it was. */
    private fun mark(name: String): Mark {
        val look = Look(page)
        val n = page.nodes.indices.first { i -> page.nodes[i].let { it.clickable && look.face(i).name == name || it.hint == name } }
        return MarkMaker.mark(page, n, hash).copy(neighbours = emptyList(), path = emptyList())
    }

    /** One step of every kind that belongs to the user, as a file or an old version of a task may have it. */
    private fun mine(kind: StepKind): Step {
        val chosen = StepValues(yourTurn = YourTurnReason.CHOSEN)
        val (name, values) = when (kind) {
            StepKind.PRESS, StepKind.HOLD, StepKind.YOUR_TURN -> "Go online" to chosen
            StepKind.SET_SWITCH -> "Radio" to chosen.copy(switchOn = true)
            StepKind.TYPE -> "Your answer" to chosen.copy(text = "yes")
            StepKind.ENTER -> "Your answer" to chosen
            StepKind.PICK_IN_LIST -> "Ben" to chosen
            StepKind.PICK_DATE -> "17" to chosen.copy(date = "2026-12-17", dateLabel = "17")
            StepKind.SWIPE -> null to chosen.copy(appPackage = "com.taxi", swipe = Swipe.UP, x = 0.5f, y = 0.8f)
            StepKind.PRESS_PLACE -> null to chosen.copy(appPackage = "com.taxi", x = 0.5f, y = 0.9f)
            StepKind.OPEN_APP -> null to chosen.copy(appPackage = "com.taxi", appName = "Taxi")
            StepKind.BACK, StepKind.HOME -> null to chosen
        }
        return Step("mine", kind, name?.let(::mark), values = values, doer = Doer.USER, expected = Expected(anyChange = true))
    }

    private fun task(vararg s: Step) = Task("t", "Taxi", s.toList(), salt = "m", hasRun = true)

    private fun isMine(e: RunEffect): Boolean = e is RunEffect.Act && e.step?.id == "mine"

    /** Everything he can do when he is asked. */
    private enum class Answers(val events: (Question, FakePhone) -> List<RunEvent>) {
        FIRST({ q, p -> if (q is Question.Which) listOf(RunEvent.Chosen(0, p.now)) else emptyList() }),
        SECOND({ q, p -> if (q is Question.Which) listOf(RunEvent.Chosen(q.nodes.lastIndex, p.now)) else emptyList() }),
        NONE_OF_THEM({ q, p -> if (q is Question.Which) listOf(RunEvent.Chosen(null, p.now)) else emptyList() }),
        PRESSES_IT({ q, p -> if (q is Question.Which) listOf(p.user("Go online")) else emptyList() }),
        YES({ q, p -> if (q is Question.Which) listOf(RunEvent.Chosen(0, p.now)) else listOf(RunEvent.Answered(true, p.now)) }),
        NOTHING({ _, _ -> emptyList() }),
    }

    @Test
    fun `it is never done by the app, whatever kind it is and whatever he answers`() {
        for (kind in StepKind.entries) {
            for (answers in Answers.entries) {
                for (doubles in listOf(true, false)) {
                    for (saysGoOn in listOf(true, false)) {
                        val step = mine(kind).let { s -> if (doubles || s.kind != StepKind.PRESS) s else s.copy(mark = mark("Anna")) }
                        val app = Everything()
                        val phone = FakePhone(app).apply {
                            onAsk = answers.events
                            onTurn = { _, p -> if (saysGoOn) listOf(RunEvent.GoOn(p.now)) else emptyList() }
                        }
                        val r = phone.run(task(open, step, finish), today = LocalDate.of(2026, 12, 17))
                        val what = "$kind, $answers, twins $doubles, says go on $saysGoOn: ${app.log}, $r"
                        assertWithMessage(what).that(phone.effects.filter(::isMine)).isEmpty()
                        assertWithMessage(what).that(app.log.filterNot { it.startsWith("user:") || it.startsWith("Open") || it == "Finish" }).isEmpty()
                        // It is his turn, or he was asked where it is: "press the right one yourself".
                        assertWithMessage(what).that(phone.turns.isNotEmpty() || phone.questions.isNotEmpty()).isTrue()
                        if (saysGoOn && phone.turns.isNotEmpty()) assertWithMessage(what).that(r).isInstanceOf(RunResult.Done::class.java)
                        // The opening and the end are the app's.
                        if (r is RunResult.Done) assertWithMessage(what).that(r.steps).isEqualTo(2)
                    }
                }
            }
        }
    }

    @Test
    fun `after the question which button it is, the ring is around that one, and he presses it`() {
        for (number in 0..1) {
            val app = Everything()
            var asked: Question.Which? = null
            val phone = FakePhone(app).apply {
                onAsk = { q, p ->
                    asked = q as Question.Which
                    listOf(RunEvent.Chosen(number, p.now))
                }
                onTurn = { t, p ->
                    val n = checkNotNull(t.node)
                    val look = checkNotNull(t.look)
                    assertThat(look.screen.nodes[n].box).isEqualTo(checkNotNull(asked).let { it.look.screen.nodes[it.nodes[number]].box })
                    app.byUser = true
                    app.act(Action.Press(n, hold = false, byFinger = true), look.screen, n, p.now)
                    app.byUser = false
                    listOf(RunEvent.UserPressed(look, n, p.now))
                }
            }
            val r = phone.run(task(open, mine(StepKind.PRESS), finish))
            assertThat(app.log.drop(1)).containsExactly("user:Go online", "Finish").inOrder()
            assertThat(phone.turns.map { it.reason }).containsExactly(YourTurnReason.CHOSEN)
            assertThat(r).isInstanceOf(RunResult.Done::class.java)
        }
    }

    /** Nobody hears a swipe, so there is no ring, and he says when it is done. */
    @Test
    fun `his swipe begins when the page is there, and ends when he says so`() {
        val app = Everything().apply { loadsUntil = 4_000 }
        var at = 0L
        val phone = FakePhone(app).apply {
            onTurn = { t, p ->
                at = p.now
                assertThat(t.node).isNull()
                listOf(RunEvent.GoOn(p.now + 1_000))
            }
        }
        val r = phone.run(task(open, mine(StepKind.SWIPE), finish))
        assertThat(at).isAtLeast(4_000L)
        assertThat(app.log.drop(1)).containsExactly("Finish")
        assertThat(phone.questions).isEmpty()
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
    }

    /** The question "which button?" would make no sense here: there is none. */
    @Test
    fun `in another app than during the show his swipe is still his`() {
        for (kind in listOf(StepKind.SWIPE, StepKind.PRESS_PLACE)) {
            val app = Everything()
            val phone = FakePhone(app).apply { onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) } }
            phone.run(task(mine(kind), open, finish))
            assertThat(phone.turns).hasSize(1)
            assertThat(phone.questions).isEmpty()
            assertThat(app.log.drop(1)).containsExactly("Finish")
        }
    }

    /** He presses into the field first, and only then he types. "Finish" in that moment would come too early. */
    @Test
    fun `what he types himself ends when he says so, or when the page goes on`() {
        for (kind in listOf(StepKind.TYPE, StepKind.ENTER)) {
            for (saysSo in listOf(true, false)) {
                val app = Everything()
                var pressedAt = 0L
                val phone = FakePhone(app).apply {
                    onTurn = { t, p ->
                        assertThat(t.reason).isEqualTo(YourTurnReason.KEYBOARD)
                        pressedAt = p.now
                        listOf(RunEvent.UserPressed(checkNotNull(t.look), checkNotNull(t.node), p.now))
                    }
                    before = { e, p -> if (e is RunEffect.LookIn && turns.isNotEmpty() && p.now > pressedAt + 9_000 && app.app == "com.taxi" && !app.typed) typed(app, saysSo, p) else emptyList() }
                }
                val r = phone.run(task(open, mine(kind), finish))
                val what = "$kind, says so: $saysSo, ${app.log}, $r"
                assertWithMessage(what).that(app.log.drop(1)).containsExactly("typed", "Finish").inOrder()
                assertWithMessage(what).that(r).isInstanceOf(RunResult.Done::class.java)
            }
        }
    }

    private fun typed(app: Everything, saysSo: Boolean, p: FakePhone): List<RunEvent> {
        app.typed = true
        app.log += "typed"
        if (!saysSo) app.sent = true
        return if (saysSo) listOf(RunEvent.GoOn(p.now)) else emptyList()
    }

    @Test
    fun `nobody is asked for a text that he types himself, or about one that stands there already`() {
        val type = mine(StepKind.TYPE).let { it.copy(values = it.values.copy(text = null, askText = true, intoEmpty = true)) }
        val app = Everything().apply { draft = "Dear Anna" }
        val phone = FakePhone(app).apply { onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) } }
        val r = phone.run(task(open, type, finish))
        assertThat(phone.effects.filterIsInstance<RunEffect.AskTexts>()).isEmpty()
        assertThat(phone.questions).isEmpty()
        assertThat(phone.turns).hasSize(1)
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
    }

    /** "The first in the list" is somebody else every day, and today he takes the second one. The message is for whom he pressed. */
    @Test
    fun `whom he picks himself is the right person for the steps after it`() {
        for (whom in listOf("Ben", "Dana", "Anna")) {
            for (isHeard in listOf(true, false)) {
                val (r, app) = heOpens(whom, whom, isHeard)
                val what = "$whom, his press was heard: $isHeard\n${app.log.joinToString("\n")}\n$r"
                assertWithMessage(what).that(app.got.map { it.first }).containsExactly("Anna", whom).inOrder()
                assertWithMessage(what).that(r).isInstanceOf(RunResult.Done::class.java)
            }
        }
    }

    /** The list moves just when his finger comes down on Ben. Dana must not get what Ben should get. */
    @Test
    fun `when somebody else's chat opens under his finger, nobody gets anything`() {
        val (r, app) = heOpens("Ben", "Dana", isHeard = true)
        assertWithMessage("$r").that(app.got.map { it.first }).containsExactly("Anna")
        assertThat(r).isInstanceOf(RunResult.Failed::class.java)
    }

    /** The app writes to Anna, and then he opens a chat himself: he presses [whom], and the chat of [opens] comes. */
    private fun heOpens(whom: String, opens: String, isHeard: Boolean): Pair<RunResult, ChatWorld> {
        val people = listOf("Anna", "Ben", "Dana", "Tom")
        fun toTheRow(s: Step, id: String, doer: Doer) = s.copy(
            id = id + s.id,
            person = s.person?.let { Step.THE_ROW },
            doer = if (s.kind == StepKind.PICK_IN_LIST) doer else s.doer,
            values = if (s.kind == StepKind.PICK_IN_LIST) s.values.copy(byPosition = true) else s.values,
        )
        val shown = ChatWorld.show(people, listOf("Anna"))
        val first = shown.steps.map { toTheRow(it, "a", Doer.APP) }
        val second = shown.steps.drop(1).map { toTheRow(it, "b", Doer.USER) }
        val app = ChatWorld(people)
        val phone = FakePhone(app).apply {
            onTurn = { _, p ->
                val s = app.screen(p.now)
                fun row(name: String) = s.nodes.indices.first { s.nodes[it].clickable && s.below(it).any { k -> s.nodes[k].text == name } }
                app.byUser = true
                app.act(Action.Press(row(opens), hold = false, byFinger = true), s, row(opens), p.now)
                app.byUser = false
                if (isHeard) listOf(RunEvent.UserPressed(Look(s), row(whom), p.now)) else emptyList()
            }
        }
        return phone.run(shown.copy(steps = first + Step("back", StepKind.BACK) + second)) to app
    }
}
