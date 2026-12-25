package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task

/** A run that ended too early after something went out goes on where it was, and nobody gets anything twice. */
internal object GoingOn {
    /**
     * Where to begin. Another app is in front by now, so it goes back to the last step that opens something, but never
     * behind a step that would do something a second time.
     */
    fun from(t: Task, u: Unfinished): Int {
        val steps = t.counted
        val sent = u.wish.sent
        val served = served(steps, sent)

        // Whoever got everything is left out by the run itself, so a group always begins with the first one. Somebody who
        // wasn't in the list gets a second chance like that.
        fun begin(i: Int): Int = steps.getOrNull(i)?.step?.group?.let { g -> steps.indexOfFirst { it.step.group == g } } ?: i
        val at = (begin(u.at.coerceIn(0, steps.size)) until steps.size).firstOrNull { !isLeftOut(steps[it], sent, served) } ?: return steps.size
        val group = steps[at].step.group
        val end = begin(at)
        val whom = steps[at].step.person?.takeIf { group == null && it != Step.THE_ROW }
        val near = way(steps, end) { isWay(it.step) }
        // The first message went out and the second one didn't. That chat has to be opened again, too.
        val far = way(steps, end) { isWay(it.step) || whom != null && it.step.person == whom && it.key in sent }
        val from = door(steps, near, end) ?: door(steps, far, end) ?: near
        // Going back from the page that is in front now leads nowhere.
        return (from until steps.size).firstOrNull { !steps[it].step.onlyLeaves } ?: steps.size
    }

    /** The first of the steps in front of [end] that can all be done once more. */
    private fun way(steps: List<FlatStep>, end: Int, canRepeat: (FlatStep) -> Boolean): Int = end - steps.subList(0, end).takeLastWhile(canRepeat).size

    private fun door(steps: List<FlatStep>, begin: Int, end: Int): Int? = listOf(StepKind.OPEN_APP, StepKind.PICK_IN_LIST)
        .firstNotNullOfOrNull { kind -> (begin until end).lastOrNull { steps[it].step.kind == kind } }

    /** Doing it once more changes nothing: it only opens something, or writes the same text again. */
    private fun isWay(s: Step): Boolean = !s.once && s.group == null && s.doer == Doer.APP && when (s.kind) {
        StepKind.OPEN_APP, StepKind.TYPE -> true
        StepKind.PRESS, StepKind.PICK_IN_LIST -> s.opensPage
        else -> false
    }

    /** How many tokens the rest costs. */
    fun cost(t: Task, wish: RunWish): Int = left(t, wish.from, wish.sent).count { it.step.doer == Doer.APP }

    /** Everybody got everything. What is missing only leads back to where it began. */
    fun isOver(t: Task, u: Unfinished): Boolean = left(t, from(t, u), u.wish.sent).none { !it.step.isMoving }

    /** What a run that begins at [from] still does. */
    private fun left(t: Task, from: Int, sent: Set<String>): List<FlatStep> {
        val steps = t.counted
        val served = served(steps, sent)
        return steps.drop(from).filterNot { isLeftOut(it, sent, served) }
    }

    /** Whoever got everything already is left out completely, as in the run itself. */
    private fun served(steps: List<FlatStep>, sent: Set<String>): Set<Pair<String?, Int?>> =
        steps.filter { it.member != null && it.step.once }.groupBy { it.step.group to it.member }.filterValues { all -> all.all { it.key in sent } }.keys

    private fun isLeftOut(f: FlatStep, sent: Set<String>, served: Set<Pair<String?, Int?>>): Boolean = f.key in sent || (f.step.group to f.member) in served

    /**
     * The task was changed in the meantime. Friends may have moved up in their group, and a task for one person may be one
     * for two now. What went out still belongs to the same people: whoever got something with a step that was replaced
     * doesn't get it a second time with the new one. There may be nothing left to do now, but it still was today.
     *
     * @param hand what the user has just done himself. He may have sent something that was a part of the task before, too.
     */
    fun after(old: Task, new: Task, u: Unfinished, hand: ByHand = ByHand(emptyList())): Unfinished {
        val before = old.counted
        val after = new.counted
        val keys = after.associate { who(new, it) to it.key }

        // The first one of a new group is the person the task was for until now.
        fun now(f: FlatStep): String? = keys[who(old, f)] ?: "${f.step.id}/0".takeIf { k -> f.member == null && after.any { it.key == k } }
        val was = before.mapNotNull(::now).toSet()
        val gone = before.filter { it.key in u.wish.sent }
        val sent = gone.mapNotNull(::now).toHashSet()
        val open = gone.filter { it.key in u.unsure }
        val unsure = open.mapNotNull(::now).toHashSet()
        val replaced = gone.filter { now(it) == null }.groupingBy { old.nameOf(it) }.eachCount()
        val goingOut = Outgoing.of(after)
        val own = ArrayList(hand.sent)
        fun isDoneByHand(o: Outgoing): Boolean = own.indexOfFirst(o::isLike).let { i -> i >= 0 && own.removeAt(i) != null }
        for ((name, all) in after.filter { it.step.once && it.key !in was }.groupBy { new.nameOf(it) }) {
            val people = hand.people
            val isDone = people == null || name == null && people.isNotEmpty() || people.any { Compare.names(it, name) }
            val withOldOne = all.take(replaced[name] ?: 0).map { it.key }
            val those = if (isDone) all.map { it.key } else withOldOne
            sent += those
            if (isDone) goingOut.filter { it.key in those }.forEach(::isDoneByHand)
            if (isDone && people != null) continue
            if (open.any { old.nameOf(it) == name }) unsure += withOldOne
            // One of them got it by hand, and nobody knows who.
            if (name != null) unsure += those - withOldOne.toSet()
        }
        for (o in goingOut.filter { it.key !in sent || it.key in unsure }.filter(::isDoneByHand)) {
            sent += o.key
            unsure -= o.key
        }
        val done = before.take(u.at).mapNotNull(::now).toSet()
        return u.copy(wish = u.wish.copy(sent = sent), at = after.indexOfLast { it.key in done } + 1, unsure = unsure)
    }

    /** A step by its number, and in a group also by the person. Two friends may have the same name. */
    private fun who(t: Task, f: FlatStep): Triple<String, String?, Int> {
        val n = f.member ?: return Triple(f.step.id, null, 0)
        val all = t.groups.first { it.id == f.step.group }.members
        return Triple(f.step.id, all[n].name, all.take(n).count { it.name == all[n].name })
    }
}
