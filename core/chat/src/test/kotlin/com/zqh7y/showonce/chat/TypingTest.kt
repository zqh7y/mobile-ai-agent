package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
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
        p.chat = p.chat.copy(memory = p.chat.memory.copy(topic = null))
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
        assertThat(p.heard).containsExactly("> yes", "DELETED(Work) [ALL_TASKS]").inOrder()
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
}
