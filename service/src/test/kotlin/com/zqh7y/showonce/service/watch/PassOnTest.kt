package com.zqh7y.showonce.service.watch

import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowKind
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
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.over.Paper
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.read.AppKinds
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.words.StepWords
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean

/** What the glass catches, the app has to get exactly once. And only what the app got is a step. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class PassOnTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Clock by TestClock() {
        override fun running() = SystemClock.uptimeMillis()
    }
    private val worker = Worker(main) { e -> main.post { throw e } }
    private val overlays = Overlays(service, Paper(service, Ink.LIGHT))
    private val heard = ArrayList<Any>()
    private val mind = WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"))
    private val body = Body(
        main, worker, clock, Phone(service), AppKinds(service.packageManager), ::read, Press(service, main, clock, { true }, { emptySet() }, {}), overlays,
        StepWords(service), Buzz(service, false), ServiceSettings(), {}, { synchronized(heard) { heard += it } },
    )
    private val watcher = Watcher(body, mind) {}

    /** A page with a number that counts the presses, and maybe a time that runs. */
    @Volatile
    private var count = 0

    @Volatile
    private var ticks = false

    /** A message slid in over the button. */
    @Volatile
    private var notice = false

    /** What the button at this place is called. */
    @Volatile
    private var word = "Add"

    /** What the app does when the button is pressed by name. */
    @Volatile
    private var onName: () -> Unit = {}

    @Volatile
    private var byName = 0

    @Volatile
    private var onRead: () -> Unit = {}
    private val lives = ArrayList<AccessibilityNodeInfo>()

    @After
    fun tidy() = worker.quit()

    private fun page(): Screen = screen(APP, title = "Till", width = 720, height = 1280) {
        text("In all: $count", id = "total", box = Box(0, 100, 720, 180))
        if (ticks) text("Since 0:${(clock.running() / 1_000 % 50 + 10)} today", id = "time", box = Box(0, 200, 720, 260))
        button(word, id = "key", box = button)
        if (notice) window(WindowKind.SYSTEM, "com.android.systemui", box = Box(20, 60, 700, 440))
        list(id = "list", box = Box(0, 600, 720, 1280)) { for (k in 0..4) row(id = "row", box = Box(0, 600 + k * 130, 720, 720 + k * 130)) { text("Line $k", id = "line") } }
    }

    private fun read(): Snapshot {
        onRead()
        val s = page()
        val at = clock.running()
        return Snapshot(s, s.nodes.map(::live), at, at, hides = true, late = false, split = false)
    }

    @Suppress("DEPRECATION")
    private fun live(n: Node): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom))
        viewIdResourceName = n.viewId
        text = n.text
        contentDescription = n.description
        isVisibleToUser = n.visible
        isEnabled = n.enabled
        shadowOf(this).setRefreshReturnValue(true)
        shadowOf(this).setOnPerformActionListener { _, _ ->
            byName++
            onName()
            true
        }
        synchronized(lives) { lives += this }
    }

    @Suppress("DEPRECATION")
    private fun event(kind: Int = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) = watcher.event(
        AccessibilityEvent.obtain(kind).apply {
            packageName = APP
            eventTime = clock.running()
        },
    )

    /** Passes time, and waits for the worker. A finger that comes meanwhile is taken by the app with [finger]. */
    private fun pass(millis: Long, finger: (() -> Unit)? = null) = repeat((millis / 10).toInt() + 1) {
        val done = AtomicBoolean()
        worker.now { done.set(true) }
        while (!done.get()) {
            shadowOf(Looper.getMainLooper()).idle()
            if (gestures.size > answered) lands(true).also { finger?.invoke() }
            Thread.sleep(0, 100_000)
        }
        shadowOf(Looper.getMainLooper()).idle()
        ShadowSystemClock.advanceBy(Duration.ofMillis(10))
    }

    private val gestures get() = shadowOf(service).gesturesDispatched
    private var answered = 0

    private fun lands(isDone: Boolean) {
        val g = gestures[answered++]
        if (isDone) g.callback().onCompleted(g.description()) else g.callback().onCancelled(g.description())
    }

    private fun untilFinger() {
        while (gestures.size == answered) {
            shadowOf(Looper.getMainLooper()).idle()
            ShadowSystemClock.advanceBy(Duration.ofMillis(1))
            Thread.sleep(1)
        }
    }

    private fun covered() {
        watcher.start {}
        pass(3_000)
        glass()
    }

    private fun glass() = overlays.views.filterIsInstance<Glass>().single()

    private fun lets() = (glass().layoutParams as LayoutParams).flags and LayoutParams.FLAG_NOT_TOUCHABLE != 0

    private fun touch(x: Int = button.centerX, y: Int = button.centerY, toY: Int = y) {
        val down = clock.running()
        for ((kind, at) in listOf(MotionEvent.ACTION_DOWN to y, MotionEvent.ACTION_MOVE to toY, MotionEvent.ACTION_UP to toY)) {
            val e = MotionEvent.obtain(down, down + 60, kind, x.toFloat(), at.toFloat(), 0)
            glass().onTouchEvent(e)
            e.recycle()
        }
    }

    private fun told() = synchronized(heard) { heard.count { it is Sign.OnGlass } }

    private fun missed() = synchronized(heard) { heard.count { it is Order.Missed } }

    private fun steps(): Int {
        worker.now(watcher::end)
        pass(100)
        return mind.finish().count { it.mark?.name == "Add" }
    }

    /** The page was built anew just before the finger, and nobody has told of it yet. */
    private fun anew(name: String) {
        synchronized(lives) { lives.forEach { shadowOf(it).setRefreshReturnValue(false) } }
        word = name
    }

    @Test
    fun `when something else lies under the finger by now, nothing is pressed and nothing is a step`() {
        covered()
        anew("Delete all")
        touch()
        pass(1_000)
        assertThat(gestures).isEmpty()
        assertThat(byName).isEqualTo(0)
        assertThat(told()).isEqualTo(0)
        assertThat(missed()).isEqualTo(1)

        // The same button on a page that was built anew is still that button.
        anew("Delete all")
        touch()
        pass(1_000)
        assertThat(gestures).isEmpty()
        assertThat(byName).isEqualTo(1)
        assertThat(told()).isEqualTo(1)
        assertThat(missed()).isEqualTo(1)
    }

    /** The glass lies above the message, too. */
    @Test
    fun `a press on a message that slid in goes to the message and never to the button behind it`() {
        covered()
        notice = true
        event()
        pass(500)
        touch()
        pass(1_000)
        assertThat(byName).isEqualTo(0)
        assertThat(gestures).hasSize(1)
        assertThat(told()).isEqualTo(0)
        assertThat(steps()).isEqualTo(0)
    }

    @Test
    fun `quick presses on a button that counts all go by name`() {
        onName = {
            count++
            main.post { event() }
        }
        covered()
        repeat(5) {
            touch()
            pass(150)
        }
        pass(1_000)
        assertThat(gestures).isEmpty()
        assertThat(count).isEqualTo(5)
        assertThat(steps()).isEqualTo(5)
    }

    @Test
    fun `a button that never shows anything is tried with a finger once, and every press counts`() {
        covered()
        repeat(5) {
            touch()
            pass(1_000)
        }
        assertThat(gestures).hasSize(1)
        assertThat(byName).isEqualTo(4)
        assertThat(steps()).isEqualTo(5)
    }

    @Test
    fun `an answer that comes late belongs to the first press, and the second one is another press`() {
        covered()
        touch()
        pass(700)
        var looks = 0
        // While we wait, the server answers the first press.
        onRead = { if (++looks == 3) count++ }
        touch()
        pass(3_000)
        assertThat(gestures).isEmpty()
        assertThat(byName).isEqualTo(2)
        assertThat(steps()).isEqualTo(2)
    }

    @Test
    fun `also on a page where a time runs, the presses before the finger that helped are one`() {
        ticks = true
        covered()
        fun runs(seconds: Int) = repeat(seconds) {
            pass(1_000)
            event()
        }
        runs(4)
        touch()
        runs(5)
        touch()
        pass(3_000) { count++ }
        assertThat(gestures).hasSize(1)
        // From now on a finger does it at once.
        touch()
        pass(1_000) { count++ }
        assertThat(gestures).hasSize(2)
        assertThat(byName).isEqualTo(1)
        worker.now(watcher::end)
        pass(100)
        val steps = mind.finish().filter { it.mark?.name == "Add" }
        assertThat(steps.map { it.byFinger }).containsExactly(true, true)
    }

    @Test
    fun `a finger that was broken off is no step`() {
        covered()
        for (isDone in listOf(false, true)) {
            touch(y = 140)
            untilFinger()
            lands(isDone)
            pass(1_000)
            assertWithMessage("done: $isDone").that(told()).isEqualTo(if (isDone) 1 else 0)
            assertThat(missed()).isEqualTo(1)
        }
    }

    @Test
    fun `after a swipe the list is free until it stands still`() {
        covered()
        for (scrolls in listOf(true, false)) {
            touch(y = 1_100, toY = 700)
            untilFinger()
            if (scrolls) event(AccessibilityEvent.TYPE_VIEW_SCROLLED)
            lands(true)
            pass(150)
            assertWithMessage("scrolls: $scrolls").that(lets()).isEqualTo(scrolls)
            if (scrolls) event(AccessibilityEvent.TYPE_VIEW_SCROLLED)
            pass(150)
            assertThat(lets()).isEqualTo(scrolls)
            pass(200)
            assertThat(lets()).isFalse()
        }
        assertThat(missed()).isEqualTo(0)
    }

    private companion object {
        const val APP = "com.till"
        val button = Box(0, 300, 720, 420)
    }
}
