package com.zqh7y.showonce.tokens

import com.zqh7y.showonce.model.PhoneNow
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

@Serializable
enum class Repeat { ONCE, DAILY, DAYS }

/** When a task runs by itself. A task has at most one. */
@Serializable
data class TimePlan(
    val taskId: String,
    val repeat: Repeat,
    /** Minutes after midnight, by the clock on the wall: 8:00 stays 8:00, also after a change to summer time. */
    val minute: Int,
    /** DAYS: Monday is 1, Sunday is 7. */
    val days: Set<Int> = emptySet(),
    /** ONCE: the day (ISO). */
    val date: String? = null,
    val on: Boolean = true,
    /** Set, changed or switched on at this moment. Times before it were never promised. */
    val from: Long = 0,
    /** The last day (ISO) that was run, declined or missed. A day comes only once. */
    val handled: String? = null,
)

/** A planned time that has come. */
data class Due(val plan: TimePlan, val day: LocalDate, val at: ZonedDateTime)

/** What to do about the times right now. */
data class Timely(
    /** It's time and the phone is free: count down and run, one after the other. */
    val start: List<Due> = emptyList(),
    /** The time was a while ago: one question for all of them. */
    val ask: List<Due> = emptyList(),
    /** Too late. Say it once in the chat. */
    val missed: List<Due> = emptyList(),
    /** Look again then, or null when nothing is planned any more. */
    val again: ZonedDateTime? = null,
)

/** Decides when tasks run by themselves. Pure: the clock and the state of the phone are given. */
object Timetable {
    /** Later than this it isn't "on time" any more, and nothing starts without a question. */
    const val ON_TIME_SECONDS = 60L

    /** How long a busy phone is waited for. After that the question comes as a quiet notification. */
    const val PATIENCE_MINUTES = 30L

    /** After an unlock the question still comes this long after the planned time. */
    const val LATE_HOURS = 3L

    /** @param lastDone when this task ran the last time, however it was started. @param sends it sends, posts or calls something. */
    fun look(
        plans: List<TimePlan>,
        now: ZonedDateTime,
        phone: PhoneNow,
        lastDone: (String) -> Long? = { null },
        sends: (String) -> Boolean = { false },
    ): Timely {
        val due = plans.flatMap { p -> open(p, now) }.filterNot { d -> wasDone(d, lastDone(d.plan.taskId), sends(d.plan.taskId)) }.sortedBy { it.at }
        val (tooLate, fresh) = due.partition { ChronoUnit.SECONDS.between(it.at, now) > LATE_HOURS * 3600 }
        // After a week in a drawer the phone doesn't complain about every single day.
        val late = tooLate.groupBy { it.plan.taskId }.values.map { it.last() }.sortedBy { it.at }
        val onTime = fresh.filter { ChronoUnit.SECONDS.between(it.at, now) <= ON_TIME_SECONDS }
        val waited = fresh.filter { ChronoUnit.MINUTES.between(it.at, now) >= PATIENCE_MINUTES }
        val next = plans.mapNotNull { next(it, now) }.minOrNull()
        return when (phone) {
            PhoneNow.FREE -> Timely(onTime, fresh - onTime.toSet(), late, next)

            PhoneNow.BUSY -> {
                val patient = fresh.any { it !in waited }
                Timely(ask = waited, missed = late, again = if (patient) listOfNotNull(now.plusMinutes(1), next).min() else next)
            }

            // The unlock is the next moment to look, no alarm is needed for it.
            PhoneNow.LOCKED -> Timely(missed = late, again = next)
        }
    }

    /** The next time after [now], or null. */
    fun next(p: TimePlan, now: ZonedDateTime): ZonedDateTime? {
        if (!p.on) return null
        val today = now.toLocalDate()
        return (0L..LOOK_AHEAD).asSequence().mapNotNull { at(p, today.plusDays(it), now.zone) }.firstOrNull { it.isAfter(now) }
    }

    /** The plan after this day was run, declined or missed. */
    fun handled(p: TimePlan, day: LocalDate): TimePlan =
        p.copy(handled = maxOf(p.handled.orEmpty(), day.toString()), on = p.on && p.repeat != Repeat.ONCE)

    /** Times of the last two days that nobody took care of. Two, because 23:30 is still open at half past midnight. */
    private fun open(p: TimePlan, now: ZonedDateTime): List<Due> {
        if (!p.on) return emptyList()
        val today = now.toLocalDate()
        return listOf(today.minusDays(1), today).mapNotNull { day -> at(p, day, now.zone)?.let { Due(p, day, it) } }.filter { !it.at.isAfter(now) }
    }

    /**
     * Somebody who already ran the task himself doesn't want it a second time. Whatever sends something counts for the
     * whole day, everything else for as long before the time as a question would still come after it.
     */
    private fun wasDone(d: Due, lastDone: Long?, sends: Boolean): Boolean {
        val last = lastDone?.let { Instant.ofEpochMilli(it).atZone(d.at.zone) } ?: return false
        return !last.isBefore(d.at.minusHours(LATE_HOURS)) || sends && last.toLocalDate() == d.day
    }

    /** The planned moment on this day, if there is one that wasn't handled yet. */
    private fun at(p: TimePlan, day: LocalDate, zone: ZoneId): ZonedDateTime? {
        val fits = day.toString() > p.handled.orEmpty() && when (p.repeat) {
            Repeat.ONCE -> p.date == day.toString()
            Repeat.DAILY -> true
            Repeat.DAYS -> day.dayOfWeek.value in p.days
        }
        if (!fits) return null
        return ZonedDateTime.of(day, LocalTime.MIDNIGHT.plusMinutes(p.minute.toLong()), zone).takeIf { it.toInstant().toEpochMilli() >= p.from }
    }

    /** "Once" can be set for a day months from now. */
    private const val LOOK_AHEAD = 400L
}
