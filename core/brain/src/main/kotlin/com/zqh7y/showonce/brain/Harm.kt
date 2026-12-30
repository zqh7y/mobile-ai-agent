package com.zqh7y.showonce.brain

internal object Health {
    private val words = WordList(
        "insulin*", "bolus*", "basal*", "dose", "doses", "dosage", "dosing", "infusion", "pacemaker", "defibrillat*", "cpap", "bipap", "neurostimulat*",
        "инсулин*", "болюс*", "базальн*", "доза", "дозу", "дозы", "дозировк*", "инфузи*", "кардиостимулятор*", "сипап",
        "אינסולין", "בולוס", "באזאל", "בזאל", "מינון", "מנה של אינסולין", "קוצב", "סיפאפ", "інсулін*", "insulina*",
        "insuline", "dosis", "doz", "dawka", "bomba de insulina", "إنسولين", "جرعة",
    )

    /** Most of these hang on somebody's body. A few fill a tyre. */
    private val pumps = WordList("pump", "помпа", "помпу", "помпы", "משאבה", "משאבת", "pompe", "pumpe", loose = true)

    /** What else is pumped. It has to stand on the button: a diary of somebody's health has a line about water and one about cycling, too. */
    private val otherPumps = WordList(
        "bike*", "bicycle*", "cycle", "tyre*", "tire*", "ball", "floor", "foot", "hand", "air", "water", "heat", "petrol", "gas", "fuel", "garden", "pool", "sump", "aquarium",
        "велосипед*", "шин", "колес", "водян*", "теплов*", "садов*", "воздушн*", "ручн*", "ножн*", "топливн*",
        "אופניים", "צמיגים", "גלגלים", "מים", "אוויר", "חום", "דלק", "גינה", "בריכה", "רגל", "יד",
        "vélo", "pneus", "à chaleur", "eau", "essence", "jardin", "piscine", "fahrrad", "reifen", "wasser", "garten", "luft",
    )

    /** What is lent or lies in a shed isn't worn. */
    private val sheds = WordList(
        "to borrow", "free to borrow", "borrow the", "lend", "for rent", "to rent", "tools", "взять на время", "одолжить", "прокат*", "инструменты", "להשאלה", "להשאיל", "להשכרה", "כלי עבודה", "інструменти",
        "ausleihen", "werkzeug*", "emprunter", "outils", "herramientas", "prestar",
    )

    /** Then it is one that is worn, whatever else the page says. */
    private val onBody = WordList(
        "insulin*", "bolus*", "basal*", "infusion*", "dose*", "glucose", "blood sugar", "mmol*", "mg dl", "reservoir", "cannula", "diabet*", "patient*", "medic*", "therapy", "implant*", "units",
        "инсулин*", "болюс*", "базальн*", "инфузи*", "доз*", "глюкоз*", "сахар крови", "ммоль*", "резервуар", "канюл*", "диабет*", "пациент*", "терапи*", "медицин*", "имплант*",
        "אינסולין", "בולוס", "באזאל", "בזאל", "מינון", "גלוקוז", "סוכר בדם", "סוכרת", "קנולה", "מטופל*", "טיפול", "רפואי*", "יחידות",
        "insuline", "glukose", "glykose", "diabèt*", "médic*", "medizin*", "therapie", "thérapie", "perfusion", "einheiten", "unités", loose = true,
    )

    /** "Pump class" and "Dose of laughter" are other pages. */
    private val titles = WordList(
        "insulin*", "bolus*", "basal rate*", "infusion pump", "infusion set", "infusion rate", "pacemaker", "cpap", "bipap", "defibrillat*", "инсулин*", "болюс*", "базальн* доз*", "базальн* скорост*",
        "кардиостимулятор*",
        "אינסולין", "בולוס", "קוצב לב", "інсулін*", "إنسولين",
    )
    private val past =
        WordList("history", "log", "logbook", "diary", "journal", "истори*", "журнал", "дневник", "היסטוריה", "יומן", "історія", "щоденник", "historial", "historique", "verlauf", "geçmiş")

    /** Does this button work something that keeps a body going? @param page everything that is written there, only read when it is a pump. */
    fun isMeant(names: List<String>, page: () -> List<String>): Boolean {
        if (names.any(words::matches)) return true
        if (names.none(pumps::matches)) return false
        val all = names + page()
        return all.any(onBody::matches) || names.none(otherPumps::matches) && all.none(sheds::matches)
    }

    /** What is confirmed on such a page goes into a body. What already went in may be read. */
    fun isTitle(title: String): Boolean = titles.matches(title) && !past.matches(title)
}

internal object Locks {
    /** What somebody could walk or drive away through. */
    private val things = WordList(
        "door*", "car", "gate*", "garage*", "vehicle", "trunk", "entrance*", "barrier", "дверь", "двери", "дверью", "дверц*", "машин*",
        "автомобил*", "ворот*", "гараж*", "сигнализаци*", "охран*", "багажник*", "подъезд*", "калитк*", "шлагбаум*", "парадн*", "домофон*", "דלת*", "רכב", "מכונית",
        "שער", "חניה", "מנעול", "אזעקה", "מחסום", "двер*", "під'їзд*", "хвіртк*", "puerta*", "portón", "coche", "porte", "portail", "voiture", "tür", "türe", "haustür", "schranke", "kapı",
        "bariyer", "araba",
        "porta", "portone", "cancello", "drzwi", "brama", "bramę", "furtka", "furtkę", "szlaban", "samochód",
    )

    /** An alarm also wakes people up, and a screen has a lock, too. */
    private val perhaps = WordList("alarm", "lock", "замок", "замка", "авто", "auto", "tor")
    private val opening = WordList(
        "unlock", "open", "disarm", "открыть", "отпереть", "разблокировать", "снять", "отключить", "выключить", "פתח", "פתיחה", "שחרר", "נטרל",
        "בטל", "відкрити", "відчинити", "зняти", "abrir", "ouvrir", "öffnen", "entriegeln", "aç", "apri", "otwórz", "turn off", "disable",
    )
    private val always = WordList("unlock", "disarm", "снять с охраны", "отпереть", "נטרל אזעקה", "ביטול נעילה", "בטל נעילה", "зняти з охорони")
    private val harmless = WordList("auto renew", "auto renewal", "alarm clock", "clock", "будильник*", "שעון מעורר", "screen", "pattern", "bootloader")

    /**
     * Opening a door, a car or an alarm. Closing them is fine. Every text is judged alone: "Unlock front door" stays what it is on a
     * page called "Home screen", and "Turn off" under "Alarm clock" only lets somebody sleep.
     */
    fun opens(names: List<String>, titles: List<String>): Boolean {
        if (names.any { opening.matches(it) && things.matches(it) } || names.any(opening::matches) && titles.any(things::matches)) return true
        if ((names + titles).any(harmless::matches)) return false
        return names.any(always::matches) || names.any { n -> opening.matches(n) && (perhaps.matches(n) || titles.any(perhaps::matches)) }
    }
}

/** Puts another app on the phone. In a shop for apps one word is enough. */
internal object Installing {
    /** They only have one kind of thing, so every word for getting it means the same. */
    private val shops = setOf(
        "com.android.vending", "com.sec.android.app.samsungapps", "com.huawei.appmarket", "com.xiaomi.mipicks", "com.xiaomi.market", "ru.vk.store", "org.fdroid.fdroid", "com.amazon.venezia",
        "com.aurora.store", "com.heytap.market", "com.oppo.market", "com.vivo.appstore", "com.hihonor.appmarket", "com.uptodown", "com.apkpure.aegon", "cm.aptoide.pt",
    )
    private val getting = WordList(*Meaning.INSTALL.words, *Meaning.DOWNLOAD.words)
    private val installing = WordList(*Meaning.INSTALL.words)

    /** In every app. "Установить" also sets an alarm, and "yükle" loads a page. */
    private val clear = WordList("install", "התקן", "התקנה", "installieren", "zainstaluj", "installa", "instalar", "installer")
    private val apps = WordList("app", "apps", "apk", "приложени*", "программ*", "застосун*", "додат*", "програм*", "uygulama*")

    fun isMeant(names: List<String>, titles: List<String>, pkg: String): Boolean {
        if (pkg in shops) return names.any(getting::matches)
        return names.any(installing::matches) && (names.any(clear::matches) || (names + titles).any(apps::matches))
    }
}
