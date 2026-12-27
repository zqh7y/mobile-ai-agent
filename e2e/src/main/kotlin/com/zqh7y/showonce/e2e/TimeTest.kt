package com.zqh7y.showonce.e2e

import android.app.NotificationManager
import android.media.AudioManager
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.App
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.TimeWish
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.ShowOnceService
import com.zqh7y.showonce.tokens.KnownPlan
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Planned tasks on a phone whose clock is really turned. Our app works all by itself here: with its own
 * service, its own timers and alarms, its own memory. The practice app tells what was really pressed.
 *
 * The first start has to be over, with one task in the app that goes online in the gym. The phone has to let us turn its clock
 * (`adb root`). `-e from 1 -e to 10` plays only some of the situations, `-e only 7,8,light` these and those with this word in
 * their names.
 *
 * Every time it plays the same days of 2027. The app still knows what ran on them the last time and rightly doesn't run it
 * again, so [forgetsOldRuns] has to be played before, all by itself: the app reads its runs only once, when it starts.
 */
class TimeTest {
    private val user = User("en")
    private val app = Phone.context.applicationContext as App
    private val store get() = app.graph.store
    private val here = ZoneId.of("Asia/Jerusalem")

    /** Every situation gets days of its own, far away from those of the others. The first one is a Monday. */
    private var today: LocalDate = LocalDate.of(2027, 1, 11)

    private val now by lazy { OurApp.word(R.string.choice_now) }
    private val notToday by lazy { OurApp.word(R.string.choice_not_today) }
    private val runIt by lazy { OurApp.word(R.string.choice_run) }

    private val realTime = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    @After
    fun turnBack() {
        Phone.clearPin()
        forgetRuns()
        zone(here)
        Phone.shell("date @${(realTime + SystemClock.elapsedRealtime()) / 1000}")
        Phone.shell("input keyevent KEYCODE_WAKEUP")
    }

    private class Situation(val name: String, val play: () -> Unit)

    @Test
    fun forgetsOldRuns() {
        store.plans.value.forEach { p -> change { forgetPlan(p.taskId) } }
        forgetRuns()
        assertWithMessage("runs").that(allRuns()).isEmpty()
    }

    private fun forgetRuns() {
        runBlocking { store.open() }
        store.tasks.value.forEach { t ->
            change {
                forget(t.id)
                if (t.id != SECOND) keep(t)
            }
        }
    }

    @Test
    fun allSituations() {
        Phone.shell("settings put global auto_time 0")
        Phone.shell("settings put global auto_time_zone 0")
        // Below it reads "8:00", not "8:00 AM".
        Phone.shell("settings put system time_12_24 24")
        turnOn()
        val from = Phone.args.getString("from", "1").toInt()
        val to = Phone.args.getString("to", "99").toInt()
        val only = Phone.args.getString("only")?.split(',')
        val told = ArrayList<String>()
        var wrong = 0
        situations().forEachIndexed { i, s ->
            if (i + 1 !in from..to || only != null && "${i + 1}" !in only && only.none { it.length > 2 && it in s.name }) return@forEachIndexed
            val began = SystemClock.uptimeMillis()
            val how = try {
                fresh()
                s.play()
                "right"
            } catch (e: IllegalStateException) {
                wrong++
                Phone.picture("time-${i + 1}")
                "WRONG: ${e.message}"
            } catch (e: AssertionError) {
                wrong++
                Phone.picture("time-${i + 1}")
                "WRONG: ${e.message}"
            }
            val line = "${i + 1}. ${s.name}: $how (${(SystemClock.uptimeMillis() - began) / 1000} s)"
            println("TIME $line")
            told += line
            OurApp.keep("times-$from", told.joinToString("\n"))
        }
        assertWithMessage(told.joinToString("\n")).that(wrong).isEqualTo(0)
    }

    private fun situations() = listOf(
        // In use.
        Situation("the phone is in use, and nobody says anything") {
            plan(at(8))
            clock(at(7, 59, 55))
            countsDown()
            runs()
        },
        Situation("\"Now\"") {
            plan(at(8))
            clock(at(7, 59, 55))
            countsDown()
            OurApp.choose(now)
            runs()
        },
        Situation("\"Not today\", and the next day it is there again") {
            plan(at(8))
            clock(at(7, 59, 55))
            countsDown()
            OurApp.choose(notToday)
            nothingFor(15)
            clock(at(8, 31))
            nothingFor(10)
            today = today.plusDays(1)
            clock(at(7, 59, 55))
            countsDown()
            runs()
            clock(at(8, 31))
            nothingFor(10)
        },
        Situation("once is once") {
            plan(at(8), Repeat.ONCE)
            clock(at(7, 59, 55))
            countsDown()
            runs()
            today = today.plusDays(1)
            clock(at(7, 59, 55))
            nothingFor(20)
        },
        Situation("only on its days: not on Saturday, but on Sunday") {
            today = generateSequence(today) { it.plusDays(1) }.first { it.dayOfWeek.value == 6 }
            plan(at(8), Repeat.DAYS, days = setOf(7, 1, 2, 3, 4))
            clock(at(7, 59, 55))
            nothingFor(20)
            today = today.plusDays(1)
            clock(at(7, 59, 55))
            countsDown()
            runs()
        },
        Situation("somebody ran it himself an hour before") {
            clock(at(7))
            plan(at(8))
            user.opensTheApp()
            // On the main screen a task is a bubble. It says that it runs the task, its name and its time.
            user.presses(user.sees("${user.text("choice_run")}: ${task.name}").text)
            runs()
            clock(at(7, 59, 55))
            nothingFor(20)
        },
        Situation("two at the same time come one after the other") {
            val both = listOf(task, second())
            both.forEach { plan(at(8), task = it) }
            clock(at(7, 59, 55))
            val first = countsDown(both)
            runs(first)
            Gym.forget()
            val other = countsDown(both - first)
            // The first one went online already. The same button says "Go offline" now, and nobody wants that.
            runs(other, presses = 0)
        },
        Situation("the light goes out in the middle of the countdown") {
            plan(at(8))
            clock(at(7, 59, 55))
            countsDown()
            dark()
            nothingFor(15)
            light()
            asks()
            OurApp.choose(runIt)
            runs()
        },

        // It never interrupts.
        Situation("somebody shows something at that time") {
            plan(at(8))
            user.opensTheApp()
            user.presses(user.text("show_new"))
            check(Phone.until(60_000) { Link.doing.value == Doing.WATCHING }) { "the show doesn't begin" }
            clock(at(7, 59, 55))
            SystemClock.sleep(20_000)
            check(Link.doing.value == Doing.WATCHING) { "the show was interrupted" }
            check(!OurApp.shows(now)) { "it counts down in the middle of a show" }
            clock(at(8, 5))
            main { Link.service.value?.stop() }
            // A phone that is still busy with it in that moment is looked at again a minute later.
            asks(100)
            OurApp.choose(notToday)
            nothingFor(5)
        },
        Situation("somebody writes, and stops after five minutes") {
            plan(at(8))
            opensKeyboard()
            clock(at(7, 59, 55))
            nothingFor(20)
            clock(at(8, 5))
            nothingFor(5)
            stopsWriting()
            asks(90)
            OurApp.choose(runIt)
            runs()
        },
        Situation("somebody writes for half an hour, then a quiet notification comes") {
            plan(at(8))
            opensKeyboard()
            clock(at(7, 59, 55))
            nothingFor(15)
            clock(at(8, 30, 5))
            check(Phone.until(90_000) { notes().any { task.name in it } }) { "no notification, only ${notes()}" }
            nothingFor(3)
            stopsWriting()
            user.opensTheApp()
            asks()
            OurApp.choose(runIt)
            runs()
            check(notes().none { task.name in it }) { "the notification is still there" }
        },
        Situation("a call") {
            plan(at(8))
            call(true)
            clock(at(7, 59, 55))
            nothingFor(20)
            clock(at(8, 10))
            nothingFor(5)
            call(false)
            asks(90)
            OurApp.choose(notToday)
            nothingFor(5)
        },

        // Dark or locked.
        Situation("dark, and somebody comes five minutes later") {
            plan(at(8))
            dark()
            clock(at(7, 59, 55))
            nothingFor(15)
            clock(at(8, 5))
            light()
            asks()
            OurApp.choose(runIt)
            runs()
        },
        Situation("dark for nearly three hours, and then \"Not today\"") {
            plan(at(8))
            dark()
            clock(at(10, 55))
            light()
            asks()
            OurApp.choose(notToday)
            nothingFor(10)
            dark()
            light()
            nothingFor(10)
        },
        Situation("dark for more than three hours, then it was missed") {
            plan(at(8))
            dark()
            clock(at(11, 5))
            light()
            nothingFor(15)
            says(user.text("missed_time", task.name, shown(8)))
        },
        Situation("two while it was dark are one question") {
            val second = second()
            plan(at(8))
            plan(at(8, 20), task = second)
            dark()
            clock(at(8, 40))
            light()
            asks(names = listOf(task.name, second.name))
            OurApp.choose(runIt)
            runs()
            Gym.forget()
            runs(second, presses = 0)
        },
        Situation("a week in a drawer") {
            plan(at(8))
            val before = missed()
            dark()
            today = today.plusDays(7)
            clock(at(12))
            light()
            nothingFor(15)
            user.opensTheApp()
            val line = user.text("missed_time", task.name, shown(8))
            user.sees(line)
            // One line for the whole week. Those of other weeks stay in the chat of the task.
            assertWithMessage("new lines about it").that(missed() - before).isEqualTo(1)
            // And today's evening is still to come.
            plan(at(20))
            Phone.home()
            clock(at(19, 59, 55))
            countsDown()
            runs()
        },

        // The clock.
        Situation("somebody turns the clock past the time") {
            clock(at(7, 50))
            plan(at(8), setAt = at(7, 50))
            clock(at(8, 20))
            asks()
            OurApp.choose(runIt)
            runs()
        },
        Situation("the clock is turned back after it ran") {
            plan(at(8))
            clock(at(7, 59, 55))
            countsDown()
            runs()
            clock(at(7, 50))
            nothingFor(5)
            clock(at(7, 59, 55))
            nothingFor(20)
        },
        Situation("another country has another eight o'clock") {
            plan(at(8))
            val there = ZoneId.of("America/New_York")
            zone(there)
            // Eight o'clock at home is one o'clock at night there.
            clock(at(7, 59, 55))
            nothingFor(20)
            clock(today.atTime(7, 59, 55), there)
            countsDown()
            runs()
            zone(here)
        },
        Situation("the night when summer time begins has no half past two") {
            today = LocalDate.of(2027, 3, 26)
            plan(at(2, 30))
            // Two o'clock is three o'clock that night.
            clock(ZonedDateTime.of(today.atTime(3, 29, 55), here))
            countsDown()
            runs()
            clock(at(3, 45))
            nothingFor(5)
        },
        Situation("eight o'clock on the day when summer time begins") {
            today = LocalDate.of(2028, 3, 23)
            plan(at(8))
            clock(at(7, 59, 55))
            countsDown()
            runs()
            today = today.plusDays(1)
            clock(at(6, 59, 55))
            nothingFor(15)
            clock(at(7, 59, 55))
            countsDown()
            runs()
        },
        Situation("the night when summer time ends has half past one twice") {
            today = LocalDate.of(2027, 10, 31)
            plan(at(1, 30))
            val first = ZonedDateTime.of(today.atTime(1, 29, 55), here).withEarlierOffsetAtOverlap()
            clock(first)
            countsDown()
            runs()
            clock(first.withLaterOffsetAtOverlap())
            nothingFor(20)
        },

        // What else can happen.
        Situation("the time was typed into the chat") {
            clock(at(7, 50))
            user.opensTheApp()
            user.writes("every day at 8 am")
            user.sees(user.text("time_set_daily", task.name, shown(8)))
            Phone.home()
            clock(at(7, 59, 55))
            countsDown()
            runs()
        },
        Situation("the time was taken away in the chat") {
            clock(at(7, 50))
            plan(at(8), setAt = at(7, 50))
            user.opensTheApp()
            user.writes("no time for ${task.name}")
            user.sees(user.text("time_removed", task.name))
            Phone.home()
            clock(at(7, 59, 55))
            nothingFor(20)
        },
        Situation("the task is gone") {
            val second = second()
            plan(at(8), task = second)
            change { forget(second.id) }
            clock(at(7, 59, 55))
            nothingFor(20)
        },
        Situation("the app is switched off at that time, and on again ten minutes later") {
            plan(at(8))
            turnOff()
            clock(at(7, 59, 55))
            nothingFor(15)
            clock(at(8, 10))
            turnOn()
            asks()
            OurApp.choose(runIt)
            runs()
        },
        Situation("no tokens left") {
            clock(at(7, 50))
            plan(at(8), setAt = at(7, 50))
            // Everything was used a moment ago, by the app's own clock.
            change { tokens { TokenState(used = 1_000, since = System.currentTimeMillis()) } }
            clock(at(7, 59, 55))
            nothingFor(20)
            user.opensTheApp()
            SystemClock.sleep(3_000)
            Phone.picture("time-no-tokens")
            assertWithMessage("runs").that(Gym.truth()).isEmpty()
        },
        Situation("nobody answers, and later it was missed") {
            plan(at(8))
            dark()
            clock(at(8, 5))
            light()
            asks()
            dark()
            check(Phone.until(5_000) { !OurApp.shows(runIt) }) { "it still asks in the dark: ${OurApp.said()}" }
            nothingFor(3)
            clock(at(11, 30))
            light()
            nothingFor(15)
            says(user.text("missed", task.name))
        },
        Situation("a minute late is still on time, an hour late is a question") {
            clock(at(7, 50))
            plan(at(8), setAt = at(7, 50))
            clock(at(8, 0, 30))
            countsDown()
            runs()
            today = today.plusDays(1)
            clock(at(9))
            asks()
            OurApp.choose(notToday)
            nothingFor(5)
        },
        Situation("locked with a PIN: nothing before it is typed, and then the question") {
            plan(at(8))
            Phone.setPin()
            try {
                dark()
                check(Phone.until(30_000) { Phone.isLocked }) { "the phone doesn't lock itself" }
                clock(at(7, 59, 55))
                nothingFor(15)
                clock(at(8, 5))
                Phone.shell("input keyevent KEYCODE_WAKEUP")
                nothingFor(15)
                check(Phone.isLocked) { "the phone opened itself without the PIN" }
                Phone.typePin()
                asks()
                OurApp.choose(runIt)
                runs()
            } finally {
                Phone.clearPin()
            }
        },
        // Nearly the last one, because it leaves a run a month from now.
        Situation("the clock was a month ahead for a while, and is right again") {
            val real = today
            today = today.plusDays(30)
            plan(at(8))
            clock(at(7, 59, 55))
            countsDown()
            runs()
            today = real
            clock(at(6))
            nothingFor(5)
            clock(at(7, 59, 55))
            countsDown()
            runs()
            nothingFor(15)
        },
        Situation("the time is changed during the countdown, and then taken away during the next one") {
            plan(at(8))
            clock(at(7, 59, 55))
            countsDown()
            // The same as the words on the pages do. A slow phone doesn't open them within ten seconds.
            app.graph.tell(Event.Did(Act.SetTime(task.id, TimeWish(Repeat.DAILY, minute = 8 * 60 + 10))))
            isGone()
            nothingFor(20)
            clock(at(8, 9, 55))
            countsDown()
            app.graph.tell(Event.Did(Act.RemoveTime(task.id)))
            isGone()
            nothingFor(20)
            // Nobody asks about it later either.
            dark()
            light()
            nothingFor(15)
            user.opensTheApp()
            nothingFor(10)
            check(notes().none { task.name in it }) { "there is a notification: ${notes()}" }
            Phone.home()
            today = today.plusDays(1)
            for (time in listOf(at(7, 59, 55), at(8, 9, 55))) {
                clock(time)
                nothingFor(15)
            }
            check(allRuns().all { it in seen }) { "there is a run" }
        },
    )

    // ---- What happens in the phone ------------------------------------------------------------------------------------

    /** Runs that were there before, or that a situation has looked at already. */
    private var seen = emptySet<RunRecord>()

    /** The one that goes online in the gym. */
    private val task: Task get() = checkNotNull(store.tasks.value.firstOrNull { it.id != SECOND }) { "play FirstStartTest first" }

    private fun change(how: com.zqh7y.showonce.data.Changes.() -> Unit) = runBlocking { check(store.change(how)) { "the phone doesn't save" } }

    private fun main(what: () -> Unit) = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(what)

    private fun at(hour: Int, minute: Int = 0, second: Int = 0): LocalDateTime = today.atTime(LocalTime.of(hour, minute, second))

    private fun millis(t: LocalDateTime, zone: ZoneId = here) = t.atZone(zone).toInstant().toEpochMilli()

    private fun clock(t: LocalDateTime, zone: ZoneId = here) = clock(t.atZone(zone))

    private fun clock(t: ZonedDateTime) {
        Phone.shell("date @${t.toEpochSecond()}")
        val off = abs(System.currentTimeMillis() - t.toInstant().toEpochMilli())
        check(off < 10_000) { "the clock can't be turned, it is off by $off ms. Is adb root?" }
    }

    private fun zone(z: ZoneId) {
        Phone.shell("cmd alarm set-timezone $z")
        check(Phone.until(20_000) { ZoneId.systemDefault() == z }) { "the phone is still in ${ZoneId.systemDefault()}" }
    }

    /** A new day: nothing planned, nothing open, plenty of tokens, the gym as new, and the user on the home screen at six in the morning. */
    private fun fresh() {
        light()
        call(false)
        if (Link.service.value == null) turnOn()
        // First the times. When something is stopped, the next one in line begins.
        store.plans.value.forEach { p -> change { forgetPlan(p.taskId) } }
        if (store.task(SECOND) != null) change { forget(SECOND) }
        val isQuiet = Phone.until(60_000) {
            main { Link.service.value?.stop() }
            SystemClock.sleep(1_000)
            Link.doing.value == Doing.NOTHING && !OurApp.shows(now) && !OurApp.shows(runIt)
        }
        check(isQuiet) { "something from before is still going on: ${Link.doing.value}, ${OurApp.said()}" }
        if (ZoneId.systemDefault() != here) zone(here)
        today = maxOf(today, java.time.Instant.ofEpochMilli(System.currentTimeMillis()).atZone(here).toLocalDate()).plusDays(3)
        clock(at(6))
        change { tokens { TokenState(plan = KnownPlan(Tier.FOREVER, millis(at(6)))) } }
        Gym.open("go_online", alone = true)
        Gym.quietPage()
        Gym.forget()
        Phone.home()
        seen = allRuns().toSet()
    }

    private fun plan(
        time: LocalDateTime,
        repeat: Repeat = Repeat.DAILY,
        days: Set<Int> = emptySet(),
        task: Task = this.task,
        setAt: LocalDateTime = at(0),
    ) = change {
        val once = "${time.toLocalDate()}".takeIf { repeat == Repeat.ONCE }
        keep(TimePlan(task.id, repeat, time.hour * 60 + time.minute, days, once, from = millis(setAt)))
    }

    /** The same work under another name. */
    private fun second(): Task = task.copy(id = SECOND, name = "Evening").also { change { keep(it) } }

    private fun turnOn() {
        Phone.shell("settings put secure enabled_accessibility_services ${Phone.context.packageName}/${ShowOnceService::class.java.name}")
        Phone.shell("settings put secure accessibility_enabled 1")
        check(Phone.until(30_000) { Link.service.value != null }) { "Android doesn't start the service" }
        // The app comes back to the front by itself.
        SystemClock.sleep(3_000)
        Phone.home()
    }

    private fun turnOff() {
        Phone.shell("settings delete secure enabled_accessibility_services")
        check(Phone.until(30_000) { Link.service.value == null }) { "the service is still there" }
    }

    private fun dark() {
        Phone.shell("input keyevent KEYCODE_SLEEP")
        SystemClock.sleep(1_500)
    }

    /** A full hour the way the app writes it on this phone: "8:00" or "8:00 AM". */
    private fun shown(hour: Int): String {
        val english = Locale.ENGLISH
        val how = if (DateFormat.is24HourFormat(Phone.context)) "H:mm" else DateFormat.getBestDateTimePattern(english, "hma")
        return LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern(how, english))
    }

    private fun light() {
        Phone.shell("input keyevent KEYCODE_WAKEUP")
        Phone.shell("wm dismiss-keyguard")
    }

    /** As messengers do it. */
    private fun call(on: Boolean) {
        val audio = Phone.context.getSystemService(AudioManager::class.java)
        val want = if (on) AudioManager.MODE_IN_COMMUNICATION else AudioManager.MODE_NORMAL
        if (audio.mode == want) return
        Phone.shell("am start-foreground-service -n com.zqh7y.showonce.gym/.CallService --ez on $on")
        check(Phone.until(20_000) { audio.mode == want }) { "the gym can't make a call" }
    }

    private fun opensKeyboard() {
        Gym.open("chat_open", alone = true)
        val field = checkNotNull(Gym.quietPage()["chat.field"]) { "the chat has no field" }.box
        Phone.tap(field.centerX(), field.centerY())
        val isOpen = Phone.until(30_000) { Link.service.value?.windows.orEmpty().any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } }
        check(isOpen) { "the keyboard doesn't open" }
        Gym.forget()
    }

    /** Closes the chat. When the gym is opened the next time, it is on the page of the task again. */
    private fun stopsWriting() {
        Gym.open("go_online", alone = true)
        Gym.quietPage()
        Gym.forget()
        Phone.home()
    }

    // ---- What the user sees -------------------------------------------------------------------------------------------

    /** @return the one it counts down for. */
    private fun countsDown(tasks: List<Task> = listOf(task)): Task {
        check(Phone.until(45_000) { OurApp.shows(now) }) { "nothing counts down" }
        val bar = OurApp.said()
        return checkNotNull(tasks.firstOrNull { t -> bar.any { t.name in it } }) { "it counts down for another one: $bar" }
    }

    /** The countdown goes away long before it would be over. */
    private fun isGone() = check(Phone.until(5_000) { !OurApp.shows(now) }) { "it still counts down: ${OurApp.said()}" }

    private fun asks(seconds: Long = 45, names: List<String> = listOf(task.name)) {
        check(Phone.until(seconds * 1_000) { OurApp.shows(runIt) }) { "nobody asks" }
        val question = OurApp.said()
        check(names.all { n -> question.any { n in it } }) { "it asks something else: $question" }
        check(!OurApp.shows(now)) { "it counts down and asks at once" }
    }

    /** The button in the gym was pressed once, or not at all when it was done already, and the app says that it is done. */
    private fun runs(t: Task = task, presses: Int = 1) {
        fun last() = allRuns().firstOrNull { it.taskId == t.id && it !in seen }
        val began = Phone.until(90_000) { last() != null || if (presses == 0) Link.doing.value == Doing.WORKING else presses().isNotEmpty() }
        check(began) { "it doesn't run" }
        check(Phone.until(90_000) { last() != null }) { "nobody wrote down how it ended" }
        val run = checkNotNull(last())
        seen += run
        check(run.how == RunEnd.DONE) { "it ended with ${run.how} ${run.why}" }
        check(presses().size == presses) { "it pressed ${presses()}" }
        // The app comes to the front and says it. The next thing comes at the home screen.
        SystemClock.sleep(4_000)
        Phone.home()
    }

    private fun presses() = Gym.truth().filter { it.kind == "press" }.map { it.id }

    /** How often the chat says that a time was missed. */
    private fun missed() = runBlocking { store.messages(newest = 1_000).first() }.count { m -> Regex("\"MISSED[A-Z_]*\"").containsMatchIn(m.content) }

    private fun allRuns() = runBlocking { store.runs(newest = 1_000).first() }

    private fun nothingFor(seconds: Long) {
        val pressed = Gym.truth().size
        val end = SystemClock.uptimeMillis() + seconds * 1_000
        while (SystemClock.uptimeMillis() < end) {
            check(!OurApp.shows(now)) { "it counts down: ${OurApp.said()}" }
            check(!OurApp.shows(runIt)) { "it asks: ${OurApp.said()}" }
            check(Link.doing.value != Doing.WORKING) { "it runs" }
            SystemClock.sleep(400)
        }
        check(Gym.truth().size == pressed) { "something was pressed: ${Gym.truth()}" }
    }

    private fun says(text: String) {
        user.opensTheApp()
        user.sees(text)
        Phone.home()
    }

    private fun notes(): List<String> = Phone.context.getSystemService(NotificationManager::class.java).activeNotifications
        .map { it.notification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString() }

    private companion object {
        const val SECOND = "second"
    }
}
