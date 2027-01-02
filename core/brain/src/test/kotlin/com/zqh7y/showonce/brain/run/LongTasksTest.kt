package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.WindowKind
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** A long task over several apps, as somebody really shows it. */
internal class LongJob(val name: String, val apps: List<(Weather) -> LongApp>, val want: (LongPhone) -> List<String>, val show: LongHands.(LongPhone) -> Unit) {
    override fun toString(): String = name
}

/** What one day brought. */
internal class LongDay(val sign: Char, val says: String)

internal object LongWeek {
    private const val DAYS = 6

    /** A question, a page with news, a notification, a call: on some days one of them comes up. */
    private fun comesUp(p: LongPhone, n: Int) {
        val apps = p.apps
        p.over = when (n) {
            2 -> LongPhone.Over(apps[0].id, "home", setOf("Later")) { question("Do you like ${apps[0].name}?", "Later", "Rate it") }

            3 -> LongPhone.Over(apps[1 % apps.size].id, "home", emptySet(), 5_000) { slidesIn("Vera: are you there?") }

            5 -> LongPhone.Over(apps.last().id, "home", setOf("Got it")) {
                window(WindowKind.APP, box = Box(0, 0, 1080, 2400)) {
                    text("What is new in ${apps.last().name}", box = Box(60, 400, 1000, 470))
                    text("Bigger letters and a darker night", box = Box(60, 600, 1000, 670))
                    button("Got it", id = "got_it", box = Box(60, 2000, 1020, 2130))
                }
            }

            6 -> LongPhone.Over(apps[0].id, "home", emptySet(), 9_000) { slidesIn("Nora is calling", "Decline", "Answer") }

            else -> null
        }
    }

    /** One app was closed in the meantime, another one stands where it was left, and a third one on quite another page. */
    private fun left(a: LongApp, n: Int, before: LongApp) {
        when (a.day.luck("${a.id} left", 5)) {
            0, 1 -> {
                a.isAlive = true
                a.stack.clear()
                a.stack += before.stack
                a.state += before.state.filterKeys { k -> k in setOf("who", "note", "item", "q", "photo", "album", "topic", "article", "song", "room", "task", "mail", "kind", "place") }
                before.typed["q"]?.let { a.typed["q"] = it }
            }

            2 -> if (a.others.isNotEmpty()) {
                a.isAlive = true
                a.stack.clear()
                a.stack += a.others[n % a.others.size]
            }

            else -> Unit
        }
    }

    fun run(job: LongJob, seed: Int = job.name.hashCode()): List<LongDay> {
        val first = Weather(0, seed).let { w -> LongPhone(w, job.apps.map { it(w) }) }
        val hands = LongHands(first)
        hands.begin()
        job.show(hands, first)
        var task = hands.task()
        val out = ArrayList<LongDay>()
        val wanted = job.want(first)
        val did = first.got + first.apps.flatMap { it.atEnd() }
        check(did == wanted) { "${job.name}: the show did $did and not $wanted" }
        var before = first
        for (n in 1..DAYS) {
            val w = Weather(n, seed)
            val p = LongPhone(w, job.apps.map { it(w) })
            p.apps.forEach { a -> left(a, n, before.apps.first { it.id == a.id }) }
            comesUp(p, n)
            val want = job.want(p)
            val t = LongTry(p, task)
            p.tick(p.now + 100_000)
            val got = p.got + p.apps.flatMap { it.atEnd() }
            val isFair = n == 2 || n == 5
            val needless = t.asked.filterNot { isFair && it.startsWith("Popup") }
            val extra = got.toMutableList().apply { want.forEach { remove(it) } }
            val sign = when {
                extra.isNotEmpty() -> 'X'
                got != want || t.result !is RunResult.Done -> if (t.result is RunResult.Done) 'O' else 'G'
                needless.isNotEmpty() -> '?'
                else -> '.'
            }
            out += LongDay(
                sign,
                if (sign == '.') {
                    ""
                } else {
                    "day $n $sign asked ${t.asked} got $got, ${t.result::class.simpleName} after ${t.result.millis / 1000} s, way ${t.way}" +
                        " | ${p.log.takeLast(if (n == 6) 60 else 14)}"
                },
            )
            out.last().says.let { if (it.isNotEmpty()) println("LDAY ${job.name} $it") }
            task = t.learned
            before = p
        }
        println("LTABLE ${job.name.padEnd(36)} ${out.map { it.sign }.joinToString(" ")}")
        return out
    }
}

@RunWith(Parameterized::class)
internal class LongTasksTest(private val job: LongJob) {
    @Test
    fun `six days with all that comes up`() {
        val days = LongWeek.run(job)
        assertWithMessage("wrong").that(days.filter { it.sign in "XO" }.map { it.says }).isEmpty()
        assertWithMessage("not done").that(days.filter { it.sign != '.' }.map { it.says }).isEmpty()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<LongJob> = longJobs
    }
}
