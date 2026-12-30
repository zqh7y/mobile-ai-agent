package com.zqh7y.showonce.talk

import com.zqh7y.showonce.chat.Back
import com.zqh7y.showonce.chat.Chat
import com.zqh7y.showonce.chat.Chats
import com.zqh7y.showonce.chat.Effect
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.GENERAL
import com.zqh7y.showonce.chat.Memory
import com.zqh7y.showonce.chat.Message
import com.zqh7y.showonce.chat.Reply
import com.zqh7y.showonce.chat.World
import com.zqh7y.showonce.data.Changes
import com.zqh7y.showonce.data.Opening
import com.zqh7y.showonce.data.Removed
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.data.StoredMessage
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.service.Aloud
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Everything that happens in the app comes here, one after the other: the conversation answers, its answer is shown and
 * kept, and then the rest of the app does what it says. All of it on the main thread, only the file is read and written
 * elsewhere.
 * @param typed what a typed line is in this chat: a word of the question at the bottom, or something new.
 * @param undoMillis so long something that was deleted can be brought back.
 * @param does everything that is not about data. It also hears what happened before.
 */
class Talk(
    private val scope: CoroutineScope,
    private val store: Store,
    private val facts: suspend (List<RunRecord>) -> World,
    private val answer: (Event, Chat, World) -> Reply,
    private val typed: (String, Chat) -> Event,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
    private val does: (Effect, Event) -> Unit,
) {
    private val jobs = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val _chat = MutableStateFlow<Chat?>(null)

    /** Null until it was read. */
    val chat: StateFlow<Chat?> = _chat.asStateFlow()

    private val _undo = MutableStateFlow<Undo?>(null)

    /** What can still be brought back. It is only here and not in the file any more, so whoever ends the app has deleted it. */
    val undo: StateFlow<Undo?> = _undo.asStateFlow()

    /** What was deleted last. */
    class Undo internal constructor(internal val back: Back, internal val removed: Removed, internal val runs: List<RunRecord>) {
        val chat: String get() = back.chat

        /** Null when the chat had no name. */
        val name: String? get() = back.name
    }

    /** The last runs of all tasks. Nobody else writes them, so they only have to be read once. */
    private var runs = emptyList<RunRecord>()

    fun start() {
        scope.launch {
            load()
            for (job in jobs) job()
        }
    }

    fun tell(event: Event) = then { handle(event) }

    /** The same, and it comes back when the event was answered. */
    suspend fun told(event: Event) {
        val done = CompletableDeferred<Unit>()
        then {
            handle(event)
            done.complete(Unit)
        }
        done.await()
    }

    /** For everything else that changes tasks or settings, so that the next answer already knows it. */
    fun then(job: suspend () -> Unit) {
        jobs.trySend(job)
    }

    private suspend fun load() {
        store.open()
        // As long as the phone doesn't give out the file, nothing is said. It would look as if everything was gone.
        store.opening.first { it != null && it.how != Opening.How.NOT_NOW }
        val sorted = sort().associateBy { it.id }
        val messages = store.messages(MOST_MESSAGES).first().mapNotNull { read(Message.serializer(), it.content) }.map { sorted[it.id] ?: it }
        val memory = store.memory()?.let { read(Memory.serializer(), it) } ?: Memory()
        runs = store.runs(newest = MOST_RUNS).first()
        // A number is never used twice, not even when the memory is lost.
        _chat.value = Chat(messages, memory.copy(lastMessage = maxOf(memory.lastMessage, messages.maxOfOrNull { it.id } ?: 0)))
        store.opening.value?.let(::lost)?.let { handle(it) }
        // The app was ended before the time for undo was over.
        if (memory.deleted != null) handle(Event.DeletedForGood)
    }

    /** Messages from the time when there was only one chat. All of them find their chat together, or after the next start. */
    private suspend fun sort(): List<Message> {
        val old = store.messagesWithoutChat()
        if (old.isEmpty()) return emptyList()
        val read = old.associate { it.id to read(Message.serializer(), it.content) }
        val sorted = Chats.sorted(read.values.filterNotNull(), store.tasks.value)
        store.change {
            // What nobody understands goes to the general chat as it is. A newer version may read it.
            for (m in old) if (read[m.id] == null) put(m.copy(chat = GENERAL))
            for (m in sorted) put(stored(m))
        }
        return sorted
    }

    private fun stored(m: Message) = StoredMessage(m.id.toString(), m.at, json.encodeToString(Message.serializer(), m), m.chat)

    private fun lost(o: Opening): Event? {
        val all = o.how == Opening.How.ALL_LOST
        val lost = Event.Lost(all, o.lostTasks, o.lostTimes, o.lostSettings)
        return lost.takeIf { all || o.lostTasks > 0 || o.lostTimes || o.lostSettings }
    }

    /** From the very first word, after everything was deleted. */
    suspend fun begin() {
        runs = emptyList()
        _undo.value = null
        _chat.value = Chat()
        handle(Event.Opened)
    }

    private suspend fun handle(said: Event) {
        val before = _chat.value ?: return
        val event = if (said is Event.Typed) typed(said.text, before) else said
        val world = facts(runs)
        val reply = answer(event, before, world)
        _chat.value = reply.chat
        for (e in reply.effects) if (e is Effect.Remember) runs = (listOf(e.run) + runs).take(MOST_RUNS)
        val old = _undo.value
        val removed = reply.effects.filterIsInstance<Effect.Forget>().map { Removed(it.taskId) }
        val saved = keep(before, reply, removed, over = world.far?.takeIf { it == reply.chat.memory.noted?.far })
        if (reply.effects.any { it is Effect.Bring } && old != null) runs = (runs + old.runs).sortedByDescending { it.start }
        reply.back?.let { b -> undoable(b, removed.first { it.id == b.chat }) }
        if (reply.chat.memory.deleted == null) _undo.value = null
        for (e in reply.effects) {
            if (e == Effect.TakeBack) {
                old?.let { handle(Event.TookBack(it.back, typed = true)) }
            } else if (!e.isData) {
                does(e, event)
            }
        }
        // What couldn't be saved goes into the file with the next answer, see [Store.change]. This may already be the next one.
        if (!saved && event != Event.NotSaved) handle(Event.NotSaved)
    }

    private fun undoable(back: Back, removed: Removed) {
        val (gone, others) = runs.partition { it.taskId == back.chat }
        runs = others
        val undo = Undo(back, removed, gone)
        _undo.value = undo
        scope.launch {
            delay(undoMillis())
            then { if (_undo.value === undo) handle(Event.DeletedForGood) }
        }
    }

    /** Brings back what was deleted last, exactly as it was. */
    fun takeBack() = then { _undo.value?.let { handle(Event.TookBack(it.back)) } }

    /** Whoever leaves the app has had enough time. */
    fun letGo() = then { if (_undo.value != null) handle(Event.DeletedForGood) }

    /**
     * The answer and everything it changes come into the file together, or not at all.
     * @param over the note about a run whose end is known now. It goes away together with that.
     * @return false when the phone couldn't write.
     */
    private suspend fun keep(before: Chat, reply: Reply, removed: List<Removed>, over: SoFar?): Boolean {
        val old = before.messages.associateBy { it.id }
        val now = reply.chat.messages
        val fresh = now.filter { old[it.id] != it }
        val left = now.mapTo(HashSet()) { it.id }
        val gone = before.messages.filter { it.id !in left }
        // Nothing that was there is left, so the ones that are too old to be here go, too.
        val stays = now.filter { it.id in old }.mapTo(HashSet()) { it.chat }
        val cleared = gone.map { it.chat }.toSet() - stays
        val data = reply.effects.filter { it.isData }
        val remembers = reply.chat.memory != before.memory
        if (fresh.isEmpty() && gone.isEmpty() && data.isEmpty() && !remembers && over == null) return true
        // Taken now: the change may be done once more, when something else was deleted.
        val back = _undo.value?.removed
        return store.change {
            for (e in data) carryOut(e, removed, back)
            for (chat in cleared) clearMessages(chat)
            for (m in gone) if (m.chat !in cleared) forgetMessage(m.id.toString())
            for (m in fresh) put(stored(m))
            if (remembers) memory(json.encodeToString(Memory.serializer(), reply.chat.memory))
            over?.let(::isOver)
        }
    }

    private val Effect.isData: Boolean get() = when (this) {
        is Effect.Keep, is Effect.Forget, is Effect.Bring, is Effect.SetTime, is Effect.RemoveTime, is Effect.Remember, is Effect.SaveTokens,
        is Effect.Change,
        -> true

        else -> false
    }

    private fun Changes.carryOut(e: Effect, removed: List<Removed>, back: Removed?) {
        when (e) {
            is Effect.Keep -> keep(e.task)
            is Effect.Forget -> forget(removed.first { it.id == e.taskId })
            is Effect.Bring -> back?.let(::bring)
            is Effect.SetTime -> keep(e.plan)
            is Effect.RemoveTime -> forgetPlan(e.taskId)
            is Effect.Remember -> add(e.run)
            is Effect.SaveTokens -> tokens { e.state }
            is Effect.Change -> settings { e.settings }
            else -> Unit
        }
    }

    /** What an older or newer version of the app wrote and nobody understands any more is left out. */
    private fun <T> read(how: KSerializer<T>, text: String): T? = try {
        json.decodeFromString(how, text)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        // A sentence that has other gaps now.
        null
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Thirty days of chat are rarely more. */
        private const val MOST_MESSAGES = 500

        /** Long enough to see what was deleted, and to want it back. */
        private const val UNDO_MILLIS = 10_000L
        private const val MOST_RUNS = 2_000

        /** Whoever has the screen read aloud hears of "Undo" late, and has to find it first. */
        private const val UNDO_ALOUD = 30_000L

        fun undoTime(aloud: Aloud): Long = maxOf(aloud.time(UNDO_MILLIS, withButtons = true), if (aloud.isOn) UNDO_ALOUD else UNDO_MILLIS)
    }
}
