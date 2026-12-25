package com.zqh7y.showonce.service.watch

import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.Node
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
import com.zqh7y.showonce.service.over.DotView
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.over.Paper
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.read.AppKinds
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.words.StepWords
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/** A whole show in front of a made-up app. Every page has one button, and pressing it leads to the next page. */
internal class ShowStage(private vararg val buttons: String) {
    val service: TestService = Robolectric.buildService(TestService::class.java).create().get()
    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Clock by TestClock() {
        override fun running() = SystemClock.uptimeMillis()
    }
    val worker = Worker(main) { e -> main.post { throw e } }
    val overlays = Overlays(service, Paper(service, Ink.LIGHT))

    /** Which events Android was asked for, one after the other. */
    val listens = CopyOnWriteArrayList<Int>()

    /** Everything the watcher noticed and ordered. */
    val heard = CopyOnWriteArrayList<Any>()
    var result: Shown? = null
        private set

    @Volatile
    private var at = 0
    private val body = Body(
        main, worker, clock, Phone(service), AppKinds(service.packageManager), ::read, Press(service, main, clock, { true }, { emptySet() }, {}), overlays,
        StepWords(service), Buzz(service, false), ServiceSettings(), { listens += it }, { heard += it },
    )
    val show = Show(body, ShowRequest("salt", fromHome = false)) { result = it }

    init {
        show.start()
        pass(3_000)
    }

    private fun page(k: Int) = screen(APP, title = "Page $k", width = 720, height = 1280) {
        text("Page $k", id = "title$k")
        text("Something to read", id = "words$k")
        buttons.getOrNull(k)?.let { button(it, id = "button$k") }
    }

    private fun read(): Snapshot {
        val s = page(at)
        val now = clock.running()
        return Snapshot(s, s.nodes.map(::live), now, now, hides = false, late = false, split = false)
    }

    @Suppress("DEPRECATION")
    private fun live(n: Node): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom))
        viewIdResourceName = n.viewId
        text = n.text
    }

    /** Lets time pass, for both threads. Whoever waits for minutes takes bigger steps. */
    fun pass(millis: Long, step: Long = 10) = repeat((millis / step).toInt()) {
        settle()
        ShadowSystemClock.advanceBy(Duration.ofMillis(step))
        settle()
    }

    private fun settle() {
        val done = AtomicBoolean()
        var waited = 0
        worker.now { done.set(true) }
        while (!done.get()) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(0, 100_000)
            // The end of a show throws away everything that waits, this too.
            if (++waited % 50 == 0) worker.now { done.set(true) }
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** The user presses the button of this page, and the app says so. When nobody watches, there is nobody to tell. */
    fun press() {
        val name = buttons[at]
        overlays.views.filterIsInstance<Sensor>().singleOrNull()?.let {
            val e = MotionEvent.obtain(clock.running(), clock.running(), MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0)
            it.onTouchEvent(e)
            e.recycle()
        }
        pass(80)
        tell(AccessibilityEvent.TYPE_VIEW_CLICKED, name)
        at++
        tell(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        pass(2_000)
    }

    @Suppress("DEPRECATION")
    private fun tell(kind: Int, vararg words: String) {
        val e = AccessibilityEvent.obtain(kind).apply {
            packageName = APP
            className = "android.widget.Button"
            eventTime = clock.running()
            text += words
        }
        show.watcher?.event(e)
    }

    val dot: DotView get() = overlays.views.filterIsInstance<DotView>().single()

    private fun words(v: View): List<TextView> = when (v) {
        is TextView -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { words(v.getChildAt(it)) }
        else -> emptyList()
    }

    val said: List<String> get() = overlays.views.flatMap(::words).map { it.text.toString() }

    /** Opens the choices next to the dot and takes one. */
    fun choose(word: String) {
        dot.performClick()
        pass(100)
        overlays.views.flatMap(::words).single { it.text.toString() == word }.performClick()
        pass(300)
    }

    /** What the finished task would do. */
    val steps: List<String?> get() = checkNotNull(result).steps.map { it.mark?.name ?: it.values.appPackage }

    companion object {
        const val APP = "com.chat"
    }
}
