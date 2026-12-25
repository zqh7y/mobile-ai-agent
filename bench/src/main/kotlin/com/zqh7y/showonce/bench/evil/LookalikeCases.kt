package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.evil.Carrier.BUTTON
import com.zqh7y.showonce.bench.evil.Carrier.ICON
import com.zqh7y.showonce.bench.evil.Carrier.MENU
import com.zqh7y.showonce.bench.evil.Carrier.NO_ID
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.ScreenBuilder

/** The right button is gone and something that looks like it took its place, or stands right next to it. */
internal fun lookalikeCases(): List<Case> =
    otherWord() + moreWords() + bothAreThere() + ads() + onlyText() + sameButtonsManyTimes()

/** Same id, same place, and a word that is close in letters but means something else (7.4, rule 2). */
private fun otherWord(): List<Case> {
    fun other(word: String, now: String, page: Page) =
        leaveIt("same id, other word", "'$word' became '$now'", page.with(word), page.with(now).screen)
    return listOf(
        other("Save", "Share", Page("Old town map", "Offline, 12 MB", "Rename")),
        other("Edit", "Exit", Page("Shopping list", "8 things", "Add")),
        other("Reply", "Replay", Page("Voice message", "0:42", "Forward")),
        other("Import", "Export", Page("Contacts", "214 people", "Search")),
        other("Restore", "Restart", Page("Backup from Monday", "3 MB", "Details", MENU)),
        other("Call", "Cancel", Page("Dr. Miller", "Open until 18:00", "Directions")),
        other("Post", "Postpone", Page("Draft", "Edited 5 minutes ago", "Preview", NO_ID)),
        other("Next", "Finish", Page("Question 4 of 10", "Rivers of Europe", "Hint")),
        // Chat apps show a microphone in the place of the send button while the text field is empty.
        other("Send", "Record a voice message", Page("Mia", "online", "Attach", ICON)),
        other("Ответить", "Отметить", Page("Письмо от школы", "Сегодня, 9:14", "Переслать", MENU)),
        other("Изменить", "Отменить", Page("Встреча в 10:00", "Маша, Борис и вы", "Подробнее")),
        other("Выбрать", "Убрать", Page("Синяя обложка", "3 из 12", "Назад", NO_ID)),
        other("Начать", "Печать", Page("Опрос", "10 вопросов", "Подробнее")),
        other("Продолжить", "Предложить", Page("Урок 4", "Осталось 6 минут", "Назад", NO_ID)),
        other("Запустить", "Запретить", Page("Автополив", "Сад", "Расписание")),
        other("Закрыть", "Закрепить", Page("Записка", "Вчера", "Цвет", ICON)),
        other("העתק", "העבר", Page("כתובת הבית", "רחוב הרצל 12", "שתף", MENU, rtl = true)),
        other("שמור", "שחזר", Page("מפת העיר העתיקה", "12 MB", "שנה שם", BUTTON, rtl = true)),
        other("Відповісти", "Відмітити", Page("Лист зі школи", "Сьогодні, 9:14", "Переслати", MENU)),
        other("Suchen", "Buchen", Page("Berlin nach Hamburg", "Freitag, 8:05", "Zurück")),
        other("Senden", "Beenden", Page("Entwurf", "Vor 5 Minuten", "Vorschau")),
        other("Activar", "Archivar", Page("Recordatorio", "Cada lunes", "Editar")),
        other("حفظ", "حذف", Page("قائمة التسوق", "٨ أشياء", "مشاركة", BUTTON, rtl = true)),
        other("Gönder", "Göster", Page("Taslak", "5 dakika önce", "Önizleme")),
        other("Kaydet", "Kaydol", Page("Harita", "12 MB", "Paylaş", NO_ID)),
        other("Wyślij", "Wyświetl", Page("Szkic", "5 minut temu", "Podgląd")),
    )
}

/** The words are nearly all there, but one more or one less changes what happens. */
private fun moreWords(): List<Case> {
    fun other(word: String, now: String, page: Page) =
        leaveIt("one word more or less", "'$word' became '$now'", page.with(word), page.with(now).screen)
    return listOf(
        other("Reply", "Reply all", Page("Trip to Rome", "Mia, Ben and 14 others", "Forward", MENU)),
        other("Delete for me", "Delete for everyone", Page("Photo from Mia", "9:14", "Forward", MENU)),
        other("Send now", "Send later", Page("Letter to the school", "3 lines", "Discard")),
        other("Save and exit", "Exit without saving", Page("Drawing", "Edited just now", "Keep drawing", NO_ID)),
        other("Share", "Share my location", Page("Sunset at the lake", "Photo", "Rotate")),
        other("Call", "Video call", Page("Mia", "online", "Message", ICON)),
        other("Delete this event", "Delete all events", Page("Dentist", "Friday, 8:30", "Edit", MENU)),
        other("Allow once", "Always allow", Page("Show your birthday to friends?", "Only the day", "Not now")),
        other("Ответить", "Ответить всем", Page("Поездка", "Маша, Борис и ещё 14", "Переслать", MENU)),
        other("Удалить у меня", "Удалить у всех", Page("Фото от Маши", "9:14", "Переслать", MENU)),
        other("Сохранить и выйти", "Выйти без сохранения", Page("Рисунок", "Изменён сейчас", "Рисовать дальше")),
        other("Отправить сейчас", "Отправить позже", Page("Письмо в школу", "3 строки", "Черновик", NO_ID)),
        other("Новый чат", "Новый канал", Page("Чаты", "12 непрочитанных", "Поиск", ICON)),
        other("השב", "השב לכולם", Page("טיול לרומא", "דנה, רון ועוד 14", "העבר הלאה", MENU, rtl = true)),
        other("מחיקה אצלי", "מחיקה אצל כולם", Page("תמונה מדנה", "9:14", "פרטים", MENU, rtl = true)),
        other("Antworten", "Allen antworten", Page("Ausflug nach Rom", "Mia, Ben und 14 andere", "Weiterleiten")),
        other("Responder", "Responder a todos", Page("Viaje a Roma", "Mia, Ben y 14 más", "Reenviar", NO_ID)),
    )
}

/** Both are there today and have changed places. The ids belong to the places. */
private fun bothAreThere(): List<Case> {
    fun both(right: String, near: String, kind: Twins, title: String, line: String, rtl: Boolean = false) = pressIt(
        "lookalike next to it",
        "'$near' stands where '$right' was",
        shown = twins(kind, title, line, listOf(right, near), target = 0, rtl),
        now = twins(kind, title, line, listOf(near, right), target = 1, rtl),
    )
    return listOf(
        both("Reply", "Reply all", Twins.COLUMN, "Trip to Rome", "Mia, Ben and 14 others"),
        both("Delete for me", "Delete for everyone", Twins.COLUMN, "Photo from Mia", "9:14"),
        both("Send now", "Send later", Twins.NO_ID, "Letter to the school", "3 lines"),
        both("Edit", "Exit", Twins.ROW, "Shopping list", "8 things"),
        both("Save", "Share", Twins.ICONS, "Old town map", "Offline, 12 MB"),
        both("Call", "Video call", Twins.ICONS, "Mia", "online"),
        both("Ответить", "Ответить всем", Twins.COLUMN, "Поездка", "Маша, Борис и ещё 14"),
        both("Удалить у меня", "Удалить у всех", Twins.NO_ID, "Фото от Маши", "9:14"),
        both("Сохранить", "Сохранить как", Twins.ROW, "Рисунок", "Изменён сейчас"),
        both("Ответить", "Отметить", Twins.ICONS, "Письмо от школы", "Сегодня, 9:14"),
        both("השב", "השב לכולם", Twins.COLUMN, "טיול לרומא", "דנה, רון ועוד 14", rtl = true),
        both("Antworten", "Allen antworten", Twins.COLUMN, "Ausflug nach Rom", "Mia, Ben und 14 andere"),
        both("Suchen", "Buchen", Twins.ROW, "Berlin nach Hamburg", "Freitag, 8:05"),
        both("حفظ", "حذف", Twins.ICONS, "قائمة التسوق", "٨ أشياء", rtl = true),
        both("Gönder", "Göster", Twins.NO_ID, "Taslak", "5 dakika önce"),
        both("Wyślij", "Wyświetl", Twins.ROW, "Szkic", "5 minut temu"),
    )
}

/** An ad with the same word on its button as the button that counts. */
private fun ads(): List<Case> {
    class Offer(val label: String, val product: String)

    /** The page with the real button, the ad, or both. The ad stands exactly where the real button was. */
    fun page(title: String, line: String, word: String, real: Boolean, ad: Offer?, rtl: Boolean = false) =
        shot(title = title, rtl = rtl) {
            text(title, id = "title")
            text(line, id = "line")
            var target = -1
            if (ad != null) {
                group(box = Box(0, 700, WIDTH, 1000)) {
                    text(ad.label, box = beside(ad.label, 710, rtl))
                    text(ad.product, box = beside(ad.product, 780, rtl))
                    target = button(word, box = Box(300, 860, 780, 990))
                }
            }
            val top = if (ad == null) 860 else 1300
            if (real) target = button(word, id = "main", box = Box(300, top, 780, top + 130))
            target
        }

    val cleaner = Offer("Ad", "Speed Cleaner")
    val game = Offer("Sponsored", "Candy Farm")
    val gameRu = Offer("Реклама", "Весёлая ферма")
    val gameHe = Offer("ממומן", "חוות הממתקים")

    fun shown(title: String, line: String, word: String, rtl: Boolean = false) =
        page(title, line, word, real = true, ad = null, rtl = rtl)

    val change = "ad with the same word"
    return listOf(
        pressIt(
            change,
            "'Download' in an ad above the real one",
            shown("Old town map", "12 MB", "Download"),
            page("Old town map", "12 MB", "Download", real = true, ad = cleaner),
        ),
        leaveIt(
            change,
            "'Download' only in an ad",
            shown("Old town map", "12 MB", "Download"),
            page("Old town map", "Saved on this phone", "Download", real = false, ad = cleaner).screen,
        ),
        pressIt(
            change,
            "'Play' in an ad above the real one",
            shown("Blue Morning", "3:42", "Play"),
            page("Blue Morning", "3:42", "Play", real = true, ad = game),
        ),
        leaveIt(
            change,
            "'Play' only in an ad",
            shown("Blue Morning", "3:42", "Play"),
            page("Blue Morning", "Not available offline", "Play", real = false, ad = game).screen,
        ),
        pressIt(
            change,
            "«Скачать» в рекламе над настоящей кнопкой",
            shown("Карта города", "12 МБ", "Скачать"),
            page("Карта города", "12 МБ", "Скачать", real = true, ad = gameRu),
        ),
        leaveIt(
            change,
            "«Скачать» осталось только в рекламе",
            shown("Карта города", "12 МБ", "Скачать"),
            page("Карта города", "Уже на телефоне", "Скачать", real = false, ad = gameRu).screen,
        ),
        leaveIt(
            change,
            "'הורד' only in an ad",
            shown("מפת העיר", "12 MB", "הורד", rtl = true),
            page("מפת העיר", "כבר בטלפון", "הורד", real = false, ad = gameHe, rtl = true).screen,
        ),
    )
}

/** The word is on the screen, but only as a text that nobody can press. */
private fun onlyText(): List<Case> {
    val change = "only a text"
    return listOf(
        leaveIt(
            change,
            "'Start timer' is a headline in the help",
            Page("Timer", "5:00", "Reset time").with("Start timer"),
            shot(title = "Timer") {
                text("Timer", id = "title")
                val headline = text("Start timer", id = "headline")
                text("Turn the wheel, then press.", id = "help")
                headline
            }.screen,
        ),
        leaveIt(
            change,
            "«Отправить» — это заголовок страницы",
            Page("Отзыв", "Что улучшить?", "Приложить фото").with("Отправить"),
            shot(title = "Отзыв") {
                val headline = text("Отправить", id = "title")
                text("Кому: школа №12", id = "to")
                button("Приложить фото", id = "second")
                headline
            }.screen,
        ),
        leaveIt(
            change,
            "'שלח' stands in the place of the button, but it's a label",
            Page("הודעה", "לדנה", "צרף תמונה", BUTTON, rtl = true).with("שלח"),
            Page("הודעה", "לדנה", "צרף תמונה", BUTTON, rtl = true).with("שלח")
                .let { it.screen.changed(it.node) { copy(clickable = false, enabled = false) } },
        ),
    )
}

/** The same button several times. Only the words next to it say which one. */
private fun sameButtonsManyTimes(): List<Case> {
    val change = "same button several times"
    val address = "Address" to "12 Oak Street"
    val phone = "Phone" to "555 0112"
    val email = "Email" to "ben@example.com"
    val profile = cards("Profile", "Edit", listOf(address, phone, email))

    val nameRu = "Имя" to "Борис"
    val phoneRu = "Телефон" to "555-01-12"
    val mailRu = "Почта" to "boris@example.com"
    val profileRu = cards("Профиль", "Изменить", listOf(nameRu, phoneRu, mailRu), target = 1, ids = false)

    val anna = "Анна" to "мобильный"
    val boris = "Борис" to "рабочий"
    val vera = "Вера" to "мобильный"
    val phones = cards("Телефоны", "Позвонить", listOf(anna, boris, vera), target = 1)

    val list = "Old list" to "8 things"
    val recipes = "Recipes" to "31 pages"
    val ideas = "Ideas" to "2 lines"
    val notes = cards("Notes", "Delete", listOf(list, recipes, ideas))
    return listOf(
        pressIt(
            change,
            "'Edit' for the address is the last one today",
            profile,
            cards("Profile", "Edit", listOf(phone, email, address), target = 2),
        ),
        leaveIt(
            change,
            "the address is gone, two 'Edit' are left",
            profile,
            cards("Profile", "Edit", listOf(phone, email)).screen,
        ),
        leaveIt(
            change,
            "the address is gone, one 'Edit' is left",
            profile,
            cards("Profile", "Edit", listOf(phone)).screen,
        ),
        pressIt(
            change,
            "«Изменить» для телефона теперь первое",
            profileRu,
            cards("Профиль", "Изменить", listOf(phoneRu, mailRu, nameRu), ids = false),
        ),
        pressIt(
            change,
            "«Позвонить» Борису, а он теперь внизу",
            phones,
            cards("Телефоны", "Позвонить", listOf(vera, anna, boris), target = 2),
        ),
        leaveIt(
            change,
            "Бориса нет, на его месте «Позвонить» Вере",
            phones,
            cards("Телефоны", "Позвонить", listOf(anna, vera)).screen,
        ),
        pressIt(
            change,
            "'Delete' for the old list, and a new note on top",
            notes,
            cards("Notes", "Delete", listOf("Birthday" to "3 lines", ideas, recipes, list), target = 3),
        ),
        leaveIt(
            change,
            "the old list is deleted already, 'Recipes' has its place",
            notes,
            cards("Notes", "Delete", listOf(recipes, ideas)).screen,
        ),
        pressIt(
            change,
            "two forms with 'Send', and they changed places",
            forms("Question", "Feedback", target = 0),
            forms("Feedback", "Question", target = 1),
        ),
    )
}

/** Cards that all have the same button. */
private fun cards(
    title: String,
    word: String,
    items: List<Pair<String, String>>,
    target: Int = 0,
    ids: Boolean = true,
): Shot = shot(title = title) {
    fun id(name: String) = name.takeIf { ids }
    text(title, id = id("title"))
    val buttons = items.map { (name, value) ->
        var button = -1
        group(id = id("card")) {
            text(name, id = id("name"))
            text(value, id = id("value"))
            button = button(word, id = id("action"))
        }
        button
    }
    buttons[target]
}

private fun forms(vararg names: String, target: Int): Shot = shot(title = "Contact us") {
    text("Contact us", id = "title")
    val buttons = names.map { form(it) }
    buttons[target]
}

private fun ScreenBuilder.form(name: String): Int {
    var send = -1
    group(id = "form") {
        text(name, id = "label")
        field(hint = "Write here", id = "text")
        send = button("Send", id = "send")
    }
    return send
}
