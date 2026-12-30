package com.zqh7y.showonce.pages

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.Finger
import com.zqh7y.showonce.R
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.Answer
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Notes
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.talk.Faces
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import com.zqh7y.showonce.service.R as ServiceR

/** The list of all tasks and the page of one task, pressed word by word. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "en-w411dp-h891dp-mdpi")
class TaskPagesTest {
    private val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val activity = phone.get()
    private val finger = Finger(activity)
    private val done = ArrayList<String>()

    @After
    fun end() {
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun say(id: Int) = activity.getString(id)

    private fun shows(page: @Composable () -> Unit) {
        activity.setContent { Paper(Ink.LIGHT) { page() } }
        finger.pass()
    }

    private fun list(ru: Boolean = false, n: Int = 12) = shows {
        TasksPage(Samples.tasks(ru).take(n), run = { done += "run $it" }, open = { done += "open $it" }, new = { done += "new" }, back = { done += "back" })
    }

    // ---- All tasks --------------------------------------------------------------------------------------------------

    @Test
    fun `the search leaves only what was looked for`() {
        list()
        finger.write(say(R.string.tasks_search), " STREAK")
        assertThat(finger.sees("Streaks")).isTrue()
        assertThat(finger.sees("Morning")).isFalse()
        finger.press("Streaks")
        finger.press(activity.getString(R.string.more_of, "Streaks"))
        assertThat(done).containsExactly("run t1", "open t1").inOrder()

        finger.write(say(R.string.tasks_search), "xyz")
        assertThat(finger.sees("Streaks")).isFalse()
        assertThat(finger.sees(say(R.string.tasks_none_found))).isTrue()

        finger.write(say(R.string.tasks_search), "")
        assertThat(finger.sees("Morning")).isTrue()
    }

    /** Hardly anybody writes the two dots. */
    @Test
    fun `e finds the letter with two dots`() {
        list(ru = true)
        finger.write(say(R.string.tasks_search), "отчет")
        assertThat(finger.sees("Отчёт для бухгалтерии")).isTrue()
        assertThat(finger.sees("Утро")).isFalse()
    }

    @Test
    fun `the last of many tasks can be reached, and it is the one that runs`() {
        list()
        finger.press("Meter readings")
        assertThat(done).containsExactly("run t11")
    }

    @Test
    fun `new and back do what they say, and among a few nobody has to search`() {
        list(n = 2)
        assertThat(finger.sees(say(R.string.tasks_search))).isFalse()
        finger.press(say(R.string.show_new))
        finger.press(say(R.string.page_back))
        assertThat(done).containsExactly("new", "back").inOrder()
    }

    // ---- One task ---------------------------------------------------------------------------------------------------

    private val notes = "com.example.notes"
    private val task = Task(
        "t1",
        "Morning",
        listOf(
            Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = notes, appName = "Notes")),
            Step("s2", StepKind.PRESS, Mark(notes, role = Role.BUTTON, place = Place(0.4f, 0.4f, 0.6f, 0.5f), text = "New")),
            Step("s3", StepKind.TYPE, Mark(notes, role = Role.FIELD, place = Place(0f, 0.1f, 1f, 0.2f), hint = "Title"), values = StepValues(text = "Milk")),
        ),
    )
    private val plan = TimePlan("t1", Repeat.DAILY, minute = 8 * 60)
    private val today = LocalDate.of(2026, 12, 25)
    private val acts = ArrayList<Act>()

    private fun page() {
        val words = ChatWords(activity, hours24 = true)
        val faces = Faces(activity, words)
        shows {
            TaskPage(
                faces.of(task, plan, today),
                faces.steps(task, today) { acts += it },
                runs = emptyList(),
                choices = Notes.choices(task, plan).filterNot { it.acts }.map { c -> LineChoice(words.say(c.word, today)) { acts += c.act } },
                run = { done += "run" },
                back = { done += "back" },
            )
        }
    }

    /** What the words under a step do, written down by hand. */
    private fun pressAll(step: String, choices: Map<Int, Act>) {
        page()
        acts.clear()
        choices.keys.forEach { assertThat(finger.sees(say(it))).isFalse() }
        finger.press(step)
        for ((word, act) in choices) {
            finger.press(say(word), under = step)
            assertThat(acts).containsExactly(act)
            acts.clear()
        }
        // A second press on the line puts them away again.
        finger.press(step)
        choices.keys.forEach { assertThat(finger.sees(say(it))).isFalse() }
        assertThat(acts).isEmpty()
    }

    @Test
    fun `a step opens its choices, and each of them does what it says to this step`() = pressAll(
        "Press “New”",
        mapOf(
            R.string.show_this_again to Act.ShowAgain("t1", "s2"),
            R.string.add_after to Act.AddAfter("t1", "s2"),
            R.string.i_do_this to Act.Settle("t1", "s2", Answer.USER_PRESSES),
            R.string.remove to Act.AskRemove("t1", "s2"),
        ),
    )

    @Test
    fun `a text can be changed, or asked for each time`() = pressAll(
        "Type “Milk”",
        mapOf(
            R.string.show_this_again to Act.ShowAgain("t1", "s3"),
            R.string.change_text to Act.AskText("t1", "s3"),
            R.string.ask_each_time to Act.Settle("t1", "s3", Answer.ASK_TEXT),
            R.string.add_after to Act.AddAfter("t1", "s3"),
            R.string.remove to Act.AskRemove("t1", "s3"),
        ),
    )

    @Test
    fun `when, no time, rename and delete are about the whole task`() {
        page()
        val all = mapOf(
            R.string.when_word to Act.AskWhen("t1"),
            R.string.remove_time to Act.RemoveTime("t1"),
            R.string.rename to Act.AskName("t1"),
            R.string.delete to Act.AskDelete("t1"),
        )
        for ((word, act) in all) {
            finger.press(say(word))
            assertThat(acts).containsExactly(act)
            acts.clear()
        }
    }

    @Test
    fun `run and back stand at the thumb, and the stripe runs, too`() {
        page()
        finger.press(say(ServiceR.string.choice_run))
        finger.press("Morning")
        finger.press(say(R.string.page_back))
        assertThat(done).containsExactly("run", "run", "back").inOrder()
        assertThat(acts).isEmpty()
    }
}
