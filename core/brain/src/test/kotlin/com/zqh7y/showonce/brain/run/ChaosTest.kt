package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Task
import org.junit.Test
import kotlin.random.Random

/** Thousands of runs where everything goes wrong at random. Whatever happens: nobody else, nobody twice, nothing after Stop. */
class ChaosTest {
    private val people = listOf("Anna", "Ben", "Dana", "Mia", "Noa", "Oleg", "Pavel", "Rita", "Sasha", "Tom")
    private val friends = listOf("Anna", "Dana", "Mia", "Rita", "Tom")
    private val text = "keep the streak"

    private fun world(r: Random): ChatWorld {
        var list = people.shuffled(r)
        if (r.nextInt(3) == 0) list = list - list.random(r)
        if (r.nextInt(3) == 0) list = list.map { if (it == list[2]) "$it Work" else it }
        if (r.nextInt(2) == 0) list = (list + listOf("Anna K", "Dan", "Mia (school)", "Tommy", "Rita, Ben").shuffled(r).take(3)).shuffled(r)
        if (r.nextInt(3) == 0) list = (1..r.nextInt(1, 30)).map { "Stranger $it" } + list
        return ChatWorld(list).apply {
            startMillis = listOf(0L, 300L, 3_000L, 9_000L).random(r)
            pageMillis = listOf(0L, 100L, 900L, 3_000L).random(r)
            if (r.nextInt(3) == 0) popupIn = friends.random(r)
            loseSend = r.nextInt(4) == 0
            if (r.nextInt(3) == 0) mixUp = friends.random(r) to list.random(r)
            if (r.nextInt(5) == 0) drafts[friends.random(r)] = "Something of my own"
        }
    }

    /** One run with a user who sometimes touches, stops, answers wrong or doesn't answer at all. */
    private fun once(seed: Int, task: Task): Pair<ChatWorld, RunResult> {
        val r = Random(seed)
        val w = world(r)
        val phone = FakePhone(w)
        val stopAt = if (r.nextInt(3) == 0) r.nextInt(1, 60) else Int.MAX_VALUE
        val touchAt = if (r.nextInt(3) == 0) r.nextInt(1, 60) else Int.MAX_VALUE
        val touchDuring = if (r.nextInt(3) == 0) r.nextInt(1, 60) else Int.MAX_VALUE
        // He is quicker than the yellow ring and presses "Send" himself.
        val sendsAt = if (r.nextInt(3) == 0) r.nextInt(1, 6) else Int.MAX_VALUE
        var sends = 0

        // A finger that we hear, that we can't read, or that nobody tells us about.
        fun byHand(p: FakePhone, name: String): List<RunEvent> {
            val press = p.user(name)
            return when (r.nextInt(4)) {
                0 -> emptyList()
                1 -> listOf(RunEvent.Missed(p.now))
                2 -> listOf(RunEvent.Touched(p.now), RunEvent.Missed(p.now))
                else -> listOf(press)
            }
        }
        var acts = 0
        var stopped = false
        var pressedAfterStop = 0
        phone.before = { e, p ->
            if (e is RunEffect.Act) {
                acts++
                if (stopped) pressedAfterStop++
            }
            when {
                e is RunEffect.Act && acts == stopAt -> {
                    stopped = true
                    listOf(RunEvent.Stop(p.now))
                }

                e is RunEffect.Act && acts == touchAt -> listOf(RunEvent.Touched(p.now), RunEvent.GoOn(p.now + 2_000))

                e is RunEffect.Act && e.step?.once == true && ++sends == sendsAt -> listOf(RunEvent.Touched(p.now)).also { p.user("Send") }

                e == RunEffect.Paused -> listOf(RunEvent.GoOn(p.now + 1_000))

                else -> emptyList()
            }
        }
        // The finger comes down in the moment between the press and the answer of the phone.
        phone.during = { _, p -> if (acts == touchDuring) listOf(RunEvent.Touched(p.now)) else emptyList() }
        phone.outcome = { a ->
            when {
                a is Action.Press && r.nextInt(40) == 0 -> Outcome.CHANGED
                a is Action.Press && !a.byFinger && r.nextInt(40) == 0 -> Outcome.REFUSED
                else -> null
            }
        }
        phone.onAsk = { q, p ->
            when (q) {
                Question.Popup -> byHand(p, "Later")
                is Question.DidItWork -> listOf(RunEvent.Answered(w.got.size % 2 == 0, p.now))
                is Question.FieldInUse -> listOf(RunEvent.Answered(r.nextBoolean(), p.now))
                else -> emptyList()
            }
        }
        phone.onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) }
        val result = phone.run(task, sent = emptySet())
        assertWithMessage("seed $seed: presses after Stop").that(pressedAfterStop).isEqualTo(0)
        return w to result
    }

    @Test
    fun `nobody else, nobody twice, nothing after stop, in 4000 random runs`() {
        val task = ChatWorld.show(people, friends)
        var done = 0
        var messages = 0
        for (seed in 1..4_000) {
            val (w, r) = once(seed, task)
            val got = w.got.map { it.first }
            val where = "seed $seed, $r\n${w.log.joinToString("\n")}\n"
            assertWithMessage("$where somebody else got a message").that(friends).containsAtLeastElementsIn(got.toSet())
            assertWithMessage("$where somebody got it twice").that(got).containsNoDuplicates()
            assertWithMessage("$where another text").that(w.got.map { it.second }.toSet() - text).isEmpty()
            assertWithMessage("$where pressed Send again after it was sent").that(w.again).isEmpty()
            if (r is RunResult.Done) done++
            messages += got.size
        }
        println("CHAOS 4000 runs: $done finished, $messages messages, 0 wrong, 0 double")
        assertWithMessage("runs that finish").that(done).isGreaterThan(2_000)
    }
}
