package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.After
import com.zqh7y.showonce.brain.Aftermath
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Blocked
import com.zqh7y.showonce.brain.BrainConfig
import com.zqh7y.showonce.brain.CalendarPage
import com.zqh7y.showonce.brain.CalledToday
import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.FirstRows
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Hit
import com.zqh7y.showonce.brain.Label
import com.zqh7y.showonce.brain.LastPress
import com.zqh7y.showonce.brain.Learner
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.Meaning
import com.zqh7y.showonce.brain.MoneyApps
import com.zqh7y.showonce.brain.Move
import com.zqh7y.showonce.brain.NotHere
import com.zqh7y.showonce.brain.Numbers
import com.zqh7y.showonce.brain.PageTurner
import com.zqh7y.showonce.brain.Patience
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.Row
import com.zqh7y.showonce.brain.RowShape
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.brain.SameFriend
import com.zqh7y.showonce.brain.Seeker
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.brain.Served
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.Walk
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.isInWeb
import com.zqh7y.showonce.brain.mayGoOut
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.brain.onlyOpens
import com.zqh7y.showonce.brain.saysNothing
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import java.time.LocalDate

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
        val key = steps.getOrNull(i)?.takeIf { now && it.step.mayGoOut(hash) }?.key
        return SoFar(t.id, i, done + if (now) 1 else 0, at - startedAt, sent + setOfNotNull(key))
    }

    /** Then it is written down before it is done. */
    fun mayGoOut(e: RunEffect.Act): Boolean = state is RunState.Pressing && e.step?.mayGoOut(hash) == true

    private val finder = Finder(config)
    private var hash = WordHash("")
    private var aftermath = Aftermath(hash)
    private var steps: List<FlatStep> = emptyList()
    private var sometimes: List<Step> = emptyList()
    private var speed = Speed.NORMAL
    private var from = 0
    private var until = Int.MAX_VALUE
    private var noTouch: Set<String> = emptySet()
    private var money = MoneyApps()
    private var today: LocalDate? = null
    private var texts: Map<String, String> = emptyMap()

    private var startedAt = 0L
    private var stateSince = 0L
    private var done = 0
    private val sent = LinkedHashSet<String>()
    private val notes = ArrayList<RunNote>()

    // The step that is being done.
    private var seeker: Seeker? = null
    private var seen = Seeker.SeenNames()
    private var before: Look? = null

    /** The page before the last press of the step before this one. */
    private var cameFrom: Look? = null
    private var node: Int? = null
    private var byFinger = false
    private var usedMark: Int? = null
    private var secondTry = false

    /** The page before the first of two presses. */
    private var pressedOn: Look? = null
    private var refusals = 0

    /** The button refused our press, so a finger is trying it. */
    private var refused = false

    /** We pressed it, nothing changed, and the user said that it didn't work. */
    private var doubted = false
    private var popups = 0

    /** So often a keyboard was told to go before "back", and when. */
    private var hides = 0
    private var hidAt = 0L

    /** The first "back" only closed the keyboard. */
    private var backAgain = false
    private var acting = false
    private var saidSlow = false
    private var replaceText = false

    /** He wants it to go out, though the same words from today stand in the chat. */
    private var sendAgain = false

    /** He started it with the words "do it again". */
    private var mayRepeat = false

    /** The field that a question is about, when he pointed at it. */
    private var pointed: Chosen? = null
    private var chosen: Chosen? = null
    private var turnBlocksStep = false

    /** The page the machine saw last. */
    private var last: Look? = null

    /** When the button was pressed that a question is about. */
    private var pressedAt = 0L

    /** The user had his finger on this page, and the step was still to do. */
    private var touchedOn: Look? = null

    /** Did he send it himself? This lives longer than a step. */
    private val fingers = Fingers()

    /** What went out to somebody, and what the app says about it. */
    private val post = Post()

    /** Everything is done, and only the last message is still watched. */
    private var isSettling = false

    /** A finger came down while there was nothing to pause yet, or that was no answer. The next step doesn't begin without his yes. */
    private var mustPause = false

    /** What happened since the question. */
    private var askedOn: Look? = null
    private var finger = false
    private var missedAt = -1L
    private var sign: Sign? = null
    private var signSince = 0L
    private var pageSaidNo = false

    /** So often a question of this step went away without an answer. */
    private var unasked = 0

    /** The last step that the user was asked about. If it is a day, he turns the pages of the calendar himself from then on. */
    private var askedAt = -1

    /** The step he was asked to show, and first he went to another page. */
    private var ledAt = -1

    /** Who is in the row that was pressed last. */
    private var row: String? = null
    private val ownTexts = HashSet<String>()

    /** What stood in the fields when his turn began, or when they first came up in it. */
    private val stoodThere = HashMap<String, String>()

    /** Accounts that he was asked about in this run. */
    private val accounts = HashSet<Long>()

    /** People whose chat was already opened a second time because the first one was wrong. */
    private val retried = HashSet<String>()

    /** The button of a window that pops up was pressed, and nobody has seen yet that it is gone. */
    private class Closing(val look: Look, val node: Int, val at: Long)
    private var closing: Closing? = null

    /** While the run was paused, he pressed the button of this step himself. */
    private class HisPress(val i: Int, val look: Look)
    private var hisPress: HisPress? = null

    /** What else is chosen on the page where he has to press the button himself, because it isn't what was chosen in the show. */
    private var otherChoice: Set<Long>? = null

    private class Chosen(val at: Look, val node: Int)

    /** The lists of people that were looked through in this run, because somebody else may have the same name. */
    private val walks = HashMap<String, Walk>()

    /** Steps where he pointed at the right person himself. */
    private val pointedAt = HashSet<String>()

    /** Nothing in the chat behind these rows said that it is the right one. */
    private val inDoubt = HashSet<String>()

    /** The row that was pressed last to open somebody, and the page it was on. */
    private class Picked(val i: Int, val look: Look, val node: Int)
    private var picked: Picked? = null

    /** One friend stood there twice, and one of the two rows was pressed. */
    private var bothOf: String? = null

    /** He was asked for a button and pressed something. Until the page tells if that was only the way to it, this is kept. */
    private class Shown(val i: Int, val task: Task, val on: Look, val node: Int, val at: Long)
    private var shown: Shown? = null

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

            is RunEvent.Chosen -> if (s is RunState.Asking) saysYes { chosen(s, e.number, e.now) } else emptyList()

            is RunEvent.UserPressed -> userPressed(s, e)

            is RunEvent.Missed -> if (s is RunState.Asking) {
                missed(s, e.now)
            } else {
                // Only a finger that stopped the run can have pressed something. Whatever comes later is an old answer.
                if (s is RunState.Paused && s.isInStep) fingers.pressedIt()
                emptyList()
            }

            is RunEvent.Answered -> if (s is RunState.Asking) {
                // After a "no" the app may still say more about it, when he tries it once more.
                if (s.question is Question.DidItWork && e.yes) post.isSettled(s.i)
                saysYes { answered(s, e.yes, e.now) }
            } else {
                emptyList()
            }

            is RunEvent.Touched -> {
                finger = true
                if (e.onPage) touchedPage(s)
                // Everything is out, so the phone is his again.
                if (isSettling) return allDone(e.now)
                when (s) {
                    is RunState.Countdown, is RunState.Finding, is RunState.Pressing, is RunState.Verifying -> pause(s, e.now)

                    else -> {
                        mustPause = mustPause || when (s) {
                            RunState.Checking, RunState.AskingTexts -> true

                            // His finger is the answer, until the page has got it. Whatever comes after that is another one.
                            is RunState.Asking -> sign == Sign.FREE || sign == Sign.DONE

                            is RunState.YourTurn -> goneSince >= 0

                            else -> false
                        }
                        emptyList()
                    }
                }
            }

            is RunEvent.GoOn -> if (s is RunState.YourTurn || s is RunState.Paused) saysYes { goOn(s, e.now) } else emptyList()
        }
    }

    /** He pressed one of our own buttons. That is newer than every finger before it. */
    private fun saysYes(then: () -> List<RunEffect>): List<RunEffect> {
        mustPause = false
        return then()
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
        money = MoneyApps(e.isGame)
        today = e.today
        mayRepeat = e.again
        startedAt = e.now
        stateSince = e.now
        done = 0
        sent.clear()
        sent += e.sent
        notes.clear()
        last = null
        touchedOn = null
        mustPause = false
        fingers.forget()
        post.clear()
        isSettling = false
        unasked = 0
        retried.clear()
        accounts.clear()
        leaving = null
        texts = emptyMap()
        row = null
        before = null
        cameFrom = null
        closing = null
        hisPress = null
        askedAt = -1
        ledAt = -1
        walks.clear()
        pointedAt.clear()
        inDoubt.clear()
        picked = null
        bothOf = null
        shown = null
        spread(e.task)
        // The app can write these again, so nobody loses them.
        ownTexts.clear()
        wasHis = false
        steps.mapNotNullTo(ownTexts) { it.step.values.text?.let(Clean::text) }
        served = Served.of(steps, sent, hash)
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
        val ask = steps.filter { it.step.kind == StepKind.TYPE && it.step.doer == Doer.APP && it.step.values.askText }.distinctBy { it.step.id }
        if (ask.isNotEmpty()) {
            state = RunState.AskingTexts
            return listOf(RunEffect.AskTexts(ask))
        }
        return ready()
    }

    private fun ready(): List<RunEffect> {
        if (task?.warnBeforeRun != true) return goTo(from, startedAt)
        val count = count(COUNT_FROM)
        return if (mustPause) pause(state, startedAt) else count
    }

    private fun count(left: Int): List<RunEffect> {
        if (left <= 0) return goTo(from, stateSince)
        state = RunState.Countdown(left)
        return listOf(RunEffect.Count(left))
    }

    // ---- Going through the steps ------------------------------------------------------------------------------------

    /** This person is left out. Only the way out of the open chat is still done. */
    private var leaving: FlatStep? = null

    /** People who got everything in an earlier run today. Their chats aren't even opened. */
    private var served: Set<String> = emptySet()

    private fun goTo(i: Int, now: Long): List<RunEffect> {
        val old = index()
        var k = i
        while (k < steps.size && isLeftOut(k)) k++
        if (k >= steps.size || k >= until) return settle(now) ?: allDone(now)
        if (k != old) {
            seen = Seeker.SeenNames()
            touchedOn = null
            unasked = 0
        }
        seeker = null
        cameFrom = before ?: cameFrom
        before = null
        node = null
        byFinger = steps[k].step.byFinger
        usedMark = null
        secondTry = false
        pressedOn = null
        doubted = false
        refusals = 0
        refused = false
        popups = 0
        hides = 0
        backAgain = false
        acting = false
        saidSlow = false
        replaceText = false
        sendAgain = false
        pointed = null
        chosen = null
        state = RunState.Finding(k)
        stateSince = now
        val progress = RunEffect.Progress(k + 1, steps.size)
        return if (mustPause) progress + pause(state, now) else listOf(progress, RunEffect.LookIn(0))
    }

    /** The last look at the page isn't a part of the work, so it doesn't count for how long it took. */
    private fun allDone(now: Long): List<RunEffect> = if (gotNobody()) {
        failed(FailReason.NOBODY, steps.lastIndex, now)
    } else {
        finish(RunResult.Done(done, allNotes(), (if (isSettling) stateSince else now) - startedAt, sent.toSet()))
    }

    /** It was for several people, and every one of them was left out. Then it isn't done, whatever else worked. */
    private fun gotNobody(): Boolean {
        if (until != Int.MAX_VALUE || sent.isNotEmpty()) return false
        val people = steps.filter { it.member != null }.map { it.step.group to it.member }.distinct().size
        val without = notes.count { it is RunNote.Skipped || it is RunNote.WrongChat || it is RunNote.Occupied || it is RunNote.Blocked }
        return people > 0 && without == people
    }

    /** What was different, and who didn't get anything after all. */
    private fun allNotes(): List<RunNote> = notes + post.notes()

    /** Nobody would hear what becomes of the last message, so the page is watched for a few seconds more. */
    private fun settle(now: Long): List<RunEffect>? {
        val look = last ?: return null
        if (!post.isOpen(look, now)) return null
        state = RunState.Verifying(index())
        isSettling = true
        stateSince = now
        return listOf(RunEffect.LookIn(patience.fast))
    }

    /** Whom step [i] reaches: the name in the task and the one in the title. A photo can go to several at once. */
    private fun reached(i: Int): List<Set<String>> {
        val step = step(i)
        // Several were ticked, and one press sends it to all of them.
        val ticked = (i - 1 downTo 0).takeWhile { !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP }.map { steps[it].step }
            .filter { it.kind in ticking && it.person == null }
            // The page looks like a new one when the first of them is ticked and "Send" appears.
            .let { all -> all.filterIndexed { k, s -> !s.expected.newScreen || all.getOrNull(k - 1)?.let { !it.expected.newScreen } == true } }
            .mapNotNull { s -> s.mark?.row?.takeIf { it.whole }?.name }
        if (step.once && ticked.isNotEmpty()) return ticked.reversed().map { setOf(it) }
        val own = listOfNotNull(personOf(i), step.person, step.mark?.row?.name?.takeIf { step.person == null }).toSet()
        if (own.isNotEmpty()) return listOf(own)
        return (i - 1 downTo 0).takeWhile { !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP }
            .mapNotNull { k ->
                // The row of Anna, or the camera at the end of it.
                steps[k].step.takeIf { it.kind == StepKind.PICK_IN_LIST || it.mark?.row?.whole == false && it.expected.newScreen }
                    ?.let { if (it.values.byPosition) row else it.mark?.row?.name }
            }
            .reversed().map { setOf(it) }
    }

    /** What was typed for the person of step [i] since the last thing that went out. */
    private fun typedFor(i: Int): String? = (i - 1 downTo 0).takeWhile { !steps[it].step.once && steps[it].step.kind !in outOfRow }
        .firstOrNull { steps[it].step.kind == StepKind.TYPE }?.let { step(it).values.text }

    private fun isLeftOut(k: Int): Boolean {
        val s = steps[k]
        // Never twice: what already went out is left out, whatever else happened.
        if (s.step.once && s.key in sent) return true
        val l = leaving
        if (l != null) {
            if (isSamePerson(s, l)) return !isWayOut(k)
            leaving = null
        }
        return s.key in served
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
            else -> from
        }

        // Nothing is done yet. A run that goes on doesn't begin at the first step.
        else -> from
    }

    /** The step with the asked text, the right person and the day of today filled in. */
    private fun step(i: Int): Step {
        val s = steps[i].step
        var out = s
        if (s.kind == StepKind.TYPE) {
            texts[s.id]?.let { out = out.copy(values = out.values.copy(text = it)) }
            if (replaceText) out = out.copy(values = out.values.copy(intoEmpty = false))
        }
        if (s.person == Step.THE_ROW) out = out.copy(person = row)
        // "Anna 45" is called "Anna 46" today, and that row was pressed.
        row?.takeIf { s.person != null && s.person != Step.THE_ROW && CalledToday.isOnlyOtherNumber(it, s.person) }?.let { out = out.copy(person = it) }
        // "Always today": the day comes from the clock, never from the show.
        if (s.kind == StepKind.PICK_DATE && s.values.date == null) {
            out = out.copy(values = out.values.copy(date = today?.toString(), dateLabel = today?.dayOfMonth?.toString()))
        }
        return out
    }

    private fun looked(s: RunState, look: Look, now: Long): List<RunEffect> {
        last = look
        post.look(look, steps.getOrNull(index())?.let { step(index()).person }, now)
        if (wasHis) {
            // What he wrote when it was his turn belongs to the task.
            wasHis = false
            // But not a draft that was there before, or in a chat he only opened.
            fields(look).forEach { (k, text) -> if (text.isNotEmpty() && stoodThere[k].let { it != null && it != text }) ownTexts += text }
        } else if (s is RunState.YourTurn) {
            fields(look).forEach { (k, text) -> stoodThere.putIfAbsent(k, text) }
        }
        closing = closing?.takeIf { c -> look.screen.nodes.indices.any { look.visible(it) && same(c.look, c.node, look, it) } }
        return when (s) {
            is RunState.Finding -> if (acting) emptyList() else find(s.i, look, now)
            is RunState.Verifying -> verify(s.i, look, now)
            is RunState.YourTurn -> watchTurn(s, look, now)
            is RunState.Asking -> watchAnswer(s, look, now)
            else -> emptyList()
        }
    }

    /** What stands in the fields, by the page and the name of the field. */
    private fun fields(look: Look): Map<String, String> {
        val page = "${look.screen.title}/${Persons.leftOpen(look)}"
        return look.screen.nodes.indices.filter { look.screen.nodes[it].let { n -> n.editable && !n.password } && look.visible(it) }.withIndex()
            .associate { (k, i) ->
                val n = look.screen.nodes[i]
                "$page/${n.viewId ?: look.face(i).hint ?: k}" to Clean.text(n.text.takeIf { it != n.hint })
            }
    }

    private fun find(i: Int, look: Look, now: Long): List<RunEffect> {
        money.seen(look)
        Guard.screen(look.screen, noTouch)?.let { return forbidden(i, it, null, look, now) }
        val step = step(i)
        hisPress?.let { h -> if (h.i == i) afterHisPress(h, step, look, now)?.let { return it } else hisPress = null }
        chosen?.let { c -> pressChosen(i, step, c, look, now)?.let { return it } }
        if (secondTry && pressedOn != null && hasCome(i, look)) return next(now)
        wasOnlyTheWay(i, look, now)?.let { return it }
        if (isBlocked(i, step, look)) {
            if (now - stateSince < BLOCKED_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
            return skipPerson(i, RunNote.Blocked(personOf(i) ?: step.person.orEmpty()), now)
        }
        val isHis = step.doer == Doer.USER
        when (step.kind) {
            StepKind.OPEN_APP, StepKind.HOME, StepKind.BACK -> if (isHis) return hisTurn(i, step, null, look, now)
            else -> Unit
        }
        when (step.kind) {
            StepKind.OPEN_APP -> return act(i, Action.Open(step.values.appPackage.orEmpty(), atStart = false), look, null, step)

            StepKind.HOME -> return act(i, Action.Home, look, null, step)

            StepKind.BACK -> return when {
                look.screen.keyboard == null -> act(i, Action.Back, look, null, step)

                hides < MOST_HIDES -> {
                    hides++
                    hidAt = now
                    aside(Action.HideKeyboard, look)
                }

                // Some keyboards leave slowly, and some never. Then "back" closes them.
                now - hidAt < HIDES_MILLIS -> listOf(RunEffect.LookIn(patience.fast))

                else -> act(i, Action.Back, look, null, step)
            }

            StepKind.SWIPE, StepKind.PRESS_PLACE -> {
                if (look.screen.packageName != step.values.appPackage ||
                    look.isLoading && now - stateSince < patience.beforeGoingBack && step.kind == StepKind.SWIPE
                ) {
                    if (now - stateSince <= patience.shortest) return listOf(RunEffect.LookIn(patience.slow))
                    return if (isHis) hisTurn(i, step, null, look, now) else ask(i, Question.Show(step), now)
                }
                return if (isHis) hisTurn(i, step, null, look, now) else otherChat(i, step, look, now) ?: finger(i, step, look, now)
            }

            StepKind.PICK_DATE -> if (step.values.date == null) return ask(i, Question.Show(step), now)

            else -> Unit
        }
        val k = seeker ?: Seeker(
            step,
            hash,
            sometimes,
            finder,
            patience,
            ownTexts,
            replaceText,
            oneOfMany = steps[i].member != null,
            justOpened = steps.getOrNull(i - 1)?.step?.kind == StepKind.OPEN_APP,
            mayReopen = losesNothing(i),
            isLed = ledAt == i,
            turner = if (step.kind == StepKind.PICK_DATE) PageTurner(patience, today, cameFrom, mayTurn = askedAt != i) else null,
            title = titleOf(i),
            seen = seen,
            walk = walkFor(i),
        ).also { seeker = it }
        return follow(i, step, k.next(look, now), look, now)
    }

    // ---- Two people with the same name ------------------------------------------------------------------------------

    /** What is done after this row was pressed, until the page of this person is left. */
    private fun forHim(i: Int): List<Int> = (i + 1 until steps.size).takeWhile { steps[it].step.kind !in outOfRow }

    /** Does something reach the one in this row, because of this press? A row can open a chat, be ticked, or have a button of its own. */
    private fun decidesWho(i: Int): Boolean {
        val s = steps[i].step
        val name = s.mark?.row?.name ?: return false
        if (s.kind !in ticking || s.person != null || s.values.byPosition || s.doer != Doer.APP) return false
        if (s.once || s.expected.newScreen && forHim(i).any { steps[it].step.mayGoOut(hash) }) return true
        val out = (i + 1 until steps.size).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }.firstOrNull { steps[it].step.once } ?: return false
        return reached(out).any { name in it }
    }

    /** What he wrote or sent there in the show and on every day since then. It still stands in the right chat. */
    private fun traces(i: Int): List<String> = if (!steps[i].step.expected.newScreen || isWithoutWayBack(i)) {
        emptyList()
    } else {
        forHim(i).map { steps[it].step }.mapNotNull { s ->
            when {
                s.kind == StepKind.TYPE -> s.values.text?.takeIf { !s.values.askText && it.isNotBlank() }
                !s.once && s.mayGoOut(hash) -> s.mark?.takeIf { !it.textVaries }?.name?.takeIf { it.none(Char::isDigit) }
                else -> null
            }
        }
    }

    /** A story shows nothing of what was written about the ones before it. And whoever was found by typing isn't there any more after "back". */
    private fun isWithoutWayBack(i: Int): Boolean = steps[i].step.mark?.place?.let(RowShape::isTile) == true ||
        steps.getOrNull(i - 1)?.step?.kind.let { it == StepKind.TYPE || it == StepKind.ENTER }

    /** All rows of one list share this: a list of chats, or the page on which several are ticked. */
    private fun walkOf(i: Int): Walk {
        val m = steps[i].step.mark
        val key = if (forHim(i).any { steps[it].step.mayGoOut(hash) }) {
            "${m?.packageName}/${m?.tab}/${m?.folder}/${m?.row?.listId}"
        } else {
            "${(i downTo 0).firstOrNull { steps[it].step.let { s -> s.kind !in ticking || s.mark?.row?.name == null } }}"
        }
        return walks.getOrPut(key) { Walk() }
    }

    /**
     * Only one with this name is in view. Where the chat can show it, it is asked first, because that costs nothing. Otherwise the list is looked
     * through, once in a run.
     */
    private fun walkFor(i: Int): Walk? {
        if (steps[i].key in pointedAt || !decidesWho(i)) return null
        return walkOf(i).takeIf { it.isOver || steps[i].key in inDoubt || traces(i).isEmpty() }
    }

    /** The chat was just opened, and nothing in it is known. Then it is left again, and the list is looked through before anything goes out. */
    private fun isPerhapsOther(i: Int, look: Look, now: Long): List<RunEffect>? {
        val p = i - 1
        if (p < 0 || steps[i].step.person == null || steps[i].member != steps[p].member || !steps[p].step.expected.newScreen || !decidesWho(p)) return null
        val key = steps[p].key
        if (key in pointedAt || key in inDoubt || walkOf(p).isOver || !Persons.isChat(look)) return null
        val from = picked?.takeIf { it.i == p }
        // Everybody was in view.
        if (from != null && from.look.rowOf(from.node)?.let { (list, _) -> Walk.goesOn(from.look, list) } != true) return null
        // The run before this one was stopped here: what it wrote still stands in the field, and then it had looked already.
        if (from == null && look.screen.nodes.any { it.editable && it.visible && Clean.text(it.text).let { t -> t.isNotEmpty() && t in ownTexts } }) return null
        if (traces(p).any { SentText.isHisOwn(look, it) }) return null
        // Messages come a moment after their page.
        if (now - stateSince < TRACES_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        inDoubt += key
        goTo(p, now)
        return aside(Action.Back, look)
    }

    /** Two rows had this name, and a press on one of them marks both, or they are two people. */
    private fun areTwoPeople(look: Look): Boolean = bothOf?.let { SameFriend.isProven(look, it) } == false

    // ---- What he showed --------------------------------------------------------------------------------------------

    /**
     * He was asked for "Shutter" and pressed "Camera": now the shutter is there. So that was only the way, nothing is learned from it, and
     * the step is still to do.
     */
    private fun wasOnlyTheWay(i: Int, look: Look, now: Long): List<RunEffect>? {
        val s = shown ?: return null
        if (now - s.at > WAY_MILLIS || i !in s.i..s.i + 1) {
            shown = null
            return null
        }
        val old = s.task.flat.firstOrNull { it.key == steps[s.i].key }?.step ?: return null
        val there = finder.find(look, old, hash, title = titleOf(s.i)) as? Answer.Found ?: return null
        // "Continue" instead of "Next", and the page after it has a "Next" as well: that one belongs to the next step.
        if (same(s.on, s.node, look, there.node) || nextIsHere(s.i, look)) return null
        shown = null
        val save = save(s.task)
        ledAt = s.i
        return save + goTo(s.i, now)
    }

    private fun isBlocked(i: Int, step: Step, look: Look): Boolean = steps[i].member != null && step.doer == Doer.APP && !step.onlyLeaves &&
        step.person?.let { Persons.isOpen(look, it) } == true && Blocked.isIt(look)

    /** The name above the chat that this row opened in the show. Null when nothing is done there for anybody. */
    private fun titleOf(i: Int): String? = steps.getOrNull(i)?.step?.takeIf { it.opensSomebody }?.let {
        (i + 1 until steps.size).takeWhile { steps[it].step.kind !in outOfRow }.firstNotNullOfOrNull { steps[it].step.person }?.takeIf { it != Step.THE_ROW }
    }

    /** Pressing it again could undo what he did, or do it twice. So either the page says that it worked, or he does. */
    private fun afterHisPress(h: HisPress, step: Step, look: Look, now: Long): List<RunEffect>? {
        if (aftermath.isThere(step, h.look, look)) {
            hisPress = null
            hisOwn(step)
            return next(now)
        }
        if (finder.find(look, step, hash) == Answer.AlreadyDone) return null
        if (now - stateSince < HIS_PRESS_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        hisPress = null
        return askIfDone(h.i, step, now)
    }

    /** Until now only pages were opened. Whatever was chosen or pressed in the app may be gone when it starts anew. */
    private fun losesNothing(i: Int): Boolean = (i - 1 downTo 0)
        .takeWhile { steps[it].step.kind != StepKind.OPEN_APP && !(steps[it].step.once && steps[it].key in sent) }
        .all { k -> steps[k].step.let { it.kind == StepKind.HOME || it.kind == StepKind.SWIPE || it.onlyLeaves || it.expected.newScreen && !it.once } }

    /** Which step did he do himself just now? What sends is watched by [fingers], and a switch shows how it is. */
    private fun noteHisPress(s: RunState, e: RunEvent.UserPressed) {
        val i = if (s is RunState.Paused && s.resume is RunState.Verifying) s.resume.i + 1 else index()
        if (i !in steps.indices) return
        val step = step(i)
        if (step.once || !hasButton(step) || step.kind == StepKind.SET_SWITCH && step.values.switchOn != null) return
        val isIt = when (val a = finder.find(e.look, step, hash)) {
            is Answer.Found -> a.node == e.node || e.look.pressable(a.node).let { it != null && it == e.look.pressable(e.node) }
            is Answer.Unsure -> a.candidates.any { it.node == e.node }
            else -> false
        }
        if (isIt) hisPress = HisPress(i, e.look)
    }

    /** A place doesn't know whose chat it is in. */
    private fun otherChat(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        val person = step.person ?: return null
        if (Persons.isOpen(look, person)) return null
        return if (now - stateSince < patience.wrongPersonFor) listOf(RunEffect.LookIn(patience.fast)) else wrongPerson(i, person, look, now)
    }

    /**
     * A finger that only knows a place. What must not be pressed must not lie under it either, and not on its way. A button is
     * swiped around, if that moves the same page. Whoever moves over a slider means the slider: that is the user's.
     */
    private fun finger(i: Int, step: Step, look: Look, now: Long): List<RunEffect> {
        if (mayBeDone(step, look)) return askIfDone(i, step, now)
        val x = step.values.x ?: 0.5f
        val y = step.values.y ?: 0.5f
        val width = look.screen.width
        val height = look.screen.height
        if (isUnderNotice(look, i, step, now)) return listOf(RunEffect.LookIn(patience.fast))
        if (step.kind == StepKind.PRESS_PLACE) {
            val touch = Action.PressPlace(x, y)
            // An app that has told nothing yet gets a moment. A game never tells anything.
            if (Place.isUntold(look) && now - stateSince < TELLS_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
            val hit = Guard.finger(look, touch.way(width, height))
            if (hit != null) return notByUs(i, hit, hit.node, look, now)
            if (!Place.isCovered(look, (x * width).toInt(), (y * height).toInt())) {
                val under = look.at((x * width).toInt(), (y * height).toInt())?.let(look::pressable)
                return under?.let { doubtful(i, step, look, it, now) } ?: act(i, touch, look, null, step)
            }
            // A page that is just closing gets a moment to go.
            return if (now - stateSince < patience.unsureFor) listOf(RunEffect.LookIn(patience.fast)) else ask(i, Question.Show(step), now)
        }
        val shown = Action.SwipeOver(step.values.swipe ?: Swipe.UP, x, y)
        if (step.values.swipe == Swipe.LEFT || step.values.swipe == Swipe.RIGHT) {
            // A row that is pushed aside is archived or deleted. Only pages are turned like that.
            if (shown.way(width, height).first().let { (fromX, fromY) -> isOnRow(look, fromX.toInt(), fromY.toInt()) }) return ask(i, Question.Show(step), now)
        }
        val hit = Guard.finger(look, shown.way(width, height)) ?: return act(i, shown, look, null, step)
        if (hit.isSlider) return notByUs(i, hit, hit.node, look, now)
        fun page(a: Action.SwipeOver) = a.way(width, height).first().let { (fromX, fromY) -> look.moverAt(fromX.toInt(), fromY.toInt()) }
        val around = shown.beside.firstOrNull { page(it) == page(shown) && Guard.finger(look, it.way(width, height)) == null }
        // Without a ring: the user shall swipe, and not press what is in the way.
        return if (around != null) act(i, around, look, null, step) else notByUs(i, hit, null, look, now)
    }

    /** A notification lies where the finger would go. It leaves by itself, so it gets the time for that. */
    private fun isUnderNotice(look: Look, i: Int, step: Step, now: Long): Boolean {
        val x = ((step.values.x ?: 0.5f) * look.screen.width).toInt()
        val y = ((step.values.y ?: 0.5f) * look.screen.height).toInt()
        return index() == i && look.noticeAt(x, y) != null && now - stateSince < patience.noticeFor
    }

    private fun isOnRow(look: Look, x: Int, y: Int): Boolean {
        val n = look.at(x, y) ?: return false
        val (_, row) = look.rowOf(n) ?: return false
        return look.screen.nodes[row].box.height * 2 < look.screen.height && look.screen.upwards(n).none { look.screen.nodes[it].role == Role.PAGER }
    }

    private fun notByUs(i: Int, hit: Hit, ring: Int?, look: Look, now: Long): List<RunEffect> {
        val reason = hit.rule.yourTurn
        // A question of the phone goes away again. Then the step itself is still to do.
        if (reason == null || hit.rule == Rule.SYSTEM_DIALOG) return forbidden(i, hit.rule, null, look, now)
        return yourTurn(i, reason, ring, look, now, blocks = false)
    }

    private fun follow(i: Int, step: Step, m: Move, look: Look, now: Long): List<RunEffect> = when (m) {
        is Move.Wait -> {
            val say = m.slow && !saidSlow
            saidSlow = saidSlow || say
            listOfNotNull(if (say) RunEffect.StillLoading else null, RunEffect.LookIn(m.millis))
        }

        is Move.Press -> {
            usedMark = m.learned
            if (step.doer == Doer.USER) hisTurn(i, step, m.node, look, now) else press(i, step, m.node, look, now)
        }

        is Move.Skip -> {
            notes += RunNote.Already(step)
            next(now)
        }

        is Move.Scroll -> aside(Action.Scroll(m.node, m.forward), look)

        is Move.Turn -> aside(Action.Press(m.arrow, hold = false, m.byFinger), look)

        is Move.HideKeyboard -> aside(Action.HideKeyboard, look)

        is Move.Back -> aside(Action.Back, look)

        is Move.Reopen -> aside(Action.Open(m.packageName, atStart = true), look)

        is Move.ClosePopup -> when {
            isClosing(now) -> listOf(RunEffect.LookIn(patience.fast))

            // What sends, deletes or may cost something is his decision, every time.
            Danger.isOnce(
                look,
                m.node,
            ) || Guard.perhaps(look, m.node, withPageBelow = false).isNotEmpty() || popups++ >= MAX_POPUPS -> ask(i, Question.Popup, now)

            else -> {
                closing = Closing(look, m.node, now)
                aside(Action.Press(m.node, hold = false, byFinger = false), look, m.step)
            }
        }

        is Move.AskPopup -> if (isClosing(now)) listOf(RunEffect.LookIn(patience.fast)) else ask(i, Question.Popup, now)

        // One button that is only half right: what he does himself, he finds himself. The app presses nothing here anyway, so no ring.
        is Move.AskWhich -> if (step.doer == Doer.USER &&
            m.nodes.size == 1
        ) {
            hisTurn(i, step, null, look, now).also { halfRight = m.nodes[0] }
        } else {
            ask(i, Question.Which(step, m.nodes, look), now)
        }

        is Move.AskShow -> if (step.doer == Doer.USER) hisTurn(i, step, null, look, now) else ask(i, Question.Show(step), now)

        is Move.NobodyThere -> skipPerson(i, RunNote.Skipped(personOf(i) ?: step.mark?.row?.name.orEmpty()), now)

        is Move.WrongPerson -> wrongPerson(i, m.name, look, now)

        is Move.FieldInUse -> if (step.doer == Doer.USER) hisTurn(i, step, m.node, look, now) else ask(i, Question.FieldInUse(step, m.node), now)

        is Move.Forbidden ->
            if (m.rule == Rule.SYSTEM_DIALOG && (look.isOnlyNotice || look.isSystemEmpty) && now - stateSince < patience.noticeFor) {
                listOf(RunEffect.LookIn(patience.fast))
            } else {
                forbidden(i, m.rule, m.node, look, now)
            }
    }

    /** A window was just told to go, by us or by the user, and its button is still there. Some need a while. */
    private fun isClosing(now: Long): Boolean = closing?.let { now - it.at < CLOSING_MILLIS } == true

    /** Something that isn't a step: scrolling, closing a pop-up, going back. */
    private fun aside(action: Action, look: Look, step: Step? = null): List<RunEffect> {
        acting = true
        return listOf(RunEffect.Act(action, look, step))
    }

    private fun press(i: Int, step: Step, n: Int, look: Look, now: Long): List<RunEffect> {
        if (mayBeDone(step, look)) return askIfDone(i, step, now)
        if (step.doer == Doer.APP && isOtherAccount(look)) return ask(i, Question.Show(step), now)
        if (step.doer == Doer.APP && hasMore(i, step, look, n)) return hisTurn(i, step, n, look, now)
        if (step.doer == Doer.APP && isChosenOtherwise(i, step, look, n)) {
            return hisTurn(i, step, n, look, now).also { otherChoice = look.chosenAround(n, hash) }
        }
        doubtful(i, step, look, n, now)?.let { return it }
        if (step.doer == Doer.APP) isPerhapsOther(i, look, now)?.let { return it }
        beforeWriting(i, step, look, n, now)?.let { return it }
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
        if (steps[i].step.opensSomebody) {
            row = whoIsIn(look, n) ?: look.face(n).name
            picked = Picked(i, look, n)
        }
        bothOf = if (step.values.byPosition) null else SameFriend.pressed(look, step.mark, n, hash)
        return act(i, action, look, n, step)
    }

    /** What the page says about money or an end, and what he hasn't called harmless for this button. */
    private fun doubts(step: Step, look: Look, n: Int): Set<Long> {
        if (step.doer != Doer.APP || step.kind == StepKind.TYPE || step.kind == StepKind.SET_SWITCH) return emptySet()
        val signs = Guard.perhaps(look, n, enter = step.kind == StepKind.ENTER).mapTo(HashSet(), hash::of) - step.doubt?.fine.orEmpty()
        return if (mayCostHere(step, look)) signs + hash.of(MoneyApps.TAKES) else signs
    }

    /**
     * The app takes money, and this press is the one that everything before it led to. What was looked at during the show stays what it
     * was, as long as it is the very same press: a sale that comes along one day is no reason to ask.
     */
    private fun mayCostHere(step: Step, look: Look): Boolean {
        if (!money.takes(look.screen.packageName)) return false
        val fine = step.doubt?.fine.orEmpty()
        if (hash.of(MoneyApps.TAKES) in fine || hash.of(MoneyApps.LOOKED) in fine && usedMark == null) return false
        return step.id in LastPress.among(steps.map { it.step })
    }

    /** Then it is his today, and the chat asks him afterwards. */
    private fun doubtful(i: Int, step: Step, look: Look, n: Int, now: Long): List<RunEffect>? {
        val signs = doubts(step, look, n).ifEmpty { return null }
        val t = task?.let { Learner.doubts(it, steps[i], signs) }
        val save = if (t != null && t != task) save(t) else emptyList()
        return save + hisTurn(i, step, n, look, now)
    }

    /** What he has to say before something is written into this field: his own words stand in it, or he sent the same himself today. */
    private fun beforeWriting(i: Int, step: Step, look: Look, n: Int, now: Long): List<RunEffect>? {
        if (step.doer != Doer.APP) return null
        if (step.kind != StepKind.TYPE) return beforeSticker(i, step, look, n, now)
        // He pointed at the field, and nobody has looked yet what stands in it.
        if (Seeker.isInUse(look, n, step, replaceText, ownTexts)) {
            pointed = Chosen(look, n)
            return ask(i, Question.FieldInUse(step, n), now)
        }
        val who = step.person ?: return null
        val text = step.values.text.orEmpty()
        if (sendAgain || mayRepeat || post.hasSent(who, text) || !goesOutNow(i) || !SentText.isFromToday(look, text)) return null
        pointed = Chosen(look, n)
        return ask(i, Question.SentToday(step, n), now)
    }

    /** The same sticker, and he has sent it himself today. */
    private fun beforeSticker(i: Int, step: Step, look: Look, n: Int, now: Long): List<RunEffect>? {
        val who = step.person ?: return null
        val name = step.mark?.name ?: return null
        if (step.once || sendAgain || mayRepeat || !step.mayGoOut(hash) || post.hasSent(who, name) || look.rowOf(n) == null) return null
        val list = look.rowOf(n)?.first ?: return null
        if (!SentText.isFromToday(look, name, above = look.screen.nodes[list].box.top)) return null
        pointed = Chosen(look, n)
        return ask(i, Question.SentToday(step, n), now)
    }

    /** What is written here is sent to the same person right after it. */
    private fun goesOutNow(i: Int): Boolean =
        (i + 1 until steps.size).takeWhile { steps[it].step.kind !in outOfRow && steps[it].step.kind != StepKind.TYPE }
            .any { steps[it].step.once && !isLeftOut(it) }

    /** He may have been quicker than we were. One question more is better than a second message. */
    private fun mayBeDone(step: Step, look: Look): Boolean = step.once &&
        (fingers.mayHaveSent(isTextThere = SentText.typed(look).isNotEmpty()) || touchedOn?.let { aftermath.mayBeSent(it, look) } == true)

    /** Something would go out that wasn't there in the show: a text he had begun, or somebody who is still checked from the last time. */
    private fun hasMore(i: Int, step: Step, look: Look, n: Int): Boolean {
        val mark = step.mark ?: return false
        // "Save" takes along what is left in the other fields, too.
        if (mark.filled?.let { SentText.strange(look, ownTexts) > it } == true) return true
        return step.once &&
            (
                SentText.isInOtherMode(look, n, mark.screen, hash) ||
                    mark.checks?.let { (look.checks(hash) - it).isNotEmpty() } == true ||
                    mark.chips?.let { known -> Persons.chips(look).any { hash.of(Clean.text(it)) !in known && !isChosen(i, it) } } == true
                )
    }

    /**
     * "PM" stayed from the last time, and nobody chose anything in the show. Then "OK" is right and the alarm is wrong. Only what can be
     * seen counts: what isn't on the page at all today was perhaps never a choice.
     */
    private fun isChosenOtherwise(i: Int, step: Step, look: Look, n: Int): Boolean {
        val known = step.mark?.chosen?.takeIf { it.isNotEmpty() } ?: return false
        // What he or the list decides anew each time is another thing each time.
        val isOpen = (i - 1 downTo 0).takeWhile { !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP }
            .any { k -> steps[k].step.let { it.values.byPosition || it.doer == Doer.USER || it.kind == StepKind.PICK_DATE && it.values.date == null } }
        if (isOpen) return false
        // Whom the task has just ticked itself is no choice from the last time.
        val ours = picked(i)
        val hashes = ours.flatMapTo(HashSet()) { p -> listOf(Clean.text(p), Numbers.withoutNews(Clean.text(p))).map { MarkMaker.choiceHash(it, hash) } }
        val today = look.chosenAround(n, hash) { now -> ours.any { Compare.names(now, it) || CalledToday.isSameButStreak(now, it) } } - hashes
        if (today in known) return false
        val off = look.notChosenAround(n, hash)
        return known.map { it - hashes }.none { k -> (today - k).isEmpty() && (k - today).none { it in off } }
    }

    /** The rows that were picked for the next thing that goes out. */
    private fun picked(i: Int): List<String> = (i - 1 downTo 0).takeWhile { !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP }
        .mapNotNull { k -> steps[k].step.takeIf { it.kind in ticking }?.mark?.row?.takeIf { it.whole }?.name }

    /** Did the task put this name there itself, since the last thing it sent? */
    private fun isChosen(i: Int, chip: String): Boolean = (i - 1 downTo 0).takeWhile { !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP }.any {
        val s = step(it)
        when (s.kind) {
            StepKind.PICK_IN_LIST -> {
                val name = if (s.values.byPosition) row else s.mark?.row?.name
                val a = Clean.words(Clean.text(name))
                val b = Clean.words(Clean.text(chip))
                a.isNotEmpty() && b.isNotEmpty() && (a.take(b.size) == b || b.take(a.size) == a)
            }

            StepKind.TYPE -> Clean.text(s.values.text) == Clean.text(chip)

            else -> false
        }
    }

    /** Somebody else is signed in than in the show, or than he was asked about. Only the first press of a run that sends asks. */
    private fun isOtherAccount(look: Look): Boolean {
        val t = task?.takeIf { it.warnBeforeRun } ?: return false
        val today = hash.line(Persons.account(look)) ?: return false
        val known = t.flat.flatMap { f -> f.step.learned.map { it.mark.account } + f.step.mark?.account }.filterNotNull()
        return known.isNotEmpty() && today !in known && accounts.add(today)
    }

    /** Only the row that opens somebody. A sticker out of a grid is a row as well. */
    private val Step.opensSomebody: Boolean get() = kind == StepKind.PICK_IN_LIST && person == null

    private fun askIfDone(i: Int, step: Step, now: Long): List<RunEffect> = ask(i, Question.DidItWork(step, byUser = true), now)

    /** The name of the row around this. */
    private fun whoIsIn(look: Look, n: Int): String? = rowOf(look, n)?.name

    private fun rowOf(look: Look, n: Int?): Row? =
        n?.takeIf { it in look.screen.nodes.indices }?.let(look::rowOf)?.let { (list, r) -> look.rows(list).firstOrNull { it.node == r } }

    /** Things that never said they can be pressed only react to a finger. */
    private fun canPress(look: Look, n: Int, step: Step): Boolean =
        look.screen.upwards(n).any { look.screen.nodes[it].let { x -> if (step.kind == StepKind.HOLD) x.longClickable else x.clickable } }

    private fun act(i: Int, action: Action, look: Look, n: Int?, step: Step): List<RunEffect> {
        before = look
        node = n
        fingers.begins(i, types = step.kind == StepKind.TYPE)
        state = RunState.Pressing(i)
        return listOf(RunEffect.Act(action, look, step, if (n == null && action !is Action.PressPlace) 0 else speed.ringMillis))
    }

    /**
     * The page was read once more, right before this is done. Between the look and the press lie the ring and the note that
     * something goes out, and in that time a list can sort itself anew.
     * @return the same thing on the page as it is now. Null when it isn't that thing any more: then nothing is pressed and
     *   [Outcome.CHANGED] is the answer.
     */
    fun again(e: RunEffect.Act, now: Look): Action? {
        val old = e.look ?: return null
        if (Guard.screen(now.screen, noTouch) != null) return null
        val step = e.step
        val s = state
        val there = when (val a = e.action) {
            is Action.PressPlace, is Action.SwipeOver -> {
                val way = now.screen.let { if (a is Action.PressPlace) a.way(it.width, it.height) else (a as Action.SwipeOver).way(it.width, it.height) }
                if (step?.values?.appPackage != now.screen.packageName || Guard.finger(now, way) != null) return null
                if (a is Action.PressPlace && way.single().let { (x, y) -> Place.isCovered(now, x.toInt(), y.toInt()) }) return null
                null
            }

            is Action.Press, is Action.Write, is Action.Enter -> {
                val n = a.node?.let { SameThing.find(old, it, now) } ?: return null
                if (Guard.press(now, n) != null) return null
                if (step != null && !isStillRight(s, step, now, n)) return null
                if (step != null && s is RunState.Pressing && doubts(step, now, n).isNotEmpty()) return null
                n
            }

            else -> return a
        }
        if (s is RunState.Pressing) {
            if (step?.person?.let { !Persons.isOpen(now, it) } == true) return null
            before = now
            node = there
        }
        last = now
        return e.action.on(there)
    }

    /** Whoever searched it finds the same thing again, and nothing new lies on top of it. */
    private fun isStillRight(s: RunState, step: Step, now: Look, n: Int): Boolean = when {
        s !is RunState.Pressing -> (finder.find(now, step, hash, title = titleOf(index())) as? Answer.Found)?.node == n

        // The user pointed at it, so there was no search.
        else -> seeker?.isStill(now, n) ?: true
    }

    private fun acted(s: RunState, how: Outcome, now: Long): List<RunEffect> {
        if (s is RunState.Finding && acting) {
            acting = false
            if (how == Outcome.CHANGED || how == Outcome.CANCELLED) closing = null
            if (how == Outcome.CHANGED || how == Outcome.REFUSED) seeker?.missed(isRefused = how == Outcome.REFUSED)
            return if (how == Outcome.CANCELLED) pause(s, now) else listOf(RunEffect.LookIn(patience.fast))
        }
        if (s is RunState.Paused && s.resume is RunState.Pressing && mayBeOut(how, step(s.resume.i))) {
            // The user touched the screen while the press was on its way. It happened all the same.
            val i = s.resume.i
            isOut(i, now)
            state = RunState.Paused(RunState.Verifying(i))
            return emptyList()
        }
        if (s !is RunState.Pressing) return emptyList()
        val i = s.i
        val step = step(i)
        if (mayBeOut(how, step)) {
            isOut(i, now)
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

    private fun isOut(i: Int, now: Long) {
        val step = steps[i].step
        if (step.mayGoOut(hash)) sent += steps[i].key
        fingers.isOut(i, types = step.kind == StepKind.TYPE, once = step.once)
        // "Share" on the first page goes to nobody yet, whatever stands above it.
        val isFirst = steps.getOrNull(i - 1)?.step?.kind == StepKind.OPEN_APP && before?.let(Persons::isChat) != true
        if (step.mayGoOut(hash) && !isFirst) post.wentOut(i, reached(i), if (step.once) typedFor(i) else step.mark?.name, before, now)
    }

    /**
     * Was it pressed, or can nobody be sure that it wasn't? Then only the page can tell, and never a second press. An app
     * can say "no" and still send, so for a message even a "no" isn't sure enough.
     */
    private fun mayBeOut(how: Outcome, step: Step): Boolean = when (how) {
        Outcome.DONE -> true

        Outcome.UNSURE -> step.kind != StepKind.OPEN_APP

        // Older phones have no Enter key for us, and a finger that wasn't let go touched nothing. That "no" is a sure one.
        Outcome.REFUSED -> (step.once || mayTakeText(step)) && step.kind !in sureNo && !byFinger

        Outcome.CHANGED, Outcome.CANCELLED -> false
    }

    /** Something stands in a text field, and nobody knows if this button takes it along. The show may have been too quick to see it. */
    private fun mayTakeText(step: Step): Boolean =
        step.kind in StepMaker.taking && before?.let { !Danger.leadsAway(it, node) && SentText.typed(it).isNotEmpty() } == true

    // ---- After the press --------------------------------------------------------------------------------------------

    private fun verify(i: Int, look: Look, now: Long): List<RunEffect> {
        Guard.screen(look.screen, noTouch)?.let { return forbidden(i, it, null, look, now) }
        if (isSettling) return if (post.isOpen(look, now)) listOf(RunEffect.LookIn(patience.fast)) else allDone(now)
        val step = step(i)
        val since = now - stateSince
        wasOnlyTheWay(i, look, now)?.let { return it }
        val old = before ?: return next(now)
        if (bothOf != null && areTwoPeople(look)) {
            if (since < BOTH_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
            // Nothing went out yet. He sees whom it marked and puts it right.
            bothOf = null
            return hisTurn(i, step, null, look, now)
        }
        if (step.kind == StepKind.BACK && !backAgain && old.screen.keyboard != null && look.screen.keyboard == null && !aftermath.isNewPage(old, look)) {
            // Only the keyboard went away. A page that needs a moment to go gets it.
            if (since < AT_ONCE) return listOf(RunEffect.LookIn(patience.fast))
            backAgain = true
            state = RunState.Finding(i)
            return listOf(RunEffect.LookIn(0))
        }
        return when (aftermath.check(step, old, node, look, since)) {
            // It says "Sending…". Whoever leaves now never hears that it didn't go out.
            After.FINE -> if (post.isOnItsWay(now)) listOf(RunEffect.LookIn(patience.fast)) else worked(i, step, since, now)

            After.WAIT -> listOf(RunEffect.LookIn(if (since < patience.fastFor) patience.fast else patience.slow))

            After.NOTHING -> nothingHappened(i, step, look, now, since)

            After.FAILED -> ask(i, Question.DidItWork(step), now).also { pageSaidNo = true }
        }
    }

    /** The expected thing happened, so long after the press. */
    private fun worked(i: Int, step: Step, since: Long, now: Long): List<RunEffect> {
        if (step.doer == Doer.APP) done++
        if (last?.let { l -> before?.let { aftermath.isNewPage(it, l) } } == true) fingers.newPage()
        val t = task?.let { FirstRows.worked(it, steps[i], before?.let { b -> rowOf(b, node)?.let { r -> FirstRows.nameOf(b, r) } }) }
        // Our press did nothing, and then the finger did it at once.
        val finger = byFinger && !step.byFinger && (refused || secondTry && since < AT_ONCE)
        val better = t?.let { Learner.worked(it, steps[i], usedMark, now) }?.let { if (finger) Learner.needsFinger(it, steps[i]) else it }
        val save = if (better != null && better != task) save(better) else emptyList()
        return save + next(now)
    }

    private fun nothingHappened(i: Int, step: Step, look: Look, now: Long, since: Long): List<RunEffect> {
        if (step.kind == StepKind.OPEN_APP) {
            val limit = (step.wait.shownMillis * 3).coerceIn(patience.shortest, patience.longest)
            val isEmpty = look.isSystemEmpty && since < patience.noticeFor
            if (look.isSystemAsking && !isEmpty) return yourTurn(i, YourTurnReason.SYSTEM_DIALOG, null, look, now, blocks = true)
            if (since < limit || isEmpty) return listOf(RunEffect.LookIn(patience.slow))
            if (secondTry) return failed(FailReason.NOT_OPENED, i, now)
            secondTry = true
            return act(i, Action.Open(step.values.appPackage.orEmpty(), atStart = true), look, null, step)
        }
        if (step.kind == StepKind.BACK || step.kind == StepKind.HOME) return next(now)
        val typing = step.kind == StepKind.TYPE || step.kind == StepKind.ENTER
        if (typing && !step.once) return yourTurn(i, YourTurnReason.KEYBOARD, node, look, now, blocks = false)
        val opens = leadsOn(step)
        val harmless = opens && isHarmless(i, step)
        // A slow page may still come, and after the last step nothing else would tell. A second press could do it twice.
        val isLast = (i + 1 until steps.size).all(::isLeftOut)
        val isSlow = look.isLoading && before?.isLoading == false
        if (harmless && !secondTry && !isLast && !(isSlow && since < patience.longest)) {
            if (hasCome(i, look)) return next(now)
            // Once more, the other way.
            secondTry = true
            pressedOn = before
            // A web page can be on the next page already and still tell the old one. A finger would hit whatever is there now.
            val inWeb = before?.let { b -> node?.let(b.screen::isInWeb) } == true
            if (!inWeb) byFinger = !byFinger
            seeker = null
            state = RunState.Finding(i)
            return listOf(RunEffect.LookIn(0))
        }
        if (opens && nextIsHere(i, look)) return next(now)
        // The page that should come may be slow, and there is no second press that could bring it.
        val limit = if (isSlow) {
            patience.longest
        } else if (opens && !harmless && !isLast) {
            SLOW_PAGE
        } else {
            patience.shortest
        }
        if (since < limit) {
            val say = !saidSlow
            saidSlow = true
            return listOfNotNull(if (say) RunEffect.StillLoading else null, RunEffect.LookIn(patience.slow))
        }
        pressedAt = stateSince
        return ask(i, if (harmless && !isLast) Question.Show(step) else Question.DidItWork(step), now)
    }

    /**
     * Does it surely open a page and do nothing else? A tab, a row, "Settings", or "Help" above a page called "Help". "Add a cup" and
     * "Check in" lead to another page as well, but they count, and that page may only be slow.
     */
    private fun isHarmless(i: Int, step: Step): Boolean = step.onlyOpens(hash) || step.kind == StepKind.PICK_IN_LIST && opensHim(i)

    /** The chat behind this row is the one of somebody, because the steps after it are done for him. */
    private fun opensHim(i: Int): Boolean = (i + 1 until steps.size).takeWhile { steps[it].step.kind !in outOfRow }.any { steps[it].step.person != null }

    /**
     * May it be pressed once more when nothing is to be seen? The first press may only be late, because the app asks its
     * server or the phone is busy. Then a second one would undo it ("Go online"), count twice or leave out a page ("Next").
     * Only what opens a page without this button can be pressed again without harm, and only when it [isHarmless].
     */
    private fun leadsOn(step: Step): Boolean {
        val m = step.mark ?: return false
        val page = step.expected.screen ?: return false
        // Nobody knows what a button without a name does. It may send.
        if (m.saysNothing) return false
        if (step.once || mayTakeText(step) || finishes(step, page) || !step.expected.newScreen || m.after != null || step.kind !in opening) return false
        val stays = m.viewId?.let { hash.of(it) in page.ids } == true || hash.line(m.text ?: m.description)?.let { it in page.texts } == true
        return !stays
    }

    /** It leads back to a page that was here before. So something was chosen or sent, and it may be on its way. */
    private fun finishes(step: Step, page: ScreenPrint): Boolean = !step.onlyLeaves && step.mark?.role != Role.TAB &&
        (0 until index()).mapNotNull { steps[it].step.mark?.screen }.any { was ->
            val all = was.ids.union(page.ids).size + was.texts.union(page.texts).size
            (was.ids.intersect(page.ids).size + was.texts.intersect(page.texts).size) * 2 > all
        }

    /** The page of the next step is a proof that this one worked. After the last one there is no such proof. */
    private fun nextIsHere(i: Int, look: Look): Boolean {
        val n = steps.getOrNull(i + 1) ?: return false
        return n.step.mark != null && finder.find(look, step(i + 1), hash, title = titleOf(i + 1)) is Answer.Found
    }

    /** The page of the next step came only now. So the press was heard, and a second one would be one too many. */
    private fun hasCome(i: Int, look: Look): Boolean =
        isNextPage(i, look) && before?.let { isNextPage(i, it) } != true && pressedOn?.let { isNextPage(i, it) } != true

    /** The one for the next step is there, or the list in which it only stands further down. */
    private fun isNextPage(i: Int, look: Look): Boolean {
        val n = steps.getOrNull(i + 1)?.takeIf { it.step.mark != null } ?: return false
        val answer = finder.find(look, step(i + 1), hash, title = titleOf(i + 1))
        return answer is Answer.Found || n.step.kind == StepKind.PICK_IN_LIST && answer == Answer.NotHereYet(NotHere.ROW_NOT_SEEN)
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
            steps[it].step.kind == StepKind.PICK_IN_LIST && steps[it].step.person == null && steps[it].member == steps[i].member &&
                steps[it].step.group == steps[i].step.group
        }
        // A sticker doesn't say that it was sent. So once anything was pressed in this chat, it isn't done anew.
        val somethingDone = pick != null && ((pick..i).any { steps[it].key in sent } || (pick + 1 until i).any { steps[it].step.kind != StepKind.TYPE })
        if (pick != null && !somethingDone && retried.add(steps[pick].key) && !look.writtenText(ownTexts)) {
            // Back to the list and into the right chat, once.
            goTo(pick, now)
            return aside(Action.Back, look)
        }
        if (steps[i].member != null) return skipPerson(i, RunNote.WrongChat(name), now)
        // Nobody was picked, and this is no chat with somebody else. Perhaps the name was never one, or it stands somewhere else today.
        if (pick == null && !(Persons.isChat(look) && Persons.leftOpen(look) != null)) return ask(i, Question.Show(step(i)), now)
        notes += RunNote.WrongChat(name)
        return failed(FailReason.WRONG_CHAT, i, now)
    }

    // ---- The user's part --------------------------------------------------------------------------------------------

    private fun ask(i: Int, q: Question, now: Long): List<RunEffect> {
        state = RunState.Asking(i, q)
        if (q is Question.Show || q is Question.Which) askedAt = i
        stateSince = now
        acting = false
        askedOn = last
        finger = false
        mustPause = false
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
            mustPause = false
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
                fingers.explained()
                notes += RunNote.Already(step(s.i))
                RunEffect.GoesOn + next(now)
            }

            Sign.PERHAPS -> ask(s.i, Question.DidItWork(step(s.i), byUser = true), now)

            Sign.WORKED -> {
                // Nobody asked for a finger on the page here.
                mustPause = finger
                RunEffect.GoesOn + worked(s.i, step(s.i), now - pressedAt, now)
            }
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
        if (q is Question.FieldInUse || q is Question.SentToday || step.mark == null) return null
        val answer = finder.find(look, step, hash, title = titleOf(s.i))
        if (q == Question.Popup) {
            val free = answer !is Answer.InTheWay && look.screen.packageName == on.screen.packageName
            return Sign.FREE.takeIf { free && unasked < MOST_UNASKED }
        }
        return when {
            answer == Answer.AlreadyDone -> if (step.once) Sign.PERHAPS else Sign.DONE

            !step.isTyping && step.doer == Doer.APP && ledOn(s.i, step, on, look) -> Sign.PERHAPS

            // Two alike buttons don't become one because one of them is out of sight.
            q !is Question.Show || finger || step.doer != Doer.APP || unasked >= MOST_UNASKED -> null

            answer is Answer.Found && finder.find(on, step, hash) is Answer.NotHereYet ->
                Sign.CAME.takeIf { on.screen.packageName == look.screen.packageName || losesNothing(s.i) }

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

            is Question.DidItWork, is Question.FieldInUse, is Question.SentToday -> emptyList()
        }
    }

    private fun chosen(s: RunState.Asking, number: Int?, now: Long): List<RunEffect> {
        val q = s.question as? Question.Which ?: return emptyList()
        val n = number?.let { q.nodes.getOrNull(it) } ?: return ask(s.i, Question.Show(q.step), now)
        val save = learn(s.i, q.look, n, now)
        pointedAt += steps[s.i].key
        val c = Chosen(q.look, n)
        val go = goTo(s.i, now)
        chosen = c
        return save + RunEffect.GoesOn + go
    }

    /**
     * The user pointed at one of several. If it is still there, press exactly that one, or show it to him when the step is his.
     * The question may have stood there for two minutes. If another chat is open by now, or the row belongs to somebody else,
     * the number means nothing any more.
     */
    private fun pressChosen(i: Int, step: Step, c: Chosen, look: Look, now: Long): List<RunEffect>? {
        chosen = null
        val n = SameThing.find(c.at, c.node, look) ?: return null
        if (step.person?.let { !Persons.isOpen(look, it) } == true) return null
        if (step.doer == Doer.USER) return hisTurn(i, step, n, look, now)
        if (Guard.press(look, n, enter = step.kind == StepKind.ENTER) != null || !look.screen.nodes[n].enabled) return null
        return press(i, step, n, look, now)
    }

    private fun learn(i: Int, look: Look, n: Int, now: Long): List<RunEffect> {
        val old = task ?: return emptyList()
        val t = FirstRows.noted(old, steps[i], look, n, hash, today, now)
        if (t != old) {
            save(t)
            if (steps[i].step.values.byPosition) return listOf(RunEffect.Save(t))
        }
        val f = steps[i]
        // "The first in the list" doesn't get better by knowing today's first.
        val noted = if (t != old) listOf(RunEffect.Save(t)) else emptyList()
        if (f.step.values.byPosition || f.step.mark == null || Guard.press(look, n) != null) return noted
        // He pressed on a page that is called something else. Then this name is right as well.
        val heading = f.step.mark?.heading?.let { hash.line(Persons.heading(look)) }
        val mark = MarkMaker.mark(look, n, hash, f.step.mark?.signer).copy(heading = heading, account = hash.line(Persons.account(look)))
        if (mark.packageName != f.step.mark?.packageName) return noted
        return save(Learner.learn(t, f, mark, now))
    }

    private fun save(t: Task): List<RunEffect> {
        task = t
        spread(t)
        return listOf(RunEffect.Save(t))
    }

    private fun userPressed(s: RunState, e: RunEvent.UserPressed): List<RunEffect> {
        if (s.isInStep) {
            if (isHarmless(e.look, e.node)) {
                fingers.explained()
            } else if (s.isAtWork) {
                fingers.pressedIt()
            }
            if (s is RunState.Finding || s is RunState.Pressing || s is RunState.Paused) noteHisPress(s, e)
        }
        if (s is RunState.YourTurn) {
            if (steps[s.i].step.opensSomebody) whoIsIn(e.look, e.node)?.let { row = it }
            // Without a ring it is the one that was half right.
            val his = s.node ?: halfRight
            // The same button in another chat is his own business.
            val isElsewhere = isOtherChat(step(s.i), e.look)
            val mine = !isElsewhere && his != null && before?.let { same(it, his, e.look, e.node) } == true
            if (mine && !s.reason.isTyping) return agreed(s, e) + turnOver(s, e.now)
            if (!isElsewhere && step(s.i).once && isTryingAgain(e.look, e.node)) return turnOver(s, e.now, again = true)
            // Something in this chat, that has no name for us. Perhaps that sent it.
            triedElse = triedElse || !isElsewhere && !e.look.screen.nodes[e.node].editable
            if (!isElsewhere && isPerhapsHis(s, e)) return ask(s.i, Question.DidItWork(step(s.i), byUser = true), e.now)
            hisPressAt = e.now
            elsewhere = elsewhere || steps[s.i].step.kind != StepKind.PICK_IN_LIST
            return emptyList()
        }
        if (s !is RunState.Asking) return emptyList()
        val i = s.i
        val step = step(i)
        val rule = Guard.press(e.look, e.node)
        when (s.question) {
            Question.Popup -> {
                closing = Closing(e.look, e.node, e.now)
                // "Send again" is his own decision, every time.
                if (rule != null || Danger.isOnce(e.look, e.node)) return RunEffect.GoesOn + goTo(i, e.now)
                val t = task ?: return emptyList()
                val mark = MarkMaker.mark(e.look, e.node, hash)
                val new = Step("p${t.steps.count { it.sometimes } + 1}-${e.now}", StepKind.PRESS, mark)
                val save = save(Learner.popup(t, steps[i], new, e.now))
                return save + RunEffect.GoesOn + goTo(i, e.now)
            }

            is Question.Show, is Question.Which, is Question.DidItWork -> Unit

            is Question.FieldInUse, is Question.SentToday -> return emptyList()
        }
        if (s.question is Question.DidItWork && step.once && isTryingAgain(e.look, e.node)) {
            sent += steps[i].key
            hisOwn(step)
            post.isTriedAgain(i, e.now)
            return RunEffect.GoesOn + next(e.now)
        }
        // He only goes to the page with the button. That one is still to come.
        if (isOnTheWay(step, e.look, e.node)) {
            if (s.question is Question.DidItWork) return emptyList()
            ledAt = i
            return RunEffect.GoesOn + goTo(i, e.now)
        }
        val field = e.look.screen.nodes[e.node].editable
        if (step.kind == StepKind.TYPE || step.kind == StepKind.ENTER) {
            // The right field was shown. The app still types itself.
            if (!field) return emptyList()
            return learn(i, e.look, e.node, e.now) + RunEffect.GoesOn + goTo(i, e.now)
        }
        // The next month was turned over. Now the day may be on the page.
        if (step.kind == StepKind.PICK_DATE && CalendarPage.isNoDay(e.look, e.node)) {
            before = e.look
            return RunEffect.GoesOn + goTo(i, e.now)
        }
        val known = task
        val save = learn(i, e.look, e.node, e.now)
        pointedAt += steps[i].key
        // What sends has gone out, and is never done anew. And a row is whoever stands in it.
        shown =
            known?.takeIf {
                s.question is Question.Show && !step.mayGoOut(hash) && step.mark?.saysNothing == false && step.mark?.row == null &&
                    !Danger.isOnce(e.look, e.node)
            }
                ?.let { Shown(i, it, e.look, e.node, e.now) }
        if (step.kind == StepKind.SET_SWITCH) return save + RunEffect.GoesOn + goTo(i, e.now)
        // The user's press was the step.
        if (step.mayGoOut(hash)) sent += steps[i].key
        hisOwn(step)
        if (steps[i].step.opensSomebody) row = whoIsIn(e.look, e.node)
        before = e.look
        node = e.node
        usedMark = null
        secondTry = true
        state = RunState.Verifying(i)
        stateSince = e.now
        return save + RunEffect.GoesOn + RunEffect.LookIn(patience.fast)
    }

    /**
     * A tab, or "Menu", and the step is something else. What stood on the page of the show already isn't the button of this step under a
     * new name either.
     */
    private fun isOnTheWay(step: Step, look: Look, n: Int): Boolean {
        val mark = step.mark ?: return false
        val face = look.face(n)
        if (mark.role == Role.TAB || Compare.names(mark.name, face.name)) return false
        if (look.screen.nodes[n].role == Role.TAB) return true
        return mark.name != null && step.kind == StepKind.PRESS && Compare.onlyLeads(Clean.text(face.name)) && !Compare.onlyLeads(Clean.text(mark.name)) &&
            hash.line(face.name).let { it != null && it in mark.screen.texts }
    }

    /** "Try again" beside a message, or the message itself, when it says that it didn't go out. */
    private fun isTryingAgain(look: Look, n: Int): Boolean {
        val s = look.screen
        if (look.namesOf(n).any { Label(it).reading.let { r -> r.rest.isEmpty() && Meaning.RETRY in r.meanings } }) return true
        val all = (sequenceOf(look.rowOf(n)?.second ?: n) + s.below(look.rowOf(n)?.second ?: n)).filter(look::visible)
        return all.any { k -> listOf(s.nodes[k].text, s.nodes[k].description).any { PostSigns.read(it) == PostSign.LOST } }
    }

    /** Nobody asked him to press anything. */
    private val RunState.isAtWork: Boolean
        get() = this is RunState.Finding || this is RunState.Pressing || this is RunState.Paused || this is RunState.YourTurn && isHisTyping(this)

    private fun isHisTyping(s: RunState.YourTurn): Boolean = !turnBlocksStep && (s.reason.isTyping || steps[s.i].step.isTyping)

    private fun touchedPage(s: RunState) {
        when {
            !s.isInStep -> Unit

            s !is RunState.YourTurn || turnBlocksStep -> fingers.touched()

            isHisTyping(s) -> fingers.whileTyping()

            // He was asked to put his finger there.
            else -> Unit
        }
    }

    /** He did this step himself, and he told us so or we saw it. */
    private fun hisOwn(step: Step) = if (step.once) fingers.forget() else fingers.explained()

    /** The machine has reached a step, and it isn't over. */
    private val RunState.isInStep: Boolean
        get() = when (this) {
            is RunState.Paused -> resume.isInStep

            // A run that goes on may begin right at the button that sends.
            is RunState.Checking, is RunState.AskingTexts, is RunState.Countdown -> from > 0

            is RunState.Finding, is RunState.Pressing, is RunState.Verifying, is RunState.Asking, is RunState.YourTurn -> true

            else -> false
        }

    /** A text field, or a button with a name that sends nothing. */
    private fun isHarmless(look: Look, n: Int): Boolean =
        look.screen.nodes[n].editable || look.face(n).hasName && !Danger.isOnce(look, n) && !isNextToSend(look, n)

    /** Is this the button of the next step that sends? That step may not have begun yet. */
    private fun isNextToSend(look: Look, n: Int): Boolean {
        val i = (index() until steps.size).firstOrNull { steps[it].step.once && steps[it].key !in sent } ?: return false
        // One of two alike buttons may be the one, too.
        when (val answer = finder.find(look, step(i), hash)) {
            is Answer.Found -> if (answer.node == n || look.face(n).hasName && look.face(n).name == look.face(answer.node).name) return true
            is Answer.Unsure -> if (answer.candidates.any { it.node == n }) return true
            else -> Unit
        }
        return i == index() && before?.let { b -> node?.let { same(b, it, look, n) } } == true
    }

    private operator fun RunEffect.plus(more: List<RunEffect>): List<RunEffect> = listOf(this) + more

    private fun same(a: Look, x: Int, b: Look, y: Int): Boolean {
        val m = a.screen.nodes[x]
        val n = b.screen.nodes[y]
        return m.role == n.role && m.viewId == n.viewId && a.face(x).name == b.face(y).name
    }

    private fun answered(s: RunState.Asking, yes: Boolean, now: Long): List<RunEffect> = when (s.question) {
        is Question.DidItWork -> if (s.question.byUser) {
            hisOwn(steps[s.i].step)
            if (yes) {
                if (steps[s.i].step.mayGoOut(hash)) sent += steps[s.i].key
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
                    val field = pointed
                    val go = goTo(s.i, now)
                    replaceText = true
                    chosen = field
                    RunEffect.GoesOn + go
                }

                name != null -> RunEffect.GoesOn + skipPerson(s.i, RunNote.Occupied(name), now)

                else -> stopped(StopReason.USER, now)
            }
        }

        is Question.SentToday -> {
            val name = personOf(s.i)
            when {
                yes -> {
                    val field = pointed
                    val replaces = replaceText
                    val go = goTo(s.i, now)
                    sendAgain = true
                    replaceText = replaces
                    chosen = field
                    RunEffect.GoesOn + go
                }

                name != null -> RunEffect.GoesOn + skipPerson(s.i, RunNote.HasIt(name), now)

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

    /** A step that he keeps for himself, whatever the way to it was. Nobody hears when he is done with typing, so he says so. */
    private fun hisTurn(i: Int, step: Step, n: Int?, look: Look, now: Long): List<RunEffect> {
        val reason = step.values.yourTurn ?: YourTurnReason.CHOSEN
        val types = step.kind == StepKind.TYPE || step.kind == StepKind.ENTER
        // Whom he picks is his choice. Somebody from an earlier step must not be taken for that person.
        if (steps[i].step.opensSomebody) row = null
        return yourTurn(i, if (types && reason == YourTurnReason.CHOSEN) YourTurnReason.KEYBOARD else reason, n, look, now, blocks = false)
    }

    /** [blocks]: a system question lies on top of the step. When it is gone, the step itself is still to do. */
    private fun yourTurn(i: Int, reason: YourTurnReason, n: Int?, look: Look?, now: Long, blocks: Boolean): List<RunEffect> {
        // Only the ring came. What he wrote until then belongs to this turn.
        val isSameTurn = (state as? RunState.YourTurn)?.i == i
        state = RunState.YourTurn(i, reason, n)
        stateSince = now
        before = look
        node = n
        turnBlocksStep = blocks
        elsewhere = false
        triedElse = false
        halfRight = null
        otherChoice = null
        ringFor = null
        hisPressAt = now
        goneSince = -1
        mustPause = false
        if (!isSameTurn) stoodThere.clear()
        look?.let { l -> fields(l).forEach { (k, text) -> stoodThere.putIfAbsent(k, text) } }
        return listOf(RunEffect.YourTurn(step(i), reason, n, look), RunEffect.LookIn(IDLE_LOOK))
    }

    private var goneSince = -1L

    /** His turn is just over, and the page wasn't seen since then. */
    private var wasHis = false

    /** It is his turn, and he pressed another button. That may have been "Cancel". */
    private var elsewhere = false

    /** The same, in the right chat and with something that isn't a text field. */
    private var triedElse = false

    private fun watchTurn(s: RunState.YourTurn, look: Look, now: Long): List<RunEffect> {
        if (now - stateSince > ANSWER_MILLIS) return stopped(StopReason.NO_PRESS, now)
        val again = listOf(RunEffect.LookIn(IDLE_LOOK))
        val old = before ?: return again
        if (s.node == null) {
            val dialogGone = look.screen.packageName !in Guard.systemDialogs && !look.hasSystemDialog &&
                look.screen.windows.none { it.packageName in Guard.systemDialogs }
            if (turnBlocksStep) return if (dialogGone) turnOver(s, now) else again
            return withoutRing(s, old, look, now) ?: again
        }
        val here = look.screen.nodes.indices.firstOrNull { look.visible(it) && same(old, s.node, look, it) }
        if (here == null) {
            // The button is gone, and nobody heard his press on it. Give a flicker no chance.
            if (goneSince < 0) {
                goneSince = now
                mustPause = false
            }
            if (now - goneSince < GONE_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
            // Nobody hears when a password is typed in, so there the next page has to do.
            if (s.reason.isTyping) return turnOver(s, now)
            // Nobody hears a slide, and whom he picks in a list is his choice. There the next page of the same app is the answer.
            val isQuiet = steps[s.i].step.kind == StepKind.PICK_IN_LIST || Guard.isSlider(old, s.node)
            if (isQuiet && !elsewhere && look.screen.packageName == old.screen.packageName) return turnOver(s, now)
            // It is also gone when he pressed "Cancel" or left the app. Only he knows if he did it.
            goneSince = -1
            return ask(s.i, Question.DidItWork(step(s.i), byUser = true), now)
        }
        goneSince = -1
        // The button of an app that never goes away says nothing. He pressed something else, and since then nothing more: only he knows.
        val isQuiet = triedElse && step(s.i).once && now - hisPressAt >= LEFT_MILLIS && look.screen.keyboard == null
        return if (isQuiet) ask(s.i, Question.DidItWork(step(s.i), byUser = true), now) else again
    }

    /** The one button on the page that was only half right, on the page in [before]. No ring stands around it. */
    private var halfRight: Int? = null

    /** What the ring would stand around by now, seen once. */
    private var ringFor: Int? = null

    /** His last press in his turn, or when it began. */
    private var hisPressAt = -1L

    /** Steps with one button, that he can see and press. A swipe has none, and nobody knows when it is over. */
    private fun hasButton(step: Step): Boolean = step.mark != null && !step.isTyping && step.kind != StepKind.PRESS_PLACE && step.kind != StepKind.SWIPE

    /** There was no ring, and he pressed something that the app may not press for the same reason. Then only he knows if that was it. */
    private fun isPerhapsHis(s: RunState.YourTurn, e: RunEvent.UserPressed): Boolean =
        s.node == null && !turnBlocksStep && before != null && s.reason != YourTurnReason.CHOSEN && !s.reason.isTyping && hasButton(steps[s.i].step) &&
            Guard.press(e.look, e.node)?.yourTurn == s.reason

    /** His turn, but nobody knew the button for sure. It may still come, or he pressed something and nobody heard what. */
    private fun withoutRing(s: RunState.YourTurn, old: Look, look: Look, now: Long): List<RunEffect>? {
        val step = step(s.i)
        if (!hasButton(step) || s.reason.isTyping) return null
        val there = when (val a = finder.find(look, step, hash).takeUnless { isOtherChat(step, look) }) {
            is Answer.Found -> a.node
            is Answer.Forbidden -> a.node?.takeIf { a.rule.yourTurn == s.reason }
            else -> null
        }
        // Twice at the same place, so that the ring stands around nothing that is still moving.
        if (there != null && there == ringFor) return hisTurn(s.i, step, there, look, now)
        ringFor = there
        if (there != null || !aftermath.isNewPage(old, look)) return null
        // Another page has been here for a while, and he presses nothing more. Only he knows if he did it.
        return if (now - hisPressAt >= LEFT_MILLIS && now - stateSince >= LEFT_MILLIS) ask(s.i, Question.DidItWork(step, byUser = true), now) else null
    }

    /** He saw what is chosen today and said yes to it. So the next time it is no question. What goes out is asked about every time. */
    private fun agreed(s: RunState.YourTurn, e: RunEvent.UserPressed): List<RunEffect> {
        val t = task?.takeIf { otherChoice != null && !steps[s.i].step.once } ?: return emptyList()
        val now = e.look.chosenAround(e.node, hash)
        val known = steps[s.i].step.mark?.chosen
        return if (known == null || now in known) emptyList() else save(Learner.agreed(t, steps[s.i], now))
    }

    /** The step belongs to somebody, and this page to somebody else. */
    private fun isOtherChat(step: Step, look: Look): Boolean = step.person?.let { !Persons.isOpen(look, it) } == true

    /** @param again it was the "Try again" of the app, and not the button of the step. What becomes of it is watched like the first time. */
    private fun turnOver(s: RunState.YourTurn, now: Long, again: Boolean = false): List<RunEffect> {
        wasHis = true
        goneSince = -1
        val step = steps[s.i].step
        if (step.once && !turnBlocksStep) {
            sent += steps[s.i].key
            hisOwn(step)
            if (again) post.isTriedAgain(s.i, now) else post.isSettled(s.i)
        }
        // Our own press did nothing here, but the finger of the user did.
        val save = task?.takeIf { doubted && !step.byFinger && !again }?.let { save(Learner.needsFinger(it, steps[s.i])) }.orEmpty()
        return save + RunEffect.GoesOn + if (turnBlocksStep) goTo(s.i, now) else next(now)
    }

    // ---- Pause, stop, end -------------------------------------------------------------------------------------------

    private fun pause(s: RunState, now: Long): List<RunEffect> {
        if (s is RunState.Finding || s is RunState.Pressing) touchedOn = touchedOn ?: last
        state = RunState.Paused(s)
        mustPause = false
        stateSince = now
        acting = false
        return listOf(RunEffect.Paused)
    }

    private fun goOn(s: RunState, now: Long): List<RunEffect> {
        if (s is RunState.YourTurn) return turnOver(s, now)
        if (s !is RunState.Paused) return emptyList()
        val resume = s.resume
        if (resume is RunState.Countdown) {
            stateSince = now
            return RunEffect.GoesOn + count(resume.left)
        }
        if (resume is RunState.Verifying) {
            state = resume
            stateSince = now
            return listOf(RunEffect.GoesOn, RunEffect.LookIn(patience.fast))
        }
        return RunEffect.GoesOn + goTo(index(), now)
    }

    private fun stopped(why: StopReason, now: Long): List<RunEffect> = if (isSettling) {
        allDone(now)
    } else {
        finish(RunResult.Stopped(why, index(), done, allNotes(), now - startedAt, sent.toSet()))
    }

    private fun failed(why: FailReason, i: Int, now: Long): List<RunEffect> =
        finish(RunResult.Failed(why, null, i, steps.getOrNull(i)?.step, done, allNotes(), now - startedAt, sent.toSet()))

    private fun finish(r: RunResult): List<RunEffect> {
        state = RunState.Idle
        isSettling = false
        seeker = null
        before = null
        acting = false
        return listOf(RunEffect.Finish(r))
    }

    private companion object {
        const val COUNT_FROM = 3

        /** So long the messages of a chat get to come. */
        const val TRACES_MILLIS = 1_200L

        /** So long after his press the button may show itself. */
        const val WAY_MILLIS = 6_000L

        /** A field may come after its page. */
        const val BLOCKED_MILLIS = 2_500L

        /** So long the second row of the same friend gets to be marked as well. */
        const val BOTH_MILLIS = 1_200L
        const val MAX_POPUPS = 5
        const val MAX_REFUSALS = 5
        const val MOST_HIDES = 2

        /** How long an app that tells nothing gets before a mere place is pressed. */
        private const val TELLS_MILLIS = 2_500L
        const val HIDES_MILLIS = 1_000L

        /** A window that is still there after so long didn't hear the press. */
        const val CLOSING_MILLIS = 2_500L
        const val IDLE_LOOK = 300L

        /** A question of the same step goes away by itself at most this often. */
        const val MOST_UNASKED = 3

        /** So long a pop-up has to be still there before "Press it again" is said. */
        const val MISSED_MILLIS = 700L
        const val GONE_MILLIS = 600L

        /** So long he may look for his button on other pages, before he is asked if he did it. */
        const val LEFT_MILLIS = 5_000L

        /** What happens so soon after a press comes from that press. */
        const val AT_ONCE = 1_000L

        /** So long a page may take after a button that can't be pressed again. */
        const val SLOW_PAGE = 12_000L

        /** So long the page gets to show that his own press worked. */
        const val HIS_PRESS_MILLIS = 2_000L

        val sureNo = setOf(StepKind.OPEN_APP, StepKind.ENTER, StepKind.PRESS_PLACE)

        /** With these the page of a row is over. */
        val outOfRow = setOf(StepKind.OPEN_APP, StepKind.HOME, StepKind.BACK, StepKind.PICK_IN_LIST)
        private val ticking = setOf(StepKind.PRESS, StepKind.PICK_IN_LIST, StepKind.SET_SWITCH)

        /** Steps that can lead to another page. */
        val opening = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PICK_IN_LIST, StepKind.PICK_DATE)
        const val ANSWER_MILLIS = 120_000L
    }
}
