package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** Buttons that look the same. What tells them apart is remembered during the show, and if that is gone, the app asks. */
class LookAlikesTest {
    private val hash = WordHash("test")
    private val finder = Finder()

    private class Page(val screen: Screen, val nodes: Map<String, Int>) {
        operator fun get(name: String): Int = nodes.getValue(name)
    }

    private fun mark(p: Page, name: String): Mark = MarkMaker.mark(p.screen, p[name], hash)

    private fun find(shown: Page, name: String, now: Page, kind: StepKind = StepKind.PRESS): Answer =
        finder.find(now.screen, Step("s1", kind, mark(shown, name)), hash)

    private fun assertFound(a: Answer, now: Page, name: String) = assertThat((a as? Answer.Found)?.node).isEqualTo(now[name])

    private fun assertNotPressed(a: Answer) = assertThat(a).isNotInstanceOf(Answer.Found::class.java)

    // ---- Seats -----------------------------------------------------------------------------------------------------

    private fun hall(rows: List<String>, seats: IntRange = 1..8): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.cinema", title = "Seats") {
            text("Screen 3", id = "title")
            list(id = "hall") {
                for ((r, letter) in rows.withIndex()) {
                    val y = 400 + r * 130
                    text(letter, box = Box(0, y + 20, 60, y + 80))
                    for (n in seats) at["$letter$n"] = button("$n", id = "seat", box = Box(n * 110, y, n * 110 + 100, y + 100))
                }
            }
            button("Next", id = "next", box = Box(0, 2100, 1080, 2230))
        }
        return Page(s, at)
    }

    @Test
    fun `seat 2 in row C is not seat 2 in row A`() {
        val hall = hall(listOf("A", "B", "C", "D"))
        assertFound(find(hall, "C2", hall, StepKind.PICK_IN_LIST), hall, "C2")
    }

    @Test
    fun `the right seat is found after the rows moved`() {
        val now = hall(listOf("B", "C", "D", "E"))
        assertFound(find(hall(listOf("A", "B", "C", "D")), "C2", now, StepKind.PICK_IN_LIST), now, "C2")
    }

    @Test
    fun `a seat in a row that is gone is not replaced by one in another row`() {
        val shown = hall(listOf("A", "B", "C", "D"))
        assertNotPressed(find(shown, "C2", hall(listOf("A", "B", "D", "E")), StepKind.PICK_IN_LIST))
        assertNotPressed(find(shown, "C2", hall(listOf("A")), StepKind.PICK_IN_LIST))
    }

    @Test
    fun `the seats of a cinema are no calendar`() {
        val hall = hall(listOf("A", "B", "C", "D"))
        assertThat(CalendarPage.day(Look(hall.screen), hall["C2"])).isNull()
    }

    @Test
    fun `a month is still a calendar`() {
        var day = -1
        val s = screen("com.dates", title = "December") {
            text("December 2026")
            for (d in 1..31) {
                val x = (d % 7) * 150
                val y = 400 + (d / 7) * 140
                button("$d", id = "day", box = Box(x, y, x + 140, y + 130)).let { if (d == 25) day = it }
            }
        }
        val look = Look(s)
        assertThat(CalendarPage.day(look, day)).isEqualTo(25)
        assertThat(CalendarPage.dateOf(look, day, LocalDate.of(2026, 12, 1))).isEqualTo(LocalDate.of(2026, 12, 25))
    }

    // ---- Comments --------------------------------------------------------------------------------------------------

    /** Name, number of likes. A star behind the name: there are answers to this one. */
    private fun comments(vararg who: Pair<String, Int>, frames: Boolean = true): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.video", title = "Comments") {
            text("Comments", id = "title")
            for ((k, c) in who.withIndex()) {
                val y = 300 + k * 330
                val name = c.first.removeSuffix("*")
                fun ScreenBuilderScope.inside() {
                    b.text(name, id = "author", box = Box(40, y, 440, y + 60))
                    b.text("Nice", id = "words", box = Box(40, y + 70, 240, y + 130))
                    at["like $k"] = b.button("👍 ${c.second}", id = "like", box = Box(0, y + 150, 210, y + 270))
                    at["reply $k"] = b.button("Reply", id = "reply", box = Box(220, y + 150, 420, y + 270))
                    if (c.first.endsWith("*")) b.button("Show replies", id = "open", box = Box(430, y + 150, 800, y + 270))
                }
                if (frames) {
                    group(id = "comment", box = Box(0, y - 10, 1080, y + 300)) { ScreenBuilderScope(this).inside() }
                } else {
                    ScreenBuilderScope(this).inside()
                }
            }
        }
        return Page(s, at)
    }

    private class ScreenBuilderScope(val b: com.zqh7y.showonce.model.ScreenBuilder)

    @Test
    fun `reply to Ben goes to Ben wherever the comment is`() {
        for (frames in listOf(true, false)) {
            val now = comments("Dana" to 1, "Anna" to 30, "Ben" to 12, frames = frames)
            assertFound(find(comments("Anna" to 12, "Ben" to 3, "Lea" to 5, frames = frames), "reply 1", now), now, "reply 2")
        }
    }

    @Test
    fun `without Ben on the page nobody else gets the reply`() {
        for (frames in listOf(true, false)) {
            val shown = comments("Anna" to 12, "Ben" to 3, "Lea" to 5, frames = frames)
            assertNotPressed(find(shown, "reply 1", comments("Anna" to 12, "Lea" to 5, "Dana" to 7, frames = frames)))
            assertNotPressed(find(shown, "reply 1", comments("Anna" to 12, frames = frames)))
        }
    }

    @Test
    fun `the number of likes is not the name of the button`() {
        val shown = comments("Anna" to 12, "Ben" to 340, "Lea" to 5)
        val now = comments("Dana" to 340, "Anna" to 14, "Ben" to 355)
        assertFound(find(shown, "like 1", now), now, "like 2")
    }

    @Test
    fun `the button next to it is not its name`() {
        // The same person wrote twice, and only one of the two has answers. That says nothing tomorrow.
        val shown = comments("Ben" to 1, "Ben*" to 2, "Lea" to 3)
        assertThat(Look(shown.screen).card(shown["reply 1"])).isNull()
        assertNotPressed(find(shown, "reply 1", comments("Lea*" to 3, "Ben" to 1, "Ben" to 2)))
    }

    // ---- Icons without a name --------------------------------------------------------------------------------------

    /** One lesson: its number, its name, its mark, and a picture without any name or id. */
    private fun diary(vararg lessons: Triple<Int, String, Int?>): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.diary", title = "Diary") {
            text("Friday")
            for ((k, l) in lessons.withIndex()) {
                val y = 300 + k * 360
                group(box = Box(0, y, 1080, y + 340)) {
                    text("${l.first}", box = Box(40, y + 10, 70, y + 70))
                    text(l.second, box = Box(80, y + 10, 480, y + 70))
                    l.third?.let { text("$it", box = Box(980, y + 10, 1040, y + 70)) }
                    at[l.second] = icon(box = Box(920, y + 200, 1040, y + 320))
                }
            }
        }
        return Page(s, at)
    }

    @Test
    fun `an icon without a name belongs to the lesson above it`() {
        val shown = diary(Triple(1, "Maths", 4), Triple(2, "Music", null), Triple(3, "Reading", 5))
        val now = diary(Triple(1, "Music", 3), Triple(2, "Reading", null), Triple(3, "Maths", 2))
        assertFound(find(shown, "Music", now), now, "Music")
        assertFound(find(shown, "Reading", now), now, "Reading")
        assertNotPressed(find(shown, "Music", diary(Triple(1, "Maths", 4), Triple(2, "Reading", 5))))
    }

    @Test
    fun `a number alone is no name`() {
        val shown = diary(Triple(1, "Maths", 4), Triple(2, "Music", null), Triple(3, "Reading", 5))
        assertThat(Look(shown.screen).card(shown["Reading"])?.name).isEqualTo("Reading")
    }

    // ---- Times and amounts -----------------------------------------------------------------------------------------

    private fun lines(button: String, vararg names: String?): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.slots", title = "Slots") {
            text("Laundry")
            for ((k, n) in names.withIndex()) {
                val y = 300 + k * 200
                n?.let { text(it, box = Box(40, y + 30, 400, y + 90)) }
                at[n ?: "none"] = button(button, box = Box(800, y, 1040, y + 120))
            }
        }
        return Page(s, at)
    }

    @Test
    fun `book at 11 30 is not book at 13 00`() {
        val shown = lines("Book", "10:00 – 11:30", "11:30 – 13:00", "13:00 – 14:30")
        val now = lines("Book", "8:30 – 10:00", "10:00 – 11:30", "11:30 – 13:00")
        assertFound(find(shown, "11:30 – 13:00", now), now, "11:30 – 13:00")
        assertNotPressed(find(shown, "11:30 – 13:00", lines("Book", "10:00 – 11:30", "13:00 – 14:30")))
    }

    @Test
    fun `a distance next to only one of them is no name`() {
        val shown = lines("Go", "200 m", null)
        assertThat(Look(shown.screen).card(shown["200 m"])).isNull()
    }

    @Test
    fun `an app that hides its ids has no thing called name`() {
        val hidden = "0_resource_name_obfuscated"
        val at = HashMap<String, Int>()
        val s = screen("com.map", title = "Map") {
            for ((k, n) in listOf("Home bakery", "Corner bakery").withIndex()) {
                val y = 300 + k * 400
                group(id = hidden, box = Box(0, y, 1080, y + 380)) {
                    button(n, id = hidden, role = com.zqh7y.showonce.model.Role.TEXT, box = Box(40, y + 10, 700, y + 70))
                    text("Open until 22:30", id = hidden, box = Box(40, y + 80, 500, y + 140))
                    text(if (k == 0) "4.3 (122)" else "3.9 (80)", id = hidden, box = Box(40, y + 150, 300, y + 210))
                    at[n] = button("Call", id = hidden, box = Box(40, y + 230, 300, y + 350))
                }
            }
        }
        assertThat(Look(s).card(at.getValue("Home bakery"))?.name).isEqualTo("Home bakery")
        assertThat(Look(s).card(at.getValue("Corner bakery"))?.name).isEqualTo("Corner bakery")
    }

    // ---- The same word somewhere else --------------------------------------------------------------------------------

    private fun camera(modes: Boolean, ad: Boolean): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.camera", title = "Camera") {
            icon("Settings", box = Box(20, 100, 140, 220))
            icon("Flash", box = Box(940, 100, 1060, 220))
            if (ad) {
                text("Make films with one press", box = Box(40, 300, 700, 360))
                at["ad"] = button("Video", box = Box(40, 380, 240, 500))
            }
            if (modes) for ((k, m) in listOf("Photo", "Video", "Portrait", "Night").withIndex()) at[m] = button(m, box = Box(k * 260, 1800, k * 260 + 250, 1930))
            icon("Take a photo", box = Box(440, 2000, 640, 2200))
        }
        return Page(s, at)
    }

    @Test
    fun `the video button of an ad is not the video mode of the camera`() {
        val shown = camera(modes = true, ad = false)
        assertNotPressed(find(shown, "Video", camera(modes = false, ad = true)))
        val both = camera(modes = true, ad = true)
        assertFound(find(shown, "Video", both), both, "Video")
    }

    // ---- Two rows with the same name ---------------------------------------------------------------------------------

    private fun chats(vararg names: String): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.chat", title = "Chats") {
            text("Chats", id = "title")
            list(id = "list") {
                for ((k, n) in names.withIndex()) {
                    at["$k"] = row(id = "row") {
                        text(n, id = "name")
                        text("Hi", id = "last")
                    }
                }
            }
        }
        return Page(s, at)
    }

    @Test
    fun `there were two Annas, now only one is in view, so ask`() {
        assertNotPressed(find(chats("Anna", "Ben", "Anna"), "2", chats("Anna", "Ben", "Dana"), StepKind.PICK_IN_LIST))
    }

    @Test
    fun `the row above says nothing about which Anna it is`() {
        val shown = chats("Lea", "Anna", "Ben", "Anna")
        assertThat(mark(shown, "3").line).isNull()
        assertNotPressed(find(shown, "3", chats("Ben", "Anna", "Lea", "Anna"), StepKind.PICK_IN_LIST))
    }

    // ---- Icons with an id in the right row ---------------------------------------------------------------------------

    private fun pills(mirrored: Boolean, vararg names: String): Page {
        val at = HashMap<String, Int>()
        val s = screen("com.pills", title = "Pills") {
            list(id = "day") {
                for (n in names) {
                    row(id = "row", clickable = false) {
                        if (mirrored) at[n] = icon(id = "skip")
                        text(n, id = "pill")
                        text(if (mirrored) "after food" else "1 tablet", id = "dose")
                        if (!mirrored) at[n] = icon(id = "skip")
                    }
                }
            }
        }
        return Page(s, at)
    }

    @Test
    fun `in the right row the right id is enough`() {
        val now = pills(mirrored = true, "Iron", "Vitamin C", "Magnesium")
        assertFound(find(pills(mirrored = false, "Vitamin C", "Iron", "Magnesium"), "Iron", now), now, "Iron")
        assertNotPressed(find(pills(mirrored = false, "Vitamin C", "Iron", "Magnesium"), "Iron", pills(mirrored = false, "Vitamin C", "Magnesium")))
    }

    // ---- The mark says how many others there were ---------------------------------------------------------------------

    @Test
    fun `a button with a name of its own has no doubles`() {
        val p = camera(modes = true, ad = false)
        assertThat(mark(p, "Video").doubles).isEqualTo(0)
    }

    @Test
    fun `equal buttons with nothing next to them are counted`() {
        fun page(which: IntRange): Page {
            val at = HashMap<String, Int>()
            val s = screen("com.plus", title = "Plus") { for (k in which) at["$k"] = button("More", box = Box(40, 300 + k * 200, 300, 420 + k * 200)) }
            return Page(s, at)
        }
        val p = page(0..3)
        val m = mark(p, "1")
        assertThat(m.line).isNull()
        assertThat(m.doubles).isEqualTo(3)
        // On exactly the same page the place is enough. As soon as one is missing it isn't: the others may have moved up.
        assertFound(find(p, "1", p), p, "1")
        assertNotPressed(find(p, "1", page(0..2)))
    }

    @Test
    fun `by position it doesn't matter whose row it was`() {
        val shown = chats("Anna", "Ben", "Dana")
        val now = chats("Dana", "Lea", "Anna")
        val a = finder.find(now.screen, Step("s1", StepKind.PICK_IN_LIST, mark(shown, "0"), values = StepValues(byPosition = true)), hash)
        assertFound(a, now, "0")
    }

    /** A web page rounds up: the picture that fills it is two dots wider than the frame it lies in. */
    @Test
    fun `the finger hits the picture and not the frame around it`() {
        val whole = Box(0, 0, 1_080, 2_400)
        val more = Box(0, 0, 1_082, 2_402)
        val nodes = arrayOf(
            Node(role = Role.WEB, box = whole),
            Node(parent = 0, role = Role.IMAGE, text = "Some game", box = more, clickable = true),
        )
        val s = Screen("com.some.game", width = 1_080, height = 2_400, nodes = nodes.toList(), windows = listOf(WindowInfo(WindowKind.APP, "com.some.game", box = whole)))
        assertThat(Look(s).at(500, 900)).isEqualTo(1)
    }

    /** New apps say in an empty thing inside of it that something is a tab. */
    @Test
    fun `a bar told in two parts is a bar and no list of people`() {
        fun tab(k: Int) = Box(k * 270, 2_127, k * 270 + 255, 2_337)
        val nodes = ArrayList<Node>()
        nodes += Node(role = Role.GROUP, box = Box(0, 0, 1_080, 2_400))
        nodes += Node(parent = 0, role = Role.LIST, box = Box(0, 2_127, 1_080, 2_337), rows = 1)
        for ((k, name) in listOf("Calls", "Contacts", "Bonds", "Width").withIndex()) {
            val me = nodes.size
            nodes += Node(parent = 1, child = k, box = tab(k), clickable = true, row = 0)
            nodes += Node(parent = me, role = Role.TEXT, text = name, box = tab(k).copy(top = 2_253, bottom = 2_295))
            nodes += Node(parent = me, child = 1, role = Role.TAB, box = tab(k))
        }
        val windows = listOf(WindowInfo(WindowKind.APP, "com.calls", box = Box(0, 0, 1_080, 2_400)))
        val s = Screen("com.calls", width = 1_080, height = 2_400, nodes = Roles.joined(nodes), windows = windows)
        assertThat(Look(s).rowOf(2)).isNull()
        assertThat(s.nodes.filter { it.clickable }.map { it.role }.distinct()).containsExactly(Role.TAB)
        // One that says itself what it is stays what it is.
        val other = nodes.map { if (it.clickable) it.copy(role = Role.IMAGE) else it }
        assertThat(Roles.joined(other)).isEqualTo(other)
    }

    /** A flat one gets a margin for the finger, so the round dot in it is a little lower than the whole. */
    @Test
    fun `a card with a round dot in it is one of several, not a switch`() {
        fun role(dot: Box) = Roles.joined(
            listOf(
                Node(role = Role.GROUP, box = Box(0, 0, 1_080, 2_400)),
                Node(parent = 0, role = Role.CHECKBOX, box = Box(697, 1_902, 945, 2_028), clickable = true, checkable = true, checked = true),
                Node(parent = 1, role = Role.TEXT, text = "Dark", box = Box(823, 1_938, 903, 1_991)),
                Node(parent = 1, child = 1, role = Role.RADIO, box = dot),
            ),
        )[1].role
        assertThat(role(Box(697, 1_907, 945, 2_022))).isEqualTo(Role.RADIO)
        assertThat(role(Box(697, 1_940, 760, 2_000))).isEqualTo(Role.CHECKBOX)
    }
}
