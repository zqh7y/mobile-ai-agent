package com.zqh7y.showonce.service.watch

import android.os.SystemClock
import android.view.MotionEvent
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.service.Events
import com.zqh7y.showonce.service.over.FrameView
import com.zqh7y.showonce.service.over.bubbles
import com.zqh7y.showonce.service.over.button
import com.zqh7y.showonce.service.over.placeOf
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The bubble under a finger, and what each of its choices does with the steps.
 *
 * Not on Android 16: this made-up phone says there only once that the first picture of a window is on the screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h640dp-xhdpi")
class ShowChoicesTest {
    private val stage = ShowStage("Next", "More", "Send")

    @After
    fun tidy() = stage.worker.quit()

    // ---- The dot under a finger -------------------------------------------------------------------------------------

    private fun touch(action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val e = MotionEvent.obtain(now, now, action, x, y, 0)
        stage.bubble.dispatchTouchEvent(e)
        e.recycle()
        stage.pass(20)
    }

    /** A finger on the middle of the dot that moves in ten small parts, as on a real screen. */
    private fun drag(dx: Int, dy: Int) {
        val from = place()
        touch(MotionEvent.ACTION_DOWN, from.centerX.toFloat(), from.centerY.toFloat())
        for (i in 1..10) touch(MotionEvent.ACTION_MOVE, from.centerX + dx * i / 10f, from.centerY + dy * i / 10f)
        touch(MotionEvent.ACTION_UP, (from.centerX + dx).toFloat(), (from.centerY + dy).toFloat())
    }

    private fun place(): Box = stage.overlays.placeOf(stage.bubble)

    private fun isOpen() = "Cancel" in stage.said

    private fun assertInside(b: Box) {
        val area = stage.overlays.area()
        assertWithMessage("$b in $area").that(b.left >= area.left && b.top >= area.top && b.right <= area.right && b.bottom <= area.bottom).isTrue()
    }

    @Test
    fun `the dot goes with the finger, and that opens nothing`() {
        val before = place()
        drag(-120, 200)
        assertThat(place()).isEqualTo(Box(before.left - 120, before.top + 200, before.right - 120, before.bottom + 200))
        assertThat(isOpen()).isFalse()
        // Without moving it is a press.
        val arrow = checkNotNull(stage.bubble.button("More choices"))
        val (x, y) = arrow.x + arrow.width / 2f to arrow.y + arrow.height / 2f
        touch(MotionEvent.ACTION_DOWN, x, y)
        touch(MotionEvent.ACTION_UP, x, y)
        assertThat(isOpen()).isTrue()
    }

    @Test
    fun `nobody can push the dot off the screen`() {
        for ((dx, dy) in listOf(-3_000 to 0, 0 to -3_000, 3_000 to 0, 0 to 3_000, -3_000 to -3_000, 3_000 to 3_000)) {
            drag(dx, dy)
            assertInside(place())
        }
        assertThat(isOpen()).isFalse()
    }

    @Test
    fun `the dot goes up when the keyboard comes, and stays off it`() {
        drag(0, 3_000)
        val low = place()
        val top = low.top - 200
        stage.overlays.keepAbove(top)
        assertThat(place().bottom).isAtMost(top)
        assertInside(place())
        // Not even a finger puts it on the keys.
        drag(0, 3_000)
        assertThat(place().bottom).isAtMost(top)
        // The keyboard is gone, and the dot may go down again.
        stage.overlays.keepAbove(null)
        drag(0, 3_000)
        assertThat(place()).isEqualTo(low)
    }

    @Test
    fun `a dot that comes while the keyboard is open doesn't lie on it`() {
        val top = place().bottom - 4
        stage.overlays.clear()
        stage.overlays.keepAbove(top)
        stage.overlays.watching(1, {}, {}, {})
        assertThat(place().bottom).isAtMost(top)
        assertInside(place())
    }

    @Test
    fun `a keyboard that went away during a pause is forgotten`() {
        drag(0, 3_000)
        val low = place()
        stage.overlays.keepAbove(low.top - 200)
        stage.choose("Pause")
        stage.choose("Go on")
        stage.pass(3_000)
        drag(0, 3_000)
        assertThat(place()).isEqualTo(low)
    }

    // ---- The choices ------------------------------------------------------------------------------------------------

    @Test
    fun `done gives the steps that were shown`() {
        stage.press()
        stage.press()
        stage.choose("Done")
        assertThat(stage.result?.end).isEqualTo(ShowEnd.DONE)
        assertThat(stage.steps).containsExactly(ShowStage.APP, "Next", "More").inOrder()
        assertThat(stage.overlays.count).isEqualTo(0)
    }

    @Test
    fun `undo last takes out one step and says which`() {
        stage.press()
        stage.press()
        assertThat(stage.count).isEqualTo(3)
        stage.choose("Undo the last step")
        assertThat(stage.said).contains("Taken out: Press “More”")
        assertThat(stage.count).isEqualTo(2)
        assertThat(isOpen()).isFalse()
        // It goes on watching.
        stage.press()
        stage.choose("Done")
        assertThat(stage.steps).containsExactly(ShowStage.APP, "Next", "Send").inOrder()
    }

    @Test
    fun `cancel leaves nothing`() {
        stage.press()
        stage.press()
        stage.choose("Cancel")
        assertThat(stage.result?.end).isEqualTo(ShowEnd.CANCELLED)
        assertThat(stage.result?.steps).isEmpty()
        assertThat(stage.overlays.count).isEqualTo(0)
        assertThat(stage.listens.last()).isEqualTo(Events.NONE)
    }

    @Test
    fun `while it is paused it hears nothing, and no press is remembered`() {
        stage.press()
        stage.choose("Pause")
        assertThat(stage.listens.last()).isEqualTo(Events.NONE)
        assertThat(stage.show.watcher).isNull()
        assertThat(stage.overlays.views.filterIsInstance<Sensor>()).isEmpty()
        assertThat(stage.overlays.views.filterIsInstance<FrameView>().single().kind).isEqualTo(FrameView.Kind.NONE)
        val heard = stage.heard.size
        stage.press()
        assertThat(stage.heard).hasSize(heard)
        stage.choose("Go on")
        stage.pass(3_000)
        assertThat(stage.listens.last()).isEqualTo(Events.ALL)
        stage.press()
        stage.choose("Done")
        assertThat(stage.steps).containsExactly(ShowStage.APP, "Next", "Send").inOrder()
    }

    // ---- Start again ------------------------------------------------------------------------------------------------

    @Test
    fun `start again throws the steps away and watches from a fresh start`() {
        stage.press()
        stage.press()
        assertThat(stage.count).isEqualTo(3)
        val old = stage.show.watcher
        stage.again()
        // It is no end: nobody gets a task from it.
        assertThat(stage.result).isNull()
        stage.pass(3_000)
        assertThat(stage.show.watcher).isNotSameInstanceAs(old)
        assertThat(stage.count).isEqualTo(1)
        assertThat(stage.listens.last()).isEqualTo(Events.ALL)
        // One of each, so nothing of the old one was left behind.
        assertThat(stage.overlays.bubbles).hasSize(1)
        assertThat(stage.overlays.views.filterIsInstance<Sensor>()).hasSize(1)
        assertThat(stage.overlays.views.filterIsInstance<FrameView>()).hasSize(1)
        stage.press()
        stage.choose("Done")
        assertThat(stage.steps).containsExactly(ShowStage.APP, "Send").inOrder()
        assertThat(stage.overlays.count).isEqualTo(0)
    }

    @Test
    fun `what the old show still says after start again counts nothing`() {
        stage.press()
        // Pressed, and not judged yet.
        stage.press(waits = 0)
        stage.again()
        stage.pass(3_000)
        assertThat(stage.count).isEqualTo(1)
        stage.choose("Done")
        assertThat(stage.steps).containsExactly(ShowStage.APP)
    }

    @Test
    fun `go on closes the question and changes nothing`() {
        stage.press()
        checkNotNull(stage.bubble.button("More choices")).performClick()
        stage.pass(100)
        assertThat(stage.said).containsAtLeast("Undo the last step", "Start again", "Cancel", "Go on")
        stage.choose("Go on")
        assertThat(isOpen()).isFalse()
        assertThat(stage.count).isEqualTo(2)
        stage.press()
        stage.choose("Done")
        assertThat(stage.steps).containsExactly(ShowStage.APP, "Next", "More").inOrder()
    }

    @Test
    fun `whoever hears the screen is told of Done, and not of a square`() {
        val note = stage.overlays.views.filterIsInstance<TextView>().single()
        assertThat(note.text.toString()).contains("the square")
        assertThat(note.contentDescription.toString()).contains("Press Done")
        stage.pass(3_000)
        assertThat(stage.overlays.views.filterIsInstance<TextView>()).isEmpty()
    }
}
