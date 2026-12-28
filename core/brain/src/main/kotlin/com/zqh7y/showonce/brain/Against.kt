package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role

/**
 * What a page says that speaks against calling one of its buttons harmless: something is brought to him, something is lost, or it is
 * about one of many things that stand somewhere and are lent. No app is so calm that this wouldn't count.
 */
internal object Against {
    /** Something is brought to him, is lost for good, or is lent to him here. */
    fun isOn(look: Look): Boolean = lines(look).let { all ->
        val isWay = all.any { way.containsMatchIn(it) }
        all.any { l -> plan.containsMatchIn(l) || post.containsMatchIn(l) || comes.any { it.containsMatchIn(l) } || !isWay && address.containsMatchIn(l) || loses(l) || isLent(l) }
    }

    /** "They can't be restored", "You can join again only in a year", "Non-refundable" */
    fun loses(line: String): Boolean = lost.any { it.containsMatchIn(line) }

    /** "Zone 4021", "Locker 22", "KT19 OPL": one of many that somebody rents out. "Lesson 4" and "Set 2" only count what he does. */
    private fun isLent(line: String): Boolean =
        numbered.matches(line) && !counted.matches(line) || plate.any { it.containsMatchIn(line) } || lent.matches(line)

    /**
     * "Leave group", "Cancel booking", "Empty bin", and a bare "Cancel" where the page speaks of a booking. What only leaves a page, a
     * search or a choice isn't meant. Beside another button "Cancel" leaves the question alone, unless the other one says "Stay".
     */
    fun ends(look: Look, node: Int): Boolean {
        val names = look.namesOf(node).map(Clean::text).filter { it.isNotEmpty() }
        if (names.isEmpty() || look.screen.nodes[node].role == Role.TAB) return false
        // A driver goes on the line, and in Russian he "leaves" for it.
        if (names.all { n -> Label(n).reading.meanings.let { it.isNotEmpty() && it.all(online::contains) } }) return false
        if (names.any { n -> empties.lengthAt(Clean.words(n), 0) > 0 }) return true
        val leaving = names.filter { n -> leaves.lengthAt(Clean.words(n), 0) > 0 }.ifEmpty { return false }
        val rest = leaving.map { n -> small.cut(leaves.cut(n)).trim() }.filter { r -> r.any(Char::isLetter) }
        // A lesson is left like a page. One that is cancelled was agreed with somebody.
        if (leaving.any { n -> cancels.lengthAt(Clean.words(n), 0) > 0 } && rest.any(agreed::matches)) return true
        if (rest.isNotEmpty()) return rest.any { mine.matches(it) || !onScreen.matches(it) && !leaving.all { n -> closes.lengthAt(Clean.words(n), 0) > 0 } }
        val s = look.screen
        val own = s.nodes[node].window
        val others = s.nodes.indices.filter { i ->
            i != node && s.nodes[i].window == own && s.nodes[i].clickable && look.visible(i) && s.nodes[i].role == Role.BUTTON && s.nodes[i].text.usable() != null
        }.flatMap { look.namesOf(it).map(Clean::text) }
        val isOut = leaving.all { closes.matches(it) || cancels.matches(it) } && others.any { !WayOut.isOne(it) && !small.cut(it).none(Char::isLetter) }
        return !isOut && lines(look, own).any { mine.matches(it) || loses(it) }
    }

    /** "Exit full screen", "Leave the lesson" */
    fun onlyLeaves(look: Look, node: Int): Boolean {
        val names = look.namesOf(node).map(Clean::text).filter { it.isNotEmpty() }
        return names.isNotEmpty() && names.all { n ->
            leaves.lengthAt(Clean.words(n), 0) > 0 && !(cancels.lengthAt(Clean.words(n), 0) > 0 && agreed.matches(n)) && small.cut(leaves.cut(n)).let { r -> r.any(Char::isLetter) && onScreen.cut(r).none(Char::isLetterOrDigit) && !mine.matches(r) }
        }
    }

    /** "Page 12", "Song 214" */
    fun isWhich(name: String): Boolean = Clean.words(name).size == 2 && counted.matches(name)

    /** "Choose a contact": a row with a number of somebody is chosen there, and nobody is called. */
    fun isPickingSomebody(look: Look, node: Int): Boolean {
        val said = (sequenceOf(node) + look.screen.below(node)).mapNotNull { look.screen.nodes[it].text.usable() }.map(Clean::text).toList()
        return said.any { phone.containsMatchIn(it) } && said.any { it.none(Char::isDigit) } && said.none(Prices::has) &&
            lines(look).any { l -> picks.lengthAt(Clean.words(l), 0) > 0 && somebody.matches(l) }
    }

    private val phone = Regex("(?<!\\d)(?:\\+\\d{1,3}[ -]?)?\\(?\\d{2,4}\\)?[ -]\\d{3}[ -]?\\d{2}[ -]?\\d{2}(?!\\d)")
    private val picks = WordList("choose", "select", "pick", "add", "выберите", "выбор", "выбрать", "добавить", "בחר", "בחרו", "בחירת", "לבחור", "הוספת", "виберіть", "wählen", "auswählen", "elige", "elegir", "seleccionar", "choisir", "choisissez", "scegli", "seleziona", "escolher", "selecionar", "wybierz", "seç")
    private val somebody = WordList("contact*", "person", "people", "friend*", "member*", "контакт*", "человек*", "друг*", "друз*", "участник*", "איש קשר", "אנשי קשר", "אנשים", "חבר", "חברים", "kontakt*", "person*", "contacto*", "persona*", "amig*", "personne*", "ami*", "contatt*", "contato*", "osob*", "kişi*", loose = true)

    /** "Start training", "Begin the run" */
    fun beginsOwn(rest: String): Boolean = rest.any(Char::isLetter) && small.cut(moves.cut(rest)).none(Char::isLetterOrDigit)

    /** A thumb, beside a heart. A heart alone may be bought. */
    fun isReaction(look: Look, node: Int): Boolean {
        fun isOne(i: Int) = look.namesOf(i).map { Clean.words(Clean.text(it)) }.let { all -> all.isNotEmpty() && all.all { reacts.lengthAt(it, 0) == it.size } }
        val nodes = look.screen.nodes
        val isSheet = nodes[node].text.usable() == null && nodes[node].role != Role.GROUP && lines(look, nodes[node].window).any(sheets::matches)
        val isAnswer = nodes.indices.any { nodes[it].editable && look.visible(it) && look.face(it).hint?.let(Clean::text)?.let { h -> h in message || h in answers } == true }
        return isSheet || isAnswer && isOne(node) || isOne(node) && nodes.indices.any { it != node && nodes[it].clickable && nodes[it].window == nodes[node].window && look.visible(it) && isOne(it) }
    }

    /** Small pictures below a message. */
    private val reacts = WordList(
        "thumbs up", "thumbs down", "heart", "love", "laughing", "laugh", "haha", "wow", "sad", "clap", "applause", "party", "fire", "smile", "like", "палец вверх", "сердце", "сердечко", "смех", "аплодисменты", "огонь", "улыбка", "класс", "אגודל למעלה", "לב", "צחוק", "מחיאות כפיים", "אש", "חיוך",
        "палець вгору", "серце", "сміх", "daumen hoch", "herz", "lachen", "applaus", "pulgar arriba", "corazón", "risa", "aplauso", "pouce en l'air", "pouce levé", "cœur", "coeur", "rire", "applaudissements", "pollice in su", "cuore", "risata", "applauso", "polegar para cima", "coração", "aplausos", "kciuk w górę", "serce", "śmiech", "brawa",
        "beğen", "kalp", "gülme", "alkış", "إعجاب", "قلب", "ضحك", "تصفيق",
    )

    private val answers = setOf("answer", "reply", "ответ", "ответить", "תשובה", "השב", "відповідь", "antwort", "antworten", "respuesta", "responder", "répondre", "réponse", "risposta", "rispondi", "odpowiedz", "yanıt")
    private val sheets = WordList("stickers", "reactions", "emoji", "gifs", "стикеры", "реакции", "смайлы", "סטיקרים", "מדבקות", "стікери", "реакції", "sticker", "reaktionen", "pegatinas", "reacciones", "autocollants", "réactions", "adesivi", "reazioni", "figurinhas", "reações", "naklejki", "reakcje", "çıkartmalar", "tepkiler", "ملصقات")

    /** "Finish now 48", "Best move, 5": nothing says what is counted. */
    fun oddNumber(names: List<String>): String? = names.firstNotNullOfOrNull { n ->
        val m = atTheEnd.find(n) ?: return@firstNotNullOfOrNull null
        val before = n.removeRange(m.groups[1]!!.range).trim(' ', '(', ')')
        m.groupValues[1].takeIf { !tells.matches(before) && !counted.containsMatchIn("$before $it") && !Numbers.hasTime(n) && !date.containsMatchIn(n) }
    }

    /** "I'll be there" beside "Can't make it": an answer to somebody who invites. */
    fun mayRefuse(look: Look, node: Int): Boolean = look.screen.nodes.indices.any { i ->
        i != node && look.screen.nodes[i].clickable && look.visible(i) && look.namesOf(i).any { refuses.lengthAt(Clean.words(Clean.text(it)), 0) > 0 }
    }

    private val refuses = WordList(
        "cant", "cannot", "not going", "not coming", "im not", "decline", "не пойду", "не приду", "не смогу", "не иду", "не буду", "לא מגיע", "לא מגיעה", "לא אגיע", "לא יכול", "לא יכולה", "не прийду", "не зможу", "kann nicht", "komme nicht", "nicht dabei", "absagen", "no voy", "no puedo", "no asistiré", "je ne", "non partecipo", "non posso",
        "não vou", "não posso", "nie będę", "nie mogę", "nie idę", "katılmıyorum", "gelemiyorum", "لن أحضر",
    )

    /** He is in a call now: his microphone can be switched off, and he can leave. */
    private fun isInCall(look: Look): Boolean {
        val all = look.screen.nodes.indices.filter { look.screen.nodes[it].clickable && look.visible(it) }.flatMap { i -> look.namesOf(i).flatMap { Label(it).reading.meanings } }
        return (Meaning.MUTE in all || Meaning.UNMUTE in all) && (Meaning.LEAVE in all || Meaning.HANG_UP in all)
    }

    /** The page after the press says so: it is his now, or it is on its way. A letter that tells of an order is longer. */
    fun isTaken(line: String, isEntry: Boolean): Boolean = Clean.words(line).size <= SENTENCE && (taken.matches(line) || isHisNow.containsMatchIn(line) || isEntry && Words.done.matches(line) || PageSigns.charges(line))

    /** "Report absence", "1 photo, add a caption": what goes out is news about him, and nobody has to do anything for it. */
    fun tellsOf(look: Look): Boolean = (
        lines(look) + look.screen.nodes.indices.filter { look.screen.nodes[it].editable && look.visible(it) }.mapNotNull { look.face(it).hint?.let(Clean::text) } +
            look.screen.nodes.indices.filter { look.screen.nodes[it].checkable && look.visible(it) }.flatMap { look.namesOf(it).map(Clean::text) }
        ).any { news.matches(it) || it in message }

    /** A field that says nothing else asks for no question to an expert. */
    private val message = setOf(
        "message", "say something", "write a message", "type a message", "сообщение", "написать сообщение", "הודעה", "כתיבת הודעה", "повідомлення", "nachricht", "nachricht schreiben", "mensaje", "escribe un mensaje", "écrire un message", "messaggio", "scrivi un messaggio", "mensagem", "wiadomość", "napisz wiadomość", "mesaj", "رسالة",
    )

    /** "Send to Ben" over his photos, his place, a file: a letter to somebody, not an order. */
    fun isParcelOfHis(look: Look): Boolean = lines(look).let { all -> all.any(sendsTo::containsMatchIn) && all.any(his::matches) }

    /**
     * The only price of the page stands on another button below, which says itself what it sells, or it is what something would cost without
     * internet. A price above the button, on a row that is chosen or without a name of its own may be what this button takes.
     */
    fun isPricedElsewhere(look: Look, node: Int): Boolean {
        val nodes = look.screen.nodes
        val own = look.pressable(node) ?: node
        val priced = nodes.indices.filter { i -> look.inApp(i) && look.visible(i) && listOfNotNull(nodes[i].text, nodes[i].description).any(Prices::has) }
        if (priced.isEmpty()) return false
        val rows = priced.filterNot { i -> listOfNotNull(nodes[i].text, nodes[i].description).map(Clean::text).all { Words.otherwise.matches(it) || Words.extras.matches(it) } }
            .map { look.pressable(it) ?: return false }.distinct()
        if (rows.isEmpty()) return true
        val row = rows.singleOrNull() ?: return false
        val all = listOf(row) + look.screen.below(row)
        if (row == own || node in all || row in look.screen.below(own) || look.screen.isAbove(row, own)) return false
        if (all.any { nodes[it].checkable || nodes[it].selected || nodes[it].role.hasState }) return false
        return all.flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }.map(Clean::text)
            .any { t -> Clean.words(t).count { w -> w.length > 2 && w.all(Char::isLetter) } >= 2 }
    }

    /**
     * What he typed into the field beside this button stands among the messages now, and the field is empty: this button sends, whatever it is
     * called ("SMS"). Not where a price or bought coins stand around the messages. What a friend writes about money costs nothing.
     */
    fun isSent(before: Look, node: Int, now: Look): Boolean {
        if (!Persons.isChat(before)) return false
        val own = before.screen.nodes[node]
        val field = before.screen.nodes.indices.firstOrNull { i ->
            before.screen.nodes[i].let { it.editable && !it.password && it.window == own.window && it.box.top < own.box.bottom && own.box.top < it.box.bottom } &&
                before.visible(i) && !SentText.isSearch(before, i)
        } ?: return false
        val typed = before.screen.nodes[field].text.usable()?.trim() ?: return false
        if (typed.none(Char::isLetter) || typed == before.screen.nodes[field].hint?.trim() || before.face(field).hint?.let(Words.code::matches) == true) return false
        fun written(l: Look) = l.screen.nodes.indices.count { i -> !l.screen.nodes[i].editable && l.visible(i) && l.screen.nodes[i].text?.trim() == typed }
        if (now.screen.nodes.indices.any { now.screen.nodes[it].editable && now.screen.nodes[it].text?.trim() == typed } || written(now) <= written(before)) return false
        // "Coins 40" became "Coins 30".
        fun counts(l: Look) = lines(l).filter { t -> t.any(Char::isLetter) && !clock.containsMatchIn(t) }.mapNotNull { t -> digits.findAll(t).singleOrNull()?.let { t.replace(digits, "#") to it.value } }
            .mapNotNull { (what, n) -> n.toIntOrNull()?.let { what to it } }.toMap()
        val left = counts(now)
        if (counts(before).any { (what, n) -> left[what]?.let { it < n } == true }) return false
        return before.screen.nodes.indices.none { i ->
            before.inApp(i) && before.visible(i) && i != field && before.rowOf(i) == null &&
                listOfNotNull(before.screen.nodes[i].text, before.screen.nodes[i].description, before.screen.nodes[i].hint).map(Clean::text)
                    .any { Prices.has(it) || Words.counted(it) || Words.mayBeCoins(it) || Words.talk.matches(it) }
        }
    }

    /** "Dark" below "Theme": how something looks. */
    fun isLook(look: Look, node: Int): Boolean {
        val names = look.namesOf(node).map(Clean::text)
        return names.isNotEmpty() && names.all { n -> Clean.words(n).let { shades.lengthAt(it, 0) == it.size } } &&
            look.screen.nodes.indices.filter { look.inApp(it) && look.visible(it) }.mapNotNull { look.screen.nodes[it].text.usable()?.let(Clean::text) }
                .let { all -> all.none { Prices.has(it) || Words.counted(it) } && all.any { Clean.words(it).size <= FEW && appearance.matches(it) } }
    }

    private val digits = Regex("\\d+")
    private val shades = WordList(
        "dark", "light", "black", "white", "automatic", "auto", "system", "system default", "follow system", "same as device", "темный", "темная", "светлый", "светлая", "черный", "черная", "белая", "автоматический", "автоматически", "авто", "системная", "как в системе",
        "כהה", "בהיר", "בהירה", "שחור", "לבן", "אוטומטי", "אוטומטית", "ברירת המחדל של המערכת", "темна", "світла", "чорна", "автоматично", "dunkel", "hell", "schwarz", "automatisch", "oscuro", "claro", "negro", "automático", "sombre", "clair", "noir", "automatique", "scuro", "chiaro", "nero", "automatico",
        "escuro", "ciemny", "jasny", "czarny", "automatyczny", "koyu", "açık", "siyah", "otomatik", "داكن", "فاتح", "تلقائي",
    )
    private val appearance = WordList(
        "theme*", "appearance", "display", "dark mode", "тема", "темы", "тему", "оформление", "внешний вид", "ערכת נושא", "ערכות נושא", "מראה", "תצוגה", "вигляд", "оформлення", "design", "darstellung", "tema*", "apariencia", "thème*", "apparence", "aspetto", "aparência", "motyw*", "wygląd", "görünüm", "المظهر", "السمة", loose = true,
    )

    private val sendsTo = Regex("^(?:send|share) (?:it |this )?(?:to|with)$R|^(?:отправить|поделиться|переслать)(?: с)? |^(?:שליחה|לשלוח|שיתוף) (?:ל|עם)|^(?:senden|teilen) (?:an|mit)$R|^(?:enviar|compartir) (?:a|con)$R|^(?:envoyer|partager) (?:à|avec)$R|^(?:invia|condividi) (?:a|con)$R|^(?:wyślij|udostępnij) ")
    private val his = WordList("photo*", "picture*", "my place", "my location", "where you are", "contact", "file*", "фото*", "геопозиция", "мое место", "контакт", "файл*", "תמונ*", "המיקום שלי", "איש קשר", "קובץ", "foto*", "standort", "kontakt", "datei", "ubicación", "contacto", "archivo", "position", "fichier", "posizione", "contatto", "zdjęci*", "plik")

    private val news = WordList(
        "absence", "absent", "sick", "ill", "illness", "sick leave", "sick note", "caption", "отсутствие", "отсутствии", "болезнь", "болею", "болеет", "заболел", "заболела", "больничный", "подпись к фото", "добавить подпись", "היעדרות", "חולה", "מחלה", "כיתוב",
        "відсутність", "хворію", "хвороба", "підпис", "krank", "krankmeldung", "abwesenheit", "bildunterschrift", "enfermo", "enferma", "ausencia", "pie de foto", "malade", "absence", "légende", "malato", "malata", "malattia", "assenza", "didascalia", "doente", "ausência", "legenda", "chory", "chora", "nieobecność", "podpis",
        "hasta", "hastalık", "devamsızlık", "açıklama ekle", "مريض", "غياب", loose = true,
    )

    /** One of several side by side, and another one of them is chosen now. */
    fun isOneOfTabs(look: Look, node: Int): Boolean {
        val nodes = look.screen.nodes
        if (nodes[node].selected || nodes[node].parent < 0) return false
        return nodes.indices.any { i ->
            i != node && nodes[i].parent == nodes[node].parent && nodes[i].clickable && nodes[i].selected && look.visible(i) && nodes[i].box.top == nodes[node].box.top
        } && look.namesOf(node).none { Prices.has(it) || Words.counted(Clean.text(it)) }
    }

    /** A telephone rings somewhere, or somebody talks already. */
    fun isCalling(look: Look): Boolean = look.screen.nodes.indices.any { i ->
        look.screen.nodes[i].clickable && look.visible(i) && look.namesOf(i).any { n -> Label(n).reading.let { r -> r.rest.isEmpty() && (Meaning.MUTE in r.meanings || Meaning.HANG_UP in r.meanings) } }
    }

    /** A page about something says more than its name and one line. One that thanks him doesn't. "Lounger 14" is one of many and may be his now. */
    fun isAbout(look: Look, name: String): Boolean {
        val nodes = look.screen.nodes
        val said = nodes.indices.count { i -> look.inApp(i) && look.visible(i) && (nodes[i].text.usable()?.let(Clean::text) ?: nodes[i].description.usable()?.takeIf { look.pressable(i) != null }).let { it != null && it != name } }
        return said >= 2 && !(numbered.matches(name) && !counted.matches(name))
    }

    /** "Waiting for you at the desk": a page about a hill or a station speaks to nobody. */
    fun speaksToHim(line: String): Boolean = Clean.words(line).size <= SENTENCE && toHim.matches(line)

    private val toHim = WordList(
        "you", "your", "yours", "вас", "вам", "ваш", "ваша", "ваше", "ваши", "тебя", "тебе", "верните", "לך", "לכם", "אצלך", "אליך", "שלך", "שלכם", "вас", "dich", "dir", "dein", "deine", "euch", "ihnen", "te", "ti", "tu", "tus", "usted", "vous", "votre", "vos", "toi", "ton", "ta",
        "tuo", "tua", "você", "seu", "sua", "ciebie", "twój", "twoja", "sana", "seni", "senin", "sizi", "sizin", "لك", "إليك",
    )

    /** "Soft, 6:00", "Yoga", "GPS ready": his own clock, his own legs. */
    fun isHisOwn(look: Look): Boolean = lines(look).any { l -> clock.matches(l) || Purpose.isCalmWord(l) || moves.matches(l) || Lessons.isPage(l) }

    private val moves = WordList(
        "gps", "bpm", "training", "workout", "exercise*", "run", "тренировк*", "упражнени*", "אימון", "ריצה", "allenamento", "entrenamiento", "entraînement", "treino", "trening", "antrenman", "metronome", "recorder", "white noise", "tuner", "guitar", "pushups", "push ups", "squat*", "plank", "yoga", "pilates", "rowing", "trail", "jog", "jogging", "marathon", "swim", "swimming", "sprint", "warm up", "cool down", "morning flow", "контракции",
        "метроном", "диктофон", "отжимани*", "приседани*", "планка", "йога", "гребля", "тропа", "пробежк*", "плавани*", "разминк*", "настройка гитары", "מטרונום", "מקליט", "שכיבות", "סקוואט", "פלאנק", "יוגה", "חתירה", "שביל", "שחייה", "חימום",
        "віджимання", "присідання", "йога", "стежка", "пробіжка", "metronom", "diktiergerät", "liegestütze", "kniebeugen", "rudern", "wanderweg", "schwimmen", "aufwärmen", "metrónomo", "flexiones", "sentadillas", "remo", "sendero", "carrera", "natación", "métronome", "dictaphone", "pompes", "aviron", "sentier", "footing", "natation",
        "metronomo", "flessioni", "canottaggio", "sentiero", "nuoto", "flexões", "trilha", "natação", "pompki", "przysiady", "szlak", "pływanie", "şınav", "yoga", "patika", "yüzme", "يوغا", loose = true,
    )

    /** Something began that runs by itself: a clock, a way, a player. */
    fun isOnTheWay(look: Look): Boolean = lines(look).any { l -> turns.containsMatchIn(l) || noWay.containsMatchIn(l) } || isInCall(look)

    fun isRunning(look: Look): Boolean = isOnTheWay(look) || lines(look).any(clock::matches) ||
        look.screen.nodes.indices.any { i ->
            look.screen.nodes[i].clickable && look.visible(i) &&
                look.namesOf(i).any { n -> Label(n).reading.let { r -> r.rest.isEmpty() && r.meanings.any { it == Meaning.PAUSE || it == Meaning.STOP } } }
        }

    /** What the page says itself. Rows are about something else, each of them. */
    private fun lines(look: Look, window: Int? = null): List<String> = look.screen.nodes.indices.mapNotNull { i ->
        val n = look.screen.nodes[i]
        if (n.password || n.editable || n.clickable || !look.inApp(i) || !look.visible(i) || look.rowOf(i) != null || look.inAd(i) ||
            window != null && n.window != window || look.screen.upwards(i).drop(1).any { look.screen.nodes[it].clickable }
        ) {
            null
        } else {
            n.text.usable()?.takeIf { it.length <= LONG }?.let(Clean::text)
        }
    }

    private const val LONG = 160
    private const val SENTENCE = 8
    private const val FEW = 4

    private const val L = "(?<!\\p{L})"
    private const val R = "(?!\\p{L})"

    private val comes = listOf(
        Regex("$L(?:ships?|shipped|shipping|deliver(?:y|ed|s|ing)?|dispatch(?:ed|es)?|we'?ll bring|brought to|(?:comes|arrives) (?:to|on|in|by) \\S*(?:\\d|\\p{L}*day|tomorrow|your)|at the door)$R"),
        Regex("$L(?:достав\\p{L}*|привез\\p{L}*|отправим|вышлем|пришлем|приедет к|курьер\\p{L}*)$R"),
        Regex("$L(?:משלוח|המשלוח|נשלח אליך|נשלח אליכם|נביא|יגיע ב|יגיעו ב|מגיע ל|תגיע ב|שליח|השליח)(?:$R|\\S*\\d)"),
        Regex("$L(?:доставимо|привеземо|надішлемо|кур'єр\\p{L}*|lieferung|geliefert|liefern|versand|versendet|zustellung|entrega|envío|enviamos|llega (?:el|en|a)|livr(?:aison|é|ée|ons)|expédi\\p{L}*|arrive (?:le|chez)|consegna|spedi\\p{L}*|envio|entregue|enviaremos|dostaw\\p{L}*|wysyłk\\p{L}*|wyślemy|teslimat|kargo\\p{L}*|gönderi\\p{L}*|توصيل|التوصيل|الشحن|يصل)$R"),
        Regex("^(?:to|кому|куда|אל|an|para|pour|per|do|alıcı): .*\\d"),
    )

    /** "Your plan has 200 GB": what goes beyond that costs more. */
    private val plan = Regex(
        "$L(?:(?:your|current|bigger|larger|next) plan|upgrade\\p{L}*|(?:ваш|текущий|новый) тариф|(?:החבילה|התוכנית|המסלול) שלך|שדרוג|(?:dein|ihr|aktueller) tarif|tu plan|plan actual|votre (?:forfait|offre)|il tuo piano|seu plano|twój plan|paketin|باقتك)$R",
    )
    private val post = Regex(
        "$L(?:postman|by post|posted (?:today|on|tomorrow)|with you (?:on|by|in|tomorrow)|(?:planted|built|done|fitted|mounted|collected) by us|почтальон|почтой|почта привез\\p{L}*|הדוור|בדואר|листоноша|поштою|postbote|per post|cartero|por correo|facteur|par la poste|postino|carteiro|pelos correios|listonosz|pocztą|postacı|ساعي البريد)$R",
    )
    private val address = Regex(
        "$L\\d{1,4}\\p{L}? (?:\\p{L}+ ){1,2}(?:street|st|road|rd|lane|avenue|ave|drive|close|court|way|square|place)$R|$L(?:ул|улица|пр|проспект|переулок|вулиця|вул)\\.? \\p{L}+|" +
            "(?:^|, )\\p{L}[\\p{L} ]{2,20}, ?\\d{1,3}(?:, ?(?:кв|apt|app|דירה).*)?$|$L(?:רחוב|רח') \\p{L}+|\\p{L}{3,}(?:straße|strasse|weg|gasse|platz|allee) \\d|$L(?:calle|rue|via|rua|avenida|avenue|plaza|ulica|ul\\.) \\p{L}+",
    )

    /** On the way to somewhere an address is where he goes. */
    private val way = Regex("\\d ?(?:km|mi|miles?|км|ק\"מ|קמ)$R|$L(?:route|traffic|пробок|маршрут|מסלול|verkehr|ruta|trajet|percorso|trasa|rota)$R")

    private val lost = listOf(
        Regex("(?:can'?t|cannot|can not|can never|won'?t|not be able|no way|never|impossible) .*$L(?:restor\\p{L}*|recover\\p{L}*|undo|undone|(?:get|bring|have) (?:it|them|this|that) back|come back|rejoin|return)$R"),
        Regex("$L(?:again|rejoin|back|another|next)$R.*$L(?:only|not before|not until|earliest) (?:in|after|from|on|next)$R|$L(?:only|not before|not until) (?:in|after|next) (?:a|an|one|\\d+)? ?(?:year|month|week|spring|summer|autumn|winter)s?$R"),
        Regex("non.?refund\\p{L}*|not? refund\\p{L}*|no money back"),
        Regex("$L(?:вернуть|восстанов\\p{L}*|отменить|возврат\\p{L}*)$R.*$L(?:не (?:получ|удас|смож|выйд|предусм)\\p{L}*|нельзя|невозможно)|$L(?:не (?:получ|удас|смож|выйд)\\p{L}*|нельзя|невозможно) .*(?:вернуть|восстанов|отменить|возврат)"),
        Regex("$L(?:снова|опять|обратно|вернуться|вступить|следующ\\p{L}*)$R.*$L(?:только|не раньше)$R|$L(?:только|не раньше,? чем) (?:через|в следующем) (?:год|месяц|недел|\\d)|невозврат\\p{L}*|не возвраща\\p{L}*|без возврата"),
        Regex("$L(?:אי אפשר|לא ניתן|לא יהיה ניתן|לא יהיה אפשר|לא תוכל|לא תוכלו|לא תוכלי|בלתי אפשרי) .*(?:לשחזר|לשחזור|להחזיר|לבטל|לחזור)|$L(?:שוב|לחזור|להצטרף|הבא|הבאה)$R.*$L(?:רק|לא לפני)$R|$L(?:רק|לא לפני) (?:בעוד|אחרי|עוד|תוך) |ללא החזר|לא ניתנ\\S* להחזר|אין החזר"),
        Regex("$L(?:не (?:вдасться|можна|зможе\\p{L}*)|неможливо) .*(?:повернути|віднов|скасувати)|$L(?:знову|наступн\\p{L}*)$R.*$L(?:лише|тільки)$R|не поверта\\p{L}*"),
        Regex("$L(?:nicht|kein\\p{L}*|nie)$R.*$L(?:wiederherst\\p{L}*|rückgängig|zurück\\p{L}*|erstatt\\p{L}*)|$L(?:wieder|erneut|nächst\\p{L}*)$R.*$L(?:erst|nur)$R|$L(?:erst|nur) (?:in|nach) (?:einem|\\d)"),
        Regex("$L(?:no|nunca|imposible)$R.*$L(?:recuper\\p{L}*|restaur\\p{L}*|deshac\\p{L}*|reembols\\p{L}*)|$L(?:sólo|solo) (?:en|dentro de|después de) (?:un|\\d)"),
        Regex("$L(?:pourr\\p{L}*|peu\\p{L}*|impossible|sera|seront|non)$R.*$L(?:pas |de |les |le |la |être )*(?:récupér\\p{L}*|restaur\\p{L}*|rétabli\\p{L}*|rembours\\p{L}*)|$L(?:seulement|que) (?:dans|après) (?:un|\\d)"),
        Regex("$L(?:non|não|nunca|mai)$R.*$L(?:recuper\\p{L}*|ripristin\\p{L}*|restaur\\p{L}*|annullar\\p{L}*|desfaz\\p{L}*|rimbors\\p{L}*|reembols\\p{L}*)|$L(?:solo|só) (?:tra|dopo|daqui a|depois de) (?:un|um|\\d)"),
        Regex("$L(?:nie|niemożliwe)$R.*$L(?:przywróc\\p{L}*|odzysk\\p{L}*|cofn\\p{L}*|zwrot\\p{L}*|zwrac\\p{L}*)|$L(?:dopiero|tylko) (?:za|po) |geri (?:al\\p{L}*maz|getir\\p{L}*mez|yükle\\p{L}*mez)|iade (?:yok|edilmez)|لا يمكن .*(?:استعاد|استرجاع|التراجع)|غير قابل"),
    )

    /** "Locker 22", "Electric car 9" */
    private val numbered = Regex("^(?:\\p{L}+[ -]){1,2}(?:№ ?|no\\.? ?|nr\\.? ?|#)?\\d{1,6}\\p{L}?(?:, .*)?$")
    private val counted = Regex(
        ".*$L(?:days?|weeks?|months?|lessons?|levels?|sets?|rounds?|pages?|chapters?|steps?|parts?|rooms?|channels?|tracks?|holes?|reps?|laps?|stages?|intervals?|exercises?|workouts?|units?|radio|fm|songs?|psalms?|stories|story|puzzles?|" +
            "games?|floors?|tempo|bpm|scenes?|tasks?|questions?|episodes?|seasons?|verses?|rows?|timers?|alarms?|recordings?|notes?|playlists?|class|year|grade|version|goal|set|volume|robots?|lamps?|" +
            "день|дня|недел\\p{L}*|месяц|урок|уровень|подход|раунд|страниц\\p{L}*|глав\\p{L}*|шаг|часть|комната|зал|канал|радио|трек|круг|упражнение|тренировка|песн\\p{L}*|псал\\p{L}*|истори\\p{L}*|задач\\p{L}*|этаж|темп|сцена|вопрос|серия|выпуск|сезон|ряд|таймер|будильник|запись|класс|версия|цель|громкость|" +
            "יום|שבוע|חודש|שיעור|שלב|סט|סבב|עמוד|פרק|צעד|חלק|חדר|אולם|ערוץ|רדיו|רצועה|הקפה|תרגיל|אימון|שיר|פרק תהילים|סיפור|חידה|קומה|קצב|שאלה|עונה|שורה|טיימר|הקלטה|כיתה|גרסה|" +
            "tag|woche|monat|lektion|stufe|satz|runde|seite|kapitel|schritt|teil|zimmer|raum|kanal|übung|lied|rätsel|etage|stock|szene|frage|folge|reihe|klasse|день|тиждень|урок|рівень|сторінка|крок|пісня|поверх|" +
            "día|semana|mes|lección|nivel|serie|ronda|página|capítulo|paso|parte|sala|canal|canción|ejercicio|piso|escena|pregunta|episodio|fila|clase|" +
            "jour|semaine|mois|leçon|niveau|série|tour|page|chapitre|étape|partie|salle|chaîne|piste|chanson|exercice|étage|scène|question|épisode|rang|classe|" +
            "giorno|settimana|mese|lezione|livello|pagina|capitolo|passo|stanza|canale|canzone|esercizio|piano|domanda|episodio|dia|lição|nível|música|andar|pergunta|exercício|" +
            "dzień|tydzień|lekcja|poziom|strona|rozdział|krok|część|pokój|piosenka|ćwiczenie|piętro|pytanie|odcinek|gün|hafta|ders|seviye|sayfa|bölüm|adım|oda|kanal|şarkı|kat|soru|" +
            "اليوم|الأسبوع|الدرس|المستوى|الصفحة|الفصل|الخطوة|الغرفة|القناة|الأغنية|الطابق|السؤال|الحلقة) ?\\d.*",
    )
    private val plate = listOf(Regex("^[a-z]{1,3}[ -]?\\d{2,4} ?[a-z]{2,3}$|^[a-z]{1,3}[ -][a-z]{1,2} \\d{2,4}$"), Regex("$L[авекмнорстухі]\\d{3}[авекмнорстухі]{2} ?\\d{0,3}$R|^[а-яі]{2} ?\\d{4} ?[а-яі]{2}$"), Regex("$L\\d{2,3}-\\d{2,3}-\\d{2,3}(?!\\d)"))

    /** Things that somebody lends out for a while. */
    private val lent = WordList(
        "zone", "licence plate", "license plate", "number plate", "plate", "kw", "plug", "charging", "charging point", "charger", "locker*", "vehicle", "rental", "scooter*", "laundromat", "launderette", "washer", "driver", "docked", "docking station",
        "зона", "госномер", "номер машины", "квт", "разъем", "зарядная", "ячейк*", "автомобиль", "машина", "самокат*", "прокат", "аренда", "водитель", "прачечная",
        "אזור חניה", "לוחית", "מספר רכב", "קילוואט", "שקע", "עמדת", "לוקר", "תא", "רכב", "קורקינט", "השכרה", "נהג", "הנהג", "מכבסה",
        "зарядна", "комірка", "самокат*", "kennzeichen", "stecker", "ladesäule", "schließfach", "fahrzeug", "roller", "leih*", "fahrer", "waschsalon", "matrícula", "enchufe", "taquilla", "vehículo", "patinete", "alquiler", "conductor", "lavandería",
        "plaque", "prise", "casier", "consigne", "véhicule", "trottinette", "en location", "chauffeur", "laverie", "targa", "presa", "armadietto", "veicolo", "monopattino", "noleggio", "autista", "tomada", "cacifo", "armário", "veículo", "trotinete", "aluguel", "aluguer", "motorista",
        "rejestracja", "ładowarka", "skrytka", "pojazd", "hulajnoga", "wynajem", "kierowca", "plaka", "priz", "dolap", "araç", "kiralık", "sürücü", "سيارة", "شاحن", "خزانة", "سائق", loose = true,
    )

    private val closes = WordList(
        "close", "dismiss", "закрыть", "סגירה", "סגור", "לסגור", "סגרו", "закрити", "schließen", "cerrar", "fermer", "chiudi", "fechar", "zamknij", "kapat", "إغلاق",
    )
    private val cancels = WordList(
        "cancel", "abort", "отмена", "отменить", "ביטול", "בטל", "לבטל", "скасувати", "abbrechen", "cancelar", "annuler", "annulla", "anuluj", "iptal", "إلغاء",
    )
    private val leaves = WordList(
        "close", "cancel", "leave", "quit", "exit", "resign", "withdraw from", "opt out", "end", "terminate", "give up", "give back", "return", "give up", "drop out", "step down", "abandon", "release", "free up", "hand back", "hand over",
        "закрыть", "отмена", "отменить", "отказаться", "отказ", "покинуть", "выйти", "выход", "уйти", "освободить", "расторгнуть", "прекратить", "бросить", "отдать", "сдать", "вернуть", "сняться", "отписаться",
        "סגירת", "ביטול", "בטל", "לבטל", "עזוב", "עזיבת", "עזיבה", "לעזוב", "יציאה", "לצאת", "צא", "פרישה", "לפרוש", "ויתור", "לוותר", "סיום", "לסיים", "פינוי", "להחזיר", "החזרה", "החזרת",
        "скасувати", "покинути", "вийти", "вихід", "відмовитися", "звільнити", "abbrechen", "stornieren", "kündigen", "verlassen", "austreten", "aufgeben", "beenden", "freigeben", "zurückgeben", "aussteigen",
        "cancelar", "abandonar", "salir", "salirse", "renunciar", "dejar", "liberar", "devolver", "annuler", "quitter", "résilier", "abandonner", "renoncer", "libérer", "rendre",
        "annulla", "disdici", "abbandona", "lascia", "esci", "rinuncia", "libera", "sair", "desistir", "rescindir", "anuluj", "opuść", "wyjdź", "zrezygnuj", "wypowiedz", "zwolnij", "iptal", "iptal et", "ayrıl", "çık", "vazgeç", "bırak",
        "إلغاء", "مغادرة", "خروج", "الخروج", loose = true,
    )
    private val empties = WordList(
        "empty", "empty out", "опустошить", "очистить корзину", "ריקון", "רוקן", "לרוקן", "רוקנו", "спорожнити", "leeren", "vaciar", "vider", "svuota", "esvaziar", "opróżnij", "boşalt", "إفراغ",
    )

    /** What somebody has or belongs to, as long as nobody ends it. */
    private val mine = WordList(
        "group*", "family", "team*", "club*", "troop", "crew", "band", "choir", "community", "communities", "circle", "member*", "booking*", "booked", "reserv*", "order*", "subscri*", "plan", "place", "spot", "seat*", "account*", "ticket*", "appointment*",
        "trip", "ride", "flight*", "pass", "unit", "plot", "paid", "prepaid", "contract", "policy", "course", "league", "yours", "tournament", "household", "waiting list", "crossing", "cabin", "room booked", "visit",
        "групп*", "семь*", "команд*", "клуб*", "сообществ*", "товариществ*", "кружок", "кружка", "хор*", "член*", "брон*", "заказ*", "подписк*", "абонемент*", "тариф*", "мест*", "аккаунт*", "билет*", "запись на", "прием", "рейс*", "поездк*", "оплачен*", "договор*", "лиг*", "турнир*", "ваш", "ваша", "ваше", "каюта", "каюты", "каюту", "ячейк*", "участок", "участка", "очеред*",
        "קבוצה", "קבוצת", "הקבוצה", "משפחה", "המשפחה", "צוות", "מועדון", "קהילה", "חוג", "חבר", "חברות", "חברים", "הזמנה", "הזמנות", "מנוי", "המנוי", "מקום", "מושב", "חשבון", "כרטיס", "כרטיסים", "תור", "טיסה", "נסיעה", "שולם", "חוזה", "תא", "מסלול", "ליגה", "ליגת", "טורניר", "שלך",
        "груп*", "сім'*", "команд*", "спільнот*", "замовлен*", "підписк*", "місце", "квит*", "оплачен*", "gruppe*", "familie*", "mannschaft", "verein*", "mitglied*", "buchung*", "gebucht", "reservier*", "bestell*", "abo", "abonnement", "vertrag*", "platz", "konto", "termin", "fahrt", "flug", "bezahlt",
        "grupo*", "familia*", "equipo*", "socio*", "miembro*", "reserva*", "pedido*", "suscrip*", "abono", "plaza", "cuenta", "entrada*", "billete*", "cita", "viaje", "vuelo", "pagad*", "contrato*",
        "groupe*", "famille*", "équipe*", "membre*", "adhési*", "réserv*", "commande*", "abonnement*", "compte", "billet*", "rendez vous", "trajet", "vol", "payé*", "contrat*",
        "grupp*", "famiglia", "squadra", "soci", "socio", "membr*", "prenotazion*", "ordin*", "abbonament*", "posto", "conto", "bigliett*", "appuntament*", "viaggio", "volo", "pagat*", "contratt*", "família", "equipa", "equipe", "encomenda", "assinatura", "lugar", "conta", "bilhete*", "ingresso*", "consulta", "viagem", "voo", "pago",
        "grup*", "rodzin*", "drużyn*", "członk*", "rezerwac*", "zamówieni*", "subskrypc*", "karnet*", "miejsce", "konto", "bilet*", "wizyt*", "podróż", "lot", "opłacon*", "umow*", "grubu", "aile", "aileyi", "takım", "üye*", "rezervasyon*", "sipariş*", "abone*", "yer", "hesap", "hesabı", "randevu*", "yolculuk", "uçuş", "ödendi",
        "المجموعة", "مجموعة", "العائلة", "الفريق", "النادي", "الحجز", "الطلب", "الاشتراك", "العضوية", "المكان", "الحساب", "التذكرة", "الموعد", "الرحلة", "مدفوع", loose = true,
    )

    private val online = setOf(Meaning.ONLINE, Meaning.OFFLINE)

    private val agreed = WordList(
        "lesson*", "class", "classes", "session*", "training", "workout", "practice", "call", "meeting*", "game", "урок*", "заняти*", "тренировк*", "звонок", "встреч*", "игр*", "שיעור", "שיעורים", "אימון", "פגישה", "שיחה", "משחק", "заняття", "зустріч", "stunde", "unterricht", "treffen", "clase*", "sesión", "reunión", "cours", "séance*", "réunion*",
        "lezion*", "incontro", "aula*", "sessão", "reunião", "lekcj*", "zajęcia", "spotkani*", "ders*", "toplantı*", "الدرس", "الاجتماع", loose = true,
    )

    /** What is only on the screen. */
    private val onScreen = WordList(
        "full screen", "fullscreen", "menu", "search", "selection", "filter*", "edit", "editing", "edit mode", "lesson", "page", "game", "quiz", "app", "dialog", "window", "tab", "preview", "player", "picture in picture", "reader", "changes", "without saving", "call", "download*", "upload*", "recording", "timer", "alarm", "workout", "practice", "exercise", "reply", "level", "camera", "keyboard", "private", "incognito", "dark mode", "presentation", "navigation", "anyway",
        "полного экрана", "полноэкранн*", "меню", "поиск*", "выбор*", "выделен*", "фильтр*", "правк*", "редактирован*", "режима", "урок*", "страниц*", "игр*", "приложени*", "окно", "вкладк*", "просмотр*", "загрузк*", "запись", "таймер", "будильник", "тренировк*", "ответ", "звонок", "без сохранения", "навигац*", "уровн*",
        "מסך מלא", "ממסך מלא", "תפריט", "חיפוש", "בחירה", "סינון", "עריכה", "מצב", "שיעור", "מהשיעור", "דף", "משחק", "מהמשחק", "אפליקציה", "חלון", "כרטיסייה", "תצוגה", "הורדה", "הקלטה", "טיימר", "אימון", "תשובה", "שיחה", "בלי לשמור", "ללא שמירה", "ניווט",
        "повного екрана", "меню", "пошук", "вибір", "фільтр*", "урок*", "гри", "гру", "vollbild*", "menü", "suche", "auswahl", "filter", "bearbeit*", "lektion", "seite", "spiel", "app", "fenster", "vorschau", "download", "aufnahme", "timer", "training", "navigation",
        "pantalla completa", "menú", "búsqueda", "selección", "filtro*", "edición", "lección", "página", "juego", "aplicación", "ventana", "vista previa", "descarga", "grabación", "entrenamiento", "navegación",
        "plein écran", "recherche", "sélection", "filtre*", "modification", "leçon", "page", "jeu", "application", "fenêtre", "aperçu", "téléchargement", "enregistrement", "entraînement", "navigation",
        "schermo intero", "ricerca", "selezione", "modifica", "lezione", "pagina", "gioco", "finestra", "anteprima", "tela cheia", "ecrã inteiro", "pesquisa", "seleção", "edição", "lição", "jogo", "janela", "pełny ekran", "pełnego ekranu", "wyszukiwanie", "wybór", "edycj*", "lekcj*", "gry", "grę", "tam ekran*", "arama*", "seçim*", "düzenleme*", "ders*", "oyun*",
        "ملء الشاشة", "القائمة", "البحث", "التحديد", "الدرس", "اللعبة", loose = true,
    )
    private val small = WordList(
        "the", "this", "my", "your", "a", "an", "from", "of", "it", "and", "now", "yes", "ok", "из", "с", "со", "от", "свой", "свое", "мой", "мое", "мою", "эту", "этот", "да", "сейчас", "את", "מן", "של", "שלי", "זה", "כן", "עכשיו", "з", "від", "мій", "die", "der", "das", "den", "aus", "vom", "mein*", "diese*", "ja",
        "el", "la", "los", "las", "mi", "del", "de", "esta", "este", "sí", "le", "les", "l", "ma", "mon", "du", "cette", "ce", "oui", "il", "lo", "dal", "dalla", "o", "os", "as", "do", "da", "sim", "z", "ze", "tak", "evet", loose = true,
    )

    private val atTheEnd = Regex("\\p{L}[)!]?[ ,:–-]{1,3}\\(?(\\d{1,5})\\)?$")
    private val date = Regex("$L(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|today|янв|фев|мар|апр|мая|июн|июл|авг|сен|окт|ноя|дек|ינו|פבר|מרץ|אפר|מאי|יוני|יולי|אוג|ספט|אוק|נוב|דצמ)")

    /** "Comments, 12", "Song 214": the number says how many there are, or which one. */
    private val tells = WordList(
        "like*", "liked", "comment*", "repl*", "share*", "message*", "notification*", "inbox", "unread", "follow*", "view*", "save", "saved", "bookmark*", "photo*", "video*", "file*", "item*", "friend*", "all", "new", "filter*", "results", "selected", "bus", "tram", "line", "route", "gate", "platform", "number", "no", "sim", "size", "mode", "thumbs up", "heart", "laughing", "clap", "set", "up to", "top", "last", "next", "previous",
        "нравится", "лайк*", "коммент*", "ответ*", "поделиться", "сообщени*", "уведомлени*", "непрочитан*", "подписчик*", "просмотр*", "сохранить", "фото", "видео", "файл*", "друз*", "все", "новые", "фильтр*", "выбрано", "автобус", "трамвай", "линия", "маршрут", "номер", "сим", "размер*", "режим", "сердце", "следующ*",
        "אהבתי", "לייק*", "תגובות", "תגובה", "שיתוף", "הודעות", "התראות", "עוקבים", "צפיות", "שמירה", "תמונות", "קבצים", "חברים", "הכל", "חדשות", "סינון", "נבחרו", "קו", "אוטובוס", "מספר", "גודל", "מידה", "הבא",
        "коментар*", "відповід*", "повідомлен*", "gefällt mir", "kommentar*", "antwort*", "nachricht*", "alle", "neue", "linie", "bus", "nummer", "mehr", "me gusta", "comentario*", "respuesta*", "mensaje*", "todos", "línea", "número", "más", "j'aime", "commentaire*", "réponse*", "tous", "ligne", "numéro", "plus",
        "mi piace", "comment*", "messagg*", "tutti", "linea", "numero", "curtir", "mensage*", "todos", "linha", "lubię", "komentarz*", "wiadomoś*", "wszystkie", "linia", "numer", "beğen*", "yorum*", "mesaj*", "tümü", "hat", "إعجاب", "تعليق*", "رسائل", "الكل", "خط", loose = true,
    )

    /** "Lane 5 is yours", and not "Your card" */
    private val isHisNow = Regex("\\S .*$L(?:yours|ваш|ваша|ваше|ваши|твой|твоя|твое|שלך|שלכם|senin|sizin|deins|tuyo|tuya|tuo|tua)$")

    private val taken = WordList(
        "booked", "reserved", "ordered", "is yours", "are yours", "unlocked", "confirmed", "paid", "rented", "charged", "connecting", "on the way to you", "on the way", "is coming", "will come", "pick up until", "pick up by", "until you return", "purchased", "bought", "active until", "valid until", "scheduled", "assigned", "joined", "signed up", "kept for you",
        "заброниров*", "оформлен*", "заказано", "открыт для вас", "подтвержд*", "оплачен*", "взято", "списан*", "соединя*", "уже едет", "в пути", "заберите", "куплен*", "действует до", "назначен*", "записал*", "вы записаны",
        "שמור לך", "שמורה לך", "שמורים", "הוזמן", "הוזמנה", "הוזמנו", "אושר", "אושרה", "שולם", "חויב", "מתחבר", "מתחברים", "בדרך אליך", "בדרך", "לאסוף עד", "נרכש", "בתוקף עד", "נקבע", "נרשמת",
        "заброньов*", "підтвердж*", "сплачен*", "їде до вас", "gebucht", "reserviert", "bestellt", "bestätigt", "gehört dir", "gehört euch", "gehört ihnen", "bezahlt", "gemietet", "unterwegs zu", "wird verbunden", "abholen bis", "gekauft", "gültig bis", "freigeschaltet",
        "reservad*", "pedido hecho", "es tuyo", "es tuya", "confirmad*", "pagad*", "alquilad*", "conectando", "recógelo", "comprad*", "activo hasta", "válido hasta", "desbloquead*", "réservé*", "commandé*", "est à vous", "est à toi", "confirmé*", "payé*", "loué*", "connexion en cours", "acheté*", "valable jusqu", "débloqué*",
        "prenotat*", "ordinat*", "è tuo", "è tua", "confermat*", "pagat*", "noleggiat*", "acquistat*", "valido fino", "sbloccat*", "encomendad*", "é seu", "é sua", "alugad*", "comprad*", "válido até", "zarezerwowan*", "zamówion*", "jest twój", "jest twoje", "potwierdzon*", "opłacon*", "wypożyczon*", "kupion*", "ważny do", "odblokowan*",
        "rezerve edildi", "sipariş edildi", "onaylandı", "ödendi", "kiralandı", "satın alındı", "geçerli", "kilidi açıldı", "تم الحجز", "محجوز", "مؤكد", "مدفوع", "لك الآن", "في الطريق إليك", loose = true,
    )

    private val clock = Regex("^(?:\\d{1,2}:)?\\d{1,2}:\\d{2}$")
    private val noWay = Regex("^0[.,]0+ ?(?:km|mi|км|ק\"מ|קמ)")
    private val turns = Regex(
        "$L(?:turn (?:left|right)|head (?:north|south|east|west)|keep (?:left|right)|(?:in|at) .*(?:left|right)|поверните|направо|налево|прямо|פנה|פני|פנו|ימינה|שמאלה|ישר|праворуч|ліворуч|links|rechts|geradeaus|" +
            "gir[ae]|a la (?:izquierda|derecha)|tournez|à (?:gauche|droite)|svolta|a (?:sinistra|destra)|vire|à (?:esquerda|direita)|skręć|w (?:lewo|prawo)|sola|sağa|انعطف)$R",
    )
}
