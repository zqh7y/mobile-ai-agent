package com.zqh7y.showonce.chat

import com.zqh7y.showonce.chat.parse.Parser
import com.zqh7y.showonce.chat.parse.Which
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Due
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.Timetable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.math.abs

// When a task runs by itself. What is due decides the timetable. Here it is set, and here is said what comes of it.

/** Goes on with what is known already, and asks for one thing at a time. */
internal fun Talk.setTime(taskId: String, said: TimeWish) {
    val t = task(taskId) ?: return gone()
    talkAbout(t)
    val w = complete(said)
    fun way(word: Text, to: TimeWish) = choice(word, Act.SetTime(t.id, to))
    fun ask(words: Words, vararg ways: Choice) = waitFor(Waiting.Time(t.id, w), words, ways.toList())
    val minute = w.minute
    val cancel = choice(Text.CANCEL, Act.Nothing)
    when {
        w.repeat == null && w.days.isNotEmpty() ->
            ask(Words(Text.ONCE_OR_WEEKLY, Arg.Days(w.days)), way(Text.ONCE, w.copy(repeat = Repeat.ONCE)), way(Text.EVERY_WEEK, w.copy(repeat = Repeat.DAYS)))

        w.repeat == null -> {
            val ways =
                listOf(
                    way(Text.ONCE, w.copy(repeat = Repeat.ONCE)),
                    way(Text.EVERY_DAY, w.copy(repeat = Repeat.DAILY)),
                    way(Text.PICK_DAYS, w.copy(repeat = Repeat.DAYS)),
                )
            val p = plan(t.id)
            val none = choice(Text.REMOVE_TIME, Act.RemoveTime(t.id)).takeIf { p?.on == true }
            // It came from a file and is switched off. One press, and it counts again.
            val before = p?.takeIf { !it.on && it.repeat != Repeat.ONCE && minute == null }
                ?.let { Choice(Notes.time(it), Act.SetTime(t.id, TimeWish(it.repeat, it.days, minute = it.minute))) }
            waitFor(Waiting.Time(t.id, w), Words(Text.WHEN), listOfNotNull(before) + ways + listOfNotNull(none))
        }

        w.repeat == Repeat.DAYS && w.days.isEmpty() -> askDays(t, w)

        w.repeat == Repeat.ONCE && w.date == null && minute == null ->
            ask(Words(Text.WHICH_DAY), way(Text.TODAY, w.copy(date = "$today")), way(Text.TOMORROW, w.copy(date = "${today.plusDays(1)}")))

        minute == null -> ask(Words(Text.WHAT_TIME), cancel)

        w.halfOpen -> ask(
            Words(Text.MORNING_OR_EVENING),
            way(Text.MORNING, w.copy(halfOpen = false)),
            way(Text.EVENING, w.copy(minute = minute + HALF_DAY, halfOpen = false)),
        )

        w.repeat == Repeat.ONCE && isOver(LocalDate.parse(w.date), minute) -> {
            val tomorrow = way(Text.TOMORROW, w.copy(date = "${today.plusDays(1)}"))
            waitFor(Waiting.Time(t.id, w.copy(minute = null)), Words(Text.TIME_OVER), listOf(tomorrow, cancel))
        }

        else -> {
            val ran = world.runs.filter { it.taskId == t.id }.map { it.start }
            plan(t, Timetable.begin(TimePlan(t.id, w.repeat, minute, w.days, w.date, from = now), ran, world.now, world.moment))
        }
    }
}

/** What goes without saying isn't asked. */
private fun Talk.complete(w: TimeWish): TimeWish {
    val minute = w.minute
    return when {
        w.date == null && w.days.size == 7 && w.repeat != Repeat.ONCE || w.repeat == Repeat.DAILY -> w.copy(
            repeat = Repeat.DAILY,
            days = emptySet(),
            date = null,
        )

        w.date == null && w.days.size > 1 && w.repeat == null -> w.copy(repeat = Repeat.DAYS)

        w.date == null && w.repeat != Repeat.ONCE -> w

        // The next such day. Today is one as long as the time is still to come.
        w.date == null && w.days.isNotEmpty() -> {
            val day = (0L..7L).map { today.plusDays(it) }.first { it.dayOfWeek.value in w.days && (it != today || minute != null && !isOver(it, minute)) }
            complete(w.copy(days = emptySet(), date = "$day"))
        }

        // The next time the clock shows this.
        w.date == null -> if (minute == null || w.halfOpen) w else w.copy(date = "${if (isOver(today, minute)) today.plusDays(1) else today}")

        // "Today at 8", said in the afternoon, can only be the evening.
        w.date == "$today" && w.halfOpen && minute != null && isOver(today, minute) && !isOver(today, minute + HALF_DAY) ->
            w.copy(repeat = Repeat.ONCE, days = emptySet(), minute = minute + HALF_DAY, halfOpen = false)

        else -> w.copy(repeat = Repeat.ONCE, days = emptySet())
    }
}

private fun Talk.isOver(day: LocalDate, minute: Int): Boolean = !at(day, minute).isAfter(world.now)

private fun Talk.at(day: LocalDate, minute: Int): ZonedDateTime =
    ZonedDateTime.of(day, LocalTime.MIDNIGHT.plusMinutes(minute.toLong()), world.now.zone)

/** Beginning with the work days of this country, or with what was planned until now. */
private fun Talk.askDays(t: Task, w: TimeWish) {
    val days = plan(t.id)?.takeIf { it.repeat == Repeat.DAYS }?.days ?: world.workDays
    stopWaiting()
    say(Text.WHICH_DAYS)
    add(Who.APP, Body.WeekDays(days), listOf(choice(Text.OK, Act.SetTime(t.id, w.copy(days = days))), choice(Text.CANCEL, Act.Nothing)))
    waitingAt(Waiting.Time(t.id, w.copy(days = days)))
}

internal fun Talk.pressedDay(e: Event.PressedDay) {
    val m = message(e.message)?.takeIf { it.isOpen } ?: return
    val old = (m.body as? Body.WeekDays)?.days ?: return
    val days = (if (e.day in old) old - e.day else old + e.day).filterTo(sortedSetOf()) { it in 1..7 }.toSet()
    val choices = m.choices.map { c -> (c.act as? Act.SetTime)?.let { c.copy(act = it.copy(wish = it.wish.copy(days = days))) } ?: c }
    change(m.id) { it.copy(body = Body.WeekDays(days), choices = choices) }
    val w = memory.waiting
    if (w is Waiting.Time && memory.question == m.id) memory = memory.copy(waiting = w.copy(wish = w.wish.copy(days = days)))
}

private fun Talk.plan(t: Task, p: TimePlan) {
    stopWaiting()
    setTime(p)
    // Everybody got it today already, and "every day" can begin tomorrow. "Today at 6" is wanted once more.
    val isOver = unfinished(t.id) != null && !canGoOn(t)
    val gotIt = runs.any { it.taskId == t.id && (isOver || it.how == RunEnd.DONE) && dayOf(it.start) == today }
    if (p.repeat != Repeat.ONCE && t.warnBeforeRun && gotIt) handled(t.id, today)
    // A time from before may just be asked for.
    memory = memory.copy(due = memory.due.filter { it.taskId != t.id })
    val name = Arg.Name(t.name)
    val time = Arg.Time(p.minute)
    when (p.repeat) {
        Repeat.DAILY -> say(Text.TIME_SET_DAILY, name, time)

        Repeat.DAYS -> say(
            Text.TIME_SET_DAYS,
            name,
            Arg.Days(p.days),
            time,
            choices = listOf(choice(Text.OTHER_DAYS, Act.SetTime(t.id, TimeWish(Repeat.DAYS, minute = p.minute)))),
        )

        Repeat.ONCE -> say(Text.TIME_SET_ONCE, name, Arg.Day(p.date.orEmpty()), time)
    }
    if (!canAct) needsSwitch()
    if (!world.mayNotify && !memory.askedToNotify) {
        memory = memory.copy(askedToNotify = true)
        effect(Effect.AskNotifications)
    }
}

/** @param inChat false on the page of the task, which shows it anyway. */
internal fun Talk.noTime(taskId: String, inChat: Boolean) {
    val t = task(taskId) ?: return gone()
    val had = plan(t.id)?.on == true
    removeTime(t.id)
    memory = memory.copy(due = memory.due.filter { it.taskId != t.id }, queue = memory.queue - t.id)
    if (inChat) say(if (had) Text.TIME_REMOVED else Text.NO_TIME, Arg.Name(t.name))
}

/** Nobody said that the time should go, so a plan is never lost because of that. */
internal fun Talk.askNoTime(taskId: String) {
    val t = task(taskId) ?: return gone()
    // It has no time, so he means something else with "turn it off".
    if (plan(t.id)?.on == true) askNoTime(t, Text.REMOVE_TIME_Q) else about(t)
}

private fun Talk.askNoTime(t: Task, words: Text) {
    talkAbout(t)
    say(words, Arg.Name(t.name), choices = listOf(choice(Text.REMOVE_TIME, Act.RemoveTime(t.id)), choice(Text.CANCEL, Act.Nothing)))
}

/** An honest no, and what is nearest to it. */
internal fun Talk.cant(a: Act.Cant) {
    val t = task(a.taskId) ?: return gone()
    talkAbout(t)
    val cancel = choice(Text.CANCEL, Act.Nothing)
    when (a.what) {
        Limit.EVERY_OTHER_DAY ->
            say(Text.EVERY_OTHER_DAY, choices = listOf(choice(Text.PICK_DAYS, Act.SetTime(t.id, TimeWish(Repeat.DAYS, minute = a.minute))), cancel))

        // What is planned only once is over without its time.
        Limit.ONE_DAY -> when (plan(t.id)?.takeIf { it.on }?.repeat) {
            null -> say(Text.NO_TIME, Arg.Name(t.name))
            Repeat.ONCE -> askNoTime(t, Text.REMOVE_TIME_Q)
            Repeat.DAILY, Repeat.DAYS -> askNoTime(t, Text.SKIP_DAY)
        }

        Limit.SEVERAL_TIMES -> say(Text.ONCE_EACH, choices = listOf(Choice(Words(Text.RUN), Act.Run(t.id), acts = true), cancel))

        Limit.SEVERAL_A_DAY -> onceADay(Which.One(t.id))
    }
}

/** "Change morning to 9" says nothing about the days, so they stay. */
internal fun Talk.moved(taskId: String, w: TimeWish): TimeWish {
    val p = plan(taskId)?.takeIf { it.on } ?: return w
    // "Only on weekdays" says nothing about the time.
    if (w.minute == null && (w.repeat == Repeat.DAILY || w.repeat == Repeat.DAYS)) return w.copy(minute = p.minute)
    return if (w.minute == null || w != TimeWish(minute = w.minute, halfOpen = w.halfOpen)) w else w.copy(repeat = p.repeat, days = p.days, date = p.date)
}

/** The answer to a question about a time. False when it isn't one. */
internal fun Talk.isTime(w: Waiting.Time, typed: String, parser: Parser): Boolean {
    val said = parser.time(typed, w.wish.part) ?: return false
    val old = w.wish
    // "When?" "At 10": then the days of its plan stay as they are.
    val isOnlyTime = said.minute != null && said == TimeWish(minute = said.minute, halfOpen = said.halfOpen)
    if (isOnlyTime && old == TimeWish() && plan(w.taskId)?.let { it.on && it.repeat != Repeat.ONCE } == true) {
        setTime(w.taskId, moved(w.taskId, said))
        return true
    }
    val saysDay = said.repeat != null || said.days.isNotEmpty() || said.date != null
    // "Monday" is every Monday behind "Which days?", and the next one behind "Once".
    val repeat = said.repeat ?: old.repeat.takeIf { said.days.isNotEmpty() && old.repeat != Repeat.DAILY }
    // "Every week" says nothing new about the days.
    val day = if (saysDay) {
        said.copy(
            repeat = repeat,
            days = said.days.ifEmpty {
                old.days.takeIf { said.date == null && said.repeat != Repeat.DAILY }.orEmpty()
            },
        )
    } else {
        old
    }
    val time = if (said.minute != null) said else old
    setTime(w.taskId, TimeWish(day.repeat, day.days, day.date, time.minute, time.halfOpen, said.part ?: old.part).settled())
    return true
}

/** "In the evening" says which half of the day it is. */
private fun TimeWish.settled(): TimeWish {
    val m = minute ?: return this
    if (!halfOpen || part == null) return this
    val isLate = part == DayPart.AFTERNOON || part == DayPart.EVENING || part == DayPart.NIGHT && m >= LATE_NIGHT
    return copy(minute = if (isLate) m + HALF_DAY else m, halfOpen = false)
}

// ---- The time has come ----------------------------------------------------------------------------------------------

internal fun Talk.timeCame(e: Event.TimeCame) {
    // Those of the same minute come in the order of the tasks.
    fun List<Due>.sorted() = sortedWith(compareBy({ it.at }, { place(it.plan.taskId) }))
    e.missed.sorted().forEach(::missed)
    val turns = e.start.sorted().mapNotNull { turn(it, asks = false) } + e.ask.sorted().mapNotNull { turn(it, asks = true) }
    val come = turns.map { it.taskId }.toSet()
    // The others may be counting down right now.
    memory = memory.copy(due = memory.due.filter { it.taskId !in come } + turns)
    next(come)
}

/** Null when it can't run anyway. Then this is said now, and nobody is asked first. */
private fun Talk.turn(d: Due, asks: Boolean): Turn? {
    val id = d.plan.taskId
    val t = task(id)
    if (t == null) removeTime(id)
    if (t == null || plan(id) == null || !canAct || id in memory.queue) return null
    go(t)
    if (isRefused(t, unfinished(id)?.takeIf { canGoOn(t) }?.let { goingOn(t, it) } ?: RunWish(id), before = { stripes(listOf(t)) })) {
        handled(id, d.day)
        return null
    }
    val old = memory.due.firstOrNull { it.taskId == id && it.day == "${d.day}" }
    // It was on time. Only another one was before it, or its countdown was cut off.
    val wasOnTime = old != null && !old.asks && d.at.plusMinutes(Timetable.PATIENCE_MINUTES).isAfter(world.now)
    val needsAnswer = t.careful || t.counted.any { it.step.needsText }
    return Turn(id, "${d.day}", needsAnswer || asks && !wasOnTime, old?.told ?: 0)
}

private fun Talk.place(taskId: String): Int = tasks.indexOfFirst { it.id == taskId }

internal fun Talk.handled(id: String, day: LocalDate) {
    // A question or a run from the time when the clock was wrong. By this clock that day is still to come.
    if (day > today.plusDays(1)) return
    plan(id)?.let { setTime(Timetable.handled(it, day, world.moment)) }
}

/** Whoever starts it by hand takes care of a time that is still open. Nobody is asked about it any more. */
internal fun Talk.takesCare(t: Task) {
    plan(t.id)?.takeIf { it.on }?.let { near(it, world.now.minusHours(Timetable.LATE_HOURS), world.now) }?.let { handled(t.id, it) }
    memory = memory.copy(due = memory.due.filter { it.taskId != t.id }, queue = memory.queue - t.id)
}

/**
 * One day, one run. A run counts for the time it is nearest to, and whatever sends something goes out only once
 * a day, no matter when.
 * @param began when that run began.
 */
internal fun Talk.tookCare(t: Task, began: Long) {
    val p = plan(t.id)?.takeIf { it.on } ?: return
    val start = Instant.ofEpochMilli(began).atZone(world.now.zone)
    val day = near(p, start.minusHours(Timetable.LATE_HOURS), start)
        ?: near(p, start, start.plusHours(Timetable.LATE_HOURS))
        ?: start.toLocalDate().takeIf { t.warnBeforeRun && p.isFor(it) }
    if (day != null) handled(t.id, day)
}

/** The day of a planned time in between. */
private fun Talk.near(p: TimePlan, from: ZonedDateTime, to: ZonedDateTime): LocalDate? =
    (0L..1L).map { from.toLocalDate().plusDays(it) }.firstOrNull { d -> p.isFor(d) && at(d, p.minute).let { !it.isBefore(from) && !it.isAfter(to) } }

private fun TimePlan.isFor(day: LocalDate): Boolean = when (repeat) {
    Repeat.ONCE -> date == "$day"
    Repeat.DAILY -> true
    Repeat.DAYS -> day.dayOfWeek.value in days
}

internal fun Talk.dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(world.now.zone).toLocalDate()

private fun Talk.missed(d: Due) {
    val t = task(d.plan.taskId) ?: return removeTime(d.plan.taskId)
    // Mostly the phone was locked or off. But not when somebody was asked, or when only the app was off.
    val at = d.at.toInstant().toEpochMilli()
    val wasTold = memory.due.any { it.taskId == t.id && it.told > 0 }
    val wasOff = !canAct || memory.onSince > at
    plan(t.id)?.let { setTime(Timetable.missed(it, d.day, world.moment)) }
    // Whoever turned everything off knows it.
    if (memory.power == Power.PAUSED) return
    val name = Arg.Name(t.name)
    val time = Arg.Time(d.plan.minute)
    val words = when {
        wasTold || wasOff -> Words(Text.MISSED, name)
        d.day == today -> Words(Text.MISSED_TIME, name, time)
        else -> Words(Text.MISSED_DAY, name, Arg.Day("${d.day}"), time)
    }
    // After a week in a drawer there is one line for each task, and not one for each day.
    unsay { m -> m.text in missing && m.choices.any { it.act == Act.Run(t.id) } }
    // "Run it" means this one now.
    talkAbout(t)
    // The same words may stand there from yesterday, and he has read those.
    val was = isNews
    isNews = true
    say(words, listOf(choice(Text.RUN, Act.Run(t.id))))
    isNews = was
}

private val missing = setOf(Text.MISSED, Text.MISSED_TIME, Text.MISSED_DAY)

/** "Run it" or "Not today", on top of another app. */
internal fun Talk.timeAnswered(e: Event.TimeAnswered) {
    val answered = memory.due.filter { it.taskId in e.taskIds }
    memory = memory.copy(due = memory.due - answered.toSet())
    for (d in answered) handled(d.taskId, LocalDate.parse(d.day))
    // The question may have stood there for a whole night. A yes is still a yes, unless it has run in the meantime.
    val open = answered.map { it.taskId }.toSet()
    // A countdown says nothing about what the user wants. If its time was taken away or changed since, nothing is left to run.
    val wanted = e.taskIds.distinct().filter { it in open || !e.counted && !isTakenCareOf(it) }
    if (e.run) memory = memory.copy(queue = memory.queue + wanted)
    next()
}

private fun Talk.isTakenCareOf(id: String): Boolean {
    val sends = task(id)?.warnBeforeRun == true
    return id in memory.queue || (memory.errand as? Errand.Run)?.wish?.taskId == id && isWorking ||
        runs.any { it.taskId == id && it.how == RunEnd.DONE && (now - it.start < LATE_MILLIS || sends && dayOf(it.start) == today) }
}

/**
 * Goes on with what had to wait: one thing after the other.
 * @param come only for these it is the right moment now. Null is for all of them.
 */
internal fun Talk.next(come: Set<String>? = null) {
    val before = memory.lastMessage
    while (isFree && memory.queue.isNotEmpty()) {
        val id = memory.queue.first()
        memory = memory.copy(queue = memory.queue.drop(1))
        want(RunWish(id, counted = true))
    }
    // Whoever said yes to it has to see why nothing happens.
    if (memory.lastMessage != before) mustBeSeen = true
    if (isFree) tellDue(come)
}

private val Talk.isFree: Boolean get() = !isWorking && !isAskingTexts && !acts

/** A run is about to begin. A question that nobody has answered for a while doesn't keep the others waiting. */
private val Talk.isAskingTexts: Boolean get() =
    memory.waiting is Waiting.RunTexts && message(memory.question)?.let { it.isOpen && abs(now - it.at) < Talk.PAUSE_MILLIS } == true

/** What is on time counts down, one after the other. For everything else there is one question. */
private fun Talk.tellDue(come: Set<String>?) {
    memory = memory.copy(due = memory.due.filter(::isOpen))
    // It's still counting, or the question has just come up.
    if (!canAct || memory.due.any { now - it.told in 0 until TELLING }) return
    val all = memory.due.filter { come == null || it.taskId in come }
    // Whoever put the phone away in the middle of a countdown may have wanted to stop it. It doesn't come a second time, and
    // whatever has waited behind it doesn't begin by itself either.
    val wasCutOff = all.any { !it.asks && it.told > 0 }
    val first = if (wasCutOff) null else all.firstOrNull { !it.asks }
    val told = if (first != null) listOf(first) else all
    if (told.isEmpty()) return
    memory = memory.copy(due = memory.due.map { if (it in told) it.copy(asks = first == null, told = now) else it })
    effect(if (first != null) Effect.CountDown(first.taskId) else Effect.AskTime(told.map { it.taskId }))
}

/**
 * Its time has come, nobody took care of it, and it isn't too late. After that the timetable calls it missed, and it is only
 * said in the chat.
 */
private fun Talk.isOpen(d: Turn): Boolean {
    val day = LocalDate.parse(d.day)
    val p = plan(d.taskId)?.takeIf { it.on && !Timetable.isHandled(it, day, world.now, world.moment) } ?: return false
    val at = at(day, p.minute)
    return !at.isAfter(world.now) && !at.plusHours(Timetable.LATE_HOURS).isBefore(world.now)
}

// ---- What is planned ------------------------------------------------------------------------------------------------

/** @param inDays 0 is today, null is everything. */
internal fun Talk.planned(inDays: Int?) {
    goToGeneral()
    val day = inDays?.let { today.plusDays(it.toLong()) }
    val from = if (day == null || day == today) world.now else day.atStartOfDay(world.now.zone).minusNanos(1)
    val all = plans.mapNotNull { p ->
        val t = task(p.taskId)
        val at = Timetable.next(p, from, world.moment)
        if (t == null || at == null || day != null && at.toLocalDate() != day) null else t to at
    }.sortedWith(compareBy({ it.second }, { place(it.first.id) })).map { it.first }
    val on = day?.let { Arg.Day("$it") }
    when {
        all.isEmpty() && on == null -> say(Text.NOTHING_PLANNED)

        all.isEmpty() && on != null -> say(Text.NOTHING_FOR, on)

        else -> {
            say(if (on == null) Words(Text.PLANNED) else Words(Text.PLANNED_FOR, on))
            manyStripes(all)
        }
    }
}

private const val HALF_DAY = 12 * 60

/** "At night at 11" is before midnight, "at night at 2" is after it. */
private const val LATE_NIGHT = 8 * 60

private const val LATE_MILLIS = Timetable.LATE_HOURS * 60 * 60 * 1000

/** A countdown takes ten seconds. */
private const val TELLING = 15_000L
