package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.chat.TaskName

/** Finds the task somebody means. Names are typed with typos, in another case, or only half. */
internal class Names(tasks: List<TaskName>, private val near: Closeness) {
    /** @property cost the smaller, the surer. */
    class Hit(val which: Which, val cost: Int) {
        val isExact: Boolean get() = cost <= Closeness.FORM
    }

    private class Known(val id: String, val clean: String, val words: List<String>) {
        val told: List<String> = told(words)
        val joined: String = words.joinToString("")
    }

    private val known = tasks.map { Known(it.id, Clean.text(it.name), wordsOf(Token.read(it.name))) }

    val words: Set<String> = known.flatMapTo(HashSet()) { it.words }

    /** Tasks whose name is exactly this and nothing else. */
    fun called(line: String): List<String> {
        val words = wordsOf(Token.read(line))
        val clean = Clean.text(line)
        return known.filter { it.clean == clean || words.isNotEmpty() && it.words == words }.map { it.id }
    }

    /** The tasks that fit these words best, or null when none does. */
    fun find(typed: List<Token>): Hit? {
        val words = wordsOf(typed)
        if (words.isEmpty()) return null
        val costs = known.mapNotNull { k -> cost(words, k)?.let { k.id to it } }
        val best = costs.minOfOrNull { it.second }
        if (words.size == 1 && (best == null || best > Closeness.FORM)) {
            // "Start 2": the second one in the list.
            words.single().toIntOrNull()?.takeIf { it in 1..MOST }?.let { return Hit(Which.Number(it), Closeness.FORM) }
        }
        if (best == null) place(words)?.let { return Hit(Which.Number(it), Closeness.FORM) }
        if (best == null) return null
        val ids = costs.filter { it.second == best }.map { it.first }
        return Hit(if (ids.size == 1) Which.One(ids.single(), sure = best <= Closeness.FORM) else Which.Several(ids), best)
    }

    /** "The first one", «вторую», "number 3". */
    private fun place(words: List<String>): Int? {
        val told = words.filter { it !in articles && it !in counting }.singleOrNull() ?: return null
        return told.toIntOrNull()?.takeIf { it in 1..MOST && words.size > 1 } ?: places.indexOfFirst { told in it }.takeIf { it >= 0 }?.plus(1)
    }

    private fun cost(typed: List<String>, k: Known): Int? {
        val t = told(typed)
        if (t == k.told) return Closeness.SAME
        if (typed.joinToString("") == k.joined) return Closeness.FORM
        if (t.size == k.told.size) {
            val each = t.zip(k.told).map { (a, b) -> near.of(a, b) }
            val typos = each.count { it != null && it >= Closeness.TYPO }
            if (each.none { it == null } && typos <= (t.size + 1) / 2) {
                // Two words in another form are not less sure than one.
                return if (typos == 0) Closeness.FORM else each.sumOf { it ?: 0 }
            }
        }
        return part(t, k.told)
    }

    /** "Wolt" for "Wolt: go online". All typed words are in the name, in the same order. */
    private fun part(typed: List<String>, name: List<String>): Int? {
        if (typed.size >= name.size || typed.none { it.length >= 3 && it !in small }) return null
        var from = 0
        var cost = PART
        for (w in typed) {
            val at = (from until name.size).firstOrNull { near.of(w, name[it]) != null } ?: return null
            cost += near.of(w, name[at]) ?: 0
            from = at + 1
        }
        return cost
    }

    companion object {
        private const val PART = 4
        private const val MOST = 99

        /** Words that don't tell one name from another. */
        private val articles = setOf("a", "an", "the")
        private val small = articles + setOf(
            "and", "for", "from", "with", "off", "out", "into", "you", "not",
            "для", "или", "над", "под", "при", "про", "без", "это",
        )

        /** They stand around the number of a place in the list. */
        private val counting = setOf("one", "number", "task", "номер", "задачу", "задача")
        private val places = listOf(
            setOf("first", "первый", "первую", "первая", "первое"),
            setOf("second", "второй", "вторую", "вторая", "второе"),
            setOf("third", "третий", "третью", "третья", "третье"),
            setOf("fourth", "четвертый", "четвертую", "четвертая", "четвертое"),
        )

        private fun wordsOf(tokens: List<Token>) = tokens.map { it.word }.filter { it != "-" }

        private fun told(words: List<String>) = words.filter { it !in articles }.ifEmpty { words }
    }
}
