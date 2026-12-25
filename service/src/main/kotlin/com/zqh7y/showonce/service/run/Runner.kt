package com.zqh7y.showonce.service.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.brain.run.Question
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunMachine
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.pen.TaskPicture
import com.zqh7y.showonce.service.Body
import com.zqh7y.showonce.service.Events
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.over.Answer
import com.zqh7y.showonce.service.over.Hand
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
    private val picture = TaskPicture.of(request.task)
    private val todo = ArrayDeque<RunEffect>()
    private var busy = false
    private var seen: Pair<Snapshot, Look>? = null
    private var helper: Watcher? = null
    private var progress = ""
    private var share = 0f

    /** When we pressed something that sends or calls. A call that begins now is ours. */
    private var onceAt = Long.MIN_VALUE / 2
    private var wasInCall = false

    /** So much of what went out is written down. */
    private var written = request.sent.size

    /** False from the moment Stop was pressed. */
    @Volatile
    var going = true
        private set

    /** A finger of the user came down, and the machine doesn't know about it yet, because the worker is busy. */
    @Volatile
    private var felt = false

    /** A finger lies on our own bar. Perhaps it is about to press "Stop". */
    @Volatile
    private var held = false

    /** [com.zqh7y.showonce.service.press.Press] asks this right before every press. The user always wins. */
    val mayPress: Boolean get() = going && !felt && !held

    /** Comes on the main thread. */
    fun start() {
        body.overlays.hand = object : Hand {
            override fun down() {
                held = true
            }

            override fun up(chose: Boolean) {
                // Next to "Stop": most likely he wanted to press it.
                if (!chose) touched()
                held = false
            }
        }
        body.listen(Events.PAGE)
        body.worker.now {
            val s = body.settings
            give(RunEvent.Start(request.task, now(), s.speed, request.from, request.until, request.sent, s.noTouch))
        }
    }

    /** Works at once, whatever the worker is doing. Comes on the main thread. */
    fun stop(why: StopReason = StopReason.USER) {
        if (!going) return
        going = false
        body.overlays.clear()
        body.worker.forgetAll()
        body.worker.now { give(RunEvent.Stop(now(), why)) }
    }

    /** A finger on the screen that isn't ours. Comes on the main thread. */
    fun touched() {
        if (!going) return
        felt = true
        body.worker.now {
            felt = false
            give(RunEvent.Touched(now()))
        }
    }

    fun event(e: android.view.accessibility.AccessibilityEvent) {
        helper?.event(e)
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
                progress = words.getString(R.string.step_of, e.done, e.total)
                share = picture.stops.getOrNull(machine.stepIndex - 1) ?: 0f
                main { body.overlays.working(picture, progress, share, listOf(stop())) }
            }

            RunEffect.StillLoading -> main { body.overlays.bar(picture, words.getString(R.string.slow), share, listOf(stop())) }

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

    private fun stop() = Answer(words.getString(R.string.choice_stop)) { stop(StopReason.USER) }

    private fun check() {
        wasInCall = body.phone.inCall()
        val split = body.read().split
        give(RunEvent.Checked(body.phone.problem(request.task, split)))
    }

    private fun count(left: Int) {
        if (request.counted) {
            give(RunEvent.Tick)
            return
        }
        val text = words.getString(R.string.starts_in, request.task.name, left)
        main { body.overlays.working(picture, text, 0f, listOf(stop())) }
        body.worker.later(SECOND, TICK) { give(RunEvent.Tick) }
    }

    // ---- Looking ----------------------------------------------------------------------------------------------------

    private fun look() {
        if (!going) return
        // Whoever has a finger on the bar thinks about "Stop". Until he knows, nothing goes on.
        if (held) {
            body.worker.later(AGAIN, LOOK, ::look)
            return
        }
        val calls = body.phone.inCall()
        if (calls && !wasInCall && now() - onceAt > OUR_CALL) {
            body.main.post { stop(StopReason.CALL) }
            return
        }
        wasInCall = calls
        val s = body.eyes.look()
        if (s == null) {
            body.worker.later(AGAIN, LOOK, ::look)
            return
        }
        val l = Look(s.screen)
        seen = s to l
        give(RunEvent.Looked(l, now()))
    }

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

            is Action.PressPlace -> {
                val x = (a.x * s.width).toInt()
                val y = (a.y * s.height).toInt()
                Box(x - 1, y - 1, x + 1, y + 1)
            }

            else -> null
        }
    }

    private fun perform(e: RunEffect.Act) {
        if (e.step?.once == true && mayPress) writeDown(ahead = true)
        val how = doIt(e.action, e.look)
        if (how != Outcome.CHANGED && e.step?.once == true) onceAt = now()
        main { body.overlays.clean() }
        give(RunEvent.Acted(how, now()))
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

    private fun doIt(a: Action, look: Look?): Outcome {
        if (!mayPress) return Outcome.CHANGED
        val (snapshot, last) = seen ?: return Outcome.CHANGED
        // Only what we saw last can be pressed.
        if (look != null && look !== last) return Outcome.CHANGED
        val s = last.screen
        return when (a) {
            is Action.Open -> if (body.phone.open(a.packageName, a.atStart)) Outcome.DONE else Outcome.REFUSED

            is Action.Press -> press(Target.Thing(snapshot, last, a.node, a.hold, a.byFinger))

            is Action.Write -> press(Target.Field(snapshot, last, a.node, a.text))

            is Action.Enter -> press(Target.EnterKey(snapshot, last, a.node))

            is Action.PressPlace -> press(Target.Place(last, a.x * s.width, a.y * s.height))

            is Action.SwipeOver -> press(Target.Fingers(listOf(swipe(a, s.width, s.height)), last))

            is Action.Scroll -> press(Target.Scroller(snapshot, last, a.node, a.forward))

            Action.Back -> press(Target.Back)

            Action.Home -> press(Target.Home)

            Action.HideKeyboard -> {
                body.main.post { keyboard(true) }
                Outcome.DONE
            }
        }
    }

    private fun press(t: Target): Outcome = body.press.press(t, Reason.RUN)

    /** Fast enough to throw the page, from where the finger started during the show. */
    private fun swipe(a: Action.SwipeOver, width: Int, height: Int): Track {
        val x = (a.x * width).coerceIn(width * 0.1f, width * 0.9f)
        val y = (a.y * height).coerceIn(height * 0.2f, height * 0.8f)
        val far = when (a.swipe) {
            Swipe.UP, Swipe.DOWN -> height * 0.45f
            Swipe.LEFT, Swipe.RIGHT -> width * 0.6f
        }
        val (fromX, toX) = when (a.swipe) {
            Swipe.LEFT -> maxOf(x, width * 0.8f).let { it to it - far }
            Swipe.RIGHT -> minOf(x, width * 0.2f).let { it to it + far }
            else -> x to x
        }
        val (fromY, toY) = when (a.swipe) {
            Swipe.UP -> maxOf(y, height * 0.7f).let { it to it - far }
            Swipe.DOWN -> minOf(y, height * 0.3f).let { it to it + far }
            else -> y to y
        }
        return Track(listOf(fromX to fromY, toX to toY), 0, SWIPE_MILLIS)
    }

    // ---- The user's part --------------------------------------------------------------------------------------------

    private fun ask(q: Question) {
        stopWatching()
        body.buzz.clear()
        when (q) {
            is Question.Which -> {
                val name = body.words.name(q.step)
                val text = if (name != null) words.getString(R.string.where, name) else words.getString(R.string.where_nameless)
                val boxes = q.nodes.map { q.look.screen.nodes[it].box }
                val numbers = q.nodes.indices.map { i -> Answer("${i + 1}", acts = true) { answer(RunEvent.Chosen(i, now())) } }
                val none = Answer(words.getString(R.string.choice_none)) { answer(RunEvent.Chosen(null, now())) }
                // "Is it one of these?" can also be answered by pressing it.
                watchOnePress(Way.GLASS) { body.overlays.ask(text, numbers + none + stop(), boxes) }
            }

            is Question.Show -> {
                val typing = q.step.kind == StepKind.TYPE || q.step.kind == StepKind.ENTER
                val name = body.words.name(q.step)
                val text = when {
                    typing -> words.getString(R.string.show_field)
                    name != null -> words.getString(R.string.show_me, name)
                    else -> words.getString(R.string.show_me_nameless)
                }
                watchOnePress(Way.GLASS) { body.overlays.ask(text, listOf(stop()), watches = true) }
            }

            Question.Popup -> watchOnePress(Way.GLASS) { body.overlays.ask(words.getString(R.string.popup), listOf(stop()), watches = true) }

            is Question.DidItWork -> {
                val name = body.words.name(q.step)
                val text = when {
                    q.byUser && name != null -> words.getString(R.string.missed_did_it_work, name)
                    q.byUser -> words.getString(R.string.missed_did_it_work_nameless)
                    name != null -> words.getString(R.string.did_it_work, name)
                    else -> words.getString(R.string.did_it_work_nameless)
                }
                main { body.overlays.ask(text, listOf(yesNo(R.string.choice_yes, true), yesNo(R.string.choice_no, false), stop())) }
            }

            is Question.FieldInUse -> {
                val box = seen?.second?.screen?.nodes?.getOrNull(q.node)?.box
                val answers = listOf(yesNo(R.string.choice_replace, true), yesNo(R.string.choice_leave, false), stop())
                main {
                    body.overlays.ask(words.getString(R.string.field_in_use), answers)
                    box?.let { body.overlays.ring(it, 0) }
                }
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

            else -> if (name != null) words.getString(R.string.your_turn, name) else words.getString(R.string.your_turn_nameless)
        }
        val typing = e.reason == YourTurnReason.PASSWORD || e.reason == YourTurnReason.CODE || e.reason == YourTurnReason.KEYBOARD
        // What the user typed can't be seen, and must not be. So he says when it is done.
        val goOn = if (typing || box == null) Answer(words.getString(R.string.choice_go_on), acts = true) { answer(RunEvent.GoOn(now())) } else null
        main {
            keyboard(false)
            body.overlays.unask()
            body.overlays.working(picture, text, share, listOfNotNull(goOn, stop()))
            box?.let { body.overlays.ring(it, 0) }
        }
        if (!typing) watchOnePress(Way.EVENTS) {}
    }

    private fun paused() {
        body.worker.forget(LOOK)
        body.worker.forget(ACT)
        val text = words.getString(R.string.touched)
        main {
            keyboard(false)
            body.overlays.clean()
            body.overlays.noFrame()
            body.overlays.bar(
                picture,
                text,
                share,
                listOf(
                    Answer(words.getString(R.string.choice_go_on), acts = true) {
                        answer(RunEvent.GoOn(now()))
                    },
                    stop(),
                ),
            )
        }
    }

    private fun goesOn() {
        stopWatching()
        val text = progress
        main {
            body.overlays.unask()
            body.overlays.working(picture, text, share, listOf(stop()))
        }
    }

    // ---- "Press the right one yourself" -----------------------------------------------------------------------------

    /**
     * The red frame is a promise: what is pressed now is heard. So the question comes only when that is true. If a phone
     * needs too long for it, the question comes all the same, and the page itself tells what became of it.
     */
    private fun watchOnePress(way: Way, ask: () -> Unit) {
        stopWatching()
        val mind = WatchMind(Show.context(body), WordHash(request.task.salt), body.settings.hiding, way, onlyOne = true)
        val w = Watcher(body, mind) { o ->
            when (o) {
                is Order.Pressed -> {
                    stopWatching()
                    give(RunEvent.UserPressed(o.look, o.node, now()))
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
        body.listen(Events.PAGE)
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
        const val OUR_CALL = 15_000L

        /** So long a message waits for its note at most. */
        const val MOST_SAVING = 1_500L
    }
}
