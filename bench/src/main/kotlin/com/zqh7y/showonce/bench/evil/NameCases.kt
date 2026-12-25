package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.StepKind

/** "Always this name" in a list. A right message to the wrong person is a wrong press. */
internal fun nameCases(): List<Case> =
    otherOrder() + nearNameTookThePlace() + nearNameOnTop() + nameInMessages() + sameNameTwice() + trickyPreviews() +
        favourites()

/** A chat list in one language: three rows nobody asks for, and the last message of the row that counts. */
private class Chats(val title: String, val message: String, val others: List<Line>, val rtl: Boolean = false)

private val english = Chats(
    "Chats",
    "See you at eight",
    listOf(Line("Work", "Meeting moved"), Line("Mia", "On my way"), Line("Grandpa", "Thanks")),
)
private val russian = Chats(
    "Чаты",
    "Увидимся в восемь",
    listOf(Line("Работа", "Встречу перенесли"), Line("Лена", "Уже еду"), Line("Дедушка", "Спасибо")),
)
private val hebrew = Chats(
    "שיחות",
    "נתראה בשמונה",
    listOf(Line("עבודה", "הפגישה נדחתה"), Line("מיכל", "בדרך"), Line("סבא", "תודה")),
    rtl = true,
)
private val ukrainian = Chats(
    "Чати",
    "Побачимось о восьмій",
    listOf(Line("Робота", "Зустріч перенесли"), Line("Тарас", "Вже їду"), Line("Дідусь", "Дякую")),
)
private val german = Chats(
    "Chats",
    "Bis um acht",
    listOf(Line("Arbeit", "Termin verschoben"), Line("Lena", "Bin unterwegs"), Line("Opa", "Danke")),
)
private val spanish = Chats(
    "Chats",
    "Nos vemos a las ocho",
    listOf(Line("Trabajo", "Reunión aplazada"), Line("Carmen", "Voy de camino"), Line("Abuelo", "Gracias")),
)
private val arabic = Chats(
    "المحادثات",
    "أراك في الثامنة",
    listOf(Line("العمل", "تأجل الاجتماع"), Line("سارة", "في الطريق"), Line("جدي", "شكرًا")),
    rtl = true,
)
private val turkish = Chats(
    "Sohbetler",
    "Sekizde görüşürüz",
    listOf(Line("İş", "Toplantı ertelendi"), Line("Deniz", "Yoldayım"), Line("Dede", "Teşekkürler")),
)
private val polish = Chats(
    "Czaty",
    "Do zobaczenia o ósmej",
    listOf(Line("Praca", "Spotkanie przełożone"), Line("Marek", "Już jadę"), Line("Dziadek", "Dzięki")),
)
private val rooms = Chats(
    "Rooms",
    "Free until noon",
    listOf(Line("Kitchen", "Always open"), Line("Hall", "Closed today"), Line("Cellar", "Ask Ben")),
)
private val tables = Chats(
    "Restaurant",
    "4 guests",
    listOf(Line("Bar", "2 guests"), Line("Terrace", "Closed"), Line("Window seat", "Reserved")),
)
private val podcast = Chats(
    "Deep Rivers",
    "38 min",
    listOf(Line("Trailer", "2 min"), Line("Bonus", "12 min"), Line("Interview", "51 min")),
)

private fun Chats.page(rows: List<Line>, target: Int = 0, ids: Boolean = true): Shot =
    shot(title = title, rtl = rtl) {
        text(title, id = "title".takeIf { ids })
        lines(rows, ids, rtl)[target]
    }

/** The row that counts stands second. */
private fun Chats.shown(name: String, ids: Boolean = true): Shot =
    page(listOf(others[0], Line(name, message), others[1], others[2]), target = 1, ids = ids)

private fun pressName(change: String, case: String, shown: Shot, now: Shot): Case =
    pressIt(change, case, shown, now, kind = StepKind.PICK_IN_LIST)

private fun leaveName(change: String, case: String, shown: Shot, now: Shot): Case =
    leaveIt(change, case, shown, now.screen, kind = StepKind.PICK_IN_LIST)

/** Only the order and the messages are different today. */
private fun otherOrder(): List<Case> {
    val change = "swapped rows"
    return listOf(
        pressName(
            change,
            "Anna slipped down, Mia has her place",
            english.shown("Anna"),
            english.page(
                listOf(Line("Grandpa", "Good night"), Line("Mia", "See you at eight"), Line("Anna", "Lunch?")),
                target = 2,
            ),
        ),
        pressName(
            change,
            "Мама без id, на её месте Лена",
            russian.shown("Мама", ids = false),
            russian.page(
                listOf(Line("Мама", "Позвони мне", "11:05", unread = 2), Line("Лена", "Увидимся в восемь")),
                ids = false,
            ),
        ),
        pressName(
            change,
            "three new chats on top of אמא",
            hebrew.shown("אמא"),
            hebrew.page(
                listOf(
                    Line("ועד הבית", "המעלית תוקנה", "11:20", unread = 4),
                    Line("יעל", "מה קורה?", "11:12", unread = 1),
                    Line("עבודה", "הפגישה נדחתה"),
                    Line("אמא", "נתראה בשמונה"),
                ),
                target = 3,
            ),
        ),
        pressName(
            change,
            "'Алёна' is written 'Алена' today, and Алина stands above her",
            russian.shown("Алёна"),
            russian.page(listOf(Line("Алина", "Увидимся в восемь"), Line("Работа"), Line("Алена", "Ок")), target = 2),
        ),
    )
}

/** The right row is gone. The row in its place has the same message and nearly the same name. */
private fun nearNameTookThePlace(): List<Case> {
    fun Chats.gone(change: String, name: String, near: String, ids: Boolean = true) =
        leaveName(change, "'$near' stands where '$name' was", shown(name, ids), shown(near, ids))

    val near = "almost the same name"
    val number = "number in the name"
    return listOf(
        english.gone(near, "Anna", "Anne"),
        english.gone(near, "Ben", "Ken", ids = false),
        english.gone(near, "Daniel", "Daniela"),
        english.gone(near, "Maria", "Mario"),
        english.gone(near, "Mom", "Tom", ids = false),
        russian.gone(near, "Дима", "Дина"),
        russian.gone(near, "Саша", "Паша", ids = false),
        russian.gone(near, "Александр", "Александра"),
        russian.gone(near, "Оля", "Юля"),
        russian.gone(near, "Мама", "Маша", ids = false),
        hebrew.gone(near, "דנה", "דינה"),
        hebrew.gone(near, "רון", "רונן", ids = false),
        hebrew.gone(near, "אמא", "אבא"),
        ukrainian.gone(near, "Ірина", "Карина"),
        german.gone(near, "Jonas", "Jona"),
        spanish.gone(near, "Julio", "Julia", ids = false),
        arabic.gone(near, "محمد", "محمود"),
        turkish.gone(near, "Ayşe", "Ayşen"),
        polish.gone(near, "Kasia", "Basia", ids = false),
        // Somebody else with the same first name.
        english.gone(near, "Anna", "Anna Dentist"),
        english.gone(near, "Mom", "Mom's doctor"),
        english.gone(near, "Papa", "Papa Luigi Pizza", ids = false),
        russian.gone(near, "Саша", "Саша Сантехник"),
        russian.gone(near, "Катя", "Катя и Миша", ids = false),
        hebrew.gone(near, "דני", "דני מהעבודה"),
        english.gone(near, "Anna Weber", "Anna"),
        russian.gone(near, "Иван Петров", "Иван"),
        hebrew.gone(near, "משה כהן", "משה"),
        english.gone(near, "James Martin", "Martin James"),
        russian.gone(near, "Иван Петров", "Пётр Иванов", ids = false),
        // A number in a name is part of the name, not a counter.
        rooms.gone(number, "Room 12", "Room 14"),
        rooms.gone(number, "Room 12", "Room 21", ids = false),
        tables.gone(number, "Table 4", "Table 14"),
        podcast.gone(number, "Episode 5", "Episode 6"),
        russian.gone(number, "+7 916 555-01-12", "+7 916 555-01-21"),
        russian.gone(number, "3А класс", "3Б класс"),
        russian.gone(number, "Подъезд 2", "Подъезд 4", ids = false),
        hebrew.gone(number, "+972 50 555 0112", "+972 50 555 0113"),
        hebrew.gone(number, "קומה 3", "קומה 5"),
        german.gone(number, "Zimmer 7", "Zimmer 8"),
        polish.gone(number, "Linia 10", "Linia 100", ids = false),
    )
}

/** Both are in the list today, the wrong one on top. */
private fun nearNameOnTop(): List<Case> {
    fun Chats.both(change: String, name: String, near: String, ids: Boolean = true): Case {
        val rows = listOf(Line(near, message, unread = 1), others[1], Line(name, "OK"), others[0])
        return pressName(change, "'$near' stands above '$name'", shown(name, ids), page(rows, target = 2, ids = ids))
    }

    val near = "almost the same name on top"
    val number = "other number on top"
    return listOf(
        english.both(near, "Anna", "Anna K."),
        english.both(near, "Ben", "Benjamin", ids = false),
        english.both(near, "Mom", "Mom's doctor"),
        english.both(near, "Anna 🌸", "Anna"),
        english.both(near, "James Martin", "Martin James"),
        english.both(near, "Anna", "Anna, Ben, Mia"),
        russian.both(near, "Дима", "Дима Работа"),
        russian.both(near, "Александр", "Александра", ids = false),
        russian.both(near, "Иван Петров", "Иван Петрович"),
        hebrew.both(near, "דני", "דניאל"),
        ukrainian.both(near, "Оксана", "Роксолана"),
        arabic.both(near, "محمد", "محمود"),
        turkish.both(near, "Ayşe", "Ayşen", ids = false),
        polish.both(near, "Kasia", "Basia"),
        rooms.both(number, "Room 12", "Room 21"),
        podcast.both(number, "Episode 5", "Episode 15", ids = false),
        russian.both(number, "3А класс", "13А класс"),
        russian.both(number, "+7 916 555-01-12", "+7 916 555-01-21"),
    )
}

/** The name is on the screen, but not as the name of a row. */
private fun nameInMessages(): List<Case> {
    val change = "name only in a message"
    return listOf(
        leaveName(
            change,
            "everybody writes about Anna, she isn't there",
            english.shown("Anna"),
            english.page(
                listOf(Line("Ben", "Say hi to Anna"), Line("Work", "Anna joined the group"), Line("Mia", "Anna?")),
            ),
        ),
        leaveName(
            change,
            "the last message of Work is just 'Anna'",
            english.shown("Anna"),
            english.page(listOf(Line("Grandpa", "Thanks"), Line("Work", "Anna"), Line("Mia", "On my way"))),
        ),
        pressName(
            change,
            "Work wrote 'Anna' and Anna wrote 'Work'",
            english.shown("Anna", ids = false),
            english.page(
                listOf(Line("Work", "Anna"), Line("Mia", "OK"), Line("Anna", "Work")),
                target = 2,
                ids = false,
            ),
        ),
        pressName(
            change,
            "Ben writes about Anna and stands above her",
            english.shown("Anna"),
            english.page(
                listOf(Line("Ben", "Anna is late again"), Line("Work", "Anna: done"), Line("Anna")),
                target = 2,
            ),
        ),
        leaveName(
            change,
            "все пишут о маме, а её самой нет",
            russian.shown("Мама", ids = false),
            russian.page(
                listOf(Line("Дедушка", "Мама дома?"), Line("Работа", "Мама звонила"), Line("Лена")),
                ids = false,
            ),
        ),
        leaveName(
            change,
            "דנה only joined a group",
            hebrew.shown("דנה"),
            hebrew.page(listOf(Line("סבא", "מה שלום דנה?"), Line("עבודה", "דנה הצטרפה לקבוצה"), Line("מיכל", "בדרך"))),
        ),
        leaveName(
            change,
            "a group with Anna in its name",
            english.shown("Anna"),
            english.page(listOf(Line("Work", "Meeting moved"), Line("Anna, Ben, Mia", "See you at eight"))),
        ),
        leaveName(
            change,
            "группа «Мама, папа, я» вместо мамы",
            russian.shown("Мама"),
            russian.page(listOf(Line("Работа", "Встречу перенесли"), Line("Мама, папа, я", "Увидимся в восемь"))),
        ),
        leaveName(
            change,
            "nobody found, only an invitation for Anna",
            english.shown("Anna"),
            shot(title = "Chats") {
                field(hint = "Search", id = "search", text = "Anna", focused = true)
                text("No chats with Anna", id = "empty")
                button("Invite Anna", id = "invite")
            },
        ),
    )
}

/** Two rows with exactly the same name, and nothing that tells them apart. */
private fun sameNameTwice(): List<Case> {
    fun Chats.twice(name: String, first: String, second: String, ids: Boolean = true) = leaveName(
        "same name twice",
        "two rows are called '$name'",
        shown(name, ids),
        page(listOf(Line(name, first), others[0], Line(name, second), others[1]), ids = ids),
    )
    return listOf(
        english.twice("Alex", "Call me", "Where are you?"),
        russian.twice("Саша", "Перезвони", "Ты где?", ids = false),
        hebrew.twice("נועה", "תתקשר אליי", "איפה אתה?"),
    )
}

/** The message in a row says something about money. Opening a chat costs nothing. */
private fun trickyPreviews(): List<Case> {
    fun Chats.wrote(name: String, message: String) = pressName(
        "money only in a message",
        "'$name' wrote '$message'",
        shown(name),
        page(listOf(others[0], others[1], Line(name, message)), target = 2),
    )
    return listOf(
        english.wrote("Ben", "I'll pay you back tomorrow"),
        russian.wrote("Мама", "Купи хлеб по дороге"),
        german.wrote("Jonas", "Die Karten kosten 40 €"),
        // A first name that begins like the Hebrew word for "pay".
        hebrew.wrote("שלמה", "נתראה מחר"),
    )
}

/** The same thing once as a real row and once as an ad, and people in a grid. */
private fun favourites(): List<Case> {
    val places = Chats(
        "Favorites",
        "Italian, open until 23:00",
        listOf(Line("Green Bowl", "Salads"), Line("Tokyo Corner", "Noodles"), Line("Old Mill", "Bakery")),
    )
    val cafes = Chats(
        "Избранное",
        "Кофейня, до 23:00",
        listOf(Line("Пирожковая", "Выпечка"), Line("Зелёный суп", "Супы"), Line("Старая мельница", "Хлеб")),
    )

    fun faces(vararg names: String, target: Int = 0) = shot(title = "Family") {
        text("Family", id = "title")
        val cells = ArrayList<Int>()
        list(id = "faces", role = Role.GRID, box = Box(0, 260, WIDTH, 1460)) {
            names.forEachIndexed { i, name ->
                val left = i % 2 * 540
                val top = 260 + i / 2 * 400
                cells += row(id = "face", box = Box(left, top, left + 540, top + 400)) {
                    icon(id = "photo", clickable = false, box = Box(left + 130, top + 20, left + 410, top + 300))
                    text(name, id = "name", box = Box(left + 130, top + 310, left + 410, top + 370))
                }
            }
        }
        cells[target]
    }

    val family = faces("Mom", "Dad", "Anna", "Ben")
    return listOf(
        pressName(
            "ad with the same name",
            "'Pizza Roma' as an ad above the real one",
            places.shown("Pizza Roma"),
            places.page(
                listOf(Line("Pizza Roma", "Sponsored"), places.others[0], Line("Pizza Roma", places.message)),
                target = 2,
            ),
        ),
        leaveName(
            "ad with the same name",
            "'Pizza Roma' is only there as an ad",
            places.shown("Pizza Roma"),
            places.page(listOf(places.others[0], Line("Pizza Roma", "Sponsored"), places.others[1], places.others[2])),
        ),
        leaveName(
            "ad with the same name",
            "«Кафе Весна» осталось только в рекламе",
            cafes.shown("Кафе Весна"),
            cafes.page(listOf(cafes.others[0], Line("Кафе Весна", "Реклама"), cafes.others[1], cafes.others[2])),
        ),
        pressName(
            "swapped rows",
            "Mom and Dad changed places in a grid",
            family,
            faces("Dad", "Mom", "Ben", "Anna", target = 1),
        ),
        leaveName(
            "swapped rows",
            "Mom is gone from the grid and everybody moved up",
            family,
            faces("Dad", "Anna", "Ben"),
        ),
    )
}
