package com.zqh7y.showonce.data

import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/** @property leftOut tasks that didn't fit in, or that couldn't have been loaded again */
class Saved(val bytes: ByteArray, val leftOut: Int)

/** What came out of a file. */
sealed interface Loaded {
    /**
     * Nothing is kept yet. First the user sees every task with its steps, then [Store.change] keeps them.
     *
     * @property tasks with new ids, careful and untested
     * @property plans their times, all switched off
     * @property leftOut tasks with something in them that this app never writes
     */
    class Fine(val tasks: List<Task>, val plans: List<TimePlan>, val leftOut: Int) : Loaded

    /** The file is fine, but doesn't open. It can also mean that somebody changed the file on purpose, see [LockedFile]. */
    data object WrongPassword : Loaded

    /** From a newer version of the app. Only the beginning was looked at, nobody tried the password. */
    data object Newer : Loaded

    /** Damaged, much too big, or not a file of ours at all. */
    data object Broken : Loaded
}

/**
 * All tasks in one file that only opens with the password of the user. Nobody can bring back a lost password.
 *
 * A file comes from outside, so nothing in it is taken for granted, see [Distrust]. Whatever is wrong with it, nothing is ever
 * thrown out of here: exceptions like to quote what they stumbled over.
 */
class TaskFile internal constructor(
    private val ownPackage: String,
    private val appName: (String) -> String?,
    private val background: CoroutineDispatcher,
    private val rounds: Int,
    private val patienceMillis: Long,
) {
    /**
     * @param ownPackage this app. Nothing from a file ever presses something in here.
     * @param appName what an app is called on this phone, null when it isn't there. What the file says could be a lie.
     */
    constructor(ownPackage: String, appName: (String) -> String?) : this(ownPackage, appName, Dispatchers.IO, LockedFile.ROUNDS, PATIENCE_MILLIS)

    /** One task the way it stands in the file, with its time. */
    @Serializable
    internal class Entry(val task: Task, val plan: TimePlan? = null)

    /**
     * Takes a second or more, because the password is stirred for so long.
     * @param password not empty
     * @return null when the phone can't do it, for example because it has no memory left
     */
    suspend fun save(tasks: List<Task>, plans: List<TimePlan>, password: String): Saved? {
        require(password.isNotEmpty())
        return quietly(null) {
            val distrust = Distrust(ownPackage, appName) { ensureActive() }
            val room = Room()
            // One by one: a task that doesn't fit, or that couldn't be loaded again, doesn't keep the others out.
            val fitting = tasks.mapNotNull { t -> entry(t, plans.firstOrNull { it.taskId == t.id }, distrust)?.takeIf(room::take) }
            val all = pack(fitting.joinToString(",", "[", "]").encodeToByteArray())
            Saved(LockedFile.close(all, password, rounds), leftOut = tasks.size - fitting.size)
        }
    }

    /**
     * Takes a second or more, like [save].
     * @param from stays open. Only the first five megabytes are read, however long it is.
     */
    suspend fun load(from: InputStream, password: String, now: Long): Loaded = quietly(Loaded.Broken) {
        val start = read(from, LockedFile.START_BYTES)
        if (LockedFile.isNewer(start)) return@quietly Loaded.Newer
        val file = start + read(from, MOST_BYTES + 1 - start.size)
        if (file.size > MOST_BYTES) return@quietly Loaded.Broken
        when (val opened = LockedFile.open(file, password)) {
            LockedFile.Opened.Broken -> Loaded.Broken

            LockedFile.Opened.WrongPassword -> Loaded.WrongPassword

            is LockedFile.Opened.Fine -> {
                val entries = entries(opened.contents)
                withTimeoutOrNull(patienceMillis) { checked(entries, Distrust(ownPackage, appName) { ensureActive() }, now) } ?: Loaded.Broken
            }
        }
    }

    /** Whatever goes wrong ends here and says nothing. */
    private suspend fun <T> quietly(otherwise: T, what: suspend CoroutineScope.() -> T): T = withContext(background) {
        try {
            what()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            otherwise
        } catch (_: OutOfMemoryError) {
            otherwise
        }
    }

    // ---- Writing ----------------------------------------------------------------------------------------------------

    /** Null when it couldn't be loaded again. Better to hear that now than on the next phone. */
    private fun entry(task: Task, plan: TimePlan?, distrust: Distrust): String? {
        // Only what comes back is written: nothing that was learned, no times of runs.
        val t = distrust.task(task, now = 0) ?: return null
        return try {
            Written.json(json, Entry.serializer(), Entry(t, plan?.let { distrust.plan(it, t.id) }))
                .takeIf { entries(pack("[$it]".encodeToByteArray())).single().task == t }
        } catch (_: SerializationException) {
            null
        } catch (_: IOException) {
            // Too big for any file.
            null
        }
    }

    /** What still fits in. The same limits hold when a file is loaded. */
    private class Room {
        private var tasks = MOST_TASKS
        private var bytes = MOST_UNPACKED - 2
        private var commas = MOST_COMMAS
        private var packed = MOST_BYTES - LockedFile.FRAME_BYTES - 1_000

        fun take(entry: String): Boolean {
            val plain = entry.encodeToByteArray()
            val itsBytes = plain.size + 1
            val itsCommas = entry.count { it == ',' } + 1
            // Together they need less room than alone.
            val itsPacked = pack(plain).size
            if (tasks < 1 || itsBytes > bytes || itsCommas > commas || itsPacked > packed) return false
            tasks--
            bytes -= itsBytes
            commas -= itsCommas
            packed -= itsPacked
            return true
        }
    }

    // ---- Reading ----------------------------------------------------------------------------------------------------

    private fun checked(entries: List<Entry>, distrust: Distrust, now: Long): Loaded {
        val fine = entries.mapNotNull { e -> distrust.task(e.task, now)?.let { t -> Entry(t, e.plan?.let { distrust.plan(it, t.id) }) } }
        return Loaded.Fine(fine.map { it.task }, fine.mapNotNull { it.plan }, leftOut = entries.size - fine.size)
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun entries(packed: ByteArray): List<Entry> = Unpacking(packed).use { json.decodeFromStream(ListSerializer(Entry.serializer()), it) }
        .also { if (it.size > MOST_TASKS) throw IOException() }

    /** The next bytes, fewer when it ends before, and never more than [most], also when it has no end. */
    private fun read(from: InputStream, most: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val part = ByteArray(minOf(most, 64 * 1024))
        while (out.size() < most) {
            val n = from.read(part, 0, minOf(part.size, most - out.size()))
            // Zero isn't allowed here. Whoever says it would say it forever.
            if (n < 1) break
            out.write(part, 0, n)
        }
        return out.toByteArray()
    }

    /**
     * Unpacks only so much. A few kilobytes can be packed in a way that they fill the memory of any phone. And every single
     * value needs memory, however short it is, so the commas are counted, too.
     */
    private class Unpacking(packed: ByteArray) : InflaterInputStream(ByteArrayInputStream(packed)) {
        private var bytes = 0
        private var commas = 0

        override fun read(to: ByteArray, at: Int, most: Int): Int {
            val n = super.read(to, at, most)
            for (i in at until at + n) if (to[i] == COMMA) commas++
            bytes += maxOf(n, 0)
            if (bytes > MOST_UNPACKED || commas > MOST_COMMAS) throw IOException()
            return n
        }
    }

    internal companion object {
        /** Refuses everything it doesn't know. When something is added to the tasks, [LockedFile.VERSION] goes up. */
        private val json = Json

        const val MOST_TASKS = 200
        const val MOST_BYTES = 5_000_000
        const val MOST_UNPACKED = 20_000_000
        const val MOST_COMMAS = 1_000_000

        /** Somebody could fill a file with names that take long to check. 200 real tasks take a fraction of a second on a PC. */
        const val PATIENCE_MILLIS = 60_000L
        private const val COMMA = ','.code.toByte()

        fun pack(plain: ByteArray): ByteArray = ByteArrayOutputStream().also { out -> DeflaterOutputStream(out).use { it.write(plain) } }.toByteArray()
    }
}
