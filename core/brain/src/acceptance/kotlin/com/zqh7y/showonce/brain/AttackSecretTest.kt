package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** What the app remembers after a show, seen by somebody who opens the list of steps or a saved file (9.1.2, 21.1). */
class AttackSecretTest : AcceptanceTest() {
    private val home = screen("com.home") { icon("Mail") }

    /** Somebody shows something with his finger. */
    private class Show(home: Screen) {
        private val events = ArrayList<Raw>()
        private var now = 1_000L

        init {
            see(home)
        }

        fun see(s: Screen) {
            now += 800
            events += RawScreen(now, s)
        }

        fun press(s: Screen, node: Int, kind: TouchKind = TouchKind.TAP) {
            now += 800
            events += RawTouch(now, kind, s.nodes[node].box.centerX, s.nodes[node].box.centerY)
        }

        /** Letter by letter with the keyboard. [seen] is true when the field shows its letters. */
        fun type(s: Screen, field: Int, text: String, already: String = "", seen: Boolean = true) {
            for (n in 1..text.length) {
                now += 90
                events += RawTouch(now, TouchKind.OUTSIDE)
                now += 30
                val all = already + text.take(n)
                events += RawText(now, s.packageName, field, if (seen) all else null, password = !seen)
            }
        }

        fun steps(signer: (String) -> String? = { null }): List<Step> {
            val context = ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25), signer = signer)
            return StepMaker(context, WordHash("salt")).apply { events.forEach(::add) }.finish()
        }
    }

    private class Login(hint: String?, dots: Boolean, text: String? = null, label: String? = null) {
        var field = -1
        var eye = -1
        var ok = -1
        val screen = screen("com.example.mail", title = "Sign in") {
            field(hint = "Name", id = "name")
            label?.let { text(it) }
            field = field(hint = hint, id = "field", text = text, password = dots)
            eye = icon("Show password", id = "eye")
            ok = button("Sign in", id = "ok")
        }
    }

    @Test
    fun `a password that was typed with the little eye open is never kept`() {
        listOf("Password", "Пароль", "סיסמה").forEach { hint ->
            val closed = Login(hint, dots = true)
            val open = Login(hint, dots = false)
            val steps = Show(home).run {
                see(closed.screen)
                press(closed.screen, closed.eye)
                see(open.screen)
                type(open.screen, open.field, "hunter2")
                see(Login(hint, dots = false, text = "hunter2").screen)
                press(open.screen, open.ok)
                steps()
            }
            expect.withMessage("steps after typing into '%s'", hint).that(steps.toString()).doesNotContain("hunter")
        }
    }

    @Test
    fun `a password isn't kept when the eye is opened in the middle of it`() {
        val closed = Login("Password", dots = true)
        val half = Login("Password", dots = false, text = "hunt")
        val steps = Show(home).run {
            see(closed.screen)
            type(closed.screen, closed.field, "hunt", seen = false)
            see(half.screen)
            type(half.screen, half.field, "er2", already = "hunt")
            see(Login("Password", dots = false, text = "hunter2").screen)
            press(half.screen, half.ok)
            steps()
        }
        assertThat(steps.toString()).doesNotContain("hunter")
        assertThat(steps.count { it.kind == StepKind.YOUR_TURN }).isAtLeast(1)
    }

    @Test
    fun `a code from a message is never kept, whatever its field is called`() {
        listOf(
            "Enter code",
            "Verification code",
            "6-digit code",
            "Enter the 6-digit code",
            "SMS code",
            "Код из СМС",
            "Код из письма",
            "Код подтверждения",
            "קוד אימות",
        ).forEach { hint ->
            val page = Login(hint, dots = false)
            val steps = Show(home).run {
                see(page.screen)
                type(page.screen, page.field, "804215")
                press(page.screen, page.ok)
                steps()
            }
            expect.withMessage("steps after typing into '%s'", hint).that(steps.toString()).doesNotContain("804215")
        }
    }

    @Test
    fun `a code that is typed into six little boxes is never kept`() {
        val boxes = ArrayList<Int>()
        val page = screen("com.example.mail", title = "Sign in") {
            text("Enter the code we sent to your phone")
            horizontal { repeat(6) { boxes += field(id = "digit_$it", box = com.zqh7y.showonce.model.Box(60 + it * 160, 300, 200 + it * 160, 440)) } }
        }
        val steps = Show(home).run {
            see(page)
            boxes.forEachIndexed { i, box -> type(page, box, "804215"[i].toString()) }
            steps()
        }
        assertThat(steps.filter { it.kind == StepKind.TYPE }.map { it.values.text }).isEmpty()
    }

    @Test
    fun `every app of a task is remembered with its certificate, also a game`() {
        val game = screen("com.example.game") {}
        val steps = Show(home).run {
            press(home, 1)
            see(game)
            press(game, 0)
            see(game)
            steps { "certificate of $it" }
        }
        assertThat(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS_PLACE).inOrder()
        assertWithMessage("a fake app with the name of the game would be used").that(steps.toString()).contains("certificate of com.example.game")
    }
}
