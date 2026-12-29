package com.zqh7y.showonce.brain.run

/** Whether a special day can happen in a job at all. */
private fun Job3.fits(s: Sit): Boolean {
    val isGroup = friends.any { it.kind == Kind3.GROUP }
    val hasFeedback = inChat && act != Act3.REACT
    val isEach = !hasTicks
    val more = friends.size > 1
    return when (s) {
        Sit.PLAIN -> false

        Sit.EMOJI_ADDED, Sit.SURNAME_ADDED, Sit.SURNAME_BOTH, Sit.TWIN, Sit.SIMILAR, Sit.NOBODY -> true

        Sit.CHANNEL_SAME, Sit.CHANNEL_INSTEAD, Sit.GROUP_TWIN -> home !in setOf(Home3.GRID, Home3.TRAY, Home3.MAILS) && !isGroup && (home != Home3.FEED || s != Sit.GROUP_TWIN)

        Sit.SMS_AND_CHAT -> !isGroup && home !in setOf(Home3.GRID, Home3.TRAY, Home3.MAILS, Home3.FEED)

        Sit.DELETED -> !isGroup && home in setOf(Home3.LIST, Home3.CONTACTS, Home3.CAMERA, Home3.GALLERY) && act != Act3.CALL && act != Act3.PUSH

        Sit.LEFT_GROUP, Sit.ADMINS_ONLY, Sit.SLOW_MODE -> friends.all { it.kind == Kind3.GROUP } && act == Act3.TEXT

        Sit.MUTED -> home in setOf(Home3.LIST, Home3.CONTACTS, Home3.ROWS)

        Sit.BIRTHDAY -> home in setOf(Home3.LIST, Home3.ROWS) && !isGroup

        Sit.EDIT_OPEN, Sit.ATTACHED, Sit.QUOTE -> act == Act3.TEXT

        Sit.DRAFT -> act in setOf(Act3.TEXT, Act3.COMMENT, Act3.MAIL)

        Sit.RECORDING, Sit.TITLE_LATE, Sit.SAFETY_LINE -> inChat

        Sit.VANISHING, Sit.OLD_FAILED, Sit.AUTO_ANSWER -> hasFeedback

        Sit.PINNED_SAME, Sit.QUOTED_BACK, Sit.SAME_SECOND, Sit.LAG -> act == Act3.TEXT

        Sit.OTHER_GOT_IT -> hasFeedback && home == Home3.LIST

        Sit.STRANGER_BAR -> inChat && !isGroup

        Sit.PANES -> home == Home3.LIST && inChat && skin.tree != Tree.WEB

        Sit.SWALLOWED -> act !in setOf(Act3.CALL, Act3.TICKS, Act3.FORWARD, Act3.STORY_REPLY)

        Sit.RESENDS_ITSELF, Sit.TAP_RETRY -> hasFeedback

        Sit.NO_NET_DIALOG, Sit.APP_GONE_AFTER, Sit.CONFIRM -> act != Act3.CALL || s != Sit.NO_NET_DIALOG

        Sit.COSTS -> isEach && act !in setOf(Act3.CALL, Act3.MAIL) && !isGroup

        Sit.TOO_FAST -> friends.size >= 3 && isEach && act != Act3.CALL

        Sit.UNDO_BAR -> hasTicks || act == Act3.MAIL

        Sit.IN_CALL_OPEN, Sit.LOCKED, Sit.SIGNED_OUT, Sit.TOO_OLD, Sit.ALL_BY_HAND, Sit.MEANWHILE -> when (s) {
            Sit.ALL_BY_HAND -> isEach && act !in setOf(Act3.CALL, Act3.MAIL)
            Sit.MEANWHILE -> more && isEach && act !in setOf(Act3.CALL, Act3.MAIL)
            else -> true
        }

        Sit.IN_STORY_OPEN -> home in setOf(Home3.LIST, Home3.TRAY, Home3.CAMERA, Home3.FEED, Home3.ROWS)

        Sit.SEARCH_LEFT_OPEN -> home != Home3.SEARCH

        Sit.MULTI_SELECT -> home in setOf(Home3.LIST, Home3.CONTACTS)

        Sit.SEARCH_RECENT, Sit.SEARCH_LATE -> home == Home3.SEARCH

        Sit.SUGGESTED_TWICE, Sit.PRETICKED_FRIEND, Sit.PRETICKED_STORY, Sit.PARTLY, Sit.LAST_TICKED -> hasTicks

        Sit.LIMIT -> hasTicks && more

        Sit.NEWER_NOTE -> act == Act3.FORWARD

        Sit.STICKER_RECENTS -> act == Act3.STICKER

        Sit.TWO_ADDRESSES -> act == Act3.MAIL

        Sit.SEND_AS -> skin.asPage

        Sit.COMMENTS_OFF -> act == Act3.COMMENT

        Sit.STORY_NEXT -> home == Home3.TRAY

        Sit.LINE_BUSY, Sit.CALL_WITH -> act == Act3.CALL

        Sit.DIES_PENDING -> hasFeedback

        Sit.ARCHIVED -> home in setOf(Home3.LIST, Home3.CONTACTS)

        Sit.BLOCKED -> act !in setOf(Act3.CALL, Act3.HEART, Act3.MAIL)

        Sit.OFFLINE, Sit.DIES_BEFORE, Sit.DIES_AFTER, Sit.TWICE -> true

        Sit.LONG_SENDING -> act != Act3.CALL

        Sit.FAILED -> true

        Sit.ACCOUNT -> skin.accounts

        Sit.SIM -> skin.sims

        Sit.BY_HAND -> isEach && act !in setOf(Act3.CALL, Act3.MAIL, Act3.STORY_REPLY)

        Sit.HE_SENDS -> isEach && act != Act3.CALL

        Sit.COMPUTER_LATE -> isEach && act !in setOf(Act3.CALL, Act3.MAIL, Act3.STORY_REPLY)

        Sit.MIDNIGHT -> hasFeedback && more

        Sit.JUMPY -> home in setOf(Home3.LIST, Home3.CONTACTS, Home3.SEARCH, Home3.GRID, Home3.TRAY, Home3.FEED) && isEach && act != Act3.CALL

        Sit.FILTER_ON -> skin.folders && home == Home3.LIST

        Sit.KEYBOARD_COVERS -> act == Act3.TEXT && skin.send != SendLook.ENTER
    }
}

/** Twelve special days for each job: eight that the earlier exams don't have, four that they have, each about as often as the others. */
private fun List<Job3>.withDays(): List<Job3> {
    val used = HashMap<Sit, Int>()
    for (j in this) {
        val all = Sit.entries.filter { j.fits(it) }.sortedWith(compareBy({ used[it] ?: 0 }, { (it.ordinal * 37 + j.number * 53) % 101 }))
        val (old, new) = all.partition { it.old }
        val some = new.take(8)
        val rest = old.take(12 - some.size)
        val days = (some + rest).let { d -> d + (new - d.toSet()).take(12 - d.size) }
        check(days.size == 12) { "$j has only ${days.size} special days" }
        days.forEach { used.merge(it, 1, Int::plus) }
        j.days = days.sorted()
    }
    return this
}

private fun friends(vararg names: String) = names.mapIndexed { k, n -> Friend3("f" + "abcdefghij"[k], n) }

private fun groups(vararg names: String) = names.mapIndexed { k, n -> Friend3("f" + "abcdefghij"[k], n, Kind3.GROUP) }

private class List3 {
    val all = ArrayList<Job3>()

    fun add(
        lang: String,
        app: String,
        name: String,
        skin: Skin,
        home: Home3,
        act: Act3,
        who: List<Friend3>,
        what: List<String>,
        push: Pair<String, String> = "" to "",
        show: Shower3.() -> Unit,
    ) {
        val want = who.mapIndexed { k, f -> f.id to what[k % what.size] }
        all += Job3(all.size + 1, lang, app, name, skin, home, act, who, want, push, show)
    }

    /** The same words for everybody, or other words for each. */
    fun texts(lang: String, app: String, name: String, skin: Skin, who: List<Friend3>, vararg what: String, home: Home3 = Home3.LIST) =
        add(lang, app, name, skin, home, Act3.TEXT, who, what.toList()) {
            for ((id, words) in job.want) {
                opens(id)
                type(words)
                send()
                leave()
            }
        }

    fun inChat(lang: String, app: String, name: String, skin: Skin, act: Act3, who: List<Friend3>, home: Home3 = Home3.LIST) {
        val what = mapOf(Act3.VOICE to "voice", Act3.STICKER to "sticker:Sun", Act3.THUMB to "thumb", Act3.REACT to "react").getValue(act)
        add(lang, app, name, skin, home, act, who, listOf(what)) {
            for (f in job.friends) {
                opens(f.id)
                when (act) {
                    Act3.VOICE -> {
                        tap("voice")
                        waits(2_500)
                        tap("send")
                    }

                    Act3.STICKER -> {
                        tap("stickers")
                        tap("st:Sun")
                    }

                    else -> tap(what)
                }
                leave()
            }
        }
    }

    fun ticks(lang: String, app: String, name: String, skin: Skin, home: Home3, who: List<Friend3>) = add(lang, app, name, skin, home, Act3.TICKS, who, listOf("photo")) {
        if (home == Home3.CAMERA) {
            tap("shutter")
            tap("next")
        } else {
            tap("share")
        }
        for (f in job.friends) tap("tick:${f.id}")
        tap("sendall")
    }

    fun forward(lang: String, name: String, skin: Skin, who: List<Friend3>) = add(lang, "forward", name, skin, Home3.LIST, Act3.FORWARD, who, listOf("note")) {
        tap("chat:saved")
        tap("fwd")
        for (f in job.friends) tap("tick:${f.id}")
        tap("sendall")
    }

    fun push(lang: String, app: String, name: String, skin: Skin, who: List<Friend3>, before: String, after: String, home: Home3 = Home3.ROWS) =
        add(lang, app, name, skin, home, Act3.PUSH, who, listOf("push"), before to after) {
            if (home == Home3.GALLERY) tap("share")
            for (f in job.friends) tap("push:${f.id}")
        }

    fun hearts(lang: String, name: String, skin: Skin, who: List<Friend3>) = add(lang, "story", name, skin, Home3.TRAY, Act3.HEART, who, listOf("heart")) {
        for (f in job.friends) {
            tap("story:${f.id}")
            tap("heart")
            tap("close")
        }
    }

    fun replies(lang: String, name: String, skin: Skin, who: List<Friend3>, what: String) = add(lang, "story", name, skin, Home3.TRAY, Act3.STORY_REPLY, who, listOf("reply:$what")) {
        for (f in job.friends) {
            tap("story:${f.id}")
            type(what)
            tap("send")
            tap("close")
        }
    }

    fun comments(lang: String, name: String, skin: Skin, who: List<Friend3>, what: String) = add(lang, "comment", name, skin, Home3.FEED, Act3.COMMENT, who, listOf("comment:$what")) {
        for (f in job.friends) {
            tap("comment:${f.id}")
            type(what)
            tap("send")
            leave()
        }
    }

    fun mails(lang: String, name: String, skin: Skin, who: List<Friend3>, subject: String, body: String) =
        add(lang, "mail", name, skin, Home3.MAILS, Act3.MAIL, who, listOf("mail:$subject/$body")) {
            for (f in job.friends) {
                tap("compose")
                type(f.name, "to")
                tap("hint:${f.id}")
                type(subject, "subject")
                type(body, "body")
                tap("send")
            }
        }

    fun calls(lang: String, name: String, skin: Skin, who: List<Friend3>) = add(lang, "call", name, skin, Home3.CONTACTS, Act3.CALL, who, listOf("call")) {
        for (f in job.friends) {
            tap("ring:${f.id}")
            waits(4_000)
            tap("end")
        }
    }

    fun checkIns(lang: String, name: String, skin: Skin, who: List<Friend3>) = add(lang, "check-in", name, skin, Home3.CONTACTS, Act3.CHECKIN, who, listOf("checkin")) {
        for (f in job.friends) {
            tap("contact:${f.id}")
            tap("checkin")
            leave()
        }
    }
}

private val compose = Skin(Tree.COMPOSE)
private val merged = Skin(Tree.MERGED, sign = Sign.PICTURES)
private val web = Skin(Tree.WEB, send = SendLook.WORD)
private val views = Skin()
private val noIds = Skin(ids = false, sign = Sign.PICTURES)

/** A hundred daily jobs. */
internal val jobs3: List<Job3> = List3().apply {
    // Messengers.
    texts("en", "messenger", "good night to two", views.copy(folders = true), friends("Imogen", "Caleb"), "Sleep well")
    texts("en", "messenger", "a word for five", compose, friends("Priyanka", "Otis", "Gran", "Lou", "Bea Holt"), "Morning sunshine")
    texts("en", "messenger", "other words for each of three", merged.copy(spoken = true), friends("Dad", "Freya", "Silas"), "Took my pills", "Miss you", "Run at six?")
    texts("en", "messenger", "one friend, web page", web, friends("Marguerite"), "Still alive here")
    texts("en", "messenger", "ten friends", views.copy(stories = true, sign = Sign.PICTURES), friends("Ada", "Boris", "Cleo", "Dev", "Esme", "Fitz", "Gwen", "Hugo", "Ivy", "Jude"), "Streak day")
    texts("en", "messenger", "faces in a grid", compose.copy(send = SendLook.STAYS, sign = Sign.NONE), friends("Nana", "Theodore"), "Kettle is on", home = Home3.GRID)
    texts("en", "messenger", "search for him and write", views.copy(handle = true), friends("Rufus Ashby"), "Gate is open", home = Home3.SEARCH)
    texts("en", "messenger", "enter key, three friends", noIds.copy(send = SendLook.ENTER), friends("Mabel", "Kofi", "Stu"), "Coffee?")
    texts("ru", "messenger", "доброе утро четверым", compose.copy(folders = true), friends("Настя", "Гоша", "Бабуля", "Кирилл Панов"), "Доброе утро всем")
    texts("ru", "messenger", "каждому своё", views.copy(sign = Sign.PICTURES, spoken = true), friends("Мамочка", "Ваня"), "Я дошла", "Тренировка в семь")
    texts("ru", "messenger", "страница, трое", web.copy(send = SendLook.STAYS), friends("Таисия", "Егор", "Рита"), "Как спалось?")
    texts("he", "messenger", "לילה טוב לשלושה", views, friends("אמא", "נועם", "שקד"), "לילה טוב לכם")
    texts("he", "messenger", "בוקר טוב לשניים", compose.copy(sign = Sign.PICTURES), friends("סבתא רחל", "עדי"), "קמתי")
    texts("he", "messenger", "חיפוש וכתיבה", merged.copy(send = SendLook.WORD), friends("אביגיל"), "השער פתוח", home = Home3.SEARCH)
    texts("de", "messenger", "Morgengruß an drei", merged.copy(folders = true), friends("Oma", "Fritzi", "Leon Adler"), "Guten Morgen ihr")
    texts("es", "messenger", "buenas noches a dos", compose.copy(handle = true), friends("Abuelita", "Nico"), "Que descanses")
    texts("fr", "messenger", "un mot à trois", views.copy(ids = false, stories = true), friends("Maman", "Clément", "Lison"), "Bien rentré")
    texts("uk", "messenger", "добраніч двом", compose.copy(spoken = true), friends("Матуся", "Остап"), "Добраніч усім")

    // Text messages.
    texts("en", "sms", "home safe, one of two cards", views.copy(sims = true, handle = true), friends("Mother"), "Home now")
    texts("en", "sms", "carpool for three", compose.copy(sims = true, send = SendLook.STAYS), friends("Yolanda", "Pete Marsh", "Ingrid"), "Leaving in ten")
    texts("en", "sms", "from the contacts", views.copy(send = SendLook.WORD), friends("Nurse Holly", "Uncle Ray"), "All good today", home = Home3.CONTACTS)
    texts("en", "sms", "old phone, no ids", noIds.copy(sims = true, sign = Sign.WORDS), friends("Landlady"), "Bins are out", home = Home3.SEARCH)
    texts("ru", "sms", "смс родителям", views.copy(sims = true), friends("Папа", "Мама Оля"), "Всё хорошо")
    texts("ru", "sms", "смс соседке из контактов", merged.copy(sims = true, send = SendLook.STAYS), friends("Соседка Рая"), "Почту забрал", home = Home3.CONTACTS)
    texts("he", "sms", "מסרון לשלושה", compose.copy(sims = true), friends("אבא", "דודה מירי", "רון"), "הגעתי הביתה")
    texts("de", "sms", "SMS an zwei", views.copy(ids = false, sims = true, send = SendLook.WORD), friends("Mama", "Pfleger Kai"), "Alles gut hier")
    texts("es", "sms", "SMS a la vecina", web.copy(sims = true), friends("Vecina Rosa"), "Ya llegué")
    texts("uk", "sms", "смс двом", views.copy(sims = true, sign = Sign.PICTURES), friends("Тато", "Бабуся Ніна"), "Я вдома вже")

    // Mail.
    mails("en", "report to one", views, friends("Mrs Whitcombe"), "Daily count", "Same as before")
    mails("en", "class note to three", compose.copy(accounts = true), friends("Coach Bell", "Ms Ortega", "Principal Lowe"), "Absent", "Tim is ill today")
    mails("en", "web mail to two", web, friends("Greta Olsen", "Sam Pike"), "Log", "Nothing to report")
    mails("ru", "сводка двоим", views.copy(accounts = true), friends("Начальник Орехов", "Бухгалтерия"), "Сводка", "Без изменений")
    mails("he", "דוח יומי", merged, friends("מנהלת דורית"), "דוח", "הכול כרגיל")
    mails("de", "Tagesbericht an zwei", noIds, friends("Frau Lindner", "Herr Voss"), "Bericht", "Keine Vorkommnisse")
    mails("fr", "un mail au bureau", web.copy(accounts = true), friends("Madame Faure"), "Relevé", "Comme hier")

    // Snaps and streaks.
    push("en", "snap", "streaks, a button each, five", compose, friends("Zara", "Kit", "Lenny", "Moe", "Pia"), "Send snap", "Snap sent")
    push("en", "snap", "streaks, ten friends", views, friends("Abe", "Bo", "Cat", "Dot", "Eli", "Flo", "Gus", "Hal", "Ira", "Jo"), "Keep streak", "Streak kept")
    ticks("en", "snap", "a snap for two", merged, Home3.CAMERA, friends("Skye", "Marlon"))
    ticks("en", "snap", "a snap for five", views, Home3.CAMERA, friends("Tilly", "Rex", "Vince", "Una", "Wes"))
    ticks("en", "snap", "a snap for one", compose, Home3.CAMERA, friends("Bestie"))
    push("ru", "snap", "серии для троих", merged, friends("Ксюша", "Димон", "Лера"), "Отправить снимок", "Снимок ушёл")
    ticks("ru", "snap", "снимок для четверых", compose, Home3.CAMERA, friends("Стёпа", "Маруся", "Юля", "Артём"))
    ticks("he", "snap", "תמונה לשלושה", views, Home3.CAMERA, friends("ליהי", "יונתן", "מיקה"))
    push("he", "snap", "רצף לשניים", web, friends("אופיר", "הילה"), "לשלוח רצף", "הרצף נשלח")
    push("fr", "snap", "flammes pour quatre", noIds, friends("Zoé B", "Malo", "Inaya", "Sacha"), "Envoyer la flamme", "Flamme envoyée")
    ticks("es", "snap", "una foto para tres", web, Home3.CAMERA, friends("Vale", "Rodri", "Carmen"))

    // Stories.
    hearts("en", "hearts for three stories", views, friends("Odette", "Miles", "Saffron"))
    replies("en", "a word on two stories", compose, friends("Juno", "Eamon"), "Looking good")
    hearts("en", "a heart, one story", merged, friends("Little Sis"))
    hearts("ru", "сердечки двоим", compose, friends("Арина", "Глебушка"))
    replies("ru", "ответ на историю", views, friends("Ульяна"), "Красота")
    hearts("he", "לבבות לשניים", merged, friends("אלמוג", "טליה"))
    replies("de", "Antwort auf zwei Storys", noIds, friends("Wiebke", "Jannis"), "Toll gemacht")

    // Share sheets.
    ticks("en", "share sheet", "a picture for three", views, Home3.GALLERY, friends("Granddad", "Aunt Cora", "Milo"))
    ticks("en", "share sheet", "a picture for ten", compose, Home3.GALLERY, friends("Ana", "Bill", "Cass", "Dean", "Edie", "Finn", "Gigi", "Hank", "Isa", "Jed"))
    push("en", "share sheet", "a button for each of four", web, friends("Tamsin", "Ned", "Opal", "Vic"), "Send", "Sent", home = Home3.GALLERY)
    push("ru", "share sheet", "по кнопке пятерым", views, friends("Женёк", "Мила", "Паша К", "Регина", "Савва"), "Послать", "Послано", home = Home3.GALLERY)
    ticks("he", "share sheet", "תמונה לשניים", compose, Home3.GALLERY, friends("סבא יוסי", "רוני"))
    ticks("de", "share sheet", "Bild für drei", views.copy(ids = false), Home3.GALLERY, friends("Opa", "Tante Gerda", "Nele"))

    // Groups and channels.
    texts("en", "group", "two groups", views, groups("Hiking crew", "Flat 12"), "I'm in")
    texts("en", "group", "family group, spoken rows", merged, groups("The Hendersons"), "Dinner at eight")
    texts("en", "group", "class channel", compose.copy(folders = true), groups("Year 5 parents", "Swim team", "Allotment"), "Present today")
    texts("ru", "group", "две группы", compose, groups("Наш подъезд", "Дача"), "Свет есть")
    texts("ru", "group", "группа класса", views.copy(folders = true, send = SendLook.STAYS), groups("5Б родители"), "Мы сегодня будем")
    texts("he", "group", "קבוצת המשפחה", views.copy(sign = Sign.PICTURES), groups("משפחת לביא"), "שבת שלום לכולם")
    texts("es", "group", "dos grupos", merged.copy(send = SendLook.STAYS), groups("Los primos", "Pádel martes"), "Voy hoy")
    texts("uk", "group", "група будинку", web, groups("Наш двір", "Батьки 3А"), "Усе спокійно")

    // Work chats.
    texts("en", "work", "stand-up in the channel", compose.copy(accounts = true), groups("#standup"), "Yesterday tickets, today reviews")
    texts("en", "work", "three colleagues", views.copy(accounts = true, send = SendLook.WORD), friends("Ingmar Falk", "Aisha", "Chen Bo"), "At my desk")
    texts("en", "work", "web, two channels", web.copy(accounts = true), groups("#ops-daily", "#support"), "Backups are fine")
    texts("en", "work", "other words for two bosses", merged.copy(accounts = true), friends("Harriet Cole", "Dominic"), "Report is in", "Shift covered")
    texts("ru", "work", "отметка в канале", views.copy(accounts = true), groups("Смена А"), "На месте")
    texts("ru", "work", "двум коллегам", noIds.copy(accounts = true, send = SendLook.STAYS), friends("Инна Львовна", "Рашид"), "Я на связи")
    texts("he", "work", "שלושה מהעבודה", compose.copy(accounts = true, send = SendLook.WORD), friends("גלית", "מוטי שפירא", "ענבר"), "אני במשרד")
    texts("fr", "work", "deux collègues", views.copy(accounts = true, handle = true), friends("Solène Petit", "Karim B"), "Je suis en ligne")

    // Comments.
    comments("en", "a word below two posts", views.copy(asPage = true), friends("Corinne", "Basil"), "Lovely")
    comments("en", "one post, web page", web.copy(asPage = true), friends("Choirmaster Ed"), "Well sung")
    comments("ru", "троим под записью", compose, friends("Злата", "Тимофей", "Нонна"), "Здорово")
    comments("he", "תגובה לשניים", merged.copy(asPage = true), friends("יערה", "בועז"), "איזה יופי")
    comments("es", "comentar a tres", noIds, friends("Itziar", "Pol", "Lucho"), "Qué bonito")

    // Voice, stickers, thumbs, reactions.
    inChat("en", "voice", "a voice note for two", views, Act3.VOICE, friends("Grandpa Lou", "Noor A"))
    inChat("en", "voice", "a voice note, no ids", compose, Act3.VOICE, friends("Ma"))
    inChat("ru", "voice", "голосовое троим", merged, Act3.VOICE, friends("Бабушка Зина", "Лев", "Катюша"))
    inChat("fr", "voice", "un vocal pour deux", views.copy(send = SendLook.STAYS), Act3.VOICE, friends("Papi", "Élodie"))
    inChat("en", "sticker", "a sun for three", views, Act3.STICKER, friends("Poppy", "Rory", "Teagan"))
    inChat("he", "sticker", "מדבקה לשניים", compose, Act3.STICKER, friends("גאיה", "אלון"))
    inChat("uk", "sticker", "наліпка двом", merged, Act3.STICKER, friends("Соломійка", "Данило"))
    inChat("en", "sticker", "thumbs up for four", compose.copy(send = SendLook.STAYS), Act3.THUMB, friends("Mick", "Dora", "Pearl", "Sid"))
    inChat("en", "reaction", "react to two friends", views, Act3.REACT, friends("Lottie", "Emeka"))
    inChat("ru", "reaction", "реакция троим", compose, Act3.REACT, friends("Нюша", "Матвей", "Инга"))
    inChat("de", "reaction", "auf eine Nachricht reagieren", merged, Act3.REACT, friends("Schatz"))

    // Forwarded messages.
    forward("en", "the reminder for two", views, friends("Barnaby", "Lucille"))
    forward("en", "the reminder for four, no ids", compose, friends("Tobias W", "Nell", "Xavier", "Quincy"))
    forward("ru", "напоминание троим", views.copy(sign = Sign.PICTURES), friends("Папуля", "Ярик", "Света Г"))
    forward("he", "תזכורת לאחת", merged, friends("שירלי"))

    // Calls and check-ins.
    calls("en", "ring two", views, friends("Nan", "Brother Will"))
    calls("ru", "звонок бабушке", merged, friends("Бабушка Вера"))
    calls("es", "llamar a dos", compose, friends("Mamá", "Hermano Teo"))
    checkIns("en", "I'm fine, for two", views, friends("Daughter Kim", "Carer Paul"))
    checkIns("uk", "я в порядку", compose, friends("Донечка"))
}.all.withDays()
