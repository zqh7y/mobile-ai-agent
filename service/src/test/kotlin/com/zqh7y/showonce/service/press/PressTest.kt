package com.zqh7y.showonce.service.press

import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.collect.Range
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import com.zqh7y.showonce.service.TestClock
import com.zqh7y.showonce.service.TestService
import com.zqh7y.showonce.service.read.Snapshot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** The last check before something is pressed. Everything that can go wrong in this moment ends without a press. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class PressTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val clock = TestClock()
    private var running = true
    private var noTouch = emptySet<String>()
    private val press = Press(service, Handler(Looper.getMainLooper()), clock, { running }, { noTouch }, {})
    private val done = ArrayList<String>()

    /** A page, and Android's own things for it that write down what is done to them. */
    private inner class Page(app: String = "com.example.app", build: ScreenBuilder.() -> Unit) {
        val screen: Screen = screen(app, build = build)
        val live = screen.nodes.map(::live)
        val look = Look(screen)
        val snapshot = Snapshot(screen, live, 0, 0, hides = false, late = false, split = false)

        @Suppress("DEPRECATION")
        private fun live(n: Node): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
            setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom))
            isVisibleToUser = n.visible
            isEnabled = n.enabled
            isClickable = n.clickable
            isEditable = n.editable
            isPassword = n.password
            viewIdResourceName = n.viewId
            text = n.text
            contentDescription = n.description
            shadowOf(this).setRefreshReturnValue(true)
            shadowOf(this).setOnPerformActionListener { action, with ->
                done += "$action ${n.text ?: n.description ?: n.hint}"
                val typed = with?.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE)
                if (typed != null) text = typed
                true
            }
        }

        fun press(node: Int, reason: Reason = Reason.RUN) = press.press(Target.Thing(snapshot, look, node), reason)
    }

    private var go = 0
    private val shift = Page { go = button("Go online", id = "go") }

    @Test
    fun `presses the button that was seen`() {
        assertThat(shift.press(go)).isEqualTo(Outcome.DONE)
        assertThat(done).containsExactly("${AccessibilityNodeInfo.ACTION_CLICK} Go online")
        assertThat(press.count).isEqualTo(1)
    }

    /** A web page gives a button a line that comes up under the mouse, and Android tells that line as its text. */
    @Test
    fun `a button that shows its hint as a text is still the same`() {
        var weaves = 0
        val page = Page { weaves = node(Node(role = Role.BUTTON, description = "Weaves", hint = "Pass each thread over", clickable = true, box = Box(0, 300, 500, 500))) }
        page.live[weaves].apply {
            text = "Pass each thread over"
            isShowingHintText = true
        }
        assertThat(page.press(weaves)).isEqualTo(Outcome.DONE)
        // Now it says something of its own.
        page.live[weaves].isShowingHintText = false
        assertThat(page.press(weaves)).isEqualTo(Outcome.CHANGED)
    }

    @Test
    fun `nothing is pressed after stop`() {
        running = false
        assertThat(shift.press(go)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
    }

    @Test
    fun `nothing is pressed when the button says something else now`() {
        shift.live[go].text = "Go offline"
        assertThat(shift.press(go)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
    }

    /** A new message came, and the list put Bob into the row that was Anna's. The row itself has no name of its own, and "Call" says the same. */
    @Test
    fun `nothing is pressed when the row belongs to somebody else now`() {
        var row = 0
        var name = 0
        var last = 0
        var call = 0
        fun page() = Page {
            list(id = "chats") {
                for (who in listOf("Dora", "Carl", "Anna")) {
                    row = row(id = "row") {
                        name = text(who, id = "name")
                        last = text("See you, $who", id = "last")
                        call = icon("Call", id = "call")
                    }
                }
            }
        }
        for (which in listOf({ row }, { call })) {
            val p = page()
            // What she wrote last is no part of who she is.
            p.live[last].text = "Are you there?"
            assertThat(p.press(which())).isEqualTo(Outcome.DONE)
            p.live[name].text = "Bob"
            assertThat(p.press(which())).isEqualTo(Outcome.CHANGED)
            assertThat(press.why).isEqualTo("its name")
        }
        assertThat(done).hasSize(2)
    }

    @Test
    fun `nothing is pressed when the button moved, went away or can't be pressed any more`() {
        shift.live[go].setBoundsInScreen(Rect(0, 900, 300, 1_000))
        assertThat(shift.press(go)).isEqualTo(Outcome.CHANGED)
        val gone = Page { go = button("Go online") }
        shadowOf(gone.live[go]).setRefreshReturnValue(false)
        assertThat(gone.press(go)).isEqualTo(Outcome.CHANGED)
        val grey = Page { go = button("Go online") }
        grey.live[go].isEnabled = false
        assertThat(grey.press(go)).isEqualTo(Outcome.CHANGED)
        val hidden = Page { go = button("Go online") }
        hidden.live[go].isVisibleToUser = false
        assertThat(hidden.press(go)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
        assertThat(press.count).isEqualTo(0)
    }

    /** It grows and shrinks by a few pixels without end, so that somebody presses it. */
    @Test
    fun `a button that breathes is still the same one`() {
        val page = Page { go = button("Play", id = "play", box = Box(200, 600, 520, 720)) }
        page.live[go].setBoundsInScreen(Rect(196, 598, 524, 722))
        assertThat(page.press(go)).isEqualTo(Outcome.DONE)
        // That far it has left its place.
        page.live[go].setBoundsInScreen(Rect(200, 620, 520, 740))
        assertThat(page.press(go)).isEqualTo(Outcome.CHANGED)
        // Where a place inside it counts, nothing may have moved.
        val sound = Page { go = node(Node(role = Role.SLIDER, box = Box(40, 800, 1_040, 900))) }
        sound.live[go].setBoundsInScreen(Rect(42, 800, 1_042, 900))
        val quiet = Target.Thing(sound.snapshot, sound.look, go, byFinger = true, spot = 0.25f to 0.5f)
        assertThat(press.press(quiet, Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(fingers).isEmpty()
        assertThat(press.count).isEqualTo(1)
    }

    @Test
    fun `money is never pressed in a run, whoever asks for it`() {
        var pay = 0
        val shop = Page("com.shop") {
            text("Total: $24.90")
            pay = button("Pay now", id = "pay")
        }
        assertThat(shop.press(pay)).isEqualTo(Outcome.CHANGED)
        val box = shop.screen.nodes[pay].box
        assertThat(press.press(Target.Place(shop.look, box.centerX.toFloat(), box.centerY.toFloat()), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
        // But the user may press it himself while the glass is there.
        assertThat(shop.press(pay, Reason.PASSED_ON)).isEqualTo(Outcome.DONE)
    }

    @Test
    fun `nothing is ever pressed in a bank`() {
        var next = 0
        val bank = Page("com.revolut.revolut") { next = button("Next") }
        assertThat(bank.press(next)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
    }

    @Test
    fun `nothing is pressed, scrolled or swiped in an app the user wants to be left alone`() {
        noTouch = setOf("com.example.app")
        assertThat(shift.press(go)).isEqualTo(Outcome.CHANGED)
        assertThat(press.press(Target.Scroller(shift.snapshot, shift.look, 0, true), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        val up = listOf(Track(listOf(300f to 900f, 300f to 200f), 0, 200))
        assertThat(press.press(Target.Fingers(up, shift.look), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        // A run always knows where it is. Without a page nothing moves.
        noTouch = emptySet()
        assertThat(press.press(Target.Fingers(up), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
        assertThat(press.count).isEqualTo(0)
    }

    /** Where our fingers came down and went up, one after the other. Android's stand-in only writes them down. */
    private val fingers: List<List<Int>>
        get() = shadowOf(service).gesturesDispatched.map { g ->
            val path = g.description().getStroke(0).path
            val length = PathMeasure(path, false).length
            // A touch has no length, and then Android can't tell where it is.
            val line = PathMeasure(if (length > 0) path else Path(path).apply { lineTo(-1f, -1f) }, false)
            val at = FloatArray(2)
            listOf(0f, length).flatMap {
                line.getPosTan(it, at, null)
                at.map(Float::toInt)
            }
        }

    @Test
    fun `what must not be pressed isn't swiped over either, but the user's own finger is passed on`() {
        val up = Track(listOf(500f to 1_700f, 500f to 700f), 0, 180)
        val across = Track(listOf(120f to 1_980f, 800f to 1_980f), 0, 180)
        val beside = Track(listOf(900f to 1_700f, 900f to 700f), 0, 180)
        val slider = Page { button("Slide to pay 45 ₪", id = "slider", box = Box(40, 1_900, 1_040, 2_060)) }
        val words = Page { text("Проведите, чтобы разблокировать", box = Box(260, 1_950, 820, 2_010)) }
        val buy = Page { button("Buy now", box = Box(300, 1_640, 760, 1_760)) }
        val onTheWay = Page { button("Оплатить", box = Box(300, 1_000, 760, 1_120)) }
        val help = Page { button("SOS", box = Box(300, 1_000, 760, 1_120)) }
        for ((page, track) in listOf(slider to across, words to across, buy to up, onTheWay to up, help to up)) {
            assertThat(press.press(Target.Fingers(listOf(track), page.look), Reason.RUN)).isEqualTo(Outcome.CHANGED)
            assertThat(press.press(Target.Fingers(listOf(beside, track), page.look), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        }
        assertThat(fingers).isEmpty()
        assertThat(press.count).isEqualTo(0)
        press.press(Target.Fingers(listOf(beside), buy.look), Reason.RUN)
        // The same swipe, but it was the user, and the glass only gives it on.
        press.press(Target.Fingers(listOf(across)), Reason.PASSED_ON)
        press.press(Target.Fingers(listOf(across), slider.look), Reason.PASSED_ON)
        assertThat(fingers).containsExactly(listOf(900, 1_700, 900, 700), listOf(120, 1_980, 800, 1_980), listOf(120, 1_980, 800, 1_980)).inOrder()
    }

    @Test
    fun `a thing is held and carried in one go, and only when both are still the same`() {
        var milk = 0
        var bread = 0
        fun page(last: String = "Bread") = Page {
            list(box = Box(0, 200, 1_080, 2_000)) {
                milk = row(box = Box(0, 200, 1_080, 400)) { text("Milk", box = Box(40, 240, 400, 360)) }
                row(box = Box(0, 400, 1_080, 600)) { text("Eggs", box = Box(40, 440, 400, 560)) }
                bread = row(box = Box(0, 600, 1_080, 800)) { text(last, box = Box(40, 640, 400, 760)) }
            }
        }
        fun Page.carry(until: Float = 700f) =
            press.press(Target.Carry(snapshot, look, milk, bread, listOf(500f to 300f, 500f to until), stands = 800, millis = 600), Reason.RUN)
        page().carry()
        val stroke = shadowOf(service).gesturesDispatched.single().description().also { assertThat(it.strokeCount).isEqualTo(1) }.getStroke(0)
        val way = PathMeasure(stroke.path, false)
        fun at(millis: Long) = FloatArray(2).also { way.getPosTan(way.length * millis / stroke.duration, it, null) }[1]
        assertThat(stroke.duration).isEqualTo(800 + 600 + Press.REST_MILLIS)
        for (still in listOf(0L, 400L, 790L)) assertThat(at(still)).isWithin(4f).of(300f)
        assertThat(at(1_100)).isWithin(20f).of(500f)
        for (still in listOf(1_410L, 1_500L, 1_600L)) assertThat(at(still)).isWithin(4f).of(700f)

        // Out of the page, or something else lies there by now.
        assertThat(page().carry(until = 5_000f)).isEqualTo(Outcome.CHANGED)
        assertThat(page().also { it.live[bread].isVisibleToUser = false }.carry()).isEqualTo(Outcome.CHANGED)
        assertThat(page().also { shadowOf(it.live[milk]).setRefreshReturnValue(false) }.carry()).isEqualTo(Outcome.CHANGED)
        assertThat(page("Slide to pay").carry()).isEqualTo(Outcome.CHANGED)
        assertThat(shadowOf(service).gesturesDispatched).hasSize(1)
    }

    /** Older phones ask only ten times a second where the finger is. */
    @Test
    @Config(sdk = [33])
    fun `a drawn line keeps its corners, and a throw stays as quick as it was`() {
        val page = Page { text("Draw a house", box = Box(0, 0, 400, 80)) }
        val house = listOf(200f to 1_000f, 200f to 600f, 400f to 400f, 600f to 600f, 600f to 1_000f)
        press.press(Target.Fingers(listOf(Track(house, 0, 500, turns = true)), page.look), Reason.RUN)
        press.press(Target.Fingers(listOf(Track(house, 0, 120))), Reason.PASSED_ON)
        val (drawn, thrown) = shadowOf(service).gesturesDispatched.map { it.description().getStroke(0) }
        assertThat(thrown.duration).isEqualTo(120)
        val way = PathMeasure(drawn.path, false)
        val seen = ((0..drawn.duration step 100) + drawn.duration).map { t -> FloatArray(2).also { way.getPosTan(way.length * t / drawn.duration, it, null) }.let { it[0] to it[1] } }
        for ((x, y) in house) assertThat(seen.any { (a, b) -> kotlin.math.hypot(a - x, b - y) < 12 }).isTrue()
    }

    @Test
    fun `our own things leave the place before the finger comes`() {
        val asked = ArrayList<Pair<Box, Int>>()
        val careful = Press(service, Handler(Looper.getMainLooper()), clock, { running }, { noTouch }, { asked += it to shadowOf(service).gesturesDispatched.size })
        careful.press(Target.Place(shift.look, 500f, 30f), Reason.RUN)
        val (place, before) = asked.single()
        assertThat(place.contains(500, 30)).isTrue()
        assertThat(before).isEqualTo(0)
        assertThat(fingers).hasSize(1)
        // Nothing of ours lies under the user's own finger, for the glass got it first.
        careful.press(Target.Fingers(listOf(Track(listOf(500f to 30f), 0, 60))), Reason.PASSED_ON)
        assertThat(asked).hasSize(1)
        assertThat(fingers).hasSize(2)
    }

    @Test
    fun `a place on a slider that pays isn't touched`() {
        val page = Page {
            group(box = Box(0, 1_800, 1_080, 2_100)) {
                text("Slide to pay", box = Box(300, 1_820, 780, 1_880))
                node(Node(role = Role.SLIDER, box = Box(40, 1_900, 1_040, 2_060)))
            }
        }
        assertThat(press.press(Target.Place(page.look, 1_000f, 1_980f), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        val slider = page.look.screen.nodes.indexOfFirst { it.role == Role.SLIDER }
        assertThat(press.press(Target.Thing(page.snapshot, page.look, slider, byFinger = true, spot = 0.96f to 0.5f), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(fingers).isEmpty()
    }

    @Test
    fun `two quick presses are two fingers of one gesture`() {
        var film = 0
        val page = Page { film = group(clickable = true, box = Box(0, 200, 1_080, 2_000)) { text("Cats", box = Box(40, 1_800, 500, 1_880)) } }
        press.press(Target.Thing(page.snapshot, page.look, film, byFinger = true, twice = true), Reason.RUN)
        val gesture = shadowOf(service).gesturesDispatched.single().description()
        assertThat(gesture.strokeCount).isEqualTo(2)
        assertThat(gesture.getStroke(1).startTime - gesture.getStroke(0).duration).isIn(Range.closed(40L, 290L))
    }

    @Test
    fun `a slider is pressed where it was shown and nowhere else`() {
        var slider = 0
        val page = Page { slider = node(Node(role = Role.SLIDER, box = Box(40, 800, 1_040, 900))) }
        press.press(Target.Thing(page.snapshot, page.look, slider, byFinger = true, spot = 0.25f to 0.5f), Reason.RUN)
        assertThat(fingers.single()).isEqualTo(listOf(290, 850, 290, 850))
        // Some sliders have their knob as a part of its own.
        val knob = Page {
            slider = group(clickable = true, role = Role.SLIDER, box = Box(40, 800, 1_040, 900)) {
                node(Node(role = Role.SLIDER, box = Box(240, 800, 340, 900)))
            }
        }
        press.press(Target.Thing(knob.snapshot, knob.look, slider, byFinger = true, spot = 0.25f to 0.5f), Reason.RUN)
        assertThat(fingers).hasSize(2)
        // Something lies on that place. The middle would be another value.
        val covered = Page {
            slider = node(Node(role = Role.SLIDER, box = Box(40, 800, 1_040, 900)))
            button("Help", box = Box(200, 780, 400, 920))
        }
        assertThat(press.press(Target.Thing(covered.snapshot, covered.look, slider, byFinger = true, spot = 0.25f to 0.5f), Reason.RUN)).isEqualTo(Outcome.REFUSED)
    }

    @Test
    fun `a finger that presses a row doesn't press the button in the middle of it`() {
        var row = 0
        val list = Page {
            row = group(clickable = true, box = Box(0, 300, 1_080, 500)) {
                text("Anna", box = Box(40, 320, 300, 380))
                button("Call", id = "call", box = Box(400, 310, 700, 490))
            }
        }
        press.press(Target.Thing(list.snapshot, list.look, row, byFinger = true), Reason.RUN)
        val (x, y) = fingers.single()
        assertThat(x in 400 until 700).isFalse()
        assertThat(y in 300 until 500).isTrue()
        // Nothing of the row is free: better ask than call.
        val full = Page {
            row = group(clickable = true, box = Box(0, 300, 1_080, 500)) {
                button("Anna", box = Box(0, 300, 540, 500))
                button("Call", box = Box(540, 300, 1_080, 500))
            }
        }
        assertThat(press.press(Target.Thing(full.snapshot, full.look, row, byFinger = true), Reason.RUN)).isEqualTo(Outcome.REFUSED)
        assertThat(fingers).hasSize(1)
    }

    @Test
    fun `a finger never lands on a notification`() {
        var row = 0
        fun page(right: Int) = Page {
            row = group(clickable = true, box = Box(0, 100, 1_080, 300)) { text("Anna", box = Box(40, 120, 300, 180)) }
            window(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 60, right, 340))
        }
        val whole = page(1_070)
        assertThat(press.press(Target.Place(whole.look, 540f, 200f), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(press.press(Target.Fingers(listOf(Track(listOf(540f to 900f, 540f to 200f), 0, 300)), whole.look), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(press.press(Target.Thing(whole.snapshot, whole.look, row, byFinger = true), Reason.RUN)).isEqualTo(Outcome.REFUSED)
        assertThat(fingers).isEmpty()
        // Beside it the row is free.
        val part = page(700)
        press.press(Target.Thing(part.snapshot, part.look, row, byFinger = true), Reason.RUN)
        assertThat(fingers.single()[0]).isAtLeast(700)
    }

    @Test
    fun `a finger that scrolls goes around what must not be pressed`() {
        var list = 0
        fun shop(from: Int, until: Int) = Page {
            list = list(id = "shop", box = Box(0, 200, 1_080, 2_200)) {
                for (n in 0 until 5) {
                    row(box = Box(0, 200 + n * 400, 1_080, 600 + n * 400)) {
                        text("Pizza $n", box = Box(40, 220 + n * 400, 280, 280 + n * 400))
                        button("Buy 9 €", box = Box(from, 240 + n * 400, until, 560 + n * 400))
                    }
                }
            }
        }.also { p -> shadowOf(p.live[list]).setOnPerformActionListener { _, _ -> false } }
        val shop = shop(300, 1_080)
        press.press(Target.Scroller(shop.snapshot, shop.look, list, forward = true), Reason.RUN)
        val (x, from, _, to) = fingers.single()
        assertThat(x).isLessThan(300)
        assertThat(from).isGreaterThan(to)
        val full = shop(0, 1_080)
        assertThat(press.press(Target.Scroller(full.snapshot, full.look, list, forward = true), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(fingers).hasSize(1)
    }

    @Test
    fun `types and checks that the text is there`() {
        var field = 0
        val chat = Page { field = field(hint = "Message", id = "entry") }
        assertThat(press.press(Target.Field(chat.snapshot, chat.look, field, "Hi Anna"), Reason.RUN)).isEqualTo(Outcome.DONE)
        assertThat(chat.live[field].text.toString()).isEqualTo("Hi Anna")
        assertThat(done).containsExactly("${AccessibilityNodeInfo.ACTION_SET_TEXT} Message")
    }

    /** A field for a number puts signs between its digits. Another number, or another amount, is no such thing. */
    @Test
    fun `a number that the field writes in its own way has arrived`() {
        val right = listOf("5550100199" to "(555) 010-0199", "+15550100" to "+1 555-0100", "31122026" to "31/12/2026", "0830" to "08:30", "12" to "\u206612\u2069")
        val wrong = listOf("1250" to "12.50", "1250" to "1,250", "5" to "-5", "5550100199" to "555010019", "12" to "112", "Hi Anna" to "(Hi Anna)", "7" to "")
        for ((cases, how) in listOf(right to Outcome.DONE, wrong to Outcome.REFUSED)) {
            for ((wanted, there) in cases) {
                var field = 0
                val form = Page { field = field(hint = "Number", id = "entry") }
                shadowOf(form.live[field]).setOnPerformActionListener { action, _ ->
                    if (action == AccessibilityNodeInfo.ACTION_SET_TEXT) form.live[field].text = there
                    true
                }
                assertWithMessage("$wanted as $there").that(press.press(Target.Field(form.snapshot, form.look, field, wanted), Reason.RUN)).isEqualTo(how)
            }
        }
    }

    /** Android's own field answers "done" to this key and does nothing while it isn't the one that is written in. */
    @Test
    fun `a field is chosen before its key is pressed`() {
        for (isThere in listOf(false, true)) {
            var field = 0
            val page = Page { field = field(hint = "Search", id = "query") }
            page.live[field].isFocused = isThere
            var searched = 0
            val steps = ArrayList<Int>()
            shadowOf(page.live[field]).setOnPerformActionListener { action, _ ->
                steps += action
                if (action == AccessibilityNodeInfo.ACTION_FOCUS) page.live[field].isFocused = true
                if (action == AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id && page.live[field].isFocused) searched++
                true
            }
            assertThat(press.press(Target.EnterKey(page.snapshot, page.look, field), Reason.RUN)).isEqualTo(Outcome.DONE)
            assertThat(searched).isEqualTo(1)
            assertThat(steps).hasSize(if (isThere) 1 else 2)
        }
    }

    /** Android gives up after five seconds and says "no". The app may still do it. */
    @Test
    fun `no answer in time is no refusal`() {
        for ((millis, how) in listOf(0L to Outcome.REFUSED, 900L to Outcome.REFUSED, 5_000L to Outcome.UNSURE, 5_040L to Outcome.UNSURE)) {
            shadowOf(shift.live[go]).setOnPerformActionListener { _, _ ->
                clock.now += millis
                false
            }
            assertThat(shift.press(go)).isEqualTo(how)
        }
    }

    @Test
    fun `a text that arrived is there, whatever Android says about it`() {
        var field = 0
        val chat = Page { field = field(hint = "Message", id = "entry") }
        shadowOf(chat.live[field]).setOnPerformActionListener { _, with ->
            clock.now += 5_000
            with?.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE)?.let { chat.live[field].text = it }
            false
        }
        assertThat(press.press(Target.Field(chat.snapshot, chat.look, field, "Hi Anna"), Reason.RUN)).isEqualTo(Outcome.DONE)
    }

    @Test
    fun `a finger of the user in the middle of typing ends it, and nothing more is done`() {
        var field = 0
        val chat = Page { field = field(hint = "Message", id = "entry") }
        shadowOf(chat.live[field]).setOnPerformActionListener { action, _ ->
            done += "$action"
            running = false
            false
        }
        assertThat(press.press(Target.Field(chat.snapshot, chat.look, field, "Hi Anna"), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(done).containsExactly("${AccessibilityNodeInfo.ACTION_SET_TEXT}")
    }

    @Test
    fun `a password is never typed`() {
        var field = 0
        val login = Page { field = field(hint = "Password", id = "pw", password = true) }
        assertThat(press.press(Target.Field(login.snapshot, login.look, field, "1234"), Reason.RUN)).isEqualTo(Outcome.CHANGED)
        assertThat(done).isEmpty()
    }

    @Test
    fun `a press by name makes one echo, the next touch is the user`() {
        shift.press(go)
        clock.now += 50
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isTrue()
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isFalse()
    }

    /** The run and the open question both listen. The second one stopped the run, as if the user had touched the page. */
    @Test
    fun `everybody who listens hears the echo once`() {
        shift.press(go)
        clock.now += 50
        assertThat(press.isOwnTouch(clock.now, finger = false, by = "question")).isTrue()
        clock.now += 5
        assertThat(press.isOwnTouch(clock.now, finger = false, by = "run")).isTrue()
        assertThat(press.isOwnTouch(clock.now, finger = false, by = "question")).isFalse()
        assertThat(press.isOwnTouch(clock.now, finger = false, by = "run")).isFalse()
    }

    @Test
    fun `a real finger is never taken for ours`() {
        shift.press(go)
        assertThat(press.isOwnTouch(clock.now, finger = true, by = this)).isFalse()
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isTrue()
    }

    @Test
    fun `an echo that never came is forgotten`() {
        shift.press(go)
        clock.now += 10_000
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isFalse()
    }

    /** Android 8 makes no echo. A show that began two seconds after a run lost its first press that way. */
    @Test
    @Config(sdk = [26])
    fun `without an echo the next touch is the user`() {
        shift.press(go)
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isFalse()
        clock.now += 1_900
        shadowOf(Looper.getMainLooper()).idleFor(400, TimeUnit.MILLISECONDS)
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isFalse()
    }

    /** A show that begins right after a run has a listener of its own, which never heard that press. Its first press got lost. */
    @Test
    fun `whoever begins to listen later hears the user`() {
        shift.press(go)
        clock.now += 50
        press.listens("show")
        clock.now += 1_000
        assertThat(press.isOwnTouch(clock.now, finger = false, by = "show")).isFalse()
    }

    /** On Android 17 it took a second. The echo of an answer paused the run that had just gone on. */
    @Test
    fun `an echo that comes after the next press is still ours`() {
        shift.press(go)
        clock.now += 400
        shadowOf(Looper.getMainLooper()).idleFor(400, TimeUnit.MILLISECONDS)
        shift.press(go)
        clock.now += 500
        shadowOf(Looper.getMainLooper()).idleFor(500, TimeUnit.MILLISECONDS)
        assertThat(press.isOwnTouch(clock.now, finger = true, by = this)).isFalse()
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isTrue()
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isTrue()
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isFalse()
    }

    /** The second one stopped the run, as if the user had touched the page. */
    @Test
    fun `two quick presses are two touches of ours`() {
        for ((twice, touches) in listOf(true to 2, false to 1)) {
            press.press(Target.Thing(shift.snapshot, shift.look, go, byFinger = true, twice = twice), Reason.RUN)
            repeat(touches) { assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isTrue() }
            assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isFalse()
            clock.now += 10_000
        }
    }

    /** Then the echo waits in the queue of the main thread, too. */
    @Test
    fun `on a busy phone the echo comes late and is still ours`() {
        shift.press(go)
        clock.now += 2_000
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isTrue()
        shift.press(go)
        // The clearing of the first press says nothing about the second one.
        shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS)
        shift.press(go)
        shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS)
        assertThat(press.isOwnTouch(clock.now, finger = false, by = this)).isTrue()
    }

    /** A drawn finger only explores the page then, and Android would say that it was done. */
    @Test
    fun `while the screen is read aloud no finger is drawn, and nobody claims that it was`() {
        var explores = true
        val careful = Press(service, Handler(Looper.getMainLooper()), clock, { running }, { noTouch }, {}, { explores })
        val up = listOf(Track(listOf(500f to 1_500f, 500f to 700f), 0, 180))
        val drawn = listOf(
            Target.Place(shift.look, 500f, 1_500f),
            Target.Fingers(up, shift.look),
            Target.Thing(shift.snapshot, shift.look, go, byFinger = true),
        )
        for (t in drawn) assertThat(careful.press(t, Reason.RUN)).isEqualTo(Outcome.HIS)
        assertThat(fingers).isEmpty()
        assertThat(careful.count).isEqualTo(0)
        // Everything that needs no finger stays.
        assertThat(careful.press(Target.Thing(shift.snapshot, shift.look, go), Reason.RUN)).isEqualTo(Outcome.DONE)
        assertThat(careful.press(Target.Scroller(shift.snapshot, shift.look, go, true), Reason.RUN)).isEqualTo(Outcome.DONE)
        assertThat(fingers).isEmpty()
        explores = false
        drawn.forEach { careful.press(it, Reason.RUN) }
        assertThat(fingers).hasSize(3)
    }
}
