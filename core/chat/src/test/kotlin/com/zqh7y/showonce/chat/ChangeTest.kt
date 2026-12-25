package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import org.junit.Test

/** The page of a task: what can be done with it and with every single step. */
class ChangeTest {
    private val friends = arrayOf("Anna", "Ben", "Cleo")

    private fun streaks(vararg people: String = friends) = Phone(Lab(people.toList() + listOf("Dan", "Eva"))).ready().withMessages("Streaks", *people)

    /** Opens the taxi app, starts the shift, and opens a mail. The next morning the shift hasn't begun yet. */
    private fun morning() = Phone().ready().tell(Event.Did(Act.Show)).shows {
        open("Taxi")
        tap("Go o")
        open("Mail")
        tap("Meeting")
    }.also { p -> while (p.find(Text.OK) == null) p.tell(Event.Chose(p.chat.messages.last().id, 0)) }
        .presses(Text.RENAME).types("Morning").presses(Text.LATER)
        .also {
            it.lab.online = false
            it.lab.closeAll()
        }.quiet()

    /** What the page offers for this line, as words. */
    private fun Phone.offers(task: String, line: (TaskLine) -> Boolean): List<String> =
        task(task).let { t -> Notes.choices(t, Sentences.of(t).single(line)).map { it.word.line } }

    private fun Phone.takes(task: String, word: String, line: (TaskLine) -> Boolean) = apply {
        val t = task(task)
        tell(Event.Did(Notes.choices(t, Sentences.of(t).single(line)).single { it.word.line == word }.act))
    }

    private fun step(n: Int) = { l: TaskLine -> l is TaskLine.One && l.index == n - 1 }
    private val group = { l: TaskLine -> l is TaskLine.Group }

    // ---- What there is to press -------------------------------------------------------------------------------------

    @Test
    fun `every line offers only what works for it`() {
        val p = morning()
        // Without the app the button in it is nothing.
        assertThat(p.offers("Morning", step(1))).containsExactly("SHOW_THIS_AGAIN", "ADD_AFTER").inOrder()
        assertThat(p.offers("Morning", step(2))).containsExactly("SHOW_THIS_AGAIN", "ADD_AFTER", "I_DO_THIS", "REMOVE").inOrder()

        val q = streaks("Anna")
        val type = q.task("Streaks").steps.indexOfFirst { it.kind == StepKind.TYPE } + 1
        assertThat(q.offers("Streaks", step(type))).containsExactly("SHOW_THIS_AGAIN", "CHANGE_TEXT", "ASK_EACH_TIME", "ADD_AFTER", "I_DO_THIS", "REMOVE").inOrder()
        // For several friends the group is one line.
        assertThat(streaks().offers("Streaks", group))
            .containsExactly("CHANGE_TEXT", "ASK_EACH_TIME", "ADD_SOMEONE", "REMOVE_NAME(Anna)", "REMOVE_NAME(Ben)", "REMOVE_NAME(Cleo)").inOrder()
    }

    @Test
    fun `the task itself`() {
        val p = morning()
        val t = p.task("Morning")
        assertThat(Notes.choices(t, null).map { it.word.line }).containsExactly("RUN", "WHEN_WORD", "RENAME", "DELETE").inOrder()
        assertThat(Notes.of(t, null).map { it.line }).containsExactly("NOTE_STEPS(4)")
        p.types("morning mon wed 7:30")
        assertThat(Notes.choices(t, p.plans.single()).map { it.word.line }).containsExactly("RUN", "WHEN_WORD", "REMOVE_TIME", "RENAME", "DELETE").inOrder()
        assertThat(Notes.of(t, p.plans.single()).map { it.line }).containsExactly("NOTE_STEPS(4)", "NOTE_DAYS(13, 7:30)").inOrder()
        assertThat(Notes.of(t, p.plans.single().copy(on = false)).map { it.line }).containsExactly("NOTE_STEPS(4)")
        p.types("morning every day at 8")
        assertThat(Notes.of(t, p.plans.single()).map { it.line }).containsExactly("NOTE_STEPS(4)", "NOTE_DAILY(8:00)").inOrder()
        p.types("morning tomorrow 7:30")
        assertThat(Notes.of(t, p.plans.single()).map { it.line }).containsExactly("NOTE_STEPS(4)", "NOTE_ONCE(2026-12-26, 7:30)").inOrder()
        // Only what makes the phone act is yellow.
        assertThat(Notes.choices(t, null).filter { it.acts }.map { it.word.text }).containsExactly(Text.RUN)
    }

    @Test
    fun `lines are numbered as a run counts them`() {
        val p = streaks()
        val t = p.task("Streaks")
        assertThat(Sentences.of(t).map { Notes.number(t, it) }).containsExactly(1, 2).inOrder()
        // Everybody counts: 1 for the app and 4 for each friend.
        assertThat(Notes.count(t)).isEqualTo(13)
        val s = morning().task("Morning").let { m -> m.copy(steps = m.steps.mapIndexed { i, s -> if (i == 1) s.copy(sometimes = true) else s }) }
        assertThat(Sentences.of(s).map { Notes.number(s, it) }).containsExactly(1, null, 2, 3).inOrder()
    }

    // ---- Quiet changes ----------------------------------------------------------------------------------------------

    @Test
    fun `whoever does one step himself doesn't get a talk about it`() {
        val p = morning().takes("Morning", "I_DO_THIS", step(2))
        assertThat(p.heard).isEmpty()
        assertThat(p.task("Morning").steps[1].doer).isEqualTo(Doer.USER)
        assertThat(p.offers("Morning", step(2))).containsExactly("SHOW_THIS_AGAIN", "ADD_AFTER", "YOU_DO_THIS", "REMOVE").inOrder()
        p.takes("Morning", "YOU_DO_THIS", step(2))
        assertThat(p.heard).isEmpty()
        assertThat(p.task("Morning").steps[1].doer).isEqualTo(Doer.APP)
        // It has to prove itself again.
        assertThat(p.task("Morning").state).isEqualTo(TaskState.UNTESTED)
    }

    @Test
    fun `another text, and one that is asked each time`() {
        val p = streaks().takes("Streaks", "CHANGE_TEXT", group)
        assertThat(p.heard).containsExactly("NEW_TEXT [CANCEL]")
        assertThat(p.page).isEqualTo(Page.CHAT)
        // Whatever is typed is the text, and it stays as it is.
        p.quiet().types("Good morning, all of you!")
        assertThat(p.heard).containsExactly(
            "> Good morning, all of you!",
            "CHANGED",
            "steps: open Chat, for Anna+Ben+Cleo: type Good morning, all of you!, press Send",
        ).inOrder()
        p.pressesTask("Streaks").runs()
        assertThat(p.lab.got.map { it.second }.distinct()).containsExactly("Good morning, all of you!")

        p.quiet().takes("Streaks", "ASK_EACH_TIME", group)
        assertThat(p.heard).isEmpty()
        assertThat(p.offers("Streaks", group)).doesNotContain("ASK_EACH_TIME")
        p.lab.got.clear()
        p.later(days = 1).pressesTask("Streaks").types("hey").runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hey", "Ben" to "hey", "Cleo" to "hey").inOrder()
    }

    // ---- Taking something out ---------------------------------------------------------------------------------------

    @Test
    fun `a step goes only after a yes`() {
        val p = morning().takes("Morning", "REMOVE", step(4))
        assertThat(p.heard).containsExactly("REMOVE_STEP_Q(pick Meeting notes) [REMOVE] [CANCEL]")
        assertThat(p.task("Morning").steps).hasSize(4)
        p.quiet().types("no")
        assertThat(p.heard).containsExactly("> no", "OK").inOrder()
        p.takes("Morning", "REMOVE", step(4)).quiet().types("yes")
        assertThat(p.heard).containsExactly("> yes", "CHANGED", "steps: open Taxi, press Go online, open Mail").inOrder()
    }

    @Test
    fun `without its only step a task is nothing`() {
        // Only to open an app is no task either.
        val p = Phone().ready().withTask("Morning").takes("Morning", "REMOVE", step(2))
        assertThat(p.heard).containsExactly("ONLY_STEP [DELETE] [CANCEL]")
        p.presses(Text.DELETE)
        assertThat(p.tasks).isEmpty()
        assertThat(p.heard.last()).isEqualTo("DELETED(Morning) [SHOW_NEW]")
    }

    @Test
    fun `one friend less`() {
        val p = streaks().takes("Streaks", "REMOVE_NAME(Ben)", group)
        assertThat(p.heard).containsExactly("REMOVE_PERSON_Q(Ben) [REMOVE] [CANCEL]")
        p.quiet().presses(Text.REMOVE)
        assertThat(p.heard).containsExactly("CHANGED", "steps: open Chat, for Anna+Cleo: type hi, press Send").inOrder()
        p.pressesTask("Streaks").runs()
        assertThat(p.lab.got.map { it.first }).containsExactly("Anna", "Cleo").inOrder()
        // The name isn't there any more, so an old line on the page does nothing.
        p.quiet().tell(Event.Did(Act.AskRemovePerson(p.task("Streaks").id, p.task("Streaks").groups.single().id, "Ben")))
        assertThat(p.heard).containsExactly("OUTDATED")
    }

    @Test
    fun `whoever got it already stays out of the rest, also when a friend goes`() {
        val p = streaks().pressesTask("Streaks").runs { it.once && it.person == "Cleo" }
        assertThat(p.lab.got.map { it.first }).containsExactly("Anna", "Ben").inOrder()
        p.takes("Streaks", "REMOVE_NAME(Anna)", group).presses(Text.REMOVE)
        p.quiet().pressesTask("Streaks")
        assertThat(p.heard.last()).isEqualTo("UNFINISHED(Streaks) [*GO_ON] [*FROM_START]")
        p.presses(Text.GO_ON).runs()
        assertThat(p.lab.got.map { it.first }).containsExactly("Anna", "Ben", "Cleo").inOrder()
    }

    // ---- Showing a part again ---------------------------------------------------------------------------------------

    @Test
    fun `the app goes to the place, and the user shows only what comes there`() {
        val p = morning().takes("Morning", "ADD_AFTER", step(2))
        assertThat(p.heard).containsExactly("GO_THERE [*OK] [CANCEL]")
        assertThat(p.todo).isEmpty()
        p.presses(Text.OK)
        // It costs nothing, though it is a run.
        p.tokens = p.tokens.copy(used = 100, since = p.moment.clock)
        val request = (p.todo.single() as Effect.Run).request
        assertThat(request.from to request.until).isEqualTo(0 to 2)
        p.quiet().runs()
        val show = (p.todo.single() as Effect.Show).request
        assertThat(show.fromHome).isFalse()
        p.shows { tap("Pay") }
        // It isn't said again how this works, and what comes behind it stays.
        assertThat(p.heard).containsExactly(
            "CHANGED",
            "steps: open Taxi, press Go online, you_press Pay fees, open Mail, pick Meeting notes",
            "MONEY(Pay fees)",
            "TRY_FREE [*RUN] [LATER]",
        ).inOrder()
        assertThat(p.runs).isEmpty()
        p.quiet().takes("Morning", "ADD_AFTER", step(2))
        assertThat(p.heard).isEmpty()
        assertThat(p.todo).hasSize(1)
    }

    @Test
    fun `right after a run ended there, nothing is done again on the way`() {
        fun lost() = morning().also { it.lab.mails = listOf("Sale today") }.pressesTask("Morning")
            .runs(turn = { RunResult.Failed(FailReason.NOT_FOUND, null, 3, null, 3, emptyList(), it.millis, emptySet()) })
        val p = lost()
        assertThat(p.heard.last()).isEqualTo("STOPPED_AT(4, Meeting notes) [*TRY_AGAIN] [SHOW_STEP_AGAIN(4)]")
        assertThat(p.lab.online).isTrue()
        p.quiet().presses(Text.SHOW_STEP_AGAIN).presses(Text.OK)
        // Pressing "Go online" once more would end the shift. Only the mails come to the front.
        val request = (p.todo.single() as Effect.Run).request
        assertThat(request.from to request.until).isEqualTo(2 to 3)
        p.runs().shows { tap("Sale") }
        assertThat(p.lab.online).isTrue()
        assertThat(p.heard).contains("steps: open Taxi, press Go online, open Mail, pick Sale today")
        // It has never come to its end, so the next try is free. Later it isn't.
        assertThat(p.heard.last()).isEqualTo("Q_LIST(Sale today) [ALWAYS(Sale today)] [THE_FIRST]")
        assertThat(p.presses(Text.ALWAYS).heard.last()).isEqualTo("TRY_FREE [*RUN] [LATER]")
        p.lab.online = false
        p.presses(Text.RUN).runs().presses(Text.YES).takes("Morning", "SHOW_THIS_AGAIN", step(4))
        p.lab.online = false
        p.lab.mails = listOf("Sale today", "Old bill")
        p.lab.closeAll()
        p.runs().shows { tap("Old") }
        assertThat(p.heard.last()).isEqualTo("TRY [*RUN] [LATER]")

        // An hour later nobody knows what the phone shows.
        val q = lost().later(minutes = 6).presses(Text.SHOW_STEP_AGAIN).presses(Text.OK)
        assertThat((q.todo.single() as Effect.Run).request.from).isEqualTo(0)
    }

    @Test
    fun `the way there doesn't work either`() {
        val notFound = RunResult.Failed(FailReason.NOT_FOUND, null, 1, null, 1, emptyList(), 900, emptySet())
        val p = morning().takes("Morning", "ADD_AFTER", step(3)).presses(Text.OK).quiet().runs(turn = { notFound })
        assertThat(p.heard).containsExactly("THERE_FAILED(2) [TRY_AGAIN] [SHOW_STEP_AGAIN(2)]")
        assertThat(p.task("Morning").steps).hasSize(4)
        // Whoever stops it himself is still here.
        p.lab.online = false
        p.presses(Text.TRY_AGAIN).quiet().runs { it.kind == StepKind.PRESS }
        assertThat(p.heard).containsExactly("CUT_OFF_CHANGE [TRY_AGAIN]")
        assertThat(p.did).doesNotContain(Effect.ComeBack)
    }

    @Test
    fun `cut off in the middle, so the task stays as it was`() {
        for (end in listOf(ShowEnd.CALL, ShowEnd.LOCKED, ShowEnd.OFF_LIMITS)) {
            val p = morning().takes("Morning", "ADD_AFTER", step(4)).presses(Text.OK).runs().quiet().shows(end) { back() }
            val why = listOf("BANK").filter { end == ShowEnd.OFF_LIMITS }
            assertWithMessage("$end").that(p.heard).containsExactlyElementsIn(why + "CUT_OFF_CHANGE [TRY_AGAIN]").inOrder()
            assertThat(p.task("Morning").steps).hasSize(4)
        }
    }

    @Test
    fun `nothing was shown there`() {
        val p = morning().takes("Morning", "ADD_AFTER", step(4)).presses(Text.OK).runs().quiet().shows { }
        assertThat(p.heard).containsExactly("NOTHING_NEW [TRY_AGAIN]")
        p.quiet().presses(Text.TRY_AGAIN)
        assertThat((p.todo.single() as Effect.Run).request.until).isEqualTo(4)
        p.runs().quiet().shows(ShowEnd.CANCELLED) { back() }
        assertThat(p.heard).containsExactly("NOTHING_KEPT")
    }

    @Test
    fun `a friend who is in it already`() {
        val p = streaks().types("streaks add a friend").presses(Text.OK).runs().quiet().shows {
            tap("Ben")
            send("hi")
            back()
        }
        assertThat(p.heard).containsExactly("ALREADY_IN(Ben)")
        assertThat(p.task("Streaks").groups.single().members).hasSize(3)
    }

    @Test
    fun `eighty steps are enough`() {
        val p = morning()
        val t = p.task("Morning")
        p.tasks = listOf(t.copy(steps = List(Task.MAX_STEPS) { i -> t.steps[1].copy(id = "s${i + 1}") }))
        p.types("add to morning")
        assertThat(p.heard.last()).isEqualTo("TOO_LONG(80)")
        assertThat(p.todo).isEmpty()
    }

    @Test
    fun `behind Which step a group brings the user to the page`() {
        val p = streaks().pressesTask("Streaks").runs().types("that was wrong")
        assertThat(p.heard.last()).isEqualTo("pick: open Chat, for Anna+Ben+Cleo: type hi, press Send [CANCEL]")
        p.quiet().types("2")
        assertThat(p.heard).containsExactly("> 2", "HERE").inOrder()
        assertThat(p.page).isEqualTo(Page.TASK)
        // The line stays marked, and pressing it a second time does nothing.
        val picked = p.chat.messages.last { it.body is Body.Steps }
        assertThat((picked.body as Body.Steps).picked).isEqualTo(1)
        assertThat(p.quiet().tell(Event.PressedLine(picked.id, 0)).heard).isEmpty()
    }

    @Test
    fun `the phone was busy, so it says why it can't go there`() {
        val p = morning().takes("Morning", "ADD_AFTER", step(4)).presses(Text.OK).quiet()
            .runs(problem = StartProblem.IN_CALL)
        assertThat(p.heard).containsExactly("IN_CALL [TRY_AGAIN]")
        p.presses(Text.TRY_AGAIN)
        assertThat((p.todo.single() as Effect.Run).request.until).isEqualTo(4)
        p.runs(reason = StopReason.CALL) { true }
        assertThat(p.heard.last()).isEqualTo("CUT_OFF_CHANGE [TRY_AGAIN]")
    }
}
