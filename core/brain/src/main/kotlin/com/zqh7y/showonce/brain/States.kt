package com.zqh7y.showonce.brain

/**
 * What somebody does right now, beside his name: "Anna, is recording a message…", "Anna · last seen at 8:14". Every app says it in the
 * language of its user. A name begins with a capital letter and says no hour, so most of these are known without their words.
 */
internal object States {
    private val cut = Regex("\\s*[,;·•|\\n]\\s*|\\s+[-–—]\\s+")
    private const val DOTS = "…"

    /** Where nothing tells capital letters from small ones, and for names that are written small. */
    private val known = WordList(
        "typing", "is typing", "recording", "is recording", "online", "last seen", "active", "choosing a sticker", "печатает", "набирает", "записывает",
        "в сети", "был", "была", "был(а)", "выбирает стикер",
        "מקליד", "מקלידה", "מקליד/ה", "מקליט", "מקליטה", "מקליט/ה", "מחובר", "מחוברת", "מחובר/ת", "נראה לאחרונה", "נראתה לאחרונה", "פעיל", "פעילה",
        "בוחר מדבקה", "בוחרת מדבקה", "пише", "у мережі", "записує", "був", "була",
        "schreibt", "nimmt auf", "zuletzt online", "zuletzt gesehen", "escribiendo", "grabando", "en línea", "últ. vez", "última vez", "écrit", "en ligne",
        "enregistre", "vu à", "vue à", "vu il y a", "vue il y a", "actif", "active il y a", "activo", "activa", "aktiv", "attivo",
        "attiva", "ativo", "ativa", "aktywny", "aktywna", "aktif", "actief",
        "yazıyor", "ses kaydediyor",
        "çevrimiçi", "son görülme", "pisze", "nagrywa", "ostatnio", "sta scrivendo", "sta registrando", "ultimo accesso", "digitando", "gravando",
        "a escrever", "visto por último", "aan het typen", "typt", "neemt op",
        "laatst gezien", "skriver", "spelar in", "senast sedd", "يكتب", "يكتب الآن", "تكتب", "يسجل", "تسجل", "متصل", "متصلة", "متصل الآن", "آخر ظهور",
    )

    /** The name alone. Null when nothing but a name stands there, or when it may be the name of somebody else. */
    fun cut(title: String): String? {
        val at = cut.find(title) ?: return null
        val name = title.substring(0, at.range.first).trim()
        val rest = title.substring(at.range.last + 1).trim()
        if (name.none(Char::isLetter) || rest.none(Char::isLetterOrDigit) || rest.length > LONGEST) return null
        val isBelow = title.substring(at.range).contains('\n')
        return name.takeIf {
            isState(rest) || isBelow && (isSince(rest) || isSeenAt(rest)) ||
                ('\n' in at.value || rest.any(Char::isDigit) && rest.any(Char::isLetter)) && Presence.isQuiet(rest) ||
                Kinds.inLine(rest) != null ||
                isSmall(rest) && !isSmall(name) && (isBusy(rest) || clock.containsMatchIn(rest))
        }
    }

    /**
     * "Dad, is writing" above the chat that [name]'s own row just opened, in any language. Only where that row was pressed: anywhere else "Dad, my
     * neighbour" may be another one.
     */
    fun isHis(title: String, name: String): Boolean {
        val at = cut.find(title) ?: return false
        val rest = title.substring(at.range.last + 1).trim()
        return name.isNotBlank() && Clean.text(title.substring(0, at.range.first)) == Clean.text(name) && isSmall(rest) && cut.find(rest) == null &&
            rest.length <= LONGEST
    }

    /** It begins with such a word. Behind it may stand what he records, or since when he is away. */
    fun isState(rest: String): Boolean {
        val words = Clean.words(Clean.text(rest))
        val hit = known.lengthAt(words, 0)
        return hit > 0 && cut.find(rest) == null && (words.size == hit || isBusy(rest) || clock.containsMatchIn(rest) || words.drop(hit).all { it in behind })
    }

    /** "Active 2 h ago", in a line of its own below the name: a word for a state, and since when. */
    private fun isSince(rest: String): Boolean {
        val words = Clean.words(Clean.text(rest))
        return known.lengthAt(words, 0).let { it > 0 && words.size - it <= SINCE } && cut.find(rest) == null && Kinds.inLine(rest) == null
    }

    /** "Last seen today at 8:12" below the name, in a script that has no small letters. Elsewhere the small letter says that it is no name. */
    private fun isSeenAt(rest: String): Boolean = rest.none { it.isUpperCase() || it.isLowerCase() } && clock.findAll(rest).count() == 1 &&
        rest.replace(clock, "").none(Char::isDigit) && Clean.words(Clean.text(rest)).size <= SINCE && cut.find(rest) == null && Kinds.inLine(rest) == null

    private const val SINCE = 6

    private fun isSmall(text: String): Boolean = text.firstOrNull(Char::isLetter)?.isLowerCase() == true

    /** "anna, ben, carl…" is a group. So nothing else may be listed there. */
    private fun isBusy(rest: String): Boolean = (rest.endsWith(DOTS) || rest.endsWith("...")) && cut.find(rest) == null

    private val clock = Regex("(?<!\\d)\\d{1,2}[.:]\\d{2}(?!\\d)")
    private val behind =
        setOf(
            "now", "recently", "today", "yesterday", "недавно", "сегодня", "вчера", "сейчас", "а", "היום", "אתמול", "עכשיו", "הודעה", "קולית",
            "heute", "gestern", "hoy", "ayer", "gisteren", "vandaag",
        )
    private const val LONGEST = 60
}
