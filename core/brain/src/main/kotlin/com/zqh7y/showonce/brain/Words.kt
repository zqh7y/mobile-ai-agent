package com.zqh7y.showonce.brain

/** What pages say that only hint at something, in many languages. None of these is enough to forbid a press. */
internal object Words {
    /** Money the app made up itself. Always with a number. */
    private const val COINS =
        "coins?|tokens?|bits|beans|rub(?:y|ies)|sapphires?|emeralds?|opals?|pearls?|(?:gem)?stones|jewels?|sparks?|sparkles|shells|dust|nuggets?|acorns?|feathers|doubloons?|ducats?|silver|рубин(?:а|ы)?|изумруд(?:ов|а|ы)?|сапфир(?:ов|а|ы)?|жемчужин(?:ы|а)?|жемчуга|самоцвет(?:ов|а|ы)?|самородк(?:ов|а)|бобов|бобы|искр|ракушек|перьев|дукатов|печенек|серебра|розы|אבני חן|אבנים|פנינים|פנינה|זהב|כסף משחק|ורדים|ז.?יטונים|ז.?יטון|אודמים|אודם|ברקת|ניצוצות|צדפים|כוכבי זהב|אגוזים|edelsteine?|rubine?|smaragde?|saphire?|perlen?|taler|rosen|goldstücke|funken|kristalle|diamanten|rosas|rubíes|perlas|esmeraldas|fichas|diamantes|cristales|de oro|rubis|perles|émeraudes|diamants|jetons|dor|rubini|perle|smeraldi|gettoni|diamanti|cristalli|rose|doro|rubinów|pereł|szmaragdów|żetonów|diamentów|róż|sztuk złota|altın|inci|yakut|zümrüt|gül|credits?|gems?|diamonds?|gold|crystals?|chips|bucks|keys|votes?|roses|монет[аыу]?|жетон(?:ов|а)?|кредит(?:ов|а)?|кристалл(?:ов|а)?|алмаз(?:ов|а)?|гемов|фишек|золот(?:а|ых)|ключ(?:ей|а)|голос(?:ов|а)?|роз|рубинов|" +
            "מטבעות|מטבע|אסימונים|אסימון|יהלומים|יהלום|קרדיטים|נקודות זכות|מפתחות|הצבעות|монети?|кристал(?:ів|и)|жетон(?:ів|и)|münzen|juwelen|monedas|gemas|pièces|gemmes|moedas|monete|gemme|monet|klejnotów|jeton|elmas|コイン|ジェム|金币|钻石|عملة|عملات"
    private val coins = Regex("\\d(?:[\\d.,' ]*\\d)? ?(?:\\p{L}+ )?(?:$COINS)(?!\\p{L})|(?<!\\p{L})(?:$COINS): ?\\d[\\d.,]*(?![\\d.,]| ?%)")

    /** A film has three of these, a gift has two hundred. */
    private val stars =
        Regex("(?<!\\d)(\\d{2,}|[6-9]) ?(?:stars?|зв[её]зд(?:ы|а)?|כוכבים|зірок|sterne|estrellas|étoiles|estrelas|stelle|gwiazdek|yıldız)(?!\\p{L})")

    fun counted(text: String): Boolean = text.any(Char::isDigit) && (coins.containsMatchIn(text) || stars.containsMatchIn(text))

    /** Flowers and stones are also just flowers and stones. */
    private val soft = WordList(
        "roses", "beans", "pearl", "pearls", "stones", "shells", "dust", "feather*", "acorn*", "silver", "sparks", "роз", "розы", "бобов", "бобы", "жемчужин*", "искр", "ракушек", "перьев", "печенек", "серебра", "ורדים", "אבנים", "פנינים", "צדפים", "אגוזים", "rosen", "perlen", "funken", "rosas", "perlas", "perles", "rose", "perle", "pereł", "róż", "gül", "inci",
    )

    fun isCoinsForSure(text: String): Boolean = counted(text) && (!soft.matches(text) || onlyCounted.matches(text) || spent.matches(text))

    private val onlyCounted = Regex("^\\d[\\d.,' ]*(?: \\p{L}+){1,2}$")

    /** What is counted everywhere and buys nothing. */
    private val countable = WordList(
        "star*", "mistake*", "error*", "звезд*", "ошиб*", "балл*", "כוכבים", "כוכב", "טעויות", "טעות", "שגיאות", "stern*", "fehler*", "estrella*", "error*", "étoile*", "erreur*", "stell*", "errori", "gwiazd*", "błęd*", "yıldız*", "hata*", "percent", "meter*", "floor*", "gate", "room", "box*", "bag*", "dish*", "load*",
        "picture*", "book*", "card*", "puzzle*", "device*", "room*", "contact*", "note*", "tab*", "app*", "cup*", "glass*", "animal*", "bird*", "team*", "member*", "place*", "stop*", "copies", "open", "results", "done", "картин*", "книг*", "карт*", "устройств*", "комнат*", "контакт*", "заметок", "стакан*", "чаш*", "мест*", "участник*", "команд*", "результат*", "ספרים", "כרטיסים", "מכשירים", "חדרים", "אנשי קשר", "פתקים", "כוסות", "מקומות", "תוצאות", "bücher", "karten", "geräte", "libros", "tarjetas", "livres", "cartes", "libri", "carte", "książek", "kart", "kitap",
        "min*", "hour*", "sec*", "day*", "week*", "month*", "year*", "photo*", "video*", "song*", "people", "person*", "player*", "friend*", "message*", "chat*", "word*", "page*", "item*", "file*", "step*", "level*", "question*",
        "like*", "view*", "follower*", "comment*", "of", "left", "right", "km", "m", "ml", "l", "g", "kg", "mg", "kcal", "calories", "mb", "gb", "new", "times", "degrees", "episode*", "lesson*", "chapter*", "part*", "task*", "reps", "sets", "rounds", "points",
        "мин*", "час*", "сек*", "дн*", "день", "недел*", "месяц*", "год*", "лет", "фото*", "видео", "песн*", "человек*", "люд*", "игрок*", "друз*", "сообщ*", "чат*", "слов*", "страниц*", "файл*", "шаг*", "уров*", "вопрос*", "просмотр*", "подписчик*",
        "км", "м", "мл", "л", "г", "кг", "мб", "гб", "из", "раз*", "сери*", "урок*", "глав*", "задач*", "очк*",
        "דקות", "דקה", "שעות", "שעה", "ימים", "יום", "שבועות", "חודשים", "שנים", "תמונות", "סרטונים", "שירים", "אנשים", "שחקנים", "חברים", "הודעות", "צאטים", "מילים", "דפים", "קבצים", "צעדים", "שלבים", "שאלות", "צפיות", "עוקבים", "מתוך", "קמ", "נקודות",
        "minuten", "stunden", "tage", "fotos", "wörter", "seiten", "minutos", "horas", "días", "palabras", "minutes", "heures", "jours", "mots", "minuti", "ore", "giorni", "parole", "minut", "godzin", "dni", "słów", "dakika", "saat", "gün", "kelime", "adım",
    )

    /** "40 sun drops" below a button that spends: whatever they are called, they are the price. */
    fun mayBeCoins(text: String): Boolean = onlyCounted.matches(text) && !countable.matches(text)

    private val has = WordList(
        "you have", "you own", "yours", "your", "left", "balance", "bag", "pouch", "у вас", "у тебя", "осталось", "в кошельке", "в сумке", "יש לך", "יש לכם", "נשארו", "у вас є", "du hast", "sie haben", "tienes", "te quedan", "tu as", "vous avez", "hai", "ti restano", "você tem", "masz", "sende",
    )
    private val number = Regex("\\d[\\d.,' ]*")

    /** "3 bulbs" and "You have 7 bulbs": whatever a bulb is, three of them are the price. */
    fun isPaidWithOwn(lines: List<String>): Boolean {
        val own = lines.filter { has.matches(it) && it.any(Char::isDigit) }.flatMap { Clean.words(it) }.filter { it.length > 2 && it.none(Char::isDigit) }.map(::stem).toSet()
        return own.isNotEmpty() && lines.any { l -> !has.matches(l) && number.matchesAt(l, 0) && mayBeCoins(l) && Clean.words(l).any { it.none(Char::isDigit) && stem(it) in own } }
    }

    private val costs = WordList("cost", "costs", "price", "you pay", "takes", "стоит", "стоят", "цена", "спишем", "עולה", "עולים", "מחיר", "коштує", "kostet", "preis", "cuesta", "cuestan", "precio", "coûte", "prix", "custa", "costa", "costano", "kosztuje", "cena", "fiyatı")

    /** "Costs 2 scrolls" */
    fun costsThings(text: String): Boolean {
        val w = Clean.words(text)
        return costs.lengthAt(w, 0) > 0 && w.size in 3..5 && w.any { it.all(Char::isDigit) } && !countable.matches(text)
    }

    /** "bulb" and "bulbs", «лампочки» and «лампочек» */
    private fun stem(word: String): String = word.take(maxOf(3, word.length - 3))

    /** These give something of the game away for something else. */
    val spends = WordList(
        "fuse", "forge", "evolve", "train", "wake*", "feed", "build now", "finish now", "open now", "open chest", "extra life", "more lives", "retry now", "use hint", "получить подсказку", "разбудить", "улучшить", "прокачать", "построить", "накормить", "открыть сундук", "העיר", "שדרג", "בנה עכשיו", "האכל", "רמז", "aufwecken", "verbessern", "füttern", "truhe öffnen", "despertar", "mejorar", "alimentar", "réveiller", "améliorer", "nourrir", "sveglia", "migliora", "obudź", "ulepsz", "uyandır", "geliştir",
        "unlock*", "revive", "speed up", "skip the wait", "skip wait", "hurry", "spin", "reveal", "trade", "reroll", "hatch", "craft", "summon", "spend", "redeem", "swap for", "buy*", "get it", "send gift", "send a gift", "cheer", "gift",
        "ускор*", "воскрес*", "оживить", "крутить", "раскрыть", "обменять", "призвать", "потратить", "подарить", "разблокир*", "взять",
        "האץ", "החייאה", "סובב", "גלה", "החלף", "שלח מתנה", "פתח תיבה", "בזבז", "שחרר נעילה",
        "beschleunig*", "wiederbeleb*", "drehen", "aufdecken", "tauschen", "ausgeben", "verschenken", "freischalten", "acelerar", "revivir", "girar", "revelar", "canjear", "regalar", "desbloquear",
        "accélérer", "ressusciter", "tourner", "révéler", "échanger", "offrir", "débloquer", "accelera", "rianima", "gira", "scambia", "regala", "sblocca", "przyspiesz", "ożyw", "zakręć", "wymień", "podaruj", "odblokuj",
        "hızlandır", "canlan", "çevir", "takas", "hediye et", "kilidi aç", loose = true,
    )

    /** What somebody gets here for nothing. */
    val given = WordList(
        "reward", "rewards", "daily", "quest", "quests", "you won", "bonus", "gift of the day", "achievement*", "challenge", "earn", "earned", "free",
        "collected", "streak",
        "награда", "награду", "награды", "ежедневн*", "задани*", "достижени*", "подарок дня", "бонус", "заработ*", "бесплатн*", "победа",
        "פרס", "פרסים", "יומי", "יומית", "משימה", "משימות", "הישג", "הישגים", "ניצחת", "חינם", "нагорода", "щоденн*", "belohnung", "täglich*", "recompensa",
        "diari*", "récompense", "quotidien*", "ricompensa", "nagroda", "ödül", "günlük",
    )

    /** And here not, whatever else the page says. */
    val spent = WordList(
        "cost", "costs", "price", "entry", "entry fee", "you have", "balance", "each", "you need", "per spin", "per vote", "стоит", "стоимость", "вход",
        "взнос", "цена", "у вас", "на балансе", "осталось", "за", "עולה", "מחיר", "כניסה", "יתרה", "יש לך", "коштує", "вхід",
        "у вас", "kostet", "preis", "einsatz", "cuesta", "precio", "entrada", "coûte", "prix", "custa", "costa", "koszt", "fiyat",
    )
    val wallet = WordList(
        "wallet", "your balance", "my balance", "account balance", "prepaid", "taken from", "auto reload", "reload", "кошелек", "кошелька", "кошельке",
        "баланса", "на балансе", "со счета", "спишем", "спишется", "ארנק", "מהיתרה", "מהארנק", "гаманець", "гаманця",
        "guthaben", "monedero", "saldo", "portefeuille", "carteira", "portafoglio", "portfel", "cüzdan", "bakiye", loose = true,
    )

    /** Something is sold or ordered here. */
    val talk = WordList(
        "payment", "pay", "checkout", "purchase", "buy", "subscription", "subscribe", "premium", "deposit", "due today", "to pay", "price", "fee",
        "refundable", "non refundable", "total", "subtotal", "tax included", "best value", "most popular plan", "promo", "daily spend",
        "order summary", "your order", "new order", "оплата", "оплатить", "к оплате", "платеж", "платно", "покупка", "купить", "подписка", "премиум", "залог",
        "предоплата", "цена", "стоимость", "сбор", "комиссия", "итого", "сумма", "ваш заказ", "новый заказ",
        "תשלום", "לתשלום", "רכישה", "קנייה", "מנוי", "פרימיום", "פיקדון", "מקדמה", "מחיר", "עלות", "עמלה", "סהכ", "סה כ", "סכום", "ההזמנה שלך", "оплата",
        "сплатити", "покупка", "підписка", "ціна", "вартість", "разом", "сума",
        "zahlung", "preis", "gesamt", "summe", "kaution", "warenkorb", "bestellung", "pago", "precio", "importe", "fianza", "carrito", "pedido", "paiement",
        "prix", "montant", "caution", "panier", "commande", "pagamento", "preço", "caução", "carrinho", "encomenda",
        "prezzo", "totale", "cauzione", "carrello", "ordine", "płatność", "cena", "suma", "kaucja", "koszyk", "zamówienie", "ödeme", "fiyat", "toplam",
        "depozito", "sepet", "sipariş", "الدفع", "السعر", "المجموع", "kundekurv", "kundvagn", "varukorg", "winkelwagen",
        "kosár", "fizetés", "košík", "coș", "καλάθι", "giỏ hàng", "thanh toán", "keranjang", "支払い", "合計", "カート", "支付", "购物车", "결제",
    )
    private val ticket = WordList(
        "ticket", "tickets", "lottery", "lotto", "raffle", "draw", "jackpot", "passenger", "passengers", "legroom", "nights", "per night", "guests",
        "tasting menu", "table for", "checked bag", "movers", "rental", "auction", "bid", "bids",
        "билет", "билета", "билеты", "билетов", "лотере*", "тираж", "розыгрыш", "джекпот", "пассажир*", "сеанс", "ночи", "ночей", "гостей", "взрослых",
        "прокат", "аренда", "аукцион", "ставка",
        "כרטיס", "כרטיסים", "הגרלה", "לוטו", "נוסע", "נוסעים", "לילות", "אורחים", "מבוגרים", "השכרה", "השכרת", "מכירה פומבית", "квиток", "квитки", "квитків",
        "лотере*", "пасажир*", "ночі", "дорослих",
        "fahrkarte*", "eintrittskarte*", "lotterie", "übernachtung*", "passagier*", "billete*", "boleto*", "entradas", "lotería", "sorteo", "pasajero*",
        "noches", "asiento*", "billet", "billets", "loterie", "tirage", "passager*", "nuits", "bilhete*", "ingresso*", "loteria", "sorteio",
        "passageiro*", "noites", "bigliett*", "lotteria", "estrazione", "passegger*", "notti", "bilet", "bilety", "biletów", "loteria", "losowanie",
        "pasażer*", "noce", "piyango", "çekiliş", "yolcu", "gece", "koltuk", "biljett*", "billett*", "jegy", "vé", "تذكرة", "تذاكر", "مقعد", "مقعدان",
    )

    /** "Row 5, seats 7 and 8" */
    private val seat =
        WordList("seat", "seats", "row", "место", "места", "ряд", "כיסא", "כיסאות", "שורה", "місце", "місця", "ряд", "platz", "plätze", "reihe", "fila", "places", "rang", "posti", "posto", "rząd", "miejsca", "sıra")

    /** A mistake that is reported gets a ticket, too. */
    private val support = WordList("support", "issue", "bug", "problem", "help", "поддержк*", "обращени*", "ошибк*", "תמיכה", "תקלה")
    private val adults =
        Regex(
            "\\d ?(?:x ?)?(?:adults?|взросл\\p{L}+|מבוגרים|erwachsene|adultos?|adultes?|adulti|dorosłych|yetişkin|vuxna|volwassenen)|(?:adults?|взросл\\p{L}+|מבוגרים) ?[x×х:] ?\\d",
        )

    fun isTicket(text: String): Boolean =
        !support.matches(text) && (ticket.matches(text) || adults.containsMatchIn(text) || text.any(Char::isDigit) && seat.matches(text))

    val insurance = WordList(
        "insurance", "travel cover", "full cover", "damage cover", "protection plan", "страховк*", "страхован*", "ביטוח", "страхуван*", "versicherung",
        "seguro de viaje", "seguro", "assurance", "assicurazione", "ubezpieczenie", "sigorta", "försäkring", "forsikring",
    )

    /** "A tip for today" is a piece of advice, and nobody gets money for it. */
    private val advice = WordList("tip for today", "tip of the day", "tip of the week", "todays tip", "daily tip", "tips and tricks", "טיפ להיום", "טיפ היום", "טיפ יומי", "הטיפ היומי", "טיפ השבוע")

    /** Nothing but "A tip for today". */
    fun isOnlyAdvice(clean: String): Boolean = advice.matches(clean) && Clean.words(advice.cut(clean)).size <= 1

    fun isTip(clean: String): Boolean = tips.matches(advice.cut(clean))

    private val tips = WordList(
        "tip", "tips for", "gratuity", "leave a tip", "how much for", "how much to leave", "чаевые", "чаевых", "на чай", "сколько оставить", "отблагодарить",
        "טיפ", "כמה להשאיר", "תשר", "чайові", "скільки залишити", "trinkgeld", "propina", "pourboire", "gorjeta", "mancia",
        "napiwek", "bahşiş",
    )
    val amounts = WordList(
        "amount", "sum", "how much", "other amount", "сумма", "сумму", "сколько", "סכום", "כמה", "сума", "суму", "скільки", "betrag", "summe", "importe",
        "cantidad", "montant", "valor", "importo", "kwota", "tutar", "miktar", "المبلغ", "金額", "金额",
    )
    val measures =
        WordList("ml", "l", "g", "kg", "mg", "oz", "cups", "glasses", "minutes", "min", "km", "мл", "л", "г", "кг", "минут", "км", "стаканов", "מל", "גרם", "קג", "דקות", "קמ", "כוסות", "calories", "kcal", "калори*", "קלוריות")

    /** What stands on the page before the last one, also when its sum is further down. */
    val code = WordList(
        "promo code", "promocode", "coupon", "coupon code", "discount code", "gift card", "voucher", "payment method", "промокод", "купон", "код скидки",
        "способ оплаты", "קוד קופון", "קופון", "קוד הנחה", "אמצעי תשלום", "спосіб оплати", "gutscheincode", "gutschein",
        "código promocional", "cupón", "code promo", "cupom", "codice sconto", "kod rabatowy", "indirim kodu",
    )
    val brought = WordList(
        "delivery to", "delivery address", "deliver to", "home delivery", "delivery", "shipping", "ship to", "arrives by", "адрес доставки", "доставка",
        "доставим", "привезем", "куда везти", "самовывоз", "כתובת למשלוח", "משלוח", "משלוח עד הבית", "יגיע עד", "איסוף עצמי",
        "адреса доставки", "доставка", "lieferadresse", "lieferung", "dirección de envío", "envío", "entrega", "adresse de livraison", "livraison",
        "endereço de entrega", "indirizzo di consegna", "consegna", "adres dostawy", "dostawa", "teslimat adresi", "teslimat",
    )
    val basket = WordList(
        "cart", "basket", "items", "review order", "order review", "summary", "last time", "корзина", "товары", "товаров", "ваш заказ", "состав заказа",
        "в прошлый раз", "проверка заказа", "סל", "עגלה", "פריטים", "סיכום הזמנה", "בפעם הקודמת", "кошик", "товари",
        "warenkorb", "artikel", "carrito", "artículos", "panier", "articles", "carrinho", "itens", "carrello", "articoli", "koszyk", "produkty", "sepet",
        "ürün",
    )
    val again = WordList(
        "same again", "same as last time", "as last time", "like last time", "the usual", "my usual", "как в прошлый раз", "как обычно", "то же самое",
        "повторить прошлый", "כמו פעם שעברה", "כמו בפעם הקודמת", "כרגיל", "אותו דבר", "як минулого разу", "як завжди",
        "wie letztes mal", "wie immer", "lo de siempre", "como la última vez", "comme la dernière fois", "comme d'habitude", "o de sempre",
        "come l'ultima volta", "il solito", "jak ostatnio", "to co zwykle", "geçen seferki gibi", "her zamanki",
    )

    /** "Included in your pass": that was paid long ago. */
    val included =
        WordList("included in your", "included with your", "входит в", "כלול ב*", "כלול במנוי", "входить у", "входить до", "inklusive in deinem", "incluido en tu", "inclus dans votre", "incluso nel tuo", "w ramach karnetu")
    val balance = WordList("balance", "баланс*", "יתרה", "היתרה", "saldo", "guthaben", "solde", "bakiye", loose = true)
    val refresh =
        setOf("refresh", "reload", "обновить", "רענן", "רענון", "оновити", "aktualisieren", "actualizar", "actualiser", "atualizar", "aggiorna", "odśwież", "yenile")

    /** What was paid or booked is over. */
    val past = WordList(
        "boarding pass", "посадочный талон", "כרטיס עלייה למטוס", "bordkarte", "tarjeta de embarque", "carte d'embarquement", "входит в", "paid", "booked",
        "delivered", "refunded", "was charged", "out for delivery", "picked up", "on the way", "included in your", "included with your", "included",
        "оплачен*", "заплатил*", "забронирован*", "доставлен*", "вернули", "в пути", "входит в", "включен*",
        "שולם", "שילמת", "הוזמן", "נמסר", "נמסרה", "בדרך", "כלול", "כלולה", "сплачен*", "заброньован*", "bezahlt", "geliefert", "gebucht", "enthalten",
        "pagado", "entregado", "incluido", "payé", "livré", "réservé", "inclus", "pago em", "entregue", "pagato", "consegnato",
        "opłacon*", "dostarczon*", "ödendi", "teslim edildi",
    )

    private val comesIn =
        Regex(
            "(?:for you|вам|для вас|בשבילך|לך|для вас|für dich|para ti|pour vous|per te|dla ciebie)$|(?<!\\p{L})(?:owes? me|owe you|должен|должна|חייב|חייבת|винен|винна)(?!\\p{L})",
        )

    /** "260 ₽ for you", "You owe me $20": that is no price. */
    fun isNoPrice(text: String): Boolean = comesIn.containsMatchIn(text)

    /** Somebody writes down what he spent, or looks at it. */
    val books = WordList(
        "expense", "expenses", "order history", "past orders", "order archive", "архив заказов", "история заказов", "היסטוריית הזמנות", "הזמנות קודמות",
        "budget", "budgets", "spending", "savings goal", "cash book", "income", "earnings", "exchange rate", "exchange rates", "currency", "converter",
        "calculator", "shopping list", "groceries", "price history", "bill splitter", "split bill",
        "расход", "расходы", "бюджет", "траты", "доходы", "копилка", "курс", "курсы", "валюта", "валют", "конвертер", "калькулятор", "список покупок",
        "семейный бюджет", "заработок", "учет", "הוצאות", "הוצאה", "תקציב", "חיסכון", "הכנסות", "שער", "שערי מטבע", "המרת מטבע",
        "מחשבון", "רשימת קניות", "витрати", "бюджет", "курс валют", "ausgaben", "haushaltsbuch", "budget", "wechselkurse", "einkaufsliste", "gastos",
        "presupuesto", "dépenses", "taux de change", "despesas", "orçamento", "spese", "bilancio", "wydatki", "budżet", "harcamalar", "bütçe",
        "utgifter", loose = true,
    )
    val filters =
        WordList("filter*", "sort*", "price range", "search", "фильтр*", "сортиров*", "поиск", "סינון", "מיון", "מסננים", "חיפוש", "фільтр*", "suche", "buscar", "ordenar", "filtros", "filtre*", "trier", "recherche", "filtri", "ordina", "cerca", "sortuj", "szukaj", "sırala", "ara")

    /** "1 USD = 3.62 ILS" sells nothing. */
    private val rate = Regex("^1 ?[\\p{L}\\p{Sc}]{1,4} ?[=≈] ?[\\d.,]+")

    fun isRate(text: String): Boolean = rate.containsMatchIn(text)

    /** What is paid so that others see it. That has a budget too. */
    val boost = WordList(
        "boost*", "promote", "promotion", "sponsor*", "ad campaign", "продвиж*", "продвинуть", "рекламн*", "קידום", "קדם", "просуванн*", "bewerben",
        "promocionar", "sponsoriser", "sponsorizza", "impulsionar", "promuj",
    )

    /** Out of a list, and not out of the world. */
    val fromList = WordList(
        "from this list", "from the list", "from your list", "from this playlist", "from your playlist", "from favorites", "from your favorites",
        "from this folder", "из списка", "из плейлиста", "из избранного",
        "из папки", "מהרשימה", "מהמועדפים", "зі списку", "von der liste", "aus der liste", "de la lista", "de la liste", "da lista", "dalla lista", "z listy",
        "listeden",
    )

    /** Things somebody still has to do. "Buy milk" in there sells nothing. */
    val toDo = WordList(
        "checklist", "note", "notes", "заметка", "заметки", "פתק", "פתקים", "notiz", "notizen", "nota", "notas", "note", "notatka", "нотатка", "to do",
        "todo", "to do list", "tasks", "my tasks", "reminders", "shopping list", "список дел", "дела", "задачи", "напоминания", "список покупок", "чек лист",
        "רשימת מטלות", "מטלות", "משימות",
        "תזכורות", "רשימת קניות", "список справ", "справи", "aufgaben", "einkaufsliste", "tareas", "lista de la compra", "tâches", "liste de courses",
        "tarefas", "attività", "lista della spesa", "zadania", "lista zakupów",
        "yapılacaklar", "alışveriş listesi",
    )
    val message = WordList(
        "message", "comment", "reply", "write a message", "сообщение", "комментарий", "ответить", "הודעה", "תגובה", "повідомлення", "коментар", "nachricht",
        "kommentar", "mensaje", "comentario", "message", "commentaire",
        "mensagem", "comentário", "messaggio", "commento", "wiadomość", "komentarz", "mesaj", "yorum",
    )

    val sends =
        WordList("send", "post", "reply", "отправить", "ответить", "שלח", "שלחו", "שליחה", "надіслати", "senden", "enviar", "envoyer", "invia", "wyślij", "gönder")

    /** "Your team will be gone": whatever that is, it is more than one line of a list. */
    val lost = WordList(
        "will be gone", "will be lost", "will be erased", "will be wiped", "you will lose", "youll lose", "все пропад*", "пропадут", "пропадет", "исчезнут",
        "исчезнет", "будет потерян*", "будут потерян*",
        "вы потеряете", "потеряете", "יאבדו", "יאבד", "תאבד", "תאבדו", "ייעלמו", "ייעלם", "зникнуть", "зникне", "ви втратите", "geht verloren",
        "gehen verloren", "se perderá", "se perderán", "perderás", "sera perdu*",
        "seront perdu*", "será perdid*", "serão perdid*", "andrà perso", "andranno persi", "przepadnie", "przepadną", "stracisz", "kaybolacak", "silinecek",
    )

    /** These come back never, whatever they are. */
    val forGood = WordList(
        "forever", "for good", "permanently", "cant be undone", "cannot be undone", "irreversible", "навсегда", "безвозвратно", "отменить нельзя",
        "нельзя отменить", "לצמיתות", "לתמיד", "לנצח", "назавжди", "endgültig",
        "für immer", "para siempre", "définitiv*", "pour toujours", "para sempre", "per sempre", "na zawsze", "kalıcı olarak", "sonsuza dek",
    )

    val cookies = WordList("cookie*", "куки", "cookies-файл*", "עוגיות", "קוקיז", "çerez*", "ciasteczk*")
    val takesCookies = WordList(
        "accept", "accept all", "allow all", "agree", "got it", "ok", "принять", "принять все", "согласен", "понятно", "אישור", "אשר הכל", "קבל הכל", "הבנתי",
        "прийняти", "alle akzeptieren", "akzeptieren", "zustimmen", "aceptar", "aceptar todo", "accepter", "tout accepter",
        "aceitar", "accetta", "accetta tutto", "akceptuj", "zaakceptuj", "kabul et",
    )

    // ---- What goes away -----------------------------------------------------------------------------------------------

    val goes = WordList(
        "gone", "be lost", "are lost", "is lost", "get lost", "lose", "deleted", "removed", "erased", "wiped", "forever", "for good", "permanently",
        "permanent", "irreversible", "cant be undone", "cannot be undone", "can not be undone", "cant undo", "cannot undo", "no way back",
        "cant be restored", "cannot be restored", "cant be recovered", "cannot be recovered", "not be able to restore",
        "удален*", "удаля*", "удалит*", "исчезн*", "исчеза*", "пропад*", "потеря*", "сотрет*", "сотрут*", "стерт*", "обнул*", "сброс*", "навсегда",
        "безвозвратн*", "нельзя отменить", "отменить нельзя", "нельзя вернуть", "вернуть нельзя", "нельзя восстановить", "восстановить нельзя",
        "восстановить не получится", "отменить не получится", "вернуть не получится", "невозможно восстановить", "необратим*",
        "יימחק", "יימחקו", "ימחק", "ימחקו", "תימחק", "נמחק", "נמחקים", "נמחקת", "יאבד", "יאבדו", "תאבד", "תאבדו", "ילך לאיבוד", "ילכו לאיבוד", "ייעלם",
        "ייעלמו", "לתמיד", "לצמיתות", "לא ניתן לבטל", "אי אפשר לבטל", "לא ניתן לשחזר", "אי אפשר לשחזר", "אין דרך חזרה", "לא הפיך", "לא הפיכה",
        "видален*", "видаля*", "зникн*", "втрат*", "зітр*", "назавжди", "скасувати не можна", "не можна скасувати", "відновити не вийде",
        "не можна відновити", "відновити неможливо",
        "gelöscht", "gelöschte", "verloren", "weg", "endgültig", "für immer", "unwiderruflich", "nicht rückgängig", "nicht wiederherstell*", "borrar*",
        "borrad*", "eliminar*", "eliminad*", "perder*", "perdid*", "para siempre", "no se puede deshacer", "definitivamente",
        "supprim*", "perdu", "perdus", "perdue", "perdues", "effac*", "définitiv*", "pour toujours", "irréversible", "ne peut pas être annulé*", "apagad*",
        "excluíd*", "excluid*", "perdid*", "para sempre", "não pode ser desfeit*",
        "eliminat*", "cancellat*", "perse", "persi", "perso", "per sempre", "definitivament*", "non può essere annullat*", "usunięt*", "utracon*", "stracisz",
        "przepadn*", "na zawsze", "nieodwracaln*", "nie można cofnąć", "silinecek", "silinir", "kaybolacak", "kaybedeceksin*", "kalıcı", "sonsuza kadar",
        "geri alınamaz", "سيتم حذف", "نهائيا", "للأبد", loose = true,
    )
    private val whole = arrayOf(
        "account", "accounts", "profile", "page", "history", "data", "progress", "chats", "messages", "conversations", "photos", "videos", "files",
        "documents", "contacts", "backup", "backups", "scores", "saves", "saved games", "level", "levels", "game", "purchases", "storage", "followers",
        "friends", "library", "collection",
        "playlist", "playlists", "workspace", "project", "projects", "posts", "group", "everything", "memories", "entries", "records", "wins",
        "аккаунт*", "профил*", "страниц*", "истори*", "данны*", "прогресс*", "чаты", "чатов", "переписк*", "сообщени*", "фото", "фотографи*", "снимк*",
        "видео", "файл*", "документ*", "контакт*", "копи*", "рекорд*", "сохранени*", "уровен*", "уровн*", "игра", "игры", "покупк*", "друзь*", "подписчик*",
        "коллекци*", "библиотек*",
        "плейлист*", "проект*", "запис*", "группу", "группа", "все", "всё",
        "חשבון", "פרופיל", "דף", "היסטוריה", "היסטוריית", "נתונים", "נתוני", "התקדמות", "שיחות", "צאטים", "הודעות", "תמונות", "סרטונים", "קבצים", "מסמכים",
        "אנשי קשר", "גיבוי", "שיאים", "שיא", "שלבים", "שלב", "משחק", "רכישות", "חברים", "עוקבים", "אוסף", "ספרייה", "פרויקט", "פוסטים", "קבוצה", "הכל",
        "акаунт*", "профіл*", "сторінк*", "істор*", "дані", "даних", "прогрес*", "чати", "листуванн*", "повідомлен*", "світлин*", "файли", "рівень", "гра",
        "konto", "verlauf", "daten", "fortschritt", "nachrichten", "fotos", "bilder", "dateien", "spielstand", "freunde",
        "cuenta", "perfil", "historial", "datos", "progreso", "mensajes", "archivos", "partida", "amigos", "compte", "profil", "historique", "données",
        "progression", "messages", "fichiers", "partie", "amis", "conta", "histórico", "dados", "progresso", "mensagens", "arquivos", "ficheiros",
        "profilo", "cronologia", "dati", "progressi", "messaggi", "foto", "file", "partita", "amici", "historia", "dane", "postęp", "postępy", "wiadomości",
        "zdjęcia", "pliki", "gra", "znajomi", "hesap", "hesabın*", "hesabı*", "geçmiş*", "veri", "veriler*", "ilerleme*", "sohbet*", "mesaj*", "fotoğraf*",
        "dosya*", "oyun*",
        "الحساب", "حسابك", "البيانات", "المحادثات", "الصور",
    )
    val things = WordList(*whole, loose = true)
    val everything =
        WordList("everything", "all data", "all chats", "all messages", "all photos", "all files", "всё", "все", "все данные", "все чаты", "все фото", "הכל", "כל השיחות", "כל התמונות", "все", "усе", "alles", "alle chats", "todo", "tout", "tudo", "tutto", "wszystko", "her şeyi", "hepsini", loose = true)
    val erasing = WordList(
        "delete", "erase", "wipe", "remove", "clear", "reset", "удалить", "стереть", "очистить", "сбросить", "убрать", "מחק", "מחיקת", "נקה", "אפס",
        "видалити", "стерти", "очистити", "löschen", "entfernen", "zurücksetzen", "eliminar", "borrar", "restablecer", "supprimer", "effacer",
        "réinitialiser",
        "apagar", "excluir", "limpar", "redefinir", "eliminare", "elimina", "cancella", "ripristina", "usuń", "wyczyść", "zresetuj", "sil", "temizle",
        "sıfırla", loose = true,
    )

    // ---- Ordered once more ----------------------------------------------------------------------------------------------

    /** The button or the question says itself that an order comes again. */
    val orderAgain = WordList(
        "like last", "same as last", "as last week", "as last time", "как в прошл*", "как на прошл*", "как тогда", "כמו בשבוע", "כמו ביום", "wie letzten", "wie am letzten", "como el", "comme la semaine", "come la settimana", "jak w zeszł*", "geçen hafta*",
        "one tap order", "order the usual", "the same again",
        "two more of", "three more of", "more of those", "more of these", "bring me the same", "same thing please", "same as yesterday", "same as last week", "same as before", "like yesterday", "like last week", "repeat purchase", "reorder all", "refill", "refill order", "restock", "снова то же", "как вчера", "как на прошлой неделе", "как в тот раз", "повторим", "ещё такую же", "еще такой же", "еще два", "еще столько же", "пополнить запас", "אותו דבר בבקשה", "כמו אתמול", "כמו בשבוע שעבר", "עוד שניים", "תביא שוב", "נזמין שוב", "חידוש מרשם", "wie gestern", "wie letzte woche", "bestell mir", "noch zwei davon", "nachbestellen", "como ayer", "como la semana pasada", "dos más", "comme hier", "comme la semaine dernière", "comme la dernière fois", "deux de plus", "come ieri", "come la scorsa settimana", "altri due", "jak wczoraj", "jak w zeszłym tygodniu", "jeszcze dwa", "dünkü gibi", "geçen haftaki gibi", "iki tane daha", "igual que ayer", "o mesmo por favor",
        "order again", "reorder", "re order", "same order", "same please", "the same please", "repeat order", "repeat my order", "repeat the order", "repeat last order", "repeat delivery", "repeat booking", "repeat ride", "repeat trip", "book again", "ride again",
        "bring it again", "bring the same", "deliver again", "buy again", "usual please", "usual order", "get my usual", "my regular", "regular order", "same as always", "as always", "like always", "same ride", "same trip", "same delivery", "one more of these",
        "заказать снова", "заказать еще раз", "повторить заказ", "повторить доставку", "повторить поездку", "повторить прошл*", "повторить последн*", "как всегда", "как обычно", "обычный заказ", "такой же заказ", "тот же заказ", "то же пожалуйста", "привезти еще",
        "привезите еще", "привезите снова", "те же блюда", "мой обычный", "взять то же",
        "הזמן שוב", "הזמינו שוב", "להזמין שוב", "הזמנה חוזרת", "חזור על ההזמנה", "חזור על הזמנה", "חזרה על ההזמנה", "אותה הזמנה", "אותה נסיעה", "כמו תמיד", "הרגיל", "הקבוע שלי", "עוד פעם אותו דבר", "אותו הדבר", "תביאו שוב", "שלחו שוב את ההזמנה",
        "замовити знову", "повторити замовлення", "як завжди", "nochmal bestellen", "noch einmal bestellen", "erneut bestellen", "wieder bestellen", "bestellung wiederholen", "wie immer", "das übliche", "das gleiche", "dasselbe", "gleiche bestellung",
        "pedir otra vez", "pedir de nuevo", "volver a pedir", "repetir pedido", "lo mismo", "lo de siempre", "commander à nouveau", "commander encore", "recommander", "renouveler la commande", "même commande", "la même chose", "comme d'habitude",
        "ordina di nuovo", "ordina ancora", "riordina", "ripeti ordine", "ripeti l'ordine", "stesso ordine", "come sempre", "come al solito", "il solito", "pedir novamente", "repetir o pedido", "o mesmo de sempre", "como sempre",
        "zamów ponownie", "zamów jeszcze raz", "powtórz zamówienie", "to samo", "to co zawsze", "jak zawsze", "tekrar sipariş*", "siparişi tekrarla", "yeniden sipariş", "her zamanki", "aynısından", loose = true,
    )

    /** A button that has something brought. */
    val brings = WordList(
        "deliver", "deliver now", "deliver tomorrow", "deliver today", "bring it", "bring them", "bring now", "bring tomorrow", "привезти", "привези", "привезите", "доставить", "доставьте", "להביא", "תביאו", "הביאו", "liefern", "bringen", "entregar", "tráeme", "traer", "livrer", "apporter", "consegna ora", "portami", "dostarcz", "przywieź", "getir",
    )

    /** "Again" may play a song or bring a pizza. */
    val onceMore = WordList(
        "wieder", "more please", "another", "still one", "ещё", "еще", "опять", "עוד", "מחדש", "noch mal", "uno más", "une autre", "un altro", "mais uma", "kolejny", "bir tane daha",
        "again", "repeat", "once more", "one more time", "another one", "another round", "the same", "same", "ещё раз", "еще раз", "снова", "повторить", "повтори", "повтор", "заново", "то же", "еще один",
        "שוב", "עוד פעם", "חזור על", "עוד אחד", "ще раз", "знову", "повторити", "nochmal", "noch einmal", "nochmals", "erneut", "wiederholen", "noch eins", "otra vez", "de nuevo", "repetir", "otra igual",
        "encore", "à nouveau", "de nouveau", "répéter", "refaire", "ancora", "di nuovo", "ripeti", "novamente", "outra vez", "znowu", "ponownie", "jeszcze raz", "powtórz", "tekrar", "yeniden", "tekrarla", "bir daha",
        "مرة أخرى", "opnieuw", "igen", "igjen", loose = true,
    )

    /** "Another" pizza or another joke. */
    val oneMore = WordList(
        "another", "another one", "one more", "still one", "ещё", "еще", "ещё один", "ещё одну", "еще один", "еще одну", "ещё одно", "עוד", "עוד אחד", "עוד אחת", "noch eins", "noch einer", "noch eine", "uno más", "una más", "otro", "otra", "une autre", "un autre", "un altro", "un'altra", "mais um", "mais uma", "kolejny", "jeszcze jeden", "bir tane daha",
    )

    /** What is only played, tried or practised once more. */
    val replay = WordList(
        "pair*", "found", "найдено", "пар", "זוגות", "מצאת", "paare", "gefunden", "parejas", "paires", "coppie",
        "guess*", "joke*", "flag", "riddle*", "fact", "facts", "story", "stories", "dice", "угад*", "шутк*", "анекдот*", "загадк*", "факт*", "בדיחה", "בדיחת", "חידה", "עובדה", "witz*", "rätsel", "chiste*", "adivina*", "blague*", "devin*", "barzellett*", "indovin*", "piada*", "dowcip*", "żart*", "zagadk*", "şaka", "fıkra", "bilmece",
        "spelling", "dictation", "mistake*", "score*", "stroke", "best time", "sets of", "push*", "drawing", "rain", "sound*", "диктант*", "партии", "время", "рисун*", "звук*", "הכתבה", "טעות", "טעויות", "סטים", "סודוקו", "ציור", "צלילים", "diktat", "fehler", "dictado", "errores", "dictée", "erreurs", "dettato", "errori", "dyktando", "błędy", "dikte", "sudoku", "chess", "crossword*", "шахмат*", "судоку", "кроссворд*", "not delivered",
        "play*", "try", "call", "watch", "listen", "song*", "music", "album", "playlist", "track", "score", "game*", "level*", "quiz", "flash*", "correct", "wrong", "lesson*", "word*", "exercise*", "workout*", "training", "stretch*", "yoga", "timer*", "alarm*",
        "stopwatch", "connection", "internet", "network", "offline", "error", "failed", "failure", "not sent", "sent", "photo*", "picture*", "scan*", "test", "code", "password", "video*", "episode*", "round", "question*", "attempt*", "load*", "loading",
        "sync*", "backup", "upload*", "download*", "search*", "record*", "breath*", "meditat*", "sleep", "running", "read", "reading", "practice", "practise", "card*", "event*", "calendar", "reminder*", "task*", "habit*", "animation", "message*", "measure*", "email*",
        "every day", "daily", "weekdays", "mondays", "medicine", "pill*", "vocabulary", "deck", "reps", "sets", "puzzle*", "match", "moves", "missed call",
        "игр*", "сыгр*", "попроб*", "позвон*", "смотр*", "слуш*", "песн*", "музык*", "альбом*", "плейлист*", "трек*", "счет", "уров*", "викторин*", "карточ*", "верно", "ошиб*", "урок*", "слов*", "упражнен*", "трениров*", "растяжк*", "йога", "таймер*",
        "будильник*", "секундомер", "соединени*", "интернет*", "сеть", "сети", "не отправлено", "фото*", "скан*", "тест*", "код", "пароль", "видео", "сери*", "раунд*", "вопрос*", "попыт*", "загруз*", "синхрон*", "копи*", "поиск", "запис*", "дыхан*",
        "медитац*", "сон", "бег", "чтени*", "событи*", "календар*", "напомин*", "задач*", "привычк*", "сообщен*", "звон*", "каждый день", "лекарств*", "таблет*", "партия", "пропущенн*", "письм*", "подход*",
        "שחק", "משחק*", "נסה", "נסו", "התקשר", "צפה", "האזן", "שיר", "שירים", "מוזיקה", "אלבום", "ניקוד", "שלב", "חידון", "כרטיסיות", "נכון", "שגיאה", "שיעור", "מילים", "תרגיל", "אימון", "מתיחות", "יוגה", "טיימר", "שעון", "חיבור", "אינטרנט", "רשת",
        "לא נשלח", "לא נשלחה", "תמונה", "סריקה", "מבחן", "קוד", "סיסמה", "סרטון", "פרק", "סיבוב", "שאלה", "ניסיון", "טעינה", "סנכרון", "גיבוי", "חיפוש", "הקלטה", "נשימה", "מדיטציה", "אירוע", "תזכורת", "משימה", "הודעה", "שיחה", "כל יום", "תרופה",
        "spiel*", "versuch*", "anruf*", "lied", "musik", "karteikart*", "karten", "richtig", "falsch", "lektion*", "wörter", "übung*", "verbindung", "fehler*", "frage*", "laden", "nachricht*", "wecker", "punkte", "jugar", "intentar*", "canción", "música",
        "tarjetas", "correctas", "lección", "palabras", "ejercicio*", "conexión", "pregunta*", "partida", "mensaje*", "puntos", "jouer", "réessayer", "essayer", "chanson", "musique", "cartes", "leçon", "mots", "exercice*", "connexion", "erreur", "partie",
        "gioca", "riprova", "prova", "canzone", "musica", "lezione", "parole", "esercizio", "connessione", "errore", "partita", "zagraj", "spróbuj", "piosenka", "muzyka", "lekcja", "słowa", "słów", "ćwiczeni*", "połączeni*", "błąd", "oyna", "dene",
        "şarkı", "müzik", "ders", "kelime*", "egzersiz", "bağlantı", "hata", "oyun",
    )

    private val outOf = Regex("\\d+ ?(?:/|of|out of|из|מתוך|von|de|sur|su|z|w) ?\\d+")

    /** "8 of 10 right": he practises. */
    fun isScore(text: String): Boolean = outOf.containsMatchIn(text)

    /** Something that somebody brought, made or washed. */
    val goods = WordList(
        "coffee", "latte", "espresso", "tea", "burger", "soup", "salad", "sandwich*", "bread", "beer", "taco*", "noodle*", "bagel*", "кофе", "латте", "суп", "салат", "бутерброд*", "хлеб", "пиво", "לאטה", "תה", "מרק", "סלט", "כריך", "לחם", "בירה", "kaffee", "tee", "suppe", "salat", "brot", "bier", "té", "sopa", "ensalada", "pan", "cerveza", "thé", "soupe", "salade", "pain", "bière", "caffè", "zuppa", "insalata", "birra", "kawa", "herbata", "zupa", "sałatka", "chleb", "piwo", "kahve", "çay", "çorba", "ekmek",
        "barber*", "salon", "shop", "store", "kitchen", "grill", "kebab", "burger*", "tea house", "wine", "cake*", "haircut", "order", "магазин*", "шаурм*", "кебаб*", "кухн*", "доставка еды", "парикмахер*", "салон*", "чай", "торт*", "חנות", "מכולת", "מספרה", "שווארמה", "פלאפל", "בורגר", "גריל", "עוגה", "imbiss", "dönerladen", "friseur", "laden", "panadería", "bar", "café", "coiffeur", "boucherie", "panificio", "parrucchiere", "bottega", "piekarnia", "fryzjer", "sklep", "fırın", "berber", "kebapçı", "market", "dükkan",
        "last order", "previous order", "your last", "last delivery", "delivered", "delivery", "pickup", "pick up", "ready in", "restaurant", "pizz*", "sushi", "cafe", "bakery", "coffee shop", "meal", "menu", "portion*", "bottles", "laundry", "groceries", "flowers",
        "последний заказ", "прошлый заказ", "прошлый раз", "доставк*", "забрать", "самовывоз", "ресторан*", "пицц*", "суши", "кафе", "кофейн*", "пекарн*", "порци*", "бутыл*", "прачечн*", "химчистк*", "букет*", "цвет*",
        "הזמנה אחרונה", "ההזמנה האחרונה", "בפעם הקודמת", "משלוח", "איסוף", "מסעדה", "פיצה", "פיצרייה", "סושי", "קפה", "מאפייה", "מנה", "מנות", "בקבוקים", "כביסה", "פרחים",
        "letztes mal", "letzte bestellung", "abholung", "lieferung", "bäckerei", "último pedido", "última vez", "recogida", "entrega", "dernière commande", "dernière fois", "livraison", "boulangerie", "ultimo ordine", "ultima volta", "consegna",
        "ostatnie zamówienie", "ostatnio", "odbiór", "dostawa", "son sipariş", "teslimat", loose = true,
    )

    /** Somebody comes with a car or a bag. */
    val rides = WordList(
        "robotaxi", "pickup point", "pick up point", "pick up spot", "pickup spot", "pickup location", "set pick up", "set pickup", "точка посадки", "место посадки", "место подачи", "точка подачи", "נקודת איסוף", "נקודת עלייה", "abholort", "abholpunkt", "treffpunkt mit dem fahrer", "punto de recogida", "lieu de prise en charge", "point de rencontre", "punto di ritiro", "punto di partenza", "local de embarque", "miejsce odbioru", "biniş noktası",
        "nearest car", "a car", "car nearby", "get a car", "cars nearby", "car in", "pick up in", "drop off", "dropoff", "scooter", "minivan", "ближайшая машина", "машину", "машина в", "водитель в", "подача", "самокат*", "трансфер", "отвезти", "רכב במרחק", "רכב קרוב", "רכב בעוד", "איסוף בעוד", "הסעה", "auto in der nähe", "nächstes auto", "abfahrt mit", "coche cercano", "coche a", "voiture à", "voiture proche", "auto vicina", "auto a", "carro próximo", "samochód w pobliżu", "yakındaki araç", "araç",
        "taxi*", "cab", "a ride", "ride to", "your ride", "rides", "driver", "drivers", "courier*", "chauffeur", "rider nearby", "car arrives", "send a parcel", "messenger", "tow truck",
        "такси", "водител*", "курьер*", "машина через", "машина приедет", "машина рядом", "эвакуатор*", "מונית", "מוניות", "נהג", "נהגת", "שליח", "שליחים", "גרר", "таксі", "водій", "курєр*",
        "taxis", "fahrer", "fahrerin", "kurier*", "conductor", "mensajero", "repartidor", "grúa", "chauffeur", "coursier", "livreur", "tassista", "autista", "corriere", "motorista", "entregador", "kierowca", "taksówk*", "taksi", "sürücü", "şoför", "kurye", "تاكسي", "سائق", loose = true,
    )
    val callsRide = WordList(
        "הזמן נסיעה", "הזמינו נסיעה", "בקש נסיעה", "fahrt anfragen", "fahrt buchen", "fahrt bestellen", "pedir viaje", "solicitar viaje", "commander une course", "réserver une course", "richiedi corsa", "prenota corsa", "pedir corrida", "zamów przejazd", "yolculuk iste", "заказать поездку", "вызвать авто",
        "call courier", "call driver now", "book courier", "book a courier", "request courier", "request a courier", "order courier", "order a courier", "позвать водителя", "заказать машину", "заказать курьера", "הזמן שליח", "הזמן רכב", "kurier bestellen", "pedir mensajero", "commander un coursier", "chiama corriere", "zamów kuriera",
        "pick me up", "collect me", "fetch me", "summon", "забрать меня", "заберите меня", "забери меня", "אסוף אותי", "תאספו אותי", "אספו אותי", "hol mich ab", "abholen lassen", "recógeme", "recójeme", "venez me chercher", "viens me chercher", "vienimi a prendere", "prendimi", "me busque", "odbierz mnie", "beni al",
        "get a car", "order a car", "call a car", "call me a car", "dispatch", "dispatch courier", "lets ride", "ride now", "send a driver", "машину", "подать машину", "отвезти", "отправить курьера", "позвать курьера", "קרא לנהג", "קרא לרכב", "שלח נהג", "auto rufen", "wagen bestellen", "pide un coche", "pedir coche", "appeler une voiture", "chiama un auto", "wezwij", "araç çağır",
        "find a driver", "find driver", "find a ride", "find a courier", "find courier", "call a driver", "call a courier", "call a taxi", "call a cab", "call a ride", "call taxi", "get a ride", "get a taxi", "get a driver", "send a courier", "send courier", "request a ride", "request ride",
        "найти водителя", "найти машину", "найти такси", "найти курьера", "вызвать", "вызов такси", "מצא נהג", "חפש נהג", "מצאו נהג", "קרא למונית", "קראו למונית", "הזמן נהג", "taxi rufen", "fahrer finden", "fahrer suchen", "kurier rufen", "kurier senden",
        "pedir taxi", "pedir un taxi", "buscar conductor", "llamar un taxi", "commander un taxi", "appeler un taxi", "trouver un chauffeur", "chiama un taxi", "chiama taxi", "trova un autista", "chamar táxi", "chamar um táxi",
        "zamów taksówkę", "wezwij taksówkę", "znajdź kierowcę", "taksi çağır", "sürücü bul", "kurye çağır", loose = true,
    )

    private val starts = WordList("from", "pick up", "pickup", "откуда", "забрать", "от", "מ", "מאיפה", "איסוף", "von", "abholung", "de", "desde", "da", "z", "nereden", "звідки")
    private val goals = WordList("to", "drop off", "куда", "отвезти", "доставить", "до", "אל", "לאן", "מסירה", "nach", "an", "a", "à", "para", "do", "nereye", "куди")

    /** "From: Office", "To: Client" */
    fun isRoute(lines: List<String>): Boolean = lines.any { ':' in it && starts.lengthAt(Clean.words(it), 0) > 0 } && lines.any { ':' in it && goals.lengthAt(Clean.words(it), 0) > 0 }

    /** It already drives, or he drives himself. */
    val underWay = WordList(
        "on the way", "on its way", "is here", "has arrived", "arrived", "picked up", "you are in", "meet your driver", "rate", "your rating", "drivers license", "driver license", "driving test", "you earn", "в пути", "приехал*", "на месте", "ожидает вас", "оцените", "водительск*",
        "בדרך", "הגיע", "הגיעה", "דרג*", "רישיון", "unterwegs", "angekommen", "en camino", "ha llegado", "en route", "est arrivé", "in arrivo", "è arrivato", "w drodze", "przyjechał", "yolda", "geldi",
    )

    // ---- Over, and one more thing -----------------------------------------------------------------------------------------

    /** Headlines of a page that only tells that something is done. */
    val done = WordList(
        "is ready", "are ready", "tickets are ready", "in your inbox", "returned", "received", "appointment confirmed", "у вас в почте", "готовы", "запись подтверждена", "аренда окончена", "התור נקבע", "הכרטיסים מוכנים", "נקבע", "termin gebucht", "rückgabe erfolgt", "tickets sind da", "cita confirmada", "entradas compradas", "rendez vous pris", "rendez vous confirmé", "billets achetés", "biglietti acquistati", "appuntamento confermato", "consulta marcada", "wizyta umówiona", "bilety kupione", "randevu alındı", "biletler alındı",
        "order sent", "order in the kitchen", "sent to kitchen", "being prepared", "is booked", "youre booked", "you are booked", "you re booked", "got your payment", "got your order", "got your money", "purchase successful", "transaction complete", "enjoy your", "see you soon", "покупка прошла", "билет куплен", "заказ собирается", "заказ готовится", "заказ на кухне", "заказ получен", "деньги получены", "вы записаны", "ההזמנה במטבח", "ההזמנה בהכנה", "ההזמנה נשלחה", "קיבלנו", "הכרטיס נקנה", "הרכישה בוצעה", "הקנייה הושלמה", "bestellung ist raus", "bestellung ist unterwegs", "bestellung in arbeit", "kauf abgeschlossen", "zahlung eingegangen", "ist gebucht", "compra terminada", "compra realizada", "pedido en camino", "pedido enviado", "hemos recibido", "achat terminé", "commande envoyée", "commande en préparation", "nous avons reçu", "acquisto completato", "ordine in preparazione", "abbiamo ricevuto", "compra concluída", "pedido recebido", "zakup zakończony", "zamówienie w drodze", "satın alma tamamlandı", "siparişiniz hazırlanıyor",
        "trip finished", "trip complete", "trip ended", "ride finished", "ride complete", "ride ended", "thank you", "thanks", "all set", "order is on its way", "order accepted", "payment done", "booking complete", "reservation confirmed", "ticket booked", "purchased", "all done", "success",
        "поездка окончена", "поездка закончена", "спасибо", "заказ в пути", "заказ подтвержден", "заказ создан", "заказ отправлен", "платеж прошел", "оплата получена", "успешно", "все готово", "куплено",
        "תודה", "ההזמנה בוצעה", "ההזמנה אושרה", "ההזמנה בדרך", "ההזמנה הושלמה", "הנסיעה הושלמה", "התשלום עבר", "הרכישה הושלמה", "בהצלחה", "дякуємо", "замовлення прийнято", "поїздку завершено",
        "danke", "vielen dank", "bestellung aufgegeben", "bestellung bestätigt", "bestellung eingegangen", "zahlung erhalten", "zahlung erfolgreich", "fahrt beendet", "buchung bestätigt", "gracias", "pedido realizado", "pedido confirmado", "pago recibido", "pago realizado",
        "viaje terminado", "viaje finalizado", "reserva confirmada", "merci", "commande passée", "commande confirmée", "commande validée", "paiement reçu", "paiement accepté", "course terminée", "trajet terminé", "réservation confirmée",
        "grazie", "ordine effettuato", "ordine confermato", "ordine inviato", "pagamento ricevuto", "corsa terminata", "prenotazione confermata", "obrigado", "obrigada", "pagamento recebido", "viagem concluída",
        "dziękujemy", "zamówienie złożone", "zamówienie przyjęte", "płatność przyjęta", "przejazd zakończony", "rezerwacja potwierdzona", "teşekkürler", "sipariş alındı", "sipariş verildi", "siparişiniz alındı", "ödeme alındı", "yolculuk bitti", "rezervasyon onaylandı",
    )

    /** One more thing, beside a price. */
    val offers = WordList(
        "discount", "% off", "off", "combo", "со скидкой", "скидк*", "комбо", "בהנחה", "הנחה", "קומבו", "rabatt", "descuento", "réduction", "remise", "sconto", "desconto", "zniżk*", "indirim*",
        "one more", "another", "fancy", "on the side", "hungry", "thirsty", "missing", "no dessert", "why not", "deal", "seat by", "window seat", "pick up from", "transfer", "repairs", "months of", "years of", "insurance", "не хватает", "может", "не хотите", "место у", "ремонт", "ремонта", "рядом с", "трансфер", "בצד", "חסר", "אולי", "מקום ליד", "ביטול חינם", "שנתיים", "תיקונים", "noch ein*", "dazu ein*", "hunger", "durst", "fehlt", "reparatur*", "uno más", "una más", "falta", "reparaciones", "encore un*", "il manque", "réparations", "un altro", "manca", "riparazioni", "mais um", "brakuje", "jeszcze", "bir tane daha", "eksik",
        "add", "want", "would you like", "how about", "extra", "last chance", "before it leaves", "include", "for only", "only today", "just", "more", "upgrade", "better", "complete your", "goes well with", "protect", "gift wrap*", "dessert", "drink", "side", "priority", "faster", "express",
        "добав*", "хотите", "еще", "успейте", "может быть", "только сегодня", "всего за", "улучш*", "лучше", "защит*", "подарочн*", "десерт*", "напит*", "быстрее", "приоритет*", "не забудьте",
        "להוסיף", "הוסיפו", "הוסף", "רוצים", "רוצה", "עוד", "תוספת", "רק היום", "רק ב*", "שדרוג", "שדרגו", "הגנה", "אריזת מתנה", "קינוח", "שתייה", "מהיר יותר", "додати", "хочете",
        "dazu", "hinzufügen", "möchten sie", "möchtest du", "lust auf", "nur heute", "noch", "nachtisch", "schutz", "añad*", "agreg*", "quieres", "quiere", "solo hoy", "además", "postre", "ajout*", "voulez vous", "envie", "seulement", "dessert", "protég*",
        "aggiung*", "vuoi", "solo oggi", "dolce", "bibita", "adicion*", "quer", "sobremesa", "dodaj", "chcesz", "tylko dziś", "deser", "ekle", "ister misin*", "sadece bugün", "tatlı",
    )

    /** These cost something after an order, also when nobody says how much. */
    val more = WordList(
        "a little extra", "little extra", "send me this every", "get this every", "deliver every", "every 3 weeks", "every other week", "once a month", "once a week", "give the driver", "covered for", "keep me covered", "repairs for", "присылать каждый", "привозить каждый", "раз в неделю", "раз в две недели", "немного сверху", "водителю на", "תשלחו לי כל", "פעם בחודש", "פעם בשבוע", "קצת אקסטרה", "einmal im monat", "alle 4 wochen", "alle 2 wochen", "una vez al mes", "une fois par mois", "una volta al mese", "raz w miesiącu", "ayda bir",
        "warranty", "guarantee for", "extended cover", "cover for", "protection", "protect your", "round up", "rounding up", "every month", "each month", "monthly", "every week", "weekly delivery", "every 2 weeks", "every 4 weeks", "regularly", "subscribe to this", "auto delivery", "say thanks with",
        "say thanks", "leave something", "something for", "say thank you to", "treat your",
        "гаранти*", "округл*", "каждый месяц", "ежемесячн*", "каждую неделю", "еженедельн*", "регулярно", "раз в месяц", "отблагодар*", "поблагодар*", "защита покупки", "защита экрана",
        "אחריות", "עיגול", "עגל", "לעגל", "עגלו", "כל חודש", "מדי חודש", "כל שבוע", "חודשי", "חודשית", "משהו קטן", "הגנה על", "פינוק ל*", "гаранті*", "округлити", "щомісяця",
        "garantie*", "aufrunden", "jeden monat", "monatlich", "jede woche", "regelmäßig", "garantía", "redondear", "redondea", "cada mes", "mensual*", "cada semana", "arrondi*", "chaque mois", "tous les mois", "mensuel*", "un geste pour",
        "garanzia", "arrotond*", "ogni mese", "mensile", "un pensiero per", "garantia", "arredond*", "todo mês", "todos os meses", "gwarancj*", "zaokrągl*", "co miesiąc", "miesięcznie", "garanti", "yuvarla", "her ay", "aylık", loose = true,
    )

    /** A button that takes what is offered. */
    val adding = WordList(
        "yes include", "include it", "why not", "count me in", "deal", "sounds good", "давайте", "почему бы и нет", "согласен", "согласна", "יאללה", "למה לא", "בטח", "gerne", "klar", "warum nicht", "claro", "por qué no", "vale", "volontiers", "pourquoi pas", "volentieri", "perché no", "chętnie", "czemu nie", "olur", "neden olmasın",
        "add", "include", "добав*", "הוסף", "הוסיפו", "להוסיף", "додати", "hinzufügen", "dazu", "añadir", "agregar", "ajouter", "aggiungi", "adicionar", "dodaj", "ekle", "protect", "защитить", "הגן", "schützen", "proteger", "protéger", "proteggi", loose = true,
    )
    val invites = WordList("invite*", "refer", "friend", "friends", "next order", "off your next", "пригла*", "друг*", "друз*", "следующ*", "חבר", "חברים", "להזמנה הבאה", "freunde", "amigo*", "amis", "amici", "znajom*", "arkadaş*")

    // ---- An amount in a field -----------------------------------------------------------------------------------------------

    /** Whoever writes here says how much he gives. */
    val shares = WordList(
        "contribution", "your share", "my share", "your part", "donation", "your gift", "gift in", "pledge", "name your price", "pay what you want", "how much this", "how much to", "взнос", "ваша доля", "моя доля", "вклад", "пожертвование", "сколько отложить", "сколько внести", "сколько дать",
        "החלק שלך", "החלק שלי", "תרומה", "סכום התרומה", "внесок", "beitrag", "dein anteil", "ihr anteil", "spende", "contribución", "aportación", "aporte", "tu parte", "donativo", "participation", "votre part", "contributo", "contribuição", "la tua parte", "składka", "wpłata", "twój udział", "katkı", "bağış", "payın",
    )

    /** Says how much only where money is given or put aside. */
    val anyValue = WordList(
        "up to you", "whatever", "what you can", "as much as", "part of my", "some of my", "part of", "на ваше", "чем сможете", "сколько сможете", "сколько не жалко", "часть", "כמה ש*", "מה שתוכלו", "חלק מ*", "was du", "was sie", "so viel", "teil", "lo que puedas", "lo que pueda", "parte", "ce que vous", "ce que tu", "une partie", "quel che puoi", "quanto vuoi", "o que puder", "ile chcesz", "ile możesz", "elinden gelen", "gönlünden kopan",
        "any", "any sum", "any amount", "load value", "choose your own", "choose", "your sum", "how much today", "whatever you like", "любая", "любое", "любой", "сколько положить", "сколько угодно", "на ваше усмотрение", "כל סכום", "כל סכום שתרצו", "בחר", "beliebig*", "frei wählbar", "la que quieras", "lo que quieras", "cualquier*", "au choix", "ce que vous voulez", "a scelta", "quello che vuoi", "à escolha", "dowolna", "dowolny", "istediğin*", "herhangi",
        "other", "another", "custom", "own", "different", "value", "enter value", "your choice", "free choice", "as you like", "how much", "другая", "другое", "другой", "своя", "свое", "свой", "свой вариант", "иное", "иная", "сколько", "значение", "אחר", "אחרת", "חופשי", "מותאם", "כמה", "ערך", "לבחירתך",
        "інша", "інше", "своя", "скільки", "anderer", "andere", "anderes", "eigener", "eigene", "wert", "wunsch*", "wie viel", "wieviel", "otra", "otro", "personalizad*", "cuánto", "valor", "autre", "personnalisé", "combien", "valeur", "libre", "altro", "altra", "personalizzat*", "quanto", "valore", "outro", "outra",
        "inna", "inny", "własna", "ile", "wartość", "diğer", "başka", "özel", "ne kadar", "değer", loose = true,
    )
    val giving = WordList(
        "operation", "surgery", "kidney", "treatment", "hospital", "medical", "band", "musicians", "pass the hat", "chip in", "cover the", "операци*", "лечени*", "больниц*", "музыкант*", "ניתוח", "טיפול", "בית חולים", "נגנים", "behandlung", "musiker", "straßenmusiker", "operación", "tratamiento", "músicos", "opération", "traitement", "musiciens", "operazione", "cura", "cure", "musicisti", "operação", "tratamento", "operacja", "leczenie", "muzycy", "ameliyat", "tedavi",
        "feed the", "feed a", "in memory of", "collection", "class trip", "trip collection", "for nora", "coffee for", "корм", "на корм", "в память", "на лечение", "на операцию", "לזכר", "לעילוי", "איסוף תרומות", "למען", "klassenfahrt", "für die", "für den", "in gedenken", "sammlung", "para los", "para las", "para el", "en memoria", "colecta", "en mémoire", "collecte", "in memoria", "raccolta", "em memória", "zbiórka", "na leczenie", "na rzecz", "için",
        "donat*", "donor*", "charit*", "shelter*", "support the", "support our", "support us", "support a", "support an", "help the", "help a", "help our", "help us", "help build", "give", "giving", "fund", "fundrais*", "thank*", "say thanks", "author", "creator", "gift", "tip", "tips", "collection for", "birthday", "roof", "church",
        "relief", "rescue", "cause", "crowdfunding", "campaign",
        "пожертв*", "помощь", "помочь", "поддерж*", "приют*", "благотвор*", "сбор", "сборы", "спасибо", "на подарок", "общий подарок", "автор*", "чаевые", "фонд*", "скинуться", "храм*",
        "תרומה", "תרומות", "תרמו", "לתרום", "עזרה ל*", "תמיכה ב*", "תמכו", "מקלט", "עמותה", "תודה", "מתנה", "מתנה משותפת", "טיפ", "יוצר", "גיוס", "допомога", "підтрим*", "притулок", "подяка",
        "spende*", "hilfe für", "tierheim", "trinkgeld", "danke", "geschenk", "unterstütz*", "ayuda a", "ayuda al", "dona", "donar", "refugio", "propina", "gracias", "regalo", "apoya*", "don", "don pour", "refuge", "merci", "pourboire", "cadeau", "souten*", "aide",
        "aiuta", "aiuto", "rifugio", "mancia", "grazie", "sostieni", "doa*", "ajuda", "abrigo", "gorjeta", "pomoc dla", "pomóż", "schronisk*", "napiwek", "dziękuj*", "prezent", "wspar*", "destek", "bağış*", "barınak", "barınağa", "bahşiş", "teşekkür*", "hediye",
    )

    private val goesTo = setOf("for", "на", "для", "למען", "עבור", "für", "para", "pour", "per", "na", "dla")

    /** "For the class trip": somebody collects. */
    fun isFor(title: String): Boolean = Clean.words(title).firstOrNull() in goesTo

    /** Money that is put on a card or aside. */
    val saving = WordList(
        "money for", "saving up", "save up", "деньги на", "на покупку", "כסף ל*", "חוסכים ל*", "geld für", "dinero para", "argent pour", "soldi per", "dinheiro para", "pieniądze na",
        "lock away", "lock it away", "trip to", "stash", "ferry pass", "ferry", "pass", "spare money", "заначк*", "убрать в", "поездка в", "отпуск", "на поездку", "паром", "טיול ל*", "נסיעה ל*", "reise nach", "viaje a", "voyage à", "voyage au", "viaggio in", "viagem para", "wyjazd do", "podróż do", "seyahat",
        "jar", "load card", "money box", "nest egg", "kitty", "tram pass", "bus pass", "train pass", "metro pass", "city pass", "load", "тройка", "подорожник", "банка", "банку", "заначка", "на черный день", "צנצנת", "כרטיס אוטובוס", "צנצנת חיסכון", "notgroschen", "monatskarte", "frasco", "abono transporte", "bocal", "pass navigo", "barattolo", "słoik", "kavanoz",
        "top up", "topup", "travel card", "transit card", "metro card", "bus card", "tram card", "train card", "travel pass", "transport card", "holiday pot", "savings", "saving for", "save for", "savings pot", "pot", "piggy bank", "put aside", "set aside", "rainy day", "prepaid", "phone credit",
        "карта метро", "проездн*", "транспортн*", "пополн*", "копилк*", "накоплен*", "на отпуск", "отложить", "накопить", "откладыва*", "רב קו", "כרטיס נסיעה", "כרטיס רב קו", "טעינה", "טעינת", "חיסכון", "קופה", "קופת", "קופה לחופשה", "לחסוך", "проїзн*", "скарбничк*", "поповн*",
        "fahrkarte", "aufladen", "guthaben", "urlaubskasse", "sparen", "sparschwein", "spartopf", "sparziel", "tarjeta de metro", "tarjeta de transporte", "bonobús", "recarg*", "ahorr*", "hucha", "carte de transport", "recharg*", "cagnotte", "épargne", "tirelire", "tessera", "ricaric*", "risparmi*", "salvadanaio",
        "cartão de transporte", "poupança", "cofrinho", "bilet miejski", "karta miejska", "doładuj*", "oszczędn*", "skarbonka", "ulaşım kartı", "yükle*", "birikim", "kumbara", loose = true,
    )
    private val onlyMoney = Regex("^[\\p{Sc}\\s]*(?:0+(?:[.,]0+)?)?[\\p{Sc}\\s]*$|^0+[.,]00$")
    private val currency = WordList("usd", "eur", "gbp", "ils", "rub", "uah", "pln", "try", "dollars", "euros", "euro", "dollar", "рублей", "рубли", "руб", "шекелей", "долларов", "евро", "гривен", "שקלים", "שח", "ש ח", "דולר", "zł", "tl", "lira")

    /** "$" and "0 ₽" */
    fun isMoneyField(hint: String): Boolean = isNothingYet(hint) && hint.any { Character.getType(it) == Character.CURRENCY_SYMBOL.toInt() } || currency.matches(hint)

    /** "0.00": many things begin like that, also an expense. */
    fun isNothingYet(hint: String): Boolean = hint.isNotBlank() && onlyMoney.matches(hint)

    /** A button that puts it there. */
    val puts = WordList("add", "save", "put", "keep", "добав*", "сохран*", "отлож*", "הוסף", "הוסיפו", "שמור", "שמרו", "הפקד", "додати", "зберегти", "hinzufügen", "speichern", "sparen", "añadir", "guardar", "ahorrar", "ajouter", "enregistrer", "aggiungi", "salva", "adicionar", "salvar", "dodaj", "zapisz", "ekle", "kaydet")

    // ---- Everything goes ---------------------------------------------------------------------------------------------------

    /** The phone or the app is empty afterwards, whatever the button says. */
    val asNew = WordList(
        "clean slate", "blank slate", "fresh start", "from scratch", "start from zero", "tabula rasa", "с чистого листа", "чистый лист", "с нуля", "לוח חלק", "דף חדש", "reiner tisch", "neuanfang", "von vorne", "borrón y cuenta nueva", "desde cero", "table rase", "repartir de zéro", "tabula rasa", "ricominciare da zero", "da capo", "começar do zero", "czysta karta", "od zera", "sıfırdan", "temiz sayfa",
        "just installed", "freshly installed", "original state", "initial state", "first installed", "как после установки", "только что установл*", "первоначальн*", "כמו אחרי התקנה", "לאחר התקנה", "למצב המקורי", "מצב מקורי", "originalzustand", "ursprungszustand", "frisch installiert", "estado original", "recién instalad*", "état initial", "état dorigine", "état d'origine", "stato originale", "stato iniziale", "appena installat*", "stan początkowy", "stan pierwotny", "ilk hali", "ilk haline",
        "factory", "out of the box", "like new", "as new", "good as new", "to the first day", "from the first day", "as if never used", "first time setup", "заводск*", "как новый", "как новое", "как новая", "как из коробки", "к первому дню", "в исходное состояние", "исходное состояние",
        "יצרן", "היצרן", "כמו חדש", "כמו חדשה", "ליום הראשון", "מצב התחלתי", "заводськ*", "як новий", "werkszustand", "werkseinstellung*", "werksreset", "auslieferungszustand", "wie neu", "de fábrica", "como nuevo", "dusine", "d'usine", "comme neuf",
        "di fabbrica", "come nuovo", "como novo", "fabryczn*", "jak nowy", "fabrika", "fabrika ayar*", "yeni gibi", loose = true,
    )

    /** Afterwards nobody finds it any more. */
    val vanishes = WordList(
        "will not see you", "wont see you", "cant see you", "not see you any more", "больше вас не увидят", "вас не увидят", "не увидят вас", "לא יראו אותך", "wird dich nicht mehr sehen", "sieht dich nicht mehr", "ya nadie te verá", "ne vous verra plus", "non ti vedrà",
        "for keeps", "is dropped", "are dropped", "sign me off", "retire me", "насовсем", "совсем уйти", "עזיבה סופית", "für immer weg",
        "will remain", "will be left", "nothing left", "nothing remains", "nothing stays", "nothing will", "will not find it", "wont find it", "not find it again", "never again", "ничего не останется", "не останется", "ничего не остается", "ничего из", "никогда не", "не найдут", "не найдет", "שום דבר לא", "לא יישאר", "לא תישאר", "שום דבר", "לא ימצא", "לא יחזור", "nichts bleibt", "bleibt nichts", "bleibt nicht", "nicht wiederfinden", "no quedará", "nada quedará", "no volverá", "rien ne restera", "il ne restera", "ne reviendra", "non resterà", "niente resterà", "non tornerà", "nada restará", "nic nie zostanie", "nie wróci", "hiçbir şey kalmayacak", "geri gelmeyecek",
        "for all time", "for ever", "for eternity", "never come back", "never see", "wont see", "nobody will find", "no one will find", "wont find you", "vanish*", "disappear*", "back to zero", "to zero", "removes everything", "wipes", "erases", "empties", "all traces", "no trace",
        "на все времена", "на все время", "на веки", "больше не увид*", "больше вы", "больше не найд*", "никто не найдет", "обнул*", "до нуля", "с нуля", "бесследно", "без следа",
        "לכל הזמנים", "לעולמים", "לא תראו", "לא תראה", "לא תראי", "לא ימצאו", "ייעלם", "ייעלמו", "נעלם", "לאפס", "בלי להשאיר זכר", "на всі часи", "зникн*",
        "für alle zeit*", "auf ewig", "niemand findet", "verschwind*", "auf null", "nie wieder", "por siempre", "para siempre", "nadie te encontrará", "desaparec*", "a cero", "nunca más", "à jamais", "disparaî*", "disparait*", "à zéro", "personne ne vous trouvera", "plus jamais",
        "per tutti i tempi", "spari*", "a zero", "mai più", "desaparec*", "na wieki", "znikn*", "do zera", "nigdy więcej", "sonsuza", "sıfırlan*", "kaybol*",
    )

    /** "Close profile", "Switch off your page" */
    private val closing = WordList(
        "close", "closing", "deactivate", "deactivating", "turn off", "switch off", "shut", "shut down", "disable", "take down", "give up", "end", "retire", "закрыть", "закроем", "закрытие", "деактивировать", "отключить", "выключить", "отключение", "לסגור", "סגירת", "סגור", "נסגור", "לכבות", "כיבוי", "השבת", "השבתת", "закрити", "вимкнути",
        "schließen", "abschalten", "ausschalten", "stilllegen", "cerrar", "apagar", "desactivar", "fermer", "éteindre", "désactiver", "chiudere", "chiudi", "spegnere", "disattivare", "fechar", "desativar", "encerrar", "zamknąć", "zamknij", "wyłączyć", "wyłącz", "kapat", loose = true,
    )
    private val owned = WordList(
        "profile", "page", "channel", "blog", "community", "group", "team", "профил*", "страниц*", "канал*", "блог*", "сообществ*", "группу", "פרופיל", "עמוד", "דף", "ערוץ", "בלוג", "קהילה", "קבוצה", "профіль", "сторінк*",
        "profil", "seite", "kanal", "gruppe", "perfil", "página", "canal", "grupo", "page", "chaîne", "groupe", "profilo", "pagina", "canale", "gruppo", "stronę", "kanał", "grupę", "sayfa*", "profili", "profilini", "kanalı", loose = true,
    )
    private val partOfIt = WordList("photo*", "picture*", "preview", "view", "menu", "tab", "sound", "music", "notif*", "фото*", "звук*", "уведом*", "תמונה", "תמונת", "התראות", "bild", "foto", "photo")

    /** The two belong together, with little in between. */
    private val devices = WordList("watch", "phone", "tablet", "device", "computer", "tv", "часы", "часов", "телефон*", "планшет*", "устройств*", "שעון", "טלפון", "טאבלט", "מכשיר", "uhr", "handy", "tablet", "gerät", "reloj", "móvil", "dispositivo", "montre", "téléphone", "appareil", "orologio", "telefono", "zegarek", "telefon", "saat", loose = true)
    private val resets = WordList("reset", "resetting", "erase", "wipe", "сброс*", "стереть", "איפוס", "אפס", "לאפס", "zurücksetzen", "restablecer", "réinitialis*", "ripristin*", "redefinir", "zresetuj", "resetowanie", "sıfırla*")

    /** "Reset watch", but not "Reset watch face". */
    fun resetsDevice(text: String): Boolean = Clean.words(text).size <= 3 && resets.matches(text) && devices.matches(text)

    fun closesWhole(text: String): Boolean {
        val w = Clean.words(text)
        if (w.size > MOST_CLOSING || partOfIt.matches(text)) return false
        val shuts = w.indices.filter { closing.lengthAt(w, it) > 0 }
        val whole = w.indices.filter { owned.lengthAt(w, it) > 0 }
        return shuts.any { a -> whole.any { b -> a != b && b - a in -NEAR..NEAR } }
    }

    private const val MOST_CLOSING = 12
    private const val NEAR = 3

    /** "All history", "All 300 pages", «Вся переписка» */
    private val allOf = WordList(
        "all", "entire", "whole", "every", "complete", "since", "все", "всю", "вся", "весь", "всех", "целиком", "כל", "הכל", "усі", "всі", "alle", "gesamte*", "ganze*", "komplette*", "todo", "toda", "todos", "todas", "tout", "toute", "tous", "toutes", "tutto", "tutta", "tutti", "tutte",
        "todos", "cały", "cała", "całą", "wszystk*", "tüm", "bütün",
    )
    private val kept = WordList(
        "draft*", "archive", "album*", "collection", "playlist*", "bookmark*", "saved*", "score*", "чернов*", "архив*", "альбом*", "коллекц*", "закладк*", "рекорд*", "טיוטות", "אלבומים", "אוסף", "ארכיון", "entwürfe", "archiv", "borradores", "brouillons", "bozze", "rascunhos", "szkice", "taslak*",
        "history", "chat*", "conversation*", "message*", "folder*", "page*", "photo*", "picture*", "file*", "note*", "record*", "recording*", "entries", "memories", "data", "document*", "contact*", "level*", "progress", "video*", "backup*", "diary", "correspondence", "posts",
        "истори*", "чат*", "бесед*", "переписк*", "сообщен*", "папк*", "страниц*", "фото*", "файл*", "замет*", "запис*", "данны*", "документ*", "контакт*", "уров*", "прогресс*", "видео", "дневник*",
        "היסטוריה", "היסטוריית", "שיחות", "צאטים", "הודעות", "תיקיות", "דפים", "תמונות", "קבצים", "פתקים", "הקלטות", "נתונים", "מסמכים", "אנשי קשר", "שלבים", "סרטונים", "יומן",
        "історі*", "листуван*", "повідомлен*", "verlauf", "chats", "unterhaltungen", "nachrichten", "ordner", "seiten", "fotos", "dateien", "notizen", "daten", "historial", "conversaciones", "mensajes", "carpetas", "páginas", "archivos", "notas", "datos",
        "historique", "lhistorique", "discussions", "conversations", "messages", "dossiers", "pages", "fichiers", "notes", "données", "cronologia", "conversazioni", "messaggi", "cartelle", "pagine", "foto", "file", "dati", "histórico", "conversas", "mensagens", "arquivos", "dados",
        "histori*", "czaty", "rozmowy", "wiadomości", "foldery", "zdjęcia", "pliki", "notatki", "dane", "geçmiş*", "sohbet*", "mesaj*", "klasör*", "fotoğraf*", "dosya*", "not*", "veri*", loose = true,
    )

    /** What somebody searched for is soon typed again. */
    val searched = WordList("search", "searches", "поиск*", "חיפוש", "חיפושים", "пошук*", "suche", "suchverlauf", "búsqueda*", "recherche*", "ricerca", "ricerche", "pesquisa*", "wyszukiw*", "arama*", loose = true)

    /** "1 204 photos" */
    fun isMany(text: String): Boolean = kept.matches(text) && many.containsMatchIn(text)

    private val many = Regex("\\d[ .,']?\\d{2}(?!\\d)")

    fun isAllOf(text: String): Boolean {
        val w = Clean.words(text)
        return w.indices.any { a -> allOf.lengthAt(w, a) > 0 && (a + 1..minOf(a + NEAR, w.lastIndex)).any { kept.lengthAt(w, it) > 0 } }
    }

    /** What is emptied in one go: its headline alone says enough. */
    val wholeThing = WordList(
        "drafts", "all drafts", "all notes", "all photos", "забыть все", "все черновики", "все заметки", "כל הטיוטות",
        "history", "browsing history", "watch history", "call history", "everything", "chats", "all chats", "all conversations", "истори*", "чаты", "вся переписка", "переписк*", "все", "היסטוריה", "היסטוריית", "צאטים", "הכל", "історія", "verlauf", "alles", "historial", "todo", "historique", "tout",
        "cronologia", "tutto", "histórico", "tudo", "historia", "wszystko", "geçmiş", "her şey", loose = true,
    )
    val empties = WordList(
        "let go", "let it go", "let them go", "отпустить", "yes all", "yes all of it", "yes everything", "да все", "כן הכל", "ja alles", "sí todo", "oui tout", "sì tutto", "sim tudo", "tak wszystko", "evet hepsi",
        "sweep", "purge", "flush", "forget", "trash all", "bin all", "смахнуть", "забыть", "выкинуть", "выбросить", "вымести", "לשכוח", "שכח", "זרוק", "השלך", "vergessen", "wegwerfen", "olvidar", "tirar", "oublier", "jeter", "dimentica*", "butta", "esquecer", "zapomnij", "wyrzuć", "unut", "at gitsin",
        "empty", "clean", "burn", "clean out", "shred", "опустош*", "сжечь", "очист*", "вычист*", "רוקן", "לרוקן", "שרוף", "לנקות", "ניקוי", "спорожн*", "leeren", "leere", "verbrennen", "vaciar", "limpiar", "quemar", "vider", "vide", "brûler", "nettoyer", "svuota*", "brucia", "pulisci", "esvaziar", "limpar",
        "opróżnij", "spal", "boşalt", "yak", loose = true,
    )

    /** It lies in the bin for a while, and comes back from there. */
    val inBin = WordList(
        "bin", "trash", "recycle bin", "recently deleted", "after 30 days", "for 30 days", "корзин*", "30 дней", "סל המחזור", "בסל", "לסל", "אשפה", "לאשפה", "30 יום", "кошик*", "papierkorb", "30 tage*", "papelera", "30 días", "corbeille", "30 jours", "cestino", "30 giorni", "lixeira", "30 dias", "kosz*", "30 dni", "çöp*", "30 gün",
    )

    private val bins = WordList(
        "bin", "trash", "recycle bin", "recently deleted", "корзин*", "סל המחזור", "בסל", "לסל", "אשפה", "לאשפה", "кошик*", "papierkorb", "papelera", "corbeille", "cestino", "lixeira", "kosz*", "çöp*", loose = true,
    )
    private val accounts = WordList("account", "аккаунт*", "учетн*", "חשבון", "החשבון", "акаунт*", "konto", "cuenta", "compte", "conta", "hesap*", "hesab*", loose = true)

    /** "Your page will be deleted in 30 days" is no bin. It is an end that takes its time. */
    fun endsLater(text: String): Boolean =
        text.any(Char::isDigit) && !bins.matches(text) && goes.matches(text) && !partOfIt.matches(text) && (owned.matches(text) || accounts.matches(text))

    // ---- Prices that nobody pays here -----------------------------------------------------------------------------------------

    /** "Tell me when it costs less" */
    val alerts = WordList(
        "if it drops", "if it falls", "if the price", "price watch*", "watching the price", "следим за цен*", "напишем если", "если станет", "станет ниже", "если подешевеет", "если цена", "נעדכן אם", "אם ירד", "אם המחיר", "wenn der preis", "si el precio", "si le prix", "se il prezzo", "se o preço", "jeśli cena", "fiyat düşerse",
        "price alert*", "price watch", "alert me", "alert set", "set alert", "set an alert", "tell me when", "tell me if", "notify me when", "notify me if", "we tell you when", "well tell you when", "let me know when", "drops below", "falls below", "drops under", "price drop*", "watch price", "price tracker",
        "следить за цен*", "сообщить когда", "сообщим когда", "сообщить о снижении", "уведомить когда", "уведомим когда", "когда будет ниже", "когда подешевеет", "снижени* цен*", "отслеживание цен*", "отслеживать цен*", "станет дешевле",
        "התראת מחיר", "התראות מחיר", "עדכנו אותי כש*", "עדכן אותי כש*", "נעדכן אותך כש*", "ירידת מחיר", "כשהמחיר ירד", "כשיירד", "מעקב מחיר", "стежити за цін*", "коли подешевшає",
        "preisalarm", "preiswecker", "melden wenn", "benachrichtige mich", "wenn unter", "alerta de precio", "avísame si", "avísame cuando", "si baja de", "alerte prix", "alerte de prix", "prévenez moi", "sous la barre", "avviso prezzo", "avvisami", "se scende sotto",
        "alerta de preço", "avise me", "alert cenowy", "powiadom", "gdy spadnie", "fiyat alarmı", "haber ver", loose = true,
    )
    private val portion = Regex(
        "(?:per|a|each|за|на|ל|pro|je|por|par|la|a|per|na|porsiyon) ?(?:serving|portion|plate|bowl|cup|порци\\p{L}+|тарелк\\p{L}+|чашк\\p{L}+|מנה|צלחת|קערה|teller|schüssel|plato|assiette|portion|teller|porción|ración|porzione|porção|porcję|başı)(?!\\p{L})|cost per serving|/ ?(?:serving|portion|порц)",
    )

    /** What a plate of soup comes to when he cooks it himself. */
    fun isPerPortion(text: String): Boolean = portion.containsMatchIn(text)

    private val letterTitle = Regex("^(?:re|fw|fwd|aw|wg|rv|tr|отв|תשובה|הועבר) ?: ")
    private val greeting = WordList(
        "hi", "hello", "hey", "dear", "good morning", "good afternoon", "привет", "здравствуйте", "добрый день", "доброе утро", "добрый вечер", "уважаем*", "дорог*", "היי", "הי", "שלום", "בוקר טוב", "ערב טוב", "привіт", "вітаю", "добрий день",
        "hallo", "liebe", "lieber", "guten tag", "sehr geehrte*", "hola", "querid*", "estimad*", "buenos días", "bonjour", "salut", "cher", "chère", "ciao", "buongiorno", "gentile", "olá", "oi", "prezad*", "cześć", "dzień dobry", "drog*", "merhaba", "selam", "sayın",
    )

    /** Somebody wrote this to him. */
    fun isLetterTitle(title: String): Boolean = letterTitle.containsMatchIn(title)

    fun greets(text: String): Boolean = Clean.words(text).let { it.size >= LETTER && greeting.lengthAt(it, 0) > 0 }

    private const val LETTER = 6

    /** He works, and gets that. */
    val work = WordList(
        "shift", "shifts", "shift on", "night shift", "evening shift", "смена", "смену", "смены", "смен", "משמרת", "משמרות", "зміна", "зміну", "schicht*", "nachtschicht", "frühschicht", "spätschicht", "turno", "turnos", "équipe de nuit", "garde de nuit", "turni", "zmian*", "vardiya*", loose = true,
    )
    val parcels = WordList(
        "tracking", "track your", "track the", "track my", "track parcel", "track package", "track order", "track shipment", "track delivery", "parcel", "shipment", "warehouse", "отслед*", "отслеж*", "посылк*", "трек номер", "склад*", "מעקב", "מהמחסן", "עקוב אחרי", "посилк*", "відстеж*",
        "sendungsverfolgung", "sendung", "seguimiento", "suivi", "tracciamento", "traccia", "rastreio", "rastrear", "śledzenie", "śledź", "kargo takip", "takip et", loose = true,
    )
    val customs = WordList("fee", "fees", "customs", "duty", "due", "charge", "пошлин*", "сбор", "сборы", "к оплате", "доплат*", "מכס", "עמלה", "לתשלום", "zoll", "gebühr*", "aduana*", "tasa", "tasas", "douane*", "frais", "dogana", "taxa", "alfândega", "cło", "opłat*", "gümrük", "ücret*")
    private val range = WordList(
        "min", "max", "minimum", "maximum", "under", "up to", "below", "over", "less than", "до", "мин", "макс", "не дороже", "дешевле", "עד", "מינימום", "מקסימום", "פחות מ", "bis", "unter", "hasta", "menos de", "jusqu'à", "moins de", "fino a", "sotto", "até", "poniżej", "altında",
    )
    private val stocked = WordList("in stock", "size", "brand", "color", "colour", "free delivery", "в наличии", "размер", "бренд", "цвет", "במלאי", "מידה", "מותג", "צבע", "auf lager", "größe", "marke", "en stock", "talla", "taille", "marque", "disponibile", "taglia", "rozmiar", "beden")

    /** Also in the middle of a book, this price is one. */
    val sells = WordList("rent", "buy", "costs", "cost", "only", "unlock", "get it", "own it", "аренда", "взять напрокат", "купить", "стоит", "всего", "השכרה", "שכור", "קנה", "עולה", "רק", "leihen", "kaufen", "kostet", "nur", "alquilar", "comprar", "cuesta", "louer", "acheter", "coûte", "noleggia", "compra", "costa", "wypożycz", "kup", "kosztuje", "kirala", "satın al")

    /** "While using the app" */
    val permits = WordList(
        "while using", "while using the app", "only this time", "allow all the time", "ask every time", "allow only while", "при использовании", "только в этот раз", "разрешить всегда", "спрашивать каждый раз", "בזמן השימוש", "רק הפעם", "לאשר תמיד", "під час використання", "лише цього разу",
        "beim verwenden", "bei nutzung", "nur dieses mal", "mientras se usa", "solo esta vez", "pendant l'utilisation", "uniquement cette fois", "mentre usi", "solo questa volta", "durante o uso", "podczas używania", "tylko tym razem", "uygulamayı kullanırken", "yalnızca bu sefer", loose = true,
    )

    /** "Without internet a message costs $0.20": not here and not now. */
    val otherwise = WordList(
        "without internet", "when offline", "in roaming", "when abroad", "if lost", "если нет интернета", "без интернета", "в роуминге", "за границей", "при утере", "ללא אינטרנט", "בלי אינטרנט", "בחוץ לארץ", "במקרה אובדן", "без інтернету", "ohne internet", "im ausland", "bei verlust", "sin internet", "en el extranjero",
        "sans internet", "à l'étranger", "senza internet", "all'estero", "bez internetu", "za granicą", "internetsiz", "yurt dışında",
    )
    val signsIn = WordList("log in", "login", "sign in", "enter", "войти", "вход", "התחבר", "כניסה", "היכנס", "увійти", "anmelden", "einloggen", "entrar", "iniciar sesión", "se connecter", "connexion", "accedi", "zaloguj", "giriş yap", loose = true)

    /** What an advertisement calls itself. */
    val advert = setOf("ad", "ads", "advertisement", "sponsored", "advert", "promoted", "реклама", "спонсор", "на правах рекламы", "מודעה", "מודעות", "פרסומת", "ממומן", "реклама партнера", "anzeige", "werbung", "gesponsert", "anuncio", "publicidad", "patrocinado", "publicité", "sponsorisé", "annonce", "pubblicità", "sponsorizzato", "annuncio", "anúncio", "reklama", "sponsorowane", "reklam", "sponsorlu", "إعلان")

    /** Things that are sold beside everything else, on any page. */
    val extras = WordList(
        "without ads", "ad free", "no ads", "remove ads", "more space", "more storage", "extra space", "extra storage", "more room", "без рекламы", "убрать рекламу", "отключить рекламу", "больше места", "дополнительное место", "בלי פרסומות", "ללא פרסומות", "עוד מקום", "יותר מקום", "שטח נוסף", "без реклами", "більше місця",
        "ohne werbung", "werbefrei", "mehr platz", "mehr speicher", "sin anuncios", "más espacio", "sans pub", "sans publicité", "plus despace", "plus d'espace", "senza pubblicità", "più spazio", "sem anúncios", "mais espaço", "bez reklam", "więcej miejsca", "reklamsız", "daha fazla alan",
    )

    /** These words leave open what the button does. */
    val empty = WordList(
        "continue", "next", "ok", "okay", "yes", "now", "please", "go", "on", "lets", "with", "it", "this", "that", "to", "the", "a", "step", "start", "begin", "finish", "done", "complete", "confirm", "submit", "send", "get", "take", "choose", "select", "proceed", "accept", "agree", "ahead", "all", "set", "and", "i", "for", "my", "me", "here", "today", "again",
        "продолжить", "далее", "дальше", "да", "ок", "сейчас", "начать", "готово", "завершить", "закончить", "подтвердить", "отправить", "выбрать", "взять", "получить", "принять", "и", "это", "шаг", "вперед", "к", "на", "мне", "сегодня",
        "המשך", "הבא", "כן", "עכשיו", "התחל", "סיום", "סיים", "אשר", "אישור", "שלח", "בחר", "קח", "קבל", "את", "זה", "שלב", "לשלב", "קדימה", "היום", "לי",
        "weiter", "ja", "jetzt", "los", "fertig", "continuar", "siguiente", "sí", "ahora", "continuer", "suivant", "oui", "maintenant", "avanti", "continua", "sì", "dalej", "tak", "teraz", "devam", "evet", "şimdi",
    )

    /** A name that has to do with what is sold here. */
    fun isAboutBuying(name: String): Boolean = Prices.onButton(name) || Money.isWord(name) || listOf(talk, insurance, tips, again, orderAgain, onceMore, callsRide, rides, brings, more, adding, spends, basket, brought, saving, giving, boost, plans).any { it.matches(name) } || isTicket(name)

    private val plans = WordList("plan", "plans", "trial", "offer", "deal", "package", "option", "seat*", "room*", "table", "parking", "тариф*", "пробн*", "предложени*", "пакет*", "мест*", "номер*", "парковк*", "стол*", "מסלול", "ניסיון", "הצעה", "חבילה", "מקום", "חדר", "חניה", "שולחן", "angebot", "tarif", "paket", "zimmer", "oferta", "plan", "habitación", "offre", "chambre", "offerta", "camera", "pokój", "teklif", "oda", loose = true)

    /** "Under $50", "$20 to $80" */
    fun isRange(text: String): Boolean = Clean.words(text).let { w -> w.size <= FEW_WORDS && (range.lengthAt(w, 0) > 0 || twoPrices.containsMatchIn(text)) }

    fun isChosenBy(text: String): Boolean = stocked.matches(text)

    private const val FEW_WORDS = 5
    private val twoPrices = Regex("\\d ?\\p{Sc}? ?(?:[-–—]|to|до|עד|bis|a|à|do) ?\\p{Sc}? ?\\d")

    // ---- Words that are harmless almost everywhere ----------------------------------------------------------------------

    /** "Play", "Call", "Print": they cost something where a price stands beside them. */
    private val costing = WordList(
        "play", "read", "move in", "enter", "unlock", "connect", "learn", "ring", "wash", "enjoy", "читать", "войти", "въехать", "подключить", "לקרוא", "קרא",
        "היכנס", "move on", "carry on", "publish", "опубликовать", "פרסם", "all set", "repeat", "повторить", "חזור על", "call", "apply", "download", "print",
        "create", "new", "open", "record", "schedule", "invite", "send", "start", "update", "listen", "watch", "chat", "write", "message", "answer", "vote",
        "spin", "roll", "publish", "upload", "enter",
        "играть", "сыграть", "позвонить", "звонок", "применить", "скачать", "загрузить", "распечатать", "печать", "создать", "новый", "новая", "новое",
        "открыть", "записать", "написать", "слушать", "смотреть", "пригласить", "проголосовать", "голосовать", "отправить", "обновить",
        "שחק", "שחקו", "התקשר", "התקשרו", "חייג", "החל", "הורד", "הורידו", "הדפס", "צור", "חדש", "חדשה", "פתח", "פתחו", "הקלט", "האזן", "צפה", "כתוב", "הצבע",
        "грати", "зателефонувати", "подзвонити", "застосувати", "завантажити", "роздрукувати", "створити", "відкрити",
        "spielen", "anrufen", "anwenden", "herunterladen", "drucken", "erstellen", "öffnen", "jugar", "llamar", "aplicar", "descargar", "imprimir", "crear",
        "abrir", "jouer", "appeler", "appliquer", "télécharger", "imprimer", "créer", "ouvrir", "jogar", "ligar", "baixar", "criar",
        "gioca", "chiama", "applica", "scarica", "stampa", "crea", "apri", "graj", "zadzwoń", "zastosuj", "pobierz", "drukuj", "utwórz", "otwórz", "oyna",
        "ara", "uygula", "indir", "yazdır", "oluştur", "aç",
    )
    private val inFront = setOf("yes", "ok", "and", "now", "да", "כן", "так", "ja", "sí", "oui")

    private fun first(name: String): List<String> = Clean.words(name).dropWhile { it in inFront }

    fun mayCost(name: String): Boolean = costing.lengthAt(first(name), 0) > 0

    /** "Merge", "Leave", "Start over": something is gone afterwards. */
    private val ending = WordList(
        "delete", "start fresh", "start again", "start from scratch", "begin again", "burn", "shred", "clean", "turn off", "switch off", "disable", "close", "закрыть", "опустош*", "сжечь", "סגור", "כבה", "השבת", "רוקן", "deaktivieren", "abschalten", "cerrar", "desactivar", "fermer", "désactiver", "chiudi", "disattiva", "zamknij", "wyłącz", "kapat", "new game", "начать заново", "начать сначала", "התחל מחדש", "remove",
        "erase", "clear", "reset", "leave", "merge", "wipe", "discard", "replace", "restore", "restart", "start over", "quit", "exit", "log out", "sign out",
        "do it", "unlink", "disconnect", "empty",
        "удал*", "стереть", "очист*", "сброс*", "выйти", "покинуть", "объединить", "заменить", "восстановить", "начать заново", "убрать", "отвязать",
        "отключить", "מחק", "מחיקה", "מחיקת", "נקה", "אפס", "איפוס", "עזוב", "צא", "יציאה", "מזג", "החלף", "שחזר", "התחל מחדש", "הסר", "נתק",
        "видал*", "стерти", "очист*", "скинути", "вийти", "обєднати", "löschen", "entfernen", "zurücksetzen", "verlassen", "zusammenführen", "leeren",
        "eliminar", "borrar", "vaciar", "salir", "abandonar", "combinar", "supprimer", "effacer", "tout effacer", "vider", "quitter", "fusionner",
        "apagar", "excluir", "limpar", "sair", "mesclar", "elimina", "cancella", "svuota", "esci", "abbandona", "unisci", "usuń", "wyczyść", "opuść", "scal",
        "sil", "temizle", "sıfırla", "ayrıl", "birleştir", loose = true,
    )

    fun mayEnd(name: String): Boolean = first(name).let { w -> w.indices.any { ending.lengthAt(w, it) > 0 } }
}
