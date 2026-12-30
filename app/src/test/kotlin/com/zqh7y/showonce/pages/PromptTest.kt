package com.zqh7y.showonce.pages

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.Finger
import com.zqh7y.showonce.R
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.pen.Ink
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Everything around the writing field, pressed word by word. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "en-w411dp-h891dp-mdpi")
class PromptTest {
    private val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val finger = Finger(phone.get())
    private val told = ArrayList<Event>()
    private var opened = 0

    @After
    fun end() {
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun say(id: Int, vararg what: Any) = phone.get().getString(id, *what)

    private fun home() {
        val faces = Samples.tasks(false).associateBy { it.id }
        val words = ChatWords(phone.get(), hours24 = true)
        phone.get().setContent {
            Paper(Ink.LIGHT) {
                ChatPage(talks(false).getValue("chat-home-4"), Talks(false).today, words, { faces[it.id] }, head = Head("Morning", null, false) { opened++ }) { told += it }
            }
        }
        finger.pass()
    }

    @Test
    @Config(sdk = [36], qualifiers = "en-w640dp-h360dp-land-mdpi")
    fun `the first button can be reached on a phone on its side`() {
        phone.get().setContent {
            Paper(Ink.LIGHT) { ChatPage(talks(false).getValue("chat-hello"), Talks(false).today, ChatWords(phone.get(), hours24 = true), { null }) { told += it } }
        }
        finger.pass()
        assertThat(finger.place(say(R.string.try_it)).height).isAtLeast(40f)
        finger.press(say(R.string.try_it))
        assertThat(told).hasSize(1)
    }

    @Test
    fun `behind the plus is a new task and a schedule`() {
        home()
        assertThat(finger.sees(say(R.string.prompt_schedule))).isFalse()
        finger.press(say(R.string.prompt_more))
        finger.press(say(R.string.prompt_schedule))
        assertThat(finger.sees(say(R.string.prompt_schedule))).isFalse()
        finger.press(say(R.string.page_send))
        assertThat(told).containsExactly(Event.Typed("Morning every day at 8:00"))
        told.clear()
        finger.press(say(R.string.prompt_more))
        finger.press(say(R.string.home_record))
        assertThat(told).hasSize(1)
    }

    @Test
    fun `tasks opens the menu, and with nothing written nothing is sent`() {
        home()
        finger.press(say(R.string.prompt_tasks))
        assertThat(opened).isEqualTo(1)
        assertThat(finger.sees(say(R.string.page_send))).isFalse()
        assertThat(told).isEmpty()
    }

    @Test
    fun `a task on the main screen runs, and a new one is recorded`() {
        home()
        finger.press("${say(com.zqh7y.showonce.service.R.string.choice_run)}: Morning")
        finger.press(say(R.string.home_record))
        assertThat(told.first()).isEqualTo(Event.PressedTask("t0"))
        assertThat(told.last() is Event.Chose || told.last() == Event.Did(Act.Show)).isTrue()
    }
}
