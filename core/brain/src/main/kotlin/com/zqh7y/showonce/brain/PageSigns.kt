package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import kotlin.math.abs
import kotlin.math.max

/**
 * What the page around a button says about money and about the account. "Continue" does whatever the page says, so the page is read.
 * A price alone says little: a shop is full of them, and so are old orders and the chats of friends.
 */
internal class PageSigns private constructor(private val look: Look, private val node: Int) {
    private val nodes = look.screen.nodes
    private val window = nodes[node].window

    /** A web page is a page of its own, and the bar of the browser doesn't belong to it. */
    private val web = webOf(node)
    val page: Box = web?.let { nodes[it].box } ?: look.windowBox(node)

    /** A question or a sheet on top of a page. It only speaks of one thing. */
    val isSmall: Boolean = look.windowBox(node).area * 10 < look.area.area * 8

    /** Does this belong to the button? Beside other things in a row only the row does. */
    fun isNear(i: Int): Boolean = row == null || i == row || look.screen.isAbove(row, i)

    private class Line(val node: Int, val text: String, val raw: String) {
        val words = Clean.words(text)
        val isShort = raw.length <= SHORT && '\n' !in raw.trim() && '?' !in raw && words.size <= FEW
    }

    /** If this button stands in a row beside other things, only the row belongs to it. */
    private val row: Int? = look.rowOf(node)?.second?.takeUnless { look.isWholeRow(node, it) || isAloneIn(it) }

    /** The field this button stands beside. "Send" sends the message in it, and "Apply" uses the code. */
    private val entry: Int? = nodes.indices.firstOrNull { i ->
        val f = nodes[i]
        val b = nodes[node].box
        f.editable && f.window == window && look.visible(i) && b.centerY in f.box.top..f.box.bottom && b.width * 2 < page.width
    }
    val isBesideField: Boolean get() = entry != null

    /** His own voice is being recorded: a clock runs on the line of the button, and there is a way out on it. What friends wrote above it is no price. */
    val isRecording: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        val b = nodes[node].box
        fun onLine(i: Int) = i != node && nodes[i].window == window && look.visible(i) && nodes[i].box.centerY in b.top..b.bottom
        nodes.indices.any { i -> onLine(i) && look.pressable(i) == null && nodes[i].text?.let { running.matches(it.trim()) } == true } &&
            nodes.indices.any { i -> onLine(i) && nodes[i].clickable && look.namesOf(i).any { WayOut.isWhole(Clean.text(it)) } } &&
            look.namesOf(node).any { Meaning.SEND in Label(it).reading.meanings }
    }

    /** Everything written here, but not on other buttons and not what somebody typed. */
    private val lines: List<Line> = nodes.indices.filter { i ->
        val n = nodes[i]
        n.window == window && !n.editable && !n.password && look.visible(i) && webOf(i) == web && !isOwn(i) && !isOnButton(i) &&
            (row == null || i == row || look.screen.isAbove(row, i))
    }.mapNotNull { i ->
        (
            nodes[i].text.usable() ?: nodes[i].description.usable()?.takeIf {
                nodes[i].role == Role.IMAGE || nodes[i].role == Role.TEXT
            }
            ) ?.let { Line(i, Clean.text(it), it) }
    }
        .filter { it.text.isNotEmpty() }

    private val hints: List<String> = nodes.indices.filter { nodes[it].editable && nodes[it].window == window && look.visible(it) && webOf(it) == web }
        .flatMap { i -> look.face(i).let { listOfNotNull(it.hint, it.label, it.description) } }.map(Clean::text)

    private fun webOf(i: Int): Int? = look.screen.upwards(i).drop(1).firstOrNull { nodes[it].role == Role.WEB }

    private fun isOwn(i: Int) =
        i == node || look.screen.isAbove(node, i) ||
            nodes[i].box.let { b -> nodes[node].box.let { o -> o.contains(b.centerX, b.centerY) && look.screen.isAbove(i, node).not() && b.area <= o.area } }

    /** Whoever wants to sell something here has a button of his own for that. "Annual $79.99" is a choice, and that counts. */
    private fun isOnButton(i: Int): Boolean = look.pressable(i)?.let { b ->
        nodes[b].role == Role.TAB || nodes[b].role == Role.BUTTON && ButtonKind.of(look.namesOf(b).map(Clean::text)) != ButtonKind.UNKNOWN
    } == true

    private fun isAloneIn(row: Int): Boolean = look.screen.below(row).none { i -> !isOwn(i) && nodes[i].visible && nodes[i].text.usable() != null }

    // ---- Money ------------------------------------------------------------------------------------------------------

    /** Whoever drives, delivers or sells gets this money. */
    private fun isEarned(l: Line): Boolean = isWork || isLetter || earned.matches(l.text)

    /** "Re: Flat": somebody wrote that to him. */
    private val isLetter: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.take(FIRST).any { Words.isLetterTitle(it.text) } }

    /** Whoever takes a shift gets the money. */
    val isWork: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.take(FIRST).any { it.words.size <= FEW && Words.work.matches(it.text) } }

    /** Some pages only look for something, up to a price. */
    private val isFilter: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.take(FIRST).any { it.words.size <= 4 && filters.matches(it.text) } }

    val hasCardFields: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        val all = hints + lines.filter { it.isShort }.map { it.text }
        val isCode = all.any(cardCode::matches)
        val isExpiry = all.any { cardExpiry.matches(it) || "мм/гг" in it || "mm/yy" in it || "mm / yy" in it || "мм / гг" in it }
        all.any(
            cardNumber::matches,
        ) && (isCode || isExpiry || all.any(cardHolder::matches) || hints.any(cardNumber::matches)) || all.any(surelyCard::matches) ||
            isCode && isExpiry
    }

    /** "Your card will be charged", but not "You won't be charged". */
    val isCharged: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        lines.any { l -> l.raw.length <= LONG && !isEarned(l) && (isSmall || '?' !in l.raw) && charging.matches(l.text) && !negated.matches(l.text) }
    }

    val hasPerMonth: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        lines.any { l ->
            l.raw.length <= LONG && !isEarned(l) && Prices.perMonth(l.text) &&
                (Prices.has(l.text) || l.isShort && Prices.perMonth(l.text) && hasSomePrice(l))
        }
    }

    /** "299 a month" is a price also without a currency, "2 times a week" isn't. */
    private fun hasSomePrice(l: Line): Boolean = l.words.any { w -> w.length >= 3 && w.all(Char::isDigit) } || cents.containsMatchIn(l.text)

    /** "Total $43.99", also when the number is a text of its own beside it or below it. */
    val hasSum: Boolean by lazy(LazyThreadSafetyMode.NONE) { !isFilter && lines.any(::isSum) || hints.any(sums::matches) && isAboutPaying }

    private val isLeafing: Boolean by lazy(LazyThreadSafetyMode.NONE) { Binding.isLeafing(lines.map { it.text }) && lines.count { it.raw.trim().endsWith('.') } >= 2 }

    private fun isSum(l: Line): Boolean {
        if (!l.isShort || isEarned(l) || !sums.matches(l.text) || noSum.matches(l.text) || Words.isPerPortion(l.text) || !isOnlyHere(l) || isReading && sentence.matches(l.text)) return false
        // "A lost key costs $50." on page 2 of 4: one of many sentences, and the page is only turned.
        if (isLeafing && !isSmall && l.raw.trim().endsWith('.')) return false
        // "Without internet a message costs $0.20" is a note, and no sum. In a small window it is what he is asked.
        if (!isSmall && notes.matches(l.text)) return false
        if (Prices.has(l.text)) return true
        val a = nodes[l.node].box
        return lines.any { p ->
            val b = nodes[p.node].box
            p !== l && p.isShort && p.words.size <= 4 && Prices.has(p.text) &&
                (
                    abs(a.centerY - b.centerY) * 2 < max(a.height, b.height) ||
                        b.top >= a.top && b.top - a.bottom < a.height && b.left < a.right && a.left < b.right
                    )
        }
    }

    /** In a list of old orders every row has its total. This one is the total of the page. */
    private fun isOnlyHere(l: Line): Boolean {
        val r = look.rowOf(l.node)?.second ?: return true
        if (r == row) return true
        return lines.none { it !== l && (it.node == r || look.screen.isAbove(r, it.node)) && it.text != l.text && !Prices.has(it.text) }
    }

    /** Somewhere it says from where or to whom. */
    private val isAboutPaying: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.any { Prices.has(it.text) || toSomebody.matches(it.text) } }

    /** Any price of its own, and not what a filter goes up to. */
    val hasPrice: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        !isFilter && lines.any { l -> (l.isShort || isSmall) && !isEarned(l) && (Prices.has(l.text) || tariff.matches(l.text)) } || hints.any { Prices.has(it) }
    }

    /** "$50" and nothing else. */
    private val hasBarePrice: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.any { it.isShort && isOnlyHere(it) && Prices.isAlone(it.text) } }

    private val hasCard: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.any { it.isShort && SavedCard.isIn(it.text) } }

    /** "We will use your Visa 4471 for this", and not what was paid with it. */
    private val hasCardInText: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        lines.any { it.raw.length <= LONG && '?' !in it.raw && SavedCard.isIn(it.text) && !Words.past.matches(it.text) && !negated.matches(it.text) && !over.matches(it.text) && !isEarned(it) }
    }

    /** "$2.99 a minute", with the button to call. */
    val hasPerMinute: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.any { it.raw.length <= LONG && Prices.perMinute(it.text) } }

    /** What was paid is paid. */
    private val isOver: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.any { it.raw.length <= SHORT * 2 && over.matches(it.text) } }

    /** "To Maria", "Amount $50": that goes to somebody, whatever stands beside the button. */
    private val isForSomebody: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        lines.any { amounts.lengthAt(it.words, 0) > 0 && isSum(it) } && lines.any { it.words.size <= 5 && toSomebody.lengthAt(it.words, 0) > 0 }
    }

    /** "$50" alone, "Total $50", "To Ben" beside a price: written by an app, and not by a friend. */
    val isForm: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        lines.any { l -> Prices.isAlone(l.text) || l.words.size <= 4 && Prices.has(l.text) && (amounts.lengthAt(l.words, 0) > 0 || sums.lengthAt(l.words, 0) > 0) } ||
            isCharged || isToSomebody
    }
    val isToSomebody: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        lines.any { it.words.size <= 5 && '?' !in it.raw && toSomebody.lengthAt(it.words, 0) > 0 } && lines.any { Prices.has(it.text) }
    }

    /** So many lines above [bottom] are longer than any headline. */
    fun spoken(bottom: Int): Int = lines.count { nodes[it.node].box.bottom <= bottom && (it.words.size >= 3 || '?' in it.raw) }

    /** Does a button of this kind pay here? */
    fun pays(kind: ButtonKind, names: List<String>): Boolean {
        if (kind == ButtonKind.CALM) return false
        entry?.let { f ->
            val asks = look.face(f).let { listOfNotNull(it.hint, it.label, it.description) }.map(Clean::text)
            return isForSomebody || asks.any(payField::matches) || kind == ButtonKind.TAKES && hasPrice && !Persons.isChat(look)
        }
        if (opensRow(kind) || isRecording) return false
        val known = kind != ButtonKind.UNKNOWN
        if (hasCardFields && (known || isMain)) return true
        if (isOver && ButtonKind.onlyEnds(names)) return false
        return when {
            hasCard || hasCardInText && known -> true
            isCharged || hasPerMonth || hasSum -> known || isMain
            isSmall && hasPrice -> true
            kind == ButtonKind.TAKES || kind == ButtonKind.COMMITS -> hasPrice
            hasBarePrice -> names.any { Meaning.SEND in Label(it).reading.meanings }
            else -> false
        }
    }

    /** An entry of a list opens something. A button that only stands in a list like everything else does not. */
    private fun opensRow(kind: ButtonKind): Boolean {
        val n = nodes[node]
        if (n.role == Role.TAB || n.checkable || n.role.hasState) return true
        val r = look.rowOf(node)?.second ?: return false
        if (!look.isWholeRow(node, r)) return false
        val texts = (sequenceOf(node) + look.screen.below(node)).count { nodes[it].visible && nodes[it].text.usable() != null }
        return texts > 1 || kind == ButtonKind.UNKNOWN && n.role != Role.BUTTON
    }

    /** A lesson or something to read. Its sentences may speak of anything. */
    val isReading: Boolean by lazy(LazyThreadSafetyMode.NONE) { lines.sortedBy { nodes[it.node].box.top }.take(FIRST + 1).any { Lessons.isPage(it.text) } }

    /** The big one of the page. What nobody knows is money there, and a little button nobody knows isn't. */
    val isMain: Boolean get() = isSmall || nodes[node].box.width * 10 >= page.width * 4

    // ---- Headlines --------------------------------------------------------------------------------------------------

    /**
     * Headlines that don't stand at the very top: the first line of the page, also of a web page, and the line right above the button.
     * In a small window every line is one, long ones as well.
     */
    val headlines: List<String> by lazy(LazyThreadSafetyMode.NONE) {
        if (entry != null || row != null) return@lazy emptyList()
        // "Did you pay the $20 to Tom?" is asked by a friend.
        val still = lines.filter { (look.pressable(it.node) == null || isSmall) && (isSmall || '?' !in it.raw || it.words.size <= QUESTION) }
        if (isSmall) return@lazy still.map { it.text }.filterNot { over.matches(it) || negated.matches(it) }
        val short = still.filter { it.raw.length <= SHORT }
        val b = nodes[node].box
        val first = short.filter { look.rowOf(it.node) == null }.minByOrNull { nodes[it.node].box.top }
        // "Buy milk" on such a list is still to be done, and not here.
        if (first != null && Words.toDo.matches(first.text)) return@lazy listOf(first.text)
        // Below a bar with the name of the app stands what the page is about.
        val second = first?.let { f ->
            short.filter {
                nodes[it.node].box.top >= nodes[f.node].box.bottom &&
                    nodes[it.node].box.bottom < page.top + page.height / 2
            }.minByOrNull { nodes[it.node].box.top }
        }
        val above = short.filter {
            nodes[it.node].box.let { t -> t.bottom <= b.top + b.height / 4 && t.left < b.right && b.left < t.right }
        }.maxByOrNull { nodes[it.node].box.bottom }
        listOfNotNull(first?.takeIf { nodes[it.node].box.top < page.top + page.height / 2 }, second, above).map { it.text }.filterNot {
            over.matches(it) ||
                negated.matches(it)
        }.distinct()
    }

    // ---- The end of an account ----------------------------------------------------------------------------------------

    /** "Your account and all data will be deleted", "Leaving us?" */
    val endsAccount: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        entry == null && lines.any { l -> l.raw.length <= LONG && (look.pressable(l.node) == null || isSmall) && DeleteAccount.isEnd(l.text) } ||
            headlines.any(DeleteAccount::isGoodbye)
    }

    /** Is one of these said anywhere on the page? */
    fun says(what: WordList): Boolean = lines.any { what.matches(it.text) }

    fun opensOnlyARow(kind: ButtonKind): Boolean = opensRow(kind)

    companion object {
        private const val SHORT = 60
        private const val LONG = 320
        private const val FEW = 9
        private const val QUESTION = 4

        /** So many lines at the top say what the page is. */
        private const val FIRST = 2

        @Volatile
        private var last: Pair<Look, HashMap<Int, PageSigns>>? = null

        /** A page is asked about many of its buttons, one after the other. */
        fun of(look: Look, node: Int): PageSigns {
            val known = last?.takeIf { it.first === look }?.second
            return synchronized(this) { (known ?: HashMap<Int, PageSigns>().also { last = look to it }).getOrPut(node) { PageSigns(look, node) } }
        }

        /** "● 0:07" */
        private val running = Regex("[^\\p{L}\\d]*\\d{1,2}:\\d{2}(?:[.,]\\d)?")

        /** "Payment received": what was paid is paid. */
        fun isOver(clean: String): Boolean = over.matches(clean)

        /** "Your card will be charged on Monday", and not "Nothing will be charged". */
        fun charges(clean: String): Boolean = charging.matches(clean) && !negated.matches(clean) || over.matches(clean) || bills.matches(clean)

        /** It is still to come, and it isn't "Nothing will be charged". */
        fun willCharge(clean: String): Boolean = charging.matches(clean) && !negated.matches(clean)

        private val bills = WordList(
            "bill", "your bill", "first bill", "invoice", "paid", "you paid", "счет", "первый счет", "оплачено", "חשבון", "החשבון הראשון", "חשבונית", "שולם", "рахунок", "rechnung", "bezahlt", "factura", "facture", "payé", "fattura", "pagato", "fatura", "pago", "faktura", "rachunek",
        )

        /** "$6.80 for you" comes in, and doesn't go out. */
        fun isEarnedBy(clean: String): Boolean = earned.matches(clean)

        private val cents = Regex("(?<!\\d)\\d{1,3}[.,]\\d{2}(?!\\d)")

        private val cardNumber =
            WordList("card number", "номер карты", "номер картки", "מספר כרטיס*", "מספר הכרטיס", "kartennummer", "número de tarjeta", "numéro de carte", "numero carta", "kart numarası", "numer karty")
        private val surelyCard =
            WordList("cvv", "cvc", "cvv2", "cvc2", "cvv/cvc", "cvc/cvv", "name on card", "cardholder name", "cardholder", "имя на карте", "владелец карты", "держатель карты", "שם בעל הכרטיס", "שם על הכרטיס")
        private val cardCode =
            WordList("security code", "код безопасности", "код на обороте", "קוד אבטחה", "ספרות בגב הכרטיס", "three digits", "3 digits", "3 цифры", "3 ספרות", loose = true)
        private val cardExpiry =
            WordList("expiry", "expiry date", "expiration", "expiration date", "exp date", "expires", "valid thru", "mm yy", "мм гг", "срок действия", "действует до", "термін дії", "תוקף", "בתוקף עד")
        private val cardHolder = WordList("name on card", "card holder", "владелец*", "בעל הכרטיס", "zip code", "billing address", loose = true)

        private val charging = WordList(
            "will be charged", "be charged", "ill be charged", "well charge", "we will charge", "charged today", "charged on", "charged to", "charged monthly", "charged every", "will be billed", "be billed", "billed", "billed monthly",
            "billed yearly", "billed annually", "you will pay", "youll pay", "you pay", "renews", "auto renews", "renews automatically", "renew automatically", "automatically renew*", "next bill", "next invoice", "deducted",
            "be debited", "until you cancel", "until cancelled", "until canceled", "cancel any time", "cancel anytime", "you are buying", "youre buying", "you are about to buy", "you are about to pay", "you are paying",
            "payment will be taken", "well take payment", "will cost", "pay later", "non refundable", "nonrefundable", "from your balance", "free trial ends", "after your trial", "after the trial",
            "спишется", "спишутся", "спишем", "списывать*", "списыва*", "будет списан*", "будут списан*", "к списанию", "списание", "продлевается", "продлится автоматически", "продляется", "автопродлен*", "вы покупаете",
            "вы оплачиваете", "вы платите", "вы заплатите", "без предоплаты", "оплата картой", "оплата при", "отменить можно в любой", "отмена в любой", "в следующий счет", "деньги будут", "будет взиматься", "с баланса",
            "со счета", "с карты", "после пробного", "невозвратн*", "взимается", "снимем", "снимется",
            "תחויב", "תחויבו", "תחוייב", "תחוייבו", "יחויב", "יחויבו", "יחוייב", "ייגבה", "ייגבו", "יגבה", "נחייב", "חיוב", "החיוב", "מתחדש", "מתחדשת", "יתחדש", "תתחדש", "ביטול בכל עת", "אפשר לבטל בכל עת",
            "ניתן לבטל בכל עת", "הנך רוכש", "הנך רוכשת", "אתם רוכשים", "אתה רוכש", "את רוכשת", "בחשבון הבא", "בחשבונית הבאה", "ירד מהיתרה", "ירד מהחשבון", "ירד מהכרטיס", "יירד", "לא ניתן להחזר", "ללא החזר", "הוראת קבע",
            "буде списано", "спишеться", "спишемо", "ви купуєте", "ви сплачуєте", "подовжується", "поновлюється",
            "wird abgebucht", "se te cobrará", "se cobrará", "vous serez facturé", "ti verrà addebitato", "será cobrado", "tahsil edilecek", "zostanie pobrana",
        )
        private val negated = WordList(
            "wont be charged", "not be charged", "no charge", "never be charged", "without charge", "wont charge", "not charge", "no charges", "free of charge", "nothing will be charged", "was charged", "were charged",
            "не спишем", "не спишется", "ничего не спишется", "не будет списано", "бесплатно навсегда", "לא תחויב", "לא תחויבו", "ללא חיוב", "לא נחייב", "בלי חיוב", "не буде списано",
        )

        /** "Free delivery over $50" */
        private val noSum = WordList(
            "free delivery", "free shipping", "over", "under", "up to", "from", "at least", "minimum", "бесплатн*", "свыше", "при заказе от", "от", "до", "минимальн*", "חינם", "מעל", "עד", "החל מ", "מינימום", "безкоштовн*",
        )

        /** What something would cost one day, or what one message costs. */
        private val notes = WordList(
            "message costs", "messages cost", "one message", "per message", "each message", "sms costs", "per sms", "text costs", "per text", "call costs", "a call costs", "per call", "without internet", "may cost", "can cost",
            "might cost", "would cost", "will cost if", "rates apply", "rates may apply", "charges may apply", "fees may apply", "outside your plan", "outside the plan", "abroad",
            "сообщение стоит", "за сообщение", "за смс", "за sms", "смс стоит", "sms стоит", "звонок стоит", "за звонок", "без интернета", "может стоить", "могут взиматься", "может взиматься", "может взиматься плата", "по тарифу оператора",
            "по тарифам оператора", "в роуминге", "הודעה עולה", "להודעה", "עלות הודעה", "לסמס", "ללא אינטרנט", "בלי אינטרנט", "עשוי לעלות", "עשויים לחול", "עלול לחייב", "לפי תעריף", "повідомлення коштує", "за повідомлення", "без інтернету",
            "можуть стягуватися", "pro nachricht", "pro sms", "ohne internet", "können kosten anfallen", "por mensaje", "sin internet", "pueden aplicarse", "par message", "par sms", "sans internet", "per messaggio", "senza internet", "za sms",
            "bez internetu",
        )

        /** What stands beside the sum at the end. "Price" isn't here: that is what a filter and every product says. */
        private val sums = WordList(
            "total", "subtotal", "sub total", "grand total", "totals", "amount", "amount due", "amount to pay", "to pay", "fee", "fees", "fare", "cost", "costs", "due", "balance due", "deposit", "tip", "delivery", "shipping",
            "delivery fee", "service fee", "taxes", "tax", "vat", "bill", "you send", "they receive", "recipient gets", "charge", "estimated", "donation", "sum",
            "итого", "итог", "всего", "сумма", "к оплате", "комиссия", "комиссией", "стоимость", "стоит", "плата", "доставка", "сервисный сбор", "сбор", "сборы", "налог", "ндс", "взнос", "залог", "задаток", "предоплата",
            "аванс", "заказ на", "счет на", "сумма заказа", "сумма перевода", "депозит", "общая",
            "סהכ", "סה כ", "סכום", "לתשלום", "עמלה", "עלות", "דמי", "משלוח", "סך הכל", "סך הכול", "מעמ", "פיקדון", "מקדמה", "סכום ביניים",
            "разом", "сума", "до сплати", "комісія", "вартість", "усього",
            "gesamt", "summe", "betrag", "gebühr", "total a pagar", "importe", "montant", "frais", "totale", "importo", "valor", "toplam", "tutar", "razem", "suma", "kwota", "المجموع", "المبلغ", "الإجمالي", "رسوم",
            loose = true,
        )

        /** "It costs $5" is something to learn on the page of a lesson. */
        private val sentence = WordList("cost", "costs", "стоит", "עולה", "עולים", "коштує", "kostet", "cuesta", "coûte", "custa", "costa", "kosztuje")
        private val toSomebody = WordList(
            "to", "recipient", "payee", "beneficiary", "receiver", "from", "iban", "account number", "sort code", "кому", "получател*", "перевод", "с карты", "на карту", "со счета", "на счет", "по номеру", "למוטב", "מוטב", "לכבוד",
            "מחשבון", "לחשבון", "לחשבונו", "נמען", "кому", "отримувач", "empfänger", "destinatario", "bénéficiaire", "alıcı", "odbiorca",
        )
        private val amounts =
            WordList("amount", "you send", "сумма", "сумма перевода", "סכום", "сума", "betrag", "importe", "montant", "importo", "tutar", "kwota", "المبلغ")
        private val payField = WordList(
            "amount", "other amount", "custom amount", "tip", "bid", "your bid", "maximum bid", "offer", "donation", "sum", "сумма", "сумму", "другая сумма", "своя сумма", "чаевые", "ставка", "ставку", "пожертвование", "סכום", "סכום אחר",
            "טיפ", "הצעה", "הצעת מחיר", "תרומה", "сума", "card number", "номер карты", "מספר כרטיס", "cvv", "cvc", loose = true,
        )

        /** A courier sees what he gets, a shop what was sold. */
        private val earned = WordList(
            "for you", "you earn", "you earned", "youll earn", "your earnings", "earnings", "earned", "payout", "your pay", "income", "revenue", "sold", "cashback", "refund", "refunded",
            "won", "prize", "budget", "spent", "owes you", "you are owed", "salary",
            "доход*", "заработ*", "вам начисл*", "ваш доход", "выигр*", "возврат*", "вернем", "вернули", "кешбэк", "кэшбэк", "бюджет", "потрачено", "продано", "выручка", "зарплата", "премия", "вам за заказ",
            "הרווח*", "רווח", "הכנסות", "הכנסה", "תרוויח*", "זיכוי", "החזר", "תקציב", "הוצאתם", "נמכר", "משכורת", "פרס", "зароб*", "дохід*",
        )
        private val over = WordList(
            "payment successful", "payment received", "payment complete", "payment completed", "payment sent", "successfully paid", "order placed", "order confirmed", "order complete", "order received", "order delivered",
            "thank you for your order", "thanks for your order", "thank you for your purchase", "thanks for your purchase", "booking confirmed", "purchase complete", "transfer complete", "transfer successful", "sent successfully",
            "paid on", "you paid", "you were charged", "receipt from", "your receipt", "trip completed", "ride completed", "thanks for riding",
            "оплата прошла", "оплачено", "заказ оформлен", "заказ принят", "заказ доставлен", "спасибо за заказ", "спасибо за покупку", "платеж выполнен", "перевод выполнен", "перевод отправлен", "успешно оплачен*",
            "поездка завершена", "спасибо за поездку", "ваш чек", "бронь подтверждена", "покупка завершена",
            "התשלום התקבל", "התשלום בוצע", "ההזמנה התקבלה", "ההזמנה נמסרה", "תודה על ההזמנה", "תודה על הקנייה", "תודה על הרכישה", "ההעברה בוצעה", "שולם", "הנסיעה הסתיימה", "הקבלה שלך",
            "donation received", "gift received", "thank you for your donation", "thanks for your donation", "thank you for giving", "пожертвование получено", "спасибо за пожертвование", "התרומה התקבלה", "תודה על התרומה", "spende erhalten", "danke für deine spende", "donativo recibido", "don reçu", "donazione ricevuta", "zahlung erhalten", "zahlung erfolgreich", "zahlung eingegangen", "bestellung aufgegeben", "bestellung bestätigt", "kauf abgeschlossen", "pago recibido", "pago realizado", "pedido realizado", "pedido confirmado", "compra realizada", "paiement reçu", "paiement accepté", "commande passée", "commande confirmée",
            "pagamento ricevuto", "ordine effettuato", "ordine confermato", "pagamento recebido", "płatność przyjęta", "zamówienie złożone", "ödeme alındı", "sipariş alındı", "ההזמנה בוצעה", "ההזמנה אושרה", "оплата получена", "заказ подтвержден",
        )

        /** Pages that only look for something. */
        private val filters =
            WordList("filter", "filters", "sort", "sort by", "фильтр", "фильтры", "сортировка", "סינון", "סנן", "מיון", "מסננים", "price range", "диапазон цен", "טווח מחירים", "фільтри")

        /** "Economy", "Comfort": a car has a price here, also when nobody can read it. */
        private val tariff = WordList("тариф", "эконом", "комфорт", "комфорт+", "бизнес класс", "тариф*")
    }
}

/** "Visa 4471", "•••• 4471", "Card ending 1881". */
internal object SavedCard {
    private const val NAMES = "visa|mastercard|master card|maestro|amex|american express|paypal|discover|isracard|diners|мир|ישראכרט|ויזה|מסטרקארד|מאסטרקארד|карт[аеуы]|картк[аиу]|картой|card|karte|carte|tarjeta|carta|kart|karta|cartão|כרטיס|כרטיס אשראי|אשראי"
    private const val ENDING =
        "(?:ending|ends|that ends|finishing)(?: (?:in|with|on))?|mit endziffer|endet auf|terminada en|que termina en|terminant par|se terminant par|terminata in|final|" +
            "(?:оканчива|заканчива)\\p{L}+(?: на)?|на конце|с номером|(?:ה?מסתיי?ם|ה?מסתיי?מת|שמסתיי?ם|ה?נגמר) ב-?|בסיומת|що закінчується на|końcówka"
    private val pattern = Regex(
        "(?<!\\p{L})(?:$NAMES)\\P{L}{0,8}(?:$ENDING)?\\P{L}{0,8}(?!(?:19|20)\\d{2}(?!\\d))\\d{4}(?!\\d)|(?<![•*∙●])[•*∙●]{2,}+\\s*\\d{4}(?!\\d)",
    )

    fun isIn(clean: String): Boolean = pattern.containsMatchIn(clean)
}
