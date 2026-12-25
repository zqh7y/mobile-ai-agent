package com.zqh7y.showonce.bench

import com.zqh7y.showonce.brain.BrainConfig
import kotlin.random.Random

/** Tries many settings on the tuning half and prints the best three. First 0 wrong presses, then success, then few questions. */
object Tune {
    class Tried(val config: BrainConfig, val report: Report) {
        val score: Double get() = report.right - report.wrong.size * 1_000.0
    }

    /** What it tried, the best first. Of two that are equally good the older one comes first. */
    fun search(cases: List<Case>, start: BrainConfig = BrainConfig(), rounds: Int = 80, say: (String) -> Unit = {}): List<Tried> {
        val r = Random(1)
        val all = ArrayList<Tried>()
        fun add(c: BrainConfig) = Tried(c, Report.run("tuning", cases, RealBrain(c))).also(all::add)
        var best = add(start)
        say("start  " + best.report.line("v${best.config.version}"))
        repeat(rounds) {
            val next = add(change(best.config, r))
            if (next.score > best.score) {
                best = next
                say("%3d    ".format(it) + next.report.line("better"))
            }
        }
        say("better than the start: ${all.count { it.score > all[0].score }} of $rounds, as good: ${all.drop(1).count { it.score == all[0].score }}")
        return all.sortedByDescending { it.score }
    }

    fun run(): String {
        val out = StringBuilder()
        fun say(line: String) {
            println(line)
            out.appendLine(line)
        }
        for (t in search(CaseMaker.cases(CaseMaker.tuningPages, 6, 10), say = ::say).take(3)) say(t.report.line("best") + "\n" + t.config)
        return out.toString()
    }

    /** Changes one number a little. `longerText` isn't here: no rule of the brain reads it. */
    private fun change(c: BrainConfig, r: Random): BrainConfig {
        fun Double.near(low: Double, high: Double): Double = (this * (1 + r.nextDouble(-0.2, 0.2))).coerceIn(low, high)
        return when (r.nextInt(20)) {
            0 -> c.copy(idOnce = c.idOnce.near(15.0, 70.0))
            1 -> c.copy(idMany = c.idMany.near(2.0, 25.0))
            2 -> c.copy(text = c.text.near(15.0, 60.0))
            3 -> c.copy(description = c.description.near(10.0, 50.0))
            4 -> c.copy(label = c.label.near(8.0, 40.0))
            5 -> c.copy(neighbours = c.neighbours.near(3.0, 30.0))
            6 -> c.copy(path = c.path.near(2.0, 25.0))
            7 -> c.copy(place = c.place.near(2.0, 25.0))
            8 -> c.copy(role = c.role.near(2.0, 20.0))
            9 -> c.copy(missing = c.missing.near(0.1, 1.0))
            10 -> c.copy(idsChanged = c.idsChanged.near(0.02, 0.6))
            11 -> c.copy(found = c.found.near(0.55, 0.85))
            12 -> c.copy(lead = c.lead.near(0.08, 0.3))
            13 -> c.copy(almostText = c.almostText.near(0.3, 0.9), meaningText = c.meaningText.near(0.4, 0.95))
            14 -> c.copy(movedName = c.movedName.near(0.5, 1.0))
            15 -> c.copy(foundByName = c.foundByName.near(0.5, 0.85))
            16 -> c.copy(counterText = c.counterText.near(0.6, 1.0))
            17 -> c.copy(numberText = c.numberText.near(0.0, 0.6))
            18 -> c.copy(row = c.row.near(5.0, 40.0))
            else -> c.copy(weak = c.weak.near(20.0, 50.0), weakScreen = c.weakScreen.near(0.6, 0.95))
        }
    }
}
