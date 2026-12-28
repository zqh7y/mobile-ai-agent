package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Network
import com.zqh7y.showonce.brain.Persons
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
        return when {
            isOnly(clean, waiting) -> PostSign.WAITING
            isOnly(clean, lost) -> PostSign.LOST
            isOnly(clean, onItsWay) -> PostSign.ON_ITS_WAY
            clean in ticks || isOnly(clean, out) -> PostSign.OUT
            else -> null
        }
    }

    private fun isOnly(clean: String, list: WordList): Boolean =
        list.matches(clean) && Clean.words(list.cut(clean)).none { w -> w.any(Char::isLetterOrDigit) && w !in around }

    private const val LONGEST = 90
    private val marks = setOf("!", "!!", "⚠", "❗", "❕", "⛔")

    private val ticks = setOf("✓", "✓✓", "✔", "✔✔")

    private val out = WordList(
        "sent", "delivered", "seen", "read", "opened", "received", "отправлено", "доставлено", "прочитано", "просмотрено", "открыто", "נשלח", "נשלחה",
        "נמסר", "נמסרה",
        "נקרא", "נקראה", "נצפה", "נפתח", "надіслано", "доставлено", "прочитано", "enviado", "entregado", "leído", "visto", "envoyé", "distribué", "lu",
        "vu", "gesendet",
        "zugestellt", "gelesen", "gesehen", "gönderildi", "iletildi", "görüldü", "okundu", "inviato", "consegnato", "letto", "wysłano", "dostarczono",
        "wyświetlono",
    )

    private val waiting = WordList(
        "waiting for network", "waiting for connection", "waiting for internet", "waiting to send", "waiting to be sent", "will be sent when",
        "will send when",
        "not sent yet", "queued", "pending", "scheduled to send",
        "ожидание сети", "ожидание соединения", "ожидание подключения", "ожидает отправки", "ждет отправки", "ждем сеть", "в очереди", "будет отправлено",
        "ממתין לרשת", "ממתינה לרשת", "ממתין לחיבור", "ממתין לשליחה", "ממתינה לשליחה", "בהמתנה", "בתור",
        "очікування мережі", "очікує надсилання", "esperando la red", "esperando conexión", "en attente", "wartet auf", "warten auf netzwerk",
        "ağ bekleniyor",
        "in attesa", "oczekiwanie na sieć", "en cola", "pendiente", "wartet", "in warteschlange", "sırada", "bekliyor", "in coda", "w kolejce", "oczekuje",
    )

    private val lost = WordList(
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
    )

    private val onItsWay = WordList(
        "sending", "uploading", "отправка", "отправляется", "отправляем", "загрузка", "שולח", "שולחת", "נשלח כעת", "בשליחה", "надсилання", "enviando",
        "envoi",
        "wird gesendet", "gönderiliyor", "invio", "wysyłanie",
    )

    /** These may stand around a sign. */
    private val around = setOf(
        "message", "messages", "photo", "video", "sticker", "file", "tap", "touch", "click", "press", "hold", "here", "to", "again", "the", "this", "your",
        "a",
        "it", "for", "details", "more", "please", "and", "send", "sending", "sent", "you", "are", "you're", "re", "back", "online", "now", "is", "network",
        "connection", "check", "delivery", "be", "when", "connected", "t",
        "сообщение", "сообщения", "сообщений", "фото", "видео", "стикер", "файл", "нажмите", "коснитесь", "чтобы", "еще", "раз", "снова",
        "отправить", "отправки",
        "отправка", "попытку", "доставка", "сеть", "сети", "когда", "появится", "для", "при", "проверьте",
        "הודעה", "ההודעה", "הודעות", "תמונה", "התמונה", "מדבקה", "לחץ", "לחצו", "לחצי", "הקש", "הקישו", "כדי", "לנסות", "לשלוח", "שוב", "שליחה",
        "השליחה", "רשת",
        "повідомлення", "mensaje", "message", "versand", "nachricht", "mesaj", "messaggio", "wiadomość",
    )
}

/**
 * Whatever went out to somebody in this run, and what the pages say about it afterwards. Many apps say "Not sent" only seconds later,
 * and then in the list of chats. Only what is new counts: an old message that never went out was there before, and so was a friend
 * who wrote "not sent".
 */
internal class Post {
    /** @property who as he is called in the task. */
    private class Letter(val step: Int, val who: String, val names: Set<String>, val text: String?, var at: Long, val app: String?, val from: String?) {
        var sign: PostSign? = null

        /** The app itself said so beside the message. */
        var isBeside = false

        /** Only the title of the page said that there is no network. */
        var byTitle = false

        /** The app said that it went out, or another page was seen after it, and there was a network. */
        var wasOnline = false

        /** He let the app try it once more. So what the page said until then is over as soon as it is gone. */
        var isTriedAgain = false
    }

    private class Line(val sign: PostSign, val key: String, val row: String?, val names: List<String>, val isLast: Boolean)

    private val letters = ArrayList<Letter>()

    /** So many lines like these were seen until now, on every page. */
    private val before = HashMap<String, Int>()

    fun clear() {
        letters.clear()
        before.clear()
    }

    /** Step [i] went out to all of [people]: the name in the task, and the name in the title. */
    fun wentOut(i: Int, people: List<Set<String>>, text: String?, look: Look?, now: Long) {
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
                    )
            }
        }
    }

    /** He looked after it himself. */
    fun isSettled(i: Int) {
        letters.removeAll { it.step == i }
    }

    /** He pressed "Try again" himself. Whether it goes out this time, only the page can tell. */
    fun isTriedAgain(i: Int, now: Long) = letters.filter { it.step == i }.forEach {
        it.sign = null
        it.at = now
        it.isTriedAgain = true
    }

    fun hasSent(name: String, text: String): Boolean = Clean.text(text).take(ENOUGH).let { t -> letters.any { name in it.names && it.text == t } }

    /** @param here whose chat it may be, besides those who got something. */
    fun look(look: Look, here: String?, now: Long) {
        if (letters.isEmpty() && here == null) return
        val open = (letters.flatMapTo(LinkedHashSet()) { it.names } + listOfNotNull(here)).firstOrNull { Persons.isChat(look) && Persons.isOpen(look, it) }
        val mine = letters.filter { l -> l.app == look.screen.packageName && (open == null || open in l.names) }
        // Only what the app says now counts, but "not sent" stays said.
        val seen = if (open != null) mine else mine.filter { l -> rowNames(look).any { n -> l.names.any { isHim(n, it) } } }
        val lines = read(look)
        val isOffline = Network.isShown(look)
        seen.forEach { l -> if (isOver(l, look, lines, isOffline, isChat = open != null, now)) l.sign = null }
        val heading = Persons.heading(look)
        if (open == null && !isOffline && heading != null) seen.forEach { l -> if (l.from != heading) l.wasOnline = true }
        mine.forEach { l -> if (lines.any { isOut(look, it, l, open != null) }) l.wasOnline = true }
        for ((key, all) in lines.filter { it.sign != PostSign.OUT }.groupBy { "$open|${it.key}" }) {
            val known = before[key] ?: 0
            val others = all.drop(known).count { !judge(it, mine, isChat = open != null) }
            before[key] = known + others
        }
        // "Waiting for network…" above the page is about everything that nobody has seen going out.
        if (isOffline) {
            letters.filter { l -> l.app == look.screen.packageName && l.sign == null && !l.wasOnline }.forEach { l ->
                l.sign = PostSign.WAITING
                l.byTitle = true
            }
        }
    }

    /**
     * What the app said about a letter counts until it says something else. A row in the list of chats without a word about it says nothing: many
     * apps show only there who wrote what.
     */
    private fun isOver(l: Letter, look: Look, lines: List<Line>, isOffline: Boolean, isChat: Boolean, now: Long): Boolean {
        if (l.sign == PostSign.LOST) return l.isTriedAgain
        if (lines.any { isOut(look, it, l, isChat) }) return true
        if (l.sign == PostSign.ON_ITS_WAY && now - l.at >= MOST_MILLIS) l.sign = PostSign.WAITING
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
            } == line.row
        } else {
            line.names.any { n -> l.names.any { isHim(n, it) } }
        }

    private fun lastRows(look: Look, most: Int = LAST): List<String> {
        val s = look.screen
        val list = s.nodes.indices.filter { s.nodes[it].role.holdsRows && look.visible(it) }.maxByOrNull { s.nodes[it].box.area } ?: return emptyList()
        return s.children(list).filter(look::visible).sortedBy { s.nodes[it].box.top }.takeLast(most).map { textOf(look, it) }
    }

    private fun wordsOf(look: Look, row: Int): List<String> = look.screen.let { s ->
        (sequenceOf(row) + s.below(row)).flatMap { sequenceOf(s.nodes[it].text, s.nodes[it].description) }.filterNotNull().toList()
    }

    private fun textOf(look: Look, row: Int): String = wordsOf(look, row).joinToString(" ") { Clean.text(it) }

    private fun rowNames(look: Look): List<String> = look.screen.nodes.indices.filter { look.screen.nodes[it].role.holdsRows && look.visible(it) }
        .flatMap { l -> look.rows(l) }.mapNotNull { it.name }

    /** Is it about one of these? */
    private fun judge(line: Line, mine: List<Letter>, isChat: Boolean): Boolean {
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
            val said = listOfNotNull(n.text, n.description).flatMap { t -> listOf(t) + t.split(parts) }.distinct()
            val sign = said.firstNotNullOfOrNull(PostSigns::read) ?: continue
            val place = look.rowOf(i)
            if (place == null) {
                out += Line(sign, "$sign", null, emptyList(), isLast = true)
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

    /** The app still says that it is on its way, and it may be about to say more. */
    fun isOnItsWay(now: Long): Boolean = letters.lastOrNull()?.let { last ->
        now - last.at < MOST_MILLIS && letters.any { it.step == last.step && it.sign == PostSign.ON_ITS_WAY }
    } == true

    /** Nothing comes after the last one, so nobody would see what becomes of it. It gets a few seconds. */
    fun isOpen(look: Look, now: Long): Boolean {
        val l = letters.lastOrNull() ?: return false
        if (l.app != look.screen.packageName || l.sign == PostSign.LOST) return false
        return now - l.at < LAST_MILLIS || isOnItsWay(now)
    }

    /** Who didn't get it, and for whom it still waits. */
    fun notes(): List<RunNote> = letters.filter { it.sign != null }.groupBy { it.who }.map { (who, all) ->
        if (all.any { it.sign == PostSign.LOST }) RunNote.NotSent(who) else RunNote.Waiting(who)
    }

    companion object {
        private val parts = Regex("[,;]\\s+|\\n|\\.\\s+(?=\\p{Lu})|\\s+[·•|]\\s+")
        private const val ENOUGH = 60

        /** The message, and what the app writes below it. */
        private const val LAST = 2
        private const val ALL = 50

        /** So long the last message of a task is watched. */
        const val LAST_MILLIS = 3_000L

        /** So long an app may say "Sending…". */
        const val MOST_MILLIS = 7_000L
    }
}
