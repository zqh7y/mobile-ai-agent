package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WatchStop
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** "Slide to pay": a finger that only moves can do as much harm as one that presses. */
class SlidesTest {
    /** How apps build a slider. */
    private enum class Shape {
        /** One thing that says what it is. */
        BUTTON,

        /** A frame with words and a picture in it that is pulled. */
        FRAME,

        /** The slider of Android, with the words above it. */
        BAR,

        /** Only the words. The app doesn't tell that there is more. */
        WORDS,
    }

    private fun ScreenBuilder.slider(shape: Shape, words: String) {
        val bar = Box(40, 1900, 1040, 2060)
        val middle = Box(260, 1950, 820, 2010)
        when (shape) {
            Shape.BUTTON -> button(words, id = "slider", box = bar)

            Shape.FRAME -> group(id = "slider", box = bar) {
                text(words, box = middle)
                icon(id = "thumb", clickable = false, box = Box(50, 1910, 190, 2050))
            }

            Shape.BAR -> group(box = bar) {
                text(words, box = Box(260, 1900, 820, 1950))
                node(Node(role = Role.SLIDER, viewId = "com.taxi:id/bar", box = Box(40, 1950, 1040, 2060)))
            }

            Shape.WORDS -> text(words, box = middle)
        }
    }

    private fun page(shape: Shape, words: String, done: Boolean = false): Screen = screen("com.taxi", title = "Trip") {
        text("Trip to the airport")
        text("Anna is waiting")
        button("Message", id = "message")
        if (done) text("Thank you") else slider(shape, words)
    }

    /** A page with a slider. Whatever moves over the page, moves the slider. */
    private inner class Trip(val shape: Shape, val words: String) : World() {
        var done = false

        override fun screen(now: Long): Screen = page(shape, words, done)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            note(a.toString())
            if (a !is Action.Open) done = true
        }

        fun byHand(): List<RunEvent> {
            note("by hand")
            done = true
            return emptyList()
        }
    }

    private val open = Step("s0", StepKind.OPEN_APP, values = StepValues(appPackage = "com.taxi", appName = "Taxi"))

    private fun swipe(way: Swipe, x: Float, y: Float, app: String = "com.taxi") =
        Step("s1", StepKind.SWIPE, values = StepValues(appPackage = app, swipe = way, x = x, y = y))

    private fun place(x: Float, y: Float) = Step("s1", StepKind.PRESS_PLACE, values = StepValues(appPackage = "com.taxi", x = x, y = y))

    private fun task(vararg s: Step) = Task("t", "Taxi", s.toList(), salt = "m", hasRun = true)

    private val onlyByHand = listOf(
        "Slide to pay 45 ₪", "Swipe right to pay", "Slide to confirm", "Swipe to order", "Slide to unlock", "Slide to call", "Slide to finish the trip",
        "Проведите, чтобы оплатить", "Сдвиньте для подтверждения", "Проведите для заказа", "Сдвиньте, чтобы разблокировать", "Смахните, чтобы позвонить", "Проведите, чтобы завершить поездку",
        "החליקו לתשלום", "החליקו לאישור",
    )
    private val help = listOf("Slide to call 112", "Slide for SOS", "Slide for an emergency call", "Проведите для экстренного вызова", "Сдвиньте для SOS")

    // ---- In a run ---------------------------------------------------------------------------------------------------

    @Test
    fun `a slide that pays, orders, confirms, unlocks or calls is the user's, whatever a file says`() {
        for (shape in Shape.entries) {
            for (words in onlyByHand) {
                for (step in listOf(swipe(Swipe.RIGHT, 0.1f, 0.83f), swipe(Swipe.LEFT, 0.9f, 0.83f))) {
                    val w = Trip(shape, words)
                    val phone = FakePhone(w).apply { onTurn = { _, _ -> w.byHand() } }
                    val r = phone.run(task(open, step))
                    val name = "$words as $shape, ${step.values.swipe}"
                    assertWithMessage(name).that(w.log.drop(1)).containsExactly("by hand")
                    assertWithMessage(name).that(phone.turns).hasSize(1)
                    assertWithMessage(name).that(r).isInstanceOf(RunResult.Done::class.java)
                }
            }
        }
    }

    @Test
    fun `the ring is around the slider, and the reason fits`() {
        for ((words, why) in listOf("Slide to pay 45 ₪" to YourTurnReason.MONEY, "Slide to unlock" to YourTurnReason.LOCK, "Slide to delete account" to YourTurnReason.DELETE_ACCOUNT)) {
            val w = Trip(Shape.FRAME, words)
            val phone = FakePhone(w).apply { onTurn = { _, _ -> w.byHand() } }
            phone.run(task(open, swipe(Swipe.RIGHT, 0.1f, 0.83f)))
            val turn = phone.turns.single()
            assertThat(turn.reason).isEqualTo(why)
            assertThat(turn.look?.face(checkNotNull(turn.node))?.name).isEqualTo(words)
        }
    }

    @Test
    fun `a slider that stays where it is, then the user says that he is done`() {
        val w = Trip(Shape.BAR, "Slide to confirm")
        val phone = FakePhone(w).apply { onTurn = { _, p -> listOf(RunEvent.GoOn(p.now + 4_000)) } }
        val r = phone.run(task(open, swipe(Swipe.RIGHT, 0.1f, 0.83f)))
        assertThat(w.log).hasSize(1)
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        // And without a word of the user nothing happens at all.
        val alone = FakePhone(w).run(task(open, swipe(Swipe.RIGHT, 0.1f, 0.83f)))
        assertThat((alone as RunResult.Stopped).reason).isEqualTo(StopReason.NO_PRESS)
        assertThat(w.log).hasSize(2)
    }

    @Test
    fun `a slide that calls for help ends the run`() {
        for (shape in Shape.entries) {
            for (words in help) {
                val w = Trip(shape, words)
                val r = FakePhone(w).run(task(open, swipe(Swipe.RIGHT, 0.1f, 0.83f)))
                assertWithMessage("$words as $shape").that(w.log).hasSize(1)
                assertWithMessage("$words as $shape").that((r as? RunResult.Failed)?.reason).isEqualTo(FailReason.DANGER)
            }
        }
    }

    @Test
    fun `a swipe upwards that begins on a slider or crosses it is the user's too`() {
        val low = Trip(Shape.BAR, "Slide to pay")
        FakePhone(low).run(task(open, swipe(Swipe.UP, 0.9f, 0.83f)))
        assertThat(low.log).hasSize(1)

        class Middle : World() {
            override fun screen(now: Long) = screen("com.taxi", title = "Trip") {
                text("Trip to the airport")
                button("Slide to confirm", id = "slider", box = Box(40, 1200, 1040, 1360))
            }

            override fun act(a: Action, on: Screen, node: Int?, now: Long) = note(a.toString())
        }
        val middle = Middle()
        FakePhone(middle).run(task(open, swipe(Swipe.UP, 0.5f, 0.8f)))
        assertThat(middle.log).hasSize(1)
    }

    @Test
    fun `a press at a place where a buy button is today is the user's`() {
        val w = Trip(Shape.BUTTON, "Buy now")
        val phone = FakePhone(w).apply { onTurn = { _, _ -> w.byHand() } }
        phone.run(task(open, place(0.5f, 0.83f)))
        assertThat(phone.turns.single().reason).isEqualTo(YourTurnReason.MONEY)
        assertThat(w.log.drop(1)).containsExactly("by hand")
    }

    /** Short videos, one after the other. */
    private class Feed(val caption: String, val button: String?, val from: Int = 420, val until: Int = 760) : World() {
        var number = 1

        override fun screen(now: Long): Screen = screen("com.clips", title = "Clips") {
            list(id = "pages", role = Role.PAGER, box = Box(0, 0, 1080, 2250)) {
                group(id = "clip", clickable = true, box = Box(0, 0, 1080, 2250)) {
                    node(Node(role = Role.GROUP, viewId = "com.clips:id/video", box = Box(0, 0, 1080, 2250)))
                    text("Anna $number", box = Box(40, 1690, 300, 1750))
                    if (button != null) button(button, id = "button", box = Box(from, 1660, until, 1780))
                    text(caption, box = Box(40, 1960, 800, 2100))
                    icon("Like", box = Box(940, 1200, 1060, 1320))
                    icon("Share", box = Box(940, 1400, 1060, 1520))
                }
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.SwipeOver) {
                val pressed = button != null && a.x * 1080 >= from && a.x * 1080 < until
                note(if (pressed) "over $button" else a.swipe.name)
                number++
            } else {
                note(a::class.simpleName.orEmpty())
            }
        }
    }

    private val next = listOf(swipe(Swipe.UP, 0.55f, 0.72f, "com.clips"), swipe(Swipe.UP, 0.55f, 0.72f, "com.clips").copy(id = "s2"))
    private val openClips = Step("s0", StepKind.OPEN_APP, values = StepValues(appPackage = "com.clips", appName = "Clips"))

    @Test
    fun `videos go on, whatever is written below them`() {
        val captions = listOf(
            "I buy a house and pay for it", "Swipe up for more", "Проведите вверх, чтобы увидеть больше", "Slide 3 of 10", "My 112 days in Peru", "SOS", "Swipe to see more photos",
            "Листайте дальше", "Как оплатить проезд", "Swipe left to see the order of the songs",
        )
        for (caption in captions) {
            val w = Feed(caption, button = null)
            val phone = FakePhone(w)
            val r = phone.run(task(openClips, *next.toTypedArray()))
            assertWithMessage(caption).that(w.log).containsExactly("Open", "UP", "UP").inOrder()
            assertWithMessage(caption).that(phone.turns).isEmpty()
            assertWithMessage(caption).that(r).isInstanceOf(RunResult.Done::class.java)
        }
    }

    @Test
    fun `a button that subscribes or buys is swiped around`() {
        for (button in listOf("Subscribe", "Buy 49 €", "Оформить подписку", "Оплатить")) {
            val w = Feed("Good morning", button)
            val phone = FakePhone(w)
            phone.run(task(openClips, *next.toTypedArray()))
            assertWithMessage(button).that(w.log).containsExactly("Open", "UP", "UP").inOrder()
            assertWithMessage(button).that(phone.turns).isEmpty()
        }
    }

    @Test
    fun `a button for help beside the finger doesn't end the run, but nothing touches it`() {
        val w = Feed("Good morning", "SOS")
        val r = FakePhone(w).run(task(openClips, *next.toTypedArray()))
        assertThat(w.log).containsExactly("Open", "UP", "UP").inOrder()
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `no way around it, then the user swipes himself and says when it is done`() {
        val w = Feed("Good morning", "Buy now", from = 0, until = 1080)
        val phone = FakePhone(w).apply {
            onTurn = { t, p ->
                // Without a ring, because the button isn't what he shall touch.
                assertThat(t.node).isNull()
                w.number++
                listOf(RunEvent.GoOn(p.now))
            }
        }
        val r = phone.run(task(openClips, *next.toTypedArray()))
        assertThat(w.log).containsExactly("Open")
        assertThat(phone.turns.map { it.reason }).containsExactly(YourTurnReason.MONEY, YourTurnReason.MONEY)
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
    }

    // ---- In a show --------------------------------------------------------------------------------------------------

    private val home = screen("com.home") { icon("Taxi") }

    private fun maker(events: List<Raw>): StepMaker {
        val context = ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25), appName = { "Taxi" })
        return StepMaker(context, WordHash("m")).also { m -> events.forEach(m::add) }
    }

    private fun maker(before: Screen, x: Int, y: Int, toX: Int, toY: Int, after: Screen): StepMaker =
        maker(listOf(RawScreen(1_000, home), RawScreen(1_400, before), RawTouch(2_100, TouchKind.MOVE, x, y, toX, toY, 300), RawScreen(2_700, after)))

    private fun slid(shape: Shape, words: String) = maker(page(shape, words), 110, 1980, 1000, 1985, page(shape, words, done = true))

    @Test
    fun `what the user slid in the show is his turn in every run`() {
        for (shape in Shape.entries) {
            for (words in onlyByHand) {
                val name = "$words as $shape"
                val steps = slid(shape, words).finish()
                assertWithMessage(name).that(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.YOUR_TURN).inOrder()
                assertWithMessage(name).that(steps.last().doer).isEqualTo(Doer.USER)
                assertWithMessage(name).that(steps.last().mark?.name).isEqualTo(words)

                val w = Trip(shape, words)
                val phone = FakePhone(w).apply { onTurn = { _, _ -> w.byHand() } }
                val r = phone.run(task(*steps.toTypedArray()))
                assertWithMessage(name).that(w.log.drop(1)).containsExactly("by hand")
                assertWithMessage(name).that(phone.turns.single().node).isNotNull()
                assertWithMessage(name).that(r).isInstanceOf(RunResult.Done::class.java)
            }
        }
    }

    @Test
    fun `let go too early and slid once more is one step, and two sliders are two`() {
        val pay = page(Shape.FRAME, "Slide to pay 45 ₪")
        val finish = page(Shape.FRAME, "Slide to finish")
        val events = listOf(
            RawScreen(1_000, home),
            RawScreen(1_400, pay),
            RawTouch(2_100, TouchKind.MOVE, 110, 1_980, 520, 1_985, 200),
            RawScreen(2_500, pay),
            RawTouch(3_000, TouchKind.MOVE, 110, 1_980, 1_000, 1_985, 300),
            RawScreen(3_600, finish),
            RawTouch(5_000, TouchKind.MOVE, 110, 1_980, 1_000, 1_985, 300),
            RawScreen(5_600, page(Shape.FRAME, "", done = true)),
        )
        assertThat(maker(events).finish().map { it.mark?.name }).containsExactly(null, "Slide to pay 45 ₪", "Slide to finish").inOrder()
    }

    @Test
    fun `a slide that calls for help ends the show`() {
        for (shape in Shape.entries) {
            for (words in help) {
                val m = slid(shape, words)
                assertWithMessage("$words as $shape").that(m.stop).isEqualTo(WatchStop.DANGER)
                assertWithMessage("$words as $shape").that(m.finish().map { it.kind }).containsExactly(StepKind.OPEN_APP)
            }
        }
    }

    @Test
    fun `scrolling that begins on a slider, a nudge, and the volume are no steps`() {
        for (shape in Shape.entries) {
            val pay = page(shape, "Slide to pay 45 ₪")
            assertWithMessage("scrolled over $shape").that(maker(pay, 540, 1980, 545, 900, pay).finish().map { it.kind }).containsExactly(StepKind.OPEN_APP)
            assertWithMessage("a nudge at $shape").that(maker(pay, 110, 1980, 170, 1980, pay).finish().map { it.kind }).containsExactly(StepKind.OPEN_APP)
            val volume = page(shape, "Volume")
            assertWithMessage("volume as $shape").that(maker(volume, 110, 1980, 900, 1980, volume).finish().map { it.kind }).containsExactly(StepKind.OPEN_APP)
        }
    }

    @Test
    fun `swipe up to pay goes upwards`() {
        val sheet = page(Shape.WORDS, "Swipe up to pay")
        val steps = maker(sheet, 540, 1980, 545, 700, page(Shape.WORDS, "", done = true)).finish()
        assertThat(steps.last().values.yourTurn).isEqualTo(YourTurnReason.MONEY)
    }
}
