package com.zqh7y.showonce.own

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.ShowOver
import com.zqh7y.showonce.service.Told
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** One file from a phone has to be enough to see what went wrong there. */
class RecorderTest {
    private var now = 5_000L
    private val work = Executors.newSingleThreadExecutor()
    private val kept = LinkedHashMap<String, List<String>>()
    private val recorder = Recorder({ name, lines -> kept[name] = lines.toList() }, { listOf("phone X", "apps $it") }, { now }, work)

    private fun page(text: String, password: Boolean = false): Screen {
        val box = Box(0, 0, 100, 100)
        val nodes = listOf(Node(box = box, text = text), Node(box = box, text = "Save", clickable = true), Node(box = box, editable = true, password = password))
        return Screen("com.shop", width = 1_080, height = 2_400, nodes = nodes)
    }

    private fun hears(vararg what: Any, after: Long = 300) = what.forEach {
        now += after
        recorder.hears(it)
    }

    private fun written(): Map<String, List<String>> {
        work.shutdown()
        assertThat(work.awaitTermination(60, TimeUnit.SECONDS)).isTrue()
        return kept
    }

    private fun looked(s: Screen) = RunEvent.Looked(Look(s), now)
    private fun press() = RunEffect.Act(Action.Press(1, hold = false, byFinger = false), look = null, step = null)

    @Test
    fun `a run says which press changed nothing, and how long another one took`() {
        hears(RunEvent.Start(Task("t", "Order", emptyList(), salt = "s"), now))
        hears(looked(page("One")), press(), RunEvent.Acted(Outcome.DONE, now), looked(page("One")), looked(page("Two")))
        hears(press(), RunEvent.Acted(Outcome.DONE, now), looked(page("Two")), Told("reads com.shop, answers too slowly: 20 things in 1600 ms"))
        hears(press(), RunEvent.Acted(Outcome.CHANGED, now, "moved"), RunEffect.Finish(RunResult.Stopped(StopReason.USER, 1, 1, emptyList(), 0, emptySet())))
        val (name, lines) = written().entries.single()
        assertThat(name).contains("stuck Order")
        assertThat(lines.take(2)).containsExactly("phone X", "apps [com.shop]").inOrder()
        assertThat(lines.count { "the page did not change after the press" in it }).isEqualTo(1)
        assertThat(lines.any { "the page changed 900 ms after that" in it }).isTrue()
        val read = Readable.of(lines.asSequence())
        assertThat(read.first()).contains("Stopped USER")
        assertThat(read.subList(1, 3)).containsExactly("1 × the page did not change after the press", "1 × reads com.shop, answers too slowly: … things in … ms")
        assertThat(read.any { "com.shop: Two" in it }).isTrue()
    }

    @Test
    fun `a show is kept as soon as it is over, and a page with a password is not in it`() {
        hears(Sign.Seen(1, page("One"), false), Sign.Down(2), Told("missed: the app never said what was pressed"), Sign.Down(3), Sign.Down(4))
        hears(Sign.Seen(1, page("Secret", password = true), false), ShowOver("DONE", emptyList()))
        val (name, lines) = written().entries.single()
        assertThat(name).contains("show done")
        assertThat(lines.none { "Secret" in it }).isTrue()
        assertThat(Readable.of(lines.asSequence())[1]).isEqualTo("1 × missed: the app never said what was pressed")
    }

    @Test
    fun `the oldest of too many pages go, and what was done stays`() {
        hears(Told("first"))
        val long = "x".repeat(1_000_000)
        repeat(30) {
            hears(Sign.Seen(1, page("$it $long"), false), Sign.Down(now))
            Thread.sleep(20)
        }
        hears(ShowOver("DONE", emptyList()))
        val lines = written().values.single()
        assertThat(lines.sumOf { it.length }).isLessThan(21_000_000)
        assertThat(lines.any { "first" in it }).isTrue()
        assertThat(lines.count { "\"down\"" in it || "Down" in it }).isEqualTo(30)
        assertThat(lines.any { "pages from the beginning are left out" in it }).isTrue()
        assertThat(lines.last { Readable.PAGE in it }).contains("29 x")
    }
}
