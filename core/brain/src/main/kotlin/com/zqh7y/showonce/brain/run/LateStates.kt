package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Numbers
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.StepKind

/**
 * Many apps draw a page first and ask afterwards how things are. For a moment the lamp, the heart and the switch look off, though they are on, and
 * a press in that moment switches them off. This knows how long everything on the page has said the same, so that only then a state is believed.
 */
internal class LateStates {
    /** The page as it was looked at last, and since when it says what it says. */
    private var last: Look? = null
    private var things: Set<String> = emptySet()
    private var changedAt = 0L

    /** Since when this page, or this part of it, is waited for. */
    private var beganAt = 0L

    /** It has said the same for long enough since it came. What is new on it later came with a press of the task. */
    private var isSettled = false
    private var calm: Set<String> = emptySet()
    private var own: Own? = null

    private class Own(val name: String, val says: Set<String>, val at: Long)

    /** Something was done that brings another page, or another part of this one. */
    fun begin(now: Long) {
        isSettled = false
        changedAt = now
        beganAt = now
        own = null
    }

    /** Something on this very page was pressed. What it changes there is no state that came late. */
    fun pressedHere() {
        if (isSettled) calm = things
    }

    fun look(look: Look, now: Long) {
        val was = last
        if (was == null || was.signature != look.signature || was.screen.packageName != look.screen.packageName) {
            last = look
            if (was?.screen?.packageName != look.screen.packageName) begin(now)
            val new = look.screen.nodes.indices.mapNotNullTo(HashSet()) { thing(look, it) }
            if (new != things) {
                things = new
                changedAt = now
            }
        }
        if (look.isLoading) {
            changedAt = now
        } else if (!isSettled && now - changedAt >= STANDS) {
            isSettled = true
            calm = things
        }
    }

    /**
     * So long it still has to stand as it is.
     * @param n what would be pressed. Null when nothing would be, because everything seems to be done already.
     */
    fun left(look: Look, n: Int?, now: Long): Long {
        // A room was chosen on the same page, and now other lamps are there.
        if (isSettled && (things - calm).size >= MANY) {
            isSettled = false
            beganAt = now
        }
        val waited = now - beganAt
        if (waited >= MOST * 2) return 0
        val ownAt = n?.let { ownSince(look, it, now) } ?: 0
        // On some pages something moves all the time. Then only the thing itself counts.
        val since = if (isSettled || waited >= MOST) ownAt else maxOf(changedAt, ownAt)
        return (STANDS - (now - since)).coerceAtLeast(0)
    }

    private fun ownSince(look: Look, n: Int, now: Long): Long {
        val name = look.screen.nodes[n].viewId + "|" + look.face(n).name.orEmpty()
        val box = look.rowOf(n)?.second ?: n
        val says = (sequenceOf(box) + look.screen.below(box)).mapNotNullTo(HashSet()) { thing(look, it) }
        val known = own?.takeIf { it.name == name }
        if (known?.says == says) return known.at
        val isNew = known != null || isSettled && !calm.containsAll(says)
        return Own(name, says, if (isNew) now else 0).also { own = it }.at
    }

    /** What a thing says and how it is, wherever it stands. Numbers go up and down all the time and are no state. */
    private fun thing(look: Look, i: Int): String? {
        val n = look.screen.nodes[i]
        if (!look.visible(i) || n.editable || n.role == Role.METER || n.role == Role.PROGRESS) return null
        fun words(s: String?): String = s?.let { Numbers.without(Clean.text(it)) }.orEmpty()
        val text = words(n.text)
        val said = words(n.description)
        val state = words(n.state)
        if (text.isEmpty() && said.isEmpty() && state.isEmpty() && !n.checkable && !n.selected && !n.clickable && n.role != Role.IMAGE) return null
        return "${n.viewId}|${n.role}|$text|$said|$state|${n.checked}|${n.selected}"
    }

    companion object {
        /**
         * So long it has to say the same. Of 4,000 watched pages that stood still, 4 in 100 got new words after more than a second and 3 in 100 after
         * more than one and a half, most of those because somebody had scrolled. None of 17,000 switches on them changed by itself.
         */
        const val STANDS = 1_600L

        /** So long a page that never stands still is waited for. */
        private const val MOST = 4_000L

        /** So many new things are more than what one press on a switch says. */
        private const val MANY = 5

        /** Without one of these steps nothing has to be remembered. */
        fun isIn(steps: List<FlatStep>): Boolean = steps.any { f ->
            f.step.kind == StepKind.SET_SWITCH || (listOfNotNull(f.step.mark) + f.step.learned.map { it.mark }).any { it.after != null || it.role in moving } ||
                f.step.expected.let { !it.newScreen && it.shows.isNotEmpty() }
        }

        private val moving = setOf(Role.SWITCH, Role.CHECKBOX)
    }
}
