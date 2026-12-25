package com.zqh7y.showonce.data

import android.database.sqlite.SQLiteBlobTooBigException
import android.database.sqlite.SQLiteDatabaseCorruptException
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer

/** Reads what has to be in memory. What can't be read is left out and noted, and the rest goes on as if nothing had happened. */
internal class Loader(private val rows: Rows, private val contents: Contents) {
    var lostTasks = 0
        private set
    var lostTimes = false
        private set
    var lostSettings = false
        private set

    /**
     * Something in the file is broken. Where one thing is broken, others may be that nobody notices, like the index of a
     * table. So nothing is repaired: what could be read belongs into a new file.
     */
    var damaged = false
        private set

    private val taskRows = TaskRows(rows, contents) { damaged = true }

    /** What to do once everything was read. */
    private val tidying = ArrayList<() -> Unit>()

    /** @throws SQLiteDatabaseCorruptException when not even the list of the tasks can be read */
    fun load(): Held {
        val tasks = rows.tasks().mapNotNull(::task)
        val times = whole(rows::plans) { lostTimes = true }.mapNotNull(::time).filter { p -> tasks.any { it.id == p.taskId } }
        val tokens = value(ValueRow.TOKENS, TokenState.serializer()) {}
        return Held(tasks, times, settings(), tokens ?: TokenState())
    }

    /** So that what this version of the app doesn't understand isn't told again after every start. */
    fun tidy() = tidying.forEach { it() }

    private fun task(row: TaskRow): Task? {
        val task = readable({ taskRows.read(row) }) {
            // Tasks of a newer version stay where they are. It may come back one day.
            if (!row.reported) {
                lostTasks++
                tidying += { rows.setReported(row.id, true) }
            }
        }
        if (task != null && row.reported) tidying += { rows.setReported(row.id, false) }
        return task
    }

    private fun time(row: PlanRow): TimePlan? = readable({ contents.open(row.content, TimePlan.serializer(), PlanRow.spot(row.task)) }) {
        lostTimes = true
        tidying += { rows.deletePlan(row.task) }
    }

    private fun settings(): Settings {
        val lost = { lostSettings = true }
        val rest = value(ValueRow.SETTINGS, Settings.serializer(), lost) ?: Settings()
        val noTouch = whole(rows::noTouch, lost).mapNotNull { row ->
            readable({ contents.open(row.content, String.serializer(), NoTouchRow.spot(row.number)) }, lost)
        }
        return rest.copy(noTouch = noTouch.toSet())
    }

    private fun <T : Any> value(name: String, how: KSerializer<T>, orElse: () -> Unit): T? =
        readable({ rows.value(name)?.let { contents.open(it, how, ValueRow.spot(name)) } }) {
            orElse()
            tidying += { rows.deleteValue(name) }
        }

    private fun <T> whole(read: () -> List<T>, orElse: () -> Unit): List<T> = try {
        read()
    } catch (_: SQLiteDatabaseCorruptException) {
        damaged = true
        orElse()
        emptyList()
    }

    private fun <T : Any> readable(read: () -> T?, orElse: () -> Unit): T? {
        try {
            return read()
        } catch (e: Unreadable) {
            if (e.forever) damaged = true
        } catch (_: SQLiteDatabaseCorruptException) {
            damaged = true
        } catch (_: SQLiteBlobTooBigException) {
            damaged = true
        }
        orElse()
        return null
    }
}
