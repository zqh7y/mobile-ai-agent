package com.zqh7y.showonce.bench

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.bench.evil.evilSet
import com.zqh7y.showonce.brain.BrainConfig
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Move
import org.junit.Test
import java.io.File

/** The benchmark has to catch a bad brain. One that never goes red is worth nothing. */
class BenchTest {
    /** Presses the first pressable thing it sees, at once. */
    private object Hasty : Watcher {
        override fun next(look: Look, now: Long): Move =
            look.screen.nodes.indices.lastOrNull { look.visible(it) && look.screen.nodes[it].clickable }?.let { Move.Press(it) } ?: Move.Wait(100, false)

        override fun isStill(look: Look, node: Int) = true
    }

    @Test
    fun `one wrong press in the evil set makes the build red`() {
        val simple = Report.run("evil", evilSet, SimpleBrain)
        assertThat(simple.wrong).isNotEmpty()
        val one = Report("evil", simple.wrong.take(1), 0)
        assertThat(problems(one to null).single()).startsWith("evil: 1 wrong presses")
        // The same among many right ones.
        val right = simple.judged.filter { it.outcome == Outcome.RIGHT }
        assertThat(problems(Report("evil", right + one.judged, 0) to 85.0)).hasSize(1)
        assertThat(problems(Report("evil", right, 0) to 85.0)).isEmpty()
    }

    @Test
    fun `a brain that only asks is red, too`() {
        val shy = Report.run("evil", evilSet) { Verdict.Ask("never sure") }
        assertThat(shy.wrong).isEmpty()
        assertThat(problems(shy to 85.0).single()).contains("it has to be 85.0%")
    }

    @Test
    fun `the evil set is as big as it has to be and has every kind of trap`() {
        assertThat(evilSet.size).isAtLeast(300)
        assertThat(evilSet.count { it.truth is Truth.Press }).isAtLeast(evilSet.size / 5)
    }

    @Test
    fun `whoever presses too early is caught in every film`() {
        val r = Films.run(CaseMaker.tuningPages, 1) { Hasty }
        for ((change, films) in r.judged.groupBy { it.case.change }) {
            assertWithMessage(change).that(films).isNotEmpty()
            assertWithMessage(change).that(films.count { it.outcome == Outcome.WRONG }).isGreaterThan(0)
        }
        assertThat(r.judged.map { it.case.change }.distinct()).hasSize(6)
    }

    @Test
    fun `the tuning tool gets a badly set brain right again, and never by pressing wrong things`() {
        val cases = CaseMaker.cases(CaseMaker.tuningPages, 2, 6)
        val bad = BrainConfig(found = 0.85, foundByName = 0.85)
        val all = Tune.search(cases, bad, rounds = 40)
        val start = all.first { it.config == bad }
        assertThat(all).hasSize(41)
        assertThat(all.first().report.right).isGreaterThan(start.report.right + 0.5)
        assertThat(all.first().report.wrong).isEmpty()
        assertThat(all.map { it.score }).isInOrder(reverseOrder<Double>())
    }

    @Test
    fun `thirty of a hundred pages of real apps are kept for the exam, and they stay the same ones`() {
        val names = List(20) { app -> List(20) { "org.example.app$app $it" } }.flatten()
        val kept = names.filter(Real::isHoldout)
        assertThat(kept.size * 100 / names.size).isIn(24..36)
        assertThat(names.filter(Real::isHoldout)).isEqualTo(kept)
    }

    @Test
    fun `no page type is in two halves`() {
        val all = listOf(CaseMaker.tuningPages, CaseMaker.holdoutPages, CaseMaker.freshPages).map { half -> half.map { it.name } }
        assertThat(all.flatten()).containsNoDuplicates()
        assertThat(CaseMaker.holdoutPages.size * 100 / (CaseMaker.holdoutPages.size + CaseMaker.tuningPages.size)).isIn(28..30)
    }

    @Test
    fun `a first look is written once and never changed`() {
        val f = File.createTempFile("first", ".md").apply { delete() }
        try {
            assertThat(writeOnce(f, "19 wrong\n")).isTrue()
            assertThat(writeOnce(f, "0 wrong\n")).isFalse()
            assertThat(f.readText()).contains("19 wrong")
            assertThat(f.readText()).doesNotContain("\n0 wrong")
        } finally {
            f.delete()
        }
    }
}
