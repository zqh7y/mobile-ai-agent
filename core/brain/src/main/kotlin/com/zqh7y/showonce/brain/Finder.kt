package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.eye.Sights
import com.zqh7y.showonce.brain.eye.Signs
import com.zqh7y.showonce.model.AfterPress
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Neighbour
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.PathStep
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Sight
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** One sign and how many of its points the candidate got. */
data class Reason(val sign: String, val points: Double, val of: Double)

data class Candidate(val node: Int, val score: Double, val why: List<Reason>)

/** Something is on top that wasn't there during the show. */
data class PopupInfo(val packageName: String, val title: String?, val print: ScreenPrint, val window: Int?, val node: Int?, val ofSystem: Boolean = false)

/** What the brain says to one step on one screen. */
sealed interface Answer {
    data class Found(val node: Int, val score: Double, val why: List<Reason>, val learned: Int? = null) : Answer

    /** Ask the user. */
    data class Unsure(val candidates: List<Candidate>) : Answer

    /** Wait, scroll or go back. */
    data class NotHereYet(val reason: NotHere = NotHere.NOTHING_FITS) : Answer

    /** Skip the step. */
    data object AlreadyDone : Answer

    data class InTheWay(val popup: PopupInfo) : Answer

    /** The calendar shows another month, and this arrow leads to the next one on the way to the right one. */
    data class OtherMonth(val arrow: Int, val leadsTo: YearMonth) : Answer

    data class Forbidden(val rule: Rule, val node: Int? = null) : Answer
}

enum class NotHere { OTHER_APP, OTHER_SCREEN, NOTHING_FITS, DISABLED, UNDER_KEYBOARD, COVERED, ROW_NOT_SEEN, OUT_OF_VIEW }

/** Finds the button of a step again on a screen that may have changed. */
class Finder(private val config: BrainConfig = BrainConfig()) {

    fun find(screen: Screen, step: Step, hash: WordHash): Answer = find(Look(screen), step, hash)

    /**
     * @param today only calendars need it
     * @param title what the page behind this row was called in the show, when it is somebody's
     * @param passed the lines of this same page that were moved out of view on the way here. They still tell which page it is.
     */
    fun find(look: Look, step: Step, hash: WordHash, today: Today? = null, title: String? = null, passed: Set<Long> = emptySet()): Answer {
        Guard.screen(look.screen)?.let { return Answer.Forbidden(it) }
        val main = step.mark ?: return Answer.NotHereYet()
        val isTwin = step.run { with(Learner) { isTwin } }
        val isCounting = isCounting(step)
        val answers = (listOf(main) + step.learned.map { it.mark }).map { m -> if (isTwin) m.copy(row = m.row?.copy(isTwin = true)) else m }
            .mapIndexed { i, m -> i to findMark(look, step, m, Words(hash, passed), today, title, isCounting) }
        answers.firstOrNull { it.second is Answer.Forbidden }?.let { return it.second }

        val found = answers.mapNotNull { (i, a) -> (a as? Answer.Found)?.let { i to it } }
        if (found.isNotEmpty()) {
            val places = found.map { it.second.node }.distinct()
            // Two marks that point at two different things: nobody knows, so ask.
            if (places.size > 1) return Answer.Unsure(found.distinctBy { it.second.node }.map { (_, f) -> Candidate(f.node, f.score, f.why) })
            val (i, best) = found.maxBy { it.second.score }
            return best.copy(learned = (i - 1).takeIf { it >= 0 })
        }
        answers.firstOrNull { it.second == Answer.AlreadyDone }?.let { return it.second }
        answers.firstOrNull { it.second is Answer.InTheWay }?.let { return it.second }
        answers.firstOrNull { it.second is Answer.OtherMonth }?.let { return it.second }
        val unsure = answers.mapNotNull { it.second as? Answer.Unsure }
        if (unsure.isNotEmpty()) {
            return Answer.Unsure(unsure.flatMap { it.candidates }.sortedByDescending { it.score }.distinctBy { it.node }.take(3))
        }
        return answers.first().second
    }

    private fun findMark(look: Look, step: Step, mark: Mark, words: Words, today: Today?, title: String?, isCounting: Boolean): Answer {
        val hash = words.hash
        val s = look.screen
        val here = s.windows.filter { it.packageName != null }.map { it.packageName } + s.packageName
        if (mark.packageName !in here) return Answer.NotHereYet(NotHere.OTHER_APP)

        val scene =
            Scene(
                look,
                Ids.asOn(mark, look, hash),
                hash,
                passed = words.passed,
                isPassword = step.values.yourTurn == YourTurnReason.PASSWORD,
                carries = step.isCarried,
            )
        if (step.kind == StepKind.YOUR_TURN) Wheels.find(look, scene.mark)?.let { return Answer.Found(it, 1.0, emptyList()) }
        if (alreadyDone(scene, step)) return if (isOnlyPerhaps(scene, step)) Answer.Unsure(emptyList()) else Answer.AlreadyDone

        val inside = mark.row?.whole == false
        if (step.values.byPosition ||
            step.kind == StepKind.PICK_IN_LIST && !(inside && mark.row?.name != null) || step.isCarried && mark.row?.whole == true && mark.row?.name != null
        ) {
            return pickInList(scene, step, title, isCounting)
        }
        if (step.kind == StepKind.PICK_DATE && (step.values.date ?: step.values.dateLabel) != null) return pickDay(scene, step, today)

        val fits = candidates(scene, step.kind).filter { killedBy(scene, it, null) == null }
        val answer = decide(scene, step, fits.map { score(scene, it) }.sortedByDescending { it.score }).let { samePlace(scene, step, it) ?: it }
        // A press on a switch that is right already would make it wrong.
        val holder = (answer as? Answer.Found)?.takeIf { step.kind == StepKind.SET_SWITCH }?.let { look.stateHolder(it.node) }
        return if (holder != null && s.nodes[holder].checked == step.values.switchOn) Answer.AlreadyDone else answer
    }

    /**
     * Every word on the page is what it was in the show, and one of them stands exactly where it stood. Then a button without a name is that
     * button, and of two called "02" it is the one for the minutes. Never for what counts, for somebody, or in a chat, where the stickers move up.
     * On a page with hardly a word the thing beside it has to be the same one, and nobody else may come near.
     */
    private fun samePlace(scene: Scene, step: Step, answer: Answer): Answer? {
        val all = (answer as? Answer.Unsure)?.candidates ?: return null
        val mark = scene.mark
        if (step.once || step.person != null || step.doer != Doer.APP || step.kind !in placed || mark.row != null || mark.after != null) return null
        if (mark.screen != scene.print || scene.s.cut || scene.look.isLoading || Persons.isChat(scene.look)) return null
        // Whoever has all of it lies exactly where it lay, beside the same words as before.
        val best = all.singleOrNull { c -> c.why.all { it.points > it.of - 0.01 } && placeSigns.all { s -> c.why.any { it.sign == s } } } ?: return null
        // A web page that hides the name of a link may have another link there by now. What a step is called has to be all that is known about it.
        if (scene.s.isInWeb(best.node) || !isCalledTheSame(mark, MarkMaker.mark(scene.look, best.node, scene.hash))) return null
        val isAlone = best.why.any { it.sign == "neighbours" } && all.all { it === best || it.score < best.score - config.lead * 2 }
        if (mark.screen.texts.size < WHOLE_PAGE && !isAlone) return null
        return press(scene, step, best).takeIf { it is Answer.Found }
    }

    /**
     * Before he has to show a step again: is there one single thing on this page that could be it, and only its place speaks against it? It
     * has the very name, but it stands below another headline by now. Or the whole app speaks another language, and the same list has as many
     * rows as before. That is never pressed without him, and "This one?" is asked more quickly than "Show me".
     */
    fun perhaps(look: Look, step: Step, hash: WordHash): Int? {
        if (step.doer != Doer.APP || step.once || step.person != null || step.kind !in movable || step.values.byPosition) return null
        if (look.isLoading || Persons.isChat(look)) return null
        return (step.learned.map { it.mark }.reversed() + listOfNotNull(step.mark)).firstNotNullOfOrNull { m ->
            val scene = Scene(look, Ids.asOn(m, look, hash), hash)
            if (m.packageName != look.screen.packageName || scene.isOtherPage || popupOnTop(scene) != null) return@firstNotNullOfOrNull null
            (movedTo(scene, step) ?: translatedTo(scene, step))?.takeIf { look.screen.nodes[it].enabled && look.coveredBy(it) == null }
        }
    }

    /** What is looked for stands here, but below another headline than in the show. */
    fun isBelowOther(look: Look, step: Step, hash: WordHash): Boolean {
        val scene = step.mark?.takeIf { it.row?.headline != null }?.let { Scene(look, Ids.asOn(it, look, hash), hash) } ?: return false
        return !scene.isOtherPage && candidates(scene, step.kind).any { hasVeryName(scene, it) && isBelowOtherHeadline(scene, it) }
    }

    /** What is looked for stands here, and the headline above it is out of view. */
    fun belowNothing(look: Look, step: Step, hash: WordHash): Candidate? {
        val scene = step.mark?.takeIf { it.row?.headline != null }?.let { Scene(look, Ids.asOn(it, look, hash), hash) } ?: return null
        val same = candidates(scene, step.kind).filter { hasVeryName(scene, it) }
        return same.singleOrNull()?.takeIf { i -> look.rowOf(i)?.let { (list, row) -> (look.headline(list, row) ?: look.above(list)) == null } == true }
            ?.let { score(scene, it) }
    }

    private fun movedTo(scene: Scene, step: Step): Int? {
        val was = scene.mark.row?.headline
        if (scene.mark.row == null || scene.mark.textVaries || scene.sameScreen < SAME_IDS) return null
        // It moved away from its headline, and that one is still here. If it is gone, everything below it may belong to something else.
        if (was != null && scene.s.nodes.indices.none { scene.look.visible(it) && scene.s.nodes[it].text?.let(scene.hash::line) == was }) return null
        val same = candidates(scene, step.kind).filter { hasVeryName(scene, it) && !scene.look.inAd(it) }
        return same.singleOrNull()?.takeIf { killedBy(scene, it, null) == Kill.OTHER_ROW }
    }

    private fun translatedTo(scene: Scene, step: Step): Int? {
        val row = scene.mark.row ?: return null
        val look = scene.look
        if (!scene.isTranslated || scene.idTrust < SAME_IDS || row.listId == null || row.position < 0) return null
        val list = scene.s.nodes.indices.singleOrNull { scene.s.nodes[it].viewId == row.listId && look.visible(it) } ?: return null
        val rows = look.rows(list)
        if ((scene.s.nodes[list].rows ?: rows.count { it.real }) != row.count) return null
        val there = rows.singleOrNull { it.real && it.position == row.position }?.node ?: return null
        return candidates(scene, step.kind).singleOrNull { i ->
            (i == there || scene.s.isAbove(there, i)) && scene.s.nodes[i].viewId == scene.mark.viewId && scene.s.nodes[i].role == scene.mark.role
        }
    }

    private fun isCalledTheSame(a: Mark, b: Mark): Boolean = a.text == b.text && a.description == b.description && a.hint == b.hint && a.title == b.title &&
        a.label == b.label && a.line == b.line && a.row == b.row

    /** On two days he said that "Anna 46" and "Anna 47" are Anna, who was "Anna 45" in the show. Then the number is none of her name. */
    private fun isCounting(step: Step): Boolean {
        val names = (listOfNotNull(step.mark) + step.learned.map { it.mark }).mapNotNull { m -> m.row?.takeIf { it.whole }?.name }.distinctBy { Clean.text(it) }
        return names.size >= SURELY_COUNTING && names.all { CalledToday.isOnlyOtherNumber(it, names[0]) }
    }

    /**
     * A day is found by its date, whatever else stands in its cell by now. The same number in another month is another day. When
     * the page doesn't say which month it shows, nobody can tell.
     */
    private fun pickDay(scene: Scene, step: Step, today: Today?): Answer {
        val look = scene.look
        val date = step.values.date?.let(Dates::ofFile)
        val number = date?.dayOfMonth ?: step.values.dateLabel?.trim()?.toIntOrNull()
        val days = CalendarPage.days(look)
        // 25 is a day only on a page full of days. On another one it is an amount.
        if (days.isEmpty()) return nothing(scene)
        if (scene.isOtherPage) return popupOnTop(scene)?.let { Answer.InTheWay(it) } ?: Answer.NotHereYet(NotHere.OTHER_SCREEN)
        val here = candidates(scene, step.kind).toSet()
        val same = days.filter { it.day.number == number && it.node in here && !look.inAd(it.node) }
        // Without a date only the number is known. Then it is a day of the month on the page, not a grey one of the next.
        val right = if (date != null) same.filter { it.isOn(date) } else same.filterNot { it.fills }
        val open = right.filter { look.screen.nodes[it.node].enabled }.ifEmpty { right }
        // Grey days at the edge often can't be pressed. Then the day waits on the page of its own month.
        if (date != null && open.isNotEmpty() &&
            open.all { it.fills && !look.screen.nodes[it.node].enabled }
        ) {
            otherMonth(scene, step, date, today)?.let { return it }
        }
        val scored = open.filterNot { it.fills }.ifEmpty { open }.map { score(scene, it.node, "$number") }.sortedByDescending { it.score }
        if (scored.isNotEmpty()) {
            val answer = when {
                scored.size > 1 -> decide(scene, step, scored)
                date == null && !isProven(scene, scored[0].node) -> Answer.Unsure(scored)
                else -> press(scene, step, scored[0].copy(score = 1.0))
            }
            return if (answer is Answer.Found && CalendarPage.turned(scene.mark, look.face(answer.node))) Answer.Unsure(scored.take(1)) else answer
        }
        popupOnTop(scene)?.let { return Answer.InTheWay(it) }
        date?.let { otherMonth(scene, step, it, today) }?.let { return it }
        val unknown = same.filter { date != null && it.day.month == null && it.mayBe(date) }
        return when {
            date == null || unknown.isEmpty() && days.any { it.day.month == date.monthValue && !it.fills } -> nothing(scene)
            else -> Answer.Unsure(unknown.take(3).map { score(scene, it.node, "$number") })
        }
    }

    /** The arrow has to pass the same last checks as every other button. When it doesn't, the calendar doesn't go there. */
    private fun otherMonth(scene: Scene, step: Step, date: LocalDate, today: Today?): Answer? {
        val turn = CalendarPage.turn(scene.look, date, today) ?: return null
        return when (val answer = press(scene, step, Candidate(turn.arrow, 1.0, emptyList()))) {
            is Answer.Found -> Answer.OtherMonth(turn.arrow, turn.leadsTo)
            is Answer.InTheWay -> answer
            else -> null
        }
    }

    /**
     * May this be the button at all, by the rules? The net only looks at how alike things are. On another page, under another headline or
     * with another number the most alike thing is still another one.
     */
    fun mayBe(look: Look, step: Step, node: Int, hash: WordHash): Boolean = (listOfNotNull(step.mark) + step.learned.map { it.mark }).any { m ->
        val scene = Scene(look, Ids.asOn(m, look, hash), hash)
        // The number below the heart stands below another button today, and nothing but its place would tell.
        val isOnlyCounted = scene.onlyCounts && scene.description.isEmpty && (m.viewId == null || look.screen.nodes[node].viewId != m.viewId)
        scene.isKnownPage && !scene.isOtherPage && !isOnlyCounted && killedBy(scene, node, null) == null && numbers(m.name) == numbers(look.face(node).name) &&
            popupOnTop(scene) == null && !isPerhapsTwin(scene, node) && !isSwitchedAlready(scene, step) && !isOnlyYes(scene) &&
            !isAlmostAnotherName(scene, step, node) && !asksForMore(scene, node)
    }

    /**
     * Is it worth pointing at, with "Is it this one?" Not on another page, and not at what says the opposite, or what belongs to another
     * question, number or ad. "Save" below "Reminder" isn't the "Save" below "Goal": in another row it is only worth it when the lines right
     * beside it are still there.
     */
    fun mayAskFor(look: Look, step: Step, node: Int, hash: WordHash): Boolean = (listOfNotNull(step.mark) + step.learned.map { it.mark }).any { m ->
        val scene = Scene(look, Ids.asOn(m, look, hash), hash)
        val why = killedBy(scene, node, null)
        !scene.isOtherPage && why !in neverMeant && (why != Kill.OTHER_ROW || hasItsLines(scene, node))
    }

    private fun hasItsLines(scene: Scene, node: Int): Boolean {
        val was = scene.mark.sight?.near?.take(WORDS)?.takeIf { it.size == WORDS } ?: return false
        return Sights(scene.look, scene.hash).of(node).near.containsAll(was)
    }

    private fun numbers(name: String?): List<String> = name?.let { n -> digits.findAll(n).map { it.value }.toList() }.orEmpty()

    /** What it thinks about every candidate, one line each. Only the benchmark asks for this. */
    fun explain(look: Look, step: Step, mark: Mark, hash: WordHash): List<String> {
        val scene = Scene(look, Ids.asOn(mark, look, hash), hash)
        val head = "same screen %.2f, ids %.2f, other page %s, known page %s".format(scene.sameScreen, scene.idTrust, scene.isOtherPage, scene.isKnownPage)
        return listOf(head) + candidates(scene, step.kind).map { i ->
            val name = look.face(i).name
            val killed = killedBy(scene, i, step.values.dateLabel.takeIf { step.kind == StepKind.PICK_DATE })
            val c = score(scene, i)
            "%s %s %s: %s".format(
                i,
                look.screen.nodes[i].viewId,
                name,
                killed ?: "%.2f %s".format(c.score, c.why.joinToString(" ") { "${it.sign}=%.0f/%.0f".format(it.points, it.of) }),
            )
        }
    }

    // ---- The scene: one screen seen with one mark -----------------------------------------------------------------

    /** @param inside the row that was chosen by its number. What is looked for lies in it and nowhere else. */
    private class Words(val hash: WordHash, val passed: Set<Long>)

    internal inner class Scene(
        val look: Look,
        val mark: Mark,
        val hash: WordHash,
        val inside: Int? = null,
        val passed: Set<Long> = emptySet(),
        val isPassword: Boolean = false,
        /** It is held and brought somewhere else. Many apps don't tell that this can be done. */
        val carries: Boolean = false,
    ) {
        val s = look.screen

        /** What was still being read when the time or the room was over: the last thing, and everything around it. Empty for a whole page. */
        val unfinished: Set<Int> by lazy(LazyThreadSafetyMode.NONE) { if (s.cut && s.nodes.isNotEmpty()) s.upwards(s.nodes.lastIndex).toSet() else emptySet() }

        val place: Place = if (mark.rtl != s.rtl) mirrored(mark.place) else mark.place

        /**
         * A heart with "12.3K" below it: how many pressed it is another number with every film, and never what the button is called. Its name is
         * what it says to the ear, or else its id.
         */
        val onlyCounts: Boolean = !mark.exact && mark.title == null && Numbers.isCount(Label(mark.text).clean) &&
            (Label(mark.description).bare.any(Char::isLetter) || mark.viewId != null && mark.idIsUnique && ourCount() != null || isCountedThere())

        /** Nothing but its place tells it from the ones beside it, and all of them count something. */
        private fun isCountedThere(): Boolean = s.nodes.indices.any { i ->
            s.nodes[i].role == mark.role && look.visible(i) && look.isAmongCounts(i) &&
                look.place(i).let { abs(it.centerX - place.centerX) <= SLACK && abs(it.centerY - place.centerY) <= SLACK }
        }

        private fun ourCount(): String? = s.nodes.indices.singleOrNull { s.nodes[it].viewId == mark.viewId && look.visible(it) }
            ?.let { Label(look.face(it).text).clean }?.takeIf(Numbers::isCount)

        val text = Label(mark.text.takeUnless { onlyCounts })
        val description = Label(mark.description)
        val label = Label(mark.label)
        val hint = Label(mark.hint)
        val print: ScreenPrint by lazy(LazyThreadSafetyMode.NONE) { look.print(hash) }

        private fun isOnPage(line: Long): Boolean = line in print.texts || line in passed

        /** How many of the recorded ids still exist. Near zero after an update that renamed them all. */
        val idTrust: Double by lazy(LazyThreadSafetyMode.NONE) {
            if (mark.screen.ids.size < 4) 1.0 else mark.screen.ids.count { it in print.ids }.toDouble() / mark.screen.ids.size
        }
        val sameTexts: Double by lazy(LazyThreadSafetyMode.NONE) {
            if (mark.screen.texts.isEmpty()) 1.0 else mark.screen.texts.count(::isOnPage).toDouble() / mark.screen.texts.size
        }

        /** How much this screen looks like the one from the show, 0 to 1. */
        val sameScreen: Double by lazy(LazyThreadSafetyMode.NONE) {
            val ids = mark.screen.ids.size
            val texts = mark.screen.texts.size
            if (ids + texts == 0) 1.0 else (idTrust * ids + sameTexts * texts) / (ids + texts)
        }

        /** The id and the words of the button itself. */
        private val own: Set<Long> by lazy(LazyThreadSafetyMode.NONE) {
            setOfNotNull(
                mark.viewId?.let(hash::of),
                hash.line(mark.text),
                hash.line(mark.description),
                hash.line(mark.title),
                hash.line(mark.after?.text),
                hash.line(mark.after?.description),
            )
        }

        val isTranslated: Boolean by lazy(LazyThreadSafetyMode.NONE) {
            val around = mark.screen.texts - own - setOfNotNull(mark.heading)
            around.size >= WORDS && around.count(::isOnPage) * FEW < around.size && !saysTheSame
        }

        /** The button still has its words in the same letters. Then nobody changed the language, and it is another page in the same frame. */
        private val saysTheSame: Boolean get() = s.nodes.indices.any { i ->
            val n = s.nodes[i]
            look.visible(i) && n.role == mark.role && n.viewId == mark.viewId &&
                (
                    text.clean.any(Char::isLetter) && Label(n.text).clean == text.clean ||
                        description.clean.any(Char::isLetter) && Label(n.description).clean == description.clean
                    )
        }

        /**
         * Clearly another page: nothing on it was there during the show, apart from the button itself. "Continue" on the page for
         * signing in isn't the "Continue" of the lesson, even with the same id.
         */
        val isOtherPage: Boolean by lazy(LazyThreadSafetyMode.NONE) {
            // Left in the kitchen, and not in the bedroom.
            if (!isTranslated && mark.heading?.let { Persons.isCalledElse(look, it, hash) } == true) return@lazy true
            val was = (mark.screen.ids + mark.screen.texts) - own
            // The same bar of tabs at the bottom, but another tab is open.
            val tab = look.openTab(hash)
            if (mark.tab != null && tab != null && tab != mark.tab) return@lazy true
            was.size >= 2 && was.count { it in print.ids || isOnPage(it) } < was.size * config.otherScreen
        }

        /** Surely the page from the show. After an update that renamed all ids, only the texts can tell. */
        val isKnownPage: Boolean by lazy(LazyThreadSafetyMode.NONE) {
            sameScreen >= config.knownScreen || idTrust < 0.3 && mark.screen.texts.isNotEmpty() && sameTexts >= config.knownScreen
        }
    }

    private fun mirrored(p: Place): Place = p.copy(left = 1 - p.right, right = 1 - p.left)

    // ---- Candidates -----------------------------------------------------------------------------------------------

    private fun candidates(scene: Scene, kind: StepKind): List<Int> {
        val look = scene.look
        val nodes = look.screen.nodes
        val out = LinkedHashSet<Int>()
        for (i in nodes.indices) {
            val n = nodes[i]
            if (!look.visible(i)) continue
            val pkg = look.screen.windows.getOrNull(n.window)?.packageName
            if (pkg != null && pkg != scene.mark.packageName) continue
            // A password goes into a field for passwords, and the name into none of them. Such a field is never called anything in a task.
            if (n.editable && (if (scene.isPassword) !n.password else n.password && kind == StepKind.TYPE)) continue
            when (kind) {
                StepKind.TYPE, StepKind.ENTER -> if (n.editable) out += i

                StepKind.HOLD -> {
                    val isQuiet = scene.carries && !scene.mark.pressable && !n.editable && look.pressable(i) == null && isThing(look, i)
                    if (n.longClickable || n.clickable || isQuiet) out += i
                }

                // A row that lost its switch leads to another page now.
                StepKind.SET_SWITCH -> if ((n.clickable || n.checkable) && look.stateHolder(i) != null) out += i

                else -> when {
                    n.clickable -> out += i

                    // Things the app never marked as pressable: single things with a name or an id, not whole frames.
                    !scene.mark.pressable && !n.editable && (look.pressable(i) == null || Inner.isOne(look, i)) && isThing(look, i) -> out += i

                    else -> Unit
                }
            }
        }
        // The same button built with another toolkit may no longer say that it can be pressed.
        if (scene.mark.pressable && out.none { textMatch(scene, it).ordinal <= TextMatch.COUNTER.ordinal }) {
            nodes.indices.filterTo(out) { i ->
                look.visible(i) && !nodes[i].editable && look.pressable(i) == null && isThing(look, i) && nodes[i].role == scene.mark.role &&
                    textMatch(scene, i) == TextMatch.SAME && kind != StepKind.TYPE && kind != StepKind.ENTER
            }
        }
        return out.toList()
    }

    private fun isThing(look: Look, i: Int): Boolean {
        val n = look.screen.nodes[i]
        val named = !n.text.isNullOrBlank() || !n.description.isNullOrBlank() || n.viewId != null
        return named && look.screen.children(i).isEmpty() && n.box.area * 3 < look.area.area
    }

    // ---- Kill rules ------------------------------------------------------------------------------------

    enum class Kill { OPPOSITE_WORDS, OTHER_WORDS, OTHER_NUMBER, OTHER_ID, OTHER_KIND, OTHER_ROW, OTHER_QUESTION, IN_AN_AD, NOT_THE_DATE }

    private fun killedBy(scene: Scene, i: Int, dateLabel: String?): Kill? {
        val mark = scene.mark
        val n = scene.s.nodes[i]
        val face = scene.look.face(i)

        if (scene.look.inAd(i)) return Kill.IN_AN_AD

        // 3. Other kind: a switch stays a switch, a field stays a field.
        if (otherKind(mark.role, n.role, scene.look.stateHolder(i) != null)) return Kill.OTHER_KIND

        if (dateLabel != null) {
            return if (Clean.text(face.text) == Clean.text(dateLabel)) null else Kill.NOT_THE_DATE
        }

        // The same button under another question: "OK" for "Save changes?" and for "Delete everything?".
        if (!sameQuestion(scene, i)) return Kill.OTHER_QUESTION

        // 1. Opposite words, wherever they are written. In the right row or card, what happens to stand next to an icon says nothing.
        val mine = listOfNotNull(scene.text, scene.description, scene.label.takeUnless { isInOne(mark) }).filterNot { it.isEmpty }
        val theirs = listOfNotNull(face.textLabel, face.descriptionLabel, face.labelLabel.takeUnless { isInOne(mark) }).filterNot { it.isEmpty }
        if (mark.role == Role.FIELD && !mark.textVaries && !sameField(scene, face) && !isTheSearch(scene, i)) return Kill.OTHER_WORDS
        val sameTitle = sameTitle(scene, face)
        val sameName = sameTitle || asksTheSame(scene, face, n) || mine.any { a -> theirs.any { b -> Compare.texts(a, b) == TextMatch.SAME } }
        if (!mark.textVaries && sameTitle) {
            if (Compare.isVerb(mark.title) && Compare.scopesIn(face.text ?: face.description) != mark.scopes) return Kill.OPPOSITE_WORDS
        } else if (!mark.textVaries) {
            if (Compare.texts(scene.text, face.textLabel) == TextMatch.OPPOSITE) return Kill.OPPOSITE_WORDS
            if (Compare.texts(scene.description, face.descriptionLabel) == TextMatch.OPPOSITE &&
                !(sameName && scene.description.isEmpty)
            ) {
                return Kill.OPPOSITE_WORDS
            }
            if (!sameName && mine.any { a -> theirs.any { b -> Compare.texts(a, b) == TextMatch.OPPOSITE } }) return Kill.OPPOSITE_WORDS
        }

        if (isOtherWithSameCount(scene, i, face)) return Kill.OTHER_WORDS

        // One day of a calendar, one hour of many: with another number it is another one.
        if (mark.exact && !isExactly(mark, face)) return Kill.OTHER_NUMBER

        // 2. Same place, other words: not our button.
        if (!mark.textVaries && !sameName && mine.isNotEmpty() && theirs.isNotEmpty()) {
            val best = mine.flatMap { a -> theirs.map { b -> relation(scene, a, b) } }.minBy { it.ordinal }
            if (best == TextMatch.OTHER) return Kill.OTHER_WORDS
        }

        // A nameless icon with another id, while the app still uses the ids from the show: another icon. The word beside it isn't its own, and
        // whatever moves up to its place stands beside that word as well.
        val isNameless = mine.isEmpty() || !mark.role.hasState && mark.role != Role.FIELD && scene.text.isEmpty && scene.description.isEmpty
        if (isNameless && mark.viewId != null && n.viewId != null && n.viewId != mark.viewId && scene.idTrust >= SAME_IDS) return Kill.OTHER_ID

        // The button of another row, for example the "Add" of another product or the switch of another alarm.
        val row = mark.row
        if (row?.name != null && !inRowNamed(scene, i, row.name.orEmpty())) return Kill.OTHER_ROW
        if (!inCard(scene, i)) return Kill.OTHER_ROW
        if (isBelowOtherHeadline(scene, i)) return Kill.OTHER_ROW
        return null
    }

    /**
     * Pages of settings say "Vibrate" once more below every headline, every room has a "Light", and "Garden" on another shelf is another
     * "Garden": a used one, or one that costs more. Headlines that only sort, like "Today" above a chat, change every day.
     */
    private fun isBelowOtherHeadline(scene: Scene, i: Int): Boolean {
        val mark = scene.mark.row ?: return false
        val look = scene.look
        val (list, row) = look.rowOf(i) ?: return false
        val own = look.headline(list, row)
        val was = mark.headline
        // Anna was one of the people at the top, and today she only stands below "People you may know". A headline out of view says nothing.
        if (was == null) return mark.name != null && look.section(list, row) != null && look.beginsWithout(list) && !look.isBehindSection(list, row)
        val now = own ?: look.above(list) ?: return false
        if (scene.hash.line(now) == was) return false
        return own == null || look.stateHolder(i) != null || !Headlines.isPassing(own) && !Headlines.isPassing(was, scene.hash)
    }

    /** "12.3K" stood below the heart, and today it stands below the arrow. That is no sign at all, and what they say or their ids differ. */
    private fun isOtherWithSameCount(scene: Scene, i: Int, face: Face): Boolean {
        val mark = scene.mark
        if (mark.row != null || (Numbers.sizeOf(Label(mark.text).clean) ?: 0.0) < Look.MANY) return false
        val id = scene.s.nodes[i].viewId
        if (mark.viewId != null && id != null && mark.idIsUnique && id != mark.viewId && scene.idTrust >= SAME_IDS) return true
        val (was, now) = scene.description to face.descriptionLabel
        return was.bare.any(Char::isLetter) && now.bare.any(Char::isLetter) && relation(scene, was, now) == TextMatch.OTHER
    }

    private fun isExactly(mark: Mark, face: Face): Boolean {
        val was = Label(mark.title ?: mark.text ?: mark.description).clean
        return listOf(face.title, face.text, face.description).any { Label(it).clean == was }
    }

    /** Text fields are known by what they ask for. */
    private fun sameField(scene: Scene, face: Face): Boolean {
        // The hint is written in the field itself. A text next to it may be the title of the page.
        if (!scene.hint.isEmpty && !face.hintLabel.isEmpty) return Compare.hints(scene.hint, face.hintLabel)
        val mine = listOf(scene.hint, scene.label, scene.description).filterNot { it.isEmpty }
        val theirs = listOf(face.hintLabel, face.labelLabel, face.descriptionLabel).filterNot { it.isEmpty }
        return mine.isEmpty() || theirs.isEmpty() || mine.any { a -> theirs.any { b -> Compare.hints(a, b) } }
    }

    /**
     * The one field of this page, with a magnifier in it. Every day it suggests something else to look for: "September 26", "Thursday".
     * What is written there only looks something up.
     */
    private fun isTheSearch(scene: Scene, i: Int): Boolean {
        val look = scene.look
        val nodes = scene.s.nodes
        if (scene.mark.hint == null || scene.mark.row != null || scene.sameScreen < 0.5 || Persons.isChat(look)) return false
        if (nodes.indices.any { it != i && nodes[it].editable && look.visible(it) }) return false
        val now = look.place(i)
        val was = scene.place
        if (abs(now.left - was.left) > SLACK || abs(now.right - was.right) > SLACK || abs(now.centerY - was.centerY) > SLACK) return false
        return nodes.indices.any {
            it != i && look.visible(it) && nodes[it].window == nodes[i].window && nodes[it].box.centerY in nodes[i].box.top..nodes[i].box.bottom &&
                nodes[i].box.left <= nodes[it].box.centerX && nodes[it].box.centerX <= nodes[i].box.right &&
                Label(nodes[it].description ?: nodes[it].text).reading.let { r -> r.rest.isEmpty() && r.meanings == setOf(Meaning.SEARCH) }
        }
    }

    /** It asks for the same thing and has an id of its own. Then the text above it, like the last message of a chat, isn't its name. */
    private fun asksTheSame(scene: Scene, face: Face, n: Node): Boolean {
        val mark = scene.mark
        if (mark.role != Role.FIELD || !mark.idIsUnique || mark.viewId == null || n.viewId != mark.viewId) return false
        return !scene.hint.isEmpty && !face.hintLabel.isEmpty && Compare.hints(scene.hint, face.hintLabel) &&
            scene.s.nodes.count { it.viewId == n.viewId } == 1
    }

    private fun sameQuestion(scene: Scene, i: Int): Boolean {
        val was = scene.mark.question
        if (was.isEmpty()) return true
        val now = scene.look.question(scene.s.nodes[i].window)
        val lines = now.mapNotNull { t -> scene.hash.line(t)?.let { it to t } }
        // A whole page now, or the same first line. One word like "Attention" is no question, then the next line counts too.
        val first = lines.firstOrNull() ?: return true
        if (first.first != was[0]) return false
        return Clean.words(Clean.text(first.second)).size > 1 || was.size == 1 || lines.drop(1).any { it.first in was }
    }

    /** The button of the same card or line: "Accept" on the card of Anna. */
    private fun inCard(scene: Scene, i: Int): Boolean {
        val line = scene.mark.line ?: return true
        val look = scene.look
        fun isName(t: String): Boolean = MarkMaker.nameHash(t, scene.hash) == line
        look.rowOf(i)?.let { (list, row) -> look.rows(list).firstOrNull { it.node == row }?.name?.let { if (isName(it)) return true } }
        return look.belongsTo(i, scene.mark.lineAway, ::isName)
    }

    private fun sameTitle(scene: Scene, face: Face): Boolean {
        // One of the two may have only the title: a row lost or got its second line.
        val was = scene.mark.title ?: scene.mark.text ?: scene.mark.description
        val now = face.title ?: face.text ?: face.description
        return (scene.mark.title != null || face.title != null) && Compare.names(was, now)
    }

    /** Does this thing belong to the row, card or line with this name? Also when the app doesn't say that it shows a list. */
    private fun inRowNamed(scene: Scene, i: Int, name: String): Boolean {
        val look = scene.look
        look.rowOf(i)?.let { (list, row) ->
            // A row without any words can't be told apart from the others.
            val now = look.rows(list).firstOrNull { it.node == row } ?: return false
            return (Compare.rows(now.name, name) || CalledToday.isSameButStreak(now.name, name)) && sameLead(scene, now) || isInCutCard(scene, i, row, name)
        }
        return Compare.rows(look.face(i).name, name) || look.belongsTo(i, scene.mark.away) { Compare.rows(it, name) }
    }

    /**
     * A card with several settings, one below the other, is one row of its list. In the show the edge hid its headline, and so it was called
     * like the first setting that could be seen. Today the headline is there, and below it that setting, and below that the one from the show.
     */
    private fun isInCutCard(scene: Scene, i: Int, row: Int, name: String): Boolean {
        if (scene.mark.row?.whole != false || !hasVeryName(scene, i)) return false
        val look = scene.look
        val nodes = scene.s.nodes
        val own = nodes[i]
        fun isAnswering(k: Int) = k != i && look.visible(k) && (nodes[k].clickable || nodes[k].checkable) && !scene.s.isAbove(i, k) && !scene.s.isAbove(k, i)
        if (nodes.indices.any { isAnswering(it) && hasVeryName(scene, it) }) return false
        return scene.s.below(row).any { k ->
            val b = nodes[k].box
            isAnswering(k) && nodes[k].role == own.role && b.left == own.box.left && b.right == own.box.right && b.bottom <= own.box.top &&
                look.face(k).let { Compare.rows(it.title ?: it.name, name) }
        }
    }

    private fun sameLead(scene: Scene, now: Row): Boolean {
        val was = scene.mark.row?.lead
        return was == null || now.lead == null || MarkMaker.nameHash(now.lead, scene.hash) == was
    }

    private fun relation(scene: Scene, a: Label, b: Label): TextMatch {
        val m = Compare.texts(a, b)
        return when {
            // "Like, 12.3K" and "Like, 841" say the same number once more that stands below the heart.
            scene.onlyCounts && a === scene.description && m != TextMatch.SAME && m != TextMatch.OPPOSITE &&
                Numbers.withoutCount(a.clean).let { it.any(Char::isLetter) && it == Numbers.withoutCount(b.clean) } -> TextMatch.COUNTER

            m == TextMatch.OTHER && Compare.longerForm(a, b) -> TextMatch.ALMOST

            m == TextMatch.NUMBER && !scene.mark.numberIsName && !scene.look.isNumbered(b) && Compare.mayCount(a, b) -> TextMatch.COUNTER

            else -> m
        }
    }

    private fun otherKind(was: Role, now: Role, hasState: Boolean): Boolean {
        if (was == now) return false
        if (was == Role.FIELD || now == Role.FIELD) return true
        if (was.hasState) return !now.hasState && !hasState
        if (now.hasState) return true
        if (was == Role.SLIDER || now == Role.SLIDER) return true
        return false
    }

    // ---- Score -----------------------------------------------------------------------------------------

    private fun textMatch(scene: Scene, i: Int): TextMatch {
        val face = scene.look.face(i)
        if (!scene.text.isEmpty) return Compare.texts(scene.text, face.textLabel)
        return Compare.texts(scene.description, face.descriptionLabel)
    }

    internal fun score(scene: Scene, i: Int, dateLabel: String? = null): Candidate {
        val c = config
        val mark = scene.mark
        val n = scene.s.nodes[i]
        val face = scene.look.face(i)
        val why = ArrayList<Reason>(9)

        mark.viewId?.let { id ->
            val weight = if (mark.idIsUnique) c.idOnce else c.idMany
            val count = scene.look.idCount[id] ?: 0
            when {
                n.viewId == id && (count <= 1 || (isInOne(mark) || scene.inside != null) && scene.look.hasOwnId(i)) -> why += Reason("id", weight, weight)

                n.viewId == id -> why += Reason("id", min(weight, c.idMany), if (isOnlyOneCalledSo(scene, i, id)) min(weight, c.idMany) else weight)

                n.viewId == null || count == 0 -> {
                    // Gone everywhere: an update renamed it, or it was built anew. That says little about this button.
                    val cost = if (scene.idTrust < 0.3) c.idsChanged else c.missing
                    why += Reason("id", 0.0, weight * cost)
                }

                else -> why += Reason("id", 0.0, weight)
            }
        }
        val titles = sameTitle(scene, face)
        if (!scene.text.isEmpty && !mark.textVaries && dateLabel == null) {
            why += if (titles) Reason("title", c.text, c.text) else name(scene, "text", c.text, scene.text, face.textLabel, face.descriptionLabel)
        }
        if (dateLabel != null) why += Reason("date", c.text, c.text)
        if (!scene.description.isEmpty && !mark.textVaries) {
            why += if (titles && scene.text.isEmpty) {
                Reason("title", c.description, c.description)
            } else {
                name(scene, "description", c.description, scene.description, face.descriptionLabel, face.textLabel)
            }
        }
        // Things of other rows are out already, so being here means being in the right row.
        if (mark.row?.name != null || mark.line != null) why += Reason("row", c.row, c.row)
        if (mark.labelWords.isNotEmpty() && scene.text.isEmpty && scene.description.isEmpty && !isInOne(mark)) {
            why += name(scene, "label", c.label, scene.label, face.labelLabel, face.textLabel)
        }
        // A text from yesterday stands where the hint was, and the label beside the field is still the same. Then the hint says nothing.
        val isFilled = n.editable && !n.text.isNullOrBlank() && face.hintLabel.isEmpty && why.any { it.sign == "label" && it.of > 0 && it.points >= it.of }
        if (scene.text.isEmpty && scene.description.isEmpty && !scene.hint.isEmpty && !isFilled) {
            why += name(scene, "hint", c.description, scene.hint, face.hintLabel, face.labelLabel)
        }
        if (mark.neighbours.isNotEmpty() && mark.row?.whole != true) {
            val now = scene.look.neighbours(i, scene.hash)
            why +=
                Reason(
                    "neighbours",
                    c.neighbours * neighbours(mark.neighbours, now, mark.rtl != scene.s.rtl),
                    c.neighbours * mark.neighbours.size / Look.MAX_NEIGHBOURS,
                )
        }
        if (mark.path.isNotEmpty()) why += Reason("path", c.path * path(mark.path, scene.look.path(i)), c.path)
        why += Reason("place", c.place * place(scene.place, scene.look.place(i)), c.place)
        why += Reason("role", if (sameRole(mark.role, n.role)) c.role else 0.0, c.role)

        val of = why.sumOf { it.of }
        val got = why.sumOf { min(it.points, it.of) }
        return Candidate(i, if (of <= 0) 0.0 else got / of, why)
    }

    /**
     * In the show the search had one hit, and today it has three. Then the id says only that this is a hit, and the name says which. Two with the
     * same name stay in doubt.
     */
    private fun isOnlyOneCalledSo(scene: Scene, i: Int, id: String): Boolean {
        if (scene.mark.title == null || scene.mark.textVaries) return false
        return scene.s.nodes.indices.filter { scene.s.nodes[it].viewId == id && scene.look.visible(it) && sameTitle(scene, scene.look.face(it)) } == listOf(i)
    }

    /** Things of other rows and cards are out already. */
    private fun isInOne(mark: Mark): Boolean = mark.line != null || mark.row?.name != null

    /** Compares a name with the same field, and with the other field in case an icon replaced a word. */
    private fun name(scene: Scene, sign: String, weight: Double, was: Label, now: Label, other: Label): Reason {
        val same = share(relation(scene, was, now))
        val moved = share(relation(scene, was, other)) * config.movedName
        val best = max(same, moved)
        val of = if (now.isEmpty && other.isEmpty) weight * config.missing else weight
        return Reason(sign, weight * best, of)
    }

    private fun share(m: TextMatch): Double = when (m) {
        TextMatch.SAME -> 1.0
        TextMatch.COUNTER -> config.counterText
        TextMatch.MEANING -> config.meaningText
        TextMatch.ALMOST -> config.almostText
        TextMatch.NUMBER -> config.numberText
        TextMatch.UNKNOWN, TextMatch.FOREIGN, TextMatch.OTHER, TextMatch.OPPOSITE -> 0.0
    }

    private fun sameRole(a: Role, b: Role): Boolean = a == b || a.isPlain && b.isPlain

    /** Toolkits disagree about these, a person doesn't see the difference. */
    private val Role.isPlain: Boolean
        get() = this == Role.BUTTON || this == Role.IMAGE || this == Role.TEXT || this == Role.GROUP || this == Role.TAB

    private fun neighbours(was: List<Neighbour>, now: List<Neighbour>, mirrored: Boolean): Double {
        if (now.isEmpty()) return 0.0
        return was.sumOf { a ->
            now.maxOf { b ->
                val common = a.words.count { it in b.words }.toDouble() / max(a.words.size, b.words.size)
                common * if (a.direction == b.direction || mirrored) 1.0 else 0.6
            }
        } / was.size * (was.size.toDouble() / Look.MAX_NEIGHBOURS)
    }

    private fun path(was: List<PathStep>, now: List<PathStep>): Double {
        val n = max(was.size, now.size).coerceAtLeast(1)
        var points = 0.0
        for (k in 0 until min(was.size, now.size)) {
            if (was[k].role == now[k].role) points += if (was[k].number == now[k].number) 1.0 else 0.6
        }
        return points / n
    }

    private fun place(was: Place, now: Place): Double {
        val dx = abs(was.centerX - now.centerX).toDouble()
        val dy = abs(was.centerY - now.centerY).toDouble()
        val far = hypot(dx, dy)
        val near = (1 - far / 0.35).coerceIn(0.0, 1.0)
        val edges = if (was.sticksTo.isEmpty()) 0.0 else was.sticksTo.count { it in now.sticksTo }.toDouble() / was.sticksTo.size * 0.6
        return max(near, edges)
    }

    // ---- Decide ---------------------------------------------------------------------------------------------------

    private val digits = Regex("\\d+")
    private val alike = setOf(TextMatch.SAME, TextMatch.COUNTER, TextMatch.MEANING, TextMatch.ALMOST)

    private fun decide(scene: Scene, step: Step, scored: List<Candidate>): Answer {
        val answer = weigh(scene, step, scored)
        if (answer !is Answer.Unsure || answer.candidates.isEmpty()) return answer
        // Whoever isn't sure below a new window has to get rid of the window first.
        val popup = popupOnTop(scene)?.takeIf { p -> answer.candidates.none { scene.s.nodes[it.node].window == p.window } } ?: return answer
        return Answer.InTheWay(popup)
    }

    private fun weigh(scene: Scene, step: Step, all: List<Candidate>): Answer {
        val scored = withoutSiblings(scene, all)
        val best = scored.firstOrNull()
        if (best == null || best.score < config.unsure) return nothing(scene)
        val second = scored.drop(1).firstOrNull { !sameSpot(scene, it.node, best.node) && !isClearlyOther(scene, best, it) }
        if (isUnderKeyboard(scene, best.node)) return Answer.NotHereYet(NotHere.UNDER_KEYBOARD)
        hidden(scene, best.node)?.let { return if (saysTheSame(scene, it)) nothing(scene) else Answer.Unsure(listOf(best)) }
        val clear = second == null || best.score - second.score >= config.lead || isExactlyThere(scene, scored)
        if (scene.isOtherPage) return popupOnTop(scene)?.let { Answer.InTheWay(it) } ?: Answer.NotHereYet(NotHere.OTHER_SCREEN)
        sameFriend(scene, scored)?.let { return press(scene, step, it) }
        inItsBar(scene, step, scored)?.let { return press(scene, step, it) }
        val isHis = isWeak(scene, best) && isInHisChat(scene, step, scored)
        val enough = when {
            isHis || isOnlyOneInCard(scene, scored) -> config.unsure

            !isOnlyOneWithName(scene, step, scored) -> config.found

            // The ids changed places, for example because a line was added above. Then the name is right and the id is wrong.
            idWandered(scene, best.node) -> config.unsure

            // The field of the chat, moved by the keyboard. Above it stands another message every day.
            isSameWriting(scene, best.node) -> config.unsure

            else -> config.foundByName
        }
        if (best.score < enough || !clear) {
            // Half-right things on a clearly different screen are not worth a question.
            if (scene.sameScreen < config.otherScreen && best.score < enough) return Answer.NotHereYet(NotHere.OTHER_SCREEN)
            return Answer.Unsure(scored.filter { best.score - it.score < config.lead * 1.5 && it.score >= config.unsure }.take(3))
        }
        if (isWeak(scene, best) && !weakButSure(scene, best) && !isHis) return Answer.Unsure(scored.take(3))
        if (
            mayBeDouble(scene, scored) || changedItsKindOfName(scene, best.node) ||
            isOnlyTheWord(scene, best) && !(hasLongName(scene, step) && isOnlyOneWithName(scene, step, scored))
        ) {
            return Answer.Unsure(scored.take(3))
        }
        // The right place and the right id, but words we can't read. It could say the opposite by now.
        if (step.values.dateLabel == null && !scene.mark.textVaries && isForeign(scene, best.node)) return Answer.Unsure(listOf(best))
        if (isAlmostAnotherName(scene, step, best.node) || isMaybeOtherRow(scene, best.node)) return Answer.Unsure(listOf(best))
        if (isPerhapsTwin(scene, best.node) || hasMovedUp(scene, best.node) || isSwitchedAlready(scene, step)) return Answer.Unsure(listOf(best))
        if (isToldOtherwise(scene, step, best.node)) return Answer.Unsure(listOf(best))
        if (step.values.date == null && !isProven(scene, best.node)) return Answer.Unsure(scored.take(3))
        if (isOnlyYes(scene) || asksForMore(scene, best.node)) return Answer.Unsure(listOf(best))
        onItsSpot(scene, best.node)?.let { return Answer.Unsure(listOf(best) + it) }
        return press(scene, step, best)
    }

    /**
     * Two little pictures without a name at the top, right of "Diary". Below them every day looks different, but the bar says the same, it
     * has as many of them as in the show, and a bar doesn't scroll: the one that stands on the very spot is meant.
     */
    private fun inItsBar(scene: Scene, step: Step, scored: List<Candidate>): Candidate? {
        val mark = scene.mark
        if (step.kind != StepKind.PRESS && step.kind != StepKind.HOLD || step.once || mark.doubles == 0 || mark.line == null || mark.row != null) return null
        if (mark.role == Role.FIELD || mark.role.hasState || mark.viewId != null || !scene.text.isEmpty || !scene.description.isEmpty) return null
        val was = scene.place
        if (was.top > BAR && was.bottom < 1 - BAR || scene.s.cut || scene.s.keyboard != null) return null
        val (here, others) = scored.partition { away(scene, it.node) <= VERY_SPOT }
        val it = here.firstOrNull()?.takeIf { c -> here.all { sameSpot(scene, it.node, c.node) } } ?: return null
        if (!scene.look.face(it.node).let { f -> f.textLabel.isEmpty && f.descriptionLabel.isEmpty } ||
            others.any { o -> away(scene, o.node) < SLACK }
        ) {
            return null
        }
        val bar = scene.look.place(it.node)
        val beside = others.filter { o -> abs(scene.look.place(o.node).centerY - bar.centerY) <= VERY_SPOT }
        return it.takeIf { apart(scene, beside) == mark.doubles }
    }

    /**
     * A picture without a name is called after the word beside it, like the headline of the bar. When the bar gets one more, the new one may
     * stand beside that word, and ours is still where it was.
     */
    private fun onItsSpot(scene: Scene, best: Int): Candidate? {
        val mark = scene.mark
        if (mark.label == null || mark.viewId != null || mark.role == Role.FIELD || mark.role.hasState || mark.row != null) return null
        if (!scene.text.isEmpty || !scene.description.isEmpty || away(scene, best) < SLACK) return null
        return scene.s.nodes.indices.firstOrNull { i ->
            scene.look.visible(i) && scene.s.nodes[i].role == mark.role && scene.look.pressable(i) == i && away(scene, i) <= VERY_SPOT &&
                !sameSpot(scene, i, best) &&
                scene.look.face(i).let { it.textLabel.isEmpty && it.descriptionLabel.isEmpty }
        }?.let { score(scene, it) }
    }

    /** How far this thing is from where the button stood, as a part of the page. */
    private fun away(scene: Scene, i: Int): Float {
        val was = scene.place
        return scene.look.place(i).let { maxOf(abs(it.left - was.left), abs(it.top - was.top), abs(it.right - was.right), abs(it.bottom - was.bottom)) }
    }

    /** One friend stands below two headlines. What the page says after the press proves that it is one. */
    private fun sameFriend(scene: Scene, scored: List<Candidate>): Candidate? {
        val name = scene.mark.row?.takeIf { (it.whole || scene.mark.role.hasState) && it.exact && !it.isTwin }?.name?.let(Clean::text) ?: return null
        val (list, _) = scene.look.rowOf(scored[0].node) ?: return null
        val rows = scene.look.rows(list).filter { !it.ad && Clean.text(it.name) == name }
        if (rows.size < 2 || scene.s.cut || !SameFriend.isTwice(scene.look, scene.mark, rows, scene.hash)) return null
        val mine = scene.look.rowOf(sameFriend(scene, rows).node)?.second
        return scored.firstOrNull { scene.look.rowOf(it.node)?.second == mine }
    }

    /** "OK" says nothing by itself. What it says yes to stands around it, and today something else stands there. */
    private fun isOnlyYes(scene: Scene): Boolean {
        val mark = scene.mark
        if (mark.textVaries || isInOne(mark) || mark.role.hasState) return false
        val said = (if (scene.text.isEmpty) scene.description else scene.text).reading
        if (said.meanings.isEmpty() || said.rest.isNotEmpty() || said.meanings.any { it !in yes }) return false
        // Every lesson has other lines, and its page is still called "Lesson". Whoever goes on there loses nothing.
        val title = scene.s.windows.firstOrNull { it.active }?.title ?: scene.s.title
        if (said.meanings == setOf(Meaning.NEXT) && mark.windowTitle != null && scene.hash.line(title) == mark.windowTitle) return false
        val (buttons, lines) = scene.look.fixedTexts().partition { (i, _) -> scene.look.pressable(i) != null }
        val was =
            mark.screen.texts - setOfNotNull(scene.hash.line(mark.text), scene.hash.line(mark.description)) -
                buttons.mapNotNull { scene.hash.line(it.second) }.toSet()
        val now = lines.mapNotNullTo(HashSet()) { scene.hash.line(it.second) }
        return was.isNotEmpty() && was.count { it in now } * FEW < was.size
    }

    /**
     * None of the other words is here, and there is a field to fill in which the page from the show didn't have: who he is, or a code. "Continue"
     * goes on with something else there, also when the app uses the same ids on all of its pages.
     */
    private fun asksForMore(scene: Scene, i: Int): Boolean {
        val mark = scene.mark
        if (mark.textVaries || isInOne(mark) || mark.role == Role.FIELD || mark.role.hasState || mark.screen.ids.isEmpty() || scene.isTranslated) return false
        val was = mark.screen.texts - itsWords(scene)
        val nodes = scene.s.nodes
        return was.size >= WORDS && was.count { it in scene.print.texts } * FEW < was.size && nodes.indices.any { k ->
            nodes[k].editable && nodes[k].window == nodes[i].window && scene.look.visible(k) && !scene.look.isOfBrowser(k) &&
                nodes[k].viewId?.let { scene.hash.of(it) in mark.screen.ids } == false && Meaning.SEARCH !in scene.look.face(k).hintLabel.reading.meanings
        }
    }

    private fun itsWords(scene: Scene): Set<Long> =
        scene.mark.let { m -> listOfNotNull(m.text, m.description, m.title).mapNotNullTo(HashSet(), scene.hash::line) }

    private val yes = setOf(Meaning.OK, Meaning.YES, Meaning.ACCEPT, Meaning.ALLOW, Meaning.APPROVE, Meaning.DONE, Meaning.NEXT, Meaning.DELETE, Meaning.REMOVE)

    /** The app still uses the ids from the show, but ours is nowhere to be seen, and the keyboard lies on a part of the page. */
    private fun isUnderKeyboard(scene: Scene, best: Int): Boolean {
        val id = scene.mark.viewId ?: return false
        return scene.s.keyboard != null && scene.mark.idIsUnique && !isInOne(scene.mark) && scene.s.nodes[best].viewId != id && id !in scene.look.idCount &&
            scene.idTrust >= SAME_IDS
    }

    /** The button from the show is on the page with its own id, but can't be seen. Then what looks like it is something else. */
    private fun hidden(scene: Scene, best: Int): Int? {
        val mark = scene.mark
        val id = mark.viewId ?: return null
        if (!mark.idIsUnique || isInOne(mark) || mark.textVaries || scene.s.nodes[best].viewId == id || id in scene.look.idCount) return null
        return scene.s.nodes.indices.singleOrNull { scene.s.nodes[it].viewId == id }?.takeIf { scene.s.nodes[it].role == mark.role }
    }

    private fun saysTheSame(scene: Scene, i: Int): Boolean {
        val n = scene.s.nodes[i]
        return !(scene.text.isEmpty && scene.description.isEmpty) && scene.text.clean == Label(n.text).clean &&
            scene.description.clean == Label(n.description).clean
    }

    /** "Daniela" stands where "Daniel" stood. One letter more is the same word only when it is a word that buttons use. */
    private fun isAlmostAnotherName(scene: Scene, step: Step, i: Int): Boolean {
        val mark = scene.mark
        if (mark.textVaries || mark.role == Role.FIELD || step.values.dateLabel != null) return false
        val face = scene.look.face(i)
        val theirs = listOf(face.textLabel, face.descriptionLabel).filterNot { it.isEmpty }
        val all = listOf(scene.text, scene.description).filterNot { it.isEmpty }.flatMap { a -> theirs.map { b -> Triple(a, b, relation(scene, a, b)) } }
        val (a, b, how) = all.minByOrNull { it.third.ordinal } ?: return false
        if (how != TextMatch.ALMOST) return false
        val said = listOfNotNull(mark.text, mark.description)
        if (said.any { Compare.isOtherName(it, face.text) || Compare.isOtherName(it, face.description) }) return true
        val hasItsId = mark.viewId != null && mark.idIsUnique && scene.s.nodes[i].viewId == mark.viewId
        return !hasItsId && a.reading.meanings.isEmpty() && b.reading.meanings.isEmpty()
    }

    /**
     * "Torch", and below it a line of its own that went from "Off" to "On" in the show. Today "On" stands there before anything was pressed, and
     * "Off" nowhere. Once more would switch it off.
     */
    private fun isSwitchedAlready(scene: Scene, step: Step): Boolean {
        val e = step.expected
        if (step.kind != StepKind.PRESS || e.newScreen || e.shows.isEmpty()) return false
        val now = scene.print.texts
        fun turned(from: List<String>, to: List<String>): Boolean = to.any { hashOf(scene, it).let { h -> h != null && h in e.shows && h in now } } &&
            from.map { hashOf(scene, it) }.let { all -> all.any { it in scene.mark.screen.texts } && all.none { it in now } }
        return turned(off, on) || turned(on, off) || scene.look.fixedTexts().any { (_, t) -> hashOf(scene, t).let { it in e.shows } && isTurnedLine(scene, t) }
    }

    /** "The alarm is on" stands there today, and "The alarm is off" stood there before the press. */
    private fun isTurnedLine(scene: Scene, line: String): Boolean = otherWay(scene.hash, line).any { it in scene.mark.screen.texts }

    /** "The alarm is off" for "The alarm is on", with every word for it. */
    private fun otherWay(hash: WordHash, line: String): List<Long> {
        val words = Clean.text(line).split(' ')
        if (words.size !in 2..LONG_LINE) return emptyList()
        return words.indices.flatMap { k ->
            val others = when (words[k]) {
                in on -> off
                in off -> on
                else -> return@flatMap emptyList()
            }
            others.mapNotNull { o -> hash.line(words.toMutableList().also { it[k] = o }.joinToString(" ")) }
        }
    }

    /**
     * Is this a thing that is one way or the other, so that a second press takes back the first? A switch, a heart, "Follow", or a button with "It is
     * off" somewhere on its page. A tab, one of several choices and what opens a page can be pressed twice.
     * @param node null when everything seems to be done already
     */
    fun isTurned(look: Look, step: Step, node: Int?, hash: WordHash): Boolean {
        if (step.kind == StepKind.SET_SWITCH) return true
        if (step.kind != StepKind.PRESS && step.kind != StepKind.PICK_IN_LIST || step.expected.newScreen) return false
        val marks = listOfNotNull(step.mark) + step.learned.map { it.mark }
        if (marks.any { it.role == Role.TAB || it.role == Role.RADIO }) return false
        if (node?.let(look::stateHolder)?.let { look.screen.nodes[it].role } in boxes) return true
        val alike = setOf(TextMatch.SAME, TextMatch.COUNTER, TextMatch.NUMBER)
        fun isOther(now: String?, was: String?): Boolean = now != null && was != null && Compare.texts(Label(now), Label(was)) !in alike
        val turns = marks.any { m ->
            val a = m.after ?: return@any false
            a.checked != null || a.tells || !a.state.isNullOrBlank() || isOther(a.text, m.text) || isOther(a.description, m.description)
        }
        val shows = step.expected.shows
        if (turns || shows.isEmpty()) return turns
        return (on + off).any { hash.line(it) in shows } || look.fixedTexts().any { (_, t) -> otherWay(hash, t).any { it in shows } }
    }

    private val boxes = setOf(Role.SWITCH, Role.CHECKBOX)

    /** As a line of its own. On a button most of these words could mean anything. */
    private val on = Meaning.ON.words.toList() +
        listOf(
            "an", "ein", "aktiv", "aktiviert", "encendido", "activado", "activé", "allumé", "ligado", "ativado",
            "açık", "acceso", "attivo", "włączone", "تشغيل", "开", "开启", "オン", "켜짐",
        )
    private val off = Meaning.OFF.words.toList() +
        listOf(
            "aus", "inaktiv", "deaktiviert", "apagado", "desactivado", "désactivé", "éteint", "desligado", "desativado",
            "kapalı", "spento", "disattivato", "wyłączone", "إيقاف", "关", "关闭", "オフ", "꺼짐",
        )

    /**
     * A sign without a name of its own, and others like it lie in its line. One of them is gone or a new one is between them, so what lies
     * at its place and beside its word may be the next one.
     */
    private fun hasMovedUp(scene: Scene, i: Int): Boolean {
        val mark = scene.mark
        val was = mark.sight?.takeIf { it.signs != null } ?: return false
        // The headline of a bar is taken for the name of a card, and it stands beside every sign of the bar that is the first one.
        if (mark.row?.name != null || mark.role == Role.FIELD || mark.role.hasState) return false
        if (mark.viewId != null && mark.viewId == scene.s.nodes[i].viewId) return false
        return !Signs.haveStayed(scene.look, i, was)
    }

    /**
     * "Start" for the washer and "Start" for the dryer, and nothing but the id told them apart. Today one of them is gone, or this one has
     * another id. So it may be the one that is left.
     */
    private fun isPerhapsTwin(scene: Scene, i: Int): Boolean {
        val mark = scene.mark
        val was = mark.sight?.takeIf { it.twins > 0 } ?: return false
        if (isInOne(mark) || mark.textVaries || scene.text.isEmpty && scene.description.isEmpty) return false
        // A tab stays in its bar, whatever goes from the page.
        if (mark.role == Role.TAB && scene.s.nodes[i].role == Role.TAB) return false
        val id = scene.s.nodes[i].viewId
        if (mark.viewId != null && mark.idIsUnique && id == mark.viewId) {
            // "start_0" is only the first one of the list, whatever stands there today.
            return mark.viewId?.last()?.isDigit() == true && was.near.take(1).none { it in Sights(scene.look, scene.hash).of(i).near }
        }
        // A friend at the top of the page and in the list below it: the two have other ids, and this one has the right one.
        if (mark.viewId != null && id == mark.viewId && mark.doublesFit + CLEARLY_BETTER <= 1) return false
        if (mark.viewId != null && id != null && id != mark.viewId && scene.idTrust >= SAME_IDS) return true
        val sights = Sights(scene.look, scene.hash)
        return sights.twins(i) < was.twins && !isUntouched(was, sights.of(i))
    }

    /**
     * Where it stood, built as it was, and the lines that were nearest to it are still the nearest ones. A line may have come, but none went
     * away from its side. So the one that is gone was the other one.
     */
    private fun isUntouched(was: Sight, now: Sight): Boolean {
        val stayed = now.near.filter { it in was.near }
        return stayed.size >= FEW && stayed == was.near.take(stayed.size) && was.path == now.path && abs(was.x - now.x) < SLACK && abs(was.y - now.y) < SLACK
    }

    private fun isMaybeOtherRow(scene: Scene, i: Int): Boolean {
        val name = scene.mark.row?.name ?: return false
        val (list, row) = scene.look.rowOf(i) ?: return false
        return Compare.onlyByCounter(scene.look.rows(list).firstOrNull { it.node == row }?.name, name)
    }

    /** "Ben (2)", and "Options for Ben" on the small button in the same row. The second Ben would be called "Ben (2)" there as well. */
    private fun saysBareName(look: Look, row: Int, name: String): Boolean {
        val bare = Clean.text(name).takeIf { it == Numbers.withoutCounter(it) && it.isNotEmpty() } ?: return false
        return look.screen.below(row).any { i ->
            look.screen.nodes[i].clickable && look.visible(i) && Clean.text(look.screen.nodes[i].description).let { it != bare && it.endsWith(" $bare") }
        }
    }

    /**
     * "Ben (2)" in the list, and in the show his chat was called only "Ben": here the number counts what is new. Or several others in the list carry
     * one today. Whose chat it is stands above it once it is open, and that is read before anything is written.
     */
    private fun countsNews(scene: Scene, now: String?, shown: String?, title: String?): Boolean {
        if (title == null || !Compare.names(title, shown) || Compare.onlyByCounter(title, Numbers.withoutCounter(Clean.text(title)))) return false
        if (Compare.onlyByCounter(title, shown)) return true
        val others = scene.s.nodes.indices.filter { scene.s.nodes[it].role.holdsRows }.flatMap(scene.look::rows).mapNotNull { it.name }.distinct()
        return others.count { !Compare.names(it, now) && Compare.onlyByCounter(it, Numbers.withoutCounter(Clean.text(it))) } >= 2
    }

    // ---- Pages that were only read in part ------------------------------------------------------------------------

    /**
     * Some pages are too long or too slow to be read to their end, and in the rest a second one could stand. So the best one of
     * those that were read counts only when it proves itself that it is the one.
     */
    private fun isProven(scene: Scene, i: Int): Boolean = !scene.s.cut || scene.inside?.let { it !in scene.unfinished } == true ||
        isNamedInWholeList(scene, i) || isInWholeDialog(scene, i) || isInWholeBar(scene, i)

    private fun isNamedInWholeList(scene: Scene, i: Int): Boolean =
        scene.mark.row?.name != null && scene.look.rowOf(i)?.let { (list, _) -> isWhole(scene, list) } == true

    /** Was this list read to its end? Otherwise somebody else with the same name can come further down. */
    private fun isWhole(scene: Scene, list: Int): Boolean = !scene.s.cut || list !in scene.unfinished

    /** What lies on top is read first. A dialog with the question from the show has nothing in it that nobody knows. */
    private fun isInWholeDialog(scene: Scene, i: Int): Boolean {
        val window = scene.s.nodes[i].window
        return scene.unfinished.none { scene.s.nodes[it].window == window } && scene.mark.question.isNotEmpty() && scene.look.question(window).isNotEmpty()
    }

    /**
     * Only a list has no end, and the button stands outside of it, in a bar that was read completely: the same bar at the same
     * place in the same page. A bare button next to the list doesn't count, one like it may stand below the list.
     */
    private fun isInWholeBar(scene: Scene, i: Int): Boolean {
        val s = scene.s
        val mark = scene.mark
        fun endless(k: Int): Boolean = k in scene.unfinished && (s.nodes[k].scrollable || s.nodes[k].role.holdsRows)
        if (mark.doubles > 0 || mark.row != null || scene.look.rowOf(i) != null || !scene.isKnownPage) return false
        if (scene.unfinished.none(::endless) || s.upwards(i).any(::endless)) return false
        val bar = s.upwards(i).takeWhile { it !in scene.unfinished }.lastOrNull() ?: return false
        return bar != i && mark.path == scene.look.path(i) && farFrom(scene, i) <= config.weakPlace
    }

    /**
     * The words the user knows this button by have to be the ones on it or next to it. Somebody who gets a task from a friend has
     * read "press Refresh" and must not get "Delete chat", whatever else the file says about that button.
     */
    private fun isToldOtherwise(scene: Scene, step: Step, i: Int): Boolean {
        val mark = scene.mark
        if (mark.textVaries || mark.role == Role.FIELD) return false
        val face = scene.look.face(i)
        val own = listOf(face.title, face.text, face.description)
        // By its place only. If it says something by now, nobody has read that yet.
        val told =
            Sentences.wordsOf(mark, step.kind) ?: return face.hasName || mark.viewId == null && mark.scopes.isEmpty() && face.label?.any(Char::isLetter) == true
        // The number is known to be another one, and by everything else it is this button.
        if (scene.onlyCounts && told == mark.text &&
            (scene.description.isEmpty || relation(scene, scene.description, face.descriptionLabel) in alike)
        ) {
            return false
        }
        fun fits(words: List<String?>): Boolean = words.any { Compare.names(told, it) || relation(scene, Label(told), Label(it)) in alike }
        if (fits(own)) return false
        val isOwn = told == mark.title || told == mark.text || told == mark.description
        if (isOwn) return true
        // All switches of the list say "play or pause", as in the show. He knows this one by the name of its row.
        val isSwitch = step.kind == StepKind.SET_SWITCH && scene.s.nodes[i].role.hasState && mark.role.hasState
        if (isSwitch && told == mark.row?.name && saysTheSame(scene, i) && inRowNamed(scene, i, told)) return false
        // What stands next to it only counts for a button that says nothing itself.
        if (face.hasName) return true
        // "200 m" next to a picture is another number every day.
        val isNews = Numbers.isAmount(Label(told).clean) && Numbers.isAmount(face.labelLabel.clean)
        return !isNews && !fits(listOf(face.label)) && !(told == mark.row?.name && inRowNamed(scene, i, told))
    }

    /** The page from the show, and only one thing on it is called like this. Then it may have moved further. */
    private fun isOnlyOneWithName(scene: Scene, step: Step, scored: List<Candidate>): Boolean {
        if (!scene.isKnownPage && !hasLongName(scene, step) || scene.mark.line != null || scene.mark.textVaries || step.values.dateLabel != null) return false
        fun named(i: Int): Boolean {
            val face = scene.look.face(i)
            val isField = scene.mark.role == Role.FIELD
            val mine = listOf(scene.text, scene.description).filterNot {
                it.isEmpty
            }.ifEmpty { if (isField) listOf(scene.hint, scene.label).filterNot { it.isEmpty } else emptyList() }
            val theirs = listOf(face.textLabel, face.descriptionLabel) + if (isField) listOf(face.hintLabel, face.labelLabel) else emptyList()
            return mine.any { a ->
                theirs.any { b ->
                    !b.isEmpty &&
                        relation(scene, a, b).let { it == TextMatch.SAME || scene.isKnownPage && it == TextMatch.COUNTER }
                }
            }
        }
        return named(scored.first().node) && scored.drop(1).none { !sameSpot(scene, it.node, scored.first().node) && named(it.node) }
    }

    /** So many words in a row say what it is on any page. What sends needs more than that. */
    private fun hasLongName(scene: Scene, step: Step): Boolean = !step.once &&
        listOf(scene.text, scene.description).any { Clean.words(it.clean).count { w -> w.any(Char::isLetter) } >= LONG_NAME }

    /** This thing has an id that something else had during the show, and the old id is still on the page. */
    private fun idWandered(scene: Scene, i: Int): Boolean {
        val id = scene.s.nodes[i].viewId ?: return false
        val old = scene.mark.viewId ?: return false
        return id != old && old in scene.look.idCount && scene.hash.of(id) in scene.mark.screen.ids
    }

    /** Written in letters we can't read, or with another number in the name: "3D" and "2D". */
    private fun isForeign(scene: Scene, i: Int): Boolean {
        val face = scene.look.face(i)
        val mine = listOf(scene.text, scene.description).filterNot { it.isEmpty }
        val theirs = listOf(face.textLabel, face.descriptionLabel).filterNot { it.isEmpty }
        val all = mine.flatMap { a -> theirs.map { b -> relation(scene, a, b) } }
        return !sameTitle(scene, face) && all.none { it in alike } && (TextMatch.FOREIGN in all || TextMatch.NUMBER in all)
    }

    /** A mark without any name or id. A high score means little then. */
    private fun isWeak(scene: Scene, best: Candidate): Boolean {
        val m = scene.mark
        val named = !scene.text.isEmpty || !scene.description.isEmpty || m.labelWords.isNotEmpty() || !scene.hint.isEmpty
        if (m.viewId != null && m.idIsUnique && scene.s.nodes[best.node].viewId == m.viewId) return false
        if (m.line != null || m.row?.whole == false && m.row?.name != null) return false
        return !named || best.why.sumOf { it.of } < config.weak
    }

    /**
     * Would something else on the page of the show have been taken for this button? Nothing is as good for finding out as that
     * page itself: every other thing on it is a trap that really exists.
     */
    internal fun withDoubles(look: Look, node: Int, mark: Mark, hash: WordHash): Mark {
        if (look.screen.nodes[node].password) return mark
        val scene = Scene(look, mark, hash)
        val kind = when {
            mark.role == Role.FIELD -> StepKind.TYPE
            look.stateHolder(node) != null -> StepKind.SET_SWITCH
            else -> StepKind.PRESS
        }
        val doubles = doubles(scene, candidates(scene, kind).filter { killedBy(scene, it, null) == null }.map { score(scene, it) }, node)
            .filterNot { isOtherSibling(scene, node, it.node) }
        return mark.copy(doubles = apart(scene, doubles), doublesFit = doubles.maxOfOrNull(::likeness)?.toFloat() ?: 0f)
    }

    /** The others that could be taken for [mine] if they stood where it stands. */
    private fun doubles(scene: Scene, all: List<Candidate>, mine: Int): List<Candidate> = all.filter { c ->
        val there = c.why.sumOf { if (it.sign in WHERE) it.of else min(it.points, it.of) } / c.why.sumOf { it.of }.coerceAtLeast(1.0)
        there >= config.foundByName && !sameSpot(scene, c.node, mine) && !changedItsKindOfName(scene, c.node)
    }

    /**
     * "3 mo" beside "6 mo", and the word "Add folder" beside the round button with the same name. The one with the very name from the show is
     * better in every way, or the other one has an id of its own that it had in the show as well, while ours had none.
     */
    private fun isClearlyOther(scene: Scene, best: Candidate, c: Candidate): Boolean {
        val mark = scene.mark
        if (mark.textVaries || scene.sameScreen < SAME_PAGE || scene.s.cut || scene.text.isEmpty && scene.description.isEmpty) return false
        val id = scene.s.nodes[c.node].viewId
        if (mark.viewId == null && id != null && scene.s.nodes[best.node].viewId == null && scene.hash.of(id) in mark.screen.ids) return true
        fun hasOurName(i: Int) = scene.look.face(i).let {
            it.textLabel.clean == scene.text.clean && it.descriptionLabel.clean == scene.description.clean
        }
        if (!hasOurName(best.node) || hasOurName(c.node)) return false
        return c.why.all { w -> (best.why.firstOrNull { it.sign == w.sign }?.points ?: 0.0) >= w.points }
    }

    /** How well its name, id and kind fit, wherever it stands. */
    private fun likeness(c: Candidate): Double {
        val who = c.why.filter { it.sign !in WHERE }
        return who.sumOf { min(it.points, it.of) } / who.sumOf { it.of }.coerceAtLeast(1.0)
    }

    /** The best one could be one of the look-alikes from the show, and the right one isn't here at all. */
    private fun mayBeDouble(scene: Scene, scored: List<Candidate>): Boolean {
        val mark = scene.mark
        if (mark.doubles == 0 || likeness(scored[0]) >= mark.doublesFit + CLEARLY_BETTER) return false
        // The look-alike was a line in a list that is gone. A bar with tabs stays where it is, and so does each of its tabs.
        if (isSameTab(scene, scored[0])) return false
        // Two fields below each other, and the words between them fit to both. On the very page of the show it is the one at its place.
        if (mark.role == Role.FIELD && mark.row == null && scene.sameScreen >= SAME_PAGE && isAtItsPlace(scored[0]) &&
            scored.drop(1).none(::isAtItsPlace)
        ) {
            return false
        }
        // All of them are here again, and this one is clearly the best.
        return !hasAsMany(scene, scored)
    }

    private fun hasAsMany(scene: Scene, scored: List<Candidate>): Boolean = doubles(scene, scored, scored[0].node).let { all ->
        apart(scene, all) == scene.mark.doubles || apart(scene, all.filterNot { isOtherSibling(scene, scored[0].node, it.node) }) == scene.mark.doubles
    }

    /**
     * "general" and "general-2", "Team" and "Team 2": built alike and side by side. The one alone could be "Team" with two new messages. With the
     * very name from the show beside it, it is another one, wherever the two stand today.
     */
    private fun withoutSiblings(scene: Scene, all: List<Candidate>): List<Candidate> {
        if (scene.mark.textVaries || scene.s.cut) return all
        val own = all.filter { hasVeryName(scene, it.node) }.singleOrNull() ?: return all
        return all.filterNot { isOtherSibling(scene, own.node, it.node) }
    }

    private fun isOtherSibling(scene: Scene, own: Int, other: Int): Boolean {
        val a = scene.s.nodes[own]
        val b = scene.s.nodes[other]
        return own != other && a.parent == b.parent && a.role == b.role && a.viewId == b.viewId && a.clickable == b.clickable && a.window == b.window &&
            abs(a.box.width - b.box.width) * 10 <= a.box.width && abs(a.box.height - b.box.height) * 10 <= a.box.height &&
            hasVeryName(scene, own) && !hasVeryName(scene, other) && scene.look.face(other).hasName
    }

    private fun hasVeryName(scene: Scene, i: Int): Boolean {
        val was = Label(scene.mark.title ?: scene.mark.text ?: scene.mark.description).clean
        return was.any(Char::isLetter) && scene.look.face(i).let { Label(it.title ?: it.text ?: it.description).clean } == was
    }

    private fun isAtItsPlace(c: Candidate): Boolean = c.why.count { (it.sign == "place" || it.sign == "path") && it.points >= it.of * SAME_PLACE } == 2

    private fun isSameTab(scene: Scene, c: Candidate): Boolean = scene.mark.role == Role.TAB && scene.s.nodes[c.node].role == Role.TAB &&
        c.why.any { it.sign == "place" && it.points >= it.of * SAME_PLACE }

    /**
     * Neither the page nor anything around the button changed, and there are as many look-alikes on it as during the show. Then the
     * place says which one.
     */
    private fun isExactlyThere(scene: Scene, scored: List<Candidate>): Boolean =
        scene.sameScreen >= SAME && scored[0].score >= SAME && hasAsMany(scene, scored) &&
            // "Details" next to "10 December" is another one than "Details" next to "17 December".
            scene.mark.beside.let { it == null || it == MarkMaker.beside(scene.look, scored[0].node, scene.hash) }

    /** The right row or card, and in it nothing else that could be meant, neither during the show nor now. */
    private fun isOnlyOneInCard(scene: Scene, scored: List<Candidate>): Boolean =
        isInOne(scene.mark) && scene.mark.doubles == 0 && sameRole(scene.mark.role, scene.s.nodes[scored[0].node].role) &&
            scored.all { it === scored[0] || sameSpot(scene, it.node, scored[0].node) }

    /** How many different places these are. */
    private fun apart(scene: Scene, all: List<Candidate>): Int {
        val out = ArrayList<Int>()
        for (c in all) if (out.none { sameSpot(scene, it, c.node) }) out += c.node
        return out.size
    }

    /**
     * It had a name and has none now, or the other way round. Perhaps the app draws a picture there today, perhaps it is the
     * thing next to it. Only the same id could tell.
     */
    private fun changedItsKindOfName(scene: Scene, i: Int): Boolean {
        val mark = scene.mark
        if (mark.textVaries || mark.role == Role.FIELD || mark.viewId != null && scene.s.nodes[i].viewId == mark.viewId) return false
        val had = !scene.text.isEmpty || !scene.description.isEmpty
        return had != scene.look.face(i).hasName
    }

    /**
     * It is called the same, but it stands somewhere else, next to other things, and there is no id. Then it may be the "Video"
     * of an ad and not the "Video" of the camera.
     */
    private fun isOnlyTheWord(scene: Scene, best: Candidate): Boolean {
        val mark = scene.mark
        if (mark.row != null || mark.line != null || mark.textVaries) return false
        if (mark.viewId != null && scene.s.nodes[best.node].viewId == mark.viewId) return false
        val around = best.why.firstOrNull { it.sign == "neighbours" } ?: return false
        return around.points <= around.of * HALF && farFrom(scene, best.node) > NEAR && !isInLineOfWriting(scene, best.node)
    }

    /**
     * The only text field of the page, or a button beside it. The keyboard moves that line up and down, and above it there is another
     * message every day.
     */
    private fun isInLineOfWriting(scene: Scene, i: Int): Boolean {
        val nodes = scene.s.nodes
        // The bar of a browser is a field as well, and nobody writes to somebody in it.
        val field = nodes.indices.singleOrNull { nodes[it].editable && !SentText.isAddressBar(scene.look, it) && !scene.look.isOfBrowser(it) }
            ?.takeIf { scene.look.visible(it) } ?: return false
        val now = scene.look.place(i)
        val was = scene.mark.place
        val keys = scene.s.keyboard?.box?.top ?: scene.s.height
        return (scene.isKnownPage || isKnownLine(scene, field)) && nodes[i].box.centerY in nodes[field].box.top..nodes[field].box.bottom &&
            abs(was.left - now.left) <= SLACK && abs(was.right - now.right) <= SLACK &&
            (keys - nodes[field].box.bottom).toFloat() / scene.s.height in -SLACK..NEAR_KEYS
    }

    /** There are other messages above it, and all buttons beside the field are the ones from the show. */
    private fun isKnownLine(scene: Scene, field: Int): Boolean {
        val nodes = scene.s.nodes
        val names = nodes.indices.filter {
            it != field && nodes[it].clickable && scene.look.visible(it) && nodes[it].window == nodes[field].window &&
                nodes[it].box.centerY in nodes[field].box.top..nodes[field].box.bottom && !scene.s.isAbove(it, field) && !scene.s.isAbove(field, it)
        }.map { scene.look.face(it).name }
        return names.size >= WORDS && names.all { scene.hash.line(it) in scene.mark.screen.texts }
    }

    /** The only field of the page from the show. It asks for the same, word by word, and stands in the same line above the edge or the keyboard. */
    private fun isSameWriting(scene: Scene, i: Int): Boolean = scene.mark.role == Role.FIELD && !scene.s.cut && scene.mark.doubles == 0 &&
        !scene.hint.isEmpty && scene.hint.clean == scene.look.face(i).hintLabel.clean && scene.look.path(i) == scene.mark.path && isInLineOfWriting(scene, i)

    private fun farFrom(scene: Scene, i: Int): Double {
        val now = scene.look.place(i)
        return hypot(abs(scene.place.centerX - now.centerX).toDouble(), abs(scene.place.centerY - now.centerY).toDouble())
    }

    private fun weakButSure(scene: Scene, best: Candidate): Boolean =
        (
            (scene.sameScreen >= config.weakScreen || isOnlyField(scene, best.node)) && farFrom(scene, best.node) <= config.weakPlace ||
                scene.mark.viewId == null && scene.mark.role == Role.FIELD && isOnlyField(scene, best.node)
            ) && !isUntold(scene, best.node)

    /**
     * An update gave everything new ids, but the page says the same as before, and there is one single text field on it, now and then.
     * What is written in or next to it has to be the same as well, also when that was nothing: a field that asks for something today is another one.
     */
    private fun isOnlyField(scene: Scene, i: Int): Boolean {
        val mark = scene.mark
        if (mark.role != Role.FIELD || mark.doubles != 0 || scene.idTrust >= 0.3 || scene.s.cut) return false
        val said = mark.screen.texts
        val face = scene.look.face(i)
        if (scene.hint.clean != face.hintLabel.clean || scene.label.clean != face.labelLabel.clean ||
            scene.description.clean != face.descriptionLabel.clean
        ) {
            return false
        }
        if (said.size < TEXTS || scene.s.nodes.indices.any { it != i && scene.s.nodes[it].editable }) return false
        return scene.sameTexts >= config.weakScreen && scene.look.path(i) == mark.path || isMovedByKeyboard(scene, i)
    }

    /**
     * The keyboard came or went, and the field of the chat moved with it. It is still the only one, it asks for the same, and it stands as far
     * from the lower edge of the page as before.
     */
    private fun isMovedByKeyboard(scene: Scene, i: Int): Boolean = !scene.hint.isEmpty && isAsFarOut(scene, i) && isAboveKeys(scene, i)

    /**
     * Nothing says what the field or the arrow is, and perhaps an update gave all of it new ids. But it is the chat of the right one, it has one
     * field, and that lies where it did. The arrow is the only thing behind the text that we wrote there, as wide and as far out as in the show.
     */
    private fun isInHisChat(scene: Scene, step: Step, scored: List<Candidate>): Boolean {
        val mark = scene.mark
        val look = scene.look
        val s = scene.s
        val i = scored[0].node
        val person = step.person ?: return false
        if (s.cut || mark.doubles != 0 || mark.row != null || mark.viewId != null && scene.idTrust >= 0.3) return false
        val field = s.nodes.indices.singleOrNull { s.nodes[it].editable && look.visible(it) } ?: return false
        if (!Persons.isChat(look) || !Persons.isFor(look, person) || !isAsFarOut(scene, i) || !isAboveKeys(scene, field)) return false
        val face = look.face(i)
        if (mark.role == Role.FIELD) {
            return i == field && scene.hint.clean == face.hintLabel.clean && scene.label.clean == face.labelLabel.clean &&
                scene.description.clean == face.descriptionLabel.clean
        }
        val text = s.nodes[field].text
        if (step.kind != StepKind.PRESS || !step.once || text.isNullOrBlank() || text == s.nodes[field].hint || face.hasName) return false
        val line = s.nodes[field].box
        fun isBehind(k: Int) = s.nodes[k].box.let { b -> b.centerY in line.top..line.bottom && if (s.rtl) b.right <= line.left else b.left >= line.right }
        val behind = s.nodes.indices.filter { look.visible(it) && look.pressable(it) == it && isBehind(it) }
        return s.nodes[i].role == mark.role && behind.isNotEmpty() && behind.all { sameSpot(scene, it, i) }
    }

    private fun isAsFarOut(scene: Scene, i: Int): Boolean {
        val now = scene.look.place(i)
        return abs(scene.place.left - now.left) <= SLACK && abs(scene.place.right - now.right) <= SLACK
    }

    private fun isAboveKeys(scene: Scene, i: Int): Boolean {
        val keys = scene.s.keyboard?.box?.top ?: scene.s.height
        return (keys - scene.s.nodes[i].box.bottom).toFloat() / scene.s.height in -SLACK..NEAR_KEYS
    }

    /**
     * A button without any name can only be known by its page. When the page of the show told nothing, every page is like it.
     * And in a web page a wide button without a name is one whose name got lost: only little pictures really have none.
     */
    private fun isUntold(scene: Scene, i: Int): Boolean {
        if (!scene.mark.saysNothing || scene.mark.viewId != null) return false
        if (scene.mark.screen.let { it.ids.isEmpty() && it.texts.isEmpty() }) return true
        val box = scene.s.nodes[i].box
        return scene.s.isInWeb(i) && (box.width * 2 > box.height * 3 || box.height * 12 > scene.s.height)
    }

    /** The last checks before a press: usable, in reach, allowed. */
    private fun press(scene: Scene, step: Step, best: Candidate): Answer {
        val look = scene.look
        val n = scene.s.nodes[best.node]
        when (val cover = look.coveredBy(best.node)) {
            Look.Cover.Keyboard -> return Answer.NotHereYet(NotHere.UNDER_KEYBOARD)

            is Look.Cover.Window -> return Answer.InTheWay(popup(look, cover.index, null, scene.hash))

            is Look.Cover.Thing -> if (!wasThere(scene, step, cover.node)) {
                val thing = popup(look, null, cover.node, scene.hash)
                return if (isOfThePage(scene, best.node, cover.node, thing)) Answer.Unsure(listOf(best)) else Answer.InTheWay(thing)
            }

            is Look.Cover.Notice, null -> Unit
        }
        // A dialog that wasn't there during the show blocks the page, also where it doesn't cover the button.
        val above = look.windowsAbove(best.node)
        if (above.size > scene.mark.windowsAbove) return Answer.InTheWay(popup(look, above.last(), null, scene.hash))
        if (!n.enabled) return Answer.NotHereYet(NotHere.DISABLED)
        val rule = Guard.press(look, best.node, enter = step.kind == StepKind.ENTER)
        if (rule != null && (step.kind != StepKind.TYPE || rule == Rule.PASSWORD || rule == Rule.CODE)) return Answer.Forbidden(rule, best.node)
        if (step.kind !=
            StepKind.PICK_DATE
        ) {
            elsewhere(scene, step, best.node)?.let { return Answer.Unsure(listOf(best, Candidate(it, best.score, emptyList())).distinctBy { c -> c.node }) }
        }
        return Answer.Found(best.node, best.score, best.why)
    }

    /** The bar with "Home" and "Tags" floats over the end of the list, as in the show. That is nothing to close: the list only has to move. */
    private fun isOfThePage(scene: Scene, i: Int, cover: Int, thing: PopupInfo): Boolean {
        val s = scene.s
        val isMoving = s.upwards(i).any { it != i && s.nodes[it].scrollable && !s.isAbove(it, cover) }
        return isMoving && thing.print.texts.isNotEmpty() && thing.print.texts.all { it in scene.mark.screen.texts }
    }

    /** The empty frame for a picture lay over these words in the show as well, and the press reached them all the same. */
    private fun wasThere(scene: Scene, step: Step, cover: Int): Boolean {
        val id = scene.s.nodes[cover].viewId ?: return false
        val shown = scene.mark.screen
        if (step.byFinger || scene.hash.of(id) !in shown.ids || shown.ids.size < FEW_IDS || scene.look.face(cover).hasName) return false
        val now = scene.look.print(scene.hash)
        return shown.ids.all { it in now.ids } && now.ids.all { it in shown.ids }
    }

    /**
     * "English, voice 1" and "English, voice 2": the choices are named alike, but every word on one of them is the same as in the show.
     * Only for choices, because what stands below the name of a person is something else every day.
     */
    private fun sameChoice(scene: Scene, rows: List<Row>): Candidate? {
        val m = scene.mark
        if (m.role != Role.RADIO || m.text == null && m.description == null) return null
        val alike = rows.map { pressableIn(scene.look, it.node) }.distinct().filter { i ->
            scene.s.nodes[i].let { it.role == Role.RADIO && it.description == m.description } &&
                scene.look.face(i).let { f -> m.text == f.text || m.text == f.title }
        }
        return alike.singleOrNull()?.let { Candidate(it, 1.0, listOf(Reason("name", 1.0, 1.0))) }
    }

    /**
     * "Dec 21" is no name. When that row has moved, the user may have meant the newest one or just this day. The same goes for a list where every row
     * has its day, when something newer came on top of it.
     * @return the button in the row that stands in the old place now. Null when this can only be the right row, or when it stands where it was.
     */
    private fun elsewhere(scene: Scene, step: Step, node: Int): Int? {
        val row = scene.mark.row ?: return null
        if (row.name == null) return null
        val (list, mine) = scene.look.rowOf(node) ?: return null
        val rows = scene.look.rows(list).filter { it.real && !it.ad }
        val here = rows.firstOrNull { it.node == mine }
        if (here?.position.let { it == null || it == row.position }) return null
        if (!Numbers.isOnlyDay(Clean.text(row.name)) &&
            (step.once || step.person != null || here == null || FirstRows.newerThan(scene.look, list, here, step, scene.hash) == null)
        ) {
            return null
        }
        val there = rows.firstOrNull { it.position == row.position }?.node ?: return node
        if (row.whole) return scene.look.pressable(there) ?: there
        val id = scene.s.nodes[node].viewId
        return scene.s.below(there).firstOrNull { scene.look.visible(it) && scene.s.nodes[it].clickable && scene.s.nodes[it].viewId == id } ?: node
    }

    private fun nothing(scene: Scene): Answer {
        val look = scene.look
        val popup = popupOnTop(scene)
        if (popup != null) return Answer.InTheWay(popup)
        if (scene.sameScreen < config.otherScreen) return Answer.NotHereYet(NotHere.OTHER_SCREEN)
        if (look.screen.keyboard != null) return Answer.NotHereYet(NotHere.UNDER_KEYBOARD)
        return Answer.NotHereYet(NotHere.NOTHING_FITS)
    }

    /** A window that is smaller than the screen, lies on top, and wasn't there during the show. */
    private fun popupOnTop(scene: Scene): PopupInfo? {
        val s = scene.s
        val apps = s.windows.withIndex().filter { (_, w) ->
            w.kind == WindowKind.APP ||
                w.kind == WindowKind.OTHER && !scene.look.isLeftOver(w)
        }
        if (apps.size < 2) return null
        val top = apps.maxBy { it.value.layer }
        val covers = top.value.box.area < s.width.toLong() * s.height * 95 / 100
        if (!covers) return null
        val print = scene.look.print(scene.hash, top.index)
        val known = print.texts.count { it in scene.mark.screen.texts } * 2 >= print.texts.size && print.texts.isNotEmpty()
        return if (known) null else popup(scene.look, top.index, null, scene.hash)
    }

    private fun popup(look: Look, window: Int?, node: Int?, hash: WordHash): PopupInfo {
        val s = look.screen
        val info = window?.let { s.windows[it] }
        val sheet = node?.let { n -> s.upwards(n).takeWhile { s.nodes[it].box.area * 10 < look.area.area * 9 }.lastOrNull() ?: n }
        val print = if (window != null) {
            look.print(hash, window)
        } else {
            val parts = sheet?.let { sequenceOf(it) + s.below(it) }.orEmpty().filter { look.visible(it) }.toList()
            ScreenPrint(
                parts.mapNotNull { s.nodes[it].viewId?.let(hash::of) }.toSet(),
                parts.mapNotNull { hash.line(s.nodes[it].text ?: s.nodes[it].description) }.toSet(),
            )
        }
        val title = info?.title ?: sheet?.let { sh -> (sequenceOf(sh) + s.below(sh)).firstNotNullOfOrNull { s.nodes[it].text?.takeIf(String::isNotBlank) } }
        return PopupInfo(info?.packageName ?: s.packageName, title, print, window, sheet, ofSystem = info?.kind == WindowKind.SYSTEM)
    }

    private fun sameSpot(scene: Scene, a: Int, b: Int): Boolean {
        val s = scene.s
        if (s.isAbove(a, b) ||
            s.isAbove(b, a)
        ) {
            return s.nodes[a].box.intersect(s.nodes[b].box)?.let { it.area * 10 >= max(s.nodes[a].box.area, s.nodes[b].box.area) * 6 } == true
        }
        return s.nodes[a].box == s.nodes[b].box
    }

    // ---- Already done ----------------------------------------------------------------------------------

    private fun alreadyDone(scene: Scene, step: Step): Boolean {
        val look = scene.look
        val mark = scene.mark
        if (step.kind == StepKind.SET_SWITCH) {
            val want = step.values.switchOn ?: return false
            val best = candidates(scene, step.kind).filter { killedBy(scene, it, null) == null }.map { score(scene, it) }.sortedByDescending { it.score }
            val first = best.firstOrNull()?.takeIf { it.score >= config.found } ?: return false
            val second = best.drop(1).firstOrNull { !sameSpot(scene, it.node, first.node) }
            if (second != null && first.score - second.score < config.lead) return false
            // Something lies on top. First that, then this.
            if (look.windowsAbove(first.node).size > mark.windowsAbove || look.coveredBy(first.node) != null) return false
            val holder = look.stateHolder(first.node) ?: return false
            if (!isProven(scene, first.node)) return false
            return look.screen.nodes[holder].checked == want
        }
        val after = mark.after ?: return false
        // What was learned about one episode says nothing about the next.
        if (step.first != null && step.values.byPosition) return false
        if (step.kind == StepKind.PICK_IN_LIST && mark.row?.whole == true) return isRowDone(scene, step, after)
        if (step.kind != StepKind.PRESS && !(step.kind == StepKind.PICK_IN_LIST && mark.row?.whole == false && !step.values.byPosition)) return false
        // Only when the button said something else before. A button that always says the same tells nothing.
        val said = Label(after.text ?: after.description)
        val before = if (after.text != null) scene.text else scene.description
        if (said.isEmpty || before.isEmpty ||
            Compare.texts(said, before).let { it == TextMatch.SAME || it == TextMatch.COUNTER } || onlyCountsOn(said, before)
        ) {
            return isInState(scene, step, after)
        }
        var done = false
        for (i in look.screen.nodes.indices) {
            val n = look.screen.nodes[i]
            if (!look.visible(i) || !n.clickable) continue
            // The same button of other rows says nothing about ours.
            val row = mark.row?.name
            if (row != null && !inRowNamed(scene, i, row) || !inCard(scene, i)) continue
            val inOne = row != null || mark.line != null
            val face = look.face(i)
            val now = if (after.text != null) face.textLabel else face.descriptionLabel
            // The button itself is still there: not done.
            if (if (mark.exact) before.clean == now.clean else Compare.texts(before, now).let { it == TextMatch.SAME || it == TextMatch.COUNTER }) return false
            val sameButton = if (mark.viewId != null && (mark.idIsUnique || inOne)) {
                n.viewId == mark.viewId
            } else if (inOne) {
                abs(scene.place.centerX - look.place(i).centerX) < 0.1 && sameRole(mark.role, n.role)
            } else {
                // Words that weren't anywhere on the page during the show, at about the same place.
                val new = hashOf(scene, after.text ?: after.description).let { it != null && it !in mark.screen.texts }
                place(scene.place, look.place(i)) > (if (new) 0.4 else 0.85) && sameRole(mark.role, n.role)
            }
            // "Working for 0 min" is "Working for 47 min" by now.
            val saysDone = Compare.texts(said, now).let { it == TextMatch.SAME || it == TextMatch.COUNTER || it == TextMatch.NUMBER } ||
                said.bare.isNotEmpty() && said.bare == now.bare
            if (sameButton && saysDone && isProven(scene, i)) done = true
        }
        return done
    }

    /** "Inbox 5" became "Inbox 4" because one of them was read. Tomorrow's "Inbox 7" wasn't opened by that. "Speed 2x" is how it is set. */
    private fun onlyCountsOn(said: Label, before: Label): Boolean = Compare.texts(said, before) == TextMatch.NUMBER && Compare.mayCount(said, before) &&
        said.doses.isEmpty() && before.doses.isEmpty()

    /** "Like" is still called "Like", but its state says "Liked", as it did after the press. */
    private fun isInState(scene: Scene, step: Step, after: AfterPress): Boolean {
        val isLater = scene.mark.role == Role.TAB || step.expected.newScreen
        if (after.state.isNullOrBlank() && (isLater || !after.tells)) return false
        val best = candidates(scene, step.kind).filter { killedBy(scene, it, null) == null }.map { score(scene, it) }.sortedByDescending { it.score }
        val first = best.firstOrNull()?.takeIf { it.score >= config.found } ?: return false
        if (best.drop(1).any { !sameSpot(scene, it.node, first.node) && first.score - it.score < config.lead }) return false
        return isSo(scene, step, after, first.node) && isProven(scene, first.node) && scene.look.coveredBy(first.node) == null
    }

    /** Does more than its name tell how it is? A word or a picture that only went away was perhaps only news. */
    private val AfterPress.tells: Boolean get() = selected != null || came.isNotEmpty()

    /** Every sign from after the press is there again. On a tab or in a menu the press opens something, too: there only its state counts. */
    private fun isSo(scene: Scene, step: Step, after: AfterPress, i: Int): Boolean {
        val now = scene.s.nodes[i]
        val state = after.state?.takeIf(String::isNotBlank)
        if (state != null && Clean.text(now.state) != Clean.text(state)) return false
        if (scene.mark.role == Role.TAB || step.expected.newScreen) return state != null
        if (after.selected != null && now.selected != after.selected) return false
        if (isOnlyMarked(scene, after)) return false
        if (after.came.isEmpty()) return true
        val signs = scene.look.signs(i, scene.hash)
        return signs.containsAll(after.came) && after.went.none { it in signs }
    }

    /**
     * The station of yesterday is still marked, but it doesn't play: in the show the press also started something, the rest of the page said so,
     * and today it doesn't. Either it says "Paused" again, or the mark itself is called "Playing". A tick or "On" is what it is, and a second
     * press would take it away.
     */
    private fun isOnlyMarked(scene: Scene, after: AfterPress): Boolean {
        if (after.cameElsewhere.isEmpty() || after.cameElsewhere.any { it in scene.print.texts }) return false
        return paused.any { scene.hash.of(it).let { h -> h in after.wentElsewhere && h in scene.print.texts } } ||
            playing.any { scene.hash.of(it) in after.came }
    }

    /**
     * The mark is there, but the rest of the page is back to what it said before the press. Perhaps it said "Lamp is on" for a moment only, and
     * perhaps something has stopped since then. Nobody can tell, so he is asked.
     */
    private fun isOnlyPerhaps(scene: Scene, step: Step): Boolean {
        val after = scene.mark.after?.takeIf { it.cameElsewhere.isNotEmpty() } ?: return false
        return step.kind != StepKind.SET_SWITCH && after.cameElsewhere.none { it in scene.print.texts } &&
            after.wentElsewhere.any { it in scene.print.texts }
    }

    private val paused = setOf(
        "paused", "stopped", "not playing", "nothing playing", "nothing is playing", "off air", "на паузе", "пауза", "остановлено", "ничего не играет",
        "не играет", "מושהה", "בהשהיה", "עצור", "לא מתנגן", "на паузі", "зупинено", "en pausa", "en pause", "pausiert", "duraklatıldı", "in pausa",
        "wstrzymano",
    )

    private val playing = setOf(
        "playing", "now playing", "is playing", "on air", "играет", "сейчас играет", "воспроизводится", "в эфире", "מתנגן", "מתנגן עכשיו", "грає",
        "відтворюється",
        "reproduciendo", "en cours de lecture", "wird abgespielt", "wird wiedergegeben", "çalıyor", "in riproduzione", "odtwarzanie",
    )

    /**
     * A tile, a chip or a row with a tick. When the press opened no other page in the show, it changed the row itself, and a second one
     * would change it back.
     */
    private fun isRowDone(scene: Scene, step: Step, after: AfterPress): Boolean {
        if (step.expected.newScreen) return false
        val row = (pickInList(scene, step) as? Answer.Found)?.node
        if (row != null) return after.tells && isSo(scene, step, after, row)
        // "Desk lamp, On" as one text: then the row has another name now.
        val name = scene.mark.row?.name
        if (step.values.byPosition || scene.isOtherPage || !MarkMaker.isSpokenAlike(name, after.description)) return false
        val lists = scene.s.nodes.indices.filter { scene.s.nodes[it].role.holdsRows && scene.look.visible(it) && samePackage(scene, it) }
        val rows = lists.flatMap { l -> scene.look.rows(l).filter { !it.ad } }
        fun named(n: String?) = rows.filter { Clean.text(it.name) == Clean.text(n) }
        return named(name).isEmpty() &&
            named(after.description).singleOrNull()?.let { isProven(scene, it.node) && scene.look.coveredBy(it.node) == null } == true
    }

    private fun hashOf(scene: Scene, text: String?): Long? = scene.hash.line(text)

    // ---- Lists -----------------------------------------------------------------------------------------

    private fun pickInList(scene: Scene, step: Step, title: String? = null, isCounting: Boolean = false): Answer {
        val look = scene.look
        val s = scene.s
        val row =
            scene.mark.row
                ?: return decide(
                    scene,
                    step,
                    candidates(scene, StepKind.PRESS).filter {
                        killedBy(scene, it, null) == null
                    }.map { score(scene, it) }.sortedByDescending { it.score },
                )
        // Anna in the list of calls is no chat with Anna. A press there may call her.
        if (scene.isOtherPage) return popupOnTop(scene)?.let { Answer.InTheWay(it) } ?: Answer.NotHereYet(NotHere.OTHER_SCREEN)
        val lists = s.nodes.indices.filter { s.nodes[it].role.holdsRows && look.visible(it) && samePackage(scene, it) }
        // Some other list on some other page, like the messages inside a chat, says nothing about our list.
        val ours = row.listId == null || lists.any { s.nodes[it].viewId == row.listId }
        if (lists.isNotEmpty() && !scene.isKnownPage &&
            (!ours || row.listId == null)
        ) {
            return nothing(scene).let { if (it is Answer.NotHereYet) Answer.NotHereYet(NotHere.OTHER_SCREEN) else it }
        }
        val list = theList(lists.filter { l -> look.rows(l).isNotEmpty() }, scene, row.listId)
        if (step.values.byPosition) {
            if (list == null) return if (lists.isEmpty()) nothing(scene) else Answer.Unsure(emptyList())
            val oneOfUs = if (look.firstRowIsStrange(list) && row.position == 0) firstLikeShown(scene, list) else null
            if (look.firstRowIsStrange(list) && row.position == 0 && oneOfUs == null) {
                return Answer.Unsure(look.rows(list).filter { it.real }.take(3).map { Candidate(pressableIn(look, it.node), 0.5, emptyList()) })
            }
            if (!isListOf(scene, list) && look.rows(list).filter { it.real }.let { all -> all.isNotEmpty() && all.none { isLikeShown(scene, it.node) } }) {
                return Answer.NotHereYet(NotHere.ROW_NOT_SEEN)
            }
            val wanted = oneOfUs ?: look.rows(list).firstOrNull { it.real && it.position == row.position } ?: return Answer.NotHereYet(NotHere.ROW_NOT_SEEN)
            // A grey box where the row will be in a moment, or "No episodes yet".
            if (scene.mark.pressable && look.isEmptyRow(wanted.node) || row.name != null && wanted.name == null) return Answer.NotHereYet(NotHere.ROW_NOT_SEEN)
            // Nobody said "the first one". It was learned from what he pressed, so any doubt is a question.
            val learned = step.first
            if (learned != null) {
                if (look.isLoading) return Answer.NotHereYet(NotHere.ROW_NOT_SEEN)
                if (isBelowOtherHeadline(scene, wanted.node) || !FirstRows.isSure(look, list, wanted, scene.mark, learned)) return Answer.Unsure(emptyList())
            }
            if (!row.whole) return buttonInRow(scene, step, wanted.node)
            val target = pressableIn(look, wanted.node)
            if (scene.mark.pressable && !s.nodes[target].clickable) return Answer.NotHereYet(NotHere.ROW_NOT_SEEN)
            return press(scene, step, Candidate(target, 1.0, listOf(Reason("position", 1.0, 1.0))))
        }
        if (row.name == null) return Answer.Unsure(emptyList())
        val searched = if (list != null) listOf(list) else lists
        // When no id says that this is the list, the little pictures of the stories at the top are no chats.
        // A shelf in the list is no row itself. It would be called like the first thing on it.
        val all = searched.flatMap { l -> look.rows(l).filter { !it.ad && it.node !in lists && (isListOf(scene, l) || isLikeShown(scene, it.node)) } }
        fun name(r: Row): String? = CalledToday.nameOf(r, row.name)
        val hits = all.filter { Compare.names(name(it), row.name) }.ifEmpty { all.filter { Compare.rows(name(it), row.name) } }
        // The exact name wins over the name with a changed counter.
        val same = hits.filter { Clean.text(name(it)) == Clean.text(row.name) }
        val streak = if (same.isEmpty() && !row.exact) otherNumber(all.map { it to name(it) }, row.name, title, isCounting) else emptyList()
        val named = same.ifEmpty { streak }.ifEmpty { if (row.exact) emptyList() else hits }
        val inCard = if (scene.mark.line == null) named else named.filter { inCard(scene, pressableIn(look, it.node)) }
        // Every room has a "Light". The one below the right headline is it.
        val exact = if (inCard.size < 2 || row.headline == null || row.isTwin) {
            inCard
        } else {
            inCard.filterNot { isBelowOtherHeadline(scene, it.node) }.ifEmpty { inCard }
        }
        // There were two of them, and nothing told them apart. The one that is left may be the other one.
        if (row.isTwin && scene.mark.line == null &&
            exact.size == 1
        ) {
            return Answer.Unsure(listOf(Candidate(pressableIn(look, exact[0].node), 0.6, emptyList())))
        }
        // The right name with another number in front: bus 18 instead of bus 5 to the same place.
        if (exact.size == 1 && !sameLead(scene, exact[0])) return Answer.Unsure(listOf(Candidate(pressableIn(look, exact[0].node), 0.6, emptyList())))
        // One friend stands below two headlines, and in the show a press on one of them marked both. What the page says after the press proves it.
        if (exact.size > 1 && !s.cut && SameFriend.isTwice(look, scene.mark, exact, scene.hash)) return press(scene, step, sameFriend(scene, exact))
        if (exact.size > 1 && !s.cut) sameChoice(scene, exact)?.let { return press(scene, step, it) }
        fun isUnsureName(now: String?) = if (streak.isEmpty()) {
            Compare.onlyByCounter(now, row.name) && !countsNews(scene, now, row.name, title) && !saysBareName(look, exact[0].node, row.name.orEmpty())
        } else {
            !isCounting &&
                !CalledToday.isSameButNumber(now, row.name, title)
        }
        // In a list that is put in order by hand the line above a row is only another row, and it changes with every one that is carried.
        val isSorted = scene.carries && !scene.mark.pressable
        if (exact.size == 1 && (isUnsureName(name(exact[0])) || !isSorted && isBelowOtherHeadline(scene, exact[0].node))) {
            return Answer.Unsure(listOf(Candidate(pressableIn(look, exact[0].node), 0.6, emptyList())))
        }
        val isWhole = searched.all { isWhole(scene, it) }
        return when {
            exact.size == 1 && isWhole -> press(scene, step, Candidate(pressableIn(look, exact[0].node), 1.0, listOf(Reason("name", 1.0, 1.0))))
            exact.isNotEmpty() -> Answer.Unsure(exact.take(3).map { Candidate(pressableIn(look, it.node), 0.6, emptyList()) })
            lists.isEmpty() -> looseRow(scene, step, row.name.orEmpty())
            else -> popupOnTop(scene)?.let { Answer.InTheWay(it) } ?: Answer.NotHereYet(NotHere.ROW_NOT_SEEN)
        }
    }

    /**
     * "Anna 🔥45" is "Anna 🔥46" today. Everybody who would be called the same without that number: when it is more than one, or when the
     * number is gone, he has to say who it is.
     */
    private fun otherNumber(all: List<Pair<Row, String?>>, was: String?, title: String?, isCounting: Boolean): List<Row> {
        val bare = CalledToday.withoutStreak(was)
        return all.filter { (_, now) ->
            CalledToday.isSameButNumber(now, was, title) || isCounting && CalledToday.isOnlyOtherNumber(now, was) || bare != null && Clean.text(now) == bare
        }.map { it.first }
    }

    /**
     * "Anna 2" is nowhere in the list, but "Anna 3" is. That is somebody else, or Anna one day later. Only when the whole list was
     * searched for "Anna 2" is it worth a question.
     */
    fun withOtherNumber(look: Look, step: Step): List<Int> {
        val row = step.mark?.row?.takeIf { it.whole && !it.exact && step.kind == StepKind.PICK_IN_LIST && !step.values.byPosition } ?: return emptyList()
        return look.screen.nodes.indices.filter { look.screen.nodes[it].role.holdsRows && look.visible(it) }.flatMap(look::rows)
            .filter { it.real && !it.ad && CalledToday.isOnlyOtherNumber(it.name, row.name) }.map { pressableIn(look, it.node) }.take(3)
    }

    /** "Archived" stood above the first chat in the show as well, with an id of its own. Then the first row like the one from the show is meant. */
    private fun firstLikeShown(scene: Scene, list: Int): Row? {
        val id = scene.mark.viewId?.takeIf { scene.mark.row?.whole == true } ?: return null
        val rows = scene.look.rows(list).filter { it.real }
        fun idOf(r: Row) = scene.s.nodes[r.node].viewId
        val first = rows.firstOrNull { idOf(it) == id } ?: return null
        val wasThere = idOf(rows[0])?.let { scene.hash.of(it) in scene.mark.screen.ids } == true
        return first.takeIf { wasThere && it !== rows[0] && rows.drop(1).all { r -> idOf(r) == id } }
    }

    /** The one below the headline of the show, if it is there. */
    @JvmName("sameFriendOf")
    private fun sameFriend(scene: Scene, all: List<Row>): Candidate {
        val (list, _) = checkNotNull(scene.look.rowOf(all[0].node))
        val row =
            all.firstOrNull { r -> scene.hash.line(SameFriend.partOf(scene.look, list, r.node)).let { it != null && it == scene.mark.row?.headline } } ?: all[0]
        return Candidate(pressableIn(scene.look, row.node), 1.0, listOf(Reason("name", 1.0, 1.0)))
    }

    /** The list from the show, by its id. */
    private fun isListOf(scene: Scene, list: Int): Boolean = scene.mark.row?.listId.let { it != null && scene.s.nodes[list].viewId == it }

    /** Built like the row that was pressed in the show, or what can be pressed in it is. */
    private fun isLikeShown(scene: Scene, row: Int): Boolean =
        RowShape.fits(scene.look, scene.place, row) || RowShape.fits(scene.look, scene.place, pressableIn(scene.look, row))

    /** "The first one in the list", and in it the button from the show. Whose row it was then doesn't matter. */
    private fun buttonInRow(scene: Scene, step: Step, row: Int): Answer {
        val anyRow = Scene(scene.look, scene.mark.copy(row = null, line = null), scene.hash, inside = row, passed = scene.passed, isPassword = scene.isPassword)
        val fits = candidates(anyRow, StepKind.PRESS).filter { (it == row || scene.s.isAbove(row, it)) && killedBy(anyRow, it, null) == null }
        return decide(anyRow, step, fits.map { score(anyRow, it) }.sortedByDescending { it.score })
    }

    /** Built with another toolkit, a list may not say that it is one. Then only one exact name counts. */
    private fun looseRow(scene: Scene, step: Step, name: String): Answer {
        val look = scene.look
        val hits = scene.s.nodes.indices.filter {
            look.visible(it) && samePackage(scene, it) && !scene.s.nodes[it].editable &&
                Clean.text(scene.s.nodes[it].text) == Clean.text(name)
        }
            .map { look.pressable(it) ?: it }.distinct().filter { RowShape.fits(look, scene.place, it) }
        // The same name as a heading means that we are already inside, not in the list.
        return if (hits.size == 1 &&
            scene.s.nodes[hits[0]].clickable
        ) {
            val only = Candidate(hits[0], 0.9, listOf(Reason("name", 1.0, 1.0)))
            // The same word may stand on the page once more.
            if (scene.s.cut) Answer.Unsure(listOf(only)) else press(scene, step, only)
        } else if (hits.size >
            1
        ) {
            Answer.Unsure(hits.take(3).map { Candidate(it, 0.6, emptyList()) })
        } else {
            nothing(scene)
        }
    }

    private companion object {
        private val placeSigns = setOf("path", "place")
        private val placed = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.TYPE)

        /** Surely another one, and nobody should be asked if he means it. */
        private val neverMeant = setOf(Kill.OPPOSITE_WORDS, Kill.OTHER_NUMBER, Kill.OTHER_QUESTION, Kill.IN_AN_AD, Kill.NOT_THE_DATE)

        /** With fewer words than this many pages look the same. */
        private const val WHOLE_PAGE = 5

        private val movable = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.SET_SWITCH, StepKind.PICK_IN_LIST)

        /** With fewer ids than this a page can't be told from another one. */
        private const val FEW_IDS = 4

        /** More than this share of what stood around the button has to be there again. */
        const val HALF = 0.5

        /** Words with letters in them. */
        private const val LONG_NAME = 4

        /** If so many lines were around a button and hardly any of them is left, the phone speaks another language now. */
        const val WORDS = 2

        /** More words than this are a text and no line that says how something stands. */
        const val LONG_LINE = 8

        /** A page with fewer lines than this says little about itself. */
        const val TEXTS = 3
        const val FEW = 4

        /** A quarter of the screen: further than a banner or a new line pushes a button. */
        const val NEAR = 0.25

        const val SURELY_COUNTING = 3
        const val SLACK = 0.03f

        /** A bar at the top or at the bottom is this much of the page. */
        const val BAR = 0.15f

        /** The same spot, up to the rounding. */
        const val VERY_SPOT = 0.006f

        /** The line for writing stands right above the keyboard, or at the very bottom. */
        const val NEAR_KEYS = 0.12f

        /** As good as no change at all. */
        const val SAME = 0.95

        /** So much better than any look-alike has to be what the app presses without a second proof. */
        const val CLEARLY_BETTER = 0.05

        /** So many ids from the show are still here: the app didn't rename them. */
        const val SAME_IDS = 0.6

        /** The signs that say where something stands. All others say who it is. */
        val WHERE = setOf("neighbours", "path", "place")

        /** A tab that stands this well where it stood is the same one. */
        private const val SAME_PAGE = 0.95
        private const val SAME_PLACE = 0.95
    }

    private fun samePackage(scene: Scene, i: Int): Boolean =
        scene.s.windows.getOrNull(scene.s.nodes[i].window)?.packageName.let { it == null || it == scene.mark.packageName }

    private fun theList(lists: List<Int>, scene: Scene, id: String?): Int? {
        if (lists.size <= 1) return lists.firstOrNull()
        if (id != null) lists.singleOrNull { scene.s.nodes[it].viewId == id }?.let { return it }
        // Lists inside lists: the inner ones are shorter. Take the one that covers the old place.
        val x = scene.s.width * scene.place.centerX
        val covering = lists.filter { l -> scene.s.nodes[l].box.let { x.toInt() in it.left..it.right } }
        return covering.maxByOrNull { scene.s.nodes[it].box.area }.takeIf { covering.size == 1 }
    }

    /** What to press for a row: the row itself, or the one big pressable thing inside. */
    private fun pressableIn(look: Look, row: Int): Int {
        val nodes = look.screen.nodes
        if (nodes[row].clickable) return row
        val inside = look.screen.below(row).filter { nodes[it].clickable && nodes[it].visible }.maxByOrNull { nodes[it].box.area }
        if (inside != null && nodes[inside].box.area * 2 > nodes[row].box.area) return inside
        val name = look.rowName(row)
        return name?.let { look.pressable(it) }?.takeIf { it == row || look.screen.isAbove(row, it) } ?: row
    }
}
