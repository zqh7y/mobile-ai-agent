package com.zqh7y.showonce.bench.pages

import com.zqh7y.showonce.model.Role
import kotlin.math.abs
import kotlin.random.Random

/**
 * The third exam. Written by somebody who knows neither the brain nor any result of it, after the mistakes in [Templates] and [Fresh]
 * had been looked at and repaired. The pages are what people have on their phones: untidy, full of numbers, with names that are nearly equal.
 *
 * What the pages keep to, so that the truth stays true whatever a change does to them:
 * - Who a button is never hangs on a heading that a change could tear off it. Rows with the same buttons are boxes of their own.
 * - A number that belongs to a name stands in the secret too, and then in the same row of the list. All other numbers may change every day.
 * - Two things with one secret always lie inside each other. A change touches only the first one it finds.
 * - A choice that is already on has no secret. Nobody presses it.
 * - Two pictures without a name never stand side by side where a change could swap them. Without the ids nothing on the page would tell.
 */
object Third {
    private fun page(name: String, title: W?, pkg: String = "com.app.$name", make: El.() -> Unit): Page = Page(name, pkg, title, El().apply(make))

    private fun clock(minutes: Int): String = "%02d:%02d".format(minutes / 60 % 24, minutes % 60)

    /** Russian counts in three ways: 1 минута, 2 минуты, 5 минут. */
    private fun ru(n: Int, one: String, two: String, five: String): String = "$n " + when {
        n % 10 == 1 && n % 100 != 11 -> one
        n % 10 in 2..4 && n % 100 !in 12..14 -> two
        else -> five
    }

    /** Takes some families of nearly equal names, so that every page has names that are easy to mix up. */
    private fun <T> List<List<T>>.mixed(r: Random, families: Int): List<T> = shuffled(r).take(families).flatten().shuffled(r)

    private fun El.card(id: String?, make: El.() -> Unit): El = down(id, make = make).apply { pad = 12 }

    /** A line that can be pushed sideways. What doesn't fit stands beside the screen. */
    private fun El.strip(id: String?, make: El.() -> Unit): El = side(id, make).apply { scroll = true }

    /** A pressable box with texts or a picture in it: a chip, a tile. */
    private fun El.tile(id: String?, secret: String?, make: El.() -> Unit): El =
        El(id = id, press = true, secret = secret, pad = 8).apply(make).also { kids += it }

    /** A button whose name is never translated: a time, a number, a sign. */
    private fun El.key(name: String, id: String?, secret: String?): El =
        El(Role.BUTTON, raw = name, id = id, press = true, secret = secret, pad = 12).also { kids += it }

    private fun El.tab(word: W, id: String?, secret: String, open: Boolean): El =
        El(Role.TAB, word = word, id = id, press = true, secret = secret, pad = 8, high = 48, selected = open, fill = true).also { kids += it }

    /** One of several. */
    private fun El.choice(word: W, on: Boolean, id: String?, secret: String): El =
        El(Role.RADIO, word = word, id = id, press = true, check = true, on = on, secret = secret.takeUnless { on }, pad = 8, high = 48, fill = true)
            .also { kids += it }

    /** A little box to tick, without a word. */
    private fun El.tick(on: Boolean, id: String?, secret: String, desc: W? = null): El =
        El(Role.CHECKBOX, desc = desc, id = id, press = true, check = true, on = on, secret = secret, wide = 48, high = 48).also { kids += it }

    /** The bottom navigation. The first page is open. */
    private fun El.nav(id: String?, vararg pages: W) = bar(Pin.BOTTOM, "navigation") {
        for ((i, w) in pages.withIndex()) tab(w, id, "tab ${w.en}", open = i == 0).high = 56
    }

    /** Pushes what comes after it to the other side. */
    private fun El.gap() {
        kids += El(fill = true, high = 1)
    }

    /** Looks like a button, but is only a heading. */
    private fun El.falseButton(word: W, id: String?): El = button(word, id).apply { press = false }

    /** An ad between the rows. Nobody shows it on purpose, so its button has no secret. */
    private fun ad(id: String, line: W, press: W): El = El(id = id, flow = Flow.SIDE, fill = true, pad = 12, foreign = true).apply {
        down {
            text(Words.sponsored)
            text(line)
        }
        button(press)
    }

    val all: List<Template> = listOf(
        Template("parking") { r ->
            page("parking", Lex.parking) {
                bar(Pin.TOP, "toolbar") {
                    icon(null, "btn_menu", "menu")
                    text(Lex.parking, "tv_title").fill = true
                    icon(W("Past parking", "История парковок", "היסטוריית חניות"), "btn_history", "history")
                }
                picture(90).id = "map"
                strip("cars") {
                    for ((i, car) in Lex.cars.mixed(r, 2).withIndex()) {
                        tile("item_car", "car ${car.second}") {
                            say(car.first, "tv_car")
                            say(car.second, "tv_plate")
                        }.selected = i == 0
                    }
                    icon(W("Add a car", "Добавить машину", "הוספת רכב"), "btn_add_car", "add car")
                }
                row("row_zone", "zone") {
                    val n = r.nextInt(1000, 5000)
                    down {
                        text(W("Zone $n", "Зона $n", "אזור $n"), "tv_zone")
                        text(W("6.20 ₪ an hour, free from 19:00", "6,20 ₪ в час, с 19:00 бесплатно", "6.20 ₪ לשעה, חינם מ-19:00"), "tv_price")
                    }
                    icon(null, "iv_arrow", press = false)
                }
                text(W("How long?", "На сколько?", "לכמה זמן?"), "tv_label")
                side("stepper") {
                    val m = r.nextInt(1, 6) * 10
                    key("−", "btn_step", "less time").wide = 64
                    text(W("1 h $m min", "1 ч $m мин", "1 ש' $m דק'"), "tv_length").fill = true
                    key("+", "btn_step", "more time").wide = 64
                }
                side("quick") {
                    button(W("30 min", "30 мин", "30 דק'"), "btn_quick", "quick 30")
                    button(W("1 hour", "1 час", "שעה"), "btn_quick", "quick 60")
                    button(W("2 hours", "2 часа", "שעתיים"), "btn_quick", "quick 120")
                    button(W("Till evening", "До вечера", "עד הערב"), "btn_quick", "quick evening")
                }
                toggle(W("Remind me before the end", "Напомнить перед концом", "תזכורת לפני הסיום"), r.nextBoolean(), "switch_remind", "remind")
                text(W("Recent", "Недавние", "אחרונים"), "tv_label")
                for (w in Lex.recentPlaces.mixed(r, 2).take(3)) {
                    row("row_recent", "again ${w.en}") {
                        val n = r.nextInt(1000, 5000)
                        down {
                            text(w, "tv_place")
                            text(W("Zone $n", "Зона $n", "אזור $n"), "tv_zone")
                        }
                        icon(null, "btn_more", "more ${w.en}")
                    }
                }
                bar(Pin.BOTTOM, "bar") {
                    down {
                        val t = clock(r.nextInt(10 * 60, 19 * 60))
                        text(W("Until $t", "До $t", "עד $t"), "tv_until")
                        say("${r.nextInt(6, 40)}.30 ₪", "tv_sum")
                    }
                    button(Lex.startParking, "btn_start", "start")
                }
            }
        },
        Template("parcels") { r ->
            page("parcels", Lex.parcels) {
                bar(Pin.TOP, "app_bar") {
                    text(Lex.parcels, "app_bar_title").fill = true
                    icon(W("Add by number", "Добавить по номеру", "הוספה לפי מספר"), "add_parcel", "add parcel")
                    icon(null, "scan_code", "scan")
                }
                side("filters") {
                    val (n, m) = r.nextInt(2, 9) to r.nextInt(10, 60)
                    tab(W("On the way ($n)", "В пути ($n)", "בדרך ($n)"), "filter", "filter on the way", open = true)
                    tab(W("Received ($m)", "Получено ($m)", "התקבלו ($m)"), "filter", "filter received", open = false)
                    tab(W("Returns", "Возвраты", "החזרות"), "filter", "filter returns", open = false)
                }
                val from = Lex.parcelsFrom.mixed(r, r.nextInt(1, 4))
                for ((i, w) in from.withIndex()) {
                    if (i == 1) kids += ad("banner_slot", W("Boxes for moving house", "Коробки для переезда", "קרטונים למעבר דירה"), Words.open)
                    card("parcel_card") {
                        side {
                            icon(null, "parcel_photo", press = false)
                            down {
                                text(w, "parcel_from")
                                say("RB${r.nextInt(100, 999)} ${r.nextInt(100, 999)} ${r.nextInt(100, 999)}", "parcel_number")
                            }
                            icon(null, "parcel_menu", "menu ${w.en}")
                        }
                        val at = r.nextInt(0, 3)
                        for ((n, stage) in Lex.stages.withIndex()) {
                            side("stage") {
                                icon(null, "stage_dot", press = false).apply {
                                    wide = 24
                                    high = 24
                                }
                                text(stage, "stage_name").fill = true
                                val t = "${22 + n}.12, ${clock(r.nextInt(9 * 60, 21 * 60))}"
                                if (n <= at) say(t, "stage_time")
                            }
                        }
                        side {
                            if (at == 2) {
                                button(Lex.showCode, "parcel_action", "code ${w.en}")
                                button(Lex.gotIt, "parcel_action", "got ${w.en}")
                            } else {
                                button(Lex.otherDay, "parcel_action", "other day ${w.en}")
                                button(Lex.returnIt, "parcel_action", "return ${w.en}")
                            }
                            if (at == 1) icon(W("Call the courier", "Позвонить курьеру", "התקשרות לשליח"), "parcel_call", "call ${w.en}")
                        }
                    }
                }
                nav("nav_item", Lex.parcels, W("Send", "Отправить", "שליחה"), W("Branches", "Отделения", "סניפים"), W("More", "Ещё", "עוד"))
            }
        },
        Template("class timetable") { r ->
            val today = r.nextInt(1, 6)
            page("timetable", Lex.timetable) {
                bar(Pin.TOP, "appBar") {
                    text(Lex.timetable, "txtTitle").fill = true
                    button(Lex.classNames.random(r), "btnClass", "class")
                    icon(null, "btnOverflow", "overflow")
                }
                side("weekBar") {
                    val n = r.nextInt(12, 18)
                    icon(W("Previous week", "Предыдущая неделя", "השבוע הקודם"), "btnWeek", "week before")
                    text(W("Week $n, 20–26 Dec", "Неделя $n, 20–26 дек.", "שבוע $n, 20–26 בדצמ'"), "txtWeek").fill = true
                    icon(W("Next week", "Следующая неделя", "השבוע הבא"), "btnWeek", "week after")
                }
                side("dayTabs") {
                    for ((i, w) in Lex.weekdays.withIndex()) tab(w, "tabDay", "weekday ${w.en}", open = i == today)
                }
                list("lessonList") {
                    val first = listOf(8 * 60, 8 * 60 + 30, 9 * 60).random(r)
                    val chosen = Lex.subjects.mixed(r, 3)
                    // The same subject comes back later in the day. Only the time tells the two lessons apart.
                    val day = (chosen + chosen.take(2)).take(r.nextInt(5, 8))
                    for ((i, w) in day.withIndex()) {
                        val t = first + i * 55 + if (i > 2) 15 else 0
                        if (i == 3) text(W("Long break, 20 min", "Большая перемена, 20 мин", "הפסקה גדולה, 20 דק'"), "txtBreak")
                        row("lesson", "lesson ${clock(t)}") {
                            down(fill = false) {
                                say(clock(t), "txtStart")
                                say(clock(t + 45), "txtEnd")
                            }
                            down {
                                val room = r.nextInt(101, 330)
                                text(w, "txtSubject")
                                if (r.nextInt(6) == 0) {
                                    text(W("Cancelled", "Урока не будет", "השיעור בוטל"), "txtNote")
                                } else {
                                    text(W("Room $room", "Кабинет $room", "חדר $room"), "txtRoom")
                                }
                            }
                            if (r.nextInt(3) == 0) icon(Lex.attachment, "btnFile", "file ${clock(t)}")
                            icon(null, "btnNote", "note ${clock(t)}")
                            icon(Lex.remind, "btnBell", "bell ${clock(t)}")
                        }
                    }
                }
                nav("navItem", Lex.timetable, W("Exams", "Экзамены", "מבחנים"), W("Teachers", "Учителя", "מורים"), W("Messages", "Сообщения", "הודעות"))
            }
        },
        Template("gym plan") { r ->
            page("gym", null) {
                bar(Pin.TOP, "workout_top") {
                    icon(Words.back, "workout_back", "back")
                    down {
                        text(Lex.gymDays.random(r), "workout_name")
                        say("${r.nextInt(10, 55)}:${r.nextInt(10, 60)}", "workout_clock")
                    }
                    button(W("Finish", "Завершить", "סיום אימון"), "workout_finish", "finish")
                }
                list("exercise_list") {
                    for (w in Lex.exercises.mixed(r, 2)) {
                        down("exercise") {
                            side("exercise_head") {
                                text(w, "exercise_name").fill = true
                                icon(Lex.howTo, "exercise_video", "video ${w.en}")
                                icon(null, "exercise_menu", "menu ${w.en}")
                            }
                            val (kilos, times) = r.nextInt(2, 16) * 5 to listOf(6, 8, 9, 12, 14).random(r)
                            val ready = r.nextInt(0, 3)
                            for (n in 1..r.nextInt(2, 5)) {
                                side("exercise_set") {
                                    text(W("Set $n", "Подход $n", "סט $n"), "set_name").fill = true
                                    key("$kilos", "set_kilos", "kilos $n ${w.en}")
                                    text(W("kg", "кг", "ק\"ג"))
                                    key("$times", "set_times", "times $n ${w.en}")
                                    text(W("times", "раз", "חזרות"))
                                    tick(n <= ready, "set_done", "done $n ${w.en}")
                                }
                            }
                            button(Lex.addSet, "exercise_add_set", "add set ${w.en}")
                        }
                    }
                }
                bar(Pin.BOTTOM, "rest_bar") {
                    val m = r.nextInt(10, 60)
                    key("−15", "rest_step", "rest minus 15")
                    text(W("Rest 1:$m", "Отдых 1:$m", "מנוחה 1:$m"), "rest_clock").fill = true
                    key("+15", "rest_step", "rest plus 15")
                    button(W("Skip", "Пропустить", "דילוג"), "rest_skip", "rest skip")
                }
            }
        },
        Template("shared costs") { r ->
            // More than nothing: this person owes you. Less than nothing: you owe.
            val people = Lex.friends.mixed(r, r.nextInt(2, 5)).associateWith { r.nextInt(5, 300) * if (r.nextInt(3) == 0) -1 else 1 }
            val all = people.values.sum()
            page("costs", null) {
                bar(Pin.TOP, "header") {
                    icon(Words.back, "header_back", "back")
                    down {
                        val n = people.size + 1
                        text(Lex.trips.random(r), "header_title")
                        text(W("$n people", ru(n, "участник", "участника", "участников"), "$n משתתפים"), "header_info")
                    }
                    icon(null, "header_settings", "settings")
                }
                side("summary") {
                    text(if (all >= 0) Lex.youGetBack else Lex.youOweAll, "summary_label").fill = true
                    say("${abs(all)} ₪", "summary_value")
                }
                side("section") {
                    text(Lex.expenses, "section_title").fill = true
                    button(W("See all", "Все", "הכול"), "section_all", "all expenses")
                }
                strip("expense_strip") {
                    for (w in Lex.bought.mixed(r, 2)) {
                        tile("expense", "expense ${w.en}") {
                            text(w, "expense_name")
                            say("${r.nextInt(20, 500)} ₪", "expense_sum")
                        }
                    }
                }
                falseButton(W("Who owes whom", "Кто кому должен", "מי חייב למי"), "section_button")
                list("balance_list") {
                    for ((p, n) in people) {
                        row("balance") {
                            icon(null, "balance_photo", press = false)
                            down {
                                say(p, "balance_name")
                                text(if (n > 0) Lex.owesYou(n) else Lex.youOwe(-n), "balance_text")
                            }
                            if (n > 0) icon(Lex.nudge, "balance_nudge", "nudge $p")
                            button(Lex.settled, "balance_settled", "settled $p")
                        }
                    }
                }
                bar(Pin.BOTTOM, "footer") {
                    button(W("Add an expense", "Добавить расход", "הוספת הוצאה"), "add_expense", "add expense").fill = true
                    icon(W("Scan a receipt", "Сканировать чек", "סריקת קבלה"), "scan_receipt", "scan")
                }
            }
        },
        Template("lamp") { r ->
            // Two of three apps say the colours. In the others they are only round spots.
            val spoken = r.nextInt(3) != 0
            val on = r.nextBoolean()
            val name = Lex.lamps.random(r)
            page("lamp", name) {
                bar(Pin.TOP, "device_bar") {
                    icon(Words.back, "device_back", "back")
                    text(name, "device_name").fill = true
                    icon(null, "device_settings", "settings")
                }
                side("power_line") {
                    text(if (on) Lex.lampIsOn else Lex.lampIsOff, "power_text").fill = true
                    icon(if (on) Lex.lampOff else Lex.lampOn, "power", "power")
                }
                side("mode_tabs") {
                    for ((i, w) in listOf(Lex.white, Lex.colour, Lex.scenes).withIndex()) tab(w, "mode_tab", "mode ${w.en}", open = i == 1)
                }
                text(W("Brightness", "Яркость", "בהירות"), "slider_title")
                side("slider_line") {
                    icon(W("Darker", "Темнее", "עמום יותר"), "slider_less", "darker")
                    kids += El(Role.SLIDER, raw = "${r.nextInt(1, 21) * 5}%", id = "slider", fill = true, high = 48)
                    icon(W("Brighter", "Ярче", "בהיר יותר"), "slider_more", "brighter")
                }
                text(Lex.colour, "slider_title")
                // The spots of a palette never change places, so somebody who can't see the colours still has the order.
                val chosen = r.nextInt(0, 8)
                val spots = Lex.colours.mapIndexed { i, w ->
                    val name = w.takeIf { spoken }
                    El(Role.IMAGE, desc = name, id = "palette_spot", press = true, secret = "colour ${w.en}", fill = true, high = 48, selected = i == chosen)
                }
                grid("palette", 8, spots)
                text(Lex.scenes, "slider_title")
                val now = Lex.lampScenes.flatten().random(r)
                for (line in Lex.lampScenes.mixed(r, 3).chunked(2)) {
                    side("scene_line") {
                        for (w in line) {
                            tile("scene", "scene ${w.en}") {
                                text(w, "scene_name")
                                if (w == now) text(W("now", "сейчас", "עכשיו"), "scene_state")
                            }.apply {
                                fill = true
                                selected = w == now
                            }
                        }
                    }
                }
                toggle(W("Turn off by itself", "Автовыключение", "כיבוי אוטומטי"), r.nextBoolean(), "option", "auto off")
                row("option", "schedule") {
                    val (a, b) = clock(r.nextInt(18 * 60, 21 * 60)) to clock(r.nextInt(22 * 60, 24 * 60))
                    text(Lex.schedule, "title").fill = true
                    say("$a – $b", "summary")
                }
            }
        },
        Template("tram stops") { r ->
            page("transport", null) {
                bar(Pin.TOP, "topBar") {
                    icon(Words.back, "back", "back")
                    field(W("Stop or line", "Остановка или маршрут", "תחנה או קו"), "searchBox", "search field")
                    icon(Words.saveIt, "star", "save line")
                }
                picture(150).id = "mapView"
                strip("lineChips") {
                    val lines = Lex.lines.random(r)
                    for ((i, n) in lines.withIndex()) key(n, "chipLine", "line $n").selected = i == 0
                }
                side("direction") {
                    val (a, b) = Lex.ends.shuffled(r)
                    text(W("${a.en} → ${b.en}", "${a.ru} → ${b.ru}", "${a.he} ← ${b.he}"), "directionText").fill = true
                    icon(null, "swapDirection", "swap")
                }
                list("stopList") {
                    val stops = Lex.stops.mixed(r, r.nextInt(3, 6))
                    val here = r.nextInt(0, 3)
                    var minutes = r.nextInt(1, 6)
                    val offer = W("A taxi from any stop", "Такси от любой остановки", "מונית מכל תחנה")
                    for ((i, w) in stops.withIndex()) {
                        if (i == here) text(W("The tram is here", "Трамвай сейчас здесь", "הרכבת כאן עכשיו"), "vehicle")
                        if (i == here + 2) kids += ad("adContainer", offer, Words.open)
                        if (i > here) minutes += r.nextInt(1, 5)
                        row("stopRow", "stop ${w.en}") {
                            down {
                                text(w, "stopName")
                                if (r.nextInt(3) == 0) text(W("Change to 18, 61", "Пересадка: 18, 61", "החלפה: 18, 61"), "stopChange")
                            }
                            text(if (i < here) W("passed", "проехали", "עברנו") else W("$minutes min", "$minutes мин", "$minutes דק'"), "stopTime")
                            if (i >= here) icon(Lex.wakeMe, "stopBell", "wake ${w.en}")
                        }
                    }
                }
                nav("navItem", W("Lines", "Маршруты", "קווים"), W("Map", "Карта", "מפה"), W("Tickets", "Билеты", "כרטיסים"), W("Saved", "Избранное", "שמורים"))
            }
        },
        Template("office queue") { r ->
            page("queue", Lex.queue, "com.browser") {
                side("top") {
                    text(W("City office", "Городской центр услуг", "מוקד שירות עירוני")).fill = true
                    button(W("Accessibility", "Для слабовидящих", "נגישות"), null, "accessibility").high = 36
                }
                text(Lex.queue, "h1")
                strip("branches") {
                    for ((i, w) in Lex.branches.mixed(r, 2).withIndex()) button(w, null, "branch ${w.en}").selected = i == 0
                }
                card("my-number") {
                    val n = r.nextInt(2, 15)
                    text(W("Your number", "Ваш номер", "המספר שלך"))
                    say("${('A'..'F').random(r)} ${r.nextInt(100, 200)}")
                    text(W("$n people before you", "Перед вами ${ru(n, "человек", "человека", "человек")}", "לפניך $n אנשים"))
                    side {
                        button(W("Let one go first", "Пропустить одного", "לתת לאחד לעבור"), null, "let go")
                        button(W("Give up my place", "Отказаться", "ויתור על התור"), null, "give up")
                    }
                }
                falseButton(W("Take another number", "Взять ещё один талон", "לקיחת מספר נוסף"), null)
                for (w in Lex.services.mixed(r, r.nextInt(2, 4))) {
                    side("service") {
                        val n = r.nextInt(3, 50)
                        down {
                            text(w)
                            text(W("about $n min", "примерно $n мин", "בערך $n דק'"))
                        }
                        button(Lex.papers, null, "papers ${w.en}")
                        button(Lex.takeNumber, null, "take ${w.en}")
                    }
                }
                side("footer") {
                    button(W("Help", "Помощь", "עזרה"), null, "help")
                    button(W("All branches", "Все отделения", "כל הסניפים"), null, "all branches")
                }
            }.apply { toolkit = Toolkit.WEB }
        },
        Template("family calendar") { r ->
            page("family", Lex.familyCalendar) {
                bar(Pin.TOP, "bar") {
                    icon(null, "drawer", "menu")
                    text(W("December 2026", "Декабрь 2026", "דצמבר 2026"), "month").fill = true
                    icon(Words.today, "go_today", "today")
                    icon(Words.search, "search", "search")
                }
                strip("people") {
                    button(W("Everybody", "Все", "כולם"), "person_chip", "person everybody").selected = true
                    for (w in Lex.family.mixed(r, 2)) button(w, "person_chip", "person ${w.en}")
                }
                side("week") {
                    for (d in 21..27) {
                        key("$d", "day", "day $d").apply {
                            fill = true
                            selected = d == 25
                        }
                    }
                }
                list("agenda") {
                    val events = Lex.events.mixed(r, r.nextInt(3, 5))
                    val tomorrow = r.nextInt(2, 4)
                    var t = 8 * 60
                    for ((i, w) in events.withIndex()) {
                        if (i == 0) text(Words.today, "agenda_day")
                        if (i == tomorrow) {
                            text(Lex.tomorrow, "agenda_day")
                            t = 8 * 60
                        }
                        t += r.nextInt(1, 7) * 15
                        row("event", "event ${w.en}") {
                            down {
                                text(w, "event_title")
                                val who = Lex.family.flatten().random(r)
                                text(W("${clock(t)}, ${who.en}", "${clock(t)}, ${who.ru}", "${clock(t)}, ${who.he}"), "event_info")
                            }
                            icon(Lex.going, "event_yes", "going ${w.en}")
                            icon(Lex.notGoing, "event_no", "not going ${w.en}")
                        }
                    }
                }
                bar(Pin.BOTTOM, "quick_add") {
                    field(W("Lunch at grandma's on Sunday", "Обед у бабушки в воскресенье", "ארוחה אצל סבתא ביום ראשון"), "quick_text", "quick field")
                    icon(W("Add an event", "Добавить событие", "הוספת אירוע"), "quick_save", "quick add")
                }
            }
        },
        Template("cooking steps") { r ->
            val dish = Lex.dishes.random(r)
            page("cooking", dish.name) {
                bar(Pin.TOP, "toolbar") {
                    icon(Words.back, null, "back")
                    text(dish.name, "toolbar_title").fill = true
                    icon(W("Keep the screen on", "Не гасить экран", "השארת המסך דלוק"), "action_awake", "awake")
                    icon(null, "action_share", "share")
                }
                side("portions") {
                    val n = r.nextInt(2, 9)
                    text(W("Portions", "Порции", "מנות"), "portions_label").fill = true
                    key("−", "portions_step", "less portions").wide = 48
                    say("$n", "portions_value")
                    key("+", "portions_step", "more portions").wide = 48
                }
                side("section") {
                    text(W("Ingredients", "Продукты", "מצרכים"), "section_title").fill = true
                    button(W("To the shopping list", "В список покупок", "לרשימת הקניות"), "section_button", "shopping list")
                }
                for (w in dish.food.shuffled(r).take(r.nextInt(2, 5))) box(w, r.nextInt(3) == 0, "ingredient", "have ${w.en.substringBefore(',')}").high = 40
                text(W("How to cook", "Приготовление", "אופן ההכנה"), "section_title")
                list("steps") {
                    for ((i, step) in dish.steps.withIndex()) {
                        val (what, minutes) = step
                        down("step") {
                            side {
                                say("${i + 1}", "step_number")
                                text(what, "step_text").fill = true
                                tick(i == 0, "step_done", "done ${i + 1}")
                            }
                            if (minutes > 0) {
                                side {
                                    text(W("$minutes min", "$minutes мин", "$minutes דק'"), "step_time").fill = true
                                    icon(Lex.minuteLess, "step_shorter", "shorter ${i + 1}")
                                    icon(Lex.minuteMore, "step_longer", "longer ${i + 1}")
                                    button(Lex.timer, "step_timer", "timer ${i + 1}")
                                }
                            }
                        }
                    }
                }
            }
        },
        Template("language lesson") { r ->
            val task = Lex.sentences.random(r)
            val right = task.words.take(task.right)
            val used = right.take(r.nextInt(0, right.size))
            val sheet = El().apply {
                text(W("Not quite", "Не совсем так", "לא בדיוק"), "result_title")
                text(W("The right answer:", "Правильный ответ:", "התשובה הנכונה:"), "result_label")
                say(right.joinToString(" "), "result_answer")
                side("result_actions") {
                    icon(Lex.listen, "result_listen", "listen again")
                    icon(null, "result_discuss", "discuss")
                    icon(W("Report a mistake", "Сообщить об ошибке", "דיווח על טעות"), "result_report", "report")
                }
                button(Words.next, "result_next", "next")
                button(W("Explain my mistake", "Объяснить ошибку", "הסבר על הטעות"), "result_explain", "explain")
            }
            page("lesson", null) {
                bar(Pin.TOP, "lesson_top") {
                    icon(W("Leave the lesson", "Выйти из урока", "יציאה מהשיעור"), "lesson_close", "close")
                    kids += El(Role.PROGRESS, id = "lesson_progress", fill = true, high = 16)
                    say("♥ ${r.nextInt(1, 6)}", "lesson_hearts")
                }
                text(W("Translate this sentence", "Переведите предложение", "תרגום המשפט"), "lesson_task")
                side("prompt") {
                    icon(Lex.listen, "prompt_listen", "listen")
                    icon(W("Slowly", "Медленно", "לאט"), "prompt_slow", "listen slowly")
                    text(task.say, "prompt_text").fill = true
                }
                side("answer") {
                    for (w in used) key(w, "token", "take back $w")
                    if (used.isEmpty()) text(W("Tap the words below", "Нажимайте на слова внизу", "יש להקיש על המילים למטה"), "answer_hint")
                }
                // A word that is used already stays as a grey box.
                val cells = task.words.shuffled(r).map { w ->
                    val free = w !in used
                    El(Role.BUTTON, raw = w, id = "bank_token", press = true, enabled = free, secret = "word $w".takeIf { free }, fill = true, high = 48)
                }
                grid("word_bank", 3, cells)
                bar(Pin.BOTTOM, "lesson_bottom") {
                    button(W("Skip", "Пропустить", "דילוג"), "lesson_skip", "skip").fill = true
                    button(Lex.checkAnswer, "lesson_check", "check".takeIf { used.isNotEmpty() }).apply {
                        fill = true
                        enabled = used.isNotEmpty()
                    }
                }
            }.apply { if (r.nextInt(4) == 0) dialog = Dialog(sheet, null, null, sheet = true) }
        },
        Template("game levels") { r ->
            page("game", null) {
                bar(Pin.TOP, "hud") {
                    val lives = r.nextInt(1, 6)
                    icon(null, "hud_settings", "settings")
                    text(W("Lives: $lives", "Жизни: $lives", "חיים: $lives"), "hud_lives").fill = true
                    key("${r.nextInt(100, 9000)}", "hud_coins", "coins")
                    icon(W("Letters from friends", "Письма друзей", "מכתבים מחברים"), "hud_mail", "mail")
                }
                strip("events") {
                    for (w in Lex.gameEvents.shuffled(r)) {
                        tile("event", "event ${w.en}") {
                            val h = r.nextInt(2, 23)
                            text(w, "event_name")
                            text(W("$h h left", "ещё $h ч", "עוד $h שע'"), "event_time")
                        }
                    }
                }
                falseButton(Lex.worlds.random(r), "world")
                val first = r.nextInt(1, 12) * 10 + 1
                val now = first + r.nextInt(3, 15)
                val cells = (first until first + 20).map { n ->
                    val open = n <= now
                    El(id = "level", press = true, enabled = open, secret = "level $n".takeIf { open }, pad = 6, fill = true, selected = n == now).apply {
                        say("$n", "level_number")
                        when {
                            n < now -> say("★★☆".takeIf { r.nextBoolean() } ?: "★★★", "level_stars")
                            n == now -> text(W("here", "тут", "כאן"), "level_stars")
                            else -> icon(W("Locked", "Закрыто", "נעול"), "level_lock", press = false).high = 22
                        }
                    }
                }
                grid("level_grid", 4, cells)
                kids += ad("reward_slot", W("Watch a video, get 50 coins", "50 монет за видео", "50 מטבעות תמורת סרטון"), W("Watch", "Смотреть", "צפייה"))
                bar(Pin.BOTTOM, "game_bottom") {
                    icon(W("Shop", "Магазин", "חנות"), "game_shop", "shop")
                    button(W("Play", "Играть", "לשחק"), "game_play", "play").fill = true
                    icon(null, "game_friends", "friends")
                }
            }
        },
        Template("pharmacy order") { r ->
            page("pharmacy", Lex.myMedicines) {
                bar(Pin.TOP, "toolbar") {
                    icon(Words.back, null, "back")
                    text(Lex.myMedicines, "toolbar_title").fill = true
                    icon(W("Show to the pharmacist", "Показать в аптеке", "הצגה לרוקח"), "menu_show", "show to pharmacist")
                }
                row("branch", "branch") {
                    down {
                        text(W("Pick up here", "Забрать здесь", "איסוף מכאן"), "branch_label")
                        text(Lex.pharmacies.random(r), "branch_name")
                    }
                    button(W("Change", "Изменить", "שינוי"), "branch_change", "branch")
                }
                list("medicine_list") {
                    val offer = W("Hand cream, two for one", "Крем для рук, два по цене одного", "קרם ידיים, שניים במחיר אחד")
                    for ((i, w) in Lex.medicines.mixed(r, 3).withIndex()) {
                        if (i == 2) kids += ad("offer", offer, Words.add)
                        down("medicine") {
                            val left = r.nextInt(2, 40)
                            side {
                                text(w, "medicine_name").fill = true
                                icon(null, "medicine_info", "info ${w.en}")
                            }
                            text(W("Enough for $left more days", "Хватит ещё на $left дн.", "מספיק לעוד $left ימים"), "medicine_left")
                            side {
                                val original = r.nextBoolean()
                                choice(Lex.original, original, "medicine_kind", "original ${w.en}")
                                choice(Lex.copyOf, !original, "medicine_kind", "cheaper ${w.en}")
                            }
                            side {
                                key("−", "medicine_step", "less ${w.en}").wide = 48
                                say("${r.nextInt(1, 4)}", "medicine_count")
                                key("+", "medicine_step", "more ${w.en}").wide = 48
                                gap()
                                button(Lex.toBasket, "medicine_add", "basket ${w.en}")
                            }
                        }
                    }
                }
                bar(Pin.BOTTOM, "order_bar") {
                    down {
                        text(Words.total, "order_label")
                        say("${r.nextInt(20, 300)}.40 ₪", "order_sum")
                    }
                    button(W("Place the order", "Оформить заказ", "ביצוע הזמנה"), "order_button", "pay order")
                }
            }
        },
        Template("train tickets") { r ->
            page("tickets", Lex.myTickets) {
                bar(Pin.TOP, "a1") {
                    text(Lex.myTickets, "a2").fill = true
                    icon(null, "a3", "refresh")
                }
                side("b1") {
                    val n = r.nextInt(3, 40)
                    tab(W("Coming up", "Будущие", "קרובים"), "b2", "tab coming", open = true)
                    tab(W("Past ($n)", "Прошлые ($n)", "קודמים ($n)"), "b2", "tab past", open = false)
                }
                // There and back: the same two towns, only the other way round.
                for ((i, w) in Lex.routes.shuffled(r).take(r.nextInt(1, 3)).flatten().withIndex()) {
                    card("c1") {
                        val (day, coach, seat) = Triple(r.nextInt(26, 29) + i % 2 * 3, r.nextInt(1, 12), r.nextInt(1, 55))
                        val t = clock(r.nextInt(6 * 60, 21 * 60))
                        text(w, "c2")
                        text(W("$day Dec, $t", "$day декабря, $t", "$day בדצמבר, $t"), "c3")
                        text(W("Coach $coach, seat $seat", "Вагон $coach, место $seat", "קרון $coach, מושב $seat"), "c4")
                        side("d1") {
                            button(Lex.showTicket, "d2", "ticket ${w.en}").fill = true
                            icon(Lex.toCalendar, "d3", "calendar ${w.en}")
                            icon(Words.share, "d4", "share ${w.en}")
                            icon(null, "d5", "menu ${w.en}")
                        }
                        side("d1") {
                            button(Lex.otherSeat, "d6", "seat ${w.en}")
                            button(Lex.refund, "d6", "refund ${w.en}")
                        }
                    }
                }
                bar(Pin.BOTTOM, "e1") { button(W("Find a train", "Найти поезд", "חיפוש רכבת"), "e2", "find train").fill = true }
            }
        },
        Template("photo days") { r ->
            page("photos", null) {
                val chosen = r.nextInt(1, 6)
                bar(Pin.TOP, "selection_bar") {
                    icon(W("Cancel selection", "Отменить выбор", "ביטול הבחירה"), "selection_close", "cancel selection")
                    text(W("$chosen selected", "Выбрано: $chosen", "נבחרו $chosen"), "selection_count").fill = true
                    icon(Words.share, "selection_share", "share")
                    icon(null, "selection_album", "album")
                    icon(W("Move to trash", "В корзину", "העברה לאשפה"), "selection_delete", "trash")
                }
                strip("memories") {
                    for (w in Lex.memories.shuffled(r).take(3)) {
                        tile("memory", "memory ${w.en}") {
                            icon(null, "memory_photo", press = false)
                            text(w, "memory_title")
                        }
                    }
                }
                list("photo_list") {
                    var left = chosen
                    for ((n, w) in Lex.photoDays.take(r.nextInt(3, 6))) {
                        down("photo_day") {
                            side("photo_day_head") {
                                text(w, "photo_day_title").fill = true
                                tick(false, "photo_day_check", "whole day $n", Lex.wholeDay)
                            }
                            val times = List(r.nextInt(2, 8)) { clock(r.nextInt(8 * 60, 23 * 60)) }.distinct().sortedDescending()
                            for (line in times.chunked(4)) {
                                side("photo_line") {
                                    for (t in line) {
                                        val mine = left > 0 && r.nextInt(3) == 0
                                        if (mine) left--
                                        icon(Lex.taken(film = r.nextInt(8) == 0, day = n, at = t), "photo", "photo $n $t").apply {
                                            hold = true
                                            check = true
                                            on = mine
                                            wide = 100
                                            high = 100
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                nav("nav_title", W("Photos", "Фото", "תמונות"), W("Albums", "Альбомы", "אלבומים"), W("Memories", "Воспоминания", "זיכרונות"))
            }
        },
        Template("music queue") { r ->
            page("music", Lex.queueOfSongs) {
                bar(Pin.TOP, "queue_bar") {
                    icon(W("Close the queue", "Закрыть очередь", "סגירת התור"), "queue_close", "close")
                    text(Lex.queueOfSongs, "queue_title").fill = true
                    button(W("Clear", "Очистить", "ניקוי"), "queue_clear", "clear")
                }
                val songs = Lex.songs.mixed(r, r.nextInt(3, 5))
                side("now") {
                    icon(null, "now_cover", press = false)
                    down {
                        say(songs.first(), "now_title")
                        text(W("Paused", "На паузе", "מושהה"), "now_label")
                    }
                    icon(Words.like, "now_like", "like")
                }
                toggle(W("Go on with similar songs", "Продолжать похожими песнями", "המשך עם שירים דומים"), r.nextBoolean(), "autoplay", "autoplay")
                list("queue_list") {
                    text(W("Next in the queue", "Далее в очереди", "הבאים בתור"), "queue_heading")
                    val from = r.nextInt(2, 4)
                    val offer = W("Listen without ads", "Слушайте без рекламы", "האזנה ללא פרסומות")
                    for ((i, s) in songs.drop(1).withIndex()) {
                        if (i == from) text(W("Next from: Morning mix", "Далее из: Утренний микс", "הבאים מתוך: מיקס בוקר"), "queue_heading")
                        if (i == 1) kids += ad("promo_row", offer, W("Try", "Попробовать", "לנסות"))
                        row("queue_song", "song $s") {
                            icon(null, "song_drag", press = false)
                            down {
                                say(s, "song_title")
                                say("${Lex.singers.random(r)} · ${r.nextInt(2, 6)}:${r.nextInt(10, 60)}", "song_info")
                            }
                            icon(Lex.fromQueue, "song_remove", "remove $s")
                            icon(null, "song_menu", "menu $s")
                        }
                    }
                }
                bar(Pin.BOTTOM, "queue_controls") {
                    icon(W("Shuffle", "Перемешать", "ערבוב"), "control_shuffle", "shuffle").fill = true
                    icon(W("Previous song", "Предыдущая песня", "השיר הקודם"), "control_previous", "previous").fill = true
                    icon(Words.play, "control_play", "play").fill = true
                    icon(W("Next song", "Следующая песня", "השיר הבא"), "control_next", "next").fill = true
                    icon(null, "control_devices", "devices").fill = true
                }
            }
        },
        Template("group with reactions") { r ->
            page("messenger", null) {
                bar(Pin.TOP, "chat_top") {
                    val n = r.nextInt(12, 60)
                    icon(Words.back, "chat_back", "back")
                    tile("chat_info", "group info") {
                        text(Lex.groups.random(r), "chat_name")
                        text(W("$n members", ru(n, "участник", "участника", "участников"), "$n חברים"), "chat_members")
                    }.fill = true
                    icon(Words.call, "chat_call", "call")
                    icon(null, "chat_menu", "menu")
                }
                side("pinned") {
                    text(W("Pinned: list for Thursday", "Закреплено: список на четверг", "הודעה נעוצה: רשימה ליום חמישי"), "pinned_text").fill = true
                    icon(W("Unpin", "Открепить", "ביטול הנעיצה"), "pinned_close", "unpin")
                }
                list("bubbles") {
                    val bodies = Lex.bodies.shuffled(r).iterator()
                    val voice = r.nextInt(0, 5)
                    for ((i, p) in Lex.friends.mixed(r, 3).withIndex()) {
                        down("bubble") {
                            say(p, "bubble_author")
                            if (i == voice) {
                                side("bubble_voice") {
                                    icon(Words.play, "voice_play", "play $p")
                                    say("0:${r.nextInt(10, 60)}", "voice_length").fill = true
                                    key("1×", "voice_speed", "speed 1 $p")
                                }
                            } else {
                                if (i > 0 && r.nextInt(4) == 0) text(W("Answer to a message", "Ответ на сообщение", "תגובה להודעה"), "bubble_quote")
                                say(bodies.next(), "bubble_body")
                            }
                            side("bubble_reactions") {
                                for (e in listOf("👍", "❤️", "😂").take(r.nextInt(0, 4))) key("$e ${r.nextInt(1, 20)}", "reaction", "$e $p")
                                icon(Lex.react, "reaction_add", "react $p")
                                say(clock(r.nextInt(7 * 60, 23 * 60)), "bubble_time")
                            }
                        }
                    }
                }
                bar(Pin.BOTTOM, "compose") {
                    icon(Words.emoji, "compose_emoji", "emoji")
                    field(Words.typeHere, "compose_text", "message field")
                    icon(Words.attach, "compose_attach", "attach")
                    icon(Words.voice, "compose_voice", "voice")
                }
            }
        },
        Template("doctor times") { r ->
            page("doctors", Lex.familyDoctor) {
                bar(Pin.TOP, "toolbar") {
                    icon(Words.back, "nav_up", "back")
                    text(Lex.familyDoctor, "toolbar_title").fill = true
                    icon(W("Only near me", "Только рядом", "רק קרוב אליי"), "menu_near", "near")
                    icon(null, "menu_filter", "filter")
                }
                side("dates") {
                    button(Words.today, "date_chip", "date today")
                    button(Lex.tomorrow, "date_chip", "date tomorrow").selected = true
                    button(W("Sun 27 Dec", "Вс 27 дек.", "ראשון 27 בדצמ'"), "date_chip", "date 27")
                }
                list("doctor_list") {
                    val times = List(5) { clock(8 * 60 + it * 80 + r.nextInt(0, 4) * 20) }
                    for (d in Lex.doctors.mixed(r, r.nextInt(2, 4))) {
                        down("doctor") {
                            side {
                                icon(null, "doctor_photo", press = false)
                                down {
                                    val (room, floor) = r.nextInt(1, 40) to r.nextInt(1, 5)
                                    say(d, "doctor_name")
                                    text(W("Room $room, floor $floor", "Кабинет $room, этаж $floor", "חדר $room, קומה $floor"), "doctor_place")
                                }
                                icon(Lex.myDoctor, "doctor_star", "star $d")
                            }
                            side("doctor_times") {
                                // Two doctors are often free at the same time.
                                for (t in times.shuffled(r).take(r.nextInt(1, 4)).sorted()) key(t, "time_chip", "time $t $d")
                                button(Lex.moreTimes, "time_more", "more times $d")
                            }
                        }
                    }
                }
                bar(Pin.BOTTOM, "help_bar") {
                    button(W("Call the front desk", "Позвонить в регистратуру", "חיוג למזכירות"), "help_call", "call desk").fill = true
                }
            }
        },
        Template("before the shift") { r ->
            page("courier", Lex.beforeShift) {
                bar(Pin.TOP, "toolbar") {
                    text(Lex.beforeShift, "title").fill = true
                    icon(W("Call the dispatcher", "Позвонить диспетчеру", "חיוג למוקד"), "call_dispatcher", "call dispatcher")
                }
                // Only somebody who has done everything can start.
                val ready = r.nextBoolean()
                val todo = Lex.checks.mixed(r, 4)
                val done = (if (ready) todo else todo.shuffled(r).take(r.nextInt(0, 4))).toSet()
                val (n, all) = done.size to todo.size
                text(W("$n of $all done", "Готово $n из $all", "בוצעו $n מתוך $all"), "progress_text")
                for (w in todo) {
                    side("check_row") {
                        val t = "7:${r.nextInt(10, 60)}"
                        down {
                            text(w, "check_title")
                            text(if (w in done) W("Sent at $t", "Отправлено в $t", "נשלח ב-$t") else Lex.notDone, "check_state")
                        }
                        icon(null, "check_help", "example ${w.en}")
                        button(if (w in done) Lex.photoAgain else Lex.takePhoto, "check_button", "photo ${w.en}")
                    }
                }
                toggle(W("I am wearing the uniform", "Я в форме", "אני במדים"), ready || r.nextBoolean(), "check_switch", "uniform")
                toggle(W("The phone is charged", "Телефон заряжен", "הטלפון טעון"), ready || r.nextBoolean(), "check_switch", "charged")
                row("check_link", "zone") {
                    text(W("My area today", "Мой район сегодня", "האזור שלי היום"), "link_title").fill = true
                    text(Lex.areas.random(r), "link_value")
                }
                bar(Pin.BOTTOM, "bottom") {
                    button(Lex.startShift, "start_shift", "start shift".takeIf { ready }).apply {
                        fill = true
                        enabled = ready
                    }
                }
            }
        },
        Template("stock count") { r ->
            page("stock", Lex.stock) {
                bar(Pin.TOP, "toolbar") {
                    icon(Words.back, "home", "back")
                    text(Lex.stock, "title").fill = true
                    icon(null, "action_sync", "sync")
                }
                side("search_line") {
                    field(W("Name or barcode", "Название или штрихкод", "שם או ברקוד"), "search_field", "search field")
                    icon(W("Scan", "Сканировать", "סריקה"), "search_scan", "scan")
                }
                side("departments") {
                    for ((i, w) in Lex.departments.withIndex()) tab(w, "department", "department ${w.en}", open = i == 0)
                }
                list("stock_list") {
                    for (w in Lex.goods.mixed(r, r.nextInt(3, 5))) {
                        row("stock_row") {
                            down {
                                val n = r.nextInt(2, 40)
                                text(w, "stock_name")
                                text(W("yesterday $n", "вчера $n", "אתמול $n"), "stock_before")
                            }
                            key("−", "stock_button", "less ${w.en}").wide = 44
                            key("${r.nextInt(0, 40)}", "stock_value", "number ${w.en}").wide = 56
                            key("+", "stock_button", "more ${w.en}").wide = 44
                            icon(Lex.badGoods, "stock_bad", "bad ${w.en}")
                        }
                    }
                }
                bar(Pin.BOTTOM, "bottom") {
                    button(W("Save draft", "Сохранить черновик", "שמירת טיוטה"), "save_draft", "save draft").fill = true
                    button(W("Send the count", "Отправить", "שליחת הספירה"), "send_count", "send count").fill = true
                }
            }
        },
        Template("meter readings") { r ->
            page("meters", Lex.meters, "com.browser") {
                side("header") {
                    val n = r.nextInt(2, 90)
                    text(W("Flat $n", "Квартира $n", "דירה $n")).fill = true
                    button(W("Other address", "Другой адрес", "כתובת אחרת"), null, "other address").high = 36
                }
                text(Lex.meters, "h1")
                text(W("Please send them between the 20th and the 26th", "Передайте с 20 по 26 число", "יש לשלוח בין ה-20 ל-26 בחודש"))
                for (w in Lex.meterNames) {
                    down("meter") {
                        val last = r.nextInt(100, 9000)
                        side {
                            text(w).fill = true
                            text(W("last time $last", "прошлые: $last", "קודם: $last"))
                        }
                        side {
                            field(Lex.newReading, "reading", "reading ${w.en}")
                            button(Lex.readingPhoto, null, "photo ${w.en}")
                        }
                    }
                }
                box(W("Send a copy to my e-mail", "Прислать копию на почту", "שליחת עותק לדוא\"ל"), r.nextBoolean(), "copy", "copy")
                side {
                    button(W("Send readings", "Передать показания", "שליחת הקריאות"), "submit", "send readings")
                    button(W("Past readings", "Прошлые показания", "קריאות קודמות"), null, "past readings")
                }
            }.apply { toolkit = Toolkit.WEB }
        },
        Template("house doors") { r ->
            page("doors", Lex.doors) {
                bar(Pin.TOP, "header") {
                    text(Lex.doors, "header_title").fill = true
                    icon(Words.notifications, "header_bell", "notifications")
                    icon(null, "header_settings", "settings")
                }
                row("missed_call", "missed call") {
                    val t = clock(r.nextInt(8 * 60, 22 * 60))
                    text(W("Somebody rang at $t", "Вам звонили в домофон в $t", "צלצלו באינטרקום ב-$t"), "missed_text").fill = true
                    icon(null, "missed_arrow", press = false)
                }
                for (w in Lex.doorNames.mixed(r, r.nextInt(2, 4))) {
                    card("door") {
                        picture(70).id = "door_picture"
                        side("door_line") {
                            down {
                                text(w, "door_name")
                                if (r.nextInt(5) == 0) {
                                    text(W("No connection", "Нет связи", "אין חיבור"), "door_state")
                                } else {
                                    text(W("Closed", "Закрыто", "סגור"), "door_state")
                                }
                            }
                            icon(null, "door_look", "look ${w.en}")
                            icon(Lex.whoCame, "door_history", "who came ${w.en}")
                            button(Lex.openDoor, "door_open", "open ${w.en}")
                        }
                    }
                }
                bar(Pin.BOTTOM, "guest") { button(W("Code for a guest", "Код для гостя", "קוד לאורח"), "guest_code", "guest code").fill = true }
            }
        },
        Template("robot vacuum") { r ->
            page("vacuum", Lex.vacuum) {
                bar(Pin.TOP) {
                    icon(Words.back, null, "back")
                    text(Lex.vacuum).fill = true
                    icon(null, "more", "more")
                }
                val n = r.nextInt(20, 100)
                text(W("Charging, $n%", "Заряжается, $n%", "בטעינה, $n%"), "state")
                picture(120).id = "floor_map"
                side("line") {
                    text(W("Rooms", "Комнаты", "חדרים"), "caption").fill = true
                    button(W("All rooms", "Все комнаты", "כל החדרים"), "caption_button", "all rooms")
                }
                for (w in Lex.rooms.mixed(r, 2)) box(w, r.nextInt(3) == 0, "room", "room ${w.en}").high = 44
                // Two scales with the same words. Only the title of the box says which one it is.
                for ((w, steps) in Lex.scales) {
                    val now = steps.indices.random(r)
                    down("scale") {
                        text(w, "scale_title")
                        side("scale_steps") {
                            for ((i, s) in steps.withIndex()) choice(s, i == now, "scale_step", "${w.en} ${s.en}")
                        }
                    }
                }
                row("option", "schedule") {
                    text(Lex.schedule, "option_title").fill = true
                    text(W("on weekdays, 10:00", "по будням, 10:00", "בימי חול, 10:00"), "option_value")
                }
                bar(Pin.BOTTOM, "actions") {
                    button(W("To the dock", "На базу", "לעמדת הטעינה"), "action", "dock").fill = true
                    button(Lex.cleanUp, "action", "clean").fill = true
                }
            }
        },
        Template("food diary") { r ->
            page("meals", Lex.foodDiary) {
                bar(Pin.TOP, "toolbar") {
                    icon(W("Previous day", "Предыдущий день", "היום הקודם"), "day_prev", "day before")
                    text(W("Today, 25 Dec", "Сегодня, 25 декабря", "היום, 25 בדצמבר"), "day_title").fill = true
                    icon(W("Next day", "Следующий день", "היום הבא"), "day_next", "day after")
                }
                side("sum") {
                    val n = r.nextInt(300, 1600)
                    text(W("$n of 1900 kcal", "$n из 1900 ккал", "$n מתוך 1900 קק\"ל"), "sum_text").fill = true
                    button(W("Goal", "Цель", "יעד"), "sum_goal", "goal")
                }
                side("water") {
                    val glasses = r.nextInt(2, 9)
                    text(W("Water, $glasses glasses", "Вода, стаканов: $glasses", "מים, $glasses כוסות"), "water_text").fill = true
                    icon(W("One glass less", "Убрать стакан", "כוס אחת פחות"), "water_less", "water less")
                    icon(W("One more glass", "Ещё стакан", "עוד כוס"), "water_more", "water more")
                }
                // The same food is eaten more than once a day.
                val foods = Lex.foods.mixed(r, 2)
                for (meal in Lex.meals) {
                    card("meal") {
                        val eaten = foods.shuffled(r).take(r.nextInt(0, 3)).associateWith { r.nextInt(20, 400) }
                        side("meal_head") {
                            val n = eaten.values.sum()
                            text(meal, "meal_name").fill = true
                            text(W("$n kcal", "$n ккал", "$n קק\"ל"), "meal_sum")
                            icon(null, "meal_photo", "photo ${meal.en}")
                            icon(Lex.addFood, "meal_add", "add food ${meal.en}")
                        }
                        for ((w, n) in eaten) {
                            side("food") {
                                text(w, "food_name").fill = true
                                say("$n", "food_sum")
                                icon(Lex.removeFood, "food_remove", "remove ${meal.en} ${w.en}")
                            }
                        }
                    }
                }
                nav("nav_item", Lex.foodDiary, W("Recipes", "Рецепты", "מתכונים"), W("Weight", "Вес", "משקל"), Words.profile)
            }
        },
        Template("baby log") { r ->
            page("baby", Lex.babyLog) {
                bar(Pin.TOP, "toolbar") {
                    text(Lex.babies.random(r), "baby_name").fill = true
                    icon(W("Chart", "График", "גרף"), "action_chart", "chart")
                    icon(null, "action_share", "share")
                }
                val n = r.nextInt(1, 4)
                text(W("Fed $n h ago", "Кормление: $n ч назад", "האכלה: לפני $n שע'"), "last_text")
                for (line in Lex.babyTiles.chunked(3)) {
                    side("tiles") {
                        for (w in line) {
                            tile("tile", "add ${w.en}") {
                                icon(null, "tile_icon", press = false)
                                text(w, "tile_name")
                            }.fill = true
                        }
                    }
                }
                side("sleep") {
                    down {
                        text(W("Last sleep", "Последний сон", "שינה אחרונה"), "sleep_title")
                        say("0:${r.nextInt(10, 60)}", "sleep_clock")
                    }
                    button(Lex.fellAsleep, "sleep_button", "sleep")
                }
                list("log") {
                    var t = r.nextInt(15 * 60, 21 * 60)
                    for (i in 0 until r.nextInt(4, 9)) {
                        if (i == 0) text(Words.today, "log_day")
                        t -= r.nextInt(20, 100)
                        val m = r.nextInt(5, 25)
                        row("entry", "entry ${clock(t)}") {
                            val what = Lex.babyTiles.indices.random(r)
                            say(clock(t), "entry_time")
                            down {
                                text(Lex.babyTiles[what], "entry_name")
                                if (what < 2) text(W("$m min", "$m мин", "$m דק'"), "entry_info")
                                if (what == 2) text(W("${m}0 ml", "${m}0 мл", "${m}0 מ\"ל"), "entry_info")
                            }
                            icon(Lex.note, "entry_note", "note ${clock(t)}")
                            icon(null, "entry_delete", "delete ${clock(t)}")
                        }
                    }
                }
            }
        },
        Template("screen time") { r ->
            page("screentime", Lex.screenTime) {
                bar(Pin.TOP, "toolbar") {
                    icon(Words.back, "up", "back")
                    text(Lex.screenTime, "toolbar_title").fill = true
                    icon(null, "menu_help", "help")
                }
                side("children") {
                    for ((i, name) in Lex.children.random(r).withIndex()) tab(W(name), "child_tab", "child $name", open = i == 0)
                }
                side("total") {
                    val (h, m) = r.nextInt(1, 5) to r.nextInt(10, 60)
                    down {
                        text(W("Today $h h $m min", "Сегодня $h ч $m мин", "היום $h שע' $m דק'"), "total_text")
                        text(W("Limit 3 h", "Лимит 3 ч", "מגבלה 3 שע'"), "total_limit")
                    }
                    button(Lex.lockPhone, "lock_now", "lock phone")
                }
                toggle(W("No phone at night", "Ночью без телефона", "בלי טלפון בלילה"), r.nextBoolean(), "night", "night")
                list("app_list") {
                    for (a in Lex.apps.mixed(r, r.nextInt(3, 5))) {
                        row("app_row") {
                            icon(null, "app_icon", press = false)
                            down {
                                val m = r.nextInt(5, 60)
                                say(a, "app_name")
                                text(W("$m min of 1 h", "$m мин из 1 ч", "$m דק' מתוך שעה"), "app_used")
                            }
                            button(Lex.quarterMore, "app_more", "15 more $a")
                            icon(Lex.blockApp, "app_block", "block $a")
                        }
                    }
                }
            }
        },
        Template("translator") { r ->
            page("translator", null) {
                bar(Pin.TOP, "languages") {
                    button(W("Italian", "Итальянский", "איטלקית"), "language", "language from").fill = true
                    icon(null, "languages_swap", "swap")
                    button(W("English", "Английский", "אנגלית"), "language", "language to").fill = true
                }
                val (said, meant) = Lex.phrases.random(r)
                card("source") {
                    side {
                        field(W("Enter text", "Введите текст", "הקלדת טקסט"), "source_text", "text field", raw = said)
                        icon(W("Clear the text", "Очистить текст", "מחיקת הטקסט"), "source_clear", "clear")
                    }
                    side("text_actions") {
                        icon(Lex.listen, "text_listen", "listen original")
                        icon(Lex.copyText, "text_copy", "copy original")
                        gap()
                        say("${said.length} / 5000", "text_length")
                    }
                }
                card("result") {
                    say(meant, "result_text")
                    side("text_actions") {
                        icon(Lex.listen, "text_listen", "listen translation")
                        icon(Lex.copyText, "text_copy", "copy translation")
                        icon(null, "text_share", "share")
                        icon(Words.saveIt, "text_save", "save")
                    }
                }
                side("inputs") {
                    button(W("Talk", "Разговор", "שיחה"), "input", "talk").fill = true
                    button(Words.camera, "input", "camera").fill = true
                    button(W("Handwriting", "От руки", "כתב יד"), "input", "handwriting").fill = true
                }
                side("history_head") {
                    text(W("History", "История", "היסטוריה"), "history_title").fill = true
                    button(W("Delete all", "Удалить всё", "מחיקת הכול"), "history_delete", "delete history")
                }
                list("history_list") {
                    for ((a, b) in Lex.phrases.filter { it.first != said }.shuffled(r).take(r.nextInt(3, 7))) {
                        row("history_row", "phrase $a") {
                            down {
                                say(a, "history_from")
                                say(b, "history_to")
                            }
                            icon(Words.saveIt, "history_save", "keep $a")
                        }
                    }
                }
            }
        },
        Template("wifi networks") { r ->
            page("wifi", Lex.network, "com.android.settings") {
                bar(Pin.TOP, "action_bar") {
                    icon(Words.back, null, "back")
                    text(Lex.network).fill = true
                    icon(W("Search again", "Искать снова", "חיפוש מחדש"), "scan_button", "scan again")
                    icon(null, "help", "help")
                }
                toggle(W("Use Wi-Fi", "Использовать Wi-Fi", "שימוש ב-Wi-Fi"), true, "main_switch_bar", "main switch")
                list("recycler_view") {
                    val near = Lex.networks.mixed(r, r.nextInt(3, 6))
                    for ((i, n) in near.withIndex()) {
                        row("preference", "network $n") {
                            icon(null, "icon", press = false)
                            down {
                                say(n, "title")
                                if (i == 0) text(W("Connected", "Подключено", "מחובר"), "summary")
                                if (i in 1..2) text(W("Saved", "Сохранена", "נשמרה"), "summary")
                            }
                            when (i) {
                                0 -> icon(W("Network settings", "Настройки сети", "הגדרות הרשת"), "settings_button", "network settings")
                                else -> icon(null, "lock", press = false)
                            }
                        }
                    }
                    row("preference", "add network") { text(W("Add network", "Добавить сеть", "הוספת רשת"), "title").fill = true }
                    row("preference", "saved networks") {
                        val m = r.nextInt(3, 30)
                        down {
                            text(W("Saved networks", "Сохранённые сети", "רשתות שמורות"), "title")
                            text(W("$m networks", ru(m, "сеть", "сети", "сетей"), "$m רשתות"), "summary")
                        }
                    }
                }
            }
        },
        Template("share sheet") { r ->
            val sheet = El().apply {
                val n = r.nextInt(2, 9)
                side("chooser_header") {
                    text(W("Share: $n photos", "Отправить фото: $n", "שיתוף $n תמונות"), "title").fill = true
                    icon(W("Edit", "Изменить", "עריכה"), "chooser_edit", "edit")
                    icon(null, "chooser_copy", "copy")
                }
                strip("chooser_people") {
                    for (p in Lex.friends.mixed(r, 2).take(5)) {
                        tile("chooser_target", "person $p") {
                            icon(null, "target_icon", press = false)
                            say(p, "target_name")
                            say(Lex.messengers.random(r), "target_app")
                        }
                    }
                }
                val cells = Lex.targets.mixed(r, 4).take(8).map { w ->
                    El(id = "chooser_app", press = true, secret = "app ${w.en}", pad = 6, fill = true).apply {
                        icon(null, "app_icon", press = false)
                        text(w, "app_name")
                    }
                }
                grid("chooser_apps", 4, cells)
                row("chooser_action", "nearby") {
                    icon(null, "action_icon", press = false)
                    text(W("Send to a device nearby", "Отправить на устройство рядом", "שליחה למכשיר קרוב"), "action_text").fill = true
                }
            }
            page("chooser", null, "com.android.intentresolver") { picture(500) }.apply {
                dialog = Dialog(sheet, W("Share", "Поделиться", "שיתוף"), null, sheet = true)
            }
        },
        Template("tv remote") { r ->
            page("remote", Lex.remote) {
                bar(Pin.TOP, "remote_top") {
                    button(Lex.televisions.random(r), "remote_device", "device").fill = true
                    icon(W("Keyboard", "Клавиатура", "מקלדת"), "remote_keyboard", "keyboard")
                    icon(null, "remote_settings", "settings")
                }
                side("remote_line") {
                    icon(W("Power", "Питание", "הפעלה וכיבוי"), "remote_power", "power").fill = true
                    icon(W("Source", "Источник", "מקור"), "remote_source", "source").fill = true
                    icon(Words.mute, "remote_mute", "mute").fill = true
                }
                val spoken = r.nextInt(3) != 0
                side("arrows") {
                    gap()
                    icon(W("Up", "Вверх", "למעלה").takeIf { spoken }, "arrow_up", "arrow up").fill = true
                    gap()
                }
                side("arrows") {
                    icon(W("Rewind", "Перемотать назад", "הרצה אחורה"), "arrow_rewind", "arrow rewind").fill = true
                    key("OK", "arrow_ok", "arrow ok").fill = true
                    icon(W("Fast forward", "Перемотать вперёд", "הרצה קדימה"), "arrow_forward", "arrow forward").fill = true
                }
                side("arrows") {
                    gap()
                    icon(W("Down", "Вниз", "למטה").takeIf { spoken }, "arrow_down", "arrow down").fill = true
                    gap()
                }
                side("remote_line") {
                    icon(Words.back, "remote_back", "tv back").fill = true
                    icon(W("Home screen", "Главный экран", "מסך הבית"), "remote_home", "tv home").fill = true
                    icon(null, "remote_menu", "tv menu").fill = true
                }
                // Plus and minus twice: the name of the column is all there is.
                side("columns") {
                    for (w in listOf(Lex.volume, Lex.channel)) {
                        down("column") {
                            key("+", "column_step", "${w.en} up").fill = true
                            text(w, "column_name")
                            key("−", "column_step", "${w.en} down").fill = true
                        }
                    }
                }
                strip("tv_apps") {
                    for (w in Lex.tvApps.mixed(r, 3)) button(w, "tv_app", "tv app ${w.en}")
                }
                side("sleep_line") {
                    val m = r.nextInt(2, 9) * 10
                    text(if (r.nextBoolean()) W("Off in $m min", "Выключится через $m мин", "כיבוי בעוד $m דק'") else Lex.sleepTimer, "sleep_text").fill = true
                    icon(W("Set the sleep timer", "Настроить таймер сна", "כיוון טיימר השינה"), "sleep_set", "sleep timer")
                }
                grid("digits", 5, ((1..9) + 0).map { El(Role.BUTTON, raw = "$it", id = "digit", press = true, secret = "digit $it", fill = true, high = 48) })
            }
        },
    )
}

/** One dish: its name, what goes into it, and the steps with their minutes. */
private class Dish(val name: W, val food: List<W>, val steps: List<Pair<W, Int>>)

/** A sentence to translate. The first [right] of the [words] are the answer, the others are there to mislead. */
private class Sentence(val say: W, val right: Int, val words: List<String>)

/** The words of these pages. What stands on several buttons is one and the same object, so the test knows that they are twins. */
private object Lex {
    val tomorrow = W("Tomorrow", "Завтра", "מחר")
    val schedule = W("Schedule", "Расписание", "לוח זמנים")
    val listen = W("Listen", "Прослушать", "השמעה", listOf(W("Play the sound", "Воспроизвести звук", "השמעת הקול")))

    val parking = W("Parking", "Парковка", "חניה")
    val cars = listOf(
        listOf("Mazda" to "412-33-801", "Mazda" to "412-38-301"),
        listOf("Лада" to "К456МН 77", "Лада" to "К465МН 77"),
        listOf("Kia" to "77-304-51"),
        listOf("רכב עבודה" to "550-17-902"),
    )
    val recentPlaces = listOf(
        listOf(W("Clinic", "Поликлиника", "המרפאה"), W("Clinic, back yard", "Поликлиника, двор", "המרפאה, החצר האחורית")),
        listOf(W("Office", "Работа", "העבודה")),
        listOf(W("Market", "Рынок", "השוק"), W("Market, upper level", "Рынок, верхний ярус", "השוק, הקומה העליונה")),
        listOf(W("Grandma", "Бабушка", "סבתא")),
    )
    val startParking = W(
        "Start parking",
        "Начать парковку",
        "התחלת חניה",
        like = listOf(W("Park here", "Припарковаться здесь", "הפעלת חניה")),
        after = W("End parking", "Закончить парковку", "סיום חניה"),
    )

    val parcels = W("Parcels", "Посылки", "חבילות")
    val parcelsFrom = listOf(
        listOf(W("Book shop", "Книжный магазин", "חנות הספרים"), W("Book shop, second box", "Книжный магазин, вторая коробка", "חנות הספרים, קופסה שנייה")),
        listOf(W("Shoes", "Обувь", "נעליים"), W("Shoes, exchange", "Обувь, обмен", "נעליים, החלפה")),
        listOf(W("Grandma", "Бабушка", "סבתא")),
        listOf(W("Spare parts", "Запчасти", "חלקי חילוף")),
    )
    val stages = listOf(
        W("Accepted", "Принято", "התקבלה"),
        W("On the way", "В пути", "בדרך"),
        W("At the pick-up point", "В пункте выдачи", "בנקודת האיסוף"),
        W("Handed over", "Вручено", "נמסרה"),
    )
    val showCode = W("Show code", "Показать код", "הצגת הקוד", listOf(W("Pick-up code", "Код получения", "קוד איסוף")))
    val gotIt = W("I have it", "Уже у меня", "כבר אצלי", listOf(W("Confirm receipt", "Подтвердить получение", "אישור קבלה")))
    val otherDay = W("Another day", "Другой день", "יום אחר", listOf(W("Change the date", "Перенести доставку", "שינוי מועד")))
    val returnIt = W("Send back", "Вернуть", "החזרה")

    val timetable = W("Timetable", "Расписание", "מערכת שעות")
    val classNames = listOf(W("7B", "7Б", "ז'2"), W("11A", "11А", "י\"א1"), W("3C", "3В", "ג'3"))
    val weekdays = listOf(
        W("Sun", "Вс", "א'"),
        W("Mon", "Пн", "ב'"),
        W("Tue", "Вт", "ג'"),
        W("Wed", "Ср", "ד'"),
        W("Thu", "Чт", "ה'"),
        W("Fri", "Пт", "ו'"),
        W("Sat", "Сб", "ש'"),
    )
    val subjects = listOf(
        listOf(W("English", "Английский", "אנגלית"), W("English, group 2", "Английский, группа 2", "אנגלית, קבוצה 2")),
        listOf(W("Algebra", "Алгебра", "אלגברה"), W("Geometry", "Геометрия", "גאומטריה")),
        listOf(W("History", "История", "היסטוריה"), W("Art history", "История искусств", "תולדות האמנות")),
        listOf(W("PE", "Физкультура", "חינוך גופני")),
        listOf(W("Biology", "Биология", "ביולוגיה"), W("Biology, lab", "Биология, практикум", "ביולוגיה, מעבדה")),
    )
    val attachment = W("Attached file", "Вложение", "קובץ מצורף")
    val remind = W("Remind me", "Напомнить", "תזכורת", after = W("Don't remind me", "Не напоминать", "ביטול התזכורת"))

    val gymDays = listOf(W("Leg day", "День ног", "אימון רגליים"), W("Back and arms", "Спина и руки", "גב וידיים"), W("Whole body", "Всё тело", "כל הגוף"))
    val exercises = listOf(
        listOf(W("Squats", "Приседания", "סקוואט"), W("Squats with dumbbells", "Приседания с гантелями", "סקוואט עם משקולות")),
        listOf(W("Bench press", "Жим лёжа", "לחיצת חזה"), W("Incline bench press", "Жим на наклонной скамье", "לחיצת חזה בשיפוע")),
        listOf(W("Leg press", "Жим ногами", "לחיצת רגליים"), W("Leg curl", "Сгибание ног", "כפיפת ברכיים")),
        listOf(W("Seated row", "Тяга сидя", "חתירה בישיבה"), W("Bent-over row", "Тяга в наклоне", "חתירה בהטיה")),
    )
    val howTo = W("How to do it", "Как делать", "איך עושים", listOf(W("Show the video", "Показать видео", "הצגת הסרטון")))
    val addSet = W("Add a set", "Добавить подход", "הוספת סט", listOf(W("One more set", "Ещё подход", "עוד סט")))

    val trips = listOf(
        W("Weekend at the lake", "Выходные на озере", "סוף שבוע באגם"),
        W("Our flat", "Наша квартира", "הדירה שלנו"),
        W("Trip to the mountains", "Поездка в горы", "טיול להרים"),
    )
    val expenses = W("Expenses", "Расходы", "הוצאות")
    val bought = listOf(
        listOf(W("Pizza", "Пицца", "פיצה"), W("Pizza for the road", "Пицца в дорогу", "פיצה לדרך")),
        listOf(W("Petrol", "Бензин", "דלק"), W("Petrol, way back", "Бензин, обратно", "דלק, בחזור")),
        listOf(W("Boat", "Лодка", "סירה")),
        listOf(W("Breakfast", "Завтрак", "ארוחת בוקר"), W("Breakfast on Sunday", "Завтрак в воскресенье", "ארוחת בוקר ביום ראשון")),
    )
    val friends = listOf(
        listOf("Max", "Max R.", "Maxim"),
        listOf("Dana", "Dana and Tom"),
        listOf("Лена", "Лена К."),
        listOf("Лёша", "Алёша"),
        listOf("נועם", "נועה"),
        listOf("Grandpa"),
        listOf("יעל"),
    )
    val nudge = W("Remind", "Напомнить", "תזכורת", listOf(W("Send a reminder", "Отправить напоминание", "שליחת תזכורת")))
    val settled = W(
        "Settled",
        "Рассчитались",
        "סגרנו",
        like = listOf(W("Mark as settled", "Долг закрыт", "סימון כסגור")),
        after = W("Undo", "Вернуть", "ביטול הסגירה"),
    )

    val youGetBack = W("You get back", "Вам вернут", "יחזירו לך")
    val youOweAll = W("You owe in all", "Всего вы должны", "סך החוב שלך")

    fun owesYou(n: Int): W = W("owes you $n ₪", "вам должен $n ₪", "חייב/ת לך $n ₪")

    fun youOwe(n: Int): W = W("you owe $n ₪", "вы должны $n ₪", "יש לך חוב של $n ₪")

    val lamps = listOf(
        W("Kitchen lamp", "Лампа на кухне", "המנורה במטבח"),
        W("Lamp by the bed", "Лампа у кровати", "המנורה ליד המיטה"),
        W("Desk lamp", "Настольная лампа", "מנורת שולחן"),
    )
    val lampIsOn = W("The lamp is on", "Лампа включена", "המנורה דולקת")
    val lampIsOff = W("The lamp is off", "Лампа выключена", "המנורה כבויה")
    val lampOff = W("Turn off", "Выключить", "כיבוי", after = W("Turn on", "Включить", "הדלקה"))
    val lampOn = W("Turn on", "Включить", "הדלקה", after = W("Turn off", "Выключить", "כיבוי"))
    val white = W("White", "Белый", "לבן")
    val colour = W("Colour", "Цвет", "צבע")
    val scenes = W("Scenes", "Сцены", "אווירה")
    val colours = listOf(
        W("Red", "Красный", "אדום"),
        W("Orange", "Оранжевый", "כתום"),
        W("Yellow", "Жёлтый", "צהוב"),
        W("Green", "Зелёный", "ירוק"),
        W("Light blue", "Голубой", "תכלת"),
        W("Blue", "Синий", "כחול"),
        W("Purple", "Фиолетовый", "סגול"),
        W("Pink", "Розовый", "ורוד"),
    )
    val lampScenes = listOf(
        listOf(W("Evening", "Вечер", "ערב"), W("Late evening", "Поздний вечер", "ערב מאוחר")),
        listOf(W("Reading", "Чтение", "קריאה"), W("Reading in bed", "Чтение в кровати", "קריאה במיטה")),
        listOf(W("Film", "Кино", "סרט")),
        listOf(W("Night", "Ночь", "לילה"), W("Night light", "Ночник", "מנורת לילה")),
        listOf(W("Sunrise", "Рассвет", "זריחה")),
    )

    val lines = listOf(listOf("5", "15", "5A", "25"), listOf("M1", "M11", "M2"), listOf("70", "170", "70K", "7"))
    val ends = listOf(W("Harbour", "Порт", "הנמל"), W("Stadium", "Стадион", "האצטדיון"), W("Botanical garden", "Ботанический сад", "הגן הבוטני"))
    val stops = listOf(
        listOf(W("Market", "Рынок", "השוק"), W("Market, north gate", "Рынок, северный вход", "השוק, הכניסה הצפונית")),
        listOf(W("Hospital", "Больница", "בית החולים"), W("Children's hospital", "Детская больница", "בית החולים לילדים")),
        listOf(W("Old bridge", "Старый мост", "הגשר הישן"), W("New bridge", "Новый мост", "הגשר החדש")),
        listOf(W("City hall", "Мэрия", "העירייה"), W("City hall, park side", "Мэрия, со стороны парка", "העירייה, צד הפארק")),
        listOf(W("Library", "Библиотека", "הספרייה")),
        listOf(W("Bakery", "Пекарня", "המאפייה")),
    )
    val wakeMe = W(
        "Tell me when we are there",
        "Предупредить о прибытии",
        "התראה בהגעה",
        like = listOf(W("Wake me here", "Разбудить на этой остановке", "להעיר אותי כאן")),
        after = W("Don't tell me", "Не предупреждать", "ביטול ההתראה"),
    )

    val queue = W("Electronic queue", "Электронная очередь", "תור אלקטרוני")
    val branches = listOf(
        listOf(W("Centre", "Центр", "מרכז"), W("Centre, second hall", "Центр, второй зал", "מרכז, אולם שני")),
        listOf(W("North", "Север", "צפון"), W("North, mall", "Север, торговый центр", "צפון, הקניון")),
        listOf(W("Harbour", "Порт", "הנמל")),
    )
    val services = listOf(
        listOf(W("Passport", "Загранпаспорт", "דרכון"), W("Passport for a child", "Загранпаспорт для ребёнка", "דרכון לילד/ה")),
        listOf(W("Parking permit", "Разрешение на парковку", "תו חניה"), W("Parking permit for guests", "Парковка для гостей", "תו חניה לאורחים")),
        listOf(W("New address", "Новый адрес", "עדכון כתובת")),
        listOf(W("Register a dog", "Регистрация собаки", "רישום כלב")),
    )
    val papers = W("What to bring", "Что взять", "מה להביא")
    val takeNumber = W("Take a number", "Взять талон", "לקיחת מספר", listOf(W("Join the queue", "Встать в очередь", "כניסה לתור")))

    val familyCalendar = W("Family calendar", "Семейный календарь", "יומן משפחתי")
    val family = listOf(
        listOf(W("Mum", "Мама", "אמא"), W("Dad", "Папа", "אבא")),
        listOf(W("Noa", "Ноа", "נועה"), W("Noam", "Ноам", "נועם")),
        listOf(W("Grandma", "Бабушка", "סבתא"), W("Grandpa", "Дедушка", "סבא")),
    )
    val events = listOf(
        listOf(W("Swimming", "Плавание", "שחייה"), W("Swimming competition", "Соревнования по плаванию", "תחרות שחייה")),
        listOf(W("Dentist", "Зубной врач", "רופא שיניים"), W("Dentist, Grandma", "Зубной врач, бабушка", "רופא שיניים, סבתא")),
        listOf(W("Parents' evening", "Родительское собрание", "אסיפת הורים")),
        listOf(W("Shopping", "Покупки", "קניות"), W("Shopping for the party", "Покупки к празднику", "קניות למסיבה")),
        listOf(W("Piano", "Фортепиано", "פסנתר")),
    )
    val going = W("I'm coming", "Я буду", "אני בא/ה", listOf(W("Going", "Приду", "מגיע/ה")))
    val notGoing = W("I can't come", "Я не смогу", "לא אוכל להגיע", listOf(W("Not going", "Не приду", "לא מגיע/ה")))

    val dishes = listOf(
        Dish(
            W("Borscht", "Борщ", "בורשט"),
            listOf(
                W("Beetroot, 2 pcs", "Свёкла, 2 шт.", "סלק, 2 יח'"),
                W("Tomatoes, 3 pcs", "Помидоры, 3 шт.", "עגבניות, 3 יח'"),
                W("Tomato paste, 2 spoons", "Томатная паста, 2 ложки", "רסק עגבניות, 2 כפות"),
                W("Potatoes, 4 pcs", "Картофель, 4 шт.", "תפוחי אדמה, 4 יח'"),
                W("Cabbage, 300 g", "Капуста, 300 г", "כרוב, 300 גרם"),
            ),
            listOf(
                W("Cook the broth on a low flame", "Варить бульон на слабом огне", "לבשל את הציר על אש נמוכה") to 90,
                W("Fry the onion and the carrot", "Обжарить лук и морковь", "לטגן את הבצל והגזר") to 10,
                W("Add the potatoes and cook", "Добавить картофель и варить", "להוסיף תפוחי אדמה ולבשל") to 15,
                W("Add the beetroot and cook", "Добавить свёклу и варить", "להוסיף סלק ולבשל") to 10,
                W("Serve with sour cream", "Подавать со сметаной", "להגיש עם שמנת חמוצה") to 0,
            ),
        ),
        Dish(
            W("Shakshuka", "Шакшука", "שקשוקה"),
            listOf(
                W("Eggs, 4 pcs", "Яйца, 4 шт.", "ביצים, 4 יח'"),
                W("Tomatoes, 6 pcs", "Помидоры, 6 шт.", "עגבניות, 6 יח'"),
                W("Pepper, 2 pcs", "Перец, 2 шт.", "פלפל, 2 יח'"),
                W("Black pepper, 1 pinch", "Чёрный перец, 1 щепотка", "פלפל שחור, קמצוץ 1"),
                W("Onion, 1 pc", "Лук, 1 шт.", "בצל, 1 יח'"),
            ),
            listOf(
                W("Fry the onion", "Обжарить лук", "לטגן את הבצל") to 5,
                W("Fry the onion with the pepper", "Обжарить лук с перцем", "לטגן את הבצל עם הפלפל") to 5,
                W("Add the tomatoes and stew", "Добавить помидоры и тушить", "להוסיף עגבניות ולבשל") to 20,
                W("Break the eggs into the pan", "Разбить яйца в сковороду", "לשבור את הביצים למחבת") to 0,
                W("Cook under the lid", "Готовить под крышкой", "לבשל עם מכסה") to 7,
            ),
        ),
    )
    val minuteLess = W("One minute less", "Минутой меньше", "דקה פחות")
    val minuteMore = W("One minute more", "Минутой больше", "דקה יותר")
    val timer = W(
        "Start timer",
        "Запустить таймер",
        "הפעלת טיימר",
        like = listOf(W("Set a timer", "Поставить таймер", "כיוון טיימר")),
        after = W("Stop timer", "Остановить таймер", "עצירת הטיימר"),
    )

    val sentences = listOf(
        Sentence(
            W("The girl reads a book", "Девочка читает книгу", "הילדה קוראת ספר"),
            right = 5,
            words = listOf("La", "niña", "lee", "un", "libro", "niño", "leen", "una", "libros"),
        ),
        Sentence(
            W("We want two coffees", "Мы хотим два кофе", "אנחנו רוצים שני קפה"),
            right = 3,
            words = listOf("Queremos", "dos", "cafés", "quiero", "café", "doce", "quieren", "té"),
        ),
        Sentence(
            W("The bread is on the table", "Хлеб на столе", "הלחם על השולחן"),
            right = 6,
            words = listOf("El", "pan", "está", "en", "la", "mesa", "es", "mesas", "panes"),
        ),
    )
    val checkAnswer = W("Check", "Проверить", "בדיקה", listOf(W("Check the answer", "Проверить ответ", "בדיקת התשובה")))

    val worlds = listOf(
        W("Ice valley", "Ледяная долина", "עמק הקרח"),
        W("Pirate bay", "Пиратская бухта", "מפרץ הפיראטים"),
        W("Candy town", "Конфетный город", "עיר הממתקים"),
    )
    val gameEvents = listOf(
        W("Daily gift", "Подарок дня", "מתנה יומית"),
        W("Gift for a friend", "Подарок другу", "מתנה לחבר"),
        W("Wheel of luck", "Колесо удачи", "גלגל המזל"),
        W("My team", "Моя команда", "הקבוצה שלי"),
    )

    val myMedicines = W("My prescriptions", "Мои рецепты", "המרשמים שלי")
    val pharmacies = listOf(
        W("Pharmacy at the clinic, Garden St. 8", "Аптека при поликлинике, Садовая, 8", "בית המרקחת במרפאה, רחוב הגן 8"),
        W("Pharmacy at the station", "Аптека у вокзала", "בית המרקחת בתחנה"),
    )
    val medicines = listOf(
        listOf(W("Metformin 500 mg", "Метформин 500 мг", "מטפורמין 500 מ\"ג"), W("Metformin 850 mg", "Метформин 850 мг", "מטפורמין 850 מ\"ג")),
        listOf(W("Omeprazole 20 mg", "Омепразол 20 мг", "אומפרזול 20 מ\"ג"), W("Omeprazole 40 mg", "Омепразол 40 мг", "אומפרזול 40 מ\"ג")),
        listOf(W("Vitamin D, drops", "Витамин D, капли", "ויטמין D, טיפות"), W("Vitamin D, capsules", "Витамин D, капсулы", "ויטמין D, כמוסות")),
        listOf(W("Folic acid", "Фолиевая кислота", "חומצה פולית")),
    )
    val original = W("Original", "Оригинал", "מקורי")
    val copyOf = W("Cheaper copy", "Аналог", "תחליף")
    val toBasket = W(
        "Add",
        "В корзину",
        "הוספה לסל",
        like = listOf(W("Add to basket", "Добавить в корзину", "להוסיף לסל")),
        after = W("Remove", "Убрать", "הסרה מהסל"),
    )

    val myTickets = W("My tickets", "Мои билеты", "הכרטיסים שלי")
    val routes = listOf(
        listOf(W("Haifa – Tel Aviv", "Хайфа – Тель-Авив", "חיפה – תל אביב"), W("Tel Aviv – Haifa", "Тель-Авив – Хайфа", "תל אביב – חיפה")),
        listOf(W("Riga – Valga", "Рига – Валга", "ריגה – ואלגה"), W("Valga – Riga", "Валга – Рига", "ואלגה – ריגה")),
        listOf(W("Kazan – Samara", "Казань – Самара", "קאזאן – סמרה"), W("Samara – Kazan", "Самара – Казань", "סמרה – קאזאן")),
    )
    val showTicket = W("Show ticket", "Показать билет", "הצגת הכרטיס", listOf(W("Open the ticket", "Открыть билет", "פתיחת הכרטיס")))
    val toCalendar = W("Add to calendar", "Добавить в календарь", "הוספה ליומן")
    val otherSeat = W("Change seat", "Другое место", "שינוי מושב", listOf(W("Choose another seat", "Выбрать другое место", "בחירת מושב אחר")))
    val refund = W("Refund", "Сдать билет", "ביטול הכרטיס")

    val memories = listOf(
        W("A year ago", "Год назад", "לפני שנה"),
        W("Summer at the sea", "Лето на море", "קיץ בים"),
        W("Sea and mountains", "Море и горы", "ים והרים"),
        W("Our cat", "Наш кот", "החתול שלנו"),
    )
    val photoDays = listOf(
        25 to W("Friday, 25 December", "Пятница, 25 декабря", "יום שישי, 25 בדצמבר"),
        24 to W("Thursday, 24 December", "Четверг, 24 декабря", "יום חמישי, 24 בדצמבר"),
        20 to W("Sunday, 20 December", "Воскресенье, 20 декабря", "יום ראשון, 20 בדצמבר"),
        12 to W("Saturday, 12 December", "Суббота, 12 декабря", "שבת, 12 בדצמבר"),
        2 to W("Wednesday, 2 December", "Среда, 2 декабря", "יום רביעי, 2 בדצמבר"),
    )

    fun taken(film: Boolean, day: Int, at: String): W = when {
        film -> W("Video, $day Dec, $at", "Видео, $day дек., $at", "סרטון, $day בדצמ', $at")
        else -> W("Photo, $day Dec, $at", "Фото, $day дек., $at", "תמונה, $day בדצמ', $at")
    }

    val wholeDay = W("Select the whole day", "Выбрать весь день", "בחירת כל היום")

    val queueOfSongs = W("Queue", "Очередь", "תור השמעה")
    val songs = listOf(
        listOf("Rain", "Rain (live)", "Rain (piano)"),
        listOf("Дорога домой", "Дорога"),
        listOf("שיר לערב", "שיר לערב קיץ"),
        listOf("Blue Kite", "Blue Kites"),
        listOf("Ten Steps North"),
    )
    val singers = listOf("The Paper Boats", "Соседи сверху", "השכנים מלמטה", "Quiet Fridges")
    val fromQueue = W("Remove from the queue", "Убрать из очереди", "הסרה מהתור")

    val groups = listOf(
        W("Parents, class 4B", "Родители 4Б", "הורי ד'2"),
        W("Neighbours, house 12", "Соседи, дом 12", "שכנים, בניין 12"),
        W("Sunday football", "Футбол по воскресеньям", "כדורגל של יום ראשון"),
    )
    val bodies = listOf(
        "Please don't be late, the bus won't wait",
        "Кто сегодня забирает детей?",
        "מי מביא את הכדור?",
        "Thank you all!!",
        "Я не успеваю, начинайте без меня",
        "אפשר גם מחר בבוקר",
        "Who has the key to the hall? I am standing in front of the door and nobody opens",
        "Фото скину вечером",
    )
    val react = W("Add a reaction", "Добавить реакцию", "הוספת תגובה", listOf(W("React", "Отреагировать", "להגיב באימוג'י")))

    val familyDoctor = W("Family doctor", "Терапевт", "רופאי משפחה")
    val doctors = listOf(
        listOf("Dr. R. Levi", "Dr. D. Levi"),
        listOf("Иванова Е. П.", "Иванова Е. С."),
        listOf("ד\"ר יעל כהן", "ד\"ר יואל כהן"),
        listOf("Dr. Adler"),
    )
    val myDoctor = W(
        "Add to my doctors",
        "Добавить к моим врачам",
        "הוספה לרופאים שלי",
        after = W("Remove from my doctors", "Убрать из моих врачей", "הסרה מהרופאים שלי"),
    )
    val moreTimes = W("More times", "Ещё время", "עוד שעות", listOf(W("Show all times", "Показать всё время", "הצגת כל השעות")))

    val beforeShift = W("Before the shift", "Перед сменой", "לפני המשמרת")
    val checks = listOf(
        listOf(W("Bag", "Сумка", "תיק"), W("Bag, open", "Сумка открытая", "תיק פתוח")),
        listOf(W("Car", "Машина", "רכב"), W("Car from behind", "Машина сзади", "רכב מאחור")),
        listOf(W("Driving licence", "Права", "רישיון נהיגה")),
        listOf(W("Your face", "Ваше лицо", "הפנים שלך")),
    )
    val photoAgain = W("Take again", "Переснять", "צילום מחדש")
    val takePhoto = W("Take a photo", "Сфотографировать", "צילום", listOf(W("Open the camera", "Открыть камеру", "פתיחת המצלמה")), after = photoAgain)
    val areas = listOf(W("Centre", "Центр", "מרכז"), W("North", "Север", "צפון"), W("Harbour", "Порт", "הנמל"))
    val startShift = W(
        "Start the shift",
        "Начать смену",
        "תחילת משמרת",
        like = listOf(W("Begin work", "Приступить к работе", "להתחיל לעבוד")),
        after = W("End the shift", "Закончить смену", "סיום המשמרת"),
    )
    val notDone = W("Not done yet", "Ещё не сделано", "עוד לא בוצע")

    val departments = listOf(
        W("Dairy", "Молочное", "חלב"),
        W("Bread", "Хлеб", "לחם"),
        W("Drinks", "Напитки", "שתייה"),
        W("Frozen", "Заморозка", "קפואים"),
    )
    val stock = W("Evening count", "Вечерний пересчёт", "ספירת ערב")
    val goods = listOf(
        listOf(W("Milk 1%", "Молоко 1%", "חלב 1%"), W("Milk 3%", "Молоко 3%", "חלב 3%")),
        listOf(W("Cottage cheese 5%", "Творог 5%", "קוטג' 5%"), W("Cottage cheese 9%", "Творог 9%", "קוטג' 9%")),
        listOf(W("Yoghurt", "Йогурт", "יוגורט"), W("Yoghurt, vanilla", "Йогурт ванильный", "יוגורט וניל")),
        listOf(W("Butter", "Масло", "חמאה"), W("Butter, unsalted", "Масло несолёное", "חמאה ללא מלח")),
        listOf(W("Eggs, 12 pcs", "Яйца, 12 шт.", "ביצים, 12 יח'")),
    )
    val badGoods = W("Write off", "Списать", "רישום פחת")

    val meters = W("Meter readings", "Показания счётчиков", "קריאת מונים")
    val meterNames = listOf(
        W("Cold water, kitchen", "Холодная вода, кухня", "מים קרים, מטבח"),
        W("Hot water, kitchen", "Горячая вода, кухня", "מים חמים, מטבח"),
        W("Cold water, bathroom", "Холодная вода, ванная", "מים קרים, אמבטיה"),
        W("Hot water, bathroom", "Горячая вода, ванная", "מים חמים, אמבטיה"),
        W("Electricity, day", "Электричество, день", "חשמל, יום"),
        W("Electricity, night", "Электричество, ночь", "חשמל, לילה"),
    )
    val newReading = W("New reading", "Новые показания", "קריאה חדשה")
    val readingPhoto = W("Photo", "Фото", "תמונה")

    val doors = W("My doors", "Мои двери", "הדלתות שלי")
    val doorNames = listOf(
        listOf(W("Main entrance", "Главный вход", "כניסה ראשית"), W("Main entrance, inner door", "Главный вход, вторая дверь", "כניסה ראשית, דלת פנימית")),
        listOf(W("Car gate", "Ворота", "שער לרכב"), W("Garden gate", "Калитка", "שער הגינה")),
        listOf(W("Rubbish room", "Мусорная комната", "חדר אשפה")),
    )
    val whoCame = W("Who came in", "Кто заходил", "מי נכנס")
    val openDoor = W("Open", "Открыть", "פתיחה", listOf(W("Unlock", "Отпереть", "שחרור הנעילה")))

    val vacuum = W("Robot vacuum", "Робот-пылесос", "שואב רובוטי")
    val rooms = listOf(
        listOf(W("Kitchen", "Кухня", "מטבח"), W("Kitchen, under the table", "Кухня, под столом", "מטבח, מתחת לשולחן")),
        listOf(W("Bedroom", "Спальня", "חדר שינה"), W("Children's bedroom", "Детская спальня", "חדר שינה של הילדים")),
        listOf(W("Hall", "Коридор", "מסדרון"), W("Living room", "Гостиная", "סלון")),
    )
    private val low = W("Low", "Низкий", "נמוכה")
    private val medium = W("Medium", "Средний", "בינונית")
    private val high = W("High", "Высокий", "גבוהה")
    val scales = listOf(
        W("Suction", "Уровень всасывания", "עוצמת שאיבה") to listOf(low, medium, high),
        W("Water", "Уровень воды", "רמת מים") to listOf(W("None", "Без воды", "ללא"), low, medium, high),
    )
    val cleanUp = W("Clean up", "Начать уборку", "התחלת ניקוי", listOf(W("Start cleaning", "Убраться", "להתחיל לנקות")), after = W("Pause", "Пауза", "השהיה"))

    val foodDiary = W("Food diary", "Дневник питания", "יומן אכילה")
    val foods = listOf(
        listOf(W("Coffee", "Кофе", "קפה"), W("Coffee with milk", "Кофе с молоком", "קפה עם חלב")),
        listOf(W("Bread", "Хлеб", "לחם"), W("Bread with cheese", "Хлеб с сыром", "לחם עם גבינה")),
        listOf(W("Apple", "Яблоко", "תפוח"), W("Apple pie", "Яблочный пирог", "עוגת תפוחים")),
        listOf(W("Soup", "Суп", "מרק")),
    )
    val meals = listOf(
        W("Breakfast", "Завтрак", "ארוחת בוקר"),
        W("Lunch", "Обед", "ארוחת צהריים"),
        W("Dinner", "Ужин", "ארוחת ערב"),
        W("Snacks", "Перекусы", "נשנושים"),
    )
    val addFood = W("Add food", "Добавить еду", "הוספת מאכל", listOf(W("Write down food", "Записать еду", "רישום מאכל")))
    val removeFood = W("Remove", "Убрать", "הסרה")

    val babyLog = W("Baby diary", "Дневник малыша", "יומן תינוק")
    val babies = listOf(W("Mia, 4 months", "Мия, 4 месяца", "מיה, 4 חודשים"), W("Ben, 2 months", "Бен, 2 месяца", "בן, 2 חודשים"))
    val babyTiles = listOf(
        W("Left breast", "Левая грудь", "הנקה, צד שמאל"),
        W("Right breast", "Правая грудь", "הנקה, צד ימין"),
        W("Bottle", "Бутылочка", "בקבוק"),
        W("Wet nappy", "Мокрый подгузник", "חיתול רטוב"),
        W("Dirty nappy", "Грязный подгузник", "חיתול מלוכלך"),
        W("Vitamin D", "Витамин D", "ויטמין D"),
    )
    val fellAsleep = W(
        "Start sleep",
        "Начать сон",
        "תחילת שינה",
        like = listOf(W("Fell asleep", "Засыпание", "נרדם/ה")),
        after = W("End sleep", "Закончить сон", "סיום שינה"),
    )
    val note = W("Note", "Заметка", "הערה", listOf(W("Add a note", "Добавить заметку", "הוספת הערה")))

    val screenTime = W("Screen time", "Экранное время", "זמן מסך")
    val children = listOf(listOf("Noa", "Noam"), listOf("Миша", "Маша"), listOf("עידו", "עידן"))
    val lockPhone = W(
        "Lock now",
        "Заблокировать",
        "נעילה עכשיו",
        like = listOf(W("Lock the phone", "Блокировка телефона", "נעילת הטלפון")),
        after = W("Unlock", "Разблокировать", "ביטול הנעילה"),
    )
    val apps = listOf(
        listOf("Video", "Video Kids"),
        listOf("Block World", "Block World 2"),
        listOf("Messenger", "Messenger Lite"),
        listOf("Browser"),
        listOf("Chess"),
    )
    val quarterMore = W("+15 min", "+15 мин", "+15 דק'")
    val blockApp = W("Block", "Запретить", "חסימה", after = W("Allow", "Разрешить", "ביטול החסימה"))

    val phrases = listOf(
        "Dov'è la stazione?" to "Where is the station?",
        "Dov'è la stazione degli autobus?" to "Where is the bus station?",
        "Un caffè, per favore" to "A coffee, please",
        "Due caffè, per favore" to "Two coffees, please",
        "Quanto costa?" to "How much is it?",
        "Quanto costa questo?" to "How much is this?",
        "Buona giornata" to "Have a nice day",
    )
    val copyText = W("Copy", "Скопировать", "העתקה")

    val network = W("Internet", "Интернет", "אינטרנט")
    val networks = listOf(
        listOf("Home", "Home 5G", "Home_guest"),
        listOf("Cafe Luna", "Cafe Luna free"),
        listOf("NET-4F2A", "NET-4F2B"),
        listOf("Соседи"),
        listOf("AndroidAP_7719"),
        listOf("ספרייה"),
    )

    val messengers = listOf("Messages", "Chats", "Mail")
    val targets = listOf(
        listOf(W("Mail", "Почта", "דוא\"ל"), W("Work mail", "Рабочая почта", "דוא\"ל עבודה")),
        listOf(W("Messages", "Сообщения", "הודעות")),
        listOf(W("Notes", "Заметки", "פתקים"), W("Shared notes", "Общие заметки", "פתקים משותפים")),
        listOf(W("Print", "Печать", "הדפסה")),
        listOf(W("Files", "Файлы", "קבצים")),
        listOf(W("Family album", "Семейный альбом", "אלבום משפחתי")),
    )

    val remote = W("Remote", "Пульт", "שלט")
    val televisions = listOf(
        W("TV in the living room", "Телевизор в гостиной", "הטלוויזיה בסלון"),
        W("TV in the kitchen", "Телевизор на кухне", "הטלוויזיה במטבח"),
    )
    val tvApps = listOf(
        listOf(W("Films", "Фильмы", "סרטים"), W("Films for children", "Фильмы для детей", "סרטים לילדים")),
        listOf(W("News", "Новости", "חדשות")),
        listOf(W("Sport", "Спорт", "ספורט"), W("Sport 2", "Спорт 2", "ספורט 2")),
        listOf(W("Music", "Музыка", "מוזיקה")),
        listOf(W("My recordings", "Мои записи", "ההקלטות שלי")),
    )
    val sleepTimer = W("Sleep timer", "Таймер сна", "טיימר שינה")
    val volume = W("Volume", "Громкость", "עוצמה")
    val channel = W("Channel", "Канал", "ערוץ")
}
