package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** The table of section 6.2, row by row: what came in, and what it becomes. */
class ShownStepsAcceptanceTest : WatchAcceptanceTest() {
    private var go = 0
    private fun shift(word: String = "Go online") = screen(APP, title = "Shift") {
        text("Good morning")
        go = button(word, id = "go")
        text("Four hours today")
        text("Zone north")
    }

    private var row = 0
    private var knob = 0

    /** A settings page. With [twoTargets] the switch is pressed by itself, and the row leads to a page of its own. */
    private fun options(on: Boolean, twoTargets: Boolean) = screen(APP, title = "Settings") {
        text("Connections")
        row = switchRow("Hotspot", checked = on, id = "hotspot")
        knob = row + 2
        text("Version 3")
        text("About this app")
    }.let { s -> if (twoTargets) s.copy(nodes = s.nodes.mapIndexed { i, n -> if (i == knob) n.copy(clickable = true) else n }) else s }

    private val hotspotPage = screen(APP, title = "Hotspot") {
        text("Name of the network")
        text("Pixel of Dana")
        text("Turn off by itself")
        button("Change the name", id = "change")
    }

    @Test
    fun `an app from the home screen, and another one from a notification`() {
        assertThat(show { finger(shift()) }.line()).isEqualTo("open($APP)")
        val shade = screen("com.android.systemui", title = "Notifications") { button("Example: your shift begins") }
        val other = screen(OTHER, title = "Other") {
            text("Something else")
            button("Next")
        }
        val both = show {
            finger(shift())
            see(shade, 2_000)
            finger(other)
        }
        assertThat(both.line()).isEqualTo("open($APP) open($OTHER)")
    }

    @Test
    fun `a button`() {
        val s = show {
            finger(shift())
            press(go, shift("Go offline"))
        }
        assertThat(s.line()).isEqualTo("open($APP) press(Go online)")
    }

    @Test
    fun `a switch, with what it is after the press`() {
        for (before in listOf(false, true)) {
            val s = show {
                finger(options(before, twoTargets = false))
                press(row, options(!before, twoTargets = false))
            }
            expect.that(s.line()).isEqualTo("open($APP) switch(Hotspot=${!before})")
        }
        val alone = show {
            finger(options(on = true, twoTargets = true))
            press(knob, options(on = false, twoTargets = true))
        }
        expect.withMessage("the switch itself").that(alone.steps().last().values.switchOn).isFalse()
    }

    @Test
    fun `a row that opens a page of its own is not the switch in it`() {
        val s = show {
            finger(options(on = true, twoTargets = true))
            press(row, hotspotPage)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(Hotspot)")
    }

    @Test
    fun `an alarm that is opened is not turned off`() {
        var seven = 0
        fun alarms(on: Boolean) = screen(APP, title = "Alarms") {
            text("Alarms")
            list(id = "alarms") {
                row(id = "alarm") {
                    text("09:30 Weekend", id = "time")
                    switch(checked = true, id = "on")
                }
                seven = row(id = "alarm") {
                    text("07:00 Work", id = "time")
                    switch(checked = on, id = "on")
                }
            }
        }
        val edit = screen(APP, title = "Edit alarm") {
            text("Every weekday")
            text("Sound")
            text("Snooze ten minutes")
            button("Save")
        }
        val s = show {
            finger(alarms(on = true))
            press(seven, edit)
        }
        expect.that(s.steps().last().kind).isEqualTo(StepKind.PICK_IN_LIST)
        // The next day this alarm is off. It still has to be opened, or the steps after it stand on the wrong page.
        expect.withMessage("what a run does then").that((s.lastStepOn(alarms(on = false)) as? Answer.Found)?.node).isEqualTo(seven)
    }

    @Test
    fun `a row of a list or a grid, with its name and its position`() {
        for (role in listOf(Role.LIST, Role.GRID)) {
            var ben = 0
            val people = screen(APP, title = "People") {
                list(id = "people", role = role) {
                    for (n in listOf("Anna", "Ben", "Dana")) {
                        val r = row(id = "person") { text(n, id = "name") }
                        if (n == "Ben") ben = r
                    }
                }
            }
            val s = show {
                finger(people)
                press(ben, screen(APP, title = "Ben") { text("Ben") })
            }
            val step = s.steps().last()
            expect.withMessage("%s", role).that(step.kind).isEqualTo(StepKind.PICK_IN_LIST)
            expect.withMessage("%s", role).that(step.mark?.row?.name to step.mark?.row?.position).isEqualTo("Ben" to 1)
        }
    }

    /** A month as every phone shows it. December 2026 begins on a Tuesday, January 2027 on a Friday. */
    private fun month(
        vararg headings: String,
        blanks: Int,
        days: Int,
        before: List<Int> = emptyList(),
        after: List<Int> = emptyList(),
        aloud: (Int) -> String? = { null },
    ): Pair<Screen, List<Int>> {
        val cells = ArrayList<Int>()
        val s = screen(APP, title = "Pick a date") {
            headings.forEach { text(it) }
            val shown = List(blanks) { before.getOrNull(it) } + (1..days) + after
            shown.forEachIndexed { k, d ->
                val box = Box(40 + k % 7 * 140, 700 + k / 7 * 140, 170 + k % 7 * 140, 830 + k / 7 * 140)
                if (d != null) cells += button("$d", description = aloud(d), box = box)
            }
            button("OK", box = Box(800, 1_900, 1_000, 2_030))
        }
        return s to cells
    }

    private fun dateOf(page: Pair<Screen, List<Int>>, cell: Int): String? = show {
        finger(page.first)
        press(page.second[cell])
    }.steps().last().let { if (it.kind == StepKind.PICK_DATE) it.values.date else "${it.kind}" }

    @Test
    fun `today and another day in a calendar`() {
        val december = month("December 2026", blanks = 1, days = 31)
        assertThat(dateOf(december, 24)).isEqualTo("2026-12-25")
        assertThat(dateOf(december, 27)).isEqualTo("2026-12-28")
        assertThat(dateOf(month("January 2027", blanks = 4, days = 31), 4)).isEqualTo("2027-01-05")
    }

    @Test
    fun `the chosen day stands above the month that is open`() {
        // The date picker of most Android apps: today at the top in large letters, below it the month the user turned to.
        val page = month("Fri, Dec 25", "January 2027", blanks = 4, days = 31)
        assertThat(dateOf(page, 4)).isEqualTo("2027-01-05")
    }

    @Test
    fun `a day that says itself which month it belongs to`() {
        // Android's own date picker only draws the name of the open month. What every day says aloud has it.
        val page = month("Fri, Dec 25", blanks = 4, days = 31) { "%02d January 2027".format(it) }
        assertThat(dateOf(page, 4)).isEqualTo("2027-01-05")
    }

    @Test
    fun `a day of the next month in the last row`() {
        val page = month("December 2026", blanks = 1, days = 31, before = listOf(30), after = listOf(1, 2, 3))
        // Cells: the 30th of November, 31 days of December, and then January.
        expect.that(dateOf(page, 33)).isNotEqualTo("2026-12-02")
        val again = show {
            finger(page.first)
            press(page.second[33])
        }.lastStepOn(page.first)
        expect.withMessage("the 2nd of December instead").that((again as? Answer.Found)?.node).isNotEqualTo(page.second[2])
    }

    private var title = 0
    private var note = 0
    private fun form(first: String? = null, second: String? = null) = screen(APP, title = "New note") {
        title = field(hint = "Title", id = "title", text = first)
        note = field(hint = "Note", id = "note", text = second)
        text("Nobody else can read this")
        text("Saved on this phone")
    }

    @Test
    fun `letters become one step per field, with the last text`() {
        val s = show {
            finger(form())
            press(title)
            type(title, "Milk")
            press(note)
            type(note, "Two bottles")
            see(form("Milk", "Two bottles"))
        }
        assertThat(s.line()).isEqualTo("open($APP) type(Milk) type(Two bottles)")
    }

    @Test
    fun `a typo that is corrected with a finger in the same field is still one step`() {
        val s = show {
            finger(form())
            press(title)
            type(title, "Helo")
            see(form("Helo"))
            press(title)
            type(title, "lo", there = "Hel")
            see(form("Hello"))
        }
        assertThat(s.line()).isEqualTo("open($APP) type(Hello)")
    }

    private var search = 0
    private fun shop(typed: String? = null, keyboard: Boolean = false, loading: Boolean = false, results: List<String> = emptyList()): Screen =
        screen(APP, title = "Shop") {
            search = field(hint = "Search the shop", id = "search", text = typed)
            if (loading) node(Node(role = Role.PROGRESS, box = Box(480, 1_000, 600, 1_120)))
            if (results.isEmpty() && !loading) listOf("Offers of the week", "Fruit", "Bread", "Your lists").forEach { text(it) }
            results.forEach { button(it) }
            if (keyboard) keyboard()
        }

    private val found = listOf("Milk of the farm", "Oat drink", "Rice drink", "Chocolate drink", "Almond drink")

    @Test
    fun `the search key of the keyboard`() {
        val s = show {
            finger(shop())
            press(search, shop(keyboard = true))
            type(search, "milk")
            see(shop("milk", keyboard = true))
            finger(shop("milk", results = found))
        }
        assertThat(s.line()).isEqualTo("open($APP) type(milk) enter")
    }

    @Test
    fun `the search key, and the results come a moment later`() {
        val s = show {
            finger(shop())
            press(search, shop(keyboard = true))
            type(search, "milk")
            see(shop("milk", keyboard = true))
            finger(shop("milk", loading = true))
            see(shop("milk", results = found))
        }
        assertThat(s.line()).isEqualTo("open($APP) type(milk) enter")
    }

    @Test
    fun `scrolling and then a press is only the press`() {
        val s = show {
            finger(shift())
            scroll(shift())
            move(500, 1_800, 500, 700, shift())
            press(go, shift("Go offline"))
        }
        assertThat(s.line()).isEqualTo("open($APP) press(Go online)")
    }

    private fun feed(n: Int) = screen(APP, title = "Feed") {
        node(Node(role = Role.PAGER, scrollable = true, box = Box(0, 0, 1_080, 2_400)))
        text("Video number $n", box = Box(40, 1_900, 700, 1_960))
        text("by somebody", box = Box(40, 1_980, 700, 2_040))
    }

    @Test
    fun `fast swipes in a pager`() {
        val s = show(hiding = setOf(APP)) {
            finger(feed(1))
            move(500, 1_800, 500, 500, feed(2))
            move(500, 1_800, 500, 500, feed(3))
        }
        assertThat(s.line()).isEqualTo("open($APP) swipe(UP) swipe(UP)")
    }

    @Test
    fun `the same event twice, clicks of the app itself and keys of the keyboard are nothing`() {
        val s = show {
            finger(form())
            press(title)
            type(title, "Milk")
            see(form("Milk"))
            byItself(note)
        }
        expect.that(s.line()).isEqualTo("open($APP) type(Milk)")
        val twice = show {
            finger(shift())
            press(go)
            byItself(go, after = 20)
            see(shift("Go offline"))
        }
        expect.that(twice.line()).isEqualTo("open($APP) press(Go online)")
    }

    @Test
    fun `a password and a code belong to the user`() {
        var field = 0
        val login = screen(APP, title = "Sign in") { field = field(hint = "Password", id = "field", password = true) }
        val password = show {
            finger(login)
            press(field)
            type(field, "secret", password = true)
        }.steps().last()
        expect.that(password.values.yourTurn).isEqualTo(YourTurnReason.PASSWORD)
        expect.that(password.values.text).isNull()
        val sms = screen(APP, title = "Sign in") { field = field(hint = "Code from SMS", id = "field") }
        val code = show {
            finger(sms)
            press(field)
            type(field, "482913")
        }.steps().last()
        expect.that(code.values.yourTurn).isEqualTo(YourTurnReason.CODE)
        expect.that(code.toString()).doesNotContain("482913")
    }

    @Test
    fun `one big drawing without any names`() {
        val game = screen(APP, title = "Game") { node(Node(role = Role.GROUP, clickable = true, box = Box(0, 0, 1_080, 2_400))) }
        val s = show(hiding = setOf(APP)) {
            finger(game)
            touch(300, 900, game)
        }
        val step = s.steps().last()
        assertThat(step.kind).isEqualTo(StepKind.PRESS_PLACE)
        assertThat(checkNotNull(step.values.x)).isWithin(0.01f).of(300f / 1_080)
        assertThat(checkNotNull(step.values.y)).isWithin(0.01f).of(900f / 2_400)
    }

    @Test
    fun `back and home`() {
        val s = show {
            finger(shift())
            press(go, hotspotPage)
            key(Key.BACK)
            see(shift())
            key(Key.HOME)
            see(home)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(Go online) back")
    }
}
