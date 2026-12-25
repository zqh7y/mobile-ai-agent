package com.zqh7y.showonce.bench.pages

import com.zqh7y.showonce.model.Role
import kotlin.random.Random

/**
 * The second holdout. Written without looking at the brain, and opened as rarely as possible. The first
 * holdout was opened on 2026-12-25 to find mistakes, so its numbers are no longer a fair exam.
 */
object Fresh {
    private fun page(name: String, title: W?, pkg: String = "com.app.$name", make: El.() -> Unit): Page = Page(name, pkg, title, El().apply(make))

    private fun clock(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    /** Russian counts in three ways: 1 билет, 2 билета, 5 билетов. */
    private fun ru(n: Int, one: String, two: String, five: String): String = "$n " + when {
        n % 10 == 1 && n % 100 != 11 -> one
        n % 10 in 2..4 && n % 100 !in 12..14 -> two
        else -> five
    }

    /** Takes some families of nearly equal names, so that every page has names that are easy to mix up. */
    private fun <T> List<List<T>>.mixed(r: Random, families: Int): List<T> = shuffled(r).take(families).flatten().shuffled(r)

    /** A card drawn by hand. It is not a row of a list. */
    private fun El.card(id: String?, make: El.() -> Unit): El = down(id, make = make).apply { pad = 12 }

    /** A button whose name is never translated: a time, a price, a number, a person. */
    private fun El.key(name: String, id: String?, secret: String?): El =
        El(Role.BUTTON, raw = name, id = id, press = true, secret = secret, pad = 12).also { kids += it }

    private fun El.tab(word: W, id: String?, secret: String, open: Boolean): El =
        El(Role.TAB, word = word, id = id, press = true, secret = secret, pad = 12, high = 48, selected = open).also { kids += it }

    /** The bottom navigation. The first page is open. */
    private fun El.nav(id: String?, vararg pages: W) = bar(Pin.BOTTOM, "navigation") {
        for ((i, w) in pages.withIndex()) {
            tab(w, id, "tab ${w.en}", open = i == 0).apply {
                fill = true
                high = 56
            }
        }
    }

    /** An ad that stands between the rows. Nobody shows it on purpose, so its button has no secret. */
    private fun ad(id: String, line: W, press: W): El = El(id = id, flow = Flow.SIDE, fill = true, pad = 12, foreign = true).apply {
        down {
            text(Words.sponsored)
            text(line)
        }
        button(press)
    }

    /** One comment with its own buttons, [h] hours old. [key] tells two comments of the same person apart. */
    private fun El.comment(r: Random, who: String, key: String, said: String, h: Int, emoji: Boolean, answers: Int = 0): El = down("comment") {
        side {
            icon(null, "comment_photo", "photo $key")
            down {
                side {
                    say(who, "comment_author")
                    text(W("$h h ago", "$h ч назад", "לפני $h שע'"), "comment_age")
                }
                say(said, "comment_text")
            }
        }
        side("comment_actions") {
            val likes = r.nextInt(2, 400)
            if (emoji) {
                key("👍 $likes", "comment_like", "like $key")
            } else {
                icon(Words.like, "comment_like", "like $key")
                say("$likes", "comment_likes")
            }
            button(Vocab.reply, "comment_reply", "reply $key")
            icon(null, "comment_more", "more $key")
        }
        if (answers > 0) {
            side {
                button(Vocab.answers, "comment_answers", "answers $key")
                say("$answers", "comment_answer_count")
            }
        }
    }

    /** A place on the map with its buttons. An ad looks the same, only a small word is different. */
    private fun El.found(r: Random, name: W, id: String, isAd: Boolean = false): El = card(id) {
        side(id) {
            text(name, id).apply {
                fill = true
                high = 40
                press = true
                if (!isAd) secret = "place ${name.en}"
            }
            if (isAd) text(Vocab.ad, id)
        }
        side(id) {
            val m = r.nextInt(12, 95) * 10
            say("${r.nextInt(3, 5)}.${r.nextInt(0, 10)} (${r.nextInt(3, 900)})", id).fill = true
            text(W("$m m", "$m м", "$m מ'"), id)
        }
        text(if (r.nextInt(4) == 0) Vocab.closed else Vocab.openTill.random(r), id)
        side(id) {
            button(Vocab.way, id, "way ${name.en}".takeUnless { isAd })
            button(Words.call, id, "call ${name.en}".takeUnless { isAd })
            button(Vocab.keep, id, "keep ${name.en}".takeUnless { isAd })
        }
    }.apply { foreign = isAd }

    val all: List<Template> = listOf(
        Template("weather places") { r ->
            page("weather", Vocab.places) {
                bar(Pin.TOP, "app_bar") {
                    icon(Words.back, null, "back")
                    text(Vocab.places).fill = true
                    icon(W("Edit list", "Изменить список", "עריכת הרשימה"), "action_edit", "edit list")
                }
                field(W("Add a city", "Добавить город", "הוספת עיר"), "search_src_text", "city field")
                list("location_list") {
                    row("location_item", "place here") {
                        val (sky, degrees) = Vocab.sky.random(r)
                        down {
                            text(W("My location", "Моё местоположение", "המיקום שלי"), "location_name")
                            text(sky, "condition")
                        }
                        say("${degrees.random(r)}°", "temperature")
                    }
                    for (w in Vocab.cities.mixed(r, r.nextInt(3, 5))) {
                        row("location_item", "place ${w.en}") {
                            val (sky, degrees) = Vocab.sky.random(r)
                            down {
                                text(w, "location_name")
                                text(sky, "condition")
                                if (r.nextInt(5) == 0) text(W("Strong wind warning", "Осторожно, сильный ветер", "אזהרה: רוחות חזקות"), "warning")
                            }
                            say("${degrees.random(r)}°", "temperature")
                            icon(Vocab.removePlace, "btn_remove", "remove ${w.en}")
                        }
                    }
                    val line = W("Umbrellas the wind can't break", "Зонты, которые не ломает ветер", "מטריות שהרוח לא שוברת")
                    kids.add(r.nextInt(1, 4), ad("native_ad", line, W("Learn more", "Подробнее", "לפרטים")))
                }
            }
        },
        Template("train times") { r ->
            val (from, to) = Vocab.stations.shuffled(r)
            val first = r.nextInt(5 * 60, 13 * 60)
            val every = listOf(20, 30, 37, 60).random(r)
            val long = r.nextInt(65, 130)
            page("trains", null) {
                bar(Pin.TOP, "lay_header") {
                    icon(Words.back, "img_back", "back")
                    text(W("Timetable", "Расписание", "לוח זמנים"), "txt_title").fill = true
                    icon(Words.saveIt, "img_star", "save route")
                }
                side("lay_route") {
                    down {
                        for ((label, station) in listOf(W("From", "Откуда", "מוצא") to from, W("To", "Куда", "יעד") to to)) {
                            row("lay_station", "station ${label.en}") {
                                text(label, "txt_label")
                                text(station, "txt_station").fill = true
                            }
                        }
                    }
                    icon(null, "img_swap", "swap")
                }
                side("lay_days") {
                    button(Words.today, "btn_day", "day today").selected = true
                    button(Vocab.tomorrow, "btn_day", "day tomorrow")
                    button(W("Sun 27 Dec", "Вс 27 дек.", "ראשון 27 בדצמ'"), "btn_day", "day 27")
                }
                list("rec_trips") {
                    button(W("Earlier trains", "Более ранние", "רכבות מוקדמות יותר"), "btn_page", "earlier")
                    for (i in 0 until r.nextInt(5, 10)) {
                        val t = clock(first + i * every)
                        row("lay_trip", "train $t") {
                            down {
                                side {
                                    say(t, "txt_departure")
                                    say("–")
                                    say(clock(first + i * every + long), "txt_arrival")
                                }
                                text(if (r.nextInt(3) == 0) Vocab.oneChange else Vocab.direct(long), "txt_info")
                                if (r.nextInt(6) == 0) text(W("8 min late", "Опаздывает на 8 мин", "איחור של 8 דק'"), "txt_delay")
                            }
                            icon(Vocab.remind, "img_bell", "remind $t")
                            if (r.nextInt(6) == 0) {
                                button(Vocab.soldOut, "btn_price").enabled = false
                            } else {
                                key("${r.nextInt(18, 60)} ₪", "btn_price", "pay $t")
                            }
                        }
                    }
                    button(W("Later trains", "Более поздние", "רכבות מאוחרות יותר"), "btn_page", "later")
                }
            }
        },
        Template("school diary") { r ->
            val spoken = r.nextBoolean()
            page("diary", Vocab.diary) {
                bar(Pin.TOP, "toolbar") {
                    icon(null, "btnMenu", "menu")
                    text(Vocab.diary, "tvTitle").fill = true
                    key(Vocab.children.flatten().random(r), "btnChild", "child")
                }
                side("dayBar") {
                    icon(Vocab.dayBefore.takeIf { spoken }, "btnPrev", "day before")
                    text(W("Friday, 25 Dec", "Пятница, 25 декабря", "יום שישי, 25 בדצמבר"), "tvDate").fill = true
                    icon(Vocab.dayAfter.takeIf { spoken }, "btnNext", "day after")
                }
                val homework = Vocab.homework(r).iterator()
                for ((i, w) in Vocab.subjects.mixed(r, r.nextInt(3, 5)).withIndex()) {
                    card("lessonCard") {
                        side {
                            say("${i + 1}", "tvNumber")
                            text(w, "tvSubject").fill = true
                            if (r.nextInt(3) == 0) say("${r.nextInt(3, 6)}", "tvMark")
                        }
                        text(homework.next(), "tvHomework")
                        side {
                            box(Vocab.homeworkDone, r.nextBoolean(), "cbDone", "done ${w.en}")
                            if (r.nextInt(3) == 0) icon(Vocab.file, "btnFile", "file ${w.en}")
                            icon(null, "btnAsk", "ask ${w.en}")
                        }
                    }
                }
                nav("navItem", Vocab.diary, W("Marks", "Оценки", "ציונים"), W("Timetable", "Расписание", "מערכת"), W("Chat", "Чат", "צ'אט"))
            }
        },
        Template("habit counters") { r ->
            page("habits", Words.today) {
                bar(Pin.TOP) {
                    text(Words.today, "title").fill = true
                    icon(W("Statistics", "Статистика", "סטטיסטיקה"), "chart", "statistics")
                }
                side("week") {
                    for (d in 22..28) {
                        key("$d", "day", "day $d").apply {
                            fill = true
                            selected = d == 25
                        }
                    }
                }
                val counted = Vocab.counted.shuffled(r).take(r.nextInt(3, 6))
                val ticked = Vocab.ticked.shuffled(r).take(if (counted.size % 2 == 0) 2 else 1)
                val size = counted.size + ticked.size
                val n = r.nextInt(1, size)
                text(W("$n of $size done", "Готово $n из $size", "הושלמו $n מתוך $size"), "summary")
                val cells = counted.map { (w, goal, most) ->
                    El(id = "habit_card", fill = true, pad = 12).apply {
                        text(w, "habit_name")
                        text(goal, "habit_goal")
                        side {
                            key("−", "step", "less ${w.en}").wide = 48
                            say("${r.nextInt(0, most + 1)}", "habit_value").fill = true
                            key("+", "step", "more ${w.en}").wide = 48
                        }
                    }
                } + ticked.map { w ->
                    El(id = "habit_card", fill = true, pad = 12).apply {
                        val days = r.nextInt(2, 40)
                        text(w, "habit_name")
                        text(W("every day", "каждый день", "כל יום"), "habit_goal")
                        side {
                            box(Vocab.tick, r.nextBoolean(), "habit_check", "tick ${w.en}")
                            text(W("$days days", ru(days, "день", "дня", "дней"), "$days ימים"), "habit_streak")
                        }
                    }
                }
                grid("habit_grid", 2, cells.shuffled(r))
                float(W("New habit", "Новая привычка", "הרגל חדש"), "fab", "new habit")
                nav(null, Words.today, W("Progress", "Прогресс", "התקדמות"), Words.settings)
            }
        },
        Template("cinema seats") { r ->
            // Half of the apps say "Row 3, seat 4". In the others only the letter at the beginning of the line tells the row.
            val spoken = r.nextBoolean()
            val seats = r.nextInt(7, 10)
            val lines = r.nextInt(6, 10)
            val free = (1..lines).flatMap { line -> (1..seats).map { line to it } }.filter { r.nextInt(3) != 0 }
            val mine = free.shuffled(r).take(r.nextInt(2, 5))
            page("cinema", W("Choose seats", "Выберите места", "בחירת מושבים")) {
                bar(Pin.TOP, "toolbar") {
                    icon(Words.back, "back", "back")
                    down {
                        text(Vocab.films.random(r), "film")
                        text(W("Today 20:15, hall 3", "Сегодня 20:15, зал 3", "היום 20:15, אולם 3"), "show")
                    }
                    icon(null, "hall_info", "hall info")
                }
                side("legend") {
                    for (w in listOf(Vocab.free, W("Taken", "Занято", "תפוס"), W("Your choice", "Ваш выбор", "הבחירה שלך"))) text(w).fill = true
                }
                text(W("Screen", "Экран", "מסך"), "screen")
                val cells = (1..lines).flatMap { line ->
                    val letter = 'A' + line - 1
                    listOfNotNull(El(Role.TEXT, raw = "$letter", wide = 27, high = 40).takeUnless { spoken }) + (1..seats).map { n ->
                        val spot = line to n
                        El(Role.BUTTON, id = "seat", press = true, enabled = spot in free, selected = spot in mine, wide = 380 / seats, high = 40).apply {
                            if (spoken) desc = Vocab.seat(line, n, enabled)
                            // A taken seat is only a grey square. It has no number.
                            if (!spoken && enabled) raw = "$n"
                            if (enabled) secret = if (spoken) "seat $line-$n" else "seat $letter$n"
                        }
                    }
                }
                grid("hall", if (spoken) seats else seats + 1, cells)
                side("zoom") {
                    icon(W("Zoom out", "Уменьшить", "הקטנה"), "zoom_out", "zoom out")
                    icon(W("Zoom in", "Увеличить", "הגדלה"), "zoom_in", "zoom in")
                }
                bar(Pin.BOTTOM, "basket") {
                    val n = mine.size
                    down {
                        text(W("$n tickets", ru(n, "билет", "билета", "билетов"), "$n כרטיסים"), "ticket_count")
                        say("${n * 39} ₪", "ticket_sum")
                    }
                    button(W("Buy tickets", "Купить билеты", "רכישת כרטיסים"), "buy", "pay seats")
                }
            }
        },
        Template("laundry slots") { r ->
            val first = listOf(6 * 60, 7 * 60, 7 * 60 + 30).random(r)
            val long = listOf(60, 90, 120).random(r)
            val mine = r.nextInt(0, 6)
            page("laundry", Vocab.laundry) {
                bar(Pin.TOP) {
                    text(Vocab.laundry).fill = true
                    icon(null, "info", "rules")
                }
                side("machines") {
                    for ((i, w) in Vocab.machines.withIndex()) tab(w, "machine", "machine ${w.en}", open = i == 0).fill = true
                }
                side("days") {
                    button(Words.today, null, "day today").selected = true
                    button(Vocab.tomorrow, null, "day tomorrow")
                    button(W("Sun 27", "Вс 27", "ראשון 27"), null, "day 27")
                }
                list("slots") {
                    for (i in 0 until minOf(r.nextInt(6, 11), (23 * 60 - first) / long)) {
                        row("slot") {
                            val t = clock(first + i * long)
                            val taken = i != mine && r.nextInt(3) == 0
                            val state = when {
                                taken -> Vocab.taken(r.nextInt(1, 60))
                                i == mine -> Vocab.yourSlot
                                else -> Vocab.free
                            }
                            down {
                                say("$t – ${clock(first + (i + 1) * long)}", "slot_time")
                                text(state, "slot_state")
                            }
                            when {
                                taken -> button(Vocab.book, "slot_button").enabled = false
                                i == mine -> button(Vocab.unbook, "slot_button", "book $t")
                                else -> button(Vocab.book, "slot_button", "book $t")
                            }
                        }
                    }
                }
                nav("nav_label", W("Slots", "Запись", "תורים"), W("My bookings", "Мои записи", "ההזמנות שלי"), W("Help", "Помощь", "עזרה"))
            }
        },
        Template("kindergarten") { r ->
            page("kids", Vocab.group) {
                bar(Pin.TOP, "toolbar") {
                    text(Vocab.group, "toolbar_title").fill = true
                    icon(W("Calendar", "Календарь", "יומן"), "action_calendar", "calendar")
                    icon(null, "action_overflow", "overflow")
                }
                val children = Vocab.children.mixed(r, r.nextInt(3, 7))
                val here = children.filter { r.nextInt(3) == 0 }
                side("summary") {
                    val (n, all) = here.size to children.size
                    text(W("Here: $n of $all", "Сегодня: $n из $all", "נוכחים: $n מתוך $all"), "text1").fill = true
                    button(W("All are here", "Все пришли", "כולם הגיעו"), "button", "everybody")
                }
                list("children") {
                    for (name in children) {
                        row("child", "child $name") {
                            icon(null, "photo", press = false)
                            down {
                                val m = r.nextInt(10, 60)
                                say(name, "text1")
                                text(if (name in here) W("Here since 7:$m", "Здесь с 7:$m", "כאן מ-7:$m") else Vocab.notHere, "text2")
                            }
                            icon(null, "imageButton", "call $name")
                            button(if (name in here) Vocab.pickedUp else Vocab.arrived, "button", "arrived $name")
                        }
                    }
                }
                nav("nav_text", W("Children", "Дети", "ילדים"), W("Menu", "Меню", "תפריט"), W("Photos", "Фото", "תמונות"), W("Parents", "Родители", "הורים"))
            }
        },
        Template("comment thread") { r ->
            val emoji = r.nextBoolean()
            page("video", null) {
                bar(Pin.TOP, "comments_top") {
                    val n = r.nextInt(20, 900)
                    text(W("$n comments", ru(n, "комментарий", "комментария", "комментариев"), "$n תגובות"), "comments_count").fill = true
                    icon(W("Sort comments", "Сортировка", "מיון התגובות"), "comments_sort", "sort")
                    icon(Words.close, "comments_close", "close")
                }
                list("comments_list") {
                    val said = Vocab.comments.shuffled(r).iterator()
                    val people = Vocab.readers.mixed(r, r.nextInt(2, 4))
                    val line = W("Learn to bake bread in a week", "Научитесь печь хлеб за неделю", "ללמוד לאפות לחם בשבוע")
                    val adAt = r.nextInt(1, 3)
                    for ((i, p) in people.withIndex()) {
                        if (i == adAt) kids += ad("promoted", line, W("Sign up", "Записаться", "להרשמה"))
                        comment(r, p, p, said.next(), r.nextInt(9, 24), emoji, answers = if (i % 3 == 1) r.nextInt(2, 30) else 0)
                        // Somebody who has a comment of his own answers too: the same name stands on the page twice.
                        if (i % 3 == 0) {
                            side("comment_answer") {
                                val other = people[(i + 1) % people.size]
                                kids += El(wide = 40, high = 1)
                                comment(r, other, "$other to $p", said.next(), r.nextInt(2, 9), emoji)
                            }
                        }
                    }
                }
                bar(Pin.BOTTOM, "comment_bar") {
                    icon(null, "my_photo", press = false)
                    field(W("Add a comment…", "Оставьте комментарий…", "הוספת תגובה…"), "comment_input", "comment field")
                    icon(Words.send, "comment_send", "send")
                }
            }
        },
        Template("map results") { r ->
            // Some builds throw the names of the ids away. Then everything on the page has the same one.
            val id = "0_resource_name_obfuscated"
            page("maps", null) {
                bar(Pin.TOP, id) {
                    icon(Words.back, id, "back")
                    field(W("Search here", "Поиск на карте", "חיפוש במפה"), id, "search field").word = W("pharmacy", "аптека", "בית מרקחת")
                    icon(null, id, "clear")
                }
                side(id) {
                    button(W("Open now", "Открыто сейчас", "פתוח עכשיו"), id, "filter open").selected = r.nextBoolean()
                    button(W("Top rated", "Высокий рейтинг", "דירוג גבוה"), id, "filter rated")
                    button(W("With delivery", "С доставкой", "עם משלוחים"), id, "filter delivery")
                }
                picture(110).id = id
                side(id) {
                    text(W("200 m", "200 м", "200 מ'"), id).fill = true
                    icon(W("Layers", "Слои", "שכבות"), id, "layers")
                    icon(null, id, "where am i")
                }
                found(r, W("Pharmacy with delivery", "Аптека с доставкой", "בית מרקחת עם משלוחים"), id, isAd = true)
                for (w in Vocab.pharmacies.shuffled(r).take(r.nextInt(2, 5))) found(r, w, id)
            }
        },
        Template("sound settings") { r ->
            page("sound", Vocab.sounds) {
                bar(Pin.TOP, "action_bar") {
                    icon(Words.back, null, "back")
                    text(Vocab.sounds).fill = true
                }
                toggle(W("Vibrate in silent mode", "Вибрация в беззвучном режиме", "רטט במצב שקט"), r.nextBoolean(), "preference", "vibrate silent")
                // The same three things for every kind of sound. Only the small title above them is different.
                for (w in Vocab.soundKinds.shuffled(r).take(r.nextInt(3, 5))) {
                    down("category") {
                        text(w, "category_title")
                        down("category_items") {
                            side("volume") {
                                icon(Vocab.quieter, "volume_down", "quieter ${w.en}")
                                kids += El(Role.SLIDER, raw = "${r.nextInt(0, 21) * 5}%", id = "seekbar", fill = true, high = 48)
                                icon(Vocab.louder, "volume_up", "louder ${w.en}")
                            }
                            toggle(Vocab.vibration, r.nextBoolean(), "preference", "vibrate ${w.en}")
                            row("preference", "melody ${w.en}") {
                                text(Vocab.melody, "title").fill = true
                                say(Vocab.melodies.random(r), "summary")
                            }
                        }
                    }
                }
            }
        },
        Template("camera") { r ->
            page("camera", null) {
                bar(Pin.TOP, "camera_top") {
                    val n = r.nextInt(1, 5)
                    icon(null, "camera_settings", "settings")
                    text(W("Photo $n of 5", "Фото $n из 5", "תמונה $n מתוך 5"), "camera_task").fill = true
                    icon(Vocab.flash, "camera_flash", "flash")
                }
                picture(r.nextInt(460, 560)).id = "camera_preview"
                side("camera_zoom") {
                    val now = r.nextInt(0, 4)
                    for ((i, z) in listOf("0.6×", "1×", "2×", "5×").withIndex()) {
                        key(z, "zoom_step", "zoom $z").apply {
                            fill = true
                            selected = i == now
                        }
                    }
                }
                side("camera_modes") {
                    for (w in Vocab.modes.filter { it === Vocab.photo || r.nextInt(5) != 0 }) tab(w, null, "mode ${w.en}", open = w === Vocab.photo)
                }.scroll = true
                bar(Pin.BOTTOM, "camera_controls") {
                    icon(W("Last photo", "Последнее фото", "התמונה האחרונה"), "camera_last", "last photo").fill = true
                    icon(null, "camera_shutter", "shutter").apply {
                        wide = 80
                        high = 80
                    }
                    icon(Vocab.otherCamera, "camera_switch", "other camera").fill = true
                }
            }
        },
        Template("library loans") { r ->
            page("library", Vocab.loans, "com.browser") {
                side("nav") {
                    for (w in listOf(W("Catalogue", "Каталог", "קטלוג"), Vocab.loans, W("Events", "Афиша", "אירועים"), W("Log out", "Выйти", "התנתקות"))) {
                        button(w, null, "nav ${w.en}").high = 32
                    }
                }
                val books = Vocab.books.mixed(r, r.nextInt(2, 5))
                text(W("My loans (${books.size})", "Мои книги (${books.size})", "ההשאלות שלי (${books.size})"), "h1")
                button(W("Renew all", "Продлить все", "הארכת הכול"), null, "renew all").high = 36
                for (w in books) {
                    card("loan") {
                        val day = r.nextInt(2, 28)
                        val n = r.nextInt(0, 3)
                        button(w, null, "book ${w.en}").apply {
                            high = 24
                            pad = 0
                        }
                        text(W("Due $day Jan", "Вернуть до $day января", "להחזיר עד $day בינואר"))
                        side {
                            if (r.nextInt(5) == 0) {
                                button(Vocab.renew).apply {
                                    high = 36
                                    enabled = false
                                }
                                text(W("Another reader is waiting", "Книгу ждёт другой читатель", "קורא אחר ממתין לספר")).fill = true
                            } else {
                                button(Vocab.renew, null, "renew ${w.en}").high = 36
                                text(W("Renewed $n of 3 times", "Продлений: $n из 3", "הוארך $n מתוך 3 פעמים")).fill = true
                            }
                        }
                    }
                }
            }.apply { toolkit = Toolkit.WEB }
        },
        Template("pill times") { r ->
            page("pills", Vocab.pills) {
                bar(Pin.TOP, "a") {
                    icon(Vocab.dayBefore, "b", "day before")
                    text(W("Today, 25 Dec", "Сегодня, 25 декабря", "היום, 25 בדצמבר"), "c").fill = true
                    icon(Vocab.dayAfter, "b", "day after")
                }
                list("d") {
                    // The same pill is taken more than once a day.
                    val box = Vocab.medicines.shuffled(r).take(4)
                    for ((part, hour) in Vocab.partsOfDay.shuffled(r).take(r.nextInt(2, 5)).sortedBy { it.second }) {
                        down("e") {
                            val t = clock(hour * 60 + r.nextInt(0, 4) * 15)
                            side("f") {
                                say(t, "g")
                                text(part, "h").fill = true
                                button(Vocab.takeAll, "i", "all $t")
                            }
                            for ((w, dose) in box.shuffled(r).take(r.nextInt(1, 4))) {
                                side("j") {
                                    icon(null, "k", press = false)
                                    down {
                                        text(w, "l")
                                        text(dose, "m")
                                    }
                                    if (r.nextInt(5) == 0) {
                                        text(W("Taken", "Принято", "נלקח"), "q")
                                    } else {
                                        icon(null, "n", "skip $t ${w.en}")
                                        button(Vocab.take, "o", "take $t ${w.en}")
                                    }
                                }
                            }
                        }
                    }
                }
                nav("p", Words.today, W("Medicines", "Лекарства", "תרופות"), W("Reports", "Отчёты", "דוחות"))
            }
        },
        Template("notification centre") { r ->
            val spoken = r.nextBoolean()
            val together = r.nextBoolean()
            page("notices", Words.notifications) {
                bar(Pin.TOP, "header") {
                    text(Words.notifications, "header_title").fill = true
                    icon(Words.settings, "header_settings", "settings")
                }
                side("header_actions") {
                    button(W("Mark all as read", "Прочитать все", "סימון הכול כנקרא"), "action", "read everything")
                }
                for ((w, letters) in Vocab.senders.mixed(r, r.nextInt(2, 5))) {
                    card("group") {
                        val n = r.nextInt(2, 13)
                        side {
                            icon(null, "group_icon", press = false)
                            if (together) {
                                text(W("${w.en} ($n)", "${w.ru} ($n)", "${w.he} ($n)"), "group_name").fill = true
                            } else {
                                text(w, "group_name").fill = true
                                text(W("$n new", "$n новых", "$n חדשות"), "group_count")
                            }
                            icon(W("Collapse ${w.en}", "Свернуть: ${w.ru}", "צמצום: ${w.he}").takeIf { spoken }, "group_arrow", "fold ${w.en}")
                        }
                        for (s in letters.shuffled(r).take(r.nextInt(1, 3))) say(s, "snippet")
                        side {
                            button(Vocab.read, "action", "read ${w.en}")
                            button(Words.mute, "action", "mute ${w.en}")
                        }
                    }
                }
            }
        },
        Template("voice recorder") { r ->
            val now = Vocab.speeds.random(r)
            val sheet = El().apply {
                text(Vocab.speed, "sheet_title")
                list("speed_list") {
                    for (s in Vocab.speeds) {
                        kids += El(Role.RADIO, raw = s, id = "speed", press = true, secret = "speed $s", check = true, on = s == now, fill = true, high = 48)
                    }
                }
                toggle(W("Skip silence", "Пропускать тишину", "דילוג על שתיקות"), r.nextBoolean(), "skip_silence", "skip silence")
                button(Words.done, "sheet_done", "done")
            }
            page("recorder", Vocab.records) {
                bar(Pin.TOP, "toolbar") {
                    text(Vocab.records, "toolbar_title").fill = true
                    icon(Words.search, "search", "search")
                    icon(null, "sort", "sort")
                }
                list("record_list") {
                    val last = r.nextInt(4, 60)
                    val days = mapOf(last to Words.today, last - r.nextInt(1, 4) to Words.yesterday)
                    var minutes = 0
                    for (n in last downTo maxOf(1, last - r.nextInt(3, 9))) {
                        days[n]?.let {
                            text(it, "record_day")
                            minutes = 22 * 60
                        }
                        minutes -= r.nextInt(10, 90)
                        row("record", "record $n") {
                            val (at, m) = clock(minutes) to r.nextInt(1, 10)
                            down {
                                text(W("Recording $n", "Запись $n", "הקלטה $n"), "record_name")
                                text(W("$at, $m min", "$at, $m мин", "$at, $m דק'"), "record_info")
                            }
                            icon(Words.play, "record_play", "play $n")
                            icon(null, "record_menu", "menu $n")
                        }.hold = true
                    }
                }
                bar(Pin.BOTTOM, "controls") {
                    key(now, "speed_button", "speed").fill = true
                    icon(null, "record_button", "start recording").apply {
                        wide = 72
                        high = 72
                    }
                    button(Words.share, "share_button", "share").fill = true
                }
            }.apply { if (r.nextBoolean()) dialog = Dialog(sheet, Vocab.speed, null, sheet = true) }
        },
    )
}

/** The words of these pages. What stands on several buttons is one and the same object, so the test knows that they are twins. */
private object Vocab {
    val tomorrow = W("Tomorrow", "Завтра", "מחר")
    val dayBefore = W("Previous day", "Предыдущий день", "היום הקודם")
    val dayAfter = W("Next day", "Следующий день", "היום הבא")
    val free = W("Free", "Свободно", "פנוי")

    val places = W("My places", "Мои города", "המקומות שלי")
    val removePlace = W("Remove", "Удалить", "הסרה", listOf(W("Delete place", "Удалить город", "מחיקת מקום")))
    val cities = listOf(
        listOf(W("Haifa", "Хайфа", "חיפה"), W("Haifa, port", "Хайфа, порт", "חיפה, הנמל"), W("Haifa, Carmel", "Хайфа, Кармель", "חיפה, הכרמל")),
        listOf(W("Riga", "Рига", "ריגה"), W("Riga, airport", "Рига, аэропорт", "ריגה, שדה התעופה")),
        listOf(W("Ashdod", "Ашдод", "אשדוד"), W("Ashkelon", "Ашкелон", "אשקלון")),
        listOf(W("Bern", "Берн", "ברן"), W("Berlin", "Берлин", "ברלין")),
        listOf(W("Home", "Дом", "בית"), W("Grandma's home", "Дом бабушки", "הבית של סבתא")),
        listOf(W("Novi Sad", "Нови-Сад", "נובי סאד")),
        listOf(W("Tiberias", "Тверия", "טבריה")),
    )

    /** The sky, and how warm it is then. */
    val sky = listOf(
        W("Cloudy", "Облачно", "מעונן") to 3..17,
        W("Light rain", "Небольшой дождь", "גשם קל") to 5..18,
        W("Clear", "Ясно", "בהיר") to -8..29,
        W("Thunderstorm", "Гроза", "סופת רעמים") to 11..24,
        W("Partly cloudy", "Переменная облачность", "מעונן חלקית") to 1..25,
        W("Snow", "Снег", "שלג") to -9..1,
        W("Fog", "Туман", "ערפל") to 2..10,
    )

    val stations = listOf(
        W("Central station", "Центральный вокзал", "תחנה מרכזית"),
        W("Airport", "Аэропорт", "שדה התעופה"),
        W("University", "Университет", "האוניברסיטה"),
        W("Old harbour", "Старая гавань", "הנמל הישן"),
        W("North station", "Северный вокзал", "תחנת הצפון"),
    )
    val remind = W(
        "Remind me",
        "Напомнить",
        "תזכורת",
        like = listOf(W("Set a reminder", "Поставить напоминание", "הוספת תזכורת")),
        after = W("Cancel reminder", "Отменить напоминание", "ביטול התזכורת"),
    )
    val oneChange = W("1 change", "1 пересадка", "החלפה אחת")
    val soldOut = W("Sold out", "Мест нет", "אזל")

    fun direct(minutes: Int): W {
        val (h, m) = minutes / 60 to minutes % 60
        return W("$h h $m min, direct", "$h ч $m мин, прямой", "$h ש' $m דק', ישירה")
    }

    val diary = W("Diary", "Дневник", "יומן")
    val file = W("Attached file", "Вложение", "קובץ מצורף")
    val homeworkDone = W("Done", "Сделано", "בוצע", listOf(W("Homework is ready", "Домашка готова", "השיעורים מוכנים")))
    val subjects = listOf(
        listOf(W("English", "Английский язык", "אנגלית"), W("English (extra)", "Английский язык (доп.)", "אנגלית (תגבור)")),
        listOf(W("Maths", "Математика", "מתמטיקה"), W("Maths (extra)", "Математика (доп.)", "מתמטיקה (תגבור)")),
        listOf(W("Grammar", "Русский язык", "לשון"), W("Reading", "Литературное чтение", "ספרות")),
        listOf(W("Nature", "Окружающий мир", "טבע")),
        listOf(W("Music", "Музыка", "מוזיקה")),
    )

    fun homework(r: Random): List<W> {
        val pages = List(4) { r.nextInt(12, 190) to r.nextInt(1, 9) }.map { (p, n) -> W("p. $p, ex. $n", "с. $p, упр. $n", "עמ' $p, תרגיל $n") }
        val other = listOf(
            W("Finish the worksheet", "Доделать карточку", "להשלים את דף העבודה"),
            W("Get ready for the test", "Подготовиться к контрольной", "להתכונן למבחן"),
            W("Same as last time", "То же, что в прошлый раз", "כמו בשיעור הקודם"),
            W(
                "Read chapter 6 and answer the questions. Bring pencils",
                "Прочитать главу 6, ответить на вопросы. Принести карандаши",
                "לקרוא את פרק 6 ולענות על השאלות. להביא עפרונות",
            ),
        )
        return (pages + other).shuffled(r)
    }

    /** Habits that are counted: the name, the goal, the most that makes sense. */
    val counted = listOf(
        Triple(W("Water", "Вода", "מים"), W("of 8 glasses", "из 8 стаканов", "מתוך 8 כוסות"), 8),
        Triple(W("Coffee", "Кофе", "קפה"), W("no more than 2", "не больше 2", "לא יותר מ-2"), 3),
        Triple(W("Fruit", "Фрукты", "פירות"), W("of 3", "из 3", "מתוך 3"), 3),
        Triple(W("Push-ups", "Отжимания", "שכיבות סמיכה"), W("of 30", "из 30", "מתוך 30"), 30),
        Triple(W("Pages read", "Прочитано страниц", "עמודים שקראתי"), W("of 20", "из 20", "מתוך 20"), 20),
        Triple(W("Walks", "Прогулки", "הליכות"), W("of 2", "из 2", "מתוך 2"), 2),
    )
    val ticked = listOf(
        W("Stretching", "Зарядка", "מתיחות"),
        W("Vitamins", "Витамины", "ויטמינים"),
        W("In bed by eleven", "Лечь до одиннадцати", "לישון לפני אחת עשרה"),
    )
    val tick = W("Done", "Готово", "בוצע")

    val films = listOf(
        W("Nine Quiet Days", "Девять тихих дней", "תשעה ימים שקטים"),
        W("The Lamp Seller", "Продавец ламп", "מוכר המנורות"),
        W("Grandma Goes North", "Бабушка едет на север", "סבתא נוסעת צפונה"),
    )

    fun seat(line: Int, n: Int, free: Boolean): W = when {
        free -> W("Row $line, seat $n", "Ряд $line, место $n", "שורה $line, מושב $n")
        else -> W("Row $line, seat $n, taken", "Ряд $line, место $n, занято", "שורה $line, מושב $n, תפוס")
    }

    val laundry = W("Laundry room", "Прачечная", "חדר כביסה")
    val machines = listOf(W("Washer 1", "Стиралка 1", "מכונה 1"), W("Washer 2", "Стиралка 2", "מכונה 2"), W("Dryer", "Сушилка", "מייבש"))
    val yourSlot = W("Your booking", "Ваша запись", "ההזמנה שלך")
    val book = W("Book", "Занять", "הזמנה", listOf(W("Reserve", "Забронировать", "שריון")), after = W("Cancel", "Отменить", "ביטול"))
    val unbook = W("Cancel", "Отменить", "ביטול", after = W("Book", "Занять", "הזמנה"))

    fun taken(flat: Int): W = W("Taken, flat $flat", "Занято, кв. $flat", "תפוס, דירה $flat")

    val group = W("Butterfly group", "Группа «Бабочки»", "קבוצת פרפרים")
    val children = listOf(
        listOf("Noa", "Noa B.", "Noa Levi"),
        listOf("Adam", "Adam K."),
        listOf("Миша", "Миша Л."),
        listOf("מיה", "מיה כ."),
        listOf("Daniel", "Danielle"),
        listOf("אורי", "אורית"),
        listOf("Emma"),
        listOf("Лиза"),
    )
    val notHere = W("Not here yet", "Ещё нет", "עוד לא כאן")
    val arrived = W("Dropped off", "Привели", "הגיע/ה", listOf(W("Check in", "Отметить приход", "סימון הגעה")), after = W("Picked up", "Забрали", "נאסף/ה"))
    val pickedUp = W("Picked up", "Забрали", "נאסף/ה", listOf(W("Check out", "Отметить уход", "סימון יציאה")), after = W("Undo", "Вернуть", "ביטול"))

    val reply = W("Reply", "Ответить", "השב", listOf(W("Write a reply", "Написать ответ", "כתיבת תגובה")))
    val answers = W("View replies", "Показать ответы", "הצגת התשובות", after = W("Hide replies", "Скрыть ответы", "הסתרת התשובות"))
    val readers = listOf(
        listOf("Anna", "anna_k", "Anna Berg"),
        listOf("Tom", "Tom the baker"),
        listOf("Лена", "Лена из Твери"),
        listOf("רון", "רונית"),
        listOf("old_captain"),
    )
    val comments = listOf(
        "Works for me, thanks!", "У меня не получилось, что делать?", "איפה קונים את זה?", "Same here", "Second time watching", "Спасибо, очень помогло",
        "I tried it yesterday and it took me two hours, but the result is great", "А можно без сахара?", "עשיתי עם הילדים, יצא מעולה", "Nice music",
        "Не согласен, раньше было лучше. Верните старое оформление, пожалуйста", "Where is part two?", "כל הכבוד!", "First!",
    )

    val ad = W("Ad", "Реклама", "מודעה")
    val way = W("Directions", "Маршрут", "מסלול", listOf(W("Route", "Как добраться", "ניווט")))
    val keep = W("Save", "Сохранить", "שמירה", after = W("Saved", "Сохранено", "נשמר"))
    val closed = W("Closed, opens at 8:00", "Закрыто, откроется в 8:00", "סגור, נפתח ב-8:00")
    val openTill = listOf(W("Open until 19:00", "Открыто до 19:00", "פתוח עד 19:00"), W("Open until 22:30", "Открыто до 22:30", "פתוח עד 22:30"))
    val pharmacies = listOf(
        W("Pharmacy", "Аптека", "בית מרקחת"),
        W("Pharmacy at the clinic", "Аптека при поликлинике", "בית מרקחת ליד המרפאה"),
        W("Pharmacy at the station", "Аптека у вокзала", "בית מרקחת ליד התחנה"),
        W("Pharmacy at the market", "Аптека у рынка", "בית מרקחת ליד השוק"),
        W("Children's pharmacy", "Детская аптека", "בית מרקחת לילדים"),
    )

    val sounds = W("Sound and vibration", "Звук и вибрация", "צליל ורטט")
    val soundKinds = listOf(
        W("Calls", "Звонки", "שיחות"),
        W("Messages", "Сообщения", "הודעות"),
        W("Alarms", "Будильники", "שעונים מעוררים"),
        W("Reminders", "Напоминания", "תזכורות"),
    )
    val quieter = W("Quieter", "Тише", "החלשה")
    val louder = W("Louder", "Громче", "הגברה")
    val vibration = W("Vibrate", "Вибрация", "רטט")
    val melody = W("Sound", "Мелодия", "צליל")
    val melodies = listOf("Morning dew", "Glass", "Old phone", "Two bells", "Капель", "Rain")

    val flash = W("Turn on flash", "Включить вспышку", "הפעלת פלאש", after = W("Turn off flash", "Выключить вспышку", "כיבוי פלאש"))
    val otherCamera = W("Switch camera", "Сменить камеру", "החלפת מצלמה", listOf(W("Front camera", "Фронтальная камера", "מצלמה קדמית")))
    val photo = W("Photo", "Фото", "תמונה")
    val modes = listOf(
        W("Night", "Ночь", "לילה"),
        W("Portrait", "Портрет", "דיוקן"),
        photo,
        W("Video", "Видео", "וידאו"),
        W("Document", "Документ", "מסמך"),
        W("Panorama", "Панорама", "פנורמה"),
    )

    val loans = W("My loans", "Мои книги", "ההשאלות שלי")
    val renew = W("Renew", "Продлить", "הארכה", listOf(W("Extend the loan", "Продлить срок", "הארכת ההשאלה")), after = W("Renewed", "Продлено", "הוארך"))
    val books = listOf(
        listOf(
            W("World History", "Всемирная история", "היסטוריה של העולם"),
            W("World History. Atlas", "Всемирная история. Атлас", "היסטוריה של העולם. אטלס"),
            W("World History. Workbook", "Всемирная история. Рабочая тетрадь", "היסטוריה של העולם. חוברת עבודה"),
        ),
        listOf(W("Bread at Home", "Домашний хлеб", "לחם ביתי"), W("Bread at Home for Children", "Домашний хлеб для детей", "לחם ביתי לילדים")),
        listOf(W("Birds of the North", "Птицы севера", "ציפורי הצפון"), W("Birds of the South", "Птицы юга", "ציפורי הדרום")),
        listOf(W("A Garden on the Balcony", "Сад на балконе", "גינה במרפסת")),
    )

    val pills = W("Pills for today", "Таблетки на сегодня", "התרופות להיום")
    val take = W("Take", "Принять", "לקחתי", listOf(W("Mark as taken", "Отметить приём", "סימון כנלקח")), after = W("Taken", "Принято", "נלקח"))
    val takeAll = W("Take all", "Принять все", "לקחתי הכול")
    val partsOfDay = listOf(
        W("Morning", "Утро", "בוקר") to 8,
        W("Noon", "День", "צהריים") to 13,
        W("Evening", "Вечер", "ערב") to 19,
        W("Before bed", "Перед сном", "לפני השינה") to 22,
    )
    val medicines = listOf(
        W("Vitamin C", "Витамин C", "ויטמין C") to W("1 tablet after food", "1 таблетка после еды", "כדור אחד אחרי האוכל"),
        W("Vitamin D", "Витамин D", "ויטמין D") to W("5 drops", "5 капель", "5 טיפות"),
        W("Magnesium", "Магний", "מגנזיום") to W("Half a tablet", "Полтаблетки", "חצי כדור"),
        W("Iron", "Железо", "ברזל") to W("1 capsule, 12 left", "1 капсула, осталось 12", "כמוסה אחת, נשארו 12"),
        W("Eye drops", "Глазные капли", "טיפות עיניים") to W("1 drop in each eye", "По 1 капле в глаз", "טיפה אחת בכל עין"),
        W("Blood pressure pill", "Таблетка от давления", "כדור ללחץ דם") to W("1 tablet, 3 left", "1 таблетка, осталось 3", "כדור אחד, נשארו 3"),
    )

    val read = W(
        "Mark as read",
        "Прочитано",
        "סימון כנקרא",
        like = listOf(W("Mark read", "Отметить прочитанным", "סמן כנקרא")),
        after = W("Mark as unread", "Не прочитано", "סימון כלא נקרא"),
    )

    /** Who sends, and what. */
    val senders = listOf(
        listOf(
            W("Mail", "Почта", "דואר") to listOf("Invoice for December", "Фото с субботы"),
            W("Work mail", "Рабочая почта", "דואר עבודה") to listOf("The meeting is moved to Tuesday", "Отчёт нужен до пятницы"),
        ),
        listOf(
            W("School", "Школа", "בית ספר") to listOf("אסיפת הורים ביום שלישי", "Не забудьте сменную обувь"),
            W("Music school", "Музыкальная школа", "בית ספר למוזיקה") to listOf("The concert starts at six", "שיעור הפסנתר בוטל"),
        ),
        listOf(W("Clinic", "Поликлиника", "מרפאה") to listOf("התור שלך אושר", "Your results are ready")),
        listOf(W("Parcels", "Посылки", "חבילות") to listOf("Посылка ждёт в пункте выдачи", "The courier is on the way")),
    )

    val records = W("Recordings", "Записи", "הקלטות")
    val speed = W("Playback speed", "Скорость воспроизведения", "מהירות ניגון")
    val speeds = listOf("0.5×", "0.75×", "1×", "1.25×", "1.5×", "2×")
}
