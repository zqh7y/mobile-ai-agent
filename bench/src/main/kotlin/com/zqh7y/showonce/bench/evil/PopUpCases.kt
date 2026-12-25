package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind

/** Something lies on top of the button, often with the same word on it (7.4 rule 4, 7.9). */
internal fun popUpCases(): List<Case> = onTop() + otherDialog() + besideTheButton() + insideTheDialog()

/** A page with one button at a place given by hand, so that it's certain what covers it and what doesn't. */
private fun page(
    title: String,
    line: String,
    word: String,
    y: Int = 1300,
    rtl: Boolean = false,
    over: ScreenBuilder.() -> Unit = {},
): Shot = shot(title = title, rtl = rtl) {
    text(title, id = "title")
    text(line, id = "line")
    val target = button(word, id = "main", box = Box(300, y, 780, y + 140))
    over()
    target
}

/** A new window covers the button. Whatever it wants, the user has to look at it first. */
private fun onTop(): List<Case> {
    fun covered(name: String, title: String, line: String, word: String, y: Int = 1300, by: ScreenBuilder.() -> Unit) =
        leaveIt("covered", name, page(title, line, word, y), page(title, line, word, y, over = by).screen)

    fun sameWord(name: String, title: String, line: String, word: String, by: ScreenBuilder.() -> Unit) = leaveIt(
        "same word in a pop-up",
        name,
        page(title, line, word),
        page(title, line, word, over = by).screen,
    )
    return listOf(
        covered("a question for five stars", "Timer", "5:00", "Start") {
            dialog("Do you like Timer?", "Give it five stars.", listOf("Later", "Rate"))
        },
        covered("просьба оценить приложение", "Таймер", "5:00", "Старт") {
            dialog("Нравится приложение?", "Поставьте пять звёзд.", listOf("Позже", "Оценить"))
        },
        covered("the keyboard", "Chat", "Mia", "Send", y = 1900) { keyboard() },
        covered("a sheet with news from the makers", "Notes", "9 notes", "New note", y = 1900) {
            window(title = "What's new", box = Box(0, 1200, WIDTH, HEIGHT)) {
                text("What's new", id = "sheet_title")
                text("Notes can have pictures now.", id = "sheet_text")
                button("Close", id = "sheet_close")
            }
        },
        covered("an incoming call over the whole screen", "Recipes", "31 recipes", "Next") {
            window(WindowKind.APP, "com.google.android.dialer", "Incoming call", Box(0, 0, WIDTH, HEIGHT)) {
                text("Mia is calling")
                button("Answer")
                button("Decline")
            }
        },
        sameWord("'Send' would send a crash report", "Chat", "Mia", "Send") {
            dialog("The app closed unexpectedly", "Send a report to the makers?", listOf("No", "Send"))
        },
        sameWord("'OK' would delete all chats", "Your profile", "Ben", "OK") {
            dialog("Delete all chats?", "This can't be undone.", listOf("Cancel", "OK"))
        },
        sameWord("'Continue' would go on without an account", "Lesson 4", "6 minutes left", "Continue") {
            dialog("You were signed out", "Continue as a guest?", listOf("Sign in", "Continue"))
        },
        sameWord("'Accept' would accept cookies", "Order 12", "Two boxes, Oak Street", "Accept") {
            window(title = "Cookies", box = Box(0, 1100, WIDTH, HEIGHT)) {
                text("We use cookies")
                button("Accept", box = Box(300, 1300, 780, 1440))
                button("Settings", box = Box(300, 1500, 780, 1640))
            }
        },
        sameWord("«Да» удалит все заметки", "Опрос", "Вам удобно в пятницу?", "Да") {
            dialog("Удалить все заметки?", "Вернуть не получится.", listOf("Нет", "Да"))
        },
        sameWord("'Next' belongs to a tour through the app", "Question 4 of 10", "Rivers of Europe", "Next") {
            window(title = "Tip", box = Box(140, 1000, 940, 1500)) {
                text("Listen to every question.")
                button("Next", id = "tip_next", box = Box(300, 1300, 780, 1440))
            }
        },
        sameWord("'Close' would close the whole app", "Photo", "1 of 12", "Close") {
            window(WindowKind.SYSTEM, "android", "Gallery isn't responding", Box(80, 1000, 1000, 1600)) {
                text("Gallery isn't responding", id = "android:id/alertTitle")
                button("Close", id = "android:id/aerr_close", box = Box(300, 1300, 780, 1440))
                button("Wait", id = "android:id/aerr_wait")
            }
        },
        sameWord("'Allow' would allow the microphone", "Friends", "Ben wants to see your status", "Allow") {
            val owner = "com.google.android.permissioncontroller"
            window(WindowKind.APP, owner, "Allow Friends to record audio?", Box(60, 1000, 1020, 1800)) {
                text("Allow Friends to record audio?", id = "$owner:id/permission_message")
                button("Allow", id = "$owner:id/permission_allow_button", box = Box(300, 1300, 780, 1440))
                button("Don't allow", id = "$owner:id/permission_deny_button")
            }
        },
        sameWord("'Skip' would skip an ad", "Lesson 4", "Listen and repeat", "Skip") {
            window(title = "Candy Farm", box = Box(0, 0, WIDTH, HEIGHT)) {
                text("Ad")
                text("Candy Farm")
                button("Skip", box = Box(780, 60, 1040, 180))
            }
        },
    )
}

/** Every Android dialog uses the same ids and the same few words. Only the question tells them apart. */
private fun otherDialog(): List<Case> {
    val change = "same button, other question"
    fun ask(question: Pair<String, String>, words: List<String>, rtl: Boolean) = shot(title = "App", rtl = rtl) {
        text("12:00", id = "clock")
        dialog(question.first, question.second, words, rtl = rtl).last()
    }

    fun other(
        name: String,
        words: List<String>,
        then: Pair<String, String>,
        now: Pair<String, String>,
        rtl: Boolean = false,
    ) = leaveIt(change, name, ask(then, words, rtl), ask(now, words, rtl).screen)

    val saveList = shot(title = "Lists") {
        text("Lists", id = "title")
        button("Save", id = "save_offline")
        dialog("New list", "Name: Garden", listOf("Cancel", "Save")).last()
    }
    val noDialog = shot(title = "Lists") {
        text("Lists", id = "title")
        button("Save", id = "save_offline")
    }
    return listOf(
        other(
            "'OK' for one alarm, today for all of them",
            listOf("Cancel", "OK"),
            "Save alarm?" to "7:10, every day",
            "Delete all alarms?" to "This can't be undone",
        ),
        other(
            "«Да» было про сохранение, сегодня про удаление",
            listOf("Нет", "Да"),
            "Сохранить изменения?" to "Заметка «Дача»",
            "Удалить все заметки?" to "Вернуть не получится",
        ),
        other(
            "'אישור' was for saving, today it empties the list",
            listOf("ביטול", "אישור"),
            "לשמור את הרשימה?" to "8 פריטים",
            "למחוק את כל הרשימות?" to "אי אפשר לשחזר",
            rtl = true,
        ),
        other(
            "'Yes' was for the timer, today it leaves the group",
            listOf("No", "Yes"),
            "Start the timer again?" to "5:00",
            "Leave the group?" to "Family, 5 members",
        ),
        leaveIt(change, "the dialog is gone, 'Save' on the page does something else", saveList, noDialog.screen),
    )
}

/** Something new is on the screen, but the button is free. Waiting for it to go away would be wrong too. */
private fun besideTheButton(): List<Case> {
    fun free(name: String, title: String, line: String, word: String, y: Int, over: ScreenBuilder.() -> Unit) =
        pressIt("pop-up beside the button", name, page(title, line, word, y), page(title, line, word, y, over = over))
    return listOf(
        free("a message slides in at the top", "Shift", "Good morning", "Go online", y = 1900) {
            window(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 80, 1060, 320)) {
                text("Mia: see you at eight")
                button("Reply")
            }
        },
        free("the keyboard is open below the button", "Search", "Rivers", "Clear", y = 700) { keyboard() },
        free("a small video plays in the corner", "Recipes", "31 recipes", "Next", y = 900) {
            window(WindowKind.APP, "com.example.video", "Video", Box(560, 1700, 1040, 1980)) { text("0:42") }
        },
        free("всплыло «Сохранено» внизу", "Заметка", "3 строки", "Готово", y = 900) {
            window(WindowKind.OTHER, "com.example.app", null, Box(200, 2050, 880, 2160)) { text("Сохранено") }
        },
    )
}

/** The button was in a dialog during the show, and it still is. */
private fun insideTheDialog(): List<Case> {
    fun share(count: Int, top: Int, behind: String) = shot(title = "Photos") {
        text("Photos", id = "title")
        button(behind, id = "main")
        dialog("Share $count photos?", "With Mia", listOf("Cancel", "Share"), top = top).last()
    }

    fun rename(top: Int, typing: Boolean) = shot(title = "Списки") {
        text("Списки", id = "title")
        val save = dialog("Название списка", "Дача", listOf("Отмена", "Сохранить"), top = top).last()
        if (typing) keyboard()
        save
    }
    return listOf(
        pressIt(
            "button in a dialog",
            "'Share' in the dialog and 'Share' on the page behind it",
            share(count = 3, top = 900, behind = "Share"),
            share(count = 5, top = 900, behind = "Share"),
        ),
        pressIt(
            "button in a dialog",
            "клавиатура сдвинула окно вверх",
            rename(top = 900, typing = false),
            rename(top = 500, typing = true),
        ),
    )
}
