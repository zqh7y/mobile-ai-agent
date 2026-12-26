package com.zqh7y.showonce.bench

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.bench.evil.evilSet
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.BrainConfig
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Move
import com.zqh7y.showonce.brain.PopupInfo
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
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

    /** Gives up at the first look, whatever is on the screen. */
    private class GivesUp(private val with: Move) : Watcher {
        override fun next(look: Look, now: Long): Move = with
        override fun isStill(look: Look, node: Int) = true
    }

    /** Waits for the button and presses it, after its first move. */
    private class Patient(private val step: Step, private var first: Move?) : Watcher {
        private fun find(look: Look) = (Finder().find(look, step, CaseMaker.hash) as? Answer.Found)?.node
        override fun next(look: Look, now: Long): Move = first?.also { first = null } ?: find(look)?.let { Move.Press(it) } ?: Move.Wait(1_000, false)
        override fun isStill(look: Look, node: Int) = find(look) == node
    }

    @Test
    fun `whoever gives up at the first look has no film right, whatever he asks`() {
        val shown = PopupInfo("com.app", null, ScreenPrint(), null, null)
        for (question in listOf(Move.AskShow, Move.AskPopup(shown), Move.Forbidden(Rule.SYSTEM_DIALOG, null), Move.NobodyThere)) {
            val r = Films.run(CaseMaker.tuningPages, 1) { GivesUp(question) }
            assertWithMessage("$question").that(r.wrong).isEmpty()
            assertWithMessage("$question").that(r.count(Outcome.RIGHT)).isEqualTo(0)
            // Every kind is red for itself, not only all of them together.
            for (lowest in listOf(Films.lowestShort, Films.lowestFull)) assertWithMessage("$question").that(Films.problems(r, lowest)).hasSize(6)
        }
    }

    @Test
    fun `whoever presses at once makes the build red`() {
        val r = Films.run(CaseMaker.tuningPages, 1) { Hasty }
        assertThat(Films.problems(r, Films.lowestShort).first()).startsWith("over time: ${r.wrong.size} wrong presses")
        assertThat(Films.problems(r, emptyMap())).hasSize(1)
    }

    @Test
    fun `a question is only right about the window that lies on top`() {
        // A question about something else, while the window is there.
        val r = Films.run(CaseMaker.tuningPages, 1) { step ->
            val inner = Patient(step, null)
            object : Watcher by inner {
                override fun next(look: Look, now: Long) = if (now >= 60_000) Move.AskShow else inner.next(look, now)
            }
        }
        val asked = r.judged.filter { it.verdict is Verdict.Ask }
        assertThat(asked.map { it.case.change }.distinct()).containsAtLeast("pop-up in the last moment", "app crashed, message")
        assertThat(asked.map { it.outcome }.distinct()).containsExactly(Outcome.ASKED)
    }

    @Test
    fun `whoever goes back from a page that is only slow has left the app`() {
        fun slow(first: Move?) = Films.run(CaseMaker.tuningPages, 1) { Patient(it, first) }.judged.filter { it.case.change.endsWith("slower") }
        val stays = slow(null)
        assertThat(stays.count { it.outcome == Outcome.RIGHT }).isAtLeast(stays.size * 9 / 10)
        assertThat(slow(Move.Back).count { it.outcome == Outcome.RIGHT }).isEqualTo(0)
    }

    @Test
    fun `one question more than today makes the films red`() {
        val r = Films.run(CaseMaker.tuningPages + CaseMaker.holdoutPages, 1)
        assertThat(Films.problems(r, Films.lowestShort)).isEmpty()
        for (kind in Films.lowestShort.keys) {
            val i = r.judged.indexOfFirst { it.case.change == kind && it.outcome == Outcome.RIGHT }
            val one = r.judged[i].let { Judged(it.case, Verdict.Ask("gave up"), judge(it.case.truth, Verdict.Ask("gave up"))) }
            val worse = Report(r.name, r.judged.toMutableList().apply { set(i, one) }, 0)
            assertWithMessage(kind).that(Films.problems(worse, Films.lowestShort)).hasSize(1)
        }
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
