package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import org.junit.Test

/** Found in apps that nobody had looked at before: a field that is no chat, two fields with one name, a part of a page that is folded up. */
internal class LittlePagesTest {
    private fun tools(hint: String, day: Int = 0) = Made(Day(day)) {
        page("home", "Tools") {
            text("Tools", id = "title", box = Box(60, 120, 900, 200))
            rows("tools", 400, listOf("Latency", "Local address", "Trace", "Names").map { listOf(it, "Opens its own page") })
        }
        page("item", "Ping") {
            text("Ping", id = "title", box = Box(60, 120, 900, 200))
            field(hint, id = "line", box = Box(60, 1700, 860, 1840))
        }
        press { _, _ -> go("item") }
    }

    private fun persons(hint: String) = shown(tools(hint)) {
        touch("row", false) { l, i -> l.rowOf(i) != null && l.screen.below(i).any { l.screen.nodes[it].text == "Local address" } }
        type("172.16.0.9 a")
    }.flat.mapNotNull { it.step.person }

    @Test
    fun `a page called Ping with a field for the host is nobody's chat`() {
        for (hint in listOf("Host", "Enter IP address", "Имя хоста", "Server URL")) assertWithMessage(hint).that(persons(hint)).isEmpty()
        assertThat(persons("Message")).isNotEmpty()
    }

    private fun team(day: Int, gone: Boolean = false) = Made(Day(day)) {
        page("home", "Scouting") {
            text("Scouting", id = null, box = Box(32, 148, 1048, 267))
            if (!gone) field(null, id = null, box = Box(32, 278, 1048, 396))
            text("Team Number", id = null, box = Box(32, 396, 1048, 453))
            field(null, id = null, box = Box(32, 461, 1048, 579))
            text("Event Code", id = null, box = Box(56, 587, 285, 628))
            text("Match Number", id = null, box = Box(32, 755, 1048, 826))
        }
    }

    @Test
    fun `of two fields around one name it is the one at its place, and when that is gone he is asked`() {
        val task = shown(team(0)) { type("4388") }
        val app = team(1)
        val phone = FakePhone(app, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        val field = phone.effects.filterIsInstance<RunEffect.Act>().firstNotNullOf { e -> (e.action as? Action.Write)?.let { checkNotNull(e.look).screen.nodes[it.node].box.top } }
        assertThat(field).isEqualTo(278)
        val without = FakePhone(team(1, gone = true), RunMachine()).apply { onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) } }
        without.run(task)
        assertThat(without.questions).isNotEmpty()
    }

    private fun finder(day: Int, button: String) = Made(Day(day)) {
        page("home", "Speakers") {
            text("Connect over wireless", id = "title", box = Box(60, 200, 900, 280))
            if (day > 0) text("Check that your speaker is on and the sharing of sound is enabled.", id = "help", box = Box(60, 760, 1000, 840))
            button(button, id = "fold", box = Box(60, 900, 1000, 1040))
            text("Your music, out loud", id = "foot", box = Box(60, 1200, 1000, 1280))
        }
        page("item", "Folded") { text("Folded", id = "state", box = Box(60, 200, 900, 280)) }
        press { what, _ ->
            got += what
            go("item")
        }
    }

    @Test
    fun `a new sentence doesn't stop what only folds up a part of the page`() {
        for ((name, goesOn) in listOf(
            "Hide manual setup" to true,
            "Hide advanced options" to true,
            "Show more" to true,
            "Enter address manually" to true,
            "Pay manually" to false,
            "Apply" to false,
            "Hide ads" to false,
            "Expand storage" to false,
        )) {
            val task = shown(finder(0, name)) { touch(name, false) { l, i -> l.face(i).name == name } }
            val app = finder(1, name)
            val phone = FakePhone(app, RunMachine()).apply {
                onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
                onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
            }
            phone.run(task)
            assertWithMessage(name).that(app.got.isNotEmpty()).isEqualTo(goesOn)
        }
    }

    private fun sum(hint: String, day: Int = 0) = Made(Day(day)) {
        page("home", "Numbers") {
            text("Numbers", id = "title", box = Box(60, 120, 900, 200))
            field(hint, id = "line", text = typed["line"], box = Box(60, 1500, 860, 1640))
            button("Go", id = "go", box = Box(60, 1700, 1000, 1840))
            text(got.lastOrNull() ?: "Nothing yet", id = "out", box = Box(60, 1900, 1000, 1980))
        }
        press { what, _ ->
            if (what == "Go") {
                got += "62 makes 124"
                typed.remove("line")
            }
        }
    }

    @Test
    fun `a button that takes a number out of a form is the app's own work`() {
        fun pressed(hint: String, text: String) = shown(sum(hint)) {
            type(text)
            touch("Go", false) { l, i -> l.face(i).name == "Go" }
        }.flat.last().step
        assertThat(pressed("ex: 0.25", "62").doer).isEqualTo(Doer.APP)
        assertThat(pressed("Player name", "Team one").doer).isEqualTo(Doer.APP)
        // For somebody, or nobody knows for whom and he does it himself.
        for (text in listOf("62", "See you there")) assertThat(pressed("Write a message", text).let { it.doer == Doer.USER || it.person != null }).isTrue()
    }

    @Test
    fun `a field that opens a list is no place for messages`() {
        fun isChat(hint: String, arrow: Role): Boolean {
            val whole = Box(0, 0, 1_080, 2_400)
            val nodes = listOf(
                Node(box = whole),
                Node(parent = 0, role = Role.FIELD, hint = hint, box = Box(56, 1_420, 1_052, 1_546), clickable = true, editable = true),
                Node(parent = 0, child = 1, role = arrow, description = "Open", box = Box(926, 1_420, 1_052, 1_546), clickable = true, checkable = arrow == Role.SWITCH),
            )
            return Persons.isChat(Look(Screen("com.some", width = 1_080, height = 2_400, nodes = nodes, windows = listOf(WindowInfo(WindowKind.APP, "com.some", box = whole)))))
        }
        assertThat(isChat("Translation", Role.SWITCH)).isFalse()
        assertThat(isChat("Translation", Role.BUTTON)).isTrue()
        assertThat(isChat("Message", Role.SWITCH)).isTrue()
    }

    /** A cup with "1/26" above a page full of counters. */
    private fun cups(day: Int) = Made(Day(day)) {
        page("home", "Steps") {
            text("Steps", id = null, box = Box(40, 120, 600, 220))
            group(clickable = true, box = Box(780, 150, 1_040, 270)) {
                node(Node(description = "Achievements", box = Box(800, 180, 850, 230)))
                text("${day + 1}/26", id = null, box = Box(870, 180, 1_000, 240))
            }
            listOf("Today", "This week", "This month").forEachIndexed { k, name ->
                group(clickable = true, box = Box(40, 400 + k * 300, 1_040, 660 + k * 300)) {
                    text("${day * 7 + k}", id = null, box = Box(80, 430 + k * 300, 300, 500 + k * 300))
                    text(name, id = null, box = Box(80, 520 + k * 300, 500, 590 + k * 300))
                }
            }
        }
        page("item", "Achievements") { text("All cups", id = null, box = Box(40, 120, 600, 220)) }
        press { what, _ ->
            got += what
            go("item")
        }
    }

    @Test
    fun `a button that counts how far he has come is the same one tomorrow`() {
        val task = shown(cups(0)) { touch("cup", false) { l, i -> l.screen.nodes[i].clickable && l.screen.below(i).any { l.screen.nodes[it].text == "1/26" } } }
        for (day in 1..2) {
            val app = cups(day)
            val phone = FakePhone(app, RunMachine(eye = null))
            phone.run(task)
            assertThat(phone.questions).isEmpty()
            assertThat(app.got).hasSize(1)
        }
    }

    /** Asks once whether it may look something up, and then never again. */
    private fun lookUp(day: Int, answer: String, asks: Boolean) = Made(Day(day)) {
        page("home", "Network") {
            text("Network", id = null, box = Box(40, 120, 600, 220))
            listOf("Wi-Fi", "Address", "Speed").forEachIndexed { k, name -> button(name, id = null, box = Box(40, 300 + k * 200, 1_040, 460 + k * 200)) }
        }
        page("ask", "Look up") {
            text("Look up", id = null, box = Box(100, 800, 900, 880))
            text("This sends your address to a service. Do you want to proceed?", id = null, box = Box(100, 900, 980, 1_100))
            button("Cancel", id = null, box = Box(100, 1_200, 500, 1_340))
            button(answer, id = null, box = Box(560, 1_200, 980, 1_340))
        }
        page("item", "Your address") {
            listOf("Your address", "City", "Provider", "Region").forEachIndexed { k, name -> text(name, id = null, box = Box(40, 120 + k * 120, 900, 220 + k * 120)) }
            button("Ping", id = null, box = Box(40, 800, 1_040, 960))
        }
        press { what, _ ->
            got += what
            if (what == "Address") go(if (asks) "ask" else "item")
            if (what == answer) go("item")
        }
    }

    @Test
    fun `a question between two pages that came only on the first day is left out`() {
        for (answer in listOf("Allow", "Continue", "Разрешить")) {
            val task = shown(lookUp(0, answer, asks = true)) {
                tap("Address")
                tap(answer)
                tap("Ping")
            }
            val app = lookUp(1, answer, asks = false)
            val phone = FakePhone(app, RunMachine(eye = null))
            phone.run(task)
            assertThat(phone.questions).isEmpty()
            assertThat(app.got).containsExactly("Address", "Ping").inOrder()
            val again = lookUp(2, answer, asks = true)
            FakePhone(again, RunMachine(eye = null)).run(task)
            assertThat(again.got).containsExactly("Address", answer, "Ping").inOrder()
        }
    }

    private fun folded(day: Int, open: Boolean) = Made(Day(day)) {
        this["open"] = "$open"
        page("home", "Game") {
            text("Game", id = null, box = Box(40, 120, 600, 220))
            group(clickable = true, box = Box(40, 300, 1_040, 460)) { text("Pass & play", id = null, box = Box(80, 340, 600, 420)) }
            if (this@Made["open"] == "true") {
                listOf("Rounds", "Names", "First player").forEachIndexed { k, name -> text(name, id = null, box = Box(80, 500 + k * 80, 700, 560 + k * 80)) }
                button("First to five", id = null, box = Box(80, 800, 1_000, 940))
            }
            listOf("Help", "Sound", "Colours", "Language", "Statistics", "About this game").forEachIndexed { k, name ->
                button(name, id = null, box = Box(40, 1_200 + k * 150, 1_040, 1_330 + k * 150))
            }
        }
        page("item", "Round one") { text("Go", id = null, box = Box(40, 120, 600, 220)) }
        press { what, _ ->
            got += what
            if (what == "Pass & play") this["open"] = "${this["open"] != "true"}"
            if (what == "First to five") go("item")
        }
    }

    @Test
    fun `what was left unfolded isn't folded up again`() {
        val task = shown(folded(0, open = false)) {
            touch("fold", false) { l, i -> l.face(i).name == "Pass & play" }
            tap("First to five")
        }
        for (open in listOf(true, false)) {
            val app = folded(1, open)
            val phone = FakePhone(app, RunMachine(eye = null))
            phone.run(task)
            assertThat(phone.questions).isEmpty()
            assertThat(app.got).isEqualTo(listOfNotNull("Pass & play".takeIf { !open }, "First to five"))
        }
    }

    /** Home, "Settings", "Sound", "Louder". The app opens on [at], and [throwsOut] sends him back to its first page once. */
    private fun deep(day: Int, at: String = "home", throwsOut: Boolean = false) = Made(Day(day)) {
        fun lines(title: String, vararg names: String) = page(title.lowercase(), title) {
            text(title, id = null, box = Box(40, 120, 600, 220))
            names.forEachIndexed { k, name -> button(name, id = null, box = Box(40, 300 + k * 160, 1_040, 440 + k * 160)) }
        }
        page("home", "Player") {
            text("Player", id = null, box = Box(40, 120, 600, 220))
            listOf("Albums", "Songs", "Lists", "Settings").forEachIndexed { k, name -> button(name, id = null, box = Box(40, 300 + k * 160, 1_040, 440 + k * 160)) }
        }
        lines("Settings", "Display", "Sound", "Storage", "About")
        lines("Sound", "Softer", "Louder", "Reset volume", "Test tone")
        if (at != "home") go(at)
        press { what, _ ->
            got += what
            if (what == "Sound" && throwsOut && this["thrown"] != "yes") {
                this["thrown"] = "yes"
                go("home")
            } else if (what in listOf("Settings", "Sound")) {
                go(what.lowercase())
            }
        }
    }

    @Test
    fun `thrown back to the first page it walks the same way once more`() {
        val task = shown(deep(0)) {
            tap("Settings")
            tap("Sound")
            tap("Louder")
        }
        val app = deep(1, throwsOut = true)
        val phone = FakePhone(app, RunMachine(eye = null))
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(app.got).containsExactly("Settings", "Sound", "Settings", "Sound", "Louder").inOrder()
    }

    @Test
    fun `left open two pages further it goes on from there`() {
        val task = shown(deep(0)) {
            tap("Settings")
            tap("Sound")
            tap("Louder")
        }
        val app = deep(1, at = "sound")
        val phone = FakePhone(app, RunMachine(eye = null))
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(app.got.last()).isEqualTo("Louder")
        assertThat(app.got.count { it == "Louder" }).isEqualTo(1)
    }

    /** Three games in a row. Below them stands what the chosen one is about, and only a frame shows which one it is. */
    private fun games(day: Int, chosen: String = "Slant") = Made(Day(day)) {
        val about = mapOf("Slant" to "Fill every square", "Bridges" to "Join the islands", "Balance" to "Even the scales")
        this["chosen"] = chosen
        page("home", "Games") {
            text("Games", id = null, box = Box(40, 120, 600, 220))
            about.keys.forEachIndexed { k, name -> button(name, id = null, box = Box(40, 300 + k * 160, 1_040, 440 + k * 160)) }
            text(about.getValue(this@Made["chosen"].orEmpty()), id = null, box = Box(40, 900, 1_000, 980))
            listOf("Today", "Calendar", "Help").forEachIndexed { k, name -> text(name, id = null, box = Box(40, 1_100 + k * 120, 1_000, 1_180 + k * 120)) }
        }
        press { what, _ ->
            got += what
            if (what in about) this["chosen"] = what
        }
    }

    @Test
    fun `what is chosen since yesterday needs no answer`() {
        val task = shown(games(0)) { tap("Bridges") }
        for (chosen in listOf("Bridges", "Slant")) {
            val app = games(1, chosen)
            val phone = FakePhone(app, RunMachine(eye = null))
            phone.run(task)
            assertThat(phone.questions).isEmpty()
            assertThat(app.got).containsExactly("Bridges")
        }
    }
}
