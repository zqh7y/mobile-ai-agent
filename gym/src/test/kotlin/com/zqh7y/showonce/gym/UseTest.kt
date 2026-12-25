package com.zqh7y.showonce.gym

import android.graphics.Rect
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a finger and a keyboard do, and what the log says about it. It has to be the truth in every kit. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class UseTest(private val kit: Kit) {
    private val phone = Phone.start()

    @After
    fun close() = phone.close()

    @Test
    fun `a message goes to the person whose chat is open and stays there`() {
        phone.show(GymRequest("chat", kit))
        phone.tap("people.row.anna")
        assertThat(phone.log("open").map { it.getString("page") }).containsExactly("people", "chat").inOrder()
        phone.tap("chat.field")
        phone.type("hi")
        phone.tap("chat.send")
        val sent = phone.log("sent").single()
        assertThat(sent.getString("to")).isEqualTo("Anna")
        assertThat(sent.getString("text")).isEqualTo("hi")
        assertThat(sent.getString("id")).isEqualTo("people.row.anna")
        assertThat(phone.log("type").single().getString("text")).isEqualTo("hi")
        assertThat(phone.pressed()).containsExactly("people.row.anna", "chat.field", "chat.send").inOrder()

        // The person who got the last message is on top now, and the message is still there later.
        phone.tap("chat.back")
        val rows = GymScreen.layout().filter { it.id.startsWith("people.row.") }.sortedBy { it.box.top }
        assertThat(rows.first().id).isEqualTo("people.row.anna")
        phone.tap("people.row.anna")
        if (kit != Kit.CANVAS) assertThat(phone.texts()).contains("hi")
    }

    @Test
    fun `an empty message is not sent`() {
        phone.show(GymRequest("chat_open", kit))
        phone.tap("chat.send")
        assertThat(phone.pressed()).containsExactly("chat.send")
        assertThat(phone.log("sent")).isEmpty()
    }

    @Test
    fun `typing is told once, when it is over`() {
        phone.show(GymRequest("form", kit))
        phone.tap("form.name")
        phone.type("An")
        phone.later(200)
        phone.type("na")
        phone.later(200)
        assertThat(phone.log("type")).isEmpty()
        phone.later(100)
        val line = phone.log("type").single()
        assertThat(line.getString("id")).isEqualTo("form.name")
        assertThat(line.getString("text")).isEqualTo("Anna")
    }

    @Test
    fun `a password never gets into the log`() {
        phone.show(GymRequest("form", kit))
        phone.tap("form.password")
        phone.type("abc123")
        phone.later(300)
        assertThat(phone.log("type").single().getString("text")).isEqualTo("••••••")
        assertThat(phone.log().filter { "abc" in it.toString() }).isEmpty()
        // Compose really tells accessibility services what stands in a password field, only marked as a password.
        assertThat(phone.nodes().filter { "abc" in it.text?.toString().orEmpty() && !it.isPassword }).isEmpty()
    }

    @Test
    fun `text goes into the field that was pressed last`() {
        phone.show(GymRequest("form", kit))
        phone.tap("form.name")
        phone.type("Ben")
        phone.tap("form.email")
        phone.type("b2")
        phone.later(300)
        val typed = phone.log("type").map { it.getString("id") to it.getString("text") }
        assertThat(typed).containsExactly("form.name" to "Ben", "form.email" to "b2").inOrder()
    }

    @Test
    fun `a switch says how it stands after the press`() {
        phone.show(GymRequest("settings", kit))
        repeat(2) { phone.tap("settings.wifi") }
        assertThat(phone.pressed()).containsExactly("settings.wifi", "settings.wifi")
        assertThat(phone.log("switch").map { it.getBoolean("on") }).containsExactly(true, false).inOrder()
    }

    @Test
    fun `holding is not pressing`() {
        phone.show(GymRequest("chat", kit))
        phone.hold("people.row.ben")
        assertThat(phone.log("hold").single().getString("id")).isEqualTo("people.row.ben")
        assertThat(phone.pressed()).isEmpty()
        assertThat(phone.log("miss")).isEmpty()
    }

    @Test
    fun `a touch on nothing is a miss`() {
        phone.show(GymRequest("go_online", kit))
        val free = phone.activity.screen.run { centerX() to height() * 7 / 10 }
        check(GymScreen.layout().none { it.box.contains(free.first, free.second) })
        phone.tap(free.first, free.second)
        val miss = phone.log("miss").single()
        assertThat(miss.getInt("x") to miss.getInt("y")).isEqualTo(free)
        assertThat(phone.pressed()).isEmpty()
    }

    @Test
    fun `a touch on something disabled is a miss`() {
        phone.show(GymRequest("disabled", kit))
        assertThat(phone.thing("disabled.next")?.enabled).isFalse()
        phone.tap("disabled.next")
        assertThat(phone.pressed()).isEmpty()
        assertThat(phone.log("miss")).hasSize(1)
        phone.later(2_500)
        phone.tap("disabled.next")
        assertThat(phone.pressed()).containsExactly("disabled.next")
        assertThat(phone.log("miss")).hasSize(1)
    }

    @Test
    fun `a swipe is no press and no miss`() {
        phone.show(GymRequest("feed", kit))
        val before = GymScreen.layout().map { it.id }
        phone.activity.screen.run { phone.swipe(centerX(), height() * 8 / 10, centerX(), height() * 2 / 10) }
        assertThat(GymScreen.layout().map { it.id }).isNotEqualTo(before)
        assertThat(phone.pressed() + phone.log("miss")).isEmpty()
    }

    @Test
    fun `a swipe to the side turns the page`() {
        // In Hebrew the next page comes from the left.
        for ((lang, from, to) in listOf(Triple(Lang.EN, 8, 2), Triple(Lang.HE, 2, 8))) {
            phone.show(GymRequest("tabs", kit, lang = lang))
            val first = news()
            swipeAside(from, to)
            val second = news()
            assertWithMessage("$lang").that(first.first() to second.first()).isEqualTo("0" to "5")
            assertThat(first.intersect(second)).isEmpty()
            swipeAside(to, from)
            assertThat(news()).isEqualTo(first)
            assertThat(phone.pressed() + phone.log("miss")).isEmpty()
        }
    }

    /** From one tenth of the width to another. */
    private fun swipeAside(from: Int, to: Int) {
        phone.activity.screen.run { phone.swipe(width() * from / 10, centerY(), width() * to / 10, centerY()) }
        phone.roll()
    }

    /** The numbers of the news on the page that can be seen. */
    private fun news(): Set<String> =
        GymScreen.layout().filter { it.id.startsWith(NEWS) }.map { it.id.removePrefix(NEWS) }.toSet()

    @Test
    fun `what was swiped away is not told any more`() {
        val problems = mutableListOf<String>()
        for (screen in GymScreen.names) {
            for (lang in listOf(Lang.EN, Lang.HE)) {
                phone.show(GymRequest(screen, kit, lang = lang, delay = 0))
                phone.activity.screen.run { phone.swipe(centerX(), height() * 7 / 10, centerX(), height() * 3 / 10) }
                problems += crossing().map { "$screen $lang down: $it" }
                if (lang.rtl) swipeAside(2, 8) else swipeAside(8, 2)
                problems += crossing().map { "$screen $lang aside: $it" }
            }
        }
        assertThat(problems).isEmpty()
    }

    /** A star may lie in a row. But nothing real lies half on one thing and half on another. */
    private fun crossing(): List<String> {
        val things = GymScreen.layout()
        return things.flatMapIndexed { i, one ->
            things.drop(i + 1).filter { other ->
                Rect.intersects(one.box, other.box) && !one.box.contains(other.box) && !other.box.contains(one.box)
            }.map { "$one and $it" }
        }
    }

    @Test
    fun `a keyboard on the screen can write, change its mind and delete`() {
        phone.show(GymRequest("form", kit))
        phone.tap("form.name")
        val keyboard = checkNotNull(phone.keyboard()) { "no field has the cursor" }
        keyboard.commitText("Anna ", 1)
        keyboard.setComposingText("Le", 1)
        keyboard.setComposingText("Levi", 1)
        keyboard.finishComposingText()
        keyboard.deleteSurroundingText(2, 0)
        phone.later(300)
        assertThat(phone.log("type").map { it.getString("text") }).containsExactly("Anna Le")
        phone.show(GymRequest("form", kit))
        assertWithMessage("the keyboard of a field that is gone").that(phone.keyboard()).isNull()
    }

    @Test
    fun `everything can be pressed and nothing breaks`() {
        val problems = mutableListOf<String>()
        for (screen in GymScreen.names) {
            val request = GymRequest(screen, kit, delay = 0)
            phone.show(request)
            for (thing in GymScreen.layout().filter { it.enabled }) {
                try {
                    phone.show(request)
                    phone.tap(thing.id)
                    if (phone.pressed() != listOf(thing.id)) problems += "${thing.id}: pressed ${phone.pressed()}"
                    if (phone.log("miss").isNotEmpty()) problems += "${thing.id}: a miss"
                    // Whatever was opened can be left again.
                    repeat(3) { GymScreen.back() }
                    phone.settle()
                } catch (broken: Exception) {
                    problems += "${thing.id}: $broken at ${broken.stackTrace.take(6).joinToString(" < ")}"
                }
            }
        }
        assertWithMessage(kit.key).that(problems).isEmpty()
    }

    companion object {
        private const val NEWS = "tabs.news."

        @JvmStatic
        @Parameters(name = "{0}")
        fun kits(): List<Array<Any>> = listOf(arrayOf(Kit.VIEWS), arrayOf(Kit.COMPOSE), arrayOf(Kit.CANVAS))
    }
}
