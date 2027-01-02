package com.zqh7y.showonce.brain

/**
 * What a person is called today, when apps write more than the name into one line: "Anna 🔥46" was "Anna 🔥45" yesterday, and some rows are
 * only read aloud, as "Anna, 2 unread messages, See you, 8:15".
 */
internal object CalledToday {
    private const val DAYS = "days?|day streak|дней|дня|день|дн|ימים|ימי רצף|יום"
    private const val STREAK = "streak|day streak|серия|стрик|огонек|огонёк|рекорд|רצף"

    /** With these, apps count days. "Flat 🏠 1" and "Walk 🚶 30" have a picture as well, and there the number says which one it is. */
    private const val SIGNS = "(?:[🔥⚡❄🧊💯💥]\\x{FE0F}?)+"
    private val streaks = listOf(
        // 🔥 45, 45🔥
        Regex("$SIGNS\\s*\\d{1,5}(?![\\p{L}\\d])"),
        Regex("(?<![\\p{L}\\d])\\d{1,5}\\s*$SIGNS"),
        // streak 45, streak: 45 days
        Regex("[,·•|(–-]?\\s*(?<!\\p{L})(?:$STREAK)\\s*:?\\s*\\d{1,5}(?:\\s*(?:$DAYS))?(?![\\p{L}\\d])\\)?"),
        // · 45 days, (45 days)
        Regex("[,·•|(–-]\\s*\\d{1,5}\\s*(?:$DAYS)(?!\\p{L})\\)?"),
    )

    /** The name without the days of a streak. Null when it says none. "Anna 2" and "Room 12" say none: there the number is the name. */
    fun withoutStreak(raw: String?): String? {
        val clean = Clean.text(raw)
        if (clean.none(Char::isDigit)) return null
        val rest = streaks.fold(clean) { t, r -> r.replace(t, " ") }.replace(Regex("\\s+"), " ").trim(' ', ',', '·', '•', '|', '-', '–')
        return rest.takeIf { it != clean && it.any(Char::isLetter) }
    }

    /** The same name, and both say how long a streak is. */
    fun isSameButStreak(now: String?, was: String?): Boolean = withoutStreak(now).let { it != null && it == withoutStreak(was) }

    private val number = Regex("[(\\[]?\\s*(?<![\\p{L}\\d])\\d{1,5}(?![\\p{L}\\d])\\s*[)\\]]?")

    private fun withoutNumber(raw: String?): String? {
        val clean = Clean.text(raw)
        return number.replaceFirst(clean, " ").replace(Regex("\\s+"), " ").trim(' ', ',', '·', '•', '|', '-', '–').takeIf {
            it != clean &&
                it.any(Char::isLetter)
        }
    }

    /** "Anna 46" and "Anna 45". That can be the days of a streak, or two people. */
    fun isOnlyOtherNumber(now: String?, was: String?): Boolean = withoutNumber(was).let { it != null && it == withoutNumber(now) }

    /** Another number, and the title of the chat says that no number belongs to the name: "Anna 46" in the list, and above the chat only "Anna". */
    fun isSameButNumber(now: String?, was: String?, title: String?): Boolean =
        isSameButStreak(now, was) || title != null && withoutNumber(was).let {
            it != null && it == withoutNumber(now) && Clean.text(title).let { t -> t == it || t == it.replace(pictures, "").trim() }
        }

    private val pictures = Regex("[\\p{So}\\p{Sk}\\x{FE0F}]")

    // ---- Rows that are only read aloud --------------------------------------------------------------------------------

    private val between = Regex("[,;]\\s+|\\n|\\.\\s+|\\s+[·•|]\\s+")
    private val toWhom = setOf(
        "chat", "with", "conversation", "message", "open", "чат", "с", "со", "переписка", "разговор", "צ'אט", "צאט", "עם", "שיחה",
        "із", "з", "розмова", "discussion", "avec", "conversación", "con", "unterhaltung", "mit", "conversa", "com", "conversazione", "sohbet", "rozmowa",
        "czat",
    )
    private val first = setOf("unread", "new", "online", "muted", "pinned", "непрочитано", "новое", "новые", "в сети", "закреплен", "חדש", "חדשות", "נעוץ")

    /** What could be the name at the front, the longest first: "Dr. Levi", "Dr". News may come before it. */
    fun namesIn(spoken: String?): List<String> {
        val line = spoken?.takeIf { it.isNotBlank() } ?: return emptyList()
        val cuts = between.findAll(line).map { it.range }.toList()
        if (cuts.isEmpty()) return listOf(line, withoutWhom(line)).distinct()
        val head = Clean.text(line.substring(0, cuts[0].first))
        val begins = listOf(0) + if (head.any(Char::isDigit) || head in first) listOf(cuts[0].last + 1) else emptyList()
        return begins.flatMap { from ->
            val ends = (cuts.map { it.first } + line.length).filter { it > from }.take(MOST_PARTS)
            ends.reversed().flatMap { to -> line.substring(from, to).trim().let { listOf(it, withoutWhom(it)) } }
        }.filter { it.any(Char::isLetterOrDigit) }.distinct()
    }

    fun namesOf(row: Row): List<String> = (namesIn(row.spoken) + namesIn(row.own).filterNot(Persons::isOnlyChanging)).distinct()

    /** Whatever the app calls a chat, it says so in front of every name: "Letters with Anna, …", "Letters with Ben, …". */
    fun withOwn(rows: List<Row>): List<Row> {
        val said = rows.mapNotNull { r -> r.spoken?.let { it.split(' ') } }
        if (said.size < FEWEST) return rows
        var size = 0
        var alike = said
        while (true) {
            val next = alike.filter { it.size > size + 1 }.groupBy { it[size] }.maxByOrNull { it.value.size } ?: break
            if (next.value.size * 2 <= said.size || next.key.any(Char::isDigit) || between.containsMatchIn("${next.key} ")) break
            alike = next.value
            size++
        }
        if (size == 0) return rows
        val head = alike[0].take(size)
        return rows.map { r ->
            val words = r.spoken?.split(' ')
            if (words?.take(size) != head) r else Row(r.node, r.name, r.lead, r.position, r.real, r.ad, r.spoken, words.drop(size).joinToString(" "))
        }
    }

    private const val FEWEST = 3

    private fun withoutWhom(name: String): String {
        val words = name.split(' ')
        return words.dropWhile { Clean.text(it).trimEnd(':') in toWhom }.takeIf { it.size < words.size }?.joinToString(" ").orEmpty()
    }

    /** The name that stands in this row, if it is called [name] today. Otherwise what the row is called anyway. */
    fun nameOf(row: Row, name: String?): String? =
        if (row.spoken == null ||
            name == null
        ) {
            row.name
        } else {
            namesOf(row).firstOrNull { Compare.names(it, name) || isSameButStreak(it, name) } ?: row.name
        }

    /** Whose chat did this row open? The front part of it that also stands in the title there. */
    fun openedBy(row: Row, after: Look): String? = namesOf(row).firstOrNull { Persons.isOpen(after, it) }

    /** In Hebrew a call and a conversation are the same word. Only what comes behind it tells them apart. */
    private val chatWith = Regex("^(?:שיחה עם |(?:chat|conversation|discussion|conversación|unterhaltung|чат|переписка|צ'אט|צאט)(?!\\p{L})).*")

    /**
     * A row that is only read aloud, and it says itself that it is a conversation: "Conversation with Anna. Call me when you can, 8:15". What
     * somebody wrote in it is no name of a button.
     */
    fun isSpokenChat(look: Look, node: Int): Boolean {
        val (list, row) = look.rowOf(node)?.takeIf { it.second == node } ?: return false
        val spoken = look.rows(list).firstOrNull { it.node == row }?.spoken ?: return false
        return chatWith.matches(Clean.text(spoken)) && between.containsMatchIn(spoken)
    }

    /** A name, and behind it what was written there last and when. */
    fun isWholeChat(line: String): Boolean {
        val parts = Clean.text(line).split(between)
        return parts.size > 2 && parts.drop(1).flatMap { listOf(it, it.substringAfter(": ")) }
            .any { Numbers.hasTime(it) || Numbers.isNews(it) || Persons.isOnlyChanging(it) }
    }

    private const val MOST_PARTS = 3
}
