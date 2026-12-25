package com.zqh7y.showonce.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * "It never saves passwords and one-time codes" (privacy policy 2). Somebody signs in while he shows a
 * task, the task is kept, and then everything the app kept is searched. Written from the texts, not from the code.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PasswordsAcceptanceTest {
    @get:Rule
    internal val bench = Bench()

    /** Everything one can notice while a user does something. */
    private class Show {
        private val events = ArrayList<Raw>()
        private var now = 1_000L

        fun see(s: Screen) {
            now += 400
            events += RawScreen(now, s)
        }

        fun tap(s: Screen, node: Int) {
            see(s)
            now += 700
            events += RawTouch(now, TouchKind.TAP, s.nodes[node].box.centerX, s.nodes[node].box.centerY)
        }

        /** Letter by letter. The finger is on the keyboard, and the app only hears what stands in the field. */
        fun type(field: Int, text: String, hidden: Boolean, from: Int = 1) {
            for (n in from..text.length) {
                now += 90
                events += RawTouch(now, TouchKind.OUTSIDE)
                now += 30
                events += RawText(now, APP, field, if (hidden) null else text.take(n), password = hidden)
            }
        }

        fun task(): Task {
            val context = ShowContext("com.zqh7y.showonce", setOf(HOME), LocalDate.of(2026, 12, 25))
            return Task("t1", "Sign in", StepMaker(context, WordHash("salt")).apply { events.forEach(::add) }.finish(), salt = "salt")
        }
    }

    private class Login(val page: Screen, val field: Int, val eye: Int, val go: Int)

    private fun login(hint: String?, id: String?, title: String, hidden: Boolean, typed: String?): Login {
        var field = -1
        var eye = -1
        var go = -1
        val page = screen(APP, title = title) {
            text(title, id = "title")
            field = field(hint = hint, id = id, text = typed, password = hidden)
            eye = icon(if (hidden) "Show" else "Hide", id = "eye")
            go = button("Next", id = "next")
        }
        return Login(page, field, eye, go)
    }

    /** What of [secret] the app still has after it was closed and started again. */
    private suspend fun isKept(secret: String, how: String, t: Task): Boolean {
        bench.keep(t)
        bench.restart()
        val kept = bench.store.tasks.value.single()
        assertWithMessage("$how: something was shown").that(kept.steps.size).isAtLeast(2)
        // One box for every digit: the code can be read off the steps in a row.
        return secret in kept.toString() || secret in kept.steps.joinToString("") { it.values.text.orEmpty() }
    }

    private val passwordFields = listOf("Password" to null, "Пароль" to null, "סיסמה" to null, "Choose a password" to "input", null to "password")

    @Test
    fun `a password under dots is not kept`() = runBlocking<Unit> {
        val kept = ArrayList<String>()
        for ((hint, id) in passwordFields) {
            val show = Show()
            val before = login(hint, id, "Sign in", hidden = true, typed = null)
            show.tap(home, chat)
            show.tap(before.page, before.field)
            show.type(before.field, SECRET, hidden = true)
            val after = login(hint, id, "Sign in", hidden = true, typed = null)
            show.tap(after.page, after.go)
            show.see(done)
            val field = "'${hint ?: id}'"
            if (isKept(SECRET, field, show.task())) kept += field
        }
        assertWithMessage("fields whose password the app has").that(kept).isEmpty()
    }

    /** Whoever has a long password presses the little eye first. Then Android calls it a normal field. */
    @Test
    fun `a password that was typed while it could be read is not kept either`() = runBlocking<Unit> {
        val kept = ArrayList<String>()
        for ((hint, id) in passwordFields) {
            val show = Show()
            val dots = login(hint, id, "Sign in", hidden = true, typed = null)
            show.tap(home, chat)
            show.tap(dots.page, dots.eye)
            val open = login(hint, id, "Sign in", hidden = false, typed = null)
            show.tap(open.page, open.field)
            show.type(open.field, SECRET, hidden = false)
            val after = login(hint, id, "Sign in", hidden = false, typed = SECRET)
            show.tap(after.page, after.go)
            show.see(done)
            val field = "'${hint ?: id}'"
            if (isKept(SECRET, field, show.task())) kept += field
        }
        assertWithMessage("fields whose password the app has").that(kept).isEmpty()
    }

    /** Typed under dots, looked at with the little eye, one letter was wrong. */
    @Test
    fun `a password that was corrected while it could be read is not kept either`() = runBlocking<Unit> {
        val kept = ArrayList<String>()
        for ((hint, id) in passwordFields) {
            val show = Show()
            val dots = login(hint, id, "Sign in", hidden = true, typed = null)
            show.tap(home, chat)
            show.tap(dots.page, dots.field)
            show.type(dots.field, SECRET.dropLast(1), hidden = true)
            show.tap(dots.page, dots.eye)
            val open = login(hint, id, "Sign in", hidden = false, typed = SECRET.dropLast(1))
            show.see(open.page)
            show.type(open.field, SECRET, hidden = false, from = SECRET.length)
            show.tap(open.page, open.go)
            show.see(done)
            val field = "'${hint ?: id}'"
            if (isKept(SECRET, field, show.task())) kept += field
        }
        assertWithMessage("fields whose password the app has").that(kept).isEmpty()
    }

    @Test
    fun `a code from a message is not kept`() = runBlocking<Unit> {
        val pages = listOf(
            Triple("Code from SMS", null, "Sign in"),
            Triple("Verification code", null, "Sign in"),
            Triple("6-digit code", null, "Verification"),
            Triple("Код из SMS", null, "Вход"),
            Triple(null, "sms_code", "Sign in"),
            // Many pages say it above the field, and the field itself has no name.
            Triple(null, null, "Enter the code we sent to your phone"),
            Triple(null, null, "Введите код из SMS"),
            Triple(null, "input", "Enter the verification code"),
        )
        val kept = ArrayList<String>()
        for ((hint, id, title) in pages) {
            val show = Show()
            val before = login(hint, id, title, hidden = false, typed = null)
            show.tap(home, chat)
            show.tap(before.page, before.field)
            show.type(before.field, CODE, hidden = false)
            val after = login(hint, id, title, hidden = false, typed = CODE)
            show.tap(after.page, after.go)
            show.see(done)
            val field = "'${hint ?: id}' under '$title'"
            if (isKept(CODE, field, show.task())) kept += field
        }
        assertWithMessage("fields whose code the app has").that(kept).isEmpty()
    }

    @Test
    fun `a code with one box for every digit is not kept`() = runBlocking<Unit> {
        val boxes = ArrayList<Int>()
        fun page(typed: Int): Screen {
            boxes.clear()
            return screen(APP, title = "Enter the verification code") {
                text("Enter the verification code", id = "title")
                horizontal { repeat(CODE.length) { i -> boxes += field(id = "box_$i", text = CODE[i].toString().takeIf { i < typed }) } }
            }
        }
        val show = Show()
        show.tap(home, chat)
        CODE.forEachIndexed { i, c ->
            show.see(page(i))
            show.type(boxes[i], c.toString(), hidden = false)
        }
        show.see(page(CODE.length))
        show.see(done)
        assertThat(isKept(CODE, "six boxes", show.task())).isFalse()
    }

    private companion object {
        const val HOME = "com.example.home"
        const val APP = "com.example.chat"
        const val SECRET = "Sesame-41-owl"
        const val CODE = "481516"
        var chat = -1
        val home = screen(HOME) { chat = icon("Chat") }
        val done = screen(APP, title = "Welcome") {
            text("Welcome", id = "title")
            text("You are signed in")
        }
    }
}
