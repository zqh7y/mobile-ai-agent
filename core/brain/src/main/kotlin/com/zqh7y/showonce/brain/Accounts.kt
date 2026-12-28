package com.zqh7y.showonce.brain

/**
 * Who is signed in, when the page doesn't write an address: "Account: Office. Switch account", "Work profile. Switch". The kind of thing is
 * said by one word, and what stands beside it is its value. Without such a word nobody can tell a name from a button.
 */
internal object Accounts {
    private const val KIND = "account|profile|аккаунт|профиль|учетная запись|учетка|" +
        "акаунт|профіль|обліковий запис|חשבון|פרופיל|cuenta|perfil|compte|profil|konto|hesap|profilo"
    private const val AS = "signed in as|logged in as|вы вошли как|вход выполнен как|ви увійшли як|" +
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
    private val card = Regex("^(?:sim|esim|sim card|сим|сим карта|сімка|סים|כרטיס סים)\\s*[:#-]?\\s*(\\d)$")

    fun named(raw: String?): String? {
        val clean = Clean.text(raw)
        val value = behind.matchEntire(clean) ?: (several.matchEntire(clean) ?: before.matchEntire(clean))?.takeIf { change.matches(clean) } ?: return null
        return value.groupValues[1].trim().takeIf { v -> v.any(Char::isLetter) && v.none(Char::isDigit) && !change.matches(v) && !isNews(v) }
    }

    /** "Account: 3 new", "Profile: online" say how it is today, and not whose it is. */
    private fun isNews(value: String): Boolean = Label(value).reading.let { r -> r.rest.isEmpty() && r.meanings.isNotEmpty() && r.meanings.all { it in news } }

    private val news =
        setOf(Meaning.ONLINE, Meaning.OFFLINE, Meaning.ON, Meaning.OFF, Meaning.CREATE, Meaning.OPEN, Meaning.SETTINGS, Meaning.ACTIVE, Meaning.INACTIVE)

    fun card(raw: String?): String? = card.matchEntire(Clean.text(raw))?.let { "sim ${it.groupValues[1]}" }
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
        setOf("for", "to", "the", "a", "internet", "network", "now", "сети", "к", "с", "интернету", "לאינטרנט", "לרשת", "la", "de", "der", "zum")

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
