package com.zqh7y.showonce.brain.run

private fun words(all: String) = WORDS.split("|").zip(all.split("|")).toMap().also { check(it.size == WORDS.split("|").size) { "${it.size}" } }

/** Four more languages. */
internal val moreWords: Map<String, Map<String, String>> = mapOf(
    "pt" to
        "Conversas|Pesquisar|Mensagem|Enviar|Voltar|Hoje|Ontem|online|digitando…|Entregue|Enviando…|Não entregue|Agora não|Está gostando do app? Avalie|membros|" +
        "Conta comercial|Aguardando rede…|Arquivadas|Você não pode enviar mensagens para este contato|Respondendo a|Você|Encaminhar|Compartilhar|Enviado|Ligar|Desligar|" +
        "Contatos|Chamadas|Configurações|Figurinhas|Mensagem de voz|Comentar|Câmera|Escrever|Carregando…|Cancelar|Fixado|Curtir|Curtido|Nova mensagem|Para|Assunto|Texto|" +
        "Joinha|Voluntários|Estou aqui|Tentar novamente",
    "nl" to
        "Gesprekken|Zoeken|Bericht|Verstuur|Terug|Vandaag|Gisteren|online|is aan het typen…|Bezorgd|Bezig met versturen…|Niet bezorgd|Niet nu|" +
        "Vind je de app leuk? Beoordeel hem|leden|Zakelijk account|Wachten op netwerk…|Archief|Je kunt dit contact geen bericht sturen|Antwoord aan|Jij|Doorsturen|Delen|" +
        "Verstuurd|Bellen|Ophangen|Contacten|Oproepen|Instellingen|Plaatjes|Spraakbericht|Reageren|Camera|Schrijven|Laden…|Annuleren|Vastgezet|Leuk|Leuk gevonden|" +
        "Nieuw bericht|Aan|Onderwerp|Tekst|Duim omhoog|Vrijwilligers|Ik ben er|Opnieuw proberen",
    "sv" to
        "Chattar|Sök|Meddelande|Skicka|Tillbaka|Idag|Igår|online|skriver…|Levererat|Skickar…|Inte levererat|Inte nu|Gillar du appen? Betygsätt den|medlemmar|Företagskonto|" +
        "Väntar på nätverk…|Arkiverade|Du kan inte skriva till den här kontakten|Svar till|Du|Vidarebefordra|Dela|Skickat|Ring|Lägg på|Kontakter|Samtal|Inställningar|" +
        "Klistermärken|Röstmeddelande|Kommentera|Kamera|Skriv|Laddar…|Avbryt|Fäst|Gilla|Gillat|Nytt mejl|Till|Ämne|Text|Tummen upp|Volontärer|Här är jag|Försök igen",
    "ar" to
        "الدردشات|بحث|رسالة|إرسال|رجوع|اليوم|أمس|متصل|يكتب…|تم التسليم|جارٍ الإرسال…|لم يتم التسليم|ليس الآن|هل يعجبك التطبيق؟ قيّمه|أعضاء|حساب تجاري|في انتظار الشبكة…|" +
        "الأرشيف|لا يمكنك مراسلة جهة الاتصال هذه|رد على|أنت|إعادة توجيه|مشاركة|أُرسلت|اتصال|إنهاء|جهات الاتصال|المكالمات|الإعدادات|ملصقات|رسالة صوتية|تعليق|الكاميرا|كتابة|" +
        "جارٍ التحميل…|إلغاء|مثبتة|إعجاب|أعجبك|بريد جديد|إلى|الموضوع|النص|إبهام لأعلى|المتطوعون|أنا هنا|أعد المحاولة",
).mapValues { words(it.value) }

internal val moreStrangers = mapOf(
    "pt" to "Otávio,Sofia Reis,Dentista,Rute,Gustavo,Almoço,Patrícia,Tio Beto,Futebol,Nádia,Caio,Zeca,Helena,Ivo,Murilo",
    "nl" to "Otto,Sanne Vos,Tandarts,Ruud,Gijs,Lunchgroep,Pleun,Oom Bas,Voetbal,Nadia,Koen,Zoë,Hanna,Iris,Maarten",
    "sv" to "Oskar,Saga Ek,Tandläkare,Rut,Gustav,Lunchen,Petra,Farbror Bo,Fotboll,Nadja,Kalle,Zelda,Hedda,Ivar,Moa",
    "ar" to "عمر,سارة حداد,طبيب الأسنان,رنا,غسان,الغداء,بسمة,عمي باسم,كرة القدم,نادية,كريم,زينة,هدى,إيمان,مازن",
).mapValues { it.value.split(",") }

/** Written before anything was repaired. Of those from number 113 on only the sum was looked at until the very end. */
internal val ownJobs: List<DayJob> = ArrayList<DayJob>().apply {
    fun add(lang: String, name: String, ui: Ui, friends: List<Mate>, what: String, button: String = "", done: String = "", show: Shower.() -> Unit) {
        this += DayJob(101 + size, lang, name, ui, friends, friends.all(what), button, done, more = true, show = show)
    }

    fun taps(vararg keys: String): Shower.() -> Unit = {
        each { p -> keys.forEach { tap(it.replace("#", p.id)) } }
    }

    fun inChat(vararg keys: String): Shower.() -> Unit = {
        each { p ->
            keys.forEach { tap(it.replace("#", p.id)) }
            leave()
        }
    }

    fun fromPage(what: String): Shower.() -> Unit = {
        each { p ->
            tap("contact:${p.id}")
            tap("write")
            type(what)
            send()
            leave()
        }
    }
    val push = taps("btn:#")
    val shares: Shower.() -> Unit = {
        tap("camera")
        tap("shutter")
        tap("toticks")
        each { tap("tick:${it.id}") }
        tap("sendall")
    }
    val calls = taps("callrow:#", "end")

    add("pt", "pokes for four", Ui(Start.BUTTONS, ids = false), f("Bia", "Rafa", "Tia Lu", "Davi"), "push", "Cutucar", "Cutucado", push)
    add(
        "nl",
        "home, one spoken line, no list",
        Ui(lines = Lines.SPOKEN, ids = false, realList = false, moods = listOf("spreekt een bericht in…", "voor het laatst gezien om 8:14")),
        f("Mam", "Joost"),
        "Ik ben thuis",
        show = texts("Ik ben thuis"),
    )
    add("sv", "good morning, only a red mark", Ui(red = true, states = false, sends = Sends.WORD), f("Elsa", "Nils", "Mormor"), "God morgon", show = texts("God morgon"))
    add("ar", "good evening to two", Ui(oneLine = true), f("ليلى", "يوسف"), "مساء الخير", show = texts("مساء الخير"))
    add("en", "high five on each page", Ui(Start.CONTACTS, ids = false), f("Bella", "Coach Ray"), "checkin", show = {
        each { p ->
            tap("contact:${p.id}")
            tap("checkin")
            tap("back")
        }
    })
    add(
        "ru",
        "the team, and its name stands on top",
        Ui(accounts = true, team = true, moods = listOf("записывает аудио…", "был(а) недавно")),
        f("Настя", "Глеб Ильин", "Рита"),
        "Я на месте",
        show = texts("Я на месте"),
    )
    add("de", "a photo, those chosen are only marked", Ui(marks = true), f("Oma", "Jule", "Finn"), "photo", show = shares)
    add("he", "hearts for three stories", Ui(Start.STORIES, ids = false, lines = Lines.SPOKEN), f("עדי", "גיא", "שקד"), "heart", show = taps("story:#", "heart", "close"))
    add(
        "es",
        "her page, then write",
        Ui(Start.CONTACTS, ids = false, lines = Lines.MERGED, moods = listOf("grabando audio…", "últ. vez hoy a las 9:05")),
        f("Carmen", "Tía Sol"),
        "Ya llegué",
        show = fromPage("Ya llegué"),
    )
    add("fr", "a line below two pictures", Ui(Start.FEED, ids = false), f("Anaïs", "Papi"), "comment:Bravo", show = {
        each { p ->
            tap("comment:${p.id}")
            type("Bravo")
            tap("send")
            leave()
        }
    })
    add("uk", "a mail to the teacher", Ui(Start.MAILS), f("Вчителька Оля"), "mail:Вдома/Марко хворіє", show = {
        tap("compose")
        type("Вчителька Оля", "to")
        tap("hint:fa")
        type("Вдома", "subject")
        type("Марко хворіє", "body")
        tap("send")
    })
    add("tr", "ready answer for the family", Ui(lines = Lines.MERGED, chips = listOf("Yoldayım", "Evdeyim")), listOf(Mate("fa", "Ailem", isGroup = true)), "Evdeyim", show = inChat("chat:#", "chip1"))

    // Only the sum of these was looked at.
    add("pt", "good night to three, one line each", Ui(oneLine = true, ids = false, lines = Lines.MERGED, sends = Sends.WORD), f("Vó", "Duda", "Léo Prado"), "Boa noite", show = texts("Boa noite"))
    add("nl", "waves for five", Ui(Start.BUTTONS, handle = true, realList = false), f("Fleur", "Thijs", "Oma Riet", "Bram", "Lotte"), "push", "Zwaai", "Gezwaaid", push)
    add("sv", "ring mother", Ui(Start.CONTACTS), f("Mamma"), "call", show = calls)
    add("ar", "a photo for two", Ui(realList = false), f("جدتي", "سلمى"), "photo", show = shares)
    add("en", "thumbs up, spoken rows", Ui(lines = Lines.SPOKEN, ids = false, moods = listOf("recording audio…", "last seen at 7:58")), f("Mum", "Gran"), "like", show = inChat("chat:#", "like"))
    add("ru", "a sticker for the brother", Ui(Start.GRID, ids = false, red = true), f("Брат"), "sticker", show = inChat("chat:#", "sticker", "st1"))
    add("de", "voice for two, a red mark", Ui(red = true, oneLine = false, lines = Lines.MERGED), f("Opa", "Tante Inge"), "voice", show = inChat("chat:#", "voice", "send"))
    add("he", "to the team, two of them", Ui(team = true, accounts = true, sends = Sends.WORD), f("יובל", "רוני לב"), "אני מתחיל", show = texts("אני מתחיל"))
    add("es", "greetings, a button each", Ui(Start.BUTTONS), f("Nuria", "Pau", "Iker"), "push", "Saludar", "Saludado", push)
    add("fr", "the sister, from her page", Ui(Start.CONTACTS, sends = Sends.ENTER, handle = true), f("Ma sœur"), "Bien rentrée", show = fromPage("Bien rentrée"))
    add("uk", "good morning by the enter key", Ui(sends = Sends.ENTER, lines = Lines.SPOKEN, ids = false), f("Мамуся", "Соня", "Дід"), "Доброго ранку", show = texts("Доброго ранку"))
    add("tr", "look for the neighbour", Ui(oneLine = true, moods = listOf("ses kaydediyor…")), f("Komşu Ali"), "Kapı açık", show = {
        tap("search")
        type("Komşu Ali")
        tap("chat:fa")
        type("Kapı açık")
        send()
        leave()
    })
}
