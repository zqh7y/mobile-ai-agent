package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.TextMatch
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doubt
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

/** The other side of [JourneyHuntTest]: on ordinary days nothing is asked, and a press that got lost is repaired. */
class JourneyRepairsTest {
    private val hash = WordHash("day")

    /**
     * A front page with one button, then a form with AM and PM and "Save", then the front page again.
     * @param loses so many presses on the front button do nothing
     */
    private class Clock(val front: String, var part: String = "AM", var loses: Int = 0, val title: String = "Alarm", val day: String = "Good day") : World() {
        val got = ArrayList<String>()
        private var isFront = false
        private var isOpen = false

        override fun screen(now: Long): Screen = when {
            !isFront -> screen("com.home") { icon("App") }

            isOpen -> screen("com.clock", title = title) {
                text("Rings every day", id = "header", box = Box(60, 120, 900, 200))
                for ((k, p) in listOf("AM", "PM").withIndex()) {
                    node(Node(role = Role.BUTTON, viewId = "com.clock:id/$p", text = p, clickable = true, selected = p == part, box = Box(800, 300 + k * 120, 1000, 410 + k * 120)))
                }
                button("Save", id = "save", box = Box(700, 2050, 1000, 2190))
            }

            else -> screen("com.clock", title = "Clock") {
                text(day, id = "day", box = Box(60, 120, 900, 200))
                if (got.isNotEmpty()) text("Rings", id = "state", box = Box(60, 500, 900, 570))
                button(front, id = "front", box = Box(60, 1000, 1000, 1140))
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> isFront = true

                is Action.Press -> {
                    val name = Look(on).face(checkNotNull(node)).name.orEmpty()
                    note(name)
                    when (name) {
                        front -> if (loses > 0) loses-- else isOpen = true

                        "Save" -> {
                            got += part
                            isOpen = false
                        }

                        else -> part = name
                    }
                }

                else -> Unit
            }
        }
    }

    private fun task(app: Clock, vararg taps: String): Task {
        val raw = ArrayList<Raw>()
        var now = 1_000L
        fun see() {
            now += 300
            raw += RawScreen(now, app.screen(now))
        }
        see()
        app.act(Action.Open("com.clock", atStart = false), app.screen(now), null, now)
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
        val (s, g) = Groups.group(StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash))
        return Task("t", "Day", s, g, salt = "day", hasRun = true)
    }

    private fun phone(task: Task, app: Clock, how: FakePhone.() -> Unit = {}): FakePhone = FakePhone(app).apply {
        onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
        onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        how()
        run(task)
    }

    private val FakePhone.isQuiet: Boolean get() = questions.isEmpty() && turns.isEmpty() && result is RunResult.Done

    @Test
    fun `a lost press is repaired where a second one does no harm`() {
        for ((front, title) in listOf("Settings" to "Alarm", "My orders" to "List", "Tea corner" to "Tea corner")) {
            val task = task(Clock(front, title = title), front, "Save")
            val app = Clock(front, loses = 1, title = title)
            assertWithMessage(front).that(phone(task, app).isQuiet).isTrue()
            assertThat(app.got).containsExactly("AM")
        }
    }

    @Test
    fun `what may count is asked about when its press seems lost`() {
        for (front in listOf("Add a cup", "Check in", "Water plants", "Добавить стакан")) {
            val app = Clock(front, loses = 1)
            val p = phone(task(Clock(front), front, "Save"), app)
            assertWithMessage(front).that(app.log.count { it == front }).isEqualTo(1)
            assertThat(p.questions.single()).isInstanceOf(Question.DidItWork::class.java)
        }
    }

    @Test
    fun `another choice is his turn once, and never again when he agreed`() {
        val task = task(Clock("New"), "New", "Save")
        assertThat(phone(task, Clock("New")).isQuiet).isTrue()

        val app = Clock("New", part = "PM")
        val first = phone(task, app) {
            onTurn = { _, p ->
                val his = p.user("Save")
                app.act(Action.Press(his.node, hold = false, byFinger = true), his.look.screen, his.node, p.now)
                listOf(his)
            }
        }
        assertThat(first.turns).hasSize(1)
        assertThat(first.result).isInstanceOf(RunResult.Done::class.java)

        val learned = checkNotNull(first.saved)
        assertThat(phone(learned, Clock("New", part = "PM")).isQuiet).isTrue()
        assertThat(phone(learned, Clock("New", part = "AM")).isQuiet).isTrue()
    }

    @Test
    fun `he opened the page himself, and it is there, so nothing is asked`() {
        val task = task(Clock("New"), "New", "Save")
        val app = Clock("New")
        var isDone = false
        val p = phone(task, app) {
            before = { e, phone ->
                if (e is RunEffect.Act && e.action is Action.Press && !isDone) {
                    isDone = true
                    val his = phone.user("New")
                    app.act(Action.Press(his.node, hold = false, byFinger = true), his.look.screen, his.node, phone.now)
                    listOf(RunEvent.Touched(phone.now), his, RunEvent.GoOn(phone.now + 500))
                } else {
                    emptyList()
                }
            }
        }
        assertThat(p.isQuiet).isTrue()
        assertThat(app.log.count { it == "New" }).isEqualTo(1)
        assertThat(app.got).containsExactly("AM")
    }

    @Test
    fun `what may cost something is his turn until he says that it doesn't`() {
        fun app(day: String) = Clock("Continue", day = day)
        val shown = task(app("You have 40 coins"), "Continue", "Save")
        val step = shown.steps.first { it.mark?.text == "Continue" }
        assertThat(checkNotNull(step.doubt).open).isNotEmpty()

        val first = app("You have 40 coins")
        val asked = phone(shown, first)
        assertThat(asked.turns).hasSize(1)
        assertThat(first.log).doesNotContain("Continue")

        val fine = shown.copy(steps = shown.steps.map { s -> s.copy(doubt = s.doubt?.let { Doubt(fine = it.open) }) })
        assertThat(phone(fine, app("You have 3 coins")).isQuiet).isTrue()

        val changed = phone(fine, app("You have 3 coins. All your history will be deleted forever"))
        assertThat(changed.turns).hasSize(1)
        val now = checkNotNull(checkNotNull(changed.saved).steps.first { it.id == step.id }.doubt)
        assertThat(now.fine).isEqualTo(step.doubt?.open)
        assertThat(now.open).isNotEmpty()
        assertThat(now.asked).isFalse()

        // A task from before knows nothing about it.
        assertThat(phone(shown.copy(steps = shown.steps.map { it.copy(doubt = null) }), app("You have 3 coins")).turns).hasSize(1)
    }

    @Test
    fun `what changes every day is no choice`() {
        fun page(open: Int, checked: Int) = screen("com.chat", title = "Tasks") {
            horizontal(id = "tabs", box = Box(0, 100, 1080, 220)) {
                listOf("All", "Mine").forEachIndexed { k, t ->
                    node(Node(role = Role.TAB, text = t, clickable = true, selected = k == open % 2, box = Box(k * 540, 100, k * 540 + 540, 220)))
                }
            }
            horizontal(id = "days", box = Box(0, 240, 1080, 360)) {
                listOf("Mon 28", "Tue 29", "Wed 30").forEachIndexed { k, t ->
                    node(Node(role = Role.BUTTON, text = t, clickable = true, selected = k == open, box = Box(k * 360, 240, k * 360 + 360, 360)))
                }
            }
            list(id = "list", box = Box(0, 400, 1080, 1900)) {
                for (k in 0 until 12) {
                    row(id = "row", box = Box(0, 400 + k * 120, 1080, 520 + k * 120)) {
                        text("Thing ${'A' + k}", id = "name", box = Box(60, 430 + k * 120, 700, 490 + k * 120))
                        node(Node(role = Role.CHECKBOX, checkable = true, checked = k == checked, box = Box(900, 420 + k * 120, 1000, 500 + k * 120)))
                    }
                }
            }
            button("Save", id = "save", box = Box(700, 1960, 1000, 2080))
            horizontal(id = "bar", box = Box(0, 2200, 1080, 2400)) {
                listOf("Home", "Plan", "Me").forEachIndexed { k, t ->
                    node(Node(role = Role.BUTTON, text = t, clickable = true, selected = k == open, box = Box(k * 360, 2200, k * 360 + 360, 2400)))
                }
            }
        }
        fun chosen(s: Screen) = Look(s).let { l -> l.chosenAround(s.nodes.indexOfFirst { it.text == "Save" }, hash) }
        assertThat(chosen(page(0, 3))).isEqualTo(chosen(page(1, 5)))
        assertThat(chosen(page(0, 3))).isEqualTo(chosen(page(2, 0)))
    }

    @Test
    fun `numbers that change by themselves are still counters`() {
        val same = listOf(
            "Inbox (3)" to "Inbox (12)",
            "Reply 12" to "Reply 15",
            "3 new" to "7 new",
            "Continue, 5 min left" to "Continue, 12 min left",
            "Add (2)" to "Add (3)",
            "Add 250 ml" to "Add 250 ml",
        )
        for ((a, b) in same) assertWithMessage("$a, $b").that(Compare.texts(a, b)).isNotEqualTo(TextMatch.OTHER)
        val other = listOf("Add 250 ml" to "Add 500 ml", "Snooze 5 min" to "Snooze 10 min", "Поставить на 7:00" to "Поставить на 19:00", "Dim to 20%" to "Dim to 80%")
        for ((a, b) in other) assertWithMessage("$a, $b").that(Compare.texts(a, b)).isEqualTo(TextMatch.OTHER)
    }
}
