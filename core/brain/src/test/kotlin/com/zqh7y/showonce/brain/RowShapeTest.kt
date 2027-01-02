package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.screen
import org.junit.Test

class RowShapeTest {
    private val strip = Box(0, 760, 1_080, 900)

    private fun page(chip: Box) = Look(
        screen("com.notes", title = "Notes") {
            horizontal(id = null, box = strip) {
                button("All", id = "a", box = Box(40, 760, 300, 900))
                node(Node(role = Role.BUTTON, clickable = true, text = "Text", box = chip))
            }
        }.let { s -> s.copy(nodes = s.nodes.map { if (it.box == strip) it.copy(scrollable = true) else it }) },
    )

    private fun fits(was: Place, chip: Box): Boolean = page(chip).let { l -> RowShape.fits(l, was, l.screen.nodes.indexOfFirst { it.text == "Text" }) }

    @Test
    fun `a button that the edge of its strip cuts off is still the same one`() {
        val was = Place(0.8f, 760 / 2_400f, 1f, 900 / 2_400f)
        assertThat(fits(was, Box(1_050, 760, 1_080, 900))).isTrue()
        // Not at the edge, so it really is that narrow. Or it is much lower, or a whole row in the show.
        assertThat(fits(was, Box(700, 760, 730, 900))).isFalse()
        assertThat(fits(was, Box(1_050, 800, 1_080, 860))).isFalse()
        assertThat(fits(Place(0f, 760 / 2_400f, 1f, 900 / 2_400f), Box(1_050, 760, 1_080, 900))).isFalse()
    }
}
