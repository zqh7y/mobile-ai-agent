package com.zqh7y.showonce.brain

/**
 * What messengers write into a chat by themselves on an everyday day: other colours, an answer to a story, a heart for a message, the new messages in
 * short, a reminder that somebody still waits. The next message goes to the same friend all the same, so nobody is asked because of it. A line that
 * also speaks of a number, an account, a group or a name is never one of these.
 */
internal object AppLines {
    fun isEveryday(line: String): Boolean {
        val clean = Clean.text(line)
        if (unread.matches(clean)) return true
        if (clean.length > LONGEST || '@' in clean || Presence.warns(clean) || Alarms.isIn(clean) || who.matches(clean)) return false
        return does.matches(clean) && about.matches(clean) || news.matches(clean) && short.matches(clean) || wrote.matches(clean) && days.matches(clean) ||
            gone.matches(clean) && messages.matches(clean)
    }

    private const val LONGEST = 90

    /** "2 unread", above the first one that is new. */
    private val unread = Regex(
        "\\d{1,4}\\+? (?:new |новых |חדשות )?(?:unread|new|непрочитан\\p{L}*|непрочитан\\p{L}* сообщени\\p{L}*|непрочитан\\p{L}* повідомлен\\p{L}*|" +
            "שלא נקראו|לא נקראו|ungelesene?|no leídos?|sin leer|non lus?|non lett[io]|não lidas?|okunmamış|nieprzeczytan\\p{L}*|ongelezen|olästa?|uleste?|" +
            "غير مقروءة|جديدة)(?: \\p{L}+)?",
    )

    private val who = WordList(
        "number", "account", "group", "name", "nickname", "left", "joined", "added", "removed", "blocked", "moved", "device", "phone", "email",
        "номер*", "аккаунт*", "групп*", "имя", "имени", "ник", "вышел", "вышла", "покинул*", "добавил*", "удалил*", "заблокирова*", "телефон*", "устройств*",
        "מספר", "חשבון", "קבוצה", "הקבוצה", "שם", "השם", "כינוי", "עזב", "עזבה", "הצטרף", "הצטרפה", "הוסיף", "הוסיפה", "חסם", "חסמה", "טלפון", "מכשיר",
        "número", "cuenta", "grupo", "nombre", "apodo", "salió", "unió", "añadió", "bloqueó", "teléfono", "dispositivo", "nummer", "konto", "gruppe", "name",
        "numer*", "grup*", "nazw*", "pseudonim*", "opuści*", "dołączy*", "doda*", "zablokowa*", "urządzen*", "numéro", "compte", "groupe", "nom", "surnom",
        "quitté", "rejoint", "ajouté", "bloqué", "appareil", "numero", "account", "gruppo", "nome", "uscito", "uscita", "conta", "saiu", "entrou",
        "numara*", "hesap*", "hesab*", "ad", "adı", "adını", "ayrıldı", "katıldı", "groep", "naam", "номер", "акаунт*", "груп*", "ім'я",
    )

    private val does = WordList(
        "changed", "set", "picked", "chose", "updated", "replied", "answered", "reacted", "liked", "loved", "pinned", "unpinned", "mentioned",
        "сменил*", "изменил*", "поменял*", "выбрал*", "установил*", "отвечает", "ответил*", "отреагировал*", "понравил*", "закрепил*", "упомянул*", "меняет",
        "שינה", "שינתה", "בחר", "בחרה", "הגדיר", "הגדירה", "הגיב", "הגיבה", "ענה", "ענתה", "השיב", "השיבה", "אהב", "אהבה", "הצמיד", "הצמידה",
        "cambió", "eligió", "respondió", "contestó", "reaccionó", "fijó", "gustó", "ha cambiado", "ha respondido", "ha reaccionado",
        "zmienił*", "zmienia", "wybrał*", "odpowiedział*", "odpowiada", "zareagował*", "polubił*", "przypiął", "przypięła",
        "geändert", "gewählt", "geantwortet", "reagiert", "angepinnt", "gefällt", "a changé", "a modifié", "a choisi", "a répondu", "a réagi", "a épinglé",
        "ha modificato", "ha scelto", "ha risposto", "ha reagito", "ha fissato", "alterou", "mudou", "escolheu", "respondeu", "reagiu", "fixou",
        "değiştirdi", "seçti", "yanıtladı", "yanıt verdi", "tepki verdi", "sabitledi", "gewijzigd", "gekozen", "gereageerd", "beantwoord", "vastgezet",
        "змінив", "змінила", "змінює", "вибрав", "вибрала", "відповів", "відповіла", "відповідає", "відреагував*", "закріпив", "закріпила",
    )

    private val about = WordList(
        "theme", "colour", "colours", "color", "colors", "background", "wallpaper", "emoji", "story", "stories", "message", "messages", "photo", "post", "reel",
        "тему", "тема", "цвет*", "фон", "обои", "эмодзи", "истори*", "сторис", "сообщени*", "фото", "публикаци*",
        "ערכת", "ערכת הנושא", "צבע", "צבעי", "הצבע", "הצבעים", "צבעים", "רקע", "הרקע", "טפט", "אימוג'י", "סטורי", "לסטורי", "הסטורי", "הודעה",
        "להודעה", "ההודעה", "לתמונה",
        "tema", "color", "colores", "fondo", "emoji", "historia", "historias", "mensaje", "foto", "publicación",
        "motyw", "kolor*", "tło", "tapet*", "relacj*", "wiadomoś*", "zdjęci*", "design", "farbe", "farben", "hintergrund", "story", "nachricht",
        "thème", "couleur", "couleurs", "fond", "arrière plan", "histoire", "message", "colore", "colori", "sfondo", "storia", "messaggio",
        "cor", "cores", "papel de parede", "história", "mensagem", "temayı", "renk*", "arka plan*", "hikaye*", "mesaj*", "thema", "kleur*",
        "achtergrond*", "verhaal", "bericht",
        "колір", "кольори", "тло", "шпалери", "повідомлен*",
    )

    private val news = WordList(
        "new messages", "unread messages", "новых сообщени*", "новые сообщени*", "непрочитанных сообщени*", "הודעות חדשות", "הודעות שלא נקראו",
        "mensajes nuevos",
        "mensajes sin leer", "nowe wiadomości", "nowych wiadomości", "neue nachrichten", "nouveaux messages", "nuovi messaggi", "novas mensagens",
        "mensagens novas",
        "yeni mesaj*", "nieuwe berichten", "нових повідомлен*", "нові повідомлення",
    )

    private val short = WordList(
        "in short", "summary", "summarized", "summarised", "summarize", "summarise", "recap", "at a glance", "catch up", "вкратце", "кратко",
        "сводка", "коротко", "итоги",
        "בקצרה", "סיכום", "תקציר", "en resumen", "resumen", "resumir", "resumidos", "w skrócie", "podsumowanie", "streszczenie", "zusammengefasst",
        "zusammenfassung",
        "en bref", "résumé", "résumer", "in breve", "riepilogo", "em resumo", "resumo", "özet*", "samenvatting", "samengevat", "стисло", "підсумок",
    )

    /** "Messages here disappear after they were seen": so the app is set, and the next one goes to the same friend. */
    private val gone = WordList(
        "disappear", "disappearing", "vanish", "vanish mode", "disappear after", "delete after viewing", "deleted after viewing", "expire", "self destruct*",
        "исчез*", "пропада*", "самоуничтож*", "удаляются", "נעלמות", "ייעלמו", "יימחקו", "נמחקות", "desaparec*", "temporales", "efímer*", "temporári*", "somem",
        "verschwinden*", "selbstlöschende", "éphémères", "disparaiss*", "disparaîtr*", "effimeri", "scompai*", "znikają*", "znikając*", "kaybol*", "süreli",
        "verdwijn*", "зника*", "тимчасові",
    )

    private val messages = WordList(
        "message", "messages", "chats", "snaps", "сообщени*", "чаты", "הודעות", "ההודעות", "הודעה", "mensajes", "mensagens", "nachrichten", "messaggi",
        "wiadomoś*", "mesaj*", "berichten", "повідомлен*",
    )

    private val wrote = WordList(
        "wrote", "messaged", "texted", "sent you", "is waiting", "писал*", "написал*", "ждет", "ждёт", "כתב", "כתבה", "שלח", "שלחה", "ממתין",
        "ממתינה", "escribió", "te escribió",
        "napisał*", "pisał*", "czeka", "schrieb", "hat geschrieben", "wartet", "a écrit", "attend", "ha scritto", "aspetta", "escreveu", "espera",
        "yazdı", "bekliyor",
        "schreef", "wacht", "написав", "писав", "писала", "написала", "чекає", "temu", "odpowiesz",
    )

    private val days = WordList(
        "day ago", "days ago", "week ago", "weeks ago", "yesterday", "hours ago", "день назад", "дня назад", "дней назад", "неделю назад", "вчера",
        "часов назад",
        "לפני יום", "לפני יומיים", "לפני שבוע", "ימים", "אתמול", "שעות", "hace un día", "hace dos días", "días", "hace una semana", "ayer", "horas",
        "dzień temu", "dni temu", "tydzień temu", "wczoraj", "godzin temu", "vor einem tag", "vor zwei tagen", "tagen", "gestern", "jour", "jours", "hier",
        "giorno fa", "giorni fa", "ieri", "dia", "dias", "ontem", "gün önce", "dün", "dag geleden", "dagen geleden", "gisteren", "день тому",
        "дні тому", "днів тому", "вчора",
    )
}
