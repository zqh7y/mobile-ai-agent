package com.zqh7y.showonce.talk

import android.app.Application
import android.view.accessibility.AccessibilityManager
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.service.Aloud
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Whoever hears the screen, or reads it in big letters, gets more time. For everybody else nothing changes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36])
class AloudTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val aloud = Aloud(app)

    @Test
    fun `undo and the sentence before the settings stay longer`() {
        assertThat(Talk.undoTime(aloud)).isEqualTo(10_000)
        assertThat(Hands.readMillis(aloud, 1.3f)).isEqualTo(2_000)
        assertThat(Hands.readMillis(aloud, 1.5f)).isEqualTo(6_000)
        shadowOf(app.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        assertThat(aloud.isOn).isTrue()
        assertThat(Talk.undoTime(aloud)).isEqualTo(30_000)
        assertThat(Hands.readMillis(aloud, 1f)).isEqualTo(6_000)
    }
}
