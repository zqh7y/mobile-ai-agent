package com.zqh7y.showonce

import android.os.Looper
import androidx.annotation.StringRes
import androidx.test.core.app.ApplicationProvider
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.phone.speaking
import com.zqh7y.showonce.phone.speech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** For everything that is only true when all parts work together: somebody uses the finished app with his finger. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = WholeApp::class, qualifiers = "en-w411dp-h891dp-mdpi")
abstract class WholeAppTest {
    protected val app: WholeApp = ApplicationProvider.getApplicationContext()
    protected val graph: AppGraph = app.graph
    protected val phone = Robolectric.buildActivity(MainActivity::class.java)
    protected val activity: MainActivity = phone.get()
    protected val finger = Finger(activity)

    protected val morning = Task(
        "t1",
        "Morning",
        listOf(
            Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.example.notes", appName = "Notes")),
            Step("s2", StepKind.PRESS, Mark("com.example.notes", role = Role.BUTTON, place = Place(0.4f, 0.4f, 0.6f, 0.5f), text = "New")),
            Step("s3", StepKind.TYPE, Mark("com.example.notes", role = Role.FIELD, place = Place(0f, 0.1f, 1f, 0.2f), hint = "Title"), values = StepValues(text = "Milk")),
        ),
        state = TaskState.WORKS,
        hasRun = true,
    )

    /** The file was read before anybody looks. */
    @Before
    fun begin() = finger.until("the chat") { graph.talk.chat.value != null }

    /** Whatever is still waiting for its next picture would leave the next test without one. */
    @After
    fun end() {
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    /** The app is opened. */
    protected fun opens() {
        phone.setup()
        finger.pass()
    }

    /** Somebody who has used the app for a while. */
    protected fun lives(vararg tasks: Task = arrayOf(morning)) = inFile {
        graph.store.change {
            tasks.forEach { keep(it) }
            settings { Settings(agreedAt = 1) }
        }
    }

    /** The file answers on its own thread and then needs this one, so nobody may just stand here and wait. */
    protected fun <T> inFile(what: suspend () -> T): T {
        val done = CoroutineScope(Dispatchers.IO).async { what() }
        finger.until("the file") { done.isCompleted }
        return runBlocking { done.await() }
    }

    /** In the language the app speaks right now. */
    protected fun say(@StringRes id: Int, vararg with: Any): String =
        app.speaking(speech(graph.store.settings.value.language)).getString(id, *with)

    /** Back to the chat, page by page. */
    protected fun home() {
        finger.pass()
        while (graph.places.stack.value.size > 1) {
            finger.press(say(R.string.page_back))
            finger.pass()
        }
    }
}
