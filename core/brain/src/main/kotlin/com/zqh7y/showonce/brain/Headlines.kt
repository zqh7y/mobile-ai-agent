package com.zqh7y.showonce.brain

/** The lines above a part of a list. Some say where its rows belong, others only sort them. */
internal object Headlines {
    private val sorting = listOf(
        "today", "yesterday", "tomorrow", "now", "earlier", "later", "older", "newer", "new", "this week", "last week", "this month", "last month",
        "last 7 days",
        "last 30 days", "pinned", "recent", "recents", "recently", "recently used", "frequent", "frequently contacted", "favorites", "favourites", "starred",
        "unread", "read", "all", "all chats", "all contacts", "all messages", "chats", "messages", "other", "others", "more", "top", "online", "offline",
        "active",
        "next", "upcoming", "past", "done", "completed", "overdue", "to do", "open", "results", "search results", "best match", "suggested for you",
        "сегодня", "вчера", "завтра", "сейчас", "ранее", "позже", "новые", "новое", "на этой неделе", "на прошлой неделе", "в этом месяце", "закрепленные",
        "недавние", "последние", "частые", "избранное", "непрочитанные", "прочитанные", "все", "все чаты", "чаты", "сообщения", "другие", "другое", "остальные",
        "еще", "в сети", "активные", "следующие", "предстоящие", "прошедшие", "готово", "выполненные", "просроченные", "результаты",
        "היום", "אתמול", "מחר", "עכשיו", "מוקדם יותר", "מאוחר יותר", "חדש", "השבוע", "נעוצים", "אחרונים", "מועדפים", "לא נקראו", "הכל", "אחרים", "אחר",
        "עוד", "הבא",
        "сьогодні", "вчора", "закріплені", "нещодавні", "обране", "усі", "інші",
        "hoy", "ayer", "mañana", "recientes", "todos", "otros", "aujourd'hui", "hier", "demain", "récents", "tous", "autres", "heute", "gestern", "morgen",
        "zuletzt", "alle", "andere", "bugün", "dün", "oggi", "ieri", "dzisiaj", "wczoraj",
    )
    private val known = sorting.toSet()
    private val greeting =
        Regex("(?:good (?:morning|afternoon|evening|night|day)|hello|hi|hey|welcome|добр(?:ое|ый|ой)|привет|здравствуйте|בוקר טוב|ערב טוב|שלום)(?!\\p{L}).*")

    /** Tomorrow the same row may stand below another one of these. */
    fun isPassing(raw: String): Boolean {
        val clean = Numbers.without(Clean.text(raw)).ifEmpty { return true }
        // "A" in a list from A to Z says nothing that the name doesn't say.
        return clean.length < 2 || clean in known || greeting.matches(clean) || Numbers.isNews(Clean.text(raw)) || Numbers.hasTime(Clean.text(raw))
    }

    /** "Kitchen", "Books for you". Not a whole sentence, and not "Jan 1, 2028, 4:59 AM": that says something about today and names nothing. */
    fun namesAPart(raw: String): Boolean {
        val clean = Clean.text(raw)
        val words = Clean.words(clean)
        val isSentence = words.size > MOST_WORDS || words.size > FEW_WORDS && raw.trimEnd().let { it.endsWith('.') && !it.endsWith("..") }
        return clean.any(Char::isLetter) && !isSentence && !Numbers.hasTime(clean) && !Numbers.isAmount(clean)
    }

    private const val MOST_WORDS = 10
    private const val FEW_WORDS = 3

    /** The same for a headline of which only the hash is known. */
    fun isPassing(line: Long, hash: WordHash): Boolean = sorting.any { hash.of(it) == line }
}
