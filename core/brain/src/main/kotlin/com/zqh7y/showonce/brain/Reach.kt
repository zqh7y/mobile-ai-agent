package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/**
 * Who gets what a task does. A page or a row that belongs to somebody makes every press on it go out to him, unless it surely only opens,
 * chooses, goes back or switches something. Most of it was seen in the show: a row, the page behind it with his name on top, and whether
 * a press led anywhere. So nobody has to know what a button for a wave, a heart or a check-in is called.
 */
internal class Reach private constructor(
    /** The steps with the name of the one they belong to. */
    val steps: List<FlatStep>,
    /** Which steps go out to somebody. */
    val out: BooleanArray,
    /** The step that opened the page of the one this step is about, or -1. */
    val opener: IntArray,
    /** Which presses send something to all who were ticked right before. */
    val toTicked: BooleanArray,
) {
    /** It is pressed beside somebody's name, and no page of him comes before it. */
    fun isInRow(i: Int): Boolean =
        opener[i] < 0 && steps[i].step.mark.let { m -> m != null && (m.row?.name != null && m.row?.whole == false || m.row == null && m.line != null) }

    companion object {
        fun of(flat: List<FlatStep>, hash: WordHash): Reach {
            val known = People.hashes(hash)
            val steps = written(flat, hash).toMutableList()
            val out = BooleanArray(flat.size)
            val opener = IntArray(flat.size) { -1 }
            val toTicked = BooleanArray(flat.size)
            var pick = -1
            for (i in flat.indices) {
                val f = steps[i]
                var s = f.step
                val m = s.mark
                if (s.sometimes) continue
                if (s.kind in leaving || s.onlyLeaves) {
                    opener[i] = pick
                    pick = -1
                    continue
                }
                // "End call" has the word "call" in it, and nobody is called with it.
                if (s.once && flat.getOrNull(i - 1)?.step?.let(::isCall) == true && !reachesMore(s)) {
                    s = s.copy(once = false, person = null)
                    steps[i] = f.copy(step = s)
                    continue
                }
                // Whatever it is called: what is hung up on the next page was a call.
                if (!s.once && isHungUp(flat, i)) s = s.copy(once = true)
                // "Ara" is to look for something, and to call somebody. Nobody writes into a field right after a call.
                if (s.once && opensSearch(flat, i)) s = s.copy(once = false, person = null)
                // "Add a comment" only opened the page on which it is written and sent.
                val opensField = s.once && opensWriting(flat, i)
                if (opensField) s = s.copy(once = false, person = null)
                val isPeople = m != null && People.isList(m, known)
                // "Book club" opened a chat, and "Chats" stood above the button of Anna's row. Neither says what the press does or for whom.
                if (m?.row?.name != null && pick < 0) {
                    if (s.once && m.row?.whole == true && s.expected.newScreen && opensChatOf(flat, i)) s = s.copy(once = false)
                    if (s.person != null && s.person != Step.THE_ROW && isPeople && s.person != m.row?.name &&
                        hash.line(s.person) in known
                    ) {
                        s = s.copy(person = null)
                    }
                }
                if (pick >= 0 && (isNextRow(flat[pick].step, s) || opensNext(flat, pick, i))) pick = -1
                val isByName = !s.once && opensByName(flat, i)
                if (isByName) pick = -1
                opener[i] = pick
                // All that is done on his page is done for him, also what only leads on.
                if (pick >= 0) s = named(s, flat[pick].step, hash)
                if (pick < 0) {
                    out[i] = isPeople && isRowButton(s)
                    if (isByName || !s.once && s.doer == Doer.APP && s.expected.newScreen && (s.mark?.row?.name != null || m?.line != null) &&
                        (isPeople || opensChatOf(flat, i))
                    ) {
                        pick = i
                    }
                } else if (f.step.person == null && s.doer == Doer.APP && s.kind in pressing && m != null) {
                    val before = flat[i - 1].step
                    val isAfterCall = before.once && before.expected.newScreen
                    out[i] = !isAfterCall && !leads(flat, pick, i, hash)
                }
                // Several were ticked by name, and this press goes to all of them, whatever the button is called.
                toTicked[i] = sendsToTicked(flat, i, hash)
                if (!s.once && toTicked[i]) s = s.copy(once = true, person = null)
                if (s !== f.step) steps[i] = f.copy(step = s)
                out[i] = out[i] || !opensField && f.step.copy(once = s.once).mayGoOut(hash)
            }
            return Reach(steps, out, opener, toTicked)
        }

        /** "New mail" stood on top while his name stood in "To". So he gets it, and the page has to say so again. */
        private fun written(flat: List<FlatStep>, hash: WordHash): List<FlatStep> {
            val out = flat.toMutableList()
            for (i in flat.indices) {
                val chips = flat[i].step.mark?.chips.takeIf { flat[i].step.once }.orEmpty()
                if (chips.isEmpty()) continue
                val from = (i - 1 downTo 0).takeWhile { !flat[it].step.once && flat[it].step.kind !in leaving }
                val pick =
                    from.firstOrNull { k ->
                        flat[k].step.let {
                            it.kind == StepKind.PICK_IN_LIST && it.mark?.row?.whole == true && !it.values.byPosition &&
                                hash.of(Clean.text(it.mark?.row?.name)) in chips
                        }
                    }
                        ?: continue
                val name = flat[pick].step.mark?.row?.name
                for (k in pick + 1..i) if (flat[k].step.person != null) out[k] = flat[k].copy(step = flat[k].step.copy(person = name))
            }
            return out
        }

        /**
         * Names were ticked, the button came only with the first of them, and pressing it closed the page and led back to where that one had
         * been opened. A button that is known to do something else, like "Next" or "Delete", isn't meant.
         */
        private fun sendsToTicked(steps: List<FlatStep>, i: Int, hash: WordHash): Boolean {
            val s = steps[i].step
            val m = s.mark ?: return false
            if (s.kind != StepKind.PRESS || s.doer != Doer.APP || s.onlyLeaves || !s.expected.newScreen || m.row != null || m.role == Role.TAB) return false
            val name = hash.line(m.text ?: m.description) ?: return false
            if (Label(m.name).reading.meanings.any { it !in sending }) return false
            val first = ticks(steps, i).lastOrNull() ?: return false
            if (name in steps[first].step.mark?.screen?.texts.orEmpty()) return false
            val page = s.expected.screen
            return (0 until first).any { k -> steps[k].step.mark?.screen?.let { isSame(it, page) } == true }
        }

        /** What was ticked right before step [i], by name, the last one first. */
        internal fun ticks(steps: List<FlatStep>, i: Int): List<Int> = (i - 1 downTo 0).takeWhile { k ->
            steps[k].step.let { it.kind == StepKind.SET_SWITCH && it.values.switchOn != false && (it.mark?.row?.name ?: it.mark?.name) != null }
        }

        private val sending = setOf(Meaning.SEND, Meaning.SHARE, Meaning.FORWARD, Meaning.MESSAGE, Meaning.MESSAGES)

        internal fun isCall(s: Step): Boolean = s.once && s.expected.newScreen && Label(s.mark?.name).reading.meanings.any { it in calling }

        private fun reachesMore(s: Step): Boolean =
            s.kind !in pressing || Label(s.mark?.name).reading.meanings.let { m -> Meaning.SEND in m || m.none { it in calling } } || s.mark?.row?.name != null

        private val seekOrCall = setOf("ara")
        private val calling = setOf(Meaning.CALL, Meaning.VIDEO_CALL, Meaning.VOICE_CALL)

        /** Only where his name stood in the show can it be looked for today. */
        private fun named(s: Step, pick: Step, hash: WordHash): Step {
            val name = pick.mark?.row?.name
            val m = s.mark
            if (s.person != null || s.doer != Doer.APP || name == null || m == null || s.kind !in pressing) return s
            val stood = hash.line(name).let { it != null && (it in m.screen.texts || it == m.windowTitle) }
            return if (stood) s.copy(person = if (pick.values.byPosition) Step.THE_ROW else name) else s
        }

        /** What is done behind this row is done for the one in it. */
        private fun opensChatOf(steps: List<FlatStep>, i: Int): Boolean {
            val name = steps[i].step.mark?.row?.name
            return (i + 1 until steps.size).takeWhile { steps[it].step.kind !in leaving && !steps[it].step.onlyLeaves }
                .any { k ->
                    steps[k].step.person.let {
                        it != null &&
                            (it == Step.THE_ROW || name == null || Compare.names(it, name) || steps[k].step.kind == StepKind.TYPE)
                    }
                }
        }

        /** The page of a call has a button that ends it. */
        private fun isHungUp(steps: List<FlatStep>, i: Int): Boolean {
            val s = steps[i].step
            if (s.kind != StepKind.PRESS || s.doer != Doer.APP || !s.expected.newScreen || s.onlyLeaves || s.mark == null) return false
            val next = steps.getOrNull(i + 1)?.step?.takeIf { it.kind == StepKind.PRESS } ?: return false
            return Label(next.mark?.name).reading.let { it.meanings == setOf(Meaning.HANG_UP) && it.rest.isEmpty() }
        }

        /** The next thing done on the page behind it was to write, and only then something went out from there. */
        private fun opensWriting(steps: List<FlatStep>, i: Int): Boolean {
            val s = steps[i].step
            if (s.kind != StepKind.PRESS || s.doer != Doer.APP || !s.expected.newScreen || s.mark == null) return false
            if (steps.getOrNull(i + 1)?.step?.let { it.kind == StepKind.TYPE && it.person != null } != true || i > 0 && isWritten(steps, i)) return false
            if (Label(s.mark?.name).reading.meanings.any { it in calling || it == Meaning.SEND }) return false
            return (i + 2 until steps.size).takeWhile { steps[it].step.kind !in leaving && !steps[it].step.onlyLeaves }.any { steps[it].step.once }
        }

        /** One word for two things, and what came next was to write into the field that it opened. */
        private fun opensSearch(steps: List<FlatStep>, i: Int): Boolean {
            val s = steps[i].step
            return s.kind == StepKind.PRESS && Clean.text(s.mark?.name) in seekOrCall && steps.getOrNull(i + 1)?.step?.kind == StepKind.TYPE
        }

        /** Something was written before it on the same page, and it may take that along. */
        private fun isWritten(steps: List<FlatStep>, i: Int): Boolean =
            (i - 1 downTo 0).takeWhile { steps[it].step.kind !in leaving && !steps[it].step.onlyLeaves && !steps[it].step.once }.any {
                steps[it].step.kind ==
                    StepKind.TYPE
            }

        /** No list says that it is a row, but it is called like the one whose page comes behind it. */
        internal fun opensByName(steps: List<FlatStep>, i: Int): Boolean {
            val s = steps[i].step
            val name = s.mark?.takeIf { it.row == null && it.line == null }?.let { it.title ?: it.text ?: it.description }?.let(Clean::text)
            if (name.isNullOrEmpty() || s.kind != StepKind.PRESS || s.person != null || s.doer != Doer.APP || !s.expected.newScreen) return false
            if (!Label(name).reading.meanings.isEmpty()) return false
            val behind = (i + 1 until steps.size).takeWhile { steps[it].step.kind !in leaving && !steps[it].step.onlyLeaves }.map { steps[it].step }
            val first = behind.indexOfFirst { it.person != null }.takeIf { it >= 0 } ?: return false
            // "Send to" opens a page that is called "Send to", and there others are chosen.
            if (behind.take(first + 1).any { it.kind == StepKind.PICK_IN_LIST || it.kind == StepKind.SET_SWITCH || it.mark?.row != null }) return false
            return Clean.text(behind[first].person) == name
        }

        /** The list stands beside the chat, and this is the next one in it. */
        private fun isNextRow(pick: Step, s: Step): Boolean {
            val was = pick.mark?.row ?: return false
            val now = s.mark?.row ?: return false
            return s.kind == pick.kind && now.name != null && now.whole == was.whole && was.listId == now.listId && isSame(pick.mark?.screen, s.mark?.screen)
        }

        /** The same list, and what comes next is done in the chat of somebody else. */
        private fun opensNext(steps: List<FlatStep>, pick: Int, i: Int): Boolean {
            val s = steps[i].step
            val was = steps[pick].step.mark?.row ?: return false
            val now = s.mark?.row ?: return false
            val name = now.name ?: return false
            if (s.kind != StepKind.PICK_IN_LIST || !s.expected.newScreen || !now.whole || !was.whole || now.listId != was.listId ||
                name == was.name
            ) {
                return false
            }
            val next = (i + 1 until steps.size).takeWhile { steps[it].step.kind !in leaving }.firstNotNullOfOrNull { steps[it].step.person }
            return next != null && Compare.names(next, name)
        }

        internal fun isSame(a: ScreenPrint?, b: ScreenPrint?): Boolean =
            a != null && b != null && !(a.isEmpty && b.isEmpty) && isAlike(a.texts, b.texts) && isAlike(a.ids, b.ids)

        /** "Wave", "Congratulate", "Send streak" at the end of a row: nothing opens, so it happened to the one in the row. */
        private fun isRowButton(s: Step): Boolean {
            val m = s.mark ?: return false
            if (s.kind != StepKind.PRESS && s.kind != StepKind.HOLD || s.doer != Doer.APP || s.expected.newScreen || m.role == Role.TAB) return false
            if (m.row?.name == null && m.line == null || m.row?.whole == true) return false
            return !chooses(m)
        }

        private fun chooses(m: Mark): Boolean = m.after?.checked != null || Label(m.name).reading.meanings.any { it in choosing }

        /** It opened something in which more was done, and not the page of him that was there before. */
        private fun leads(steps: List<FlatStep>, pick: Int, i: Int, hash: WordHash): Boolean {
            val s = steps[i].step
            if (s.mark?.role == Role.TAB || s.onlyOpens(hash) || s.mark?.let(::chooses) == true) return true
            if (!s.expected.newScreen) return false
            val page = s.expected.screen
            val isBack = page != null && (pick..i).any { k -> steps[k].step.mark?.screen?.let { isSame(it, page) } == true }
            if (isBack) return false
            return (i + 1 until steps.size).takeWhile { steps[it].step.kind !in leaving && !steps[it].step.onlyLeaves }.isNotEmpty()
        }

        internal fun isAlike(a: Set<Long>, b: Set<Long>): Boolean = a.isEmpty() && b.isEmpty() || a.count { it in b } * 2 > maxOf(a.size, b.size)

        private val leaving = setOf(StepKind.OPEN_APP, StepKind.HOME, StepKind.BACK)
        private val pressing = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PICK_IN_LIST)
        private val choosing = setOf(
            Meaning.MORE, Meaning.MENU, Meaning.OPTIONS, Meaning.INFO, Meaning.OPEN, Meaning.SHOW, Meaning.HIDE, Meaning.EXPAND, Meaning.COLLAPSE,
            Meaning.SEARCH, Meaning.SETTINGS, Meaning.COPY,
            Meaning.EDIT, Meaning.DELETE, Meaning.REMOVE, Meaning.CLOSE, Meaning.CANCEL, Meaning.PLAY, Meaning.PAUSE,
        )
    }
}
