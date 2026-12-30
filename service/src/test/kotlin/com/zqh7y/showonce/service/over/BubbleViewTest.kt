package com.zqh7y.showonce.service.over

import android.app.Activity
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.pen.Ink
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "w360dp-h640dp-xhdpi")
class BubbleViewTest {
    private val page = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val done = ArrayList<String>()
    private val hand = object : Hand {
        override fun down() {
            done += "down"
        }

        override fun up(chose: Boolean) {
            done += "up $chose"
        }
    }
    private var moved = 0f
    private val bubble = BubbleView(Paper(page, Ink.LIGHT), hand) { x, _ -> moved += x }.also {
        page.setContentView(FrameLayout(page).apply { addView(it, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)) })
    }

    private fun watching(steps: Int) = Bubble.Watching(steps, { done += "pause" }, { done += "again" }, { done += "done $steps" })
    private fun working(words: String) = Bubble.Working(words, 0.5f) { done += "stop $words" }
    private fun asking(words: String = "Is it done?", stop: (() -> Unit)? = { done += "stop" }) =
        Bubble.Asking(words, listOf(Answer("Yes") { done += "yes" }, Answer("No") { done += "no" }), stop = stop)

    private fun shows(b: Bubble) {
        bubble.show(b)
        ShadowLooper.idleMainLooper()
    }

    private fun later(millis: Long) = ShadowLooper.idleMainLooper(millis, TimeUnit.MILLISECONDS)

    private fun all(v: View = bubble): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } }.orEmpty())

    private val buttons: List<View> get() = all().filter { it.isShown && it.isClickable && it !== bubble }

    private fun button(word: String) = buttons.first { it.contentDescription == word || (it as? android.widget.TextView)?.text?.toString() == word }

    private fun touch(action: Int, on: View, aside: Float = 0f) {
        var x = on.width / 2f + aside
        var y = on.height / 2f
        var v: View = on
        while (v !== bubble) {
            x += v.left
            y += v.top
            v = v.parent as View
        }
        val at = SystemClock.uptimeMillis()
        bubble.dispatchTouchEvent(MotionEvent.obtain(at, at, action, x, y, 0))
    }

    private fun press(word: String) = button(word).let {
        touch(MotionEvent.ACTION_DOWN, it)
        touch(MotionEvent.ACTION_UP, it)
    }

    @Test
    fun `everything in it says the moment it is pressed what was pressed`() {
        shows(watching(3))
        for (word in listOf("Pause", "More choices", "Done")) press(word)
        shows(Bubble.Paused(3, { done += "go on" }, { done += "finish" }))
        for (word in listOf("Go on", "Done")) press(word)
        shows(working("4 of 6"))
        press("Stop")
        assertThat(done.filterNot { it.startsWith("down") || it.startsWith("up") })
            .containsExactly("pause", "again", "done 3", "go on", "finish", "stop 4 of 6").inOrder()
        assertThat(done.filter { it.startsWith("up") }.toSet()).containsExactly("up true")
    }

    /** "This page is slow" makes the bubble wider. The finger landed next to "Stop", and the run only paused. */
    @Test
    fun `a finger on its way to stop still stops when the bubble grows`() {
        fun pressAt(x: Float, y: Float) = listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach {
            val at = SystemClock.uptimeMillis()
            // Counted from the corner of the screen, like on a phone.
            val corner = IntArray(2).also(bubble::getLocationOnScreen)
            val e = MotionEvent.obtain(at, at, it, x + corner[0], y + corner[1], 0)
            e.offsetLocation(-corner[0].toFloat(), -corner[1].toFloat())
            bubble.dispatchTouchEvent(e)
        }
        for (wait in listOf(300L, 3_000L)) {
            shows(working("4 of 6"))
            later(2_000)
            val old = button("Stop").let { it.left + it.width / 2f to it.height / 2f }
            shows(asking("The page is slow today.", stop = { done += "stop" }))
            assertThat(button("Stop").left.toFloat()).isGreaterThan(old.first)
            later(wait)
            done.clear()
            pressAt(old.first, old.second)
            assertThat(done).isEqualTo(if (wait < 1_000) listOf("down", "stop", "up true") else listOf("down", "up false"))
        }
    }

    @Test
    fun `stop works while the number changes, and when a question comes up under the finger`() {
        shows(working("1 of 6"))
        val stop = button("Stop")
        touch(MotionEvent.ACTION_DOWN, stop)
        shows(working("2 of 6"))
        assertThat(button("Stop")).isSameInstanceAs(stop)
        shows(asking())
        assertThat(button("Stop")).isSameInstanceAs(stop)
        touch(MotionEvent.ACTION_UP, stop)
        assertThat(done).containsExactly("down", "stop", "up true").inOrder()
    }

    @Test
    fun `a new question feels no finger for half a second, but stop does`() {
        shows(asking())
        press("Yes")
        assertThat(done).doesNotContain("yes")
        press("Stop")
        assertThat(done).contains("stop")
        later(500)
        press("Yes")
        assertThat(done).contains("yes")
    }

    @Test
    fun `a finger that moves it presses nothing`() {
        shows(watching(1))
        val at = button("Done")
        touch(MotionEvent.ACTION_DOWN, at)
        touch(MotionEvent.ACTION_MOVE, at, -60f)
        touch(MotionEvent.ACTION_MOVE, at, -90f)
        touch(MotionEvent.ACTION_UP, at, -90f)
        assertThat(done).containsExactly("down", "up false").inOrder()
        assertThat(moved).isLessThan(-20f)
        assertThat(bubble.isHeld).isFalse()
    }

    @Test
    fun `everything is big enough for a finger and has a name`() {
        val least = 48 * page.resources.displayMetrics.density
        for (b in listOf(watching(112), Bubble.Paused(3, {}, {}), working("4 of 6"), asking())) {
            shows(b)
            later(600)
            for (v in buttons) {
                assertThat(v.width).isAtLeast(least.toInt())
                assertThat(v.height).isAtLeast(least.toInt())
                // The slime may be silent: another button says the same.
                val name = v.contentDescription ?: (v as? android.widget.TextView)?.text
                if (v.importantForAccessibility != View.IMPORTANT_FOR_ACCESSIBILITY_NO) assertThat(name.toString()).isNotEmpty()
            }
        }
    }

    @Test
    fun `while it only counts down the answers can be pressed all the time`() {
        fun left(n: Int) = Bubble.Asking("Starts in $n", listOf(Answer("Not today") { done += "no $n" }), aloud = n == 10, stop = {})
        shows(left(10))
        later(600)
        shows(left(9))
        press("Not today")
        assertThat(done).contains("no 9")
    }

    /** Four long names and "Something else" need more room than there is, so they get a little smaller. */
    @Test
    @Config(sdk = [26, 36], fontScale = 2f)
    fun `all long answers are on a small screen in very big letters`() {
        val names = List(4) { "Заказы и доставка на сегодня" } + "Другое"
        val high = (568 * page.resources.displayMetrics.density).toInt()
        bubble.most = high
        shows(Bubble.Asking("Я не увидел нажатия. Что вы нажали?", names.map { Answer(it) {} }, stop = {}))
        assertThat(bubble.height).isAtMost(high)
        for (v in buttons) {
            val at = android.graphics.Rect(0, 0, v.width, v.height).also { bubble.offsetDescendantRectToMyCoords(v, it) }
            assertThat(at.bottom).isAtMost(bubble.height)
            if (v is android.widget.TextView) assertThat(v.height).isAtLeast(v.layout.height)
        }
        assertThat(buttons.size).isEqualTo(6)
    }

    /** With the phone on its side and the keyboard open there is hardly any room. */
    @Test
    fun `without room for the words the answers and stop are still there`() {
        bubble.most = (118 * page.resources.displayMetrics.density).toInt()
        shows(asking("Your turn: type the password."))
        assertThat(bubble.height).isAtMost(bubble.most)
        for (word in listOf("Yes", "No", "Stop")) assertThat(button(word).height).isAtLeast((48 * page.resources.displayMetrics.density).toInt())
    }

    /** A keyboard takes half of a small screen. What is asked can still be read, and every answer can be scrolled to. */
    @Test
    @Config(sdk = [26, 36], fontScale = 2f)
    fun `above a keyboard a line of the question and the answers are still there`() {
        val one = page.resources.displayMetrics.density
        bubble.most = (250 * one).toInt()
        shows(Bubble.Asking("Я не увидел нажатия. Что вы нажали?", listOf("Заказы", "Доставка на сегодня", "Настройки", "Другое").map { a -> Answer(a) { done += a } }, stop = {}))
        assertThat(bubble.height).isAtMost(bubble.most)
        val question = all().single { it.isShown && (it as? android.widget.TextView)?.text?.startsWith("Я не увидел") == true } as android.widget.TextView
        val seen = android.graphics.Rect().also { assertThat(question.getGlobalVisibleRect(it)).isTrue() }
        assertThat(seen.height()).isAtLeast(question.lineHeight.coerceAtMost((48 * one).toInt()))
        assertThat(seen.width()).isAtLeast((100 * one).toInt())
        later(500)
        val last = button("Другое")
        last.requestRectangleOnScreen(android.graphics.Rect(0, 0, last.width, last.height), true)
        assertThat(android.graphics.Rect().also(last::getGlobalVisibleRect).height()).isEqualTo(last.height)
        last.performClick()
        assertThat(done).contains("Другое")
    }

    @Test
    @Config(sdk = [36], fontScale = 2f)
    fun `a long question in very big letters leaves half of the screen and all answers`() {
        shows(asking("I pressed the button, but I can’t see that it worked. ".repeat(6)))
        assertThat(bubble.height).isAtMost(page.resources.displayMetrics.heightPixels * 6 / 10)
        assertThat(bubble.width).isAtMost(page.resources.displayMetrics.widthPixels - 2 * 16 * 2)
        for (word in listOf("Yes", "No", "Stop")) assertThat(button(word).height).isGreaterThan(0)
    }
}
