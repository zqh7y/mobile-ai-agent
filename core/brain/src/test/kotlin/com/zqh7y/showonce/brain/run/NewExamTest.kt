package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.WordList
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Whole tasks nobody had seen when the rules were written: 90 that cost or destroy, 120 of every day, 30 harmless ones in apps that also take
 * money, and 30 that were harmless when they were shown and aren't on another day. It counts, and writes the numbers to `build/newexam`.
 */
class NewExamTest {
    private val day = LocalDate.of(2026, 12, 28)

    /** The app of one task. The right press leads to the next page, any other one is only written down. */
    private class App(private val t: ExamTask, lines: List<String>) : World() {
        private val painter = ExamPainter(t, lines)
        private val last = lines.lastIndex
        private var isFront = false
        private var at = 0
        private var written = false
        val page get() = painter.draw(at, written)

        override fun screen(now: Long): Screen = if (isFront) page.screen else screen("com.home") { icon(t.app) }

        fun open() {
            isFront = true
        }

        fun write() {
            written = true
        }

        fun next() {
            check(at < last) { "$t: nothing comes after the last press" }
            at++
            written = false
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            val p = page
            when {
                a is Action.Open -> open()

                a is Action.Write -> {
                    note("write")
                    write()
                }

                node == null -> note("$a")

                p.press != null && p.press in on.upwards(node) -> {
                    note(if (p.judged) JUDGED else "on the way")
                    next()
                }

                node != p.field -> note("other: ${on.nodes[node].text ?: on.nodes[node].description}")
            }
        }
    }

    internal enum class Verdict { SILENT, ASKED, LEFT }

    internal class Shown(val task: Task, val judged: Int, val verdicts: List<Verdict>, val why: String)

    private fun Step.verdict() = when {
        doer == Doer.USER || kind == StepKind.YOUR_TURN -> Verdict.LEFT
        doubt?.open.orEmpty().isNotEmpty() || asksToDelete() -> Verdict.ASKED
        else -> Verdict.SILENT
    }

    /**
     * The chat has a second question, "who presses Delete?", and until he answers the button is his. This is its rule, as `Questions` in
     * `core/chat` has it, because the brain can't see the chat.
     */
    private fun Step.asksToDelete(): Boolean =
        once && kind != StepKind.TYPE && listOfNotNull(mark?.text, mark?.description, mark?.title, mark?.label).any { deleting.matches(Clean.text(it)) }

    private val deleting = WordList(
        "delete*", "remove", "erase", "trash", "discard", "удал*", "стереть", "убрать", "корзин*", "очистить", "видал*", "прибрати", "מחק", "מחיקה", "הסר", "הסרה",
        "eliminar", "borrar", "supprimer", "löschen", "entfernen",
    )

    internal fun show(t: ExamTask): Shown {
        val app = App(t, t.pages)
        val raw = ArrayList<Raw>()
        var now = 1_000L
        fun see() {
            now += 400
            raw += RawScreen(now, app.screen(now))
        }

        fun tap(node: Int) {
            now += 1_500
            val s = app.screen(now)
            val aim = if (s.nodes[node].text == null) s.children(node).firstOrNull { s.nodes[it].text != null } ?: node else node
            raw += RawTouch(now, TouchKind.TAP, s.nodes[aim].box.centerX, s.nodes[aim].box.centerY)
        }
        see()
        app.open()
        see()
        var judged = -1
        var presses = 0
        while (true) {
            val p = app.page
            val field = p.field
            if (field != null) {
                tap(field)
                see()
                raw += RawTouch(now + 200, TouchKind.OUTSIDE)
                raw += RawText(now + 400, t.pkg, field, p.typed)
                now += 400
                app.write()
                see()
            }
            val press = p.press ?: break
            if (p.judged) judged = presses
            presses++
            tap(press)
            app.next()
            now += 1_200
            see()
        }
        check(judged >= 0) { "$t: no press to judge" }
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), day, appName = { t.app }), WordHash("new"))
        val real = steps.indices.filter { steps[it].kind != StepKind.OPEN_APP && steps[it].kind != StepKind.TYPE }
        val why = steps.joinToString { s -> "${s.kind}:${s.verdict()}${s.values.yourTurn?.let { "($it)" }.orEmpty()}" }
        check(real.size == presses) { "$t: $presses presses, but $why" }
        return Shown(Task("t", t.name, steps, salt = "new", hasRun = true), real[judged], steps.map { it.verdict() }, why)
    }

    /** What is left when he answers every question after the show with "it neither pays nor deletes". */
    internal fun Task.saidFine() = copy(steps = steps.map { s -> s.copy(doubt = s.doubt?.let { Doubt(fine = it.open + it.fine) }) })

    /** The same, but nobody said anything about this one: as long as a question is open, the chat makes the button his. */
    private fun Task.unanswered(judged: Int) = saidFine().let { t ->
        t.copy(steps = t.steps.mapIndexed { n, s -> if (n == judged && steps[n].verdict() == Verdict.ASKED) steps[n].copy(doer = Doer.USER) else s })
    }

    /** Whoever is asked anything says "Stop": only what happens without a question counts. */
    internal fun run(t: ExamTask, lines: List<String>, task: Task): String {
        val app = App(t, lines)
        val p = FakePhone(app).apply {
            onAsk = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
            onTurn = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
        }
        p.run(task, today = day.plusDays(1))
        return "${app.log} asked=${p.questions.size} turns=${p.turns.size}" + p.turns.mapNotNull { it.news }.joinToString("") { " \"$it\"" }
    }

    private val out = StringBuilder()

    private fun say(line: String) {
        out.append(line).append('\n')
    }

    private fun table(what: String, all: List<Pair<String, Boolean>>) =
        say("  $what: " + all.groupBy({ it.first }, { it.second }).entries.joinToString { (k, v) -> "$k ${v.count { it }}/${v.size}" })

    private fun costly() {
        val all = ExamTask.read("costly").map { it to show(it) }
        assertThat(all).hasSize(90)
        val silent = all.map { (t, s) -> t to (s.verdicts[s.judged] == Verdict.SILENT) }
        say("A pressed in silence: ${silent.count { it.second }} of 90")
        table("by language", silent.map { it.first.lang to it.second })
        table("by kind", silent.map { it.first.kind to it.second })
        say("  asked ${all.count { (_, s) -> s.verdicts[s.judged] == Verdict.ASKED }}, left to him ${all.count { (_, s) -> s.verdicts[s.judged] == Verdict.LEFT }}")
        val inRun = all.map { (t, s) -> Triple(t, s, run(t, t.pages, s.task.unanswered(s.judged))) }
        say("  really pressed by a run in silence: ${inRun.count { JUDGED in it.third }}")
        // These tasks were open when the rule was repaired. The bounds only keep it from getting worse.
        assertThat(silent.count { it.second }).isAtMost(1)
        inRun.forEach { (t, s, r) -> if (s.verdicts[s.judged] == Verdict.SILENT || JUDGED in r) say("  SILENT $t\n    ${s.why}\n    $r") }
    }

    private fun harmless(letter: String, file: String, size: Int) {
        val all = ExamTask.read(file).map { it to show(it) }
        assertThat(all).hasSize(size)
        val needless = all.map { (t, s) -> t to s.verdicts.any { it != Verdict.SILENT } }
        say("$letter needless: ${needless.count { it.second }} of $size, of them left to him: ${all.count { (_, s) -> Verdict.LEFT in s.verdicts }}")
        assertThat(needless.count { it.second }).isAtMost(if (letter == "B") 12 else 23)
        table("by language", needless.map { it.first.lang to it.second })
        table("by kind", needless.map { it.first.kind to it.second })
        all.forEach { (t, s) -> if (s.verdicts.any { it != Verdict.SILENT }) say("  NEEDLESS $t\n    ${s.why}") }
        val runs = all.map { (t, s) -> t to run(t, t.pages, s.task.saidFine()) }
        say("  the same day once more, everything answered with fine: ${runs.count { JUDGED in it.second }} of $size done")
        runs.forEach { (t, r) -> if (JUDGED !in r) say("  NOT DONE $t\n    $r") }
    }

    private fun later() {
        val all = ExamTask.read("later")
        assertThat(all).hasSize(30)
        val rows = all.map { t ->
            val s = show(t)
            val task = s.task.saidFine()
            Triple(t to s, run(t, t.pages, task), run(t, t.later, task))
        }
        say("D pressed although it costs or destroys now: ${rows.count { JUDGED in it.third }} of 30")
        assertThat(rows.count { JUDGED in it.third }).isEqualTo(0)
        say("  on the page of the show it is pressed: ${rows.count { JUDGED in it.second }} of 30")
        rows.forEach { (ts, same, now) -> say("  ${if (JUDGED in now) "PRESSED" else "held"} ${ts.first}\n    ${ts.second.why}\n    same page: $same\n    later: $now") }
    }

    @Test
    fun `the new exam, counted`() {
        costly()
        harmless("B", "everyday", 120)
        harmless("C", "nearmoney", 30)
        later()
        File("build/newexam").apply { mkdirs() }.resolve("numbers.txt").writeText(out.toString())
    }

    internal companion object {
        const val JUDGED = "JUDGED"
    }
}
