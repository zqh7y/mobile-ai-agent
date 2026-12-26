package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.screen
import org.junit.Test

/**
 * A page that was only read in part: nobody knows what stands in the rest. Whatever a second one of the same kind would turn
 * into a guess is asked, and whatever is proven by itself is pressed.
 */
class CutPageTest {
    private val hash = WordHash("test")
    private val finder = Finder()
    private var node = -1

    private fun step(kind: StepKind = StepKind.PRESS, values: StepValues = StepValues(), shown: ScreenBuilder.() -> Unit): Step {
        val s = screen(build = shown)
        return Step("s1", kind, MarkMaker.mark(s, node, hash), values = values)
    }

    /** The reader stops after two thousand things. */
    private fun part(all: ScreenBuilder.() -> Unit): Screen =
        screen(build = all).let { if (it.nodes.size > Screen.MAX_NODES) it.copy(nodes = it.nodes.take(Screen.MAX_NODES), cut = true) else it }

    private fun ScreenBuilder.rows(name: String = "Row", count: Int = 2_000, top: Int = 400) =
        repeat(count) { text("$name $it", box = Box(40, top + it, 600, top + 60 + it)) }

    private fun assertPressed(a: Answer, node: Int) = assertThat((a as? Answer.Found)?.node ?: a).isEqualTo(node)
    private fun assertAsked(a: Answer) = assertThat(a).isInstanceOf(Answer.Unsure::class.java)

    @Test
    fun `the only one that was read may have a double further down`() {
        val step = step {
            text("Orders")
            node = button("Open", id = "open", box = Box(40, 200, 400, 330))
        }
        val whole: ScreenBuilder.() -> Unit = {
            node = button("Open", id = "open", box = Box(40, 200, 400, 330))
            rows()
            button("Open", id = "open", box = Box(40, 2_200, 400, 2_330))
        }
        val now = part(whole)
        assertThat(now.cut).isTrue()
        assertAsked(finder.find(now, step, hash))
        // It is the same without an id, and when only the time was over.
        assertAsked(finder.find(now.copy(nodes = now.nodes.map { it.copy(viewId = null) }), step, hash))
        assertAsked(finder.find(now.copy(nodes = now.nodes.take(150)), step, hash))
    }

    @Test
    fun `a switch that may have a double isn't taken for done`() {
        val step = step(StepKind.SET_SWITCH, StepValues(switchOn = true)) { node = switch(checked = false, text = "Sound", id = "sound") }
        val now = part {
            node = switch(checked = true, text = "Sound", id = "sound")
            rows()
        }
        assertAsked(finder.find(now, step, hash))
        assertThat(finder.find(now.copy(cut = false), step, hash)).isEqualTo(Answer.AlreadyDone)
    }

    private fun ScreenBuilder.people(names: List<String>, button: Boolean, more: Int = 0) {
        list(id = "people", box = Box(0, 200, 1_080, 2_400)) {
            for (n in names) {
                var call = -1
                val r = row(id = "row") {
                    text(n, id = "name")
                    if (button) call = button("Call", id = "call")
                }
                if (n == "Anna" && node < 0) node = if (button) call else r
            }
            rows("Person", more, top = 2_400)
        }
    }

    @Test
    fun `a name proves it only when its list was read to the end`() {
        for (button in listOf(true, false)) {
            fun ScreenBuilder.now(more: Int) {
                node = -1
                people(listOf("Dora", "Ben", "Anna", "Cleo"), button, more)
            }
            val step = step(if (button) StepKind.PRESS else StepKind.PICK_IN_LIST) { now(0) }
            // One more Anna could come further down.
            assertAsked(finder.find(part { now(2_500) }, step, hash))
            val below = part {
                now(0)
                rows(top = 2_400)
            }
            assertThat(below.cut).isTrue()
            assertPressed(finder.find(below, step, hash), node)
        }
    }

    @Test
    fun `the second one from the top is that, whatever comes further down`() {
        val step = step(StepKind.PICK_IN_LIST, StepValues(byPosition = true)) { people(listOf("Ben", "Anna", "Cleo"), button = false) }
        node = -1
        assertPressed(finder.find(part { people(listOf("Ben", "Anna", "Cleo"), button = false, more = 2_500) }, step, hash), node)
    }

    @Test
    fun `what stands around it can stand around the next one, too`() {
        fun ScreenBuilder.card(a: String, b: String) {
            text(a, box = Box(40, 100, 500, 160))
            text(b, box = Box(40, 170, 500, 230))
            node = button("Open", id = "open", box = Box(40, 240, 400, 370))
        }
        val step = step { card("In stock", "Free delivery") }
        assertAsked(finder.find(part { card("In stock", "Free delivery").also { rows(top = 900) } }, step, hash))
    }

    @Test
    fun `the name on a card can stand on one more card`() {
        fun ScreenBuilder.card(name: String, top: Int): Int {
            var accept = -1
            group(id = "card", box = Box(20, top, 1_060, top + 300)) {
                text(name, id = "who", box = Box(40, top + 10, 500, top + 60))
                accept = button("Accept", id = "ok", box = Box(40, top + 100, 400, top + 220))
            }
            return accept
        }
        val step = step {
            node = card("Anna", 300)
            card("Ben", 700)
        }
        assertAsked(finder.find(part { card("Anna", 300).also { rows(top = 1_100) } }, step, hash))
    }

    @Test
    fun `the bar above a chat without end was read completely`() {
        fun ScreenBuilder.chat(first: Int, count: Int, bar: Boolean = true) {
            fun ScreenBuilder.call() {
                node = icon("Video call", id = "video", box = Box(900, 60, 1_020, 180))
            }
            if (bar) group(id = "bar", box = Box(0, 40, 1_080, 200)) { call() } else call()
            list(id = "messages", box = Box(0, 200, 1_080, 2_200)) { repeat(count) { text("Message ${first + it}") } }
            text("Never read", id = "end")
        }
        val step = step { chat(0, 5) }
        assertPressed(finder.find(part { chat(700, 2_500) }, step, hash), node)
        // Without a bar around it, the same thing can stand once more below the list.
        val loose = step { chat(0, 5, bar = false) }
        assertAsked(finder.find(part { chat(700, 2_500, bar = false) }, loose, hash))
        // In the list itself nothing is over yet.
        val inside = step { list(id = "messages", role = Role.GROUP) { node = button("Open", id = "open") } }
        val long = part {
            list(id = "messages", role = Role.GROUP) {
                node = button("Open", id = "open")
                repeat(2_500) { button("Message $it") }
            }
        }
        assertAsked(finder.find(long, inside, hash))
    }

    @Test
    fun `a dialog is read before the page below it`() {
        fun ScreenBuilder.dialog(rows: Int) {
            window(box = Box(100, 800, 980, 1_400)) {
                text("Save this draft?")
                node = button("Save", id = "save")
            }
            rows(count = rows)
        }
        val step = step { dialog(3) }
        val now = part { dialog(2_500) }
        assertPressed(finder.find(now, step, hash), node)
    }
}
