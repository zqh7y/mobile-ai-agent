package com.zqh7y.showonce.service.watch

import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.WatchStop
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.service.Body
import com.zqh7y.showonce.service.Events
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.ShowOver
import com.zqh7y.showonce.service.over.Answer
import com.zqh7y.showonce.service.press.Reason
import com.zqh7y.showonce.service.press.Target

/** Tells the listener of a test that "Done" waits for an answer to "What did you press?". */
class Asks(val names: List<String>)

/** One show, from "Go ahead" to "Done". The bubble and its choices are here, the thinking is in [WatchMind]. */
internal class Show(
    private val body: Body,
    private val request: ShowRequest,
    private val way: Way = Way.BOTH,
    mind: WatchMind = WatchMind(context(body, request.inMiddle), WordHash(request.salt), body.settings.hiding, way, explores = body.aloud::isOn),
    private val over: (Shown) -> Unit,
) {
    private val words = body.words.context

    /** Another one after "Start again". Whatever the old one still says or notices counts no more. */
    @Volatile
    private var mind = mind

    @Volatile
    var watcher: Watcher? = null
        private set
    private var ended = false

    // Only used on the main thread.
    private var count = 0
    private var paused = false
    private var menu = false

    /** Not answered yet. */
    private var question: Order.Which? = null

    /** "Done" was pressed while a question was still open. It is asked first, else a press would be missing in the task. */
    private var ending = false
    private var pausedAt = 0L
    private val told = HashSet<Int>()

    fun start() {
        body.worker.now {
            begin()
            body.worker.later(CHECK, CHECKS, ::check)
        }
    }

    private fun begin() {
        if (request.fromHome) {
            body.press.press(Target.Home, Reason.ASKED)
            body.worker.later(UNTIL_HOME, BEGIN) { watch(::go) }
        } else {
            watch(::go)
        }
    }

    /** "The square" is called "Done" when it is read aloud. */
    private fun go() = note(words.getString(R.string.go), LONG, spoken = words.getString(R.string.go_spoken))

    /** The red frame is a promise: what is pressed now is seen. So it comes only when that is true. */
    private fun watch(then: () -> Unit = {}) {
        if (ended || watcher != null) return
        body.worker.later(TOO_SLOW, NOT_READY) { end(ShowEnd.BROKEN) }
        val m = mind
        watcher = Watcher(body, m) { told(it, m) }.also { w ->
            w.start {
                body.worker.forget(NOT_READY)
                body.listener?.invoke(READY)
                body.main.post {
                    if (ended || paused || menu || m !== mind) return@post
                    watching()
                    question?.let(::which)
                    then()
                }
            }
        }
    }

    /** On the main thread, but nothing any more from before "Start again". */
    private fun main(m: WatchMind, what: () -> Unit) {
        body.main.post { if (m === mind) what() }
    }

    private fun told(o: Order, m: WatchMind) {
        if (m !== mind) return
        when (o) {
            is Order.Count -> {
                val last = m.steps.lastOrNull()
                main(m) { counted(o.steps, last) }
            }

            Order.Missed -> {
                body.buzz.missed()
                main(m) { note(R.string.missed_press, SHORT) }
            }

            is Order.Which -> {
                body.buzz.missed()
                main(m) {
                    question = o
                    if (!menu && !paused) which(o)
                }
            }

            is Order.Hides -> main(m) {
                Link.host?.hides(o.packageName)
                if (told.add(R.string.slow_app)) note(R.string.slow_app, LONG)
            }

            // Once is enough: he may only have looked what came in.
            Order.Panel -> main(m) { if (told.add(R.string.panel_unseen)) note(R.string.panel_unseen, LONG) }

            is Order.Stop -> end(
                when (o.why) {
                    WatchStop.OFF_LIMITS -> ShowEnd.OFF_LIMITS
                    WatchStop.HIDDEN_SCREEN -> ShowEnd.HIDDEN_SCREEN
                    WatchStop.DANGER -> ShowEnd.DANGER
                    WatchStop.TOO_LONG -> ShowEnd.TOO_LONG
                },
            )

            else -> Unit
        }
    }

    // ---- The bubble -------------------------------------------------------------------------------------------------

    private fun counted(steps: Int, last: Step?) {
        if (steps > count) {
            body.buzz.tick()
            val say = when {
                last?.kind == StepKind.YOUR_TURN && last.values.yourTurn == YourTurnReason.PASSWORD -> R.string.password_seen
                last?.kind == StepKind.PRESS_PLACE -> R.string.only_place
                else -> null
            }
            if (say != null && told.add(say)) note(say, LONG)
        }
        count = steps
        // A question stays until he answers it. What was counted meanwhile is there afterwards.
        if (!paused && !menu && question == null) watching()
    }

    private fun watching() = body.overlays.watching(count, ::pause, ::more, ::done)

    /** The arrow. "Done" and "Pause" are on the bubble itself. */
    private fun more() {
        menu = true
        ending = false
        body.overlays.unnote()
        val answers = listOfNotNull(
            if (count > 0) Answer(words.getString(R.string.choice_undo), pressed = ::undo) else null,
            Answer(words.getString(R.string.bubble_again), pressed = ::again),
            Answer(words.getString(R.string.choice_cancel)) { finish(ShowEnd.CANCELLED) },
            Answer(words.getString(R.string.choice_go_on), pressed = ::close),
        )
        body.overlays.ask(words.resources.getQuantityString(R.plurals.so_far, count, count), answers, watches = true)
    }

    /** The steps are thrown away, and it begins like a new show. It asks nothing, for nothing was kept yet. */
    private fun again() {
        if (ended) return
        body.main.removeCallbacks(unnote)
        // From here on the old one is a stranger.
        mind = WatchMind(context(body, request.inMiddle), WordHash(request.salt), body.settings.hiding, way, explores = body.aloud::isOn)
        count = 0
        paused = false
        menu = false
        question = null
        ending = false
        pausedAt = 0L
        told.clear()
        body.overlays.clear()
        body.worker.now {
            if (ended) return@now
            body.worker.forget(BEGIN)
            body.worker.forget(NOT_READY)
            body.listen(Events.NONE)
            watcher?.end()
            watcher = null
            begin()
        }
    }

    /** "Done", wherever it was pressed. Comes on the main thread. */
    fun done() {
        val open = question ?: return finish(ShowEnd.DONE)
        ending = true
        menu = false
        body.listener?.invoke(Asks(open.names))
        which(open)
    }

    private fun close() {
        menu = false
        body.overlays.unask()
        watching()
        question?.let(::which)
    }

    // ---- "What did you press?" --------------------------------------------------------------------------------------

    private fun which(o: Order.Which) {
        body.overlays.unnote()
        val answers = o.nodes.zip(o.names) { node, name -> Answer(short(name)) { chosen(node) } }
        val other = Answer(words.getString(R.string.choice_other)) { chosen(null) }
        val boxes = o.nodes.map { o.look.screen.nodes[it].box }
        body.overlays.ask(words.getString(R.string.what_pressed), answers + other, watches = true, near = boxes)
    }

    private fun chosen(node: Int?) {
        question = null
        body.overlays.unask()
        watching()
        val m = mind
        body.worker.now {
            if (!ended && m === mind) m.answer(node).forEach { told(it, m) }
            body.main.post { if (ending) done() }
        }
    }

    private fun short(name: String) = if (name.length <= LONGEST_NAME) name else name.take(LONGEST_NAME - 1).trimEnd() + "…"

    private fun undo() {
        question = null
        close()
        val m = mind
        body.worker.now {
            if (ended || m !== mind) return@now
            m.undo().forEach { told(it, m) }
            val gone = m.undone ?: return@now
            val name = body.words.of(Sentences.of(gone))
            main(m) { note(words.getString(R.string.undone, name), SHORT) }
        }
    }

    private fun pause() {
        paused = true
        pausedAt = body.clock.running()
        body.overlays.paused(count, ::goOn, ::done)
        // Not only the colour has to say it.
        note(R.string.paused_watching, LONG)
        watcher?.hurry()
        body.worker.now {
            body.listen(Events.NONE)
            watcher?.end()
            watcher = null
        }
    }

    private fun goOn() {
        paused = false
        body.overlays.unnote()
        body.worker.now { watch() }
    }

    private fun note(text: Int, millis: Long) = note(words.getString(text), millis)

    private fun note(text: String, millis: Long, spoken: String? = null) {
        if (menu) return
        body.overlays.note(text, spoken)
        body.main.removeCallbacks(unnote)
        body.main.postDelayed(unnote, body.aloud.time(millis))
    }

    private val unnote = Runnable { body.overlays.unnote() }

    // ---- The end ----------------------------------------------------------------------------------------------------

    /** Things that end a show by themselves. */
    private fun check() {
        if (ended) return
        val quietSince = watcher?.lastTouch ?: pausedAt
        when {
            body.phone.inCall() -> end(ShowEnd.CALL)
            body.phone.isLocked() -> end(ShowEnd.LOCKED)
            quietSince > 0 && body.clock.running() - quietSince > QUIET -> end(ShowEnd.QUIET)
            else -> body.worker.later(CHECK, CHECKS, ::check)
        }
    }

    /** Comes on the main thread. From now on nothing is watched. */
    fun finish(why: ShowEnd) {
        body.main.removeCallbacks(unnote)
        watcher?.hurry()
        body.overlays.clear()
        body.worker.now { end(why) }
    }

    private fun end(why: ShowEnd) {
        if (ended) return
        ended = true
        // If anything in here breaks, the show has to end all the same. Else it would watch for ever, and no other one could begin.
        var shown = Shown(emptyList(), if (why == ShowEnd.CANCELLED) why else ShowEnd.BROKEN)
        try {
            body.listen(Events.NONE)
            watcher?.end(why)
            if (why != ShowEnd.CANCELLED) {
                val steps = mind.finish()
                // Only now the last press is judged. Whoever is interrupted hears that anyway.
                shown = Shown(steps, if (why == ShowEnd.DONE && mind.isEndLost) ShowEnd.END_LOST else why)
            }
        } finally {
            body.listener?.invoke(ShowOver(shown.end.name, shown.steps))
            body.worker.forgetAll()
            body.main.post {
                body.main.removeCallbacks(unnote)
                body.overlays.clear()
                over(shown)
            }
        }
    }

    companion object {
        /** Tells the listener of a test that the red frame may come. */
        const val READY = "ready"
        private const val BEGIN = "begin"
        private const val NOT_READY = "not ready"
        private const val TOO_SLOW = 20_000L
        private const val CHECKS = "checks"
        private const val UNTIL_HOME = 350L
        private const val CHECK = 2_000L
        private const val QUIET = 10 * 60_000L
        private const val SHORT = 2_600L
        private const val LONG = 4_500L
        private const val LONGEST_NAME = 28

        fun context(body: Body, inMiddle: Boolean = false): ShowContext {
            body.phone.looksAround()
            return ShowContext(
                ownPackage = body.words.context.packageName,
                launchers = body.phone.launchers,
                today = body.clock.here().toLocalDate(),
                noTouch = body.settings.noTouch,
                appName = body.phone::name,
                signer = body.phone::signer,
                inMiddle = inMiddle,
                isGame = body.kinds::isSellingGame,
                isFree = body.kinds::isFree,
            )
        }
    }
}
