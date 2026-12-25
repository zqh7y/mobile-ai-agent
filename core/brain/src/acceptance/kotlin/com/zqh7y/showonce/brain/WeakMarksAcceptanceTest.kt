package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import org.junit.Test

/**
 * A button about which nearly nothing is known: no word, no description, no id, no text anywhere near (7.3, point 6).
 * Only its place is left, so everything else has to fit.
 */
class WeakMarksAcceptanceTest : AcceptanceTest() {
    private val cameraIds = listOf("flash", "timer", "flip", "gallery", "grid")

    /** The round button at the bottom has no name. The small ones at the top only have ids. */
    private fun camera(x: Int = 440, y: Int = 1950, ids: List<String> = cameraIds): Scene =
        scene("com.example.camera") {
            ids.forEachIndexed { i, id -> icon(id = id, box = Box(40 + i * 200, 100, 160 + i * 200, 220)) }
            icon(box = Box(x, y, x + 200, y + 200))
        }

    @Test
    fun `same screen, same place`() = assertPresses(camera().step(), camera())

    @Test
    fun `moved by less than three percent`() = assertPresses(camera().step(), camera(x = 450, y = 1970))

    @Test
    fun `moved by more than three percent, so ask`() =
        assertAnswers<Answer.Unsure>(camera().step(), camera(y = 1700).screen)

    @Test
    fun `same place, but the screen is another one or half of it is`() {
        val drawing = camera(ids = listOf("pen", "brush", "eraser", "layers", "undo"))
        assertNeverPresses(camera().step(), drawing.screen)
        val otherHalf = camera(ids = listOf("flash", "timer", "flip", "frames", "sound", "filters"))
        assertNeverPresses(camera().step(), otherHalf.screen)
    }
}
