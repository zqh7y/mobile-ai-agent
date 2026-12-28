package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.RunNote
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TokenState
import com.zqh7y.showonce.tokens.Tokens
import kotlinx.serialization.json.Json
import org.junit.Test

/** Before and after a run: how it ended, and what it costs. */
class RunTest {
    /** A task of two steps that has run before. */
    private fun tried(name: String = "Morning"): Phone {
        val p = Phone().ready().withTask(name).pressesRun(name).presses(Text.YES)
        return p.also { it.lab.online = false }.later(minutes = 5).quiet()
    }

    private fun Phone.pressesRun(name: String) = pressesTask(name).runs()

    /** One message to Anna. */
    private fun message(ask: Boolean = false): Phone {
        val p = Phone(Lab(listOf("Ben", "Anna", "Cleo"))).ready().types("new").shows {
            open("Chat")
            tap("Anna")
            send("hi")
        }
        p.presses(if (ask) Text.ASK_ME else Text.SAME_TEXT).presses(Text.RENAME).types("Anna").presses(Text.LATER)
        p.lab.got.clear()
        return p.later(days = 1).also { it.opens() }.quiet()
    }

    // ---- How it ended -----------------------------------------------------------------------------------------------

    @Test
    fun `every way to stop has its own words`() {
        val said = mapOf(
            StopReason.USER to "STOPPED(2) [*TRY_AGAIN] [STEP_WAS_WRONG]",
            StopReason.SERVICE_GONE to "STOPPED(2) [*TRY_AGAIN]",
            StopReason.SCREEN_OFF to "STOPPED_SCREEN(2) [*TRY_AGAIN]",
            StopReason.CALL to "STOPPED_CALL(2) [*TRY_AGAIN]",
            StopReason.NO_PRESS to "STOPPED_NO_PRESS(2) [*TRY_AGAIN]",
            StopReason.NO_ANSWER to "STOPPED_NO_ANSWER(2) [*TRY_AGAIN] [SHOW_STEP_AGAIN(2)]",
        )
        assertThat(said.keys).containsExactlyElementsIn(StopReason.entries)
        for ((why, line) in said) {
            val p = tried().pressesTask("Morning")
            p.quiet().runs(reason = why) { it.kind == StepKind.PRESS }
            assertWithMessage("$why").that(p.heard).containsExactly(line)
            // Whoever pressed Stop himself knows about it.
            assertThat(Effect.ComeBack in p.did).isEqualTo(why == StopReason.NO_PRESS || why == StopReason.NO_ANSWER)
            assertThat(p.runs.first().why).isEqualTo(why.name)
        }
    }

    @Test
    fun `stopped before anything was done`() {
        val p = tried().pressesTask("Morning").quiet().runs { true }
        assertThat(p.heard).containsExactly("STOPPED_EARLY")
        assertThat(p.tokens.used).isEqualTo(0)
    }

    @Test
    fun `every way to fail has its own words, and costs nothing`() {
        val said = mapOf(
            FailReason.NOT_FOUND to "STOPPED_AT(2, Go online) [*TRY_AGAIN] [SHOW_STEP_AGAIN(2)]",
            FailReason.WRONG_CHAT to "STOPPED_WRONG_CHAT(Go online) [*TRY_AGAIN] [SHOW_STEP_AGAIN(2)]",
            FailReason.DANGER to "STOPPED_DANGER(2) [*TRY_AGAIN]",
            FailReason.OFF_LIMITS to "STOPPED_BANK(2) [*TRY_AGAIN]",
            FailReason.HIDDEN to "STOPPED_HIDDEN(2) [*TRY_AGAIN]",
            FailReason.NOT_OPENED to "NOT_OPENED(Go online) [*TRY_AGAIN]",
            FailReason.CANT_START to "BUSY [*TRY_AGAIN]",
            FailReason.NOBODY to "NOBODY_GOT_IT [*TRY_AGAIN]",
        )
        assertThat(said.keys).containsExactlyElementsIn(FailReason.entries)
        for ((why, line) in said) {
            val p = tried().pressesTask("Morning")
            val step = p.task("Morning").steps[1]
            p.quiet().runs(turn = { RunResult.Failed(why, null, 1, step, 1, emptyList(), 900, emptySet()) }) { it.kind == StepKind.PRESS }
            assertWithMessage("$why").that(p.heard).containsExactly(line)
            assertThat(p.did).contains(Effect.ComeBack)
            assertThat(p.tokens.used).isEqualTo(0)
        }
    }

    @Test
    fun `every reason why it can't even start`() {
        val said = mapOf(
            StartProblem.SERVICE_OFF to "NEEDS_SWITCH [TURN_ON]",
            StartProblem.LOCKED to "LOCKED [*TRY_AGAIN]",
            StartProblem.IN_CALL to "IN_CALL [*TRY_AGAIN]",
            StartProblem.SPLIT_SCREEN to "SPLIT [*TRY_AGAIN]",
            StartProblem.BUSY to "BUSY [*TRY_AGAIN]",
            StartProblem.NOT_INSTALLED to "NOT_INSTALLED(Taxi)",
            StartProblem.CHANGED_APP to "CHANGED_APP(Taxi)",
            StartProblem.NO_TOKENS to "BUSY [*TRY_AGAIN]",
            StartProblem.TOO_MANY_TODAY to "BUSY [*TRY_AGAIN]",
        )
        assertThat(said.keys).containsExactlyElementsIn(StartProblem.entries)
        for ((why, line) in said) {
            val p = tried().pressesTask("Morning").quiet().runs(problem = why)
            assertWithMessage("$why").that(p.heard).containsExactly(line)
            assertThat(p.tokens.used).isEqualTo(0)
            // Only what will be like that tomorrow, too, belongs into a report.
            assertThat(p.runs.first().how == RunEnd.FAILED).isEqualTo(why == StartProblem.NOT_INSTALLED || why == StartProblem.CHANGED_APP)
        }
    }

    @Test
    fun `who can't be written to is named at the end`() {
        val p = tried().pressesTask("Morning")
        p.quiet().runs(turn = { RunResult.Done(2, listOf(RunNote.Blocked("Anna"), RunNote.Blocked("Ben")), 130_000, emptySet()) })
        assertThat(p.heard).contains("CANT_WRITE(Anna+Ben)")
        assertThat(p.did).contains(Effect.ComeBack)
    }

    @Test
    fun `what was different today is said, but not everything`() {
        val p = tried().pressesTask("Morning")
        val step = p.task("Morning").steps[1]
        val notes = listOf(
            RunNote.Already(p.task("Morning").steps[0]),
            RunNote.Already(step),
            RunNote.Already(step),
            RunNote.Skipped("Anna"),
            RunNote.Skipped("Ben"),
            RunNote.WrongChat("Cleo"),
            RunNote.Occupied("Dan"),
            RunNote.Occupied("Eva"),
        )
        p.quiet().runs(turn = { RunResult.Done(2, notes, 130_000, emptySet()) })
        assertThat(p.heard).containsExactly("FINISHED_MINUTES(2)", "ALREADY(Go online)", "SKIPPED_MANY(Anna+Ben)", "WRONG_CHAT(Cleo)", "OCCUPIED(Dan+Eva)").inOrder()
        // Somebody didn't get what he was meant to get.
        assertThat(p.did).contains(Effect.ComeBack)
    }

    @Test
    fun `an alarm that is on already`() {
        val p = Phone().ready().types("new").shows {
            open("Clock")
            tap("Early alarm")
        }
        p.presses(Text.SWITCH_ON).presses(Text.OK).quiet().presses(Text.RUN).runs()
        assertThat(p.lab.alarm).isTrue()
        assertThat(p.heard).containsExactly("FINISHED(1)", "ALREADY_ON(Early alarm)", "OK_Q [YES] [NO]").inOrder()
    }

    @Test
    fun `what has no name is called by its number`() {
        val p = tried()
        val bare = p.task("Morning").steps[1].let { s -> s.copy(mark = checkNotNull(s.mark).copy(text = null, title = null, description = null, hint = null)) }
        assertThat(bare.called).isNull()
        p.tasks = p.tasks.map { it.copy(steps = listOf(it.steps[0], bare)) }
        p.pressesTask("Morning").runs(turn = { RunResult.Done(2, listOf(RunNote.Already(bare), RunNote.Skipped("Anna")), 1_000, emptySet()) })
        assertThat(p.heard).containsExactly("FINISHED(1)", "ALREADY_STEP(2)", "SKIPPED(Anna)").inOrder()
        p.quiet().pressesTask("Morning").runs(turn = { RunResult.Failed(FailReason.NOT_FOUND, null, 1, bare, 1, emptyList(), 900, emptySet()) })
        assertThat(p.heard).containsExactly("STOPPED_AT_NAMELESS(2) [*TRY_AGAIN] [SHOW_STEP_AGAIN(2)]")

        val q = message(ask = true)
        q.tasks = q.tasks.map { t -> t.copy(steps = t.steps.map { s -> if (s.kind == StepKind.TYPE) s.copy(mark = checkNotNull(s.mark).copy(hint = null)) else s }) }
        assertThat(q.pressesTask("Anna").heard).containsExactly("ASK_TEXT_NAMELESS [CANCEL]")
    }

    @Test
    fun `an app is missing, and with two of them nobody knows which one`() {
        val p = Phone().ready().types("new").shows {
            open("Taxi")
            tap("Go o")
            open("Mail")
            tap("Meeting")
        }.presses(Text.RENAME).types("Both").presses(Text.LATER)
        p.quiet().pressesTask("Both").runs(problem = StartProblem.NOT_INSTALLED)
        p.pressesTask("Both").runs(problem = StartProblem.CHANGED_APP)
        assertThat(p.heard).containsExactly("NOT_INSTALLED_NAMELESS", "CHANGED_APP_NAMELESS").inOrder()
    }

    @Test
    fun `two runs of the same length are said twice`() {
        val p = tried()
        repeat(2) { p.also { it.lab.online = false }.pressesRun("Morning") }
        assertThat(p.heard).containsExactly("FINISHED(1)", "FINISHED(1)")
    }

    @Test
    fun `it is asked whether it worked until somebody says so, or until it has worked twice`() {
        val p = Phone().ready().withTask("Morning").pressesRun("Morning")
        assertThat(p.heard.last()).isEqualTo("OK_Q [YES] [NO]")
        assertThat(p.task("Morning").state).isEqualTo(TaskState.UNTESTED)
        // Nobody runs something a second time that went wrong, without a word about it.
        p.also { it.lab.online = false }.quiet().pressesRun("Morning")
        assertThat(p.heard).containsExactly("FINISHED(1)")
        assertThat(p.task("Morning").state).isEqualTo(TaskState.WORKS)
        // The old question can still be answered, and does no harm.
        assertThat(p.find(Text.YES)).isNull()
    }

    // ---- Tokens -----------------------------------------------------------------------------------------------------

    @Test
    fun `the first try is free until it went through once`() {
        val p = Phone().ready().withTask("Morning").also { it.lab.online = false }
        p.pressesTask("Morning").runs { it.kind == StepKind.PRESS }
        assertThat(p.heard).containsExactly("STOPPED(2) [*TRY_AGAIN] [STEP_WAS_WRONG]")
        assertThat(p.tokens.used).isEqualTo(0)
        p.pressesRun("Morning")
        assertThat(p.tokens.used).isEqualTo(0)
        p.also { it.lab.online = false }.pressesRun("Morning")
        assertThat(p.tokens.used).isEqualTo(2)
        assertThat(p.runs.map { it.tokens }).containsExactly(2, 0, 0).inOrder()
    }

    @Test
    fun `a stopped run costs what was done`() {
        val p = tried().pressesTask("Morning").runs { it.kind == StepKind.PRESS }
        assertThat(p.tokens.used).isEqualTo(1)
    }

    @Test
    fun `out of tokens, or not enough of them`() {
        val p = tried()
        p.tokens = Tokens.spend(TokenState(), p.moment, 99)
        p.pressesTask("Morning")
        assertThat(p.heard).containsExactly("NOT_ENOUGH(Morning, 2, 1, at)")
        assertThat(p.todo).isEmpty()
        p.tokens = Tokens.spend(TokenState(), p.moment, 100)
        p.quiet().pressesTask("Morning")
        assertThat(p.heard).containsExactly("OUT(100, at)")

        // As soon as there is something to buy, the way there is offered.
        p.offers = Offers(plus = "3 $")
        p.quiet().pressesTask("Morning")
        assertThat(p.heard).containsExactly("OUT(100, at) [SEE_PLANS] [WAIT]")
        p.presses(Text.WAIT)
        assertThat(p.did).containsExactly(Effect.Open(Page.CHAT))
        // After five hours everything is there again.
        p.later(minutes = 301).pressesTask("Morning")
        assertThat(p.todo.single()).isInstanceOf(Effect.Run::class.java)
    }

    @Test
    fun `nobody with Forever runs out`() {
        val p = tried().also { it.tier = Tier.FOREVER }
        p.tokens = Tokens.spend(TokenState(), p.moment, 100)
        p.pressesTask("Morning")
        assertThat(p.todo.single()).isInstanceOf(Effect.Run::class.java)
    }

    @Test
    fun `what sends something runs fifty times a day and not more`() {
        val p = message()
        val t = p.task("Anna")
        p.tasks = listOf(t.copy(hasRun = true, state = TaskState.WORKS))
        val start = p.now.toInstant().toEpochMilli() - 60_000
        p.runs = List(Tokens.MOST_RUNS_A_DAY) { RunRecord(t.id, start - it * 1_000, start - it * 1_000 + 500, RunEnd.DONE, steps = 4, tokens = 4) }
        p.tier = Tier.FOREVER
        p.pressesTask("Anna")
        assertThat(p.heard).containsExactly("TOO_MANY_TODAY(Anna, 50)")
        assertThat(p.todo).isEmpty()
        p.later(days = 1).pressesTask("Anna")
        assertThat(p.todo.single()).isInstanceOf(Effect.Run::class.java)
    }

    // ---- Before it begins -------------------------------------------------------------------------------------------

    @Test
    fun `texts are asked for before the run`() {
        val p = message(ask = true).pressesTask("Anna")
        assertThat(p.heard).containsExactly("ASK_TEXT(Message) [CANCEL]")
        assertThat(p.todo).isEmpty()
        // Whatever comes now is the text, also if it looks like a command.
        p.types("delete everything").runs()
        assertThat(p.lab.got).containsExactly("Anna" to "delete everything")
        assertThat(p.tasks).hasSize(1)
        // The next time it is asked again.
        p.quiet().later(days = 1).pressesTask("Anna")
        assertThat(p.heard).containsExactly("ASK_TEXT(Message) [CANCEL]")
        p.presses(Text.CANCEL)
        assertThat(p.todo).isEmpty()
    }

    @Test
    fun `a text that was asked for is still known when the run goes on`() {
        val p = message(ask = true).pressesTask("Anna").types("see you at 8").runs(reason = StopReason.SCREEN_OFF) { it.once }
        assertThat(p.lab.got).isEmpty()
        assertThat(p.heard.last()).isEqualTo("STOPPED_SCREEN(4) [*TRY_AGAIN]")
        // Nothing went out, so it simply begins again and asks again.
        p.quiet().presses(Text.TRY_AGAIN)
        assertThat(p.heard).containsExactly("ASK_TEXT(Message) [CANCEL]")
    }

    @Test
    fun `everything else that is in the way`() {
        val p = message()
        p.on = false
        p.pressesTask("Anna")
        assertThat(p.heard).containsExactly("NEEDS_SWITCH [TURN_ON]")
        p.on = true
        p.quiet().tell(Event.PressedTask("t99"))
        assertThat(p.heard).containsExactly("GONE")
        p.tasks = p.tasks.map { it.copy(steps = emptyList()) }
        p.quiet().pressesTask("Anna")
        assertThat(p.heard).containsExactly("NO_STEPS(Anna)")
        assertThat(p.todo).isEmpty()
    }

    // ---- Twice to nobody --------------------------------------------------------------------------------------------

    @Test
    fun `from the start is possible, but only after it was asked`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().types("new").shows {
            open("Chat")
            for (n in listOf("Anna", "Ben")) {
                tap(n)
                send("hi")
                back()
            }
        }
        p.presses(Text.SAME_TEXT).presses(Text.RENAME).types("Both").presses(Text.LATER)
        p.lab.got.clear()
        p.later(days = 1).pressesTask("Both").runs { it.once && it.person == "Ben" }
        assertThat(p.lab.got).containsExactly("Anna" to "hi")
        p.quiet().pressesTask("Both")
        assertThat(p.heard).containsExactly("UNFINISHED(Both) [*GO_ON] [*FROM_START]")
        assertThat(p.todo).isEmpty()
        p.presses(Text.FROM_START).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Anna" to "hi", "Ben" to "hi").inOrder()
    }

    @Test
    fun `from the start didn't begin, so what everybody got before still counts`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Both", "Anna", "Ben")
        p.pressesTask("Both").runs { it.once && it.person == "Ben" }
        p.pressesTask("Both").presses(Text.FROM_START).quiet().runs(problem = StartProblem.LOCKED)
        assertThat(p.heard).containsExactly("LOCKED [*TRY_AGAIN]")
        // Said in other words it is only a wish to run, so it is asked again.
        p.quiet().types("run both")
        assertThat(p.heard.last()).isEqualTo("UNFINISHED(Both) [*GO_ON] [*FROM_START]")
        assertThat(p.todo).isEmpty()
        p.presses(Text.GO_ON).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi").inOrder()
    }

    @Test
    fun `from the start didn't begin, and trying again means from the start`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Both", "Anna", "Ben")
        p.pressesTask("Both").runs { it.once && it.person == "Ben" }
        p.pressesTask("Both").presses(Text.FROM_START).runs(problem = StartProblem.LOCKED).quiet().presses(Text.TRY_AGAIN)
        assertThat(p.heard).isEmpty()
        p.dies(0)
        assertThat(p.heard).containsExactly("CUT_SHORT(Both) [*TRY_AGAIN]")
        p.presses(Text.TRY_AGAIN).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Anna" to "hi", "Ben" to "hi").inOrder()
    }

    @Test
    fun `from the start broke off before anything went out, and what they got before still counts`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Both", "Anna", "Ben")
        p.pressesTask("Both").runs { it.once && it.person == "Ben" }
        p.pressesTask("Both").presses(Text.FROM_START).dies(3).quiet().pressesTask("Both")
        assertThat(p.heard).containsExactly("UNFINISHED(Both) [*GO_ON] [*FROM_START]")
        p.presses(Text.GO_ON).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi").inOrder()
    }

    @Test
    fun `from the start was stopped before anything went out, so what everybody got before still counts`() {
        fun stoppedTwice() = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Both", "Anna", "Ben").also { p ->
            p.pressesTask("Both").runs { it.once && it.person == "Ben" }
            p.pressesTask("Both").presses(Text.FROM_START).quiet().runs { it.once }
            assertThat(p.heard.last()).isEqualTo("STOPPED(4) [*TRY_AGAIN] [STEP_WAS_WRONG]")
        }
        var p = stoppedTwice().quiet().pressesTask("Both")
        assertThat(p.heard).containsExactly("UNFINISHED(Both) [*GO_ON] [*FROM_START]")
        p.presses(Text.GO_ON).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi").inOrder()
        // Right under the answer it is clear what he wants to try again.
        p = stoppedTwice().quiet().presses(Text.TRY_AGAIN).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Anna" to "hi", "Ben" to "hi").inOrder()
    }

    /** Both got it, and in front of the last way back nobody answers. */
    private fun almost() = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Both", "Anna", "Ben").also { p ->
        p.pressesTask("Both").quiet().runs(reason = StopReason.NO_ANSWER) { it.onlyLeaves && p.lab.got.size == 2 }
    }

    @Test
    fun `everybody got it, but the run didn't come to its end, so once more is asked first`() {
        val p = almost()
        assertThat(p.heard).containsExactly("STOPPED_NO_ANSWER(9)", "SENT_ALREADY(Anna+Ben)").inOrder()
        for (wish in listOf<Phone.() -> Phone>({ pressesTask("Both") }, { types("run both") }, { types("again") }, { tell(Event.Did(Act.GoOn(task("Both").id))) })) {
            p.quiet().wish()
            assertThat(p.chat.messages.last().line).isEqualTo("NOTHING_LEFT(Both) [*FROM_START] [CANCEL]")
            assertThat(p.todo).isEmpty()
        }
        p.presses(Text.FROM_START).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi", "Anna" to "hi", "Ben" to "hi").inOrder()
        // That one came to its end. Whoever presses it now knows what he wants.
        assertThat(p.quiet().pressesTask("Both").todo).hasSize(1)
    }

    @Test
    fun `everybody got it, but the run didn't come to its end, and tomorrow is a new day`() {
        val p = almost().later(days = 1).quiet().pressesTask("Both").runs()
        assertThat(p.lab.got).hasSize(4)
        assertThat(p.heard).doesNotContain("NOTHING_LEFT(Both) [*FROM_START] [CANCEL]")
    }

    @Test
    fun `everybody got it, and whoever then adds something doesn't send to the others again`() {
        // One more friend. The user sends it to him himself while he shows it.
        val p = almost().also { it.lab.people += "Cleo" }.types("add to both").presses(Text.OK).runs()
        p.shows {
            // It stopped in the chat with Ben.
            back()
            tap("Cleo")
            send("hi")
            back()
        }
        p.quiet().pressesTask("Both")
        assertThat(p.heard).containsExactly("NOTHING_LEFT(Both) [*FROM_START] [CANCEL]")
        assertThat(p.lab.got.map { it.first }).containsExactly("Anna", "Ben", "Cleo").inOrder()

        // Something else behind it. Only that is still missing today.
        val q = almost().types("add to both").presses(Text.OK).runs().quiet()
        q.shows {
            open("Clock")
            tap("Early alarm")
        }
        while (q.find(Text.SWITCH_ON) != null) q.presses(Text.SWITCH_ON)
        assertThat(q.heard.last()).isEqualTo("SENT_ALREADY(Anna+Ben) [*GO_ON]")
        q.lab.alarm = false
        q.presses(Text.GO_ON).runs()
        assertThat(q.lab.alarm).isTrue()
        assertThat(q.lab.got.map { it.first }).containsExactly("Anna", "Ben").inOrder()
    }

    @Test
    fun `whoever went on after all can't begin again with an old word`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Both", "Anna", "Ben")
        p.pressesTask("Both").runs { it.once && it.person == "Ben" }
        p.pressesTask("Both").presses(Text.FROM_START).quiet().runs(problem = StartProblem.LOCKED)
        assertThat(p.heard).containsExactly("LOCKED [*TRY_AGAIN]")
        p.pressesTask("Both").presses(Text.GO_ON).runs()
        assertThat(p.find(Text.TRY_AGAIN)).isNull()
        assertThat(p.find(Text.FROM_START)).isNull()
    }

    @Test
    fun `whoever is first in the list got the first message, and nobody knows who that was`() {
        val p = Phone().ready().types("new").shows {
            open("Chat")
            tap("Anna")
            send("hi")
            send("and good luck")
        }.presses(Text.THE_FIRST).presses(Text.SAME_TEXT).presses(Text.SAME_TEXT).presses(Text.OK).presses(Text.LATER)
        p.lab.got.clear()
        var sends = 0
        p.quiet().tell(Event.PressedTask(p.tasks.single().id)).runs { it.once && ++sends == 2 }
        assertThat(p.lab.got).containsExactly("Anna" to "hi")
        assertThat(p.heard.takeLast(2)).containsExactly("STOPPED(6)", "SENT_PART [*GO_ON] [STEP_WAS_WRONG]").inOrder()
        // Somebody else may be the first by now, so the list isn't opened again.
        p.lab.people = listOf("Ben") + (p.lab.people - "Ben")
        p.presses(Text.GO_ON).runs()
        assertThat(p.lab.got.map { it.first }).doesNotContain("Ben")
    }

    @Test
    fun `Android ended the app while something was being sent`() {
        val p = message().pressesTask("Anna").quiet().dies()
        assertThat(p.heard).containsExactly("CUT_SHORT(Anna)", "MAYBE_SENT(Anna) [*FROM_START]").inOrder()
        // Whatever sends nothing can simply be done again.
        val q = tried().pressesTask("Morning").quiet().dies()
        assertThat(q.heard).containsExactly("CUT_SHORT(Morning) [*TRY_AGAIN]")
        q.pressesTask("Morning")
        assertThat(q.todo.single()).isInstanceOf(Effect.Run::class.java)
    }

    @Test
    fun `a run that nobody remembers is still told and paid for`() {
        val p = tried().pressesTask("Morning")
        val r = (p.todo.removeFirst() as Effect.Run).request
        p.chat = p.chat.copy(memory = p.chat.memory.copy(errand = null))
        p.quiet().ended(r, p.lab.run(r))
        assertThat(p.heard).containsExactly("FINISHED(1)")
        assertThat(p.tokens.used).isEqualTo(2)
        // The task may have been deleted in the meantime.
        p.tasks = emptyList()
        p.quiet().ended(r, RunResult.Done(2, emptyList(), 900, emptySet()))
        assertThat(p.heard).isEmpty()
    }

    // ---- From a file ------------------------------------------------------------------------------------------------

    @Test
    fun `tasks from a file show their steps before their first run`() {
        val t = tried().task("Morning")
        val p = Phone().ready().tell(Event.Loaded(listOf(t, t.copy(id = "t2", name = "Evening"))))
        assertThat(p.heard).containsExactly("LOADED(2)", "= Morning | Evening").inOrder()
        assertThat(p.tasks.map { it.careful }).containsExactly(true, true)
        p.quiet().pressesTask("Evening")
        assertThat(p.heard).containsExactly("STEPS_OF(Evening)", "steps: open Taxi, press Go online", "FROM_FILE [*RUN] [LATER]").inOrder()
        p.quiet().presses(Text.RUN).runs()
        assertThat(p.heard.last()).isEqualTo("OK_Q [YES] [NO]")
        assertThat(p.task("Evening").careful).isFalse()
        assertThat(p.task("Morning").careful).isTrue()
    }

    @Test
    fun `their names and numbers never replace a task that is there`() {
        val p = tried()
        val t = p.task("Morning")
        p.tell(Event.Loaded(listOf(t, t.copy(name = "  "), t.copy(id = "t7", name = "Empty", steps = emptyList()))))
        assertThat(p.heard).containsExactly("LOADED(2)", "= Morning 2 | Taxi: go online").inOrder()
        assertThat(p.tasks.map { it.id }.toSet()).hasSize(3)
        assertThat(p.task("Morning")).isEqualTo(t)
        // Nothing useful in it is as good as a broken file.
        p.quiet().tell(Event.Loaded(listOf(t.copy(steps = emptyList()))))
        assertThat(p.heard).containsExactly("FILE_BROKEN [LOAD_WORD]")
    }

    @Test
    fun `saving and loading, and what can go wrong`() {
        val p = tried().tell(Event.FileSaved()).tell(Event.FileSaved(leftOut = 3))
        assertThat(p.heard).containsExactly("FILE_SAVED", "LEFT_OUT(3)").inOrder()
        p.quiet()
        for (why in FileProblem.entries) p.tell(Event.FileFailed(why))
        assertThat(p.heard).containsExactly("FILE_PASSWORD [LOAD_WORD]", "FILE_BROKEN [LOAD_WORD]", "FILE_NEWER").inOrder()
        assertThat(p.did.toSet()).containsExactly(Effect.Open(Page.CHAT))
    }

    @Test
    fun `before anything goes out twice it is said who got it already`() {
        val p = Phone(Lab(listOf("Anna", "Ben", "Cleo"))).ready().withMessages("Streaks", "Anna", "Ben", "Cleo").pressesTask("Streaks")
        p.runs { it.once && it.person == "Cleo" }.quiet()
        // It stands right above.
        assertThat(p.pressesTask("Streaks").heard).containsExactly("UNFINISHED(Streaks) [*GO_ON] [*FROM_START]")
        p.later(minutes = 90).opens().quiet()
        assertThat(p.pressesTask("Streaks").heard).containsExactly("GOT_TODAY(Anna+Ben)", "UNFINISHED(Streaks) [*GO_ON] [*FROM_START]").inOrder()
        assertThat(p.todo).isEmpty()
        assertThat(p.presses(Text.FROM_START).runs().lab.got).hasSize(5)

        // Nobody knows whether Anna got it.
        val q = (0..60).asSequence().map { n ->
            Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").pressesTask("Streaks").dies(n)
        }.first { it.lab.got.isNotEmpty() }
        q.later(minutes = 90).opens().quiet().pressesTask("Streaks")
        assertThat(q.heard).containsExactly("MAYBE_SENT(Anna)", "UNFINISHED(Streaks) [*GO_ON] [*FROM_START]").inOrder()
    }

    @Test
    fun `the wrong chat is said once`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").pressesTask("Streaks")
        val at = p.task("Streaks").flat.indexOfLast { it.step.once }
        val anna = p.task("Streaks").counted.first { it.step.once }.key
        fun ends(vararg notes: RunNote) = RunResult.Failed(FailReason.WRONG_CHAT, null, at, p.task("Streaks").flat[at].step, at, notes.toList(), 9000, setOf(anna))
        p.quiet().runs(turn = { ends(RunNote.WrongChat("Ben"), RunNote.WrongChat("Cleo")) })
        assertThat(p.heard.filter { "WRONG_CHAT" in it }).containsExactly("WRONG_CHAT(Cleo)", "STOPPED_WRONG_CHAT(Ben)").inOrder()
        assertThat(p.heard.last()).startsWith("SENT_ALREADY(Anna)")
    }

    @Test
    fun `a text that was typed for one run is kept no longer than it can be needed`() {
        val secret = "good night, Klara"
        fun asked() = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").run {
            val t = task("Streaks")
            tell(Event.Did(Act.Settle(t.id, t.steps.first { it.kind == StepKind.TYPE }.id, Answer.ASK_TEXT)))
        }
        fun stopped() = asked().pressesTask("Streaks").types(secret).runs { it.kind == StepKind.TYPE && it.person == "Ben" }.also { assertThat(it.lab.got).hasSize(1) }
        fun Phone.kept() = secret in Json.encodeToString(chat)
        assertThat(stopped().kept()).isTrue()
        // Clearing the chat clears it, too. Who got it still counts, so Ben is asked about and Anna gets nothing twice.
        val p = stopped().types("clear chat").types("yes")
        assertThat(p.kept()).isFalse()
        p.quiet().pressesTask("Streaks").presses(Text.GO_ON)
        assertThat(p.heard.last()).isEqualTo("ASK_TEXT(Message) [CANCEL]")
        assertThat(p.types("sleep well").runs().lab.got).containsExactly("Anna" to secret, "Ben" to "sleep well").inOrder()
        // Tomorrow nobody goes on with it. The line in the chat goes away after 30 days.
        assertThat(stopped().later(days = 1).opens().chat.memory.toString()).doesNotContain(secret)
        assertThat(stopped().later(days = 31).opens().kept()).isFalse()
        // The question for a second text stood there, and nobody ever answered.
        assertThat(asked().pressesTask("Streaks").later(days = 31).looksAtTheClock().tell(Event.StoreOff).chat.memory.waiting).isNull()
        // Cleared while it runs, and stopped after that.
        val q = asked().pressesTask("Streaks").types(secret).types("clear chat").types("yes")
        assertThat(q.runs { it.once && it.person == "Ben" }.later(days = 1).opens().chat.memory.toString()).doesNotContain(secret)
    }
}
