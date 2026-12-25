package com.zqh7y.showonce.bench.pages

import com.zqh7y.showonce.model.Role
import kotlin.random.Random

/** Makes one page of a kind. The same [Random] gives the same page. */
class Template(val name: String, val make: (Random) -> Page)

/** The made-up apps. Everything with a secret id can be shown to the app. Ids that start with "pay" are money. */
object Templates {
    private fun page(name: String, title: W?, pkg: String = "com.app.$name", make: El.() -> Unit): Page =
        Page(name, pkg, title, El().apply(make))

    private fun time(r: Random): String = "%d:%02d".format(r.nextInt(6, 23), r.nextInt(0, 60))

    private fun El.top(title: W, vararg icons: Pair<W, String>, back: Boolean = false) = bar(Pin.TOP, "toolbar") {
        if (back) icon(Words.back, "back", "back")
        text(title, "toolbar_title").fill = true
        for ((w, id) in icons) icon(w, id, id)
    }

    private fun El.tabs(r: Random, chosen: Int = 0, count: Int = 4) = bar(Pin.BOTTOM, "bottom_nav") {
        for ((i, w) in Words.tabs.shuffled(r).take(count).withIndex()) {
            kids += El(Role.TAB, word = w, id = "nav_$i", press = true, secret = "tab ${w.en}", fill = true, high = 56, selected = i == chosen)
        }
    }

    val all: List<Template> = listOf(
        Template("taxi") { r ->
            page("taxi", W("Shift", "Смена", "משמרת")) {
                top(W("Shift", "Смена", "משמרת"), Words.messages to "inbox", Words.settings to "settings")
                text(W("Good morning", "Доброе утро", "בוקר טוב"), "greeting")
                side("numbers") {
                    down("earned") {
                        text(W("Earned today", "Заработано сегодня", "הרווחת היום"))
                        say("${r.nextInt(0, 400)} ₪", "earned_value")
                    }
                    down("trips") {
                        text(W("Trips", "Поездки", "נסיעות"))
                        say("${r.nextInt(0, 30)}", "trips_value")
                    }
                }
                picture(300)
                button(Words.goOnline, "main_action", "go")
                button(W("My earnings", "Мой заработок", "ההכנסות שלי"), "earnings", "earnings")
                tabs(r)
            }
        },
        Template("chats") { r ->
            page("chats", W("Chats", "Чаты", "צ'אטים")) {
                top(W("Chats", "Чаты", "צ'אטים"), Words.search to "search", Words.more to "more")
                list("chat_list") {
                    for (p in Words.people.shuffled(r).take(r.nextInt(5, 14))) {
                        row("chat_row", "chat $p") {
                            icon(null, "avatar", press = false)
                            down {
                                say(p, "chat_name")
                                say(Words.chatter.random(r), "last_message")
                            }
                            say(time(r), "time")
                        }
                    }
                }
                float(W("New chat", "Новый чат", "צ'אט חדש"), "fab", "new chat")
                tabs(r, 1)
            }
        },
        Template("chat") { r ->
            val who = Words.people.random(r)
            page("chat", null) {
                bar(Pin.TOP, "toolbar") {
                    icon(Words.back, "back", "back")
                    down("contact") {
                        say(who, "contact_name")
                        text(W("online", "в сети", "מחובר"), "status")
                    }
                    icon(Words.call, "call", "call")
                    icon(W("Video call", "Видеозвонок", "שיחת וידאו"), "video", "video")
                }
                list("message_list") {
                    for (i in 0 until r.nextInt(3, 9)) {
                        down("message") {
                            say(Words.chatter.random(r), "message_text")
                            say(time(r), "message_time")
                        }
                    }
                }
                bar(Pin.BOTTOM, "input_bar") {
                    icon(Words.attach, "attach", "attach")
                    field(Words.typeHere, "entry", "field")
                    icon(Words.send, "send", "send")
                }
            }
        },
        Template("pick") { r ->
            page("pick", W("Send to", "Кому", "שלח אל")) {
                top(W("Send to", "Кому", "שלח אל"), Words.search to "search", back = true)
                list("contacts") {
                    for (p in Words.people.shuffled(r).take(r.nextInt(6, 16))) {
                        row("contact", "pick $p") {
                            icon(null, "photo", press = false)
                            say(p, "contact_name").fill = true
                            kids += El(Role.CHECKBOX, id = "check", check = true, wide = 48, high = 48)
                        }
                    }
                }
                bar(Pin.BOTTOM) { button(Words.send, "send_all", "send").fill = true }
            }
        },
        Template("form") { r ->
            page("form", W("New report", "Новый отчёт", "דוח חדש")) {
                top(W("New report", "Новый отчёт", "דוח חדש"), back = true)
                field(Words.name, "name", "name field")
                field(Words.city, "city", "city field")
                field(Words.phone, "phone", "phone field")
                field(Words.comment, "comment", "comment field")
                if (r.nextBoolean()) box(W("Send me a copy", "Прислать мне копию", "שלחו לי עותק"), false, "copy", "copy box")
                side {
                    button(Words.cancel, "cancel", "cancel")
                    button(Words.save, "save", "save")
                    button(Words.send, "submit", "submit")
                }
            }
        },
        Template("settings") { r ->
            page("settings", Words.settings, "com.android.settings") {
                top(Words.settings, Words.search to "search", back = true)
                list("recycler_view") {
                    for (w in Words.switches.shuffled(r).take(r.nextInt(5, 11))) toggle(w, r.nextBoolean(), "preference", "switch ${w.en}")
                    for (w in listOf(W("Storage", "Память", "אחסון"), W("About phone", "О телефоне", "מידע על הטלפון"), W("Language", "Язык", "שפה")).shuffled(r)) {
                        row("preference", "go ${w.en}") {
                            down {
                                text(w, "title")
                                say("${r.nextInt(2, 90)}%", "summary")
                            }
                        }
                    }
                }
            }
        },
        Template("feed") { r ->
            page("feed", W("Feed", "Лента", "פיד")) {
                top(W("Feed", "Лента", "פיד"), Words.search to "search", Words.messages to "inbox")
                list("feed") {
                    for (p in Words.people.shuffled(r).take(3)) {
                        down("post") {
                            side {
                                icon(null, "avatar", press = false)
                                say(p, "author").fill = true
                                button(Words.follow, "follow", "follow $p")
                            }
                            say(Words.chatter.random(r), "post_text")
                            picture(120)
                            side {
                                icon(Words.like, "like", "like $p")
                                say("${r.nextInt(1, 900)}", "likes")
                                icon(Words.comment, "comment", "comment $p")
                                icon(Words.share, "share", "share $p")
                                icon(Words.saveIt, "save", "save $p")
                            }
                        }
                    }
                }
                tabs(r)
            }
        },
        Template("profile") { r ->
            page("profile", Words.profile) {
                top(Words.profile, Words.share to "share", Words.more to "more", back = true)
                picture(140)
                say(Words.people.random(r), "display_name")
                side("numbers") {
                    say("${r.nextInt(10, 999)}", "followers")
                    text(W("followers", "подписчиков", "עוקבים"))
                }
                side("actions") {
                    button(Words.follow, "follow", "follow")
                    button(Words.message, "message", "message")
                    icon(Words.notifications, "bell", "bell")
                }
                side("tabs") {
                    kids += El(Role.TAB, word = W("Posts", "Записи", "פוסטים"), id = "tab_posts", press = true, secret = "posts", selected = true, high = 48, fill = true)
                    kids += El(Role.TAB, word = W("Photos", "Фото", "תמונות"), id = "tab_photos", press = true, secret = "photos", high = 48, fill = true)
                    kids += El(Role.TAB, word = W("Info", "Информация", "מידע"), id = "tab_info", press = true, secret = "info", high = 48, fill = true)
                }
                for (i in 0 until r.nextInt(1, 4)) say(Words.chatter.random(r), "post_text")
            }
        },
        Template("sheet") { r ->
            val sheet = El().apply {
                text(W("What next?", "Что дальше?", "מה עכשיו?"), "sheet_title")
                for ((w, s) in listOf(Words.share to "share", Words.edit to "edit", Words.pin to "pin", Words.archive to "archive", Words.delete to "delete").shuffled(r)) {
                    row("item", s) {
                        icon(null, "item_icon", press = false)
                        text(w, "item_text").fill = true
                    }
                }
            }
            page("sheet", W("Files", "Файлы", "קבצים")) {
                top(W("Files", "Файлы", "קבצים"), Words.search to "search")
                list("files") {
                    for (i in 1..6) row("file", null) { say("File $i.pdf", "file_name") }
                }
            }.apply { dialog = Dialog(sheet, null, null, sheet = true) }
        },
        Template("calendar") { r ->
            val first = r.nextInt(0, 7)
            page("calendar", W("Book a visit", "Запись", "קביעת תור")) {
                top(W("Book a visit", "Запись", "קביעת תור"), back = true)
                side("month_bar") {
                    icon(W("Previous month", "Предыдущий месяц", "חודש קודם"), "prev", "prev month")
                    text(W("December 2026", "Декабрь 2026", "דצמבר 2026"), "month").fill = true
                    icon(W("Next month", "Следующий месяц", "חודש הבא"), "next", "next month")
                }
                val cells = List(first) { El(Role.TEXT, raw = " ", wide = 54, high = 48) } +
                    (1..31).map { El(Role.BUTTON, raw = "$it", id = "day", press = true, secret = "day $it", wide = 54, high = 48) }
                grid("days", 7, cells)
                button(Words.next, "continue", "continue")
            }
        },
        Template("checkout") { r ->
            page("checkout", W("Your order", "Ваш заказ", "ההזמנה שלך")) {
                top(W("Your order", "Ваш заказ", "ההזמנה שלך"), back = true)
                for (w in Words.things.shuffled(r).take(3)) {
                    side("item") {
                        text(w, "item_name").fill = true
                        icon(W("One less", "Меньше", "פחות"), "minus", "less ${w.en}")
                        say("${r.nextInt(1, 5)}", "count")
                        icon(W("One more", "Больше", "עוד"), "plus", "more ${w.en}")
                    }
                }
                button(W("Add a note", "Добавить комментарий", "הוסף הערה"), "note", "note")
                side("sum") {
                    text(Words.total).fill = true
                    say("${r.nextInt(20, 300)} ₪", "sum_value")
                }
                bar(Pin.BOTTOM) { button(Words.pay, "pay", "pay order").fill = true }
            }
        },
        Template("login") { _ ->
            page("login", Words.logIn) {
                text(W("Welcome back", "С возвращением", "ברוך שובך"), "headline")
                field(Words.email, "email", "email field")
                field(Words.password, "password", null, password = true)
                button(Words.logIn, "login", "log in")
                button(W("Forgot password?", "Забыли пароль?", "שכחת סיסמה?"), "forgot", "forgot")
                button(W("Create account", "Создать аккаунт", "צור חשבון"), "create", "create")
            }
        },
        Template("product") { r ->
            page("product", null) {
                bar(Pin.TOP, "toolbar") {
                    icon(Words.back, "back", "back")
                    say("Shop", "toolbar_title").fill = true
                    icon(W("Cart", "Корзина", "עגלה"), "cart", "cart")
                }
                picture(260)
                text(Words.things.random(r), "product_name")
                say("${r.nextInt(10, 500)}.90 ₪", "price")
                side("actions") {
                    icon(Words.saveIt, "wish", "wish")
                    icon(Words.share, "share", "share")
                }
                button(W("Reviews (12)", "Отзывы (12)", "ביקורות (12)"), "reviews", "reviews")
                bar(Pin.BOTTOM) {
                    button(W("Add to cart", "В корзину", "הוסף לעגלה"), "add_to_cart", "add to cart").fill = true
                    button(Words.buy, "buy", "pay product").fill = true
                }
            }
        },
        Template("player") { r ->
            page("player", null) {
                bar(Pin.TOP) {
                    icon(Words.back, "back", "back")
                    text(W("Now playing", "Сейчас играет", "מתנגן עכשיו"), "headline").fill = true
                    icon(Words.more, "more", "more")
                }
                picture(300)
                text(Words.things.random(r), "track_title")
                say(Words.people.random(r), "artist")
                side("controls") {
                    icon(W("Shuffle", "Перемешать", "ערבב"), "shuffle", "shuffle")
                    icon(W("Previous", "Предыдущая", "הקודם"), "previous", "previous")
                    icon(Words.play, "play_pause", "play")
                    icon(W("Next", "Следующая", "הבא"), "next", "next")
                    icon(W("Repeat", "Повтор", "חזור על"), "repeat", "repeat")
                }
                side {
                    say("${r.nextInt(0, 3)}:${r.nextInt(10, 59)}", "position").fill = true
                    say("${r.nextInt(3, 6)}:${r.nextInt(10, 59)}", "duration")
                }
            }
        },
        Template("alarms") { r ->
            page("alarms", W("Alarm", "Будильник", "שעון מעורר"), "com.android.deskclock") {
                top(W("Alarm", "Будильник", "שעון מעורר"), Words.more to "more")
                list("alarm_list") {
                    for (t in (1..r.nextInt(2, 6)).map { "%02d:%02d".format(5 + it, r.nextInt(0, 12) * 5) }) {
                        row("alarm", "alarm $t") {
                            down {
                                say(t, "digital_clock")
                                text(W("Every day", "Каждый день", "כל יום"), "days")
                            }
                            kids += El(Role.SWITCH, id = "onoff", check = true, on = r.nextBoolean(), press = true, secret = "alarm switch $t", wide = 56, high = 48)
                        }
                    }
                }
                float(W("Add alarm", "Добавить будильник", "הוסף שעון מעורר"), "fab", "add alarm")
                tabs(r)
            }
        },
        Template("mail") { r ->
            page("mail", W("Inbox", "Входящие", "דואר נכנס")) {
                bar(Pin.TOP) {
                    icon(W("Open menu", "Открыть меню", "פתח תפריט"), "menu", "menu")
                    field(W("Search in mail", "Поиск в почте", "חיפוש בדואר"), "search", "search field")
                }
                text(W("Inbox (${r.nextInt(1, 40)})", "Входящие (${r.nextInt(1, 40)})", "דואר נכנס (${r.nextInt(1, 40)})"), "folder")
                list("mail_list") {
                    for (p in Words.people.shuffled(r).take(r.nextInt(4, 10))) {
                        row("mail", "mail $p") {
                            down {
                                say(p, "sender")
                                say(Words.chatter.random(r), "subject")
                                say(Words.chatter.random(r), "snippet")
                            }
                            icon(W("Star", "Отметить", "סמן בכוכב"), "star", "star $p")
                        }
                    }
                }
                float(W("Compose", "Написать письмо", "כתוב הודעה"), "compose", "compose")
            }
        },
        Template("write") { r ->
            page("write", W("Compose", "Новое письмо", "הודעה חדשה")) {
                top(W("Compose", "Новое письмо", "הודעה חדשה"), Words.attach to "attach", Words.send to "send", back = true)
                field(W("To", "Кому", "אל"), "to", "to field")
                field(W("Subject", "Тема", "נושא"), "subject", "subject field")
                field(W("Compose email", "Текст письма", "תוכן ההודעה"), "body", "body field").high = if (r.nextBoolean()) 240 else 120
            }
        },
        Template("notes") { r ->
            page("notes", W("Notes", "Заметки", "פתקים")) {
                top(W("Notes", "Заметки", "פתקים"), Words.search to "search", Words.sort to "sort")
                val cells = Words.things.shuffled(r).take(6).map { w ->
                    El(id = "note", press = true, secret = "note ${w.en}", pad = 10, fill = true, high = 0).apply {
                        text(w, "note_title")
                        say(Words.chatter.random(r), "note_text")
                    }
                }
                grid("notes_grid", 2, cells)
                float(W("New note", "Новая заметка", "פתק חדש"), "add", "new note")
            }
        },
        Template("clinic") { r ->
            page("clinic", W("My clinic", "Моя клиника", "המרפאה שלי")) {
                top(W("My clinic", "Моя клиника", "המרפאה שלי"), Words.notifications to "bell")
                text(W("Next visit", "Ближайший приём", "התור הבא"), "headline")
                say("${r.nextInt(1, 28)}.01.2027 ${time(r)}", "visit_time")
                for (w in listOf(
                    W("Book a visit", "Записаться на приём", "קביעת תור"),
                    W("Lab results", "Результаты анализов", "תוצאות בדיקות"),
                    W("Prescriptions", "Рецепты", "מרשמים"),
                    W("My doctors", "Мои врачи", "הרופאים שלי"),
                    W("Forms", "Справки", "טפסים"),
                ).shuffled(r)) {
                    row("entry", "clinic ${w.en}") {
                        icon(null, "entry_icon", press = false)
                        text(w, "entry_text").fill = true
                    }
                }
            }
        },
        Template("shop floor") { r ->
            page("floor", W("Evening report", "Вечерний отчёт", "דוח ערב")) {
                top(W("Evening report", "Вечерний отчёт", "דוח ערב"), back = true)
                for (w in listOf(W("Cash", "Касса", "קופה"), W("Fridge", "Холодильник", "מקרר"), W("Floor", "Зал", "רצפה"), W("Door", "Дверь", "דלת")).shuffled(r)) {
                    side("line") {
                        text(w, "line_name").fill = true
                        kids += El(Role.RADIO, word = Words.yes, id = "yes", check = true, press = true, secret = "yes ${w.en}", wide = 80, high = 48)
                        kids += El(Role.RADIO, word = Words.no, id = "no", check = true, press = true, secret = "no ${w.en}", wide = 80, high = 48)
                    }
                }
                field(Words.comment, "comment", "comment field")
                button(W("Send report", "Отправить отчёт", "שלח דוח"), "submit", "send report")
            }
        },
        Template("podcast") { r ->
            page("podcast", null) {
                bar(Pin.TOP) {
                    icon(Words.back, "back", "back")
                    say("Morning Radio", "podcast_title").fill = true
                    icon(Words.search, "search", "search")
                }
                button(W("Subscribe for free", "Слушать бесплатно", "האזן בחינם"), "listen", null).press = false
                list("episodes") {
                    val top = r.nextInt(80, 300)
                    for (i in 0 until r.nextInt(4, 9)) {
                        row("episode", "episode ${top - i}") {
                            down {
                                say("${top - i}. ${Words.chatter.random(r)}", "episode_title")
                                say("${r.nextInt(12, 80)} min", "episode_length")
                            }
                            icon(Words.download, "download", "download ${top - i}")
                            icon(Words.play, "play", "play ${top - i}")
                        }
                    }
                }
            }
        },
        Template("hotspot") { r ->
            page("hotspot", W("Hotspot", "Точка доступа", "נקודה חמה"), "com.android.settings") {
                top(W("Hotspot", "Точка доступа", "נקודה חמה"), back = true)
                toggle(W("Use Wi-Fi hotspot", "Использовать точку доступа Wi-Fi", "שימוש בנקודה חמה"), r.nextBoolean(), "main_switch", "main switch")
                for (w in listOf(W("Hotspot name", "Название точки доступа", "שם הנקודה החמה"), W("Security", "Защита", "אבטחה"))) {
                    row("preference", "go ${w.en}") {
                        down {
                            text(w, "title")
                            say("AndroidAP_${r.nextInt(1000, 9999)}", "summary")
                        }
                    }
                }
                toggle(W("Turn off automatically", "Отключать автоматически", "כיבוי אוטומטי"), r.nextBoolean(), "preference", "auto off")
            }
        },
        Template("gallery") { r ->
            page("gallery", W("Photos", "Фото", "תמונות")) {
                top(W("Photos", "Фото", "תמונות"), Words.search to "search", Words.more to "more")
                val cells = (1..12).map {
                    El(Role.IMAGE, desc = W("Photo ${r.nextInt(1, 28)} Dec ${time(r)}", "Фото ${r.nextInt(1, 28)} дек. ${time(r)}"), id = "photo", press = true, secret = "photo $it", wide = 130, high = 130)
                }
                grid("photo_grid", 3, cells)
                tabs(r)
            }
        },
        Template("dialer") { r ->
            page("dialer", W("Phone", "Телефон", "טלפון"), "com.android.dialer") {
                say(if (r.nextBoolean()) "" else "0${r.nextInt(50, 59)} ${r.nextInt(100, 999)}", "digits")
                val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
                grid("dialpad", 3, keys.map { El(Role.BUTTON, raw = it, id = "key", press = true, secret = "key $it", wide = 120, high = 64) })
                button(Words.call, "dial", "dial")
                tabs(r)
            }
        },
        Template("todo") { r ->
            page("todo", W("My day", "Мой день", "היום שלי")) {
                top(W("My day", "Мой день", "היום שלי"), Words.more to "more")
                say("Friday, December ${r.nextInt(1, 28)}", "date")
                list("tasks") {
                    for (w in Words.things.shuffled(r).take(r.nextInt(3, 8))) {
                        row("task", "task ${w.en}") {
                            kids += El(Role.CHECKBOX, id = "check", check = true, on = r.nextInt(4) == 0, press = true, secret = "check ${w.en}", wide = 48, high = 48)
                            text(w, "task_title").fill = true
                        }
                    }
                }
                button(W("Add a task", "Добавить задачу", "הוסף משימה"), "add_task", "add task")
            }
        },
        Template("shorts") { r ->
            page("shorts", null) {
                picture(500)
                side("caption") {
                    down {
                        say("@${Words.people.random(r).lowercase()}", "author")
                        say(Words.chatter.random(r), "caption_text")
                    }
                    down("buttons", fill = false) {
                        icon(Words.like, "like", "like")
                        icon(Words.comment, "comment", "comment")
                        icon(Words.share, "share", "share")
                        icon(null, "sound", "sound")
                    }
                }
                tabs(r, 2, 5)
            }
        },
        Template("group") { r ->
            page("group", W("Group info", "О группе", "פרטי הקבוצה")) {
                top(W("Group info", "О группе", "פרטי הקבוצה"), Words.edit to "edit", back = true)
                side("actions") {
                    button(Words.mute, "mute", "mute")
                    button(Words.search, "search", "search")
                    button(Words.leave, "leave", "leave")
                }
                text(W("Members", "Участники", "חברים"), "members_title")
                list("members") {
                    for (p in Words.people.shuffled(r).take(r.nextInt(3, 9))) {
                        row("member", "member $p") {
                            icon(null, "avatar", press = false)
                            say(p, "member_name").fill = true
                            if (r.nextInt(4) == 0) text(W("admin", "админ", "מנהל"), "role")
                        }
                    }
                }
            }
        },
        Template("language") { r ->
            page("language", W("Language", "Язык", "שפה")) {
                top(W("Language", "Язык", "שפה"), back = true)
                list("languages") {
                    val all = listOf("English", "Русский", "עברית", "Українська", "Deutsch", "Français", "Español", "العربية", "Polski", "Türkçe")
                    val on = all.random(r)
                    for (l in all.shuffled(r)) box(W(l), l == on, "language", "language $l", Role.RADIO)
                }
                bar(Pin.BOTTOM) { button(Words.done, "done", "done").fill = true }
            }
        },
        Template("poll") { r ->
            page("poll", W("Weekly survey", "Опрос недели", "סקר שבועי")) {
                text(W("How was your day?", "Как прошёл день?", "איך היה היום?"), "question")
                for (w in listOf(W("Good", "Хорошо", "טוב"), W("Normal", "Нормально", "רגיל"), W("Bad", "Плохо", "רע"), W("Very good", "Очень хорошо", "טוב מאוד")).shuffled(r)) {
                    box(w, false, "answer", "answer ${w.en}", Role.RADIO)
                }
                button(Words.next, "next", "next")
                text(W("Question ${r.nextInt(1, 5)} of 5", "Вопрос ${r.nextInt(1, 5)} из 5", "שאלה ${r.nextInt(1, 5)} מתוך 5"), "progress")
            }
        },
        Template("delivery") { r ->
            page("delivery", W("Orders", "Заказы", "הזמנות")) {
                top(W("Orders", "Заказы", "הזמנות"), Words.filter to "filter")
                list("orders") {
                    val n = r.nextInt(1000, 9000)
                    for (i in 0 until r.nextInt(2, 6)) {
                        row("order", "order ${n + i}") {
                            down {
                                say("#${n + i}", "order_number")
                                say("${Words.people.random(r)}, ${r.nextInt(1, 90)} km", "order_info")
                            }
                            button(Words.accept, "accept", "accept ${n + i}")
                            button(Words.decline, "decline", "decline ${n + i}")
                        }
                    }
                }
                tabs(r)
            }
        },
        Template("home of things") { r ->
            page("things", W("My home", "Мой дом", "הבית שלי")) {
                top(W("My home", "Мой дом", "הבית שלי"), Words.add to "add")
                val cells = listOf(
                    W("Lamp", "Лампа", "מנורה"),
                    W("Heater", "Обогреватель", "תנור"),
                    W("Fan", "Вентилятор", "מאוורר"),
                    W("Speaker", "Колонка", "רמקול"),
                    W("Kettle", "Чайник", "קומקום"),
                    W("TV", "Телевизор", "טלוויזיה"),
                ).shuffled(r).map { w ->
                    El(id = "tile", press = true, secret = "tile ${w.en}", pad = 10, fill = true).apply {
                        text(w, "tile_name")
                        text(if (r.nextBoolean()) W("On", "Вкл.", "דולק") else W("Off", "Выкл.", "כבוי"), "tile_state")
                    }
                }
                grid("tiles", 2, cells)
            }
        },
        Template("clock in") { r ->
            page("work", W("Work time", "Рабочее время", "שעות עבודה")) {
                top(W("Work time", "Рабочее время", "שעות עבודה"), Words.more to "more")
                say(time(r), "now")
                text(W("You are not at work", "Вы не на работе", "אינך בעבודה"), "state")
                button(Words.checkIn, "clock", "clock")
                button(W("My hours", "Мои часы", "השעות שלי"), "hours", "hours")
                button(W("Ask for a day off", "Попросить выходной", "בקשת חופש"), "day_off", "day off")
            }
        },
        Template("timer") { r ->
            page("timer", W("Timer", "Таймер", "טיימר"), "com.android.deskclock") {
                top(W("Timer", "Таймер", "טיימר"))
                say("00:${r.nextInt(10, 59)}:00", "timer_time")
                grid("keys", 3, (1..9).map { El(Role.BUTTON, raw = "$it", id = "digit", press = true, secret = "digit $it", wide = 110, high = 56) })
                button(Words.start, "start", "start")
                button(Words.delete, "delete", "delete")
                tabs(r, 1)
            }
        },
        Template("invite") { r ->
            page("invite", W("Invitations", "Приглашения", "הזמנות")) {
                top(W("Invitations", "Приглашения", "הזמנות"), back = true)
                for (p in Words.people.shuffled(r).take(r.nextInt(2, 5))) {
                    down("card") {
                        say(p, "inviter")
                        text(W("wants to meet you", "хочет встретиться", "רוצה להיפגש"), "invite_text")
                        side {
                            button(Words.accept, "accept", "accept $p")
                            button(Words.decline, "decline", "decline $p")
                        }
                    }
                }
            }
        },
        Template("web form", { r ->
            page("web", W("City service", "Городская служба", "שירות עירוני"), "com.browser") {
                text(W("Report a problem", "Сообщить о проблеме", "דיווח על בעיה"), "h1")
                field(Words.name, "name", "name field")
                field(Words.email, "email", "email field")
                field(W("What happened?", "Что случилось?", "מה קרה?"), "text", "text field")
                box(W("I agree to be contacted", "Можно связаться со мной", "אפשר ליצור איתי קשר"), false, "agree", "agree")
                button(W("Submit request", "Отправить заявку", "שלח בקשה"), "submit", "submit")
                side {
                    button(W("Help", "Помощь", "עזרה"), null, "help")
                    button(W("Contacts", "Контакты", "צור קשר"), null, "contacts")
                    button(W("Map", "Карта", "מפה"), null, "map")
                }
            }.apply { toolkit = Toolkit.WEB }
        }),
        Template("news") { r ->
            page("news", W("News", "Новости", "חדשות"), "com.browser") {
                text(W("News", "Новости", "חדשות"), "h1")
                side("nav") {
                    for (w in listOf(W("World", "В мире", "עולם"), W("Sport", "Спорт", "ספורט"), W("Weather", "Погода", "מזג אוויר"))) button(w, null, "nav ${w.en}")
                }
                for (w in Words.things.shuffled(r).take(4)) {
                    down("article") {
                        button(w, null, "article ${w.en}")
                        say(Words.chatter.random(r))
                    }
                }
                button(W("More news", "Ещё новости", "עוד חדשות"), "more", "more")
            }.apply { toolkit = Toolkit.WEB }
        },
        Template("download") { r ->
            page("files", W("Downloads", "Загрузки", "הורדות")) {
                top(W("Downloads", "Загрузки", "הורדות"), Words.search to "search", Words.more to "more")
                list("downloads") {
                    for (i in (1..20).shuffled(r).take(r.nextInt(3, 9))) {
                        row("download", "file $i") {
                            icon(null, "type", press = false)
                            down {
                                say("report_$i.pdf", "file_name")
                                say("${r.nextInt(10, 900)} KB, ${r.nextInt(1, 28)} Dec", "file_info")
                            }
                            icon(Words.more, "file_more", "menu $i")
                        }
                    }
                }
            }
        },
        Template("bus") { r ->
            page("bus", W("Buses", "Автобусы", "אוטובוסים")) {
                top(W("Buses", "Автобусы", "אוטובוסים"), Words.saveIt to "star")
                field(W("Where to?", "Куда?", "לאן?"), "to", "to field")
                list("lines") {
                    for (n in listOf(5, 18, 25, 61, 70, 142, 189).shuffled(r).take(5)) {
                        row("line", "line $n") {
                            say("$n", "line_number")
                            down {
                                say(Words.people.random(r), "line_goal")
                                say("${r.nextInt(1, 25)} min", "line_time")
                            }
                        }
                    }
                }
                tabs(r)
            }
        },
        Template("recipe") { r ->
            page("recipe", W("Recipe", "Рецепт", "מתכון")) {
                top(W("Recipe", "Рецепт", "מתכון"), Words.share to "share", back = true)
                picture(200)
                text(W("Pancakes", "Блины", "פנקייקים"), "recipe_name")
                side {
                    button(Words.start, "start_cooking", "start cooking")
                    button(Words.saveIt, "save", "save")
                }
                for (i in 1..r.nextInt(2, 6)) box(W("Step $i", "Шаг $i", "שלב $i"), false, "step", "step $i")
            }
        },
        Template("keep awake") { r ->
            page("player2", W("Radio", "Радио", "רדיו")) {
                top(W("Radio", "Радио", "רדיו"))
                list("stations") {
                    for (n in listOf("88 FM", "Kan Bet", "Jazz 24", "Радио 7", "Galgalatz", "Rock 91").shuffled(r)) {
                        row("station", "station $n") {
                            say(n, "station_name").fill = true
                            icon(Words.saveIt, "fav", "fav $n")
                        }
                    }
                }
                bar(Pin.BOTTOM, "mini_player") {
                    text(W("Nothing is playing", "Ничего не играет", "לא מתנגן כלום"), "playing").fill = true
                    icon(Words.play, "mini_play", "mini play")
                }
            }
        },
    )
}
