package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.FirstAnswer
import com.zqh7y.showonce.model.FirstRow
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import java.time.LocalDate
import kotlin.math.abs

/**
 * "The newest one". One show can't tell the episode of Friday from the newest episode. When he is asked and takes the first one of the list on
 * two days, and each time it is another one, the first one is meant from then on.
 *
 * Only for lists where every row is called the same but for its day or number, or where every row has a day of its own and the newest one stands on top.
 * In a list of people every row is somebody else.
 */
internal object FirstRows {
    /** Whether this step may ever mean "the first one". */
    fun mayMean(task: Task, at: FlatStep): Boolean {
        val s = at.step
        val row = s.mark?.row ?: return false
        if (s.kind != StepKind.PRESS && s.kind != StepKind.PICK_IN_LIST || s.doer != Doer.APP || s.once || s.sometimes) return false
        if (at.member != null || s.group != null || s.person != null || row.position != 0) return false
        if (!row.whole && s.mark?.name == null) return false
        val i = task.steps.indexOfFirst { it.id == s.id }
        // What comes next is done to that very row. Writing there means that somebody is behind it, and what can't be undone needs the right one.
        return i >= 0 && task.steps.drop(i + 1).takeWhile { it.kind !in elsewhere }.none { n ->
            isHim(n.person, shownName(s.mark)) || n.kind == StepKind.TYPE || n.kind == StepKind.ENTER || n.doer == Doer.USER || n.once && !onlyShares(n.mark)
        }
    }

    /** "Photos" above the button is only what the page is called. */
    private fun isHim(person: String?, row: String?): Boolean = person != null && (person == Step.THE_ROW || Compare.names(person, row))

    private fun onlyShares(m: Mark?): Boolean = Label(m?.name).reading.meanings.let { it.isNotEmpty() && it.all { x -> x == Meaning.SHARE } }

    /** The name of the row in the show. A picture in a grid has no text, only something that is read aloud. */
    private fun shownName(m: Mark?): String? = m?.row?.name ?: m?.name?.takeIf { m.row?.whole == true }

    fun nameOf(look: Look, row: Row): String? = row.name ?: (look.pressable(row.node) ?: row.node).let { look.face(it).name }

    /** The day or the number of a row: its name when that says it, otherwise the one line in it that is nothing but a day. */
    fun signOf(look: Look, row: Row): String? = nameOf(look, row)?.takeIf(::saysDay) ?: dayIn(look, row)

    private fun dayIn(look: Look, row: Row): String? = look.screen.below(row.node).filter(look::visible).mapNotNull { i ->
        look.screen.nodes[i].let { n -> n.text ?: n.description }?.takeIf { Numbers.isOnlyDay(Clean.text(it)) && dayOf(Dates.figures(Clean.text(it))) != null }
    }.distinct().singleOrNull()

    /** "Snow in the garden, Dec 22", "Bees in winter, Dec 21": every row has a day, and the newest one stands on top. */
    private fun isByDay(look: Look, list: Int): Boolean = look.rows(list).filter { it.real && !it.ad }.let { rows ->
        rows.size > 1 && rows.all { dayIn(look, it) != null } && falls(look, list) == true
    }

    /** "212. Sleep", "211. Markets", "210. Rain": numbered one by one, and the newest one stands on top. */
    private fun isNumbered(look: Look, list: Int): Boolean {
        val rows = look.rows(list).filter { it.real && !it.ad }
        val names = rows.map { r -> nameOf(look, r)?.let(Clean::text)?.takeUnless(Numbers::hasDay) ?: return false }
        val all = names.map { leading.find(it)?.groupValues?.get(1)?.toInt() ?: return false }
        return all.size >= FEWEST_NUMBERED && all.zipWithNext().all { (a, b) -> a == b + 1 }
    }

    private val leading = Regex("^\\D*(\\d{1,$SMALL})(?!\\d)")
    private const val FEWEST_NUMBERED = 3

    /**
     * Since the show something newer came on top of what was the first one then. Did he mean the newest one, or this one?
     * @param mine the row that is called like the one of the show
     * @return the newest one, or nothing when nothing new came. Nor when he has pointed at this one before, while another one stood on top
     */
    fun newerThan(look: Look, list: Int, mine: Row, step: Step, hash: WordHash): Row? {
        val shown = step.mark ?: return null
        if (shown.row?.position != 0 || mine.position == 0 || !isByDay(look, list) && !isNumbered(look, list)) return null
        val later = step.learned.map { it.mark }
        if (later.any { m -> (m.row?.position ?: 0) != 0 && Clean.text(shownName(m)) == Clean.text(nameOf(look, mine)) }) return null
        val top = look.rows(list).firstOrNull { it.real && !it.ad } ?: return null
        val name = nameOf(look, top) ?: return null
        return top.takeIf { (later + shown).none { m -> hash.line(name) in m.screen.texts } && (compare(signOf(look, top), signOf(look, mine)) ?: 0) > 0 }
    }

    /**
     * Is the first row of this list surely the one he means? It has to be called like the one from the show, the others as well, they all have
     * to stand in the same order as on the days he answered, and nothing may be older than what he had before.
     */
    fun isSure(look: Look, list: Int, first: Row, shown: Mark, known: FirstRow): Boolean {
        if (look.isLoading || look.firstRowIsStrange(list) || isPinned(look, list, first)) return false
        val rows = look.rows(list).filter { it.real }
        if (rows.size < 2 || rows[0].node != first.node || !isAtTop(look, list, rows)) return false
        val name = nameOf(look, first)
        val was = shownName(shown) ?: return false
        // "212. Sleep" isn't called like "210. Rain", and the numbers say all the same which one is newer.
        val isOfMany = !isAlike(name, was) && isNumbered(look, list)
        if (!saysDay(was) || isOfMany) {
            val before = known.answers.lastOrNull()?.name
            return (isOfMany || isByDay(look, list)) && (before == null || (compare(signOf(look, first), before) ?: -1) >= 0)
        }
        if (!isAlike(name, was) || !isAlike(nameOf(look, rows[1]), was) || rows.count { isAlike(nameOf(look, it), was) } * 2 <= rows.size) return false
        val falls = falls(look, list) ?: return false
        if (known.falls != null && known.falls != falls) return false
        val last = known.answers.lastOrNull()?.name ?: was
        return compare(name, last).let { it != null && it >= 0 }
    }

    /** Does the newest stand on top? Null when the rows don't say it, or not all of them the same. */
    private fun falls(look: Look, list: Int): Boolean? {
        val signs = look.rows(list).filter { it.real }.mapNotNull { signOf(look, it) }.filter(::saysDay).zipWithNext { a, b -> compare(a, b) ?: return null }
        return if (signs.isEmpty() || signs[0] == 0) null else (signs[0] > 0).takeIf { f -> signs.all { it == 0 || it > 0 == f } }
    }

    /** Most apps tell the number of a row. When this one doesn't, a list that was pushed up begins with half a row. */
    private fun isAtTop(look: Look, list: Int, rows: List<Row>): Boolean {
        val nodes = look.screen.nodes
        val top = nodes[rows[0].node]
        if (top.row != null) return rows[0].position == 0
        return !nodes[list].scrollable || top.box.top >= nodes[list].box.top && top.box.height * 5 >= nodes[rows[1].node].box.height * 4
    }

    private fun isPinned(look: Look, list: Int, row: Row): Boolean {
        if (look.headline(list, row.node)?.let { Clean.text(it) in pinned } == true) return true
        return (sequenceOf(row.node) + look.screen.below(row.node)).any { i ->
            look.screen.nodes[i].let { n -> listOf(n.text, n.description, n.state) }.any { it != null && Clean.text(it) in pinned }
        }
    }

    private val pinned = setOf(
        "pinned", "pinned episode", "pin", "featured", "sponsored", "promoted", "ad", "закреплено", "закрепленные", "закреплен", "закрепленный", "реклама",
        "נעוץ", "נעוצים", "מודעה", "ממומן", "закріплено", "закріплені", "fijado", "épinglé", "angeheftet", "sabitlendi", "fissato", "przypięte",
    )

    /** "Friday, December 25" and "Saturday, December 26", or "Episode 13" and "Episode 14". */
    private fun isAlike(a: String?, b: String): Boolean =
        a != null && saysDay(a) && saysDay(b) && Numbers.without(Clean.text(a)) == Numbers.without(Clean.text(b))

    /** It has a day or a small number in it. The number of a phone is somebody. */
    private fun saysDay(name: String?): Boolean {
        val clean = Dates.figures(Clean.text(name))
        val digits = clean.count(Char::isDigit)
        if (digits == 0 || '+' in clean || longNumber.containsMatchIn(clean)) return false
        return digits <= SMALL || dayOf(clean) != null && digits <= if (clock.containsMatchIn(clean)) DAY + SMALL else DAY
    }

    private val longNumber = Regex("\\d{5}")
    private const val SMALL = 4
    private const val DAY = 8

    /** Above 0 when [a] is newer than [b], or has the higher number. Null when nobody can tell. */
    fun compare(a: String?, b: String?): Int? {
        val x = Dates.figures(Clean.text(a))
        val y = Dates.figures(Clean.text(b))
        val m = dayOf(x)
        val n = dayOf(y)
        if ((m == null) != (n == null)) return null
        if (m != null && n != null) {
            val days = between(m, n) ?: return null
            if (days != 0) return days
            val s = minutes(x)
            val t = minutes(y)
            return if (s == null && t == null) {
                0
            } else if (s == null || t == null) {
                null
            } else {
                s.compareTo(t)
            }
        }
        // "9:40" alone is any day, and a day that can't be read is no number.
        if (listOf(x, y).any { clock.containsMatchIn(it) || Numbers.hasTime(it) }) return null
        val p = numbers.findAll(x).map { it.value.toInt() }.toList()
        val q = numbers.findAll(y).map { it.value.toInt() }.toList()
        if (p.isEmpty() || p.size != q.size) return null
        return p.zip(q).firstOrNull { (k, l) -> k != l }?.let { (k, l) -> k.compareTo(l) } ?: 0
    }

    private val numbers = Regex("\\d{1,9}")
    private val clock = Regex("(?<!\\d)(\\d{1,2}):(\\d{2})(?:\\s*([ap])\\.?m)?")

    private fun minutes(clean: String): Int? {
        val (h, m, half) = clock.find(clean)?.destructured ?: return null
        val hour = if (half.isEmpty()) h.toInt() else h.toInt() % 12 + if (half == "p") 12 else 0
        return hour * 60 + m.toInt()
    }

    /** "5/6" has two readings, and one name alone doesn't tell which one is right. */
    private fun dayOf(clean: String): PageDay? =
        Dates.read(clean)?.let { d -> listOfNotNull(d.dayFirst, d.monthFirst).distinct().singleOrNull()?.takeIf { it.month != null } }

    /** Without a year, New Year's Day comes after December and not before it. */
    private fun between(a: PageDay, b: PageDay): Int? {
        fun date(d: PageDay, year: Int) = runCatching { LocalDate.of(year, d.month ?: 1, d.number) }.getOrNull()
        val year = a.year ?: b.year ?: LEAP
        val days = (date(a, a.year ?: year)?.toEpochDay() ?: return null) - (date(b, b.year ?: year)?.toEpochDay() ?: return null)
        val isOpen = a.year == null || b.year == null
        return (if (isOpen && abs(days) > HALF_A_YEAR) -days else days).toInt()
    }

    private const val LEAP = 2_000
    private const val HALF_A_YEAR = 183
    private val elsewhere = setOf(StepKind.OPEN_APP, StepKind.HOME, StepKind.BACK, StepKind.PICK_IN_LIST)

    // ---- His answers -------------------------------------------------------------------------------------------------------

    /** He was asked for this step and took [node]. */
    fun noted(task: Task, at: FlatStep, look: Look, node: Int, hash: WordHash, day: LocalDate?, now: Long): Task {
        val s = at.step
        val row = look.rowOf(node)?.let { (list, r) -> look.rows(list).firstOrNull { it.node == r } }
        if (s.values.byPosition) {
            // He said it himself, or it is still the first one.
            if (s.first == null || row != null && row.real && row.position == 0) return task
            return change(task, s) { it.copy(values = it.values.copy(byPosition = false), first = null) }
        }
        val none = if (s.first == null) task else change(task, s) { it.copy(first = null) }
        if (day == null || row == null || !mayMean(task, at) || Guard.press(look, node) != null || Danger.isOnce(look, node)) return none
        val known = s.first ?: FirstRow()
        val asFirst = s.copy(values = s.values.copy(byPosition = true), first = known, learned = emptyList())
        val found = (Finder().find(look, asFirst, hash) as? Answer.Found)?.node
        fun button(i: Int) = look.pressable(i) ?: i
        val name = nameOf(look, row)
        if (found == null || name == null || button(found) != button(node)) return none
        if (Clean.text(name) == Clean.text(shownName(s.mark))) return none
        val list = look.rowOf(node)?.first ?: return none
        if (!saysDay(shownName(s.mark)) && !isByDay(look, list)) return none
        val sign = if (saysDay(shownName(s.mark))) name else signOf(look, row) ?: return none
        val answers = known.answers.filter { it.day != day.toEpochDay() && Clean.text(it.name) != Clean.text(sign) } + FirstAnswer(day.toEpochDay(), sign)
        val isSure = answers.size >= FirstRow.ENOUGH
        val new = FirstRow(answers.takeLast(FirstRow.ENOUGH), falls(look, list), if (isSure) now else 0)
        return change(task, s) {
            if (isSure) it.copy(values = it.values.copy(byPosition = true), first = new, learned = emptyList()) else it.copy(first = new)
        }
    }

    /** The first one was pressed, and it was right. Nothing older will do from now on. */
    fun worked(task: Task, at: FlatStep, name: String?): Task {
        val first = at.step.first?.takeIf { at.step.values.byPosition } ?: return task
        val last = first.answers.lastOrNull() ?: return task
        if (name == null || (compare(name, last.name) ?: 0) <= 0) return task
        return change(task, at.step) { it.copy(first = first.copy(answers = first.answers.dropLast(1) + last.copy(name = name))) }
    }

    private fun change(task: Task, s: Step, how: (Step) -> Step): Task = task.copy(steps = task.steps.map { if (it.id == s.id) how(it) else it })
}
