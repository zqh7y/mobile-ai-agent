package com.zqh7y.showonce.service.over

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.TestService
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * One bubble shows everything one after the other, and a finger can lie on it at any time. So every state is tried after
 * every other one: "Stop" always works, an answer is only for the question that was read, and nothing stays behind.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "w360dp-h640dp-xhdpi")
class BubbleAcceptanceTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val overlays = Overlays(service, Paper(service, Ink.LIGHT))
    private val button = Box(100, 60, 400, 160)
    private var stopped = 0
    private val answered = ArrayList<String>()

    private fun answers(from: String, vararg words: String) = words.map { Answer(it) { answered += "$from: $it" } }

    /** Everything a run does with the bubble. Two questions have the same words to press. */
    private val states: Map<String, () -> Unit> = mapOf(
        "count" to { overlays.bar("“Morning” starts in 3", emptyList(), works = true) { stopped++ } },
        "working" to { overlays.working("1 of 6", 0.2f) { stopped++ } },
        "slow" to { overlays.working("Still loading. I’m waiting.", 0.2f) { stopped++ } },
        "your turn" to { overlays.bar("Your turn: type the password.", answers("your turn", "Go on"), works = true) { stopped++ } },
        "touched" to {
            overlays.clean()
            overlays.noFrame()
            overlays.bar("You touched the screen, so I paused.", answers("touched", "Go on"), works = false) { stopped++ }
        },
        "which" to { overlays.ask("Is it one of these?", answers("which", "1", "None of them"), { stopped++ }, listOf(button), watches = true, onPage = true) },
        "did it" to { overlays.ask("Did it work?", answers("did it", "Yes", "No"), { stopped++ }) },
        "in use" to { overlays.ask("Replace it?", answers("in use", "Yes", "No"), { stopped++ }, near = listOf(button)) },
        "show me" to { overlays.ask("Show me the button.", emptyList(), { stopped++ }, watches = true, onPage = true) },
    )

    /** What else happens meanwhile. */
    private val between: Map<String, () -> Unit> = mapOf(
        "nothing" to {},
        "unask" to { overlays.unask() },
        "press" to { overlays.keepFree(button) },
        "ring" to { overlays.ring(button, 0) },
        "keys" to { overlays.typing(button, emptyList(), 700) },
        "glass" to { overlays.addBelow(View(service), overlays.window(720, 1280, 0)) },
        "note" to { overlays.note("I missed that one.") },
    )

    private val bubble get() = overlays.bubbles.single()

    private fun pass(millis: Long = 0) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun finger(action: Int, on: View) {
        var x = on.width / 2f
        var y = on.height / 2f
        var v = on
        while (v !== bubble) {
            x += v.left
            y += v.top
            v = v.parent as View
        }
        val now = SystemClock.uptimeMillis()
        bubble.dispatchTouchEvent(MotionEvent.obtain(now, now, action, x, y, 0))
    }

    private fun stop() = checkNotNull(bubble.button("Stop")) { "no Stop" }

    private fun begin(state: () -> Unit) {
        overlays.clear()
        answered.clear()
        stopped = 0
        state()
        pass(1_000)
    }

    @Test
    fun `stop works in every state, after every other one, also when it changes under the finger`() {
        for ((a, first) in states) {
            for ((b, second) in states) {
                for ((c, what) in between) {
                    val way = "$a, $c, $b"
                    begin(first)
                    finger(MotionEvent.ACTION_DOWN, stop())
                    what()
                    second()
                    pass(50)
                    finger(MotionEvent.ACTION_UP, stop())
                    assertWithMessage("$way: Stop under the finger").that(stopped).isEqualTo(1)
                    pass()
                    // And the new state has its own.
                    val s = stop()
                    assertWithMessage("$way: Stop can be seen").that(s.width > 0 && s.height > 0).isTrue()
                    finger(MotionEvent.ACTION_DOWN, s)
                    finger(MotionEvent.ACTION_UP, s)
                    assertWithMessage("$way: Stop afterwards").that(stopped).isEqualTo(2)
                    assertWithMessage(way).that(answered).isEmpty()
                }
            }
        }
    }

    @Test
    fun `an answer is only for the question that he has read`() {
        for ((a, first) in states) {
            for ((b, second) in states) {
                for ((c, what) in between) {
                    if (a == b) continue
                    begin(first)
                    for (word in bubble.seen().filterIsInstance<PillView>().map { it.text.toString() }) {
                        begin(first)
                        finger(MotionEvent.ACTION_DOWN, checkNotNull(bubble.button(word)))
                        what()
                        second()
                        pass(50)
                        finger(MotionEvent.ACTION_UP, checkNotNull(bubble.button(word)))
                        assertWithMessage("$a, $c, $b: “$word”").that(answered).isEmpty()
                        // The new question stands there now, and the second half of a double press must not answer it either.
                        pass()
                        bubble.seen().filterIsInstance<PillView>().forEach {
                            finger(MotionEvent.ACTION_DOWN, it)
                            finger(MotionEvent.ACTION_UP, it)
                        }
                        assertWithMessage("$a, $c, $b: pressed twice").that(answered).isEmpty()
                    }
                }
            }
        }
    }

    @Test
    fun `clear leaves nothing, whatever was there, also with a finger on it and later`() {
        for ((a, first) in states) {
            for ((c, what) in between) {
                for (held in listOf(true, false)) {
                    begin(first)
                    val old = bubble
                    if (held) finger(MotionEvent.ACTION_DOWN, stop())
                    what()
                    states.getValue("did it")()
                    overlays.note("Undone.")
                    overlays.clear()
                    pass(6_000)
                    assertWithMessage("$a, $c, a finger on it: $held").that(overlays.views).isEmpty()
                    assertThat(overlays.isHeld).isFalse()
                    assertThat(old.isAttachedToWindow).isFalse()
                    // The next one begins from nothing.
                    overlays.working("1 of 2", 0f) {}
                    assertThat(bubble).isNotSameInstanceAs(old)
                    assertThat(overlays.views.flatMap { it.said() }).containsExactly("1 of 2")
                }
            }
        }
    }
}
