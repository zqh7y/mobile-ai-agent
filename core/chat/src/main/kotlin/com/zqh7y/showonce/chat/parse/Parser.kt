package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.DayPart
import com.zqh7y.showonce.chat.TaskName
import com.zqh7y.showonce.chat.TimeWish
import java.time.ZonedDateTime

/**
 * Understands short commands in English and Russian, both at any time. Every word has to fit somewhere.
 * A wrong guess is worse than "I only know short commands", so when two commands fit equally well it understands nothing.
 *
 * @param names all tasks, in the order the user sees them.
 */
class Parser(val names: List<TaskName>, now: ZonedDateTime, hours24: Boolean, workDays: Set<Int>) {
    private val near = Closeness { it in vocabulary }
    private val tasks = Names(names, near)
    private val times = TimeReader(now, hours24, workDays, near)

    private class Guess(val command: Command, val cost: Int, val weight: Int)

    fun parse(text: String): Command? {
        val line = text.trim()
        if (line.length > LONGEST) return null
        whole(line)?.let { return it }
        val typed = Token.read(line).filterNot(::isPolite)
        if (typed.isEmpty()) return if (line.any { it == '?' }) Command.Help else null
        if (typed.size > MOST_WORDS) return null
        typed.singleOrNull()?.takeIf { it.isNumber && it.word.length <= 2 }?.let { return Command.Number(it.word.toInt()) }
        val ways = listOf(typed) + withoutBeginnings(typed)
        val guesses = ways.flatMap { commands(line, it) + listOfNotNull(time(line, it)) } + listOfNotNull(onlyName(ways.last()))
        return best(guesses)
    }

    /** Only "yes", "no" or "later", spelled right and with nothing else, whatever a task is called. */
    fun answer(text: String): Command? {
        val typed = Token.read(text.trim()).filterNot(::isPolite)
        if (typed.isEmpty() || typed.size > MOST_WORDS) return null
        return Phrases.all.mapNotNull { it.match(text.trim(), typed, near, tasks) }
            .firstOrNull { it.typos == 0 && (it.command == Command.Yes || it.command == Command.No || it.command == Command.Cancel) }?.command
    }

    /**
     * An answer to "What time?" or "Which day?".
     * @param before "in the evening", when that was said before the question.
     */
    fun time(text: String, before: DayPart? = null): TimeWish? {
        if (text.length > LONGEST) return null
        return times.read(Token.read(text).filterNot(::isPolite), alone = true, before)?.takeIf { it.rest.isEmpty() }?.wish
    }

    /** «Пожалуста»: nobody can spell it, and it changes nothing. */
    private fun isPolite(token: Token): Boolean =
        tasks.words.none { it == token.word } && Phrases.polite.any { near.of(token.word, it).let { c -> c != null && c > 0 } }

    /** A name wins over every command, but only when nothing else was typed. */
    private fun whole(line: String): Command? {
        val called = tasks.called(line)
        return when (called.size) {
            0 -> null
            1 -> Command.Run(Which.One(called.single()))
            else -> Command.Run(Which.Several(called))
        }
    }

    private fun withoutBeginnings(typed: List<Token>): List<List<Token>> {
        val out = ArrayList<List<Token>>()
        var rest = typed
        while (true) {
            val start = Phrases.beginnings.filter { b -> rest.size > b.size && b.indices.all { rest[it].word == b[it] } }.maxByOrNull { it.size } ?: break
            rest = rest.drop(start.size)
            out += rest
        }
        return out
    }

    private fun commands(line: String, typed: List<Token>): List<Guess> =
        Phrases.all.mapNotNull { it.match(line, typed, near, tasks) }.filter { it.typos <= MOST_TYPOS }.map { Guess(it.command, it.cost, it.weight) }

    /** "Morning every day at 8": the name may stand anywhere, and it may have a time in it itself. */
    private fun time(line: String, typed: List<Token>): Guess? {
        val out = ArrayList<Guess>()
        for (from in typed.indices) {
            for (to in from + 1..typed.size) {
                val hit = tasks.find(typed.subList(from, to))?.takeIf { it.isExact && it.which !is Which.Number } ?: continue
                val r = times.read(typed.subList(0, from) + typed.subList(to, typed.size)) ?: continue
                if (r.rest.isEmpty()) out += Guess(Command.SetTime(hit.which, r.wish), hit.cost + r.cost, to - from)
            }
        }
        times.read(typed)?.let { r ->
            val hit = tasks.find(r.rest)
            val which = when {
                r.rest.isEmpty() -> Which.Unsaid
                hit != null && hit.which !is Which.Number -> hit.which
                else -> Pattern.unknown(line, r.rest)
            }
            val more = if (r.rest.isEmpty()) {
                UNSAID
            } else if (which is Which.Unknown) {
                Pattern.UNKNOWN
            } else {
                hit?.cost ?: 0
            }
            // One single word with a typo in it isn't enough to plan something: «выход» isn't the weekend.
            val isClear = r.cost < Closeness.TYPO || typed.size > 1 && r.cost <= MOST_TYPOS
            // Only "in the evening", without a task or a day, says too little.
            val isSomething = which !is Which.Unsaid || r.wish.copy(part = null) != TimeWish()
            if (which != null && isClear && isSomething) out += Guess(Command.SetTime(which, r.wish), r.cost + more, 0)
        }
        return out.minWithOrNull(compareBy<Guess> { it.cost }.thenByDescending { it.weight })
    }

    /** Only a name, but with a typo or only a part of it. */
    private fun onlyName(typed: List<Token>): Guess? {
        val hit = tasks.find(typed) ?: tasks.find(typed.filter { it.word !in Phrases.fillers }) ?: return null
        return if (hit.which is Which.Number) null else Guess(Command.Run(hit.which), hit.cost + NO_VERB, 0)
    }

    private fun best(guesses: List<Guess>): Command? {
        val cost = guesses.minOfOrNull { it.cost } ?: return null
        val cheapest = guesses.filter { it.cost == cost }
        val weight = cheapest.maxOf { it.weight }
        return cheapest.filter { it.weight == weight }.map { it.command }.distinct().singleOrNull()
    }

    internal companion object {
        private const val LONGEST = 200
        private const val MOST_WORDS = 16

        /** In the words of a command. */
        private const val MOST_TYPOS = 2 * Closeness.TYPO
        private const val UNSAID = 2
        private const val NO_VERB = 5

        /** Every word that means something here. */
        val vocabulary: Set<String> by lazy {
            Phrases.all.flatMapTo(HashSet()) { it.words } + Phrases.others + Phrases.fillers + Phrases.noNames + TimeWords.all
        }
    }
}
