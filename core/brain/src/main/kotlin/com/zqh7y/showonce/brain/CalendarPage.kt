package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Mark
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.min

/** What day it is, and which month a calendar most likely shows. Many pages don't say their year. */
class Today(val date: LocalDate, val page: YearMonth = YearMonth.from(date))

/** Pages with the days of a month. */
object CalendarPage {
    /** So many different days make a page a calendar. The seats of a cinema are many numbers, too, but every row begins with 1 again. */
    private const val ENOUGH = 20
    private const val WEEK = 7
    private const val SHORTEST = 28

    /** Nobody turns more pages than this to get to a day. */
    internal const val MOST_PAGES = 12

    /** Further away from the month it should be, "June" may as well be the June of another year. */
    private const val CLOSE = 3

    /** So many months later a day is still the nearest one with its name. */
    private const val JUST_OVER = 5L
    private const val YEARS = 4

    /** So many days of the months before and after fill the page up to six weeks. */
    private const val MOST_BEFORE = 7
    private const val MOST_AFTER = 14

    /** The numbers go on as if there were no end of the month, or they begin again after so many days. */
    private val lengths = setOf(0, 28, 29, 30, 31)

    /**
     * @param fills a grey day: it stands on the page of another month to fill the line up
     * @param weekday what stands above its column
     */
    internal class Day(val node: Int, val day: PageDay, val fills: Boolean, val weekday: DayOfWeek? = null) {
        fun isOn(date: LocalDate): Boolean = day.isOn(date) && mayBe(date)

        fun mayBe(date: LocalDate): Boolean = weekday == null || weekday == date.dayOfWeek
    }

    private class Cell(val node: Int, val box: Box, val day: PageDay) {
        val number: Int get() = day.number
    }

    internal class Heading(val node: Int, val month: PageMonth, val box: Box, val pressable: Boolean, val open: Boolean)

    /**
     * Days that stand together.
     * @param heading what names their month
     * @param isSpoken they say their month themselves
     * @param runsLeft the week begins on the right
     * @param isLoose they don't stand in weeks
     */
    internal class Grid(val days: List<Day>, val heading: Heading?, val isSpoken: Boolean, val runsLeft: Boolean, val isLoose: Boolean = false)

    /**
     * One month on a page.
     * @param month null when it isn't sure which one it is
     * @param isCertain the page says the year itself, or the names of the week do
     * @param places where the days stand, seen from the first one
     * @param week the days of the week from left to right
     */
    internal class Sheet(
        val grid: Grid,
        val month: YearMonth?,
        val isCertain: Boolean,
        val box: Box,
        val row: Int,
        private val places: Map<Int, Pair<Int, Int>>,
        private val week: List<DayOfWeek>?,
    ) {
        /** The days still stand where those of another month stood. */
        fun standsLike(o: Sheet): Boolean = month != o.month && o.month != null && places == o.places

        /** When none of its days is missing. */
        private val length: Int? = places.size.takeIf { it >= SHORTEST && it == places.keys.max() }

        /**
         * The week began on another day, or this month had 31 days before and 28 now. No calendar does that, so the days belong to
         * another month than the text above them.
         */
        fun contradicts(o: Sheet): Boolean {
            val hasOtherWeeks = week != null && o.week != null && week != o.week
            val hasOtherLength = month != null && month == o.month && length != null && o.length != null && length != o.length
            return hasOtherWeeks || hasOtherLength
        }
    }

    /** @param leadsTo the month the page shows when the arrow does what it says */
    internal class Turn(val arrow: Int, val leadsTo: YearMonth)

    /** The day number of the pressed thing, if it sits among many other days. */
    fun day(l: Look, node: Int): Int? = at(l, node)?.day?.number

    /** Something on a page of days that is no day itself: an arrow, or the name of the month. */
    internal fun isNoDay(l: Look, node: Int): Boolean = own(l, node) == null && days(l).isNotEmpty()

    private fun at(l: Look, node: Int): Day? = if (own(l, node) == null) null else days(l).firstOrNull { it.node == node || it.node == l.pressable(node) }

    /** The date of the pressed day. What the page doesn't say comes from [today], and from the day of the week above it. */
    fun dateOf(l: Look, node: Int, today: LocalDate): LocalDate? {
        val it = at(l, node) ?: return null
        val month = it.day.month ?: Months.on(l)?.takeIf { _ -> it.weekday == null }
        val now = YearMonth.from(today)
        val months = when {
            month == null -> (0L..24L).map(now::plusMonths)

            it.day.year != null -> listOf(YearMonth.of(it.day.year, month))

            else -> (today.year - 4..today.year + 4).map { y ->
                YearMonth.of(y, month)
            }.sortedBy { m -> abs((m.year - now.year) * 12 + m.monthValue - now.monthValue) }
        }
        val dates = months.filter { m -> it.day.number <= m.lengthOfMonth() }.map { m -> m.atDay(it.day.number) }
        return dates.firstOrNull(it::mayBe) ?: dates.firstOrNull()
    }

    /** All days of a page with everything the page says about them, or nothing when it is no calendar. */
    internal fun days(l: Look): List<Day> = l.calendar.flatMap { it.days }

    internal fun read(l: Look): List<Grid> {
        val cells = cells(l)
        val whole = cells.filter { it.day.month != null }
        val allSaid = whole.distinctBy { it.number to it.day.month }.size >= ENOUGH
        if (!allSaid && cells.distinctBy { it.number }.size < ENOUGH) return emptyList()
        // The numbers of the weeks stand next to the days, and nobody can press them.
        val grids = grids(cells.filter { l.screen.nodes[it.node].clickable }).ifEmpty { grids(cells) }
        val week = Weekdays.on(l)
        val headings = headings(l, week)
        // Chapters and levels are numbers as well, but above them there is no month and no Monday.
        val isMonth = grids.isNotEmpty() && (whole.isNotEmpty() || headings.isNotEmpty() || week.isNotEmpty() || Months.on(l, week) != null)
        if (!allSaid && !isMonth) return emptyList()
        val inGrids = grids.map { g -> dated(g, heading(l, g, grids, headings), week) }
        val done = inGrids.flatMap { it.days }.map { it.node }.toSet()
        // Only the days that are free, one below the other: those that say their month need no grid.
        val loose = whole.filter { it.node !in done }
        if (loose.isEmpty()) return inGrids
        val pressable = loose.filter { l.screen.nodes[it.node].clickable }.ifEmpty { loose }
        val days = loose.map { Day(it.node, it.day, fills = false) }
        return inGrids + Grid(days, heading(l, pressable, listOf(pressable), headings), isSpoken = true, runsLeft = false, isLoose = true)
    }

    // ---- From month to month ------------------------------------------------------------------------------------------

    /** The months of a page, each with where it stands. Nothing when it is no calendar. */
    internal fun sheets(l: Look, today: Today?): List<Sheet> =
        l.calendar.let { all -> all.filterNot { it.isLoose }.ifEmpty { all } }.mapNotNull { sheet(l, it, today) }

    private fun sheet(l: Look, g: Grid, today: Today?): Sheet? {
        val nodes = l.screen.nodes
        val own = g.days.filter { !it.fills && (!g.isLoose || nodes[it.node].clickable) }.distinctBy { it.day.number }.sortedBy { it.day.number }
        if (own.isEmpty()) return null
        val boxes = own.map { nodes[it.node].box }
        val columns = rows(own, { nodes[it.node].box.centerX }, { nodes[it.node].box.width })
        val said = month(own, today)
        val week = said?.takeIf {
            columns.size == WEEK
        }?.let { m -> columns.mapNotNull { c -> c.map { m.atDay(it.day.number).dayOfWeek }.distinct().singleOrNull() } }
            ?.takeIf { it.size == WEEK }
        val named = own.all { it.weekday != null }
        return Sheet(
            g,
            // Something has to prove that the month above the days is their month.
            month = said?.takeIf { g.isSpoken || named || week != null },
            isCertain = named || own.any { it.day.year != null },
            box = Box(boxes.minOf { it.left }, boxes.minOf { it.top }, boxes.maxOf { it.right }, boxes.maxOf { it.bottom }),
            row = boxes.first().height,
            places = own.indices.associate { own[it].day.number to (boxes[it].left - boxes[0].left to boxes[it].top - boxes[0].top) },
            week = week,
        )
    }

    /** Without a year it is the one that fits the names of the week. Without those it is the nearest one, if that is clear. */
    private fun month(own: List<Day>, today: Today?): YearMonth? {
        val month = own.map { it.day.month }.distinct().singleOrNull() ?: return null
        val years = own.mapNotNull { it.day.year }.distinct()
        if (own.size < ENOUGH || years.size > 1) return null
        val near = today?.page
        val all = years.ifEmpty { near?.let { (it.year - YEARS..it.year + YEARS).toList() }.orEmpty() }.map { YearMonth.of(it, month) }
        val there = all.sortedBy { if (near == null) 0 else abs(near.until(it, ChronoUnit.MONTHS)) }
            .firstOrNull { m -> own.all { it.day.number <= m.lengthOfMonth() && it.mayBe(m.atDay(it.day.number)) } } ?: return null
        val isClear = years.isNotEmpty() || own.all { it.weekday != null } || near != null && abs(near.until(there, ChronoUnit.MONTHS)) <= CLOSE
        return there.takeIf { isClear }
    }

    /**
     * Are these the days of the month that stands above them? Some pages write the name of the next month first and its days later. Until
     * then the 14th on the page is the one of the old month.
     */
    internal fun isFinished(was: List<Sheet>, now: List<Sheet>): Boolean = now.withIndex().all { (k, s) ->
        s.grid.isSpoken || was.none { s.standsLike(it) } && (was.size != now.size || !s.contradicts(was[k]))
    }

    /** The arrow to the month next to the ones on this page, on the way to [date]. Null when the page shows it already, or when anything isn't sure. */
    internal fun turn(l: Look, date: LocalDate, today: Today?): Turn? {
        val sheets = sheets(l, today)
        val months = sheets.map { it.month ?: return null }
        val first = months.minOrNull() ?: return null
        val last = months.max()
        val there = YearMonth.from(date)
        val away = if (there > last) last.until(there, ChronoUnit.MONTHS) else there.until(first, ChronoUnit.MONTHS)
        if (away !in 1..MOST_PAGES) return null
        // "Always December 25" says no year. In August it may mean the next one, and on a page without years nobody can tell at all.
        val oldest = YearMonth.from((today ?: return null).date).minusMonths(if (sheets.all { it.isCertain }) JUST_OVER else 0)
        if (there < oldest) return null
        val isBack = there < first
        val next = if (isBack) first.minusMonths(1) else last.plusMonths(1)
        return MonthArrows.find(l, sheets, isBack)?.let { Turn(it, next) }
    }

    // ---- The cells ----------------------------------------------------------------------------------------------------

    /** What a thing says about its day itself. */
    private fun own(l: Look, i: Int): DayText? {
        val n = l.screen.nodes[i]
        val face = l.face(i)
        val dates = listOfNotNull(n.text ?: face.text, n.description ?: face.description).mapNotNull(Dates::read)
        val number = number(n.text ?: face.text) ?: if (n.text == null) numberInside(l, i) else null
        if (number == null) return dates.firstOrNull()
        // Everybody sees the number. What a screen reader would say adds the month.
        val day = dates.flatMap { listOfNotNull(it.dayFirst, it.monthFirst) }.firstOrNull { it.number == number } ?: PageDay(number)
        return DayText(day, day)
    }

    private fun number(text: String?): Int? = text?.trim()?.takeIf { it.length in 1..2 && it.all(Char::isDigit) }?.toInt()?.takeIf { it in 1..31 }

    /** "25" with "$120" below it. */
    private fun numberInside(l: Look, i: Int): Int? =
        l.screen.below(i).filter(l::visible).mapNotNull { number(l.screen.nodes[it].text) }.distinct().singleOrNull()

    private fun cells(l: Look): List<Cell> {
        val nodes = l.screen.nodes
        val found = nodes.indices.filter { i ->
            l.visible(i) && nodes[i].let { it.clickable || it.text != null || it.description != null } &&
                l.pressable(i).let { p -> p == null || p == i || own(l, p) != null }
        }.mapNotNull { i -> own(l, i)?.let { (l.pressable(i) ?: i) to it } }.distinctBy { it.first }.toMap()
        // A button inside of a cell that can be pressed as well: that is one day, and the cell may know its month.
        val around = found.keys.associateWith { i -> l.screen.upwards(i).drop(1).filter { it in found }.toList() }
        val outer = around.values.flatten().toSet()
        val all = found.filterKeys { it !in outer }.map { (i, t) -> i to (around.getValue(i).map(found::getValue).firstOrNull { it.tellsMoreThan(t) } ?: t) }
        // "5/6/2026": the days of a page are many different ones, its months only a few.
        val monthFirst = all.mapNotNull { it.second.monthFirst }.distinct().size > all.mapNotNull { it.second.dayFirst }.distinct().size
        return all.mapNotNull { (i, t) ->
            (if (monthFirst) t.monthFirst ?: t.dayFirst else t.dayFirst ?: t.monthFirst)?.let { Cell(i, nodes[i].box, it) }
        }
    }

    // ---- The grids ----------------------------------------------------------------------------------------------------

    /**
     * Numbers that stand like the days of a month: the next one beside it, and the one of next week right below. The numbers of
     * weeks, guests or minutes don't, wherever they are on the page.
     */
    private fun grids(cells: List<Cell>): List<List<Cell>> {
        val columns = rows(cells, { it.box.centerX }, { it.box.width }).map { c -> c.sortedBy { it.box.centerY } }
        val lines = rows(cells, { it.box.centerY }, { it.box.height }).map { r -> r.sortedBy { it.box.centerX } }
        val lineOf = lines.flatMapIndexed { i, line -> line.map { it to i } }.toMap()
        val columnOf = columns.flatMapIndexed { i, column -> column.map { it to i } }.toMap()
        // In Hebrew and Arabic the week begins on the right.
        val beside = listOf(lines, lines.map { it.reversed() }).map { r -> neighbours(r, 1, columnOf) { it.box.centerX } }.maxBy { it.size }
        val links = HashMap<Cell, MutableList<Cell>>()
        for ((a, b) in beside + neighbours(columns, WEEK, lineOf) { it.box.centerY }) {
            links.getOrPut(a, ::ArrayList) += b
            links.getOrPut(b, ::ArrayList) += a
        }
        val seen = HashSet<Cell>()
        return cells.filter { it in links }.mapNotNull { start ->
            if (!seen.add(start)) return@mapNotNull null
            val grid = arrayListOf(start)
            var k = 0
            while (k < grid.size) links.getValue(grid[k++]).filterTo(grid, seen::add)
            grid.takeIf { g -> g.distinctBy { it.number }.size >= ENOUGH }
        }
    }

    /** Things in one line or one below the other. */
    private fun <T> rows(cells: List<T>, center: (T) -> Int, size: (T) -> Int): List<List<T>> {
        val out = ArrayList<ArrayList<T>>()
        for (c in cells.sortedBy(center)) {
            val first = out.lastOrNull()?.first()
            if (first != null && (center(c) - center(first)) * 2 < min(size(c), size(first))) out.last() += c else out += arrayListOf(c)
        }
        return out
    }

    /**
     * Neighbours that are as many days apart as they are lines or columns apart. One step are [days]. One day of the week may be missing
     * on the whole page, but no week: "25" far below the calendar are minutes, even if a day of the next month would have that number there.
     */
    private fun neighbours(rows: List<List<Cell>>, days: Int, place: Map<Cell, Int>, center: (Cell) -> Int): List<Pair<Cell, Cell>> {
        val pairs = rows.flatMap { it.zipWithNext() }.map { (a, b) -> Triple(a, b, abs(center(b) - center(a))) }.filter { it.third > 0 }
        val steps = pairs.filter { (a, b) -> a.number + days - b.number in lengths }.map { it.third }.sorted()
        val step = steps.getOrNull(steps.size / 2) ?: return emptyList()
        return pairs.filter { (a, b, away) ->
            val n = (away + step / 2) / step
            val between = abs(place.getValue(a) - place.getValue(b))
            abs(away - n * step) * 4 <= step && n - between <= (if (days == 1) 1 else 0) && a.number + n * days - b.number in lengths
        }.map { (a, b) -> a to b }
    }

    // ---- Which month ------------------------------------------------------------------------------------------------

    private fun headings(l: Look, week: List<Weekdays.Label>): List<Heading> {
        val nodes = l.screen.nodes
        // "mar" between "lun" and "mié" is a Tuesday and no March.
        val seen = nodes.indices.filter { i -> l.visible(i) && week.none { it.node == i } }
        val all = seen.mapNotNull { i ->
            val month = Months.heading(nodes[i].text) ?: Months.heading(nodes[i].description) ?: return@mapNotNull null
            val p = l.pressable(i)
            val open = listOfNotNull(i, p).any { nodes[it].selected || nodes[it].checked }
            Heading(i, month, nodes[i].box, p != null, open)
        }
        // The arrows next to it may be called "November" and "January".
        val plain = all.filterNot { it.pressable }.ifEmpty { all }
        val years = seen.mapNotNull { nodes[it].text?.trim()?.takeIf { t -> t.length == 4 }?.toIntOrNull() }.filter { it in Months.years }
        val year = years.distinct().singleOrNull()
        return plain.map { if (it.month.year == null && year != null) Heading(it.node, it.month.copy(year = year), it.box, it.pressable, it.open) else it }
    }

    /** The month of a grid. Several months in one line are there to choose from, and then only the open one counts. */
    private fun heading(l: Look, grid: List<Cell>, grids: List<List<Cell>>, all: List<Heading>): Heading? {
        // The page with the days is called "December 2026" itself.
        all.filter { h -> grid.all { l.screen.isAbove(h.node, it.node) } }.maxByOrNull { it.node }?.let { return it }
        val left = grid.minOf { it.box.left }
        val right = grid.maxOf { it.box.right }
        val top = grid.minOf { it.box.top }
        val over = all.filter { it.box.centerY < top }
        // Next to the days, when the phone lies on its side.
        val near = over.maxByOrNull { it.box.centerY } ?: return all.singleOrNull()?.takeIf { it.box.right <= left || it.box.left >= right }
        // The days of another month stand between them.
        if (grids.any { g -> g !== grid && g.any { it.box.centerY in near.box.bottom until top && it.box.centerX in left..right } }) return null
        val line = over.filter { (near.box.centerY - it.box.centerY) * 2 < near.box.height }
        val here = line.filter { it.box.centerX in left..right }.ifEmpty { line }.sortedBy { it.month.year == null }.distinctBy { it.month.month }
        return here.singleOrNull() ?: here.singleOrNull { it.open }
    }

    /** The numbers go up to the end of a month and begin again. The longest part is the month itself, the others only fill its lines up. */
    private fun dated(grid: List<Cell>, heading: Heading?, week: List<Weekdays.Label>): Grid {
        val lines = rows(grid, { it.box.centerY }, { it.box.height }).map { r -> r.sortedBy { it.box.centerX } }
        val steps = lines.flatMap { r -> r.zipWithNext { a, b -> b.number - a.number } }
        val runsLeft = steps.count { it == -1 } > steps.count { it == 1 }
        val inOrder = (if (runsLeft) lines.map { it.reversed() } else lines).flatten()
        val parts = ArrayList<ArrayList<Cell>>()
        for (c in inOrder) if (parts.isNotEmpty() && c.number > parts.last().last().number) parts.last() += c else parts += arrayListOf(c)
        val main = parts.maxBy { it.size }
        val before = parts.take(parts.indexOf(main)).flatten()
        val after = parts.drop(parts.indexOf(main) + 1).flatten()
        val spoken = main.mapNotNull { c -> c.day.month?.let { PageMonth(it, c.day.year) } }.distinctBy { it.month }.singleOrNull()
        val month = if (spoken != null && spoken.month != heading?.month?.month) spoken else heading?.month
        // Several months without a word between them: nobody can say which of them the heading means.
        val isSure = month != null && before.size <= MOST_BEFORE && after.all { it.number <= MOST_AFTER } && main.last().number <= month.lengths.last &&
            (before.isEmpty() || before.last().number in month.plus(-1).lengths && main.first().number == 1)
        fun List<Cell>.of(m: PageMonth?, fills: Boolean) = map { c -> day(c, m.takeIf { isSure }, fills, week) }
        val days = before.of(month?.plus(-1), fills = true) + main.of(month, fills = false) + after.of(month?.plus(1), fills = true)
        return Grid(days, heading?.takeIf { it.month.month == month?.month }, isSpoken = main.all { it.day.month != null }, runsLeft)
    }

    /** What the day says itself counts more than what the page says. And the 25th of December can't be a Monday in 2026. */
    private fun day(c: Cell, m: PageMonth?, fills: Boolean, week: List<Weekdays.Label>): Day {
        val weekday = above(c.box, week)
        val own = c.day
        val all = when {
            m == null || own.month != null && own.month != m.month -> own
            else -> PageDay(own.number, m.month, own.year ?: m.year)
        }
        val fits = weekday == null || all.month == null || all.year == null ||
            YearMonth.of(all.year, all.month).let { all.number <= it.lengthOfMonth() && it.atDay(all.number).dayOfWeek == weekday }
        return Day(c.node, if (fits) all else own, fills, weekday)
    }

    private fun above(day: Box, week: List<Weekdays.Label>): DayOfWeek? {
        val over = week.filter { it.box.centerY < day.top }
        val line = over.maxOfOrNull { it.box.centerY } ?: return null
        return over.filter { line - it.box.centerY < it.box.height }.minBy { abs(it.box.centerX - day.centerX) }
            .takeIf { abs(it.box.centerX - day.centerX) * 2 <= maxOf(it.box.width, day.width) }?.day
    }

    // ---- Can it be taken? -------------------------------------------------------------------------------------------

    private val taken = WordList(
        "taken", "not available", "unavailable", "no longer available", "not free", "not bookable", "sold out", "booked", "occupied", "busy", "closed",
        "reserved", "blocked", "no rooms", "no free rooms", "no vacancies", "no availability", "no tickets",
        "занято", "занят", "занята", "недоступно", "недоступен", "недоступна", "нет мест", "мест нет", "закрыто", "закрыт", "распродано", "продано",
        "забронировано", "зарезервировано", "зайнято", "немає місць", "закрито", "заброньовано", "розпродано",
        "תפוס", "תפוסה", "לא זמין", "לא זמינה", "לא פנוי", "סגור", "אזל", "אזלו", "אין מקום", "אין מקומות",
        "belegt", "ausgebucht", "gebucht", "nicht verfügbar", "nicht frei", "geschlossen", "besetzt", "vergeben", "ausverkauft", "reserviert",
        "ocupado", "ocupada", "no disponible", "agotado", "cerrado", "reservado", "indisponível", "esgotado", "fechado", "lotado",
        "occupé", "indisponible", "non disponible", "pas disponible", "complet", "fermé", "réservé", "épuisé",
        "occupato", "non disponibile", "esaurito", "chiuso", "prenotato",
        "zajęte", "zajęty", "niedostępne", "niedostępny", "brak miejsc", "zamknięte", "zarezerwowane", "wyprzedane",
        "dolu", "müsait değil", "uygun değil", "kapalı", "tükendi", "محجوز", "غير متاح", "مغلق", "مشغول",
    )

    private fun isTaken(vararg texts: String?): Boolean = texts.any { it != null && taken.matches(Clean.text(it)) }

    /** "Free" during the show and "taken" now, or the other way round: still the same day, but the press would do something else. */
    internal fun turned(was: Mark, now: Face): Boolean = isTaken(was.text, was.description) != isTaken(now.text, now.description)
}
