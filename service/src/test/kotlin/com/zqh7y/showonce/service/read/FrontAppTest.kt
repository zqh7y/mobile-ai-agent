package com.zqh7y.showonce.service.read

import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAccessibilityWindowInfo
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** While the app neither watches nor works, it may ask whose page is in front. What stands on it stays there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], shadows = [FrontAppTest.Asked::class])
class FrontAppTest {
    /** A window that writes down what it is asked for. */
    @Implements(AccessibilityWindowInfo::class)
    class Asked : ShadowAccessibilityWindowInfo() {
        var frame: AccessibilityNodeInfo? = null
        val flags = ArrayList<Int>()

        @Implementation
        override fun getRoot(): AccessibilityNodeInfo? = getRoot(0)

        @Implementation(minSdk = 33)
        fun getRoot(what: Int): AccessibilityNodeInfo? = frame.also { flags += what }
    }

    @Suppress("DEPRECATION")
    private fun window(kind: Int, app: String?, active: Boolean = false) = AccessibilityWindowInfo.obtain().also { w ->
        // Only Android itself fills these in.
        ReflectionHelpers.callInstanceMethod<Any?>(w, "setType", ClassParameter.from(Int::class.java, kind))
        ReflectionHelpers.callInstanceMethod<Any?>(w, "setActive", ClassParameter.from(Boolean::class.java, active))
        Shadow.extract<Asked>(w).frame = app?.let { a -> AccessibilityNodeInfo.obtain().apply { packageName = a } }
    }

    private fun AccessibilityWindowInfo.asked() = Shadow.extract<Asked>(this).flags

    @Test
    fun `only the frame of the page in front is asked for, and then it is forgotten`() {
        val map = window(AccessibilityWindowInfo.TYPE_APPLICATION, "com.maps", active = true)
        val below = window(AccessibilityWindowInfo.TYPE_APPLICATION, "com.chat")
        val bars = window(AccessibilityWindowInfo.TYPE_SYSTEM, "com.android.systemui")
        var forgotten = 0
        assertThat(FrontApp.of(listOf(bars, below, map)) { forgotten++ }).isEqualTo("com.maps")
        assertThat(map.asked()).containsExactly(0)
        assertThat(below.asked() + bars.asked()).isEmpty()
        assertThat(forgotten).isEqualTo(1)
    }

    @Test
    fun `nothing in front, nothing asked`() {
        val bars = window(AccessibilityWindowInfo.TYPE_SYSTEM, "com.android.systemui")
        assertThat(FrontApp.of(listOf(bars)) {}).isNull()
        assertThat(FrontApp.of(emptyList()) {}).isNull()
        assertThat(bars.asked()).isEmpty()
    }
}
