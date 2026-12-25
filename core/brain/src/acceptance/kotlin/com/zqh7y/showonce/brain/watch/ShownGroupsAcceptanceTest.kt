package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/**
 * Groups of the same steps (section 6.2): "a part that repeats with only the row (and maybe the text) being different. If
 * the repeats are not clearly the same, keep plain steps." Whatever is put together, what is done must stay what was shown.
 */
class ShownGroupsAcceptanceTest : WatchAcceptanceTest() {
    /** Everything a person would say about a step: what, where, in which row, and for whom. */
    private fun says(s: Step): String {
        val v = s.values
        return listOf(s.kind, s.mark?.name, s.mark?.row?.name, s.mark?.label, v.text, v.date, v.switchOn, v.appPackage, s.person).joinToString("/")
    }

    private fun task(steps: List<Step>): Task = Groups.group(steps).let { (s, g) -> Task("t", "Task", s, g) }

    /** Puts the steps together and takes them apart again. */
    private fun assertStaysTheSame(steps: List<Step>): Task = task(steps).also { t ->
        assertWithMessage("what is done, compared with what was shown").that(t.flat.map { says(it.step) }).isEqualTo(steps.map(::says))
    }

    private class Page(val screen: Screen, val node: Map<String, Int>)

    private fun rows(title: String, names: List<String>, button: String? = null): Page {
        val found = HashMap<String, Int>()
        val s = screen(APP, title = title) {
            text(title, id = "title")
            list(id = "list") {
                for (n in names) {
                    var inside = -1
                    val r = row(id = "row", clickable = button == null) {
                        text(n, id = "name")
                        if (button != null) inside = button(button, id = "do")
                    }
                    found[n] = if (button == null) r else inside
                }
            }
        }
        return Page(s, found)
    }

    private val people = rows("Chats", listOf("Anna", "Ben", "Dana", "Mia"))
    private var field = 0
    private var send = 0
    private fun chat(name: String, typed: String? = null, sent: String? = null) = screen(APP, title = "Chat") {
        text(name, id = "contact", box = Box(180, 90, 700, 160))
        list(id = "messages", box = Box(0, 320, 1_080, 2_100)) { row(id = "bubble", clickable = false) { text(sent ?: "Hi there", id = "body") } }
        field = field(hint = "Message", id = "entry", text = typed, box = Box(40, 2_180, 900, 2_300))
        send = icon("Send", id = "send", box = Box(920, 2_180, 1_040, 2_300))
    }

    private fun Showing.writes(name: String, text: String, back: Boolean = true) {
        press(people.node.getValue(name), chat(name))
        press(field)
        type(field, text)
        see(chat(name, typed = text))
        press(send, chat(name, sent = text))
        if (back) {
            key(Key.BACK)
            see(people.screen)
        }
    }

    @Test
    fun `three friends, everybody keeps his own text`() {
        val steps = show {
            finger(people.screen)
            writes("Anna", "Keep the streak")
            writes("Ben", "Keep our streak")
            writes("Dana", "Keep the streak", back = false)
        }.steps()
        val t = assertStaysTheSame(steps)
        assertThat(t.groups.single().members.map { it.name }).containsExactly("Anna", "Ben", "Dana").inOrder()
    }

    @Test
    fun `two friends, and one of them gets something more`() {
        val steps = show {
            finger(people.screen)
            writes("Anna", "Good morning", back = false)
            press(field)
            type(field, "And don't forget the keys")
            see(chat("Anna", typed = "And don't forget the keys"))
            press(send, chat("Anna", sent = "And don't forget the keys"))
            key(Key.BACK)
            see(people.screen)
            writes("Ben", "Good morning")
        }.steps()
        assertStaysTheSame(steps)
    }

    @Test
    fun `a button in another row each time`() {
        val kinds = rows("Kinds of food", listOf("Dairy", "Bakery", "Fruit"))
        val dairy = rows("Dairy", listOf("Milk", "Butter"), button = "Add")
        val bakery = rows("Bakery", listOf("Rolls", "Rye bread"), button = "Add")
        val steps = show {
            finger(kinds.screen)
            press(kinds.node.getValue("Dairy"), dairy.screen)
            press(dairy.node.getValue("Milk"))
            see(dairy.screen)
            key(Key.BACK)
            see(kinds.screen)
            press(kinds.node.getValue("Bakery"), bakery.screen)
            press(bakery.node.getValue("Rye bread"))
            see(bakery.screen)
            key(Key.BACK)
            see(kinds.screen)
        }.steps()
        assertThat(steps.mapNotNull { it.mark?.row?.name }).containsExactly("Dairy", "Milk", "Bakery", "Rye bread").inOrder()
        assertStaysTheSame(steps)
    }

    /** A page where every line has a nameless plus beside it. */
    private fun counters(title: String, names: List<String>): Page {
        val found = HashMap<String, Int>()
        val s = screen(APP, title = title) {
            text(title, id = "title")
            names.forEachIndexed { k, n ->
                text(n, box = Box(40, 400 + k * 200, 600, 480 + k * 200))
                found[n] = icon(id = "plus", box = Box(700, 380 + k * 200, 820, 500 + k * 200))
            }
        }
        return Page(s, found)
    }

    @Test
    fun `a plus next to another word each time`() {
        val kinds = rows("Kinds of food", listOf("Dairy", "Bakery"))
        val dairy = counters("Dairy", listOf("Milk", "Butter"))
        val bakery = counters("Bakery", listOf("Rolls", "Rye bread"))
        val steps = show {
            finger(kinds.screen)
            press(kinds.node.getValue("Dairy"), dairy.screen)
            press(dairy.node.getValue("Milk"))
            see(dairy.screen)
            key(Key.BACK)
            see(kinds.screen)
            press(kinds.node.getValue("Bakery"), bakery.screen)
            press(bakery.node.getValue("Rye bread"))
            see(bakery.screen)
            key(Key.BACK)
            see(kinds.screen)
        }.steps()
        assertStaysTheSame(steps)
    }

    @Test
    fun `pages inside each other are not the same thing for two rows`() {
        val settings = rows("Settings", listOf("Network", "Sound", "Display"))
        val sound = rows("Sound", listOf("Volume", "Do not disturb"))
        val quiet = rows("Do not disturb", listOf("People", "Alarms"))
        val steps = show {
            finger(settings.screen)
            press(settings.node.getValue("Sound"), sound.screen)
            press(sound.node.getValue("Do not disturb"), quiet.screen)
        }.steps()
        // "For Sound and Do not disturb:" says nothing. One lies inside the other.
        assertThat(task(steps).groups).isEmpty()
    }

    @Test
    fun `turned on for one and off for the other is not the same`() {
        fun page(name: String, on: Boolean) = screen(APP, title = name) {
            text(name, id = "contact")
            field = switchRow("Mute", checked = on, id = "mute")
            text("Media")
            text("Shared with you")
        }
        val steps = show {
            finger(people.screen)
            press(people.node.getValue("Anna"), page("Anna", on = false))
            press(field, page("Anna", on = true))
            key(Key.BACK)
            see(people.screen)
            press(people.node.getValue("Ben"), page("Ben", on = true))
            press(field, page("Ben", on = false))
            key(Key.BACK)
            see(people.screen)
        }.steps()
        assertThat(assertStaysTheSame(steps).groups).isEmpty()
    }

    @Test
    fun `calling one and blocking the other is not the same`() {
        fun page(name: String) = screen(APP, title = name) {
            text(name, id = "contact")
            field = button("Mute", id = "mute")
            send = button("Unmute", id = "unmute")
        }
        val steps = show {
            finger(people.screen)
            press(people.node.getValue("Anna"), page("Anna"))
            press(field)
            see(page("Anna"))
            key(Key.BACK)
            see(people.screen)
            press(people.node.getValue("Ben"), page("Ben"))
            press(send)
            see(page("Ben"))
            key(Key.BACK)
            see(people.screen)
        }.steps()
        assertThat(assertStaysTheSame(steps).groups).isEmpty()
    }
}
