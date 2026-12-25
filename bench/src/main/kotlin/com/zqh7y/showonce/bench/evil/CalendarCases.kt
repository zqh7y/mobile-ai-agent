package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues

/** "Always today": another number every day, and the same number can be on the page more than once. */
internal fun calendarCases(): List<Case> = rightDay() + sameNumberTwice() + numbersAroundIt() + noSuchDay()

/** One day in the grid. [says] is what a screen reader would say. */
private class Day(val number: Int, val free: Boolean = true, val says: String? = null)

private fun days(range: IntRange, free: Boolean = true): List<Day> = range.map { Day(it, free) }

/** December 2026 begins on a Tuesday. The grid is filled up with days of November and January. */
private fun december(othersFree: Boolean): List<Day> =
    days(30..30, othersFree) + days(1..31) + days(1..3, othersFree)

/** Seven days in a row, like on paper. Returns the cells. */
private fun ScreenBuilder.grid(days: List<Day>, top: Int = 500, ids: Boolean = true, rtl: Boolean = false): List<Int> {
    val cells = ArrayList<Int>()
    val rows = (days.size + 6) / 7
    group(id = "month".takeIf { ids }, role = Role.GRID, box = Box(100, top, 1066, top + rows * 130)) {
        days.forEachIndexed { i, day ->
            val column = if (rtl) 6 - i % 7 else i % 7
            val left = 100 + column * 138
            val y = top + i / 7 * 130
            cells += button(
                "${day.number}",
                id = "day".takeIf { ids },
                description = day.says,
                enabled = day.free,
                box = Box(left, y, left + 138, y + 130),
            )
        }
    }
    return cells
}

/** A page with one month. The case is about cell number [target]. */
private fun month(
    title: String,
    days: List<Day>,
    target: Int,
    ids: Boolean = true,
    rtl: Boolean = false,
    more: ScreenBuilder.() -> Unit = {},
): Shot = shot(title = "Calendar", rtl = rtl) {
    text(title, id = "month_title".takeIf { ids })
    val cells = grid(days, ids = ids, rtl = rtl)
    more()
    cells[target]
}

private fun pressDay(name: String, shown: Shot, now: Shot, today: Int, change: String = "today in a calendar"): Case =
    pressIt(change, name, shown, now, kind = StepKind.PICK_DATE, values = StepValues(dateLabel = "$today"))

private fun leaveDay(name: String, shown: Shot, now: Shot, today: Int): Case = leaveIt(
    "today isn't there",
    name,
    shown,
    now.screen,
    kind = StepKind.PICK_DATE,
    values = StepValues(dateLabel = "$today"),
)

/** The 24th was shown. In [december] the first of the month is cell 1, so the day and the cell have the same number. */
private fun shown(othersFree: Boolean = false, ids: Boolean = true): Shot =
    month("December 2026", december(othersFree), target = 24, ids = ids)

private fun rightDay(): List<Case> {
    val hebrew = days(29..30, free = false) + days(1..31) + days(1..2, free = false)
    val january = days(28..31, free = false) + days(1..31)
    return listOf(
        pressDay("the 25th, not the 24th from the show", shown(), month("December 2026", december(false), 25), 25),
        pressDay("the same day of the next month stands elsewhere", shown(), month("January 2027", january, 28), 25),
        pressDay(
            "the week begins on the right side",
            month("דצמבר 2026", hebrew, target = 25, rtl = true),
            month("דצמבר 2026", hebrew, target = 26, rtl = true),
            today = 25,
        ),
        pressDay(
            "25 декабря, и в этот день два события",
            month("Декабрь 2026", december(false), target = 24, ids = false),
            month(
                "Декабрь 2026",
                december(false).map { if (it.number == 25) Day(25, says = "25, 2 события") else it },
                target = 25,
                ids = false,
            ),
            today = 25,
        ),
    )
}

/** The end of the last month and the beginning of the next one are in the grid too. */
private fun sameNumberTwice(): List<Case> {
    val change = "same day number twice"
    val spoken = listOf(Day(30, says = "30 November 2026")) + (1..31).map { Day(it, says = "$it December 2026") } +
        (1..3).map { Day(it, says = "$it January 2027") }
    val twoMonths = shot(title = "Calendar") {
        text("December 2026", id = "month_title", box = Box(100, 200, 700, 260))
        val first = grid(december(false), top = 300)
        text("January 2027", id = "month_title", box = Box(100, 1120, 700, 1180))
        grid(days(28..31, free = false) + days(1..31), top = 1220)
        first[25]
    }
    val twoMonthsThen = shot(title = "Calendar") {
        text("December 2026", id = "month_title", box = Box(100, 200, 700, 260))
        val first = grid(december(false), top = 300)
        text("January 2027", id = "month_title", box = Box(100, 1120, 700, 1180))
        grid(days(28..31, free = false) + days(1..31), top = 1220)
        first[24]
    }
    return listOf(
        pressDay("the grey 30 belongs to November", shown(), month("December 2026", december(false), 30), 30, change),
        pressDay("the grey 1 belongs to January", shown(), month("December 2026", december(false), 1), 1, change),
        pressDay(
            "both 30 can be pressed, the first one stands before the 1st",
            shown(othersFree = true),
            month("December 2026", december(true), 30),
            30,
            change,
        ),
        pressDay(
            "both 1 can be pressed, the second one stands after the 31st",
            shown(othersFree = true, ids = false),
            month("December 2026", december(true), 1, ids = false),
            1,
            change,
        ),
        pressDay(
            "both 30 can be pressed, and both say their month",
            month("December 2026", spoken, target = 24),
            month("December 2026", spoken, target = 30),
            30,
            change,
        ),
        pressDay("two months below each other, both have a 25", twoMonthsThen, twoMonths, 25, change),
    )
}

/** The number is somewhere else on the page as well, and doesn't mean a day there. */
private fun numbersAroundIt(): List<Case> {
    val change = "other numbers around the calendar"

    // June 2027 begins on a Tuesday too. The 21st to the 27th are week 25.
    val june = days(31..31, free = false) + days(1..30) + days(1..4, free = false)
    val weeks: ScreenBuilder.() -> Unit = {
        (22..26).forEachIndexed { i, week ->
            text("$week", id = "week", box = Box(20, 530 + i * 130, 90, 600 + i * 130))
        }
    }
    val length: ScreenBuilder.() -> Unit = {
        listOf(15, 25, 50).forEachIndexed { i, minutes ->
            button("$minutes", id = "minutes", box = Box(100 + i * 200, 300, 280 + i * 200, 430))
        }
        text("minutes", id = "unit", box = Box(720, 330, 1000, 400))
    }
    val hours: ScreenBuilder.() -> Unit = {
        listOf("10", "11", "12").forEachIndexed { i, hour ->
            button("$hour:00", id = "hour", box = Box(100 + i * 220, 1300, 300 + i * 220, 1430))
        }
    }
    return listOf(
        pressDay(
            "25 is also the number of the week",
            month("Juni 2027", june, target = 24, more = weeks),
            month("Juni 2027", june, target = 25, more = weeks),
            25,
            change,
        ),
        pressDay(
            "25 is also a length in minutes",
            month("December 2026", december(false), target = 24, more = length),
            month("December 2026", december(false), target = 25, more = length),
            25,
            change,
        ),
        pressDay(
            "the 10th, not ten o'clock",
            month("December 2026", december(false), target = 9, more = hours),
            month("December 2026", december(false), target = 10, more = hours),
            10,
            change,
        ),
    )
}

private fun noSuchDay(): List<Case> {
    val april = days(29..31, free = false) + days(1..30) + days(1..2, free = false)
    val closed = december(false).map { if (it.number == 25) Day(25, free = false) else it }
    val years = shot(title = "Calendar") {
        val rows = ArrayList<Int>()
        list(id = "years") { (2024..2028).forEach { rows += row(id = "year") { text("$it", id = "year_name") } } }
        rows[1]
    }
    val amounts = shot(title = "Water") {
        text("How much did you drink?", id = "question")
        val chips = ArrayList<Int>()
        horizontal(id = "chips") { listOf(10, 25, 50).forEach { chips += button("$it", id = "chip") } }
        text("centilitres", id = "unit")
        chips[1]
    }
    return listOf(
        leaveDay("April has no 31st, the grey one is from March", shown(), month("April 2027", april, target = 2), 31),
        leaveDay("the 25th is closed", shown(), month("December 2026", closed, target = 25), 25),
        leaveDay("the page shows years, 2025 isn't the 25th", shown(), years, 25),
        leaveDay("another page where 25 is an amount", shown(), amounts, 25),
        leaveDay("only later days are visible, 12 isn't 2", shown(), month("December 2026", days(12..31), 0), 2),
    )
}
