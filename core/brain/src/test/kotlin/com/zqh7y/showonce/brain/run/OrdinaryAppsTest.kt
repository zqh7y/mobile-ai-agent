package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** Servers, food diaries, habits, podcasts and games on other days. */
internal class OrdinaryAppsTest {
    /** Everything it asked, and then what it did. */
    private fun ran(app: Made, task: Task): String {
        val phone = FakePhone(app).apply {
            onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
            onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        }
        phone.run(task)
        return (phone.questions.map { "asked" } + phone.turns.map { "his" } + app.got).joinToString()
    }

    private fun ScreenBuilder.part(box: Box, says: String? = null, inside: ScreenBuilder.() -> Unit = {}) =
        group(clickable = true, description = says, box = box, inside = inside)

    /** The browser says at the address how many pages are open. */
    private fun form(tabs: Int) = Made(Day(1)) {
        page("home", "Sign up") {
            field("Search or type an address", id = "url", text = "example.org", box = Box(150, 90, 760, 200))
            icon("$tabs open tabs", id = "tabs", box = Box(780, 90, 900, 200))
            group(id = "page", role = Role.WEB, box = Box(0, 220, 1080, 2400)) {
                text("Your name", id = null, box = Box(40, 500, 800, 560))
                field(null, id = "name", text = typed["name"], box = Box(40, 580, 1040, 700))
                button("Send", id = null, box = Box(40, 760, 500, 900))
            }
        }
        press { what, _ -> if (what == "Send") got += "Send ${typed.remove("name")}" }
    }

    @Test
    fun `how many pages are open in the browser has nothing to do with the form`() {
        val task = shown(form(3)) {
            type("Ann", id = "name")
            tap("Send")
        }
        assertThat(ran(form(7), task).removePrefix("asked, ")).isEqualTo("Send Ann")
    }

    /** Nothing is written in the cards: each of them is read aloud as a whole, and a picture without a word stands in it. */
    private fun meals(day: Int) = Made(Day(day)) {
        page("home", "Food") {
            line("${1_500 - day * 100} kcal left", "left", 120)
            val all = listOf("Breakfast", "Lunch", "Dinner").let { if (day == 2) listOf("Training") + it else it }
            all.forEachIndexed { k, name ->
                part(Box(20, 320 + k * 280, 1060, 580 + k * 280), "$name\n${(k * 90 + day * 35) % 500} kcal") {
                    icon("Add", id = null, box = Box(900, 370 + k * 280, 1040, 510 + k * 280))
                }
            }
        }
        press { _, _ -> got += screen(now).let { s -> s.nodes[s.nodes[pressed].parent].description.orEmpty().lines()[0] } }
    }

    @Test
    fun `add in a card that is only read aloud belongs to this card`() {
        val task = shown(meals(0)) { touch("Add", false) { l, i -> l.screen.nodes[i].box.top == 650 } }
        for (day in 1..3) assertWithMessage("day $day").that(ran(meals(day), task)).isEqualTo("Lunch")
    }

    /** What waits is said in words, and a little number stands beside the name. */
    private fun servers(day: Int) = Made(Day(day)) {
        fun ScreenBuilder.side() = listOf("Messages", "Gamers", "Gamers IL").let { if (day == 2) it.reversed() else it }.forEachIndexed { k, s ->
            icon(
                s + if ((k + day) % 2 == 0) {
                    ", ${day + 2} mentions"
                } else if (day == 3) {
                    ", unread"
                } else {
                    ""
                },
                id = null,
                box = Box(10, 120 + k * 170, 160, 270 + k * 170),
            )
        }
        page("home", "Chats") { side() }
        page("server", "Gamers") {
            side()
            listOf("rules", "general", "general-2").forEachIndexed { k, c ->
                val waits = (k + day) % 2 == 1
                part(Box(190, 260 + k * 130, 1070, 380 + k * 130), (if (waits) "unread, " else "") + "$c (text channel)") {
                    text(c, id = null, box = Box(280, 280 + k * 130, 900, 350 + k * 130))
                    if (waits) text("${day + 2}", id = null, box = Box(980, 290 + k * 130, 1040, 340 + k * 130))
                }
            }
        }
        press { _, _ ->
            val n = screen(now).nodes[pressed]
            if (at == "home" && n.description.orEmpty().substringBefore(",") == "Gamers") go("server") else got += n.description.orEmpty()
        }
    }

    @Test
    fun `how much waits in a channel is no part of its name`() {
        val task = shown(servers(0)) {
            touch("Gamers", false) { l, i -> l.screen.nodes[i].description?.substringBefore(",") == "Gamers" }
            touch("general", false) { l, i -> "general (" in l.screen.nodes[i].description.orEmpty() }
        }
        for (day in 1..3) assertWithMessage("day $day").that(ran(servers(day), task).removePrefix("unread, ")).isEqualTo("general (text channel)")
    }

    private fun rooms(day: Int) = Made(Day(day)) {
        page("home", "Rooms") {
            listOf("Team", "Team 2", "Family").let { it.drop(day) + it.take(day) }.forEachIndexed { k, name ->
                part(Box(20, 300 + k * 200, 1060, 480 + k * 200)) { text(name, id = null, box = Box(60, 320 + k * 200, 600, 400 + k * 200)) }
            }
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `beside the one with the very name the one with a number is another one`() {
        val task = shown(rooms(0)) { tap("Team") }
        for (day in 1..2) assertWithMessage("day $day").that(ran(rooms(day), task)).isEqualTo("Team")
    }

    private fun habits(day: Int) = Made(Day(day)) {
        page("home", "Habits") {
            for (k in 0..6) {
                val says = "${"SMTWTFS"[(k + day) % 7]}\n${1 + (18 + day + k) % 31}"
                node(Node(role = Role.GROUP, description = says, clickable = true, selected = k == 6, box = Box(k * 154, 270, k * 154 + 150, 400)))
            }
            listOf("Read", "Meditate", "Walk").forEachIndexed { k, s ->
                part(Box(20, 450 + k * 220, 1060, 650 + k * 220)) {
                    text(s, id = null, box = Box(60, 470 + k * 220, 600, 540 + k * 220))
                    icon(if (s in got) "Completed" else "Complete", id = null, box = Box(900, 490 + k * 220, 1030, 620 + k * 220))
                }
            }
        }
        press { _, _ -> got += listOf("Read", "Meditate", "Walk")[(screen(now).nodes[pressed].box.top - 490) / 220] }
    }

    @Test
    fun `today is another day in the line of days, and that is no other choice`() {
        val task = shown(habits(0)) { touch("Complete", false) { l, i -> l.screen.nodes[i].box.top == 710 } }
        for (day in listOf(1, 2, 7, 8)) assertWithMessage("day $day").that(ran(habits(day), task)).isEqualTo("Meditate")
    }

    /** The app keeps the day that was open last. */
    private fun booking(open: Int) = Made(Day(1)) {
        page("home", "Court") {
            for (k in 0..6) {
                node(Node(role = Role.BUTTON, text = "${"FSSMTWT"[k]} ${20 + k}", clickable = true, selected = k == open, box = Box(k * 154, 270, k * 154 + 150, 400)))
            }
            big("Book")
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `what is booked is booked for the day from the show`() {
        val task = shown(booking(0)) { tap("Book") }
        assertThat(ran(booking(0), task)).endsWith("Book")
        assertThat(ran(booking(3), task)).isEqualTo("his")
    }

    private fun players(chosen: Int) = Made(Day(1)) {
        page("home", "Game") {
            for (k in 1..5) node(Node(role = Role.BUTTON, text = "$k", clickable = true, selected = k == chosen, box = Box(k * 180 - 140, 300, k * 180, 420)))
            big("Start")
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `how many play is a choice, although the numbers stand in one line`() {
        val task = shown(players(2)) { tap("Start") }
        assertThat(ran(players(2), task)).isEqualTo("Start")
        assertThat(ran(players(4), task)).isEqualTo("his")
    }

    private val topics = listOf("Rain", "Markets", "Sleep", "Coffee", "Trains", "Cats", "Moon")

    private fun episodes(day: Int) = Made(Day(day)) {
        page("home", "Morning Talk") {
            rows("episodes", 300, (210 + day downTo 204 + day).map { listOf("$it. ${topics[it % 7]}", "${30 + it % 20} min") }, clickable = false) { _, y ->
                icon("Play", id = "play", box = Box(900, y + 40, 1020, y + 150))
            }
        }
        press { _, row -> got += row.orEmpty().substringBefore(".") }
    }

    @Test
    fun `a newer episode came on top, so he is asked until he has said twice that he wants the newest`() {
        var task = shown(episodes(0)) { tapIn("210. Rain", "Play") }
        val asked = (1..5).map { day ->
            val app = episodes(day)
            val phone = FakePhone(app)
            phone.onAsk = { _, p ->
                p.now += 2_000
                val s = app.screen(p.now)
                val first = s.nodes.indices.first { s.nodes[it].description == "Play" }
                app.byUser = true
                app.act(Action.Press(first, hold = false, byFinger = false), s, first, p.now)
                app.byUser = false
                listOf(RunEvent.UserPressed(Look(s), first, p.now))
            }
            phone.run(task, today = Day(day).date)
            task = phone.saved ?: task
            assertWithMessage("day $day").that(app.got).containsExactly("${210 + day}")
            phone.questions.size
        }
        assertThat(asked).containsExactly(1, 1, 0, 0, 0).inOrder()
    }

    /** It tells nothing about itself, and until it is there a circle turns. */
    private fun game(wait: Long) = Made(Day(1)) {
        page("home", "Game") {
            if (now < openedAt + 300 + wait) {
                text("Loading the farm", id = null, box = Box(300, 1300, 780, 1360))
                node(Node(role = Role.PROGRESS, box = Box(480, 1100, 600, 1220)))
            } else {
                node(Node(role = Role.GROUP, box = Box(0, 0, 1080, 2400)))
                node(Node(role = Role.GROUP, box = Box(0, 0, 1080, 2400)))
            }
        }
    }

    @Test
    fun `a place is pressed when the circle is gone, and not before`() {
        val task = shown(game(0)) { place(540, 1_800) }
        var turns = true
        val app = game(4_000)
        FakePhone(app).apply {
            during = { a, p ->
                if (a.action is Action.PressPlace) turns = app.screen(p.now).nodes.any { it.role == Role.PROGRESS }
                emptyList()
            }
            run(task)
        }
        assertThat(turns).isFalse()
    }
}
