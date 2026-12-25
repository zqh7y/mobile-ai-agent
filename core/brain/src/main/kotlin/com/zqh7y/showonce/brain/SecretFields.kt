package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.YourTurnReason

/** Fields whose content is never kept, never shown and never typed by the app: passwords and one-time codes. */
internal object SecretFields {
    private val passwords = WordList(
        "password*", "passphrase", "passwort*", "kennwort", "пароль", "пароля", "парол*", "סיסמה", "סיסמא", "סיסמתך", "contraseña", "clave", "mot de passe",
        "senha", "şifre", "şifreniz", "parola",
        "hasło", "wachtwoord", "lösenord", "heslo", "jelszó", "كلمة المرور", "كلمة السر", "パスワード", "密码", "密碼", "비밀번호", "κωδικός πρόσβασης",
    )

    /** "Palabra clave" is what somebody searches for. */
    private val searched = WordList("palabra clave", "palabras clave", "parola chiave", "parole chiave")

    private val codes = WordList(
        "code from sms", "code from the sms", "code from the message", "code we sent", "enter the code", "enter code", "confirmation code",
        "authentication code", "auth code", "login code",
        "код из sms", "код из сообщения", "введите код", "код для входа", "код безопасности", "смс-код", "sms-код", "קוד מהודעה", "קוד מה-sms", "הזן קוד",
        "הזינו קוד", "קוד שנשלח", "הקוד שקיבלת",
        "bestätigungscode", "código de verificación", "code de vérification", "код підтвердження", "doğrulama kodu", "kod z sms", "codice di verifica",
        "código de verificação", "otp", "verification code", "one time code", "one-time code", "sms code", "security code", "passcode", "pin", "pin code",
        "2fa", "код из смс", "код подтверждения", "одноразовый код", "пин", "пин-код", "קוד אימות", "קוד חד פעמי", "קוד סודי",
    )

    private val code = WordList(
        "code", "codes", "код", "кода", "коду", "кодом", "קוד", "הקוד", "código", "codigo", "codice", "kod", "kodu", "kodunu", "kodunuz", "koda", "رمز",
        "الرمز", "كود",
        "bestätigungscode", "sicherheitscode", "einmalcode", "zugangscode", "anmeldecode", "verificatiecode", "beveiligingscode", "toegangscode",
        "verifieringskod", "engångskod",
    )

    /** These codes are no secret of a sign-in. The same one is typed every time. */
    private val otherCodes = WordList(
        "zip", "postal", "post", "postcode", "pin code area", "promo*", "discount*", "coupon*", "voucher*", "gift", "refer*", "invit*", "country", "area",
        "city", "region", "dial*", "phone code", "calling",
        "qr", "bar", "barcode*", "product*", "item*", "article", "sku", "stock", "search", "find", "scan*", "source", "error", "colo*", "hex", "class*",
        "course*", "room*", "group", "team", "meeting", "event",
        "booking", "reservation", "track*", "parcel", "order", "employee", "staff", "member*", "customer*", "client", "tax", "bank", "branch", "sort",
        "swift", "store", "shop", "vendor", "partner", "airport", "station",
        "door", "gate", "entry", "entrance", "intercom", "building", "game", "friend", "currency", "language", "dress", "morse", "write",
        "домоф*", "двер*", "подъезд*", "почтов*", "индекс*", "стран*", "город*", "регион*", "скидк*", "подароч*", "купон*", "промо*", "пригла*", "рефер*",
        "товар*", "артикул*", "поиск*", "найти", "ошибк*",
        "класс*", "курс*", "комнат*", "групп*", "встреч*", "брони*", "заказ*", "посылк*", "сотрудник*", "клиент*", "банк*", "магазин*", "партн*", "друг*",
        "цвет*", "країн*", "знижк*", "поштов*", "запрош*",
        "מדינה", "אזור", "עיר", "דואר", "קופון", "הנחה", "מבצע", "מתנה", "הזמנה", "חבר", "מוצר", "פריט", "חיפוש", "חפש", "כיתה", "קבוצה", "חדר", "פגישה",
        "דלת", "כניסה", "אינטרקום", "עובד", "לקוח", "סניף", "בנק", "ברקוד",
        "postal*", "descuento", "promocional", "país", "regalo", "invitación", "referido", "réduction", "pays", "parrainage", "cadeau", "sconto", "invito",
        "paese", "convite", "desconto", "cupom", "indirim", "davet", "ülke", "pocztowy", "rabatowy", "kraju", "rabatt*", "gutschein*", "land*", "الخصم",
        "البريدي", "الدولة",
    )

    /** What a page says above the field when a code has just been sent. */
    private val asks = WordList(
        "sent", "enter", "type", "input", "received", "got", "digit", "digits", "confirm*", "verif*", "check your", "отправили", "отправлен*", "введите",
        "пришел", "пришёл", "получили", "значный", "цифр*", "подтвер*", "надіслали", "введіть",
        "שלחנו", "נשלח", "הזן", "הזינו", "הקלד", "הקלידו", "קיבלת", "ספרות", "enviamos", "enviado", "introduce", "ingresa", "escribe", "dígitos", "envoyé",
        "saisissez", "entrez", "chiffres", "gesendet", "geschickt", "eingeben", "stellig*",
        "inviato", "inserisci", "cifre", "enviámos", "digite", "insira", "gönderdik", "gönderilen", "girin", "haneli", "wysłaliśmy", "wpisz", "wprowadź",
        "cyfr*", "أرسلنا", "أدخل", "أرقام",
    )

    /** "We'll send you a code": then this is the field for the number, not for the code. */
    private val later = WordList(
        "we'll", "we will", "will send", "will text", "will be sent", "to get a code", "отправим", "пришлем", "пришлём", "вышлем", "надішлемо", "נשלח לך",
        "נשלח אליך", "נשלח קוד", "enviaremos", "enverrons", "senden wir", "schicken wir", "invieremo", "göndereceğiz", "wyślemy", "سنرسل",
    )

    private val idWords = Regex("[A-Z]?[a-z]+|[A-Z]+|\\d+")
    private val codeIds = listOf("otp", "one_time", "onetime", "verification_code", "sms_code", "passcode", "pin_code", "pincode")

    /** With the little eye pressed, Android doesn't call it a password field any more. So the words count too. */
    fun isPassword(look: Look, i: Int): Boolean {
        val id = id(look, i).lowercase()
        return "password" in id || "passwd" in id || names(look.face(i)).any { passwords.matches(it) && !searched.matches(it) }
    }

    /** A code that came with a message. Tomorrow it is another one, and nobody else should have it. */
    fun isCode(look: Look, i: Int): Boolean {
        val id = id(look, i)
        if (codeIds.any { it in id.lowercase() }) return true
        val face = look.face(i)
        if (names(face).any(codes::matches)) return true
        val own = listOfNotNull(face.description, face.hint).map(Clean::text).filter { it.any(Char::isLetter) && !isExample(it) }
        if (own.any(::isCodeName)) return true
        if (isOneOfManyBoxes(look, i)) return true
        if (own.isNotEmpty()) return false
        return isCodeName(idWords.findAll(id).joinToString(" ") { it.value.lowercase() }) || above(look, i).any(::asksForCode)
    }

    private fun id(look: Look, i: Int): String = look.screen.nodes[i].viewId?.substringAfterLast('/').orEmpty()

    private fun names(face: Face): List<String> = listOfNotNull(face.description, face.hint, face.label).map(Clean::text)

    private fun isCodeName(clean: String): Boolean = code.matches(clean) && !otherCodes.matches(clean)

    private fun asksForCode(clean: String): Boolean = codes.matches(clean) || isCodeName(clean) && asks.matches(clean) && !later.matches(clean)

    /** "XXXXXX" only shows how many letters fit. */
    private fun isExample(clean: String): Boolean = clean.filter(Char::isLetter).toSet().size < 2

    /** What stands between this field and the one before it. A form may ask for a number first and for the code below. */
    private fun above(look: Look, i: Int): List<String> {
        val nodes = look.screen.nodes
        val me = nodes[i]
        val from =
            nodes.indices.filter { it != i && nodes[it].editable && look.visible(it) && nodes[it].window == me.window && nodes[it].box.bottom <= me.box.top }
                .maxOfOrNull { nodes[it].box.bottom } ?: Int.MIN_VALUE
        val written = nodes.indices.filter { t ->
            val n = nodes[t]
            look.visible(t) && n.window == me.window && !n.editable && !n.clickable && n.text.usable() != null && look.rowOf(t) == null &&
                n.box.top >= from && n.box.bottom <= me.box.top + me.box.height / 2
        }.sortedByDescending { nodes[it].box.bottom }.take(NEAREST).mapNotNull { nodes[it].text }
        return (written + listOfNotNull(look.screen.title.takeIf { from == Int.MIN_VALUE })).map(Clean::text)
    }

    /** Four to eight narrow fields side by side: one for every digit. */
    private fun isOneOfManyBoxes(look: Look, i: Int): Boolean = boxes(look, i).size in 4..8

    /** The fields for the other digits of the same code, with this one. */
    fun boxes(look: Look, i: Int): List<Int> {
        val nodes = look.screen.nodes
        val me = nodes[i].box
        fun isNarrow(b: Box): Boolean = !b.isEmpty && b.width * 2 <= b.height * 3 && b.width * 4 <= look.area.width
        if (!isNarrow(me)) return emptyList()
        return nodes.indices.filter { o ->
            val b = nodes[o].box
            nodes[o].editable && look.visible(o) && nodes[o].window == nodes[i].window && isNarrow(b) &&
                b.top == me.top && b.height == me.height && b.width * 2 > me.width && b.width < me.width * 2
        }
    }

    private const val NEAREST = 4
}

/**
 * Which fields of this page hide something. A field that was a password once stays one while it is there: the little eye makes
 * the letters readable, and then Android calls it a normal field.
 */
internal class Secrecy {
    private var known = emptySet<String>()

    fun seen(look: Look) {
        val here = look.screen.nodes.indices.filter { look.screen.nodes[it].editable || look.screen.nodes[it].password }
        val keys = here.associateBy { key(look, it, here) }
        known = keys.filter { (k, i) -> look.screen.nodes[i].password || k in known }.keys
    }

    /** Why the content of this field is nobody's business, or null when it may be kept. */
    fun reason(look: Look, node: Int, dots: Boolean): YourTurnReason? {
        if (dots) known += key(look, node)
        if (dots || key(look, node) in known) return YourTurnReason.PASSWORD
        return Guard.press(look, node)?.takeIf { it == Rule.PASSWORD || it == Rule.CODE }?.yourTurn
    }

    /** The hint goes away as soon as something is typed, so it says nothing here. */
    private fun key(look: Look, node: Int, fields: List<Int>? = null): String {
        val nodes = look.screen.nodes
        val all = fields ?: nodes.indices.filter { nodes[it].editable || nodes[it].password }
        val alike = all.takeWhile { it != node }.count { nodes[it].viewId == nodes[node].viewId && nodes[it].box.left == nodes[node].box.left }
        return "${look.screen.packageName} ${nodes[node].viewId} ${nodes[node].box.left} $alike"
    }
}
