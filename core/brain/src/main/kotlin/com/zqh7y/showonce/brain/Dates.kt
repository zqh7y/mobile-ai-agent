package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeParseException
import kotlin.math.abs
import kotlin.math.min

/** A day the way a page writes it. What it doesn't say stays open. */
internal data class PageDay(val number: Int, val month: Int? = null, val year: Int? = null) {
    fun isOn(date: LocalDate): Boolean = number == date.dayOfMonth && month == date.monthValue && (year == null || year == date.year)
}

/** "December 2026", or only "December". */
internal data class PageMonth(val month: Int, val year: Int? = null) {
    fun plus(months: Long): PageMonth {
        val there = YearMonth.of(year ?: 2_000, month).plusMonths(months)
        return PageMonth(there.monthValue, year?.let { there.year })
    }

    /** Without a year nobody knows how long February is. */
    val lengths: IntRange get() = if (year !=
        null
    ) {
        YearMonth.of(year, month).lengthOfMonth().let { it..it }
    } else {
        Month.of(month).let { it.minLength()..it.maxLength() }
    }
}

/** What a text says about a day. "5/6/2026" and "5 June 6 rooms" have two readings, and only the other days of the page tell which one is right. */
internal class DayText(val dayFirst: PageDay?, val monthFirst: PageDay?) {
    /** The same day, and its month as well. */
    fun tellsMoreThan(o: DayText): Boolean = o.dayFirst?.month == null && dayFirst?.month != null && dayFirst.number == o.dayFirst?.number
}

/** Finds the day in a text: "17 December, free", "Thursday, December 17, 2026", "17 декабря", "2026-12-17", "17.12.2026". */
internal object Dates {
    /** No day of a calendar has more to say than this. */
    private const val LONGEST = 200
    private const val YEAR = "(\\d{4})"
    private const val SHORT = "(\\d{1,2})"
    private val yearFirst = Regex("(?<!\\d)$YEAR[-./]$SHORT[-./]$SHORT(?!\\d)")
    private val yearLast = Regex("(?<!\\d)$SHORT([-./])$SHORT\\2(\\d{4}|\\d{2})(?!\\d)")
    private val asian = Regex("(?:$YEAR\\s?[年년]\\s?)?$SHORT\\s?[月월]\\s?$SHORT\\s?[日일]")

    /** A time like 10:30 stays in one piece, so that nobody takes the 30 for a day. */
    private val parts = Regex("\\d+(?:[.:]\\d+)+|\\d+|\\p{L}+|[^\\s\\p{L}\\d]")

    /** Between a day and its month: "17th of December", "17 de diciembre", "17. Dezember", "17-го декабря". */
    private val joints = setOf(".", "-", "/", "of", "the", "de", "del", "di", "st", "nd", "rd", "th", "er", "o", "°", "го", "е")

    fun read(raw: String?): DayText? {
        if (raw == null || raw.none { it.isDigit() }) return null
        val clean = figures(Clean.text(raw.take(LONGEST)))
        val all = inFigures(clean) + inWords(parts.findAll(clean).map { it.value }.toList())
        val first = all.mapNotNull { it.dayFirst }.onlyOne() ?: return null
        val second = all.mapNotNull { it.monthFirst }.onlyOne() ?: return null
        return DayText(first.firstOrNull(), second.firstOrNull()).takeIf { it.dayFirst != null || it.monthFirst != null }
    }

    /** The way a task keeps it. */
    fun ofFile(iso: String): LocalDate? = try {
        LocalDate.parse(iso)
    } catch (_: DateTimeParseException) {
        null
    }

    /** The same day may be written twice, the second time with its year. Two different days are no day of a calendar. */
    private fun List<PageDay>.onlyOne(): List<PageDay>? = sortedBy { it.year == null }.takeIf { l -> l.distinctBy { it.number to it.month }.size < 2 }

    /** Arabic and Indian figures, too. */
    fun figures(
        clean: String,
    ): String = if (clean.none { it.isDigit() && it !in '0'..'9' }) clean else clean.map { if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")

    private fun inFigures(clean: String): List<DayText> {
        val out = ArrayList<DayText>()
        for (m in yearFirst.findAll(clean)) day(m.groupValues[3], m.groupValues[2], m.groupValues[1])?.let { out += DayText(it, it) }
        for (m in yearLast.findAll(clean)) {
            val (a, sign, b, year) = m.destructured
            // Nobody writes the month first with dots.
            out += DayText(day(a, b, year), if (sign == ".") null else day(b, a, year))
        }
        for (m in asian.findAll(clean)) day(m.groupValues[3], m.groupValues[2], m.groupValues[1])?.let { out += DayText(it, it) }
        return out
    }

    private fun inWords(all: List<String>): List<DayText> = all.indices.mapNotNull { i ->
        val month = Months.ofWord(all[i]) ?: return@mapNotNull null
        val before = next(all, i, -1)
        val after = next(all, i, +1)
        val dayFirst = day(all.getOrNull(before), "$month", year(all, i))
        val monthFirst = day(all.getOrNull(after), "$month", year(all, after) ?: all.getOrNull(before))
        if (dayFirst == null && monthFirst == null) null else DayText(dayFirst, monthFirst)
    }

    /** The next part that counts, before or behind this one. */
    private fun next(all: List<String>, from: Int, step: Int): Int {
        var i = from + step
        while (all.getOrNull(i) in joints) i += step
        return i
    }

    private fun year(all: List<String>, from: Int): String? {
        var i = from + 1
        while (all.getOrNull(i).let { it in joints || it == "," }) i++
        return all.getOrNull(i)?.takeIf { it.length == 4 }
    }

    private fun day(day: String?, month: String, year: String?): PageDay? {
        val d = day?.takeIf { it.length <= 2 }?.toIntOrNull() ?: return null
        val m = month.toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        if (d !in 1..Month.of(m).maxLength()) return null
        val y = year?.toIntOrNull()?.let { if (it < 100) 2_000 + it else it }
        return PageDay(d, m, y?.takeIf { it in Months.years })
    }
}

/** Finds out which month a page shows. */
object Months {
    private val names: List<String> = listOf(
        "january jan январь января янв ינואר січень січня enero ene januar januari janvier janv janeiro ocak styczeń stycznia gennaio يناير",
        "february feb февраль февраля фев февр פברואר лютий лютого febrero februar februari février févr fevereiro şubat luty lutego febbraio فبراير",
        "march mar март марта мар מרץ березень березня marzo märz maart mars março mart marzec marca مارس",
        "april apr апрель апреля апр אפריל квітень квітня abril abr avril avr nisan kwiecień kwietnia aprile أبريل ابريل",
        "may май мая מאי травень травня mayo mai mei maio mayıs maj maja maggio مايو",
        "june jun июнь июня июн יוני червень червня junio juni juin junho haziran czerwiec czerwca giugno يونيو",
        "july jul июль июля июл יולי липень липня julio juli juillet juil julho temmuz lipiec lipca luglio يوليو",
        "august aug август августа авг אוגוסט серпень серпня agosto augustus août ağustos sierpień sierpnia أغسطس اغسطس",
        "september sep sept сентябрь сентября сен сент ספטמבר вересень вересня septiembre septembre setembro eylül wrzesień września settembre سبتمبر",
        "october oct октябрь октября окт אוקטובר жовтень жовтня octubre oktober okt octobre outubro ekim październik października ottobre أكتوبر اكتوبر",
        "november nov ноябрь ноября ноя нояб נובמבר листопад листопада noviembre novembre novembro kasım listopad listopada نوفمبر",
        "december dec декабрь декабря дек דצמבר грудень грудня diciembre dic dezember dez décembre déc dezembro aralık grudzień grudnia dicembre desember ديسمبر",
    )
    private val byName: Map<String, Int> = names.flatMapIndexed { i, l -> l.split(' ').map { Clean.text(it) to i + 1 } }.toMap()

    /** "Of" and "in" are one letter in front of the month: "17 בדצמבר". */
    private const val HEBREW_FRONT = "בלמה"

    /** "Декабрь 2026 г.", "diciembre de 2026" */
    private val around = setOf("г", "год", "года", "р", "рік", "року", "de", "del", "di")

    private val yearAndMonth = Regex("(\\d{4})\\s?[-./]\\s?(\\d{1,2})|(\\d{1,2})\\s?[-./]\\s?(\\d{4})|(?:(\\d{4})\\s?[年년]\\s?)?(\\d{1,2})\\s?[月월]")

    internal val years = 1_900..2_199

    /** The month with this name. The word has to be cleaned already. */
    internal fun ofWord(word: String): Int? = byName[word] ?: if (word.length > 3 && word[0] in HEBREW_FRONT) byName[word.drop(1)] else null

    fun of(text: String?): Int? = Clean.words(Clean.text(text)).mapNotNull(::ofWord).distinct().singleOrNull()

    /** The heading of a page: a text that is nothing but a month. "Open again in March" is none. */
    internal fun heading(raw: String?): PageMonth? {
        if (raw.isNullOrBlank() || raw.length > 40) return null
        val clean = Dates.figures(Clean.text(raw))
        yearAndMonth.matchEntire(clean)?.groupValues?.let { g ->
            val month = listOf(g[2], g[3], g[6]).first { it.isNotEmpty() }.toInt().takeIf { it in 1..12 } ?: return null
            return PageMonth(month, listOf(g[1], g[4], g[5]).firstOrNull { it.isNotEmpty() }?.toInt()?.takeIf { it in years })
        }
        val words = Clean.words(clean)
        val month = words.mapNotNull(::ofWord).singleOrNull() ?: return null
        val rest = words.filter { ofWord(it) == null && it !in around }
        val year = rest.singleOrNull()?.takeIf { it.length == 4 }?.toIntOrNull()
        // The year 2569 of Thailand is a year, but none that can be compared.
        return PageMonth(month, year?.takeIf { it in years }).takeIf { rest.isEmpty() || year != null }
    }

    /** The month the texts of a page talk about, or null when there are none or several. In Spanish "mar" is also a Tuesday. */
    internal fun on(l: Look, week: List<Weekdays.Label> = Weekdays.on(l)): Int? {
        val nodes = l.screen.nodes
        val texts = nodes.indices.filter { i -> l.visible(i) && (nodes[i].text?.length ?: 99) < 30 && week.none { it.node == i } }
        return texts.mapNotNull { of(nodes[it].text) }.distinct().singleOrNull()
    }
}

/** "Mon Tue Wed" above the days. */
internal object Weekdays {
    private val names: List<Set<String>> = listOf(
        "monday mon mo m пн понедельник п ב l lunes lun lu lundi lunedi lunedì s seg segunda p pn pon poniedziałek pzt pazartesi montag ma maandag понеділок",
        "tuesday tue tu t вт вторник в ג m martes mar ma mardi martedi martedì ter terça w wt wtorek sal salı dienstag di d dinsdag вівторок",
        "wednesday wed we w ср среда с ד x m mié mi miércoles mercredi mer me mercoledi mercoledì q qua quarta śr środa ś çar çarşamba ç mittwoch wo woensdag середа",
        "thursday thu th t чт четверг ч ה j jueves jue ju jeudi jeu je g giovedi giovedì gio gi q qui quinta czw cz c czwartek per perşembe p donnerstag do d четвер",
        "friday fri fr f пт пятница п ו v viernes vie vi vendredi ven ve venerdi venerdì s sex sexta pt p piątek cum cuma c freitag vr vrijdag п'ятниця",
        "saturday sat sa s сб суббота с ש sábado sáb samedi sam sabato sab sob so sobota cmt cumartesi c samstag za z zaterdag субота",
        "sunday sun su s вс воскресенье в א d domingo dom do dimanche dim di domenica niedz niedziela nd n paz pazar p sonntag so zo z zondag нд н неділя",
    ).map { l -> l.split(' ').map(Clean::text).toSet() }

    /** "Saturday", "terça-feira": a whole name and nothing else. Short ones are words of their own in other languages. */
    fun isWhole(clean: String): Boolean = clean.length > SHORT && clean.removeSuffix("-feira").let { w -> names.any { w in it } }

    private const val SHORT = 3

    class Label(val node: Int, val box: Box, val day: DayOfWeek)

    /** The names above the days: seven in a line, and all of them together can only mean one thing. "M" alone is a Monday or a Wednesday. */
    fun on(l: Look): List<Label> {
        val nodes = l.screen.nodes
        val known = nodes.indices.filter(l::visible).mapNotNull { i ->
            val name = nodes[i].text?.takeIf { it.length < 15 }?.let { Clean.text(it).trim('.', '\'') }
            if (names.any { name in it }) Triple(i, nodes[i].box, name) else null
        }
        val lines = known.groupBy { (_, box) -> known.first { abs(it.second.centerY - box.centerY) * 2 < min(it.second.height, box.height) }.second.centerY }
        return lines.values.flatMap { line -> line.sortedBy { it.second.centerX }.chunked(WEEK) }.filter { it.size == WEEK }.flatMap { seven ->
            val ways = listOf(seven, seven.reversed()).flatMap { way ->
                names.indices.filter { first -> way.indices.all { way[it].third in names[(first + it) % WEEK] } }.map { first ->
                    way.mapIndexed { i, (node, box) -> Label(node, box, DayOfWeek.of((first + i) % WEEK + 1)) }
                }
            }
            ways.singleOrNull().orEmpty()
        }
    }

    private const val WEEK = 7
}
