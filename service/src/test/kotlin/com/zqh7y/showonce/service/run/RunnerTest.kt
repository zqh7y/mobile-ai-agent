package com.zqh7y.showonce.service.run

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.Body
import com.zqh7y.showonce.service.Buzz
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.service.Phone
import com.zqh7y.showonce.service.ServiceSettings
import com.zqh7y.showonce.service.TestClock
import com.zqh7y.showonce.service.TestService
import com.zqh7y.showonce.service.Worker
import com.zqh7y.showonce.service.over.BarView
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.over.Paper
import com.zqh7y.showonce.service.over.SheetView
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.read.AppKinds
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.watch.Glass
import com.zqh7y.showonce.service.words.StepWords
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

/** Whole runs in front of a made-up app: what is really pressed, and that the user always wins. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class RunnerTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val main = Handler(Looper.getMainLooper())
    private val hash = WordHash("s")
    private val works = ArrayList<Work>()

    @Before
    fun install() {
        val taxi = ComponentName(APP, "$APP.Main")
        val icon = IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        shadowOf(service.packageManager).apply {
            addActivityIfNotPresent(taxi)
            addIntentFilterForActivity(taxi, icon)
        }
    }

    @After
    fun tidy() = works.forEach { it.worker.quit() }

    /** An app with one button on every page. Pressing it leads to the next page. A page with [BACK] has none, there it goes back. */
    private inner class Taxi(vararg val buttons: String) {
        private val done = ArrayList<String>()

        /** What was really done to this app, in its order. */
        val pressed: List<String>
            get() = synchronized(done) {
                while (backs() > known) {
                    known++
                    next(BACK)
                }
                done.toList()
            }

        @Volatile
        var reads = 0

        /** Since the show this button has another name and another id. */
        var renamed: Int? = null

        /** Happens while the worker is reading the page for the how-manieth time. */
        var whenRead: (Int) -> Unit = {}
        private val old = ArrayList<AccessibilityNodeInfo>()
        private var known = backs()

        private fun backs() = shadowOf(service).globalActionsPerformed.size

        private fun next(what: String) {
            done += what
            old.forEach { shadowOf(it).setRefreshReturnValue(false) }
        }

        private fun page(k: Int, other: Boolean = false): Screen = screen(APP, title = "Page $k", width = 720, height = 1280) {
            text("Page $k")
            text("Something to read")
            if (k < buttons.size && buttons[k] != BACK) button(if (other) OTHER else buttons[k], id = if (other) "x" else "button$k")
        }

        /** Where the only button of the page is. */
        fun place(k: Int): Box = page(k).nodes.first { it.clickable }.box

        fun read(): Snapshot {
            val s = pressed.size.let { k -> page(k, other = k == renamed) }
            val live = s.nodes.map(::live)
            whenRead(++reads)
            val at = SystemClock.uptimeMillis()
            return Snapshot(s, live, at, at, hides = false, late = false, split = false)
        }

        @Suppress("DEPRECATION")
        private fun live(n: Node): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
            setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom))
            isVisibleToUser = n.visible
            isEnabled = n.enabled
            isClickable = n.clickable
            viewIdResourceName = n.viewId
            text = n.text
            contentDescription = n.description
            shadowOf(this).setRefreshReturnValue(true)
            shadowOf(this).setOnPerformActionListener { _, _ ->
                synchronized(done) { next("${n.text}") }
                true
            }
            old += this
        }

        val task = Task(
            "t",
            "Taxi",
            buttons.mapIndexed { k, name ->
                val s = page(k)
                val changes = Expected(newScreen = true, anyChange = true)
                if (name == BACK) {
                    Step("s$k", StepKind.BACK, expected = changes)
                } else {
                    val mark = MarkMaker.mark(s, s.nodes.indexOfFirst { it.text == name }, hash, after = page(k + 1))
                    Step("s$k", StepKind.PRESS, mark, expected = changes, once = name.startsWith("Send"))
                }
            },
            salt = "s",
            hasRun = true,
        )
    }

    private inner class Work(val app: Taxi, speed: Speed = Speed.FAST, val goesOut: (SoFar, () -> Unit) -> Unit = { _, saved -> saved() }) {
        private val clock = object : Clock by TestClock() {
            override fun running() = SystemClock.uptimeMillis()
        }
        val overlays = Overlays(service, Paper(service, Ink.LIGHT))
        val worker = Worker(main) { e -> main.post { throw e } }
        val press = Press(service, main, clock, { runner.mayPress }, { emptySet() }, {})
        val heard = ArrayList<Any>()
        var result: RunResult? = null
        private val body = Body(
            main, worker, clock, Phone(service), AppKinds(service.packageManager), app::read, press, overlays, StepWords(service),
            Buzz(service, false), ServiceSettings(speed = speed), {}, { synchronized(heard) { heard += it } },
        )
        val runner: Runner = Runner(body, RunRequest(app.task, counted = true), {}, {}, { far, saved -> goesOut(far, saved) }) { result = it }

        init {
            works += this
            runner.start()
        }

        /** Lets time pass. Both threads get their turn in small steps, so that it is always the same story. */
        fun pass(millis: Long, until: () -> Boolean = { result != null }): Work {
            var rest = millis
            settle()
            while (rest > 0 && !until()) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(MOMENT))
                settle()
                rest -= MOMENT
            }
            return this
        }

        /** Waits until both threads have nothing to do any more at this time. */
        private fun settle() {
            val done = AtomicBoolean()
            var waited = 0
            worker.now { done.set(true) }
            while (!done.get()) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(0, 100_000)
                // Stop throws away everything that waits, this too.
                if (++waited % 50 == 0) worker.now { done.set(true) }
            }
            shadowOf(Looper.getMainLooper()).idle()
        }

        fun heard(what: (Any) -> Boolean) = synchronized(heard) { heard.count(what) }
    }

    /** From the worker: something happens on the main thread at this very moment, like a finger. */
    private fun meanwhile(what: () -> Unit) {
        val done = CountDownLatch(1)
        main.post {
            what()
            done.countDown()
        }
        done.await()
    }

    @Test
    fun `presses one button after the other, and nothing stays on the screen`() {
        val app = Taxi("Open", BACK, "Next", BACK, "Save")
        val w = Work(app).pass(60_000)
        assertThat(app.pressed).containsExactly("Open", BACK, "Next", BACK, "Save").inOrder()
        assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.result?.steps).isEqualTo(5)
        assertThat(w.overlays.count).isEqualTo(0)
    }

    @Test
    fun `a finger that comes down while the page is read is heard before anything is pressed`() {
        // The user puts a finger on the screen at every possible look.
        var pauses = 0
        for (k in 1..60) {
            val app = Taxi("Open", BACK, "Next", BACK, "Save")
            lateinit var w: Work
            var before = -1
            app.whenRead = { n ->
                if (n == k) {
                    meanwhile {
                        before = app.pressed.size
                        w.runner.touched()
                    }
                }
            }
            w = Work(app)
            w.pass(4_000) { w.result != null || w.heard { it == RunEffect.Paused } > 0 }
            if (before < 0) break
            if (w.result != null) continue
            w.pass(5_000)
            assertWithMessage("finger at look $k").that(app.pressed).hasSize(before)
            pauses++
            // "Go on": the rest is done, everything exactly once.
            w.goOn()
            w.pass(60_000)
            assertWithMessage("after the finger at look $k").that(app.pressed).containsExactly("Open", BACK, "Next", BACK, "Save").inOrder()
            assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
        }
        assertThat(pauses).isAtLeast(5)
    }

    @Test
    fun `nothing is pressed after Stop, whenever it comes`() {
        var stops = 0
        for (k in 1..60) {
            val app = Taxi("Open", BACK, "Next", BACK, "Save")
            lateinit var w: Work
            var before = -1
            app.whenRead = { n ->
                if (n == k) {
                    meanwhile {
                        before = app.pressed.size
                        w.runner.stop()
                        assertWithMessage("our own things after Stop").that(w.overlays.count).isEqualTo(0)
                    }
                }
            }
            w = Work(app)
            w.pass(60_000)
            if (before < 0) break
            w.pass(5_000) { false }
            assertWithMessage("Stop at look $k").that(app.pressed).hasSize(before)
            // Whoever presses Stop when everything is done already hears the truth.
            if (before < app.buttons.size) assertThat((w.result as RunResult.Stopped).reason).isEqualTo(StopReason.USER)
            assertThat(w.overlays.count).isEqualTo(0)
            stops++
        }
        assertThat(stops).isAtLeast(5)
    }

    @Test
    fun `nothing is pressed after Stop, also between two looks`() {
        for (speed in Speed.entries) {
            var at = 0L
            while (true) {
                val app = Taxi("Open", BACK, "Next", BACK, "Save")
                val w = Work(app, speed).pass(at)
                if (w.result != null) break
                val before = app.pressed.size
                w.runner.stop()
                w.pass(10_000) { false }
                assertWithMessage("$speed, Stop after $at ms").that(app.pressed).hasSize(before)
                assertThat((w.result as RunResult.Stopped).reason).isEqualTo(StopReason.USER)
                assertThat(w.overlays.count).isEqualTo(0)
                at += 90
            }
            assertThat(at).isGreaterThan(400)
        }
    }

    @Test
    fun `nothing is pressed while a finger lies on our own bar`() {
        for (onStop in listOf(true, false)) {
            var times = 0
            for (k in 1..60) {
                val app = Taxi("Open", BACK, "Next", BACK, "Save")
                lateinit var w: Work
                var before = -1
                var bar: Bar? = null
                app.whenRead = { n ->
                    if (n == k) {
                        meanwhile {
                            before = app.pressed.size
                            bar = w.bar()?.also { it.finger(MotionEvent.ACTION_DOWN, onStop) }
                        }
                    }
                }
                w = Work(app)
                w.pass(4_000)
                if (before < 0) break
                val b = bar
                // Not on the screen yet, or everything is done already.
                if (b == null || before == app.buttons.size) continue
                val place = b.place()
                assertWithMessage("a finger on the bar at look $k").that(app.pressed).hasSize(before)
                // Whoever aims at "Stop" doesn't want it to jump away.
                assertWithMessage("where the bar is, look $k").that(w.bar()?.place()).isEqualTo(place)
                assertWithMessage("questions, look $k").that(w.heard { it is RunEffect.Ask }).isEqualTo(0)
                b.finger(MotionEvent.ACTION_UP, onStop)
                w.pass(5_000)
                assertWithMessage("the finger is gone again, look $k").that(app.pressed).hasSize(before)
                if (onStop) {
                    assertThat((w.result as RunResult.Stopped).reason).isEqualTo(StopReason.USER)
                } else {
                    // Next to the word. It waits, so that the user can press it in peace.
                    assertThat(w.result).isNull()
                    w.goOn()
                    w.pass(60_000)
                    assertThat(app.pressed).containsExactly("Open", BACK, "Next", BACK, "Save").inOrder()
                    assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
                }
                times++
            }
            assertWithMessage("on Stop: $onStop").that(times).isAtLeast(5)
        }
    }

    @Test
    fun `a finger that Android takes away from our bar makes it wait`() {
        val app = Taxi("Open", BACK, "Next", BACK, "Save")
        val w = Work(app).pass(4_000) { app.pressed.size == 2 }
        val bar = checkNotNull(w.bar())
        bar.finger(MotionEvent.ACTION_DOWN, onStop = true)
        bar.finger(MotionEvent.ACTION_CANCEL, onStop = true)
        val before = app.pressed.size
        w.pass(5_000)
        assertThat(app.pressed).hasSize(before)
        assertThat(w.result).isNull()
        w.goOn()
        w.pass(60_000)
        assertThat(app.pressed).containsExactly("Open", BACK, "Next", BACK, "Save").inOrder()
    }

    @Test
    fun `a message waits until it is written down, but not for ever`() {
        val app = Taxi("Open", "Send")
        val notes = ArrayList<Pair<SoFar, Int>>()
        var saved: (() -> Unit)? = null
        val w = Work(app) { far, done ->
            notes += far to app.pressed.size
            saved = done
            done()
        }
        w.pass(60_000)
        assertThat(app.pressed).containsExactly("Open", "Send").inOrder()
        // Before "Send" was pressed, it was written down that it is about to go out.
        assertThat(notes.first().first.sent).containsExactly("s1")
        assertThat(notes.first().second).isEqualTo(1)
        assertThat(saved).isNotNull()

        // A phone that can't save doesn't keep anybody from working.
        val full = Taxi("Open", "Send")
        val x = Work(full) { _, _ -> }.pass(60_000)
        assertThat(full.pressed).containsExactly("Open", "Send").inOrder()
        assertThat(x.result).isInstanceOf(RunResult.Done::class.java)
    }

    /** The red frame and the question are a promise: whoever presses now is heard. */
    @Test
    fun `a question comes when the app can hear the answer, and not before`() {
        val app = Taxi("Open", "Next", "Save").apply { renamed = 1 }
        val w = Work(app)
        var early = 0
        while (w.sheet() == null && early < 60_000) {
            w.pass(MOMENT) { false }
            early += MOMENT.toInt()
        }
        assertThat(w.heard { it is RunEffect.Ask }).isEqualTo(1)
        val glass = w.overlays.views.filterIsInstance<Glass>().single()
        assertThat(glass.isLaidOut).isTrue()
        // He presses the right one himself, and it goes on.
        val at = app.place(1)
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val now = SystemClock.uptimeMillis()
            glass.dispatchTouchEvent(MotionEvent.obtain(now, now, action, at.centerX.toFloat(), at.centerY.toFloat(), 0))
        }
        w.pass(60_000)
        assertThat(app.pressed).containsExactly("Open", OTHER, "Save").inOrder()
        assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.heard { it is RunEffect.Ask }).isEqualTo(1)
        assertThat(w.overlays.count).isEqualTo(0)
    }

    private fun Work.sheet(): SheetView? = overlays.views.filterIsInstance<SheetView>().singleOrNull()

    private fun View.all(): List<View> = listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()

    private fun Work.goOn() {
        overlays.views.flatMap { it.all() }.filterIsInstance<TextView>().first { it.text.toString() == "Go on" }.performClick()
    }

    /** The yellow bar as a finger meets it. Null as long as it has no place on the screen yet. */
    private inner class Bar(val view: BarView, val overlays: Overlays) {
        private val stop = view.all().filterIsInstance<TextView>().first { it.text.toString() == "Stop" }

        fun place(): Int? = (view.layoutParams as? WindowManager.LayoutParams)?.gravity

        fun finger(action: Int, onStop: Boolean) {
            var x = if (onStop) stop.width / 2f else 1f
            var y = if (onStop) stop.height / 2f else 1f
            var v: View = stop
            while (onStop && v !== view) {
                x += v.left
                y += v.top
                v = v.parent as View
            }
            val now = SystemClock.uptimeMillis()
            view.dispatchTouchEvent(MotionEvent.obtain(now, now, action, x, y, 0))
        }
    }

    private fun Work.bar(): Bar? = overlays.views.filterIsInstance<BarView>().singleOrNull()?.takeIf { it.isLaidOut && it.width > 0 }?.let { Bar(it, overlays) }

    private companion object {
        const val APP = "com.taxi"
        const val BACK = "(back)"
        const val OTHER = "A new name"
        const val MOMENT = 10L
    }
}
