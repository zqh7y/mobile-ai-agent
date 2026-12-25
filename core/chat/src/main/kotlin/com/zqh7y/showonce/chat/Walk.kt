package com.zqh7y.showonce.chat

import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task

/**
 * How far the app goes by itself before the user shows something in the middle of a task. On the way there it
 * never sends, posts, calls or deletes anything: whoever adds a sixth friend doesn't want the others to hear from him again.
 *
 * @property from the first step it does, counted as in [com.zqh7y.showonce.brain.run.RunRequest.from].
 * @property until the first one it doesn't do any more. The same as [from] when there is nothing to do.
 * @property walked so many of [Task.steps] are behind it then.
 * @property isWhole it really gets to the place. Otherwise the user goes the rest of the way himself.
 */
internal class Walk private constructor(val from: Int, val until: Int, val walked: Int, val isWhole: Boolean) {
    companion object {
        /** @param place in front of this one of [Task.steps]. */
        fun to(t: Task, place: Int): Walk {
            // A group is done for one after the other, so there is only one way into it: from its beginning.
            val group = t.steps.getOrNull(place)?.group?.takeIf { g -> t.steps.getOrNull(place - 1)?.group == g }
            val goal = if (group == null) place else t.steps.indexOfFirst { it.group == group }
            val before = t.steps.take(goal).mapTo(HashSet()) { it.id }
            val steps = t.counted.map { it.step }.takeWhile { it.id in before }
            val stop = steps.indices.firstOrNull { !isHarmless(t, steps, it) } ?: return Walk(0, steps.size, goal, isWhole = goal == place)
            return Walk(0, stop, t.steps.indexOfFirst { it.id == steps[stop].id }, isWhole = false)
        }

        /** Right after a run ended at this place the page is still open. Then it's enough to bring the app to the front. */
        fun backTo(t: Task, place: Int): Walk? {
            val at = t.counted.indexOfFirst { it.step.id == t.steps[place].id }
            val open = t.counted.take(at.coerceAtLeast(0)).indexOfLast { it.step.kind == StepKind.OPEN_APP }
            if (open < 0) return null
            val opens = t.counted[open].step.id
            return Walk(open, open + 1, t.steps.indexOfFirst { it.id == opens } + 1, isWhole = true)
        }

        private fun isHarmless(t: Task, steps: List<Step>, i: Int): Boolean {
            val s = steps[i]
            if (s.once || s.group != null) return false
            // A password he types, and then it goes on. Paying isn't something to do on the way.
            if (s.doer == Doer.USER) return s.values.yourTurn in typedByUser
            if (s.kind == StepKind.TYPE && s.values.askText) return false
            // Half a message would be left behind in somebody's chat.
            return !t.warnBeforeRun || s.kind != StepKind.TYPE && s.person == null && !steps.opensSomebody(i) && !t.steps.opensSomebody(t.steps.indexOf(s))
        }
    }
}
