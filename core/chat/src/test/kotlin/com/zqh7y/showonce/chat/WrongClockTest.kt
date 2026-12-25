package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.tokens.Timetable
import com.zqh7y.showonce.tokens.TokenState
import com.zqh7y.showonce.tokens.Tokens
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

/**
 * Somebody sets the clock ahead, for a game or by mistake, and sets it right again. Afterwards the chat goes on as if that
 * had never happened. It begins on Friday, 25 December, at 10:00.
 */
class WrongClockTest {
    private fun messages(vararg people: String = arrayOf("Anna", "Ben", "Cleo")) =
        Phone(Lab(listOf("Dan", "Anna", "Ben", "Cleo"))).ready().withMessages("Streaks", *people).types("streaks every day at 8").quiet().also { it.tellsRuns = true }

    private fun hours(n: Long): Duration = Duration.ofHours(n)
    private fun days(n: Long): Duration = Duration.ofDays(n)
    private operator fun Duration.unaryMinus(): Duration = negated()

    private val small = mapOf("an hour" to hours(1), "20 hours" to hours(20))
    private val big = mapOf("3 days" to days(3), "a year" to days(365))

    /** Time goes by, and nobody is in the way: whatever comes up runs. Says on which days that was, by the clock on the wall. */
    private fun Phone.livesUntil(time: String): List<String> {
        val end = LocalDateTime.parse(time).atZone(now.zone)
        val ran = ArrayList<String>()
        while (now.isBefore(end)) {
            val next = plans.mapNotNull { Timetable.next(it, now, moment) }.minOrNull()
            now = listOfNotNull(next?.plusSeconds(3), now.plusHours(1), end).min()
            page = null
            looksAtTheClock()
            while (todo.isNotEmpty()) {
                if (todo.first() !is Effect.Run) {
                    answers(run = true)
                    continue
                }
                ran += "${now.toLocalDate()}"
                runs()
            }
        }
        return ran
    }

    /** The clock is ahead until the task ran once. */
    private fun Phone.livesAhead(by: Duration) = apply {
        turns(by)
        while (livesUntil("${now.toLocalDateTime().plusHours(1)}").isEmpty()) continue
        turns(-by)
        assertThat(ahead).isEqualTo(Duration.ZERO)
        quiet()
    }

    // ---- Planned times ----------------------------------------------------------------------------------------------

    @Test
    fun `it ran while the clock was ahead, and on the next days it runs once each`() {
        // With a small difference it was the run of that day. A noon that is 20 hours ahead has seen two mornings.
        val first = mapOf("an hour" to 27, "20 hours" to 28, "3 days" to 26, "a year" to 26)
        for ((name, by) in small + big) {
            val p = messages().at("2026-12-26T07:30:00").livesAhead(by)
            assertThat(p.lab.got).hasSize(3)
            assertWithMessage(name).that(p.livesUntil("2026-12-30T12:00:00")).isEqualTo((first.getValue(name)..30).map { "2026-12-$it" })
            assertWithMessage(name).that(p.heard.filter { it.startsWith("MISSED") }).isEmpty()
        }
    }

    @Test
    fun `the question stood there all night, and a yes to it still counts`() {
        for ((name, by) in big) {
            val p = messages("Anna").livesAhead(by).types("streaks every day at 23:30")
            p.at("2026-12-26T23:35:00").also { it.page = null }.looksAtTheClock()
            assertThat(p.todo.single()).isInstanceOf(Effect.AskTime::class.java)
            p.at("2026-12-27T10:16:00").looksAtTheClock().quiet().answers(run = true)
            assertWithMessage(name).that(p.todo.singleOrNull()).isInstanceOf(Effect.Run::class.java)
        }
    }

    @Test
    fun `a question from the time when the clock was ahead`() {
        for ((name, by) in big) {
            for (yes in listOf(true, false)) {
                val p = messages("Anna").turns(by).types("streaks every day at 9").also { it.page = null }
                p.at("${p.now.toLocalDate().plusDays(1)}T09:30:00").looksAtTheClock()
                assertThat(p.todo.single()).isInstanceOf(Effect.AskTime::class.java)
                // It still stands there when the clock is right again.
                p.turns(-by).answers(run = yes)
                if (yes) p.runs()
                assertWithMessage("$name, $yes").that(p.lab.got).hasSize(if (yes) 1 else 0)
                assertWithMessage("$name, $yes").that(p.livesUntil("2026-12-30T12:00:00").distinct().takeLast(4)).isEqualTo((27..30).map { "2026-12-$it" })
            }
        }
    }

    @Test
    fun `another time after a week with the wrong date`() {
        val p = messages("Anna").turns(days(3))
        assertThat(p.livesUntil("2027-01-04T12:00:00")).hasSize(7)
        p.turns(days(-3))
        p.types("streaks every day at 9")
        // The run of tomorrow is less than a day ahead, so it still counts.
        assertThat(p.livesUntil("2027-01-06T12:00:00")).isEqualTo((3..6).map { "2027-01-0$it" })
    }

    @Test
    fun `a time that was set while the clock was ahead`() {
        for ((name, by) in big) {
            val p = messages("Anna").at("2026-12-25T14:00:00").turns(by).types("streaks every day at 9").turns(-by).quiet()
            assertWithMessage(name).that(p.livesUntil("2026-12-27T12:00:00")).containsExactly("2026-12-26", "2026-12-27")
        }
    }

    @Test
    fun `once, and only a clock that was ahead has seen it go by`() {
        for (by in listOf(hours(36), days(2))) {
            val p = messages("Anna").types("streaks tomorrow at 18:00").turns(by).also { it.page = null }.looksAtTheClock(PhoneNow.LOCKED)
            assertThat(p.heard.last()).startsWith("MISSED")
            assertThat(p.plans.single().on).isFalse()
            // Somebody looks at the chat. The time is there again, and the page of the task shows it.
            p.turns(-by).opens()
            assertThat(p.plans.single().on).isTrue()
            assertThat(p.livesUntil("2026-12-28T12:00:00")).containsExactly("2026-12-26")
            assertThat(p.plans.single().on).isFalse()
        }
    }

    @Test
    fun `what waited behind another one doesn't start at a wrong time`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 8").turns(days(3)).at("2026-12-29T08:00:03").also { it.page = null }.looksAtTheClock()
        p.answers(run = true)
        assertThat(p.chat.memory.due).hasSize(1)
        // During the first one the clock is set right. It is ten in the morning.
        p.turns(days(-3)).turns(hours(2)).runs()
        assertThat(p.todo).isEmpty()
        assertThat(p.livesUntil("2026-12-28T12:00:00")).containsExactly("2026-12-27", "2026-12-27", "2026-12-28", "2026-12-28")
    }

    @Test
    fun `two at the same time come in the order of the tasks`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 8").types("streaks every day at 8")
        assertThat(p.plans.map { it.taskId }).isEqualTo(listOf("Morning", "Streaks").map { p.task(it).id })
        repeat(4) { i ->
            p.at("2026-12-2${6 + i}T08:00:03").also { it.page = null }.looksAtTheClock()
            assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
            p.answers(run = i != 1).also { if (i != 1) it.runs() }
            assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Morning").id))
            p.answers(run = i != 2).also { if (i != 2) it.runs() }
        }
        p.at("2026-12-30T08:30:00").looksAtTheClock()
        assertThat(p.todo).containsExactly(Effect.AskTime(listOf("Streaks", "Morning").map { p.task(it).id }))
        p.todo.clear()
        p.at("2026-12-30T12:00:00").quiet().looksAtTheClock()
        assertThat(p.heard).containsExactly("MISSED(Streaks) [*RUN]", "MISSED(Morning) [*RUN]").inOrder()
        assertThat(p.quiet().types("what is planned").heard.last()).isEqualTo("= Streaks | Morning")
    }

    // ---- A run that didn't come to its end --------------------------------------------------------------------------

    @Test
    fun `a run that was stopped while the clock was ahead is over when it is right again`() {
        for ((name, by) in big) {
            for (whom in listOf("Ben", null)) {
                val p = messages().turns(by).pressesTask("Streaks").runs { if (whom == null) it.onlyLeaves && it.person == null else it.once && it.person == whom }
                val before = p.lab.got.size
                p.turns(-by).quiet()
                p.at("2026-12-26T08:00:03").also { it.page = null }.looksAtTheClock().answers(run = true)
                assertWithMessage("$name, $whom").that(p.todo.singleOrNull()).isInstanceOf(Effect.Run::class.java)
                p.runs()
                assertWithMessage("$name, $whom").that(p.lab.got.drop(before)).containsExactly("Anna" to "hi", "Ben" to "hi", "Cleo" to "hi").inOrder()
            }
        }
    }

    @Test
    fun `with a small difference it is the same day, and nobody gets it twice`() {
        for ((name, by) in small) {
            val p = messages().turns(by).pressesTask("Streaks").runs { it.once && it.person == "Ben" }.turns(-by).quiet()
            p.later(minutes = 1).pressesTask("Streaks")
            assertWithMessage(name).that(p.heard.last()).isEqualTo("UNFINISHED(Streaks) [*GO_ON] [*FROM_START]")
        }
    }

    @Test
    fun `the phone comes up with an old date, and the rest get theirs`() {
        for ((name, by) in big) {
            val p = messages().pressesTask("Streaks").breaksOff(after = 40)
            val had = p.lab.got.toList()
            assertThat(had).isNotEmpty()
            p.starts().turns(-by).later(seconds = 30).comesBack()
            p.later(minutes = 1).pressesTask("Streaks")
            assertWithMessage(name).that(p.heard.last()).startsWith("UNFINISHED(Streaks)")
            // The net knows the time. Now it is the same day.
            p.turns(by).presses(Text.GO_ON).runs()
            assertWithMessage(name).that(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi", "Cleo" to "hi").inOrder()
            assertThat(p.livesUntil("2026-12-26T12:00:00")).containsExactly("2026-12-26")
        }
    }

    // ---- Everything else --------------------------------------------------------------------------------------------

    @Test
    fun `an old question for a text doesn't keep the times waiting`() {
        for ((name, by) in big) {
            val p = messages("Anna").withTask("Morning").turns(by)
            val t = p.task("Morning")
            p.tasks = p.tasks.map { x ->
                if (x.id != t.id) return@map x
                val typed = p.task("Streaks").steps.first { it.kind == StepKind.TYPE }
                x.copy(steps = x.steps + typed.copy(id = "s99", group = null, values = typed.values.copy(askText = true, text = null)))
            }
            p.pressesTask("Morning")
            assertThat(p.chat.memory.waiting).isInstanceOf(Waiting.RunTexts::class.java)
            p.turns(-by)
            assertWithMessage(name).that(p.livesUntil("2026-12-27T12:00:00")).containsExactly("2026-12-26", "2026-12-27")
        }
    }

    @Test
    fun `used up tokens come back`() {
        val p = messages("Anna").turns(days(365)).restarts()
        p.tokens = Tokens.spend(p.tokens, p.moment, 100)
        fun left() = Tokens.now(p.tokens, p.tier, p.moment).left
        assertThat(left()).isEqualTo(0)
        p.turns(days(-365)).later(minutes = 5).restarts()
        assertThat(left()).isEqualTo(0)
        p.later(minutes = 6 * 60).opens()
        assertThat(left()).isEqualTo(100)
        // Nobody writes anything down as long as nothing was used.
        val q = Phone().ready().restarts().opens()
        assertThat(q.tokens).isEqualTo(TokenState())
    }

    @Test
    fun `again means the last one by the clock that is right`() {
        for ((name, by) in big) {
            val p = messages("Anna").withTask("Morning").also { it.lab.online = false }.turns(by).pressesTask("Morning").runs().turns(-by)
            p.pressesTask("Streaks").runs().later(minutes = 40).opens()
            assertWithMessage(name).that(p.chat.messages.last { it.body is Body.Stripes }.line).startsWith("= Streaks | Morning")
            p.types("again")
            assertWithMessage(name).that(p.todo.filterIsInstance<Effect.Run>().singleOrNull()?.request?.task?.name).isEqualTo("Streaks")
        }
    }

    @Test
    fun `the task is shown above its run, even if something was said about it in the future`() {
        for ((name, by) in big) {
            val p = messages("Anna").turns(by).pressesTask("Streaks").runs().turns(-by)
            assertWithMessage(name).that(p.livesUntil("2026-12-26T08:05:00")).hasSize(1)
            assertWithMessage(name).that(p.heard.takeLast(2).first()).isEqualTo("= Streaks")
        }
    }

    @Test
    fun `whether it worked is asked once, and not until the wrong date has come`() {
        for ((name, by) in big) {
            val p = messages("Anna").turns(by)
            p.tell(Event.Did(Act.Settle(p.task("Streaks").id, p.task("Streaks").steps.first { it.kind == StepKind.TYPE }.id, Answer.SAME_TEXT)))
            p.turns(-by)
            p.pressesTask("Streaks").runs().later(days = 1).quiet().pressesTask("Streaks").runs()
            assertWithMessage(name).that(p.heard.filter { it.startsWith("OK_Q") }).isEmpty()
        }
    }

    @Test
    fun `the messages stay in the order in which they were said`() {
        val p = messages("Anna").turns(days(3)).types("hello").turns(days(-3)).types("help")
        // The app keeps them by their time.
        p.chat = p.chat.copy(messages = p.chat.messages.sortedBy { it.at })
        p.types("tokens")
        assertThat(p.chat.messages.map { it.id }).isInStrictOrder()
    }
}
