package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task

// The app or the phone died in the middle of a run or a show, so nobody ever said how it ended.

/**
 * Looks for a run that can't be going on any more. That comes first, whoever speaks first after a start: the user, the
 * clock or the service. Otherwise something new could begin and send to everybody again.
 * @param isNew the service has just come up, so nothing goes on.
 * @param isOpened the user has come back to the app. With the switch off nothing goes on either, and he hears it right away.
 */
internal fun Talk.findBroken(isNew: Boolean = false, isOpened: Boolean = false) {
    val e = memory.errand
    // Somebody can be faster than the service with telling that it is there. What he has begun goes on.
    val isAllNew = isNew && world.connected == null
    if (isAllNew) memory = memory.copy(noted = null)
    if (e != null && (isAllNew || isGone || isOpened && !world.on || e is Errand.Run && !isWorking)) {
        memory = memory.copy(errand = null)
        // It may be the second time in a row, and then the same words are news.
        isNews = true
        brokeOff(e)
    }
    // The last answers couldn't be saved or read, so the note knows more than we do.
    val far = note() ?: return
    if ((memory.errand as? Errand.Run)?.wish?.taskId != far.taskId) brokeOff(far.taskId, null, far)
}

private fun Talk.brokeOff(e: Errand) {
    when (e) {
        is Errand.Run -> brokeOff(e.wish.taskId, e, note()?.takeIf { it.taskId == e.wish.taskId })

        is Errand.New -> {
            go(e.from.takeIf(::isThere) ?: GENERAL)
            say(Text.SHOW_BROKE, choices = listOf(choice(Text.SHOW_NEW, Act.Show)))
        }

        is Errand.Change -> task(e.taskId)?.let {
            go(it)
            say(Text.CUT_OFF_CHANGE, choices = listOf(choice(Text.TRY_AGAIN, e.act)))
        }
    }
}

/**
 * Counts like a run that was stopped right there. The service writes down how far it is before anything goes out, so it is
 * known who got something. Only of the last one nobody can say it.
 * @param run null when not even its beginning is remembered.
 * @param far null when nothing went out.
 */
private fun Talk.brokeOff(taskId: String, run: Errand.Run?, far: SoFar?) {
    far?.let(::isDone)
    val t = task(taskId) ?: return
    go(t)
    // Whoever got it before gets it once more, if the user has said so.
    val before = if (run?.wish?.again == true) null else unfinished(t.id)
    val wish = run?.wish ?: before?.wish ?: RunWish(t.id)
    val last = far?.sent.orEmpty().lastOrNull { it !in wish.sent }
    val goOn = choice(Text.GO_ON, Act.GoOn(t.id))
    if (far == null || last == null) {
        if (run != null) nothingWentOut(t, wish, if (canGoOn(t) && !wish.again) goOn else choice(Text.TRY_AGAIN, wish.act))
        return
    }
    val sent = wish.sent + far.sent
    val unsure = before?.unsure.orEmpty() + last
    // Without its beginning it may have been today. Better one message too few than one too many.
    val began = memory.begun?.moment.takeIf { run != null }
    val start = began?.clock ?: (now - far.millis)
    val past = Past(began ?: world.moment, start, start + far.millis, isFirst = run?.first ?: !t.hasRun)
    keepBooks(t, wish, RunResult.Stopped(StopReason.SERVICE_GONE, far.at, far.steps, emptyList(), far.millis, sent), past, unsure)
    say(Text.CUT_SHORT, Arg.Name(t.name))
    val more = when {
        canGoOn(t) -> goOn

        // It was for nobody else. Whoever has looked there knows whether it has to go out once more.
        sent.size == 1 -> choice(Text.FROM_START, Act.StartOver(t.id))

        else -> null
    }
    whoGotIt(t, sent, unsure, listOfNotNull(more))
}

/** Doing it again is no risk, and what it cost nobody knows. */
private fun Talk.nothingWentOut(t: Task, wish: RunWish, again: Choice) {
    val began = memory.begun?.clock ?: now
    if (cutOff(t.id) == null) isOpen(Unfinished(wish.copy(counted = false, again = false), wish.from, began, "${dayOf(began)}", boot = memory.begun?.boot))
    closeOffers(t.id)
    say(Text.CUT_SHORT, Arg.Name(t.name), choices = listOf(again))
}
