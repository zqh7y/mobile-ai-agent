package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Lang
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.plain
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Booking a day. The number of a day says little, only its description says if it is free. On another date the page may
 * open with another month. The same number there is another day, and the right one is a page away.
 */
internal class CalendarScene(world: World) : Scene(world) {
    private var month = 0L
    private var picked: LocalDate? = null

    /** Not the day the phone calls today: pressing today is another kind of step for show-once. */
    private val wanted: LocalDate = facts.phoneDay.withDayOfMonth(if (facts.phoneDay.dayOfMonth == USUAL_DAY) USUAL_DAY + 1 else USUAL_DAY)

    override fun elsewhere(): Thing = day(wanted)

    private fun id(date: LocalDate): String {
        val away = ChronoUnit.MONTHS.between(YearMonth.from(wanted), YearMonth.from(date))
        return if (away == 0L) "calendar.day.${date.dayOfMonth}" else "calendar.month.$away.day.${date.dayOfMonth}"
    }

    override fun page(): Page {
        val first = facts.today.withDayOfMonth(1).plusMonths(month)
        return Page(
            name = "calendar",
            title = say(TITLE),
            start = backArrow("calendar.back") { world.open(say(TITLE)) },
            body = listOf(
                across(
                    icon("calendar.previous", Icon.BACK, PREVIOUS, R.id.btn_previous_month) { month-- },
                    text(
                        plain(facts.month(first)),
                        size = TextSize.HEADING,
                        viewId = R.id.month_name,
                        grow = true,
                        centered = true,
                    ),
                    icon("calendar.next", Icon.NEXT, NEXT, R.id.btn_next_month) { month++ },
                ),
                Stack(weeks(first), "month", viewId = R.id.month_grid),
                text(
                    FREE_DAYS,
                    facts.count(9),
                    facts.price(8_900),
                    facts.day(),
                    size = TextSize.SMALL,
                    viewId = R.id.text_info,
                ),
            ),
            bottom = across(cancel(), book()),
        )
    }

    private fun cancel() =
        button("calendar.cancel", Common.CANCEL, R.id.btn_cancel, loud = Loud.QUIET, grow = true) { picked = null }

    private fun book() =
        button("calendar.book", BOOK, R.id.btn_book, symbol = Icon.CHECK, grow = true).copy(enabled = picked != null)

    private fun weeks(first: LocalDate): List<Part> {
        val starts = if (world.ui == Lang.RU) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
        val empty = (first.dayOfWeek.value - starts.value + 7) % 7
        val names = List(7) { i ->
            text(WEEKDAYS[(starts.value - 1 + i) % 7], size = TextSize.SMALL, grow = true, centered = true)
        }
        val cells = List(empty) { gap() } + List(first.lengthOfMonth()) { day(first.plusDays(it.toLong())) }
        val full = cells + List((7 - cells.size % 7) % 7) { gap() }
        return listOf(Stack(names, "names", across = true)) +
            full.chunked(7).mapIndexed { i, week -> Stack(week, "week.$i", across = true) }
    }

    private fun gap() = text(plain(""), grow = true)

    private fun day(date: LocalDate): Thing {
        val number = date.dayOfMonth
        val taken = number in TAKEN
        val words = when {
            taken -> DAY_TAKEN
            date == wanted -> WANTED_DAY
            else -> DAY_FREE
        }
        return Thing(
            id = id(date),
            kind = Kind.DAY,
            say = say(plain("$number")),
            description = say(words, facts.day(date)),
            symbol = Icon.CALENDAR,
            viewId = R.id.day_cell,
            grow = true,
            tall = 44,
            enabled = !taken,
            on = date == picked,
            target = date == wanted,
        ) { picked = date }
    }

    private companion object {
        const val USUAL_DAY = 17
        val TAKEN = setOf(3, 8, 9, 22, 27)

        val TITLE = Phrase("Choose a day", "Выберите день", "בחר יום")
        val PREVIOUS = Phrase("Previous month", "Предыдущий месяц", "החודש הקודם")
        val NEXT = Phrase("Next month", "Следующий месяц", "החודש הבא")
        val FREE_DAYS = Phrase(
            "{0} free days, {1} a night, as of {2}",
            "Свободных дней: {0}, {1} за ночь, на {2}",
            "{0} ימים פנויים, {1} ללילה, נכון ל-{2}",
        )
        val BOOK = Phrase("Choose this day", "Выбрать этот день", "בחר ביום הזה")
        val DAY_FREE = Phrase("{0}, free", "{0}, свободно", "{0}, פנוי")
        val DAY_TAKEN = Phrase("{0}, taken", "{0}, занято", "{0}, תפוס")

        /** Said like the other days. A phrase of its own, so that only this day changes its words. */
        val WANTED_DAY = Phrase("{0}, free", "{0}, свободно", "{0}, פנוי")
            .near("{0}, still free", "{0}, ещё свободно", "{0}, עדיין פנוי")
            .far("You can come on {0}", "Можно приехать {0}", "אפשר להגיע ב-{0}")
            .opposite("{0}, taken", "{0}, занято", "{0}, תפוס")
        val WEEKDAYS = listOf(
            Phrase("Mon", "Пн", "ב'"),
            Phrase("Tue", "Вт", "ג'"),
            Phrase("Wed", "Ср", "ד'"),
            Phrase("Thu", "Чт", "ה'"),
            Phrase("Fri", "Пт", "ו'"),
            Phrase("Sat", "Сб", "ש'"),
            Phrase("Sun", "Вс", "א'"),
        )
    }
}
