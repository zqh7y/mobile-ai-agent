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

    /** Cards to choose a look from: each shows the same sample, and the name stands below it. */
    @Test
    fun `a sample letter is not the name of a card`() {
        val page = screen("com.cards", title = "Looks") {
            listOf("Emerald", "Midnight", "Violet", "Rouge").forEachIndexed { k, name ->
                val box = Box(50 + k % 2 * 500, 300 + k / 2 * 430, 520 + k % 2 * 500, 690 + k / 2 * 430)
                group(clickable = true, box = box) {
                    text("A", box = Box(box.left + 180, box.top + 120, box.left + 204, box.top + 180))
                    text("K", box = Box(box.left + 250, box.top + 120, box.left + 274, box.top + 180))
                    text(name, box = Box(box.left + 150, box.top + 300, box.left + 350, box.top + 360))
                }
            }
        }
        val card = page.nodes.indices.filter { page.nodes[it].clickable }[1]
        assertThat(Look(page).rowName(card)?.let { page.nodes[it].text }).isEqualTo("Midnight")
        assertThat(found(step(page, card), page)).isEqualTo(card)
    }

    private fun home(days: List<String>, top: Int, daily: String) = screen("com.cube", title = "Cube") {
        days.forEachIndexed { k, name -> text(name, box = Box(50, 200 + k * 90, 900, 270 + k * 90)) }
        button(daily, id = null, box = Box(50, top, 1_030, top + 210))
        button("Weekly challenge, earns a streak freeze", id = null, box = Box(50, top + 250, 1_030, top + 400))
    }

    @Test
    fun `a long name that is there once is enough on a page that changed`() {
        val shown = home(listOf("Level 1", "Next size", "Easy", "Today", "No streak"), 1_200, "Daily cube, one cube for everyone")
        val task = step(shown, shown.named("Daily cube, one cube for everyone"))
        val later = home(listOf("Level 9", "New badge", "Timer", "Offline"), 1_900, "Daily cube, one cube for everyone")
        assertThat(found(task, later)).isEqualTo(later.named("Daily cube, one cube for everyone"))
        assertThat(found(task, home(listOf("Level 9", "New badge"), 700, "Daily cube, one cube for friends"))).isNull()
    }
}
