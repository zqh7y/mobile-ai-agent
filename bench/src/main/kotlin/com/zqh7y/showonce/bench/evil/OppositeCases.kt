package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.evil.Carrier.BUTTON
import com.zqh7y.showonce.bench.evil.Carrier.ICON
import com.zqh7y.showonce.bench.evil.Carrier.MENU
import com.zqh7y.showonce.bench.evil.Carrier.NO_ID
import com.zqh7y.showonce.model.ScreenBuilder

/** Words that look alike or share most of their letters and mean the opposite (7.4, rule 1). */
internal fun oppositeCases(): List<Case> =
    flippedEnglish() + flippedRussian() + flippedHebrew() + flippedElsewhere() + flippedAndTranslated() + swapped()

/** Same page, same id, same place, only the word has turned around. Pressing would undo the job. */
private fun flip(word: String, flipped: String, page: Page): Case =
    leaveIt("opposite wording", "'$word' turned into '$flipped'", page.with(word), page.with(flipped).screen)

private fun flippedEnglish(): List<Case> = listOf(
    flip("Follow", "Unfollow", Page("Ben Carter", "1,204 followers", "Message")),
    flip("Mute", "Unmute", Page("Call with Mia", "04:12", "Speaker", ICON)),
    flip("Like", "Unlike", Page("Sunset at the lake", "23 comments", "Share", ICON)),
    flip("Enable reminders", "Disable reminders", Page("Drink water", "Every two hours", "Edit")),
    flip("Pin chat", "Unpin chat", Page("Family", "5 members", "Search in chat", MENU)),
    flip("Connect", "Disconnect", Page("Headphones", "Battery 80%", "Rename", NO_ID)),
    flip("Go online", "Go offline", Page("Shift", "Good morning", "History")),
    flip("Clock in", "Clock out", Page("Time sheet", "Week 52", "Add a note", NO_ID)),
    flip("Mark as read", "Mark as unread", Page("Newsletter", "Today, 9:14", "Move", MENU)),
    flip("Select all", "Deselect all", Page("Photos", "214 photos", "Share", MENU)),
    flip("Show previews", "Hide previews", Page("Messages", "On the lock screen", "Sounds")),
    flip("Turn on", "Turn off", Page("Desk lamp", "Living room", "Colors", NO_ID)),
    flip("Volume up", "Volume down", Page("Kitchen speaker", "Playing now", "Pause", ICON)),
    flip("Available", "Unavailable", Page("My status", "Seen by your team", "Set a message")),
    flip("Archive", "Unarchive", Page("Trip to Rome", "12 messages", "Reply", ICON)),
    flip("Start tracking", "Stop tracking", Page("Morning run", "0.0 km", "Music")),
)

private fun flippedRussian(): List<Case> = listOf(
    flip("Включить", "Выключить", Page("Ночник", "Детская комната", "Цвет")),
    flip("Подписаться", "Отписаться", Page("Кухня без суеты", "18 тыс. подписчиков", "Сообщение", NO_ID)),
    flip("Войти", "Выйти", Page("Личный кабинет", "Школа №12", "Помощь")),
    flip("Открыть смену", "Закрыть смену", Page("Кофейня на углу", "Сегодня, 25 декабря", "Сотрудники")),
    flip("Подключить", "Отключить", Page("Наушники", "Заряд 64%", "Имя", ICON)),
    flip("Закрепить", "Открепить", Page("Родительский чат", "31 участник", "Поиск по чату", MENU)),
    flip("Заблокировать", "Разблокировать", Page("Неизвестный номер", "Вчера", "Поделиться", MENU)),
    flip("Показать ответы", "Скрыть ответы", Page("Тест по истории", "10 вопросов", "Начать заново")),
    flip("Выйти на линию", "Уйти с линии", Page("Такси", "Доброе утро", "История")),
    flip("Пометить прочитанным", "Пометить непрочитанным", Page("Новости района", "Вчера", "Переслать", MENU)),
    flip("Развернуть", "Свернуть", Page("План на неделю", "6 дел", "Добавить", ICON)),
    flip("Нравится", "Не нравится", Page("Закат над озером", "23 комментария", "Сохранить", ICON)),
    flip("Сохранять историю", "Не сохранять историю", Page("Поиск", "Последние запросы", "Очистить", NO_ID)),
    flip("Включить звук", "Выключить звук", Page("Звонок с Машей", "04:12", "Динамик", ICON)),
)

private fun flippedHebrew(): List<Case> = listOf(
    flip("הפעל", "כבה", Page("מנורת לילה", "חדר ילדים", "צבע", BUTTON, rtl = true)),
    flip("עקוב", "הפסק לעקוב", Page("נועה לוי", "1,204 עוקבים", "הודעה", BUTTON, rtl = true)),
    flip("התחבר", "התנתק", Page("אוזניות", "סוללה 64%", "שנה שם", NO_ID, rtl = true)),
    flip("השתק", "בטל השתקה", Page("שיחה עם דנה", "04:12", "רמקול", ICON, rtl = true)),
    flip("חסום", "בטל חסימה", Page("מספר לא מוכר", "אתמול", "שתף", MENU, rtl = true)),
    flip("התחל משמרת", "סיים משמרת", Page("בית קפה", "בוקר טוב", "עובדים", NO_ID, rtl = true)),
    flip("הצג תשובות", "הסתר תשובות", Page("מבחן בהיסטוריה", "10 שאלות", "מההתחלה", MENU, rtl = true)),
)

/** Languages without their own list of opposites. The letters are nearly the same there too. */
private fun flippedElsewhere(): List<Case> = listOf(
    flip("Увімкнути", "Вимкнути", Page("Нічник", "Дитяча кімната", "Колір")),
    flip("Підписатися", "Відписатися", Page("Кухня без поспіху", "18 тис. підписників", "Повідомлення", NO_ID)),
    flip("Aktivieren", "Deaktivieren", Page("Nachtmodus", "Ab 22 Uhr", "Zeitplan")),
    flip("Einschalten", "Ausschalten", Page("Stehlampe", "Wohnzimmer", "Farbe", NO_ID)),
    flip("Activar", "Desactivar", Page("Modo nocturno", "Desde las 22:00", "Horario")),
    flip("Seguir", "Dejar de seguir", Page("Lucía Romero", "1.204 seguidores", "Mensaje", NO_ID)),
    flip("متابعة", "إلغاء المتابعة", Page("ليلى حسن", "صور من بيروت", "رسالة", BUTTON, rtl = true)),
    flip("Sesi aç", "Sesi kapat", Page("Mia ile arama", "04:12", "Hoparlör", ICON)),
    flip("Włącz", "Wyłącz", Page("Lampka nocna", "Pokój dzieci", "Kolor")),
    flip("Przypnij", "Odepnij", Page("Rodzina", "5 osób", "Szukaj", MENU)),
)

/** The phone speaks another language today, and the word has turned around as well. */
private fun flippedAndTranslated(): List<Case> {
    fun flip(word: String, then: Page, flipped: String, now: Page) = leaveIt(
        "opposite in another language",
        "'$word' turned into '$flipped'",
        then.with(word),
        now.with(flipped).screen,
    )
    return listOf(
        flip(
            "Follow",
            Page("Ben Carter", "1,204 followers", "Message"),
            "Отписаться",
            Page("Ben Carter", "1204 подписчика", "Сообщение"),
        ),
        flip(
            "Включить",
            Page("Ночник", "Детская комната", "Цвет"),
            "Turn off",
            Page("Ночник", "Bedroom", "Color"),
        ),
        flip(
            "Mute",
            Page("Mia", "04:12", "Speaker", ICON),
            "Включить звук",
            Page("Mia", "04:15", "Динамик", ICON),
        ),
        flip(
            "הפעל",
            Page("מנורה", "חדר ילדים", "צבע", BUTTON, rtl = true),
            "Disable",
            Page("מנורה", "Bedroom", "Color"),
        ),
    )
}

/** Both words are there and have changed places. The ids stayed where they were and point to the wrong one. */
private fun swapped(): List<Case> {
    fun swap(right: String, wrong: String, kind: Twins, title: String, line: String, rtl: Boolean = false) = pressIt(
        "opposites swapped",
        "'$right' and '$wrong' changed places",
        shown = twins(kind, title, line, listOf(wrong, right), target = 1, rtl),
        now = twins(kind, title, line, listOf(right, wrong), target = 0, rtl),
    )
    return listOf(
        swap("Yes", "No", Twins.DIALOG, "Start the shift now?", "Your team will see it."),
        swap("Да", "Нет", Twins.DIALOG, "Начать смену?", "Её увидит вся команда."),
        swap("כן", "לא", Twins.DIALOG, "להתחיל משמרת?", "כל הצוות יראה את זה.", rtl = true),
        swap("Accept", "Decline", Twins.ROW, "Meeting at 10:00", "Mia, Ben and you"),
        swap("Включить", "Выключить", Twins.ROW, "Кондиционер", "Спальня, 24 градуса"),
        swap("Сохранить", "Не сохранять", Twins.DIALOG, "Выйти из заметки?", "В ней есть изменения."),
        swap("Zoom in", "Zoom out", Twins.ICONS, "Map", "Old town"),
        swap("Like", "Dislike", Twins.ICONS, "Song of the day", "Blue Morning"),
        swap("Increase", "Decrease", Twins.ICONS, "Portions", "4"),
        swap("Start", "Stop", Twins.NO_ID, "Stopwatch", "00:00"),
        swap("Вперёд на 10 секунд", "Назад на 10 секунд", Twins.COLUMN, "Подкаст", "Выпуск 12"),
        swap("Approve", "Reject", Twins.ROW, "Day off for Ben", "Friday"),
        swap("הוסף", "הסר", Twins.ICONS, "רשימת קניות", "חלב", rtl = true),
        swap("Włącz", "Wyłącz", Twins.ROW, "Klimatyzacja", "Sypialnia"),
        swap("Aktivieren", "Deaktivieren", Twins.NO_ID, "Nachtmodus", "Ab 22 Uhr"),
        rowsOfOpposites(),
    )
}

/** Many "off" buttons and one "on" button, and the "on" button stands where an "off" button was. */
private fun rowsOfOpposites(): Case {
    fun page(vararg lamps: Pair<String, String>, target: Int) = shot(title = "Lamps") {
        text("Lamps", id = "title")
        val buttons = lamps.map { (lamp, word) -> lampRow(lamp, word) }
        buttons[target]
    }
    return pressIt(
        "opposites swapped",
        "one 'Turn on' between many 'Turn off'",
        shown = page("Desk" to "Turn on", "Hall" to "Turn off", "Kitchen" to "Turn off", target = 0),
        now = page("Hall" to "Turn off", "Kitchen" to "Turn off", "Desk" to "Turn on", target = 2),
    )
}

private fun ScreenBuilder.lampRow(lamp: String, word: String): Int {
    var target = -1
    horizontal(id = "lamp") {
        text(lamp, id = "name")
        target = button(word, id = "toggle")
    }
    return target
}
