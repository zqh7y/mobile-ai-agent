package com.zqh7y.showonce.gym

import android.graphics.Bitmap
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws every screen into `build/pictures`, so that people can look at them. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class PictureTest(private val kit: Kit) {
    @Test
    fun `every screen draws something`() {
        val phone = Phone.start()
        for (screen in GymScreen.names) {
            phone.show(GymRequest(screen, kit, seed = 2))
            if (screen == "slow") phone.later(2_000)
            phone.look { picture ->
                save(picture, screen)
                assertWithMessage("colours of $screen").that(picture.colours()).isAtLeast(4)
            }
        }
        phone.close()
    }

    private fun save(picture: Bitmap, screen: String) {
        val file = File("build/pictures/${kit.key}/$screen.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun Bitmap.colours(): Int {
        val seen = mutableSetOf<Int>()
        for (y in 0 until height step 5) for (x in 0 until width step 5) seen += getPixel(x, y)
        return seen.size
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun kits(): List<Array<Any>> = listOf(arrayOf(Kit.VIEWS), arrayOf(Kit.COMPOSE), arrayOf(Kit.CANVAS))
    }
}
