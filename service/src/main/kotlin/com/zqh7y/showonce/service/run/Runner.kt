package com.zqh7y.showonce.service.run

import android.view.accessibility.AccessibilityEvent
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.brain.run.OwnCall
import com.zqh7y.showonce.brain.run.Question
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunMachine
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.RunState
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.run.isAimed
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.service.Body
import com.zqh7y.showonce.service.Events
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.over.Answer
import com.zqh7y.showonce.service.over.DotPlace
import com.zqh7y.showonce.service.over.Hand
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.press.Reason
import com.zqh7y.showonce.service.press.Target
import com.zqh7y.showonce.service.press.Track
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.watch.Show
import com.zqh7y.showonce.service.watch.Watcher
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Carries out what [RunMachine] decides. The machine and everything it asks for lives on the worker thread,
 * drawing on the main thread.
 */
internal class Runner(
    private val body: Body,
    private val request: RunRequest,
    private val keyboard: (hidden: Boolean) -> Unit,
    private val learned: (Task) -> Unit,
    private val goesOut: (SoFar, () -> Unit) -> Unit,
    private val over: (RunResult) -> Unit,
) {
    private val words = body.words.context
    private val machine = RunMachine()
    private val task by lazy { body.phone.signed(request.task) }
    private val todo = ArrayDeque<RunEffect>()
    private var busy = false
    private var seen: Pair<Snapshot, Look>? = null
    private var helper: Watcher? = null
    private var progress = ""
    private var share = 0f

    /** Whatever finger came down before this, like the one on "Do it" in our own app, isn't about this run. */
    private val begunAt = body.clock.running()

    /** The machine is awake. Only the worker knows this. */
    private var isBegun = false

    /** A finger came down before that, on the page or on our bar. It is told as soon as the machine can hear it. */
    private var early: Boolean? = null

    /** When a button was pressed that calls somebody. The call that begins now is ours. */
    @Volatile
    private var calledAt = Long.MIN_VALUE / 2

    @Volatile
    private var wasInCall = false

    /** Somebody else calls. Nothing is pressed any more, and the next look ends the run. */
    private val isCalled: Boolean get() = !wasInCall && now() - calledAt > OUR_CALL && body.phone.inCall()

    /** So much of what went out is written down. */
    private var written = request.sent.size

    /** False from the moment Stop was pressed. */
    @Volatile
    var going = true
        private set

    /** A finger of the user came down, and the machine doesn't know about it yet, because the worker is busy. */
    @Volatile
    private var felt = false

    /** When the user touched the page the last time. */
    @Volatile
    private var fingerAt = Long.MAX_VALUE

    /** A finger lies on our own bar. Perhaps it is about to press "Stop". */
    @Volatile
    private var held = false

    /** [com.zqh7y.showonce.service.press.Press] asks this right before every press. The user always wins. */
    val mayPress: Boolean get() = going && !felt && !held && !isCalled

    /** Comes on the main thread. */
    fun start() {
        // Stopped before the sensor was ready.
        if (!going) return
        body.overlays.hand = object : Hand {
            override fun down() {
                held = true
            }

            override fun up(chose: Boolean) {
                // Next to "Stop": most likely he wanted to press it.
                if (!chose) touched(onPage = false)
                held = false
            }
        }
        body.listen(Events.ALL)
        body.worker.now {
            val s = body.settings
            val today = body.clock.here().toLocalDate()
            give(RunEvent.Start(task, now(), s.speed, request.from, request.until, request.sent, s.noTouch, today, request.again, body.kinds::isSellingGame))
            isBegun = true
            early?.let { give(RunEvent.Touched(now(), onPage = it)) }
        }
    }

    /** Works at once, whatever the worker is doing. Comes on the main thread. */
    fun stop(why: StopReason = StopReason.USER) {
        if (!going) return
        going = false
        body.overlays.clear()
        body.worker.forgetAll()
        body.worker.now {
            // The machine hasn't heard of this run yet, so it has nothing to stop. Without an end the app would think for ever that it works.
            if (isBegun) give(RunEvent.Stop(now(), why)) else finish(RunResult.Stopped(why, request.from, 0, emptyList(), 0, request.sent))
        }
    }

    /**
     * A finger on the screen that isn't ours. Comes on the main thread.
     * @param at when it came down. On a busy phone we hear of it later.
     */
    fun touched(at: Long = now(), onPage: Boolean = true) {
        if (!going || at < begunAt) return
        felt = true
        if (onPage) fingerAt = at
        body.worker.now {
            felt = false
            if (!isBegun) {
                early = early == true || onPage
                return@now
            }
            give(RunEvent.Touched(now(), onPage))
            // This page never tells what was pressed. Perhaps it was the button that sends.
            // Not when a question listens to a double tap: then the watcher tells what became of it.
            if (onPage && isSilent() && !(helper != null && body.aloud.isOn)) give(RunEvent.Missed(now()))
        }
    }

    private fun isSilent(): Boolean {
        val s = seen?.first ?: return false
        val pkg = s.screen.packageName
        return s.hides || pkg !in body.phone.launchers && body.kinds.hides(pkg)
    }

    /** Comes on the main thread. */
    fun event(e: AccessibilityEvent) {
        helper?.event(e) ?: hisPress(e)
    }

    /**
     * The run stands still because of his finger. What did it press? If it was the button that sends, the app must not press
     * it as well.
     */
    private fun hisPress(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED && e.eventType != AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) return
        if (body.clock.ofEvent(e.eventTime) < fingerAt) return
        val pkg = e.packageName?.toString()

        // It is only valid during this call.
        @Suppress("DEPRECATION")
        val copy = AccessibilityEvent.obtain(e)
        body.worker.now {
            val (snapshot, look) = seen ?: return@now
            if (machine.state !is RunState.Paused || pkg != look.screen.packageName) return@now
            val node = snapshot.pressed(copy, copy.source, changed = true)
            give(if (node != null) RunEvent.UserPressed(look, node, now()) else RunEvent.Missed(now()))
        }
    }

    private fun now() = body.clock.running()

    // ---- The machine ------------------------------------------------------------------------------------------------

    private fun give(e: RunEvent) {
        body.listener?.invoke(e)
        todo.addAll(machine.on(e))
        // The user pressed it himself.
        if (machine.outCount > written) writeDown(ahead = false)
        if (busy) return
        busy = true
        try {
            while (todo.isNotEmpty()) carryOut(todo.removeFirst())
        } finally {
            busy = false
        }
    }

    private fun carryOut(e: RunEffect) {
        body.listener?.invoke(e)
        when (e) {
            RunEffect.CheckStart -> check()

            is RunEffect.AskTexts -> give(RunEvent.Texts(request.texts))

            is RunEffect.Count -> count(e.left)

            is RunEffect.LookIn -> body.worker.later(e.millis, LOOK, ::look)

            is RunEffect.Act -> act(e)

            is RunEffect.Progress -> {
                progress = words.getString(R.string.bubble_of, e.done, e.total)
                share = e.done.toFloat() / maxOf(e.total, 1)
                main { body.overlays.working(progress, share, ::stopped) }
            }

            RunEffect.StillLoading -> main { body.overlays.working(words.getString(R.string.slow), share, ::stopped) }

            is RunEffect.Ask -> ask(e.question)

            RunEffect.MissedIt -> {
                body.buzz.missed()
                main { body.overlays.note(words.getString(R.string.missed_press)) }
            }

            is RunEffect.YourTurn -> yourTurn(e)

            RunEffect.Paused -> paused()

            RunEffect.GoesOn -> goesOn()

            is RunEffect.Save -> body.main.post { learned(e.task) }

            is RunEffect.Finish -> finish(e.result)
        }
    }

    /** Draws something, but not after Stop. */
    private fun main(draw: () -> Unit) {
        body.main.post { if (going) draw() }
    }

    private fun stopped() = stop(StopReason.USER)

    private fun check() {
        wasInCall = body.phone.inCall()
        val split = body.read().split
        val problem = body.phone.problem(task, split)
        if (problem == null && task !== request.task) body.main.post { learned(task) }
        give(RunEvent.Checked(problem))
    }

    private fun count(left: Int) {
        if (request.counted) {
            give(RunEvent.Tick)
            return
        }
        val text = words.getString(R.string.starts_in, request.task.name, left)
        main { body.overlays.bar(text, emptyList(), works = true, stop = ::stopped) }
        body.worker.later(SECOND, TICK, ::tick)
    }

    /** Whoever has a finger on the bubble aims at "Stop", so the time stands still. */
    private fun tick() {
        if (held) body.worker.later(AGAIN, TICK, ::tick) else give(RunEvent.Tick)
    }

    // ---- Looking ----------------------------------------------------------------------------------------------------

    private fun look() {
        if (!going) return
        // Whoever has a finger on the bubble thinks about "Stop". Until he knows, nothing goes on.
        if (held) {
            body.worker.later(AGAIN, LOOK, ::look)
            return
        }
        if (isCalled) {
            body.main.post { stop(StopReason.CALL) }
            return
        }
        wasInCall = body.phone.inCall()
        val s = body.eyes.look()
        if (s == null) {
            body.worker.later(AGAIN, LOOK, ::look)
            return
        }
        val l = Look(s.screen)
        seen = s to l
        makeRoomToType(s.screen)
        give(RunEvent.Looked(l, now()))
    }

    /** The keyboard came, or the page went up with it. The bubble must not lie on the field, and not on the keys. */
    private fun makeRoomToType(s: Screen) {
        val turn = machine.state as? RunState.YourTurn ?: return
        if (!turn.reason.isTyping) return
        val field = s.nodes.firstOrNull { it.focused && it.editable && it.visible } ?: turn.node?.let(s.nodes::getOrNull)?.takeIf { it.editable }
        val keys = s.keyboard?.box?.top
        val wanted = DotPlace.wanted(s)
        main { body.overlays.typing(field?.box, wanted, keys) }
    }

    private val YourTurnReason.isTyping get() = this == YourTurnReason.PASSWORD || this == YourTurnReason.CODE || this == YourTurnReason.KEYBOARD

    // ---- Pressing ---------------------------------------------------------------------------------------------------

    private fun act(e: RunEffect.Act) {
        val box = place(e)
        if (box == null || e.ring <= 0) {
            if (box != null) main { body.overlays.keepFree(box) }
            perform(e)
            return
        }
        main { body.overlays.ring(box, e.ring) }
        body.worker.later(e.ring, ACT) { perform(e) }
    }

    private fun place(e: RunEffect.Act): Box? {
        val s = e.look?.screen ?: return null
        return when (val a = e.action) {
            is Action.Press -> s.nodes[a.node].box

            is Action.Write -> s.nodes[a.node].box

            is Action.Enter -> s.nodes[a.node].box

            is Action.Carry -> s.nodes[a.node].box

            is Action.PressPlace -> {
                val x = (a.x * s.width).toInt()
                val y = (a.y * s.height).toInt()
                Box(x - 1, y - 1, x + 1, y + 1)
            }

            else -> null
        }
    }

    private fun perform(e: RunEffect.Act) {
        if (machine.mayGoOut(e) && mayPress) writeDown(ahead = true)
        val isCall = (e.action as? Action.Press)?.let { a -> e.look?.let { OwnCall.begins(it, a.node) } } == true
        val how = doIt(e)
        if (isCall && how != Outcome.CHANGED) calledAt = now()
        main { body.overlays.clean() }
        give(RunEvent.Acted(how, now(), body.press.why))
    }

    /**
     * If the phone or the app dies right after a message went out, only this knows about it.
     * @param ahead it goes out next, so this waits until it is really saved. A full phone doesn't keep anybody from working.
     */
    private fun writeDown(ahead: Boolean) {
        val far = machine.soFar(now(), ahead) ?: return
        written = far.sent.size
        val saved = CountDownLatch(if (ahead) 1 else 0)
        body.main.post { goesOut(far, saved::countDown) }
        try {
            saved.await(MOST_SAVING, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun doIt(e: RunEffect.Act): Outcome {
        if (!mayPress) return Outcome.CHANGED
        val old = seen ?: return Outcome.CHANGED
        // Only what we saw last can be pressed.
        if (e.look != null && e.look !== old.second) return Outcome.CHANGED
        val (snapshot, last) = if (e.action.isAimed) lookAgain() ?: return changed("the page didn't come once more") else old
        val a = if (e.action.isAimed) machine.again(e, last) ?: return changed("the button is gone, or another one now") else e.action
        val s = last.screen
        return when (a) {
            is Action.Open -> if (body.phone.open(a.packageName, a.atStart)) Outcome.DONE else Outcome.REFUSED

            is Action.Press -> press(Target.Thing(snapshot, last, a.node, a.hold, a.byFinger, a.at, a.twice))

            is Action.Write -> press(Target.Field(snapshot, last, a.node, a.text))

            is Action.Enter -> press(Target.EnterKey(snapshot, last, a.node))

            is Action.PressPlace -> a.way(s.width, s.height).single().let { (x, y) ->
                // A finger that stays at its place is a way to nowhere.
                press(a.stood?.let { Target.Fingers(listOf(Track(listOf(x to y), 0, it)), last) } ?: Target.Place(last, x, y, a.twice))
            }

            is Action.SwipeOver -> press(Target.Fingers(listOf(track(a, a.way(s.width, s.height))), last))

            is Action.Carry ->
                press(Target.Carry(snapshot, last, a.node, a.onto, a.way(last), (a.stood ?: 0) + Press.HOLD_MORE, a.millis ?: SWIPE_MILLIS))

            is Action.Scroll -> press(Target.Scroller(snapshot, last, a.node, a.forward))

            Action.Back -> press(Target.Back)

            Action.Home -> press(Target.Home)

            Action.HideKeyboard -> {
                body.main.post { keyboard(true) }
                Outcome.DONE
            }
        }
    }

    private fun changed(why: String): Outcome {
        if (mayPress) body.note("not pressed: $why")
        return Outcome.CHANGED
    }

    private fun track(a: Action.SwipeOver, way: List<Pair<Float, Float>>): Track = a.stood.let { stood ->
        val millis = a.millis ?: SWIPE_MILLIS
        val turns = a.via.isNotEmpty()
        if (stood == null) Track(way, 0, millis, turns = turns) else Track(way, 0, millis, stood + Press.HOLD_MORE, Press.REST_MILLIS, turns)
    }

    /**
     * The ring was on the screen, and perhaps something was written down. Meanwhile the page can be another one. A big app that is busy
     * for a moment doesn't answer at once, and that alone says nothing about the button.
     */
    private fun lookAgain(): Pair<Snapshot, Look>? {
        val end = now() + UNTIL_ANSWER
        repeat(MOST_LOOKS) {
            if (!mayPress) return null
            body.eyes.look()?.let { s -> return (s to Look(s.screen)).also { seen = it } }
            if (now() > end) return null
            try {
                Thread.sleep(UNTIL_ANSWER / MOST_LOOKS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return null
            }
        }
        return null
    }

    private fun press(t: Target): Outcome = body.press.press(t, Reason.RUN)

    // ---- The user's part --------------------------------------------------------------------------------------------

    private fun ask(q: Question) {
        stopWatching()
        body.buzz.clear()
        when (q) {
            is Question.Which -> {
                val name = body.words.name(q.step)
                val text = if (name != null) words.getString(R.string.where, name) else words.getString(R.string.where_nameless)
                val boxes = q.nodes.map { q.look.screen.nodes[it].box }
                val spoken = body.words.choices(q.look, q.nodes)
                val numbers = q.nodes.indices.map { i -> Answer("${i + 1}", acts = true, spoken[i]) { answer(RunEvent.Chosen(i, now())) } }
                val none = Answer(words.getString(R.string.choice_none)) { answer(RunEvent.Chosen(null, now())) }
                // "Is it one of these?" can also be answered by pressing it.
                watchOnePress(Way.GLASS) { body.overlays.ask(text, numbers + none, ::stopped, boxes, watches = true, onPage = true) }
            }

            is Question.Show -> {
                val typing = q.step.kind == StepKind.TYPE || q.step.kind == StepKind.ENTER
                val name = body.words.name(q.step)
                val text = when {
                    typing -> words.getString(R.string.show_field)
                    name != null -> words.getString(R.string.show_me, name)
                    else -> words.getString(R.string.show_me_nameless)
                }
                watchOnePress(Way.GLASS) { body.overlays.ask(text, emptyList(), ::stopped, watches = true, onPage = true) }
            }

            Question.Popup -> watchOnePress(Way.GLASS) {
                body.overlays.ask(words.getString(R.string.popup), emptyList(), ::stopped, watches = true, onPage = true)
            }

            is Question.DidItWork -> {
                // "Send" stands beside everybody. With his name it is clear which one is meant.
                val who = q.step.mark?.let { m -> m.row?.takeIf { !it.whole }?.name ?: q.step.person.takeIf { m.line != null } }
                val name = listOfNotNull(body.words.name(q.step), who).distinct().joinToString(" · ").ifEmpty { null }
                val text = when {
                    q.byUser && name != null -> words.getString(R.string.missed_did_it_work, name)
                    q.byUser -> words.getString(R.string.missed_did_it_work_nameless)
                    name != null -> words.getString(R.string.did_it_work, name)
                    else -> words.getString(R.string.did_it_work_nameless)
                }
                main { body.overlays.ask(text, listOf(yesNo(R.string.choice_yes, true), yesNo(R.string.choice_no, false)), ::stopped) }
            }

            is Question.FieldInUse -> {
                val box = seen?.second?.screen?.nodes?.getOrNull(q.node)?.box
                val answers = listOf(yesNo(R.string.choice_replace, true), yesNo(R.string.choice_leave, false))
                main {
                    body.overlays.ask(words.getString(R.string.field_in_use), answers, ::stopped, near = listOfNotNull(box))
                    box?.let { body.overlays.ring(it, 0) }
                }
            }

            is Question.SentToday -> {
                val answers = listOf(yesNo(R.string.choice_do_not_send, false), yesNo(R.string.choice_send_again, true))
                main { body.overlays.ask(words.getString(R.string.sent_today), answers, ::stopped) }
            }

            is Question.OtherPlace -> {
                val answers = listOf(yesNo(R.string.choice_no, false), yesNo(R.string.choice_yes, true))
                main { body.overlays.ask(words.getString(R.string.other_place, q.name), answers, ::stopped) }
            }
        }
        body.main.post { keyboard(false) }
    }

    private fun yesNo(word: Int, yes: Boolean) = Answer(words.getString(word), acts = yes) { answer(RunEvent.Answered(yes, now())) }

    /** Comes on the main thread, from a pressed word. */
    private fun answer(e: RunEvent) {
        body.overlays.unask()
        body.worker.now {
            stopWatching()
            give(e)
        }
    }

    private fun yourTurn(e: RunEffect.YourTurn) {
        body.buzz.clear()
        val name = body.words.name(e.step)
        val box = e.node?.let { n -> e.look?.screen?.nodes?.getOrNull(n)?.box }
        val text = when (e.reason) {
            YourTurnReason.PASSWORD -> words.getString(R.string.your_password)

            YourTurnReason.CODE -> words.getString(R.string.your_code)

            YourTurnReason.KEYBOARD -> if (e.step.kind == StepKind.ENTER) {
                words.getString(R.string.your_enter)
            } else {
                words.getString(R.string.your_text, e.step.values.text.orEmpty())
            }

            YourTurnReason.SYSTEM_DIALOG -> words.getString(R.string.your_dialog)

            else -> if (e.news != null) {
                words.getString(R.string.your_turn_news, e.news.orEmpty().let { if (it.length > NEWS) it.take(NEWS).trim() + "…" else it })
            } else if (!body.aloud.isOn && e.step.values.toX != null) {
                // One word on a button wouldn't tell him what to do.
                val what = body.words.of(Sentences.of(e.step.copy(doer = Doer.APP, sometimes = false))).replaceFirstChar(Char::lowercaseChar)
                words.getString(R.string.your_turn_do, what)
            } else if (body.aloud.isOn && (e.step.isCarried || e.step.kind == StepKind.SWIPE || e.step.kind == StepKind.PRESS_PLACE)) {
                // A drawn finger doesn't work now, and there is no button to name.
                words.getString(R.string.your_turn_step, body.words.of(Sentences.of(e.step)).replaceFirstChar(Char::lowercaseChar))
            } else if (name != null) {
                words.getString(R.string.your_turn, name)
            } else {
                words.getString(R.string.your_turn_nameless)
            }
        }
        val typing = e.reason.isTyping
        // What the user typed can't be seen, and must not be, and a slide isn't heard like a press. So he says when it is done.
        val isSlid = e.look?.let { l -> e.node?.let { Guard.isSlider(l, it) } } == true
        val isHeard = !typing && !isSlid && box != null && e.step.values.toX == null
        val goOn = if (isHeard) null else Answer(words.getString(R.string.choice_go_on), acts = true) { answer(RunEvent.GoOn(now())) }
        main {
            keyboard(false)
            body.overlays.unask()
            body.overlays.bar(text, listOfNotNull(goOn), works = true, stop = ::stopped)
            if (typing) body.overlays.ringToType(box) else box?.let { body.overlays.ring(it, 0) }
        }
        if (!typing) watchOnePress(Way.EVENTS) {}
    }

    private fun paused() {
        body.worker.forget(TICK)
        body.worker.forget(LOOK)
        body.worker.forget(ACT)
        val text = words.getString(R.string.touched)
        main {
            keyboard(false)
            body.overlays.clean()
            body.overlays.noFrame()
            val goOn = Answer(words.getString(R.string.choice_go_on), acts = true) { answer(RunEvent.GoOn(now())) }
            body.overlays.bar(text, listOf(goOn), works = false, stop = ::stopped)
        }
    }

    private fun goesOn() {
        stopWatching()
        val text = progress
        main {
            body.overlays.unask()
            body.overlays.working(text, share, ::stopped)
        }
    }

    // ---- "Press the right one yourself" -----------------------------------------------------------------------------

    /**
     * The red frame is a promise: what is pressed now is heard. So the question comes only when that is true. If a phone
     * needs too long for it, the question comes all the same, and the page itself tells what became of it.
     */
    private fun watchOnePress(way: Way, ask: () -> Unit) {
        stopWatching()
        val mind = WatchMind(Show.context(body), WordHash(request.task.salt), body.settings.hiding, way, onlyOne = true, body.aloud::isOn)
        val w = Watcher(body, mind) { o ->
            when (o) {
                is Order.Pressed -> {
                    stopWatching()
                    // The step calls somebody, only with his finger.
                    if (OwnCall.begins(o.look, o.node)) calledAt = now()
                    give(RunEvent.UserPressed(o.look, o.node, now()))
                    // That was another button. He is still to press the right one.
                    if (machine.state is RunState.YourTurn && helper == null) watchOnePress(Way.EVENTS) {}
                }

                Order.Missed -> give(RunEvent.Missed(now()))

                else -> Unit
            }
        }
        helper = w
        var asked = false
        val now = {
            body.worker.forget(ASK)
            if (helper === w && !asked) main(ask)
            asked = true
        }
        body.worker.later(MOST_SILENT, ASK, now)
        w.start(now)
    }

    private fun stopWatching() {
        val h = helper ?: return
        helper = null
        body.worker.forget(ASK)
        h.end()
        body.listen(Events.ALL)
        body.main.post { body.overlays.unnote() }
    }

    // ---- The end ----------------------------------------------------------------------------------------------------

    private fun finish(r: RunResult) {
        stopWatching()
        body.listen(Events.NONE)
        going = false
        body.worker.forgetAll()
        body.main.post {
            keyboard(false)
            body.overlays.clear()
            if (r is RunResult.Done) body.buzz.clear()
            over(r)
        }
    }

    private companion object {
        const val LOOK = "look for the step"
        const val ACT = "act"
        const val TICK = "tick"
        const val ASK = "ask"

        /** A question waits at most so long until a finger would be heard. */
        const val MOST_SILENT = 3_000L
        const val AGAIN = 250L
        const val SECOND = 1_000L
        const val SWIPE_MILLIS = 180L

        /** So long an app that is busy may take to show its page once more, right before a press. */
        const val UNTIL_ANSWER = 1_500L
        const val MOST_LOOKS = 10
        const val OUR_CALL = 15_000L

        /** So long a message waits for its note at most. */
        const val MOST_SAVING = 1_500L

        /** So much of a new sentence stands in the bubble. */
        const val NEWS = 140
    }
}
