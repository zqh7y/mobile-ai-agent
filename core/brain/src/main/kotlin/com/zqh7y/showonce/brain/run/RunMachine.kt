package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.After
import com.zqh7y.showonce.brain.Aftermath
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.BrainConfig
import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Learner
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.Move
import com.zqh7y.showonce.brain.Patience
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.brain.Seeker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason

/**
 * Decides what happens during a run. The table is in `docs/run-machine.md`. It never touches the phone: it
 * gets events and answers with effects, so whole runs can be tested on the PC.
 */
class RunMachine(config: BrainConfig = BrainConfig(), private val patience: Patience = Patience()) {
    var state: RunState = RunState.Idle
        private set
    var task: Task? = null
        private set

    /** Where the current step stands in [Task.steps]. For the line that is drawn while it runs. */
    val stepIndex: Int get() = steps.getOrNull(index())?.step?.id.let { id -> task?.steps?.indexOfFirst { it.id == id } ?: 0 }

    /** How much went out until now, also in the run before that this one goes on with. */
    val outCount: Int get() = sent.size

    /**
     * To be written down before something goes out, and whenever something did. Should the app be ended a moment later,
     * somebody may get nothing, but nobody gets anything twice.
     * @param now with the step that is about to be done
     */
    fun soFar(at: Long, now: Boolean): SoFar? {
        val t = task ?: return null
        val i = index()
        val key = steps.getOrNull(i)?.takeIf { now && it.step.once }?.key
        return SoFar(t.id, i, done + if (now) 1 else 0, at - startedAt, sent + setOfNotNull(key))
    }

    private val finder = Finder(config)
    private var hash = WordHash("")
    private var aftermath = Aftermath(hash)
    private var steps: List<FlatStep> = emptyList()
    private var sometimes: List<Step> = emptyList()
    private var speed = Speed.NORMAL
    private var from = 0
    private var until = Int.MAX_VALUE
    private var noTouch: Set<String> = emptySet()
    private var texts: Map<String, String> = emptyMap()

    private var startedAt = 0L
    private var stateSince = 0L
    private var done = 0
    private val sent = LinkedHashSet<String>()
    private val notes = ArrayList<RunNote>()

    // The step that is being done.
    private var seeker: Seeker? = null
    private var before: Look? = null
    private var node: Int? = null
    private var byFinger = false
    private var usedMark: Int? = null
    private var secondTry = false
    private var refusals = 0

    /** The button refused our press, so a finger is trying it. */
    private var refused = false

    /** We pressed it, nothing changed, and the user said that it didn't work. */
    private var doubted = false
    private var popups = 0
    private var acting = false
    private var saidSlow = false
    private var replaceText = false
    private var chosen: Chosen? = null
    private var turnBlocksStep = false

    /** The page the machine saw last. */
    private var last: Look? = null

    /** When the button was pressed that a question is about. */
    private var pressedAt = 0L

    /** The user had his finger on this page, and the step was still to do. */
    private var touchedOn: Look? = null

    /** What happened since the question. */
    private var askedOn: Look? = null
    private var finger = false
    private var missedAt = -1L
    private var sign: Sign? = null
    private var signSince = 0L
    private var pageSaidNo = false

    /** So often a question of this step went away without an answer. */
    private var unasked = 0

    /** Who is in the row that was pressed last. */
    private var row: String? = null
    private val ownTexts = HashSet<String>()

    /** People whose chat was already opened a second time because the first one was wrong. */
    private val retried = HashSet<String>()

    private class Chosen(val name: String?, val box: com.zqh7y.showonce.model.Box, val at: Look, val node: Int)

    fun on(e: RunEvent): List<RunEffect> {
        val s = state
        return when (e) {
            is RunEvent.Start -> if (s == RunState.Idle) start(e) else emptyList()

            is RunEvent.Stop -> if (s == RunState.Idle) emptyList() else stopped(e.reason, e.now)

            is RunEvent.Checked -> if (s == RunState.Checking) checked(e.problem) else emptyList()

            is RunEvent.Texts -> if (s == RunState.AskingTexts) {
                texts = e.values
                ready()
            } else {
                emptyList()
            }

            is RunEvent.Tick -> if (s is RunState.Countdown) count(s.left - 1) else emptyList()

            is RunEvent.Looked -> looked(s, e.look, e.now)

            is RunEvent.Acted -> acted(s, e.how, e.now)

            is RunEvent.Chosen -> if (s is RunState.Asking) chosen(s, e.number, e.now) else emptyList()

            is RunEvent.UserPressed -> userPressed(s, e)

            is RunEvent.Missed -> if (s is RunState.Asking) missed(s, e.now) else emptyList()

            is RunEvent.Answered -> if (s is RunState.Asking) answered(s, e.yes, e.now) else emptyList()

            is RunEvent.Touched -> {
                finger = true
                if (s is RunState.Finding || s is RunState.Pressing || s is RunState.Verifying) pause(s, e.now) else emptyList()
            }

            is RunEvent.GoOn -> goOn(s, e.now)
        }
    }

    // ---- Before the first step --------------------------------------------------------------------------------------

    private fun start(e: RunEvent.Start): List<RunEffect> {
        task = e.task
        hash = WordHash(e.task.salt)
        aftermath = Aftermath(hash)
        speed = if (!e.task.hasRun || e.task.careful) Speed.CAREFUL else e.speed
        from = e.from
        until = e.until
        noTouch = e.noTouch
        startedAt = e.now
        stateSince = e.now
        done = 0
        sent.clear()
        sent += e.sent
        notes.clear()
        last = null
        touchedOn = null
        unasked = 0
        retried.clear()
        leaving = null
        texts = emptyMap()
        row = null
        spread(e.task)
        // The app can write these again, so nobody loses them.
        ownTexts.clear()
        steps.mapNotNullTo(ownTexts) { it.step.values.text?.let(Clean::text) }
        served = steps.filter { it.member != null && it.step.once }.groupBy { it.step.group to it.member }.filterValues { l -> l.all { it.key in sent } }.keys
        state = RunState.Checking
        return listOf(RunEffect.CheckStart)
    }

    private fun spread(t: Task) {
        val all = t.flat
        steps = all.filterNot { it.step.sometimes }
        sometimes = all.filter { it.step.sometimes }.map { it.step }
    }

    private fun checked(problem: StartProblem?): List<RunEffect> {
        if (problem != null) return finish(RunResult.Failed(FailReason.CANT_START, problem, 0, null, 0, emptyList(), 0, sent.toSet()))
        val ask = steps.filter { it.step.kind == StepKind.TYPE && it.step.values.askText }.distinctBy { it.step.id }
        if (ask.isNotEmpty()) {
            state = RunState.AskingTexts
            return listOf(RunEffect.AskTexts(ask))
        }
        return ready()
    }

    private fun ready(): List<RunEffect> = if (task?.warnBeforeRun == true) count(COUNT_FROM) else goTo(from, startedAt)

    private fun count(left: Int): List<RunEffect> {
        if (left <= 0) return goTo(from, stateSince)
        state = RunState.Countdown(left)
        return listOf(RunEffect.Count(left))
    }

    // ---- Going through the steps ------------------------------------------------------------------------------------

    /** This person is left out. Only the way out of the open chat is still done. */
    private var leaving: FlatStep? = null

    /** People who got everything in an earlier run today. Their chats aren't even opened. */
    private var served: Set<Pair<String?, Int?>> = emptySet()

    private fun goTo(i: Int, now: Long): List<RunEffect> {
        val old = index()
        var k = i
        while (k < steps.size && isLeftOut(k)) k++
        if (k >= steps.size || k >= until) return finish(RunResult.Done(done, notes.toList(), now - startedAt, sent.toSet()))
        if (k != old) {
            touchedOn = null
            unasked = 0
        }
        seeker = null
        before = null
        node = null
        byFinger = steps[k].step.byFinger
        usedMark = null
        secondTry = false
        doubted = false
        refusals = 0
        refused = false
        popups = 0
        acting = false
        saidSlow = false
        replaceText = false
        chosen = null
        state = RunState.Finding(k)
        stateSince = now
        return listOf(RunEffect.Progress(k + 1, steps.size), RunEffect.LookIn(0))
    }

    private fun isLeftOut(k: Int): Boolean {
        val s = steps[k]
        // Never twice: what already went out is left out, whatever else happened.
        if (s.step.once && s.key in sent) return true
        val l = leaving
        if (l != null) {
            if (isSamePerson(s, l)) return !isWayOut(k)
            leaving = null
        }
        return s.member != null && (s.step.group to s.member) in served
    }

    /** From here on nothing more is done for this person than to leave the chat. */
    private fun isWayOut(k: Int): Boolean = (k until steps.size).takeWhile { isSamePerson(steps[it], steps[k]) }.all { steps[it].step.onlyLeaves }

    private fun isSamePerson(a: FlatStep, b: FlatStep): Boolean = a.member != null && a.member == b.member && a.step.group == b.step.group

    private fun next(now: Long): List<RunEffect> = goTo(index() + 1, now)

    private fun index(): Int = when (val s = state) {
        is RunState.Finding -> s.i

        is RunState.Pressing -> s.i

        is RunState.Verifying -> s.i

        is RunState.Asking -> s.i

        is RunState.YourTurn -> s.i

        is RunState.Paused -> when (val r = s.resume) {
            is RunState.Finding -> r.i
            is RunState.Pressing -> r.i
            is RunState.Verifying -> r.i
            else -> 0
        }

        else -> 0
    }

    /** The step with the asked text and the right person filled in. */
    private fun step(i: Int): Step {
        val s = steps[i].step
        var out = s
        if (s.kind == StepKind.TYPE) {
            texts[s.id]?.let { out = out.copy(values = out.values.copy(text = it)) }
            if (replaceText) out = out.copy(values = out.values.copy(intoEmpty = false))
        }
        if (s.person == Step.THE_ROW) out = out.copy(person = row)
        return out
    }

    private fun looked(s: RunState, look: Look, now: Long): List<RunEffect> {
        last = look
        return when (s) {
            is RunState.Finding -> if (acting) emptyList() else find(s.i, look, now)
            is RunState.Verifying -> verify(s.i, look, now)
            is RunState.YourTurn -> watchTurn(s, look, now)
            is RunState.Asking -> watchAnswer(s, look, now)
            else -> emptyList()
        }
    }

    private fun find(i: Int, look: Look, now: Long): List<RunEffect> {
        Guard.screen(look.screen, noTouch)?.let { return forbidden(i, it, null, look, now) }
        val step = step(i)
        chosen?.let { c -> pressChosen(i, step, c, look)?.let { return it } }
        when (step.kind) {
            StepKind.OPEN_APP -> return act(i, Action.Open(step.values.appPackage.orEmpty(), atStart = false), look, null, step)

            StepKind.HOME -> return act(i, Action.Home, look, null, step)

            StepKind.BACK -> return if (look.screen.keyboard != null) aside(Action.HideKeyboard, look) else act(i, Action.Back, look, null, step)

            StepKind.SWIPE, StepKind.PRESS_PLACE -> {
                if (look.screen.packageName != step.values.appPackage ||
                    look.isLoading && now - stateSince < patience.beforeGoingBack && step.kind == StepKind.SWIPE
                ) {
                    return if (now - stateSince > patience.shortest) ask(i, Question.Show(step), now) else listOf(RunEffect.LookIn(patience.slow))
                }
                val x = step.values.x ?: 0.5f
                val y = step.values.y ?: 0.5f
                val action = if (step.kind ==
                    StepKind.SWIPE
                ) {
                    Action.SwipeOver(step.values.swipe ?: com.zqh7y.showonce.model.Swipe.UP, x, y)
                } else {
                    Action.PressPlace(x, y)
                }
                return act(i, action, look, null, step)
            }

            else -> Unit
        }
        val k = seeker ?: Seeker(
            step,
            hash,
            sometimes,
            finder,
            patience,
            ownTexts,
            oneOfMany = steps[i].member != null,
            justOpened = steps.getOrNull(i - 1)?.step?.kind == StepKind.OPEN_APP,
        ).also { seeker = it }
        return follow(i, step, k.next(look, now), look, now)
    }

    private fun follow(i: Int, step: Step, m: Move, look: Look, now: Long): List<RunEffect> = when (m) {
        is Move.Wait -> {
            val say = m.slow && !saidSlow
            saidSlow = saidSlow || say
            listOfNotNull(if (say) RunEffect.StillLoading else null, RunEffect.LookIn(m.millis))
        }

        is Move.Press -> {
            usedMark = m.learned
            when {
                step.doer == Doer.USER -> yourTurn(i, step.values.yourTurn ?: YourTurnReason.CHOSEN, m.node, look, now, blocks = false)

                // He may have been quicker than we were.
                step.once && touchedOn?.let { aftermath.mayBeSent(it, look) } == true -> ask(i, Question.DidItWork(step, byUser = true), now)

                else -> press(i, step, m.node, look)
            }
        }

        is Move.Skip -> {
            notes += RunNote.Already(step)
            next(now)
        }

        is Move.Scroll -> aside(Action.Scroll(m.node, m.forward), look)

        is Move.HideKeyboard -> aside(Action.HideKeyboard, look)

        is Move.Back -> aside(Action.Back, look)

        is Move.Reopen -> aside(Action.Open(m.packageName, atStart = true), look)

        is Move.ClosePopup ->
            if (popups++ <
                MAX_POPUPS
            ) {
                aside(Action.Press(m.node, hold = false, byFinger = false), look, m.step)
            } else {
                ask(i, Question.Popup, now)
            }

        is Move.AskPopup -> ask(i, Question.Popup, now)

        is Move.AskWhich -> ask(i, Question.Which(step, m.nodes, look), now)

        is Move.AskShow -> if (step.doer ==
            Doer.USER
        ) {
            yourTurn(i, step.values.yourTurn ?: YourTurnReason.CHOSEN, null, look, now, blocks = false)
        } else {
            ask(i, Question.Show(step), now)
        }

        is Move.NobodyThere -> skipPerson(i, RunNote.Skipped(personOf(i) ?: step.mark?.row?.name.orEmpty()), now)

        is Move.WrongPerson -> wrongPerson(i, m.name, look, now)

        is Move.FieldInUse -> ask(i, Question.FieldInUse(step, m.node), now)

        is Move.Forbidden -> forbidden(i, m.rule, m.node, look, now)
    }

    /** Something that isn't a step: scrolling, closing a pop-up, going back. */
    private fun aside(action: Action, look: Look, step: Step? = null): List<RunEffect> {
        acting = true
        return listOf(RunEffect.Act(action, look, step))
    }

    private fun press(i: Int, step: Step, n: Int, look: Look): List<RunEffect> {
        node = n
        val action = when (step.kind) {
            StepKind.TYPE -> {
                val text = step.values.text.orEmpty()
                ownTexts += Clean.text(text)
                Action.Write(n, text)
            }

            StepKind.ENTER -> Action.Enter(n)

            else -> Action.Press(n, hold = step.kind == StepKind.HOLD, byFinger = byFinger || !canPress(look, n, step))
        }
        if (step.kind ==
            StepKind.PICK_IN_LIST
        ) {
            row = look.rowOf(n)?.let { (list, r) -> look.rows(list).firstOrNull { it.node == r }?.name } ?: look.face(n).name
        }
        return act(i, action, look, n, step)
    }

    /** Things that never said they can be pressed only react to a finger. */
    private fun canPress(look: Look, n: Int, step: Step): Boolean =
        look.screen.upwards(n).any { look.screen.nodes[it].let { x -> if (step.kind == StepKind.HOLD) x.longClickable else x.clickable } }

    private fun act(i: Int, action: Action, look: Look, n: Int?, step: Step): List<RunEffect> {
        before = look
        node = n
        state = RunState.Pressing(i)
        return listOf(RunEffect.Act(action, look, step, if (n == null && action !is Action.PressPlace) 0 else speed.ringMillis))
    }

    private fun acted(s: RunState, how: Outcome, now: Long): List<RunEffect> {
        if (s is RunState.Finding && acting) {
            acting = false
            return if (how == Outcome.CANCELLED) pause(s, now) else listOf(RunEffect.LookIn(patience.fast))
        }
        if (s is RunState.Paused && s.resume is RunState.Pressing && mayBeOut(how, step(s.resume.i))) {
            // The user touched the screen while the press was on its way. It happened all the same.
            val i = s.resume.i
            if (steps[i].step.once) sent += steps[i].key
            state = RunState.Paused(RunState.Verifying(i))
            return emptyList()
        }
        if (s !is RunState.Pressing) return emptyList()
        val i = s.i
        val step = step(i)
        if (mayBeOut(how, step)) {
            if (step.once) sent += steps[i].key
            state = RunState.Verifying(i)
            stateSince = now
            return listOf(RunEffect.LookIn(patience.fast))
        }
        return when (how) {
            Outcome.CANCELLED -> pause(RunState.Finding(i), now)

            Outcome.CHANGED -> {
                // The page moved in the last moment. Look again, as if nothing had happened.
                seeker = null
                state = RunState.Finding(i)
                if (++refusals > MAX_REFUSALS) ask(i, Question.Show(step), now) else listOf(RunEffect.LookIn(patience.fast))
            }

            else -> when {
                step.kind == StepKind.OPEN_APP -> failed(FailReason.NOT_OPENED, i, now)

                step.kind == StepKind.TYPE || step.kind == StepKind.ENTER -> yourTurn(i, YourTurnReason.KEYBOARD, node, before, now, blocks = false)

                !byFinger -> {
                    refused = true
                    byFinger = true
                    seeker = null
                    state = RunState.Finding(i)
                    listOf(RunEffect.LookIn(patience.fast))
                }

                else -> ask(i, Question.Show(step), now)
            }
        }
    }

    /**
     * Was it pressed, or can nobody be sure that it wasn't? Then only the page can tell, and never a second press. An app
     * can say "no" and still send, so for a message even a "no" isn't sure enough.
     */
    private fun mayBeOut(how: Outcome, step: Step): Boolean = when (how) {
        Outcome.DONE -> true

        Outcome.UNSURE -> step.kind != StepKind.OPEN_APP

        // Older phones have no Enter key for us. That "no" is a sure one.
        Outcome.REFUSED -> step.once && step.kind != StepKind.OPEN_APP && step.kind != StepKind.ENTER && !byFinger

        Outcome.CHANGED, Outcome.CANCELLED -> false
    }

    // ---- After the press --------------------------------------------------------------------------------------------

    private fun verify(i: Int, look: Look, now: Long): List<RunEffect> {
        Guard.screen(look.screen, noTouch)?.let { return forbidden(i, it, null, look, now) }
        val step = step(i)
        val since = now - stateSince
        val old = before ?: return next(now)
        return when (aftermath.check(step, old, node, look, since)) {
            After.FINE -> worked(i, step, since, now)
            After.WAIT -> listOf(RunEffect.LookIn(if (since < patience.fastFor) patience.fast else patience.slow))
            After.NOTHING -> nothingHappened(i, step, look, now, since)
            After.FAILED -> ask(i, Question.DidItWork(step), now).also { pageSaidNo = true }
        }
    }

    /** The expected thing happened, so long after the press. */
    private fun worked(i: Int, step: Step, since: Long, now: Long): List<RunEffect> {
        if (step.doer == Doer.APP) done++
        val t = task
        // Our press did nothing, and then the finger did it at once.
        val finger = byFinger && !step.byFinger && (refused || secondTry && since < AT_ONCE)
        val better = t?.let { Learner.worked(it, steps[i], usedMark, now) }?.let { if (finger) Learner.needsFinger(it, steps[i]) else it }
        val save = if (better != null && better != t) save(better) else emptyList()
        return save + next(now)
    }

    private fun nothingHappened(i: Int, step: Step, look: Look, now: Long, since: Long): List<RunEffect> {
        if (step.kind == StepKind.OPEN_APP) {
            val limit = (step.wait.shownMillis * 3).coerceIn(patience.shortest, patience.longest)
            if (look.screen.packageName in Guard.systemDialogs) return yourTurn(i, YourTurnReason.SYSTEM_DIALOG, null, look, now, blocks = true)
            if (since < limit) return listOf(RunEffect.LookIn(patience.slow))
            if (secondTry) return failed(FailReason.NOT_OPENED, i, now)
            secondTry = true
            return act(i, Action.Open(step.values.appPackage.orEmpty(), atStart = true), look, null, step)
        }
        if (step.kind == StepKind.BACK || step.kind == StepKind.HOME) return next(now)
        val typing = step.kind == StepKind.TYPE || step.kind == StepKind.ENTER
        if (typing && !step.once) return yourTurn(i, YourTurnReason.KEYBOARD, node, look, now, blocks = false)
        val opens = canRepeat(step)
        if (opens && !secondTry) {
            // Once more, the other way.
            secondTry = true
            byFinger = !byFinger
            seeker = null
            state = RunState.Finding(i)
            return listOf(RunEffect.LookIn(0))
        }
        if (opens && nextIsHere(i, look)) return next(now)
        val limit = if (look.isLoading && before?.isLoading == false) patience.longest else patience.shortest
        if (since < limit) {
            val say = !saidSlow
            saidSlow = true
            return listOfNotNull(if (say) RunEffect.StillLoading else null, RunEffect.LookIn(patience.slow))
        }
        pressedAt = stateSince
        return ask(i, if (opens) Question.Show(step) else Question.DidItWork(step), now)
    }

    /**
     * May it be pressed once more when nothing is to be seen? The first press may only be late, because the app asks its
     * server or the phone is busy. Then a second one would undo it ("Go online"), count twice or leave out a page ("Next").
     * Only what opens a page without this button can be pressed again without harm.
     */
    private fun canRepeat(step: Step): Boolean {
        val m = step.mark ?: return false
        val page = step.expected.screen ?: return false
        if (step.once || !step.expected.newScreen || m.after != null || step.kind !in opening) return false
        val stays = m.viewId?.let { hash.of(it) in page.ids } == true || hash.line(m.text ?: m.description)?.let { it in page.texts } == true
        return !stays
    }

    private fun nextIsHere(i: Int, look: Look): Boolean {
        val n = steps.getOrNull(i + 1) ?: return true
        return n.step.mark != null && finder.find(look, step(i + 1), hash) is Answer.Found
    }

    // ---- People -----------------------------------------------------------------------------------------------------

    private fun personOf(i: Int): String? {
        val f = steps[i]
        val m = f.member ?: return null
        return task?.groups?.firstOrNull { it.id == f.step.group }?.members?.getOrNull(m)?.name
    }

    /** Leaves out everything that is left for this person. */
    private fun skipPerson(i: Int, note: RunNote, now: Long): List<RunEffect> {
        val me = steps[i]
        if (me.member == null) return ask(i, Question.Show(step(i)), now)
        notes += note
        // Already inside the chat? Then the way back to the list has to be walked.
        val inside = (i - 1 downTo 0).takeWhile { isSamePerson(steps[it], me) }.any { steps[it].step.kind == StepKind.PICK_IN_LIST }
        if (inside) {
            leaving = me
            return goTo(i, now)
        }
        var k = i
        while (k < steps.size && isSamePerson(steps[k], me)) k++
        return goTo(k, now)
    }

    private fun wrongPerson(i: Int, name: String, look: Look, now: Long): List<RunEffect> {
        val pick = (i downTo 0).firstOrNull {
            steps[it].step.kind == StepKind.PICK_IN_LIST && steps[it].member == steps[i].member &&
                steps[it].step.group == steps[i].step.group
        }
        val somethingSent = pick != null && (pick..i).any { steps[it].key in sent }
        if (pick != null && !somethingSent && retried.add(steps[pick].key) && !look.writtenText(ownTexts)) {
            // Back to the list and into the right chat, once.
            goTo(pick, now)
            return aside(Action.Back, look)
        }
        if (steps[i].member != null) return skipPerson(i, RunNote.WrongChat(name), now)
        notes += RunNote.WrongChat(name)
        return failed(FailReason.WRONG_CHAT, i, now)
    }

    // ---- The user's part --------------------------------------------------------------------------------------------

    private fun ask(i: Int, q: Question, now: Long): List<RunEffect> {
        state = RunState.Asking(i, q)
        stateSince = now
        acting = false
        askedOn = last
        finger = false
        missedAt = -1
        sign = null
        pageSaidNo = false
        return listOf(RunEffect.Ask(q), RunEffect.LookIn(IDLE_LOOK))
    }

    /** What the page says while a question stands on the screen, and how long it has to say so. */
    private enum class Sign(val millis: Long) {
        /** The pop-up is gone. Whoever closed it tells us a moment later what he pressed, and then it can be learned. */
        FREE(1_500),

        /** The button is there at last. Whoever was asked to press it is about to do it now. */
        CAME(5_000),

        /** It is already the way the step wants it. */
        DONE(1_500),

        /** The next page is there, but nobody told what was pressed. */
        PERHAPS(1_500),

        /** Our own press did it after all. */
        WORKED(0),
    }

    /**
     * The page can answer a question, too. A finger may have been quicker than the question, or a window was gone before
     * it could tell what was pressed. And what was missing may come at last.
     */
    private fun watchAnswer(s: RunState.Asking, look: Look, now: Long): List<RunEffect> {
        if (now - stateSince > ANSWER_MILLIS) return stopped(StopReason.NO_ANSWER, now)
        val new = if (Guard.screen(look.screen, noTouch) == null) sign(s, look, now) else null
        if (new != sign) {
            sign = new
            signSince = now
        }
        val again = listOf(RunEffect.LookIn(IDLE_LOOK))
        if (new == null && missedAt in 0..now - MISSED_MILLIS) {
            missedAt = -1
            return listOf(RunEffect.MissedIt) + again
        }
        if (new == null || now - signSince < new.millis) return again
        return when (new) {
            Sign.FREE, Sign.CAME -> {
                unasked++
                RunEffect.GoesOn + goTo(s.i, now)
            }

            Sign.DONE -> {
                notes += RunNote.Already(step(s.i))
                RunEffect.GoesOn + next(now)
            }

            Sign.PERHAPS -> ask(s.i, Question.DidItWork(step(s.i), byUser = true), now)

            Sign.WORKED -> RunEffect.GoesOn + worked(s.i, step(s.i), now - pressedAt, now)
        }
    }

    private fun sign(s: RunState.Asking, look: Look, now: Long): Sign? {
        val step = step(s.i)
        val q = s.question
        val on = askedOn ?: return null
        if (q is Question.DidItWork) {
            val old = before ?: return null
            if (q.byUser || pageSaidNo) return null
            return Sign.WORKED.takeIf { aftermath.check(step, old, node, look, now - pressedAt) == After.FINE }
        }
        if (q is Question.FieldInUse || step.mark == null) return null
        val answer = finder.find(look, step, hash)
        if (q == Question.Popup) {
            val free = answer !is Answer.InTheWay && look.screen.packageName == on.screen.packageName
            return Sign.FREE.takeIf { free && unasked < MOST_UNASKED }
        }
        return when {
            answer == Answer.AlreadyDone -> if (step.once) Sign.PERHAPS else Sign.DONE

            !step.isTyping && step.doer == Doer.APP && ledOn(s.i, step, on, look) -> Sign.PERHAPS

            // Two alike buttons don't become one because one of them is out of sight.
            q !is Question.Show || finger || step.doer != Doer.APP || unasked >= MOST_UNASKED -> null

            answer is Answer.Found && finder.find(on, step, hash) is Answer.NotHereYet -> Sign.CAME

            else -> null
        }
    }

    /** The page after this step is here, and it isn't the one the question was asked on. */
    private fun ledOn(i: Int, step: Step, on: Look, look: Look): Boolean =
        aftermath.isThere(step, on, look) || step.expected.newScreen && i + 1 < steps.size && aftermath.isNewPage(on, look) && nextIsHere(i, look)

    private val Step.isTyping: Boolean get() = kind == StepKind.TYPE || kind == StepKind.ENTER

    /**
     * His finger pressed something, and nobody knows what. "Press it again" is only right where that does no harm. After
     * "Send" it would be a second message.
     */
    private fun missed(s: RunState.Asking, now: Long): List<RunEffect> {
        val step = step(s.i)
        finger = true
        return when (s.question) {
            is Question.Show, is Question.Which ->
                if (step.isTyping) listOf(RunEffect.MissedIt) else ask(s.i, Question.DidItWork(step, byUser = true), now)

            // Only if it is still there a moment later.
            Question.Popup -> emptyList<RunEffect>().also { missedAt = now }

            is Question.DidItWork, is Question.FieldInUse -> emptyList()
        }
    }

    private fun chosen(s: RunState.Asking, number: Int?, now: Long): List<RunEffect> {
        val q = s.question as? Question.Which ?: return emptyList()
        val n = number?.let { q.nodes.getOrNull(it) } ?: return ask(s.i, Question.Show(q.step), now)
        val save = learn(s.i, q.look, n, now)
        val c = Chosen(q.look.face(n).name, q.look.screen.nodes[n].box, q.look, n)
        val go = goTo(s.i, now)
        chosen = c
        return save + RunEffect.GoesOn + go
    }

    /** The user pointed at one of several. If it is still there, press exactly that one. */
    private fun pressChosen(i: Int, step: Step, c: Chosen, look: Look): List<RunEffect>? {
        chosen = null
        val n = look.screen.nodes.indices.firstOrNull { look.visible(it) && look.screen.nodes[it].box == c.box && look.face(it).name == c.name } ?: return null
        if (Guard.press(look, n) != null || !look.screen.nodes[n].enabled) return null
        return press(i, step, n, look)
    }

    private fun learn(i: Int, look: Look, n: Int, now: Long): List<RunEffect> {
        val t = task ?: return emptyList()
        val f = steps[i]
        // "The first in the list" doesn't get better by knowing today's first.
        if (f.step.values.byPosition || f.step.mark == null || Guard.press(look, n) != null) return emptyList()
        val mark = MarkMaker.mark(look, n, hash, f.step.mark?.signer)
        if (mark.packageName != f.step.mark?.packageName) return emptyList()
        return save(Learner.learn(t, f, mark, now))
    }

    private fun save(t: Task): List<RunEffect> {
        task = t
        spread(t)
        return listOf(RunEffect.Save(t))
    }

    private fun userPressed(s: RunState, e: RunEvent.UserPressed): List<RunEffect> {
        if (s is RunState.YourTurn) {
            val mine = s.node != null && before?.let { same(it, s.node, e.look, e.node) } == true
            return if (mine && !s.reason.isTyping) turnOver(s, e.now) else emptyList()
        }
        if (s !is RunState.Asking) return emptyList()
        val i = s.i
        val step = step(i)
        val rule = Guard.press(e.look, e.node)
        when (s.question) {
            Question.Popup -> {
                if (rule != null) return RunEffect.GoesOn + goTo(i, e.now)
                val t = task ?: return emptyList()
                val mark = MarkMaker.mark(e.look, e.node, hash)
                val new = Step("p${t.steps.count { it.sometimes } + 1}-${e.now}", StepKind.PRESS, mark)
                val save = save(Learner.popup(t, steps[i], new, e.now))
                return save + RunEffect.GoesOn + goTo(i, e.now)
            }

            is Question.Show, is Question.Which, is Question.DidItWork -> Unit

            is Question.FieldInUse -> return emptyList()
        }
        val field = e.look.screen.nodes[e.node].editable
        if (step.kind == StepKind.TYPE || step.kind == StepKind.ENTER) {
            // The right field was shown. The app still types itself.
            if (!field) return emptyList()
            return learn(i, e.look, e.node, e.now) + RunEffect.GoesOn + goTo(i, e.now)
        }
        val save = learn(i, e.look, e.node, e.now)
        if (step.kind == StepKind.SET_SWITCH) return save + RunEffect.GoesOn + goTo(i, e.now)
        // The user's press was the step.
        if (step.once) sent += steps[i].key
        if (step.kind == StepKind.PICK_IN_LIST) row = e.look.rowOf(e.node)?.let { (l, r) -> e.look.rows(l).firstOrNull { it.node == r }?.name }
        before = e.look
        node = e.node
        usedMark = null
        secondTry = true
        state = RunState.Verifying(i)
        stateSince = e.now
        return save + RunEffect.GoesOn + RunEffect.LookIn(patience.fast)
    }

    private operator fun RunEffect.plus(more: List<RunEffect>): List<RunEffect> = listOf(this) + more

    private fun same(a: Look, x: Int, b: Look, y: Int): Boolean {
        val m = a.screen.nodes[x]
        val n = b.screen.nodes[y]
        return m.role == n.role && m.viewId == n.viewId && a.face(x).name == b.face(y).name
    }

    private fun answered(s: RunState.Asking, yes: Boolean, now: Long): List<RunEffect> = when (s.question) {
        is Question.DidItWork -> if (s.question.byUser) {
            if (yes) {
                if (steps[s.i].step.once) sent += steps[s.i].key
                RunEffect.GoesOn + next(now)
            } else {
                // Then it is still to do, and it stays his. He says when he is ready.
                yourTurn(s.i, YourTurnReason.CHOSEN, null, null, now, blocks = false)
            }
        } else if (yes) {
            done++
            val f = steps[s.i].step
            val silent = !f.once && f.kind != StepKind.SET_SWITCH && !f.expected.newScreen && f.mark?.after == null
            val save = task?.takeIf { silent }?.let { save(Learner.showsNothing(it, steps[s.i])) }.orEmpty()
            save + RunEffect.GoesOn + next(now)
        } else {
            // It stays the user's: a second press by us could send it twice.
            doubted = true
            yourTurn(s.i, YourTurnReason.CHOSEN, node, before, now, blocks = false)
        }

        is Question.FieldInUse -> {
            val name = personOf(s.i)
            when {
                yes -> {
                    val go = goTo(s.i, now)
                    replaceText = true
                    RunEffect.GoesOn + go
                }

                name != null -> RunEffect.GoesOn + skipPerson(s.i, RunNote.Occupied(name), now)

                else -> stopped(StopReason.USER, now)
            }
        }

        else -> emptyList()
    }

    private val YourTurnReason.isTyping: Boolean get() = this == YourTurnReason.PASSWORD || this == YourTurnReason.CODE || this == YourTurnReason.KEYBOARD

    private fun forbidden(i: Int, rule: Rule, n: Int?, look: Look, now: Long): List<RunEffect> {
        val reason = rule.yourTurn
        if (reason != null) return yourTurn(i, reason, n, look, now, blocks = n == null)
        val why = when (rule) {
            Rule.EMERGENCY, Rule.HEALTH -> FailReason.DANGER
            Rule.HIDDEN_SCREEN -> FailReason.HIDDEN
            else -> FailReason.OFF_LIMITS
        }
        return failed(why, i, now)
    }

    /** [blocks]: a system question lies on top of the step. When it is gone, the step itself is still to do. */
    private fun yourTurn(i: Int, reason: YourTurnReason, n: Int?, look: Look?, now: Long, blocks: Boolean): List<RunEffect> {
        state = RunState.YourTurn(i, reason, n)
        stateSince = now
        before = look
        node = n
        turnBlocksStep = blocks
        return listOf(RunEffect.YourTurn(step(i), reason, n, look), RunEffect.LookIn(IDLE_LOOK))
    }

    private var goneSince = -1L

    private fun watchTurn(s: RunState.YourTurn, look: Look, now: Long): List<RunEffect> {
        if (now - stateSince > ANSWER_MILLIS) return stopped(StopReason.NO_PRESS, now)
        val again = listOf(RunEffect.LookIn(IDLE_LOOK))
        val old = before ?: return again
        if (s.node == null) {
            val dialogGone = look.screen.packageName !in Guard.systemDialogs && !look.hasSystemDialog &&
                look.screen.windows.none { it.packageName in Guard.systemDialogs }
            return if (turnBlocksStep && dialogGone) turnOver(s, now) else again
        }
        val here = look.screen.nodes.indices.firstOrNull { look.visible(it) && same(old, s.node, look, it) }
        if (here == null) {
            // The button is gone: the page went on. Give a flicker no chance.
            if (goneSince < 0) goneSince = now
            return if (now - goneSince >= GONE_MILLIS) turnOver(s, now) else listOf(RunEffect.LookIn(patience.fast))
        }
        goneSince = -1
        return again
    }

    private fun turnOver(s: RunState.YourTurn, now: Long): List<RunEffect> {
        goneSince = -1
        val step = steps[s.i].step
        if (step.once && !turnBlocksStep) sent += steps[s.i].key
        // Our own press did nothing here, but the finger of the user did.
        val save = task?.takeIf { doubted && !step.byFinger }?.let { save(Learner.needsFinger(it, steps[s.i])) }.orEmpty()
        return save + RunEffect.GoesOn + if (turnBlocksStep) goTo(s.i, now) else next(now)
    }

    // ---- Pause, stop, end -------------------------------------------------------------------------------------------

    private fun pause(s: RunState, now: Long): List<RunEffect> {
        if (s is RunState.Finding || s is RunState.Pressing) touchedOn = touchedOn ?: last
        state = RunState.Paused(s)
        stateSince = now
        acting = false
        return listOf(RunEffect.Paused)
    }

    private fun goOn(s: RunState, now: Long): List<RunEffect> {
        if (s is RunState.YourTurn) return turnOver(s, now)
        if (s !is RunState.Paused) return emptyList()
        val resume = s.resume
        if (resume is RunState.Verifying) {
            state = resume
            stateSince = now
            return listOf(RunEffect.GoesOn, RunEffect.LookIn(patience.fast))
        }
        return RunEffect.GoesOn + goTo(index(), now)
    }

    private fun stopped(why: StopReason, now: Long): List<RunEffect> =
        finish(RunResult.Stopped(why, index(), done, notes.toList(), now - startedAt, sent.toSet()))

    private fun failed(why: FailReason, i: Int, now: Long): List<RunEffect> =
        finish(RunResult.Failed(why, null, i, steps.getOrNull(i)?.step, done, notes.toList(), now - startedAt, sent.toSet()))

    private fun finish(r: RunResult): List<RunEffect> {
        state = RunState.Idle
        seeker = null
        before = null
        acting = false
        return listOf(RunEffect.Finish(r))
    }

    private companion object {
        const val COUNT_FROM = 3
        const val MAX_POPUPS = 5
        const val MAX_REFUSALS = 5
        const val IDLE_LOOK = 300L

        /** A question of the same step goes away by itself at most this often. */
        const val MOST_UNASKED = 3

        /** So long a pop-up has to be still there before "Press it again" is said. */
        const val MISSED_MILLIS = 700L
        const val GONE_MILLIS = 600L

        /** What happens so soon after a press comes from that press. */
        const val AT_ONCE = 1_000L

        /** Steps that can lead to another page. */
        val opening = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PICK_IN_LIST, StepKind.PICK_DATE)
        const val ANSWER_MILLIS = 120_000L
    }
}
