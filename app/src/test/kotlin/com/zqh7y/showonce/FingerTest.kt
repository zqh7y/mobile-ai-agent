package com.zqh7y.showonce

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowPausedLooper
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class FingerTest {
    private var word by mutableStateOf("")

    private fun page() = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { it.get().setContent { BasicText(word) } }

    @Test
    fun `a page hears of a change, whatever an earlier test left on its way`() {
        page().let { first ->
            Finger(first.get()).pass()
            word = "on its way"
            Snapshot.sendApplyNotifications()
        }
        // This is what happens between two tests.
        ShadowPausedLooper.resetLoopers()
        val phone = page()
        val finger = Finger(phone.get())
        finger.pass()
        word = "after"
        finger.pass()
        assertThat(finger.texts).containsExactly("after")
        phone.close()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }
}
