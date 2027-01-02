package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.screen
import org.junit.Test

class FinderTest {
    private val hash = WordHash("test")
    private val finder = Finder()

    private fun step(shown: Screen, node: Int, kind: StepKind = StepKind.PRESS, after: Screen? = null, values: StepValues = StepValues()) =
        Step("s1", kind, MarkMaker.mark(shown, node, hash, after = after), values = values)

    private fun taxi(button: String = "Go online", id: String? = "go", extra: String? = null, enabled: Boolean = true): Pair<Screen, Int> {
        var go = -1
        val s = screen("com.taxi", title = "Shift") {
            text("Good morning")
            text("You are free")
            extra?.let { button(it, id = "extra") }
            go = button(button, id = id, enabled = enabled)
            icon("Settings", id = "settings")
            button("Help", id = "help")
        }
        return s to go
    }

    @Test
    fun `the same screen gives the same button`() {
        val (s, go) = taxi()
        assertThat((finder.find(s, step(s, go), hash) as Answer.Found).node).isEqualTo(go)
    }

    @Test
    fun `a moved button with another id is still found by its text`() {
        val (s, go) = taxi()
        val (now, node) = taxi(id = "a7x", extra = "Bonus week")
        assertThat((finder.find(now, step(s, go), hash) as Answer.Found).node).isEqualTo(node)
    }

    @Test
    fun `the opposite button in the same place is never pressed`() {
        val (s, go) = taxi()
        val (now, _) = taxi(button = "Go offline")
        assertThat(finder.find(now, step(s, go), hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    @Test
    fun `already online means already done`() {
        val (s, go) = taxi()
        val (after, _) = taxi(button = "Go offline")
        assertThat(finder.find(after, step(s, go, after = after), hash)).isEqualTo(Answer.AlreadyDone)
    }

    @Test
    fun `a grey button is not pressed`() {
        val (s, go) = taxi()
        val (now, _) = taxi(enabled = false)
        assertThat(finder.find(now, step(s, go), hash)).isEqualTo(Answer.NotHereYet(NotHere.DISABLED))
    }

    @Test
    fun `another app is not the place`() {
        val (s, go) = taxi()
        val other = screen("com.other") { button("Go online", id = "go") }
        assertThat(finder.find(other, step(s, go), hash)).isEqualTo(Answer.NotHereYet(NotHere.OTHER_APP))
    }

    @Test
    fun `a switch that is called like all others in the list is known by its row`() {
        var camping = -1
        fun page(says: String = "play or pause") = screen("com.noise", title = "Noise") {
            text("Presets")
            list(id = "list") {
                for (n in listOf("Beach by @sam", "Camping by @kim", "Storm by @lee")) {
                    row(id = "preset", clickable = false) {
                        val i = node(Node(role = Role.CHECKBOX, viewId = "com.noise:id/play", description = says, checkable = true, clickable = true, box = box(n)))
                        if (n.startsWith("Camping")) camping = i
                        text(n, id = "title")
                    }
                }
            }
        }
        val s = page()
        val st = step(s, camping, StepKind.SET_SWITCH, values = StepValues(switchOn = true))
        assertThat((finder.find(page(), st, hash) as Answer.Found).node).isEqualTo(camping)
        // Today the app says something else on it, and nobody has read that.
        assertThat(finder.find(page("remove for good"), st, hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    private fun box(n: String): Box = mapOf("B" to 300, "C" to 500, "S" to 700).getValue(n.take(1)).let { Box(40, it, 160, it + 120) }

    private fun chat(last: String): Pair<Screen, Int> {
        var field = -1
        val s = screen("com.web", title = "Chat") {
            text("Anna")
            text(last)
            field = field(hint = "Message", id = "message_input")
            button("Send", id = "send")
        }
        return s to field
    }

    @Test
    fun `the last message above a field isn't the name of the field`() {
        val (s, field) = chat("Happy birthday!")
        val (now, same) = chat("Where are you?")
        assertThat((finder.find(now, step(s, field, StepKind.TYPE), hash) as Answer.Found).node).isEqualTo(same)
    }

    @Test
    fun `two fields that ask for the same are told apart by what stands above them`() {
        fun trip(first: String, second: String): Pair<Screen, Int> {
            var from = -1
            val s = screen("com.trains", title = "Trip") {
                text(first)
                from = field(hint = "City", id = "city")
                text(second)
                field(hint = "City", id = "city")
            }
            return s to from
        }
        val (s, from) = trip("Leaving", "Arriving")
        val (now, wrong) = trip("Arriving", "Leaving")
        val a = finder.find(now, step(s, from, StepKind.TYPE), hash)
        assertThat((a as? Answer.Found)?.node).isNotEqualTo(wrong)
    }

    private fun chats(vararg names: String, first: String? = null): Pair<Screen, List<Int>> {
        val rows = ArrayList<Int>()
        val s = screen("com.chat", title = "Chats") {
            text("Chats", id = "toolbar_title")
            list(id = "list") {
                first?.let {
                    row(id = "row") {
                        text(it, id = "name")
                        text("Sponsored", id = "ad")
                    }
                }
                for (n in names) {
                    rows += row(id = "row") {
                        text(n, id = "name")
                        text("Hi", id = "last")
                    }
                }
            }
        }
        return s to rows
    }

    @Test
    fun `a person is found by name wherever the row is`() {
        val (s, rows) = chats("Anna", "Ben", "Dana")
        val (now, later) = chats("Mum", "Dana", "Ben", "Anna")
        val a = finder.find(now, step(s, rows[0], StepKind.PICK_IN_LIST), hash)
        assertThat((a as Answer.Found).node).isEqualTo(later[3])
    }

    @Test
    fun `a row that is only called by its day needs a question when it has moved`() {
        val (s, rows) = chats("Dec 21", "Dec 14", "Dec 7")
        val (same, again) = chats("Dec 21", "Dec 14", "Dec 7")
        assertThat((finder.find(same, step(s, rows[0], StepKind.PICK_IN_LIST), hash) as Answer.Found).node).isEqualTo(again[0])
        val (now, later) = chats("Dec 22", "Dec 21", "Dec 14")
        val a = finder.find(now, step(s, rows[0], StepKind.PICK_IN_LIST), hash) as Answer.Unsure
        assertThat(a.candidates.map { it.node }).containsExactly(later[1], later[0]).inOrder()
    }

    @Test
    fun `two people with the same name need a question`() {
        val (s, rows) = chats("Anna", "Ben", "Dana")
        val (now, _) = chats("Anna", "Ben", "Anna")
        assertThat(finder.find(now, step(s, rows[0], StepKind.PICK_IN_LIST), hash)).isInstanceOf(Answer.Unsure::class.java)
    }

    @Test
    fun `a person who is not in view is not replaced by another`() {
        val (s, rows) = chats("Anna", "Ben", "Dana")
        val (now, _) = chats("Anna K", "Ben", "Dana")
        assertThat(finder.find(now, step(s, rows[0], StepKind.PICK_IN_LIST), hash)).isEqualTo(Answer.NotHereYet(NotHere.ROW_NOT_SEEN))
    }

    @Test
    fun `first in the list is not an ad`() {
        val (s, rows) = chats("Order 1", "Order 2", "Order 3")
        val (now, later) = chats("Order 7", "Order 8", "Order 9", first = "Cheap shoes")
        val a = finder.find(now, step(s, rows[0], StepKind.PICK_IN_LIST, values = StepValues(byPosition = true)), hash)
        assertThat((a as Answer.Found).node).isEqualTo(later[0])
    }

    @Test
    fun `a switch that is already right is skipped, a wrong one is pressed`() {
        var row = -1
        fun page(on: Boolean) = screen("com.radio", title = "Radio") {
            switchRow("Notifications", checked = true)
            row = switchRow("Auto accept orders", checked = on)
            switchRow("Dark mode", checked = false)
        }
        val s = page(false)
        val st = step(s, row, StepKind.SET_SWITCH, after = page(true), values = StepValues(switchOn = true))
        assertThat(finder.find(page(true), st, hash)).isEqualTo(Answer.AlreadyDone)
        assertThat((finder.find(page(false), st, hash) as Answer.Found).node).isEqualTo(row)
    }

    @Test
    fun `a box that is only named by its description is found by that name`() {
        fun drawn(first: String, done: Boolean) = screen("com.notes", title = "Notes") {
            for ((i, n) in listOf(first, "Call the plumber").withIndex()) {
                val top = 200 + i * 140
                switch(checked = done && i == 0, text = "to-do: $n", role = Role.CHECKBOX, box = Box(0, top, 120, top + 130))
                button(n, box = Box(120, top, 1080, top + 130))
            }
        }

        fun page(first: String, done: Boolean = false) = drawn(first, done).let { s ->
            s.copy(nodes = s.nodes.map { if (it.role == Role.CHECKBOX) it.copy(text = null, description = it.text) else it })
        }
        val s = page("Water the flowers")
        val box = s.nodes.indexOfFirst { it.role == Role.CHECKBOX }
        val st = step(s, box, StepKind.SET_SWITCH, values = StepValues(switchOn = true))
        assertThat((finder.find(s, st, hash) as Answer.Found).node).isEqualTo(box)
        assertThat(finder.find(page("Water the flowers", done = true), st, hash)).isEqualTo(Answer.AlreadyDone)
        assertThat(finder.find(page("Feed the cat"), st, hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    @Test
    fun `money is never pressed even when it was shown`() {
        var pay = -1
        val s = screen("com.shop", title = "Cart") {
            text("Total ₪45.90")
            pay = button("Pay now", id = "pay")
        }
        assertThat(finder.find(s, step(s, pay), hash)).isEqualTo(Answer.Forbidden(Rule.MONEY, pay))
    }

    @Test
    fun `a tab is the same one where the row that was called like it is gone`() {
        fun page(rows: List<String>, tabs: List<String>) = screen("com.beats", title = "Settings") {
            rows.forEachIndexed { k, name -> row(box = Box(40, 300 + k * 190, 1040, 480 + k * 190)) { text(name) } }
            group(box = Box(0, 2160, 1080, 2340)) {
                tabs.forEachIndexed { k, name -> node(Node(role = Role.TAB, text = name, clickable = true, box = Box(k * 360, 2160, k * 360 + 360, 2340))) }
            }
        }
        val s = page(listOf("Metronome", "Tuner", "Notifications", "App info"), listOf("Metronome", "Tuner", "Help"))
        val tuner = s.nodes.indexOfLast { it.text == "Tuner" }
        assertThat(step(s, tuner).mark?.doubles).isEqualTo(1)
        val now = page(listOf("Practice reminder", "Loud beats"), listOf("Metronome", "Tuner", "Help"))
        assertThat((finder.find(now, step(s, tuner), hash) as? Answer.Found)?.node).isEqualTo(now.nodes.indexOfLast { it.text == "Tuner" })
        // Only the row is there, or the tab stands somewhere else.
        val row = page(listOf("Metronome", "Tuner"), listOf("Play", "Songs", "Help"))
        assertThat(finder.find(row, step(s, tuner), hash)).isNotInstanceOf(Answer.Found::class.java)
        val moved = page(listOf("Practice reminder", "Loud beats"), listOf("Songs", "Metronome", "Tuner"))
        assertThat(finder.find(moved, step(s, tuner), hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    @Test
    fun `something that covers the whole page is in the way`() {
        val (s, go) = taxi()
        val now = screen("com.taxi", title = "Shift") {
            text("Good morning")
            text("You are free")
            button("Go online", id = "go")
            icon("Settings", id = "settings")
            button("Help", id = "help")
            button("", id = "shade", box = Box(0, 0, 1080, 2400))
        }
        val answer = finder.find(now, step(s, go), hash)
        assertThat(answer).isInstanceOf(Answer.InTheWay::class.java)
        assertThat((answer as Answer.InTheWay).popup.node).isEqualTo(now.nodes.lastIndex)
    }

    @Test
    fun `an unknown window on top is in the way`() {
        val (s, go) = taxi()
        val now = screen("com.taxi", title = "Shift") {
            text("Good morning")
            text("You are free")
            button("Go online", id = "go")
            icon("Settings", id = "settings")
            button("Help", id = "help")
            window(title = "Rate us", box = Box(90, 200, 990, 1400)) {
                text("Do you like our app?")
                button("Later", id = "later")
                button("Rate", id = "rate")
            }
        }
        assertThat(finder.find(now, step(s, go), hash)).isInstanceOf(Answer.InTheWay::class.java)
    }

    @Test
    fun `an icon without a name is only pressed where nothing else changed`() {
        fun page(texts: List<String>, x: Int): Pair<Screen, Int> {
            var i = -1
            val s = screen("com.x") {
                texts.forEach { text(it) }
                i = icon(box = Box(x, 2000, x + 120, 2120))
                icon(box = Box(100, 2000, 220, 2120))
            }
            return s to i
        }
        val (s, node) = page(listOf("One", "Two", "Three"), 800)
        assertThat((finder.find(s, step(s, node), hash) as Answer.Found).node).isEqualTo(node)
        val (moved, _) = page(listOf("One", "Two", "Three"), 500)
        assertThat(finder.find(moved, step(s, node), hash)).isNotInstanceOf(Answer.Found::class.java)
        val (changed, _) = page(listOf("One", "Four", "Five"), 800)
        assertThat(finder.find(changed, step(s, node), hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    private fun voices(role: Role, vararg all: Pair<String, String>): Pair<Screen, List<Int>> {
        val rows = ArrayList<Int>()
        val s = screen("com.reader", title = "Voice") {
            list(id = "voices") {
                for ((name, about) in all) {
                    rows += group(clickable = true, description = about, role = role) {
                        text(name)
                        text("On this phone")
                    }
                }
            }
        }
        return s to rows
    }

    @Test
    fun `of choices named alike the one that says every word from the show is taken`() {
        val (s, rows) = voices(Role.RADIO, "English" to "voice a", "English" to "voice b", "English" to "voice c", "French" to "voice d")
        val (now, there) = voices(Role.RADIO, "English" to "voice c", "English" to "voice b", "English" to "voice a", "French" to "voice d")
        assertThat((finder.find(now, step(s, rows[0], StepKind.PICK_IN_LIST), hash) as Answer.Found).node).isEqualTo(there[2])
        // None of them says the same, or two do.
        val (others, _) = voices(Role.RADIO, "English" to "voice x", "English" to "voice y", "French" to "voice d")
        assertThat(finder.find(others, step(s, rows[0], StepKind.PICK_IN_LIST), hash)).isNotInstanceOf(Answer.Found::class.java)
        val (twice, _) = voices(Role.RADIO, "English" to "voice a", "English" to "voice a", "French" to "voice d")
        assertThat(finder.find(twice, step(s, rows[0], StepKind.PICK_IN_LIST), hash)).isNotInstanceOf(Answer.Found::class.java)
        // Rows that aren't choices can be people, and what stands below their names changes every day.
        val (people, them) = voices(Role.GROUP, "Anna" to "good night", "Anna" to "ok", "Ben" to "hi")
        val (today, _) = voices(Role.GROUP, "Anna" to "ok", "Anna" to "good night", "Ben" to "hi")
        assertThat(finder.find(today, step(people, them[0], StepKind.PICK_IN_LIST), hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    /** A field the way many new apps build it: the grey word in it is a text of its own. */
    private fun search(typed: String? = null) = screen("com.x") {
        group(box = Box(40, 340, 1_040, 500)) {
            if (typed == null) text("Search", box = Box(180, 400, 320, 460))
        }
        list(id = "people", box = Box(0, 540, 1_080, 2_100)) { listOf("Anna", "Ben", "Carl").forEach { row { text(it) } } }
    }.let { s -> s.copy(nodes = s.nodes.map { if (it.box == Box(40, 340, 1_040, 500)) it.copy(role = Role.FIELD, editable = true, text = typed.orEmpty()) else it }) }

    @Test
    fun `a grey word in a field is its hint and nobody's name`() {
        val look = Look(search())
        val field = look.screen.nodes.indexOfFirst { it.editable }
        assertThat(look.face(field).hint).isEqualTo("Search")
        assertThat(SentText.isSearch(look, field)).isTrue()
        assertThat(Persons.heading(look)).isNull()
        assertThat(look.writtenText()).isFalse()
        assertThat(Look(search("milk")).writtenText()).isTrue()
    }

    @Test
    fun `a wheel at the end of the bar is nobody, in any language, and a picture at its beginning may be somebody`() {
        fun page(x: Int) = screen("com.x") {
            group(clickable = true, box = Box(x, 170, x + 126, 296)) {
                node(Node(description = "\u8bbe\u7f6e", box = Box(x + 30, 200, x + 96, 266)))
            }
            text("Welcome", box = Box(300, 1_100, 700, 1_180))
        }
        assertThat(Persons.leftOpen(Look(page(906)))).isNull()
        assertThat(Persons.leftOpen(Look(page(40)))).isEqualTo("\u8bbe\u7f6e")
    }

    @Test
    fun `a tile is called what stands on it in big letters, not like a number in its little drawing`() {
        fun tiles(vararg names: String) = Look(
            screen("com.x") {
                names.forEachIndexed { k, name ->
                    val x = 60 + k * 500
                    group(clickable = true, box = Box(x, 400, x + 460, 660)) {
                        text("5", box = Box(x + 40, 420, x + 54, 450))
                        text("Sudoku", box = Box(x + 200, 480, x + 300, 512))
                        text(name, box = Box(x + 100, 580, x + 300, 640))
                    }
                }
            },
        )
        val look = tiles("Classic", "Arcade")
        val shown = look.screen.nodes.indices.filter { look.screen.nodes[it].clickable }
        assertThat(shown.map { look.face(it).name }).containsExactly("Classic", "Arcade").inOrder()

        // A day of a calendar is in big letters itself, and beside a line of the same size a number stays what it was.
        fun name(number: Box, word: Box) = Look(
            screen("com.x") {
                group(clickable = true, box = Box(40, 400, 500, 700)) {
                    text("28", box = number)
                    text("Monday", box = word)
                }
            },
        ).let { l -> l.face(l.screen.nodes.indexOfFirst { it.clickable }).name }
        assertThat(name(Box(60, 420, 160, 520), Box(60, 540, 260, 590))).isEqualTo("28")
        assertThat(name(Box(60, 420, 120, 480), Box(140, 420, 360, 480))).isEqualTo("28")
    }

    @Test
    fun `a chat with a count is called by its name, also when the message below it needs two lines`() {
        val look = Look(
            screen("com.chat") {
                group(clickable = true, box = Box(0, 400, 1_080, 640)) {
                    text("Anna", box = Box(200, 420, 380, 480))
                    text("2", box = Box(980, 430, 1_010, 470))
                    text("Are you coming tonight? We begin at eight and there is cake", box = Box(200, 490, 900, 620))
                }
            },
        )
        assertThat(look.face(look.screen.nodes.indexOfFirst { it.clickable }).name).isEqualTo("Anna")
    }

    @Test
    fun `a page with an empty text on it can be read for what the app is for`() {
        val s = screen("com.x", title = "Settings") {
            text("...")
            text("\u200b")
            text("Notes")
        }
        MoneyApps().seen(Look(s))
    }

    /** Two buttons that only show a picture. On the very page of the show it is the one at the same place, and on a changed one nobody knows. */
    @Test
    fun `without a name the place counts when every word on the page is the same`() {
        fun page(third: String) = screen("com.sounds", title = "Sounds") {
            for (t in listOf("Listen", "Is it the same person?", "Different", "Same", third)) text(t, box = Box(40, 100, 700, 160))
            icon(null, box = Box(400, 1_600, 520, 1_720))
            icon(null, box = Box(560, 1_600, 680, 1_720))
        }
        val hash = WordHash("same")
        val shown = page("13 of 20")
        val second = shown.nodes.indexOfLast { it.clickable }
        val step = Step("s", StepKind.PRESS, MarkMaker.mark(shown, second, hash))
        val same = Finder().find(shown, step, hash)
        assertThat(same).isInstanceOf(Answer.Found::class.java)
        assertThat((same as Answer.Found).node).isEqualTo(second)
        assertThat(Finder().find(page("Delete them?"), step, hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    @Test
    fun `the shelf of favourites is no row itself, and doesn't compete with the first thing on it`() {
        var ping = -1
        val page = screen("com.tools", title = "Tools") {
            list(box = Box(0, 300, 1080, 2300)) {
                text("Favorites", box = Box(42, 1354, 886, 1395))
                list(box = Box(42, 1469, 1038, 1651)) {
                    for ((i, name) in listOf("Ping", "Scan", "Lookup").withIndex()) {
                        val n = row(box = Box(42 + 231 * i, 1469, 252 + 231 * i, 1651)) { text(name, box = Box(100 + 231 * i, 1580, 200 + 231 * i, 1619)) }
                        if (i == 0) ping = n
                    }
                }
                text("Recent", box = Box(42, 1704, 1038, 1745))
                list(box = Box(42, 1777, 1038, 1959)) {
                    row(box = Box(42, 1777, 252, 1959)) { text("My address", box = Box(96, 1888, 198, 1927)) }
                }
            }
        }
        assertThat(finder.find(page, step(page, ping, StepKind.PICK_IN_LIST), hash)).isInstanceOf(Answer.Found::class.java)
    }

    @Test
    fun `a row with a date and a size is called what its title says, when that is only read aloud`() {
        fun page(titles: List<String>) = screen("com.radio", title = "Radio") {
            list(id = "episodes") {
                for (title in titles) {
                    row {
                        node(Node(role = Role.IMAGE, description = title, box = Box(74, 500, 85, 700)))
                        text("Dec 26, 2026")
                        text("44 MB")
                        text("00:46:07")
                    }
                }
            }
        }
        fun rows(s: Screen) = Look(s).let { l -> l.rows(s.nodes.indexOfFirst { it.role == Role.LIST }) }
        val shown = page(listOf("The person", "The player", "The manager"))
        assertThat(rows(shown).map { it.name }).containsExactly("The person", "The player", "The manager").inOrder()
        val player = step(shown, rows(shown)[1].node, StepKind.PICK_IN_LIST)
        val later = page(listOf("The son", "The person", "The player", "The manager"))
        assertThat((finder.find(later, player, hash) as Answer.Found).node).isEqualTo(rows(later)[2].node)
    }

    /** A card, and far below it a check box with the same name. What is new stands at the top, every day another thing. */
    private fun games(new: String, others: List<String>, hasBox: Boolean): Pair<Screen, Int> {
        var game = -1
        val s = screen("com.games", title = "Games") {
            text(new, box = Box(60, 100, 900, 180))
            others.forEachIndexed { k, t -> text(t, box = Box(60, 300 + k * 60, 900, 350 + k * 60)) }
            game = button("Slant", box = Box(60, 700, 500, 1200))
            if (hasBox) switch(false, "Slant", role = Role.CHECKBOX, box = Box(60, 1900, 300, 2000))
        }
        return s to game
    }

    private val lines = listOf("A diagonal in every square", "No loops", "Notan", "Akari", "Towers", "Bridges")

    @Test
    fun `the box with the name of a card is gone, and nothing around the button changed`() {
        val (shown, game) = games("Lines and squares", lines, hasBox = true)
        val (now, same) = games("A ball of hexagons", lines, hasBox = false)
        assertThat((finder.find(now, step(shown, game), hash) as Answer.Found).node).isEqualTo(same)
    }

    @Test
    fun `the box with the name of a card is gone, and the lines beside the button are others`() {
        val (shown, game) = games("Lines and squares", lines, hasBox = true)
        val (now, _) = games("Lines and squares", lines.dropLast(2) + listOf("A bridge between islands", "No crossings"), hasBox = false)
        assertThat(finder.find(now, step(shown, game), hash)).isInstanceOf(Answer.Unsure::class.java)
    }

    /** Pages that throw everything into one heap also have empty boxes in it, with something to read inside. */
    @Test
    fun `a page with an empty box in its list can be read`() {
        var go = -1
        val s = screen("com.heap", title = "Heap") {
            list(id = "heap", box = Box(0, 200, 1080, 2000)) {
                row(box = Box(0, 300, 0, 300)) { text("Inside", box = Box(60, 320, 400, 380)) }
                go = button("Go", box = Box(60, 500, 400, 600))
                button("Other", box = Box(600, 900, 900, 1000))
            }
        }
        assertThat(Look(s).rowOf(go - 1)).isNull()
    }
}
