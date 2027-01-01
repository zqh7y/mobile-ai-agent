package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import org.junit.Test

/** Every kind of step has its own plain sentence. */
class SentencesTest {
    private val bottomRight = Place(0.8f, 0.85f, 0.95f, 0.95f)

    private fun mark(text: String? = null, label: String? = null, row: RowMark? = null) =
        Mark("com.app", role = Role.BUTTON, text = text, label = label, row = row, place = bottomRight)

    private fun step(kind: StepKind, mark: Mark? = null, values: StepValues = StepValues(), id: String = "s") = Step(id, kind, mark, values = values)

    private fun say(s: Step) = Sentences.of(s)

    @Test
    fun `every kind of step has its sentence`() {
        assertThat(say(step(StepKind.OPEN_APP, values = StepValues("com.wolt", "Wolt")))).isEqualTo(StepLine(Say.OPEN, "Wolt"))
        assertThat(say(step(StepKind.PRESS, mark("Go online")))).isEqualTo(StepLine(Say.PRESS, "Go online"))
        assertThat(say(step(StepKind.PRESS, mark()))).isEqualTo(StepLine(Say.PRESS_AT, corner = Corner.BOTTOM_RIGHT))
        assertThat(say(step(StepKind.PRESS, mark(label = "Lamp")))).isEqualTo(StepLine(Say.PRESS_NEXT_TO, "Lamp"))
        assertThat(say(step(StepKind.HOLD, mark("Photo")))).isEqualTo(StepLine(Say.HOLD, "Photo"))
        assertThat(say(step(StepKind.PRESS, mark("Photo"), StepValues(twice = true)))).isEqualTo(StepLine(Say.PRESS_TWICE, "Photo"))
        assertThat(say(step(StepKind.SET_SWITCH, mark("Wi-Fi"), StepValues(switchOn = true))).say).isEqualTo(Say.TURN_ON)
        assertThat(say(step(StepKind.SET_SWITCH, mark("Wi-Fi"), StepValues(switchOn = false))).say).isEqualTo(Say.TURN_OFF)
        assertThat(say(step(StepKind.SET_SWITCH, mark("Wi-Fi"))).say).isEqualTo(Say.FLIP)
        assertThat(say(step(StepKind.TYPE, mark(), StepValues(text = "hi")))).isEqualTo(StepLine(Say.TYPE, "hi"))
        assertThat(say(step(StepKind.TYPE, mark(), StepValues(askText = true)))).isEqualTo(StepLine(Say.TYPE_ASKED))
        assertThat(say(step(StepKind.ENTER, mark()))).isEqualTo(StepLine(Say.ENTER))
        assertThat(say(step(StepKind.PICK_DATE, mark("25")))).isEqualTo(StepLine(Say.DATE_TODAY))
        assertThat(say(step(StepKind.PICK_DATE, mark("25"), StepValues(date = "2026-12-25")))).isEqualTo(StepLine(Say.DATE, "2026-12-25"))
        assertThat(say(step(StepKind.BACK)).say).isEqualTo(Say.BACK)
        assertThat(say(step(StepKind.HOME)).say).isEqualTo(Say.HOME)
        assertThat(say(step(StepKind.PRESS_PLACE, values = StepValues(x = 0.1f, y = 0.1f)))).isEqualTo(StepLine(Say.PRESS_AT, corner = Corner.TOP_LEFT))
        for (kind in StepKind.entries) say(step(kind))
    }

    @Test
    fun `rows are called by their name or their place`() {
        val row = RowMark("Anna", 0, 12)
        assertThat(say(step(StepKind.PICK_IN_LIST, mark("Anna", row = row)))).isEqualTo(StepLine(Say.PICK, "Anna"))
        assertThat(say(step(StepKind.PICK_IN_LIST, mark("Anna", row = row), StepValues(byPosition = true)))).isEqualTo(StepLine(Say.PICK_FIRST))
        assertThat(say(step(StepKind.PICK_IN_LIST, mark("Anna", row = row.copy(position = 2)), StepValues(byPosition = true))))
            .isEqualTo(StepLine(Say.PICK_NUMBER, number = 3))
        assertThat(say(step(StepKind.PRESS, mark("Follow", row = row.copy(whole = false))))).isEqualTo(StepLine(Say.PRESS_IN_ROW, "Follow", row = "Anna"))
        // Only a picture in the row. "Press Anna at Anna" would be nonsense.
        assertThat(say(step(StepKind.PRESS, mark(label = "05:00", row = row.copy(name = "05:00", whole = false))))).isEqualTo(StepLine(Say.PRESS_NEXT_TO, "05:00"))
        assertThat(say(step(StepKind.PRESS, mark(row = row.copy(whole = false))))).isEqualTo(StepLine(Say.PRESS_NEXT_TO, "Anna"))
    }

    @Test
    fun `steps of the user say so`() {
        val pay = step(StepKind.YOUR_TURN, mark("Pay"), StepValues(yourTurn = YourTurnReason.MONEY)).copy(doer = Doer.USER)
        assertThat(say(pay)).isEqualTo(StepLine(Say.YOU_PRESS, "Pay"))
        assertThat(say(pay.copy(values = StepValues(yourTurn = YourTurnReason.PASSWORD)))).isEqualTo(StepLine(Say.YOU_TYPE_PASSWORD))
        assertThat(say(pay.copy(values = StepValues(yourTurn = YourTurnReason.CODE)))).isEqualTo(StepLine(Say.YOU_TYPE_CODE))
        assertThat(say(step(StepKind.PRESS, mark("Later")).copy(sometimes = true)).say).isEqualTo(Say.IF_POPS_UP)
    }

    @Test
    fun `a group is one line with all names`() {
        val pick = step(StepKind.PICK_IN_LIST, mark("Anna"), id = "pick").copy(group = "g")
        val type = step(StepKind.TYPE, mark(), StepValues(text = "hi"), id = "type").copy(group = "g")
        val send = step(StepKind.PRESS, mark("Send"), id = "send").copy(group = "g")
        val back = step(StepKind.BACK, id = "back").copy(group = "g", between = true)
        val members = listOf("Anna", "Ben").map { Member(it, marks = mapOf("pick" to mark(it))) }
        val open = step(StepKind.OPEN_APP, values = StepValues("com.chat", "Chat"), id = "open")
        val task = Task("t", "Streaks", listOf(open, pick, type, send, back), listOf(StepGroup("g", members)))
        assertThat(Sentences.of(task)).containsExactly(
            TaskLine.One(0, StepLine(Say.OPEN, "Chat")),
            TaskLine.Group(1, "g", listOf("Anna", "Ben"), listOf(StepLine(Say.TYPE, "hi"), StepLine(Say.PRESS, "Send"))),
        ).inOrder()

        val other = task.copy(groups = listOf(StepGroup("g", listOf(members[0].copy(texts = mapOf("type" to "good morning")), members[1]))))
        assertThat((Sentences.of(other)[1] as TaskLine.Group).steps[0]).isEqualTo(StepLine(Say.TYPE_EACH))
        // A friend who gets this task has to read both texts before he takes it.
        assertThat(Sentences.inFull(other).drop(2)).containsExactly(
            TaskLine.Group(1, "g", listOf("Anna"), listOf(StepLine(Say.TYPE, "good morning"))),
            TaskLine.Group(1, "g", listOf("Ben"), listOf(StepLine(Say.TYPE, "hi"))),
        ).inOrder()
        assertThat(Sentences.inFull(task)).isEqualTo(Sentences.of(task))
    }

    @Test
    fun `long names are cut at a word`() {
        val long = "By pressing this button you agree to everything that is written on the next page"
        assertThat(say(step(StepKind.PRESS, mark(long))).x).isEqualTo("By pressing this button you agree to…")
        assertThat(Sentences.short("Short", 40)).isEqualTo("Short")
    }
}
