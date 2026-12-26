package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** A run is stopped at every single step and goes on. Whatever happens, everybody gets everything exactly once. */
class GoingOnTest {
    private fun task(what: Lab.User.() -> Unit): Task {
        val (steps, groups) = Edits.grouped(Lab().show(what = what).steps)
        return Task("t1", "Task", steps, groups, salt = Lab.SALT)
    }

    private fun streaks(vararg friends: String, texts: List<String> = listOf("hi")) = task {
        open("Chat")
        for (f in friends) {
            tap(f)
            texts.forEach(::send)
            back()
        }
    }

    private fun stopped(t: Task, r: RunResult.Stopped, from: Int = 0) = Unfinished(RunWish(t.id, from = from, sent = r.sent), maxOf(r.at, from), 1, "2026-12-25")

    /** Stopped once in front of the step with this number, and then it goes on. */
    private fun twice(t: Task, stopAt: Int): Pair<Lab, Unfinished>? {
        val lab = Lab()
        var n = 0
        val r = lab.run(RunRequest(t)) { n++ == stopAt } as? RunResult.Stopped ?: return null
        val u = stopped(t, r)
        // The user has looked at something else in the meantime.
        lab.show { open("Taxi") }
        val end = lab.run(RunRequest(t, from = GoingOn.from(t, u), sent = u.wish.sent))
        assertWithMessage("stopped at $stopAt: $end\n${lab.asked}").that(end).isInstanceOf(RunResult.Done::class.java)
        return lab to u
    }

    @Test
    fun `wherever it was stopped, everybody gets everything once`() {
        val tasks = listOf(
            streaks("Anna"),
            streaks("Anna", texts = listOf("hi", "and good luck")),
            streaks("Anna", "Ben", "Dana"),
            streaks("Anna", "Ben", texts = listOf("hi", "and good luck")),
            task {
                open("Chat")
                tap("Anna")
                send("hi")
                open("Clock")
                tap("Early")
                open("Chat")
                tap("Ben")
                send("hello")
            },
        )
        for (t in tasks) {
            val whole = Lab().also { it.run(RunRequest(t)) }.got
            assertThat(whole).isNotEmpty()
            var stops = 0
            while (true) {
                val (lab, _) = twice(t, stops) ?: break
                assertWithMessage("${t.steps.map { it.kind }} stopped at $stops").that(lab.got).containsExactlyElementsIn(whole)
                stops++
            }
            assertThat(stops).isAtLeast(4)
        }
    }

    @Test
    fun `it begins where something is opened, but never behind what can't be done twice`() {
        fun from(t: Task, at: Int, vararg sent: Int) = GoingOn.from(t, Unfinished(RunWish(t.id, sent = sent.map { t.counted[it].key }.toSet()), at, 1, "2026-12-25"))
        fun Task.at(n: Int, s: Step.() -> Step) = copy(steps = steps.mapIndexed { i, x -> if (i == n) x.s() else x })
        // Not as a group of two, as it would be if the user had done anything else in between.
        val mails = Lab().show {
            open("Mail")
            tap("Sale")
            tap("Delete")
            tap("Meeting")
            tap("Delete")
        }.steps.let { Task("t1", "Task", it) }
        assertThat(mails.steps.map { it.once }).containsExactly(false, false, true, false, true).inOrder()
        // The first mail is gone, so nobody looks for it again.
        assertThat(from(mails, 4, 2)).isEqualTo(3)
        assertThat(from(mails, 3, 2)).isEqualTo(3)
        // Two messages to one friend: that chat has to be opened again, though the first one went out.
        val two = streaks("Anna", texts = listOf("hi", "and good luck"))
        for (at in 4..5) assertWithMessage("$at").that(from(two, at, 3)).isEqualTo(0)
        // The second one went out just before the end.
        assertThat(from(two, 5, 3, 5)).isEqualTo(two.steps.size)
        // Whoever is first in the list may be somebody else by now.
        val first = two.steps[1].id.let { checkNotNull(Edits.answer(two, it, Answer.FIRST_ROW, 2)) }
        assertThat(from(first, 4, 3)).isEqualTo(4)
        // A switch that was flipped isn't flipped back on the way.
        assertThat(from(two.at(1) { copy(kind = StepKind.SET_SWITCH) }, 4, 3)).isEqualTo(4)
    }

    @Test
    fun `only what is left costs something`() {
        val t = streaks("Anna", "Ben", "Dana")
        assertThat(GoingOn.cost(t, RunWish(t.id))).isEqualTo(t.counted.size)
        val anna = t.counted.filter { it.member == 0 && it.step.once }.mapTo(HashSet()) { it.key }
        assertThat(GoingOn.cost(t, RunWish(t.id, sent = anna))).isEqualTo(t.counted.count { it.member != 0 })
        val mine = t.copy(steps = t.steps.map { if (it.kind == StepKind.TYPE) it.copy(doer = Doer.USER) else it })
        assertThat(GoingOn.cost(mine, RunWish(t.id))).isEqualTo(t.counted.size - 3)
    }

    @Test
    fun `somebody wasn't in the list, so it isn't over when the others got it`() {
        val t = streaks("Anna", "Ben", "Dana")
        // Ten people were there during the show. With far fewer the list could still be loading, and then the app asks.
        val lab = Lab(listOf("Ben", "Dana", "Mia", "Noa", "Oleg", "Pavel"))
        val r = lab.run(RunRequest(t)) { it.onlyLeaves && lab.got.size == 2 } as RunResult.Stopped
        assertThat(lab.got.map { it.first }).containsExactly("Ben", "Dana").inOrder()
        val u = stopped(t, r)
        assertThat(GoingOn.isOver(t, u)).isFalse()
        lab.people += "Anna"
        assertThat(lab.goesOn(t, u)).containsExactly("Ben", "Dana", "Anna").inOrder()
    }

    @Test
    fun `only the way back is missing, so it is over`() {
        val t = streaks("Anna")
        val all = t.counted.filter { it.step.once }.mapTo(HashSet()) { it.key }
        assertThat(t.steps.last().onlyLeaves).isTrue()
        assertThat(GoingOn.isOver(t, Unfinished(RunWish(t.id, sent = all), t.counted.lastIndex, 1, "2026-12-25"))).isTrue()
        val more = t.copy(steps = t.steps + Step("s99", StepKind.PRESS))
        assertThat(GoingOn.isOver(more, Unfinished(RunWish(t.id, sent = all), t.counted.lastIndex, 1, "2026-12-25"))).isFalse()
    }

    // ---- The task was changed in between ----------------------------------------------------------------------------

    /** Anna and Ben got it, Dana didn't. */
    private fun half(t: Task): Pair<Lab, Unfinished> {
        val lab = Lab()
        val r = lab.run(RunRequest(t)) { it.once && it.person == "Dana" } as RunResult.Stopped
        assertThat(lab.got.map { it.first }).containsExactly("Anna", "Ben").inOrder()
        return lab to stopped(t, r)
    }

    private fun Lab.goesOn(t: Task, u: Unfinished): List<String> {
        show { open("Taxi") }
        run(RunRequest(t, from = GoingOn.from(t, u), sent = u.wish.sent))
        return got.map { it.first }
    }

    @Test
    fun `without somebody, the others keep what they got`() {
        val t = streaks("Anna", "Ben", "Dana", "Mia")
        val (lab, u) = half(t)
        val less = checkNotNull(Edits.removePerson(t, t.groups.single().id, "Anna", 2))
        val v = GoingOn.after(t, less, u)
        // Ben has moved up to the first place.
        assertThat(v.wish.sent.map { it.substringAfter("/") }.distinct()).containsExactly("0")
        assertThat(lab.goesOn(less, v)).containsExactly("Anna", "Ben", "Dana", "Mia").inOrder()
    }

    @Test
    fun `without those who are still missing nothing is left to do`() {
        val t = streaks("Anna", "Ben", "Dana")
        val (_, u) = half(t)
        val less = checkNotNull(Edits.removePerson(t, t.groups.single().id, "Dana", 2))
        assertThat(GoingOn.isOver(less, GoingOn.after(t, less, u))).isTrue()
        assertThat(GoingOn.isOver(t, GoingOn.after(t, t, u))).isFalse()
        // Nothing of what went out is a part of the task any more.
        val none = t.copy(steps = t.steps.filter { it.group == null }, groups = emptyList())
        assertThat(GoingOn.after(t, none, u).wish.sent).isEmpty()
    }

    @Test
    fun `whoever got it with the old button doesn't get it with the new one`() {
        val t = streaks("Anna", "Ben", "Dana")
        val lab = Lab()
        lab.show { open("Chat") }
        val send = t.steps.first { it.once }
        val new = lab.show(fromHome = false) {
            tap("Dana")
            send("hi")
        }.steps
        // Dana's message went out when the user showed it.
        assertThat(lab.got).hasSize(1)
        val changed = checkNotNull(Edits.replace(t, send.id, new, walked = 1, now = 2, there = false))
        val r = Lab().run(RunRequest(t)) { it.once && it.person == "Dana" } as RunResult.Stopped
        // The second time Dana's chat was open already, and the third time nobody knows whose it was.
        for (hand in listOf(ByHand(new), ByHand(new.takeLast(1).map { it.copy(person = null) }, open = "Dana"), ByHand(new.takeLast(1).map { it.copy(person = null) }))) {
            assertThat(GoingOn.isOver(changed, GoingOn.after(t, changed, stopped(t, r), hand))).isTrue()
        }
        // Shown without sending it to anybody: only Dana is left.
        val left = GoingOn.after(t, changed, stopped(t, r))
        val third = Lab()
        third.run(RunRequest(changed, from = GoingOn.from(changed, left), sent = left.wish.sent))
        assertThat(third.got.map { it.first }).containsExactly("Dana")
    }

    @Test
    fun `two friends with the same name are two friends`() {
        val t = streaks("Anna", "Ben", "Dana")
        val g = t.groups.single()
        val same = t.copy(groups = listOf(g.copy(members = g.members.map { it.copy(name = "Anna") })))
        val sent = same.counted.filter { it.step.once && it.member!! < 2 }.mapTo(HashSet()) { it.key }
        val u = Unfinished(RunWish(t.id, sent = sent), same.counted.size - 2, 1, "2026-12-25")
        assertThat(GoingOn.after(same, same, u).wish.sent).isEqualTo(sent)
    }
}
