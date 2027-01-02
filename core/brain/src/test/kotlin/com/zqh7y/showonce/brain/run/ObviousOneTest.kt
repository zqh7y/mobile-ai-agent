package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** One thing on the page is most likely the one from the show. Where that can't be proven, he is asked about this one, and only once. */
class ObviousOneTest {
    private val hash = WordHash("m")

    private fun Screen.node(name: String): Int = Look(this).let { l -> nodes.indices.first { nodes[it].clickable && l.face(it).name == name } }

    private val open = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = APP, appName = "Settings"))

    /** Headlines with switches below them. [isOn] says which ones are on. */
    private class Settings(private val parts: List<Pair<String, List<String>>>, private val frame: List<String> = english, private val top: Int = 200) : World() {
        val isOn = HashSet<String>()
        var away = 0
        private var isOpen = false

        override fun screen(now: Long): Screen = if (isOpen) page() else screen("com.home") { icon("Settings") }

        fun page(): Screen = screen(APP, title = frame[0]) {
            text(frame[0], id = "title", box = Box(40, 20, 700, 80))
            text(frame[1], id = "about", box = Box(40, 90, 700, 140))
            text(frame[2], id = "hint", box = Box(40, 145, 700, 195))
            list(id = "recycler", rows = parts.sumOf { it.second.size + 1 }, box = Box(0, 200, 1_080, 2_200)) {
                var y = top - away
                for ((head, rows) in parts) {
                    if (y >= 200) text(head, id = "head", box = Box(40, y, 700, y + 60))
                    y += 100
                    for (r in rows) {
                        // Only what is inside of the list can be seen, and a row that is cut off hides its switch.
                        val box = Box(40, maxOf(200, y), 1_040, minOf(2_200, y + 160))
                        if (box.height > 40) {
                            row(id = "row", box = box) {
                                text(r, id = "name", box = Box(80, box.top, 600, minOf(box.bottom, box.top + 60)))
                                if (y + 120 <= 2_200 && y >= 200) switch(r in isOn, id = "switch", box = Box(860, y + 40, 1_000, y + 120))
                            }
                        }
                        y += 176
                    }
                }
            }
            button(frame[3], id = "help", box = Box(40, 2_230, 500, 2_360))
            button(frame[4], id = "back", box = Box(540, 2_230, 1_000, 2_360))
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> isOpen = true

                is Action.Press -> Look(on).face(a.node).name?.let {
                    note("press $it")
                    if (!isOn.remove(it)) isOn += it
                }

                is Action.Scroll -> {
                    note("scroll")
                    away = (away + if (a.forward) 400 else -400).coerceIn(0, 400)
                }

                else -> note("$a")
            }
        }
    }

    private fun switched(w: Settings, name: String, once: Boolean = false, person: String? = null): Step {
        val page = w.page()
        return Step(
            "s2",
            StepKind.SET_SWITCH,
            MarkMaker.mark(page, page.node(name), hash),
            values = StepValues(switchOn = true),
            expected = Expected(anyChange = true),
            once = once,
            person = person,
        )
    }

    private fun task(s: Step) = Task("t", "Quiet", listOf(open, s), salt = "m", hasRun = true)

    private val shown = Settings(listOf("Network" to listOf("Use Wi-Fi", "Roaming"), "Sound and look" to listOf("Dark page", "Ring")))

    private fun asked(w: Settings, s: Step, t: Task = task(s), yes: Boolean = false): FakePhone = FakePhone(w).apply {
        onAsk = { q, _ -> listOf(if (yes && q is Question.Which) RunEvent.Chosen(0, now) else RunEvent.Stop(now, StopReason.USER)) }
        run(t)
    }

    @Test
    fun `a switch below another headline is shown to him, and his answer holds`() {
        val moved = listOf("Network" to listOf("Roaming"), "Sound and look" to listOf("Dark page", "Use Wi-Fi", "Ring"))
        val step = switched(shown, "Use Wi-Fi")
        val first = Settings(moved)
        val phone = asked(first, step)
        val q = phone.questions.single() as Question.Which
        assertThat(q.nodes.map { q.look.face(it).name }).containsExactly("Use Wi-Fi")
        assertThat(first.log.filter { it.startsWith("press") }).isEmpty()

        val second = Settings(moved)
        val saved = asked(second, step, yes = true).saved
        assertThat(second.log.filter { it.startsWith("press") }).containsExactly("press Use Wi-Fi")
        // It is on already, so "this one" needs no press.
        val on = Settings(moved).apply { isOn += "Use Wi-Fi" }
        asked(on, step, yes = true)
        assertThat(on.isOn).containsExactly("Use Wi-Fi")
        val third = Settings(moved)
        assertThat(asked(third, step, checkNotNull(saved)).questions).isEmpty()
        assertThat(third.isOn).containsExactly("Use Wi-Fi")
    }

    @Test
    fun `lookalikes of a switch that moved are neither pressed nor offered`() {
        val light = switched(Settings(listOf("Kitchen" to listOf("Light", "Fan"), "Hall" to listOf("Lamp", "Heater"))), "Light")
        val twice = listOf("Hall" to listOf("Light", "Heater"), "Bedroom" to listOf("Light", "Fan"))
        val near = listOf("Kitchen" to listOf("Fan"), "Hall" to listOf("Lights out", "Lamp", "Night light"))
        val one = listOf("Kitchen" to listOf("Fan"), "Hall" to listOf("Lamp", "Light"))
        for ((name, parts, step) in listOf(
            Triple("two of them", twice, light),
            Triple("only alike", near, light),
            Triple("sends", one, light.copy(once = true)),
            Triple("for somebody", one, light.copy(person = "Anna")),
        )) {
            val w = Settings(parts)
            val phone = asked(w, step)
            assertWithMessage(name).that(w.isOn).isEmpty()
            assertWithMessage(name).that(phone.questions).hasSize(1)
            if (!step.once && step.person == null) assertWithMessage(name).that(phone.questions[0]).isInstanceOf(Question.Show::class.java)
        }
    }

    @Test
    fun `in another language the row at the same place is offered and never pressed`() {
        val step = switched(shown, "Dark page")
        val parts = listOf("Netzwerk" to listOf("WLAN nutzen", "Im Ausland"), "Ton und Bild" to listOf("Dunkle Seite", "Klingeln"))
        val w = Settings(parts, german)
        val q = asked(w, step).questions.single()
        assertThat((q as Question.Which).nodes.map { q.look.face(it).name }).containsExactly("Dunkle Seite")
        assertThat(w.isOn).isEmpty()
        // One row more, and the place says nothing.
        val longer = Settings(listOf("Netzwerk" to listOf("WLAN nutzen", "Mobil", "Im Ausland")) + parts.drop(1), german)
        assertThat(asked(longer, step).questions.single()).isInstanceOf(Question.Show::class.java)
        assertThat(longer.isOn).isEmpty()
    }

    // ---- What stands above a line of little buttons -----------------------------------------------------------------

    private fun chart(above: String, item: String = "Rain in May?"): Screen = screen(APP, title = "Chart") {
        text("Chart", id = "title", box = Box(40, 60, 700, 180))
        list(id = "page", box = Box(0, 200, 1_080, 2_200)) {
            text(item, box = Box(40, 220, 1_000, 300))
            group(box = Box(0, 320, 1_080, 560)) {
                text(above, box = Box(40, 330, 1_000, 390))
                list(box = Box(0, 420, 1_080, 550)) {
                    for ((i, t) in listOf("1H", "1D", "1W").withIndex()) switch(false, t, role = com.zqh7y.showonce.model.Role.CHECKBOX, box = Box(40 + i * 220, 420, 240 + i * 220, 550))
                }
            }
            button("Retry", box = Box(40, 700, 400, 830))
        }
    }

    private fun day(was: String, now: String): Answer = chart(was).let { s ->
        Finder().find(chart(now), Step("s1", StepKind.SET_SWITCH, MarkMaker.mark(s, s.node("1W"), hash), values = StepValues(switchOn = true)), hash)
    }

    @Test
    fun `a date or a sentence above little buttons is no headline, and a real one still is`() {
        val sentence = "The rates in this market are set by the upper bound of the range, and everything else is decided at the meeting."
        for (now in listOf("Jan 3, 2028, 5:10 AM UTC", sentence)) {
            val a = day("Nov 25, 2025, 3:10 PM UTC", now)
            assertWithMessage(now).that((a as? Answer.Found)?.node).isEqualTo(chart(now).node("1W"))
        }
        assertThat(day("Kitchen", "Bedroom")).isNotInstanceOf(Answer.Found::class.java)
        assertThat(day("Kitchen", "Jan 3, 2028, 5:10 AM UTC")).isNotInstanceOf(Answer.Found::class.java)
    }

    private fun search(hint: String?, text: String? = null, label: String = "Photos", second: String? = null): Screen = screen(APP, title = "Photos") {
        text(label, box = Box(40, 200, 400, 260))
        field(hint = hint, text = text, box = Box(40, 270, 1_040, 420))
        // What was found says something else than the empty page, and there is a button to clear it.
        text(if (text == null) "Look for some photos" else "Nothing like that here", box = Box(40, 900, 900, 960))
        if (text == null) button("Newest", box = Box(640, 1_000, 1_040, 1_100)) else button("Clear", box = Box(640, 90, 1_040, 175))
        second?.let {
            text(it, box = Box(40, 600, 400, 660))
            field(text = text, box = Box(40, 670, 1_040, 820))
        }
        button("By date", box = Box(40, 2_000, 500, 2_130))
    }

    @Test
    fun `a text from yesterday hides the hint of a field, and its label still says which one it is`() {
        val shown = search("13 April 2021")
        val step = Step("s1", StepKind.TYPE, MarkMaker.mark(shown, shown.nodes.indices.first { shown.nodes[it].editable }, hash), values = StepValues(text = "milk"))
        val left = search(null, "milk")
        assertThat((Finder().find(left, step, hash) as? Answer.Found)?.node).isEqualTo(left.nodes.indices.first { left.nodes[it].editable })
        for (other in listOf(search(null, "milk", label = "Message"), search(null, "milk", second = "Photos"))) {
            assertThat(Finder().find(other, step, hash)).isNotInstanceOf(Answer.Found::class.java)
        }
    }

    // ---- A card with several settings that the edge of the list cut ------------------------------------------------

    private fun cards(vararg all: Pair<String?, List<String>>): Screen = screen(APP, title = "More") {
        text("More", id = "title", box = Box(40, 60, 700, 180))
        list(id = "page", box = Box(0, 200, 1_080, 2_200)) {
            var y = 200
            for ((head, rows) in all) {
                group(box = Box(40, y, 1_040, y + 100 + rows.size * 160)) {
                    head?.let { text(it, box = Box(80, y + 10, 700, y + 80)) }
                    rows.forEachIndexed { i, r -> switch(false, r, box = Box(80, y + 100 + i * 160, 1_000, y + 250 + i * 160)) }
                }
                y += 140 + rows.size * 160
            }
        }
    }

    @Test
    fun `a card whose headline was out of view in the show is known by the setting above`() {
        val shown = cards(null to listOf("Plan the day", "Use priorities", "Skip questions"), "Data" to listOf("Back up", "Sync"))
        val step = Step("s1", StepKind.SET_SWITCH, MarkMaker.mark(shown, shown.node("Skip questions"), hash), values = StepValues(switchOn = true))
        assertThat(step.mark?.row?.name).isEqualTo("Plan the day")
        val whole = cards("Look" to listOf("Dark page", "Big letters"), "Workflow" to listOf("Plan the day", "Use priorities", "Skip questions"))
        assertThat((Finder().find(whole, step, hash) as? Answer.Found)?.node).isEqualTo(whole.node("Skip questions"))
        for (other in listOf(
            // The same words on another card, twice, above the setting, and only alike.
            cards("Workflow" to listOf("Plan the day", "Use priorities"), "Games" to listOf("Dark page", "Skip questions")),
            cards("Workflow" to listOf("Plan the day", "Skip questions"), "Games" to listOf("Dark page", "Skip questions")),
            cards("Workflow" to listOf("Skip questions", "Plan the day")),
            cards("Workflow" to listOf("Plan the day", "Skip all questions")),
        )) {
            assertThat(Finder().find(other, step, hash)).isNotInstanceOf(Answer.Found::class.java)
        }
    }

    private companion object {
        const val APP = "com.prefs"
        val english = listOf("Settings", "Everything about this phone", "Look for a setting", "Help", "Go back")
        val german = listOf("Einstellungen", "Alles über dieses Telefon", "Einstellung suchen", "Hilfe", "Zurück")
    }
}
