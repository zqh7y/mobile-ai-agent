package com.zqh7y.showonce.chat

import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.Timetable
import com.zqh7y.showonce.tokens.TokenState
import java.time.LocalDate
import kotlin.math.abs

/**
 * One event and everything that comes out of it. It lives only as long as [Conversation.on] takes. Whatever is changed
 * here counts at once for the rest of the answer, and [reply] tells the app about it.
 */
internal class Talk(chat: Chat, val world: World) {
    val now: Long = world.now.toInstant().toEpochMilli()
    val today: LocalDate = world.now.toLocalDate()
    var memory: Memory = chat.memory
    var settings: Settings = world.settings
    var tokens: TokenState = world.tokens

    // The app keeps them by their time, but the clock may have been wrong for a while. What was said later isn't older.
    private val all = ArrayList(chat.messages.sortedBy { it.id }.dropWhile { now - it.at >= KEPT_MILLIS })
    private val lastAtFirst: Map<String, Message> = all.associateBy { it.chat }
    private val taskList = ArrayList(world.tasks)
    private val planList = ArrayList(world.plans.map { it.copy(on = Timetable.isOn(it, world.now, world.moment)) })
    private val newRuns = ArrayList<RunRecord>()
    private val forgotten = LinkedHashSet<String>()
    private val brought = LinkedHashSet<String>()
    private var returned: Back? = null

    /** With this the last thing that was deleted can come back. */
    var back: Back? = null

    /** The chat in which is talked now. */
    var here: String = memory.open
        private set

    /** What was typed just now. */
    var wrote = 0L
    private val effects = ArrayList<Effect>()

    /** What was typed just now, if it was typed. */
    var line = ""

    /** The app said something, new or not. */
    var spoke = false
        private set

    /** Something broke off, and that is said in this chat. */
    var brokeIn: String? = null

    /** Something was done in between, so the same words as before are news. */
    var isNews = false

    /** The user has to see it, even if another app is in front. */
    var mustBeSeen = false
        set(yes) {
            field = yes
            if (yes) seenIn = here
        }

    /** Where that stands. */
    var seenIn = GENERAL
        private set

    /** The app is switched on, and the user agreed to it. Nothing is watched or done without both. */
    val canAct: Boolean get() = world.on && settings.agreedAt > 0

    /** Nobody was here for a while, so the chat starts fresh. */
    val isNewVisit: Boolean = chat.messages.isEmpty() || abs(now - chat.memory.lastUsed) >= PAUSE_MILLIS

    // ---- In which chat ----------------------------------------------------------------------------------------------

    /** From now on it is talked in this one. What was just typed goes along, so that it stands above its answer. */
    fun go(chat: String) {
        if (chat == here) return
        if (all.lastOrNull { it.chat == here }?.id == wrote) change(wrote) { it.copy(chat = chat) }
        here = chat
    }

    fun go(t: Task) = go(t.id)

    /** For everything that isn't about the task of this chat. A chat without a task may talk about anything. */
    fun goToGeneral() {
        if (task(here) != null) go(GENERAL)
    }

    fun all(chat: String): List<Message> = all.filter { it.chat == chat }

    fun isThere(chat: String): Boolean =
        chat == GENERAL || task(chat) != null || chat in memory.empty || all.any { it.chat == chat }

    fun isSeen(m: Message): Boolean = memory.hasSeen(m)

    // ---- What is said -----------------------------------------------------------------------------------------------

    val messages: List<Message> get() = all

    fun say(text: Text, vararg args: Arg, choices: List<Choice> = emptyList(), small: Boolean = false) = say(Words(text, *args), choices, small)

    fun say(words: Words, choices: List<Choice> = emptyList(), small: Boolean = false) {
        // As long as nothing is sold, nobody hears a word about it.
        if (world.offers != null || !words.text.aboutPlans) add(Who.APP, Body.Said(words, small), choices)
    }

    fun add(who: Who, body: Body, choices: List<Choice> = emptyList()) {
        val some = choices.filter { world.offers != null || !it.word.text.aboutPlans }
        if (who == Who.APP) {
            spoke = true
            if (!isNews && standsThere(body, some)) return
        }
        memory = memory.copy(lastMessage = memory.lastMessage + 1)
        all += Message(memory.lastMessage, now, who, body, some, chat = here)
    }

    /** It is the last thing that was said, and nothing happened since. Whatever was closed just now is open again then. */
    private fun standsThere(body: Body, choices: List<Choice>): Boolean {
        val last =
            all.lastOrNull { it.chat == here }?.takeIf { it.who == Who.APP && it.chosen == null && it.body == body && it.choices == choices }
                ?: return false
        if (last.closed && lastAtFirst[here]?.let { it.id == last.id && it.closed } == true) return false
        change(last.id) { it.copy(closed = false) }
        return true
    }

    /** True only the first time. */
    fun once(t: Text): Boolean = (t !in memory.told).also { memory = memory.copy(told = memory.told + t) }

    /** The question at the bottom of this chat. A typed "yes" is meant for this one, and only this one can delete something. */
    fun question(): Message? = all.lastOrNull { it.asks && it.chat == here }

    fun message(id: Long): Message? = all.firstOrNull { it.id == id }

    fun change(id: Long, to: (Message) -> Message) {
        val i = all.indexOfFirst { it.id == id }
        if (i >= 0) all[i] = to(all[i])
    }

    /** They stay readable, but nobody can press them any more. */
    fun close(which: (Message) -> Boolean) {
        for (i in all.indices) if (all[i].asks && which(all[i])) all[i] = all[i].copy(closed = true)
    }

    fun clear(chat: String) {
        all.removeAll { it.chat == chat }
    }

    /** Something newer says it better, and nobody has read this yet. */
    fun unsay(which: (Message) -> Boolean) {
        all.removeAll { !isSeen(it) && it.isOpen && which(it) }
    }

    /** Says it, and takes whatever is typed next as the answer. */
    fun waitFor(w: Waiting, words: Words, choices: List<Choice> = listOf(choice(Text.CANCEL, Act.Nothing))) {
        stopWaiting()
        say(words, choices)
        waitingAt(w)
    }

    /** The last message is the one that asks. */
    fun waitingAt(w: Waiting) {
        memory = memory.copy(waiting = w, question = memory.lastMessage)
    }

    fun stopWaiting() {
        val asked = memory.question
        close { it.id == asked }
        memory = memory.copy(waiting = null, question = 0)
    }

    // ---- What is known ----------------------------------------------------------------------------------------------

    val tasks: List<Task> get() = taskList
    val plans: List<TimePlan> get() = planList

    /** The newest first, without those of a clock that was wrong. */
    val runs: List<RunRecord> get() = newRuns + world.runs.filterNot { isAhead(it.start) }

    fun task(id: String?): Task? = taskList.firstOrNull { it.id == id }

    fun plan(id: String): TimePlan? = planList.firstOrNull { it.taskId == id }

    /** Names of all other tasks. */
    fun namesBut(id: String): List<String> = taskList.filter { it.id != id }.map { it.name }

    /** The one of this chat. What happened in another chat can't be seen here, so then the user is asked which one he means. */
    fun unsaid(): Task? = task(here) ?: tasks.singleOrNull()

    fun keep(t: Task) {
        val i = taskList.indexOfFirst { it.id == t.id }
        if (i >= 0 && taskList[i].name != t.name) memory = memory.copy(called = memory.called + (t.id to memory.called[t.id].orEmpty() + taskList[i].name))
        if (i < 0) taskList += t else taskList[i] = t
    }

    /** So far that it can only be from a clock that was wrong. */
    fun isAhead(at: Long): Boolean = Timetable.isAhead(at, now)

    /**
     * The same, or is the clock wrong that the phone has now? With an empty battery it may not know which day it is until it
     * has found the net. That is only so in the first hours after a new start.
     * @param boot the start of the phone at which it was.
     */
    fun wasWrong(at: Long, boot: Int?): Boolean = isAhead(at) && (boot == null || world.moment.boot != boot + 1 || world.moment.sinceBoot > A_DAY)

    fun setTime(p: TimePlan) {
        planList.removeAll { it.taskId == p.taskId }
        planList += p
    }

    fun removeTime(id: String) {
        planList.removeAll { it.taskId == id }
    }

    /** The task, its chat and everything the other chats had to do with it. */
    fun forget(id: String) {
        forgotten += id
        clear(id)
        // What was typed in there is gone with it.
        if (here == id) here = GENERAL
        taskList.removeAll { it.id == id }
        removeTime(id)
        if (memory.waiting?.taskId == id) stopWaiting()
        close { m -> m.choices.mapNotNull { it.act.task }.let { ids -> ids.isNotEmpty() && ids.all { it == id } } || (m.body as? Body.Steps)?.taskId == id }
        memory = memory.copy(
            setup = memory.setup?.takeIf { it.taskId != id },
            unfinished = memory.unfinished.filter { it.wish.taskId != id },
            due = memory.due.filter { it.taskId != id },
            queue = memory.queue - id,
            topic = memory.topic?.takeIf { it != id },
            warned = memory.warned - id,
            ended = memory.ended?.takeIf { it.taskId != id },
            open = if (memory.open == id) GENERAL else memory.open,
            names = memory.names - id,
            called = memory.called - id,
            read = memory.read - id,
            errand = memory.errand.let { if (it is Errand.New && it.from == id) it.copy(from = GENERAL) else it },
        )
    }

    fun bring(b: Back) {
        brought += b.chat
        returned = b
        if (b.task != null) taskList.add(b.place.coerceIn(0, taskList.size), b.task)
        if (b.plan != null) planList += b.plan
        all += b.messages.filter { now - it.at < KEPT_MILLIS }
        all.sortBy { it.id }
        // Unless something else has become of them.
        for (m in b.closed) change(m.id) { if (it == m.copy(closed = true)) m else it }
    }

    fun unsayDeleted(b: Back) {
        val name = b.task?.name ?: return
        all.removeAll { it.id > b.memory.lastMessage && it.text == Text.DELETED && (it.body as Body.Said).words.args == listOf(Arg.Name(name)) }
    }

    /** Nothing in here says any more what it was called. */
    fun unname(d: Deleted) {
        fun names(w: Words) = w.text !in ofOthers && w.args.any { it is Arg.Name && (it.text == d.name || it.text in d.before) }
        fun isAbout(m: Message): Boolean = (m.body as? Body.Steps)?.taskId == d.chat || (m.body as? Body.Said)?.let { names(it.words) } == true ||
            m.choices.any { it.act.task == d.chat || names(it.word) }
        for (i in all.indices) {
            val b = all[i].body
            if (b is Body.Stripes) all[i] = all[i].copy(body = Body.Stripes(b.tasks.filter { it.id != d.chat }))
            if (all[i].text == Text.DELETED && names((b as Body.Said).words)) all[i] = all[i].copy(body = Body.Said(Words(Text.DELETED_NAMELESS)))
        }
        all.removeAll { isAbout(it) || (it.body as? Body.Stripes)?.tasks?.isEmpty() == true }
    }

    fun remember(r: RunRecord) {
        newRuns.add(0, r)
    }

    /** Ids that stand somewhere in a chat. */
    fun mentioned(): Set<String> = all.flatMapTo(HashSet()) { m -> m.choices.mapNotNull { it.act.task } + listOfNotNull((m.body as? Body.Steps)?.taskId) }

    /** Counted, and never used twice: an old choice in the chat must not mean another task one day. */
    fun newTaskId(): String {
        val chats = all.map { it.chat } + memory.empty + listOfNotNull(memory.deleted?.chat)
        val used = taskList.map { it.id } + planList.map { it.taskId } + world.runs.map { it.taskId } + mentioned() + chats
        val n = maxOf(memory.lastTask, used.maxOfOrNull { it.drop(1).toIntOrNull() ?: 0 } ?: 0) + 1
        memory = memory.copy(lastTask = n)
        return "t$n"
    }

    /** The task that is talked about. That happens in its own chat. */
    fun talkAbout(t: Task) = go(t)

    /** Remembers what the show or the run that begins now is for. */
    fun begin(e: Errand) {
        memory = memory.copy(errand = e, begun = Began(world.moment))
    }

    /** Something is shown or done right now. What never said how it ended doesn't count for ever. */
    val isWorking: Boolean get() = memory.errand != null && !isGone && world.moment.sinceBoot - (memory.begun?.sinceBoot ?: 0) < LONGEST_ERRAND

    /** The phone or the service was started again since it began, so nobody will ever say how it ended. */
    val isGone: Boolean get() = isBeforeStart(memory.begun)

    fun isBeforeStart(b: Began?): Boolean = b == null || b.boot != world.moment.boot || b.sinceBoot < (world.connected ?: 0)

    /** What the service has written down about a run, as long as it isn't known how that one ended. */
    fun note(): SoFar? = world.far?.takeIf { it != memory.noted?.far || isBeforeStart(memory.noted?.at) }

    /** Now it is known how it ended, so nobody needs this any more. */
    fun isDone(far: SoFar) {
        memory = memory.copy(noted = Noted(far, Began(world.moment)))
    }

    /** Says so when something else is still going on. @param again does it later. */
    fun isBusy(again: Act): Boolean {
        if (isWorking) say(Text.BUSY, choices = listOf(choice(Text.TRY_AGAIN, again)))
        return isWorking
    }

    // ---- What has to be done ----------------------------------------------------------------------------------------

    fun effect(e: Effect) {
        effects += e
    }

    fun open(page: Page, taskId: String? = null) {
        effects.removeAll { it is Effect.Open }
        effects += Effect.Open(page, taskId)
    }

    fun opens(page: Page): Boolean = effects.any { it is Effect.Open && it.page == page }

    /** If nothing else was opened: the answer stands there. */
    fun openChat() {
        if (effects.none { it is Effect.Open }) effects += Effect.Open(Page.CHAT)
    }

    /** Is something about to happen on top of other apps? */
    val acts: Boolean get() = effects.any { it is Effect.Run || it is Effect.Show || it is Effect.CountDown }

    fun reply(): Reply {
        val data = ArrayList<Effect>()
        val gone = world.tasks.map { it.id } - taskList.map { it.id }.toSet() + forgotten
        gone.distinct().mapTo(data) { Effect.Forget(it) }
        brought.mapTo(data) { Effect.Bring(it) }
        val known = world.tasks + listOfNotNull(returned?.task)
        taskList.filter { it !in known }.mapTo(data) { Effect.Keep(it) }
        // The time of a deleted task goes away together with it.
        world.plans.map { it.taskId }.filter { id -> id !in gone && planList.none { it.taskId == id } }.mapTo(data) { Effect.RemoveTime(it) }
        planList.filter { it !in world.plans && it != returned?.plan }.mapTo(data) { Effect.SetTime(it) }
        newRuns.asReversed().mapTo(data) { Effect.Remember(it) }
        if (tokens != world.tokens) data += Effect.SaveTokens(tokens)
        if (settings != world.settings) data += Effect.Change(settings)
        return Reply(Chat(all.toList(), memory), data + effects, back)
    }

    companion object {
        /** Older messages go away by themselves. */
        const val KEPT_MILLIS = 30 * 24 * 60 * 60 * 1000L

        /** After such a pause opening the app is a fresh start. */
        const val PAUSE_MILLIS = 30 * 60 * 1000L

        /** Something that never said how it ended doesn't block everything else for longer than this. */
        private const val LONGEST_ERRAND = 60 * 60 * 1000L
        private const val A_DAY = 24 * 60 * 60 * 1000L
    }
}

/** Can something under this message still be pressed? */
internal val Message.asks: Boolean get() = isOpen && who == Who.APP && (choices.isNotEmpty() || (body as? Body.Steps)?.pick == true)

/** The words of the app in this message. */
internal val Message.text: Text? get() = (body as? Body.Said)?.words?.text

/** The task a choice is about. */
internal val Act.task: String? get() = when (this) {
    is Act.Open -> taskId

    is Act.ShowAgain -> taskId

    is Act.AddAfter -> taskId

    is Act.Settle -> taskId

    is Act.KeepSoFar -> taskId

    is Act.KeepName -> taskId

    is Act.AskName -> taskId

    is Act.Rename -> taskId

    is Act.Run -> taskId

    is Act.GoOn -> taskId

    is Act.StartOver -> taskId

    is Act.Worked -> taskId

    is Act.AskStep -> taskId

    is Act.Unlearn -> taskId

    is Act.Steps -> taskId

    is Act.AskRemove -> taskId

    is Act.Remove -> taskId

    is Act.AskRemovePerson -> taskId

    is Act.RemovePerson -> taskId

    is Act.AskText -> taskId

    is Act.AskDelete -> taskId

    is Act.Delete -> taskId

    is Act.AskWhen -> taskId

    is Act.SetTime -> taskId

    is Act.RemoveTime -> taskId

    is Act.AskNoTime -> taskId

    is Act.Cant -> taskId

    is Act.WriteIt -> taskId

    Act.Nothing, Act.GoReal, Act.TurnOn, Act.WontTurnOn, Act.OpenAppInfo, Act.PauseAll, Act.ClearChat, Act.Help, Act.Show, is Act.Buy, Act.Restore,
    Act.OpenSubscriptions,
    -> null
}

internal val Waiting.taskId: String get() = when (this) {
    is Waiting.NewName -> taskId
    is Waiting.NewText -> taskId
    is Waiting.RunTexts -> wish.taskId
    is Waiting.Time -> taskId
}
