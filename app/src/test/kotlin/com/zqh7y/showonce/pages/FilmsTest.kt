package com.zqh7y.showonce.pages

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.look.Beat
import com.zqh7y.showonce.look.Sign
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** From steps to small screens. Nothing may be shown that the app doesn't remember. */
class FilmsTest {
    private val work = Samples.work(ru = false)

    private fun film(t: Task) = Films.of(t) { "line" }

    private fun press(id: String, name: String?, x: Float, y: Float, app: String = "a") =
        Step(id, StepKind.PRESS, Mark(app, role = Role.BUTTON, text = name, place = Place(x, y, x + 0.1f, y + 0.05f)))

    @Test
    fun `a new screen begins where the task came to one`() {
        val film = film(work)
        assertThat(film.screens.map { s -> s.spots.map { it.sign } })
            .containsExactly(listOf(Sign.OPEN, Sign.PRESS, Sign.ON), listOf(Sign.WRITE, Sign.PRESS)).inOrder()
        assertThat(film.beats).containsExactly(Beat(0, 0), Beat(0, 1), Beat(0, 2), Beat(1, 0), Beat(1, 1)).inOrder()
        assertThat(film.screens.last().spots.map { it.mine }).containsExactly(false, true).inOrder()
        assertThat(film.tiles.map { it.number }).isEqualTo(listOf(1, 2, 3, 4, 5))
    }

    @Test
    fun `what lay above is drawn above`() {
        val (press, switch) = film(work).screens.first().spots.drop(1)
        assertThat(checkNotNull(switch.slot)).isLessThan(checkNotNull(press.slot))
    }

    @Test
    fun `another app is another screen, and its name is only shown when it is known`() {
        val film = film(Task("t", "", listOf(press("1", "One", 0.1f, 0.5f), press("2", "Two", 0.1f, 0.5f, app = "b"))))
        assertThat(film.screens.map { it.app }).containsExactly("a", "b").inOrder()
        assertThat(film.screens.map { it.name }).containsExactly(null, null)
    }

    @Test
    fun `keys next to each other share a row, and the same key is drawn once`() {
        val film = film(Task("t", "", listOf(press("1", "7", 0.1f, 0.5f), press("2", "9", 0.7f, 0.5f), press("3", "7", 0.1f, 0.5f))))
        val spots = film.screens.single().spots
        assertThat(spots.map { it.numbers }).containsExactly(listOf(1, 3), listOf(2)).inOrder()
        assertThat(spots.map { it.slot }.distinct()).hasSize(1)
        assertThat(film.beats.last()).isEqualTo(Beat(0, 0))
    }

    @Test
    fun `more than fits goes on next to it`() {
        val film = film(Task("t", "", (1..7).map { Step("$it", StepKind.TYPE, Mark("a", role = Role.FIELD, place = Place(0f, 0.4f, 1f, 0.5f)), values = StepValues(text = "$it")) }))
        assertThat(film.screens.map { it.spots.size }).containsExactly(5, 2).inOrder()
        assertThat(film.beats).hasSize(7)
    }

    @Test
    fun `several people are one tile`() {
        val row = Step("1", StepKind.PICK_IN_LIST, group = "g")
        val text = Step("2", StepKind.TYPE, Mark("a", role = Role.FIELD, place = Place(0f, 0.8f, 1f, 0.9f)), values = StepValues(text = "hi"), group = "g")
        val people = listOf("Anna", "Ben").map { Member(it, marks = mapOf("1" to Mark("a", role = Role.BUTTON, text = it, place = Place(0f, 0.2f, 1f, 0.3f)))) }
        val film = film(Task("t", "", listOf(row, text), listOf(StepGroup("g", people))))
        assertThat(film.tiles.single().words).isEqualTo("Anna, Ben")
        assertThat(film.screens.single().spots.map { it.words }).containsExactly("Anna, Ben", "hi").inOrder()
    }

    @Test
    fun `a task that has changed since then is told in words`() {
        val told = Sentences.of(work)
        assertThat(Films.of(work, told) { "" }).isNotNull()
        assertThat(Films.of(work.copy(steps = work.steps.drop(1)), told) { "" }).isNull()
    }
}
