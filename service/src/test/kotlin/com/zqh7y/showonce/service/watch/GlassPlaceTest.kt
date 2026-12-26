package com.zqh7y.showonce.service.watch

import android.content.Context
import android.content.res.Configuration
import android.graphics.Insets
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.WindowMetrics
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Box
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
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean

/** From Android 12 on the glass lay on the bars of the system, and there it caught the finger that pulls down the messages. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-420dpi")
class GlassPlaceTest {
    private val service = Robolectric.buildService(BarredService::class.java).create().get()
    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Clock by TestClock() {
        override fun running() = SystemClock.uptimeMillis()
    }
    private val worker = Worker(main) { e -> main.post { throw e } }
    private val overlays = Overlays(service, Paper(service, Ink.LIGHT))
    private val mind = WatchMind(ShowContext(service.packageName, emptySet(), LocalDate.of(2026, 12, 25)), WordHash("s"), way = Way.GLASS)
    private val body = Body(
        main, worker, clock, Phone(service), AppKinds(service.packageManager), ::read, Press(service, main, clock, { true }, { emptySet() }, {}),
        overlays, StepWords(service), Buzz(service, false), ServiceSettings(), {}, {},
    )
    private val watcher = Watcher(body, mind) {}

    @Volatile
    private var keys: Int? = null

    @After
    fun tidy() = worker.quit()

    @Suppress("DEPRECATION")
    private fun read(): Snapshot {
        val area = overlays.area()
        val s = screen("com.chat", width = area.right, height = area.bottom) {
            button("Open")
            keys?.let(::keyboard)
        }
        val live = s.nodes.map { n -> AccessibilityNodeInfo.obtain().apply { setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom)) } }
        return Snapshot(s, live, clock.running(), clock.running(), hides = false, late = false, split = false)
    }

    private fun pass(millis: Long) = repeat((millis / 10).toInt()) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(10))
        val done = AtomicBoolean()
        worker.now { done.set(true) }
        while (!done.get()) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(0, 100_000)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Suppress("DEPRECATION")
    private fun changes() = watcher.event(
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED).apply {
            packageName = "com.chat"
            eventTime = clock.running()
        },
    )

    private fun glass(): Box {
        val p = overlays.views.filterIsInstance<Glass>().single().layoutParams as LayoutParams
        val wide = if (p.width == LayoutParams.MATCH_PARENT) service.whole.width() else p.width
        val high = if (p.height == LayoutParams.MATCH_PARENT) service.whole.height() else p.height
        return Box(p.x, p.y, p.x + wide, p.y + high)
    }

    private fun leavesBarsFree() {
        val area = overlays.area()
        assertThat(area.top).isGreaterThan(0)
        assertThat(service.whole.bottom - area.bottom + service.whole.right - area.right).isGreaterThan(0)
        watcher.start {}
        pass(2_000)
        assertThat(glass()).isEqualTo(area)
        assertThat((overlays.views.filterIsInstance<Glass>().single().layoutParams as LayoutParams).fitInsetsTypes).isEqualTo(0)
    }

    @Test
    fun `it leaves out the status bar and the buttons at the bottom`() {
        service.bars = Insets.of(0, 128, 0, 126)
        leavesBarsFree()
    }

    @Test
    fun `it leaves out the bar for swipes`() {
        service.bars = Insets.of(0, 128, 0, 63)
        leavesBarsFree()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w569dp-h320dp-land-360dpi")
    fun `in landscape the buttons are beside the page`() {
        service.bars = Insets.of(0, 54, 108, 0)
        leavesBarsFree()
    }

    /** There the bars are gone, and the film is under every finger. */
    @Test
    fun `over a film it covers the whole screen, and gives the bars back when they come`() {
        service.bars = Insets.of(0, 128, 0, 126)
        service.isFilm = true
        watcher.start {}
        pass(2_000)
        assertThat(glass()).isEqualTo(service.whole.let { Box(0, 0, it.right, it.bottom) })
        service.isFilm = false
        keys = service.whole.bottom - 700
        changes()
        pass(2_000)
        assertThat(glass()).isEqualTo(overlays.area().let { Box(it.left, it.top, it.right, service.whole.bottom - 700) })
    }

    /** Nothing on the page changes, only the phone is turned. */
    @Test
    fun `it follows when the bars are somewhere else after a turn`() {
        service.bars = Insets.of(0, 128, 0, 126)
        leavesBarsFree()
        service.bars = Insets.of(0, 54, 108, 0)
        overlays.views.filterIsInstance<Glass>().single().dispatchConfigurationChanged(Configuration(service.resources.configuration))
        pass(50)
        assertThat(glass()).isEqualTo(overlays.area())
    }

    @Test
    fun `it ends where the keyboard begins`() {
        service.bars = Insets.of(0, 128, 0, 126)
        val area = overlays.area()
        keys = area.bottom - 700
        watcher.start {}
        pass(2_000)
        assertThat(glass()).isEqualTo(Box(area.left, area.top, area.right, area.bottom - 700))
    }
}

/** The phone of these tests has no bars for a service, so it gets some here. */
class BarredService : TestService() {
    private val real by lazy { super.getSystemService(Context.WINDOW_SERVICE) as WindowManager }
    val whole: Rect get() = real.maximumWindowMetrics.bounds
    var bars: Insets = Insets.NONE

    /** Then the bars are there, but hidden. */
    var isFilm = false

    @Suppress("DEPRECATION")
    private fun metrics(): WindowMetrics {
        val kind = WindowInsets.Type.systemBars()
        val i = WindowInsets.Builder().setInsetsIgnoringVisibility(kind, bars).setInsets(kind, if (isFilm) Insets.NONE else bars).setVisible(kind, !isFilm)
        return WindowMetrics(whole, i.build())
    }

    private val barred by lazy {
        Proxy.newProxyInstance(WindowManager::class.java.classLoader, arrayOf(WindowManager::class.java)) { _, m, args ->
            if (m.name == "getMaximumWindowMetrics") return@newProxyInstance metrics()
            try {
                m.invoke(real, *args.orEmpty())
            } catch (e: InvocationTargetException) {
                throw e.targetException
            }
        }
    }

    override fun getSystemService(name: String): Any? = if (name == Context.WINDOW_SERVICE) barred else super.getSystemService(name)
}
