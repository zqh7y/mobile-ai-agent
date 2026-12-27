package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Learner
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState

// Changing a task that is there already. What the changes do to its steps is written in [Edits].

/**
 * Keeps the changed task, and everything that has to go on fitting to it.
 * @param hand what the user has just done himself. That counts even if the task stays as it was.
 */
internal fun Talk.changeSteps(old: Task, new: Task, hand: ByHand = ByHand(emptyList())) {
    if (new != old) {
        keep(new)
        // "Did that do what you wanted?" was about the old steps.
        close { m -> m.choices.any { (it.act as? Act.Worked)?.taskId == new.id } }
    }
    val wasOpen = cutOff(new.id)?.let { !GoingOn.isOver(old, it) } == true
    memory = memory.copy(unfinished = memory.unfinished.map { if (it.wish.taskId == new.id) GoingOn.after(old, new, it, hand) else it })
    // What was missing has just been done by hand or taken out. Then the clock has nothing to do any more today.
    if (wasOpen) unfinished(new.id)?.takeIf { GoingOn.isOver(new, it) }?.let { tookCare(new, it.ended) }
}

private fun Talk.changed(t: Task) {
    talkAbout(t)
    say(Text.CHANGED)
    steps(t)
}

// ---- Which step? ----------------------------------------------------------------------------------------------------

/** One press on the step that went wrong, and only that one is shown again. */
internal fun Talk.askStep(taskId: String, more: List<Choice> = emptyList()) {
    val t = task(taskId) ?: return gone()
    talkAbout(t)
    say(Text.WHICH)
    steps(t, pick = true, more + choice(Text.CANCEL, Act.Nothing))
}

internal fun Talk.pressedLine(e: Event.PressedLine) {
    val m = message(e.message)?.takeIf { it.isOpen } ?: return
    val b = (m.body as? Body.Steps)?.takeIf { it.pick } ?: return
    val line = b.lines.getOrNull(e.line) ?: return
    change(m.id) { it.copy(body = b.copy(picked = e.line), closed = true) }
    val t = task(b.taskId) ?: return gone()
    if (Sentences.of(t) != b.lines) {
        outdated()
        return askStep(t.id)
    }
    val s = (line as? TaskLine.One)?.let { t.steps[it.index] }
    if (s != null && Notes.canShowAgain(s)) return showAgain(Act.ShowAgain(t.id, s.id))
    // For several people there is more than one thing to change. All of it is on the page of the task.
    say(Text.HERE)
    open(Page.TASK, t.id)
}

// ---- Showing something in the middle of a task ----------------------------------------------------------------------

internal fun Talk.showAgain(a: Act.ShowAgain) {
    val t = task(a.taskId) ?: return gone()
    val place = t.steps.indexOfFirst { it.id == a.stepId }
    if (place < 0 || !Notes.canShowAgain(t.steps[place])) return outdated()
    val isThere = memory.ended?.let { it.taskId == t.id && it.stepId == a.stepId && now - it.at in 0 until STILL_OPEN } == true
    val back = if (isThere) Walk.backTo(t, place) else null
    showThere(t, a, Errand.Change(t.id, a.stepId, instead = true, there = back != null), back ?: Walk.to(t, place))
}

internal fun Talk.addAfter(a: Act.AddAfter) {
    val t = task(a.taskId) ?: return gone()
    val place = (if (a.stepId == null) t.steps.size else Edits.behind(t, a.stepId)) ?: return outdated()
    if (Notes.count(t) >= Task.MAX_STEPS) return say(Text.TOO_LONG, Arg.Number(Task.MAX_STEPS))
    showThere(t, a, Errand.Change(t.id, a.stepId, instead = false), Walk.to(t, place))
}

/** The app goes to that place by itself, and from there on the user shows. */
private fun Talk.showThere(t: Task, a: Act, e: Errand.Change, w: Walk) {
    talkAbout(t)
    if (!canAct) return needsSwitch()
    if (isBusy(a)) return
    val walks = w.from < w.until
    val told = listOfNotNull(
        (if (w.isWhole) Text.GO_THERE else Text.ONLY_OPEN).takeIf { walks && once(it) },
        Text.IT_COUNTS.takeIf { t.warnBeforeRun && once(it) },
    )
    if (told.isNotEmpty()) {
        told.dropLast(1).forEach { say(it) }
        return say(told.last(), choices = listOf(Choice(Words(Text.OK), a, acts = walks), choice(Text.CANCEL, Act.Nothing)))
    }
    begin(e.copy(walked = w.walked, showing = !walks))
    // It costs nothing, and nobody is asked whether it did what he wanted.
    effect(if (walks) Effect.Run(RunRequest(t, from = w.from, until = w.until, counted = true)) else Effect.Show(ShowRequest(t.salt)))
}

internal val Errand.Change.act: Act get() = if (instead && stepId != null) Act.ShowAgain(taskId, stepId) else Act.AddAfter(taskId, stepId)

/** The app came to the place, or it didn't. */
internal fun Talk.arrived(e: Errand.Change, r: RunResult) {
    val t = task(e.taskId) ?: return gone()
    go(t)
    val again = listOf(choice(Text.TRY_AGAIN, e.act))
    when (r) {
        is RunResult.Done -> {
            if (!canAct) return needsSwitch()
            begin(e.copy(showing = true))
            effect(Effect.Show(ShowRequest(t.salt, fromHome = false, inMiddle = true)))
        }

        is RunResult.Stopped -> {
            say(Text.CUT_OFF_CHANGE, choices = again)
            if (r.reason != StopReason.USER) mustBeSeen = true
        }

        is RunResult.Failed -> {
            if (r.reason == FailReason.CANT_START) {
                cantStart(t, r.problem ?: StartProblem.BUSY, e.act)
            } else {
                say(Text.THERE_FAILED, Arg.Number(r.at + 1), choices = again + listOfNotNull(showAgain(t, r.at)))
            }
            mustBeSeen = true
        }
    }
}

/** The new steps come into the task, or it stays as it was. */
internal fun Talk.changedByShow(e: Errand.Change, s: Shown) {
    val t = task(e.taskId) ?: return gone()
    talkAbout(t)
    if (s.steps.isEmpty()) return nothingShown(s.end, e.act)
    val new = if (e.instead && e.stepId != null) {
        Edits.replace(t, e.stepId, s.steps, e.walked, now, e.there)
    } else {
        Edits.insert(t, e.stepId, s.steps, e.walked, now)
    }
    val isDraft = t.state == TaskState.DRAFT && !e.instead
    // One more friend is one more friend, whatever came in between afterwards.
    val isWhole = s.end == ShowEnd.DONE || isDraft || new != null && new.steps == t.steps
    val fits = new != null && isWhole && Notes.count(new) <= Task.MAX_STEPS
    val hand = ByHand(s.steps, if (e.there) memory.ended?.takeIf { it.taskId == t.id }?.whom else null)
    changeSteps(t, if (new != null && fits) new else t, hand)
    when {
        !isWhole -> {
            why(s.end)
            say(if (s.end == ShowEnd.END_LOST) Text.END_LOST_CHANGE else Text.CUT_OFF_CHANGE, choices = listOf(choice(Text.TRY_AGAIN, e.act)))
        }

        new == null -> {
            nothingNew(t, s, if (isDraft) emptyList() else listOf(choice(Text.TRY_AGAIN, e.act)))
            if (isDraft) {
                isThatAll(t, s.end)
            } else if (hand.sent.isNotEmpty()) {
                offerRest(t)
            }
        }

        !fits -> say(Text.TOO_LONG, Arg.Number(Task.MAX_STEPS))

        isDraft -> got(if (s.end == ShowEnd.DONE) new.copy(state = TaskState.UNTESTED) else new, s.end)

        else -> {
            val more = new.groups.flatMap { g -> g.members.map { it.name } }.filter { n -> t.people.none { Compare.names(it, n) } }.distinct()
            for (n in more) say(Text.ADDED_PERSON, Arg.Name(n))
            if (more.isEmpty()) say(Text.CHANGED)
            steps(new)
            askAbout(new, new.steps.map { it.id }.toSet() - t.steps.map { it.id }.toSet(), isNew = false)
        }
    }
}

private fun Talk.nothingNew(t: Task, s: Shown, choices: List<Choice>) {
    val whom = s.steps.lastOrNull { it.kind == StepKind.PICK_IN_LIST }?.mark?.row?.name
    val known = t.people.firstOrNull { Compare.names(it, whom) }
    if (known == null) say(Text.NOTHING_NEW, choices = choices) else say(Text.ALREADY_IN, Arg.Name(known))
}

// ---- "That was wrong" -----------------------------------------------------------------------------------------------

/** Takes back the last button the user showed during a run. */
internal fun Talk.unlearn(a: Act.Unlearn) {
    val t = task(a.taskId) ?: return gone()
    val last = Learner.last(t)?.takeIf { it.learnedAt == a.at } ?: return outdated()
    val new = Learner.undoLast(t, now) ?: return outdated()
    talkAbout(t)
    changeSteps(t, new)
    last.called?.let { say(Text.UNLEARNED, Arg.Name(it)) } ?: say(Text.UNLEARNED_NAMELESS)
}

// ---- Taking something out -------------------------------------------------------------------------------------------

internal fun Talk.askRemove(a: Act.AskRemove) {
    val t = task(a.taskId) ?: return gone()
    val s = t.steps.firstOrNull { it.id == a.stepId } ?: return outdated()
    talkAbout(t)
    if (!Edits.canRemove(t, s.id)) return outdated()
    if (Edits.remove(t, s.id, now) == null) return onlyStep(t)
    say(Text.REMOVE_STEP_Q, Arg.OfStep(Sentences.of(s)), choices = listOf(choice(Text.REMOVE, Act.Remove(t.id, s.id)), choice(Text.CANCEL, Act.Nothing)))
}

internal fun Talk.remove(a: Act.Remove) {
    val t = task(a.taskId) ?: return gone()
    val new = Edits.remove(t, a.stepId, now) ?: return outdated()
    changeSteps(t, new)
    changed(new)
}

internal fun Talk.askRemovePerson(a: Act.AskRemovePerson) {
    val t = task(a.taskId) ?: return gone()
    if (t.groups.none { g -> g.id == a.groupId && g.members.any { it.name == a.name } }) return outdated()
    talkAbout(t)
    if (Edits.removePerson(t, a.groupId, a.name, now) == null) return onlyStep(t)
    val yes = choice(Text.REMOVE, Act.RemovePerson(t.id, a.groupId, a.name))
    say(Text.REMOVE_PERSON_Q, Arg.Name(a.name), choices = listOf(yes, choice(Text.CANCEL, Act.Nothing)))
}

internal fun Talk.removePerson(a: Act.RemovePerson) {
    val t = task(a.taskId) ?: return gone()
    val new = Edits.removePerson(t, a.groupId, a.name, now) ?: return outdated()
    changeSteps(t, new)
    changed(new)
}

private fun Talk.onlyStep(t: Task) = say(Text.ONLY_STEP, choices = listOf(choice(Text.DELETE, Act.Delete(t.id)), choice(Text.CANCEL, Act.Nothing)))

internal fun Talk.askDelete(taskId: String) {
    val t = task(taskId) ?: return gone()
    talkAbout(t)
    say(Text.DELETE_Q, Arg.Name(t.name), choices = listOf(choice(Text.DELETE, Act.Delete(t.id)), choice(Text.CANCEL, Act.Nothing)))
}

internal fun Talk.delete(taskId: String) {
    val t = task(taskId) ?: return gone()
    if (isAtWork(t.id)) return say(Text.BUSY, choices = listOf(choice(Text.TRY_AGAIN, Act.AskDelete(t.id))))
    takeAway(t.id)
    val more = listOf(if (tasks.isEmpty()) choice(Text.SHOW_NEW, Act.Show) else choice(Text.ALL_TASKS, Act.Open(Page.TASKS)))
    // Half a task has a name that nobody has read yet.
    if (t.state == TaskState.DRAFT) say(Text.NOTHING_KEPT, choices = more) else say(Text.DELETED, Arg.Name(t.name), choices = more)
}

// ---- Another text ---------------------------------------------------------------------------------------------------

internal fun Talk.askText(a: Act.AskText) {
    val t = task(a.taskId) ?: return gone()
    val s = t.steps.firstOrNull { it.id == a.stepId && it.kind == StepKind.TYPE && it.doer == Doer.APP } ?: return outdated()
    talkAbout(t)
    waitFor(Waiting.NewText(t.id, s.id), Words(Text.NEW_TEXT))
}

internal fun Talk.newText(w: Waiting.NewText, typed: String) {
    val t = task(w.taskId) ?: return gone()
    val new = Edits.text(t, w.stepId, typed, now) ?: return outdated()
    changeSteps(t, new)
    changed(new)
}

/** So long after a run the other app probably still shows the same page. */
private const val STILL_OPEN = 5 * 60 * 1000L
