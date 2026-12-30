package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.YourTurnReason
import org.junit.Test

/** Right after a show: what was seen, the questions about it, the name and the first try. */
class ShowTest {
    private fun showing() = Phone().ready().types("new").quiet()

    @Test
    fun `always this one, or whatever is first`() {
        val p = showing().shows {
            open("Chat")
            tap("Anna")
            send("hi")
        }
        assertThat(p.heard).containsExactly("GOT_IT(4)", "steps: open Chat, pick Anna, type hi, press Send", "Q_LIST(Anna) [ALWAYS(Anna)] [THE_FIRST]").inOrder()
        p.quiet().presses(Text.THE_FIRST)
        assertThat(p.heard).containsExactly("Q_TEXT(hi) [SAME_TEXT] [ASK_ME]")
        p.quiet().types("no")
        // Whoever is first has no name.
        assertThat(p.heard).containsExactly("> no", "NAME_IT(Chat) [OK] [RENAME]").inOrder()
        assertThat(p.tasks.single().steps[1].values.byPosition).isTrue()
        assertThat(p.tasks.single().steps[2].values.askText).isTrue()
    }

    @Test
    fun `a deleting button is asked about first, and stays with the user until he says something else`() {
        val p = showing().shows {
            open("Mail")
            tap("Old bill")
            tap("Delete")
        }
        assertThat(p.heard.last()).isEqualTo("Q_DELETE(Delete) [APP_PRESSES] [USER_PRESSES]")
        assertThat(p.tasks.single().steps.last().doer).isEqualTo(Doer.USER)
        // It has two ways to go, so "yes" isn't an answer.
        p.quiet().types("yes")
        assertThat(p.heard).containsExactly("> yes", "UNKNOWN", "Q_DELETE(Delete) [APP_PRESSES] [USER_PRESSES]").inOrder()
        p.quiet().presses(Text.APP_PRESSES)
        assertThat(p.tasks.single().steps.last().doer).isEqualTo(Doer.APP)
        assertThat(p.heard.single()).startsWith("NAME_IT(")
    }

    @Test
    fun `paying stays with the user, and that isn't a question`() {
        val p = showing().shows {
            open("Taxi")
            tap("Pay fees")
        }
        assertThat(p.heard).containsExactly("GOT_IT(2)", "steps: open Taxi, you_press Pay fees", "MONEY(Pay fees)", "NAME_IT(Taxi: pay fees) [OK] [RENAME]").inOrder()
    }

    @Test
    fun `nothing came of it, and there is always something to press`() {
        val said = mapOf(
            ShowEnd.DONE to "NOTHING_SEEN [YES] [NO]",
            ShowEnd.END_LOST to "NOTHING_SEEN [YES] [NO]",
            ShowEnd.CANCELLED to "NOTHING_KEPT [SHOW_NEW]",
            ShowEnd.OFF_LIMITS to "BANK [SHOW_NEW]",
            ShowEnd.HIDDEN_SCREEN to "HIDDEN_SCREEN [SHOW_NEW]",
            ShowEnd.DANGER to "DANGER_APP [SHOW_NEW]",
            ShowEnd.BROKEN to "SHOW_BROKE [SHOW_NEW]",
            ShowEnd.TOO_LONG to "TOO_LONG(80) [SHOW_NEW]",
            ShowEnd.CALL to "NOTHING_SEEN [YES] [NO]",
            ShowEnd.LOCKED to "NOTHING_SEEN [YES] [NO]",
            ShowEnd.QUIET to "NOTHING_SEEN [YES] [NO]",
            ShowEnd.SERVICE_GONE to "NOTHING_SEEN [YES] [NO]",
        )
        assertThat(said.keys).containsExactlyElementsIn(ShowEnd.entries)
        for ((end, line) in said) {
            val p = showing().shows(end) {}
            assertWithMessage("$end").that(p.heard).containsExactly(line)
            assertThat(p.did).contains(Effect.ComeBack)
            assertThat(p.tasks).isEmpty()
            p.quiet().presses(if ("YES" in line) Text.YES else Text.SHOW_NEW)
            assertThat(p.todo.single()).isInstanceOf(Effect.Show::class.java)
        }
    }

    @Test
    fun `the phone switched the app off in the middle of nothing`() {
        val p = showing()
        p.on = false
        p.shows(ShowEnd.SERVICE_GONE) {}
        assertThat(p.heard).containsExactly("NEEDS_SWITCH [TURN_ON]")
    }

    @Test
    fun `the way to the switch of the app is no part of what was shown`() {
        val t = Phone().ready().withTask("Shift").tasks.single()
        val (open, press) = t.steps
        val turn = press.copy(id = "turn", kind = StepKind.YOUR_TURN, values = press.values.copy(yourTurn = YourTurnReason.SYSTEM_DIALOG))
        val settings = open.copy(id = "settings")
        val stop = press.copy(id = "stop")
        assertThat(t.copy(steps = listOf(open, press, settings, turn, stop)).withoutTheSwitch().steps).containsExactly(open, press).inOrder()
        // Another app that was shown last stays, and so does a show that is only about the settings.
        for (steps in listOf(listOf(open, press, settings, stop), listOf(settings, turn), listOf(open, turn, settings, press))) {
            assertThat(t.copy(steps = steps).withoutTheSwitch().steps).isEqualTo(steps)
        }
    }

    @Test
    fun `a chat was opened and nothing was seen going out, so he is asked`() {
        val question = "NO_SENDING [SHOW_REST] [KEEP_SO_FAR] [THROW_AWAY]"
        val p = showing().shows {
            open("Chat")
            tap("Anna")
            back()
        }
        assertThat(p.heard.last()).isEqualTo(question)
        assertThat(p.tasks.single().state).isEqualTo(TaskState.DRAFT)
        p.quiet().presses(Text.KEEP_SO_FAR)
        assertThat(p.heard).doesNotContain(question)
        assertThat(p.tasks.single().state).isEqualTo(TaskState.UNTESTED)
        // Words that were typed and stayed in the field went to nobody.
        val typed = showing().shows {
            open("Chat")
            tap("Anna")
            type("hi")
            back()
        }
        assertThat(typed.heard.last()).isEqualTo(question)
        // With a message, or without a chat, there is nothing to ask.
        val sent = showing().shows {
            open("Chat")
            tap("Anna")
            send("hi")
            back()
        }
        assertThat(sent.heard).doesNotContain(question)
        assertThat(showing().shows { open("Taxi") }.heard).doesNotContain(question)
    }

    @Test
    fun `cut off in the middle, and the rest is shown later`() {
        val p = Phone(Lab(listOf("Anna", "Ben", "Cleo"))).ready().types("new").quiet().shows(ShowEnd.CALL) { open("Taxi") }
        assertThat(p.heard).containsExactly("GOT_IT(1)", "steps: open Taxi", "CUT_OFF [SHOW_REST] [KEEP_SO_FAR] [THROW_AWAY]").inOrder()
        assertThat(p.tasks.single().state).isEqualTo(TaskState.DRAFT)

        p.quiet().presses(Text.SHOW_REST)
        assertThat(p.heard).containsExactly("GO_THERE [*OK] [CANCEL]")
        p.quiet().presses(Text.OK).runs().shows { tap("Go online") }
        assertThat(p.heard).containsExactly("GOT_IT(2)", "steps: open Taxi, press Go online", "NAME_IT(Taxi: go online) [OK] [RENAME]").inOrder()
        assertThat(p.tasks.single().state).isEqualTo(TaskState.UNTESTED)
    }

    @Test
    fun `nobody understood the last press, so the user says whether that's all`() {
        val question = "END_LOST [SHOW_REST] [KEEP_SO_FAR] [THROW_AWAY]"
        val p = showing().shows(ShowEnd.END_LOST) { open("Taxi") }
        assertThat(p.heard).containsExactly("GOT_IT(1)", "steps: open Taxi", question).inOrder()
        assertThat(p.tasks.single().state).isEqualTo(TaskState.DRAFT)
        // He opens the same app again and is done. That brings nothing, so it is still open what was asked.
        val same = showing().shows(ShowEnd.END_LOST) { open("Taxi") }.presses(Text.SHOW_REST).presses(Text.OK).runs().quiet().shows { open("Taxi") }
        assertThat(same.heard.last()).isEqualTo(question)
        // The rest ends the same way, and the task still isn't whole.
        p.quiet().presses(Text.SHOW_REST).presses(Text.OK).runs().quiet().shows(ShowEnd.END_LOST) { tap("Go online") }
        assertThat(p.heard.last()).isEqualTo(question)
        assertThat(p.tasks.single().state).isEqualTo(TaskState.DRAFT)
        p.quiet().presses(Text.KEEP_SO_FAR)
        assertThat(p.heard).containsExactly("NAME_IT(Taxi: go online) [OK] [RENAME]")
        assertThat(p.tasks.single().state).isEqualTo(TaskState.UNTESTED)
    }

    @Test
    fun `cut off, and that's all of it`() {
        val p = showing().shows(ShowEnd.LOCKED) {
            open("Taxi")
            tap("Go online")
        }
        p.quiet().presses(Text.KEEP_SO_FAR)
        assertThat(p.heard).containsExactly("NAME_IT(Taxi: go online) [OK] [RENAME]")
        assertThat(p.tasks.single().state).isEqualTo(TaskState.UNTESTED)
    }

    @Test
    fun `cut off, and thrown away`() {
        val p = showing().shows(ShowEnd.QUIET) { open("Taxi") }.quiet().presses(Text.THROW_AWAY)
        assertThat(p.heard).containsExactly("NOTHING_KEPT [SHOW_NEW]")
        assertThat(p.tasks).isEmpty()
    }

    @Test
    fun `a bank opened in the middle`() {
        val p = showing().shows(ShowEnd.OFF_LIMITS) { open("Taxi") }
        assertThat(p.heard).containsExactly("GOT_IT(1)", "steps: open Taxi", "BANK", "CUT_OFF [SHOW_REST] [KEEP_SO_FAR] [THROW_AWAY]").inOrder()
    }

    @Test
    fun `half a task that is run by hand is a whole one`() {
        val p = showing().shows(ShowEnd.CALL) {
            open("Taxi")
            tap("Go online")
        }
        p.lab.online = false
        p.pressesTask("Taxi: go online").runs()
        assertThat(p.lab.online).isTrue()
        assertThat(p.tasks.single().state).isEqualTo(TaskState.UNTESTED)
        assertThat(p.heard.last()).isEqualTo("OK_Q [YES] [NO]")
    }

    @Test
    fun `names are free, but every name only once`() {
        val p = Phone().ready().withTask("Morning")
        p.types("new").shows {
            open("Clock")
            tap("Early alarm")
        }
        p.presses(Text.SWITCH_ON).quiet().presses(Text.RENAME).types("«morning»")
        assertThat(p.heard).containsExactly("NEW_NAME [CANCEL]", "> «morning»", "NAME_TAKEN(morning) [CANCEL]").inOrder()
        // Whoever changes his mind gets the suggestion.
        p.quiet().types("cancel")
        assertThat(p.heard).containsExactly("> cancel", "= Clock: early alarm", "TRY_FREE [*RUN] [LATER]").inOrder()
    }

    @Test
    fun `the same thing shown twice gets two names`() {
        val p = Phone().ready()
        repeat(3) {
            p.tell(Event.Did(Act.Show)).shows {
                open("Taxi")
                tap("Go o")
            }
            p.presses(Text.OK)
        }
        assertThat(p.tasks.map { it.name }).containsExactly("Taxi: go online", "Taxi: go offline", "Taxi: go online 2").inOrder()
    }

    @Test
    fun `the first try is offered, and later is fine too`() {
        val p = showing().shows {
            open("Taxi")
            tap("Go online")
        }
        p.presses(Text.OK).quiet().types("later")
        assertThat(p.heard).containsExactly("> later", "OK").inOrder()
        assertThat(p.todo).isEmpty()
    }

    @Test
    fun `it didn't do what was wanted, so that step is shown again`() {
        val p = showing().shows {
            open("Taxi")
            tap("Pay fees")
            tap("Go online")
        }
        p.lab.help = Lab.Help.HELPS
        p.presses(Text.OK).quiet().presses(Text.RUN).runs().quiet().presses(Text.NO)
        assertThat(p.heard).containsExactly("WHICH", "pick: open Taxi, you_press Pay fees, press Go online [CANCEL]").inOrder()
        val list = p.chat.messages.last()
        p.quiet().tell(Event.PressedLine(list.id, 2))
        assertThat(p.heard).containsExactly("ONLY_OPEN [*OK] [CANCEL]")
        assertThat((p.chat.messages.first { it.id == list.id }.body as Body.Steps).picked).isEqualTo(2)
        // A line can be pressed once.
        p.quiet().tell(Event.PressedLine(list.id, 0))
        assertThat(p.heard).isEmpty()
    }

    @Test
    fun `steps that nobody asked for any more`() {
        val p = Phone().ready()
        val shown = p.lab.show { open("Taxi") }
        p.tell(Event.ShowEnded(shown))
        assertThat(p.heard).containsExactly("SHOW_BROKE [SHOW_NEW]")
        assertThat(p.tasks).isEmpty()
        p.quiet().tell(Event.ShowEnded(Shown(emptyList(), ShowEnd.CANCELLED)))
        assertThat(p.heard).isEmpty()
        assertThat(p.did).isEmpty()
    }

    @Test
    fun `while something is shown nothing else begins`() {
        val p = Phone().ready().withTask("Morning").types("new")
        p.quiet().tell(Event.PressedTask(p.task("Morning").id))
        assertThat(p.heard).containsExactly("BUSY [*TRY_AGAIN]")
        assertThat(p.did).containsExactly(Effect.Open(Page.CHAT))
        // After an hour it was surely lost.
        p.todo.clear()
        p.later(minutes = 61).quiet().tell(Event.PressedTask(p.task("Morning").id))
        assertThat(p.todo.single()).isInstanceOf(Effect.Run::class.java)
    }

    @Test
    fun `whoever runs what was cut off gets the safest answers to the questions he never saw`() {
        val p = Phone().ready().types("new").shows(ShowEnd.CALL) {
            open("Mail")
            tap("Old bill")
            tap("Delete")
        }
        p.quiet().pressesTask(p.tasks.single().name).presses(Text.RUN)
        assertThat(p.tasks.single().steps.single { it.once }.doer).isEqualTo(Doer.USER)
        // "That's all of it" still asks.
        val q = Phone().ready().types("new").shows(ShowEnd.CALL) {
            open("Mail")
            tap("Old bill")
            tap("Delete")
        }
        assertThat(q.presses(Text.KEEP_SO_FAR).heard.last()).startsWith("Q_DELETE")
    }

    @Test
    fun `an answer about an earlier show still counts`() {
        val p = Phone().ready().types("new").shows {
            open("Clock")
            tap("Early alarm")
        }
        val old = p.chat.messages.last()
        assertThat(old.text).isEqualTo(Text.Q_SWITCH_ON)
        p.types("new").shows {
            open("Taxi")
            tap("Go online")
        }
        val name = p.chat.messages.last()
        p.quiet().tell(Event.Chose(old.id, 1))
        assertThat(p.tasks.first().steps.last().values.switchOn).isNull()
        assertThat(p.heard).containsExactly("= ${p.tasks.first().name}", "TRY_FREE [*RUN] [LATER]").inOrder()
        // The newer one isn't forgotten.
        p.quiet().tell(Event.Chose(name.id, 0))
        assertThat(p.heard).containsExactly("= ${p.tasks.last().name}", "TRY_FREE [*RUN] [LATER]").inOrder()
    }
}
