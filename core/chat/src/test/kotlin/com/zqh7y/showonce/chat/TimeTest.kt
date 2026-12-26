package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import com.zqh7y.showonce.tokens.Tokens
import org.junit.Test
import java.time.Duration

/** Tasks that run by themselves: setting a time, and what comes of it. It begins on Friday, 25 December, at 10:00. */
class TimeTest {
    private fun messages(vararg people: String = arrayOf("Anna", "Ben", "Cleo")) =
        Phone(Lab(listOf("Dan", "Anna", "Ben", "Cleo"))).ready().withMessages("Streaks", *people).types("streaks every day at 8").quiet()

    private fun Phone.inUseAt(time: String) = at(time).also { it.page = null }.quiet().looksAtTheClock()

    private fun Phone.locked(time: String) = at(time).also { it.page = null }.quiet().looksAtTheClock(PhoneNow.LOCKED)

    private val Phone.plan: TimePlan get() = plans.single()

    // ---- Twice to nobody --------------------------------------------------------------------------------------------

    @Test
    fun `a planned time goes on with a run that was stopped this morning`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").runs { it.once && it.person == "Ben" }
        assertThat(p.lab.got).containsExactly("Anna" to "hi")

        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
        p.answers(run = true).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi", "Cleo" to "hi").inOrder()
        // The chat was about it just now.
        assertThat(p.heard).containsExactly("FINISHED(8)")
    }

    @Test
    fun `the same when he then wanted to begin again and stopped before anybody got it`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").runs { it.once && it.person == "Ben" }
        p.pressesTask("Streaks").presses(Text.FROM_START).runs { it.once }
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
        p.answers(run = true).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi", "Cleo" to "hi").inOrder()
    }

    @Test
    fun `the same when it was asked after an unlock`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").runs { it.once && it.person == "Cleo" }
        p.locked("2026-12-26T08:00:03")
        assertThat(p.todo).isEmpty()
        p.inUseAt("2026-12-26T09:10:00")
        assertThat(p.todo).containsExactly(Effect.AskTime(listOf(p.task("Streaks").id)))
        p.answers(run = true).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi", "Cleo" to "hi").inOrder()
        // It isn't asked again on this day, but on the next one everybody gets the new one.
        p.inUseAt("2026-12-26T09:20:00")
        assertThat(p.todo).isEmpty()
        p.inUseAt("2026-12-27T08:00:03")
        p.answers(run = true).runs()
        assertThat(p.lab.got).hasSize(6)
    }

    @Test
    fun `everybody got it this morning, though the run didn't come to its end`() {
        var sent = 0
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").runs { s -> s.onlyLeaves && sent++ == 2 || s.once && s.person == "nobody" }
        assertThat(p.lab.got).hasSize(3)
        assertThat(p.heard.filter { "GO_ON" in it || "TRY_AGAIN" in it }).isEmpty()
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).isEmpty()
        assertThat(p.heard).isEmpty()
        p.inUseAt("2026-12-27T08:00:03")
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
    }

    @Test
    fun `Android ended the app at the end of it, so nobody knows whether the last one got it`() {
        val p = messages().at("2026-12-26T07:58:00").pressesTask("Streaks").quiet().dies()
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna+Ben)", "MAYBE_SENT(Cleo)").inOrder()
        // Two minutes later nothing goes out by itself. The user has to look first.
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).isEmpty()
        p.inUseAt("2026-12-27T08:00:03")
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
    }

    @Test
    fun `a run in the morning doesn't use up the time of another day`() {
        val p = messages()
        p.types("streaks tomorrow at 9").pressesTask("Streaks").dies()
        assertThat(p.plan.on).isTrue()
        p.inUseAt("2026-12-26T09:00:03")
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
    }

    // ---- One day, one run -------------------------------------------------------------------------------------------

    @Test
    fun `nobody answers, and the chat doesn't fill up with it`() {
        val p = messages().locked("2026-12-26T08:00:03")
        val before = p.chat.messages
        repeat(115) { i ->
            p.at("2026-12-26T09:00:00").later(minutes = i.toLong()).looksAtTheClock()
            // The question may have been cut off by something, so it comes again.
            assertThat(p.todo.removeFirst()).isEqualTo(Effect.AskTime(listOf(p.task("Streaks").id)))
            assertThat(p.todo).isEmpty()
        }
        assertThat(p.chat.messages).isEqualTo(before)
        // A moment later it is still the same question.
        p.looksAtTheClock().later(seconds = 5).looksAtTheClock()
        assertThat(p.todo).isEmpty()
    }

    @Test
    fun `a look at the clock in the middle of a countdown changes nothing`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 7:15")
        p.locked("2026-12-26T07:15:03").at("2026-12-26T08:00:03").looksAtTheClock()
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
        // The bar with the countdown is a thing in front, too. So the phone counts as busy, and only the late one is due.
        p.later(seconds = 4).looksAtTheClock(PhoneNow.BUSY)
        assertThat(p.todo).hasSize(1)
        p.later(seconds = 6).answers(run = true).runs()
        assertThat(p.lab.got).hasSize(1)
        // And then it's the turn of the other one.
        assertThat(p.todo).containsExactly(Effect.AskTime(listOf(p.task("Morning").id)))
    }

    @Test
    fun `a countdown that was cut off is a question from then on`() {
        for (yes in listOf(true, false)) {
            val p = messages("Anna").inUseAt("2026-12-26T08:00:00")
            val id = p.task("Streaks").id
            assertThat(p.todo).containsExactly(Effect.CountDown(id))
            // The screen goes dark after three seconds, and nobody has answered. Maybe somebody wanted to stop it.
            p.todo.clear()
            p.at("2026-12-26T08:00:20").looksAtTheClock()
            assertThat(p.todo).containsExactly(Effect.AskTime(listOf(id)))
            // That one is cut off, too. It goes on with questions.
            for (time in listOf("08:00:50", "08:02:00", "10:59:00")) {
                p.todo.clear()
                p.at("2026-12-26T$time").looksAtTheClock()
                assertWithMessage(time).that(p.todo).containsExactly(Effect.AskTime(listOf(id)))
            }
            p.answers(yes)
            if (yes) p.runs()
            assertThat(p.todo).isEmpty()
            assertThat(p.lab.got).hasSize(if (yes) 1 else 0)
            assertThat(p.heard).hasSize(if (yes) 2 else 0)
            // This day is over, and tomorrow is a day like every other.
            assertThat(p.at("2026-12-26T10:59:40").looksAtTheClock().todo).isEmpty()
            assertThat(p.inUseAt("2026-12-27T08:00:03").todo).containsExactly(Effect.CountDown(id))
        }
    }

    @Test
    fun `the same when the app was ended in the middle of the countdown, or something was started by hand`() {
        for (cut in listOf<Phone.() -> Phone>({ dies() }, { restarts() }, { pressesTask("Work").runs() })) {
            val p = messages("Anna").withTask("Work").inUseAt("2026-12-26T08:00:00").later(seconds = 3).also { it.todo.clear() }.cut().later(seconds = 25).looksAtTheClock()
            assertThat(p.todo).containsExactly(Effect.AskTime(listOf(p.task("Streaks").id)))
            assertThat(p.lab.got).isEmpty()
        }
    }

    @Test
    fun `a look at the clock three seconds into the countdown leaves it alone`() {
        for (yes in listOf(true, false)) {
            val p = messages("Anna").inUseAt("2026-12-26T08:00:00")
            for (phone in PhoneNow.entries) p.later(seconds = 1).looksAtTheClock(phone)
            assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
            // "Now", or the ten seconds are over. The other one is "Not today".
            p.at("2026-12-26T08:00:10").answers(yes)
            if (yes) p.runs()
            assertThat(p.lab.got).hasSize(if (yes) 1 else 0)
            assertThat(p.at("2026-12-26T08:00:50").looksAtTheClock().todo).isEmpty()
        }
    }

    @Test
    fun `two at the same time, and the first countdown was cut off`() {
        for (time in listOf("08:00:20", "08:02:00", "08:20:00", "09:00:00")) {
            for (yes in listOf(true, false)) {
                val p = messages("Anna").withTask("Morning").types("morning every day at 8").also { it.lab.online = false }.inUseAt("2026-12-26T08:00:00")
                assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
                p.todo.clear()
                // One question for both of them. Whoever wanted to stop the first one doesn't have to be quick with the second.
                p.at("2026-12-26T$time").looksAtTheClock()
                assertWithMessage(time).that(p.todo).containsExactly(Effect.AskTime(p.tasks.map { it.id }))
                p.answers(yes)
                if (yes) p.runs().runs()
                assertThat(p.todo).isEmpty()
                assertThat(p.lab.got).hasSize(if (yes) 1 else 0)
                assertThat(p.lab.online).isEqualTo(yes)
                assertThat(p.later(minutes = 5).looksAtTheClock().todo).isEmpty()
                assertThat(p.inUseAt("2026-12-27T08:00:03").todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
            }
        }
    }

    @Test
    fun `a question that nobody answers doesn't stand in the way of the next one that is on time`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 8:30").inUseAt("2026-12-26T08:00:00")
        p.todo.clear()
        p.at("2026-12-26T08:00:20").looksAtTheClock()
        p.todo.clear()
        p.at("2026-12-26T08:30:02").looksAtTheClock()
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Morning").id))
        p.answers(run = true).runs()
        assertThat(p.todo).containsExactly(Effect.AskTime(listOf(p.task("Streaks").id)))
    }

    @Test
    fun `whoever ran it himself doesn't get it a second time by the clock`() {
        // Whatever sends something runs once a day.
        val p = messages("Anna").at("2026-12-25T12:00:00").types("streaks every day at 20:00").pressesTask("Streaks").runs()
        assertThat(p.plan.handled).isEqualTo("2026-12-25")
        assertThat(p.inUseAt("2026-12-25T20:00:03").todo).isEmpty()
        assertThat(p.inUseAt("2026-12-26T20:00:03").todo).hasSize(1)

        // For everything else the time has to be near.
        for ((time, comes) in listOf("16:50" to true, "17:10" to false)) {
            val q = Phone().ready().withTask("Morning").types("morning every day at 20:00").also { it.lab.online = false }
            q.at("2026-12-25T$time:00").pressesTask("Morning").runs()
            assertWithMessage(time).that(q.inUseAt("2026-12-25T20:00:03").todo).hasSize(if (comes) 1 else 0)
        }
    }

    @Test
    fun `a time that is set after a run of that day`() {
        val p = messages("Anna").pressesTask("Streaks").runs()
        // "Every day" begins tomorrow then.
        p.types("streaks every day at 12:00")
        assertThat(p.inUseAt("2026-12-25T12:00:03").todo).isEmpty()
        assertThat(p.inUseAt("2026-12-26T12:00:03").todo).hasSize(1)
        val later = messages("Anna").pressesTask("Streaks").runs().at("2026-12-26T10:00:00").types("streaks every day at 12:00")
        assertThat(later.inUseAt("2026-12-26T12:00:03").todo).hasSize(1)
        // But whoever says "today" wants it today.
        val q = messages("Anna").pressesTask("Streaks").runs().types("streaks today at 12:00")
        assertThat(q.inUseAt("2026-12-25T12:00:03").todo).hasSize(1)
    }

    /** Anna got it. Then it was stopped, or the phone died, before the run came to its end. */
    private fun almost(isTold: Boolean = true) =
        messages("Anna").pressesTask("Streaks").run { if (isTold) runs { it.onlyLeaves } else dies() }.later(minutes = 1).also { assertThat(it.lab.got).hasSize(1) }

    @Test
    fun `a time that is set after everybody got it, though that run didn't come to its end`() {
        for (isTold in listOf(true, false)) {
            val p = almost(isTold).types("streaks every day at 12:00")
            assertThat(p.inUseAt("2026-12-25T12:00:03").todo).isEmpty()
            assertThat(p.heard).isEmpty()
            assertThat(p.inUseAt("2026-12-26T12:00:03").todo).hasSize(1)

            // "Today" means once more today, and nobody has to be asked for that a second time.
            val q = almost(isTold).types("streaks today at 12:00").inUseAt("2026-12-25T12:00:03").answers(run = true).runs()
            assertThat(q.lab.got).containsExactly("Anna" to "hi", "Anna" to "hi")
        }
        // Without tokens it is said at once, and not after a countdown.
        val poor = almost().types("streaks today at 12:00").also { it.tokens = Tokens.spend(TokenState(), it.moment, 100) }.inUseAt("2026-12-25T12:00:03")
        assertThat(poor.todo).isEmpty()
        assertThat(poor.heard).containsExactly("= Streaks", "OUT(100, at)").inOrder()
    }

    @Test
    fun `changing the task doesn't take away a time that was set after everybody got it`() {
        val p = almost().types("streaks today at 12:00")
        p.tell(Event.Did(Act.Settle(p.task("Streaks").id, p.task("Streaks").steps.first { it.once }.id, Answer.USER_PRESSES)))
        assertThat(p.inUseAt("2026-12-25T12:00:03").todo).hasSize(1)
    }

    @Test
    fun `the second round of that day ended before anything went out, so the one from this morning still counts`() {
        for (end in listOf<Phone.() -> Phone>({ dies(1) }, { runs { it.once } })) {
            val p = almost().types("streaks today at 12:00").inUseAt("2026-12-25T12:00:03").answers(run = true).end().quiet().pressesTask("Streaks")
            assertThat(p.heard).containsExactly("NOTHING_LEFT(Streaks) [*FROM_START] [CANCEL]")
            assertThat(p.lab.got).hasSize(1)
        }
    }

    @Test
    fun `a time from before never sends to them again, whatever became of the mark in the timetable`() {
        for (isTold in listOf(true, false)) {
            val p = messages("Anna").at("2026-12-26T07:50:00").pressesTask("Streaks").run { if (isTold) runs { it.onlyLeaves } else dies() }
            assertThat(p.plan.handled).isEqualTo("2026-12-26")
            p.plans = p.plans.map { it.copy(handled = null, marks = emptyList()) }
            p.inUseAt("2026-12-26T08:00:03").answers(run = true)
            assertThat(p.todo).isEmpty()
            assertThat(p.heard.last()).isEqualTo("NOTHING_LEFT(Streaks) [*FROM_START] [CANCEL]")
        }
    }

    @Test
    fun `a run after midnight was for the evening before`() {
        for (tells in listOf(true, false)) wasForTheEveningBefore(tells)
    }

    private fun wasForTheEveningBefore(tells: Boolean) {
        val p = messages("Anna").also { it.tellsRuns = tells }.types("streaks every day at 23:30").locked("2026-12-26T23:30:03").inUseAt("2026-12-27T00:10:00")
        p.answers(run = true).runs()
        assertThat(p.plan.handled).isEqualTo("2026-12-26")
        assertThat(p.inUseAt("2026-12-27T23:30:03").todo).hasSize(1)
        // The same when nobody was asked yet, and the user starts it himself.
        val q = messages("Anna").also { it.tellsRuns = tells }.types("streaks every day at 23:30").at("2026-12-27T00:10:00").pressesTask("Streaks").runs()
        assertThat(q.plan.handled).isEqualTo("2026-12-26")
        assertThat(q.inUseAt("2026-12-27T23:30:03").todo).hasSize(1)
    }

    @Test
    fun `the question stood there all night`() {
        val p = messages("Anna").types("streaks every day at 23:30").locked("2026-12-26T23:30:03").inUseAt("2026-12-26T23:35:00")
        // In the morning it is too late for it, and the chat says so. But the question is still on the screen.
        p.inUseAt("2026-12-27T10:16:00")
        assertThat(p.heard).containsExactly("MISSED(Streaks) [*RUN]")
        p.answers(run = true).runs()
        assertThat(p.lab.got).hasSize(1)
        // This was the run of the new day.
        assertThat(p.inUseAt("2026-12-27T23:30:03").todo).isEmpty()
        assertThat(p.inUseAt("2026-12-28T23:30:03").todo).hasSize(1)
    }

    @Test
    fun `a second yes to the same question isn't a second run`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 8").locked("2026-12-26T08:00:03").inUseAt("2026-12-26T08:30:00")
        val yes = Event.TimeAnswered(p.tasks.map { it.id }, run = true)
        p.lab.online = false
        p.answers(run = true).tell(yes).runs().tell(yes).runs().tell(yes)
        assertThat(p.todo).isEmpty()
        assertThat(p.lab.got).hasSize(1)
        assertThat(p.runs).hasSize(2)
    }

    @Test
    fun `yes, no and missed are written down at once`() {
        for (answer in listOf(true, false)) {
            val p = messages().inUseAt("2026-12-26T08:00:03").answers(answer)
            assertWithMessage("$answer").that(p.plan.handled).isEqualTo("2026-12-26")
            // Android ends the app right after that.
            p.todo.clear()
            p.dies().inUseAt("2026-12-26T08:02:00")
            assertWithMessage("$answer").that(p.todo).isEmpty()
        }
        val p = messages().locked("2026-12-26T08:00:03").inUseAt("2026-12-26T11:05:00")
        assertThat(p.heard).containsExactly("MISSED_TIME(Streaks, 8:00) [*RUN]")
        assertThat(p.plan.handled).isEqualTo("2026-12-26")
        p.dies().inUseAt("2026-12-26T11:06:00")
        assertThat(p.heard).isEmpty()
    }

    @Test
    fun `the app was ended before anybody answered, so the question comes again`() {
        val p = messages().inUseAt("2026-12-26T08:00:03").dies().inUseAt("2026-12-26T08:03:00")
        assertThat(p.todo).containsExactly(Effect.AskTime(listOf(p.task("Streaks").id)))
    }

    @Test
    fun `whoever starts it by hand has taken care of its time`() {
        val p = messages().locked("2026-12-26T08:00:03").inUseAt("2026-12-26T09:00:00")
        p.todo.clear()
        p.later(seconds = 40).pressesTask("Streaks").runs { it.once }
        assertThat(p.plan.handled).isEqualTo("2026-12-26")
        p.inUseAt("2026-12-26T09:02:00")
        assertThat(p.todo).isEmpty()
        assertThat(p.heard).isEmpty()
    }

    @Test
    fun `two at the same time run one after the other`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 8")
        p.lab.online = false
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
        p.answers(run = true).runs()
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Morning").id))
        p.answers(run = true).runs()
        assertThat(p.lab.got).hasSize(1)
        assertThat(p.lab.online).isTrue()

        // One question for all of them after an unlock.
        p.also { it.lab.online = false }.locked("2026-12-27T08:00:03").inUseAt("2026-12-27T08:30:00")
        assertThat(p.todo).containsExactly(Effect.AskTime(p.tasks.map { it.id }))
        p.answers(run = true).runs().runs()
        assertThat(p.lab.got).hasSize(2)
        assertThat(p.lab.online).isTrue()
    }

    @Test
    fun `the second one doesn't come out of the blue after the app was ended in the first`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 8")
        p.lab.online = false
        p.locked("2026-12-26T08:00:03").inUseAt("2026-12-26T08:30:00").answers(run = true).quiet().dies()
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "MAYBE_SENT(Anna) [*FROM_START]", "MISSED(Morning) [*RUN]").inOrder()
        assertThat(p.todo).isEmpty()
        // Hours later another run begins and ends.
        p.at("2026-12-26T15:00:00").withTask("Work").pressesTask("Work").runs()
        assertThat(p.todo).isEmpty()
        assertThat(p.plans.map { it.handled }).containsExactly("2026-12-26", "2026-12-26")
    }

    @Test
    fun `an old question for a text doesn't keep the times waiting`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 9")
        val t = p.task("Streaks")
        p.tasks = p.tasks.map { x -> if (x.id == t.id) x.copy(steps = x.steps.map { if (it.kind == StepKind.TYPE) it.copy(values = it.values.copy(askText = true)) else it }) else x }
        // It needs a text, so it asks instead of counting down.
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).containsExactly(Effect.AskTime(listOf(t.id)))
        p.answers(run = true)
        assertThat(p.heard).containsExactly("ITS_TIME_TEXTS(Streaks)", "ASK_TEXT(Message) [CANCEL]").inOrder()
        assertThat(p.did).contains(Effect.ComeBack)
        // Nobody types anything. An hour later the next one is on time.
        p.inUseAt("2026-12-26T09:00:03")
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Morning").id))
        p.answers(run = true).runs()
        assertThat(p.lab.got).isEmpty()
    }

    @Test
    fun `a text that the user types himself needs no question`() {
        val p = messages("Anna")
        val t = p.task("Streaks")
        p.tasks = listOf(t.copy(steps = t.steps.map { if (it.kind == StepKind.TYPE) it.copy(values = it.values.copy(askText = true), doer = Doer.USER) else it }))
        p.lab.help = Lab.Help.HELPS
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).containsExactly(Effect.CountDown(t.id))
        p.answers(run = true).runs()
        assertThat(p.lab.got.map { it.first }).containsExactly("Anna")
    }

    // ---- What is said about a missed time is true -------------------------------------------------------------------

    @Test
    fun `the phone was locked`() {
        val p = messages().locked("2026-12-26T08:00:03").inUseAt("2026-12-26T11:05:00")
        assertThat(p.heard).containsExactly("MISSED_TIME(Streaks, 8:00) [*RUN]")
        p.locked("2026-12-27T08:00:03").inUseAt("2026-12-28T07:00:00")
        assertThat(p.heard).containsExactly("MISSED_DAY(Streaks, 2026-12-27, 8:00) [*RUN]")
    }

    @Test
    fun `the app was switched off, and is on again by the time somebody looks`() {
        val p = messages().types("turn off").presses(Text.TURN_OFF)
        p.at("2026-12-26T11:30:00").also { it.on = true }.tell(Event.SwitchedOn).quiet().looksAtTheClock()
        assertThat(p.heard).containsExactly("MISSED(Streaks) [*RUN]")
    }

    @Test
    fun `the app was switched off, and the phone was started again before somebody switched it on`() {
        for (switchOff in listOf<Phone.() -> Phone>({ types("turn off").presses(Text.TURN_OFF) }, { also { it.on = false }.tell(Event.SwitchedOff) })) {
            val p = messages().switchOff().at("2026-12-26T07:00:00").restarts()
            p.at("2026-12-26T11:30:00").also { it.on = true }.tell(Event.SwitchedOn).quiet().looksAtTheClock()
            assertThat(p.heard).containsExactly("MISSED(Streaks) [*RUN]")
        }
    }

    @Test
    fun `Android had ended the app`() {
        val p = messages().at("2026-12-26T11:20:00").dies().quiet().looksAtTheClock()
        assertThat(p.heard).containsExactly("MISSED(Streaks) [*RUN]")
        // The same on a phone that was started again in the morning.
        val q = messages().at("2026-12-26T07:00:00").restarts().at("2026-12-26T11:20:00").dies().quiet().looksAtTheClock()
        assertThat(q.heard).containsExactly("MISSED(Streaks) [*RUN]")
        // The next day has nothing to do with that.
        q.locked("2026-12-27T08:00:03").inUseAt("2026-12-27T11:05:00")
        assertThat(q.heard).containsExactly("MISSED_TIME(Streaks, 8:00) [*RUN]")
    }

    @Test
    fun `a week in a drawer is one line and not seven`() {
        val p = messages("Anna").withTask("Morning").types("morning every day at 9").opens().quiet()
        for (day in 26..31) p.locked("2026-12-${day}T23:00:00")
        p.quiet()
        assertThat(p.chat.messages.takeLast(2).map { it.line })
            .containsExactly("MISSED_TIME(Streaks, 8:00) [*RUN]", "MISSED_TIME(Morning, 9:00) [*RUN]").inOrder()
        assertThat(p.chat.messages.count { it.line.startsWith("MISSED") }).isEqualTo(2)
        // What somebody has read stays.
        p.at("2026-12-31T23:10:00").opens()
        for (t in p.tasks) p.tell(Event.OpenedChat(t.id))
        p.locked("2027-01-01T23:00:00")
        assertThat(p.chat.messages.count { it.line.startsWith("MISSED") }).isEqualTo(4)
    }

    @Test
    fun `whoever turned everything off isn't told every day what didn't run`() {
        val p = messages().types("turn everything off").presses(Text.TURN_OFF).inUseAt("2026-12-26T12:00:00")
        assertThat(p.heard).isEmpty()
        assertThat(p.plan.handled).isEqualTo("2026-12-26")
        // When the phone did it, nobody knows. So it is said.
        val q = messages().also { it.on = false }.tell(Event.SwitchedOff).inUseAt("2026-12-26T12:00:00")
        assertThat(q.heard).containsExactly("MISSED(Streaks) [*RUN]")
    }

    @Test
    fun `the phone itself was off`() {
        val p = messages().at("2026-12-26T11:20:00").restarts().quiet().looksAtTheClock()
        assertThat(p.heard).containsExactly("MISSED_TIME(Streaks, 8:00) [*RUN]")
        // For days, and this time somebody looks at the clock before the service is there.
        p.breaksOff().at("2026-12-29T07:00:00").starts().quiet().looksAtTheClock().comesBack()
        assertThat(p.heard).containsExactly("MISSED_DAY(Streaks, 2026-12-28, 8:00) [*RUN]")
    }

    @Test
    fun `the phone was started again, but nobody has unlocked it`() {
        // Before that no app begins to work.
        val p = messages().breaksOff().at("2026-12-26T07:30:00").starts().at("2026-12-26T11:20:00").comesBack().quiet().looksAtTheClock()
        assertThat(p.heard).containsExactly("MISSED_TIME(Streaks, 8:00) [*RUN]")
        // It was started long before that, or after it.
        for (time in listOf("07:00:00", "09:00:00")) {
            val q = messages().locked("2026-12-26T08:00:03").at("2026-12-26T$time").restarts().inUseAt("2026-12-26T11:05:00")
            assertWithMessage(time).that(q.heard).containsExactly("MISSED_TIME(Streaks, 8:00) [*RUN]")
        }
    }

    @Test
    fun `the clock was ahead when the app came back`() {
        val p = messages().turns(Duration.ofDays(3)).dies().turns(Duration.ofDays(-3)).inUseAt("2026-12-26T11:05:00")
        // Since when it is there nobody knows any more.
        assertThat(p.heard).containsExactly("MISSED(Streaks) [*RUN]")
        p.locked("2026-12-27T08:00:03").inUseAt("2026-12-27T11:05:00")
        assertThat(p.heard).containsExactly("MISSED_TIME(Streaks, 8:00) [*RUN]")
    }

    @Test
    fun `somebody was asked and didn't answer`() {
        val p = messages().locked("2026-12-26T08:00:03").inUseAt("2026-12-26T09:00:00")
        p.todo.clear()
        p.inUseAt("2026-12-26T11:05:00")
        assertThat(p.heard).containsExactly("MISSED(Streaks) [*RUN]")
        p.presses(Text.RUN).runs()
        assertThat(p.lab.got).hasSize(3)
    }

    // ---- What stands in the way -------------------------------------------------------------------------------------

    @Test
    fun `without tokens nobody is asked first`() {
        val p = messages().at("2026-12-26T07:59:00")
        p.tokens = Tokens.spend(TokenState(), p.moment, 100)
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.heard).containsExactly("= Streaks", "OUT(100, at)").inOrder()
        assertThat(p.todo).isEmpty()
        // And it is said once.
        p.inUseAt("2026-12-26T08:01:03")
        assertThat(p.heard).isEmpty()
    }

    @Test
    fun `a task from a file asks, even if it is on time`() {
        val p = messages()
        p.tasks = p.tasks.map { it.copy(careful = true) }
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).containsExactly(Effect.AskTime(listOf(p.task("Streaks").id)))
        p.answers(run = true)
        assertThat(p.todo).isEmpty()
        assertThat(p.heard.last()).isEqualTo("FROM_FILE [*RUN] [LATER]")
    }

    @Test
    fun `a time whose task is gone goes away, too`() {
        val p = messages()
        p.tasks = emptyList()
        p.inUseAt("2026-12-26T08:00:03")
        assertThat(p.todo).isEmpty()
        assertThat(p.plans).isEmpty()
        assertThat(p.heard).isEmpty()
    }

    // ---- Setting it -------------------------------------------------------------------------------------------------

    @Test
    fun `one question at a time, by pressing`() {
        val p = Phone().ready().withTask("Morning").tell(Event.Did(Act.AskWhen("t1")))
        assertThat(p.heard).containsExactly("WHEN [ONCE] [EVERY_DAY] [PICK_DAYS]")
        p.quiet().presses(Text.PICK_DAYS)
        assertThat(p.heard).containsExactly("WHICH_DAYS", "days 12345 [OK] [CANCEL]").inOrder()
        val days = p.chat.messages.last().id
        for (d in listOf(1, 2, 3, 6)) p.tell(Event.PressedDay(days, d))
        p.quiet().presses(Text.OK).types("7 30")
        assertThat(p.heard).containsExactly("WHAT_TIME [CANCEL]", "> 7 30", "TIME_SET_DAYS(Morning, 456, 7:30) [OTHER_DAYS]").inOrder()
        assertThat(p.plan).isEqualTo(TimePlan("t1", Repeat.DAYS, 450, setOf(4, 5, 6), from = p.now.toInstant().toEpochMilli()))

        // "Other days" begins with these, and all seven are every day.
        p.quiet().presses(Text.OTHER_DAYS)
        assertThat(p.heard.last()).isEqualTo("days 456 [OK] [CANCEL]")
        for (d in listOf(1, 2, 3, 7)) p.tell(Event.PressedDay(p.chat.messages.last().id, d))
        p.quiet().presses(Text.OK)
        assertThat(p.heard).containsExactly("TIME_SET_DAILY(Morning, 7:30)")
        // No day at all isn't a time.
        p.types("when").presses(Text.PICK_DAYS)
        for (d in 1..5) p.tell(Event.PressedDay(p.chat.messages.last().id, d))
        p.quiet().presses(Text.OK)
        assertThat(p.heard).containsExactly("WHICH_DAYS", "days 12345 [OK] [CANCEL]").inOrder()
    }

    @Test
    fun `work days are those of the country`() {
        val p = Phone().ready().withTask("Morning").also { it.workDays = setOf(7, 1, 2, 3, 4) }.types("morning on work days at 7")
        assertThat(p.heard.last()).isEqualTo("TIME_SET_DAYS(Morning, 12347, 7:00) [OTHER_DAYS]")
    }

    @Test
    fun `eight o'clock on a phone with a 12-hour clock`() {
        val p = Phone().ready().withTask("Morning").also { it.hours24 = false }
        p.types("morning every day at 8").quiet().presses(Text.EVENING)
        assertThat(p.heard).containsExactly("TIME_SET_DAILY(Morning, 20:00)")
        // In Russian nobody says it like that, and "8 am" says it already.
        assertThat(p.quiet().types("morning каждый день в 8").heard.last()).isEqualTo("TIME_SET_DAILY(Morning, 8:00)")
        assertThat(p.quiet().types("morning every day at 8 am").heard.last()).isEqualTo("TIME_SET_DAILY(Morning, 8:00)")
        // It is ten in the morning, so "today at 8" can only be the evening.
        assertThat(p.quiet().types("morning today at 8").heard.last()).isEqualTo("TIME_SET_ONCE(Morning, 2026-12-25, 20:00)")
    }

    @Test
    fun `a time that is over`() {
        val p = Phone().ready().withTask("Morning").types("morning today at 9")
        assertThat(p.heard.last()).isEqualTo("TIME_OVER [TOMORROW] [CANCEL]")
        p.quiet().presses(Text.TOMORROW)
        assertThat(p.heard).containsExactly("TIME_SET_ONCE(Morning, 2026-12-26, 9:00)")
        // "Once at 9" is the next time the clock shows it.
        assertThat(p.quiet().types("morning once at 9:00").heard.last()).isEqualTo("TIME_SET_ONCE(Morning, 2026-12-26, 9:00)")
        assertThat(p.quiet().types("morning once at 11:00").heard.last()).isEqualTo("TIME_SET_ONCE(Morning, 2026-12-25, 11:00)")
        assertThat(p.quiet().types("morning in 20 minutes").heard.last()).isEqualTo("TIME_SET_ONCE(Morning, 2026-12-25, 10:20)")
    }

    @Test
    fun `one weekday can be the next one or every one`() {
        val p = Phone().ready().withTask("Morning").types("morning friday 9:00")
        assertThat(p.heard.last()).isEqualTo("ONCE_OR_WEEKLY(5) [ONCE] [EVERY_WEEK]")
        // It is Friday, ten past nine is over.
        p.quiet().presses(Text.ONCE)
        assertThat(p.heard).containsExactly("TIME_SET_ONCE(Morning, 2027-01-01, 9:00)")
        p.types("morning friday 9:00").quiet().presses(Text.EVERY_WEEK)
        assertThat(p.heard).containsExactly("TIME_SET_DAYS(Morning, 5, 9:00) [OTHER_DAYS]")
    }

    @Test
    fun `taking it away, in the chat and on the page`() {
        val p = Phone().ready().withTask("Morning").types("morning every day at 8").quiet().types("morning no time")
        assertThat(p.heard).containsExactly("> morning no time", "TIME_REMOVED(Morning)").inOrder()
        assertThat(p.plans).isEmpty()
        assertThat(p.quiet().types("morning no time").heard.last()).isEqualTo("NO_TIME(Morning)")

        p.types("morning every day at 8").quiet().types("when")
        assertThat(p.heard.last()).isEqualTo("WHEN [ONCE] [EVERY_DAY] [PICK_DAYS] [REMOVE_TIME]")
        p.quiet().presses(Text.REMOVE_TIME)
        assertThat(p.heard).containsExactly("TIME_REMOVED(Morning)")
        // The page shows it anyway.
        p.types("morning every day at 8").quiet().tell(Event.Did(Act.RemoveTime("t1")))
        assertThat(p.heard).isEmpty()
        assertThat(p.did).containsExactly(Effect.RemoveTime("t1"))
    }

    @Test
    fun `the permission for notifications is asked for once, with the first time`() {
        val p = Phone().ready().withTask("Morning").types("morning every day at 8")
        assertThat(p.did).contains(Effect.AskNotifications)
        p.quiet().types("morning every day at 9")
        assertThat(p.did).doesNotContain(Effect.AskNotifications)
        val q = Phone().also { it.mayNotify = true }.ready().withTask("Morning").types("morning every day at 8")
        assertThat(q.did).doesNotContain(Effect.AskNotifications)
    }

    @Test
    fun `a time can be set while the app is off, but it says so`() {
        val p = Phone().ready().withTask("Morning").types("turn off").presses(Text.TURN_OFF).quiet().types("morning every day at 8")
        assertThat(p.heard).containsExactly("> morning every day at 8", "TIME_SET_DAILY(Morning, 8:00)", "NEEDS_SWITCH [TURN_ON]").inOrder()
    }

    @Test
    fun `what is planned, in the order of the day`() {
        val p = Phone().ready()
        assertThat(p.types("what is planned").heard.last()).isEqualTo("NOTHING_PLANNED")
        for (n in listOf("Morning", "Work", "Yoga")) p.withTask(n)
        p.types("morning every day at 21:00").types("work every day at 11:30").types("yoga monday every week at 7:00")
        assertWithMessage(p.log.takeLast(12).joinToString("\n")).that(p.plans).hasSize(3)
        assertThat(p.quiet().types("today").heard).containsExactly("> today", "PLANNED_FOR(2026-12-25)", "= Work | Morning").inOrder()
        assertThat(p.quiet().types("что запланировано").heard.drop(1)).containsExactly("PLANNED", "= Work | Morning | Yoga").inOrder()
        assertThat(p.quiet().types("tomorrow").heard.drop(1)).containsExactly("PLANNED_FOR(2026-12-26)", "= Work | Morning").inOrder()
        p.types("work no time").types("morning no time")
        assertThat(p.quiet().types("today").heard.last()).isEqualTo("NOTHING_FOR(2026-12-25)")
    }

    @Test
    fun `times from a file are there, but nothing starts by itself`() {
        val from = Phone().ready().withTask("Morning").types("morning mon wed 7:30").withTask("Work").types("work in 5 minutes")
        val p = Phone().ready().tell(Event.Loaded(from.tasks, from.plans))
        assertThat(p.heard).containsExactly("LOADED(2)", "= Morning | Work", "TIMES_OFF").inOrder()
        assertThat(p.plans.map { it.on }).containsExactly(false, false)
        p.inUseAt("2026-12-28T07:30:05")
        assertThat(p.todo).isEmpty()

        p.quiet().types("when morning")
        assertThat(p.heard.last()).isEqualTo("WHEN [NOTE_DAYS(13, 7:30)] [ONCE] [EVERY_DAY] [PICK_DAYS]")
        p.quiet().presses(Text.NOTE_DAYS)
        assertThat(p.heard).containsExactly("TIME_SET_DAYS(Morning, 13, 7:30) [OTHER_DAYS]")
        p.inUseAt("2026-12-30T07:30:05")
        assertThat(p.todo).containsExactly(Effect.AskTime(listOf(p.task("Morning").id)))
        // A day in the past isn't worth offering.
        p.todo.clear()
        assertThat(p.quiet().types("when work").heard.last()).isEqualTo("WHEN [ONCE] [EVERY_DAY] [PICK_DAYS]")
    }

    @Test
    fun `whoever takes the time away or changes it during the countdown has stopped it`() {
        fun counting() = messages("Anna").inUseAt("2026-12-26T08:00:03").also { assertThat(it.todo.single()).isInstanceOf(Effect.CountDown::class.java) }
        for (line in listOf("streaks no time", "streaks every day at 21:00", "streaks tomorrow at 9", "delete streaks", "turn everything off")) {
            val p = counting().types(line)
            if (p.chat.messages.last().asks) p.types("yes")
            p.countsDown()
            assertWithMessage("$line: ${p.heard}").that(p.did.filter { it is Effect.Run }).isEmpty()
            assertThat(p.lab.got).isEmpty()
        }
        // On the page of the task, too.
        val q = counting()
        assertThat(q.tell(Event.Did(Act.RemoveTime(q.tasks.single().id))).countsDown().todo).isEmpty()
        // Nobody did anything, so it runs. And it has counted only once.
        val r = counting().countsDown().runs()
        assertThat(r.lab.got).containsExactly("Anna" to "hi")
        assertThat(r.plan.handled).isEqualTo("2026-12-26")
        assertThat(r.countsDown().todo).isEmpty()
        // Whoever presses "Now" means it, whatever he said before.
        assertThat(counting().types("streaks every day at 21:00").answers(run = true).runs().lab.got).hasSize(1)
    }

    @Test
    fun `a time that is set a few minutes after a run comes`() {
        for (tells in listOf(true, false)) {
            val p = messages("Anna").types("streaks no time").at("2026-12-25T18:00:00").pressesTask("Streaks").runs()
            p.tellsRuns = tells
            p.at("2026-12-25T18:10:00").types("streaks in 30 minutes")
            assertThat(p.plan.date).isEqualTo("2026-12-25")
            assertThat(p.inUseAt("2026-12-25T18:40:03").countsDown().runs().lab.got).hasSize(2)

            val q = Phone().ready().withTask("Morning").at("2026-12-25T18:00:00").also { it.lab.online = false }.pressesTask("Morning").runs()
            q.tellsRuns = tells
            q.at("2026-12-25T18:10:00").types("morning in 30 minutes")
            assertThat(q.inUseAt("2026-12-25T18:40:03").todo).hasSize(1)
        }
    }

    @Test
    fun `a single time that went by while the phone was off for days is said and gone`() {
        val p = messages("Anna").types("streaks tomorrow at 9").at("2026-12-29T07:00:00").restarts().quiet().looksAtTheClock()
        assertThat(p.heard).containsExactly("MISSED_DAY(Streaks, 2026-12-26, 9:00) [*RUN]")
        assertThat(p.plan.on).isFalse()
        assertThat(p.quiet().looksAtTheClock().heard).isEmpty()
    }

    @Test
    fun `the 29th of February comes in the next year that has one`() {
        for (day in listOf("29 february", "february 29", "29 февраля", "29.02")) {
            val p = messages("Anna").types("streaks $day at 8:00")
            assertWithMessage(day).that(p.plan.date).isEqualTo("2028-02-29")
            assertThat(p.quiet().types("what is planned?").heard.drop(1)).containsExactly("PLANNED", "= Streaks").inOrder()
        }
        assertThat(messages("Anna").types("streaks 30 february at 8:00").plan.repeat).isEqualTo(Repeat.DAILY)
    }

    @Test
    fun `no time for a task whose name looks like a command`() {
        for (line in listOf("no time for Taxi: go online", "без времени для taxi: go online", "taxi: go online без времени")) {
            val p = Phone().ready().types("new").shows {
                open("Taxi")
                tap("Go online")
            }
            p.presses(Text.OK).presses(Text.LATER).types("every day at 8")
            assertThat(p.plan.on).isTrue()
            assertThat(p.types(line).heard.last()).isEqualTo("TIME_REMOVED(Taxi: go online)")
            assertThat(p.plans).isEmpty()
        }
    }
}
