package com.zqh7y.showonce.chat

import com.zqh7y.showonce.chat.parse.Token
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.Tokens

/**
 * Decides what the chat says and does. A pure function: the same event in the same situation always
 * gets the same answer. It doesn't look at a clock, ask the phone or store anything, all of that is done by the app.
 */
object Conversation {
    fun on(event: Event, chat: Chat, world: World): Reply = Talk(chat, world).run {
        hear(event)
        finish(event)
        reply()
    }

    /**
     * What becomes of a typed line. Typing the word on a choice is as good as pressing it, and only the app knows how its
     * words look in the language of this phone. Ask only when the line's turn has come, with the newest chat: until then the
     * question may be another one.
     *
     * @param say how a text is written on the choices.
     * @return what [on] has to be told: [Event.Chose] for a word of the question at the bottom, else [Event.Typed].
     */
    fun typed(line: String, chat: Chat, say: (Words) -> String): Event {
        val words = Token.read(line).map { it.word }
        val question = Chats.messages(chat, chat.memory.open).bottom()
        val i = question?.choices?.indexOfFirst { c -> words.isNotEmpty() && Token.read(say(c.word)).map { it.word } == words } ?: -1
        return if (question == null || i < 0) Event.Typed(line) else Event.Chose(question.id, i)
    }
}

private fun Talk.hear(e: Event) {
    // After a new start of the phone its own time stands still until somebody writes down when that was, and nobody would get a token back.
    if (tokens.anchor.let { it != null && it.boot != world.moment.boot }) tokens = Tokens.anchored(tokens, world.moment)
    // That was said by a clock that was ahead.
    if (isAhead(memory.onSince)) memory = memory.copy(onSince = now)
    forgetTexts { u -> u.ends.none(::isToday) }
    isNews = e is Event.RunEnded || e is Event.ShowEnded
    val before = memory
    if (e.isByHand && !e.onlyReads) acceptTerms()
    // Before anything new begins, it has to be clear what became of the last run or show. These two tell it themselves.
    if (!isNews) findBroken(isNew = e == Event.SwitchedOn, isOpened = e == Event.Opened)
    if (spoke) brokeIn = here
    go(e.chat(this))
    when (e) {
        Event.Opened -> opened()

        is Event.Typed -> {
            typed(e.text)
            // "Terms": he only wants to read them.
            if (opens(Page.TERMS) || opens(Page.PRIVACY)) memory = memory.copy(terms = before.terms, termsAt = before.termsAt, told = memory.told + before.told)
        }

        is Event.Chose -> message(e.message)?.let { press(it, e.choice) }

        is Event.PressedTask -> pressedTask(e.taskId)

        is Event.PressedLine -> pressedLine(e)

        is Event.PressedDay -> pressedDay(e)

        is Event.Did -> did(e.act)

        is Event.OpenedChat -> openedChat(e.chat)

        Event.NewChat -> newChat()

        is Event.RenamedChat -> renamedChat(e.chat, e.name)

        is Event.DeletedChat -> deletedChat(e.chat)

        is Event.TookBack -> tookBack(e.back, e.typed)

        Event.DeletedForGood -> reallyGone()

        Event.Practised -> practised()

        is Event.Decided -> decided(e.agreed)

        Event.SwitchedOn -> switchedOn()

        Event.SwitchedOff -> switchedOff()

        Event.TurnedOff -> if (world.on) pauseAll()

        is Event.ShowEnded -> shown(e.shown)

        is Event.RunEnded -> ran(e.request, e.result)

        is Event.TimeCame -> timeCame(e)

        is Event.TimeAnswered -> timeAnswered(e)

        is Event.Bought -> bought(e)

        Event.PaymentPending -> say(Text.PENDING)

        Event.StoreOff -> say(Text.STORE_OFF)

        Event.NothingBought -> say(Text.NOTHING_BOUGHT)

        Event.PlanEnded -> planEnded()

        is Event.Loaded -> loaded(e)

        is Event.FileFailed -> fileFailed(e.why)

        is Event.FileSaved -> fileSaved(e.leftOut)

        Event.NotSaved -> notSaved()

        is Event.Lost -> somethingIsGone(e)
    }
}

/** Where the answer begins. As soon as it is about a task, it goes on in the chat of that one. */
private fun Event.chat(talk: Talk): String = when (this) {
    is Event.Chose -> talk.message(message)?.chat

    is Event.PressedLine -> talk.message(message)?.chat

    is Event.PressedDay -> talk.message(message)?.chat

    is Event.Typed, is Event.PressedTask, is Event.Did, is Event.OpenedChat, Event.NewChat, is Event.RenamedChat, is Event.DeletedChat, is Event.TookBack,
    Event.DeletedForGood, Event.NotSaved,
    -> null

    Event.Opened, Event.Practised, is Event.Decided, Event.SwitchedOn, Event.SwitchedOff, Event.TurnedOff, is Event.ShowEnded, is Event.RunEnded,
    is Event.TimeCame, is Event.TimeAnswered, is Event.Bought, Event.PaymentPending, Event.StoreOff, Event.NothingBought, Event.PlanEnded, is Event.Loaded,
    is Event.FileFailed, is Event.FileSaved, is Event.Lost,
    -> GENERAL
} ?: talk.memory.open

/** The user did it in the app, so everything that is written there can be read. */
private val Event.isByHand: Boolean get() = when (this) {
    is Event.Typed, is Event.Chose, is Event.PressedTask, is Event.PressedLine, is Event.PressedDay, is Event.Did, Event.Practised, is Event.Decided,
    is Event.OpenedChat, Event.NewChat, is Event.RenamedChat, is Event.DeletedChat, is Event.TookBack,
    -> true

    Event.DeletedForGood, Event.Opened, Event.SwitchedOn, Event.SwitchedOff, Event.TurnedOff, is Event.ShowEnded, is Event.RunEnded,
    is Event.TimeCame, is Event.TimeAnswered, is Event.Bought,
    Event.PaymentPending, Event.StoreOff, Event.NothingBought, Event.PlanEnded, is Event.Loaded, is Event.FileFailed, is Event.FileSaved, Event.NotSaved,
    is Event.Lost,
    -> false
}

private val Event.onlyReads: Boolean get() = this is Event.OpenedChat || ((this as? Event.Did)?.act as? Act.Open)?.page in setOf(Page.TERMS, Page.PRIVACY)

/** What comes of every event in the end. */
private fun Talk.finish(e: Event) {
    if (e.isByHand || spoke && (e == Event.Opened || e.isFromPage)) memory = memory.copy(open = brokeIn.takeIf { e == Event.Opened } ?: here)
    if (e == Event.Opened) saysOff()
    memory = memory.copy(read = memory.read.filterKeys(::isThere))
    if (e.isByHand || e == Event.Opened) memory = memory.copy(lastUsed = now, read = memory.read + (memory.open to memory.lastMessage), owes = false)
    // On a page the user wouldn't see the answer.
    if (spoke && e.isFromPage) openChat()
    if (!mustBeSeen && !memory.owes) return
    if (mustBeSeen) memory = memory.copy(owesIn = seenIn)
    // First what still has to be done, then the talking about it.
    memory = memory.copy(owes = acts)
    if (acts) return
    if (isThere(memory.owesIn)) memory = memory.copy(open = memory.owesIn)
    openChat()
    effect(Effect.ComeBack)
    // Whoever is called here comes to see this, and not for something new.
    memory = memory.copy(lastUsed = now)
}

/** One of our pages may lie on top of the chat. The page with the three dots says what there is to say itself. */
private val Event.isFromPage: Boolean get() = when (this) {
    is Event.PressedTask, is Event.Did, is Event.Bought, Event.PaymentPending, Event.StoreOff, Event.NothingBought, is Event.Loaded, is Event.FileFailed,
    is Event.FileSaved, Event.NotSaved, Event.TurnedOff, is Event.RenamedChat, is Event.DeletedChat,
    -> true

    is Event.OpenedChat, Event.NewChat, is Event.TookBack, Event.DeletedForGood,
    Event.Opened, is Event.Typed, is Event.Chose, is Event.PressedLine, is Event.PressedDay, Event.Practised, is Event.Decided, Event.SwitchedOn,
    Event.SwitchedOff, is Event.ShowEnded, is Event.RunEnded, is Event.TimeCame, is Event.TimeAnswered, Event.PlanEnded, is Event.Lost,
    -> false
}

// ---- Choices --------------------------------------------------------------------------------------------------------

/**
 * A choice under a message was pressed, or its word was typed. It can be taken once, and then it stays marked. What only
 * opens something can be pressed again and again.
 */
internal fun Talk.press(m: Message, i: Int, typed: Boolean = false) {
    val c = m.choices.getOrNull(i) ?: return
    if (m.chosen != null) return
    if (m.closed) return if (typed) Unit else outdated()
    val isNewest = question()?.id == m.id
    val waiting = memory.waiting.takeIf { memory.question == m.id }
    if (!c.act.onlyOpens) {
        change(m.id) { it.copy(chosen = i) }
        // Whatever was asked before is over. This message itself stays as it is now.
        stopWaiting()
    }
    if (c.act == Act.Open(Page.PRACTICE)) memory = memory.copy(practice = m.id)
    if (c.act == Act.Nothing) return declined(waiting, typed)
    if (c.act is Act.WriteIt && waiting != null) return writeIt(waiting)
    act(c.act, isAnswer = isNewest)
}

private val Act.onlyOpens: Boolean get() = when (this) {
    is Act.Open, Act.OpenAppInfo, Act.OpenSubscriptions, Act.Restore, is Act.Buy -> true
    else -> false
}

/** "Cancel", "No", "Later" */
private fun Talk.declined(w: Waiting?, typed: Boolean) {
    if (typed) say(Text.OK)
    // The time of the others has come, too.
    if (w is Waiting.RunTexts) next()
}

/** Needs a yes to the question that stands in the chat, and to nothing else. */
private val Act.isYes: Boolean get() = this is Act.Delete || this is Act.Remove || this is Act.RemovePerson || this == Act.ClearChat || this == Act.PauseAll

/** On a page. If the chat offers the same thing right now, it was taken there. */
private fun Talk.did(a: Act) {
    if (!a.onlyOpens) task(a.task)?.let(::go)
    val m = question()
    // Where several words do the same, the last one says just that: "Show something new". Those before it are ideas.
    val i = m?.choices?.indexOfLast { it.act == a } ?: -1
    if (m != null && i >= 0 && !a.onlyOpens && !a.isYes) return press(m, i)
    if (a is Act.Settle) return settle(a, inChat = false)
    if (a is Act.RemoveTime) return noTime(a.taskId, inChat = false)
    if (a is Act.Open) return openQuietly(a)
    act(a)
}

/** The page itself is the answer. */
private fun Talk.openQuietly(a: Act.Open) {
    when {
        a.page == Page.PLANS && world.offers == null -> tokensLeft()
        a.page == Page.TASK && task(a.taskId) == null -> gone()
        else -> open(a.page, a.taskId)
    }
}

private fun Talk.pressedTask(taskId: String) {
    if (task(taskId) == null) return gone()
    stopWaiting()
    want(RunWish(taskId))
}

/** @param isAnswer to the question that was asked last. Without that nothing is deleted, cleared or switched off. */
internal fun Talk.act(a: Act, isAnswer: Boolean = false) {
    if (!a.onlyOpens) task(a.task)?.let(::go)
    when (a) {
        Act.Nothing -> Unit

        is Act.Open -> openQuietly(a)

        Act.GoReal -> goReal()

        Act.TurnOn -> turnOn()

        Act.WontTurnOn -> whyOff()

        Act.OpenAppInfo -> effect(Effect.OpenAppInfo)

        Act.PauseAll -> if (isAnswer) pauseAll() else askPauseAll()

        Act.ClearChat -> if (isAnswer) clearChat() else askClear()

        Act.Help -> help()

        Act.Show -> startShow()

        is Act.ShowAgain -> showAgain(a)

        is Act.AddAfter -> addAfter(a)

        is Act.Settle -> settle(a, inChat = true)

        is Act.KeepSoFar -> keepSoFar(a.taskId)

        is Act.KeepName -> keepName(a.taskId)

        is Act.AskName -> askName(a.taskId)

        is Act.Rename -> rename(a.taskId, a.name)

        is Act.Run -> want(RunWish(a.taskId))

        is Act.GoOn -> goOn(a.taskId)

        is Act.StartOver -> startOver(a.taskId)

        is Act.Worked -> worked(a.taskId, a.yes)

        is Act.AskStep -> askStep(a.taskId)

        is Act.Unlearn -> unlearn(a)

        is Act.Steps -> stepsOf(a.taskId)

        is Act.AskRemove -> askRemove(a)

        is Act.Remove -> if (isAnswer) remove(a) else askRemove(Act.AskRemove(a.taskId, a.stepId))

        is Act.AskRemovePerson -> askRemovePerson(a)

        is Act.RemovePerson -> if (isAnswer) removePerson(a) else askRemovePerson(Act.AskRemovePerson(a.taskId, a.groupId, a.name))

        is Act.AskText -> askText(a)

        is Act.AskDelete -> askDelete(a.taskId)

        is Act.Delete -> if (isAnswer) delete(a.taskId) else askDelete(a.taskId)

        is Act.AskWhen -> setTime(a.taskId, TimeWish())

        is Act.SetTime -> setTime(a.taskId, a.wish)

        is Act.RemoveTime -> noTime(a.taskId, inChat = true)

        is Act.AskNoTime -> askNoTime(a.taskId)

        is Act.Cant -> cant(a)

        is Act.WriteIt -> outdated()

        is Act.Buy -> if (world.offers != null) effect(Effect.Buy(a.tier))

        Act.Restore -> if (world.offers != null) effect(Effect.Restore)

        // Whoever has Plus can always get rid of it.
        Act.OpenSubscriptions -> if (world.offers != null || world.tier != Tier.FREE) effect(Effect.OpenSubscriptions)
    }
}

internal fun Talk.askClear() = say(Text.CLEAR_Q, choices = listOf(choice(Text.CLEAR, Act.ClearChat), choice(Text.CANCEL, Act.Nothing)))

/** Only the one that is open. */
private fun Talk.clearChat() {
    val t = task(here)
    clear(here)
    forgetTexts { t == null || it.wish.taskId == t.id }
    val setup = memory.setup?.takeIf { s -> messages.any { m -> m.asks && m.choices.any { it.act.task == s.taskId } } }
    memory = memory.copy(setup = setup, topic = memory.topic?.takeIf { t != null && it != t.id })
    say(Text.CLEARED)
    if (t == null) home()
}

/**
 * What somebody has typed for one run is his own business. It is only kept as long as that run can go on, and not longer
 * than the chat. Who got something stays, or somebody would get it twice.
 */
private fun Talk.forgetTexts(which: (Unfinished) -> Boolean) {
    val less = memory.unfinished.map { u -> if (u.wish.texts.isEmpty() || !which(u)) u else u.copy(wish = u.wish.copy(texts = emptyMap())) }
    if (less != memory.unfinished) memory = memory.copy(unfinished = less)
    // The question went away with the old messages.
    if (memory.waiting != null && message(memory.question) == null) stopWaiting()
}

// ---- Files ----------------------------------------------------------------------------------------------

/** Tasks from a file get new numbers, so they never replace one that is there. */
private fun Talk.loaded(e: Event.Loaded) {
    val some = e.tasks.filter { it.counted.isNotEmpty() && it.flat.size <= Task.MAX_STEPS }.map { t ->
        val id = newTaskId()
        val name = Naming.unique(Naming.tidy(t.name).ifEmpty { Naming.suggest(t, namesBut(id)) }, namesBut(id))
        e.plans.firstOrNull { it.taskId == t.id }?.let { setTime(TimePlan(id, it.repeat, it.minute, it.days, it.date, on = false)) }
        t.copy(id = id, name = name, state = TaskState.UNTESTED, created = now, changed = now, careful = true).also(::keep)
    }
    if (some.isEmpty()) return fileFailed(FileProblem.BROKEN)
    say(Text.LOADED, Arg.Count(some.size))
    manyStripes(some)
    if (some.any { plan(it.id) != null }) say(Text.TIMES_OFF)
}

private fun Talk.fileSaved(leftOut: Int) {
    say(Text.FILE_SAVED)
    if (leftOut > 0) say(Text.LEFT_OUT, Arg.Count(leftOut))
}

/** The app tries again with every answer, so it isn't said every time. Until then nothing changes, not even in here. */
private fun Talk.notSaved() {
    if (now - memory.notSavedAt in 0 until HOUR) return
    memory = memory.copy(notSavedAt = now)
    say(Text.NOT_SAVED)
}

/** Nothing is hidden, and nothing is made bigger than it is. */
private fun Talk.somethingIsGone(e: Event.Lost) {
    if (e.all) return say(Text.LOST_ALL, choices = listOf(choice(Text.LOAD_WORD, Act.Open(Page.LOAD))))
    if (e.tasks > 0) say(Text.LOST_TASKS, Arg.Count(e.tasks))
    if (e.times) say(Text.LOST_TIMES)
    // The yes to the disclosure was one of them, and without it nothing is done.
    if (e.settings) say(Text.LOST_SETTINGS, choices = listOfNotNull(choice(Text.TURN_ON, Act.TurnOn).takeIf { !canAct }))
}

private fun Talk.fileFailed(why: FileProblem) {
    val again = listOf(choice(Text.LOAD_WORD, Act.Open(Page.LOAD)))
    when (why) {
        FileProblem.PASSWORD -> say(Text.FILE_PASSWORD, choices = again)
        FileProblem.BROKEN -> say(Text.FILE_BROKEN, choices = again)
        FileProblem.NEWER -> say(Text.FILE_NEWER)
    }
}

private const val HOUR = 60 * 60 * 1000L
