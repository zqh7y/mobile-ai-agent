package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Served
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.reachesSomebody
import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.RunNote
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.tokens.Fit
import com.zqh7y.showonce.tokens.Moment
import com.zqh7y.showonce.tokens.Tokens
import kotlin.math.abs

// Before and after a run. The run itself belongs to the service.

/** Starts it, or says what stands in the way, in the order that matters to the user. */
internal fun Talk.want(wish: RunWish) {
    val t = task(wish.taskId) ?: return gone()
    talkAbout(t)
    if (t.counted.isEmpty()) return say(Text.NO_STEPS, Arg.Name(t.name))
    if (!canAct) return needsSwitch()
    if (isBusy(wish.act)) return
    if (t.careful && t.id !in memory.warned) return warnAboutFile(t)
    if (t.warnBeforeRun && Text.OTHER_RULES !in memory.told && !hasWorked(t)) return offerTry(t)
    val left = unfinished(t.id)
    if (left != null && wish.sent.isEmpty() && !wish.again) {
        if (!canGoOn(t)) {
            // Everybody got it. Only a time that was set after that means once more today.
            val isWanted = wish.counted && plan(t.id)?.let { it.from >= left.ended && !isAhead(it.from) } == true
            return if (isWanted) want(wish.copy(again = true)) else askAgain(t, left)
        }
        // At a planned time nobody is asked. Whoever got something today doesn't get it again.
        if (wish.counted) return want(goingOn(t, left).copy(counted = true))
        whoHasIt(t, left)
        return say(Text.UNFINISHED, Arg.Name(t.name), choices = listOf(choice(Text.GO_ON, Act.GoOn(t.id)), choice(Text.FROM_START, Act.StartOver(t.id))))
    }
    if (isRefused(t, wish)) return
    if (askOncePerDay(t, wish)) return
    val open = asked(t, wish) ?: return start(t, wish)
    if (wish.counted && wish.texts.isEmpty()) say(Text.ITS_TIME_TEXTS, Arg.Name(t.name))
    val field = open.called
    waitFor(Waiting.RunTexts(wish), if (field == null) Words(Text.ASK_TEXT_NAMELESS) else Words(Text.ASK_TEXT, Arg.Name(field)))
}

/**
 * Today everybody got it already. Whoever presses it a second time may have forgotten that, so he has to say so.
 * At a planned time nobody is asked: the timetable leaves out what was done today.
 */
private fun Talk.askOncePerDay(t: Task, wish: RunWish): Boolean {
    if (wish.again || wish.counted || wish.sent.isNotEmpty() || !t.reachesSomebody || !isDoneToday(t)) return false
    // Whoever said yes to that once today knows what he wants.
    if (messages.any { m -> dayOf(m.at) == today && m.chosen?.let(m.choices::getOrNull)?.act == Act.StartOver(t.id) }) return false
    say(Text.DONE_TODAY, Arg.Name(t.name), choices = listOf(choice(Text.CANCEL, Act.Nothing), choice(Text.DO_AGAIN, Act.StartOver(t.id))))
    return true
}

internal fun Talk.isDoneToday(t: Task): Boolean = runs.any { it.taskId == t.id && it.how == RunEnd.DONE && dayOf(it.start) == today }

/** The next text that is asked each time and that nobody has typed yet. All of them come before the run, not in the middle. */
internal fun asked(t: Task, wish: RunWish): Step? = t.counted.drop(wish.from).map { it.step }
    .firstOrNull { it.needsText && wish.texts[it.id].isNullOrBlank() }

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
    // Whoever runs what was cut off wants to have it like that. Nobody has asked him about its steps, so the user deletes himself.
    if (t.state == TaskState.DRAFT) keep(Questions.about(t, t.steps.mapTo(HashSet()) { it.id }, today, now).task.copy(state = TaskState.UNTESTED))
    closeOffers(t.id)
    takesCare(t)
    // The next note is about this run, even if it says the same as the last one.
    memory = memory.copy(noted = memory.noted?.takeIf { it.far.taskId != t.id })
    begin(Errand.Run(wish, first = !t.hasRun))
    effect(Effect.Run(RunRequest(task(t.id) ?: t, wish.texts, wish.from, sent = wish.sent, counted = wish.counted, again = wish.again)))
}

/** Questions about the run before this one. */
internal fun Talk.closeOffers(id: String) = close { m ->
    m.choices.any { c ->
        c.act.task == id && (c.act is Act.Run || c.act is Act.GoOn || c.act is Act.StartOver || c.act is Act.Worked || c.act is Act.KeepSoFar)
    }
}

// ---- Going on -------------------------------------------------------------------------------------------------------

/** A run of today that ended after something went out. */
internal fun Talk.unfinished(id: String): Unfinished? = cutOff(id)?.takeIf { it.wish.sent.isNotEmpty() }

/** A run of today that ended too early. Tomorrow everybody may get it again. */
internal fun Talk.cutOff(id: String): Unfinished? = memory.unfinished.firstOrNull { it.wish.taskId == id && it.ends.any(::isToday) }

internal fun Talk.isToday(e: End): Boolean = e.day == "$today" || now - e.at < SAME_NIGHT && !wasWrong(e.at, e.boot)

/** It takes the place of the one before it. */
internal fun Talk.isOpen(u: Unfinished) {
    memory = memory.copy(unfinished = memory.unfinished.filter { it.wish.taskId != u.wish.taskId } + u)
}

internal fun goingOn(t: Task, u: Unfinished): RunWish = u.wish.copy(from = GoingOn.from(t, u))

/** There is nothing left to do. Whoever wants to send it to everybody once more has to say so. */
private fun Talk.askAgain(t: Task, u: Unfinished) {
    val unsure = maybeSent(t, u.unsure)
    // Right after a crash this was said a moment ago.
    val isSaid = all(here).lastOrNull()?.takeIf { it.at == now }?.body.let { it is Body.Said && it.words == unsure }
    if (u.unsure.isNotEmpty() && !isSaid) say(unsure)
    say(Text.NOTHING_LEFT, Arg.Name(t.name), choices = listOf(choice(Text.FROM_START, Act.StartOver(t.id)), choice(Text.CANCEL, Act.Nothing)))
}

/** "From the start" sends it to them again, so they are named, unless that has just been said. */
private fun Talk.whoHasIt(t: Task, u: Unfinished) {
    val names = names(t, u.wish.sent - u.unsure).orEmpty()
    val said = all(here).filter { now - it.at in 0 until Talk.PAUSE_MILLIS }.mapNotNull { (it.body as? Body.Said)?.words }
    if (names.isNotEmpty() && Words(Text.SENT_ALREADY, Arg.Names(names)) !in said) say(Text.GOT_TODAY, Arg.Names(names))
    if (u.unsure.isNotEmpty() && maybeSent(t, u.unsure) !in said) say(maybeSent(t, u.unsure))
}

/** Some of them got it today, and the others didn't yet. */
internal fun Talk.offerRest(t: Task) {
    val u = unfinished(t.id) ?: return
    if (canGoOn(t) || u.unsure.isNotEmpty()) whoGotIt(t, u.wish.sent, u.unsure, listOfNotNull(choice(Text.GO_ON, Act.GoOn(t.id)).takeIf { canGoOn(t) }))
}

/** There is still something to do. */
internal fun Talk.canGoOn(t: Task): Boolean = unfinished(t.id)?.let { !GoingOn.isOver(t, it) } == true

internal fun Talk.goOn(taskId: String) {
    val t = task(taskId) ?: return gone()
    val u = unfinished(t.id)
    if (u != null) return want(if (canGoOn(t)) goingOn(t, u) else RunWish(t.id))
    outdated()
    stripes(listOf(t))
}

/** The user knows that it goes out again. As long as nothing has gone out, what he got before still counts. */
internal fun Talk.startOver(taskId: String) = want(RunWish(taskId, again = true))

/** To say the same once more. */
internal val RunWish.act: Act get() = if (again) Act.StartOver(taskId) else Act.Run(taskId)

// ---- How it ended ---------------------------------------------------------------------------------------------------

internal fun Talk.ran(request: RunRequest, r: RunResult) {
    val errand = memory.errand
    val id = request.task.id
    world.far?.takeIf { it.taskId == id }?.let(::isDone)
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
    val began = memory.begun?.takeIf { run != null }?.moment ?: world.moment.let { Moment(it.clock - r.millis, it.sinceBoot - r.millis, it.boot) }
    talkAbout(t)
    memory = memory.copy(topic = t.id.takeUnless { wish.counted })
    // The clock may have been changed during the run.
    val start = began.clock.takeIf { it <= now && now - it < LONGEST_RUN } ?: (now - r.millis)
    val past = Past(began, start, now, isFirst = run?.first ?: !t.hasRun)
    val problem = (r as? RunResult.Failed)?.takeIf { it.reason == FailReason.CANT_START }?.let { it.problem ?: StartProblem.BUSY }
    if (problem != null) {
        cantStart(t, problem, wish.act, wish)
        // It will be like that tomorrow too, so it belongs into a report.
        if (problem == StartProblem.NOT_INSTALLED || problem == StartProblem.CHANGED_APP) remember(record(t, r, past, 0))
        return next()
    }
    // Nobody runs something again that went wrong, without a word about it.
    val again = hasWorked(t)
    val last = if (r is RunResult.Done) null else t.counted.getOrNull(r.at)
    memory = memory.copy(ended = last?.let { Ended(id, it.step.id, now, t.whom(it)) })
    val unsure = (if (wish.again) emptySet() else unfinished(id)?.unsure.orEmpty()).filterTo(LinkedHashSet()) { it in r.sent }
    // Whether the last press sent the sticker or only opened them all can't be told. So nobody says that it was sent.
    if (r !is RunResult.Done) unsure += Served.unsure(t.counted, r.sent, WordHash(t.salt))
    keepBooks(t, wish, r, past, unsure)
    if (!isNamedAbove(t, wish.counted)) stripes(listOf(t))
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
            stopped(t, wish, r, unsure)
            // Whoever pressed Stop is busy with something else now.
            if (r.reason == StopReason.NO_ANSWER || r.reason == StopReason.NO_PRESS) mustBeSeen = true
        }

        is RunResult.Failed -> {
            failed(t, wish, r, unsure)
            mustBeSeen = true
        }
    }
    // Somebody didn't get what he was meant to get.
    if (r.notes.any { it !is RunNote.Already }) mustBeSeen = true
    askCosts(id)
    next()
}

/**
 * When a run was.
 * @property began for counting tokens.
 * @property start by the clock of the phone, like [end].
 * @property isFirst it was a try that costs nothing.
 */
internal class Past(val began: Moment, val start: Long, val end: Long, val isFirst: Boolean)

/**
 * Writes down what it cost and what is left to do.
 * @param unsure of whatever went out: nobody knows whether this really did.
 */
internal fun Talk.keepBooks(t: Task, wish: RunWish, r: RunResult, past: Past, unsure: Set<String>) {
    val isFree = r is RunResult.Failed || past.isFirst
    tokens = if (isFree) Tokens.anchored(tokens, world.moment) else Tokens.spend(tokens, past.began, r.steps)
    remember(record(t, r, past, if (isFree) 0 else r.steps))
    val end = End(past.end, "${dayOf(past.end)}", past.began.boot)
    val earlier = cutOff(t.id)?.ends.orEmpty().filter { it.day != end.day || it.boot != end.boot }
    val rest = Unfinished(wish.copy(sent = r.sent, counted = false, again = false), maxOf(r.at, wish.from), end.at, end.day, unsure, end.boot, earlier)
    // Everybody can have got it without the run coming to its last step.
    val isOver = r is RunResult.Done || r.sent.isNotEmpty() && GoingOn.isOver(t, rest)
    if (isOver) tookCare(t, past.start)
    closeOffers(t.id)
    // He wanted everybody to get it once more, but nothing went out. So whatever they got before still counts.
    if (wish.again && !isOver && r.sent.isEmpty() && unfinished(t.id) != null) return
    memory = memory.copy(unfinished = memory.unfinished.filter { it.wish.taskId != t.id })
    // Even if nothing went out: the user may send the first one by hand when he repairs the step at which it ended. And even
    // if nothing is left to do: whoever hears that it stopped at the last step may press it again, and only wants that one.
    if (r !is RunResult.Done || unsure.isNotEmpty()) isOpen(rest)
}

/** It went through once, with the steps it has now. Nobody knows that if they were changed while the clock was wrong. */
private fun Talk.hasWorked(t: Task): Boolean = runs.any { it.taskId == t.id && it.how == RunEnd.DONE && (it.start >= t.changed || isAhead(t.changed)) }

private fun record(t: Task, r: RunResult, past: Past, cost: Int): RunRecord {
    val (how, why) = when (r) {
        is RunResult.Done -> RunEnd.DONE to null
        is RunResult.Stopped -> RunEnd.STOPPED to r.reason.name
        is RunResult.Failed -> RunEnd.FAILED to (r.problem?.name ?: r.reason.name)
    }
    return RunRecord(t.id, past.start, past.end, how, r.steps, cost, why)
}

private val RunResult.at: Int get() = when (this) {
    is RunResult.Done -> steps
    is RunResult.Stopped -> at
    is RunResult.Failed -> at
}

/**
 * Does the last thing in the chat say already which task this is about? What was said yesterday doesn't.
 * @param byClock then it isn't what the user has typed for.
 */
private fun Talk.isNamedAbove(t: Task, byClock: Boolean): Boolean {
    for (m in messages.asReversed()) {
        if (abs(now - m.at) >= Talk.PAUSE_MILLIS) return false
        when (val b = m.body) {
            is Body.Stripes -> return b.tasks.singleOrNull()?.id == t.id
            is Body.Steps -> return b.taskId == t.id
            is Body.Wrote -> if (!byClock) return true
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
    all.filterIsInstance<RunNote.NoChange>().map { it.step }.distinctBy { it.id }.take(MOST_NOTES).forEach { s ->
        val at = t.counted.indexOfFirst { it.step.id == s.id }
        s.called?.let { say(Text.NO_CHANGE, Arg.Name(it)) } ?: if (at >= 0) say(Text.NO_CHANGE_STEP, Arg.Number(at + 1)) else Unit
    }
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
    val blocked = all.filterIsInstance<RunNote.Blocked>().map { it.name }.distinct()
    if (blocked.isNotEmpty()) say(Text.CANT_WRITE, Arg.Names(blocked))
    val had = all.filterIsInstance<RunNote.HasIt>().map { it.name }.distinct()
    if (had.isNotEmpty()) say(Text.HAS_IT, Arg.Names(had))
    val lost = all.filterIsInstance<RunNote.NotSent>().map { it.name }.distinct()
    if (lost.isNotEmpty()) say(Text.NOT_SENT, Arg.Names(lost))
    val (unsure, late) = all.filterIsInstance<RunNote.Waiting>().partition { it.isUnsure }
    val waiting = late.map { it.name }.distinct() - lost.toSet()
    if (waiting.isNotEmpty()) say(Text.NOT_SENT_YET, Arg.Names(waiting))
    val open = unsure.map { it.name }.distinct() - lost.toSet() - waiting.toSet()
    if (open.isNotEmpty()) say(Text.MAYBE_NOT_SENT, Arg.Names(open))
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

private fun Talk.stopped(t: Task, wish: RunWish, r: RunResult.Stopped, unsure: Set<String>) {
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
    howToGoOn(t, words, r.sent, unsure, wish.act.takeUnless { early }, more)
}

private fun Talk.failed(t: Task, wish: RunWish, r: RunResult.Failed, unsure: Set<String>) {
    val n = Arg.Number(r.at + 1)
    val step = r.step ?: t.counted.getOrNull(r.at)?.step
    val name = step?.called
    val words = when (r.reason) {
        FailReason.NOT_OPENED -> name?.let { Words(Text.NOT_OPENED, Arg.Name(it)) }
        FailReason.WRONG_CHAT -> (step?.person?.takeIf { it != Step.THE_ROW } ?: name)?.let { Words(Text.STOPPED_WRONG_CHAT, Arg.Name(it)) }
        FailReason.DANGER -> Words(Text.STOPPED_DANGER, n)
        FailReason.OFF_LIMITS -> Words(Text.STOPPED_BANK, n)
        FailReason.HIDDEN -> Words(Text.STOPPED_HIDDEN, n)
        FailReason.NOBODY -> Words(Text.NOBODY_GOT_IT)
        FailReason.NOT_FOUND, FailReason.CANT_START -> name?.let { Words(Text.STOPPED_AT, n, Arg.Name(it)) }
    } ?: Words(Text.STOPPED_AT_NAMELESS, n)
    // It ended there because of that, and once is enough.
    val said = words.args.takeIf { words.text == Text.STOPPED_WRONG_CHAT }.orEmpty()
    notes(t, r.notes.filterNot { it is RunNote.WrongChat && Arg.Name(it.name) in said })
    // Showing a step again doesn't help against a rule.
    val canHelp = r.reason == FailReason.NOT_FOUND || r.reason == FailReason.WRONG_CHAT
    howToGoOn(t, words, r.sent, unsure, wish.act, if (canHelp) showAgain(t, r.at) else null)
}

/** Offers to show the step again at which a run ended. */
internal fun showAgain(t: Task, at: Int): Choice? =
    t.counted.getOrNull(at)?.step?.takeIf(Notes::canShowAgain)?.let { choice(Text.SHOW_STEP_AGAIN, Act.ShowAgain(t.id, it.id), Arg.Number(at + 1)) }

/** @param again null when nothing was done, so there is nothing to do again. */
private fun Talk.howToGoOn(t: Task, words: Words, sent: Set<String>, unsure: Set<String>, again: Act?, more: Choice?) {
    // Once more from the beginning would send it to everybody again.
    if (sent.isEmpty()) return say(words, if (again == null) emptyList() else listOfNotNull(choice(Text.TRY_AGAIN, again), more))
    say(words)
    whoGotIt(t, sent, unsure, listOfNotNull(choice(Text.GO_ON, Act.GoOn(t.id)).takeIf { canGoOn(t) }, more))
}

/** @param unsure of whatever was [sent]: nobody knows whether this really went out. */
internal fun Talk.whoGotIt(t: Task, sent: Set<String>, unsure: Set<String>, choices: List<Choice>) {
    val sure = names(t, sent - unsure)
    // Whoever got only the first of two messages for sure stands in the second sentence.
    val names = sure?.minus(names(t, unsure).orEmpty().toSet())
    val first = when {
        names == null || names.isEmpty() && unsure.isEmpty() -> Words(Text.SENT_PART)
        names.isEmpty() -> null
        else -> Words(Text.SENT_ALREADY, Arg.Names(names))
    }
    if (unsure.isEmpty()) return say(first ?: Words(Text.SENT_PART), choices)
    if (first != null) say(first)
    say(maybeSent(t, unsure), choices)
}

/** The user has to look there himself. */
private fun maybeSent(t: Task, unsure: Set<String>): Words {
    val names = names(t, unsure).orEmpty()
    return if (names.isEmpty()) Words(Text.MAYBE_SENT_NAMELESS) else Words(Text.MAYBE_SENT, Arg.Names(names))
}

/** Who got these. Null when that isn't clear for one of them. */
private fun names(t: Task, keys: Set<String>): List<String>? =
    t.flat.filter { it.key in keys }.map { t.whom(it) ?: return null }.distinct()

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
