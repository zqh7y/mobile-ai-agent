package com.zqh7y.showonce.chat.parse

/** What stood in the gaps of a pattern. */
internal class Gaps(val task: Which, val free: String?)

/**
 * One way to say a command, like "rename * to +": fixed words, `*` for the name of a task and `+` for anything.
 * @property known without a task of that name it means nothing. "Do you like pizza" isn't about a task "you like pizza".
 */
internal class Pattern(line: String, private val known: Boolean, private val make: (Gaps) -> Command) {
    private sealed interface Part {
        class Words(val any: List<String>) : Part
        data object Name : Part
        data object Free : Part
    }

    private val parts: List<Part> = line.split(' ').map {
        when (it) {
            "*" -> Part.Name
            "+" -> Part.Free
            else -> Part.Words(it.split('/'))
        }
    }

    /** More fixed words say more. */
    val weight: Int = parts.count { it is Part.Words }
    val words: List<String> get() = parts.filterIsInstance<Part.Words>().flatMap { it.any }

    /** @property typos in the words of the command itself, not in the name. */
    class Match(val command: Command, val cost: Int, val weight: Int, val typos: Int, val which: Which?)

    private class Way(val cost: Int, val name: IntRange?, val free: IntRange?)

    fun match(line: String, typed: List<Token>, near: Closeness, names: Names): Match? {
        val ways = ArrayList<Way>()
        walk(0, 0, 0, null, null, typed, near, ways)
        return ways.mapNotNull { finish(it, line, typed, names) }.minByOrNull { it.cost }
    }

    private fun walk(p: Int, t: Int, cost: Int, name: IntRange?, free: IntRange?, typed: List<Token>, near: Closeness, out: MutableList<Way>) {
        if (p == parts.size) {
            if ((t until typed.size).all { typed[it].word in Phrases.fillers }) out += Way(cost, name, free)
            return
        }
        if (t >= typed.size) return
        when (val part = parts[p]) {
            is Part.Words -> {
                near.best(typed[t].word, part.any)?.let { walk(p + 1, t + 1, cost + it, name, free, typed, near, out) }
                if (typed[t].word in Phrases.fillers) walk(p, t + 1, cost, name, free, typed, near, out)
            }

            Part.Name -> for (end in t until typed.size) walk(p + 1, end + 1, cost, t..end, free, typed, near, out)

            Part.Free -> for (end in t until typed.size) walk(p + 1, end + 1, cost + ANYTHING, name, t..end, typed, near, out)
        }
    }

    private fun finish(w: Way, line: String, typed: List<Token>, names: Names): Match? {
        val free = w.free?.let { said(line, typed, it) }
        if (w.name == null) return Match(make(Gaps(Which.Unsaid, free)), w.cost, weight, w.cost, null)
        val gap = typed.slice(w.name)
        val hit = names.find(gap) ?: names.find(gap.filter { it.word !in Phrases.fillers })
        val which = hit?.which ?: unknown(line, gap).takeIf { !known && w.cost < Closeness.TYPO } ?: return null
        return Match(make(Gaps(which, free)), w.cost + (hit?.cost ?: UNKNOWN), weight, w.cost, which)
    }

    companion object {
        /** What it costs when no task has this name. Only when nothing else fits. */
        const val UNKNOWN = 30
        private const val ANYTHING = 2
        private const val LONGEST_NAME = 5

        /** A name nobody knows, or null when it can't be a name at all: "Never" isn't one. */
        fun unknown(line: String, gap: List<Token>): Which.Unknown? {
            val words = gap.dropWhile { it.word in Phrases.fillers }.dropLastWhile { it.word in Phrases.fillers }
            val isName = words.size in 1..LONGEST_NAME && words.none { it.word in Phrases.noNames || it.word in TimeWords.noNames } &&
                words.any { t -> t.word.count { it.isLetter() } > 1 }
            return if (isName) Which.Unknown(line.substring(words.first().start, words.last().end)) else null
        }

        /** As it was typed, without quotes around it and without the dot at the end. Little pictures belong to it. */
        private fun said(line: String, typed: List<Token>, r: IntRange): String {
            val from = if (r.first == 0) typed[0].start else typed[r.first - 1].end
            val to = if (r.last == typed.lastIndex) line.length else typed[r.last].end
            return line.substring(from, to).trim { it.isWhitespace() || it in "\"“”„«»'.,:;!?…" }
        }
    }
}
