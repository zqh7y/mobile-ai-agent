package com.zqh7y.showonce.time

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.WholeAppTest
import com.zqh7y.showonce.service.ShowOnceService
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import org.junit.After
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/**
 * Somebody has written for half an hour, so there is only the quiet notification. He opens the app, and the question has to
 * be there, also when the keyboard of the app before takes a moment to go away.
 */
class AsksAgainTest : WholeAppTest() {
    private val switch = Robolectric.buildService(ShowOnceService::class.java).create()
    private val service: ShowOnceService = switch.get()
    private val notices get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications

    @After
    fun off() {
        switch.destroy()
    }

    private fun keyboard(isOpen: Boolean) {
        val it = AccessibilityWindowInfo()
        shadowOf(it).setType(AccessibilityWindowInfo.TYPE_INPUT_METHOD)
        shadowOf(service as AccessibilityService).setWindows(if (isOpen) listOf(it) else emptyList())
    }

    /** It is nine o'clock. The task was planned for 8:20, and somebody has been writing since then. */
    private fun writes() {
        lives()
        val from = graph.clock.wall() - 24 * 60 * 60_000
        inFile { graph.store.change { keep(TimePlan(morning.id, Repeat.DAILY, minute = 8 * 60 + 20, from = from)) } }
        keyboard(isOpen = true)
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").run {
            isAccessible = true
            invoke(service)
        }
        finger.until("the notification") { notices.isNotEmpty() }
        assertThat(service.windowsOnTop).isEqualTo(0)
        goesBy(60_000)
    }

    /** The service looks at the windows on a thread of its own. It gets real time for it. */
    private fun goesBy(millis: Long) = repeat((millis / 100).toInt()) {
        finger.pass(100)
        Thread.sleep(3)
    }

    @Test
    fun `the question comes as soon as the keyboard is gone`() {
        writes()
        opens()
        goesBy(1_000)
        assertThat(service.windowsOnTop).isEqualTo(0)
        keyboard(isOpen = false)
        finger.until("the question") { service.windowsOnTop > 0 }
        finger.until("the notification is gone") { notices.isEmpty() }
    }

    @Test
    fun `whoever still writes isn't asked, and the notification stays`() {
        writes()
        opens()
        goesBy(20_000)
        assertThat(service.windowsOnTop).isEqualTo(0)
        assertThat(notices).hasSize(1)
    }
}
