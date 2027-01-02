package com.zqh7y.showonce.brain

/**
 * Nine dots, and the line between them is a password. On the page that is only a drawing, so the words around it have to tell. Such a line
 * is never kept and never drawn by the app.
 */
internal object LockPattern {
    private val pattern = WordList(
        "pattern*", "графический ключ", "графического ключа", "графическим ключом", "графическому ключу", "узор*", "рисунок", "графічний ключ",
        "графічного ключа", "візерунок", "תבנית", "דפוס",
        "קו פתיחה", "muster", "entsperrmuster", "patrón", "patron", "schéma", "motif", "sequenza", "segno di sblocco", "padrão", "desen*", "wzór*",
        "symbol", "نمط", "النقش",
    )

    private val asks = WordList(
        "draw", "unlock*", "enter", "confirm*", "forgot*", "wrong", "incorrect", "lock*", "attempt*", "secret", "нарисуй*", "введите", "введи",
        "разблок*", "подтверд*", "забыли", "неверн*", "попыт*", "блокир*",
        "намалюй*", "введіть", "розблок*", "підтверд*", "ציירו", "צייר", "הזינו", "הזן", "לפתיחה", "נעילה", "שכחת", "שגוי", "zeichne*", "entsperr*",
        "eingeben", "bestätig*", "vergessen", "falsch*",
        "dibuj*", "introduce", "desbloque*", "confirma*", "olvid*", "incorrecto", "dessin*", "déverrouill*", "saisissez", "oublié", "incorrect",
        "disegna*", "inserisci", "sblocc*", "conferma*", "dimenticat*",
        "desenh*", "insira", "esquec*", "incorreto", "çiz*", "girin", "kilit*", "unuttu*", "yanlış", "narysuj*", "wprowadź", "odblok*", "potwierdź",
        "zapomni*", "błędn*", "ارسم", "أدخل", "فتح القفل", "تأكيد", "نسيت",
    )
    private val locks = setOf("lock", "unlock", "password", "passcode", "auth", "secret")

    /** A longer text only tells about such things. */
    private const val SHORT = 80

    /** Is the way of the finger over this drawing a password? */
    fun isAsked(look: Look, node: Int): Boolean {
        val own = look.screen.upwards(node).take(NEAR).flatMap { i -> look.screen.nodes[i].viewId?.let(Ids::words).orEmpty() }.toSet()
        if ("patternlock" in own || "lockpattern" in own || "pattern" in own && own.any(locks::contains)) return true
        val said =
            look.screen.nodes.indices.asSequence().filter(look::visible).flatMap { i ->
                look.screen.nodes[i].let { sequenceOf(it.text, it.description, it.hint) }
            } +
                look.screen.title
        val lines = said.filterNotNull().filter { it.length <= SHORT }.map(Clean::text).toList()
        return lines.any { pattern.matches(it) && asks.matches(it) } || "pattern" in own && lines.any(asks::matches)
    }

    private const val NEAR = 3
}
