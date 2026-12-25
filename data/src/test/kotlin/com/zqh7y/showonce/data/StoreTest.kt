package com.zqh7y.showonce.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class StoreTest {
    @get:Rule
    internal val bench = Bench()

    @Test
    fun `everything comes back exactly as it was`() = runBlocking<Unit> {
        val any = Anything(seed = 1)
        val tasks = List(60) { any.task("task-$it") }
        val plans = tasks.filterIndexed { i, _ -> i % 3 == 0 }.map { any.plan(it.id) }
        val settings = any.settings()
        val tokens = any.tokens()
        val runs = tasks.take(20).mapIndexed { i, t -> any.run(t.id, start = 1_000L + i) }
        val messages = List(50) { StoredMessage("message-$it", at = 5_000L + it, content = any.text()) }
        val memory = List(20) { any.text() }.joinToString()
        val saved = bench.store.change {
            tasks.forEach(::keep)
            plans.forEach(::keep)
            runs.forEach(::add)
            messages.forEach(::put)
            settings { settings }
            tokens { tokens }
            memory(memory)
        }
        assertThat(saved).isTrue()

        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).isEqualTo(tasks)
        assertThat(bench.store.plans.value).isEqualTo(plans)
        assertThat(bench.store.settings.value).isEqualTo(settings)
        assertThat(bench.store.tokens.value).isEqualTo(tokens)
        assertThat(bench.runs()).isEqualTo(runs.reversed())
        assertThat(bench.messages()).isEqualTo(messages)
        assertThat(bench.store.memory()).isEqualTo(memory)
        val full = tasks.count { t -> t.steps.any { it.learned.isNotEmpty() } && t.groups.any { it.members.isNotEmpty() } }
        assertWithMessage("tasks with steps, learned marks and people").that(full).isGreaterThan(10)
    }

    @Test
    fun `a new store is empty and makes no file`() = runBlocking<Unit> {
        assertThat(bench.store.opening.value).isNull()
        assertThat(bench.store.open()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).isEmpty()
        assertThat(bench.runs()).isEmpty()
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.store.doneSince(0)).isEmpty()
        assertThat(bench.store.memory()).isNull()
        assertThat(bench.store.clean(now = 1)).isTrue()
        assertThat(bench.file.exists()).isFalse()
        assertThat(bench.safe.key).isNull()
    }

    @Test
    fun `a changed task stays in its place and leaves nothing old behind`() = runBlocking<Unit> {
        val any = Anything(seed = 2)
        val tasks = List(5) { any.task("task-$it") }
        bench.keep(*tasks.toTypedArray())
        val shorter = tasks[2].copy(name = "New name", steps = tasks[2].steps.take(1), groups = emptyList())
        bench.keep(shorter)
        val wanted = tasks.map { if (it.id == shorter.id) shorter else it }
        assertThat(bench.store.tasks.value).isEqualTo(wanted)
        assertThat(bench.store.task(shorter.id)).isEqualTo(shorter)
        bench.restart()
        assertThat(bench.store.tasks.value).isEqualTo(wanted)
        assertThat(bench.count("Step")).isEqualTo(wanted.sumOf { it.steps.size })
        assertThat(bench.count("ExtraMark")).isEqualTo(wanted.sumOf { t -> t.steps.sumOf { it.learned.size } })
        assertThat(bench.count("Member")).isEqualTo(wanted.sumOf { t -> t.groups.sumOf { it.members.size } })
    }

    @Test
    fun `a forgotten task takes everything along that belongs to it`() = runBlocking<Unit> {
        // Every new field changes what comes out of a seed. This takes the first one that has something for every table.
        val (any, made) = generateSequence(3) { it + 1 }.map { seed -> Anything(seed).let { any -> any to List(2) { any.task("task-$it") } } }
            .first { (_, two) -> two.any { t -> t.steps.any { it.learned.isNotEmpty() } } && two.any { t -> t.groups.any { it.members.isNotEmpty() } } }
        val (first, second) = made
        for (t in listOf(first, second)) {
            bench.keep(t)
            bench.store.change {
                keep(any.plan(t.id))
                add(any.run(t.id, start = 7))
            }
        }
        val before = listOf("Task", "Step", "ExtraMark", "Member", "Plan", "Run").associateWith(bench::count)
        bench.store.change { forget(first.id) }
        assertThat(bench.store.tasks.value).containsExactly(second)
        assertThat(bench.store.plans.value.map { it.taskId }).containsExactly(second.id)
        assertThat(bench.runs().map { it.taskId }).containsExactly(second.id)
        assertThat(before.values.min()).isGreaterThan(0)
        bench.store.change { forget(second.id) }
        for (table in before.keys) assertWithMessage(table).that(bench.count(table)).isEqualTo(0)
    }

    @Test
    fun `a task that was deleted during a run doesn't come back`() = runBlocking<Unit> {
        bench.keep(simple("a"), simple("b"))
        bench.store.change { forget("a") }
        val saved = bench.store.change {
            change("a") { it.copy(hasRun = true) }
            keep(TimePlan("a", Repeat.DAILY, minute = 480))
            add(run("a", start = 1))
            change("b") { it.copy(hasRun = true) }
        }
        assertThat(saved).isTrue()
        assertThat(bench.store.tasks.value).containsExactly(simple("b").copy(hasRun = true))
        assertThat(bench.store.plans.value).isEmpty()
        assertThat(bench.runs()).isEmpty()
        bench.restart()
        assertThat(bench.store.tasks.value).containsExactly(simple("b").copy(hasRun = true))
    }

    @Test
    fun `a change happens completely or not at all`() = runBlocking<Unit> {
        bench.keep(simple("a"))
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                bench.store.change {
                    keep(simple("b"))
                    forget("a")
                    settings { it.copy(vibrate = false) }
                    assertThat(task("a")).isNull()
                    assertThat(task("b")).isEqualTo(simple("b"))
                    error("the app has a bug here")
                }
            }
        }
        assertThat(bench.store.tasks.value).containsExactly(simple("a"))
        assertThat(bench.store.settings.value.vibrate).isTrue()
        bench.restart()
        assertThat(bench.store.tasks.value).containsExactly(simple("a"))
        assertThat(bench.store.settings.value.vibrate).isTrue()
    }

    @Test
    fun `when the phone can't save, it says so, and nothing is lost as long as the app is there`() = runBlocking<Unit> {
        bench.keep(simple("a"))
        SQLiteDatabase.openDatabase(bench.file.path, null, SQLiteDatabase.OPEN_READWRITE).use { other ->
            other.beginTransaction()
            assertThat(bench.store.change { keep(simple("b")) }).isFalse()
            assertThat(bench.store.tasks.value).containsExactly(simple("a"), simple("b")).inOrder()
            other.endTransaction()
        }
        assertThat(bench.count("Task")).isEqualTo(1)
        assertThat(bench.store.change { keep(simple("c")) }).isTrue()
        bench.restart()
        assertThat(bench.store.tasks.value).containsExactly(simple("a"), simple("b"), simple("c")).inOrder()
    }

    @Test
    fun `what Android couldn't read back is refused right away`() = runBlocking<Unit> {
        val big = "x".repeat(1_100_000)
        assertThat(bench.store.change { put(StoredMessage("m", at = 1, content = big)) }).isFalse()
        assertThat(bench.store.change { keep(simple("a").copy(name = big)) }).isFalse()
        assertThat(bench.store.tasks.value).isEmpty()
        val justFits = "x".repeat(900_000)
        assertThat(bench.store.change { put(StoredMessage("m", at = 1, content = justFits)) }).isTrue()
        bench.restart()
        assertThat(bench.messages().single().content).isEqualTo(justFits)
    }

    @Test
    fun `many changes at the same time are done one after the other`() = runBlocking<Unit> {
        bench.keep(simple("a"))
        List(40) { n ->
            async(Dispatchers.Default) {
                bench.store.change {
                    tokens { it.copy(used = it.used + 1) }
                    put(StoredMessage("m$n", at = n.toLong(), content = "$n"))
                }
            }
        }.awaitAll()
        assertThat(bench.store.tokens.value.used).isEqualTo(40)
        bench.restart()
        assertThat(bench.store.tokens.value.used).isEqualTo(40)
        assertThat(bench.messages().map { it.content }).isEqualTo(List(40) { "$it" })
    }

    @Test
    fun `runs come with the newest first, and as many as wanted`() = runBlocking<Unit> {
        bench.keep(simple("a"), simple("b"))
        val runs = listOf(run("a", 10), run("b", 30), run("a", 20), run("a", 40, RunEnd.FAILED), run("b", 5, RunEnd.STOPPED))
        bench.store.change { runs.forEach(::add) }
        assertThat(bench.runs().map { it.start }).isEqualTo(listOf(40L, 30L, 20L, 10L, 5L))
        assertThat(bench.runs("a", newest = 2)).isEqualTo(listOf(runs[3], runs[2]))
        assertThat(bench.runs("nobody")).isEmpty()
        assertThat(bench.store.doneSince(0)).containsExactly("a", listOf(10L, 20L), "b", listOf(30L))
        assertThat(bench.store.doneSince(21)).containsExactly("b", listOf(30L))
        bench.store.change { forget("b") }
        bench.store.change {
            keep(simple("b"))
            add(run("b", 5, RunEnd.STOPPED))
        }
        assertThat(bench.store.runsSince("a", from = 20)).isEqualTo(2)
        assertThat(bench.store.runsSince("a", from = 21)).isEqualTo(1)
        assertThat(bench.store.runsSince("nobody", from = 0)).isEqualTo(0)
    }

    @Test
    fun `a message is replaced by its id and keeps its place`() = runBlocking<Unit> {
        val lines = listOf(StoredMessage("a", 1, "one"), StoredMessage("b", 2, "two"), StoredMessage("c", 2, "three"), StoredMessage("d", 2, "four"))
        bench.store.change { lines.forEach(::put) }
        assertThat(bench.messages()).isEqualTo(lines)
        assertThat(bench.messages(newest = 2)).isEqualTo(lines.takeLast(2))
        val again = StoredMessage("b", 2, "two, but better")
        bench.store.change { put(again) }
        assertThat(bench.messages()).isEqualTo(listOf(lines[0], again, lines[2], lines[3]))
        bench.store.change { clearMessages() }
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.count("Message")).isEqualTo(0)
    }

    @Test
    fun `the chat remembers one thing, and longer than its messages`() = runBlocking<Unit> {
        bench.store.change {
            put(StoredMessage("a", 1, "one"))
            memory("first")
        }
        assertThat(bench.store.memory()).isEqualTo("first")
        bench.store.change {
            memory("second")
            clearMessages()
        }
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.store.clean(now = Long.MAX_VALUE)).isTrue()
        bench.restart()
        assertThat(bench.store.memory()).isEqualTo("second")
        assertThat(bench.count("Value")).isEqualTo(2)
        // Together with everything else in the same change, or not at all.
        assertThat(runCatching { bench.store.change { memory("third").also { error("the app has a bug") } } }.isFailure).isTrue()
        assertThat(bench.store.memory()).isEqualTo("second")
        assertThat(bench.store.change { memory("") }).isTrue()
        assertThat(bench.store.memory()).isEqualTo("")
    }

    @Test
    fun `whoever watches hears about every change`() = runBlocking<Unit> {
        bench.keep(simple("a"))
        val runs = Channel<Int>(Channel.UNLIMITED)
        val messages = Channel<List<String>>(Channel.UNLIMITED)
        val watching = listOf(
            launch { bench.store.runs("a").collect { runs.send(it.size) } },
            launch { bench.store.messages(newest = 2).collect { l -> messages.send(l.map { it.content }) } },
        )
        assertThat(runs.receive()).isEqualTo(0)
        assertThat(messages.receive()).isEmpty()
        bench.store.change { add(run("a", 1)) }
        assertThat(runs.receive()).isEqualTo(1)
        bench.store.change { put(StoredMessage("x", 1, "hello")) }
        assertThat(messages.receive()).containsExactly("hello")
        bench.store.deleteEverything()
        assertThat(runs.receive()).isEqualTo(0)
        assertThat(messages.receive()).isEmpty()
        // The same ones go on after everything was deleted.
        bench.store.change { put(StoredMessage("y", 1, "again")) }
        assertThat(messages.receive()).containsExactly("again")
        watching.forEach { it.cancel() }
    }

    @Test
    fun `settings and tokens can be asked without waiting`() = runBlocking<Unit> {
        val settings = bench.store.settings
        val seen = async { settings.take(2).toList() }
        kotlinx.coroutines.yield()
        assertThat(settings.value.agreedAt).isEqualTo(0)
        bench.store.change {
            settings { it.copy(speed = Speed.FAST, noTouch = setOf("com.example.diary"), hiding = setOf("com.example.shy"), agreedAt = 5) }
            tokens { it.copy(used = 3) }
        }
        assertThat(settings.value.speed).isEqualTo(Speed.FAST)
        assertThat(bench.store.tokens.value.used).isEqualTo(3)
        assertThat(seen.await().map { it.agreedAt }).containsExactly(0L, 5L).inOrder()
        bench.store.change { settings { it.copy(noTouch = it.noTouch + "com.example.other") } }
        bench.store.change { settings { it.copy(noTouch = it.noTouch - "com.example.diary") } }
        bench.restart()
        assertThat(bench.store.settings.value.noTouch).containsExactly("com.example.other")
        assertThat(bench.count("NoTouch")).isEqualTo(1)
        assertThat(bench.store.settings.value.hiding).containsExactly("com.example.shy")
    }

    private fun simple(id: String) = Task(id, "Name of $id", listOf(Step("s1", StepKind.HOME), Step("s2", StepKind.BACK)))

    private fun run(task: String, start: Long, how: RunEnd = RunEnd.DONE) = RunRecord(task, start, start + 3, how, steps = 2, tokens = 2)
}
