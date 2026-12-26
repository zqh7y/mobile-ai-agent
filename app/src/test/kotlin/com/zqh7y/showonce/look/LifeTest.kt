package com.zqh7y.showonce.look

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.Finger
import com.zqh7y.showonce.pen.Ink
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** What moves by itself must also rest, or it costs battery. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36])
class LifeTest {
    private val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val finger = Finger(phone.get())
    private lateinit var life: Life

    @After
    fun end() {
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun page() {
        phone.get().setContent {
            Paper(Ink.LIGHT) {
                life = LocalLife.current
                Circled("Here") {}
            }
        }
        finger.pass()
    }

    @Test
    fun `after a while without a touch everything rests, and a touch wakes it`() {
        page()
        assertThat(life.moves).isTrue()
        finger.pass(15_000)
        finger.press("Here")
        finger.pass(15_000)
        assertThat(life.moves).isTrue()
        finger.pass(30_000)
        assertThat(life.moves).isFalse()
        finger.press("Here")
        assertThat(life.moves).isTrue()
    }

    @Test
    fun `behind another app everything rests at once`() {
        page()
        phone.pause()
        assertThat(life.moves).isFalse()
        phone.resume()
        assertThat(life.moves).isTrue()
    }
}
