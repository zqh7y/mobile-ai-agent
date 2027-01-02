package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.eye.Eye
import com.zqh7y.showonce.brain.eye.Likeness
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** The app's own small net helps where the rules don't know. It may be wrong, so it only does what does no harm. */
internal class EyeInRunTest {
    private fun timer(day: Int, name: String, id: String, others: Int = 1, at: Int = 700, after: String = "Running") = Made(Day(day)) {
        page("home", "Timer") {
            text("Round of today", id = "title", box = Box(60, 200, 900, 280))
            button("Statistics", id = "other", box = Box(60, 400, 1000, 540))
            repeat(others) { k -> button(name, id = if (others == 1) id else "$id$k", box = Box(60, at + k * 300, 1000, at + 140 + k * 300)) }
        }
        page("item", after) { text(after, id = "state", box = Box(60, 200, 900, 280)) }
        press { what, _ ->
            got += what
            go("item")
        }
    }

    private fun taskOf(app: Made, name: String): Task = shown(app) { touch("first", false) { l, i -> l.face(i).name == name } }

    private class Ran(val asked: Int, val got: List<String>, val task: Task)

    private fun run(app: Made, t: Task): Ran {
        var asked = 0
        val phone = FakePhone(app, RunMachine())
        phone.onAsk = { _, p ->
            asked++
            listOf(RunEvent.Stop(p.now + 1_000))
        }
        phone.run(t)
        return Ran(asked, app.got, phone.saved ?: t)
    }

    @Test
    fun `the net is in the app and fits the numbers it is given`() {
        assertThat(Eye.own).isNotNull()
        val look = Look(timer(1, "Start", "start").apply { isFront = true }.screen(0))
        val mark = checkNotNull(taskOf(timer(0, "Start", "start"), "Start").flat[1].step.mark)
        val rows = Likeness(mark, checkNotNull(mark.sight), look, WordHash("s")).rows()
        assertThat(rows).isNotEmpty()
        assertThat(rows.all { r -> r.size == Likeness.WIDE && r.all { it in -1.01f..1.6f } }).isTrue()
    }

    @Test
    fun `it knows the button again on its own page and is not sure on a page without it`() {
        val eye = checkNotNull(Eye.own)
        val task = taskOf(timer(0, "Start", "start"), "Start")
        val mark = checkNotNull(task.flat[1].step.mark)
        val hash = WordHash(task.salt)
        val there = Look(timer(1, "Start", "start", at = 1300).apply { isFront = true }.screen(0))
        val found = checkNotNull(eye.find(mark, there, hash))
        assertThat(there.face(found.node).name).isEqualTo("Start")
        assertThat(found.sure).isGreaterThan(0.95f)
        val without = Look(timer(1, "Nothing here", "x", others = 0).apply { isFront = true }.screen(0))
        assertThat(eye.find(mark, without, hash)?.sure ?: 0f).isLessThan(0.9f)
    }

    @Test
    fun `what has another name today is another button, and the user is asked`() {
        val task = taskOf(timer(0, "Start", "start"), "Start")
        for (name in listOf("Buy now", "Pay 4.99", "Delete account", "Send", "Call", "Subscribe", "Uninstall", "Share")) {
            val r = run(timer(1, name, "start"), task)
            assertThat(r.got).isEmpty()
            assertThat(r.asked).isAtLeast(1)
        }
    }

    /** A field is called by the word beside it, and what stands in it as an example is no second name. */
    @Test
    fun `a field with an example in it keeps its name, and a sign that lost its word gets none from beside it`() {
        fun page(sign: String?) = screen("com.rates", title = "Rates") {
            text("Ratio:", box = Box(60, 500, 300, 580))
            field("1.00", id = "ratio", box = Box(320, 480, 900, 600))
            text("Daily digest", box = Box(60, 900, 700, 980))
            button(sign ?: "", id = "off", box = Box(720, 880, 900, 1000))
        }
        val hash = WordHash("s")
        val shown = page("Cancel")
        for (i in shown.nodes.indices.filter { shown.nodes[it].clickable || shown.nodes[it].editable }) {
            val mark = MarkMaker.mark(shown, i, hash)
            assertThat(Likeness(mark, checkNotNull(mark.sight), Look(page(null)), hash).hasOtherName(i)).isFalse()
        }
        val cancel = shown.nodes.lastIndex
        val mark = MarkMaker.mark(shown, cancel, hash)
        assertThat(Likeness(mark, checkNotNull(mark.sight), Look(page("Delete")), hash).hasOtherName(cancel)).isTrue()
    }

    private fun speed(day: Int, chosen: String, change: Boolean = true) = Made(Day(day)) {
        this["speed"] = chosen
        page("home", "Timer") {
            text("How?", id = "title", box = Box(60, 200, 900, 280))
            listOf("Short round", "Long round").forEachIndexed { k, t -> button(t, id = "chip$k", box = Box(60 + k * 500, 400, 500 + k * 500, 540)) }
            text("Now: " + (if (change) this@Made["speed"] else chosen), id = "now", box = Box(60, 600, 900, 680))
            button("Statistics", id = "numbers", box = Box(60, 1500, 1000, 1640))
        }
        page("numbers", "Numbers") { text("All rounds", id = "all", box = Box(60, 200, 900, 280)) }
        press { what, _ ->
            got += what
            if (what == "Short round") this["speed"] = "Short round"
            if (what == "Statistics") go("numbers")
        }
    }

    /** Drawn signs without one word, as in many small apps. The day tells other things, and one more sign came with an update. */
    private fun signs(day: Int) = Made(Day(day)) {
        page("home", "Meals") {
            text("Meals", id = "title", box = Box(60, 200, 900, 280))
            listOf(14, 300, 940).take(if (day == 0) 2 else 3).forEachIndexed { k, x ->
                node(Node(role = Role.GROUP, clickable = true, box = Box(x, 320 + k, x + 100, 420 + k)))
            }
            text(listOf("Soup, 320", "Bread, 210", "Rice, 480")[day], box = Box(60, 700, 900, 780))
            text(listOf("Monday", "Tuesday", "Friday")[day], box = Box(60, 900, 900, 980))
        }
        page("item", "Week") { text("Week", id = "state", box = Box(60, 200, 900, 280)) }
        press { _, _ -> go("item") }
    }

    /** Where the sign lay that was pressed. Nothing else tells one from the other. */
    private fun pressed(phone: FakePhone): List<Int> =
        phone.effects.filterIsInstance<RunEffect.Act>().mapNotNull { e -> (e.action as? Action.Press)?.let { checkNotNull(e.look).screen.nodes[it.node].box.left } }

    @Test
    fun `where the rules only ask, the net presses the right one`() {
        val task = shown(signs(0)) { touch("sign", false) { l, i -> l.screen.nodes[i].clickable } }
        val without = signs(1)
        val asks = FakePhone(without, RunMachine(eye = null)).apply { onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) } }
        asks.run(task)
        assertThat(asks.questions.single()).isInstanceOf(Question.Which::class.java)
        assertThat(pressed(asks)).isEmpty()
        val with = signs(1)
        val phone = FakePhone(with, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(pressed(phone)).containsExactly(14)
    }

    @Test
    fun `what is chosen already changes nothing, and that is said at the end instead of asked`() {
        val task = shown(speed(0, "Long round")) {
            touch("first", false) { l, i -> l.face(i).name == "Short round" }
            touch("second", false) { l, i -> l.face(i).name == "Statistics" }
        }
        val app = speed(1, "Short round")
        val phone = FakePhone(app, RunMachine())
        val r = phone.run(task)
        assertThat(app.got).containsExactly("Short round", "Statistics").inOrder()
        assertThat((r as RunResult.Done).notes.filterIsInstance<RunNote.NoChange>()).hasSize(1)
    }

    @Test
    fun `the last press that shows nothing, in the show and today, is told and not asked`() {
        val quiet = { day: Int ->
            Made(Day(day)) {
                page("home", "Timer") {
                    text("How?", id = "title", box = Box(60, 200, 900, 280))
                    field("Minutes", id = "many", text = typed["many"], box = Box(60, 300, 1000, 390))
                    button("Apply", id = "keep", box = Box(60, 400, 1000, 540))
                }
                press { what, _ -> got += what }
            }
        }
        val task = shown(quiet(0)) {
            type("35.6", id = "many")
            touch("only", false) { l, i -> l.face(i).name == "Apply" }
        }
        val app = quiet(1)
        // The made up app is a messenger. Here nobody gets anything.
        val r = FakePhone(app, RunMachine()).run(task.copy(steps = task.steps.map { it.copy(person = null) }))
        assertThat(app.got).containsExactly("Apply")
        assertThat((r as RunResult.Done).notes.filterIsInstance<RunNote.NoChange>()).hasSize(1)
    }

    @Test
    fun `what costs money, sends or deletes is never pressed on the word of the net`() {
        for (name in listOf("Buy now", "Pay 4.99", "Delete account", "Subscribe", "Uninstall")) {
            val task = taskOf(timer(0, name, "start"), name)
            val r = run(timer(1, name, "fab_main", at = 1500), task)
            assertThat(r.got).isEmpty()
        }
    }

    /** How long back a chart goes. Above it stands something that changes, and a headline tells rows apart. */
    private fun chart(day: Int, headline: String, chips: List<String> = listOf("1H", "1D", "1W", "ALL")) = Made(Day(day)) {
        page("home", "House") {
            text("Who wins the cup?", id = "title", box = Box(60, 200, 900, 280))
            list(id = "all", box = Box(0, 300, 1080, 2000)) {
                row(clickable = false, box = Box(0, 300, 1080, 400)) { text(headline, box = Box(60, 320, 900, 380)) }
                chips.forEachIndexed { k, t ->
                    switch(this@Made[t] != null, t, role = Role.CHECKBOX, box = Box(0, 420 + k * 140, 1080, 540 + k * 140))
                }
            }
        }
        press { what, _ ->
            got += what
            this[what] = "on"
        }
    }

    private fun question(app: Made, task: Task, eye: Eye?): Question {
        val phone = FakePhone(app, RunMachine(eye = eye)).apply { onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) } }
        phone.run(task)
        assertThat(app.got).isEmpty()
        return phone.questions.single()
    }

    @Test
    fun `what the rules won't press is pointed at, so that he needn't look for it`() {
        val task = shown(chart(0, "Ends in spring")) { touch("chip", false) { l, i -> l.screen.nodes[i].text == "ALL" } }
        assertThat(question(chart(1, "Closed for now"), task, eye = null)).isInstanceOf(Question.Show::class.java)
        val q = question(chart(1, "Closed for now"), task, Eye.own) as Question.Which
        assertThat(q.look.screen.nodes[q.nodes.single()].text).isEqualTo("ALL")
        // Nothing of what stood beside it is there any more. This one belongs to something else.
        assertThat(question(chart(1, "Closed for now", listOf("Trees", "Lakes", "Birds", "ALL")), task, Eye.own)).isInstanceOf(Question.Show::class.java)
    }

    @Test
    fun `what says the opposite is never pointed at`() {
        val task = taskOf(timer(0, "Turn sound on", "start"), "Turn sound on")
        val q = question(timer(1, "Turn sound off", "start"), task, Eye.own)
        assertThat((q as? Question.Which)?.nodes.orEmpty().map { q.let { w -> (w as Question.Which).look.face(it).name } }).doesNotContain("Turn sound off")
    }

    /** A menu with nothing but the days of which there are notes. On the next day there is one more. */
    private fun days(vararg days: String) = Made(Day(days.size)) {
        page("home", "Notes") {
            text("My diary", id = "title", box = Box(60, 200, 700, 280))
            listOf("Ideas", "Drawings", "Old ones", "Colours").forEachIndexed { k, t ->
                button(t, id = "part$k", box = Box(60, 400 + k * 200, 600, 540 + k * 200))
            }
            days.forEachIndexed { k, t ->
                val y = 300 + k * 84
                row(box = Box(775, y, 1069, y + 84)) { text(t, box = Box(807, y + 12, 1034, y + 72)) }
            }
        }
        page("item", "Notes") { text("Nothing new", id = "state", box = Box(60, 200, 900, 280)) }
        press { what, _ ->
            got += what
            go("item")
        }
    }

    @Test
    fun `which of two days is meant is not for the net to say`() {
        val task = shown(days("2027-01-01")) { touch("day", false) { l, i -> l.screen.nodes[i].clickable && l.face(i).name == "2027-01-01" } }
        val phone = FakePhone(days("2027-01-02", "2027-01-01"), RunMachine()).apply { onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) } }
        phone.run(task)
        assertThat(pressed(phone)).isEmpty()
        assertThat(phone.questions).hasSize(1)
    }
}
