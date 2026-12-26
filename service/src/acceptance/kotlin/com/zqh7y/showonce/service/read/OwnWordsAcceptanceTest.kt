package com.zqh7y.showonce.service.read

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.service.TestService
import com.zqh7y.showonce.service.over.DotPlace
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * "Yes", "Stop" and "Pay" on our own bubble are no part of the page. On Android 9, because Robolectric knows no windows with
 * something in them on newer ones.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w360dp-h640dp-xhdpi")
class OwnWordsAcceptanceTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()

    @Suppress("DEPRECATION")
    private fun node(app: String, text: String?, box: Rect) = AccessibilityNodeInfo.obtain().apply {
        packageName = app
        className = if (text == null) "android.widget.FrameLayout" else "android.widget.Button"
        this.text = text
        isVisibleToUser = true
        isEnabled = true
        isClickable = text != null
        setBoundsInScreen(box)
    }

    @Suppress("DEPRECATION")
    private fun window(kind: Int, app: String, layer: Int, active: Boolean, box: Rect, word: String) = AccessibilityWindowInfo.obtain().apply {
        shadowOf(this).let {
            it.setType(kind)
            it.setId(layer)
            it.setLayer(layer)
            it.setActive(active)
            it.setBoundsInScreen(box)
            it.setRoot(node(app, null, box).also { root -> shadowOf(root).addChild(node(app, word, box)) })
        }
    }

    @Test
    fun `nothing on the bubble is read as the page, also while a finger lies on it`() {
        for (held in listOf(false, true)) {
            // A window that is touched becomes the active one.
            shadowOf(service).setWindows(
                listOf(
                    window(AccessibilityWindowInfo.TYPE_APPLICATION, "com.chat", 1, !held, Rect(0, 0, 720, 1_280), "Send"),
                    window(AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY, service.packageName, 2, held, Rect(100, 60, 600, 400), "Pay now"),
                ),
            )
            val s = ScreenReader(service, { 1_000L }) {}.read().screen
            assertWithMessage("a finger on it: $held").that(s.nodes.mapNotNull { it.text }).containsExactly("Send")
            assertThat(s.packageName).isEqualTo("com.chat")
            assertThat(s.windows.map { it.kind }).containsExactly(WindowKind.OURS, WindowKind.APP)
            // And it doesn't go out of its own way.
            assertThat(DotPlace.wanted(s).map { it.box.top }).doesNotContain(60)
        }
    }
}
