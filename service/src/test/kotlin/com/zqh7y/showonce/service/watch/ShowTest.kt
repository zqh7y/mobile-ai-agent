package com.zqh7y.showonce.service.watch

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.ShowRequest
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
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean

/** What the red dot, its choices and the words around it say during a show. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-w360dp-h640dp-xhdpi")
class ShowTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Clock by TestClock() {
        override fun running() = SystemClock.uptimeMillis()
    }
    private val worker = Worker(main) { e -> main.post { throw e } }
    private val overlays = Overlays(service, Paper(service, Ink.LIGHT))
    private val body = Body(
        main, worker, clock, Phone(service), AppKinds(service.packageManager), ::read, Press(service, main, clock, { true }, { emptySet() }, {}), overlays,
        StepWords(service), Buzz(service, false), ServiceSettings(), {},
    )

    @After
    fun tidy() = worker.quit()

    @Suppress("DEPRECATION")
    private fun read(): Snapshot {
        val s = screen("com.chat", title = "Chats", width = 720, height = 1280) { button("Send", id = "send") }
        val live = s.nodes.map { n -> AccessibilityNodeInfo.obtain().apply { setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom)) } }
        val at = clock.running()
        return Snapshot(s, live, at, at, hides = false, late = false, split = false)
    }

    private fun pass(millis: Long) = repeat((millis / 10).toInt()) {
        val done = AtomicBoolean()
        worker.now { done.set(true) }
        while (!done.get()) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(0, 100_000)
        }
        shadowOf(Looper.getMainLooper()).idle()
        ShadowSystemClock.advanceBy(Duration.ofMillis(10))
    }

    private fun words(v: View): List<TextView> = when (v) {
        is TextView -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { words(v.getChildAt(it)) }
        else -> emptyList()
    }

    private fun onScreen(): List<TextView> = overlays.views.toList().flatMap(::words)

    private fun word(w: String): TextView? = onScreen().singleOrNull { it.text.toString() == w }

    private fun dot(): DotView = overlays.views.filterIsInstance<DotView>().single()

    private fun View.isYellow(): Boolean {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(picture))
        return (0 until width).any { x -> (0 until height).any { y -> picture.getPixel(x, y) == Ink.LIGHT.works } }
    }

    private fun started() = Show(body, ShowRequest("salt", fromHome = false)) {}.also {
        it.start()
        pass(3_000)
    }

    @Test
    fun `none of the choices is yellow, because the phone presses nothing`() {
        started()
        dot().performClick()
        pass(100)
        for (w in listOf("Done", "Pause", "Cancel")) assertWithMessage(w).that(checkNotNull(word(w)).isYellow()).isFalse()
    }

    @Test
    fun `next to the dot stands that it watches, and the finger goes through that word`() {
        started()
        val watching = checkNotNull(word("Watching"))
        fun at(v: View) = v.layoutParams as WindowManager.LayoutParams
        fun apart(): Boolean {
            val (w, d) = at(watching) to at(dot())
            return w.y >= d.y + d.height || w.y + watching.measuredHeight <= d.y
        }
        assertThat(at(watching).flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE).isNotEqualTo(0)
        assertThat(apart()).isTrue()
        assertThat(at(watching).x + watching.measuredWidth).isAtMost(720)
        // The keyboard comes up, and both of them stay above it.
        val top = at(dot()).y + 60
        overlays.keepAbove(top)
        assertThat(apart()).isTrue()
        assertThat(at(watching).y + watching.measuredHeight).isAtMost(top)
    }

    /** Not on Android 16: this made-up phone never says there that the first picture of a window is on the screen. */
    @Config(sdk = [28])
    @Test
    fun `whoever hears the screen is told that it is paused, and Go on brings everything back`() {
        started()
        dot().performClick()
        pass(100)
        checkNotNull(word("Pause")).performClick()
        pass(500)
        assertThat(word("Watching")).isNull()
        assertThat(dot().contentDescription.toString()).startsWith("Paused.")
        checkNotNull(word("Go on")).performClick()
        pass(3_000)
        assertThat(word("Paused")).isNull()
        assertThat(word("Watching")).isNotNull()
        assertThat(dot().contentDescription.toString()).isEqualTo("1 step. Press to finish.")
    }
}
