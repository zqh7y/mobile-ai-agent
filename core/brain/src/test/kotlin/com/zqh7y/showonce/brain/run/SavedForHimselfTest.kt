package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** A list of his own. [button] ends the form, and a short line says so for a moment, unless it [isMissed]. */
private class Shelf(private val button: String, private val isMissed: Boolean) : World() {
    val kept = ArrayList<String>().apply { add("Wind the clock") }
    private var page = "launcher"
    private var draft = ""
    private var says = false
    private var field = -1
    private val presses = HashMap<Int, () -> Unit>()

    override fun screen(now: Long): Screen {
        presses.clear()
        if (page == "launcher") return screen("com.home", title = "Home") { button("Shelf") }
        return screen("org.shelf", title = null) {
            if (page == "list") {
                text("Shelf", "title", box = Box(40, 120, 700, 200))
                presses[button("Another one", "another", box = Box(720, 110, 1050, 210))] = { page = "form" }
                kept.forEachIndexed { k, name -> text(name, "name", box = Box(40, 300 + k * 140, 1040, 400 + k * 140)) }
                if (says) text("It stands on the shelf", "notice", box = Box(40, 2150, 1040, 2250))
            } else {
                text("What is it?", "title", box = Box(40, 120, 700, 200))
                field = field("Name", "field", draft.ifEmpty { null }, box = Box(40, 300, 1040, 420))
                presses[button(this@Shelf.button, "end", box = Box(720, 500, 1050, 620))] = {
                    kept += draft
                    draft = ""
                    page = "list"
                    says = !isMissed
                }
            }
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        when (a) {
            is Action.Open -> page = "list"
            is Action.Press -> presses[node]?.invoke()
            is Action.Write -> draft = a.text
            Action.Back -> page = "list"
            else -> Unit
        }
    }

    fun tapped(name: String, now: Long): Pair<Screen, Int> {
        val s = screen(now)
        val n = s.nodes.indices.first { it in presses && Look(s).face(it).name == name }
        presses.getValue(n)()
        return s to n
    }

    fun typed(text: String, now: Long): Int {
        screen(now)
        draft = text
        return field
    }
}

/** "Save" keeps something for himself. When the line about it was gone before anybody looked, nothing has to be asked. */
class SavedForHimselfTest {
    private fun shown(button: String): Task {
        val phone = Shelf(button, isMissed = false)
        val raw = ArrayList<Raw>()
        var now = 1_000L
        fun see() {
            now += 300
            raw += RawScreen(now, phone.screen(now))
        }
        fun tap(name: String) {
            now += 900
            val (s, n) = phone.tapped(name, now)
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY, millis = 60)
            now += 900
            see()
        }
        see()
        phone.act(Action.Open("org.shelf", atStart = true), phone.screen(now), null, now)
        now += 2_000
        see()
        tap("Another one")
        now += 400
        raw += RawText(now, "org.shelf", phone.typed("Water the fern", now), "Water the fern")
        see()
        tap(button)
        val (s, g) = Groups.group(StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), day), WordHash("p")))
        return Task("t", "Fern", s, g, salt = "p", hasRun = true)
    }

    private fun lives(button: String, isMissed: Boolean): Pair<FakePhone, Shelf> {
        val world = Shelf(button, isMissed)
        val phone = FakePhone(world)
        phone.onAsk = { _, f -> listOf(RunEvent.Stop(f.now)) }
        phone.run(shown(button), today = day)
        return phone to world
    }

    @Test
    fun `what he saves for himself is done without the line about it`() {
        for (isMissed in listOf(false, true)) {
            val (phone, world) = lives("Save", isMissed)
            assertThat(world.kept).containsExactly("Wind the clock", "Water the fern").inOrder()
            assertThat(phone.questions).isEmpty()
        }
    }

    @Test
    fun `what he sends still needs it`() {
        assertThat(lives("Send", isMissed = false).first.questions).isEmpty()
        assertThat(lives("Send", isMissed = true).first.questions).isNotEmpty()
    }

    private companion object {
        val day: LocalDate = LocalDate.of(2026, 12, 1)
    }
}
