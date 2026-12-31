package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** A sentence that didn't stand at the button in the show. */
class NewLinesTest {
    private val hash = WordHash("new lines")

    private fun page(vararg lines: String, button: String = "Go", low: String? = null): Screen = screen("com.example", title = "App") {
        text(lines[0], box = Box(150, 110, 900, 180))
        lines.drop(1).forEachIndexed { n, l -> text(l, box = Box(40, 260 + n * 80, 1040, 320 + n * 80)) }
        button(button, box = Box(40, 700, 1040, 820))
        low?.let { text(it, box = Box(40, 2200, 1040, 2260)) }
    }

    private fun node(s: Screen) = s.nodes.indexOfFirst { it.clickable }

    private fun step(shown: Screen, once: Boolean = false, doubt: Doubt? = null) =
        Step("s1", StepKind.PRESS, MarkMaker.mark(shown, node(shown), hash), once = once, doubt = doubt)

    private fun news(shown: Screen, today: Screen, once: Boolean = false, mine: List<String> = emptyList()): List<String> =
        NewLines.of(Look(today), node(today), step(shown, once), hash, mine).map { it.line }

    @Test
    fun `a new sentence at the button waits, in any language`() {
        val shown = page("Hall", "Lamp is ready")
        assertThat(news(shown, page("Hall", "Lamp is ready", "This press joins you to the choir"))).containsExactly("this press joins you to the choir")
        assertThat(news(shown, page("Hall", "Lamp is ready", "Нажавший кнопку поёт первым"))).hasSize(1)
        assertThat(news(shown, page("Hall", "Lamp is ready", "このボタンを押すと当番になります"))).hasSize(1)
    }

    @Test
    fun `what was there may stay, also in one line with something else`() {
        val shown = page("Hall", "Lamp is ready for the night.", "Rings in 8 h 10 min", "3 of 8 glasses, 28 December")
        assertThat(news(shown, shown)).isEmpty()
        assertThat(news(shown, page("Hall", "Lamp is ready for the night.", "Rings in 55 min", "5 of 8 glasses, 2 January"))).isEmpty()
        assertThat(news(page("Hall", "Lamp is on", "Doors are shut"), page("Hall", "Lamp is on · Doors are shut"))).isEmpty()
    }

    @Test
    fun `short words, times and counted messages change every day`() {
        val shown = page("Hall", "Cloudy")
        assertThat(news(shown, page("Hall", "Light rain", "Yesterday at 21:40", "3 new messages", "19°"))).isEmpty()
    }

    @Test
    fun `what the app is doing right now is no news`() {
        val shown = page("Hall", "Cloudy")
        assertThat(news(shown, page("Hall", "Cloudy", "Looking for rooms close to you…"))).isEmpty()
        assertThat(news(shown, page("Hall", "Cloudy", "正在搜索附近的房间..."))).isEmpty()
        // The same three dots, and it is about the button, about money or about how many.
        assertThat(news(shown, page("Hall", "Cloudy", "Go joins you to the whole choir..."))).hasSize(1)
        assertThat(news(shown, page("Hall", "Cloudy", "Your card will be charged right away..."))).hasSize(1)
        assertThat(news(shown, page("Hall", "Cloudy", "This will take 40 gems from you..."))).hasSize(1)
        assertThat(news(shown, page("Hall", "Cloudy", "Everybody in the hall can hear you now"))).hasSize(1)
    }

    @Test
    fun `so many of something is a price`() {
        assertThat(news(page("Castle", "Free"), page("Castle", "40 gems"))).hasSize(1)
        assertThat(news(page("Castle", "Free"), page("Castle", "Entry 5 €"))).hasSize(1)
    }

    @Test
    fun `far away from the button nobody speaks about it`() {
        assertThat(news(page("Hall", "Cloudy"), page("Hall", "Cloudy", low = "The choir meets in the old mill again"))).isEmpty()
    }

    @Test
    fun `another one in the line for whom it is`() {
        val shown = page("Share", "To: Tom", button = "Send")
        assertThat(news(shown, page("Share", "To: Parents", button = "Send"), once = true)).hasSize(1)
        assertThat(news(shown, page("Share", "To: Ben", button = "Send"), once = true, mine = listOf("Ben"))).isEmpty()
        assertThat(news(page("Mia", "active now"), page("Mia and 46 others", "active now"))).hasSize(1)
    }

    @Test
    fun `the page in another language is no new sentence`() {
        val shown = page("Hall", "The lamp is ready for you", "Press when you like", button = "Go")
        assertThat(news(shown, page("Flur", "Die Lampe ist bereit für dich", "Drücke, wann du magst", button = "Los"))).isEmpty()
    }

    @Test
    fun `his yes is remembered, and after two days with something else the page may vary`() {
        val shown = page("Story", "It was a dark and stormy night")
        fun today(text: String) = page("Story", text)
        var step = step(shown)
        fun ask(text: String) = today(text).let { NewLines.of(Look(it), node(it), step, hash) }
        fun yes(text: String) {
            step = step.copy(doubt = Doubt(fine = step.doubt?.fine.orEmpty() + NewLines.signs(ask(text), step, hash)))
        }
        assertThat(ask("The captain looked at the sea")).hasSize(1)
        yes("The captain looked at the sea")
        assertThat(ask("The captain looked at the sea")).isEmpty()
        assertThat(ask("Nobody came back that winter")).hasSize(1)
        yes("Nobody came back that winter")
        assertThat(ask("In spring the snow was gone")).isEmpty()
        assertThat(ask("Go puts you on the list")).hasSize(1)
        assertThat(ask("From here on 40 gems a page")).hasSize(1)
    }

    @Test
    fun `what somebody wrote in a chat isn't said about the button, a line of the app is`() {
        fun chat(vararg messages: String, notice: String? = null) = screen("com.example", title = "Mia") {
            text("Mia", box = Box(150, 110, 900, 180))
            group("messages", box = Box(0, 300, 1080, 2000)) {
                messages.forEachIndexed { n, m ->
                    group("bubble", box = Box(40, 1300 + n * 220, 1040, 1500 + n * 220)) {
                        text("Mia", box = Box(80, 1320 + n * 220, 1000, 1380 + n * 220))
                        text(m, "message", box = Box(80, 1400 + n * 220, 1000, 1460 + n * 220))
                    }
                }
            }
            notice?.let { text(it, "notice", box = Box(40, 2010, 1040, 2060)) }
            field("Message", box = Box(40, 2100, 800, 2220))
            button("Send", box = Box(840, 2100, 1040, 2220))
        }
        val shown = chat("Good evening", "See you")
        fun news(today: Screen) = today.nodes.indexOfFirst { it.text == "Send" }.let { b ->
            val at = shown.nodes.indexOfFirst { it.text == "Send" }
            NewLines.of(Look(today), b, Step("s1", StepKind.PRESS, MarkMaker.mark(shown, at, hash), once = true), hash)
        }
        assertThat(news(chat("See you", "The pizza was $24.50"))).isEmpty()
        assertThat(news(chat("See you", "Good night", notice = "Each message costs $0.20"))).hasSize(1)
    }
}
