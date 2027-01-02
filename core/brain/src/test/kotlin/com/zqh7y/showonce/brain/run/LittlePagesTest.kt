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
        for ((name, goesOn) in listOf("Hide manual setup" to true, "Hide advanced options" to true, "Show more" to true, "Apply" to false, "Hide ads" to false, "Expand storage" to false)) {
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
}
