package com.zqh7y.showonce.service.over

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import org.junit.Test

/** Where the bubble goes, as plain numbers. */
class BubblePlaceTest {
    private val room = Box(0, 50, 720, 1_200)
    private val home = Box(260, 66, 460, 162)

    private fun near(at: Box = home, must: List<Box> = emptyList(), wanted: List<Box> = emptyList(), room: Box = this.room) =
        DotPlace.near(home, at, room, must, wanted.map { Wanted(it, soft = false) }, air = 16)

    @Test
    fun `it stays where nothing is below it`() {
        val his = Box(400, 700, 600, 796)
        assertThat(near(at = his)).isEqualTo(his)
        assertThat(near(at = his, must = listOf(home), wanted = listOf(Box(0, 1_000, 720, 1_100)))).isEqualTo(his)
    }

    @Test
    fun `it goes home when that is free, and near home when it isn't`() {
        val send = Box(400, 700, 600, 796)
        assertThat(near(at = send, must = listOf(send))).isEqualTo(home)
        val to = near(at = send, must = listOf(send, home))
        assertThat(to.intersect(home)).isNull()
        assertThat(to.intersect(send)).isNull()
        assertThat(to.top).isLessThan(300)
    }

    @Test
    fun `what must stay free counts more than any button`() {
        val field = Box(0, 50, 720, 600)
        val buttons = Box(0, 600, 720, 1_200)
        val to = near(must = listOf(field), wanted = listOf(buttons))
        assertThat(to.intersect(field)).isNull()
        assertThat(room.contains(to)).isTrue()
    }

    @Test
    fun `it is always inside of the room, also above a keyboard`() {
        val small = Box(0, 50, 720, 400)
        for (at in listOf(Box(-500, -500, -300, -404), Box(2_000, 2_000, 2_200, 2_096), Box(300, 390, 500, 486))) {
            assertThat(small.contains(near(at = at, room = small))).isTrue()
        }
    }
}
