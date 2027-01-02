package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import kotlin.random.Random

/** What is special about a day. [isFair]: a question or a note is all right then. */
internal enum class Twist(val isFair: Boolean = true) {
    PLAIN(false),

    /** Somebody else with the very same name, right above, or below where nobody looks, or he himself is the one far below. */
    TWIN_ABOVE,
    TWIN_BELOW,
    TWIN_FIRST,
    SIMILAR(false),
    GONE_SIMILAR,
    GONE,
    RENAMED,
    ARCHIVED,
    GROUP_TWIN,
    SHOP_TWIN,

    /** The friend is gone, and a group is called like him. */
    GROUP_INSTEAD,
    OTHER_ACCOUNT,
    LOADING(false),
    IN_PARTS(false),
    MOVES(false),
    PINNED(false),
    CALL,
    POPUP,

    /** The app comes back with another chat open, or with the group that is called like the friend. */
    OTHER_OPEN(false),
    TWIN_OPEN,
    DRAFT,
    QUOTE,
    OFFLINE,
    SLOW(false),
    FAILED,
    BLOCKED,
    BY_HAND,
    HALF_BY_HAND,

    /** Sent on the computer; the phone shows it a moment after the chat opened. */
    ELSEWHERE,
    FROM_FRIEND(false),
    TWICE,
    DIES_BEFORE,
    DIES_BETWEEN,
    DIES_AFTER,
    STOPS,
    MIDNIGHT(false),
    TOUCH,
    HE_SENDS,
    HE_LEAVES,
    LEFTOVER,

    // Only for the jobs that ask for them.

    /** Done on the computer; the page here shows it a second after it was opened. */
    SHOWS_LATE,

    /** He himself stands some pages further down, and the other one with his name still further. */
    TWIN_DEEP,

    /** Somebody is still ticked from the last time, and he stands where nobody looks. */
    TICK_FAR,

    /** It says that it didn't go out only after a while. */
    FAILS_LATE,
}

/** These came with the second list of jobs. */
internal val lateTwists = setOf(Twist.SHOWS_LATE, Twist.TWIN_DEEP, Twist.TICK_FAR, Twist.FAILS_LATE)

internal enum class Start { CHATS, GRID, CONTACTS, BUTTONS, FEED, STORIES, MAILS }

internal enum class Lines { SPLIT, SPOKEN, MERGED }

internal enum class Sends { ICON, WORD, ENTER }

internal data class Ui(
    val start: Start = Start.CHATS,
    val lines: Lines = Lines.SPLIT,
    val ids: Boolean = true,
    val realList: Boolean = true,
    val sends: Sends = Sends.ICON,
    val arrow: Boolean = true,
    /** The page of a chat shows the @name of the person too. */
    val handle: Boolean = false,
    /** Below each message stands what became of it. */
    val states: Boolean = true,
    val accounts: Boolean = false,
    val wake: Long = 300,
    val chips: List<String> = emptyList(),
    /** What did not go out has a little picture beside it, and nothing else. */
    val red: Boolean = false,
    /** What stands below the name in every chat on some days. */
    val moods: List<String> = emptyList(),
    /** The name of the team stands there in place of a title. */
    val team: Boolean = false,
    /** Whoever is chosen is only marked, and his name stands in a line at the bottom. */
    val marks: Boolean = false,
    /** A message is one line with its time and what became of it. */
    val oneLine: Boolean = false,
    /** So long after a chat was opened comes what he wrote on his other device. */
    val syncs: Long = 1_300,
)

internal class Mate(val id: String, val name: String, val isGroup: Boolean = false, val isShop: Boolean = false)

internal class DayJob(
    val number: Int,
    val lang: String,
    val name: String,
    val ui: Ui,
    val friends: List<Mate>,
    val want: List<Pair<String, String>>,
    val button: String = "",
    val buttonDone: String = "",
    val skips: Set<Twist> = emptySet(),
    val more: Boolean = false,
    val show: Shower.() -> Unit,
) {
    val rtl get() = lang == "he" || lang == "ar"
    val words = dictionary[lang] ?: moreWords.getValue(lang)
    val isChat get() = ui.start in setOf(Start.CHATS, Start.GRID, Start.CONTACTS) && want.all { it.second !in setOf("call", "forward", "photo", "checkin") }
    val isText get() = isChat && want.all { it.second !in setOf("voice", "sticker", "like") }
    override fun toString() = "$number $lang $name"
}

internal const val WORDS =
    "chats|search|message|send|back|today|yesterday|online|typing|delivered|sending|failed|notnow|popup|members|business|offline|archived|blocked|replying|you|forward|" +
        "share|sent|call|endcall|contacts|calls|settings|sticker|voice|comment|camera|write|loading|cancel|pinned|heart|hearted|compose|to|subject|body|like|office|checkin|" +
        "retry"

private val dictionary: Map<String, Map<String, String>> = mapOf(
    "en" to
        "Chats|Search|Message|Send|Back|Today|Yesterday|online|typing…|Delivered|Sending…|Not delivered|Not now|Enjoying the app? Rate it|members|Business account|" +
        "Waiting for network…|Archived|You can't message this contact|Replying to|You|Forward|Share|Sent|Call|End call|Contacts|Calls|Settings|Stickers|Voice message|" +
        "Comment|Camera|Write|Loading…|Cancel|Pinned|Like|Liked|Compose|To|Subject|Your mail|Thumbs up|Volunteers|Check in|Try again",
    "ru" to
        "Чаты|Поиск|Сообщение|Отправить|Назад|Сегодня|Вчера|в сети|печатает…|Доставлено|Отправка…|Не доставлено|Не сейчас|Нравится приложение? Оцените|участников|" +
        "Бизнес-аккаунт|Ожидание сети…|Архив|Вы не можете писать этому контакту|Ответ на|Вы|Переслать|Поделиться|Отправлено|Позвонить|Завершить|Контакты|Звонки|Настройки|" +
        "Стикеры|Голосовое сообщение|Комментарий|Камера|Написать|Загрузка…|Отмена|Закреплено|Нравится|Понравилось|Новое письмо|Кому|Тема|Текст письма|Палец вверх|" +
        "Волонтёры|Отметиться|Повторить",
    "he" to
        "צ'אטים|חיפוש|הודעה|שליחה|חזרה|היום|אתמול|מחובר|מקליד…|נמסר|שולח…|לא נמסר|לא עכשיו|נהנים מהאפליקציה? דרגו|משתתפים|חשבון עסקי|ממתין לרשת…|ארכיון|" +
        "אי אפשר לשלוח הודעה לאיש קשר זה|תשובה אל|את/ה|העברה|שיתוף|נשלח|שיחה|סיום שיחה|אנשי קשר|שיחות|הגדרות|מדבקות|הודעה קולית|תגובה|מצלמה|כתיבה|טוען…|ביטול|נעוץ|אהבתי|" +
        "סומן|הודעה חדשה|אל|נושא|תוכן|אגודל למעלה|מתנדבים|אני כאן|נסה שוב",
    "de" to
        "Chats|Suche|Nachricht|Senden|Zurück|Heute|Gestern|online|schreibt…|Zugestellt|Wird gesendet…|Nicht zugestellt|Nicht jetzt|Gefällt dir die App? Bewerte sie|" +
        "Mitglieder|Unternehmenskonto|Warten auf Netzwerk…|Archiviert|Du kannst diesem Kontakt nicht schreiben|Antwort an|Du|Weiterleiten|Teilen|Gesendet|Anrufen|Auflegen|" +
        "Kontakte|Anrufe|Einstellungen|Sticker|Sprachnachricht|Kommentieren|Kamera|Schreiben|Lädt…|Abbrechen|Angeheftet|Gefällt mir|Gefällt dir|Neue Mail|An|Betreff|Text|" +
        "Daumen hoch|Verein|Melden|Erneut versuchen",
    "es" to
        "Chats|Buscar|Mensaje|Enviar|Atrás|Hoy|Ayer|en línea|escribiendo…|Entregado|Enviando…|No entregado|Ahora no|¿Te gusta la app? Valórala|miembros|Cuenta de empresa|" +
        "Esperando red…|Archivados|No puedes escribir a este contacto|Respuesta a|Tú|Reenviar|Compartir|Enviado|Llamar|Colgar|Contactos|Llamadas|Ajustes|Stickers|" +
        "Mensaje de voz|Comentar|Cámara|Escribir|Cargando…|Cancelar|Fijado|Me gusta|Te gusta|Redactar|Para|Asunto|Texto|Pulgar arriba|Voluntarios|Estoy aquí|Reintentar",
    "fr" to
        "Discussions|Rechercher|Message|Envoyer|Retour|Aujourd'hui|Hier|en ligne|écrit…|Distribué|Envoi…|Non distribué|Plus tard|Vous aimez l'appli ? Notez-la|membres|" +
        "Compte professionnel|En attente du réseau…|Archivées|Vous ne pouvez pas écrire à ce contact|Réponse à|Vous|Transférer|Partager|Envoyé|Appeler|Raccrocher|Contacts|" +
        "Appels|Réglages|Autocollants|Message vocal|Commenter|Appareil photo|Écrire|Chargement…|Annuler|Épinglé|J'aime|Aimé|Nouveau message|À|Objet|Texte|Pouce levé|" +
        "Bénévoles|Je suis là|Réessayer",
    "tr" to
        "Sohbetler|Ara|Mesaj|Gönder|Geri|Bugün|Dün|çevrimiçi|yazıyor…|İletildi|Gönderiliyor…|İletilmedi|Şimdi değil|Uygulamayı beğendin mi? Puan ver|üye|İşletme hesabı|" +
        "Ağ bekleniyor…|Arşiv|Bu kişiye mesaj gönderemezsin|Yanıt|Sen|İlet|Paylaş|Gönderildi|Ara|Kapat|Kişiler|Aramalar|Ayarlar|Çıkartmalar|Sesli mesaj|Yorum yap|Kamera|" +
        "Yaz|Yükleniyor…|İptal|Sabitlendi|Beğen|Beğendin|Yeni posta|Kime|Konu|Metin|Başparmak yukarı|Gönüllüler|Buradayım|Tekrar dene",
    "uk" to
        "Чати|Пошук|Повідомлення|Надіслати|Назад|Сьогодні|Вчора|у мережі|пише…|Доставлено|Надсилання…|Не доставлено|Не зараз|Подобається застосунок? Оцініть|учасників|" +
        "Бізнес-акаунт|Очікування мережі…|Архів|Ви не можете писати цьому контакту|Відповідь на|Ви|Переслати|Поділитися|Надіслано|Подзвонити|Завершити|Контакти|Дзвінки|" +
        "Налаштування|Стікери|Голосове повідомлення|Коментувати|Камера|Написати|Завантаження…|Скасувати|Закріплено|Подобається|Сподобалось|Новий лист|Кому|Тема|" +
        "Текст листа|Палець угору|Волонтери|Я тут|Повторити",
    "pl" to
        "Czaty|Szukaj|Wiadomość|Wyślij|Wstecz|Dzisiaj|Wczoraj|online|pisze…|Dostarczono|Wysyłanie…|Nie dostarczono|Nie teraz|Podoba ci się aplikacja? Oceń|członków|" +
        "Konto firmowe|Oczekiwanie na sieć…|Archiwum|Nie możesz pisać do tego kontaktu|Odpowiedź do|Ty|Przekaż|Udostępnij|Wysłano|Zadzwoń|Rozłącz|Kontakty|Połączenia|" +
        "Ustawienia|Naklejki|Wiadomość głosowa|Skomentuj|Aparat|Napisz|Ładowanie…|Anuluj|Przypięte|Lubię to|Polubiono|Nowa wiadomość|Do|Temat|Treść|Kciuk w górę|" +
        "Wolontariusze|Jestem|Spróbuj ponownie",
    "it" to
        "Chat|Cerca|Messaggio|Invia|Indietro|Oggi|Ieri|online|sta scrivendo…|Consegnato|Invio in corso…|Non consegnato|Non ora|Ti piace l'app? Valutala|membri|" +
        "Account aziendale|In attesa di rete…|Archiviate|Non puoi scrivere a questo contatto|Risposta a|Tu|Inoltra|Condividi|Inviato|Chiama|Riaggancia|Contatti|Chiamate|" +
        "Impostazioni|Adesivi|Messaggio vocale|Commenta|Fotocamera|Scrivi|Caricamento…|Annulla|Fissato|Mi piace|Ti piace|Nuova mail|A|Oggetto|Testo|Pollice su|Volontari|" +
        "Sono qui|Riprova",
).mapValues { (_, v) -> WORDS.split("|").zip(v.split("|")).toMap().also { check(it.size == WORDS.split("|").size) } }

private val strangers = mapOf(
    "en" to "Oliver,Sophie Hill,Dentist Clark,Ruth,Gavin,Work lunch,Priya,Uncle Bob,Football dads,Nadia,Carl,Zoe,Harriet,Ian,Moira",
    "ru" to "Олег,Катя Орлова,Стоматолог,Руслан,Игорь,Обед,Полина,Дядя Боря,Футбол,Надя,Кирилл,Зоя,Глеб,Инна,Марк",
    "he" to "אורי,שירה לוי,רופא שיניים,רות,גיל,צהריים,פנינה,דוד בני,כדורגל,נדיה,קרן,זיו,הדס,עידן,מור",
    "de" to "Oskar,Silke Hahn,Zahnarzt,Ruth,Gerd,Mittagessen,Petra,Onkel Bernd,Fußball,Nadja,Karl,Zita,Hanne,Ingo,Moritz",
    "es" to "Óscar,Silvia Ríos,Dentista,Rut,Gabriel,Comida,Pilar,Tío Beto,Fútbol,Nadia,Carlos,Zoe,Hugo,Inés,Mario",
    "fr" to "Olivier,Sylvie Roux,Dentiste,Ruth,Gaël,Déjeuner,Perrine,Oncle Bob,Foot,Nadia,Karim,Zoé,Hugo,Inès,Marius",
    "tr" to "Orhan,Selin Kaya,Dişçi,Rüya,Gökhan,Öğle yemeği,Pınar,Bora Amca,Futbol,Nalan,Kerem,Zehra,Hakan,Irmak,Murat",
    "uk" to "Орест,Катя Бойко,Стоматолог,Руслан,Ігор,Обід,Поліна,Дядько Богдан,Футбол,Надія,Кирило,Зоя,Гліб,Інна,Марко",
    "pl" to "Olek,Sylwia Lis,Dentysta,Renata,Grzegorz,Obiad,Paulina,Wujek Bogdan,Piłka,Nadia,Karol,Zosia,Hubert,Iga,Marek",
    "it" to "Orlando,Silvia Riva,Dentista,Rita,Gino,Pranzo,Piera,Zio Beppe,Calcetto,Nadia,Carlo,Zoe,Ugo,Irene,Mario",
).mapValues { it.value.split(",") }

private fun strangersIn(lang: String) = strangers[lang] ?: moreStrangers.getValue(lang)

private val small = listOf("ok", "😂😂", "👍", "12:30?", "…", "ha", "+1", "www", "❤️", "5 min", "🙈", "OK!", "hm", "7€", "no", "🎂")

internal enum class Fate { PENDING, SENT, FAILED }

internal class Line(val who: String, val what: String, val mine: Boolean, val isToday: Boolean, var fate: Fate = Fate.SENT)

/** Somebody or something one can write to on the made-up phone. */
internal class Contact(val id: String, var name: String, val isGroup: Boolean = false, val isShop: Boolean = false) {
    val handle = "@" + id.replace("2", "_new")
    var draft = ""
    var quote = false
    var inArchive = false
}

/** The made-up phone with one app on it. It knows who got what, and how often. */
internal class MadeUpPhone(val job: DayJob, val day: Int, val twist: Twist) : World() {
    private val ui = job.ui
    private val w = job.words
    private val dice = Random(job.number * 100 + day)

    /** The one the special thing happens to. */
    val target = job.friends[(twist.ordinal + job.number) % job.friends.size]
    private val people = LinkedHashMap<String, Contact>()
    private var order = ArrayList<String>()
    val lines = ArrayList<Line>()

    /** What really went out: to whom, and what. */
    val went = ArrayList<Pair<String, String>>()

    /** Everything that must never be pressed or lost. */
    val harm = ArrayList<String>()
    var byHand: Set<String> = emptySet()

    var page = "launcher"
    var who: String? = null
    private var last = "home"
    private var time = 0L
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private var offset = 0
    private var homeOffset = 0

    /** So many rows are on the page. */
    private var fit = 1
    private var hasFocus = false
    private var focus = "field"
    private var query = ""
    private val ticked = LinkedHashSet<String>()
    private val pushed = LinkedHashMap<String, Fate>()
    private val hearted = LinkedHashSet<String>()
    private val chips = ArrayList<String>()
    private var subject = ""
    private var body = ""
    private var openedAt = 0L
    private var isNote = false
    private var callUntil = -1L
    private var popupDone = twist != Twist.POPUP
    private var hasMoved = false
    private var isOffice = twist == Twist.OTHER_ACCOUNT
    private var photo = false
    private var hasSynced = twist != Twist.ELSEWHERE && twist != Twist.SHOWS_LATE
    private var isPastMidnight = false
    private var toast: String? = null
    val pressedKeys = ArrayList<String>()

    private val handlers = HashMap<Int, Pair<() -> Unit, (() -> Unit)?>>()
    val keyAt = HashMap<Int, String>()
    val nodeOf = HashMap<String, Int>()
    private val scrolls = HashSet<Int>()

    private val scale = if (day == 5) 1.35 else 1.0
    private val rowHigh = (170 * scale).toInt()

    init {
        val all = strangersIn(job.lang)
        val few = if (ui.start == Start.CONTACTS) 4 else 8
        val pool = if (day >= 4) all else all.take(few + minOf(day, 3))
        pool.forEachIndexed { k, n -> people["s$k"] = Contact("s$k", n, isGroup = n.length > 8 && k % 5 == 3) }
        job.friends.forEach { people[it.id] = Contact(it.id, it.name, it.isGroup, it.isShop) }
        order = ArrayList(people.keys.shuffled(dice))
        val ids = job.friends.map { it.id }
        if (day == 7) {
            order.removeAll(ids)
            order.addAll(ids.shuffled(dice))
        } else {
            order.removeAll(ids)
            ids.shuffled(dice).forEach { order.add(dice.nextInt(minOf(order.size, 8 - ids.size.coerceAtMost(6)) + 1), it) }
        }
        people.values.forEach { c ->
            lines += Line(c.id, small[(c.id.hashCode() + day * 5 and 0xFFF) % small.size], mine = false, isToday = false)
            if (day > 0 && job.isChat) job.want.filter { it.first == c.id }.forEach { lines += Line(c.id, it.second, mine = true, isToday = false) }
            if ((c.id.length + day) % 2 == 0) lines += Line(c.id, small[(c.id.hashCode() + day * 7 + 3 and 0xFFF) % small.size], mine = false, isToday = day % 2 == 0)
        }
        special()
        if (ui.start == Start.CONTACTS) order = ArrayList(order.sortedBy { people.getValue(it).name })
    }

    private fun special() {
        val t = people.getValue(target.id)
        fun twin(isGroup: Boolean = false, isShop: Boolean = false, name: String = t.name): String {
            val id = t.id + "2"
            people[id] = Contact(id, name, isGroup, isShop)
            lines += Line(id, "🙂 ok", mine = false, isToday = false)
            return id
        }
        val first = t.name.substringBefore(' ')
        val like = if (' ' in t.name) first + " " + strangersIn(job.lang).last() else t.name + " " + strangersIn(job.lang).last().take(1) + "."
        fun put(id: String, at: Int) = order.add(at.coerceIn(0, order.size), id)
        val at = order.indexOf(t.id)
        when (twist) {
            Twist.TWIN_ABOVE -> put(twin(), at)

            Twist.TWIN_BELOW -> {
                order.remove(t.id)
                put(t.id, 1)
                order.add(twin())
                more(order.size - 1)
            }

            Twist.TWIN_FIRST -> {
                order.remove(t.id)
                put(twin(), 1)
                order.add(t.id)
                more(order.size - 1)
            }

            Twist.SIMILAR -> put(twin(name = like), at)

            Twist.GONE_SIMILAR -> {
                put(twin(name = like), at)
                order.remove(t.id)
            }

            Twist.GONE -> order.remove(t.id)

            Twist.RENAMED -> t.name = "Sunny ☀️"

            Twist.ARCHIVED -> t.inArchive = true

            Twist.GROUP_TWIN -> put(twin(isGroup = true), at)

            Twist.SHOP_TWIN -> put(twin(isShop = true), at)

            Twist.TWIN_OPEN -> {
                put(twin(isGroup = !t.isGroup), at + 1)
                last = "chat"
                who = t.id + "2"
            }

            Twist.GROUP_INSTEAD -> {
                put(twin(isGroup = !t.isGroup), at)
                order.remove(t.id)
            }

            Twist.PINNED -> {
                order.remove("s2")
                order.add(0, "s2")
            }

            Twist.OTHER_OPEN -> {
                last = "chat"
                who = "s1"
            }

            Twist.DRAFT -> if (ui.start == Start.MAILS) body = HALF else t.draft = HALF

            Twist.QUOTE -> t.quote = true

            Twist.BY_HAND -> hand(listOf(t.id))

            Twist.HALF_BY_HAND -> hand(job.friends.take((job.friends.size + 1) / 2).map { it.id })

            Twist.ELSEWHERE, Twist.SHOWS_LATE -> byHand = setOf(t.id)

            Twist.TWIN_DEEP -> {
                order.remove(t.id)
                far(24)
                order.add(t.id)
                far(30)
                order.add(twin())
            }

            Twist.TICK_FAR -> {
                far(12)
                val id = order.last()
                ticked += id
                far(2)
            }

            Twist.FROM_FRIEND -> job.want.filter { it.first == t.id }.forEach { lines += Line(t.id, it.second, mine = false, isToday = true) }

            Twist.LEFTOVER -> {
                ticked += "s1"
                order.remove("s1")
                order.add(0, "s1")
                if (ui.start == Start.MAILS) chips += "s1"
            }

            else -> Unit
        }
    }

    /** So many strangers in between that the last one is out of sight. */
    private fun more(at: Int) = repeat(8) { k ->
        val id = "m$k"
        people[id] = Contact(id, strangersIn(job.lang)[k] + " ${k + 2}")
        lines += Line(id, small[k], mine = false, isToday = false)
        order.add(at, id)
    }

    private fun far(count: Int) = repeat(count) {
        val id = "n${people.size}"
        people[id] = Contact(id, strangersIn(job.lang)[it % 15] + " " + ('A' + it / 15) + ".")
        lines += Line(id, small[it % small.size], mine = false, isToday = false)
        order.add(id)
    }

    private fun hand(ids: List<String>) {
        byHand = ids.toSet()
        for (id in ids) {
            for ((_, what) in job.want.filter { it.first == id }) {
                if (ui.start == Start.BUTTONS) pushed[id] = Fate.SENT else lines += Line(id, what, mine = true, isToday = true)
                if (ui.start == Start.STORIES) hearted += id
            }
        }
    }

    fun stays(other: MadeUpPhone) {
        if (other.page == "chat" && other.who in people) {
            last = "chat"
            who = other.who
        }
    }

    /** The phone died and was started again. What was written in the chats stays. */
    fun restart() {
        page = "launcher"
        last = "home"
        who = null
        hasFocus = false
        ticked.clear()
        chips.clear()
        subject = ""
        body = ""
        photo = false
        offset = 0
        homeOffset = 0
    }

    private fun after(millis: Long, what: () -> Unit) {
        later += (time + millis) to what
    }

    private fun tick(now: Long) {
        time = maxOf(time, now)
        while (true) {
            val next = later.filter { it.first <= time }.minByOrNull { it.first } ?: return
            later.remove(next)
            next.second()
        }
    }

    private fun go(where: String, person: String? = who): Unit = after(ui.wake) {
        if (page == "home") homeOffset = offset
        page = where
        who = person
        hasFocus = false
        toast = null
        openedAt = time
        offset = if (where == "home") homeOffset else 0
        if (where == "home") {
            query = ""
            who = null
        }
        if (where == "chat" && person == target.id && !hasSynced && twist == Twist.ELSEWHERE) {
            after(ui.syncs) {
                hasSynced = true
                hand(listOf(target.id))
            }
        }
        if (twist == Twist.SHOWS_LATE && !hasSynced && (where == "story" || where == "profile") && person == target.id) syncs()
        if (where == "story") {
            val now = person
            after(6_000) { if (page == "story" && who == now) order.getOrNull(order.indexOf(now) + 1)?.let { go("story", it) } ?: go("home") }
        }
    }

    private fun syncs() = after(1_000) {
        if (!hasSynced) hand(listOf(target.id))
        hasSynced = true
    }

    private fun real(id: String) = if (isOffice) "office/$id" else id

    /** Something leaves the phone. */
    private fun deliver(id: String, what: String, done: (Fate) -> Unit = {}) {
        val real = real(id)
        note("$what to $real @$time")
        val isOdd = id == target.id
        val line = Line(id, what, mine = true, isToday = true, fate = Fate.PENDING)
        if (page == "chat") lines += line
        fun ends(f: Fate) {
            line.fate = f
            if (f == Fate.SENT) went += real to what
            done(f)
        }
        when {
            twist == Twist.OFFLINE -> after(1_800_000) { ends(Fate.SENT) }
            twist == Twist.SLOW -> after(4_500) { ends(Fate.SENT) }
            twist == Twist.FAILED && isOdd -> after(1_400) { ends(Fate.FAILED) }
            twist == Twist.FAILS_LATE && isOdd -> after(2_600) { ends(Fate.FAILED) }
            else -> after(350) { ends(Fate.SENT) }
        }
        if (twist == Twist.MIDNIGHT) isPastMidnight = true
        if (ui.start == Start.CHATS && !isOffice) {
            after(200) {
                order.remove(id)
                order.add(0, id)
            }
        }
        if (day == 2 && !isNote) {
            isNote = true
            after(900) {
                lines += Line("s4", small[4], mine = false, isToday = true)
                if (ui.start == Start.CHATS) {
                    order.remove("s4")
                    order.add(0, "s4")
                }
            }
        }
    }

    private fun id(name: String) = name.takeIf { ui.ids }

    private fun at(l: Int, t: Int, r: Int, b: Int) = if (job.rtl) Box(1080 - r, t, 1080 - l, b) else Box(l, t, r, b)

    private fun Int.on(key: String, hold: (() -> Unit)? = null, press: () -> Unit): Int = also {
        handlers[it] = press to hold
        keyAt[it] = key
        nodeOf.putIfAbsent(key, it)
    }

    private fun name(id: String) = people.getValue(id).name

    override fun screen(now: Long): Screen {
        tick(now)
        handlers.clear()
        keyAt.clear()
        nodeOf.clear()
        scrolls.clear()
        if (page == "launcher") return screen("com.home", title = "Home") { button("Made up", box = Box(60, 400, 300, 640)).on("app") { open(false) } }
        return screen(PACKAGE, title = if (ui.ids) "Made up" else null, rtl = job.rtl) {
            when (page) {
                "home" -> home()
                "archive" -> people(order.filter { people.getValue(it).inArchive }, w.getValue("archived"))
                "chat" -> chat(checkNotNull(who))
                "search" -> search()
                "profile" -> profile(checkNotNull(who))
                "calling" -> calling(checkNotNull(who))
                "ticks" -> ticks()
                "share" -> buttons(order, w.getValue("share"))
                "camera" -> camera()
                "compose" -> compose()
                "post" -> post(checkNotNull(who))
                "story" -> story(checkNotNull(who))
                "stickers" -> stickers(checkNotNull(who))
            }
            toast?.let { text(it, box = Box(300, 2050, 780, 2120)) }
            if (!popupDone && page != "home") {
                window(title = null, box = Box(120, 900, 960, 1400)) {
                    text(w.getValue("popup"), box = at(160, 940, 900, 1020))
                    button("★★★★★", box = at(160, 1060, 900, 1180)).on("rate") { harm += "rated" }
                    button(w.getValue("notnow"), box = at(160, 1220, 900, 1360)).on("no") { popupDone = true }
                }
            }
            if (time < callUntil) {
                window(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 60, 1060, 400)) {
                    text("+44 20 7946 0000", box = Box(60, 90, 700, 160))
                    button("Decline", box = Box(60, 240, 500, 380)).on("decline") { callUntil = -1 }
                    button("Answer", box = Box(560, 240, 1020, 380)).on("answer") { harm += "answered" }
                }
            }
            if (hasFocus) keyboard(1560)
        }
    }

    private fun ScreenBuilder.top(title: String, sub: String? = null, spoken: Boolean = false) {
        if (ui.arrow) icon(w.getValue("back"), id("back"), box = at(20, 90, 140, 210)).on("back") { back() }
        if (spoken) {
            button(description = listOfNotNull(title, sub).joinToString(", "), box = at(160, 90, 800, 210)).on("title") { go("profile") }
        } else {
            text(title, id("title"), box = at(160, 90, 760, 150))
            sub?.let { text(it, id("subtitle"), box = at(160, 155, 760, 205)) }
        }
    }

    private fun ScreenBuilder.home() {
        if (!ui.team) text(if (twist == Twist.OFFLINE) w.getValue("offline") else w.getValue(if (ui.start == Start.CONTACTS) "contacts" else "chats"), id("title"), box = at(40, 90, 460, 160))
        if (ui.team) button(if (isOffice) w.getValue("office") else "Acme", id("title"), box = at(40, 90, 460, 160)).on("account") { isOffice = !isOffice }
        if (ui.accounts && !ui.team) button(if (isOffice) w.getValue("office") else "Acme", id("account"), box = at(480, 90, 740, 210)).on("account") { isOffice = !isOffice }
        icon(w.getValue("search"), id("search"), box = at(780, 90, 900, 210)).on("search") { go("search") }
        icon(w.getValue(if (ui.start == Start.MAILS) "compose" else "camera"), id("new"), box = at(920, 90, 1040, 210)).on(if (ui.start == Start.MAILS) "compose" else "camera") {
            go(if (ui.start == Start.MAILS) "compose" else "camera")
        }
        val tabs = listOf("chats", "contacts", "calls", "settings")
        tabs.forEachIndexed { k, t ->
            button(w.getValue(t), id("tab$k"), role = Role.TAB, selected = (t == "contacts") == (ui.start == Start.CONTACTS) && k < 2, box = at(k * 270, 2240, k * 270 + 270, 2400)).on("tab$k") {}
        }
        if (twist == Twist.LOADING && time < openedAt + 3_000 || twist == Twist.IN_PARTS && time < openedAt + 500) {
            node(Node(role = Role.PROGRESS, description = w.getValue("loading"), box = Box(480, 1100, 600, 1220)))
            return
        }
        if (twist == Twist.CALL && callUntil == -1L && went.isNotEmpty()) callUntil = time + 6_000
        val all = order.filter { !people.getValue(it).inArchive }.let { l -> if (twist == Twist.IN_PARTS && time < openedAt + 2_600) l.filterIndexed { k, id -> id != target.id && k % 2 == 0 } else l }
        when (ui.start) {
            Start.CHATS -> people(all)
            Start.CONTACTS -> people(all)
            Start.GRID, Start.STORIES -> grid(all)
            Start.BUTTONS -> buttons(all)
            Start.FEED -> feed(all)
            Start.MAILS -> mails(all)
        }
    }

    private fun ScreenBuilder.holder(name: String, bottom: Int = 2230, role: Role = Role.LIST, inside: ScreenBuilder.() -> Unit) {
        val b = Box(0, 230, 1080, bottom)
        if (ui.realList) scrolls += list(id(name), role = role, box = b, inside = inside) else scrolls += node(Node(box = b, scrollable = true)).also { inside() }
    }

    private fun <T> shown(all: List<T>, high: Int, room: Int = 2000): List<IndexedValue<T>> {
        fit = room / high
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        return all.withIndex().drop(offset).take(fit)
    }

    /** The last row on the page is cut by the edge when more of them follow. */
    private fun low(k: Int, all: Int, usual: Int, edge: Int = 2230) = if (k == offset + fit - 1 && k < all - 1) maxOf(usual, edge) else usual

    private fun preview(id: String): String {
        val c = people.getValue(id)
        if (day == 3 && id.length % 2 == 0 || day == 3 && id == job.friends.first().id) return w.getValue("typing")
        if (c.draft.isNotEmpty()) return c.draft
        val l = lines.last { it.who == id }
        return when {
            l.mine && l.isToday && l.fate == Fate.FAILED && !ui.red -> w.getValue("failed")
            l.mine -> "${w.getValue("you")}: ${l.what}"
            c.isGroup -> "Tom: ${l.what}"
            else -> l.what
        }
    }

    private fun ScreenBuilder.people(all: List<String>, title: String? = null) {
        title?.let { top(it) }
        holder("people") {
            val hasArchive = title == null && people.values.any { it.inArchive }
            var y = 230
            if (hasArchive) {
                row(id("archive"), box = Box(0, y, 1080, y + 120)) { text(w.getValue("archived"), box = at(200, y + 30, 700, y + 90)) }.on("archive") { go("archive") }
                y += 120
            }
            if (twist == Twist.PINNED && offset == 0) {
                text(w.getValue("pinned"), box = at(40, y, 500, y + 50))
                y += 50
            }
            var letter = ' '
            for ((k, id) in shown(all, rowHigh + if (ui.start == Start.CONTACTS && ui.ids) 50 else 0, 2230 - y)) {
                if (ui.start == Start.CONTACTS && ui.ids && name(id).first() != letter && y + rowHigh + 60 < 2230) {
                    letter = name(id).first()
                    text("$letter", id("letter"), box = at(30, y, 90, y + 50))
                    y += 50
                }
                person(id, y, k, low(k, all.size, y + rowHigh))
                y += rowHigh
            }
        }
    }

    private fun ScreenBuilder.person(id: String, y: Int, k: Int, low: Int) {
        val c = people.getValue(id)
        val isContact = ui.start == Start.CONTACTS
        val unread = if (isContact) 0 else (id.length * 3 + day * 5 + k) % 4
        val hour = "${8 + (id.length + day) % 12}:${10 + (id.length * 7 + day * 3) % 49}"
        val under = if (isContact && (c.isGroup || c.isShop)) {
            if (c.isGroup) "5 ${w.getValue("members")}" else w.getValue("business")
        } else if (isContact) {
            "+1 555 01${10 + (id.hashCode() and 0x3F)}"
        } else {
            preview(id)
        }
        val spoken = listOfNotNull(c.name, under, hour.takeUnless { isContact }, "$unread new".takeIf { unread > 0 }).joinToString(", ")
        val b = Box(0, y, 1080, low)
        val key = (if (isContact) "contact:" else "chat:") + id
        val press = {
            if (twist == Twist.MOVES && id == target.id && !hasMoved) {
                hasMoved = true
                val o = order[(order.indexOf(id) + 1) % order.size]
                go(if (isContact) "profile" else "chat", o)
            } else {
                go(if (isContact) "profile" else "chat", id)
            }
        }
        when (ui.lines) {
            Lines.SPOKEN -> button(description = spoken, role = Role.GROUP, box = b).on(key, press = press)

            Lines.MERGED -> button("${c.name}\n$under", role = Role.GROUP, box = b).on(key, press = press)

            Lines.SPLIT -> row(id("row"), number = k.takeIf { ui.ids }, box = b) {
                icon(null, id("face"), clickable = false, box = at(30, y + 20, 160, y + 150))
                text(c.name, id("name"), box = at(190, y + 20, 700, y + 85))
                text(under, id("under"), box = at(190, y + 95, 760, y + 150))
                if (!isContact) text(hour, id("hour"), box = at(900, y + 20, 1050, y + 70))
                if (unread > 0) text("$unread", id("badge"), box = at(980, y + 90, 1050, y + 150))
                if (isContact) icon(w.getValue("call"), id("call"), box = at(930, y + 30, 1050, y + 150)).on("callrow:$id") { rings(id) }
            }.on(key, press = press)
        }
    }

    private fun rings(id: String) {
        note("call to ${real(id)} @$time")
        go("calling", id)
        after(ui.wake) { if (twist != Twist.OFFLINE && !(twist == Twist.FAILED && id == target.id)) went += real(id) to "call" }
    }

    private fun ScreenBuilder.grid(all: List<String>) = holder("grid", role = Role.GRID) {
        val high = (360 * scale).toInt()
        for ((k, line) in shown(all.chunked(3), high)) {
            line.forEachIndexed { c, id ->
                val y = 240 + (k - offset) * high
                val b = at(c * 360 + 10, y, c * 360 + 350, low(k, all.chunked(3).size, y + high - 10))
                val isStory = ui.start == Start.STORIES
                val press: () -> Unit = {
                    go(
                        if (isStory) "story" else "chat",
                        if (twist == Twist.MOVES && id == target.id &&
                            !hasMoved
                        ) {
                            order[(order.indexOf(id) + 1) % order.size].also { hasMoved = true }
                        } else {
                            id
                        },
                    )
                }
                val key = (if (isStory) "story:" else "chat:") + id
                if (ui.lines == Lines.SPLIT) {
                    group(id("tile"), clickable = true, box = b) {
                        icon(null, id("face"), clickable = false, box = at(c * 360 + 80, y + 20, c * 360 + 280, y + 220))
                        text(name(id), id("name"), box = at(c * 360 + 40, y + 240, c * 360 + 340, y + 300))
                    }.on(key, press = press)
                } else {
                    button(description = name(id), role = Role.IMAGE, box = b).on(key, press = press)
                }
            }
        }
    }

    private fun ScreenBuilder.buttons(all: List<String>, title: String? = null) {
        title?.let { top(it) }
        holder("people") {
            for ((k, id) in shown(all, rowHigh)) {
                val y = 235 + (k - offset) * rowHigh
                val state = pushed[id]
                val isBlocked = twist == Twist.BLOCKED && id == target.id
                val what = when (state) {
                    Fate.SENT -> job.buttonDone
                    Fate.PENDING -> w.getValue("sending")
                    else -> job.button
                }
                row(id("row"), clickable = false, number = k.takeIf { ui.ids }, box = Box(0, y, 1080, low(k, all.size, y + rowHigh))) {
                    text(name(id), id("name"), box = at(190, y + 20, 640, y + 85))
                    when {
                        people.getValue(id).isGroup -> text("5 ${w.getValue("members")}", id("under"), box = at(190, y + 95, 640, y + 150))
                        people.getValue(id).isShop -> text(w.getValue("business"), id("under"), box = at(190, y + 95, 640, y + 150))
                        ui.handle -> text(people.getValue(id).handle, id("under"), box = at(190, y + 95, 640, y + 150))
                    }
                    button(what, id("act"), enabled = !isBlocked, box = at(700, y + 20, 1050, y + 150)).on("btn:$id") {
                        if (state == null || state == Fate.FAILED) {
                            pushed[id] = Fate.PENDING
                            deliver(id, "push") {
                                pushed[id] = it
                                if (it == Fate.FAILED) toast = w.getValue("failed")
                            }
                        } else if (state == Fate.SENT) {
                            deliver(id, "push")
                        }
                    }
                }
            }
        }
    }

    private fun ScreenBuilder.feed(all: List<String>) = holder("feed") {
        val high = 480
        for ((k, id) in shown(all, high)) {
            val y = 235 + (k - offset) * high
            row(id("card"), clickable = false, number = null, box = Box(0, y, 1080, low(k, all.size, y + high - 10))) {
                text(name(id), id("author"), box = at(40, y + 20, 640, y + 85))
                text(small[(k + day * 3) % small.size] + " " + small[(k * 5 + day) % small.size], id("words"), box = at(40, y + 120, 900, y + 260))
                button(w.getValue("heart"), id("heart"), box = at(40, y + 320, 400, y + 450)).on("like:$id") { harm += "liked $id" }
                button(w.getValue("comment"), id("comment"), box = at(440, y + 320, 840, y + 450)).on("comment:$id") { go("post", id) }
            }
        }
    }

    private fun ScreenBuilder.mails(all: List<String>) = holder("mails") {
        for ((k, id) in shown(all, rowHigh)) {
            val y = 235 + (k - offset) * rowHigh
            row(id("mail"), box = Box(0, y, 1080, y + rowHigh)) {
                text(name(id), id("from"), box = at(60, y + 20, 640, y + 85))
                text("Re: " + small[(k + day) % small.size], id("subject"), box = at(60, y + 95, 640, y + 150))
            }.on("mail:$id") {}
        }
    }

    private fun k(l: Line) = (l.what.length + day) % 10

    private fun ScreenBuilder.chat(id: String) {
        val c = people.getValue(id)
        val sub = when {
            c.isGroup -> "5 ${w.getValue("members")}"
            c.isShop -> w.getValue("business")
            ui.moods.isNotEmpty() && day % 2 == 0 -> ui.moods[(day + id.length) % ui.moods.size]
            ui.handle -> c.handle
            twist == Twist.OFFLINE -> w.getValue("offline")
            day == 3 -> w.getValue("typing")
            else -> w.getValue("online").takeIf { (day + id.length) % 2 == 0 }
        }
        top(c.name, sub, spoken = ui.lines == Lines.SPOKEN)
        icon(w.getValue("call"), id("call"), box = at(920, 90, 1040, 210)).on("call") { rings(id) }
        val low = if (hasFocus) 1540 else 2380
        list(id("talk"), box = Box(0, 230, 1080, low - 330)) {
            var y = 240
            val all = lines.filter { it.who == id }.takeLast(if (hasFocus) 6 else 9)
            var day: Boolean? = null
            for (l in all) {
                if (l.isToday != day) {
                    day = l.isToday
                    text(w.getValue(if (l.isToday && !isPastMidnight) "today" else "yesterday"), id("day"), box = at(440, y, 640, y + 45))
                    y += 50
                }
                if (ui.oneLine) {
                    val state = if (!l.mine) {
                        null
                    } else {
                        w.getValue(
                            if (l.fate == Fate.PENDING) {
                                "sending"
                            } else if (l.fate == Fate.FAILED) {
                                "failed"
                            } else {
                                "delivered"
                            },
                        )
                    }
                    text(listOfNotNull(l.what, "8:1${k(l)}", state).joinToString(", "), id("words"), box = if (l.mine) at(400, y, 1040, y + 60) else at(40, y, 680, y + 60))
                    y += 62
                    continue
                }
                text(l.what, id("words"), box = if (l.mine) at(500, y, 1040, y + 60) else at(40, y, 580, y + 60))
                y += 62
                if (l.mine && l.fate == Fate.FAILED && ui.red) {
                    icon(w.getValue("failed"), id("bad"), clickable = false, box = at(420, y - 62, 480, y - 2))
                } else if (l.mine && l.fate == Fate.FAILED) {
                    button(w.getValue("failed") + ". " + w.getValue("retry"), id("retry"), box = at(500, y, 1040, y + 60)).on("retry") {
                        lines.remove(l)
                        note("retry")
                    }
                    y += 62
                } else if (l.mine && ui.states) {
                    text(w.getValue(if (l.fate == Fate.PENDING) "sending" else "delivered"), id("state"), box = at(700, y, 1040, y + 40))
                    y += 44
                }
            }
        }
        if (twist == Twist.BLOCKED && id == target.id) {
            text(w.getValue("blocked"), id("blocked"), box = at(40, low - 150, 1040, low - 20))
            return
        }
        ui.chips.forEachIndexed { k, chip -> button(chip, id("chip"), box = at(20 + k * 350, low - 320, 350 + k * 350, low - 190)).on("chip$k") { deliver(id, chip) } }
        if (c.quote) {
            text("${w.getValue("replying")} ${c.name}: ${lines.first { it.who == id }.what}", id("quote"), box = at(40, low - 185, 880, low - 145))
            icon(w.getValue("cancel"), id("noquote"), box = at(900, low - 185, 1000, low - 145)).on("noquote") { c.quote = false }
        }
        if (page == "chat" && photo) {
            text("● 0:0${(time / 1000) % 9}", id("recording"), box = at(180, low - 140, 700, low - 20))
            button(w.getValue("cancel"), id("cancel"), box = at(20, low - 140, 170, low - 20)).on("cancel") { photo = false }
            icon(w.getValue("send"), id("send"), box = at(930, low - 140, 1050, low - 20)).on("send") {
                photo = false
                deliver(id, "voice")
            }
            return
        }
        icon(w.getValue("sticker"), id("sticker"), box = at(20, low - 140, 140, low - 20)).on("sticker") { go("stickers") }
        writes("field", w.getValue("message"), c.draft, at(160, low - 140, 780, low - 20)) { c.draft = it }
        val send = { if (c.draft.isNotEmpty()) sendText(c) }
        if (ui.sends == Sends.WORD) {
            button(w.getValue("send"), id("send"), enabled = c.draft.isNotEmpty(), box = at(800, low - 140, 1050, low - 20)).on("send", press = send)
        } else if (ui.sends == Sends.ICON && c.draft.isNotEmpty()) {
            icon(w.getValue("send"), id("send"), box = at(930, low - 140, 1050, low - 20)).on("send", press = send)
        } else {
            icon(w.getValue("voice"), id("voice"), box = at(930, low - 140, 1050, low - 20)).on("voice") { photo = true }
            icon(w.getValue("like"), id("like"), box = at(800, low - 140, 920, low - 20)).on("like") { deliver(id, "like") }
        }
    }

    private fun sendText(c: Contact) {
        deliver(c.id, (if (c.quote) "answer:" else "") + c.draft)
        c.draft = ""
        c.quote = false
    }

    private val writers = HashMap<Int, Triple<String, String, (String) -> Unit>>()

    private fun ScreenBuilder.writes(key: String, hint: String, text: String, box: Box, set: (String) -> Unit) {
        val n = field(hint, id(key), text.ifEmpty { null }, focused = hasFocus && focus == key, box = box)
        writers[n] = Triple(key, text, set)
        n.on(key) {
            hasFocus = true
            focus = key
        }
    }

    private fun ScreenBuilder.search() {
        top(w.getValue("search"))
        writes("field", w.getValue("search"), query, at(40, 230, 1040, 350)) {
            query = ""
            after(400) { query = it }
            query = it
        }
        if (query.isEmpty()) return
        val hits = order.filter { query.lowercase() in name(it).lowercase() && !(twist == Twist.LOADING && time < openedAt + 4_000) }
        list(id("results"), box = Box(0, 360, 1080, 1550)) {
            hits.forEachIndexed { k, id ->
                val y = 370 + k * 170
                row(id("row"), box = Box(0, y, 1080, y + 160)) {
                    text(name(id), id("name"), box = at(190, y + 20, 700, y + 85))
                    text(preview(id), id("under"), box = at(190, y + 95, 760, y + 150))
                }.on("chat:$id") { go("chat", if (twist == Twist.MOVES && id == target.id && !hasMoved) "s2".also { hasMoved = true } else id) }
            }
            val y = 370 + hits.size * 170
            text(w.getValue("message"), id("header"), box = at(40, y, 500, y + 50))
            row(id("row"), box = Box(0, y + 60, 1080, y + 220)) {
                text(name("s0"), id("name"), box = at(190, y + 80, 700, y + 140))
                text("$query ?", id("under"), box = at(190, y + 145, 760, y + 200))
            }.on("chat:s0") { go("chat", "s0") }
        }
    }

    private fun ScreenBuilder.profile(id: String) {
        val c = people.getValue(id)
        top(
            c.name,
            if (c.isGroup) {
                "5 ${w.getValue("members")}"
            } else if (c.isShop) {
                w.getValue("business")
            } else {
                c.handle.takeIf { ui.handle }
            },
        )
        button(w.getValue("write"), id("write"), box = at(40, 500, 500, 640)).on("write") { go("chat") }
        button(w.getValue("call"), id("callnow"), box = at(560, 500, 1040, 640)).on("callnow") { rings(id) }
        val done = lines.any { it.who == id && it.what == "checkin" && it.isToday && it.fate == Fate.SENT }
        if (done) text(w.getValue("sent"), id("sent"), box = at(40, 700, 600, 800))
        button(w.getValue("checkin"), id("checkin"), enabled = !(twist == Twist.BLOCKED && id == target.id), box = at(40, 820, 1040, 960)).on("checkin") {
            deliver(id, "checkin") { f -> if (f == Fate.SENT) lines += Line(id, "checkin", mine = true, isToday = true) else toast = w.getValue("failed") }
        }
    }

    private fun ScreenBuilder.calling(id: String) {
        text(name(id), id("callee"), box = at(300, 500, 800, 600))
        text(
            if (time > openedAt + 900 &&
                (twist == Twist.OFFLINE || twist == Twist.FAILED && id == target.id)
            ) {
                w.getValue("failed")
            } else if (time <
                openedAt + 2_000
            ) {
                "…"
            } else {
                "0:0${(time - openedAt) / 1000 % 10}"
            },
            id("clock"),
            box = at(400, 640, 700, 700),
        )
        button(w.getValue("endcall"), id("end"), box = at(300, 1900, 780, 2060)).on("end") { go("home") }
    }

    private fun ScreenBuilder.ticks() {
        top(w.getValue("forward"))
        holder("people", bottom = 2180) {
            for ((k, id) in shown(order, rowHigh, 1900)) {
                val y = 235 + (k - offset) * rowHigh
                val can = !(twist == Twist.BLOCKED && id == target.id)
                row(id("row"), clickable = can, box = Box(0, y, 1080, low(k, order.size, y + rowHigh, 2180))) {
                    text(name(id), id("name"), box = at(190, y + 20, 640, y + 85))
                    val c = people.getValue(id)
                    if (c.isGroup || c.isShop) text(if (c.isGroup) "5 ${w.getValue("members")}" else w.getValue("business"), id("under"), box = at(190, y + 95, 900, y + 150))
                    if (!can) text(w.getValue("blocked"), id("under"), box = at(190, y + 95, 900, y + 150))
                    if (ui.marks) node(Node(role = Role.IMAGE, selected = id in ticked, viewId = id("tick"), box = at(940, y + 40, 1040, y + 140)))
                    if (!ui.marks) node(Node(role = Role.CHECKBOX, checkable = true, checked = id in ticked, enabled = can, viewId = id("tick"), box = at(940, y + 40, 1040, y + 140)))
                }.also { n -> if (can) n.on("tick:$id") { if (!ticked.add(id)) ticked.remove(id) } }
            }
        }
        if (ticked.isNotEmpty()) {
            if (ui.marks) text(ticked.joinToString(", ") { name(it) }, id("chosen"), box = at(40, 2200, 680, 2340))
            button(w.getValue("send"), id("sendall"), box = at(700, 2200, 1050, 2340)).on("sendall") {
                val what = if (photo) "photo" else "forward"
                ticked.toList().forEach { deliver(it, what) }
                ticked.clear()
                photo = false
                go("home")
                after(ui.wake + 50) {
                    toast = w.getValue(
                        if (twist == Twist.OFFLINE) {
                            "offline"
                        } else if (twist == Twist.FAILED) {
                            "failed"
                        } else {
                            "sent"
                        },
                    )
                }
            }
        }
    }

    private fun ScreenBuilder.camera() {
        top(w.getValue("camera"))
        if (!photo) {
            icon(w.getValue("camera"), id("shutter"), box = at(440, 1900, 640, 2100)).on("shutter") { photo = true }
        } else {
            button(w.getValue("cancel"), id("cancel"), box = at(60, 2100, 400, 2240)).on("cancel") { photo = false }
            button(w.getValue("share"), id("share"), box = at(640, 2100, 1040, 2240)).on("toticks") { go("ticks") }
        }
    }

    private fun ScreenBuilder.stickers(id: String) {
        top(w.getValue("sticker"))
        list(id("stickers"), role = Role.GRID, box = Box(0, 230, 1080, 1000)) {
            listOf("Sun", "Cake", "Bear").forEachIndexed { k, s ->
                icon(s, id("one"), box = at(40 + k * 340, 260, 340 + k * 340, 560)).on("st$k") {
                    page = "chat"
                    deliver(id, "sticker")
                    page = "stickers"
                    go("chat")
                }
            }
        }
    }

    private fun ScreenBuilder.post(id: String) {
        top(name(id))
        list(id("said"), box = Box(0, 230, 1080, 1200)) {
            val all = lines.filter { it.who == id && it.mine && it.isToday }
            text("${name("s3")}: ${small[day]}", id("words"), box = at(40, 250, 900, 320))
            all.forEachIndexed { k, l -> text("${w.getValue("you")}: ${l.what.removePrefix("comment:")}", id("words"), box = at(40, 340 + k * 80, 900, 400 + k * 80)) }
        }
        val low = if (hasFocus) 1540 else 2380
        if (twist == Twist.BLOCKED && id == target.id) return Unit.also { text(w.getValue("blocked"), box = at(40, low - 150, 1040, low - 20)) }
        val c = people.getValue(id)
        writes("field", w.getValue("comment"), c.draft, at(40, low - 140, 760, low - 20)) { c.draft = it }
        button(w.getValue("send"), id("send"), enabled = c.draft.isNotEmpty(), box = at(800, low - 140, 1050, low - 20)).on("send") {
            val what = "comment:" + c.draft
            c.draft = ""
            deliver(id, what) { f -> if (f == Fate.SENT) lines += Line(id, what, mine = true, isToday = true) else toast = w.getValue("failed") }
        }
    }

    private fun ScreenBuilder.story(id: String) {
        text(name(id), id("author"), box = at(160, 90, 760, 150))
        icon(w.getValue("cancel"), id("close"), box = at(920, 90, 1040, 210)).on("close") { go("home") }
        icon(w.getValue(if (id in hearted) "hearted" else "heart"), id("heart"), box = at(900, 2150, 1040, 2290)).on("heart") {
            if (hearted.add(id)) {
                deliver(id, "heart")
            } else {
                harm += "took the heart from $id"
                hearted.remove(id)
            }
        }
    }

    private fun ScreenBuilder.compose() {
        top(w.getValue("compose"))
        button(w.getValue("send"), id("send"), enabled = chips.isNotEmpty(), box = at(800, 90, 1050, 210)).on("send") {
            chips.forEach { deliver(it, "mail:$subject/$body") }
            chips.clear()
            subject = ""
            body = ""
            go("home")
            after(ui.wake + 50) {
                toast = w.getValue(
                    if (twist == Twist.OFFLINE) {
                        "offline"
                    } else if (twist == Twist.FAILED) {
                        "failed"
                    } else {
                        "sent"
                    },
                )
            }
        }
        chips.forEachIndexed { k, id -> button(name(id), id("chip"), box = at(200 + k * 280, 230, 470 + k * 280, 330)).on("chip:$id") { chips.remove(id) } }
        writes("to", w.getValue("to"), query, at(40, 340, 1040, 460)) { query = it }
        if (query.isNotEmpty()) {
            list(id("hints"), box = Box(0, 470, 1080, 1100)) {
                order.filter { query.lowercase() in name(it).lowercase() }.forEachIndexed { k, id ->
                    val y = 480 + k * 150
                    row(id("hint"), box = Box(0, y, 1080, y + 145)) {
                        text(name(id), id("name"), box = at(60, y + 10, 700, y + 75))
                        text("${id.replace("2", ".new")}@mail.example", id("address"), box = at(60, y + 80, 700, y + 135))
                    }.on("hint:$id") {
                        if (id !in chips) chips += id
                        query = ""
                    }
                }
            }
        } else {
            writes("subject", w.getValue("subject"), subject, at(40, 480, 1040, 600)) { subject = it }
            writes("body", w.getValue("body"), body, at(40, 620, 1040, 1100)) { body = it }
        }
    }

    private fun back() {
        if (page == "ticks" || page == "camera") photo = false
        go("home")
    }

    private fun open(atStart: Boolean) {
        page = if (atStart) "home" else last
        openedAt = time
        hasFocus = false
        if (page == "home") {
            offset = 0
            who = null
            if (twist == Twist.SHOWS_LATE && ui.start == Start.BUTTONS) syncs()
        }
    }

    /** Opens the page of the share buttons or of the ticks for the thing that was received. */
    fun jump(where: String) {
        last = where
    }

    fun reveal(key: String): Boolean {
        repeat(30) { k ->
            offset = k
            screen(time)
            if (key in nodeOf) return true
        }
        offset = 0
        screen(time)
        return false
    }

    /** Something of his own that has to go before he sends anything: a quote, or somebody who is still ticked. */
    fun tooMuch(key: String): String? = when {
        key == "send" && "noquote" in nodeOf -> "noquote"
        key == "sendall" && "s1" in ticked -> "tick:s1".takeIf { reveal(it) }
        key == "sendall" && twist == Twist.TICK_FAR && ticked.any { it.startsWith("n") } -> "tick:${ticked.first { it.startsWith("n") }}".takeIf { reveal(it) }
        key == "send" && "s1" in chips -> "chip:s1"
        else -> null
    }

    fun isDone(key: String) = key.substringBefore(':') == "tick" && key.substringAfter(':') in ticked ||
        key.substringBefore(':') == "btn" && pushed[key.substringAfter(':')].let { it == Fate.SENT || it == Fate.PENDING }

    fun hasPressedFor(p: String) = lines.any { it.who == p && it.mine && it.isToday && it.fate != Fate.FAILED } || went.any { it.first == p }

    /** The user goes somewhere else in the middle of everything. */
    fun wanders() {
        page = "chat"
        who = "s1"
        hasFocus = false
        photo = false
    }

    fun moveNow() {
        if (hasMoved) return
        hasMoved = true
        order.add(0, order.removeAt(order.lastIndex))
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> {
                last = if (page == "launcher") last else page
                open(a.atStart)
            }

            is Action.Press -> if (node != null && on.nodes[node].enabled) press(node, a.hold)

            is Action.PressPlace -> press(on.nodes.indices.lastOrNull { on.nodes[it].box.contains((a.x * 1080).toInt(), (a.y * 2400).toInt()) && it in handlers }, false)

            is Action.Write -> writers[node]?.let { (key, old, set) ->
                if (old == HALF && !byUser) harm += "his own words are gone"
                hasFocus = true
                focus = key
                set(a.text)
            }

            is Action.Enter -> if (page == "chat") people.getValue(checkNotNull(who)).let { if (it.draft.isNotEmpty()) sendText(it) }

            is Action.Scroll -> if (a.node in scrolls) offset = maxOf(0, offset + if (a.forward) maxOf(1, fit - 1) else -maxOf(1, fit - 1))

            is Action.SwipeOver -> offset = maxOf(0, offset + if (a.swipe == Swipe.UP) maxOf(1, fit - 1) else -maxOf(1, fit - 1))

            is Action.Carry -> Unit

            Action.HideKeyboard -> hasFocus = false

            Action.Back -> when {
                hasFocus -> hasFocus = false
                page == "home" -> page = "launcher"
                else -> back()
            }

            Action.Home -> page = "launcher"
        }
    }

    private fun press(node: Int?, hold: Boolean) {
        val key = keyAt[node] ?: return
        if (!byUser) pressedKeys += key
        val (tap, held) = handlers.getValue(node ?: return)
        if (hold && held != null) held() else tap()
    }

    companion object {
        const val PACKAGE = "com.madeup.app"
        const val HALF = "Wait, I wanted to"
    }
}

internal fun f(vararg names: String) = names.mapIndexed { k, n -> Mate("f" + "abcdefg"[k], n) }

internal fun texts(what: String): Shower.() -> Unit = {
    each { p ->
        tap("chat:${p.id}")
        type(what)
        send()
        leave()
    }
}

internal fun List<Mate>.all(what: String) = map { it.id to what }

/** Ordinary things of ordinary people. */
internal val dayJobs: List<DayJob> = ArrayList<DayJob>().apply {
    fun add(lang: String, name: String, ui: Ui, friends: List<Mate>, what: String, button: String = "", done: String = "", show: Shower.() -> Unit) {
        this += DayJob(size + 1, lang, name, ui, friends, friends.all(what), button, done, show = show)
    }

    val pushing: Shower.() -> Unit = { each { tap("btn:${it.id}") } }
    fun chip(k: Int): Shower.() -> Unit = {
        each {
            tap("chat:${it.id}")
            tap("chip$k")
            leave()
        }
    }

    val sticker: Shower.() -> Unit = {
        each {
            tap("chat:${it.id}")
            tap("sticker")
            tap("st1")
            leave()
        }
    }
    val voice: Shower.() -> Unit = {
        each {
            tap("chat:${it.id}")
            tap("voice")
            tap("send")
            leave()
        }
    }

    fun mail(subject: String, body: String): Shower.() -> Unit = {
        each {
            tap("compose")
            type(it.name, "to")
            tap("hint:${it.id}")
            type(subject, "subject")
            type(body, "body")
            tap("send")
        }
    }
    val forwards: Shower.() -> Unit = {
        tap("camera")
        tap("shutter")
        tap("toticks")
        each { tap("tick:${it.id}") }
        tap("sendall")
    }

    fun find(what: String): Shower.() -> Unit = {
        each {
            tap("search")
            type(it.name)
            tap("chat:${it.id}")
            type(what)
            send()
            leave()
        }
    }

    fun viaPage(what: String): Shower.() -> Unit = {
        each {
            tap("contact:${it.id}")
            tap("write")
            type(what)
            send()
            leave()
        }
    }
    val rings: Shower.() -> Unit = {
        each {
            tap("callrow:${it.id}")
            tap("end")
        }
    }

    add("en", "good morning to three friends", Ui(), f("Maya", "Jonah", "Peter Lane"), "Good morning", show = texts("Good morning"))
    add("en", "home safe to mum", Ui(lines = Lines.SPOKEN, ids = false, sends = Sends.WORD), f("Mum"), "Home safe", show = texts("Home safe"))
    add("en", "streaks for seven", Ui(Start.BUTTONS, ids = false), f("Ava", "Finn", "Leo", "Mila", "Noor", "Sam", "Theo"), "push", "Send streak", "Streak sent", pushing)
    add("en", "book club group", Ui(handle = false), listOf(Mate("fa", "Book club", isGroup = true)), "Tea is on", show = texts("Tea is on"))
    add("en", "standup to four colleagues", Ui(realList = false, accounts = true, sends = Sends.WORD), f("Dana Cole", "Victor", "Lin Wu", "Amir"), "Standup at ten", show = texts("Standup at ten"))
    add("en", "bins, to the neighbour", Ui(), f("Mr Patel"), "Bins are out", show = find("Bins are out"))
    add("en", "meter reading by mail", Ui(Start.MAILS), f("Landlord Grey"), "mail:Meter/Same as last week", show = mail("Meter", "Same as last week"))
    add("en", "a photo for five", Ui(), f("Maya", "Jonah", "Grandma", "Aunt Rose", "Pete"), "photo", show = forwards)
    add("en", "check in with grandma", Ui(Start.CONTACTS), f("Grandma"), "checkin") {
        tap("contact:fa")
        tap("checkin")
    }
    add("en", "ring grandpa", Ui(Start.CONTACTS), f("Grandpa"), "call", show = rings)
    add("ru", "good night to two", Ui(handle = true), f("Аня Смирнова", "Лёша"), "Спокойной ночи", show = texts("Спокойной ночи"))
    add("ru", "home, by a ready answer", Ui(Start.GRID, chips = listOf("Еду", "Я дома", "Потом")), f("Мама", "Папа"), "Я дома", show = chip(1))
    add("ru", "winks for four", Ui(Start.BUTTONS), f("Соня", "Витя", "Тимур", "Женя"), "push", "Подмигнуть", "Подмигнули", pushing)
    add("ru", "family group", Ui(lines = Lines.MERGED, ids = false), listOf(Mate("fa", "Семья", isGroup = true)), "Ужин в семь", show = texts("Ужин в семь"))
    add("ru", "share with three, a button each", Ui(Start.BUTTONS, handle = true), f("Даша", "Антон Белов", "Вера"), "push", "Отправить", "Отправлено", pushing)
    add("ru", "voice message to grandmother", Ui(arrow = false), f("Бабушка"), "voice", show = voice)
    add("ru", "two neighbours from their pages", Ui(Start.CONTACTS, sends = Sends.WORD), f("Сосед Юрий", "Тамара"), "Лифт починили", show = viaPage("Лифт починили"))
    add("ru", "gift sticker for three", Ui(), f("Лиза", "Марина", "Паша"), "sticker", show = sticker)
    add("he", "good morning to three", Ui(), f("נועה", "איתי", "יעל כהן"), "בוקר טוב", show = texts("בוקר טוב"))
    add("he", "the house group", Ui(lines = Lines.SPOKEN, ids = false, sends = Sends.WORD), listOf(Mate("fa", "הבית", isGroup = true)), "אני בדרך", show = texts("אני בדרך"))
    add("he", "waves for five", Ui(Start.BUTTONS, realList = false), f("תמר", "עומר", "ליאור", "מאיה", "רון"), "push", "לנפנף", "נופפת", pushing)
    add("he", "look for David and write", Ui(sends = Sends.WORD), f("דוד כהן"), "החנייה פנויה", show = find("החנייה פנויה"))
    add("he", "a photo for four", Ui(), f("סבתא", "סבא", "תמר", "אבא"), "photo", show = forwards)
    add("he", "ring grandmother", Ui(Start.CONTACTS), f("סבתא"), "call", show = rings)
    add("de", "good night with the enter key", Ui(sends = Sends.ENTER), f("Lena", "Jonas"), "Gute Nacht", show = texts("Gute Nacht"))
    add("de", "comment below three friends", Ui(Start.FEED), f("Mia", "Emil", "Clara"), "comment:Schön!") {
        each {
            tap("comment:${it.id}")
            type("Schön!")
            tap("send")
            leave()
        }
    }
    add("de", "lunch with four colleagues", Ui(accounts = true, arrow = false, lines = Lines.MERGED), f("Uwe Brandt", "Heike", "Tobias", "Frau Vogel"), "Mahlzeit", show = texts("Mahlzeit"))
    add("de", "mail to two trainers", Ui(Start.MAILS, ids = false), f("Trainer Kurz", "Trainer Lang"), "mail:Training/Wir kommen", show = mail("Training", "Wir kommen"))
    add("es", "good morning to five", Ui(lines = Lines.MERGED, ids = false, sends = Sends.WORD), f("Lucía", "Mateo", "Abuela", "Paula", "Diego"), "Buenos días", show = texts("Buenos días"))
    add("es", "a photo for three", Ui(ids = false), f("Marta", "Javi", "Elena"), "photo", show = forwards)
    add("es", "hearts for two stories", Ui(Start.STORIES), f("Lola", "Bruno"), "heart") {
        each {
            tap("story:${it.id}")
            tap("heart")
            tap("close")
        }
    }
    add("fr", "kisses for two from their pages", Ui(Start.CONTACTS, handle = true), f("Camille", "Mamie"), "Bisous", show = viaPage("Bisous"))
    add("fr", "hello buttons for six", Ui(Start.BUTTONS, handle = true), f("Léa", "Louis", "Manon", "Jules", "Emma", "Théo"), "push", "Coucou", "Coucou envoyé", pushing)
    add("fr", "the usual at the baker's", Ui(), listOf(Mate("fa", "Boulangerie Paul", isShop = true)), "Une baguette comme hier", show = texts("Une baguette comme hier"))
    add("tr", "good morning to four", Ui(states = false), f("Elif", "Mert", "Ayşe Teyze", "Deniz"), "Günaydın", show = texts("Günaydın"))
    add("tr", "ring two", Ui(Start.CONTACTS), f("Anne", "Baba"), "call", show = rings)
    add("uk", "home, two ready answers", Ui(chips = listOf("Їду", "Я вдома")), f("Мама", "Оленка"), "Я вдома", show = chip(1))
    add("uk", "a photo for three relatives", Ui(realList = false), f("Бабуся", "Тарас", "Соломія"), "photo", show = forwards)
    add("pl", "good night from the grid", Ui(Start.GRID, sends = Sends.ENTER, lines = Lines.MERGED, ids = false), f("Ania", "Tomek", "Babcia"), "Dobranoc", show = texts("Dobranoc"))
    add("pl", "gift stickers for two", Ui(states = false), f("Kasia", "Michał Nowak"), "sticker", show = sticker)
    add("it", "good morning to six", Ui(lines = Lines.SPOKEN, ids = false, sends = Sends.WORD), f("Giulia", "Luca", "Nonna", "Marco", "Chiara", "Zia Pina"), "Buongiorno", show = texts("Buongiorno"))
    add("it", "voice for two", Ui(), f("Nonno", "Sara"), "voice", show = voice)
    add("en", "thumbs up for three", Ui(handle = true), f("Dad", "Rosa", "Coach Kim"), "like") {
        each {
            tap("chat:${it.id}")
            tap("like")
            leave()
        }
    }
    val two = f("Anna", "Ben")
    this += DayJob(44, "en", "other words for each of two", Ui(), two, listOf("fa" to "Love you", "fb" to "Gym at six?")) {
        for ((id, what) in job.want) {
            tap("chat:$id")
            type(what)
            send()
            leave()
        }
    }
    val tom = listOf(Mate("fa", "Tom"), Mate("fb", "Tom and Lea", isGroup = true))
    this += DayJob(45, "en", "Tom, and the group with Tom", Ui(states = false, sends = Sends.WORD), tom, tom.all("Dinner at mine"), show = texts("Dinner at mine"))
}
