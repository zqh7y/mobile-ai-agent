package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.Limit
import com.zqh7y.showonce.chat.TimeWish

/**
 * Understands what people write when nobody told them that there are commands: with slang, in another order, with "please" and
 * "asap", several wishes at once, or "no, at 8, not at 9".
 *
 * It only comes after the short commands, so it never changes what one of those means. A "yes" is never guessed.
 *
 * @param short reads some words of a line as a short command.
 */
internal class Sloppy(private val tasks: Names, private val times: TimeReader, private val short: (String, List<Token>) -> Command?) {
    private val near = Closeness { it in known }
    private val tidy = Tidy({ it in known || it in tasks.words }, tasks.words)

    /** @param strict what the line is as a short command. */
    fun read(line: String, strict: Command?): Command? {
        if (strict is Command.SetTime && !strict.isLost && isShift(line)) return Command.AskWhen(strict.task)
        // "How do I cancel Plus" has a page of its own.
        if (strict == Command.Help) return gist(Token.read(line))?.takeIf { it in PAGES } ?: strict
        if (strict != null && !strict.isLost) return strict
        one(line, Token.read(line))?.let { return it }
        var lost = strict
        for (l in tidy.ways(line)) {
            val t = Token.read(l)
            val short = short(l, t)
            if (short?.isLost == true && lost == null) lost = short
            val c = short?.takeUnless { it.isLost } ?: both(l) ?: one(l, t)
            if (c != null && c != Command.Yes) return c
        }
        return lost ?: about(line)
    }

    /** "One hour later" moves a time and is none. */
    private fun isShift(line: String): Boolean {
        val t = Token.read(line).map { it.word }
        return t.any { it in SHIFTS } && t.any { it in UNITS } && t.none { it in FROM_NOW }
    }

    /** One wish with other words around it. */
    private fun one(line: String, t: List<Token>): Command? = told(line, t)?.let { if (isQuestion(t)) it.doubted() else it }

    private fun told(line: String, t: List<Token>): Command? {
        if (t.isEmpty()) return null
        severalTimes(t)?.let { return it }
        time(line, t)?.let { return it }
        val rest = t.filterNot(::isNoise)
        val isLess = rest.isNotEmpty() && rest.size < t.size
        val strict = if (isLess) short(line, rest)?.takeUnless { it.isLost || it == Command.Yes || it is Command.Number } else null
        val gist = gist(t)
        // Only a name is left. The words around it may say more about it.
        val isOnlyName = strict is Command.Run && tasks.find(rest) != null
        return if (isOnlyName) gist ?: strict.unsure() else strict ?: gist
    }

    private fun Command.Run.unsure(): Command = if (task is Which.One) Command.Run(task.copy(sure = false)) else this

    private fun isNoise(t: Token): Boolean = t.word in Gist.noise && t.word !in tasks.words

    // ---- What it is about -------------------------------------------------------------------------------------------

    /** "Is it time for streaks", «надо ли запускать серии»: whoever asks didn't say "do it". "Can you do it" is a wish. */
    private fun isQuestion(t: List<Token>): Boolean {
        val w = t.map { it.word }.dropWhile { it in BUT || it in AND || it == "so" || it == "ну" }
        return "ли" in w || w.firstOrNull() in ASKING || w.firstOrNull() in DOING && w.getOrNull(1) in PEOPLE
    }

    private fun Command.doubted(): Command? = when (this) {
        is Command.Run -> if (task == Which.Unsaid) null else Command.Run(task.asked())
        is Command.SetTime -> if (task == Which.Unsaid) null else copy(task = task.asked())
        Command.Again, Command.GoOn, Command.Undo -> null
        else -> this
    }

    private fun gist(all: List<Token>): Command? {
        val t = needs(all)
        val mentions = mentions(t)
        // Nothing but the name, with its words in another order.
        val only = mentions.firstOrNull { m -> t.indices.all { it in m.at || t[it].word in Phrases.fillers || isNoise(t[it]) } }?.hit?.which
        if (only is Which.One && !only.sure) return Command.Run(only)
        val fits = Gist.all.mapNotNull { it.match(t, mentions, near, ::isNoise) }
        val cost = fits.minOfOrNull { it.cost } ?: return null
        val cheap = fits.filter { it.cost == cost }
        val weight = cheap.maxOf { it.weight }
        val best = cheap.filter { it.weight == weight }.map { it.command }.distinct()
        // Two things that only tell something are no danger. Of two that do something, one would be wrong.
        return best.singleOrNull() ?: best.first().takeIf { best.none { c -> c.acts } }
    }

    /** "Don't need" and «не нужна» are one thing. A "not" anywhere else isn't overlooked. */
    private fun needs(t: List<Token>): List<Token> {
        val out = ArrayList<Token>()
        for (w in t) {
            val last = out.lastOrNull()
            val joined = when {
                last == null -> null
                w.word in NEEDED && last.word == "не" -> "ненужен"
                w.word == "need" && last.word in NOT -> "dontneed"
                else -> null
            }
            if (joined == null || last == null) out += w else out[out.lastIndex] = Token(joined, last.start, w.end)
        }
        return out
    }

    private fun mentions(t: List<Token>): List<Bag.Mention> {
        val all = t.indices.flatMap { from ->
            (from until minOf(t.size, from + LONGEST_NAME)).mapNotNull { to ->
                val piece = t.subList(from, to + 1)
                if (piece.first().word in Phrases.fillers || piece.last().word in Phrases.fillers) return@mapNotNull null
                (tasks.find(piece)?.takeIf { it.which !is Which.Number } ?: tasks.mixed(piece))?.let { Bag.Mention(from..to, it) }
            }
        }
        // The same name with fewer words in it says less.
        return all.filter { m -> all.none { o -> o !== m && m.at.first >= o.at.first && m.at.last <= o.at.last && o.hit.cost < m.hit.cost } }
    }

    // ---- Times ------------------------------------------------------------------------------------------------------

    /** "No, at 8 not 9", "I want it to start every day at 8", "remind me to do streaks in an hour". */
    private fun time(line: String, t: List<Token>): Command? {
        val said = contrast(t)
        // "Sorry, I meant 8:30"
        val begin = said.filterIndexed { i, w -> w.word !in ME || said.getOrNull(i + 1)?.word !in CORRECTS }.dropWhile { it.word in CORRECTS }
        val rest = begin.filterNot { it.word in AROUND_TIME && it.word !in tasks.words || isNoise(it) }
        if (rest.isEmpty() || rest.size == t.size) return null
        val short = short(line, rest)
        // With "not 8" in front a bare "9" is a time.
        val isBare = said.size < t.size || begin.size < said.size && rest.size == 1
        val bare = if (isBare && short !is Command.SetTime) times.read(rest, alone = true)?.takeIf { it.rest.isEmpty() } else null
        val c = bare?.let { Command.SetTime(Which.Unsaid, it.wish) } ?: short
        if (c is Command.Cant) return c.takeIf { it.task !is Which.Unknown }
        if (c !is Command.SetTime || c.isLost) return null
        // "No streaks at 8" isn't "streaks at 8".
        val isSign = line.substring(0, begin.first().start).trimEnd().takeLast(1).any { it in SIGNS }
        val isCorrected = said.size == begin.size || isSign || c.task == Which.Unsaid && (c.wish.minute != null || t.any { it.word in RATHER })
        if (!isCorrected || c.wish == TimeWish()) return null
        // "Remind me at 8" is for a calendar.
        if (c.task == Which.Unsaid && t.any { it.word in REMINDS }) return null
        // He wants to be told and not that it is done.
        val which = if (t.any { it.word in REMINDS }) c.task.asked() else c.task
        // Whoever corrects a time didn't say a word about the days.
        return c.copy(task = which, moves = c.moves || said.size < t.size || begin.size < said.size || t.any { it.word in RATHER })
    }

    /** "At 8 not 9", «не в 9, а в 8», "not 8, 9": what comes with the "not" is over. */
    private fun contrast(t: List<Token>): List<Token> {
        val not = t.indices.firstOrNull { t[it].word in INSTEAD_OF || t[it].word == "instead" && t.getOrNull(it + 1)?.word == "of" } ?: return t
        var to = not + 1
        while (to < t.size && t[to].word in BEFORE_TIME) to++
        if (to >= t.size || !isClock(t[to])) return t
        to++
        while (to < t.size && t[to].word in BEHIND_TIME) to++
        val rest = t.take(not).dropLastWhile { it.word in BUT } + t.drop(to).dropWhile { it.word in BUT }
        return if (rest.any(::isClock)) rest else t
    }

    private fun isClock(t: Token): Boolean =
        t.word.first().isDigit() || TimeWords.numbers.values.any { t.word in it } || TimeWords.ordinals.any { t.word == "пол$it" }

    /** "At 8 and at 20", "8am and 8pm". A task has only one time. */
    private fun severalTimes(t: List<Token>): Command? {
        for (i in 1 until t.lastIndex) {
            if (t[i].word !in AND) continue
            val one = clean(t.take(i)).let { times.read(it, alone = false) ?: times.read(it, alone = true) } ?: continue
            val other = times.read(clean(t.drop(i + 1)), alone = true) ?: continue
            if (one.wish.minute == null || other.wish.minute == null || other.rest.isNotEmpty() && one.rest.isNotEmpty()) continue
            val name = one.rest.ifEmpty { other.rest }.filterNot { it.word in ONCE_MORE || it.word in Phrases.fillers }
            val which = if (name.isEmpty()) Which.Unsaid else tasks.find(name)?.which ?: continue
            return Command.Cant(which, Limit.SEVERAL_A_DAY, one.wish.minute)
        }
        return null
    }

    /** Without "twice a day": the two times say that. */
    private fun clean(t: List<Token>) = t.filterIndexed { i, w ->
        val before = t.getOrNull(i - 1)?.word
        val after = t.getOrNull(i + 1)?.word
        val isPer = w.word in PER && (after in DAY || after in ONCE_MORE || before in ONCE_MORE) || w.word in DAY && before in PER
        !isNoise(w) && !isPer && w.word !in ONCE_MORE
    }

    // ---- Several wishes ---------------------------------------------------------------------------------------------

    /** "Delete morning and streaks", "call it work and run it every day at 8", "hi, run streaks". */
    fun both(line: String): Command? {
        val t = Token.read(line)
        if (t.size < 2) return null
        severalTimes(t)?.let { return it }
        if (contrast(t).size < t.size) time(line, t)?.let { return it }
        val whole = short(line, t)?.takeUnless { it.isLost }
        if (whole != null && (whole !is Command.Rename || whole.name == null)) return null
        val mentions = mentions(t).filter { it.hit.isExact }
        for (i in 1 until t.size) {
            val isWord = t[i].word in JOINS
            val isSign = line.substring(t[i - 1].end, t[i].start).any { it in SIGNS }
            if (!isWord && !isSign || mentions.any { i - 1 in it.at && i in it.at }) continue
            val right = t.drop(i).dropWhile { it.word in JOINS }
            if (right.isEmpty()) continue
            val a = part(line, t.take(i)) ?: continue
            val b = part(line, right) ?: both(line.substring(right.first().start)) ?: continue
            joined(a, b, t.take(i), right)?.let { return it }
        }
        return null
    }

    private fun part(line: String, t: List<Token>): Command? {
        // So that a new name ends where the wish ends.
        val piece = line.substring(t.first().start, t.last().end)
        val own = Token.read(piece)
        return (short(piece, own) ?: one(piece, own))?.takeUnless { it.isLost }
    }

    private fun joined(a: Command, b: Command, left: List<Token>, right: List<Token>): Command? {
        val isName = b is Command.Run && tasks.find(right) != null
        return when {
            a == b -> a

            a == Command.Yes || b == Command.Yes -> null

            a == Command.Greeting || a == Command.No || a == Command.Cancel -> if (isName || b == Command.Greeting && a != Command.Greeting) null else b

            b == Command.Greeting -> a

            b is Command.Both -> if (a.acts) Command.Both((listOf(a) + b.all).distinct()) else null

            // "Work and morning" says nothing about what to do, and two things never go with one "delete".
            isName && (a is Command.Delete || isOnlyName(left)) -> null

            isName -> a.about(b.task)?.let { Command.Both(listOf(a, it)) }

            // "Morning and streaks every day at 8"
            a is Command.Run && b is Command.SetTime && b.task != Which.Unsaid -> Command.Both(listOf(b.copy(task = a.task), b))

            a.acts && b.acts -> Command.Both(listOf(a, a.task?.let { b.about(it, onlyUnsaid = true) } ?: b))

            !a.acts && !b.acts -> a

            else -> null
        }
    }

    private fun isOnlyName(t: List<Token>): Boolean = tasks.find(t.filterNot { it.word in Phrases.polite || isNoise(it) }) != null

    /** The same wish for another task. */
    private fun Command.about(w: Which, onlyUnsaid: Boolean = false): Command? {
        if (onlyUnsaid && task != Which.Unsaid) return null
        return when (this) {
            is Command.Run -> copy(task = w)
            is Command.Delete -> copy(task = w)
            is Command.SetTime -> copy(task = w)
            is Command.RemoveTime -> copy(task = w)
            is Command.Cant -> copy(task = w)
            is Command.Steps -> copy(task = w)
            is Command.Add -> copy(task = w)
            is Command.Rename -> if (onlyUnsaid) copy(task = w) else null
            else -> null
        }
    }

    // ---- When nothing else fits -------------------------------------------------------------------------------------

    /** Only the name of a task makes sense. With a "not" or a time nobody can read he means something that isn't understood at all. */
    private fun about(line: String): Command? {
        val t = Token.read(line)
        if (t.any { it.word in NEVER || it.word.first().isDigit() && it.word !in tasks.words }) return null
        val one = mentions(t).filter { it.hit.isExact }.map { it.hit.which }.distinct().singleOrNull()
        return (one as? Which.One)?.let(Command::About)
    }

    private companion object {
        /** Every word that means something. */
        val known: Set<String> by lazy { Parser.vocabulary + Gist.words }

        const val LONGEST_NAME = 6
        const val SIGNS = ",.;!?\n&+"
        val JOINS = set("and then also plus after next & и потом затем далее после а также")
        val AND = set("and и")
        val NOT = set("dont no not")
        val NEVER = set("dont not no never doesnt didnt cant wont не нет ни никогда нельзя")
        val NEEDED = set("нужен нужна нужно нужны")
        val CORRECTS = set("meant mean ошибся ошиблась точнее вернее no nope wait actually sorry oops oh нет ой стой подожди а лучше")
        val ME = set("i я")
        val RATHER = set("instead actually rather only лучше вместо только")
        val INSTEAD_OF = set("not не вместо")
        val BUT = set("but а but, лучше")
        val BEFORE_TIME = set("at on for the в на к of")
        val BEHIND_TIME = set("am pm oclock утра вечера дня ночи часов часа час")
        val ONCE_MORE = set("twice times раза раз дважды")
        val PER = set("a per 2 two два в")
        val DAY = set("day день")

        /** They belong to a sentence about a time and say nothing about it. */
        val AROUND_TIME = set(
            "remind reminder happen happens need should only just make makes sure that wants to run runs running going have has it this thing task " +
                "start starts starting schedule scheduled automatically itself by begin begins instead set timer alarm be will can you do does doing i " +
                "im want want's it's better rather so lets чтобы чтоб запускались запускалась запускалось запускался запускаются запускается запустились " +
                "запустилась напоминай напомни напоминать про о об нужно надо только должна должны должно должен задачу задача сама сам само сами будет " +
                "стартует начинай начинать начиналась начинались работала работало включалось включалась включался включались включается делалась " +
                "делались делалось выполнялась выполнялись пусть лучше давай можешь ее его это эту таймер вместо тогда ладно хорошо автоматически",
        )
        val PAGES = setOf(Command.Plans, Command.TokensLeft, Command.Privacy)
        val SHIFTS = set("later earlier позже раньше попозже пораньше")
        val UNITS = set("hour hours hr min mins minute minutes час часа часов полчаса минут минуты минуту")
        val FROM_NOW = set("in через")
        val ASKING = set("is are am was were should shall may does did has have must")
        val DOING = set("do dont")
        val PEOPLE = set("i we you they")
        val REMINDS = set("remind reminder напомни напоминай напоминать")

        private fun set(words: String): Set<String> = words.split(' ').toSet()
    }
}

/** It is about a task nobody knows. */
internal val Command.isLost: Boolean get() = task is Which.Unknown

/** It changes or starts something, or at least asks about that. */
internal val Command.acts: Boolean get() = when (this) {
    is Command.Run, Command.Again, is Command.Add, is Command.Rename, is Command.Delete, Command.DeleteEverything, is Command.SetTime, is Command.RemoveTime,
    is Command.Cant, is Command.AskWhen, Command.New, Command.PauseAll, Command.TurnOn, Command.ClearChat, Command.Undo, is Command.SetLanguage,
    is Command.SetTheme, is Command.Both, Command.Yes, Command.GoOn,
    -> true

    else -> false
}

/** The task a command is about, or null when it isn't about any. */
internal val Command.task: Which? get() = when (this) {
    is Command.Run -> task
    is Command.Steps -> task
    is Command.More -> task
    is Command.Add -> task
    is Command.Rename -> task
    is Command.Delete -> task
    is Command.SetTime -> task
    is Command.RemoveTime -> task
    is Command.Cant -> task
    is Command.AskWhen -> task
    is Command.Broken -> task
    is Command.Why -> task
    is Command.Did -> task
    is Command.About -> task
    else -> null
}
