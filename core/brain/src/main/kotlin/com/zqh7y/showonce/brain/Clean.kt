package com.zqh7y.showonce.brain

import java.text.Normalizer
import java.util.Locale

/** "8:30 pm", and the same in Arabic, Greek and the Spanish of America. It comes behind an hour. */
internal const val HALF_DAY = "(?:[AaPp]\\.?[Mm]\\b\\.?|[ap]\\. m\\.|[\u0635\u0645](?!\\p{L})|[\u03c0\u03bc]\\.?\u03bc(?!\\p{L})\\.?)"

/** Makes texts comparable: same letters, same case, no invisible marks. */
object Clean {
    private val spaces = Regex("[\\s\\u00A0]+")
    private val combiningDot = '\u0307'

    /** Korean letters that are only a gap. Java calls them letters. */
    private val fillers = setOf('\u115F', '\u1160', '\u3164', '\uFFA0')

    /** More signs that nobody sees, too far away for one Char. Behind a black flag they say whose flag it is: England or Scotland. */
    private val farAway = Regex("(\\x{1F3F4}[\\x{E0020}-\\x{E007F}]+)|[\\x{E0000}-\\x{E0FFF}\\x{1BCA0}-\\x{1BCA3}\\x{1D173}-\\x{1D17A}]")

    /** So much of the beginning is kept of a long text, and as much of its end. No button and no name is longer. */
    private const val HALF = 400
    private const val GAP = " … "

    /** So much of an endless number is kept at each end. Every sign more costs the search for prices time. */
    private const val ENDS = 10

    /** Longer than any card, account or phone number that a person writes. */
    private val endless = Regex("[\\d\\s.,:;'’/()+*#=_-]{41,}")

    /**
     * What is looked at of a text. A page can show a number with a million digits, and searching that for prices would keep the
     * phone busy for minutes. What was cut once stays as it is.
     */
    fun short(raw: String): String {
        if (raw.length <= 40) return raw
        val t = if (raw.length <= 2 * HALF + GAP.length) raw else raw.take(HALF) + GAP + raw.takeLast(HALF)
        return endless.replace(t) { it.value.take(ENDS) + it.value.takeLast(ENDS) }
    }

    /** Cleaned text, or an empty string. */
    fun text(raw: CharSequence?): String {
        if (raw.isNullOrBlank()) return ""
        val cut = short(raw.toString())
        val ascii = cut.all { it.code in 32..126 }
        val normal = if (ascii) cut else Normalizer.normalize(cut, Normalizer.Form.NFKC)
        val lower = (if (ascii) normal else farAway.replace(normal) { it.groups[1]?.value.orEmpty() }).lowercase(Locale.ROOT)
        val out = StringBuilder(lower.length)
        for (c in lower) {
            when {
                ascii -> out.append(c)
                c.isWhitespace() || c in fillers -> out.append(' ')
                c == 'ё' -> out.append('е')
                c == 'ı' -> out.append('i')
                c == combiningDot || isInvisible(c) || isVowelPoint(c) -> Unit
                c == '’' || c == '‘' || c == 'ʼ' || c == '`' -> out.append('\'')
                c == '–' || c == '—' || c == '−' || c == '‑' || c == '‐' -> out.append('-')
                else -> out.append(c)
            }
        }
        return spaces.replace(out, " ").trim()
    }

    /** Words of a cleaned text. A text made only of signs, like "+", counts as one word. */
    fun words(clean: String): List<String> {
        if (clean.isEmpty()) return emptyList()
        val out = ArrayList<String>(4)
        val word = StringBuilder()
        for (c in clean) {
            if (c.isLetterOrDigit()) {
                word.append(c)
            } else if (c == '\'' || c == '"' || c == '״' || c == '׳') {
                continue
            } else if (word.isNotEmpty()) {
                out += word.toString()
                word.clear()
            }
        }
        if (word.isNotEmpty()) out += word.toString()
        return out.ifEmpty { listOf(clean) }
    }

    /** With these two signs "on" can be made to look like "no". They change nothing else, and nobody types them. */
    fun upright(text: String): String = text.filterNot { it == '\u202D' || it == '\u202E' }

    private fun isInvisible(c: Char): Boolean =
        c in '\u200B'..'\u200F' || c in '\u202A'..'\u202E' || c in '\u2060'..'\u2069' ||
            c == '\uFEFF' || c == '\u00AD' || c == '\u061C' || c == '\u034F' || c == '\u17B4' || c == '\u17B5' || c == '\u2065' ||
            c in '\u180B'..'\u180F' || c in '\uFE00'..'\uFE0F' || c in '\uFFF0'..'\uFFF8' || c.isISOControl()

    /** Hebrew and Arabic vowel signs. The same word is written with and without them. */
    private fun isVowelPoint(c: Char): Boolean = c in '\u0591'..'\u05C7' || c in '\u064B'..'\u0652'
}

/** A cleaned text, and the same without its numbers. To find those takes longer than anything else that is done with a text. */
internal class Plain(raw: CharSequence?) {
    val clean = Clean.text(raw)
    val bare by lazy(LazyThreadSafetyMode.NONE) { Numbers.without(clean) }
}

/** Numbers, prices, times and dates inside a text. They change all the time and don't change the meaning. */
object Numbers {
    private const val CURRENCY_SIGNS = "₪$€£₽₴₺₸¥₹₩₫฿"
    private const val CURRENCY_WORDS =
        "ils|nis|usd|eur|gbp|rub|rur|uah|try|pln|chf|kzt|руб(?:л[ьяей]+)?|р|грн|zl|zł|tl|шек(?:ел[ьяей]+)?|шах|" +
            "ש\"ח|ש״ח|שח|dollars?|euros?|shekels?|pounds?|долл(?:ар[аов]*)?|евро"
    private const val AMOUNT = "\\d(?:[\\d.,' ]*\\d)?"

    /** Words that also stand in front of an amount. "Try 3 filters" is no price in Turkish lira. */
    private const val CURRENCY_BEFORE = "ils|nis|usd|eur|gbp|rub|rur|uah|pln|chf|kzt|ש\"ח|ש״ח|שח"

    val price = Regex(
        "(?:[$CURRENCY_SIGNS]|(?<![\\p{L}\\d])(?:$CURRENCY_BEFORE)(?![\\p{L}\\d])\\.?)\\s*$AMOUNT|" +
            "$AMOUNT\\s*(?:[$CURRENCY_SIGNS]|(?:$CURRENCY_WORDS)(?![\\p{L}\\d])\\.?)|" +
            // "TRY 49" is a price, "Try 3 filters" isn't.
            "(?<![\\p{L}\\d])(?:try|zl|zł|tl)\\s*$AMOUNT(?![\\d.,' ]*\\p{L})",
    )

    private const val MONTHS =
        "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sept?(?:ember)?|oct(?:ober)?|" +
            "nov(?:ember)?|dec(?:ember)?|янв(?:ар[ья])?|фев(?:рал[ья])?|мар(?:та?)?|апр(?:ел[ья])?|ма[йя]|июн[ья]?|" +
            "июл[ья]?|авг(?:уста?)?|сен(?:т(?:ябр[ья])?)?|окт(?:ябр[ья])?|ноя(?:б(?:р[ья])?)?|дек(?:абр[ья])?|" +
            "ב?ינואר|ב?פברואר|ב?מרץ|ב?אפריל|ב?מאי|ב?יוני|ב?יולי|ב?אוגוסט|ב?ספטמבר|ב?אוקטובר|ב?נובמבר|ב?דצמבר"

    /** Without the shortest ones: "do" is a Thursday in German, and in English it is a verb. */
    private const val WEEKDAYS =
        "sun(?:day)?|mon(?:day)?|tue(?:s(?:day)?)?|wed(?:nesday)?|thu(?:r(?:s(?:day)?)?)?|fri(?:day)?|sat(?:urday)?|" +
            "воскресенье|понедельник|вторник|сред[ау]|четверг|пятниц[ау]|суббот[ау]|вс|пн|вт|ср|чт|пт|сб|" +
            "יום\\s+(?:ראשון|שני|שלישי|רביעי|חמישי|שישי|שבת|[א-ו]['׳]?)|שבת|[א-ו]['׳]|" +
            "неділя|понеділок|вівторок|серед[ау]|четвер|п'ятниц[яю]|субот[ау]|" +
            "domingo|lunes|martes|miércoles|jueves|viernes|sábado|sonntag|montag|dienstag|mittwoch|donnerstag|freitag|samstag|" +
            "dimanche|lundi|mardi|mercredi|jeudi|vendredi|samedi|pazar|pazartesi|salı|çarşamba|perşembe|cuma|cumartesi"
    private val weekday = Regex("^(?:$WEEKDAYS)\\.?$")

    /** "Tue": the name of a weekday and nothing else. */
    fun isWeekday(clean: String): Boolean = weekday.matches(clean)

    private const val DAY_BEFORE = "(?:(?<!\\p{L})(?:$WEEKDAYS)\\.?,?\\s+)?"
    private const val DAY_BEHIND = "(?:,?\\s*\\(?(?<!\\p{L})(?:$WEEKDAYS)(?!\\p{L})\\)?)?"

    /** 25 december, dec 25, 2026, friday 25 december, fri 25 */
    private val days = listOf(
        Regex("$DAY_BEFORE(?<!\\d)\\d{1,2}\\.?\\s*(?:$MONTHS)(?!\\p{L})\\.?(?:,?\\s*\\d{4})?$DAY_BEHIND"),
        Regex("$DAY_BEFORE(?<!\\p{L})(?:$MONTHS)\\.?\\s*\\d{1,2}(?!\\d)(?:,?\\s*\\d{4})?$DAY_BEHIND"),
        Regex("(?<!\\p{L})(?:$WEEKDAYS)\\.?,?\\s*\\d{1,2}(?![\\d\\p{L}]|[.,:]\\d)"),
    )

    /** Does it name a day, like "17 December, free" or "Mon 14"? */
    fun hasDay(clean: String): Boolean = clean.any { it.isDigit() } && (days + numericDays).any { it.containsMatchIn(clean) }

    // 25.12.2026, 2026-12-25
    private val numericDays = listOf(
        Regex("(?<!\\d)\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}(?!\\d)"),
        Regex("(?<!\\d)\\d{4}[./-]\\d{1,2}[./-]\\d{1,2}(?!\\d)"),
    )

    /** "12.3K", "1,1 млн": so many people did it that the app doesn't write the number out. */
    private const val THOUSANDS = "k|к|тыс\\.?|тис\\.?|tys\\.?|tsd\\.?|bin|mil|אלף"
    private const val MILLIONS = "m|b|м|млн\\.?|млрд\\.?|mln\\.?|mio\\.?|mn|mrd\\.?|mi|מיליון"

    /** What is counted below a post or a film. Behind another word "14K" may be the gold of a ring. */
    private const val CHEERED =
        "likes?|comments?|views?|shares?|followers?|saves?|reposts?|plays?|repl(?:y|ies)|subscribers?|favou?rites?|people|users|" +
            "лайк|отмет|коммент|просмотр|подпис|репост|ответ|лайків|перегляд|коментар|לייק|תגוב|צפיו|שיתופ|עוקב|" +
            "me gusta|comentario|visualiza|j'aime|commentaire|vues|gefällt|kommentar|aufruf"

    /** What changes by itself, and signs of which it needs at least one. Most texts have none of them, and nobody has to search there. */
    private val changing = listOf(
        price to null,
        Regex("(?<![\\p{L}\\d.,])\\d+(?:[.,]\\d+)?\\s?(?:$THOUSANDS|$MILLIONS)(?=\\s+(?:other |других )?(?:$CHEERED))") to null,
        Regex("(?<![\\p{L}\\d.,])\\d+[.,]\\d+\\s?(?:$THOUSANDS)(?![\\p{L}\\d])") to ".,",
        // 25.12.2026 before the times, or 25.12 would be one
        Regex("(?<!\\d)\\d{1,2}\\.\\d{1,2}\\.\\d{2,4}(?!\\d)") to ".",
        // 8:30, 08:30 pm, 8 am
        Regex("(?<!\\d)\\d{1,2}[.:]\\d{2}(?::\\d{2})?\\s*(?:$HALF_DAY)?(?![\\d\\p{L}])") to ".:",
        Regex("(?<!\\d)\\d{1,2}\\s*[ap]\\.?m\\.?(?!\\p{L})") to "m",
        // 2026-12-25, 12/25
        Regex("(?<!\\d)\\d{1,4}[./-]\\d{1,2}(?:[./-]\\d{2,4})?(?!\\d)") to "./-",
        days[0] to null,
        days[1] to null,
        days[2] to null,
        // (3), 99+, 45%
        Regex("[(\\[]\\s*\\d[\\d.,]*\\+?\\s*[)\\]]") to "([",
        Regex("(?<!\\d)\\d+\\+(?!\\d)") to "+",
        Regex("(?<!\\d)\\d+(?:[.,]\\d+)?\\s*%") to "%",
        // 3 messages, 12 new, 1,204 followers
        Regex("^\\d[\\d.,']*(?=\\s+\\p{L})") to null,
        // messages: 3
        Regex("(?<=[•·:|])\\s*\\d+$") to "•·:|",
    )
    private val any = Regex("\\d+(?:[.,]\\d+)*")

    private val count = Regex("\\d{1,3}(?:[., ']?\\d{3})*\\+?|\\d+(?:[.,]\\d+)?\\s?(?:$THOUSANDS|$MILLIONS)\\+?")

    private val millions = Regex(MILLIONS)

    /** "97", "1,204", "12.3K" and nothing else. */
    fun isCount(clean: String): Boolean = count.matches(clean)

    private val anyCount = Regex("(?<![\\p{L}\\d.,])(?:\\d+(?:[.,]\\d+)?\\s?(?:$THOUSANDS|$MILLIONS)|\\d{1,3}(?:[., ']?\\d{3})*)\\+?(?![\\p{L}\\d])")

    /** "like, 12.3k" and "like, 841" are both "like,". */
    fun withoutCount(clean: String): String = anyCount.replace(clean, " ").let(::tidy)

    /** About how many that are, or null when it is no count. */
    fun sizeOf(clean: String): Double? {
        if (!isCount(clean)) return null
        val letters = clean.dropWhile { !it.isLetter() }
        if (letters.isEmpty()) return clean.filter(Char::isDigit).toDoubleOrNull()
        return clean.takeWhile { !it.isLetter() }.trim().replace(',', '.').toDoubleOrNull()?.times(if (millions.matches(letters.trimEnd('+'))) 1e6 else 1e3)
    }

    /** The same text is often asked about several times in a row. */
    @Volatile
    private var latest: Pair<String, String>? = null

    /** The text without parts that change by themselves: counters, prices, times, dates. */
    fun withoutChanging(clean: String): String {
        if (clean.none { it.isDigit() }) return clean
        latest?.let { (text, answer) -> if (text == clean) return answer }
        var t = clean
        for ((part, signs) in changing) if (signs == null || t.any { it in signs }) t = part.replace(t, " ")
        return tidy(t).also { latest = clean to it }
    }

    private const val UNITS =
        "x|sec(?:onds?)?|s|min(?:s|utes?)?|m|h|hrs?|hours?|d|days?|weeks?|months?|years?|km|mi|kg|g|lbs?|kb|mb|gb|tb|px|p|%|fps|hz|" +
            "с|сек(?:унд[аы]?)?|мин(?:ут[аы]?)?|ч|час(?:а|ов)?|дн|день|дня|дней|нед(?:ел[яьи])?|мес(?:яц(?:а|ев)?)?|год|года|лет|км|кг|г|м|гб|мб|" +
            "שניות|שנייה|שנ|מ|מטר|מטרים|דק|דקות|דקה|שע|שעה|שעות|יום|ימים|שבוע|שבועות|חודש|חודשים|שנה|שנים|ק\"מ|ק\"ג|хв|год|sek|std|stunden?|heures?|jours?|horas?|días?|dk|saat"

    /** These never say how long ago something was. */
    private const val MORE_UNITS = "ml|cl|dl|l|oz|°c?|°f|times|kcal|cal|мл|л|раза?|ккал|градус(?:а|ов)?|מ\"ל|מל|ליטר|פעמים|מעלות|veces|fois"
    private val amount = Regex("^[+-]?\\d[\\d.,:/]*\\s*(?:$UNITS|$MORE_UNITS)[.'׳]?$")

    /** A clock time, or a number with what it counts. Not when it says how much is left or how long ago it was. */
    private val dose = Regex(
        "(?<![\\d\\p{L}.,:])(?:\\d{1,2}[.:]\\d{2}(?:\\s*$HALF_DAY)?|\\d+(?:[.,]\\d+)?\\s*(?:$UNITS|$MORE_UNITS))(?![\\d\\p{L}:%])" +
            "(?!\\.?\\s+(?:left|ago|remaining|to go|осталось|назад|тому|נותרו|נותר))",
    )
    private val loneNumber = Regex("^\\D*?(?<![\\p{L}(\\[])(\\d+)$")

    private val percent = Regex("(?<![\\d\\p{L}.,:])\\d+(?:[.,]\\d+)?\\s*%")

    /** Behind these a number says how things are right now: "Car, 24 min", "Next train in 5 min". */
    private val news = Regex("[,•·|(\\[]|(?<!\\p{L})(?:in|через|за|בעוד|dans|en|tra|za)\\s*$")

    /** Nothing gets more or less of these by itself. */
    private val cup = Regex("(?:ml|cl|dl|oz|мл|מ\"ל|מל)$")

    /** Tomorrow it is the next one: "Start lesson 13", "Начать день 13". */
    private val inOrder = Regex(
        "(?<!\\p{L})(?:lesson|day|chapter|level|episode|week|unit|part|step|stage|session|exercise|workout|module|урок|день|глав[ау]|уровень|серию|неделю|" +
            "часть|шаг|этап|тренировку|упражнение|שיעור|יום|פרק|רמה|שלב|שבוע|אימון|день|розділ|рівень|тиждень|lección|día|capítulo|nivel|leçon|jour|chapitre|" +
            "niveau|lektion|tag|kapitel|stufe|ders|gün|bölüm|lezione|giorno|lekcj[aęi]|dzień)\\s+\\d+$",
    )

    /**
     * How much a button does when it says so: "250 ml", "20°". Nothing of that changes by itself, as the 3 in "Inbox (3)" does.
     * @param acts it begins with a word for doing something. Then "7:00" counts as well, and the 2 in "Add 2", but only alone at the end
     * @param sets "Volume 20%". "Download 45%" is only how far it is
     */
    internal fun doses(clean: String, acts: Boolean, sets: Boolean): List<String> {
        fun isSo(m: MatchResult) = acts || cup.containsMatchIn(m.value) ||
            m.value.any { it.isLetter() || it == '°' } && !news.containsMatchIn(clean.take(m.range.first))
        val all = (dose.findAll(clean).filter(::isSo) + (if (acts || sets) percent.findAll(clean) else emptySequence()))
            .map { it.value.filterNot { c -> c == ' ' || c == '.' && it.value.none { x -> x.isLetter() } }.trimStart('0') }.toList()
        return all.ifEmpty { listOfNotNull(loneNumber.find(clean)?.groupValues?.get(1)?.takeIf { acts && !inOrder.containsMatchIn(clean) }) }
    }

    /** "10 min", "1.5x", "720p": the number is the name of the button, not a counter on it. */
    fun isAmount(clean: String): Boolean = clean.length <= 16 && amount.matches(clean)

    private const val HOUR = "\\d{1,2}[.:]\\d{2}(?:\\s*(?:am|pm))?"
    private val hour = Regex("^$HOUR(?:\\s*[-–—]\\s*$HOUR)?$")

    /** "11:30" or "11:30 – 13:00" and nothing else. */
    fun isHour(clean: String): Boolean = hour.matches(clean)

    private val ago = Regex("^(?:לפני\\s+|vor\\s+|hace\\s+|il y a\\s+|há\\s+)?(?:\\d+|a|an)\\s*(?:$UNITS)[.'׳]?(?:\\s+(?:ago|назад|тому))?$")
    private val newsWords = setOf(
        "now", "just now", "today", "yesterday", "online", "сейчас", "только что", "сегодня", "вчера", "в сети", "онлайн",
        "עכשיו", "הרגע", "היום", "אתמול", "מחובר",
        "heute", "gestern", "gerade eben", "hoy", "ayer", "aujourd'hui", "hier", "щойно", "сьогодні", "вчора",
        "учора", "hoje", "ontem", "agora mesmo", "oggi", "ieri", "bugün", "dün", "dziś", "dzisiaj", "wczoraj", "vandaag", "gisteren", "idag", "i dag",
        "igår", "i går", "اليوم", "أمس",
    )

    private val nowWords = setOf("now", "online", "сейчас", "в сети", "онлайн", "עכשיו", "מחובר")
    private val clock = Regex("(?<!\\d)\\d{1,2}:\\d{2}(?![\\d\\p{L}])")

    /** Does it say when something was? "12:30", "yesterday", "received today at 9:05", "Dec 24", "5 min ago". */
    fun hasTime(clean: String): Boolean = clean in newsWords && clean !in nowWords || isWeekday(clean) || ago.matches(clean) && !isAmount(clean) ||
        clean.any(Char::isDigit) && (clock.containsMatchIn(clean) || hasDay(clean))

    /** "2 hours ago", "yesterday", "12:30": true today and wrong tomorrow. Nothing is known by such a text. */
    fun isNews(clean: String): Boolean = clean.isEmpty() || clean in newsWords || withoutChanging(clean).isEmpty() || ago.matches(clean)

    /** Nothing but a day of the calendar, like "Dec 21". A time is something else: "07:00" is what an alarm is called. */
    fun isOnlyDay(clean: String): Boolean = clean.any(Char::isDigit) && hasDay(clean) && withoutChanging(clean).isEmpty()

    private val counters = listOf(
        Regex("[(\\[]\\s*\\d[\\d.,]*\\+?\\s*[)\\]]\\s*$"),
        Regex("(?<!\\d)\\d+\\+$"),
        Regex("(?<=[•·|])\\s*\\d+$"),
    )

    /** For names: only a counter at the very end may go. "12 Baker Street" and "14 Baker Street" are two houses. */
    fun withoutCounter(clean: String): String = if (clean.none { it.isDigit() }) clean else counters.fold(clean) { t, r -> r.replace(t, " ") }.let(::tidy)

    /** The text without any digits at all. */
    fun without(clean: String): String {
        if (clean.none { it.isDigit() }) return clean
        return tidy(any.replace(withoutChanging(clean), " "))
    }

    /**
     * The name of a choice without what is surely news about it: "Car, 24 min", "Headphones, 65%", "Inbox (5)", "Express, arrives 17:35". Any
     * other number says which one it is: "Visa, 1234", "SIM 2, 0501234567", "Room, 12", "Reminder, 7:00", "Water, 250 ml".
     */
    fun withoutNews(clean: String): String {
        if (clean.none { it.isDigit() }) return clean
        val parts = clean.replace(fewBehind, "").split(Regex("[,;]\\s+|\\s+[·•|–-]\\s+"))
        return (parts.take(1) + parts.drop(1).filterNot { p -> newsOfChoice.any { it.matches(p) } }).joinToString(", ")
    }

    /** "Inbox (5)", "News (99+)", "Mail (1,204)". Four figures in a row are the end of a card. */
    private val fewBehind = Regex("\\s*[(\\[]\\s*\\d{1,3}(?:[.,]\\d{3})*\\+?\\s*[)\\]]$")
    private const val HOW_FAR =
        "s|sec|min(?:s|utes?)?|m|h|hrs?|hours?|days?|km|mi|miles?|%|°[cf]?|с|сек|мин(?:ут[аы]?)?|ч|час(?:а|ов)?|дн|день|дня|дней|км|м|דק|דקות|דקה|שעה|" +
            "שעות|ק\"מ|מ|хв|год|std|stunden?|heures?|horas?|dk|saat"
    private val long =
        Regex(
            "(?:about |around |ca\\.? |circa |около |примерно |כ-?|בערך |etwa |unos |environ |około |yaklaşık )?(?:\\d+(?:[.,]\\d+)?\\s*(?:$HOW_FAR|sa|minut\\p{L}*)\\.?\\s*){1,2}",
        )

    /** "38 min", "about 4 minutes", "2 h 31 min" */
    fun isHowLong(clean: String): Boolean = long.matches(clean)

    private const val COUNTED =
        "tasks?|items?|messages?|photos?|songs?|tracks?|files?|notes?|e?mails?|episodes?|members?|people|devices?|videos?|new|unread|open|задач[аи]?|" +
            "сообщени[ейяй]+|фото|песен|песн[яи]|файл(?:а|ов)?|замет(?:ок|ка|ки)|пис(?:ем|ьмо|ьма)|участник(?:а|ов)?|устройств[ао]?|нов(?:ых|ое|ая)|" +
            "משימות|הודעות|תמונות|שירים|קבצים|חדשות|חדשים"
    private val counted = Regex("\\d[\\d.,]*\\+? (?:$COUNTED)")

    /** "3 messages", "12 new": how much there is to see. It says nothing about what a press takes. */
    fun isCounted(clean: String): Boolean = counted.matches(clean)

    private const val HOUR_OR_LONG = "\\d{1,2}[.:]\\d{2}(?:\\s*$HALF_DAY)?|\\d+(?:[.,]\\d+)?\\s*(?:$HOW_FAR)"
    private val newsOfChoice = listOf(
        Regex("(?:in |через |за |בעוד )?(?:\\d+(?:[.,]\\d+)?\\s*(?:$HOW_FAR)\\.?\\s*){1,2}(?:away|left|ago|remaining|осталось|назад|charged|battery)?"),
        Regex("\\d{1,3}(?:[.,]\\d{3})*\\+? (?:new |unread |нов(?:ых|ое|ая) )?(?:$COUNTED)"),
        Regex(
            "(?:arrives?|arriving|arrival|until|till|leaves|left|eta|ready|updated|battery|прибытие|прибудет|приедет|до|осталось|обновлено|заряд|עד|" +
                "מגיע|נותרו)" +
                "(?: (?:at|in|by|в|через|ב))?:? (?:$HOUR_OR_LONG)",
        ),
    )

    fun hasPrice(clean: String): Boolean = clean.any { it.isDigit() } && price.containsMatchIn(clean)

    private fun tidy(t: String): String = t.replace(Regex("\\s+"), " ").trim(' ', ',', ':', '·', '•', '-', '|', '/')
}
