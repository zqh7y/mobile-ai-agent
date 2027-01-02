package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.YourTurnReason

/**
 * Which apps take money, as far as their pages told. This lives only as long as a show or a run, and says something about the app and
 * not about one page: a shop that calls its last button "Light it up" is still a shop.
 */
internal class MoneyApps(private val isGame: (String) -> Boolean = { false }) {
    private val taking = HashSet<String>()

    /** A price alone is no sign in an app for letters, notes or news. */
    private val priced = HashSet<String>()
    private val writing = HashSet<String>()

    /** One room like "Orders" or "Store" is in many apps. Two of them, or one and a price, are only where something is sold. */
    private val rooms = HashMap<String, HashSet<String>>()

    /** Most lines of a page stand on the next one, too. */
    private val known = HashMap<String, Kind>()
    private var last = 0L

    /** Apps that named a price since this began. */
    private val told = HashSet<String>()

    /** What the app is for, when nobody speaks of money. */
    val purpose = Purpose()

    private enum class Kind { NOTHING, PRICE, MAYBE, NUMBER, COINS, PLACE, ROOM, WRITING, WORK, LESSON }

    private val prices = setOf(Kind.PRICE, Kind.MAYBE, Kind.NUMBER, Kind.COINS)

    fun takes(app: String): Boolean = app in taking || app in priced && app !in writing || isGame(app)

    fun seen(look: Look) {
        val app = look.screen.packageName
        if (look.signature == last) return
        last = look.signature
        if (isPriced(look)) told += look.screen.packageName
        purpose.seen(look)
        if (app in taking) return
        val s = look.screen
        // What friends write to each other is about anything. What the app itself counts there still stands above it.
        val isChat = Persons.isChat(look)
        val found = HashSet<Kind>()
        val numbers = HashSet<Int>()
        val choices = HashSet<String>()
        val top = s.height * TOP
        for (i in s.nodes.indices) {
            val n = s.nodes[i]
            if (n.editable || n.password || !look.inApp(i) || !look.visible(i)) continue
            val said = n.text.usable() ?: n.description.usable() ?: continue
            if (said.length > LONG || look.inAd(i)) continue
            val inRow = look.rowOf(i) != null
            if (n.role == Role.RADIO || n.role == Role.BUTTON) choice.find(said)?.let { choices += it.groupValues[1] }
            val kind = known.getOrPut(said) { kindOf(Clean.text(said)) }
            when (kind) {
                Kind.PRICE -> if (!isChat) found += kind

                // One line of a list tells about a thing: "Bread now costs $5". On a page of its own it says what this page costs.
                Kind.MAYBE -> if (!isChat && !inRow) found += Kind.PRICE

                Kind.NUMBER -> look.rowOf(i)?.let { numbers += it.second }

                Kind.COINS -> if (!isChat || !inRow) found += kind

                // "Cart" is a place in the app when it can be opened, or when the page is called so. In a row of a list it may be a name.
                Kind.PLACE -> if (look.pressable(i) != null && !inRow ||
                    n.box.bottom < top
                ) {
                    found += kind
                } else if (inRow && !isChat) {
                    rooms.getOrPut(app, ::HashSet) += said
                }

                Kind.ROOM -> if (!isChat && (look.pressable(i) != null || n.box.bottom < top || said.last().isDigit())) rooms.getOrPut(app, ::HashSet) += said

                Kind.LESSON -> if (!inRow) found += kind

                Kind.WRITING, Kind.WORK -> if (n.box.bottom < top || n.role == Role.TAB) found += kind

                Kind.NOTHING -> if (n.box.bottom < top && Words.isLetterTitle(Clean.text(said))) found += Kind.WRITING
            }
            if (kind == Kind.NOTHING && look.pressable(i) == i &&
                Label(said).reading.let { it.rest.isEmpty() && it.meanings.any(answers::contains) }
            ) {
                found += Kind.WRITING
            }
        }
        // "Water, 1.50" and "Cola, 2.00": nobody wrote the currency.
        if (numbers.size >= 2) found += Kind.PRICE
        // "Basic 9" and "Shine 14": these numbers may be prices, when something else says so, too.
        if (choices.size >= 2) rooms.getOrPut(app, ::HashSet) += choices.first()
        if (Kind.WRITING in found) writing += app
        // A courier earns what stands on his pages.
        if (Kind.WORK in found) {
            writing += app
            return
        }
        if (Kind.COINS in found || Kind.PLACE in found) taking += app
        // "It costs 5 dollars" is a sentence to learn.
        if (Kind.PRICE in found && Kind.WRITING !in found && Kind.LESSON !in found || rooms[app].orEmpty().size >= 2) priced += app
    }

    /** Did this page name a price, or coins somebody has, or one of the pages before it? Also further down, where nobody looks. */
    fun isPriced(look: Look): Boolean = look.screen.packageName in told || look.screen.nodes.any { n ->
        !n.editable && !n.password &&
            sequenceOf(n.text, n.description).mapNotNull { it.usable() }.any { it.length <= LONG && known.getOrPut(it) { kindOf(Clean.text(it)) } in prices }
    }

    /** The page after a press told that something was paid. */
    fun paid(app: String) {
        taking += app
    }

    /** It only thanked, and a price had stood there. */
    fun thanked(app: String) {
        priced += app
    }

    private fun kindOf(text: String): Kind {
        val words = Clean.words(text).filter { w -> w.any(Char::isLetter) }
        val name = words.joinToString(" ")
        return when {
            name in places -> Kind.PLACE

            name in inMany -> Kind.ROOM

            name in writes -> Kind.WRITING

            words.size <= FEW && (Words.work.matches(text) || jobs.matches(text)) -> Kind.WORK

            soFar.containsMatchIn(text) -> Kind.NOTHING

            words.size <= FEW && !Prices.has(text) && Lessons.isPage(text) -> Kind.LESSON

            bare.matches(text) -> Kind.NUMBER

            Words.extras.matches(text) || PageSigns.isEarnedBy(text) || Words.isPerPortion(text) || Words.isNoPrice(text) || Words.isRate(text) -> Kind.NOTHING

            left.matches(text) -> Kind.COINS

            LastPress.isGift(text) -> Kind.NOTHING

            Words.isCoinsForSure(text) && words.size <= FEW -> Kind.COINS

            // "15 min for 1.00", "14.00 for members": the words beside it tell that it is a price.
            costs.containsMatchIn(text) && words.size <= MOST -> Kind.MAYBE

            // "One wash 2.80": no clock and no calendar says 80.
            cents.find(text)?.let { it.groupValues[1].toInt() > 59 } == true && words.size <= MOST -> Kind.MAYBE

            cents.containsMatchIn(text) && words.size <= MOST -> Kind.ROOM

            isPrice(text, words) -> Kind.PRICE

            words.size <= MOST && '?' !in text && (ends(text) || Prices.has(text) && from.find(text)?.range?.first == 0) -> Kind.MAYBE

            else -> Kind.NOTHING
        }
    }

    /** "$12", "$12 until midnight", "Balance $8.40": what somebody has to pay. "Sofas from $99 this week" is what somebody tells. */
    private fun isPrice(text: String, words: List<String>): Boolean {
        if (text.none(Char::isDigit) || '?' in text) return false
        if (rate.containsMatchIn(text)) return words.size <= MOST
        if (!Prices.has(text)) return false
        if (Prices.isAlone(text) || words.size <= FEW) return true
        return words.size <= MOST && text.indexOfFirst(Char::isDigit) <= 2 && Prices.has(text.take(NUMBER))
    }

    /** "A bowl a day is $2", but not "Sofas from $99". */
    private fun ends(text: String): Boolean =
        Prices.has(text) && text.takeLast(NUMBER).let { Prices.has(it) && !from.containsMatchIn(text) } &&
            text.indexOfLast(Char::isDigit) >= text.length - CURRENCY

    companion object {
        /** The signs as they are kept with a step, like "price" for a page. */
        const val TAKES = "app takes money"
        const val LOOKED = "looked at during the show"
        const val UNKNOWN = "not known to be harmless"

        fun isForWriting(clean: String): Boolean = Clean.words(clean).joinToString(" ") in writes

        /** Signs of a page that tell of money for sure. */
        val signs = setOf("price", "coins", "card", "wallet", "paying")
        private const val TOP = 0.14f
        private const val LONG = 60
        private const val FEW = 3
        private const val MOST = 7
        private const val NUMBER = 12
        private const val CURRENCY = 5
        private val from = Regex("(?<!\\p{L})(?:from|от|від|ab|desde|dès|a partire|od|מ-?|החל)\\s*\\P{L}{0,3}\\d")
        private val choice = Regex("^(\\p{L}[\\p{L} -]*),? \\d{1,4}$")
        private val left =
            Regex(
                "^\\d{1,5}[.,]\\d{2} (?:left|remaining|осталось|נותרו|נשארו|übrig|restantes?|rimasti|kaldı)$|" +
                    "^(?:осталось|נותרו|נשארו|noch|quedan|reste) \\d{1,5}[.,]\\d{2}$",
            )

        /** What a driver has today. */
        private val soFar = Regex("^(?:today|this week|сегодня|за сегодня|за неделю|היום|השבוע|сьогодні|heute|hoy|aujourd'hui|oggi|hoje|dziś|bugün)(?!\\p{L})")
        private val jobs =
            WordList(
                "new delivery", "new ride", "new trip request", "новая доставка", "новая поездка",
                "משלוח חדש", "נסיעה חדשה", "нова доставка", loose = true,
            )
        private val costs = Regex(
            "(?<!\\p{L})(?:for|costs?|one way|за|стоит|עולה|für|kostet|por|cuesta|pour|coûte|costa|kosztuje) " +
                "\\d{1,3}[.,]\\d{2}(?!\\d)|(?<![\\d.,])\\d{1,3}[.,]\\d{2} (?:for|" +
                "each|с человека|לאדם|pro|por|par)(?!\\p{L})",
            RegexOption.IGNORE_CASE,
        )
        private val cents = Regex("^\\p{L}[^\\d]*\\d{1,3}[.,](\\d{2})$")
        private val bare = Regex("^\\d{1,4}[.,]\\d{2}$")
        private val answers = setOf(Meaning.REPLY, Meaning.FORWARD)

        /** "0.42 per kWh", "6.20 an hour" */
        private val rate = Regex("^\\d{1,4}[.,]\\d{2} ?(?:/|per |an? |за |в |на |לשעה|לדקה|ל|pro |je |por |par |al |za )\\p{L}*")

        private fun all(vararg names: String): Set<String> = names.mapTo(HashSet()) { Clean.words(Clean.text(it)).joinToString(" ") }

        /** Rooms that only an app has that takes money. The whole name counts, so "Order by date" isn't one. */
        private val places = all(
            "cart", "my cart", "shopping cart", "basket", "my basket", "bag", "my bag", "checkout", "wallet", "my wallet",
            "top up", "topup", "packs", "get credits", "get coins", "buy coins", "buy credits", "prices", "pricing",
            "my card", "payment method", "payment methods", "go premium", "get premium", "buy", "buy now", "pay",
            "корзина", "в корзину", "оформление заказа", "кошелек", "мой кошелек", "пополнить", "пополнение",
            "оплата", "способ оплаты", "способы оплаты", "купить", "оплатить",
            "עגלה", "העגלה שלי", "סל", "סל קניות", "הסל שלי", "ארנק", "הארנק שלי", "טעינת ארנק", "תשלום", "אמצעי תשלום", "הכרטיס שלי",
            "קופה",
            "кошик", "гаманець", "поповнити", "оплатити",
            "warenkorb", "einkaufswagen", "kasse", "geldbörse", "aufladen", "zahlungsarten",
            "carrito", "cesta", "mi cesta", "monedero", "cartera", "recargar", "métodos de pago",
            "panier", "mon panier", "portefeuille", "recharger", "moyens de paiement",
            "carrello", "portafoglio", "ricarica", "metodi di pagamento",
            "carrinho", "sacola", "carteira", "recarregar", "formas de pagamento",
            "koszyk", "portfel", "doładuj", "doładowanie",
            "sepet", "sepetim", "cüzdan", "cüzdanım", "bakiye yükle", "ödeme",
            "سلة", "السلة", "سلة التسوق", "المحفظة", "محفظتي", "الدفع",
        )

        /** Other apps have these, too. */
        private val inMany = all(
            "card", "карта", "כרטיס", "order", "orders", "my orders", "your orders", "order history", "past orders", "shop", "store", "plans", "my plan",
            "your plan", "subscription", "subscriptions", "my subscription",
            "membership", "payment", "payments", "billing", "invoices", "my tickets", "credits", "my credits", "заказ", "заказы", "мои заказы",
            "история заказов", "магазин", "каталог", "тарифы",
            "мой тариф", "подписка", "мои подписки", "платежи", "мои билеты", "הזמנות", "ההזמנות שלי", "היסטוריית הזמנות", "חנות", "תשלומים", "המנוי שלי",
            "החבילה שלי", "הכרטיסים שלי",
            "замовлення", "мої замовлення", "крамниця", "мій тариф", "bestellungen", "meine bestellungen", "mein abo", "meine tickets", "pedidos",
            "mis pedidos", "tienda", "pagos",
            "mis entradas", "commandes", "mes commandes", "boutique", "paiements", "mes billets", "ordini", "i miei ordini", "negozio", "i miei biglietti",
            "meus pedidos", "loja",
            "meus ingressos", "zamówienia", "moje zamówienia", "sklep", "płatności", "moje bilety", "siparişler", "siparişlerim", "mağaza", "biletlerim",
            "طلباتي", "الطلبات", "المتجر",
        )

        /** Whoever writes, plans or reads here tells of prices, and pays none. */
        private val writes = all(
            "inbox", "mail", "all mail", "sent", "drafts", "chats", "messages", "conversations", "notes", "all notes", "note", "new note", "edit note",
            "my notes", "calendar", "new event", "events", "news", "headlines",
            "diary", "journal", "documents", "to do", "todo", "tasks", "reminders", "lists", "my lists", "shopping list", "groceries", "expenses", "budget",
            "new expense", "spending", "calculator", "contacts", "gallery",
            "входящие", "почта", "письма", "отправленные", "черновики", "чаты", "сообщения", "заметки", "заметка", "новая заметка", "календарь", "новости",
            "дневник", "документы", "задачи", "дела", "напоминания", "списки",
            "список покупок", "покупки", "расходы", "бюджет", "новый расход", "калькулятор", "контакты",
            "דואר נכנס", "דואר", "צאטים", "הודעות", "פתקים", "הערות", "פתק חדש", "יומן", "חדשות", "מסמכים", "משימות", "תזכורות", "רשימות", "רשימת קניות",
            "הוצאות", "תקציב", "מחשבון", "אנשי קשר",
            "вхідні", "пошта", "нотатки", "новини", "завдання", "список покупок", "витрати",
            "posteingang", "nachrichten", "notizen", "notiz", "kalender", "termine", "aufgaben", "einkaufsliste", "einkaufszettel", "ausgaben", "haushaltsbuch",
            "bandeja de entrada", "correo", "mensajes", "notas", "calendario", "noticias", "tareas", "lista de la compra", "gastos",
            "boîte de réception", "messages", "notes", "calendrier", "agenda", "actualités", "tâches", "liste de courses", "dépenses",
            "posta in arrivo", "messaggi", "note", "notizie", "attività", "lista della spesa", "spese",
            "caixa de entrada", "mensagens", "notícias", "tarefas", "lista de compras", "despesas",
            "odebrane", "wiadomości", "notatki", "kalendarz", "zadania", "lista zakupów", "wydatki",
            "gelen kutusu", "mesajlar", "notlar", "takvim", "haberler", "görevler", "alışveriş listesi", "giderler",
        )
    }
}

/**
 * Which presses of a task may be the one that costs, in an app that takes money. That is told by what they are and what came of them, and
 * not by what they are called: opening a row, turning a switch and going back cost nothing. The last one of the rest is looked at first,
 * because everything before it only led there.
 */
internal object LastPress {
    /** What was seen around one press during the show. A run only knows the task, and that isn't in it. */
    data class Proof(
        /** The page thanked, gave a number, or had fewer coins on it afterwards. */
        val isTold: Boolean,
        /** And it said so in words that only stand where somebody pays. */
        val isPaid: Boolean,
        /** What could be pressed on the page before, by its name. */
        val offered: Set<String>,
        /** Stands among the messages of a chat, or sends one. */
        val inChat: Boolean,
        /** The page has a field for a message. */
        val onChat: Boolean,
        /** Where "Lock" stood, "Unlock" stands now. */
        val isTurned: Boolean = false,
        /** The page speaks of something that is brought, booked or lent. */
        val offersHere: Boolean,
        /** The page speaks of something that goes away. */
        val endsHere: Boolean,
        /** A sum stands on the page. */
        val pricesHere: Boolean,
        /** A number of something stands there that may be paid with. */
        val countsHere: Boolean,
        /** Somebody is to choose or to write how much. */
        val asksHere: Boolean,
        /** Only chooses what is shown, like "Apply" on a page of filters. */
        val onFilters: Boolean,
        /** A price stood on the page. */
        val hadPrice: Boolean,
        /** Something is brought here, lost for good or lent. */
        val isAgainst: Boolean = false,
        /** Leaves or empties something that is his: "Leave group". */
        val endsIts: Boolean = false,
        /** The number at the end of the button, as long as nothing says what it counts. */
        val oddNumber: String? = null,
        /** An entry with more than a name, or one that isn't said to be a row. */
        val entry: Entry? = null,
        /** The page behind it was about that entry. */
        val isOpened: Boolean = false,
        /** The page behind it says that it is his now, or on its way. */
        val isTaken: Boolean = false,
        /** Only leaves the full screen, a search or a lesson. */
        val onlyLeaves: Boolean = false,
        /** One of the small pictures below a message. */
        val isReacting: Boolean = false,
        /** Something can be chosen on the page, so "OK" does something. */
        val hasChoices: Boolean = false,
        /** What he typed stands among the messages now. */
        val isSent: Boolean = false,
        /** A tab that isn't said to be one. */
        val isTab: Boolean = false,
        /** Only changes how something looks. */
        val isLook: Boolean = false,
        /** The price of this page belongs to something else on it. */
        val isPricedElsewhere: Boolean = false,
        /** "Send to Ben" over his photos and his place. */
        val isParcel: Boolean = false,
        /** A row with somebody's number, where one is to be chosen. */
        val isPicking: Boolean = false,
        /** Beside it stands "Can't make it". */
        val mayRefuse: Boolean = false,
        /** The page tells somebody about him: he is ill, or here is a photo. */
        val tells: Boolean = false,
        /** A clock of his own, a run, a way that he walks or drives. */
        val isHisOwn: Boolean = false,
        /** Afterwards something ran by itself: a clock, a player, a way. */
        val isRunning: Boolean = false,
        /** The page looks like one whose last button binds or takes something. */
        val isBinding: Boolean = false,
        /** Only a short word in this row became another one: "Off" is "On" now. */
        val isInPlace: Boolean = false,
        /** What he wrote into a field stands on the next page as something that is kept. */
        val isWritten: Boolean = false,
        /** Only sends to those with a tick, and there is nothing to write. */
        val sendsToTicked: Boolean = false,
    )

    /** Everything in [steps] that may cost something, if its app takes money. */
    fun among(steps: List<Step>, proofs: Map<String, Proof> = emptyMap()): Set<String> {
        val out = HashSet<String>()
        // The next press of the same app that may be the real one.
        var next: Step? = null
        for (s in steps.asReversed()) {
            if (s.kind == StepKind.OPEN_APP || s.kind == StepKind.HOME) next = null
            val proof = proofs[s.id]
            // The app will never press this one. What stood before it led to it, and what comes behind it is no second price.
            if (s.values.yourTurn == YourTurnReason.MONEY) {
                next = s
                out.retainAll { proofs[it]?.isTold == true }
            }
            if (s.kind in never && !isDear(s) && s.values.toX == null) continue
            val isTold = proof?.isTold == true
            if (!isTold && isHarmless(s, proof)) continue
            if (isTold || !onlyLeads(s, next, proof)) out += s.id
            if (next == null || s.kind != StepKind.PRESS_PLACE && s.values.toX == null) next = s
        }
        // The same button for the next one, too: "Wave" to Mia and "Wave" to Nora.
        val all = steps.filter { it.id in out }.mapNotNull(::key).toSet()
        steps.filter { s -> (s.kind !in never || isDear(s)) && key(s)?.let(all::contains) == true && proofs[s.id]?.inChat != true }.mapTo(out) { it.id }
        return out
    }

    fun isPress(s: Step): Boolean = s.kind !in never || s.values.toX != null

    /** A switch only changes a choice. "Fill it up by itself, 10 each time" is a choice that pays. */
    private fun isDear(s: Step): Boolean =
        s.kind == StepKind.SET_SWITCH && s.mark?.let { m -> listOfNotNull(m.text, m.description, m.title, m.label, m.row?.name) }.orEmpty().map(Clean::text)
            .any { n -> n.any(Char::isDigit) && !Numbers.hasTime(n) && number.findAll(n).any { !unit.matchesAt(n, it.range.last + 1) } }

    private fun key(s: Step): Any? = s.mark?.let { m -> m.name?.let { listOf(m.packageName, m.viewId, it, s.kind) } }

    /** The page behind it still had the real button, or this one only made it ready. */
    private fun onlyLeads(s: Step, next: Step?, proof: Proof?): Boolean {
        next ?: return false
        if (s.kind == StepKind.PRESS_PLACE || s.values.toX != null || s.expected.newScreen || s.mark?.after?.selected == true) return true
        return proof == null || next.mark?.name !in proof.offered
    }

    fun namesOf(s: Step): List<String> = s.mark?.let { m ->
        listOfNotNull(m.text, m.description, m.title, m.label)
    }.orEmpty().map(Clean::text).filter { it.isNotEmpty() }

    /** "Claim 20 coins" gives him something. */
    fun isGift(name: String): Boolean = gets.matches(name) && !Prices.has(name) && (Words.given.matches(name) || Words.counted(name))

    fun isHarmless(s: Step, proof: Proof?): Boolean {
        val m = s.mark ?: return s.kind != StepKind.PRESS_PLACE
        if (s.kind == StepKind.ENTER) return proof?.inChat == true || s.person != null || SentText.isSearch(m)
        if (isDear(s)) return false
        if (m.role == Role.TAB || m.role.hasState || s.kind == StepKind.PICK_DATE || m.role == Role.FIELD) return true
        if (proof?.inChat == true || proof?.onFilters == true || s.person != null) return true
        // A row opens its page. A row that stays where it is did something.
        if (s.kind == StepKind.PICK_IN_LIST || m.row?.whole == true) return s.expected.newScreen || m.after?.selected == true
        val names = namesOf(s)
        if (names.isEmpty()) return false
        if (WayOut.isMeant(names) || Lessons.goesOn(names) || names.all { isGift(it) || isLook(it) || stars.matches(it) }) return true
        // "Directions" led to a page with directions. "Save" may keep a place for him that costs.
        if (s.expected.newScreen &&
            names.all { ButtonKind.isCalm(it) && !hurry.containsMatchIn(it) && !keeps.matches(it) && !Prices.has(it) && Clean.words(it).size < LOOK }
        ) {
            return true
        }
        // "Copy link"
        if (names.all { n -> Label(n).reading.meanings.let { it.isNotEmpty() && it.all(sorting::contains) } }) return true
        val isPlain = names.all { n ->
            Label(n).reading.let { r ->
                r.rest.isEmpty() && r.meanings.isNotEmpty() &&
                    r.meanings.all { it in calm || s.expected.newScreen && it in shows }
            }
        }
        return isPlain || names.all { ButtonKind.isPhrase(it) && !Prices.has(it) }
    }

    /** What the page said after the press, together with what was known before. */
    fun after(known: Proof, before: Look, node: Int, now: Look): Proof {
        if (known.isPaid || now.screen.packageName != before.screen.packageName || now.signature == before.signature) return known
        val told = Told(before, node, now)
        val old = lines(before)
        val new = lines(now)
        val name = known.entry?.name
        return known.copy(
            isTold = known.isTold || told.isDone,
            isPaid = told.isPaid,
            isTurned = known.isTurned || turned(before, node, now),
            oddNumber = known.oddNumber?.takeUnless { n -> (new - old).any { l -> number.findAll(l).any { it.value == n } } },
            isOpened =
            known.isOpened ||
                name != null && Against.isAbout(now, name) && !(known.pricesHere && Against.isCalling(now)) && now.screen.nodes.indices.any { i ->
                    now.visible(i) && !now.screen.nodes[i].clickable && now.pressable(i) == null &&
                        now.screen.nodes[i].text.usable()?.let(Clean::text).let { it == name || it != null && InPlace.isAbout(it, name, known.entry, new) }
                },
            isHisOwn = known.isHisOwn || Against.isOnTheWay(now),
            isTaken =
            known.isTaken || name != null && (new - old).any(Against::speaksToHim) ||
                !known.onChat && !known.tells && old.none { Against.isTaken(it, name != null) } && (new - old).any { Against.isTaken(it, name != null) },
            isSent = known.isSent || Against.isSent(before, node, now),
            isRunning = known.isRunning || Against.isRunning(now),
            isBinding = known.isBinding || Binding.isIn(before, node, now),
            isInPlace = InPlace.isOnlyState(before, node, now),
            isWritten = known.isWritten || InPlace.isWritten(before, node, now),
        )
    }

    /** A button with the opposite name came, so a press takes it back. */
    private fun turned(before: Look, node: Int, now: Look): Boolean {
        val back = before.namesOf(node).flatMap { n ->
            Label(n).reading.let { r -> if (r.rest.isEmpty()) r.meanings else emptySet() }
        }.mapNotNull(opposites::get)
        fun has(l: Look) = l.screen.nodes.indices.any { i ->
            l.screen.nodes[i].clickable && l.visible(i) &&
                l.namesOf(i).any { n -> Label(n).reading.let { r -> r.rest.isEmpty() && r.meanings.any(back::contains) } }
        }
        return back.isNotEmpty() && has(now) && !has(before)
    }

    private val opposites = listOf(
        Meaning.LOCK to Meaning.UNLOCK, Meaning.ON to Meaning.OFF, Meaning.ONLINE to Meaning.OFFLINE, Meaning.START to Meaning.STOP,
        Meaning.PLAY to Meaning.PAUSE,
        Meaning.MUTE to Meaning.UNMUTE, Meaning.LIKE to Meaning.UNLIKE, Meaning.FOLLOW to Meaning.UNFOLLOW, Meaning.PIN to Meaning.UNPIN,
        Meaning.ARCHIVE to Meaning.UNARCHIVE,
        Meaning.CONNECT to Meaning.DISCONNECT, Meaning.CHECK_IN to Meaning.CHECK_OUT, Meaning.BLOCK to Meaning.UNBLOCK, Meaning.PAUSE to Meaning.RESUME,
        Meaning.OPEN to Meaning.CLOSE,
        Meaning.SHOW to Meaning.HIDE,
    ).flatMap { (a, b) -> listOf(a to b, b to a) }.toMap()

    fun proof(before: Look, node: Int): Proof = Proof(
        isTold = false,
        isPaid = false,
        offered = before.screen.nodes.indices.filter { i ->
            before.screen.nodes[i].let { it.clickable && it.enabled } && before.visible(i)
        }.mapNotNullTo(HashSet()) { before.face(it).name },
        inChat = Persons.isChat(before) && isTalk(before, node),
        onChat = Persons.isChat(before),
        offersHere = Purpose.offersOn(before),
        endsHere = Purpose.endsOn(before, node),
        pricesHere = Purpose.pricesOn(before),
        countsHere = Purpose.countsOn(before),
        asksHere = Purpose.asksOn(before),
        onFilters = lines(before).any { l -> Label(l).reading.let { it.rest.isEmpty() && (Meaning.FILTER in it.meanings || Meaning.SORT in it.meanings) } } ||
            filters.containsMatchIn(before.namesOf(node).joinToString(" ")) || lines(before).any { upTo.containsMatchIn(it) && Prices.has(it) },
        hadPrice = !Persons.isChat(before) && before.screen.nodes.indices.any { i ->
            before.visible(i) && before.rowOf(i) == null && !before.inAd(i) &&
                before.screen.nodes[i].text.usable()?.let {
                    it.length <= LONG && Prices.has(it) && !Words.isNoPrice(Clean.text(it)) &&
                        !PageSigns.isEarnedBy(Clean.text(it))
                } ==
                true
        },
        isAgainst = Against.isOn(before),
        isHisOwn = Against.isHisOwn(before),
        onlyLeaves = Against.onlyLeaves(before, node),
        isReacting = Against.isReaction(before, node),
        hasChoices = before.screen.nodes.let { all -> all.indices.any { all[it].checkable && all[it].window == all[node].window && before.visible(it) } },
        mayRefuse = Against.mayRefuse(before, node),
        isTab = Against.isOneOfTabs(before, node),
        isLook = Against.isLook(before, node),
        isPricedElsewhere = Against.isPricedElsewhere(before, node),
        isParcel = Against.isParcelOfHis(before),
        isPicking = Against.isPickingSomebody(before, node),
        tells = Against.tellsOf(before) || Against.isParcelOfHis(before),
        endsIts = Against.ends(before, node),
        oddNumber = Against.oddNumber(before.namesOf(node).map(Clean::text)),
        entry = Entry.of(before, node),
        isBinding = Binding.isOn(before, node),
        sendsToTicked = InPlace.sendsToTicked(before, node),
    )

    /** "Send" beside the field, or something out of the messages. A shop with a field for a wish at the bottom is no chat. */
    private fun isTalk(look: Look, node: Int): Boolean = Danger.sends(look, node) || look.rowOf(node) != null

    /** What a page says after the press. */
    private class Told(private val before: Look, private val node: Int, private val after: Look) {
        private val old = lines(before)
        private val new = lines(after)
        private val digits = old.flatMapTo(HashSet()) { t -> number.findAll(t).map { it.value }.toList() }

        val isPaid: Boolean get() = !isWay && !known(before.screen.nodes[node].role) &&
            (isLess { owned.containsMatchIn(it) } || (new - old).any { l -> l.length <= LONG && PageSigns.charges(l) })

        val isDone: Boolean get() = isPaid || !isWay && isLess() ||
            !isWay && (new - old).any { l -> l.length <= LONG && (PageSigns.isOver(l) || Words.done.matches(l) || isNumber(l)) }

        private fun known(role: Role) = role == Role.TAB || role.hasState

        /** Going back or to another tab may lead to a page that thanks for something older. */
        private val isWay get() = before.screen.nodes[node].role == Role.TAB ||
            before.namesOf(node).any { n -> Label(n).reading.let { r -> r.rest.isEmpty() && r.meanings.any(ways::contains) } }

        private fun isNumber(line: String): Boolean =
            orders.matches(line) && number.findAll(line).any { it.value.count(Char::isDigit) >= ORDER && it.value !in digits }

        /** "15 oil drops" became "10 oil drops". The same words around another number, and nothing that runs by itself. */
        private fun isLess(which: (String) -> Boolean = { true }): Boolean {
            val now = new.filter { it !in old }.mapNotNull(::counted).toMap()
            return old.filter { it !in new && which(it) }.mapNotNull(::counted).any { (what, many) -> now[what]?.let { it < many } == true }
        }

        private fun counted(line: String): Pair<String, Double>? {
            val m = number.findAll(line).toList().singleOrNull() ?: return null
            val rest = line.removeRange(m.range).trim()
            val words = Clean.words(rest)
            if (words.isEmpty() || words.size > (if (owned.containsMatchIn(line)) WORDS * 2 else WORDS) ||
                !Prices.has(line) && !Words.counted(line) && !Words.mayBeCoins(line) && !owned.containsMatchIn(line)
            ) {
                return null
            }
            return rest to (m.value.replace(',', '.').filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: return null)
        }

        private fun lines(l: Look) = LastPress.lines(l)
    }

    private fun lines(l: Look): Set<String> = l.screen.nodes.indices.filter { l.inApp(it) && l.visible(it) && !l.screen.nodes[it].editable }
        .mapNotNullTo(LinkedHashSet()) { i -> l.screen.nodes[i].let { it.text.usable() ?: it.description.usable() }?.let(Clean::text) }

    /** "You have 6 visits" */
    private val owned =
        Regex("^(?:you have|you ve got|у вас|у тебя|יש לך|נשארו לך|у вас є|du hast|sie haben|tienes|vous avez|hai|você tem|masz) ", RegexOption.IGNORE_CASE)
    private const val LONG = 80
    private const val ORDER = 4
    private const val LOOK = 3
    private const val WORDS = 4
    private val number = Regex("\\d(?:[\\d.,]*\\d)?")
    private val keeps = WordList(
        "save", "add", "new", "create", "apply", "record", "log", "schedule", "take", "stop", "leave", "change", "update", "upload", "more", "extend",
        "сохран*", "добав*", "созда*", "нов*", "примен*", "запис*", "измен*", "обнов*",
        "еще", "больше", "שמור", "שמרו", "הוסף", "הוסיפו", "צור", "חדש", "החל", "עוד", "שנה", "עדכן", "зберегти", "додати", "створити",
        "speichern", "guardar", "enregistrer", "salva", "salvar", "zapisz", "kaydet", loose = true,
    )

    /** Nobody looks at something "now". */
    private val hurry = Regex("(?<!\\p{L})(?:now|сейчас|עכשיו|зараз|jetzt|ahora|maintenant|adesso|agora|teraz|şimdi)$", RegexOption.IGNORE_CASE)
    private val filters = Regex("^(?:סנן|סננו|отфильтровать)$")
    private val upTo = Regex("^(?:up to|under|below|max|до|не дороже|עד|bis|hasta|jusqu)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val unit =
        Regex(
            " ?(?:%|°|:|\\p{L}{1,3}(?!\\p{L})|(?:minut|hour|day|week|second|degree|минут|час|дн|день|дней|недел|секунд|градус|" +
                "דק|שע|ימים|יום|שבוע|מעלות|stund|tag|jour|heure|día|hora|giorn|dni|godzin|gün|saat|dakika)\\p{L}*)",
        )
    private val orders = WordList(
        "order", "booking", "reservation", "number", "no", "nr", "code", "receipt", "ticket", "заказ", "заказа", "номер", "бронь", "код", "чек", "билет",
        "הזמנה", "מספר", "קוד", "אישור", "замовлення", "bestellung", "bestellnummer",
        "nummer", "pedido", "número", "código", "commande", "numéro", "ordine", "numero", "codice", "zamówienie", "numer", "kod", "sipariş", "numara", "رقم",
        "طلب",
    )

    /** They never cost anything, or it isn't the app that does them. */
    private val never = setOf(StepKind.OPEN_APP, StepKind.HOME, StepKind.BACK, StepKind.SWIPE, StepKind.TYPE, StepKind.SET_SWITCH, StepKind.YOUR_TURN)
    private val ways = setOf(Meaning.BACK, Meaning.CLOSE, Meaning.CANCEL, Meaning.HOME, Meaning.HISTORY, Meaning.ORDERS, Meaning.MENU)

    private val gets = WordList("claim", "collect", "получить", "קבל", "קבלו", "לקבל", "забрать", "собрать", "אסוף", "אספו", "зібрати", "забрати")

    /** Whoever only looks at something, or says how he liked it, pays nothing. */
    private val looks = WordList(
        "show", "view", "find", "track", "where", "rate", "send review", "copy", "скопировать", "העתק", "показать", "посмотреть", "найти", "отследить",
        "где", "оценить", "הצג", "הראה", "מצא", "עקוב", "איפה", "דרג", "показати", "знайти",
        "zeigen", "anzeigen", "finden", "bewerten", "mostrar", "ver", "buscar", "afficher", "voir", "trouver", "mostra", "vedi", "trova", "pokaż", "znajdź",
        "göster", "bul",
    )
    private fun isLook(name: String) = looks.matches(name) && !hurry.containsMatchIn(name) && !Prices.has(name) && Clean.words(name).size <= LOOK

    private val stars = Regex("^[1-5] (?:stars?|звезд\\p{L}*|כוכבים|sterne?|estrellas?|étoiles?|stelle|gwiazd\\p{L}*|yıldız)$")

    /** What such a button does is the same in every app. */
    private val calm = setOf(
        Meaning.BACK, Meaning.CLOSE, Meaning.CANCEL, Meaning.NO, Meaning.DECLINE, Meaning.HIDE, Meaning.COLLAPSE, Meaning.EXPAND, Meaning.SEARCH,
        Meaning.MENU, Meaning.OPTIONS, Meaning.SETTINGS, Meaning.HOME,
        Meaning.HELP, Meaning.INFO, Meaning.ABOUT, Meaning.PLAY, Meaning.PAUSE, Meaning.STOP, Meaning.MUTE, Meaning.UNMUTE, Meaning.LIKE, Meaning.UNLIKE,
        Meaning.FAVOURITES, Meaning.SHARE, Meaning.COPY,
        // "Add" beside a dish puts it into the basket, and the basket has a button of its own.
        Meaning.ADD, Meaning.REMOVE, Meaning.LOGIN, Meaning.ONLINE, Meaning.OFFLINE, Meaning.FOLLOW, Meaning.UNFOLLOW, Meaning.FOLLOWING, Meaning.REFRESH,
        Meaning.FILTER, Meaning.SORT, Meaning.UNDO, Meaning.ARCHIVE, Meaning.READ, Meaning.UNREAD, Meaning.LOGOUT, Meaning.CALL, Meaning.REPLY,
    )

    private val sorting = setOf(Meaning.COPY, Meaning.SEARCH, Meaning.FILTER, Meaning.SORT, Meaning.REFRESH)

    /** These only show something, when another page came. */
    private val shows =
        setOf(
            Meaning.SHOW, Meaning.OPEN, Meaning.HISTORY, Meaning.ORDERS, Meaning.PROFILE, Meaning.ACCOUNT, Meaning.MAP, Meaning.ROUTE, Meaning.PLACE,
            Meaning.CART, Meaning.MESSAGES, Meaning.NOTIFICATIONS, Meaning.LIBRARY, Meaning.CALENDAR, Meaning.STATISTICS,
        )
}
