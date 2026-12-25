package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Expected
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
import org.junit.Test

/** The name of a new task: the app and the most telling button. */
class NamingTest {
    private var ids = 0

    private fun step(kind: StepKind, text: String? = null, leads: Boolean = false, person: String? = null) = Step(
        id = "s${++ids}",
        kind = kind,
        mark = Mark("com.any", role = Role.BUTTON, text = text, row = RowMark(text, 1, 9).takeIf { kind == StepKind.PICK_IN_LIST }, place = Place(0f, 0f, 1f, 1f)),
        expected = Expected(newScreen = leads),
        person = person,
    )

    private fun open(app: String) = Step("s${++ids}", StepKind.OPEN_APP, values = StepValues(appPackage = "com.$app", appName = app))
    private fun name(vararg steps: Step, groups: List<StepGroup> = emptyList(), taken: List<String> = emptyList()) =
        Naming.suggest(Task("t1", "", steps.toList(), groups), taken)

    @Test
    fun `the app and what it was all about`() {
        assertThat(name(open("Wolt"), step(StepKind.PRESS, "Profile", leads = true), step(StepKind.PRESS, "Go online"))).isEqualTo("Wolt: go online")
        // Buttons that every app has say nothing, and neither do capitals that belong to a word.
        assertThat(name(open("Bank"), step(StepKind.PRESS, "SMS codes", leads = true), step(StepKind.PRESS, "OK"))).isEqualTo("Bank: SMS codes")
        assertThat(name(open("Notes"), step(StepKind.PRESS, "Готово"))).isEqualTo("Notes")
        // The button belongs to the app it is in.
        assertThat(name(open("Mail"), open("Clock"), step(StepKind.PRESS, "Early alarm"), open("Maps"))).isEqualTo("Clock: early alarm")
        assertThat(name(step(StepKind.PRESS, "go online"))).isEqualTo("Go online")
    }

    @Test
    fun `a person says more than any button`() {
        val one = arrayOf(open("Chat"), step(StepKind.PICK_IN_LIST, "Anna", leads = true), step(StepKind.TYPE, "Message", person = "Anna"), step(StepKind.PRESS, "Send"))
        assertThat(name(*one)).isEqualTo("Chat: Anna")
        val steps = arrayOf(open("Chat"), step(StepKind.PICK_IN_LIST, "Anna").copy(group = "g1"), step(StepKind.PRESS, "Send").copy(group = "g1"))
        fun group(vararg names: String) = listOf(StepGroup("g1", names.map { Member(it) }))
        assertThat(name(*steps, groups = group("Anna", "Ben"))).isEqualTo("Chat: Anna, Ben")
        assertThat(name(*steps, groups = group("Alexandra", "Benjamin", "Christopher", "Dan"))).isEqualTo("Chat: Alexandra, Benjamin +2")
        // Somebody with a very long name is still in it.
        assertThat(name(*steps, groups = group("A person with a really long name indeed"))).startsWith("Chat: A person")
    }

    @Test
    fun `every name only once`() {
        val steps = arrayOf(open("Wolt"), step(StepKind.PRESS, "Go online"))
        assertThat(name(*steps, taken = listOf("wolt: Go Online"))).isEqualTo("Wolt: go online 2")
        assertThat(name(*steps, taken = listOf("Wolt: go online", "Wolt: go online 2"))).isEqualTo("Wolt: go online 3")
        // Nothing has a name at all.
        assertThat(name(step(StepKind.SWIPE))).isEqualTo("#1")
        assertThat(name(step(StepKind.SWIPE), taken = listOf("#1", "#2"))).isEqualTo("#3")
    }

    @Test
    fun `quotes and spaces don't belong to a typed name`() {
        for (typed in listOf("Morning", " Morning ", "\"Morning\"", "«Morning»", "“ Morning ”", "Morning\n")) assertWithMessage(typed).that(Naming.tidy(typed)).isEqualTo("Morning")
        assertThat(Naming.tidy("Good   morning")).isEqualTo("Good morning")
        assertThat(Naming.tidy("🔥 streaks 🔥")).isEqualTo("🔥 streaks 🔥")
        assertThat(Naming.tidy("\"\"")).isEmpty()
        assertThat(Naming.tidy("a".repeat(500)).length).isAtMost(60)
    }
}
