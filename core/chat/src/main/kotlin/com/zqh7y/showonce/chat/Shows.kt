package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.onlyOpensChats
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.YourTurnReason

// Showing a new task, and everything until it is tried for the first time.

internal fun Talk.startShow() {
    if (!canAct) return needsSwitch()
    if (isBusy(Act.Show)) return
    memory = memory.copy(setup = null)
    // A new chat is there for exactly this. But an id that something was said about already never means another task.
    val isNew = here != GENERAL && task(here) == null && here !in mentioned()
    begin(Errand.New(if (isNew) here else newTaskId(), world.salt, from = here))
    effect(Effect.Show(ShowRequest(world.salt)))
}

internal fun Talk.shown(s: Shown) {
    val e = memory.errand
    memory = memory.copy(errand = null)
    when {
        e is Errand.New -> newTask(e, s)

        e is Errand.Change && e.showing -> changedByShow(e, s)

        // Nobody knows any more what this was for, and without its salt the steps can't be found again.
        s.steps.isNotEmpty() -> say(Text.SHOW_BROKE, choices = listOf(choice(Text.SHOW_NEW, Act.Show)))
    }
    mustBeSeen = spoke
}

private fun Talk.newTask(e: Errand.New, s: Shown) {
    go(e.from.takeIf(::isThere) ?: GENERAL)
    if (s.steps.isEmpty()) return nothingShown(s.end, Act.Show)
    val (steps, groups) = Edits.grouped(s.steps)
    val whole = s.end == ShowEnd.DONE
    val t = Task(e.taskId, "", steps, groups, if (whole) TaskState.UNTESTED else TaskState.DRAFT, created = now, changed = now, salt = e.salt)
    got(t.copy(name = named(t)), s.end)
}

/** Whoever has given the chat a name wants the task to be called like that. */
private fun Talk.named(t: Task): String = memory.names[t.id]?.let { Naming.unique(it, namesBut(t.id)) } ?: Naming.suggest(t, namesBut(t.id))

/** Everything that was shown until now, and what is still open about it. */
internal fun Talk.got(shown: Task, end: ShowEnd) {
    // A task that does nothing is never kept without a word.
    val isSilent = end == ShowEnd.DONE && shown.state != TaskState.DRAFT && shown.onlyOpensChats
    val t = if (end == ShowEnd.SERVICE_GONE) {
        shown.withoutTheSwitch()
    } else if (isSilent) {
        shown.copy(state = TaskState.DRAFT)
    } else {
        shown
    }
    keep(t)
    talkAbout(t)
    say(Text.GOT_IT, Arg.Count(Notes.count(t)))
    steps(t)
    if (t.state != TaskState.DRAFT) return askAbout(t, t.steps.mapTo(HashSet()) { it.id }, isNew = true)
    why(end)
    isThatAll(t, end, isSilent)
}

/**
 * The show was cut off, or nobody understood the last press. Only the user knows what is missing.
 * @param end how the last show ended. When that one was fine and brought nothing new, it is still open what was asked before.
 */
internal fun Talk.isThatAll(t: Task, end: ShowEnd, isSilent: Boolean = false) {
    val reasons = setOf(Text.CUT_OFF, Text.END_LOST, Text.NO_SENDING)
    val before = messages.lastOrNull { m -> (m.body as? Body.Said)?.words?.text in reasons && m.choices.any { it.act == Act.KeepSoFar(t.id) } }
    val asked = (before?.body as? Body.Said)?.words?.text
    val full = Notes.count(t) >= Task.MAX_STEPS
    say(
        when (end) {
            ShowEnd.END_LOST -> Text.END_LOST
            ShowEnd.DONE -> if (isSilent) Text.NO_SENDING else asked ?: Text.CUT_OFF
            else -> Text.CUT_OFF
        },
        choices = listOfNotNull(
            choice(Text.SHOW_REST, Act.AddAfter(t.id)).takeIf { !full },
            choice(Text.KEEP_SO_FAR, Act.KeepSoFar(t.id)),
            choice(Text.THROW_AWAY, Act.Delete(t.id)),
        ),
    )
}

/** Whoever switches the app off during a show goes to the settings for that. This was never meant to be part of the task. */
internal fun Task.withoutTheSwitch(): Task {
    val from = steps.indexOfLast { it.kind == StepKind.OPEN_APP }
    if (from < 1 || steps.drop(from).none { it.values.yourTurn == YourTurnReason.SYSTEM_DIALOG }) return this
    return copy(steps = steps.take(from))
}

internal fun Talk.steps(t: Task, pick: Boolean = false, choices: List<Choice> = emptyList()) =
    add(Who.APP, Body.Steps(t.id, Sentences.of(t), pick), choices)

/** Why the watching ended, if there is something to say about it. */
internal fun Talk.why(end: ShowEnd, choices: List<Choice> = emptyList()) {
    when (end) {
        ShowEnd.OFF_LIMITS -> say(Text.BANK, choices = choices)

        ShowEnd.HIDDEN_SCREEN -> say(Text.HIDDEN_SCREEN, choices = choices)

        ShowEnd.DANGER -> say(Text.DANGER_APP, choices = choices)

        ShowEnd.TOO_LONG -> say(Text.TOO_LONG, Arg.Number(Task.MAX_STEPS), choices = choices)

        ShowEnd.BROKEN -> say(Text.SHOW_BROKE, choices = choices)

        // The user was there himself. And of the last press he hears with the question.
        ShowEnd.DONE, ShowEnd.END_LOST, ShowEnd.CANCELLED, ShowEnd.CALL, ShowEnd.LOCKED, ShowEnd.QUIET, ShowEnd.SERVICE_GONE -> Unit
    }
}

/** @param again shows the same thing once more. */
internal fun Talk.nothingShown(end: ShowEnd, again: Act) {
    val both = listOf(choice(Text.YES, again), choice(Text.NO, Act.Nothing))
    // Whoever has no task yet would stand there with nothing to press.
    val another = if (again == Act.Show) listOf(choice(Text.SHOW_NEW, Act.Show)) else emptyList()
    when (end) {
        ShowEnd.CANCELLED -> say(Text.NOTHING_KEPT, choices = another)
        ShowEnd.SERVICE_GONE -> if (canAct) say(Text.NOTHING_SEEN, choices = both) else needsSwitch()
        ShowEnd.OFF_LIMITS, ShowEnd.HIDDEN_SCREEN, ShowEnd.DANGER, ShowEnd.BROKEN, ShowEnd.TOO_LONG -> why(end, another)
        ShowEnd.DONE, ShowEnd.END_LOST, ShowEnd.CALL, ShowEnd.LOCKED, ShowEnd.QUIET -> say(Text.NOTHING_SEEN, choices = both)
    }
}

/** The show was cut off, but it is all there. */
internal fun Talk.keepSoFar(taskId: String) {
    val t = task(taskId) ?: return gone()
    if (t.state != TaskState.DRAFT) return outdated()
    val whole = t.copy(state = TaskState.UNTESTED, changed = now)
    keep(whole)
    askAbout(whole, whole.steps.mapTo(HashSet()) { it.id }, isNew = true)
}

// ---- Questions about the steps ---------------------------------------------------------------------------------------

/** @param isNew false when the task has a name already. */
internal fun Talk.askAbout(t: Task, new: Set<String>, isNew: Boolean) {
    val open = Questions.about(t, new, today, now)
    keep(open.task)
    talkAbout(t)
    if (open.ask.any { it.about == About.COSTS }) costsBefore(t.id)
    for (w in Questions.money(open.task.steps.filter { it.id in new })) say(w)
    memory = memory.copy(setup = Setup(t.id, open.ask, isNew))
    askNext()
}

/** What was asked before was about other buttons. */
private fun Talk.costsBefore(taskId: String) =
    close { m -> m.choices.any { c -> (c.act as? Act.Settle)?.let { it.taskId == taskId && it.answer == Answer.COSTS } == true } }

/** During the run the page said something new about paying or deleting. Until he answers, these buttons are his. */
internal fun Talk.askCosts(taskId: String) {
    val t = task(taskId) ?: return
    val open = Questions.doubts(t, t.steps.mapTo(HashSet()) { it.id })
    val question = open.ask.firstOrNull()?.let { Questions.ask(open.task, it) } ?: return
    keep(open.task)
    costsBefore(t.id)
    say(question.first, question.second)
    mustBeSeen = true
}

/** The one that stands there stays without an answer. */
internal fun Talk.skipQuestion() {
    memory = memory.copy(setup = memory.setup?.let { it.copy(ask = it.ask.drop(1)) })
    askNext()
}

/** One question at a time, then the name, then the first try. */
private fun Talk.askNext() {
    val s = memory.setup ?: return
    val t = task(s.taskId) ?: return
    val next = s.ask.firstOrNull()
    if (next != null) {
        val question = Questions.ask(t, next)
        if (question != null) return say(question.first, question.second)
        memory = memory.copy(setup = s.copy(ask = s.ask.drop(1)))
        return askNext()
    }
    if (!s.isNew) {
        memory = memory.copy(setup = null)
        // Only to try whether the new friend gets it, all the others would get it once more.
        if (!t.warnBeforeRun) return offerTry(t)
        return offerRest(t)
    }
    // The answers may have changed what is most telling.
    val named = t.copy(name = named(t))
    keep(named)
    if (t.id in memory.names) {
        memory = memory.copy(names = memory.names - t.id)
        return isNamed(named)
    }
    say(Text.NAME_IT, Arg.Name(named.name), choices = listOf(choice(Text.OK, Act.KeepName(t.id)), choice(Text.RENAME, Act.AskName(t.id))))
}

/** An answer about one step, right after the show or later on the page of the task. */
internal fun Talk.settle(a: Act.Settle, inChat: Boolean) {
    val t = task(a.taskId) ?: return gone()
    val s = t.steps.firstOrNull { it.id == a.stepId } ?: return outdated()
    val isSo = a.answer == Answer.USER_PRESSES && Edits.canGiveBack(s) || a.answer == Answer.APP_PRESSES && s.doer == Doer.APP
    val changed = if (isSo) t else Edits.answer(t, a.stepId, a.answer, now)
    if (changed == null) {
        if (inChat) outdated()
        return
    }
    changeSteps(t, changed)
    val open = memory.setup?.takeIf { it.taskId == t.id }
    if (open?.ask?.firstOrNull()?.stepId == a.stepId) return skipQuestion()
    // Something else was shown in between. His answer counts, and he has to see that.
    if (open != null || !inChat) return
    // That question also comes after a run.
    if (runs.any { it.taskId == t.id } && (a.answer == Answer.COSTS || a.answer == Answer.COSTS_NOTHING)) say(Text.CHANGED) else isKnown(changed)
}

// ---- The name -------------------------------------------------------------------------------------------------------

/** "OK" under the suggested name. */
internal fun Talk.keepName(taskId: String) {
    val t = task(taskId) ?: return gone()
    if (memory.setup?.taskId == t.id) isNamed(t) else isKnown(t)
}

/** The questions about it are over, because something else was shown since then. */
private fun Talk.isKnown(t: Task) {
    talkAbout(t)
    stripes(listOf(t))
    offerTry(t)
}

/** Now it is a task like every other. */
private fun Talk.isNamed(t: Task) {
    memory = memory.copy(setup = null)
    stripes(listOf(t))
    offerTry(t)
}

internal fun Talk.askName(taskId: String) {
    val t = task(taskId) ?: return gone()
    talkAbout(t)
    askName(t, Words(Text.NEW_NAME))
}

private fun Talk.askName(t: Task, words: Words) {
    // Whoever changes his mind gets the name that was suggested.
    val back = if (memory.setup?.taskId == t.id) Act.KeepName(t.id) else Act.Nothing
    waitFor(Waiting.NewName(t.id), words, listOf(choice(Text.CANCEL, back)))
}

/** Whatever was typed is the name, also if it looks like a command. */
internal fun Talk.newName(taskId: String, typed: String) {
    val t = task(taskId) ?: return gone()
    val name = Naming.tidy(typed)
    when {
        name.isEmpty() -> askName(t.id)
        else -> rename(t.id, name)
    }
}

/** "Rename morning to work" */
internal fun Talk.askRename(t: Task, typed: String) {
    val name = Naming.tidy(typed)
    when {
        name.isEmpty() -> return askName(t.id)
        Naming.isTaken(name, namesBut(t.id)) -> return askName(t, Words(Text.NAME_TAKEN, Arg.Name(name)))
    }
    talkAbout(t)
    say(Text.RENAME_Q, Arg.Name(t.name), Arg.Name(name), choices = listOf(choice(Text.RENAME, Act.Rename(t.id, name)), choice(Text.CANCEL, Act.Nothing)))
}

internal fun Talk.rename(taskId: String, name: String) {
    val t = task(taskId) ?: return gone()
    if (Naming.isTaken(name, namesBut(t.id))) return askName(t, Words(Text.NAME_TAKEN, Arg.Name(name)))
    val named = Edits.rename(t, name) ?: return askName(t.id)
    keep(named)
    talkAbout(named)
    if (memory.setup?.taskId == t.id) isNamed(named) else say(Text.NAME_SET, Arg.Name(named.name))
}

// ---- The first try --------------------------------------------------------------------------------------------------

internal fun Talk.offerTry(t: Task) {
    otherRules(t)
    val text = if (t.hasRun) {
        Text.TRY
    } else if (t.warnBeforeRun) {
        Text.TRY_SENDS
    } else {
        Text.TRY_FREE
    }
    say(text, choices = listOf(choice(Text.RUN, Act.Run(t.id)), choice(Text.LATER, Act.Nothing)))
}

/** Once, before the first task that sends something. */
internal fun Talk.otherRules(t: Task): Boolean {
    if (!t.warnBeforeRun || !once(Text.OTHER_RULES)) return false
    say(Text.OTHER_RULES)
    return true
}

/** "Did that do what you wanted?" */
internal fun Talk.worked(taskId: String, yes: Boolean) {
    val t = task(taskId) ?: return gone()
    if (!yes) return askStep(t.id)
    if (t.state != TaskState.UNTESTED) return
    keep(t.copy(state = TaskState.WORKS))
    say(
        Text.SAVED,
        choices = listOfNotNull(choice(Text.WHEN_WORD, Act.AskWhen(t.id)).takeIf { plan(t.id)?.on != true }, choice(Text.SHOW_NEW, Act.Show)),
    )
}

internal fun Talk.gone() = say(Text.GONE)

internal fun Talk.outdated() = say(Text.OUTDATED)
