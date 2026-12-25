package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/**
 * Something that goes out and can't be undone, mostly a message.
 * @property whom whose chat was open. [Step.THE_ROW] is whoever is first in the list, null is nobody or not known.
 * @property text what was typed for it, null when nothing was.
 * @property isAsked the user types another text every time.
 */
internal class Outgoing(val key: String, val step: Step, val whom: String?, val text: String?, val isAsked: Boolean) {
    /** Is this the one the user has just sent himself? If he typed nothing, the text of the run before may still have stood there. */
    fun isLike(own: Outgoing): Boolean {
        val isForSame = whom == Step.THE_ROW || whom == own.whom || Compare.names(whom, own.whom)
        if (!isForSame || step.mark?.packageName != own.step.mark?.packageName) return false
        return if (own.text != null) isAsked || text == own.text else Groups.alike(step, own.step)
    }

    companion object {
        /** @param open whose chat is open in front of the first step. */
        fun of(steps: List<FlatStep>, open: String? = null): List<Outgoing> {
            var whom = open
            var typed: Step? = null
            return steps.mapNotNull { f ->
                val s = f.step
                if (s.leadsAway) {
                    whom = if (s.values.byPosition) Step.THE_ROW else s.mark?.row?.name.takeIf { s.kind == StepKind.PICK_IN_LIST }
                    typed = null
                }
                if (s.kind == StepKind.TYPE) typed = s
                if (s.once) Outgoing(f.key, s, s.person ?: whom, typed?.values?.text, typed?.values?.askText == true).also { typed = null } else null
            }
        }
    }
}

/**
 * What the user did himself while he showed something. Whatever he sent then really went out.
 * @param shown as in [com.zqh7y.showonce.brain.watch.Shown.steps].
 * @param open whose chat was open when he began, null when nobody knows.
 */
internal class ByHand(shown: List<Step>, open: String? = null) {
    /** A show in the middle of a task begins with the app that is in front already. */
    private val steps = shown.dropWhile { it.kind == StepKind.HOME }.let { if (it.firstOrNull()?.kind == StepKind.OPEN_APP) it.drop(1) else it }
    val sent: List<Outgoing> = Outgoing.of(steps.map { FlatStep(it) }, open)

    /** With whom he did it. Null when nobody knows. */
    val people: Set<String>? = run {
        val here = steps.takeWhile { !it.leadsAway }
        val named = steps.mapNotNull { it.person ?: it.mark?.row?.name.takeIf { _ -> it.kind == StepKind.PICK_IN_LIST } }.toSet()
        when {
            steps.isEmpty() -> named
            open != null && here.isNotEmpty() && here.all { it.person == null } -> named + open
            here.any { it.once && it.person == null } -> null
            else -> named.ifEmpty { null }
        }
    }
}
