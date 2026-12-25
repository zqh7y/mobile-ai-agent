package com.zqh7y.showonce.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.KnownPlan
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Point 5 of the privacy policy, "How long", and the data table. Written from the texts, not from the code. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class HowLongAcceptanceTest {
    @get:Rule
    internal val bench = Bench()
    private val now = 1_800_000_000_000L
    private val note = SoFar("t1", at = 3, steps = 4, millis = 9_000, sent = setOf("s4/0", "s4/1"))

    private suspend fun useIt() = check(
        bench.store.change {
            keep(Task("t1", "Say good morning", emptyList()))
            keep(Task("t2", "Lights", emptyList()))
            keep(TimePlan("t1", Repeat.DAILY, minute = 480))
            add(RunRecord("t1", now, now + 9_000, RunEnd.STOPPED, 4, 4, "USER"))
            put(StoredMessage("m1", now, "Wrote: see you at 8"))
            settings { it.copy(noTouch = setOf("com.example.diary"), hiding = setOf("com.example.taxi"), agreedAt = now) }
            tokens { it.copy(plan = KnownPlan(Tier.PLUS, now)) }
            memory("something the chat remembers")
            running(note)
        },
    )

    /** "Tasks stay until you delete them." The note is about a task that nobody can start any more. */
    @Test
    fun `nothing is left of a deleted task, not even how far its last run came`() = runBlocking<Unit> {
        useIt()
        bench.store.change { forget("t1") }
        bench.restart()
        assertThat(bench.store.tasks.value.map { it.id }).containsExactly("t2")
        assertThat(bench.store.plans.value).isEmpty()
        assertThat(bench.runs()).isEmpty()
        assertWithMessage("the note about the run of a deleted task").that(bench.store.running()).isNull()
    }

    /** Another task being deleted says nothing about this one: whoever got a message still must not get it twice. */
    @Test
    fun `the note of a run stays when another task is deleted`() = runBlocking<Unit> {
        useIt()
        bench.store.change { forget("t2") }
        bench.restart()
        assertThat(bench.store.running()).isEqualTo(note)
    }

    @Test
    fun `delete everything also deletes the note, the plan, the apps and what the chat remembers`() = runBlocking<Unit> {
        useIt()
        assertThat(bench.store.deleteEverything()).isTrue()
        bench.restart()
        assertThat(bench.store.running()).isNull()
        assertThat(bench.store.memory()).isNull()
        assertThat(bench.store.settings.value).isEqualTo(Settings())
        assertThat(bench.store.tokens.value).isEqualTo(TokenState())
        assertThat(bench.runs()).isEmpty()
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.files().filter { it.name.startsWith(Store.FILE) }).isEmpty()
    }
}
