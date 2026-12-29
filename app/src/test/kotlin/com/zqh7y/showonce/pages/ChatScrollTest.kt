package com.zqh7y.showonce.pages

import android.os.Looper
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.Finger
import com.zqh7y.showonce.chat.Body
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Message
import com.zqh7y.showonce.chat.Who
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

/** Whatever was said last can be seen, also when the keyboard comes and goes at that moment. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w411dp-h891dp-mdpi")
class ChatScrollTest {
    private val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val finger = Finger(phone.get())
    private val talk = Talks(false)
    private var messages by mutableStateOf(emptyList<Message>())
    private var id = 0L

    @After
    fun end() {
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun says(vararg text: String) {
        messages = messages + text.map { Message(++id, 1_000, Who.USER, Body.Wrote(it)) }
    }

    private fun keyboard(high: Int) {
        val i = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, high)).build()
        ViewCompat.dispatchApplyWindowInsets(phone.get().findViewById<ViewGroup>(android.R.id.content).getChildAt(0), i)
    }

    private fun below(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::below)

    private fun bottomOf(text: String): Float? {
        val root = phone.get().findViewById<ViewGroup>(android.R.id.content).getChildAt(0).let { (it as ViewGroup).getChildAt(0) as RootForTest }
        return below(root.semanticsOwner.rootSemanticsNode).firstOrNull { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text } }
            ?.let { it.positionInRoot.y + it.size.height }
    }

    private fun seen(text: String, keyboard: Int, how: String) {
        finger.pass(1_500)
        val bottom = bottomOf(text)
        assertWithMessage("$how: $text ends at $bottom").that(bottom != null && bottom < 891 - keyboard - 54).isTrue()
    }

    @Test
    fun `the newest is seen, whatever the keyboard does`() {
        val words = ChatWords(phone.get(), hours24 = true)
        says(*Array(14) { "old $it" })
        phone.get().setContent { Paper(Ink.LIGHT) { ChatPage(messages, talk.today, words, { null }) {} } }
        seen("old 13", 0, "at the beginning")
        keyboard(300)
        seen("old 13", 300, "keyboard up")
        keyboard(0)
        says("a1", "a2")
        seen("a2", 0, "sent while it goes away")
        for (step in 1..6) {
            keyboard(step * 50)
            if (step == 3) says("b1")
            if (step == 5) says("b2 long ".repeat(30))
            finger.pass(16)
        }
        seen("b2 long ".repeat(30), 300, "sent while it comes up")
        keyboard(0)
        finger.pass(32)
        keyboard(300)
        says("c1")
        finger.pass(16)
        says("c2")
        seen("c2", 300, "away and back, then an answer")
    }
}
