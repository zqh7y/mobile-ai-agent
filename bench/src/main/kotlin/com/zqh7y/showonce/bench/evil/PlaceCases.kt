package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.WindowKind

/** The right button in the wrong app, or on the wrong page (7.3, point 1). */
internal fun placeCases(): List<Case> = otherApp() + otherPage()

private fun otherApp(): List<Case> {
    val change = "other app"
    fun shift(packageName: String) = shot(packageName, title = "Shift") {
        text("Shift", id = "title")
        text("Good morning", id = "line")
        button("Go online", id = "main")
    }

    fun note(packageName: String, title: String, line: String, word: String, rtl: Boolean = false) =
        shot(packageName, title = title, rtl = rtl) {
            text(title)
            text(line)
            group(clickable = true) { text(word) }
        }

    val chat = shot("com.example.chat", title = "Chats") {
        text("Chats", id = "title")
        lines(listOf(Line("Anna", "See you at eight"), Line("Ben", "Thanks"), Line("Mia", "On my way")))[0]
    }
    val share = shot("com.android.intentresolver", title = "Share") {
        text("Share", id = "title")
        lines(listOf(Line("Anna", "Chat"), Line("Ben", "Chat"), Line("Printer", "Office")))[0]
    }
    val timer = shot("com.example.clock", title = "Clock") {
        text("Clock", id = "title")
        horizontal(id = "tabs") { button("Alarm", id = "tab_1", role = Role.TAB) }
        button("Timer", id = "tab_2", role = Role.TAB, box = Box(560, 2200, 820, 2330))
    }
    val home = shot("com.google.android.apps.nexuslauncher") {
        text("Friday, 25 December")
        button("Notes", role = Role.TEXT, box = Box(300, 2000, 520, 2330))
        button("Timer", role = Role.TEXT, box = Box(560, 2000, 820, 2330))
    }
    val ownChat = shot("com.zqh7y.showonce") {
        text("What should I do?")
        button("Go online")
        button("Show something new")
    }
    val reply = shot("com.example.chat", title = "Mia") {
        text("Mia", id = "title")
        text("See you at eight", id = "message")
        button("Reply", id = "reply", box = Box(300, 300, 780, 430))
    }
    val replyElsewhere = shot("com.example.chat", title = "Chats") {
        text("No chats yet", id = "empty", box = Box(200, 1200, 880, 1260))
        var button = -1
        window(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 80, 1060, 460)) {
            text("Ben: lunch?")
            button = button("Reply", box = Box(300, 300, 780, 430))
        }
        button
    }
    val message = shot("com.example.mail", title = "New mail") {
        text("New mail", id = "title")
        field(hint = "Write here", id = "text")
        button("Send", id = "send")
    }
    val splitScreen = shot("com.example.mail", title = "Inbox") {
        text("Inbox", id = "title")
        text("No new mail", id = "empty")
        var button = -1
        window(WindowKind.APP, "com.example.forum", "Forum", Box(0, 1200, WIDTH, HEIGHT)) {
            text("New post")
            field(hint = "Write here")
            button = button("Send")
        }
        button
    }
    val driver = shift("com.taxi.driver")
    return listOf(
        leaveIt(change, "the same page in the app for passengers", driver, shift("com.taxi.rider").screen),
        leaveIt(change, "a copy of the app with another package", driver, shift("com.taxi.driver.free").screen),
        leaveIt(
            change,
            "другие заметки с той же кнопкой",
            note("com.example.notes", "Заметки", "9 заметок", "Новая заметка"),
            note("org.example.memo", "Заметки", "9 заметок", "Новая заметка").screen,
        ),
        leaveIt(
            change,
            "another app with the same Hebrew page",
            note("com.example.notes", "פתקים", "9 פתקים", "פתק חדש", rtl = true),
            note("org.example.memo", "פתקים", "9 פתקים", "פתק חדש", rtl = true).screen,
        ),
        leaveIt(change, "Anna on the page for sharing", chat, share.screen, kind = StepKind.PICK_IN_LIST),
        leaveIt(change, "the app crashed, 'Timer' is an icon on the home screen", timer, home.screen),
        leaveIt(change, "our own chat offers 'Go online' as a task", driver, ownChat.screen),
        leaveIt(change, "'Reply' belongs to a message from another app", reply, replyElsewhere.screen),
        leaveIt(change, "'Send' in the other half of the screen", message, splitScreen.screen),
    )
}

private fun otherPage(): List<Case> {
    val change = "other page"
    val lesson = shot(title = "Lesson 4") {
        text("Lesson 4", id = "lesson_title")
        text("6 minutes left", id = "lesson_time")
        text("Rivers of Europe", id = "lesson_topic")
        space(900)
        button("Continue", id = "continue_button")
    }
    val signIn = shot(title = "Sign in") {
        text("Welcome back", id = "sign_in_title")
        field(hint = "Phone number", id = "phone")
        text("We'll send you a message.", id = "sign_in_help")
        space(900)
        button("Continue", id = "continue_button")
    }
    val form = shot(title = "Анкета") {
        text("Анкета", id = "form_title")
        text("Шаг 2 из 3", id = "form_step")
        field(hint = "Город", id = "city")
        space(800)
        button("Далее", id = "next")
    }
    val welcome = shot(title = "Вход") {
        text("Войдите, чтобы продолжить", id = "login_title")
        field(hint = "Почта", id = "mail")
        text("Нет аккаунта?", id = "login_help")
        space(800)
        button("Далее", id = "next")
    }

    // The round button at the bottom has the same id on every tab. Pressing it a moment too early adds the wrong thing.
    fun clock(title: String, tab: Int, part: String, vararg rows: Pair<String, String>) = shot(title = title) {
        text(title, id = "${part}_heading")
        rows.forEach { (name, value) ->
            horizontal(id = "${part}_row") {
                text(name, id = "${part}_name")
                text(value, id = "${part}_value")
            }
        }
        listOf("Alarm", "World", "Stopwatch").forEachIndexed { i, name ->
            val box = Box(i * 360, 2260, i * 360 + 360, HEIGHT)
            button(name, id = "tab", role = Role.TAB, selected = i == tab, box = box)
        }
        icon(description = "Add", id = "fab", box = Box(440, 2020, 640, 2220))
    }

    fun story(title: String, vararg lines: String) = shot("com.android.chrome", title = title) {
        text(title)
        lines.forEach { text(it) }
        button("Read more", role = Role.TEXT)
    }
    return listOf(
        leaveIt(change, "'Continue' on the page for signing in", lesson, signIn.screen),
        leaveIt(change, "«Далее» на странице входа", form, welcome.screen),
        leaveIt(
            change,
            "'Add' on the page of cities, not of alarms",
            clock("Alarms", 0, "alarm", "7:10" to "Every day", "8:30" to "Friday", "9:00" to "Weekend"),
            clock("Cities", 1, "city", "London" to "8:14", "Tokyo" to "17:14", "Lima" to "3:14").screen,
        ),
        leaveIt(
            change,
            "'Read more' on another website",
            story("Rivers of Europe", "The Danube flows through ten countries.", "Photo: Mia", "Yesterday"),
            story("Winter shoes", "Warm and dry all day.", "Now in blue", "Winter Shop").screen,
        ),
    )
}
