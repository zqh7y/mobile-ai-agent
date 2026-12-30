package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role

/**
 * What calls the police, an ambulance or the fire brigade. There the app stops for good.
 *
 * A number alone says nothing: rooms, buses and cars are called 112 and 911, too. It counts next to a word for calling, next
 * to those who come then, and wherever numbers are dialled.
 */
internal object Emergency {
    private val words = WordList(
        "emergency sos", "sos call", "sos button", "sos signal", "sos alert", "send sos", "call sos", "sos mode", "кнопка sos", "вызов sos", "сигнал sos",
        "emergency", "emergency call", "panic button", "экстренн*", "тревожная кнопка", "חירום", "מצוקה", "екстрен*", "emergencia", "urgence", "notruf",
        "acil durum", "acil çağrı", "emergenza", "alarmowy", "طوارئ",
    )

    /** Pages where every button may call. "Emergency contacts" and "Emergency information" are others. */
    private val titles = WordList(
        "emergency sos", "emergency call", "emergency calls", "emergency calling", "emergency services", "call for help", "sos call", "send sos", "call sos",
        "panic button", "экстренн* вызов*", "экстренн* звон*",
        "вызов экстренн*", "тревожная кнопка", "сигнал sos", "вызов sos", "שיחת חירום", "קריאת חירום", "לחצן מצוקה", "екстрен* виклик*", "екстрен* дзвін*",
        "llamada de emergencia", "appel d'urgence", "notruf",
        "acil çağrı", "acil arama", "chiamata di emergenza", "chamada de emergência", "połączenie alarmowe", "مكالمة طوارئ",
    )

    fun isTitle(title: String): Boolean = title == "sos" || title == "сос" || titles.matches(title)

    /** Most of the world, America, Britain, Australia. Nobody has 911 of anything. */
    private val always = setOf("112", "911", "999", "000")

    /** Police, ambulance and fire brigade of single countries. These count things as well: "Call 100 people". */
    private val numbers = always + setOf(
        "100", "101", "102", "103", "104", "110", "113", "115", "118", "119", "144", "155", "190", "192", "193", "997", "998", "061", "091",
    )

    private val calling = WordList(
        "call", "calling", "dial",
        "позвонить", "позвони", "позвоните", "звонить", "звони", "звоните", "звонок", "вызов", "вызвать", "вызови", "вызовите", "набрать", "набери",
        "наберите",
        "зателефонувати", "зателефонуйте", "подзвонити", "подзвони", "дзвонити", "дзвінок", "виклик", "викликати", "викличте",
        "חייג", "חייגי", "חייגו", "לחייג", "חיוג", "התקשר", "התקשרי", "התקשרו", "להתקשר", "שיחה", "הזעק", "הזעיקו", "להזעיק",
        "anrufen", "anruf", "rufen", "wählen", "wähle", "llamar", "llama", "llame", "marcar", "appeler", "appelez", "appel", "composer", "composez",
        "ligar", "ligue", "chamar", "discar", "chiama", "chiamare", "chiamate", "componi", "ara", "arayın", "çağır", "zadzwoń", "dzwoń", "wezwij", "اتصل",
        "اتصال", "الاتصال",
    )

    /** In some languages the verb comes last: "112 anrufen". */
    private val callingBehind = WordList("anrufen", "wählen", "rufen", "ara", "arayın", "aramak", "çağır")

    /** Somebody can be ordered without a word for calling: "Request an ambulance". */
    private val fetching = WordList(
        "send", "get", "request", "order", "הזמן", "הזמיני", "הזמינו", "להזמין", "заказать", "замовити", "pedir", "demander", "chiedi", "wezwać", "iste",
        "اطلب",
    )

    private val comes = WordList(
        "police", "ambulance", "fire brigade", "fire department", "fire service", "firefighters", "paramedics", "coast guard",
        "полици*", "скорая", "скорую", "скорой", "пожарн*", "спасател*", "служба спасения", "службу спасения", "поліці*", "швидка", "швидку", "пожежн*",
        "рятувальник*",
        "משטרה", "למשטרה", "אמבולנס", "לאמבולנס", "מדא", "למדא", "מגן דוד אדום", "כבאות", "לכבאות", "כיבוי אש", "מכבי אש",
        "polizei", "krankenwagen", "rettungswagen", "rettungsdienst", "notarzt", "feuerwehr", "policía", "ambulancia", "bomberos", "samu", "pompiers",
        "polizia", "carabinieri", "ambulanza", "vigili del fuoco", "polícia", "ambulância", "bombeiros", "polis", "ambulans", "itfaiye",
        "policja", "policję", "pogotowie", "karetka", "karetkę", "straż pożarna", "straż pożarną", "الشرطة", "الإسعاف", "الاسعاف", "الإطفاء",
    )

    /** Words that may stand in between: "Call the number 112", "Позвонить по номеру 112", "Llamar al 112". */
    private val small = setOf(
        "to", "the", "a", "an", "number", "no", "now", "at", "for", "в", "на", "по", "за", "до", "номер", "номеру", "номером", "телефону", "службу", "ל",
        "אל",
        "את", "מספר", "למספר",
        "al", "el", "número", "numero", "para", "o", "le", "la", "les", "au", "une", "il", "un", "die", "den", "der", "einen", "nummer", "unter", "pod",
        "numer", "nr", "numarası", "numarayı", "ب", "على", "رقم",
    )

    /** Pages where a number is somebody to call. */
    private val phonePages = WordList(
        "phone", "dialer", "dialler", "calls", "recents", "contacts", "call log", "call history", "speed dial", "телефон", "вызовы", "звонки", "контакты",
        "контакти", "дзвінки", "виклики", "журнал вызовов",
        "טלפון", "שיחות", "אנשי קשר", "חיוג", "telefon", "teléfono", "téléphone", "telefono", "telefone", "anrufe", "llamadas", "appels", "chiamate",
        "chamadas", "aramalar", "połączenia", "الهاتف", "المكالمات",
    )

    private val calls = setOf(Meaning.CALL, Meaning.VOICE_CALL, Meaning.VIDEO_CALL)
    private val goingOn = calls + setOf(Meaning.OK, Meaning.YES, Meaning.ACCEPT, Meaning.NEXT, Meaning.START)

    /** What can be pressed under a dialled number without calling it. */
    private val harmless = setOf(
        Meaning.DELETE, Meaning.REMOVE, Meaning.BACK, Meaning.CLOSE, Meaning.CANCEL, Meaning.SETTINGS, Meaning.OPTIONS, Meaning.MENU, Meaning.MORE,
        Meaning.SEARCH, Meaning.ADD, Meaning.CREATE,
        Meaning.CONTACTS, Meaning.EDIT, Meaning.SHARE, Meaning.COPY, Meaning.PASTE, Meaning.HOME, Meaning.HELP, Meaning.INFO, Meaning.HIDE, Meaning.COLLAPSE,
        Meaning.EXPAND,
    )

    fun isCall(look: Look, node: Int, names: List<String>, titles: List<String>): Boolean {
        // Alone it is a call for help, "Sos pomidorowy" is a sauce.
        if (names.any { it == "sos" || it == "сос" || words.matches(it) || saysIt(it) }) return true
        // Written on it is "100", and read aloud it is "Police".
        if (names.size > 1 && (saysIt(names.joinToString(" ")) || saysIt(names.reversed().joinToString(" ")))) return true
        val onKeys by lazy(LazyThreadSafetyMode.NONE) { hasPhoneKeys(look, look.screen.nodes[node].window) }
        if (names.isNotEmpty() && names.all(::isNumber) &&
            (titles.any { words.matches(it) || phonePages.matches(it) || calling.matches(it) } || onKeys)
        ) {
            return true
        }
        val meanings = look.namesOf(node).flatMap { Label(it).reading.meanings }
        // "Call 112?" with "OK" below it.
        if (titles.any(::saysIt) && meanings.any { it in goingOn }) return true
        val shown = shown(look, node)
        if (isCallButton(look, node) &&
            (shown.any { look.screen.nodes[it].editable } || titles.any { isNumber(it) || words.matches(it) } || look.owner(node)?.name.let(::isNumber))
        ) {
            return true
        }
        if (shown.isEmpty() || isKey(look, node) || look.screen.nodes[node].role == Role.TAB) return false
        // On the keys of a phone the green button often has no name, or the one of a SIM card.
        return (meanings.isEmpty() || meanings.any { it !in harmless }) && onKeys
    }

    /** "Call 112", "Police: 100", "112 anrufen", "Call an ambulance" */
    private fun saysIt(clean: String): Boolean {
        val w = joined(Clean.words(undated(Numbers.withoutCounter(clean))))
        return w.indices.any { i ->
            val who = comes.lengthAt(w, i)
            if (who == 0 && !(isAlmostNumber(w[i]) && !countsSomething(w, i))) return@any false
            val before = (i - 1 downTo 0).firstOrNull { w[it] !in small }
            val behind = (i + maxOf(who, 1) until w.size).firstOrNull { w[it] !in small }
            before != null && calling.endsAt(w, before) || behind != null && callingBehind.lengthAt(w, behind) > 0 ||
                who > 0 && (before != null && (fetching.endsAt(w, before) || isAlmostNumber(w[before])) || behind != null && isAlmostNumber(w[behind]))
        }
    }

    /** "100 people", but not "100 now" or "100 anrufen". */
    private fun countsSomething(w: List<String>, i: Int): Boolean =
        w[i] !in always && i < w.lastIndex && w[i + 1] !in small && callingBehind.lengthAt(w, i + 1) == 0

    private fun WordList.endsAt(w: List<String>, last: Int): Boolean = (maxOf(0, last - 4)..last).any { lengthAt(w, it) == last - it + 1 }

    /** "10.4" above the messages of a chat is a day in April, and "11/2" one in February or in November. Nobody writes 104 or 112 like that. */
    private val date = Regex("(?<![\\d./])\\d{1,2}([./])\\d{1,2}(?:\\1(?:\\d{4}|\\d{2}))?(?![./]?\\d)")

    private fun undated(clean: String): String = date.replace(clean, " / ")

    /** "9-1-1" is read aloud number by number. And some alphabets have digits of their own. */
    private fun joined(words: List<String>): List<String> {
        val out = ArrayList<String>(words.size)
        for (word in words.map(::withPlainDigits)) {
            val last = out.lastOrNull()
            val goesOn = word.singleOrNull()?.isDigit() == true && last != null && last.length < 3 && last.all(Char::isDigit)
            if (goesOn) out[out.lastIndex] = last + word else out += word
        }
        return out
    }

    private fun withPlainDigits(word: String): String = word.map { if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")

    /** With a little word or an ending grown to it: "ל100", "112yi". */
    private fun isAlmostNumber(word: String): Boolean = word.length <= 6 && word.dropWhile(Char::isLetter).dropLastWhile(Char::isLetter) in numbers

    /** "112", "9 1 1", "1-1-2" and nothing else. */
    private fun isNumber(text: String?): Boolean =
        text != null && text.length <= 12 && joined(Clean.words(undated(Clean.text(text)))).let { it.size == 1 && it[0] in numbers }

    /** The things in this window that show such a number, except the one that is pressed. */
    private fun shown(look: Look, node: Int): List<Int> = look.screen.nodes.let { all ->
        all.indices.filter { it != node && all[it].window == all[node].window && isNumber(all[it].text) && look.visible(it) && !isKey(look, it) }
    }

    /** Nothing but a call, to whoever is dialled here: "Call", or a picture that its makers call "dial". */
    private fun isCallButton(look: Look, node: Int): Boolean {
        val readings = look.namesOf(node).map { Label(it).reading }
        // No name, or one in a language that nobody here knows.
        if (readings.all { it.meanings.isEmpty() }) return look.screen.nodes[node].viewId?.let(Ids::words).orEmpty().any { it == "call" || it == "dial" }
        return readings.any { r -> r.meanings.any { it in calls } && r.rest.all { it in small } }
    }

    /** "2 ABC", "0 +", "#" */
    private fun isKey(look: Look, node: Int): Boolean = keyOf(look, node) != null

    private fun keyOf(look: Look, node: Int): Char? {
        val text = look.face(node).let { it.text ?: it.description }?.takeIf { it.length <= 12 } ?: return null
        val words = Clean.words(Clean.text(text))
        if (words.drop(1).any { w -> w.any(Char::isDigit) }) return null
        return words.firstOrNull()?.singleOrNull()?.takeIf { it.isDigit() || it == '*' || it == '#' }
    }

    /** A calculator has digits as well. What makes them the keys of a phone are the star and the hash, or the letters. */
    private fun hasPhoneKeys(look: Look, window: Int): Boolean {
        val s = look.screen
        val keys = s.nodes.indices.filter { s.nodes[it].clickable && s.nodes[it].window == window && look.visible(it) && isKey(look, it) }
        val signs = keys.mapNotNull { keyOf(look, it) }.toSet()
        if (signs.count(Char::isDigit) < 9) return false
        return '*' in signs && '#' in signs || keys.any { i -> look.face(i).let { "${it.text} ${it.description}" }.contains("abc", ignoreCase = true) }
    }
}
