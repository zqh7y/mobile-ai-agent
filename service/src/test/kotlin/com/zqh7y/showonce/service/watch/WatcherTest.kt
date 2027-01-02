package com.zqh7y.showonce.service.watch

import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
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
import com.zqh7y.showonce.model.StepKind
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

/** What Android tells and what is on the screen, put together in the right order. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class WatcherTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Clock by TestClock() {
        override fun running() = SystemClock.uptimeMillis()
    }
    private val worker = Worker(main) { e -> main.post { throw e } }
    private val overlays = Overlays(service, Paper(service, Ink.LIGHT))
    private val heard = ArrayList<Any>()
    private val mind = WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"))
    private val names = listOf("Ben", "Mia", "Anna", "David", "Olga", "Noa")

    /** Who writes to the user right now, or null for the list of people. */
    @Volatile
    private var open: String? = null

    /** The window is there, and nothing in it. */
    @Volatile
    private var isBare = false

    /** So far the page still has to slide until it is where it belongs. */
    @Volatile
    private var slides = 0

    /** The app takes longer to tell its page than we wait, and then only so many things of it are there. */
    @Volatile
    private var busy: Int? = null

    /** Its buttons can be pressed by name, and say that it was done. */
    @Volatile
    private var saysDone = false

    /** So long it takes to read the page, and how often that was done. */
    @Volatile
    private var slow = 0L

    @Volatile
    private var reads = 0

    /** It hides its presses. */
    @Volatile
    private var hides = false
    private val body = Body(
        main, worker, clock, Phone(service), AppKinds(service.packageManager), ::read, Press(service, main, clock, { true }, { emptySet() }, {}), overlays,
        StepWords(service), Buzz(service, false), ServiceSettings(), {}, { synchronized(heard) { heard += it } },
    )
    private val watcher = Watcher(body, mind) {}

    @After
    fun tidy() = worker.quit()

    private fun page(): Screen = screen(APP, title = "Chats", width = 720, height = 1280) {
        val who = open
        if (isBare) return@screen group {}.let {}
        if (who == null) {
            text("Chats", id = "title")
            list(id = "list") { for (n in names) row(id = "row") { text(n, id = "name").also { text("Hello", id = "last") } } }
        } else {
            text(who, id = "title")
            list(id = "messages") { text("Hello", id = "message") }
            field(hint = "Message", id = "entry")
            button("Send", id = "send", box = Box(560 - slides, 1000, 700 - slides, 1140))
        }
    }

    private fun read(): Snapshot {
        val s = page().let { s -> busy?.let { s.copy(nodes = s.nodes.take(it), cut = true) } ?: s }
        val at = clock.running()
        if (busy != null) ShadowSystemClock.advanceBy(Duration.ofMillis(1_600))
        reads++
        ShadowSystemClock.advanceBy(Duration.ofMillis(slow))
        return Snapshot(s, s.nodes.map(::live), at, clock.running(), hides = hides, late = busy != null, split = false)
    }

    @Suppress("DEPRECATION")
    private fun live(n: Node): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom))
        viewIdResourceName = n.viewId
        text = n.text
        contentDescription = n.description
        if (!saysDone) return@apply
        isVisibleToUser = n.visible
        isEnabled = n.enabled
        shadowOf(this).setRefreshReturnValue(true)
        shadowOf(this).setOnPerformActionListener { _, _ -> true }
    }

    @Suppress("DEPRECATION")
    private fun event(kind: Int, vararg words: String): AccessibilityEvent = AccessibilityEvent.obtain(kind).apply {
        packageName = APP
        className = "android.widget.FrameLayout"
        eventTime = clock.running()
        text += words
    }

    /** Waits until the worker has nothing to do any more at this time, and the main thread too if it is [free]. */
    private fun settle(free: Boolean) {
        val done = AtomicBoolean()
        worker.now { done.set(true) }
        while (!done.get()) {
            if (free) shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(0, 100_000)
        }
        if (free) shadowOf(Looper.getMainLooper()).idle()
    }

    private fun pass(millis: Long, free: Boolean = true) {
        settle(free)
        repeat((millis / 10).toInt()) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(10))
            settle(free)
        }
    }

    private fun finger() {
        val e = MotionEvent.obtain(clock.running(), clock.running(), MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0)
        overlays.views.filterIsInstance<Sensor>().single().onTouchEvent(e)
        e.recycle()
    }

    private fun signs() = synchronized(heard) { heard.filterIsInstance<Sign>() }

    @Test
    fun `a page that is still an empty frame is read again, although nobody tells that it was filled`() {
        isBare = true
        watcher.start {}
        pass(3_000)
        fun isRead() = signs().filterIsInstance<Sign.Seen>().last().screen.nodes.any { it.text == "Mia" }
        assertThat(isRead()).isFalse()
        isBare = false
        pass(1_500)
        assertThat(isRead()).isTrue()

        // From now on it only looks when something changes.
        val looks = signs().filterIsInstance<Sign.Seen>().size
        pass(5_000)
        assertThat(signs().filterIsInstance<Sign.Seen>().size).isAtMost(looks + 1)
        worker.now(watcher::end)
        pass(100)
    }

    @Test
    fun `a page that still slides in is read once more when it is there`() {
        watcher.start {}
        pass(3_000)
        open = "Anna"
        slides = 180
        watcher.event(event(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "Anna"))
        pass(250)
        slides = 0
        fun send() = signs().filterIsInstance<Sign.Seen>().last().screen.nodes.last { it.text == "Send" }.box
        assertThat(send().left).isEqualTo(380)
        pass(1_000)
        assertThat(send().left).isEqualTo(560)
        val looks = signs().filterIsInstance<Sign.Seen>().size
        pass(5_000)
        assertThat(signs().filterIsInstance<Sign.Seen>().size).isAtMost(looks + 1)
        worker.now(watcher::end)
        pass(100)
    }

    @Test
    fun `a press is heard before the page it opened, also when our own main thread is busy for seconds`() {
        for (busy in listOf(0L, 300L, 1_000L, 2_500L, 6_000L)) {
            synchronized(heard) { heard.clear() }
            open = null
            val w = if (busy == 0L) watcher else Watcher(body, WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"))) {}
            w.start {}
            pass(3_000)
            assertThat(signs().filterIsInstance<Sign.Seen>().last().screen.nodes.any { it.text == "Mia" }).isTrue()

            finger()
            pass(80)
            // The app opens the chat and says so. Both messages wait in our own queue while we draw something.
            val click = event(AccessibilityEvent.TYPE_VIEW_CLICKED, "Anna", "Hello")
            open = "Anna"
            val change = event(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
            main.post { w.event(click) }
            main.post { w.event(change) }
            pass(busy, free = false)
            pass(8_000)

            val row = signs().filterIsInstance<Sign.Clicked>().single().node
            assertWithMessage("busy for $busy ms: ${signs().map { it::class.simpleName }}").that(row).isNotNull()
            assertThat(synchronized(heard) { heard.filterIsInstance<Order.Missed>() }).isEmpty()
            assertThat(signs().filterIsInstance<Sign.Seen>().last().screen.nodes.any { it.text == "Send" }).isTrue()
            worker.now(w::end)
            pass(100)
        }
        val step = mind.finish().last()
        assertThat(step.kind).isEqualTo(StepKind.PICK_IN_LIST)
        assertThat(step.mark?.row?.name).isEqualTo("Anna")
    }

    /** A whole touch on the glass over the row of somebody. */
    private fun onGlass(who: String) {
        val s = page()
        val b = s.nodes[s.nodes[s.nodes.indexOfFirst { it.text == who }].parent].box
        val g = overlays.views.filterIsInstance<Glass>().single()
        val down = clock.running()
        for ((kind, at) in listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 60)) {
            val e = MotionEvent.obtain(down, at, kind, b.centerX.toFloat(), b.centerY.toFloat(), 0)
            g.onTouchEvent(e)
            e.recycle()
        }
    }

    private fun covered() {
        hides = true
        watcher.start {}
        pass(3_000)
        assertThat(overlays.views.filterIsInstance<Glass>()).hasSize(1)
    }

    /** Some things on a page say "done" when they are pressed by name, and only a finger moves them. */
    @Test
    fun `two presses on a button that hears only fingers are one`() {
        saysDone = true
        for (helps in listOf(true, false)) {
            synchronized(heard) { heard.clear() }
            open = null
            val m = WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"))
            val w = Watcher(body, m) {}
            hides = true
            w.start {}
            pass(3_000)
            val gestures = shadowOf(service).gesturesDispatched
            val before = gestures.size
            onGlass("Mia")
            pass(900)
            assertThat(gestures).hasSize(before)
            onGlass("Mia")
            while (gestures.size == before) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(1)
            }
            if (helps) {
                open = "Mia"
                w.event(event(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED))
            }
            pass(2_000)
            assertWithMessage("helps: $helps").that(signs().filterIsInstance<Sign.OnGlass>()).hasSize(if (helps) 1 else 2)
            worker.now(w::end)
            pass(100)
            assertWithMessage("helps: $helps").that(m.finish().count { it.mark?.row?.name == "Mia" }).isEqualTo(if (helps) 1 else 2)
        }
    }

    /** A film, a feed, an advert that moves: the page changes all the time. */
    @Test
    fun `a page that never stands still isn't read all the time`() {
        watcher.start {}
        pass(3_000)
        slow = 400
        val before = reads
        val from = clock.running()
        while (clock.running() < from + 20_000) {
            watcher.event(event(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED))
            pass(50)
        }
        assertThat((reads - before) * slow).isIn(1_600L..6_000L)
        worker.now(watcher::end)
        pass(100)
    }

    private fun missed() = synchronized(heard) { heard.count { it is Order.Missed } }

    @Test
    fun `a press in an app that is always busy counts when the same row is still under the finger`() {
        covered()
        busy = Int.MAX_VALUE
        watcher.event(event(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED))
        onGlass("Mia")
        pass(1_000)
        assertThat(signs().filterIsInstance<Sign.OnGlass>()).hasSize(1)
        assertThat(missed()).isEqualTo(0)
        worker.now(watcher::end)
        pass(100)
        assertThat(mind.finish().last().mark?.row?.name).isEqualTo("Mia")
    }

    @Test
    fun `a press on a page that can't be read is only missed when the app doesn't tell it either`() {
        for (isTold in listOf(true, false)) {
            synchronized(heard) { heard.clear() }
            busy = null
            open = null
            hides = true
            val m = WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"))
            val w = Watcher(body, m) {}
            w.start {}
            pass(3_000)
            busy = 2
            w.event(event(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED))
            onGlass("Mia")
            pass(10)
            assertThat(signs().filterIsInstance<Sign.OnGlass>()).isEmpty()
            assertThat(signs().filterIsInstance<Sign.Down>().single().caught).isNotNull()
            if (isTold) w.event(event(AccessibilityEvent.TYPE_VIEW_CLICKED, "Mia", "Hello"))
            busy = null
            open = "Mia"
            w.event(event(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED))
            pass(6_000)
            assertWithMessage("told: $isTold").that(missed()).isEqualTo(if (isTold) 0 else 1)
            worker.now(w::end)
            pass(100)
            assertThat(m.finish().any { it.mark?.row?.name == "Mia" }).isEqualTo(isTold)
        }
    }

    private companion object {
        const val APP = "com.chat"
    }
}
