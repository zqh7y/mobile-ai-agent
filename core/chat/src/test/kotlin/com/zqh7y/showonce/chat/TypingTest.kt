package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.StepKind
import org.junit.Test

/** Typed answers mean the question that stands at the bottom, and nothing else. */
class TypingTest {
    /** Three tasks with names that are easy to read. */
    private fun phone(vararg names: String = arrayOf("Morning", "Work", "Yoga")): Phone {
        val p = Phone().ready()
        for (n in names) {
            p.tell(Event.Did(Act.Show)).shows {
                open("Taxi")
                tap("Go o")
            }
            p.presses(Text.RENAME).types(n).presses(Text.LATER)
        }
        p.chat = p.chat.copy(memory = p.chat.memory.copy(topic = null, open = GENERAL))
        return p.quiet()
    }

    @Test
    fun `a name behind Which one means what was asked about`() {
        val p = phone().types("delete")
        assertThat(p.heard).containsExactly("> delete", "WHICH_TASK [JUST_NAME(Yoga)] [JUST_NAME(Work)] [JUST_NAME(Morning)] [CANCEL]").inOrder()

        p.quiet().types("work")
        assertThat(p.heard).containsExactly("> work", "DELETE_Q(Work) [DELETE] [CANCEL]").inOrder()
        assertThat(p.todo).isEmpty()

        p.quiet().types("yes")
        // The "yes" stood in the chat of the task, and that is gone with it.
        assertThat(p.heard).containsExactly("DELETED(Work) [ALL_TASKS]")
        assertThat(p.tasks.map { it.name }).containsExactly("Morning", "Yoga")
    }

    @Test
    fun `a name that wasn't offered means it too`() {
        val p = phone("Garden", "A1", "B2", "C3", "D4", "E5", "F6").types("steps")
        assertThat(p.heard.last()).doesNotContain("Garden")
        p.quiet().types("garden")
        assertThat(p.heard).containsExactly("> garden", "STEPS_OF(Garden)", "steps: open Taxi, press Go online [MORE]").inOrder()
    }

    @Test
    fun `a number behind Which one is the one in that place`() {
        val p = phone().types("rename").quiet().types("2")
        assertThat(p.heard).containsExactly("> 2", "NEW_NAME [CANCEL]").inOrder()
        p.quiet().types("Office")
        assertThat(p.heard).containsExactly("> Office", "NAME_SET(Office)").inOrder()
        assertThat(p.tasks.map { it.name }).containsExactly("Morning", "Office", "Yoga")
    }

    @Test
    fun `run 2 behind Which one is the second of them, and it does what was asked about`() {
        val p = phone().types("rename").quiet().types("run 2")
        assertThat(p.heard).containsExactly("> run 2", "NEW_NAME [CANCEL]").inOrder()
        p.types("Office")
        assertThat(p.tasks.map { it.name }).containsExactly("Morning", "Office", "Yoga")
    }

    @Test
    fun `a new question takes over from the one before`() {
        val p = phone().types("rename work")
        assertThat(p.heard.last()).isEqualTo("NEW_NAME [CANCEL]")
        p.tell(Event.Did(Act.AskDelete(p.task("Yoga").id))).quiet().types("no")
        assertThat(p.heard).containsExactly("> no", "OK").inOrder()
        assertThat(p.tasks.map { it.name }).containsExactly("Morning", "Work", "Yoga")
    }

    @Test
    fun `every word can be a name, except cancel`() {
        val p = phone().types("rename work").types("delete yoga")
        assertThat(p.tasks.map { it.name }).containsExactly("Morning", "delete yoga", "Yoga")
        p.types("rename morning").quiet().types("Cancel")
        assertThat(p.heard).containsExactly("> Cancel", "OK").inOrder()
        assertThat(p.tasks.map { it.name }).containsExactly("Morning", "delete yoga", "Yoga")
    }

    @Test
    fun `typing the word on a choice is pressing it`() {
        val p = phone().types("work")
        p.runs()
        fun say(w: Words) = mapOf(Text.YES to "Ja!", Text.NO to "Nein").getOrDefault(w.text, "?")
        val question = p.chat.messages.last()
        assertThat(question.text).isEqualTo(Text.OK_Q)
        assertThat(Conversation.typed(" ja", p.chat, ::say)).isEqualTo(Event.Chose(question.id, 0))
        assertThat(Conversation.typed("NEIN", p.chat, ::say)).isEqualTo(Event.Chose(question.id, 1))
        assertThat(Conversation.typed("ja nein", p.chat, ::say)).isEqualTo(Event.Typed("ja nein"))
        assertThat(Conversation.typed("  ", p.chat, ::say)).isEqualTo(Event.Typed("  "))
        assertThat(Conversation.typed("ja", Chat(), ::say)).isEqualTo(Event.Typed("ja"))
    }

    @Test
    fun `morning or evening can be typed`() {
        for ((answer, minute) in listOf("evening" to 20 * 60, "in the morning" to 8 * 60, "вечера" to 20 * 60, "9 pm" to 21 * 60)) {
            val p = phone().also { it.hours24 = false }.types("work every day at 8")
            assertThat(p.heard).containsExactly("> work every day at 8", "MORNING_OR_EVENING [MORNING] [EVENING]").inOrder()
            p.types(answer)
            assertThat(p.plans.single().minute).isEqualTo(minute)
        }
    }

    @Test
    fun `one thing about a time is asked after the other`() {
        val p = phone().types("when work").quiet().types("once").types("tomorrow").types("7:30")
        assertThat(p.heard).containsExactly(
            "> once",
            "WHICH_DAY [TODAY] [TOMORROW]",
            "> tomorrow",
            "WHAT_TIME [CANCEL]",
            "> 7:30",
            "TIME_SET_ONCE(Work, 2026-12-26, 7:30)",
        ).inOrder()
        p.quiet().types("yoga monday 9:00").types("every week")
        assertThat(p.heard).containsExactly(
            "> yoga monday 9:00",
            "ONCE_OR_WEEKLY(1) [ONCE] [EVERY_WEEK]",
            "> every week",
            "TIME_SET_DAYS(Yoga, 1, 9:00) [OTHER_DAYS]",
        ).inOrder()
    }

    @Test
    fun `another command is another command, also behind a question`() {
        val p = phone().types("when work").quiet().types("tasks")
        assertThat(p.heard).containsExactly("> tasks", "YOUR_TASKS(3)", "= Morning | Work | Yoga").inOrder()
        assertThat(p.chat.memory.waiting).isNull()
        // Nobody waits for a time any more.
        p.quiet().types("every day")
        assertThat(p.heard.first()).isEqualTo("> every day")
        assertThat(p.plans).isEmpty()
    }

    @Test
    fun `a name with a typo is enough, but not for something that goes out to somebody`() {
        assertThat(phone().types("mornign").todo.single()).isInstanceOf(Effect.Run::class.java)
        for (typed in listOf("streks", "run streks")) {
            val p = Phone().ready().withMessages("Streaks", "Anna", "Ben").withTask("Work").types(typed)
            assertThat(p.heard.last()).isEqualTo("DID_YOU_MEAN(Streaks) [*YES] [CANCEL]")
            assertThat(p.todo).isEmpty()
            assertThat(p.types("yes").todo).hasSize(1)
        }
        // A time is only the beginning of the same thing.
        val p = Phone().ready().withMessages("Streaks", "Anna", "Ben").types("streks every day at 8")
        assertThat(p.plans).isEmpty()
        assertThat(p.quiet().presses(Text.YES).heard.first()).isEqualTo("TIME_SET_DAILY(Streaks, 8:00)")
    }

    @Test
    fun `deleting and renaming always ask, also when every letter is right`() {
        val p = phone().types("rename work to office")
        assertThat(p.heard).containsExactly("> rename work to office", "RENAME_Q(Work, office) [RENAME] [CANCEL]").inOrder()
        assertThat(p.quiet().types("no").heard).containsExactly("> no", "OK").inOrder()
        p.types("rename work to office").types("yes")
        assertThat(p.tasks.map { it.name }).containsExactly("Morning", "office", "Yoga")
        // One name for two tasks would be a riddle every day.
        assertThat(p.quiet().types("rename office to YOGA").heard.last()).isEqualTo("NAME_TAKEN(YOGA) [CANCEL]")
        p.types("Office").types("delete office").types("delete morning")
        assertThat(p.tasks).hasSize(3)
    }

    @Test
    fun `something else altogether`() {
        assertThat(phone().types("what a lovely day it is").heard.last()).isEqualTo("UNKNOWN [SHOW_NEW] [ALL_TASKS] [HELP_WORD]")
        val p = Phone().ready()
        assertThat(p.types("help").types("what a lovely day it is").heard.last()).isEqualTo("UNKNOWN [SHOW_NEW] [HELP_WORD]")
    }

    @Test
    fun `what isn't understood is asked again, and changes nothing`() {
        val p = phone().types("delete work").quiet().types("maybe tomorrow or so")
        assertThat(p.heard).containsExactly("> maybe tomorrow or so", "UNKNOWN", "DELETE_Q(Work) [DELETE] [CANCEL]").inOrder()
        assertThat(p.tasks).hasSize(3)
        p.quiet().types("да")
        assertThat(p.tasks).hasSize(2)
    }

    @Test
    fun `an answer wins over a name, but only while something is asked`() {
        // By typing nobody can call a task "No". It can come from a file.
        val p = Phone().ready().withTask("Later 1").withTask("OK 1").withTask("Нет 1")
        p.tasks = p.tasks.map { it.copy(name = it.name.removeSuffix(" 1")) }
        assertThat(p.types("delete ok").types("нет").todo).isEmpty()
        assertThat(p.tasks).hasSize(3)
        p.types("delete later").types("ok")
        assertThat(p.tasks.map { it.name }).containsExactly("OK", "Нет")
        // Nothing is asked, so it is the task again.
        assertThat(p.later(minutes = 60).opens().types("ok").todo).hasSize(1)
        val q = phone("Yes", "Work").types("run")
        assertThat(q.heard.last()).startsWith("WHICH_TASK")
        assertThat((q.types("yes").todo.single() as Effect.Run).request.task.name).isEqualTo("Yes")
    }

    @Test
    fun `whoever wants no name gets the one that was suggested`() {
        for (no in listOf("no", "нет", "later", "cancel")) {
            val p = Phone().ready().types("new").shows {
                open("Taxi")
                tap("Go online")
            }
            p.presses(Text.RENAME).quiet().types(no)
            assertWithMessage(no).that(p.heard).containsExactly("> $no", "= Taxi: go online", "TRY_FREE [*RUN] [LATER]").inOrder()
            assertThat(p.tasks.single().name).isEqualTo("Taxi: go online")
        }
        // A message can be anything.
        val q = Phone(Lab(listOf("Anna"))).ready().withMessages("Streaks", "Anna")
        q.tell(Event.Did(Act.AskText(q.tasks.single().id, q.tasks.single().steps.first { it.kind == StepKind.TYPE }.id))).types("no")
        assertThat(q.tasks.single().steps.first { it.kind == StepKind.TYPE }.values.text).isEqualTo("no")
    }

    @Test
    fun `whoever means the task although he writes the opposite can say yes`() {
        val p = Phone().ready().withTask("Закончить смену").types("начать смену")
        assertThat(p.heard.last()).isEqualTo("DID_YOU_MEAN(Закончить смену) [*YES] [CANCEL]")
        assertThat(p.types("да").todo).hasSize(1)
        // At a time it would run by itself.
        val q = Phone().ready().withTask("Go online").types("go ofline every day at 8")
        assertThat(q.plans).isEmpty()
        assertThat(q.heard.last()).startsWith("DID_YOU_MEAN(Go online)")
        // The same side, only in other words.
        for ((name, typed) in listOf("Включить свет" to "включи свет", "Start my shift" to "start shift", "Go offline" to "go offlin")) {
            assertWithMessage(typed).that(Phone().ready().withTask(name).types(typed).todo).hasSize(1)
        }
    }

    @Test
    fun `OK behind something that was only said starts nothing, and an open question still can be said yes to`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").pressesTask("Streaks").runs { it.once && it.person == "Ben" }
        assertThat(p.types("yes").todo).isEmpty()
        assertThat(p.types("streaks").types("yes").runs().lab.got.map { it.first }).containsExactly("Anna", "Ben").inOrder()
    }

    @Test
    fun `the word on a choice can be typed as well`() {
        val words = mapOf(
            Text.REMOVE to "Remove", Text.CANCEL to "Cancel", Text.TURN_OFF to "Turn off", Text.CLEAR to "Clear", Text.GO_ON to "Go on",
            Text.RUN to "Run it", Text.YES to "Yes", Text.FLIP to "Перекл.", Text.ALWAYS to "Always “%s”", Text.THE_FIRST to "The first one", Text.OK to "OK",
        )
        fun say(w: Words) = words[w.text].orEmpty().replace("%s", (w.args.firstOrNull() as? Arg.Name)?.text.orEmpty())
        fun Phone.writes(line: String) = tell(Conversation.typed(line, chat, ::say))

        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben")
        p.tell(Event.Did(Act.AskRemovePerson(p.tasks.single().id, p.tasks.single().groups.single().id, "Ben"))).writes("remove")
        assertThat(p.task("Streaks").people.toSet()).containsExactly("Anna")
        assertThat(p.types("clear the chat").writes("clear").chat.messages.map { it.line }).contains("CLEARED")
        assertThat(p.types("turn off").writes("Turn off!").did).contains(Effect.SwitchOff)

        val q = Phone(Lab(listOf("Anna", "Ben"))).ready().types("new").shows {
            open("Chat")
            tap("Anna")
        }
        assertThat(q.writes("always anna").circled.last()).isEqualTo("Q_LIST: ALWAYS")
        // Under a stop the word goes on, and "OK" doesn't.
        val s = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").pressesTask("Streaks").runs { it.once && it.person == "Ben" }
        assertThat(s.writes("ok").todo).isEmpty()
        val u = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").pressesTask("Streaks").runs { it.once && it.person == "Ben" }
        assertThat(u.writes("go on").todo).hasSize(1)
    }

    @Test
    fun `the word on a choice further up is no answer to what stands below it`() {
        val p = Phone().ready().withTask("Morning").pressesTask("Morning").runs().tell(Event.FileFailed(FileProblem.NEWER))
        assertThat(p.chat.messages.count { it.asks }).isGreaterThan(0)
        val e = Conversation.typed("no", p.chat) { if (it.text == Text.NO) "No" else "-" }
        assertThat(e).isEqualTo(Event.Typed("no"))
    }

    @Test
    fun `the number of a task that isn't there any more is no other task`() {
        val p = Phone().ready().withTask("Aaa").withTask("Bbb").withTask("Ccc").types("tasks").types("delete aaa").types("yes")
        assertThat(p.quiet().types("run 1").todo).isEmpty()
        assertThat(p.heard.last()).isEqualTo("GONE")
        p.types("rename 2 to Work")
        p.types("yes")
        assertThat(p.tasks.map { it.name }).containsExactly("Work", "Ccc")
    }
}
