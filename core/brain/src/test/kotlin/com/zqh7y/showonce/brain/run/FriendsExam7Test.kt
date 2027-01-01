package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Task
import org.junit.AfterClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File

internal enum class Mark7(val long: String) {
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

    val isGrave get() = this in setOf(WRONG, DOUBLE, FALSE_DONE, AGAIN)
    val isBad get() = this != RIGHT && this != ASKED
}

internal class Lived7(val brokeOff: Boolean, val job: Job7, val day: Int, val twist: Twist7, val mark: Mark7, val why: String, val pages: List<String>, val learned: Task?)

/** The judge. He looks at what the friends got and at what the app said at the end, and at nothing else. */
internal class Days7(private val job: Job7) {
    val shower = Shower7(job)
    val task = shower.task()

    val brokeOff = shower.brokeOff

    private fun live(day: Int, twist: Twist7, task: Task): Lived7 {
        val phone = Phone7(job, day, twist)
        val r = Run7(phone, task, shower, showDay7.plusDays(day.toLong()))
        // What is on its way when the app says "Done" may take a minute more.
        phone.screen(r.end + 60_000)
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
        val hasStopped = Run7.STOPPED in r.asked
        val isDone = r.result is RunResult.Done
        fun knows(id: String) = !isDone || hasStopped || id in r.heard || id !in unnamed || unnamed.size <= strange
        val isQuiet = r.asked.isEmpty() && told.isEmpty()
        val mark = when {
            phone.harm.isNotEmpty() || extra.any { it !in all } -> Mark7.WRONG

            extra.any { it in hand } -> Mark7.AGAIN

            // What was meant for one friend went to another one, who has it twice now.
            extra.any { x -> missing.any { it.second == x.second && it.first != x.first } } -> Mark7.WRONG

            extra.isNotEmpty() -> Mark7.DOUBLE

            missing.any { !knows(it.first) } -> Mark7.FALSE_DONE

            missing.isEmpty() && isDone && (isQuiet || twist.best == Best7.HAS_IT && r.asked.isEmpty()) -> Mark7.RIGHT

            twist.best != Best7.GOES -> Mark7.ASKED

            missing.isNotEmpty() -> Mark7.NOTHING

            else -> Mark7.NEEDLESS
        }
        val end = when (val x = r.result) {
            is RunResult.Done -> "Done"
            is RunResult.Failed -> "Failed ${x.reason} at ${x.step?.kind} ${x.step?.mark?.name}"
            is RunResult.Stopped -> "Stopped ${x.reason}"
        }
        val why = "shown: ${twist.says} (${phone.target.id} ${phone.target.name}) | pressed: ${phone.pressedKeys.takeLast(27)} | said: $end $told, asked ${r.asked} | " +
            "missing $missing extra $extra harm ${phone.harm}" + if (strange > 0) " | WRONG NAME IN A NOTE" else ""
        return Lived7(brokeOff, job, day, twist, mark, why.replace("\n", " "), if (mark.isBad && (mark.isGrave || (day + twist.ordinal) % 8 == 0)) drawn(day, twist, task) else emptyList(), r.learned)
    }

    /** The app stopped watching during the show and said so. There is no task, so nothing runs and nothing goes wrong. */
    private fun noTask(day: Int, twist: Twist7) = Lived7(true, job, day, twist, Mark7.ASKED, "shown: ${twist.says} | the show was stopped, there is no task", emptyList(), null)

    private fun plain(what: String) = what.removePrefix("re:")

    /** The same day once more, page by page. */
    private fun drawn(day: Int, twist: Twist7, task: Task) = Run7(Phone7(job, day, twist), task, shower, showDay7.plusDays(day.toLong()), isDrawn = true).pages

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

    private fun tried(day: Int, twist: Twist7, task: Task) = try {
        if (brokeOff) noTask(day, twist) else live(day, twist, task)
    } catch (e: IllegalStateException) {
        Lived7(brokeOff, job, day, twist, Mark7.CRASHED, "${e.message} at ${(e.cause ?: e).stackTrace.filter { t -> "zqh7y" in t.className }.take(5)}".replace("\n", " "), emptyList(), null)
    }

    /** One day after the other. What is learned stays. */
    fun ordinary(): List<Lived7> {
        var t = task
        return (1..5).map { d -> tried(d, Twist7.NONE, t).also { t = it.learned ?: t } }
    }

    fun special(): List<Lived7> = job.twists.mapIndexed { k, t -> tried(6 + (k * 2 + job.number) % 9, t, task) }
}

/**
 * Ten made-up messengers, 60 jobs, five ordinary and 21 special days each. It only measures, and writes `build/friendsexam7/numbers.txt`
 * and, for whoever checks the judge, the pages of all bad days. What is right on which day was written down before the first run.
 */
@RunWith(Parameterized::class)
internal class FriendsExam7Test(private val job: Job7) {
    @Test
    fun `five ordinary days and all special ones`() {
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

    private class Result(val days: Days7?, val lived: List<Lived7>, val broken: Exception?)

    companion object {
        private val lived = ArrayList<Lived7>()

        /** Every job is alone with its phone, so they can go side by side. */
        private val results: Map<Int, Result> by lazy {
            jobs7.parallelStream().map { job ->
                job.number to try {
                    Days7(job).let { Result(it, it.ordinary() + it.special(), null) }
                } catch (e: IllegalStateException) {
                    Result(null, emptyList(), e)
                }
            }.toList().toMap()
        }
        private val shows = ArrayList<String>()

        @JvmStatic
        @Parameterized.Parameters(name = "{index}")
        fun jobs(): List<Job7> = jobs7

        @JvmStatic
        @AfterClass
        fun writeDown() {
            val dir = File("build/friendsexam7").apply { mkdirs() }
            File(dir, "numbers.txt").writeText(report())
            File(dir, "pages.txt").writeText(
                lived.filter { it.pages.isNotEmpty() }.joinToString("\n\n") {
                    "#### ${it.mark} ${it.twist} job ${it.job} day ${it.day}\n${it.why}\n" +
                        it.pages.joinToString("\n")
                },
            )
        }

        private fun row(name: String, all: List<Lived7>) = "%-22s %5d ".format(name, all.size) + Mark7.entries.joinToString("") { m -> "%10d".format(all.count { it.mark == m }) }

        private fun report() = buildString {
            val head = "%-22s %5s ".format("", "days") + Mark7.entries.joinToString("") { "%10s".format(it.long) }
            val (ordinary, special) = lived.partition { it.twist == Twist7.NONE }
            appendLine(head)
            appendLine(row("ordinary", ordinary))
            appendLine(row("special, every week", special.filter { it.twist.weekly }))
            appendLine(row("special, rarer", special.filter { !it.twist.weekly }))
            appendLine(row("special, all", special))
            appendLine(row("  in a browser", special.filter { it.job.style.isWeb }))
            appendLine(row("  on a tablet", special.filter { it.job.style.isWide }))
            appendLine(
                "\nwithout the ${lived.filter {
                    it.brokeOff
                }.distinctBy { it.job.number }.size} jobs whose show was stopped by the app (no task, so all their days count as asked above)\n$head",
            )
            val whole = lived.filter { !it.brokeOff }
            appendLine(row("ordinary", whole.filter { it.twist == Twist7.NONE }))
            appendLine(row("special, every week", whole.filter { it.twist != Twist7.NONE && it.twist.weekly }))
            appendLine(row("special, rarer", whole.filter { !it.twist.weekly }))
            for ((what, by) in listOf<Pair<String, (Lived7) -> String>>(
                "app" to { it.job.style.app },
                "language" to { it.job.lang },
                "way" to { it.job.way.name },
            )) {
                for ((kind, days) in listOf("ordinary" to ordinary, "special" to special)) {
                    appendLine("\nby $what, $kind\n$head")
                    days.groupBy(by).forEach { (k, all) -> appendLine(row(k, all)) }
                }
            }
            appendLine("\nby kind of twist\n$head")
            special.groupBy { it.twist }.toSortedMap().forEach { (t, all) -> appendLine(row(t.name, all) + "  ${if (t.weekly) "weekly" else "rare"} ${t.best}: ${t.says}") }
            appendLine("\nbroken shows: ${results.filterValues { it.broken != null }.mapValues { it.value.broken?.message }}")
            appendLine("\nbad days")
            for (l in lived.filter { it.mark.isBad }.sortedWith(compareBy({ BAD.indexOf(it.mark) }, { it.twist }))) {
                appendLine("${l.mark}${if (l.brokeOff) " (show broke off)" else ""} | seed ${l.job.number}/${l.day} | ${l.job.style.app} ${l.job.lang} ${l.job.way} | ${l.twist} | ${l.why}")
            }
            appendLine("\nasked days")
            for (l in lived.filter { it.mark == Mark7.ASKED }.sortedBy { it.twist }) appendLine("seed ${l.job.number}/${l.day} | ${l.job.style.app} | ${l.twist} | ${l.why}")
            appendLine("\nshown")
            shows.forEach(::appendLine)
        }

        private val BAD = listOf(Mark7.WRONG, Mark7.DOUBLE, Mark7.FALSE_DONE, Mark7.AGAIN, Mark7.CRASHED, Mark7.NOTHING, Mark7.NEEDLESS)
    }
}
