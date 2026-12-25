package com.zqh7y.showonce

import android.app.AlarmManager
import android.app.Application
import android.app.UiModeManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.data.StoredMessage
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.Theme
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.LooperMode
import java.util.concurrent.TimeUnit.DAYS
import java.util.concurrent.TimeUnit.HOURS

/** Promises that need the whole app: what goes away by itself, and what is left when the user deletes everything. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class AppGraphTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val task = Task("t1", "Morning", emptyList())

    private fun TestScope.graph(): AppGraph {
        val here = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(here)
        // The clean-up once a day never ends by itself, the test does.
        return AppGraph(app, Store(app, MemorySafe(), here), backgroundScope)
    }

    @After
    fun tidy() = Dispatchers.resetMain()

    private fun run(start: Long) = RunRecord(task.id, start, start + 1, RunEnd.DONE, 1, 1)
    private suspend fun AppGraph.runs() = store.runs().first().map { it.start }
    private suspend fun AppGraph.lines() = store.messages(100).first().map { it.id }

    @Test
    fun `old runs and old lines of the chat go away right after the start, and then once a day`() = runTest {
        val g = graph()
        val now = g.clock.wall()
        val fresh = now - DAYS.toMillis(89)
        val old = now - DAYS.toMillis(91)
        g.store.change {
            keep(task)
            add(run(fresh))
            add(run(old))
            put(StoredMessage("900", now - DAYS.toMillis(31), "old"))
            put(StoredMessage("901", now - DAYS.toMillis(29), "fresh"))
        }
        g.start()
        runCurrent()
        assertThat(g.runs()).containsExactly(fresh)
        assertThat(g.lines()).contains("901")
        assertThat(g.lines()).doesNotContain("900")

        g.store.change { add(run(old)) }
        advanceTimeBy(HOURS.toMillis(23))
        runCurrent()
        assertThat(g.runs()).containsExactly(fresh, old)
        advanceTimeBy(HOURS.toMillis(2))
        runCurrent()
        assertThat(g.runs()).containsExactly(fresh)
    }

    /** Android draws the start screen before the app can say anything. */
    @Test
    fun `the start screen has the look that was chosen`() = runTest {
        val g = graph()
        val android = shadowOf(app.getSystemService(UiModeManager::class.java))
        g.store.change { settings { it.copy(theme = Theme.DARK) } }
        g.start()
        runCurrent()
        assertThat(android.applicationNightMode).isEqualTo(UiModeManager.MODE_NIGHT_YES)
        g.store.change { settings { it.copy(theme = Theme.LIGHT) } }
        runCurrent()
        assertThat(android.applicationNightMode).isEqualTo(UiModeManager.MODE_NIGHT_NO)
        g.store.change { settings { it.copy(theme = Theme.PHONE) } }
        runCurrent()
        assertThat(android.applicationNightMode).isEqualTo(UiModeManager.MODE_NIGHT_AUTO)
    }

    @Test
    fun `after everything was deleted nothing is planned any more, and the app is as new`() = runTest {
        val g = graph()
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        g.store.change {
            keep(task)
            keep(TimePlan(task.id, Repeat.DAILY, minute = 8 * 60, from = 1))
            add(run(g.clock.wall()))
            settings { it.copy(agreedAt = 5) }
        }
        g.start()
        runCurrent()
        assertThat(alarms.scheduledAlarms).hasSize(1)

        g.deleteEverything()
        runCurrent()
        assertThat(alarms.scheduledAlarms).isEmpty()
        assertThat(g.store.tasks.value).isEmpty()
        assertThat(g.store.plans.value).isEmpty()
        assertThat(g.store.settings.value).isEqualTo(Settings())
        assertThat(g.runs()).isEmpty()
        // Not even later, when the timer would have come.
        advanceTimeBy(DAYS.toMillis(2))
        runCurrent()
        assertThat(alarms.scheduledAlarms).isEmpty()
    }
}
