package com.zqh7y.showonce.chat

import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TimePlan

/**
 * The chat for everything that isn't about one single task.
 *
 * All others are called like their task: the chat "t7" belongs to the task "t7". A new chat takes the number that its task
 * will have one day. So nobody has to write down which chat belongs to which task, and it can never be wrong.
 */
const val GENERAL = "general"

/**
 * One line in the list of chats.
 * @property taskId null for the general chat, and for a new one in which nothing was learned yet.
 * @property name what the user calls it, mostly the name of its task. Null when it has none.
 * @property app the package of the first app its task opens.
 * @property at when the last thing was said in it, by the clock of the phone. Null when nothing was said yet.
 * @property isNew the app said something in it that nobody has read yet. A list of tasks is no news.
 */
data class ChatLine(val id: String, val taskId: String?, val name: String?, val app: String?, val at: Long?, val isNew: Boolean = false)

/**
 * Something needs an answer now, in the chat [chat].
 * @property message the question, when it stands in that chat. Null when it is asked on top of another app.
 */
data class Asks(val chat: String, val why: Why, val message: Long? = null) {
    enum class Why {
        /** While the user shows something. */
        SHOW,

        /** In the middle of a run. */
        RUN,

        /** "It's time for ..." Answer with [Event.TimeAnswered]. */
        TIME,

        /** A question in the chat. */
        QUESTION,
    }
}

/**
 * Everything that is needed to bring back what was just deleted. Only in memory, never in a file.
 * @property task null when the chat had none.
 * @property closed messages of other chats, as they were before their choices were closed.
 */
class Back internal constructor(
    val chat: String,
    val task: Task?,
    internal val plan: TimePlan?,
    internal val place: Int,
    internal val messages: List<Message>,
    internal val closed: List<Message>,
    internal val memory: Memory,
) {
    /** What the user called it. */
    val name: String? get() = task?.name ?: memory.names[chat]
}

/** What there is to know about the chats, from the outside. */
object Chats {
    /** The general one is always there and comes first, then the one that was used last. */
    fun all(chat: Chat, tasks: List<Task>): List<ChatLine> {
        val last = chat.messages.associateBy { it.chat }
        val names = chat.memory.names
        fun line(id: String, t: Task?, name: String?): ChatLine {
            val m = last[id]
            return ChatLine(id, t?.id, name, t?.let(::app), m?.at, isNew = m != null && m.who == Who.APP && m.body !is Body.Stripes && !chat.memory.hasSeen(m))
        }
        val lines = tasks.map { line(it.id, it, it.name) } +
            (last.keys + chat.memory.empty - GENERAL - tasks.map { it.id }.toSet()).map { line(it, null, names[it]) }
        val made = tasks.associate { it.id to it.created }
        return listOf(line(GENERAL, null, null)) + lines.sortedByDescending { it.at ?: made[it.id] ?: Long.MAX_VALUE }
    }

    private fun app(t: Task): String? = t.steps.firstOrNull { it.kind == StepKind.OPEN_APP }?.values?.appPackage

    /** The oldest first. */
    fun messages(chat: Chat, id: String): List<Message> = chat.messages.filter { it.chat == id }

    /**
     * What needs an answer now, wherever the user is. The most urgent one, if there are several.
     * @param onTop the service asks something in front of another app, in the middle of a show or a run.
     */
    fun asks(chat: Chat, onTop: Boolean): Asks? {
        val memory = chat.memory
        val e = memory.errand
        if (onTop && e != null) return Asks(chatOf(e), if (e is Errand.Run || e is Errand.Change && !e.showing) Asks.Why.RUN else Asks.Why.SHOW)
        memory.due.firstOrNull { it.asks }?.let { return Asks(it.taskId, Asks.Why.TIME) }
        // Only the last word of a chat still waits for somebody.
        return chat.messages.groupBy { it.chat }.values.mapNotNull { all -> all.bottom()?.takeIf { it.text in questions } }.maxByOrNull { it.id }
            ?.let { Asks(it.chat, Asks.Why.QUESTION, it.id) }
    }

    private fun chatOf(e: Errand): String = when (e) {
        is Errand.New -> e.from
        is Errand.Change -> e.taskId
        is Errand.Run -> e.wish.taskId
    }

    /**
     * Puts the messages of a time when there was only one chat into the chats they belong to. What was said at one moment
     * belongs together. What is about no task, about several ones or about one that is gone goes to the general chat.
     */
    fun sorted(messages: List<Message>, tasks: List<Task>): List<Message> {
        val byId = tasks.map { it.id }.toSet()
        val byName = tasks.associate { it.name to it.id }
        fun about(m: Message): Set<String> {
            val ids = m.choices.mapNotNull { it.act.task } + when (val b = m.body) {
                is Body.Steps -> listOf(b.taskId)
                is Body.Stripes -> b.tasks.map { it.id }
                is Body.Said -> b.words.args.filterIsInstance<Arg.Name>().mapNotNull { byName[it.text] }
                is Body.Wrote, is Body.Strokes, is Body.WeekDays -> emptyList()
            }
            return ids.toSet()
        }
        return messages.groupBy { it.at }.values.flatMap { together ->
            val all = together.flatMap(::about).toSet()
            together.map { m ->
                val id = all.singleOrNull() ?: about(m).singleOrNull()
                m.copy(chat = id?.takeIf { it in byId } ?: GENERAL)
            }
        }.sortedBy { it.id }
    }
}

/** Chats that are there although nothing has to stand in them. */
internal val Memory.empty: Set<String> get() = names.keys + open + listOfNotNull((errand as? Errand.New)?.from)

/**
 * Here a name is the one of an app, a button or a person. A task can be called the same, and nothing of others goes when it is
 * deleted. Whatever isn't in this list counts as the name of a task, because a name that stays readable would be worse.
 */
internal val ofOthers: Set<Text> = setOf(
    Text.NOT_INSTALLED, Text.NOT_OPENED, Text.ASK_TEXT, Text.WRITE_OR_CANCEL, Text.Q_TEXT, Text.Q_DELETE, Text.Q_COSTS, Text.Q_COSTS_MANY,
    Text.Q_COSTS_AND_PLACES, Text.MONEY,
    Text.STOPPED_AT, Text.STOPPED_WRONG_CHAT, Text.UNLEARNED, Text.THAT_WAS_WRONG, Text.SKIPPED, Text.ADDED_PERSON, Text.ALREADY_IN, Text.REMOVE_PERSON_Q,
    Text.REMOVE_NAME,
)

/** Somebody can have read it. */
internal fun Memory.hasSeen(m: Message): Boolean = m.id <= maxOf(seen, read[m.chat] ?: 0)

// ---- Events ---------------------------------------------------------------------------------------------------------

internal fun Talk.openedChat(chat: String) {
    if (!isThere(chat)) return
    go(if (chat == GENERAL) unread() ?: chat else chat)
    openChat()
}

/** An empty one that is there already is as good as a new one. */
internal fun Talk.newChat() {
    val empty = memory.empty.firstOrNull { c -> c != GENERAL && task(c) == null && all(c).isEmpty() }
    go(empty ?: newTaskId())
    openChat()
}

/** From the list, where the user sees the new name himself. */
internal fun Talk.renamedChat(chat: String, typed: String) {
    if (chat == GENERAL || !isThere(chat)) return
    val t = task(chat)
    val name = Naming.tidy(typed)
    if (t == null) {
        memory = memory.copy(names = if (name.isEmpty()) memory.names - chat else memory.names + (chat to name))
        return
    }
    val new = if (name.isEmpty() || Naming.isTaken(name, namesBut(t.id))) null else Edits.rename(t, name)
    if (new != null) return keep(new)
    // Now the app has to ask something, and that is said in its chat.
    go(chat)
    if (name.isEmpty()) askName(t.id) else rename(t.id, name)
}

/** Nobody is asked, because it can be brought back. */
internal fun Talk.deletedChat(chat: String) {
    if (chat == GENERAL || !isThere(chat)) return
    if (isAtWork(chat)) {
        go(chat)
        say(Text.BUSY)
        return
    }
    takeAway(chat)
}

/** Something is shown or done right now that belongs to this chat. */
internal fun Talk.isAtWork(chat: String): Boolean = isWorking && when (val e = memory.errand) {
    is Errand.New -> e.taskId == chat
    is Errand.Change -> e.taskId == chat
    is Errand.Run -> e.wish.taskId == chat
    null -> false
}

/** The chat, its task and everything about it. It can come back until [reallyGone]. */
internal fun Talk.takeAway(chat: String) {
    reallyGone()
    val before = memory
    val old = messages.toList()
    val t = task(chat)
    val plan = plan(chat)
    val place = tasks.indexOfFirst { it.id == chat }
    forget(chat)
    val mine = old.filter { it.chat == chat }
    val now = messages.associateBy { it.id }
    val closed = old.filter { m -> now[m.id].let { it != null && it != m } }
    memory = memory.copy(deleted = Deleted(chat, t?.name, before.called[chat].orEmpty()))
    back = Back(chat, t, plan, place, mine, closed, before)
}

/** Everything is as it was. What was said and done in the meantime stays, too. */
internal fun Talk.tookBack(b: Back, typed: Boolean) {
    if (memory.deleted?.chat != b.chat || task(b.chat) != null) return
    bring(b)
    val m = memory
    val old = b.memory
    fun <T> T?.unless(isTaken: Boolean): T? = takeUnless { isTaken }
    memory = m.copy(
        waiting = m.waiting ?: old.waiting?.takeIf { it.taskId == b.chat },
        question = if (m.waiting == null && old.waiting?.taskId == b.chat) old.question else m.question,
        setup = m.setup ?: old.setup?.takeIf { it.taskId == b.chat },
        ended = m.ended ?: old.ended?.takeIf { it.taskId == b.chat },
        unfinished = m.unfinished + old.unfinished.filter { it.wish.taskId == b.chat },
        due = m.due + old.due.filter { it.taskId == b.chat },
        queue = m.queue + old.queue.filter { it == b.chat },
        topic = m.topic ?: old.topic?.takeIf { it == b.chat },
        warned = m.warned + old.warned.filter { it == b.chat },
        names = m.names + old.names.filterKeys { it == b.chat },
        called = m.called + old.called.filterKeys { it == b.chat },
        read = m.read + old.read.filterKeys { it == b.chat },
        deleted = null,
    )
    // "... is gone" isn't true any more.
    unsayDeleted(b)
    if (old.open == b.chat || typed) go(b.chat)
    if (typed) b.name?.let { say(Text.BROUGHT_BACK, Arg.Name(it)) } ?: say(Text.OK)
}

/**
 * Nobody can bring it back any more, so its name goes away in the other chats, too. That it was deleted is still said, but
 * not what it was called.
 */
internal fun Talk.reallyGone() {
    val d = memory.deleted ?: return
    // What was written down about its last run says who got something.
    memory = memory.copy(deleted = null, noted = memory.noted?.takeIf { it.far.taskId != d.chat }, owesIn = memory.owesIn.takeIf { it != d.chat } ?: GENERAL)
    unname(d)
    if (memory.waiting != null && message(memory.question) == null) stopWaiting()
}
