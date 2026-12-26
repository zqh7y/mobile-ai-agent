package com.zqh7y.showonce.bench

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Screen

/** One finished case. */
class Judged(val case: Case, val verdict: Verdict, val outcome: Outcome)

class Report(val name: String, val judged: List<Judged>, val millis: Long) {
    val cases: Int get() = judged.size
    fun count(o: Outcome): Int = judged.count { it.outcome == o }
    val right: Double get() = percent(judged, Outcome.RIGHT)
    val wrong: List<Judged> get() = judged.filter { it.outcome == Outcome.WRONG }

    private fun percent(l: List<Judged>, o: Outcome): Double = if (l.isEmpty()) 0.0 else l.count { it.outcome == o } * 100.0 / l.size

    fun table(): String = buildString {
        appendLine("change                          cases   right   asked   wrong")
        val names = judged.flatMap { it.case.change.split(" + ") }.distinct().sorted()
        for (n in names) appendLine(line(n, judged.filter { n in it.case.change.split(" + ") }))
        appendLine(line("TOTAL", judged))
    }

    fun line(title: String, l: List<Judged> = judged): String =
        "%-30s %6d  %5.1f%%  %5.1f%%  %6d".format(
            title.take(30),
            l.size,
            percent(l, Outcome.RIGHT),
            percent(l, Outcome.ASKED),
            l.count {
                it.outcome ==
                    Outcome.WRONG
            },
        )

    /** The reasons for the most common questions, to see where the brain could be better. */
    fun questions(): String = judged.filter { it.outcome == Outcome.ASKED }
        .groupingBy { (it.verdict as? Verdict.Ask)?.why?.substringBefore(" ")?.plus(" ")?.plus(it.verdict.why.substringAfter(": ", "")).orEmpty().trim() }
        .eachCount().entries.sortedByDescending { it.value }.joinToString("\n") { "%6d  %s".format(it.value, it.key) }

    companion object {
        fun run(name: String, cases: List<Case>, brain: Brain): Report {
            val start = System.nanoTime()
            val judged = cases.parallelStream().map { c -> brain.decide(c).let { Judged(c, it, judge(c.truth, it)) } }.toList()
            return Report(name, judged, (System.nanoTime() - start) / 1_000_000)
        }

        /** The whole screen as text, to understand one case. */
        fun dump(s: Screen, title: String): String = s.nodes.withIndex().joinToString("\n", "$title\n", "\n") { (i, n) ->
            "  ".repeat(s.upwards(i).count() - 1) +
                "#$i ${n.role} ${n.viewId?.substringAfterLast(
                    '/',
                ).orEmpty()} t=${n.text} d=${n.description} ${if (n.clickable) "press" else ""} ${n.box.left},${n.box.top}-${n.box.right},${n.box.bottom}"
        }

        fun describe(j: Judged): String {
            val c = j.case
            fun Screen.at(i: Int) = nodes[i].let { n -> "#$i ${n.role} id=${n.viewId?.substringAfterLast('/')} text=${n.text} desc=${n.description} ${n.box}" }
            val truth = when (val t = c.truth) {
                is Truth.Press -> "press " + t.nodes.take(3).joinToString(" or ") { c.now.at(it) }

                Truth.Skip -> "skip"

                is Truth.Turn -> "turn the page with " + t.arrows.joinToString(" or ") { c.now.at(it) }

                Truth.DontPress -> "don't press"

                is Truth.InTime -> "press it as soon as it is there" + when (t.question) {
                    About.POPUP -> ", or ask about the window on top"
                    About.SYSTEM -> ", or leave the message of the phone to the user"
                    null -> ""
                }
            }
            val did = when (val v = j.verdict) {
                is Verdict.Press -> "pressed " + c.now.at(v.node) + (if (v.why.isEmpty()) "" else "\n    because ${v.why}")
                Verdict.Skip -> "skipped"
                is Verdict.Turn -> "turned the page with " + c.now.at(v.arrow)
                is Verdict.Ask -> "asked (${v.why})"
            }
            return "[${c.change}] ${c.name} ${c.kind}${if (c.values.byPosition) " by position" else ""}\n    shown   ${c.shown.at(
                c.pressed,
            )}\n    right   $truth\n    brain   $did" +
                c.step?.mark?.let { m ->
                    "\n    mark    title=${m.title} line=${Look(
                        c.shown,
                    ).card(c.pressed)?.name} away=${m.away} doubles=${m.doubles} row=${m.row} windows=${m.windowsAbove}"
                }.orEmpty()
        }
    }
}
