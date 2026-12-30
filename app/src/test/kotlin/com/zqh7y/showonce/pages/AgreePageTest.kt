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
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The page before the permission says what Android asks next, and never at the cost of its own text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "en-w360dp-h740dp-mdpi")
class AgreePageTest {
    private val phone by lazy { Robolectric.buildActivity(ComponentActivity::class.java).setup() }
    private val finger by lazy { Finger(phone.get()) }
    private var agreed = 0
    private var left = 0

    @After
    fun end() {
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun say(id: Int, vararg what: Any) = phone.get().getString(id, *what)

    private fun next() = say(R.string.agree_next, say(R.string.app_name))

    private fun page(asks: Boolean) {
        phone.get().setContent { Paper(Ink.LIGHT) { AgreePage(if (asks) ({ agreed++ }) else null) { left++ } } }
        finger.pass()
    }

    @Test
    fun `it says what comes next, and yes stays yes`() {
        page(asks = true)
        assertThat(finger.sees(next())).isTrue()
        finger.press(say(R.string.agree))
        assertThat(agreed).isEqualTo(1)
        assertThat(left).isEqualTo(0)
    }

    @Test
    fun `with big letters the hint is still there and so are both answers`() {
        RuntimeEnvironment.setFontScale(2f)
        page(asks = true)
        assertThat(finger.readAll()).contains(next())
        finger.press(say(R.string.not_now))
        finger.press(say(R.string.agree))
        assertThat(left).isEqualTo(1)
        assertThat(agreed).isEqualTo(1)
    }

    @Test
    fun `who only reads it again is not told to press anything`() {
        page(asks = false)
        assertThat(finger.readAll()).doesNotContain(next())
        finger.press(say(R.string.page_back))
        assertThat(left).isEqualTo(1)
    }
}
