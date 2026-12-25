package com.zqh7y.showonce.chat.parse

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** Every slip of a finger in every phrase: a letter left out, typed twice, or swapped with the next one. */
class TyposTest {
    private class Slip(val phrase: String, val meant: String, val typed: String)

    private fun slips(phrase: String): List<String> = phrase.indices.filter { phrase[it].isLetter() }.flatMap { i ->
        listOfNotNull(
            phrase.removeRange(i, i + 1),
            phrase.substring(0, i) + phrase[i] + phrase.substring(i),
            phrase.getOrNull(i + 1)?.takeIf { it.isLetter() }?.let { phrase.substring(0, i) + it + phrase[i] + phrase.substring(i + 2) },
        )
    }.distinct().filter { it != phrase }

    /** What was taken for a command that takes something away or costs money. All of them ask first, but even the question should fit. */
    private fun danger(c: Command?): String? = when (c) {
        is Command.Delete -> "delete".takeIf { c.task !is Which.Unknown }
        Command.DeleteEverything -> "delete everything"
        is Command.Rename -> "rename".takeIf { c.task !is Which.Unknown }
        Command.PauseAll -> "pause all"
        Command.ClearChat -> "clear"
        is Command.RemoveTime -> "no time".takeIf { c.task !is Which.Unknown }
        Command.Plans -> "plans"
        else -> null
    }

    @Test
    fun `a slip never turns something harmless into something dangerous`() {
        val wrong = all.mapNotNull { s ->
            danger(parser.parse(s.typed))?.takeIf { it != danger(parser.parse(s.phrase)) }?.let { "${s.typed} (${s.phrase}): $it" }
        }
        // These are what somebody types who wants to delete, and without a name the chat only asks which task.
        val realWords = setOf("сотри (смотри): delete", "а, удали (да, удали): delete")
        assertWithMessage(wrong.joinToString("\n")).that(wrong - realWords).isEmpty()
    }

    @Test
    fun `a slip never starts another task`() {
        val wrong = all.mapNotNull { s ->
            val meant = (parser.parse(s.phrase) as? Command.Run)?.task
            val run = (parser.parse(s.typed) as? Command.Run)?.task
            val other = run is Which.One && !(meant is Which.One && meant.id == run.id)
            if (other) "${s.typed} (${s.phrase}): ${parser.said(s.typed)}" else null
        }
        // One letter less in «выключи» is «включи», and that is a command of its own.
        val realWord = "включи утро (выключи утро): run Утро"
        assertWithMessage(wrong.joinToString("\n")).that(wrong - realWord).isEmpty()
    }

    /** Short words have to be right, so not every slip can be understood. */
    @Test
    fun `most slips in longer words are understood`() {
        val names = tasks.flatMap { Token.read(it.name) }.map { it.word }
        val long = all.filter { s ->
            // Not in a new name that somebody typed, and not in a word with a typo already in it.
            val changed = s.phrase.split(' ').zip(s.typed.split(' ')).firstOrNull { (a, b) -> a != b }?.first?.let { Token.read(it).singleOrNull()?.word }
            changed != null && changed.length >= 6 && (changed in Parser.vocabulary || changed in names)
        }
        val missed = long.filter { parser.said(it.typed).replace("?", "") != it.meant.replace("?", "") }
        val right = 100 - missed.size * 100 / long.size
        assertWithMessage("$right of 100\n" + missed.joinToString("\n") { "${it.typed}: ${parser.said(it.typed)}" }).that(right).isAtLeast(95)
    }

    /** Letters that only look alike would never match what people type. */
    @Test
    fun `no word of ours mixes two alphabets`() {
        val words = Parser.vocabulary
        assertWithMessage("mixed").that(words.filter { w -> w.any { it in 'a'..'z' } && w.any { it in 'а'..'я' } }).isEmpty()
        assertWithMessage("not lower case, or with ё").that(words.filter { it != it.lowercase().replace('ё', 'е') }).isEmpty()
    }

    private companion object {
        val parser = parser()
    }

    private val all: List<Slip> = (englishPhrases + russianPhrases).flatMap { (phrase, meant) -> slips(phrase).map { Slip(phrase, meant, it) } }
}
