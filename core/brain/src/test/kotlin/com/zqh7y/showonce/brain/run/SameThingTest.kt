package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** The page is read once more. Which one is the button that was found on it before? */
class SameThingTest {
    private var inner = 0
    private var outer = 0

    /** A tile of a web page: a box that is pressed, and in it one of the same size with the same name. */
    private fun tiles(more: Boolean = false) = screen("com.tiles", title = "Tiles") {
        if (more) text("A new line at the top", box = Box(40, 100, 1040, 160))
        for ((k, name) in listOf("Slant", "Towers").withIndex()) {
            val box = Box(40 + k * 500, 300, 500 + k * 500, 700)
            val o = group(clickable = true, description = name, box = box) {
                val i = button(null, description = name, box = box)
                if (name == "Towers") inner = i
            }
            if (name == "Towers") outer = o
        }
    }

    @Test
    fun `the inner one of two tiles that look the same stays the inner one`() {
        val old = Look(tiles())
        val i = inner
        assertThat(SameThing.find(old, i, Look(tiles()))).isEqualTo(i)
        val now = Look(tiles(more = true))
        assertThat(inner).isNotEqualTo(i)
        assertThat(SameThing.find(old, i, now)).isEqualTo(inner)
    }

    @Test
    fun `the outer one stays the outer one`() {
        val old = Look(tiles())
        val o = outer
        val now = Look(tiles(more = true))
        assertThat(SameThing.find(old, o, now)).isEqualTo(outer)
    }
}
