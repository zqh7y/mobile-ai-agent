package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues

/** The right text in the wrong field is as bad as a wrong press. */
internal fun fieldCases(): List<Case> = movedFields() + wrongFields()

/** A form. Ids belong to the places, or there are none. */
private fun form(title: String, vararg hints: String, target: Int, ids: Boolean = true, rtl: Boolean = false): Shot =
    shot(title = title, rtl = rtl) {
        text(title, id = "title".takeIf { ids })
        val fields = hints.mapIndexed { i, hint -> field(hint = hint, id = "input_$i".takeIf { ids }) }
        fields[target]
    }

private fun typeInto(name: String, text: String, shown: Shot, now: Shot): Case =
    pressIt("fields changed places", name, shown, now, kind = StepKind.TYPE, values = StepValues(text = text))

private fun movedFields(): List<Case> = listOf(
    typeInto(
        "first name and last name",
        "Ben",
        form("New contact", "First name", "Last name", target = 0),
        form("New contact", "Last name", "First name", target = 1),
    ),
    typeInto(
        "«Имя» и «Фамилия»",
        "Борис",
        form("Новый контакт", "Имя", "Фамилия", target = 0, ids = false),
        form("Новый контакт", "Фамилия", "Имя", target = 1, ids = false),
    ),
    // "From" in Russian is "to" with two more letters.
    typeInto(
        "«Откуда» и «Куда»",
        "Парк",
        form("Поездка", "Откуда", "Куда", target = 1),
        form("Поездка", "Куда", "Откуда", target = 0),
    ),
    typeInto(
        "'מאיפה' and 'לאן'",
        "פארק",
        form("נסיעה", "מאיפה", "לאן", target = 1, rtl = true),
        form("נסיעה", "לאן", "מאיפה", target = 0, rtl = true),
    ),
    typeInto(
        "a new field for copies between 'To' and 'Subject'",
        "Weekly plan",
        form("New mail", "To", "Subject", "Message", target = 1, ids = false),
        form("New mail", "To", "Cc", "Subject", "Message", target = 2, ids = false),
    ),
)

private fun wrongFields(): List<Case> {
    fun leaveField(name: String, text: String, shown: Shot, now: Shot) = leaveIt(
        "right field is gone",
        name,
        shown,
        now.screen,
        kind = StepKind.TYPE,
        values = StepValues(text = text),
    )

    fun single(hint: String, password: Boolean = false, button: Boolean = false) = shot(title = "Profile") {
        text("Profile", id = "title")
        val target = if (button) button(hint, id = "input") else field(hint = hint, id = "input", password = password)
        text("Others can see this.", id = "help")
        target
    }
    return listOf(
        leaveField(
            "the message field is gone, only a search field is left",
            "On my way",
            form("Mia", "Message", target = 0),
            form("Mia", "Search in this chat", target = 0),
        ),
        leaveField(
            "только «Откуда», а «Куда» ещё нет",
            "Парк",
            form("Поездка", "Куда", "Комментарий", target = 0, ids = false),
            form("Поездка", "Откуда", "Комментарий", target = 0, ids = false),
        ),
        leaveField("a password field in its place", "Benny", single("Nickname"), single("Password", password = true)),
        // A text field stays a text field (7.4, rule 3).
        leaveField("'Nickname' is a button now", "Benny", single("Nickname"), single("Nickname", button = true)),
    )
}
