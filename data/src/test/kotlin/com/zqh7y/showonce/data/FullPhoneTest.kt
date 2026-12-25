package com.zqh7y.showonce.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cheap phones are full all the time. Then nothing can be written, but nothing may be lost while the app is still there. */
@RunWith(AndroidJUnit4::class)
class FullPhoneTest {
    @get:Rule
    internal val bench = Bench()

    private val old = Task("t1", "Old", emptyList())
    private val new = Task("t2", "New", emptyList())

    /** Somebody else holds the file, so writing into it doesn't work. For the app that looks like a full phone. */
    private suspend fun whileFull(what: suspend () -> Unit) {
        SQLiteDatabase.openDatabase(bench.file.path, null, SQLiteDatabase.OPEN_READWRITE).use { other ->
            other.beginTransaction()
            other.execSQL("DELETE FROM Value WHERE name = 'nothing'")
            try {
                what()
            } finally {
                other.endTransaction()
            }
        }
    }

    private suspend fun changeEverything() = bench.store.change {
        keep(new)
        keep(TimePlan("t2", Repeat.DAILY, minute = 60))
        add(RunRecord("t2", 1, 2, RunEnd.DONE, 1, 1))
        put(StoredMessage("m1", 1, "hello"))
        memory("asked for a name")
        settings { it.copy(agreedAt = 5, noTouch = setOf("a.b")) }
        tokens { it.copy(used = 7) }
        forget("t1")
    }

    @Test
    fun `what couldn't be saved is in memory at once, and comes into the file with the next change`() = runBlocking<Unit> {
        bench.keep(old)
        whileFull {
            assertThat(changeEverything()).isFalse()
            assertThat(bench.store.change { change("t2") { it.copy(name = "Newer") } }).isFalse()
            assertThat(bench.store.tasks.value.map { it.name }).containsExactly("Newer")
            assertThat(bench.store.plans.value).hasSize(1)
            assertThat(bench.store.settings.value.noTouch).containsExactly("a.b")
            assertThat(bench.store.tokens.value.used).isEqualTo(7)
        }
        assertThat(bench.store.change { put(StoredMessage("m2", 2, "again")) }).isTrue()
        repeat(2) {
            assertThat(bench.store.tasks.value.map { it.name }).containsExactly("Newer")
            assertThat(bench.store.plans.value.map { it.minute }).containsExactly(60)
            assertThat(bench.store.settings.value.agreedAt).isEqualTo(5)
            assertThat(bench.store.tokens.value.used).isEqualTo(7)
            assertThat(bench.runs()).hasSize(1)
            assertThat(bench.messages().map { it.content }).containsExactly("hello", "again").inOrder()
            assertThat(bench.store.memory()).isEqualTo("asked for a name")
            bench.restart()
        }
    }

    @Test
    fun `when the app ends before that, the file still says what it said, whole and not half`() = runBlocking<Unit> {
        bench.keep(old)
        whileFull { assertThat(changeEverything()).isFalse() }
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).containsExactly(old)
        assertThat(bench.store.settings.value.agreedAt).isEqualTo(0)
        assertThat(bench.runs()).isEmpty()
        assertThat(bench.messages()).isEmpty()
    }

    @Test
    fun `something that never fits doesn't hold up everything else`() = runBlocking<Unit> {
        bench.keep(old)
        val huge = "a".repeat(1_100_000)
        whileFull {
            assertThat(bench.store.change { put(StoredMessage("huge", 1, huge)) }).isFalse()
        }
        assertThat(bench.store.change { keep(new) }).isTrue()
        assertThat(bench.store.change { put(StoredMessage("huge", 1, huge)) }).isFalse()
        assertThat(bench.store.change { put(StoredMessage("m", 1, "small")) }).isTrue()
        bench.restart()
        assertThat(bench.store.tasks.value).containsExactly(old, new)
        assertThat(bench.messages().map { it.content }).containsExactly("small")
    }

    @Test
    fun `after everything was deleted, nothing from before comes back`() = runBlocking<Unit> {
        bench.keep(old)
        whileFull { assertThat(changeEverything()).isFalse() }
        assertThat(bench.store.deleteEverything()).isTrue()
        assertThat(bench.store.tasks.value).isEmpty()
        bench.keep(old)
        bench.restart()
        assertThat(bench.store.tasks.value).containsExactly(old)
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.store.settings.value.agreedAt).isEqualTo(0)
    }

    @Test
    fun `how far a run has come is there after the app was ended, until the run told how it ended`() = runBlocking<Unit> {
        val far = SoFar("t1", at = 4, steps = 5, millis = 9_000, sent = setOf("s4/0", "s4/1"))
        bench.keep(old)
        assertThat(bench.store.running()).isNull()
        bench.store.change { running(far.copy(sent = setOf("s4/0"))) }
        bench.store.change { running(far) }
        bench.restart()
        assertThat(bench.store.running()).isEqualTo(far)
        assertThat(bench.file.readBytes().decodeToString()).doesNotContain("s4/0")
        bench.store.change { running(null) }
        bench.restart()
        assertThat(bench.store.running()).isNull()
    }
}
