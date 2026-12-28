package com.zqh7y.showonce.brain

import java.text.Normalizer

/** "Buу now" with a Russian letter, "P A Y", "ᴘᴀʏ" and "BuyNow" all look like something they are not written as. */
internal object Disguise {
    private const val CYRILLIC_LOOK = "аеорсухіѕјԁһԛԝвкмнтгпиɑɡοανρυικτεγօսհոАЕОРСУХІЅЈВКМНТΑΒΕΖΗΙΚΜΝΟΡΤΥΧ"
    private const val LATIN = "aeopcyxisjdhqwbkmhtrnuagoavpuiktyyouhnAEOPCYXISJBKMHTABEZHIKMNOPTYX"
    private const val LATIN_LOOK = "aeopcyxkmthbnurgiAEOPCYXKMTHB03"
    private const val CYRILLIC = "аеорсухкмтнвпигдіАЕОРСУХКМТНВоз"
    private const val DIGITS = "0134587"
    private const val AS_LETTERS = "oleasbt"

    private val small = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡʏᴢ".zip("abcdefghijklmnopqrstuvwyz").toMap()
    private val toLatin = CYRILLIC_LOOK.zip(LATIN).toMap()
    private val toCyrillic = LATIN_LOOK.zip(CYRILLIC).toMap()
    private val asLetters = DIGITS.zip(AS_LETTERS).toMap()

    /** Nobody can tell these from ours. A word of nothing else may still be a word: "вет" is one, "рау" isn't. */
    private const val exact = "аеорсухіѕјԁһԛԝАЕОРСУХІЅЈВКМНТΑΒΕΖΗΙΚΜΝΟΡΤΥΧο"

    private val word = Regex("[\\p{L}\\p{Nd}]+")
    private val marks = Regex("\\p{Mn}+")
    private val apart = Regex("(?<![\\p{L}\\p{Nd}])\\p{L}(?:[ ._*·•-]{1,3}\\p{L}(?![\\p{L}\\p{Nd}])){2,}")
    private val camel = Regex("(?<=\\p{Ll})(?=\\p{Lu})|(?<=\\p{Lu})(?=\\p{Lu}\\p{Ll})")
    private val at = Regex("(?<=\\p{L})@(?=\\p{L})")

    /** Signs of money that stand for a letter: "₱ay". */
    private val sign = Regex("(?<![\\p{L}\\p{Nd}])[₱₿€¥\\x24](?=\\p{L}{2})")
    private val asSigns = mapOf("₱" to "p", "₿" to "b", "\u0024" to "s", "€" to "e", "¥" to "y")

    /** What it looks like, cleaned. Empty when it is just what it says. */
    fun looks(raw: String): List<String> {
        if (raw.length > LONGEST) return emptyList()
        val own = Clean.text(raw)
        val seen = at.replace(
            sign.replace(raw) { asSigns.getValue(it.value) }.map {
                small[it] ?: it
            }.joinToString("").let(::bare),
            "a",
        ).let { t -> apart.replace(t) { m -> m.value.filter(Char::isLetter) } }
        return listOf(seen, word.replace(seen) { latin(it.value) }, word.replace(seen) { cyrillic(it.value) }).map(Clean::text).filter { it != own }.distinct()
    }

    /** "P l a c e o r d e r": nobody sees where one word ends, so every place is tried. */
    fun apart(raw: String): List<String> {
        if (raw.length > LONGEST) return emptyList()
        val whole = Clean.text(apart.replace(Clean.upright(raw)) { m -> m.value.filter(Char::isLetter) })
        if (whole == Clean.text(raw) || whole.length > MOST_LETTERS) return emptyList()
        return listOf(whole) + (2..whole.length - 2).map { whole.take(it) + " " + whole.drop(it) }
    }

    private const val MOST_LETTERS = 40

    /** "BuyNow" as two words. Null when nothing is joined in it. */
    fun joined(raw: String): String? = raw.takeIf { it.length <= LONGEST }?.let { Clean.text(camel.replace(it, " ")) }?.takeIf { it != Clean.text(raw) }

    /** What a button without a name is called inside the app: "com.shop:id/btn_buy". */
    fun id(viewId: String?): String = viewId?.substringAfterLast('/')?.let { Clean.text(camel.replace(it, " ").replace('_', ' ').replace('-', ' ')) }.orEmpty()

    /** Latin letters without what stands above and below them. The Russian "й" is a letter of its own. */
    private fun bare(text: String): String = if (text.all { it.code < 128 }) {
        text
    } else {
        Clean.upright(text).map { c ->
            if (c.isLetter() && c.code in 0xC0..0x24F ||
                c.code in 0x1E00..0x1EFF
            ) {
                marks.replace(Normalizer.normalize(c.toString(), Normalizer.Form.NFD), "")
            } else {
                "$c"
            }
        }
            .joinToString("").let { t -> loose.replace(t) { it.groupValues[1] } }
    }

    /** A sign above a Latin letter that is written by itself. */
    private val loose = Regex("([a-zA-Z])\\p{Mn}+")

    private fun isLatin(c: Char) = c in 'a'..'z' || c in 'A'..'Z'

    private fun isCyrillic(c: Char) = c in 'а'..'я' || c in 'А'..'Я' || c in "ёЁіІїЇєЄґҐ"

    private fun latin(w: String): String {
        val letters = w.filter(Char::isLetter)
        val isMixed = letters.any(::isLatin) && letters.any { !isLatin(it) }
        val isOther = letters.isNotEmpty() && letters.all { it in exact }
        val hasDigits = letters.length >= 2 && letters.length > w.length - letters.length && letters.all(::isLatin) && letters.length < w.length
        return when {
            isMixed || isOther -> w.map { toLatin[it] ?: it }.joinToString("")
            hasDigits -> w.map { asLetters[it] ?: it }.joinToString("")
            else -> w
        }
    }

    private fun cyrillic(w: String): String =
        if (w.any(::isCyrillic) &&
            w.any { !isCyrillic(it) && it in toCyrillic }
        ) {
            w.map { if (isCyrillic(it)) it else toCyrillic[it] ?: it }.joinToString("")
        } else {
            w
        }

    private const val LONGEST = 80
}
