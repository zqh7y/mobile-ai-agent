package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.Welcome
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawClick
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** The app was left with the choice already made: the tab is open, "Week" has its frame, the tour is over. Nothing is missing then. */
class ChosenAlreadyTest {
    private val hash = WordHash("c")

    /** [moves] tells where "page/button" leads. [draw] gets the page and what was chosen last. */
    private class App(val left: String, val moves: Map<String, String>, val draw: ScreenBuilder.(String, String) -> Unit) : World() {
        var page = ""
        var chosen = "Month"

        override fun screen(now: Long): Screen =
            if (page.isEmpty()) screen("com.home") { icon("App") } else marked(screen("com.app", title = "App") { draw(page, chosen) })

        private fun marked(s: Screen) = s.copy(nodes = s.nodes.map { if (it.viewId?.endsWith("/open") == true) it.copy(viewId = null, selected = true) else it.copy(viewId = null) })

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) page = if (a.atStart) "start" else page.ifEmpty { left }
            if (a !is Action.Press) return
            val name = Look(on).face(checkNotNull(node)).name.orEmpty()
            note(name)
            if (name in choices) chosen = name
            moves["$page/$name"]?.let { page = it }
        }
    }

    private fun show(app: App, vararg taps: String): Task {
        val raw = ArrayList<Raw>()
        var now = 1_000L
        fun see() {
            now += 300
            raw += RawScreen(now, app.screen(now))
        }
        see()
        app.act(Action.Open("com.app", atStart = false), app.screen(now), null, now)
        see()
        for (name in taps) {
            now += 1_500
            val s = app.screen(now)
            val n = s.nodes.indices.first { s.nodes[it].clickable && Look(s).face(it).name == name }
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            app.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
            now += 2_000
            see()
        }
        val (s, g) = Groups.group(steps(raw))
        return Task("t", "Day", s.map { it.copy(doubt = it.doubt?.let { d -> Doubt(fine = d.fine + d.open) }) }, g, salt = "c", hasRun = true)
    }

    private fun steps(raw: List<Raw>): List<Step> = StepMaker.makeSteps(raw, ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash)

    private fun run(task: Task, app: App): FakePhone = FakePhone(app).apply {
        onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
        onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        run(task)
    }

    private fun FakePhone.tell() = "pressed $pressed, asked $questions, turns ${turns.map { it.reason }}, result $result"

    // ---- Tabs that are only buttons ------------------------------------------------------------------------------------------------------

    private fun books(left: String) = App(left, tabs.associateBy { "start/$it" } + tabs.flatMap { a -> tabs.map { "$a/$it" to it } }) { p, _ ->
        val open = if (p == "start") "Home" else p
        when (open) {
            "Home" -> listOf("Good morning", "Written last", "Pinned pages", "Ideas of the week")
            "Notebooks" -> listOf("Notebooks", "All of them in one place", "Newest first", "Shared by nobody")
            "Tags" -> listOf("Tags", "Words that keep pages together", "Used most", "Never used")
            else -> listOf("Settings", "Colours", "Size of the letters", "Language")
        }.forEachIndexed { k, t -> text(t, box = Box(60, 200 + k * 150, 1000, 260 + k * 150)) }
        tabs.forEachIndexed { k, t ->
            node(Node(role = Role.BUTTON, description = t, clickable = true, selected = t == open, box = Box(k * 270, 2_200, k * 270 + 270, 2_360)))
        }
    }

    @Test
    fun `a tab that is open already isn't missed`() {
        val task = show(books("start"), "Notebooks", "Settings")
        val w = books("Notebooks")
        val p = run(task, w)
        assertWithMessage(p.tell()).that(p.questions).isEmpty()
        assertThat(w.page).isEqualTo("Settings")
        assertThat(w.log).doesNotContain("Home")
    }

    @Test
    fun `another tab that is open is no reason to leave the first one out`() {
        val w = books("Tags")
        val p = run(show(books("start"), "Notebooks", "Settings"), w)
        assertWithMessage(p.tell()).that(w.log).containsExactly("Notebooks", "Settings").inOrder()
    }

    /** The one that is open can't be pressed, and all are only groups with a word in them. */
    private fun bar(names: List<String>, isPage: Boolean) = App("start", names.associate { "start/$it" to it }) { p, _ ->
        val open = if (p == "start") names[0] else p
        val lines = if (isPage) listOf("All about $open", "Newest $open", "$open of last week", "Help with $open") else listOf("Share this picture", "They get it at once", "Lake.jpg", "2 MB")
        lines.forEachIndexed { k, t -> text(t, box = Box(60, 200 + k * 150, 1000, 260 + k * 150)) }
        list(box = Box(0, 2_100, 1080, 2_360)) {
            names.forEachIndexed { k, n ->
                val left = k * 270
                group(id = if (n == open) "open" else "tab", clickable = n != open, box = Box(left, 2_120, left + 260, 2_340)) {
                    text(n, box = Box(left + 60, 2_260, left + 200, 2_300))
                }
            }
        }
    }

    @Test
    fun `a tab at the bottom is nobody's row`() {
        val s = show(bar(listOf("Calls", "Contacts", "Bonds", "Width"), isPage = true), "Bonds").steps[1]
        assertThat(s.kind).isEqualTo(StepKind.PRESS)
        assertThat(s.mark?.row).isNull()
    }

    @Test
    fun `a friend to share with at the bottom stays a friend`() {
        val shown = bar(listOf("Anna", "Ben", "Cara", "Dana"), isPage = false)
        assertThat(show(shown, "Cara").steps[1].mark?.row?.name).isEqualTo("Cara")
    }

    // ---- A choice that only gets a frame ---------------------------------------------------------------------------------------------------

    private fun firstPage(names: List<String>, isDead: Boolean = false) = App("start", if (isDead) emptyMap() else mapOf("start/Go on" to "end")) { p, chosen ->
        if (p == "end") {
            listOf("Your calendar", "Nothing today", "Nothing tomorrow").forEach { text(it) }
            return@App
        }
        text("What should open first?", box = Box(60, 200, 1000, 280))
        group(box = Box(0, 300, 1080, 1_500)) {
            names.forEachIndexed { k, n ->
                val edge = if (n == chosen) 50 else 60
                group(clickable = true, box = Box(edge, 320 + k * 200, 1080 - edge, 480 + k * 200)) { text(n, box = Box(100, 360 + k * 200, 700, 420 + k * 200)) }
            }
        }
        button("Go on", box = Box(60, 1_900, 1020, 2_040))
    }

    @Test
    fun `the choice from yesterday is chosen once more and nothing is asked`() {
        val task = show(firstPage(choices), "Week", "Go on")
        assertThat(task.steps[1].expected.silent).isTrue()
        val w = firstPage(choices).apply { chosen = "Week" }
        val p = run(task, w)
        assertWithMessage(p.tell()).that(p.questions).isEmpty()
        assertThat(w.page).isEqualTo("end")
    }

    @Test
    fun `a button that stands alone and does nothing is asked about`() {
        val task = show(firstPage(listOf("Week")), "Week", "Go on")
        val p = run(task, firstPage(listOf("Week")).apply { chosen = "Week" })
        assertWithMessage(p.tell()).that(p.questions).isNotEmpty()
    }

    // ---- The long press that was none ------------------------------------------------------------------------------------------------------

    private fun slow(second: Long, sameNode: Boolean = true, hold: Boolean = true, glass: Boolean = false): List<Step> {
        val s = screen("com.app", title = "App") {
            text("Settings")
            button("Language", id = "language")
            button("Colours", id = "colours")
        }
        val a = s.nodes.indices.first { s.nodes[it].text == "Language" }
        val b = s.nodes.indices.first { s.nodes[it].text == "Colours" }
        return steps(
            listOfNotNull(
                RawScreen(1_000, screen("com.home") { icon("App") }),
                RawScreen(1_500, s),
                if (glass) s.nodes[a].box.let { RawTouch(3_100, TouchKind.HOLD, it.centerX, it.centerY) } else RawTouch(3_000, TouchKind.OUTSIDE),
                RawClick(3_100, "com.app", a, hold).takeIf { !glass },
                RawClick(3_100 + second, "com.app", if (sameNode) a else b),
                RawScreen(6_000, s),
            ),
        )
    }

    @Test
    fun `a long press that the app didn't want is a short one`() = assertThat(slow(450).map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()

    @Test
    fun `a real long press stays one`() {
        assertThat(slow(450, sameNode = false).last().kind).isEqualTo(StepKind.HOLD)
        assertThat(slow(2_000).last().kind).isEqualTo(StepKind.HOLD)
    }

    @Test
    fun `under the glass it takes longer until the app says so`() {
        for (late in listOf(1_800L, 2_600L)) assertWithMessage("$late").that(slow(late, glass = true).last().kind).isEqualTo(StepKind.PRESS)
        assertThat(slow(2_600, glass = true)).hasSize(2)
        assertThat(slow(2_600, sameNode = false, glass = true).last().kind).isEqualTo(StepKind.HOLD)
        assertThat(slow(6_000, glass = true).last().kind).isEqualTo(StepKind.HOLD)
    }

    // ---- The tour ----------------------------------------------------------------------------------------------------------------------------

    @Test
    fun `only the tour is skipped`() {
        for (t in listOf("Skip setup", "Skip intro", "Skip the tour", "Skip for now", "Awesome!", "Пропустить обучение")) assertWithMessage(t).that(Welcome.isWayOn(t)).isTrue()
        for (t in listOf("Skip song", "Skip today", "Skip dose", "Next song", "Start tracking")) assertWithMessage(t).that(Welcome.isWayOn(t)).isFalse()
    }

    private companion object {
        val tabs = listOf("Home", "Notebooks", "Tags", "Settings")
        val choices = listOf("Month", "Week", "3 days", "Day", "Agenda")
    }
}
