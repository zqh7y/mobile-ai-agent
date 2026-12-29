package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Twenty-four more jobs, with other languages, other pages and four more kinds of special days. */
@RunWith(Parameterized::class)
internal class FriendsOwnTest(private val job: DayJob) {
    @Test
    fun `a week, and every special day`() {
        val days = DaysOf(job)
        assertWithMessage("$job, during the show").that(days.shower.phone.went).isEqualTo(job.want)
        val week = days.week()
        val special = days.special()
        val head = if (job.number > 112) "HID" else "OWN"
        if (head == "OWN" || System.getenv("SHOW_ALL") != null) {
            println(
                "$head-SHOWN $job | ${days.task.steps.map { s ->
                    "${s.kind}${if (s.once) "!" else ""} ${(s.mark?.row?.name ?: s.mark?.name).orEmpty()}${s.person?.let { " to $it" }.orEmpty()}"
                }}".replace("\n", " "),
            )
            for (l in week) if (l.said != Said.RIGHT) println("$head-WEEK ${l.said} | $job | ${l.why}")
            for ((_, l) in special) if (l.said != Said.RIGHT) println("$head-SPECIAL ${l.said} | $job | ${l.why}")
            println("$head-T1 ${job.toString().padEnd(45)} ${week.joinToString(" ") { "${it.said.sign}" }}")
            println("$head-T2 ${job.toString().padEnd(45)} ${Twist.entries.drop(1).joinToString(" ") { t -> special.firstOrNull { it.first == t }?.let { "${it.second.said.sign}" } ?: " " }}")
        }
        println("$head-MILLIS ${week.joinToString(" ") { "${it.millis}" }}")
        println("$head-COUNT week ${week.joinToString(" ") { it.said.name }}")
        println("$head-COUNT special ${special.joinToString(" ") { it.second.said.name }}")
        assertDays(job, week, special)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<DayJob> = ownJobs
    }
}
