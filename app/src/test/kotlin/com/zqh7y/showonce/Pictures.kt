package com.zqh7y.showonce

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.pen.Ink
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The ways people see a page: light and dark, English and Russian, normal letters and twice as big ones.
 * Four pictures are enough to have every two of them together once.
 */
data class Seen(val lang: String, val dark: Boolean, val big: Boolean) {
    override fun toString(): String = listOfNotNull(lang, if (dark) "dark" else "light", if (big) "200" else null).joinToString("-")
}

/**
 * Takes a picture of every state of a page and compares it with the one in `src/test/pictures`. A change that was wanted:
 * `./gradlew :app:recordRoborazziDebug`, then look at the pictures.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi")
abstract class Pictures(private val seen: Seen) {
    @Before
    fun phone() {
        // Big letters are mostly used on small phones.
        RuntimeEnvironment.setQualifiers("+${seen.lang}" + if (seen.big) "-w360dp-h740dp" else "")
        RuntimeEnvironment.setFontScale(if (seen.big) 2f else 1f)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    protected fun picture(name: String, content: @Composable () -> Unit) {
        val options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.002f))
        captureRoboImage("src/test/pictures/$name.$seen.png", options) { Paper(if (seen.dark) Ink.DARK else Ink.LIGHT, still = true) { content() } }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun all(): List<Seen> = listOf(
            Seen("en", dark = false, big = false),
            Seen("ru", dark = true, big = false),
            Seen("en", dark = true, big = true),
            Seen("ru", dark = false, big = true),
        )
    }
}
