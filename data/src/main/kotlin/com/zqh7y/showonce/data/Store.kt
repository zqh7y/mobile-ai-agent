package com.zqh7y.showonce.data

import android.content.Context
import android.database.SQLException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.util.concurrent.TimeUnit

/** What the store found when it was opened. When something is lost, the user should hear it once. */
data class Opening(
    val how: How,
    /** Tasks that can't be read any more. All others are there. */
    val lostTasks: Int = 0,
    /** At least one task doesn't run at its time any more. */
    val lostTimes: Boolean = false,
    /** Then the defaults count again: nobody agreed to anything, and apps the user had closed for us may be open. */
    val lostSettings: Boolean = false,
) {
    enum class How {
        /** Everything is there, or there was nothing yet. */
        FINE,

        /** The key of the phone is gone, or the file is. Nothing could be saved, the app begins anew. */
        ALL_LOST,

        /**
         * The phone doesn't give out the key or the file right now. Nothing was deleted, and nothing can be saved.
         * [Store.open] tries it again, [Store.deleteEverything] begins anew.
         */
        NOT_NOW,
    }
}

/**
 * Everything the app remembers, encrypted, in one file that never leaves the phone.
 *
 * What the service needs all the time lies in memory: [tasks], [plans], [settings] and [tokens] can be asked from the main
 * thread. Everything else waits in the background, one after the other. A broken phone never makes it throw.
 */
class Store(context: Context, safe: KeySafe = PhoneKeySafe(), private val background: CoroutineDispatcher = Dispatchers.IO) {
    /** An open file and what is needed to read it. */
    private class Base(val database: StoreDatabase, val key: ByteArray, val contents: Contents) {
        val rows = database.rows()
    }

    private val context: Context by lazy { context.applicationContext }
    private val file: File by lazy { File(this.context.noBackupFilesDir, FILE) }

    /** Takes the place of a damaged file once it is complete. */
    private val better: File by lazy { File("${file.path}.new") }
    private val locks = Locks(safe)
    private val turn = Mutex()
    private var base: Base? = null

    private val _opening = MutableStateFlow<Opening?>(null)
    private val _tasks = MutableStateFlow(emptyList<Task>())
    private val _plans = MutableStateFlow(emptyList<TimePlan>())
    private val _settings = MutableStateFlow(Settings())
    private val _tokens = MutableStateFlow(TokenState())

    /** What the file says. Usually the same as what is in memory. */
    private var saved = Held()

    /** What happened since then, because the phone was full. The next change takes it along. */
    private val owed = ArrayList<Changes.() -> Unit>()
    private val runsChanged = MutableStateFlow(0)
    private val messagesChanged = MutableStateFlow(0)

    /** Null until the file was read. Before that everything below is empty, which doesn't mean that there is nothing. */
    val opening: StateFlow<Opening?> = _opening.asStateFlow()

    /** In the order they were first kept. */
    val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()
    val plans: StateFlow<List<TimePlan>> = _plans.asStateFlow()

    /** Until the file was read these are the defaults: nobody agreed to anything, so the service does nothing. */
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val tokens: StateFlow<TokenState> = _tokens.asStateFlow()

    fun task(id: String): Task? = tasks.value.firstOrNull { it.id == id }

    /** Reads the file. Worth calling as early as possible. Everything else would call it anyway. */
    suspend fun open(): Opening = inTurn { find() }

    /**
     * Changes something. Everything in [what] happens together or not at all. Afterwards it is in the file and in memory.
     * @return false when the phone couldn't save it, for example because it is full. Then tasks, times, settings and tokens
     * are changed in memory only, and the whole change goes into the file together with the next one that works.
     */
    suspend fun change(what: Changes.() -> Unit): Boolean = inTurn {
        find()
        write(what)
    }

    /** The newest first. */
    fun runs(task: String? = null, newest: Int = Int.MAX_VALUE): Flow<List<RunRecord>> = watch(runsChanged) { base ->
        base.rows.runs(task, newest).mapNotNull { base.read(it.content, RunRecord.serializer(), RunRow.spot(it.task, it.start, it.done)) }
    }

    /**
     * By task: when the runs began that came to their end, no earlier than [from]. All of them and not only the last one,
     * because that one may lie in the future: the clock of the phone was wrong once, and somebody set it right.
     */
    suspend fun doneSince(from: Long): Map<String, List<Long>> = inTurn {
        ask(emptyMap()) { base -> base.rows.doneSince(from).groupBy({ it.task }, { it.start }) }
    }

    /** How often this task was started since [from]. */
    suspend fun runsSince(task: String, from: Long): Int = inTurn { ask(0) { it.rows.countRuns(task, from) } }

    /**
     * The newest ones, the oldest of them first. When there are more, every chat gives the same number of them: one in which
     * much is said doesn't push out what was said last in the others.
     */
    fun messages(newest: Int): Flow<List<StoredMessage>> = watch(messagesChanged) { base ->
        newest(base.rows, newest).asReversed().mapNotNull { base.read(it) }
    }

    private fun newest(rows: Rows, most: Int): List<MessageRow> {
        val places = rows.messagePlaces()
        if (places.size <= most) return rows.messages(most)
        val said = HashMap<String?, Int>()
        // Sorting keeps the order of those that are equal, so in the last round the newest ones are taken.
        val best = places.map { it.number to said.merge(it.chat, 1, Int::plus)!! }.sortedBy { it.second }.take(most).mapTo(HashSet()) { it.first }
        return places.map { it.number }.filter { it in best }.chunked(AT_ONCE).flatMap(rows::messages)
    }

    /** Lines from the time when there was only one chat, the oldest first. Whoever knows where they belong puts them there. */
    suspend fun messagesWithoutChat(): List<StoredMessage> = inTurn {
        ask(emptyList()) { base -> base.rows.messagesWithoutChat().mapNotNull { base.read(it) } }
    }

    private fun Base.read(row: MessageRow): StoredMessage? =
        read(row.content, String.serializer(), MessageRow.spot(row.id, row.at, row.chat))?.let { StoredMessage(row.id, row.at, it, row.chat) }

    /** What [Changes.memory] kept last. Null when there is none yet, or when it can't be read any more. */
    suspend fun memory(): String? = inTurn {
        ask(null) { base -> base.rows.value(ValueRow.MEMORY)?.let { base.read(it, String.serializer(), ValueRow.spot(ValueRow.MEMORY)) } }
    }

    /** What [Changes.running] kept last. There is only something when the app was ended in the middle of a run. */
    suspend fun running(): SoFar? = inTurn {
        ask(null) { base -> base.rows.value(ValueRow.RUNNING)?.let { base.read(it, SoFar.serializer(), ValueRow.spot(ValueRow.RUNNING)) } }
    }

    /**
     * Throws away runs after 90 days and the chat after 30. Nothing else does it, so the promise in the privacy text only
     * holds when this is called after every start and once a day.
     */
    suspend fun clean(now: Long): Boolean = inTurn {
        find()
        // Without a file there is nothing old, and no reason to make one.
        if (base == null) _opening.value?.how != Opening.How.NOT_NOW else write { clean(now) }
    }

    /** The file, the key and everything in memory. Afterwards the app is as new. @return false when the phone didn't let go of something. */
    suspend fun deleteEverything(): Boolean = inTurn {
        val all = wipe()
        _opening.value = Opening(Opening.How.FINE)
        all
    }

    /** As if the app was closed. The next one that asks opens it again. */
    internal suspend fun close() = inTurn {
        base?.database?.close()
        base = null
        _opening.value = null
    }

    // ---- Opening ----------------------------------------------------------------------------------------------------

    private suspend fun find(): Opening {
        _opening.value?.takeIf { it.how != Opening.How.NOT_NOW }?.let { return it }
        val found = try {
            look()
        } catch (_: SQLiteDatabaseCorruptException) {
            anew(lost = true)
        } catch (_: SQLException) {
            Opening(Opening.How.NOT_NOW)
        } catch (_: IllegalStateException) {
            // This app is older than the file. Nobody but Room knows, and it says it like this.
            Opening(Opening.How.NOT_NOW)
        }
        _opening.value = found
        return found
    }

    private suspend fun look(): Opening {
        // No file yet is the usual first start. With a mark in the safe there once was one.
        if (!file.exists()) return anew(lost = locks.wereUsed())
        val database = StoreDatabase.open(context, file)
        try {
            val key = database.rows().value(ValueRow.KEY) ?: return anew(lost = locks.wereUsed())
            return when (val answer = locks.open(key)) {
                is Locks.Answer.Open -> load(Base(database, key, Contents(answer.seal))).also { locks.used() }
                Locks.Answer.Gone -> anew(lost = true)
                Locks.Answer.NotNow -> Opening(Opening.How.NOT_NOW)
            }
        } finally {
            if (base?.database !== database) database.close()
        }
    }

    private fun load(from: Base): Opening {
        val loader = Loader(from.rows, from.contents)
        val held = loader.load()
        base = from
        if (loader.damaged || !tidy(from, loader)) mend(held)
        begin(held)
        return Opening(Opening.How.FINE, loader.lostTasks, loader.lostTimes, loader.lostSettings)
    }

    /** @return false when the file turned out to be damaged */
    private fun tidy(base: Base, loader: Loader): Boolean = try {
        base.database.runInTransaction { loader.tidy() }
        true
    } catch (_: SQLiteDatabaseCorruptException) {
        false
    } catch (_: SQLException) {
        // The phone is full. Then the same loss is told once more after the next start.
        true
    }

    /** The first start, or a new beginning after a loss. The file is only made when there is something to save. */
    private fun anew(lost: Boolean): Opening {
        wipe()
        return Opening(if (lost) Opening.How.ALL_LOST else Opening.How.FINE)
    }

    // ---- Saving -----------------------------------------------------------------------------------------------------

    private suspend fun write(what: Changes.() -> Unit): Boolean {
        if (_opening.value?.how == Opening.How.NOT_NOW) return false
        val all: Changes.() -> Unit = {
            owed.forEach { it() }
            what()
        }
        val changes = try {
            (base ?: make())?.let { save(it, all) }
        } catch (e: SQLException) {
            // The file was damaged after it was read. Everything that counts is in memory.
            if (isDamage(e) && mend(saved)) saveAgain(all) else null
        } catch (_: Contents.TooBig) {
            if (owed.isEmpty()) return false
            // One of the older ones never fits. It must not hold up the others for ever.
            owed.clear()
            return write(what)
        }
        if (changes == null) {
            owed += what
            show(Changes(null, null, held()).apply(what).held)
            return false
        }
        owed.clear()
        saved = changes.held
        show(saved)
        if (changes.runsChanged) runsChanged.update { it + 1 }
        if (changes.messagesChanged) messagesChanged.update { it + 1 }
        return true
    }

    private fun held() = Held(tasks.value, plans.value, settings.value, tokens.value)

    private fun save(into: Base, what: Changes.() -> Unit): Changes {
        val changes = Changes(into.rows, into.contents, saved)
        into.database.runInTransaction { changes.what() }
        return changes
    }

    private fun saveAgain(what: Changes.() -> Unit): Changes? = try {
        base?.let { save(it, what) }
    } catch (_: SQLException) {
        null
    }

    /** The first thing that is ever saved makes the file and its keys. */
    private suspend fun make(): Base? {
        val made = locks.make() ?: return null
        val new = Base(StoreDatabase.open(context, file), made.closed, Contents(made.seal))
        return try {
            new.rows.put(ValueRow(ValueRow.KEY, new.key))
            locks.used()
            new.also { base = it }
        } catch (_: SQLException) {
            new.database.close()
            null
        }
    }

    /** A file that was emptied while the app was running has no tables any more. Everything else, like a full phone, goes by. */
    private fun isDamage(e: SQLException): Boolean = e is SQLiteDatabaseCorruptException || e.message.orEmpty().startsWith("no such table")

    /**
     * Writes everything that can still be read into a new file and puts it in the place of the damaged one, in this order. So
     * an app that is killed in the middle, or a full phone, loses nothing. Tasks and settings are in memory. Runs and the chat
     * move over closed as they are, or stay behind when their pages are the damaged ones.
     */
    private fun mend(held: Held): Boolean {
        val old = base ?: return false
        val runs = readable { old.rows.runs(null, Int.MAX_VALUE).filter { r -> held.tasks.any { it.id == r.task } } }
        val messages = readable { old.rows.messages(Int.MAX_VALUE) }
        val values = listOf(ValueRow.MEMORY, ValueRow.RUNNING).flatMap { name -> readable { listOfNotNull(old.rows.value(name)?.let { ValueRow(name, it) }) } }
        delete(better)
        val new = Base(StoreDatabase.open(context, better), old.key, old.contents)
        val done = try {
            new.database.runInTransaction {
                new.rows.put(ValueRow(ValueRow.KEY, new.key))
                Changes(new.rows, new.contents, Held()).fill(held)
                runs.forEach(new.rows::add)
                messages.forEach(new.rows::add)
                values.forEach(new.rows::put)
            }
            true
        } catch (_: SQLException) {
            false
        }
        new.database.close()
        if (done) {
            old.database.close()
            // What was left of the last change would be written into the new file.
            File("${file.path}-journal").delete()
            better.renameTo(file)
            base = Base(StoreDatabase.open(context, file), old.key, old.contents)
        }
        delete(better)
        return done
    }

    private fun <T> readable(what: () -> List<T>): List<T> = try {
        what()
    } catch (_: SQLException) {
        emptyList()
    }

    // ---- Everything else --------------------------------------------------------------------------------------------

    /** This is what the file says, and nothing else is known. */
    private fun begin(held: Held) {
        saved = held
        owed.clear()
        show(held)
    }

    private fun show(held: Held) {
        _tasks.value = held.tasks
        _plans.value = held.plans
        _settings.value = held.settings
        _tokens.value = held.tokens
    }

    private fun wipe(): Boolean {
        val gone = deleteFile()
        val keyGone = locks.delete()
        begin(Held())
        runsChanged.update { it + 1 }
        messagesChanged.update { it + 1 }
        return gone && keyGone
    }

    private fun deleteFile(): Boolean {
        base?.database?.close()
        base = null
        return delete(better) and delete(file)
    }

    private fun delete(database: File): Boolean {
        SQLiteDatabase.deleteDatabase(database)
        // Android's library notes in the cache who is using the file: an empty file, in folders that are called like the whole path.
        val note = File(context.cacheDir, "${database.path}.lck")
        generateSequence(note) { it.parentFile }.takeWhile { it != context.cacheDir }.forEach { it.delete() }
        return !database.exists() && !note.exists()
    }

    private fun <T> Base.read(closed: ByteArray, how: KSerializer<T>, spot: Spot): T? = try {
        contents.open(closed, how, spot)
    } catch (_: Unreadable) {
        null
    }

    private suspend fun <T> ask(nothing: T, what: (Base) -> T): T {
        find()
        return try {
            base?.let(what) ?: nothing
        } catch (e: SQLException) {
            // Only runs and the chat are read here. They are lost, but the next ones can be kept again.
            if (isDamage(e)) mend(saved)
            nothing
        }
    }

    private fun <T> watch(changed: StateFlow<Int>, what: (Base) -> List<T>): Flow<List<T>> =
        changed.map { inTurn { ask(emptyList(), what) } }.distinctUntilChanged()

    /** One after the other, off the main thread, and never only half of it. */
    private suspend fun <T> inTurn(what: suspend () -> T): T = turn.withLock { withContext(NonCancellable + background) { what() } }

    companion object {
        val RUNS_KEPT_MILLIS = TimeUnit.DAYS.toMillis(90)
        val MESSAGES_KEPT_MILLIS = TimeUnit.DAYS.toMillis(30)
        internal const val FILE = "store.db"

        /** Old phones don't take more than 999 values in one question. */
        private const val AT_ONCE = 500
    }
}
