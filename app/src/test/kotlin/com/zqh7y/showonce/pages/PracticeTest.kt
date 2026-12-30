package com.zqh7y.showonce.pages

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.Finger
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.pen.Ink
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/** The practice, from the first dot to the end. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "en-w411dp-h891dp-mdpi")
class PracticeTest {
    private val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val finger = Finger(phone.get())
    private val done = ArrayList<String>()

    @After
    fun end() {
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun say(id: Int, vararg what: Any) = phone.get().getString(id, *what)

    @Test
    fun `three dots are pressed, the app presses them again, and it can be done once more`() {
        phone.get().setContent { Paper(Ink.LIGHT) { PracticePage(real = { done += "real" }, done = { done += "done" }) } }
        finger.pass()
        for (i in listOf(2, 1, 3)) finger.press(say(R.string.page_dot, i))
        finger.waitsFor(say(R.string.practice_watch))
        assertThat(done).isEmpty()
        finger.waitsFor(say(R.string.practice_done))
        assertThat(done).containsExactly("done")
        finger.press(say(R.string.again))
        finger.waitsFor(say(R.string.practice_ask))
        assertThat(finger.sees(say(R.string.page_dot, 1))).isTrue()
    }

    /** With a phone on its side the dots are close to each other. Then the finger is felt less far around them. */
    @Test
    @Config(sdk = [36], qualifiers = "en-w640dp-h360dp-land-mdpi")
    fun `no dot takes the finger of the next one`() {
        phone.get().setContent { Paper(Ink.LIGHT) { PracticePage(real = {}) } }
        finger.pass()
        val dots = (1..3).map { finger.place(say(R.string.page_dot, it)) }
        for ((i, a) in dots.withIndex()) for (b in dots.drop(i + 1)) assertThat(a.overlaps(b)).isFalse()
        for (d in dots) assertThat(d.width).isAtLeast(48f)
    }
}
