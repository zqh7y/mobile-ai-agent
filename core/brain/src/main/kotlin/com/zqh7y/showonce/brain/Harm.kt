package com.zqh7y.showonce.brain

internal object Health {
    val words = WordList(
        "insulin*", "bolus*", "basal*", "dose", "doses", "dosage", "dosing", "infusion", "pump", "pacemaker", "defibrillat*",
        "инсулин*", "болюс*", "базальн*", "доза", "дозу", "дозы", "дозировк*", "инфузи*", "помпа", "помпу", "помпы", "кардиостимулятор*",
        "אינסולין", "בולוס", "באזאל", "בזאל", "מינון", "מנה של אינסולין", "משאבה", "משאבת", "קוצב", "інсулін*", "insulina*",
        "insuline", "dosis", "doz", "dawka", "bomba de insulina", "pompe", "pumpe", "إنسولين", "جرعة",
    )

    /** "Pump class" and "Dose of laughter" are other pages. */
    private val titles = WordList(
        "insulin*", "bolus*", "basal rate*", "infusion pump", "infusion set", "infusion rate", "pacemaker", "defibrillat*", "инсулин*", "болюс*", "базальн* доз*", "базальн* скорост*",
        "кардиостимулятор*",
        "אינסולין", "בולוס", "קוצב לב", "інсулін*", "إنسولين",
    )
    private val past =
        WordList("history", "log", "logbook", "diary", "journal", "истори*", "журнал", "дневник", "היסטוריה", "יומן", "історія", "щоденник", "historial", "historique", "verlauf", "geçmiş")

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
