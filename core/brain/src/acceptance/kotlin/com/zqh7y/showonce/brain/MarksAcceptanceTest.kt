package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Direction
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import kotlinx.serialization.json.Json
import org.junit.Test

/** What the app remembers about a button, and what it must not remember. */
class MarksAcceptanceTest : AcceptanceTest() {
    private fun Mark.saved(): String = Json.encodeToString(Mark.serializer(), this).lowercase()

    private fun expectUnreadable(mark: Mark, vararg words: String) = words.forEach { word ->
        expect.withMessage("saved mark").that(mark.saved()).doesNotContain(word.lowercase())
    }

    @Test
    fun `the same word gives the same number, but only with the same salt`() {
        val words = (1..5_000).map { "word$it" } + listOf("anna", "привет", "שלום")
        val salt = WordHash("salt")
        assertThat(words.count { WordHash("salt").of(it) != salt.of(it) }).isEqualTo(0)
        assertThat(words.count { WordHash("pepper").of(it) == salt.of(it) }).isEqualTo(0)
    }

    @Test
    fun `no two words share a number`() {
        val words = (1..20_000).map { "word$it" } + ('a'..'z').flatMap { a -> ('a'..'z').map { "$a$it" } }
        assertThat(words.map { hash.of(it) }.toSet()).hasSize(words.size)
    }

    @Test
    fun `the salt is mixed in, not only added on top`() {
        // With a salt that is only added, the distance between two salts is the same for every word.
        val one = WordHash("salt")
        val two = WordHash("pepper")
        val words = listOf("anna", "ben", "mia", "leo", "work", "tomorrow", "мама", "работа")
        assertThat(words.map { one.of(it) - two.of(it) }.toSet()).hasSize(words.size)
        assertThat(words.map { one.of(it) xor two.of(it) }.toSet()).hasSize(words.size)
    }

    @Test
    fun `texts around a button can't be read back`() {
        val doctor = scene(title = "Dr. Miller") {
            text("Dr. Miller", id = "doctor")
            text("Your results are ready", id = "news")
            val target = button("Open", id = "open")
            text("Second floor, please ring", id = "way")
            target
        }
        assertThat(doctor.mark().saved()).contains("open")
        expectUnreadable(doctor.mark(), "Miller", "results", "ready", "floor", "ring", "doctor", "news")
    }

    @Test
    fun `a row keeps its name but not the message`() {
        val chats = scene(title = "Chats") {
            var target = -1
            list(id = "list") {
                target = row(id = "row") {
                    text("Anna", id = "name")
                    text("The surgery went well", id = "message")
                }
                row(id = "row") { text("Grandpa", id = "name") }
            }
            target
        }
        assertThat(chats.mark().row?.name).isEqualTo("Anna")
        expectUnreadable(chats.mark(), "surgery", "went", "well", "Grandpa")
    }

    @Test
    fun `a button without a name keeps the one word next to it and nothing else`() {
        val lamps = scene(title = "Lamps") {
            text("Upstairs at Oak Street", box = Box(40, 100, 700, 160))
            val target = icon(box = Box(40, 400, 180, 540))
            text("Bedroom", box = Box(220, 440, 620, 500))
            target
        }
        assertThat(lamps.mark().label?.lowercase()).isEqualTo("bedroom")
        expectUnreadable(lamps.mark(), "Upstairs", "Oak", "Street")
    }

    @Test
    fun `a typed password is never remembered`() {
        val login = scene(title = "Sign in") { field(hint = "Password", text = "sesame-41", password = true) }
        expectUnreadable(login.mark(), "sesame")
    }

    @Test
    fun `a mark knows what the button is`() {
        val mark = scene("com.taxi.driver", title = "Shift") {
            text("Shift", id = "title")
            button("Go online", id = "go")
        }.mark()
        assertThat(mark.packageName).isEqualTo("com.taxi.driver")
        assertThat(mark.role).isEqualTo(Role.BUTTON)
        assertThat(mark.viewId).isEqualTo("com.taxi.driver:id/go")
        assertThat(mark.idIsUnique).isTrue()
        assertThat(mark.name?.lowercase()).isEqualTo("go online")

        val oneOfTwo = scene(title = "Files") {
            button("Open", id = "open")
            button("Open", id = "open")
        }.mark()
        assertThat(oneOfTwo.idIsUnique).isFalse()
    }

    @Test
    fun `a mark knows what the button said after the press`() {
        fun shift(word: String) = scene(title = "Shift") { button(word, id = "go") }
        assertThat(shift("Go online").mark(after = shift("Go offline").screen).after?.text?.lowercase())
            .isEqualTo("go offline")
        assertThat(shift("Go online").mark(after = null).after).isNull()
    }

    @Test
    fun `an ad on top doesn't count as a row`() {
        val news = scene(title = "News") {
            var target = -1
            list(id = "list", box = Box(0, 200, 1080, 2000)) {
                listOf("Shoes 50% off" to "Sponsored", "A new bridge" to "City", "Snow tomorrow" to "Weather")
                    .forEachIndexed { i, (name, below) ->
                        val top = 200 + i * 200
                        val row = row(id = "row", box = Box(0, top, 1080, top + 200)) {
                            text(name, id = "name", box = Box(40, top + 20, 700, top + 80))
                            text(below, id = "below", box = Box(40, top + 100, 700, top + 160))
                        }
                        if (i == 1) target = row
                    }
            }
            target
        }
        assertThat(news.mark().row?.position).isEqualTo(0)
    }

    @Test
    fun `at most four neighbours, each on its side`() {
        val page = scene(title = "Page") {
            repeat(6) { i -> text("Above $i", box = Box(40, 100 + i * 80, 400, 160 + i * 80)) }
            val target = button("Open", box = Box(40, 700, 400, 830))
            repeat(6) { i -> text("Below $i", box = Box(40, 900 + i * 80, 400, 960 + i * 80)) }
            target
        }
        val neighbours = page.mark().neighbours
        assertThat(neighbours).isNotEmpty()
        assertThat(neighbours.size).isAtMost(4)
        assertThat(neighbours.map { it.direction }.toSet()).containsNoneOf(Direction.LEFT, Direction.RIGHT)
    }

    @Test
    fun `the same place on a small and on a large phone`() {
        fun page(scale: Int) = scene(title = "Page", width = 540 * scale, height = 1200 * scale) {
            button("Open", box = Box(100 * scale, 900 * scale, 300 * scale, 1000 * scale))
        }
        val small = page(1).mark().place
        val large = page(2).mark().place
        assertWithMessage("left").that(large.left).isWithin(0.01f).of(small.left)
        assertWithMessage("top").that(large.top).isWithin(0.01f).of(small.top)
        assertWithMessage("center").that(small.centerX).isWithin(0.01f).of(200f / 540)
    }
}
