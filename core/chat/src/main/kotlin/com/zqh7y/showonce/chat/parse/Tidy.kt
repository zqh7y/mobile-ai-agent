package com.zqh7y.showonce.chat.parse

/**
 * Puts a line that wasn't understood into words we know: "thx", «щас», letters held down too long, a keyboard that was still
 * in the other language, and Russian written with Latin letters. What can be a name stays as it was typed.
 *
 * @param isKnown a word that means something here, or belongs to the name of a task.
 * @param names all words of the names of tasks.
 */
internal class Tidy(private val isKnown: (String) -> Boolean, private val names: Set<String>) {
    /** Other ways to write the same line, the surest first. Empty when there is nothing to change. */
    fun ways(line: String): List<String> {
        val plain = slang(line)
        val other = listOfNotNull(keyboard(line), latin(line)).map(::slang)
        return (listOf(plain) + other).filter { it != line }.distinct()
    }

    // ---- Slang ------------------------------------------------------------------------------------------------------

    private fun slang(line: String): String {
        val t = Token.read(line)
        val out = StringBuilder()
        var i = 0
        var end = 0
        while (i < t.size) {
            val hit = Slang.longest(t, i) { it in names }
            val token = t[i]
            out.append(line, end, token.start)
            if (hit == null) {
                out.append(held(token.word) ?: line.substring(token.start, token.end))
                i++
            } else {
                out.append(hit.second)
                i += hit.first
            }
            end = t[i - 1].end
        }
        return out.append(line.substring(end)).toString()
    }

    /** "Hiiii": a letter that was held down. Null when that isn't it. */
    private fun held(word: String): String? {
        if (isKnown(word) || !HELD.containsMatchIn(word)) return null
        return listOf("$1$1", "$1").map { HELD.replace(word, it) }.firstOrNull { isKnown(it) || Slang.says(it) != null }?.let { Slang.says(it) ?: it }
    }

    // ---- The keyboard was still in the other language ---------------------------------------------------------------

    /** "Ghbdtn" is «привет» and «руддщ» is "hello". */
    private fun keyboard(line: String): String? {
        val isLatin = line.any { it in 'a'..'z' || it in 'A'..'Z' }
        val isRussian = line.any { it.lowercaseChar() in 'а'..'я' || it == 'ё' }
        if (isLatin == isRussian) return null
        return instead(line) { chunk -> switched(chunk, if (isLatin) LATIN_KEYS else RUSSIAN_KEYS, if (isLatin) RUSSIAN_KEYS else LATIN_KEYS) }
    }

    /** With the signs around it, or without them: a comma is a «б» on the other keyboard. */
    private fun switched(chunk: String, from: String, to: String): List<String> {
        fun press(s: String) = s.map { c -> from.indexOf(c).let { if (it < 0) c else to[it] } }.joinToString("")
        val bare = chunk.trimEnd('.', ',', '!', '?', ';', ':')
        return listOf(press(chunk), press(bare) + chunk.substring(bare.length)).distinct()
    }

    // ---- Russian in Latin letters -----------------------------------------------------------------------------------

    /** "Zapusti utro" is «запусти утро». */
    private fun latin(line: String): String? {
        if (line.none { it in 'a'..'z' || it in 'A'..'Z' } || line.any { it.lowercaseChar() in 'а'..'я' }) return null
        return instead(line) { chunk -> Translit.ways(chunk) }
    }

    /**
     * Every piece in another way of writing. Only when that makes sense of the line and the line as it stands made none: a
     * single word may be known in both.
     */
    private fun instead(line: String, ways: (String) -> List<String>): String? {
        var better = 0
        var letters = 0
        val out = PIECE.replace(line) { m ->
            val chunk = m.value
            if (chunk.none { it.isLetter() }) return@replace chunk
            letters++
            val all = ways(chunk)
            val known = all.firstOrNull(::isAllKnown)
            if (known != null) better++
            known ?: all.first()
        }
        val before = PIECE.findAll(line).count { m -> m.value.any { it.isLetter() } && isAllKnown(m.value) }
        return out.takeIf { letters > 0 && better > before && better * 2 >= letters }
    }

    private fun isAllKnown(piece: String): Boolean {
        val t = Token.read(piece)
        return t.isNotEmpty() && t.all { isKnown(it.word) || Slang.says(it.word) != null }
    }

    private companion object {
        val HELD = Regex("(\\p{L})\\1{2,}")
        val PIECE = Regex("\\S+")
        const val LATIN_KEYS = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`QWERTYUIOP{}ASDFGHJKL:\"ZXCVBNM<>~/?"
        const val RUSSIAN_KEYS = "йцукенгшщзхъфывапролджэячсмитьбюёЙЦУКЕНГШЩЗХЪФЫВАПРОЛДЖЭЯЧСМИТЬБЮЁ.,"
    }
}

/** Russian words the way people spell them on a keyboard without Russian letters: "chto", "4to", "sdelay", "zdelaj". */
internal object Translit {
    private val pairs = listOf(
        "shch" to "щ", "sch" to "щ", "zh" to "ж", "kh" to "х", "ch" to "ч", "sh" to "ш", "ts" to "ц", "ya" to "я", "ja" to "я", "yu" to "ю", "ju" to "ю",
        "yo" to "е", "jo" to "е", "ye" to "е", "iy" to "ий", "yy" to "ый", "ay" to "ай", "ey" to "ей", "oy" to "ой", "uy" to "уй",
        "a" to "а", "b" to "б", "c" to "ц", "d" to "д", "e" to "е", "f" to "ф", "g" to "г", "h" to "х", "i" to "и", "j" to "й", "k" to "к", "l" to "л",
        "m" to "м", "n" to "н", "o" to "о", "p" to "п", "q" to "к", "r" to "р", "s" to "с", "t" to "т", "u" to "у", "v" to "в", "w" to "в", "x" to "х",
        "y" to "ы", "z" to "з", "'" to "ь", "4" to "ч", "6" to "ш",
    )

    /** The likeliest way first, then those with letters that people leave out or write in two ways. */
    fun ways(piece: String): List<String> {
        val first = spell(piece.lowercase())
        val out = linkedSetOf(first)
        for ((from, to) in doubts) for (w in out.toList()) places(w, from).mapTo(out) { w.replaceRange(it, it + from.length, to) }
        // «Каждый» is "kazhdy", «смотреть» is "smotret".
        out.toList().filter { it.lastOrNull()?.isLetter() == true }.flatMapTo(out) { listOf(it + "й", it + "ь") }
        return out.take(MOST)
    }

    private fun places(w: String, from: String): List<Int> = w.indices.filter { w.startsWith(from, it) }

    private fun spell(s: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val hit = pairs.firstOrNull { s.startsWith(it.first, i) }
            // A digit between letters is a letter, and alone it is a number.
            val isDigit = s[i].isDigit() && s.none { it.isLetter() }
            if (hit == null || isDigit) out.append(s[i++]) else out.append(hit.second).also { i += hit.first.length }
        }
        return out.toString()
    }

    /** "I" may be «ы» and "e" may be «э», a soft sign is left out, «ж» is written "j" and «х» is "h". */
    private val doubts = listOf("и" to "ы", "ы" to "и", "ы" to "й", "е" to "э", "й" to "ж", "ц" to "к", "сх" to "ш", "л" to "ль", "н" to "нь", "т" to "ть")
    private const val MOST = 400
}
