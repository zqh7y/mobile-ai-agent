package com.zqh7y.showonce.service.over

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.TestService
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class AnnouncementTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val overlays = Overlays(service, Paper(service, Ink.LIGHT))
    private val answers = ArrayList<TimeAnswer?>()
    private var dark = false
    private var busy = false
    private val it = Announcement(overlays, service, Handler(Looper.getMainLooper()), { dark }, { then -> then(busy) }) { answers += it }

    private val windows: List<View>
        get() = Shadow.extract<ShadowWindowManagerImpl>(service.getSystemService(WindowManager::class.java)).views

    private fun words() = windows.flatMap { it.said() }
    private fun press(word: String) = windows.firstNotNullOf { it.button(word) }.performClick()

    /** And a moment more, because a phone is never exactly on time. */
    private fun later(seconds: Long) = ShadowLooper.idleMainLooper(seconds * 1_000 + 300, TimeUnit.MILLISECONDS)

    @Test
    fun `counts down from ten and starts by itself`() {
        it.countDown("Morning")
        assertThat(words()).containsExactly("“Morning” starts in 10", "Now", "Not today")
        later(4)
        assertThat(words()).contains("“Morning” starts in 6")
        assertThat(answers).isEmpty()
        later(6)
        assertThat(answers).containsExactly(TimeAnswer.RAN_OUT)
        assertThat(windows).isEmpty()
        later(20)
        assertThat(answers).hasSize(1)
    }

    @Test
    fun `not today`() {
        it.countDown("Morning")
        later(3)
        press("Not today")
        later(30)
        assertThat(answers).containsExactly(TimeAnswer.NOT_TODAY)
        assertThat(windows).isEmpty()
    }

    @Test
    fun `now`() {
        it.countDown("Morning")
        press("Now")
        later(30)
        assertThat(answers).containsExactly(TimeAnswer.RUN)
    }

    @Test
    fun `one question for several tasks, and nothing starts without an answer`() {
        it.ask(listOf("Morning", "Plants"))
        assertThat(words()).containsExactly("It’s time for “Morning”, “Plants”. Run it?", "Run it", "Not today")
        later(600)
        assertThat(answers).isEmpty()
        press("Run it")
        assertThat(answers).containsExactly(TimeAnswer.RUN)
        assertThat(windows).isEmpty()
    }

    @Test
    fun `starts nothing in the dark, even when nobody told that the light went out`() {
        it.countDown("Morning")
        later(8)
        dark = true
        later(1)
        assertThat(answers).containsExactly(null)
        assertThat(windows).isEmpty()
        dark = false
        later(30)
        assertThat(answers).hasSize(1)
    }

    @Test
    fun `the time stands still while a finger is on it`() {
        it.countDown("Morning")
        later(8)
        val now = android.os.SystemClock.uptimeMillis()
        fun finger(action: Int) = overlays.bubbles.single().dispatchTouchEvent(android.view.MotionEvent.obtain(now, now, action, 1f, 1f, 0))
        finger(android.view.MotionEvent.ACTION_DOWN)
        later(20)
        assertThat(answers).isEmpty()
        finger(android.view.MotionEvent.ACTION_UP)
        later(5)
        assertThat(answers).containsExactly(TimeAnswer.RAN_OUT)
    }

    /** A call, a keyboard, a map: what that is, the service knows. */
    @Test
    fun `whoever begins to do something else isn't disturbed, also in the last second`() {
        for (second in listOf(3L, 10L)) {
            answers.clear()
            busy = false
            val bar = Announcement(overlays, service, Handler(Looper.getMainLooper()), { dark }, { then -> then(busy) }) { answers += it }
            bar.countDown("Morning")
            later(second - 1)
            assertThat(answers).isEmpty()
            busy = true
            later(1)
            assertThat(answers).containsExactly(null)
            assertThat(windows).isEmpty()
            busy = false
            later(30)
            assertThat(answers).hasSize(1)
        }
    }

    @Test
    fun `goes away without an answer when the screen goes off`() {
        it.countDown("Morning")
        later(2)
        it.end(null)
        later(30)
        assertThat(answers).containsExactly(null)
        assertThat(windows).isEmpty()
        assertThat(shadowOf(Looper.getMainLooper()).isIdle).isTrue()
    }

    /** TalkBack is on "Not today", or a finger is on its way there. */
    @Test
    fun `the time stands still while the bubble is read aloud`() {
        val manager = shadowOf(service.getSystemService(AccessibilityManager::class.java))
        manager.setEnabled(true)
        manager.setTouchExplorationEnabled(true)
        it.countDown("Morning")
        later(3)
        val word = checkNotNull(overlays.bubbles.single().button("Not today"))
        for (action in listOf(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS)) {
            word.performAccessibilityAction(action, null)
            assertThat(overlays.isRead).isEqualTo(action == AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
            if (overlays.isRead) later(30)
            assertThat(answers).isEmpty()
        }
        word.isHovered = true
        later(30)
        assertThat(answers).isEmpty()
        word.isHovered = false
        later(10)
        assertThat(answers).containsExactly(TimeAnswer.RAN_OUT)
    }

    @Test
    fun `whoever told the phone to wait longer gets more seconds`() {
        val slow = Announcement(overlays, service, Handler(Looper.getMainLooper()), { dark }, time = { 30_000L }) { answers += it }
        slow.countDown("Morning")
        assertThat(words()).contains("“Morning” starts in 30")
        later(25)
        assertThat(answers).isEmpty()
        later(6)
        assertThat(answers).containsExactly(TimeAnswer.RAN_OUT)
    }
}
