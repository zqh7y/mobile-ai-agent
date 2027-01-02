package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Accounts
import com.zqh7y.showonce.brain.Addressed
import com.zqh7y.showonce.brain.After
import com.zqh7y.showonce.brain.Aftermath
import com.zqh7y.showonce.brain.Alarms
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.AppLines
import com.zqh7y.showonce.brain.Blocked
import com.zqh7y.showonce.brain.BrainConfig
import com.zqh7y.showonce.brain.ButtonKind
import com.zqh7y.showonce.brain.CalendarPage
import com.zqh7y.showonce.brain.CalledToday
import com.zqh7y.showonce.brain.Charges
import com.zqh7y.showonce.brain.ChatLines
import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Crowd
import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.FirstRows
import com.zqh7y.showonce.brain.Found
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Harmless
import com.zqh7y.showonce.brain.Hit
import com.zqh7y.showonce.brain.Inner
import com.zqh7y.showonce.brain.Kinds
import com.zqh7y.showonce.brain.Label
import com.zqh7y.showonce.brain.LastPress
import com.zqh7y.showonce.brain.Learner
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.Meaning
import com.zqh7y.showonce.brain.MoneyApps
import com.zqh7y.showonce.brain.Move
import com.zqh7y.showonce.brain.Network
import com.zqh7y.showonce.brain.NewLines
import com.zqh7y.showonce.brain.NotHere
import com.zqh7y.showonce.brain.Numbers
import com.zqh7y.showonce.brain.PageTurner
import com.zqh7y.showonce.brain.Patience
import com.zqh7y.showonce.brain.People
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.PopupInfo
import com.zqh7y.showonce.brain.Reach
import com.zqh7y.showonce.brain.Row
import com.zqh7y.showonce.brain.RowShape
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.brain.SameFriend
import com.zqh7y.showonce.brain.Seeker
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.brain.Served
import com.zqh7y.showonce.brain.Sliders
import com.zqh7y.showonce.brain.Slip
import com.zqh7y.showonce.brain.States
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.Surround
import com.zqh7y.showonce.brain.TextMatch
import com.zqh7y.showonce.brain.Walk
import com.zqh7y.showonce.brain.Welcome
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.eye.Eye
import com.zqh7y.showonce.brain.eye.Signs
import com.zqh7y.showonce.brain.isByPlace
import com.zqh7y.showonce.brain.isInWeb
import com.zqh7y.showonce.brain.isOneEnough
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.brain.onlyOpens
import com.zqh7y.showonce.brain.saysNothing
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.Whose
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason
import java.time.LocalDate
import kotlin.math.abs

/**
 * Decides what happens during a run. The table is in `docs/run-machine.md`. It never touches the phone: it
 * gets events and answers with effects, so whole runs can be tested on the PC.
 */
class RunMachine(config: BrainConfig = BrainConfig(), private val patience: Patience = Patience(), private val eye: Eye? = Eye.own) {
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
        val key = steps.getOrNull(i)?.takeIf { now && reach.out[i] }?.key
        return SoFar(t.id, i, done + if (now) 1 else 0, at - startedAt, sent + setOfNotNull(key))
    }

    /** Then it is written down before it is done. */
    fun mayGoOut(e: RunEffect.Act): Boolean = (state as? RunState.Pressing)?.let { e.step != null && reach.out[it.i] } == true

    private val finder = Finder(config)
    private var hash = WordHash("")
    private var aftermath = Aftermath(hash)
    private var steps: List<FlatStep> = emptyList()

    /** Which of them go out to somebody, and to whom. */
    private var reach = Reach.of(emptyList(), hash)

    /** In a group that opens two chats each time, which of the two a step belongs to. */
    private var parts = IntArray(0)
    private var people: Set<Long> = emptySet()

    /** Groups where one row lies behind the other. */
    private var ways: Set<String> = emptySet()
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

    /** Pages that only came in the show, by the number of their step. */
    private val welcomes = HashSet<Int>()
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

    /** Since when the page lies on the glass the way it does now. */
    private val frame = Frame()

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

    /** The one whose own row or name was pressed last to open his page. */
    private var opened: String? = null

    /** The step whose message was seen in the chat after the press. */
    private var wasSeen: String? = null
    private val ownTexts = HashSet<String>()

    /** What stood in the fields when his turn began, or when they first came up in it. */
    private val stoodThere = HashMap<String, String>()

    /** Accounts that he was asked about in this run. */
    private val accounts = HashSet<Long>()

    /** What the app said in a chat, and he pressed the button all the same. */
    private val letPass = HashSet<String>()

    /** In whose chat he pressed something himself, and what was written there before that. */
    private var whenHePressed: Pair<Int, Set<String>>? = null

    /** The last press of this task inside of a chat, when nothing hung at the field before it. */
    private var freeBefore: Int? = null

    /** The step that is asked about now because of such lines. */
    private var toldNow: Pair<Int, List<String>>? = null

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

    /** Rows that were pressed because nothing else on the page had this name, and those whose chat has proven it. */
    private val alone = HashSet<String>()
    private val strangers = HashSet<String>()
    private val passed = HashSet<Int>()

    /** The row that was pressed last to open somebody, and the page it was on. */
    private class Picked(val i: Int, val look: Look, val node: Int)
    private var picked: Picked? = null

    /** What was pressed right after something was typed to find it. With a single hit there is no list and no row. */
    private var found: Picked? = null

    /** What was pressed last to come to the page of somebody, in whatever kind of row or card. */
    private var led: Picked? = null

    /** People for whom he said "Send it once more". */
    private val mayTwice = HashSet<String>()

    /** Whose page is open, by the step that led there, and since when. */
    private class Inside(val opener: Int, val at: Long) {
        var wasChat = false
    }
    private var inside: Inside? = null

    /** On the way back out of somebody's page, to the row of this step. */
    private class Left(val to: Int, val heading: String?, val hadKeyboard: Boolean, val things: Int)
    private var left: Left? = null

    /** The step for which a page was left last. */
    private var leftFor = -1

    /** What stood at the top in place of the name from the show, and he was asked about it. */
    private val places = HashSet<String>()

    /** What the list of chats said today of what he sent himself: to whom, and what. */
    private val listed = HashMap<String, String>()

    /** What stood on pages where nobody's chat is open, beside the rows of their lists. */
    private val saidElsewhere = HashSet<String>()

    /** Steps that nothing on the page proved, and he was asked about them. Once is enough, after that it is only told. */
    private val askedOut = HashSet<String>()

    /** He pressed the button of this step himself, and the page hasn't shown yet what became of it. */
    private var hisOut = -1

    /** The question is there because the page didn't show the message. */
    private var isUnproven = false

    /** He is asked whether it is the right one, and not whether it is the right place. */
    private var asksWho = false

    /** How long the switches and hearts on the page have said the same. Null when nothing in this task is one. */
    private var states: LateStates? = null

    /** A window came up instead of the tick for this step, so it is looked at once more. */
    private var tickAgain = -1

    /** One friend stood there twice, and one of the two rows was pressed. */
    private var bothOf: String? = null

    /** He was asked for a button and pressed something. Until the page tells if that was only the way to it, this is kept. */
    private class Shown(val i: Int, val task: Task, val on: Look, val node: Int, val at: Long)
    private var shown: Shown? = null

    /** He was asked for what goes out here, and he pressed something. */
    private var shownOut = -1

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
        sentBefore = e.sent.toSet()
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
        letPass.clear()
        freeBefore = null
        whenHePressed = null
        toldNow = null
        leaving = null
        over = null
        texts = emptyMap()
        row = null
        opened = null
        wasSeen = null
        pressedFor = null
        before = null
        cameFrom = null
        closing = null
        hisPress = null
        askedAt = -1
        guessedAt = -1
        ledAt = -1
        walks.clear()
        pointedAt.clear()
        recognised.clear()
        walked.clear()
        advice = null
        inDoubt.clear()
        alone.clear()
        strangers.clear()
        passed.clear()
        mayTwice.clear()
        staysHis = -1
        inside = null
        above = null
        left = null
        places.clear()
        unsettled = null
        mixedFine.clear()
        picked = null
        found = null
        led = null
        seenLines.clear()
        bothOf = null
        shown = null
        shownOut = -1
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
        reach = Reach.of(all.filterNot { it.step.sometimes }, hash)
        steps = withoutStates(reach.steps)
        states = if (LateStates.isIn(steps)) LateStates() else null
        parts = IntArray(steps.size, ::partOf)
        ways = waysDown(steps)
        people = People.hashes(hash)
        sometimes = all.filter { it.step.sometimes }.map { it.step }
    }

    /** "Dad, active now" stood above the chat in the show, and the thing that opened it is called "Dad". So he is Dad. */
    private fun withoutStates(all: List<FlatStep>): List<FlatStep> {
        var name: String? = null
        return all.map { f ->
            val s = f.step
            val person = s.person
            if (s.kind in outOfRow ||
                s.kind == StepKind.PRESS && s.expected.newScreen && person == null
            ) {
                name = s.mark?.let { it.row?.name ?: it.title ?: it.text ?: it.description }
            }
            val his = name?.takeIf { person != null && States.isHis(person, it) } ?: return@map f
            f.copy(step = s.copy(person = his))
        }
    }

    private fun partOf(k: Int): Int {
        val all = steps.indices.filter { steps[it].member != null && steps[it].member == steps[k].member && steps[it].step.group == steps[k].step.group }
        val opens = all.filter { p -> steps[p].step.let { it.kind == StepKind.PICK_IN_LIST && it.expected.newScreen } && reach.opener.any { it == p } }
        // "Write, send, back, open the next one" is what repeats in some shows. Until that row the steps are for the one before.
        if (opens.size < 2) return if (opens.any { it > k } && reach.opener[k] in 0..<all.first()) 1 else 0
        // What stands between two chats is the way to the next one.
        return opens.indexOf(reach.opener[k].takeIf { it in opens } ?: opens.firstOrNull { it >= k } ?: opens.last())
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
    private var leaving: Int? = null

    /** People who got everything in an earlier run today. Their chats aren't even opened. */
    private var served: Set<String> = emptySet()

    private fun goTo(i: Int, now: Long): List<RunEffect> {
        val old = index()
        var k = i
        while (k < steps.size && isLeftOut(k)) k++
        if (k >= steps.size || k >= until) return settle(now) ?: allDone(now)
        freedAt = if (k == old) now else -1
        coveredSince = -1
        readySince = -1
        if (k != old) {
            // He did it himself, or it was there already. Then the pause begins now.
            if (didIn != old && old >= 0) didAt = now
            toldNow?.takeIf { k > it.first }?.let { letPass += it.second }
            toldNow = null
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
        hisOut = -1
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
        val people = steps.indices.filter {
            steps[it].member != null
        }.map { personOf(it) ?: Triple(steps[it].step.group, steps[it].member, parts[it]) }.distinct().size
        val without = notes.count { it is RunNote.Skipped || it is RunNote.WrongChat || it is RunNote.Occupied || it is RunNote.Blocked }
        return people > 0 && without == people
    }

    /** What was different, and who didn't get anything after all. */
    private fun allNotes(): List<RunNote> {
        // A game doesn't tell what came of the last press. Then nobody says that all went well.
        val dark = unseen?.takeIf { (_, was) -> was.signature == last?.signature && notes.none { it is RunNote.NoChange } }
        return notes + listOfNotNull(dark?.let { RunNote.NoChange(it.first) }) + post.notes()
    }

    /** The last press on a mere place, and the page it was on. */
    private var unseen: Pair<Step, Look>? = null

    /** Nobody would hear what becomes of the last message, so the page is watched for a few seconds more. */
    private fun settle(now: Long): List<RunEffect>? {
        val look = last ?: return null
        if (!post.isOpen(look, now)) return null
        state = RunState.Verifying(index())
        isSettling = true
        stateSince = now
        return listOf(RunEffect.LookIn(patience.fast))
    }

    /** His row opened the page, or something else that is called like him, and his name stands above it. */
    private fun isInHisChat(i: Int): Boolean {
        val his = steps[i].step.person ?: return false
        return (i - 1 downTo 0).takeWhile { steps[it].step.kind !in offPage && !steps[it].step.once }.map { steps[it].step }
            .firstOrNull { it.expected.newScreen && it.person == null && it.kind in ticking }?.let { o ->
                his == Step.THE_ROW || o.mark?.row?.whole == true && o.values.byPosition ||
                    Compare.names(his, o.mark?.let { it.row?.name ?: it.title ?: it.text ?: it.description })
            } == true
    }

    /** Whom step [i] reaches: the name in the task and the one in the title. A photo can go to several at once. */
    private fun reached(i: Int): List<Set<String>> {
        val step = step(i)
        // Several were ticked, and one press sends it to all of them.
        if (reach.toTicked[i]) {
            return Reach.ticks(reach.steps, i).reversed().mapNotNull { k -> steps[k].step.mark?.let { it.row?.name ?: it.name } }.map { setOf(it) }
        }
        // One "Send" beside each name, and nothing says what a row is.
        (nameOnLine(i, before) ?: nameInButton(i))?.let { return listOf(setOf(it)) }
        // What was pressed before his chat was opened, like "Chats" or "Search", ticked nobody.
        val inside = reach.opener[i].takeIf { p ->
            p >= 0 && steps[p].step.expected.newScreen &&
                (step.person?.let { Compare.names(nameBehind(p), it) } ?: (steps[p].step.mark?.row?.let { it.whole && it.name != null } == true))
        }
        val ticked = (i - 1 downTo 0).takeWhile {
            !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP && it > (inside ?: -1)
        }.map { steps[it].step }
            // "Search" on the way to the chat that his row opened is nobody.
            .filter { it.kind in ticking && it.person == null && (it.mark?.row != null || !isInHisChat(i)) }
            // The page looks like a new one when the first of them is ticked and "Send" appears.
            .let { all -> all.filterIndexed { k, s -> !s.expected.newScreen || all.getOrNull(k - 1)?.let { !it.expected.newScreen } == true } }
            // "New mail" was pressed on the way there. Where somebody was chosen in a list, only those count.
            .let { all ->
                all.mapNotNull { s -> s.mark?.row?.takeIf { it.whole }?.name }.ifEmpty {
                    all.mapNotNull { s ->
                        s.mark?.takeIf {
                            it.row == null &&
                                People.isList(it, people)
                        }?.name
                    }
                }
            }
        if (step.once && ticked.isNotEmpty()) return ticked.reversed().map { setOf(it) }
        // "New mail" is only what the page is called. Whoever stands in "To" gets it.
        val chosen = picked(i)
        if (chosen.isNotEmpty() && step.person?.let { p -> chosen.none { Compare.names(p, it) } } == true &&
            before?.let { b -> Persons.chips(b).any { c -> chosen.any { Compare.names(c, it) } } } == true
        ) {
            return chosen.map { setOf(it) }
        }
        // The cake among the stickers is no friend. He is the one whose page they were opened on.
        val opener = reach.opener[i]
        // "End" on the page of a call is about the one who was called, and not about "Voice call".
        val led = (i - 1 downTo 0).firstOrNull { steps[it].step.expected.newScreen && !steps[it].step.onlyLeaves }
            ?.takeIf { reach.out[it] && steps[it].step.mark?.name != null && Compare.names(steps[it].step.mark?.name, steps[i].step.person) }
        (opener.takeIf { it in 0..<i && reach.out[it] } ?: led)?.let { return reached(it) }
        val page = opener.takeIf { it >= 0 }?.let(::nameBehind)
        val own = listOfNotNull(
            personOf(i),
            steps[i].step.person.takeIf { it != Step.THE_ROW },
            step.person,
            (page ?: step.mark?.row?.name)?.takeIf {
                step.person ==
                    null
            },
        ).toSet()
        // Above the page with the photo stands only what the app is called. His row says who he is.
        val his = page?.takeIf { opener >= 0 && steps[opener].step.let { o -> o.mark?.row?.whole == true && !o.values.byPosition } }
        if (his != null && personOf(i) == null && own.none { Compare.names(it, his) }) return listOf(setOf(his) + own)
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

    /** What went out before this run was started once more. "Wave" in a row counts as well, though no word says that it sends something. */
    private var sentBefore = emptySet<String>()

    private fun isLeftOut(k: Int): Boolean {
        val s = steps[k]
        // Never twice: what already went out is left out, whatever else happened.
        if (s.step.once && s.key in sent || s.key in sentBefore || isSlip(k)) return true
        val l = leaving
        if (l != null) {
            if (isSamePerson(k, l)) return !isWayOut(k)
            leaving = null
        }
        // Of a friend who has it already only the way out of the chat is left.
        over?.let { if (k in it) return (k..it.last).any { x -> !steps[x].step.onlyLeaves } }
        return s.key in served
    }

    /** A task from before slipped fingers were understood still has both presses in it. */
    private fun isSlip(k: Int): Boolean {
        fun of(a: Int, b: Int): Slip? = steps.getOrNull(b)?.takeIf { it.step.wait.shownMillis <= Slip.MILLIS && it.member == steps.getOrNull(a)?.member }
            ?.let { steps.getOrNull(a)?.step?.let { first -> Slip.of(first, it.step) } }
        return of(k, k + 1) == Slip.FIRST || of(k - 1, k) == Slip.SECOND
    }

    private var over: IntRange? = null

    /** From here on nothing more is done for this person than to leave the chat. */
    private fun isWayOut(k: Int): Boolean = (k until steps.size).takeWhile { isSamePerson(it, k) }.all { steps[it].step.onlyLeaves }

    private fun isSamePerson(a: Int, b: Int): Boolean =
        steps[a].member != null && steps[a].member == steps[b].member && steps[a].step.group == steps[b].step.group && parts[a] == parts[b]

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
        // What he does right now stands beside his name. Where the name stands alone, "Anna, 6:12" is only above one of the messages.
        s.person?.takeIf { opened == Clean.text(it) }?.let { p ->
            val titles = last?.let { l -> Persons.titles(l) }.orEmpty()
            titles.firstOrNull { States.isHis(it, p) }.takeIf { titles.none { Clean.text(it) == Clean.text(p) } }
        }?.let { out = out.copy(person = it) }
        // "Always today": the day comes from the clock, never from the show.
        if (s.kind == StepKind.PICK_DATE && s.values.date == null) {
            out = out.copy(values = out.values.copy(date = today?.toString(), dateLabel = today?.dayOfMonth?.toString()))
        }
        return out
    }

    /** Every line that was seen in this run. */
    private val seenLines = HashSet<Long>()

    /** A line comes up right after something went out, and it is another one than in the show. It may say that it didn't go. */
    private fun hearsNews(look: Look, now: Long) {
        val i = post.justOut(now)
        if (i != null && !post.hasSign(i)) {
            val said = SentText.atTheBottom(look).filter { hash.line(it).let { h -> h != null && h !in seenLines } && PostSigns.read(it) == null }
            if (said.any { !isFromShow(it) }) post.isDoubted(i)
        }
        seenLines += look.lines(hash)
    }

    private fun isFromShow(line: String): Boolean {
        val here = hash.line(line)
        val passing = hash.passing(line)
        return task?.flat.orEmpty().any { f ->
            f.step.expected.screen?.texts.orEmpty().contains(here) ||
                (listOfNotNull(f.step.mark) + f.step.learned.map { it.mark }).any { here in it.screen.texts || passing in it.came.orEmpty() }
        }
    }

    private fun looked(s: RunState, look: Look, now: Long): List<RunEffect> {
        last = look
        frame.look(look, now)
        states?.look(look, now)
        if (steps.any { it.step.kind == StepKind.HOLD } && !Persons.isChat(look)) listed += SentText.lastOfToday(look)
        if (!Persons.isChat(look) && !look.hasDialog) {
            // Where no list says that it is one, the lines from the first friend on are what was written to him.
            val names = allCalled()
            val first = look.screen.nodes.filter { n -> listOfNotNull(n.text, n.description).any { t -> Clean.text(t).let { c -> names.any(c::startsWith) } } }
                .minOfOrNull { it.box.top } ?: Int.MAX_VALUE
            look.screen.nodes.indices.filter {
                look.visible(it) && !look.screen.nodes[it].editable && look.rowOf(it) == null && look.screen.nodes[it].box.bottom <= first
            }
                .flatMap { listOfNotNull(look.screen.nodes[it].text, look.screen.nodes[it].description) }
                .forEach { t -> saidElsewhere += t.split(sentences).map(Clean::text) }
        }
        post.look(look, steps.getOrNull(index())?.let { step(index()).person }, now)
        hearsNews(look, now)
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
        val opener = if (reach.opener[i] < 0 && steps[i].step.mark?.row != null) ON_LIST else reach.opener[i]
        if (inside?.opener != opener) inside = Inside(opener, now)
        if (Persons.isChat(look)) inside?.wasChat = true
        isStillInside(i, step, look, now)?.let { return it }
        hisPress?.let { h -> if (h.i == i) afterHisPress(h, step, look, now)?.let { return it } else hisPress = null }
        chosen?.let { c -> pressChosen(i, step, c, look, now)?.let { return it } }
        if (secondTry && pressedOn != null && hasCome(i, look)) return next(now)
        // The app closed by itself after the last message. Then there is nothing left to leave.
        if (step.onlyLeaves && step.mark?.packageName.let { it != null && it != look.screen.packageName } &&
            (i until steps.size).all { steps[it].step.onlyLeaves } &&
            sent.isNotEmpty() && now - stateSince > SETTLES_MILLIS
        ) {
            return goTo(steps.size, now)
        }
        if (isLeavingHim(i) && post.mustStay(look, now)) return listOf(RunEffect.LookIn(patience.fast))
        wasOnlyTheWay(i, look, now)?.let { return it }
        // The rest of the page that doesn't come any more. Its first step was looked for everywhere.
        if (i - 1 in welcomes && finder.find(look, step, hash, title = titleOf(i)) !is Answer.Found && cameOnlyOnce(i, look)) return next(now)
        if (isBlocked(i, step, look)) {
            if (now - stateSince < BLOCKED_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
            return skipPerson(i, RunNote.Blocked(personOf(i) ?: step.person.orEmpty()), now)
        }
        val isHis = step.doer == Doer.USER
        // The reward is still on its way into the pocket. Whoever goes on or leaves at once may lose it.
        if (!isHis && !step.isByPlace && steps.getOrNull(i - 1)?.step?.isByPlace == true && isDark(look) && isTooEarly(i, look, now)) {
            return loading(now)
        }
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
                    return if (isHis) hisTurn(i, step, null, look, now) else ask(i, if (step.isByPlace) Question.Popup else Question.Show(step), now)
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
            oneOfMany = steps[i].member != null && steps[i].step.group !in ways,
            justOpened = steps.getOrNull(i - 1)?.step?.kind == StepKind.OPEN_APP,
            isLeaving = leftFor == i,
            mayReopen = losesNothing(i),
            wasThere = steps.getOrNull(i - 1)?.step.let { s -> s != null && (s.mark?.packageName ?: s.values.appPackage) == step.mark?.packageName },
            isLed = ledAt == i,
            turner = if (step.kind == StepKind.PICK_DATE) PageTurner(patience, today, cameFrom, mayTurn = askedAt != i) else null,
            title = titleOf(i),
            seen = seen,
            walk = walkFor(i),
            met = if (decidesWho(i)) walkOf(i) else null,
            stood = steps.flatMapTo(HashSet()) { s -> s.step.mark?.takeIf { it.packageName == step.mark?.packageName }?.stood.orEmpty() },
            arrived = steps.getOrNull(i - 1)?.step?.let { s -> if (s.expected.newScreen) s.expected.screen else s.mark?.screen },
            left = steps.getOrNull(i - 1)?.step?.takeIf { it.expected.newScreen && it.kind != StepKind.OPEN_APP }?.mark?.screen,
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
        if (s.kind !in ticking || s.values.byPosition || s.doer != Doer.APP || reach.opener[i] >= 0) return false
        // Whatever stands above the list, the button in his row is his.
        if (reach.out[i] && reach.isInRow(i)) return true
        if (s.person != null) return false
        if (s.once || s.expected.newScreen && forHim(i).any { reach.out[it] }) return true
        val out = (i + 1 until steps.size).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }.firstOrNull { steps[it].step.once } ?: return false
        return reached(out).any { name in it }
    }

    /** What he wrote or sent there in the show and on every day since then. It still stands in the right chat. */
    private fun traces(i: Int): List<String> = if (isWithoutWayBack(i)) emptyList() else written(i)

    private fun written(i: Int): List<String> = if (!steps[i].step.expected.newScreen) {
        emptyList()
    } else {
        forHim(i).mapNotNull { k ->
            val s = steps[k].step
            when {
                s.kind == StepKind.TYPE -> s.values.text?.takeIf { !s.values.askText && it.isNotBlank() }
                !s.once && reach.out[k] -> s.mark?.takeIf { !it.textVaries }?.name?.takeIf { it.none(Char::isDigit) }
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
        val key = if (reach.out[i] || forHim(i).any { reach.out[it] }) {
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
        return walkOf(i).takeIf { it.isOver || steps[i].key in inDoubt || steps[i].step.mark?.row?.looksFirst == true || !canTell(i) }
    }

    /** May the page behind this row show whose it is? Then nobody has to look through the whole list. */
    private fun canTell(p: Int): Boolean = traces(p).isNotEmpty() || steps[p].step.expected.newScreen && !steps[p].step.mark?.own.isNullOrEmpty()

    /** What he wrote there himself, in the show, before it or on the days since then, stands in this chat. */
    private fun isProven(p: Int, look: Look): Boolean = (if (steps[p].key in alone) written(p) else traces(p)).any { SentText.isHisOwn(look, it) } ||
        steps[p].step.mark?.own?.let { own -> SentText.ownLines(look, hash, isProof = true).any { it in own } } == true

    /** The chat was just opened, and nothing in it is known. Then it is left again, and the list is looked through before anything goes out. */
    private fun isPerhapsOther(i: Int, look: Look, now: Long): List<RunEffect>? {
        val p = reach.opener[i]
        if (p < 0 || steps[i].step.person == null || steps[i].member != null && steps[i].member != steps[p].member || !steps[p].step.expected.newScreen ||
            !decidesWho(p)
        ) {
            return null
        }
        val key = steps[p].key
        // What he got on the days before stands there now. So tomorrow the chat itself tells it again, and nobody looks through the list.
        if (steps[p].step.mark?.row?.looksFirst == true && Persons.isChat(look) && Persons.isOpen(look, steps[i].step.person.orEmpty()) && isProven(p, look)) {
            return task?.let { save(Learner.looksFirst(it, steps[p], now = false)) }.orEmpty() + RunEffect.LookIn(patience.fast)
        }
        if (key in pointedAt || key in inDoubt || walkOf(p).isOver || !Persons.isChat(look)) return null
        val from = picked?.takeIf { it.i == p }
        // Everybody was in view. A chat in which he never wrote anything is odd enough to look twice for one more row.
        val isSure = from != null && SentText.ownLines(look, hash, isProof = false).isNotEmpty()
        if (from != null && from.look.rowOf(from.node)?.let { (list, _) -> Walk.goesOn(from.look, list, isSure) } != true) return null
        // The run before this one was stopped here: what it wrote still stands in the field, and then it had looked already.
        if (from == null && look.screen.nodes.any { it.editable && it.visible && Clean.text(it.text).let { t -> t.isNotEmpty() && t in ownTexts } }) return null
        if ((p until i).any { reach.out[it] } || isProven(p, look)) return null
        // Messages come a moment after their page.
        if (now - stateSince < TRACES_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        inDoubt += key
        if (from != null && !isSure) walkOf(p).isDoubted = true
        // This chat never shows it. So on the next day the list comes first, and nobody's chat is opened in vain.
        val save = task?.let { save(Learner.looksFirst(it, steps[p])) }.orEmpty()
        goTo(p, now)
        return save + leave(p, look)
    }

    /**
     * His row moved in a list that doesn't say it is one, and only one thing on the page is called like him. To open it costs nothing, because
     * the chat has to prove itself before anything is written there. Where it can't, he is asked.
     */
    private fun isOnlyHisName(i: Int, look: Look, nodes: List<Int>): Boolean {
        val s = steps[i].step
        val n = nodes.singleOrNull() ?: return false
        val name = s.mark?.takeIf { it.row == null && it.line == null && !it.textVaries }?.let { it.title ?: it.text }?.let(Clean::text)?.ifEmpty { null }
        if (name == null || steps[i].key in strangers || !opensByName(i) || traces(i).isEmpty()) return false
        return isAloneWith(look, n, name)
    }

    /**
     * Above the list the friends stand once more as little pictures, and one of those was pressed in the show. So hers is the one that is in no
     * row. Only where something is written first: then her chat has to prove itself before that.
     */
    private fun inNoRow(i: Int, look: Look, nodes: List<Int>): Int? {
        val s = steps[i].step
        val name = s.mark?.takeIf { it.row == null && !it.textVaries }?.name?.let(Clean::text)?.ifEmpty { null }
        if (name == null || steps[i].key in strangers || !opensByName(i) || written(i).isEmpty()) return null
        // "Reply" below a message gives nobody anything. It only says what the words that are written next belong to.
        fun isReply(k: Int) = !steps[k].step.once && steps.getOrNull(k + 1)?.step?.kind == StepKind.TYPE && reach.opener[k + 1] == i
        val first = (i + 1 until steps.size).takeWhile { reach.opener[it] == i && (!reach.out[it] || isReply(it)) }
        if (first.none { steps[it].step.kind == StepKind.TYPE }) return null
        val free = nodes.filter { n -> look.rowOf(n) == null && look.namesOf(n).any { Clean.text(it) == name } }

        // A web page doesn't say what a row is. But below the name in a row stands what was written last, and in the little picture stands nothing.
        fun isBare(n: Int) = look.screen.below(n).none { k -> look.visible(k) && look.screen.nodes[k].text?.let { Clean.text(it) != name } == true }
        return free.singleOrNull() ?: if (s.mark?.text == null) free.singleOrNull(::isBare) else null
    }

    /** No row that anybody knows as one, but it is called like the one whose page is behind it. */
    private fun opensByName(i: Int): Boolean = !steps[i].step.once && !reach.out[i] && Reach.opensByName(steps, i)

    /** This is called so, and nothing else on the page but its own parts. */
    private fun isAloneWith(look: Look, n: Int, name: String): Boolean {
        fun isCalled(k: Int) = look.face(k).let { f -> listOf(f.title, f.text).any { Clean.text(it) == name } }
        // In the field stands what he looked for.
        val all = look.screen.nodes.indices.filter { look.visible(it) && !look.screen.nodes[it].editable && isCalled(it) }
        return isCalled(n) && all.all { it == n || it in look.screen.below(n) || it in look.screen.upwards(n) }
    }

    /** It was opened only because of the name, and nothing he wrote stands in it. Then he is asked who it is, as if it hadn't been opened. */
    private fun isUnknownChat(i: Int, look: Look, now: Long): List<RunEffect>? {
        if (steps[i].step.kind != StepKind.TYPE) return null
        val p = (i - 1 downTo 0).takeWhile { steps[it].step.kind !in outOfRow }.lastOrNull { steps[it].key in alone && it !in passed } ?: return null
        if (steps[p].key in pointedAt || (p until i).any { reach.out[it] }) return null
        if (isProven(p, look)) {
            passed += p
            return null
        }
        if (now - stateSince < TRACES_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        strangers += steps[p].key
        goTo(p, now)
        return leave(p, look)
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
        // Unless he pressed it on quite another page, like the one that locks the app, and this one has both of them, as in the show.
        val cameFromElsewhere = !old.expected.newScreen && old.mark?.screen?.let { p ->
            Reach.isSame(p, look.print(hash)) && !Reach.isSame(p, s.on.print(hash))
        } == true
        if (same(s.on, s.node, look, there.node) || !cameFromElsewhere && !reach.out[s.i] && nextIsHere(s.i, look)) return null
        // The sticker came with the tab he pressed, so nothing went out yet. Where something else tells that it did, it stays so.
        if (reach.out[s.i]) {
            if (isSurelyOut(s.i, old, s.on, look)) return null
            sent -= steps[s.i].key
            post.isSettled(s.i)
        }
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
        .all { k ->
            steps[k].step.let {
                it.kind == StepKind.HOME || it.kind == StepKind.SWIPE || it.onlyLeaves ||
                    !it.once && (it.expected.newScreen || it.onlyOpens(hash))
            }
        }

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
        if (Persons.isFor(look, person)) return null
        return if (now - stateSince < patience.wrongPersonFor) listOf(RunEffect.LookIn(patience.fast)) else wrongPerson(i, person, look, now)
    }

    /**
     * A finger that only knows a place. What must not be pressed must not lie under it either, and not on its way. A button is
     * swiped around, if that moves the same page. Whoever moves over a slider means the slider: that is the user's.
     */
    private fun finger(i: Int, step: Step, look: Look, now: Long): List<RunEffect> {
        if (staysHis != i && mayBeDone(i, step, look)) return askIfDone(i, step, now)
        val x = step.values.x ?: 0.5f
        val y = step.values.y ?: 0.5f
        val width = look.screen.width
        val height = look.screen.height
        if (isUnderNotice(look, i, step, now)) return listOf(RunEffect.LookIn(patience.fast))
        if (step.kind == StepKind.PRESS_PLACE || step.values.toX != null) {
            if (isTooEarly(i, look, now)) return loading(now)
            if (readySince < 0) readySince = now
            // A game turns the page when it starts, and until then the place is somewhere else.
            if (step.values.isWide.let { it != null && it != width > height }) {
                return if (now - readySince < patience.noticeFor) listOf(RunEffect.LookIn(patience.fast)) else ask(i, Question.Show(step), now)
            }
            // While it turns, a finger lands beside the place it was meant for.
            if (frame.isTurning(now) && now - readySince < patience.noticeFor) return listOf(RunEffect.LookIn(patience.fast))
            val touch = if (step.kind == StepKind.PRESS_PLACE) Action.PressPlace(x, y, step.values.twice, step.values.stood) else pull(step, x, y)
            // An app that has told nothing yet gets a moment. A game never tells anything.
            if (Place.isUntold(look) && now - stateSince < TELLS_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
            // A circle turns where the page will be in a moment. Until then the finger would press nothing at all.
            if (look.turnsRound && now - stateSince < patience.noticeFor) return listOf(RunEffect.LookIn(patience.fast))
            val hit = Guard.finger(look, way(touch, look))
            if (hit != null) return notByUs(i, hit, hit.node, look, now)
            if (step.values.toX != null) Carrying.isOdd(look, way(touch, look))?.let { return notByUs(i, it, null, look, now) }
            if (!isInTheWay(i, step, look)) {
                coveredSince = -1
                val under = look.at((x * width).toInt(), (y * height).toInt())?.let(look::pressable)
                return under?.let { doubtful(i, step, look, it, now) } ?: act(i, touch, look, null, step)
            }
            // A page that is just closing gets a moment to go.
            // And a web page that hasn't told anything yet is still on its way.
            val limit = if (Place.isEmptyWeb(look)) patience.shortest else patience.unsureFor
            if (coveredSince < 0) coveredSince = now
            if (now - coveredSince < limit) return listOf(RunEffect.LookIn(patience.fast))
            knownPopup(look)?.let { return follow(i, step, it, look, now) }
            // The cross of an advert comes some seconds after it. Whoever showed it once isn't asked again for that.
            if (sometimes.isNotEmpty() && now - coveredSince < patience.noticeFor) return listOf(RunEffect.LookIn(patience.fast))
            return ask(i, if (isNew(i, look, (x * width).toInt(), (y * height).toInt())) Question.Popup else Question.Show(step), now)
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

    /** When something was done on the page last, and by which step. */
    private var didAt = -1L
    private var didIn = -1

    /** Since when the finger only waits for the page to lie the right way. */
    private var readySince = -1L

    /** Since when something lies over the place. */
    private var coveredSince = -1L

    /** When a question about this step was answered, or something was closed for it. */
    private var freedAt = -1L

    /**
     * A drawing never says when it is ready. A finger that comes before that is lost, and then every press after it lands on a page that isn't
     * the one it was meant for. So never sooner than in the show, and a game that only starts gets a lot more: it loads something new on many days.
     */
    private fun isTooEarly(i: Int, look: Look, now: Long): Boolean {
        if (freedAt >= 0 && now - freedAt < FREED_MILLIS) return true
        val shown = steps[i].step.wait.shownMillis
        val before = steps.getOrNull(i - 1)?.step
        val more = when {
            before?.kind == StepKind.OPEN_APP && !tellsAll(i, look) -> (shown * 2).coerceIn(STARTS_MILLIS, patience.longest - STARTS_LATE)
            shown == 0L -> UNKNOWN_MILLIS
            else -> (shown / 3).coerceIn(LATER_MILLIS, MOST_LATER)
        }
        return now - (if (didAt >= 0) didAt else stateSince) < shown + more
    }

    /** What the page said in the show is here again, so it is there and only the place on it has no name. */
    private fun tellsAll(i: Int, look: Look): Boolean {
        val was = pageOf(i) ?: return false
        val now = look.print(hash)
        val all = was.texts.size + was.ids.size
        return was.texts.size >= FEW_SIGNS && (was.texts.count { it in now.texts } + was.ids.count { it in now.ids }) * 5 >= all * 4
    }

    private fun isDark(look: Look): Boolean = hasDrawing(look) || Place.isUntold(look)

    private fun loading(now: Long): List<RunEffect> {
        val say = !saidSlow && now - stateSince >= patience.sayLoading
        saidSlow = saidSlow || say
        return listOfNotNull(if (say) RunEffect.StillLoading else null, RunEffect.LookIn(patience.slow))
    }

    /** What the page told in the show when the finger of step [i] came. Null when nobody noted it. */
    private fun pageOf(i: Int): ScreenPrint? = steps.getOrNull(i - 1)?.step?.let { s ->
        // A button that opened nothing and brought nothing leaves the page as it was.
        if (s.kind == StepKind.OPEN_APP || s.isByPlace || s.expected.newScreen) s.expected.screen else s.mark?.screen?.takeIf { s.expected.shows.isEmpty() }
    }

    /** In the show the page told nothing but the game itself. */
    private fun isBare(i: Int): Boolean = pageOf(i).let { it != null && it.texts.size < FEW_SIGNS }

    /** Something lies over the place, or over the whole game, that wasn't there in the show. */
    private fun isInTheWay(i: Int, step: Step, look: Look): Boolean {
        val x = ((step.values.x ?: 0.5f) * look.screen.width).toInt()
        val y = ((step.values.y ?: 0.5f) * look.screen.height).toInt()
        if (Place.isCovered(look, x, y, step.values.twice)) return true
        // Two taps are for a film, and its words are others every time. Only what can be closed is no film.
        if (step.values.twice && !(isBare(i) && hasDrawing(look)) && look.at(x, y)?.let { Place.isFilm(look, it) } == true) {
            return pageOf(i) != null && Place.isBelowWords(look, news(i, look), isBare = false)
        }
        return isOtherDrawing(i, look) || pageOf(i) != null && Place.isBelowWords(look, news(i, look), isBare(i)) ||
            sometimes.isNotEmpty() && knownPopup(look) != null
    }

    /** Nothing of what lies over the place was there in the show, as far as that is known. */
    private fun isNew(i: Int, look: Look, x: Int, y: Int): Boolean =
        pageOf(i) != null && hasDrawing(look) && (isBare(i) || look.at(x, y) in news(i, look) || Place.isBelowWords(look, news(i, look), isBare = false))

    /** He closed what lay over the game, and didn't do the step itself. A page without any game on it may simply tell its names today. */
    private fun isOnlyInTheWay(step: Step, look: Look, n: Int): Boolean {
        val s = look.screen
        val isAtPlace = s.nodes[n].box.contains(((step.values.x ?: return false) * s.width).toInt(), ((step.values.y ?: return false) * s.height).toInt())
        return !isAtPlace || hasDrawing(look)
    }

    private fun hasDrawing(look: Look): Boolean = Place.surface(look) != null

    /** What stands on the page and didn't in the show. */
    private fun news(i: Int, look: Look): List<Int> {
        val was = pageOf(i) ?: ScreenPrint()
        return look.screen.nodes.indices.filter { n ->
            val it = look.screen.nodes[n]
            look.visible(n) && it.viewId?.let(hash::of) !in was.ids && hash.line(it.text ?: it.description).let { h -> h == null || h !in was.texts }
        }
    }

    private fun knownPopup(look: Look): Move.ClosePopup? =
        sometimes.firstNotNullOfOrNull { s -> (finder.find(look, s, hash) as? Answer.Found)?.let { Move.ClosePopup(s, it.node) } }

    /** In the show the game had just come up, and nothing of that page is here. What is here has words, like a shop or an advert between two games. */
    private fun isOtherDrawing(i: Int, look: Look): Boolean {
        val from = (i - 1 downTo 0).firstOrNull { steps[it].step.kind != StepKind.PRESS_PLACE || steps[it].step.expected.newScreen } ?: return false
        val was = pageOf(i) ?: steps[from].step.takeIf { it.expected.newScreen || it.kind == StepKind.OPEN_APP }?.expected?.screen ?: return false
        val now = look.print(hash)
        val known = was.texts + was.ids
        // A name inside the app goes only with its page. Words may all be others on the same page, like the scores of a game.
        val few = if (was.ids.isEmpty()) FEW_SIGNS else FEW_SIGNS - 1
        return known.isNotEmpty() && now.texts.size >= few && known.none { it in now.texts || it in now.ids } && !Place.isStrip(look, news(i, look))
    }

    private fun pull(step: Step, x: Float, y: Float): Action =
        step.values.let { Action.SwipeOver(it.swipe ?: Swipe.UP, x, y, it.toX, it.toY, it.millis, it.stood, it.way) }

    /** Where the finger goes on this page. Empty for everything that isn't done by place. */
    private fun way(a: Action, l: Look): List<Pair<Float, Float>> = when (a) {
        is Action.PressPlace -> a.way(l.screen.width, l.screen.height)
        is Action.SwipeOver -> a.way(l.screen.width, l.screen.height)
        else -> emptyList()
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
            if (step.doer == Doer.USER) {
                hisTurn(i, step, m.node, look, now)
            } else if (mayComeLate(step, look, m.node, now)) {
                listOf(RunEffect.LookIn(patience.fast))
            } else if (isOpenAlready(i, step, look)) {
                notes += RunNote.Already(step)
                next(now)
            } else {
                press(i, step, m.node, look, now)
            }
        }

        is Move.Skip -> hisPress(i, step, look, now) ?: if (step.doer == Doer.APP && mayComeLate(step, look, null, now)) {
            listOf(RunEffect.LookIn(patience.fast))
        } else {
            notes += RunNote.Already(step)
            next(now)
        }

        is Move.Scroll -> intoHisChat(i, step, look, now) ?: aside(Action.Scroll(m.node, m.forward), look)

        is Move.Turn -> aside(Action.Press(m.arrow, hold = false, m.byFinger), look)

        is Move.HideKeyboard -> aside(Action.HideKeyboard, look)

        is Move.Back -> withoutWelcome(i, step, look, now) ?: onItsPage(i, step, look, now) ?: aside(Action.Back, look)

        is Move.Reopen -> withoutWelcome(i, step, look, now) ?: onItsPage(i, step, look, now)
            ?: aside(Action.Open(m.packageName, atStart = true), look)

        is Move.Return -> aside(Action.Open(m.packageName, atStart = false), look)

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
        } else if (step.doer == Doer.APP && isOnlyHisName(i, look, m.nodes)) {
            alone += steps[i].key
            press(i, step, m.nodes[0], look, now)
        } else if (step.doer == Doer.APP && inNoRow(i, look, m.nodes) != null) {
            alone += steps[i].key
            press(i, step, checkNotNull(inNoRow(i, look, m.nodes)), look, now)
        } else if (isItsMenuOpen(i, step, look)) {
            notes += RunNote.Already(step)
            next(now)
        } else {
            // Something is different in this chat. First of all it may be the wrong one.
            (if (step.doer == Doer.APP) isPerhapsOther(i, look, now) else null) ?: recognise(i, step, look, now)
                ?: elsewhereOnTheWay(i, look, now) ?: ask(i, Question.Which(step, m.nodes, look), now)
        }

        // Nobody finds her in the list of another team.
        is Move.AskShow -> if (step.doer == Doer.USER && !cameOnlyOnce(i, look)) {
            hisTurn(i, step, null, look, now)
        } else if (cameOnlyOnce(i, look) || isAnswered(i, step, look) || isOnePageFurther(i, look) || isItsMenuOpen(i, step, look) ||
            isTurnedAlready(i, step, look)
        ) {
            notes += RunNote.Already(step)
            next(now)
        } else {
            intoHisChat(i, step, look, now) ?: otherPlace(i, step, look, now) ?: recognise(i, step, look, now) ?: elsewhereOnTheWay(i, look, now)
                ?: pastTheDetour(i, step, look, now)
                ?: (perhapsIt(i, step, look) ?: guess(i, step, look))
                    ?.let { ask(i, Question.Which(step, listOf(it), look), now).also { guessedAt = i } }
                ?: ask(i, Question.Show(step), now)
        }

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

    /** The page is only just there, so what it says about this switch may not be how it is. */
    private fun mayComeLate(step: Step, look: Look, n: Int?, now: Long): Boolean {
        val s = states ?: return false
        return finder.isTurned(look, step, n, hash) && s.left(look, n, now) > 0
    }

    /** Something that isn't a step: scrolling, closing a pop-up, going back. */
    private fun aside(action: Action, look: Look, step: Step? = null): List<RunEffect> {
        acting = true
        return listOf(RunEffect.Act(action, look, step))
    }

    private fun press(i: Int, step: Step, n: Int, look: Look, now: Long): List<RunEffect> {
        if (step.doer == Doer.APP) (isFilling(i, step, look, n, now) ?: isUnsettled(i, step, look, n, now))?.let { return it }
        if (staysHis != i && mayBeDone(i, step, look)) return askIfDone(i, step, now)
        // It was ticked after all. Once more would take it away again.
        if (tickAgain == i && isTicked(look, n) == true) return next(now)
        if (step.doer == Doer.APP && Sliders.isThere(step, look.screen.nodes[n])) return next(now)
        if (step.doer == Doer.APP) {
            // In a chat it is asked with the name, because his own press in the field would say nothing about who sends.
            otherAccount(look)?.let { return ask(i, if (Persons.isChat(look)) Question.OtherPlace(step, it) else Question.Show(step), now) }
            otherPlace(i, step, look, now)?.let { return it }
            isOtherKind(i, step, look, n, now)?.let { return it }
            if (ofAccount(i, look, n) != null) return ask(i, Question.Show(step), now)
            if (hasOtherAddress(i, look, n) || hasOtherMaker(i, step, look, n)) return ask(i, Question.Show(step), now)
            isStranger(i, step, look, now)?.let { return it }
            isOtherSort(i, step, look, now)?.let { return it }
            sameBeside(i, step, look, n)?.let { return ask(i, Question.Which(step, it, look), now) }
            isAnothers(i, look)?.let { return if (now - stateSince < KIND_MILLIS) listOf(RunEffect.LookIn(patience.fast)) else wrongPerson(i, it, look, now) }
        }
        if (step.doer == Doer.APP && hasMore(i, step, look, n)) return hisTurn(i, step, n, look, now)
        if (step.doer == Doer.APP && isChosenOtherwise(i, step, look, n)) {
            return hisTurn(i, step, n, look, now).also { otherChoice = look.chosenAround(n, hash) }
        }
        if (staysHis == i) return hisTurn(i, step, n, look, now)
        doubtful(i, step, look, n, now)?.let { return it }
        if (step.doer == Doer.APP) isPerhapsOther(i, look, now)?.let { return it }
        beforeWriting(i, step, look, n, now)?.let { return it }
        if (step.doer == Doer.APP) isUnknownChat(i, look, now)?.let { return it }
        // Whoever hangs up at once never hears that nobody was reached.
        if (step.doer == Doer.APP && isAfterCall(i) && post.isWaiting(now, RINGS_MILLIS)) return listOf(RunEffect.LookIn(patience.fast))
        if (step.isCarried) return carry(i, step, n, look, now)
        node = n
        val action = when (step.kind) {
            StepKind.TYPE -> {
                val text = step.values.text.orEmpty()
                ownTexts += Clean.text(text)
                Action.Write(n, text)
            }

            StepKind.ENTER -> Action.Enter(n)

            else -> {
                val at = Sliders.place(step, look.screen.nodes[n], look.screen)
                val isTwice = step.values.twice && !step.isOneEnough
                Action.Press(
                    n,
                    hold = step.kind == StepKind.HOLD,
                    byFinger =
                    byFinger || isTwice || isDoorLikeAField(step, look, n) || at != null || !canPress(look, n, step) || isHeld(step) ||
                        Inner.isOne(look, n),
                    at = at,
                    twice = isTwice,
                )
            }
        }
        if (step.expected.newScreen || step.kind == StepKind.PICK_IN_LIST) {
            val his = step.mark?.let { it.row?.name ?: it.title ?: it.text ?: it.description }?.let(Clean::text)
            // Some rows and little pictures are only read aloud, and then the name is the first part of what is said.
            val said = listOf(whoIsIn(look, n), look.face(n).title, look.face(n).text) + rowOf(look, n)?.let(CalledToday::namesOf).orEmpty() +
                CalledToday.namesIn(look.face(n).description)
            opened = his?.takeIf { it in said.map(Clean::text) }
        }
        if (steps[i].step.opensSomebody) {
            row = whoIsIn(look, n) ?: look.face(n).name
            picked = Picked(i, look, n)
        }
        if (step.expected.newScreen && step.kind in ticking && opensPage(i)) led = Picked(i, look, n)
        if (step.expected.newScreen && step.kind in ticking && isAfterTyping(i)) found = Picked(i, look, n)
        bothOf = if (step.values.byPosition) null else SameFriend.pressed(look, step.mark, n, hash)
        // Nobody can see beforehand what "Reply" does. It may have sent a heart as well.
        val isInChat = reach.opener[i] >= 0 && step.kind == StepKind.PRESS && !step.once && !step.onlyLeaves && !step.expected.newScreen
        if (isInChat) {
            freeBefore =
                i.takeUnless { step.mark?.let { SentText.isInOtherMode(look, n, it.screen, hash, called(i), allCalled(), pressedHere(i)) } != false }
        }
        return act(i, action, look, n, step)
    }

    /** It was found. Now the thing it goes to has to be there as well, and only that one. */
    private fun carry(i: Int, step: Step, n: Int, look: Look, now: Long): List<RunEffect> = when (val c = Carrying.plan(look, step, n, finder, hash)) {
        is Carrying.Go -> act(i, c.action, look, n, step)

        is Carrying.NotByUs -> notByUs(i, c.hit, null, look, now)

        Carrying.Done -> {
            notes += RunNote.Already(step)
            next(now)
        }

        Carrying.Lost -> if (now - stateSince < patience.unsureFor) listOf(RunEffect.LookIn(patience.fast)) else ask(i, Question.Show(step), now)
    }

    /** Also in a language without the word for it: the button in his row brought a page of its own, and now that one is closed. */
    private fun isAfterCall(i: Int): Boolean =
        steps.getOrNull(i - 1)?.step?.let { Reach.isCall(it) || it.once && it.expected.newScreen && reach.isInRow(i - 1) } == true

    /** What the page says about money or an end, and what he hasn't called harmless for this button. */
    private fun doubts(step: Step, look: Look, n: Int): Set<Long> {
        if (step.doer != Doer.APP || step.kind == StepKind.TYPE || step.kind == StepKind.SET_SWITCH) return emptySet()
        // Whatever somebody wrote in his chat about prices, a ready answer or a heart is still only that.
        if (opensHisPage(step, look, n)) return emptySet()
        val new = NewLines.signs(newLines(step, look, n), step, hash) + chatLines(step, look, n).map(hash::of)
        if (isAnswer(step, look, n)) return new
        val signs = Guard.perhaps(look, n, enter = step.kind == StepKind.ENTER).mapTo(HashSet(), hash::of) - step.doubt?.fine.orEmpty() + new
        return if (mayCostHere(step, look)) signs + hash.of(MoneyApps.TAKES) else signs
    }

    /** The row of a friend, or the button that opens what he showed. Whatever is written around it is what somebody said. */
    private fun opensHisPage(step: Step, look: Look, n: Int): Boolean {
        val i = index()
        val s = steps.getOrNull(i)?.step?.takeIf { it.id == step.id && !it.once && it.expected.newScreen && !reach.out[i] } ?: return false
        if (opensByName(i)) return Kinds.ofRow(look, n) != Whose.FIRM
        val row = s.mark?.row?.takeIf { it.name != null } ?: return false
        if ((i + 1 until steps.size).none { reach.opener[it] == i && (steps[it].step.kind == StepKind.TYPE || reach.out[it]) }) return false
        if (row.whose == Whose.FIRM || Kinds.ofRow(look, n) == Whose.FIRM) return false
        return row.whole ||
            look.face(n).name == s.mark?.name && ButtonKind.of(look.namesOf(n).map(Clean::text)).let { it == ButtonKind.UNKNOWN || it == ButtonKind.CALM }
    }

    private fun isAnswer(step: Step, look: Look, n: Int): Boolean {
        val i = index()
        val name = step.mark?.name
        return i in steps.indices && steps[i].step.id == step.id && reach.opener[i] >= 0 && step.person != null && name != null && Persons.isChat(look) &&
            Kinds.ofPage(look) != Whose.FIRM &&
            steps[reach.opener[i]].step.mark?.row?.whose != Whose.FIRM && look.face(n).name == name && look.rowOf(n) == null &&
            ButtonKind.of(look.namesOf(n).map(Clean::text)).let { it == ButtonKind.UNKNOWN || it == ButtonKind.CALM }
    }

    /** What the app itself says new in his chat, before the first thing goes out there. What he let pass today or on another day isn't asked again. */
    private fun chatLines(step: Step, look: Look, n: Int): List<String> {
        val i = index()
        val p = openerOf(i) ?: return emptyList()
        if (steps[i].step.id != step.id || step.onlyLeaves || !Persons.isChat(look) || steps[p].step.values.byPosition ||
            outsFrom(i).isEmpty()
        ) {
            return emptyList()
        }
        if ((p until i).any { reach.out[it] && steps[it].key in sent }) return emptyList()
        val who = personOf(i) ?: steps[i].step.person ?: nameBehind(p) ?: return emptyList()
        val flat = task?.flat.orEmpty().map { it.step }
        val prints = flat.flatMap { s -> (listOfNotNull(s.mark) + s.learned.map { it.mark }).map { it.screen } + listOfNotNull(s.expected.screen) }
        val fine = flat.flatMapTo(HashSet()) { it.doubt?.fine.orEmpty() }
        val mine = ownTexts.toList() + called(i) + who
        // The buttons of this task say nothing new: "Press Enter to send".
        val known = prints.flatMapTo(HashSet()) { it.texts } + flat.mapNotNull { hash.line(it.mark?.name) }
        val heading = hash.line(Persons.heading(look))
        val said = SentText.saidBelowName(look).flatMapTo(HashSet()) { n ->
            look.screen.nodes[n].let { listOfNotNull(it.text, it.description) }.map(Clean::text)
        }
        // What friends write is none of our business, but "this is her father, the phone was stolen" is.
        val alarms = Alarms.of(look, n, who, hash, known)
        val row = picked?.takeIf { it.i == p && steps[p].key !in pointedAt }
        val his = steps[p].step.mark?.row
        val others = Kinds.signOfOthers(his?.name).takeIf { row != null && his?.whose != Whose.GROUP && Kinds.hasOthers(row.look, row.node) }
        val isSeen = (p + 1..i).any { k -> steps[k].step.let { s -> listOfNotNull(s.mark) + s.learned.map { it.mark } }.any { heading in it.screen.texts } }
        return (
            alarms + ChatLines.of(look, n, who, hash, known, mine) +
                Surround.inChat(look, n, who, hash, known, mine, isSeen, led?.takeIf { it.i == p }?.look)
            )
            // What came after his own press in this chat he has before his eyes, like the message that a window sent once more for him.
            .filterNot {
                AppLines.isEveryday(it.line) || Clean.text(it.line) in said && it !in alarms || isOnEveryPage(it.line, look) ||
                    whenHePressed?.let { (at, was) -> at == p && it.line !in was } == true
            }.map { it.sign }.plus(listOfNotNull(others))
            .filter { hash.of(it) !in fine && it !in letPass }.also { toldNow = i to it }
    }

    private fun newLines(step: Step, look: Look, n: Int): List<NewLines.New> = NewLines.of(
        look,
        n,
        step,
        hash,
        ownTexts.toList() + listOfNotNull(step.person, row) + picked(index()) + ticked(index()),
    ).filterNot { AppLines.isEveryday(it.line) }.filterNot {
        SentText.isMessage(it.line) || SentText.isReadAloud(it.line) && Persons.isChat(look) ||
            isOnEveryPage(it.line, look)
    }

    /** "We are having some trouble today" stood on the list of chats as well. So it is about the app, and not about this friend or this press. */
    private fun isOnEveryPage(line: String, look: Look): Boolean =
        Persons.isChat(look) && !Numbers.hasPrice(line) && !Charges.isIn(line) && line.none { it in "?:@" } && Clean.text(line) in saidElsewhere

    /**
     * The app takes money, and this press is the one that everything before it led to. What was looked at during the show stays what it
     * was, as long as it is the very same press: a sale that comes along one day is no reason to ask.
     */
    private fun mayCostHere(step: Step, look: Look): Boolean {
        if (!money.takes(look.screen.packageName)) return false
        val fine = step.doubt?.fine.orEmpty()
        // "Does this one pay for something or delete something?" He was asked about this very button already, also when the app wasn't known to sell.
        // That says nothing about a page with a price on it: "Included for members" was free, "Rent for 3.99" isn't.
        val isAnswered = hash.of(MoneyApps.LOOKED) in fine || hash.of(MoneyApps.UNKNOWN) in fine && !money.isPriced(look)
        if (hash.of(MoneyApps.TAKES) in fine || isAnswered && usedMark == null) return false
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
        if (step.kind != StepKind.TYPE) return beforeSending(i, step, look, n, now)
        // He pointed at the field, and nobody has looked yet what stands in it.
        if (Seeker.isInUse(look, n, step, replaceText, ownTexts)) {
            pointed = Chosen(look, n)
            return ask(i, Question.FieldInUse(step, n), now)
        }
        val who = step.person ?: return null
        val text = step.values.text.orEmpty()
        if (sendAgain || mayRepeat || whom(i) in mayTwice || post.hasSent(who, text) || !goesOutNow(i)) return null
        if (!isThere(i, look, text)) return lookAbove(i, look, now)
        pointed = Chosen(look, n)
        return ask(i, Question.SentToday(step, n), now)
    }

    /** The same went out today already, by his own hand or from another device. Looked at once more right before it goes out. */
    private fun beforeSending(i: Int, step: Step, look: Look, n: Int, now: Long): List<RunEffect>? {
        if (sendAgain || mayRepeat || whom(i) in mayTwice) return null
        val typed = isInWriting(i)
        if (isToday(i, look, n) || hasFromHim(i) || isToldToday(i, look)) {
            pointed = Chosen(look, n)
            return ask(i, Question.SentToday(step, n), now)
        }
        // What was sent on another device comes a moment after the page. Whoever types is slower than that anyway.
        val since = inside?.at ?: return null
        val isFirst = reach.opener[i] >= 0 || reach.isInRow(i) && steps.getOrNull(i - 1)?.step?.kind == StepKind.OPEN_APP
        if (isFirst && !typed && outsFrom(i).isNotEmpty() && now - since < SYNC_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        return if (typed) null else lookAbove(i, look, now)
    }

    /** How far up it was looked in the chat of this row, and how the page stood before that. */
    private class Above(val opener: Int) {
        var below = 0
        var isDown = false
        var up = 0
        var down = 0
        var page = 0L
        var at = 0L
        var isOver = false
    }
    private var above: Above? = null

    /**
     * Her long messages since this morning fill the page, and what he sent himself before them lies above. Before the first thing goes out, the chat is
     * moved up until a day stands there, and down again.
     */
    private fun lookAbove(i: Int, look: Look, now: Long): List<RunEffect>? {
        val p = reach.opener[i]
        if (p < 0 || isPost(i) || !Persons.isChat(look) || outsFrom(i).isEmpty()) return null
        if ((p + 1 until i).any { reach.out[it] && steps[it].key in sent } || personOf(i)?.let(post::hasSent) == true) return null
        val a = above?.takeIf { it.opener == p } ?: Above(p).also { above = it }
        if (a.isOver) return null
        val list = SentText.chatList(look)
        if (list == null) {
            a.isOver = true
            return null
        }
        val page = look.signatureOf(list)
        val isMoved = page != a.page
        if (a.up + a.below > 0 && now - a.at < (if (isMoved) patience.quietToScroll else patience.afterScroll)) return listOf(RunEffect.LookIn(patience.fast))
        // It opened where he stopped reading, and a little button on it leads down to the newest ones.
        if (!a.isDown && isMoved && a.below < MOST_ABOVE * 2 && SentText.goesOnBelow(look, list)) {
            a.below++
            a.page = page
            a.at = now
            return aside(Action.Scroll(list, forward = true), look)
        }
        if (!a.isDown) {
            a.isDown = true
            a.page = 0
            a.up = 0
            return lookAbove(i, look, now)
        }
        if (a.down == 0 && isMoved && a.up < MOST_ABOVE && SentText.hidesToday(look, list)) {
            a.up++
        } else if (a.down < a.up) {
            a.down++
        } else {
            a.isOver = true
            return null
        }
        a.page = page
        a.at = now
        return aside(Action.Scroll(list, forward = a.down > 0), look)
    }

    /** His chat isn't opened when he is only ticked. But the list, where the way began, showed that he got the same one today. */
    private fun hasFromHim(i: Int): Boolean {
        val s = steps[i].step
        if (s.kind !in ticking || s.expected.newScreen) return false
        val name = s.mark?.row?.name ?: return false
        val short = listed[Clean.text(name)] ?: return false
        val before = (i - 1 downTo 0).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }.map(::step)
        val what = before.firstOrNull { it.kind == StepKind.HOLD }?.mark?.name ?: return false
        return SentText.isStartOf(short, what) && !post.hasSent(name)
    }

    /** "Told today" came up after this button in the show, on the page of somebody. Now it stands there before it is pressed. */
    private fun isToldToday(i: Int, look: Look): Boolean {
        val s = steps[i].step
        val came = s.mark?.came?.ifEmpty { null } ?: return false
        if (s.kind != StepKind.PRESS || s.once || reach.out[i] || s.expected.newScreen || Persons.isChat(look)) return false
        val pick = (i - 1 downTo 0).takeWhile {
            steps[it].step.let { p -> p.kind !in offPage && !p.onlyLeaves }
        }.firstOrNull { steps[it].step.expected.newScreen }
        return pick?.let { steps[it].step.mark?.row }?.let { it.whole && it.name != null } == true && SentText.saysToday(look, came, hash)
    }

    private fun whom(i: Int): String = steps.getOrNull(reach.opener[i])?.key ?: steps[i].key

    private fun isInWriting(i: Int): Boolean = (i downTo maxOf(reach.opener[i], 0)).any { steps[it].step.kind == StepKind.TYPE }

    /** What goes out to the same one from here on. */
    private fun outsFrom(
        i: Int,
    ): List<Int> = (i until steps.size).takeWhile { it == i || reach.opener[it] >= 0 && reach.opener[it] == reach.opener[i] }.filter { reach.out[it] }

    /** Does what is about to go out stand there already, from today? */
    private fun isToday(i: Int, look: Look, n: Int): Boolean {
        val step = steps[i].step
        val who = step.person ?: steps.getOrNull(reach.opener[i])?.step?.mark?.row?.name ?: return false
        val text = step(i).takeIf { it.once }?.let { typedFor(i) }
        if (text != null) return !post.hasSent(who, text) && isThere(i, look, text)
        if (step.kind == StepKind.TYPE) return goesOutNow(i) && step(i).values.text.orEmpty().let { !post.hasSent(who, it) && isThere(i, look, it) }
        if (reach.opener[i] < 0) return false
        // What this run has sent him already stands there, too. Only something else can be from him.
        val ours = (reach.opener[i] + 1 until i).filter { reach.out[it] && steps[it].key in sent }
        val done = ours.map { steps[it].step }
        if (post.hasSent(who) && (done.isEmpty() || done.any { !it.once })) return false
        // Words that go out first are looked for when they are written.
        val outs = outsFrom(i).takeWhile { !steps[it].step.once || typedFor(it) == null }.map { steps[it].step }
        val came = outs.flatMapTo(HashSet()) { it.mark?.came.orEmpty() } + afterCalls(i) - done.flatMapTo(HashSet()) { it.mark?.came.orEmpty() }
        // Below a picture no line says from which day it is. In a chat one does, however the list of chats was built.
        if (isPost(i) && !SentText.hasDay(look)) return came.isNotEmpty() && look.lines(hash).any { it in came }
        // A little page above the chat, like the one with the stickers, shows nothing of what stands in it.
        if (!Persons.isChat(look)) {
            return inside?.wasChat != true && came.isNotEmpty() && look.lines(hash).any { it in came } &&
                step.kind != StepKind.PICK_IN_LIST
        }
        // Also what comes after this: once the stickers are open, they may lie on what stands in the chat.
        val names = outs.filter { !it.once }.mapNotNull { it.mark?.name }
        val button = look.rowOf(n)?.let { look.screen.nodes[it.first].box.top } ?: look.screen.nodes[n].box.top
        // The button for a call stands beside the name, above everything that was said.
        val above = if (button * TOP_PART < look.screen.height && outs.any(Reach::isCall)) Int.MAX_VALUE else button
        if (came.isNotEmpty() && SentText.hasOwnToday(look, came, hash, ours.mapNotNull(::typedFor)) ||
            names.any { SentText.isFromToday(look, it, above) } ||
            (came.isEmpty() || outs.all(Reach::isCall)) && done.none { !it.once } && outs.isNotEmpty() &&
            SentText.repeatsToday(look, above, ours.mapNotNull(::typedFor))
        ) {
            return true
        }
        // A picture without a name can be anything. In the show nothing stood there below "Today", so it is worth one question.
        val shown = steps[i].step.mark?.screen?.texts.orEmpty()
        return done.isEmpty() && outs.any { !it.once } && !SentText.hasDayLine(shown, hash) && SentText.hasPictureToday(look, above)
    }

    /** A call has a page of its own. That there was one stands in the chat only when he has hung up. */
    private fun afterCalls(i: Int): Set<Long> = outsFrom(i).filter { Reach.isCall(steps[it].step) }.flatMapTo(HashSet()) { c ->
        steps.getOrNull(c + 1)?.step?.takeIf { it.kind == StepKind.PRESS && !it.once }?.mark?.came.orEmpty()
    }

    /** Below a picture nothing says from which day a line is. But the picture is a new one each time, so whatever stands there is about this one. */
    private fun isThere(i: Int, look: Look, text: String): Boolean = SentText.isFromToday(look, text) ||
        isPost(i) && !SentText.tellsDays(look) && (
            SentText.isFromYou(look, text) ||
                outsFrom(i).flatMap { steps[it].step.mark?.came.orEmpty() }.let { came -> look.lines(hash).any { it in came } }
            ) ||
        isStory(i, look) && SentText.isFromYou(look, text)

    /** Not the chat of somebody, but what he showed to everybody. */
    private fun isPost(i: Int): Boolean = steps.getOrNull(reach.opener[i])?.step.let { p ->
        p != null &&
            (p.kind == StepKind.PRESS && !opensByName(reach.opener[i]) || p.mark?.row?.whole == false)
    }

    /** A picture that was opened by a little picture or by his name, and no line says from which day anything is. "You: lovely" is about this one, too. */
    private fun isStory(i: Int, look: Look): Boolean = reach.opener[i].let { p ->
        p >= 0 && (steps[p].step.mark?.place?.let(RowShape::isTile) == true || opensByName(p)) && !SentText.tellsDays(look)
    }

    /** Another team is open, or another shop with the same people. Only he knows if that is all right. */
    private fun otherPlace(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        otherNameOnTop(i, step, look)?.let { return ask(i, Question.OtherPlace(step, it), now) }
        val m = step.mark ?: return null
        otherAround(i, m, look)?.let { return ask(i, Question.OtherPlace(step, it), now) }
        if (!decidesWho(i) || step.values.byPosition) return null
        val prints = task?.flat.orEmpty().flatMap { f ->
            f.step.learned.map { it.mark.screen } +
                listOfNotNull(f.step.mark?.takeIf { it.packageName == m.packageName }?.screen, f.step.expected.screen)
        }
        val known = prints.flatMapTo(HashSet()) { it.texts }
        val new = Persons.places(look).filter { hash.line(it).let { h -> h != null && h !in known } && places.add(it) }
        val today = look.print(hash).texts
        // One name in place of another. Something more at the top is only news.
        if (new.isEmpty() || (listOf(m.screen) + steps[i].step.learned.map { it.mark.screen }).any { p -> p.texts.all { it in today } }) return null
        return ask(i, Question.OtherPlace(step, new.first()), now)
    }

    /**
     * "Private" stood at the top of this page on every look at it, today "Work account" stands there, and the rest is as it was: his other
     * account, with the same people in it. Null when there is no such line.
     */
    private fun otherNameOnTop(i: Int, step: Step, look: Look): String? {
        val m = step.mark ?: return null
        if (Persons.isChat(look) || (i until steps.size).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }.none { reach.out[it] }) return null
        // Once a chat is open, a panel of stickers in it can have any line at its top. The account was looked at on the way there.
        if (reach.opener[i] >= 0 && step.kind != StepKind.PICK_IN_LIST) return null
        // The line above what was found says where it was found.
        if (isAfterTyping(i)) return null
        val flat = task?.flat.orEmpty()
        val marks = flat.flatMap { f -> f.step.learned.map { it.mark } + listOfNotNull(f.step.mark) }.filter { it.packageName == m.packageName }
        val all = marks.map { it.screen } + flat.mapNotNull { it.step.expected.screen }
        val today = look.print(hash)
        // A browser counts its tabs up there.
        val title = Persons.titles(look, windows = false).firstOrNull { it.any(Char::isLetter) }?.let(hash::line)
        // The page is called as before, and exactly one line of it is gone.
        // Right below the title nothing else can be meant, also when a counter beside it is gone today.
        val below = Persons.belowTitle(look)
        // An address can be nothing else either, wherever it stands.
        val most = if (below != null || Persons.linesOnTop(look).any(::isAddress)) COUNTERS else 1
        val pages = all.filter { title in it.texts && Reach.isAlike(it.ids, today.ids) }
        val same = pages.filter { (it.texts - today.texts).size <= most }
        val always = same.ifEmpty { pages }.ifEmpty { return null }.map { it.texts }.reduce { a, b -> a intersect b }
        // In the browser nobody knows what is a row, and everything that moved in the list seems to be gone. Then only a button right beside the
        // name of the page counts.
        val hasNoRows = look.screen.nodes.none { it.role.holdsRows }
        val isLoose = same.isEmpty() && hasNoRows
        val gone = (always - today.texts).size
        if (gone < 1 || !isLoose && gone > most) return null
        // On the page of a call stands the one who is called.
        val friends = flat.flatMap { listOfNotNull(it.step.person, it.step.mark?.row?.name) } +
            task?.groups.orEmpty().flatMap { g -> g.members.map { it.name } }
        val known = all.flatMapTo(HashSet()) { it.texts } + friends.mapNotNull(hash::line)
        // One letter stands above the friends who begin with it.
        val new = Persons.linesOnTop(look).filter {
            it.count(Char::isLetterOrDigit) > 1 && hash.line(it).let { h -> h != null && h !in known }
        }
        val isAlone = new.size == 1 && gone == 1 && !isLoose
        return new.filter {
            isAlone || hasNoRows && it in Persons.besideTitle(look) || gone in 2..most && !isLoose && (it == below || isAddress(it))
        }.singleOrNull()?.takeIf { places.add(it) }
    }

    /** The name of the account stood on a tab or in a line at the edge of this page, and it is another one now. Asked before the page of a friend is opened. */
    private fun otherAround(i: Int, m: Mark, look: Look): String? {
        if (Persons.isChat(look) && Persons.beside(look) == null || reach.opener[i] >= 0 && steps[i].step.kind != StepKind.PICK_IN_LIST) return null
        if ((i until steps.size).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }.none { reach.out[it] }) return null
        val all = prints(m.packageName)
        val today = look.print(hash)
        val alike = all.filter { Reach.isAlike(it.ids, today.ids) }.ifEmpty { return null }
        // The page that shares the most with this one is this one.
        val most = alike.maxOf { p -> p.texts.count { it in today.texts } }
        val always = alike.filter { p -> p.texts.count { it in today.texts } == most }.map { it.texts }.reduce { a, b -> a intersect b }
        return Surround.onList(look, hash, all.flatMapTo(HashSet()) { it.texts }, always).firstOrNull { places.add(it) }
    }

    /** Every page of this app that the task has seen on a good day. */
    private fun prints(app: String): List<ScreenPrint> = task?.flat.orEmpty().flatMap { f ->
        f.step.learned.map { it.mark }.filter { it.packageName == app }.map { it.screen } +
            listOfNotNull(f.step.mark?.takeIf { it.packageName == app }?.screen, f.step.expected.screen)
    }

    /**
     * Both accounts of his stand in one list, and at this row stands one that he hasn't pointed at yet. Null when the list isn't mixed.
     */
    private fun ofAccount(i: Int, look: Look, n: Int): String? {
        if (steps[i].step.kind !in ticking || !decidesWho(i) || steps[i].step.values.byPosition || steps[i].key in pointedAt) return null
        val account = Accounts.mixed(look, n) ?: return null
        if (hash.of("account: $account") in mixedFine) return null
        return account.takeIf { a -> prints(look.screen.packageName).none { hash.of("account: $a") in it.texts || hash.line(a) in it.texts } }
    }

    /** "@anna" or "anna@home.example". */
    private fun isAddress(line: String): Boolean = '@' in line && line.none(Char::isWhitespace)

    /**
     * A group, a shop and a friend can have the same name, and beside it stands which of them it is. In the show it was another one, so
     * nothing goes out to this one.
     */
    private fun isOtherKind(i: Int, step: Step, look: Look, n: Int, now: Long): List<RunEffect>? {
        val row = openerOf(i)?.takeIf { k -> steps[k].step.mark?.row?.let { it.whole && it.name?.let { n -> Persons.isFor(look, n) } == true } == true }
        // A page with his name on top that a row led to is his, also where no word says that the list is one of people.
        val p = if (reach.opener[i] >= 0 || reach.isInRow(i)) reach.opener[i] else row ?: buttonTo(i) ?: -1
        val name = step.person ?: step.mark?.row?.name ?: look.owner(n)?.name ?: p.takeIf { it >= 0 }?.let(::nameBehind) ?: return null
        if (p < 0) {
            val s = steps[i].step
            val lines = Kinds.linesOf(look, n).ifEmpty { if (reach.out[i] && s.mark?.row == null) Kinds.linesBeside(look, n) else emptyList() }
            val isTick = s.kind == StepKind.SET_SWITCH && s.mark?.row == null && s.values.switchOn != false && isTickedForSomebody(i)
            val isHis = reach.isInRow(i) || decidesWho(i) && !s.expected.newScreen || lines.isNotEmpty() && (isTick || reach.out[i])
            if (!isHis) return null
            val today = Kinds.ofLines(lines)
            val known = (listOf(s.mark) + s.learned.map { it.mark }).map { it?.row?.whose }
            val beside = s.mark?.neighbours.orEmpty().flatMapTo(HashSet()) { it.words }
            val stood = today != null && lines.any { l -> hash.words(l).let { it.isNotEmpty() && beside.containsAll(it) } }
            if (today in known || stood || today == null && s.mark?.row == null) return null
            return if (steps[i].member != null) skipPerson(i, RunNote.Skipped(personOf(i) ?: name), now) else ask(i, Question.Show(step), now)
        }
        if (steps[p].step.values.byPosition || steps[p].key in pointedAt) return null
        val s = steps[p].step
        val today = Kinds.ofPage(look)
        // The page itself didn't say his name in the show. Then only what it says today counts.
        if (s.mark?.row == null && today == null) return null
        if (step.person == null && (today == null || s.mark?.row?.name == null || !reach.out[i] && steps[i].step.expected.newScreen)) return null
        val known = (listOf(s.mark) + s.learned.map { it.mark }).map { it?.row?.whose }
        if (today in known) return null
        val prints = (p..i).mapNotNull { steps[it].step.mark?.screen?.texts } + listOfNotNull(s.expected.screen?.texts)
        val isFine = if (today != null) Kinds.linesAbove(look).any { l -> hash.line(l).let { h -> prints.any { h in it } } } else isProven(p, look)
        if (isFine) return null
        // "5 members" may come a moment after the page.
        if (today == null && now - (inside?.at ?: now) < KIND_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        return wrongPerson(i, name, look, now)
    }

    /**
     * "Chess" by "Big Games" was found in the show, and today's "Chess" is by somebody else. What stands below a name mostly changes all the time, like
     * the beginning of a note. So it only counts where the line from the show still stands below another name: then it says who made it or what
     * kind of thing it is. A chat has its own ways to tell who it is.
     */
    private fun hasOtherMaker(i: Int, step: Step, look: Look, n: Int): Boolean {
        if (step.kind != StepKind.PICK_IN_LIST || step.values.byPosition || steps[i].key in pointedAt || !isAfterTyping(i)) return false
        if (step.person != null || step.opensSomebody && reach.opener.any { it == i }) return false
        val (list, row) = look.rowOf(n) ?: return false
        val name = step.mark?.row?.takeIf { it.whole }?.name ?: return false
        val names = hash.words(name).toSet()
        val known = (listOfNotNull(step.mark) + step.learned.map { it.mark }).map { it.sight?.words.orEmpty().toSet() - names }
        if (known.any { it.isEmpty() }) return false
        fun below(r: Int): List<List<Long>> = look.screen.below(r).filter { it != look.rowName(r) && look.visible(it) }
            .mapNotNull { look.screen.nodes[it].text }
            .filter { t -> t.any(Char::isLetter) && t.none(Char::isDigit) && !States.isState(t) && !Numbers.isNews(Clean.text(t)) }
            .map { hash.words(it) }.filter { it.isNotEmpty() }.toList()
        val today = below(row).ifEmpty { return false }
        return known.none { was -> today.any { l -> l.any { it in was } } } &&
            look.rows(list).any { r -> r.node != row && !r.ad && below(r.node).any { l -> known.any { was -> was.containsAll(l) } } }
    }

    /** The name is the right one, and the address or the number below it isn't. */
    private fun hasOtherAddress(i: Int, look: Look, n: Int): Boolean {
        if (!decidesWho(i) || steps[i].key in pointedAt) return false
        val s = steps[i].step
        val known = (listOfNotNull(s.mark) + s.learned.map { it.mark }).mapNotNull { it.row?.address }
        return known.isNotEmpty() && Kinds.addressOf(look, n)?.let { hash.exactly(it) !in known && hash.asBefore(it) !in known } == true
    }

    /**
     * In the show the page didn't tell whose it is. Today it is called like another one of those who stood in the list: the rows moved while
     * one of them was pressed. Null when it isn't, otherwise the name of the right one.
     */
    private fun isAnothers(i: Int, look: Look): String? {
        namedBelow(i, look)?.let { return it }
        if (steps[i].step.person != null) return null
        val p = openerOf(i) ?: return null
        val name = steps[p].step.mark?.row?.name ?: return null
        val from = picked?.takeIf { it.i == p && !steps[p].step.values.byPosition && steps[p].key !in pointedAt } ?: return null
        val title = Persons.heading(look) ?: return null
        if (Compare.names(title, name) || Persons.isOpen(look, name)) return null
        // "Start here: LAN Scan" opens the page "LAN Scan", like in the show, though a tile with just that name stands beside it.
        val shown = listOfNotNull(steps[p].step.expected.screen, steps[i].step.mark?.screen).flatMapTo(HashSet()) { it.texts }
        if (hash.line(title) in shown && Clean.words(Clean.text(name)).containsAll(Clean.words(Clean.text(title)))) return null
        // "Active risk detected" opened a page called "Security" in the show, too, and another tile is called so.
        if (!Persons.isChat(look) && hash.line(title).let { it == steps[p].step.expected.title || it == steps[i].step.mark?.heading }) return null
        // It was still loading when it was watched, so nobody knew its title. But it stood on that page, and the name of the row didn't.
        if (!Persons.isChat(look) && hash.line(title) in shown && hash.line(name) !in shown) return null
        // "Main menu" in the drawer of "Memo Game" leads to a page called "Memo Game", and the drawer is headed so as well. That is the app and nobody.
        val app = look.screen.title
        if (!Persons.isChat(look) && hash.line(title) in shown && app == from.look.screen.title && Compare.names(title, app)) return null
        val nodes = from.look.screen.nodes
        return name.takeIf {
            nodes.indices.any { k -> nodes[k].role.holdsRows && from.look.rows(k).any { r -> r.name?.let { Compare.names(title, it) } == true } }
        }
    }

    /**
     * Every room has a page called "Details", and its name stands somewhere on it. "Kitchen" stood there in the show. Today it doesn't, but
     * "Bathroom" does, which was another row of the list: the list has moved in the moment of the press.
     */
    private fun namedBelow(i: Int, look: Look): String? {
        val p = openerOf(i) ?: return null
        val name = steps[p].step.mark?.row?.name ?: return null
        val from = picked?.takeIf { it.i == p && !steps[p].step.values.byPosition && steps[p].key !in pointedAt } ?: return null
        val ours = hash.line(name) ?: return null
        val shown = steps[i].step.mark?.screen?.texts ?: return null
        if (ours !in shown) return null
        val said = look.fixedTexts().filter { (n, _) -> look.pressable(n) == null }.map { it.second }
        if (said.any { Compare.names(it, name) || hash.line(it) == ours }) return null
        val nodes = from.look.screen.nodes
        val others = nodes.indices.filter { nodes[it].role.holdsRows }.flatMap { from.look.rows(it) }.mapNotNull { it.name }
        return name.takeIf { said.any { t -> hash.line(t) !in shown && others.any { o -> Compare.names(t, o) } } }
    }

    /**
     * Whoever types a name finds everybody who is called so, also people he never wrote to. In the show the row stood under another heading or
     * under none, or the page behind it is empty and says something new about who that is. He never wrote there, so he is asked once.
     */
    private fun isStranger(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        val p = openerOf(i) ?: return null
        val name = step.person ?: return null
        val from = found?.takeIf { it.i == p } ?: return null
        if (steps[p].key in pointedAt || steps[p].step.values.byPosition) return null
        if (!Persons.isChat(look) || !Persons.isOpen(look, name) || (p until i).any { reach.out[it] } || isProven(p, look)) return null
        val s = steps[p].step
        val shown = (listOfNotNull(s.mark, steps[i].step.mark) + (s.learned + steps[i].step.learned).map { it.mark }).map { it.screen }
        val known = (shown + listOfNotNull(s.expected.screen)).flatMapTo(HashSet()) { it.texts }
        // In another language every line is new.
        val asks = steps[p - 1].step.mark?.hint?.let(Clean::text)?.ifEmpty { null }
        val isTranslated = (from.look.print(hash).texts + look.print(hash).texts).none { it in known } &&
            from.look.screen.nodes.none { it.editable && asks != null && Clean.text(it.hint) == asks }
        if (isTranslated) return null
        fun isNew(line: String) = hash.line(line).let { it != null && it !in known }
        val heading = Found.heading(from.look, from.node)?.takeIf(::isNew)
        val about = if (SentText.isEmpty(look)) Persons.about(look, name).firstOrNull(::isNew) else null
        val says = "$name · ${heading ?: about ?: return null}"
        if (hash.line(says) in known) return null
        if (now - stateSince < TRACES_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        return ask(i, Question.OtherPlace(step, says), now).also { asksWho = true }
    }

    /** What is ticked here goes to those who are ticked, with the next press that sends. */
    private fun isTickedForSomebody(i: Int): Boolean = (i + 1 until steps.size).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }
        .firstOrNull { steps[it].step.kind != StepKind.SET_SWITCH }?.let { steps[it].step.once } == true

    /**
     * A shop or a fan page has the name of a friend. The row that was pressed has a word right beside the name today that didn't stand there in
     * the show, and nothing on the page behind it proves that it is him.
     */
    private fun isOtherSort(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        val p = openerOf(i) ?: buttonTo(i) ?: return null
        val from = led?.takeIf { it.i == p } ?: return null
        val s = steps[p].step
        val name = s.mark?.row?.name ?: steps[i].step.person ?: return null
        if (steps[p].key in pointedAt || s.values.byPosition || !Persons.isFor(look, name) || (p until i).any { reach.out[it] } ||
            isProven(p, look)
        ) {
            return null
        }
        val shown = (listOfNotNull(s.mark) + s.learned.map { it.mark }).flatMap { it.neighbours }.map { it.words }
        val badge = Kinds.badges(from.look, from.node, name).firstOrNull { hash.words(it) !in shown } ?: return null
        val says = "$name · $badge"
        val known = (listOfNotNull(steps[i].step.mark) + steps[i].step.learned.map { it.mark }).any { hash.line(says) in it.screen.texts }
        return if (known) null else ask(i, Question.OtherPlace(step, says), now).also { asksWho = true }
    }

    /**
     * Three stickers side by side, and the app calls all of them "Sticker". Only their place tells them apart, and this one lies in another
     * place than the one he chose.
     * @return this one and the others like it. Null when there are none, or when it is where it was
     */
    private fun sameBeside(i: Int, step: Step, look: Look, n: Int): List<Int>? {
        val mark = step.mark ?: return null
        if (!reach.out[i] || step.once || step.kind !in ticking || reach.isInRow(i)) return null
        val nodes = look.screen.nodes
        val me = nodes[n].box
        val name = look.face(n).name?.let(Clean::text)
        val same = nodes.indices.filter { k ->
            val b = nodes[k].box
            nodes[k].clickable && look.visible(k) && nodes[k].role == nodes[n].role && nodes[k].viewId == nodes[n].viewId &&
                look.face(k).name?.let(Clean::text) == name && b.width == me.width && b.height == me.height
        }
        if (n !in same || same.size < 2 || rowOf(look, n)?.takeIf { it.node != n }?.name != null) return null
        val width = look.screen.width
        fun at(m: Mark): Float = (if (m.rtl != look.screen.rtl) 1 - m.place.centerX else m.place.centerX) * width
        // Where he has pointed at it since then is right as well.
        if (step.learned.any { Label(it.mark.name).clean == Label(mark.name).clean && abs(me.centerX - at(it.mark)) * 2 < me.width }) return null
        val x = at(mark)
        return if (abs(me.centerX - x) * 2 < me.width) null else same.sortedBy { abs(nodes[it].box.centerX - x) }.take(MOST_ASKED)
    }

    /**
     * The name stands above the chat and its messages don't stand in it yet. What he sent himself today may be among them, so nothing is
     * written before they are there.
     */
    private fun isFilling(i: Int, step: Step, look: Look, n: Int, now: Long): List<RunEffect>? {
        val p = openerOf(i) ?: return null
        if (step.onlyLeaves || !Persons.isChat(look) || (p until i).any { reach.out[it] }) return null
        if (outsFrom(i).isEmpty() || !ChatLines.isEmpty(look, n)) return null
        val since = now - stateSince
        if (ChatLines.isComing(look, n)) {
            return if (since < FILLS_MILLIS) listOf(RunEffect.LookIn(patience.fast)) else ask(i, Question.Show(step), now)
        }
        // He has written there before, so it isn't empty. Some apps show nothing at all while they look for the messages.
        return if (!steps[p].step.mark?.own.isNullOrEmpty() && since < TRACES_MILLIS) listOf(RunEffect.LookIn(patience.fast)) else null
    }

    /**
     * Right before something goes out the chat has to be settled: nothing on the page says that more is still to come, and its messages have stood
     * still for a moment. What he sent on another device may be what comes.
     */
    private fun isUnsettled(i: Int, step: Step, look: Look, n: Int, now: Long): List<RunEffect>? {
        val p = openerOf(i) ?: return null
        if (step.onlyLeaves || !Persons.isChat(look) || (p until i).any { reach.out[it] } || outsFrom(i).isEmpty()) return null
        if (unsettled?.i != p) unsettled = Unsettled(p, now)
        val u = unsettled ?: return null
        val talk = ChatLines.talk(look, n)
        val isNew = talk != u.talk
        if (isNew) {
            // The first look isn't a change.
            if (u.talk != null) u.changedAt = now
            u.talk = talk
        }
        val line = if (u.isPassed) null else ChatLines.updating(look, n)
        val known = steps[i].step.mark?.screen?.texts.orEmpty()
        if (line != null) u.changedAt = now
        val since = now - u.since
        if (line != null && hash.line(line).let { it == null || it !in known } && !Network.isMissing(line)) {
            if (since < UPDATES_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
            // It may stand there for ever. After that he has seen it.
            u.isPassed = true
            // Beside her name in one piece it is most often what she does, and that may take her long. What was to come is there by now.
            if (!ChatLines.isMaybeHers(look, line)) return ask(i, Question.Show(step), now)
        }
        return if (u.changedAt >= 0 && now - u.changedAt < QUIET_MILLIS && since < TALKS_MILLIS) listOf(RunEffect.LookIn(patience.fast)) else null
    }

    /** The chat behind step [i], since something was to go out there for the first time. */
    private class Unsettled(val i: Int, val since: Long) {
        var talk: Int? = null
        var changedAt = -1L
        var isPassed = false
    }
    private var unsettled: Unsettled? = null

    /** Which of his accounts he pointed at in a list with both, as a hash. */
    private val mixedFine = HashSet<Long>()

    /** He was looked for by typing. A message to the one before that went out with Enter is no search, also where the list stands beside the chat. */
    private fun isAfterTyping(i: Int): Boolean =
        steps.getOrNull(i - 1)?.step?.kind.let { it == StepKind.TYPE || it == StepKind.ENTER } && !reach.out[i - 1]

    /** What is written here is sent to the same person right after it. */
    private fun goesOutNow(i: Int): Boolean =
        (i + 1 until steps.size).takeWhile { steps[it].step.kind !in outOfRow && steps[it].step.kind != StepKind.TYPE }
            .any { steps[it].step.once && !isLeftOut(it) }

    /** He may have been quicker than we were. One question more is better than a second message. */
    private fun mayBeDone(i: Int, step: Step, look: Look): Boolean = if (!step.once) {
        // A ready answer or a heart is gone with one press of his finger.
        reach.out[i] && fingers.mayHaveSent(isTextThere = false) && touchedOn?.let { aftermath.mayBeSent(it, look) } == true
    } else {
        (fingers.mayHaveSent(isTextThere = SentText.typed(look).isNotEmpty()) || touchedOn?.let { aftermath.mayBeSent(it, look) } == true)
    }

    /** Something would go out that wasn't there in the show: a text he had begun, or somebody who is still checked from the last time. */
    private fun hasMore(i: Int, step: Step, look: Look, n: Int): Boolean {
        val mark = step.mark ?: return false
        // "Save" takes along what is left in the other fields, too.
        if (mark.filled?.let { SentText.strange(look, ownTexts) > it } == true) return true
        if (!step.onlyLeaves && isAfterTyping(i) && !writesOn(i) && hasOldNumber(look, mark)) return true
        if (reach.out[i] && !step.onlyLeaves && (!hasWritten(i) && isForAnother(i, look, mark.screen) || isTickedToo(i, look, mark))) return true
        return step.once &&
            (
                isSomebodyLeft(i, look, mark.checks.orEmpty()) || Crowd.hasMore(look, picked(i).size + ticked(i).size, mark.checks.orEmpty(), hash) ||
                    SentText.isInOtherMode(look, n, mark.screen, hash, called(i), allCalled(), pressedHere(i)) && !isOwnMode(i) ||
                    SentText.hasPictures(look, n, mark.screen, hash) || SentText.hasCounted(look, n, shownLines(), hash) ||
                    SentText.speaksAsAnother(look, n, mark.screen, hash) ||
                    isSomebodyNamed(i, look, n, mark.screen) ||
                    mark.checks?.let { (look.checks(hash) - it).isNotEmpty() } == true ||
                    mark.chips?.let { known -> Persons.chips(look).any { hash.of(Clean.text(it)) !in known && !isChosen(i, it) } } == true
                )
    }

    private fun pressedHere(i: Int): Set<String> = (maxOf(reach.opener[i], 0)..i).map { steps[it].step }
        .filter { it.kind == StepKind.PRESS && !it.onlyLeaves }.mapNotNullTo(HashSet()) { it.mark?.name?.let(Clean::text)?.ifEmpty { null } }

    /** "In reply to: …" stands there since the press on "Reply" that belongs to this task. Before that press nothing stood there. */
    private fun isOwnMode(i: Int): Boolean = freeBefore?.let { it > reach.opener[i] && it in 0 until i } == true

    /** Something went out on this page already. "Sent to Ben" may still be about the one before. */
    private fun hasWritten(i: Int): Boolean = (maxOf(reach.opener[i], 0) until i).any { steps[it].step.once && steps[it].key in sent }

    /** "To: Anna" stood there in the show, or the name of another friend of this task, and today "To: Ben" stands in its place. */
    private fun isForAnother(i: Int, look: Look, known: ScreenPrint): Boolean {
        val p = openerOf(i) ?: return false
        if (nameBehind(p) == null || steps[p].step.values.byPosition) return false
        val his = called(i)
        return Addressed.isForAnother(look, his, (his + allCalled()).distinct(), known, hash)
    }

    /** What the one is called today whose page is open, and what everybody of this task is called. */
    private fun called(i: Int): List<String> =
        listOfNotNull(personOf(i), steps[i].step.person, openerOf(i)?.let(::nameBehind), row).map(Clean::text).filter { it.isNotEmpty() }.distinct()

    private fun allCalled(): List<String> = steps.indices.filter { opensPage(it) }.mapNotNull(::nameBehind).map(Clean::text).distinct()

    /** What the row or the thing is called that opened the page of somebody. */
    private fun nameBehind(p: Int): String? = steps[p].step.mark?.let { m ->
        m.row?.name
            ?: m.takeIf { opensByName(p) }?.let { it.title ?: it.text ?: it.description }
    }

    private fun opensPage(p: Int): Boolean = reach.opener.any { it == p } || steps.indices.any { it > p && buttonTo(it) == p }

    /** Something with a tick stands on his page, and in the show it had none or wasn't there: "Show it to everybody, too". */
    private fun isTickedToo(i: Int, look: Look, mark: Mark): Boolean =
        steps[i].step.let { !it.once && it.kind == StepKind.PRESS || it.kind == StepKind.ENTER } && openerOf(i) != null &&
            look.ticked().any { t -> hash.line(t).let { it != null && if (mark.checks != null) it !in mark.checks.orEmpty() else it !in mark.screen.texts } }

    /** Several were ticked, and one more has the same mark: he is still chosen from the last time, perhaps far down in the list. */
    private fun isSomebodyLeft(i: Int, look: Look, known: Set<Long>): Boolean {
        val ours = picked(i)
        // Behind a row stands his own page. A name at the top of a page with ticks is only what that page is called.
        if (ours.isEmpty() || steps[i].step.person?.let { p -> ours.any { Compare.names(p, it) } } == true) return false
        val lists = look.screen.nodes.indices.filter { look.screen.nodes[it].role.holdsRows && look.visible(it) }
        val here = lists.flatMap(look::rows).filter { r ->
            (sequenceOf(r.node) + look.screen.below(r.node)).any {
                look.screen.nodes[it].checked == true ||
                    look.screen.nodes[it].selected
            }
        }.map { it.name.orEmpty() }
        val far = (i - 1 downTo 0).takeWhile {
            !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP
            // Beside the chat the list marks the one that is open. That is no tick.
        }.filter { decidesWho(it) && !(steps[it].step.expected.newScreen && opensHim(it)) }.flatMap { walkOf(it).marked }
        return (here + far).any { n -> n.isNotBlank() && hash.line(n) !in known && ours.none { Compare.names(n, it) || CalledToday.isSameButStreak(n, it) } }
    }

    /**
     * "Zoe, Anna, Ben" beside "Send", and nobody chose Zoe today. Her row may be far away. That she stood in the list in the show, too, says
     * nothing: only a line that stood there just like this is fine.
     */
    private fun isSomebodyNamed(i: Int, look: Look, n: Int, known: ScreenPrint): Boolean {
        val ours = (picked(i) + ticked(i)).map { it.lineSequence().first().trim() }.filter { it.isNotEmpty() }
        if (ours.isEmpty()) return false
        val nodes = look.screen.nodes
        val box = nodes[n].box
        fun isOurs(part: String) = ours.any { Compare.names(part, it) || CalledToday.isSameButStreak(part, it) }
        return nodes.indices.filter { look.visible(it) && !nodes[it].editable && look.rowOf(it) == null && nodes[it].box.centerY in box.top..box.bottom }
            .mapNotNull { nodes[it].text }.map { t ->
                // The second line of a title says what he is doing right now, unless it is somebody of this task.
                t.lines().takeIf { l -> l.size == 2 && Persons.isSubtitle(l[1]) && allCalled().none { Compare.names(it, l[1]) } }?.first() ?: t
            }.filter { hash.line(it) !in known.texts }.map { t -> t.split(", ", "\n").map(String::trim).filter { it.any(Char::isLetter) } }
            .any { all -> all.any(::isOurs) && all.any { p -> !isOurs(p) && '…' !in p } }
    }

    /**
     * "5" minutes were written in the show, and "0" stood beside it for the seconds. Today "45" from the last time stands there, and they would go along
     * as five minutes and 45 seconds. What was nothing in the show has to be nothing again.
     */
    private fun hasOldNumber(look: Look, mark: Mark): Boolean {
        if (nothings.none { look.stoodAs(it, hash) in mark.stood }) return false
        return SentText.typed(look).map { Clean.text(it.text) }.any { t ->
            t.length <= 3 && t.all(Char::isDigit) && t.any { it != '0' } && t !in ownTexts && look.stoodAs(t, hash) !in mark.stood
        }
    }

    /** What stands in the next field is written over in a moment. */
    private fun writesOn(i: Int): Boolean =
        step(i).isTyping || !step(i).expected.newScreen && !step(i).once && steps.getOrNull(i + 1)?.step?.isTyping == true

    private val nothings = listOf("0", "00", "000")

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
        val boxes = ticked(i)
        val ours = picked(i) + boxes
        val hashes = ours.flatMapTo(HashSet()) { p -> listOf(Clean.text(p), Numbers.withoutNews(Clean.text(p))).map { MarkMaker.choiceHash(it, hash) } }
        // A habit is ticked on the day that is open in the line of days, and tomorrow that is the next one. What is booked has its one day.
        val today =
            look.chosenAround(n, hash, withDays = step.once) { now ->
                ours.any { Compare.names(now, it) || CalledToday.isSameButStreak(now, it) } || isTickedToday(look, now, boxes)
            } -
                hashes
        if (today in known) return false
        val off = look.notChosenAround(n, hash, withDays = step.once)
        return known.map { it - hashes }.none { k -> (today - k).isEmpty() && (k - today).none { it in off } }
    }

    /** The rows that were picked for the next thing that goes out. */
    private fun picked(i: Int): List<String> = (i - 1 downTo 0).takeWhile { !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP }
        .mapNotNull { k -> steps[k].step.takeIf { it.kind in ticking }?.mark?.row?.takeIf { it.whole }?.name }

    /** The task ticked "Ben 14" as "Ben 15", because nobody is called "Ben 14" today. */
    private fun isTickedToday(look: Look, now: String, boxes: List<String>): Boolean = boxes.any { was ->
        val name = Clean.text(was)
        Numbers.without(name).let { it.isNotEmpty() && it != name && it == Numbers.without(Clean.text(now)) } &&
            look.screen.nodes.indices.filter { look.screen.nodes[it].checkable && look.visible(it) }.map { Clean.text(look.face(it).name) }
                .let { all -> name !in all && all.count { Numbers.without(it) == Numbers.without(name) } == 1 }
    }

    /** Boxes with a name of their own, in no list: "Ben 14", tomorrow "Ben 15". */
    private fun ticked(i: Int): List<String> = (i - 1 downTo 0).takeWhile { !steps[it].step.once && steps[it].step.kind != StepKind.OPEN_APP }
        .mapNotNull { k -> steps[k].step.takeIf { it.kind == StepKind.SET_SWITCH && it.values.switchOn != false && it.mark?.row == null }?.mark?.name }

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
    private fun otherAccount(look: Look): String? {
        val t = task?.takeIf { it.warnBeforeRun } ?: return null
        val account = Persons.account(look) ?: return null
        val today = hash.exactly(account) ?: return null
        val known = t.flat.flatMap { f -> f.step.learned.map { it.mark.account } + f.step.mark?.account }.filterNotNull()
        val isFine =
            known.isEmpty() || today in known || hash.asBefore(account) in known ||
                t.flat.any { f -> f.step.mark?.screen?.texts.orEmpty().contains(hash.of("account: $account")) }
        return account.takeIf { !isFine && accounts.add(today) }
    }

    /** Only the row that opens somebody. A sticker out of a grid is a row as well. */
    private val Step.opensSomebody: Boolean get() = kind == StepKind.PICK_IN_LIST && person == null

    /**
     * The button says already what it says after the press, and we didn't press it. So his finger did, and only the chat tells what went out. Other
     * words than those of the task are no reason to say that it is done.
     */
    private fun hisPress(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        val text = typedFor(i)
        if (!step.once || !reach.out[i] || step.doer == Doer.USER || text == null || !Persons.isChat(look) || steps[i].key in sent) return null
        if (!SentText.isFromToday(look, text)) return askIfDone(i, step, now).takeIf { SentText.hasDay(look) }
        sent += steps[i].key
        hisOwn(steps[i].step)
        writeDown(i, now, isHis = true)
        return null
    }

    /** The first step after opening the app isn't needed any more, and the button of the next one is here. */
    private fun isOnePageFurther(i: Int, look: Look): Boolean {
        val next = steps.getOrNull(i + 1)?.step ?: return false
        if (steps.getOrNull(i - 1)?.step?.kind != StepKind.OPEN_APP || reach.out[i] || next.kind == StepKind.OPEN_APP || next.onlyLeaves) return false
        return seeker?.isOnePageFurther(look) == true && finder.find(look, step(i + 1), hash, title = titleOf(i + 1)) is Answer.Found
    }

    private fun askIfDone(i: Int, step: Step, now: Long): List<RunEffect> = ask(i, Question.DidItWork(step, byUser = true), now)

    /** The name of the row around this. */
    private fun whoIsIn(look: Look, n: Int): String? = rowOf(look, n)?.name

    private fun rowOf(look: Look, n: Int?): Row? =
        n?.takeIf { it in look.screen.nodes.indices }?.let(look::rowOf)?.let { (list, r) -> look.rows(list).firstOrNull { it.node == r } }

    /**
     * Many buttons say that they can be held, and do nothing when they are told to. Under a finger they do what they did in the show: open
     * their menu, or count it as a press when it goes up.
     */
    private fun isHeld(step: Step): Boolean = step.kind == StepKind.HOLD && !refused

    /** Things that never said they can be pressed only react to a finger. */
    private fun canPress(look: Look, n: Int, step: Step): Boolean =
        look.screen.upwards(n).any { look.screen.nodes[it].let { x -> if (step.kind == StepKind.HOLD) x.longClickable else x.clickable } }

    /** "Production date" is a field that only opens a calendar. Told to press it, many apps just put the cursor in, and a finger opens it. */
    private fun isDoorLikeAField(step: Step, look: Look, n: Int): Boolean =
        step.kind == StepKind.PRESS && look.screen.nodes[n].editable && step.expected.newScreen && !step.once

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
                val way = way(a, now)
                if (step?.values?.appPackage != now.screen.packageName || Guard.finger(now, way) != null) return null
                if (a is Action.SwipeOver && a.toX != null && Carrying.isOdd(now, way) != null) return null
                // A window can come up in the last moment.
                if (step.isByPlace && (s !is RunState.Pressing || isInTheWay(s.i, step, now))) return null
                null
            }

            is Action.Press, is Action.Write, is Action.Enter -> {
                val n = a.node?.let { SameThing.find(old, it, now) } ?: return null
                if (Guard.press(now, n) != null) return null
                if (step != null && !isStillRight(s, step, now, n)) return null
                if (step != null && s is RunState.Pressing && doubts(step, now, n).isNotEmpty()) return null
                n
            }

            is Action.Carry -> {
                val new = Carrying.again(a, old, now) ?: return null
                if (step != null && s is RunState.Pressing && (!isStillRight(s, step, now, new.node) || doubts(step, now, new.node).isNotEmpty())) return null
                before = now
                node = new.node
                last = now
                return new
            }

            else -> return a
        }
        if (s is RunState.Pressing) {
            if (step?.person?.let { !Persons.isFor(now, it) } == true) return null
            // It came from another device in the last moment.
            if (there != null && step?.doer == Doer.APP && !sendAgain && !mayRepeat && whom(s.i) !in mayTwice && isToday(s.i, now, there)) return null
            // Something was hung at the field, or the chat has begun to look for new messages.
            if (there != null && step?.doer == Doer.APP && step.once &&
                step.mark?.let { SentText.hasPictures(now, there, it.screen, hash) } == true
            ) {
                return null
            }
            if (there != null && step?.doer == Doer.APP && unsettled?.isPassed == false && Persons.isChat(now) && outsFrom(s.i).isNotEmpty() &&
                ChatLines.updating(now, there).let { it != null && ChatLines.updating(old, e.action.node ?: there) == null && !Network.isMissing(it) }
            ) {
                return null
            }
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
        else -> seeker?.isStill(now, n) ?: true ||
            step.mark?.let { it.title ?: it.text }?.let { steps[s.i].key in alone && isAloneWith(now, n, Clean.text(it)) } == true ||
            steps[s.i].key in alone && inNoRow(s.i, now, now.screen.nodes.indices.filter { now.visible(it) && now.screen.nodes[it].clickable }) == n
    }

    private fun acted(s: RunState, how: Outcome, now: Long): List<RunEffect> {
        if (how == Outcome.DONE || how == Outcome.UNSURE) {
            didAt = now
            didIn = index()
        }
        if (s is RunState.Finding && acting) {
            acting = false
            freedAt = now
            states?.begin(now)
            if (how == Outcome.CHANGED || how == Outcome.CANCELLED) closing = null
            if (how == Outcome.CHANGED || how == Outcome.REFUSED || how == Outcome.HIS) seeker?.missed(isRefused = how != Outcome.CHANGED)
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
            states?.let { if (step.kind in offPage || step.expected.newScreen || step.mark?.role == Role.TAB) it.begin(now) else it.pressedHere() }
            state = RunState.Verifying(i)
            stateSince = now
            return listOf(RunEffect.LookIn(patience.fast))
        }
        return when (how) {
            Outcome.CANCELLED -> pause(RunState.Finding(i), now)

            Outcome.HIS -> yourTurn(i, YourTurnReason.CHOSEN, node, before, now, blocks = false)

            Outcome.CHANGED -> {
                // The page moved in the last moment. Look again, as if nothing had happened.
                seeker = null
                state = RunState.Finding(i)
                if (++refusals > MAX_REFUSALS) ask(i, Question.Show(step), now) else listOf(RunEffect.LookIn(patience.fast))
            }

            else -> when {
                step.kind == StepKind.OPEN_APP -> failed(FailReason.NOT_OPENED, i, now)

                step.kind == StepKind.TYPE || step.kind == StepKind.ENTER -> yourTurn(i, YourTurnReason.KEYBOARD, node, before, now, blocks = false)

                // No place for a finger on it. Then the app is asked to take it as held.
                !byFinger && !refused && isHeld(step) -> {
                    refused = true
                    seeker = null
                    state = RunState.Finding(i)
                    listOf(RunEffect.LookIn(patience.fast))
                }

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
        if (reach.out[i]) sent += steps[i].key
        fingers.isOut(i, types = step.kind == StepKind.TYPE, once = step.once)
        // "Share" on the first page goes to nobody yet, whatever stands above it.
        val isFirst = steps.getOrNull(i - 1)?.step?.kind == StepKind.OPEN_APP && before?.let(Persons::isChat) != true && !reach.isInRow(i)
        if (reach.out[i] && !isFirst) writeDown(i, now, isHis = false)
    }

    /** From now on the pages are asked whether it really went. */
    private fun writeDown(i: Int, now: Long, isHis: Boolean) {
        val step = steps[i].step
        // "End" on the page of a call: the one who was called is written down already.
        if (reach.opener[i].let { it in 0..<i && reach.out[it] }) return
        val text = (if (step.once) typedFor(i) else null) ?: step.mark?.name?.takeUnless { step.once }
        // "Share" only leads to the page on which they are ticked.
        val next = (i + 1 until steps.size).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }
        val tick = next.firstOrNull { steps[it].step.kind in ticking && steps[it].step.person == null && !steps[it].step.expected.newScreen }
        if (step.once && step.expected.newScreen && tick != null && picked(i).isEmpty() && next.firstOrNull {
                steps[it].step.once
            }?.let { it > tick } == true &&
            next.takeWhile { it < tick }.none { steps[it].step.onlyLeaves }
        ) {
            return
        }
        val button = node.takeIf { reach.isInRow(i) && !step.expected.newScreen }
        // In a heap of buttons without rows only the page of today says whose it was.
        val people = reached(i).ifEmpty { listOfNotNull(button?.let { before?.owner(it) }?.let { setOf(it.name) }) }
        post.wentOut(i, people, text, before, now, button, isHis, isTyped = step.once)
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

        Outcome.CHANGED, Outcome.CANCELLED, Outcome.HIS -> false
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
        if (hisOut == i) return unproven(i, step, old, look, since, now) ?: next(now)
        // Somebody may answer at once, and then the page looks different again.
        if (reach.out[i] && isSurelyOut(i, step, old, look)) wasSeen = steps[i].key
        return when (aftermath.check(step, old, node, look, since)) {
            // It says "Sending…". Whoever leaves now never hears that it didn't go out.
            After.FINE -> if (post.isOnItsWay(now) || (i + 1 >= steps.size || isLeavingHim(i + 1)) && post.mustStay(look, now) ||
                isStillClosing(i, step, old, look, since)
            ) {
                listOf(RunEffect.LookIn(patience.fast))
            } else {
                if (reach.out[i] && typedFor(i)?.let { SentText.isForLater(listOfNotNull(old, cameFrom), look, it, step.mark?.came.orEmpty(), hash) } == true) {
                    post.isForLater(i)
                }
                notTicked(i, step, old, look, since, now) ?: unproven(i, step, old, look, since, now) ?: cameNothing(i, step, old, look, since, now)
                    ?: worked(i, step, since, now)
            }

            After.WAIT -> listOf(RunEffect.LookIn(if (since < patience.fastFor) patience.fast else patience.slow))

            After.NOTHING -> nothingHappened(i, step, look, now, since)

            After.FAILED -> if (sayWho(i, step, old, look) ||
                post.isStillWaiting(i)
            ) {
                next(now)
            } else {
                ask(i, Question.DidItWork(step), now).also { pageSaidNo = true }
            }
        }
    }

    /**
     * "Save" has emptied the field, and the page is still there. Whoever leaves the app now finds it there when he comes back, and doesn't
     * know where he is.
     */
    private fun isStillClosing(i: Int, step: Step, old: Look, look: Look, since: Long): Boolean =
        step.expected.newScreen && since < SLOW_TO_CLOSE && steps.getOrNull(i + 1)?.step?.kind.let { it == StepKind.OPEN_APP || it == StepKind.HOME } &&
            look.screen.packageName == old.screen.packageName && !aftermath.isNewPage(old, look) && !aftermath.isThere(step, old, look)

    /** He was asked for a picture without a name, and what he pressed put nothing into the chat. Perhaps it was only the way to it. */
    private fun cameNothing(i: Int, step: Step, old: Look, look: Look, since: Long, now: Long): List<RunEffect>? {
        if (shownOut != i || !Persons.isChat(old) || !Persons.isChat(look)) return null
        val was = SentText.chatList(old)?.let(old::signatureOf) ?: return null
        if (SentText.chatList(look)?.let(look::signatureOf) != was || isSurelyOut(i, step, old, look)) return null
        if (since < ARRIVES_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        shownOut = -1
        return ask(i, Question.DidItWork(step), now).also { isUnproven = true }
    }

    /**
     * An empty field and another page say that the app heard the press, and not that anything went out. For that the message has to stand in
     * the chat as it did in the show, and no window may lie on the page that asks for something. Null when there is nothing to doubt.
     */
    private fun unproven(i: Int, step: Step, old: Look, look: Look, since: Long, now: Long): List<RunEffect>? {
        val isOut = reach.out[i] && post.knows(i)
        if (!isOut && !(hasShownIt(step) && nameAt(i, old) != null)) return null
        val text = typedFor(i).takeIf { step.once }
        // He is seen only after he pressed. Then nobody knows what stood there before.
        val wasTyped = text != null && Persons.isChat(old) && SentText.typed(old).any { Clean.text(it.text) == Clean.text(text) }
        if (wasTyped && SentText.looksTheSame(old, text.orEmpty())) return null
        val stood = wasTyped && hash.of(SentText.STANDS) in step.mark?.came.orEmpty()
        // "Save" keeps something for himself and goes to nobody. The line about it may be gone before anybody looks.
        val isTold = step.mark?.came.orEmpty().any(hash::isPassing) &&
            !(nameAt(i, old) == null && !Persons.isChat(old) && Harmless.onlySaves(step.mark?.text ?: step.mark?.description.orEmpty()))
        if (sayWho(i, step, old, look)) return null
        val isHere = wasSeen == steps[i].key || isSurelyOut(i, step, old, look)
        // A sticker leaves no words. What stands below it does.
        val isAskedAbout =
            !isHere && isOut && text == null &&
                SentText.beside(listOfNotNull(old, cameFrom), look, null, step.mark?.came.orEmpty(), hash) == SentText.Beside.SENTENCE
        if (isHere || isAskedAbout) {
            if (!isOut || !Persons.isChat(look) || post.hasSign(i) || post.isStillWaiting(i) || text != null && !stood) return null
            return when (SentText.beside(listOfNotNull(old, cameFrom), look, text, step.mark?.came.orEmpty(), hash)) {
                SentText.Beside.AS_ALWAYS -> null

                SentText.Beside.NEW -> if (since < SETTLES_MILLIS) listOf(RunEffect.LookIn(patience.fast)) else null

                // The app wants to look at it first, or it says why it didn't take it. Nobody can list these sentences.
                SentText.Beside.SENTENCE -> if (since < STANDS_MILLIS) {
                    listOf(RunEffect.LookIn(patience.fast))
                } else if (askedOut.add(steps[i].key)) {
                    pressedAt = stateSince
                    ask(i, Question.DidItWork(step), now).also { isUnproven = true }
                } else {
                    null
                }

                SentText.Beside.BUTTON -> {
                    post.isLost(i)
                    null
                }
            }
        }
        val asks = (hasNewWindow(old, look) || text == null && isOut && wantsToSend(i, old, look)) && !nextIsHere(i, look) &&
            // The very window that opened in the show, and with it he was done.
            !(text == null && i + 1 >= steps.size && aftermath.isThere(step, old, look))
        // After his "no" he pressed it himself, and what came in the show didn't come again.
        val isHisAgain = hisOut == i && doubted && hasShownIt(step) && nameAt(i, old) != null
        // His own press sent an empty field once more, and the words still don't stand in the chat.
        val isStillGone =
            hisOut == i && doubted && text != null && !wasTyped && Persons.isChat(look) && hash.of(SentText.STANDS) in step.mark?.came.orEmpty() &&
                !SentText.isFromToday(look, text)
        val isMissing = look.screen.packageName == old.screen.packageName && (isOut && !post.isHeard(i) || isHisAgain) &&
            (isTold || isAsBefore(step, old, look) || isStillGone || stood && Persons.isChat(look) || doubted && hisOut == i && (text == null || wasTyped))
        if (!asks && !isMissing) return null
        // He deals with the window himself, and that takes as long as it takes.
        val limit = if (hisOut == i && asks) {
            HIS_WINDOW_MILLIS
        } else if (asks) {
            WINDOW_MILLIS
        } else {
            ARRIVES_MILLIS
        }
        if (since < limit) return listOf(RunEffect.LookIn(patience.fast))
        if (!askedOut.add(steps[i].key)) {
            isLost(i, old)
            return next(now)
        }
        pressedAt = stateSince
        return ask(i, Question.DidItWork(step), now).also { isUnproven = true }
    }

    /** The page names the ones who didn't get it. The others have it. */
    private fun sayWho(i: Int, step: Step, old: Look, look: Look): Boolean {
        if (!reach.out[i]) return false
        val lines = SentText.passing(look, old.lines(hash), hash)
        val came = step.mark?.came.orEmpty()
        if (post.isNamed(i, lines, came.any(hash::isPassing))) return true
        // One press went to several, and the line that something went wrong has no name in it. A question about all of them has no right answer,
        // so each of them is named, and he looks there.
        if (!post.isToSeveral(i) || lines.none { hash.passing(it) !in came && Aftermath.saysNo(it) }) return false
        post.isLost(i)
        return true
    }

    /** In the show the button said something else afterwards, or a line came. So the press did something that can be seen. */
    private fun hasShownIt(step: Step): Boolean = step.kind == StepKind.PRESS && step.doer == Doer.APP && !step.onlyLeaves && !step.expected.newScreen &&
        (step.mark?.after?.let { it.text != null || it.description != null } == true || !step.mark?.came.isNullOrEmpty())

    /** The step that opened the page of somebody, on which step [i] is done. */
    private fun openerOf(i: Int): Int? = reach.opener[i].takeIf { it >= 0 }
        ?: (i - 1 downTo 0).takeWhile { steps[it].step.kind !in offPage && !steps[it].step.onlyLeaves }
            .firstOrNull { steps[it].step.kind == StepKind.PICK_IN_LIST && steps[it].step.expected.newScreen }
            ?.takeUnless { p -> (p + 1 until i).any { ledOutOf(p, it) } }

    /** "Save" on the page behind a row closed that page, and the one before it came back. What is done after that is no longer done behind the row. */
    private fun ledOutOf(p: Int, k: Int): Boolean {
        val page = steps[k].step.expected.takeIf { it.newScreen }?.screen ?: return false
        if (Reach.isSame(page, steps[p].step.expected.screen)) return false
        return (p downTo 0).takeWhile { steps[it].step.kind !in offPage }.any { Reach.isSame(steps[it].step.mark?.screen, page) }
    }

    /** "Write Anna" led to her page, in an app that doesn't say what a row is. */
    private fun buttonTo(i: Int): Int? {
        val name = steps[i].step.person ?: return null
        return (i - 1 downTo 0).takeWhile { !steps[it].step.onlyLeaves && steps[it].step.kind !in offPage }
            .firstOrNull { steps[it].step.kind == StepKind.PRESS && steps[it].step.expected.newScreen }
            ?.takeIf { k -> steps[k].step.mark?.row == null && Clean.text(steps[k].step.mark?.name).let { " $it ".contains(" ${Clean.text(name)} ") } }
    }

    /** The name on the line of a button, as it stands on this page. The task has only its hash. */
    private fun nameOnLine(i: Int, look: Look?): String? {
        val line = steps[i].step.mark?.line ?: return null
        val nodes = look?.screen?.nodes ?: return null
        val all = nodes.indices.filter(look::visible).flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }.flatMap { listOf(it) + it.split("\n") }
        return all.firstOrNull { MarkMaker.nameHash(it, hash) == line }?.trim()
    }

    /** "Wave to Anna", "Wave to Ben": what differs in buttons that are called alike is the friend. */
    private fun nameInButton(i: Int): String? {
        fun called(k: Int) = steps[k].step.takeIf { it.once && it.kind == StepKind.PRESS && it.mark?.row == null && reach.opener[k] < 0 }?.mark?.name
        val mine = called(i)?.let(Clean::text) ?: return null
        val others = steps.indices.filter { it != i }.mapNotNull(::called).map(Clean::text).filter { it != mine }
        val start = others.maxOfOrNull { mine.commonPrefixWith(it).substringBeforeLast(' ', "").length } ?: return null
        val end = others.maxOf { mine.commonSuffixWith(it).substringAfter(' ', "").length }
        val rest = if (start >= end) mine.drop(start) else mine.dropLast(end)
        val name = rest.trim { !it.isLetterOrDigit() }
        return name.takeIf { maxOf(start, end) > 0 && it.any(Char::isLetter) }?.let { n ->
            steps[i].step.mark?.name?.let { all ->
                all.indexOf(n, ignoreCase = true).takeIf { it >= 0 }?.let { all.substring(it, it + n.length) }
            } ?: n
        }
    }

    /** Whose row or page a button is on. */
    private fun nameAt(i: Int, look: Look?): String? =
        personOf(i) ?: nameOnLine(i, look) ?: nameOnLine(i, before)
            ?: node?.takeIf { it in look?.screen?.nodes?.indices ?: IntRange.EMPTY }?.let { look?.owner(it)?.name }
            ?: steps[i].step.mark?.row?.name
            ?: openerOf(i)?.takeIf { !steps[it].step.values.byPosition && opensByName(it) }?.let(::nameBehind)
            ?: look?.takeIf(Persons::isChat)?.let(Persons::heading) ?: openerOf(i)?.let { p -> steps[p].step.mark?.row?.name }

    /** He didn't get it, and he is named at the end. */
    private fun isLost(i: Int, look: Look?) {
        if (post.knows(i)) post.isLost(i) else nameAt(i, look)?.let { notes += RunNote.NotSent(it) }
    }

    /** The message stands there now, the button in his row says something else, or what came in the show came again. */
    private fun isSurelyOut(i: Int, step: Step, old: Look, look: Look): Boolean {
        val text = typedFor(i).takeIf { step.once }
        if (text != null && Persons.isChat(old) && SentText.wentOut(old, look, text)) return true
        val came = step.mark?.came.orEmpty()
        if (came.any(hash::isPassing) && SentText.passing(look, emptySet(), hash).any { hash.passing(it) in came }) return true
        return came.isNotEmpty() && (look.lines(hash) - old.lines(hash)).any { it in came } || post.hasChanged(i) ||
            // "Send" is the microphone again as soon as the field is empty. In the show the message stood there as well.
            saysAfter(step, old, look) && !(text != null && Persons.isChat(old) && hash.of(SentText.STANDS) in came)
    }

    /** In the show the heart was called something else after the press. Today it stands there and is called what it was called before. */
    private fun isAsBefore(step: Step, old: Look, look: Look): Boolean {
        val after = step.mark?.after ?: return false
        val was = node?.let { old.screen.nodes.getOrNull(it) } ?: return false
        if (step.once || after.text == null && after.description == null) return false
        if (Clean.text(after.text) == Clean.text(was.text) && Clean.text(after.description) == Clean.text(was.description)) return false
        return look.screen.nodes.any { it.box == was.box && it.role == was.role && it.text == was.text && it.description == was.description }
    }

    /** The very button says now what it said after the show. */
    private fun saysAfter(step: Step, old: Look, look: Look): Boolean {
        val after = step.mark?.after ?: return false
        val box = node?.let { old.screen.nodes.getOrNull(it)?.box } ?: return false
        return look.screen.nodes.any { n ->
            n.box.centerX in box.left..box.right && n.box.centerY in box.top..box.bottom &&
                (
                    after.text != null && Compare.texts(n.text, after.text) == TextMatch.SAME ||
                        after.description != null && Compare.texts(n.description, after.description) == TextMatch.SAME
                    )
        }
    }

    /** A window lies on the page that wasn't there before the press, with something to press in it. */
    private fun hasNewWindow(old: Look, look: Look): Boolean {
        fun windows(
            l: Look,
        ) = l.screen.windows.indices.filter { w -> l.screen.windows[w].let { it.kind == WindowKind.APP && it.box.area * 10 <= l.area.area * 8 } }
            .filter { w -> l.screen.nodes.indices.any { l.screen.nodes[it].window == w && l.screen.nodes[it].clickable } }
        return old.screen.packageName == look.screen.packageName && windows(look).size > windows(old).size
    }

    /** Every line that stood on a page of this task before. */
    private fun shownLines(): Set<Long> = task?.flat.orEmpty().map { it.step }
        .flatMap { s -> (listOfNotNull(s.mark) + s.learned.map { it.mark }).map { it.screen } + listOfNotNull(s.expected.screen) }
        .flatMapTo(HashSet()) { it.texts }

    /** A press on a sticker sent it in the show. Today it only stands there large, with "Send sticker" below it. */
    private fun wantsToSend(i: Int, old: Look, look: Look): Boolean {
        if (Meaning.SEND in Label(steps[i].step.mark?.name).reading.meanings) return false
        val known = steps[i].step.let { s -> s.expected.screen?.texts.orEmpty() + s.mark?.screen?.texts.orEmpty() } + shownLines() +
            old.screen.nodes.indices.flatMap(old::namesOf).mapNotNull(hash::line)
        return look.screen.nodes.indices.any { k ->
            look.pressable(k) == k && look.visible(k) && look.namesOf(k).let { all ->
                all.isNotEmpty() && all.none { hash.line(it) in known } && all.any { Meaning.SEND in Label(it).reading.meanings }
            }
        }
    }

    /** "At most three" came up instead of the tick. The window may have an answer, and after that the row is looked at once more. */
    private fun notTicked(i: Int, step: Step, old: Look, look: Look, since: Long, now: Long): List<RunEffect>? {
        if (step.once || reach.out[i] || step.kind !in ticking || !hasNewWindow(old, look) || step.expected.newScreen && nextIsHere(i, look)) return null
        val was = node?.let { isTicked(old, it) } ?: return null
        if (was || step.values.switchOn == false) return null
        if (since < WINDOW_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        if (tickAgain == i) {
            tickAgain = -1
            val name = personOf(i) ?: step.mark?.row?.name ?: step.mark?.name
            val isForSomebody = (i + 1 until steps.size).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }.any { reach.out[it] }
            if (steps[i].member != null || name == null || !isForSomebody) return skipPerson(i, RunNote.Skipped(name.orEmpty()), now)
            // The others can still get theirs, and he is named at the end.
            notes += RunNote.Skipped(name)
            return next(now)
        }
        return goTo(i, now).also { tickAgain = i }
    }

    /** After this step his chat isn't there any more, and nobody hears what becomes of the message in it. */
    private fun isLeavingHim(i: Int): Boolean = steps[i].step.let { s ->
        s.doer == Doer.APP &&
            (
                s.kind in offPage || s.onlyLeaves || opensByName(i) ||
                    // On a wide page the list stays beside the chat, and only the chat is another one.
                    s.kind == StepKind.PICK_IN_LIST &&
                    (s.expected.newScreen && s.person == null || s.mark?.row?.name?.let { !post.isLast(it) } == true && last?.let(Persons::beside) != null)
                )
    }

    private fun isTicked(look: Look, n: Int): Boolean? = look.stateHolder(look.rowOf(n)?.second ?: n)?.let { look.screen.nodes[it].checked == true }

    /** The expected thing happened, so long after the press. */
    private fun worked(i: Int, step: Step, since: Long, now: Long): List<RunEffect> {
        if (secondTry && usedMark == null && isNotHisPage(i)) {
            ledAt = i
            return goTo(i, now)
        }
        val known = advice?.takeIf { it.first == i }?.let { (_, c) -> learn(i, c.at, c.node, now) }.orEmpty()
        advice = null
        if (step.doer == Doer.APP) done++
        unseen = before?.takeIf { step.isByPlace && step.doer == Doer.APP }?.let { step to it }
        if (last?.let { l -> before?.let { aftermath.isNewPage(it, l) } } == true) fingers.newPage()
        val t = task?.let { FirstRows.worked(it, steps[i], before?.let { b -> rowOf(b, node)?.let { r -> FirstRows.signOf(b, r) } }) }
        // Our press did nothing, and then the finger did it at once.
        val finger = byFinger && !step.byFinger && (refused || secondTry && since < AT_ONCE)
        val better = t?.let { Learner.worked(it, steps[i], usedMark, now) }?.let { if (finger) Learner.needsFinger(it, steps[i]) else it }
        val save = if (better != null && better != task) save(better) else emptyList()
        return known + save + next(now)
    }

    /**
     * He pressed something else for the row of a friend, like the archive. In the show his chat came, and now neither his name stands above the
     * page nor is it a chat at all. So his row is still to come, and it may well stand here.
     */
    private fun isNotHisPage(i: Int): Boolean {
        val s = steps[i].step.takeIf { it.opensSomebody && it.expected.newScreen } ?: return false
        val look = last ?: return false
        if (before?.let { b -> node?.let { s.mark?.let { m -> isInItsList(m, b, it) } } } == true) return false
        val name = (i + 1 until steps.size).filter { reach.opener[it] == i }.firstNotNullOfOrNull { steps[it].step.person } ?: return false
        return !Persons.isChat(look) && !Persons.isFor(look, name) && !Reach.isSame(s.expected.screen, look.print(hash))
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
        if (typing && !step.once) {
            // The field of the page as it is now. In somebody else's chat no ring stands around it.
            val field = before?.let { b -> node?.let { SentText.field(look, b.screen.nodes[it]) } }?.takeUnless { isOtherChat(step, look) }
            return yourTurn(i, YourTurnReason.KEYBOARD, field, look, now, blocks = false)
        }
        if (!reach.out[i] && !step.once && !mayTakeText(step) && (opensAPage(i, step) || isInBottomBar(i, step)) && wasThereAlready(i, step, look, since)) {
            return next(now)
        }
        if (!reach.out[i] && isChosenAlready(step, look) && since >= patience.shortest) return next(now)
        // In the show this switch never told that it was moved, and the page is as it was then.
        if (step.kind == StepKind.SET_SWITCH && step.expected.silent && since >= patience.shortest && before?.says == look.says) return next(now)
        val opens = leadsOn(step) || opensByName(i)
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
            if (step.kind == StepKind.HOLD) {
                refused = true
            } else if (!inWeb) {
                byFinger = !byFinger
            }
            seeker = null
            state = RunState.Finding(i)
            return listOf(RunEffect.LookIn(0))
        }
        if (opens && nextIsHere(i, look)) return next(now)
        // A switch that first asks for how long: it moves when that is chosen, and what comes next in the show is here to choose from.
        if (step.kind == StepKind.SET_SWITCH && hasCome(i, look)) return next(now)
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
        // The page before said that there is no network. Then it is no wonder that nothing happens, and a second press would send it twice.
        if (reach.out[i] && post.isOffline) return next(now)
        if (isWithoutEffect(i, step, look) || isThereAlready(i, step, look, isLast) || isLast && endsQuietly(i, step, look)) {
            notes += RunNote.NoChange(step)
            return next(now)
        }
        pressedAt = stateSince
        return ask(i, if (harmless && !isLast) Question.Show(step) else Question.DidItWork(step), now)
    }

    /**
     * The app was left open on "Settings", and "Settings" is pressed: the page that came with the press in the show is the one that is open.
     * The next button is here, or there is none. "Add a glass" opens the page with the glasses as well, and lost it would be missing there. So
     * this is only for what surely is a door, and for one of several buttons that look alike, like the names of games.
     */
    private fun isThereAlready(i: Int, step: Step, look: Look, isLast: Boolean): Boolean {
        if (step.kind != StepKind.PRESS && step.kind != StepKind.HOLD || step.doer != Doer.APP || step.once || reach.out[i]) return false
        if (hasShownIt(step) || leadsToSomebody(i) || decidesWho(i) || mayTakeText(step) || before?.says != look.says || look.isLoading) return false
        val now = look.print(hash)
        val e = step.expected
        val at = before
        // In the show he only looked at that page and went back. It is the one that is open.
        val goesBack = steps.getOrNull(i + 1)?.step?.kind == StepKind.BACK
        if (isSoAlready(e, now) && Compare.begins(Clean.text(step.mark?.name.orEmpty())).not()) return isLast || goesBack || nextIsHere(i, look)
        val button = node?.takeIf { at != null && it in at.screen.nodes.indices } ?: return false
        val names = checkNotNull(at).namesOf(button)
        val isDoor = Harmless.isDoor(names)
        if (!isDoor && (!e.newScreen || names.any { Label(it).reading.meanings.isNotEmpty() } || at.alike(button).size < ALIKE)) return false
        if (!e.newScreen) return isLast && e.shows.isNotEmpty() && now.texts.containsAll(e.shows)
        val page = e.screen?.takeIf { it.texts.size >= ENOUGH_LINES } ?: return false
        if (!Reach.isSame(page, now) || Reach.isSame(page, step.mark?.screen) || e.title != null && e.title != hash.line(look.screen.title)) return false
        return isLast || goesBack || nextIsHere(i, look)
    }

    /** Everything that came on the page with this press is there, and everything that went with it isn't. And no number was among it. */
    private fun isSoAlready(e: Expected, now: ScreenPrint): Boolean {
        val gone = e.hides ?: return false
        return !e.newScreen && e.shows.size + gone.size > 0 && now.texts.containsAll(e.shows) && gone.none { it in now.texts }
    }

    /**
     * Nothing comes after this press that could go wrong, and in the show nothing could be seen either. He hears at the end that nothing
     * changed, and needn't stand by and answer.
     */
    private fun endsQuietly(i: Int, step: Step, look: Look): Boolean {
        if (step.kind != StepKind.PRESS && step.kind != StepKind.HOLD || step.doer != Doer.APP || decidesWho(i)) return false
        // "Apply" below two numbers reaches nobody, as far as anybody can tell. A message does, and there he is asked.
        if (reach.out[i] && (step.person != null || personOf(i) != null || Persons.isChat(look) || reach.opener[i] >= 0)) return false
        if (step.opensSomebody || step.person != null || mayTakeText(step) && !reach.out[i] || before?.says != look.says || look.isLoading) return false
        val e = step.expected
        if (!e.anyChange) return !e.newScreen && !e.silent
        // "3 days" among the ways to begin was chosen since yesterday, and nothing on the page tells so. "Add a cup" got lost.
        val at = before ?: return false
        val n = node ?: return false
        return !e.newScreen && !reach.out[i] && !step.once && at.alike(n).size >= ALIKE && !Compare.begins(Clean.text(step.mark?.name.orEmpty()))
    }

    /**
     * The app took the press, and nothing on the page is different, because it is already the way the press made it in the show: "Short
     * round" may be chosen since yesterday. Where nothing goes out, costs money or decides who gets something, and the next button is here,
     * that is no reason to stop. It is said at the end.
     */
    private fun isWithoutEffect(i: Int, step: Step, look: Look): Boolean {
        if (step.kind != StepKind.PRESS && step.kind != StepKind.HOLD || step.doer != Doer.APP || step.once || reach.out[i]) return false
        // "Go online" said "Go offline" in the show. When it doesn't today, it isn't done.
        if (step.expected.newScreen || hasShownIt(step) || leadsToSomebody(i)) return false
        if (mayTakeText(step) || leadsOn(step) || before?.says != look.says || look.isLoading) return false
        val next = steps.getOrNull(i + 1)?.step?.takeIf { it.doer == Doer.APP && it.kind != StepKind.OPEN_APP } ?: return false
        // What came on the page with this press in the show has to stand there today. Otherwise the press may have been lost, and what
        // comes next would do something else: "Heat now" after "Lowest heat" that the boiler didn't hear.
        val came = next.mark?.screen?.texts.orEmpty() - step.mark?.screen?.texts.orEmpty()
        // Nothing on the page told anything in the show either, and the next button only opens a page.
        if (step.expected.silent && came.isEmpty() && next.onlyOpens(hash) && !next.once) return nextIsHere(i, look)
        val now = look.print(hash)
        return came.isNotEmpty() && now.texts.containsAll(came) && next.mark?.let { Reach.isSame(it.screen, now) } == true && nextIsHere(i, look)
    }

    /**
     * Does it surely open a page and do nothing else? A tab, a row, "Settings", or "Help" above a page called "Help". "Add a cup" and
     * "Check in" lead to another page as well, but they count, and that page may only be slow.
     */
    private fun isHarmless(i: Int, step: Step): Boolean = step.onlyOpens(hash) || step.kind == StepKind.PICK_IN_LIST && opensHim(i) || opensByName(i) ||
        step.kind == StepKind.PRESS && Welcome.isWayIn(step.mark?.name) && !reach.out[i]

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

    /**
     * A tab, or something that is known to open a page and do nothing else. "Feed now" leaves its thanks on the page as well, and it counts.
     * Between two pages of an app that calls its tabs buttons, only the tabs stay the same.
     */
    private fun opensAPage(i: Int, step: Step): Boolean {
        if (isHarmless(i, step)) return true
        val b = before ?: return false
        val tabs = node?.let(b::tabsBeside).orEmpty().mapNotNull { b.face(it).name }.map(hash::line)
        val was = step.mark?.screen ?: return false
        val then = step.expected.screen ?: steps.getOrNull(i + 1)?.step?.mark?.screen ?: return false
        // A title and the buttons at the top may stay as well, as long as most of the page is another one.
        val stays = was.texts.intersect(then.texts).count { it !in tabs }
        val came = (then.texts - was.texts).size
        val went = (was.texts - then.texts).size
        return tabs.isNotEmpty() && (stays == 0 || minOf(came, went) >= FEW_SIGNS && stays * 2 <= minOf(came, went))
    }

    /**
     * One of several, and it is the one that is chosen: the open tab, or "Week" below "What should open first?". Once more changes nothing.
     * Some apps only draw a frame around it. Then the show has seen that nothing on the page says so.
     */
    private fun isChosenAlready(step: Step, look: Look): Boolean {
        if (step.kind != StepKind.PRESS || step.once || step.person != null) return false
        val b = before ?: return false
        val n = node ?: return false
        val nodes = b.screen.nodes
        val isChosen = listOf(n, nodes[n].parent).filter { it >= 0 && nodes[it].selected }
            .any { i -> b.alikeBeside(i).let { all -> all.isNotEmpty() && all.none { nodes[it].selected } } }
        if (isChosen && step.mark?.after?.selected == true) return true
        val isWord = step.mark?.name?.let { it.count(Char::isLetter) >= 2 && !Compare.begins(it) } == true
        return isWord && step.expected.silent && b.alikeBeside(n).size >= 2 && b.says == look.says
    }

    /**
     * The app was left with the menu open that this button opens over its page. The button itself is gone or says "Close". Never where it
     * leads to a page of its own: what lies open there may be the note of yesterday.
     */
    private fun isItsMenuOpen(i: Int, step: Step, look: Look): Boolean {
        val from = step.mark?.takeIf { it.row == null && !it.saysNothing } ?: return false
        val then = steps.getOrNull(i + 1)?.step?.takeIf { it.kind == StepKind.PRESS && !it.once && it.doer == Doer.APP && it.mark?.row == null } ?: return false
        if (steps.getOrNull(i - 1)?.step?.kind != StepKind.OPEN_APP || step.kind != StepKind.PRESS || step.doer != Doer.APP || step.once) return false
        if (step.expected.newScreen || step.person != null || mayTakeText(step) || look.isLoading || Persons.isChat(look)) return false
        val name = hash.line(from.name) ?: return false
        if (look.screen.nodes.indices.any { look.visible(it) && hash.line(look.face(it).name) == name }) return false
        val came = then.mark?.screen?.texts.orEmpty() - from.screen.texts
        val isOnIt = then.mark?.let { m -> listOf(m.text, m.description, m.name) }.orEmpty().none { hash.line(it) in from.screen.texts }
        return came.size >= FEW_SIGNS && isOnIt && wasThereAlready(i, step, look, 0) && nextIsHere(i, look)
    }

    /**
     * "Turn on" became "Turn off" in the show, and today "Turn off" stands there from the start. So it is on. Only on the very page from the
     * show, where the press did nothing else, and where nothing of it reaches anybody.
     */
    private fun isTurnedAlready(i: Int, step: Step, look: Look): Boolean {
        val m = step.mark?.takeIf { it.row == null && !it.saysNothing } ?: return false
        if (step.kind != StepKind.PRESS || step.doer != Doer.APP || step.once || step.person != null || reach.out[i] || steps[i].member != null) return false
        if (leadsToSomebody(i) || mayTakeText(step) || Compare.adds(m.name.orEmpty()) || look.isLoading || Persons.isChat(look)) return false
        val e = step.expected
        val now = look.print(hash)
        if (e.shows.isEmpty() || hash.line(m.name)?.let { it in e.hides.orEmpty() } != true || !isSoAlready(e, now)) return false
        val others = m.screen.texts - e.hides.orEmpty()
        return others.size >= FEW_SIGNS && others.all { it in now.texts } && ((i + 1 until steps.size).all(::isLeftOut) || nextIsHere(i, look))
    }

    /** One of three or more at the very bottom, and in the show a good part of the page went away with it. Not "Feed", which only says thanks. */
    private fun isInBottomBar(i: Int, step: Step): Boolean {
        val b = before ?: return false
        val n = node?.takeIf { b.place(it).top > BOTTOM } ?: return false
        val was = step.mark?.screen ?: return false
        val then = steps.getOrNull(i + 1)?.step?.mark?.screen ?: return false
        return b.tabsBeside(n).isNotEmpty() && (then.texts - was.texts).isNotEmpty() && (was.texts - then.texts).size >= FEW_SIGNS
    }

    /**
     * The app was left on the very page this button leads to, like a tab at the bottom. So the press changed nothing, and nothing is missing.
     * What came with the press in the show is here, and what went with it isn't.
     */
    private fun wasThereAlready(i: Int, step: Step, look: Look, since: Long): Boolean {
        val was = step.mark?.screen ?: return false
        val then = step.expected.screen ?: steps.getOrNull(i + 1)?.step?.mark?.takeIf { it.packageName == look.screen.packageName }?.screen ?: return false
        val here = look.print(hash)
        val came = (then.ids - was.ids).map { it in here.ids } + (then.texts - was.texts).map { it in here.texts }
        val went = (was.ids - then.ids).map { it in here.ids } + (was.texts - then.texts).map { it in here.texts }
        // Some pages only have the words of the bar that is on all of them. Then the next button has to be here as well,
        // the page had its time, and nothing is sent next.
        if (came.isEmpty()) {
            val isLate = since >= patience.shortest && steps.getOrNull(i + 1)?.step?.once == false
            return isLate && went.size >= FEW_SIGNS * 2 && went.none { it } && Reach.isSame(then, here) && nextIsHere(i, look)
        }
        return came.any { it } && came.size + went.size >= FEW_SIGNS && came.count { !it } * 5 <= came.size && went.count { it } * 5 <= went.size
    }

    /** The page of the next step is a proof that this one worked. After the last one there is no such proof. */
    private fun nextIsHere(i: Int, look: Look): Boolean {
        val n = steps.getOrNull(i + 1) ?: return false
        return n.step.mark != null && finder.find(look, step(i + 1), hash, title = titleOf(i + 1)) is Answer.Found
    }

    /**
     * "Welcome", "Continue": a page that an app shows the first time and never again. Nothing was done in the app yet, this step only led
     * on, and what comes after it is here already. "Next", "Next", "Get started" are left out together, and so are a tick at "I agree" and
     * the way through a page with a password when he is signed in by now. Never a choice like "Leo" below "Who is watching?", and nothing
     * that counts, like "Add a glass".
     */
    private fun cameOnlyOnce(i: Int, look: Look): Boolean {
        if ((0 until i).reversed().firstOrNull { it !in welcomes }?.let { steps[it].step.kind } != StepKind.OPEN_APP) return false
        val now = look.print(hash)
        var k = doorOf(i) ?: return false
        while (k + 1 < steps.size && k < i + WELCOMES) {
            val s = steps[k + 1].step
            if (s.mark?.let { !it.saysNothing && Reach.isSame(it.screen, now) } == true &&
                finder.find(look, step(k + 1), hash, title = titleOf(k + 1)) is Answer.Found && !isTurned(steps[k].step, now)
            ) {
                welcomes += i
                return true
            }
            k = doorOf(k + 1) ?: return false
        }
        return false
    }

    /**
     * "This sends your address to a service. Allow?" came between two pages on the first day. Today the page behind it is here at once, and
     * it isn't the one from which the question was opened. So nobody asks again.
     */
    private fun isAnswered(i: Int, step: Step, look: Look): Boolean {
        val from = steps.getOrNull(i - 1)?.step?.takeIf { it.kind != StepKind.OPEN_APP && it.doer == Doer.APP } ?: return false
        if (step.kind != StepKind.PRESS || step.doer != Doer.APP || step.once || reach.out[i] || step.person != null || steps[i].member != null) return false
        if (!Welcome.isYes(step.mark?.name) || !step.expected.newScreen || look.isLoading || Persons.isChat(look)) return false
        val now = look.print(hash)
        return Reach.isSame(step.expected.screen, now) && !Reach.isSame(from.mark?.screen, now) && !Reach.isSame(step.mark?.screen, now) && nextIsHere(i, look)
    }

    /**
     * "More ▼" unfolds a part of the page, and the next button lies in it. It was left unfolded, so a press would fold it up. Never after
     * something was typed: "Add" brings a line that may be the one of yesterday.
     */
    private fun isOpenAlready(i: Int, step: Step, look: Look): Boolean {
        if (step.kind != StepKind.PRESS && step.kind != StepKind.HOLD || step.once || reach.out[i] || leadsToSomebody(i) ||
            step.expected.newScreen
        ) {
            return false
        }
        val next = steps.getOrNull(i + 1)?.step?.takeIf { it.doer == Doer.APP && it.kind != StepKind.OPEN_APP }?.mark ?: return false
        val shows = step.expected.shows
        if (shows.size < FEW_SIGNS || step.mark?.name?.let(Compare::adds) != false || look.isLoading || Persons.isChat(look)) return false
        if (steps.getOrNull(i - 1)?.step?.kind == StepKind.TYPE || next.row != null) return false
        val isInIt = listOf(next.title, next.text, next.description, next.label).any { hash.line(it).let { h -> h != null && h in shows } }
        return isInIt && look.print(hash).texts.containsAll(shows) && nextIsHere(i, look)
    }

    /** "Next" turned from Monday to Tuesday. Today Monday is here, or a third day, and that is no page behind a welcome. */
    private fun isTurned(door: Step, now: ScreenPrint): Boolean {
        val was = door.mark?.screen?.texts ?: return false
        val then = door.expected.screen?.texts ?: return false
        val own = setOfNotNull(hash.line(door.mark?.text), hash.line(door.mark?.description))
        val came = then - was
        return (was - then - own).any { it in now.texts } || came.count { it in now.texts } * 2 < came.size
    }

    /** Where nobody gets anything by it, one thing that is most likely the right one is shown to him instead of an empty question. */
    private fun perhapsIt(i: Int, step: Step, look: Look): Int? =
        if (reach.out[i] || steps[i].member != null || leadsToSomebody(i) || guessedAt == i) {
            null
        } else {
            finder.perhaps(look, step(i), hash)?.takeIf { isHarmlessThing(i, step, look, it) }
        }

    /** Nobody has to go back and look for a page that only came on the first day. */
    private fun withoutWelcome(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        if (!cameOnlyOnce(i, look) && !isAnswered(i, step, look)) return null
        notes += RunNote.Already(step)
        return next(now)
    }

    private fun leadsIn(name: String?): Boolean = Welcome.isWayOn(name) || Welcome.isOnceMore(name)

    /** The button that leads on from the page of the first time on which step [i] is done. Null when it is no such page. */
    private fun doorOf(i: Int): Int? {
        var typed = false
        // "Log in" itself, after the password was left out.
        var secret = (i - 1 downTo 0).takeWhile { it in welcomes && steps[it].step.kind != StepKind.PRESS }.any { steps[it].step.doer == Doer.USER }
        for (k in i until minOf(steps.size, i + WELCOMES)) {
            val s = steps[k].step
            val role = s.mark?.role ?: return null
            // The headline of such a page ("Configuration") can look like a name. Its "Continue" still goes to nobody.
            if (steps[k].member != null || s.once || s.person != null && !(k == i && Welcome.isWayOn(s.mark?.name))) return null
            if (s.doer == Doer.USER) {
                if (s.values.yourTurn != YourTurnReason.PASSWORD && s.values.yourTurn != YourTurnReason.CODE) return null
                secret = true
            } else if (s.kind == StepKind.TYPE) {
                typed = true
            } else if (s.kind == StepKind.PRESS || s.kind == StepKind.ENTER || isSlowPress(s)) {
                val isLogin = secret && s.expected.newScreen
                if (isLogin || !typed && !secret && s.kind != StepKind.ENTER && leadsIn(s.mark?.name) && leadsOn(s)) return k
                if (!isOneOfSome(role) || s.expected.newScreen) return null
            } else if (s.kind != StepKind.SET_SWITCH || s.expected.newScreen) {
                return null
            }
        }
        return null
    }

    /** His finger only stayed long on a button that doesn't know a long press. */
    private fun isSlowPress(s: Step): Boolean = s.kind == StepKind.HOLD && s.mark?.sight?.can?.let { it and CAN_BE_HELD == 0 && it != 0 } == true

    private fun isOneOfSome(role: Role): Boolean = role == Role.RADIO || role == Role.CHECKBOX || role == Role.SWITCH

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
        val o = reach.opener[i]
        if (o >= 0 && steps[o].member != m && steps[o].step.let { it.mark?.row?.whole == true && !it.values.byPosition }) return nameBehind(o)
        val isOneOfTwo = steps.indices.any { steps[it].member == m && steps[it].step.group == f.step.group && parts[it] > 0 }
        if (isOneOfTwo) {
            return (listOf(i, reach.opener[i]) + (i until steps.size)).firstOrNull { k ->
                k >= 0 && isSamePerson(k, i) &&
                    steps[k].step.mark?.row?.whole == true
            }?.let(::nameBehind)
        }
        return task?.groups?.firstOrNull { it.id == f.step.group }?.members?.getOrNull(m)?.name
    }

    /**
     * Groups that are one way down and not the same thing for several rows: a folder in a folder looks like the one before, and its title is
     * the name of the row that opened it. Without the first folder nothing of the rest is there, so no part of it can be left out.
     */
    private fun waysDown(all: List<FlatStep>): Set<String> {
        val rows = all.filter { it.member != null && it.step.kind == StepKind.PICK_IN_LIST }
        return rows.zipWithNext().filter { (a, b) ->
            val name = hash.line(a.step.mark?.row?.name)
            a.step.group == b.step.group && a.member != b.member && name != null && name in b.step.mark?.screen?.texts.orEmpty() &&
                name !in a.step.mark?.screen?.texts.orEmpty()
        }.mapNotNull { (a, _) -> a.step.group }.toSet()
    }

    /** Leaves out everything that is left for this person. */
    private fun skipPerson(i: Int, note: RunNote, now: Long): List<RunEffect> {
        if (steps[i].member == null || steps[i].step.group in ways) return ask(i, Question.Show(step(i)), now)
        notes += note
        // Already inside the chat? Then the way back to the list has to be walked.
        val inside = (i - 1 downTo 0).takeWhile { isSamePerson(it, i) }.any { steps[it].step.kind == StepKind.PICK_IN_LIST } ||
            reach.opener[i].let { it in 0..<i && steps[it].step.kind == StepKind.PICK_IN_LIST }
        if (inside) {
            leaving = i
            return goTo(i, now)
        }
        var k = i
        while (k < steps.size && isSamePerson(k, i)) k++
        return goTo(k, now)
    }

    private fun leave(to: Int, look: Look): List<RunEffect> {
        leftFor = to
        left = Left(to, Persons.heading(look), look.screen.keyboard != null, look.screen.nodes.count { it.visible })
        return aside(Action.Back, look)
    }

    /** "Back" closed only a window or the keyboard, and the page of somebody is still open. His row can't be found there. */
    private fun isStillInside(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        val l = left?.takeIf { it.to == i } ?: return null
        val name = step.mark?.row?.name
        val isInList = look.screen.nodes.indices.any { n ->
            look.visible(n) && look.rowOf(n)?.second == n &&
                look.rowName(n)?.let { Compare.names(look.screen.nodes[it].text, name) } == true
        }
        if (isInList || l.heading == null || !Persons.isChat(look) || Persons.heading(look) != l.heading) {
            if (now - stateSince > LEAVES_MILLIS) left = null
            return null
        }
        // Something that lay over his page went away, or the keyboard did. Otherwise the page is only slow to go.
        val isUncovered = l.hadKeyboard && look.screen.keyboard == null || look.screen.nodes.count { it.visible } < l.things
        if (now - stateSince < if (isUncovered) LEAVES_MILLIS else SLOWLY_MILLIS) return listOf(RunEffect.LookIn(patience.fast))
        if (!isUncovered) {
            left = null
            return null
        }
        // Once more is enough. Whatever holds him there then is not for us to guess.
        left = null
        stateSince = now
        return aside(Action.Back, look)
    }

    private fun wrongPerson(i: Int, name: String, look: Look, now: Long): List<RunEffect> {
        val pick = (i downTo 0).firstOrNull {
            steps[it].step.kind == StepKind.PICK_IN_LIST && steps[it].step.person == null && steps[it].member == steps[i].member &&
                steps[it].step.group == steps[i].step.group
        }
        // A sticker doesn't say that it was sent. So once anything was pressed in this chat, it isn't done anew.
        val somethingDone = pick != null && ((pick..i).any { steps[it].key in sent } || (pick + 1 until i).any { reach.out[it] })
        if (pick != null && !somethingDone && retried.add(steps[pick].key) && !look.writtenText(ownTexts)) {
            // Back to the list and into the right chat, once.
            goTo(pick, now)
            return leave(pick, look)
        }
        // The one who got nothing is named, and not the one whose row was pressed last.
        if (steps[i].member != null) return skipPerson(i, RunNote.WrongChat(personOf(i) ?: name), now)
        // Nobody was picked, and this is no chat with somebody else. Perhaps the name was never one, or it stands somewhere else today.
        if (pick == null && !(Persons.isChat(look) && Persons.leftOpen(look) != null)) return ask(i, Question.Show(step(i)), now)
        notes += RunNote.WrongChat(name)
        return failed(FailReason.WRONG_CHAT, i, now)
    }

    // ---- The user's part --------------------------------------------------------------------------------------------

    private fun ask(i: Int, asked: Question, now: Long): List<RunEffect> {
        // Four times "Send", one below the other: which of them? Where nothing says what a row is, the task only knows the line of the button.
        val his = (asked as? Question.DidItWork)?.let { nameOnLine(i, before) ?: nameOnLine(i, last) ?: post.whoGets(i) }
        val q = if (asked is Question.DidItWork && his != null) asked.copy(step = asked.step.copy(person = his)) else asked
        // One press can't show from where to where something goes. So he does it himself and says when it is done.
        if (q is Question.Show && q.step.values.toX != null) return yourTurn(i, YourTurnReason.CHOSEN, null, last, now, blocks = false)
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
        isUnproven = false
        asksWho = false
        hisOut = -1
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
            if (isUnproven) return Sign.WORKED.takeIf { isSurelyOut(s.i, step, old, look) }
            return Sign.WORKED.takeIf { aftermath.check(step, old, node, look, now - pressedAt) == After.FINE }
        }
        if (step.isByPlace && (q == Question.Popup || q is Question.Show && !finger)) {
            return Sign.FREE.takeIf { look.screen.packageName == step.values.appPackage && unasked < MOST_UNASKED && !isInTheWay(s.i, step, look) }
        }
        if (q is Question.FieldInUse || q is Question.SentToday || q is Question.OtherPlace || step.mark == null) return null
        val answer = finder.find(look, step, hash, title = titleOf(s.i))
        if (q == Question.Popup) {
            val free = answer !is Answer.InTheWay && look.screen.packageName == on.screen.packageName
            return Sign.FREE.takeIf { free && unasked < MOST_UNASKED }
        }
        return when {
            answer == Answer.AlreadyDone -> if (step.once) Sign.PERHAPS else Sign.DONE

            !step.isTyping && step.doer == Doer.APP && ledOn(s.i, step, on, look) -> Sign.PERHAPS

            // Two alike buttons don't become one because one of them is out of sight.
            q !is Question.Show && guessedAt != s.i || finger || step.doer != Doer.APP || unasked >= MOST_UNASKED -> null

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

            is Question.DidItWork, is Question.FieldInUse, is Question.SentToday, is Question.OtherPlace -> emptyList()
        }
    }

    /** The net is asked only once for each step. If that didn't help, the user is asked. */
    private val recognised = HashSet<String>()

    /** What was pressed because the net recognised it. When it turns out to be right, the task remembers it for the next time. */
    private var advice: Pair<Int, Chosen>? = null

    /**
     * The rules can't say which button it is, so the small net looks at the page. It only counts where a mistake does no harm:
     * never where it decides who gets something, never where something goes out, costs money or can't be undone.
     */
    private fun recognise(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        if (step.doer != Doer.APP || step.once || reach.out[i] || step.kind !in recognisable || leadsToSomebody(i)) return null
        if (steps[i].key in recognised) return null
        val it = eye?.find(step, look, hash)?.takeIf { o -> o.sure >= SURE } ?: return null
        if (look.screen.nodes[it.node].editable || !isHarmlessThing(i, step, look, it.node)) return null
        // Two things are called the same today. Which one he meant can't be seen from how they look.
        if (hasTwin(look, it.node) || !finder.mayBe(look, step, it.node, hash)) return null
        // "Light" below "Hall" looks like the one below "Kitchen" as soon as that line is out of view.
        if (finder.belowNothing(look, step, hash)?.node == it.node) return null
        // It had no name of its own in the show. With one today, or in a web page that often tells its names late, it may be something else.
        val isNameless = step.mark?.let { m -> m.title ?: m.text ?: m.description } == null
        if (isNameless && (ownName(look, it.node) != null || look.screen.isInWeb(it.node) || !stayed(step, look, it.node))) return null
        // Nobody knows whether it is on already, so a press may turn it off.
        if (step.kind == StepKind.SET_SWITCH && look.stateHolder(it.node) == null) return null
        // "The newest or this one?" is about what he means, not about what it looks like.
        if (step.first != null || look.rowOf(it.node)?.let { (list, row) -> isOlder(look, list, row, step) } == true) return null
        if (hasNumberBeside(look, it.node)) return null
        recognised += steps[i].key
        val c = Chosen(look, it.node)
        // The step begins anew, and that forgets every choice. So the choice comes after it.
        val go = goTo(i, now)
        chosen = c
        advice = i to c
        return go
    }

    private fun isHarmlessThing(i: Int, step: Step, look: Look, node: Int): Boolean = look.screen.nodes[node].enabled &&
        Guard.press(look, node) == null && Guard.perhaps(look, node).isEmpty() && !Danger.isOnce(look, node) && otherNameOnTop(i, step, look) == null

    /** At this step he wasn't left to search alone. */
    private var guessedAt = -1

    /**
     * Before he has to look for it himself: "Is it this one?" The rules say no to pressing it, and so the app only points at it. He can
     * still press anything else on the page, so a wrong guess takes nothing from him. Never where somebody could get something.
     */
    private fun guess(i: Int, step: Step, look: Look): Int? {
        if (step.doer != Doer.APP || step.once || reach.out[i] || leadsToSomebody(i) || guessedAt == i) return null
        if (!step.isTyping && step.kind !in recognisable) return null
        val node = eye?.find(step, look, hash)?.takeIf { it.sure >= LIKELY }?.node ?: return null
        if (look.screen.nodes[node].editable != step.isTyping || !isHarmlessThing(i, step, look, node)) return null
        if (step.kind == StepKind.SET_SWITCH && look.stateHolder(node) == null) return null
        return node.takeIf { finder.mayAskFor(look, step, it, hash) }
    }

    /** A sign without a name that lies somewhere else today could be any other sign. */
    private fun stayed(step: Step, look: Look, node: Int): Boolean {
        val m = step.mark ?: return false
        val n = look.screen.nodes[node]
        if (m.viewId != null && m.idIsUnique && m.viewId == n.viewId) return true
        if (m.sight?.let { Signs.areTheSame(look, node, it) } != true) return false
        if (m.row?.name != null) return true
        val w = look.screen.width.toFloat()
        val h = look.screen.height.toFloat()
        return abs(n.box.centerX / w - (m.place.left + m.place.right) / 2) < STAYED && abs(n.box.centerY / h - (m.place.top + m.place.bottom) / 2) < STAYED
    }

    /** A menu with "2 January" above the "1 January" from the show, and no list around them: the newest one may be meant here as well. */
    private fun hasNumberBeside(look: Look, node: Int): Boolean {
        val name = ownName(look, node)?.takeIf { it.any(Char::isDigit) } ?: return false
        return look.screen.nodes.indices.any { i ->
            i != node && look.visible(i) && look.pressable(i) == i &&
                ownName(look, i)?.let { it != name && Numbers.without(it) == Numbers.without(name) } == true
        }
    }

    private fun hasTwin(look: Look, node: Int): Boolean {
        val name = ownName(look, node) ?: return false
        val s = look.screen
        return s.nodes.indices.any { i ->
            look.visible(i) && look.pressable(i) == i && ownName(look, i) == name &&
                s.nodes[i].box != s.nodes[node].box && !s.isAbove(i, node) && !s.isAbove(node, i)
        }
    }

    /** For which steps the way was already walked again. Once is enough, otherwise he would watch it go round and round. */
    private val walked = HashSet<String>()

    /**
     * The button isn't here, because this is another page of the way he showed. The app was left on a later one, and then the steps to it are
     * done. Or it went back to an earlier one by itself, and from there the same pages are opened once more. Only over steps that do nothing but
     * open a page, and never where the way decides who gets something.
     */
    private fun elsewhereOnTheWay(i: Int, look: Look, now: Long): List<RunEffect>? {
        if (look.isLoading || Persons.isChat(look) || steps[i].step.doer != Doer.APP || steps[i].key in walked) return null
        val print = look.print(hash)
        val later = (i + 1 until steps.size).takeWhile { k -> k <= i + FARTHEST && isBehind(k - 1, look, print) }
            .firstOrNull { k -> steps[k].step.kind != StepKind.OPEN_APP && isOnPageOf(k, look, print) }
        if (later != null && !Reach.isSame(steps[i].step.mark?.screen, print)) {
            walked += steps[i].key
            for (k in i until later) notes += RunNote.Already(steps[k].step)
            return goTo(later, now)
        }
        val earlier =
            (i - 1 downTo 0).takeWhile { k -> steps[k].step.kind != StepKind.OPEN_APP && mayRepeat(k) }.firstOrNull { k -> isOnPageOf(k, look, print) }
                ?: return null
        walked += steps[i].key
        return goTo(earlier, now)
    }

    /**
     * He came into the chat through a notification, or the app was left open there, so nobody saw the way to it. Today the app shows the list,
     * and one row in it has just this name. Whose chat it is gets looked at again there, before a word is written.
     */
    private fun intoHisChat(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        val name = step.person ?: return null
        if (step.kind != StepKind.TYPE || step.doer != Doer.APP || steps[i].key in walked) return null
        if (steps.getOrNull(i - 1)?.step?.kind != StepKind.OPEN_APP) return null
        if (look.screen.packageName != step.mark?.packageName || look.isLoading || look.hasDialog || Persons.isChat(look)) return null
        val row = People.chatOf(look, name) ?: return null
        walked += steps[i].key
        return goTo(i, now).filterIsInstance<RunEffect.Progress>() + aside(Action.Press(row, hold = false, byFinger = false), look)
    }

    /**
     * In the show he opened something, looked, and came back to the same page. Today it isn't here. Nothing was done behind it, so what comes
     * after it can be done all the same, and at the end he hears what was left out.
     */
    private fun pastTheDetour(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? {
        val page = step.mark?.screen ?: return null
        val row = step.mark?.row?.takeIf { step.kind == StepKind.PICK_IN_LIST && it.whole && !step.values.byPosition } ?: return null
        val name = row.name ?: return null
        val end = endOfDetour(i, page) ?: return null
        if (look.isLoading || look.hasDialog || Persons.isChat(look)) return null
        // With other things in the list it may look like another page. If it is one, the next step finds its own way back.
        val isOurList = row.listId != null && look.screen.nodes.indices.any { look.visible(it) && look.screen.nodes[it].viewId == row.listId }
        if (!isOurList && !Reach.isSame(page, look.print(hash)) && !nextIsHere(end, look)) return null
        notes += RunNote.Skipped(name)
        return goTo(end + 1, now)
    }

    /** The step that leads back to the page on which step [i] was pressed, when everything up to it only opened pages and left them again. */
    private fun endOfDetour(i: Int, page: ScreenPrint): Int? {
        var deep = 0
        for (k in i until minOf(steps.size - 1, i + LONGEST_DETOUR)) {
            val s = steps[k].step
            if (s.doer != Doer.APP || s.once || reach.out[k] || s.person != null) return null
            if (s.onlyLeaves) {
                if (--deep == 0) return k.takeIf { Reach.isSame(steps[k + 1].step.mark?.screen, page) && steps[k + 1].step.kind !in offPage }
            } else if (s.kind == StepKind.PICK_IN_LIST && s.expected.newScreen || mayRepeat(k)) {
                deep++
            } else {
                return null
            }
        }
        return null
    }

    private fun isOnPageOf(k: Int, look: Look, print: ScreenPrint): Boolean {
        val m = steps[k].step.mark ?: return false
        // News may have come on it since then. What was there has to be there.
        val stayed = (m.screen.texts.toList() + m.screen.ids).let { all ->
            all.size >= FEW_SIGNS &&
                all.count { it in print.texts || it in print.ids } * 5 >= all.size * 4
        }
        return m.packageName == look.screen.packageName && !m.saysNothing && stayed &&
            finder.find(look, step(k), hash, title = titleOf(k)) is Answer.Found
    }

    /** It opens a page, and doing it twice is like doing it once. */
    private fun mayRepeat(k: Int): Boolean = steps[k].let { s ->
        s.step.kind == StepKind.PRESS && s.step.doer == Doer.APP && !s.step.once && s.member == null && !reach.out[k] && s.step.expected.newScreen &&
            (s.step.onlyOpens(hash) || Welcome.isOwnPage(s.step.mark?.name)) && !leadsToSomebody(k)
    }

    /** What this step opens is open. "Kitchen" and "Bathroom" open pages that look the same, so the name has to stand on it. */
    private fun isBehind(k: Int, look: Look, print: ScreenPrint): Boolean {
        val s = steps[k].step
        if (!mayRepeat(k)) return false
        if (s.mark?.role == Role.TAB || Compare.onlyLeads(Clean.text(s.mark?.name ?: return false)) || Welcome.isOwnPage(s.mark?.name)) return true
        val name = hash.line(Clean.text(s.mark?.name)) ?: return false
        return name in print.texts || name == hash.line(look.screen.title)
    }

    /** Not what happens to stand beside it: that is the same for every sign in a line. */
    private fun ownName(look: Look, i: Int): String? = look.face(i).let { it.text ?: it.description }?.let(Clean::text)?.takeIf { it.isNotEmpty() }

    private fun isOlder(look: Look, list: Int, row: Int, step: Step): Boolean =
        look.rows(list).firstOrNull { it.node == row }?.let { FirstRows.newerThan(look, list, it, step, hash) } != null

    /** Before the page is left for good: it is the very one from the show, so the button is most likely on it, only changed. */
    private fun onItsPage(i: Int, step: Step, look: Look, now: Long): List<RunEffect>? =
        if (step.mark?.screen?.let { Reach.isSame(it, look.print(hash)) } == true) recognise(i, step, look, now) else null

    /** Whatever is pressed here decides who gets what goes out after it. */
    private fun leadsToSomebody(i: Int): Boolean {
        if (decidesWho(i) || steps[i].step.opensSomebody || steps[i].step.person != null) return true
        return (i + 1 until steps.size).takeWhile { steps[it].step.kind != StepKind.OPEN_APP }.any { reach.out[it] || steps[it].step.once }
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
        if (step.person?.let { !Persons.isFor(look, it) } == true) return null
        if (step.doer == Doer.USER) return hisTurn(i, step, n, look, now)
        // He has said which one it is, and this app may not press it. So he does it, and isn't asked once more.
        if (Guard.press(look, n, enter = step.kind == StepKind.ENTER) != null) return hisTurn(i, step, n, look, now)
        if (!look.screen.nodes[n].enabled) return null
        // He said which switch it is. When it stands right already, a press would turn it the other way.
        if (step.kind == StepKind.SET_SWITCH && look.stateHolder(n)?.let { look.screen.nodes[it].checked } == step.values.switchOn) {
            notes += RunNote.Already(step)
            return next(now)
        }
        return press(i, step, n, look, now)
    }

    private fun learn(i: Int, look: Look, n: Int, now: Long): List<RunEffect> {
        val old = task ?: return emptyList()
        // He pointed at one of two accounts in the same list. The others are meant to go out from the same one.
        val account = if (decidesWho(i)) Accounts.mixed(look, n) else null
        account?.let { mixedFine += hash.of("account: $it") }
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
        val mark = MarkMaker.mark(look, n, hash, f.step.mark?.signer).copy(heading = heading, account = hash.exactly(Persons.account(look)))
        if (mark.packageName != f.step.mark?.packageName) return noted
        val learned = Learner.learn(t, f, mark, now)
        return save(if (account == null) learned else Learner.samePlace(learned, f, setOf(hash.of("account: $account"))))
    }

    private fun save(t: Task): List<RunEffect> {
        task = t
        spread(t)
        return listOf(RunEffect.Save(t))
    }

    private fun userPressed(s: RunState, e: RunEvent.UserPressed): List<RunEffect> {
        whenHePressed =
            index().takeIf { it in steps.indices }?.let(::openerOf)?.let { p ->
                p to
                    e.look.screen.nodes.mapNotNullTo(HashSet()) { n -> n.text?.let(Clean::text) }
            }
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
            // Whoever only touches the field has sent nothing yet.
            val isOnlyField = steps[s.i].step.kind == StepKind.ENTER && e.look.screen.nodes[e.node].editable
            if (mine && !s.reason.isTyping && !isOnlyField) return agreed(s, e) + turnOver(s, e.now, his = e)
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
        // He was asked which one it is, and took it into his own hand. Then the rest of the way is his as well.
        if (step.isCarried && s.question is Question.Which) return ask(i, Question.Show(step), e.now)
        val rule = Guard.press(e.look, e.node)
        val isPlace = step.isByPlace
        val isAside = isPlace && isOnlyInTheWay(step, e.look, e.node)
        val asked = when {
            isPlace && s.question == Question.Popup && !isAside -> Question.Show(step)
            isPlace && s.question is Question.Show && isAside && Place.isWayOff(e.look, e.node) -> Question.Popup
            else -> s.question
        }
        when (asked) {
            Question.Popup -> {
                // What lies over a game and comes from another app may sell something. He closes that himself each time.
                if (step.isByPlace && e.look.screen.packageName != step.values.appPackage) return RunEffect.GoesOn + goTo(i, e.now)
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

            is Question.FieldInUse, is Question.SentToday, is Question.OtherPlace -> return emptyList()
        }
        if (s.question is Question.DidItWork && step.once && isTryingAgain(e.look, e.node)) {
            sent += steps[i].key
            hisOwn(step)
            post.isTriedAgain(i, e.now)
            return RunEffect.GoesOn + next(e.now)
        }
        // He only goes to the page with the button. That one is still to come.
        if (isOnTheWay(step, e.look, e.node) || isStillBefore(i, step, e.look, e.node)) {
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
                s.question is Question.Show && (!reach.out[i] || isOnlyBefore(i, step, e)) && step.mark?.saysNothing == false && step.mark?.row == null &&
                    !Danger.isOnce(e.look, e.node)
            }
                ?.let { Shown(i, it, e.look, e.node, e.now) }
        if (step.kind == StepKind.SET_SWITCH) return save + RunEffect.GoesOn + goTo(i, e.now)
        // The user's press was the step.
        if (reach.out[i]) sent += steps[i].key
        shownOut = if (reach.out[i] && s.question is Question.Show && typedFor(i) == null) i else -1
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

    /** He was asked for the otter, and no otter is on the page. He pressed something with another name that sends nothing by itself. */
    private fun isOnlyBefore(i: Int, step: Step, e: RunEvent.UserPressed): Boolean {
        val name = step.mark?.name ?: return false
        return typedFor(i) == null && !Compare.names(name, e.look.face(e.node).name) && finder.find(e.look, step, hash) !is Answer.Found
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
        // He was asked for a row with a name, and "What is new" lay over the list. "Got it" is no other name for that row.
        val isRow = step.kind == StepKind.PICK_IN_LIST && mark.row.let { it?.name != null && it.whole } && !step.values.byPosition
        if (isRow && look.rowOf(n) == null && !look.screen.nodes[n].editable && closesNews(face.name)) return true
        return mark.name != null && step.kind == StepKind.PRESS && Compare.onlyLeads(Clean.text(face.name)) && !Compare.onlyLeads(Clean.text(mark.name)) &&
            hash.line(face.name).let { it != null && it in mark.screen.texts }
    }

    private fun closesNews(name: String?): Boolean = Label(name).reading.let { r ->
        r.rest.isEmpty() && r.meanings.isNotEmpty() && r.meanings.all { it == Meaning.ACCEPT || it == Meaning.OK || it == Meaning.CLOSE || it == Meaning.SKIP }
    }

    /** Another row of the very list that this step is about: today he wants that one. */
    private fun isInItsList(mark: Mark, look: Look, n: Int): Boolean =
        mark.row?.listId.let { it != null && it == look.rowOf(n)?.let { (list, _) -> look.screen.nodes[list].viewId } }

    /** What he pressed last when he was asked for something, and the page it was on. */
    private var pressedFor: Pair<Int, Set<Long>>? = null

    /** He went back out of the wrong chat, or he opened the chat first, and he was asked for something in it. The app goes on by itself from there. */
    private fun isStillBefore(i: Int, step: Step, look: Look, n: Int): Boolean {
        val mark = step.mark ?: return false
        val name = look.face(n).name
        val isRow = look.rowOf(n) != null
        // He pressed the same thing for the step before, and the page is still the same.
        val now = look.lines(hash) + listOfNotNull(name?.let(hash::of))
        val isAgain = now == pressedFor?.second && pressedFor?.first != i
        pressedFor = i to now
        if (isAgain && reach.out[i]) return true
        // Neither her chat nor the page of this step. Whatever he pressed there sent nothing to her.
        val whose = step.person?.takeIf { reach.out[i] && reach.opener[i] >= 0 }
        if (whose != null && !isRow && !Persons.isChat(look) && !Persons.isFor(look, whose) && !Compare.names(mark.name, name) &&
            !Reach.isSame(mark.screen, look.print(hash))
        ) {
            return true
        }
        // Another chat had come up, and he opens hers again in the list. That sent nothing.
        val isInList = isRow && look.screen.nodes[n].box.centerX.let { x -> Persons.beside(look)?.let { x in it.left..it.right } ?: !Persons.isChat(look) }
        if (whose != null && isInList && mark.row == null && !Compare.names(mark.name, name)) return true
        // His name stands nowhere, and in the show it stood right beside the button. A lock or a page before it was in the way.
        val inRow = mark.row?.name?.takeIf { reach.out[i] && reach.isInRow(i) }
        if (inRow != null && !isRow && !Reach.isSame(mark.screen, look.print(hash)) &&
            look.screen.nodes.none { Compare.names(it.text ?: it.description, inRow) }
        ) {
            return true
        }
        // Another tab of the browser, or a page that was in the way: neither the page of this step nor the one it is about.
        val wanted = listOfNotNull(step.person, mark.row?.name, nameBehind(i))
        val isHim =
            name != null &&
                wanted.any { Compare.names(it, name) || Compare.names(it, look.rowOf(n)?.second?.let(look::rowName)?.let { r -> look.face(r).name }) }
        val opens = step.opensSomebody || steps[i].step.opensSomebody
        if (opens && !isHim && !isInItsList(mark, look, n) && !Reach.isSame(mark.screen, look.print(hash))) return true
        // He went back to look for it. That sent nothing.
        if (reach.out[i] && !isRow && Step("his", StepKind.PRESS, MarkMaker.mark(look, n, hash)).onlyLeaves) return true
        if (step.opensSomebody || steps[i].step.opensSomebody) return !isRow && name != null && Compare.onlyLeads(Clean.text(name))
        if (!reach.out[i] && !(i + 1 until steps.size).takeWhile { reach.opener[it] == reach.opener[i] }.any { reach.out[it] } || step.kind != StepKind.PRESS ||
            mark.row != null
        ) {
            return false
        }
        if (name != null && Compare.names(mark.name, name)) return false
        // Somebody's row opens his chat, and nothing went out by that.
        if (isRow && !Persons.isChat(look) && steps[i].step.person != null) return true
        return (maxOf(reach.opener[i], 0) until i).any { k ->
            steps[k].step.kind == StepKind.PRESS &&
                steps[k].step.mark?.name.let { it != null && Compare.names(it, name) }
        }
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
                if (reach.out[s.i]) sent += steps[s.i].key
                RunEffect.GoesOn + next(now)
            } else if (staysHis == s.i) {
                RunEffect.GoesOn + goTo(s.i, now)
            } else {
                // Then it is still to do, and it stays his. He says when he is ready.
                yourTurn(s.i, YourTurnReason.CHOSEN, null, null, now, blocks = false)
            }
        } else if (yes) {
            done++
            val f = steps[s.i].step
            val save = task?.takeIf { f.kind != StepKind.SET_SWITCH }?.let { save(Learner.showsLess(it, steps[s.i])) }.orEmpty()
            save + RunEffect.GoesOn + next(now)
        } else if (isUnproven && !isStillHis(s.i) ||
            reach.out[s.i] && (last?.let(Persons::isChat) == false || typedFor(s.i) == null) && nameAt(s.i, before) != null
        ) {
            // The button is gone, somebody else's page is open by now, or a page like a story goes on by itself.
            // There is nothing left to press, so he is only named.
            isLost(s.i, before)
            RunEffect.GoesOn + next(now)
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
                    mayTwice += whom(s.i)
                    // A page without a day says this on every day. So it is no reason to ask again.
                    val old = last
                    val always = old != null && !Persons.isChat(old)
                    val save = if (always) {
                        task?.let { t ->
                            save(outsFrom(s.i).fold(t) { all, k -> Learner.staysThere(all, steps[k]) })
                        }.orEmpty()
                    } else {
                        emptyList()
                    }
                    val go = goTo(s.i, now)
                    sendAgain = true
                    replaceText = replaces
                    chosen = field
                    save + RunEffect.GoesOn + go
                }

                name != null -> RunEffect.GoesOn + leaveIt(s.i, now) { skipPerson(s.i, RunNote.HasIt(name), now) }

                passOver(s.i) != null -> {
                    val his = passOver(s.i)
                    over = his
                    val who = nameBehind(reach.opener[s.i]).orEmpty()
                    RunEffect.GoesOn + leaveIt(s.i, now) {
                        notes += RunNote.HasIt(who)
                        goTo(s.i, now)
                    }
                }

                else -> stopped(StopReason.USER, now)
            }
        }

        is Question.OtherPlace -> if (yes) {
            val line = setOfNotNull(hash.line(s.question.name), hash.of("account: ${s.question.name}"))
            val save = task?.let { save(Learner.samePlace(it, steps[s.i], line)) }.orEmpty()
            save + RunEffect.GoesOn + goTo(s.i, now)
        } else if (asksWho && personOf(s.i) != null) {
            // Only this one is somebody else. The others still get theirs.
            RunEffect.GoesOn + skipPerson(s.i, RunNote.WrongChat(personOf(s.i).orEmpty()), now)
        } else {
            stopped(StopReason.USER, now)
        }

        else -> emptyList()
    }

    private fun isStillHis(i: Int): Boolean = last?.let { Persons.isChat(it) && !isOtherChat(step(i), it) } == true && isInView()

    /** What was pressed can still be pressed. */
    private fun isInView(): Boolean {
        val look = last ?: return false
        val old = before ?: return false
        val n = node?.takeIf { it in old.screen.nodes.indices } ?: return false
        return look.screen.nodes.indices.any { look.visible(it) && same(old, n, look, it) }
    }

    /**
     * What is left for this friend, when the friends of the task are no group: the steps in the chat until the row of the next one is pressed. Null when
     * nobody can tell where that ends.
     */
    private fun passOver(i: Int): IntRange? {
        val p = reach.opener[i]
        fun isFriend(k: Int) = steps[k].step.let {
            it.kind == StepKind.PICK_IN_LIST && it.mark?.row?.let { r -> r.whole && r.name != null } == true &&
                it.expected.newScreen
        }
        if (p < 0 || steps[i].member != null || !isFriend(p)) return null
        val next = (i + 1 until steps.size).firstOrNull { reach.opener[it] != p && !steps[it].step.onlyLeaves } ?: steps.size
        // In here others are ticked who get it, too.
        if ((i until next).any { steps[it].step.let { x -> x.kind == StepKind.SET_SWITCH && x.mark?.row?.name != null } }) return null
        if (next == steps.size) return i until next
        // To the next one he may have looked for the name first.
        val opens = (next until steps.size).firstOrNull { steps[it].step.once || isFriend(it) } ?: return null
        return (i until next).takeIf { isFriend(opens) }
    }

    /** He has it already. What was just written for him is taken out of the field again. */
    private fun leaveIt(i: Int, now: Long, skip: () -> List<RunEffect>): List<RunEffect> {
        val look = last
        val text = Clean.text(typedFor(i))
        val go = skip()
        val field = look?.takeIf { text.isNotEmpty() && state is RunState.Finding }?.screen?.nodes?.indices?.firstOrNull { k ->
            look.screen.nodes[k].let {
                it.editable &&
                    Clean.text(it.text) == text
            }
        }
        return if (look != null && field != null) aside(Action.Write(field, ""), look) else go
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
        val news = if (n != null && look != null && step(i).doer == Doer.APP) newLines(step(i), look, n).firstOrNull()?.line else null
        return listOf(RunEffect.YourTurn(step(i), reason, n, look, news), RunEffect.LookIn(IDLE_LOOK))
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
        // He sent it himself, and nobody heard which button that was.
        val typed = typedFor(s.i)?.takeIf { !turnBlocksStep && steps[s.i].step.once && !isOtherChat(step(s.i), look) }
        if (typed != null && SentText.typed(old).any { Clean.text(it.text) == Clean.text(typed) } &&
            SentText.typed(look).none { Clean.text(it.text) == Clean.text(typed) } &&
            SentText.wentOut(old, look, typed)
        ) {
            return turnOver(s, now)
        }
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
    private fun hasButton(step: Step): Boolean =
        step.mark != null && !step.isTyping && step.kind != StepKind.PRESS_PLACE && step.kind != StepKind.SWIPE && !step.isCarried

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
    private fun isOtherChat(step: Step, look: Look): Boolean = step.person?.let { !Persons.isFor(look, it) } == true

    private fun isUnsent(i: Int, look: Look): Boolean {
        val typed = typedFor(i)?.let(Clean::text)?.ifEmpty { null } ?: return false
        return !isOtherChat(step(i), look) && SentText.typed(look).any { Clean.text(it.text) == typed }
    }

    /** He was asked if this step went out. After a "no" it gets its ring again and is still his: a second press by us could send it twice. */
    private var staysHis = -1
    private var asksLeft = 0

    /** @param again it was the "Try again" of the app, and not the button of the step. What becomes of it is watched like the first time. */
    private fun turnOver(s: RunState.YourTurn, now: Long, again: Boolean = false, his: RunEvent.UserPressed? = null): List<RunEffect> {
        wasHis = true
        goneSince = -1
        val step = steps[s.i].step
        // "Go on", and his message still stands in its field. Perhaps he only tidied up, or he sent it and the page is slow. Only he knows. After
        // his "no" to a press of the app he had his turn for exactly this, and isn't asked the same twice.
        if (his == null && !again && !turnBlocksStep && step.once && (!doubted || staysHis == s.i) && last?.let { isUnsent(s.i, it) } == true) {
            asksLeft = if (staysHis == s.i) asksLeft - 1 else MOST_ASKS
            staysHis = s.i
            if (asksLeft <= 0) {
                nameAt(s.i, last)?.let { notes += RunNote.NotSent(it) }
                return RunEffect.GoesOn + next(now)
            }
            return ask(s.i, Question.DidItWork(step(s.i), byUser = true), now)
        }
        if (step.once && !turnBlocksStep) {
            sent += steps[s.i].key
            hisOwn(step)
            if (again) {
                post.isTriedAgain(s.i, now)
            } else {
                post.isSettled(s.i)
                writeDown(s.i, now, isHis = true)
            }
        } else if (his != null && reach.out[s.i] && !turnBlocksStep && !again) {
            // A sticker that he pressed himself may wait for the network as well.
            sent += steps[s.i].key
            writeDown(s.i, now, isHis = true)
        }
        // Our own press did nothing here, but the finger of the user did.
        val save = task?.takeIf { doubted && !step.byFinger && !again }?.let { save(Learner.needsFinger(it, steps[s.i])) }.orEmpty()
        if (his != null && (reach.out[s.i] || hasShownIt(step) && doubted) && !turnBlocksStep) {
            // His press can end in a window as well as ours.
            hisOut = s.i
            before = his.look
            node = his.node
            state = RunState.Verifying(s.i)
            stateSince = now
            return save + RunEffect.GoesOn + RunEffect.LookIn(patience.fast)
        }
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
        /** The bar with the name is in this part of the page. */
        const val TOP_PART = 8

        const val COUNT_FROM = 3
        private const val ON_LIST = -2

        /** So long a page gets to go away after "back". */
        private const val LEAVES_MILLIS = 700L
        private const val SLOWLY_MILLIS = 5_000L

        /** So long a call gets to say that it reaches nobody. */
        private const val RINGS_MILLIS = 1_700L

        /** So long the messages from his other devices get to come, before something goes out with a single press. */
        private const val SYNC_MILLIS = 1_500L

        /** So many pages of messages from one morning are looked through. */
        private const val MOST_ABOVE = 4

        /** So long the line below the name gets to come. */
        private const val KIND_MILLIS = 1_500L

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

        /** So often he is asked if the same message went out. Then he is named at the end. */
        const val MOST_ASKS = 3
        const val MOST_HIDES = 2

        /** So many lines with a counter in them can be gone beside the one that says which account it is. */
        private const val COUNTERS = 3

        /** So long a chat may need until its messages are there. */
        private const val FILLS_MILLIS = 20_000L

        /** So long it may say that it still looks for new messages. Then he is asked. */
        private const val UPDATES_MILLIS = 10_000L

        /** So long nothing may come into a chat before something goes out there, and so long that is waited for where many write at once. */
        private const val QUIET_MILLIS = 700L
        private const val TALKS_MILLIS = 4_000L
        private const val MOST_ASKED = 3

        /** So much longer than in the show a game gets that only starts. What it has to load there is another thing each day. */
        private const val STARTS_MILLIS = 10_000L
        private const val STARTS_LATE = 20_000L

        /** And so much longer everything in it. Older tasks don't know how long it took. */
        private const val LATER_MILLIS = 300L
        private const val MOST_LATER = 5_000L
        private const val UNKNOWN_MILLIS = 1_500L

        /** So long a page gets after something was closed on it. */
        private const val FREED_MILLIS = 1_000L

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
        const val SLOW_TO_CLOSE = 4_000L

        /** So many pages in a row may say hello. */
        const val WELCOMES = 6

        /** Where [Sight.can] says that a thing takes a long press. */
        const val CAN_BE_HELD = 2

        /** So many things have to tell two pages apart. */
        const val FEW_SIGNS = 3

        /** So many pages are left out at once when the app was left on a later one. */
        const val FARTHEST = 4

        /** So many steps of looking around at most, with the way back. */
        private const val LONGEST_DETOUR = 8

        /** Below this part of the page stands the bar with the tabs. */
        private const val BOTTOM = 0.8

        /** So long the page gets to show that his own press worked. */
        const val HIS_PRESS_MILLIS = 2_000L

        val sureNo = setOf(StepKind.OPEN_APP, StepKind.ENTER, StepKind.PRESS_PLACE)

        /** With these the page of a row is over. */
        private val sentences = Regex("(?<=[.!?…])\\s+|\\n+")
        val outOfRow = setOf(StepKind.OPEN_APP, StepKind.HOME, StepKind.BACK, StepKind.PICK_IN_LIST)
        private val offPage = setOf(StepKind.OPEN_APP, StepKind.HOME, StepKind.BACK)

        /**
         * So sure the net has to be. Below that the user is asked. In apps it didn't know, and before the rules have their say, it then takes
         * another thing for the button in 3 of 1,000 cases or less when the button isn't on the page at all.
         */
        private const val SURE = 0.95f

        /** For pointing at something this is enough. Somebody in a hurry says yes to whatever is shown, so it has to be right nearly every time. */
        private const val LIKELY = 0.8f

        /** As a part of the screen. */
        private const val STAYED = 0.05f

        /** A page with fewer lines says too little to be known by them. */
        private const val ENOUGH_LINES = 3

        /** With so many others it is one of several. */
        private const val ALIKE = 2
        private val recognisable = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PICK_IN_LIST, StepKind.SET_SWITCH)
        private val ticking = setOf(StepKind.PRESS, StepKind.PICK_IN_LIST, StepKind.SET_SWITCH)

        /** Steps that can lead to another page. */
        val opening = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PICK_IN_LIST, StepKind.PICK_DATE)
        const val ANSWER_MILLIS = 120_000L

        /** So long a word beside a new message may be another one than beside the older ones. */
        const val SETTLES_MILLIS = 2_500L

        /** "Goes out in 5 seconds", or a sentence like "On its way": then it is over. */
        const val STANDS_MILLIS = 8_000L

        /** A window that is only passing by is gone after this time. */
        const val WINDOW_MILLIS = 700L

        /** A slow network takes some seconds until the message stands there. */
        const val ARRIVES_MILLIS = 6_000L
        const val HIS_WINDOW_MILLIS = 8_000L
    }
}
