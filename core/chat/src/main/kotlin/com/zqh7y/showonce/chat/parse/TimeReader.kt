package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.DayPart
import com.zqh7y.showonce.chat.TimeWish
import com.zqh7y.showonce.tokens.Repeat
import java.time.DateTimeException
import java.time.LocalDate
import java.time.ZonedDateTime

/** What a line says about a time. @property rest the words that have nothing to do with it. */
internal class Reading(val wish: TimeWish, val cost: Int, val rest: List<Token>)

/**
 * Reads "every day at 8", "mon wed 7:30", «завтра в 9», «через полчаса». A line is only understood when every word has
 * its place: what is left over must be the name of a task, or the line means something else.
 */
internal class TimeReader(private val now: ZonedDateTime, private val hours24: Boolean, private val workDays: Set<Int>, private val near: Closeness) {
    /**
     * @param alone the line answers "What time?", so a number needs no "at".
     * @param before what was said about the part of the day before this answer.
     */
    fun read(typed: List<Token>, alone: Boolean = false, before: DayPart? = null): Reading? = Scan(typed, alone, before).run()

    /** Half of a 12-hour clock, or a part of the day that makes 8 a time in the morning or in the evening. */
    private sealed interface Part {
        data object Am : Part
        data object Pm : Part
        data class Of(val part: DayPart) : Part
    }

    private class Clock(val hour: Int, val minute: Int, val part: Part?, val isSure: Boolean)

    private inner class Scan(private val t: List<Token>, private val alone: Boolean, private val before: DayPart?) {
        private var i = 0
        private var cost = 0
        private val rest = ArrayList<Token>()

        /** Words like "to" and «на» say nothing about a time, so they may belong to the name. */
        private val skipped = ArrayList<Token>()

        private var daily = false
        private var weekly = false
        private var once = false
        private val days = sortedSetOf<Int>()
        private val without = sortedSetOf<Int>()
        private var date: LocalDate? = null
        private var clock: Clock? = null
        private var part: DayPart? = null

        /** "In 20 minutes": date and time are known, and nothing else may be said. */
        private var after: ZonedDateTime? = null

        /** Something was said twice or can't be. */
        private var broken = false

        /** A number without "at" or "o'clock" is only a time when there is a day too. */
        private var bare = false

        private val isRussian = t.any { token -> token.word.any { it in 'а'..'я' } }

        fun run(): Reading? {
            while (i < t.size && !broken) {
                val found = attempt(::later) || attempt(::fromNow) || attempt(::every) || attempt(::except) || attempt(::weekdays) ||
                    attempt(::day) || attempt(::clock) || attempt(::partOfDay) || attempt(::onlyOnce) || small()
                if (!found) rest += t[i++]
            }
            val said = wish() ?: return null
            val middle = rest.ifEmpty { return Reading(said, cost, rest) }
            // The name of the task stands in one piece.
            val between = t.subList(t.indexOf(middle.first()), t.indexOf(middle.last()) + 1)
            if (between.any { it !in middle && it !in skipped && it.word !in Phrases.fillers }) return null
            return Reading(said, cost, between)
        }

        private fun wish(): TimeWish? {
            if (broken) return null
            after?.let { at ->
                if (daily || weekly || days.isNotEmpty() || date != null || clock != null) return null
                return TimeWish(Repeat.ONCE, date = at.toLocalDate().toString(), minute = at.hour * 60 + at.minute)
            }
            val hasDay = daily || weekly || days.isNotEmpty() || date != null
            if (!hasDay && clock == null && !once && part == null) return null
            if (bare && !alone && !hasDay) return null
            if (daily && (days.isNotEmpty() || date != null) || days.isNotEmpty() && date != null || weekly && date != null) return null
            if (without.isNotEmpty() && !daily && !weekly) return null
            val c = clock
            val minute = c?.let { minuteOf(it) ?: return null }
            val on = (if (daily && without.isNotEmpty()) (1..7).toSet() else days.toSet()) - without
            if (on.isEmpty() && without.isNotEmpty()) return null
            val day = when {
                date != null -> TimeWish(Repeat.ONCE, date = date.toString())
                once -> TimeWish(Repeat.ONCE, date = days.singleOrNull()?.let(::next)?.toString())
                daily && without.isEmpty() || on.size == 7 -> TimeWish(Repeat.DAILY)
                weekly || on.size > 1 -> TimeWish(Repeat.DAYS, on)
                else -> TimeWish(null, on)
            }
            // "Every evening" is no time yet, but it says what "8" will mean.
            return day.copy(minute = minute, halfOpen = c != null && isHalfOpen(c), part = part.takeIf { c == null })
        }

        // ---- Reading words ------------------------------------------------------------------------------------------

        /** Tries to read something. If it isn't that, everything is as before. */
        private fun attempt(read: () -> Boolean): Boolean {
            val at = i
            val paid = cost
            if (read()) return true
            i = at
            cost = paid
            return false
        }

        /** Reads one of these words, if it comes next. */
        private fun eat(words: Set<String>): Boolean {
            val typed = t.getOrNull(i)?.word ?: return false
            cost += near.best(typed, words) ?: return false
            i++
            return true
        }

        private fun maybe(words: Set<String>): Boolean = attempt { eat(words) } || true

        private fun number(): Int? {
            val w = t.getOrNull(i)?.word ?: return null
            val n = w.toIntOrNull() ?: TimeWords.numbers.entries.firstOrNull { w in it.value }?.key ?: return null
            i++
            return n
        }

        private fun dayPart(): DayPart? {
            val at = i
            val paid = cost
            maybe(TimeWords.inThe)
            val found = when {
                eat(TimeWords.morning) -> DayPart.MORNING
                eat(TimeWords.evening) -> DayPart.EVENING
                eat(TimeWords.night) -> DayPart.NIGHT
                eat(TimeWords.afternoon) -> DayPart.AFTERNOON
                else -> null
            }
            if (found == null) {
                i = at
                cost = paid
            }
            return found
        }

        private fun half(): Part? = when {
            attempt { eat(TimeWords.am) } -> Part.Am
            attempt { eat(TimeWords.pm) } -> Part.Pm
            else -> dayPart()?.let(Part::Of)
        }

        /** A number of minutes: "30", "thirty", "forty five". */
        private fun minuteWord(): Int? {
            val at = i
            val first = number()?.takeIf { it in 10..59 }
            if (first == null) {
                i = at
                return null
            }
            if (first % 10 != 0 || first == 10 || t[at].isNumber) return first
            val behind = i
            val more = t.getOrNull(i)?.takeIf { !it.isNumber }?.let { number() }?.takeIf { it in 1..9 }
            if (more == null) i = behind
            return first + (more ?: 0)
        }

        // ---- "In 20 minutes", «через полчаса» -----------------------------------------------------------------------

        private fun later(): Boolean = eat(TimeWords.after) && passes()

        /** "5 minutes from now", "an hour later" */
        private fun fromNow(): Boolean {
            val at = i
            if (amount() == null || !(attempt { eat(TimeWords.fromHere) && eat(TimeWords.now) } || eat(TimeWords.later))) return false
            val behind = i
            i = at
            return passes().also { i = behind }
        }

        private fun passes(): Boolean {
            var minutes = 0
            var some = false
            while (true) {
                val m = amount() ?: break
                minutes += m
                some = true
                maybe(TimeWords.and)
            }
            if (!some) return laterDays()
            if (minutes !in 1..MOST_MINUTES || after != null) return false
            after = now.plusMinutes(minutes.toLong())
            return true
        }

        /** Minutes in "20 minutes", "half an hour", «полтора часа». */
        private fun amount(): Int? {
            val at = i
            val paid = cost
            val found = when {
                eat(TimeWords.halfHour) -> 30
                eat(TimeWords.half) && (maybe(TimeWords.of) && eat(TimeWords.hours)) -> 30
                else -> null
            } ?: run {
                i = at
                cost = paid
                if (eat(TimeWords.oneAndHalf) && eat(TimeWords.hours)) 90 else null
            } ?: run {
                i = at
                cost = paid
                if (eat(TimeWords.quarter) && maybe(TimeWords.of) && eat(TimeWords.hours)) 15 else null
            } ?: run {
                i = at
                cost = paid
                val decimal = t.getOrNull(i)?.word?.replace(',', '.')?.takeIf { '.' in it }?.toDoubleOrNull()
                if (decimal != null) {
                    i++
                    if (eat(TimeWords.hours)) (decimal * 60).toInt() else null
                } else {
                    val n = number() ?: 1.also { maybe(TimeWords.of) }
                    when {
                        n > MOST_MINUTES -> null
                        eat(TimeWords.minutes) -> n
                        eat(TimeWords.hours) -> n * 60
                        else -> null
                    }
                }
            }
            if (found == null) {
                i = at
                cost = paid
            }
            return found
        }

        /** "In 3 days", «через неделю». */
        private fun laterDays(): Boolean {
            val n = number() ?: 1.also { maybe(TimeWords.of) }
            val far = when {
                eat(TimeWords.day) -> n
                eat(TimeWords.week) -> n * 7
                else -> return false
            }
            return setDate(now.toLocalDate().plusDays(far.toLong().coerceIn(1, MOST_DAYS)))
        }

        // ---- Days ---------------------------------------------------------------------------------------------------

        private fun every(): Boolean {
            if (eat(TimeWords.daily)) return daily()
            val start = i
            if (eat(TimeWords.times) && maybe(TimeWords.of) && maybe(TimeWords.on)) {
                // "2 times a day" can't be planned.
                if (start > 0 && rest.lastOrNull() === t[start - 1] && t[start - 1].word.let { w -> w.all { it.isDigit() } || w in TimeWords.many }) {
                    broken = true
                    return false
                }
                if (eat(TimeWords.day)) return daily()
                if (eat(TimeWords.week)) return add(emptySet())
            }
            i = start
            if (eat(TimeWords.weekly)) return add(emptySet())
            val each = eat(TimeWords.every)
            if (each && eat(TimeWords.day)) return daily()
            if (each && eat(TimeWords.week)) return add(emptySet())
            // «По утрам», «по средам»
            val often = !each && eat(TimeWords.by)
            if (each || often) {
                dayPart()?.let { p ->
                    part = p
                    return daily()
                }
            }
            if (!each && !often) maybe(TimeWords.on)
            val at = i
            if (eat(TimeWords.weekday)) {
                maybe(TimeWords.day)
                return add(workDays)
            }
            if (eat(TimeWords.working) && eat(TimeWords.day)) return add(workDays)
            i = at
            if (eat(TimeWords.weekend) && maybe(TimeWords.day)) return add((1..7).toSet() - workDays)
            i = at
            if (!each && !often) return false
            val list = list() ?: return false
            return add(list)
        }

        private fun daily(): Boolean {
            daily = true
            return true
        }

        private fun add(some: Collection<Int>): Boolean {
            days += some
            weekly = true
            return true
        }

        private fun except(): Boolean {
            if (!eat(TimeWords.except)) return false
            maybe(TimeWords.except)
            maybe(TimeWords.on)
            if (eat(TimeWords.weekend)) {
                without += (1..7).toSet() - workDays
                return true
            }
            without += list() ?: return false
            return true
        }

        private fun weekdays(): Boolean {
            maybe(TimeWords.on)
            val next = attempt { eat(TimeWords.next) }
            val from = i
            val found = list() ?: return false
            if (next) return found.singleOrNull()?.let { setDate(next(it)) } ?: false
            days += found
            // "Mondays" are all of them.
            if (found.size > 1 || t[from].word.let { it.endsWith("days") }) weekly = true
            return true
        }

        /** "Mon wed", "monday, wednesday and friday", "mon-fri", «с понедельника по четверг». */
        private fun list(): Set<Int>? {
            val out = sortedSetOf<Int>()
            while (true) {
                val at = i
                val paid = cost
                if (out.isNotEmpty()) maybe(TimeWords.and)
                maybe(TimeWords.on)
                val first = weekday()
                if (first == null) {
                    i = at
                    cost = paid
                    break
                }
                out += first
                val behind = i
                val paidSoFar = cost
                if (eat(TimeWords.until)) {
                    val last = weekday()
                    if (last != null) {
                        var d: Int = first
                        while (d != last) {
                            d = d % 7 + 1
                            out += d
                        }
                        continue
                    }
                }
                i = behind
                cost = paidSoFar
            }
            return out.takeIf { it.isNotEmpty() }
        }

        private fun weekday(): Int? {
            // «В пять» isn't «в пят», which would be Friday.
            if (TimeWords.numbers.values.any { t.getOrNull(i)?.word in it }) return null
            return TimeWords.weekdays.indices.firstOrNull { attempt { eat(TimeWords.weekdays[it]) } }?.plus(1)
        }

        /** The next such day after today. */
        private fun next(weekday: Int): LocalDate = (1L..7L).map { now.toLocalDate().plusDays(it) }.first { it.dayOfWeek.value == weekday }

        private fun setDate(d: LocalDate): Boolean {
            if (date != null) broken = true
            date = d
            return true
        }

        private fun day(): Boolean {
            val today = now.toLocalDate()
            maybe(TimeWords.on)
            if (eat(TimeWords.today)) return setDate(today)
            if (eat(TimeWords.tonight)) {
                part = DayPart.EVENING
                return setDate(today)
            }
            if (eat(TimeWords.tomorrow)) return setDate(today.plusDays(1))
            if (eat(TimeWords.dayAfter)) return setDate(today.plusDays(2))
            val at = i
            if (eat(TimeWords.day) && eat(TimeWords.afterThat) && eat(TimeWords.tomorrow)) return setDate(today.plusDays(2))
            i = at
            return written()
        }

        /** "25 december", "dec 25", "25.12.2026", "2026-12-25". */
        private fun written(): Boolean {
            val w = t.getOrNull(i)?.word ?: return false
            val pieces = w.split('.', '-').mapNotNull { it.toIntOrNull() }
            // "27.12" is a day when it can't be a time, or when the time stands somewhere else.
            if (pieces.size == 2 && '.' in w && (pieces[0] > 23 || t.indices.any { it != i && time.matches(t[it].word) })) {
                i++
                return comes(month = pieces[1], day = pieces[0])
            }
            if (pieces.size == 3) {
                i++
                val (y, m, d) = if (pieces[0] > 31) pieces else pieces.reversed()
                return dateOf(y, m, d)?.let(::setDate) ?: false
            }
            if (attempt { inWords()?.let { day -> month()?.let { comes(it, day) } } == true }) return true
            val at = i
            val first = dayOfMonth()
            if (first != null) {
                val (day, isDay) = first
                attempt {
                    maybe(TimeWords.of)
                    val month = month()
                    month != null && comes(month, day)
                } && return true
                if (isDay) return comesNext(day)
            }
            i = at
            val month = month() ?: return false
            return dayOfMonth()?.let { comes(month, it.first) } ?: false
        }

        /** «Первого», «двадцать пятого» */
        private fun inWords(): Int? {
            val tens = t.getOrNull(i)?.word?.let { w -> listOf("двадцать" to 20, "тридцать" to 30).firstOrNull { it.first == w }?.second }
            if (tens != null) i++
            val w = t.getOrNull(i)?.word ?: return null
            if (tens == null && w == "тридцатого") return 30.also { i++ }
            val n = TimeWords.datesInWords.indexOf(w) + 1
            i++
            return if (n == 0 || tens != null && n > 9) null else n + (tens ?: 0)
        }

        /** 27, and whether "27th" or «27-го» said that it is a day. */
        private fun dayOfMonth(): Pair<Int, Boolean>? {
            maybe(setOf("the"))
            val n = number()?.takeIf { it in 1..31 } ?: return null
            val isDay = attempt { maybe(setOf("-")) && t[i - 1].end >= t[i - 1].start && eat(TimeWords.th) }
            return n to isDay
        }

        /** "On the 27th" is in this month, or in the next one that has such a day. */
        private fun comesNext(day: Int): Boolean {
            val today = now.toLocalDate()
            val months = (0L..2L).map { today.withDayOfMonth(1).plusMonths(it) }
            return months.mapNotNull { dateOf(it.year, it.monthValue, day) }.firstOrNull { !it.isBefore(today) }?.let(::setDate) ?: false
        }

        private fun month(): Int? = TimeWords.months.indices.firstOrNull { attempt { eat(TimeWords.months[it]) } }?.plus(1)

        /** This year, or next year when that day is over. 29 February can be up to eight years away. */
        private fun comes(month: Int, day: Int): Boolean {
            val today = now.toLocalDate()
            return (0..8).mapNotNull { dateOf(today.year + it, month, day) }.firstOrNull { !it.isBefore(today) }?.let(::setDate) ?: false
        }

        private fun dateOf(y: Int, m: Int, d: Int): LocalDate? = try {
            LocalDate.of(y, m, d)
        } catch (_: DateTimeException) {
            null
        }

        // ---- The time of day ----------------------------------------------------------------------------------------

        private fun clock(): Boolean {
            val at = attempt { eat(TimeWords.at) }
            val found = special() ?: lunch(at) ?: hands() ?: digits(at) ?: return false
            if (clock != null) broken = true
            clock = found
            return true
        }

        private fun lunch(at: Boolean): Clock? = if (at && eat(TimeWords.lunch)) Clock(12, 0, null, isSure = true) else null

        private fun special(): Clock? = when {
            eat(TimeWords.noon) -> Clock(12, 0, null, isSure = true)
            eat(TimeWords.midnight) -> Clock(0, 0, null, isSure = true)
            else -> null
        }

        /** "Half past 7", "quarter to 8", «без четверти восемь», «полвосьмого». */
        private fun hands(): Clock? {
            val at = i
            val paid = cost
            fun back(): Clock? {
                i = at
                cost = paid
                return null
            }
            // «Полвосьмого» and «половина восьмого» are half an hour before eight.
            val w = t.getOrNull(i)?.word.orEmpty()
            val glued = TimeWords.ordinals.indexOfFirst { w == "пол$it" }
            if (glued >= 0) {
                i++
                return clockOf(glued, 30)
            }
            if (eat(TimeWords.halfOf)) ordinal()?.let { n -> return clockOf(n - 1, 30) }
            back()
            if (eat(TimeWords.quarter)) ordinal()?.let { n -> return clockOf(n - 1, 15) }
            back()
            if (eat(TimeWords.half) && eat(TimeWords.past)) number()?.let { return clockOf(it, 30) }
            back()
            if (eat(TimeWords.quarter)) {
                if (eat(TimeWords.past)) number()?.let { return clockOf(it, 15) }
                if (eat(TimeWords.to)) number()?.let { return clockOf(it - 1, 45) }
            }
            back()
            // "Five past eight", "twenty to eight", «десять минут восьмого»
            val some = minutesOf5()
            if (some != null) {
                maybe(TimeWords.minutes)
                if (eat(TimeWords.past)) number()?.let { return clockOf(it, some) }
                if (eat(TimeWords.to)) number()?.let { return clockOf(it - 1, 60 - some) }
                ordinal()?.let { return clockOf(it - 1, some) }
            }
            back()
            if (eat(TimeWords.minus)) {
                val less = if (eat(TimeWords.quarter)) 15 else minutesOf5()?.also { maybe(TimeWords.minutes) }
                val hour = number()
                if (less != null && less in 1..30 && hour != null) return clockOf(hour - 1, 60 - less)
            }
            return back()
        }

        /** Nobody says "seven past eight". */
        private fun minutesOf5(): Int? {
            val at = i
            val n = number() ?: return null
            val all = if (n == 20) n + (attempt { number() == 5 }.let { if (it) 5 else 0 }) else n
            if (all % 5 == 0 && all in 5..25) return all
            i = at
            return null
        }

        /** «Восьмого» is 8. */
        private fun ordinal(): Int? {
            val w = t.getOrNull(i)?.word ?: return null
            val n = TimeWords.ordinals.indexOf(w)
            if (n < 0) return null
            i++
            return n + 1
        }

        private fun clockOf(hour: Int, minute: Int): Clock? {
            val h = if (hour == 0) 12 else hour
            return if (h in 1..23) Clock(h, minute, half(), isSure = false) else null
        }

        /** @param at there was an "at" in front. */
        private fun digits(at: Boolean): Clock? {
            val token = t.getOrNull(i) ?: return null
            val w = token.word
            if (':' in w || '.' in w) {
                val (h, m) = w.split(':', '.').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return null
                if (h !in 0..24 || m !in 0..59) return null
                i++
                maybe(TimeWords.oClock)
                return Clock(h, m, half(), isSure = w.startsWith("0"))
            }
            // «В час» without a number is one o'clock.
            if (at && w == "час") {
                i++
                return Clock(1, 0, half() ?: Part.Of(DayPart.AFTERNOON), isSure = true)
            }
            if (token.isNumber && w.length in 3..4 && (at || alone)) {
                i++
                val h = w.dropLast(2).toInt()
                val m = w.takeLast(2).toInt()
                return if (h in 0..23 && m in 0..59) Clock(h, m, half(), isSure = w.startsWith("0")) else null
            }
            val hour = number() ?: return null
            if (hour !in 0..24) return null
            // "2 times a day" says nothing about two o'clock.
            if (t.getOrNull(i)?.let { near.best(it.word, TimeWords.times) } != null) return null
            val said = attempt { eat(TimeWords.oClock) }
            val minute = minutes()
            val p = half()
            // Seven without anything around it may be a part of a name.
            if (!at && !said && p == null) bare = true
            return Clock(hour, minute, p, isSure = w.startsWith("0"))
        }

        /** The 30 in "8 30" and in «8 часов 30 минут». */
        private fun minutes(): Int {
            val token = t.getOrNull(i) ?: return 0
            if (token.isNumber && token.word.length != 2) return 0
            val said = if (token.word == "00") 0.also { i++ } else minuteWord() ?: return 0
            maybe(TimeWords.minutes)
            return said
        }

        private fun minuteOf(c: Clock): Int? {
            val h = c.hour
            val hour = when (val p = c.part ?: said()) {
                null -> h

                Part.Am -> if (h in 1..12) h % 12 else return null

                Part.Pm -> if (h in 1..12) h % 12 + 12 else return null

                is Part.Of -> when (p.part) {
                    DayPart.MORNING -> h

                    DayPart.AFTERNOON -> if (h in 1..7) h + 12 else h

                    DayPart.EVENING -> if (h in 4..11) {
                        h + 12
                    } else if (h == 12) {
                        0
                    } else {
                        h
                    }

                    DayPart.NIGHT -> if (h in 8..11) {
                        h + 12
                    } else if (h == 12) {
                        0
                    } else {
                        h
                    }
                }
            }
            // 24:00 is midnight.
            return hour % 24 * 60 + c.minute
        }

        /** In this line or before it. */
        private fun said(): Part? = (part ?: before)?.let(Part::Of)

        private fun isHalfOpen(c: Clock): Boolean = !c.isSure && c.part == null && said() == null && c.hour in 1..11 && !hours24 && !isRussian

        // ---- The rest -----------------------------------------------------------------------------------------------

        /** "Tomorrow morning at 9", «вечером в 9». */
        private fun partOfDay(): Boolean {
            val at = i
            val direct = t.getOrNull(i)?.word in TimeWords.alone
            val p = dayPart() ?: return false
            // The bare word "morning" is only a part of the day right behind a day, or as an answer. Else it may be the name of a task.
            if (!alone && !direct && i - at == 1 && !(at > 0 && t[at - 1] !in rest && (date != null || days.isNotEmpty()))) return false
            if (part != null && part != p) broken = true
            part = p
            return true
        }

        private fun onlyOnce(): Boolean {
            if (!eat(TimeWords.once) && !(eat(TimeWords.one) && eat(TimeWords.times))) return false
            once = true
            return true
        }

        /** "Set", "run", "at": they belong to every sentence about times. */
        private fun small(): Boolean {
            val w = t[i].word
            if (w !in TimeWords.small) return false
            if (w in TimeWords.at || w in TimeWords.on) skipped += t[i]
            i++
            return true
        }
    }

    private companion object {
        val time = Regex("\\d{1,2}(?:[.:]\\d{2})?")
        const val MOST_MINUTES = 24 * 60
        const val MOST_DAYS = 365L
    }
}
