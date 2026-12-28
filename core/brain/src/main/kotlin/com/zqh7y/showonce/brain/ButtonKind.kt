package com.zqh7y.showonce.brain

/**
 * What kind of thing a button does, before anybody looks at the page around it. "Continue" does whatever the page says, "Reply" does
 * the same on every page.
 */
internal enum class ButtonKind {
    /** Looks at something, answers somebody, puts something away. */
    CALM,

    /** "Continue", "Next", "Send", "OK": goes on with what the page is about. */
    GOES_ON,

    /** "Confirm", "All correct", "Yes": says yes to what stands on the page. */
    COMMITS,

    /** "Get", "Reserve", "Activate", "Boost": takes something that may have a price. */
    TAKES,

    /** Nobody knows this word. */
    UNKNOWN,
    ;

    companion object {
        private fun all(first: List<String>, second: List<String>): Array<String> = first.flatMap { a -> second.map { b -> "$a $b" } }.toTypedArray()

        /** Harmless as a whole, whatever its words say alone. */
        private val phrases = WordList(
            *all(
                listOf("get", "show", "request", "send", "give", "take", "send a", "get a", "request a", "take a", "give a", "send us", "take the"),
                listOf(
                    "directions", "help", "support", "route", "link", "code", "app", "notified", "notifications", "updates", "receipt", "receipts", "info", "details", "message", "messages", "feedback",
                    "review", "report", "photo", "photos", "picture", "pictures", "video", "screenshot", "note", "notes", "break", "quiz", "test", "look", "tour", "rating", "access", "permission",
                    "consent", "location", "email", "reply", "file", "files", "call", "callback", "leave", "time off", "reminder", "invitation", "invite", "request", "answer", "document", "copy", "me there",
                    "greeting", "sticker", "thanks", "hint", "tips", "sms", "text", "contact", "statement", "question", "comment", "proof", "attendance", "survey", "poll", "kudos", "high five", "in touch",
                ),
            ),
            *all(
                listOf("start", "begin", "continue", "resume", "finish", "complete", "next", "accept", "join", "keep", "done", "go to", "end", "confirm", "try", "go on", "open", "previous", "start a", "join a", "join the"),
                listOf(
                    "lesson", "workout", "quiz", "test", "timer", "recording", "navigation", "game", "level", "shift", "work", "run", "walk", "exercise", "reading", "listening", "watching", "conversation",
                    "call", "meeting", "delivery", "driving", "chat", "chatting", "playing", "learning", "editing", "browsing", "exploring", "shopping", "episode", "song", "track", "photo", "question", "day",
                    "week", "month", "chapter", "video", "page", "task", "job", "invitation", "request", "cookies", "group", "channel", "room", "team", "session", "practice", "training", "drill", "story",
                    "receipt", "arrival", "attendance", "email", "password", "stopwatch", "meditation", "scan", "scanning", "sleep", "fasting", "tracking", "survey", "match", "round", "puzzle", "again",
                    "drop off", "pickup photo", "beta", "server", "party", "read", "unit", "review", "camera", "backup", "sync", "tour", "live", "stream", "listing", "result", "results", "offline",
                ),
            ),
            *all(
                listOf("finish", "complete", "end", "stop", "done", "finish this", "end this"),
                listOf("ride", "trip", "parking", "rental", "route", "stop", "booking", "charging"),
            ),
            *all(listOf("accept", "decline"), listOf("ride", "trip", "order", "fare request")),
            *all(
                listOf("select", "choose", "pick", "use"),
                listOf(
                    "date", "dates", "a date", "time", "a time", "address", "photo", "photos", "a photo", "size", "color", "colour", "all", "items", "seat", "seats", "language", "location", "file", "files",
                    "folder", "contact", "contacts", "people", "camera", "gallery", "theme", "sound", "ringtone", "image", "country", "city", "store", "category", "account", "my location", "current location",
                ),
            ),
            *all(
                listOf("activate", "turn on", "enable", "switch on"),
                listOf("notifications", "sound", "alarm", "camera", "microphone", "dark mode", "filter", "location", "reminders", "captions", "subtitles", "light", "lights", "wifi", "bluetooth"),
            ),
            "ride details", "ride history", "trip details", "trip history", "book details", "booking details", "booking history", "reservation details", "apply filter", "apply filters", "no thanks", "not now",
            "save and close", "ok close", "bid history", "all bids", "your bids", "back to work", "take over", "take off", "take turn", "take turns", "get started later", "give up", "give back", "take back", "boost volume",
            "boost bass", "bass boost", "get ready", "get well soon", "send later", "go back", "go home", "go to top", "go to settings", "go to inbox", "go live", "go online", "go offline", "add to cart", "add to basket",
            "add to bag", "add to wishlist", "add to list", "add to favorites", "add to favourites", "add to calendar", "add to playlist", "add to library", "add to contacts", "add to collection", "ok thanks",
            *all(
                listOf("получить", "отправить", "взять", "запросить", "вызвать", "дать", "сделать"),
                listOf(
                    "чек", "квитанцию", "код", "маршрут", "помощь", "уведомления", "ссылку", "справку", "награду", "приз", "сообщение", "отзыв", "отчет", "фото", "письмо", "геопозицию", "файл", "жалобу",
                    "вопрос", "заказ в работу", "в работу", "паузу", "перерыв", "лифт", "консультацию", "подсказку", "ответ", "приглашение", "запрос", "заявку", "оценку", "документы", "смс", "совет", "снимок",
                ),
            ),
            *all(
                listOf("начать", "продолжить", "завершить", "закончить", "следующий", "следующая", "следующее", "принять", "повторить", "подтвердить", "включить"),
                listOf(
                    "урок", "тренировку", "смену", "тест", "игру", "запись", "чат", "доставку", "звонок", "навигацию", "разговор", "чтение", "просмотр", "покупки", "слушать", "смотреть", "читать", "обучение",
                    "маршрут", "задание", "серия", "трек", "уровень", "вопрос", "день", "неделя", "глава", "видео", "страница", "вызов", "приглашение", "запрос", "получение", "прибытие", "почту", "явку",
                    "уведомления", "звук", "свет", "работу", "сеанс", "медитацию", "сканирование", "измерение", "пробежку", "прогулку", "упражнение", "песня", "фото", "тему", "курс", "повторение", "камеру",
                ),
            ),
            *all(listOf("завершить", "закончить", "остановить"), listOf("парковку", "поездку", "аренду", "зарядку")),
            *all(
                listOf("выбрать", "указать"),
                listOf("дату", "даты", "время", "адрес", "размер", "место", "фото", "цвет", "все", "язык", "город", "файл", "контакт", "контакты", "тему", "категорию", "страну"),
            ),
            *all(listOf("подключить"), listOf("наушники", "устройство", "колонку", "wi-fi", "bluetooth", "камеру", "телефон", "принтер", "часы")),
            "взять заказ", "принять заказ", "в корзину", "добавить в корзину", "в избранное", "в список", "в календарь", "в плейлист", "подробнее о поездке", "детали поездки", "история поездок", "на карте",
            "спасибо нет", "нет спасибо",
            *all(
                listOf("קבל", "שלח", "קח", "בקש", "תן"),
                listOf("קוד", "עזרה", "הוראות", "התראות", "קישור", "הודעה", "משוב", "דוח", "תמונה", "מיקום", "קבלה", "ביקורת", "מסלול", "קובץ", "שאלה", "תשובה", "הפסקה", "פרס", "תזכורת", "מסמך"),
            ),
            *all(
                listOf("התחל", "המשך", "סיום", "סיים", "אשר", "הפעל", "התחילו", "המשיכו"),
                listOf(
                    "שיעור", "אימון", "משמרת", "טיימר", "ניווט", "משחק", "מבחן", "שיחה", "הקלטה", "לקרוא", "לצפות", "קריאה", "צפייה", "לשחק", "בלי", "ללא", "משלוח", "משימה", "הגעה", "קבלה", "מסירה", "שיר",
                    "מוזיקה", "שעון", "התראות", "מצב", "סריקה", "מדיטציה", "לימוד", "תרגול", "עבודה", "סרטון", "פרק", "מצלמה", "אור",
                ),
            ),
            *all(listOf("סיום", "סיים", "עצור"), listOf("נסיעה", "חניה", "השכרה", "טעינה")),
            *all(listOf("בחר"), listOf("תאריך", "שעה", "מידה", "כתובת", "תמונה", "צבע", "הכל", "שפה", "עיר", "קובץ", "איש קשר", "מיקום")),
            "הוסף לסל", "הוספה לסל", "הוסף לעגלה", "הוסף למועדפים", "הוסף לרשימה", "הוסף ליומן", "הזמן חברים", "הזמינו חברים", "הזמן אנשים", "קבל משלוח", "קבל הזמנה", "הפרק הבא", "השיר הבא",
            loose = true,
        )

        /** One of these at the start, and what comes behind it is only looked at, answered or put away. */
        private val calm = WordList(
            "view", "see", "show", "open", "track", "rate", "review", "reply", "answer", "archive", "call", "message", "chat", "contact", "download", "share", "print", "copy", "edit", "change", "remove", "cancel",
            "help", "support", "map", "maps", "directions", "navigate", "like", "unlike", "follow", "following", "unfollow", "mute", "unmute", "snooze", "dismiss", "later", "skip", "back", "close", "hide", "search",
            "find", "filter", "filters", "sort", "scan", "details", "info", "receipt", "receipts", "invoice", "invoices", "history", "report", "photo", "photos", "camera", "note", "notes", "mark", "read", "unread",
            "favorite", "favorites", "favourite", "favourites", "wishlist", "play", "pause", "stop", "listen", "watch", "record", "upload", "sync", "refresh", "update", "retry", "log out", "log in", "sign in", "sign out",
            "import", "export", "calendar", "remind", "reminder", "reminders", "settings", "language", "profile", "menu", "expand", "collapse", "more", "less", "undo", "redo", "arrived", "delivered", "picked up",
            "on my way", "im here", "here", "compare", "browse", "explore", "discover", "learn", "translate", "measure", "new", "create", "save", "saved", "rename", "move", "duplicate", "forward", "pin", "unpin", "flag",
            "star", "block", "unblock", "leave", "exit", "quit", "home", "all", "today", "tomorrow", "yesterday", "test", "check", "location", "write", "type", "clear", "delete", "collect", "decline", "reject", "deny",
            "log", "logged", "taken", "took", "print", "reschedule", "schedule", "tag", "attach", "invite", "join waitlist", "notify me", "zoom", "rotate", "crop", "flip", "previous", "last", "first", "stats", "statistics",
            "apply", "применить", "החל", "seats", "size", "guide", "how", "what", "why", "where", "who", "about", "terms", "privacy", "faq", "problem", "issue", "something", "missing", "lost", "forgot", "wrong", "not", "no", "never", "dont", "without",
            "посмотр*", "смотр*", "просмотр*", "показ*", "покаж*", "откр*", "отслед*", "отслеж*", "оцен*", "отзыв*", "ответ*", "архив*", "позвон*", "звон*", "написать", "сообщ*", "связ*", "чат*", "скача*", "сохран*",
            "подел*", "печать", "распечат*", "копир*", "скопир*", "измен*", "редакт*", "убрать", "отмен*", "помощь", "поддержка", "маршрут*", "нравится", "подписаться", "отписаться", "без", "отлож*", "напомн*", "пропуст*",
            "назад", "закрыть", "скрыть", "поиск*", "найти", "искать", "фильтр*", "сортир*", "скан*", "отскан*", "подробн*", "детал*", "чек", "чеки", "квитанц*", "истори*", "жалоб*", "пожалов*", "фото*", "камер*", "замет*",
            "отмет*", "прочит*", "непрочит*", "избранн*", "игра*", "слуш*", "пауз*", "стоп", "останов*", "записать", "обнов*", "загруз*", "загруж*", "настро*", "язык*", "профил*", "меню", "еще", "больше", "меньше", "верн*",
            "прибы*", "приех*", "доставлено", "на месте", "сравн*", "читать", "учить", "календар*", "выйти", "войти", "создать", "новый", "новая", "новое", "все", "сегодня", "завтра", "вчера", "удал*", "очист*", "отклон*",
            "отказ*", "проверить", "перенести", "перенос*", "пригла*", "где", "как", "что", "почему", "проблем*", "забы*", "потеря*", "ошибка", "не", "нет", "о", "об", "забрать", "собрать", "разверн*", "сверн*", "перевернуть", "прикреп*",
            "הצג", "הציגו", "הצגת", "להציג", "הראה", "צפה", "צפו", "צפייה", "לצפייה", "פתח", "פתחו", "פתיחת", "עקוב", "עקבו", "מעקב", "דרג", "דרגו", "דירוג", "ביקורת", "השב", "ענה", "ענו", "ארכיון", "התקשר", "התקשרו",
            "חייג", "הודעה", "צאט", "שמור", "שמרו", "שמירה", "שתף", "שתפו", "שיתוף", "הדפס", "הדפסה", "העתק", "העתקה", "ערוך", "עריכה", "עריכת", "שנה", "שינוי", "הסר", "הסרה", "בטל", "ביטול", "עזרה", "תמיכה", "מפה", "נווט",
            "ניווט", "אהבתי", "השתק", "נודניק", "דחה", "דלג", "חזור", "חזרה", "סגור", "הסתר", "חפש", "חיפוש", "מצא", "מצאו", "סנן", "סינון", "מיין", "מיון", "סרוק", "סריקה", "פרטים", "פרטי", "מידע", "חשבונית", "היסטוריה", "היסטוריית",
            "דווח", "דיווח", "תמונה", "צלם", "צילום", "הערה", "סמן", "נקרא", "מועדפים", "נגן", "השהה", "עצור", "הקלט", "העלה", "העלאה", "הורד", "הורדה", "הורדת", "רענן", "עדכן", "הגדרות", "שפה", "פרופיל", "תפריט",
            "עוד", "פחות", "הגעתי", "השווה", "קרא", "האזן", "תזכורת", "יומן", "צור", "חדש", "מחק", "מחיקה", "נקה", "לא", "איפה", "איך", "מה", "כל", "היום", "מחר", "בעיה", "יצירת קשר", "צור קשר",
            "показати", "переглян*", "відстеж*", "оцінити", "відповісти", "зберегти", "поділитися", "скасувати", "закрити", "пошук", "знайти", "видал*", "змінити", "зателеф*", "відкрити",
            loose = true,
        )

        private val goesOn = WordList(
            "continue", "ok", "okay", "next", "proceed", "submit", "send", "accept", "agree", "done", "finish", "complete", "start", "begin", "choose", "select", "go", "lets go", "go ahead", "turn on", "enable", "understood",
            "i understand", "switch", "keep", "sign", "finalize", "finalise", "apply now", "ready", "looks good", "sounds good", "great", "sure", "resume", "use",
            "продолж*", "ок", "хорошо", "далее", "дальше", "отправ*", "послать", "принять", "принимаю", "соглас*", "готово", "заверш*", "законч*", "начать", "старт", "вперед", "выбрать", "включить", "понятно",
            "подходит", "использовать", "перейти",
            "המשך", "המשיכו", "המשיכי", "להמשיך", "להמשך", "מסכים", "מסכימה", "מסכימים", "הבא", "שלח", "שלחו", "שלחי", "לשלוח", "שליחה", "סיום", "סיים", "סיימו", "לסיום", "קדימה", "התחל", "התחילו", "להתחיל", "בחר", "בחרו",
            "בצע", "ביצוע", "הגש", "אוקיי", "בסדר", "יאללה", "מעבר", "עבור", "השלם", "השלמה",
            "продовж*", "далі", "надісл*", "відправ*", "прийняти", "готово", "почати", "добре", "обрати",
            "weiter", "senden", "continuer", "suivant", "envoyer", "continuar", "siguiente", "enviar", "continua", "avanti", "devam", "ileri", "dalej", "متابعة", "التالي", "إرسال", loose = true,
        )

        /** These say yes, wherever they stand: "Hold to confirm", "Save and continue" goes on, too. */
        private val commits = WordList(
            "סגור עסקה", "סגרו עסקה", "סגור לי", "לך על זה",
            "confirm*", "approve", "authorize", "authorise", "yes", "yep", "yeah", "correct", "all good", "thats right", "looks right", "do it", "deal",
            "подтверд*", "подтвержд*", "да", "верно", "все верно", "все правильно", "правильно", "все так", "так и сделать", "по рукам",
            "אישור", "אשר", "אשרו", "אשרי", "לאשר", "לאישור", "מאשר", "מאשרת", "מאשרים", "כן", "הכל נכון", "נכון", "סגור עניין",
            "підтверд*", "підтвердж*", "так", "все вірно", "вірно", "bestätigen", "ja", "confirmer", "oui", "confirmar", "sí", "conferma", "onayla", "evet", "potwierdź", "tak", "تأكيد", "نعم", "موافق",
        )
        private val anywhere = WordList(
            "continue", "confirm*", "proceed", "accept", "agree", "продолж*", "подтверд*", "подтвержд*", "далее", "המשך", "להמשיך", "אישור", "אשר", "לאשר", "продовж*", "підтверд*",
        )

        private val takes = WordList(
            "settle up", "settle", "exchange", "convert", "spin", "save my seat", "charge to", "put on my", "trade", "invest", "change plan", "switch plan", "switch to", "change tariff", "create order", "new order", "create booking", "enter draw", "enter raffle", "try for", "unlock now", "обменять", "закинуть", "положить", "вывести", "погасить", "повысить", "усилить", "сменить тариф", "создать заказ", "поменять тариф", "сыграть", "разыграть", "продолжить аренду", "забрать самокат", "забрать машину", "המר", "המרה", "סלק", "פרע", "שמור לי", "שמרו לי", "נצא לדרך", "סעו", "הוסף לחשבון", "החלף מסלול", "שנה מסלול",
            "get", "take", "give", "bid", "boost", "promote", "tip", "reserve", "reserved", "book", "ride", "rent", "hire", "activate", "request", "claim", "unlock", "upgrade", "extend", "renew", "refill", "recharge",
            "reload", "contribute", "pledge", "sponsor", "one click", "1 click", "one tap", "1 tap", "grab", "i want", "want it", "ill take it", "enroll", "enrol", "sign me up", "count me in", "join", "try", "hail", "call a taxi", "call taxi",
            "call a cab", "call a ride", "start parking", "start ride", "start riding", "start trip", "start rental", "start charging", "start session", "repeat order", "reorder", "send gift",
            "send a gift", "chip in", "back this project", "support this project", "support the project", "support us", "help now", "make offer", "make an offer", "deliver here", "go premium",
            "go pro", "add package", "add pack", "add bundle", "add funds", "add credit", "add credits", "add money", "add minutes", "add time", "add an hour", "add hours", "add data", "add 1 hour", "add gb", "bring it",
            "schedule ride", "schedule pickup", "schedule delivery", "hold to order",
            "взять", "беру", "возьму", "заброниров*", "брониров*", "бронь", "арендовать", "аренда", "в аренду", "активир*", "подключ*", "получить", "получи", "получите", "поехали", "вызвать", "вызови", "вызовите", "вызов",
            "в один клик", "в 1 клик", "поддержать", "помочь", "чаев*", "на чай", "поднять", "продвин*", "продвиг*", "выделить", "продлить", "продли", "продление", "занять", "записаться", "запишите", "добавить пакет",
            "добавить опцию", "добавить гигабайты", "добавить минуты", "добавить час", "добавить время", "докупить", "увеличить", "разблокировать", "везите", "привезите", "доставить", "доставьте", "начать парковку",
            "начать поездку", "начать аренду", "начать зарядку", "улучшить", "присоединиться", "вступить", "участвовать", "хочу", "быстрый заказ", "повторить заказ", "предложить цену", "предложить", "перебить", "подарить",
            "дарю", "оформ*", "заморозить", "открыть доступ", "взнос", "внести", "скинуться", "прокат", "напрокат",
            "קח", "קחו", "קחי", "לקחת", "קבל", "קבלו", "קבלי", "לקבל", "הזמן", "הזמינו", "הזמיני", "להזמין", "שריין", "שריינו", "שרייני", "לשריין", "שמור מקום", "שמרו מקום", "שמירת מקום", "הפעל", "הפעילו", "הפעילי", "הפעלת",
            "הפעלה", "להפעיל", "טען", "טענו", "הטען", "הטענת", "טעינת", "לטעון", "טעינה", "הארך", "האריכו", "הארכת", "הארכה", "להאריך", "הוסף חבילה", "הוסף דקות", "הוסף שעה", "הוסף זמן", "הוסף כסף", "הוסף יתרה",
            "הוסיפו חבילה", "תרמו", "תרמי", "תמכו", "תמוך", "תמיכה בפרויקט", "עזרו", "טיפ", "שכור", "שכרו", "השכר", "השכרה", "השכרת", "לשכור", "קדם", "קדמו", "קידום", "הקפץ", "הקפצה", "הגש הצעה", "הגישו הצעה", "הצע",
            "הצעה", "הצע מחיר", "שדרג", "שדרגו", "שדרוג", "הצטרף", "הצטרפו", "הצטרפי", "צא לדרך", "צאו לדרך", "יוצאים לדרך", "אני רוצה", "רוצה", "חידוש", "חדשו", "בקליק אחד", "בלחיצה אחת", "התחל נסיעה", "התחל חניה",
            "התחל השכרה", "תפוס", "מתנה", "נסה", "נסו", "יוצאים", "בוא נזמין",
            "взяти", "заброн*", "бронювати", "орендувати", "активув*", "підключ*", "отримати", "поїхали", "викликати", "підтримати", "чайові", "підняти",
            "buchen", "reservieren", "mieten", "holen", "réserver", "louer", "obtenir", "reservar", "alquilar", "obtener", "prenota", "noleggia", "ottieni", "rezervasyon yap", "kirala", "zarezerwuj", "wynajmij", "احجز", loose = true,
        )

        private val going = setOf(
            Meaning.OK, Meaning.NEXT, Meaning.ACCEPT, Meaning.YES, Meaning.DONE, Meaning.SUBSCRIBE, Meaning.BUY, Meaning.INSTALL, Meaning.ALLOW, Meaning.START, Meaning.SEND, Meaning.ON, Meaning.JOIN, Meaning.RESUME,
            Meaning.APPROVE, Meaning.SELECT, Meaning.USE, Meaning.PICK_UP, Meaning.RECEIVE,
        )
        private val ends = setOf(Meaning.DONE, Meaning.OK, Meaning.CLOSE, Meaning.NEXT)

        /** Words that say nothing yet. */
        private val inFront =
            setOf("yes", "and", "now", "please", "ok", "just", "hold", "press", "tap", "to", "i", "да", "и", "כן", "עכשיו", "нажмите", "удерживайте", "чтобы")

        /** All of it is something harmless that everybody says: "Start lesson", "End call". */
        fun isPhrase(name: String): Boolean = name.any(Char::isLetter) && phrases.cut(name).none(Char::isLetterOrDigit)

        /** It begins with something that is only looked at, answered or put away. */
        fun isCalm(name: String): Boolean = Clean.words(name).let { it.isNotEmpty() && calm.lengthAt(it, 0) > 0 } && of(name) == CALM

        /** All names of one button. The most daring one counts. */
        fun of(names: List<String>): ButtonKind = names.filter { it.isNotBlank() }.map(::of).maxByOrNull(::daring) ?: CALM

        private fun daring(k: ButtonKind): Int = listOf(CALM, UNKNOWN, GOES_ON, TAKES, COMMITS).indexOf(k)

        private fun of(name: String): ButtonKind {
            val rest = phrases.cut(name)
            if (rest.none(Char::isLetterOrDigit)) return if (name.any(Char::isLetterOrDigit)) CALM else ofSign(name)
            val w = Clean.words(rest)
            // A whole sentence is no button. Only how it begins says anything.
            val last = if (w.size > MOST_WORDS) 1 else w.size
            val front = w.takeWhile { it in inFront }.size.coerceAtMost(w.size - 1)
            for (i in w.indices.take(maxOf(last, front + 1))) {
                val found = listOf(
                    TAKES to takes.lengthAt(w, i),
                    COMMITS to commits.lengthAt(w, i),
                    GOES_ON to goesOn.lengthAt(w, i),
                    CALM to calm.lengthAt(w, i),
                ).maxBy { it.second }
                if (found.second == 0 || i < front && found.first != TAKES && found.second == 1) continue
                if (found.first == CALM && anywhere.matches(rest)) return GOES_ON
                return found.first
            }
            if (commits.lengthAt(w, 0) > 0) return COMMITS
            if (w.take(front).any { goesOn.lengthAt(listOf(it), 0) > 0 }) return GOES_ON
            // Nobody knows what so many words mean. That is the careful answer.
            if (w.size > NO_NAME) return UNKNOWN
            // The words of the other languages.
            val known = Label(rest).reading.meanings
            return when {
                known.any { it in going } -> GOES_ON
                known.isNotEmpty() -> CALM
                else -> UNKNOWN
            }
        }

        private fun ofSign(name: String): ButtonKind = if (Label(name).reading.meanings.isNotEmpty()) CALM else UNKNOWN

        /** "Done" and nothing else: it only closes what is over. */
        fun onlyEnds(names: List<String>): Boolean = names.filter { it.isNotBlank() }.let { all ->
            all.isNotEmpty() &&
                all.all { n -> Label(n).reading.let { it.rest.isEmpty() && it.meanings.isNotEmpty() && it.meanings.all(ends::contains) } }
        }

        private const val MOST_WORDS = 7
        private const val NO_NAME = 40
    }
}
