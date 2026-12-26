package com.zqh7y.showonce.time

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.MemorySafe
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.tokens.Due
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.Timetable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Whole days with planned tasks, with a clock we hold in our hands. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
// The test has a thread of its own, because the file may not be read on the main one.
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class TimedTasksTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** A phone in a drawer or in a hand, and everything the conversation heard. */
    private inner class Day(private val scope: TestScope, private val begin: ZonedDateTime) : Clock {
        var phone = PhoneNow.FREE
        val heard = ArrayList<String>()

        /** How often somebody looked which app is open. */
        var asked = 0

        /** Somebody turned the clock. */
        var turned: Duration = Duration.ZERO
        val store = Store(app, MemorySafe(), StandardTestDispatcher(scope.testScheduler))
        private val timed = TimedTasks(app, scope.backgroundScope, store, this, { phone.also { asked++ } }, ::hear)

        private suspend fun hear(e: Event) {
            val t = e as Event.TimeCame
            fun note(what: String, all: List<Due>) = all.forEach { heard += "$what ${it.plan.taskId} ${here().toLocalTime().withNano(0)}" }
            note("start", t.start)
            note("ask", t.ask)
            note("missed", t.missed)
            // What the conversation does when the user says yes, or when it told about a missed one.
            store.change { (t.start + t.ask + t.missed).forEach { keep(Timetable.handled(it.plan, it.day)) } }
        }

        suspend fun plan(vararg all: TimePlan) {
            check(store.change { all.forEach { keep(Task(it.taskId, it.taskId, emptyList())) } })
            check(store.change { all.forEach { keep(it.copy(from = wall())) } })
        }

        fun begin() {
            timed.start()
            timed.listen(true)
            scope.runCurrent()
        }

        fun pass(time: Duration) {
            scope.advanceTimeBy(time.toMillis())
            scope.runCurrent()
        }

        /** @param now a phone may need a moment until the lock, or the keyboard for its password, is really gone. */
        fun unlock(now: PhoneNow = PhoneNow.FREE) {
            phone = now
            app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
            shadowOf(Looper.getMainLooper()).idle()
            scope.runCurrent()
        }

        fun look() {
            timed.look()
            scope.runCurrent()
        }

        /** The next alarm of the phone, by its clock. */
        val alarm: LocalDateTime? get() = shadowOf(app.getSystemService(AlarmManager::class.java)).peekNextScheduledAlarm()
            ?.let { ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(it.triggerAtMs), begin.zone).toLocalDateTime() }

        override fun running(): Long = scope.testScheduler.currentTime
        override fun ofEvent(eventTime: Long): Long = eventTime
        override fun wall(): Long = here().toInstant().toEpochMilli()
        override fun boot(): Int = 1
        override fun here(): ZonedDateTime = begin.plus(Duration.ofMillis(running())).plus(turned)
    }

    private fun at(s: String) = LocalDateTime.parse(s).atZone(ZoneId.of("Europe/Berlin"))
    private fun daily(id: String, minute: Int) = TimePlan(id, Repeat.DAILY, minute)

    @Test
    fun `starts exactly on time while the phone is in use, and once a day`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.plan(daily("morning", 8 * 60))
        d.begin()
        assertThat(d.alarm).isEqualTo(LocalDateTime.parse("2026-12-25T08:00"))
        d.pass(Duration.ofMinutes(59))
        assertThat(d.heard).isEmpty()
        d.pass(Duration.ofMinutes(1))
        assertThat(d.heard).containsExactly("start morning 08:00")
        d.pass(Duration.ofHours(48))
        assertThat(d.heard).containsExactly("start morning 08:00", "start morning 08:00", "start morning 08:00")
        assertThat(d.alarm).isEqualTo(LocalDateTime.parse("2026-12-28T08:00"))
    }

    @Test
    fun `a locked phone asks after the unlock`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.phone = PhoneNow.LOCKED
        d.plan(daily("morning", 8 * 60))
        d.begin()
        d.pass(Duration.ofMinutes(100))
        assertThat(d.heard).isEmpty()
        d.unlock()
        assertThat(d.heard).containsExactly("ask morning 08:40")
    }

    @Test
    fun `after three hours it was missed`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.phone = PhoneNow.LOCKED
        d.plan(daily("morning", 8 * 60))
        d.begin()
        d.pass(Duration.ofMinutes(4 * 60 + 5))
        d.unlock()
        assertThat(d.heard).containsExactly("missed morning 11:05")
    }

    @Test
    fun `a busy phone is asked half an hour later and not every minute`() = runTest {
        val d = Day(this, at("2026-12-25T07:59"))
        d.phone = PhoneNow.BUSY
        d.plan(daily("morning", 8 * 60))
        d.begin()
        d.pass(Duration.ofMinutes(30))
        assertThat(d.heard).isEmpty()
        d.pass(Duration.ofMinutes(60))
        assertThat(d.heard).containsExactly("ask morning 08:30")
    }

    @Test
    fun `whoever is free again after a call is asked at once`() = runTest {
        val d = Day(this, at("2026-12-25T07:59"))
        d.phone = PhoneNow.BUSY
        d.plan(daily("morning", 8 * 60))
        d.begin()
        d.pass(Duration.ofMinutes(10))
        d.phone = PhoneNow.FREE
        d.pass(Duration.ofMinutes(1))
        assertThat(d.heard).containsExactly("ask morning 08:10")
    }

    @Test
    fun `a clock that was turned plans anew`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.plan(daily("morning", 8 * 60))
        d.begin()
        d.turned = Duration.ofMinutes(30)
        d.look()
        assertThat(d.alarm).isEqualTo(LocalDateTime.parse("2026-12-25T08:00"))
        d.pass(Duration.ofMinutes(30))
        assertThat(d.heard).containsExactly("start morning 08:00")
    }

    @Test
    fun `what ran already isn't offered again`() = runTest {
        val d = Day(this, at("2026-12-25T07:30"))
        d.plan(daily("morning", 8 * 60))
        d.begin()
        d.store.change { add(RunRecord("morning", d.wall(), d.wall() + 9_000, RunEnd.DONE, steps = 3, tokens = 3)) }
        d.pass(Duration.ofMinutes(45))
        assertThat(d.heard).isEmpty()
    }

    /** "The rest of the time I don't look", also when a task is planned for later. */
    @Test
    fun `nobody asks which app is open as long as nothing wants to start`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.plan(daily("morning", 8 * 60))
        d.begin()
        repeat(20) {
            d.unlock()
            d.pass(Duration.ofMinutes(2))
        }
        assertThat(d.asked).isEqualTo(0)
        d.pass(Duration.ofMinutes(20))
        assertThat(d.heard).containsExactly("start morning 08:00")
        assertThat(d.asked).isEqualTo(1)
        repeat(20) {
            d.unlock()
            d.pass(Duration.ofMinutes(2))
        }
        assertThat(d.asked).isEqualTo(1)
    }

    /** Too late is too late, whatever the phone is doing. */
    @Test
    fun `for something that was missed nobody has to look at the phone`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.phone = PhoneNow.LOCKED
        d.plan(daily("morning", 8 * 60))
        d.begin()
        d.pass(Duration.ofMinutes(4 * 60 + 5))
        val before = d.asked
        d.unlock()
        assertThat(d.heard).containsExactly("missed morning 11:05")
        assertThat(d.asked).isEqualTo(before)
    }

    @Test
    fun `without a time there is no alarm`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.plan(daily("morning", 8 * 60))
        d.begin()
        assertThat(d.alarm).isNotNull()
        d.store.change { forgetPlan("morning") }
        testScheduler.runCurrent()
        assertThat(d.alarm).isNull()
    }

    @Test
    fun `whoever picks the phone up right after the planned time is asked`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.plan(daily("morning", 8 * 60))
        d.phone = PhoneNow.LOCKED
        d.begin()
        d.pass(Duration.ofSeconds(60 * 60 + 20))
        assertThat(d.heard).isEmpty()
        d.unlock()
        assertThat(d.heard).containsExactly("ask morning 08:00:20")
    }

    /**
     * The lock screen isn't Android itself but an app with a number of its own (seen on Android 11 and 13). A receiver that is
     * closed to other apps never hears it. Nobody else can send these two, Android sees to that.
     */
    @Test
    @Config(sdk = [30, 36])
    fun `the lock screen may tell us that somebody has opened the phone`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.begin()
        for (what in listOf(Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON)) {
            val ours = shadowOf(app).registeredReceivers.single { it.intentFilter.hasAction(what) }
            assertThat(ours.broadcastPermission).isNull()
            assertThat(ours.flags and Context.RECEIVER_NOT_EXPORTED).isEqualTo(0)
            // Whatever isn't on this list could come from anybody.
            assertThat(ours.intentFilter.actionsIterator().asSequence().toList()).containsExactly(what)
        }
    }

    /** Not even the quiet notification comes, though it is late enough for it. */
    private fun opensSlowly(first: PhoneNow) = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.plan(daily("morning", 8 * 60))
        d.phone = PhoneNow.LOCKED
        d.begin()
        d.pass(Duration.ofMinutes(100))
        d.unlock(first)
        assertThat(d.heard).isEmpty()
        d.phone = PhoneNow.FREE
        d.pass(Duration.ofSeconds(1))
        assertThat(d.heard).containsExactly("ask morning 08:40:01")
    }

    @Test
    fun `a lock that is still going away is looked at again a moment later`() = opensSlowly(PhoneNow.LOCKED)

    @Test
    fun `the keyboard for the password is still going away, too`() = opensSlowly(PhoneNow.BUSY)

    @Test
    fun `whoever unlocks the phone for a call gets the quiet notification a few seconds later`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.plan(daily("morning", 8 * 60))
        d.phone = PhoneNow.LOCKED
        d.begin()
        d.pass(Duration.ofMinutes(100))
        d.unlock(PhoneNow.BUSY)
        d.pass(Duration.ofSeconds(10))
        assertThat(d.heard).containsExactly("ask morning 08:40:05")
    }

    @Test
    fun `a phone that locks itself again at once isn't looked at for the rest of the day`() = runTest {
        val d = Day(this, at("2026-12-25T07:00"))
        d.plan(daily("morning", 8 * 60))
        d.phone = PhoneNow.LOCKED
        d.begin()
        d.pass(Duration.ofMinutes(100))
        d.unlock(PhoneNow.LOCKED)
        d.pass(Duration.ofSeconds(10))
        val before = d.asked
        d.pass(Duration.ofMinutes(60))
        assertThat(d.heard).isEmpty()
        assertThat(d.asked).isEqualTo(before)
        assertThat(d.alarm).isEqualTo(LocalDateTime.parse("2026-12-26T08:00"))
    }
}
