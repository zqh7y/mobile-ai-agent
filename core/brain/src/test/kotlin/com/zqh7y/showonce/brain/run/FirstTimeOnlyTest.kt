package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import org.junit.Test

/** He shows a task in an app that he opens for the first time. The next day the app doesn't say hello and knows who he is. */
class FirstTimeOnlyTest {
    private fun app(day: Int, start: String) = Made(Day(day)) {
        at = start
        page("terms", "Garden") {
            big("English", id = "en", top = 500)
            switch(state["agree"] != null, "I agree to the terms", id = "agree", role = Role.CHECKBOX, box = Box(60, 900, 1020, 1020))
            big("Continue", id = "go", top = 1_300)
        }
        page("login", "Sign in to Garden") {
            line("Nice to see you", "hello", 200)
            field("Email", id = "mail", text = typed["mail"], box = Box(60, 400, 1020, 540))
            field("Password", id = "pass", text = typed["pass"], password = true, box = Box(60, 640, 1020, 780))
            big("Log in", id = "login", top = 900)
        }
        page("who", "Who is gardening?") {
            line("Everybody has beds of their own", "sub", 200)
            big("Leo", id = "leo", top = 500)
            big("Mia", id = "mia", top = 700)
        }
        page("home", "My garden") {
            line("Nine beds, all green", "sum", 200)
            line("Rain on Friday", "rain", 300)
            big("Water everything", id = "water", top = 900)
            big("Plants", id = "plants", top = 1_200)
        }
        press { what, _ ->
            got += what
            when (what) {
                "I agree to the terms" -> if (state.remove("agree") == null) state["agree"] = "1"
                "Continue" -> at = "login"
                "Log in", "Leo", "Mia" -> at = "home"
            }
        }
    }

    @Test
    fun `terms and a login are not looked for once they are behind him`() {
        val task = shown(app(0, "terms")) {
            tap("I agree to the terms")
            tap("Continue")
            type("me", "mail")
            type("geheim", "pass", password = true)
            tap("Log in")
            tap("Water everything")
        }
        val next = app(1, "home")
        val phone = FakePhone(next, RunMachine())
        assertWithMessage("${phone.questions}").that(phone.run(task)).isInstanceOf(RunResult.Done::class.java)
        assertThat(next.got).containsExactly("Water everything")
        assertThat(phone.questions).isEmpty()
    }

    @Test
    fun `who it is for is no hello`() {
        val task = shown(app(0, "who")) {
            tap("Leo")
            tap("Water everything")
        }
        val next = app(1, "home")
        val phone = FakePhone(next, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isNotEmpty()
        assertThat(next.got).isEmpty()
    }

    private fun rows(day: Int, words: List<String>) = Made(Day(day)) {
        page("home", "Feeds") {
            words.forEachIndexed { k, w ->
                val top = 400 + k * 220
                group(id = "container_menu", clickable = true, box = Box(42, top, 1_038, top + 180)) {
                    text(w, box = Box(42, top, 1_038, top + 90))
                    text("Off", id = "text_subtitle", box = Box(42, top + 90, 1_038, top + 180))
                }
            }
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `a line that is called subtitle is not the name`() {
        val task = shown(rows(0, listOf("Mark as read", "Keep for a while", "Loud"))) { touch("keep", false) { l, i -> l.screen.nodes[i].box.top == 620 } }
        val next = rows(1, listOf("Dark", "Mark as read", "Keep for a while", "Loud"))
        val phone = FakePhone(next, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(next.got.single()).contains("Keep for a while")
    }

    @Test
    fun `a finger on the page that is still loading is no step`() {
        val app = Made(Day(0)) {
            page("home", "Mines") {
                if (state["ready"] == null) {
                    text("Loading…", id = "wait", box = Box(300, 900, 800, 980))
                    node(com.zqh7y.showonce.model.Node(role = Role.METER, viewId = "com.chat:id/bar", box = Box(100, 1_000, 980, 1_100)))
                } else {
                    big("Play", id = "play")
                }
            }
            press { what, _ -> got += what }
        }
        val task = shown(app) {
            // The page comes right after the finger.
            app["ready"] = "1"
            place(500, 1_050)
            tap("Play")
        }
        assertThat(task.flat.map { it.step.mark?.text }).containsExactly(null, "Play").inOrder()
    }

    private fun tiles(day: Int, names: List<String>) = Made(Day(day)) {
        page("home", "Net") {
            text("Net", id = "title", box = Box(40, 120, 600, 200))
            list(id = "tiles", box = Box(0, 300, 1_080, 2_000)) {
                names.forEachIndexed { k, name ->
                    val top = 300 + k * 200
                    row(id = "tile", clickable = true, box = Box(0, top, 1_080, top + 190)) { text(name, box = Box(40, top + 50, 800, top + 120)) }
                }
            }
        }
        page("one", "Security") {
            text("Security", id = "title", box = Box(40, 120, 600, 200))
            text("All is well", box = Box(40, 600, 900, 680))
            big("Protection", id = "protection")
        }
        press { what, _ ->
            if (what.contains("Risk")) go("one")
            got += what
        }
    }

    @Test
    fun `a page that is called like another tile is nobody's chat`() {
        val names = listOf("Risk detected", "Security", "Speed", "Wi-Fi")
        val task = shown(tiles(0, names)) {
            tap("Risk detected")
            tap("Protection")
        }
        val next = tiles(1, names)
        val phone = FakePhone(next, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(next.got.last()).contains("Protection")
    }
}
