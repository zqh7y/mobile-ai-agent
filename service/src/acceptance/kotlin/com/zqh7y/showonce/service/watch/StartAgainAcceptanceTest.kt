package com.zqh7y.showonce.service.watch

import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Start again" is a promise that nothing of the first try is kept: no step, and no word of it on the screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h640dp-xhdpi")
class StartAgainAcceptanceTest {
    private val stage = ShowStage("Secret", "More", "Last")

    @After
    fun tidy() = stage.worker.quit()

    @Test
    fun `nothing of the first try is left, also when its last step was just undone`() {
        stage.press()
        stage.press()
        stage.choose("Undo the last step")
        assertThat(stage.said.joinToString(" ")).contains("More")
        stage.again()
        repeat(40) {
            stage.pass(200)
            assertThat(stage.said.filter { "Secret" in it || "More" in it }).isEmpty()
        }
        assertThat(stage.count).isEqualTo(1)
        // Also not a second time, and not after a pause.
        stage.press()
        stage.choose("Pause")
        stage.choose("Go on")
        stage.pass(3_000)
        stage.again()
        stage.pass(3_000)
        assertThat(stage.count).isEqualTo(1)
        stage.choose("Done")
        assertThat(stage.steps).containsExactly(ShowStage.APP)
        assertThat(stage.overlays.views).isEmpty()
    }
}
