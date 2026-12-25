package com.zqh7y.showonce.chat

import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.tokens.Timetable
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow

/** Which tasks somebody probably wants now: those that often ran at this time of the day, and those used lately. */
object Likely {
    const val MOST = 4

    /** The most likely first. */
    fun now(tasks: List<Task>, runs: List<RunRecord>, now: ZonedDateTime, most: Int = MOST): List<Task> {
        val byTask = runs.filterNot { Timetable.isAhead(it.start, now.toInstant().toEpochMilli()) }.groupBy { it.taskId }
        return tasks.sortedWith(
            compareBy<Task> { it.state == TaskState.DRAFT }
                .thenByDescending { score(it, byTask[it.id].orEmpty(), now) }
                .thenByDescending { it.created }
                .thenBy { it.id },
        ).take(most)
    }

    private fun score(t: Task, runs: List<RunRecord>, now: ZonedDateTime): Double {
        val millis = now.toInstant().toEpochMilli()
        fun days(at: Long) = (millis - at).coerceAtLeast(0) / DAY
        val habit = runs.sumOf { r ->
            val then = Instant.ofEpochMilli(r.start).atZone(now.zone)
            val apart = abs(then.toLocalTime().toSecondOfDay() - now.toLocalTime().toSecondOfDay()) / 3600.0
            val hours = min(apart, 24 - apart)
            val day = if (then.dayOfWeek == now.dayOfWeek) SAME_DAY else 1.0
            0.5.pow(days(r.start) / HALF_LIFE) * exp(-(hours / NEAR).pow(2)) * day
        }
        val last = maxOf(runs.maxOfOrNull { it.start } ?: 0, t.created.takeUnless { Timetable.isAhead(it, millis) } ?: 0)
        return habit + 0.5.pow(days(last) / FRESH)
    }

    private const val DAY = 24 * 60 * 60 * 1000.0

    /** In days: a run two weeks ago counts half as much as one today. */
    private const val HALF_LIFE = 14.0

    /** In hours: this far from now it still counts for a third. */
    private const val NEAR = 2.0

    /** In days. */
    private const val FRESH = 3.0
    private const val SAME_DAY = 1.5
}
