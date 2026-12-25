package com.zqh7y.showonce.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.data.Bench.Companion.blobForQuery
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.nio.charset.Charset

/** Somebody has a copy of all files of the app, but not the key. What can he read? */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class StolenFileTest {
    @get:Rule
    internal val bench = Bench()

    /** In the clear are only the ids the app made up, the order of things and some times. */
    @Test
    fun `no name and no text can be found in any file`() = runBlocking<Unit> {
        var texts = 0
        // Every text in every field, also in fields that are added to the model one day.
        val any = Anything(seed = 4, most = 4, text = { "Zebra${texts++}fink" })
        val tasks = List(12) { any.task("visible-task-$it") }
        bench.store.change {
            for (t in tasks) {
                keep(t)
                keep(any.plan(t.id))
                add(any.run(t.id, start = 1))
            }
            repeat(20) { put(StoredMessage("visible-message-$it", at = 1, content = any.text())) }
            settings { any.settings().copy(noTouch = setOf(any.text()), hiding = setOf(any.text())) }
            tokens { any.tokens() }
            memory(any.text())
        }
        assertThat(texts).isGreaterThan(2_000)
        nothingReadable("while it is open")
        bench.store.change { tasks.take(6).forEach { t -> change(t.id) { it.copy(name = any.text(), steps = it.steps.reversed()) } } }
        nothingReadable("after changes")
        bench.store.change { tasks.take(3).forEach { forget(it.id) } }
        nothingReadable("after some were deleted")
        bench.store.close()
        nothingReadable("when it is closed")
    }

    private fun nothingReadable(moment: String) {
        val files = bench.files().map { it.name to it.readBytes() }
        assertThat(files.map { it.first }).contains(Store.FILE)
        for ((name, bytes) in files) {
            for (word in listOf("Zebra", "zebra", "fink", "packageName", "PRESS", "\"steps\"")) {
                for (writing in writings) assertWithMessage("$word in $name $moment").that(bytes.contains(word.toByteArray(writing))).isFalse()
            }
        }
        // The same search finds what is there on purpose.
        val base = files.first { it.first == Store.FILE }.second
        assertThat(base.contains("visible-task-9".encodeToByteArray())).isTrue()
        assertThat(base.contains("visible-message-9".encodeToByteArray())).isTrue()
        // The journal has the old pages in it as long as something is written, and not a moment longer.
        assertWithMessage("journal $moment").that(files.filter { it.first.startsWith("${Store.FILE}-") }.sumOf { it.second.size }).isEqualTo(0)
    }

    @Test
    fun `what was deleted is gone from the file, not only out of sight`() = runBlocking<Unit> {
        val any = Anything(seed = 5, most = 6)
        val tasks = List(6) { any.task("task-$it") }
        // The one with the most to delete.
        val big = tasks.maxBy { t -> t.steps.sumOf { 1 + it.learned.size } + t.groups.sumOf { it.members.size } }.id
        bench.keep(*tasks.toTypedArray())
        bench.store.change { repeat(10) { put(StoredMessage("m$it", at = it.toLong(), content = any.text() + it)) } }
        val gone = pieces("SELECT content FROM Step WHERE task = '$big'") + pieces("SELECT content FROM ExtraMark WHERE task = '$big'") +
            pieces("SELECT content FROM Member WHERE task = '$big'") + pieces("SELECT content FROM Task WHERE id = '$big'") + pieces("SELECT content FROM Message")
        val before = bench.file.readBytes()
        assertThat(gone.size).isGreaterThan(20)
        for (piece in gone) assertThat(before.contains(piece)).isTrue()
        bench.store.change {
            forget(big)
            clearMessages()
        }
        val after = bench.files().map { it.readBytes() }
        for (piece in gone) assertThat(after.any { it.contains(piece) }).isFalse()
    }

    /** The first bytes of every closed value. Longer ones go on in other pages. */
    private fun pieces(sql: String): List<ByteArray> = bench.tables {
        rawQuery(sql, null).use { c -> generateSequence { if (c.moveToNext()) c.getBlob(0).copyOf(28) else null }.toList() }
    }

    @Test
    fun `values that were moved to another place are not believed`() = runBlocking<Unit> {
        val steps = listOf(Step("s1", StepKind.HOME), Step("s2", StepKind.BACK), Step("s3", StepKind.ENTER))
        suspend fun lostAfter(what: SQLiteDatabase.() -> Unit): Set<String> {
            val all = List(4) { Task("t$it", "Task $it", steps) }
            bench.store.deleteEverything()
            bench.keep(*all.toTypedArray())
            bench.store.close()
            bench.tables(what)
            val opening = bench.restart()
            val left = bench.store.tasks.value
            assertThat(all).containsAtLeastElementsIn(left)
            assertThat(opening).isEqualTo(Opening(Opening.How.FINE, lostTasks = 4 - left.size))
            return all.map { it.id }.toSet() - left.map { it.id }.toSet()
        }
        assertThat(lostAfter { }).isEmpty()
        assertThat(lostAfter { swap("Task", "id = 't0'", "id = 't1'") }).containsExactly("t0", "t1")
        assertThat(lostAfter { swap("Step", "task = 't0' AND position = 0", "task = 't0' AND position = 1") }).containsExactly("t0")
        assertThat(lostAfter { swap("Step", "task = 't1' AND position = 0", "task = 't2' AND position = 0") }).containsExactly("t1", "t2")
        assertThat(lostAfter { execSQL("DELETE FROM Step WHERE task = 't3' AND position = 2") }).containsExactly("t3")
        assertThat(lostAfter { execSQL("UPDATE Step SET position = 3 WHERE task = 't3' AND position = 2") }).containsExactly("t3")
    }

    @Test
    fun `somebody who changes a time in the file only makes the entry unreadable`() = runBlocking<Unit> {
        bench.keep(Task("a", "A", emptyList()))
        val any = Anything(seed = 6)
        bench.store.change {
            add(any.run("a", start = 10))
            add(any.run("a", start = 20))
            put(StoredMessage("m1", 10, "one"))
            put(StoredMessage("m2", 20, "two"))
        }
        bench.store.close()
        bench.tables {
            execSQL("UPDATE Run SET start = 11 WHERE start = 10")
            execSQL("UPDATE Message SET at = 11 WHERE at = 10")
        }
        bench.restart()
        assertThat(bench.runs().map { it.start }).containsExactly(20L)
        assertThat(bench.messages().map { it.content }).containsExactly("two")
        bench.store.close()
        bench.tables { swap("Message", "id = 'm1'", "id = 'm2'") }
        bench.restart()
        assertThat(bench.messages()).isEmpty()
    }

    @Test
    fun `words around a button are only numbers, even for somebody who has the key`() = runBlocking<Unit> {
        fun show(salt: String): Mark {
            var send = -1
            val s = screen("com.example.chat", title = "Grandma") {
                text("Don't forget the medicine")
                text("Dear Klara, see you on Sunday")
                send = button("Send", id = "send")
                button("Attach")
            }
            return MarkMaker.mark(Look(s), send, WordHash(salt), "ab12")
        }
        val phones = List(2) { Bench() }
        val stored = phones.map { phone ->
            phone.store.deleteEverything()
            val salt = Secrets.newSalt()
            phone.keep(Task("t", "Write", listOf(Step("s1", StepKind.PRESS, show(salt))), salt = salt))
            val row = phone.tables { blobForQuery("SELECT content FROM Step") }
            phone.contents().open(row, Step.serializer(), StepRow.spot("t", 0)).also { phone.store.close() }
        }
        for (step in stored) {
            assertThat(step.toString()).contains("Send")
            for (word in listOf("medicine", "Klara", "Sunday", "Attach", "Grandma")) assertThat(step.toString().lowercase()).doesNotContain(word.lowercase())
            assertThat(step.mark?.neighbours?.flatMap { it.words }).isNotEmpty()
        }
        // The same screen on two phones has nothing in common. Nobody can make one list of words for all phones.
        val (one, two) = stored.map { s -> checkNotNull(s.mark).let { m -> m.neighbours.flatMap { it.words } + m.screen.texts + m.screen.ids + listOfNotNull(m.windowTitle) }.toSet() }
        assertThat(one.size).isAtLeast(8)
        assertThat(one.intersect(two)).isEmpty()
    }

    private fun SQLiteDatabase.swap(table: String, a: String, b: String) {
        val (x, y) = listOf(a, b).map { blobForQuery("SELECT content FROM $table WHERE $it") }
        execSQL("UPDATE $table SET content = ? WHERE $a", arrayOf(y))
        execSQL("UPDATE $table SET content = ? WHERE $b", arrayOf(x))
    }

    private fun ByteArray.contains(piece: ByteArray): Boolean = (0..size - piece.size).any { i -> piece.indices.all { this[i + it] == piece[it] } }

    private companion object {
        val writings: List<Charset> = listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE)
    }
}
