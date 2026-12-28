package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.tokens.Repeat
import org.junit.Test

/** People who don't know our words yet. Nothing is deleted, sent or lost because of a guess. */
class BeginnersTest {
    private val nos = listOf(
        "keep it", "don't delete it", "wait", "of course not", "stop", "undo", "bring it back", "keep morning", "I changed my mind",
        "не удаляй", "оставь", "ой нет", "лучше не надо", "подожди", "стоп", "верни", "вернуть", "не удаляй morning", "я передумала",
    )

    private fun Phone.asks(): Phone = apply {
        val t = tasks.single()
        val id = t.steps.first { it.kind == StepKind.TYPE }.id
        tasks = listOf(t.copy(steps = t.steps.map { if (it.id == id) it.copy(values = it.values.copy(text = null, askText = true)) else it }))
    }

    private fun message() = Phone(Lab(listOf("Anna"))).ready().withMessages("Streaks", "Anna")

    // ---- Yes and no -------------------------------------------------------------------------------------------------

    @Test
    fun `a no in other words is a no to every question`() {
        for (no in nos) {
            val p = Phone().ready().withTask("Morning").types("delete morning").quiet().types(no)
            assertWithMessage(no).that(p.heard).containsExactly("> $no", "OK").inOrder()
            assertThat(p.tasks).hasSize(1)
            val off = Phone().ready().withTask("Morning").types("turn off").quiet().types(no)
            assertWithMessage("$no, turn off?").that(off.heard).containsExactly("> $no", "OK").inOrder()
            assertThat(off.did).doesNotContain(Effect.SwitchOff)
        }
    }

    @Test
    fun `only a yes with every letter right deletes`() {
        for (typed in listOf("верн", "хорош", "yess", "удалии", "delet", "delette")) {
            val p = Phone().ready().withTask("Morning").types("delete morning").types(typed)
            assertWithMessage(typed).that(p.tasks).hasSize(1)
        }
        for (typed in listOf("верно", "yes", "удали", "delete")) {
            assertWithMessage(typed).that(Phone().ready().withTask("Morning").types("delete morning").types(typed).tasks).isEmpty()
        }
    }

    // ---- Undo -------------------------------------------------------------------------------------------------------

    @Test
    fun `what was deleted comes back with a word, too`() {
        for (undo in listOf("undo", "bring it back", "cancel", "верни", "отмени удаление", "отмена", "верни morning")) {
            val p = Phone().ready().withTask("Morning").types("morning every day at 8").types("delete morning").types("yes")
            assertThat(p.tasks).isEmpty()
            p.types(undo)
            assertWithMessage(undo).that(p.tasks.map { it.name }).containsExactly("Morning")
            assertThat(p.plan("Morning")).isEqualTo(8 * 60)
            assertThat(p.shown.last().line).isEqualTo("BROUGHT_BACK(Morning)")
        }
    }

    @Test
    fun `later and OK bring nothing back, and when the time is over nobody says it worked`() {
        for (other in listOf("later", "ok", "позже")) {
            assertWithMessage(other).that(Phone().ready().withTask("Morning").types("delete morning").types("yes").types(other).tasks).isEmpty()
        }
        val p = Phone().ready().withTask("Morning").types("delete morning").types("yes").tell(Event.DeletedForGood).quiet().types("верни")
        assertThat(p.heard).containsExactly("> верни", "NOTHING_BACK").inOrder()
    }

    private fun Phone.plan(name: String): Int? = plans.firstOrNull { it.taskId == task(name).id && it.on }?.minute

    // ---- "What should I type?" --------------------------------------------------------------------------------------

    @Test
    fun `a word that may mean stop is not sent without a question`() {
        for (stop in listOf("стоп", "не надо", "отмени", "нет", "я передумала", "stop", "never mind", "no", "cancel please", "don't send", "не отправляй")) {
            val p = message().asks().pressesTask("Streaks").quiet().types(stop)
            assertWithMessage(stop).that(p.heard).containsExactly("> $stop", "WRITE_OR_CANCEL($stop) [*WRITE_IT] [CANCEL]").inOrder()
            assertThat(p.todo).isEmpty()
            assertWithMessage("$stop, and once more").that(p.quiet().types(stop).heard).containsExactly("> $stop", "OK").inOrder()
            assertThat(p.todo).isEmpty()
        }
    }

    @Test
    fun `it can be the text after all, or another one comes`() {
        val p = message().asks().pressesTask("Streaks").types("стоп").presses(Text.WRITE_IT).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "стоп")
        val q = message().asks().pressesTask("Streaks").types("stop").types("yes")
        assertThat(q.shown.last().line).isEqualTo("WRITE_OR_CANCEL(stop) [*WRITE_IT] [CANCEL]")
        assertThat(q.types("see you soon").runs().lab.got).containsExactly("Anna" to "see you soon")
        assertThat(message().asks().pressesTask("Streaks").types("stop").presses(Text.CANCEL).todo).isEmpty()
        // A sentence with such a word in it is a sentence.
        assertThat(message().asks().pressesTask("Streaks").types("no, I can't come").runs().lab.got).containsExactly("Anna" to "no, I can't come")
    }

    @Test
    fun `neither a new text nor a new name is stop without a question`() {
        val p = message()
        val t = p.tasks.single()
        fun text(q: Phone): String? = q.tasks.single().steps.first { it.kind == StepKind.TYPE }.values.text
        p.tell(Event.Did(Act.AskText(t.id, t.steps.first { it.kind == StepKind.TYPE }.id))).types("стоп")
        assertThat(p.shown.last().line).isEqualTo("WRITE_OR_CANCEL(стоп) [WRITE_IT] [CANCEL]")
        assertThat(text(p)).isEqualTo("hi")
        assertThat(text(p.presses(Text.WRITE_IT))).isEqualTo("стоп")

        for (stop in listOf("stop", "стоп")) {
            val q = Phone().ready().withTask("Morning").types("rename morning").types(stop)
            assertThat(q.shown.last().line).isEqualTo("RENAME_Q(Morning, $stop) [RENAME] [CANCEL]")
            assertThat(q.types("no").tasks.single().name).isEqualTo("Morning")
        }
    }

    // ---- Times ------------------------------------------------------------------------------------------------------

    @Test
    fun `no plan is lost because of a guess`() {
        val lines = listOf(
            "Чайник" to "выключи чайник",
            "Чайник" to "отмени чайник",
            "Чайник" to "не включай чайник",
            "Выключить свет" to "не выключай свет",
            "Heater" to "turn off the heater",
            "Heater" to "cancel heater",
            "Heater" to "don't run heater",
            "Heater" to "stop heater",
        )
        for ((name, typed) in lines) {
            val p = Phone().ready().withTask(name).types("every day at 8").quiet().types(typed)
            assertWithMessage(typed).that(p.heard).containsExactly("> $typed", "REMOVE_TIME_Q($name) [REMOVE_TIME] [CANCEL]").inOrder()
            assertWithMessage(typed).that(p.plans).hasSize(1)
            assertThat(p.types("yes").plans).isEmpty()
        }
        // Whoever says it is understood at once.
        for (typed in listOf("heater no time", "don't run heater anymore", "heater без времени", "больше не запускай heater")) {
            assertWithMessage(typed).that(Phone().ready().withTask("Heater").types("every day at 8").types(typed).plans).isEmpty()
        }
    }

    @Test
    fun `turn it off runs the task that is called like that, and its plan stays`() {
        for ((name, typed) in listOf("Turn off heater" to "turn off the heater", "Выключить чайник" to "выключи чайник", "Отменить такси" to "отмени такси")) {
            val p = Phone().ready().withTask(name).types("every day at 8").types(typed)
            assertWithMessage(typed).that(p.todo.single()).isInstanceOf(Effect.Run::class.java)
            assertThat(p.plans).hasSize(1)
        }
        for ((name, typed) in listOf("Turn on heater" to "turn off the heater", "Включить чайник" to "выключи чайник")) {
            val p = Phone().ready().withTask(name).types("every day at 7").quiet().types(typed)
            assertWithMessage(typed).that(p.heard.last()).isEqualTo("DID_YOU_MEAN($name) [*YES] [CANCEL]")
            assertThat(p.todo).isEmpty()
            assertThat(p.plans).hasSize(1)
        }
    }

    @Test
    fun `one single day can't be skipped, and that is said`() {
        for (typed in listOf("skip morning today", "cancel morning tomorrow", "morning не сегодня")) {
            val p = Phone().ready().withTask("Morning").types("morning every day at 20").quiet().types(typed)
            assertWithMessage(typed).that(p.heard.last()).isEqualTo("SKIP_DAY(Morning) [REMOVE_TIME] [CANCEL]")
            assertThat(p.types("no").plans).hasSize(1)
        }
        val once = Phone().ready().withTask("Morning").types("morning today at 20").types("skip morning today")
        assertThat(once.shown.last().line).isEqualTo("REMOVE_TIME_Q(Morning) [REMOVE_TIME] [CANCEL]")
    }

    @Test
    fun `every other day leads to the days of the week`() {
        for (typed in listOf("morning every other day at 8", "morning через день в 8")) {
            val p = Phone().ready().withTask("Morning").quiet().types(typed)
            assertWithMessage(typed).that(p.heard.last()).isEqualTo("EVERY_OTHER_DAY [PICK_DAYS] [CANCEL]")
            assertThat(p.plans).isEmpty()
            p.types("yes").presses(Text.OK)
            assertThat(p.plans.single().minute).isEqualTo(8 * 60)
            assertThat(p.plans.single().repeat).isEqualTo(Repeat.DAYS)
        }
    }

    @Test
    fun `another time keeps the days`() {
        for (typed in listOf("change morning to 9", "move morning to 9:00", "перенеси morning на 9")) {
            val p = Phone().ready().withTask("Morning").types("morning mon wed 8:00").types(typed)
            val plan = p.plans.single()
            assertWithMessage(typed).that(listOf(plan.repeat, plan.days, plan.minute)).containsExactly(Repeat.DAYS, setOf(1, 3), 9 * 60).inOrder()
            assertThat(Phone().ready().withTask("Morning").types(typed).shown.last().line).startsWith("WHEN")
        }
    }

    @Test
    fun `in 5 minutes asks nothing more`() {
        for (typed in listOf("stopwatch in 5 minutes", "stopwatch 5 minutes from now", "stopwatch через 5 минут")) {
            val p = Phone().ready().withTask("Clock: Stopwatch").types(typed)
            assertWithMessage(typed).that(p.plans.singleOrNull()?.minute).isEqualTo(10 * 60 + 5)
        }
        assertThat(Phone().ready().withTask("Sign out").types("sign in in 5 minutes").plans).isEmpty()
    }

    // ---- Other words ------------------------------------------------------------------------------------------------

    @Test
    fun `writing to somebody asks for the task first`() {
        for (typed in listOf("message anna", "напиши anna", "message anna in 5 minutes")) {
            val p = Phone(Lab(listOf("Anna"))).ready().withMessages("Telegram: Anna", "Anna").types(typed)
            assertWithMessage(typed).that(p.shown.last().line).startsWith("DID_YOU_MEAN(Telegram: Anna)")
            assertThat(p.todo).isEmpty()
            assertThat(p.plans).isEmpty()
        }
        assertThat(message().types("message streaks 3 times").shown.last().line).isEqualTo("ONCE_EACH [*RUN] [CANCEL]")
    }

    @Test
    fun `one of several people goes, and not the whole task`() {
        for (typed in listOf("remove anna", "убери anna")) {
            val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Chat: Anna, Ben", "Anna", "Ben").types(typed)
            assertWithMessage(typed).that(p.shown.last().line).isEqualTo("REMOVE_PERSON_Q(Anna) [REMOVE] [CANCEL]")
        }
        val one = Phone(Lab(listOf("Anna"))).ready().withMessages("Chat: Anna", "Anna").types("remove anna")
        assertThat(one.shown.last().line).startsWith("DELETE_Q(Chat: Anna)")
    }

    @Test
    fun `it says once more why it stopped`() {
        for (typed in listOf("why did it stop", "почему остановился", "что случилось")) {
            val p = Phone().ready().withTask("Morning").withTask("Work").pressesTask("Work").runs(reason = StopReason.CALL) { true }
            val said = p.shown.last().line
            p.tell(Event.OpenedChat(GENERAL)).quiet().types(typed)
            assertWithMessage(typed).that(p.heard).containsExactly("> $typed", said).inOrder()
        }
        assertThat(Phone().ready().withTask("Morning").types("why did it stop").shown.last().line).startsWith("UNKNOWN")
    }

    @Test
    fun `what went wrong is about the task that ran last`() {
        for (typed in listOf("what went wrong", "ты сделал не то", "отправил не тому")) {
            val p = Phone().ready().withTask("Morning").withTask("Work").pressesTask("Morning").runs().tell(Event.OpenedChat(GENERAL)).quiet().types(typed)
            assertWithMessage(typed).that(p.heard).containsAtLeast("> $typed", "WHICH").inOrder()
            assertThat(p.chat.memory.open).isEqualTo(p.task("Morning").id)
        }
    }
}
