package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.YourTurnReason
import org.junit.Test

/** Every changed task is really run on the made-up phone. What counts is who got which message. */
class EditsTest {
    private fun task(shown: Shown): Task {
        val (steps, groups) = Edits.grouped(shown.steps)
        return Task("t1", "Task", steps, groups, TaskState.WORKS, salt = Lab.SALT, hasRun = true)
    }

    private fun streaks(vararg friends: String, text: String = "hi"): Task = task(
        Lab().show {
            open("Chat")
            friends.forEachIndexed { i, f ->
                tap(f)
                send(text)
                if (i < friends.lastIndex) back()
            }
        },
    )

    /** What the user shows when only the chat app was opened for him. */
    private fun inChat(what: Lab.User.() -> Unit): List<Step> {
        val lab = Lab()
        lab.show { open("Chat") }
        return lab.show(fromHome = false, what = what).steps
    }

    private fun sent(t: Task, lab: Lab = Lab()): List<String> {
        val r = lab.run(RunRequest(t))
        assertWithMessage("$r\n${lab.asked}\n${lab.done}").that(r).isInstanceOf(RunResult.Done::class.java)
        return lab.got.map { (who, what) -> "$who: $what" }
    }

    private val Task.kinds get() = steps.map { it.kind }
    private fun Task.one(kind: StepKind) = steps.first { it.kind == kind }

    // ---- One more person --------------------------------------------------------------------------------------------

    @Test
    fun `one friend becomes two, and nobody is written to twice`() {
        val new = inChat {
            tap("Ben")
            send("hi")
        }
        val two = checkNotNull(Edits.insert(streaks("Anna"), null, new, walked = 1, now = 5))
        assertThat(two.groups.single().members.map { it.name }).containsExactly("Anna", "Ben").inOrder()
        assertThat(sent(two)).containsExactly("Anna: hi", "Ben: hi").inOrder()
    }

    @Test
    fun `a sixth friend joins the other five`() {
        val five = streaks("Anna", "Dana", "Mia", "Rita", "Tom")
        val new = inChat {
            tap("Oleg")
            send("hi")
        }
        val six = checkNotNull(Edits.insert(five, null, new, walked = 1, now = 5))
        assertThat(six.steps).isEqualTo(five.steps)
        assertThat(sent(six)).containsExactly("Anna: hi", "Dana: hi", "Mia: hi", "Rita: hi", "Tom: hi", "Oleg: hi").inOrder()
        assertThat(six.state).isEqualTo(TaskState.UNTESTED)
        assertThat(six.changed).isEqualTo(5)
    }

    @Test
    fun `two more friends in one go`() {
        val new = inChat {
            tap("Ben")
            send("hi")
            back()
            tap("Mia")
            send("hi")
        }
        assertThat(sent(checkNotNull(Edits.insert(streaks("Anna", "Dana"), null, new, 1, 5))))
            .containsExactly("Anna: hi", "Dana: hi", "Ben: hi", "Mia: hi").inOrder()
        assertThat(sent(checkNotNull(Edits.insert(streaks("Anna"), null, new, 1, 5)))).containsExactly("Anna: hi", "Ben: hi", "Mia: hi").inOrder()
    }

    @Test
    fun `everybody keeps the own text`() {
        val ben = inChat {
            tap("Ben")
            send("morning Ben")
        }
        val two = checkNotNull(Edits.insert(streaks("Anna"), null, ben, 1, 5))
        assertThat(sent(two)).containsExactly("Anna: hi", "Ben: morning Ben").inOrder()
        val mia = inChat {
            tap("Mia")
            send("hello Mia")
        }
        val three = checkNotNull(Edits.insert(two, null, mia, 1, 5))
        assertThat(sent(three)).containsExactly("Anna: hi", "Ben: morning Ben", "Mia: hello Mia").inOrder()
    }

    @Test
    fun `a friend who is in it already isn't added again`() {
        for (friend in listOf("Anna", "Ben")) {
            val new = inChat {
                tap(friend)
                send("hi")
            }
            assertWithMessage(friend).that(Edits.insert(streaks("Anna", "Ben"), null, new, 1, 5)).isNull()
            assertWithMessage(friend).that(Edits.insert(streaks(friend), null, new, 1, 5)).isNull()
        }
    }

    @Test
    fun `another message to the same friend is something new`() {
        val new = inChat {
            tap("Anna")
            send("and good luck")
        }
        val more = checkNotNull(Edits.insert(streaks("Anna"), null, new, 1, 5))
        assertThat(sent(more)).containsExactly("Anna: hi", "Anna: and good luck").inOrder()
        assertThat(more.steps.filter { it.kind == StepKind.TYPE }.map { it.person }.distinct()).containsExactly("Anna")
    }

    @Test
    fun `a text that is asked each time is asked for the new friend too`() {
        val one = streaks("Anna")
        val asking = checkNotNull(Edits.answer(one, one.one(StepKind.TYPE).id, Answer.ASK_TEXT, 4))
        val new = inChat {
            tap("Ben")
            send("whatever")
        }
        val two = checkNotNull(Edits.insert(asking, null, new, 1, 5))
        val type = two.one(StepKind.TYPE)
        assertThat(type.values.askText).isTrue()
        assertThat(two.groups.single().members.flatMap { it.texts.values }).isEmpty()
        val lab = Lab()
        lab.run(RunRequest(two, texts = mapOf(type.id to "today")))
        assertThat(lab.got).containsExactly("Anna" to "today", "Ben" to "today").inOrder()
    }

    @Test
    fun `whoever presses Send himself does it for the new friend too`() {
        val one = streaks("Anna")
        val mine = checkNotNull(Edits.answer(one, one.steps.first { it.once }.id, Answer.USER_PRESSES, 4))
        val new = inChat {
            tap("Ben")
            send("hi")
        }
        val two = checkNotNull(Edits.insert(mine, null, new, 1, 5))
        val send = two.flat.filter { it.step.once }
        assertThat(send).hasSize(2)
        assertThat(send.map { it.step.doer }.distinct()).containsExactly(Doer.USER)
    }

    @Test
    fun `something different behind a group stays outside of it`() {
        val new = Lab().show {
            open("Taxi")
            tap("Go online")
        }.steps
        val t = checkNotNull(Edits.insert(streaks("Anna", "Ben"), null, new, 1, 5))
        assertThat(t.kinds.takeLast(2)).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()
        val lab = Lab()
        assertThat(sent(t, lab)).hasSize(2)
        assertThat(lab.online).isTrue()
    }

    @Test
    fun `a group begins with a person and not in the middle of one`() {
        val shown = Lab().show {
            open("Chat")
            tap("Mia")
            send("hi")
            send("and good luck")
            for (f in listOf("Anna", "Ben")) {
                back()
                tap(f)
                send("hi")
            }
        }
        // Beginning with the second text for Mia would cover more steps, and mix what is hers with the row of the next one.
        val (bare, _) = Groups.group(shown.steps)
        assertThat(bare.first { it.group != null }.kind).isEqualTo(StepKind.PICK_IN_LIST)
        val (steps, groups) = Edits.grouped(shown.steps)
        assertThat(groups.single().members.map { it.name }).containsExactly("Anna", "Ben").inOrder()
        val t = Task("t1", "Task", steps, groups, salt = Lab.SALT)
        assertThat(steps.first { it.group != null }.kind).isEqualTo(StepKind.PICK_IN_LIST)
        assertThat(sent(t)).containsExactly("Mia: hi", "Mia: and good luck", "Anna: hi", "Ben: hi").inOrder()
        val less = checkNotNull(Edits.removePerson(t, groups.single().id, "Anna", 5))
        assertThat(sent(less)).containsExactly("Mia: hi", "Mia: and good luck", "Ben: hi").inOrder()
    }

    // ---- Something new in between -----------------------------------------------------------------------------------

    @Test
    fun `new steps come behind the right one`() {
        val t = task(
            Lab().show {
                open("Taxi")
                tap("Go online")
                open("Clock")
                tap("Early alarm")
            },
        )
        val new = Lab().show {
            open("Mail")
            tap("Old bill")
        }.steps
        val more = checkNotNull(Edits.insert(t, t.steps[1].id, new, walked = 2, now = 5))
        assertThat(more.kinds).containsExactly(
            StepKind.OPEN_APP,
            StepKind.PRESS,
            StepKind.OPEN_APP,
            StepKind.PICK_IN_LIST,
            StepKind.OPEN_APP,
            StepKind.SET_SWITCH,
        ).inOrder()
        assertThat(more.steps.map { it.id }.distinct()).hasSize(6)
        assertThat(more.steps.mapNotNull { it.values.appName }).containsExactly("Taxi", "Mail", "Clock").inOrder()
    }

    @Test
    fun `after new steps in the middle the old ones go on where they were`() {
        val two = task(
            Lab().show {
                open("Chat")
                tap("Anna")
                send("hi")
                back()
                tap("Search")
            },
        )
        val new = inChat {
            tap("Ben")
            send("good morning")
        }
        val more = checkNotNull(Edits.insert(two, two.steps[0].id, new, walked = 1, now = 5))
        val lab = Lab()
        assertThat(sent(more, lab)).containsExactly("Ben: good morning", "Anna: hi").inOrder()
        // Once from Ben and once from Anna. The run didn't have to look for the way itself.
        assertThat(lab.done.count { it is Action.Back }).isEqualTo(2)
        val mail = Lab().show {
            open("Mail")
            tap("Old bill")
        }.steps
        val other = checkNotNull(Edits.insert(two, two.steps[2].id, mail, walked = 1, now = 5))
        assertThat(sent(other)).containsExactly("Anna: hi")
        assertThat(other.steps.filter { it.kind == StepKind.OPEN_APP }.map { it.values.appName }).containsExactly("Chat", "Mail", "Chat").inOrder()
    }

    @Test
    fun `behind another app the right one is opened again`() {
        val t = task(
            Lab().show {
                open("Chat")
                tap("Anna")
                send("hi")
                open("Taxi")
                tap("Go online")
            },
        )
        val ben = inChat {
            tap("Ben")
            send("hi")
        }
        assertThat(sent(checkNotNull(Edits.insert(t, null, ben, walked = 1, now = 5)))).containsExactly("Anna: hi", "Ben: hi").inOrder()
        val anna = inChat {
            tap("Anna")
            send("one more")
        }
        assertThat(sent(checkNotNull(Edits.insert(t, null, anna, walked = 1, now = 5)))).containsExactly("Anna: hi", "Anna: one more").inOrder()
    }

    @Test
    fun `the way to the place isn't added a second time`() {
        val lab = Lab()
        val t = task(
            lab.show {
                open("Mail")
                tap("Meeting notes")
            },
        )
        lab.show { open("Mail") }
        val new = lab.show(fromHome = false) {
            tap("Meeting notes")
            tap("Delete")
        }.steps
        val more = checkNotNull(Edits.insert(t, null, new, walked = 1, now = 5))
        assertThat(more.kinds).containsExactly(StepKind.OPEN_APP, StepKind.PICK_IN_LIST, StepKind.PRESS).inOrder()
        val phone = Lab()
        phone.run(RunRequest(more))
        assertThat(phone.mails).containsExactly("Sale today", "Old bill")
    }

    @Test
    fun `behind a group the run goes back to where the user showed it`() {
        val new = inChat { tap("Search") }
        val t = checkNotNull(Edits.insert(streaks("Anna", "Ben"), null, new, 1, 5))
        assertThat(t.kinds.takeLast(2)).containsExactly(StepKind.BACK, StepKind.PRESS).inOrder()
        val lab = Lab()
        assertThat(sent(t, lab)).containsExactly("Anna: hi", "Ben: hi").inOrder()
        assertThat(lab.done.count { it is Action.Back }).isEqualTo(2)
        assertThat(lab.done.count { it is Action.Open }).isEqualTo(1)
    }

    @Test
    fun `what comes behind the message is for the same friend`() {
        val lab = Lab()
        lab.show {
            open("Chat")
            tap("Anna")
        }
        // The app walked into the chat, so nobody was picked in this show. It takes the name from the title.
        val new = lab.show(fromHome = false) { send("one more") }.steps
        assertThat(new.mapNotNull { it.person }).containsExactly("Anna", "Anna")
        val t = checkNotNull(Edits.insert(streaks("Anna"), null, new, walked = 4, now = 5))
        assertThat(sent(t)).containsExactly("Anna: hi", "Anna: one more").inOrder()
        assertThat(t.steps.takeLast(2).map { it.person }).containsExactly("Anna", "Anna")
    }

    @Test
    fun `nothing new changes nothing`() {
        val t = streaks("Anna")
        val ben = inChat { tap("Ben") }
        assertThat(Edits.insert(t, null, emptyList(), 1, 5)).isNull()
        assertThat(Edits.insert(t, "gone", ben, 1, 5)).isNull()
        assertThat(Edits.replace(t, t.steps[1].id, emptyList(), 1, 5)).isNull()
        assertThat(Edits.replace(t, "gone", ben, 1, 5)).isNull()
    }

    // ---- A step again -----------------------------------------------------------------------------------------------

    @Test
    fun `a wrong row is shown again and the message goes to the right one`() {
        val t = streaks("Anna")
        val row = t.one(StepKind.PICK_IN_LIST)
        val other = checkNotNull(Edits.replace(t, row.id, inChat { tap("Ben") }, 1, 5))
        assertThat(sent(other)).containsExactly("Ben: hi")
        assertThat(other.steps.mapNotNull { it.person }.distinct()).containsExactly("Ben")
    }

    @Test
    fun `whoever goes on after the wrong step doesn't get the rest twice`() {
        val t = streaks("Anna")
        val new = inChat {
            tap("Ben")
            send("hi")
        }
        val other = checkNotNull(Edits.replace(t, t.one(StepKind.PICK_IN_LIST).id, new, 1, 5))
        assertThat(sent(other)).containsExactly("Ben: hi")
        assertThat(other.kinds).isEqualTo(t.kinds)
    }

    @Test
    fun `a new button for Send is still pressed only once`() {
        val t = streaks("Anna")
        val send = t.steps.first { it.once }
        val shown = Lab().show {
            open("Taxi")
            tap("Go online")
        }.steps.last()
        assertThat(shown.once).isFalse()
        val other = checkNotNull(Edits.replace(t, send.id, listOf(shown), 3, 5))
        assertThat(other.steps.last().once).isTrue()
        assertThat(other.steps.last().person).isEqualTo("Anna")
    }

    @Test
    fun `a step of a group is replaced for everybody`() {
        val t = streaks("Anna", "Ben")
        val type = t.one(StepKind.TYPE)
        val bye = inChat {
            tap("Dana")
            type("bye")
        }
        val other = checkNotNull(Edits.replace(t, type.id, bye.takeLast(1), 2, 5))
        assertThat(sent(other)).containsExactly("Anna: bye", "Ben: bye").inOrder()
        // It doesn't matter with whom it is shown, and what comes on the way there isn't new.
        val send = inChat {
            tap("Dana")
            send("whatever")
        }
        val same = checkNotNull(Edits.replace(t, t.steps.first { it.once }.id, send, 1, 5))
        assertThat(sent(same)).containsExactly("Anna: hi", "Ben: hi").inOrder()
        // Another row for one of them can't be meant for all.
        assertThat(Edits.replace(t, t.one(StepKind.PICK_IN_LIST).id, inChat { tap("Dana") }, 1, 5)).isNull()
    }

    /** Two messages each, and Ben's chat is open with the first text in it when the user begins to show. */
    private fun repaired(vararg friends: String, what: Lab.User.() -> Unit): Pair<Task, Task?> {
        val t = task(
            Lab().show {
                open("Chat")
                friends.forEachIndexed { i, f ->
                    tap(f)
                    send("hi")
                    send("how are you")
                    if (i < friends.lastIndex) back()
                }
            },
        )
        val lab = Lab()
        lab.show {
            open("Chat")
            tap("Ben")
            type("hi")
        }
        val shown = lab.show(fromHome = false, what = what).steps
        return t to Edits.replace(t, t.steps.first { it.once }.id, shown, 1, 5, there = true)
    }

    @Test
    fun `whoever repairs a step may go on with what is there already, or leave the page`() {
        val ways = listOf<Lab.User.() -> Unit>(
            { tap("Send") },
            {
                tap("Send")
                back()
            },
            {
                tap("Send")
                back()
                back()
            },
            {
                tap("Send")
                send("how are you")
            },
            {
                tap("Send")
                send("how are you")
                back()
            },
            {
                tap("Send")
                type("how are you")
                back()
            },
        )
        val more = listOf<Lab.User.() -> Unit>(
            {
                tap("Send")
                send("how are you")
                for (n in listOf("Dana", "Mia")) {
                    back()
                    tap(n)
                    send("hi")
                    send("how are you")
                }
            },
            {
                // Whatever he does with the others doesn't matter for this step.
                tap("Send")
                back()
                tap("Dana")
                send("bye")
            },
        )
        for ((friends, all) in listOf(listOf("Ben") to ways, listOf("Anna", "Ben", "Dana", "Mia") to ways + more)) {
            for ((i, way) in all.withIndex()) {
                val (t, new) = repaired(*friends.toTypedArray(), what = way)
                assertWithMessage("$friends, way $i").that(new?.kinds).isEqualTo(t.kinds)
                assertWithMessage("$friends, way $i").that(checkNotNull(new).steps.map { it.id }).isNotEqualTo(t.steps.map { it.id })
                assertWithMessage("$friends, way $i").that(sent(new)).isEqualTo(sent(t))
            }
        }
    }

    @Test
    fun `going back stays when the next step needs it`() {
        val steps = Lab().show {
            open("Mail")
            tap("Sale")
            tap("Delete")
            tap("Meeting")
        }.steps
        val t = Task("t1", "Task", steps, state = TaskState.WORKS, salt = Lab.SALT)
        val delete = t.steps.first { it.once }
        // Deleting leads back to the list by itself, another button may not.
        val other = Lab().show {
            open("Taxi")
            tap("Go online")
        }.steps.last()
        val new = checkNotNull(Edits.replace(t, delete.id, listOf(other, Step("", StepKind.BACK)), 1, 5, there = true))
        assertThat(new.kinds).containsExactly(StepKind.OPEN_APP, StepKind.PICK_IN_LIST, StepKind.PRESS, StepKind.BACK, StepKind.PICK_IN_LIST).inOrder()
    }

    // ---- Answers ----------------------------------------------------------------------------------------------------

    @Test
    fun `whatever is first in the list gets the message`() {
        val t = streaks("Mia")
        val first = checkNotNull(Edits.answer(t, t.one(StepKind.PICK_IN_LIST).id, Answer.FIRST_ROW, 5))
        assertThat(first.steps.mapNotNull { it.person }.distinct()).containsExactly(Step.THE_ROW)
        assertThat(sent(first, Lab(listOf("Rita", "Mia", "Tom")))).containsExactly("Rita: hi")
        val back = checkNotNull(Edits.answer(first, t.one(StepKind.PICK_IN_LIST).id, Answer.THIS_ROW, 6))
        assertThat(sent(back, Lab(listOf("Rita", "Mia", "Tom")))).containsExactly("Mia: hi")
    }

    @Test
    fun `the first in the list says nothing about what comes in another app`() {
        val t = task(
            Lab().show {
                open("Mail")
                tap("Sale today")
                open("Chat")
                tap("Anna")
                send("hi")
            },
        )
        val first = checkNotNull(Edits.answer(t, t.one(StepKind.PICK_IN_LIST).id, Answer.FIRST_ROW, 5))
        assertThat(first.steps.mapNotNull { it.person }.distinct()).containsExactly("Anna")
        assertThat(sent(first)).containsExactly("Anna: hi")
    }

    @Test
    fun `a new text is typed for everybody`() {
        val ben = inChat {
            tap("Ben")
            send("morning Ben")
        }
        val two = checkNotNull(Edits.insert(streaks("Anna"), null, ben, 1, 5))
        val type = two.one(StepKind.TYPE)
        assertThat(sent(checkNotNull(Edits.text(two, type.id, "good night", 6)))).containsExactly("Anna: good night", "Ben: good night").inOrder()
        // Ben had a text of his own, so this is a change even though the others keep theirs.
        assertThat(checkNotNull(Edits.text(two, type.id, "hi", 6)).changed).isEqualTo(6)
        assertThat(Edits.text(two, type.id, "  ", 6)).isNull()
        assertThat(Edits.text(two, two.steps[0].id, "good night", 6)).isNull()
    }

    @Test
    fun `an answer that doesn't fit the step changes nothing`() {
        val t = streaks("Anna")
        for (s in t.steps) {
            for (a in Answer.entries) {
                val fits = when (a) {
                    Answer.SAME_TEXT, Answer.ASK_TEXT -> s.kind == StepKind.TYPE
                    Answer.THIS_ROW, Answer.FIRST_ROW -> s.kind == StepKind.PICK_IN_LIST
                    Answer.USER_PRESSES -> s.kind != StepKind.OPEN_APP
                    else -> false
                }
                assertWithMessage("$a for ${s.kind}").that(Edits.answer(t, s.id, a, 5) != null).isEqualTo(fits)
            }
        }
        assertThat(Edits.answer(t, "gone", Answer.SAME_TEXT, 5)).isNull()
    }

    @Test
    fun `a switch is flipped or put where the user wants it`() {
        val t = task(
            Lab().show {
                open("Clock")
                tap("Early alarm")
            },
        )
        val s = t.one(StepKind.SET_SWITCH)
        assertThat(s.values.switchOn).isTrue()
        val flip = checkNotNull(Edits.answer(t, s.id, Answer.FLIP, 5))
        val lab = Lab().apply { alarm = true }
        lab.run(RunRequest(flip))
        assertThat(lab.alarm).isFalse()
        val on = checkNotNull(Edits.answer(flip, s.id, Answer.SWITCH_ON, 5))
        lab.run(RunRequest(on))
        lab.run(RunRequest(on))
        assertThat(lab.alarm).isTrue()
    }

    @Test
    fun `money stays with the user whatever is answered`() {
        val t = task(
            Lab().show {
                open("Taxi")
                tap("Pay")
            },
        )
        val pay = t.steps.last()
        assertThat(pay.values.yourTurn).isEqualTo(YourTurnReason.MONEY)
        assertThat(Edits.canGiveBack(pay)).isFalse()
        assertThat(Edits.answer(t, pay.id, Answer.APP_PRESSES, 5)).isNull()
    }

    @Test
    fun `a step can be taken over and given back`() {
        val t = streaks("Anna")
        val send = t.steps.last()
        val mine = checkNotNull(Edits.answer(t, send.id, Answer.USER_PRESSES, 5))
        assertThat(mine.steps.last().doer).isEqualTo(Doer.USER)
        assertThat(Lab().also { it.run(RunRequest(mine)) }.got).isEmpty()
        assertThat(checkNotNull(Edits.answer(mine, send.id, Answer.APP_PRESSES, 6)).steps).isEqualTo(t.steps)
    }

    // ---- Less -------------------------------------------------------------------------------------------------------

    @Test
    fun `a step or a person is taken out`() {
        val t = streaks("Anna", "Ben", "Mia")
        val group = t.groups.single().id
        assertThat(sent(checkNotNull(Edits.removePerson(t, group, "Ben", 5)))).containsExactly("Anna: hi", "Mia: hi").inOrder()
        assertThat(sent(checkNotNull(Edits.removePerson(t, group, "Mia", 5)))).containsExactly("Anna: hi", "Ben: hi").inOrder()
        assertThat(Edits.removePerson(t, group, "Rita", 5)).isNull()
        val typing = checkNotNull(Edits.remove(t, t.steps.last { it.once }.id, 5))
        assertThat(typing.warnBeforeRun).isFalse()
    }

    @Test
    fun `whoever is taken out takes along what was only for them`() {
        val two = streaks("Anna", "Mia")
        val lab = Lab()
        lab.show {
            open("Chat")
            tap("Mia")
        }
        // As if the app had done everything up to here, and the last chat is still open.
        val more = lab.show(fromHome = false) { send("and good luck") }.steps
        val t = checkNotNull(Edits.insert(two, null, more, walked = two.steps.size, now = 5))
        val group = t.groups.single().id
        assertThat(sent(t)).containsExactly("Anna: hi", "Mia: hi", "Mia: and good luck").inOrder()
        assertThat(sent(checkNotNull(Edits.removePerson(t, group, "Mia", 5)))).containsExactly("Anna: hi")
        assertThat(sent(checkNotNull(Edits.removePerson(t, group, "Anna", 5)))).containsExactly("Mia: hi", "Mia: and good luck").inOrder()
        // Whoever is new comes before the one who gets something more.
        val ben = inChat {
            tap("Ben")
            send("hi")
        }
        assertThat(sent(checkNotNull(Edits.insert(t, null, ben, 1, 5)))).containsExactly("Anna: hi", "Ben: hi", "Mia: hi", "Mia: and good luck").inOrder()
    }

    @Test
    fun `what was written on the way is never written twice`() {
        val lab = Lab()
        val t = task(
            lab.show {
                open("Chat")
                tap("Anna")
                send("hi")
                back()
                tap("Search")
            },
        )
        // To get to the end of the task the user does it all again, and only then something new.
        val new = inChat {
            tap("Anna")
            send("hi")
            send("bye")
        }
        val more = checkNotNull(Edits.insert(t, null, new, walked = 1, now = 5))
        assertThat(sent(more)).containsExactly("Anna: hi", "Anna: bye").inOrder()
    }

    @Test
    fun `what the others need can't be taken out`() {
        val t = streaks("Anna", "Ben")
        assertThat(Edits.canRemove(t, t.one(StepKind.OPEN_APP).id)).isFalse()
        assertThat(Edits.canRemove(t, t.one(StepKind.PICK_IN_LIST).id)).isFalse()
        assertThat(Edits.canRemove(t, "gone")).isFalse()
        assertThat(Edits.canRemove(t, t.one(StepKind.TYPE).id)).isTrue()
        // Without it the message would be for nobody.
        val one = streaks("Anna")
        assertThat(Edits.canRemove(one, one.one(StepKind.PICK_IN_LIST).id)).isFalse()
    }

    @Test
    fun `a task never ends up empty`() {
        val one = task(
            Lab().show {
                open("Taxi")
                tap("Go online")
            },
        )
        assertThat(Edits.remove(one, one.steps.last().id, 5)).isNull()
        val two = streaks("Anna", "Ben")
        val single = checkNotNull(Edits.removePerson(two, two.groups.single().id, "Anna", 5))
        assertThat(Edits.removePerson(single, two.groups.single().id, "Ben", 5)).isNull()
        assertThat(sent(single)).containsExactly("Ben: hi")
    }

    // ---- What every change has in common ----------------------------------------------------------------------------

    @Test
    fun `a changed task has to prove itself again, a draft stays a draft`() {
        val t = streaks("Anna")
        val type = t.one(StepKind.TYPE).id
        assertThat(checkNotNull(Edits.text(t, type, "bye", 5)).state).isEqualTo(TaskState.UNTESTED)
        assertThat(checkNotNull(Edits.text(t.copy(state = TaskState.DRAFT), type, "bye", 5)).state).isEqualTo(TaskState.DRAFT)
        // Nothing changed, so nothing has to be proven.
        assertThat(Edits.text(t, type, "hi", 5)).isEqualTo(t)
        assertThat(Edits.answer(t, type, Answer.SAME_TEXT, 5)).isEqualTo(t)
        assertThat(Edits.rename(t, " Morning ")).isEqualTo(t.copy(name = "Morning"))
        assertThat(Edits.rename(t, " ")).isNull()
    }
}
