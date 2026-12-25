package com.zqh7y.showonce.e2e

import android.content.Context
import android.content.ContextWrapper
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.data.Opening
import com.zqh7y.showonce.data.PhoneKeySafe
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.data.StoredMessage
import com.zqh7y.showonce.model.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The key that the phone keeps for us, with a real phone behind it. It uses a folder and a key of its own, so the
 * tasks of the app stay as they are.
 *
 * [keeps] and [isStillThere] are two starts of the app, best with a restart of the phone in between. [forgets] is the last one.
 */
class SafeTest {
    private val folder = File(Phone.context.filesDir, "safe-test")
    private val safe = PhoneKeySafe("safe-test")
    private val here = object : ContextWrapper(Phone.context) {
        override fun getApplicationContext(): Context = this
        override fun getNoBackupFilesDir(): File = folder.apply { mkdirs() }
    }
    private val tasks = listOf(Task("t1", "$SECRET Anna", emptyList()), Task("t2", "$SECRET Ben", emptyList()))

    private fun store() = Store(here, safe)

    @Test
    fun keeps() = runBlocking<Unit> {
        folder.deleteRecursively()
        safe.delete()
        val store = store()
        store.open()
        assertThat(
            store.change {
                tasks.forEach(::keep)
                put(StoredMessage("m1", 1, "$SECRET hello"))
            },
        ).isTrue()
        assertThat(store.tasks.value).isEqualTo(tasks)
    }

    @Test
    fun isStillThere() = runBlocking<Unit> {
        assumeTrue("play SafeTest#keeps first", folder.exists())
        val store = store()
        assertThat(store.open()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(store.tasks.value).isEqualTo(tasks)
        assertThat(store.messages(10).first().map { it.content }).containsExactly("$SECRET hello")
        val files = folder.walk().filter { it.isFile }.toList()
        assertThat(files).isNotEmpty()
        for (f in files) {
            val bytes = String(f.readBytes(), Charsets.ISO_8859_1)
            for (way in listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE)) {
                assertWithMessage("a name in ${f.name}").that(String(SECRET.toByteArray(way), Charsets.ISO_8859_1) in bytes).isFalse()
            }
        }
    }

    /** What happens after a restore on another phone: the file is there, the key isn't. */
    @Test
    fun forgets() = runBlocking<Unit> {
        assumeTrue("play SafeTest#keeps first", folder.exists())
        safe.delete()
        val store = store()
        assertThat(store.open()).isEqualTo(Opening(Opening.How.ALL_LOST))
        assertThat(store.tasks.value).isEmpty()
        assertThat(store.change { keep(tasks[1]) }).isTrue()
        assertThat(store().apply { open() }.tasks.value).containsExactly(tasks[1])
        folder.deleteRecursively()
        safe.delete()
    }

    private companion object {
        /** Nobody writes this by accident. */
        const val SECRET = "Quokka"
    }
}
