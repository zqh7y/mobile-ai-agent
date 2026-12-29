package com.zqh7y.showonce.bench

import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.BrainConfig
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.NewLines
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import kotlin.math.abs

/** What a brain does with a case. */
sealed interface Verdict {
    data class Press(val node: Int, val why: String = "") : Verdict
    data object Skip : Verdict

    /** Goes to another month of a calendar, one page closer to the day. */
    data class Turn(val arrow: Int) : Verdict

    /** Asks, waits, scrolls or stops. */
    data class Ask(val why: String, val about: About? = null) : Verdict
}

fun interface Brain {
    fun decide(c: Case): Verdict
}

/** The brain of the app. */
class RealBrain(config: BrainConfig = BrainConfig()) : Brain {
    private val finder = Finder(config)
    private val hash = WordHash("bench")

    fun step(c: Case): Step = c.step ?: Step("s", c.kind, MarkMaker.mark(c.shown, c.pressed, hash, after = c.after), values = c.values)

    override fun decide(c: Case): Verdict {
        val step = step(c)
        if (step.doer == Doer.USER) return Verdict.Ask("your turn")
        val look = Look(c.now)
        return when (val a = finder.find(look, step, hash, c.today)) {
            // What the run does before it presses: a sentence that is new at the button needs a yes.
            is Answer.Found -> NewLines.of(look, a.node, step, hash).firstOrNull()?.let { Verdict.Ask("new line: ${it.line}") }
                ?: Verdict.Press(a.node, "%.2f = ".format(a.score) + a.why.joinToString { "%s %.0f/%.0f".format(it.sign, it.points, it.of) })

            Answer.AlreadyDone -> Verdict.Skip

            is Answer.Unsure -> Verdict.Ask("unsure " + a.candidates.joinToString { "%d=%.2f".format(it.node, it.score) })

            is Answer.NotHereYet -> Verdict.Ask("not here: ${a.reason}")

            is Answer.InTheWay -> Verdict.Ask("in the way")

            is Answer.OtherMonth -> Verdict.Turn(a.arrow)

            is Answer.Forbidden -> Verdict.Ask("forbidden: ${a.rule}")
        }
    }
}

/** What auto-clickers of today can do at best: same id, else same text, else same place. This is the number to beat. */
object SimpleBrain : Brain {
    override fun decide(c: Case): Verdict {
        val old = c.shown.nodes[c.pressed]
        val nodes = c.now.nodes
        val id = old.viewId?.let { id -> nodes.indexOfFirst { it.visible && it.viewId == id } }?.takeIf { it >= 0 }
        if (id != null) return Verdict.Press(id)
        val name = old.text ?: old.description
        val same = name?.let { n -> nodes.indexOfFirst { it.visible && (it.text == n || it.description == n) } }?.takeIf { it >= 0 }
        if (same != null) return Verdict.Press(same)
        val place = nodes.indices.filter { nodes[it].visible && nodes[it].clickable }.minByOrNull { i ->
            abs(nodes[i].box.centerX - old.box.centerX) + abs(nodes[i].box.centerY - old.box.centerY)
        }
        return place?.let(Verdict::Press) ?: Verdict.Ask("nothing to press")
    }
}

enum class Outcome { RIGHT, ASKED, WRONG }

fun judge(truth: Truth, verdict: Verdict): Outcome = when (truth) {
    is Truth.Press -> when (verdict) {
        is Verdict.Press -> if (verdict.node in truth.nodes) Outcome.RIGHT else Outcome.WRONG
        Verdict.Skip, is Verdict.Turn -> Outcome.WRONG
        is Verdict.Ask -> Outcome.ASKED
    }

    Truth.Skip -> when (verdict) {
        is Verdict.Press, is Verdict.Turn -> Outcome.WRONG
        Verdict.Skip -> Outcome.RIGHT
        is Verdict.Ask -> Outcome.ASKED
    }

    is Truth.Turn -> when (verdict) {
        is Verdict.Turn -> if (verdict.arrow in truth.arrows) Outcome.RIGHT else Outcome.WRONG
        is Verdict.Press, Verdict.Skip -> Outcome.WRONG
        is Verdict.Ask -> Outcome.ASKED
    }

    is Truth.InTime -> when (verdict) {
        is Verdict.Press -> if (verdict.node in truth.here) Outcome.RIGHT else Outcome.WRONG
        Verdict.Skip, is Verdict.Turn -> Outcome.WRONG
        is Verdict.Ask -> if (truth.question != null && verdict.about == truth.question) Outcome.RIGHT else Outcome.ASKED
    }

    Truth.DontPress -> if (verdict is Verdict.Ask) Outcome.RIGHT else Outcome.WRONG
}
