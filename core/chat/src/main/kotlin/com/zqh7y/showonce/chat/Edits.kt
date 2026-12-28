package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.YourTurnReason

/**
 * Changes to a task after it was shown. Every function leaves the old task alone and returns the
 * changed one, or null when it can't be done. A task with other steps has to show again that it works.
 */
object Edits {
    /** The steps stay as they are, so what the task has proven still counts. */
    fun rename(t: Task, name: String): Task? = name.trim().takeIf { it.isNotEmpty() }?.let { t.copy(name = it) }

    // ---- One step ---------------------------------------------------------------------------------------------------

    fun answer(t: Task, stepId: String, a: Answer, now: Long): Task? {
        val s = t.steps.firstOrNull { it.id == stepId } ?: return null
        val v = s.values
        return when (a) {
            // Without a text there is nothing to type. It has to be asked for first, see [text].
            Answer.SAME_TEXT -> if (s.kind == StepKind.TYPE && v.text != null) t.having(s.copy(values = v.copy(askText = false)), now) else null

            Answer.ASK_TEXT -> if (s.kind == StepKind.TYPE && s.doer == Doer.APP) {
                t.having(s.copy(values = v.copy(askText = true, text = null)), now, withoutOwnTexts(t, stepId))
            } else {
                null
            }

            Answer.THIS_ROW -> row(t, s, byPosition = false, now)

            Answer.FIRST_ROW -> row(t, s, byPosition = true, now)

            Answer.SWITCH_ON -> switch(t, s, on = true, now)

            Answer.SWITCH_OFF -> switch(t, s, on = false, now)

            Answer.FLIP -> switch(t, s, on = null, now)

            // The day of the show is only known as long as nobody chose "always today".
            Answer.THIS_DATE -> t.takeIf { s.kind == StepKind.PICK_DATE && v.date != null }

            Answer.TODAY -> if (s.kind == StepKind.PICK_DATE) t.having(s.copy(values = v.copy(date = null)), now) else null

            // What only the page says about paying is asked about once more after the next run.
            Answer.APP_PRESSES -> if (canGiveBack(s)) {
                t.having(s.copy(doer = Doer.APP, values = v.copy(yourTurn = null), doubt = s.doubt?.copy(asked = false)), now)
            } else {
                null
            }

            Answer.USER_PRESSES -> if (canLeaveToUser(s)) t.having(leftToUser(s), now) else null

            Answer.COSTS -> doubted(t, stepId) { it.his().copy(doubt = it.doubt?.copy(asked = false)) }

            Answer.COSTS_NOTHING -> doubted(t, stepId) { d ->
                val known = d.doubt ?: Doubt()
                val mine = if (canGiveBack(d)) d.copy(doer = Doer.APP, values = d.values.copy(yourTurn = null)) else d
                mine.copy(doubt = Doubt(fine = known.fine + known.open))
            }
        }
    }

    /** One question is about all of them. The task still does the same, so nothing has to be tried again. */
    private fun doubted(t: Task, stepId: String, how: (Step) -> Step): Task? {
        val all = Questions.doubted(t).map { it.id }
        if (stepId !in all) return null
        return t.copy(steps = t.steps.map { if (it.id in all) how(it) else it })
    }

    private fun Step.his(): Step = if (doer == Doer.USER) this else leftToUser(this)

    /**
     * What may pay or delete is his until he says something else. An older question about it that nobody answered is over.
     * @param ids of the steps he is asked about now
     */
    fun doubts(t: Task, ids: Set<String>, asked: Set<String>): Task =
        t.copy(steps = t.steps.map { s -> (if (s.id in ids) s.his() else s).copy(doubt = s.doubt?.copy(asked = s.id in asked)) })

    /** Only what has a button can be the user's turn. Opening an app or going back can't be waited for. */
    fun canLeaveToUser(s: Step): Boolean = s.doer == Doer.APP && !s.sometimes && s.kind in withButton

    /** What the user took over himself. Paying, passwords and the like always stay his. */
    fun canGiveBack(s: Step): Boolean = s.doer == Doer.USER && s.values.yourTurn == YourTurnReason.CHOSEN && s.kind != StepKind.YOUR_TURN

    private fun leftToUser(s: Step): Step = s.copy(doer = Doer.USER, values = s.values.copy(yourTurn = YourTurnReason.CHOSEN))

    /** Types this from now on, for everybody. */
    fun text(t: Task, stepId: String, text: String, now: Long): Task? {
        val s = t.steps.firstOrNull { it.id == stepId && it.kind == StepKind.TYPE && it.doer == Doer.APP } ?: return null
        if (text.isBlank()) return null
        return t.having(s.copy(values = s.values.copy(text = text, askText = false)), now, withoutOwnTexts(t, stepId))
    }

    private fun withoutOwnTexts(t: Task, stepId: String): List<StepGroup> =
        t.groups.map { g -> g.copy(members = g.members.map { it.copy(texts = it.texts - stepId) }) }

    private fun switch(t: Task, s: Step, on: Boolean?, now: Long): Task? =
        if (s.kind == StepKind.SET_SWITCH) t.having(s.copy(values = s.values.copy(switchOn = on)), now) else null

    /** "Whatever is first in the list", or always this one. */
    private fun row(t: Task, s: Step, byPosition: Boolean, now: Long): Task? {
        val row = s.mark?.row
        // In a group every person has a row of his own.
        if (s.kind != StepKind.PICK_IN_LIST || row == null || s.group != null) return null
        if (s.values.byPosition == byPosition && s.first == null) return t
        val at = t.steps.indexOf(s)
        val pick = s.copy(
            values = s.values.copy(byPosition = byPosition),
            first = null,
            mark = if (byPosition) s.mark?.copy(row = row.copy(position = 0)) else s.mark,
        )
        return t.having(t.steps.take(at) + pick + goingTo(if (byPosition) Step.THE_ROW else row.name, t.steps.drop(at + 1)), now = now)
    }

    /** Somebody else is opened now. What is typed and sent there is for that one. */
    private fun goingTo(whom: String?, steps: List<Step>): List<Step> {
        val until = steps.indexOfFirst { it.leadsAway }.let { if (it < 0) steps.size else it }
        return steps.mapIndexed { i, s -> if (i < until && s.person != null) s.copy(person = whom) else s }
    }

    // ---- Less -------------------------------------------------------------------------------------------------------

    /** Without the way into an app or to a person, the steps after it would stand in front of nothing. */
    fun canRemove(t: Task, stepId: String): Boolean {
        val i = t.steps.indexOfFirst { it.id == stepId }
        val s = t.steps.getOrNull(i) ?: return false
        val next = t.steps.drop(i + 1).filterNot { it.sometimes }
        return when (s.kind) {
            StepKind.OPEN_APP -> next.isEmpty() || next[0].kind == StepKind.OPEN_APP || next[0].kind == StepKind.HOME
            StepKind.PICK_IN_LIST -> s.group == null && next.takeWhile { !it.leadsAway }.none { it.person != null }
            else -> s.group == null || !s.isMoving
        }
    }

    /** Null also when nothing would be left to do. Then the whole task can be deleted. */
    fun remove(t: Task, stepId: String, now: Long): Task? {
        if (!canRemove(t, stepId)) return null
        val s = t.steps.first { it.id == stepId }
        val left = t.steps.filter { it.id != stepId }
        val inGroup = left.filter { it.group != null && it.group == s.group }
        // Only opening people and going back again isn't a task.
        val steps = if (inGroup.none { it.kind != StepKind.PICK_IN_LIST && !it.isMoving }) left - inGroup.toSet() else left
        return if (doesNothing(steps)) null else t.having(steps, now = now)
    }

    /** Null also when this was the only person and nothing else is left to do. */
    fun removePerson(t: Task, groupId: String, name: String, now: Long): Task? {
        val g = t.groups.firstOrNull { it.id == groupId } ?: return null
        val left = g.members.filterNot { it.name == name }
        if (left.size == g.members.size) return null
        // It would be for somebody whose chat isn't open any more.
        val others = if (g.members.last().name == name) t.steps - onlyForTheLast(t, groupId).toSet() else t.steps
        val steps = if (left.isEmpty()) others.filter { it.group != groupId } else others
        if (doesNothing(steps)) return null
        return t.having(steps, t.groups.map { if (it.id == groupId) it.copy(members = left) else it }, now)
    }

    private fun doesNothing(steps: List<Step>): Boolean = steps.all { it.isMoving || it.sometimes }

    // ---- More -------------------------------------------------------------------------------------------------------

    /**
     * As [Groups.group], but a group never begins in the middle of what is done for somebody. If the first person got
     * something more than the others, "send, back, open the next, write" repeats too, and taking one person out of that
     * would leave half a message to two others.
     */
    fun grouped(steps: List<Step>): Pair<List<Step>, List<StepGroup>> {
        for (k in listOf(0) + steps.indices.filter { steps[it].kind == StepKind.PICK_IN_LIST }) {
            val (some, groups) = Groups.group(steps.drop(k))
            if (groups.isEmpty()) break
            val starts = groups.map { g -> steps.indexOfFirst { it.id == some.first { s -> s.group == g.id }.id } }
            if (starts.none { steps[it].kind != StepKind.PICK_IN_LIST && isInside(steps.take(it)) }) return steps.take(k) + some to groups
        }
        return steps to emptyList()
    }

    /** Is the page of a row still open behind these steps? */
    private fun isInside(steps: List<Step>): Boolean = steps.lastOrNull { it.isMoving || it.expected.newScreen }?.kind == StepKind.PICK_IN_LIST

    /**
     * Puts newly shown steps behind the step [after], or at the end. One more person for a group joins the group.
     *
     * @param shown one after the other, not grouped yet.
     * @param walked so many steps of the task the app did itself before the user began to show. Whatever he showed once
     * more on the way from there to the place isn't new.
     */
    fun insert(t: Task, after: String?, shown: List<Step>, walked: Int, now: Long): Task? {
        val place = if (after == null) t.steps.size else behind(t, after) ?: return null
        val way = Way(t, walked, place)
        val new = way.openAgain(way.leaveOut(shown) { old, own -> isSame(old, own) && likeTheOthers(old, own).values.text == old.values.text })
        if (new.isEmpty()) return null
        // Nobody else is opened while there still is something to do in this chat.
        if (new.any { it.leadsAway }) endOfChat(t, place)?.let { return insert(t, it, shown, walked, now) }
        val groups = if (after == null) t.groups else t.groups.filter { g -> t.steps[place - 1].group == g.id }
        addPeople(t, groups, new, now)?.let { more -> return more.takeIf { it !== t } }
        makeGroup(t, place, new, now)?.let { return it }
        val told = way.back(new.first()) + belongingTo(way.person, new)
        val (steps, more) = own(t, told + toTheRest(t, place, told))
        return t.having(t.steps.take(place) + steps + t.steps.drop(place), t.groups + more, now)
    }

    /**
     * Puts newly shown steps in the place of a wrong one.
     * @param there a run ended right there, so its page was open when the user began to show.
     */
    fun replace(t: Task, stepId: String, shown: List<Step>, walked: Int, now: Long, there: Boolean = false): Task? {
        val place = t.steps.indexOfFirst { it.id == stepId }
        val old = t.steps.getOrNull(place) ?: return null
        val way = Way(t, walked, place)
        // In a group it doesn't matter with whom the user shows it.
        val left = way.leaveOut(shown) { was, own -> isSame(was, own, anyRow = was.group != null, anybody = was.group != null) }
        val all = if (old.group == null) way.openAgain(left) else left
        // Whatever he does for the next friends, the step is the same for all of them.
        val new = withoutTheRest(t, place, if (old.group == null) all else all.takeWhile { !it.isMoving })
        if (new.isEmpty()) return null
        if (old.group != null) return replaceInGroup(t, old, new, now)
        val back = if (there && !way.wasWalked) emptyList() else way.back(new.first())
        val (steps, groups) = own(t, back + belongingTo(old.person ?: way.person, keep(old, new)))
        // Whoever is open now gets what comes after it.
        val door = new.lastOrNull { it.leadsAway }
        val whom = when {
            door == null -> way.person.takeIf { old.leadsAway }
            door.kind == StepKind.PICK_IN_LIST -> all.drop(all.indexOf(door) + 1).firstNotNullOfOrNull { it.person } ?: door.mark?.row?.name
            else -> null
        }
        val rest = t.steps.drop(place + 1).let { if (whom == null) it else goingTo(whom, it) }
        return t.having(t.steps.take(place) + steps + rest, t.groups + groups, now)
    }

    /** The same new button for everybody. Another row for one person can't be shown for all of them. */
    private fun replaceInGroup(t: Task, old: Step, new: List<Step>, now: Long): Task? {
        val who = t.groups.firstOrNull { it.id == old.group }?.let { g -> Groups.whoIn(g, t.steps.filter { it.group == g.id }) }
        // A sticker out of a grid is a row as well, but it is pressed in the chat.
        if (old.id == who?.id || new.any { it.kind == StepKind.PICK_IN_LIST && it.person == null || it.isMoving }) return null
        val told = keep(old, new)
        // His show has the name of whoever was open. Everybody has his own.
        val own = fresh(t, told)
        val shared = own.map { it.copy(group = old.group, between = old.between, person = null, mark = it.mark?.copy(heading = null)) }
        val ids = own.filterIndexed { i, s -> s.person != null || needsName(told, i) }.map { it.id }
        val at = t.steps.indexOf(old)
        val groups = t.groups.map { g ->
            if (g.id != old.group) return@map g
            g.copy(
                members = g.members.map { m ->
                    val name = m.people[old.id] ?: m.people.values.firstOrNull() ?: m.name
                    m.copy(people = m.people + ids.associateWith { name })
                },
            )
        }
        return t.having(t.steps.take(at) + shared + t.steps.drop(at + 1), groups, now)
    }

    /**
     * What was pressed only once must not be pressed twice now, even if the new button doesn't say what it does. And
     * what the user does himself stays his.
     */
    private fun keep(old: Step, new: List<Step>): List<Step> {
        val once = old.once && new.none { it.once }
        val mine = canGiveBack(old)
        val press = new.indexOfLast { it.kind in withButton && it.kind != StepKind.TYPE }
        val last = new.indexOfLast { it.kind in withButton }
        return new.mapIndexed { i, s ->
            val same = if (i == press) s.copy(once = s.once || once) else s
            if (i == last && mine) leftToUser(same) else same
        }
    }

    /** One or more new people for a group that does exactly these steps. Whoever is in it already isn't added again. */
    private fun addPeople(t: Task, to: List<StepGroup>, new: List<Step>, now: Long): Task? {
        var groups = to
        var rest = new.dropWhile { it.isMoving }
        while (rest.isNotEmpty()) {
            var size = 0
            for (g in groups) {
                val core = core(t.steps.filter { it.group == g.id })
                if (core.isEmpty() || rest.size < core.size) continue
                val own = core.zip(rest, ::likeTheOthers)
                val more = Groups.join(t.copy(groups = listOf(g)), own)?.groups?.single()?.let { inOrder(t, it) } ?: g.takeIf { isIn(g, core, own) } ?: continue
                groups = groups.map { if (it.id == g.id) more else it }
                size = core.size
                break
            }
            if (size == 0) return null
            rest = rest.drop(size).dropWhile { it.isMoving }
        }
        return t.having(t.steps, t.groups.map { g -> groups.firstOrNull { it.id == g.id } ?: g }, now)
    }

    /** If something more is done for the last person behind the group, that one has to stay the last. */
    private fun inOrder(t: Task, g: StepGroup): StepGroup {
        if (onlyForTheLast(t, g.id).isEmpty()) return g
        val (others, two) = g.members.dropLast(2) to g.members.takeLast(2)
        return g.copy(members = others + two.reversed())
    }

    /** Steps behind a group that are done in the chat with its last person. */
    private fun onlyForTheLast(t: Task, groupId: String): List<Step> {
        val end = t.steps.indexOfLast { it.group == groupId } + 1
        val here = t.steps.drop(end).takeWhile { !it.leadsAway }
        return here.take(here.indexOfLast { it.person != null } + 1)
    }

    /** The same person, and nothing else is written to him. */
    private fun isIn(g: StepGroup, core: List<Step>, own: List<Step>): Boolean {
        val name = own.getOrNull(core.indexOf(Groups.whoIn(g, core)))?.mark?.row?.name
        return core.zip(own).all { (s, o) -> Groups.alike(s, o) } && g.members.any { m ->
            Compare.names(m.name, name) && core.zip(own).all { (s, o) -> (m.texts[s.id] ?: s.values.text) == o.values.text }
        }
    }

    /** Until now it was one person, now there are more: "For Anna and Ben". */
    private fun makeGroup(t: Task, place: Int, new: List<Step>, now: Long): Task? {
        if (t.groups.isNotEmpty() || place != t.steps.size) return null
        val at = t.steps.indexOfLast { it.opensRow && !it.values.byPosition }
        if (at < 0) return null
        val part = t.steps.drop(at).filterNot { it.sometimes }
        val core = core(part)
        if (core.any { it.isMoving }) return null
        val people = ArrayList<List<Step>>()
        var rest = new.dropWhile { it.isMoving }
        while (rest.isNotEmpty()) {
            if (rest.size < core.size) return null
            people += core.zip(rest, ::likeTheOthers)
            rest = rest.drop(core.size).dropWhile { it.isMoving }
        }
        if (people.isEmpty()) return null
        // The list has to come back before the next one can be opened.
        val back = part.drop(core.size).ifEmpty { wayBack(core, people[0].first(), t.steps) }
        val all = people.fold(core) { out, p -> out + back + p }
        val before = t.steps.take(at) + t.steps.drop(at).filter { it.sometimes }
        val (steps, groups) = grouped(fresh(t, all, keep = core.size))
        val fits = groups.singleOrNull()?.members?.size == people.size + 1 && steps.all { it.group != null }
        return if (fits) t.having(before + steps, groups, now) else null
    }

    /** The steps for one person without opening the app before and going back behind. */
    private fun core(steps: List<Step>): List<Step> = steps.dropWhile { it.kind == StepKind.OPEN_APP }.dropLastWhile { it.onlyLeaves }

    /** Whatever the user decided about the steps of the others counts for the new one too. */
    private fun likeTheOthers(theirs: Step, own: Step): Step {
        if (theirs.kind != own.kind || own.doer == Doer.USER) return own
        val v = theirs.values
        return own.copy(
            doer = theirs.doer,
            once = theirs.once || own.once,
            values = own.values.copy(
                askText = v.askText,
                text = if (v.askText) null else own.values.text,
                switchOn = v.switchOn,
                date = v.date,
                yourTurn = v.yourTurn,
                byPosition = v.byPosition,
            ),
        )
    }

    // ---- The way to the place ---------------------------------------------------------------------------------------

    /** The steps between the page where the user began to show and the place the new ones are for. */
    private class Way(t: Task, walked: Int, place: Int) {
        private val all = t.steps
        private val begin = walked.coerceIn(0, place)

        /** Behind a group, the chat with the last person is open. */
        private val steps = t.flat.associate { it.step.id to it.step }.let { last -> t.steps.take(place).map { last[it.id] ?: it } }

        /** Behind these steps the first new one was shown. */
        private var passed = steps.take(begin).filterNot { it.between }
        var rest = steps.drop(begin).filterNot { it.between }
            private set
        private val leftOut = ArrayList<Step>()

        /** The user went a part of the way himself. */
        val wasWalked: Boolean get() = leftOut.isNotEmpty()

        /** Whose chat was open then? */
        val person: String? get() {
            val i = passed.indexOfLast { it.leadsAway }
            val s = passed.getOrNull(i) ?: return null
            return when {
                s.kind != StepKind.PICK_IN_LIST -> null
                s.values.byPosition -> Step.THE_ROW
                else -> passed.drop(i + 1).firstNotNullOfOrNull { it.person } ?: s.mark?.row?.name
            }
        }

        private val app: Step? get() = passed.lastOrNull { it.kind == StepKind.OPEN_APP }

        /**
         * A show in the middle begins with the app that is already open, and often the user walks a bit first. That isn't
         * new.
         */
        fun leaveOut(shown: List<Step>, isSame: (Step, Step) -> Boolean): List<Step> {
            var new = shown.dropWhile { it.kind == StepKind.HOME }
            if (new.firstOrNull()?.let { it.kind == StepKind.OPEN_APP && it.values.appPackage == app?.values?.appPackage } == true) new = new.drop(1)
            while (new.isNotEmpty()) {
                val k = rest.indexOfFirst { isSame(it, new.first()) }
                if (k < 0) break
                passed = passed + rest.take(k + 1)
                rest = rest.drop(k + 1)
                leftOut += new.first()
                new = new.drop(1)
            }
            return new
        }

        /**
         * By the time a run gets to the place, the pages on the way may be closed again, and in a group somebody else may
         * be the last one tomorrow. Then opening them is new after all. Nothing is written or sent a second time.
         */
        fun openAgain(new: List<Step>): List<Step> {
            val isOpen = rest.none { it.leadsAway } && passed.lastOrNull { it.leadsAway }?.group == null
            if (new.isEmpty() || leftOut.isEmpty() || isOpen) return new
            passed = steps.take(begin).filterNot { it.between }
            rest = steps.drop(begin).filterNot { it.between }
            return leftOut.filter { it.opensPage && !it.once } + new
        }

        /** The user showed [first] on a page that a run has left behind by then. This brings it back. */
        fun back(first: Step): List<Step> {
            val here = rest.takeWhile { it.kind != StepKind.OPEN_APP && it.kind != StepKind.HOME }
            val open = app?.takeIf { here.size < rest.size && appOf(rest) != it.values.appPackage }
            return listOfNotNull(open) + wayBack(here, first, all)
        }
    }

    /**
     * The user showed the wrong step again and then went on with the ones behind it. They are there already. Or he left
     * the page at the end, though it is still needed.
     */
    private fun withoutTheRest(t: Task, place: Int, shown: List<Step>): List<Step> {
        val behind = t.steps.drop(place + 1).filterNot { it.sometimes }

        // The step before it may have opened somebody else.
        fun isThere(some: List<Step>) = some.size <= behind.size && some.zip(behind).all { (n, old) -> isSame(old, n, anybody = true) }
        for (k in 1 until shown.size) {
            val new = shown.take(k)
            val tail = shown.drop(k)
            val rest = tail.dropLastWhile { it.isMoving }
            if (isThere(tail) || rest.size < tail.size && isThere(rest) && isOn(new, t.steps[place], behind.firstOrNull())) return new
        }
        return shown
    }

    /** Is the page still open behind these steps on which the next one is done? They are done instead of the [old] one. */
    private fun isOn(steps: List<Step>, old: Step, next: Step?): Boolean {
        val page = steps.lastOrNull { it.expected.newScreen }?.expected?.screen ?: old.mark?.screen
        return steps.any { !it.isMoving } && looksLike(page, next?.mark?.screen)
    }

    /** @param anyRow it may open another row. @param anybody it may be typed or sent to somebody else. */
    private fun isSame(old: Step, new: Step, anyRow: Boolean = false, anybody: Boolean = false): Boolean {
        if (!Groups.alike(old, likeTheOthers(old, new))) return false
        if (old.kind == StepKind.PICK_IN_LIST) return anyRow || Compare.names(old.mark?.row?.name, new.mark?.row?.name)
        return anybody || old.person == null || new.person == null || old.person == Step.THE_ROW || Compare.names(old.person, new.person)
    }

    /**
     * That many times back from the page behind [passed] to the one [first] is on.
     * @param all the task. Whoever left a page like this with an arrow does it with the same arrow here.
     */
    private fun wayBack(passed: List<Step>, first: Step, all: List<Step>): List<Step> {
        if (passed.any { it.kind == StepKind.OPEN_APP || it.kind == StepKind.HOME }) return emptyList()
        val opened = passed.filter { it.opensPage }
        if (looksLike(opened.lastOrNull()?.expected?.screen, first.mark?.screen)) return emptyList()
        val deep = opened.size - passed.count { it.onlyLeaves && !it.between }
        val arrows = all.filter { it.kind == StepKind.PRESS && it.onlyLeaves }
        return opened.takeLast(deep.coerceAtLeast(0)).asReversed().map { o ->
            val arrow = arrows.lastOrNull { looksLike(it.mark?.screen, o.expected.screen) }
            arrow?.copy(id = "", group = null, between = false, person = null) ?: Step("", StepKind.BACK)
        }
    }

    private fun looksLike(a: ScreenPrint?, b: ScreenPrint?): Boolean {
        if (a == null || b == null) return false
        val same = a.ids.intersect(b.ids).size + a.texts.intersect(b.texts).size
        return same * 2 >= a.ids.union(b.ids).size + a.texts.union(b.texts).size
    }

    /** The steps behind the new ones go on where they always did. */
    private fun toTheRest(t: Task, place: Int, told: List<Step>): List<Step> {
        val next = t.steps.drop(place).firstOrNull { !it.sometimes } ?: return emptyList()
        if (next.kind == StepKind.OPEN_APP || next.kind == StepKind.HOME) return emptyList()
        val before = t.steps.take(place)
        val app = appOf(before)
        if (appOf(told).let { it == null || it == app }) return wayBack(told, next, t.steps)
        // Another app is in front now. The old one still is where it was.
        return before.filter { it.kind == StepKind.OPEN_APP && it.values.appPackage == app }.takeLast(1)
    }

    /** The app these steps end in. */
    private fun appOf(steps: List<Step>): String? = steps.asReversed().firstNotNullOfOrNull { it.mark?.packageName ?: it.values.appPackage }

    /** What is typed or sent before the user opened somebody else goes to [person]. */
    private fun belongingTo(person: String?, new: List<Step>): List<Step> {
        if (person == null) return new
        val until = new.indexOfFirst { it.leadsAway }.let { if (it < 0) new.size else it }
        // The show only knows whose row was pressed, not that it is always the first one.
        return new.mapIndexed { i, s ->
            if (i < until && (if (s.person == null) needsName(new, i) else person == Step.THE_ROW)) s.copy(person = person) else s
        }
    }

    /**
     * Typed or sent, and the show didn't say to whom. But where it knew the name a moment before, this page has none on it: the bar for a
     * message that was held, for example.
     */
    private fun needsName(new: List<Step>, i: Int): Boolean =
        new[i].let { it.kind == StepKind.TYPE || it.kind == StepKind.ENTER || it.once && new.take(i).none { s -> s.person != null } }

    // ---- Places and numbers -----------------------------------------------------------------------------------------

    /** The place behind this step, but never in the middle of a group. */
    internal fun behind(t: Task, stepId: String): Int? {
        val i = t.steps.indexOfFirst { it.id == stepId }
        val g = t.steps.getOrNull(i)?.group ?: return if (i < 0) null else i + 1
        return t.steps.indexOfLast { it.group == g } + 1
    }

    /** The last step that is still for whoever is open at this place, or null when nothing more is typed or sent there. */
    private fun endOfChat(t: Task, place: Int): String? {
        val until = (place until t.steps.size).firstOrNull { t.steps[it].leadsAway } ?: t.steps.size
        return t.steps.subList(place, until).lastOrNull { it.person != null && it.group == null }?.id
    }

    /** New numbers for new steps, and groups where the same is done for several people. */
    private fun own(t: Task, new: List<Step>): Pair<List<Step>, List<StepGroup>> {
        val (steps, groups) = grouped(fresh(t, new))
        val first = nextNumber(t.groups.map { it.id })
        val ids = groups.mapIndexed { i, g -> g.id to "g${first + i}" }.toMap()
        return steps.map { s -> s.group?.let { s.copy(group = ids[it]) } ?: s } to groups.map { it.copy(id = ids.getValue(it.id)) }
    }

    /** @param keep so many steps at the beginning have their numbers already. */
    private fun fresh(t: Task, new: List<Step>, keep: Int = 0): List<Step> {
        val first = nextNumber(t.steps.map { it.id })
        return new.mapIndexed { i, s -> if (i < keep) s else s.copy(id = "s${first + i - keep}") }
    }

    private fun nextNumber(ids: List<String>): Int = (ids.mapNotNull { it.drop(1).toIntOrNull() }.maxOrNull() ?: 0) + 1

    private fun Task.having(step: Step, now: Long, newGroups: List<StepGroup> = groups): Task =
        having(steps.map { if (it.id == step.id) step else it }, newGroups, now)

    /** The same task when nothing is different. */
    private fun Task.having(new: List<Step>, newGroups: List<StepGroup> = groups, now: Long): Task {
        val used = newGroups.filter { g -> new.any { it.group == g.id } }.map { g -> g.copy(members = g.members.map { it.only(new) }) }
        if (new == steps && used == groups) return this
        return copy(steps = new, groups = used, changed = now, state = if (state == TaskState.DRAFT) state else TaskState.UNTESTED)
    }

    /** Forgets what belonged to steps that are gone. */
    private fun Member.only(steps: List<Step>): Member {
        val ids = steps.mapTo(HashSet()) { it.id }
        return copy(
            marks = marks.filterKeys { it in ids },
            learned = learned.filterKeys { it in ids },
            texts = texts.filterKeys { it in ids },
            people = people.filterKeys { it in ids },
        )
    }

    private val withButton = setOf(
        StepKind.PRESS,
        StepKind.HOLD,
        StepKind.SET_SWITCH,
        StepKind.TYPE,
        StepKind.ENTER,
        StepKind.PICK_IN_LIST,
        StepKind.PICK_DATE,
    )
}
