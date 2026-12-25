package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import java.time.YearMonth

/**
 * Finds the arrow of a calendar that leads to the next month, or back to the one before. It has to say itself where it leads, and it has to
 * belong to the days: "Next" at the end of a form and the way out of the page look the same.
 */
internal object MonthArrows {
    /** How an arrow says where it leads. The first one is the clearest. */
    private enum class Kind { MONTH, WORD, SIGN }

    /** @param way 1 leads to later months, -1 to earlier ones, 0 to something else */
    private class Said(val way: Int, val kind: Kind)

    private class Arrow(val node: Int, val box: Box, val way: Int, val kind: Kind)

    private val somethingElse = Said(0, Kind.WORD)

    /** Exactly one arrow, or nothing at all. */
    fun find(l: Look, sheets: List<CalendarPage.Sheet>, isBack: Boolean): Int? {
        val nodes = l.screen.nodes
        val months = sheets.map { it.month ?: return null }
        // In Hebrew and Arabic both ways to draw these arrows are common.
        val readSigns = !l.screen.rtl && sheets.none { it.grid.runsLeft }
        val names = Names(earlier = months.min().minusMonths(1), later = months.max().plusMonths(1), readSigns)
        val window = nodes[sheets.first().grid.days.first().node].window
        // "mar" above the days is a Tuesday and leads nowhere.
        val week = Weekdays.on(l).flatMap { listOfNotNull(it.node, l.pressable(it.node)) }
        val others = (sheets.flatMap { s -> s.grid.days.map { it.node } } + week).toSet()
        val all = nodes.indices.filter { i -> nodes[i].clickable && nodes[i].window == window && i !in others && l.visible(i) && !l.inAd(i) }
            .mapNotNull { i -> names.of(l, i, sheets)?.let { Arrow(i, nodes[i].box, it.way, it.kind) } }
        // A frame around the arrow that can be pressed as well.
        val arrows = all.filter { a -> all.none { l.screen.isAbove(a.node, it.node) } }
        return arrows.filter { a -> a.way == (if (isBack) -1 else 1) && sheets.any { isPartOf(l, a, it, arrows) } }.singleOrNull()?.node
    }

    // ---- Where it stands ----------------------------------------------------------------------------------------------

    private fun isPartOf(l: Look, a: Arrow, s: CalendarPage.Sheet, all: List<Arrow>): Boolean {
        val days = s.box
        val heading = s.grid.heading?.box
        val y = a.box.centerY
        // It names the month itself, so it may stand anywhere around the days.
        if (a.kind == Kind.MONTH) return y in minOf(heading?.top ?: days.top, days.top) - AROUND * s.row..days.bottom + AROUND * s.row
        // The buttons of a browser aren't those of the page in it.
        if (webPage(l, a.node) != webPage(l, s.grid.days.first().node)) return false
        val inLine = heading != null && isInLine(a.box, heading)
        val above = y in (heading?.bottom ?: (days.top - AROUND * s.row)) until days.top
        val beside = y in days.top until days.bottom && (a.box.centerX < days.left || a.box.centerX >= days.right)
        if (!inLine && !above && !beside) return false
        // "Back" alone leads out of the page, and "Next" alone to the next one. Two of the same kind in one line belong together.
        return a.kind == Kind.SIGN && a.way > 0 || all.any { it.way == -a.way && it.kind == a.kind && isInLine(it.box, a.box) }
    }

    private fun isInLine(a: Box, b: Box): Boolean = a.centerY in b.top until b.bottom || b.centerY in a.top until a.bottom

    private fun webPage(l: Look, i: Int): Int? = l.screen.upwards(i).firstOrNull { l.screen.nodes[it].role == Role.WEB }

    /** So many lines of days above and below. */
    private const val AROUND = 2

    // ---- What it says ---------------------------------------------------------------------------------------------------

    private class Names(val earlier: YearMonth, val later: YearMonth, val readSigns: Boolean) {
        /** Everything it says has to say the same. */
        fun of(l: Look, i: Int, sheets: List<CalendarPage.Sheet>): Said? {
            val face = l.face(i)
            val all = listOfNotNull(name(face.text), name(face.description), id(l, i, sheets))
            return all.minByOrNull { it.kind }?.takeIf { one -> one.way != 0 && all.all { it.way == one.way } }
        }

        /** Null when it says nothing, or nothing that anybody here can read. */
        private fun name(raw: String?): Said? {
            if (raw.isNullOrBlank()) return null
            if (raw.length > LONGEST) return somethingElse
            val clean = Dates.figures(Clean.text(raw))
            pictures[Clean.words(clean).joinToString(" ")]?.let { return sign(it) }
            val signs = clean.mapNotNull(::waySignOf).distinct()
            if (signs.size > 1) return somethingElse
            val sign = signs.firstOrNull()?.let(::sign)
            val said = words(clean.filter { waySignOf(it) == null }) ?: return sign
            return if (sign != null && sign.way != said.way) somethingElse else said
        }

        private fun sign(way: Int): Said? = if (readSigns) Said(way, Kind.SIGN) else null

        /** "Go to the next month", "January 2027", "Next month, January". One word more, and it is about something else: "Next month 20% off". */
        private fun words(clean: String): Said? {
            Months.heading(clean)?.let { return Said(wayTo(it), Kind.MONTH) }
            val all = part.findAll(clean).map { it.value }.filter { it !in between && it !in fillers }.toList()
            val names = all.mapNotNull(Months::ofWord).distinct()
            val year = all.firstNotNullOfOrNull(::year)
            val ways = (all.mapNotNull(::wayOf) + names.map { wayTo(PageMonth(it, year)) }).distinct()
            val isMonth = names.isNotEmpty() || all.any(::isMonth)
            val unknown = all.filter { wayOf(it) == null && Months.ofWord(it) == null && year(it) == null && !isMonth(it) }
            return when {
                ways.isEmpty() && !isMonth -> somethingElse.takeIf { Label(clean).reading.meanings.isNotEmpty() }
                ways.size != 1 || unknown.isNotEmpty() -> somethingElse
                else -> Said(ways[0], if (isMonth) Kind.MONTH else Kind.WORD)
            }
        }

        private fun wayTo(m: PageMonth): Int = when {
            m.month == later.monthValue && (m.year == null || m.year == later.year) -> 1
            m.month == earlier.monthValue && (m.year == null || m.year == earlier.year) -> -1
            else -> 0
        }

        /** `btn_next_month`, or `next` in something that is called calendar. */
        private fun id(l: Look, i: Int, sheets: List<CalendarPage.Sheet>): Said? {
            val nodes = l.screen.nodes
            val own = (nodes[i].viewId?.let(::listOf) ?: l.screen.below(i).mapNotNull { nodes[it].viewId }.toList()).flatMap(Ids::words)
            val way = own.mapNotNull { idWays[it] }.distinct().singleOrNull() ?: return null
            if (own.any { it in idMonth }) return Said(way, Kind.MONTH)
            if (own.any { it in idOther }) return somethingElse
            val around = l.screen.upwards(i).toList() + sheets.mapNotNull { it.grid.heading?.node }
            return Said(way, Kind.WORD).takeIf { around.any { a -> nodes[a].viewId?.let(Ids::words).orEmpty().any { it in idMonth || it in idCalendar } } }
        }
    }

    private const val LONGEST = 80
    private val part = Regex("\\d+|[\\p{L}\\p{M}]+|[^\\s\\p{L}\\p{M}\\d]")

    private fun waySignOf(c: Char): Int? = if (c in LATER_SIGNS) {
        1
    } else if (c in EARLIER_SIGNS) {
        -1
    } else {
        null
    }

    private fun wayOf(word: String): Int? = when {
        word in later || laterBeginnings.any(word::startsWith) -> 1
        word in earlier || earlierBeginnings.any(word::startsWith) -> -1
        else -> null
    }

    private fun year(word: String): Int? = word.takeIf { it.length == 4 }?.toIntOrNull()?.takeIf { it in Months.years }

    // ---- Words ----------------------------------------------------------------------------------------------------------

    private fun list(vararg lines: String): Set<String> = lines.flatMap { it.split(' ') }.map { Clean.text(it) }.toSet()

    private const val LATER_SIGNS = "›>→»❯⟩〉⇒➔➜▶►▸"
    private const val EARLIER_SIGNS = "‹<←«❮⟨〈⇐◀◄◂"

    /** The names of drawn arrows. Some pages write them out instead of drawing them. */
    private val pictures: Map<String, Int> = mapOf(
        1 to list("chevron_right arrow_right right_arrow arrow_forward arrow_forward_ios navigate_next keyboard_arrow_right angle_right caret_right"),
        -1 to list("chevron_left arrow_left left_arrow arrow_back arrow_back_ios navigate_before keyboard_arrow_left angle_left caret_left"),
    ).flatMap { (way, names) -> names.map { it.replace('_', ' ') to way } }.toMap()

    private val between = setOf(",", ".", ":", ";", "-", "/", "|", "(", ")", "'", "·", "•", "…", "\uFE0F")

    private val later = list(
        "next forward forwards following later далее дальше вперед позже далі пізніше הבא הבאה קדימה weiter vorwärts später",
        "siguiente próximo próxima adelante avanzar suivant suivante prochain prochaine avancer successivo successiva prossimo prossima seguente avanti",
        "seguinte avançar dalej kolejny sonraki ileri gelecek volgende vooruit verder التالي التالية القادم القادمة",
    )
    private val laterBeginnings = list("следующ наступн nächst folgend następn").toList()

    private val earlier = list(
        "previous prev back backward backwards preceding earlier prior назад раньше раніше הקודם הקודמת אחורה חזרה zurück früher",
        "anterior previo previa atrás précédent précédente retour precedente indietro voltar wstecz cofnij önceki geri vorige terug السابق السابقة رجوع",
    )
    private val earlierBeginnings = list("предыдущ прошл попередн минул vorherig vorig poprzedn").toList()

    private val month = list(
        "month мес месяц месяца месяцу месяце місяць місяця місяцю חודש החודש לחודש monat monats mes mois mese mês miesiąc miesiąca ay aya maand",
        "شهر الشهر للشهر",
    )

    private fun isMonth(word: String): Boolean = word in month

    /** Words that change nothing about where an arrow leads. */
    private val fillers = list(
        "go to the a of on in show view see change switch move jump select calendar button arrow icon перейти перейдите к ко на в до показать открыть",
        "показати відкрити кнопка стрелка стрілка календарь календаря календар עבור מעבר אל ל הצג כפתור לחצן חץ zum zur zu den dem der gehe gehen",
        "wechseln anzeigen kalender ir al la el pasar cambiar mostrar ver calendario aller passer au à le l du afficher voir calendrier vai alla il passa",
        "mostra para o przejdź do pokaż git geç göster ga naar de het الانتقال انتقل إلى الى اذهب del di г р",
    )

    private val idWays = mapOf(
        "next" to 1, "nextmonth" to 1, "monthnext" to 1, "forward" to 1,
        "prev" to -1, "previous" to -1, "prevmonth" to -1, "previousmonth" to -1, "monthprev" to -1, "backward" to -1,
    )
    private val idMonth = setOf("month", "months", "nextmonth", "monthnext", "prevmonth", "previousmonth", "monthprev")
    private val idCalendar = setOf("calendar", "cal", "datepicker")
    private val idOther = setOf("year", "decade", "week", "day", "hour")
}
