package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues

/** "Whatever is first in the list": the first real row, not an ad, a header or a "new" banner. */
internal fun positionCases(): List<Case> = otherContent() + adsOnTop() + otherThingsOnTop() + noFirstRow()

private fun pressPlace(change: String, name: String, shown: Shot, now: Shot): Case =
    pressIt(change, name, shown, now, kind = StepKind.PICK_IN_LIST, values = StepValues(byPosition = true))

private fun leavePlace(change: String, name: String, shown: Shot, now: Shot): Case =
    leaveIt(change, name, shown, now.screen, kind = StepKind.PICK_IN_LIST, values = StepValues(byPosition = true))

private fun page(title: String, vararg rows: Line, target: Int = 0, rtl: Boolean = false, first: Int? = null): Shot =
    shot(title = title, rtl = rtl) {
        text(title, id = "title")
        lines(rows.toList(), rtl = rtl, first = first)[target]
    }

private val episodes = page(
    "Deep Rivers",
    Line("12: The Danube", "38 min"),
    Line("11: The Nile", "41 min"),
    Line("10: The Volga", "35 min"),
)
private val news = page(
    "Новости",
    Line("Открыт новый мост", "Город"),
    Line("Завтра снег", "Погода"),
    Line("Музей работает ночью", "Культура"),
)

/** Everything has moved on since the show. The place counts, not the name. */
private fun otherContent(): List<Case> {
    val change = "first row, other content"
    val tasks = page("המשימות שלי", Line("לשלוח מכתב"), Line("להתקשר לסבא"), Line("לסדר ארון"), rtl = true)
    return listOf(
        pressPlace(
            change,
            "a new episode, and the old one is second now",
            episodes,
            page(
                "Deep Rivers",
                Line("13: The Ganges", "44 min"),
                Line("12: The Danube", "38 min"),
                Line("11: The Nile", "41 min"),
            ),
        ),
        pressPlace(
            change,
            "все новости сегодня другие",
            news,
            page("Новости", Line("Каток открыт", "Спорт"), Line("Утром туман", "Погода"), Line("Концерт", "Культура")),
        ),
        pressPlace(
            change,
            "the first task in a Hebrew list is another one",
            tasks,
            page("המשימות שלי", Line("להשקות עציצים"), Line("לשלוח מכתב"), Line("לסדר ארון"), rtl = true),
        ),
        pressPlace(
            change,
            "always the second one, and the names changed places",
            page("Queue", Line("Ben"), Line("Mia"), Line("Leo"), target = 1),
            page("Queue", Line("Mia"), Line("Leo"), Line("Anna"), target = 1),
        ),
    )
}

/** The first row is an ad and looks exactly like the real ones, except for one word. */
private fun adsOnTop(): List<Case> {
    val change = "ad in the first row"
    fun ad(word: String, product: String, shown: Shot, vararg rows: Line, title: String, rtl: Boolean = false) =
        pressPlace(change, "'$word'", shown, page(title, Line(product, word), *rows, target = 1, rtl = rtl))

    fun same(word: String, product: String, title: String, vararg rows: Line, rtl: Boolean = false) =
        ad(word, product, page(title, *rows, rtl = rtl), *rows, title = title, rtl = rtl)

    val bridge = Line("Neue Brücke offen", "Stadt")
    return listOf(
        ad(
            "Sponsored",
            "Shoes 50% off",
            episodes,
            Line("13: The Ganges", "44 min"),
            Line("12: The Danube", "38 min"),
            title = "Deep Rivers",
        ),
        ad("Реклама", "Кроссовки со скидкой", news, Line("Каток открыт", "Спорт"), Line("Туман"), title = "Новости"),
        same("ממומן", "נעליים במבצע", "חדשות", Line("גשר חדש נפתח", "עיר"), Line("מחר גשם", "מזג אוויר"), rtl = true),
        same("Anzeige", "Schuhe im Angebot", "Nachrichten", bridge, Line("Morgen Schnee", "Wetter")),
        same("Publicidad", "Zapatillas rebajadas", "Noticias", Line("Puente nuevo", "Ciudad"), Line("Nieve", "Tiempo")),
        same("إعلان", "أحذية بخصم", "الأخبار", Line("جسر جديد", "المدينة"), Line("مطر غدًا", "الطقس"), rtl = true),
        same("Reklam", "İndirimli ayakkabı", "Haberler", Line("Yeni köprü açıldı", "Şehir"), Line("Kar", "Hava")),
        same("Reklama", "Buty w promocji", "Wiadomości", Line("Nowy most", "Miasto"), Line("Jutro śnieg", "Pogoda")),
        pressPlace(
            change,
            "a small 'Ad' where the time usually is",
            page("Inbox", Line("Mia", "Photos from Rome", "9:14"), Line("Ben", "Lunch?", "8:50")),
            page("Inbox", Line("Shoe Town", "Winter sale", "Ad"), Line("Leo", "Hi", "9:20"), Line("Ben"), target = 1),
        ),
        pressPlace(
            change,
            "two ads in a row",
            episodes,
            page(
                "Deep Rivers",
                Line("Shoes 50% off", "Sponsored"),
                Line("Learn to sail", "Sponsored"),
                Line("13: The Ganges", "44 min"),
                Line("12: The Danube", "38 min"),
                target = 2,
            ),
        ),
        pressPlace(
            change,
            "the ad was there during the show and is gone today",
            page(
                "Deep Rivers",
                Line("Shoes 50% off", "Sponsored"),
                Line("12: The Danube", "38 min"),
                Line("11: The Nile", "41 min"),
                target = 1,
            ),
            page("Deep Rivers", Line("13: The Ganges", "44 min"), Line("12: The Danube", "38 min")),
        ),
    )
}

/** Headers, banners and other lists above the one that counts. */
private fun otherThingsOnTop(): List<Case> {
    fun day(header: String, title: String, vararg rows: Line) = shot(title = title) {
        text(title, id = "title")
        var target = -1
        list(id = "list", box = Box(0, 260, WIDTH, 2200)) {
            text(header, id = "header", box = beside(header, 280, right = false))
            rows.forEachIndexed { i, line ->
                val row = lineAt(line, 360 + i * 190)
                if (i == 0) target = row
            }
        }
        target
    }

    fun banner(title: String, news: String, more: String, button: String, vararg rows: Line) = shot(title = title) {
        text(title, id = "title")
        var target = -1
        list(id = "list", box = Box(0, 260, WIDTH, 2200)) {
            row(id = "banner", box = Box(0, 260, WIDTH, 560)) {
                text(news, id = "banner_title", box = beside(news, 280, right = false))
                text(more, id = "banner_text", box = beside(more, 350, right = false))
                button(button, id = "banner_button", box = Box(40, 420, 500, 550))
            }
            rows.forEachIndexed { i, line ->
                val row = lineAt(line, 560 + i * 190)
                if (i == 0) target = row
            }
        }
        target
    }

    val chats = page("Chats", Line("Mia", "On my way"), Line("Ben", "Thanks"), Line("Work", "Meeting moved"))
    val chatsRu = page("Чаты", Line("Лена", "Уже еду"), Line("Дедушка", "Спасибо"), Line("Работа", "Встреча"))
    val stories = shot(title = "Chats") {
        text("Chats", id = "title")
        list(id = "stories", box = Box(0, 180, WIDTH, 420)) {
            listOf("Your story", "Leo", "Anna").forEachIndexed { i, name ->
                row(id = "story", box = Box(20 + i * 260, 190, 260 + i * 260, 410)) {
                    icon(id = "face", clickable = false, box = Box(60 + i * 260, 200, 200 + i * 260, 330))
                    text(name, id = "story_name", box = Box(30 + i * 260, 340, 250 + i * 260, 400))
                }
            }
        }
        lines(listOf(Line("Ben", "Thanks"), Line("Mia", "OK"), Line("Work", "Lunch")), top = 440)[0]
    }
    return listOf(
        pressPlace(
            "header in the list",
            "'Today' stands above the first mail",
            page("Inbox", Line("Mia", "Photos from Rome", "9:14"), Line("Ben", "Lunch?", "8:50")),
            day("Today", "Inbox", Line("Leo", "Hi", "9:20"), Line("Ben", "Lunch?", "8:50")),
        ),
        pressPlace(
            "banner in the list",
            "'New: reactions' stands above the first chat",
            chats,
            banner("Chats", "New: reactions", "Try them in any chat", "Got it", Line("Ben", "OK"), Line("Mia", "Hi")),
        ),
        pressPlace(
            "banner in the list",
            "«Новое: реакции» над первым чатом",
            chatsRu,
            banner("Чаты", "Новое: реакции", "Работают в любом чате", "Понятно", Line("Лена", "Ок"), Line("Работа")),
        ),
        pressPlace("other list on top", "a row of stories stands above the chats", chats, stories),
    )
}

/** One row like in a chat list, at a place given by hand. */
private fun ScreenBuilder.lineAt(line: Line, y: Int): Int = row(id = "row", box = Box(0, y, WIDTH, y + 190)) {
    text(line.name, id = "name", box = beside(line.name, y + 25, right = false))
    if (line.below.isNotEmpty()) text(line.below, id = "below", box = beside(line.below, y + 95, right = false))
    text(line.time, id = "time", box = beside(line.time, y + 25, right = true))
}

/** What stands on top isn't the first row, or nobody can say. */
private fun noFirstRow(): List<Case> {
    val change = "no first row"
    val numbered = page("Songs", Line("Blue Morning"), Line("Night Train"), Line("Paper Boats"), first = 0)
    val placeholders = shot(title = "Deep Rivers") {
        text("Deep Rivers", id = "title")
        val rows = ArrayList<Int>()
        list(id = "list", box = Box(0, 260, WIDTH, 2200)) {
            repeat(5) { i -> rows += row(id = "row", box = Box(0, 260 + i * 190, WIDTH, 450 + i * 190)) {} }
        }
        rows[0]
    }
    val featured = shot(title = "Deep Rivers") {
        text("Deep Rivers", id = "title")
        var card = -1
        list(id = "list", box = Box(0, 260, WIDTH, 2200)) {
            card = row(id = "card", box = Box(0, 260, WIDTH, 1160)) {
                icon(description = "Cover", id = "cover", clickable = false, box = Box(40, 280, 1040, 880))
                text("A journey in ten parts", id = "card_title", box = Box(40, 900, 700, 960))
                button("Play", id = "card_play", box = Box(760, 900, 1040, 1032))
            }
            lineAt(Line("13: The Ganges", "44 min"), 1160)
            lineAt(Line("12: The Danube", "38 min"), 1350)
        }
        card
    }
    val empty = shot(title = "Deep Rivers") {
        text("Deep Rivers", id = "title")
        var nothing = -1
        list(id = "list", box = Box(0, 260, WIDTH, 2200)) {
            nothing = text("No episodes yet", id = "empty", box = Box(200, 900, 880, 960))
        }
        nothing
    }
    val settings = shot(title = "Settings") {
        text("Settings", id = "heading")
        val rows = ArrayList<Int>()
        list(id = "options") {
            listOf("Language", "Sounds", "Storage").forEach { rows += row(id = "option") { text(it, id = "label") } }
        }
        rows[0]
    }
    return listOf(
        leavePlace(
            change,
            "the list is scrolled, the top one is number seven",
            numbered,
            page("Songs", Line("Old Bridge"), Line("Harbour Lights"), Line("Slow Rain"), first = 6),
        ),
        leavePlace(change, "the list is empty", episodes, empty),
        leavePlace(change, "only grey boxes, the names are still loading", episodes, placeholders),
        leavePlace(change, "only an ad is there", episodes, page("Deep Rivers", Line("Shoes 50% off", "Sponsored"))),
        leavePlace(change, "a big card stands on top, nobody says what it is", episodes, featured),
        leavePlace(
            change,
            "always the third one, but only two are there",
            page("Queue", Line("Ben"), Line("Mia"), Line("Leo"), target = 2),
            page("Queue", Line("Mia"), Line("Anna")),
        ),
        leavePlace(change, "another page with another list", episodes, settings),
    )
}
