package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.StepKind
import org.junit.Test

/** Whole conversations of somebody who has never used this and writes as he talks. */
class PeopleTest {
    private fun Phone.answers(typed: String): List<String> = quiet().types(typed).heard.drop(1)

    private fun Phone.minute(name: String): Int? = plans.firstOrNull { it.taskId == task(name).id && it.on }?.minute

    private fun Phone.days(name: String): Set<Int>? = plans.firstOrNull { it.taskId == task(name).id && it.on }?.days?.toSet()

    @Test
    fun `a time is corrected word by word`() {
        val p = Phone().ready().withTask("Morning").types("do it every day at 8")
        assertThat(p.minute("Morning")).isEqualTo(8 * 60)
        p.types("no at 9 not 8")
        assertThat(p.minute("Morning")).isEqualTo(9 * 60)
        p.types("actually weekdays only")
        assertThat(p.minute("Morning")).isEqualTo(9 * 60)
        assertThat(p.days("Morning")).containsExactly(1, 2, 3, 4, 5)
        // "When?" and then only an hour keeps the days.
        p.types("change the time").types("10")
        assertThat(p.minute("Morning")).isEqualTo(10 * 60)
        assertThat(p.days("Morning")).containsExactly(1, 2, 3, 4, 5)
    }

    @Test
    fun `whether it was done is answered by what was really done`() {
        for ((did, why) in listOf("did you do it" to "why did it stop", "ты сделал?" to "почему остановился")) {
            val p = Phone().ready().withTask("Morning")
            assertWithMessage(did).that(p.answers(did).single()).startsWith("NOT_DONE_YET(Morning)")
            p.pressesTask("Morning").runs(reason = StopReason.CALL) { true }
            val stopped = p.shown.last().line
            assertWithMessage(did).that(p.answers(did).first()).startsWith("LAST_NOT_DONE(Morning")
            assertWithMessage(why).that(p.answers(why)).contains(stopped)
            p.pressesTask("Morning").runs()
            assertWithMessage(did).that(p.answers(did).single()).startsWith("LAST_DONE(Morning")
        }
    }

    @Test
    fun `too often says what can be done instead and sets nothing`() {
        for (typed in listOf("morning every 2 hours", "morning at 8 and at 20")) {
            val p = Phone().ready().withTask("Morning")
            assertWithMessage(typed).that(p.answers(typed)).containsExactly("ONCE_A_DAY [WHEN_WORD]")
            assertThat(p.plans).isEmpty()
        }
    }

    @Test
    fun `whoever isn't understood twice gets examples`() {
        val p = Phone().ready().withTask("Morning")
        assertThat(p.answers("asdf qwerty").single()).startsWith("UNKNOWN")
        assertThat(p.answers("asdf qwerty").last()).startsWith("HELP_EXAMPLES(Morning)")
    }

    @Test
    fun `anger gets help, and a task is only blamed when it ran`() {
        val p = Phone().ready().withTask("Morning")
        assertThat(p.answers("this is useless").single()).startsWith("SORRY")
        p.pressesTask("Morning").runs()
        assertThat(p.answers("this is useless").first()).startsWith("WHICH")
    }

    @Test
    fun `of several wishes only one may ask, and the rest is said to be left`() {
        val p = Phone().ready().withTask("Morning").withTask("Work").quiet().types("delete morning and delete work")
        assertThat(p.heard.drop(1)).containsExactly("ONE_BY_ONE", "DELETE_Q(Morning) [DELETE] [CANCEL]").inOrder()
        assertThat(p.types("yes").tasks.map { it.name }).containsExactly("Work")
    }

    @Test
    fun `a yes in the wrong place deletes nothing`() {
        for (typed in listOf("yes but not now", "lf", "yesss", "ага щас", "no dont delete it", "пожалуйста не надо", "what")) {
            assertWithMessage(typed).that(Phone().ready().withTask("Morning").types("delete morning").types(typed).tasks).hasSize(1)
        }
    }

    @Test
    fun `a yes that is none of the plain ones starts something harmless and never deletes or sends`() {
        for (typed in listOf("go ahead", "why not", "sounds good", "почему бы нет", "точно", "k")) {
            assertWithMessage(typed).that(Phone().ready().withTask("Morning").types("delete morning").types(typed).tasks).hasSize(1)
            val streaks = Phone(Lab(listOf("Anna"))).ready().withMessages("Streaks", "Anna").quiet().types("is it time for streaks")
            assertWithMessage(typed).that(streaks.heard.last()).startsWith("DID_YOU_MEAN")
            assertWithMessage(typed).that(streaks.types(typed).todo).isEmpty()
            assertThat(streaks.types("yes").todo).hasSize(1)
        }
        assertThat(Phone().ready().withTask("Morning").types("rename morning to gym").types("go ahead").tasks.single().name).isEqualTo("gym")
    }

    @Test
    fun `whether it did what he wanted is answered in any words`() {
        fun asked() = Phone().ready().withTask("Morning").pressesTask("Morning").runs().quiet()
        for (good in listOf("yes it worked", "yep all good", "да всё получилось", "thanks")) assertWithMessage(good).that(asked().types(good).heard.last()).startsWith("SAVED")
        for (bad in listOf("no it didn't work", "нет, не туда нажал", "nope wrong button")) assertWithMessage(bad).that(asked().types(bad).heard).contains("WHICH")
        // A smile or a question is no answer, and the question stays.
        for (other in listOf("\uD83D\uDE42", "did you send it?", "...")) assertWithMessage(other).that(asked().types(other).heard.none { it.startsWith("SAVED") }).isTrue()
    }

    @Test
    fun `only the name of a task and words nobody knows start nothing`() {
        val p = Phone().ready().withTask("Morning").quiet().types("morning blah zzz")
        assertThat(p.todo).isEmpty()
        assertThat(p.heard.last()).isEqualTo("WHAT_WITH(Morning) [*RUN] [WHEN_WORD] [MORE]")
    }

    @Test
    fun `continue goes on where it stopped, and with nothing to go on it starts nothing`() {
        val p = Phone(Lab(listOf("Anna"))).ready().withMessages("Streaks", "Anna")
        assertThat(p.types("continue").todo).isEmpty()
        p.pressesTask("Streaks").runs(reason = StopReason.CALL) { it.kind == StepKind.TYPE }
        p.quiet().types("continue")
        assertWithMessage("${p.heard}").that(p.todo).isNotEmpty()
    }
}
