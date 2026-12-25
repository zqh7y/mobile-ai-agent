package com.zqh7y.showonce.service.watch

import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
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
import com.zqh7y.showonce.service.over.DotView
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.over.Paper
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
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Nothing is told by colour alone. Whoever paused a show must be able to read that it is paused: "The frame is
 * gone; the bar says Paused".
 */
@RunWith(RobolectricTestRunner::class)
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

    private fun words(v: View): List<TextView> = when (v) {
        is TextView -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { words(v.getChildAt(it)) }
        else -> emptyList()
    }

    private fun onScreen(): List<TextView> = overlays.views.toList().flatMap(::words)

    @Test
    fun `after pause the screen says that it is paused`() {
        val show = Show(body, ShowRequest("salt", fromHome = false)) {}
        show.start()
        pass(3_000)
        val dot = overlays.views.filterIsInstance<DotView>().single()
        dot.performClick()
        pass(100)
        onScreen().single { it.text.toString() == "Pause" }.performClick()
        pass(500)
        assertThat(overlays.views).contains(dot)
        assertWithMessage("the words on the screen while the show is paused").that(onScreen().joinToString(" ") { it.text }).contains("Paused")
    }
}
