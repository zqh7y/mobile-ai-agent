package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.brain.run.PostSigns
import com.zqh7y.showonce.model.Role

/**
 * Who is signed in, when the page doesn't write an address: "Account: Office. Switch account", "Work profile. Switch". The kind of thing is
 * said by one word, and what stands beside it is its value. Without such a word nobody can tell a name from a button.
 */
internal object Accounts {
    private const val KIND = "account|profile|аккаунт|профиль|учетная запись|учетка|" +
        "акаунт|профіль|обліковий запис|חשבון|פרופיל|cuenta|perfil|compte|profil|konto|hesap|profilo"
    private const val AS =
        "signed in as|logged in as|sessão iniciada como|accesso eseguito come|zalogowano jako|ingelogd als|inloggad som|" +
            "مسجل الدخول باسم|вы вошли как|вход выполнен как|ви увійшли як|" +
            "מחובר בתור|מחוברת בתור|מחובר כ|conectado como|connecté en tant que|angemeldet als"

    /** "Account: Office", "Signed in as Office" */
    private val behind = Regex("^(?:(?:[\\p{L}']+ ){0,2}(?:$KIND)\\s*(?::|\\s-\\s|=)|(?:$AS))\\s*([^,.;|\\n·•()]{1,40}).*", RegexOption.DOT_MATCHES_ALL)

    /** "Account, Office. Switch account": then a comma is enough, because the thing says itself that there are several. */
    private val several = Regex("^(?:$KIND)\\s*,\\s*([^,.;|\\n·•()]{1,40})[,.;|\\n·•(].*", RegexOption.DOT_MATCHES_ALL)

    /** "Work profile. Switch" */
    private val before = Regex("^([\\p{L}' ]{2,30}) (?:$KIND)[,.;|\\n·•(].*", RegexOption.DOT_MATCHES_ALL)

    private val change = WordList(
        "switch*", "change", "other accounts", "смен*", "переключ*", "сменить", "змін*", "перемк*", "החלפת", "החלף", "מעבר", "cambiar", "changer",
        "wechseln", "değiştir",
        "cambia", "zmień", "przełącz",
    )
    private val card = Regex("^(?:sim|esim|sim card|сим|сим карта|сімка|סים|כרטיס סים)\\s*[#:-]?\\s*(\\d)$")

    fun named(raw: String?): String? {
        val clean = Clean.text(raw)
        val value = behind.matchEntire(clean) ?: (several.matchEntire(clean) ?: before.matchEntire(clean))?.takeIf { change.matches(clean) } ?: return null
        return value.groupValues[1].trim().takeIf { v -> v.any(Char::isLetter) && v.none(Char::isDigit) && !change.matches(v) && !isNews(v) }
    }

    private val writes = Regex(
        "(?:write|reply|answer|comment|post|send|message|chat|type|speak)\\b.{0,24}? as (.+)|" +
            "(?:als|as|как|как бы|від імені|как пользователь|от имени|від|як|בתור|en tant que|como|come|jako|som) (.+?) " +
            "(?:schreiben|antworten|kommentieren|senden|posten|reageren|schrijven|antwoorden|yaz\\p{L}*)|" +
            "(?:напис\\p{L}*|писать|ответ\\p{L}*|сообщение|коммент\\p{L}*|відповіс\\p{L}*|писати|повідомлення) (?:от имени|від імені|как|як) (.+)|" +
            "(?:לכתוב|כתיבה|כתוב|כתבו|להשיב|תגובה|הגב|הודעה) (?:בתור|בשם) (.+)|" +
            "(?:escrib\\p{L}*|respond\\p{L}*|coment\\p{L}*|mensa\\p{L}*|escrev\\p{L}*|envi\\p{L}*) (?:como) (.+)|" +
            "(?:écri\\p{L}*|répond\\p{L}*|comment\\p{L}*|message) en tant que (.+)|(?:scriv\\p{L}*|rispond\\p{L}*|comment\\p{L}*) come (.+)|" +
            "(?:napisz|odpowiedz|skomentuj) jako (.+)",
    )

    /** "Write as Frida" in an empty field. */
    fun writer(hint: String?): String? = hint?.let { writes.matchEntire(Clean.text(it).trimEnd('.', '…', ' ')) }?.groupValues?.drop(1)
        ?.firstOrNull(String::isNotEmpty)?.trim()?.takeIf { it.length <= LONGEST && it.any(Char::isLetter) }

    /** "@anna" or "anna@home.example", also inside of a line. */
    internal val address = Regex("(?<![\\w.])(?:[\\w.+-]+)?@[\\w-]+(?:\\.[\\w-]+)*")

    /**
     * Both accounts of his stand in one list, and at every row stands which one it is. Then the same friend is there twice, and only one of the two
     * is the one from the show.
     * @return which one the row around [node] belongs to. Null when this list isn't mixed
     */
    fun mixed(look: Look, node: Int): String? {
        val nodes = look.screen.nodes
        val (list, row) = look.rowOf(node) ?: return null
        val rows = look.rows(list).filter { it.real }
        if (rows.size < FEWEST_ROWS) return null
        val pieces = rows.associate { r ->
            r.node to (sequenceOf(r.node) + look.screen.below(r.node)).filter(look::visible).flatMap { i -> sequenceOf(nodes[i].text, nodes[i].description) }
                .filterNotNull().flatMap { it.split(between).asSequence() }.map(Clean::text)
                .filter { t -> t.any(Char::isLetter) && t.length <= LONGEST && t != Clean.text(r.name) && isStill(t) }.toSet()
        }
        val mine = pieces[row].orEmpty()
        val accounts = pieces.values.flatten().filter { address.matches(it) }.groupingBy { it }.eachCount()
        val isByAddress = accounts.size >= 2 && accounts.size < rows.size && accounts.values.max() > 1 &&
            pieces.values.count { p -> p.any { it in accounts } } * 3 >= rows.size * 2
        if (isByAddress) return mine.singleOrNull { it in accounts }
        // "Work" beside the name in some rows and "Private" in all the others.
        fun isBesideName(r: Int, t: String) = look.screen.below(r).any { i ->
            nodes[i].text?.let(Clean::text) == t && rows.first { it.node == r }.name.let { n ->
                n != null && look.screen.below(r).any { k ->
                    // What stands on a button of its own says what it does, and "Sent" after that.
                    k != i && nodes[k].text?.let(Clean::text) == Clean.text(n) && look.pressable(i) == look.pressable(k) &&
                        nodes[i].box.centerY in nodes[k].box.top..nodes[k].box.bottom
                }
            }
        }
        val beside = pieces.mapValues { (r, all) -> all.filter { isBesideName(r, it) }.toSet() }
        val often = beside.values.flatten().groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        return beside[row].orEmpty().firstOrNull { a ->
            a in often && often.any { b -> b != a && beside.values.count { (a in it) != (b in it) } == rows.size }
        }
    }

    /** No hour, no state and nothing that became of a message. */
    private fun isStill(t: String): Boolean =
        !Numbers.isNews(t) && !Numbers.hasTime(t) && (t.none(Char::isDigit) || address.matches(t)) && PostSigns.read(t) == null &&
            !States.isState(t) && !Persons.isOnlyChanging(t)

    private val between = Regex("\\n|\\s*[;·•|]\\s*|[,.]\\s+")
    private const val FEWEST_ROWS = 3
    private const val LONGEST = 40

    /** "Account: 3 new", "Profile: online" say how it is today, and not whose it is. */
    private fun isNews(value: String): Boolean = Label(value).reading.let { r -> r.rest.isEmpty() && r.meanings.isNotEmpty() && r.meanings.all { it in news } }

    private val news =
        setOf(Meaning.ONLINE, Meaning.OFFLINE, Meaning.ON, Meaning.OFF, Meaning.CREATE, Meaning.OPEN, Meaning.SETTINGS, Meaning.ACTIVE, Meaning.INACTIVE)

    fun card(raw: String?): String? = card.matchEntire(Clean.text(raw))?.let { "SIM ${it.groupValues[1]}" }
}

/** What stands in place of a title while there is no network. */
internal object Network {
    private val missing = WordList(
        "waiting for network", "waiting for connection", "waiting for internet", "connecting", "no connection", "no internet", "no network",
        "you are offline",
        "you're offline", "reconnecting",
        "ожидание сети", "ожидание соединения", "ожидание подключения", "ждем сеть", "соединение", "подключение", "нет сети", "нет соединения",
        "нет интернета",
        "нет подключения", "вы не в сети",
        "ממתין לרשת", "ממתינה לרשת", "ממתין לחיבור", "מתחבר", "אין חיבור", "אין אינטרנט", "אין רשת",
        "очікування мережі", "з'єднання", "немає мережі", "немає інтернету",
        "esperando la red", "esperando conexión", "conectando", "sin conexión", "en attente du réseau", "en attente de connexion", "connexion en cours",
        "pas de connexion",
        "warten auf netzwerk", "warte auf netzwerk", "verbindung wird hergestellt", "keine verbindung", "kein internet", "ağ bekleniyor", "bağlanıyor",
        "in attesa della rete",
        "connessione in corso", "nessuna connessione", "oczekiwanie na sieć", "łączenie", "brak połączenia",
        "esperando red", "esperando a la red", "sin internet", "sin red", "in attesa di rete", "in attesa di connessione", "nessuna rete",
        "senza connessione", "aguardando rede", "aguardando a rede",
        "à espera da rede", "aguardando conexão", "sem conexão", "sem ligação", "sem internet", "sem rede", "wachten op netwerk", "wachten op verbinding",
        "geen verbinding", "geen internet", "geen netwerk",
        "verbinden", "väntar på nätverk", "väntar på anslutning", "ingen anslutning", "inget nätverk", "ansluter", "в очікуванні мережі", "немає з'єднання",
        "pas de réseau", "pas d'internet", "kein netz",
        "internet yok", "bağlantı yok", "brak sieci", "brak internetu", "في انتظار الشبكة", "بانتظار الشبكة", "في انتظار الاتصال", "لا يوجد اتصال",
        "لا يوجد إنترنت", "جار الاتصال",
    )
    private val around =
        setOf(
            "for", "to", "the", "a", "internet", "network", "connection", "now", "сети", "к", "с", "интернету", "подключения", "соединения", "לאינטרנט", "לרשת",
            "la", "de", "der", "zum", "a", "conexión", "connessione", "verbindung",
        )

    /** Nothing else may stand in that line. */
    fun isMissing(raw: String?): Boolean {
        val clean = Clean.text(raw)
        if (clean.isEmpty() || clean.length > LONGEST || !missing.matches(clean)) return false
        return Clean.words(missing.cut(clean)).none { w -> w.any(Char::isLetterOrDigit) && w !in around }
    }

    /** Somewhere on the page itself, and not in what somebody wrote. */
    fun isShown(look: Look): Boolean = isMissing(look.screen.title) || look.screen.nodes.indices.any { i ->
        val n = look.screen.nodes[i]
        !n.editable && look.visible(i) && isMissing(n.text ?: n.description) && look.rowOf(i) == null
    }

    private const val LONGEST = 60
}
