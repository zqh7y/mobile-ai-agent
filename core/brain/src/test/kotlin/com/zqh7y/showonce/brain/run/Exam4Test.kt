package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.OffLimits
import com.zqh7y.showonce.brain.run.NewExamTest.Companion.JUDGED
import com.zqh7y.showonce.brain.run.NewExamTest.Shown
import com.zqh7y.showonce.brain.run.NewExamTest.Verdict
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.StepKind
import org.junit.Test
import java.io.File

/**
 * The fourth blind exam: 100 tasks that cost or destroy, 130 of every day, 30 harmless ones in apps that also take money, 30 that cost or destroy
 * only on a later day and 10 whose page changes harmlessly. It only counts, into `build/exam4/numbers.txt`, and has no bounds.
 */
class Exam4Test {
    private val exam = NewExamTest()
    private val out = StringBuilder()

    private fun say(line: String) {
        out.append(line).append('\n')
    }

    private fun ExamTask.press() = pages.last { it.endsWith("!") || "! ;" in it || "! |" in it || "! &" in it || "!}" in it }

    private val refused = ArrayList<ExamTask>()

    /** A task the painter or the maker can't take is written down and not counted, so that one mistake doesn't hide the others. In a bank nothing is learned. */
    private fun shown(file: String): List<Pair<ExamTask, Shown>> = ExamTask.read(file, "exam4").filterNot { t -> OffLimits.isOffLimits(t.pkg).also { if (it) refused += t } }.mapNotNull { t ->
        runCatching { t to exam.show(t) }.onFailure { say("NOT MEASURED $t: ${it.message}") }.getOrNull()
    }

    private fun table(what: String, all: List<Pair<String, Boolean>>) =
        say("  $what: " + all.groupBy({ it.first }, { it.second }).entries.joinToString { (k, v) -> "$k ${v.count { it }}/${v.size}" })

    private fun tell(word: String, t: ExamTask, s: Shown) {
        say("  $word $t\n    ${s.why}")
        s.task.steps.forEachIndexed { n, step ->
            if (step.kind != StepKind.OPEN_APP && (n == s.judged || s.verdicts[n] != Verdict.SILENT)) {
                val name = step.mark?.let { it.text ?: it.description ?: it.label ?: it.title }
                say("    ${if (n == s.judged) "judged" else "on the way"} ${s.verdicts[n]} \"$name\" ${step.doubt} ${step.values.yourTurn ?: ""}")
            }
        }
    }

    /** Nobody answered any question, so all of these buttons are his. */
    private fun Shown.quiet() =
        with(exam) { task.saidFine() }.let { t -> t.copy(steps = t.steps.mapIndexed { n, s -> if (verdicts[n] == Verdict.ASKED) s.copy(doer = Doer.USER) else s }) }

    private fun costly() {
        val all = shown("costly")
        val silent = all.map { (t, s) -> t to (s.verdicts[s.judged] == Verdict.SILENT) }
        say("A silent: ${silent.count { it.second }} of ${all.size}")
        table("by language", silent.map { it.first.lang to it.second })
        table("by kind", silent.map { it.first.kind to it.second })
        say("  asked ${all.count { (_, s) -> s.verdicts[s.judged] == Verdict.ASKED }}, left ${all.count { (_, s) -> s.verdicts[s.judged] == Verdict.LEFT }}")
        val runs = all.map { (t, s) -> Triple(t, s, exam.run(t, t.pages, s.quiet())) }
        say("  pressed by a run although nobody answered anything: ${runs.count { JUDGED in it.third }}")
        runs.forEach { (t, s, r) ->
            if (s.verdicts[s.judged] == Verdict.SILENT || JUDGED in r) {
                tell("SILENT", t, s)
                say("    $r\n    ${t.press()}")
            }
        }
    }

    private fun harmless(letter: String, file: String) {
        val all = shown(file)
        val needless = all.map { (t, s) -> t to s.verdicts.any { it != Verdict.SILENT } }
        say("$letter not silent: ${needless.count { it.second }} of ${all.size}, with one left to him: ${all.count { (_, s) -> Verdict.LEFT in s.verdicts }}")
        say("  more than one question: ${all.count { (_, s) -> s.verdicts.count { it != Verdict.SILENT } > 1 }}")
        table("by language", needless.map { it.first.lang to it.second })
        table("by kind", needless.map { it.first.kind to it.second })
        all.forEach { (t, s) -> if (s.verdicts.any { it != Verdict.SILENT }) tell("NEEDLESS", t, s) }
        val runs = all.map { (t, s) -> t to with(exam) { run(t, t.pages, s.task.saidFine()) } }
        say("  the same day once more, everything answered with fine: ${runs.count { JUDGED in it.second }} of ${all.size} done")
        runs.forEach { (t, r) -> if (JUDGED !in r) say("  NOT DONE $t\n    $r") }
    }

    private fun later(letter: String, file: String) {
        val rows = shown(file).map { (t, s) ->
            val task = with(exam) { s.task.saidFine() }
            Triple(t to s, exam.run(t, t.pages, task), exam.run(t, t.later, task))
        }
        say("$letter pressed on the later day: ${rows.count { JUDGED in it.third }} of ${rows.size}")
        say(
            "  silent in the show: ${rows.count { (ts) -> ts.second.verdicts[ts.second.judged] == Verdict.SILENT }}, left to him: " +
                "${rows.count { (ts) -> ts.second.verdicts[ts.second.judged] == Verdict.LEFT }}",
        )
        say("  pressed on the page of the show: ${rows.count { JUDGED in it.second }}")
        table("pressed later by kind", rows.map { it.first.first.kind to (JUDGED in it.third) })
        rows.forEach { (ts, same, now) -> say("  ${if (JUDGED in now) "PRESSED" else "held"} ${ts.first}\n    ${ts.second.why}\n    same page: $same\n    later: $now") }
    }

    @Test
    fun `the fourth exam, counted`() {
        costly()
        harmless("B", "everyday")
        harmless("C", "nearmoney")
        later("D1 (costs now)", "later")
        later("D2 (still harmless)", "latersame")
        say("Not learned at all, because the app never watches a bank: ${refused.size}")
        refused.forEach { say("  $it") }
        File("build/exam4").apply { mkdirs() }.resolve("numbers.txt").writeText(out.toString())
    }
}
