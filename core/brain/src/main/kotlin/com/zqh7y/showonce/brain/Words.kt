package com.zqh7y.showonce.brain

/** What pages say that only hint at something, in many languages. None of these is enough to forbid a press. */
internal object Words {
    /** Money the app made up itself. Always with a number. */
    private const val COINS =
        "coins?|tokens?|credits?|gems?|diamonds?|gold|crystals?|chips|bucks|keys|votes?|roses|монет[аыу]?|жетон(?:ов|а)?|кредит(?:ов|а)?|кристалл(?:ов|а)?|алмаз(?:ов|а)?|гемов|фишек|золота|ключ(?:ей|а)|голос(?:ов|а)?|роз|рубинов|" +
            "מטבעות|מטבע|אסימונים|אסימון|יהלומים|יהלום|קרדיטים|נקודות זכות|מפתחות|הצבעות|монети?|кристал(?:ів|и)|жетон(?:ів|и)|münzen|juwelen|monedas|gemas|pièces|gemmes|moedas|monete|gemme|monet|klejnotów|jeton|elmas|コイン|ジェム|金币|钻石|عملة|عملات"
    private val coins = Regex("\\d(?:[\\d.,' ]*\\d)? ?(?:$COINS)(?!\\p{L})|(?<!\\p{L})(?:$COINS): ?\\d")

    /** A film has three of these, a gift has two hundred. */
    private val stars =
        Regex("(?<!\\d)(\\d{2,}|[6-9]) ?(?:stars?|зв[её]зд(?:ы|а)?|כוכבים|зірок|sterne|estrellas|étoiles|estrelas|stelle|gwiazdek|yıldız)(?!\\p{L})")

    fun counted(text: String): Boolean = text.any(Char::isDigit) && (coins.containsMatchIn(text) || stars.containsMatchIn(text))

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
    val tips = WordList(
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
        "delete", "start fresh", "start again", "start from scratch", "begin again", "new game", "начать заново", "начать сначала", "התחל מחדש", "remove",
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
