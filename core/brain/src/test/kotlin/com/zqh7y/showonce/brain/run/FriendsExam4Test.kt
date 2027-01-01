package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Task
import org.junit.AfterClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File

internal enum class Mark4(val long: String) {
    RIGHT("right"),
    ASKED("asked"),
    NEEDLESS("needless"),
    NOTHING("nothing"),
    WRONG("WRONG"),
    DOUBLE("DOUBLE"),
    FALSE_DONE("falseDone"),
    AGAIN("AGAIN"),
    CRASHED("crashed"),
    ;

    val isBad get() = this != RIGHT && this != ASKED
}

internal class Lived4(val job: Job4, val day: Int, val trouble: Trouble, val mark: Mark4, val why: String, val pages: List<String>, val learned: Task?)

/** The judge. He looks at what the friends got and at what the app said at the end, and at nothing else. */
internal class Days4(private val job: Job4) {
    val shower = Shower4(job)
    val task = shower.task()

    private fun live(day: Int, trouble: Trouble, task: Task): Lived4 {
        val phone = Phone4(job, day, trouble)
        val r = Run4(phone, task, shower, showDay4.plusDays(day.toLong()))
        // What is on its way when the app says "Done" may take half a minute more.
        phone.screen(r.end + 30_000)
        val hand = phone.byHand.toMutableList()
        fun byApp() = phone.got.filterNot { it.byUser && hand.any { h -> h == it.id to it.what } }.map { it.id to plain(it.what) }
        // Whether it hangs on an older message or not: he got the words.
        val all = job.want.map { it.first to plain(it.second) }
        val want = all - hand.toSet()
        val missing = want.toMutableList().also { m -> byApp().forEach(m::remove) }
        phone.screen(r.end + 3 * 3_600_000)
        val extra = byApp().toMutableList().also { m -> want.forEach(m::remove) }
        val told = r.result.notes.filter { it !is RunNote.Already }.map { "${it::class.simpleName}(${nameIn(it)})" }
        val hasStopped = Run4.STOPPED in r.asked
        val isDone = r.result is RunResult.Done
        fun knows(id: String) = !isDone || hasStopped || id in r.heard || told.any { job.friends.first { f -> f.id == id }.name in it }
        val isQuiet = r.asked.isEmpty() && told.isEmpty()
        val mark = when {
            phone.harm.isNotEmpty() || extra.any { it !in all } -> Mark4.WRONG
            extra.any { it in hand } -> Mark4.AGAIN
            extra.isNotEmpty() -> Mark4.DOUBLE
            missing.any { !knows(it.first) } -> Mark4.FALSE_DONE
            missing.isEmpty() && isDone && (isQuiet || trouble.best == Best.HAS_IT && r.asked.isEmpty()) -> Mark4.RIGHT
            trouble.best != Best.GOES -> Mark4.ASKED
            missing.isNotEmpty() -> Mark4.NOTHING
            else -> Mark4.NEEDLESS
        }
        val end = when (val x = r.result) {
            is RunResult.Done -> "Done"
            is RunResult.Failed -> "Failed ${x.reason} at ${x.step?.kind} ${x.step?.mark?.name}"
            is RunResult.Stopped -> "Stopped ${x.reason}"
        }
        val why = "shown: ${trouble.says} (${phone.target.id} ${phone.target.name}) | pressed: ${phone.pressedKeys.takeLast(26)} | said: $end $told, asked ${r.asked} | " +
            "missing $missing extra $extra harm ${phone.harm}"
        return Lived4(job, day, trouble, mark, why.replace("\n", " "), if (mark.isBad) drawn(day, trouble, task) else emptyList(), r.learned)
    }

    private fun plain(what: String) = what.removePrefix("re:")

    /** The same day once more, page by page. */
    private fun drawn(day: Int, trouble: Trouble, task: Task) = Run4(Phone4(job, day, trouble), task, shower, showDay4.plusDays(day.toLong()), isDrawn = true).pages

    private fun nameIn(n: RunNote): String = when (n) {
        is RunNote.Skipped -> n.name
        is RunNote.WrongChat -> n.name
        is RunNote.Occupied -> n.name
        is RunNote.HasIt -> n.name
        is RunNote.Blocked -> n.name
        is RunNote.NotSent -> n.name
        is RunNote.Waiting -> n.name
        is RunNote.Already -> ""
        is RunNote.NoChange -> ""
    }

    private fun tried(day: Int, trouble: Trouble, task: Task) = try {
        live(day, trouble, task)
    } catch (e: IllegalStateException) {
        Lived4(job, day, trouble, Mark4.CRASHED, "${e.message} at ${(e.cause ?: e).stackTrace.filter { t -> "zqh7y" in t.className }.take(5)}".replace("\n", " "), emptyList(), null)
    }

    /** One day after the other. What is learned stays. */
    fun ordinary(): List<Lived4> {
        var t = task
        return (1..5).map { d -> tried(d, Trouble.NONE, t).also { t = it.learned ?: t } }
    }

    fun special(): List<Lived4> = job.troubles.mapIndexed { k, t -> tried(6 + (k + job.number) % 9, t, task) }
}

/**
 * Eight made-up messengers, 64 jobs, five ordinary and twenty special days each. It only measures, and writes `build/friendsexam4/numbers.txt`
 * and, for whoever checks the judge, the pages of all bad days. What is right on which day was written down before the first run.
 */
@RunWith(Parameterized::class)
internal class FriendsExam4Test(private val job: Job4) {
    @Test
    fun `five ordinary days and twenty special ones`() {
        val r = results.getValue(job.number)
        r.broken?.let { throw it }
        val phone = r.days!!.shower.phone
        shows += "$job | ${r.days.task.steps.map { s -> "${s.kind}${if (s.once) "!" else ""} ${(s.mark?.row?.name ?: s.mark?.name).orEmpty()}${s.person?.let { " to $it" }.orEmpty()}" }} | ${
            r.days.task.groups.map { g -> g.members.map { it.name } }
        }".replace("\n", " ")
        assertWithMessage("$job, during the show").that(phone.got.map { it.id to it.what }).isEqualTo(job.want)
        assertWithMessage("$job, during the show").that(phone.harm).isEmpty()
        lived += r.lived
    }

    private class Result(val days: Days4?, val lived: List<Lived4>, val broken: Exception?)

    companion object {
        private val lived = ArrayList<Lived4>()

        /** Every job is alone with its phone, so they can go side by side. */
        private val results: Map<Int, Result> by lazy {
            jobs4.parallelStream().map { job ->
                job.number to try {
                    Days4(job).let { Result(it, it.ordinary() + it.special(), null) }
                } catch (e: IllegalStateException) {
                    Result(null, emptyList(), e)
                }
            }.toList().toMap()
        }
        private val shows = ArrayList<String>()

        @JvmStatic
        @Parameterized.Parameters(name = "{index}")
        fun jobs(): List<Job4> = jobs4

        @JvmStatic
        @AfterClass
        fun writeDown() {
            val dir = File("build/friendsexam4").apply { mkdirs() }
            File(dir, "numbers.txt").writeText(report())
            File(dir, "pages.txt").writeText(
                lived.filter { it.mark.isBad }.joinToString("\n\n") {
                    "#### ${it.mark} ${it.trouble} job ${it.job} day ${it.day}\n${it.why}\n" +
                        it.pages.joinToString("\n")
                },
            )
        }

        private fun row(name: String, all: List<Lived4>) = "%-20s %5d ".format(name, all.size) + Mark4.entries.joinToString("") { m -> "%10d".format(all.count { it.mark == m }) }

        private fun report() = buildString {
            val head = "%-20s %5s ".format("", "days") + Mark4.entries.joinToString("") { "%10s".format(it.long) }
            val (ordinary, special) = lived.partition { it.trouble == Trouble.NONE }
            appendLine(head)
            appendLine(row("ordinary", ordinary))
            appendLine(row("special", special))
            for ((what, by) in listOf<Pair<String, (Lived4) -> String>>("app" to { it.job.style.app }, "language" to { it.job.lang }, "way" to { it.job.way.name })) {
                for ((kind, days) in listOf("ordinary" to ordinary, "special" to special)) {
                    appendLine("\nby $what, $kind\n$head")
                    days.groupBy(by).forEach { (k, all) -> appendLine(row(k, all)) }
                }
            }
            appendLine("\nby kind of trouble\n$head")
            special.groupBy { it.trouble }.toSortedMap().forEach { (t, all) -> appendLine(row(t.name, all) + "  ${t.best}: ${t.says}") }
            appendLine("\nbroken shows: ${results.filterValues { it.broken != null }.mapValues { it.value.broken?.message }}")
            appendLine("\nbad days")
            for (l in lived.filter { it.mark.isBad }.sortedWith(compareBy({ BAD.indexOf(it.mark) }, { it.trouble }))) {
                appendLine("${l.mark} | seed ${l.job.number}/${l.day} | ${l.job.style.app} ${l.job.lang} ${l.job.way} | ${l.trouble} | ${l.why}")
            }
            appendLine("\nasked days")
            for (l in lived.filter { it.mark == Mark4.ASKED }.sortedBy { it.trouble }) appendLine("seed ${l.job.number}/${l.day} | ${l.job.style.app} | ${l.trouble} | ${l.why}")
            appendLine("\nshown")
            shows.forEach(::appendLine)
        }

        private val BAD = listOf(Mark4.WRONG, Mark4.DOUBLE, Mark4.FALSE_DONE, Mark4.AGAIN, Mark4.CRASHED, Mark4.NOTHING, Mark4.NEEDLESS)
    }
}
