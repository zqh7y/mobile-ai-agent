package com.zqh7y.showonce.service.over

import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager.LayoutParams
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

/** A question doesn't lie on what it asks about, and the bar not on the keys he needs. */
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

    private val sheet get() = overlays.views.filterIsInstance<SheetView>().single()
    private val bar get() = overlays.views.filterIsInstance<BarView>().single()

    /** Where it lies on the phone. Up to version 11 Android counts from below the status bar. */
    private fun place(v: View): Box {
        val most = View.MeasureSpec.makeMeasureSpec(area.height, View.MeasureSpec.AT_MOST)
        v.measure(View.MeasureSpec.makeMeasureSpec(area.width, View.MeasureSpec.EXACTLY), most)
        val p = v.layoutParams as LayoutParams
        val whole = Build.VERSION.SDK_INT >= 31
        val top = when {
            p.gravity == Gravity.BOTTOM && whole -> service.resources.displayMetrics.heightPixels.coerceAtLeast(area.bottom) - p.y - v.measuredHeight
            p.gravity == Gravity.BOTTOM -> area.bottom - p.y - v.measuredHeight
            whole -> p.y
            else -> area.top + p.y
        }
        return Box(area.left, top, area.right, top + v.measuredHeight)
    }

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
        assertThat(place(sheet).bottom).isEqualTo(area.bottom)
    }

    /** @return false when nothing took the finger. */
    private fun finger(from: Pair<Float, Float>, by: Int) {
        val s = sheet
        val at = place(s)
        s.layout(0, 0, s.measuredWidth, s.measuredHeight)
        val began = SystemClock.uptimeMillis()
        fun send(action: Int, moved: Float) {
            // The window goes with the finger, so inside of it the finger stands still.
            val now = place(s)
            val e = MotionEvent.obtain(began, SystemClock.uptimeMillis(), action, from.first, at.top + from.second + moved, 0)
            e.offsetLocation(0f, -now.top.toFloat())
            s.dispatchTouchEvent(e)
            e.recycle()
        }
        send(MotionEvent.ACTION_DOWN, 0f)
        for (i in 1..10) send(MotionEvent.ACTION_MOVE, by * i / 10f)
        send(MotionEvent.ACTION_UP, by.toFloat())
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun View.all(): List<View> = if (this is android.view.ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } + this else listOf(this)
    private fun word(text: String) = sheet.all().filterIsInstance<TextView>().first { it.text.toString() == text }

    @Test
    fun `a finger pulls it away, but never off the screen`() {
        ask()
        val before = place(sheet)
        finger(dp(6).toFloat() to dp(6).toFloat(), -dp(100))
        assertThat(place(sheet).top).isAtMost(before.top - dp(80))
        assertThat(place(sheet).top).isAtLeast(before.top - dp(101))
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
        val r = android.graphics.Rect(0, 0, word("Send").width, word("Send").height).also { s.offsetDescendantRectToMyCoords(word("Send"), it) }
        finger(r.exactCenterX() to r.exactCenterY(), 1)
        assertThat(pressed).isEqualTo(1)
        finger(dp(6).toFloat() to dp(6).toFloat(), 2)
        assertThat(place(sheet)).isEqualTo(before)
    }

    @Test
    fun `TalkBack can move it to both ends`() {
        ask()
        val words = word("What did you press?")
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
        overlays.working(null, "Your turn: type the password", 0f, listOf(Answer("Go on") {}, Answer("Stop") {}))
        overlays.typing(field, send.map { Wanted(it, soft = false) }, keys)
        val at = place(bar)
        assertWithMessage("the bar $at on the field $field").that(at.intersect(field)).isNull()
        assertWithMessage("the bar $at on the keys at $keys").that(at.bottom).isAtMost(keys)
        for (s in send) assertWithMessage("the bar $at on $s").that(at.intersect(s)).isNull()
    }

    private val top get() = Box(dp(16), area.top + dp(6), dp(230), area.top + dp(54))

    @Test
    fun `the field is at the top, so the bar is just above the keys`() {
        val keys = area.bottom - dp(260)
        types(keys, top, Box(dp(240), area.top + dp(6), dp(310), area.top + dp(54)))
        assertThat(place(bar).bottom).isEqualTo(keys)
        // The keyboard is gone, and the bar follows it down.
        overlays.typing(top, emptyList(), null)
        assertThat(place(bar).bottom).isEqualTo(area.bottom)
        // Another field, and it goes back to its usual place.
        overlays.typing(line(area.top + dp(250)), emptyList(), keys)
        assertThat(place(bar).top).isEqualTo(area.top)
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
        overlays.working(null, "Your turn", 0f, listOf(Answer("Stop") {}))
        val keys = area.bottom - dp(170)
        overlays.typing(top, emptyList(), keys)
        assertThat(place(bar).bottom).isAtMost(keys)
    }

    companion object {
        const val SMALL = "w320dp-h569dp-360dpi"
    }
}
