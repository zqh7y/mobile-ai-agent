package com.zqh7y.showonce.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Rect
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.over.BubbleView
import com.zqh7y.showonce.service.over.TimeAnswer
import com.zqh7y.showonce.service.read.ScreenReader
import com.zqh7y.showonce.service.watch.Sensor
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowWindowManagerImpl
import org.robolectric.util.ReflectionHelpers
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The real service with everything it is made of, in front of made-up windows. On Android 9, because Robolectric knows no
 * windows with something in them on newer ones.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h640dp-xhdpi")
class ShowOnceServiceTest {
    private val service = Robolectric.buildService(ShowOnceService::class.java).create().get()
    private var shown: Shown? = null
    private var ran: RunResult? = null

    /** What was pressed by its name, in its order. */
    private val pressed = ArrayList<String>()

    /** Every finger of the app: how far down it was, and where the bubble lay in this moment. */
    private val fingers = ArrayList<Pair<Box, Box?>>()
    private var answered = 0

    init {
        Link.host = object : Host {
            override fun settings() = ServiceSettings(speed = Speed.FAST, vibrate = false)
            override fun texts(): Context = service
            override fun shown(r: Shown) {
                shown = r
            }

            override fun ran(request: RunRequest, r: RunResult) {
                ran = r
            }

            override fun learned(t: Task) = Unit
            override fun goesOut(far: SoFar, saved: () -> Unit) = saved()
            override fun hides(packageName: String) = Unit
        }
        // Robolectric doesn't give the app the permission its notification needs. The frame is there without it, too.
        shadowOf(service.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        // Only Android itself may call it.
        ReflectionHelpers.callInstanceMethod<Unit>(service, "onServiceConnected")
    }

    private val worker = ReflectionHelpers.getField<Worker>(service, "worker")

    @After
    fun tidy() {
        service.onUnbind(null)
        Link.host = null
    }

    // ---- What is on the screen --------------------------------------------------------------------------------------

    @Suppress("DEPRECATION")
    private fun node(text: String?, box: Rect, button: Boolean, id: String?): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        packageName = APP
        className = if (button) "android.widget.Button" else "android.widget.TextView"
        this.text = text
        viewIdResourceName = id?.let { "$APP:id/$it" }
        isVisibleToUser = true
        isEnabled = true
        isClickable = button
        setBoundsInScreen(box)
        shadowOf(this).setRefreshReturnValue(true)
        shadowOf(this).setOnPerformActionListener { _, _ -> synchronized(pressed) { pressed.add("$text at ${box.top}") } }
    }

    private fun words(text: String, y: Int) = node(text, Rect(0, y, 600, y + 40), button = false, id = null)
    private fun button(text: String, y: Int, id: String) = node(text, Rect(100, y, 400, y + 80), button = true, id = id)

    @Suppress("DEPRECATION")
    private fun page(things: List<AccessibilityNodeInfo>) {
        val root = node(null, Rect(0, 0, 720, 1_280), button = false, id = "page")
        things.forEach(shadowOf(root)::addChild)
        val w = AccessibilityWindowInfo.obtain()
        shadowOf(w).apply {
            setType(AccessibilityWindowInfo.TYPE_APPLICATION)
            setId(1)
            setLayer(1)
            setActive(true)
            setBoundsInScreen(Rect(0, 0, 720, 1_280))
            setRoot(root)
        }
        shadowOf(service).setWindows(listOf(w))
    }

    private val windows: List<View>
        get() = Shadow.extract<ShadowWindowManagerImpl>(service.getSystemService(WindowManager::class.java)).views

    private val bubble: BubbleView? get() = windows.filterIsInstance<BubbleView>().singleOrNull()

    // ---- Time -------------------------------------------------------------------------------------------------------

    private fun pass(millis: Long, until: () -> Boolean = { false }) {
        var rest = millis
        while (rest > 0 && !until()) {
            settle()
            ShadowSystemClock.advanceBy(Duration.ofMillis(10))
            rest -= 10
        }
        settle()
    }

    private fun settle() {
        val done = AtomicBoolean()
        var waited = 0
        worker.now { done.set(true) }
        while (!done.get()) {
            shadowOf(Looper.getMainLooper()).idle()
            finger()
            Thread.sleep(0, 100_000)
            // Stop throws away everything that waits, this too.
            if (++waited % 50 == 0) worker.now { done.set(true) }
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** Android's part when the app puts down a finger. Until it is answered the worker waits, so nothing has changed since. */
    private fun finger() {
        val g = shadowOf(service).gesturesDispatched.getOrNull(answered) ?: return
        answered++
        val at = FloatArray(2)
        // A touch has no length, and then Android can't tell where it is.
        PathMeasure(Path(g.description().getStroke(0).path).apply { lineTo(-1f, -1f) }, false).getPosTan(0f, at, null)
        fingers += Box(at[0].toInt(), at[1].toInt(), at[0].toInt() + 1, at[1].toInt() + 1) to bubble?.let { b ->
            (b.layoutParams as WindowManager.LayoutParams).let { Box(it.x, it.y, it.x + b.measuredWidth, it.y + b.measuredHeight) }
        }
        g.callback().onCompleted(g.description())
    }

    // ---- Showing ----------------------------------------------------------------------------------------------------

    @Suppress("DEPRECATION")
    private fun tell(kind: Int, vararg words: String) = service.onAccessibilityEvent(
        AccessibilityEvent.obtain(kind).apply {
            packageName = APP
            className = "android.widget.Button"
            eventTime = SystemClock.uptimeMillis()
            text += words
        },
    )

    @Test
    fun `when the screen goes dark the show is over at once, and the steps are kept`() {
        page(listOf(words("Chats", 100), button("Next", 400, "next")))
        assertThat(service.show(ShowRequest("s", fromHome = false))).isTrue()
        pass(3_000)
        assertThat(service.windowsOnTop).isGreaterThan(0)
        val now = SystemClock.uptimeMillis()
        windows.filterIsInstance<Sensor>().single().onTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0))
        pass(80)
        tell(AccessibilityEvent.TYPE_VIEW_CLICKED, "Next")
        page(listOf(words("Anna", 100), button("Send", 700, "send")))
        tell(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        pass(1_000)
        assertThat(shown).isNull()
        service.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        pass(100)
        assertThat(shown?.end).isEqualTo(ShowEnd.LOCKED)
        assertThat(shown?.steps?.map { it.mark?.name ?: it.values.appPackage }).containsExactly(APP, "Next").inOrder()
        assertThat(service.windowsOnTop).isEqualTo(0)
        assertThat(service.doing).isEqualTo(Doing.NOTHING)
        // Nothing is read any more.
        val read = service.screensRead
        pass(5_000)
        assertThat(service.screensRead).isEqualTo(read)
    }

    /** On Android 13 the question of a planned task was gone 0.4 seconds after somebody woke the phone up. */
    @Test
    fun `an old word about the dark screen doesn't take away the question`() {
        val answers = ArrayList<TimeAnswer?>()
        assertThat(service.askToRun(listOf("Morning")) { answers += it }).isTrue()
        pass(100)
        assertThat(service.windowsOnTop).isGreaterThan(0)
        service.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        pass(100)
        assertThat(answers).isEmpty()
        assertThat(service.windowsOnTop).isGreaterThan(0)
        shadowOf(service.getSystemService(PowerManager::class.java)).turnScreenOn(false)
        service.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        pass(100)
        assertThat(answers).containsExactly(null as TimeAnswer?)
        assertThat(service.windowsOnTop).isEqualTo(0)
    }

    // ---- Working ----------------------------------------------------------------------------------------------------

    private fun run(vararg steps: Step) {
        ran = null
        service.run(RunRequest(Task("t", "Taxi", steps.toList(), salt = "s", hasRun = true), counted = true))
        pass(1_500)
    }

    private fun place(y: Float) = Step("p$y", StepKind.PRESS_PLACE, values = StepValues(appPackage = APP, x = 0.5f, y = y))

    @Test
    fun `a finger comes down only after our own bar has gone away from there`() {
        page(listOf(words("A map", 600), words("Something to read", 700)))
        // Two of them are where the bubble is at home.
        run(place(0.02f), place(0.98f), place(0.05f), place(0.07f))
        pass(60_000) { ran != null }
        assertThat(ran).isInstanceOf(RunResult.Done::class.java)
        assertThat(fingers.map { it.first.top }).containsExactly(25, 1_254, 64, 89).inOrder()
        for ((at, ours) in fingers) assertWithMessage("the bubble $ours under the finger at $at").that(checkNotNull(ours).intersect(at)).isNull()
        assertThat(service.windowsOnTop).isEqualTo(0)
    }

    private fun read(): Screen = ScreenReader(service, SystemClock::uptimeMillis) {}.read().screen

    private fun press(name: String): Step {
        val s = read()
        return Step(name, StepKind.PRESS, MarkMaker.mark(s, s.nodes.indexOfFirst { it.text == name }, WordHash("s")), expected = Expected())
    }

    @Test
    fun `what lies behind the limit of a page without end isn't replaced by something else`() {
        val order = button("Take order 7", 400, "take")
        page(listOf(words("Orders", 100), order))
        val step = press("Take order 7")
        // The same page, but today the order is so far down that it isn't read any more. The others are called nearly the same.
        val others = List(4) { button("Take order $it", 200 + it * 100, "take") }
        page(listOf(words("Orders", 100)) + others + List(Screen.MAX_NODES) { words("Row $it", 700) } + order)
        assertThat(read().cut).isTrue()
        run(step)
        // Long enough to look around and to ask.
        pass(15_000) { ran != null }
        assertWithMessage("pressed").that(pressed).isEmpty()
        assertThat(ran).isNotInstanceOf(RunResult.Done::class.java)
        assertThat(fingers).isEmpty()
    }

    private companion object {
        const val APP = "com.taxi"
    }
}
