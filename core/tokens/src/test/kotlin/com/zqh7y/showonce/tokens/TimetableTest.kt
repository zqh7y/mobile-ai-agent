package com.zqh7y.showonce.tokens

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.PhoneNow.BUSY
import com.zqh7y.showonce.model.PhoneNow.FREE
import com.zqh7y.showonce.model.PhoneNow.LOCKED
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** When a task starts, asks or was missed, with a clock we hold in our hands. */
class TimetableTest {
    private val berlin = ZoneId.of("Europe/Berlin")

    private fun time(s: String, zone: ZoneId = berlin): ZonedDateTime = LocalDateTime.parse(s).atZone(zone)
    private fun ms(s: String, zone: ZoneId = berlin) = time(s, zone).toInstant().toEpochMilli()
    private fun daily(minute: Int = 8 * 60, id: String = "a", from: String = "2026-12-25T00:00") = TimePlan(id, Repeat.DAILY, minute, from = ms(from))

    private fun look(now: String, phone: PhoneNow, vararg p: TimePlan) = Timetable.look(p.toList(), time(now), phone)
    private fun ids(l: List<Due>) = l.map { it.plan.taskId }

    @Test
    fun `on time and free starts`() {
        val t = look("2026-12-25T08:00:05", FREE, daily())
        assertThat(ids(t.start)).containsExactly("a")
        assertThat(t.ask).isEmpty()
        assertThat(t.again).isEqualTo(time("2026-12-26T08:00"))
    }

    @Test
    fun `before the time nothing happens`() {
        val t = look("2026-12-25T07:59:59", FREE, daily())
        assertThat(t).isEqualTo(Timely(again = time("2026-12-25T08:00")))
    }

    @Test
    fun `two at the same time come one after the other`() {
        assertThat(ids(look("2026-12-25T08:00:01", FREE, daily(id = "a"), daily(id = "b")).start)).containsExactly("a", "b").inOrder()
    }

    @Test
    fun `a locked phone waits and asks after the unlock`() {
        assertThat(look("2026-12-25T08:00:05", LOCKED, daily())).isEqualTo(Timely(again = time("2026-12-26T08:00")))
        assertThat(ids(look("2026-12-25T10:59", FREE, daily(), daily(9 * 60, "b")).ask)).containsExactly("a", "b").inOrder()
    }

    @Test
    fun `three hours later it was missed`() {
        val t = look("2026-12-25T11:00:01", FREE, daily())
        assertThat(ids(t.missed)).containsExactly("a")
        assertThat(t.ask).isEmpty()
        assertThat(ids(look("2026-12-25T11:00:01", LOCKED, daily()).missed)).containsExactly("a")
    }

    @Test
    fun `a busy phone is never interrupted`() {
        val t = look("2026-12-25T08:00:05", BUSY, daily())
        assertThat(t.start).isEmpty()
        assertThat(t.ask).isEmpty()
        assertThat(t.again).isEqualTo(time("2026-12-25T08:01:05"))
        // The call ended after ten minutes: a question, not a start.
        assertThat(ids(look("2026-12-25T08:10", FREE, daily()).ask)).containsExactly("a")
        assertThat(look("2026-12-25T08:10", FREE, daily()).start).isEmpty()
        // Still busy after half an hour: the question comes anyway, quietly.
        assertThat(ids(look("2026-12-25T08:30", BUSY, daily()).ask)).containsExactly("a")
    }

    @Test
    fun `a day comes only once`() {
        val p = Timetable.handled(daily(), LocalDate.parse("2026-12-25"))
        assertThat(look("2026-12-25T08:00:05", FREE, p)).isEqualTo(Timely(again = time("2026-12-26T08:00")))
        assertThat(ids(look("2026-12-26T08:00:05", FREE, p).start)).containsExactly("a")
    }

    @Test
    fun `half past eleven at night is still open after midnight`() {
        val p = daily(23 * 60 + 30)
        val t = look("2026-12-26T00:40", FREE, p)
        assertThat(ids(t.ask)).containsExactly("a")
        assertThat(t.ask.single().day).isEqualTo(LocalDate.parse("2026-12-25"))
        val after = Timetable.handled(p, t.ask.single().day)
        assertThat(look("2026-12-26T00:41", FREE, after).ask).isEmpty()
        assertThat(ids(look("2026-12-26T23:30:01", FREE, after).start)).containsExactly("a")
    }

    @Test
    fun `days of the week`() {
        // 25 December 2026 is a Friday.
        val p = TimePlan("a", Repeat.DAYS, 7 * 60 + 30, days = setOf(1, 3))
        assertThat(Timetable.next(p, time("2026-12-25T07:00"))).isEqualTo(time("2026-12-28T07:30"))
        assertThat(Timetable.next(p, time("2026-12-28T07:30"))).isEqualTo(time("2026-12-30T07:30"))
        assertThat(look("2026-12-25T07:30", FREE, p).start).isEmpty()
        assertThat(ids(look("2026-12-28T07:30", FREE, p).start)).containsExactly("a")
        assertThat(Timetable.next(TimePlan("a", Repeat.DAYS, 60), time("2026-12-25T07:00"))).isNull()
    }

    @Test
    fun `once is over after its day`() {
        val p = TimePlan("a", Repeat.ONCE, 9 * 60, date = "2026-12-26")
        assertThat(Timetable.next(p, time("2026-12-25T12:00"))).isEqualTo(time("2026-12-26T09:00"))
        assertThat(ids(look("2026-12-26T09:00", FREE, p).start)).containsExactly("a")
        val done = Timetable.handled(p, LocalDate.parse("2026-12-26"))
        assertThat(done.on).isFalse()
        assertThat(look("2026-12-26T09:00", FREE, done)).isEqualTo(Timely())
    }

    @Test
    fun `a new time says nothing about the past`() {
        // Set at five past eight for eight o'clock.
        val p = daily(from = "2026-12-25T08:05")
        assertThat(look("2026-12-25T08:05:10", FREE, p)).isEqualTo(Timely(again = time("2026-12-26T08:00")))
    }

    @Test
    fun `switched off is silent`() {
        assertThat(look("2026-12-25T08:00:05", FREE, daily().copy(on = false))).isEqualTo(Timely())
    }

    @Test
    fun `eight o'clock stays eight o'clock when summer time comes and goes`() {
        // Germany: 28 March and 31 October 2027.
        assertThat(Timetable.next(daily(), time("2027-03-27T12:00"))!!.toString()).isEqualTo("2027-03-28T08:00+02:00[Europe/Berlin]")
        assertThat(Timetable.next(daily(), time("2027-10-30T12:00"))!!.toString()).isEqualTo("2027-10-31T08:00+01:00[Europe/Berlin]")
        // Half past two doesn't exist on that night, and comes twice on the other one.
        assertThat(Timetable.next(daily(150), time("2027-03-28T00:00"))!!.toLocalTime().toString()).isEqualTo("03:30")
        val first = Timetable.next(daily(150), time("2027-10-31T00:00"))!!
        val after = Timetable.handled(daily(150), LocalDate.parse("2027-10-31"))
        assertThat(Timetable.next(after, first)!!.toLocalDate().toString()).isEqualTo("2027-11-01")
    }

    @Test
    fun `another time zone means the clock there`() {
        val p = daily()
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertThat(Timetable.next(p, time("2026-12-25T07:00", tokyo))).isEqualTo(time("2026-12-25T08:00", tokyo))
        // Handled in Berlin, then a flight to New York: it's still the same day there.
        val done = Timetable.handled(p, LocalDate.parse("2026-12-25"))
        val york = ZoneId.of("America/New_York")
        assertThat(Timetable.look(listOf(done), time("2026-12-25T08:00:05", york), FREE).start).isEmpty()
    }

    @Test
    fun `somebody already did it by hand`() {
        fun start(ranAt: String?, sends: Boolean) =
            Timetable.look(listOf(daily(from = "2026-12-20T00:00")), time("2026-12-25T08:00:05"), FREE, { listOfNotNull(ranAt?.let(::ms)) }, { sends }).start.isNotEmpty()
        assertThat(start(null, sends = true)).isTrue()
        assertThat(start("2026-12-25T07:30", sends = false)).isFalse()
        assertThat(start("2026-12-25T00:30", sends = false)).isTrue()
        // Messages are never sent twice a day by the clock.
        assertThat(start("2026-12-25T00:30", sends = true)).isFalse()
        assertThat(start("2026-12-24T23:59", sends = true)).isTrue()
    }

    @Test
    fun `after a week without the phone only the last day was missed`() {
        val t = look("2026-12-25T15:00", FREE, daily(from = "2026-12-01T00:00"))
        assertThat(t.missed.map { it.day.toString() }).containsExactly("2026-12-25")
        val p = Timetable.handled(daily(), LocalDate.parse("2026-12-25"))
        assertThat(look("2026-12-25T15:00", FREE, p).missed).isEmpty()
    }

    @Test
    fun `what was planned before somebody picked the phone up asks`() {
        fun since(s: String) = Timetable.look(listOf(daily()), time("2026-12-25T08:00:25"), FREE, since = time(s))
        assertThat(ids(since("2026-12-25T08:00:20").ask)).containsExactly("a")
        assertThat(since("2026-12-25T08:00:20").start).isEmpty()
        assertThat(ids(since("2026-12-25T08:00:00").start)).containsExactly("a")
        assertThat(ids(since("2026-12-25T07:59:50").start)).containsExactly("a")
    }

    @Test
    fun `an answer after midnight was for the evening before`() {
        val late = daily(23 * 60 + 30, from = "2026-12-20T00:00")
        fun starts(p: TimePlan, vararg ran: String) =
            ids(Timetable.look(listOf(p), time("2026-12-25T23:30:05"), FREE, { ran.map { ms(it) } }, { true }).start).isNotEmpty()
        val answered = Timetable.handled(late, LocalDate.parse("2026-12-24"))
        assertThat(starts(answered, "2026-12-25T00:10")).isTrue()
        assertThat(starts(answered, "2026-12-25T02:30")).isTrue()
        // A second one that day is one for this evening, and so is one long after that night.
        assertThat(starts(answered, "2026-12-25T00:10", "2026-12-25T09:00")).isFalse()
        assertThat(starts(answered, "2026-12-25T02:31")).isFalse()
        // There was no evening before.
        assertThat(starts(late.copy(from = ms("2026-12-25T00:05")), "2026-12-25T00:10")).isFalse()
        val weekly = Timetable.handled(late.copy(repeat = Repeat.DAYS, days = setOf(5)), LocalDate.parse("2026-12-18"))
        assertThat(starts(weekly, "2026-12-25T00:10")).isFalse()
    }

    @Test
    fun `off for days, and then the last time that was missed is said once`() {
        // Friday to Tuesday. A Saturday, a single time, and every day.
        val saturday = TimePlan("a", Repeat.DAYS, 8 * 60, setOf(6), from = ms("2026-12-25T10:00"))
        val once = TimePlan("b", Repeat.ONCE, 9 * 60, date = "2026-12-26", from = ms("2026-12-25T10:00"))
        val each = daily(id = "c", from = "2026-12-25T10:00")
        val t = look("2026-12-29T07:00", FREE, saturday, once, each)
        assertThat(t.missed.map { "${it.plan.taskId} ${it.day}" }).containsExactly("a 2026-12-26", "b 2026-12-26", "c 2026-12-28").inOrder()
        assertThat(t.start + t.ask).isEmpty()
        val after = t.missed.map { Timetable.missed(it.plan, it.day) }
        assertThat(look("2026-12-29T07:01", FREE, *after.toTypedArray()).missed).isEmpty()
        assertThat(after.first { it.taskId == "b" }.on).isFalse()
        // Three weeks in a drawer: only the last Saturday. A single time is said however long ago it was.
        val weeks = look("2027-01-20T07:00", LOCKED, saturday, once)
        assertThat(weeks.missed.map { "${it.day}" }).containsExactly("2026-12-26", "2027-01-16")
        // Before it was set nothing was promised.
        assertThat(look("2026-12-29T07:00", FREE, saturday.copy(from = ms("2026-12-27T10:00")), once.copy(from = ms("2026-12-27T10:00"))).missed).isEmpty()
    }

    @Test
    fun `a day that is years away is still planned`() {
        val far = TimePlan("a", Repeat.ONCE, 8 * 60, date = "2028-02-29", from = ms("2026-12-25T10:00"))
        assertThat(Timetable.next(far, time("2026-12-25T10:00"))).isEqualTo(time("2028-02-29T08:00"))
        assertThat(Timetable.next(far, time("2028-02-29T08:00"))).isNull()
        assertThat(Timetable.next(Timetable.handled(far, LocalDate.parse("2028-02-29")), time("2028-02-29T07:00"))).isNull()
    }
}
