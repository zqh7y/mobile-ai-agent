package com.zqh7y.showonce.service.over

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import org.junit.Test

/** The free place for a window of any size with a home at the top in the middle. All numbers are dp here. */
class NearHomeTest {
    private val room = Box(0, 24, 320, 545)

    private fun home(wide: Int, high: Int, r: Box = room) = Box(r.centerX - wide / 2, r.top + 8, r.centerX - wide / 2 + wide, r.top + 8 + high)

    private fun button(b: Box) = Wanted(b, soft = false)

    private fun place(home: Box, vararg wanted: Box, at: Box = home, must: List<Box> = emptyList(), r: Box = room): Box {
        val to = DotPlace.near(home, at, r, must, wanted.map(::button), AIR)
        assertWithMessage("$to in $r").that(r.contains(to)).isTrue()
        assertThat(to.width to to.height).isEqualTo(home.width to home.height)
        return to
    }

    @Test
    fun `it stays home when nothing is there, and where he put it`() {
        val home = home(186, 48)
        assertThat(place(home)).isEqualTo(home)
        val his = Box(20, 300, 206, 348)
        assertThat(place(home, home, at = his)).isEqualTo(his)
        // Now something is under it, and home is free.
        assertThat(place(home, Box(100, 310, 150, 340), at = his)).isEqualTo(home)
    }

    @Test
    fun `it goes just below a toolbar, whatever its size`() {
        for ((wide, high) in listOf(186 to 48, 280 to 160, 320 to 240, 56 to 56)) {
            val bar = listOf(Box(4, 28, 52, 76), Box(60, 28, 260, 76), Box(268, 28, 316, 76))
            val to = place(home(wide, high), *bar.toTypedArray())
            for (b in bar) assertWithMessage("$wide x $high at $to on $b").that(to.intersect(b)).isNull()
            assertThat(to.top).isIn(76..(76 + 2 * AIR + 1))
        }
    }

    @Test
    fun `above the keyboard it leaves the field and Send free`() {
        val r = Box(0, 24, 320, 263)
        val field = Box(72, 203, 228, 251)
        val send = Box(236, 203, 304, 251)
        val home = home(186, 48, r)
        val low = Box(67, 210, 253, 258)
        assertThat(place(home, field, send, at = low, r = r)).isEqualTo(home)
    }

    @Test
    fun `in landscape it finds room beside something`() {
        val r = Box(0, 24, 569, 130)
        val to = place(home(186, 48, r), Box(150, 24, 420, 130), at = home(186, 48, r), r = Box(0, 24, 700, 130))
        assertThat(to.left).isAtLeast(420)
    }

    @Test
    fun `what a question is about is more important than other buttons`() {
        val rows = (0 until 11).map { Box(0, 24 + it * 48, 320, minOf(545, 72 + it * 48)) }
        val about = Box(0, 24, 320, 216)
        val to = place(home(280, 160), *rows.toTypedArray(), must = listOf(about))
        assertThat(to.intersect(about)).isNull()
    }

    @Test
    fun `when moving helps nobody it stays`() {
        val his = Box(20, 300, 206, 348)
        assertThat(place(home(186, 48), room, at = his)).isEqualTo(his)
    }

    /** Big letters: it is higher than what the keyboard leaves. It must not break. */
    @Test
    fun `it may be bigger than the room`() {
        val to = DotPlace.near(Box(0, 24, 320, 424), Box(0, 24, 320, 424), Box(0, 24, 320, 200), emptyList(), listOf(button(Box(0, 30, 50, 60))), AIR)
        assertThat(to.top).isEqualTo(24)
    }

    private companion object {
        const val AIR = 8
    }
}
