package com.zqh7y.showonce.brain

/**
 * What only costs money as a pair: something that is done, and what it is done to. Neither "Confirm" nor "Subscription" pays, but
 * "Confirm your subscription" does, whatever stands between them.
 */
internal object Deals {
    private class Deal(val doing: WordList, val thing: WordList)

    private val doing = arrayOf(
        "confirm*", "renew*", "start", "starting", "begin", "activate", "reactivate", "get", "take", "try", "join", "upgrade", "extend", "continue", "proceed", "accept", "approve",
        "authorize", "authorise", "agree",
        "apply", "request", "unlock", "claim", "choose", "select", "sign", "resume", "restart", "enable", "turn on", "switch to", "go", "become", "purchase", "order", "submit", "complete",
        "finish", "use",
        "подтверд*", "подтвержд*", "продлить", "продли", "продлите", "продление", "продлеваю", "подключить", "подключи", "подключите", "подключение", "подключаю", "активировать",
        "активируй*", "активация", "активацию", "начать", "начни",
        "начните", "оформить", "оформи", "оформите", "оформление", "оформляю", "получить", "получи", "получите", "взять", "возьми", "возьмите", "беру", "попроб*", "перейти на",
        "перейди на", "перейдите на", "перейти к", "включить",
        "возобнов*", "принять", "принимаю", "согласиться", "соглашаюсь", "продолж*", "использовать", "запросить", "подать", "улучшить", "обновить до", "стать", "выбрать", "выбери",
        "сменить", "завершить", "отправить", "хочу",
        "אישור", "לאישור", "אשר", "אשרו", "אשרי", "לאשר", "חידוש", "לחידוש", "חדש", "חדשו", "חדשי", "לחדש", "הצטרף", "הצטרפו", "הצטרפי", "הצטרפות", "להצטרפות", "להצטרף", "שדרג", "שדרגו",
        "שדרגי", "שדרוג", "לשדרוג", "לשדרג",
        "קבל", "קבלו", "קבלי", "קבלת", "לקבלת", "לקבל", "קח", "קחו", "קחי", "לקחת", "לקיחת", "התחל", "התחילו", "התחילי", "להתחיל", "התחלת", "להתחלת", "הפעל", "הפעילו", "הפעילי", "הפעלת",
        "להפעלת", "להפעיל", "המשך", "המשיכו",
        "להמשיך", "להמשך", "נסה", "נסו", "נסי", "לנסות", "בצע", "ביצוע", "לביצוע", "בחר", "בחרו", "עבור", "עברו", "מעבר", "הארך", "הארכת", "להארכת", "סיום", "לסיום", "סיים", "השלם",
        "השלמת", "להשלמת", "שלח", "שליחת", "בקש", "בקשת",
        "לבקשת", "הגש", "הגשת", "עשה", "עשו", "רכישת", "לרכישת", "קניית", "לקניית",
        "продовж*", "підключити", "підключення", "активувати", "почати", "почніть", "оформити", "отримати", "взяти", "спробув*", "увімкнути", "прийняти",
    )

    private val deals = listOf(
        Deal(
            WordList(*doing),
            WordList(
                "subscription", "subscriptions", "membership", "premium", "free trial", "trial", "trials", "loan", "loans", "credit", "mortgage", "overdraft", "insurance", "charge",
                "charges", "auto renew", "auto renewal", "autorenewal",
                "autorenew", "automatic renewal", "renewal", "autopay", "direct debit", "standing order", "free month", "free week", "free days", "transaction",
                "подписка", "подписку", "подпиской", "подписке", "премиум*", "абонемент*", "членств*", "автопродлен*", "автоплатеж*", "пробн* период*", "пробн* верси*", "пробн* подписк*",
                "пробн* месяц*", "пробн* недел*",
                "пробн* доступ*", "кредит", "кредита", "кредитом", "кредитн*", "займ", "займа", "заем", "ипотек*", "рассрочк*", "страховк*", "списани*", "тариф", "тарифом", "транзакци*",
                "продление подписки", "оформление подписки", "подтверждение подписки", "подключение подписки", "активация подписки",
                "מנוי", "מנויים", "פרימיום", "תקופת ניסיון", "תקופת נסיון", "חודש ניסיון", "שבוע ניסיון", "ימי ניסיון", "ניסיון חינם", "הלוואה", "הלוואות", "אשראי", "משכנתא", "משכנתה",
                "ביטוח", "חיוב", "חיובים", "חידוש אוטומטי", "הוראת קבע", "עסקה",
                "підписка", "підписку", "підпискою", "преміум", "пробн* період*", "позик*", loose = true,
            ),
        ),
        Deal(
            WordList(
                "confirm*", "place", "submit", "complete", "finalize", "finalise", "finish", "send", "make", "approve", "repeat", "start", "подтверд*", "подтвержд*", "оформ*", "сделать",
                "отправить", "завершить", "заверш*", "повторить", "разместить",
                "подтвердж*", "підтверд*", "зробити", "надіслати", "повторити",
            ),
            WordList("order", "заказ", "заказа", "заказом", "замовлення"),
        ),
        Deal(
            WordList(
                "send", "sending", "transfer", "withdraw", "wire", "move", "request", "add", "deposit", "отправ*", "послать", "пошли", "перевести", "перевод", "вывести", "вывод", "снять",
                "внести", "положить", "зачислить", "списать", "списание",
                "שלח", "שלחו", "שלחי", "שליחת", "לשליחת", "לשלוח", "העבר", "העבירו", "העבירי", "העברת", "להעברת", "להעביר", "משוך", "משכו", "משיכת", "למשוך", "הפקד", "הפקידו", "הפקדת",
                "להפקיד", "בקש", "בקשת",
                "надісл*", "відправ*", "вивести", "зняти", "внести",
            ),
            WordList("money", "funds", "cash", "деньги", "денег", "средства", "средств", "наличные", "баллы", "бонусы", "כסף", "כספים", "מזומן", "гроші", "кошти", loose = true),
        ),
        Deal(WordList("открыть", "открой", "откройте", "открытие"), WordList("вклад", "вклада", "депозит", "депозита")),
        Deal(
            WordList("use", "spend", "redeem", "использовать", "потратить", "списать", "применить", "השתמש", "מימוש", "ממש"),
            WordList("points", "баллы", "бонусы", "נקודות", loose = true),
        ),
        Deal(
            WordList("try", "попроб*", "נסה", "נסו", "נסי", "לנסות", "התנסו", "спробув*"),
            WordList("free", "for free", "бесплатно", "חינם", "безкоштовно", loose = true),
        ),
        Deal(WordList("get", "go", "try", "join", "unlock", "claim"), WordList("pro", "vip")),
    )

    /** "Get pro tips" gets no Pro. */
    private val short = setOf("pro", "vip")
    private val behindShort = setOf("now", "today", "for", "free", "version", "features", "plan", "membership", "access", "and", "with")

    private val always = WordList(
        "cash out", "extend plan", "вывести на карту", "перейти на плюс", "charge card", "charge me", "charge now", "add credit", "take loan", "платно", "списать деньги", "חייב כרטיס",
        "חייבו כרטיס", "חיוב כרטיס", "חיוב אשראי", loose = true,
    )

    /** "Continue without Premium", "Don't renew". */
    private val without =
        setOf("without", "no", "без", "בלי", "ללא", "не", "לא", "אל", "dont", "not", "never", "cancel", "отменить", "отмена", "לבטל", "ביטול", "בטל")

    /** Only read or looked at. */
    private val about = WordList(
        "info", "information", "settings", "status", "history", "calculator", "calculators", "reminder*", "limit", "limits", "level", "faq", "help",
        "истори*", "настройк*", "калькулятор*", "напоминани*",
    )

    /** Alone, or as the first word, they cost what they cost. Behind them stands what else can be renewed or got better. */
    private val again = setOf(
        "upgrade", "שדרג", "שדרגו", "שדרוג", "לשדרוג", "לשדרג", "autopay", "autorenew", "автопродление", "автоплатеж",
    )
    private val longer = setOf("renew", "renewal", "продлить", "продление", "продлите", "חידוש", "לחידוש")
    private val free = WordList(
        "list", "lists", "page", "session", "token", "search", "map", "maps", "data", "view", "feed", "certificate*", "key", "keys", "book", "books", "ip", "lease", "app", "apps",
        "software", "firmware", "system", "database", "version", "phone",
        "device", "android", "windows", "later", "reminder", "history", "info", "notes", "log", "timer", "alarm", "photo*", "picture*", "library",
        "список", "списки", "сессию", "сеанс", "время", "таймер", "будильник", "книгу", "книги", "страниц*", "поиск", "паузу", "тишину", "встречу", "запись", "аренду книги", "позже",
        "напоминани*", "жизнь", "отпуск", "сон",
        "רשימה", "רשימת", "רשימות", "אפליקציה", "גרסה", "מערכת", "תוכנה", "דף", "חיפוש", "ספר", "ספרים", "קשר", "חיבור", "אחר כך", "מאוחר יותר", loose = true,
    )
    private val inFront = setOf("yes", "and", "now", "please", "ok", "just", "auto", "да", "כן", "עכשיו")

    fun isOne(clean: String): Boolean {
        val w = Clean.words(clean)
        return always.matches(clean) || isFirst(w, again) || deals.any { d -> isPair(w, d) }
    }

    private fun isFirst(all: List<String>, which: Set<String>): Boolean {
        val w = all.dropWhile { it in inFront }
        if (w.firstOrNull() !in which) return false
        return (1 until w.size).none { free.lengthAt(w, it) > 0 }
    }

    private fun isPair(w: List<String>, d: Deal): Boolean {
        val things = w.indices.mapNotNull { k -> d.thing.lengthAt(w, k).takeIf { it > 0 }?.let { k until k + it } }.filter { t -> isMeant(w, t) }
        if (things.isEmpty()) return false
        return w.indices.any { i ->
            val size = d.doing.lengthAt(w, i)
            size > 0 && w.getOrNull(i - 1) !in without && things.any { i + size <= it.first || i > it.last }
        }
    }

    private fun isMeant(w: List<String>, thing: IntRange): Boolean {
        val before = (thing.first - 1 downTo 0).firstOrNull { w[it] !in Small.words }?.let { w[it] }
        val behind = thing.last + 1
        if (before in without || behind < w.size && about.lengthAt(w, behind) > 0) return false
        return w[thing.first] !in short || behind == w.size || w[behind] in behindShort
    }

    /** They pay or don't, and the words around them have to say which. */
    private val perhaps = listOf(
        Deal(
            WordList("подтверд*", "подтвержд*", "отправить", "сделать", "выполнить", "совершить", "повторить", "оформить", "завершить", "надіслати", "зробити"),
            WordList("перевод", "перевода", "переклад"),
        ),
        Deal(WordList("שלח", "שלחו", "שליחת", "לשליחת", "לשלוח"), WordList("הזמנה", loose = true)),
    )
    private val alone = setOf("הזמן", "הזמינו", "הזמיני")

    /** These words may pay. Not where the page has one of the words in the answer. Null when nothing here pays. */
    fun unless(clean: String): WordList? = Clean.words(clean).let { w ->
        when {
            w.singleOrNull() in alone || perhaps.any { isPair(w, it) } -> somethingElse
            isFirst(w, longer) -> library
            else -> null
        }
    }

    /** A language or a party. */
    private val somethingElse = WordList(
        "язык*", "слово", "слова", "слов", "текст*", "словар*", "фраз*", "английск*", "русск*", "иврит*", "переводчик*", "оригинал*", "субтитр*", "урок*", "language*", "translat*",
        "english", "russian", "hebrew",
        "חבר", "חברים", "חברה", "אירוע", "מסיבה", "קבוצה", "חתונה", "מפגש", "פגישה", "אורחים", "מוזמנים", "יומן", "כינוס", loose = true,
    )
    private val library = WordList("library", "borrowed", "due back", "библиотек*", "читательск*", "выдан*", "ספרייה", "ספריה", "ספרים מושאלים", loose = true)

    /** With one of these on the page, it is about a plan after all. */
    val plans = WordList(
        "subscription*", "premium", "membership", "plan", "plans", "billing", "подписка", "подписку", "подписки", "премиум*", "тариф*", "абонемент*", "מנוי", "מנויים", "פרימיום", loose = true,
    )
}
