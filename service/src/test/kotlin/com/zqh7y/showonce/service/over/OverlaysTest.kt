package com.zqh7y.showonce.service.over

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.TestService
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The bubble gets out of the way of the next press, and the ring shows where it will be. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class OverlaysTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val paper = Paper(service, Ink.LIGHT)
    private val overlays = Overlays(service, paper)
    private val high = Box(100, 60, 400, 160)
    private val low = Box(100, 1_100, 400, 1_200)

    init {
        overlays.working("1 of 3", 0f) { stopped++ }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private val bubble get() = overlays.bubbles.single()
    private fun place() = overlays.placeOf(bubble)
    private var stopped = 0

    private fun finger(action: Int, x: Float = 1f, y: Float = 1f) {
        val now = SystemClock.uptimeMillis()
        bubble.dispatchTouchEvent(MotionEvent.obtain(now, now, action, x, y, 0))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun onStop(action: Int) = checkNotNull(bubble.button("Stop")).let { finger(action, it.x + it.width / 2, it.y + it.height / 2) }

    private fun assertFree(b: Box) = assertWithMessage("the bubble ${place()} on $b").that(place().intersect(b)).isNull()

    @Test
    fun `it is at home at the top, in the middle`() {
        assertThat(place().centerX).isEqualTo(360)
        assertThat(place().top - overlays.area().top).isAtMost(paper.px(16f))
    }

    @Test
    fun `the bubble goes away from the next press, and only then`() {
        val home = place()
        // Far away already, so it stays.
        assertThat(overlays.keepFree(low)).isFalse()
        assertThat(place()).isEqualTo(home)
        assertThat(overlays.keepFree(high)).isTrue()
        assertFree(high)
        val at = place()
        assertThat(overlays.keepFree(high)).isFalse()
        assertThat(place()).isEqualTo(at)
        // Another text doesn't bring it back over the button.
        overlays.working("2 of 3", 0.5f) {}
        assertFree(high)
        overlays.keepFree(place())
        assertFree(at)
    }

    /** Wherever the press will be, and also when he has just put the bubble there. */
    @Test
    fun `no press lands on the bubble, whatever it shows`() {
        val area = overlays.area()
        val shows = listOf<() -> Unit>(
            { overlays.working("4 of 6", 0.5f) {} },
            { overlays.bar("Your turn: press the next button yourself. Then I’ll go on.", listOf(Answer("Go on") {}), works = true) {} },
            { overlays.working("12 of 14", 0.5f) {} },
        )
        for (show in shows) {
            show()
            for (x in area.left + 1 until area.right step 90) {
                for (y in area.top + 1 until area.bottom step 70) {
                    val press = Box(x - 1, y - 1, x + 1, y + 1)
                    overlays.keepFree(press)
                    assertFree(press)
                    assertThat(area.contains(place())).isTrue()
                }
            }
            // Right in its middle.
            repeat(5) {
                val press = place().let { Box(it.centerX - 1, it.centerY - 1, it.centerX + 1, it.centerY + 1) }
                assertThat(overlays.keepFree(press)).isTrue()
                assertFree(press)
            }
            overlays.clean()
        }
    }

    /** The whole row is so big that something of it is always covered. The finger itself must be free all the same. */
    @Test
    fun `a press on something as big as the page is free, too`() {
        overlays.ring(overlays.area(), 0)
        val press = place().let { Box(it.centerX - 1, it.centerY - 1, it.centerX + 1, it.centerY + 1) }
        overlays.keepFree(press)
        assertFree(press)
    }

    @Test
    fun `the bubble stays where it is while a finger lies on it`() {
        val home = place()
        finger(MotionEvent.ACTION_DOWN)
        assertThat(overlays.keepFree(high)).isFalse()
        overlays.ring(high, 0)
        assertThat(place()).isEqualTo(home)
        finger(MotionEvent.ACTION_UP)
        assertThat(overlays.keepFree(high)).isTrue()
        assertFree(high)
    }

    @Test
    fun `a finger on Stop keeps it, whatever comes meanwhile`() {
        val view = bubble
        val home = place()
        onStop(MotionEvent.ACTION_DOWN)
        overlays.ask("Is it done?", listOf(Answer("Yes") {}), stop = { stopped++ }, about = listOf(high))
        overlays.addBelow(View(service), overlays.window(100, 100, 0))
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(bubble).isSameInstanceAs(view)
        assertThat(place()).isEqualTo(home)
        assertThat(stopped).isEqualTo(0)
        onStop(MotionEvent.ACTION_UP)
        assertThat(stopped).isEqualTo(1)
        // Now the question is there, on top of the glass, and not on its button.
        assertThat(bubble.said()).contains("Is it done?")
        assertThat(overlays.views.last()).isSameInstanceAs(bubble)
        assertFree(high)
    }

    @Test
    fun `an answer to a question that is over counts nothing`() {
        var old = 0
        overlays.ask("Is it done?", listOf(Answer("Yes") { old++ }), stop = {})
        val yes = checkNotNull(bubble.button("Yes"))
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))
        finger(MotionEvent.ACTION_DOWN)
        overlays.ask("Replace it?", listOf(Answer("Yes") { old += 10 }), stop = {})
        yes.performClick()
        assertThat(old).isEqualTo(0)
    }

    @Test
    fun `pulling it away isn't a finger on the page, but slipping off Stop waits`() {
        val heard = ArrayList<Boolean>()
        overlays.hand = object : Hand {
            override fun down() = Unit
            override fun up(chose: Boolean) {
                heard += chose
            }
        }
        fun pull(far: Float) {
            finger(MotionEvent.ACTION_DOWN, 20f, 20f)
            for (i in 1..10) finger(MotionEvent.ACTION_MOVE, 20f, 20f + far * i / 10)
            finger(MotionEvent.ACTION_UP, 20f, 20f + far)
        }
        pull(paper.dp(120f))
        pull(paper.dp(30f))
        assertThat(heard).containsExactly(true, false).inOrder()
    }

    @Test
    fun `stop is there in every state of a run`() {
        val states = listOf<() -> Unit>(
            { overlays.working("1 of 3", 0f) { stopped++ } },
            { overlays.bar("“Morning” starts in 3", emptyList(), works = true) { stopped++ } },
            { overlays.bar("You touched the screen, so I paused.", listOf(Answer("Go on") {}), works = false) { stopped++ } },
            { overlays.ask("Is it one of these?", listOf(Answer("1") {}), stop = { stopped++ }, about = listOf(high)) },
            { overlays.unask() },
        )
        states.forEachIndexed { i, state ->
            state()
            place()
            shadowOf(Looper.getMainLooper()).idle()
            val stop = checkNotNull(bubble.button("Stop")) { "no Stop in state $i" }
            assertThat(minOf(stop.width, stop.height)).isAtLeast(paper.px(48f))
            onStop(MotionEvent.ACTION_DOWN)
            onStop(MotionEvent.ACTION_UP)
            assertThat(stopped).isEqualTo(i + 1)
        }
    }

    @Test
    fun `none of it ever takes the keyboard away, and clear leaves nothing`() {
        overlays.watching(2, {}, {}, {})
        overlays.note("Go ahead")
        overlays.ask("What did you press?", listOf(Answer("Send") {}))
        for (v in overlays.views) {
            val flags = (v.layoutParams as WindowManager.LayoutParams).flags
            assertThat(flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE).isNotEqualTo(0)
        }
        assertThat(overlays.bubbles).hasSize(1)
        overlays.clear()
        assertThat(overlays.count).isEqualTo(0)
    }

    /** A message field stands above the keyboard, so it is in the upper half, and the bar went down onto the keys. */
    @Test
    @Config(sdk = [28, 36], qualifiers = "w320dp-h569dp-360dpi")
    fun `the bubble doesn't lie on the keyboard while he has to type`() {
        overlays.bar("Your turn: type the password.", listOf(Answer("Go on") {}), works = true) {}
        val top = overlays.area().top
        val home = place()
        overlays.ringToType(Box(180, top + 350, 520, top + 460))
        assertThat(place()).isEqualTo(home)
        // Only a field right at the top would be covered there.
        val field = Box(180, top + 20, 520, top + 130)
        overlays.ringToType(field)
        assertFree(field)
        val keys = top + 700
        overlays.typing(field, emptyList(), keys)
        assertFree(field)
        assertThat(place().bottom).isAtMost(keys)
        overlays.ringToType(null)
        assertThat(place()).isEqualTo(home)
    }

    @Test
    fun `a question about a field doesn't cover it`() {
        for (field in listOf(low, high)) {
            overlays.ask("Something is in it", listOf(Answer("Leave it") {}), near = listOf(field))
            assertFree(field)
        }
    }

    /** Everything yellow on the screen, without the frame at its edge. */
    private fun yellow(): List<Pair<Int, Int>> {
        val frame = overlays.views.filterIsInstance<FrameView>().single()
        val picture = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        frame.layout(0, 0, WIDTH, HEIGHT)
        frame.draw(Canvas(picture))
        val out = ArrayList<Pair<Int, Int>>()
        val rim = paper.px(5f)
        for (y in rim until HEIGHT - rim) for (x in rim until WIDTH - rim) if (picture.getPixel(x, y) == Ink.LIGHT.works) out += x to y
        return out
    }

    @Test
    fun `the ring lies around the button and not on it`() {
        for (box in listOf(high, low, Box(300, 600, 420, 660), Box(500, 500, 520, 520))) {
            overlays.ring(box, 0)
            val dots = yellow()
            assertWithMessage("a ring around $box").that(dots).isNotEmpty()
            assertThat(dots.minOf { it.first }).isLessThan(box.left)
            assertThat(dots.maxOf { it.first }).isGreaterThan(box.right)
            assertThat(dots.minOf { it.second }).isLessThan(box.top)
            assertThat(dots.maxOf { it.second }).isGreaterThan(box.bottom)
            // Near enough that nobody takes it for the ring of another button.
            val most = paper.px(32f)
            assertThat(dots.all { (x, y) -> x in box.left - most..box.right + most && y in box.top - most..box.bottom + most }).isTrue()
            // What stands on the button can still be read.
            val heart = Box(box.left + box.width / 5, box.top + box.height / 5, box.right - box.width / 5, box.bottom - box.height / 5)
            assertThat(dots.none { (x, y) -> heart.contains(x, y) }).isTrue()
        }
        overlays.clean()
        assertThat(yellow()).isEmpty()
    }

    private companion object {
        const val WIDTH = 720
        const val HEIGHT = 1_280
    }
}
