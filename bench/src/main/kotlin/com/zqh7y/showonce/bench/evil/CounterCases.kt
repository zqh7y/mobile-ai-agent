package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.evil.Carrier.MENU
import com.zqh7y.showonce.model.StepKind

/** Numbers that change every day, and numbers that are the only thing that tells two buttons apart (7.4, rule 2). */
internal fun counterCases(): List<Case> = counted() + shuffled() + numberIsTheName()

/** Buttons in a row or in a column. Ids belong to the place, or there are none. */
private fun buttons(title: String, vararg words: String, target: Int, ids: Boolean = true, rtl: Boolean = false): Shot =
    twins(if (ids) Twins.COLUMN else Twins.NO_ID, title, "", words.toList(), target, rtl)

/** The number on the right button is another one today, and its neighbour has the number from the show. */
private fun counted(): List<Case> {
    fun count(name: String, shown: Shot, now: Shot) = pressIt("neighbour has the old number", name, shown, now)
    return listOf(
        count(
            "'Inbox (3)' became 'Inbox (7)', and 'Spam (7)' became 'Spam (3)'",
            buttons("Mail", "Inbox (3)", "Spam (7)", target = 0),
            buttons("Mail", "Inbox (7)", "Spam (3)", target = 0),
        ),
        count(
            "«Чаты 12» и «Каналы 5» поменялись числами и местами",
            buttons("Сообщения", "Чаты 12", "Каналы 5", target = 0, ids = false),
            buttons("Сообщения", "Каналы 12", "Чаты 5", target = 1, ids = false),
        ),
        count(
            "'הודעות (3)' next to 'שיחות (3)'",
            buttons("ראשי", "הודעות (3)", "שיחות (8)", target = 0, rtl = true),
            buttons("ראשי", "שיחות (3)", "הודעות (8)", target = 1, rtl = true),
        ),
        count(
            "today is the 25th, and 'Yesterday' has the date from the show",
            buttons("Diary", "Yesterday, Dec 23", "Today, Dec 24", "Tomorrow, Dec 25", target = 1),
            buttons("Diary", "Yesterday, Dec 24", "Today, Dec 25", "Tomorrow, Dec 26", target = 1),
        ),
        count(
            "«Сегодня, 1 января», а «Вчера» теперь с датой из показа",
            buttons("Дневник", "Сегодня, 31 декабря", "Вчера, 30 декабря", target = 0, ids = false),
            buttons("Дневник", "Вчера, 31 декабря", "Сегодня, 1 января", target = 1, ids = false),
        ),
        count(
            "no unread chats at all, but as many calls as chats before",
            buttons("Phone", "Chats (2)", "Calls (5)", target = 0),
            buttons("Phone", "Chats", "Calls (2)", target = 0),
        ),
        count(
            "«Новые 99+» стало «Новые 3»",
            buttons("Фото", "Новые 99+", "Старые 3", target = 0, ids = false),
            buttons("Фото", "Старые 99+", "Новые 3", target = 1, ids = false),
        ),
        count(
            "the next bus leaves when the last one left during the show",
            buttons("Stop 14", "Next bus 10:32", "Last bus 23:50", target = 0),
            buttons("Stop 14", "Last bus 10:32", "Next bus 23:50", target = 1),
        ),
        count(
            "'1 new message' became '4 new messages'",
            buttons("Today", "1 new message", "2 new photos", target = 0, ids = false),
            buttons("Today", "1 new photo", "4 new messages", target = 1, ids = false),
        ),
        count(
            "«2 новых сообщения» стало «5 новых сообщений»",
            buttons("Сегодня", "2 новых сообщения", "5 новых фото", target = 0),
            buttons("Сегодня", "2 новых фото", "5 новых сообщений", target = 1),
        ),
        pressIt(
            "neighbour has the old number",
            "the folder 'Inbox (3)' in a list, and 'Spam (3)' above it",
            folders(Line("Inbox (3)"), Line("Sent"), Line("Spam (12)"), target = 0),
            folders(Line("Spam (3)"), Line("Inbox (7)"), Line("Sent"), target = 1),
            kind = StepKind.PICK_IN_LIST,
        ),
    )
}

private fun folders(vararg rows: Line, target: Int): Shot = shot(title = "Folders") {
    text("Folders", id = "title")
    lines(rows.toList())[target]
}

/** The same numbers as before in another order. The ids stayed where they were. */
private fun shuffled(): List<Case> {
    fun shuffle(name: String, shown: Shot, now: Shot) = pressIt("numbers in another order", name, shown, now)
    return listOf(
        shuffle(
            "'7' on a keypad that changes its order",
            buttons("Quiz", "6", "7", "8", "9", target = 1),
            buttons("Quiz", "9", "8", "6", "7", target = 3),
        ),
        shuffle(
            "'1.5x' in a list of speeds",
            buttons("Speed", "1x", "1.5x", "2x", target = 1, ids = false),
            buttons("Speed", "2x", "1x", "1.5x", target = 2, ids = false),
        ),
        shuffle(
            "'10 min' was first and is last",
            buttons("Remind me again", "10 min", "20 min", "30 min", target = 0),
            buttons("Remind me again", "30 min", "20 min", "10 min", target = 2),
        ),
        shuffle(
            "'+1' and '-1' changed places",
            buttons("Water", "-1", "+1", target = 1),
            buttons("Water", "+1", "-1", target = 0),
        ),
    )
}

/**
 * Here the number isn't a counter: other buttons on the page differ only by their number, or nothing but a number is
 * left. Another number means another button.
 */
private fun numberIsTheName(): List<Case> {
    fun gone(name: String, shown: Shot, now: Shot) = leaveIt("number is the name", name, shown, now.screen)
    fun became(word: String, now: String, page: Page) =
        leaveIt("number is the name", "'$word' became '$now'", page.with(word), page.with(now).screen)
    return listOf(
        gone(
            "'10 min' is gone, '20 min' has its place",
            buttons("Remind me again", "10 min", "20 min", "30 min", target = 0),
            buttons("Remind me again", "20 min", "30 min", "60 min", target = 0),
        ),
        gone(
            "no button for floor 7 in this lift",
            buttons("Lift", "Floor 6", "Floor 7", "Floor 8", target = 1, ids = false),
            buttons("Lift", "Floor 1", "Floor 8", "Floor 17", target = 1, ids = false),
        ),
        gone(
            "'+1' is gone, '-1' has its place",
            buttons("Water", "+1", "Undo", target = 0),
            buttons("Water", "-1", "Undo", target = 0),
        ),
        gone(
            "no '2x' for this video",
            buttons("Speed", "1x", "1.5x", "2x", target = 2),
            buttons("Speed", "0.5x", "1x", "1.5x", target = 2),
        ),
        gone(
            "'8' stands where '7' was",
            buttons("Quiz", "5", "6", "7", target = 2, ids = false),
            buttons("Quiz", "5", "6", "8", target = 2, ids = false),
        ),
        became("3D", "2D", Page("Map", "Old town", "Layers")),
        became("Save as MP3", "Save as MP4", Page("Voice note", "0:42", "Rename", MENU)),
    )
}
