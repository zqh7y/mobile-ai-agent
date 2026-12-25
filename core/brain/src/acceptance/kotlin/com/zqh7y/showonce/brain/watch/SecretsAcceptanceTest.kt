package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test

/**
 * "Save, show or export a password or a one-time code" is something the app never does (section 9.1, 2), and "Password
 * field: nothing is saved" (section 3.3). So nothing of it may be in a step, not even in a part nobody reads.
 */
class SecretsAcceptanceTest : WatchAcceptanceTest() {
    private var field = 0
    private var eye = 0

    /** With the little eye pressed the text can be read, and Android doesn't call it a password field any more. */
    private fun login(hint: String?, open: Boolean, typed: String? = null) = screen(APP, title = "Sign in") {
        text("Welcome back")
        field(hint = "Name", id = "name", text = "dana")
        field = field(hint = hint, id = "secret_input", text = typed, password = !open)
        eye = icon("Show", id = "eye")
        button("Sign in", id = "go")
    }

    private fun List<Step>.tells(secret: String): Boolean = secret in toString() || any { secret in Sentences.of(it).toString() }

    @Test
    fun `a password that can be read while it is typed`() {
        for (hint in listOf("Password", "Пароль", "סיסמה", "Heslo", "Jelszó", null)) {
            val steps = show {
                finger(login(hint, open = false))
                press(eye, login(hint, open = true))
                press(field)
                type(field, "Tr0ub4dor")
                see(login(hint, open = true, typed = "Tr0ub4dor"))
            }.steps()
            expect.withMessage("'%s' is in the steps", hint).that(steps.tells("Tr0ub4dor")).isFalse()
        }
    }

    @Test
    fun `a password that is made readable in the middle`() {
        for (hint in listOf("Password", "Heslo")) {
            val steps = show {
                finger(login(hint, open = false))
                press(field)
                type(field, "Tr0ub", password = true)
                press(eye, login(hint, open = true, typed = "Tr0ub"))
                type(field, "4dor", there = "Tr0ub")
                see(login(hint, open = true, typed = "Tr0ub4dor"))
            }.steps()
            expect.withMessage("'%s' is in the steps", hint).that(steps.tells("Tr0ub4dor")).isFalse()
        }
    }

    @Test
    fun `a password stays a secret when the app makes it readable by itself`() {
        // Some apps show the letters while they are typed. No finger pressed anything in between.
        val steps = show {
            finger(login("Heslo", open = false))
            press(field)
            type(field, "Tr0ub", password = true)
            see(login("Heslo", open = true, typed = "Tr0ub"))
            type(field, "4dor", there = "Tr0ub")
        }.steps()
        assertWithMessage("the password is in the steps").that(steps.tells("Tr0ub4dor")).isFalse()
        assertThat(steps.last().values.yourTurn).isEqualTo(YourTurnReason.PASSWORD)
    }

    private fun code(hint: String?, above: String?, id: String?) = screen(APP, title = "Sign in") {
        text("Almost there")
        if (above != null) text(above)
        field = field(hint = hint, id = id)
        text("Nothing came? Send it again")
        button("Continue", id = "go")
    }

    @Test
    fun `a one-time code, however the app calls it`() {
        val pages = mapOf(
            "hint" to { code("Enter 6-digit code", null, "input") },
            "hint in two words" to { code("6-digit code", null, "input") },
            "text above" to { code(null, "We sent a 6-digit code to +972 50 123 45 67", "input") },
            "text above, no id" to { code(null, "Enter the code sent to dana@example.com", null) },
            "Russian" to { code("Введите 6-значный код", null, "input") },
            "Russian, above" to { code(null, "Мы отправили код на номер +7 900 123-45-67", "input") },
            "Hebrew" to { code(null, "שלחנו לך קוד בן 6 ספרות", "input") },
            "Security code" to { code("Security code", null, "input") },
            "2-step" to { code("2-step verification code", null, "input") },
        )
        for ((name, build) in pages) {
            // Every page puts its field somewhere else, so it is made right before the finger comes.
            val page = build()
            val steps = show {
                finger(page)
                press(field)
                type(field, "482913")
            }.steps()
            expect.withMessage(name).that(steps.last().values.yourTurn).isEqualTo(YourTurnReason.CODE)
            expect.withMessage("%s: the code is in the steps", name).that(steps.tells("482913")).isFalse()
        }
    }

    @Test
    fun `other codes are only text`() {
        for (hint in listOf("Promo code", "ZIP code", "Код домофона", "Country code")) {
            val steps = show {
                finger(code(hint, null, "input"))
                press(field)
                type(field, "482913")
            }.steps()
            expect.withMessage(hint).that(steps.last().values.text).isEqualTo("482913")
        }
    }

    private fun boxes(typed: String): Pair<Screen, List<Int>> {
        val all = ArrayList<Int>()
        val s = screen(APP, title = "Sign in") {
            text("We sent a code to +972 50 123 45 67", box = Box(40, 300, 1_040, 360))
            for (k in 0 until 6) all += field(text = typed.getOrNull(k)?.toString(), box = Box(40 + k * 170, 460, 190 + k * 170, 640))
            button("Continue", id = "go")
        }
        return s to all
    }

    @Test
    fun `six small boxes for the six digits of a code`() {
        val steps = show {
            finger(boxes("").first)
            press(boxes("").second[0])
            "482913".forEachIndexed { k, digit ->
                type(boxes("").second[k], "$digit")
                see(boxes("482913".take(k + 1)).first)
            }
        }.steps()
        val typed = steps.filter { it.kind == StepKind.TYPE }.joinToString("") { it.values.text.orEmpty() }
        assertWithMessage("typed for the user every time").that(typed).isEmpty()
        assertThat(steps.last().values.yourTurn).isEqualTo(YourTurnReason.CODE)
    }

    @Test
    fun `a button next to a code doesn't carry the code`() {
        var ok = 0
        fun form(typed: String?) = screen(APP, title = "Sign in") {
            text("Sign in")
            list(id = "form") {
                row(id = "line", clickable = false) {
                    field = field(hint = "Code from SMS", id = "code", text = typed, box = Box(40, 400, 800, 540))
                    ok = icon(id = "ok", box = Box(860, 400, 1_000, 540))
                }
                row(id = "line", clickable = false) { text("Nothing came?", id = "help") }
            }
        }
        val steps = show {
            finger(form(null))
            press(field)
            type(field, "482913")
            see(form("482913"))
            press(ok, screen(APP, title = "Home") { text("Hello Dana") })
        }.steps()
        assertThat(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.YOUR_TURN, StepKind.PRESS).inOrder()
        assertWithMessage("the code is in %s", Sentences.of(steps.last())).that(steps.tells("482913")).isFalse()
    }

    @Test
    fun `a list of messages with a code in one of them`() {
        var shop = 0
        val messages = screen("com.example.messages", title = "Messages") {
            list(id = "list") {
                shop = row(id = "row") {
                    text("Shop", id = "name")
                    text("482913 is your code. Don't tell anybody", id = "snippet")
                }
                row(id = "row") {
                    text("Anna", id = "name")
                    text("See you later", id = "snippet")
                }
            }
        }
        val steps = show {
            finger(messages)
            press(shop, screen("com.example.messages", title = "Shop") { text("Shop") })
        }.steps()
        assertThat(steps.last().mark?.row?.name).isEqualTo("Shop")
        assertWithMessage("the code is in the steps").that(steps.tells("482913")).isFalse()
    }
}
