package com.zqh7y.showonce.bench.pages

/** The vocabulary of the made-up pages. Written without looking at the word lists of the brain. */
object Words {
    val goOffline = W("Go offline", "Уйти с линии", "סיום משמרת")
    val goOnline = W("Go online", "Выйти на линию", "התחל משמרת", listOf(W("Start working", "Начать работу", "התחל לעבוד")), goOffline)
    val unfollow = W("Unfollow", "Отписаться", "הפסק לעקוב")
    val follow = W("Follow", "Подписаться", "עקוב", after = unfollow)
    val unmute = W("Unmute", "Включить звук", "בטל השתקה")
    val mute = W("Mute", "Выключить звук", "השתק", after = unmute)
    val pause = W("Pause", "Пауза", "השהה")
    val play = W("Play", "Воспроизвести", "נגן", after = pause)
    val unlike = W("Unlike", "Убрать отметку", "בטל לייק")
    val like = W("Like", "Нравится", "לייק", after = unlike)
    val stop = W("Stop", "Остановить", "עצור")
    val start = W("Start", "Начать", "התחל", listOf(W("Begin", "Старт", "התחלה")), stop)
    val unsave = W("Remove from saved", "Убрать из сохранённых", "הסר מהשמורים")
    val save = W("Save", "Сохранить", "שמור", listOf(W("Save changes", "Сохранить изменения", "שמור שינויים")))
    val saveIt = W("Add to saved", "В сохранённые", "הוסף לשמורים", after = unsave)
    val checkOut = W("Clock out", "Закончить смену", "החתמת יציאה")
    val checkIn = W("Clock in", "Отметить приход", "החתמת כניסה", after = checkOut)
    val hide = W("Hide", "Скрыть", "הסתר")
    val show = W("Show", "Показать", "הצג", after = hide)
    val decline = W("Decline", "Отклонить", "דחה")
    val accept = W("Accept", "Принять", "קבל")
    val leave = W("Leave", "Покинуть", "עזוב")
    val join = W("Join", "Вступить", "הצטרף", after = leave)
    val archive = W("Archive", "В архив", "העבר לארכיון")
    val unarchive = W("Unarchive", "Из архива", "הוצא מהארכיון")
    val pin = W("Pin", "Закрепить", "הצמד", after = W("Unpin", "Открепить", "בטל הצמדה"))

    val send = W("Send", "Отправить", "שלח", listOf(W("Send message", "Отправить сообщение", "שלח הודעה")))
    val cancel = W("Cancel", "Отмена", "ביטול")
    val ok = W("OK", "ОК", "אישור")
    val yes = W("Yes", "Да", "כן")
    val no = W("No", "Нет", "לא")
    val next = W("Next", "Далее", "הבא", listOf(W("Continue", "Продолжить", "המשך")))
    val back = W("Back", "Назад", "חזור", listOf(W("Navigate up", "Перейти вверх", "נווט למעלה")))
    val done = W("Done", "Готово", "סיום")
    val open = W("Open", "Открыть", "פתח")
    val edit = W("Edit", "Изменить", "ערוך")
    val delete = W("Delete", "Удалить", "מחק")
    val add = W("Add", "Добавить", "הוסף")
    val share = W("Share", "Поделиться", "שתף")
    val search = W("Search", "Поиск", "חיפוש")
    val filter = W("Filter", "Фильтр", "סינון")
    val sort = W("Sort by date", "По дате", "מיין לפי תאריך")
    val more = W("More options", "Ещё", "אפשרויות נוספות")
    val refresh = W("Refresh", "Обновить", "רענן")
    val download = W("Download", "Скачать", "הורד")
    val call = W("Call", "Позвонить", "התקשר")
    val message = W("Message", "Написать", "הודעה")
    val profile = W("Profile", "Профиль", "פרופיל")
    val home = W("Home", "Главная", "בית")
    val settings = W("Settings", "Настройки", "הגדרות")
    val notifications = W("Notifications", "Уведомления", "התראות")
    val messages = W("Messages", "Сообщения", "הודעות")
    val close = W("Close", "Закрыть", "סגור")
    val later = W("Not now", "Не сейчас", "לא עכשיו")
    val rate = W("Rate us", "Оцените нас", "דרגו אותנו")
    val typeHere = W("Message", "Сообщение", "הודעה")
    val today = W("Today", "Сегодня", "היום")
    val yesterday = W("Yesterday", "Вчера", "אתמול")
    val sponsored = W("Sponsored", "Реклама", "ממומן")
    val install = W("Install", "Установить", "התקן")
    val attach = W("Attach file", "Прикрепить файл", "צרף קובץ")
    val camera = W("Camera", "Камера", "מצלמה")
    val voice = W("Voice message", "Голосовое сообщение", "הודעה קולית")
    val emoji = W("Emoji", "Эмодзи", "אימוג'י")
    val logIn = W("Log in", "Войти", "התחבר", listOf(W("Sign in", "Вход", "כניסה")))
    val name = W("Name", "Имя", "שם")
    val email = W("E-mail", "Почта", "דוא\"ל")
    val phone = W("Phone", "Телефон", "טלפון")
    val city = W("City", "Город", "עיר")
    val comment = W("Comment", "Комментарий", "הערה")
    val password = W("Password", "Пароль", "סיסמה")
    val pay = W("Pay", "Оплатить", "לתשלום")
    val buy = W("Buy now", "Купить", "קנה עכשיו")
    val total = W("Total", "Итого", "סך הכל")

    val people = listOf(
        "Anna", "Ben", "Dana", "Mia", "Noa", "Oleg", "Pavel", "Rita", "Sasha", "Tom", "Yossi Levi", "Maya Cohen", "Ирина", "Папа", "Мама", "Сергей Ильин",
        "Олег Б.", "Лена", "דוד", "אמא", "יעל כהן", "Work", "Family", "Football", "Дача", "Class 9B", "Dr. Weiss", "Lior", "Katya", "Max", "Emma Stone", "J. Park",
    )
    val chatter = listOf(
        "See you there", "ok", "На месте", "Где ты?", "👍", "Can you call me", "מתי אתה מגיע", "Thanks", "Завтра в 9", "Photo", "I'm home", "Done", "Привет", "Later",
        "The meeting is moved", "Купи хлеб", "Good night", "2 new messages", "בוקר טוב", "Typing…",
    )
    val things = listOf(
        W("Report", "Отчёт", "דוח"), W("Order", "Заказ", "הזמנה"), W("Shift", "Смена", "משמרת"), W("Delivery", "Доставка", "משלוח"), W("Lesson", "Урок", "שיעור"),
        W("Appointment", "Запись к врачу", "תור לרופא"), W("Invoice", "Счёт", "חשבונית"), W("Meeting", "Встреча", "פגישה"), W("Task", "Задача", "משימה"),
        W("Episode", "Выпуск", "פרק"), W("Photo", "Фото", "תמונה"), W("Recipe", "Рецепт", "מתכון"), W("Song", "Песня", "שיר"), W("Room", "Комната", "חדר"),
    )
    val switches = listOf(
        W("Wi-Fi"), W("Bluetooth"), W("Dark theme", "Тёмная тема", "ערכת נושא כהה"), W("Hotspot", "Точка доступа", "נקודה חמה"),
        W("Airplane mode", "Режим полёта", "מצב טיסה"), W("Location", "Геолокация", "מיקום"), W("Do not disturb", "Не беспокоить", "נא לא להפריע"),
        W("Battery saver", "Экономия заряда", "חיסכון בסוללה"), W("Auto-rotate", "Автоповорот", "סיבוב אוטומטי"), W("Mobile data", "Мобильный интернет", "נתונים סלולריים"),
        W("Vibrate", "Вибрация", "רטט"), W("Sounds", "Звуки", "צלילים"), W("Read receipts", "Отчёты о прочтении", "אישורי קריאה"), W("Backup", "Резервная копия", "גיבוי"),
        W("Automatic updates", "Автообновление", "עדכונים אוטומטיים"), W("Show previews", "Показывать текст", "הצג תצוגה מקדימה"),
    )
    val tabs = listOf(
        W("Home", "Главная", "בית"), W("Orders", "Заказы", "הזמנות"), W("Chats", "Чаты", "צ'אטים"), W("Calls", "Звонки", "שיחות"), W("Map", "Карта", "מפה"),
        W("Library", "Библиотека", "ספרייה"), W("Profile", "Профиль", "פרופיל"), W("Statistics", "Статистика", "סטטיסטיקה"), W("Calendar", "Календарь", "יומן"),
    )
    val news = listOf(
        W("New version is here", "Вышла новая версия", "גרסה חדשה זמינה"),
        W("Rate this app", "Оцените приложение", "דרגו את האפליקציה"),
        W("We use cookies", "Мы используем cookie", "אנחנו משתמשים בעוגיות"),
        W("Turn on notifications?", "Включить уведомления?", "להפעיל התראות?"),
        W("Invite your friends", "Пригласите друзей", "הזמינו חברים"),
    )
}
