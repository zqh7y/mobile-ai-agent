package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.StartProblem
import org.junit.Test

/** What happens in one chat must not do harm in another one. */
class ChatsAcceptanceTest {
    private fun Phone.goes(chat: String) = tell(Event.OpenedChat(chat))
    private val Phone.started: List<String> get() = todo.filterIsInstance<Effect.Run>().map { it.request.task.name }

    @Test
    fun `a run by the clock in another chat doesn't change what run it means`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").withTask("Work")
        p.types("streaks every day at 12").types("steps of work").goes(GENERAL)
        p.later(minutes = 121).looksAtTheClock().answers(true).runs()
        assertThat(p.lab.got.map { it.first }).containsExactly("Anna", "Ben")
        assertThat(p.chat.memory.open).isEqualTo(GENERAL)
        val seen = p.lines(GENERAL)
        assertWithMessage("'run it' in the general chat, where this stands: $seen").that(p.types("run it").started).doesNotContain("Streaks")
    }

    @Test
    fun `a number means a line of the list in the open chat`() {
        val p = Phone().ready().withTask("Morning").withTask("Work").types("morning every day at 20:00").types("work every day at 15:00")
        p.goes(GENERAL).types("tasks").tell(Event.NewChat).types("what is planned")
        val lists = p.chat.messages.filter { it.body is Body.Stripes }.map { m -> m.chat to (m.body as Body.Stripes).tasks.map { it.name } }
        assertThat(lists.map { it.second }).containsAtLeast(listOf("Morning", "Work"), listOf("Work", "Morning")).inOrder()
        p.goes(GENERAL)
        assertWithMessage("$lists, 'run 1' in the general chat").that(p.types("run 1").started).containsExactly("Morning")
    }

    @Test
    fun `deleting a task that is called like an app takes nothing out of the chats of others`() {
        val p = Phone().ready().withTask("Taxi").withTask("Work").pressesTask("Work").runs(problem = StartProblem.NOT_INSTALLED)
        val work = p.task("Work").id
        val before = p.lines(work)
        assertThat(before.last()).startsWith("NOT_INSTALLED(Taxi)")
        p.tell(Event.DeletedChat(p.task("Taxi").id)).tell(Event.DeletedForGood)
        assertThat(p.lines(work)).isEqualTo(before)
    }

    @Test
    fun `an older name of a deleted task can't be read any more either`() {
        val p = Phone().ready().withTask("Secret").goes(GENERAL).types("help")
        assertThat(p.lines(GENERAL).joinToString()).contains("Secret")
        val id = p.task("Secret").id
        p.tell(Event.RenamedChat(id, "Other")).tell(Event.DeletedChat(id)).tell(Event.DeletedForGood)
        assertThat(p.lines(GENERAL).joinToString()).doesNotContain("Secret")
    }
}
