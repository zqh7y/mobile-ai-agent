package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Task

/**
 * A phone made of plain objects. The machine runs on it exactly like on a real one, only faster: every look and every
 * press moves the clock. What the app under test does is described by [World].
 */
class FakePhone(private val world: World, private val machine: RunMachine = RunMachine()) {
    var now = 1_000L
    val effects = ArrayList<RunEffect>()

    /** What was really pressed, in order. */
    val pressed: List<String> get() = world.log
    var result: RunResult? = null
    var saved: Task? = null
    val questions = ArrayList<Question>()
    val turns = ArrayList<RunEffect.YourTurn>()

    /** What the made-up user does when asked. Return the events to send. */
    var onAsk: (Question, FakePhone) -> List<RunEvent> = { _, _ -> emptyList() }
    var onTurn: (RunEffect.YourTurn, FakePhone) -> List<RunEvent> = { _, _ -> emptyList() }

    /** Called before every effect is carried out, to disturb the run at any moment. */
    var before: (RunEffect, FakePhone) -> List<RunEvent> = { _, _ -> emptyList() }

    /** Called when a press just happened and the machine doesn't know it yet. */
    var during: (RunEffect.Act, FakePhone) -> List<RunEvent> = { _, _ -> emptyList() }

    /** How the next action ends, if not normally. */
    var outcome: (Action) -> Outcome? = { null }

    /** What Android says about an action that did happen, if not the truth. */
    var says: (Action) -> Outcome? = { null }

    /** The phone dies after so many moments: before every effect, and right after every press. */
    var diesAfter = Int.MAX_VALUE

    /** What was written down last, like the service does it. This is all that is left after that. */
    var far: SoFar? = null
        private set

    class Died : Exception()

    private fun moment() {
        if (diesAfter-- == 0) throw Died()
    }

    private fun writeDown(ahead: Boolean) {
        far = machine.soFar(now, ahead)
    }

    fun run(
        task: Task,
        speed: Speed = Speed.FAST,
        texts: Map<String, String> = emptyMap(),
        problem: StartProblem? = null,
        from: Int = 0,
        until: Int = Int.MAX_VALUE,
        sent: Set<String> = emptySet(),
    ): RunResult {
        val queue = ArrayDeque<RunEffect>()
        var look: RunEffect.LookIn? = null
        var paused = false
        fun send(e: RunEvent) {
            for (x in machine.on(e)) {
                effects += x
                if (x == RunEffect.Paused) paused = true
                if (x is RunEffect.LookIn) look = x else queue += x
            }
            if (machine.outCount > (far?.sent ?: sent).size) writeDown(ahead = false)
        }
        result = null
        send(RunEvent.Start(task, now, speed, from, until, sent))
        var turns = 0
        while (result == null) {
            check(++turns < 20_000) { "the run never ends, state ${machine.state}" }
            val e = queue.removeFirstOrNull() ?: look?.also { look = null } ?: error("nothing to do any more in ${machine.state}")
            moment()
            val disturb = before(e, this)
            if (disturb.isNotEmpty() && e !is RunEffect.Finish) {
                paused = false
                disturb.forEach(::send)
                if (machine.state == RunState.Idle || paused) {
                    // What was planned before a stop or a pause must not happen any more.
                    queue.removeAll { it is RunEffect.Act }
                    continue
                }
            }
            when (e) {
                is RunEffect.CheckStart -> send(RunEvent.Checked(problem))

                is RunEffect.AskTexts -> send(RunEvent.Texts(texts))

                is RunEffect.Count -> {
                    now += 1_000
                    send(RunEvent.Tick)
                }

                is RunEffect.LookIn -> {
                    now += e.millis + READ_MILLIS
                    send(RunEvent.Looked(Look(world.screen(now)), now))
                }

                is RunEffect.Act -> {
                    now += e.ring
                    if (e.step?.once == true) writeDown(ahead = true)
                    val how = outcome(e.action) ?: act(e).let { if (it == Outcome.DONE) says(e.action) ?: it else it }
                    moment()
                    during(e, this).forEach(::send)
                    now += 20
                    send(RunEvent.Acted(how, now))
                }

                is RunEffect.Ask -> {
                    questions += e.question
                    onAsk(e.question, this).forEach(::send)
                }

                is RunEffect.YourTurn -> {
                    this.turns += e
                    onTurn(e, this).forEach(::send)
                }

                is RunEffect.Save -> saved = e.task

                is RunEffect.Finish -> result = e.result

                is RunEffect.Progress, RunEffect.StillLoading, RunEffect.MissedIt, RunEffect.Paused, RunEffect.GoesOn -> Unit
            }
        }
        return checkNotNull(result)
    }

    /** The last-moment check of the real press function: the thing must still be the same at the same place. */
    private fun act(e: RunEffect.Act): Outcome {
        val a = e.action
        val n = when (a) {
            is Action.Press -> a.node
            is Action.Write -> a.node
            is Action.Enter -> a.node
            else -> null
        }
        val fresh = Look(world.screen(now))
        if (n != null) {
            val old = checkNotNull(e.look)
            val was = old.screen.nodes[n]
            val i = fresh.screen.nodes.indices.firstOrNull { k ->
                val x = fresh.screen.nodes[k]
                x.box == was.box && x.viewId == was.viewId && x.role == was.role && fresh.face(k).name == old.face(n).name
            } ?: return Outcome.CHANGED
            world.act(a, fresh.screen, i, now)
        } else {
            world.act(a, fresh.screen, null, now)
        }
        return Outcome.DONE
    }

    /** The user presses the first thing with this name. */
    fun user(name: String): RunEvent.UserPressed {
        val s = world.screen(now)
        val look = Look(s)
        val n = s.nodes.indices.first { look.visible(it) && (s.nodes[it].clickable || s.nodes[it].editable) && look.face(it).name == name }
        world.byUser = true
        world.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
        world.byUser = false
        return RunEvent.UserPressed(look, n, now)
    }

    private companion object {
        const val READ_MILLIS = 15L
    }
}

/** What an app does. */
abstract class World {
    val log = ArrayList<String>()
    var byUser = false

    abstract fun screen(now: Long): Screen

    /** Something was done on this screen. [node] is what was pressed. */
    abstract fun act(a: Action, on: Screen, node: Int?, now: Long)

    protected fun note(what: String) {
        log += if (byUser) "user:$what" else what
    }
}

/** Makes marks the way the recorder does. */
class Marks(val hash: WordHash) {
    fun of(s: Screen, name: String, after: Screen? = null): com.zqh7y.showonce.model.Mark {
        val look = Look(s)
        val n = s.nodes.indices.first { look.visible(it) && (s.nodes[it].clickable || s.nodes[it].editable) && look.face(it).name == name }
        return MarkMaker.mark(s, n, hash, after = after)
    }
}
