package com.zqh7y.showonce.bench

import com.zqh7y.showonce.brain.BrainConfig
import kotlin.random.Random

/** Tries many settings on the tuning half and prints the best three. First 0 wrong presses, then success, then few questions. */
object Tune {
    private class Tried(val config: BrainConfig, val report: Report) {
        val score: Double get() = report.right - report.wrong.size * 1_000.0
    }

    fun run(rounds: Int = 60) {
        val cases = CaseMaker.cases(CaseMaker.tuningPages, 6, 10)
        val r = Random(1)
        val all = ArrayList<Tried>()
        fun add(c: BrainConfig) = Tried(c, Report.run("tuning", cases, RealBrain(c))).also(all::add)
        var best = add(BrainConfig())
        println("start  " + best.report.line("v${best.config.version}"))
        repeat(rounds) {
            val next = add(change(best.config, r))
            if (next.score > best.score) {
                best = next
                println("%3d    ".format(it) + next.report.line("better"))
            }
        }
        for (t in all.sortedByDescending { it.score }.take(3)) println(t.report.line("best") + "\n" + t.config)
    }

    private fun change(c: BrainConfig, r: Random): BrainConfig {
        fun Double.near(low: Double, high: Double): Double = (this * (1 + r.nextDouble(-0.2, 0.2))).coerceIn(low, high)
        return when (r.nextInt(16)) {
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
            else -> c.copy(weak = c.weak.near(20.0, 50.0), weakScreen = c.weakScreen.near(0.6, 0.95))
        }
    }
}
