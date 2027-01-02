package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** One thing on the page has the very name from the show, and something beside it only looks like a second one. */
class OneNameTest {
    private val hash = WordHash("one")

    private fun step(s: Screen, i: Int) = Step("s1", StepKind.PRESS, MarkMaker.mark(s, i, hash))

    private fun Screen.named(name: String) = nodes.indices.first { nodes[it].clickable && Look(this).face(it).name == name }

    private fun found(task: Step, today: Screen): Int? = (Finder().find(Look(today), task, hash) as? Answer.Found)?.node

    /** In the show the frame around a tile took its name from it. Today it says nothing. */
    private fun tiles(framed: Boolean) = screen("com.games", title = "Games") {
        text("Games", id = "head", box = Box(0, 100, 1_080, 240))
        listOf("Slant", "Notan", "Akari", "Balance").forEachIndexed { k, name ->
            val box = Box(k % 2 * 540, 300 + k / 2 * 600, k % 2 * 540 + 540, 900 + k / 2 * 600)
            group(clickable = framed, box = box) { button(name, id = null, box = box) }
        }
    }

    @Test
    fun `the frame around a tile is no second tile`() {
        val shown = tiles(framed = true)
        val tile = shown.nodes.indices.last { Look(shown).face(it).name == "Akari" && shown.nodes[it].role == Role.BUTTON }
        val today = tiles(framed = false)
        assertThat(found(step(shown, tile), today)).isEqualTo(today.named("Akari"))
    }

    private fun spans(by: Int, vararg names: String) = screen("com.fridge", title = "New item") {
        text("New item", id = "head", box = Box(0, 100, 1_080, 240))
        text("Shelf life", id = "life", box = Box(84, 1_600, 500, 1_700))
        names.forEachIndexed { k, name -> button(name, id = null, box = Box(84 + k * 200 - by, 1_970, 260 + k * 200 - by, 2_100)) }
    }

    @Test
    fun `six months are not three months`() {
        val shown = spans(0, "30 d", "3 mo", "6 mo", "1 y")
        val task = step(shown, shown.named("6 mo"))
        val moved = spans(70, "30 d", "3 mo", "6 mo", "1 y")
        assertThat(found(task, moved)).isEqualTo(moved.named("6 mo"))
        // Six are gone, and three aren't pressed in their place.
        assertThat(found(task, spans(0, "30 d", "3 mo", "1 y"))).isNull()
    }
}
