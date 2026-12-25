package com.zqh7y.showonce.service.watch

import android.app.KeyguardManager
import android.media.AudioManager
import android.os.PowerManager
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.service.Events
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A show that ends by itself. What was shown until then isn't lost, and nothing stays on the screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h640dp-xhdpi")
class ShowEndsTest {
    private val stage = ShowStage("Next", "More", "Send")

    @After
    fun tidy() = stage.worker.quit()

    private fun assertEnded(why: ShowEnd, vararg steps: String) {
        assertThat(stage.result?.end).isEqualTo(why)
        assertThat(stage.steps).containsExactly(ShowStage.APP, *steps).inOrder()
        assertWithMessage("windows that are left").that(stage.overlays.count).isEqualTo(0)
        assertThat(stage.listens.last()).isEqualTo(Events.NONE)
        // And it stays over.
        val heard = stage.heard.size
        stage.pass(3_000)
        assertThat(stage.heard).hasSize(heard)
        assertThat(stage.overlays.count).isEqualTo(0)
    }

    @Test
    fun `a call ends it, as soon as it rings`() {
        for (mode in listOf(AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION)) {
            val s = ShowStage("Next", "More")
            s.press()
            assertThat(s.result).isNull()
            val audio = s.service.getSystemService(AudioManager::class.java)
            audio.mode = mode
            s.pass(2_500)
            assertThat(s.result?.end).isEqualTo(ShowEnd.CALL)
            assertThat(s.steps).containsExactly(ShowStage.APP, "Next").inOrder()
            assertThat(s.overlays.count).isEqualTo(0)
            audio.mode = AudioManager.MODE_NORMAL
            s.worker.quit()
        }
    }

    @Test
    fun `a locked phone ends it`() {
        stage.press()
        stage.press()
        shadowOf(stage.service.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        stage.pass(2_500)
        assertEnded(ShowEnd.LOCKED, "Next", "More")
    }

    @Test
    fun `a dark screen ends it, also without a lock`() {
        stage.press()
        shadowOf(stage.service.getSystemService(PowerManager::class.java)).turnScreenOn(false)
        stage.pass(2_500)
        assertEnded(ShowEnd.LOCKED, "Next")
    }

    @Test
    fun `ten minutes without a touch end it, and every touch gives it ten more`() {
        stage.press()
        stage.pass(MINUTE * 9, step = 500)
        assertThat(stage.result).isNull()
        stage.press()
        stage.pass(MINUTE * 9 + MINUTE / 2, step = 500)
        assertThat(stage.result).isNull()
        stage.pass(MINUTE, step = 500)
        assertEnded(ShowEnd.QUIET, "Next", "More")
    }

    @Test
    fun `whoever pauses and forgets it finds his steps ten minutes later`() {
        stage.press()
        stage.pass(MINUTE * 8, step = 500)
        stage.choose("Pause")
        // They begin with the pause, not with the last touch.
        stage.pass(MINUTE * 9, step = 500)
        assertThat(stage.result).isNull()
        stage.pass(MINUTE * 2, step = 500)
        assertEnded(ShowEnd.QUIET, "Next")
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
