package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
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

/** An app that was left open on another page, and pages that an app shows only the first time. */
class LeftElsewhereTest {
    private val hash = WordHash("m")
    private val marks = Marks(hash)

    /** An app for walks. "Back" does nothing on the page with the map, like in many games. */
    private class Walks(private val start: String, private val left: String? = null, private val draft: String? = null, private val pace: String = "120") : World() {
        var page = ""

        fun at(name: String): Screen = when (name) {
            "" -> screen("com.home") { icon("Walks") }

            "hello" -> screen("com.walks") {
                text("Welcome to Walks")
                text("Find a walk near you")
                button("Next", id = "next")
            }

            "ready" -> screen("com.walks") {
                text("Nearly there")
                text("You can change all of this later")
                button("Get started", id = "begin")
            }

            "home" -> screen("com.walks") {
                text("Walks near you")
                button("Forest", id = "forest")
                button("Lake", id = "lake")
                button("Settings", id = "settings")
                button(id = "drawer", description = "Open navigation drawer")
                button("Pace", id = "pace")
            }

            "menu" -> screen("com.walks") {
                text("Profile", id = "profile")
                button("Everything about you", id = "you")
                button("Notes for later", id = "later")
            }

            "tempo" -> screen("com.walks") {
                text("How fast do you walk?", id = "fast")
                field("Steps", id = "steps", text = pace)
                button("Slowly", id = "slowly")
            }

            "forest" -> screen("com.walks") {
                text("Forest")
                text("Four miles, mostly flat")
                button("Show the map", id = "map")
            }

            "sounds" -> screen("com.walks") {
                text("Sounds of the forest")
                text("Birds and wind")
                field("Voice", id = "voice", text = "Whole walk", box = Box(40, 500, 900, 640))
                button(id = "end_icon", description = "Show dropdown menu", box = Box(900, 500, 1040, 640))
            }

            else -> screen("com.walks") {
                text("Your diary")
                text("What did you see today?")
                field("Diary", id = "diary", text = draft)
                button("Pictures", id = "pictures")
            }
        }

        override fun screen(now: Long) = at(page)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> {
                    note(if (a.atStart) "open at start" else "open")
                    page = if (a.atStart) start else left ?: start
                }

                is Action.Back -> {
                    note("back")
                    // Out of the menu "Back" leads out of the app, like on new phones.
                    page = mapOf("menu" to "", "tempo" to "home")[page] ?: page
                }

                is Action.Press -> {
                    val name = Look(on).face(a.node).name
                    note("press $name")
                    page = mapOf("Next" to "ready", "Get started" to "home", "Forest" to "forest", "Open navigation drawer" to "menu", "Pace" to "tempo")[name] ?: page
                }

                else -> note("$a")
            }
        }
    }

    private val shown = Walks("hello")

    private fun press(id: String, page: String, name: String, after: String) = Step(
        id,
        StepKind.PRESS,
        marks.of(shown.at(page), name, after = shown.at(after)),
        expected = Expected(newScreen = true, anyChange = true, screen = Look(shown.at(after)).print(hash)),
    )

    private val open = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.walks", appName = "Walks"))
    private val next = press("s2", "hello", "Next", "ready")
    private val begin = press("s3", "ready", "Get started", "home")
    private val forest = press("s4", "home", "Forest", "forest")

    private fun task(vararg s: Step) = Task("t", "Walk", s.toList(), salt = "m", hasRun = true)

    @Test
    fun `an app that was left on another page begins at its start before anybody is asked`() {
        val w = Walks(start = "home", left = "diary")
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, forest))).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log).containsAtLeast("open", "open at start", "press Forest").inOrder()
        assertThat(phone.questions).isEmpty()
    }

    @Test
    fun `a page with something written on it is left alone`() {
        val w = Walks(start = "home", left = "diary", draft = "A heron, two foxes and")
        val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
        phone.run(task(open, forest))
        assertThat(phone.questions).hasSize(1)
        assertThat(w.log).containsExactly("open")
    }

    /** In the show he closed it again with a swipe, and nothing tells of that. */
    private fun aside(name: String) = Step("s6", StepKind.PRESS, marks.of(shown.at("home"), name), expected = Expected(anyChange = true))

    @Test
    fun `a menu that he closed again in the show is left, and the app opened anew`() {
        val w = Walks(start = "home")
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, aside("Open navigation drawer"), forest))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(w.log).containsAtLeast("press Open navigation drawer", "back", "open at start", "press Forest").inOrder()
    }

    @Test
    fun `a number that stood in the field from the start is no draft`() {
        for ((pace, isLeft) in listOf("120" to true, "My knee hurts" to false)) {
            val w = Walks(start = "home", pace = pace)
            val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
            phone.run(task(open, aside("Pace"), forest))
            assertWithMessage(pace).that("press Forest" in w.log).isEqualTo(isLeft)
            assertWithMessage(pace).that(phone.questions.isEmpty()).isEqualTo(isLeft)
        }
    }

    private val map = Step("s5", StepKind.PRESS, marks.of(shown.at("forest"), "Show the map"), expected = Expected(anyChange = true))

    @Test
    fun `an app that comes back to where it was left needs the first step no more`() {
        val w = Walks(start = "forest")
        val phone = FakePhone(w)
        phone.run(task(open, forest, map))
        assertThat(w.log.filter { it.startsWith("press") }.distinct()).containsExactly("press Show the map")
        assertThat(w.log).contains("open at start")
    }

    @Test
    fun `when nothing comes after it, or another page is open, he is asked`() {
        for ((page, steps) in listOf("forest" to arrayOf(open, forest), "diary" to arrayOf(open, forest, map))) {
            val w = Walks(start = page)
            val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
            phone.run(task(*steps))
            assertWithMessage(page).that(phone.questions).hasSize(1)
            assertWithMessage(page).that(w.log.filter { it.startsWith("press") }).isEmpty()
        }
    }

    @Test
    fun `what was chosen from a list is nothing that somebody wrote`() {
        val w = Walks(start = "home", left = "sounds")
        val phone = FakePhone(w)
        assertThat(phone.run(task(open, forest))).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
    }

    @Test
    fun `pages that only say hello the first time are left out together`() {
        val w = Walks(start = "home")
        val phone = FakePhone(w)
        val r = phone.run(task(open, next, begin, forest))
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(w.log.filter { it.startsWith("press") }).containsExactly("press Forest")
        assertThat(phone.questions).isEmpty()
        // The first day after a new start of everything they are there again.
        val fresh = Walks(start = "hello")
        FakePhone(fresh).run(task(open, next, begin, forest))
        assertThat(fresh.log).containsExactly("open", "press Next", "press Get started", "press Forest").inOrder()
    }

    @Test
    fun `a step that does something is never taken for a page that says hello`() {
        val w = Walks(start = "home")
        val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
        phone.run(task(open, next.copy(once = true), begin, forest))
        assertThat(phone.questions).hasSize(1)
        assertThat(w.log.filter { it.startsWith("press") }).isEmpty()
    }
}
