package com.zqh7y.showonce.brain

/** "Gamers, 3 mentions", "Gamers, unread", "Gamers": how much waits there is another number every day, and the thing is called the same. */
internal object Waiting {
    private const val WHAT =
        "mentions?|messages?|notifications?|alerts?|pings?|updates?|chats?|сообщени[ейяй]+|уведомлени[ейяй]+|упоминани[ейяй]+|" +
            "הודעות|הודעה|התראות|התראה|אזכורים|אזכור|повідомлен[ьня]+|сповіщен[ьня]+|згадк[аи]|nachrichten|mensajes|mensagens|messaggi|wiadomości"
    private const val NEW = "new|unread|нов(?:ых|ое|ая|ые)|непрочитан\\p{L}*|חדשות|חדשה|שלא נקראו|שלא נקראה|neue|ungelesene|nuevos|novas|nuovi|nowe"
    private val waits = Regex(
        "(?:unread|has unread|no unread|непрочитано|לא נקרא|непрочитане|ungelesen|(?:no |has )?(?:$NEW) (?:$WHAT)|(?:$WHAT) (?:$NEW)|" +
            "\\d{1,4}\\+? (?:(?:$NEW) )?(?:$WHAT)|\\d{1,4}\\+? (?:$WHAT) (?:$NEW)|\\d{1,4}\\+? (?:$NEW))",
    )
    private val between = Regex(",\\s+")

    /** The name alone. Null when nothing is said about what waits there. */
    fun without(said: String): String? {
        if (',' !in said) return null
        val parts = said.split(between)
        val rest = parts.filterNot { waits.matches(Clean.text(it)) }
        val name = rest.joinToString(", ")
        if (rest.size == parts.size || name.none(Char::isLetterOrDigit)) return null
        // "Delete, 3 messages": there it says what is done, and to how many.
        val clean = Clean.text(name)
        return name.takeIf { Compare.onlyLeads(clean) || Meaning.read(Clean.words(clean)).meanings.isEmpty() }
    }
}
