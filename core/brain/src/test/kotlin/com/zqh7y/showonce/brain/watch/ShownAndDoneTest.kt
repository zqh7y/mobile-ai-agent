package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.FakePhone
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.run.World
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

private const val HOME = "com.home"
private const val APP = "com.every"

/** Everyday things are shown on a made-up phone, and then the same phone does what was learned. */
class ShownAndDoneTest {
    /** What the app says about a press: all of it, nothing because it hides it, or nothing at all. */
    private enum class Says { ALL, HIDES, NOTHING }

    private abstract class App : World() {
        var isOpen = false
        private val home = screen(HOME, title = "Home") { button("Every") }

        abstract fun page(): Screen
        abstract fun pressed(name: String?)
        open fun swiped(from: Int, x: Int, up: Boolean) = Unit
        open fun wrote(text: String) = Unit
        open fun back() = Unit

        override fun screen(now: Long): Screen = if (isOpen) page() else home

        /** Where nothing is said about it, a small thing in a big button takes the finger itself. */
        fun met(on: Screen, node: Int, byFinger: Boolean) {
            if (!isOpen) {
                isOpen = true
                return
            }
            val n = if (byFinger) node else checkNotNull(Look(on).pressable(node))
            val name = on.nodes[n].description ?: Look(on).face(n).name
            note("press $name")
            pressed(name)
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> isOpen = true
                is Action.Press -> met(on, a.node, a.byFinger)
                is Action.SwipeOver -> swiped((a.y * on.height).toInt(), (a.x * on.width).toInt(), a.swipe == Swipe.UP)
                is Action.Write -> wrote(a.text)
                is Action.Back -> back()
                is Action.Scroll -> note("scroll")
                else -> note("$a")
            }
        }
    }

    private class Show(val app: App, val says: Says) {
        var now = 1_000L
        val orders = ArrayList<Order>()
        val mind = WatchMind(ShowContext("com.own", setOf(HOME), LocalDate.of(2026, 12, 25)), WordHash("x"), if (says == Says.HIDES) setOf(APP) else emptySet())
        private var glass = false

        init {
            look()
        }

        private fun tell(s: Sign) {
            for (o in mind.on(s)) {
                orders += o
                if (o is Order.Glass) glass = o.on
            }
        }

        fun look() = repeat(2) {
            now += 700
            tell(Sign.Seen(now, app.screen(now), says == Says.HIDES && app.isOpen))
        }

        fun press(name: String, looks: Boolean = true) {
            val s = app.screen(now)
            val l = Look(s)
            val n = s.nodes.indices.first { i -> l.visible(i) && (s.nodes[i].description == name || s.nodes[i].clickable && l.face(i).name == name) }
            now += 900
            val b = s.nodes[n].box
            tell(if (glass) Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, b.centerX, b.centerY)) else Sign.Down(now))
            app.met(s, n, byFinger = true)
            if (says == Says.ALL && s.nodes[n].clickable) tell(Sign.Clicked(now + 80, s.packageName, n))
            if (looks) look()
        }

        fun swipe(x: Int, from: Int, to: Int, looks: Boolean = true) {
            now += 900
            tell(if (glass) Sign.OnGlass(now, RawTouch(now, TouchKind.MOVE, x, from, x, to, 300)) else Sign.Down(now))
            app.swiped(from, x, up = to < from)
            tell(Sign.Scrolled(now + 200))
            if (looks) look()
        }

        fun asked() = orders.any { it is Order.Which || it == Order.Missed }
    }

    /** @return what the app did with the task, and how it ended. */
    private fun does(show: Show, app: App, his: (App) -> Unit = {}): RunResult {
        val steps = show.mind.finish()
        val phone = FakePhone(app)
        phone.onAsk = { _, p -> listOf(RunEvent.Stop(p.now, StopReason.USER)) }
        phone.onTurn = { _, p ->
            his(app)
            listOf(RunEvent.GoOn(p.now))
        }
        return phone.run(Task("t", "T", steps, salt = "x", hasRun = true))
    }

    /** An alarm with a wheel for the hour and one for the minute. [writes]: what stands in the middle is a field. */
    private class Alarm(val writes: Boolean) : App() {
        var hour = 7
        var minute = 10
        var isSet = false

        override fun page() = screen(APP, title = if (isSet) "Alarms" else "Alarm") {
            if (isSet) {
                text("It rings tomorrow")
                return@screen
            }
            text("Ring at", id = "title")
            for ((k, v) in listOf(hour, minute).withIndex()) {
                val x = 200 + 400 * k
                fun at(n: Int) = Box(x, 700 + n * 200, x + 300, 900 + n * 200)
                group(role = if (writes) Role.PICKER else Role.LIST, id = if (writes) "wheel$k" else null, box = Box(x, 500, x + 300, 1100)) {
                    if (writes) button("${v - 1}", box = at(-1)) else text("${v - 1}", box = at(-1))
                    if (writes) field(id = "input", text = "$v", box = at(0)) else text("$v", box = at(0))
                    if (writes) button("${v + 1}", box = at(1)) else text("${v + 1}", box = at(1))
                }
            }
            button("Done", id = "ok", box = Box(600, 1900, 1000, 2040))
        }

        override fun pressed(name: String?) {
            if (name == "Done") isSet = true
        }

        override fun swiped(from: Int, x: Int, up: Boolean) {
            if (x < 540) hour += if (up) 2 else -1 else minute += if (up) 20 else -1
        }

        override fun wrote(text: String) {
            hour = text.toInt()
        }
    }

    /** Without the wheels a run would set the alarm to whatever they stand at. */
    @Test
    fun `a wheel that was turned belongs to the task, written by the app or turned by him`() {
        for (says in Says.entries) {
            for (looks in listOf(true, false)) {
                val show = Show(Alarm(writes = false), says)
                show.press("Every")
                show.swipe(350, 1000, 600, looks)
                show.swipe(350, 600, 1000, looks)
                show.swipe(750, 1000, 600, looks)
                show.press("Done")
                val day = Alarm(writes = false)
                var turns = 0
                val end = does(show, day) { if (turns++ == 0) day.hour = 8 else day.minute = 30 }
                val kinds = show.mind.steps.map { it.kind }
                assertWithMessage("$says $looks $kinds").that(show.asked() || end is RunResult.Done && day.isSet && turns == 2).isTrue()
                if (looks) assertWithMessage("$says").that(listOf(turns, day.hour, day.minute)).containsExactly(2, 8, 30).inOrder()
                assertThat(day.log).doesNotContain("scroll")
            }
            val show = Show(Alarm(writes = true), says)
            show.press("Every")
            show.swipe(350, 1000, 600)
            show.press("Done")
            val day = Alarm(writes = true)
            assertThat(does(show, day)).isInstanceOf(RunResult.Done::class.java)
            assertWithMessage("$says").that(listOf(day.hour, day.minute, day.isSet)).containsExactly(9, 10, true).inOrder()
        }
    }

    /** A number that opens a page, with two little pictures in it. */
    private class Beat : App() {
        var beat = 120
        var isOpened = false

        override fun page() = screen(APP, title = if (isOpened) "Tempo" else "Beat") {
            if (isOpened) {
                button("Close")
                return@screen
            }
            group(clickable = true, box = Box(284, 1124, 796, 1382)) {
                node(Node(role = Role.GROUP, description = "Slower", box = Box(332, 1222, 395, 1285)))
                text("$beat", box = Box(440, 1180, 640, 1240))
                node(Node(role = Role.GROUP, description = "Faster", box = Box(690, 1222, 750, 1285)))
            }
            button("Start", id = "start", box = Box(300, 1600, 800, 1740))
        }

        override fun pressed(name: String?) {
            when (name) {
                "Faster" -> beat++
                "Slower" -> beat--
                "Start", "Close" -> Unit
                else -> isOpened = true
            }
        }
    }

    @Test
    fun `a little picture in a big button is pressed on its own spot`() {
        val show = Show(Beat(), Says.HIDES)
        show.press("Every")
        show.press("Faster")
        show.press("Start")
        val day = Beat()
        assertThat(does(show, day)).isInstanceOf(RunResult.Done::class.java)
        assertThat(day.log).containsExactly("press Faster", "press Start").inOrder()
        assertThat(day.beat).isEqualTo(121)
    }

    @Test
    fun `when the app says that the big button took the finger, it is the big one`() {
        val page = Beat().page()
        val picture = page.nodes.indexOfFirst { it.description == "Faster" }
        val m = WatchMind(ShowContext("com.own", setOf(HOME), LocalDate.of(2026, 12, 25)), WordHash("x"), setOf(APP))
        m.on(Sign.Seen(1_000, screen(HOME, title = "Home") { button("Every") }))
        m.on(Sign.Seen(2_000, page, hides = true))
        val b = page.nodes[picture].box
        m.on(Sign.OnGlass(3_000, RawTouch(3_000, TouchKind.TAP, b.centerX, b.centerY)))
        assertThat(m.steps.last().mark?.name).isEqualTo("Faster")
        m.on(Sign.Clicked(3_100, APP, Look(page).pressable(picture)))
        assertThat(m.steps.last().mark?.name).isEqualTo("120")
        assertThat(m.steps.count { it.kind == StepKind.PRESS }).isEqualTo(1)
    }

    private class Cart : App() {
        var count = 1

        override fun page() = screen(APP, title = "Cart") {
            button("\u2212", id = "less", box = Box(40, 300, 160, 420))
            text("$count", id = "count", box = Box(200, 300, 260, 420))
            button("+", id = "more", box = Box(300, 300, 420, 420))
            button("Order list", id = "list", box = Box(40, 1800, 1040, 1950))
        }

        override fun pressed(name: String?) {
            if (name == "+") count++
        }
    }

    @Test
    fun `plus, plus, plus are three presses, or he is asked`() {
        for (says in Says.entries) {
            for (isQuick in listOf(true, false)) {
                val show = Show(Cart(), says)
                show.press("Every")
                repeat(3) { show.press("+", looks = it == 2 || !isQuick) }
                val day = Cart()
                if (show.asked()) {
                    assertWithMessage("$says $isQuick").that(says).isEqualTo(Says.NOTHING)
                    if (!isQuick) assertThat(show.orders.filterIsInstance<Order.Which>().first().names).containsExactly("\u2212", "+")
                    continue
                }
                does(show, day)
                assertWithMessage("$says $isQuick").that(day.count).isEqualTo(4)
            }
        }
    }

    /** A sheet that lies at the edge until it is dragged up. */
    private class Sheet : App() {
        var isUp = false

        override fun page(): Screen = screen(APP, title = "Map") {
            button("Search here", id = "search", box = Box(40, 100, 1040, 220))
            val top = if (isUp) 400 else 1900
            text("Near you", id = "head", box = Box(40, top + 20, 600, top + 80))
            for ((k, n) in listOf("Bakery", "Chemist", "Florist").take(if (isUp) 3 else 1).withIndex()) button(n, id = "place", box = Box(0, top + 100 + k * 300, 1080, top + 390 + k * 300))
        }

        override fun pressed(name: String?) = Unit

        override fun swiped(from: Int, x: Int, up: Boolean) {
            isUp = up
        }
    }

    @Test
    fun `what came with a sheet that was dragged up is only there after the same swipe`() {
        for ((name, kinds) in listOf("Florist" to listOf(StepKind.SWIPE, StepKind.PRESS), "Bakery" to listOf(StepKind.PRESS))) {
            val show = Show(Sheet(), Says.HIDES)
            show.press("Every")
            show.swipe(500, 1950, 600)
            show.press(name)
            assertThat(show.mind.steps.drop(1).map { it.kind }).isEqualTo(kinds)
            val day = Sheet()
            does(show, day)
            assertThat(day.log).contains("press $name")
        }
    }

    /** A side menu hides the page behind it from everybody who reads the screen, but not from the finger. */
    private class Menu : App() {
        var isMenu = false
        var isList = false

        override fun page(): Screen = when {
            isList -> screen(APP, title = "Popup") {
                listOf("Unread", "All", "Favorites").forEachIndexed { k, t -> button(t, id = "text1", role = Role.CHECKBOX, box = Box(189, 137 + k * 126, 601, 263 + k * 126)) }
            }

            isMenu -> screen(APP, title = "News") {
                listOf("Coffee", "Help", "About").forEachIndexed { k, t -> button(t, box = Box(0, 800 + k * 200, 900, 1000 + k * 200)) }
            }

            else -> behind()
        }

        fun behind() = screen(APP, title = "News") {
            button("Main menu", id = "menu", box = Box(0, 128, 147, 272))
            group(role = Role.PICKER, clickable = true, box = Box(189, 137, 727, 263)) { text("Unread", id = "text1", box = Box(189, 137, 727, 263)) }
            text("Sorted by date", box = Box(40, 1200, 600, 1260))
            text("No news yet", box = Box(40, 1300, 600, 1360))
        }

        override fun pressed(name: String?) {
            if (name == "Main menu") {
                isMenu = true
            } else if (name == "Unread" && !isList) {
                isList = true
            } else {
                isList = false
            }
        }

        override fun back() {
            if (isList) {
                isList = false
            } else if (isMenu) {
                isMenu = false
            } else {
                isOpen = false
            }
        }
    }

    @Test
    fun `a drop-down list behind a side menu is reached by closing the menu, soon`() {
        val show = Show(Menu(), Says.ALL)
        show.press("Every")
        show.press("Main menu")
        // He read the menu for a long time, and then the finger went through it.
        repeat(20) { show.look() }
        show.mind.on(Sign.Down(show.now + 100))
        show.app.pressed("Unread")
        show.look()
        show.press("All")
        assertThat(show.asked()).isFalse()
        assertThat(show.mind.steps.mapNotNull { it.mark?.name }).containsExactly("Main menu", "Unread", "All").inOrder()
        val day = Menu()
        val phone = FakePhone(day)
        assertThat(phone.run(Task("t", "T", show.mind.finish(), salt = "x", hasRun = true))).isInstanceOf(RunResult.Done::class.java)
        assertThat(day.log).containsExactly("press Main menu", "press Unread", "press All").inOrder()
        assertThat(phone.now).isLessThan(15_000)
    }
}
