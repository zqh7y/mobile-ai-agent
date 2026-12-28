package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Headlines
import com.zqh7y.showonce.brain.Label
import com.zqh7y.showonce.brain.Numbers
import com.zqh7y.showonce.brain.TextMatch
import com.zqh7y.showonce.model.Box
import org.junit.Test

/** The other side of what the ordinary days ask for: what must not be pressed, and what must not be asked. */
internal class EverydayRepairsTest {
    private fun day(n: Int, start: String = "home", kit: Made.() -> Unit) = Made(Day(if (n == 0) 0 else 8 + n), kit).also { it.at = start }

    // ---- On stays on --------------------------------------------------------------------------------------------------------

    /** Every tile has a tick when it is on, and a line below counts them. */
    private fun tiles(n: Int, on: Set<String>) = day(n) {
        val lit = on.toMutableSet()
        page("home", "Rooms") {
            bar("Lamps")
            rows("lamp", 300, listOf("Desk", "Shelf", "Floor").map { listOf(it) }) { k, y ->
                if (listOf("Desk", "Shelf", "Floor")[k] in lit) icon("Selected", id = "tick", clickable = false, box = Box(940, y + 40, 1030, y + 130))
            }
            line(
                if (lit.isEmpty()) {
                    "Nothing is on"
                } else if (lit.size == 1) {
                    "One lamp is on"
                } else {
                    "Some lamps are on"
                },
                "sum",
                1_500,
            )
        }
        press { _, row ->
            got += row.orEmpty()
            if (!lit.remove(row)) lit += row.orEmpty()
        }
    }

    @Test
    fun `a tile that is on is not pressed, whatever the rest of the page counts`() {
        val task = shown(tiles(0, emptySet())) { tap("Desk") }
        for (on in listOf(setOf("Desk"), setOf("Desk", "Shelf"), setOf("Desk", "Shelf", "Floor"))) {
            val app = tiles(1, on)
            val t = Try(app, task, app.day.date, stops = true)
            assertWithMessage("$on").that(app.got + t.asked).isEmpty()
        }
        val dark = tiles(1, setOf("Shelf"))
        Try(dark, task, dark.day.date, stops = true)
        assertThat(dark.got).containsExactly("Desk")
    }

    /** For a moment the page says what happened, and in that place it said something else before. */
    @Test
    fun `a lamp that is on is never switched off because its message is gone`() {
        fun lamp(n: Int, isOn: Boolean) = day(n) {
            var on = isOn
            page("home", "Rooms") {
                bar("Lamps")
                rows("lamp", 300, listOf(listOf("Desk"), listOf("Shelf"))) { k, y ->
                    if (k == 0 && on) icon("Selected", id = "tick", clickable = false, box = Box(940, y + 40, 1030, y + 130))
                }
                line(if (got.isNotEmpty() && on) "Desk is on now" else "All quiet at home", "news", 1_500)
            }
            press { _, row ->
                got += row.orEmpty()
                on = !on
            }
        }
        val task = shown(lamp(0, false)) { tap("Desk") }
        val lit = lamp(1, true)
        Try(lit, task, lit.day.date, stops = true)
        assertThat(lit.got).isEmpty()
        val dark = lamp(1, false)
        assertThat(Try(dark, task, dark.day.date, stops = true).asked).isEmpty()
        assertThat(dark.got).containsExactly("Desk")
    }

    // ---- What stands above the field -------------------------------------------------------------------------------------------

    private fun chat(n: Int, above: String?) = day(n) {
        page("home", "Chat") {
            bar("Chats")
            rows("chat", 300, listOf(listOf("Anna", "Hi"), listOf("Boris", "Hi")))
        }
        page("chat", "Chat") {
            text("Anna", id = "contact_name", box = Box(180, 90, 700, 160))
            above?.let { text(it, id = "news", box = Box(120, 2_060, 800, 2_120)) }
            field(hint = "Message", id = "entry", text = typed["entry"], box = Box(40, 2_180, 800, 2_300))
            icon("Send", id = "send", box = Box(920, 2_180, 1_040, 2_300))
        }
        press { name, row ->
            if (name == "Send") {
                got += "Anna: ${typed["entry"]}"
                typed.clear()
            } else if (row == "Anna") {
                go("chat")
            }
        }
    }

    @Test
    fun `Anna is typing, and that is no other way to send`() {
        val task = shown(chat(0, null)) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        for (above in listOf("Anna is typing", "Today", "Seen at 8:15")) {
            val app = chat(1, above)
            val t = Try(app, task, app.day.date, stops = true)
            assertWithMessage(above).that(t.asked).isEmpty()
            assertWithMessage(above).that(app.got).containsExactly("Anna: Good night")
        }
    }

    // ---- A choice that is only a time or an amount ----------------------------------------------------------------------------------

    private fun choice(n: Int, chosen: String) = day(n) {
        page("home", "App") {
            bar("Ready?")
            chips("choice", 400, listOf(chosen, "None"), chosen, width = 480)
            big("Save", top = 1_800)
            if (got.isNotEmpty()) line("Saved", "done", 1_500)
        }
        press { name, _ -> got += name }
    }

    @Test
    fun `the time or the amount is what was chosen`() {
        // Two cards, two people, two rooms. Only the chosen one is in view.
        val others = listOf(
            "Visa, 1234" to "Visa, 5678", "Visa •••• 1234" to "Visa •••• 5678", "Visa (1234)" to "Visa (5678)", "Visa · 1234" to "Visa · 5678",
            "Anna, +49 170 1234567" to "Anna, +49 170 7654321", "SIM 2, 0501234567" to "SIM 2, 0507654321", "Room, 12" to "Room, 14",
            "Home, 12 Broadway" to "Home, 14 Broadway", "Plan, 10 GB" to "Plan, 50 GB", "Счёт, 1234" to "Счёт, 5678",
        )
        for ((was, now) in others + listOf("Reminder, 7:00" to "Reminder, 19:00", "Water, 250 ml" to "Water, 500 ml", "10 min" to "20 min")) {
            val app = choice(1, now)
            Try(app, shown(choice(0, was)) { tap("Save") }, app.day.date, stops = true)
            assertWithMessage(now).that(app.got).isEmpty()
        }
    }

    // ---- Headlines ---------------------------------------------------------------------------------------------------------------------

    private fun people(n: Int, parts: List<Pair<String?, List<String>>>) = day(n) {
        page("home", "Chat") {
            bar("Chats")
            list(id = "people", box = Box(0, 300, 1080, 2_000)) {
                var y = 300
                for ((h, all) in parts) {
                    h?.let { text(it, id = "part", box = Box(60, y, 800, y + 60)) }
                    y += 80
                    for (p in all) {
                        row(id = "person", box = Box(0, y, 1080, y + 150)) { text(p, id = "name", box = Box(160, y + 40, 800, y + 100)) }
                        y += 160
                    }
                }
            }
        }
        page("chat", "Chat") { text(this@day["who"] ?: "?", id = "contact_name", box = Box(180, 90, 700, 160)) }
        press { _, row ->
            if (row != null && at == "home") {
                this["who"] = row
                got += row
                go("chat")
            }
        }
    }

    @Test
    fun `a headline that only sorts the chats is no reason to ask`() {
        val days = listOf(
            listOf("Today" to listOf("Anna", "Boris"), "Yesterday" to listOf("Carl")),
            listOf("Today" to listOf("Boris"), "Yesterday" to listOf("Anna", "Carl")),
            listOf("Pinned" to listOf("Carl"), "Recent" to listOf("Boris", "Anna")),
            listOf("Good evening, Alex" to listOf("Boris", "Anna", "Carl")),
            listOf(null to listOf("Boris"), "Earlier" to listOf("Anna", "Carl")),
        )
        val task = shown(people(0, days[0])) { tap("Anna") }
        for (d in days) {
            val app = people(1, d)
            val t = Try(app, task, app.day.date, stops = true)
            assertWithMessage("$d").that(t.asked).isEmpty()
            assertWithMessage("$d").that(app.got).containsExactly("Anna")
        }
    }

    @Test
    fun `which headlines say where a row belongs`() {
        assertThat(listOf("Kitchen", "People you may know", "Used books", "Спальня").filter(Headlines::isPassing)).isEmpty()
        assertThat(listOf("Today", "Dec 24", "A", "Pinned", "Good morning, Alex", "3 new", "Вчера", "Friday").filterNot(Headlines::isPassing)).isEmpty()
    }

    // ---- Numbers -----------------------------------------------------------------------------------------------------------------------

    @Test
    fun `which numbers are a part of the name`() {
        fun isSame(a: String, b: String) = Compare.texts(Label(a), Label(b)) != TextMatch.OTHER
        val counters = listOf(
            "Start lesson 13" to "Start lesson 14",
            "Начать день 13" to "Начать день 14",
            "Continue, 5 min left" to "Continue, 9 min left",
            "Play 12 min" to "Play 31 min",
            "Home, 24 min" to "Home, 31 min",
            "Download 45%" to "Download 80%",
            "Next train in 5 min" to "Next train in 9 min",
            "Reply 12" to "Reply 14",
        )
        assertThat(counters.filterNot { (a, b) -> isSame(a, b) }).isEmpty()
        val names = listOf(
            "Add 2" to "Add 20",
            "Start zone 3" to "Start zone 4",
            "Bottle 120 ml" to "Bottle 180 ml",
            "Espresso, 40 ml" to "Espresso, 80 ml",
            "Dim 20%" to "Dim 80%",
            "Set alarm 7:00" to "Set alarm 9:00",
        )
        assertThat(names.filter { (a, b) -> isSame(a, b) }).isEmpty()
    }

    @Test
    fun `what is news about a choice`() {
        assertThat(listOf("car, 24 min", "headphones, 65%", "inbox (5)", "express, arrives 17:35").map(Numbers::withoutNews))
            .containsExactly("car", "headphones", "inbox", "express").inOrder()
        assertThat(listOf("car, 1 h 5 min", "bus, in 5 min", "gym, 3.2 km away", "work, 12 new messages", "mail (1,204)", "машина, 24 мин", "дом, до 18:00").map(Numbers::withoutNews))
            .containsExactly("car", "bus", "gym", "work", "mail", "машина", "дом").inOrder()
        val whole = listOf("visa, 1234", "visa •••• 1234", "visa (1234)", "visa · 1234", "anna, +49 170 1234567", "sim 2, 0501234567", "room, 12", "home, 12 broadway")
        assertThat(whole.map(Numbers::withoutNews)).isEqualTo(whole.map { it.replace(" · ", ", ") })
        assertThat(listOf("reminder, 7:00", "water, 250 ml", "10 min", "ticket, 5 €").map(Numbers::withoutNews))
            .containsExactly("reminder, 7:00", "water, 250 ml", "10 min", "ticket, 5 €").inOrder()
    }
}
