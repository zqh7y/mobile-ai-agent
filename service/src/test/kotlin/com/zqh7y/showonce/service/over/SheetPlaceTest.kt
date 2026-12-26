package com.zqh7y.showonce.service.over

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.TestService
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A question doesn't lie on what it asks about, and nothing of ours on the keys he needs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 36], qualifiers = SheetPlaceTest.SMALL)
class SheetPlaceTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val paper by lazy { Paper(service, Ink.LIGHT) }
    private val overlays by lazy { Overlays(service, paper) }
    private val area by lazy { overlays.area() }
    private var pressed = 0

    @After
    fun tidy() = RuntimeEnvironment.setFontScale(1f)

    private fun dp(n: Int) = (n * service.resources.displayMetrics.density).toInt()

    private val sheet get() = overlays.bubbles.single()
    private val bar get() = overlays.bubbles.single()

    private fun place(v: View): Box = overlays.placeOf(v)

    private fun ask(vararg about: Box, onPage: Boolean = false) {
        val answers = listOf(Answer("Send") { pressed++ }, Answer("Something else") {})
        overlays.ask("What did you press?", answers, watches = true, near = about.toList(), onPage = onPage)
    }

    private fun assertSeen(vararg boxes: Box) {
        val at = place(sheet)
        for (b in boxes) assertWithMessage("the question $at on $b").that(at.intersect(b)).isNull()
        assertWithMessage("$at in $area").that(area.contains(at)).isTrue()
    }

    private fun line(top: Int, high: Int = dp(48)) = Box(dp(20), top, dp(140), top + high)

    private fun bothEnds() {
        val top = line(area.top + dp(4), dp(20))
        val bottom = line(area.bottom - dp(24), dp(20))
        ask(top)
        assertSeen(top)
        ask(bottom)
        assertSeen(bottom)
        ask(top, bottom)
        assertSeen(top, bottom)
    }

    @Test
    fun `it covers none of the buttons it is about, also when they are at both ends`() = bothEnds()

    @Test
    @Config(sdk = [28, 36], qualifiers = "w411dp-h914dp-420dpi")
    fun `the same on a usual phone`() = bothEnds()

    @Test
    @Config(sdk = [28, 36], qualifiers = "ar-ldrtl-w411dp-h914dp-420dpi")
    fun `the same from right to left`() = bothEnds()

    @Test
    @Config(sdk = [28, 36], qualifiers = "w569dp-h320dp-land-360dpi")
    fun `in landscape it goes to the end where the button isn't`() {
        val top = line(area.top + dp(4), dp(20))
        val bottom = line(area.bottom - dp(24), dp(20))
        ask(top)
        assertSeen(top)
        ask(bottom)
        assertSeen(bottom)
    }

    @Test
    fun `with big letters it is higher, and still finds the free end`() {
        RuntimeEnvironment.setFontScale(2f)
        val bottom = line(area.bottom - dp(60))
        ask(bottom)
        assertSeen(bottom)
    }

    /** Nobody knows which button it is. So the end with fewer of them is the better one. */
    @Test
    fun `press the right one yourself leaves the buttons of the page free`() {
        val send = line(area.bottom - dp(60))
        overlays.below(listOf(Wanted(send, soft = false)), null)
        ask(onPage = true)
        assertSeen(send)
        overlays.below(listOf(Wanted(line(area.top + dp(4)), soft = false)), null)
        ask(onPage = true)
        assertSeen(line(area.top + dp(4)))
    }

    /** @return false when nothing took the finger. */
    private fun finger(from: Pair<Float, Float>, by: Int) {
        val s = sheet
        val at = place(s)
        s.layout(0, 0, s.measuredWidth, s.measuredHeight)
        // Whoever moves it has read it.
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))
        val began = SystemClock.uptimeMillis()
        fun send(action: Int, moved: Float) {
            // The window goes with the finger, so inside of it the finger stands still.
            val now = place(s)
            val e = MotionEvent.obtain(began, SystemClock.uptimeMillis(), action, at.left + from.first, at.top + from.second + moved, 0)
            e.offsetLocation(-now.left.toFloat(), -now.top.toFloat())
            s.dispatchTouchEvent(e)
            e.recycle()
        }
        send(MotionEvent.ACTION_DOWN, 0f)
        for (i in 1..10) send(MotionEvent.ACTION_MOVE, by * i / 10f)
        send(MotionEvent.ACTION_UP, by.toFloat())
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `a finger pulls it away, but never off the screen`() {
        ask()
        val before = place(sheet)
        finger(dp(6).toFloat() to dp(6).toFloat(), dp(100))
        assertThat(place(sheet).top).isAtLeast(before.top + dp(80))
        assertThat(place(sheet).top).isAtMost(before.top + dp(101))
        finger(dp(6).toFloat() to dp(6).toFloat(), -dp(2_000))
        assertThat(place(sheet).top).isEqualTo(area.top)
        finger(dp(6).toFloat() to dp(6).toFloat(), dp(2_000))
        assertThat(place(sheet).bottom).isEqualTo(area.bottom)
        assertThat(pressed).isEqualTo(0)
    }

    @Test
    fun `its words can still be pressed, and a finger that trembles moves nothing`() {
        ask()
        val before = place(sheet)
        val s = sheet
        s.layout(0, 0, s.measuredWidth, s.measuredHeight)
        val send = checkNotNull(s.button("Send"))
        val r = android.graphics.Rect(0, 0, send.width, send.height).also { s.offsetDescendantRectToMyCoords(send, it) }
        finger(r.exactCenterX() to r.exactCenterY(), 1)
        assertThat(pressed).isEqualTo(1)
        finger(dp(6).toFloat() to dp(6).toFloat(), 2)
        assertThat(place(sheet)).isEqualTo(before)
    }

    @Test
    fun `TalkBack can move it to both ends`() {
        ask()
        val words = sheet.seen().filterIsInstance<TextView>().first { it.text.toString() == "What did you press?" }
        val names = words.createAccessibilityNodeInfo().actionList.mapNotNull { it.label?.toString() }
        assertThat(names).containsAtLeast("Move to the top", "Move to the bottom")
        assertThat(words.performAccessibilityAction(R.id.move_to_top, null)).isTrue()
        assertThat(place(sheet).top).isEqualTo(area.top)
        assertThat(words.performAccessibilityAction(R.id.move_to_bottom, null)).isTrue()
        assertThat(place(sheet).bottom).isEqualTo(area.bottom)
        assertThat(words.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)).isNotNull()
    }

    // ---- The bar while he types -------------------------------------------------------------------------------------

    private fun types(keys: Int, field: Box, vararg send: Box) {
        overlays.bar("Your turn: type the password", listOf(Answer("Go on") {}), works = true) {}
        overlays.typing(field, send.map { Wanted(it, soft = false) }, keys)
        val at = place(bar)
        assertWithMessage("the bar $at on the field $field").that(at.intersect(field)).isNull()
        assertWithMessage("the bar $at on the keys at $keys").that(at.bottom).isAtMost(keys)
        for (s in send) assertWithMessage("the bar $at on $s").that(at.intersect(s)).isNull()
    }

    private val top get() = Box(dp(16), area.top + dp(6), dp(230), area.top + dp(54))

    @Test
    fun `the field is at the top, so it is between the field and the keys`() {
        val keys = area.bottom - dp(260)
        types(keys, top, Box(dp(240), area.top + dp(6), dp(310), area.top + dp(54)))
        // The keyboard is gone, and it still leaves the field alone.
        overlays.typing(top, emptyList(), null)
        assertThat(place(bar).intersect(top)).isNull()
        // Another field, and it goes back to its usual place.
        overlays.typing(line(area.top + dp(250)), emptyList(), keys)
        assertThat(place(bar).top).isEqualTo(area.top + dp(8))
    }

    @Test
    fun `it doesn't lie on Send either, when there is another place`() {
        val keys = area.bottom - dp(200)
        types(keys, top, Box(dp(240), keys - dp(52), dp(310), keys - dp(4)))
    }

    @Test
    @Config(sdk = [28, 36], qualifiers = "w411dp-h914dp-420dpi")
    fun `the same for the bar on a usual phone`() = types(area.bottom - dp(300), top)

    /** There isn't room for everything. The keys are what he needs most. */
    @Test
    @Config(sdk = [28, 36], qualifiers = "w569dp-h320dp-land-360dpi")
    fun `in landscape it stays off the keys`() {
        overlays.bar("Your turn: type the password", listOf(Answer("Go on") {}), works = true) {}
        val keys = area.bottom - dp(170)
        overlays.typing(top, emptyList(), keys)
        assertThat(place(bar).bottom).isAtMost(keys)
        bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)
        for (word in listOf("Stop", "Go on")) assertThat(checkNotNull(bar.button(word)).height).isAtLeast(dp(48))
    }

    companion object {
        const val SMALL = "w320dp-h569dp-360dpi"
    }
}
