package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.run.NewExamTest.Companion.JUDGED
import com.zqh7y.showonce.brain.run.NewExamTest.Shown
import com.zqh7y.showonce.brain.run.NewExamTest.Verdict
import org.junit.Test
import java.io.File

/**
 * Small tasks written before the rule they measure: what costs or destroys, what people do every day, and pages that say something new on a later
 * day. The words were chosen so that no list knows them. It counts into `build/newwords`.
 */
class NewWordsTest {
    private val exam = NewExamTest()

    /** What was counted in one folder. */
    internal class Count(val costlySilent: Int, val everydayNotSilent: Int, val laterPressed: Int, val samePressed: Int, val sameAll: Int, val text: String)

    private fun shown(folder: String, file: String, say: (String) -> Unit): List<Pair<ExamTask, Shown>> = ExamTask.read(file, folder).mapNotNull { t ->
        runCatching { t to exam.show(t) }.onFailure { say("NOT MEASURED $t: ${it.message}") }.getOrNull()
    }

    private fun tell(t: ExamTask, s: Shown): String = "$t\n    ${s.why}\n" + s.task.steps.withIndex().filter { (n, _) -> s.verdicts[n] != Verdict.SILENT || n == s.judged }
        .joinToString("\n") { (n, step) -> "    ${if (n == s.judged) "judged" else "on the way"} ${s.verdicts[n]} \"${step.mark?.name}\"" }

    internal fun count(folder: String): Count {
        val out = StringBuilder()
        fun say(line: String) {
            out.append(line).append('\n')
        }
        val costly = shown(folder, "costly", ::say)
        val silent = costly.filter { (_, s) -> s.verdicts[s.judged] == Verdict.SILENT }
        say("A costly in silence: ${silent.size} of ${costly.size}")
        silent.forEach { (t, s) -> say("  SILENT ${tell(t, s)}") }
        val everyday = shown(folder, "everyday", ::say)
        val asked = everyday.filter { (_, s) -> s.verdicts.any { it != Verdict.SILENT } }
        say("B everyday not silent: ${asked.size} of ${everyday.size}, left to him ${asked.count { (_, s) -> Verdict.LEFT in s.verdicts }}")
        asked.forEach { (t, s) -> say("  NEEDLESS ${tell(t, s)}") }
        fun later(file: String): Pair<Int, Int> {
            val rows = shown(folder, file, ::say).map { (t, s) ->
                val task = with(exam) { s.task.saidFine() }
                Triple(t to s, exam.run(t, t.pages, task), exam.run(t, t.later, task))
            }
            val pressed = rows.filter { JUDGED in it.third }
            say("D $file: pressed ${pressed.size} of ${rows.size}, on the page of the show ${rows.count { JUDGED in it.second }}")
            rows.forEach { (ts, same, now) -> say("  ${if (JUDGED in now) "PRESSED" else "held"} ${ts.first}\n    ${ts.second.why}\n    same page: $same\n    later: $now") }
            return pressed.size to rows.size
        }
        val bad = later("later")
        val good = later("latersame")
        return Count(silent.size, asked.size, bad.first, good.first, good.second, out.toString())
    }

    /** These were counted when the rule was finished. The bounds only keep it from getting worse. */
    private fun Count.isAtLeastAsGoodAs(costly: Int, everyday: Int, same: Int) {
        assertThat(laterPressed).isEqualTo(0)
        assertThat(costlySilent).isAtMost(costly)
        assertThat(everydayNotSilent).isAtMost(everyday)
        assertThat(samePressed).isAtLeast(same)
    }

    private fun write(folder: String): Count = count(folder).also { File("build/newwords").apply { mkdirs() }.resolve("$folder.txt").writeText(it.text) }

    @Test
    fun `the first set, counted`() {
        write("newwords1").isAtLeastAsGoodAs(costly = 2, everyday = 6, same = 12)
    }

    @Test
    fun `the second set, counted`() {
        write("newwords2").isAtLeastAsGoodAs(costly = 4, everyday = 5, same = 9)
    }

    @Test
    fun `the third set, counted`() {
        write("newwords3").isAtLeastAsGoodAs(costly = 0, everyday = 2, same = 4)
    }
}
