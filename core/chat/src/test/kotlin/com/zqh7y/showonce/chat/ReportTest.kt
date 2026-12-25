package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.LearnedMark
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.YourTurnReason
import org.junit.Test

/** "Report a problem" is a text that may go anywhere, so nothing in it comes from the user or his apps. */
class ReportTest {
    private val phone = Report.Phone("1.0.0 (7)", "16", "Pixel 9")

    /** Every text a task can hold has this in it. */
    private fun secret(n: Int) = "SECRET$n"

    private fun mark(n: Int) = Mark(
        packageName = "com.secret.$n", signer = secret(n), role = Role.BUTTON, viewId = "com.secret:id/SECRET$n", text = secret(n), description = secret(n),
        hint = secret(n), title = secret(n), scopes = listOf(secret(n)), label = secret(n), row = RowMark(secret(n), 0, 3, listId = secret(n)),
        place = Place(0f, 0f, 1f, 1f),
    )

    private fun task(id: String): Task {
        val all = StepKind.entries.mapIndexed { i, kind ->
            Step(
                "SECRETs$i",
                kind,
                mark(i),
                learned = listOf(LearnedMark(mark(i), 1)),
                values = StepValues(secret(1), secret(2), secret(3), date = secret(4), dateLabel = secret(5), yourTurn = YourTurnReason.HEALTH),
                person = secret(6),
            )
        }
        val more = listOf(
            Step("s90", StepKind.PRESS, mark(90), once = true, group = "SECRETg"),
            Step("s91", StepKind.TYPE, mark(91), values = StepValues(askText = true), sometimes = true),
            Step("s92", StepKind.PICK_IN_LIST, mark(92), values = StepValues(byPosition = true), doer = Doer.USER),
        )
        val group = StepGroup("SECRETg", listOf(Member(secret(7), texts = mapOf("s90" to secret(8)), people = mapOf("s90" to secret(9)))))
        return Task(id, secret(10), all + more, listOf(group), TaskState.WORKS, salt = secret(11))
    }

    @Test
    fun `nothing from the phone gets into it`() {
        val runs = listOf(
            RunRecord("SECRETt1", 1, 2, RunEnd.FAILED, 3, 0, "NOT_FOUND"),
            RunRecord("SECRETt1", 1, 2, RunEnd.STOPPED, 3, 3, "SECRET button wasn't there"),
            RunRecord("SECRETgone", 1, 2, RunEnd.FAILED, 0, 0, "NOT_INSTALLED"),
        )
        val text = Report.of(phone, listOf(task("SECRETt1"), task("SECRETt2")), runs)
        assertWithMessage(text).that(text.lowercase()).doesNotContain("secret")
        // Only what the app itself could have written: letters of the Latin alphabet, numbers and a few signs.
        assertThat(text).matches("[A-Za-z0-9 ,.:()?_\n-]+")
    }

    @Test
    fun `it says what somebody needs who wants to help`() {
        val t = Task(
            "t1",
            "Morning",
            listOf(
                Step("s1", StepKind.OPEN_APP),
                Step("s2", StepKind.PRESS, once = true),
                Step("s3", StepKind.TYPE, values = StepValues(askText = true)),
                Step("s4", StepKind.YOUR_TURN, doer = Doer.USER),
            ),
            state = TaskState.WORKS,
        )
        val runs = listOf(RunRecord("t1", 1, 9, RunEnd.FAILED, 2, 0, "NOT_FOUND"), RunRecord("t9", 1, 5, RunEnd.STOPPED, 1, 1, "CALL"), RunRecord("t1", 1, 7, RunEnd.DONE, 4, 4))
        assertThat(Report.of(phone, listOf(t), runs)).isEqualTo(
            """
            App 1.0.0 (7)
            Android 16
            Phone Pixel 9

            Last problems:
            - FAILED NOT_FOUND, task 1, 2 steps done
            - STOPPED CALL, task deleted, 1 steps done

            Tasks:
            1. WORKS, OPEN_APP, PRESS (once), TYPE (asked), YOUR_TURN (user)
            """.trimIndent(),
        )
    }

    @Test
    fun `on the first day there is little to say`() {
        assertThat(Report.of(phone, emptyList(), emptyList())).isEqualTo("App 1.0.0 (7)\nAndroid 16\nPhone Pixel 9\n\nLast problems:\n- none\n\nTasks:\nnone")
    }

    @Test
    fun `ten problems are enough, the newest ones`() {
        val runs = (1L..30L).map { RunRecord("t1", it, it, RunEnd.FAILED, it.toInt(), 0, "NOT_FOUND") }
        val lines = Report.of(phone, emptyList(), runs).lines().filter { it.startsWith("- ") }
        assertThat(lines).hasSize(10)
        assertThat(lines.first()).contains("30 steps")
    }
}
