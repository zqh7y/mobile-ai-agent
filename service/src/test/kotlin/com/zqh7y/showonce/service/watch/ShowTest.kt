package com.zqh7y.showonce.service.watch

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.TouchKind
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
import com.zqh7y.showonce.service.over.bubbles
import com.zqh7y.showonce.service.over.button
import com.zqh7y.showonce.service.over.placeOf
import com.zqh7y.showonce.service.over.said
import com.zqh7y.showonce.service.over.seen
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

    /** What the service does when something breaks. Here it is only expected where a test says so. */
    private var broken: (RuntimeException) -> Unit = { throw it }
    private val worker = Worker(main) { e -> main.post { broken(e) } }
    private val heard = ArrayList<Any>()
    private val overlays = Overlays(service, Paper(service, Ink.LIGHT))
    private val body = Body(
        main, worker, clock, Phone(service), AppKinds(service.packageManager), ::read, Press(service, main, clock, { true }, { emptySet() }, {}), overlays,
        StepWords(service), Buzz(service, false), ServiceSettings(), {}, { synchronized(heard) { heard += it } },
    )

    @After
    fun tidy() = worker.quit()

    @Volatile
    private var reads = 0

    /** Where the keyboard begins. An app with a keyboard hides its presses here, so that the glass comes. */
    @Volatile
    private var keys: Int? = null

    /** The quick settings are pulled down. */
    @Volatile
    private var panel = false

    /** What the button says at the moment. */
    @Volatile
    private var send = "Send"

    @Suppress("DEPRECATION")
    private fun clicked(word: String): AccessibilityEvent = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_CLICKED).apply {
        packageName = "com.chat"
        eventTime = clock.running()
        text += word
    }

    /** A finger on the app. Our windows only hear that there was one, not where. */
    private fun finger() {
        val at = clock.running()
        val e = MotionEvent.obtain(at, at, MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0)
        overlays.views.filterIsInstance<Sensor>().single().onTouchEvent(e)
        e.recycle()
        pass(60)
    }

    @Suppress("DEPRECATION")
    private fun read(): Snapshot {
        reads++
        val s = screen("com.chat", title = "Chats", width = 720, height = 1280) {
            button(send, id = "send")
            keys?.let { keyboard(top = it) }
            if (panel) window(WindowKind.SYSTEM, "com.android.systemui", box = Box(0, 0, 720, 1280))
        }
        val live = s.nodes.map { n -> AccessibilityNodeInfo.obtain().apply { setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom)) } }
        val at = clock.running()
        return Snapshot(s, live, at, at, hides = keys != null, late = false, split = false)
    }

    private fun pass(millis: Long) = repeat((millis / 10).toInt()) {
        val done = AtomicBoolean()
        while (!done.get()) {
            // The end of a show throws away what still waits there, this too.
            worker.now { done.set(true) }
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

    private fun bubble() = overlays.bubbles.single()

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
        for (w in listOf("Done", "Pause")) assertWithMessage(w).that(checkNotNull(bubble().button(w)).isYellow()).isFalse()
        checkNotNull(bubble().button("More choices")).performClick()
        pass(100)
        for (w in listOf("Start again", "Cancel", "Go on")) assertWithMessage(w).that(checkNotNull(bubble().button(w)).isYellow()).isFalse()
    }

    @Test
    fun `next to the bubble stands that it watches, and the finger goes through that word`() {
        started()
        overlays.note("Go ahead, I’m watching.")
        val watching = onScreen().single { it.text.startsWith("Go ahead, I’m watching") }
        fun at(v: View) = v.layoutParams as WindowManager.LayoutParams
        fun apart(): Boolean {
            val (w, d) = overlays.placeOf(watching) to overlays.placeOf(bubble())
            return w.top >= d.bottom || w.bottom <= d.top
        }
        assertThat(at(watching).flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE).isNotEqualTo(0)
        assertThat(apart()).isTrue()
        assertThat(at(watching).x + watching.measuredWidth).isAtMost(720)
        // The keyboard comes up, and both of them stay above it.
        val top = overlays.placeOf(bubble()).bottom + watching.measuredHeight + 30
        overlays.keepAbove(top)
        assertThat(apart()).isTrue()
        assertThat(at(watching).y + watching.measuredHeight).isAtMost(top)
    }

    /** Not on Android 16: this made-up phone never says there that the first picture of a window is on the screen. */
    @Config(sdk = [28])
    @Test
    fun `whoever hears the screen is told that it is paused, and Go on brings everything back`() {
        started()
        checkNotNull(bubble().button("Pause")).performClick()
        pass(500)
        fun said() = overlays.views.flatMap { it.said() }.joinToString()
        assertThat(said()).contains("Paused.")
        assertThat(bubble().button("Pause")).isNull()
        checkNotNull(bubble().button("Go on")).performClick()
        pass(3_000)
        assertThat(said()).doesNotContain("Paused")
        assertThat(bubble().button("Pause")).isNotNull()
        assertThat(bubble().button("Done")).isNotNull()
        assertThat(bubble().seen().mapNotNull { it.contentDescription?.toString() }).contains("1 step")
    }

    @Suppress("DEPRECATION")
    @Test
    fun `over the quick settings he hears once that nothing is seen there`() {
        val show = started()
        fun isSaid() = onScreen().any { it.text.startsWith("I can’t see what you press in this panel") }
        fun look() {
            checkNotNull(show.watcher).event(
                AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED).apply {
                    packageName = "com.android.systemui"
                    eventTime = clock.running()
                },
            )
            pass(800)
        }
        assertThat(isSaid()).isFalse()
        for (isNew in listOf(true, false)) {
            panel = true
            look()
            assertThat(isSaid()).isEqualTo(isNew)
            pass(5_000)
            panel = false
            look()
        }
    }

    @Test
    fun `done, before the page has answered, waits for one more look`() {
        var end: Shown? = null
        val show = Show(body, ShowRequest("salt", fromHome = false)) { end = it }
        show.start()
        pass(3_000)
        finger()
        val seen = reads
        checkNotNull(show.watcher).event(clicked("something"))
        show.done()
        pass(100)
        assertThat(reads).isEqualTo(seen + 1)
        // The page is as it was, and the app didn't say which of its buttons. So the user hears of it.
        assertThat(end?.end).isEqualTo(ShowEnd.END_LOST)
    }

    @Test
    fun `whoever presses nothing is simply done`() {
        var end: Shown? = null
        val show = Show(body, ShowRequest("salt", fromHome = false)) { end = it }
        show.start()
        pass(3_000)
        val seen = reads
        show.done()
        pass(100)
        assertThat(end?.end).isEqualTo(ShowEnd.DONE)
        assertThat(reads).isEqualTo(seen)
    }

    /** The red dot, "Finish" in the chat and the door of the tests all come this way. */
    @Test
    fun `done with an open question asks it first, and ends with the answer`() {
        var end: Shown? = null
        val show = Show(body, ShowRequest("salt", fromHome = false)) { end = it }
        show.start()
        pass(3_000)
        // The app doesn't say which button it was, and now it is called something else.
        send = "Sent"
        finger()
        checkNotNull(show.watcher).event(clicked("something"))
        pass(3_000)
        assertThat(word("I missed that one. What did you press?")).isNotNull()
        show.done()
        pass(200)
        assertThat(end).isNull()
        assertThat(synchronized(heard) { heard.filterIsInstance<Asks>() }.single().names).containsExactly("Send")
        checkNotNull(word("Send")).performClick()
        pass(300)
        assertThat(end?.end).isEqualTo(ShowEnd.DONE)
        assertThat(end?.steps?.last()?.mark?.name).isEqualTo("Send")
    }

    /** Whatever breaks inside, the show ends, the dot goes, and nothing is read any more. Else no other show could ever begin. */
    @Test
    fun `a show that breaks ends by itself, whatever it was told`() {
        val touch = RawTouch(0, TouchKind.TAP, 5, 5, 5, 5, 50)
        val signs = listOf(
            Sign.Seen(0, screen("com.chat") {}), Sign.Opened(0, "com.chat"), Sign.Down(0), Sign.OnGlass(0, touch), Sign.Taken(0),
            Sign.Clicked(0, "com.chat", null), Sign.Typed(0, "com.chat", null, "a"), Sign.Scrolled(0), Sign.Covered(0), Sign.SystemKey(0, Key.BACK),
        )
        for (sign in signs) {
            for (alsoAtTheEnd in listOf(false, true)) {
                val message = "${sign::class.java.simpleName}, $alsoAtTheEnd"
                var breaks = false
                val mind = object : WatchMind(Show.context(body), WordHash("salt")) {
                    override fun on(s: Sign): List<Order> = if (breaks) error("on purpose") else super.on(s)
                    override fun finish(): List<Step> = if (breaks && alsoAtTheEnd) error("on purpose") else super.finish()
                }
                val ends = ArrayList<Shown>()
                val show = Show(body, ShowRequest("salt", fromHome = false), mind = mind) { ends += it }
                broken = { show.finish(ShowEnd.BROKEN) }
                show.start()
                pass(3_000)
                breaks = true
                worker.now { show.watcher?.give(sign) }
                pass(200)
                assertWithMessage(message).that(ends.map { it.end }).containsExactly(ShowEnd.BROKEN)
                assertWithMessage(message).that(overlays.views).isEmpty()
                val seen = reads
                pass(3_000)
                assertWithMessage(message).that(reads).isEqualTo(seen)
            }
        }
    }

    @Test
    fun `done with something broken inside ends, too`() {
        val mind = object : WatchMind(Show.context(body), WordHash("salt")) {
            override fun finish(): List<Step> = error("on purpose")
        }
        val ends = ArrayList<Shown>()
        val show = Show(body, ShowRequest("salt", fromHome = false), mind = mind) { ends += it }
        broken = { show.finish(ShowEnd.BROKEN) }
        show.start()
        pass(3_000)
        show.done()
        pass(200)
        assertThat(ends.map { it.end to it.steps.size }).containsExactly(ShowEnd.BROKEN to 0)
        assertThat(overlays.views).isEmpty()
    }

    /** Android 11 puts it below the status bar, Android 13 at the very top, like this made-up phone. In a gap "Send" would be pressed past the glass. */
    @Config(sdk = [28, 30, 33, 36])
    @Test
    fun `the glass ends where the keyboard begins`() {
        for (top in listOf(900, 700)) {
            keys = top
            val show = Show(body, ShowRequest("salt", fromHome = false)) {}
            show.start()
            pass(4_000)
            val glass = overlays.views.filterIsInstance<Glass>().single()
            val at = IntArray(2).also(glass::getLocationOnScreen)
            assertThat(at[1] + glass.height).isEqualTo(top)
            show.finish(ShowEnd.CANCELLED)
            pass(100)
        }
    }

    @Test
    fun `who never answers the last question still gets his show ended`() {
        var end: Shown? = null
        val show = Show(body, ShowRequest("salt", fromHome = false)) { end = it }
        show.start()
        pass(3_000)
        send = "Sent"
        finger()
        checkNotNull(show.watcher).event(clicked("something"))
        pass(3_000)
        show.done()
        pass(200)
        assertThat(end).isNull()
        ShadowSystemClock.advanceBy(Duration.ofMinutes(10))
        pass(6_000)
        assertThat(end?.end).isEqualTo(ShowEnd.QUIET)
        assertThat(onScreen()).isEmpty()
    }
}
