package com.zqh7y.showonce.brain

import java.time.LocalDate
import java.time.YearMonth

/**
 * Turns the pages of a calendar like a person: one arrow, and the next one only when the page shows the month this one leads to. Whatever
 * else the page does, the user is asked. It also holds a press back while the new month stands above the days of the old one.
 * @param before the page as it was before the last press of the run. Perhaps that was an arrow, too
 * @param mayTurn false when the user was asked about this day already. Then he turns the pages
 */
class PageTurner(private val patience: Patience, today: LocalDate?, before: Look?, private val mayTurn: Boolean) {
    internal enum class State { READY, WAIT, LOST }

    /** What the finder needs to know which month a page without a year shows. */
    internal var today: Today? = today?.let { Today(it) }
        private set

    internal var pages = 0
        private set

    /** The app doesn't listen to a press by the phone, so a finger does it. */
    internal var byFinger = false
        private set
    internal val canTurn: Boolean get() = mayTurn && pages < CalendarPage.MOST_PAGES && misses <= MOST_MISSES

    private var app: String? = before?.screen?.packageName
    private var was: List<CalendarPage.Sheet> = before?.let { CalendarPage.sheets(it, this.today) }.orEmpty()

    /** Where the last arrow leads to, until the page shows it. */
    private var goal: YearMonth? = null
    private var pressedAt = 0L
    private var strangeSince = -1L
    private var isOut = false
    private var refused = false
    private var misses = 0

    /** @param isLate the page had all the time it gets */
    internal fun state(look: Look, now: Long, isLate: Boolean): State {
        isOut = false
        val sheets = CalendarPage.sheets(look, today)
        val months = sheets.map { it.month }
        val old = if (app == look.screen.packageName) was else emptyList()
        val isFinished = CalendarPage.isFinished(old, sheets)
        val to = goal
        if (isFinished && (to == null || to in months)) {
            goal = null
            if (to != null) was = sheets
            return State.READY
        }
        if (to == null) return if (isLate) State.LOST else State.WAIT
        val isSame = months == was.map { it.month }
        if (refused && isSame && now - pressedAt >= patience.quietToGoBack) {
            refused = false
            byFinger = true
            goal = null
            pages--
            return State.READY
        }
        // Another month than the arrow promised, and it stays there.
        val isStrange = isFinished && !isSame && months.isNotEmpty() && null !in months
        if (!isStrange) {
            strangeSince = -1
        } else if (strangeSince < 0) {
            strangeSince = now
        }
        return if (isLate || isStrange && now - strangeSince >= patience.unsureFor) State.LOST else State.WAIT
    }

    internal fun press(leadsTo: YearMonth, look: Look, now: Long) {
        app = look.screen.packageName
        was = CalendarPage.sheets(look, today)
        today = today?.let { Today(it.date, leadsTo) }
        goal = leadsTo
        pressedAt = now
        strangeSince = -1
        isOut = true
        pages++
    }

    /**
     * The arrow wasn't pressed after all.
     * @param isRefused the app said no. Some do that and turn the page all the same, so first look what happens
     */
    internal fun missed(isRefused: Boolean) {
        if (!isOut) return
        isOut = false
        if (isRefused && !byFinger) {
            refused = true
            return
        }
        goal = null
        pages--
        misses++
    }

    private companion object {
        const val MOST_MISSES = 5
    }
}
