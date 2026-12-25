package com.zqh7y.showonce.service.over

import android.app.Activity
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.pen.Ink
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class BarViewTest {
    private val page = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val paper = Paper(page, Ink.LIGHT)
    private val bar = BarView(paper, null).also(page::setContentView)
    private val pressed = ArrayList<String>()

    private fun lay() = ShadowLooper.idleMainLooper()

    private fun choices(of: ViewGroup = bar): List<ChoiceView> =
        (0 until of.childCount).map(of::getChildAt).flatMap {
            if (it is ChoiceView) {
                listOf(it)
            } else if (it is ViewGroup) {
                choices(it)
            } else {
                emptyList()
            }
        }

    private fun finger(action: Int, on: View) {
        touch(action, on)
        ShadowLooper.idleMainLooper(120, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    private fun touch(action: Int, on: View, aside: Int = 0) {
        var x = on.width / 2f - aside
        var y = on.height / 2f
        var v: View = on
        while (v !== bar) {
            x += v.left
            y += v.top
            v = v.parent as View
        }
        val at = SystemClock.uptimeMillis()
        bar.dispatchTouchEvent(MotionEvent.obtain(at, at, action, x, y, 0))
    }

    @Test
    fun `stop works while the text changes`() {
        bar.say("1 of 6", listOf(Answer("Stop") { pressed += "first" }))
        lay()
        val stop = choices().single()
        finger(MotionEvent.ACTION_DOWN, stop)
        bar.say("2 of 6", listOf(Answer("Stop") { pressed += "second" }))
        lay()
        assertThat(choices().single()).isSameInstanceAs(stop)
        finger(MotionEvent.ACTION_UP, stop)
        assertThat(pressed).containsExactly("second")
    }

    @Test
    fun `a word is pressed the moment the finger goes up, not after the next picture`() {
        bar.say("1 of 6", listOf(Answer("Stop") { pressed += "stop" }))
        lay()
        val stop = choices().single()
        touch(MotionEvent.ACTION_DOWN, stop)
        assertThat(pressed).isEmpty()
        touch(MotionEvent.ACTION_UP, stop)
        assertThat(pressed).containsExactly("stop")
        lay()
        assertThat(pressed).containsExactly("stop")
        assertThat(stop.isPressed).isFalse()
    }

    @Test
    fun `whoever changes his mind slides off the word`() {
        bar.say("1 of 6", listOf(Answer("Stop") { pressed += "stop" }))
        lay()
        val stop = choices().single()
        finger(MotionEvent.ACTION_DOWN, stop)
        touch(MotionEvent.ACTION_MOVE, stop, aside = stop.width * 2)
        touch(MotionEvent.ACTION_UP, stop, aside = stop.width * 2)
        lay()
        assertThat(pressed).isEmpty()
        // Not even when he comes back over it.
        finger(MotionEvent.ACTION_DOWN, stop)
        touch(MotionEvent.ACTION_MOVE, stop, aside = stop.width * 2)
        touch(MotionEvent.ACTION_MOVE, stop)
        touch(MotionEvent.ACTION_UP, stop)
        lay()
        assertThat(pressed).isEmpty()
        finger(MotionEvent.ACTION_DOWN, stop)
        touch(MotionEvent.ACTION_CANCEL, stop)
        lay()
        assertThat(pressed).isEmpty()
    }

    @Test
    fun `other choices take the place of the old ones`() {
        bar.say("1 of 6", listOf(Answer("Stop") { pressed += "stop" }))
        bar.say("You touched the screen, so I paused.", listOf(Answer("Go on") { pressed += "go on" }, Answer("Stop") { pressed += "stop" }))
        lay()
        assertThat(choices().map { it.text.toString() }).containsExactly("Go on", "Stop").inOrder()
        choices().first().performClick()
        assertThat(pressed).containsExactly("go on")
    }

    @Test
    fun `everything can be pressed with a big thumb and nothing lies on top of each other`() {
        bar.say("“Morning” starts in 10", listOf(Answer("Now") {}, Answer("Not today") {}))
        lay()
        for (c in choices()) {
            assertThat(c.height).isAtLeast(paper.px(48f))
            assertThat(c.width).isAtLeast(paper.px(48f))
        }
        val (a, b) = choices()
        assertThat(a.right <= b.left || a.bottom <= b.top).isTrue()
    }
}
