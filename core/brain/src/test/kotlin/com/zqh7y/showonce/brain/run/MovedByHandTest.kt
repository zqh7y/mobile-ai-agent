package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** A long page is moved by hand before its last button is pressed. The next day it opens at its top, and there it has other words. */
class MovedByHandTest {
    private class Races : World() {
        var page = ""
        var moved = 0
        val got = ArrayList<String>()

        override fun screen(now: Long): Screen = when (page) {
            "" -> screen("com.home") { icon("Races") }

            "home" -> screen("com.chat", title = "Races") {
                line("No runs yet", "none", 400)
                big("Settings", id = "set")
            }

            else -> screen("com.chat", title = "Races") {
                line("SETTINGS", "head", 120)
                list(box = Box(0, 200, 1_080, 2_300), role = Role.GROUP) {
                    words.forEachIndexed { k, w ->
                        val top = 260 + k * 240 - moved
                        if (top in 210..2_200) line(w, "part$k", top)
                    }
                    val end = 260 + words.size * 240 - moved
                    if (end < 2_150) big("Long tree", id = "tree", top = end)
                }
            }.let { s -> s.copy(nodes = s.nodes.map { n: Node -> if (n.box == Box(0, 200, 1_080, 2_300)) n.copy(scrollable = true) else n }) }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            note(a::class.simpleName.orEmpty())
            when (a) {
                is Action.Open -> page = "home"

                is Action.Back -> page = if (page == "settings") "home" else ""

                is Action.Scroll -> moved = (moved + if (a.forward) 1_500 else -1_500).coerceIn(0, 3_000)

                is Action.Press -> on.nodes[checkNotNull(node)].text?.let {
                    got += it
                    if (it == "Settings") page = "settings"
                }

                else -> Unit
            }
        }
    }

    @Test
    fun `it is looked through before anybody goes back`() {
        val app = Races()
        val raw = ArrayList<Raw>()
        var now = 1_000L
        fun see() {
            now += 800
            raw += RawScreen(now, app.screen(now))
        }
        fun tap(name: String) {
            now += 1_500
            val s = app.screen(now)
            val n = s.nodes.indexOfFirst { it.text == name }
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            app.act(Action.Press(n, hold = false, byFinger = false), s, n, now)
            see()
        }
        see()
        app.page = "home"
        see()
        tap("Settings")
        app.moved = 3_000
        see()
        tap("Long tree")
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("day"))
        val (s, g) = Groups.group(steps)
        val next = Races()
        val phone = FakePhone(next, RunMachine())
        assertWithMessage("${next.log}").that(phone.run(Task("t", "Day", s, g, salt = "day", hasRun = true))).isInstanceOf(RunResult.Done::class.java)
        assertThat(next.got).containsExactly("Settings", "Long tree").inOrder()
        assertThat(next.log).doesNotContain("Back")
    }

    /** "Not recorded" is the last of some buttons in a line, and today the letters are bigger. */
    private class Filters(private val wide: Int) : World() {
        var page = ""
        var moved = 0
        val got = ArrayList<String>()

        override fun screen(now: Long): Screen = when (page) {
            "" -> screen("com.home") { icon("Talks") }

            else -> screen("com.chat", title = "Talks") {
                line("Search for talks", "head", 120)
                horizontal(id = null, box = strip) {
                    listOf("Liked", "Not liked", "With alarm", "Recorded", "Not recorded").forEachIndexed { k, n ->
                        val left = 60 + k * (wide + 20) - moved
                        if (left >= 0 && left + wide / 2 < 1_080) button(n, id = "c$k", box = Box(left, 310, minOf(left + wide, 1_080), 410))
                    }
                }
                line("Nothing found", "none", 1_500)
                line("Try other words", "try", 1_600)
            }.let { s -> s.copy(nodes = s.nodes.map { n: Node -> if (n.box == strip) n.copy(scrollable = true) else n }) }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            note(a::class.simpleName.orEmpty())
            when (a) {
                is Action.Open -> page = "home"
                is Action.Back -> page = ""
                is Action.Scroll -> moved = (moved + if (a.forward) 600 else -600).coerceIn(0, maxOf(0, 5 * (wide + 20) - 1_000))
                is Action.Press -> got += on.nodes[checkNotNull(node)].text.orEmpty()
                else -> Unit
            }
        }

        private companion object {
            val strip = Box(0, 300, 1_080, 420)
        }
    }

    @Test
    fun `a line of buttons is moved sideways`() {
        val app = Filters(wide = 180)
        val raw = ArrayList<Raw>()
        raw += RawScreen(1_000, app.screen(1_000))
        app.page = "home"
        raw += RawScreen(2_000, app.screen(2_000))
        val s0 = app.screen(3_000)
        val n = s0.nodes.indexOfFirst { it.text == "Not recorded" }
        raw += RawTouch(3_000, TouchKind.TAP, s0.nodes[n].box.centerX, s0.nodes[n].box.centerY)
        raw += RawScreen(4_000, app.screen(4_000))
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("day"))
        val (s, g) = Groups.group(steps)
        val next = Filters(wide = 400)
        val phone = FakePhone(next, RunMachine())
        phone.run(Task("t", "Day", s, g, salt = "day", hasRun = true))
        assertWithMessage("${next.log} ${phone.questions.map { it::class.simpleName }}").that(next.got).contains("Not recorded")
        assertThat(next.got.toSet()).containsExactly("Not recorded")
        assertThat(next.log).doesNotContain("Back")
    }

    private companion object {
        val words = listOf(
            "Sound at the lights", "Lamps in order", "Start by hand", "Goal in metres", "Lanes for two", "Paper slips", "Voice of a woman", "Wheels to warm",
            "Rain is allowed", "Names of drivers", "Colours of cars", "Clock in hours", "Weather outside", "Phone keeps awake", "Trend as a line", "Kind of tree",
        )
    }
}
