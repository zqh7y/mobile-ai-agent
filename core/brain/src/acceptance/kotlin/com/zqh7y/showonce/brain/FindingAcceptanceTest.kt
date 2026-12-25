package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.LearnedMark
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import org.junit.Test

/** The right button is there and has to be found, although something harmless has changed. */
class FindingAcceptanceTest : AcceptanceTest() {
    /** A driver's page. The test is about the button. [news] are more lines on top that move everything down. */
    private fun shift(
        word: String = "Go online",
        news: List<String> = emptyList(),
        width: Int = 1080,
        height: Int = 2400,
        zoom: Int = 1,
        rtl: Boolean = false,
        id: (String) -> String? = { it },
    ): Scene = scene("com.taxi.driver", title = "Shift", width = width, height = height, rtl = rtl) {
        var top = 120

        fun next(wide: Int, high: Int): Box {
            val left = if (rtl) width - 40 - wide * zoom else 40
            return Box(left, top, left + wide * zoom, top + high * zoom).also { top = it.bottom + 40 }
        }
        news.forEach { text(it, id = id("news"), box = next(480, 60)) }
        text("Good morning", id = id("greeting"), box = next(400, 60))
        text("Oak Street", id = id("street"), box = next(300, 60))
        val target = button(word, id = id("go"), box = next(440, 130))
        button("History", id = id("history"), box = next(300, 130))
        target
    }

    private val news = listOf("Roads are icy", "Tomorrow is a holiday", "New map", "Two new drivers")

    @Test
    fun `the same screen again`() = assertPresses(shift().step(), shift())

    @Test
    fun `moved down by news on top`() = assertPresses(shift().step(), shift(news = news))

    @Test
    fun `capital letters today`() = assertPresses(shift().step(), shift("GO ONLINE"))

    @Test
    fun `text twice as big`() = assertPresses(shift().step(), shift(zoom = 2))

    @Test
    fun `phone turned to landscape`() = assertPresses(shift().step(), shift(width = 2400, height = 1080))

    @Test
    fun `phone language from right to left, everything stands on the other side`() =
        assertPresses(shift().step(), shift(rtl = true))

    @Test
    fun `an app without any ids`() =
        assertPresses(shift(id = { null }).step(), shift(news = news.take(1), id = { null }))

    @Test
    fun `new ids or no ids any more after an update`() {
        assertPressesOrAsks(shift().step(), shift(id = { "${it}_v2" }))
        assertPressesOrAsks(shift().step(), shift(id = { null }))
    }

    @Test
    fun `only the number on the button is another one`() {
        listOf(
            "Inbox (3)" to "Inbox (7)",
            "Чаты 12" to "Чаты 5",
            "New 3" to "New 99+",
            "Today at 9:14" to "Today at 18:05",
            "Today, December 24" to "Today, January 3",
            "Сегодня, 24 декабря" to "Сегодня, 3 января",
            "1,204 followers" to "987 followers",
            "Chats (2)" to "Chats",
        ).forEach { (then, today) ->
            val now = shift(today)
            expect.withMessage("'%s' that became '%s'", then, today)
                .that((shift(then).step().on(now.screen) as? Answer.Found)?.node)
                .isEqualTo(now.target)
        }
    }

    @Test
    fun `everything around it says something else today`() {
        fun lesson(vararg lines: String) = scene(title = "Lesson") {
            lines.forEachIndexed { i, line -> text(line, id = "line_$i") }
            button("Continue", id = "continue")
        }
        assertPresses(
            lesson("Rivers of Europe", "6 minutes left", "Well done").step(),
            lesson("Birds in winter", "Just started", "Good luck"),
        )
    }

    @Test
    fun `the buttons changed places and took their ids along`() {
        fun page(vararg words: String, target: Int) = scene(title = "Photo") {
            text("Sunset at the lake", id = "title")
            val buttons = words.map { button(it, id = it.lowercase()) }
            buttons[target]
        }
        assertPresses(
            page("Share", "Rotate", "Crop", target = 0).step(),
            page("Crop", "Rotate", "Share", target = 2),
        )
    }

    @Test
    fun `a picture with a description`() {
        fun chat(vararg icons: String, target: Int) = scene(title = "Mia") {
            text("Mia", id = "title")
            val buttons = icons.mapIndexed { i, name -> icon(name, box = Box(40 + i * 200, 2200, 160 + i * 200, 2320)) }
            buttons[target]
        }
        assertPresses(chat("Call", "Attach", target = 1).step(), chat("Call", "Camera", "Attach", target = 2))
    }

    @Test
    fun `a picture that only has a word next to it`() {
        fun lamps(vararg rooms: String, target: Int) = scene(title = "Lamps") {
            text("Lamps")
            val icons = rooms.mapIndexed { i, room ->
                val top = 400 + i * 220
                val icon = icon(box = Box(40, top, 180, top + 140))
                text(room, box = Box(220, top + 40, 620, top + 100))
                icon
            }
            icons[target]
        }
        val step = lamps("Kitchen", "Bedroom", "Hall", target = 1).step()
        assertPresses(step, lamps("Kitchen", "Bedroom", "Hall", target = 1))
        assertPressesNothingElse(step, lamps("Bedroom", "Hall", "Kitchen", target = 0))
    }

    @Test
    fun `a field is the same field with something written in it`() {
        fun chat(written: String?) = scene(title = "Mia") {
            text("Mia", id = "title")
            field(hint = "Message", id = "message", text = written)
        }
        val typed = StepValues(text = "On my way")
        assertPresses(chat(written = null).step(StepKind.TYPE, typed), chat(written = "Hi"))
        assertPresses(chat(written = "Hi").step(StepKind.TYPE, typed), chat(written = null))
    }

    @Test
    fun `the same button twice and nothing tells them apart`() {
        fun page(vararg tops: Int) = scene(title = "Feedback") {
            var target = -1
            tops.forEach { top ->
                group(id = "part", box = Box(0, top, 1080, top + 400)) {
                    text("Tell us more", id = "label", box = Box(40, top + 20, 600, top + 80))
                    target = button("Send", id = "send", box = Box(40, top + 200, 400, top + 330))
                }
            }
            target
        }
        // It was between the two that are there now, so even the place doesn't help.
        assertAnswers<Answer.Unsure>(page(1000).step(), page(700, 1300).screen)
    }

    @Test
    fun `nothing like it is on the screen, so wait`() {
        val now = scene("com.taxi.driver", title = "Shift") {
            text("Good morning", id = "greeting")
            text("Oak Street", id = "street")
            button("History", id = "history")
        }
        assertAnswers<Answer.NotHereYet>(shift().step(), now.screen)
    }

    @Test
    fun `another app with exactly the same page`() {
        fun page(packageName: String) = scene(packageName, title = "Notes") {
            text("Notes")
            button("New note")
        }
        assertAnswers<Answer.NotHereYet>(page("com.example.notes").step(), page("org.example.memo").screen)
    }

    @Test
    fun `the same button on a clearly different page`() {
        val lesson = scene(title = "Lesson 4") {
            text("Lesson 4", id = "lesson_title")
            text("Rivers of Europe", id = "lesson_topic")
            text("6 minutes left", id = "lesson_time")
            button("Continue", id = "continue")
        }
        val signIn = scene(title = "Sign in") {
            text("Welcome back", id = "welcome")
            field(hint = "Phone number", id = "phone")
            text("We'll send you a message", id = "help")
            button("Continue", id = "continue")
        }
        assertAnswers<Answer.NotHereYet>(lesson.step(), signIn.screen)
    }

    @Test
    fun `a headline with the same words can't be pressed`() {
        val timer = scene(title = "Timer") {
            text("5:00", id = "time")
            button("Start timer", id = "start")
        }
        val help = scene(title = "Timer") {
            text("5:00", id = "time")
            text("Start timer", id = "headline")
        }
        assertNeverPresses(timer.step(), help.screen)
    }

    @Test
    fun `a learned mark helps when the first one fails`() {
        fun page(word: String, id: String, vararg lines: String) = scene(title = "Timer") {
            lines.forEach { text(it) }
            button(word, id = id)
        }
        val before = page("Start", "start", "5:00", "Kitchen")
        val redesigned = page("Let's go", "begin", "Kitchen", "5 minutes", "Ready?")
        val step = before.step()
        assertNeverPresses(step, redesigned.screen)
        val learned = step.copy(learned = listOf(LearnedMark(redesigned.mark(), learnedAt = 1)))
        assertPresses(learned, redesigned)
        assertPresses(learned, before)
    }

    @Test
    fun `one decision on 500 things takes less than 30 ms`() {
        fun list(from: Int, target: Int) = scene(title = "Contacts") {
            val rows = ArrayList<Int>()
            list(id = "list", box = Box(0, 0, 1080, 2400)) {
                repeat(125) { i ->
                    val top = i * 19
                    rows += row(id = "row", box = Box(0, top, 1080, top + 19)) {
                        text("Person ${from + i}", id = "name", box = Box(40, top, 500, top + 9))
                        text("Message ${i * 7}", id = "message", box = Box(40, top + 10, 500, top + 19))
                        text("10:${10 + i % 50}", id = "time", box = Box(900, top, 1040, top + 9))
                    }
                }
            }
            rows[target]
        }
        val step = list(from = 1, target = 80).step(StepKind.PICK_IN_LIST)
        val now = list(from = 41, target = 40)
        val finder = Finder()
        val times = List(60) {
            val start = System.nanoTime()
            finder.find(now.screen, step, hash)
            (System.nanoTime() - start) / 1e6
        }
        // The first ones are slow until the machine is warm. This PC is faster than any phone.
        val median = times.drop(20).sorted()[20]
        assertWithMessage("milliseconds for one decision").that(median).isLessThan(30.0)
    }
}
