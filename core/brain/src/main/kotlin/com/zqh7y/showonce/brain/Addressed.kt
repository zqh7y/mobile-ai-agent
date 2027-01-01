package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenPrint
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

    /** Some apps draw their words, and they are only read aloud. */
    private fun spoken(look: Look): List<String> = look.screen.nodes.indices.filter { i ->
        look.screen.nodes[i].let { !it.editable && !it.password && it.role != Role.IMAGE } && look.inApp(i) && look.visible(i) && look.rowOf(i) == null
    }.mapNotNull { i -> look.screen.nodes[i].let { it.text.usable() ?: it.description.usable() }?.let(Clean::text) }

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

    /**
     * A line of the page says something about somebody: "To: Ben". In the show the same line had the name of the one whose page was open, and
     * the words around the name were the same.
     * @param his what he is called today
     * @param all who can have stood there in the show
     */
    fun isForAnother(look: Look, his: List<String>, all: List<String>, known: ScreenPrint, hash: WordHash): Boolean = spoken(look).distinct().any { l ->
        val words = l.split(' ')
        if (words.size !in 2..LONGEST || hash.line(l).let { it == null || it in known.texts } || isIn(words, his) || Persons.isOnlyChanging(l)) return@any false
        words.indices.any { from ->
            (from + 1..words.size).any { to ->
                val around = words.take(from) + words.drop(to)
                val name = words.subList(from, to).joinToString(" ")
                around.any { w -> w.any(Char::isLetter) && w !in halves } && his.none { Compare.names(it, name) || CalledToday.isSameButStreak(it, name) } &&
                    all.any { n -> hash.line((words.take(from) + n + words.drop(to)).joinToString(" "))?.let { it in known.texts } == true }
            }
        }
    }

    private fun isIn(words: List<String>, names: List<String>): Boolean = names.map { it.split(' ') }.any { n ->
        words.windowed(n.size).any { w -> w.map { x -> x.trim(',', '.', ':', '(', ')') } == n || w == n || isGrown(w, n) }
    }

    /** In some languages "to" grows together with the name. */
    private fun isGrown(words: List<String>, name: List<String>): Boolean = words.drop(1) == name.drop(1) && name[0].length > 2 &&
        words[0].endsWith(name[0]) && words[0].length - name[0].length <= 2

    /** "Nice 6:11 am" is a message with its hour, and the hour says nothing about anybody. */
    private val halves = setOf("\u0635", "\u0645", "am", "pm", "a.m.", "p.m.")
    private const val LONGEST = 8
    private const val KNOWN = "somebody is named"
}
