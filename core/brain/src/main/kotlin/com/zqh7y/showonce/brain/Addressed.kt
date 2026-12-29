package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/** A page for a mail says to whom it goes in a line of its own: "To: Ruth". Everybody whom he picked or typed on the way there can stand in it. */
internal object Addressed {
    /** The line with the name of somebody from the steps before. Null when nobody knows who gets it. */
    fun line(look: Look, before: List<Step>): String? {
        val names = before.takeLastWhile { it.kind != StepKind.OPEN_APP && it.kind != StepKind.HOME && !it.once }.flatMap { s ->
            when (s.kind) {
                StepKind.TYPE -> listOfNotNull(s.values.text)
                StepKind.PRESS, StepKind.PICK_IN_LIST -> listOfNotNull(s.mark?.row?.name, s.mark?.title)
                else -> emptyList()
            }
        }.map(Clean::text).filter { it.any(Char::isLetter) }
        return lines(look).firstOrNull { l -> names.any { n -> isTo(l, n) } }
    }

    /** One short word stands in front of the name, and nothing behind it. */
    private fun isTo(line: String, name: String): Boolean =
        line.length > name.length && line.endsWith(name) &&
            line.dropLast(name.length).let { f -> !f.last().isLetterOrDigit() && Clean.words(f).size == 1 && f.any(Char::isLetter) }

    private fun lines(look: Look): List<String> = look.screen.nodes.indices.filter { i ->
        look.screen.nodes[i].let { !it.editable && !it.password } && look.inApp(i) && look.visible(i) && look.rowOf(i) == null
    }.mapNotNull { look.screen.nodes[it].text.usable()?.let(Clean::text) }

    /** What is kept as hashes with the step. */
    fun signs(line: String): Set<String> = setOf(KNOWN, "to: $line")

    /** The line of the show isn't there today. Then this one may say who gets it instead. Null when it is the same, or when the show had none. */
    fun change(look: Look, step: Step, hash: WordHash): String? {
        val fine = step.doubt?.fine.orEmpty()
        if (hash.of(KNOWN) !in fine) return null
        val all = lines(look)
        if (all.any { hash.of("to: $it") in fine }) return null
        return all.firstOrNull { ':' in it || '@' in it } ?: all.drop(1).firstOrNull() ?: all.firstOrNull()
    }

    private const val KNOWN = "somebody is named"
}
