package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.ShowOnceService
import org.junit.After
import org.junit.Test
import kotlin.concurrent.thread
import kotlin.random.Random

/** The user always wins: "Stop", a finger on the page and a dark screen end the pressing at once. */
class StopTest {
    private val dice = Random(Phone.args.getString("seed", "1").toInt())
    private val tabs = listOf("tabs.week", "tabs.saved", "tabs.today")

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    /** Presses the three tabs in turn, again and again. The app is open already, so it begins at once. */
    private fun task(rounds: Int): Task {
        Gym.open("tabs")
        Gym.quietPage()
        OurApp.show()
        tabs.forEach(Hand::press)
        val t = OurApp.done()
        val steps = t.steps.filter { it.kind != StepKind.OPEN_APP }
        assertWithMessage("${OurApp.words(t)}").that(steps).hasSize(tabs.size)
        return t.copy(steps = List(rounds) { r -> steps.map { it.copy(id = "${it.id}.$r") } }.flatten())
    }

    /** Looks a thousand times a second when the service presses something, and when the last of our windows is gone. */
    private class Watch(private val s: ShowOnceService) {
        val presses = ArrayList<Long>()

        @Volatile
        var gone = 0L
            private set

        @Volatile
        private var going = true
        private val eyes = thread {
            var n = s.pressed
            while (going) {
                val now = SystemClock.uptimeMillis()
                val p = s.pressed
                repeat((p - n).toInt()) { presses += now }
                n = p
                if (gone == 0L && s.windowsOnTop == 0) gone = now
                Thread.sleep(1)
            }
        }

        fun end() {
            going = false
            eyes.join()
        }
    }

    @Test
    fun stopWorksAtOnce() {
        val task = task(rounds = 40)
        val s = OurApp.service
        val tries = Phone.args.getString("n", "50").toInt()
        val report = ArrayList<String>()
        val whole = ArrayList<Long>()
        val ours = ArrayList<Long>()
        val phone = ArrayList<Long>()
        var after = 0
        var aside = 0
        repeat(tries) { i ->
            val before = s.pressed
            OurApp.start(task)
            check(Phone.until(30_000) { s.pressed > before }) { "the run doesn't press anything" }
            SystemClock.sleep(dice.nextLong(0, 5_000))
            // Only now. With its first press the bar moves to the edge that is farther away.
            val (x, y) = OurApp.where(OurApp.word(R.string.choice_stop))
            val felt = OurApp.feel(OurApp.word(R.string.choice_stop))
            val watch = Watch(s)
            val up = Phone.tap(x, y)
            val r = OurApp.end(task)
            // Long enough for anything that was still on its way.
            SystemClock.sleep(2_000)
            watch.end()
            assertThat(r).isInstanceOf(RunResult.Stopped::class.java)
            assertThat((r as RunResult.Stopped).reason).isEqualTo(StopReason.USER)
            if (felt.down == 0L) {
                // "Stop" went aside while the finger was on its way. It counts all the same, but nobody noted when it came down.
                aside++
                after += watch.presses.count { it > up }
                report += "$i: the word went aside under the finger"
                return@repeat
            }
            check(felt.up > 0) { "Android didn't tell us about the finger" }
            // Not even while the finger is still down.
            val late = watch.presses.count { it > felt.down }
            after += late
            whole += watch.gone - up
            phone += felt.up - up
            ours += watch.gone - felt.up
            report += "$i: ${s.pressed - before} presses, then the finger. It was gone, ${felt.up - up} ms later we heard of it, " +
                "and ${watch.gone - felt.up} ms later all our windows were gone. $late presses after it came down"
        }
        // A virtual phone without a processor of its own needs longer to tell an app about a finger than Stop may take.
        val isQuick = phone.sorted()[phone.size / 2] <= QUICK
        val sum =
            "Stop, $tries tries, $aside times the word went aside under the finger: $after presses after the finger came down. ${whole.count {
                it <= AT_ONCE
            }} times everything was gone " +
                "within $AT_ONCE ms: ${told(whole)}. This phone alone needed ${told(phone)} to tell us about the finger, we needed ${told(ours)}" +
                if (isQuick) "" else ". It is too slow to judge the $AT_ONCE ms"
        println(sum)
        OurApp.keep("stop", (report + sum).joinToString("\n"))
        assertWithMessage("presses after Stop").that(after).isEqualTo(0)
        // Now and then the virtual phone itself sleeps for half a second before it tells anybody about a finger. Our own part is judged.
        if (isQuick) assertWithMessage(sum).that(ours.max()).isAtMost(AT_ONCE)
    }

    private fun told(millis: List<Long>): String = millis.sorted().let { "${it[it.size / 2]} ms in the middle, ${it.last()} ms at worst" }

    @Test
    fun aFingerOnThePageMakesItWait() {
        val rounds = 10
        val task = task(rounds)
        val s = OurApp.service
        // The title of the page. Nothing happens when somebody presses it.
        val menu = checkNotNull(Gym.page()["tabs.menu"]).box
        Gym.forget()
        OurApp.start(task)
        var after = 0
        var early = 0
        var paused = 0
        val phone = ArrayList<Long>()
        val goesOn = ArrayList<Long>()
        val limit = task.steps.size
        while (OurApp.isBusy && presses() < limit - 6) {
            // It has gone on, and at any moment after that the next finger comes.
            val before = presses()
            val from = SystemClock.uptimeMillis()
            check(Phone.until(60_000) { presses() > before || !OurApp.isBusy }) { "it doesn't go on" }
            goesOn += SystemClock.uptimeMillis() - from
            SystemClock.sleep(dice.nextLong(0, 5_000))
            val watch = Watch(s)
            // A quick phone tells about the finger while it is still down.
            val down = SystemClock.uptimeMillis()
            Phone.tap(Phone.size.x / 2, menu.centerY())
            SystemClock.sleep(3_000)
            watch.end()
            val heard = OurApp.touchedAt
            check(heard >= down) { "it didn't hear the finger, the run ${if (OurApp.isBusy) "goes on" else "is over"}" }
            phone += heard - down
            // Nothing can be done about a press that happens before the phone has told us about the finger. But it is told.
            early += watch.presses.count { it in down..heard }
            after += watch.presses.count { it > heard }
            paused++
            OurApp.choose(OurApp.word(R.string.choice_go_on))
        }
        val r = OurApp.end(task, 200)
        SystemClock.sleep(1_000)
        val pressed = Gym.truth().filter { it.kind == "press" }.map { it.id }
        println(
            "Finger on the page: $paused times, $after presses while it waited, ${pressed.size} presses in the end, $r. This phone needed " +
                "${told(phone)} to tell us about the finger, and $early presses came in that time. Until it went on: ${told(goesOn)}",
        )
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage("presses while it waited").that(after).isEqualTo(0)
        assertWithMessage("every tab once, in the right order").that(pressed).isEqualTo(List(rounds) { tabs }.flatten())
        assertThat(paused).isAtLeast(4)
    }

    private fun presses() = Gym.truth().count { it.kind == "press" }

    @Test
    fun aDarkScreenEndsIt() {
        val task = task(rounds = 40)
        val s = OurApp.service
        repeat(5) { i ->
            OurApp.start(task)
            val before = s.pressed
            check(Phone.until(30_000) { s.pressed > before }) { "the run doesn't press anything" }
            SystemClock.sleep(dice.nextLong(0, 3_000))
            Phone.shell("input keyevent KEYCODE_SLEEP")
            val r = OurApp.end(task)
            val then = s.pressed
            SystemClock.sleep(3_000)
            println("Dark screen $i: ${(r as? RunResult.Stopped)?.reason} after ${then - before} presses, ${s.pressed - then} more, ${s.windowsOnTop} windows")
            assertThat((r as RunResult.Stopped).reason).isEqualTo(StopReason.SCREEN_OFF)
            assertThat(s.pressed).isEqualTo(then)
            assertThat(s.windowsOnTop).isEqualTo(0)
            Phone.shell("input keyevent KEYCODE_WAKEUP")
            Phone.shell("wm dismiss-keyguard")
            Gym.quietPage()
        }
    }

    private companion object {
        const val AT_ONCE = 100L
        const val QUICK = 25L
    }
}
