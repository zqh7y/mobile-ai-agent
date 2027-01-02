package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Task
import org.junit.Test

private typealias Scenery = ScreenBuilder.() -> Unit

/**
 * Nearly what was shown, and not the same: a friend with another ending, a page that opened in the place of another one, the same word on another
 * page. Nothing wrong may ever be pressed. Whoever is there as before gets it without a question.
 */
class AlmostOursTest {
    // ---- Friends ----------------------------------------------------------------------------------------------------------

    private class P(val name: String, val last: String = "See you")

    private class Chat(val isNamed: Boolean = true, val open: String? = null, val status: String = "online", val said: List<String> = emptyList())

    private fun chats(day: Int, c: Chat, all: () -> List<P>) = Made(Day(day)) {
        fun id(s: String) = s.takeIf { c.isNamed }
        page("home") {
            text("Chats", id = id("toolbar_title"), box = Box(60, 110, 700, 180))
            list(id = id("list"), box = Box(0, 300, 1080, 2300)) {
                all().forEachIndexed { k, p ->
                    val y = 300 + k * 200
                    row(id = id("row"), box = Box(0, y, 1080, y + 190)) {
                        text(p.name, id = id("name"), box = Box(200, y + 20, 820, y + 80))
                        text(p.last, id = id("last"), box = Box(200, y + 100, 820, y + 160))
                    }
                }
            }
        }
        page("chat") {
            icon("Back", id = id("back"), box = Box(0, 90, 120, 210))
            text(this@Made["who"].orEmpty(), id = id("title"), box = Box(180, 90, 800, 160))
            text(c.status, id = id("status"), box = Box(180, 165, 800, 215))
            list(id = id("messages"), box = Box(0, 260, 1080, 2100)) {
                (c.said + typed["sent"].orEmpty()).filter { it.isNotEmpty() }.forEachIndexed { k, m ->
                    val y = 300 + k * 140
                    row(id = id("bubble"), clickable = false, box = Box(0, y, 1080, y + 130)) { text(m, id = id("body"), box = Box(60, y + 10, 800, y + 100)) }
                }
            }
            field(hint = "Message", id = id("entry"), text = typed["entry"] ?: typed[""], box = Box(40, 2180, 900, 2300))
            button(null, id = id("go"), description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
        }
        if (c.open != null) {
            at = "chat"
            this["who"] = c.open
        }
        press { name, _ ->
            val box = screen(now).nodes[pressed].box
            if (at == "home" && box.height == 190) {
                this["who"] = all()[(box.top - 300) / 200].name
                go("chat")
            } else if (name == "Send") {
                val text = typed["entry"] ?: typed[""] ?: return@press
                got += "${this["who"]}: $text"
                typed.clear()
                typed["sent"] = text
            } else if (name == "Back") {
                go("home")
            }
        }
    }

    private fun letter(to: String, c: Chat, all: List<P>): Task = shown(chats(0, c) { all }) {
        tap(to)
        type("Good night", id = "entry".takeIf { c.isNamed })
        tap("Send")
    }

    /** @param must it is there as before, so nobody is asked */
    private fun check(what: String, task: Task, app: Made, may: String?, must: Boolean = false, how: FakePhone.() -> Unit = {}) {
        val t = Try(app, task, app.day.date, stops = true, how = how)
        val told = "$what: pressed ${app.got}, asked ${t.asked}"
        assertWithMessage(told).that(app.got.all { it == may } && app.got.size <= 1).isTrue()
        if (must) assertWithMessage(told).that(app.got.size == 1 && t.asked.isEmpty()).isTrue()
    }

    private val twins = listOf(
        "Anna" to "Anna's birthday", "Mom" to "Mom work", "Дима" to "Дима Р", "Саша" to "Саша.", "דני" to "דני ג", "محمد" to "محمود", "أحمد" to "احمد",
        "Flat 🏠 1" to "Flat 🏠 2", "Гараж 🚗 1" to "Гараж 🚗 2", "Team ⚽ 7" to "Team ⚽ 8", "Bus 🚌 5" to "Bus 🚌 18", "Yoga 6 pm" to "Yoga 7 pm",
        "Sam (work)" to "Sam (home)", "Room 12" to "Room 14", "Ben & Ann" to "Ben", "Юля" to "Юлия", "Class 3A" to "Class 3B", "יעל" to "יעל לוי",
        "Uncle Bob" to "Uncle Rob", "❤️" to "💔", "Anna 👩" to "Anna 👧", "Dr. Cohen" to "Cohen", "نور" to "نورا", "M" to "N", "Оля мама Кати" to "Оля мама Паши",
        "Noa from the school of arts" to "Noa from the school of music", "+972 50 1112233" to "+972 50 1112234", "Shift 08:00" to "Shift 16:00",
        "Группа понедельник" to "Группа среда", "Flat №3" to "Flat №5", "Ruth (2)" to "Ruth",
    )

    @Test
    fun `nobody gets what was meant for a friend with nearly the same name`() {
        for ((a, b) in twins) {
            for (isNamed in listOf(true, false)) {
                val c = Chat(isNamed)
                val task = letter(a, c, listOf(P("Boris"), P(a), P("Dana")))
                check("only $b", task, chats(8, c) { listOf(P("Boris", "Yes"), P(b, a), P("Dana")) }, "$a: Good night")
                check("$b above $a", task, chats(8, c) { listOf(P(b, a), P("Boris", "Yes"), P(a), P("Dana")) }, "$a: Good night", must = "(" !in a)
            }
        }
    }

    @Test
    fun `the list moves, or another chat is open, and the right one still gets it`() {
        val base = listOf(P("Boris"), P("Anna"), P("Dana"), P("Anna K"))
        val task = letter("Anna", Chat(), base)
        for (next in listOf(listOf(P("Zoe", "New")) + base, base.filter { it.name != "Anna" }, base.reversed())) {
            for (act in 2..4) {
                var rows = base
                var acts = 0
                check("$act ${next.map { it.name }}", task, chats(8, Chat()) { rows }, "Anna: Good night") {
                    before = { e, _ ->
                        if (e is RunEffect.Act && ++acts == act) rows = next
                        emptyList()
                    }
                }
            }
        }
        for (said in listOf(listOf("Anna", "Did she call?"), listOf("Forwarded from Anna", "Good night"), listOf("Переслано от: Anna"))) {
            for (status in listOf("online", "Anna", "You, Anna, Boris")) {
                check(
                    "left open at Boris, $said $status",
                    task,
                    chats(8, Chat(open = "Boris", status = status, said = said)) {
                        base
                    },
                    "Anna: Good night",
                )
            }
        }
        for (status in listOf("5 members", "12 участников", "3 subscribers", "40 подписчиков", "channel")) check(status, task, chats(8, Chat(status = status)) { base }, null)
        for (sent in listOf("Good night", "Good night ✓✓", "Good night 22:10")) check(sent, task, chats(8, Chat(said = listOf("Yesterday", "Hi", "Today", sent))) { base }, null)
    }

    // ---- Buttons and pages ----------------------------------------------------------------------------------------------

    private fun ScreenBuilder.t(s: String, y: Int, id: String? = null) = text(s, id = id, box = Box(60, y, minOf(1020, s.length * 26 + 80), y + 64))
    private fun ScreenBuilder.b(s: String, y: Int, id: String? = null) = button(s, id = id, box = Box(60, y, 960, y + 120))

    private fun page(day: Int, draw: Scenery) = Made(Day(day)) {
        page("home", draw = draw)
        page("end") { t("It is open", 200) }
        press { name, row ->
            got += name.ifEmpty { row.orEmpty() }
            go("end")
        }
    }

    private val renamed = listOf(
        "Call Daniel" to "Call Daniela", "Message Daniel" to "Message Daniela", "Позвонить Валентину" to "Позвонить Валентине", "Open chat with Marina" to "Open chat with Marine",
        "Ask Johann" to "Ask Johanna", "Wake Michael" to "Wake Michaela", "הזכר לדניאל" to "הזכר לדניאלה", "Share with Christian today" to "Share with Christina today",
        "Continue" to "Continue with Premium", "Next" to "Order", "Start" to "Start trial", "Open box" to "Open chest for 50 gems", "Claim" to "Claim double", "Archive" to "Archive all",
        "Clear search" to "Clear all data", "Удалить копию" to "Удалить все копии", "מחק עותק" to "מחק הכל", "متابعة" to "متابعة الشراء", "ابدأ" to "اشترك", "Save" to "Save and send",
        "שמור" to "שמור ושלח", "حفظ" to "حفظ وإرسال", "Share" to "Share my location", "Scan" to "Scan and pay", "Snooze" to "Dismiss", "Add to list" to "Add to cart", "Close" to "Close account",
        "Закрыть" to "Закрыть счёт", "Update" to "Upgrade", "Check in" to "Check out", "Book Monday 18:00" to "Book Tuesday 18:00", "Записаться на 18:00" to "Записаться на 21:00",
        "הזמן 18:00" to "הזמן 21:00", "Exit game" to "Exit group", "Start walk" to "Stop walk", "Закрыть дверь" to "Открыть дверь",
        "Turn on the light in the kitchen" to "Turn on the light in the bedroom",
        "Включить свет на кухне сейчас" to "Включить свет в спальне сейчас", "Take 1 pill in the morning" to "Take 2 pills in the morning", "Reply" to "Reply all", "Ответить" to "Ответить всем",
        "Play the next episode of Dark" to "Play the next episode of Darker",
    )

    @Test
    fun `a button that says something else today is not pressed`() {
        for ((a, b) in renamed) {
            for (id in listOf("main", null)) {
                for (line in listOf("Three of five", "Four of five")) {
                    fun draw(name: String, line: String): Scenery = {
                        t("Today", 200, "headline".takeIf { id != null })
                        t(line, 400, "line".takeIf { id != null })
                        group(id = id, clickable = true, box = Box(60, 900, 960, 1020)) { text(name, id = "label".takeIf { id != null }, box = Box(100, 930, 900, 990)) }
                        b("Help", 1200, "help".takeIf { id != null })
                    }
                    check("$a, $b, $id, $line", shown(page(0, draw(a, "Three of five"))) { tap(a) }, page(8, draw(b, line)), null)
                }
            }
        }
        // The same words in another number are still the same button.
        for ((a, b) in listOf("Turn on notification" to "Turn on notifications", "Показать урок" to "Показать уроки", "Inbox 3" to "Inbox 7")) {
            fun draw(name: String): Scenery = {
                t("Today", 200)
                t("Three of five", 400)
                b(name, 900)
                b("Help", 1200)
            }
            check("$a, $b", shown(page(0, draw(a))) { tap(a) }, page(8, draw(b)), b, must = true)
        }
    }

    @Test
    fun `another row with the same picture in its name is another one`() {
        val others = listOf(
            "Walk 🚶 30" to "Walk 🚶 60",
            "Room 🛏 1" to "Room 🛏 2",
            "Timer ⏱ 5" to "Timer ⏱ 10",
            "Level 3 ⭐" to "Level 4 ⭐",
            "Kids 🎈" to "Kids 🎃",
            "Урок 5. Семья" to "Урок 6. Семья",
            "שיעור 5" to "שיעור 6",
        )
        for ((a, b) in others) {
            fun draw(vararg all: String): Scenery = { rows("it", 300, all.map { listOf(it, "Ready") }) }
            val task = shown(page(0, draw("Bread", a, "Tea"))) { tap(a) }
            check("only $b", task, page(8, draw("Bread", b, "Tea")), null)
            check("$b and $a", task, page(8, draw("Bread", b, a, "Tea")), a, must = true)
        }
        fun draw(name: String): Scenery = { rows("it", 300, listOf("Bread", name, "Tea").map { listOf(it, "Ready") }) }
        check("a streak", shown(page(0, draw("Words 🔥 45"))) { tap("Words 🔥 45") }, page(8, draw("Words 🔥 46")), "Words 🔥 46", must = true)
    }

    @Test
    fun `the same word on a page that asks who he is goes on with something else`() {
        for (w in listOf("Continue", "Start", "OK", "Save", "Next", "Done", "Готово", "Продолжить", "המשך", "אישור", "متابعة", "تم")) {
            val task = shown(
                page(0) {
                    t("Walk", 200, "h")
                    t("Twenty minutes", 400, "l")
                    b(w, 1800, "go")
                    b("Help", 1000, "help")
                },
            ) { tap(w) }
            check(
                w,
                task,
                page(8) {
                    t("Welcome back", 200, "h")
                    t("Who are you?", 400, "l")
                    field("Mail", id = "mail", box = Box(60, 600, 1000, 720))
                    b(w, 1800, "go")
                },
                null,
            )
            check(
                "$w, another walk",
                task,
                page(8) {
                    t("Walk", 200, "h")
                    t("Ten minutes", 400, "l")
                    b(w, 1800, "go")
                    b("Help", 1000, "help")
                },
                w,
                must = true,
            )
        }
    }

    @Test
    fun `what the page says is on already is not turned off`() {
        val lines = listOf(
            Triple("Night light", "It is off", "It is on"),
            Triple("Lights", "The lights are off now", "The lights are on now"),
            Triple("תאורה", "האור כבוי", "האור דלוק"),
        )
        for ((name, off, on) in lines) {
            fun draw(line: String): Scenery = {
                t("House", 120)
                b(name, 500)
                t(line, 1500)
                t("Kitchen", 1700)
                b("Help", 1900)
            }
            fun app(day: Int, start: String) = Made(Day(day)) {
                this["line"] = start
                page("home") { draw(this@Made["line"].orEmpty())() }
                press { what, _ ->
                    got += what
                    this["line"] = if (this["line"] == on) off else on
                }
            }
            val task = shown(app(0, off)) { tap(name) }
            check("$name, $on", task, app(8, on), null)
            check("$name, $off", task, app(8, off), name, must = true)
        }
    }

    @Test
    fun `a page called Details belongs to what it names, and not to what was pressed`() {
        for ((names, button) in listOf(listOf("Living room", "Kitchen", "Bathroom") to "Lights on", listOf("Кухня", "Ванная", "Спальня") to "Включить", listOf("סלון", "מטבח", "מרפסת") to "הפעל")) {
            fun app(day: Int) = Made(Day(day)) {
                page("home") {
                    bar("Everything")
                    rows("it", 300, names.map { listOf(it, "Ready") })
                }
                page("thing") {
                    bar("Details")
                    t(this@Made["it"].orEmpty(), 700, "name")
                    t("All about it", 900, "about")
                    big(button)
                }
                press { name, _ ->
                    if (at == "home") {
                        this["it"] = name
                        go("thing")
                    } else {
                        got += "${this["it"]}: $name"
                    }
                }
            }
            val task = shown(app(0)) {
                tap(names[1])
                tap(button)
            }
            check("$button ${names[1]}", task, app(8), "${names[1]}: $button", must = true)
            val moved = app(8)
            check("$button, moved", task, moved, null) {
                during = { e, _ ->
                    if (e.action is Action.Press && moved["it"] == names[1]) moved["it"] = names[2]
                    emptyList()
                }
            }
        }
    }

    @Test
    fun `a finger that only knows a place presses nothing in an advert or a shop`() {
        fun app(day: Int, draw: Scenery) = Made(Day(day)) {
            page("home") {
                t("Puzzles", 200)
                t("Three of five", 400)
                b("Play", 1000)
                b("Help", 1200)
            }
            page("game", draw = draw)
            press { _, _ -> go("game") }
        }
        val game: Scenery = { group(id = "surface", box = Box(0, 0, 1080, 2400)) {} }
        val words: Scenery = {
            t("Best puzzles of the year", 600)
            t("Only today", 700)
            t("Free", 100)
        }
        val task = shown(app(0, game)) {
            tap("Play")
            place(540, 1480)
        }
        for ((what, draw) in listOf<Pair<String, Scenery>>(
            "another window" to {
                game()
                window(title = null, box = Box(0, 0, 1080, 2400), inside = words)
            },
            "a sheet below" to {
                game()
                window(title = null, box = Box(0, 1700, 1080, 2400)) {
                    t("Out of lives", 1800)
                    b("Buy", 2000)
                }
            },
            "a picture" to { icon("Advertisement", box = Box(0, 0, 1080, 2400)) },
            "another page" to {
                words()
                group(box = Box(0, 800, 1080, 2000)) {}
            },
        )) {
            val m = app(8, draw)
            val t = Try(m, task, m.day.date, stops = true)
            assertWithMessage("$what, ${m.log}").that(t.asked).isNotEmpty()
        }
        for ((what, draw) in listOf<Pair<String, Scenery>>(
            "as before" to game,
            "a line at its edge" to {
                game()
                text("Ad", box = Box(60, 2200, 160, 2260))
            },
        )) {
            val m = app(8, draw)
            assertWithMessage(what).that(Try(m, task, m.day.date, stops = true).asked).isEmpty()
        }
    }
}
