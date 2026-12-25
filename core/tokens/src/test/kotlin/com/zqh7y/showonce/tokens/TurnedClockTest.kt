package com.zqh7y.showonce.tokens

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.PhoneNow.FREE
import com.zqh7y.showonce.model.PhoneNow.LOCKED
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.random.Random

/** Somebody sets the clock ahead, for a game or by mistake, and sets it right again. The tasks go on as if nothing had happened. */
class TurnedClockTest {
    private var zone = ZoneId.of("Europe/Berlin")

    private fun time(s: String): ZonedDateTime = LocalDateTime.parse(s).atZone(zone)
    private fun ms(s: String) = time(s).toInstant().toEpochMilli()
    private fun daily(minute: Int = 8 * 60, from: String = "2026-12-01T00:00") = TimePlan("a", Repeat.DAILY, minute, from = ms(from))
    private fun day(s: String): LocalDate = LocalDate.parse(s)

    /** @property ahead by how much the clock was ahead of the real time. */
    private class Start(val day: LocalDate, val real: Long, val ahead: Long)

    /** A phone with one planned task, and a user who says yes to every question. */
    private inner class Phone(var plan: TimePlan, now: String) {
        var real = ms(now)
        var ahead = 0L
        private var booted = real - 5 * DAY
        private var boot = 1
        private val runs = ArrayList<Long>()
        val starts = ArrayList<Start>()
        val missed = ArrayList<LocalDate>()

        /** The clock and the start of the phone when something was written down the last time. */
        private var written = ahead to boot
        val wasTurned get() = written.first != ahead
        val wasRestarted get() = written.second != boot

        val now: ZonedDateTime get() = Instant.ofEpochMilli(real + ahead).atZone(zone)
        private val moment get() = Moment(real + ahead, real - booted, boot)

        fun look(phone: PhoneNow = FREE, yes: Boolean = true): Timely {
            val clock = real + ahead
            val t = Timetable.look(listOf(plan), now, phone, { runs.filter { it >= clock - 2 * DAY } }, moment = moment)
            for (d in t.missed) {
                missed += d.day
                plan = Timetable.missed(plan, d.day, moment)
            }
            if (t.start.isNotEmpty() || t.ask.isNotEmpty() || t.missed.isNotEmpty()) written = ahead to boot
            for (d in t.start + t.ask) {
                plan = Timetable.handled(plan, d.day, moment)
                if (yes) starts += Start(d.day, real, ahead)
                if (yes) runs += clock
            }
            return t
        }

        /** Time goes by, and at every full minute somebody could look. */
        fun pass(millis: Long, phone: PhoneNow = FREE) {
            val end = real + millis
            while (real < end) {
                val next = Timetable.next(plan, now, moment)?.toInstant()?.toEpochMilli()?.minus(ahead) ?: end
                real = minOf(end, next.coerceAtLeast(real + 1), real + HOUR)
                look(phone)
            }
        }

        /** Until the clock on the wall shows this. */
        fun until(s: String, phone: PhoneNow = FREE) = pass(ms(s) - real - ahead, phone)

        fun turn(millis: Long) {
            ahead += millis
            look()
        }

        fun setRight() = turn(-ahead)

        fun restart() {
            boot++
            booted = real
        }

        fun runDays(ofReal: Boolean = true) = starts.filter { !ofReal || it.ahead == 0L }.map { "${it.day}" }
    }

    // ---- The four cases of the time test on the virtual phone -----------------------------------------------------------

    @Test
    fun `it ran while the clock was ahead, and on the next days it runs once each`() {
        for ((name, ahead) in jumps) {
            val p = Phone(daily(), "2026-12-25T07:00")
            p.until("2026-12-25T10:00")
            p.turn(ahead)
            // The next eight o'clock by the wrong clock, or the one that is open there right now.
            while (p.starts.none { it.ahead != 0L }) p.pass(HOUR)
            p.pass(MINUTE)
            p.setRight()
            p.missed.clear()
            p.until("2026-12-31T12:00")
            // Up to a day ahead it was the task of that day, and that day comes only once.
            val used = p.starts.filter { it.ahead in 1..DAY }.map { "${it.day}" }
            val days = (25..31).map { "2026-12-$it" } - used.toSet()
            assertWithMessage("$name ahead").that(p.runDays()).isEqualTo(days)
            assertWithMessage("$name ahead, missed").that(p.missed).isEmpty()
        }
    }

    @Test
    fun `a run in the future doesn't count, and doesn't hide the one from this morning`() {
        fun starts(now: String, vararg ran: String) = Timetable.look(listOf(daily()), time(now), FREE, { ran.map(::ms) }).start.isNotEmpty()
        assertThat(starts("2026-12-25T08:00:05", "2026-12-28T08:00:12")).isTrue()
        assertThat(starts("2026-12-25T08:00:05", "2027-12-25T08:00:12")).isTrue()
        assertThat(starts("2026-12-25T08:00:05", "2026-12-25T07:30", "2026-12-28T08:00:12")).isFalse()
        assertThat(starts("2026-12-25T08:00:05", "2026-12-28T08:00:12", "2026-12-25T07:30")).isFalse()
        // An hour or most of a day may be a small correction, summer time or a flight.
        assertThat(starts("2026-12-25T08:00:05", "2026-12-25T09:00:12")).isFalse()
        assertThat(starts("2026-12-25T08:00:05", "2026-12-26T04:00:12")).isFalse()
    }

    @Test
    fun `a day in the future is no reason to be silent until then`() {
        val p = Timetable.handled(daily(), day("2026-12-28"))
        assertThat(Timetable.isHandled(p, day("2026-12-25"), time("2026-12-25T08:00"))).isFalse()
        assertThat(Timetable.next(p, time("2026-12-25T07:00"))).isEqualTo(time("2026-12-25T08:00"))
        assertThat(Timetable.look(listOf(p), time("2026-12-25T08:00:05"), FREE).start).hasSize(1)
        // What is written now counts at once. Otherwise it would run again every minute.
        val after = Timetable.handled(p, day("2026-12-25"))
        assertThat(Timetable.isHandled(after, day("2026-12-25"), time("2026-12-25T08:01"))).isTrue()
        assertThat(Timetable.look(listOf(after), time("2026-12-25T08:01"), FREE)).isEqualTo(Timely(again = time("2026-12-26T08:00")))
        // Up to a day ahead it still counts.
        val tomorrow = Timetable.handled(daily(), day("2026-12-26"))
        assertThat(Timetable.next(tomorrow, time("2026-12-25T07:00"))).isEqualTo(time("2026-12-27T08:00"))
    }

    @Test
    fun `a time that was set while the clock was ahead begins with the next one`() {
        fun next(from: String) = Timetable.next(daily(from = from), time("2026-12-25T07:00"))
        assertThat(next("2026-12-28T12:00")).isEqualTo(time("2026-12-25T08:00"))
        assertThat(next("2027-12-25T12:00")).isEqualTo(time("2026-12-25T08:00"))
        assertThat(next("2026-12-25T09:00")).isEqualTo(time("2026-12-26T08:00"))
        assertThat(next("2026-12-26T03:00")).isEqualTo(time("2026-12-26T08:00"))
        val t = Timetable.look(listOf(daily(from = "2026-12-28T12:00")), time("2026-12-25T08:00:05"), FREE)
        assertThat(t.start).hasSize(1)
        // Nobody knows when it really was set, so nothing from before is called missed.
        assertThat(Timetable.look(listOf(daily(from = "2026-12-28T12:00")), time("2026-12-25T15:00"), FREE).missed).isEmpty()
    }

    @Test
    fun `a time that was set while the clock was ahead leaves out no day at all`() {
        for (ahead in listOf(3 * DAY, 10 * DAY, 365 * DAY)) {
            val p = Phone(daily().copy(on = false), "2026-12-25T10:00")
            p.turn(ahead)
            p.plan = daily(9 * 60).copy(from = p.now.toInstant().toEpochMilli())
            p.pass(HOUR)
            p.setRight()
            p.until("2027-01-10T12:00")
            // The first one was still open when the clock was set right.
            assertThat(p.runDays()).isEqualTo((25..31).map { "2026-12-$it" } + (1..10).map { "2027-01-%02d".format(it) })
        }
    }

    // ---- More of the same -----------------------------------------------------------------------------------------------

    @Test
    fun `a day ahead for a game, and the evening still comes`() {
        val p = Phone(daily(20 * 60, from = "2026-12-25T00:00"), "2026-12-25T07:00")
        p.until("2026-12-25T15:00")
        p.turn(DAY)
        // By that clock eight in the evening was nineteen hours ago.
        assertThat(p.missed).containsExactly(day("2026-12-25"))
        p.pass(10 * MINUTE)
        p.setRight()
        p.until("2026-12-27T21:00")
        assertThat(p.runDays()).containsExactly("2026-12-25", "2026-12-26", "2026-12-27").inOrder()
    }

    @Test
    fun `a week with the wrong date, and afterwards no day is left out`() {
        for (restarts in listOf(false, true)) {
            val p = Phone(daily(), "2026-12-25T10:00")
            p.turn(3 * DAY)
            repeat(7) {
                p.pass(DAY)
                if (restarts) p.restart()
            }
            assertThat(p.starts.size).isAtLeast(7)
            val real = Instant.ofEpochMilli(p.real).atZone(zone).toLocalDate()
            assertThat("$real").isEqualTo("2027-01-01")
            p.setRight()
            p.until("2027-01-08T12:00")
            val days = (2..8).map { "2027-01-0$it" }
            assertThat(p.runDays()).containsAtLeastElementsIn(days).inOrder()
            assertThat(p.runDays()).containsNoDuplicates()
        }
    }

    @Test
    fun `the clock was behind for a while, and what ran before still counts`() {
        for (restarts in listOf(false, true)) {
            for (yes in listOf(true, false)) {
                val p = Phone(daily(), "2026-12-25T07:00")
                p.until("2026-12-25T08:00", LOCKED)
                p.look(yes = yes)
                p.pass(HOUR)
                if (restarts) p.restart()
                // Like after an empty battery: years ago, until the phone finds a network.
                p.turn(-800 * DAY)
                p.pass(30 * MINUTE)
                p.setRight()
                assertThat(p.now).isEqualTo(time("2026-12-25T09:30"))
                p.pass(HOUR)
                assertThat(p.runDays()).isEqualTo(listOf("2026-12-25").filter { yes })
                p.until("2026-12-26T09:00")
                assertThat(p.runDays().last()).isEqualTo("2026-12-26")
            }
        }
    }

    @Test
    fun `small turns never bring a day twice`() {
        for (turn in listOf(-20 * HOUR, -5 * HOUR, -HOUR, -10 * MINUTE, 10 * MINUTE, HOUR, 5 * HOUR)) {
            val p = Phone(daily(), "2026-12-25T07:00")
            p.until("2026-12-25T08:01")
            p.turn(turn)
            p.pass(3 * HOUR)
            p.setRight()
            p.until("2026-12-25T23:00")
            assertWithMessage("${turn / MINUTE} minutes").that(p.runDays(ofReal = false)).containsExactly("2026-12-25")
        }
    }

    @Test
    fun `today at six, set after it ran this morning, comes once more`() {
        val once = TimePlan("a", Repeat.ONCE, 18 * 60, date = "2026-12-25", from = ms("2026-12-25T09:00"))
        val t = Timetable.look(listOf(once), time("2026-12-25T18:00:05"), FREE, { listOf(ms("2026-12-25T07:00")) }, { true })
        assertThat(t.start).hasSize(1)
        // But somebody who did it himself after that doesn't want it a second time.
        val again = Timetable.look(listOf(once), time("2026-12-25T18:00:05"), FREE, { listOf(ms("2026-12-25T09:00")) }, { true })
        assertThat(again.start).isEmpty()
    }

    // ---- Anything can happen --------------------------------------------------------------------------------------------

    @Test
    fun `whatever somebody does with the clock, no day comes twice, and nobody waits longer than two days`() {
        for (seed in 1..2000) {
            val r = Random(seed)
            val plan = if (r.nextInt(4) == 0) daily().copy(repeat = Repeat.DAYS, days = setOf(1, 3, 6)) else daily(r.nextInt(24 * 60))
            val p = Phone(plan, "2026-12-25T07:00")
            // A clock that was turned while the phone was off looks like a phone that was off for longer. Then a day can come twice.
            val blind = seed % 2 == 0
            repeat(r.nextInt(3, 40)) {
                when (r.nextInt(10)) {
                    in 0..2 -> if (blind || !p.wasRestarted) p.turn(turns.random(r) * if (r.nextBoolean()) 1 else -1)
                    3 -> if (blind || !p.wasRestarted) p.setRight()
                    4 -> p.look(yes = false)
                    5 -> if (blind || !p.wasTurned) p.restart()
                    6 -> p.pass(r.nextLong(1, 14 * HOUR), LOCKED)
                    else -> p.pass(r.nextLong(1, 2 * DAY))
                }
            }
            for (a in p.starts.filter { !blind }) {
                val twice = p.starts.filter { it !== a && it.day == a.day && abs(it.ahead - a.ahead) <= DAY }
                assertWithMessage("seed $seed, ${a.day} by the same clock").that(twice.map { "${it.day} ${it.ahead / HOUR} h" }).isEmpty()
            }
            p.setRight()
            val before = p.starts.size
            val from = p.now.toLocalDate()
            p.pass(15 * DAY)
            // The days on which it could have run, and those on which it did.
            val planned = (1L..14L).map { from.plusDays(it) }.filter { plan.repeat == Repeat.DAILY || it.dayOfWeek.value in plan.days }
            val ran = p.starts.drop(before).map { it.day }.toSet()
            val silent = planned.windowed(3).filter { three -> three.none { it in ran } }
            assertWithMessage("seed $seed, silent from $from on").that(silent).isEmpty()
        }
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
        val jumps = mapOf("an hour" to HOUR, "20 hours" to 20 * HOUR, "3 days" to 3 * DAY, "a year" to 365 * DAY)
        val turns = listOf(MINUTE, 10 * MINUTE, HOUR, 5 * HOUR, 20 * HOUR, DAY, DAY, 2 * DAY, 3 * DAY, 10 * DAY, 30 * DAY, 365 * DAY)
    }
}
