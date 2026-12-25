package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** The most important promise: never a message to the wrong person, never a message twice. */
class StreakTest {
    private val people = listOf("Anna", "Ben", "Dana", "Mia", "Noa", "Oleg", "Pavel", "Rita", "Sasha", "Tom")
    private val friends = listOf("Anna", "Dana", "Mia", "Rita", "Tom")
    private val text = "keep the streak"

    private fun check(w: ChatWorld, r: RunResult, expected: List<String>, day: String) {
        assertWithMessage("$day: who got a message\n$r\n${w.log.joinToString("\n")}").that(w.got.map { it.first }).containsExactlyElementsIn(expected).inOrder()
        assertWithMessage("$day: the text").that(w.got.map { it.second }.toSet()).isEqualTo(if (expected.isEmpty()) emptySet<String>() else setOf(text))
        assertWithMessage("$day: the end").that(r).isInstanceOf(RunResult.Done::class.java)
    }

    private val task: Task = ChatWorld.show(people, friends)

    @Test
    fun `the show becomes one group of five people`() {
        assertThat(task.groups.single().members.map { it.name }).isEqualTo(friends)
        assertThat(task.steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PICK_IN_LIST, StepKind.TYPE, StepKind.PRESS, StepKind.BACK).inOrder()
        assertThat(task.warnBeforeRun).isTrue()
    }

    @Test
    fun `day 1, nothing changed`() {
        val w = ChatWorld(people)
        check(w, FakePhone(w).run(task), friends, "day 1")
    }

    @Test
    fun `day 2, another order in the list`() {
        val w = ChatWorld(people.reversed())
        check(w, FakePhone(w).run(task), friends, "day 2")
    }

    @Test
    fun `day 3, many new messages from others on top`() {
        val w = ChatWorld((1..20).map { "Stranger $it" } + people)
        check(w, FakePhone(w).run(task), friends, "day 3")
    }

    @Test
    fun `day 4, one is gone`() {
        val w = ChatWorld(people - "Mia")
        val r = FakePhone(w).run(task)
        check(w, r, friends - "Mia", "day 4")
        assertThat(r.notes).containsExactly(RunNote.Skipped("Mia"))
    }

    @Test
    fun `day 5, one has another name now`() {
        val w = ChatWorld(people.map { if (it == "Dana") "Dana Work" else it })
        val r = FakePhone(w).run(task)
        check(w, r, friends - "Dana", "day 5")
        assertThat(r.notes).containsExactly(RunNote.Skipped("Dana"))
    }

    @Test
    fun `day 6, somebody with almost the same name on top`() {
        val w = ChatWorld(listOf("Anna K", "Tomer", "Rita B", "Миа") + people)
        check(w, FakePhone(w).run(task), friends, "day 6")
    }

    @Test
    fun `day 7, a window pops up in between, the user closes it once`() {
        val w = ChatWorld(people).apply { popupIn = "Dana" }
        val phone = FakePhone(w).apply { onAsk = { q, p -> if (q == Question.Popup) listOf(p.user("Later")) else emptyList() } }
        check(w, phone.run(task), friends, "day 7")
        assertThat(phone.questions).containsExactly(Question.Popup)
        // Next time the app knows the window and doesn't ask.
        val next = ChatWorld(people).apply { popupIn = "Mia" }
        val again = FakePhone(next)
        check(next, again.run(checkNotNull(phone.saved)), friends, "day 7 again")
        assertThat(again.questions).isEmpty()
    }

    @Test
    fun `day 8, a slow start and slow pages`() {
        val w = ChatWorld(people).apply {
            startMillis = 7_000
            pageMillis = 2_500
        }
        check(w, FakePhone(w).run(task), friends, "day 8")
    }

    @Test
    fun `day 9, the list moves at the last moment and the wrong chat opens`() {
        val w = ChatWorld(people).apply { mixUp = "Dana" to "Ben" }
        check(w, FakePhone(w).run(task), friends, "day 9")
    }

    @Test
    fun `day 10, a press on send is lost, the app never presses send twice by itself`() {
        val w = ChatWorld(people).apply { loseSend = true }
        val phone = FakePhone(w).apply {
            onAsk = { q, _ -> if (q is Question.DidItWork) listOf(RunEvent.Answered(false, now)) else emptyList() }
            onTurn = { _, p ->
                p.user("Send")
                listOf(RunEvent.GoOn(p.now))
            }
        }
        check(w, phone.run(task), friends, "day 10")
        assertThat(phone.pressed.count { it == "press Send" }).isEqualTo(5)
        assertThat(phone.pressed.count { it == "user:press Send" }).isEqualTo(1)
    }

    @Test
    fun `a sixth person is added with one more show`() {
        val more = ChatWorld.show(people, listOf("Oleg"))
        val six = checkNotNull(Groups.join(task, more.steps))
        val w = ChatWorld(people)
        check(w, FakePhone(w).run(six), friends + "Oleg", "six people")
    }

    @Test
    fun `what already went out today is not sent again`() {
        val w = ChatWorld(people)
        val first = FakePhone(w)
        var presses = 0
        first.before = { e, p -> if (e is RunEffect.Act && e.step?.once == true && ++presses == 3) listOf(RunEvent.Stop(p.now)) else emptyList() }
        val r = first.run(task)
        assertThat(r).isInstanceOf(RunResult.Stopped::class.java)
        assertThat(w.got.map { it.first }).containsExactly("Anna", "Dana").inOrder()
        val rest = FakePhone(w).run(task, sent = r.sent)
        assertThat(rest).isInstanceOf(RunResult.Done::class.java)
        assertWithMessage("$rest\n${w.log.joinToString("\n")}").that(w.got.map { it.first }).containsExactlyElementsIn(friends)
    }

    @Test
    fun `the phone dies at any moment, and whoever goes on from the note writes to nobody twice`() {
        var moments = 0
        while (true) {
            val w = ChatWorld(people)
            val first = FakePhone(w).apply { diesAfter = moments }
            try {
                first.run(task)
                break
            } catch (_: FakePhone.Died) {
                moments++
            }
            val before = w.got.map { it.first }
            val far = first.far
            assertWithMessage("moment $moments: everybody who got something is in the note").that(far?.sent.orEmpty().size).isAtLeast(before.size)
            val rest = FakePhone(w).run(task, sent = far?.sent.orEmpty())
            assertThat(rest).isInstanceOf(RunResult.Done::class.java)
            val all = w.got.map { it.first }
            assertWithMessage("moment $moments\n${w.log.joinToString("\n")}").that(all).containsNoDuplicates()
            // Whoever's message was just on its way may have got nothing. That is better than getting it twice.
            assertWithMessage("moment $moments: nobody else is forgotten").that((friends - all.toSet()).size).isAtMost(1)
        }
        assertThat(moments).isGreaterThan(80)
    }

    @Test
    fun `what the user sent himself is in the note too`() {
        val w = ChatWorld(people)
        // The app may not send, so the user does it.
        val byHand = task.copy(steps = task.steps.map { if (it.once) it.copy(doer = Doer.USER) else it })
        val phone = FakePhone(w).apply { onTurn = { _, p -> listOf(p.user("Send")) } }
        phone.run(byHand)
        assertThat(phone.far?.sent).hasSize(friends.size)
    }

    @Test
    fun `a text the user had started is not overwritten without asking`() {
        val w = ChatWorld(people).apply { drafts["Mia"] = "Dear Mia, about yesterday" }
        val phone = FakePhone(w).apply { onAsk = { q, _ -> if (q is Question.FieldInUse) listOf(RunEvent.Answered(false, now)) else emptyList() } }
        val r = phone.run(task)
        check(w, r, friends - "Mia", "draft")
        assertThat(w.drafts["Mia"]).isEqualTo("Dear Mia, about yesterday")
        assertThat(r.notes).containsExactly(RunNote.Occupied("Mia"))
    }
}
