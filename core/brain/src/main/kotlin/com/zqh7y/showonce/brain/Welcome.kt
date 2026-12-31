package com.zqh7y.showonce.brain

/** The buttons of the pages that an app shows the first time and never again. */
internal object Welcome {
    private val ways = setOf(Meaning.NEXT, Meaning.OK, Meaning.ACCEPT, Meaning.SKIP, Meaning.CLOSE)
    private val phrases = setOf(
        "get started", "lets get started", "lets go", "lets start", "start exploring", "explore", "explore the app", "understood",
        "i understand", "no thanks", "dismiss", "go to app",
        "enter the app", "go to the app", "start using the app", "take me in", "all right", "great", "sounds good",
        "начнем", "начнём", "поехали", "начать пользоваться", "начать работу", "вперед", "вперёд", "все понятно", "всё понятно", "ясно",
        "спасибо", "нет спасибо", "приступить",
        "בואו נתחיל", "בוא נתחיל", "קדימה", "יאללה", "הבנתי", "לא תודה", "דלג", "דלגו",
        "los gehts", "loslegen", "jetzt starten", "verstanden", "überspringen", "später", "empecemos", "comenzar", "entendido", "vamos",
        "omitir", "cest parti", "commençons", "compris", "passer",
    ).mapTo(HashSet()) { Clean.words(Clean.text(it)).joinToString(" ") }

    /** "Continue", "Got it", "Get started": only leads on, and nothing is chosen, counted or begun with it. */
    fun isWayOn(name: String?): Boolean {
        val words = Clean.words(Clean.text(name ?: return false))
        if (words.isEmpty()) return false
        return words.joinToString(" ") in phrases ||
            Meaning.read(words).let { it.rest.isEmpty() && it.meanings.isNotEmpty() && it.meanings.all(ways::contains) }
    }
}
