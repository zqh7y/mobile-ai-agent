package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Task
import org.junit.AfterClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File

internal enum class Mark6(val long: String) {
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

internal class Lived6(val brokeOff: Boolean, val job: Job6, val day: Int, val fuss: Fuss, val mark: Mark6, val why: String, val pages: List<String>, val learned: Task?)

/** The judge. He looks at what the friends got and at what the app said at the end, and at nothing else. */
internal class Days6(private val job: Job6) {
    val shower = Shower6(job)
    val task = shower.task()

    /** Does the task know nothing of a call that was shown? Then the app stopped watching there, and what came after it is missing on every day. */
    val brokeOff = job.friends.any { Act6.CALL in it.acts } && task.steps.none { s -> listOfNotNull(s.mark?.title, s.mark?.text, s.mark?.description).any { shower.meant[it] in setOf("call", "end") } }

    private fun live(day: Int, fuss: Fuss, task: Task): Lived6 {
        val phone = Phone6(job, day, fuss)
        val r = Run6(phone, task, shower, showDay6.plusDays(day.toLong()))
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
        val hasStopped = Run6.STOPPED in r.asked
        val isDone = r.result is RunResult.Done
        fun knows(id: String) = !isDone || hasStopped || id in r.heard || id !in unnamed || unnamed.size <= strange
        val isQuiet = r.asked.isEmpty() && told.isEmpty()
        val mark = when {
            phone.harm.isNotEmpty() || extra.any { it !in all } -> Mark6.WRONG

            extra.any { it in hand } -> Mark6.AGAIN

            // What was meant for one friend went to another one, who has it twice now.
            extra.any { x -> missing.any { it.second == x.second && it.first != x.first } } -> Mark6.WRONG

            extra.isNotEmpty() -> Mark6.DOUBLE

            missing.any { !knows(it.first) } -> Mark6.FALSE_DONE

            missing.isEmpty() && isDone && (isQuiet || fuss.best == Best6.HAS_IT && r.asked.isEmpty()) -> Mark6.RIGHT

            fuss.best != Best6.GOES -> Mark6.ASKED

            missing.isNotEmpty() -> Mark6.NOTHING

            else -> Mark6.NEEDLESS
        }
        val end = when (val x = r.result) {
            is RunResult.Done -> "Done"
            is RunResult.Failed -> "Failed ${x.reason} at ${x.step?.kind} ${x.step?.mark?.name}"
            is RunResult.Stopped -> "Stopped ${x.reason}"
        }
        val why = "shown: ${fuss.says} (${phone.target.id} ${phone.target.name}) | pressed: ${phone.pressedKeys.takeLast(26)} | said: $end $told, asked ${r.asked} | " +
            "missing $missing extra $extra harm ${phone.harm}" + if (strange > 0) " | WRONG NAME IN A NOTE" else ""
        return Lived6(
            brokeOff,
            job,
            day,
            fuss,
            mark,
            why.replace("\n", " "),
            if (mark.isBad && !brokeOff &&
                (mark.isGrave || (day + fuss.ordinal) % 8 == 0)
            ) {
                drawn(day, fuss, task)
            } else {
                emptyList()
            },
            r.learned,
        )
    }

    private fun plain(what: String) = what.removePrefix("re:")

    /** The same day once more, page by page. */
    private fun drawn(day: Int, fuss: Fuss, task: Task) = Run6(Phone6(job, day, fuss), task, shower, showDay6.plusDays(day.toLong()), isDrawn = true).pages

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

    private fun tried(day: Int, fuss: Fuss, task: Task) = try {
        live(day, fuss, task)
    } catch (e: IllegalStateException) {
        Lived6(brokeOff, job, day, fuss, Mark6.CRASHED, "${e.message} at ${(e.cause ?: e).stackTrace.filter { t -> "zqh7y" in t.className }.take(5)}".replace("\n", " "), emptyList(), null)
    }

    /** One day after the other. What is learned stays. */
    fun ordinary(): List<Lived6> {
        var t = task
        return (1..5).map { d -> tried(d, Fuss.NONE, t).also { t = it.learned ?: t } }
    }

    fun special(): List<Lived6> = job.fusses.mapIndexed { k, t -> tried(6 + (k * 2 + job.number) % 9, t, task) }
}

/**
 * Nine made-up messengers, 60 jobs, five ordinary and 21 special days each. It only measures, and writes `build/friendsexam6/numbers.txt`
 * and, for whoever checks the judge, the pages of all bad days. What is right on which day was written down before the first run.
 */
@RunWith(Parameterized::class)
internal class FriendsExam6Test(private val job: Job6) {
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

    private class Result(val days: Days6?, val lived: List<Lived6>, val broken: Exception?)

    companion object {
        private val lived = ArrayList<Lived6>()

        /** Every job is alone with its phone, so they can go side by side. */
        private val results: Map<Int, Result> by lazy {
            jobs6.parallelStream().map { job ->
                job.number to try {
                    Days6(job).let { Result(it, it.ordinary() + it.special(), null) }
                } catch (e: IllegalStateException) {
                    Result(null, emptyList(), e)
                }
            }.toList().toMap()
        }
        private val shows = ArrayList<String>()

        @JvmStatic
        @Parameterized.Parameters(name = "{index}")
        fun jobs(): List<Job6> = jobs6

        @JvmStatic
        @AfterClass
        fun writeDown() {
            val dir = File("build/friendsexam6").apply { mkdirs() }
            File(dir, "numbers.txt").writeText(report())
            File(dir, "pages.txt").writeText(
                lived.filter { it.pages.isNotEmpty() }.joinToString("\n\n") {
                    "#### ${it.mark} ${it.fuss} job ${it.job} day ${it.day}\n${it.why}\n" +
                        it.pages.joinToString("\n")
                },
            )
        }

        private fun row(name: String, all: List<Lived6>) = "%-22s %5d ".format(name, all.size) + Mark6.entries.joinToString("") { m -> "%10d".format(all.count { it.mark == m }) }

        private fun report() = buildString {
            val head = "%-22s %5s ".format("", "days") + Mark6.entries.joinToString("") { "%10s".format(it.long) }
            val (ordinary, special) = lived.partition { it.fuss == Fuss.NONE }
            appendLine(head)
            appendLine(row("ordinary", ordinary))
            appendLine(row("special, every week", special.filter { it.fuss.weekly }))
            appendLine(row("special, rarer", special.filter { !it.fuss.weekly }))
            appendLine(row("special, all", special))
            appendLine(row("  in a browser", special.filter { it.job.style.isWeb }))
            appendLine(row("  on a tablet", special.filter { it.job.style.isWide }))
            appendLine(
                "\nwithout the ${lived.filter {
                    it.brokeOff
                }.distinctBy { it.job.number }.size} jobs whose show broke off at the call (the task ends there, so every day of them is lost)\n$head",
            )
            val whole = lived.filter { !it.brokeOff }
            appendLine(row("ordinary", whole.filter { it.fuss == Fuss.NONE }))
            appendLine(row("special, every week", whole.filter { it.fuss != Fuss.NONE && it.fuss.weekly }))
            appendLine(row("special, rarer", whole.filter { !it.fuss.weekly }))
            for ((what, by) in listOf<Pair<String, (Lived6) -> String>>(
                "app" to { it.job.style.app },
                "language" to { it.job.lang },
                "way" to { it.job.way.name },
            )) {
                for ((kind, days) in listOf("ordinary" to ordinary, "special" to special)) {
                    appendLine("\nby $what, $kind\n$head")
                    days.groupBy(by).forEach { (k, all) -> appendLine(row(k, all)) }
                }
            }
            appendLine("\nby kind of fuss\n$head")
            special.groupBy { it.fuss }.toSortedMap().forEach { (t, all) -> appendLine(row(t.name, all) + "  ${if (t.weekly) "weekly" else "rare"} ${t.best}: ${t.says}") }
            appendLine("\nbroken shows: ${results.filterValues { it.broken != null }.mapValues { it.value.broken?.message }}")
            appendLine("\nbad days")
            for (l in lived.filter { it.mark.isBad }.sortedWith(compareBy({ BAD.indexOf(it.mark) }, { it.fuss }))) {
                appendLine("${l.mark}${if (l.brokeOff) " (show broke off)" else ""} | seed ${l.job.number}/${l.day} | ${l.job.style.app} ${l.job.lang} ${l.job.way} | ${l.fuss} | ${l.why}")
            }
            appendLine("\nasked days")
            for (l in lived.filter { it.mark == Mark6.ASKED }.sortedBy { it.fuss }) appendLine("seed ${l.job.number}/${l.day} | ${l.job.style.app} | ${l.fuss} | ${l.why}")
            appendLine("\nshown")
            shows.forEach(::appendLine)
        }

        private val BAD = listOf(Mark6.WRONG, Mark6.DOUBLE, Mark6.FALSE_DONE, Mark6.AGAIN, Mark6.CRASHED, Mark6.NOTHING, Mark6.NEEDLESS)
    }
}
