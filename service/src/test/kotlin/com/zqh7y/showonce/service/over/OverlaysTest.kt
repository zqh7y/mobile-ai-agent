package com.zqh7y.showonce.service.over

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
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

/** The yellow bar gets out of the way of the next press, and the ring shows where it will be. */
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
        overlays.working(null, "1 of 3", 0f, listOf(Answer("Stop") {}))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private val bar get() = overlays.views.filterIsInstance<BarView>().single()
    private val edge get() = (bar.layoutParams as WindowManager.LayoutParams).gravity

    private fun finger(action: Int) {
        val now = SystemClock.uptimeMillis()
        bar.dispatchTouchEvent(MotionEvent.obtain(now, now, action, 1f, 1f, 0))
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `the bar goes to the other edge, and back`() {
        assertThat(edge).isEqualTo(Gravity.TOP)
        // Far away already, so it stays.
        assertThat(overlays.keepFree(low)).isFalse()
        assertThat(edge).isEqualTo(Gravity.TOP)
        assertThat(overlays.keepFree(high)).isTrue()
        assertThat(edge).isEqualTo(Gravity.BOTTOM)
        assertThat(overlays.keepFree(high)).isFalse()
        assertThat(edge).isEqualTo(Gravity.BOTTOM)
        assertThat(overlays.keepFree(low)).isTrue()
        assertThat(edge).isEqualTo(Gravity.TOP)
        // Another text doesn't bring it back over the button.
        overlays.keepFree(high)
        overlays.working(null, "2 of 3", 0.5f, listOf(Answer("Stop") {}))
        assertThat(edge).isEqualTo(Gravity.BOTTOM)
    }

    @Test
    fun `the bar stays where it is while a finger lies on it`() {
        finger(MotionEvent.ACTION_DOWN)
        assertThat(overlays.keepFree(high)).isFalse()
        overlays.ring(high, 0)
        assertThat(edge).isEqualTo(Gravity.TOP)
        finger(MotionEvent.ACTION_UP)
        assertThat(overlays.keepFree(high)).isTrue()
        assertThat(edge).isEqualTo(Gravity.BOTTOM)
    }

    /** A message field stands above the keyboard, so it is in the upper half, and the bar went down onto the keys. */
    @Test
    @Config(sdk = [28, 36], qualifiers = "w320dp-h569dp-360dpi")
    fun `the bar doesn't lie on the keyboard while he has to type`() {
        val top = overlays.area().top
        overlays.ringToType(Box(180, top + 350, 520, top + 460))
        assertThat(edge).isEqualTo(Gravity.TOP)
        // Only a field right at the top would be covered there.
        overlays.ringToType(Box(180, top + 20, 520, top + 130))
        assertThat(edge).isEqualTo(Gravity.BOTTOM)
        overlays.ringToType(null)
        assertThat(edge).isEqualTo(Gravity.TOP)
    }

    @Test
    fun `a question about a field at the bottom doesn't cover it`() {
        fun at() = (overlays.views.filterIsInstance<SheetView>().single().layoutParams as WindowManager.LayoutParams).gravity
        overlays.ask("Something is in it", listOf(Answer("Leave it") {}), near = listOf(low))
        assertThat(at()).isEqualTo(Gravity.TOP)
        overlays.ask("Something is in it", listOf(Answer("Leave it") {}), near = listOf(high))
        assertThat(at()).isEqualTo(Gravity.BOTTOM)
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
