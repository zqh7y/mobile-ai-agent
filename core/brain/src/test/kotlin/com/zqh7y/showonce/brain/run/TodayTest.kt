package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.CalendarPage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * "Always today" and "Always December 25". The day comes from the clock or from the answer of the user, and it is found by its
 * date. A day with the same number in another month is never pressed.
 */
class TodayTest {
    private val shownOn = LocalDate.of(2026, 12, 25)

    private val home = screen("com.home") { icon("Booking") }

    /** The ways apps write a day and the month above it. */
    private enum class Style(
        val text: (LocalDate) -> String,
        val description: (LocalDate) -> String? = { null },
        val heading: (YearMonth) -> String? = { "${english(it)} ${it.year}" },
        val ids: Boolean = true,
        val rtl: Boolean = false,
        val greys: Boolean = false,
        /** The names of the week above the days, from Monday on. */
        val week: String? = null,
    ) {
        ONLY_NUMBERS({ "${it.dayOfMonth}" }),
        WITH_GREY_DAYS({ "${it.dayOfMonth}" }, greys = true, week = "M T W T F S S"),
        GREY_DAYS_FROM_RIGHT({ "${it.dayOfMonth}" }, greys = true, rtl = true),
        MONTH_ALONE({ "${it.dayOfMonth}" }, heading = { english(it) }, week = "Mon Tue Wed Thu Fri Sat Sun"),
        SPANISH({ "${it.dayOfMonth}" }, heading = { "${SPANISH_MONTHS[it.monthValue - 1]} de ${it.year}" }, week = "lun mar mié jue vie sáb dom"),
        MONTH_IN_NUMBERS({ "${it.dayOfMonth}" }, heading = { "%02d.%d".format(it.monthValue, it.year) }),
        SPOKEN_SHORT({ "${it.dayOfMonth}" }, { "${week(it, TextStyle.SHORT)}, ${english(it, TextStyle.SHORT)} ${it.dayOfMonth}" }),
        SPOKEN_LONG({ "${it.dayOfMonth}" }, { "${it.dayOfMonth} ${english(it)} ${it.year}" }, { null }),
        WHOLE_DATE({ "${week(it)}, ${english(it)} ${it.dayOfMonth}, ${it.year}" }),
        WEB_PAGE({ "${it.dayOfMonth} ${english(it)}, free" }, ids = false),
        WEB_PAGE_SHORT({ "${english(it, TextStyle.SHORT)} ${it.dayOfMonth} free" }, heading = { null }, ids = false),
        RUSSIAN({ "${it.dayOfMonth} ${RUSSIAN_DAYS[it.monthValue - 1]}, свободно" }, heading = { "${RUSSIAN_MONTHS[it.monthValue - 1]} ${it.year}" }, ids = false),
        RUSSIAN_NUMBERS({ "${it.dayOfMonth}" }, heading = { "${RUSSIAN_MONTHS[it.monthValue - 1]} ${it.year} г." }, week = "Пн Вт Ср Чт Пт Сб Вс"),
        HEBREW({ "${it.dayOfMonth} ב${HEBREW_MONTHS[it.monthValue - 1]}, פנוי" }, heading = { "${HEBREW_MONTHS[it.monthValue - 1]} ${it.year}" }, ids = false, rtl = true),
        GERMAN({ "${it.dayOfMonth}. ${GERMAN_MONTHS[it.monthValue - 1]} ${it.year}" }, heading = { null }),
        COMPUTER({ "$it" }, heading = { null }, ids = false),
        DOTS({ "%02d.%02d.%d".format(it.dayOfMonth, it.monthValue, it.year) }, heading = { null }, ids = false),
        AMERICAN({ "${it.monthValue}/${it.dayOfMonth}/${it.year}" }, heading = { null }, ids = false),
        BRITISH({ "${it.dayOfMonth}/${it.monthValue}/${it.year}" }, heading = { null }, ids = false),
        WITH_EVENTS({ "${it.dayOfMonth}" }, { "${it.dayOfMonth} ${english(it)} ${it.year}, ${it.dayOfMonth % 4} events, selected" }, { null }),
        SMALL_FIRST({ "${week(it)} ${it.dayOfMonth} ${english(it)} ${it.dayOfMonth % 3 + 1} rooms" }, heading = { null }, ids = false),
    }

    /** A page with one month. [says] is what else stands in the cell of a day, and only [clear] arrows say where they lead. */
    private class Sheet(month: YearMonth, style: Style, chosen: LocalDate? = null, closed: Set<LocalDate> = emptySet(), clear: Boolean = true, says: (LocalDate) -> String? = { null }) {
        val days = LinkedHashMap<Int, LocalDate>()
        val screen: Screen = screen("com.book", title = "Book", rtl = style.rtl) {
            text("Choose a day", id = "title".takeIf { style.ids }, box = Box(40, 100, 700, 170))
            icon(if (clear) "Previous" else UNCLEAR_BACK, id = "back".takeIf { style.ids && clear }, box = Box(40, 200, 160, 320))
            style.heading(month)?.let { text(it, id = "month".takeIf { style.ids }, box = Box(300, 230, 780, 290)) }
            icon(if (clear) "Next" else UNCLEAR_NEXT, id = "next".takeIf { style.ids && clear }, box = Box(920, 200, 1040, 320))
            week(style, 330, 40)
            days += month(month, style, 400, 40, closed, says)
            text(if (chosen != null) "You come on $chosen" else "Nothing chosen", id = "info".takeIf { style.ids }, box = Box(40, 1_400, 900, 1_460))
            button("Book", id = "book".takeIf { style.ids }, box = Box(40, 1_500, 1_040, 1_640), enabled = chosen != null)
        }

        fun node(day: LocalDate): Int = days.entries.first { it.value == day }.key
    }

    private inner class Booking(val style: Style, opens: YearMonth, val closed: Set<LocalDate> = emptySet(), val clear: Boolean = true, val says: (LocalDate) -> String? = { null }) : World() {
        var month = opens
        var chosen: LocalDate? = null

        private fun sheet() = Sheet(month, style, chosen, closed, clear, says)

        override fun screen(now: Long): Screen = sheet().screen

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) return
            if (a !is Action.Press) return note(a.toString())
            val name = Look(on).face(checkNotNull(node)).name
            val day = sheet().days[node]
            when {
                day != null -> chosen = day.also { note("$it") }
                name == "Next" || name == UNCLEAR_NEXT -> month = month.plusMonths(1).also { note("next") }
                name == "Previous" || name == UNCLEAR_BACK -> month = month.minusMonths(1).also { note("back") }
                else -> note(name.orEmpty())
            }
        }
    }

    private fun show(sheet: Sheet, press: LocalDate, then: Screen, on: LocalDate = shownOn): List<Step> {
        val b = sheet.screen.nodes[sheet.node(press)].box
        val events = listOf(RawScreen(1_000, home), RawScreen(1_400, sheet.screen), RawTouch(2_100, TouchKind.TAP, b.centerX, b.centerY), RawScreen(2_500, then))
        return StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), on), WordHash("t")).also { m -> events.forEach(m::add) }.finish()
    }

    private fun show(style: Style, press: LocalDate = shownOn, on: LocalDate = shownOn): List<Step> {
        val month = YearMonth.from(press)
        return show(Sheet(month, style), press, Sheet(month, style, chosen = press).screen, on)
    }

    /** What the answer "Today" makes of it. */
    private fun List<Step>.always(): List<Step> = map { if (it.kind == StepKind.PICK_DATE) it.copy(values = it.values.copy(date = null)) else it }

    private fun task(steps: List<Step>) = Task("t", "Book", steps, salt = "t", hasRun = true)

    // ---- The show ---------------------------------------------------------------------------------------------------

    @Test
    fun `a day is known however it is written`() {
        for (style in Style.entries) {
            for (day in listOf(shownOn, LocalDate.of(2026, 12, 6), LocalDate.of(2027, 1, 17))) {
                val steps = show(style, day)
                assertWithMessage("$style $day").that(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PICK_DATE).inOrder()
                assertWithMessage("$style").that(steps[1].values.date).isEqualTo("$day")
                assertWithMessage("$style").that(steps[1].values.dateLabel?.toInt()).isEqualTo(day.dayOfMonth)
            }
        }
    }

    // ---- Always today -----------------------------------------------------------------------------------------------

    @Test
    fun `always today is today, wherever it stands`() {
        val days = listOf(
            LocalDate.of(2026, 12, 25),
            LocalDate.of(2026, 12, 26),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2027, 1, 25),
            LocalDate.of(2027, 2, 28),
            LocalDate.of(2027, 5, 6),
            LocalDate.of(2028, 2, 29),
        )
        for (style in Style.entries) {
            val task = task(show(style).always())
            for (today in days) {
                val app = Booking(style, YearMonth.from(today))
                val phone = FakePhone(app)
                val result = phone.run(task, today = today)
                assertWithMessage("$style on $today, asked ${phone.questions}").that(app.log).containsExactly("$today")
                assertWithMessage("$style on $today").that(phone.questions).isEmpty()
                assertWithMessage("$style on $today").that(result).isInstanceOf(RunResult.Done::class.java)
            }
        }
    }

    @Test
    fun `the page shows another month, so the app turns it`() {
        for (style in Style.entries) {
            for ((today, way) in listOf(LocalDate.of(2027, 2, 14) to "next", LocalDate.of(2026, 10, 14) to "back")) {
                val app = Booking(style, YearMonth.of(2026, 12))
                val phone = FakePhone(app)
                phone.run(task(show(style).always()), today = today)
                assertWithMessage("$style").that(app.log).containsExactly(way, way, "$today").inOrder()
                assertWithMessage("$style").that(phone.questions).isEmpty()
            }
        }
    }

    @Test
    fun `the page shows another month and nobody knows its arrows, so the user turns it and the app goes on`() {
        for (style in Style.entries) {
            val today = LocalDate.of(2027, 2, 14)
            val app = Booking(style, YearMonth.of(2026, 12), clear = false)
            val phone = FakePhone(app)
            phone.onAsk = { q, p ->
                assertWithMessage("$style").that(q).isInstanceOf(Question.Show::class.java)
                listOf(p.user(UNCLEAR_NEXT))
            }
            phone.run(task(show(style).always()), today = today)
            assertWithMessage("$style").that(app.log).containsExactly("user:next", "user:next", "2027-02-14").inOrder()
        }
    }

    @Test
    fun `the user may press the day himself, and it isn't pressed again`() {
        val today = LocalDate.of(2027, 1, 14)
        val app = Booking(Style.WEB_PAGE, YearMonth.of(2026, 12), clear = false)
        val phone = FakePhone(app)
        phone.onAsk = { _, p ->
            app.month = YearMonth.from(today)
            listOf(p.user("14 January, free"))
        }
        val result = phone.run(task(show(Style.WEB_PAGE).always()), today = today)
        assertThat(app.log).containsExactly("user:2027-01-14")
        assertThat(result).isInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `today can't be booked, so nothing else is pressed`() {
        for (style in Style.entries) {
            val today = LocalDate.of(2026, 12, 28)
            val app = Booking(style, YearMonth.from(today), closed = setOf(today))
            val phone = FakePhone(app)
            phone.run(task(show(style).always()), today = today)
            assertWithMessage("$style").that(app.log).isEmpty()
            assertWithMessage("$style").that(phone.questions).isNotEmpty()
        }
    }

    @Test
    fun `nobody knows which day it is, so the day of the show isn't pressed`() {
        for (style in Style.entries) {
            val app = Booking(style, YearMonth.of(2026, 12))
            val phone = FakePhone(app)
            phone.run(task(show(style).always()), today = null)
            assertWithMessage("$style").that(app.log).isEmpty()
            assertWithMessage("$style").that(phone.questions).hasSize(1)
        }
    }

    @Test
    fun `always today stays always today`() {
        val today = LocalDate.of(2026, 12, 29)
        val app = Booking(Style.ONLY_NUMBERS, YearMonth.from(today))
        val phone = FakePhone(app)
        val before = task(show(Style.ONLY_NUMBERS).always())
        phone.run(before, today = today)
        val saved = phone.saved ?: before
        assertThat(saved.steps.map { it.values }).isEqualTo(before.steps.map { it.values })
    }

    // ---- Always this day --------------------------------------------------------------------------------------------

    @Test
    fun `always December 25 is found again in December, and in January the app turns back to it`() {
        for (style in Style.entries) {
            val app = Booking(style, YearMonth.of(2027, 1))
            val phone = FakePhone(app)
            phone.run(task(show(style)), today = LocalDate.of(2027, 1, 14))
            // "Dec 25 free", and nothing says of which year. Then nobody goes back into the past.
            val isClear = style != Style.WEB_PAGE_SHORT && style != Style.SMALL_FIRST
            assertWithMessage("$style").that(app.log).containsExactlyElementsIn(if (isClear) listOf("back", "2026-12-25") else emptyList<String>()).inOrder()
            assertWithMessage("$style").that(phone.questions).hasSize(if (isClear) 0 else 1)
        }
    }

    @Test
    fun `always December 25 is found again in December and never pressed in January`() {
        for (style in Style.entries) {
            val task = task(show(style))
            val inDecember = Booking(style, YearMonth.of(2026, 12))
            val phone = FakePhone(inDecember)
            phone.run(task, today = LocalDate.of(2026, 12, 28))
            assertWithMessage("$style").that(inDecember.log).containsExactly("2026-12-25")
            assertWithMessage("$style").that(phone.questions).isEmpty()

            val inJanuary = Booking(style, YearMonth.of(2027, 1), clear = false)
            val later = FakePhone(inJanuary)
            later.run(task, today = LocalDate.of(2027, 1, 14))
            assertWithMessage("$style").that(inJanuary.log).isEmpty()
            assertWithMessage("$style").that(later.questions).hasSize(1)
        }
    }

    @Test
    fun `the 25th of December of another year isn't the one that was meant`() {
        for (style in Style.entries.filter { it.heading(YearMonth.of(2027, 12))?.contains("2027") == true || "2027" in it.text(LocalDate.of(2027, 12, 25)) }) {
            val app = Booking(style, YearMonth.of(2027, 12))
            val phone = FakePhone(app)
            phone.run(task(show(style)), today = LocalDate.of(2027, 12, 20))
            assertWithMessage("$style").that(app.log).isEmpty()
            assertWithMessage("$style").that(phone.questions).hasSize(1)
        }
    }

    // ---- What a page says about its month ---------------------------------------------------------------------------

    @Test
    fun `a page that doesn't say its month asks, and shows the day it means`() {
        val page = { chosen: LocalDate? ->
            Page { days ->
                week(Style.MONTH_ALONE, 330, 40)
                days += month(YearMonth.of(2026, 12), Style.ONLY_NUMBERS, 400, 40)
                text("Chosen: ${chosen ?: "nothing"}", id = "info")
            }
        }
        for (always in listOf(true, false)) {
            val steps = show(page(null), shownOn, page(shownOn).screen).let { if (always) it.always() else it }
            val app = Pages { page(it) }
            val phone = FakePhone(app)
            phone.onAsk = { q, _ ->
                assertThat((q as Question.Which).nodes.map { page(null).days[it] }).containsExactly(shownOn)
                listOf(RunEvent.Chosen(0, phone.now))
            }
            phone.run(task(steps), today = shownOn)
            assertThat(phone.questions).hasSize(1)
            assertThat(app.log).containsExactly("2026-12-25")
        }
    }

    @Test
    fun `chapters are numbers and no days`() {
        val page = { read: Int? ->
            Page { days ->
                text("Choose a chapter", id = "title")
                days += month(YearMonth.of(2026, 12), Style.ONLY_NUMBERS, 400, 40)
                text("Open: ${read ?: "none"}", id = "info")
            }
        }
        val steps = show(page(null), shownOn, page(25).screen)
        assertThat(steps[1].kind).isNotEqualTo(StepKind.PICK_DATE)
        // Chapter 25 is chapter 25 on every day of the year.
        val app = Pages { page(it?.dayOfMonth) }
        FakePhone(app).run(task(steps), today = LocalDate.of(2027, 1, 14))
        assertThat(app.log).containsExactly("2026-12-25")
    }

    @Test
    fun `two months on one page, below each other and side by side`() {
        val december = YearMonth.of(2026, 12)
        val january = YearMonth.of(2027, 1)
        val below = { chosen: LocalDate? ->
            Page { days ->
                text("December 2026", box = Box(40, 200, 700, 260))
                days += month(december, Style.WITH_GREY_DAYS, 280, 40)
                text("January 2027", box = Box(40, 1_300, 700, 1_360))
                days += month(january, Style.WITH_GREY_DAYS, 1_380, 40)
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val beside = { chosen: LocalDate? ->
            Page { days ->
                text("December 2026", box = Box(150, 200, 400, 260))
                text("January 2027", box = Box(690, 200, 940, 260))
                days += month(december, Style.WITH_GREY_DAYS, 280, 20, wide = 70)
                days += month(january, Style.WITH_GREY_DAYS, 280, 560, wide = 70)
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        for (page in listOf(below, beside)) {
            for (day in listOf(LocalDate.of(2026, 12, 7), LocalDate.of(2027, 1, 7), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 31), LocalDate.of(2026, 11, 30))) {
                val steps = show(page(null), day, page(day).screen)
                assertWithMessage("$day").that(steps[1].values.date).isEqualTo("$day")
                for (today in listOf(LocalDate.of(2026, 12, 9), LocalDate.of(2027, 1, 9), LocalDate.of(2027, 1, 30))) {
                    val app = Pages { page(it) }
                    FakePhone(app).run(task(steps.always()), today = today)
                    assertWithMessage("shown $day, today $today").that(app.log).containsExactly("$today")
                }
                val app = Pages { page(it) }
                FakePhone(app).run(task(steps), today = LocalDate.of(2026, 12, 28))
                assertWithMessage("always $day").that(app.log).containsExactly("$day")
            }
        }
    }

    @Test
    fun `a grey day belongs to the month next to it`() {
        val page = { chosen: LocalDate? ->
            Page { days ->
                text("December 2026")
                days += month(YearMonth.of(2026, 12), Style.WITH_GREY_DAYS, 400, 40)
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(page(null), shownOn, page(shownOn).screen)
        for (today in listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 30))) {
            val app = Pages { page(it) }
            FakePhone(app).run(task(steps.always()), today = today)
            assertWithMessage("$today").that(app.log).containsExactly("$today")
        }
    }

    @Test
    fun `other months around the page don't count`() {
        val page = { chosen: LocalDate? ->
            Page { days ->
                button("November", box = Box(40, 200, 340, 320))
                text("December 2026", box = Box(400, 230, 700, 290))
                button("January", box = Box(740, 200, 1_040, 320))
                days += month(YearMonth.of(2026, 12), Style.ONLY_NUMBERS, 400, 40)
                text("Open again on January 5", box = Box(40, 1_500, 700, 1_560))
                text("Prices for March", box = Box(40, 1_600, 700, 1_660))
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(page(null), shownOn, page(shownOn).screen)
        assertThat(steps[1].values.date).isEqualTo("2026-12-25")
        val today = LocalDate.of(2026, 12, 5)
        val app = Pages { page(it) }
        FakePhone(app).run(task(steps.always()), today = today)
        assertThat(app.log).containsExactly("$today")
        // The buttons next to it lead there, but this page doesn't turn. So no day is pressed, and the user is asked.
        for ((other, button) in listOf(LocalDate.of(2027, 1, 5) to "January", LocalDate.of(2027, 3, 5) to "January", LocalDate.of(2026, 11, 5) to "November")) {
            val wrong = Pages { page(it) }
            val phone = FakePhone(wrong)
            phone.run(task(steps.always()), today = other)
            assertWithMessage("$other").that(wrong.log).containsExactly(button)
            assertWithMessage("$other").that(phone.questions).hasSize(1)
        }
    }

    @Test
    fun `months to choose from above one page, and one of them is open`() {
        val page = { open: Int, chosen: LocalDate? ->
            Page { days ->
                listOf("November", "December", "January").forEachIndexed { i, name ->
                    button(name, role = Role.TAB, selected = i == open, box = Box(20 + i * 350, 200, 360 + i * 350, 320))
                }
                days += month(YearMonth.of(2026, 11).plusMonths(open.toLong()), Style.ONLY_NUMBERS, 400, 40)
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(page(1, null), shownOn, page(1, shownOn).screen)
        for ((open, today) in listOf(1 to LocalDate.of(2026, 12, 3), 1 to LocalDate.of(2026, 12, 19), 2 to LocalDate.of(2027, 1, 11))) {
            val app = Pages { page(open, it) }
            FakePhone(app).run(task(steps.always()), today = today)
            assertWithMessage("$today").that(app.log).containsExactly("$today")
        }
        val names = listOf("November", "December", "January")
        for (day in listOf(LocalDate.of(2027, 1, 19), LocalDate.of(2026, 11, 19))) {
            var open = 1
            val app = Pages({ if (it in names) open = names.indexOf(it) }) { page(open, it) }
            FakePhone(app).run(task(steps.always()), today = day)
            assertWithMessage("$day").that(app.log).containsExactly(names[open], "$day").inOrder()
            // A page that stays in December whatever is pressed.
            val wrong = Pages { page(1, it) }
            FakePhone(wrong).run(task(steps.always()), today = day)
            assertWithMessage("$day").that(wrong.log).containsExactly(names[open])
        }
    }

    @Test
    fun `the numbers of the weeks and lengths in minutes are no days`() {
        val page = { chosen: LocalDate? ->
            Page { days ->
                text("June 2027", box = Box(40, 100, 700, 160))
                listOf(15, 25, 50).forEachIndexed { i, minutes -> button("$minutes", id = "minutes", box = Box(100 + i * 200, 200, 280 + i * 200, 330)) }
                (22..26).forEachIndexed { i, week -> text("$week", id = "week", box = Box(0, 440 + i * 130, 60, 500 + i * 130)) }
                days += month(YearMonth.of(2027, 6), Style.WITH_GREY_DAYS, 400, 100)
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(page(null), LocalDate.of(2027, 6, 24), page(LocalDate.of(2027, 6, 24)).screen, on = LocalDate.of(2027, 6, 24))
        for (today in listOf(LocalDate.of(2027, 6, 25), LocalDate.of(2027, 6, 15), LocalDate.of(2027, 6, 22), LocalDate.of(2027, 5, 31))) {
            val app = Pages { page(it) }
            FakePhone(app).run(task(steps.always()), today = today)
            assertWithMessage("$today").that(app.log).containsExactly("$today")
        }
        val wrong = Pages { page(it) }
        FakePhone(wrong).run(task(steps.always()), today = LocalDate.of(2027, 5, 25))
        assertThat(wrong.log).isEmpty()
    }

    @Test
    fun `only the days that are free are on the page, in two months`() {
        val free = (17..31 step 2).map { LocalDate.of(2026, 12, it) } + (2..30 step 2).map { LocalDate.of(2027, 1, it) }
        for (write in listOf<(LocalDate) -> String>({ "${it.dayOfMonth} ${english(it)}" }, { "${week(it, TextStyle.SHORT)}, ${english(it, TextStyle.SHORT)} ${it.dayOfMonth}" }, { "$it" })) {
            val page = { chosen: LocalDate? ->
                Page { days ->
                    text("Free days")
                    free.forEachIndexed { i, d -> days[button(write(d), id = "day", box = Box(20 + i % 3 * 340, 200 + i / 3 * 200, 340 + i % 3 * 340, 380 + i / 3 * 200))] = d }
                    text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
                }
            }
            val steps = show(page(null), LocalDate.of(2026, 12, 25), page(shownOn).screen)
            for (today in listOf(LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 30))) {
                val app = Pages { page(it) }
                FakePhone(app).run(task(steps.always()), today = today)
                assertWithMessage("$today").that(app.log).containsExactly("$today")
            }
            for (gone in listOf(LocalDate.of(2026, 12, 18), LocalDate.of(2027, 1, 17), LocalDate.of(2027, 2, 2))) {
                val app = Pages { page(it) }
                FakePhone(app).run(task(steps.always()), today = gone)
                assertWithMessage("$gone").that(app.log).isEmpty()
            }
        }
    }

    @Test
    fun `a whole week of the month before stands above the first`() {
        val february = YearMonth.of(2027, 2)
        val page = { chosen: LocalDate? ->
            Page { days ->
                text("February 2027")
                (25..31).forEachIndexed { i, d -> days[button("$d", id = "day", box = Box(40 + i * 140, 270, 180 + i * 140, 400))] = LocalDate.of(2027, 1, d) }
                days += month(february, Style.ONLY_NUMBERS, 400, 40)
                (1..7).forEachIndexed { i, d -> days[button("$d", id = "day", box = Box(40 + i * 140, 920, 180 + i * 140, 1_050))] = LocalDate.of(2027, 3, d) }
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val shown = LocalDate.of(2027, 2, 9)
        val steps = show(page(null), shown, page(shown).screen, on = shown)
        for (today in listOf(LocalDate.of(2027, 2, 2), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 1, 25), LocalDate.of(2027, 3, 7))) {
            val app = Pages { page(it) }
            FakePhone(app).run(task(steps.always()), today = today)
            assertWithMessage("$today").that(app.log).containsExactly("$today")
        }
    }

    @Test
    fun `a grid of the next weeks has the name of only one month above it`() {
        // From Monday, January 25 on: five weeks, and nearly all of them are February.
        val first = LocalDate.of(2027, 1, 25)
        val page = { chosen: LocalDate? ->
            Page { days ->
                text("January 2027")
                week(Style.MONTH_ALONE, 330, 40)
                for (i in 0 until 35) {
                    val d = first.plusDays(i.toLong())
                    days[button("${d.dayOfMonth}", id = "day", box = Box(40 + i % 7 * 140, 400 + i / 7 * 130, 180 + i % 7 * 140, 530 + i / 7 * 130))] = d
                }
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(Style.MONTH_ALONE)
        for (today in listOf(first, LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 25))) {
            val app = Pages { page(it) }
            FakePhone(app).run(task(steps.always()), today = today)
            assertWithMessage("$today").that(app.log - "$today").isEmpty()
        }
    }

    @Test
    fun `guests, rooms and nights are no days`() {
        val page = { chosen: LocalDate? ->
            Page { days ->
                text("December 2026")
                week(Style.MONTH_ALONE, 330, 40)
                days += month(YearMonth.of(2026, 12), Style.ONLY_NUMBERS, 400, 40)
                text("Guests", box = Box(40, 1_100, 700, 1_150))
                (1..7).forEach { button("$it", id = "guests", box = Box(40 + (it - 1) * 140, 1_180, 180 + (it - 1) * 140, 1_310)) }
                text("Nights", box = Box(40, 1_350, 700, 1_400))
                (1..14).forEach { button("$it", box = Box(40 + (it - 1) % 7 * 140, 1_420 + (it - 1) / 7 * 130, 180 + (it - 1) % 7 * 140, 1_550 + (it - 1) / 7 * 130)) }
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(page(null), shownOn, page(shownOn).screen)
        assertThat(steps[1].values.date).isEqualTo("$shownOn")
        for (today in listOf(LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 31))) {
            val app = Pages { page(it) }
            FakePhone(app).run(task(steps.always()), today = today)
            assertWithMessage("$today").that(app.log).containsExactly("$today")
        }
        for (other in listOf(LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 12), LocalDate.of(2027, 2, 4))) {
            val app = Pages { page(it) }
            FakePhone(app).run(task(steps.always()), today = other)
            assertWithMessage("$other").that(app.log).isEmpty()
        }
    }

    /** "25" may be minutes, a price or a room. Seven lines below August 6 it would be a day of the next month, if somebody counted only. */
    @Test
    fun `a number far below the calendar is no day`() {
        for (rtl in listOf(false, true)) {
            val style = if (rtl) Style.GREY_DAYS_FROM_RIGHT else Style.WITH_GREY_DAYS
            for (month in (0L..23L).map(YearMonth.of(2026, 12)::plusMonths)) {
                for (line in 7..14) {
                    val page = { chosen: LocalDate? ->
                        Page { days ->
                            text("${english(month)} ${month.year}", box = Box(330, 230, 750, 290))
                            days += month(month, style, 400, 40)
                            (0..6).forEach { button("${(line * 7 + it) % 31 + 1}", id = "minutes", box = Box(40 + it * 140, 400 + line * 130, 180 + it * 140, 530 + line * 130)) }
                            text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_330, 700, 2_390))
                        }
                    }
                    val look = Look(page(null).screen)
                    val real = page(null).days
                    val taken = CalendarPage.days(look).filter { it.node !in real }
                    assertWithMessage("$style $month, line $line").that(taken.map { "${it.day}" }).isEmpty()
                    assertWithMessage("$style $month, line $line").that(CalendarPage.days(look).map { it.node }).containsExactlyElementsIn(real.keys)
                }
            }
        }
    }

    @Test
    fun `the page itself is called like its month`() {
        val page = { chosen: LocalDate? ->
            Page { days ->
                group(description = "December 2026", box = Box(0, 300, 1_080, 1_500)) { days += month(YearMonth.of(2026, 12), Style.WITH_GREY_DAYS, 400, 40) }
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(page(null), shownOn, page(shownOn).screen)
        for (today in listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 2))) {
            val app = Pages { page(it) }
            FakePhone(app).run(task(steps.always()), today = today)
            assertWithMessage("$today").that(app.log).containsExactly("$today")
        }
    }

    @Test
    fun `a page without a month tells it by the days of the week`() {
        val page = { chosen: LocalDate? ->
            Page { days ->
                week(Style.MONTH_ALONE, 330, 40)
                days += month(YearMonth.of(2027, 1), Style.ONLY_NUMBERS, 400, 40)
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(page(null), LocalDate.of(2027, 1, 25), page(shownOn).screen)
        assertThat(steps[1].values.date).isEqualTo("2027-01-25")
    }

    @Test
    fun `a button inside of a cell is the same day`() {
        val december = YearMonth.of(2026, 12)
        val page = { chosen: LocalDate? ->
            Page { days ->
                text("Choose a day")
                for (d in 1..31) {
                    val day = december.atDay(d)
                    val box = Box(20 + d % 7 * 140, 400 + d / 7 * 130, 150 + d % 7 * 140, 520 + d / 7 * 130)
                    group(clickable = true, description = "$d ${english(day)}", box = box) { days[button("$d", box = Box(box.left + 20, box.top + 20, box.right - 20, box.bottom - 20))] = day }
                }
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val steps = show(page(null), shownOn, page(shownOn).screen)
        assertThat(steps[1].values.date).isEqualTo("$shownOn")
        val today = LocalDate.of(2026, 12, 9)
        val app = Pages { page(it) }
        val phone = FakePhone(app)
        phone.run(task(steps.always()), today = today)
        assertThat(app.log).containsExactly("$today")
        assertThat(phone.questions).isEmpty()
    }

    // ---- The user helps ---------------------------------------------------------------------------------------------

    @Test
    fun `the user picks the day on a page that is no calendar, and that was the step`() {
        val steps = show(Style.ONLY_NUMBERS).always() + show(Style.ONLY_NUMBERS).drop(1).map { it.copy(id = "home", kind = StepKind.HOME, mark = null) }
        val app = Pages { chosen ->
            Page { days ->
                text("This week")
                for (d in 25..31) days[button("$d", id = "day", box = Box(40, 100 * d - 2_300, 900, 100 * d - 2_210))] = LocalDate.of(2026, 12, d)
                text("Chosen: ${chosen ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
            }
        }
        val phone = FakePhone(app)
        phone.onAsk = { _, p -> listOf(p.user("28")) }
        phone.run(task(steps), today = LocalDate.of(2026, 12, 28))
        assertThat(phone.questions).hasSize(1)
        // It doesn't know this page, so it tried to go back first.
        assertThat(app.log.dropWhile { it == "Back" }).containsExactly("user:2026-12-28", "Home").inOrder()
    }

    // ---- What else stands in the cell -------------------------------------------------------------------------------

    @Test
    fun `other words in the cell are fine, but a day that is taken by now is asked about`() {
        val pairs = listOf("free" to "taken", "available" to "not available", "свободно" to "занято", "פנוי" to "תפוס", "3 rooms left" to "sold out", "frei" to "ausgebucht")
        val news = listOf("free" to "2 events", "free" to "still free", "no events" to "3 events", "свободно" to "3 места", "free" to null, null to "selected")
        for (style in listOf(Style.ONLY_NUMBERS, Style.SPOKEN_LONG, Style.WEB_PAGE_SHORT, Style.COMPUTER)) {
            for ((was, now) in pairs + news) {
                for (always in listOf(true, false)) {
                    val then = { d: LocalDate -> if (d.dayOfMonth == 25) was else "free" }
                    val sheet = Sheet(YearMonth.of(2026, 12), style, says = then)
                    val steps = show(sheet, shownOn, Sheet(YearMonth.of(2026, 12), style, chosen = shownOn, says = then).screen).let { if (always) it.always() else it }
                    assertWithMessage("$style $was").that(steps[1].kind).isEqualTo(StepKind.PICK_DATE)
                    val app = Booking(style, YearMonth.of(2026, 12), says = { now })
                    val phone = FakePhone(app)
                    phone.run(task(steps), today = shownOn)
                    if (was to now in pairs) {
                        assertWithMessage("$style: $was, then $now").that(app.log).isEmpty()
                        assertWithMessage("$style: $was, then $now").that(phone.questions).isNotEmpty()
                    } else {
                        assertWithMessage("$style: $was, then $now").that(app.log).containsExactly("2026-12-25")
                    }
                }
            }
        }
    }

    // ---- Tools ------------------------------------------------------------------------------------------------------

    private class Page(build: ScreenBuilder.(MutableMap<Int, LocalDate>) -> Unit) {
        val days = LinkedHashMap<Int, LocalDate>()
        val screen: Screen = screen("com.book", title = "Book") { build(days) }
    }

    private fun show(page: Page, press: LocalDate, then: Screen, on: LocalDate = shownOn): List<Step> {
        val node = page.days.entries.first { it.value == press && page.screen.nodes[it.key].enabled }.key
        val b = page.screen.nodes[node].box
        val events = listOf(RawScreen(1_000, home), RawScreen(1_400, page.screen), RawTouch(2_100, TouchKind.TAP, b.centerX, b.centerY), RawScreen(2_500, then))
        return StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), on), WordHash("t")).also { m -> events.forEach(m::add) }.finish()
    }

    /** @param other something was pressed that is no day */
    private class Pages(val other: (String) -> Unit = {}, val page: (LocalDate?) -> Page) : World() {
        var chosen: LocalDate? = null

        override fun screen(now: Long): Screen = page(chosen).screen

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) return
            val day = page(chosen).days[node]
            val name = node?.let { Look(on).face(it).name }.orEmpty()
            when {
                a !is Action.Press -> note(a.toString())
                day != null -> chosen = day.also { note("$it") }
                else -> note(name).also { other(name) }
            }
        }
    }

    private companion object {
        /** The user knows these arrows, the app doesn't. */
        const val UNCLEAR_BACK = "Flip left"
        const val UNCLEAR_NEXT = "Flip right"
        val SPANISH_MONTHS = listOf("Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre")
        val RUSSIAN_MONTHS = listOf("Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь")
        val RUSSIAN_DAYS = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
        val HEBREW_MONTHS = listOf("ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר")
        val GERMAN_MONTHS = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")

        fun english(m: YearMonth, style: TextStyle = TextStyle.FULL): String = m.month.getDisplayName(style, Locale.ENGLISH)
        fun english(d: LocalDate, style: TextStyle = TextStyle.FULL): String = d.month.getDisplayName(style, Locale.ENGLISH)
        fun week(d: LocalDate, style: TextStyle = TextStyle.FULL): String = d.dayOfWeek.getDisplayName(style, Locale.ENGLISH)

        fun ScreenBuilder.week(style: Style, top: Int, left: Int, wide: Int = 140) {
            style.week?.split(' ')?.forEachIndexed { i, name -> text(name, box = Box(left + i * wide + wide / 4, top, left + (i + 1) * wide - wide / 4, top + 50)) }
        }

        /** Seven days in a row, like on paper. Weeks begin on Monday. */
        fun ScreenBuilder.month(
            month: YearMonth,
            style: Style,
            top: Int,
            left: Int,
            closed: Set<LocalDate> = emptySet(),
            says: (LocalDate) -> String? = { null },
            wide: Int = 140,
        ): Map<Int, LocalDate> {
            val out = LinkedHashMap<Int, LocalDate>()
            val before = month.atDay(1).dayOfWeek.value - 1
            val cells = (before + month.lengthOfMonth() + 6) / 7 * 7
            group(id = "grid".takeIf { style.ids }, role = Role.GRID, box = Box(left, top, left + 7 * wide, top + cells / 7 * 130)) {
                for (k in 0 until cells) {
                    val day = month.atDay(1).plusDays((k - before).toLong())
                    val here = YearMonth.from(day) == month
                    if (!here && !style.greys) continue
                    val column = if (style.rtl) 6 - k % 7 else k % 7
                    val box = Box(left + column * wide, top + k / 7 * 130, left + (column + 1) * wide, top + (k / 7 + 1) * 130)
                    val more = says(day)
                    val spoken = style.description(day)
                    val isNumber = style.text(day).length <= 2
                    out[
                        button(
                            style.text(day) + if (!isNumber && more != null) ", $more" else "",
                            id = "day".takeIf { style.ids },
                            description = if (isNumber) listOfNotNull(spoken, more).joinToString(", ").ifEmpty { null } else spoken,
                            enabled = day !in closed,
                            box = box,
                        ),
                    ] = day
                }
            }
            return out
        }
    }
}
