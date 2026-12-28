package com.zqh7y.showonce.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What the privacy text promises about time and about "Delete everything". */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class CleaningTest {
    @get:Rule
    internal val bench = Bench()
    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_800_000_000_000L

    @Test
    fun `runs go after 90 days and the chat after 30, not a moment earlier or later`() = runBlocking<Unit> {
        val runs = listOf(now, now - 30 * day - 1, now - 90 * day + 1, now - 90 * day, now - 90 * day - 1, now - 400 * day)
        val lines = listOf(now, now - 30 * day + 1, now - 30 * day, now - 30 * day - 1, now - 90 * day)
        bench.keep(Task("t", "Task", emptyList()))
        bench.store.change {
            for (at in runs) add(RunRecord("t", at, at + 1, RunEnd.DONE, 1, 1))
            for (at in lines) put(StoredMessage("m$at", at, "line"))
        }
        assertThat(bench.store.clean(now)).isTrue()
        assertThat(bench.runs().map { it.start }).isEqualTo(runs.take(4))
        assertThat(bench.messages().map { it.at }).isEqualTo(lines.take(3).reversed())
        // The next moment the ones at the limit are too old, too.
        assertThat(bench.store.clean(now + 1)).isTrue()
        assertThat(bench.runs().map { it.start }).isEqualTo(runs.take(3))
        assertThat(bench.messages().map { it.at }).isEqualTo(lines.take(2).reversed())
        assertThat(bench.count("Run")).isEqualTo(3)
        assertThat(bench.count("Message")).isEqualTo(2)
        assertThat(bench.store.tasks.value).hasSize(1)
        assertThat(bench.store.clean(now + 1_000 * day)).isTrue()
        assertThat(bench.count("Run") + bench.count("Message")).isEqualTo(0)
        assertWithMessage("tasks never get too old").that(bench.store.tasks.value).hasSize(1)
    }

    @Test
    fun `deleting everything leaves no file, no row and no key`() = runBlocking<Unit> {
        val any = Anything(seed = 9)
        val before = bench.files().toSet()
        bench.store.change {
            repeat(5) { keep(any.task("t$it")) }
            keep(TimePlan("t1", Repeat.DAILY, minute = 1))
            add(any.run("t1", start = 1))
            put(StoredMessage("m", 1, "hello"))
            // By chance this list can be empty, and then there is no row to delete.
            settings { any.settings().copy(noTouch = setOf("com.example.chess")) }
            tokens { any.tokens() }
            memory("asked for the terms")
        }
        val rows = Bench.tables.associateWith(bench::count)
        for ((table, count) in rows) assertWithMessage(table).that(count).isGreaterThan(0)
        assertThat(bench.safe.key).isNotNull()

        assertThat(bench.store.deleteEverything()).isTrue()
        assertThat(bench.files().toSet()).isEqualTo(before)
        assertThat(bench.safe.key).isNull()
        assertThat(bench.store.tasks.value).isEmpty()
        assertThat(bench.store.plans.value).isEmpty()
        assertThat(bench.store.settings.value).isEqualTo(Settings())
        assertThat(bench.store.tokens.value).isEqualTo(TokenState())
        assertThat(bench.runs()).isEmpty()
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.store.memory()).isNull()
        assertThat(bench.store.clean(now)).isTrue()
        // Looking at it brings nothing back, not even an empty file.
        assertThat(bench.files().toSet()).isEqualTo(before)
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.files().toSet()).isEqualTo(before)

        // And whoever goes on with the app starts with a new key.
        bench.keep(Task("new", "New", emptyList()))
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value.map { it.id }).containsExactly("new")
        for (table in Bench.tables - "Task" - "Value") assertWithMessage(table).that(bench.count(table)).isEqualTo(0)
    }

    @Test
    fun `it doesn't claim to have deleted what is still there`() = runBlocking<Unit> {
        bench.keep(Task("t", "Task", emptyList()))
        bench.safe.deletes = false
        assertThat(bench.store.deleteEverything()).isFalse()
        assertThat(bench.file.exists()).isFalse()
        assertThat(bench.store.tasks.value).isEmpty()
        bench.safe.deletes = true
        assertThat(bench.store.deleteEverything()).isTrue()
    }
}
