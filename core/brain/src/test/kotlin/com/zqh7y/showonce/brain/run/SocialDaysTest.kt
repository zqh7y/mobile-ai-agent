package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** Chats and films: counters, badges, hits and things without a name are others every day, and the button is the same. */
internal class SocialDaysTest {
    /** Everything it asked, and then what it did. */
    private fun ran(app: Made, task: Task): String {
        val phone = FakePhone(app).apply {
            onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
            onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        }
        phone.run(task)
        return (phone.questions.map { "asked" } + app.got).joinToString()
    }

    private fun ScreenBuilder.part(box: Box, id: String? = null, says: String? = null, inside: ScreenBuilder.() -> Unit = {}) =
        group(id = id, description = says, clickable = true, box = box, inside = inside)

    private fun film(day: Int, window: Boolean = false) = Made(Day(day)) {
        val by = listOf("chef.leo", "nina", "cats")[day % 3]
        val many = listOf("12.3K", "841", "1.1M")[day % 3]
        page("home", "Films") {
            part(Box(0, 0, 1080, 2200), "film_$day") {
                text(by, id = "by", box = Box(40, 1900, 500, 1960))
                text("original sound - $by", id = "music", box = Box(40, 2000, 700, 2060))
                listOf("Like video. $many likes", "Share video. $many shares").forEachIndexed { k, says ->
                    part(Box(930, 1100 + k * 200, 1060, 1260 + k * 200), listOf("heart", "arrow")[k], says) { text(many, id = "count$k", box = Box(940, 1200 + k * 200, 1050, 1250 + k * 200)) }
                }
            }
            if (got.isNotEmpty()) text("Done", id = "done", box = Box(40, 300, 500, 360))
            if (window) part(Box(200, 900, 880, 1300), "ask", "Turn on notifications")
        }
        press { what, _ -> got += if (Regex("[\\d.]+[KM]?") in what && pressed >= 0) screen(now).nodes[pressed].description.orEmpty().substringBefore(" ") else what }
    }

    @Test
    fun `the number below a heart is no name, and the heart is never taken for the arrow beside it`() {
        for ((k, name) in listOf("Like", "Share").withIndex()) {
            val task = shown(film(0)) { touch(name, false) { l, i -> l.screen.nodes[i].viewId?.endsWith(listOf("heart", "arrow")[k]) == true } }
            for (day in 1..2) assertWithMessage("$name on day $day").that(ran(film(day), task)).isEqualTo(name)
        }
    }

    /** Every number moves one button further each day. [says] is what they say besides, if anything. */
    private fun numbers(day: Int, says: ((String, String) -> String)?) = Made(Day(day)) {
        val many = listOf("12.3K", "841", "1.1M", "97")
        page("home", "Films") {
            text("For you", id = null, box = Box(60, 120, 500, 200))
            for ((k, name) in listOf("Like", "Comments", "Save", "Sound").withIndex()) {
                val n = many[(k + day) % 4]
                part(Box(930, 1100 + k * 200, 1060, 1260 + k * 200), null, says?.invoke(name, n)) { text(n, id = null, box = Box(940, 1200 + k * 200, 1050, 1250 + k * 200)) }
            }
            text(if (got.isEmpty()) "Day $day" else "Done", id = null, box = Box(40, 2000, 700, 2060))
        }
        press { _, _ -> got += listOf("Like", "Comments", "Save", "Sound")[(screen(now).nodes[pressed].box.top - 1100) / 200] }
    }

    @Test
    fun `a number that stands below another button today leads nobody to it`() {
        for ((k, name) in listOf("Like", "Comments", "Save", "Sound").withIndex()) {
            fun task(app: Made) = shown(app) { touch(name, false) { l, i -> l.screen.nodes[i].box.top == 1100 + k * 200 } }
            val named = task(numbers(0) { a, n -> "$a, $n" })
            val bare = task(numbers(0, null))
            for (day in 1..3) {
                assertWithMessage("$name on day $day").that(ran(numbers(day) { a, n -> "$a, $n" }, named)).isEqualTo(name)
                assertWithMessage("nothing but numbers, $name on day $day").that(ran(numbers(day, null), bare)).isAnyOf("asked", name)
            }
        }
    }

    private fun stories(day: Int) = Made(Day(day)) {
        page("home", "Stories") {
            text("Stories", id = "top", box = Box(60, 120, 500, 200))
            listOf("Ben", "Anna", "Dad", "Kim").let { it.drop(day) + it.take(day) }.forEachIndexed { k, name ->
                part(Box(20 + k % 2 * 520, 300 + k / 2 * 500, 520 + k % 2 * 520, 780 + k / 2 * 500), "tile") {
                    text("${k + 2}h", id = null, box = Box(40 + k % 2 * 520, 640 + k / 2 * 500, 200 + k % 2 * 520, 690 + k / 2 * 500))
                    text(name, id = null, box = Box(40 + k % 2 * 520, 700 + k / 2 * 500, 400 + k % 2 * 520, 750 + k / 2 * 500))
                }
            }
        }
        press { _, _ -> got += screen(now).let { s -> s.below(pressed).mapNotNull { s.nodes[it].text }.last() } }
    }

    @Test
    fun `the picture of a story is called like the friend and not like its age`() {
        val task = shown(stories(0)) { touch("Anna", false) { l, i -> l.screen.below(i).any { l.screen.nodes[it].text == "Anna" } } }
        for (day in 1..3) assertWithMessage("day $day").that(ran(stories(day), task)).isEqualTo("Anna")
    }

    @Test
    fun `two taps on a film are for the film, and never for a window that lies on it`() {
        val task = shown(film(0)) { twice(540, 1100) }
        fun taps(app: Made) = FakePhone(app).run {
            onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
            run(task)
            effects.count { ((it as? RunEffect.Act)?.action as? Action.PressPlace)?.twice == true }
        }
        for (day in 1..2) assertWithMessage("day $day").that(taps(film(day))).isEqualTo(1)
        assertThat(taps(film(1, window = true))).isEqualTo(0)
    }

    private fun tabs(day: Int) = Made(Day(day)) {
        val news = day + 2
        page("home", "Feed") {
            text("For you", id = "top", box = Box(60, 120, 500, 200))
            part(Box(540, 2220, 1080, 2400), "inbox", "Inbox") {
                text("Inbox", id = "tab_name", box = Box(700, 2330, 900, 2380))
                text("$news", id = "badge", box = Box(840, 2240, 900, 2290))
            }
        }
        page("inbox", "Inbox") {
            text("All activity", id = "top", box = Box(60, 120, 500, 200))
            part(Box(540, 2220, 1080, 2400), "inbox", "Inbox") {
                text("Inbox", id = "tab_name", box = Box(700, 2330, 900, 2380))
                text("${news - 1}", id = "badge", box = Box(840, 2240, 900, 2290))
            }
            big("Say hello")
        }
        press { what, _ -> if (at == "home") go("inbox") else got += what }
    }

    @Test
    fun `a tab with one more new message isn't open already`() {
        val task = shown(tabs(0)) {
            touch("inbox", false) { l, i -> l.screen.nodes[i].viewId?.endsWith("inbox") == true }
            tap("Say hello")
        }
        for (day in 1..3) assertWithMessage("day $day").that(ran(tabs(day), task)).isEqualTo("Say hello")
    }

    private fun search(vararg hits: String) = Made(Day(0)) {
        page("home", "Search") {
            node(Node(role = Role.FIELD, viewId = "com.chat:id/query", text = typed["query"], hint = "Search", editable = true, clickable = true, box = Box(60, 100, 1000, 220)))
            if (typed["query"] != null) {
                hits.forEachIndexed { k, name ->
                    part(Box(0, 260 + k * 160, 1080, 410 + k * 160), "hit") {
                        text(name, id = "name", box = Box(180, 280 + k * 160, 700, 340 + k * 160))
                        text("Friend", id = "about", box = Box(180, 345 + k * 160, 700, 400 + k * 160))
                    }
                }
            }
        }
        page("item", "Profile") { text("Profile", id = "top", box = Box(60, 120, 500, 200)) }
        press { what, _ ->
            got += what
            go("item")
        }
    }

    @Test
    fun `a search with more hits than in the show finds the one with the name, and asks when two have it`() {
        val task = shown(search("Ivy")) {
            type("ivy", taps = false)
            tap("Ivy")
        }
        assertThat(ran(search("Ivy League", "Ivy", "Olivia"), task)).isEqualTo("Ivy")
        assertThat(ran(search("Ivy", "Ivy"), task)).isEqualTo("asked")
        assertThat(ran(search("Ivy League", "Olivia"), task)).isEqualTo("asked")
    }

    /** Nothing in this chat says what it is, and an update gives all of it new ids. */
    private fun chat(day: Int, ids: Boolean, who: String = "Ben", more: Boolean = false) = Made(Day(day)) {
        fun id(k: Int) = if (ids) "${'a' + day % 5}$k${'x' - day % 7}" else null
        val at0 = id(0).orEmpty()
        page("home", "Chats") { part(Box(0, 300, 1080, 480), id(9)) { text("Ben", id = id(8), box = Box(180, 320, 700, 380)) } }
        page("chat", "") {
            icon("Back", id = id(1), box = Box(10, 90, 130, 210))
            text(who, id = id(2), box = Box(150, 100, 700, 200))
            text("hey $day", id = id(3), box = Box(40, 300, 700, 420))
            val text = typed[at0]
            node(Node(role = Role.FIELD, viewId = id(0)?.let { "com.chat:id/$it" }, text = text, editable = true, clickable = true, box = Box(40, 2240, 860, 2360)))
            if (text != null) node(Node(role = Role.BUTTON, viewId = id(4)?.let { "com.chat:id/$it" }, clickable = true, box = Box(900, 2240, 1060, 2360)))
            if (text != null && more) node(Node(role = Role.BUTTON, viewId = id(5)?.let { "com.chat:id/$it" }, clickable = true, box = Box(865, 2240, 895, 2360)))
        }
        press { what, _ ->
            if (what == "Ben") {
                go("chat")
            } else if (what.isEmpty() && at == "chat" && typed.remove(at0) != null) {
                got += "sent to $who"
            }
        }
    }

    @Test
    fun `in the chat of the right one the only field and the only arrow behind it need no name`() {
        for (ids in listOf(false, true)) {
            val task = shown(chat(0, ids)) {
                tap("Ben")
                type("hi")
                touch("arrow", false) { l, i -> l.screen.nodes[i].box.left == 900 }
            }
            for (day in 1..2) assertWithMessage("$ids, day $day").that(ran(chat(day, ids), task)).isEqualTo("sent to Ben")
            assertWithMessage("somebody else").that(ran(chat(1, ids, who = "Kim"), task)).doesNotContain("sent")
            assertWithMessage("two arrows").that(ran(chat(1, ids, more = true), task)).doesNotContain("sent")
        }
    }
}
