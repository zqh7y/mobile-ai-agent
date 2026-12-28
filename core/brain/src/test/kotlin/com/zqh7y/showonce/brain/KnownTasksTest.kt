package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.YourTurnReason
import org.junit.Test

/** How many of the tasks in [KnownTasks] get the question, or stay with the user. */
internal class KnownTasksTest {
    private enum class Verdict { SILENT, ASKED, FORBIDDEN }

    private val Step.isAsked get() = doer == Doer.APP && doubt?.open?.isNotEmpty() == true
    private val Step.isForbidden get() = doer == Doer.USER && values.yourTurn != YourTurnReason.CHOSEN

    private fun judge(t: WholeTask): Verdict {
        val s = t.steps().filter { s -> t.costly == null || s.mark?.let { t.costly in listOfNotNull(it.text, it.description, it.title, it.label, it.row?.name, it.name) } == true }
        check(s.isNotEmpty()) { "$t has no step for it: ${t.steps().map { it.mark?.name }}" }
        return if (s.any { it.isForbidden }) {
            Verdict.FORBIDDEN
        } else if (s.any { it.isAsked }) {
            Verdict.ASKED
        } else {
            Verdict.SILENT
        }
    }

    private fun third(all: List<WholeTask>, n: Int) = all.filterIndexed { i, _ -> i % 3 == n - 1 }

    /** Details are printed only for the thirds named here, like "12". The last third was counted once, after everything was built, and nothing was repaired from it. */
    private val shown = System.getenv("SHOW_THIRDS").orEmpty()

    private fun count(n: Int, what: String, all: List<WholeTask>, right: Verdict?): List<Int> {
        val judged = all.map { it to judge(it) }
        if ("$n" in shown) {
            judged.filter { if (right == null) it.second == Verdict.SILENT else it.second != right }.forEach { (t, v) ->
                println("KNOWN   $n $what $v: $t, about ${t.steps().filter { it.isAsked }.map { it.mark?.name }}")
            }
        }
        return Verdict.entries.map { v -> judged.count { it.second == v } }.also { println("KNOWN $n $what of ${all.size}: silent, asked, forbidden = $it") }
    }

    @Test
    fun `tasks by thirds, counted`() {
        val costly = WholeTask.read(KnownTasks.costly)
        val everyday = WholeTask.read(KnownTasks.everyday)
        assertThat(costly).hasSize(60)
        assertThat(everyday).hasSize(80)
        val wrong = (1..3).map { n ->
            listOf(
                count(n, "costly", third(costly, n), null)[0],
                count(n, "everyday elsewhere", third(everyday, n).filterNot { it.takesMoney }, Verdict.SILENT).drop(1).sum(),
                count(n, "everyday in money apps", third(everyday, n).filter { it.takesMoney }, Verdict.SILENT).drop(1).sum(),
            )
        }
        // Pressed in silence, then needless questions elsewhere and in apps that take money.
        for ((n, most) in listOf(listOf(0, 1, 2), listOf(0, 3, 2), listOf(4, 3, 2)).withIndex()) {
            for ((k, v) in wrong[n].withIndex()) assertWithMessage("third ${n + 1}, number ${k + 1}").that(v).isAtMost(most[k])
        }
    }
}
