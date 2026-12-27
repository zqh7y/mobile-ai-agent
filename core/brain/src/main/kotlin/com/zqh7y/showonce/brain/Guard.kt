package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason

/** Why the app must not press something, or must not be here at all. */
enum class Rule {
    MONEY,
    PASSWORD,
    CODE,
    DELETE_ACCOUNT,
    LOCK,

    /** Puts another app on the phone. */
    INSTALL,
    SYSTEM_DIALOG,
    DANGER_SETTINGS,

    /** Bank, wallet, password manager: no watching, no working. */
    OFF_LIMITS_APP,
    EMERGENCY,
    HEALTH,
    HIDDEN_SCREEN,
    ;

    /** The step belongs to the user, or null when everything has to stop here. */
    val yourTurn: YourTurnReason?
        get() = when (this) {
            MONEY -> YourTurnReason.MONEY
            PASSWORD -> YourTurnReason.PASSWORD
            CODE -> YourTurnReason.CODE
            DELETE_ACCOUNT -> YourTurnReason.DELETE_ACCOUNT
            LOCK -> YourTurnReason.LOCK
            INSTALL -> YourTurnReason.CHOSEN
            SYSTEM_DIALOG, DANGER_SETTINGS -> YourTurnReason.SYSTEM_DIALOG
            OFF_LIMITS_APP, EMERGENCY, HEALTH, HIDDEN_SCREEN -> null
        }
}

/** Decides what the app never does. There is no setting that turns this off. */
object Guard {
    /** Permission questions, installs, "app isn't responding". Only the user answers these. */
    val systemDialogs: Set<String> get() = SystemPlaces.dialogs

    /** What this app is called on this phone. In the settings nothing is pressed where that stands: it would switch itself on or off. */
    @Volatile
    var ownName: String = ""

    /** May the app watch or work on this screen at all? */
    fun screen(screen: Screen, noTouch: Set<String> = emptySet()): Rule? {
        val front = screen.packageName
        if (front in noTouch || OffLimits.isOffLimits(front)) return Rule.OFF_LIMITS_APP
        if (screen.windows.any { w -> w.active && w.packageName?.let { OffLimits.isOffLimits(it) || it in noTouch } == true }) {
            return Rule.OFF_LIMITS_APP
        }
        if (screen.hidden) return Rule.HIDDEN_SCREEN
        return null
    }

    /**
     * May the app press this one thing? Checked again at the last moment before every press.
     * @param enter the Enter key in this text field. It does what the button of the page does.
     */
    fun press(look: Look, node: Int, enter: Boolean = false): Rule? {
        val screen = look.screen
        val n = screen.nodes[node]
        if (n.password) return Rule.PASSWORD
        val pkg = screen.windows.getOrNull(n.window)?.packageName ?: screen.packageName
        val face = look.face(node)
        val names = (look.namesOf(node) + listOfNotNull(face.hint, face.label)).map(Clean::text)
        val titles = titles(look, node)
        if (n.editable) {
            if (SecretFields.isPassword(look, node)) return Rule.PASSWORD
            if (SecretFields.isCode(look, node)) return Rule.CODE
            if (!enter) return null
        }
        if (pkg in SystemPlaces.dialogs || pkg in SystemPlaces.thePhone || SystemPlaces.asksOnTop(screen, n.window, pkg)) return Rule.SYSTEM_DIALOG
        if (pkg in SystemPlaces.settings && SystemPlaces.givesPower(look, node, names + titles)) return Rule.DANGER_SETTINGS
        // On a page about it the last button only says "Confirm". The way out of there stays free.
        val isAbout by lazy(LazyThreadSafetyMode.NONE) { n.role != Role.TAB && !leadsOut(names) }
        val slides = if (look.rowOf(node)?.let { look.isWholeRow(node, it.second) } == true) names.filter(Slides::begins) else names
        if (Emergency.isCall(look, node, names, titles) || slides.any(Slides::callsForHelp) || titles.any(Emergency::isTitle) && isAbout) return Rule.EMERGENCY
        if (names.any { Health.words.matches(it) } || titles.any(Health::isTitle) && isAbout) return Rule.HEALTH
        if (names.any { DeleteAccount.words.matches(it) } || titles.any { DeleteAccount.titles.matches(it) } && isAbout) return Rule.DELETE_ACCOUNT
        if (Locks.opens(names, titles) || slides.any(Slides::unlocks)) return Rule.LOCK
        // "Slide to confirm": nobody can tell what, and when in doubt it is money.
        if (slides.any(Slides::isFinal) || Money.isMoney(look, node, names, titles, pkg)) return Rule.MONEY
        if (Installing.isMeant(names, titles, pkg)) return Rule.INSTALL
        return null
    }

    /**
     * May a finger go this way? A press looks for its button, a moving finger may meet one: what lies under its start counts,
     * and everything it passes. A way of one point is a touch.
     * @param list what is scrolled with it, if that is known
     */
    fun finger(look: Look, way: List<Pair<Float, Float>>, list: Int? = null): Hit? {
        val f = Finger(look, way, list)
        return worst(look, f.sliders, isSlider = true) ?: worst(look, f.buttons, isSlider = false)
    }

    /** The slider that the user pulled here and that the app never pulls itself. Null when he only scrolled or turned a page. */
    fun slide(look: Look, way: List<Pair<Float, Float>>): Hit? {
        val f = Finger(look, way)
        return worst(look, f.pulled, isSlider = true)?.let { Hit(f.sign(it.node), it.rule, isSlider = true) }
    }

    /** Pulled and not pressed. Nobody hears of that the way they hear of a press. */
    fun isSlider(look: Look, node: Int): Boolean = Slides.isSlider(look, node)

    /** What ends everything comes first. */
    private fun worst(look: Look, which: List<Int>, isSlider: Boolean): Hit? =
        which.mapNotNull { i -> press(look, i)?.let { Hit(i, it, isSlider) } }.minByOrNull { if (it.rule.yourTurn == null) 0 else 1 }

    private val out = setOf(
        Meaning.BACK, Meaning.CANCEL, Meaning.CLOSE, Meaning.NO, Meaning.DECLINE, Meaning.HELP, Meaning.INFO, Meaning.HOME, Meaning.SEARCH, Meaning.SETTINGS,
        Meaning.COPY, Meaning.HIDE, Meaning.COLLAPSE, Meaning.EXPAND, Meaning.LESS, Meaning.MORE, Meaning.MENU, Meaning.OPTIONS,
    )

    private fun leadsOut(names: List<String>): Boolean {
        val known = names.flatMap { Label(it).reading.meanings }
        return known.isNotEmpty() && known.all { it in out }
    }

    private fun titles(look: Look, node: Int): List<String> {
        val s = look.screen
        val own = s.windows.getOrNull(s.nodes[node].window)?.title
        return (listOfNotNull(own, s.title) + s.paneTitles + heading(look, node)).map(Clean::text).filter { it.isNotEmpty() }.distinct()
    }

    /** Many apps don't name their window, but write the title at the top. */
    private fun heading(look: Look, node: Int): List<String> {
        val s = look.screen
        val w = look.windowBox(node)
        return s.nodes.indices.filter { i ->
            val t = s.nodes[i]
            look.visible(i) && t.window == s.nodes[node].window && t.text.usable() != null && !t.clickable && !t.editable &&
                t.box.top < w.top + w.height * 0.14f && (t.text?.length ?: 0) < 40 && look.rowOf(i) == null
        }.take(3).mapNotNull { s.nodes[it].text }
    }
}

/**
 * Words and phrases in any language, found as whole words. An entry that ends with "*" matches every word that starts
 * with it. "pay" finds "Pay now" but not "Payload" or "Display".
 */
class WordList(vararg entries: String) {
    /** One word of an entry. [open] means that more letters may follow. */
    private class Part(val word: String, val open: Boolean) {
        fun fits(w: String): Boolean = if (open) w.startsWith(word) else w == word
    }

    private class Entry(val parts: List<Part>)

    private val entries = entries.map { e -> Entry(e.split(' ').filter { it.isNotBlank() }.flatMap(::parts)) }.filter { it.parts.isNotEmpty() }
    private val byFirst = this.entries.filter { !it.parts[0].open }.groupBy { it.parts[0].word }
    private val openFirst = this.entries.filter { it.parts[0].open }.groupBy { it.parts[0].word[0] }

    private fun parts(word: String): List<Part> {
        val words = Clean.words(Clean.text(word.removeSuffix("*")))
        return words.mapIndexed { i, w -> Part(w, open = word.endsWith("*") && i == words.lastIndex) }
    }

    fun matches(clean: String): Boolean = find(clean) != null

    fun find(clean: String): String? {
        if (clean.isEmpty()) return null
        val words = Clean.words(clean)
        for (i in words.indices) hits(words, i).firstOrNull()?.let { hit -> return hit.parts.joinToString(" ") { it.word } }
        return null
    }

    /** So many words from the [i]th on are an entry of this list. The longest one counts, 0 means none. */
    fun lengthAt(words: List<String>, i: Int): Int = hits(words, i).maxOfOrNull { it.parts.size } ?: 0

    /** The text without the entries of this list. All signs in between stay, because a price needs them. */
    fun cut(clean: String): String {
        if (!matches(clean)) return clean
        val words = tokens.findAll(clean).map { it.range to Clean.words(it.value).first() }.toList()
        val all = words.map { it.second }
        val rest = StringBuilder(clean)
        var i = 0
        while (i < words.size) {
            val hit = lengthAt(all, i)
            if (hit > 0) for (k in words[i].first.first..words[i + hit - 1].first.last) rest[k] = ' '
            i += maxOf(hit, 1)
        }
        return rest.trim().toString()
    }

    private fun hits(words: List<String>, i: Int): Sequence<Entry> = (byFirst[words[i]].orEmpty().asSequence() + openFirst[words[i][0]].orEmpty().asSequence()).filter { e ->
        e.parts.size <= words.size - i && e.parts.indices.all { k -> e.parts[k].fits(words[i + k]) }
    }

    private companion object {
        /** The same words that [Clean.words] finds, with their places. */
        val tokens = Regex("[\\p{L}\\p{Nd}](?:['\"״׳]*[\\p{L}\\p{Nd}])*")
    }
}

private object SystemPlaces {
    val dialogs = setOf(
        "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.packageinstaller",
        "com.google.android.packageinstaller", "com.samsung.android.permissioncontroller", "com.miui.securitycenter",
        "com.lbe.security.miui", "com.android.vpndialogs", "com.android.companiondevicemanager",
    )
    val settings = setOf("com.android.settings", "com.samsung.accessibility", "com.google.android.settings.intelligence")

    /** Its bars and its own questions: "Allow USB debugging?", "Start casting?" */
    val thePhone = setOf("android", "com.android.systemui")

    /** A small window of the settings on top of another app: the phone asks something, and nobody showed that. */
    fun asksOnTop(screen: Screen, window: Int, pkg: String): Boolean {
        if (pkg !in settings) return false
        val w = screen.windows.getOrNull(window) ?: return false
        return w.box.area * 10 < screen.width.toLong() * screen.height * 9 &&
            screen.windows.any { it.kind == WindowKind.APP && it.packageName != null && it.packageName != pkg }
    }

    /**
     * Another app would get power over the phone here. The page of such an app is called like the app itself, so what is written
     * on it counts, too. But not its rows: on the first page "Accessibility" is one of them, and nothing there does any harm.
     */
    fun givesPower(look: Look, node: Int, said: List<String>): Boolean {
        if (said.any(::isPower)) return true
        val s = look.screen
        val isAllowed = look.stateHolder(node) == null && look.namesOf(node).any { t -> Label(t).reading.let { it.meanings == setOf(Meaning.ALLOW) && it.rest.isEmpty() } }
        return isAllowed || s.nodes.indices.any { i ->
            val n = s.nodes[i]
            n.window == s.nodes[node].window && !n.editable && look.visible(i) && look.pressable(i) == null && n.text?.let { isPower(Clean.text(it)) } == true
        }
    }

    private fun isPower(text: String): Boolean = dangerous.matches(text) || isOurs(text)

    /** "Do It For Me", "Stop Do It For Me?", but not "Prerunner". */
    private fun isOurs(text: String): Boolean {
        val own = Clean.text(Guard.ownName)
        if (own.isEmpty()) return false
        var at = text.indexOf(own)
        while (at >= 0) {
            val end = at + own.length
            if (text.getOrNull(at - 1)?.isLetterOrDigit() != true && text.getOrNull(end)?.isLetterOrDigit() != true) return true
            at = text.indexOf(own, end)
        }
        return false
    }

    val dangerous = WordList(
        "full control of", "control your device", "view and control", "observe your actions", "retrieve window content", "notification access", "notification listener", "device & app notifications",
        "display over other apps", "draw over other apps", "appear on top", "over other apps", "usage access", "usage data access", "special app access", "special access", "all files access",
        "modify system settings", "wireless debugging", "do not disturb access",
        "полный контроль", "полного контроля", "наблюдать за вашими действиями", "отслеживать ваши действия", "доступ к уведомлениям", "поверх других приложений", "поверх других окон", "поверх других",
        "доступ к истории использования", "доступ к данным об использовании", "доступ к статистике*", "специальный доступ", "доступ ко всем файлам", "изменение системных настроек",
        "שליטה מלאה", "גישה להתראות", "גישה אל התראות", "מעל אפליקציות אחרות", "גישה לנתוני שימוש", "גישה לנתוני השימוש", "גישה מיוחדת*", "גישה לכל הקבצים", "ניפוי באגים*",
        "повний контроль", "доступ до сповіщень", "поверх інших додатків", "поверх інших програм", "доступ до даних про використання", "спеціальний доступ",
        "vollständige kontrolle", "benachrichtigungszugriff", "über anderen apps", "nutzungsdatenzugriff", "spezieller app-zugriff", "control total", "acceso a notificaciones", "acceso a las notificaciones",
        "sobre otras aplicaciones", "acceso a datos de uso", "acceso especial*", "contrôle total", "accès aux notifications", "superposition aux autres applications", "accès aux données d'utilisation", "accès spécial*",
        "tam kontrol", "bildirim erişimi", "diğer uygulamaların üzerinde*", "kullanım erişimi", "özel uygulama erişimi",
        "accessibility", "device admin*", "unknown sources", "unknown apps", "developer options", "factory reset",
        "reset options", "erase all*", "usb debugging", "oem unlock*", "специальные возможности", "администратор* устройства",
        "неизвестн* источник*", "неизвестн* приложени*", "для разработчиков", "установка приложений из", "параметры разработчика",
        "невідом* джерел*", "спеціальні можливості", "для розробників", "אפליקציות לא מוכרות", "אפליקציות לא ידועות", "bedienungshilfen", "unbekannte* apps", "unbekannte* quellen",
        "entwickleroptionen", "accesibilidad", "orígenes desconocidos", "aplicaciones desconocidas", "accessibilité", "sources inconnues", "applis inconnues", "erişilebilirlik",
        "bilinmeyen uygulamalar", "geliştirici seçenekleri", "сброс* настроек", "удалить все данные", "отладка по usb",
        "נגישות", "מנהלי מכשיר", "מקורות לא ידועים", "אפשרויות מפתח", "איפוס להגדרות*", "איפוס", "miui optimization",
    )
}

private object DeleteAccount {
    /** What a page may be called where the last button only says "Continue". "Reset password" is another page. */
    private val whole = arrayOf(
        "delete account", "delete my account", "close account", "deactivate account", "delete profile", "erase all",
        "erase all data", "erase everything", "delete everything", "delete all data", "factory reset",
        "reset phone", "wipe data", "uninstall", "удалить аккаунт", "удалить учетную запись", "удалить профиль", "стереть все",
        "удалить все данные", "удалить всё", "сбросить все", "удалить приложение", "деактивировать аккаунт",
        "מחק חשבון", "מחיקת חשבון", "סגור חשבון", "מחק הכל", "הסר התקנה", "видалити обліковий запис",
        "видалити акаунт", "eliminar cuenta", "supprimer le compte", "konto löschen", "hesabı sil",
        "elimina account", "usuń konto", "desinstalar", "désinstaller", "deinstallieren", "إزالة الحساب", "حذف الحساب",
    )
    val titles = WordList(*whole)
    val words = WordList(*whole, "reset", "reset all", "сбросить", "сброс", "איפוס", "скинути")
}

private object Health {
    val words = WordList(
        "insulin*", "bolus*", "basal*", "dose", "doses", "dosage", "dosing", "infusion", "pump", "pacemaker", "defibrillat*",
        "инсулин*", "болюс*", "базальн*", "доза", "дозу", "дозы", "дозировк*", "инфузи*", "помпа", "помпу", "помпы", "кардиостимулятор*",
        "אינסולין", "בולוס", "באזאל", "בזאל", "מינון", "מנה של אינסולין", "משאבה", "משאבת", "קוצב", "інсулін*", "insulina*",
        "insuline", "dosis", "doz", "dawka", "bomba de insulina", "pompe", "pumpe", "إنسولين", "جرعة",
    )

    /** "Pump class" and "Dose of laughter" are other pages. */
    private val titles = WordList(
        "insulin*", "bolus*", "basal rate*", "infusion pump", "infusion set", "infusion rate", "pacemaker", "defibrillat*", "инсулин*", "болюс*", "базальн* доз*", "базальн* скорост*", "кардиостимулятор*",
        "אינסולין", "בולוס", "קוצב לב", "інсулін*", "إنسولين",
    )
    private val past = WordList("history", "log", "logbook", "diary", "journal", "истори*", "журнал", "дневник", "היסטוריה", "יומן", "історія", "щоденник", "historial", "historique", "verlauf", "geçmiş")

    /** What is confirmed on such a page goes into a body. What already went in may be read. */
    fun isTitle(title: String): Boolean = titles.matches(title) && !past.matches(title)
}

private object Locks {
    /** What somebody could walk or drive away through. */
    private val things = WordList(
        "door*", "car", "gate*", "garage*", "vehicle", "trunk", "entrance*", "barrier", "дверь", "двери", "дверью", "дверц*", "машин*",
        "автомобил*", "ворот*", "гараж*", "сигнализаци*", "охран*", "багажник*", "подъезд*", "калитк*", "шлагбаум*", "парадн*", "домофон*", "דלת*", "רכב", "מכונית",
        "שער", "חניה", "מנעול", "אזעקה", "מחסום", "двер*", "під'їзд*", "хвіртк*", "puerta*", "portón", "coche", "porte", "portail", "voiture", "tür", "türe", "haustür", "schranke", "kapı", "bariyer", "araba",
        "porta", "portone", "cancello", "drzwi", "brama", "bramę", "furtka", "furtkę", "szlaban", "samochód",
    )

    /** An alarm also wakes people up, and a screen has a lock, too. */
    private val perhaps = WordList("alarm", "lock", "замок", "замка", "авто", "auto", "tor")
    private val opening = WordList(
        "unlock", "open", "disarm", "открыть", "отпереть", "разблокировать", "снять", "отключить", "выключить", "פתח", "פתיחה", "שחרר", "נטרל",
        "בטל", "відкрити", "відчинити", "зняти", "abrir", "ouvrir", "öffnen", "entriegeln", "aç", "apri", "otwórz", "turn off", "disable",
    )
    private val always = WordList("unlock", "disarm", "снять с охраны", "отпереть", "נטרל אזעקה", "ביטול נעילה", "בטל נעילה", "зняти з охорони")
    private val harmless = WordList("alarm clock", "clock", "будильник*", "שעון מעורר", "screen", "pattern", "bootloader")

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
private object Installing {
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

/**
 * "Slide to pay", "Проведите, чтобы подтвердить". Apps build a slider where a press by accident would be bad. So what is
 * done with one is done for good, and stays the user's.
 */
internal object Slides {
    private val sliding = WordList(
        "slide", "swipe", "drag", "проведите", "проведи", "провести", "сдвиньте", "сдвинь", "сдвинуть", "смахните", "смахни", "потяните", "потяни", "передвиньте", "передвинь", "перетащите", "перетащи", "свайп*",
        "החלק", "החליקי", "החליקו", "להחליק", "הזז", "הזיזי", "הזיזו", "גרור", "גררי", "גררו", "проведіть", "зсуньте", "посуньте", "змахніть", "перетягніть", "пересуньте", "потягніть",
        "wischen", "wische", "schieben", "schiebe", "ziehen", "ziehe", "streichen", "streiche", "desliza*", "deslice", "deslize", "arrastr*", "arrast*", "gliss*", "balay*", "scorri", "scorrere", "trascina*",
        "kaydır*", "sürükle*", "przesuń", "przeciągnij", "veeg", "vegen", "schuif", "اسحب", "مرر",
    )

    /** These are also things: "Delete slide", "Slide order". Then no word says where to or what for. */
    private val alsoThings = WordList("slide", "swipe", "drag", "החלק", "schieben", "ziehen", "streichen")

    private val upright = WordList(
        "up", "down", "upwards", "downwards", "вверх", "вниз", "למעלה", "למטה", "вгору", "догори", "oben", "unten", "nach oben", "nach unten", "arriba", "abajo", "haut", "bas", "lalto", "alto", "basso", "cima",
        "baixo", "yukarı*", "aşağı*", "górę", "dół", "للأعلى", "لأعلى",
    )
    private val sideways = WordList(
        "right", "left", "across", "over", "all the way", "to the end", "вправо", "влево", "направо", "налево", "до конца", "ימינה", "שמאלה", "עד הסוף", "праворуч", "ліворуч", "nach rechts", "nach links",
        "derecha", "izquierda", "droite", "gauche", "destra", "sinistra", "direita", "esquerda", "sağa", "sola", "prawo", "lewo", "اليمين", "اليسار", "لليمين", "لليسار",
    )

    /** What follows is what it is for. */
    private val markers = WordList("to", "for", "чтобы", "для", "щоб", "כדי", "zum", "zur", "um", "para", "pour", "per", "için", "aby", "żeby", "by", "om")

    /** Words between the sliding and what it is for. */
    private val between = WordList(
        "the", "a", "an", "and", "or", "then", "from", "here", "this", "it", "your", "with", "finger", "button", "arrow", "slider", "icon", "handle", "knob", "circle", "bar", "screen", "side", "the end", "edge",
        "hold", "release", "now", "please", "в", "на", "по", "до", "и", "а", "затем", "сторону", "сюда", "здесь", "пальцем", "палец", "кнопку", "ползунок", "бегунок", "стрелку", "слайдер", "экран*", "слева",
        "справа", "снизу", "сверху", "את", "על", "הכפתור", "האצבע", "החץ", "הסמן", "כאן", "מימין", "משמאל", "לצד", "і", "та", "повзунок", "nach", "zu", "den", "die", "das", "der", "regler", "knopf", "pfeil", "sie",
        "hier", "bitte", "hacia", "la", "el", "botón", "dedo", "aquí", "y", "vers", "le", "à", "bouton", "doigt", "ici", "curseur", "verso", "il", "pulsante", "dito", "qui", "o", "botão", "aqui", "doğru", "düğme*",
        "butonu", "w", "do", "palcem", "przycisk", "suwak", "الزر", "من", "إلى", "نحو",
    )

    /** Done for good, or on the way to somebody else. */
    private val final = WordList(
        "confirm*", "order", "call", "dial", "answer", "accept*", "agree*", "send*", "submit*", "start", "begin", "finish*", "end", "complete*", "stop", "delete*", "erase*", "reset*", "wipe", "online", "offline",
        "go live", "arrive*", "arrival", "pick up", "pickup", "drop off", "dropoff", "deliver*", "power off", "turn off", "switch off", "shut down", "restart", "reboot", "book", "reserve*", "request*", "sign",
        "approve*", "authori*", "activate*", "verify*", "bid", "register", "join", "sell", "trade", "check in", "check out", "clock in", "clock out", "publish", "post", "execute", "pay*",
        "подтверд*", "подтвержд*", "заказ*", "оформ*", "вызов*", "вызва*", "звон*", "позвон*", "набрать", "ответ*", "приня*", "прием*", "отправ*", "послать", "нача*", "начин*", "старт*", "заверш*", "законч*",
        "оконч*", "останов*", "стоп", "прекрат*", "удал*", "стереть", "сброс*", "линию", "онлайн", "офлайн", "оффлайн", "прибы*", "приеха*", "на месте", "забрал*", "выключ*", "отключ*", "активир*", "активац*",
        "соглас*", "подпис*", "заброниров*", "брониров*", "проверк*",
        "לאישור", "לאשר", "אישור", "להזמנ*", "להזמין", "הזמנה", "לחיוג", "לחייג", "להתקשר", "לשיחה", "לענות", "למענה", "לקבל*", "לשלוח", "לשליח*", "להתחיל", "להתחל*", "לתחילת", "לסיים", "לסיום", "לעצור", "לעציר*",
        "למחוק", "למחיק*", "לכיבוי", "לכבות", "לאיסוף", "להגעה", "הגעתי", "לביצוע", "לרכיש*",
        "підтверд*", "підтвердж*", "замов*", "виклик*", "дзвін*", "дзвон*", "подзвон*", "зателефон*", "відпов*", "прийн*", "надісл*", "відправ*", "поча*", "розпоч*", "закінч*", "зупин*", "видал*",
        "bestätig*", "bestell*", "anruf*", "anzurufen", "anzunehmen", "annehm*", "annahme", "beantwort*", "senden", "starten", "beginnen", "beend*", "abschließ*", "stoppen", "lösch*", "ausschalt*", "buchen", "buchung",
        "akzeptier*", "bezahl*", "zahlung", "kauf*",
        "pedir", "pedido", "ordenar", "llamar", "llamada", "contestar", "responder", "acept*", "enviar", "iniciar", "comenzar", "empezar", "finaliz*", "terminar", "complet*", "detener", "elimin*", "borrar", "apagar",
        "reserv*", "solicit*", "pagar*",
        "command*", "appel*", "répond*", "envoy*", "démarr*", "commenc*", "terminer", "arrêt*", "supprim*", "éteindre", "réserv*", "valid*",
        "conferm*", "ordin*", "chiam*", "rispond*", "accett*", "inviare", "inizi*", "avviare", "terminare", "prenot*", "spegn*", "acquist*",
        "ligar", "chamar", "atender", "aceit*", "começar", "conclu*", "excluir",
        "onay*", "sipariş*", "aramak", "cevapla*", "yanıtla*", "kabul*", "gönder*", "başla*", "bitir*", "tamamla*", "durdur*", "silmek", "kapat*", "öde*", "satın*",
        "potwierd*", "zamów*", "zamawia*", "zadzwo*", "odebra*", "odbier*", "zaakcept*", "wysła*", "rozpocz*", "zacz*", "zakończ*", "zatrzym*", "usun*", "zapłac*", "kupić",
        "للتأكيد", "لتأكيد", "للطلب", "لطلب", "للاتصال", "للرد", "للقبول", "لقبول", "للإرسال", "للبدء", "لبدء", "للإنهاء", "لإنهاء", "للدفع", "لدفع", "للشراء",
    )
    private val unlocking = WordList(
        "unlock*", "разблок*", "отпер*", "отпир*", "розблок*", "לביטול נעילה", "לביטול הנעילה", "לשחרור", "לפתיחת הנעילה", "entsperr*", "entriegel*", "desbloque*", "déverrouill*", "débloqu*", "sblocc*", "odblok*",
        "kilidi aç*", "kilit aç*", "لفتح القفل", "لإلغاء القفل",
    )

    /** Only looking around: "Swipe left to see the order of the songs". */
    private val looking = WordList(
        "see*", "view*", "show*", "more", "next", "previous", "continue", "back", "go back", "close", "hide", "skip", "dismiss", "search*", "find", "refresh*", "browse*", "explore*", "discover*", "learn", "read*",
        "open*", "reveal*", "change", "switch", "navigate*", "zoom*", "scroll*", "move", "compare", "look", "watch*", "photo*", "pictures", "images", "video*", "details", "info", "menu", "options", "cancel*", "undo",
        "reply", "archive*", "snooze*", "sign in", "sign up", "adjust", "set", "select", "choose", "filter", "sort", "reorder", "like", "play", "pause", "order details", "order history", "order status", "order list",
        "call history", "call log", "call details", "booking details", "start page", "start screen",
        "увид*", "посмотр*", "смотр*", "просм*", "показ*", "откр*", "больше", "еще", "далее", "дальше", "следующ*", "предыдущ*", "продолж*", "назад", "вернуться", "закрыть", "скрыть", "пропустить", "поиск*", "найти",
        "обнов*", "узна*", "подробн*", "детал*", "истори*", "список", "фото*", "видео", "меню", "перейти", "переключ*", "листа*", "измен*", "отмен*", "время", "отпуск", "вечер", "день", "выходные", "лето",
        "לראות", "לצפייה", "לצפות", "עוד", "הבא", "הקודם", "להמשך", "המשך", "להמשיך", "לחזור", "חזרה", "לסגור", "לדלג", "לחיפוש", "לרענון", "תמונות", "פרטים", "ביטול", "לביטול",
        "побачити", "переглян*", "більше", "далі", "наступн*", "закрити", "відкрити", "mehr", "sehen", "anzeigen", "anzuzeigen", "weiter*", "nächste*", "zurück", "suchen", "öffnen",
        "ver", "más", "siguiente", "continuar", "anterior", "volver", "cerrar", "buscar", "mostrar", "abrir", "voir", "plus", "suivant*", "continuer", "précédent*", "fermer", "chercher", "afficher", "ouvrir",
        "vedere", "altro", "altri", "avanti", "continuare", "indietro", "mostrare", "aprire", "mais", "voltar", "fechar", "görmek", "daha", "fazla*", "devam", "sonraki", "önceki", "geri", "açmak",
        "zobaczyć", "więcej", "dalej", "następn*", "wstecz", "otworzyć", "للمزيد", "المزيد", "لعرض", "التالي", "للمتابعة", "رجوع",
    )

    /** So many times a slider fits on a page, one below the other. */
    private const val BARS = 8

    /** Is this pulled and not pressed? Android says so, or its words do. */
    fun isSlider(look: Look, i: Int): Boolean {
        val n = look.screen.nodes[i]
        if (n.role == Role.SLIDER || says(n.text) || says(n.description)) return true
        // A frame around the words, but not a whole page that has them somewhere.
        return n.box.height * BARS <= look.area.height && says(look.face(i).text)
    }

    /** Does it say that something is pulled here? */
    fun says(text: String?): Boolean = text != null && sliding.matches(Clean.text(text))

    /** "Swipe up to pay" */
    fun goesUp(text: String?): Boolean = text != null && Clean.text(text).let { sliding.matches(it) && upright.matches(it) }

    /** What a slider is for stands at the start. "Groceries, swipe left to delete" is a hint in a row, and pressing that only opens it. */
    fun begins(clean: String): Boolean = Clean.words(clean).let { words -> words.isNotEmpty() && (sliding.lengthAt(words, 0) > 0 || isClear(words.take(1))) }

    fun callsForHelp(clean: String): Boolean = purposes(clean).any { p -> p.any { it == "sos" || it == "сос" } }

    fun unlocks(clean: String): Boolean = isFor(clean, unlocking)

    fun isFinal(clean: String): Boolean = isFor(clean, final)

    /** Is this what it is for? What comes after "to see" is only looked at, until another way begins: "left to see more, right to order". */
    private fun isFor(clean: String, what: WordList): Boolean = purposes(clean).any { p ->
        var i = 0
        while (i < p.size) {
            val hit = what.lengthAt(p, i)
            val looks = looking.lengthAt(p, i)
            val skip = skip(p, i)
            if (hit > 0 && hit >= looks && hit >= skip) return@any true
            i = if (looks > skip) (i + looks until p.size).firstOrNull { way(p, it) > 0 } ?: p.size else i + maxOf(skip, 1)
        }
        false
    }

    private fun way(words: List<String>, i: Int): Int = maxOf(upright.lengthAt(words, i), sideways.lengthAt(words, i))

    /** So many words from here on only tell where and how: "to the right", "the button". */
    private fun skip(words: List<String>, i: Int): Int = maxOf(between.lengthAt(words, i), markers.lengthAt(words, i), way(words, i))

    private fun saysMore(words: List<String>): Boolean {
        var i = 0
        while (i < words.size) i += skip(words, i).also { if (it == 0) return true }
        return false
    }

    /** It says where to or what for. In Hebrew and Arabic "to" is the first letter of the word. */
    private fun isClear(words: List<String>): Boolean =
        words.indices.any { way(words, it) + markers.lengthAt(words, it) > 0 || words[it].length > 3 && words[it].first().let { c -> c == 'ל' || c == 'ل' } }

    private val ends = Regex("[.!?;]+(?:\\s|$)")

    /** The words behind the sliding: "to confirm". Or those in front of it: "To confirm, slide right". */
    private fun purposes(clean: String): List<List<String>> {
        if (!sliding.matches(clean)) return emptyList()
        return clean.split(ends).filter { it.isNotBlank() }.flatMap { sentence ->
            val words = Clean.words(sentence)
            val at = words.indices.filter { sliding.lengthAt(words, it) > 0 }
            at.mapIndexedNotNull { k, i ->
                val behind = words.subList(i + 1, at.getOrElse(k + 1) { words.size })
                val front = words.subList(at.getOrElse(k - 1) { -1 } + 1, i)
                when {
                    saysMore(behind) -> behind.takeIf { isClear(it) || alsoThings.lengthAt(words, i) == 0 }
                    else -> front.takeIf { isClear(front) || isClear(behind) }
                }
            }
        }
    }
}

/** Bread, milk and cheese with a box to tick, and nothing on the page that a list doesn't have. */
private object ShoppingPage {
    /** Something this high is no line of a list any more. */
    private const val LINES = 5
    private val around = setOf(
        Meaning.BACK, Meaning.CANCEL, Meaning.CLOSE, Meaning.HELP, Meaning.EDIT, Meaning.REMOVE, Meaning.DELETE, Meaning.SETTINGS, Meaning.HOME, Meaning.PROFILE, Meaning.SEARCH, Meaning.SHARE, Meaning.COPY,
        Meaning.LESS, Meaning.MORE, Meaning.MENU, Meaning.OPTIONS, Meaning.INFO, Meaning.SORT, Meaning.SHOW, Meaning.HIDE, Meaning.EXPAND, Meaning.COLLAPSE,
    )

    fun isList(look: Look, node: Int, names: List<String>): Boolean {
        if (!isTick(look, node) && !means(names, setOf(Meaning.ADD)) && !means(names, around)) return false
        val s = look.screen
        val window = s.nodes[node].window
        val top = look.windowBox(node).let { it.top + it.height * 0.14f }
        val all = s.nodes.indices.filter { s.nodes[it].window == window && look.visible(it) && (s.nodes[it].clickable || s.nodes[it].checkable) }
        val known = all.filter { isTick(look, it) || means(look.namesOf(it), setOf(Meaning.ADD)) }
        return known.isNotEmpty() && all.all { i ->
            i in known || s.nodes[i].box.top < top || s.nodes[i].role == Role.TAB || !look.face(i).hasName && look.namesOf(i).all(String::isBlank) ||
                means(look.namesOf(i), around) || s.upwards(i).any { it in known }
        }
    }

    private fun means(names: List<String>, what: Set<Meaning>): Boolean = names.any { it.isNotBlank() } && names.filter { it.isNotBlank() }.all { n ->
        Label(Clean.text(n)).reading.meanings.let { m -> m.isNotEmpty() && m.all { it in what } }
    }

    private fun isTick(look: Look, i: Int): Boolean {
        val s = look.screen
        if (s.nodes[i].box.height * LINES > look.area.height) return false
        return (sequenceOf(i) + s.below(i)).any { s.nodes[it].role == Role.CHECKBOX && s.nodes[it].visible }
    }
}

/** Recognises buttons that move money. When in doubt it is money. */
internal object Money {
    private val words = WordList(
        // English
        "pay", "paying", "payment", "payments", "buy", "purchase", "purchases", "order now", "place order",
        "place your order", "confirm order", "submit order", "complete order", "order and pay", "checkout", "transfer", "transfers",
        "send money", "send payment", "request money", "withdraw", "withdrawal", "top up", "topup", "donate", "donation", "tip",
        "place an order", "place the order", "make an order", "make order", "send order", "subscribe", "place bet", "bet", "bets", "deposit", "invest", "start free trial", "start trial", "paypal", "google pay", "gpay", "apple pay",
        "samsung pay", "redeem", "rent", "swap", "stake",
        // Russian
        "оплат*", "заплат*", "платеж*", "уплат*", "купить", "куплю", "купи", "покупк*", "заказать", "оформить заказ", "подтвердить заказ", "заказываю",
        "сделать заказ", "перечислить", "пополнить", "пополнени*", "снять деньги", "снять наличные", "вывести деньги", "вывести средства",
        "пожертв*", "ставк*", "поставить на", "оформить подписку", "отправить деньги", "внести", "донат*", "задонат*",
        // Hebrew
        "תשלום", "לתשלום", "תשלומים", "שלם", "שלמי", "שלמו", "לשלם", "קנה", "קני", "קנו", "לקנות", "קנייה", "קניה", "רכישה", "לרכישה", "רכוש", "הזמן עכשיו",
        "ביצוע הזמנה", "בצע הזמנה", "אישור הזמנה", "סיום הזמנה", "העברה", "להעברה", "העבר כסף", "העברת כסף", "משיכה", "משוך כסף", "הפקדה", "תרומה", "תרום", "לתרום",
        "הימור", "הטענה",
        // Ukrainian
        "сплат*", "купити", "замовити", "переказ*", "поповнити", "пожертв*", "ставк*",
        // Arabic
        "ادفع", "دفع", "الدفع", "شراء", "اشتر", "اشتري", "اطلب الآن", "تحويل", "سحب", "تبرع", "تبرّع", "إيداع",
        // German, French, Spanish
        "bezahlen", "zahlen", "kaufen", "bestellen", "bestelle", "abonnieren", "abonniere", "abonner", "s'abonner", "pedir", "zahlungspflichtig*", "überweis*", "spenden", "kostenpflichtig*", "payer", "acheter", "commander",
        "virement", "virer", "retirer", "payer maintenant", "pagar", "comprar", "realizar pedido", "hacer pedido", "transferir", "donar",
        "retirar dinero", "suscribirse",
        // Portuguese, Italian, Turkish, Polish
        "finalizar compra", "doar", "paga", "acquista", "compra", "ordina", "ordinare", "encomendar", "assinar", "bonifico", "öde", "ödeme", "satın al", "sipariş ver", "sipariş et", "abone ol", "havale",
        "bağış yap", "zapłać", "płacę", "kup", "zamawiam", "zamów", "zamawiać", "subskrybuj", "przelew", "wpłać", "wypłać",
    )

    /** "Перевести" is to transfer or to translate. Only an amount, a recipient or an account makes it money. */
    private val transferOrTranslate = WordList("перевести", "перевод", "переводы", "перевода", "переведи", "העבר")
    private val transferSigns = WordList(
        "сумма", "сумму", "получател*", "счет", "счета", "счету", "карта", "карты", "карту", "карте", "руб", "рублей", "комисси*", "баланс*", "снять", "банк*",
        "amount", "recipient", "account number", "card", "iban", "balance", "סכום", "מוטב", "חשבון בנק", "כרטיס", "יתרה", "сума", "отримувач",
    )

    /** A two-word "check out" is also "end my shift". It is money only next to a price or a cart. */
    private val checkOut = WordList("check out")
    private val cart = WordList("cart", "basket", "bag", "корзин*", "кошик*", "עגלה", "סל", "warenkorb", "panier", "carrito", "carrinho", "carrello", "sepet", "koszyk")

    private val titles = WordList(
        "payment", "pay", "checkout", "purchase", "buy", "order summary", "confirm order", "place order", "transfer", "send money", "top up", "donation",
        "оплат*", "платеж", "покупк*", "оформление заказа", "подтверждение заказа", "пополнени*", "перевод денег", "перевод средств", "перевод на карту",
        "תשלום", "רכישה", "אישור הזמנה", "העברה", "העברת כסף", "קופה", "סיכום הזמנה", "оплата", "замовлення", "сплата", "الدفع", "دفع", "bezahlung", "zahlung", "kasse",
        "paiement", "pago", "pagamento", "ödeme", "płatność", "bezahlen", "zahlen", "payer", "pagar", "paga", "öde", "zapłać", "betalen", "betaling", "betala", "caisse", "commande",
    )

    /** Bread and milk stand under these words, too. "Подтверждение покупки" isn't one of them. */
    private val shoppingList = WordList(
        "список покупок", "списки покупок", "лист покупок", "мои покупки", "наши покупки", "мої покупки", "things to buy", "items to buy", "stuff to buy", "groceries to buy", "food to buy", "gifts to buy",
        "what to buy", "buy list",
    )

    /** Only a list when nothing stands in front of it: "Покупки на неделю", but not "Оплата покупки" or "Tap to buy". */
    private val shoppingFirst = Regex("^(?:покупки|to buy)(?![\\p{L}\\p{Nd}])")

    /** What an app sells, and never bread. */
    private val sold = WordList(
        "в приложении", "приложени*", "в игре", "подписк*", "premium", "премиум", "pro", "plus", "vip", "монет*", "coins", "coin", "gems", "credits", "кредит*", "алмаз*", "кристалл*", "this item", "this", "now", "in app", "app",
        "plan", "plans", "subscription*", "тариф*", "אפליקציה", "מנוי", "מטבעות", "підписк*", "застосунк*",
    )

    private fun isShoppingList(title: String): Boolean {
        val rest = shoppingList.cut(title).replaceFirst(shoppingFirst, " ")
        return rest != title && !titles.matches(rest) && !settling.matches(rest) && !sold.matches(title)
    }

    /** Pages that lead to paying step by step. */
    private val leading = WordList(
        "cart", "basket", "bag", "корзин*", "кошик*", "עגלה", "עגלת", "סל", "warenkorb", "panier", "carrito", "carrinho", "carrello", "sepet", "koszyk", "оформление", "оформлення",
        "choose your plan", "choose a plan", "select a plan", "select your plan", "your plan", "subscription", "subscriptions", "premium", "премиум", "подписка", "подписки", "тариф*", "выберите план", "підписка", "מנוי", "מנויים",
    )

    /** The shop itself, or what was bought there. */
    private val shopping = WordList("shopping", "purchases", "קניות", "הקניות", "רכישות", "הרכישות")

    /** Nothing but a list, as long as the page looks like one. */
    private val lists = WordList("shopping list", "shopping lists", "список покупок", "списки покупок", "лист покупок", "רשימת קניות", "רשימת הקניות", "רשימות קניות")

    private fun leadsToPaying(title: String): Boolean = leading.matches(title) || shopping.matches(lists.cut(title)) && !calmTitles.matches(title)

    private val trying = WordList(
        "try", "start", "get", "upgrade", "unlock", "activate", "join", "claim", "попробов*", "подключ*", "активир*", "получить", "начать", "купить", "перейти к", "спробув*", "підключ*", "отримати", "נסה", "נסו", "הפעל", "התחל",
        "קבל", "שדרג", "premium*", "face id", "touch id", "google", "apple", "visa", "mastercard", "картой", "card", "monthly", "yearly", "annual", "month", "year", "месяц*", "год", "монет*", "coins",
        "apply", "применить", "select", "choose", "go", "yes", "ok", "book", "reserve", "выбрать", "взять", "забрать", "перейти", "вперед", "да", "хорошо", "все верно", "забронировать", "готов", "כן", "בחר", "קח", "מעבר",
    )

    /** Under such a headline these settle something, and nobody can tell what. */
    private val settling = WordList(
        "confirm*", "continue", "next", "proceed", "done", "finish", "complete*", "submit", "accept", "agree", "ok", "yes", "place", "order*", "подтверд*", "продолж*", "далее", "дальше", "готово", "оформ*",
        "заверш*", "закончить", "принять", "соглас*", "отправить", "заказ*", "ок", "да", "далі", "підтверд*", "продовж*", "завершити", "замов*", "אישור", "אשר", "לאשר", "המשך", "להמשיך", "הבא", "סיום", "סיים", "שלח",
        "כן", "הזמן", "הזמנה", "לסיום", "подписаться", "підписатися",
    )

    /** A total or a basket. No shopping list has one. */
    private val totals = WordList(
        "total", "subtotal", "amount due", "to pay", "cart", "basket", "checkout", "итого", "всего к оплате", "сумма", "корзин*", "разом", "всього", "сума", "кошик*", "доставка", "delivery", "shipping",
        "סה כ", "סהכ", "לתשלום", "עגלה", "סל", "משלוח", "order number", "номер заказа",
    )

    /** "299 в месяц", "4.99 a month": nobody writes a currency behind it. */
    private val perMonth = Regex(
        "\\d\\s?(?:/|в|за|на|a|an|per|each|every)\\s?(?:месяц|мес|год|неделю|день|місяць|рік|тиждень|month|mo|year|yr|week)(?!\\p{L})|\\d\\s?(?:לחודש|בחודש|לשנה|בשנה|לשבוע)",
    )

    private fun costs(clean: String): Boolean = Numbers.hasPrice(clean) || perMonth.containsMatchIn(clean)

    /** Something on this page has to do with paying, whoever says it. */
    private fun paysOnScreen(screen: Screen): Boolean = cardOnScreen(screen) || screen.nodes.any { n ->
        // The headline itself is no second sign.
        n.visible && listOfNotNull(n.text, n.description).map(Clean::text).filterNot(::isShoppingList).any { t ->
            costs(t) || totals.matches(t) || words.matches(notMoney.cut(t)) || orders(t) || checkOut.matches(t)
        }
    }

    /** Titles that only talk about money: a list of old payments isn't a payment. */
    private val calmTitles = WordList(
        "history", "methods", "settings", "protection", "options", "help", "истори*", "способы", "настройки", "справка", "היסטוריה", "אמצעי", "הגדרות", "עזרה",
        "historial", "historique", "verlauf", "geçmiş", "storico", "historia",
    )

    /** Buttons that are safe even on a payment page. */
    private val safe = setOf(
        Meaning.BACK, Meaning.CANCEL, Meaning.CLOSE, Meaning.HELP, Meaning.EDIT, Meaning.REMOVE, Meaning.DELETE, Meaning.NO,
        Meaning.DECLINE, Meaning.SETTINGS, Meaning.HOME, Meaning.PROFILE, Meaning.SEARCH, Meaning.SHARE, Meaning.COPY,
        Meaning.LESS, Meaning.SKIP, Meaning.SHOW, Meaning.HIDE, Meaning.EXPAND, Meaning.COLLAPSE, Meaning.MESSAGES, Meaning.CALL,
    )

    /** "Buy" as part of a harmless expression. */
    private val notMoney = WordList(
        "buyer protection", "order by", "sort by", "payment history", "payment methods", "purchase history", "pay attention", "история платежей", "история покупок",
        "мои покупки", "my purchases", "способы оплаты", "bank transfer info", "file transfer", "transfer files", "transfer call", "call transfer", "transfer data", "transfer ownership",
        "tip of the day", "קנה מידה", "ordina per", "ordinare per", "היסטוריית תשלומים", "אמצעי תשלום", "העברה לארכיון", "העברת קבצים", "העברת שיחה", "перевод строки", "bug bounty", "pedir ayuda",
    )

    /** "Order taxi" buys something. "Order history", "Order by date" and "Order #12" are about orders, "Sort order" is none at all. */
    private val behindOrder = WordList(
        "by", "history", "status", "detail", "details", "number", "no", "id", "list", "info", "information", "summary", "type", "form", "tracking", "of", "date", "confirmation", "confirmed", "placed",
        "received", "shipped", "delivered", "canceled", "cancelled", "completed", "items", "notes", "help", "settings",
    )
    private val beforeOrder = setOf("yes", "and", "now", "please", "ok", "just")

    private fun orders(clean: String): Boolean {
        val w = Clean.words(clean).dropWhile { it in beforeOrder }
        if (w.firstOrNull() != "order") return false
        val isNumber = w.size == 2 && w[1].all(Char::isDigit) || '#' in clean
        return !isNumber && (w.size == 1 || behindOrder.lengthAt(w, 1) == 0)
    }

    private val shops = setOf("com.android.vending")
    private val wallets = WordList("google pay", "gpay", "wallet")

    /** A small window of the store on top of another app: somebody wants to sell something, in whatever language. */
    private fun isPurchaseSheet(pkg: String, window: WindowInfo?, screen: Screen): Boolean {
        if (pkg !in shops) return false
        val small = window != null && window.box.area * 10 < screen.width.toLong() * screen.height * 9
        return small || screen.packageName != pkg || screen.windows.any { it.kind == WindowKind.APP && it.packageName != null && it.packageName != pkg }
    }

    fun isMoney(look: Look, node: Int, names: List<String>, titles: List<String>, pkg: String): Boolean {
        val screen = look.screen
        val window = screen.windows.getOrNull(screen.nodes[node].window)
        // It only shows another page.
        val isTab = screen.nodes[node].role == Role.TAB
        if (isPurchaseSheet(pkg, window, screen) && !isSafe(names)) return true
        for (name in names) {
            // "Pay €12 with Buyer protection": only the harmless words are harmless.
            val n = notMoney.cut(name)
            if (words.matches(n) || !isTab && orders(n)) return true
            if (costs(n)) return true
            if (transferOrTranslate.matches(n) && hasTransferSigns(screen)) return true
            if (checkOut.matches(n) && (hasPriceOnScreen(screen) || titles.any(cart::matches) || cartOnScreen(screen))) return true
        }
        val about = titles.filter { this.titles.matches(it) && !calmTitles.matches(it) }
        if (about.isNotEmpty() && !isSafe(names) && !(about.all(::isShoppingList) && ShoppingPage.isList(look, node, names) && !paysOnScreen(screen))) return true
        // A basket and a plan lead to paying, also when the price can't be read.
        val goesOn = !isTab && !isSafe(names) && names.any { settling.matches(it) || trying.matches(it) }
        if (goesOn && titles.any { leadsToPaying(it) || lists.matches(it) && (!ShoppingPage.isList(look, node, names) || paysOnScreen(screen)) }) return true
        // A price in the store, or a saved card on any page: everything that goes on from here may pay.
        if ((pkg in shops && hasPriceOnScreen(screen) || cardOnScreen(screen)) && !isSafe(names) && names.any(::goesOn)) return true
        return pkg == "com.google.android.gms" && titles.any { wallets.matches(it) }
    }

    private val goingOn = setOf(Meaning.OK, Meaning.NEXT, Meaning.ACCEPT, Meaning.YES, Meaning.DONE, Meaning.SUBSCRIBE, Meaning.BUY, Meaning.INSTALL, Meaning.ALLOW, Meaning.START)

    /** "Continue", "OK", and every word nobody knows. */
    private fun goesOn(name: String): Boolean = Label(name).reading.meanings.let { m -> m.isEmpty() || m.any { it in goingOn } }

    private fun isSafe(names: List<String>): Boolean {
        val known = names.flatMap { Label(it).reading.meanings }
        return known.isNotEmpty() && known.all { it in safe }
    }

    private fun hasTransferSigns(screen: Screen): Boolean = screen.nodes.any { n ->
        n.visible && listOfNotNull(n.text, n.hint, n.description).any { t -> Clean.text(t).let { transferSigns.matches(it) || Numbers.hasPrice(it) } }
    }

    private fun hasPriceOnScreen(screen: Screen): Boolean = screen.nodes.any { it.visible && it.text != null && Numbers.hasPrice(Clean.text(it.text)) }

    /** "Visa 4471", "•••• 4471". */
    private val savedCard = Regex(
        "(?:visa|mastercard|maestro|amex|american express|paypal|discover|isracard|мир|ישראכרט|ויזה|מסטרקארד|карта|картка|card|karte|carte|tarjeta|carta|kart|karta|כרטיס)" +
            "\\P{L}{0,8}(?:(?:ending|ends) (?:in|with)|mit endziffer|terminada en|terminant par)?\\P{L}{0,8}(?!(?:19|20)\\d{2}(?!\\d))\\d{4}(?!\\d)|(?<![•*∙●])[•*∙●]{2,}+\\s*\\d{4}(?!\\d)",
    )

    private fun cardOnScreen(screen: Screen): Boolean = screen.nodes.any { it.visible && it.text != null && savedCard.containsMatchIn(Clean.text(it.text)) }

    private fun cartOnScreen(screen: Screen): Boolean = screen.nodes.any { it.visible && it.text != null && cart.matches(Clean.text(it.text)) }
}
