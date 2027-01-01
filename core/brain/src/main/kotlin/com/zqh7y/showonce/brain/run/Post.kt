package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Aftermath
import com.zqh7y.showonce.brain.CalledToday
import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.HALF_DAY
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Network
import com.zqh7y.showonce.brain.NewLines
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.brain.WordList
import com.zqh7y.showonce.model.Role

/** What a page says about a message on its way. */
internal enum class PostSign {
    /** "Not sent. Tap to try again", or a red mark beside it. */
    LOST,

    /** "Waiting for network". Most apps send it later by themselves. */
    WAITING,

    /** "Sending…" */
    ON_ITS_WAY,

    /** "Delivered", "Seen" */
    OUT,
}

/** The lines and marks that are nothing but such a sign. "My mail says: not sent" is what somebody wrote. */
internal object PostSigns {
    fun read(raw: String?): PostSign? {
        val clean = Clean.text(raw)
        if (clean.isEmpty() || clean.length > LONGEST) return null
        if (clean in marks) return PostSign.LOST
        if (clean in clocks) return PostSign.ON_ITS_WAY
        return when {
            isOnly(clean, waiting) || isPlanned(clean) -> PostSign.WAITING
            isOnly(clean, lost) -> PostSign.LOST
            isOnly(clean, onItsWay) -> PostSign.ON_ITS_WAY
            clean in ticks || isOnly(clean, out) -> PostSign.OUT
            else -> null
        }
    }

    /** "! see you": the mark stands in front of the words that didn't go. */
    fun isMark(word: String): Boolean = Clean.text(word) in marks

    /** "Goes out at 18:00": the hour alone would be the one of the message. */
    private fun isPlanned(clean: String): Boolean {
        val rest = hour.replace(clean, " ")
        return rest != clean && isOnly(Clean.text(rest), later)
    }

    private val hour = Regex("(?:-|\\b)\\d{1,2}[.:]\\d{2}(?:\\s*$HALF_DAY)?(?:'\\p{L}+)?")
    private val later = WordList(
        "goes out", "will go out", "going out", "will be sent", "to be sent", "scheduled", "will send", "sends", "waits until", "уйдёт", "уйдет", "отправится",
        "будет отправлено", "запланировано", "יישלח", "תישלח", "מתוזמן", "partira", "sera envoyé", "sera envoyée", "envoi prévu", "programmé", "programmée",
        "gidecek", "gönderilecek", "zamanlandı", "saldrá", "se enviará", "programado", "wird gesendet", "geht raus", "geplant", "sarà inviato", "programmato",
        "será enviado", "agendado", "agendada", "zostanie wysłane", "zaplanowano", "wordt verzonden", "gepland", "skickas", "буде надіслано", "заплановано",
    )

    private fun isOnly(clean: String, list: WordList): Boolean =
        list.matches(clean) && Clean.words(list.cut(clean)).none { w -> w.any(Char::isLetterOrDigit) && w !in around }

    private const val LONGEST = 90
    private val marks = setOf("!", "!!", "⚠", "❗", "❕", "⛔")

    /** The little clock where the ticks come later. */
    private val clocks = (0x1F550..0x1F567).mapTo(hashSetOf("⏳", "⌛")) { String(Character.toChars(it)) }

    private val ticks = setOf("✓", "✓✓", "✔", "✔✔")

    private val out = WordList(
        "sent", "delivered", "seen", "read", "opened", "received", "отправлено", "доставлено", "прочитано", "просмотрено", "открыто", "נשלח", "נשלחה",
        "נמסר", "נמסרה",
        "נקרא", "נקראה", "נצפה", "נצפתה", "נפתח", "נפתחה", "הגיע", "הגיעה", "надіслано", "доставлено", "прочитано", "enviado", "entregado", "leído",
        "visto", "envoyé", "distribué", "lu",
        "vu", "gesendet",
        "zugestellt", "gelesen", "gesehen", "gönderildi", "iletildi", "görüldü", "okundu", "inviato", "consegnato", "letto", "wysłano", "dostarczono",
        "wyświetlono", "прочитано", "відкрито", "enviada", "entregada", "leída", "vista", "distribuée", "envoyée", "lue", "vue", "inviata", "consegnata",
        "letta", "visualizzato", "enviado", "entregue",
        "lida", "lido", "verzonden", "bezorgd", "afgeleverd", "gelezen", "gezien", "skickat", "levererat", "läst", "sett", "تم الإرسال", "تم التسليم",
        "تمت القراءة", "مقروءة",
    )

    private val waiting = WordList(
        "being checked", "being reviewed", "under review", "in review", "waiting for review", "awaiting review", "awaiting approval", "waiting for approval",
        "на проверке", "проверяется", "ожидает проверки", "ожидает одобрения", "בבדיקה", "ממתין לאישור", "ממתינה לאישור", "en cours de vérification",
        "en attente de validation", "en attente d'approbation", "denetleniyor", "inceleniyor", "onay bekliyor", "en revisión", "pendiente de aprobación",
        "wird geprüft", "in prüfung", "in verifica", "in revisione", "em análise", "em revisão", "w trakcie sprawdzania", "wordt gecontroleerd",
        "granskas", "перевіряється", "на перевірці",
        "in line", "goes out when", "goes out with", "уйдёт при", "уйдет при", "уйдёт когда", "уйдет когда", "יישלח כש*", "תישלח כש*",
        "saldrá cuando", "wyjdzie po",
        "waiting for network", "waiting for connection", "waiting for internet", "waiting to send", "waiting to be sent", "will be sent when",
        "will send when",
        "not sent yet", "queued", "pending", "scheduled to send",
        "ожидание сети", "ожидание соединения", "ожидание подключения", "ожидает отправки", "ждет отправки", "ждем сеть", "в очереди", "будет отправлено",
        "ממתין לרשת", "ממתינה לרשת", "ממתין לחיבור", "ממתין לשליחה", "ממתינה לשליחה", "בהמתנה", "בתור",
        "очікування мережі", "очікує надсилання", "esperando la red", "esperando conexión", "en attente", "wartet auf", "warten auf netzwerk",
        "ağ bekleniyor",
        "in attesa", "oczekiwanie na sieć", "en cola", "pendiente", "wartet", "in warteschlange", "sırada", "bekliyor", "in coda", "w kolejce", "oczekuje",
        "esperando red", "esperando a la red", "in attesa di rete", "in attesa della rete", "in attesa di connessione", "aguardando rede",
        "aguardando a rede", "à espera da rede", "aguardando conexão", "pendente",
        "wachten op netwerk", "wachten op verbinding", "in de wachtrij", "väntar på nätverk", "väntar på anslutning", "väntar", "في انتظار الشبكة",
        "بانتظار الشبكة", "في انتظار الاتصال", "قيد الانتظار",
    )

    private val lost = WordList(
        "pas été envoyé", "pas été envoyée", "nicht versendet", "no se envió", "nie została wysłana", "não foi enviado",
        "not sent", "wasn't sent", "was not sent", "weren't sent", "unsent", "not delivered", "wasn't delivered", "undelivered", "couldn't send",
        "could not send",
        "couldn't be sent", "could not be sent", "can't send", "cannot send", "unable to send", "didn't send", "failed", "failure", "error",
        "try again", "retry",
        "resend", "send again", "no connection", "no internet", "couldn't deliver",
        "не отправлен*", "неотправлен*", "не доставлен*", "не удалось", "ошибка", "повторить", "повторите", "повтори", "попробуйте", "отправить еще раз",
        "отправить снова", "переслать еще раз", "нет соединения", "нет интернета", "не ушло", "сбой",
        "לא נשלח", "לא נשלחה", "לא נשלחו", "לא נמסר", "לא נמסרה", "נכשל", "נכשלה", "נסה שוב", "נסו שוב", "נסי שוב", "שגיאה", "שלח שוב", "שליחה חוזרת",
        "אין חיבור", "אין אינטרנט",
        "не надіслан*", "не вдалося", "помилка", "no enviado", "no se pudo", "reintentar", "non envoyé", "échec", "réessayer", "nicht gesendet",
        "fehlgeschlagen", "erneut versuchen", "gönderilemedi", "tekrar dene", "non inviato", "riprova", "nie wysłano", "spróbuj ponownie",
        "не вдалось", "спробуйте ще раз", "повторити", "немає з'єднання", "no enviada", "no entregado", "no entregada", "no se ha enviado", "no se entregó",
        "error al enviar", "inténtalo de nuevo",
        "non envoyée", "non distribué", "non distribuée", "pas envoyé", "pas distribué", "erreur", "nicht zugestellt", "nicht gesendet", "nicht verschickt",
        "konnte nicht gesendet werden",
        "nicht übermittelt", "fehler", "iletilmedi", "gönderilmedi", "iletilemedi", "teslim edilmedi", "başarısız", "hata", "non inviata", "non consegnato",
        "non consegnata", "invio non riuscito", "invio fallito",
        "errore", "nie dostarczono", "niedostarczono", "nie doręczono", "nie udało się wysłać", "nie udało się", "błąd", "não enviada", "não enviado",
        "não entregue", "não foi enviada", "não foi possível enviar",
        "falha", "falhou", "erro", "tentar novamente", "tente novamente", "niet verzonden", "niet bezorgd", "niet afgeleverd", "verzenden mislukt",
        "mislukt", "opnieuw proberen", "probeer opnieuw",
        "call failed", "didn't connect", "couldn't connect", "не состоялся", "нет связи", "не відбувся", "немає зв'язку", "falló", "fallida", "sin conexión",
        "sin internet", "nieudane", "nieudana", "brak połączenia", "brak internetu", "échoué", "échouée", "pas de connexion", "keine verbindung",
        "nessuna connessione", "non riuscita", "sem conexão", "sem internet", "bağlantı yok", "geen verbinding", "ingen anslutning", "لا يوجد اتصال",
        "inte skickat", "inte levererat", "ej skickat", "ej levererat", "kunde inte skickas", "kunde inte skicka", "misslyckades", "försök igen",
        "لم يتم الإرسال", "لم يتم التسليم", "لم ترسل", "لم تصل", "تعذر الإرسال", "فشل الإرسال", "فشل", "إعادة المحاولة", "أعد المحاولة", "خطأ",
    )

    private val onItsWay = WordList(
        "sending", "uploading", "отправка", "отправляется", "отправляем", "загрузка", "שולח", "שולחת", "נשלח כעת", "בשליחה", "надсилання", "enviando",
        "envoi",
        "wird gesendet", "gönderiliyor", "invio", "invio in corso", "wysyłanie", "a enviar", "wordt verzonden", "verzenden", "skickar", "skickas",
        "جار الإرسال", "جاري الإرسال", "يتم الإرسال",
    )

    /** These may stand around a sign. */
    private val around = setOf(
        "message", "messages", "photo", "video", "sticker", "file", "tap", "touch", "click", "press", "hold", "here", "to", "again", "the", "this", "your",
        "a",
        "goes", "out", "with", "שיחה", "השיחה", "вызов", "chamada", "уйдёт", "уйдет", "подключении", "связи", "יישלח", "תישלח", "כשיהיה", "כשתהיה",
        "חיבור", "saldrá", "cuando", "haya", "conexión",
        "wyjdzie", "po", "połączeniu", "call", "звонок", "вызов", "дзвінок", "llamada", "połączenie", "appel", "anruf", "chiamata", "chamada",
        "arama", "oproep", "samtal", "z", "internetem",
        "at", "last", "latest", "until", "в", "у", "до", "последнее", "последние", "ваше", "твоё", "твое", "останнє", "האחרונה", "האחרונות", "שלך",
        "ב", "ב-", "עד", "votre",
        "ton", "dernier", "n'a", "n", "à", "été", "son", "mesajın", "mesajınız", "saat", "último", "tu", "su", "letzte", "deine", "ihre", "wurde",
        "ultimo", "tuo",
        "última", "sua", "ostatnia", "twoja", "laatste", "je", "senaste", "ditt",
        "it", "for", "details", "more", "please", "and", "send", "sending", "sent", "you", "are", "you're", "re", "back", "online", "now", "is", "network",
        "connection", "check", "delivery", "be", "when", "connected", "t",
        "сообщение", "сообщения", "сообщений", "фото", "видео", "стикер", "файл", "нажмите", "коснитесь", "чтобы", "еще", "раз", "снова",
        "отправить", "отправки",
        "отправка", "попытку", "доставка", "сеть", "сети", "когда", "появится", "для", "при", "проверьте",
        "הודעה", "ההודעה", "הודעות", "תמונה", "התמונה", "מדבקה", "לחץ", "לחצו", "לחצי", "הקש", "הקישו", "כדי", "לנסות", "לשלוח", "שוב", "שליחה",
        "השליחה", "רשת",
        "повідомлення", "mensaje", "message", "versand", "nachricht", "mesaj", "messaggio", "wiadomość", "mensagem", "bericht", "meddelande", "رسالة",
        "الرسالة", "toca", "para", "volver", "a", "de", "appuyez", "pour", "tippen", "um", "zu", "erneut", "dokun", "için",
        "tocca", "per", "dotknij", "aby", "toque", "tik", "om", "te", "tryck", "för", "att", "corso", "in", "cours", "en", "le", "la", "el", "il", "die",
        "der", "das", "o", "het", "de",
    )
}

/**
 * Whatever went out to somebody in this run, and what the pages say about it afterwards. Many apps say "Not sent" only seconds later,
 * and then in the list of chats. Only what is new counts: an old message that never went out was there before, and so was a friend
 * who wrote "not sent".
 */
internal class Post {
    /** @property who as he is called in the task. */
    private class Letter(val step: Int, val who: String, val names: Set<String>, val text: String?, var at: Long, var app: String?, val from: String?) {
        var sign: PostSign? = null

        /** The app itself said so beside the message. */
        var isBeside = false

        /** Only the title of the page said that there is no network. */
        var byTitle = false

        /** The app said that it went out, or another page was seen after it, and there was a network. */
        var wasOnline = false

        /** A line came up right after it that nobody knows, neither from the show nor by its words. */
        var isDoubted = false

        /** "Delivered" stood beside it. */
        var wasSeenOut = false

        /** What was pressed beside his name, when the button itself says how far it is. */
        var button: Button? = null

        /** What the page said before he did it himself. */
        var old: Map<String, Int> = emptyMap()

        fun waits() {
            sign = PostSign.WAITING
            byTitle = true
        }

        /** He let the app try it once more. So what the page said until then is over as soon as it is gone. */
        var isTriedAgain = false

        /** The page before it went out, until the message was seen in the chat, and where it stood then. */
        var pageBefore: Look? = null
        var isTyped = true
        var stand: SentText.Stand? = null
        var standsIn: String? = null

        /** Since then it doesn't stand there any more, or -1. */
        var goneSince = -1L
    }

    /** "Wave" in Anna's row. It says "Waved" afterwards, and "Wave" again when that didn't work. */
    private class Button(look: Look, node: Int) {
        val owner = look.owner(node)
        val role = look.screen.nodes[node].role
        val id = look.screen.nodes[node].viewId
        val name = look.face(node).name
        var hasChanged = false

        /** Null when he isn't in view. */
        fun isAsBefore(look: Look): Boolean? {
            val o = owner ?: return null
            val his = look.screen.nodes.indices.filter { i ->
                look.screen.nodes[i].let { it.role == role && it.viewId == id } && look.visible(i) &&
                    look.isOwnedBy(i, o)
            }
            // Two with this name, or none.
            return his.singleOrNull()?.let { look.face(it).name == name }
        }
    }

    private class Line(
        val sign: PostSign,
        val key: String,
        val row: String?,
        val names: List<String>,
        val isLast: Boolean,
        val isInTalk: Boolean = false,
        val said: String? = null,
    )

    private val letters = ArrayList<Letter>()

    /** So many lines like these were seen until now, on every page. */
    private val before = HashMap<String, Int>()

    /** The last page that could say so said that there is no network. */
    var isOffline = false
        private set

    fun clear() {
        letters.clear()
        before.clear()
        isOffline = false
    }

    /** Step [i] went out to all of [people]: the name in the task, and the name in the title. */
    fun wentOut(i: Int, people: List<Set<String>>, text: String?, look: Look?, now: Long, node: Int? = null, isHis: Boolean = false, isTyped: Boolean = true) {
        for (p in people) {
            if (p.isNotEmpty()) {
                letters +=
                    Letter(
                        i,
                        p.first(),
                        p,
                        text?.let(Clean::text)?.take(ENOUGH)?.takeIf {
                            it.isNotEmpty()
                        },
                        now,
                        look?.screen?.packageName,
                        look?.let(Persons::heading),
                    ).also { l ->
                        if (look != null && node != null) l.button = Button(look, node)
                        if (look != null && l.text != null && Persons.isChat(look)) l.pageBefore = look
                        l.isTyped = isTyped
                        // What stands there already is about something older.
                        if (look != null && isHis) l.old = read(look).groupingBy { it.key }.eachCount()
                        if (isOffline) l.waits()
                    }
            }
        }
    }

    /** He looked after it himself. */
    fun isSettled(i: Int) {
        letters.removeAll { it.step == i }
    }

    /** Somebody was meant to get what step [i] did. */
    fun knows(i: Int): Boolean = letters.any { it.step == i }

    /** The only one who was meant to get what step [i] did. */
    fun whoGets(i: Int): String? = letters.filter { it.step == i }.map { it.who }.distinct().singleOrNull()

    fun isToSeveral(i: Int): Boolean = letters.count { it.step == i } > 1

    /** The page shows that it didn't go, in whatever words. */
    fun isLost(i: Int) = letters.filter { it.step == i }.forEach { it.sign = PostSign.LOST }

    /** The app keeps it until an hour that it names. */
    fun isForLater(i: Int) = letters.filter { it.step == i && it.sign != PostSign.LOST }.forEach { it.sign = PostSign.WAITING }

    /** The app said something about it that is understood. */
    fun hasSign(i: Int): Boolean = letters.any { it.step == i && it.sign == PostSign.LOST }

    /** It goes out as soon as there is a network, and he is told so at the end. */
    fun isStillWaiting(i: Int): Boolean = letters.any { it.step == i && (it.sign == PostSign.WAITING || isOffline && it.sign != null) }

    /** The app said something about it that is understood: it waits, it failed or it is out. */
    fun isHeard(i: Int): Boolean = letters.any { it.step == i && it.sign != null }

    /**
     * One press went to several, and now a line comes up with the names of only some of them. "Not sent to Anna" is about her, and "Sent to
     * Anna" is about the others. Without a word that is known it counts only when the line that came up in the show had no name in it.
     * @return true when it is clear now who didn't get it
     */
    fun isNamed(i: Int, lines: List<String>, isOtherwiseWithout: Boolean): Boolean {
        val lost = lostIn(letters.filter { it.step == i }, lines, isOtherwiseWithout) ?: return false
        lost.forEach { it.sign = PostSign.LOST }
        return true
    }

    private fun lostIn(all: List<Letter>, lines: List<String>, isOtherwiseWithout: Boolean): List<Letter>? {
        // A row read out in one piece: "Anna, online".
        fun namesOf(l: Letter) = l.names.flatMapTo(LinkedHashSet()) { listOf(it, it.substringBefore(',')) }
        for (sentence in lines.flatMap { it.split(". ", "\n", "; ") }.map(Clean::text)) {
            val his = all.filter { l -> namesOf(l).any { holds(sentence, it) } }
            if (his.isEmpty()) continue
            val sign = PostSigns.read(his.flatMap(::namesOf).sortedByDescending { it.length }.fold(sentence) { s, n -> s.replace(Clean.text(n), " ") })
            if (sign == PostSign.WAITING || sign == PostSign.ON_ITS_WAY) continue
            return when {
                sign == PostSign.LOST -> his
                !isOtherwiseWithout || his.size == all.size -> continue
                sign == PostSign.OUT -> all - his.toSet()
                else -> his
            }
        }
        return null
    }

    private fun holds(sentence: String, name: String): Boolean {
        val n = Clean.text(name)
        val at = if (n.isEmpty()) -1 else sentence.indexOf(n)
        return at >= 0 && sentence.getOrNull(at - 1)?.isLetterOrDigit() != true && sentence.getOrNull(at + n.length)?.isLetterOrDigit() != true
    }

    /** The button beside his name says something else since it was pressed. */
    fun hasChanged(i: Int): Boolean = letters.any { it.step == i && it.button?.hasChanged == true }

    /** He pressed "Try again" himself. Whether it goes out this time, only the page can tell. */
    fun isTriedAgain(i: Int, now: Long) = letters.filter { it.step == i }.forEach {
        it.sign = null
        it.at = now
        it.isTriedAgain = true
    }

    /** Did anything go out to him in this run? */
    fun hasSent(name: String): Boolean = letters.any { name in it.names }

    /** So long ago something went out, and nobody has heard that it didn't. */
    fun isWaiting(now: Long, millis: Long): Boolean = letters.lastOrNull()?.let { now - it.at < millis && it.sign == null } == true

    /** The last thing that went out was for this one. */
    fun isLast(name: String): Boolean = letters.lastOrNull()?.let { name in it.names } == true

    fun hasSent(name: String, text: String): Boolean = Clean.text(text).take(ENOUGH).let { t -> letters.any { name in it.names && it.text == t } }

    /** @param here whose chat it may be, besides those who got something. */
    fun look(look: Look, here: String?, now: Long) {
        val isMissing = Network.isShown(look)
        if (isMissing) {
            isOffline = true
        } else if (isOffline && !Persons.isChat(look) && rowNames(look).size >= A_LIST) {
            isOffline = false
        }
        if (letters.isEmpty() && here == null) return
        val open = (letters.flatMapTo(LinkedHashSet()) { it.names } + listOfNotNull(here)).firstOrNull { Persons.isChat(look) && Persons.isOpen(look, it) }
        // "Use photo" was pressed in the camera of the phone, and the photo stands in the chat of the app that had opened it.
        letters.lastOrNull()?.takeIf { l -> !l.isTyped && l.sign == null && now - l.at < LAST_MILLIS && open != null && open in l.names }?.let {
            it.app = look.screen.packageName
        }
        val mine = letters.filter { l -> l.app == look.screen.packageName && (open == null || open in l.names) }
        if (open != null) mine.forEach { watch(it, look, now) }
        // Only what the app says now counts, but "not sent" stays said.
        val seen = if (open != null) mine else mine.filter { l -> rowNames(look).ifEmpty { looseNames(look) }.any { n -> l.names.any { isHim(n, it) } } }
        val heading = Persons.heading(look)
        // The chat of somebody who got nothing yet. What stands at one of the messages there is about that one, and not about the last thing that went out.
        val isAnothers = open == null && heading != null && Persons.isChat(look) && mine.none { it.from == heading }
        val lines = read(look).filterNot { isAnothers && it.isInTalk }
        // "is typing" may stand below the name one moment and be gone the next.
        val page = open?.lineSequence()?.first()?.trim()
        for (l in mine) {
            val asBefore = l.button?.isAsBefore(look) ?: continue
            if (!asBefore) {
                l.button?.hasChanged = true
            } else if (l.button?.hasChanged == true) {
                l.sign = PostSign.LOST
            }
        }
        seen.forEach { l -> if (isOver(l, look, lines, isMissing, isChat = open != null, now)) l.sign = null }
        if (open == null && !isMissing && heading != null) seen.forEach { l -> if (l.from != heading) l.wasOnline = true }
        mine.forEach { l ->
            if (lines.any { isOut(look, it, l, open != null) }) {
                l.wasOnline = true
                l.wasSeenOut = true
            }
        }
        // A little message that went away and came again is about something new.
        val shown = lines.filter { it.row == null }.mapTo(HashSet()) { "$page|${it.key}" }
        PostSign.entries.map { "$page|$it" }.filter { it !in shown }.forEach(before::remove)
        for ((key, all) in lines.filter { it.sign != PostSign.OUT }.groupBy { "$page|${it.key}" }) {
            // A little message at the bottom comes when the next page is open already. This one has just got nothing.
            if (open != null && mine.isEmpty() && all[0].row == null && all[0].sign == PostSign.LOST && key !in before) {
                letters.lastOrNull()?.takeIf { it.sign == null && !it.wasSeenOut && now - it.at < TOAST_MILLIS }?.sign = PostSign.LOST
            }
            val known = maxOf(before[key] ?: 0, mine.lastOrNull()?.old?.get(all[0].key) ?: 0)
            val others = all.drop(known).count { !judge(look, it, mine, isChat = open != null, now) }
            before[key] = known + others
        }
        // "Waiting for network…" above the page is about everything that nobody has seen going out.
        if (isMissing) {
            letters.filter { l -> l.app == look.screen.packageName && l.sign == null && !l.wasOnline }.forEach { it.waits() }
        }
    }

    /** Some apps take a message away again a moment after it stood in the chat. Whatever they say about it then, she didn't get it. */
    private fun watch(l: Letter, look: Look, now: Long) {
        val was = l.stand
        if (was == null) {
            l.stand = l.pageBefore?.let { SentText.Stand.of(it, look, l.text.orEmpty(), isWhole = !l.isTyped) } ?: return
            l.pageBefore = null
            l.standsIn = nameOn(look)
            return
        }
        // Another page that only seems to be his.
        if (nameOn(look) != l.standsIn) return
        when (was.isThere(look)) {
            true -> l.goneSince = -1

            false -> {
                if (l.goneSince < 0) l.goneSince = now
                if (now - l.goneSince >= GONE_MILLIS) l.sign = PostSign.LOST
            }

            null -> Unit
        }
    }

    /** Without what he does right now. */
    private fun nameOn(look: Look): String? = Persons.heading(look)?.lineSequence()?.first()?.substringBefore(',')?.trim()

    /**
     * What the app said about a letter counts until it says something else. A row in the list of chats without a word about it says nothing: many
     * apps show only there who wrote what.
     */
    private fun isOver(l: Letter, look: Look, lines: List<Line>, isOffline: Boolean, isChat: Boolean, now: Long): Boolean {
        if (l.sign == PostSign.LOST) return l.isTriedAgain
        if (lines.any { isOut(look, it, l, isChat) }) return true
        if (l.sign == PostSign.ON_ITS_WAY && now - l.at >= MOST_MILLIS) l.sign = PostSign.WAITING
        // The chat was left while it said "Sending…". The list doesn't say that it arrived, so nobody knows.
        // A button in a row shows it by itself.
        if (l.sign == PostSign.ON_ITS_WAY && !isChat && l.button == null) return false
        if (l.sign != PostSign.WAITING) return true
        if (l.byTitle) return !isOffline && !isChat && Persons.heading(look) != null
        // The very line that said "Pending" is there, and it doesn't say so any more.
        return isChat && l.isBeside && lastRows(look).any { row -> l.text != null && l.text in row && lines.none { it.row == row } }
    }

    /** "Delivered", below the last message with these words or in his row. Yesterday's words may be the same, and those were delivered. */
    private fun isOut(look: Look, line: Line, l: Letter, isChat: Boolean): Boolean = line.sign == PostSign.OUT && line.row != null &&
        if (isChat) {
            l.text != null && l.text in line.row && lastRows(look, ALL).lastOrNull {
                l.text in it
            } == line.row ||
                // A photo has no words. The lowest thing said "Sending", and now it says "Sent".
                !l.isTyped && l.sign == PostSign.ON_ITS_WAY && line.isLast
        } else {
            line.names.any { n -> l.names.any { isHim(n, it) } }
        }

    private fun lastRows(look: Look, most: Int = LAST): List<String> {
        val s = look.screen
        // On a wide page the list of all chats stands beside the one that is open.
        val aside = if (Persons.isChat(look)) Persons.beside(look) else null
        val list =
            s.nodes.indices.filter { s.nodes[it].role.holdsRows && look.visible(it) && s.nodes[it].box != aside }.maxByOrNull { s.nodes[it].box.area }
                ?: return emptyList()
        return s.children(list).filter(look::visible).sortedBy { s.nodes[it].box.top }.takeLast(most).map { textOf(look, it) }
    }

    private fun wordsOf(look: Look, row: Int): List<String> = look.screen.let { s ->
        (sequenceOf(row) + s.below(row)).flatMap { sequenceOf(s.nodes[it].text, s.nodes[it].description) }.filterNotNull().toList()
    }

    private fun textOf(look: Look, row: Int): String = wordsOf(look, row).joinToString(" ") { Clean.text(it) }

    private fun rowNames(look: Look): List<String> = look.screen.nodes.indices.filter { look.screen.nodes[it].role.holdsRows && look.visible(it) }
        .flatMap { l -> look.rows(l) }.flatMap { r -> listOfNotNull(r.name) + if (r.spoken == null) emptyList() else CalledToday.namesOf(r) }

    /** A page in the browser has no list that says it is one. */
    private fun looseNames(look: Look): List<String> {
        val all = look.screen.nodes
        // His own page has his name as well, and it doesn't tell what became of anything.
        val heading = Persons.heading(look)
        return all.indices.filter { look.visible(it) && !all[it].editable && look.rowOf(it) == null }
            .mapNotNull { all[it].text ?: all[it].description }.filter { heading == null || !isHim(it, heading) }
    }

    /** Is it about one of these? */
    private fun judge(look: Look, line: Line, mine: List<Letter>, isChat: Boolean, now: Long): Boolean {
        // "Not sent" at the bottom of the page behind it is about the last thing that went out, and that may be for several.
        if (!isChat && line.row == null && line.sign == PostSign.LOST) {
            // Beside the button of each one stands whether it went. Whoever is out of view may be the one.
            val buttons = mine.filter { it.button != null }
            val whose = if (buttons.isEmpty()) {
                mine.lastOrNull()?.let { last -> mine.filter { it.step == last.step && it.text == last.text } }.orEmpty()
            } else if (buttons.any { it.sign == PostSign.LOST }) {
                emptyList()
            } else {
                buttons.filter { it.button?.isAsBefore(look) == null && now - it.at < MOST_MILLIS }
            }
            // "Sent to 2. Not sent to Anna" is about Anna alone.
            (line.said?.let { lostIn(whose, listOf(it), isOtherwiseWithout = true) } ?: whose).forEach { it.sign = PostSign.LOST }
            // Said once, it is about these, also while more goes out.
            return false
        }
        val whose = if (isChat) {
            // Further up stand the older ones. They come into view when the keyboard goes.
            mine.lastOrNull()?.takeIf { l -> line.isLast || line.row == null || l.text != null && l.text in line.row }
        } else {
            mine.lastOrNull { l -> line.names.any { n -> l.names.any { isHim(n, it) } } }
        } ?: return false
        if (whose.sign != PostSign.LOST) {
            whose.sign = line.sign
            whose.isBeside = line.row != null
            whose.byTitle = false
        }
        return true
    }

    /** "Anna 🔥46" in the list is Anna. */
    private fun isHim(row: String, name: String): Boolean = Compare.names(row, name) || bare(row).let { it.isNotEmpty() && it == bare(name) }

    private fun bare(name: String) = Clean.words(Clean.text(name)).filter { w -> w.any(Char::isLetter) }.joinToString(" ")

    private fun read(look: Look): List<Line> {
        val s = look.screen
        val out = ArrayList<Line>()
        for (i in s.nodes.indices) {
            val n = s.nodes[i]
            if (n.editable || n.role == Role.TAB || !look.visible(i)) continue
            // "9:05 Not sent" is one text in some apps.
            val said = listOfNotNull(n.text, n.description).flatMap { t -> listOf(t) + t.split(parts) + hour.split(t).drop(1) }.distinct()
                .map { t -> t.substringBefore(' ').takeIf(PostSigns::isMark) ?: t }
            val place = look.rowOf(i)
            val sign = said.firstNotNullOfOrNull(PostSigns::read) ?: PostSign.LOST.takeIf { saysNo(look, i, place?.second) } ?: continue
            if (place == null) {
                // A row or a message that is read aloud in one piece, on a page that has no list.
                val alone = alone(look, i)
                if (alone == null) {
                    out += Line(sign, "$sign", null, emptyList(), isLast = true, isInTalk = NewLines.isInTalk(look, i), said = n.text)
                } else {
                    val isLast = s.nodes.indices.none { k ->
                        s.nodes[k].box.top >= n.box.bottom && look.visible(k) && look.rowOf(k) == null &&
                            alone(look, k) != null
                    }
                    out += Line(sign, alone.joinToString(" ") { Clean.text(it) }, alone.joinToString(" ") { Clean.text(it) }, alone, isLast)
                }
                continue
            }
            val (list, row) = place
            val words = wordsOf(look, row)
            val rows = s.children(list).filter(look::visible).sortedBy { s.nodes[it].box.top }
            val text = textOf(look, row)
            out += Line(sign, text, text, words.flatMap { w -> listOf(w) + w.split(parts).take(1) }, isLast = rows.indexOf(row) >= rows.size - LAST)
        }
        return out
    }

    /**
     * A part of the words is enough where nobody but the app can write: in a line that comes up at the bottom, and on a sign without any text.
     * In a list of chats it could be what a shop answered.
     */
    private fun saysNo(look: Look, i: Int, row: Int?): Boolean {
        val n = look.screen.nodes[i]
        if (n.text == null) return n.role == Role.IMAGE && n.description?.let(Aftermath::saysNo) == true
        return row == null && SentText.isPassing(look, i) && Aftermath.saysNo(n.text.orEmpty())
    }

    private val hour = Regex("(?<!\\d)\\d{1,2}[.:]\\d{2}(?!\\d)\\s+")

    /** "Anna, 9:05, Not sent": a name or a message, the hour, and what became of it. */
    private fun alone(look: Look, i: Int): List<String>? = look.screen.nodes[i].let { it.description ?: it.text }?.split(parts)?.map(String::trim)
        ?.filter { it.isNotEmpty() }?.takeIf { all -> all.size > 2 && all.any { p -> p.any(Char::isDigit) && p.none(Char::isLetter) } }

    /** The app still says that it is on its way, and it may be about to say more. */
    fun isOnItsWay(now: Long): Boolean = letters.lastOrNull()?.let { last ->
        now - last.at < MOST_MILLIS && letters.any { it.step == last.step && it.sign == PostSign.ON_ITS_WAY }
    } == true

    /** Some apps say "Sent" first and "Not sent" a moment later, and some forget what is still on its way when its page is left. */
    fun mustStay(look: Look, now: Long): Boolean {
        val l = letters.lastOrNull() ?: return false
        if (l.app != look.screen.packageName || l.sign == PostSign.LOST) return false
        if (l.goneSince >= 0 && now - l.goneSince < GONE_MILLIS * 2) return true
        if (l.sign == PostSign.WAITING || isOffline) return false
        if (now - l.at >= if (l.sign == PostSign.ON_ITS_WAY) MOST_MILLIS else STAYS_MILLIS) return false
        // Where nothing but the words stands in a chat, the app won't say it in the next second either.
        return Persons.isChat(look) && l.names.any { Persons.isOpen(look, it) } && (l.text == null || l.stand != null || SentText.isMoreThanWords(look, l.text))
    }

    /** Nothing comes after the last one, so nobody would see what becomes of it. It gets a few seconds. */
    fun isOpen(look: Look, now: Long): Boolean {
        val l = letters.lastOrNull() ?: return false
        if (l.app != look.screen.packageName || l.sign == PostSign.LOST) return false
        return now - l.at < LAST_MILLIS || isOnItsWay(now) || l.goneSince >= 0 && now - l.goneSince < GONE_MILLIS * 2
    }

    /** The step whose message has just gone out, while a line about it may still come up. */
    fun justOut(now: Long): Int? = letters.lastOrNull()?.takeIf { now - it.at < TOAST_MILLIS }?.step

    /** Something was said about it, and nobody knows what. */
    fun isDoubted(i: Int) = letters.filter { it.step == i && it.button?.hasChanged != true }.forEach { it.isDoubted = true }

    /** Who didn't get it, and for whom it still waits. */
    fun notes(): List<RunNote> = letters.filter { it.sign != null || it.isDoubted && !it.wasSeenOut }.groupBy { it.who }.map { (who, all) ->
        when {
            all.any { it.sign == PostSign.LOST } -> RunNote.NotSent(who)
            else -> RunNote.Waiting(who, isUnsure = all.all { it.sign == null })
        }
    }

    companion object {
        private val parts = Regex("[,;]\\s+|\\n|\\.\\s+(?=\\p{Lu})|\\s+[·•|]\\s+")
        private const val ENOUGH = 60

        /** The message, and what the app writes below it. */
        private const val LAST = 2
        private const val ALL = 50
        private const val A_LIST = 3
        private const val TOAST_MILLIS = 3_000L

        /** So long the last message of a task is watched. */
        const val LAST_MILLIS = 3_000L

        /** So long nobody leaves a chat in which something has just gone out. */
        const val STAYS_MILLIS = 1_600L

        /** So long a message may be out of the chat while the page is drawn anew. */
        private const val GONE_MILLIS = 600L

        /** So long an app may say "Sending…". */
        const val MOST_MILLIS = 7_000L
    }
}
