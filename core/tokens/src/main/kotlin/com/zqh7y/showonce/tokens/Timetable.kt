package com.zqh7y.showonce.tokens

import com.zqh7y.showonce.model.PhoneNow
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs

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
    /** The same for each clock that has written something down, the last one at the end. */
    val marks: List<Mark> = emptyList(),
)

/**
 * The days of a plan that are over, as one clock has seen them. Somebody sets the clock ahead for a game, or has the wrong
 * date for a week, and later it is right again. Then the same days come once more, and what the wrong clock has written
 * down must not silence the right one.
 */
@Serializable
data class Mark(
    /** The first and the last day (ISO) that was run or declined. */
    val first: String? = null,
    val day: String? = null,
    /** The last day whose time only went by. */
    val missed: String? = null,
    /** When something was written down here the last time. It tells one clock from another. Null when nobody knows. */
    val at: Moment? = null,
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

    /**
     * @param done when the runs of a task began that came to their end, however they were started: those of the last two
     * days, and whatever seems to lie ahead.
     * @param sends it sends, posts or calls something.
     * @param since the phone is in use since then. Whoever has just picked it up wants something else, so what was planned
     * before that asks and never starts by itself.
     * @param moment the same as [now], with the time since the phone was started. It tells one clock from another.
     */
    fun look(
        plans: List<TimePlan>,
        now: ZonedDateTime,
        phone: PhoneNow,
        done: (String) -> List<Long> = { emptyList() },
        sends: (String) -> Boolean = { false },
        moment: Moment? = null,
        since: ZonedDateTime? = null,
    ): Timely {
        val due = plans.flatMap { p -> open(p, now, moment) }
            .filterNot { d -> wasDone(d, done(d.plan.taskId), sends(d.plan.taskId), now, moment) }.sortedBy { it.at }
        val (tooLate, fresh) = due.partition { ChronoUnit.SECONDS.between(it.at, now) > LATE_HOURS * 3600 }
        // After a week in a drawer the phone doesn't complain about every single day.
        val late = tooLate.groupBy { it.plan.taskId }.values.map { it.last() }.sortedBy { it.at }
        val onTime = fresh.filter { ChronoUnit.SECONDS.between(it.at, now) <= ON_TIME_SECONDS && (since == null || !it.at.isBefore(since)) }
        val waited = fresh.filter { ChronoUnit.MINUTES.between(it.at, now) >= PATIENCE_MINUTES }
        val next = plans.mapNotNull { next(it, now, moment) }.minOrNull()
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
    fun next(p: TimePlan, now: ZonedDateTime, moment: Moment? = null): ZonedDateTime? {
        if (!isOn(p, now, moment)) return null
        // "Once" can be years away.
        if (p.repeat == Repeat.ONCE) return p.date?.let { at(p, LocalDate.parse(it), now, moment) }?.takeIf { it.isAfter(now) }
        val today = now.toLocalDate()
        return (0L..LOOK_AHEAD).asSequence().mapNotNull { at(p, today.plusDays(it), now, moment) }.firstOrNull { it.isAfter(now) }
    }

    // ---- What is over -----------------------------------------------------------------------------------------------

    /**
     * Nothing that has happened lies more than a day ahead: whatever does was written down by a clock that was wrong, and it
     * doesn't count. Up to a day it does, so a small correction, summer time or a flight never brings anything twice.
     */
    fun isAhead(at: Long, now: Long): Boolean = at - now > A_DAY

    /** "Once" is over with its day, unless only a clock that was ahead has seen that day. */
    fun isOn(p: TimePlan, now: ZonedDateTime, moment: Moment? = null): Boolean =
        if (p.repeat == Repeat.ONCE && p.date != null && p.date == p.handled) !isHandled(p, LocalDate.parse(p.date), now, moment) else p.on

    /**
     * A new time begins with nothing that is over. Only the days of a clock that was ahead have to be known, because its
     * runs are still in the list.
     * @param ran when the task ran, however it was started.
     */
    fun begin(p: TimePlan, ran: List<Long>, now: ZonedDateTime, moment: Moment): TimePlan {
        val ahead = ran.filter { isAhead(it, moment.clock) }
        if (ahead.isEmpty()) return p
        val days = ahead.map { "${Instant.ofEpochMilli(it).atZone(now.zone).toLocalDate()}" }
        return p.copy(marks = listOf(Mark(days.min(), days.max(), at = moment.copy(clock = ahead.max())), Mark(at = moment)))
    }

    /** Was this day run, declined or missed, as far as this clock is concerned? */
    fun isHandled(p: TimePlan, day: LocalDate, now: ZonedDateTime, moment: Moment? = null): Boolean =
        p.seen(moment).any { m -> counts(m, now, moment) && (m.day.orEmpty() >= "$day" || m.missed.orEmpty() >= "$day" && wentBy(p, m, now)) }

    /** The plan after this day was run or declined. */
    fun handled(p: TimePlan, day: LocalDate, moment: Moment? = null): TimePlan =
        marked(p, day, moment) { it.copy(first = it.first ?: "$day", day = maxOf(it.day.orEmpty(), "$day")) }

    /** The plan after this day was missed. Its time only went by, so it comes again if somebody sets the clock back before it. */
    fun missed(p: TimePlan, day: LocalDate, moment: Moment? = null): TimePlan =
        marked(p, day, moment) { it.copy(missed = maxOf(it.missed.orEmpty(), "$day")) }

    private fun marked(p: TimePlan, day: LocalDate, moment: Moment?, write: (Mark) -> Mark): TimePlan {
        val all = p.seen(moment)
        val own = all.lastOrNull { it.at != null && moment != null && abs(it.at.started - moment.started) <= SAME_CLOCK }
        // What only went by on another clock doesn't matter to this one.
        val others = all.filter { it != own && it.day != null }
        // Turned a little, it is still the same clock. The slowest one says how far that is ahead of others.
        val at = moment?.let { it.copy(clock = it.sinceBoot + minOf(it.started, own?.at?.started ?: it.started)) }
        return p.copy(handled = "$day", marks = (others + write(own ?: Mark()).copy(at = at)).takeLast(MOST_CLOCKS), on = p.on && p.repeat != Repeat.ONCE)
    }

    /**
     * The marks as this start of the phone sees them. A restart alone doesn't turn a clock, so it is taken to be the one that
     * wrote the last mark. If it shows an earlier time than that one, it was set back by at least as much.
     */
    private fun TimePlan.seen(moment: Moment?): List<Mark> {
        val all = marks.ifEmpty { listOfNotNull(handled?.let { Mark(it, it) }) }
        val last = all.lastOrNull()?.at
        if (moment == null || last == null || last.boot == moment.boot && last.sinceBoot <= moment.sinceBoot) return all
        val later = moment.started - last.started + (last.clock - moment.clock).coerceAtLeast(0)
        return all.map { m -> m.copy(at = m.at?.let { Moment(it.clock, it.sinceBoot - later, moment.boot) }) }
    }

    /** Where two clocks can't be compared, a day later than tomorrow shows that one of them was ahead. */
    private fun counts(m: Mark, now: ZonedDateTime, moment: Moment?): Boolean =
        if (m.at != null && moment != null) !isAhead(m.at.started, moment.started) else m.day.orEmpty() <= "${now.toLocalDate().plusDays(1)}"

    private fun wentBy(p: TimePlan, m: Mark, now: ZonedDateTime): Boolean =
        !planned(p, LocalDate.parse(m.missed), now.zone).plusHours(LATE_HOURS).isAfter(now)

    // ---- What is due ------------------------------------------------------------------------------------------------

    /**
     * Times of the last two days that nobody took care of. Two, because 23:30 is still open at half past midnight. If there
     * are none, the phone may have been off for longer: then it is the last one before that.
     */
    private fun open(p: TimePlan, now: ZonedDateTime, moment: Moment?): List<Due> {
        if (!isOn(p, now, moment)) return emptyList()
        val today = now.toLocalDate()
        fun due(day: LocalDate) = at(p, day, now, moment)?.takeIf { !it.isAfter(now) }?.let { Due(p, day, it) }
        val lately = listOf(today.minusDays(1), today).mapNotNull(::due)
        if (lately.isNotEmpty()) return lately
        val before = if (p.repeat == Repeat.ONCE) listOfNotNull(p.date?.let(LocalDate::parse)) else (2L..7L).map(today::minusDays)
        return listOfNotNull(before.firstNotNullOfOrNull(::due))
    }

    /**
     * Somebody who already ran the task himself doesn't want it a second time. Whatever sends something counts for the
     * whole day, everything else for as long before the time as a question would still come after it. What ran before the
     * time was set has nothing to do with it, and neither has a run in the future: that was the wrong clock. And whoever
     * said yes to 23:30 at ten past midnight had the evening before.
     */
    private fun wasDone(d: Due, done: List<Long>, sends: Boolean, now: ZonedDateTime, moment: Moment?): Boolean {
        val from = setAt(d.plan, now, moment) ?: 0
        val wrong = d.plan.seen(moment).filterNot { counts(it, now, moment) }
        return done.filter { it >= from && !isAhead(it, now.toInstant().toEpochMilli()) }.map { Instant.ofEpochMilli(it).atZone(d.at.zone) }
            // On its days a clock that was ahead has filled the list of runs as well.
            .filter { ran -> wrong.none { "${ran.toLocalDate()}" in it.first.orEmpty()..it.day.orEmpty() } }
            .any { ran -> !ran.isBefore(d.at.minusHours(LATE_HOURS)) || sends && ran.toLocalDate() == d.day && !wasForTheDayBefore(d, ran, now, moment) }
    }

    private fun wasForTheDayBefore(d: Due, ran: ZonedDateTime, now: ZonedDateTime, moment: Moment?): Boolean {
        val day = d.day.minusDays(1)
        val at = planned(d.plan, day, now.zone)
        return d.plan.isFor(day) && isHandled(d.plan, day, now, moment) && !ran.isBefore(at) && !ran.isAfter(at.plusHours(LATE_HOURS))
    }

    private fun TimePlan.isFor(day: LocalDate): Boolean = when (repeat) {
        Repeat.ONCE -> date == day.toString()
        Repeat.DAILY -> true
        Repeat.DAYS -> day.dayOfWeek.value in days
    }

    /** The planned moment on this day, if there is one that wasn't handled yet. */
    private fun at(p: TimePlan, day: LocalDate, now: ZonedDateTime, moment: Moment?): ZonedDateTime? {
        if (!p.isFor(day) || isHandled(p, day, now, moment)) return null
        // Without knowing when it was set, only what somebody could still be asked about counts as promised.
        val since = setAt(p, now, moment)?.let { Instant.ofEpochMilli(it).atZone(now.zone) } ?: now.minusHours(LATE_HOURS)
        return planned(p, day, now.zone).takeIf { !it.isBefore(since) }
    }

    /** Null when the clock was ahead then. That also shows when this clock has seen one of its days go by before that. */
    private fun setAt(p: TimePlan, now: ZonedDateTime, moment: Moment?): Long? = p.from.takeUnless { from ->
        isAhead(from, now.toInstant().toEpochMilli()) || p.seen(moment).any { it.at != null && it.at.clock < from && counts(it, now, moment) }
    }

    private fun planned(p: TimePlan, day: LocalDate, zone: ZoneId): ZonedDateTime =
        ZonedDateTime.of(day, LocalTime.MIDNIGHT.plusMinutes(p.minute.toLong()), zone)

    /** Every weekday comes in a week, and one more for a day that is over already. */
    private const val LOOK_AHEAD = 14L

    /** Nobody sets the clock more often than that while a task has one and the same time. */
    private const val MOST_CLOCKS = 30

    private const val HOUR = 60 * 60 * 1000L

    /** One day, and an hour for summer time. */
    private const val A_DAY = 25 * HOUR

    /** Somebody who sets the clock by hand for another country hasn't got another clock. */
    private const val SAME_CLOCK = 12 * HOUR
}
