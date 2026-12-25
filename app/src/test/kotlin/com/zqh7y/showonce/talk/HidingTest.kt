package com.zqh7y.showonce.talk

import android.app.Application
import android.app.NotificationManager
import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.AppGraph
import com.zqh7y.showonce.MemorySafe
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.ShowOnceService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowWindowManagerImpl
import org.robolectric.util.ReflectionHelpers
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList

/**
 * An app hides its presses in one show, and in the next one the glass is there from the beginning: from the service
 * through the file and back. On Android 9, because Robolectric knows no windows with something in them on
 * newer ones.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h640dp-xhdpi")
class HidingTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val graph = AppGraph(app, Store(app, MemorySafe()), scope).also { it.start() }
    private val service = Robolectric.buildService(ShowOnceService::class.java).create().get()
    private val pressed = CopyOnWriteArrayList<String>()

    init {
        // Robolectric doesn't give the app the permission its notification needs. The frame is there without it, too.
        shadowOf(service.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        // Only Android itself may call it.
        ReflectionHelpers.callInstanceMethod<Unit>(service, "onServiceConnected")
    }

    @After
    fun tidy() {
        service.onUnbind(null)
        Link.host = null
        scope.cancel()
    }

    /** Lets a little time pass again and again until it is so. The file is read and written on threads of its own. */
    private fun pass(most: Long = 10_000, until: () -> Boolean): Boolean {
        repeat((most / 20).toInt()) {
            repeat(3) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(1)
            }
            if (until()) return true
            ShadowSystemClock.advanceBy(Duration.ofMillis(20))
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun node(of: String, type: String, text: String?, box: Rect): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        packageName = of
        className = type
        this.text = text
        isVisibleToUser = true
        isEnabled = true
        isClickable = type.endsWith("Button")
        setBoundsInScreen(box)
        shadowOf(this).setRefreshReturnValue(true)
        shadowOf(this).setOnPerformActionListener { _, _ -> pressed.add(text.orEmpty()) }
    }

    /** @param drawn the page draws everything itself, and says nothing about a press. */
    @Suppress("DEPRECATION")
    private fun page(of: String, drawn: Boolean) {
        val whole = Rect(0, 0, 720, 1_280)
        val root = node(of, if (drawn) "androidx.compose.ui.platform.ComposeView" else "android.widget.FrameLayout", null, whole)
        val inside = listOf(
            node(of, "android.widget.TextView", "Notes", Rect(0, 60, 700, 120)),
            node(of, "android.widget.TextView", "Shopping list", Rect(0, 200, 700, 260)),
            node(of, "android.widget.Button", "New note", BUTTON),
        )
        inside.forEach(shadowOf(root)::addChild)
        val w = AccessibilityWindowInfo.obtain()
        shadowOf(w).apply {
            setType(AccessibilityWindowInfo.TYPE_APPLICATION)
            setId(1)
            setLayer(1)
            setActive(true)
            setBoundsInScreen(whole)
            setRoot(root)
        }
        shadowOf(service).setWindows(listOf(w))
    }

    private val heard = CopyOnWriteArrayList<Any>()
    private val glassOrdered get() = Order.Glass(true) in heard

    /** Shows until the red frame may come, which is when a press would be heard. */
    private fun show() {
        heard.clear()
        assertThat(service.show(ShowRequest("s", fromHome = false)) { heard += it }).isTrue()
        assertWithMessage("ready").that(pass { READY in heard }).isTrue()
    }

    private fun cancel() {
        service.stop()
        assertThat(pass { service.doing == Doing.NOTHING }).isTrue()
    }

    private fun glass(): View = Shadow.extract<ShadowWindowManagerImpl>(service.getSystemService(WindowManager::class.java)).views.single {
        val p = it.layoutParams as WindowManager.LayoutParams
        p.width == WindowManager.LayoutParams.MATCH_PARENT && p.height == p.width && p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE == 0
    }

    @Test
    fun `an app that hid its presses once gets the glass from the beginning, and its first press is caught`() {
        assertThat(pass { graph.store.opening.value != null }).isTrue()
        page(APP, drawn = false)
        show()
        assertThat(glassOrdered).isFalse()
        cancel()

        page(APP, drawn = true)
        show()
        assertThat(glassOrdered).isTrue()
        assertThat(heard).contains(Order.Hides(APP))
        cancel()
        assertWithMessage("kept in the file").that(pass { APP in graph.store.settings.value.hiding }).isTrue()

        // The page from the beginning. Nothing on it says that it hides something, but the app remembers.
        page(APP, drawn = false)
        show()
        assertThat(glassOrdered).isTrue()
        assertThat(heard).doesNotContain(Order.Hides(APP))
        val glass = glass()
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            glass.dispatchTouchEvent(MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, BUTTON.exactCenterX(), BUTTON.exactCenterY(), 0))
            ShadowSystemClock.advanceBy(Duration.ofMillis(50))
        }
        // Opening the app is one step, the press is the second.
        assertThat(pass { Order.Count(2) in heard }).isTrue()
        assertThat(heard).doesNotContain(Order.Missed)
        assertThat(pass { pressed.isNotEmpty() }).isTrue()
        assertThat(pressed).containsExactly("New note")
        cancel()

        // Nobody else gets it.
        page("com.other", drawn = false)
        show()
        assertThat(glassOrdered).isFalse()
    }

    private companion object {
        const val APP = "com.notes"

        /** What the service tells a test when the red frame may come. */
        const val READY = "ready"
        val BUTTON = Rect(100, 600, 500, 700)
    }
}
