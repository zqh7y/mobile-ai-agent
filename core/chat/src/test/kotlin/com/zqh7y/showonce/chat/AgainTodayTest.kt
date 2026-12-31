package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.run.RunNote
import com.zqh7y.showonce.brain.run.RunResult
import org.junit.Test

/** Everybody got it, and he starts the same task once more. Or the app says that something never went out. */
class AgainTodayTest {
    private val question = "DONE_TODAY(Streaks) [CANCEL] [*DO_AGAIN]"

    private fun done() = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").pressesTask("Streaks").runs().quiet()

    @Test
    fun `once more on the same day only if he says so`() {
        val p = done().later(minutes = 10).pressesTask("Streaks")
        assertThat(p.heard).contains(question)
        assertThat(p.todo).isEmpty()
        p.presses(Text.CANCEL)
        assertThat(p.todo).isEmpty()
        assertThat(p.lab.got).hasSize(2)
        p.pressesTask("Streaks").presses(Text.DO_AGAIN).runs()
        assertThat(p.lab.got).hasSize(4)
        // He has said it once today.
        assertThat(p.quiet().pressesTask("Streaks").todo).isNotEmpty()
    }

    @Test
    fun `yes and no can be typed`() {
        assertThat(done().pressesTask("Streaks").types("no").todo).isEmpty()
        assertThat(done().pressesTask("Streaks").types("yes").todo).isNotEmpty()
        assertThat(done().pressesTask("Streaks").types("да").todo).isNotEmpty()
    }

    @Test
    fun `he types again, so he knows that it was done`() {
        assertThat(done().types("again").todo).isNotEmpty()
    }

    @Test
    fun `tomorrow nobody is asked`() {
        val p = done().later(days = 1).pressesTask("Streaks")
        assertThat(p.heard).isEmpty()
        assertThat(p.todo).isNotEmpty()
    }

    @Test
    fun `what reaches nobody can be done as often as he likes`() {
        val p = Phone().ready().withTask("Morning").pressesTask("Morning").runs()
        p.presses(Text.YES).quiet().pressesTask("Morning")
        assertThat(p.heard.none { "DONE_TODAY" in it }).isTrue()
        assertThat(p.todo).isNotEmpty()
    }

    @Test
    fun `who didn't get it is named`() {
        val p = done().later(days = 1).pressesTask("Streaks").quiet()
        val notes = listOf(RunNote.NotSent("Anna"), RunNote.Waiting("Anna"), RunNote.Waiting("Ben"), RunNote.HasIt("Dan"), RunNote.Waiting("Eli", isUnsure = true))
        p.runs(turn = { RunResult.Done(it.steps, notes, 9_000, it.sent) })
        assertThat(p.heard).containsExactly("= Streaks", "FINISHED(9)", "HAS_IT(Dan)", "NOT_SENT(Anna)", "NOT_SENT_YET(Ben)", "MAYBE_NOT_SENT(Eli)").inOrder()
        assertThat(p.did).contains(Effect.ComeBack)
    }
}
