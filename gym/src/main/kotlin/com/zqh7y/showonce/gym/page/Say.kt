package com.zqh7y.showonce.gym.page

import com.zqh7y.showonce.gym.Lang

/** One text in every language of the gym. `{0}` and `{1}` are places for names and numbers. */
internal class Tongues(private val en: String, private val ru: String, private val he: String) {
    operator fun get(lang: Lang): String = when (lang) {
        Lang.EN -> en
        Lang.RU -> ru
        Lang.HE -> he
    }
}

/** How a phrase is said. */
internal enum class Way { PLAIN, NEAR, FAR, OPPOSITE }

/** A text of the app and the ways an update could write it. */
internal class Phrase private constructor(private val ways: Map<Way, Tongues>) {
    constructor(en: String, ru: String, he: String) : this(mapOf(Way.PLAIN to Tongues(en, ru, he)))

    /** The same, said a little differently: "Send" becomes "Send message". */
    fun near(en: String, ru: String, he: String) = Phrase(ways + (Way.NEAR to Tongues(en, ru, he)))

    /** The same without one word of the original: "Go online" becomes "Start taking orders". */
    fun far(en: String, ru: String, he: String) = Phrase(ways + (Way.FAR to Tongues(en, ru, he)))

    /** What stands there when the button does the opposite: "Go offline". */
    fun opposite(en: String, ru: String, he: String) = Phrase(ways + (Way.OPPOSITE to Tongues(en, ru, he)))

    fun has(way: Way): Boolean = way in ways

    fun text(way: Way, lang: Lang): String = (ways[way] ?: ways.getValue(Way.PLAIN))[lang]
}

/** Capital letters the way an update could change them. */
internal enum class Letters { AS_WRITTEN, UPPER, LOWER, TITLE }

/** A phrase the way it stands on the page. */
internal data class Say(
    val phrase: Phrase,
    val lang: Lang,
    val args: List<String> = emptyList(),
    val way: Way = Way.PLAIN,
    val letters: Letters = Letters.AS_WRITTEN,
) {
    val text: String = write()

    /** Failed tests print whole pages. What stands there is what matters. */
    override fun toString(): String = text

    private fun write(): String {
        val filled = args.foldIndexed(phrase.text(way, lang)) { i, text, arg -> text.replace("{$i}", arg) }
        return when (letters) {
            Letters.AS_WRITTEN -> filled
            Letters.UPPER -> filled.uppercase()
            Letters.LOWER -> filled.lowercase()
            Letters.TITLE -> filled.split(' ').joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
        }
    }
}

/** Text that is the same in every language: a number, an address, something a person wrote. */
internal fun plain(text: String) = Phrase(text, text, text)
