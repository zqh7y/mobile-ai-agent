package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.DayPart
import com.zqh7y.showonce.chat.Limit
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
    private val sloppy = Sloppy(tasks, times, ::short)

    private class Guess(val command: Command, val cost: Int, val weight: Int)

    /** First as a short command, letter by letter. Only what isn't one is looked at the way people talk, see [Sloppy]. */
    fun parse(text: String): Command? {
        val line = text.trim()
        if (line.length > LONGEST) return null
        whole(line)?.let { return it }
        val typed = Token.read(line)
        if (typed.isEmpty()) return if (line.any { it == '?' }) Command.Help else null
        if (typed.size > MOST_WORDS) return null
        return (sloppy.both(line) ?: sloppy.read(line, short(line, typed)))?.takeUnless(::isTooOften)
    }

    /** "Every 2 hours" is no command, and nothing comes of it. But it can be said why: the task, if one was named. */
    fun tooOften(text: String): Which? {
        val line = text.trim()
        val typed = Token.read(line)
        if (line.length > LONGEST || typed.size !in 2..MOST_WORDS) return null
        return (sloppy.both(line) ?: sloppy.read(line, null))?.takeIf(::isTooOften)?.task
    }

    private fun isTooOften(c: Command) = c is Command.Cant && c.what == Limit.SEVERAL_A_DAY

    /** @param all the words of the line that count. */
    private fun short(line: String, all: List<Token>): Command? {
        whole(line)?.let { return it }
        val typed = all.filterNot(::isPolite)
        if (typed.isEmpty() || typed.size > MOST_WORDS) return null
        typed.singleOrNull()?.takeIf { it.isNumber && it.word.length <= 2 }?.let { return Command.Number(it.word.toInt()) }
        val ways = listOf(typed) + withoutBeginnings(typed)
        ways.firstNotNullOfOrNull { everyOther(line, it) }?.let { return it }
        val guesses = ways.flatMap { commands(line, it) + listOfNotNull(time(line, it)) } + listOfNotNull(onlyName(ways.last()))
        val best = best(guesses)
        return named(ways, best) ?: best?.command
    }

    /**
     * What sounds like a command can be the name of a task: «выключи чайник» runs «Выключить чайник» and takes no time away
     * from it. And the opposite of a name never does anything without a question, see [Opposites].
     */
    private fun named(ways: List<List<Token>>, best: Guess?): Command? {
        val c = best?.command
        val word = ways.last().singleOrNull()
        // "Lights" is a word of "Lights off", and only something like "light".
        if (word != null) return if (best == null || best.cost > 0 && c?.task == null && word.word in tasks.words) onlyName(ways.last())?.command else null
        val all = ways + ways.map { w -> w.filter { it.word !in Phrases.fillers } }
        val same = all.map(tasks::same).firstOrNull { it.isNotEmpty() }
        val other = (c as? Command.Delete)?.task as? Which.One
        if (same != null) return Command.Run(which(same, sure = true)).takeIf { other == null || !other.sure || other.id in same }
        if (c != null && c !is Command.Run && c !is Command.RemoveTime && c !is Command.More || (c?.task as? Which.One)?.sure == true) return null
        val near = all.map(tasks::tail).firstOrNull { it.isNotEmpty() } ?: all.map(tasks::opposite).firstOrNull { it.isNotEmpty() }
        return near?.let { Command.Run(which(it, sure = false)) }
    }

    private fun which(ids: List<String>, sure: Boolean): Which = if (ids.size == 1) Which.One(ids.single(), sure) else Which.Several(ids)

    /** Only "yes", "no" or "later", spelled right and with nothing else, whatever a task is called. */
    fun answer(text: String): Command? {
        val typed = Token.read(text.trim()).filterNot(::isPolite)
        if (typed.isEmpty() || typed.size > MOST_WORDS) return null
        return (Phrases.all + Phrases.mildYes).mapNotNull { it.match(text.trim(), typed, near, tasks) }
            .firstOrNull { it.typos == 0 && (it.command == Command.Yes || it.command == Command.No || it.command == Command.Cancel) }?.command
    }

    /** "Go ahead", "why not": a yes, but too little of one to delete something or to write to somebody. */
    fun isMild(text: String): Boolean = answer(text) == Command.Yes && !isExact(text, Command.Yes)

    /** "Keep it", "wait", «не удаляй»: a no in other words. Only for whoever was asked something, because else they mean many things. */
    fun refuses(text: String): Boolean {
        val typed = Token.read(text.trim()).filterNot(::isPolite)
        return typed.size in 1..MOST_WORDS && Phrases.refusals.any { it.match(text.trim(), typed, near, tasks)?.typos == 0 }
    }

    /** Every letter of the command is right. */
    fun isExact(text: String, c: Command): Boolean {
        val typed = Token.read(text.trim()).filterNot(::isPolite)
        return typed.size in 1..MOST_WORDS && Phrases.all.any { p -> p.match(text.trim(), typed, near, tasks).let { it?.typos == 0 && it.command == c } }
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
        (Phrases.all + Phrases.mildYes).mapNotNull { it.match(line, typed, near, tasks) }
            // «Верни» is no typo of «верно». Something may be deleted because of a yes, so it has to be right.
            .filter { it.typos <= MOST_TYPOS && (it.command != Command.Yes || it.typos == 0) }.map { Guess(it.command, it.cost, it.weight) }

    /** "Morning every day at 8": the name may stand anywhere, and it may have a time in it itself. */
    private fun time(line: String, typed: List<Token>): Guess? {
        val out = ArrayList<Guess>()
        val moves = typed.first().word in TimeWords.move
        for (from in typed.indices) {
            for (to in from + 1..typed.size) {
                val hit = tasks.find(typed.subList(from, to))?.takeIf { it.isExact && it.which !is Which.Number } ?: continue
                val r = times.read(typed.subList(0, from) + typed.subList(to, typed.size)) ?: continue
                if (r.rest.isEmpty()) out += Guess(Command.SetTime(hit.which, r.wish, moves && from > 0), hit.cost + r.cost, to - from)
            }
        }
        times.read(typed)?.let { r ->
            val hit = tasks.find(r.rest) ?: writeTo(r.rest)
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
            if (which != null && isClear && isSomething) out += Guess(Command.SetTime(which, r.wish, moves), r.cost + more, 0)
        }
        return out.minWithOrNull(compareBy<Guess> { it.cost }.thenByDescending { it.weight })
    }

    /** "Message Anna in 5 minutes" */
    private fun writeTo(rest: List<Token>): Names.Hit? {
        if (rest.size < 2 || rest.first().word !in Phrases.write) return null
        val hit = tasks.find(rest.drop(1).dropWhile { it.word == "to" }) ?: return null
        return Names.Hit(hit.which.asked(), hit.cost)
    }

    /** "Every other day", «через день», «раз в 3 дня». Nothing here can do that, and "tomorrow" would be wrong. */
    private fun everyOther(line: String, typed: List<Token>): Command? {
        for (from in typed.indices) {
            for (way in TimeWords.everyOther) {
                val found = typed.drop(from).take(way.size)
                if (found.size < way.size || !found.zip(way).all { (t, words) -> t.word in words }) continue
                val rest = typed.take(from) + typed.drop(from + way.size)
                // The name goes first, because "morning" is a time as well.
                val known = spans(rest).firstNotNullOfOrNull { (from, to) ->
                    tasks.find(rest.subList(from, to))?.takeIf { it.isExact && it.which !is Which.Number }?.let { it.which to rest.take(from) + rest.drop(to) }
                }
                val r = times.read(known?.second ?: rest, alone = true)
                val name = (r?.rest ?: rest).filterNot { it.word in Phrases.fillers }
                val which = known?.first ?: if (name.isEmpty()) Which.Unsaid else tasks.find(name)?.which ?: Pattern.unknown(line, name) ?: return null
                return Command.Cant(which, Limit.EVERY_OTHER_DAY, r?.wish?.minute)
            }
        }
        return null
    }

    /** Every piece of a line, the longest first. */
    private fun spans(t: List<Token>): List<Pair<Int, Int>> =
        t.indices.flatMap { from -> (from + 1..t.size).map { from to it } }.sortedByDescending { (from, to) -> to - from }

    /** Only a name, but with a typo or only a part of it. */
    private fun onlyName(typed: List<Token>): Guess? {
        val hit = tasks.find(typed) ?: tasks.find(typed.filter { it.word !in Phrases.fillers }) ?: return null
        return if (hit.which is Which.Number) null else Guess(Command.Run(hit.which), hit.cost + NO_VERB, 0)
    }

    private fun best(guesses: List<Guess>): Guess? {
        val cost = guesses.minOfOrNull { it.cost } ?: return null
        val cheapest = guesses.filter { it.cost == cost }
        val weight = cheapest.maxOf { it.weight }
        return cheapest.filter { it.weight == weight }.distinctBy { it.command }.singleOrNull()
    }

    internal companion object {
        private const val LONGEST = 200
        private const val MOST_WORDS = 24

        /** In the words of a command. */
        private const val MOST_TYPOS = 2 * Closeness.TYPO
        private const val UNSAID = 2
        private const val NO_VERB = 5

        /** Every word that means something here. */
        val vocabulary: Set<String> by lazy {
            (Phrases.all + Phrases.mildYes).flatMapTo(HashSet()) { it.words } + Phrases.others + Phrases.fillers + Phrases.noNames + TimeWords.all
        }
    }
}
