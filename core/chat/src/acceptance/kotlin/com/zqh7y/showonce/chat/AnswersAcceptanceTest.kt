package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.model.Doer
import org.junit.Test

/** An answer belongs to the question that stands there, and to nothing else. */
class AnswersAcceptanceTest {
    private fun friends() = Phone(Lab(listOf("Anna", "Ben", "Dana"))).ready()

    private fun Phone.showsAMessage() = types("new").shows {
        open("Chat")
        for (n in listOf("Anna", "Ben")) {
            tap(n)
            send("hi")
            back()
        }
    }

    private val Phone.last: Message get() = chat.messages.last { it.who == Who.APP }
    private val Phone.starts: List<Effect> get() = todo.filter { it is Effect.Run }

    // ---- No ---------------------------------------------------------------------------------------------------------

    @Test
    fun `whoever says no to everything has sent nothing`() {
        for (no in listOf("no", "нет", "later", "позже")) {
            val p = friends().showsAMessage()
            p.lab.got.clear()
            var times = 0
            while (p.last.asks && times++ < 8) {
                p.later(seconds = 5).types(no)
                if (p.starts.isNotEmpty()) p.runs()
            }
            assertWithMessage("'$no' to every question\n${p.log.joinToString("\n")}\nwent out").that(p.lab.got).isEmpty()
        }
    }

    @Test
    fun `no is an answer, whatever a task is called`() {
        for (no in listOf("no", "нет", "later")) {
            val p = Phone().ready().withTask(no).types("new").shows {
                open("Clock")
                tap("Early alarm")
            }
            p.presses(Text.SWITCH_ON).presses(Text.OK)
            assertThat(p.last.text).isEqualTo(Text.TRY_FREE)
            assertWithMessage("'$no' to 'Try it now?' started").that(p.types(no).starts).isEmpty()
        }
    }

    @Test
    fun `no to a question about a step isn't the end of the talk`() {
        for (no in listOf("no", "нет", "later")) {
            val p = Phone().ready().types("new").shows {
                open("Clock")
                tap("Early alarm")
            }
            assertThat(p.last.text).isEqualTo(Text.Q_SWITCH_ON)
            // The safest answer, then the name. An "OK" with nothing under it leaves the task half done.
            assertWithMessage("after '$no' there is something to answer: ${p.types(no).last.line}").that(p.last.asks).isTrue()
        }
    }

    // ---- Yes and OK -------------------------------------------------------------------------------------------------

    @Test
    fun `OK behind something that was only said sends nothing`() {
        for (ok in listOf("ok", "good", "ок", "хорошо")) {
            val p = friends().withMessages("Streaks", "Anna", "Ben", "Dana").pressesTask("Streaks").runs { it.once && it.person == "Ben" }
            assertThat(p.lab.got.map { it.first }).containsExactly("Anna")
            assertThat(p.heard).contains("STOPPED(8)")
            assertWithMessage("the user pressed Stop, read it and wrote '$ok'").that(p.types(ok).starts).isEmpty()
        }
    }

    @Test
    fun `OK to a missed time sends nothing`() {
        val p = friends().withMessages("Streaks", "Anna", "Ben").types("streaks every day at 8").later(minutes = 28 * 60).looksAtTheClock()
        assertThat(p.last.text).isEqualTo(Text.MISSED_TIME)
        assertThat(p.types("ok").starts).isEmpty()
    }

    // ---- Again ------------------------------------------------------------------------------------------------------

    @Test
    fun `again is the answer to Again`() {
        for (again in listOf("again", "ещё раз", "еще раз")) {
            val p = friends().withMessages("Streaks", "Anna", "Ben").pressesTask("Streaks").runs()
            p.later(days = 1).types("new").shows(ShowEnd.DONE) {}
            assertThat(p.last.text).isEqualTo(Text.NOTHING_SEEN)
            p.types(again)
            assertWithMessage("'$again' to 'I didn't see any steps. Again?' ran a task").that(p.starts).isEmpty()
            assertWithMessage("'$again' watches once more").that(p.todo.singleOrNull()).isInstanceOf(Effect.Show::class.java)
        }
    }

    // ---- Which task is meant ----------------------------------------------------------------------------------------

    /**
     * There was only one chat when this was written first, so "run it" meant whatever was said last. Now every task has its
     * own chat. "Morning was planned for 8:00" stands in the chat of Morning, and whoever has Work open doesn't see it. If
     * "run it" started Morning there, something would run that isn't on the screen. So it means the task of the open chat,
     * and Morning only in its own one. For the general chat see [ChatsAcceptanceTest].
     */
    @Test
    fun `run it means the task of the open chat, also when another one was missed`() {
        for (run in listOf("run it", "run", "запусти")) {
            for ((open, starts) in listOf("Work" to "Work", "Morning" to "Morning")) {
                val p = Phone().ready().withTask("Morning").withTask("Work").types("morning every day at 8").later(minutes = 28 * 60)
                p.types("steps of work").looksAtTheClock()
                val (morning, work) = listOf("Morning", "Work").map { p.task(it).id }
                assertThat(p.lines(morning).last()).isEqualTo("MISSED_TIME(Morning, 8:00) [*RUN]")
                assertWithMessage("nothing about Morning in the chat of Work").that(p.lines(work).filter { "MISSED" in it }).isEmpty()
                assertWithMessage("the chat of Work stays open").that(p.chat.memory.open).isEqualTo(work)
                if (open != "Work") p.tell(Event.OpenedChat(morning))
                val started = p.types(run).starts.map { (it as Effect.Run).request.task.name }
                assertWithMessage("'$run' in the chat of $open").that(started).containsExactly(starts)
            }
        }
    }

    // ---- Old questions ----------------------------------------------------------------------------------------------

    @Test
    fun `OK under an older name still leads to the first try`() {
        val p = Phone().ready().types("new").shows {
            open("Taxi")
            tap("Go online")
        }
        val name = p.last
        assertThat(name.text).isEqualTo(Text.NAME_IT)
        p.types("new").shows {
            open("Clock")
            tap("Early alarm")
        }
        p.quiet().tell(Event.Chose(name.id, 0))
        assertWithMessage("something is said").that(p.heard).isNotEmpty()
    }

    @Test
    fun `only the newest question can delete`() {
        val p = Phone().ready().withTask("Morning").withTask("Work").types("delete morning").types("delete work").types("yes")
        assertThat(p.tasks.map { it.name }).containsExactly("Morning")
        p.types("yes")
        assertThat(p.tasks.map { it.name }).containsExactly("Morning")
    }

    @Test
    fun `the black dot isn't one of the ideas`() {
        val p = Phone().ready()
        val first = p.last
        assertThat(first.text).isEqualTo(Text.ON_FIRST)
        p.tell(Event.Did(Act.Show))
        val m = p.chat.messages.first { it.id == first.id }
        val marked = m.chosen?.let { m.choices[it].word.text }
        assertWithMessage("marked as chosen").that(marked).isAnyOf(null, Text.SHOW_NEW)
    }

    // ---- What was cut off -------------------------------------------------------------------------------------------

    @Test
    fun `a deleting button stays with the user until he says something else, also when the show was cut off`() {
        val p = Phone().ready().types("new").shows(ShowEnd.CALL) {
            open("Mail")
            tap("Old bill")
            tap("Delete")
        }
        val name = p.tasks.single().name
        // Nobody answered "We were interrupted". Later he presses the task.
        p.later(minutes = 40).opens().quiet().pressesTask(name)
        if (p.find(Text.RUN) != null) p.presses(Text.RUN)
        val asked = p.heard.any { it.startsWith("Q_DELETE") }
        val presses = p.starts.any { e -> (e as Effect.Run).request.task.steps.any { it.once && it.doer == Doer.APP } }
        assertWithMessage("Delete is pressed by the app, and nobody was asked").that(presses && !asked).isFalse()
    }
}
