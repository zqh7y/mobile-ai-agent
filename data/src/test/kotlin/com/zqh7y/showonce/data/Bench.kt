package com.zqh7y.showonce.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.zqh7y.showonce.model.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import java.io.File

/** A phone with a store on it that can be closed, looked at from outside, and opened again. */
internal class Bench(val safe: GlassSafe = GlassSafe()) : ExternalResource() {
    private val context: Context = ApplicationProvider.getApplicationContext()
    val file = File(context.noBackupFilesDir, Store.FILE)
    var store = Store(context, safe)
        private set

    override fun after() = runBlocking { store.close() }

    /** The app was closed and is started again. */
    suspend fun restart(): Opening {
        store.close()
        store = Store(context, safe)
        return store.open()
    }

    suspend fun keep(vararg tasks: Task) = check(store.change { tasks.forEach(::keep) })

    /** The file from outside, without the app. */
    fun <T> tables(what: SQLiteDatabase.() -> T): T = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.what() }

    fun count(table: String): Int = tables { longForQuery("SELECT COUNT(*) FROM `$table`") }.toInt()

    /** Opens and closes contents like the app does. */
    suspend fun contents(): Contents {
        val key = tables { blobForQuery("SELECT content FROM Value WHERE name = 'key'") }
        return Contents((Locks(safe).open(key) as Locks.Answer.Open).seal)
    }

    /** Everything this app ever wrote anywhere. */
    fun files(): List<File> = checkNotNull(context.dataDir).walk().filter { it.isFile }.toList()

    suspend fun runs(task: String? = null, newest: Int = Int.MAX_VALUE) = store.runs(task, newest).first()

    suspend fun messages(newest: Int = Int.MAX_VALUE) = store.messages(newest).first()

    companion object {
        val tables = listOf("Task", "Step", "ExtraMark", "Member", "Plan", "Run", "Message", "NoTouch", "Value")

        fun SQLiteDatabase.longForQuery(sql: String): Long = rawQuery(sql, null).use {
            it.moveToFirst()
            it.getLong(0)
        }

        fun SQLiteDatabase.blobForQuery(sql: String): ByteArray = rawQuery(sql, null).use {
            it.moveToFirst()
            it.getBlob(0)
        }
    }
}
