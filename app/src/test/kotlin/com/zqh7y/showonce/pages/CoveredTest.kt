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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.R
import com.zqh7y.showonce.billing.Shelf
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.tokens.Tier
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Another app that lies on top of a page can't lead the finger to "Agree" or "Get Plus" (spec 21.1, danger 4). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "en-w411dp-h891dp-mdpi")
class CoveredTest {
    private val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val activity = phone.get()

    /** A page that is still waiting for its next picture would leave the next test without one. */
    @After
    fun end() {
        phone.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun shows(page: @Composable () -> Unit) {
        activity.setContent { Paper(Ink.LIGHT) { page() } }
        idle()
        read()
    }

    /** So long that somebody can have read what is new. */
    private fun read() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))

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

    @Test
    fun `a finger that comes down twice answers only one question`() {
        var deleted = 0
        shows { NotNowPage(again = {}, startOver = { deleted++ }) }
        press(activity.getString(R.string.no_open_over), isCovered = false)
        press(activity.getString(R.string.settings_delete_yes), isCovered = false)
        assertThat(deleted).isEqualTo(0)
        read()
        press(activity.getString(R.string.settings_delete_yes), isCovered = false)
        assertThat(deleted).isEqualTo(1)
    }

    @Test
    fun `one press in the settings turns the app on or off`() {
        val turned = ArrayList<Boolean>()
        var isOn by mutableStateOf(true)
        shows {
            val say = Settings()
            SettingsPage(say, "1", canLock = false, isOn = isOn, turn = {
                turned += it
                isOn = it
            }, change = {}, go = {}, deleteAll = {}, back = {})
        }
        press(activity.getString(R.string.settings_off), isCovered = false)
        press(activity.getString(R.string.settings_on), isCovered = false)
        assertThat(turned).containsExactly(false, true).inOrder()
    }
}
