package com.zqh7y.showonce.pages

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.R
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.chat.Began
import com.zqh7y.showonce.chat.Chat
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Conversation
import com.zqh7y.showonce.chat.Effect
import com.zqh7y.showonce.chat.Errand
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.Memory
import com.zqh7y.showonce.chat.Power
import com.zqh7y.showonce.chat.World
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.tokens.Moment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import com.zqh7y.showonce.service.R as ServiceR

/**
 * "Someone whose hands shake" is one of the five people this app is made for. Such a finger often comes down twice.
 * The second time must not answer a question nobody has read yet. "When it isn't sure, it asks" is worth nothing then.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w360dp-h740dp-mdpi")
class ShakingHandsAcceptanceTest {
    private lateinit var activity: ComponentActivity

    private fun shows(page: @Composable () -> Unit) {
        activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { Paper(Ink.LIGHT) { page() } }
        pass(500)
    }

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)

    private fun find(v: View, word: String): Pair<Float, Float>? {
        if (v is RootForTest) find(v.semanticsOwner.rootSemanticsNode, word)?.let { return it }
        return (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it), word) } }
    }

    private fun find(n: SemanticsNode, word: String): Pair<Float, Float>? {
        val says = n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == word }
        if (says && n.config.getOrNull(SemanticsActions.OnClick) != null) return n.boundsInWindow.center.let { it.x to it.y }
        return n.children.firstNotNullOfOrNull { find(it, word) }
    }

    private fun touch(at: Pair<Float, Float>) {
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.first, at.second, 0)
            activity.window.decorView.dispatchTouchEvent(e)
            e.recycle()
            pass(60)
        }
    }

    /** Twice on the same place, a fifth of a second apart. */
    private fun shakes(word: String) {
        val at = checkNotNull(find(activity.window.decorView, word)) { "there is no \"$word\", only ${chat.messages.map { it.choices }}" }
        touch(at)
        pass(140)
        touch(at)
        pass(500)
    }

    // ---- The chat, with everything it really says -------------------------------------------------------------------

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val began = ZonedDateTime.of(2026, 12, 25, 9, 0, 0, 0, ZoneId.of("Europe/Berlin"))
    private val now get() = began.plus(SystemClock.uptimeMillis(), ChronoUnit.MILLIS)
    private val words = ChatWords(app, hours24 = true)
    private val tasks = LinkedHashMap<String, Task>()
    private var ran = false
    private var chat by mutableStateOf(
        Chat(memory = Memory(terms = 1, power = Power.ON, lastUsed = millis(), errand = Errand.New("t1", "salt"), begun = Began(moment()))),
    )

    private fun millis() = now.toInstant().toEpochMilli()

    private fun moment() = Moment(millis(), millis(), 1)

    private fun tell(e: Event) {
        val world = World(now, moment(), "salt", tasks.values.toList(), on = true, settings = Settings(agreedAt = 1))
        val reply = Conversation.on(e, chat, world)
        for (f in reply.effects) {
            if (f is Effect.Keep) tasks[f.task.id] = f.task
            if (f is Effect.Run) ran = true
        }
        chat = reply.chat
    }

    /** Writes something into a list and deletes something else: two questions, then the name, then the first try. */
    private fun shown(vararg steps: Step) {
        tell(Event.ShowEnded(Shown(steps.toList(), ShowEnd.DONE)))
        shows { ChatPage(chat.messages, now.toLocalDate(), words, face = { null }, tell = ::tell) }
    }

    private val place = Place(0.1f, 0.4f, 0.9f, 0.5f)
    private fun mark(role: Role, text: String? = null, hint: String? = null) = Mark("com.list", role = role, text = text, hint = hint, place = place)

    private val open = Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = "com.list", appName = "List"))
    private val type = Step("type", StepKind.TYPE, mark(Role.FIELD, hint = "New line"), values = StepValues(text = "Milk"))
    private val delete = Step("delete", StepKind.PRESS, mark(Role.BUTTON, "Delete list"), once = true)

    private fun answered() = chat.messages.count { it.chosen != null }

    @Test
    fun `a finger that comes down twice answers one question, not two`() {
        shown(open, type, delete)
        assertThat(find(activity.window.decorView, activity.getString(R.string.app_presses))).isNull()
        shakes(activity.getString(R.string.same_text))
        assertWithMessage("answered questions").that(answered()).isEqualTo(1)
    }

    @Test
    fun `a finger that comes down twice on the name doesn't start the task`() {
        shown(open, Step("press", StepKind.PRESS, mark(Role.BUTTON, "Refresh")))
        shakes(activity.getString(R.string.ok))
        assertThat(tasks.values.single().name).isNotEmpty()
        assertWithMessage("the task runs").that(ran).isFalse()
    }

    @Test
    fun `a finger that comes down twice on start over deletes nothing`() {
        for (scale in listOf(1f, 1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            var gone = 0
            shows { NotNowPage(again = {}, startOver = { gone++ }) }
            shakes(activity.getString(R.string.no_open_over))
            assertWithMessage("deleted, with the text at ${(scale * 100).toInt()}%").that(gone).isEqualTo(0)
            assertThat(find(activity.window.decorView, activity.getString(ServiceR.string.choice_no))).isNotNull()
        }
    }
}
