package com.zqh7y.showonce.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.data.Bench.Companion.longForQuery
import com.zqh7y.showonce.model.LearnedMark
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile
import kotlin.random.Random

/** The storage of a phone gets old. One bad spot must never crash the app, and it must not cost more than what was on it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class DamagedFileTest {
    @get:Rule
    internal val bench = Bench()
    private val tasks = List(TASKS) { t -> Task("task-$t", "Task $t", List(10) { Step("s$it", StepKind.TYPE, values = StepValues(text = "text $it ".repeat(100))) }) }
    private val messages = List(30) { StoredMessage("m$it", it.toLong(), "hello $it") }
    private val pageSize = 4096

    /** A closed file with everything in it, and the key for it. */
    private suspend fun full(): ByteArray {
        bench.store.change {
            tasks.forEach(::keep)
            tasks.forEach { add(RunRecord(it.id, 1, 2, RunEnd.DONE, 1, 1)) }
            keep(TimePlan("task-0", Repeat.DAILY, minute = 1))
            messages.forEach(::put)
            settings { it.copy(agreedAt = 5, noTouch = setOf("a.b")) }
            memory("asked for the terms")
        }
        bench.store.close()
        return bench.file.readBytes()
    }

    /** Starts the app with this file and checks what has to be true whatever is broken. */
    private suspend fun startWith(file: ByteArray, what: String): Opening {
        bench.store.close()
        bench.file.writeBytes(file)
        val opening = bench.restart()
        val left = bench.store.tasks.value
        assertWithMessage(what).that(tasks).containsAtLeastElementsIn(left)
        bench.runs()
        bench.messages()
        assertWithMessage(what).that(bench.store.memory()).isAnyOf("asked for the terms", null)
        if (opening.how == Opening.How.NOT_NOW) return opening
        if (opening.how == Opening.How.FINE) assertWithMessage(what).that(left.size + opening.lostTasks).isEqualTo(TASKS)
        // It goes on with what is left, and nobody hears of the same loss twice.
        val new = Task("new", "New", emptyList())
        assertWithMessage(what).that(bench.store.change { keep(new) }).isTrue()
        assertWithMessage(what).that(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertWithMessage(what).that(bench.store.tasks.value).isEqualTo(left + new)
        return opening
    }

    @Test
    fun `one broken page costs what was on it`() = runBlocking<Unit> {
        val whole = full()
        val key = bench.safe.key
        assertThat((whole[16].toInt() and 255) * 256 + (whole[17].toInt() and 255)).isEqualTo(pageSize)
        val random = Random(1)
        val openings = List(whole.size / pageSize) { page ->
            bench.safe.key = key
            startWith(whole.copyOf().also { random.nextBytes(pageSize).copyInto(it, page * pageSize) }, "page $page")
        }
        val harmless = openings.count { it.how == Opening.How.FINE && it.lostTasks <= 1 }
        // The first page, the lists of the tables and the key itself can't be replaced.
        assertWithMessage("$openings").that(harmless).isAtLeast(openings.size - 12)
        assertThat(openings.count { it.lostTasks == 1 }).isAtLeast(8)
        assertThat(openings.count { it.how == Opening.How.NOT_NOW }).isEqualTo(0)
    }

    @Test
    fun `runs and the chat survive a broken task`() = runBlocking<Unit> {
        val whole = full()
        // A page with nothing but the text of one step: the last one of the file.
        val opening = run {
            bench.file.writeBytes(whole.copyOf().also { ByteArray(pageSize) { 7 }.copyInto(it, whole.size - pageSize) })
            bench.restart()
        }
        assertThat(opening).isEqualTo(Opening(Opening.How.FINE, lostTasks = 1))
        assertThat(bench.messages()).isEqualTo(messages)
        assertThat(bench.store.memory()).isEqualTo("asked for the terms")
        assertThat(bench.runs().map { it.taskId }).containsExactlyElementsIn(bench.store.tasks.value.map { it.id })
        assertThat(bench.store.settings.value.agreedAt).isEqualTo(5)
    }

    /** Everything but the runs and the chat is in memory, so nothing of it may be lost. */
    private suspend fun goesOn() {
        assertThat(bench.store.change { tokens { it.copy(used = 3) } }).isTrue()
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).isEqualTo(tasks)
        assertThat(bench.store.plans.value).hasSize(1)
        assertThat(bench.store.settings.value.noTouch).containsExactly("a.b")
        assertThat(bench.store.tokens.value.used).isEqualTo(3)
    }

    @Test
    fun `the file may break while the app is running`() = runBlocking<Unit> {
        val whole = full()
        bench.restart()
        RandomAccessFile(bench.file, "rw").use { f ->
            f.seek(pageSize.toLong())
            f.write(Random(2).nextBytes(whole.size - pageSize))
            // The number of the last change is in the first page. Only when it is another one, SQLite looks at the file again.
            f.seek(27)
            f.write(whole[27] + 1)
        }
        goesOn()
    }

    @Test
    fun `the file may be emptied while the app is running`() = runBlocking<Unit> {
        full()
        for (ask in listOf(false, true)) {
            bench.restart()
            bench.file.writeBytes(ByteArray(0))
            if (ask) assertThat(bench.messages()).isEmpty()
            goesOn()
        }
    }

    @Test
    fun `a full phone can't mend the file, but nothing is lost by trying`() = runBlocking<Unit> {
        val whole = full()
        // A folder with something in it stands where the new file wants to go. That is as good as a full phone.
        val obstacle = File("${bench.file.path}.new/x").apply { mkdirs() }
        bench.file.writeBytes(whole.copyOf().also { ByteArray(pageSize) { 7 }.copyInto(it, whole.size - pageSize) })
        repeat(2) {
            assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE, lostTasks = 1))
            assertThat(bench.store.tasks.value).hasSize(TASKS - 1)
            assertThat(bench.messages()).isEqualTo(messages)
        }
        assertThat(checkNotNull(obstacle.parentFile).deleteRecursively()).isTrue()
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE, lostTasks = 1))
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).hasSize(TASKS - 1)
        assertThat(bench.messages()).isEqualTo(messages)
        assertThat(bench.files().map { it.name }.filter { "new" in it }).isEmpty()
    }

    @Test
    fun `a broken chat is empty and can be used again`() = runBlocking<Unit> {
        val whole = full()
        val page = bench.tables { longForQuery("SELECT rootpage FROM sqlite_master WHERE name = 'Message'") }.toInt() - 1
        bench.file.writeBytes(whole.copyOf().also { ByteArray(pageSize) { 7 }.copyInto(it, page * pageSize) })
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.runs()).hasSize(TASKS)
        assertThat(bench.store.change { put(messages[0]) }).isTrue()
        assertThat(bench.messages()).containsExactly(messages[0])
        bench.restart()
        assertThat(bench.messages()).containsExactly(messages[0])
        assertThat(bench.store.tasks.value).isEqualTo(tasks)
    }

    @Test
    fun `broken bytes anywhere never crash the app`() = runBlocking<Unit> {
        val whole = full()
        val key = bench.safe.key
        val random = Random(3)
        val broken = buildList {
            repeat(80) {
                val spots = List(random.nextInt(1, 6)) { random.nextInt(whole.size) }
                add("bytes $spots" to whole.copyOf().also { for (s in spots) it[s] = random.nextInt().toByte() })
            }
            repeat(5) { random.nextInt(whole.size).let { add("cut at $it" to whole.copyOf(it)) } }
            add("empty" to ByteArray(0))
            add("zeros" to ByteArray(whole.size))
            add("noise" to random.nextBytes(whole.size))
            add("a letter" to "Dear Klara".encodeToByteArray())
        }
        val openings = broken.map { (what, bytes) ->
            bench.safe.key = key
            // A file that can't be opened at all stays until the user decides, so the next round needs a clean table.
            startWith(bytes, what).also { if (it.how == Opening.How.NOT_NOW) assertThat(bench.store.deleteEverything()).isTrue() }
        }
        assertThat(openings.count { it.how == Opening.How.FINE }).isAtLeast(60)
    }

    @Test
    fun `one broken value costs one task, one time or the settings, and nothing else`() = runBlocking<Unit> {
        suspend fun after(sql: String): Opening {
            bench.store.deleteEverything()
            full()
            bench.tables { execSQL(sql) }
            return bench.restart()
        }
        val broken = "content = zeroblob(LENGTH(content))"
        assertThat(after("UPDATE Task SET $broken WHERE id = 'task-3'")).isEqualTo(Opening(Opening.How.FINE, lostTasks = 1))
        assertThat(bench.store.tasks.value).isEqualTo(tasks.filter { it.id != "task-3" })
        assertThat(bench.runs()).hasSize(TASKS - 1)
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(after("UPDATE Step SET $broken WHERE task = 'task-3' AND position = 9")).isEqualTo(Opening(Opening.How.FINE, lostTasks = 1))
        assertThat(after("UPDATE `Plan` SET $broken")).isEqualTo(Opening(Opening.How.FINE, lostTimes = true))
        assertThat(bench.store.tasks.value).isEqualTo(tasks)
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(after("UPDATE Value SET $broken WHERE name = 'settings'")).isEqualTo(Opening(Opening.How.FINE, lostSettings = true))
        assertThat(bench.store.settings.value.agreedAt).isEqualTo(0)
        assertWithMessage("a closed app stays closed").that(bench.store.settings.value.noTouch).containsExactly("a.b")
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(after("UPDATE NoTouch SET $broken")).isEqualTo(Opening(Opening.How.FINE, lostSettings = true))
        assertThat(bench.store.settings.value.agreedAt).isEqualTo(5)
        // Tokens are given back in full. There is nothing to tell.
        assertThat(after("UPDATE Value SET $broken WHERE name = 'tokens'")).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.memory()).isEqualTo("asked for the terms")
        assertThat(after("UPDATE Value SET $broken WHERE name = 'memory'")).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.memory()).isNull()
        assertThat(bench.store.change { memory("a new one") }).isTrue()
        assertThat(bench.store.memory()).isEqualTo("a new one")
        assertThat(after("UPDATE Value SET $broken WHERE name = 'key'")).isEqualTo(Opening(Opening.How.ALL_LOST))
        assertThat(after("DELETE FROM Value WHERE name = 'key'")).isEqualTo(Opening(Opening.How.ALL_LOST))
    }

    @Test
    fun `a broken learned mark costs only itself`() = runBlocking<Unit> {
        val any = Anything(seed = 8)
        val marks = List(3) { any.of(LearnedMark.serializer()) }
        val task = Task("t", "T", listOf(Step("s1", StepKind.PRESS, any.of(Mark.serializer()), learned = marks)))
        bench.keep(task)
        bench.store.close()
        bench.tables { execSQL("UPDATE ExtraMark SET content = zeroblob(50) WHERE number = 1") }
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value.single().steps.single().learned).isEqualTo(listOf(marks[0], marks[2]))
    }

    private companion object {
        const val TASKS = 6
    }
}
