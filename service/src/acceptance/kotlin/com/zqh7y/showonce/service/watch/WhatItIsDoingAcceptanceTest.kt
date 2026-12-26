package com.zqh7y.showonce.service.watch

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.model.screen
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.Body
import com.zqh7y.showonce.service.Buzz
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.service.Phone
import com.zqh7y.showonce.service.ServiceSettings
import com.zqh7y.showonce.service.TestClock
import com.zqh7y.showonce.service.TestService
import com.zqh7y.showonce.service.Worker
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.over.Paper
import com.zqh7y.showonce.service.over.bubbles
import com.zqh7y.showonce.service.over.button
import com.zqh7y.showonce.service.over.placeOf
import com.zqh7y.showonce.service.over.said
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.read.AppKinds
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.words.StepWords
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Nothing is told by colour alone. Whoever paused a show must be able to read that it is paused: "The frame is
 * gone; the bar says Paused". The bubble took the place of that bar and of the dot, the promise is the same.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-w360dp-h640dp-xhdpi")
class WhatItIsDoingAcceptanceTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Clock by TestClock() {
        override fun running() = SystemClock.uptimeMillis()
    }
    private val worker = Worker(main) { e -> main.post { throw e } }
    private val overlays = Overlays(service, Paper(service, Ink.LIGHT))
    private val body = Body(
        main, worker, clock, Phone(service), AppKinds(service.packageManager), ::read, Press(service, main, clock, { true }, { emptySet() }, {}), overlays,
        StepWords(service), Buzz(service, false), ServiceSettings(), {},
    )

    @After
    fun tidy() = worker.quit()

    @Suppress("DEPRECATION")
    private fun read(): Snapshot {
        val s = screen("com.chat", title = "Chats", width = 720, height = 1280) { button("Send", id = "send") }
        val live = s.nodes.map { n -> AccessibilityNodeInfo.obtain().apply { setBoundsInScreen(Rect(n.box.left, n.box.top, n.box.right, n.box.bottom)) } }
        val at = clock.running()
        return Snapshot(s, live, at, at, hides = false, late = false, split = false)
    }

    private fun pass(millis: Long) = repeat((millis / 10).toInt()) {
        val done = AtomicBoolean()
        worker.now { done.set(true) }
        while (!done.get()) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(0, 100_000)
        }
        shadowOf(Looper.getMainLooper()).idle()
        ShadowSystemClock.advanceBy(Duration.ofMillis(10))
    }

    private fun words() = overlays.views.toList().flatMap { it.said() }

    private fun press(word: String) = checkNotNull(overlays.bubbles.single().button(word)) { "$word isn't there" }.performClick()

    private fun started() {
        Show(body, ShowRequest("salt", fromHome = false)) {}.start()
        pass(3_000)
    }

    @Test
    fun `after pause the screen says that it is paused`() {
        started()
        val bubble = overlays.bubbles.single()
        press("Pause")
        pass(500)
        assertThat(overlays.bubbles).containsExactly(bubble)
        assertWithMessage("the words on the screen while the show is paused").that(words().joinToString(" ")).contains("Paused")
        assertThat(bubble.button("Go on")).isNotNull()
    }

    /** Whoever is called away and comes back sees a pause that began long ago. Another colour alone doesn't tell him. */
    @Test
    @Config(sdk = [28, 36])
    fun `the screen says that it is paused as long as it is paused`() {
        started()
        press("Pause")
        pass(10_000)
        assertWithMessage("the words on the screen ten seconds later").that(words().joinToString(" ")).contains("Paused")
    }

    /**
     * Only on Android 9: on newer ones the watcher waits until its window was really drawn, and this made-up phone tells that
     * for the first window only.
     */
    @Test
    @Config(sdk = [28])
    fun `after Go on nothing says any more that it is paused`() {
        started()
        press("Pause")
        pass(10_000)
        assertThat(words().joinToString(" ")).contains("Paused")
        press("Go on")
        pass(3_000)
        assertThat(words().joinToString(" ")).doesNotContain("Paused")
        assertWithMessage("it watches again").that(overlays.bubbles.single().button("Pause")).isNotNull()
    }

    /** Blue is the colour of "I press now". In a show the phone presses nothing, also while it asks. */
    @Test
    fun `nothing on the bubble has the colour of work while somebody shows`() {
        started()
        val blue = setOf(Ink.WORKS_NIGHT, Ink.LIGHT.works)
        assertWithMessage("while it watches").that(colours().intersect(blue)).isEmpty()
        press("More choices")
        pass(1_000)
        assertWithMessage("in the question of a show").that(colours().intersect(blue)).isEmpty()
    }

    private fun colours(): Set<Int> {
        val b = overlays.bubbles.single()
        overlays.placeOf(b)
        b.layout(0, 0, b.measuredWidth, b.measuredHeight)
        val picture = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        b.draw(Canvas(picture))
        val dots = IntArray(b.width * b.height).also { picture.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        check(Ink.NIGHT in dots) { "Nothing was drawn" }
        return dots.toSet()
    }
}
