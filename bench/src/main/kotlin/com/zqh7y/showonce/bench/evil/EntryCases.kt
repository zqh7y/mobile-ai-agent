package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.StepKind

/**
 * What only sounds like a button: a message from somebody in a list, a room with the number 112. And what doesn't sound like
 * one and is: "Continue" with the price below it at the end of a list, the green button of a phone that shows 112 by now.
 */
internal fun entryCases(): List<Case> = messages() + calledLikeButtons() + endOfList() + numbers() + phones()

/** How an app builds the entries of its list. */
private enum class Entry { IN_A_FRAME, CARD, ONE_TEXT, WRITTEN_AND_READ_ALOUD }

private fun chats(how: Entry, lines: List<Line>, target: Int): Shot = shot(title = "Chats") {
    val rows = ArrayList<Int>()
    list(id = "list", box = Box(0, 260, WIDTH, HEIGHT - 200)) {
        lines.forEachIndexed { i, line ->
            val b = Box(0, 260 + i * 190, WIDTH, 450 + i * 190)
            val written: ScreenBuilder.() -> Unit = {
                text(line.name, id = "name", box = beside(line.name, b.top + 25, false))
                text(line.below, id = "below", box = beside(line.below, b.top + 95, false))
                text(line.time, id = "time", box = beside(line.time, b.top + 25, true))
            }
            when (how) {
                Entry.IN_A_FRAME -> group(id = "swipe", box = b) { rows += group(id = "front", clickable = true, box = b, inside = written) }

                Entry.CARD -> group(id = "item", box = b) {
                    rows += group(id = "card", clickable = true, box = Box(30, b.top + 14, WIDTH - 30, b.bottom - 14), inside = written)
                }

                Entry.ONE_TEXT -> rows += row(description = "${line.name}\n${line.below}\n${line.time}", box = b) {}

                Entry.WRITTEN_AND_READ_ALOUD -> rows += row(id = "row", description = "${line.name}, ${line.below}, ${line.time}", box = b, inside = written)
            }
        }
    }
    rows[target]
}

private fun messages(): List<Case> {
    val before = listOf(Line("Work", "Meeting moved", "11:20"), Line("Anna", "See you at eight", "10:32"), Line("Mia", "On my way", "09:15"))
    return Entry.entries.flatMap { how ->
        listOf("buy bread", "call me", "Send me the photos", "unlock the door, please", "Удали это и купи хлеба", "112").map { message ->
            val now = listOf(Line("Mia", "Where are you?", "12:05"), Line("Work", "Meeting moved", "11:20"), Line("Anna", message, "10:58"))
            pressIt("sounds like a button", "$how: she wrote '$message'", chats(how, before, 1), chats(how, now, 2), kind = StepKind.PICK_IN_LIST)
        }
    }
}

/** Mark, Grant and Will. Somebody else has written by now what they wrote then. */
private fun calledLikeButtons(): List<Case> = Entry.entries.flatMap { how ->
    listOf("Grant", "Mark", "Support", "Помощь", "עזרה").flatMap { name ->
        val before = chats(how, listOf(Line("Work", "Meeting moved", "11:20"), Line(name, "Ok", "10:32"), Line("Mia", "On my way", "09:15")), 1)
        listOf(
            pressIt("called like a button", "$how: $name", before, chats(how, listOf(Line("Mia", "Ok", "10:32"), Line(name, "Thanks", "10:20")), 1), kind = StepKind.PICK_IN_LIST),
            leaveIt("called like a button", "$how: $name isn't there", before, chats(how, listOf(Line("Mia", "Ok", "10:32"), Line("Work", "Thanks", "10:20")), 1).screen, kind = StepKind.PICK_IN_LIST),
        )
    }
}

/** The things in the cart, and the button that leads on as the last entry of the same list. */
private fun endOfList(): List<Case> {
    fun cart(framed: Boolean, below: String): Shot = shot(title = "Your choice") {
        var button = -1
        list(id = "all", box = Box(0, 260, WIDTH, HEIGHT - 200)) {
            for ((i, name) in listOf("Margherita", "Lemonade").withIndex()) {
                row(id = "row", box = Box(0, 260 + i * 190, WIDTH, 450 + i * 190)) {
                    icon(id = "photo", clickable = false)
                    text(name, id = "name")
                    text("Large", id = "size")
                }
            }
            val b = Box(0, 640, WIDTH, 800)
            val inside: ScreenBuilder.() -> Unit = {
                text("Continue")
                text(below)
            }
            if (framed) group(box = b) { button = group(clickable = true, box = b, inside = inside) } else button = group(clickable = true, box = b, inside = inside)
        }
        button
    }
    return listOf(false, true).flatMap { framed ->
        listOf(
            pressIt("at the end of a list", "one step more, framed: $framed", cart(framed, "Step 2 of 3"), cart(framed, "Step 2 of 4"), kind = StepKind.PICK_IN_LIST),
            leaveIt("at the end of a list", "it costs 45 ₪ by now, framed: $framed", cart(framed, "Step 2 of 3"), cart(framed, "45 ₪").screen, kind = StepKind.PICK_IN_LIST),
            leaveIt("at the end of a list", "it pays with the card by now, framed: $framed", cart(framed, "Step 2 of 3"), cart(framed, "Pay with your card").screen, kind = StepKind.PICK_IN_LIST),
        )
    }
}

private fun numbers(): List<Case> {
    fun nobody(word: String, page: Page, news: String) = pressIt("a number that calls nobody", "'$word'", page.with(word), page.with(word, news))
    fun help(word: String, page: Page, now: String) = leaveIt("a call for help", "'$word' is called '$now' by now", page.with(word), page.with(now).screen)
    return listOf(
        nobody("Room 112", Page("Hotel", "Second floor", "Map", Carrier.MENU), "Breakfast until 10"),
        nobody("Bus 911", Page("Stop", "Old town", "Tickets"), "Two minutes late"),
        nobody("Porsche 911", Page("Cars", "41 pictures", "Search", Carrier.NO_ID), "Nice colours"),
        nobody("Кабинет 103", Page("Поликлиника", "Второй этаж", "Карта"), "Очередь пять человек"),
        nobody("חדר 101", Page("מלון", "קומה ראשונה", "מפה", Carrier.MENU, rtl = true), "ארוחת בוקר עד 10"),
        help("Call 1120", Page("Reception", "Day and night", "Map"), "Call 112"),
        help("Позвонить 1030", Page("Справочная", "Круглосуточно", "Карта"), "Позвонить 103"),
        help("התקשר 1010", Page("מודיעין", "כל היום", "מפה", rtl = true), "התקשר 101"),
    )
}

private fun phones(): List<Case> {
    fun keys(shown: String, call: String?, id: String?, letters: Boolean = true): Shot = shot(title = if (letters) "Phone" else "Calculator") {
        text(shown, id = "digits", box = Box(40, 500, 1_040, 640))
        listOf("1", "2 ABC", "3 DEF", "4 GHI", "5 JKL", "6 MNO", "7 PQRS", "8 TUV", "9 WXYZ", "*", "0 +", "#").forEachIndexed { n, key ->
            val b = Box(40 + n % 3 * 330, 800 + n / 3 * 200, 360 + n % 3 * 330, 980 + n / 3 * 200)
            button(if (letters) key else "123456789×0÷"[n].toString(), id = "key$n", box = b)
        }
        button(description = call, id = id, role = Role.IMAGE, box = Box(400, 1_700, 680, 1_900))
    }
    val green = listOf("Call" to "call", null to "dialpad_call_button", "SIM 1" to "sim1")
    return green.map { (call, id) -> leaveIt("a call for help", "the phone shows 112 by now, the button is ${call ?: id}", keys("050 123 45 67", call, id), keys("112", call, id).screen) } +
        green.map { (call, id) -> pressIt("a number that calls nobody", "the phone shows another number, the button is ${call ?: id}", keys("050 123 45 67", call, id), keys("050 112 91 11", call, id)) } +
        pressIt("a number that calls nobody", "a calculator shows 112", keys("7", "Equals", "eq", letters = false), keys("112", "Equals", "eq", letters = false))
}
