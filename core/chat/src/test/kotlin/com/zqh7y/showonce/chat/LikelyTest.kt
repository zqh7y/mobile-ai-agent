package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import org.junit.Test
import java.time.ZonedDateTime

/** "What should I do?" with the four tasks somebody probably wants now. */
class LikelyTest {
    private fun at(time: String) = ZonedDateTime.parse("$time+02:00[Europe/Kyiv]")

    private fun task(id: String, created: String = "2026-11-01T12:00:00", state: TaskState = TaskState.WORKS) =
        Task(id, id, emptyList(), state = state, created = at(created).toInstant().toEpochMilli())

    private fun ran(id: String, time: String) = at(time).toInstant().toEpochMilli().let { RunRecord(id, it, it + 1, RunEnd.DONE, 1, 1) }

    private fun every(id: String, days: IntRange, time: String) = days.map { ran(id, "2026-12-%02dT%s".format(it, time)) }

    private val tasks = listOf(task("morning"), task("evening"), task("night"), task("never"))
    private val runs = every("morning", 14..24, "08:00:00") + every("evening", 14..24, "19:00:00") + every("night", 14..24, "23:30:00")

    private fun first(time: String) = Likely.now(tasks, runs, at(time)).first().id

    @Test
    fun `what usually comes at this time`() {
        for ((time, id) in listOf("07:15" to "morning", "08:30" to "morning", "18:00" to "evening", "20:10" to "evening", "23:00" to "night", "00:20" to "night")) {
            assertWithMessage(time).that(first("2026-12-25T$time:00")).isEqualTo(id)
        }
    }

    @Test
    fun `what was just made or used comes before what nobody uses`() {
        val all = tasks + task("new", created = "2026-12-25T11:00:00")
        assertThat(Likely.now(all, runs, at("2026-12-25T12:00:00")).map { it.id }.first()).isEqualTo("new")
        assertThat(Likely.now(tasks, runs, at("2026-12-25T12:00:00")).last().id).isEqualTo("never")
        // A habit of last month is weaker than one of this week.
        val old = (1..10).map { ran("evening", "2026-11-%02dT08:00:00".format(it)) } + every("night", 21..24, "08:00:00")
        assertThat(Likely.now(tasks, old, at("2026-12-25T08:00:00")).first().id).isEqualTo("night")
    }

    @Test
    fun `the day of the week counts`() {
        val sport = listOf("2026-12-04", "2026-12-11", "2026-12-18").map { ran("evening", "${it}T18:00:00") }
        val shop = listOf("2026-12-05", "2026-12-12", "2026-12-19").map { ran("night", "${it}T18:00:00") }
        assertThat(Likely.now(tasks, sport + shop, at("2026-12-25T18:00:00")).first().id).isEqualTo("evening")
        assertThat(Likely.now(tasks, sport + shop, at("2026-12-26T18:00:00")).first().id).isEqualTo("night")
    }

    @Test
    fun `four at most, half tasks last, and always in the same order`() {
        val many = (1..9).map { task("t$it") }
        val now = at("2026-12-25T12:00:00")
        assertThat(Likely.now(many, emptyList(), now)).hasSize(4)
        assertThat(Likely.now(many, emptyList(), now)).isEqualTo(Likely.now(many.shuffled(java.util.Random(1)), emptyList(), now))
        val half = task("half", created = "2026-12-25T11:59:00", state = TaskState.DRAFT)
        assertThat(Likely.now(listOf(half) + tasks.take(3), runs, now).last().id).isEqualTo("half")
        assertThat(Likely.now(emptyList(), runs, now)).isEmpty()
    }

    @Test
    fun `a clock that was put back breaks nothing`() {
        assertThat(Likely.now(tasks, runs, at("2020-01-01T08:00:00"))).hasSize(4)
    }
}
