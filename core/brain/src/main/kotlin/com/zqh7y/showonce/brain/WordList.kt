package com.zqh7y.showonce.brain

/**
 * Words and phrases in any language, found as whole words. An entry that ends with "*" matches every word that starts
 * with it. "pay" finds "Pay now" but not "Payload" or "Display".
 * @param loose "the" and "your" may stand between the words of an entry, and a Hebrew word may have "the", "to", "in" or "and"
 *   in front of it: «מחק חשבון» finds «מחק את החשבון», too
 */
class WordList(vararg entries: String, private val loose: Boolean = false) {
    /** One word of an entry. [open] means that more letters may follow. */
    private class Part(val word: String, val open: Boolean) {
        fun fits(w: String): Boolean = if (open) w.startsWith(word) else w == word
    }

    private class Entry(val parts: List<Part>)

    /** [size] words of the text are this entry. */
    private class Hit(val entry: Entry, val size: Int)

    private val entries = entries.map { e -> Entry(e.split(' ').filter { it.isNotBlank() }.flatMap(::parts)) }.filter { it.parts.isNotEmpty() }
    private val byFirst = this.entries.filter { !it.parts[0].open }.groupBy { it.parts[0].word }
    private val openFirst = this.entries.filter { it.parts[0].open }.groupBy { it.parts[0].word[0] }

    private fun parts(word: String): List<Part> {
        val words = Clean.words(Clean.text(word.removeSuffix("*")))
        return words.mapIndexed { i, w -> Part(w, open = word.endsWith("*") && i == words.lastIndex) }
    }

    fun matches(clean: String): Boolean = find(clean) != null

    fun find(clean: String): String? {
        if (clean.isEmpty()) return null
        val words = wordsOf(clean)
        for (i in words.indices) hits(words, i).firstOrNull()?.let { hit -> return hit.entry.parts.joinToString(" ") { it.word } }
        return null
    }

    /** So many words from the [i]th on are an entry of this list. The longest one counts, 0 means none. A button called "?" has no words at all. */
    fun lengthAt(words: List<String>, i: Int): Int = if (i >= words.size) 0 else hits(words, i).maxOfOrNull { it.size } ?: 0

    /** The text without the entries of this list. All signs in between stay, because a price needs them. */
    fun cut(clean: String): String {
        if (!matches(clean)) return clean
        val words = tokens.findAll(clean).map { it.range to Clean.words(it.value).first() }.toList()
        val all = words.map { it.second }
        val rest = StringBuilder(clean)
        var i = 0
        while (i < words.size) {
            val hit = lengthAt(all, i)
            if (hit > 0) for (k in words[i].first.first..words[i + hit - 1].first.last) rest[k] = ' '
            i += maxOf(hit, 1)
        }
        return rest.trim().toString()
    }

    /** Asked for every word of every name in every list, so it makes nothing new when there is nothing. */
    private fun hits(words: List<String>, i: Int): List<Hit> {
        val word = words[i]
        if (!loose || word[0] !in inFront) return hits(word, words, i, emptyList())
        return forms(word).fold(emptyList()) { found, w -> hits(w, words, i, found) }
    }

    private fun hits(first: String, words: List<String>, i: Int, found: List<Hit>): List<Hit> {
        var all = found
        byFirst[first]?.forEach { e -> size(e, words, i)?.let { all = all + Hit(e, it) } }
        openFirst[first[0]]?.forEach { e -> size(e, words, i)?.let { all = all + Hit(e, it) } }
        return all
    }

    private fun size(e: Entry, words: List<String>, from: Int): Int? {
        var i = from
        for ((k, part) in e.parts.withIndex()) {
            while (loose && k > 0 && i < words.size && words[i] in Small.words && forms(words[i]).none(part::fits)) i++
            if (i >= words.size || forms(words[i]).none(part::fits)) return null
            i++
        }
        return i - from
    }

    /** The word itself, and in Hebrew also without the small words that are written as its first letters. */
    private fun forms(word: String): List<String> {
        if (!loose || word[0] !in inFront) return listOf(word)
        val behindAnd = word.removePrefix("ו")
        return listOf(
            word,
            behindAnd,
            if (behindAnd.firstOrNull() in
                inFront
            ) {
                behindAnd.drop(1)
            } else {
                behindAnd
            },
        ).filter { it == word || it.length >= SHORTEST }.distinct()
    }

    private companion object {
        val inFront = setOf('ו', 'ה', 'ל', 'ב')
        const val SHORTEST = 3

        /** One name is asked about in many lists, one after the other. */
        @Volatile
        private var last: Pair<String, List<String>> = "" to emptyList()

        fun wordsOf(clean: String): List<String> {
            last.let { if (it.first == clean) return it.second }
            return Clean.words(clean).also { last = clean to it }
        }

        /** The same words that [Clean.words] finds, with their places. */
        val tokens = Regex("[\\p{L}\\p{Nd}](?:['\"״׳]*[\\p{L}\\p{Nd}])*")
    }
}

/** They say whose or which one, and never what. */
internal object Small {
    val words = setOf(
        "a", "an", "the", "my", "your", "our", "this", "these", "all", "whole", "entire", "permanently",
        "мой", "мою", "мои", "моего", "свой", "свою", "свои", "своего", "ваш", "вашу", "ваши", "вашего", "твой", "твою", "наш", "этот", "эту", "эти", "этого", "весь", "всю", "все", "навсегда",
        "את", "של", "שלי", "שלך", "שלכם", "שלנו", "הזה", "הזאת", "הזו", "כל", "мій", "мого", "свій", "вашого", "цей", "цю", "увесь",
    )

    /** So many other words stand between these two places. */
    fun others(all: List<String>, from: Int, to: Int): Int = (from until to).count { all[it] !in words }
}
