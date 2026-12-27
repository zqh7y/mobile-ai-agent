package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role

/**
 * "Slide to pay", "Проведите, чтобы подтвердить". Apps build a slider where a press by accident would be bad. So what is
 * done with one is done for good, and stays the user's.
 */
internal object Slides {
    private val sliding = WordList(
        "slide", "swipe", "drag", "проведите", "проведи", "провести", "сдвиньте", "сдвинь", "сдвинуть", "смахните", "смахни", "потяните", "потяни", "передвиньте", "передвинь", "перетащите",
        "перетащи", "свайп*",
        "החלק", "החליקי", "החליקו", "להחליק", "הזז", "הזיזי", "הזיזו", "גרור", "גררי", "גררו", "проведіть", "зсуньте", "посуньте", "змахніть", "перетягніть", "пересуньте", "потягніть",
        "wischen", "wische", "schieben", "schiebe", "ziehen", "ziehe", "streichen", "streiche", "desliza*", "deslice", "deslize", "arrastr*", "arrast*", "gliss*", "balay*", "scorri",
        "scorrere", "trascina*",
        "kaydır*", "sürükle*", "przesuń", "przeciągnij", "veeg", "vegen", "schuif", "اسحب", "مرر",
    )

    /** These are also things: "Delete slide", "Slide order". Then no word says where to or what for. */
    private val alsoThings = WordList("slide", "swipe", "drag", "החלק", "schieben", "ziehen", "streichen")

    private val upright = WordList(
        "up", "down", "upwards", "downwards", "вверх", "вниз", "למעלה", "למטה", "вгору", "догори", "oben", "unten", "nach oben", "nach unten", "arriba", "abajo", "haut", "bas", "lalto",
        "alto", "basso", "cima",
        "baixo", "yukarı*", "aşağı*", "górę", "dół", "للأعلى", "لأعلى",
    )
    private val sideways = WordList(
        "right", "left", "across", "over", "all the way", "to the end", "вправо", "влево", "направо", "налево", "до конца", "ימינה", "שמאלה", "עד הסוף", "праворуч", "ліворуч",
        "nach rechts", "nach links",
        "derecha", "izquierda", "droite", "gauche", "destra", "sinistra", "direita", "esquerda", "sağa", "sola", "prawo", "lewo", "اليمين", "اليسار", "لليمين", "لليسار",
    )

    /** What follows is what it is for. */
    private val markers = WordList("to", "for", "чтобы", "для", "щоб", "כדי", "zum", "zur", "um", "para", "pour", "per", "için", "aby", "żeby", "by", "om")

    /** Words between the sliding and what it is for. */
    private val between = WordList(
        "the", "a", "an", "and", "or", "then", "from", "here", "this", "it", "your", "with", "finger", "button", "arrow", "slider", "icon", "handle", "knob", "circle", "bar", "screen",
        "side", "the end", "edge",
        "hold", "release", "now", "please", "в", "на", "по", "до", "и", "а", "затем", "сторону", "сюда", "здесь", "пальцем", "палец", "кнопку", "ползунок", "бегунок", "стрелку", "слайдер",
        "экран*", "слева",
        "справа", "снизу", "сверху", "את", "על", "הכפתור", "האצבע", "החץ", "הסמן", "כאן", "מימין", "משמאל", "לצד", "і", "та", "повзунок", "nach", "zu", "den", "die", "das", "der", "regler",
        "knopf", "pfeil", "sie",
        "hier", "bitte", "hacia", "la", "el", "botón", "dedo", "aquí", "y", "vers", "le", "à", "bouton", "doigt", "ici", "curseur", "verso", "il", "pulsante", "dito", "qui", "o", "botão",
        "aqui", "doğru", "düğme*",
        "butonu", "w", "do", "palcem", "przycisk", "suwak", "الزر", "من", "إلى", "نحو",
    )

    /** Done for good, or on the way to somebody else. */
    private val final = WordList(
        "confirm*", "order", "call", "dial", "answer", "accept*", "agree*", "send*", "submit*", "start", "begin", "finish*", "end", "complete*", "stop", "delete*", "erase*", "reset*",
        "wipe", "online", "offline",
        "go live", "arrive*", "arrival", "pick up", "pickup", "drop off", "dropoff", "deliver*", "power off", "turn off", "switch off", "shut down", "restart", "reboot", "book", "reserve*",
        "request*", "sign",
        "approve*", "authori*", "activate*", "verify*", "bid", "register", "join", "sell", "trade", "check in", "check out", "clock in", "clock out", "publish", "post", "execute", "pay*",
        "подтверд*", "подтвержд*", "заказ*", "оформ*", "вызов*", "вызва*", "звон*", "позвон*", "набрать", "ответ*", "приня*", "прием*", "отправ*", "послать", "нача*", "начин*", "старт*",
        "заверш*", "законч*",
        "оконч*", "останов*", "стоп", "прекрат*", "удал*", "стереть", "сброс*", "линию", "онлайн", "офлайн", "оффлайн", "прибы*", "приеха*", "на месте", "забрал*", "выключ*", "отключ*",
        "активир*", "активац*",
        "соглас*", "подпис*", "заброниров*", "брониров*", "проверк*",
        "לאישור", "לאשר", "אישור", "להזמנ*", "להזמין", "הזמנה", "לחיוג", "לחייג", "להתקשר", "לשיחה", "לענות", "למענה", "לקבל*", "לשלוח", "לשליח*", "להתחיל", "להתחל*", "לתחילת", "לסיים",
        "לסיום", "לעצור", "לעציר*",
        "למחוק", "למחיק*", "לכיבוי", "לכבות", "לאיסוף", "להגעה", "הגעתי", "לביצוע", "לרכיש*",
        "підтверд*", "підтвердж*", "замов*", "виклик*", "дзвін*", "дзвон*", "подзвон*", "зателефон*", "відпов*", "прийн*", "надісл*", "відправ*", "поча*", "розпоч*", "закінч*", "зупин*", "видал*",
        "bestätig*", "bestell*", "anruf*", "anzurufen", "anzunehmen", "annehm*", "annahme", "beantwort*", "senden", "starten", "beginnen", "beend*", "abschließ*", "stoppen", "lösch*",
        "ausschalt*", "buchen", "buchung",
        "akzeptier*", "bezahl*", "zahlung", "kauf*",
        "pedir", "pedido", "ordenar", "llamar", "llamada", "contestar", "responder", "acept*", "enviar", "iniciar", "comenzar", "empezar", "finaliz*", "terminar", "complet*", "detener",
        "elimin*", "borrar", "apagar",
        "reserv*", "solicit*", "pagar*",
        "command*", "appel*", "répond*", "envoy*", "démarr*", "commenc*", "terminer", "arrêt*", "supprim*", "éteindre", "réserv*", "valid*",
        "conferm*", "ordin*", "chiam*", "rispond*", "accett*", "inviare", "inizi*", "avviare", "terminare", "prenot*", "spegn*", "acquist*",
        "ligar", "chamar", "atender", "aceit*", "começar", "conclu*", "excluir",
        "onay*", "sipariş*", "aramak", "cevapla*", "yanıtla*", "kabul*", "gönder*", "başla*", "bitir*", "tamamla*", "durdur*", "silmek", "kapat*", "öde*", "satın*",
        "potwierd*", "zamów*", "zamawia*", "zadzwo*", "odebra*", "odbier*", "zaakcept*", "wysła*", "rozpocz*", "zacz*", "zakończ*", "zatrzym*", "usun*", "zapłac*", "kupić",
        "للتأكيد", "لتأكيد", "للطلب", "لطلب", "للاتصال", "للرد", "للقبول", "لقبول", "للإرسال", "للبدء", "لبدء", "للإنهاء", "لإنهاء", "للدفع", "لدفع", "للشراء",
    )
    private val unlocking = WordList(
        "unlock*", "разблок*", "отпер*", "отпир*", "розблок*", "לביטול נעילה", "לביטול הנעילה", "לשחרור", "לפתיחת הנעילה", "entsperr*", "entriegel*", "desbloque*", "déverrouill*",
        "débloqu*", "sblocc*", "odblok*",
        "kilidi aç*", "kilit aç*", "لفتح القفل", "لإلغاء القفل",
    )

    /** Only looking around: "Swipe left to see the order of the songs". */
    private val looking = WordList(
        "see*", "view*", "show*", "more", "next", "previous", "continue", "back", "go back", "close", "hide", "skip", "dismiss", "search*", "find", "refresh*", "browse*", "explore*",
        "discover*", "learn", "read*",
        "open*", "reveal*", "change", "switch", "navigate*", "zoom*", "scroll*", "move", "compare", "look", "watch*", "photo*", "pictures", "images", "video*", "details", "info", "menu",
        "options", "cancel*", "undo",
        "reply", "archive*", "snooze*", "sign in", "sign up", "adjust", "set", "select", "choose", "filter", "sort", "reorder", "like", "play", "pause", "order details", "order history",
        "order status", "order list",
        "call history", "call log", "call details", "booking details", "start page", "start screen",
        "увид*", "посмотр*", "смотр*", "просм*", "показ*", "откр*", "больше", "еще", "далее", "дальше", "следующ*", "предыдущ*", "продолж*", "назад", "вернуться", "закрыть", "скрыть",
        "пропустить", "поиск*", "найти",
        "обнов*", "узна*", "подробн*", "детал*", "истори*", "список", "фото*", "видео", "меню", "перейти", "переключ*", "листа*", "измен*", "отмен*", "время", "отпуск", "вечер", "день",
        "выходные", "лето",
        "לראות", "לצפייה", "לצפות", "עוד", "הבא", "הקודם", "להמשך", "המשך", "להמשיך", "לחזור", "חזרה", "לסגור", "לדלג", "לחיפוש", "לרענון", "תמונות", "פרטים", "ביטול", "לביטול",
        "побачити", "переглян*", "більше", "далі", "наступн*", "закрити", "відкрити", "mehr", "sehen", "anzeigen", "anzuzeigen", "weiter*", "nächste*", "zurück", "suchen", "öffnen",
        "ver", "más", "siguiente", "continuar", "anterior", "volver", "cerrar", "buscar", "mostrar", "abrir", "voir", "plus", "suivant*", "continuer", "précédent*", "fermer", "chercher",
        "afficher", "ouvrir",
        "vedere", "altro", "altri", "avanti", "continuare", "indietro", "mostrare", "aprire", "mais", "voltar", "fechar", "görmek", "daha", "fazla*", "devam", "sonraki", "önceki", "geri", "açmak",
        "zobaczyć", "więcej", "dalej", "następn*", "wstecz", "otworzyć", "للمزيد", "المزيد", "لعرض", "التالي", "للمتابعة", "رجوع",
    )

    /** So many times a slider fits on a page, one below the other. */
    private const val BARS = 8

    /** Is this pulled and not pressed? Android says so, or its words do. */
    fun isSlider(look: Look, i: Int): Boolean {
        val n = look.screen.nodes[i]
        if (n.role == Role.SLIDER || says(n.text) || says(n.description)) return true
        // A frame around the words, but not a whole page that has them somewhere.
        return n.box.height * BARS <= look.area.height && says(look.face(i).text)
    }

    /** Does it say that something is pulled here? */
    fun says(text: String?): Boolean = text != null && sliding.matches(Clean.text(text))

    /** "Swipe up to pay" */
    fun goesUp(text: String?): Boolean = text != null && Clean.text(text).let { sliding.matches(it) && upright.matches(it) }

    /** What a slider is for stands at the start. "Groceries, swipe left to delete" is a hint in a row, and pressing that only opens it. */
    fun begins(clean: String): Boolean = Clean.words(clean).let { words -> words.isNotEmpty() && (sliding.lengthAt(words, 0) > 0 || isClear(words.take(1))) }

    fun callsForHelp(clean: String): Boolean = purposes(clean).any { p -> p.any { it == "sos" || it == "сос" } }

    fun unlocks(clean: String): Boolean = isFor(clean, unlocking)

    fun isFinal(clean: String): Boolean = isFor(clean, final)

    /** Is this what it is for? What comes after "to see" is only looked at, until another way begins: "left to see more, right to order". */
    private fun isFor(clean: String, what: WordList): Boolean = purposes(clean).any { p ->
        var i = 0
        while (i < p.size) {
            val hit = what.lengthAt(p, i)
            val looks = looking.lengthAt(p, i)
            val skip = skip(p, i)
            if (hit > 0 && hit >= looks && hit >= skip) return@any true
            i = if (looks > skip) (i + looks until p.size).firstOrNull { way(p, it) > 0 } ?: p.size else i + maxOf(skip, 1)
        }
        false
    }

    private fun way(words: List<String>, i: Int): Int = maxOf(upright.lengthAt(words, i), sideways.lengthAt(words, i))

    /** So many words from here on only tell where and how: "to the right", "the button". */
    private fun skip(words: List<String>, i: Int): Int = maxOf(between.lengthAt(words, i), markers.lengthAt(words, i), way(words, i))

    private fun saysMore(words: List<String>): Boolean {
        var i = 0
        while (i < words.size) i += skip(words, i).also { if (it == 0) return true }
        return false
    }

    /** It says where to or what for. In Hebrew and Arabic "to" is the first letter of the word. */
    private fun isClear(words: List<String>): Boolean =
        words.indices.any { way(words, it) + markers.lengthAt(words, it) > 0 || words[it].length > 3 && words[it].first().let { c -> c == 'ל' || c == 'ل' } }

    private val ends = Regex("[.!?;]+(?:\\s|$)")

    /** The words behind the sliding: "to confirm". Or those in front of it: "To confirm, slide right". */
    private fun purposes(clean: String): List<List<String>> {
        if (!sliding.matches(clean)) return emptyList()
        return clean.split(ends).filter { it.isNotBlank() }.flatMap { sentence ->
            val words = Clean.words(sentence)
            val at = words.indices.filter { sliding.lengthAt(words, it) > 0 }
            at.mapIndexedNotNull { k, i ->
                val behind = words.subList(i + 1, at.getOrElse(k + 1) { words.size })
                val front = words.subList(at.getOrElse(k - 1) { -1 } + 1, i)
                when {
                    saysMore(behind) -> behind.takeIf { isClear(it) || alsoThings.lengthAt(words, i) == 0 }
                    else -> front.takeIf { isClear(front) || isClear(behind) }
                }
            }
        }
    }
}
