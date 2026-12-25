package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** Passwords and one-time codes: nothing of them is kept, not even in the name of a button next to them. */
class SecretsTest {
    private val hash = WordHash("x")

    private inner class Show {
        private val events = ArrayList<Raw>()
        private var now = 1_000L

        fun see(s: Screen) {
            now += 400
            events += RawScreen(now, s)
        }

        fun press(s: Screen, node: Int) {
            see(s)
            now += 600
            events += RawTouch(now, TouchKind.TAP, s.nodes[node].box.centerX, s.nodes[node].box.centerY)
        }

        fun type(field: Int, text: String, there: String = "", dots: Boolean = false) {
            for (n in 1..text.length) {
                now += 80
                events += RawTouch(now, TouchKind.OUTSIDE)
                now += 20
                events += RawText(now, APP, field, if (dots) null else there + text.take(n), dots)
            }
        }

        fun steps(): List<Step> = StepMaker(ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash).apply { events.forEach(::add) }.finish()
    }

    private fun show(play: Show.() -> Unit): List<Step> = Show().apply(play).steps()

    private inner class Login(hint: String?, open: Boolean, typed: String? = null, id: String? = "field") {
        var name = 0
        var field = 0
        var eye = 0
        var go = 0
        val page = screen(APP, title = "Sign in") {
            text("Welcome back")
            name = field(hint = "Name", id = "name")
            field = field(hint = hint, id = id, text = typed, password = !open)
            eye = icon(if (open) "Hide" else "Show", id = "eye")
            go = button("Sign in", id = "go")
        }
    }

    private fun yourTurns(steps: List<Step>) = steps.filter { it.kind == StepKind.YOUR_TURN }.map { it.values.yourTurn }

    @Test
    fun `a password that can be read is the user's`() {
        for (hint in listOf("Password", "Пароль", "סיסמה", "Something else", null)) {
            for (id in listOf("field", null)) {
                val dots = Login(hint, open = false, id = id)
                val open = Login(hint, open = true, id = id)
                val steps = show {
                    press(dots.page, dots.eye)
                    press(open.page, open.field)
                    type(open.field, "Tr0ub4dor")
                    val full = Login(hint, open = true, typed = "Tr0ub4dor", id = id)
                    press(full.page, full.go)
                }
                assertWithMessage("$hint $id").that(steps.toString()).doesNotContain("Tr0")
                assertWithMessage("$hint $id").that(yourTurns(steps)).containsExactly(YourTurnReason.PASSWORD)
            }
        }
    }

    @Test
    fun `with the eye pressed in the middle it is one password, typed once`() {
        val dots = Login("Heslo do systému", open = false)
        val half = Login("Heslo do systému", open = true, typed = "Tr0ub")
        val steps = show {
            press(dots.page, dots.field)
            type(dots.field, "Tr0ub", dots = true)
            press(dots.page, dots.eye)
            press(half.page, half.field)
            type(half.field, "4dor", there = "Tr0ub")
            press(half.page, half.go)
        }
        assertThat(steps.toString()).doesNotContain("Tr0")
        assertThat(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.YOUR_TURN, StepKind.PRESS, StepKind.PRESS).inOrder()
    }

    @Test
    fun `letters that were noticed before it was clear go away`() {
        val open = Login("Secret", open = true)
        val steps = show {
            see(open.page)
            type(open.field, "Tr0")
            see(Login("Secret", open = false).page)
            type(open.field, "ub", there = "Tr0", dots = true)
        }
        assertThat(steps.toString()).doesNotContain("Tr0")
        assertThat(yourTurns(steps)).containsExactly(YourTurnReason.PASSWORD)
    }

    @Test
    fun `the name above the password is still typed by the app`() {
        for (id in listOf("field", null)) {
            val dots = Login("Password", open = false, id = id)
            val steps = show {
                press(dots.page, dots.name)
                type(dots.name, "dana")
                press(dots.page, dots.field)
                type(dots.field, "x1", dots = true)
            }
            assertThat(steps.mapNotNull { it.values.text }).containsExactly("dana")
        }
    }

    @Test
    fun `a page that has no password any more forgets about it`() {
        val dots = Login("Password", open = false)
        var search = 0
        val next = screen(APP, title = "Home") { search = field(hint = "Search", id = "query") }
        val again = screen(APP, title = "Notes") { search = field(hint = "Note", id = "field", box = dots.page.nodes[dots.field].box) }
        val steps = show {
            press(dots.page, dots.field)
            type(dots.field, "x1", dots = true)
            press(dots.page, dots.go)
            see(next)
            press(again, search)
            type(search, "milk")
        }
        assertThat(steps.mapNotNull { it.values.text }).containsExactly("milk")
    }

    private fun asks(hint: String?, above: String? = null, id: String? = "input", title: String = "Sign in"): Pair<Screen, Int> {
        var field = 0
        val s = screen(APP, title = title) {
            text("Almost there")
            if (above != null) text(above)
            field = field(hint = hint, id = id)
            text("Nothing came? Get a new code")
            button("Continue", id = "go")
        }
        return s to field
    }

    private fun rule(page: Pair<Screen, Int>) = Guard.press(Look(page.first), page.second)

    @Test
    fun `however the code is called`() {
        val hints = listOf(
            "6-digit code", "Enter 6-digit code", "Enter the 6-digit code", "Code", "Your code", "Code from the email", "Код", "Введите 6-значный код", "Код из письма", "קוד בן 6 ספרות",
            "הקוד שלך",
            "6-stelliger Code", "Sicherheitscode", "Código de 6 dígitos", "Code à 6 chiffres", "Codice a 6 cifre", "6 haneli kod", "6-cyfrowy kod", "رمز التحقق",
        )
        for (hint in hints) assertWithMessage(hint).that(rule(asks(hint))).isEqualTo(Rule.CODE)
        val above = listOf(
            "We sent a 6-digit code to +972 50 123 45 67",
            "Enter the code sent to dana@example.com",
            "Мы отправили код на номер +7 900 123-45-67",
            "שלחנו לך קוד בן 6 ספרות",
            "Te enviamos un código",
            "Wir haben dir einen Code gesendet",
            "Saisissez le code reçu",
        )
        for (text in above) for (hint in listOf(null, "000000", "XXXXXX")) assertWithMessage("$hint under $text").that(rule(asks(hint, text))).isEqualTo(Rule.CODE)
        assertThat(rule(asks(null, title = "Enter the verification code"))).isEqualTo(Rule.CODE)
        assertThat(rule(asks(null, id = "code_input"))).isEqualTo(Rule.CODE)
    }

    @Test
    fun `other codes and other fields are only text`() {
        val hints = listOf(
            "Promo code", "ZIP code", "Postal code", "Postcode", "Country code", "Код домофона", "Промокод", "Код товара", "Код страны", "Search by code", "Class code", "Meeting code",
            "קוד קופון", "קוד מדינה", "Código postal",
            "Palabra clave", "Decode", "Message",
        )
        for (hint in hints) assertWithMessage(hint).that(rule(asks(hint, "We sent a 6-digit code to you"))).isNull()
        for (text in listOf("Enter your phone number. We'll send you a 6-digit code", "Enter your promo code", "Введите номер, мы отправим код", "What's your name?")) {
            assertWithMessage(text).that(rule(asks(null, text))).isNull()
        }
        assertThat(rule(asks(null, id = "promo_code"))).isNull()
    }

    @Test
    fun `a message from the bank above the field of a chat isn't a question for a code`() {
        var field = 0
        val chat = screen(APP, title = "Shop") {
            list(box = Box(0, 200, 1_080, 1_900)) {
                row(clickable = false, box = Box(0, 200, 1_080, 400)) { text("We sent you a code. Enter it on the page") }
                row(clickable = false, box = Box(0, 400, 1_080, 600)) { text("Your code is 482913") }
            }
            field = field(id = "compose", box = Box(0, 1_950, 900, 2_100))
        }
        assertThat(Guard.press(Look(chat), field)).isNull()
    }

    @Test
    fun `small boxes for the digits are one step, and wide ones are something else`() {
        val fields = ArrayList<Int>()
        fun page(count: Int, width: Int) = screen(APP, title = "Almost there") {
            fields.clear()
            repeat(count) { k -> fields += field(box = Box(40 + k * (width + 20), 460, 40 + k * (width + 20) + width, 640)) }
        }
        val steps = show {
            see(page(6, 140))
            "482913".forEachIndexed { k, c ->
                type(fields[k], "$c")
                see(page(6, 140))
            }
        }
        assertThat(yourTurns(steps)).containsExactly(YourTurnReason.CODE)
        assertThat(steps.mapNotNull { it.values.text }).isEmpty()
        assertThat(rule(page(3, 140) to 1)).isNull()
        assertThat(rule(page(2, 450) to 1)).isNull()
    }

    @Test
    fun `what stands in a field is no name for the button beside it`() {
        for (secret in listOf(true, false)) {
            var field = 0
            var ok = 0
            fun form(typed: String?) = screen(APP, title = "Sign in") {
                list(id = "form") {
                    row(id = "line", clickable = false) {
                        field = field(hint = if (secret) "Code from SMS" else "Amount of eggs", id = "entry", text = typed, box = Box(40, 400, 800, 540))
                        ok = icon(id = "ok", box = Box(860, 400, 1_000, 540))
                    }
                    row(id = "line", clickable = false) { text("Nothing came?", id = "help") }
                }
            }
            val steps = show {
                press(form(null), field)
                type(field, "482913")
                press(form("482913"), ok)
            }
            assertThat(steps.last().mark.toString()).doesNotContain("482913")
        }
    }

    @Test
    fun `a file that says so doesn't make the app type a password or a code`() {
        for ((hint, rule) in listOf("Password" to Rule.PASSWORD, "6-digit code" to Rule.CODE)) {
            val (page, field) = asks(hint)
            val step = Step("1", StepKind.TYPE, MarkMaker.mark(Look(page), field, hash), values = StepValues(text = "482913"))
            assertThat((Finder().find(page, step, hash) as? Answer.Forbidden)?.rule).isEqualTo(rule)
        }
    }

    private companion object {
        const val APP = "com.example.app"
    }
}
