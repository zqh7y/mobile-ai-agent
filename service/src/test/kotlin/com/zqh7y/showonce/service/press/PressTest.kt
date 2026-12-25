package com.zqh7y.showonce.service.press

import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.screen
import com.zqh7y.showonce.service.TestClock
import com.zqh7y.showonce.service.TestService
import com.zqh7y.showonce.service.read.Snapshot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The last check before something is pressed. Everything that can go wrong in this moment ends without a press. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class PressTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val clock = TestClock()
    private var running = true
    private var noTouch = emptySet<String>()
    private val press = Press(service, Handler(Looper.getMainLooper()), clock, { running }, { noTouch }, {})
    private val done = ArrayList<String>()

    /** A page, and Android's own things for it that write down what is done to them. */
    private inner class Page(app: String = "com.example.app", build: ScreenBuilder.() -> Unit) {
        val screen: Screen = screen(app, build = build)
        val live = screen.nodes.map(::live)
        val look = Look(screen)
        val snapshot = Snapshot(screen, live, 0, 0, hides = false, late = false, split = false)

        @Suppress("DEPRECATION")
        private fun live(n: Node): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
            setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom))
            isVisibleToUser = n.visible
            isEnabled = n.enabled
            isClickable = n.clickable
            isEditable = n.editable
            isPassword = n.password
            viewIdResourceName = n.viewId
            text = n.text
            contentDescription = n.description
            shadowOf(this).setRefreshReturnValue(true)
            shadowOf(this).setOnPerformActionListener { action, with ->
                done += "$action ${n.text ?: n.description ?: n.hint}"
                val typed = with?.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE)
                if (typed != null) text = typed
                true
            }
        }

        fun press(node: Int, reason: Reason = Reason.RUN) = press.press(Target.Thing(snapshot, look, node), reason)
    }

    private var go = 0
    private val shift = Page { go = button("Go online", id = "go") }

    @Test
    fun `presses the button that was seen`() {
        assertThat(shift.press(go)).isEqualTo(Outcome.DONE)
        assertThat(done).containsExactly("${AccessibilityNodeInfo.ACTION_CLICK} Go online")
        assertThat(press.count).isEqualTo(1)
    }

    @Test
    fun `nothing is pressed after stop`() {
        running = false
        assertThat(shift.press(go)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
    }

    @Test
    fun `nothing is pressed when the button says something else now`() {
        shift.live[go].text = "Go offline"
        assertThat(shift.press(go)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
    }

    @Test
    fun `nothing is pressed when the button moved, went away or can't be pressed any more`() {
        shift.live[go].setBoundsInScreen(Rect(0, 900, 300, 1_000))
        assertThat(shift.press(go)).isEqualTo(Outcome.CHANGED)
        val gone = Page { go = button("Go online") }
        shadowOf(gone.live[go]).setRefreshReturnValue(false)
        assertThat(gone.press(go)).isEqualTo(Outcome.CHANGED)
        val grey = Page { go = button("Go online") }
        grey.live[go].isEnabled = false
        assertThat(grey.press(go)).isEqualTo(Outcome.CHANGED)
        val hidden = Page { go = button("Go online") }
        hidden.live[go].isVisibleToUser = false
        assertThat(hidden.press(go)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
        assertThat(press.count).isEqualTo(0)
    }

    @Test
    fun `money is never pressed in a run, whoever asks for it`() {
        var pay = 0
        val shop = Page("com.shop") {
            text("Total: $24.90")
            pay = button("Pay now", id = "pay")
        }
        assertThat(shop.press(pay)).isEqualTo(Outcome.CHANGED)
        val box = shop.screen.nodes[pay].box
        assertThat(press.press(Target.Place(shop.look, box.centerX.toFloat(), box.centerY.toFloat()), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
        // But the user may press it himself while the glass is there.
        assertThat(shop.press(pay, Reason.PASSED_ON)).isEqualTo(Outcome.DONE)
    }

    @Test
    fun `nothing is ever pressed in a bank`() {
        var next = 0
        val bank = Page("com.revolut.revolut") { next = button("Next") }
        assertThat(bank.press(next)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
    }

    @Test
    fun `nothing is pressed, scrolled or swiped in an app the user wants to be left alone`() {
        noTouch = setOf("com.example.app")
        assertThat(shift.press(go)).isEqualTo(Outcome.CHANGED)
        assertThat(press.press(Target.Scroller(shift.snapshot, shift.look, 0, true), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        val up = listOf(Track(listOf(300f to 900f, 300f to 200f), 0, 200))
        assertThat(press.press(Target.Fingers(up, shift.look), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        // A run always knows where it is. Without a page nothing moves.
        noTouch = emptySet()
        assertThat(press.press(Target.Fingers(up), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
        assertThat(press.count).isEqualTo(0)
    }

    @Test
    fun `types and checks that the text is there`() {
        var field = 0
        val chat = Page { field = field(hint = "Message", id = "entry") }
        assertThat(press.press(Target.Field(chat.snapshot, chat.look, field, "Hi Anna"), Reason.RUN)).isEqualTo(Outcome.DONE)
        assertThat(chat.live[field].text.toString()).isEqualTo("Hi Anna")
        assertThat(done).containsExactly("${AccessibilityNodeInfo.ACTION_SET_TEXT} Message")
    }

    /** Android gives up after five seconds and says "no". The app may still do it. */
    @Test
    fun `no answer in time is no refusal`() {
        for ((millis, how) in listOf(0L to Outcome.REFUSED, 900L to Outcome.REFUSED, 5_000L to Outcome.UNSURE, 5_040L to Outcome.UNSURE)) {
            shadowOf(shift.live[go]).setOnPerformActionListener { _, _ ->
                clock.now += millis
                false
            }
            assertThat(shift.press(go)).isEqualTo(how)
        }
    }

    @Test
    fun `a text that arrived is there, whatever Android says about it`() {
        var field = 0
        val chat = Page { field = field(hint = "Message", id = "entry") }
        shadowOf(chat.live[field]).setOnPerformActionListener { _, with ->
            clock.now += 5_000
            with?.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE)?.let { chat.live[field].text = it }
            false
        }
        assertThat(press.press(Target.Field(chat.snapshot, chat.look, field, "Hi Anna"), Reason.RUN)).isEqualTo(Outcome.DONE)
    }

    @Test
    fun `a finger of the user in the middle of typing ends it, and nothing more is done`() {
        var field = 0
        val chat = Page { field = field(hint = "Message", id = "entry") }
        shadowOf(chat.live[field]).setOnPerformActionListener { action, _ ->
            done += "$action"
            running = false
            false
        }
        assertThat(press.press(Target.Field(chat.snapshot, chat.look, field, "Hi Anna"), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(done).containsExactly("${AccessibilityNodeInfo.ACTION_SET_TEXT}")
    }

    @Test
    fun `a password is never typed`() {
        var field = 0
        val login = Page { field = field(hint = "Password", id = "pw", password = true) }
        assertThat(press.press(Target.Field(login.snapshot, login.look, field, "1234"), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
    }

    @Test
    fun `a press by name makes one echo, the next touch is the user`() {
        shift.press(go)
        clock.now += 50
        assertThat(press.isOwnTouch(clock.now, finger = false)).isTrue()
        assertThat(press.isOwnTouch(clock.now, finger = false)).isFalse()
    }

    @Test
    fun `a real finger is never taken for ours`() {
        shift.press(go)
        assertThat(press.isOwnTouch(clock.now, finger = true)).isFalse()
        assertThat(press.isOwnTouch(clock.now, finger = false)).isTrue()
    }

    @Test
    fun `an echo that never came is forgotten`() {
        shift.press(go)
        clock.now += 10_000
        assertThat(press.isOwnTouch(clock.now, finger = false)).isFalse()
    }
}
