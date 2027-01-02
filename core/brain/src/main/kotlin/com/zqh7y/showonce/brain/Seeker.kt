package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.WindowKind
import kotlin.math.abs

/** What to do next while looking for the button of one step. */
sealed interface Move {
    /** Look again after this time. [slow] is true once it takes so long that the user should know. */
    data class Wait(val millis: Long, val slow: Boolean) : Move

    /** The button is there, usable, and stands still. [learned] says which learned mark found it. */
    data class Press(val node: Int, val learned: Int? = null) : Move

    /** The job is already done. */
    data object Skip : Move

    data class Scroll(val node: Int, val forward: Boolean) : Move

    /** The arrow of a calendar, or the tab of the step when another one was open last. It is no step of the task, and nobody learns or counts it. */
    data class Turn(val arrow: Int, val byFinger: Boolean) : Move

    data object HideKeyboard : Move

    data object Back : Move

    /** Open the app again at its start. */
    data class Reopen(val packageName: String) : Move

    /** Fetch the app again as it is. Nothing in it is lost. */
    data class Return(val packageName: String) : Move

    /** Something known popped up: press the learned button. */
    data class ClosePopup(val step: Step, val node: Int) : Move

    /** Something unknown popped up. */
    data class AskPopup(val popup: PopupInfo) : Move

    /** One of these, but which? */
    data class AskWhich(val nodes: List<Int>) : Move

    /** Not found at all: the user has to show it. */
    data object AskShow : Move

    /** This person or row isn't in the list today. */
    data object NobodyThere : Move

    /** The open chat belongs to somebody else. Nothing may be typed or sent. */
    data class WrongPerson(val name: String) : Move

    /** The field was empty during the show, but now there is something in it. */
    data class FieldInUse(val node: Int) : Move

    /** Section 9 says no. */
    data class Forbidden(val rule: Rule, val node: Int?) : Move
}

/** How long the seeker is patient, in milliseconds. */
data class Patience(
    val still: Long = 90,

    /** A button that breathes never stands still. If it stays at its place for so long, it isn't on its way anywhere. */
    val stays: Long = 450,
    val fast: Long = 100,
    val slow: Long = 250,
    val fastFor: Long = 2_000,
    val sayLoading: Long = 4_000,
    val shortest: Long = 8_000,
    val longest: Long = 45_000,
    /** Before "already done" is believed, "which one" is asked, a pop-up is touched. */
    val doneFor: Long = 300,
    val unsureFor: Long = 1_200,
    val popupFor: Long = 900,

    /** A line of text at the edge, like "You are offline", goes away by itself after ten seconds at most. */
    val messageFor: Long = 11_000,
    val wrongPersonFor: Long = 3_000,

    /** A big notification at the top goes away by itself after about five seconds. */
    val noticeFor: Long = 7_000,
    /** Before scrolling and before going back, the screen has to be quiet for this long. */
    val quietToScroll: Long = 350,
    val quietToGoBack: Long = 1_500,
    val beforeGoingBack: Long = 4_000,
    val resultsFor: Long = 5_000,

    /** A page of the app without one word on it. Slow phones show an app like that while it starts. */
    val silentFor: Long = 12_000,
    val afterScroll: Long = 900,
    val maxPages: Int = 15,
    val maxBacks: Int = 3,
)

/**
 * Looks for the button of one step until it is there, scrolls and goes back if needed, and gives up in time. Give it a new look whenever it asked for one. It never presses anything itself.
 */
class Seeker(
    private val step: Step,
    private val hash: WordHash,
    /** Steps that are only done when their thing pops up. */
    private val sometimes: List<Step> = emptyList(),
    private val finder: Finder = Finder(),
    private val patience: Patience = Patience(),
    /** Texts the app wrote itself in this run. Nobody loses anything when they go. */
    private val ownTexts: Set<String> = emptySet(),
    /** He said that his text may go. */
    private val mayReplace: Boolean = false,
    /** One of several people: a missing one is skipped, not asked about. */
    private val oneOfMany: Boolean = false,
    /** The step right before only opened the app. Then nobody loses anything when we go back early. */
    private val justOpened: Boolean = false,
    /** "Back" was pressed a moment ago, and a slow phone may still show the page before. */
    private val isLeaving: Boolean = false,
    /** So far only pages were opened in the app. Otherwise a new start would lose what was chosen, and nobody would notice. */
    private val mayReopen: Boolean = true,
    /** The step before was done in the app of this one, so that is where it goes on. */
    private val wasThere: Boolean = false,
    /** He is on his way to the button himself. Then nobody goes back or opens the app anew under his finger. */
    private val isLed: Boolean = false,
    /** Only for the days of a calendar. */
    private val turner: PageTurner? = null,
    /** What the page behind this row was called in the show, when it is somebody's. */
    private val title: String? = null,
    /** What an earlier try of the same step has seen. After a pause it goes on from there. */
    val seen: SeenNames = SeenNames(),
    /** The list has to be looked through before anything is pressed. Null when nothing goes out to anybody, or he is known already. */
    private val walk: Walk? = null,
    /** Whoever comes by on the way is written down here, also while nobody has to look through the list. */
    private val met: Walk? = walk,
    /** What stood in the fields of this app during the show, as hashes. */
    private val stood: Set<Long> = emptySet(),
    /** The page on which the step before ended. In the show he may have moved it before he pressed, and then it lay there with other words. */
    private val arrived: ScreenPrint? = null,
    /** The page on which the step before was pressed, when that press opened a new one. */
    private val left: ScreenPrint? = null,
) {
    private val limit = (step.wait.shownMillis * 3).coerceIn(patience.shortest, patience.longest)

    /** Nobody leaves a page that says that it is still loading. */
    private fun limit(look: Look): Long = if (look.isLoading) patience.longest else limit

    private var began = 0L
    private var started = -1L
    private var wasLoading = false
    private var lastSignature = 0L
    private var lastStill = 0L
    private var quietSince = 0L

    private var foundBox: Box? = null
    private var foundAt = 0L

    /** Since then it hasn't left its place, even when it never stood still there. */
    private var placeBox: Box? = null
    private var placeAt = 0L

    /** The same for the button that closes a known pop-up. */
    private var closeBox: Box? = null
    private var closeAt = 0L
    private var doneSince = -1L
    private var unsureSince = -1L

    private var popupSince = -1L
    private var wrongSince = -1L
    private var otherSince = -1L

    private var scrolling: Scrolling? = null
    private var scrolledThrough = false

    /** That was a list with somebody in it. Another page, or one that is still empty, says nothing about who is in the list. */
    private var searchedRows = false

    /** So many rows it had then. */
    private var rowsSearched = 0

    /** So many rows were there when the search began, and it began once more because of new ones. */
    private var rowsAtFirst = -1
    private var searchedAgain = false
    private var keyboardHidden = 0
    private var nudged = 0
    private var backs = 0

    /** The page on which "back" was pressed last. */
    private var leftBehind: Long? = null

    /** One of them closed a page. */
    private var listens = false
    private var returned = false
    private var reopened = false

    /** The page that was there when the app was opened anew. */
    private var reopenedOn: ScreenPrint? = null
    private var tabPressed = false
    private var folderPressed = false
    private var sawOtherNumber = false

    private var onStrip = false
    private var stripDone = false

    private class Scrolling(var forward: Boolean, val rows: Boolean) {
        val pages = HashSet<Long>()
        var count = 0
        var before = 0L
        var at = 0L
        var turned = false

        /** On the way back up this part of the list was seen before. */
        val isKnown: Boolean get() = turned && below >= 0

        /** So many pages below the place where it started. */
        var below = 0
    }

    /** So many rows or cards with the right name came into view. Only the last one can still be the one in view. */
    class SeenNames {
        var met = 0
        var inView = false

        /** The app showed a page of its own, and no window that lies there since yesterday. */
        var hasPage = false
    }

    private var toppedUp = false

    /** The lines of the page that went out of view while it was moved here. */
    private val passed = HashSet<Long>()

    fun next(look: Look, now: Long): Move = move(look, now).also { m ->
        when (m) {
            is Move.Scroll -> passed += look.print(hash).texts
            is Move.Wait, is Move.HideKeyboard, is Move.Press -> Unit
            else -> passed.clear()
        }
    }

    /** "Light" was seen below "Hall" and not below "Kitchen". When that line has scrolled out of view, it is still the one in the hall. */
    private fun belowWhat(look: Look, answer: Answer): Answer {
        if (answer !is Answer.Found && answer != Answer.AlreadyDone) {
            isBelowOther = isBelowOther || finder.isBelowOther(look, step, hash)
            return answer
        }
        return if (isBelowOther) finder.belowNothing(look, step, hash)?.let { Answer.Unsure(listOf(it)) } ?: answer else answer
    }

    private var isBelowOther = false

    private fun move(look: Look, now: Long): Move {
        if (started < 0) {
            began = now
            started = now
            quietSince = now
        }
        val changed = look.signature != lastSignature
        if (changed) {
            lastSignature = look.signature
        }
        if (look.still != lastStill) {
            lastStill = look.still
            quietSince = now
        }

        // What comes after the loading gets its own time.
        if (wasLoading && !look.isLoading && now - began < patience.longest) started = now
        wasLoading = look.isLoading

        val said = finder.find(look, step, hash, turner?.today, title, passed).let { belowWhat(look, it) }
        val answer = if (said is Answer.OtherMonth && turner?.canTurn != true) Answer.Unsure(emptyList()) else said
        if (answer !is Answer.Found) {
            foundBox = null
            placeBox = null
        }
        if (answer != Answer.AlreadyDone) doneSince = -1
        if (answer !is Answer.Unsure && !(answer is Answer.Found && isSecond(look))) unsureSince = -1
        if (answer !is Answer.InTheWay) {
            popupSince = -1
            if (answer is Answer.Found || !look.isLoading && look.saysMuch) seen.hasPage = true
        }
        if (answer !is Answer.OtherMonth) otherSince = -1
        if (answer !is Answer.InTheWay && answer !is Answer.Forbidden) {
            when (turner?.state(look, now, isLate = now - started >= limit(look))) {
                PageTurner.State.WAIT -> return knownPopup(look, now) ?: systemDialog(look) ?: wait(now)
                PageTurner.State.LOST -> return Move.AskShow
                PageTurner.State.READY, null -> Unit
            }
        }

        if (answer !is Answer.Forbidden && answer !is Answer.InTheWay) walkOn(look, answer, now)?.let { return it }
        return when (answer) {
            is Answer.Forbidden -> Move.Forbidden(answer.rule, answer.node)

            is Answer.Found -> if (answer.learned == null &&
                isSecond(look)
            ) {
                unsure(look, Answer.Unsure(listOf(Candidate(answer.node, answer.score, answer.why))), now)
            } else {
                found(look, answer, now)
            }

            is Answer.AlreadyDone -> {
                if (doneSince < 0) doneSince = now
                if (now - doneSince >= patience.doneFor) Move.Skip else wait(now)
            }

            is Answer.InTheWay -> popup(look, answer.popup, now)

            is Answer.OtherMonth -> turn(look, answer, now)

            // After a turn the new page gets its time. Its arrow may be grey until the days are loaded.
            is Answer.Unsure -> if (answer.candidates.isEmpty() && hasTurned) askWhenLate(look, now) else unsure(look, answer, now)

            is Answer.NotHereYet -> knownPopup(look, now) ?: recover(look, answer.reason, now)
        }
    }

    /** Right before the press, on a fresh look: is it still this one? */
    fun isStill(look: Look, node: Int): Boolean = (finder.find(look, step, hash, turner?.today, title, passed) as? Answer.Found)?.node == node

    private fun found(look: Look, a: Answer.Found, now: Long): Move {
        val person = step.person
        // Nobody was chosen yet, so what stood above the first page was no person. While there is no network, something else stands there.
        val isFirst = justOpened && !Persons.isChat(look) && Network.isShown(look)
        if (person != null && !isFirst && !Persons.isFor(look, person)) {
            if (wrongSince < 0) wrongSince = now
            return if (now - wrongSince >= patience.wrongPersonFor) Move.WrongPerson(person) else wait(now)
        }
        wrongSince = -1
        // The page behind this tab is open already. Who pressed an open tab in the show wanted something else, like the top of the page.
        if (step.kind == StepKind.PRESS && isTabOpen(look) && step.mark?.after?.selected == true && !step.once &&
            step.expected.screen.let { it == null || sameAs(it, look) >= SURELY_THERE }
        ) {
            return Move.Skip
        }
        toTop(look, a.node, now)?.let { return it }
        val n = look.screen.nodes[a.node]
        if (placeBox?.let(n.box::isAt) != true) {
            placeBox = n.box
            placeAt = now
        }
        val isStill = n.box == foundBox
        if (!isStill) {
            foundBox = n.box
            foundAt = now
        }
        val stays = now - placeAt >= patience.stays
        if (!isStill && !stays) {
            // On a long page the way to it takes its time.
            val since = maxOf(started, scrolling?.at ?: started)
            return if (now - since > limit) Move.AskShow else Move.Wait(patience.fast, isSlow(now))
        }
        if (!stays && now - foundAt < patience.still) return Move.Wait(patience.still - (now - foundAt), isSlow(now))
        return if (isInUse(look, a.node, step, mayReplace, ownTexts)) Move.FieldInUse(a.node) else Move.Press(a.node, a.learned)
    }

    private var walkedAt = -1L
    private var walkedFrom = 0L
    private var wayBack = 0
    private var far: Walk? = null

    /**
     * The right name is in view. Is there another one further down? A few pages are enough: whoever wrote today or yesterday stands near the
     * top. Null when there is nothing to look for, or no more.
     */
    private fun walkOn(look: Look, answer: Answer, now: Long): Move? {
        // On the way to him others come by, and one of them may be called like the next one.
        if (walkedAt < 0 && answer !is Answer.Found && met?.isOver == false && now - quietSince >= patience.still) {
            scrollable(look)?.takeIf { look.screen.nodes[it].role.holdsRows }?.let { met.pass(look, it) }
        }
        climb?.let { t -> return climbUp(look, t, now) }
        val shared = walk ?: return null
        val name = step.mark?.row?.name?.takeUnless { step.values.byPosition } ?: return null
        // Both of them are in view. That is a question with two buttons.
        if (answer is Answer.Unsure && answer.candidates.size > 1) {
            if (walkedAt >= 0) scrollable(look)?.let { (far ?: shared).see(look, it) }
            return null
        }
        val mayRepeat = step.mark?.row.let { it?.exact == true && !it.isTwin }
        // The others were near the top, and he stands further down than anybody looked. Then it is looked through from here once more.
        if (far == null && shared.isOver && !shared.isAtEnd && answer is Answer.Found && !shared.has(name)) {
            far = Walk()
            walkedAt = -1
            wayBack = 0
        }
        // Seen further up, and here he stands among people whom nobody has seen yet.
        if (far == null && shared.isOver && !shared.isAtEnd && answer is Answer.Found && shared.has(name) && !mayRepeat &&
            look.rowOf(answer.node)?.let { (l, row) -> shared.isStrangePlace(look, l, row) } == true
        ) {
            return onceMore(look, shared, now)
        }
        val w = far ?: shared
        if (w.isOver) {
            if (answer !is Answer.Found && wayBack > 0 && walkedAt >= 0 && w.has(name)) return backUp(look, now)
            wayBack = 0
            return if (answer is Answer.Found && w.isTwice(name, mayRepeat)) onceMore(look, w, now) else null
        }
        if (walkedAt < 0 && answer !is Answer.Found) return null
        val list = (answer as? Answer.Found)?.let { look.rowOf(it.node)?.first?.takeIf { l -> look.screen.nodes[l].scrollable } }
            ?: scrollable(look)
        if (list == null || walkedAt < 0 && !w.goesOnIn(look, list)) {
            if (walkedAt < 0) return null
            w.isOver = true
            w.isAtEnd = true
            return wait(now)
        }
        val isStill = now - quietSince >= patience.quietToScroll || now - maxOf(started, walkedAt) >= patience.afterScroll * 4
        if (!isStill || look.isLoading && now - quietSince < patience.beforeGoingBack) return wait(now)
        val page = look.signatureOf(list)
        if (walkedAt >= 0 && page == walkedFrom && now - walkedAt < patience.afterScroll) return wait(now)
        w.see(look, list)
        if (w.isTwice(name, mayRepeat)) return onceMore(look, w, now)
        val isEnd = walkedAt >= 0 && (page == walkedFrom || w.isAll(look, list) || !w.goesOnIn(look, list))
        if (isEnd || w.pages >= if (w.isThorough) patience.maxPages else Walk.MOST_PAGES) {
            w.isOver = true
            w.isAtEnd = isEnd
            started = now
            return wait(now)
        }
        w.pages++
        wayBack++
        walkedAt = now
        walkedFrom = page
        return Move.Scroll(list, forward = true)
    }

    private var climb: Scrolling? = null

    /** Two with this name, and one of them only came by before the rows moved. Whether they are two, one look from top to bottom tells. */
    private fun onceMore(look: Look, w: Walk, now: Long): Move {
        if (!w.isInPassing) return Move.AskShow
        w.forget()
        far = null
        wayBack = 0
        return climbUp(look, Scrolling(forward = false, rows = true).also { climb = it }, now)
    }

    private fun climbUp(look: Look, t: Scrolling, now: Long): Move {
        val list = scrollable(look) ?: return Move.AskShow
        val page = look.signatureOf(list)
        started = now
        if (t.count > 0) {
            if (now - t.at < patience.afterScroll && page == t.before || page != t.before && now - quietSince < patience.quietToScroll) return wait(now)
            if (page == t.before || t.count >= patience.maxPages) {
                climb = null
                walkedAt = now
                walkedFrom = 0
                return wait(now)
            }
        }
        t.count++
        t.at = now
        t.before = page
        return Move.Scroll(list, forward = false)
    }

    /** She stands on one of the pages above. */
    private fun backUp(look: Look, now: Long): Move? {
        val list = scrollable(look) ?: return null
        val page = look.signatureOf(list)
        if (now - quietSince < patience.quietToScroll && now - walkedAt < patience.afterScroll * 4) return wait(now)
        if (page == walkedFrom && now - walkedAt < patience.afterScroll) return wait(now)
        wayBack--
        started = now
        walkedAt = now
        walkedFrom = page
        return Move.Scroll(list, forward = false)
    }

    private var topped: Scrolling? = null

    /**
     * "The first one in the list" is only the first one in view when the list stands at its start. Many apps come back where they were
     * left, and most don't say which row this is.
     */
    private fun toTop(look: Look, node: Int, now: Long): Move? {
        if (toppedUp || !step.values.byPosition) return null
        val (list, row) = look.rowOf(node) ?: return null
        val s = look.screen
        if (s.nodes[row].row != null || !s.nodes[list].scrollable) return null
        val t = topped ?: Scrolling(forward = false, rows = true).also { topped = it }
        val page = look.signatureOf(list)
        if (t.count > 0) {
            if (now - t.at < patience.afterScroll && page == t.before || page != t.before && now - quietSince < patience.quietToScroll) return wait(now)
            if (page == t.before || t.count >= patience.maxPages) {
                toppedUp = true
                topped = null
                return null
            }
        }
        t.count++
        t.at = now
        t.before = page
        return Move.Scroll(list, forward = false)
    }

    private fun unsure(look: Look, a: Answer.Unsure, now: Long): Move {
        if (unsureSince < 0) unsureSince = now
        val waited = now - unsureSince
        val settled = waited >= patience.unsureFor && (now - quietSince >= patience.quietToScroll || waited >= patience.unsureFor * 3)
        if (!settled || look.isLoading && now - started < limit(look)) return wait(now)
        a.candidates.firstOrNull()?.let { intoView(look, it.node) }?.let { return it }
        // The app was left open on another page, and something there is nearly like it. From its start the right one may come, so it begins there, once.
        val isElsewhere = justOpened && mayReopen && !isLed && !reopened && !hasTurned && step.doer == Doer.APP && isNotTheVeryPage(look)
        if (isElsewhere && !look.isLoading && !hasDraft(look)) step.mark?.packageName?.takeIf { it == look.screen.packageName }?.let { return reopen(it, now) }
        return if (a.candidates.isEmpty()) Move.AskShow else Move.AskWhich(a.candidates.map { it.node })
    }

    /** The edge of its list cuts it off, so its words can't be read. Before anybody is asked, it is brought into view. */
    private fun intoView(look: Look, n: Int): Move? {
        val s = look.screen
        val box = s.nodes[n].box
        // A bar of the page that floats over the end of the list hides it just as well.
        val bar = (look.coveredBy(n) as? Look.Cover.Thing)?.let { s.nodes[it.node].box.centerY }
        fun isUnderBar(list: Int, isLow: Boolean): Boolean = bar != null && (bar > s.nodes[list].box.centerY) == isLow
        fun isBelow(list: Int): Boolean = box.bottom >= s.nodes[list].box.bottom - EDGE || isUnderBar(list, isLow = true)
        fun isAbove(list: Int): Boolean = box.top <= s.nodes[list].box.top + EDGE || isUnderBar(list, isLow = false)
        // A shelf of books in a list of shelves is cut off as well, and it only goes sideways. So the outer one of those comes first.
        val list = s.upwards(n).filter { it != n && s.nodes[it].scrollable && s.nodes[it].role != Role.PAGER }.lastOrNull { isBelow(it) != isAbove(it) }
        if (list == null || nudged >= MOST_NUDGES) return null
        val below = isBelow(list)
        nudged++
        unsureSince = -1
        return Move.Scroll(list, forward = below)
    }

    private val hasTurned: Boolean get() = turner != null && turner.pages > 0

    private fun askWhenLate(look: Look, now: Long): Move = if (now - started >= limit(look)) Move.AskShow else wait(now)

    private fun turn(look: Look, a: Answer.OtherMonth, now: Long): Move {
        if (otherSince < 0) otherSince = now
        val waited = now - otherSince
        // A calendar may open with the month of the last time and go to today by itself.
        val settled = now - quietSince >= patience.quietToScroll && (hasTurned || waited >= patience.unsureFor) || waited >= patience.unsureFor * 3
        if (!settled || look.isLoading && now - started < limit(look)) return wait(now)
        otherSince = -1
        again(now)
        turner?.press(a.leadsTo, look, now)
        return Move.Turn(a.arrow, turner?.byFinger == true)
    }

    /** The arrow moved away in the last moment, or the app said no. */
    fun missed(isRefused: Boolean) {
        turner?.missed(isRefused)
    }

    private fun popup(look: Look, p: PopupInfo, now: Long): Move {
        knownPopup(look, now)?.let { return it }
        if (p.ofSystem || p.packageName in Guard.systemDialogs) return Move.Forbidden(Rule.SYSTEM_DIALOG, null)
        if (popupSince < 0) popupSince = now
        // "Loading…" windows go away by themselves.
        val loading = p.window != null && look.screen.nodes.any { it.window == p.window && it.role == Role.PROGRESS && it.visible }
        val patient = if (isMessage(look, p) || isKnownBelowMessage(look)) patience.messageFor else patience.popupFor
        if (now - popupSince < patient || loading && now - started < patience.longest) return wait(now)
        // Perhaps it is open since yesterday. Nothing was done here yet, so the app begins at its start, once. What comes again is asked about.
        val app = step.mark?.packageName?.takeIf { it == look.screen.packageName && it == p.packageName }
        val isOld = justOpened && !seen.hasPage && scrolling == null && !scrolledThrough && mayReopen && !isLed && !reopened
        if (isOld && app != null && step.doer == Doer.APP && !look.isLoading && !hasDraft(look)) return reopen(app, now)
        return Move.AskPopup(p)
    }

    /** The learned button is there, and a message lies on it. */
    private fun isKnownBelowMessage(look: Look): Boolean =
        sometimes.any { s -> (finder.find(look, s, hash) as? Answer.InTheWay)?.let { isMessage(look, it.popup) } == true }

    /** Only a low bar inside the page itself. */
    private fun isMessage(look: Look, p: PopupInfo): Boolean {
        val box = p.node?.takeIf { p.window == null }?.let { look.screen.nodes[it].box } ?: return false
        return box.height * 100 < look.screen.height * 14
    }

    /** A button that was learned for a thing that pops up sometimes. It has to stand still like every other button. */
    private fun knownPopup(look: Look, now: Long): Move? {
        for (s in sometimes) {
            val a = (finder.find(look, s, hash) as? Answer.Found)?.takeIf { isOfPopup(look, it.node, s) } ?: continue
            val box = look.screen.nodes[a.node].box
            if (closeBox != box) {
                closeBox = box
                closeAt = now
            }
            if (now - closeAt >= patience.still) return Move.ClosePopup(s, a.node)
            return if (now - started >
                limit
            ) {
                Move.AskPopup(PopupInfo(look.screen.packageName, null, ScreenPrint(), null, a.node))
            } else {
                Move.Wait(patience.fast, isSlow(now))
            }
        }
        closeBox = null
        return null
    }

    /** "Later" below "Do you like this app?" was learned, and the app has a tab with just that name. That one closes nothing. */
    private fun isOfPopup(look: Look, node: Int, s: Step): Boolean {
        val m = s.mark ?: return false
        if (m.role != Role.TAB && look.screen.nodes[node].role == Role.TAB) return false
        return abs(look.place(node).centerY - m.place.centerY) < NEAR_ENOUGH
    }

    // ---- Not here (yet) ---------------------------------------------------------------------------------------------

    private fun recover(look: Look, reason: NotHere, now: Long): Move {
        val move = search(look, reason, now)
        // The app was left open somewhere else, and nothing was done in it yet. Before anybody is asked, it begins at its start, once.
        // On the very page from the show a new start brings nothing: the button is gone or has another name.
        val isElsewhere = reason != NotHere.OTHER_APP && reason != NotHere.DISABLED && (backs > 0 || isNotTheVeryPage(look) || isOtherList(reason))
        if (move == Move.AskShow && justOpened && mayReopen && !isLed && !reopened && isElsewhere && !hasDraft(look)) {
            step.mark?.packageName?.let { return reopen(it, now, look) }
        }
        // A browser comes back with the very page it was left on, like the chat of somebody else. From there "Back" leads to the list.
        if (move == Move.AskShow && justOpened && isElsewhere && !isLed && isStillThere(look) && backs < patience.maxBacks && !hasDraft(look)) {
            return back(look, now)
        }
        if (move != Move.AskShow && move != Move.NobodyThere || !look.screen.webIsIncomplete()) return move
        // A web page came without some of its words, and they never come. While nothing was done in the app, it can simply be opened anew, once.
        val app = step.mark?.packageName
        if (justOpened && !reopened && app != null && reason != NotHere.OTHER_APP && !isWritten(look)) return reopen(app, now)
        // The one who is missing may be the one whose name didn't come.
        return Move.AskShow
    }

    /** He may be there with another number in his name. When he is out of view by now, the user shows him. */
    private fun otherNumber(look: Look): Move? {
        val here = finder.withOtherNumber(look, step)
        return if (here.isNotEmpty()) Move.AskWhich(here) else Move.AskShow.takeIf { sawOtherNumber }
    }

    private fun search(look: Look, reason: NotHere, now: Long): Move {
        if (reason == NotHere.ROW_NOT_SEEN && !sawOtherNumber) sawOtherNumber = finder.withOtherNumber(look, step).isNotEmpty()
        val passed = now - started
        val quiet = now - quietSince
        systemDialog(look)?.let { return it }
        // A clock or a score that counts never stands still.
        val isCalm = quiet >= patience.quietToScroll || passed >= patience.beforeGoingBack

        if (look.screen.keyboard != null && (reason == NotHere.UNDER_KEYBOARD || reason == NotHere.ROW_NOT_SEEN) && keyboardHidden < 2 &&
            isCalm
        ) {
            keyboardHidden++
            return Move.HideKeyboard
        }
        val limit = limit(look)
        // The open tab often can't be pressed, and it doesn't have to be.
        if (reason == NotHere.DISABLED) {
            val isOpen = passed >= patience.quietToGoBack && quiet >= patience.quietToScroll && isTabOpen(look) && alreadyThere(look)
            return if (isOpen) Move.Skip else askWhenLate(look, now)
        }

        if (reason != NotHere.OTHER_APP && !(scrolling == null && isBehindOurList(look))) {
            val known = sameAs(step.mark?.screen, look)
            val rows = reason == NotHere.ROW_NOT_SEEN
            val ours = if (rows) ourRows(look) else emptyList()
            // After an update the list may have another id. Then a long one is searched all the same.
            val isSearched = scrolledThrough || scrollable(look) == null || !hasAnybody(look)
            if (rows && ours.isEmpty() && scrolling == null && (isSearched || quiet < patience.beforeGoingBack)) return askWhenEmpty(look, now)
            if (rows && !folderPressed && passed >= patience.quietToGoBack / 2 && isCalm) {
                ourFolder(look)?.let {
                    folderPressed = true
                    again(now)
                    return Move.Turn(it, byFinger = false)
                }
            }
            if (rows && (scrolledThrough && !searchedRows || scrolling?.rows == false)) {
                scrolledThrough = false
                scrolling = null
            }
            if (!rows && passed >= patience.quietToGoBack && quiet >= patience.quietToScroll && alreadyThere(look)) return Move.Skip
            if (!rows && !tabPressed && passed >= patience.quietToGoBack && isCalm) {
                ourTab(look)?.let {
                    tabPressed = true
                    again(now)
                    return Move.Turn(it, byFinger = false)
                }
            }
            // More on top can push away most of what was there in the show. Looking further down costs less than going back.
            val isAlike = known >= ALIKE && (scrolling != null || passed >= patience.beforeGoingBack / 2)
            val isArrived = backs == 0 && !reopened && (scrolling != null || sameAs(arrived, look) >= KNOWN_SCREEN || isFarther(look))
            // The right page, but not in view: scroll through it once.
            // Some circles never stop, for example at the end of a long list.
            val mayScroll =
                !scrolledThrough && (!look.isLoading || quiet >= patience.beforeGoingBack) &&
                    (rows || known >= KNOWN_SCREEN || isAlike || isArrived || isOneList)
            val ripe = scrolling != null || (if (rows) quiet >= patience.quietToScroll else isCalm && passed >= patience.quietToGoBack)
            if (mayScroll && ripe) {
                if (rows && rowsAtFirst < 0) rowsAtFirst = ours.size
                scroll(look, now, rows)?.let { return it }
                // All of it is in sight.
                if (rows) scrolledThrough = true
                searchedRows = rows
            }
            if (rows && scrolledThrough) otherNumber(look)?.let { return it }
            // What was found for a word comes later than its page. Before anybody is asked, it gets its time.
            if (rows && scrolledThrough) {
                return if (oneOfMany) {
                    leaveOut(look, ours, now)
                } else if (now - began < patience.resultsFor) {
                    wait(now)
                } else {
                    Move.AskShow
                }
            }
            // This is the right page, so going back would only lead away from it.
            if (known >= KNOWN_SCREEN || hasTurned) return if (isLeftOpen(look, now)) Move.AskShow else askWhenLate(look, now)
        }

        // Another page: wait first, then try to get back to a page we know.
        val app = step.mark?.packageName ?: step.values.appPackage
        // Going back led out of the app, so there is nothing to wait for out here.
        // But somebody may have been writing there. Then the user is asked, like everywhere else.
        if (reason == NotHere.OTHER_APP && backs > 0 && !reopened && app != null && quiet >= patience.quietToScroll && !isWritten(look)) {
            if (mayReopen) return reopen(app, now)
            // Something was done in there already. So it isn't started anew, only fetched as it is.
            if (wasThere && !returned) return fetch(app, now)
        }
        // The front page is there, but it says not one word: a web view that lost its words while the app was away. They only come
        // back with a new one, and "Back" would lead out of the app. So it is opened anew, once, and then gets all the time again.
        if (justOpened && !reopened && app != null && reason != NotHere.OTHER_APP && look.isSilent && quiet >= patience.silentFor) return reopen(app, now)
        // A game that only paints says no word either. "Back" was tried and it stayed as it is, so it isn't tried again and again.
        if (backs > 0 && !reopened && app != null && look.isSilent && quiet >= patience.silentFor) return if (mayReopen) reopen(app, now) else Move.AskShow
        // Nothing moved since the last "back". A slow page may still be on its way, and the next one would take the second "back". When not even
        // the first one did anything, this page doesn't listen, and waiting longer each time only keeps him from being asked.
        if (leftBehind != null && look.signature != leftBehind) listens = true
        val early = when {
            !justOpened || isLeaving -> patience.beforeGoingBack
            backs == 0 || look.signature != leftBehind || !isWhole(look) -> patience.beforeGoingBack / 2
            listens -> patience.beforeGoingBack
            else -> if (backs == 1) patience.beforeGoingBack * 3 / 4 else patience.beforeGoingBack / 2
        }
        // An app was left open on another page, and a circle turns there for good, for example at a message that can't go out.
        val turnsForGood = justOpened && quiet >= patience.shortest && look.saysMuch
        // How long it took in the show may only say how long somebody read the page. One that is whole and quiet stays as it is.
        val isSettled = !look.isLoading && (look.saysMuch && quiet >= patience.shortest || isCovered && quiet >= patience.beforeGoingBack)
        val wait = when {
            look.isLoading && !turnsForGood -> limit
            isSettled -> early
            else -> maxOf(early, step.wait.shownMillis * 3 / 2).coerceAtMost(limit)
        }
        if (passed < wait || quiet < patience.quietToGoBack && passed < limit) return wait(now)
        if (isLed) return Move.AskShow
        // Once the app was started anew, nothing lies on top of its first page any more. "Back" would only lead out of it.
        if (app != null && !reopened && !hasDraft(look)) {
            if (reason == NotHere.OTHER_APP && !mayReopen && wasThere && !returned) return fetch(app, now)
            if (reason == NotHere.OTHER_APP || backs >= patience.maxBacks) return if (mayReopen) reopen(app, now) else Move.AskShow
            return back(look, now)
        }
        return Move.AskShow
    }

    /**
     * The press before led to this page, and it has a word of the show. He may have been far down on it before anybody could look: then
     * nearly all words are others. Looking further down costs nothing, and going back would lead away from it.
     */
    private fun isFarther(look: Look): Boolean =
        left != null && arrived != null && sameAs(left, look) < ALIKE && arrived.texts.any { it !in left.texts && it in look.print(hash).texts }

    /**
     * In the show he pressed through the side menu that the step before had opened: both presses were made on one page, and now something else
     * is there. "Back" closes the menu, and there is no reason to wait as long as he read it.
     */
    private val isCovered: Boolean get() = Reach.isSame(left ?: arrived, step.mark?.screen)

    /**
     * In the show the page was one long list from top to bottom. What stands in a list is no part of what a page is known by, so nothing
     * tells it from others. He may have been far down on it, so whatever is here is looked through before anything leads away.
     */
    private val isOneList: Boolean get() = backs == 0 && step.mark?.screen?.isEmpty == true

    /** What stands in a list is no part of what a page is known by, so the lists behind two tabs can look like one page. */
    private fun isOtherList(reason: NotHere): Boolean = reason == NotHere.ROW_NOT_SEEN && step.person == null && !oneOfMany

    /** Some word of the show is missing here, and not only the one on the button. Or the page had so few that another one could say the same. */
    private fun isNotTheVeryPage(look: Look): Boolean {
        val m = step.mark ?: return true
        val others = m.screen.copy(texts = m.screen.texts - setOfNotNull(hash.line(m.text), hash.line(m.description), hash.line(m.title)))
        return others.ids.size + others.texts.size < HARDLY_ANY || sameAs(others, look) < THE_VERY_PAGE
    }

    /**
     * The pages of one app have their bars in common, so another one of them looks nearly like ours. The app was left open there, it is
     * finished with loading, and more waiting won't bring the button. A new start will.
     */
    private fun isLeftOpen(look: Look, now: Long): Boolean = justOpened && mayReopen && !isLed && !reopened && !hasTurned &&
        isNotTheVeryPage(look) && !look.isLoading && now - quietSince >= patience.beforeGoingBack && now - started >= patience.shortest && !hasDraft(look)

    /** Many apps open where they were left, for example in the last chat. The list is one page back, and waiting here won't bring it. */
    private fun isBehindOurList(look: Look): Boolean =
        step.kind == StepKind.PICK_IN_LIST && !look.isLoading && !isOpen(look) &&
            // The page behind the row may be a list as well, built of the same rows: "Top stories" and the news in it.
            (ourRows(look).isEmpty() || justOpened && !step.values.byPosition && ourRows(look).none { Compare.rows(it.name, step.mark?.row?.name) }) &&
            sameAs(step.expected.screen, look).let { it >= KNOWN_SCREEN && sameAs(step.mark?.screen, look) < it - 0.3 }

    /** The chat that is open belongs to the very person this step is about. */
    private fun isOpen(look: Look): Boolean = step.mark?.row?.name?.let { Persons.isOpen(look, it, surely = true) } == true

    /** Nobody is in the list so far. It is still coming, so every change gives it new time. Nobody is left out because of it. */
    private fun askWhenEmpty(look: Look, now: Long): Move =
        if (now - quietSince >= limit(look) || now - began >= patience.longest) Move.AskShow else wait(now)

    /**
     * The list was searched, and he isn't in it. The rest of it may still come, so it has to stand still first. When it doesn't look like a
     * whole list, he is asked about.
     */
    private fun leaveOut(look: Look, rows: List<Row>, now: Long): Move {
        if (now - quietSince < patience.shortest && now - began < patience.longest) {
            // New rows came: once more from the start.
            if (!searchedAgain && rowsAtFirst in 0 until rows.size) {
                searchedAgain = true
                scrolledThrough = false
            }
            if (rowsSearched != 0 && rows.size > rowsSearched) scrolledThrough = false
            rowsSearched = rows.size
            return wait(now)
        }
        val inShow = step.mark?.row?.count ?: 0
        val isPart = look.screen.cut || look.isLoading || rows.size < 2 || rows.size * 2 < inShow || now - quietSince < patience.shortest
        return if (isPart) Move.AskShow else Move.NobodyThere
    }

    /** The rows of the list from the show. Stories and filters are lists as well, and say nothing about it. */
    private fun ourRows(look: Look): List<Row> {
        val id = listId(look)
        return lists(look).filter { id == null || look.screen.nodes[it].viewId == id }.flatMap { l ->
            // Without an id the little pictures of the stories would count as chats.
            rowsOf(look, l).filter { id != null || isLikeShown(look, it.node) }
        }
    }

    private fun isLikeShown(look: Look, row: Int): Boolean {
        val mark = step.mark?.takeIf { it.row?.whole == true } ?: return true
        return RowShape.fits(look, mark.place, row) || look.screen.below(row).any { look.screen.nodes[it].clickable && RowShape.fits(look, mark.place, it) }
    }

    private fun listId(look: Look): String? = step.mark?.takeIf { it.row?.listId != null }?.let { Ids.asOn(it, look, hash) }?.row?.listId

    private fun hasAnybody(look: Look): Boolean = lists(look).any { l -> rowsOf(look, l).any { listId(look) != null || isLikeShown(look, it.node) } }

    private fun lists(look: Look): List<Int> = look.screen.nodes.indices.filter { look.screen.nodes[it].role.holdsRows && look.visible(it) }

    private fun rowsOf(look: Look, list: Int): List<Row> = look.rows(list).filter { !look.isEmptyRow(it.node) }

    private fun systemDialog(look: Look): Move? =
        if (look.isSystemAsking) Move.Forbidden(Rule.SYSTEM_DIALOG, null) else null

    private fun isStillThere(look: Look): Boolean =
        reopenedOn != null && sameAs(reopenedOn, look) >= SURELY_THERE && Persons.isChat(look) && look.screen.nodes.any { it.role == Role.WEB && it.visible }

    /** With only a title and some signs at the top a page is still coming, and not on its way out. Unless one of the signs leads back. */
    private fun isWhole(look: Look): Boolean = look.screen.nodes.indices.any { i ->
        val n = look.screen.nodes[i]
        look.visible(i) &&
            (n.editable || n.clickable && look.face(i).let { (it.text ?: it.title) != null || Meaning.BACK in it.descriptionLabel.reading.meanings })
    }

    private fun back(look: Look, now: Long): Move {
        backs++
        leftBehind = look.signature
        again(now)
        return Move.Back
    }

    /** "Back" has led out of the app, so it isn't tried any more after that. */
    private fun fetch(app: String, now: Long): Move {
        returned = true
        backs = patience.maxBacks
        again(now)
        return Move.Return(app)
    }

    private fun reopen(app: String, now: Long, look: Look? = null): Move {
        reopened = true
        reopenedOn = look?.print(hash)
        again(now)
        return Move.Reopen(app)
    }

    /** After going back or opening the app again, the page gets its time and may be scrolled once more. */
    private fun again(now: Long) {
        started = now
        quietSince = now
        // However long it took on the page before, this one has to get the time to show its list.
        began = maxOf(began, now - patience.longest + patience.shortest * 2)
        scrolledThrough = false
        scrolling = null
        toppedUp = false
        seen.met = 0
        seen.inView = false
    }

    /** This press only leads to another page, and that page is already open. */
    private fun alreadyThere(look: Look): Boolean {
        val e = step.expected
        if (step.once || step.doer != Doer.APP) return false
        // The pages behind two tabs can look so alike that the show didn't count it as a new one.
        if (!e.newScreen) return step.kind in listOf(StepKind.PRESS, StepKind.HOLD) && (isTabOpen(look) || isChosen(look))
        val there = sameAs(e.screen, look)
        return when (step.kind) {
            // The camera in Anna's row opens the camera for Anna. It may still be open for somebody else.
            // What does something is done anew: the page that says "You are checked in" may be the one of yesterday.
            StepKind.PRESS -> isLookedThrough && (step.mark?.row?.name == null || isOpen(look)) && there >= SURELY_THERE && step.onlyOpens(hash) &&
                saysWhereItLeads(e.screen, look) && (isTabOpen(look) || sameAs(step.mark?.screen, look) < there - 0.3)

            // Somebody's chat is open. Only the right one counts.
            StepKind.PICK_IN_LIST -> {
                val name = step.mark?.row?.name
                isLookedThrough && !step.values.byPosition && name != null && there >= KNOWN_SCREEN && Persons.isOpen(look, name, surely = true)
            }

            else -> false
        }
    }

    /**
     * The app was opened anew and comes back to the page it was left on: the very page that the first step leads to. Its button isn't there, but
     * where it leads the run is already. Only asked when nothing else is left to try.
     */
    fun isOnePageFurther(look: Look): Boolean {
        val name = step.mark?.name?.let(Clean::text) ?: return false
        if (!reopened || step.once || step.doer != Doer.APP || step.kind != StepKind.PRESS || !step.expected.newScreen) return false
        if (step.person != null || step.mark?.row?.name != null || Compare.begins(name) || Persons.isChat(look) || look.isLoading) return false
        // "Leo" on "Who is watching?" leads to a page that looks the same for everybody. Only a page that says whose it is counts.
        if (look.screen.nodes.indices.none { i -> look.visible(i) && Clean.text(look.face(i).name) == name }) return false
        val there = sameAs(step.expected.screen, look)
        return there >= SURELY_THERE && sameAs(step.mark?.screen, look) < there - 0.3
    }

    /** Otherwise it may be the chat of somebody else with this name. That is what the list is looked through for. */
    private val isLookedThrough: Boolean get() = walk?.isOver != false

    /** Pages behind tabs share their bar, so they look more alike than others. But the open tab says which one it is. */
    private fun isTabOpen(look: Look): Boolean =
        step.mark?.let { m ->
            val name = hash.line(m.name)
            name != null && (
                m.role == Role.TAB && name == look.openTab(hash) ||
                    (step.expected.newScreen || m.after?.selected == true) && name == look.openInBar?.let { hash.line(look.face(it).name) }
                )
        } == true

    /** One of a few round buttons. Many apps call the chosen one no button any more, and it can't be pressed: there is nothing left to do. */
    private fun isChosen(look: Look): Boolean {
        val name = step.mark?.takeIf { it.role == Role.RADIO && it.row == null }?.let { hash.line(it.name) } ?: return false
        // "Medium" on another page answers another question.
        if (sameAs(step.mark?.screen, look) < KNOWN_SCREEN) return false
        val nodes = look.screen.nodes
        val same = nodes.indices.filter { look.visible(it) && hash.line(look.face(it).name) == name && (nodes[it].checked || nodes[it].selected) }
        return same.singleOrNull()?.let { i ->
            !nodes[i].clickable && look.screen.children(nodes[i].parent).any { it != i && nodes[it].role == Role.RADIO && nodes[it].clickable }
        } == true
    }

    /** Another tab is open than the one this step belongs to. That one, if there is no doubt about it. A tab only opens its page. */
    private fun ourTab(look: Look): Int? {
        val tab = step.mark?.tab ?: return null
        if (look.openTab(hash).let { it == null || it == tab } || isWritten(look)) return null
        val nodes = look.screen.nodes
        val all = nodes.indices.filter { nodes[it].role == Role.TAB && look.visible(it) && hash.line(look.face(it).name) == tab }
        return all.singleOrNull()?.takeIf { i ->
            nodes[i].clickable && nodes[i].enabled && look.coveredBy(i) == null && look.windowsAbove(i).isEmpty() && Guard.press(look, i) == null &&
                !Danger.isOnce(look, i)
        }
    }

    /** Another folder of chats is open than in the show. Whoever isn't in this one may well be in the other. */
    private fun ourFolder(look: Look): Int? {
        val folder = step.mark?.folder ?: return null
        if (look.openFolder(hash).let { it == null || it == folder }) return null
        return look.folders.singleOrNull { hash.line(look.face(it).name) == folder }?.takeIf { i ->
            look.screen.nodes[i].enabled && look.coveredBy(i) == null && look.windowsAbove(i).isEmpty() && Guard.press(look, i) == null &&
                !Danger.isOnce(look, i)
        }
    }

    /** "Living room" led to a page that says "Living room". The page of the bedroom has the same buttons. */
    private fun saysWhereItLeads(page: ScreenPrint?, look: Look): Boolean {
        val m = step.mark ?: return false
        val name = hash.line(m.title ?: m.text ?: m.description ?: m.label) ?: return true
        return page == null || name !in page.texts || name in look.print(hash).texts
    }

    /** How much of a page is still there, 0 to 1. */
    private fun sameAs(print: ScreenPrint?, look: Look): Double {
        if (print == null || print.isEmpty) return 0.0
        val now = look.print(hash)
        val words = print.texts.count { it in now.texts }
        val all = (print.ids.count { it in now.ids } + words).toDouble() / (print.ids.size + print.texts.size)
        // An update can give everything a new id. The words are what a person would know the page by.
        return if (print.texts.size < FEW_WORDS) all else maxOf(all, words.toDouble() / print.texts.size)
    }

    // ---- Scrolling ---------------------------------------------------------------------------------------

    /** The next page, or null when there is nothing (more) to scroll. */
    private fun scroll(look: Look, now: Long, rows: Boolean): Move? {
        val strip = strip(look)
        val list = strip ?: scrollable(look)
        if (scrolling == null) onStrip = strip != null
        val s = scrolling ?: Scrolling(forward = true, rows).also {
            // Nothing to scroll yet. The list may still come.
            if (list == null) return null
            scrolling = it
            it.pages += look.signatureOf(list)
            return turnPage(it, list, look, now)
        }
        if (list == null) return if (now - s.at < patience.afterScroll * 2) wait(now) else end()
        val page = look.signatureOf(list)
        if (page == s.before) {
            // Nothing moved. Give it a moment, then this is the end of the list.
            if (now - s.at < patience.afterScroll) return wait(now)
            return turnAround(s, list, look, now)
        }
        // The page is still moving or loading.
        if (now - quietSince < patience.quietToScroll && now - s.at < patience.afterScroll * 4) return wait(now)
        if (!s.pages.add(page) || s.count >= patience.maxPages) return turnAround(s, list, look, now)
        return turnPage(s, list, look, now)
    }

    private fun turnPage(s: Scrolling, list: Int, look: Look, now: Long): Move {
        meet(s, look)
        // Whoever is far down is looked for anyway, so this counts for the others as well.
        if (s.forward && s.rows && walk?.isOver == false) {
            walk.see(look, list)
            walk.pages++
        }
        s.below += if (s.forward) 1 else -1
        s.count++
        s.at = now
        s.before = look.signatureOf(list)
        return Move.Scroll(list, s.forward)
    }

    /** The same name on two shelves: the first one went by without its button in view, so the button of the second one may be the wrong one. */
    private fun isSecond(look: Look): Boolean =
        seen.met + (if (scrolling?.isKnown != true && !seen.inView && seen.met > 0 && isNamed(look)) 1 else 0) > 1

    private fun meet(s: Scrolling, look: Look) {
        val named = isNamed(look)
        if (named && !seen.inView && !s.isKnown) seen.met++
        seen.inView = named
    }

    /** Somebody may have written here, and going back would lose it. What was looked up is no loss. */
    private fun hasDraft(look: Look): Boolean = isBeingChanged(look) || isWritten(look) && look.screen.nodes.indices.any { i ->
        look.screen.nodes[i].let { it.editable && !it.text.isNullOrBlank() && it.text != it.hint } && look.visible(i) && !SentText.isSearch(look, i) &&
            !look.isChoice(i) && !isPreset(look.screen.nodes[i].text) && !isKnown(look, look.screen.nodes[i].text.orEmpty())
    }

    /** Something stands in a field that neither this run has written nor the app itself puts there. */
    private fun isWritten(look: Look): Boolean = look.writtenText(ownTexts) { isKnown(look, it) }

    /** It stood in such a field during the show, too: "20" minutes, "New folder". */
    private fun isKnown(look: Look, text: String): Boolean = stood.isNotEmpty() && look.stoodAs(text, hash) in stood

    /** "120" in a window that this run opened itself a moment ago: it stood there from the start, and nobody has typed it. */
    private fun isPreset(text: String?): Boolean = !justOpened && text.orEmpty().let { it.length <= PRESET && it.all(Char::isDigit) }

    /** "Save" and "Discard" on the same page: something was changed here, and leaving would throw it away. */
    private fun isBeingChanged(look: Look): Boolean {
        fun has(vararg m: Meaning) = look.screen.nodes.indices.any { i ->
            look.visible(i) && look.pressable(i) == i && look.screen.nodes[i].enabled &&
                Label(look.face(i).name).reading.let { it.rest.isEmpty() && it.meanings.any(m::contains) }
        }
        // Every field of it is still empty. That form was only opened.
        val fields = look.screen.nodes.indices.filter { look.visible(it) && look.screen.nodes[it].editable && !look.isChoice(it) }
        if (justOpened && fields.size >= 2 && fields.all { i -> look.screen.nodes[i].let { it.text.isNullOrBlank() || it.text == it.hint } }) return false
        // Or nothing else stands in it than what this task has written the last time, and what stood there before.
        fun isOurs(text: String) = Clean.text(text) in ownTexts || isKnown(look, text)
        if (justOpened && fields.any { !look.screen.nodes[it].text.isNullOrBlank() } &&
            fields.all { i -> look.screen.nodes[i].let { it.text.isNullOrBlank() || it.text == it.hint || isOurs(it.text.orEmpty()) } }
        ) {
            return false
        }
        return has(Meaning.SAVE) && has(Meaning.DISCARD, Meaning.CANCEL)
    }

    private fun isNamed(look: Look): Boolean {
        val mark = step.mark ?: return false
        val row = mark.row
        if (row?.name != null) return !row.whole && ourRows(look).any { Compare.rows(it.name, row.name) }
        val line = mark.line ?: return false
        return look.screen.nodes.indices.any { i -> look.visible(i) && look.screen.nodes[i].text?.let { MarkMaker.nameHash(it, hash) } == line }
    }

    /** The bottom is reached. What we look for may also be above the place where we started. */
    private fun turnAround(s: Scrolling, list: Int, look: Look, now: Long): Move? {
        if (s.turned) return end()
        meet(s, look)
        // The last try didn't move anything.
        if (look.signatureOf(list) == s.before) s.below--
        s.turned = true
        s.forward = false
        s.pages.clear()
        // Back through everything we saw, and then as far again.
        s.count = -s.count
        return turnPage(s, list, look, now)
    }

    private fun end(): Move? {
        scrolling = null
        // After the strip comes the page itself.
        if (onStrip) stripDone = true else scrolledThrough = true
        return null
    }

    /** "All", "Music", "Games" in one line that goes sideways: with bigger letters or a new one among them the last ones lie behind the edge. */
    private fun strip(look: Look): Int? {
        val place = step.mark?.place ?: return null
        if (stripDone || step.person != null || oneOfMany || walk != null) return null
        val s = look.screen
        val y = (place.top + place.bottom) / 2 * s.height
        return s.nodes.indices.filter { look.visible(it) && look.isStrip(it) && abs(s.nodes[it].box.centerY - y) < s.height * ON_STRIP }
            .minByOrNull { abs(s.nodes[it].box.centerY - y) }
    }

    /** The list of all chats beside the one that is open, when what we look for stood on that side of the page in the show. The chat is often larger. */
    private fun listBeside(look: Look): Box? {
        val place = step.mark?.takeIf { it.row?.whole == true }?.place ?: return null
        return Persons.beside(look)?.takeIf { (place.left + place.right) / 2 * look.screen.width in it.left.toFloat()..it.right.toFloat() }
    }

    private fun scrollable(look: Look): Int? {
        val s = look.screen
        val top = s.windows.withIndex().filter { it.value.kind == WindowKind.APP }.maxByOrNull { it.value.layer }?.index
        val all = s.nodes.indices.filter { i ->
            val n = s.nodes[i]
            n.scrollable && look.visible(i) && n.role != Role.PAGER && (top == null || n.window == top) && n.box.height > s.height / 6 &&
                // Looking through a wheel would set it to something else.
                !Wheels.isWheel(look, i)
        }
        val id = listId(look)
        return all.firstOrNull { id != null && s.nodes[it].viewId == id } ?: listBeside(look)?.let { l -> all.firstOrNull { s.nodes[it].box == l } }
            ?: all.maxByOrNull { s.nodes[it].box.area }
    }

    // ---- Time -------------------------------------------------------------------------------------------------------

    private fun isSlow(now: Long): Boolean = now - started >= patience.sayLoading

    private fun wait(now: Long): Move =
        Move.Wait(if (now - started < patience.fastFor) patience.fast else patience.slow, isSlow(now))

    internal companion object {
        /** As part of the height of the screen. A question comes up at the same place every time, give or take a line. */
        private const val NEAR_ENOUGH = 0.25f

        /** So many digits at most stand in a field from the start, like minutes or beats. */
        private const val PRESET = 4

        private fun isShortNumber(text: String): Boolean = text.length in 1..PRESET && text.all(Char::isDigit)

        /** Somebody has begun to write something else in this field, and it would be gone. */
        fun isInUse(look: Look, node: Int, step: Step, mayReplace: Boolean, ownTexts: Set<String>): Boolean {
            val n = look.screen.nodes[node]
            if (step.kind != StepKind.TYPE || n.password || SentText.isSearch(look, node)) return false
            if (!step.values.intoEmpty && (step.person == null || mayReplace || !Persons.isChat(look))) return false
            val there = n.text?.takeIf { it.isNotBlank() && it != n.hint } ?: return false
            // A wheel with seconds or a goal always has a number in it, and a number comes in its place.
            if (step.person == null && isShortNumber(there) && isShortNumber(step.values.text?.trim().orEmpty()) && !Persons.isChat(look)) return false
            // All of it is still there afterwards.
            if (step.person == null && Clean.text(step.values.text).startsWith(Clean.text(there))) return false
            return Clean.text(there) !in ownTexts
        }

        private const val KNOWN_SCREEN = 0.5
        private const val SURELY_THERE = 0.8
        private const val THE_VERY_PAGE = 0.95
        private const val HARDLY_ANY = 3

        /** So much of a page is still there that it may be the same one. */
        private const val ALIKE = 0.2

        /** So far above or below the place from the show a strip of buttons may lie, as a part of the height. */
        private const val ON_STRIP = 0.06f
        private const val EDGE = 2
        private const val MOST_NUDGES = 2

        /** Fewer words than this could stand on many pages. */
        private const val FEW_WORDS = 4
    }
}
