package com.zqh7y.showonce.brain

/** How two button texts relate to each other, from "the same" to "never the same". */
enum class TextMatch {
    /** Letter by letter the same after cleaning. */
    SAME,

    /** Only counters, prices, times or dates differ: "Inbox (3)" and "Inbox (7)". */
    COUNTER,

    /** The same meaning in other words or another language: "Next" and "Continue". */
    MEANING,

    /** Nearly the same: a filler word more, a plural, a typo. */
    ALMOST,

    /** Only a plain number differs: "Bus 12" and "Bus 14". Probably another thing. */
    NUMBER,

    /** One of the two has no text, so nothing can be said. */
    UNKNOWN,

    /** Written in another alphabet, and the words aren't in the dictionary. Nobody can say if it is the same. */
    FOREIGN,

    /** Different words. */
    OTHER,

    /** Different on purpose: "Follow" and "Unfollow". Kills a candidate whatever else fits. */
    OPPOSITE,
}

/** A text prepared once so that it can be compared often. */
class Label(raw: CharSequence?) {
    private val whole: String = Clean.text(raw)
    val clean: String = whole.trim(' ', '.', '…', ':', '!', ',')

    /** What somebody is called. In many apps a stranger can call himself "Anna." or "Anna!", so only what apps write around names goes. */
    val name: String get() = whole.trim(' ', ',', ':')
    val isEmpty: Boolean get() = clean.isEmpty()
    val steady: String by lazy(LazyThreadSafetyMode.NONE) { Numbers.withoutChanging(clean) }
    val bare: String by lazy(LazyThreadSafetyMode.NONE) { Numbers.without(clean) }
    val words: List<String> by lazy(LazyThreadSafetyMode.NONE) { Clean.words(steady.ifEmpty { clean }) }

    /** The amounts in "Add 250 ml", "Bottle 120 ml" or "Set 7:00". They belong to the name. */
    internal val doses: List<String> by lazy(LazyThreadSafetyMode.NONE) { Compare.doses(clean) }
    internal val reading: Reading by lazy(LazyThreadSafetyMode.NONE) { Meaning.read(words) }

    /** The card, the line or the number that is meant: "2" in "Send, SIM 2". */
    internal val which: String? by lazy(LazyThreadSafetyMode.NONE) { Compare.which(clean) }

    override fun toString(): String = clean
}

object Compare {
    private val negations = setOf(
        "not", "dont", "don", "no", "never", "without", "не", "нет", "без", "לא", "אל", "בלי", "ні", "kein", "keine",
        "nicht", "ne", "pas", "sin", "não", "nao", "non", "nie", "değil", "лише",
    )

    /** Words that change who or how much: "Reply" and "Reply all". */
    private val scopes = setOf(
        "all", "every", "everyone", "everybody", "everything", "both", "forever", "always", "permanently", "group",
        "все", "всех", "всем", "всеми", "каждый", "навсегда", "всегда", "группа", "группе",
        "הכל", "כל", "כולם", "לכולם", "לתמיד", "תמיד", "קבוצה", "усі", "всі", "усім",
        "todos", "todo", "tous", "tout", "alle", "alles", "tutti", "tutto", "hepsi", "herkes", "wszystko",
    )

    /** Small words that turn an English verb around: "log in", "log out". */
    private val particles = setOf("in", "out", "on", "off", "up", "down", "over", "away", "back")

    /** Words that add nothing: "Send" and "Send now". */
    private val fillers = setOf(
        "a", "an", "the", "my", "your", "to", "of", "for", "and", "please", "now", "button", "here", "it", "this",
        "мой", "моя", "мои", "ваш", "ваши", "пожалуйста", "сейчас", "кнопка", "и", "в", "на", "это", "сюда",
        "את", "של", "שלי", "שלך", "עכשיו", "כפתור", "בבקשה", "כאן", "ה", "el", "la", "le", "les", "de", "der",
        "die", "das", "jetzt", "ahora", "maintenant",
    )

    /**
     * In front of a number these say what is done with it. "Reply 12", "Continue, 5 min left" and "Download 45%" aren't here: their numbers
     * change by themselves.
     */
    private val doing = WordList(
        *Meaning.ADD.words, *Meaning.START.words, *Meaning.ON.words, *Meaning.OFF.words, *Meaning.MUTE.words,
        "set", "snooze", "heat", "cool", "warm", "dim", "repeat", "wake", "take", "skip", "book", "remind", "wait", "sleep", "record", "drink", "log",
        "fill", "pour", "increase", "decrease", "raise", "lower", "boil", "brew", "cook", "bake", "walk", "focus", "rest", "eat",
        "reserve", "arrive", "записаться", "запиши*", "забронируй*",
        "поставить", "поставь", "установи*", "задать", "отложи*", "нагре*", "подогре*", "охлади*", "пробежать", "повтори*", "разбуди*", "принять",
        "прими", "выпи*", "записать", "напомни*", "забронировать", "взять", "налить", "увеличить", "уменьшить", "пропустить", "добавь", "начни",
        "הגדר", "קבע", "הזמן", "נודניק", "חמם", "קרר", "חזור על", "העיר", "קח", "שתה", "הזכר", "דלג", "רוץ", "מלא",
        "встанови*", "відкла*", "нагрі*", "повтори*", "розбуди*", "випи*", "нагада*",
        "poner", "repetir", "calentar", "tomar", "régler", "répéter", "chauffer", "stellen", "wiederholen", "heizen", "ayarla", "imposta", "ustaw",
    )

    /** "Add a cup", "Save", "Check in": something is done, whatever page comes after it. */
    internal fun begins(clean: String): Boolean {
        val words = Clean.words(clean)
        return doing.lengthAt(words, 0) > 0 || Meaning.read(words).let { r -> r.meanings.any { it !in leading } && r.rest.size + r.meanings.size <= 5 }
    }

    /** "New alarm", "Edit event": the title of a form. Whoever is called so is nobody, as long as every word of it is one the app knows. */
    internal fun makesOne(title: String): Boolean = Meaning.read(Clean.words(Clean.text(title))).let { r ->
        r.meanings.any { it in making } && (r.rest.isNotEmpty() || r.meanings.any { it !in making }) && r.rest.all { it in things }
    }

    /** "Add a glass", "New": something more comes with it, every time. */
    internal fun adds(name: String): Boolean = Meaning.read(Clean.words(Clean.text(name))).meanings.any { it == Meaning.ADD || it == Meaning.CREATE }

    private val making = setOf(Meaning.ADD, Meaning.CREATE, Meaning.EDIT)

    /** What a form is there for, besides everything that has a page of its own in many apps. */
    private val things = setOf(
        "contact", "event", "note", "task", "reminder", "habit", "entry", "item", "list", "category", "tag", "goal", "recipe", "project", "account",
        "a", "an", "контакт", "событие", "заметка", "заметку", "задача", "задачу", "напоминание", "привычка", "привычку", "запись", "список", "категория",
        "цель", "проект",
        "איש", "קשר", "אירוע", "פתק", "משימה", "תזכורת", "הרגל", "רשימה", "קטגוריה", "מטרה", "подія", "нотатка", "завдання", "нагадування",
    )

    /** Nothing but the name of a place in the app, like "My orders" or "Open settings". */
    internal fun onlyLeads(clean: String): Boolean = Meaning.read(Clean.words(clean)).let {
        it.rest.isEmpty() && it.meanings.isNotEmpty() &&
            it.meanings.all { m -> m in leading }
    }

    private val leading = setOf(
        Meaning.OPEN, Meaning.SHOW, Meaning.SEARCH, Meaning.SETTINGS, Meaning.HOME, Meaning.PROFILE, Meaning.MESSAGES, Meaning.HELP, Meaning.MENU,
        Meaning.OPTIONS, Meaning.PHOTOS, Meaning.MUSIC, Meaning.FILES, Meaning.FOLDER, Meaning.MAP, Meaning.CALENDAR, Meaning.CLOCK, Meaning.ALARM,
        Meaning.TIMER, Meaning.STOPWATCH, Meaning.WEATHER, Meaning.NOTES, Meaning.REMINDER, Meaning.TASKS, Meaning.CONTACTS, Meaning.FRIENDS,
        Meaning.FAMILY, Meaning.GROUP, Meaning.CHANNEL, Meaning.CHAT, Meaning.CHATS, Meaning.MAIL, Meaning.NEWS, Meaning.SPORT, Meaning.STATISTICS,
        Meaning.INFO, Meaning.ABOUT, Meaning.LANGUAGE, Meaning.SOUND, Meaning.NOTIFICATIONS, Meaning.DISPLAY, Meaning.BATTERY, Meaning.STORAGE,
        Meaning.SECURITY, Meaning.PRIVACY, Meaning.ACCOUNT, Meaning.THEME, Meaning.HISTORY, Meaning.RECENT, Meaning.LIBRARY, Meaning.EARNINGS,
        Meaning.ORDERS, Meaning.CART,
    )

    internal fun doses(clean: String): List<String> {
        if (clean.none(Char::isDigit) || !clean.first().isLetter()) return emptyList()
        val words = Clean.words(clean)
        val acts = doing.lengthAt(words, 0) > 0
        // "Play 12 min" and "Continue 5 km": what comes there today is as long as it is.
        if (!acts && Meaning.read(words.take(1)).meanings.any { it in content }) return emptyList()
        return Numbers.doses(clean, acts, sets = level.lengthAt(words, 0) > 0)
    }

    private val content = setOf(Meaning.PLAY, Meaning.NEXT, Meaning.RESUME, Meaning.OPEN, Meaning.SHOW, Meaning.DOWNLOAD)

    /** Things that somebody sets to a part of all they can. */
    private val level = WordList(
        "volume", "brightness", "light", "lamp", "heating", "fan", "speed", "blinds", "tip", "громкость", "яркость", "свет", "лампа", "вентилятор",
        "скорость",
        "жалюзи", "чаевые", "עוצמה", "בהירות", "אור", "מנורה", "טיפ", "гучність", "яскравість", "volumen", "brillo", "luminosité", "lautstärke", "helligkeit",
        "licht", "ses", "parlaklık", "luminosità", "głośność", "jasność",
    )

    /** A single digit right behind such a word never counts anything. "Line 2 of 5" does. */
    private val numbered = Regex(
        "(?<!\\p{L})(?:sim|sim card|sim karte|sim-karte|e?sim|carte sim|tarjeta sim|line|slot|number|сим|сим карта|сим-карта|" +
            "сімка|сімкарта|линия|линии|линию|" +
            "лінія|лінії|номер|номера|слот|סים|כרטיס סים|קו|מספר|línea|linea|número|numero|ligne|numéro|leitung|nummer|hat|numara|numer|linia)" +
            "\\s*[№#:-]?\\s*(\\d)(?![\\d.,:/]*\\d)(?!\\s*(?:of|from|из|з|מתוך|מ-|de|di|von|/|z)(?!\\p{L}))",
    )

    internal fun which(clean: String): String? = if (clean.none(Char::isDigit)) null else numbered.find(clean)?.groupValues?.get(1)

    fun texts(a: Label, b: Label): TextMatch {
        if (a.isEmpty || b.isEmpty) return TextMatch.UNKNOWN
        if (a.clean == b.clean) return TextMatch.SAME
        // "Send, SIM 1" and "Send, SIM 2" are two buttons.
        if (a.which != null && b.which != null && a.which != b.which) return TextMatch.OTHER
        // "10 min" and "20 min" are two choices.
        if (Numbers.isAmount(a.clean) && Numbers.isAmount(b.clean)) return TextMatch.OTHER
        // So are "Add 250 ml" and "Add 500 ml".
        if (a.doses.isNotEmpty() && b.doses.isNotEmpty() && a.doses != b.doses) return TextMatch.OTHER
        // A text that is only a number, like a key of a calculator, is its number.
        if (a.bare.isEmpty() || b.bare.isEmpty()) {
            return if (a.steady.isEmpty() && b.steady.isEmpty()) TextMatch.COUNTER else TextMatch.OTHER
        }
        if (a.steady == b.steady) return TextMatch.COUNTER
        if (a.bare == b.bare) return TextMatch.NUMBER
        if (areOpposite(a, b)) return TextMatch.OPPOSITE
        if (sameMeaning(a, b)) return TextMatch.MEANING
        if (almost(a, b)) return TextMatch.ALMOST
        if ((a.reading.meanings.isEmpty() || b.reading.meanings.isEmpty()) && alphabet(a.bare) != alphabet(b.bare)) return TextMatch.FOREIGN
        return TextMatch.OTHER
    }

    private fun alphabet(s: String): Character.UnicodeScript? =
        s.firstOrNull { it.isLetter() }?.let { Character.UnicodeScript.of(it.code) }

    /** Words like "everyone" and "all" in a text. */
    fun scopesIn(text: String?): List<String> = Label(text).words.filter { it in scopes }.distinct().sorted()

    /** A verb as a title: "Delete" with "For everyone" below it. For "Wi-Fi" with "On" below it, the other line is only news. */
    fun isVerb(title: String?): Boolean = Label(title).reading.meanings.isNotEmpty()

    /** What is asked for in a text field: "Message" and "Message Anna" are the same, "Message" and "Search" aren't. */
    fun hints(a: Label, b: Label): Boolean {
        val m = texts(a, b)
        if (m == TextMatch.OPPOSITE) return false
        // "Name of the street" and "Name of the child" ask for two names.
        if (m == TextMatch.OTHER && Meaning.NAME in a.reading.meanings && Meaning.NAME in b.reading.meanings) {
            val mine = a.reading.rest
            val theirs = b.reading.rest
            if ((mine - theirs.toSet()).isNotEmpty() && (theirs - mine.toSet()).isNotEmpty()) return false
        }
        return m != TextMatch.OTHER || longerForm(a, b) || a.reading.meanings.isNotEmpty() && a.reading.meanings == b.reading.meanings
    }

    fun texts(a: String?, b: String?): TextMatch = texts(Label(a), Label(b))

    /** For names of people and rows. Two nearly equal names are two different people. */
    fun names(a: String?, b: String?): Boolean {
        val x = Label(a)
        val y = Label(b)
        if (x.isEmpty || y.isEmpty) return false
        return x.name == y.name || Numbers.withoutCounter(x.name).let { it.isNotEmpty() && it == Numbers.withoutCounter(y.name) }
    }

    /**
     * The same name, but only without its counter. "Family (3)" may be "Family" with three new messages, and "Anna (2)" is the second
     * Anna. Nobody can tell from the name alone.
     */
    fun onlyByCounter(a: String?, b: String?): Boolean = names(a, b) && Label(a).name != Label(b).name

    /** The same row of a menu in other words or another language. Never enough for a person, see [names]. */
    fun rows(a: String?, b: String?): Boolean = names(a, b) || texts(a, b) == TextMatch.MEANING

    private fun areOpposite(a: Label, b: Label): Boolean {
        val onlyA = a.words.toMutableList().apply { b.words.forEach { remove(it) } }
        val onlyB = b.words.toMutableList().apply { a.words.forEach { remove(it) } }
        if (onlyA.any { it in negations } != onlyB.any { it in negations }) return true
        if (onlyA.any { it in scopes } != onlyB.any { it in scopes }) return true
        // "Log in" and "log out", "check" and "check in". Without a common word it says nothing: "Back" isn't against "Close".
        if (a.words.any { it in b.words && it !in particles && it !in fillers } &&
            onlyA.filter { it in particles } != onlyB.filter { it in particles }
        ) {
            return true
        }
        for (m in a.reading.meanings) for (n in b.reading.meanings) if (Meaning.areOpposite(m, n)) return true
        for (x in onlyA) for (y in onlyB) if (WordForms.opposite(x, y)) return true
        return false
    }

    private fun sameMeaning(a: Label, b: Label): Boolean {
        val ra = a.reading
        val rb = b.reading
        if (ra.meanings.isEmpty() || ra.meanings != rb.meanings) return false
        val restA = ra.rest.filterNot { it in fillers }
        val restB = rb.rest.filterNot { it in fillers }
        // "Send" and "Send message" mean the same. "Open Anna" and "Open Ben" don't.
        return restA.isEmpty() && restB.isEmpty()
    }

    private fun almost(a: Label, b: Label): Boolean {
        val wa = a.words.filterNot { it in fillers }
        val wb = b.words.filterNot { it in fillers }
        if (wa.isEmpty() || wb.isEmpty()) return false
        if (wa.size != wb.size) return false
        return wa.zip(wb).all { (x, y) -> WordForms.sameWord(x, y) || isUnknown(x) && isUnknown(y) && WordForms.typo(x, y) }
    }

    /**
     * "Call Daniel" and "Call Daniela", "Позвонить Валентину" and "Позвонить Валентине": what is done is the same, and the word that differs is
     * one that buttons don't use. A letter inside of it makes another word, and an ending makes another person when the word is written like a name.
     */
    internal fun isOtherName(a: String?, b: String?): Boolean {
        val wa = raw(a)
        val wb = raw(b)
        if (wa.size != wb.size) return false
        return wa.indices.any { k ->
            val x = Clean.text(wa[k])
            val y = Clean.text(wb[k])
            x != y && isUnknown(x) && isUnknown(y) &&
                if (WordForms.sameWord(x, y)) k > 0 && WordForms.isSlavic(x) && wa[k][0].isUpperCase() else WordForms.typo(x, y)
        }
    }

    private fun raw(text: String?): List<String> = text.orEmpty().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }

    /** Two known words that differ in one letter are two words: "ответить" and "отметить". */
    private fun isUnknown(word: String): Boolean = Meaning.read(listOf(word)).meanings.isEmpty()

    /** One of the two is the other one plus a harmless noun: "Send" and "Send message", "Save" and "Save changes". */
    fun longerForm(a: Label, b: Label): Boolean {
        if (a.isEmpty || b.isEmpty || areOpposite(a, b)) return false
        val short = if (a.words.size <= b.words.size) a else b
        val long = if (short === a) b else a
        val s = short.words.filterNot { it in fillers }
        val l = long.words.filterNot { it in fillers }
        if (s.isEmpty() || l.size !in s.size + 1..s.size + 2 || l.subList(0, s.size) != s) return false
        val meant = short.reading.meanings
        // "Delete" and "Delete profile" are two very different buttons.
        if (meant.isEmpty() || meant.any { it in heavy }) return false
        val more = long.reading.meanings - meant
        // "Open profile" shows one. "Open account" and "Add account" begin something new.
        if (l.any { it in accounts } && meant.any { it in begins }) return false
        return long.reading.meanings.containsAll(meant) && more.all { it in nouns } &&
            long.reading.rest.all { it in fillers || it in plainNouns }
    }

    /** "Chats 12" and "Chats 5": a number that stands alone may count something. In "3D" and "2D" it is part of the name. */
    fun mayCount(a: Label, b: Label): Boolean = glued(a) == glued(b)

    private fun glued(l: Label): List<String> = l.words.filter { w -> w.any(Char::isDigit) && w.any(Char::isLetter) }

    private val nouns = setOf(Meaning.MESSAGE, Meaning.MESSAGES, Meaning.PROFILE, Meaning.SETTINGS)
    private val plainNouns = setOf(
        "changes", "page", "screen", "изменения", "страницу", "שינויים", "зміни", "cambios", "modifications", "änderungen",
        "alterações", "modifiche", "değişiklikleri", "zmiany",
    )
    private val begins = setOf(Meaning.OPEN, Meaning.ADD, Meaning.CREATE, Meaning.START)
    private val accounts = setOf("account", "аккаунт", "חשבון", "cuenta", "compte", "konto", "hesap", "conto", "conta")
    private val heavy = setOf(
        Meaning.DELETE, Meaning.REMOVE, Meaning.BLOCK, Meaning.LEAVE, Meaning.UNINSTALL, Meaning.LOGOUT, Meaning.CLOSE, Meaning.STOP,
        Meaning.END,
    )
}

/** Compares single words: beginnings and endings that turn a word around. */
internal object WordForms {
    private val englishPrefixes = listOf("un", "dis", "de", "non", "in", "re", "mis")
    private val slavicPrefixes = listOf(
        "пере", "разъ", "подъ", "отъ", "объ", "раз", "рас", "без", "бес", "воз", "вос", "под", "при", "про", "пре",
        "над", "вы", "от", "об", "за", "на", "не", "до", "из", "ис", "со", "по", "в", "с", "у", "о", "роз", "від", "ви",
    )
    private val englishDone = listOf("ed", "ing", "en")
    private val slavicDone = listOf("ено", "ано", "ено", "ены", "ена", "ен", "аны", "ана", "ан", "ято", "ыто", "лено")
    private val slavicDo = listOf("ить", "ать", "ять", "еть", "уть", "ыть", "ться", "ти", "ите", "айте", "и", "й", "ити", "ати")

    fun opposite(x: String, y: String): Boolean {
        if (x == y) return false
        return prefixDiffers(x, y) || formDiffers(x, y)
    }

    /** "включить" and "выключить", "follow" and "unfollow": same word with another beginning. */
    private fun prefixDiffers(x: String, y: String): Boolean {
        val short = if (x.length <= y.length) x else y
        val long = if (short === x) y else x
        if (short.length >= 3 && long.endsWith(short)) {
            val head = long.removeSuffix(short)
            if (head in englishPrefixes && head != "re" || head in slavicPrefixes) return true
        }
        if (!isSlavic(x) || !isSlavic(y)) return false
        // Another beginning, not the same one with another ending: "сообщения" and "сообщений" are one word.
        val px = slavicPrefixes.filter { x.startsWith(it) && x.length - it.length >= 4 }
        val py = slavicPrefixes.filter { y.startsWith(it) && y.length - it.length >= 4 }
        return px.any { a -> py.any { b -> a != b && sameStart(x.removePrefix(a), y.removePrefix(b), 4) } }
    }

    /** "Mute" and "Muted", "включить" and "включено": to do it, and it is done. */
    private fun formDiffers(x: String, y: String): Boolean {
        if (isSlavic(x) && isSlavic(y)) {
            val doneX = slavicDone.any { x.endsWith(it) }
            val doneY = slavicDone.any { y.endsWith(it) }
            val doX = slavicDo.any { x.endsWith(it) } && !doneX
            val doY = slavicDo.any { y.endsWith(it) } && !doneY
            return ((doneX && doY) || (doneY && doX)) && sameStart(x, y, minOf(x.length, y.length, 5).coerceAtLeast(4))
        }
        if (isLatin(x) && isLatin(y)) {
            val short = if (x.length <= y.length) x else y
            val long = if (short === x) y else x
            val stem = short.removeSuffix("e")
            if (stem.length < 3 || !long.startsWith(stem)) return false
            val tail = long.removePrefix(stem)
            // stopped, stopping
            val doubled = tail.isNotEmpty() && tail.first() == stem.last()
            val end = if (doubled) tail.drop(1) else tail
            return end in englishDone || end == "d"
        }
        return false
    }

    /** The same word in another number or case. Never for short words. */
    fun sameWord(x: String, y: String): Boolean {
        if (x == y) return true
        if (opposite(x, y) || minOf(x.length, y.length) < 4) return false
        return x.none { it.isDigit() } && y.none { it.isDigit() } && stem(x) == stem(y)
    }

    /** One letter differs, and not at the beginning. That is much more often another word than a typo there. */
    fun typo(x: String, y: String): Boolean =
        minOf(x.length, y.length) >= 6 && !opposite(x, y) && x.none { it.isDigit() } && y.none { it.isDigit() } && x[0] == y[0] && x[1] == y[1] &&
            distance(x, y) <= 1

    private val slavicEndings = listOf(
        "иями", "ями", "ами", "ого", "его", "ому", "ему", "ыми", "ими", "иях", "ах", "ях", "ов", "ев", "ей", "ий",
        "ый", "ой", "ая", "яя", "ое", "ее", "ые", "ие", "ию", "ия", "ам", "ям", "ом", "ем", "ую", "юю", "а", "я", "ы", "и",
        "у", "ю", "е", "о", "ь",
    )

    private fun stem(w: String): String = when {
        isSlavic(w) -> slavicEndings.firstOrNull { w.length - it.length >= 4 && w.endsWith(it) }?.let { w.removeSuffix(it) } ?: w
        w.endsWith("ies") && w.length > 5 -> w.dropLast(3) + "y"
        w.endsWith("es") && w.length > 5 && w[w.length - 3] in "sxzh" -> w.dropLast(2)
        w.endsWith("s") && !w.endsWith("ss") && w.length > 4 -> w.dropLast(1)
        else -> w
    }

    private fun sameStart(a: String, b: String, letters: Int): Boolean =
        a.length >= letters && b.length >= letters && a.regionMatches(0, b, 0, letters)

    internal fun isSlavic(w: String): Boolean = w.any { it in 'а'..'я' || it == 'і' || it == 'ї' || it == 'є' || it == 'ґ' }

    private fun isLatin(w: String): Boolean = w.all { it in 'a'..'z' }

    /** Number of letters to change. Stops counting early. */
    fun distance(a: String, b: String): Int {
        if (kotlin.math.abs(a.length - b.length) > 2) return 3
        var before = IntArray(b.length + 1) { it }
        var now = IntArray(b.length + 1)
        for (i in 1..a.length) {
            now[0] = i
            for (j in 1..b.length) {
                val change = before[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                now[j] = minOf(change, before[j] + 1, now[j - 1] + 1)
            }
            val t = before
            before = now
            now = t
        }
        return before[b.length]
    }
}
