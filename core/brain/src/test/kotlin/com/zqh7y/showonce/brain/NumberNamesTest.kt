package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/**
 * Numbers, dates, hours and prices change all the time, so usually they say nothing: "Chats (4)" is "Chats (7)" tomorrow.
 * Among things that differ in nothing else they are the name: the days of a calendar, the hours of a doctor.
 */
class NumberNamesTest {
    private val hash = WordHash("test")
    private val finder = Finder()

    private class Page(val screen: Screen, val nodes: Map<String, Int>) {
        operator fun get(name: String): Int = nodes.getValue(name)
    }

    private fun find(shown: Page, name: String, now: Page): Answer =
        finder.find(now.screen, Step("s1", StepKind.PRESS, MarkMaker.mark(shown.screen, shown[name], hash)), hash)

    private fun assertFound(a: Answer, now: Page, name: String) = assertThat((a as? Answer.Found)?.node).isEqualTo(now[name])

    private fun assertNotPressed(a: Answer) = assertThat(a).isNotInstanceOf(Answer.Found::class.java)

    // ---- Days --------------------------------------------------------------------------------------------------------

    private val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    /**
     * A month as a web page shows it: every day says its whole date. [first] is the place of the 1st in the first week.
     * This was a page of the practice app, and there the 14th of January was pressed instead of the 17th of December.
     */
    private fun month(
        name: String,
        days: Int,
        first: Int,
        ids: Boolean = true,
        down: Int = 0,
        says: (Int) -> String = { "$it $name, ${if (it % 5 == 4) "taken" else "free"}" },
    ): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.dates", title = "Booking") {
            button("Back", id = "back".takeIf { ids }, box = Box(8, 8, 104, 104))
            text("Choose a day", id = "title".takeIf { ids }, box = Box(128, 30, 688, 82))
            button("Previous month", id = "btn_previous".takeIf { ids }, box = Box(32, 136 + down, 128, 232 + down))
            text("$name 2026", id = "month_name".takeIf { ids }, box = Box(144, 158 + down, 576, 210 + down))
            button("Next month", id = "btn_next".takeIf { ids }, box = Box(592, 136 + down, 688, 232 + down))
            group(id = "month_grid".takeIf { ids }, box = Box(30, 256 + down, 700, 860 + down)) {
                for ((k, d) in weekdays.withIndex()) text(d, box = Box(32 + k * 94, 256 + down, 126 + k * 94, 292 + down))
                for (d in 1..days) {
                    val k = first + d - 1
                    val x = 32 + k % 7 * 94
                    val y = 314 + k / 7 * 112 + down
                    at["$d"] = button(says(d), id = "day_cell".takeIf { ids }, box = Box(x, y, x + 95, y + 90))
                }
            }
            text("${days - 6} free days, as of 25 December", id = "info".takeIf { ids }, box = Box(32, 874 + down, 688, 910 + down))
            button("Cancel", id = "btn_cancel".takeIf { ids }, box = Box(32, 1168, 352, 1264))
            button("Book", id = "btn_book".takeIf { ids }, enabled = false, box = Box(368, 1168, 688, 1264))
        }
        return Page(s, at)
    }

    private fun december(ids: Boolean = true, down: Int = 0) = month("December", 31, 2, ids, down)

    @Test
    fun `the day at the same place of the next month is another day`() {
        for (ids in listOf(true, false)) {
            val shown = december(ids)
            val now = month("January", 31, 5, ids)
            assertThat(now.screen.nodes[now["14"]].box).isEqualTo(shown.screen.nodes[shown["17"]].box)
            assertNotPressed(find(shown, "17", now))
        }
    }

    @Test
    fun `a day is found again wherever it stands`() {
        for (ids in listOf(true, false)) {
            val now = december(ids, down = 60)
            assertFound(find(december(ids), "17", now), now, "17")
        }
    }

    @Test
    fun `the weekday above the first week is not the name of a day`() {
        // Both months begin on the same weekday, so everything around the 1st is the same.
        assertNotPressed(find(december(), "1", month("June", 30, 2)))
        // And here the 2nd stands where the 1st was.
        assertNotPressed(find(december(), "1", month("March", 31, 1)))
        val same = december(down = 60)
        assertFound(find(december(), "1", same), same, "1")
    }

    @Test
    fun `dates in other words and other languages`() {
        val says = listOf<(String, Int) -> String>(
            { m, d -> "Thursday, $m $d, 2026" },
            { _, d -> "2026-12-%02d".format(d) },
            { _, d -> "$d.12.2026" },
        )
        for (say in says) {
            val shown = month("December", 31, 2) { say("December", it) }
            assertFound(find(shown, "17", shown), shown, "17")
            // Two days are gone, everything after them moved up.
            assertNotPressed(find(shown, "17", month("December", 16, 2) { say("December", if (it < 16) it else it + 3) }))
        }
        val shown = month("декабря", 31, 1)
        assertNotPressed(find(shown, "17", month("января", 31, 4)))
    }

    @Test
    fun `a week in a line`() {
        fun week(from: Int): Page {
            val at = HashMap<String, Int>()
            val s = screen("com.week", title = "Plan") {
                text("Your week", id = "title", box = Box(40, 100, 700, 160))
                for ((k, d) in weekdays.withIndex()) at[d] = button("$d ${from + k}", id = "day", box = Box(k * 150, 200, k * 150 + 140, 320))
                button("Add", id = "add", box = Box(40, 1700, 400, 1820))
            }
            return Page(s, at)
        }
        val shown = week(13)
        assertFound(find(shown, "Mon", shown), shown, "Mon")
        assertNotPressed(find(shown, "Mon", week(20)))
    }

    // ---- Hours and amounts -------------------------------------------------------------------------------------------

    private fun choices(title: String, vararg says: String, ids: Boolean = true): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.slots", title = title) {
            text(title, id = "title".takeIf { ids }, box = Box(40, 100, 700, 160))
            for ((k, t) in says.withIndex()) {
                val x = 40 + k % 3 * 330
                val y = 300 + k / 3 * 150
                at[t] = button(t, id = "choice".takeIf { ids }, box = Box(x, y, x + 300, y + 120))
            }
            button("Next", id = "next".takeIf { ids }, box = Box(40, 1700, 400, 1820))
        }
        return Page(s, at)
    }

    @Test
    fun `half past eleven is not a quarter past eleven`() {
        for (ids in listOf(true, false)) {
            val shown = choices("Choose an hour", "10:00", "10:45", "11:30", "12:15", ids = ids)
            assertFound(find(shown, "11:30", shown), shown, "11:30")
            assertNotPressed(find(shown, "11:30", choices("Choose an hour", "9:45", "10:30", "11:15", "12:00", ids = ids)))
        }
    }

    @Test
    fun `fifty percent is not eighty percent`() {
        val shown = choices("How bright?", "20 %", "50 %", "80 %")
        assertFound(find(shown, "50 %", shown), shown, "50 %")
        assertNotPressed(find(shown, "50 %", choices("How bright?", "50 % more", "80 %", "100 %")))
    }

    @Test
    fun `prices are never pressed`() {
        val shown = choices("How much?", "20 ₪", "50 ₪", "100 ₪")
        assertNotPressed(find(shown, "50 ₪", shown))
    }

    @Test
    fun `a number behind the words`() {
        val shown = choices("Which list?", "List (1)", "List (2)", "List (3)")
        assertFound(find(shown, "List (2)", shown), shown, "List (2)")
        assertNotPressed(find(shown, "List (2)", choices("Which list?", "List (1)", "List (3)", "List (4)")))
    }

    // ---- Equal buttons, and only a number next to them ---------------------------------------------------------------

    private fun lessons(vararg dates: String): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.lessons", title = "Lessons") {
            button("Back", box = Box(8, 8, 104, 104))
            text("My lessons", box = Box(128, 30, 688, 82))
            for ((k, d) in dates.withIndex()) {
                val y = 200 + k * 200
                text(d, box = Box(40, y + 20, 400, y + 80))
                at[d] = button("Details", box = Box(700, y, 1040, y + 110))
            }
            button("New lesson", box = Box(40, 1700, 400, 1820))
        }
        return Page(s, at)
    }

    @Test
    fun `the lesson at the same place is another lesson next week`() {
        val shown = lessons("17 December", "10 December", "3 December")
        assertFound(find(shown, "10 December", shown), shown, "10 December")
        assertNotPressed(find(shown, "17 December", lessons("24 December", "17 December", "10 December")))
        assertNotPressed(find(shown, "3 December", lessons("24 December", "17 December", "10 December")))
    }

    // ---- Numbers that only count -------------------------------------------------------------------------------------

    @Test
    fun `a counter on the only button of its kind says nothing`() {
        fun page(chats: Int, calls: Int): Page {
            val at = HashMap<String, Int>()
            val s = screen("com.tabs", title = "Home") {
                text("Home", id = "title", box = Box(40, 100, 700, 160))
                at["chats"] = button("Chats ($chats)", id = "tab", box = Box(0, 1800, 500, 1920))
                at["calls"] = button("Calls ($calls)", id = "tab", box = Box(520, 1800, 1080, 1920))
            }
            return Page(s, at)
        }
        val now = page(7, 1)
        assertFound(find(page(4, 2), "chats", now), now, "chats")
    }

    @Test
    fun `one button with today's date is the same button tomorrow`() {
        fun page(date: String): Page {
            val at = HashMap<String, Int>()
            val s = screen("com.form", title = "Trip") {
                text("When?", id = "title", box = Box(40, 100, 700, 160))
                at["date"] = button(date, id = "date", box = Box(40, 300, 700, 420))
                button("Next", id = "next", box = Box(40, 1700, 400, 1820))
            }
            return Page(s, at)
        }
        val now = page("Friday, 18 December")
        assertFound(find(page("Thursday, 17 December"), "date", now), now, "date")
    }

    @Test
    fun `in the card of Anna the number may be another one`() {
        fun page(vararg cards: Pair<String, String>): Page {
            val at = HashMap<String, Int>()
            val s = screen("com.feed", title = "News") {
                text("News", id = "title", box = Box(40, 100, 700, 160))
                for ((k, c) in cards.withIndex()) {
                    val y = 200 + k * 500
                    group(id = "card", box = Box(0, y, 1080, y + 480)) {
                        text(c.first, id = "author", box = Box(40, y + 10, 500, y + 70))
                        text("Look at this", id = "words", box = Box(40, y + 90, 500, y + 150))
                        at[c.first] = button(c.second, id = "answers", box = Box(40, y + 340, 400, y + 460))
                    }
                }
            }
            return Page(s, at)
        }
        val shown = page("Anna" to "12 comments", "Ben" to "340 comments", "Lea" to "3 comments")
        val now = page("Ben" to "355 comments", "Lea" to "12 comments", "Anna" to "15 comments")
        assertFound(find(shown, "Anna", now), now, "Anna")
        assertNotPressed(find(shown, "Anna", page("Ben" to "355 comments", "Lea" to "12 comments")))
    }
}
