package com.zqh7y.showonce.pages

import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.R
import com.zqh7y.showonce.billing.Shelf
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.tokens.Tier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Another app that lies on top of a page can't lead the finger to "Agree" or "Get Plus". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "en-w411dp-h891dp-mdpi")
class CoveredTest {
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

    private fun shows(page: @Composable () -> Unit) {
        activity.setContent { Paper(Ink.LIGHT) { page() } }
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    /** The finger comes the same way as on the phone, and Android has marked it when something lies on top. */
    private fun press(word: String, isCovered: Boolean) {
        val at = checkNotNull(find(activity.window.decorView, word)) { "there is no \"$word\"" }
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val who = MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_FINGER }
            val where = MotionEvent.PointerCoords().apply {
                x = at.first
                y = at.second
            }
            val flags = if (isCovered) MotionEvent.FLAG_WINDOW_IS_OBSCURED else 0
            val e = MotionEvent.obtain(down, down + 50, action, 1, arrayOf(who), arrayOf(where), 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, flags)
            activity.window.decorView.dispatchTouchEvent(e)
            e.recycle()
        }
        idle()
    }

    private fun find(v: View, word: String): Pair<Float, Float>? {
        if (v is RootForTest) find(v.semanticsOwner.rootSemanticsNode, word)?.let { return it }
        return (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it), word) } }
    }

    private fun find(n: SemanticsNode, word: String): Pair<Float, Float>? {
        val says = n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == word }
        if (says && n.config.getOrNull(SemanticsActions.OnClick) != null) return n.boundsInWindow.center.let { it.x to it.y }
        return n.children.firstNotNullOfOrNull { find(it, word) }
    }

    @Test
    fun `nobody agrees through something that lies on top`() {
        var agreed = 0
        shows { AgreePage(agree = { agreed++ }, leave = {}) }
        press(activity.getString(R.string.agree), isCovered = true)
        assertThat(agreed).isEqualTo(0)
        press(activity.getString(R.string.agree), isCovered = false)
        assertThat(agreed).isEqualTo(1)
    }

    @Test
    fun `nobody buys through something that lies on top`() {
        var bought = 0
        shows { PlansPage(Shelf(mapOf(Tier.PLUS to "1", Tier.FOREVER to "2")), plus = { bought++ }, forever = {}, restore = {}, cancel = {}, back = {}) }
        press(activity.getString(R.string.get_plus), isCovered = true)
        assertThat(bought).isEqualTo(0)
        press(activity.getString(R.string.get_plus), isCovered = false)
        assertThat(bought).isEqualTo(1)
    }

    @Test
    fun `the next page takes every finger again`() {
        var pressed = 0
        shows { AgreePage(agree = {}, leave = {}) }
        shows { TokensPage(com.zqh7y.showonce.tokens.TokensNow(1, 100, 1), null, null, back = { pressed++ }) }
        press(activity.getString(R.string.page_back), isCovered = true)
        assertThat(pressed).isEqualTo(1)
    }
}
