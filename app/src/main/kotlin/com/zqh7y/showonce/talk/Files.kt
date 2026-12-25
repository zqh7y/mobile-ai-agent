package com.zqh7y.showonce.talk

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.data.Loaded
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.data.TaskFile
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.pages.Loading
import com.zqh7y.showonce.pages.Saving
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Tasks into a file and out of it. The user picks the file in the phone's own window, so the app can touch this
 * one and no other. A password is used once and never kept.
 */
class Files(
    private val app: Context,
    private val scope: CoroutineScope,
    private val store: Store,
    private val file: TaskFile,
    private val clock: () -> Long,
    private val slow: CoroutineDispatcher = Dispatchers.IO,
    private val tell: (Event) -> Unit,
) {
    /** What was found. Nothing of it is kept before the user says so. */
    class Found(val state: Loading, val tasks: List<Task> = emptyList(), val plans: List<TimePlan> = emptyList(), val leftOut: Int = 0)

    private class Made(val bytes: ByteArray, val leftOut: Int)

    private val _saving = MutableStateFlow(Saving.ASKS)
    val saving: StateFlow<Saving> = _saving.asStateFlow()
    private val _found = MutableStateFlow(Found(Loading.PICK))
    val found: StateFlow<Found> = _found.asStateFlow()
    private var made: Made? = null
    private var from: Uri? = null
    private var job: Job? = null

    /** One of the two pages was opened or left: nothing of the last time is left over. */
    fun begin() {
        job?.cancel()
        made = null
        from = null
        _saving.value = Saving.ASKS
        _found.value = Found(Loading.PICK)
    }

    /** Locks all tasks with this password. Then [pick] lets the user say where the file goes, and [put] gets the answer. */
    fun save(password: String, pick: () -> Unit) {
        if (_saving.value == Saving.BUSY) return
        _saving.value = Saving.BUSY
        job = scope.launch {
            val saved = file.save(store.tasks.value, store.plans.value, password)
            if (saved == null) {
                _saving.value = Saving.FAILED
            } else {
                made = Made(saved.bytes, saved.leftOut)
                pick()
            }
        }
    }

    /** @param where null when the user went back without a place */
    fun put(where: Uri?) {
        val what = made
        made = null
        if (where == null) {
            _saving.value = Saving.ASKS
            return
        }
        _saving.value = Saving.BUSY
        job = scope.launch {
            // Android may have ended the app while its window was open. Then there is nothing to write any more.
            val done = withContext(slow) { write(where, what?.bytes) }
            // First the news, then the page is free again: whoever waits for the page knows it by then.
            if (what != null && done) tell(Event.FileSaved(what.leftOut))
            _saving.value = if (done) Saving.ASKS else Saving.FAILED
        }
    }

    fun picked(what: Uri?) {
        if (what == null) return
        from = what
        _found.value = Found(Loading.PASSWORD)
    }

    fun open(password: String) {
        val what = from ?: return
        if (_found.value.state == Loading.BUSY) return
        _found.value = Found(Loading.BUSY)
        job = scope.launch {
            _found.value = when (val r = read(what, password)) {
                is Loaded.Fine -> Found(Loading.READY, r.tasks, r.plans, r.leftOut)
                Loaded.WrongPassword -> Found(Loading.WRONG_PASSWORD)
                Loaded.Broken -> Found(Loading.BROKEN)
                Loaded.Newer -> Found(Loading.NEWER)
            }
        }
    }

    /** "Take them": now they are the user's own tasks. */
    fun take() {
        val f = _found.value
        if (f.tasks.isEmpty()) return
        begin()
        tell(Event.Loaded(f.tasks, f.plans))
    }

    private suspend fun read(what: Uri, password: String): Loaded = withContext(slow) {
        // Whoever offers the file is another app, and it can go wrong in every way there is.
        guarded(Loaded.Broken) { app.contentResolver.openInputStream(what)?.use { file.load(it, password, clock()) } ?: Loaded.Broken }
    }

    /** Only true when the file really holds what it should. */
    private suspend fun write(where: Uri, bytes: ByteArray?): Boolean {
        var began = false
        val done = bytes != null && guarded(false) {
            val out = app.contentResolver.openOutputStream(where, "wt") ?: return@guarded false
            began = true
            out.use { it.write(bytes) }
            holds(where, bytes)
        }
        // A half or an empty file with a nice name would look like a saved one. But if the user picked an older file and nothing
        // was written yet, that one is still whole.
        if (!done && (began || holds(where, ByteArray(0)))) guarded(false) { DocumentsContract.deleteDocument(app.contentResolver, where) }
        return done
    }

    private suspend fun holds(where: Uri, bytes: ByteArray): Boolean = guarded(false) {
        app.contentResolver.openInputStream(where)?.buffered()?.use { file -> bytes.all { it == file.read().toByte() } && file.read() < 0 } ?: false
    }

    /** Android hands on nearly everything that goes wrong inside the other app. */
    private inline fun <T> guarded(otherwise: T, what: () -> T): T = try {
        what()
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        otherwise
    } catch (_: RuntimeException) {
        otherwise
    }
}
