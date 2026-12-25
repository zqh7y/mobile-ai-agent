package com.zqh7y.showonce.gym

import android.view.View
import com.google.common.truth.Truth.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowLooper
import java.time.Duration

/** The page that is there for what lies on top of it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
internal class VideoTest {
    private val page = Robolectric.buildActivity(VideoActivity::class.java).setup()

    private fun view(id: Int): View = page.get().findViewById(id)

    private fun log(kind: String) = ShadowLog.getLogsForTag("GYM").map { JSONObject(it.msg) }.filter { it.getString("e") == kind }

    private fun lasts(millis: Long) = shadowOf(page.get().mainLooper).idleFor(Duration.ofMillis(millis))

    @Test
    fun `the film can be made big and small again`() {
        view(R.id.video_whole).performClick()
        ShadowLooper.idleMainLooper()
        assertThat(view(R.id.video_whole).isShown).isFalse()
        assertThat(view(R.id.video_film).height).isEqualTo(page.get().window.decorView.height)

        @Suppress("DEPRECATION")
        page.get().onBackPressed()
        ShadowLooper.idleMainLooper()
        assertThat(view(R.id.video_whole).isShown).isTrue()
        assertThat(page.get().isFinishing).isFalse()
        assertThat(log("open").map { it.getString("page") }).containsExactly("small", "whole", "small").inOrder()
        assertThat(log("press").map { it.getString("id") }).containsExactly("video.whole")
    }

    @Test
    fun `it plays until somebody presses it, and tells so`() {
        lasts(2_100)
        val before = log("plays").size
        assertThat(before).isAtLeast(1)
        view(R.id.video_film).performClick()
        lasts(3_000)
        assertThat(log("plays")).hasSize(before)
        view(R.id.video_film).performClick()
        lasts(1_100)
        assertThat(log("plays").size).isGreaterThan(before)
    }
}
