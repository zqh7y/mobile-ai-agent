package com.zqh7y.showonce.service.run

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.Question
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.Aloud
import com.zqh7y.showonce.service.Body
import com.zqh7y.showonce.service.Buzz
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.Phone
import com.zqh7y.showonce.service.ServiceSettings
import com.zqh7y.showonce.service.TestClock
import com.zqh7y.showonce.service.TestService
import com.zqh7y.showonce.service.Worker
import com.zqh7y.showonce.service.over.BubbleView
import com.zqh7y.showonce.service.over.FrameView
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.over.Paper
import com.zqh7y.showonce.service.over.bubbles
import com.zqh7y.showonce.service.over.button
import com.zqh7y.showonce.service.over.placeOf
import com.zqh7y.showonce.service.over.said
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.read.AppKinds
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.watch.Glass
import com.zqh7y.showonce.service.watch.Sensor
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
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
    private inner class Taxi(
        vararg val buttons: String,
        /** Then the button stands in a list, in the row of this person. */
        @Volatile var owner: String? = null,
        /** On this page there is no button. He writes his password at the very top, above the open keyboard. */
        private val writes: Int? = null,
    ) {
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

        /** On this page there are two buttons with the right name today, and both have a new id. */
        var doubled: Int? = null

        /** Is the app too busy to answer in time, just now? */
        var isBusy: () -> Boolean = { false }

        /** Happens while the worker is reading the page for the how-manieth time. */
        var whenRead: (Int) -> Unit = {}
        private val old = ArrayList<AccessibilityNodeInfo>()
        private var known = backs()

        private fun backs() = shadowOf(service).globalActionsPerformed.size

        private fun next(what: String) {
            done += what
            old.forEach { shadowOf(it).setRefreshReturnValue(false) }
        }

        /** The user pressed it himself. */
        fun byUser(what: String) = synchronized(done) { next(what) }

        private fun page(k: Int, other: Boolean = false, twice: Boolean = false): Screen = screen(APP, title = "Page $k", width = 720, height = 1280) {
            text("Page $k")
            text("Something to read")
            if (k == writes) {
                field(buttons[k], id = "secret", password = true, focused = true, box = FIELD)
                keyboard(KEYS)
            }
            if (k == buttons.size || buttons[k] == BACK || k == writes) return@screen
            val put = { b: ScreenBuilder -> b.button(if (other) OTHER else buttons[k], id = if (other) "x" else "button$k") }
            if (twice) {
                button(buttons[k], id = "one")
                button(buttons[k], id = "two")
                return@screen
            }
            val name = owner
            if (name == null) {
                put(this)
            } else {
                // That is all of them, so nobody has to look further down for somebody else with this name.
                list(id = "people", rows = 1) {
                    row(id = "row") {
                        text(name, id = "name")
                        put(this)
                    }
                }
            }
        }

        /** Where the only button of the page is. */
        fun place(k: Int): Box = page(k).nodes.first { it.clickable }.box

        /** The two buttons nobody can tell apart. */
        val twins get() = page(doubled!!, twice = true).nodes.filter { it.clickable }.map { it.box }

        fun read(): Snapshot {
            val s = pressed.size.let { k -> page(k, other = k == renamed, twice = k == doubled) }
            val live = s.nodes.map(::live)
            whenRead(++reads)
            val at = SystemClock.uptimeMillis()
            return Snapshot(s, live, at, at, hides = false, late = isBusy(), split = false)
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
                if (k == writes) {
                    val mark = MarkMaker.mark(s, s.nodes.indexOfFirst { it.editable }, hash, after = page(k + 1))
                    Step("s$k", StepKind.TYPE, mark, values = StepValues(yourTurn = YourTurnReason.PASSWORD), doer = Doer.USER)
                } else if (name == BACK) {
                    Step("s$k", StepKind.BACK, expected = changes)
                } else {
                    val mark = MarkMaker.mark(s, s.nodes.indexOfFirst { it.text == name }, hash, after = page(k + 1))
                    Step("s$k", StepKind.PRESS, mark, expected = changes, once = name.startsWith("Send") || name.startsWith("Call"))
                }
            },
            salt = "s",
            hasRun = true,
        )
    }

    private inner class Work(
        val app: Taxi,
        speed: Speed = Speed.FAST,
        private val here: ZonedDateTime = TestClock().here(),
        counted: Boolean = true,
        beforeStart: (Runner) -> Unit = {},
        task: Task = app.task,
        val goesOut: (SoFar, () -> Unit) -> Unit = { _, saved -> saved() },
    ) {
        private val clock = object : Clock by TestClock() {
            override fun running() = SystemClock.uptimeMillis()
            override fun here() = this@Work.here
        }
        val overlays = Overlays(service, Paper(service, Ink.LIGHT))
        val worker = Worker(main) { e -> main.post { throw e } }
        val press = Press(service, main, clock, { runner.mayPress }, { emptySet() }, {}, Aloud(service)::isOn)
        val heard = ArrayList<Any>()
        var result: RunResult? = null
        private val body = Body(
            main, worker, clock, Phone(service), AppKinds(service.packageManager), app::read, press, overlays, StepWords(service),
            Buzz(service, false), ServiceSettings(speed = speed), {}, { synchronized(heard) { heard += it } },
        )
        val runner: Runner = Runner(body, RunRequest(task, counted = counted), {}, {}, { far, saved -> goesOut(far, saved) }) { result = it }

        init {
            works += this
            beforeStart(runner)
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

    /** Big apps stumble for a moment again and again. That says nothing about the button, and he isn't asked about it. */
    @Test
    fun `an app that is busy right before every press is asked once more`() {
        val app = Taxi("Open", BACK, "Next", BACK, "Save")
        val w = Work(app)
        var acts = 0
        app.isBusy = { w.heard { it is RunEffect.Act }.let { n -> (n > acts).also { acts = n } } }
        w.pass(60_000)
        assertThat(app.pressed).containsExactly("Open", BACK, "Next", BACK, "Save").inOrder()
        assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.heard { it is RunEvent.Acted && it.how == com.zqh7y.showonce.brain.run.Outcome.CHANGED }).isEqualTo(0)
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

    /** The window that feels fingers is there a moment before the run begins, and the check of the phone takes its time. */
    @Test
    fun `a finger right at the start pauses the run before its first press`() {
        for (soon in listOf(true, false)) {
            val app = Taxi("Open", BACK, "Next", BACK, "Save")
            val w = if (soon) Work(app, beforeStart = { it.touched() }) else Work(app).also { it.runner.touched() }
            w.pass(5_000)
            assertThat(w.heard { it == RunEffect.Paused }).isEqualTo(1)
            assertThat(app.pressed).isEmpty()
            w.goOn()
            w.pass(60_000)
            assertThat(app.pressed).containsExactly("Open", BACK, "Next", BACK, "Save").inOrder()
            assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
        }
    }

    /** Android tells late about the finger that pressed "Do it" in our own app. */
    @Test
    fun `a finger from before the start doesn't pause the run`() {
        for (soon in listOf(true, false)) {
            val app = Taxi("Open", BACK, "Next", BACK, "Save")
            val before = SystemClock.uptimeMillis() - 1
            val w = if (soon) Work(app, beforeStart = { it.touched(before) }) else Work(app).also { it.runner.touched(before) }
            w.pass(60_000)
            assertThat(w.heard { it == RunEffect.Paused }).isEqualTo(0)
            assertThat(app.pressed).containsExactly("Open", BACK, "Next", BACK, "Save").inOrder()
        }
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

    /** The run begins when its sensor is there, which takes a slow phone seconds. Without an end everything after that would be refused. */
    @Test
    fun `Stop before the run has begun is its end, and it never begins`() {
        val app = Taxi("Open", BACK, "Save")
        val w = Work(app, beforeStart = { it.stop() })
        w.pass(5_000) { false }
        assertThat((w.result as RunResult.Stopped).reason).isEqualTo(StopReason.USER)
        assertThat(app.pressed).isEmpty()
        assertThat(w.overlays.count).isEqualTo(0)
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

    /** Half an hour after midnight in New Zealand it is still yesterday in most of the world. */
    @Test
    fun `today is the day where the phone is`() {
        val w = Work(Taxi("Open"), here = ZonedDateTime.of(2027, 1, 1, 0, 30, 0, 0, ZoneId.of("Pacific/Auckland"))).pass(60_000)
        val start = synchronized(w.heard) { w.heard.filterIsInstance<RunEvent.Start>().single() }
        assertThat(start.today).isEqualTo(LocalDate.of(2027, 1, 1))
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

    /** Red means: what you press now is heard. Yellow means: the phone presses. */
    @Test
    fun `is it one of these is asked under the red frame, and the screen stays on`() {
        val app = Taxi("Open", "Next", "Save").apply { doubled = 1 }
        val w = Work(app).pass(60_000) { false }
        assertThat(w.heard { it is RunEffect.Ask && it.question is Question.Which }).isAtLeast(1)
        assertThat(w.sheet()).isNotNull()
        val frame = w.overlays.views.filterIsInstance<FrameView>().single()
        assertThat(frame.kind).isEqualTo(FrameView.Kind.WATCHES)
        assertThat((frame.layoutParams as WindowManager.LayoutParams).flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON).isNotEqualTo(0)
        assertThat(app.twins.map { it.intersect(place(w, w.sheet()!!)) }).containsExactly(null, null)
        val spoken = listOf("1", "2").map { w.overlays.bubbles.single().button(it)?.contentDescription?.toString().orEmpty() }
        assertThat(spoken.toSet()).hasSize(2)
        spoken.forEachIndexed { i, s -> assertThat(s).startsWith("${i + 1}: Next, ") }
        checkNotNull(w.overlays.bubbles.single().button("1")).performClick()
        w.pass(60_000) { app.pressed.size == 2 }
        assertThat(app.pressed).containsExactly("Open", "Next").inOrder()
        assertThat(frame.kind).isEqualTo(FrameView.Kind.WORKS)
    }

    private fun readAloud() = shadowOf(service.getSystemService(AccessibilityManager::class.java)).run {
        setEnabled(true)
        setTouchExplorationEnabled(true)
    }

    /** The app says that its button was pressed. */
    @Suppress("DEPRECATION")
    private fun Work.clicked(name: String) = runner.event(
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_CLICKED).apply {
            packageName = APP
            className = "android.widget.Button"
            eventTime = SystemClock.uptimeMillis()
            text += name
        },
    )

    /** With a screen reader the press goes past the clear window, right to the button. */
    @Test
    fun `a double tap answers the question to press it himself, and a press the app makes itself doesn't`() {
        readAloud()
        val app = Taxi("Open", "Next", "Save").apply { renamed = 1 }
        val w = Work(app)
        w.pass(60_000) { w.sheet() != null }
        assertThat(w.sheet()).isNotNull()
        w.clicked(OTHER)
        w.pass(3_000) { false }
        assertThat(w.heard { it is RunEvent.UserPressed }).isEqualTo(0)
        assertThat(w.sheet()).isNotNull()

        val now = SystemClock.uptimeMillis()
        val touch = MotionEvent.obtain(now, now, MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0)
        w.overlays.views.filterIsInstance<Sensor>().forEach { it.onTouchEvent(touch) }
        w.pass(50) { false }
        w.clicked(OTHER)
        app.byUser(OTHER)
        w.pass(60_000)
        assertThat(w.heard { it is RunEvent.UserPressed }).isEqualTo(1)
        assertThat(app.pressed).containsExactly("Open", OTHER, "Save").inOrder()
        assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `a swipe is the user's turn while the screen is read aloud`() {
        readAloud()
        val app = Taxi("Open", "Save")
        val swipe = Step("up", StepKind.SWIPE, values = StepValues(appPackage = APP, swipe = Swipe.UP, x = 0.9f, y = 0.6f))
        val w = Work(app, task = app.task.let { it.copy(steps = listOf(it.steps[0], swipe, it.steps[1])) }).pass(10_000) { false }
        assertThat(shadowOf(service).gesturesDispatched).isEmpty()
        assertThat(w.overlays.bubbles.single().said().single { "Your turn" in it }).contains("swipe up")
        assertThat(app.pressed).containsExactly("Open")
        w.goOn()
        w.pass(60_000)
        assertThat(app.pressed).containsExactly("Open", "Save").inOrder()
    }

    private fun place(w: Work, v: View): Box = w.overlays.placeOf(v)

    /** The bar has to be below the field here, and there are the keys. */
    @Test
    fun `while he types at the top of the page the bar is between the field and the keys`() {
        val app = Taxi("Open", "Password", writes = 1)
        val w = Work(app).pass(10_000) { false }
        assertThat(w.heard { it is RunEffect.YourTurn }).isEqualTo(1)
        val at = place(w, w.overlays.bubbles.single())
        assertWithMessage("$at on the field").that(at.intersect(FIELD)).isNull()
        assertWithMessage("$at on the keys").that(at.bottom).isAtMost(KEYS)
        w.goOn()
        w.pass(60_000)
        assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
    }

    private fun phone(mode: Int) {
        service.getSystemService(AudioManager::class.java).mode = mode
    }

    @Test
    fun `a call ends the run, also right after a message`() {
        val app = Taxi("Send 1", BACK, "Send 2", BACK, "Send 3")
        val w = Work(app).pass(60_000) { app.pressed.size == 1 }
        phone(AudioManager.MODE_RINGTONE)
        w.pass(60_000)
        assertThat(app.pressed).containsExactly("Send 1")
        assertThat((w.result as RunResult.Stopped).reason).isEqualTo(StopReason.CALL)
    }

    @Test
    fun `nothing is pressed when a call begins while the ring is on the screen`() {
        var times = 0
        for (k in 1..30) {
            val app = Taxi("Open", BACK, "Send")
            var before = -1
            app.whenRead = { n ->
                if (n == k) {
                    before = app.pressed.size
                    phone(AudioManager.MODE_IN_CALL)
                }
            }
            val w = Work(app).pass(60_000)
            phone(AudioManager.MODE_NORMAL)
            if (before < 0 || before == app.buttons.size) break
            assertWithMessage("a call at look $k").that(app.pressed).hasSize(before)
            // The first look only asks whether it can start at all.
            when (val r = w.result) {
                is RunResult.Failed -> assertThat(r.reason).isEqualTo(FailReason.CANT_START)
                else -> assertThat((r as RunResult.Stopped).reason).isEqualTo(StopReason.CALL)
            }
            if (k > 1) times++
        }
        assertThat(times).isAtLeast(3)
    }

    @Test
    fun `a call that the task itself began doesn't end it`() {
        val app = Taxi("Call", BACK, "Next")
        val w = Work(app).pass(60_000) { app.pressed.size == 1 }
        phone(AudioManager.MODE_IN_CALL)
        w.pass(60_000)
        phone(AudioManager.MODE_NORMAL)
        assertThat(app.pressed).containsExactly("Call", BACK, "Next").inOrder()
        assertThat(w.result).isInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `it doesn't count on while a finger lies on the bar, and waits when that finger missed Stop`() {
        val app = Taxi("Send")
        val w = Work(app, counted = false).pass(1_200)
        val bar = checkNotNull(w.bar())
        bar.finger(MotionEvent.ACTION_DOWN, onStop = false)
        w.pass(8_000)
        assertThat(app.pressed).isEmpty()
        assertThat(w.result).isNull()
        bar.finger(MotionEvent.ACTION_UP, onStop = false)
        w.pass(8_000)
        assertThat(app.pressed).isEmpty()
        w.goOn()
        w.pass(60_000)
        assertThat(app.pressed).containsExactly("Send")
    }

    /** The button itself says the same for everybody, so Android's own last look at it finds nothing wrong. */
    @Test
    fun `the row belongs to somebody else when the ring is over, so nothing is pressed`() {
        for (moves in listOf(false, true)) {
            val app = Taxi("Call", owner = "Anna")
            val w = Work(app)
            w.pass(60_000) { w.heard { it is RunEffect.Act } > 0 }
            assertThat(app.pressed).isEmpty()
            if (moves) app.owner = "Boris"
            w.pass(30_000)
            assertThat(app.pressed).isEqualTo(if (moves) emptyList<String>() else listOf("Call"))
        }
    }

    /** The question, when one is open. */
    private fun Work.sheet(): BubbleView? = overlays.bubbles.singleOrNull()?.takeIf { Link.asking.value }

    private fun Work.goOn() {
        checkNotNull(overlays.bubbles.single().button("Go on")).performClick()
    }

    /** The bubble as a finger meets it. Null as long as it has no place on the screen yet. */
    private inner class Bar(val view: BubbleView, val overlays: Overlays) {
        private val stop = checkNotNull(view.button("Stop"))

        fun place(): Pair<Int, Int>? = (view.layoutParams as? WindowManager.LayoutParams)?.let { it.x to it.y }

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

    private fun Work.bar(): Bar? = overlays.bubbles.singleOrNull()?.takeIf { it.isLaidOut && it.width > 0 }?.let { Bar(it, overlays) }

    private companion object {
        val FIELD = Box(20, 60, 700, 150)
        const val KEYS = 760
        const val APP = "com.taxi"
        const val BACK = "(back)"
        const val OTHER = "A new name"
        const val MOMENT = 10L
    }
}
