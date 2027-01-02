package com.zqh7y.showonce.brain

/**
 * More ways to write a price than [Numbers] knows. What it doesn't know can't be compared either, but nothing depends on that:
 * here a price only has to be seen.
 */
internal object Prices {
    private const val AMOUNT = "\\d(?:[\\d.,' ]*\\d)?"
    private const val SIGNS = "₪$€£₽₴₺₸¥₹₩₫฿₾¢₦₱₡₲₵₼₮₭֏﷼"

    /** These stand on both sides of a number. Whatever is a word as well, like "pen", isn't here. */
    private const val CODES =
        "ils|nis|usd|eur|gbp|rub|rur|uah|pln|chf|kzt|aed|sar|qar|kwd|bhd|omr|egp|jod|inr|idr|myr|sgd|hkd|twd|thb|vnd|krw|jpy|cny|rmb|aud|cad|nzd|zar|" +
            "ngn|kes|brl|mxn|clp|nok|dkk|isk|czk|huf|bgn|azn|byn|uzs|kgs|tjs|mdl|kr|dhs?"
    private const val IN_FRONT = "$CODES|rs|sek|gel|ron|php"
    private const val BEHIND =
        "$CODES|rs|gel|ron|php|kč|lei|тг|тенге|теңге|сом(?:ов|а)?|сум(?:ов)?|лари|драм(?:ов|а)?|бел\\.? ?руб\\.?|коп(?:еек|ейк[аи])?|цент(?:ов|а)?|cents?|" +
            "rupees?|yen|won|baht|zlotych|złotych|гривень|гривен|гривн[аиі]|шекел[ьяейів]+|шекел|" +
            "שקלים|שקל|דולרים|דולר|יורו|אירו|אגורות|ر\\.س|د\\.إ|د\\.ك|ج\\.م|ريال|درهم|جنيه|دينار"

    /** Feet and seconds are written the same way, but not in hundreds. */
    private const val BIG_BEHIND = "ft|sek"

    private val price = Regex(
        "[$SIGNS]\\s*$AMOUNT|$AMOUNT\\s*[$SIGNS]|(?<![\\p{L}\\d])(?:$IN_FRONT)\\.?\\s*$AMOUNT(?!\\p{L})|$AMOUNT\\s*(?:$BEHIND)(?![\\p{L}\\d])|" +
            "\\d[\\d ]*\\d{2}\\s*(?:$BIG_BEHIND)(?![\\p{L}\\d])",
    )

    /** "3 for 499": nobody writes the currency. A year is something else. */
    private val atTheEnd = Regex("(?<!\\p{L})(?:за|for|only|всего|всього|ב-?|רק)\\s?(?!(?:19|20)\\d\\d$)(?:\\d{3,}|\\d{1,3}(?: \\d{3})+|\\d{1,3}[.,]\\d{2})$")
    private val month = "(?:месяц|мес|год|неделю|місяць|міс|рік|тиждень|month|mo|mth|year|yr|week|wk|annum|monat|jahr|mois|an|mes|año|mese|anno|ay|yıl|miesiąc|rok)"
    private const val CURRENCY = "(?:[$SIGNS]|(?:$BEHIND|₽|руб(?:л[ьяей]+)?\\.?|р\\.?|грн|шек|шах|ש\"ח|ש״ח|שח|zł|tl))"

    /** "299 в месяц", "4.99 a month", "1 month $24.99", but not "3 days a week". */
    private val perMonth = Regex(
        "\\d\\s?$CURRENCY?\\s?(?:/|в|за|на|a|an|per|each|every|pro|im|par|al|por)\\s?$month(?!\\p{L})|\\d\\s?$CURRENCY?\\s?(?:לחודש|בחודש|לשנה|בשנה|לשבוע|לחודשיים)|" +
            "\\d\\s?$CURRENCY?\\s?(?:monthly|yearly|weekly|annually|ежемесячно|ежегодно|каждый месяц|щомісяця)(?!\\p{L})|" +
            "(?<!\\p{L})(?:monthly|yearly|annual(?:ly)?|weekly|months?|years?|weeks?|месяц(?:а|ев)?|недел[яиь]|год(?:а)?|лет|חודש(?:ים)?|שנה|שנתי|חודשי)" +
            "\\s?[-:,]?\\s?(?:[$SIGNS]\\s?\\d|(?:$CODES)\\s?\\d|\\d[\\d.,' ]*$CURRENCY)",
    )

    /** One of these is in everything that [perMonth] finds. Looking for them first is much quicker on a long text. */
    private val times = listOf(
        "месяц", "мес", "год", "лет", "недел", "місяц", "міс", "рік", "тижд", "mo", "mth", "year", "yr", "week", "wk", "an", "jahr", "mes", "año", "ay", "yıl", "miesi",
        "rok", "חודש", "שנה", "שנתי", "שבוע",
    )

    /** Arabic and Persian digits as ours. */
    private fun digits(clean: String): String {
        if (clean.none { it.isDigit() && it !in '0'..'9' }) return clean
        return Clean.short(clean.map { if (it.isDigit()) '0' + Character.digit(it, 10) else it }.joinToString(""))
    }

    fun has(clean: String): Boolean {
        if (clean.none(Char::isDigit)) return false
        latest?.let { (text, answer) -> if (text == clean) return answer }
        return digits(clean).let { Numbers.hasPrice(it) || price.containsMatchIn(it) }.also { latest = clean to it }
    }

    /** Several rules ask about the same text one after the other, and a long one full of numbers takes its time. */
    @Volatile
    private var latest: Pair<String, Boolean>? = null

    fun perMonth(clean: String): Boolean = clean.any(Char::isDigit) && times.any(clean::contains) && perMonth.containsMatchIn(digits(clean))

    private val aMinute = Regex("^\\s?(?:/|a|per|each|за|в|на|pro|por|la|par|al|à la|za|לכל)?\\s?(?:minutes?|minuten?|mins?\\b|минут[ауы]?|мин(?!\\p{L})|хв|לדקה|דקה|minuto|minuta|minutę|dakika|dk(?!\\p{L}))")

    /** "$2.99/min", "90 ₽ за минуту" */
    fun perMinute(clean: String): Boolean {
        val t = digits(clean)
        if (!has(t)) return false
        return (price.findAll(t) + Numbers.price.findAll(t)).any { aMinute.containsMatchIn(t.substring(it.range.last + 1)) }
    }

    /** On a button: "3 for 499" counts, too. */
    fun onButton(clean: String): Boolean = digits(clean).let { has(it) || perMonth(it) || atTheEnd.containsMatchIn(it) }

    /** "$50", "2 x $50", and nothing else. */
    fun isAlone(clean: String): Boolean =
        has(clean) &&
            digits(clean).let { t -> Clean.words(Numbers.price.replace(price.replace(t, " "), " ")).none { w -> w.length > 1 && w.any(Char::isLetter) } }
}
