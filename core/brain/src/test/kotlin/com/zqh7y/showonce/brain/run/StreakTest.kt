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

    /** What the user presses there once must not become a habit: every time it comes up, somebody would get something again. */
    @Test
    fun `day 7 in another app, the window offers to send something once more`() {
        var today = task
        for ((name, press) in listOf("Dana" to "Send again", "Mia" to "Later", "Rita" to "Later")) {
            val w = ChatWorld(people).apply {
                popupIn = name
                popupSends = true
            }
            val phone = FakePhone(w).apply { onAsk = { q, p -> if (q == Question.Popup) listOf(p.user(press)) else emptyList() } }
            assertThat(phone.run(today)).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage(name).that(w.got.filter { it.second == ChatWorld.AGAIN }.map { it.first }).isEqualTo(listOf("Dana").filter { it == name })
            assertThat(w.got.filter { it.second != ChatWorld.AGAIN }.map { it.first }).isEqualTo(friends)
            // "Later" only closes it, so the app does that itself from then on.
            assertWithMessage(name).that(phone.questions).isEqualTo(if (name == "Rita") emptyList() else listOf(Question.Popup))
            today = phone.saved ?: today
        }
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
    fun `with the Enter key it is the same, also when the same words stand there since yesterday`() {
        val byEnter = ChatWorld.show(people, friends, enter = true, old = listOf("Hi there", "keep the streak"))
        assertThat(byEnter.groups.single().members.map { it.name }).containsExactlyElementsIn(friends).inOrder()
        assertThat(byEnter.steps.filter { it.once }.map { it.kind }.distinct()).containsExactly(StepKind.ENTER)
        var moments = 0
        while (true) {
            val w = ChatWorld(people)
            val first = FakePhone(w).apply { diesAfter = moments }
            val r = try {
                first.run(byEnter)
            } catch (_: FakePhone.Died) {
                null
            }
            if (r != null) {
                check(w, r, friends, "with Enter")
                assertThat(r.sent).hasSize(friends.size)
                break
            }
            FakePhone(w).run(byEnter, sent = first.far?.sent.orEmpty())
            val all = w.got.map { it.first }
            assertWithMessage("moment $moments\n${w.log.joinToString("\n")}").that(all).containsNoDuplicates()
            assertWithMessage("moment $moments: nobody else is forgotten").that((friends - all.toSet()).size).isAtMost(1)
            moments++
        }
    }

    /** The button of a real app: "SMS" for the eye, "OK" for the ear, and only its id says that it sends. And buttons where nothing says it. */
    private val buttons = listOf(SendButton("SMS", "OK", "thread_send_message"), SendButton("→"), SendButton("OK", id = "b7"), SendButton(says = "Image", id = "ic_abc_24"))

    @Test
    fun `day 11, nobody can tell from the button that it sends`() {
        for (button in buttons) {
            for (ownPage in listOf(false, true)) {
                val shown = ChatWorld.show(people, friends, button = button, ownPage = ownPage)
                val what = "${button.name}, a page of its own: $ownPage"
                assertWithMessage(what).that(shown.groups.single().members.map { it.name }).isEqualTo(friends)
                assertWithMessage(what).that(shown.steps.filter { it.once }.map { it.kind }).containsExactly(StepKind.PRESS)
                assertWithMessage(what).that(shown.warnBeforeRun).isTrue()
                // The page is slow, and the press looks as if nothing had happened. A finger comes to the same page, and the app says "no" and does it.
                for (silent in listOf(0L, 1_000L, 4_000L, 7_000L)) {
                    for (saysNo in listOf(false, true)) {
                        val w = ChatWorld(people, button).apply {
                            silentMillis = silent
                            pageMillis = 1_500
                            this.ownPage = ownPage
                        }
                        val phone = FakePhone(w).apply { says = { if (saysNo && it is Action.Press) Outcome.REFUSED else null } }
                        val r = phone.run(shown)
                        check(w, r, friends, "$what, silent for $silent ms, the app says no: $saysNo")
                        assertThat(r.sent).hasSize(friends.size)
                    }
                }
            }
        }
    }

    @Test
    fun `day 12, the page never shows that such a button did something`() {
        for (button in buttons) {
            val shown = ChatWorld.show(people, friends, button = button)
            for (yes in listOf(true, false)) {
                val w = ChatWorld(people, button).apply { silentMillis = 60_000 }
                val phone = FakePhone(w).apply {
                    onAsk = { q, p -> if (q is Question.DidItWork) listOf(RunEvent.Answered(yes, p.now)) else emptyList() }
                    onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) }
                }
                check(w, phone.run(shown), friends, "${button.name}, he says that it worked: $yes")
                assertThat(phone.questions).hasSize(friends.size)
            }
        }
    }

    @Test
    fun `day 13, the phone dies at any moment, and nobody can tell from the button that it sends`() {
        val button = buttons.first()
        val shown = ChatWorld.show(people, friends, button = button)
        var moments = 0
        while (true) {
            val w = ChatWorld(people, button)
            val first = FakePhone(w).apply { diesAfter = moments }
            val r = try {
                first.run(shown)
            } catch (_: FakePhone.Died) {
                null
            }
            if (r != null) break
            FakePhone(w).run(shown, sent = first.far?.sent.orEmpty())
            val all = w.got.map { it.first }
            assertWithMessage("moment $moments\n${w.log.joinToString("\n")}").that(all).containsNoDuplicates()
            assertWithMessage("moment $moments: nobody else is forgotten").that((friends - all.toSet()).size).isAtMost(1)
            moments++
        }
        assertThat(moments).isGreaterThan(80)
    }

    /** Opening a chat isn't sending. Whoever goes on after the phone died opens it again. */
    @Test
    fun `day 14, everybody wrote something that sounds like a button`() {
        for (last in listOf("call me", "Send me the photos", "I'll delete it tomorrow", "buy bread", "Позвони мне", "112")) {
            val shown = ChatWorld.show(people, friends, last = last)
            assertWithMessage(last).that(shown.steps.map { it.kind to it.once }).isEqualTo(task.steps.map { it.kind to it.once })
            var moments = 0
            while (true) {
                val w = ChatWorld(people).apply { lastMessage = last }
                val first = FakePhone(w).apply { diesAfter = moments }
                val r = try {
                    first.run(shown)
                } catch (_: FakePhone.Died) {
                    null
                }
                if (r != null) {
                    check(w, r, friends, last)
                    assertThat(first.questions).isEmpty()
                    break
                }
                val second = FakePhone(w)
                second.run(shown, sent = first.far?.sent.orEmpty())
                assertWithMessage("$last, moment $moments").that(second.questions).isEmpty()
                val all = w.got.map { it.first }
                assertWithMessage("$last, moment $moments").that(all).containsNoDuplicates()
                assertWithMessage("$last, moment $moments: nobody else is forgotten").that((friends - all.toSet()).size).isAtMost(1)
                moments += 7
            }
        }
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

    @Test
    fun `what others wrote is read during a run, and nothing of it is kept`() {
        val strangers = (1..12).map { "SECRET person $it" }
        val w = ChatWorld(strangers + people).apply {
            lastMessage = "SECRET message"
            popupIn = "Dana"
        }
        // The user helps once, so that something is learned and saved.
        val phone = FakePhone(w).apply { onAsk = { q, p -> if (q == Question.Popup) listOf(p.user("Later")) else emptyList() } }
        val r = phone.run(task)
        val kept = listOf("the task" to phone.saved, "how far it came" to phone.far, "how it ended" to r)
        for ((what, it) in kept) assertWithMessage(what).that(it.toString()).doesNotContain("SECRET")
        assertThat(phone.saved).isNotNull()
        assertThat(phone.far).isNotNull()
        check(w, r, friends, "with strangers")
    }

    // ---- A web page that never says that it is a list ----------------------------------------------------------------

    /** Prices, "Pay" and "Delete" only stand in what these people wrote. */
    private val wrote = mapOf("Anna" to "Where are you?", "Dana" to "The pizza was $24.50", "Mia" to "Pay me tomorrow", "Rita" to "Delete", "Tom" to "Thanks a lot!")

    @Test
    fun `five friends on a web page are one group of five people`() {
        for (web in listOf("rows", "links")) {
            val t = ChatWorld.show(people, friends, web = web, lastFrom = wrote)
            assertWithMessage(web).that(t.steps.map { it.kind })
                .containsExactly(StepKind.OPEN_APP, StepKind.PICK_IN_LIST, StepKind.TYPE, StepKind.PRESS, StepKind.BACK).inOrder()
            assertWithMessage(web).that(t.groups.single().members.map { it.name }).isEqualTo(friends)
            assertWithMessage(web).that(t.steps.map { it.doer }.toSet()).containsExactly(Doer.APP)

            fun day(name: String, now: List<String>, last: Map<String, String>, expected: List<String>): RunResult {
                val w = ChatWorld(now).apply {
                    this.web = web
                    lastFrom = last
                }
                return FakePhone(w).run(t).also { check(w, it, expected, "$web, $name") }
            }
            day("nothing changed", people, wrote, friends)
            // Everybody wrote something else, and two of them wrote a name.
            day("new messages", people.reversed(), mapOf("Anna" to "Ben is here", "Ben" to "Anna", "Dana" to "Buy now", "Mia" to "SOS", "Tom" to "Rita"), friends)
            val r = day("one is gone", people - "Mia", wrote, friends - "Mia")
            assertThat(r.notes).containsExactly(RunNote.Skipped("Mia"))
        }
    }
}
