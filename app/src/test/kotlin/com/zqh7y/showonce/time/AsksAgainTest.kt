package com.zqh7y.showonce.time

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.os.Looper
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.WholeAppTest
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.TimeWish
import com.zqh7y.showonce.service.ShowOnceService
import com.zqh7y.showonce.service.over.TimeAnswer
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import org.junit.After
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/**
 * Somebody has written for half an hour, so there is only the quiet notification. He opens the app, and the question has to
 * be there, also when the keyboard of the app before takes a moment to go away. And whatever is on the
 * screen about a time goes away together with that time.
 */
class AsksAgainTest : WholeAppTest() {
    private val switch = Robolectric.buildService(ShowOnceService::class.java).create()
    private val service: ShowOnceService = switch.get()
    private val notices get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications

    /** The app of this test lives on when the next one begins, so it may have nothing left to ask. */
    @After
    fun off() {
        inFile { graph.store.change { forgetPlan(morning.id) } }
        switch.destroy()
    }

    private fun keyboard(isOpen: Boolean) {
        val it = AccessibilityWindowInfo()
        shadowOf(it).setType(AccessibilityWindowInfo.TYPE_INPUT_METHOD)
        shadowOf(service as AccessibilityService).setWindows(if (isOpen) listOf(it) else emptyList())
    }

    /** It is nine o'clock. The task was planned for 8:20, and somebody has been writing since then. */
    private fun writes(waits: Long = 60_000) {
        lives()
        val from = graph.clock.wall() - 24 * 60 * 60_000
        inFile { graph.store.change { keep(TimePlan(morning.id, Repeat.DAILY, minute = 8 * 60 + 20, from = from)) } }
        keyboard(isOpen = true)
        turnsOn()
        finger.until("the notification") { notices.isNotEmpty() }
        assertThat(service.windowsOnTop).isEqualTo(0)
        goesBy(waits)
    }

    private fun turnsOn() {
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").run {
            isAccessible = true
            invoke(service)
        }
    }

    /** The service looks at the windows on a thread of its own. It gets real time for it. */
    private fun goesBy(millis: Long) {
        if (millis > 60_000) return sleeps(millis)
        repeat((millis / 100).toInt()) {
            finger.pass(100)
            Thread.sleep(3)
        }
    }

    /** Long times without anybody who looks at the page. */
    private fun sleeps(millis: Long) = repeat((millis / 250).toInt()) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250))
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

    /** What the user presses, without looking for the word on the page. */
    private fun says(answer: TimeAnswer) {
        val question = ShowOnceService::class.java.getDeclaredField("announcement").run {
            isAccessible = true
            checkNotNull(get(service)) { "nothing was asked" }
        }
        question.javaClass.getMethod("end", TimeAnswer::class.java).invoke(question, answer)
    }

    @Test
    fun `whoever comes right after the notification is asked at once`() {
        writes(waits = 0)
        keyboard(isOpen = false)
        opens()
        goesBy(400)
        assertThat(service.windowsOnTop).isGreaterThan(0)
        assertThat(notices).isEmpty()
    }

    @Test
    fun `a keyboard may stay as long as it likes, and nobody is asked twice`() {
        writes(waits = 0)
        opens()
        goesBy(40_000)
        assertThat(service.windowsOnTop).isEqualTo(0)
        keyboard(isOpen = false)
        goesBy(2_000)
        assertThat(service.windowsOnTop).isGreaterThan(0)
        // He thinks about it for longer than the chat needs until it tells again.
        goesBy(70_000)
        says(TimeAnswer.NOT_TODAY)
        repeat(20) {
            goesBy(100)
            assertThat(service.windowsOnTop).isEqualTo(0)
        }
        goesBy(70_000)
        assertThat(service.windowsOnTop).isEqualTo(0)
        assertThat(notices).isEmpty()
    }

    @Test
    fun `whoever takes the time away while the question is there doesn't see it any more`() {
        writes()
        opens()
        goesBy(1_000)
        keyboard(isOpen = false)
        finger.until("the question") { service.windowsOnTop > 0 }
        graph.tell(Event.Did(Act.RemoveTime(morning.id)))
        finger.until("the question is gone") { service.windowsOnTop == 0 }
        goesBy(5 * 60_000)
        assertThat(service.windowsOnTop).isEqualTo(0)
        assertThat(notices).isEmpty()
    }

    /** It looks at the phone once more before it asks, and that takes a moment. */
    @Test
    fun `a question whose time was taken away just before it doesn't come up`() {
        writes()
        opens()
        keyboard(isOpen = false)
        graph.hands.askAgain(listOf(morning.id))
        graph.tell(Event.Did(Act.RemoveTime(morning.id)))
        goesBy(20_000)
        assertThat(service.windowsOnTop).isEqualTo(0)
        assertThat(notices).isEmpty()
    }

    @Test
    fun `a question that stands on the screen needs no notification`() {
        writes()
        keyboard(isOpen = false)
        opens()
        finger.until("the question") { service.windowsOnTop > 0 }
        finger.until("the notification is gone") { notices.isEmpty() }
        // Every minute it is looked at again.
        repeat(5) {
            goesBy(60_000)
            assertThat(notices).isEmpty()
            assertThat(service.windowsOnTop).isGreaterThan(0)
        }
    }

    // ---- The time is changed or taken away during the countdown -------------------------------------------------------

    /** Planned for a minute from now, and the phone is in use. */
    private fun countsDown() {
        lives()
        turnsOn()
        inFile { graph.store.change { keep(TimePlan(morning.id, Repeat.DAILY, minute = nowMinute() + 1, from = graph.clock.wall())) } }
        finger.until("the countdown") { goesBy(500).let { service.windowsOnTop > 0 } }
        goesBy(3_000)
        assertThat(service.windowsOnTop).isGreaterThan(0)
    }

    private fun nowMinute() = graph.clock.here().toLocalTime().toSecondOfDay() / 60

    private val runs get() = inFile { graph.lastRuns() }

    @Test
    fun `a time that is taken away during the countdown doesn't run and leaves nothing behind`() {
        countsDown()
        graph.tell(Event.Did(Act.RemoveTime(morning.id)))
        finger.until("the countdown is gone") { service.windowsOnTop == 0 }
        goesBy(5 * 60_000)
        assertThat(service.windowsOnTop).isEqualTo(0)
        assertThat(service.pressed).isEqualTo(0)
        assertThat(runs).isEmpty()
        assertThat(notices).isEmpty()
        assertThat(graph.talk.chat.value?.memory?.due).isEmpty()
    }

    @Test
    fun `a time that is changed during the countdown counts down at the new time`() {
        countsDown()
        graph.tell(Event.Did(Act.SetTime(morning.id, TimeWish(Repeat.DAILY, minute = nowMinute() + 4))))
        finger.until("the countdown is gone") { service.windowsOnTop == 0 }
        goesBy(2 * 60_000)
        assertThat(service.windowsOnTop).isEqualTo(0)
        assertThat(runs).isEmpty()
        assertThat(notices).isEmpty()
        finger.until("the countdown at the new time") { goesBy(500).let { service.windowsOnTop > 0 } }
    }
}
