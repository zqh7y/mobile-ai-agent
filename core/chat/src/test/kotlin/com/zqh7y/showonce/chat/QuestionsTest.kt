package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import org.junit.Test
import java.time.LocalDate

/** What has to be clear after a show, and what the task does as long as nobody has answered. */
class QuestionsTest {
    private val today = LocalDate.of(2026, 12, 25)

    private fun mark(text: String?, id: String? = null, row: RowMark? = null) =
        Mark("com.any", role = Role.BUTTON, text = text, viewId = id, row = row, place = Place(0f, 0f, 1f, 1f))

    private fun open(vararg steps: Step) = Questions.about(Task("t1", "Any", steps.toList()), steps.map { it.id }.toSet(), today, now = 1)

    private fun lines(vararg steps: Step): List<String> = open(*steps).let { o ->
        o.ask.map { a -> checkNotNull(Questions.ask(o.task, a)).let { (words, choices) -> words.line + choices.joinToString("") { " [${it.word.line}]" } } }
    }

    private fun press(id: String, text: String?, once: Boolean = false, viewId: String? = null) = Step(id, StepKind.PRESS, mark(text, viewId), once = once)

    private fun switch(id: String, name: String?, on: Boolean) = Step(id, StepKind.SET_SWITCH, mark(name), values = StepValues(switchOn = on))

    private fun type(id: String, text: String) = Step(id, StepKind.TYPE, mark("Message"), values = StepValues(text = text))

    private fun day(id: String, date: String) = Step(id, StepKind.PICK_DATE, mark("25"), values = StepValues(date = date))

    @Test
    fun `today can be this day or every day`() {
        assertThat(lines(day("s1", "2026-12-25"))).containsExactly("Q_DATE(2026-12-25, 2026-12-25) [ALWAYS_DAY(2026-12-25)] [TODAY]")
        // Whoever picked another day meant that one.
        assertThat(lines(day("s1", "2026-12-31"))).isEmpty()
    }

    @Test
    fun `what deletes something is the user's, until he says otherwise`() {
        for (name in listOf("Delete", "delete for everyone", "Remove", "Удалить", "Удалить чат", "В корзину", "מחק")) {
            val o = open(press("s1", name, once = true))
            assertWithMessage(name).that(o.ask.map { it.about }).containsExactly(About.DELETE)
            assertWithMessage(name).that(o.task.steps.single().doer).isEqualTo(Doer.USER)
        }
        assertThat(lines(press("s1", "Delete", once = true))).containsExactly("Q_DELETE(Delete) [APP_PRESSES] [USER_PRESSES]")
        // A dustbin without a word says it in its id.
        assertThat(lines(press("s1", null, once = true, viewId = "com.any:id/btn_trash"))).containsExactly("Q_DELETE_NAMELESS [APP_PRESSES] [USER_PRESSES]")
        // An id that disagrees with the word on the button doesn't count.
        assertThat(lines(press("s1", "Next", once = true, viewId = "com.any:id/delete_later"))).isEmpty()
        assertThat(lines(press("s1", "Send", once = true))).isEmpty()
        // It only opens the question "Delete?", so there is nothing to ask yet.
        assertThat(lines(press("s1", "Delete"))).isEmpty()
    }

    private fun doubtful(id: String, name: String?) = press(id, name).copy(doubt = Doubt(open = setOf(id.hashCode().toLong())))

    @Test
    fun `what may cost something is one question about all of them`() {
        assertThat(lines(doubtful("s1", "Next"))).containsExactly("Q_COSTS(Next) [COSTS] [COSTS_NOTHING]")
        assertThat(lines(doubtful("s1", "Next"), press("s2", "Skip"), doubtful("s3", "OK"), doubtful("s4", "Next")))
            .containsExactly("Q_COSTS_MANY(Next+OK) [COSTS] [COSTS_NOTHING]")
        assertThat(lines(doubtful("s1", null))).containsExactly("Q_COSTS_NAMELESS [COSTS] [COSTS_NOTHING]")
        // It comes before "Shall I press it?" about the same button, and takes its place.
        assertThat(lines(doubtful("s1", "Delete").copy(once = true))).containsExactly("Q_COSTS(Delete) [COSTS] [COSTS_NOTHING]")
    }

    /** The board of a game is only a drawing. All presses there are one question, or the task could never run by itself. */
    @Test
    fun `presses without a name are asked about together`() {
        assertThat(lines(doubtful("s1", null), doubtful("s2", null), press("s3", "Menu"), doubtful("s4", null)))
            .containsExactly("Q_COSTS_PLACES(3) [COSTS] [COSTS_NOTHING]")
        assertThat(lines(doubtful("s1", "Start"), doubtful("s2", null))).containsExactly("Q_COSTS_AND_PLACES(Start, 1) [COSTS] [COSTS_NOTHING]")
        val o = open(doubtful("s1", null), doubtful("s2", "Start"), doubtful("s3", null))
        assertThat(o.task.steps.map { it.doer }.toSet()).containsExactly(Doer.USER)
        val no = checkNotNull(Edits.answer(o.task, o.ask.single().stepId, Answer.COSTS_NOTHING, 2))
        assertThat(no.steps.map { it.doer }.toSet()).containsExactly(Doer.APP)
        val yes = checkNotNull(Edits.answer(o.task, o.ask.single().stepId, Answer.COSTS, 2))
        assertThat(yes.steps.map { it.doer }.toSet()).containsExactly(Doer.USER)
    }

    @Test
    fun `a no only counts for the buttons in the question`() {
        val o = open(doubtful("s1", "A"), doubtful("s2", "B"), doubtful("s3", "C"), doubtful("s4", "D"), doubtful("s5", null))
        assertThat(o.task.steps.map { it.doer }.toSet()).containsExactly(Doer.USER)
        val no = checkNotNull(Edits.answer(o.task, o.ask.single().stepId, Answer.COSTS_NOTHING, 2))
        assertThat(no.steps.map { it.doer }).containsExactly(Doer.APP, Doer.APP, Doer.APP, Doer.USER, Doer.USER).inOrder()
        val yes = checkNotNull(Edits.answer(o.task, o.ask.single().stepId, Answer.COSTS, 2))
        assertThat(yes.steps.map { it.doer }.toSet()).containsExactly(Doer.USER)
        // It was answered, so the old question can't change it any more.
        assertThat(Edits.answer(yes, o.ask.single().stepId, Answer.COSTS_NOTHING, 3)).isNull()
    }

    @Test
    fun `a switch can be put or flipped`() {
        assertThat(lines(switch("s1", "Wi-Fi", on = true))).containsExactly("Q_SWITCH_ON(Wi-Fi) [SWITCH_ON] [FLIP]")
        assertThat(lines(switch("s1", "Wi-Fi", on = false))).containsExactly("Q_SWITCH_OFF(Wi-Fi) [SWITCH_OFF] [FLIP]")
        // Nobody could tell which one is meant, so it stays as it was shown.
        assertThat(Questions.ask(open(switch("s1", null, on = true)).task, Ask("s1", About.SWITCH))).isNull()
    }

    @Test
    fun `three questions are the most, and the one that matters most comes along`() {
        val o = open(type("s1", "one"), type("s2", "two"), switch("s3", "Light", on = true), type("s4", "three"), press("s5", "Delete", once = true))
        // In the order of the steps.
        assertThat(o.ask.map { it.stepId }).containsExactly("s1", "s2", "s5").inOrder()
        // What isn't asked keeps the answer that was shown.
        assertThat(o.task.steps[2].values.switchOn).isTrue()
        assertThat(o.task.steps[3].values.text).isEqualTo("three")
    }

    @Test
    fun `nothing is asked about what the user does himself, or what was there before`() {
        assertThat(lines(type("s1", "one").copy(doer = Doer.USER), type("s2", "two").copy(sometimes = true))).isEmpty()
        val t = Task("t1", "Any", listOf(type("s1", "one"), type("s2", "two")))
        assertThat(Questions.about(t, setOf("s2"), today, now = 1).ask.map { it.stepId }).containsExactly("s2")
    }

    @Test
    fun `only the first row can mean whatever is first`() {
        fun pick(position: Int, name: String?) = Step("s1", StepKind.PICK_IN_LIST, mark(name, row = RowMark(name, position, 9)))
        assertThat(lines(pick(0, "Anna"))).containsExactly("Q_LIST(Anna) [ALWAYS(Anna)] [THE_FIRST]")
        assertThat(lines(pick(3, "Anna"))).isEmpty()
        assertThat(lines(pick(0, null))).isEmpty()
        assertThat(lines(pick(0, "Anna").copy(values = StepValues(byPosition = true)))).isEmpty()
        assertThat(lines(pick(0, "Anna").copy(group = "g1"))).isEmpty()
    }

    @Test
    fun `paying is said once for each button`() {
        fun pay(id: String, name: String?) = Step(id, StepKind.YOUR_TURN, mark(name), values = StepValues(yourTurn = YourTurnReason.MONEY), doer = Doer.USER)
        assertThat(Questions.money(listOf(pay("s1", "Order"), pay("s2", "Order"), pay("s3", null))).map { it.line }).containsExactly("MONEY(Order)", "MONEY_NAMELESS").inOrder()
        assertThat(Questions.money(listOf(press("s1", "Order")))).isEmpty()
    }

    @Test
    fun `a question about a step that is gone isn't asked`() {
        assertThat(Questions.ask(Task("t1", "Any", emptyList()), Ask("s1", About.TEXT))).isNull()
    }
}
