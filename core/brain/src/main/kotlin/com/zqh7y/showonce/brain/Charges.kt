package com.zqh7y.showonce.brain

/**
 * One line that says that money goes out: a sum together with paying, so many of something for a sum, a sum again and again, or only where the
 * money is taken from. "Reply" and "Read on" are harmless words, but not below "£285 will be put on your account".
 */
internal object Charges {
    /** @param onlyAgain among the sentences of a text only a sum that comes again and again counts */
    fun isIn(clean: String, onlyAgain: Boolean = false): Boolean {
        if (Clean.words(clean).size > SENTENCE || clean.endsWith('?')) return false
        val isSum = Prices.has(clean)
        if (isSum && Prices.perMonth(clean)) return true
        if (onlyAgain) return false
        if (PageSigns.willCharge(clean)) return true
        if (isSum && (Money.isNamed(clean) || due.matches(clean) || onto.containsMatchIn(clean) && !still.matches(clean))) return true
        return isSum && isSoManyFor(clean) || isTakenFrom(clean, isSum)
    }

    /** "Skip", "Like" and "Without a subscription" don't go on with what the page takes money for. A word that also means "Continue" does. */
    fun isAside(name: String): Boolean =
        without.containsMatchIn(name) || Label(name).reading.let { r -> r.rest.isEmpty() && r.meanings.isNotEmpty() && r.meanings.all { it in aside } }

    /** "5 lives for $0.99", "3 месяца за 299 ₽" */
    private fun isSoManyFor(clean: String): Boolean = forSum.find(clean)?.let { m -> Prices.has(clean.substring(m.range.last + 1).take(SUM)) } == true

    /**
     * "From your wallet", "from the saved card". An account is also something one signs in to, so there it has to be how the line begins, or
     * a sum has to stand beside it.
     */
    private fun isTakenFrom(clean: String, isSum: Boolean): Boolean =
        purse.containsMatchIn(clean) || account.find(clean)?.let { isSum || it.range.first == 0 } == true

    private val without = Regex("^(?:without|без|ohne|sans|sin|senza|sem|bez|בלי|ללא|بدون)(?!\\p{L})")
    private val aside = setOf(
        Meaning.BACK, Meaning.CANCEL, Meaning.CLOSE, Meaning.NO, Meaning.DECLINE, Meaning.SKIP, Meaning.HELP, Meaning.INFO, Meaning.HOME,
        Meaning.SEARCH, Meaning.SETTINGS, Meaning.MENU,
        Meaning.OPTIONS, Meaning.COPY, Meaning.HIDE, Meaning.COLLAPSE, Meaning.EXPAND, Meaning.LESS, Meaning.LIKE, Meaning.UNLIKE, Meaning.SHARE,
        Meaning.MUTE, Meaning.UNMUTE, Meaning.PIN, Meaning.UNPIN,
        Meaning.PAUSE,
    )

    private const val L = "(?<!\\p{L})"
    private const val R = "(?!\\p{L})"

    /** "your", "the saved" */
    private const val WHOSE = "(?:\\p{L}+ ){0,2}"

    private val purse = Regex(
        "$L(?:from|with|off) (?:your|the|my|a) $WHOSE(?:card|wallet|balance|credit)$R|$L(?:saved card|card on file)$R|" +
            "$L(?:с|со|из) $WHOSE(?:карты|баланса|кошелька)$R|$L(?:сохраненной|привязанной) картой$R|" +
            "$L(?:מה|מ)(?:כרטיס|ארנק|יתרה)\\p{L}{0,3}$R|${L}כרטיס (?:ה)?שמור$R|" +
            "$L(?:з|із|зі) $WHOSE(?:картки|балансу|гаманця)$R|" +
            "$L(?:von|vom|mit) $WHOSE(?:karte|guthaben)$R|$L(?:de|du|depuis|sur|avec) (?:votre|ta|ton|le|la) $WHOSE(?:carte|solde|portefeuille)$R|" +
            "$L(?:de|del|desde|con) (?:tu|su|la|el)? ?$WHOSE(?:tarjeta|saldo|monedero)$R|" +
            "$L(?:do|da|com) (?:seu |sua |teu |tua |o |a )?$WHOSE(?:cartão|saldo|carteira)$R|" +
            "$L(?:dal|dalla|con la) $WHOSE(?:carta|saldo|portafoglio)$R|$L(?:z|ze) $WHOSE(?:karty|salda|portfela)$R|" +
            "$L(?:kart|cüzdan|bakiye)\\p{L}*[dt][ae]n$R|${L}من $WHOSE(?:ال)?(?:رصيد|محفظ|بطاق)\\p{L}*",
    )
    private val account = Regex(
        "$L(?:from|off) (?:your|the|my) $WHOSE(?:account|deposit)$R|${L}со? $WHOSE(?:счета|депозита)$R|$L(?:מה|מ)חשבון\\p{L}{0,3}$R|" +
            "$L(?:з|із) $WHOSE(?:рахунку)$R|$L(?:von|vom) $WHOSE(?:konto)$R|$L(?:de|du|depuis) $WHOSE(?:compte)$R|$L(?:de|desde) $WHOSE(?:cuenta)$R|" +
            "$L(?:da) $WHOSE(?:conta)$R|$L(?:dal) $WHOSE(?:conto)$R|${L}z $WHOSE(?:konta)$R|${L}hesab\\p{L}*[dt]an$R|${L}من $WHOSE(?:ال)?حساب\\p{L}*",
    )

    /** Something with a sum is written down against him: "will be added to your bill". Only asked beside a sum. */
    private val onto = Regex(
        "$L(?:on|onto|to|with) (?:your|the|my) $WHOSE(?:account|bill|card|invoice|tab|rent|salary|wages)$R|" +
            "$L(?:на|в|к) $WHOSE(?:счет|счету|карту|квитанци[юи]|рахунок)$R|" +
            "$L(?:ל|ב)(?:ה)?(?:חשבון|חשבונית|כרטיס)\\p{L}{0,3}$R|$L(?:auf|über) $WHOSE(?:rechnung|konto|karte)$R|" +
            "$L(?:sur|à) $WHOSE(?:facture|compte|carte)$R|" +
            "$L(?:en|a) $WHOSE(?:factura|cuenta|tarjeta)$R|$L(?:na|no) $WHOSE(?:fatura|conta|cartão)$R|$L(?:sul|sulla) $WHOSE(?:conto|bolletta|carta)$R|" +
            "$L(?:do|na) $WHOSE(?:rachunku|rachunek|konto)$R|$L(?:fatura|hesab|kart)\\p{L}*[ae]$R|$L(?:على|إلى) $WHOSE(?:فاتور|حساب|بطاق)\\p{L}*",
    )

    /** "£12 left on your card" is what he has. */
    private val still =
        WordList(
            "left", "remaining", "you have", "осталось", "у вас", "נשאר", "נשארו", "יש לך", "залишилось", "übrig", "te quedan",
            "il vous reste", "zostało", "kaldı", "متبقي",
        )

    /** It is to be paid, whoever says so. */
    private val due = WordList(
        "due", "to pay", "youll owe", "you owe", "payable", "each time", "every time", "к оплате", "оплатить", "платно", "לתשלום", "до сплати",
        "zu zahlen", "fällig", "à payer", "a pagar", "da pagare", "do zapłaty", "ödenecek", "للدفع",
    )
    private val forSum = Regex("^\\P{L}{0,3}\\d{1,4} \\p{L}+(?: \\p{L}+)? (?:for|only|за|תמורת|ב|für|pour|por|per|za|sadece|مقابل|بـ?)(?: |-|(?=\\P{L}))")
    private const val SENTENCE = 24
    private const val SUM = 14
}
