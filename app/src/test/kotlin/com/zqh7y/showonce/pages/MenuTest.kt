package com.zqh7y.showonce.pages

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.Finger
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.pen.Ink
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/** The menu of all chats, pressed word by word. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "en-w411dp-h891dp-mdpi")
class MenuTest {
    private val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val finger = Finger(phone.get())
    private val done = ArrayList<String>()
    private var isThere by mutableStateOf(true)

    @After
    fun end() {
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun say(id: Int, vararg what: Any) = phone.get().getString(id, *what)

    private fun menu(gone: String? = null) {
        val chats = listOf(
            ChatFace("general", null, null, false),
            ChatFace("t1", "Morning", "com.example.courier", true),
            ChatFace("t2", "Alarm", "com.example.clock", true),
            ChatFace("t3", null, null, false),
        )
        val hands = ChatHands(
            { done += "open $it" },
            { done += "new" },
            { id, name -> done += "rename $id $name" },
            { done += "steps $it" },
            { done += "delete $it" },
            { done += "undo" },
            { done += "settings" },
        )
        phone.get().setContent { Paper(Ink.LIGHT) { if (isThere) WithMenu(chats, "t1", gone, hands) { open -> Circled("menu", press = open) } } }
        finger.pass()
        finger.press("menu")
        finger.pass(1_000)
    }

    @Test
    fun `apps come from A to Z, and what has no app yet at the end`() {
        menu()
        val folders = finger.texts.filter { it in listOf("Clock", "Courier", say(R.string.menu_no_app)) }
        assertThat(folders).containsExactly("Clock", "Courier", say(R.string.menu_no_app)).inOrder()
    }

    @Test
    fun `a chat is opened, and the menu goes away`() {
        menu()
        finger.press("Alarm")
        finger.pass(1_500)
        assertThat(done).containsExactly("open t2")
        assertThat(finger.sees("Alarm")).isFalse()
    }

    /** The page springs back and swings a little past its place. Every picture on the way has to be drawn. */
    @Test
    fun `the page can be drawn at every moment while the menu goes away`() {
        menu()
        // As many pictures as a phone shows.
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(8))
        finger.press("Alarm")
        repeat(80) { finger.pass(16) }
        assertThat(finger.sees("Alarm")).isFalse()
    }

    @Test
    fun `another page takes the place of the menu`() {
        menu()
        finger.press(say(R.string.settings_title))
        isThere = false
        finger.pass(1_000)
        assertThat(done).containsExactly("settings")
        assertThat(finger.texts).isEmpty()
    }

    @Test
    fun `a folder is shut, and the search looks into it`() {
        menu()
        finger.press("Clock")
        finger.pass(1_000)
        assertThat(finger.sees("Alarm")).isFalse()
        finger.write(say(R.string.tasks_search), "ala")
        assertThat(finger.sees("Alarm")).isTrue()
        assertThat(finger.sees("Morning")).isFalse()
    }

    @Test
    fun `renaming, the steps, deleting and undo`() {
        menu(gone = "Evening")
        finger.press(say(R.string.menu_more, "Morning"))
        finger.press(say(R.string.menu_delete))
        finger.press(say(R.string.menu_undo))
        finger.press(say(R.string.menu_more, "Alarm"))
        finger.press(say(R.string.menu_steps))
        assertThat(done).containsExactly("delete t1", "undo", "steps t2").inOrder()
        assertThat(finger.sees(say(R.string.deleted, "Evening"))).isTrue()
    }
}
