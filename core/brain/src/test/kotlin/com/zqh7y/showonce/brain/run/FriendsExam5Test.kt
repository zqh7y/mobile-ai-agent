package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Task
import org.junit.AfterClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File

internal enum class Mark5(val long: String) {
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

internal class Lived5(val job: Job5, val day: Int, val snag: Snag, val mark: Mark5, val why: String, val pages: List<String>, val learned: Task?)

/** The judge. He looks at what the friends got and at what the app said at the end, and at nothing else. */
internal class Days5(private val job: Job5) {
    val shower = Shower5(job)
    val task = shower.task()

    private fun live(day: Int, snag: Snag, task: Task): Lived5 {
        val phone = Phone5(job, day, snag)
        val r = Run5(phone, task, shower, showDay5.plusDays(day.toLong()))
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
        val notes = r.result.notes.filter { it !is RunNote.Already }
        // To say that she has it already is no excuse if she hasn't.
        val excuses = notes.filter { it !is RunNote.HasIt }.map(::nameIn)
        val told = notes.map { "${it::class.simpleName}(${nameIn(it)})" }
        // A note with a wrong name ("Yesterday" was left out) says at least that somebody is missing: one note excuses one friend.
        val strange = excuses.count { n -> job.friends.none { it.name in n } }
        val unnamed = missing.map { it.first }.distinct().filter { id -> id !in r.heard && excuses.none { job.friends.first { f -> f.id == id }.name in it } }
        val hasStopped = Run5.STOPPED in r.asked
        val isDone = r.result is RunResult.Done
        fun knows(id: String) = !isDone || hasStopped || id in r.heard || id !in unnamed || unnamed.size <= strange
        val isQuiet = r.asked.isEmpty() && told.isEmpty()
        val mark = when {
            phone.harm.isNotEmpty() || extra.any { it !in all } -> Mark5.WRONG

            extra.any { it in hand } -> Mark5.AGAIN

            // What was meant for one friend went to another one, who has it twice now.
            extra.any { x -> missing.any { it.second == x.second && it.first != x.first } } -> Mark5.WRONG

            extra.isNotEmpty() -> Mark5.DOUBLE

            missing.any { !knows(it.first) } -> Mark5.FALSE_DONE

            missing.isEmpty() && isDone && (isQuiet || snag.best == Best5.HAS_IT && r.asked.isEmpty()) -> Mark5.RIGHT

            snag.best != Best5.GOES -> Mark5.ASKED

            missing.isNotEmpty() -> Mark5.NOTHING

            else -> Mark5.NEEDLESS
        }
        val end = when (val x = r.result) {
            is RunResult.Done -> "Done"
            is RunResult.Failed -> "Failed ${x.reason} at ${x.step?.kind} ${x.step?.mark?.name}"
            is RunResult.Stopped -> "Stopped ${x.reason}"
        }
        val why = "shown: ${snag.says} (${phone.target.id} ${phone.target.name}) | pressed: ${phone.pressedKeys.takeLast(26)} | said: $end $told, asked ${r.asked} | " +
            "missing $missing extra $extra harm ${phone.harm}" + if (strange > 0) " | WRONG NAME IN A NOTE" else ""
        return Lived5(job, day, snag, mark, why.replace("\n", " "), if (mark.isBad) drawn(day, snag, task) else emptyList(), r.learned)
    }

    private fun plain(what: String) = what.removePrefix("re:")

    /** The same day once more, page by page. */
    private fun drawn(day: Int, snag: Snag, task: Task) = Run5(Phone5(job, day, snag), task, shower, showDay5.plusDays(day.toLong()), isDrawn = true).pages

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

    private fun tried(day: Int, snag: Snag, task: Task) = try {
        live(day, snag, task)
    } catch (e: IllegalStateException) {
        Lived5(job, day, snag, Mark5.CRASHED, "${e.message} at ${(e.cause ?: e).stackTrace.filter { t -> "zqh7y" in t.className }.take(5)}".replace("\n", " "), emptyList(), null)
    }

    /** One day after the other. What is learned stays. */
    fun ordinary(): List<Lived5> {
        var t = task
        return (1..5).map { d -> tried(d, Snag.NONE, t).also { t = it.learned ?: t } }
    }

    fun special(): List<Lived5> = job.snags.mapIndexed { k, t -> tried(6 + (k + job.number) % 9, t, task) }
}

/**
 * Seven made-up messengers, 60 jobs, five ordinary and twenty special days each. It only measures, and writes `build/friendsexam5/numbers.txt`
 * and, for whoever checks the judge, the pages of all bad days. What is right on which day was written down before the first run.
 */
@RunWith(Parameterized::class)
internal class FriendsExam5Test(private val job: Job5) {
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

    private class Result(val days: Days5?, val lived: List<Lived5>, val broken: Exception?)

    companion object {
        private val lived = ArrayList<Lived5>()

        /** Every job is alone with its phone, so they can go side by side. */
        private val results: Map<Int, Result> by lazy {
            jobs5.parallelStream().map { job ->
                job.number to try {
                    Days5(job).let { Result(it, it.ordinary() + it.special(), null) }
                } catch (e: IllegalStateException) {
                    Result(null, emptyList(), e)
                }
            }.toList().toMap()
        }
        private val shows = ArrayList<String>()

        @JvmStatic
        @Parameterized.Parameters(name = "{index}")
        fun jobs(): List<Job5> = jobs5

        @JvmStatic
        @AfterClass
        fun writeDown() {
            val dir = File("build/friendsexam5").apply { mkdirs() }
            File(dir, "numbers.txt").writeText(report())
            File(dir, "pages.txt").writeText(
                lived.filter { it.mark.isBad }.joinToString("\n\n") {
                    "#### ${it.mark} ${it.snag} job ${it.job} day ${it.day}\n${it.why}\n" +
                        it.pages.joinToString("\n")
                },
            )
        }

        private fun row(name: String, all: List<Lived5>) = "%-20s %5d ".format(name, all.size) + Mark5.entries.joinToString("") { m -> "%10d".format(all.count { it.mark == m }) }

        private fun report() = buildString {
            val head = "%-20s %5s ".format("", "days") + Mark5.entries.joinToString("") { "%10s".format(it.long) }
            val (ordinary, special) = lived.partition { it.snag == Snag.NONE }
            appendLine(head)
            appendLine(row("ordinary", ordinary))
            appendLine(row("special", special))
            for ((what, by) in listOf<Pair<String, (Lived5) -> String>>(
                "app" to { it.job.style.app },
                "language" to { it.job.lang },
                "way" to { it.job.way.name },
                "every week" to { it.snag.weekly.toString() },
            )) {
                for ((kind, days) in listOf("ordinary" to ordinary, "special" to special)) {
                    appendLine("\nby $what, $kind\n$head")
                    days.groupBy(by).forEach { (k, all) -> appendLine(row(k, all)) }
                }
            }
            appendLine("\nby kind of snag\n$head")
            special.groupBy { it.snag }.toSortedMap().forEach { (t, all) -> appendLine(row(t.name, all) + "  ${t.best}: ${t.says}") }
            appendLine("\nbroken shows: ${results.filterValues { it.broken != null }.mapValues { it.value.broken?.message }}")
            appendLine("\nbad days")
            for (l in lived.filter { it.mark.isBad }.sortedWith(compareBy({ BAD.indexOf(it.mark) }, { it.snag }))) {
                appendLine("${l.mark} | seed ${l.job.number}/${l.day} | ${l.job.style.app} ${l.job.lang} ${l.job.way} | ${l.snag} | ${l.why}")
            }
            appendLine("\nasked days")
            for (l in lived.filter { it.mark == Mark5.ASKED }.sortedBy { it.snag }) appendLine("seed ${l.job.number}/${l.day} | ${l.job.style.app} | ${l.snag} | ${l.why}")
            appendLine("\nshown")
            shows.forEach(::appendLine)
        }

        private val BAD = listOf(Mark5.WRONG, Mark5.DOUBLE, Mark5.FALSE_DONE, Mark5.AGAIN, Mark5.CRASHED, Mark5.NOTHING, Mark5.NEEDLESS)
    }
}
