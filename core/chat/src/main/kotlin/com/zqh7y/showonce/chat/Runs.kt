package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.RunNote
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.tokens.Fit
import com.zqh7y.showonce.tokens.Moment
import com.zqh7y.showonce.tokens.Tokens

// Before and after a run. The run itself belongs to the service.

/** Starts it, or says what stands in the way, in the order that matters to the user. */
internal fun Talk.want(wish: RunWish) {
    val t = task(wish.taskId) ?: return gone()
    talkAbout(t)
    if (t.counted.isEmpty()) return say(Text.NO_STEPS, Arg.Name(t.name))
    if (!canAct) return needsSwitch()
    if (isBusy(Act.Run(t.id))) return
    if (t.careful && t.id !in memory.warned) return warnAboutFile(t)
    if (t.warnBeforeRun && Text.OTHER_RULES !in memory.told) return offerTry(t)
    val left = unfinished(t.id)
    if (left != null && wish.sent.isEmpty()) {
        // At a planned time nobody is asked. Whoever got something today doesn't get it again.
        if (wish.counted) return want(goingOn(t, left).copy(counted = true))
        return say(Text.UNFINISHED, Arg.Name(t.name), choices = listOf(choice(Text.GO_ON, Act.GoOn(t.id)), choice(Text.FROM_START, Act.StartOver(t.id))))
    }
    if (isRefused(t, wish)) return
    val open = asked(t, wish) ?: return start(t, wish)
    if (wish.counted && wish.texts.isEmpty()) say(Text.ITS_TIME_TEXTS, Arg.Name(t.name))
    val field = open.called
    waitFor(Waiting.RunTexts(wish), if (field == null) Words(Text.ASK_TEXT_NAMELESS) else Words(Text.ASK_TEXT, Arg.Name(field)))
}

/** The next text that is asked each time and that nobody has typed yet. All of them come before the run, not in the middle. */
internal fun asked(t: Task, wish: RunWish): Step? = t.counted.drop(wish.from).map { it.step }
    .firstOrNull { it.kind == StepKind.TYPE && it.values.askText && it.doer == Doer.APP && wish.texts[it.id].isNullOrBlank() }

/** Whatever was typed is the text, also if it looks like a command. */
internal fun Talk.runText(wish: RunWish, typed: String) {
    val open = task(wish.taskId)?.let { asked(it, wish) }
    want(if (open == null) wish else wish.copy(texts = wish.texts + (open.id to typed)))
}

/** It may come from anybody, so its steps are shown once more before anything happens. */
private fun Talk.warnAboutFile(t: Task) {
    memory = memory.copy(warned = memory.warned + t.id)
    say(Text.STEPS_OF, Arg.Name(t.name))
    steps(t)
    otherRules(t)
    say(Text.FROM_FILE, choices = listOf(choice(Text.RUN, Act.Run(t.id)), choice(Text.LATER, Act.Nothing)))
}

/**
 * Says why it can't run any more now.
 * @param before what is said in front of that.
 * @return false when nothing stands in the way.
 */
internal fun Talk.isRefused(t: Task, wish: RunWish, before: () -> Unit = {}): Boolean {
    val runsToday = runs.count { it.taskId == t.id && it.steps > 0 && dayOf(it.start) == today }
    if (t.warnBeforeRun && runsToday >= Tokens.MOST_RUNS_A_DAY) {
        before()
        say(Text.TOO_MANY_TODAY, Arg.Name(t.name), Arg.Number(Tokens.MOST_RUNS_A_DAY))
        return true
    }
    // The first try is free, until it went through once.
    if (!t.hasRun) return false
    val no = Tokens.fits(tokens, world.tier, world.moment, GoingOn.cost(t, wish)) as? Fit.No ?: return false
    before()
    outOfTokens(t, no)
    return true
}

private fun Talk.outOfTokens(t: Task, no: Fit.No) {
    val choices = if (world.offers == null) emptyList() else listOf(choice(Text.SEE_PLANS, Act.Open(Page.PLANS)), choice(Text.WAIT, Act.Nothing))
    if (no.left == 0) {
        say(Text.OUT, Arg.Number(world.tier.tokens ?: 0), Arg.At(no.fullAt), choices = choices)
    } else {
        say(Text.NOT_ENOUGH, Arg.Name(t.name), Arg.Count(no.need), Arg.Number(no.left), Arg.At(no.fullAt), choices = choices)
    }
}

private fun Talk.start(t: Task, wish: RunWish) {
    stopWaiting()
    // Whoever runs what was cut off wants to have it like that.
    if (t.state == TaskState.DRAFT) keep(t.copy(state = TaskState.UNTESTED))
    closeOffers(t.id)
    takesCare(t)
    begin(Errand.Run(wish, Began(world.moment), first = !t.hasRun))
    effect(Effect.Run(RunRequest(task(t.id) ?: t, wish.texts, wish.from, sent = wish.sent, counted = wish.counted)))
}

/** Questions about the run before this one. */
private fun Talk.closeOffers(id: String) = close { m ->
    m.choices.any { c -> c.act.task == id && (c.act is Act.Run || c.act is Act.GoOn || c.act is Act.Worked || c.act is Act.KeepSoFar) }
}

// ---- Going on -------------------------------------------------------------------------------------------------------

/** A run of today that ended after something went out. Tomorrow everybody may get it again. */
internal fun Talk.unfinished(id: String): Unfinished? =
    memory.unfinished.firstOrNull { it.wish.taskId == id && (it.day == today.toString() || now - it.ended in 0 until SAME_NIGHT) }

internal fun goingOn(t: Task, u: Unfinished): RunWish = u.wish.copy(from = GoingOn.from(t, u))

internal fun Talk.goOn(taskId: String) {
    val t = task(taskId) ?: return gone()
    val u = unfinished(t.id)
    if (u != null) return want(goingOn(t, u))
    outdated()
    stripes(listOf(t))
}

/** The user knows that it goes out again. */
internal fun Talk.startOver(taskId: String) {
    val t = task(taskId) ?: return gone()
    if (!canAct) return needsSwitch()
    if (isBusy(Act.StartOver(t.id)) || isRefused(t, RunWish(t.id))) return
    memory = memory.copy(unfinished = memory.unfinished.filter { it.wish.taskId != t.id })
    want(RunWish(t.id))
}

// ---- How it ended ---------------------------------------------------------------------------------------------------

internal fun Talk.ran(request: RunRequest, r: RunResult) {
    val errand = memory.errand
    val id = request.task.id
    if (errand is Errand.Change && errand.taskId == id && !errand.showing) {
        memory = memory.copy(errand = null)
        return arrived(errand, r)
    }
    // On the way to a place, but nobody knows any more what for.
    if (request.until != Int.MAX_VALUE) return
    val run = (errand as? Errand.Run)?.takeIf { it.wish.taskId == id }
    if (run != null) memory = memory.copy(errand = null)
    val t = task(id) ?: return next()
    val wish = run?.wish ?: RunWish(id, request.texts, request.from, request.sent, request.counted)
    val began = run?.began?.moment ?: world.moment.let { Moment(it.clock - r.millis, it.sinceBoot - r.millis, it.boot) }
    talkAbout(t)
    val problem = (r as? RunResult.Failed)?.takeIf { it.reason == FailReason.CANT_START }?.let { it.problem ?: StartProblem.BUSY }
    if (problem != null) {
        cantStart(t, problem, Act.Run(t.id), wish)
        // It will be like that tomorrow too, so it belongs into a report.
        if (problem == StartProblem.NOT_INSTALLED || problem == StartProblem.CHANGED_APP) remember(record(t, r, began, 0))
        return next()
    }
    val isFree = r is RunResult.Failed || run?.first ?: !t.hasRun
    val cost = if (isFree) 0 else r.steps
    tokens = if (isFree) Tokens.anchored(tokens, world.moment) else Tokens.spend(tokens, began, r.steps)
    // Nobody runs something again that went wrong, without a word about it.
    val again = runs.any { it.taskId == id && it.how == RunEnd.DONE && it.start >= t.changed }
    val record = record(t, r, began, cost)
    remember(record)
    val step = if (r is RunResult.Done) null else t.counted.getOrNull(r.at)?.step
    memory = memory.copy(ended = step?.let { Ended(id, it.id, now) })
    val rest = Unfinished(wish.copy(sent = r.sent, counted = false), maxOf(r.at, wish.from), now, "$today").takeUnless {
        r is RunResult.Done || r.sent.isEmpty()
    }
    val isOver = rest != null && GoingOn.isOver(t, rest)
    memory = memory.copy(unfinished = memory.unfinished.filter { it.wish.taskId != id } + listOfNotNull(rest.takeUnless { isOver }))
    // Everybody can have got it without the run coming to its last step.
    if (r is RunResult.Done || isOver) tookCare(t, record.start)
    closeOffers(id)
    if (!isNamedAbove(t)) stripes(listOf(t))
    when (r) {
        is RunResult.Done -> {
            val state = if (t.state == TaskState.UNTESTED && again) TaskState.WORKS else t.state
            keep(t.copy(hasRun = true, careful = false, state = state))
            finished(r.millis)
            notes(t, r.notes)
            if (state == TaskState.UNTESTED) {
                say(Text.OK_Q, choices = listOf(choice(Text.YES, Act.Worked(id, yes = true)), choice(Text.NO, Act.Worked(id, yes = false))))
                if (!wish.counted) mustBeSeen = true
            }
        }

        is RunResult.Stopped -> {
            stopped(t, wish, r)
            // Whoever pressed Stop is busy with something else now.
            if (r.reason == StopReason.NO_ANSWER || r.reason == StopReason.NO_PRESS) mustBeSeen = true
        }

        is RunResult.Failed -> {
            failed(t, r)
            mustBeSeen = true
        }
    }
    // Somebody didn't get what he was meant to get.
    if (r.notes.any { it !is RunNote.Already }) mustBeSeen = true
    next()
}

private fun Talk.record(t: Task, r: RunResult, began: Moment, cost: Int): RunRecord {
    val (how, why) = when (r) {
        is RunResult.Done -> RunEnd.DONE to null
        is RunResult.Stopped -> RunEnd.STOPPED to r.reason.name
        is RunResult.Failed -> RunEnd.FAILED to (r.problem?.name ?: r.reason.name)
    }
    // The clock may have been changed during the run.
    val start = began.clock.takeIf { it <= now && now - it < LONGEST_RUN } ?: (now - r.millis)
    return RunRecord(t.id, start, now, how, r.steps, cost, why)
}

private val RunResult.at: Int get() = when (this) {
    is RunResult.Done -> steps
    is RunResult.Stopped -> at
    is RunResult.Failed -> at
}

/** Does the last thing in the chat say already which task this is about? What was said yesterday doesn't. */
private fun Talk.isNamedAbove(t: Task): Boolean {
    for (m in messages.asReversed()) {
        if (now - m.at >= Talk.PAUSE_MILLIS) return false
        when (val b = m.body) {
            is Body.Stripes -> return b.tasks.singleOrNull()?.id == t.id
            is Body.Steps -> return b.taskId == t.id
            is Body.Wrote -> return true
            is Body.Said -> if (b.words.args.any { it == Arg.Name(t.name) } || m.choices.any { it.act.task == t.id }) return true
            is Body.Strokes, is Body.WeekDays -> Unit
        }
    }
    return false
}

private fun Talk.finished(millis: Long) {
    val seconds = ((millis + 500) / 1000).toInt().coerceAtLeast(1)
    if (seconds < 120) say(Text.FINISHED, Arg.Count(seconds)) else say(Text.FINISHED_MINUTES, Arg.Count((seconds + 30) / 60))
}

/** What was different today. */
private fun Talk.notes(t: Task, all: List<RunNote>) {
    // That a page was open already is nothing to talk about.
    all.filterIsInstance<RunNote.Already>().map { it.step }.filter { it.kind == StepKind.SET_SWITCH || it.kind == StepKind.PRESS && !it.expected.newScreen }
        .distinctBy { it.id }.take(MOST_NOTES).forEach { already(t, it) }
    val skipped = all.filterIsInstance<RunNote.Skipped>().map { it.name }.distinct()
    if (skipped.size == 1) {
        say(Text.SKIPPED, Arg.Name(skipped.single()))
    } else if (skipped.isNotEmpty()) {
        say(Text.SKIPPED_MANY, Arg.Names(skipped))
    }
    val wrong = all.filterIsInstance<RunNote.WrongChat>().map { it.name }.distinct()
    if (wrong.isNotEmpty()) say(Text.WRONG_CHAT, Arg.Names(wrong))
    val occupied = all.filterIsInstance<RunNote.Occupied>().map { it.name }.distinct()
    if (occupied.isNotEmpty()) say(Text.OCCUPIED, Arg.Names(occupied))
}

private fun Talk.already(t: Task, s: Step) {
    val name = s.called
    val at = t.counted.indexOfFirst { it.step.id == s.id }
    when {
        name == null -> if (at >= 0) say(Text.ALREADY_STEP, Arg.Number(at + 1))
        s.values.switchOn == true -> say(Text.ALREADY_ON, Arg.Name(name))
        s.values.switchOn == false -> say(Text.ALREADY_OFF, Arg.Name(name))
        else -> say(Text.ALREADY, Arg.Name(name))
    }
}

private fun Talk.stopped(t: Task, wish: RunWish, r: RunResult.Stopped) {
    val early = r.steps == 0 && r.at <= wish.from
    val n = Arg.Number(r.at + 1)
    val words = when (r.reason) {
        StopReason.USER, StopReason.SERVICE_GONE -> if (early) Words(Text.STOPPED_EARLY) else Words(Text.STOPPED, n)
        StopReason.SCREEN_OFF -> Words(Text.STOPPED_SCREEN, n)
        StopReason.CALL -> Words(Text.STOPPED_CALL, n)
        StopReason.NO_PRESS -> Words(Text.STOPPED_NO_PRESS, n)
        StopReason.NO_ANSWER -> Words(Text.STOPPED_NO_ANSWER, n)
    }
    notes(t, r.notes)
    val more = when {
        // Nobody could say where the button is, so it may have to be shown again.
        r.reason == StopReason.NO_ANSWER -> showAgain(t, r.at)

        r.reason == StopReason.USER && !early -> choice(Text.STEP_WAS_WRONG, Act.AskStep(t.id))

        else -> null
    }
    howToGoOn(t, words, more, r.sent, canAgain = !early)
}

private fun Talk.failed(t: Task, r: RunResult.Failed) {
    val n = Arg.Number(r.at + 1)
    val step = r.step ?: t.counted.getOrNull(r.at)?.step
    val name = step?.called
    val words = when (r.reason) {
        FailReason.NOT_OPENED -> name?.let { Words(Text.NOT_OPENED, Arg.Name(it)) }
        FailReason.WRONG_CHAT -> (step?.person?.takeIf { it != Step.THE_ROW } ?: name)?.let { Words(Text.STOPPED_WRONG_CHAT, Arg.Name(it)) }
        FailReason.DANGER -> Words(Text.STOPPED_DANGER, n)
        FailReason.OFF_LIMITS -> Words(Text.STOPPED_BANK, n)
        FailReason.HIDDEN -> Words(Text.STOPPED_HIDDEN, n)
        FailReason.NOT_FOUND, FailReason.CANT_START -> name?.let { Words(Text.STOPPED_AT, n, Arg.Name(it)) }
    } ?: Words(Text.STOPPED_AT_NAMELESS, n)
    notes(t, r.notes)
    // Showing a step again doesn't help against a rule.
    val canHelp = r.reason == FailReason.NOT_FOUND || r.reason == FailReason.WRONG_CHAT
    howToGoOn(t, words, if (canHelp) showAgain(t, r.at) else null, r.sent, canAgain = true)
}

/** Offers to show the step again at which a run ended. */
internal fun showAgain(t: Task, at: Int): Choice? =
    t.counted.getOrNull(at)?.step?.takeIf(Notes::canShowAgain)?.let { choice(Text.SHOW_STEP_AGAIN, Act.ShowAgain(t.id, it.id), Arg.Number(at + 1)) }

/** @param canAgain false when nothing was done, so there is nothing to do again. */
private fun Talk.howToGoOn(t: Task, words: Words, more: Choice?, sent: Set<String>, canAgain: Boolean) {
    // Once more from the beginning would send it to everybody again.
    if (sent.isEmpty()) return say(words, if (canAgain) listOfNotNull(choice(Text.TRY_AGAIN, Act.Run(t.id)), more) else emptyList())
    say(words)
    whoGotIt(t, sent, listOfNotNull(choice(Text.GO_ON, Act.GoOn(t.id)).takeIf { unfinished(t.id) != null }, more))
}

internal fun Talk.whoGotIt(t: Task, sent: Set<String>, choices: List<Choice>) {
    val names = sentTo(t, sent)
    say(if (names == null) Words(Text.SENT_PART) else Words(Text.SENT_ALREADY, Arg.Names(names)), choices)
}

/** Null when it isn't clear who got it. */
private fun sentTo(t: Task, sent: Set<String>): List<String>? {
    val all = t.flat.filter { it.key in sent }.map { f -> t.nameOf(f) ?: f.step.person?.takeIf { it != Step.THE_ROW } ?: return null }
    return all.distinct().ifEmpty { null }
}

/** Android ended the app in the middle of it, so nobody ever said how it went. */
internal fun Talk.cutShort(e: Errand) {
    when (e) {
        // What went out by then isn't known, and nobody should get it twice.
        is Errand.Run -> task(e.wish.taskId)?.takeIf { it.warnBeforeRun }?.let { t ->
            memory = memory.copy(unfinished = memory.unfinished.filter { it.wish.taskId != t.id })
            tookCare(t, e.began.clock)
            say(Text.CUT_SHORT, Arg.Name(t.name))
        }

        is Errand.New -> say(Text.SHOW_BROKE, choices = listOf(choice(Text.SHOW_NEW, Act.Show)))

        is Errand.Change -> task(e.taskId)?.let { say(Text.CUT_OFF_CHANGE, choices = listOf(choice(Text.TRY_AGAIN, e.act))) }
    }
}

/** @param act what was wanted. */
internal fun Talk.cantStart(t: Task, why: StartProblem, act: Act, wish: RunWish = RunWish(t.id)) {
    val again = listOf(choice(Text.TRY_AGAIN, act))
    val app = t.steps.filter { it.kind == StepKind.OPEN_APP }.distinctBy { it.values.appPackage }.singleOrNull()?.called?.let(Arg::Name)
    when (why) {
        StartProblem.SERVICE_OFF -> needsSwitch()
        StartProblem.LOCKED -> say(Text.LOCKED, choices = again)
        StartProblem.IN_CALL -> say(Text.IN_CALL, choices = again)
        StartProblem.SPLIT_SCREEN -> say(Text.SPLIT, choices = again)
        StartProblem.BUSY -> say(Text.BUSY, choices = again)
        StartProblem.NO_TOKENS, StartProblem.TOO_MANY_TODAY -> if (!isRefused(t, wish)) say(Text.BUSY, choices = again)
        StartProblem.NOT_INSTALLED -> say(if (app == null) Words(Text.NOT_INSTALLED_NAMELESS) else Words(Text.NOT_INSTALLED, app))
        StartProblem.CHANGED_APP -> say(if (app == null) Words(Text.CHANGED_APP_NAMELESS) else Words(Text.CHANGED_APP, app))
    }
    mustBeSeen = true
}

/** Stopped at five to twelve, going on at five past. */
private const val SAME_NIGHT = 3 * 60 * 60 * 1000L
private const val LONGEST_RUN = 24 * 60 * 60 * 1000L
private const val MOST_NOTES = 3
