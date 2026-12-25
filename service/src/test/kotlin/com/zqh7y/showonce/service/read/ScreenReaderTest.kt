package com.zqh7y.showonce.service.read

import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.service.TestService
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Pages without end and apps that hardly answer. On Android 9, because Robolectric knows no windows with
 * something in them on newer ones.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w360dp-h640dp-xhdpi")
class ScreenReaderTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private var now = 1_000L

    /** How long the app needs for one thing on its page. */
    private var slow = 0L
    private val reader = ScreenReader(service, { now.also { now += slow } }) {}

    @Suppress("DEPRECATION")
    private fun node(text: String?, box: Rect): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        packageName = APP
        className = if (text == null) "android.widget.FrameLayout" else "android.widget.Button"
        this.text = text
        isVisibleToUser = true
        isEnabled = true
        isClickable = text != null
        setBoundsInScreen(box)
    }

    /** A root with so many buttons in it. */
    private fun page(buttons: Int, name: String = "Row"): AccessibilityNodeInfo =
        node(null, Rect(0, 0, 720, 1_280)).also { root ->
            repeat(buttons) { i -> shadowOf(root).addChild(node("$name $i", Rect(0, i * 10, 720, i * 10 + 10))) }
        }

    @Suppress("DEPRECATION")
    private fun window(root: AccessibilityNodeInfo, number: Int, active: Boolean): AccessibilityWindowInfo = AccessibilityWindowInfo.obtain().apply {
        shadowOf(this).let {
            it.setType(AccessibilityWindowInfo.TYPE_APPLICATION)
            it.setId(number)
            it.setLayer(number)
            it.setActive(active)
            it.setBoundsInScreen(Rect(0, 0, 720, 1_280))
            it.setRoot(root)
        }
    }

    private fun show(vararg roots: AccessibilityNodeInfo) =
        shadowOf(service).setWindows(roots.mapIndexed { i, r -> window(r, i + 1, active = i == roots.lastIndex) })

    @Test
    fun `a page is read up to its two thousandth thing and not further`() {
        show(page(Screen.MAX_NODES + 1_000))
        val s = reader.read()
        assertThat(s.screen.nodes).hasSize(Screen.MAX_NODES)
        assertThat(s.screen.cut).isTrue()
        assertThat(s.late).isFalse()
        assertThat(s.screen.nodes.drop(1).map { it.text }).isEqualTo(List(Screen.MAX_NODES - 1) { "Row $it" })
        // Every one of them can still be pressed by its number.
        assertThat(s.live(Screen.MAX_NODES - 1)?.text.toString()).isEqualTo("Row ${Screen.MAX_NODES - 2}")
        assertThat(s.live(Screen.MAX_NODES)).isNull()
    }

    @Test
    fun `a page that just fits is whole`() {
        show(page(Screen.MAX_NODES - 1))
        val s = reader.read()
        assertThat(s.screen.nodes).hasSize(Screen.MAX_NODES)
        assertThat(s.screen.cut).isFalse()
    }

    @Test
    fun `the limit never cuts off a dialog on top of a page without end`() {
        show(page(Screen.MAX_NODES + 1_000), page(3, name = "Answer"))
        val s = reader.read().screen
        assertThat(s.cut).isTrue()
        assertThat(s.nodes).hasSize(Screen.MAX_NODES)
        assertThat(s.nodes.mapNotNull { it.text }.take(4)).containsExactly("Answer 0", "Answer 1", "Answer 2", "Row 0").inOrder()
    }

    @Test
    fun `an app that hardly answers doesn't take us with it`() {
        show(page(1_000))
        slow = 10
        val s = reader.read()
        assertThat(s.late).isTrue()
        assertThat(s.screen.cut).isTrue()
        assertThat(s.screen.nodes.size).isIn(100..200)
        assertWithMessage("how long it took").that(s.until - s.at).isIn(1_500L..1_600L)
        // The next page has all its time again.
        slow = 0
        val next = reader.read()
        assertThat(next.late).isFalse()
        assertThat(next.screen.cut).isFalse()
        assertThat(next.screen.nodes).hasSize(1_001)
    }

    @Test
    fun `an app that needs seconds for the first thing gives nothing at all`() {
        show(page(10))
        slow = 2_000
        val s = reader.read()
        assertThat(s.late).isTrue()
        assertThat(s.screen.cut).isTrue()
        assertThat(s.screen.nodes).isEmpty()
    }

    @Suppress("DEPRECATION")
    private fun pressed(s: Snapshot, source: AccessibilityNodeInfo): Int? = s.pressed(
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_CLICKED).apply {
            packageName = APP
            className = "android.widget.Button"
            text += source.text
        },
        source,
        changed = false,
    )

    @Test
    fun `what was pressed behind the limit isn't taken for something else`() {
        val root = page(Screen.MAX_NODES + 1_000)
        show(root)
        val s = reader.read()
        assertThat(pressed(s, root.getChild(5))).isEqualTo(6)
        assertThat(pressed(s, root.getChild(Screen.MAX_NODES + 500))).isNull()
    }

    private companion object {
        const val APP = "com.example.app"
    }
}
