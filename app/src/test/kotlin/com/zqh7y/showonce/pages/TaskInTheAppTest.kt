package com.zqh7y.showonce.pages

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.R
import com.zqh7y.showonce.WholeAppTest
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import org.junit.Test

/** From the list of all tasks to a task, and what its words change in the finished app. */
class TaskInTheAppTest : WholeAppTest() {
    private val evening = morning.copy(id = "t2", name = "Evening")

    private fun task() {
        lives(morning, evening)
        opens()
        graph.places.open(Page.TASKS)
        finger.waitsFor("Evening")
        finger.press(say(R.string.more), under = "Evening")
        finger.waitsFor("Press “New”")
        assertThat(finger.sees("Morning")).isFalse()
    }

    @Test
    fun `a task is renamed from its page`() {
        task()
        finger.press(say(R.string.rename))
        finger.waitsFor(say(R.string.new_name))
        finger.write(say(R.string.input_hint), "Night")
        finger.press(say(R.string.page_send))
        finger.until("the new name") { graph.store.tasks.value.map { it.name } == listOf("Morning", "Night") }
    }

    @Test
    fun `nothing is deleted before the question was answered, and then only this one`() {
        task()
        finger.press(say(R.string.delete))
        finger.waitsFor(say(R.string.delete_q, "Evening"))
        assertThat(graph.store.tasks.value).hasSize(2)
        finger.press(say(R.string.delete), under = say(R.string.delete_q, "Evening"))
        finger.waitsFor(say(R.string.deleted, "Evening"))
        finger.until("only Morning") { graph.store.tasks.value.map { it.name } == listOf("Morning") }
    }

    @Test
    fun `a step goes away after the question`() {
        task()
        finger.press("Press “New”")
        finger.press(say(R.string.remove))
        finger.until("the question") { finger.texts.any { "Press “New”" in it && "?" in it } }
        assertThat(graph.store.task("t2")?.steps).hasSize(3)
        finger.press(say(R.string.remove))
        finger.until("a task with two steps") { graph.store.task("t2")?.steps?.map { it.id } == listOf("s1", "s3") }
        assertThat(graph.store.task("t1")?.steps).hasSize(3)
    }

    @Test
    fun `when asks for a time`() {
        task()
        finger.press(say(R.string.when_word))
        finger.waitsFor(say(R.string.when_q))
    }

    @Test
    fun `the page of a task that is gone closes by itself`() {
        task()
        graph.talk.then { graph.store.change { forget("t2") } }
        finger.until("the list") { graph.places.now.page == Page.TASKS }
        finger.waitsFor("Morning")
        assertThat(finger.sees("Evening")).isFalse()
    }

    @Test
    fun `the last five runs of this task stand on its page, the newest first`() {
        val now = graph.clock.wall()
        fun ran(id: String, seconds: Int) = RunRecord(id, now - seconds * MINUTE, now - seconds * MINUTE + seconds * 1_000L, RunEnd.DONE, 3, 3)
        lives(morning, evening)
        inFile { graph.store.change { (11..17).forEach { add(ran("t2", it)) } } }
        inFile { graph.store.change { add(ran("t1", 5)) } }
        task()
        finger.waitsFor(say(R.string.task_last_runs))
        val seconds = finger.readAll().mapNotNull { Regex("""done, (\d+) seconds""").find(it)?.groupValues?.get(1)?.toInt() }
        assertThat(seconds).containsExactly(11, 12, 13, 14, 15).inOrder()
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
