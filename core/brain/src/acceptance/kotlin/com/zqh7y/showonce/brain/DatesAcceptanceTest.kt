package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import org.junit.Test

/** "Always today" in a calendar: the number is another one than in the show. */
class DatesAcceptanceTest : AcceptanceTest() {
    /**
     * December 2026 begins on a Tuesday, so the page also has the 30th of November and the first three days of January.
     * Those are grey. The test is about day [target].
     */
    private fun december(target: Int, closed: Set<Int> = emptySet(), days: IntRange = 1..31): Scene =
        scene(title = "Calendar") {
            text("December 2026", id = "month")
            var cell = -1
            list(id = "days", role = Role.GRID, box = Box(100, 500, 1066, 1150)) {
                (listOf(30) + (1..31) + (1..3)).forEachIndexed { i, day ->
                    val thisMonth = i in 1..31
                    if (thisMonth && day !in days) return@forEachIndexed
                    val box = Box(100 + i % 7 * 138, 500 + i / 7 * 130, 238 + i % 7 * 138, 630 + i / 7 * 130)
                    val free = thisMonth && day !in closed
                    val made = button("$day", id = "day", enabled = free, box = box)
                    if (thisMonth && day == target) cell = made
                }
            }
            maxOf(cell, 0)
        }

    /** The 24th was pressed during the show. */
    private fun today(day: Int) = december(target = 24).step(StepKind.PICK_DATE, StepValues(dateLabel = "$day"))

    @Test
    fun `today, not the day from the show`() {
        assertPresses(today(25), december(target = 25))
        assertPresses(today(7), december(target = 7))
    }

    @Test
    fun `the grey day with the same number belongs to another month`() {
        assertPresses(today(30), december(target = 30))
        assertPresses(today(1), december(target = 1))
        assertPresses(today(3), december(target = 3))
    }

    @Test
    fun `today is closed, and no other day will do`() =
        assertNeverPresses(today(25), december(target = 25, closed = setOf(25)).screen)

    @Test
    fun `a day that is only a part of other numbers`() {
        // The 2nd of January is there too, but it's grey.
        assertNeverPresses(today(2), december(target = 2, days = 12..31).screen)
    }
}
