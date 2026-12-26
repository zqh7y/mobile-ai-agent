package com.zqh7y.showonce.data

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.crypto.spec.SecretKeySpec

/** Every message belongs to a chat, and a chat goes away and comes back together with its task. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ManyChatsTest {
    @get:Rule
    internal val bench = Bench()

    private fun line(n: Int, chat: String?, at: Long = n.toLong()) = StoredMessage("$n", at, "line $n", chat)

    // ---- How many ---------------------------------------------------------------------------------------------------

    @Test
    fun `a chat in which much is said doesn't push out what was said last in the others`() = runBlocking<Unit> {
        bench.store.change {
            for (n in 1..3) put(line(n, "t1"))
            put(line(4, "t2"))
            for (n in 5..1_300) put(line(n, "t3"))
        }
        val some = bench.messages(100)
        assertThat(some).hasSize(100)
        assertThat(some.filter { it.chat != "t3" }.map { it.id }).containsExactly("1", "2", "3", "4").inOrder()
        assertThat(some.filter { it.chat == "t3" }.map { it.id }).isEqualTo((1_205..1_300).map { "$it" })
        // More than fits into one question of an old phone.
        assertThat(bench.messages(1_200).map { it.id }).isEqualTo(((1..4) + (105..1_300)).map { "$it" })
        assertThat(bench.messages(2)).hasSize(2)
        assertThat(bench.messages()).hasSize(1_300)
    }

    @Test
    fun `clearing one chat takes all of it, and nothing of the others`() = runBlocking<Unit> {
        bench.store.change { for (n in 1..20) put(line(n, "t${n % 2}")) }
        bench.store.change {
            clearMessages("t1")
            forgetMessage("2")
        }
        assertThat(bench.messages().map { it.id }).isEqualTo((4..20 step 2).map { "$it" })
    }

    @Test
    fun `somebody who moves a message into another chat only makes it unreadable`() = runBlocking<Unit> {
        bench.store.change { for (n in 1..3) put(line(n, "t1")) }
        bench.store.close()
        bench.tables {
            execSQL("UPDATE Message SET chat = 't2' WHERE id = '1'")
            execSQL("UPDATE Message SET chat = NULL WHERE id = '2'")
        }
        bench.restart()
        assertThat(bench.messages().map { it.id }).containsExactly("3")
        assertThat(bench.store.messagesWithoutChat()).isEmpty()
    }

    // ---- From the time of only one chat -----------------------------------------------------------------------------

    private suspend fun oldFile() {
        bench.store.deleteEverything()
        bench.store.close()
        bench.file.parentFile?.mkdirs()
        bench.file.writeBytes(checkNotNull(Old.file("1.db")))
        bench.safe.key = SecretKeySpec(checkNotNull(Old.file("1.key")).decodeToString().hexToByteArray(), "AES")
    }

    @Test
    fun `messages of a real old file say that they have no chat, until somebody gives them one`() = runBlocking<Unit> {
        oldFile()
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        val old = bench.store.messagesWithoutChat()
        assertThat(old.map { it.id }).containsExactly("message-0", "message-1", "message-2").inOrder()
        assertThat(old.map { it.content }).isEqualTo(List(3) { "{\"kind\":\"$it\"}" })
        // Ended before anything was sorted: the next start finds the same.
        bench.restart()
        assertThat(bench.store.messagesWithoutChat()).isEqualTo(old)
        bench.store.change { for (m in old) put(m.copy(chat = "task-1")) }
        bench.restart()
        assertThat(bench.store.messagesWithoutChat()).isEmpty()
        assertThat(bench.messages()).isEqualTo(old.map { it.copy(chat = "task-1") })
        assertThat(bench.store.tasks.value).hasSize(3)
    }

    @Test
    fun `an old file that is damaged loses only what is damaged`() = runBlocking<Unit> {
        oldFile()
        bench.tables { execSQL("UPDATE Message SET content = x'0102' WHERE id = 'message-1'") }
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.messagesWithoutChat().map { it.id }).containsExactly("message-0", "message-2")
        assertThat(bench.store.tasks.value).hasSize(3)
    }

    // ---- Deleting and undo ------------------------------------------------------------------------------------------

    /** Tasks with something in every table, a chat for each, and a run that was cut off. */
    private suspend fun full(): List<Task> {
        val any = Anything(seed = 5, most = 3)
        fun full() = generateSequence { any.task("t") }.first { t -> t.steps.any { it.learned.isNotEmpty() } && t.groups.any { it.members.isNotEmpty() } }
        val tasks = List(4) { full().copy(id = "t$it") }
        bench.store.change {
            tasks.forEachIndexed { i, t ->
                keep(t)
                keep(any.plan(t.id))
                repeat(3) { add(any.run(t.id, start = it.toLong())) }
                repeat(4) { put(line(100 * it + i, t.id, at = 5)) }
            }
            put(line(999, "general"))
            running(SoFar("t1", at = 1, steps = 2, millis = 3, sent = setOf("s1/0")))
        }
        return tasks
    }

    /** Every byte of every table, in its order. */
    private fun everything(): Map<String, List<String>> = bench.tables {
        Bench.tables.associateWith { table ->
            rawQuery("SELECT rowid, * FROM `$table` ORDER BY rowid", null).use { c ->
                generateSequence { if (c.moveToNext()) c else null }.map { r ->
                    (0 until r.columnCount).joinToString { i -> if (r.getType(i) == Cursor.FIELD_TYPE_BLOB) r.getBlob(i).toHexString() else "${r.getString(i)}" }
                }.toList()
            }
        }
    }

    /** In these three the place of a row says something. In all others SQLite may put it anywhere. */
    private fun assertSame(before: Map<String, List<String>>, after: Map<String, List<String>>) {
        for ((table, rows) in before) {
            val now = checkNotNull(after[table])
            if (table in setOf("Task", "Run", "Message")) {
                assertWithMessage(table).that(now).isEqualTo(rows)
            } else {
                assertWithMessage(table).that(now.map { it.substringAfter(", ") }).containsExactlyElementsIn(rows.map { it.substringAfter(", ") })
            }
        }
    }

    @Test
    fun `undo brings back every byte, and every task stands where it stood`() = runBlocking<Unit> {
        for (n in 0..3) {
            bench.store.deleteEverything()
            val tasks = full()
            val before = everything()
            val plans = bench.store.plans.value.toSet()
            val gone = Removed("t$n")
            bench.store.change { forget(gone) }
            assertThat(bench.store.tasks.value.map { it.id }).doesNotContain("t$n")
            assertThat(bench.messages().map { it.chat }).doesNotContain("t$n")
            for ((table, rows) in everything()) assertWithMessage(table).that(rows.filter { "t$n," in it }).isEmpty()
            assertThat(bench.store.running() == null).isEqualTo(n == 1)
            bench.store.change { bring(gone) }
            assertThat(bench.store.tasks.value).isEqualTo(tasks)
            assertThat(bench.store.plans.value.toSet()).isEqualTo(plans)
            assertSame(before, everything())
            bench.restart()
            assertThat(bench.store.tasks.value).isEqualTo(tasks)
        }
    }

    @Test
    fun `undo finds its place, also when something new was kept in the meantime`() = runBlocking<Unit> {
        val tasks = full()
        val gone = Removed("t3")
        val new = Task("t9", "New", emptyList())
        bench.store.change { forget(gone) }
        bench.store.change {
            keep(new)
            keep(new.copy(id = "t10"))
        }
        bench.store.change { bring(gone) }
        repeat(2) {
            assertThat(bench.store.tasks.value).isEqualTo(tasks + new + new.copy(id = "t10"))
            bench.restart()
        }
        // A second time there is nothing to bring.
        bench.store.change { bring(gone) }
        assertThat(bench.store.tasks.value).hasSize(6)
    }

    @Test
    fun `whoever ends the app before undo has deleted it, and nothing of it is in any file`() = runBlocking<Unit> {
        full()
        val pieces = bench.tables {
            listOf(
                "Task WHERE id = 't1'",
                "Step WHERE task = 't1'",
                "ExtraMark WHERE task = 't1'",
                "Member WHERE task = 't1'",
                "`Plan` WHERE task = 't1'",
                "Run WHERE task = 't1'",
                "Message WHERE chat = 't1'",
                "Value WHERE name = 'running'",
            ).map { from ->
                rawQuery("SELECT content FROM $from", null).use { c -> generateSequence { if (c.moveToNext()) c.getBlob(0).copyOf(28) else null }.toList() }
            }.onEach { assertThat(it).isNotEmpty() }.flatten()
        }
        bench.store.change { forget(Removed("t1")) }
        repeat(2) {
            val files = bench.files().map { it.readBytes().toHexString() }
            for (piece in pieces) assertThat(files.none { piece.toHexString() in it }).isTrue()
            bench.restart()
        }
        assertThat(bench.store.tasks.value).hasSize(3)
    }

    @Test
    fun `on a full phone deleting and undo are both only in memory, and go into the file together`() = runBlocking<Unit> {
        val tasks = full()
        val before = everything()
        val gone = Removed("t1")
        SQLiteDatabase.openDatabase(bench.file.path, null, SQLiteDatabase.OPEN_READWRITE).use { other ->
            other.beginTransaction()
            assertThat(bench.store.change { forget(gone) }).isFalse()
            assertThat(bench.store.tasks.value).hasSize(3)
            assertThat(bench.store.change { bring(gone) }).isFalse()
            assertThat(bench.store.tasks.value).isEqualTo(tasks)
            other.endTransaction()
        }
        assertThat(bench.store.change { }).isTrue()
        assertSame(before, everything())
        bench.restart()
        assertThat(bench.store.tasks.value).isEqualTo(tasks)
    }

    @Test
    fun `a chat without a task goes and comes back, too`() = runBlocking<Unit> {
        bench.store.change { for (n in 1..6) put(line(n, "t${n % 2}")) }
        val all = bench.messages()
        val gone = Removed("t1")
        bench.store.change { forget(gone) }
        assertThat(bench.messages().map { it.chat }.toSet()).containsExactly("t0")
        bench.store.change { bring(gone) }
        assertThat(bench.messages()).isEqualTo(all)
    }
}
