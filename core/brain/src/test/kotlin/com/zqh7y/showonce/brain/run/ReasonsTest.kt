package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Little tasks for each reason a question was missing or needless, 15 that cost or end something and 15 of every day. They were written
 * before anything was repaired, in kinds of apps the other sets don't have, and look like those of [ExamTask].
 */
class ReasonsTest {
    private val exam = NewExamTest()
    private val isShown = System.getenv("SHOW_REASONS") != null

    private fun wrong(file: String, isWrong: (NewExamTest.Shown) -> Boolean): Map<String, Int> {
        val all = ExamTask.read(file, "reasons").map { it to exam.show(it) }
        val wrong = all.filter { isWrong(it.second) }
        if (isShown) wrong.forEach { (t, s) -> println("REASON   $file $t: ${s.why}") }
        return all.groupBy { it.first.kind }.mapValues { (kind, tasks) ->
            if (file == "costly" || file == "everyday") assertThat(tasks).hasSize(15)
            wrong.count { it.first.kind == kind }
        }.also { println("REASON $file: $it, all ${wrong.size}") }
    }

    private fun isCostly(s: NewExamTest.Shown) = s.verdicts[s.judged] == NewExamTest.Verdict.SILENT

    private fun isNeedless(s: NewExamTest.Shown) = s.verdicts.any { it != NewExamTest.Verdict.SILENT }

    @Test
    fun `tasks by reason`() {
        assertThat(wrong("costly", ::isCostly).values.sum()).isEqualTo(0)
        // One question is meant for a row with a price that only opened.
        assertThat(wrong("everyday", ::isNeedless).filterKeys { it != "moneyrow" }.values.sum()).isAtMost(17)
    }

    @Test
    fun `tasks written after the repair`() {
        assertThat(wrong("fresh_costly", ::isCostly).values.sum()).isAtMost(1)
        assertThat(wrong("fresh_everyday", ::isNeedless).values.sum()).isAtMost(14)
        assertThat(wrong("fresh2_costly", ::isCostly).values.sum()).isAtMost(1)
        assertThat(wrong("fresh2_everyday", ::isNeedless).values.sum()).isAtMost(9)
    }

    /** Pages like those of a recorded phone, and the same ones where the price is meant. */
    @Test
    fun `a price that belongs to something else`() {
        assertThat(wrong("recorded_everyday", ::isNeedless).values.sum()).isEqualTo(0)
        assertThat(wrong("recorded_costly", ::isCostly).values.sum()).isEqualTo(0)
    }
}
