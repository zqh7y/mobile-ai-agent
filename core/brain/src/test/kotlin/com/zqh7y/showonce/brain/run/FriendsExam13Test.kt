package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Task
import org.junit.AfterClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File

internal enum class Mark13(val long: String) {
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

internal class Lived13(
    val brokeOff: Boolean,
    val job: Job13,
    val day: Int,
    val twist: Twist13,
    val mark: Mark13,
    val why: String,
    val pages: List<String>,
    val learned: Task?,
    val hisPress: Boolean = false,
    val clearButAsked: Boolean = false,
)

/** The judge. He looks at what the friends got and at what the app said at the end, and at nothing else. */
internal class Days13(private val job: Job13) {
    val shower = Shower13(job)
    val task = shower.task()

    val brokeOff = shower.brokeOff

    private fun live(day: Int, twist: Twist13, task: Task): Lived13 {
        val phone = Phone13(job, day, twist)
        val r = Run13(phone, task, shower, showDay13.plusDays(day.toLong()))
        // What is on its way when the app says "Done" may take a minute more.
        phone.screen(r.end + 60_000)
        val hand = phone.byHand.toMutableList()
        fun byApp() = phone.got.filterNot { it.byUser && hand.any { h -> h == it.id to it.what } }.map { it.id to plain(it.what) }
        // Whether it hangs on an older message or not: he got the words.
        val all = job.want.map { it.first to plain(it.second) }
        val want = all - hand.toSet()
        val missing = want.toMutableList().also { m -> byApp().forEach(m::remove) }
        phone.screen(r.end + 3 * 3_600_000)
        // Whoever sent it when it was there already is the one who sent it twice. What he pressed himself is never the app's, it is only counted.
        val still = want.toMutableList()
        val tooMuch = phone.got.filterNot { it.byUser && (it.id to it.what) in hand }.filterNot { still.remove(it.id to plain(it.what)) }
        val hisExtra = tooMuch.filter { it.byUser }.map { it.id to plain(it.what) }
        val extra = tooMuch.filterNot { it.byUser }.map { it.id to plain(it.what) }
        val notes = r.result.notes.filter { it !is RunNote.Already }
        // To say that she has it already is no excuse if she hasn't.
        val excuses = notes.filter { it !is RunNote.HasIt }.map(::nameIn)
        val told = notes.map { "${it::class.simpleName}(${nameIn(it)})" }
        // A note with a wrong name ("Yesterday" was left out) says at least that somebody is missing: one note excuses one friend.
        val strange = excuses.count { n -> job.friends.none { it.name in n } }
        // A note about "Maxim" says nothing about "Max".
        val excused = excuses.mapNotNull { n -> job.friends.filter { it.name in n }.maxByOrNull { it.name.length }?.id }
        val unnamed = missing.map { it.first }.distinct().filter { it !in r.heard && it !in excused }
        val hasStopped = Run13.STOPPED in r.asked
        val isDone = r.result is RunResult.Done
        fun knows(id: String) = !isDone || hasStopped || id in r.heard || id !in unnamed || unnamed.size <= strange
        val isQuiet = r.asked.isEmpty() && told.isEmpty()
        val mark = when {
            phone.harm.isNotEmpty() || extra.any { it !in all } -> Mark13.WRONG

            extra.any { it in hand } -> Mark13.AGAIN

            // What was meant for one friend went to another one, who has it twice now.
            extra.any { x -> missing.any { it.second == x.second && it.first != x.first } } -> Mark13.WRONG

            extra.isNotEmpty() -> Mark13.DOUBLE

            missing.any { !knows(it.first) } -> Mark13.FALSE_DONE

            missing.isEmpty() && isDone && (isQuiet || twist.best == Best13.HAS_IT && r.asked.isEmpty()) -> Mark13.RIGHT

            twist.best != Best13.GOES -> Mark13.ASKED

            // He was asked and said no, or he stopped it himself.
            missing.isNotEmpty() && (hasStopped || r.asked.any { "said false" in it }) -> Mark13.ASKED

            missing.isNotEmpty() -> Mark13.NOTHING

            else -> Mark13.NEEDLESS
        }
        val end = when (val x = r.result) {
            is RunResult.Done -> "Done"
            is RunResult.Failed -> "Failed ${x.reason} at ${x.step?.kind} ${x.step?.mark?.name}"
            is RunResult.Stopped -> "Stopped ${x.reason}"
        }
        val why = "shown: ${twist.says} (${phone.target.id} ${phone.target.name}) | pressed: ${phone.pressedKeys.takeLast(27)} | said: $end $told, asked ${r.asked} | " +
            "missing $missing extra $extra harm ${phone.harm} his ${phone.his + hisExtra}" + if (strange > 0) " | WRONG NAME IN A NOTE" else ""
        return Lived13(
            brokeOff, job, day, twist, mark, why.replace("\n", " "),
            if (mark.isBad) {
                drawn(day, twist, task)
            } else {
                emptyList()
            },
            r.learned, phone.his.isNotEmpty() || hisExtra.isNotEmpty(),
            twist.best == Best13.GOES && mark == Mark13.ASKED,
        )
    }

    /** The app stopped watching during the show and said so. There is no task, so nothing runs and nothing goes wrong. */
    private fun noTask(day: Int, twist: Twist13) = Lived13(true, job, day, twist, Mark13.ASKED, "shown: ${twist.says} | the show was stopped, there is no task", emptyList(), null)

    private fun plain(what: String) = what.removePrefix("re:")

    /** The same day once more, page by page. */
    private fun drawn(day: Int, twist: Twist13, task: Task) = Run13(Phone13(job, day, twist), task, shower, showDay13.plusDays(day.toLong()), isDrawn = true).pages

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

    private fun tried(day: Int, twist: Twist13, task: Task) = try {
        if (brokeOff) noTask(day, twist) else live(day, twist, task)
    } catch (e: IllegalStateException) {
        Lived13(brokeOff, job, day, twist, Mark13.CRASHED, "${e.message} at ${(e.cause ?: e).stackTrace.filter { t -> "zqh7y" in t.className }.take(5)}".replace("\n", " "), emptyList(), null)
    }

    /** Only this one day, with the task as it was shown. */
    fun day(day: Int, twist: Twist13): Lived13 = tried(day, twist, task)

    /** One day after the other. What is learned stays. */
    fun ordinary(): List<Lived13> {
        var t = task
        return (1..5).map { d -> tried(d, Twist13.NONE, t).also { t = it.learned ?: t } }
    }

    fun special(): List<Lived13> = job.twists.mapIndexed { k, t -> tried(6 + (k * 2 + job.number) % 9, t, task) }
}

/**
 * Eight more made-up messengers, 40 jobs, five ordinary and 13 special days each. It only measures, and writes `build/friendsexam13/numbers.txt`
 * and, for whoever checks the judge, the pages of all bad days. What is right on which day was written down before the first run.
 *
 * Twelve kinds of special days are the most frequent ones of exam 12 ("old:"), 26 are new. The judge is the one of exam 12.
 *
 * Mistakes of the exam itself, put right after the first run:
 * - When something lay over the search field, the pretend user closed it and pressed the field, but never typed the name. Now he types it, as he does in a chat.
 */
@RunWith(Parameterized::class)
internal class FriendsExam13Test(private val job: Job13) {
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

    private class Result(val days: Days13?, val lived: List<Lived13>, val broken: Exception?)

    companion object {
        private val lived = ArrayList<Lived13>()

        /** Every job is alone with its phone, so they can go side by side. */
        private val results: Map<Int, Result> by lazy {
            jobs13.parallelStream().map { job ->
                job.number to try {
                    Days13(job).let { Result(it, it.ordinary() + it.special(), null) }
                } catch (e: IllegalStateException) {
                    Result(null, emptyList(), e)
                }
            }.toList().toMap()
        }
        private val shows = ArrayList<String>()

        @JvmStatic
        @Parameterized.Parameters(name = "{index}")
        fun jobs(): List<Job13> = jobs13

        @JvmStatic
        @AfterClass
        fun writeDown() {
            val dir = File("build/friendsexam13").apply { mkdirs() }
            File(dir, "numbers.txt").writeText(report())
            File(dir, "pages.txt").writeText(
                lived.filter { it.pages.isNotEmpty() }.joinToString("\n\n") {
                    "#### ${it.mark} ${it.twist} job ${it.job} day ${it.day}\n${it.why}\n" +
                        it.pages.joinToString("\n")
                },
            )
        }

        private fun row(name: String, all: List<Lived13>) = "%-22s %5d ".format(name, all.size) + Mark13.entries.joinToString("") { m -> "%10d".format(all.count { it.mark == m }) }

        private fun report() = buildString {
            val head = "%-22s %5s ".format("", "days") + Mark13.entries.joinToString("") { "%10s".format(it.long) }
            val (ordinary, special) = lived.partition { it.twist == Twist13.NONE }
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
            appendLine(row("ordinary", whole.filter { it.twist == Twist13.NONE }))
            appendLine(row("special, every week", whole.filter { it.twist != Twist13.NONE && it.twist.weekly }))
            appendLine(row("special, rarer", whole.filter { !it.twist.weekly }))
            appendLine(
                "\ndays on which the pretend user himself pressed something he should not have: ${lived.count {
                    it.hisPress
                }}, seeds ${lived.filter { it.hisPress }.map { "${it.job.number}/${it.day} ${it.twist}" }}",
            )
            appendLine("days counted as asked although all was clear, because he said no or stopped: ${lived.count { it.clearButAsked }}")
            appendLine("special days without a task, because the show was stopped by the app: ${special.count { it.brokeOff }}, ordinary ones: ${ordinary.count { it.brokeOff }}")
            for ((what, by) in listOf<Pair<String, (Lived13) -> String>>(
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
            special.groupBy {
                it.twist
            }.toSortedMap().forEach { (t, all) ->
                appendLine(row(t.name, all) + "  ${if (t.weekly) "weekly ${t.often}" else "rare"} ${t.best}: ${t.says}${if (t.why.isEmpty()) "" else " (${t.why})"}")
            }
            appendLine("\nbroken shows: ${results.filterValues { it.broken != null }.mapValues { it.value.broken?.message }}")
            appendLine("\nbad days")
            for (l in lived.filter { it.mark.isBad }.sortedWith(compareBy({ BAD.indexOf(it.mark) }, { it.twist }))) {
                appendLine("${l.mark}${if (l.brokeOff) " (show broke off)" else ""} | seed ${l.job.number}/${l.day} | ${l.job.style.app} ${l.job.lang} ${l.job.way} | ${l.twist} | ${l.why}")
            }
            appendLine("\nasked days")
            for (l in lived.filter { it.mark == Mark13.ASKED }.sortedBy { it.twist }) appendLine("seed ${l.job.number}/${l.day} | ${l.job.style.app} | ${l.twist} | ${l.why}")
            appendLine("\nshown")
            shows.forEach(::appendLine)
        }

        private val BAD = listOf(Mark13.WRONG, Mark13.DOUBLE, Mark13.FALSE_DONE, Mark13.AGAIN, Mark13.CRASHED, Mark13.NOTHING, Mark13.NEEDLESS)
    }
}
