package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.StepKind
import org.junit.Test

/** The page is the same and the button is there. Only something beside it, that says nothing about it, is another one today. */
internal class SamePageOtherDayTest {
    private fun search(day: Int, suggests: String, icon: String = "Search") = Made(Day(day)) {
        page("home", "Gallery") {
            text("Gallery", id = "title", box = Box(60, 150, 900, 230))
            field(suggests, id = "", text = typed[""], box = Box(37, 296, 1043, 443))
            icon(icon, clickable = false, box = Box(69, 339, 132, 402))
            text("All your pictures", id = "all", box = Box(60, 500, 900, 560))
            text("Nothing is shared", id = "none", box = Box(60, 600, 900, 660))
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `a search that suggests something else every day is the same search`() {
        val task = shown(search(0, "September 26 2016")) { type("milk", id = "") }
        val app = search(1, "Thursday December 2020")
        val phone = FakePhone(app, RunMachine())
        assertThat(phone.run(task)).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(app.typed[""]).isEqualTo("milk")
    }

    @Test
    fun `without the magnifier another hint is another field`() {
        val task = shown(search(0, "Name of the street", icon = "Pen")) { type("milk", id = "") }
        val app = search(1, "Name of the child", icon = "Pen")
        val phone = FakePhone(app, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isNotEmpty()
    }

    /** The chosen one can't be pressed in many apps, so its name looked like a line of the question. */
    private fun theme(day: Int, chosen: String) = Made(Day(day)) {
        page("home", "Fresh") {
            window(box = Box(120, 882, 960, 1582)) {
                text("Theme", id = "title", box = Box(183, 945, 386, 1034))
                listOf("Light", "Dark").forEachIndexed { k, name ->
                    val box = Box(183, 1076 + k * 127, 897, 1203 + k * 127)
                    group(role = Role.RADIO, clickable = name != chosen, box = box) { text(name, box = Box(278, box.top + 33, 897, box.top + 95)) }
                }
                button("Cancel", id = "no", box = Box(699, 1394, 897, 1520))
            }
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `another choice stands in the window today, and the window asks the same`() {
        val task = shown(theme(0, "Light")) { touch("only", false) { l, i -> l.face(i).name == "Cancel" } }
        val app = theme(1, "Dark")
        val phone = FakePhone(app, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(app.got).containsExactly("Cancel")
    }

    /** The form stays open when the app is left, and "20" stands in it from the start. */
    private fun form(day: Int, minutes: String = "20") = Made(Day(day)) {
        typed["many"] = minutes
        page("home", "Timers") {
            text("Your timers", id = "title", box = Box(60, 200, 900, 280))
            text("Tea", id = "tea", box = Box(60, 500, 900, 580))
            text("Bread", id = "bread", box = Box(60, 700, 900, 780))
            button("New timer", id = "new", box = Box(60, 1500, 1000, 1640))
        }
        page("item", "New") {
            text("What is it for?", id = "what", box = Box(60, 200, 900, 280))
            field("Name", id = "name", text = typed["name"], box = Box(60, 400, 1000, 540))
            field("Minutes", id = "many", text = typed["many"], box = Box(60, 700, 1000, 840))
            button("Keep it", id = "keep", box = Box(60, 1900, 1000, 2040))
        }
        press { what, _ ->
            got += what
            if (what == "New timer") go("item")
        }
    }

    private fun newTimer(minutes: String = "20") = shown(form(0, minutes)) {
        touch("new", false) { l, i -> l.face(i).name == "New timer" }
        type("Soup", id = "name")
    }

    @Test
    fun `a form that was left open with what always stands in it is left`() {
        val app = form(1).apply { at = "item" }
        val phone = FakePhone(app, RunMachine())
        assertThat(phone.run(newTimer())).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(app.typed["name"]).isEqualTo("Soup")
    }

    @Test
    fun `what somebody has begun to write there is never thrown away`() {
        val app = form(1).apply {
            at = "item"
            typed["name"] = "For grandma"
        }
        val phone = FakePhone(app, RunMachine())
        phone.run(newTimer())
        assertThat(phone.questions).isNotEmpty()
    }

    @Test
    fun `what may be a code is not kept, not even as a hash`() {
        val marks = { text: String -> newTimer(text).flat.mapNotNull { it.step.mark } }
        assertThat(marks("20").flatMap { it.stood }).isNotEmpty()
        assertThat(marks("482913").flatMap { it.stood }).isEmpty()
        assertThat(marks("48 29 13").flatMap { it.stood }).isEmpty()
    }

    private fun diary(day: Int, lines: List<String>, title: String = "Diary", icons: Int = 2) = Made(Day(day)) {
        page("home", "Food") {
            group(box = Box(0, 128, 1080, 253)) {
                text(title, box = Box(173, 160, 800, 222))
                repeat(icons) { k -> icon(null, box = Box(1000 - 94 * k, 160, 1065 - 94 * k, 225)) }
            }
            lines.forEachIndexed { k, l -> text(l, box = Box(60, 400 + 200 * k, 900, 460 + 200 * k)) }
        }
        press { _, _ -> got += "${screen(now).nodes[pressed].box.left}" }
    }

    @Test
    fun `a picture without a name in a bar that stays is known by its spot`() {
        val task = shown(diary(0, listOf("Today", "Bread", "Milk", "Two eggs"))) { touch("icon", false) { l, i -> l.screen.nodes[i].box.left == 906 } }
        val other = listOf("Yesterday", "Soup", "Rice", "An apple")
        val app = diary(1, other)
        val phone = FakePhone(app, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(app.got).containsExactly("906")
        // Another bar, or one more picture in it: nobody knows which one it is.
        for (changed in listOf(diary(1, other, title = "Settings"), diary(1, other, icons = 3))) {
            val asks = FakePhone(changed, RunMachine())
            asks.run(task)
            assertThat(asks.questions).isNotEmpty()
        }
    }

    private fun tabs(day: Int, open: String, hears: Boolean = true) = Made(Day(day)) {
        page("home", "Trainer") {
            val tab = state["tab"] ?: open
            val lines = if (tab == "Settings") listOf("Language", "Sound", "About this app") else listOf("Good morning", "Your plan", "Ten steps")
            lines.forEachIndexed { k, l -> text(l, box = Box(60, 300 + 200 * k, 900, 360 + 200 * k)) }
            listOf("Home", "Settings").forEachIndexed { k, n -> button(n, id = "tab$k", box = Box(60 + 90 * k, 1100 + k * 260, 700 + 90 * k, 1230 + k * 260)) }
        }
        press { what, _ ->
            got += what
            if (hears) state["tab"] = what
        }
    }

    @Test
    fun `the page that the press opens is open already, and nobody is asked`() {
        val task = shown(tabs(0, "Home")) { touch("settings", false) { l, i -> l.face(i).name == "Settings" } }
        val phone = FakePhone(tabs(1, "Settings"), RunMachine())
        assertThat(phone.run(task)).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        // It is another page, and the press does nothing: then he is asked.
        val deaf = FakePhone(tabs(1, "Home", hears = false), RunMachine())
        deaf.run(task)
        assertThat(deaf.questions).isNotEmpty()
    }

    @Test
    fun `a suggestion that fills the field itself is one press and no typing`() {
        val app = Made(Day(0)) {
            page("home", "Choose") {
                text("What shall we settle?", id = "title", box = Box(60, 200, 900, 280))
                field("Your question", id = "q", text = typed["q"], box = Box(60, 400, 1000, 540))
                button("Who picks the movie?", id = "idea", box = Box(60, 700, 1000, 840))
            }
            press { _, _ -> typed["q"] = "Who picks the movie?" }
        }
        val task = shown(app) {
            touch("idea", false) { l, i -> l.face(i).name == "Who picks the movie?" }
            fills("q", "Who picks the movie?")
        }
        assertThat(task.flat.map { it.step.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS)
    }

    private fun quiz(day: Int, word: String, top: Int) = Made(Day(day)) {
        page("home", "Words") {
            text("Is there a difference?", id = "title", box = Box(60, 300, 900, 380))
            text(word, id = "word", box = Box(60, 2000, 900, 2080))
            listOf("Play", "Different", "Same").forEachIndexed { k, n ->
                val box = Box(435, top + 300 * k, 645, top + 210 + 300 * k)
                group(description = n, box = box) { icon(null, box = box) }
            }
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `the name of a button may stand on the frame around it`() {
        val task = shown(quiz(0, "Recken, retten", 700)) { touch("same", false) { l, i -> l.screen.nodes[i].box.top == 1300 } }
        assertThat(checkNotNull(task.flat.last().step.mark).description).isEqualTo("Same")
        val app = quiz(1, "Haus, Maus", 740)
        val phone = FakePhone(app, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(app.got).containsExactly("Same")
    }
}
