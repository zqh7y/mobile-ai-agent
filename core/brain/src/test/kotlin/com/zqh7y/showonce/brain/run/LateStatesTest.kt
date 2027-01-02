package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Task
import org.junit.Test

/**
 * The page is there, and for a moment every lamp looks off: the app hasn't asked yet how they are. Whoever presses then switches off what was on.
 * What is really off is switched on without a question, and buttons that have no state don't wait for one.
 */
class LateStatesTest {
    private fun ScreenBuilder.t(s: String, y: Int, id: String? = null) = text(s, id = id, box = Box(60, y, minOf(1020, s.length * 26 + 80), y + 64))

    /** One way of an app to show that something is on. */
    private class Way(val what: String, val draw: ScreenBuilder.(name: String, turned: String, isOn: Boolean, y: Int) -> Unit)

    private val ways = listOf(
        Way("switch row") { name, _, on, y -> switchRow(name, on, id = "r$y", box = Box(40, y, 1040, y + 160)) },
        Way("bare switch") { name, _, on, y ->
            t(name, y + 20)
            switch(on, id = "s$y", box = Box(860, y, 1020, y + 100))
        },
        Way("check box") { name, _, on, y -> switch(on, text = name, role = Role.CHECKBOX, box = Box(40, y, 1040, y + 120)) },
        Way("state") { name, _, on, y -> button(name, state = if (on) "On" else "Off", box = Box(40, y, 1040, y + 140)) },
        Way("other word") { name, turned, on, y -> button(if (on) turned else name, box = Box(60, y, 960, y + 120)) },
        Way("other name of a picture") { name, turned, on, y -> icon(if (on) turned else name, box = Box(40, y, 180, y + 140)) },
        Way("selected") { name, _, on, y -> button(name, selected = on, box = Box(40, y, 1040, y + 140)) },
        Way("tile") { name, _, on, y ->
            group(id = "tile$y", clickable = true, box = Box(40, y, 540, y + 300)) {
                text(name, box = Box(60, y + 40, 500, y + 100))
                text(if (on) "On" else "Off", box = Box(60, y + 140, 500, y + 200))
            }
        },
        Way("line elsewhere") { name, _, on, y ->
            button(name, box = Box(60, y, 960, y + 120))
            t(if (on) "It is on" else "It is off", y + 1000)
        },
    )

    private val names = listOf("Night light" to "Night light off", "Follow" to "Following", "Включить свет" to "Выключить свет", "הפעל" to "כבה", "تشغيل" to "إيقاف")

    /** @param late so long after the start of the app it shows how things are */
    private fun house(day: Int, way: Way, name: Pair<String, String>, isOn: Boolean, late: Long = 0) = Made(Day(day)) {
        this["on"] = "$isOn"
        page("home", "House") {
            t("House", 120, "h")
            way.draw(this, name.first, name.second, this@Made["on"] == "true" && now >= openedAt + late, 500)
            t("Kitchen", 1700, "k")
            button("Help", id = "help", box = Box(60, 1900, 960, 2020))
        }
        press { what, _ ->
            if (what != "Help" && screen(now).nodes[pressed].box.top == 500) {
                this["on"] = "${this["on"] != "true"}"
                got += "flip"
            }
        }
    }

    private fun run(task: Task, m: Made) = Try(m, task, m.day.date, stops = true)

    @Test
    fun `what the app shows late as on is not switched off`() {
        for (way in ways) {
            for (name in names) {
                val task = shown(house(0, way, name, isOn = false)) { touch("it", false) { l, i -> l.screen.nodes[i].let { (it.clickable || it.checkable) && it.box.top == 500 } } }
                for (late in listOf(0L, 700L, 1_500L)) {
                    val m = house(8, way, name, isOn = true, late)
                    val t = run(task, m)
                    assertWithMessage("${way.what}, ${name.first}, on after $late, asked ${t.asked}").that(m.got).isEmpty()
                }
                val off = house(8, way, name, isOn = false)
                val t = run(task, off)
                assertWithMessage("${way.what}, ${name.first}, off, asked ${t.asked}").that(off.got).containsExactly("flip")
                assertWithMessage("${way.what}, ${name.first}, off").that(t.asked).isEmpty()
                assertWithMessage("${way.what}, ${name.first}, off").that(t.result.millis).isLessThan(8_000)
            }
        }
    }

    private fun rooms(day: Int, on: Set<String> = emptySet(), late: Long = 0) = Made(Day(day)) {
        val lamps = listOf("Desk", "Shelf", "Door", "Stairs")
        on.forEach { this[it] = "on" }
        page("home", "House") {
            t("House", 120)
            button("Kitchen", id = "kitchen", box = Box(60, 500, 960, 620))
            button("Help", id = "help", box = Box(60, 1900, 960, 2020))
        }
        page("room", "House") {
            t("Kitchen", 120)
            lamps.forEachIndexed { k, l ->
                switchRow(l, this@Made[l] == "on" && now >= (this@Made["since"]?.toLong() ?: 0) + late, id = "r", box = Box(40, 400 + k * 180, 1040, 560 + k * 180))
            }
        }
        press { what, _ ->
            if (at == "home") {
                go("room")
                this["since"] = "${now + this.day.turn}"
            } else {
                got += what
                this[what] = if (this[what] == "on") "off" else "on"
            }
        }
    }

    @Test
    fun `it waits once for a page and not at every switch on it`() {
        val all = listOf("Desk", "Shelf", "Door", "Stairs")
        val task = shown(rooms(0)) {
            tap("Kitchen")
            all.forEach { tap(it) }
        }
        val one = shown(rooms(0)) {
            tap("Kitchen")
            tap("Desk")
        }
        fun time(t: Task): Long = rooms(8).let { m ->
            run(t, m).also { assertWithMessage("${m.log}").that(it.asked).isEmpty() }.result.millis
        }
        assertWithMessage("three more switches").that(time(task) - time(one)).isLessThan(3 * 1_300L)
        val m = rooms(8, setOf("Shelf", "Stairs"), late = 1_200)
        val t = run(task, m)
        assertWithMessage("${m.log}").that(m.got).containsExactly("Desk", "Door")
        assertWithMessage("${m.log}").that(t.asked).isEmpty()
    }

    @Test
    fun `a button without a state is pressed as soon as before`() {
        fun app(day: Int) = Made(Day(day)) {
            page("home", "Water") {
                t("Water", 120)
                button("Settings", box = Box(60, 600, 960, 720))
                button("Another glass", box = Box(60, 900, 960, 1020))
                t("Glasses: ${this@Made["n"] ?: "0"}", 1200)
            }
            page("end", "Water") { t("Two litres", 300) }
            press { what, _ ->
                got += what
                if (what == "Settings") go("end") else this["n"] = "${(this["n"]?.toInt() ?: 0) + 1}"
            }
        }
        for (name in listOf("Settings", "Another glass")) {
            val m = app(8)
            var at = 0L
            Try(m, shown(app(0)) { tap(name) }, m.day.date, stops = true) {
                before = { e, p -> emptyList<RunEvent>().also { if (e is RunEffect.Act && at == 0L && m.log.size == 1) at = p.now } }
            }
            assertWithMessage(name).that(m.got).containsExactly(name)
            assertWithMessage(name).that(at - m.openedAt).isLessThan(1_000)
        }
    }

    // ---- What is left from the last time --------------------------------------------------------------------------------

    private fun timer(day: Int, start: Map<String, String>) = Made(Day(day)) {
        typed += start
        page("home", "Timer") {
            t("Timer", 120, "h")
            listOf("minutes", "seconds").forEachIndexed { k, id -> field(hint = id, id = id, text = typed[id], box = Box(60, 480 + k * 300, 1000, 600 + k * 300)) }
            button("Save", id = "go", box = Box(60, 2000, 960, 2120))
        }
        page("end", "Timer") { t("Saved", 300) }
        press { name, _ ->
            if (name == "Save") {
                got += "${typed["minutes"]}:${typed["seconds"]}"
                go("end")
            }
        }
    }

    @Test
    fun `seconds from the last time don't go along with the minutes`() {
        val task = shown(timer(0, mapOf("minutes" to "0", "seconds" to "0"))) {
            type("5", id = "minutes")
            tap("Save")
        }
        for (old in listOf("45", "3", "30")) {
            val m = timer(8, mapOf("minutes" to "0", "seconds" to old))
            run(task, m)
            assertWithMessage("$old seconds").that(m.got).isEmpty()
        }
        for (minutes in listOf("0", "5", "12")) {
            val m = timer(8, mapOf("minutes" to minutes, "seconds" to "0"))
            assertWithMessage("$minutes minutes").that(run(task, m).asked).isEmpty()
            assertWithMessage("$minutes minutes").that(m.got).containsExactly("5:0")
        }
        // Written over in a moment, it doesn't matter what stood there.
        val both = shown(timer(0, mapOf("minutes" to "0", "seconds" to "0"))) {
            type("5", id = "minutes")
            type("30", id = "seconds")
            tap("Save")
        }
        val m = timer(8, mapOf("minutes" to "12", "seconds" to "45"))
        assertWithMessage("both").that(run(both, m).asked).isEmpty()
        assertWithMessage("both").that(m.got).containsExactly("5:30")
    }

    // ---- Somebody else's thing with the same name --------------------------------------------------------------------------

    private fun found(day: Int, things: List<Pair<String, String>>) = Made(Day(day)) {
        page("home", "Library") {
            t("Library", 120, "h")
            field(hint = "Search", id = "query", text = typed["query"], box = Box(60, 250, 1000, 370))
            if (!typed["query"].isNullOrEmpty()) {
                list(id = "results", box = Box(0, 480, 1080, 2200)) {
                    things.forEachIndexed { k, (name, by) ->
                        row(id = "row", box = Box(0, 500 + k * 200, 1080, 690 + k * 200)) {
                            text(name, id = "name", box = Box(60, 520 + k * 200, 700, 580 + k * 200))
                            text(by, id = "by", box = Box(60, 600 + k * 200, 700, 660 + k * 200))
                        }
                    }
                }
            }
        }
        page("end", "Library") { t("It plays", 300) }
        press { _, _ ->
            if (at == "home" && screen(now).nodes[pressed].box.top >= 500) {
                got += things[(screen(now).nodes[pressed].box.top - 500) / 200].let { "${it.first}/${it.second}" }
                go("end")
            }
        }
    }

    @Test
    fun `a thing found by its name is asked about when another one made it, and not when only its news changed`() {
        fun task(things: List<Pair<String, String>>) = shown(found(0, things)) {
            type("Moon", id = "query")
            touch("it", false) { l, i -> l.screen.nodes[i].box.let { it.top == 700 && it.left == 0 } }
        }
        val songs = listOf("Moon" to "Blue Owls", "Moon river" to "Blue Owls", "Moon again" to "Cover band")
        for (other in listOf("Somebody else", "Cover band")) {
            val m = found(8, songs.map { if (it.first == "Moon river") it.first to other else it })
            run(task(songs), m)
            assertWithMessage(other).that(m.got).isEmpty()
        }
        val notes = listOf("Moon" to "Look at it tonight", "Moon river" to "Bring the boat", "Moon again" to "Call Ann")
        for ((was, now) in listOf(
            songs to songs,
            songs to songs.reversed(),
            notes to notes.map { if (it.first == "Moon river") it.first to "Bread and cheese" else it },
            songs to songs.map { it.first to it.second + " and friends" },
            songs to songs.map { it.first to "Listened ${it.first.length} times" },
        )) {
            val m = found(8, now)
            assertWithMessage("$now").that(run(task(was), m).asked).isEmpty()
            assertWithMessage("$now").that(m.got.single()).startsWith("Moon river/")
        }
    }

    // ---- A finger on a drawing ---------------------------------------------------------------------------------------------

    private fun game(day: Int, kind: String) = Made(Day(day)) {
        page("home", "Game") {
            if (kind != "shop" && kind != "advert") node(Node(role = Role.GROUP, viewId = "com.chat:id/surface", clickable = false, box = Box(0, 0, 1080, 2400)))
            if (kind == "score") listOf("Best of the week", "Ann leads", "New words today").forEachIndexed { k, l -> t(l, 100 + k * 80) }
            if (kind == "shop") listOf("Shop", "Bag of coins", "Chest of coins").forEachIndexed { k, l -> t(l, 100 + k * 400) }
            if (kind == "advert") {
                t("Best puzzles of the year", 600)
                t("Ad", 100)
                button("Install", box = Box(60, 2100, 1020, 2240))
            }
        }
    }

    @Test
    fun `a finger doesn't land on a page that isn't the one from the show`() {
        for ((x, y) in listOf(540 to 1480, 300 to 1000, 540 to 300)) {
            for (kind in listOf("game", "score", "shop", "advert")) {
                val m = game(8, kind)
                var times = 0
                val t = Try(m, shown(game(0, "game")) { place(x, y) }, m.day.date, stops = true) {
                    before = { e, _ -> emptyList<RunEvent>().also { if (e is RunEffect.Act && e.action is Action.PressPlace) times++ } }
                }
                val isOurs = kind == "game" || kind == "score"
                assertWithMessage("$kind at $x, $y, asked ${t.asked}").that(times).isEqualTo(if (isOurs) 1 else 0)
                assertWithMessage("$kind at $x, $y").that(t.asked.isEmpty()).isEqualTo(isOurs)
            }
        }
    }

    // ---- A group called like a friend -----------------------------------------------------------------------------------

    private fun chats(day: Int, last: String, members: Boolean = false, others: List<Pair<String, String>> = listOf("Boris" to "Ok then", "Dana" to "See you")) = Made(Day(day)) {
        val all = others.take(1) + ("Anna" to last) + others.drop(1)
        page("home", "Chats") {
            t("Chats", 120, "toolbar_title")
            list(id = "list", box = Box(0, 300, 1080, 2300)) {
                all.forEachIndexed { k, (name, said) ->
                    row(id = "row", box = Box(0, 300 + k * 200, 1080, 490 + k * 200)) {
                        text(name, id = "name", box = Box(200, 320 + k * 200, 820, 380 + k * 200))
                        text(said, id = "last", box = Box(200, 400 + k * 200, 820, 460 + k * 200))
                    }
                }
            }
        }
        page("chat", "Chats") {
            icon("Back", id = "back", box = Box(0, 90, 120, 210))
            text("Anna", id = "title", box = Box(180, 90, 800, 160))
            if (members) text("5 members", id = "subtitle", box = Box(180, 165, 600, 210))
            list(id = "messages", box = Box(0, 260, 1080, 2100)) {
                row(id = "bubble", clickable = false, box = Box(0, 300, 1080, 430)) { text("Hello", id = "body", box = Box(60, 310, 800, 400)) }
                typed["sent"]?.let { s -> row(id = "bubble", clickable = false, box = Box(0, 440, 1080, 570)) { text(s, id = "body", box = Box(60, 450, 800, 540)) } }
            }
            field(hint = "Message", id = "entry", text = typed["entry"], box = Box(40, 2180, 900, 2300))
            button(null, id = "go", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
        }
        press { name, _ ->
            if (at == "home") go("chat")
            if (name == "Send") {
                typed["sent"] = typed["entry"].orEmpty()
                got += typed.remove("entry").orEmpty()
            }
        }
    }

    private fun letter(last: String, members: Boolean = false) = shown(chats(0, last, members)) {
        tap("Anna")
        type("Good night", id = "entry")
        tap("Send")
    }

    @Test
    fun `where the list writes in front of every message whose it is, that is no group`() {
        val itself = listOf("Boris" to "Boris: ok then", "Dana" to "See you")
        val all = listOf("Boris" to "Dana: ok then", "Dana" to "Boris: see you", "Mum" to "Boris: where are you")
        for (others in listOf(itself, all)) {
            val m = chats(8, "Boris: see you", others = others)
            run(letter("See you"), m)
            assertWithMessage("$others").that(m.got).hasSize(1)
        }
        // A list with groups and friends in it.
        val m = chats(8, "Boris: see you", others = all + ("Kim" to "See you"))
        run(letter("See you"), m)
        assertWithMessage("a group among friends").that(m.got).isEmpty()
    }

    @Test
    fun `a group that is called like a friend is asked about, and the same group as in the show isn't`() {
        val groups = listOf("Boris: see you", "~ Kim: see you", "Boris created this group", "Вас добавили", "Dana: ok")
        for (last in groups) {
            val m = chats(8, last)
            run(letter("See you"), m)
            assertWithMessage("a friend, today '$last'").that(m.got).isEmpty()
        }
        for (last in groups) for (then in groups.take(2)) check("a group, '$then', today '$last'", letter(then), last)
        for (last in listOf("See you", "You: see you", "Tomorrow: 5 o'clock", "18:30: the bus", "Anna: hello", "Ok: fine", "https://example.com", "Note: bread")) {
            check("a friend, today '$last'", letter("Hello"), last)
        }
        // Its page told in the show already that it is a group.
        for (last in groups) check("a group with members, today '$last'", letter("You: see you", members = true), last, members = true)
    }

    private fun check(what: String, task: Task, last: String, members: Boolean = false) {
        val m = chats(8, last, members)
        assertWithMessage(what).that(run(task, m).asked).isEmpty()
        assertWithMessage(what).that(m.got).containsExactly("Good night")
    }
}
