package com.zqh7y.showonce.service.watch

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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class GlassTest {
    private val clock = TestClock()
    private val touches = ArrayList<Touch>()
    private var taken = 0
    private val glass = Glass(ApplicationProvider.getApplicationContext(), clock, {}, { touches += it }, { taken++ })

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
