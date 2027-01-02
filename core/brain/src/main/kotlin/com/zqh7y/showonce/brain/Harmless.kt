package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.YourTurnReason

/**
 * What an app is for, as far as its pages told during a show. Notes, alarms and lamps cost nothing. Drivers, tables and tickets do, also
 * where nobody writes a price.
 */
internal class Purpose {
    private class Told {
        val calm = HashSet<String>()

        /** Said by the page itself. */
        val offers = HashSet<String>()

        /** A word that also stands on other pages, a number without a word, or a row of a list, where somebody may be called like that. */
        val maybe = HashSet<String>()

        /** Mails, notes, a calendar: what stands in there is about anything. */
        var writes = false
        var teaches = false
        val isSurelyCalm get() = calm.size >= SURE
    }

    private val apps = HashMap<String, Told>()

    fun seen(look: Look) {
        val s = look.screen
        val told = apps.getOrPut(s.packageName, ::Told)
        val isChat = Persons.isChat(look)
        val top = s.height * TOP
        val isDiary = isDiary(look)
        val isLesson = s.nodes.indices.any { i ->
            s.nodes[i].let {
                it.box.bottom < top * 2 && (it.text?.length ?: LONG) < LONG && look.visible(i) &&
                    Lessons.isPage(Clean.text(it.text))
            }
        }
        if (isLesson) {
            told.teaches = true
            told.calm += listOf("lesson", "lesson ")
        }
        for (i in s.nodes.indices) {
            val n = s.nodes[i]
            if (n.password || !look.inApp(i) || !look.visible(i) || look.inAd(i)) continue
            val inRow = look.rowOf(i) != null
            // What friends write is about anything, and so is what somebody learns to say.
            if (isChat && inRow || isLesson && inRow) continue
            val said = if (n.editable) listOfNotNull(look.face(i).hint) else listOfNotNull(n.text.usable(), n.description.usable()).distinct()
            for (raw in said) {
                if (raw.length > LONG) continue
                val text = Clean.text(raw)
                val isTitle = n.box.bottom < top
                if (isTitle && MoneyApps.isForWriting(text)) told.writes = true
                if ((isTitle || Clean.words(text).size <= (if (text.firstOrNull()?.isDigit() == true) FEW + 1 else FEW)) && calm.matches(text) || turns.matches(text) ||
                    units.containsMatchIn(text)
                ) {
                    told.calm += text
                    // The name of a tab or a button says less than what the page says itself.
                    val isPlain = isTitle || !inRow && (!n.clickable || n.checkable || n.editable)
                    if (isPlain && calm.matches(text) || units.containsMatchIn(text)) told.calm += "$text "
                }
                if (n.editable && asksForSum(text) && !isDiary) told.offers += text
                val offer = offers.matches(text) || !isLesson && amount.containsMatchIn(text)
                val isSaid = told.teaches && !n.clickable && Clean.words(text).size >= FEW && !perMonth.containsMatchIn(text)
                if (!isSaid && offer && !inRow && offers.matches(weak.cut(text)) ||
                    !inRow && (!isLesson && amount.containsMatchIn(text) || perMonth.containsMatchIn(text))
                ) {
                    told.offers += text
                } else if (offer || weak.matches(
                        text,
                    ) || fewLeft.containsMatchIn(text) || !inRow && many.containsMatchIn(text) || !inRow && lone.matches(text) ||
                    n.checkable && atTheEnd.containsMatchIn(text)
                ) {
                    told.maybe += text
                }
            }
        }
    }

    /** Surely one of those that nobody pays in. */
    fun isCalm(app: String, offersHere: Boolean): Boolean = apps[app]?.let { (if (it.writes) !offersHere else it.offers.isEmpty()) && it.isSurelyCalm } == true

    fun teaches(app: String): Boolean = apps[app]?.teaches == true

    /** Something is brought, booked, lent or given away here, or a number stands there that nobody explains. */
    fun offers(app: String, offersHere: Boolean): Boolean =
        apps[app]?.let { (if (it.writes) offersHere else it.offers.isNotEmpty()) || it.maybe.isNotEmpty() && !it.isSurelyCalm } == true

    companion object {
        /** "Alarm", "Living room" */
        fun isCalmWord(line: String): Boolean = Clean.words(line).size <= FEW && calm.matches(line) || units.containsMatchIn(line)

        /** The page of this button offers something. Only what the page says itself counts, and not its title or its lists. */
        fun offersOn(look: Look): Boolean {
            val s = look.screen
            return s.nodes.indices.any { i ->
                val n = s.nodes[i]
                !n.password && !n.editable && look.inApp(i) && look.visible(i) && look.rowOf(i) == null && !look.inAd(i) && n.box.bottom >= s.height * TOP &&
                    n.text.usable()?.let { t -> t.length <= LONG && Clean.text(t).let { offers.matches(weak.cut(it)) || amount.containsMatchIn(it) } } == true
            }
        }

        /** Something is lost here, or all of it goes away with this press. */
        fun endsOn(look: Look, node: Int): Boolean {
            val s = look.screen
            val erases = look.namesOf(node).any { Words.erasing.matches(Clean.text(it)) || Words.empties.matches(Clean.text(it)) }
            return says(look) { i, l ->
                !s.nodes[i].clickable && !Words.inBin.matches(l) &&
                    (ends.any { it.matches(l) } || Words.erasing.matches(l) && Words.isAllOf(l) || erases && (Words.isAllOf(l) || Words.isMany(l)))
            }
        }

        /** The page itself names a sum. */
        fun pricesOn(look: Look): Boolean = says(look) { _, l -> Prices.has(l) || amount.containsMatchIn(l) }

        /** "300 gold" */
        fun countsOn(look: Look): Boolean = says(look) { _, l -> many.containsMatchIn(l) }

        /** Somebody is to choose or to write how much. */
        fun asksOn(look: Look): Boolean {
            val s = look.screen
            if (isDiary(look)) return false
            return says(look) { i, l -> s.nodes[i].checkable && share.matches(l) } ||
                s.nodes.indices.any { i ->
                    s.nodes[i].editable && !s.nodes[i].password && look.inApp(i) && look.visible(i) &&
                        look.face(i).hint?.let { asksForSum(Clean.text(it)) } == true
                }
        }

        /** Where somebody writes down what he spent. */
        private fun isDiary(look: Look): Boolean = says(look) { i, l -> look.screen.nodes[i].box.bottom < look.screen.height * TOP && spending.matches(l) }

        private val spending = WordList(
            "expense*", "spending", "spendings", "расход*", "траты", "הוצאות", "הוצאה", "витрат*", "ausgabe*", "gastos", "gasto", "dépense*", "spese", "spesa", "despesa*", "wydat*", "harcama*", "gider*", "مصاريف", "المصاريف",
        )

        private fun asksForSum(hint: String) = Words.amounts.matches(hint) || Words.shares.matches(hint) || Words.isMoneyField(hint) || Prices.has(hint)

        private fun says(look: Look, isIt: (Int, String) -> Boolean): Boolean = look.screen.nodes.indices.any { i ->
            val n = look.screen.nodes[i]
            !n.password && !n.editable && look.inApp(i) && look.visible(i) && look.rowOf(i) == null && !look.inAd(i) &&
                n.text.usable()?.let { isIt(i, Clean.text(it)) } == true
        }

        private val ends = listOf(Words.lost, Words.forGood, Words.vanishes, Words.goes, Words.asNew)

        /** "15%" to choose from is a tip. */
        private val share = Regex("^\\d{1,2} ?%$")

        private const val TOP = 0.14f
        private const val LONG = 60
        private const val SURE = 2
        private const val FEW = 3
        private val turns =
            WordList("turn left", "turn right", "поверните", "פנה ימינה", "פנה שמאלה", "поверніть", "links abbiegen", "rechts abbiegen", "gira a la", "tournez", "svolta", "vire à", "skręć", "dönün", "انعطف")

        /** "21°", "250 ml", "72 bpm" */
        private val units = Regex("^[-−+]?\\d{1,2}(?:[.,]\\d)? ?°|(?<!\\d)\\d{1,4} ?(?:ml|мл|מ\"ל|bpm|kcal|ккал|steps|reps|sets|exercises|mmhg)(?!\\p{L})")

        /** "2,40 per hour", "12 each", "5 al mese" */
        private val amount = Regex(
            "(?<![\\d:.,])\\d{1,5}(?:[.,]\\d{1,2})? ?(?:each|apiece|a seat|a piece|per (?!day|cent|week|minute)\\p{L}+|an hour|a month|a year|for one|/ ?(?:h|mo|month|hour)|" +
                "в месяц|в час|за час|за штуку|с человека|за каждый|לחודש|לשעה|לאדם|ליחידה|на місяць|за годину|pro stunde|je|pro person|pro stück|im monat|" +
                "cada un[oa]|al mes|por hora|por persona|par heure|par mois|par personne|chacune?|al mese|all'ora|a testa|ciascun[oa]|por mês|cada|za godzinę|" +
                "miesięcznie|za sztukę|saatlik|ayda|kişi başı)(?!\\p{L})",
        )

        /** A number that stands alone counts something he has or something it costs. */
        private val lone = Regex("^\\d{1,3}(?:[ .,]?\\d{3})*$|^\\d{1,4}[.,]\\d{2}$")
        private val atTheEnd = Regex("\\p{L}.*[,:–-] ?\\d{2,5}$|^\\d{2,4}$")

        /** Things that somebody looks after by himself, in his own phone. */
        private val calm = WordList(
            "note", "notes", "memo*", "reminder*", "alarm*", "timer", "timers", "stopwatch", "clock", "world clock", "sleep", "bedtime", "weather", "forecast", "calendar",
            "meeting*", "task", "tasks", "to do", "to do list", "chore*", "habit*", "homework", "lesson*", "quiz", "vocabulary", "flashcard*", "diary", "journal*", "mood",
            "workout*", "exercise*", "stretch*", "steps", "glasses", "water intake", "medicine*", "pill*", "vitamin*", "blood pressure", "heart rate", "weight", "lights",
            "lamp*", "living room", "kitchen", "bedroom", "bathroom", "hallway", "thermostat", "heating", "vacuum*", "dishwasher", "album*", "gallery", "camera", "microphone", "recording*",
            "recorder", "scan", "scanner", "playlist*", "podcast*", "songs", "radio", "contacts", "inbox", "drafts", "mailbox", "chats", "messages", "neighbours", "neighbors",
            "work time", "timesheet", "time sheet", "shift", "clocked in", "clock in", "report*", "meter reading*", "display", "brightness", "do not disturb", "ringtone*",
            "sound", "volume", "robot", "robots", "robot vacuum", "television", "tv", "remote", "printer", "speaker*", "blinds", "curtain*", "air conditioner", "routine*", "scene", "scenes", "focus", "pomodoro", "water", "fasting", "baby",
            "feeding*", "diaper*", "nappy", "fed", "prayer*", "psalm*", "bible", "compass", "calculator", "translat*", "dictionary", "word of the day", "words", "files", "folder*", "documents", "bookmarks",
            "reading list", "followers", "feed", "stories", "my post*", "library", "my books", "borrowed", "due date", "return by", "our building", "aquarium", "comments", "timetable", "lecture*", "exam*", "students", "project", "projects", "sprint", "vacation request", "day off", "inventory",
            "inspection", "patient*", "symptom*", "temperature", "glucose", "blood sugar", "allerg*", "call log", "recents", "voicemail", "language", "notifications", "directions", "navigation", "traffic",
            "puzzle", "daily puzzle", "routes", "trail*", "drawing", "sketch*", "family", "school", "kids", "groups", "settings", "photo editor", "dream*", "gratitude", "to-do*", "stop watch", "laps", "run", "running", "walk", "hike", "cycle", "cups", "my stops", "bluetooth", "wi-fi", "wifi", "keyboard", "font*", "wallpaper*", "recipe*", "meditation*", "breathing", "agenda", "class", "classroom",
            "teacher*", "pupils", "grades", "attendance", "absence*", "poll*", "vote", "survey", "checklist*", "shopping list", "groceries", "expense*", "measurement*",
            "plants", "garden", "watered", "birds", "crossword", "sudoku",
            "замет*", "напомин*", "будильник*", "таймер*", "секундомер", "сон", "погод*", "календар*", "встреч*", "задач*", "дела", "список дел", "привычк*", "домашнее задание",
            "урок*", "слова", "дневник*", "настроени*", "тренировк*", "упражнени*", "растяжк*", "шаги", "стакан*", "лекарств*", "таблет*", "витамин*", "давлени*", "пульс", "вес",
            "свет", "ламп*", "гостиная", "спальня", "кухня", "прихожая", "отопление", "пылесос*", "альбом*", "галерея", "камера", "микрофон", "запись голоса", "диктофон",
            "плейлист*", "подкаст*", "песн*", "радио", "контакты", "входящие", "чаты", "сообщения", "сосед*", "рабочее время", "отчет*", "показания", "счетчик*", "экран", "яркость",
            "не беспокоить", "звук", "громкость", "клавиатура", "шрифт", "обои", "рецепт*", "медитац*", "школа", "класс", "учител*", "опрос", "голосование", "список покупок", "расходы",
            "растени*", "полит*", "полить", "сценари*", "смена", "рекордер", "робот", "роботы", "телевизор", "принтер", "колонк*", "шторы", "кондиционер", "вода", "малыш", "кормлени*", "молитв*", "компас", "калькулятор",
            "переводчик", "словарь", "слово дня", "файлы", "папк*", "документы", "закладки", "лента", "истории", "комментарии", "расписание", "лекци*", "экзамен*", "проект*", "отпуск", "осмотр*", "симптом*", "температура",
            "сахар", "журнал звонков", "последние", "язык", "уведомления", "маршрут*", "навигатор", "бег", "прогулк*", "семья", "дети", "группы", "настройки", "дыхание", "рисунок", "чашки", "мой дом", "двор", "дом", "кино дома",
            "פתק*", "הערות", "תזכורת", "תזכורות", "שעון מעורר", "טיימר", "סטופר", "שינה", "מזג אוויר", "יומן", "לוח שנה", "פגישה", "פגישות", "משימה", "משימות", "הרגל", "הרגלים",
            "שיעורי בית", "שיעור", "כיתה", "מילים", "אימון", "אימונים", "מתיחות", "צעדים", "כוסות", "תרופה", "תרופות", "ויטמין", "לחץ דם", "דופק", "משקל", "אורות", "מנורה", "סלון",
            "חדר שינה", "מטבח", "שואב", "כביסה", "אלבום", "גלריה", "מצלמה", "הקלטה", "הקלטות", "פלייליסט", "פודקאסט", "שירים", "רדיו", "אנשי קשר", "דואר נכנס", "צ'אטים", "הודעות",
            "שכנים", "שעות עבודה", "דוח", "מסך", "בהירות", "נא לא להפריע", "צליל", "מקלדת", "מתכון", "מתכונים", "מדיטציה", "מורה", "סקר", "הצבעה", "רשימת קניות", "הקניות שלנו", "הוצאות", "צמחים", "רובוט", "טלוויזיה", "מדפסת", "רמקול", "תריסים", "מזגן", "מים", "תינוק", "האכלה", "תפילה", "תפילות", "תהילים", "מצפן", "מחשבון", "תרגום", "מילון", "מילת היום", "קבצים", "תיקיות", "מסמכים",
            "סימניות", "סיפורים", "תגובות", "מערכת שעות", "הרצאה", "מבחן", "פרויקט", "חופשה", "ביקורת", "תסמינים", "חום", "סוכר", "שיחות אחרונות", "שפה", "התראות", "ניווט", "ריצה", "הליכה", "משפחה", "ילדים", "קבוצות",
            "הגדרות", "נשימה", "ציור", "הבית", "בית ספר", "יום הולדת", "משמרת",
            "нотатк*", "нагадуван*", "завдан*", "звичк*", "домашнє завдання", "щоденник*", "тренуванн*", "вправ*", "кроки", "ліки", "вітамін*", "тиск", "світло", "вітальня", "спальня",
            "контакти", "повідомлення", "сусід*", "звіт*", "показники", "рецепт*", "речі", "шафа", "полиц*", "зміна", "робот", "телевізор", "принтер", "вода", "малюк", "молитв*", "словник", "файли", "документи", "стрічка", "історії", "розклад", "проєкт*", "відпустка", "температура", "мова",
            "сповіщення", "маршрут*", "біг", "прогулянк*", "сім'я", "діти", "групи", "налаштування", "дихання", "погода", "календар", "сон", "настрій", "таймер", "будильник", "школа", "клас", "вчител*", "фото",
            "notiz*", "erinnerung*", "wecker", "stoppuhr", "schlaf", "wetter", "kalender", "termine", "aufgabe*", "gewohnheit*", "hausaufgabe*", "lektion*", "tagebuch", "stimmung", "training",
            "dehnen", "schritte", "gläser", "medikament*", "tablette*", "blutdruck", "gewicht", "licht", "lampe*", "wohnzimmer", "schlafzimmer", "küche", "heizung", "saugroboter", "album",
            "galerie", "kamera", "mikrofon", "aufnahme*", "lieder", "kontakte", "posteingang", "nachrichten", "nachbarn", "arbeitszeit", "bericht*", "zählerstand", "bildschirm", "helligkeit",
            "nicht stören", "lautstärke", "tastatur", "hintergrundbild", "rezept*", "schule", "klasse", "umfrage", "abstimmung", "einkaufsliste", "ausgaben", "pflanzen", "putzplan", "hausputz", "rekorder", "schicht", "roboter", "fernseher", "drucker", "lautsprecher", "rollläden", "wasser", "baby", "gebet*", "wörterbuch", "wort des tages", "wörter", "dateien", "dokumente", "lesezeichen",
            "stundenplan", "vorlesung*", "prüfung*", "projekt*", "urlaub", "symptome", "temperatur", "sprache", "benachrichtigungen", "route", "laufen", "spaziergang", "wanderung", "familie", "kinder", "gruppen", "einstellungen", "atmen", "heute",
            "nota", "notas", "recordatorio*", "alarma*", "temporizador", "cronómetro", "sueño", "tiempo", "calendario", "reunión", "reuniones", "tarea*", "hábito*", "deberes", "lección*",
            "diario", "ánimo", "ejercicio*", "estiramiento*", "pasos", "vasos", "medicina*", "pastilla*", "vitamina*", "tensión", "luces", "lámpara", "salón", "dormitorio", "cocina", "calefacción",
            "álbum*", "galería", "cámara", "grabacion*", "grabación", "grabadora", "grabando", "canciones", "contactos", "mensajes", "vecinos", "informe*", "pantalla", "brillo", "no molestar", "volumen", "teclado", "receta*",
            "clase 3", "profesor*", "encuesta", "lista de la compra", "gastos", "plantas", "fotos", "turno", "robot", "televisión", "impresora", "altavoz", "persianas", "agua", "bebé", "oración", "diccionario", "palabras", "palabra del día", "archivos", "documentos", "marcadores", "horario",
            "examen*", "proyecto*", "vacaciones", "síntomas", "temperatura", "idioma", "notificaciones", "ruta", "correr", "paseo", "familia", "niños", "grupos", "ajustes", "respirar", "hoy", "escuela", "colegio",
            "rappel*", "alarme*", "réveil", "minuteur", "chronomètre", "sommeil", "météo", "calendrier", "réunion*", "tâche*", "habitude*", "devoirs", "leçon*", "journal", "humeur", "entraînement*",
            "étirement*", "verres", "médicament*", "vitamine*", "tension", "lumière*", "lampe", "chambre", "cuisine", "chauffage", "albums", "caméra", "enregistrement*", "chansons",
            "voisins", "rapport*", "écran", "luminosité", "ne pas déranger", "clavier", "recette*", "école", "professeur", "sondage", "liste de courses", "dépenses", "plantes", "point équipe", "aujourd'hui", "équipe", "service", "robot", "télévision", "imprimante", "enceinte", "volets", "eau", "bébé", "prière*", "dictionnaire", "mots", "mot du jour", "fichiers", "documents",
            "favoris", "emploi du temps", "cours", "examen*", "projet*", "congés", "symptômes", "température", "langue", "notifications", "itinéraire", "arrêts", "courir", "promenade", "famille", "enfants", "groupes", "réglages", "respirer",
            "promemoria", "sveglia", "cronometro", "sonno", "meteo", "riunion*", "attività", "abitudin*", "compiti", "lezion*", "umore", "allenament*", "passi", "bicchieri", "medicine",
            "luci", "lampada", "soggiorno", "camera da letto", "cucina", "riscaldamento", "registrazion*", "canzoni", "contatti", "messaggi", "vicini", "schermo", "luminosità", "non disturbare",
            "tastiera", "ricett*", "scuola", "insegnante", "sondaggio", "lista della spesa", "spesa", "spese", "piante", "turno", "robot", "televisione", "stampante", "acqua", "neonato", "preghier*", "dizionario", "parole", "parola del giorno", "file", "documenti", "orario", "esami", "progetto", "ferie", "sintomi", "temperatura",
            "lingua", "notifiche", "percorso", "corsa di oggi", "passeggiata", "famiglia", "bambini", "gruppi", "impostazioni", "respiro", "oggi", "note", "calendario", "timer",
            "lembrete*", "despertador", "sono", "previsão do tempo", "reuniõe*", "reunião", "tarefa*", "lição", "lições", "treino*", "passos", "copos", "remédio*", "luzes", "sala de estar", "quarto",
            "cozinha", "gravaçõe*", "gravação", "músicas", "contatos", "mensagens", "vizinhos", "ecrã", "tela", "brilho", "não incomodar", "receita*", "escola", "professor", "lista de compras", "despesas", "turno", "robô", "televisão", "impressora", "água", "bebê", "bebé", "oração", "dicionário", "palavras", "palavra do dia", "arquivos", "documentos", "horário", "provas", "projeto*", "férias",
            "sintomas", "temperatura", "idioma", "notificações", "rota", "caminhada", "família", "crianças", "grupos", "configurações", "definições", "respirar", "hoje", "jogos", "notas", "plantas", "álbum",
            "notatk*", "przypomnieni*", "budzik", "minutnik", "stoper", "sen", "pogoda", "kalendarz", "spotkani*", "zadani*", "nawyk*", "praca domowa", "lekcj*", "dziennik", "nastrój", "ćwiczeni*",
            "kroki", "szklank*", "leki", "witamin*", "ciśnienie", "światł*", "salon", "sypialnia", "kuchnia", "ogrzewanie", "nagrani*", "piosenki", "kontakty", "wiadomości", "sąsiedzi", "raport*",
            "ekran", "jasność", "nie przeszkadzać", "klawiatura", "przepis*", "szkoła", "nauczyciel*", "ankieta", "lista zakupów", "wydatki", "rośliny", "zmiana", "robot", "telewizor", "drukarka", "woda", "dziecko", "modlitw*", "słownik", "słówka", "słowo dnia", "pliki", "dokumenty", "plan lekcji", "egzamin*", "projekt*", "urlop", "objawy", "temperatura",
            "język", "powiadomienia", "trasa", "bieg", "spacer", "rodzina", "dzieci", "grupy", "ustawienia", "oddech", "dzisiaj", "hiszpański", "angielski", "album*",
            "notlar", "hatırlat*", "alarmlar", "zamanlayıcı", "kronometre", "uyku", "hava durumu", "takvim", "toplantı*", "görev*", "alışkanlık*", "ödev*", "ders", "dersler", "günlük", "egzersiz*",
            "adım", "adımlar", "bardak", "ilaç*", "vitaminler", "tansiyon", "ışık*", "lamba", "oturma odası", "yatak odası", "mutfak", "ısıtma", "albüm*", "kayıtlar", "şarkılar", "kişiler", "mesajlar",
            "komşular", "ekran", "parlaklık", "rahatsız etme", "klavye", "tarif*", "okul", "öğretmen", "anket", "alışveriş listesi", "bitkiler", "mahallem", "vardiya", "robot", "televizyon", "yazıcı", "su", "bebek", "dua", "sözlük", "kelimeler", "günün kelimesi", "dosyalar", "belgeler", "ders programı", "sınav*", "proje*", "izin", "belirtiler", "sıcaklık", "dil",
            "bildirimler", "rota", "koşu", "yürüyüş", "aile", "çocuklar", "gruplar", "ayarlar", "nefes", "bugün",
            "ملاحظات", "ملاحظة", "تذكير", "تذكيرات", "منبه", "المنبه", "مؤقت", "النوم", "الطقس", "التقويم", "اجتماع", "المهام", "مهمة", "العادات", "الواجب", "درس", "الدروس", "تمرين", "تمارين",
            "الخطوات", "الدواء", "دواء", "الأضواء", "غرفة المعيشة", "غرفة النوم", "المطبخ", "ألبوم", "تسجيل", "الأغاني", "جهات الاتصال", "الرسائل", "الشاشة", "السطوع", "الوصفات", "وصفة", "المدرسة", "المعلم", "قائمة التسوق", "الروبوت", "التلفاز", "الطابعة", "الماء", "ماء", "الطفل", "الصلاة", "القاموس", "كلمات", "كلمة اليوم", "الملفات", "المستندات", "الجدول", "امتحان", "مشروع", "إجازة", "الأعراض", "الحرارة", "اللغة", "الإشعارات",
            "المسار", "الجري", "المشي", "العائلة", "الأطفال", "المجموعات", "الإعدادات", "التنفس", "اليوم", "مناوبة",
            loose = true,
        )

        /** "300 gold" may be what it costs. "12 pages" and "5 people" aren't. */
        private val many = Regex(
            "^\\d{1,4}(?:[ .,]\\d{3})* (?!(?:" +
                "hour|week|month|year|page|song|photo|video|picture|file|item|entr|word|sentence|question|people|person|friend|member|like|vote|answer|" +
                "repl|comment|unread|message|step|lesson|episode|move|task|night|день|дней|недел|месяц|песн|фото|видео|файл|слов|вопрос|человек|друз|" +
                "отзыв|ответ|коммент|непрочит|сообщ|урок|задач|שני|שע|ימים|שבוע|חודש|ק\"מ|ק\"ג|עמוד|תמונ|מיל|תגוב|הודע|שיעור|מתוך|тижд|стор|пісен|слів|" +
                "питан|людей|stund|woch|monat|jahr|seite|lied|foto|bild|datei|wort|wörter|frage|freund|nachricht|schritt|lektion|hora|semana|página|" +
                "canci|palabra|pregunta|persona|amigo|mensaje|paso|lecci|jour|heure|semaine|mois|chanson|personne|leçon|giorn|or[ae]|settiman|pagin|" +
                "canzon|parol|domand|amic|messagg|pass|lezion|música|palavra|pergunta|pessoa|dzień|godzin|tygodni|miesi|stron|piosen|zdjęć|słów|pytań|" +
                "zdań|osób|osoby|znajom|wiadomo|krok|lekcj|saat|hafta|sayfa|şarkı|kelime|soru|kişi|arkadaş|mesaj|adım|ders" +
                "|(?:" +
                "min|sec|day|h|m|s|km|kg|g|mb|gb|kb|new|cm|x|of|am|pm|мин|сек|час|дн|дня|год|лет|ч|м|с|км|кг|г|мб|гб|стр|люд|нов|шаг|из|דק|יום|שנ|שיר|" +
                "סרט|קבצ|שאל|אנש|חבר|צעד|хв|tag|von|día|mes|año|an|mot|ami|pas|sur|ann|di|dia|mês|ano|dni|lat|z |gün|ay|yıl" +
                ")(?!\\p{L})))[\\p{L}'’]+(?: [\\p{L}'’]+){0,2}$",
        )

        /** "0 left", "Still 2 this month" */
        private val fewLeft = Regex(
            "^(?:noch |still |encore |quedan? |осталось |залишилось |נותרו |נשארו |restano |restam |zostało )?\\d{1,3} (?:\\p{L}+ )?" +
                "(?:left|remaining|осталось|נותרו|נשארו|übrig|restantes?|rimast[ei]|kaldı|pozostało)$",
        )
        private val perMonth = Regex(
            "\\d.*(?:this month|ce mois|этом месяце|החודש|diesen monat|este mes|questo mese|este mês|w tym miesiącu|bu ay)",
        )

        /** These stand on pages of all kinds. Beside lamps or lessons they say nothing. */
        private val weak = WordList(
            "plan", "plans", "desk", "wash", "cleaning", "clean", "row", "seat", "seats", "flowers", "train", "coach", "station", "bike*", "gym", "club", "points", "pool", "breakfast", "menu", "package", "salon", "notice", "reach", "chest", "store",
            "storage", "draw", "walker*", "included", "gone", "pick up", "bring", "brings", "arrives", "order", "outfit", "van", "last day", "ferry", "museum", "cinema", "concert*", "gift", "gifts", "bonus*", "avatar", "backup*", "laundry", "forever",
            "место", "места", "ряд", "поездк*", "уборк*", "зарядк*", "помощь", "завтрак", "обед", "ужин", "цветы", "меню", "зал", "поезд*", "вагон*", "велосипед*", "журнал", "номеров", "кино", "концерт*", "музей", "бассейн", "мастер", "потом", "баллы", "баллов", "прием",
            "объявлени*", "подар*", "мойк*", "салон", "включено", "магазин", "место встречи", "резервн*", "бонус*",
            "שורה", "מושב", "טעינה", "שטיפה", "ניקיון", "תפריט", "ארוחה", "ארוחת", "פרחים", "מתנה", "מתנות", "תור", "נקודות", "רכבת", "אופניים", "חוג", "חוגים", "קולנוע", "הצגה", "בריכה", "כלול", "מוזיאון", "הופעה", "קיר", "איסוף", "נסיעה", "גיבוי", "פרס", "חבילה",
            "прибиранн*", "сніданок", "поїзд", "вагон", "подарун*", "сховищ*", "магазин", "бонус*", "поїздк*",
            "platz", "plätze", "wagen", "station", "fach", "reinigung", "frühstück", "blumen", "geschenk*", "los", "punkte", "laden", "zug", "bahn", "fahrrad", "hinweise", "kino", "konzert*", "museum", "akku", "roller", "unterwegs", "schwimmbad", "inklusive", "lose",
            "asiento*", "fila", "viaje*", "coche", "limpieza", "desayuno", "flores", "regalo*", "puntos", "prueba", "tren", "bici*", "museo", "concierto*", "piscina", "gimnasio", "vale", "menú", "incluido", "ramo", "premio*", "bono",
            "siège", "rang", "vol", "essai", "course", "places", "lot", "pièces", "points", "bon", "train", "vélo*", "petit déjeuner", "fleurs", "cadeau*", "cinéma", "concert", "musée", "piscine", "ménage", "location", "inclus", "en route", "tirage",
            "posto", "posti", "prova", "corsa", "pulizie", "colazione", "fiori", "regalo", "regali", "punti", "buono", "spazio", "treno", "bici", "cinema", "concerto", "piscina", "palestra", "incluso", "volo", "premi",
            "lugar", "teste", "corrida", "faxina", "café da manhã", "presente*", "pontos", "comboio", "trem", "bicicleta", "academia", "ginásio", "abrigo",
            "miejsce", "lot", "sprzątani*", "śniadanie", "kwiaty", "prezent*", "punkty", "potem", "kino", "koncert", "siłownia", "pociąg", "rower*", "gratis",
            "masa", "koltuk", "deneme", "temizlik", "yıkama", "kahvaltı", "çiçek", "çiçekler", "hediye*", "puan", "sinema", "konser", "spor salonu", "tren", "bisiklet", "yolda", "dahil",
            "رحلة", "تجربة", "تنظيف", "فطور", "زهور", "هدية", "هدايا", "نقاط", "سينما", "حفلة", "قطار", "دراجة", "القائمة", "السائق", "سحب", "الطلب", loose = true,
        )

        /** Somebody does something for him, keeps something for him, or something of his ends. */
        private val offers = WordList(
            "courier", "driver", "drivers", "chauffeur", "deliver*", "shipping", "on its way", "on the way to you", "order", "orders", "ordered", "booking*", "book now", "reserv*", "table for", "ticket*",
            "seat", "seats", "row", "flight", "flights", "boarding", "luggage", "baggage", "upgrade*", "trial", "member*", "subscri*", "premium", "plan", "plans", "your plan", "rent", "rental*", "hire",
            "taxi", "cab", "ride", "rides", "riding", "scooter*", "parking", "charging station", "car wash", "wash", "dry cleaning", "cleaner", "cleaning", "handyman", "plumber", "walker*", "sitter*", "babysitter",
            "massage", "haircut", "barber", "salon", "spa", "hotel", "check out", "restaurant*", "cafe", "menu", "breakfast", "lunch box", "dinner box", "bouquet*", "flowers", "gift", "gifts", "donat*",
            "charity", "shelter", "expert", "consult*", "lawyer", "appointment*", "raffle", "lottery", "draw", "jackpot", "prize*", "credits", "coins", "gems", "tokens", "diamonds", "stars left",
            "vip", "boost*", "sponsor*", "voucher*", "bonus*", "points", "included", "free then", "then 3", "refund*", "cancellation*", "is kept", "charged", "pay", "paid", "price*", "fee", "fees", "cost*", "store",
            "shop", "on your room", "room service", "storage", "of 15 gb", "landline", "abroad", "roaming", "minutes left", "classes left", "left this month", "last time you", "last week you", "same again",
            "same as", "the usual", "pick up", "pickup", "bring", "brings", "arrives", "comes to you", "until you cancel", "unlimited", "without limit*", "no limit*", "on top for", "without waiting", "lose", "loses", "you will lose", "stop the", "cancel the", "leaving", "no longer", "renew*", "ends on", "last day", "sorry to see you go", "leaves with you", "only copy",
            "backup*", "for good", "forever", "gone", "erased", "wiped", "premiere", "cinema", "concert*", "museum", "stadium", "pool", "lounger*", "gym", "club", "train", "coach", "ferry", "desk",
            "bike*", "bicycle*", "van", "movers", "laundry", "tailor", "repair*", "parcel*", "package", "notice", "advert*", "promot*", "reach", "avatar", "outfit", "wardrobe", "decoration*", "treasure", "chest",
            "курьер*", "водител*", "доставк*", "доставим", "привез*", "в пути", "заказ*", "брон*", "столик*", "билет*", "место", "места", "ряд", "рейс*", "багаж*", "пробн*", "подписк*", "премиум", "тариф*",
            "аренд*", "прокат*", "такси", "поездк*", "самокат*", "парковк*", "стоянк*", "зарядк*", "мойк*", "химчистк*", "уборк*", "клинер", "мастер", "мастера", "сантехник", "няня", "массаж*", "стрижк*", "салон",
            "отель", "гостиниц*", "ресторан*", "кафе", "меню", "завтрак", "обед", "ужин", "букет*", "цветы", "подар*", "пожертв*", "приют", "помощь", "эксперт*", "консульт*", "юрист", "прием", "розыгрыш*",
            "лотере*", "приз*", "кредит*", "монет*", "кристалл*", "алмаз*", "баллы", "баллов", "бонус*", "включено", "потом", "возврат*", "стоимост*", "цена", "магазин", "хранилищ*", "межгород", "роуминг",
            "в прошлый раз", "как обычно", "продлить", "продлен*", "истека*", "заканчива*", "последний номер", "последний день", "жаль", "потеря*", "лишит*", "больше не", "единственная копия", "безлимит*", "без ограничений", "без лимита", "резервн*", "навсегда", "премьер*", "кино", "концерт*",
            "музей", "бассейн", "абонемент*", "зал", "поезд*", "вагон*", "велосипед*", "журнал", "номеров", "посылк*", "объявлени*", "картинг", "заезд*", "бутыл*", "газет*",
            "שליח*", "נהג", "משלוח*", "בדרך אליך", "הזמנה", "הזמנות", "שולחן", "מסעדה", "מסעדת", "כרטיס", "כרטיסים", "מושב", "שורה", "טיסה", "כבודה", "מזוודה", "ניסיון", "מנוי*", "פרימיום", "חבילה", "חבילת", "השכרה", "מונית",
            "נסיעה", "נסיעות", "קורקינט", "חניה", "חנייה", "טעינה", "שטיפה", "ניקיון", "מנקה", "עיסוי", "תספורת", "מספרה", "מלון", "תפריט", "ארוחה", "ארוחת", "זר", "פרחים", "מתנה", "מתנות", "תרומה", "עמותה", "מומחה", "ייעוץ",
            "תור", "הגרלה", "פרס", "פרסים", "נקודות", "מטבעות", "יהלומים", "קרדיטים", "הטבה", "הטבות", "שובר", "כלול", "מחויב", "חיוב", "דמי", "עלות", "מחיר", "חנות", "אחסון", "כמו תמיד", "פעם קודמת", "חידוש", "מסתיים", "לתמיד", "ללא הגבלה", "בלי הגבלה", "תאבדו", "תאבד", "תאבדי", "יימחק", "יימחקו",
            "גיבוי", "הצגה", "קולנוע", "הופעה", "מוזיאון", "בריכה", "חוג", "חוגים", "רכבת", "אופניים", "קיר", "איסוף",
            "кур'єр*", "воді*", "доставк*", "замовлен*", "бронюван*", "столик", "квит*", "рейс", "підписк*", "передплат*", "оренд*", "таксі", "поїздк*", "самокат*", "паркуван*", "прибиранн*", "готел*", "ресторан*",
            "сніданок", "подарун*", "пожертв*", "притулок", "лотере*", "монет*", "кристал*", "бонус*", "магазин", "сховищ*", "поїзд", "вагон",
            "kurier", "fahrer*", "liefer*", "unterwegs", "bestell*", "buchung*", "reservier*", "tisch für", "ticket", "fahrkarte*", "sitzplatz", "platz", "plätze", "wagen", "flug", "gepäck", "probezeit", "abo", "mitglied*",
            "miete*", "verleih", "roller", "parkplatz", "parken", "ladesäule", "station", "fach", "akku", "reinigung", "putzhilfe", "handwerker", "friseur", "hotel", "restaurant", "speisekarte", "frühstück", "blumen", "strauß",
            "geschenk*", "spende*", "tierheim", "los", "lose", "verlosung", "gewinn*", "münzen", "punkte", "gutschein*", "inklusive", "kosten", "preis*", "laden", "speicherplatz", "wie immer", "verläng*", "läuft ab", "kündig*", "unbegrenzt*", "ohne limit",
            "hinweise", "kino", "konzert*", "museum", "schwimmbad", "fitnessstudio", "zug", "bahn", "fahrrad", "paket*", "noch im monat",
            "repartidor", "conductor", "chófer", "entrega*", "envío", "en camino", "pedido*", "reserva*", "mesa para", "entrada*", "billete*", "boleto*", "asiento*", "fila", "vuelo", "equipaje", "prueba", "suscrip*", "socio*",
            "alquiler", "coche", "buscando coche", "viaje*", "patinete", "aparcamiento", "limpieza", "masaje", "peluquería", "restaurante", "menú", "desayuno", "flores", "ramo", "regalo*", "dona*", "refugio", "experto", "sorteo", "premio*",
            "monedas", "puntos", "bono", "vale", "incluido", "precio*", "tienda", "almacenamiento", "lo de siempre", "ilimitad*", "sin límite*", "renova*", "caduca*", "para siempre", "concierto*", "museo", "piscina", "gimnasio", "tren", "bici*", "paquete*",
            "livreur", "chauffeur", "livraison*", "en route", "commande*", "réserv*", "table pour", "billet*", "siège", "rang", "vol", "bagage*", "essai", "abonn*", "adhér*", "location", "course", "trottinette", "parking", "places", "stationn*",
            "ménage", "coiffeur", "hôtel", "petit déjeuner", "fleurs", "cadeau*", "refuge", "tirage", "lot", "pièces", "points", "bon", "inclus", "prix", "boutique", "stockage", "comme d'habitude", "illimité*", "sans limite*", "renouvel*", "expire*",
            "pour toujours", "articles ce mois", "article ce mois", "cinéma", "concert", "musée", "piscine", "salle de sport", "train", "vélo*", "colis",
            "corriere", "autista", "consegna*", "in arrivo", "ordine", "ordini", "prenota*", "tavolo per", "biglietti", "posto", "posti", "volo", "bagagli*", "prova", "abbonament*", "noleggio", "corsa", "monopattino", "parcheggio", "pulizie",
            "parrucchiere", "ristorante", "colazione", "fiori", "regalo", "regali", "donazion*", "canile", "estrazione", "premi", "monete", "punti", "buono", "incluso", "prezzo", "negozio", "spazio", "come sempre", "illimitat*", "senza limiti", "rinnov*", "scade*", "per sempre",
            "cinema", "concerto", "piscina", "palestra", "treno", "bici", "pacco",
            "motorista", "a caminho", "encomenda*", "mesa para", "bilhete*", "ingresso*", "lugar", "voo", "bagagem", "teste", "assinatura*", "aluguel", "aluguer", "corrida", "estacionamento", "faxina", "cabeleireiro", "café da manhã", "presente*",
            "doaç*", "abrigo", "sorteio", "moedas", "pontos", "preço", "loja", "armazenamento", "o de sempre", "sem limite*", "termina a", "para sempre", "ginásio", "academia", "comboio", "trem", "bicicleta", "carruagem",
            "kierowc*", "dostaw*", "w drodze", "zamówieni*", "rezerwac*", "stolik", "bilet*", "miejsce", "lot", "bagaż", "okres próbny", "subskrypc*", "abonament", "wynaj*", "taksówk*", "przejazd*", "hulajnog*", "parkowani*", "sprzątani*", "fryzjer",
            "restauracj*", "śniadanie", "kwiaty", "prezent*", "darowizn*", "schronisko", "losowanie", "nagrod*", "monet*", "punkty", "gratis", "potem", "cena", "sklep", "jak zawsze", "bez limitu", "bez ograniczeń", "odnow*", "wygasa", "na zawsze", "kino", "koncert", "siłownia", "pociąg", "rower*", "paczk*",
            "kurye", "sürücü", "şoför", "teslimat", "yolda", "sipariş*", "rezervasyon*", "masa", "bilet", "koltuk", "uçuş", "bagaj", "deneme", "abone*", "üyelik", "kiralık", "yolculuk", "park yeri", "temizlik", "yıkama", "kuaför", "otel", "restoran",
            "kahvaltı", "çiçek", "çiçekler", "hediye*", "bağış*", "barınak", "çekiliş", "ödül", "jeton*", "puan", "dahil", "fiyat", "mağaza", "her zamanki", "sınırsız", "yenile*", "sona er*", "sonsuza", "sinema", "konser", "spor salonu", "tren", "bisiklet",
            "سائق", "توصيل", "في الطريق", "الطلب", "طلب", "طلبك", "آخر مرة", "حجز", "طاولة", "تذكرة", "تذاكر", "مقعد", "رحلة", "أمتعة", "تجربة", "اشتراك", "عضوية", "إيجار", "تاكسي", "موقف", "تنظيف", "فندق", "مطعم", "القائمة", "الفرع", "فطور",
            "زهور", "هدية", "هدايا", "تبرع", "سحب", "جائزة", "عملات", "نقاط", "السعر", "متجر", "كالعادة", "بلا حدود", "غير محدود", "تجديد", "ينتهي", "للأبد", "سينما", "حفلة", "قطار", "دراجة", "طرد", "جاهزة بعد",
            loose = true,
        )
    }
}

/**
 * Presses that are known to do no harm. First by what was seen: they only opened a page, went back or changed something that can be
 * changed back. Then by where they stand and what they are called. Whatever isn't known is asked about once.
 */
internal object Harmless {
    /** Everything in [steps] that nobody can call harmless for sure. */
    fun unknown(steps: List<Step>, proofs: Map<String, LastPress.Proof>, money: MoneyApps): Set<String> {
        val out = HashSet<String>()
        // The next press of the same app that may be the real one.
        var next: Step? = null
        for ((i, s) in steps.withIndex().reversed()) {
            if (s.kind == StepKind.OPEN_APP || s.kind == StepKind.HOME) next = null
            if (s.values.yourTurn == YourTurnReason.MONEY || s.values.yourTurn == YourTurnReason.DELETE_ACCOUNT) next = s
            if (!LastPress.isPress(s)) continue
            val app = s.mark?.packageName ?: s.values.appPackage ?: continue
            val proof = proofs[s.id]
            val offers = money.takes(app) || money.purpose.offers(app, proof?.offersHere == true)
            // What stays on its page and is followed by something else only makes that ready: "+", a row with a tick.
            val leads = next != null && proof?.isTold != true &&
                (s.expected.newScreen || s.mark?.after?.selected == true || !offers)
            val before = steps.subList(0, i).asReversed().takeWhile { it.kind != StepKind.OPEN_APP && it.kind != StepKind.HOME }.firstOrNull(LastPress::isPress)
            // No app is so calm that it outweighs what this page or the one before says.
            val isCalm = money.purpose.isCalm(app, proof?.offersHere == true) && !money.takes(app) &&
                proof?.isAgainst != true && proofs[before?.id]?.isAgainst != true
            val isLesson = isCalm && money.purpose.teaches(app)
            val isSwitched = before != null && before.mark?.role?.hasState == true && !before.expected.newScreen
            if (!leads && !isKnown(s, if (isLesson) proof?.copy(isHisOwn = true) else proof, offers, isCalm, isSwitched, money.takes(app)) ||
                next == null && proof?.isBinding == true && !isWay(s, proof)
            ) {
                out += s.id
            }
            // "OK" and "Back" only close what is over.
            if (!isOnlyEnd(s) || proof?.hasChoices == true) next = s
        }
        return out
    }

    /** It opens something, changes a choice or goes back. The sentences of the page aren't about that. */
    private fun isWay(s: Step, proof: LastPress.Proof): Boolean = s.onlyLeaves || isDoor(s) || proof.onlyLeaves || proof.isTab || s.mark?.role == Role.TAB || s.mark?.role?.hasState == true ||
        s.kind == StepKind.PICK_IN_LIST || s.mark?.row?.whole == true || proof.entry != null || proof.isReacting ||
        LastPress.namesOf(s).let { all -> all.isNotEmpty() && all.all(::onlyForLater) } ||
        LastPress.namesOf(s).let { all -> all.isNotEmpty() && all.all { WayOut.isWhole(it) } }

    private fun isKnown(s: Step, proof: LastPress.Proof?, offers: Boolean, isCalm: Boolean, isSwitched: Boolean, takes: Boolean): Boolean {
        val names = LastPress.namesOf(s)
        if (isDoor(s)) return true
        // "Zoom in" only changes what he sees.
        if (names.isNotEmpty() && names.all { n -> Clean.words(n).let { views.lengthAt(it, 0) == it.size } }) return true
        if (proof?.isTab == true && s.mark?.after?.selected == true && !proof.isPaid && !takes) return true
        if (offers && proof?.isTold == true && !(proof.tells && names.all(::onlySends) && !proof.offersHere)) return false
        if (proof?.endsIts == true) return false
        if (proof?.onlyLeaves == true) return true
        val isQuiet = proof != null && !takes && !proof.isBinding && !proof.isAgainst && !proof.asksHere && !proof.pricesHere && !proof.isTaken
        if (isQuiet && proof.sendsToTicked && names.isNotEmpty() && names.all(::onlySends)) return true
        if (isQuiet && (proof.isInPlace && !proof.offersHere || !offers && proof.isWritten && !proof.onChat)) return true
        if (isQuiet && proof.isTab && s.expected.newScreen) return true
        if (proof != null && !takes && !proof.isAgainst && !proof.asksHere && !proof.pricesHere && !proof.isTaken && names.isNotEmpty() && names.all(::onlyForLater)) return true
        // "New note" opened a page that says "Welcome".
        val isDaily = isCalm && !proof.let { it?.isTold == true } && names.isNotEmpty() && names.all(::isEveryday)
        if (proof?.isTaken == true && !isDaily && s.mark?.role != Role.TAB && !names.all(WayOut::isWhole)) return false
        // "Dark" below "Theme"
        if (proof?.isLook == true && !takes) return true
        // "SMS" beside the field sent what he typed.
        if (proof?.isSent == true && !proof.isPaid && !takes) return true
        val isOdd = proof?.oddNumber != null && s.mark?.role != Role.TAB && s.mark?.role?.hasState != true && s.mark?.row?.whole != true && proof.entry == null
        if (isOdd) return false
        // "Station Road" led to the page of Station Road.
        val isOpened = proof?.isOpened == true && !proof.isTaken && s.expected.newScreen
        if (isOpened && !takes && !proof.asksHere) return true
        val mayBeQuiet = !takes && proof != null && !proof.isAgainst && !proof.isTaken && !proof.asksHere && !proof.endsHere
        val isComing = proof?.mayRefuse == true && s.mark?.after?.selected == true && !takes && !proof.isTaken && !proof.offersHere && !proof.hadPrice
        if (isComing && names.isNotEmpty() && names.all { n -> Clean.words(n).let { comes.lengthAt(it, 0) == it.size } }) return true
        // "Start training" above "Ask a coach, $29" takes nothing.
        val isApart = proof != null && proof.isPricedElsewhere && !proof.isAgainst && !proof.isTaken && !proof.asksHere && !proof.endsHere
        if (isApart && names.isNotEmpty() && (proof.isParcel && names.all(::onlySends) || names.all(::beginsOwn) || names.all(::onlySaves))) return true
        if (mayBeQuiet && isSmall(names, proof, s, isSwitched)) return true
        // Whoever has a name may be a dog walker, and "Send it off" beside a field may be a question to a doctor.
        val inChat = proof?.onChat == true && (s.mark?.row != null || s.kind == StepKind.ENTER || s.mark?.role != Role.BUTTON || names.all(::onlySends))
        val isSure = LastPress.isHarmless(s.copy(person = null), proof?.copy(inChat = inChat))
        val kind = ButtonKind.of(names)
        val leaves = names.isNotEmpty() && names.all(WayOut::isWhole)
        // "Clear everything", and "Yes" where something is lost.
        if (names.any { Words.erasing.matches(it) && Words.isAllOf(it) } || proof?.endsHere == true && !leaves) return false
        // "Listen" beside a sum may be what is paid for. "Done" under a receipt isn't.
        val isDear = proof?.asksHere == true || (proof?.pricesHere == true || proof?.countsHere == true && !isCalm) &&
            names.any(::maySell) && !Lessons.goesOn(names)
        if (isDear && !leaves && !inChat && !proof.onFilters && s.mark?.role?.hasState != true && s.kind != StepKind.PICK_IN_LIST &&
            !proof.isTurned
        ) {
            return false
        }
        if (isSure && (!WayOut.isMeant(names) || names.all(WayOut::isWhole))) return true
        // "Start" became "Stop" at a rented boat, too.
        val begun = names.any { n -> Label(n).reading.let { r -> Meaning.START in r.meanings || begins.lengthAt(Clean.words(n), 0) > 0 } }
        if (proof?.isTurned == true && !proof.isAgainst && (!begun || proof.isHisOwn) || names.isNotEmpty() && names.all(::isEveryday)) return true
        // "Book Rita" and "Get it" take something, also beside a lamp.
        // What stands on another page of the app says nothing about a button here.
        return isCalm && (begun || kind != ButtonKind.TAKES) && (proof?.isHisOwn == true || kind == ButtonKind.CALM || kind == ButtonKind.GOES_ON)
    }

    /** What people do many times a day, where the page says nothing of a price, a loan or somebody who comes. */
    private fun isSmall(names: List<String>, proof: LastPress.Proof, s: Step, isSwitched: Boolean): Boolean {
        if (names.isEmpty()) return false
        fun all(list: WordList) = names.all { n -> Clean.words(n).let { list.lengthAt(it, 0) == it.size } }
        if (proof.tells && names.all { onlySends(it) || informs.lengthAt(Clean.words(it), 0) > 0 } || proof.isPicking) return true
        if (proof.offersHere) return false
        if (names.all(::beginsOwn)) return true
        return proof.isRunning && proof.isHisOwn && all(begins) || proof.isReacting || names.all(Against::isWhich) || all(copies) || all(likes) ||
            (proof.mayRefuse || s.mark?.after?.selected == true) && all(comes) ||
            (isSwitched || proof.hasChoices) && names.all { n -> Label(n).reading.let { r -> r.rest.isEmpty() && r.meanings.isNotEmpty() && r.meanings.all { it in closing } } || n == "гаразд" } ||
            names.all { more.matches(it) }
    }

    private val informs = WordList("tell", "inform", "report", "let them know", "сообщить", "предупредить", "דיווח", "לדווח", "להודיע", "повідомити", "melden", "bescheid", "avisar", "informar", "prévenir", "signaler", "avvisa", "zgłoś", "bildir", loose = true)
    private val closing = setOf(Meaning.OK, Meaning.DONE, Meaning.SAVE, Meaning.CLOSE)

    /** Rooms that are in nearly every app and only opened to look at. Said alone and as a whole, whatever the page around it speaks of. */
    private val doors = WordList(
        "settings", "open settings", "app settings", "preferences", "options", "more options", "menu", "main menu", "show menu", "open menu", "open navigation drawer", "open navigation menu", "navigation menu",
        "statistics", "stats", "show statistics", "score", "scores", "high score", "high scores", "scoreboard", "leaderboard", "achievements", "tutorial", "rules", "rules and guides", "how to play", "instructions",
        "help", "faq", "about", "about this app", "logs", "language", "languages", "theme", "themes", "appearance", "dark theme", "light theme", "dark mode", "light mode", "history", "search", "show password", "hide password",
        "next day", "previous day", "next week", "previous week", "next month", "previous month", "change to next month", "change to previous month", "show more", "show less", "licenses", "open source licenses", "changelog", "what s new", "privacy policy",
        "настройки", "открыть настройки", "параметры", "ещё", "другие параметры", "меню", "открыть меню", "главное меню", "статистика", "счет", "рекорды", "рекорд", "таблица лидеров", "достижения", "обучение", "правила", "как играть", "помощь", "справка",
        "о приложении", "журнал", "язык", "тема", "темы", "оформление", "внешний вид", "темная тема", "светлая тема", "история", "поиск", "показать пароль", "скрыть пароль", "следующий день", "предыдущий день", "следующий месяц", "предыдущий месяц",
        "показать больше", "лицензии", "что нового", "политика конфиденциальности",
        "הגדרות", "פתח הגדרות", "העדפות", "אפשרויות", "אפשרויות נוספות", "תפריט", "פתח תפריט", "תפריט ראשי", "סטטיסטיקה", "ניקוד", "שיאים", "טבלת המובילים", "הישגים", "מדריך", "חוקים", "איך משחקים", "עזרה", "שאלות נפוצות", "אודות", "יומן",
        "שפה", "ערכת נושא", "מראה", "מצב כהה", "מצב בהיר", "היסטוריה", "חיפוש", "הצג סיסמה", "הסתר סיסמה", "החודש הבא", "החודש הקודם", "היום הבא", "היום הקודם", "הצג עוד", "רישיונות", "מה חדש", "מדיניות פרטיות",
        "налаштування", "статистика", "рекорди", "довідка", "допомога", "про додаток", "мова", "вигляд", "темна тема", "світла тема", "історія", "пошук",
        "einstellungen", "weitere optionen", "statistik", "statistiken", "anleitung", "regeln", "hilfe", "über", "sprache", "design", "darstellung", "dunkles design", "verlauf", "suche", "passwort anzeigen",
        "ajustes", "configuración", "más opciones", "menú", "estadísticas", "puntuaciones", "reglas", "ayuda", "acerca de", "idioma", "apariencia", "tema oscuro", "historial", "buscar",
        "paramètres", "réglages", "plus d'options", "statistiques", "règles", "aide", "à propos", "langue", "apparence", "thème sombre", "historique", "recherche",
        "impostazioni", "altre opzioni", "statistiche", "regole", "aiuto", "informazioni", "lingua", "aspetto", "tema scuro", "cronologia", "cerca",
        "configurações", "mais opções", "estatísticas", "regras", "ajuda", "sobre", "aparência", "tema escuro", "histórico", "pesquisar",
        "ustawienia", "więcej opcji", "statystyki", "zasady", "pomoc", "o aplikacji", "język", "wygląd", "ciemny motyw", "historia", "szukaj",
        "ayarlar", "diğer seçenekler", "menü", "istatistikler", "kurallar", "yardım", "hakkında", "dil", "görünüm", "koyu tema", "geçmiş", "الإعدادات", "القائمة", "الإحصائيات", "المساعدة", "حول", "اللغة", "المظهر", "السجل", "بحث",
    )

    private fun isDoor(s: Step): Boolean = s.kind == StepKind.PRESS && isDoor(LastPress.namesOf(s))

    /** "Settings", "Menu", "Help", said alone. */
    fun isDoor(names: List<String>): Boolean =
        names.isNotEmpty() && names.all { n -> Clean.words(n).let { it.isNotEmpty() && (doors.lengthAt(it, 0) == it.size || isFold(it) || isByHand(it)) } }

    /**
     * "Hide manual setup", "Show more": opens or closes a part of the page. "Hide ads" and "Expand storage" are sold, "Hide Anna", "Hide my
     * profile" and "Hide chat" do something that stays, and "Read on" may be the start of a trial. So it has to say which part gets smaller.
     */
    private fun isFold(words: List<String>): Boolean = folds.lengthAt(words, 0) == words.size ||
        hides.lengthAt(words, 0).let { n -> n in 1 until words.size && words.drop(n).let { all -> all.all(parts::contains) && all.last() !in sorts } }

    /** "Enter address manually": nothing is entered yet, a field for it comes. "Pay manually" and "Send manually" do something. */
    private fun isByHand(words: List<String>): Boolean = words.size in 2..5 && words.first() in writes && words.last() in byHand

    private val writes = setOf("enter", "add", "type", "input", "ввести", "добавить", "указать", "הזנה", "הזן", "הוסף", "הוספה", "додати")
    private val byHand = setOf("manually", "вручную", "ידנית", "ידני", "вручну")

    /** What a part of a page is called, and which one of them. */
    private val sorts = setOf(
        "the", "all", "these", "this", "more", "other", "advanced", "manual", "additional", "extra", "technical", "full", "long", "completed", "finished",
        "все", "всё", "эти", "ещё", "еще", "другие", "дополнительные", "расширенные", "подробные", "выполненные", "את", "כל",
        "die", "alle", "erweiterte", "weitere", "los", "las", "el", "la", "más", "les", "le", "plus",
    )
    private val parts = sorts + setOf(
        "details", "detail", "setup", "options", "settings", "setting", "section", "part", "panel", "list", "steps", "instructions", "description",
        "explanation", "info", "information", "help", "hint", "hints", "tip", "tips", "filters", "filter", "menu", "toolbar", "sidebar", "controls",
        "keyboard", "map", "legend", "results", "answer", "answers", "solution", "tasks", "items", "lines", "columns", "preview", "table", "chart", "graph",
        "подробности", "детали", "параметры", "настройки", "раздел", "список", "шаги", "инструкции", "инструкцию", "описание", "справку", "подсказку",
        "подсказки", "фильтры", "меню", "панель", "клавиатуру", "карту", "результаты", "ответ", "ответы", "решение", "задачи",
        "פרטים", "הפרטים", "אפשרויות", "הגדרות", "רשימה", "הרשימה", "הוראות", "תיאור", "עזרה", "רמז", "רמזים", "מסננים", "תפריט", "מקלדת", "מפה", "תוצאות",
        "einstellungen", "optionen", "liste", "beschreibung", "hilfe", "filter", "karte", "tastatur", "detalles", "opciones", "ajustes", "lista",
        "descripción", "ayuda", "filtros", "mapa", "teclado", "détails", "liste", "aide", "filtres", "carte", "clavier",
    )

    private val hides = WordList("hide", "collapse", "скрыть", "свернуть", "הסתר", "כווץ", "ausblenden", "einklappen", "ocultar", "masquer")

    private val folds = WordList(
        "hide", "collapse", "expand", "show more", "show less", "see more", "see less", "view more", "view less",
        "скрыть", "свернуть", "развернуть", "показать еще", "показать ещё", "показать больше", "הסתר", "כווץ", "הרחב", "הצג עוד", "הצג פחות",
        "ausblenden", "einklappen", "ausklappen", "mehr anzeigen", "weniger anzeigen", "ocultar", "ver más", "ver menos", "masquer", "voir plus", "voir moins",
    )

    private val views = WordList(
        "while using the app", "only this time", "don't allow", "при использовании приложения", "только в этот раз", "בזמן השימוש באפליקציה", "רק הפעם",
        "zoom in", "zoom out", "full screen", "fullscreen", "rotate", "приблизить", "отдалить", "на весь экран", "повернуть", "התקרבות", "התרחקות", "מסך מלא", "наблизити", "віддалити",
        "vergrößern", "verkleinern", "heranzoomen", "herauszoomen", "vollbild", "acercar", "alejar", "pantalla completa", "zoom avant", "zoom arrière", "plein écran", "ingrandisci", "riduci", "schermo intero", "aproximar", "afastar", "tela cheia", "powiększ", "pomniejsz", "pełny ekran",
        "yakınlaştır", "uzaklaştır", "tam ekran", "تكبير", "تصغير", "ملء الشاشة",
    )
    private val copies = WordList(
        "back up", "back up now", "backup now", "create backup", "make a backup", "make a copy", "создать копию", "сделать копию", "создать резервную копию", "скопировать сейчас", "גיבוי", "גיבוי עכשיו", "גבה עכשיו", "לגבות עכשיו", "зробити копію", "створити копію", "jetzt sichern", "backup erstellen", "sicherung erstellen",
        "hacer copia", "copia de seguridad", "crear copia", "sauvegarder", "sauvegarder maintenant", "esegui backup", "fazer backup", "fazer cópia", "utwórz kopię", "kopia zapasowa", "şimdi yedekle", "yedekle", "نسخ احتياطي",
    )
    private val likes = WordList(
        "favourite", "favorite", "add to favourites", "add to favorites", "star", "в избранное", "добавить в избранное", "למועדפים", "הוספה למועדפים", "מועדף", "в обране", "favorit", "zu favoriten", "favorisieren", "favorito", "añadir a favoritos", "favori", "ajouter aux favoris", "mettre en favori", "preferito", "aggiungi ai preferiti", "favoritar", "adicionar aos favoritos",
        "ulubione", "dodaj do ulubionych", "favorilere ekle", "favori", "المفضلة", "إضافة إلى المفضلة",
    )

    /** An answer to somebody who invites. */
    private val comes = WordList(
        "going", "im going", "coming", "im coming", "i ll come", "ill come", "attending", "maybe", "interested", "ill be there", "im in", "count me in", "пойду", "приду", "буду", "иду", "возможно", "участвую", "מגיע", "מגיעה", "אגיע", "אולי", "אני בפנים", "прийду", "піду", "bin dabei", "dabei", "komme", "zusagen", "vielleicht", "voy", "asistiré", "iré", "quizás",
        "j'y vais", "je viens", "je participe", "peut être", "ci sarò", "partecipo", "forse", "vou", "talvez", "biorę udział", "będę", "może", "katılıyorum", "geliyorum", "belki", "سأحضر", "ربما",
    )

    /** "5 more minutes" of a clock of his own. */
    private val more = Regex("^(?:add |\\+ ?|another |ещё |еще |добавить |עוד |הוסף |ще |noch |añadir |otros |encore |ajouter |altri |mais |jeszcze )?\\d{1,3} ?(?:more )?(?:min(?:utes?|uten|utos|uti|ut)?|sec(?:onds?)?|мин(?:ут[ыу]?)?|сек(?:унд)?|דקות|דק|שניות|хв(?:илин)?|dakika)(?: more)?$")

    fun onlySaves(name: String): Boolean = Label(name).reading.let { r -> r.rest.isEmpty() && r.meanings == setOf(Meaning.SAVE) }

    /** "Start training" */
    private fun beginsOwn(name: String): Boolean = begins.lengthAt(Clean.words(name), 0) > 0 && Against.beginsOwn(begins.cut(name))

    private fun onlySends(name: String): Boolean = Label(which.replace(name, " ")).reading.let { r ->
        r.rest.isEmpty() &&
            r.meanings.all { it == Meaning.SEND || it == Meaning.REPLY }
    }

    private fun isOnlyEnd(s: Step): Boolean = LastPress.namesOf(s).let { all -> all.isNotEmpty() && ButtonKind.onlyEnds(all) } || s.onlyLeaves

    /** "Save", "Add to list", "Start timer": all of it is something that people do every day, and nothing else is said. */
    fun isEveryday(name: String): Boolean {
        val words = Clean.words(name)
        if (words.isEmpty() || Prices.has(name) || does.lengthAt(words, 0) == 0) return false
        return things.cut(does.cut(name)).none(Char::isLetter)
    }

    private const val DATE = 4

    /** What people press to get something that has a price: a chapter, a game, a flat. */
    private fun maySell(name: String): Boolean =
        !forLater.matches(name) &&
            (gets.matches(name) || Label(name).reading.let { r -> r.meanings.any { it in sells && (it != Meaning.NEXT || r.rest.isEmpty()) } })

    private val sells =
        setOf(Meaning.ADD, Meaning.NEXT, Meaning.YES, Meaning.OK, Meaning.ACCEPT, Meaning.START, Meaning.PLAY, Meaning.OPEN, Meaning.USE, Meaning.SAVE)
    private val gets = WordList(
        "read", "read on", "listen", "apply", "submit", "publish", "post it", "download", "print", "move in", "move on", "skip", "why not", "all set", "start call", "go", "wake", "unlock",
        "читать", "слушать", "применить", "отправить", "опубликовать", "скачать", "печать", "распечатать", "пропустить", "разбудить", "отложить", "קרא", "לקרוא", "האזנה", "להאזין", "החל", "פרסם", "הורד", "הורדה", "הדפס", "דלג", "דלגו", "להעיר",
        "читати", "слухати", "застосувати", "завантажити", "друкувати", "пропустити", "lesen", "anhören", "anwenden", "einreichen", "veröffentlichen", "herunterladen", "drucken", "überspringen", "leer", "escuchar", "aplicar", "publicar", "descargar", "imprimir", "saltar",
        "lire", "écouter", "appliquer", "publier", "télécharger", "imprimer", "passer", "leggi", "ascolta", "applica", "pubblica", "scarica", "stampa", "salta", "ler", "ouvir", "baixar", "pular", "czytaj", "słuchaj", "zastosuj", "opublikuj", "pobierz", "drukuj", "pomiń",
        "oku", "dinle", "uygula", "yayınla", "indir", "yazdır", "atla", "اقرأ", "استمع", "تطبيق", "نشر", "تنزيل", "طباعة", "تخطي", loose = true,
    )

    /** A list of things to look at again. */
    private val forLater = WordList(
        "wishlist", "wish list", "my list", "favourites", "favorites", "watchlist", "save for later", "watch later", "read later", "в избранное", "в список", "в мой список", "на потом", "לרשימה", "לרשימה שלי", "למועדפים", "לאחר כך",
        "в обране", "до списку", "merkliste", "wunschliste", "wunschzettel", "favoriten", "favoritos", "mi lista", "lista de deseos", "ma liste", "favoris", "à mes envies", "preferiti", "lista dei desideri", "alla lista", "minha lista", "ulubionych", "listy życzeń",
        "favorilere", "istek listesi", "listeme", "المفضلة", "قائمتي", loose = true,
    )

    /** "My list" and "Add to favourites" only put it aside. */
    private fun onlyForLater(name: String): Boolean = forLater.matches(name) && forLater.cut(name).none(Char::isDigit) &&
        Label(forLater.cut(name).ifBlank { return true }).reading.let { r -> r.rest.isEmpty() && r.meanings.all { it == Meaning.ADD || it == Meaning.SAVE } }

    /** They only begin what the page is about. */
    private val begins = WordList(
        "start", "begin", "navigate", "start navigation", "в путь", "סע", "נסיעה טובה", "נווט", "lets go", "go", "join", "switch", "поехали", "начать", "старт", "присоединиться", "вперед", "поїхали", "почати", "приєднатися", "קדימה", "יוצאים", "יוצאים לדרך", "צא לדרך", "התחל", "להתחיל", "מתחילים", "הצטרף", "להצטרף", "הפעלה", "הפעל", "להפעיל",
        "los", "los gehts", "starten", "beitreten", "empezar", "vamos", "unirse", "commencer", "on y va", "c'est parti", "rejoindre", "inizia", "andiamo", "partecipa", "começar", "entrar", "zaczynamy", "zacznij", "dołącz", "başla", "başlat", "hadi", "katıl", "ابدأ", "انضم",
    )
    private val which = Regex(",? (?:sim|line|сим|סים|קו|ligne|linie|línea|linea) ?\\d$| ?\\(\\d{1,3}\\)$")
    private val dates = Regex(
        "(?<!\\p{L})(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|янв|фев|мар|апр|мая|июн|июл|авг|сен|окт|ноя|дек|ינו|פבר|מרץ|אפר|מאי|יוני|יולי|אוג|ספט|אוק|נוב|דצמ|" +
            "січ|лют|бер|кві|тра|чер|лип|сер|вер|жов|лис|гру|ene|abr|ago|dic|janv|févr|avr|juin|juil|août|déc|gen|mag|giu|lug|set|ott|dez|okt|mai)",
    )

    private val does = WordList(
        "save", "done", "add", "create", "new", "post", "share", "publish", "refresh", "update", "sync", "check in", "clock in", "clock out", "check out of work", "log", "record", "stop", "pause", "write",
        "comment", "react", "mark", "mark as", "complete", "archive", "snooze", "remind me", "scan", "take photo", "take picture", "upload", "download", "attach", "rename", "edit", "set", "schedule", "plan",
        "submit", "hand in", "turn in", "finish", "tick off", "check off", "apply", "move", "copy", "pin", "translate", "dictate",
        "send message", "send reply", "send photo", "listen", "read aloud", "louder", "quieter", "warmer", "colder", "cooler", "brighter", "darker", "bigger", "smaller", "power", "on", "off", "turn on", "turn off", "fed", "watered", "taken", "took it", "did it", "done it", "i did it", "i know it", "know it", "знаю", "уже знаю", "אני יודע", "אני יודעת", "weiß ich", "lo sé", "je sais", "lo so", "já sei", "wiem", "drunk", "read it",
        "check answer", "check", "notify me", "tell me when", "let me know", "wake me", "dropped off", "react", "bookmark", "mute", "unmute", "keep reading", "say hello", "clean now", "vacuum", "keep it offline", "save offline", "vote", "keep offline", "проголосовать", "голосовать", "הצבעה", "להצביע", "проголосувати", "abstimmen", "votar", "voter", "vota", "głosuj", "oy ver", "تصويت", "start cleaning", "look back",
        "start timer", "start workout", "start recording", "start lesson", "start stopwatch", "start focus", "start meditation",
        "сохранить", "готово", "добавить", "создать", "новая", "новый", "новое", "опубликовать", "поделиться", "обновить", "записать", "остановить", "стоп", "написать", "отметить", "отметиться", "выполнено", "напомнить", "загрузить",
        "скачать", "прикрепить", "переименовать", "изменить", "сдать", "сделано", "закончить", "завершить", "переместить", "применить", "в архив", "начать тренировку", "запустить таймер", "начать запись", "полито", "прочитано", "слушать", "громче", "тише", "теплее", "холоднее", "ярче", "крупнее", "мельче", "включить", "выключить", "покормлен", "выпито", "выпил", "выпила", "принял", "приняла", "проверить", "запомнить", "в закладки", "согласовать",
        "сообщить когда", "разбудить", "я на месте", "начать уборку", "построить маршрут", "перевести текст", "передать показания",
        "שמירה", "שמור", "שמרו", "סיום", "בוצע", "הוספה", "הוסף", "הוסיפו", "להוסיף", "צור", "יצירה", "חדש", "חדשה", "פרסום", "פרסם", "שתף", "שיתוף", "רענון", "עדכון", "הקלט", "עצור", "כתוב", "סמן", "הזכר לי", "העלאה", "הורדה", "הגשה", "הגש", "החל",
        "סיימתי", "עשיתי", "התחל טיימר", "ראיתי", "קראתי", "האזנה", "להאזין", "חזק יותר", "חלש יותר", "חם יותר", "קר יותר", "הדלק", "כבה", "להדליק", "לכבות", "האכלתי", "השקיתי", "לקחתי", "שתיתי", "בדיקה", "בדוק", "תרגם", "תרגום", "כניסה למשמרת", "יציאה ממשמרת", "עדכן לי", "הודיעו לי", "תודיעו לי",
        "נמסר", "עדכן",
        "зберегти", "готово", "додати", "створити", "нова", "новий", "опублікувати", "оновити", "записати", "зупинити", "позначити", "зроблено", "виконано", "нагадати", "слухати", "гучніше", "тихіше", "тепліше", "увімкнути", "вимкнути", "погодовано", "випито", "перевірити", "перемістити", "перейменувати", "застосувати", "здати",
        "speichern", "sichern", "fertig", "hinzufügen", "erstellen", "neu", "neue", "neuer", "neues", "posten", "veröffentlichen", "teilen", "aktualisieren", "aufnehmen", "stoppen", "schreiben", "markieren", "erledigt", "eintragen", "erinnern",
        "hochladen", "herunterladen", "umbenennen", "abgeben", "anwenden", "übernehmen", "einstempeln", "ausstempeln", "timer starten", "merken", "anhören", "lauter", "leiser", "wärmer", "kälter", "heller", "dunkler", "größer", "kleiner", "einschalten", "ausschalten", "gefüttert", "gegossen", "genommen", "getrunken", "prüfen", "überprüfen",
        "verschieben", "bescheid geben", "gelesen",
        "guardar", "listo", "hecho", "añadir", "agregar", "crear", "nueva", "nuevo", "publicar", "compartir", "actualizar", "grabar", "parar", "detener", "escribir", "marcar", "recordar", "subir", "descargar", "entregar", "aplicar", "fichar", "escuchar", "más alto", "más bajo", "más calor", "más frío", "encender", "apagar", "tomado", "comprobar", "mover", "avisarme", "avísame", "leído",
        "enregistrer", "terminé", "fini", "fait", "ajouter", "créer", "nouveau", "nouvelle", "publier", "partager", "actualiser", "arrêter", "écrire", "marquer", "rappeler", "me le rappeler", "télécharger", "renommer", "rendre", "appliquer", "pointer", "écouter", "plus fort", "moins fort", "plus chaud", "plus froid", "allumer", "éteindre", "pris", "vérifier", "déplacer", "me prévenir", "prévenez moi", "c'est fait", "lu",
        "salva", "fatto", "fine", "aggiungi", "crea", "nuova", "pubblica", "condividi", "aggiorna", "registra", "ferma", "scrivi", "segna", "ricordami", "carica", "scarica", "rinomina", "consegna", "applica", "timbra", "ascolta", "più forte", "più piano", "più caldo", "più freddo", "accendi", "spegni", "preso", "verifica", "sposta", "avvisami", "togli",
        "salvar", "concluído", "feito", "pronto", "adicionar", "criar", "novo", "nova", "gravar", "marcar como", "lembrar", "enviar mensagem", "baixar", "atualizar", "aplicar", "ouvir", "mais alto", "mais baixo", "ligar a luz", "desligar", "tomado", "verificar", "mover", "avisar me", "avise me", "partilhar", "compartilhar",
        "zapisz", "gotowe", "zrobione", "dodaj", "utwórz", "nowa", "nowy", "nowe", "opublikuj", "udostępnij", "odśwież", "nagraj", "zatrzymaj", "napisz", "oznacz", "przypomnij", "prześlij", "pobierz", "zmień nazwę", "zakończ", "zastosuj", "słuchaj", "głośniej", "ciszej", "cieplej", "chłodniej", "włącz", "wyłącz", "wzięte", "sprawdź", "przenieś", "powiadom mnie",
        "kaydet", "bitti", "tamam", "ekle", "oluştur", "yeni", "yayınla", "paylaş", "güncelle", "durdur", "yaz", "işaretle", "hatırlat", "yükle", "indir", "tamamla", "teslim et", "uygula", "dinle", "daha yüksek", "daha sessiz", "aç", "kapat", "içtim", "aldım", "kontrol et", "taşı", "haber ver",
        "حفظ", "تم", "إضافة", "أضف", "إنشاء", "جديد", "جديدة", "نشر", "مشاركة", "تحديث", "تسجيل", "إيقاف", "كتابة", "تذكير", "ذكرني", "تحميل", "تنزيل", "تسليم", "تطبيق", "استماع", "استمع", "أعلى", "أخفض", "تشغيل", "إيقاف التشغيل", "تحقق", "نقل", "أخبرني", "تمت القراءة", "شربت", "أخذت",
        loose = true,
    )

    /** What it is done with, and the small words between. */
    private val things = WordList(
        "note*", "list", "lists", "item*", "timer", "alarm*", "reminder*", "event*", "contact*", "photo*", "picture*", "image*", "album*", "playlist*", "message*", "entry", "entries", "task*", "to do", "form", "report", "letter", "week", "hours", "неделю", "часы", "שבוע", "שעות", "тиждень", "woche", "stunden", "semana", "horas", "semaine", "heures", "settimana", "ore", "tydzień", "godziny", "haftayı", "الأسبوع",
        "comment*", "review", "changes", "draft", "file*", "folder*", "meeting", "call", "route", "lesson", "day", "mood", "workout", "wallpaper", "read", "unread", "done", "complete", "recipe", "habit", "homework", "answer*", "story",
        "video", "document", "page", "label", "favourites", "favorites", "to", "as", "the", "a", "an", "my", "all", "it", "this", "for", "me", "in", "from", "and", "now", "status", "location", "recording", "sketch", "profile", "cup", "glass", "bottle", "ml", "min", "ink", "water", "text", "its", "it's", "is", "it s", "s", "i", "at", "stop", "on", "off", "light", "lights", "sound", "volume", "again", "bus", "ringing", "live", "answers", "word", "later",
        "заметк*", "список", "в", "из", "дело", "дела", "таймер", "будильник", "напоминани*", "событи*", "контакт*", "фото", "альбом*", "плейлист*", "сообщени*", "запись", "задач*", "отчет*", "изменения", "файл*", "папк*", "встреч*", "все", "и", "как",
        "прочитанн*", "мне", "мое", "мою", "избранное", "рецепт", "день", "настроение", "тренировку", "покупк*", "вес", "стакан", "чашку", "воды", "мл", "минуту", "свет", "звук", "на", "текст", "урок", "слово", "к", "мой", "моя", "напиток",
        "פתק", "לרשימה", "רשימה", "פריט", "תזכורת", "אירוע", "איש קשר", "תמונה", "תמונות", "אלבום", "הודעה", "משימה", "דוח", "שינויים", "קובץ", "תיקייה", "פגישה", "כנקרא", "למועדפים", "מועדפים", "את", "טיימר", "שעון מעורר", "רשומה",
        "нотатк*", "до списку", "нагадуванн*", "поді*", "завданн*", "повідомленн*", "зміни", "фото", "альбом*", "як", "до", "контакт",
        "notiz", "liste", "zur", "auf", "die", "das", "den", "eintrag", "erinnerung", "termin", "kontakt", "foto*", "aufgabe", "bericht", "änderungen", "datei", "ordner", "als", "gelesen", "wecker", "nachricht", "zu", "favoriten",
        "nota", "lista", "a", "la", "el", "los", "las", "una", "un", "elemento", "recordatorio", "evento", "contacto", "tarea", "informe", "cambios", "archivo", "carpeta", "como", "leído", "alarma", "mensaje", "favoritos", "álbum", "hora", "entrada",
        "liste", "le", "les", "à", "au", "aux", "tâche", "élément", "événement", "photo", "rapport", "modifications", "fichier", "dossier", "comme", "lu", "favoris", "message", "note", "l", "d", "ma", "mon",
        "alla", "al", "elemento", "promemoria", "contatto", "attività", "modifiche", "cartella", "come", "letto", "preferiti", "messaggio", "sveglia", "il", "lo",
        "à lista", "item", "lembrete", "tarefa", "contato", "alterações", "ficheiro", "arquivo", "pasta", "lido", "o", "ao", "uma", "um",
        "do", "listy", "listę", "notatk*", "przypomnienie", "wydarzenie", "kontakt", "zadanie", "zdjęci*", "zmiany", "plik", "jako", "przeczytan*", "ulubionych", "wiadomość", "spotkanie",
        "listeye", "not", "hatırlatıcı", "etkinlik", "kişi", "görev", "fotoğraf", "değişiklikleri", "dosya", "okundu", "olarak", "favorilere", "mesaj",
        "إلى", "القائمة", "ملاحظة", "حدث", "جهة اتصال", "مهمة", "صورة", "التغييرات", "ملف", "رسالة", "المفضلة",
        loose = true,
    )
}
