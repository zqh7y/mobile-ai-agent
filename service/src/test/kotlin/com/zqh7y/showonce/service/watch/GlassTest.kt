package com.zqh7y.showonce.service.watch

import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.service.TestClock
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class GlassTest {
    private val clock = TestClock()
    private val touches = ArrayList<Touch>()
    private var taken = 0
    private val glass = Glass(ApplicationProvider.getApplicationContext(), clock, {}, { touches += it }, { taken++ }, { _, y -> y > 1_000 })

    private fun event(action: Int, at: Long, vararg places: Pair<Float, Float>, device: Int = 3, flags: Int = 0) {
        val who = Array(places.size) { i -> PointerProperties().apply { id = i } }
        val where = Array(places.size) { i ->
            PointerCoords().apply {
                x = places[i].first
                y = places[i].second
            }
        }
        val source = InputDevice.SOURCE_TOUCHSCREEN
        glass.onTouchEvent(MotionEvent.obtain(1_000, at, action, places.size, who, where, 0, 0, 1f, 1f, device, 0, source, flags))
    }

    @Test
    fun `a short press stays short on a phone that is late`() {
        event(MotionEvent.ACTION_DOWN, 1_000, 100f to 200f)
        clock.now += 900
        event(MotionEvent.ACTION_UP, 1_070, 100f to 200f)
        val t = touches.single()
        assertThat(t.kind).isEqualTo(TouchKind.TAP)
        assertThat(t.downAt).isEqualTo(1_000)
        assertThat(t.millis).isEqualTo(70)
        assertThat(t.finger).isTrue()
    }

    @Test
    fun `a long press, a swipe, two fingers`() {
        event(MotionEvent.ACTION_DOWN, 1_000, 100f to 200f)
        event(MotionEvent.ACTION_UP, 1_700, 101f to 201f)
        event(MotionEvent.ACTION_DOWN, 2_000, 100f to 900f)
        event(MotionEvent.ACTION_MOVE, 2_050, 100f to 600f)
        event(MotionEvent.ACTION_UP, 2_100, 100f to 300f)
        event(MotionEvent.ACTION_DOWN, 3_000, 300f to 600f)
        event(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 3_010, 300f to 600f, 400f to 700f)
        event(MotionEvent.ACTION_MOVE, 3_100, 200f to 500f, 500f to 800f)
        event(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 3_150, 200f to 500f, 500f to 800f)
        event(MotionEvent.ACTION_UP, 3_160, 200f to 500f)
        assertThat(touches.map { it.kind }).containsExactly(TouchKind.HOLD, TouchKind.MOVE, TouchKind.PINCH).inOrder()
        assertThat(touches[1].toY).isEqualTo(300f)
        assertThat(touches[2].tracks).hasSize(2)
    }

    @Test
    fun `a finger that rests and then moves is passed on with its whole rest, a quick one as before`() {
        event(MotionEvent.ACTION_DOWN, 1_000, 100f to 200f)
        event(MotionEvent.ACTION_MOVE, 1_300, 103f to 202f)
        event(MotionEvent.ACTION_MOVE, 1_650, 100f to 260f)
        event(MotionEvent.ACTION_MOVE, 1_900, 100f to 500f)
        event(MotionEvent.ACTION_UP, 2_250, 100f to 800f)
        event(MotionEvent.ACTION_DOWN, 3_000, 100f to 900f)
        event(MotionEvent.ACTION_MOVE, 3_150, 100f to 860f)
        event(MotionEvent.ACTION_UP, 5_300, 100f to 300f)
        val (held, quick) = touches
        assertThat(held.kind).isEqualTo(TouchKind.MOVE)
        assertThat(held.stood).isEqualTo(650)
        assertThat(held.millis).isEqualTo(1_250)
        val track = held.tracks.single()
        assertThat(track.stands).isEqualTo(800)
        assertThat(track.millis).isEqualTo(600)
        assertThat(track.points.first()).isEqualTo(100f to 200f)
        assertThat(track.points.last()).isEqualTo(100f to 800f)
        assertThat(quick.stood).isEqualTo(0)
        assertThat(quick.tracks.single().let { listOf(it.stands, it.rests, it.millis) }).containsExactly(0L, 0L, 900L).inOrder()
    }

    @Test
    fun `a letter on a drawing takes its time`() {
        val board = Glass(ApplicationProvider.getApplicationContext(), clock, {}, { touches += it }, { taken++ }, { _, _ -> false }, { _, y -> y < 1_000 })
        fun draw(y: Float) {
            fun send(action: Int, at: Long, x: Float, y: Float) = board.onTouchEvent(MotionEvent.obtain(1_000, at, action, x, y, 0))
            send(MotionEvent.ACTION_DOWN, 1_000, 100f, y)
            for (k in 1..200) send(MotionEvent.ACTION_MOVE, 1_000L + k * 10, 100f + k * 2, y + k % 50)
            send(MotionEvent.ACTION_UP, 3_010, 500f, y)
        }
        draw(300f)
        draw(1_100f)
        assertThat(touches.map { it.tracks.single().millis }).containsExactly(2_010L, 900L).inOrder()
        assertThat(touches[0].tracks.single().points.size).isIn(40..62)
    }

    private fun tap(at: Long, x: Float, y: Float) {
        event(MotionEvent.ACTION_DOWN, at, x to y)
        event(MotionEvent.ACTION_UP, at + 60, x to y)
    }

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    @Test
    fun `two quick presses on a picture are one thing, and one alone comes a moment later`() {
        tap(1_000, 300f, 1_100f)
        assertThat(touches).isEmpty()
        tap(1_180, 306f, 1_104f)
        val t = touches.single()
        assertThat(t.kind).isEqualTo(TouchKind.TWICE)
        assertThat(t.tracks.map { it.startsAfter }).containsExactly(0L, 190L).inOrder()
        assertThat(t.millis).isEqualTo(240)
        tap(3_000, 300f, 1_100f)
        assertThat(touches).hasSize(1)
        pass(500)
        assertThat(touches.last().kind).isEqualTo(TouchKind.TAP)
        assertThat(touches).hasSize(2)
    }

    @Test
    fun `two presses in two places stay two, and a button waits for nothing`() {
        var gone = 0
        tap(1_000, 300f, 1_100f)
        glass.whenFree { gone++ }
        assertThat(gone).isEqualTo(0)
        tap(1_180, 300f, 1_500f)
        assertThat(touches.map { it.y }).containsExactly(1_100f)
        pass(500)
        assertThat(touches.map { it.y }).containsExactly(1_100f, 1_500f).inOrder()
        assertThat(touches.all { it.kind == TouchKind.TAP }).isTrue()
        assertThat(gone).isEqualTo(1)
        tap(5_000, 300f, 200f)
        tap(5_150, 300f, 200f)
        assertThat(touches).hasSize(4)
    }

    private fun second(action: Int) = action or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    @Test
    fun `two thumbs that type are presses one after the other, and two fingers at once stay one thing`() {
        for ((gap, kinds) in listOf(110L to listOf(TouchKind.TAP, TouchKind.TAP), 20L to listOf(TouchKind.PINCH))) {
            touches.clear()
            event(MotionEvent.ACTION_DOWN, 1_000, 100f to 200f)
            event(second(MotionEvent.ACTION_POINTER_DOWN), 1_000 + gap, 100f to 200f, 400f to 300f)
            // The first one goes up first.
            event(MotionEvent.ACTION_POINTER_UP, 1_150, 100f to 200f, 400f to 300f)
            val who = arrayOf(PointerProperties().apply { id = 1 })
            val where = arrayOf(PointerCoords().apply { x = 400f }.apply { y = 300f })
            glass.onTouchEvent(MotionEvent.obtain(1_000, 1_230, MotionEvent.ACTION_UP, 1, who, where, 0, 0, 1f, 1f, 3, 0, InputDevice.SOURCE_TOUCHSCREEN, 0))
            assertThat(touches.map { it.kind }).isEqualTo(kinds)
            if (kinds.size == 2) assertThat(touches.map { it.x to it.downAt }).containsExactly(100f to 1_000L, 400f to 1_110L).inOrder()
        }
    }

    @Test
    fun `whoever is done doesn't wait for a second press any more`() {
        tap(1_000, 300f, 1_100f)
        assertThat(touches).isEmpty()
        glass.hurry()
        assertThat(touches.single().kind).isEqualTo(TouchKind.TAP)
        pass(600)
        assertThat(touches).hasSize(1)
    }

    @Test
    fun `the glass doesn't go away under a finger`() {
        var gone = 0
        glass.whenFree { gone++ }
        assertThat(gone).isEqualTo(1)
        event(MotionEvent.ACTION_DOWN, 1_000, 100f to 200f)
        glass.whenFree { gone++ }
        assertThat(gone).isEqualTo(1)
        event(MotionEvent.ACTION_UP, 1_060, 100f to 200f)
        assertThat(touches).hasSize(1)
        assertThat(gone).isEqualTo(2)
    }

    @Test
    fun `whose finger was it`() {
        event(MotionEvent.ACTION_DOWN, 1_000, 100f to 200f, device = 3)
        event(MotionEvent.ACTION_UP, 1_050, 100f to 200f, device = 3)
        event(MotionEvent.ACTION_DOWN, 2_000, 100f to 200f, device = -1)
        event(MotionEvent.ACTION_UP, 2_050, 100f to 200f, device = -1)
        event(MotionEvent.ACTION_DOWN, 3_000, 100f to 200f, device = -1, flags = 0x800)
        event(MotionEvent.ACTION_UP, 3_050, 100f to 200f, device = -1, flags = 0x800)
        assertThat(touches.map { it.finger }).containsExactly(true, null, false).inOrder()
    }

    @Test
    fun `a swipe that the system takes is not a touch`() {
        event(MotionEvent.ACTION_DOWN, 1_000, 2f to 400f)
        event(MotionEvent.ACTION_CANCEL, 1_100, 60f to 400f)
        assertThat(touches).isEmpty()
        assertThat(taken).isEqualTo(1)
    }
}
