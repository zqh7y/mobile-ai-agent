package com.zqh7y.showonce.brain

/**
 * "Not now", "Keep my account", "Continue with ads": these leave an offer or a question the way it is, whatever the page wants. Nothing
 * is paid and nothing ends with them.
 */
internal object WayOut {
    private val ways = WordList(
        "not now", "not today", "no thanks", "no thank you", "maybe later", "ask me later", "remind me later", "decide later", "i changed my mind",
        "changed my mind", "back to", "go back", "dont delete", "do not delete",
        "dont leave", "keep my account", "keep the account", "keep account", "keep my profile", "keep profile", "keep my page", "keep my data",
        "keep my photos", "keep my chats", "keep my files", "keep it", "keep them",
        "keep all", "keep everything", "keep photos", "keep files", "keep data", "keep chats", "keep playing", "stay", "remain", "continue with ads",
        "continue with limited", "watch with ads", "listen with ads", "play with ads", "keep ads",
        "with ads", "use the free version", "use free version", "continue with free", "continue with the free", "continue with basic",
        "continue without premium", "continue without plus", "continue without pro",
        "continue without a subscription", "continue without subscription", "continue without subscribing", "continue without paying",
        "continue without upgrading", "keep the free plan", "keep free plan", "keep free",
        "не сейчас", "не сегодня", "нет спасибо", "спасибо нет", "потом", "может позже", "может быть позже", "решу позже", "передумал*", "вернуться",
        "не удалять", "не удаляйте", "оставить аккаунт", "оставить мой аккаунт", "оставить профиль",
        "оставить страницу", "оставить данные", "оставить все", "оставить фото", "оставить как есть", "остаться", "остаюсь", "продолжить с рекламой",
        "смотреть с рекламой", "слушать с рекламой", "играть с рекламой", "с рекламой",
        "продолжить без подписки", "продолжить без премиума", "продолжить без оплаты", "бесплатная версия", "продолжить бесплатную версию", "играть дальше",
        "לא עכשיו", "לא היום", "לא תודה", "אולי אחר כך", "אולי מאוחר יותר", "אחר כך", "מאוחר יותר", "שיניתי את דעתי", "התחרטתי", "חזרה ל", "אל תמחק",
        "לא למחוק", "השאר את החשבון", "השאירו את החשבון", "להשאיר את החשבון", "השאר את הפרופיל",
        "השאר הכל", "השאר את הנתונים", "השאר את התמונות", "להישאר", "הישאר", "הישארו", "אני נשאר", "אני נשארת", "המשך עם פרסומות", "להמשיך עם פרסומות",
        "צפה עם פרסומות", "עם פרסומות", "המשך בלי מנוי", "המשך ללא מנוי",
        "המשך בלי לשלם", "הגרסה החינמית", "המשך לשחק",
        "не зараз", "ні дякую", "може пізніше", "не видаляти", "залишити акаунт", "залишити все", "залишитися", "продовжити з рекламою", "з рекламою",
        "jetzt nicht", "nicht jetzt", "heute nicht", "pas maintenant", "non ora", "nie teraz", "inte nu", "ikke nå", "ikke nu", "niet nu", "nein danke",
        "vielleicht später", "konto behalten", "alles behalten", "behalten", "mit werbung", "weiter mit werbung", "kostenlos bleiben", "nicht löschen",
        "ahora no", "no gracias", "quizás más tarde", "conservar", "mantener", "seguir con anuncios", "continuar con anuncios", "con anuncios", "no eliminar",
        "pas maintenant", "non merci", "plus tard", "garder", "conserver", "rester", "continuer avec les publicités", "continuer avec publicités",
        "avec publicités", "avec pub", "ne pas supprimer",
        "agora não", "não obrigado", "não obrigada", "manter", "ficar", "continuar com anúncios", "com anúncios", "não excluir",
        "non ora", "no grazie", "mantieni", "resta", "continua con pubblicità", "con pubblicità", "non eliminare",
        "nie teraz", "nie dziękuję", "zachowaj", "zostań", "z reklamami", "kontynuuj z reklamami", "nie usuwaj",
        "şimdi değil", "hayır teşekkürler", "belki sonra", "reklamlarla devam", "reklamlı devam", "hesabı koru", "silme",
    )

    /** "Stay on Premium" goes on paying, "Stay on the free plan" doesn't. */
    private val paid =
        WordList("premium*", "pro", "plus", "vip", "gold", "plan", "subscription*", "member*", "премиум*", "плюс*", "подписк*", "тариф*", "פרימיום", "פלוס", "מנוי", "преміум*", "підписк*", "abo", "suscripción", "abonnement", loose = true)
    private val free = WordList(
        "free", "without", "with ads", "бесплатн*", "без", "с рекламой", "חינם", "חינמי", "החינמי", "חינמית", "החינמית", "בלי", "ללא", "עם פרסומות",
        "безкоштовн*", "kostenlos*", "gratis", "gratuit*", "grátis", "darmow*", "ücretsiz",
    )
    private val behind =
        setOf("thanks", "thank", "you", "please", "ok", "yes", "no", "да", "нет", "כן", "לא", "i", "ill", "id", "rather", "want", "to", "just", "хочу", "я", "אני", "רוצה")

    fun isOne(name: String): Boolean {
        if (Prices.onButton(name)) return false
        val w = Clean.words(name)
        val at = w.indices.takeWhile { it == 0 || w[it - 1] in behind }.firstOrNull { ways.lengthAt(w, it) > 0 } ?: return false
        return w.size <= at + LONGEST && (!paid.matches(name) || free.matches(name))
    }

    /** Every name of this button says so. */
    fun isMeant(names: List<String>): Boolean = names.filter { it.isNotBlank() }.let { all -> all.isNotEmpty() && all.all(::isOne) }

    private const val LONGEST = 8
}

/** Pages to read and to learn from. "How to buy a bike" sells no bike, and "It costs 5 dollars" is a sentence to learn. */
internal object Lessons {
    private val pages = WordList(
        "min read", "minute read", "minutes read", "min to read", "lesson", "lessons", "unit", "chapter", "quiz", "question", "vocabulary", "exercise",
        "article", "минут чтения", "минуты чтения", "мин чтения", "урок", "урока", "глава",
        "упражнение", "вопрос", "словарь", "статья", "דקות קריאה", "זמן קריאה", "שיעור", "פרק", "שאלה", "תרגיל", "מילון", "מאמר", "כתבה", "lektion",
        "kapitel", "min lesezeit", "lección", "capítulo", "leçon", "chapitre", "lição", "lezione", "capitolo",
        "lekcja", "rozdział", "ders", "bölüm", "leksjon", "урок", "розділ",
    )

    /** They go on with the text, wherever they stand. */
    private val goesOn = WordList(
        "continue reading", "keep reading", "read on", "read more", "read next", "next lesson", "next chapter", "next article", "next question",
        "читать дальше", "продолжить чтение", "продолжить читать", "следующая глава", "следующая статья",
        "следующий урок", "следующий вопрос", "המשך לקרוא", "המשך קריאה", "להמשיך לקרוא", "קרא עוד", "קראו עוד", "לשיעור הבא", "לפרק הבא", "читати далі",
        "weiterlesen", "seguir leyendo", "lire la suite", "continua a leggere", "ler mais", "czytaj dalej",
        "okumaya devam et", loose = true,
    )

    fun isPage(titleOrLine: String): Boolean = pages.matches(titleOrLine)
    fun goesOn(names: List<String>): Boolean = names.filter { it.isNotBlank() }.let { all ->
        all.isNotEmpty() &&
            all.all { goesOn.cut(it).none(Char::isLetterOrDigit) }
    }
}
