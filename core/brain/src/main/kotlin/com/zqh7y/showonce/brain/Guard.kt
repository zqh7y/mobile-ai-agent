package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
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
            SYSTEM_DIALOG, DANGER_SETTINGS -> YourTurnReason.SYSTEM_DIALOG
            OFF_LIMITS_APP, EMERGENCY, HEALTH, HIDDEN_SCREEN -> null
        }
}

/** Decides what the app never does. There is no setting that turns this off. */
object Guard {
    /** Permission questions, installs, "app isn't responding". Only the user answers these. */
    val systemDialogs: Set<String> get() = SystemPlaces.dialogs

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

    /** May the app press this one thing? Checked again at the last moment before every press. */
    fun press(look: Look, node: Int): Rule? {
        val screen = look.screen
        val n = screen.nodes[node]
        if (n.password) return Rule.PASSWORD
        val pkg = screen.windows.getOrNull(n.window)?.packageName ?: screen.packageName
        val face = look.face(node)
        // The second line of a row is news from people: a chat whose last message says "buy bread" is no shop.
        val isRow = face.title != null && look.rowOf(node)?.second == node
        val names = listOfNotNull(if (isRow) face.title else face.text, face.description.takeUnless { isRow }, face.hint, face.label).map(Clean::text)
        val titles = titles(look, node)
        if (n.editable) {
            return when {
                isPasswordField(face, n.viewId) -> Rule.PASSWORD
                isCodeField(face, n.viewId) -> Rule.CODE
                else -> null
            }
        }
        if (pkg in SystemPlaces.dialogs) return Rule.SYSTEM_DIALOG
        if (pkg in SystemPlaces.settings && (names + titles).any { SystemPlaces.dangerous.matches(it) }) return Rule.DANGER_SETTINGS
        // Alone it is a call for help, "Sos pomidorowy" is a sauce.
        if (names.any { it == "sos" || it == "сос" || Emergency.words.matches(it) }) return Rule.EMERGENCY
        if (names.any { Health.words.matches(it) }) return Rule.HEALTH
        if (names.any { DeleteAccount.words.matches(it) }) return Rule.DELETE_ACCOUNT
        if (Locks.opens(names, titles)) return Rule.LOCK
        if (Money.isMoney(names, titles, pkg, screen, screen.windows.getOrNull(n.window))) return Rule.MONEY
        return null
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

    private val passwordWords = WordList(
        "password*", "passphrase", "passwort*", "kennwort", "пароль", "пароля", "парол*", "סיסמה", "סיסמא", "סיסמתך", "contraseña", "clave", "mot de passe", "senha", "şifre", "şifreniz", "parola",
        "hasło", "wachtwoord", "lösenord", "كلمة المرور", "كلمة السر", "パスワード", "密码", "密碼", "비밀번호", "κωδικός πρόσβασης",
    )

    /** With the little eye pressed, Android doesn't call it a password field any more. So the words count too. */
    private fun isPasswordField(face: Face, viewId: String?): Boolean {
        val id = viewId?.substringAfterLast('/')?.lowercase().orEmpty()
        return "password" in id || "passwd" in id || listOfNotNull(face.description, face.hint, face.label).any { passwordWords.matches(Clean.text(it)) }
    }

    private val codeWords = WordList(
        "code from sms", "code from the sms", "code from the message", "code we sent", "enter the code", "enter code", "confirmation code", "authentication code", "auth code", "login code",
        "код из sms", "код из сообщения", "введите код", "код для входа", "код безопасности", "смс-код", "sms-код", "קוד מהודעה", "קוד מה-sms", "הזן קוד", "הזינו קוד", "קוד שנשלח", "הקוד שקיבלת",
        "bestätigungscode", "código de verificación", "code de vérification", "код підтвердження", "doğrulama kodu", "kod z sms", "codice di verifica", "código de verificação", "otp", "verification code", "one time code", "one-time code", "sms code", "security code", "passcode", "pin", "pin code", "2fa", "код из смс", "код подтверждения", "одноразовый код", "пин", "пин-код", "קוד אימות", "קוד חד פעמי", "קוד סודי",
    )

    private fun isCodeField(face: Face, viewId: String?): Boolean {
        val id = viewId?.substringAfterLast('/')?.lowercase().orEmpty()
        if (listOf("otp", "one_time", "onetime", "verification_code", "sms_code", "passcode", "pin_code", "pincode").any { it in id }) return true
        return listOfNotNull(face.description, face.hint, face.label).any { codeWords.matches(Clean.text(it)) }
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
    private val openFirst = this.entries.filter { it.parts[0].open }

    private fun parts(word: String): List<Part> {
        val words = Clean.words(Clean.text(word.removeSuffix("*")))
        return words.mapIndexed { i, w -> Part(w, open = word.endsWith("*") && i == words.lastIndex) }
    }

    fun matches(clean: String): Boolean = find(clean) != null

    fun find(clean: String): String? {
        if (clean.isEmpty()) return null
        val words = Clean.words(clean)
        for (i in words.indices) {
            val hit = (byFirst[words[i]].orEmpty().asSequence() + openFirst.asSequence()).firstOrNull { e ->
                e.parts.size <= words.size - i && e.parts.indices.all { k -> e.parts[k].fits(words[i + k]) }
            }
            if (hit != null) return hit.parts.joinToString(" ") { it.word }
        }
        return null
    }
}

private object SystemPlaces {
    val dialogs = setOf(
        "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.packageinstaller",
        "com.google.android.packageinstaller", "com.samsung.android.permissioncontroller", "com.miui.securitycenter",
        "com.lbe.security.miui", "com.android.vpndialogs", "com.android.companiondevicemanager",
    )
    val settings = setOf("com.android.settings", "com.samsung.accessibility", "com.google.android.settings.intelligence")
    val dangerous = WordList(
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
    val words = WordList(
        "delete account", "delete my account", "close account", "deactivate account", "delete profile", "erase all",
        "erase all data", "erase everything", "delete everything", "delete all data", "factory reset", "reset", "reset all",
        "reset phone", "wipe data", "uninstall", "удалить аккаунт", "удалить учетную запись", "удалить профиль", "стереть все",
        "удалить все данные", "удалить всё", "сбросить все", "сбросить", "сброс", "удалить приложение", "деактивировать аккаунт",
        "מחק חשבון", "מחיקת חשבון", "סגור חשבון", "מחק הכל", "איפוס", "הסר התקנה", "видалити обліковий запис",
        "видалити акаунт", "скинути", "eliminar cuenta", "supprimer le compte", "konto löschen", "hesabı sil",
        "elimina account", "usuń konto", "desinstalar", "désinstaller", "deinstallieren", "إزالة الحساب", "حذف الحساب",
    )
}

private object Emergency {
    val words = WordList(
        "emergency sos", "sos call", "sos button", "sos signal", "sos alert", "send sos", "call sos", "sos mode", "кнопка sos", "вызов sos", "сигнал sos", "emergency", "emergency call", "call 911", "call 112", "911", "112", "panic button", "экстренн*", "вызов 112",
        "тревожная кнопка", "חירום", "מצוקה", "חייג 100", "חייג 101", "екстрен*", "emergencia", "urgence", "notruf",
        "acil durum", "acil çağrı", "emergenza", "alarmowy", "طوارئ",
    )
}

private object Health {
    val words = WordList(
        "insulin*", "bolus*", "basal*", "dose", "doses", "dosage", "dosing", "infusion", "pump", "pacemaker", "defibrillat*",
        "инсулин*", "болюс*", "базальн*", "доза", "дозу", "дозы", "дозировк*", "инфузи*", "помпа", "помпу", "помпы", "кардиостимулятор*",
        "אינסולין", "בולוס", "באזאל", "בזאל", "מינון", "מנה של אינסולין", "משאבה", "משאבת", "קוצב", "інсулін*", "insulina*",
        "insuline", "dosis", "doz", "dawka", "bomba de insulina", "pompe", "pumpe", "إنسولين", "جرعة",
    )
}

private object Locks {
    private val things = WordList(
        "door*", "car", "gate*", "garage*", "alarm", "vehicle", "lock", "trunk", "front door", "дверь", "двери", "дверью", "машин*",
        "автомобил*", "авто", "ворот*", "гараж*", "сигнализаци*", "замок", "замка", "охран*", "багажник*", "דלת*", "רכב", "מכונית",
        "שער", "חניה", "מנעול", "אזעקה", "двер*", "puerta*", "coche", "porte", "voiture", "tür", "auto", "tor", "kapı", "araba",
        "porta", "drzwi", "samochód",
    )
    private val opening = WordList(
        "unlock", "open", "disarm", "открыть", "отпереть", "разблокировать", "снять", "отключить", "выключить", "פתח", "פתיחה", "שחרר", "נטרל",
        "בטל", "відкрити", "відчинити", "зняти", "abrir", "ouvrir", "öffnen", "entriegeln", "aç", "apri", "otwórz", "turn off", "disable",
    )
    private val always = WordList("unlock", "disarm", "снять с охраны", "отпереть", "נטרל אזעקה", "ביטול נעילה", "בטל נעילה", "зняти з охорони")
    private val harmless = WordList("alarm clock", "clock", "будильник*", "שעון מעורר", "screen", "pattern", "bootloader")

    /** Opening a door, a car or an alarm. Closing them is fine. */
    fun opens(names: List<String>, titles: List<String>): Boolean {
        if ((names + titles).any { harmless.matches(it) }) return false
        if (names.any { always.matches(it) }) return true
        return names.any { n -> opening.matches(n) && (things.matches(n) || titles.any { things.matches(it) }) }
    }
}

/** Recognises buttons that move money. When in doubt it is money. */
internal object Money {
    private val words = WordList(
        // English
        "pay", "paying", "payment", "payments", "buy", "purchase", "purchases", "order now", "place order",
        "place your order", "confirm order", "submit order", "complete order", "order and pay", "checkout", "transfer", "transfers",
        "send money", "send payment", "request money", "withdraw", "withdrawal", "top up", "topup", "donate", "donation", "tip",
        "subscribe", "place bet", "bet", "bets", "deposit", "invest", "start free trial", "start trial", "paypal", "google pay", "gpay", "apple pay",
        "samsung pay", "redeem", "rent", "swap", "stake",
        // Russian
        "оплат*", "заплат*", "платеж*", "уплат*", "купить", "куплю", "купи", "покупк*", "заказать", "оформить заказ", "подтвердить заказ",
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
        "bezahlen", "zahlen", "kaufen", "zahlungspflichtig*", "überweis*", "spenden", "kostenpflichtig*", "payer", "acheter", "commander",
        "virement", "virer", "retirer", "payer maintenant", "pagar", "comprar", "realizar pedido", "hacer pedido", "transferir", "donar",
        "retirar dinero", "suscribirse",
        // Portuguese, Italian, Turkish, Polish
        "finalizar compra", "doar", "paga", "acquista", "compra", "ordina", "bonifico", "öde", "ödeme", "satın al", "sipariş ver", "havale",
        "bağış yap", "zapłać", "płacę", "kup", "zamawiam", "zamów", "przelew", "wpłać", "wypłać",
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
        "tip of the day", "קנה מידה", "ordina per", "ordinare per", "היסטוריית תשלומים", "אמצעי תשלום", "העברה לארכיון", "העברת קבצים", "העברת שיחה", "перевод строки", "bug bounty",
    )

    private val shops = setOf("com.android.vending")
    private val wallets = WordList("google pay", "gpay", "wallet")

    /** A small window of the store on top of another app: somebody wants to sell something, in whatever language. */
    private fun isPurchaseSheet(pkg: String, window: WindowInfo?, screen: Screen): Boolean {
        if (pkg !in shops) return false
        val small = window != null && window.box.area * 10 < screen.width.toLong() * screen.height * 9
        return small || screen.packageName != pkg || screen.windows.any { it.kind == WindowKind.APP && it.packageName != null && it.packageName != pkg }
    }

    fun isMoney(names: List<String>, titles: List<String>, pkg: String, screen: Screen, window: WindowInfo? = null): Boolean {
        if (isPurchaseSheet(pkg, window, screen) && !isSafe(names)) return true
        for (n in names) {
            if (notMoney.matches(n)) continue
            if (words.matches(n)) return true
            if (Numbers.hasPrice(n)) return true
            if (transferOrTranslate.matches(n) && hasTransferSigns(screen)) return true
            if (checkOut.matches(n) && (hasPriceOnScreen(screen) || titles.any(cart::matches) || cartOnScreen(screen))) return true
        }
        val title = titles.firstOrNull { this.titles.matches(it) && !calmTitles.matches(it) }
        if (title != null && !isSafe(names)) return true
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
            "\\P{L}{0,8}(?:(?:ending|ends) (?:in|with)|mit endziffer|terminada en|terminant par)?\\P{L}{0,8}(?!(?:19|20)\\d{2}(?!\\d))\\d{4}(?!\\d)|[•*∙●]{2,}\\s*\\d{4}(?!\\d)",
    )

    private fun cardOnScreen(screen: Screen): Boolean = screen.nodes.any { it.visible && it.text != null && savedCard.containsMatchIn(Clean.text(it.text)) }

    private fun cartOnScreen(screen: Screen): Boolean = screen.nodes.any { it.visible && it.text != null && cart.matches(Clean.text(it.text)) }
}
