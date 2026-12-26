package com.zqh7y.showonce.service.watch

import android.graphics.Rect
import android.os.Build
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
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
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
import com.zqh7y.showonce.service.over.BubbleView
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.over.Paper
import com.zqh7y.showonce.service.over.bubbles
import com.zqh7y.showonce.service.over.placeOf
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.read.AppKinds
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.words.StepWords
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/** The bubble goes out of the way of what the user wants to press or write in, and doesn't jump about. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = DotWayTest.SMALL)
class DotWayTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Clock by TestClock() {
        override fun running() = SystemClock.uptimeMillis()
    }
    private val worker = Worker(main) { e -> main.post { throw e } }
    private val overlays by lazy { Overlays(service, Paper(service, Ink.LIGHT)) }
    private val heard = CopyOnWriteArrayList<Any>()
    private val mind = WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"))
    private val body by lazy {
        val press = Press(service, main, clock, { true }, { emptySet() }, {})
        Body(
            main, worker, clock, Phone(service), AppKinds(service.packageManager), ::read, press, overlays, StepWords(service), Buzz(service, false),
            ServiceSettings(), {}, { heard += it },
        )
    }
    private val watcher by lazy { Watcher(body, mind) {} }

    /** What the app shows right now. */
    @Volatile
    private var page: () -> Screen = ::people

    /** Every place the dot had, one after the other. */
    private val places = ArrayList<Box>()

    @After
    fun tidy() {
        worker.quit()
        RuntimeEnvironment.setFontScale(1f)
    }

    // ---- The app below ----------------------------------------------------------------------------------------------

    private val metrics get() = service.resources.displayMetrics
    private fun dp(n: Number) = (n.toFloat() * metrics.density).toInt()
    private val area by lazy { overlays.area() }
    private val wide get() = area.right
    private var rtl = false
    private var letters = 1f

    /** In dp from the side where a line begins, and in pixels from the top. */
    private fun box(from: Int, to: Int, top: Int, bottom: Int) =
        if (rtl) Box(wide - dp(to), top, wide - dp(from), bottom) else Box(dp(from), top, dp(to), bottom)

    private val across get() = (wide / metrics.density).toInt()

    private fun app(build: ScreenBuilder.() -> Unit) = screen(APP, title = "Chat", width = wide, height = area.bottom, rtl = rtl, build = build)

    private fun ScreenBuilder.toolbar() {
        icon("Back", box = box(4, 52, area.top + dp(4), area.top + dp(52)))
        icon("Call", box = box(across - 52, across - 4, area.top + dp(4), area.top + dp(52)))
    }

    private fun people() = app {
        toolbar()
        text("Nobody has written yet", box = box(16, 200, area.top + dp(120), area.top + dp(150)))
    }

    private val keys get() = area.bottom - minOf(dp(282), area.height * 6 / 10)

    /** As in the practice app: "Send" ends 16 dp from the side and 12 dp above the keyboard. */
    private fun chat(isOpen: Boolean) = app {
        val end = (if (isOpen) keys else area.bottom) - dp(12)
        val high = dp(if (letters > 1f) 84 else 48)
        val send = if (letters > 1f) 116 else 68
        toolbar()
        text("Where are you?", box = box(32, 200, area.top + dp(70), area.top + dp(90)))
        icon("Attach", box = box(16, 64, end - high, end))
        field("Message", id = "entry", box = box(72, across - send - 24, end - high, end))
        button("Send", id = "send", box = box(across - 16 - send, across - 16, end - high, end))
        if (isOpen) keyboard(keys)
    }

    private fun read(): Snapshot {
        val s = page()
        val now = clock.running()
        return Snapshot(s, s.nodes.map(::live), now, now, hides = false, late = false, split = false)
    }

    @Suppress("DEPRECATION")
    private fun live(n: Node): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom))
        viewIdResourceName = n.viewId
        text = n.text
    }

    // ---- What happens -----------------------------------------------------------------------------------------------

    private fun settle() {
        val done = AtomicBoolean()
        worker.now { done.set(true) }
        while (!done.get()) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(0, 100_000)
        }
        shadowOf(Looper.getMainLooper()).idle()
        if (overlays.views.any { it is BubbleView }) place().let { if (it != places.lastOrNull()) places += it }
    }

    private fun pass(millis: Long) = repeat((millis / 10).toInt()) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(10))
        settle()
    }

    private fun begins() {
        watcher.start {}
        pass(1_000)
        overlays.watching(1, {}, {}, {})
        pass(1_000)
        places.clear()
        places += place()
    }

    @Suppress("DEPRECATION")
    private fun changes(to: () -> Screen, kind: Int = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
        page = to
        val e = AccessibilityEvent.obtain(kind).apply {
            packageName = APP
            className = "android.widget.FrameLayout"
            eventTime = clock.running()
        }
        watcher.event(e)
    }

    private fun finger() {
        val e = MotionEvent.obtain(clock.running(), clock.running(), MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0)
        overlays.views.filterIsInstance<Sensor>().single().onTouchEvent(e)
        e.recycle()
    }

    /** A finger that opens another page. */
    private fun opens(next: () -> Screen) {
        finger()
        pass(100)
        changes(next, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        pass(2_500)
    }

    private val dot get() = overlays.bubbles.single()

    /** Where it lies on the glass of the phone. Android counts from below the status bar when a window doesn't ask for the whole screen. */
    @Suppress("DEPRECATION")
    private fun place(): Box {
        val p = dot.layoutParams as LayoutParams
        val whole = if (Build.VERSION.SDK_INT >= 30) p.fitInsetsTypes == 0 else p.flags and LayoutParams.FLAG_LAYOUT_IN_SCREEN != 0
        val (x, y) = if (whole) 0 to 0 else area.left to area.top
        val at = overlays.placeOf(dot)
        return Box(p.x + x, p.y + y, p.x + x + at.width, p.y + y + at.height)
    }

    private fun drag(to: Box) {
        val from = place()
        fun touch(action: Int, part: Int) {
            val x = from.centerX + (to.centerX - from.centerX) * part / 10f
            val y = from.centerY + (to.centerY - from.centerY) * part / 10f
            val e = MotionEvent.obtain(clock.running(), clock.running(), action, x, y, 0)
            dot.dispatchTouchEvent(e)
            e.recycle()
            pass(20)
        }
        touch(MotionEvent.ACTION_DOWN, 0)
        for (i in 1..10) touch(MotionEvent.ACTION_MOVE, i)
        touch(MotionEvent.ACTION_UP, 10)
        places.clear()
        places += place()
    }

    // ---- What has to be true ----------------------------------------------------------------------------------------

    private fun under(): List<String> = page().nodes.filter { (it.clickable || it.editable) && it.box.intersect(place()) != null }
        .map { "${it.text ?: it.description ?: it.hint} ${it.box}" }

    private fun assertFree() {
        assertWithMessage("under the dot at ${place()}").that(under()).isEmpty()
        assertInside()
    }

    private fun assertInside() {
        val end = page().keyboard?.box?.top ?: area.bottom
        val room = Box(area.left, area.top, area.right, end)
        assertWithMessage("the dot ${place()} in $room").that(room.contains(place())).isTrue()
    }

    private fun moves() = places.size - 1

    /** The user presses the field, the keyboard comes, and "Send" goes up with it. */
    private fun writes(isLow: Boolean = false) {
        page = { chat(false) }
        begins()
        // He has put it just where "Send" and the field will be.
        if (isLow) drag(Box(wide / 2 - dp(40), keys - dp(60), wide / 2 + dp(40), keys - dp(12)))
        assertFree()
        opens { chat(true) }
    }

    @Test
    fun `on a small phone Send is free when the keyboard is open`() {
        writes(isLow = true)
        assertFree()
        assertThat(moves()).isEqualTo(1)
        // Nothing of this is a step.
        assertThat(heard.filterIsInstance<Sign.Clicked>()).isEmpty()
        assertThat(mind.steps.map { it.kind }.toSet()).isEqualTo(setOf(StepKind.OPEN_APP))
        // The keyboard goes, and the dot doesn't jump after it.
        opens { chat(false) }
        assertFree()
        assertThat(moves()).isEqualTo(1)
    }

    @Test
    @Config(sdk = [28], qualifiers = "w411dp-h914dp-420dpi")
    fun `on a usual phone the dot stays where it is, nothing is under it`() {
        writes()
        assertFree()
        assertThat(moves()).isEqualTo(0)
    }

    /** From here the dot has to go up, whatever the size of the phone. */
    @Test
    @Config(sdk = [28], qualifiers = "w411dp-h914dp-420dpi")
    fun `on a usual phone the dot that lay at the bottom doesn't stop on Send`() {
        page = ::people
        begins()
        drag(Box(wide - dp(68), area.bottom - dp(56), wide - dp(12), area.bottom))
        opens { chat(true) }
        assertFree()
        assertThat(moves()).isEqualTo(1)
    }

    @Test
    @Config(sdk = [28], qualifiers = "w569dp-h320dp-land-360dpi")
    fun `in landscape both edges are full, and it finds the free place between them`() {
        writes()
        assertFree()
        assertThat(moves()).isAtMost(1)
    }

    @Test
    fun `from right to left Send is on the left, where the user has put the dot`() {
        rtl = true
        page = { chat(false) }
        begins()
        drag(Box(dp(12), dp(300), dp(68), dp(356)))
        opens { chat(true) }
        assertFree()
        assertThat(moves()).isEqualTo(1)
        assertThat(place().centerX).isLessThan(wide / 2)
    }

    @Test
    fun `with letters of 200 percent Send is bigger, and free`() {
        RuntimeEnvironment.setFontScale(2f)
        letters = 2f
        writes(isLow = true)
        assertFree()
        assertThat(moves()).isEqualTo(1)
    }

    /** Four equal buttons in cards. The second one is where the dot always begins. */
    private fun sends() = app {
        toolbar()
        for (i in 0..3) button("Send", box = box(across - 104, across - 28, area.top + dp(110 + i * 110), area.top + dp(158 + i * 110)))
        for (i in 0..3) text("Card $i", box = box(16, 150, area.top + dp(110 + i * 110), area.top + dp(158 + i * 110)))
    }

    @Test
    fun `without a keyboard it doesn't lie on a button either, from the first moment and on the next page`() {
        page = ::sends
        begins()
        assertFree()
        opens(::people)
        drag(Box(wide - dp(68), area.top + dp(215), wide - dp(12), area.top + dp(271)))
        opens(::sends)
        assertFree()
        assertThat(moves()).isEqualTo(1)
    }

    /** Rows from the top to the bottom, and one button over them. */
    private fun rows(button: Box?) = app {
        list {
            for (i in 0 until 12) row(box = Box(0, area.top + dp(48 * i), wide, minOf(area.bottom, area.top + dp(48 * i + 48)))) { text("Name $i") }
        }
        if (button != null) button("Send", box = button)
    }

    @Test
    fun `when nothing is free it rather lies on a row than on a button`() {
        page = { rows(null) }
        begins()
        // Rows everywhere, so moving would help nobody.
        assertThat(moves()).isEqualTo(0)
        val at = place()
        opens { rows(at) }
        assertInside()
        assertThat(place().intersect(at)).isNull()
        assertThat(moves()).isEqualTo(1)
    }

    @Test
    fun `where the user puts it, it stays, as long as nothing is under it`() {
        page = { chat(false) }
        begins()
        val his = Box(dp(130), area.top + dp(110), dp(186), area.top + dp(166))
        drag(his)
        val at = place()
        opens(::people)
        opens { chat(true) }
        assertThat(place()).isEqualTo(at)
        assertThat(moves()).isEqualTo(0)
    }

    @Test
    fun `it doesn't run away from the place where the user has just put it`() {
        page = ::sends
        begins()
        val button = page().nodes.first { it.text == "Send" }.box
        drag(Box(button.left, button.top, button.left + place().width, button.top + place().height))
        changes(::sends)
        pass(2_000)
        assertThat(moves()).isEqualTo(0)
        // On the next page it does.
        opens(::sends)
        assertFree()
    }

    @Test
    fun `a page that changes all the time by itself moves it only once`() {
        page = ::people
        begins()
        repeat(12) { i ->
            val top = place().top
            changes({ app { if (i % 2 == 0) button("Ad", box = box(across - 90, across, top, top + dp(50))) else toolbar() } })
            pass(500)
        }
        assertThat(moves()).isEqualTo(1)
    }

    @Test
    fun `it stands still while a finger may be on the screen`() {
        page = ::people
        begins()
        finger()
        changes(::sends)
        drag(Box(wide - dp(68), area.top + dp(215), wide - dp(12), area.top + dp(271)))
        changes({ chat(true) })
        repeat(20) {
            finger()
            changes({ chat(true) })
            pass(100)
            assertThat(moves()).isEqualTo(0)
        }
        pass(2_000)
        assertFree()
        assertThat(moves()).isEqualTo(1)
    }

    /** On Android 13 it stuck in the bar at the bottom. */
    @Test
    @Config(sdk = [28], qualifiers = "w411dp-h914dp-420dpi")
    fun `it comes back onto the screen when the phone is turned`() {
        page = { app { } }
        begins()
        drag(Box(wide / 2, area.bottom - dp(60), wide / 2 + dp(56), area.bottom - dp(4)))
        RuntimeEnvironment.setQualifiers("+w914dp-h411dp-land")
        val now = overlays.area()
        changes({ app { } })
        pass(2_000)
        assertWithMessage("${place()} in $now").that(now.contains(place())).isTrue()
    }

    /** On Android 13 it ended 128 pixels too early, and the message field was in between. */
    @Test
    fun `the glass ends where the keyboard begins, wherever Android lets it start`() {
        val hiding = Watcher(body, WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"), way = Way.GLASS)) {}
        page = { chat(true) }
        hiding.start {}
        pass(1_500)
        val glass = overlays.views.filterIsInstance<Glass>().single()
        val at = IntArray(2).also(glass::getLocationOnScreen)
        assertThat(glass.isLaidOut).isTrue()
        assertThat(at[1] + (glass.layoutParams as LayoutParams).height).isEqualTo(keys)
    }

    /** Android's list of windows was late once, and for ten seconds nothing told us. */
    @Test
    fun `an app that comes a moment after the first look gets its glass, also when nothing tells of it`() {
        val hiding = Watcher(body, WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"), way = Way.GLASS)) {}
        page = { screen("com.android.systemui", width = wide, height = area.bottom) { text("Home") } }
        hiding.start {}
        pass(400)
        assertThat(overlays.views.filterIsInstance<Glass>()).isEmpty()
        page = ::people
        pass(2_000)
        assertThat(overlays.views.filterIsInstance<Glass>()).hasSize(1)
    }

    /** Up to Android 11 it was as much too low as the status bar is high, and so it lay on the keyboard. */
    @Test
    @Config(sdk = [28, 36], qualifiers = SMALL)
    @Suppress("DEPRECATION")
    fun `its place is counted from the corner of the screen`() {
        overlays.watching(1, {}, {}, {})
        for (view in overlays.views.filter { it is BubbleView || it is android.widget.TextView }) {
            val p = view.layoutParams as LayoutParams
            if (Build.VERSION.SDK_INT >= 30) {
                assertThat(p.fitInsetsTypes).isEqualTo(0)
            } else {
                assertThat(p.flags and LayoutParams.FLAG_LAYOUT_IN_SCREEN).isNotEqualTo(0)
            }
        }
    }

    companion object {
        const val APP = "com.chat"

        /** 720 x 1280 pixels, the phone on which nobody could press "Send". */
        const val SMALL = "w320dp-h569dp-360dpi"
    }
}
