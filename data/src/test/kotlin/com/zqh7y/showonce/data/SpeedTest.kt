package com.zqh7y.showonce.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

/** Somebody waits for these. The limits are far above what a PC needs, because it may be busy with something else. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class SpeedTest {
    @get:Rule
    internal val bench = Bench()
    private val tasks = List(200) { seed -> MadeUpShow(seed).run { used(task()) } }

    /** The first time is slow, because Java still learns. */
    private fun time(what: suspend () -> Unit): Duration = List(2) { measureTime { runBlocking { what() } } }.min()

    @Test
    fun `200 tasks are there soon after the start`() = runBlocking<Unit> {
        bench.store.change { tasks.forEach(::keep) }
        val start = time { assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE)) }
        assertThat(bench.store.tasks.value).isEqualTo(tasks)
        val one = time { bench.store.change { change(tasks[100].id) { it.copy(name = "${it.name}!") } } }
        println("200 tasks with ${tasks.sumOf { it.steps.size }} steps: start $start, changing one $one, ${bench.file.length()} bytes")
        assertWithMessage("start").that(start).isLessThan(3.seconds)
        assertWithMessage("changing one").that(one).isLessThan(1.seconds)
    }

    @Test
    fun `200 tasks go into a file and come out of it while somebody waits`() {
        val files = TaskFile(MadeUpShow.OWN, MadeUpShow::appName)
        val plans = tasks.map { TimePlan(it.id, Repeat.DAILY, minute = 1) }
        var saved = Saved(ByteArray(0), 0)
        val save = time { saved = checkNotNull(files.save(tasks, plans, "correct horse")) }
        var loaded: Loaded = Loaded.Broken
        val load = time { loaded = files.load(ByteArrayInputStream(saved.bytes), "correct horse", now = 1) }
        val key = time { LockedFile.key("correct horse", ByteArray(16), LockedFile.ROUNDS) }
        println("200 tasks: save $save, load $load, of that the password $key, ${saved.bytes.size} bytes")
        assertThat((loaded as Loaded.Fine).tasks).hasSize(200)
        assertThat((loaded as Loaded.Fine).plans).hasSize(200)
        assertWithMessage("save").that(save).isLessThan(10.seconds)
        assertWithMessage("load").that(load).isLessThan(10.seconds)
    }
}
