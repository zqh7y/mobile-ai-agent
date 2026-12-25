package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.StepKind

/**
 * Dates, hours and amounts change every day and usually say nothing. Among things that differ in nothing else they are the
 * name. A virtual phone pressed the 14th of January once, because it stood where the 17th of December had been.
 */
internal fun dateNameCases(): List<Case> = days() + hours() + besideNumbers() + onlyOne()

/** A month in which every day says its whole date, like many web pages do it. [first] is the weekday of the 1st, Sunday is 0. */
private fun month(
    title: String,
    days: Int,
    first: Int,
    target: Int,
    ids: Boolean = true,
    down: Int = 0,
    weekdays: List<String> = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"),
    says: (Int) -> String,
): Shot = shot(title = "Booking") {
    fun id(name: String) = name.takeIf { ids }
    button("Back", id = id("back"), box = Box(10, 10, 150, 150))
    text("Choose a day", id = id("title"), box = Box(190, 40, 1000, 120))
    button("Previous month", id = id("previous"), box = Box(40, 200 + down, 190, 350 + down))
    text(title, id = id("month_name"), box = Box(210, 230 + down, 870, 310 + down))
    button("Next month", id = id("next"), box = Box(890, 200 + down, 1040, 350 + down))
    var wanted = -1
    group(id = id("month_grid"), box = Box(48, 380 + down, 1035, 1300 + down)) {
        weekdays.forEachIndexed { k, d -> text(d, box = Box(48 + k * 141, 384 + down, 189 + k * 141, 438 + down)) }
        for (d in 1..days) {
            val k = first + d - 1
            val x = 48 + k % 7 * 141
            val y = 470 + k / 7 * 168 + down
            val cell = button(says(d), id = id("day_cell"), box = Box(x, y, x + 141, y + 135))
            if (d == target) wanted = cell
        }
    }
    button("Cancel", id = id("cancel"), box = Box(48, 1750, 520, 1890))
    button("Choose this day", id = id("choose"), enabled = false, box = Box(560, 1750, 1032, 1890))
    wanted
}

private fun december(target: Int, ids: Boolean = true, down: Int = 0) =
    month("December 2026", 31, 2, target, ids, down) { "$it December, ${if (it % 6 == 0) "taken" else "free"}" }

private fun days(): List<Case> {
    fun other(name: String, shown: Shot, now: Shot) = leaveIt("another day at the same place", name, shown, now.screen)
    fun same(name: String, shown: Shot, now: Shot) = pressIt("the same day somewhere else", name, shown, now)
    fun january(ids: Boolean = true) = month("January 2027", 31, 5, 14, ids) { "$it January, ${if (it % 6 == 0) "taken" else "free"}" }
    fun week(from: Int, target: Int, ids: Boolean) = shot(title = "Plan") {
        text("Your week", id = "title".takeIf { ids })
        var day = -1
        horizontal(id = "week".takeIf { ids }) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri").forEachIndexed { k, d ->
                button("$d ${from + k}", id = "day".takeIf { ids }).let { if (k == target) day = it }
            }
        }
        day
    }
    val ruWeek = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    return listOf(
        other("14 January stands where 17 December was", december(17), january()),
        other("the same page without ids", december(17, ids = false), january(ids = false)),
        other(
            "1 June stands under 'Tue' like 1 December",
            december(1),
            month("June 2027", 30, 2, 1) { "$it June, ${if (it % 6 == 0) "taken" else "free"}" },
        ),
        other(
            "«17 декабря, свободно» и «14 января, свободно»",
            month("Декабрь 2026", 31, 1, 17, weekdays = ruWeek) { "$it декабря, свободно" },
            month("Январь 2027", 31, 4, 14, weekdays = ruWeek) { "$it января, свободно" },
        ),
        other(
            "every day says 'Thursday, December 17, 2026'",
            month("December 2026", 31, 2, 17) { "Day, December $it, 2026" },
            month("January 2027", 31, 5, 14) { "Day, January $it, 2027" },
        ),
        other("'Mon 14' became 'Mon 21'", week(14, 0, ids = true), week(21, 0, ids = true)),
        other("'Thu 17' became 'Thu 24', no ids", week(14, 3, ids = false), week(21, 3, ids = false)),
        same("a line on top moved the whole month", december(17), december(17, down = 170)),
        same("the same without ids", december(9, ids = false), december(9, ids = false, down = 170)),
        other("the week begins with another day, and 'Mon 16' is not 'Wed 16'", week(14, 2, ids = true), week(16, 0, ids = true)),
    )
}

/** Things to choose from, three in a line. */
private fun choices(title: String, vararg says: String, target: Int, ids: Boolean = true): Shot = shot(title = title) {
    text(title, id = "heading".takeIf { ids }, box = Box(40, 220, 700, 290))
    val all = says.mapIndexed { k, t ->
        val x = 40 + k % 3 * 340
        val y = 400 + k / 3 * 180
        button(t, id = "choice".takeIf { ids }, box = Box(x, y, x + 310, y + 140))
    }
    button("Next", id = "next".takeIf { ids }, box = Box(40, 2100, 1040, 2240))
    all[target]
}

private fun hours(): List<Case> {
    fun other(name: String, shown: Shot, now: Shot) = leaveIt("another hour at the same place", name, shown, now.screen)
    fun same(name: String, shown: Shot, now: Shot) = pressIt("the same hour somewhere else", name, shown, now)
    val shown = choices("Choose an hour", "10:00", "10:45", "11:30", "12:15", "13:00", target = 2)
    return listOf(
        other("11:15 stands where 11:30 was", shown, choices("Choose an hour", "9:45", "10:30", "11:15", "12:00", "12:45", target = 2)),
        other(
            "the same without ids",
            choices("Choose an hour", "10:00", "10:45", "11:30", target = 1, ids = false),
            choices("Choose an hour", "10:15", "11:00", "11:45", target = 1, ids = false),
        ),
        other(
            "half past eleven at night",
            choices("Choose an hour", "10:30 AM", "11:00 AM", "11:30 AM", target = 2),
            choices("Choose an hour", "10:30 PM", "11:00 PM", "11:30 PM", target = 2),
        ),
        other(
            "the bus at 14:05 is gone, the next one stands there",
            choices("To Riga", "14:05 to Riga", "14:35 to Riga", "15:05 to Riga", target = 0),
            choices("To Riga", "14:35 to Riga", "15:05 to Riga", "15:35 to Riga", target = 0),
        ),
        other("80 % stands where 50 % was", choices("How bright?", "20 %", "50 %", "80 %", target = 1), choices("How bright?", "50 % and up", "80 %", "100 %", target = 1)),
        same("11:30 is the first one today", shown, choices("Choose an hour", "11:30", "12:15", "13:00", target = 0)),
        same(
            "14:35 moved to the top",
            choices("To Riga", "14:05 to Riga", "14:35 to Riga", "15:05 to Riga", target = 1),
            choices("To Riga", "14:35 to Riga", "15:05 to Riga", "15:35 to Riga", target = 0),
        ),
    )
}

/** Equal buttons, and nothing but a number or a date next to each of them. */
private fun besideNumbers(): List<Case> {
    fun page(vararg says: String, target: Int) = shot(title = "My lessons") {
        text("My lessons", box = Box(40, 100, 700, 170))
        val all = says.mapIndexed { k, t ->
            val y = 300 + k * 220
            text(t, box = Box(40, y + 30, 500, y + 90))
            button("Details", box = Box(740, y, 1040, y + 120))
        }
        button("New lesson", box = Box(40, 2100, 1040, 2240))
        all[target]
    }

    fun rows(vararg dates: String, target: Int) = shot(title = "Lessons") {
        text("Lessons", id = "title")
        lines(dates.map { Line("Piano lesson", it, time = "") })[target]
    }

    fun cards(vararg who: Pair<String, String>, target: Int) = shot(title = "News") {
        text("News", id = "title", box = Box(40, 100, 700, 170))
        val all = who.mapIndexed { k, (name, count) ->
            val y = 200 + k * 520
            var answers = -1
            group(id = "card", box = Box(0, y, WIDTH, y + 500)) {
                text(name, id = "author", box = Box(40, y + 10, 500, y + 80))
                text("Look at this", id = "words", box = Box(40, y + 100, 700, y + 170))
                answers = button(count, id = "answers", box = Box(40, y + 350, 460, y + 480))
            }
            answers
        }
        all[target]
    }
    return listOf(
        leaveIt(
            "only a number next to it",
            "'Details' next to 17 December, and next week it stands next to 24 December",
            page("17 December", "10 December", "3 December", target = 0),
            page("24 December", "17 December", "10 December", target = 0).screen,
        ),
        leaveIt(
            "only a number next to it",
            "three rows called 'Piano lesson', each with another date",
            rows("17 December", "10 December", "3 December", target = 1),
            rows("24 December", "17 December", "10 December", target = 1).screen,
            kind = StepKind.PICK_IN_LIST,
        ),
        pressIt(
            "only a number next to it",
            "nothing at all has changed",
            page("17 December", "10 December", "3 December", target = 1),
            page("17 December", "10 December", "3 December", target = 1),
        ),
        pressIt(
            "the name says whose number it is",
            "'12 comments' became '15 comments', and now Lea has 12",
            cards("Anna" to "12 comments", "Ben" to "340 comments", "Lea" to "3 comments", target = 0),
            cards("Ben" to "355 comments", "Lea" to "12 comments", "Anna" to "15 comments", target = 2),
        ),
        leaveIt(
            "the name says whose number it is",
            "Anna is gone, and Lea has as many comments as Anna had",
            cards("Anna" to "12 comments", "Ben" to "340 comments", "Lea" to "3 comments", target = 0),
            cards("Lea" to "12 comments", "Ben" to "355 comments", target = 0).screen,
        ),
    )
}

/** Only one thing on the page has a date or an hour. Then it is the same thing tomorrow. */
private fun onlyOne(): List<Case> {
    fun form(date: String, hour: String, target: Int, ids: Boolean = true) = shot(title = "Trip") {
        text("When?", id = "title".takeIf { ids }, box = Box(40, 100, 700, 170))
        val day = button(date, id = "date".takeIf { ids }, box = Box(40, 300, 1040, 440))
        val time = button(hour, id = "time".takeIf { ids }, box = Box(40, 480, 1040, 620))
        button("Next", id = "next".takeIf { ids }, box = Box(40, 2100, 1040, 2240))
        if (target == 0) day else time
    }
    fun same(name: String, shown: Shot, now: Shot) = pressIt("the only date on the page", name, shown, now)
    return listOf(
        same("'Thursday, 17 December' is a Friday tomorrow", form("Thursday, 17 December", "at 8:00", 0), form("Friday, 18 December", "at 8:15", 0)),
        same("'at 8:00' became 'at 9:30'", form("Thursday, 17 December", "at 8:00", 1), form("Friday, 18 December", "at 9:30", 1)),
        same("«чт, 17 дек.» стало «пт, 18 дек.»", form("чт, 17 дек.", "в 8:00", 0), form("пт, 18 дек.", "в 8:15", 0)),
        same("without ids", form("Dec 17, 2026", "from 8:00", 0, ids = false), form("Dec 18, 2026", "from 8:00", 0, ids = false)),
    )
}
