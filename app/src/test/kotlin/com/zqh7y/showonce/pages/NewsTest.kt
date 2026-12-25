package com.zqh7y.showonce.pages

import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.graphics.createBitmap
import com.google.common.truth.Truth.assertThat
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
import java.time.Duration

/** On a small phone with the biggest letters, what went wrong must not stand below the end of the screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "ru-w360dp-h640dp-mdpi", fontScale = 2f)
class NewsTest {
    private val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val activity = phone.get()

    /** A page that is still waiting for its next picture would leave the next test without one. */
    @After
    fun end() {
        phone.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    /** Time goes by, and picture after picture is drawn. A page only gets its measures when it is drawn. */
    private fun settle() = repeat(20) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        val v = activity.window.decorView
        v.draw(Canvas(createBitmap(v.width, v.height)))
    }

    private fun find(v: View, text: String): SemanticsNode? {
        if (v is RootForTest) find(v.semanticsOwner.rootSemanticsNode, text)?.let { return it }
        return (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it), text) } }
    }

    private fun find(n: SemanticsNode, text: String): SemanticsNode? =
        if (n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }) n else n.children.firstNotNullOfOrNull { find(it, text) }

    @Test
    fun `a file that couldn't be saved is told where everybody sees it`() {
        var state by mutableStateOf(Saving.ASKS)
        activity.setContent { Paper(Ink.LIGHT) { SavePage(12, 8, state, save = {}, back = {}) } }
        settle()
        state = Saving.FAILED
        settle()
        val said = checkNotNull(find(activity.window.decorView, activity.getString(R.string.save_failed)))
        assertThat(said.size.height).isGreaterThan(0)
        assertThat(said.boundsInWindow.height).isAtLeast(said.size.height - 1f)
    }
}
