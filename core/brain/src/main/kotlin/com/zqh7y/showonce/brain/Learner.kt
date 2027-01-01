package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.LearnedMark
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task

/** Makes a task better with every answer, and takes the last answer back if it was wrong. */
object Learner {
    /** Does any mark of this step know that there were two with this name? */
    internal val Step.isTwin: Boolean get() = mark?.row?.isTwin == true || learned.any { it.mark.row?.isTwin == true }

    /** The user showed the right button for this step. */
    fun learn(task: Task, at: FlatStep, shown: Mark, now: Long): Task {
        val old = at.step.mark
        // What was noticed about the page belongs to the step, whichever button does it.
        val same = shown.copy(
            filled = old?.filled,
            checks = old?.checks,
            chips = old?.chips,
            chosen = old?.chosen,
            // That there are two of them belongs to the person, also on a day when only one is in view.
            row = shown.row?.let { r -> r.copy(isTwin = r.isTwin || at.step.isTwin) },
        )
        val isAnywhere = isUnderAnyName(at.step, shown)
        val mark = (if (saysNothing(old, shown)) same.copy(textVaries = true) else same).let { if (isAnywhere) it.copy(heading = null) else it }
            .let { if (isUnderAnyLines(at.step, shown)) it.copy(screen = it.screen.copy(texts = emptySet())) else it }
        val free = if (isAnywhere && at.step.person != null) step(task, at) { it.copy(person = null) } else task
        return change(free, at) { list ->
            val known = list.filterNot { it.mark == mark }
            // At most three. The one that was useful the longest time ago goes first.
            val kept = known.sortedByDescending { maxOf(it.lastUsed, it.learnedAt) }.take(Step.MAX_LEARNED - 1)
            known.filter { it in kept } + LearnedMark(mark, learnedAt = now)
        }
    }

    /**
     * The very same button on a page that is called something else again: the page of an episode, or of the day. Then the name of the page
     * says nothing. Where it counted as a person, he has to show it under two other names. What sends always wants the right one.
     */
    private fun isUnderAnyName(s: Step, shown: Mark): Boolean {
        val main = s.mark ?: return false
        if (s.once || main.heading == null || shown.heading == null || s.person != null && s.group != null) return false
        if (main.viewId != shown.viewId || main.role != shown.role || Compare.texts(main.name, shown.name) != TextMatch.SAME) return false
        val others = (s.learned.mapNotNull { it.mark.heading } + shown.heading).filter { it != main.heading }.distinct().size
        return others >= if (s.person == null) 1 else 2
    }

    /**
     * "Done" under other lines once more: a workout, a word of the day. After he has shown it under two others, the lines say nothing.
     * "OK" and "Yes" stay a question, because what they say yes to is another thing each time. And never for what sends.
     */
    private fun isUnderAnyLines(s: Step, shown: Mark): Boolean {
        if (s.once ||
            Label(shown.name).reading.let {
                it.rest.isNotEmpty() || it.meanings.isEmpty() || it.meanings.any { m -> m != Meaning.DONE && m != Meaning.NEXT }
            }
        ) {
            return false
        }
        fun isSame(m: Mark) = m.viewId == shown.viewId && m.role == shown.role && Compare.texts(m.name, shown.name) == TextMatch.SAME
        return s.mark?.let(::isSame) == true && s.learned.any { isSame(it.mark) && it.mark.screen.texts != shown.screen.texts }
    }

    /**
     * The same button, but another text each time, like a greeting with a name. Then its text says nothing. Real words
     * for buttons ("Start", "Stop") always say something.
     */
    private fun saysNothing(main: Mark?, shown: Mark): Boolean {
        if (main?.viewId == null || main.viewId != shown.viewId || !main.idIsUnique || !shown.idIsUnique || main.role != shown.role) return false
        // The 18th instead of the 17th: that is another day, and no other name for the same one.
        if (main.exact || shown.exact) return false
        val was = Label(main.text ?: main.description)
        val now = Label(shown.text ?: shown.description)
        if (was.isEmpty || now.isEmpty || Compare.texts(was, now) == TextMatch.OPPOSITE) return false
        return was.reading.meanings.isEmpty() && now.reading.meanings.isEmpty()
    }

    /**
     * A step was found by a learned mark ([learned] is its number) or by the main one (null). A learned mark that works
     * three times in a row becomes the main one.
     */
    fun worked(task: Task, at: FlatStep, learned: Int?, now: Long): Task {
        val list = at.step.learned
        if (list.isEmpty() || learned != null && learned !in list.indices) return task
        if (learned == null) {
            if (list.all { it.worked == 0 }) return task
            return change(task, at) { l -> l.map { it.copy(worked = 0) } }
        }
        val used = list[learned].let { l -> l.copy(mark = l.mark.copy(row = l.mark.row?.let { it.copy(isTwin = it.isTwin || at.step.isTwin) })) }.copy(
            worked =
            list[learned].worked + 1,
            lastUsed = now,
        )
        val old = at.step.mark
        if (used.worked < IN_A_ROW || old == null) {
            return change(task, at) { l -> l.mapIndexed { i, m -> if (i == learned) used else m.copy(worked = 0) } }
        }
        val rest = list.filterIndexed { i, _ -> i != learned }.map { it.copy(worked = 0) }
        return changeMark(task, at, used.mark, rest + LearnedMark(old, learnedAt = 0, lastUsed = now))
    }

    /** Something popped up and the user pressed it away. From now on the app does it when it pops up again. */
    fun popup(task: Task, before: FlatStep, step: Step, now: Long): Task {
        val at = task.steps.indexOfFirst { it.id == before.step.id }.coerceAtLeast(0)
        // Never into the middle of a group: the group would fall apart.
        val group = task.steps.getOrNull(at)?.group
        val place = if (group == null) at else task.steps.indexOfFirst { it.group == group }
        val new = step.copy(sometimes = true, learnedAt = now, group = null)
        return task.copy(steps = task.steps.take(place) + new + task.steps.drop(place), changed = now)
    }

    /** This button only listens to a finger. */
    fun needsFinger(task: Task, at: FlatStep): Task = step(task, at) { it.copy(byFinger = true) }

    /** He pressed "OK" himself while something else was chosen than in the show. */
    fun agreed(task: Task, at: FlatStep, chosen: Set<Long>): Task = step(task, at) { s ->
        s.copy(mark = s.mark?.let { m -> m.copy(chosen = m.chosen?.let { it.take(1) + (it.drop(1) + listOf(chosen)).takeLast(MOST_CHOSEN) }) })
    }

    /**
     * The user said that it worked, although what came in the show didn't come. From now on any change will do. And when he says it once
     * more, without any change, then nothing has to be seen at all.
     */
    fun showsLess(task: Task, at: FlatStep): Task {
        val s = at.step
        // What may go out has to be seen, if it was seen in the show.
        if (s.once) return if (s.expected.newScreen || s.expected.anyChange) task else step(task, at) { it.copy(expected = it.expected.copy(silent = true)) }
        val isPlain = !s.expected.newScreen && (s.mark?.after == null && s.learned.all { it.mark.after == null })
        val calm = step(task, at) { it.copy(expected = it.expected.copy(newScreen = false, anyChange = !isPlain, screen = null, title = null)) }
        if (isPlain) return calm
        return changeMark(calm, at, s.mark?.copy(after = null), s.learned.map { it.copy(mark = it.mark.copy(after = null)) })
    }

    /** The chat behind this row said nothing about whose it is. From now on the list is looked through before it is opened. */
    fun looksFirst(task: Task, at: FlatStep, now: Boolean = true): Task = mark(task, at) { m -> m.copy(row = m.row?.copy(looksFirst = now)) }

    /** He wants it once more, though it stands there already. Perhaps it stands there every day. */
    fun staysThere(task: Task, at: FlatStep): Task = mark(task, at) { it.copy(came = null) }

    /** Something else stood at the top of the page, and he said that it is the right place all the same. */
    fun samePlace(task: Task, at: FlatStep, lines: Set<Long>): Task = mark(task, at) { m -> m.copy(screen = m.screen.copy(texts = m.screen.texts + lines)) }

    private fun mark(task: Task, at: FlatStep, how: (Mark) -> Mark): Task {
        val old = task.flat.firstOrNull { it.key == at.key }?.step ?: return task
        return changeMark(task, at, how(old.mark ?: return task), old.learned)
    }

    /** The page speaks of something new that only the user can judge. He is asked about it after the run. */
    fun doubts(task: Task, at: FlatStep, signs: Set<Long>): Task = step(task, at) { s ->
        val known = s.doubt ?: Doubt()
        if (known.open.containsAll(signs)) s else s.copy(doubt = known.copy(open = known.open + signs, asked = false))
    }

    private fun step(task: Task, at: FlatStep, how: (Step) -> Step): Task = task.copy(steps = task.steps.map { if (it.id == at.step.id) how(it) else it })

    /**
     * What [undoLast] would take back: the step, with the button that was learned for it as its mark and the time of that in
     * [Step.learnedAt]. Null when nothing was learned.
     */
    fun last(task: Task): Step? {
        fun marks(s: Step, learned: List<LearnedMark>?) = learned.orEmpty().map { s.copy(mark = it.mark, learnedAt = it.learnedAt) }
        val marks = task.steps.flatMap { s -> marks(s, s.learned) + task.groups.flatMap { g -> g.members.flatMap { marks(s, it.learned[s.id]) } } }
        val firsts = task.steps.mapNotNull { s -> s.first?.takeIf { it.since > 0 }?.let { s.copy(learnedAt = it.since) } }
        return (task.steps.filter { it.sometimes } + marks + firsts).filter { it.learnedAt > 0 }.maxByOrNull { it.learnedAt }
    }

    /** Takes back the last learned thing. Null when nothing was learned. */
    fun undoLast(task: Task, now: Long): Task? {
        val step = last(task) ?: return null
        val last = step.learnedAt
        if (step.sometimes) return task.copy(steps = task.steps.filterNot { it.sometimes && it.learnedAt == last }, changed = now)
        fun List<LearnedMark>.without() = filterNot { it.learnedAt == last }
        return task.copy(
            steps = task.steps.map { s ->
                val left = s.learned.without()
                // That press was perhaps one of those that told "the first one".
                if (s.first?.since == last) {
                    s.copy(learned = left, first = null, values = s.values.copy(byPosition = false))
                } else {
                    s.copy(learned = left, first = s.first.takeIf { left.size == s.learned.size })
                }
            },
            groups = task.groups.map { g -> g.copy(members = g.members.map { m -> m.copy(learned = m.learned.mapValues { (_, l) -> l.without() }) }) },
            changed = now,
        )
    }

    // ---- Where it is kept: with the step, or with the person for rows of a group --------------------------------------

    private fun change(task: Task, at: FlatStep, how: (List<LearnedMark>) -> List<LearnedMark>): Task = changeMark(task, at, null, how(at.step.learned))

    private fun changeMark(task: Task, at: FlatStep, main: Mark?, learned: List<LearnedMark>): Task {
        val id = at.step.id
        val member = at.member
        val group = at.step.group
        val ofPerson = member != null && task.groups.any { g -> g.id == group && g.members.getOrNull(member)?.marks?.containsKey(id) == true }
        if (!ofPerson) {
            return task.copy(steps = task.steps.map { if (it.id == id) it.copy(mark = main ?: it.mark, learned = learned) else it })
        }
        return task.copy(
            groups = task.groups.map { g ->
                if (g.id != group) return@map g
                g.copy(
                    members = g.members.mapIndexed { i, m ->
                        if (i != member) return@mapIndexed m
                        m.copy(marks = if (main == null) m.marks else m.marks + (id to main), learned = m.learned + (id to learned))
                    },
                )
            },
        )
    }

    private const val IN_A_ROW = 3
    private const val MOST_CHOSEN = 4
}
