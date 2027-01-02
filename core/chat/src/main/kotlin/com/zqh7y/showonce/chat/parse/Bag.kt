package com.zqh7y.showonce.chat.parse

/**
 * The words of a sentence without their order. A line like `delete/remove * [the/task]` needs one word of each group and the name
 * of a task at `*`. Words in brackets may be there, and nothing else may. A `+` is somebody or something nobody knows.
 */
internal class Bag(line: String, private val make: (Which) -> Command) {
    private val groups: List<Set<String>>
    private val extra: Set<String>
    private val hasName: Boolean
    private val hasFree: Boolean

    init {
        val parts = line.replace(OPTIONAL, "").trim().split(Regex("\\s+"))
        extra = OPTIONAL.findAll(line).flatMap { it.groupValues[1].split('/') }.toSet()
        hasName = "*" in parts
        hasFree = "+" in parts
        groups = parts.filter { it != "*" && it != "+" }.map { it.split('/').toSet() }
    }

    val words: Set<String> get() = groups.flatten().toSet() + extra

    /** @property cost words that were left out, and typos. @property weight how many words had to be there. */
    class Match(val command: Command, val cost: Int, val weight: Int)

    /** One name that was found in the line, and where. */
    class Mention(val at: IntRange, val hit: Names.Hit)

    /**
     * @param noise words that change nothing.
     */
    fun match(t: List<Token>, mentions: List<Mention>, near: Closeness, noise: (Token) -> Boolean): Match? {
        if (!hasName) return match(t, Which.Unsaid, 0, near, noise)
        return mentions.mapNotNull { m ->
            val rest = t.filterIndexed { i, _ -> i !in m.at }
            match(rest, m.hit.which, m.hit.cost, near, noise)
        }.minWithOrNull(compareBy<Match> { it.cost }.thenByDescending { it.weight })
    }

    private fun match(t: List<Token>, which: Which, paid: Int, near: Closeness, noise: (Token) -> Boolean): Match? {
        if (t.size < groups.size) return null
        val (taken, typos) = take(0, t, emptySet(), near) ?: return null
        var cost = paid + typos
        val free = ArrayList<Int>()
        for (i in t.indices) {
            if (i in taken) continue
            val w = t[i]
            when {
                w.word == "-" || isOne(w.word, extra) || groups.any { isOne(w.word, it) } -> Unit
                w.word in Phrases.fillers || noise(w) -> cost += NOISE
                else -> free += i
            }
        }
        val isPiece = free.isNotEmpty() && free.last() - free.first() < MOST_FREE && free.none { t[it].word in Phrases.noNames }
        if (if (hasFree) !isPiece else free.isNotEmpty()) return null
        return Match(make(which), cost + free.size, groups.size)
    }

    /** A word for each group, every one from another place. */
    private fun take(g: Int, t: List<Token>, taken: Set<Int>, near: Closeness): Pair<Set<Int>, Int>? {
        if (g == groups.size) return taken to 0
        return t.indices.filter { it !in taken }
            .mapNotNull { i -> (if (t[i].word in groups[g]) 0 else near.best(t[i].word, groups[g]))?.let { i to it } }
            .filter { it.second <= Closeness.TYPO }.sortedBy { it.second }
            .firstNotNullOfOrNull { (i, c) -> take(g + 1, t, taken + i, near)?.let { it.first to it.second + c } }
            ?.takeIf { it.second <= Closeness.TYPO + groups.size }
    }

    private fun isOne(word: String, some: Set<String>): Boolean = word in some || some.any { it.length > SHORT && Closeness.isSameForm(word, it) }

    private companion object {
        val OPTIONAL = Regex("\\[([^]]*)]")
        const val NOISE = 1
        const val MOST_FREE = 4

        /** «Ты» and «то» have no other forms. */
        const val SHORT = 3
    }
}
