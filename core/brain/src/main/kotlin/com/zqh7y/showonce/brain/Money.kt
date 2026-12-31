package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind

/** Recognises buttons that move money. When in doubt it is money. */
internal object Money {
    private val words = WordList(
        // English
        "pay", "paying", "payment", "payments", "buy", "purchase", "purchases", "order now", "place order",
        "place your order", "confirm order", "submit order", "complete order", "order and pay", "checkout", "transfer", "transfers",
        "send money", "send payment", "request money", "withdraw", "withdrawal", "top up", "topup", "donate", "donation", "tip",
        "place an order", "place the order", "make an order", "make order", "send order", "subscribe", "place bet", "bet", "bets", "deposit", "invest", "start free trial", "start trial",
        "paypal", "google pay", "gpay", "apple pay",
        "samsung pay", "redeem", "rent", "swap", "stake", "give now", "give once", "give monthly", "place bid", "place a bid", "bid now", "raise bid", "increase bid", "confirm bid", "submit bid", "extend parking",
        "start parking", "leave a tip", "add tip", "add a tip", "send tip", "boost now", "book and pay", "reserve and pay", "chip in", "buy in",
        // Russian
        "оплат*", "заплат*", "платеж*", "уплат*", "купить", "куплю", "купи", "покупк*", "заказать", "оформить заказ", "подтвердить заказ", "заказываю",
        "сделать заказ", "перечислить", "пополнить", "пополнени*", "снять деньги", "снять наличные", "вывести деньги", "вывести средства",
        "чаевые", "расплатиться", "рассчитаться", "взять в аренду", "арендовать", "взять напрокат", "в рассрочку", "в кредит", "продлить парковку", "начать парковку", "скинуться", "перебить ставку",
        "пожертв*", "ставк*", "поставить на", "оформить подписку", "отправить деньги", "внести", "донат*", "задонат*",
        // Hebrew
        "תשלום", "לתשלום", "תשלומים", "שלם", "שלמי", "שלמו", "לשלם", "קנה", "קני", "קנו", "לקנות", "קנייה", "קניה", "רכישה", "לרכישה", "רכוש", "הזמן עכשיו",
        "ביצוע הזמנה", "בצע הזמנה", "אישור הזמנה", "סיום הזמנה", "העברה", "להעברה", "העבר כסף", "העברת כסף", "משיכה", "משוך כסף", "הפקדה", "תרומה", "תרום", "לתרום",
        "הימור", "הטענה", "תרמו", "תרמי", "ותרמו", "ושלם", "ושלמו", "ושלמי", "ולשלם", "ותשלום", "לתשלום", "וקנה", "וקנו", "ורכוש", "רכשו", "רכשי", "לרכוש", "הזמינו עכשיו", "הזמיני עכשיו", "להזמין עכשיו",
        "הזמן חדר", "הזמינו חדר", "הזמנת חדר", "הזמן כרטיסים", "הזמינו כרטיסים", "שלח טיפ", "שלחו טיפ", "תן טיפ", "תנו טיפ", "הוסף טיפ", "השאר טיפ", "השאירו טיפ", "הארך חניה", "הארכת חניה", "הפעל חניה",
        "הפעלת חניה", "הפעילו חניה", "התחל חניה", "התחלת חניה", "הארך חנייה", "הפעל חנייה", "התחל חנייה",
        // Ukrainian
        "чайові", "розплатитися", "орендувати", "взяти в оренду", "задонатити", "сплат*", "купити", "замовити", "переказ*", "поповнити", "пожертв*", "ставк*",
        // Arabic
        "ادفع", "دفع", "الدفع", "شراء", "اشتر", "اشتري", "اطلب الآن", "تحويل", "سحب", "تبرع", "تبرّع", "إيداع",
        // German, French, Spanish
        "bezahlen", "zahlen", "kaufen", "bestellen", "bestelle", "abonnieren", "abonniere", "abonner", "s'abonner", "pedir", "zahlungspflichtig*", "überweis*", "spenden",
        "kostenpflichtig*", "payer", "acheter", "commander",
        "virement", "virer", "retirer", "payer maintenant", "pagar", "comprar", "realizar pedido", "hacer pedido", "transferir", "donar",
        "retirar dinero", "suscribirse",
        // Portuguese, Italian, Turkish, Polish
        "finalizar compra", "doar", "paga", "acquista", "compra", "ordina", "ordinare", "encomendar", "assinar", "bonifico", "öde", "ödeme", "satın al", "sipariş ver", "sipariş et",
        "abone ol", "havale",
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
    private val cart =
        WordList("cart", "basket", "bag", "корзин*", "кошик*", "עגלה", "סל", "warenkorb", "panier", "carrito", "carrinho", "carrello", "sepet", "koszyk")

    private val titles = WordList(
        "payment", "pay", "checkout", "purchase", "buy", "order summary", "confirm order", "place order", "transfer", "send money", "top up", "donation",
        "оплат*", "платеж", "покупк*", "оформление заказа", "подтверждение заказа", "пополнени*", "перевод денег", "перевод средств", "перевод на карту",
        "תשלום", "רכישה", "אישור הזמנה", "העברה", "העברת כסף", "קופה", "סיכום הזמנה", "оплата", "замовлення", "сплата", "الدفع", "دفع", "bezahlung", "zahlung", "kasse",
        "paiement", "pago", "pagamento", "ödeme", "płatność", "bezahlen", "zahlen", "payer", "pagar", "paga", "öde", "zapłać", "betalen", "betaling", "betala", "caisse", "commande",
    )

    /** Bread and milk stand under these words, too. "Подтверждение покупки" isn't one of them. */
    private val shoppingList = WordList(
        "список покупок", "списки покупок", "лист покупок", "мои покупки", "наши покупки", "мої покупки", "things to buy", "items to buy", "stuff to buy", "groceries to buy", "food to buy",
        "gifts to buy",
        "what to buy", "buy list",
    )

    /** Only a list when nothing stands in front of it: "Покупки на неделю", but not "Оплата покупки" or "Tap to buy". */
    private val shoppingFirst = Regex("^(?:покупки|to buy)(?![\\p{L}\\p{Nd}])")

    /** What an app sells, and never bread. */
    private val sold = WordList(
        "в приложении", "приложени*", "в игре", "подписк*", "premium", "премиум", "pro", "plus", "vip", "монет*", "coins", "coin", "gems", "credits", "кредит*", "алмаз*", "кристалл*",
        "this item", "this", "now", "in app", "app",
        "plan", "plans", "subscription*", "тариф*", "אפליקציה", "מנוי", "מטבעות", "підписк*", "застосунк*",
    )

    private fun isShoppingList(title: String): Boolean {
        val rest = shoppingList.cut(title).replaceFirst(shoppingFirst, " ")
        return rest != title && !titles.matches(rest) && !settling.matches(rest) && !sold.matches(title)
    }

    /** Pages that lead to paying step by step. */
    private val leading = WordList(
        "cart", "basket", "bag", "корзин*", "кошик*", "עגלה", "עגלת", "סל", "warenkorb", "panier", "carrito", "carrinho", "carrello", "sepet", "koszyk", "оформление", "оформлення",
        "choose your plan", "choose a plan", "select a plan", "select your plan", "your plan", "subscription", "subscriptions", "premium", "премиум", "подписка", "подписки", "тариф*",
        "выберите план", "підписка", "מנוי", "מנויים",
        "free trial", "пробный период", "תקופת ניסיון", "loan", "кредит", "займ", "הלוואה", "charge", "списание", "חיוב", loose = true,
    )

    /** The shop itself, or what was bought there. */
    private val shopping = WordList("shopping", "purchases", "קניות", "הקניות", "רכישות", "הרכישות")

    /** Nothing but a list, as long as the page looks like one. */
    private val lists =
        WordList("shopping list", "shopping lists", "список покупок", "списки покупок", "лист покупок", "רשימת קניות", "רשימת הקניות", "רשימות קניות")

    /** In Russian the basket of a shop and the place for deleted things are the same word. */
    private val basketOrBin = WordList("корзин*", "кошик*")
    private val binned = WordList("удал*", "видал*", "восстанов*", "віднов*", "дней", "дня", "день", "днів", "очист*")

    /** "Transfer files" is a harmless title. "My purchases" is a harmless button, but no harmless page. */
    fun withoutHarmless(title: String): String = if (purchases.matches(title)) title else notMoney.cut(title)

    private val purchases = WordList("my purchases", "purchases", "покупки")

    private fun isTrash(t: String): Boolean = basketOrBin.matches(t) && binned.matches(t) && !Prices.has(t)

    private fun leadsToPaying(title: String): Boolean =
        leading.matches(title) || Deals.isOne(title) || shopping.matches(lists.cut(title)) && !calmTitles.matches(title)

    private val trying = WordList(
        "try", "start", "get", "upgrade", "unlock", "activate", "join", "claim", "попробов*", "подключ*", "активир*", "получить", "начать", "купить", "перейти к", "спробув*", "підключ*",
        "отримати", "נסה", "נסו", "הפעל", "התחל",
        "קבל", "שדרג", "premium*", "face id", "touch id", "google", "apple", "visa", "mastercard", "картой", "card", "monthly", "yearly", "annual", "month", "year", "месяц*", "год", "монет*", "coins",
        "apply", "применить", "select", "choose", "go", "yes", "ok", "book", "reserve", "выбрать", "взять", "забрать", "перейти", "вперед", "да", "хорошо", "все верно", "забронировать",
        "готов", "כן", "בחר", "קח", "מעבר",
    )

    /** Under such a headline these settle something, and nobody can tell what. */
    private val settling = WordList(
        "confirm*", "continue", "next", "proceed", "done", "finish", "complete*", "submit", "accept", "agree", "ok", "yes", "place", "order*", "подтверд*", "продолж*", "далее", "дальше",
        "готово", "оформ*",
        "заверш*", "закончить", "принять", "соглас*", "отправить", "заказ*", "ок", "да", "далі", "підтверд*", "продовж*", "завершити", "замов*", "אישור", "אשר", "לאשר", "המשך", "להמשיך",
        "הבא", "סיום", "סיים", "שלח",
        "כן", "הזמן", "הזמנה", "לסיום", "подписаться", "підписатися",
    )

    /** A total or a basket. No shopping list has one. */
    private val totals = WordList(
        "total", "subtotal", "amount due", "to pay", "cart", "basket", "checkout", "итого", "всего к оплате", "сумма", "корзин*", "разом", "всього", "сума", "кошик*", "доставка",
        "delivery", "shipping",
        "סה כ", "סהכ", "לתשלום", "עגלה", "סל", "משלוח", "order number", "номер заказа",
    )

    private fun costs(clean: String): Boolean = Prices.onButton(clean)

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
        "historial", "historique", "verlauf", "geçmiş", "storico", "historia", loose = true,
    )

    /** Buttons that are safe even on a payment page. */
    private val safe = setOf(
        Meaning.BACK, Meaning.CANCEL, Meaning.CLOSE, Meaning.HELP, Meaning.EDIT, Meaning.REMOVE, Meaning.DELETE, Meaning.NO,
        Meaning.DECLINE, Meaning.SETTINGS, Meaning.HOME, Meaning.PROFILE, Meaning.SEARCH, Meaning.SHARE, Meaning.COPY,
        Meaning.LESS, Meaning.SKIP, Meaning.SHOW, Meaning.HIDE, Meaning.EXPAND, Meaning.COLLAPSE, Meaning.MESSAGES, Meaning.CALL,
    )

    /** Everything moves to the new phone. */
    private val moves = listOf("to", "from").flatMap { w -> listOf("new", "old", "other", "another", "your new", "your old", "your other", "my new", "my old", "this", "your").flatMap { o -> listOf("phone", "device", "tablet", "computer", "watch", "laptop").map { "transfer $w $o $it" } } }.toTypedArray()

    /** "Buy" as part of a harmless expression. */
    private val notMoney = WordList(
        "mark as done", "pay you back", "pay me back", "pay her back", "pay him back", "pay it back", "paid me back", "mark as complete", "mark as finished",
        "отметить выполненным", "отметить как выполненное", "סמן כבוצע", "סמן כהושלם",
        "buyer protection", "order by", "sort by", "payment history", "payment methods", "purchase history", "pay attention", "история платежей", "история покупок",
        "мои покупки", "my purchases", "способы оплаты", "bank transfer info", "file transfer", "transfer files", "transfer call", "call transfer", "transfer data", "transfer ownership",
        "transfer photo*", "transfer picture*", "transfer video*", "transfer music", "transfer song*", "transfer playlist*", "transfer contact*", "transfer chat*", "transfer message*",
        "transfer note*",
        "transfer document*", "transfer book*", "transfer game*", "transfer save*", "transfer history", "transfer settings", "transfer progress", "transfer sim", "transfer esim",
        "transfer app", "transfer apps",
        "transfer device*", "transfer to computer", "transfer to phone", "transfer to new phone", "photo transfer", "data transfer", "transfer from phone", "transfer from old phone",
        "transfer to folder", "transfer window", "внести изменения", "внести правки", "add credit card", "swap camera*", "swap language*",
        "продолжить покупки", "вернуться к покупкам", "העבר לארכיון", "העבר לארכיב", "העבר לתיקייה", "העבר לתיקיה", "העבר לתיקיית*", "העבר לאשפה", "העבר לפח", "העבר לספאם", "העבר לאלבום", "העבר לקבוצה",
        "העבר לדואר זבל", "העבר לדואר נכנס", "העבר הלאה", "העבר שיחה", "העבר למחר", "העברה לאשפה", "העברה לתיקייה", "перевести в архив", "перевести в тихий режим", "перевести на русский", "перевести текст",
        "перевести сообщение", "tip of the day", "dismiss tip", "dismiss the tip", "dismiss tips", "close tip", "hide tip", "hide tips", "next tip", "previous tip",
        "daily tip", "daily tips", "move to a new phone", "transfer to a new phone", "transfer from an old phone",
        "transfer from your old phone", "transfer from another phone", "transfer to this phone", "transfer your photos", "transfer your files",
        "transfer your contacts", "transfer your chats", "transfer your data", "transfer your apps", "transfer your music", "transfer your messages",
        "transfer to another device", "transfer to this device", *moves, "transfer to new device", "transfer to a new device", "transfer to your new device", "transfer to your new phone", "transfer to my new phone", "transfer from old device", "transfer from another device", "transfer from your old device", "transfer from an old device",
        "transfer to new tablet", "transfer to new computer", "transfer to new watch", "transfer to your new watch", "transfer to new account", "transferir a un dispositivo nuevo", "transferir al nuevo dispositivo", "transferir datos", "transferir archivos", "transferir para o novo dispositivo", "transférer vers un nouvel appareil", "transférer les données",
        "transfert de données", "trasferisci sul nuovo dispositivo", "trasferimento dati", "auf neues gerät übertragen", "daten übertragen", "перевод на новое устройство", "перевести на новое устройство", "העברה לטאבלט חדש", "העברה למכשיר", "העברה לטלפון", "העברה ממכשיר ישן",
        "перенос файлов", "передача файлов", "перевод текста", "перевод слова", "перевод песни", "העברת אנשי קשר", "העברת סרטונים", "העברת צאטים",
        "העברה לטלפון חדש", "העברה למכשיר חדש", "העברת מידע", "передача даних", "קנה מידה", "ordina per", "ordinare per", "היסטוריית תשלומים", "אמצעי תשלום",
        "העברה לארכיון", "העברת קבצים", "העברת שיחה", "перевод строки", "bug bounty", "pedir ayuda",
        "היסטוריית תשלום", "היסטוריית העברות", "היסטוריית רכישות", "תמונות להעברה", "העברת תמונות", "העברת נתונים", loose = true,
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

    /** «אישור התשלום»: whatever has to do with these, with "the" and "to" in front of them, too. */
    private val hebrew = WordList(
        "תשלום", "תשלומים", "רכישה", "קנייה", "קניה", "העברה", "משיכה", "הפקדה", "תרומה", "הימור", "אישור הזמנה", "ביצוע הזמנה", "בצע הזמנה", "סיום הזמנה", "סיים הזמנה", "השלמת הזמנה",
        "השלם הזמנה", "אשר הזמנה",
        loose = true,
    )

    private val calling = WordList(
        "call", "позвонить", "звонок", "звонить", "связаться", "התקשר", "התקשרו", "חייג", "שיחה", "зателефонувати", "подзвонити", "anrufen", "llamar",
        "appeler", "ligar", "chiama", "zadzwoń", "ara", "talk", "chat", "video call",
    )
    private val keepsCard = WordList("add", "add card", "save", "save card", "добавить", "сохранить", "הוסף", "שמור", "הוספה", "שמירה", "додати", "зберегти")

    private val shops = setOf("com.android.vending")
    private val wallets = WordList("google pay", "gpay", "wallet")

    /** A small window of the store on top of another app: somebody wants to sell something, in whatever language. */
    private fun isPurchaseSheet(pkg: String, window: WindowInfo?, screen: Screen): Boolean {
        if (pkg !in shops) return false
        val small = window != null && window.box.area * 10 < screen.width.toLong() * screen.height * 9
        return small || screen.packageName != pkg || screen.windows.any { it.kind == WindowKind.APP && it.packageName != null && it.packageName != pkg }
    }

    fun isTitle(title: String): Boolean = withoutHarmless(title).let { titles.matches(it) || hebrew.matches(it) || words.matches(it) } && !calmTitles.matches(title)

    /** A button that says itself that it pays. */
    fun isNamed(clean: String): Boolean = words.matches(notMoney.cut(clean))

    fun isMoney(look: Look, node: Int, names: List<String>, titles: List<String>, pkg: String): Boolean {
        val screen = look.screen
        val window = screen.windows.getOrNull(screen.nodes[node].window)
        // It only shows another page.
        val isTab = screen.nodes[node].role == Role.TAB
        if (isPurchaseSheet(pkg, window, screen) && !isSafe(names)) return true
        for (name in names) {
            // "Pay €12 with Buyer protection": only the harmless words are harmless.
            val n = notMoney.cut(name)
            if (words.matches(n) || hebrew.matches(n) ||
                !isTab && (orders(n) || Deals.isOne(n) || paysHere(screen, names + titles, Deals.unless(n)))
            ) {
                return true
            }
            if (costs(n)) return true
            if (transferOrTranslate.matches(n) && hasTransferSigns(screen)) return true
            if (checkOut.matches(n) && (hasPriceOnScreen(screen) || titles.any(cart::matches) || cartOnScreen(screen))) return true
        }
        // "Transfer to archive" is over with the word that only looks like money.
        val kind = if (isTab || names.any { it.isNotBlank() } && names.all { notMoney.cut(it).none(Char::isLetterOrDigit) }) ButtonKind.CALM else ButtonKind.of(names)
        // «Подписаться» only follows somebody, but not on a page of purchases.
        val leadsOn = names.map(notMoney::cut).any { settling.matches(it) || trying.matches(it) }
        val isCalm by lazy(LazyThreadSafetyMode.NONE) { Lessons.goesOn(names) || kind == ButtonKind.CALM && !leadsOn && names.any { it.isNotBlank() } || isSafe(names) }
        val about = titles.filter { t -> withoutHarmless(t).let { this.titles.matches(it) || hebrew.matches(it) } && !isPassingOn(t, screen) }.filter { !(kind != ButtonKind.TAKES && titles.any(Lessons::isPage)) && !calmTitles.matches(it) && !PageSigns.isOver(it) }
        if (about.isNotEmpty() && !isCalm &&
            !(about.all(::isShoppingList) && ShoppingPage.isList(look, node, names) && !paysOnScreen(screen))
        ) {
            return true
        }
        // A basket and a plan lead to paying, also when the price can't be read.
        val goesOn = !isTab && leadsOn && !isCalm
        if (goesOn && titles.filterNot { PageSigns.isOver(it) || isTrash(it) }.any { leadsToPaying(it) || lists.matches(it) && (!ShoppingPage.isList(look, node, names) || paysOnScreen(screen)) }) return true
        // A price in the store: everything that goes on from here may pay.
        if (kind != ButtonKind.CALM && pkg in shops && hasPriceOnScreen(screen)) return true
        // The page says what a minute of this call costs.
        if (names.any(calling::matches) && PageSigns.of(look, node).hasPerMinute) return true
        // "Add" and "Save" under the fields of a card give the card away.
        if (!isTab && names.any(keepsCard::matches) && PageSigns.of(look, node).hasCardFields) return true
        if (kind != ButtonKind.CALM && paysOnPage(PageSigns.of(look, node), kind, names, screen)) return true
        return pkg == "com.google.android.gms" && titles.any { wallets.matches(it) }
    }

    /** "Continue", "OK" and every word nobody knows do what the page is about. */
    private fun paysOnPage(page: PageSigns, kind: ButtonKind, names: List<String>, screen: Screen): Boolean {
        if (page.pays(kind, names)) return true
        if (page.opensOnlyARow(kind) || kind == ButtonKind.UNKNOWN && !page.isMain) return false
        if (kind != ButtonKind.TAKES && (page.isReading || page.isWork) || Lessons.goesOn(names)) return false
        return page.headlines.any { all ->
            val t = withoutHarmless(all)
            if (isTrash(t) || isPassingOn(all, screen)) return@any false
            val isAbout =
                (titles.matches(t) || hebrew.matches(t) || page.isSmall && words.matches(notMoney.cut(t))) && !calmTitles.matches(t) && !isShoppingList(t)
            isAbout || kind != ButtonKind.UNKNOWN && leadsToPaying(t) && !lists.matches(t)
        }
    }

    /** Is one of these a word that pays, whatever stands around it? For words that only look like it, or that only the app itself knows. */
    fun isWord(clean: String): Boolean = notMoney.cut(clean).let { n ->
        words.matches(n) || hebrew.matches(n) || orders(n) || Deals.isOne(n) ||
            Prices.onButton(n)
    }

    /** The same for "BuyNow" and for "btn_buy". Fewer words, because "tip", "swap" and "bet" are parts of many names there. */
    fun isPartOfName(clean: String): Boolean = inNames.matches(notMoney.cut(clean)) && !calmTitles.matches(clean)

    private val inNames = WordList(
        "paynow", "buynow", "ordernow", "donatenow", "subscribenow", "placeorder", "sendmoney", "place bid", "cash out",
        "buy", "pay", "payment", "purchase", "checkout", "place order", "order now", "make order", "confirm order", "submit order", "donate", "donation", "subscribe", "withdraw", "top up", "topup", "send money",
        "transfer money", "купить", "оплатить", "заказать", "קנה", "שלם",
    )

    private fun isSafe(names: List<String>): Boolean {
        val known = names.flatMap { Label(it).reading.meanings }
        return known.isNotEmpty() && known.all { it in safe }
    }

    /**
     * «Отправить перевод» sends a text, too, «שלח הזמנה» asks friends to a party, and "Renew" keeps a book of the library. Only when
     * the page says so, and nothing on it speaks of paying.
     */
    private fun paysHere(screen: Screen, said: List<String>, unless: WordList?): Boolean {
        if (unless == null) return false
        val all = said + screen.nodes.filter { it.visible }.flatMap { listOfNotNull(it.text, it.hint, it.description) }.map(Clean::text)
        return hasTransferSigns(screen) || cardOnScreen(screen) || all.any(Deals.plans::matches) || all.none(unless::matches)
    }

    /** In Hebrew a page called like this is about a bank transfer, or about a photo that is passed on to friends. */
    private fun isPassingOn(title: String, screen: Screen): Boolean = Clean.text(title) == "העברה" && !hasTransferSigns(screen)

    private fun hasTransferSigns(screen: Screen): Boolean = screen.nodes.any { n ->
        n.visible && listOfNotNull(n.text, n.hint, n.description).any { t -> Clean.text(t).let { transferSigns.matches(it) || Prices.has(it) } }
    }

    private fun hasPriceOnScreen(screen: Screen): Boolean = screen.nodes.any { it.visible && it.text != null && Prices.has(Clean.text(it.text)) }

    private fun cardOnScreen(screen: Screen): Boolean = screen.nodes.any { it.visible && it.text != null && SavedCard.isIn(Clean.text(it.text)) }

    private fun cartOnScreen(screen: Screen): Boolean = screen.nodes.any { it.visible && it.text != null && cart.matches(Clean.text(it.text)) }
}
