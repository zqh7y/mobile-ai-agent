package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task

/**
 * May something have reached somebody once this step was done? What sends says so itself. But a sticker, a photo or a heart goes out as soon
 * as it is pressed, and its name says nothing about it. So in the chat of somebody it is every press that doesn't surely only open
 * something or leave.
 */
fun Step.mayGoOut(hash: WordHash): Boolean =
    once || person != null && doer == Doer.APP && kind in pressing && !onlyLeaves && mark?.role != Role.TAB && !onlyOpens(hash)

/** Does this task write, call or send something to somebody? */
val Task.reachesSomebody: Boolean get() = WordHash(salt).let { hash ->
    val reach = Reach.of(flat, hash)
    reach.steps.withIndex().any { (i, f) ->
        reach.out[i] &&
            (
                f.step.person != null || f.member != null || reach.opener[i] >= 0 || reach.isInRow(i) || f.step.isSending ||
                    f.step.once && Reach.ticks(reach.steps, i).isNotEmpty()
                )
    }
}

/**
 * Chats were opened, and nothing was seen that writes, calls or sends. Some keyboards and pages don't tell what was typed. Whoever only wants
 * to open a chat says so when he is asked.
 */
val Task.onlyOpensChats: Boolean get() = WordHash(salt).let { hash ->
    steps.any { it.kind == StepKind.PICK_IN_LIST && it.expected.newScreen && it.mark?.own != null } &&
        steps.none { it.doer == Doer.USER || it.kind == StepKind.ENTER || it.kind == StepKind.SET_SWITCH || it.mayGoOut(hash) }
}

/** Nothing on the page said to whom, but the button did say what it does. */
private val Step.isSending: Boolean get() = once && Label(mark?.name).reading.meanings.any { it == Meaning.SEND || it == Meaning.REPLY }

private val pressing = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PICK_IN_LIST, StepKind.PRESS_PLACE)

/** Who has to be left out when a task goes on that ended too early. */
object Served {
    /**
     * The keys of all steps for people who got everything, or may have got something that nobody can be sure about. Opening the stickers
     * can't be told from sending one. Better somebody gets nothing than the same twice.
     * @param sent the keys of what went out
     */
    fun of(steps: List<FlatStep>, sent: Set<String>, hash: WordHash): Set<String> {
        if (sent.isEmpty()) return emptySet()
        val out = out(steps, hash)
        return people(Reach.of(steps, hash).steps).filter { all ->
            val once = all.filter { it.step.once }
            all.any { !it.step.once && it.key in sent && it.key in out } ||
                all[0].member != null && once.isNotEmpty() && once.all { it.key in sent }
        }.flatMapTo(HashSet()) { all -> all.map { it.key } } + ticked(steps, sent)
    }

    /** Several were ticked, and one press sent it to all of them. After that press nobody is ticked again. */
    private fun ticked(steps: List<FlatStep>, sent: Set<String>): List<String> = steps.indices.filter { i ->
        val s = steps[i]
        if (s.member == null && s.step.kind != StepKind.SET_SWITCH || s.step.once || s.step.person != null || s.step.mark?.row == null) return@filter false
        val send = steps.drop(i + 1).takeWhile { it.step.kind != StepKind.OPEN_APP }.firstOrNull { it.step.once } ?: return@filter false
        send.member == null && send.step.person != s.step.mark?.row?.name && send.key in sent
    }.map { steps[it].key }

    /** Went something out to this person, but not everything, and nobody knows what it was? Then he should look there himself. */
    fun unsure(steps: List<FlatStep>, sent: Set<String>, hash: WordHash): Set<String> = out(steps, hash).let { goesOut ->
        people(Reach.of(steps, hash).steps).filter { all ->
            val out = all.filter { it.key in goesOut }
            out.any { !it.step.once && it.key in sent } && out.any { it.key !in sent }
        }.flatMapTo(HashSet()) { all -> all.map { it.key }.filter { it in sent } }
    }

    private fun out(steps: List<FlatStep>, hash: WordHash): Set<String> = Reach.of(steps, hash).let { r ->
        steps.indices.filter { r.out[it] }.mapTo(HashSet()) { steps[it].key }
    }

    /** The steps of everybody, those of a group member together with the way to him. */
    private fun people(steps: List<FlatStep>): List<List<FlatStep>> {
        val grouped = steps.filter { it.member != null }.groupBy { it.step.group to it.member }.values
        val alone = ArrayList<ArrayList<FlatStep>>()
        var last: FlatStep? = null
        for (s in steps) {
            val before = last
            last = s.takeIf { it.member == null && it.step.person != null }
            if (last == null) continue
            if (before != null && before.step.person == s.step.person) alone.last() += s else alone += arrayListOf(s)
        }
        return grouped + alone
    }
}
