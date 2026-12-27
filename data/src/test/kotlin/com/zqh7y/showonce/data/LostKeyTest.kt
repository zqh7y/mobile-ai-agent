package com.zqh7y.showonce.data

import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Real phones forget their keys: after a restore, after an update, or because the part that keeps them is broken. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class LostKeyTest {
    @get:Rule
    internal val bench = Bench()
    private val any = Anything(seed = 7)
    private val tasks = List(3) { any.task("t$it") }

    private suspend fun fill() {
        bench.store.change {
            tasks.forEach(::keep)
            settings { it.copy(agreedAt = 5) }
            tokens { it.copy(used = 7) }
            put(StoredMessage("m", 1, "hello"))
        }
        bench.store.close()
    }

    private suspend fun everythingIsThere() {
        assertThat(bench.store.tasks.value).isEqualTo(tasks)
        assertThat(bench.store.settings.value.agreedAt).isEqualTo(5)
        assertThat(bench.store.tokens.value.used).isEqualTo(7)
        assertThat(bench.messages()).hasSize(1)
    }

    private suspend fun aFreshStart() {
        assertThat(bench.store.opening.value).isEqualTo(Opening(Opening.How.ALL_LOST))
        assertThat(bench.store.tasks.value).isEmpty()
        assertThat(bench.store.settings.value).isEqualTo(Settings())
        assertThat(bench.store.tokens.value).isEqualTo(TokenState())
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.store.change { keep(tasks[1]) }).isTrue()
        // It is told once, and the new things stay.
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).containsExactly(tasks[1])
    }

    @Test
    fun `ended between the first key and the first save is an ordinary first start`() = runBlocking<Unit> {
        bench.safe.make()
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        // The file was there already, but nothing was in it.
        bench.safe.make()
        StoreDatabase.open(bench.context, bench.file).run {
            openHelper.writableDatabase
            close()
        }
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
    }

    @Test
    fun `without the file the app says that something is lost`() = runBlocking<Unit> {
        fill()
        assertThat(bench.file.delete()).isTrue()
        bench.restart()
        aFreshStart()
    }

    @Test
    fun `without the key the app begins anew and says so`() = runBlocking<Unit> {
        fill()
        bench.safe.key = null
        bench.restart()
        aFreshStart()
    }

    @Test
    fun `a new key with the old name opens nothing`() = runBlocking<Unit> {
        fill()
        bench.safe.make()
        bench.restart()
        aFreshStart()
    }

    @Test
    fun `a key that Android made invalid is gone`() = runBlocking<Unit> {
        fill()
        repeat(9) { bench.safe.excuses += { throw KeyPermanentlyInvalidatedException() } }
        bench.restart()
        bench.safe.excuses.clear()
        aFreshStart()
    }

    @Test
    fun `a safe that needs a moment costs nothing`() = runBlocking<Unit> {
        fill()
        bench.safe.fail(times = 2)
        bench.safe.sayNothingIsThere(times = 1)
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        everythingIsThere()
    }

    @Test
    fun `a safe that doesn't answer today may answer tomorrow`() = runBlocking<Unit> {
        fill()
        val before = bench.file.readBytes()
        bench.safe.fail(times = 1_000)
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.NOT_NOW))
        assertThat(bench.store.tasks.value).isEmpty()
        assertThat(bench.store.settings.value.agreedAt).isEqualTo(0)
        assertThat(bench.store.change { keep(Task("new", "New", emptyList())) }).isFalse()
        assertThat(bench.store.clean(now = Long.MAX_VALUE)).isFalse()
        assertThat(bench.messages()).isEmpty()
        assertThat(bench.file.readBytes()).isEqualTo(before)
        // Even one clear "there is no key" isn't enough as long as the safe also makes mistakes.
        bench.safe.excuses.clear()
        bench.safe.sayNothingIsThere(times = 3)
        bench.safe.fail(times = 1)
        assertThat(bench.store.open()).isEqualTo(Opening(Opening.How.NOT_NOW))
        assertThat(bench.store.open()).isEqualTo(Opening(Opening.How.FINE))
        everythingIsThere()
    }

    @Test
    fun `the user can begin anew instead of waiting for a broken safe`() = runBlocking<Unit> {
        fill()
        bench.safe.fail(times = 1_000)
        assertThat(bench.restart().how).isEqualTo(Opening.How.NOT_NOW)
        assertThat(bench.store.deleteEverything()).isTrue()
        assertThat(bench.file.exists()).isFalse()
        // The new key can't be checked, so nothing is saved with it.
        assertThat(bench.store.change { keep(tasks[0]) }).isFalse()
        assertThat(bench.file.exists()).isFalse()
        bench.safe.excuses.clear()
        assertThat(bench.store.change { tokens { it.copy(used = 1) } }).isTrue()
        bench.restart()
        assertThat(bench.store.tasks.value).containsExactly(tasks[0])
    }

    @Test
    fun `a phone that can't make keys saves nothing instead of saving it openly`() = runBlocking<Unit> {
        bench.safe.makes = false
        assertThat(bench.store.open()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.change { keep(tasks[0]) }).isFalse()
        // It works with what it has in memory, and nothing of it is on the phone.
        assertThat(bench.store.tasks.value).containsExactly(tasks[0])
        assertThat(bench.file.exists()).isFalse()
        bench.safe.makes = true
        assertThat(bench.store.change { keep(tasks[0]) }).isTrue()
    }

    @Test
    fun `a file that disappeared is told, too`() = runBlocking<Unit> {
        fill()
        assertThat(bench.file.delete()).isTrue()
        bench.restart()
        aFreshStart()
    }
}
