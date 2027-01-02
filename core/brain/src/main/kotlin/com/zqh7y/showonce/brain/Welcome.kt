package com.zqh7y.showonce.brain

/** The buttons of the pages that an app shows the first time and never again. */
internal object Welcome {
    private val ways = setOf(Meaning.NEXT, Meaning.OK, Meaning.ACCEPT, Meaning.SKIP, Meaning.CLOSE)
    private val phrases = setOf(
        "get started", "lets get started", "lets go", "lets start", "start exploring", "explore", "explore the app", "understood",
        "i understand", "no thanks", "dismiss", "go to app",
        "awesome", "enter the app", "go to the app", "start using the app", "take me in", "all right", "great", "sounds good",
        "начнем", "начнём", "поехали", "начать пользоваться", "начать работу", "вперед", "вперёд", "все понятно", "всё понятно", "ясно",
        "спасибо", "нет спасибо", "приступить",
        "בואו נתחיל", "בוא נתחיל", "קדימה", "יאללה", "הבנתי", "לא תודה", "דלג", "דלגו",
        "los gehts", "loslegen", "jetzt starten", "verstanden", "überspringen", "später", "empecemos", "comenzar", "entendido", "vamos",
        "omitir", "cest parti", "commençons", "compris", "passer",
    ).mapTo(HashSet()) { Clean.words(Clean.text(it)).joinToString(" ") }

    /** What is left out with "Skip": the tour, and not the song or the day. */
    private val tours = setOf(
        "setup", "set up", "intro", "introduction", "tutorial", "tour", "onboarding", "guide", "sign in", "login", "log in", "registration",
        "настройку", "введение", "обучение", "вступление", "вход", "регистрацию",
        "הדרכה", "הגדרה", "התחברות",
    ).mapTo(HashSet()) { Clean.words(Clean.text(it)).joinToString(" ") }
    private val little = setOf("the", "this", "for", "now", "пока", "את", "ה")

    private fun skipsTour(words: List<String>): Boolean = (1..2).any { n ->
        words.size > n && Meaning.read(words.take(n)).let { it.rest.isEmpty() && it.meanings == setOf(Meaning.SKIP) } &&
            words.drop(n).filterNot(little::contains).joinToString(" ").let { it.isEmpty() || it in tours }
    }

    /** "Continue", "Got it", "Get started": only leads on, and nothing is chosen, counted or begun with it. */
    fun isWayOn(name: String?): Boolean {
        val words = Clean.words(Clean.text(name ?: return false))
        if (words.isEmpty()) return false
        // "Understood, show score": what comes behind the comma is only what he sees next.
        val first = name.substringBefore(',').takeIf { it != name }?.let { Clean.words(Clean.text(it)).joinToString(" ") }
        return words.joinToString(" ") in phrases || first in phrases || skipsTour(words) ||
            Meaning.read(words).let { it.rest.isEmpty() && it.meanings.isNotEmpty() && it.meanings.all(ways::contains) }
    }

    /** "Get started", "Let's go": it only ever leads in, and twice is like once. */
    fun isWayIn(name: String?): Boolean = Clean.words(Clean.text(name ?: return false)).joinToString(" ") in phrases

    /** "Try again" on a page that only came because something wasn't ready yet. */
    fun isOnceMore(name: String?): Boolean =
        Meaning.read(Clean.words(Clean.text(name ?: return false))).let { it.rest.isEmpty() && it.meanings == setOf(Meaning.RETRY) }

    /** "Me": the page about himself. It often has another headline, like "You", and there is only one of it. */
    fun isOwnPage(name: String?): Boolean = Clean.words(Clean.text(name ?: return false)).joinToString(" ") in own

    // Not the Turkish word for it, which is a name as well, nor the Polish one, which is a "yes".
    private val own = setOf("me", "you", "my page", "я", "моя страница", "אני", "ich", "yo", "moi")
        .mapTo(HashSet()) { Clean.words(Clean.text(it)).joinToString(" ") }

    /** "Allow" below a question of the app itself. A dialog of the phone is never answered. */
    fun isYes(name: String?): Boolean = isWayOn(name) ||
        Meaning.read(Clean.words(Clean.text(name ?: return false))).let { it.rest.isEmpty() && it.meanings == setOf(Meaning.ALLOW) }
}
