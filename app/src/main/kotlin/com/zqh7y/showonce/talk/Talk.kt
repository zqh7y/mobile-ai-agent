package com.zqh7y.showonce.talk

import com.zqh7y.showonce.chat.Chat
import com.zqh7y.showonce.chat.Effect
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.Memory
import com.zqh7y.showonce.chat.Message
import com.zqh7y.showonce.chat.Reply
import com.zqh7y.showonce.chat.World
import com.zqh7y.showonce.data.Changes
import com.zqh7y.showonce.data.Opening
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.data.StoredMessage
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.SoFar
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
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
 * @param does everything that is not about data. It also hears what happened before.
 */
class Talk(
    private val scope: CoroutineScope,
    private val store: Store,
    private val facts: suspend (List<RunRecord>) -> World,
    private val answer: (Event, Chat, World) -> Reply,
    private val typed: (String, Chat) -> Event,
    private val does: (Effect, Event) -> Unit,
) {
    private val jobs = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val _chat = MutableStateFlow<Chat?>(null)

    /** Null until it was read. */
    val chat: StateFlow<Chat?> = _chat.asStateFlow()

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
        val messages = store.messages(MOST_MESSAGES).first().mapNotNull { read(Message.serializer(), it.content) }
        val memory = store.memory()?.let { read(Memory.serializer(), it) } ?: Memory()
        runs = store.runs(newest = MOST_RUNS).first()
        // A number is never used twice, not even when the memory is lost.
        _chat.value = Chat(messages, memory.copy(lastMessage = maxOf(memory.lastMessage, messages.maxOfOrNull { it.id } ?: 0)))
        store.opening.value?.let(::lost)?.let { handle(it) }
    }

    private fun lost(o: Opening): Event? {
        val all = o.how == Opening.How.ALL_LOST
        val lost = Event.Lost(all, o.lostTasks, o.lostTimes, o.lostSettings)
        return lost.takeIf { all || o.lostTasks > 0 || o.lostTimes || o.lostSettings }
    }

    /** From the very first word, after everything was deleted. */
    suspend fun begin() {
        runs = emptyList()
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
        val saved = keep(before, reply, over = world.far?.takeIf { it == reply.chat.memory.noted?.far })
        for (e in reply.effects) if (!e.isData) does(e, event)
        // What couldn't be saved goes into the file with the next answer, see [Store.change]. This may already be the next one.
        if (!saved && event != Event.NotSaved) handle(Event.NotSaved)
    }

    /**
     * The answer and everything it changes come into the file together, or not at all.
     * @param over the note about a run whose end is known now. It goes away together with that.
     * @return false when the phone couldn't write.
     */
    private suspend fun keep(before: Chat, reply: Reply, over: SoFar?): Boolean {
        val old = before.messages.associateBy { it.id }
        val now = reply.chat.messages
        val fresh = now.filter { old[it.id] != it }
        val gone = now.count { it.id in old } < old.size
        val data = reply.effects.filter { it.isData }
        val remembers = reply.chat.memory != before.memory
        if (fresh.isEmpty() && !gone && data.isEmpty() && !remembers && over == null) return true
        return store.change {
            if (gone) clearMessages()
            for (m in if (gone) now else fresh) put(StoredMessage(m.id.toString(), m.at, json.encodeToString(Message.serializer(), m)))
            if (remembers) memory(json.encodeToString(Memory.serializer(), reply.chat.memory))
            for (e in data) carryOut(e)
            over?.let(::isOver)
        }
    }

    private val Effect.isData: Boolean get() = when (this) {
        is Effect.Keep, is Effect.Forget, is Effect.SetTime, is Effect.RemoveTime, is Effect.Remember, is Effect.SaveTokens, is Effect.Change -> true
        else -> false
    }

    private fun Changes.carryOut(e: Effect) {
        when (e) {
            is Effect.Keep -> keep(e.task)
            is Effect.Forget -> forget(e.taskId)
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

    private companion object {
        val json = Json { ignoreUnknownKeys = true }

        /** Thirty days of chat are rarely more. */
        const val MOST_MESSAGES = 500
        const val MOST_RUNS = 2_000
    }
}
