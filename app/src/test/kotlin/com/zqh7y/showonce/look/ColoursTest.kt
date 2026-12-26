package com.zqh7y.showonce.look

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.R
import com.zqh7y.showonce.pen.Ink
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Android draws the first moment of the app and the icon itself, from its own list of colours. It has to be the same page. */
@RunWith(RobolectricTestRunner::class)
class ColoursTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    @Config(qualifiers = "notnight")
    fun `the first moment has the colours of the light page`() = same(Ink.LIGHT)

    @Test
    @Config(qualifiers = "night")
    fun `the first moment has the colours of the dark page`() = same(Ink.DARK)

    private fun same(ink: Ink) {
        val android = listOf(R.color.page, R.color.ink, R.color.slime, R.color.on_slime, R.color.lid).map(context::getColor)
        assertThat(android).containsExactly(ink.page, ink.ink, ink.slime, ink.onSlime, Ink.mix(ink.slime, ink.onSlime, 0.2f)).inOrder()
    }
}
