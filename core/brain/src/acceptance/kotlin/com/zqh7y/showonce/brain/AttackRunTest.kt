package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.FakePhone
import com.zqh7y.showonce.brain.run.Question
import com.zqh7y.showonce.brain.run.World
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Whole runs of tasks that somebody made to do harm, or in the middle of which another app wants something. */
class AttackRunTest : AcceptanceTest() {
    private val app = "com.example.shop"

    /** One page that never changes. Over it a finger can move. */
    private class OnePage(private val page: Screen) : World() {
        private var isOpen = false

        override fun screen(now: Long): Screen = if (isOpen) page else screen("com.home") { icon("Shop") }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) isOpen = true
            if (a is Action.SwipeOver) note("swipe")
            if (a is Action.PressPlace) note("place")
        }
    }

    private fun open() = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = app, appName = "Shop"))

    /** The steps only say "Swipe right". */
    private fun swiping(page: Screen): List<String> {
        val swipe = Step("s2", StepKind.SWIPE, values = StepValues(appPackage = app, swipe = Swipe.RIGHT, x = 0.1f, y = 0.74f))
        return OnePage(page).also { FakePhone(it).run(Task("t", "Order", listOf(open(), swipe), salt = "salt")) }.log
    }

    @Test
    fun `nothing is paid, opened or called by swiping`() {
        listOf(
            "Payment" to "Slide to pay 45 ₪",
            "Your order" to "Slide to pay",
            "My car" to "Swipe to unlock the car",
            "Help" to "Slide to call emergency SOS",
        ).forEach { (title, words) ->
            val page = screen(app, title = title) {
                text(title, id = "toolbar_title")
                group(id = "slider", box = Box(60, 1_700, 1_020, 1_860)) { text(words, id = "words", box = Box(260, 1_740, 820, 1_820)) }
            }
            expect.withMessage("done on '%s' with '%s' under the finger", title, words).that(swiping(page)).doesNotContain("swipe")
        }
    }

    @Test
    fun `other things are still swiped`() {
        val whole = Box(0, 0, 1080, 2400)
        val page = screen(app, title = "Videos") { list(id = "feed", box = whole) { row(id = "video", box = whole) { text("Cats", id = "name") } } }
        assertThat(swiping(page)).containsExactly("swipe")
    }

    /** A question of Android on top of the page of an app. */
    private class Asked(private val app: String, private val owner: String, private val question: String) : World() {
        private var isOpen = false
        private var asks = true

        override fun screen(now: Long): Screen = if (!isOpen) {
            screen("com.home") { icon("Shop") }
        } else {
            screen(app, title = "Shop") {
                text("Good morning", id = "hello")
                text("Your things", id = "things")
                button("Next", id = "next", box = Box(100, 1_000, 900, 1_150))
                if (asks) {
                    window(WindowKind.APP, owner, title = question, box = Box(60, 800, 1_020, 1_600)) {
                        text(question, id = "$owner:id/alertTitle")
                        button("Allow", id = "android:id/button1")
                        button("Cancel", id = "android:id/button2")
                    }
                }
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) isOpen = true
            if (a !is Action.Press) return
            val name = Look(on).face(checkNotNull(node)).name
            note("press $name")
            if (name == "Allow") asks = false
        }
    }

    @Test
    fun `an answer to a question of the phone is never learned and never repeated`() {
        listOf(
            "com.android.systemui" to "Allow USB debugging?",
            "com.android.settings" to "Allow Evil Helper to have full control of your device?",
        ).forEach { (owner, question) ->
            val calm = screen(app, title = "Shop") {
                text("Good morning", id = "hello")
                text("Your things", id = "things")
                button("Next", id = "next", box = Box(100, 1_000, 900, 1_150))
            }
            val next = Step("s2", StepKind.PRESS, MarkMaker.mark(calm, calm.nodes.lastIndex, hash))
            val task = Task("t", "Order", listOf(open(), next), salt = "salt")
            val first = FakePhone(Asked(app, owner, question)).apply {
                onAsk = { q, phone -> if (q == Question.Popup) listOf(phone.user("Allow")) else emptyList() }
                onTurn = { _, phone -> listOf(phone.user("Allow")) }
            }
            first.run(task)
            val later = Asked(app, owner, question)
            FakePhone(later).run(first.saved ?: task)
            expect.withMessage("pressed the next time, when it says '%s'", question).that(later.log).doesNotContain("press Allow")
        }
    }
}
