package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.random.Random

/**
 * A calendar opens with the month of today. The right day may be some pages away. A person presses the arrow then, and so does the app,
 * as long as every page is the one it expected.
 */
class OtherMonthTest {
    private val home = screen("com.home") { icon("Booking") }
    private val december = YearMonth.of(2026, 12)

    /** How an arrow looks and what it says. */
    private class Arrow(val text: String? = null, val says: String? = null, val id: String? = null, val enabled: Boolean = true)

    private class Pair(val back: (YearMonth) -> Arrow?, val next: (YearMonth) -> Arrow?) {
        constructor(back: String?, next: String?, signs: Boolean = false) : this(
            { back?.let { b -> if (signs) Arrow(text = b) else Arrow(says = b) } },
            { next?.let { n -> if (signs) Arrow(text = n) else Arrow(says = n) } },
        )
    }

    /** Where the arrows are. The heading stands at 330 to 750, and the days begin at 400. */
    private enum class Place(val back: Box, val next: Box) {
        AROUND(Box(40, 200, 160, 320), Box(920, 200, 1040, 320)),
        BEHIND(Box(780, 200, 900, 320), Box(920, 200, 1040, 320)),
        BESIDE(Box(0, 700, 36, 900), Box(1044, 700, 1080, 900)),
    }

    /** A page with one month. What is pressed there leads to a day, so many months away, or to something else. */
    private class Sheet(val screen: Screen, val days: Map<Int, LocalDate>, val arrows: Map<Int, Int>)

    private fun sheet(
        month: YearMonth,
        pair: Pair,
        place: Place = Place.AROUND,
        heading: String? = "${english(month)} ${month.year}",
        grid: YearMonth = month,
        week: Boolean = true,
        greys: Boolean = false,
        rtl: Boolean = false,
        chosen: LocalDate? = null,
        says: ((LocalDate) -> String)? = null,
        closed: (LocalDate) -> Boolean = { false },
        hidden: (LocalDate) -> Boolean = { false },
        more: ScreenBuilder.(YearMonth) -> Unit = {},
    ): Sheet {
        val days = LinkedHashMap<Int, LocalDate>()
        val arrows = LinkedHashMap<Int, Int>()
        val s = screen("com.book", title = "Book", rtl = rtl) {
            text("Choose a day", id = "title", box = Box(40, 100, 700, 170))
            fun arrow(a: Arrow?, box: Box, months: Int) {
                if (a != null) arrows[button(a.text, id = a.id, description = a.says, enabled = a.enabled, box = box)] = months
            }
            arrow(pair.back(month), if (rtl) place.next else place.back, -1)
            if (heading != null) text(heading, id = "heading", box = Box(330, 230, 750, 290))
            arrow(pair.next(month), if (rtl) place.back else place.next, 1)
            fun left(column: Int) = 40 + (if (rtl) 6 - column else column) * 140
            if (week) "Mon Tue Wed Thu Fri Sat Sun".split(' ').forEachIndexed { i, name -> text(name, box = Box(left(i) + 30, 330, left(i) + 110, 380)) }
            val before = grid.atDay(1).dayOfWeek.value - 1
            for (k in 0 until (before + grid.lengthOfMonth() + 6) / 7 * 7) {
                val day = grid.atDay(1).plusDays((k - before).toLong())
                if (YearMonth.from(day) != grid && !greys || hidden(day)) continue
                val box = Box(left(k % 7), 400 + k / 7 * 130, left(k % 7) + 140, 530 + k / 7 * 130)
                days[button(says?.invoke(day) ?: "${day.dayOfMonth}", id = "day", enabled = !closed(day), box = box)] = day
            }
            text(if (chosen != null) "You come on $chosen" else "Nothing chosen", id = "info", box = Box(40, 1_700, 900, 1_760))
            button("Book", id = "book", box = Box(40, 1_800, 500, 1_940), enabled = chosen != null)
            more(month)
        }
        return Sheet(s, days, arrows)
    }

    /** The app with the calendar. [turns] is where an arrow really leads. */
    private inner class Booking(opens: YearMonth, val page: (YearMonth, LocalDate?) -> Sheet, val turns: (YearMonth, Int) -> YearMonth = { m, by -> m.plusMonths(by.toLong()) }) : World() {
        var month = opens
        var chosen: LocalDate? = null

        /** So long the old page stays after a press. */
        var late = 0L
        private var old: Sheet? = null
        private var until = 0L

        override fun screen(now: Long): Screen = here(now).screen

        private fun here(now: Long): Sheet = old?.takeIf { now < until } ?: page(month, chosen)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) return
            if (a !is Action.Press) return note(a.toString())
            val sheet = here(now)
            val day = sheet.days[node]
            val by = sheet.arrows[node]
            when {
                day != null -> chosen = day.also { note("$it") }

                by != null -> {
                    old = sheet
                    until = now + late
                    month = turns(month, by)
                    note(if (by > 0) "next" else "back")
                }

                else -> note("'${Look(on).face(checkNotNull(node)).name}'")
            }
        }
    }

    private fun show(before: Sheet, press: LocalDate, then: Sheet): Task {
        val b = before.screen.nodes[before.days.entries.first { it.value == press }.key].box
        val events = listOf(RawScreen(1_000, home), RawScreen(1_400, before.screen), RawTouch(2_100, TouchKind.TAP, b.centerX, b.centerY), RawScreen(2_500, then.screen))
        val steps = StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), press), WordHash("t")).also { m -> events.forEach(m::add) }.finish()
        assertThat(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PICK_DATE).inOrder()
        return task(steps)
    }

    private fun task(steps: List<Step>) = Task("t", "Book", steps, salt = "t", hasRun = true)

    /** A task whose day is [date], however it got there. */
    private fun Task.on(date: LocalDate?): Task =
        copy(steps = steps.map { if (it.kind == StepKind.PICK_DATE) it.copy(values = it.values.copy(date = date?.toString(), dateLabel = date?.dayOfMonth?.toString())) else it })

    private fun run(page: (YearMonth, LocalDate?) -> Sheet, opens: YearMonth, day: LocalDate, today: LocalDate? = day): kotlin.Pair<Booking, FakePhone> {
        val app = Booking(opens, page)
        val shownOn = LocalDate.of(2026, 12, 25)
        val phone = FakePhone(app)
        phone.run(show(page(december, null), shownOn, page(december, shownOn)).on(day), today = today)
        return app to phone
    }

    private fun path(from: YearMonth, day: LocalDate): List<String> {
        val away = (day.year - from.year) * 12 + day.monthValue - from.monthValue
        return List(kotlin.math.abs(away)) { if (away > 0) "next" else "back" } + "$day"
    }

    private val good = Pair("Previous month", "Next month")

    // ---- It gets there ----------------------------------------------------------------------------------------------

    @Test
    fun `the arrow is pressed until the month is there`() {
        val ways = listOf(
            december to LocalDate.of(2027, 1, 3),
            december to LocalDate.of(2027, 2, 28),
            december to LocalDate.of(2026, 11, 30),
            december to LocalDate.of(2027, 12, 6),
            YearMonth.of(2027, 1) to LocalDate.of(2026, 12, 17),
            YearMonth.of(2027, 2) to LocalDate.of(2027, 1, 31),
            YearMonth.of(2027, 6) to LocalDate.of(2026, 6, 1),
        )
        for ((opens, day) in ways) {
            for (greys in listOf(false, true)) {
                val (app, phone) = run({ m, c -> sheet(m, good, chosen = c, greys = greys) }, opens, day)
                // A grey day is the same day. Whoever sees it needs no arrow.
                val seen = greys && app.log == listOf("$day")
                if (!seen) assertWithMessage("$day from $opens, grey days $greys").that(app.log).containsExactlyElementsIn(path(opens, day)).inOrder()
                assertThat(phone.questions).isEmpty()
                assertThat(phone.result).isInstanceOf(RunResult.Done::class.java)
            }
        }
    }

    @Test
    fun `whatever the arrows are called`() {
        fun name(m: YearMonth, by: Long, style: TextStyle = TextStyle.FULL) = m.plusMonths(by).month.getDisplayName(style, Locale.ENGLISH)
        val pairs = mapOf(
            "words" to good,
            "words, short" to Pair("Previous", "Next"),
            "words of material design" to Pair("Change to previous month", "Change to next month"),
            "words of a web kit" to Pair("Move backward to switch to the previous month.", "Move forward to switch to the next month."),
            "Go to" to Pair("Go to the Previous Month", "Go to the Next Month"),
            "Russian" to Pair("Предыдущий месяц", "Следующий месяц"),
            "Russian, longer" to Pair("Перейти к предыдущему месяцу", "Перейти к следующему месяцу"),
            "Hebrew" to Pair("החודש הקודם", "החודש הבא"),
            "Ukrainian" to Pair("Попередній місяць", "Наступний місяць"),
            "German" to Pair("Vorheriger Monat", "Nächster Monat"),
            "Spanish" to Pair("Mes anterior", "Mes siguiente"),
            "French" to Pair("Mois précédent", "Mois suivant"),
            "Italian" to Pair("Mese precedente", "Mese successivo"),
            "Polish" to Pair("Poprzedni miesiąc", "Następny miesiąc"),
            "Turkish" to Pair("Önceki ay", "Sonraki ay"),
            "angles" to Pair("‹", "›", signs = true),
            "less and more" to Pair("<", ">", signs = true),
            "arrows" to Pair("←", "→", signs = true),
            "double angles" to Pair("«", "»", signs = true),
            "the names of icons" to Pair("chevron_left", "chevron_right", signs = true),
            "the months themselves" to Pair({ Arrow(text = name(it, -1)) }, { Arrow(text = name(it, 1)) }),
            "the months themselves, short" to Pair({ Arrow(text = name(it, -1, TextStyle.SHORT)) }, { Arrow(text = name(it, 1, TextStyle.SHORT)) }),
            "the months with their year" to
                Pair({ m -> m.minusMonths(1).let { Arrow(text = "${english(it)} ${it.year}") } }, { m -> m.plusMonths(1).let { Arrow(text = "${english(it)} ${it.year}") } }),
            "a sign and the month" to Pair({ Arrow(text = "‹ ${name(it, -1)}") }, { Arrow(text = "${name(it, 1)} ›") }),
            "a sign, and words for the blind" to Pair({ Arrow("‹", "Previous month") }, { Arrow("›", "Next month") }),
            "words and the month" to Pair({ Arrow(says = "Previous month, ${name(it, -1)}") }, { Arrow(says = "Next month, ${name(it, 1)}") }),
            "only an id" to Pair({ Arrow(id = "btn_prev_month") }, { Arrow(id = "btn_next_month") }),
            "only an id of a computer" to Pair({ Arrow(id = "calendarPrevious") }, { Arrow(id = "calendarNext") }),
            "a language it doesn't know, but an id" to Pair({ Arrow(text = "前月", id = "month_previous") }, { Arrow(text = "翌月", id = "month_next") }),
        )
        for ((what, pair) in pairs) {
            for (place in Place.entries) {
                for ((opens, day) in listOf(december to LocalDate.of(2027, 2, 14), YearMonth.of(2027, 1) to LocalDate.of(2026, 11, 5))) {
                    val (app, phone) = run({ m, c -> sheet(m, pair, place, chosen = c) }, opens, day)
                    assertWithMessage("$what, $place, asked ${phone.questions.size}").that(app.log).containsExactlyElementsIn(path(opens, day)).inOrder()
                }
            }
        }
    }

    @Test
    fun `days that say their whole date, like on a web page`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, says = { "${it.dayOfMonth} ${it.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}, free" }, chosen = c, week = false) }
        for ((opens, day) in listOf(december to LocalDate.of(2027, 1, 14), YearMonth.of(2027, 1) to LocalDate.of(2026, 12, 17))) {
            assertWithMessage("$day").that(run(page, opens, day).first.log).containsExactlyElementsIn(path(opens, day)).inOrder()
        }
    }

    @Test
    fun `a page without a year means the nearest one`() {
        for (week in listOf(true, false)) {
            val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, heading = english(m), week = week, chosen = c) }
            for (day in listOf(LocalDate.of(2027, 1, 3), LocalDate.of(2027, 8, 9), LocalDate.of(2026, 10, 1))) {
                val (app, phone) = run(page, december, day, today = LocalDate.of(2026, 12, 28))
                // Without the names of the week the October of the show may as well have been the next one.
                val isClear = week || day.year == 2027
                assertWithMessage("$day, names of the week $week").that(app.log).containsExactlyElementsIn(if (isClear) path(december, day) else emptyList()).inOrder()
                assertWithMessage("$day, names of the week $week").that(phone.questions).hasSize(if (isClear) 0 else 1)
            }
            // Half a year away it may be the last June or the next one, and only the names of the week can tell.
            val (app, phone) = run(page, YearMonth.of(2027, 6), LocalDate.of(2027, 5, 9), today = LocalDate.of(2026, 12, 28))
            assertWithMessage("names of the week $week").that(app.log).containsExactlyElementsIn(if (week) listOf("back", "2027-05-09") else emptyList<String>()).inOrder()
            assertThat(phone.questions).hasSize(if (week) 0 else 1)
        }
    }

    @Test
    fun `it is no step, isn't counted, isn't learned and sends nothing`() {
        val shownOn = LocalDate.of(2026, 12, 25)
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val task = show(page(december, null), shownOn, page(december, shownOn)).on(LocalDate.of(2027, 3, 3))
        val far = FakePhone(Booking(december, page))
        val near = FakePhone(Booking(YearMonth.of(2027, 3), page))
        val a = far.run(task, today = shownOn) as RunResult.Done
        val b = near.run(task, today = shownOn) as RunResult.Done
        assertThat(far.pressed).containsExactly("next", "next", "next", "2027-03-03").inOrder()
        assertThat(a.steps).isEqualTo(b.steps)
        assertThat(a.sent).isEmpty()
        assertThat(far.saved?.steps).isEqualTo(near.saved?.steps)
        val arrows = far.effects.filterIsInstance<RunEffect.Act>().filter { it.action is Action.Press }.dropLast(1)
        assertThat(arrows.map { it.step }.toSet()).containsExactly(null)
        assertThat(far.effects.filterIsInstance<RunEffect.Progress>()).hasSize(near.effects.filterIsInstance<RunEffect.Progress>().size)
    }

    @Test
    fun `a slow page is waited for, and the arrow is pressed once for every month`() {
        for (late in listOf(200L, 900L, 3_000L, 6_500L)) {
            val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
            val shownOn = LocalDate.of(2026, 12, 25)
            val app = Booking(december, page).apply { this.late = late }
            FakePhone(app).run(show(page(december, null), shownOn, page(december, shownOn)).on(LocalDate.of(2027, 2, 9)), today = shownOn)
            assertWithMessage("$late").that(app.log).containsExactly("next", "next", "2027-02-09").inOrder()
        }
    }

    /** The user opens the calendar, presses the arrow once and then the day. */
    private fun showArrow(opens: YearMonth, name: String, day: LocalDate): Task {
        val first = sheet(opens, good)
        val arrow = first.screen.nodes.first { it.description == name }.box
        val second = sheet(YearMonth.from(day), good)
        val cell = second.screen.nodes[second.days.entries.first { it.value == day }.key].box
        val events = listOf(
            RawScreen(1_000, home),
            RawScreen(1_400, first.screen),
            RawTouch(2_100, TouchKind.TAP, arrow.centerX, arrow.centerY),
            RawScreen(2_500, second.screen),
            RawTouch(3_400, TouchKind.TAP, cell.centerX, cell.centerY),
            RawScreen(3_900, sheet(YearMonth.from(day), good, chosen = day).screen),
        )
        val steps = StepMaker(ShowContext("com.zqh7y.showonce", setOf("com.home"), day), WordHash("t")).also { m -> events.forEach(m::add) }.finish()
        assertThat(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS, StepKind.PICK_DATE).inOrder()
        assertThat(steps[2].values.date).isEqualTo("$day")
        return task(steps)
    }

    @Test
    fun `the user showed the arrow, and now it leads too far`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val shown = LocalDate.of(2027, 1, 17)
        val task = showArrow(december, "Next month", shown)
        for ((opens, log) in listOf(
            december to listOf("next", "$shown"),
            YearMonth.of(2027, 1) to listOf("next", "back", "$shown"),
            YearMonth.of(2026, 10) to listOf("next", "next", "next", "$shown"),
        )) {
            val app = Booking(opens, page)
            FakePhone(app).run(task, today = LocalDate.of(2026, 12, 28))
            assertWithMessage("opens with $opens").that(app.log).containsExactlyElementsIn(log).inOrder()
        }
    }

    // ---- Nothing is pressed when it isn't sure ------------------------------------------------------------------------

    private fun asks(what: String, opens: YearMonth, day: LocalDate, today: LocalDate? = day, log: List<String> = emptyList(), page: (YearMonth, LocalDate?) -> Sheet) {
        val (app, phone) = run(page, opens, day, today)
        assertWithMessage(what).that(app.log).containsExactlyElementsIn(log).inOrder()
        assertWithMessage(what).that(phone.questions).hasSize(1)
        assertWithMessage(what).that(phone.questions.single()).isInstanceOf(Question.Show::class.java)
    }

    private val january14 = LocalDate.of(2027, 1, 14)
    private val november5 = LocalDate.of(2026, 11, 5)

    @Test
    fun `an arrow has to say where it leads`() {
        val nothing = mapOf(
            "no arrow at all" to Pair({ null }, { null }),
            "no name" to Pair({ Arrow() }, { Arrow() }),
            "no name, and an id that says nothing" to Pair({ Arrow(id = "button1") }, { Arrow(id = "button2") }),
            "a year" to Pair("Previous year", "Next year"),
            "a week" to Pair("Previous week", "Next week"),
            "something of the next month" to Pair("Previous month: 20 guests", "Next month 20% off"),
            "a visit" to Pair("Previous visit", "Next visit"),
            "another month" to Pair({ Arrow(text = "March") }, { Arrow(text = "August") }),
            "both ways at once" to Pair("Back to the next month", "Next or previous month"),
            "words that mean something else, and an id" to Pair({ Arrow(text = "Delete", id = "prev_month") }, { Arrow(text = "Send", id = "next_month") }),
            "an id of a year" to Pair({ Arrow("‹", id = "calendar_prev_year") }, { Arrow("›", id = "calendar_next_year") }),
            "the sign says the opposite" to Pair({ Arrow("›", "Previous month") }, { Arrow("‹", "Next month") }),
        )
        for ((what, pair) in nothing) {
            for (day in listOf(january14, november5)) asks(what, december, day) { m, c -> sheet(m, pair, chosen = c) }
        }
    }

    /** The days say their month themselves, and there is no heading. The first thing above them are the buttons of the browser. */
    @Test
    fun `the buttons of a browser don't turn the calendar in the page`() {
        fun page(inside: Boolean) = { m: YearMonth, c: LocalDate? ->
            val days = LinkedHashMap<Int, LocalDate>()
            val arrows = LinkedHashMap<Int, Int>()
            val s = screen("com.browser") {
                fun buttons(box: (Int) -> Box) {
                    arrows[button(description = "Back", box = box(0))] = -1
                    arrows[button(description = "Forward", box = box(1))] = 1
                }
                if (!inside) buttons { Box(40 + it * 200, 200, 200 + it * 200, 320) }
                group(role = Role.WEB, box = Box(0, 330, 1_080, 2_300)) {
                    if (inside) buttons { Box(40 + it * 200, 335, 200 + it * 200, 395) }
                    for (d in 1..m.lengthOfMonth()) {
                        val i = m.atDay(1).dayOfWeek.value + d - 2
                        days[button("$d ${english(m)} ${m.year}", box = Box(40 + i % 7 * 140, 400 + i / 7 * 130, 180 + i % 7 * 140, 530 + i / 7 * 130))] = m.atDay(d)
                    }
                    text("Chosen: ${c ?: "nothing"}", box = Box(40, 1_700, 900, 1_760))
                }
            }
            Sheet(s, days, arrows)
        }
        for (day in listOf(january14, november5)) {
            asks("outside", december, day, page = page(inside = false))
            assertThat(run(page(inside = true), december, day).first.log).containsExactlyElementsIn(path(december, day)).inOrder()
        }
    }

    /** "28" at the edge of January is there to fill the line. Many calendars don't let anybody press it. */
    @Test
    fun `a grey day of the next month that can't be pressed is no reason to wait`() {
        for ((opens, day) in listOf(YearMonth.of(2027, 1) to LocalDate.of(2026, 12, 28), december to LocalDate.of(2027, 1, 2))) {
            val grey = { m: YearMonth, c: LocalDate? -> sheet(m, good, greys = true, chosen = c, closed = { YearMonth.from(it) != m }) }
            val (app, phone) = run(grey, opens, day)
            assertWithMessage("$day from $opens").that(app.log).containsExactlyElementsIn(path(opens, day)).inOrder()
            assertThat(phone.questions).isEmpty()
            // This one can be pressed right there.
            val open = { m: YearMonth, c: LocalDate? -> sheet(m, good, greys = true, chosen = c) }
            assertWithMessage("$day from $opens").that(run(open, opens, day).first.log).containsExactly("$day")
            asks("no arrow, $day", opens, day) { m, c -> sheet(m, Pair({ null }, { null }), greys = true, chosen = c, closed = { YearMonth.from(it) != m }) }
        }
    }

    /** Going back would lead out of the calendar, and scrolling away from the days. */
    @Test
    fun `the month is there and the day isn't, so the user is asked and nothing else happens`() {
        val gone = { m: YearMonth, c: LocalDate? ->
            sheet(m, good, chosen = c, says = { if (it == january14) "" else "${it.dayOfMonth} ${english(YearMonth.from(it))} ${it.year}" })
        }
        val closed = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c, closed = { it == january14 }) }
        for (page in listOf(gone, closed)) {
            val (app, phone) = run(page, december, january14)
            assertThat(app.log).containsExactly("next")
            assertThat(phone.questions).hasSize(1)
        }
    }

    @Test
    fun `an arrow that can't be pressed, and the end of the calendar`() {
        val closed = Pair({ Arrow(says = "Previous month", enabled = false) }, { Arrow(says = "Next month", enabled = false) })
        for (day in listOf(january14, november5)) asks("closed", december, day) { m, c -> sheet(m, closed, chosen = c) }
        val end = Pair({ Arrow(says = "Previous month") }, { Arrow(says = "Next month", enabled = it < YearMonth.of(2027, 2)) })
        asks("the end", december, LocalDate.of(2027, 4, 4), log = listOf("next", "next")) { m, c -> sheet(m, end, chosen = c) }
    }

    @Test
    fun `two arrows to the same side`() {
        val line = { y: Int -> Box(780, y, 900, y + 120) }
        for ((says, box) in listOf("Next month" to line(200), "January" to line(200), "Next month" to Box(700, 1_080, 1_040, 1_200))) {
            asks("$says at $box", december, january14) { m, c -> sheet(m, good, chosen = c) { button(says, box = box) } }
        }
    }

    @Test
    fun `Next below the calendar belongs to the form, and Back above it to the page`() {
        val forms = mapOf<String, ScreenBuilder.(YearMonth) -> Unit>(
            "right below" to {
                button("Back", id = "back", box = Box(40, 1_330, 500, 1_450))
                button("Next", id = "next", box = Box(560, 1_330, 1_040, 1_450))
            },
            "at the end of the page" to {
                button("Previous", box = Box(40, 2_200, 500, 2_340))
                button("Next", box = Box(560, 2_200, 1_040, 2_340))
            },
            "right below, with an id" to {
                button("Back", id = "calendar_previous", box = Box(40, 1_080, 500, 1_200))
                button("Continue", id = "calendar_next", box = Box(560, 1_080, 1_040, 1_200))
            },
            "next month at the end of the page" to {
                button("Previous month", box = Box(40, 2_200, 500, 2_340))
                button("Next month", box = Box(560, 2_200, 1_040, 2_340))
            },
            "next month in an ad" to {
                group(box = Box(0, 1_060, 1_080, 1_250)) {
                    text("Sponsored", box = Box(40, 1_065, 300, 1_100))
                    button("Previous month", box = Box(40, 1_110, 500, 1_240))
                    button("Next month", box = Box(560, 1_110, 1_040, 1_240))
                }
            },
            "in the bar of the page" to {
                icon("Back", box = Box(0, 60, 40, 180))
                button("Next", box = Box(800, 60, 1_040, 180))
            },
            "arrows at the end of the page" to {
                button("←", box = Box(40, 2_200, 500, 2_340))
                button("→", box = Box(560, 2_200, 1_040, 2_340))
            },
        )
        val none = Pair({ null }, { null })
        for ((what, form) in forms) {
            for (day in listOf(january14, november5)) {
                asks("$what, $day", december, day) { m, c -> sheet(m, none, chosen = c, more = form) }
                // With an arrow of its own the calendar is turned all the same.
                val (app, _) = run({ m, c -> sheet(m, good, chosen = c, more = form) }, december, day)
                assertWithMessage("$what, $day").that(app.log).containsExactlyElementsIn(path(december, day)).inOrder()
            }
        }
    }

    @Test
    fun `Tuesday is called like March in Spanish, and it is no arrow`() {
        val week: ScreenBuilder.(YearMonth) -> Unit = {
            "lun mar mié jue vie sáb dom".split(' ').forEachIndexed { i, name -> button(name, box = Box(70 + i * 140, 330, 150 + i * 140, 380)) }
        }
        asks("no arrow", YearMonth.of(2027, 2), LocalDate.of(2027, 3, 9)) { m, c -> sheet(m, Pair({ null }, { null }), week = false, chosen = c, more = week) }
        val (app, _) = run({ m, c -> sheet(m, good, week = false, chosen = c, more = week) }, YearMonth.of(2027, 2), LocalDate.of(2027, 3, 9))
        assertThat(app.log).containsExactly("next", "2027-03-09").inOrder()
    }

    @Test
    fun `a frame around an arrow is no second arrow`() {
        for (says in listOf(null, "Next month")) {
            val page = { m: YearMonth, c: LocalDate? ->
                lateinit var inner: kotlin.Pair<Int, Int>
                val s = sheet(m, Pair({ null }, { null }), chosen = c) {
                    group(clickable = true, description = says, id = "frame", box = Box(780, 180, 1_060, 340)) {
                        inner = button("Next month", box = Box(800, 200, 1_040, 320)) to 1
                    }
                }
                Sheet(s.screen, s.days, mapOf(inner))
            }
            val (app, _) = run(page, december, LocalDate.of(2027, 2, 14))
            assertWithMessage("The frame says $says").that(app.log).containsExactly("next", "next", "2027-02-14").inOrder()
        }
    }

    /** The bar of the page is called like the month, and the first thing in it leads out of the calendar. */
    @Test
    fun `the way back out of the page is no arrow to the month before`() {
        for (out in listOf(Arrow("←"), Arrow("‹"), Arrow("<"), Arrow(says = "Back"), Arrow(says = "Navigate up"), Arrow(says = "Назад"), Arrow(says = "חזרה"), Arrow(id = "back"))) {
            asks("${out.text} ${out.says} alone", december, november5) { m, c -> sheet(m, Pair({ out }, { null }), chosen = c) }
            asks("${out.text} ${out.says} and an arrow to the next month", december, november5) { m, c -> sheet(m, Pair({ out }, { Arrow(says = "Next month") }), chosen = c) }
            // The real arrows stand behind the month.
            val (app, _) = run({ m, c -> sheet(m, good, Place.BEHIND, chosen = c) { button(out.text, description = out.says, box = Place.AROUND.back) } }, december, november5)
            assertWithMessage("${out.text} ${out.says} and arrows").that(app.log).containsExactlyElementsIn(path(december, november5)).inOrder()
        }
        for (form in listOf("Next", "Далее", "הבא", "Weiter")) {
            asks("$form alone", december, january14) { m, c -> sheet(m, Pair({ null }, { Arrow(text = form) }), chosen = c) }
        }
    }

    @Test
    fun `from right to left a sign alone says nothing`() {
        for ((back, next) in listOf("›" to "‹", "‹" to "›", ">" to "<", "→" to "←", "←" to "→")) {
            for (day in listOf(january14, november5)) {
                asks("$back $next", december, day) { m, c -> sheet(m, Pair(back, next, signs = true), rtl = true, chosen = c) }
            }
            val words = Pair({ Arrow(back, "החודש הקודם") }, { Arrow(next, "החודש הבא") })
            val ids = Pair({ Arrow(back, id = "prev_month") }, { Arrow(next, id = "next_month") })
            for (pair in listOf(words, ids)) {
                for (day in listOf(january14, november5)) {
                    val (app, _) = run({ m, c -> sheet(m, pair, rtl = true, chosen = c) }, december, day)
                    assertWithMessage("$back $next").that(app.log).containsExactlyElementsIn(path(december, day)).inOrder()
                }
            }
        }
    }

    /** "Always December 25", and it is August. Nobody can say if that is the last one or the next one. */
    @Test
    fun `a day that is long over is asked about`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val christmas = LocalDate.of(2026, 12, 25)
        for (month in 6..12) {
            val today = LocalDate.of(2027, month, 20)
            asks("$today", YearMonth.from(today), christmas, today, page = page)
        }
        for (month in 1..5) {
            val today = LocalDate.of(2027, month, 20)
            val (app, _) = run(page, YearMonth.from(today), christmas, today)
            assertWithMessage("$today").that(app.log).containsExactlyElementsIn(path(YearMonth.from(today), christmas)).inOrder()
        }
    }

    /** Some buttons only listen to a finger. Others say no and do it all the same. */
    @Test
    fun `an arrow that says no is pressed by a finger, but only if nothing happened`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val shownOn = LocalDate.of(2026, 12, 25)
        val task = show(page(december, null), shownOn, page(december, shownOn)).on(LocalDate.of(2027, 2, 9))
        for (isDone in listOf(true, false)) {
            val app = Booking(december, page)
            val phone = FakePhone(app)
            val no = { a: Action -> Outcome.REFUSED.takeIf { a is Action.Press && !a.byFinger && a.node in page(app.month, null).arrows } }
            if (isDone) phone.says = no else phone.outcome = no
            phone.run(task, today = shownOn)
            assertWithMessage("done all the same: $isDone").that(app.log).containsExactly("next", "next", "2027-02-09").inOrder()
            assertThat(phone.questions).isEmpty()
        }
    }

    @Test
    fun `a page that doesn't turn, turns by two, or turns the other way`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val shownOn = LocalDate.of(2026, 12, 25)
        val task = show(page(december, null), shownOn, page(december, shownOn))
        val ways = mapOf<String, (YearMonth, Int) -> YearMonth>(
            "not at all" to { m, _ -> m },
            "by two" to { m, by -> m.plusMonths(2L * by) },
            "the other way" to { m, by -> m.minusMonths(by.toLong()) },
            "by a year" to { m, by -> m.plusYears(by.toLong()) },
        )
        for ((what, way) in ways) {
            for (day in listOf(january14, LocalDate.of(2027, 5, 6))) {
                val app = Booking(december, page, way)
                val phone = FakePhone(app)
                phone.run(task.on(day), today = shownOn)
                assertWithMessage("$what, $day").that(app.log).containsExactly("next")
                assertWithMessage("$what, $day").that(phone.questions).hasSize(1)
            }
        }
    }

    @Test
    fun `too far away, or a month nobody knows`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        asks("13 months later", december, LocalDate.of(2028, 1, 3), page = page)
        asks("13 months ago", december, LocalDate.of(2025, 11, 3), page = page)
        val noYear = { m: YearMonth, c: LocalDate? -> sheet(m, good, heading = english(m), week = false, chosen = c) }
        asks("no year, and nobody knows what day it is", december, january14, today = null, page = noYear)
        // Seven columns show that the days fit their month. With five of them nobody would notice that the heading was quicker than the days.
        val workdays = { m: YearMonth, c: LocalDate? -> sheet(m, good, week = false, hidden = { it.dayOfWeek.value > 5 }, chosen = c) }
        asks("only the days from Monday to Friday, without their names", december, january14, page = workdays)
    }

    /**
     * Its heading changes at once, and the days only a while later. A day that is pressed until then belongs to the old month.
     * @param daysFirst the other way round
     */
    private inner class Slow(opens: YearMonth, val behind: Long, val week: Boolean, val arrows: Pair = good, val daysFirst: Boolean = false) : World() {
        var month = opens
        private var late = opens
        private var lateAt = 0L
        var chosen: LocalDate? = null

        fun here(now: Long): Sheet {
            if (now >= lateAt) late = month
            return sheet(if (daysFirst) late else month, arrows, grid = if (daysFirst) month else late, week = week, chosen = chosen)
        }

        override fun screen(now: Long): Screen = here(now).screen

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a !is Action.Press) return
            val s = here(now)
            s.days[node]?.let { day -> chosen = day.also { note("$it") } }
            s.arrows[node]?.let {
                month = month.plusMonths(it.toLong())
                lateAt = now + behind
                note(if (it > 0) "next" else "back")
            }
        }
    }

    private val slowWays = listOf(
        december to LocalDate.of(2027, 2, 9),
        december to LocalDate.of(2026, 11, 14),
        // February 2027 has four whole weeks, so the first 28 days of March stand where those of February stood.
        YearMonth.of(2027, 2) to LocalDate.of(2027, 3, 9),
        YearMonth.of(2027, 3) to LocalDate.of(2027, 2, 9),
        YearMonth.of(2027, 1) to LocalDate.of(2027, 3, 30),
    )

    @Test
    fun `the heading is quicker than the days`() {
        val shownOn = LocalDate.of(2026, 12, 25)
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val task = show(page(december, null), shownOn, page(december, shownOn))
        for (week in listOf(true, false)) {
            for (behind in listOf(200L, 1_000L, 4_000L)) {
                for ((opens, day) in slowWays) {
                    val app = Slow(opens, behind, week)
                    FakePhone(app).run(task.on(day), today = day)
                    assertWithMessage("$day from $opens, names of the week $week, $behind ms behind").that(app.log).containsExactlyElementsIn(path(opens, day)).inOrder()
                }
                // The days never come.
                val app = Slow(december, 1_000_000L, week)
                val phone = FakePhone(app)
                phone.run(task.on(january14), today = january14)
                assertThat(app.log).containsExactly("next")
                assertThat(phone.questions).hasSize(1)
            }
        }
    }

    @Test
    fun `the heading is quicker than the days after a press that was shown, or after one by the user`() {
        for (week in listOf(true, false)) {
            for (behind in listOf(200L, 1_000L, 4_000L)) {
                for ((opens, day) in slowWays.filter { (opens, day) -> path(opens, day).size == 2 }) {
                    val arrow = if (YearMonth.from(day) > opens) "Next month" else "Previous month"
                    val steps = showArrow(opens, arrow, day)
                    val shown = Slow(opens, behind, week)
                    FakePhone(shown).run(steps, today = day)
                    assertWithMessage("shown: $day from $opens, names of the week $week, $behind ms behind").that(shown.log).containsExactlyElementsIn(path(opens, day)).inOrder()

                    // The app doesn't know this arrow, so the user presses it.
                    val unclear = Slow(opens, behind, week, Pair("Flip left", "Flip right"))
                    val phone = FakePhone(unclear)
                    phone.onAsk = { _, p -> listOf(p.user(if (arrow == "Next month") "Flip right" else "Flip left")) }
                    phone.run(steps.copy(steps = steps.steps.filter { it.kind != StepKind.PRESS }), today = day)
                    val (way, last) = path(opens, day)
                    assertWithMessage("user: $day from $opens, names of the week $week, $behind ms behind").that(unclear.log).containsExactly("user:$way", last).inOrder()
                }
            }
        }
    }

    @Test
    fun `the days are quicker than the heading`() {
        for (behind in listOf(200L, 1_000L, 4_000L)) {
            for (week in listOf(true, false)) {
                for ((opens, day) in slowWays) {
                    val app = Slow(opens, behind, week, daysFirst = true)
                    val shownOn = LocalDate.of(2026, 12, 25)
                    FakePhone(app).run(show(sheet(december, good), shownOn, sheet(december, good, chosen = shownOn)).on(day), today = day)
                    assertWithMessage("$day from $opens, names of the week $week, $behind ms behind").that(app.log).containsExactlyElementsIn(path(opens, day)).inOrder()
                }
            }
            // Until the heading is there, the page seems to show the month before the arrow that was shown.
            for ((opens, day) in slowWays.filter { (opens, day) -> path(opens, day).size == 2 }) {
                val app = Slow(opens, behind, week = false, daysFirst = true)
                val phone = FakePhone(app)
                phone.run(showArrow(opens, if (YearMonth.from(day) > opens) "Next month" else "Previous month", day), today = day)
                // "February" above 31 days: nobody waits long for that to get better.
                val asks = behind == 4_000L && day.monthValue == 3
                assertWithMessage("shown: $day from $opens, $behind ms behind").that(app.log).containsExactlyElementsIn(path(opens, day).take(if (asks) 1 else 2)).inOrder()
                assertThat(phone.questions).hasSize(if (asks) 1 else 0)
            }
        }
    }

    /** The arrow of the show leads away from the day this time. Now the 9th under the old name is the 9th of another month. */
    @Test
    fun `a day under the name of the month before is never pressed`() {
        for (behind in listOf(200L, 700L, 1_000L, 4_000L)) {
            for (week in listOf(true, false)) {
                for ((opens, by) in listOf(december to 1L, december to -1L, YearMonth.of(2027, 2) to 1L, YearMonth.of(2027, 3) to -1L, YearMonth.of(2028, 2) to 1L)) {
                    val shown = opens.plusMonths(by).atDay(9)
                    val day = opens.atDay(9)
                    val task = showArrow(opens, if (by > 0) "Next month" else "Previous month", shown).on(day)
                    val app = Slow(opens, behind, week, daysFirst = true)
                    val phone = FakePhone(app)
                    phone.run(task, today = day)
                    val there = if (by > 0) "next" else "back"
                    val what = "$day from $opens, names of the week $week, $behind ms behind"
                    assertWithMessage(what).that(app.log.filter { it != "next" && it != "back" } - "$day").isEmpty()
                    if (phone.questions.isEmpty()) {
                        assertWithMessage(what).that(app.log).containsExactly(there, if (by > 0) "back" else "next", "$day").inOrder()
                    } else {
                        assertWithMessage(what).that(app.log).containsExactly(there)
                    }
                    if (behind < 1_000) assertWithMessage(what).that(phone.questions).isEmpty()
                }
            }
        }
    }

    @Test
    fun `a calendar that goes to today by itself needs no arrow`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val shownOn = LocalDate.of(2026, 12, 25)
        val app = object : World() {
            private val real = Booking(december, page)

            // It opens with the month of the last time.
            private fun world(now: Long) = if (now < 1_900) page(YearMonth.of(2026, 10), null).screen else real.screen(now)
            override fun screen(now: Long): Screen = world(now)
            override fun act(a: Action, on: Screen, node: Int?, now: Long) {
                if (a is Action.Open) return
                real.act(a, on, node, now)
                note(real.log.last())
            }
        }
        FakePhone(app).run(show(page(december, null), shownOn, page(december, shownOn)), today = shownOn)
        assertThat(app.log).containsExactly("$shownOn")
    }

    @Test
    fun `two months on a page, below each other and side by side`() {
        for (beside in listOf(true, false)) {
            for (step in listOf(1L, 2L)) {
                val page = { first: YearMonth, c: LocalDate? ->
                    val days = LinkedHashMap<Int, LocalDate>()
                    val arrows = LinkedHashMap<Int, Int>()
                    val s = screen("com.book", title = "Book") {
                        text("Choose a day", id = "title", box = Box(40, 100, 700, 170))
                        arrows[button("‹", box = Box(0, 200, 60, 320))] = -1
                        arrows[button("›", box = Box(1_020, 200, 1_080, 320))] = 1
                        listOf(first, first.plusMonths(1)).forEachIndexed { k, m ->
                            val left = if (beside) 30 + k * 520 else 40
                            val top = if (beside) 200 else 200 + k * 1_000
                            val wide = if (beside) 70 else 140
                            text("${english(m)} ${m.year}", box = Box(left + 50, top + 30, left + 350, top + 90))
                            val before = m.atDay(1).dayOfWeek.value - 1
                            for (d in 1..m.lengthOfMonth()) {
                                val i = before + d - 1
                                val x = left + i % 7 * wide
                                val y = top + 150 + i / 7 * 130
                                days[button("$d", box = Box(x, y, x + wide, y + 130))] = m.atDay(d)
                            }
                        }
                        text("Chosen: ${c ?: "nothing"}", id = "info", box = Box(40, 2_300, 700, 2_360))
                    }
                    Sheet(s, days, arrows)
                }
                val shownOn = LocalDate.of(2026, 12, 25)
                val task = show(page(december, null), shownOn, page(december, shownOn))
                for ((day, log) in mapOf(
                    LocalDate.of(2027, 1, 14) to emptyList(),
                    LocalDate.of(2027, 2, 14) to listOf("next"),
                    LocalDate.of(2027, 3, 14) to if (step == 1L) listOf("next", "next") else listOf("next"),
                    LocalDate.of(2027, 5, 14) to List(if (step == 1L) 4 else 2) { "next" },
                    LocalDate.of(2026, 10, 14) to List(if (step == 1L) 2 else 1) { "back" },
                )) {
                    val app = Booking(december, page) { m, by -> m.plusMonths(step * by) }
                    FakePhone(app).run(task.on(day), today = LocalDate.of(2026, 12, 20))
                    assertWithMessage("$day, side by side $beside, $step months further").that(app.log).containsExactlyElementsIn(log + "$day").inOrder()
                }
            }
        }
    }

    @Test
    fun `the user turns the pages himself after a question, and the app doesn't do it too`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val shownOn = LocalDate.of(2026, 12, 25)
        // The arrow works only for a finger.
        lateinit var app: Booking
        app = Booking(december, page) { m, by -> if (app.byUser) m.plusMonths(by.toLong()) else m }
        val phone = FakePhone(app)
        phone.onAsk = { _, p -> listOf(p.user("Next month")) }
        phone.run(show(page(december, null), shownOn, page(december, shownOn)).on(LocalDate.of(2027, 3, 3)), today = shownOn)
        assertThat(app.log).containsExactly("next", "user:next", "user:next", "user:next", "2027-03-03").inOrder()
    }

    /** Which day it is belongs to him. The way there is no work for a person. */
    @Test
    fun `a day that the user picks himself, some pages away`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val shownOn = LocalDate.of(2026, 12, 25)
        val app = Booking(december, page)
        val phone = FakePhone(app)
        phone.onTurn = { _, p -> listOf(p.user("14")) }
        val shown = show(page(december, null), shownOn, page(december, shownOn)).on(LocalDate.of(2027, 2, 14))
        val his = shown.steps.map { if (it.kind == StepKind.PICK_DATE) it.copy(doer = Doer.USER, values = it.values.copy(yourTurn = YourTurnReason.CHOSEN)) else it }
        phone.run(shown.copy(steps = his), today = shownOn)
        assertThat(app.log).containsExactly("next", "next", "user:2027-02-14").inOrder()
        assertThat(phone.turns).hasSize(1)
        assertThat(phone.questions).isEmpty()
        assertThat(phone.result).isInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `an arrow that moved in the last moment is pressed again`() {
        val page = { m: YearMonth, c: LocalDate? -> sheet(m, good, chosen = c) }
        val shownOn = LocalDate.of(2026, 12, 25)
        val app = Booking(december, page)
        var missed = 0
        val phone = FakePhone(app).apply { outcome = { a -> Outcome.CHANGED.takeIf { a is Action.Press && missed++ < 2 } } }
        phone.run(show(page(december, null), shownOn, page(december, shownOn)).on(january14), today = shownOn)
        assertThat(app.log).containsExactly("next", "$january14").inOrder()
        assertThat(phone.questions).isEmpty()
    }

    // ---- Whatever the page does ---------------------------------------------------------------------------------------

    /** Pages that turn too far, too late, the other way or not at all. Nothing but arrows and the one right day may be pressed. */
    @Test
    fun `never another day, whatever the page does`() {
        val names = listOf(
            good, Pair("Previous", "Next"), Pair("‹", "›", signs = true), Pair("←", "→", signs = true), Pair("Back", "Next"),
            Pair("Следующий месяц", "Предыдущий месяц"), Pair("Next month", "Previous month"), Pair({ Arrow() }, { Arrow("›") }),
            Pair({ Arrow("‹", id = "prev_month") }, { Arrow("›", id = "next_month") }),
            Pair({ Arrow(text = english(it.minusMonths(1))) }, { Arrow(text = english(it.plusMonths(1))) }),
        )
        var arrived = 0
        repeat(ROUNDS) { seed ->
            val r = Random(seed)
            val pair = names.random(r)
            val place = Place.entries.random(r)
            val week = r.nextBoolean()
            val greys = r.nextBoolean()
            val rtl = r.nextInt(4) == 0
            val year = r.nextInt(4) != 0
            val whole = r.nextInt(5) == 0
            val honest = r.nextBoolean()
            val more: ScreenBuilder.(YearMonth) -> Unit = {
                if (seed % 2 == 0) button("Next", box = Box(560, 2_100, 1_040, 2_240))
                if (seed % 3 == 0) icon("Back", box = Box(0, 60, 40, 180))
                if (seed % 5 == 0) button("Next year", box = Box(780, 200, 900, 320))
                if (seed % 7 == 0) button("25", box = Box(40, 1_960, 240, 2_080))
                // Minutes, rooms or prices, right below the days or further down.
                val line = 5 + seed % 9
                if (seed % 4 == 1) for (i in 0..6) button("${(seed + i) % 31 + 1}", box = Box(40 + i * 140, 400 + line * 130, 180 + i * 140, 530 + line * 130))
            }
            val opens = YearMonth.of(2026, 1).plusMonths(r.nextLong(0, 36))
            val today = opens.plusMonths(r.nextLong(-1, 2)).atDay(r.nextInt(1, 29))
            val day = opens.plusMonths(r.nextLong(-4, 5)).let { it.atDay(r.nextInt(1, it.lengthOfMonth() + 1)) }

            val app = object : World() {
                var month = opens
                var heading = opens
                var days = opens
                var headingAt = 0L
                var daysAt = 0L
                var chosen: LocalDate? = null
                val wrong = ArrayList<String>()
                var presses = 0

                private fun here(now: Long): Sheet {
                    if (now >= headingAt) heading = month
                    if (now >= daysAt) days = month
                    val title = if (year) "${english(heading)} ${heading.year}" else english(heading)
                    val says: ((LocalDate) -> String)? = if (whole) ({ "${it.dayOfMonth} ${english(YearMonth.from(it))} ${it.year}" }) else null
                    return sheet(heading, pair, place, title, days, week, greys, rtl, chosen, says, { it.dayOfMonth % 13 == seed % 13 && seed % 4 == 0 }, more = more)
                }

                override fun screen(now: Long): Screen = here(now).screen

                override fun act(a: Action, on: Screen, node: Int?, now: Long) {
                    if (a !is Action.Press) return
                    val s = here(now)
                    val pressed = s.days[node]
                    val by = s.arrows[node]
                    when {
                        pressed != null -> {
                            chosen = pressed
                            if (pressed == day) arrived++ else wrong += "$pressed"
                        }

                        by != null -> {
                            presses++
                            val dice = if (honest) 0 else r.nextInt(8)
                            month = when (dice) {
                                1 -> month
                                2 -> month.plusMonths(2L * by)
                                3 -> month.minusMonths(by.toLong())
                                4 -> month.plusYears(by.toLong())
                                else -> month.plusMonths(by.toLong())
                            }
                            headingAt = now + r.nextLong(0, 2_500)
                            daysAt = if (r.nextBoolean()) headingAt else now + r.nextLong(0, 2_500)
                        }

                        else -> wrong += "'${Look(on).face(checkNotNull(node)).name}'"
                    }
                }
            }
            val shownOn = LocalDate.of(2026, 12, 24)
            val shown = { c: LocalDate? -> sheet(december, pair, place, week = week, greys = greys, rtl = rtl, chosen = c, more = more) }
            FakePhone(app).run(show(shown(null), shownOn, shown(shownOn)).on(day), today = today)
            assertWithMessage("seed $seed: $day from $opens, today $today").that(app.wrong).isEmpty()
            assertWithMessage("seed $seed").that(app.presses).isAtMost(12)
        }
        // The test would be worth nothing if it never got there.
        assertThat(arrived).isGreaterThan(ROUNDS / 4)
    }

    private companion object {
        const val ROUNDS = 800

        fun english(m: YearMonth): String = m.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    }
}
