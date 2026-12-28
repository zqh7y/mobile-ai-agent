package com.zqh7y.showonce.e2e

import android.graphics.Rect
import android.os.SystemClock
import java.io.File

/** The hand of somebody who knows the practice app: finds a button, presses it, and answers when we ask what it was. */
object Hand {
    /** Whatever a tester would press on this page. */
    const val TARGET = "target"

    /**
     * Presses the thing with this secret id, or [TARGET]. "=" writes something into a field.
     * @return what was really pressed.
     */
    fun press(what: String): String {
        val id = if (what == TARGET) reachTarget() else what.substringBefore('=')
        val (x, y) = free(id)
        val orders = OurApp.orderCount
        Phone.tap(x, y)
        val isField = '=' in what
        if (!isField) {
            if (!Phone.until(15_000) { Gym.truth().any { it.kind == "press" && it.id == id } }) {
                Phone.picture("no-finger-$id")
                File(Phone.results, "no-finger-$id.txt").writeText("$x, $y\n${Phone.shell("dumpsys input")}\n${Phone.shell("logcat -d -t 400")}")
                error("the gym didn't notice the finger on $id")
            }
        } else {
            // The keyboard comes and moves the page. Nobody types before he sees it.
            Phone.until(15_000) { Phone.keyboardTop < Phone.size.y }
            SystemClock.sleep(1_500)
            Phone.shell("input text ${what.substringAfter('=').replace(" ", "%s")}")
            check(Phone.until(15_000) { Gym.truth().any { it.kind == "type" && it.id == id } }) { "nothing was written into $id" }
        }
        if (OurApp.isShown) {
            OurApp.seenAfter(SystemClock.elapsedRealtime())
            OurApp.answer(orders, x, y)
        }
        return if (what == TARGET) id else what
    }

    /**
     * The middle of it. The app has to take its own windows away from there, and it gets as long for that as somebody needs
     * to aim. When it doesn't, nobody could press it, and that is what the test says then.
     */
    private fun free(id: String): Pair<Int, Int> {
        var at = reach(id).box
        var ours = above(at)
        val end = SystemClock.uptimeMillis() + AIMS
        while (ours != null && SystemClock.uptimeMillis() < end) {
            SystemClock.sleep(200)
            at = reach(id).box
            ours = above(at)
        }
        check(ours == null) { "our own $ours lies on $id at ${at.toShortString()}" }
        return at.centerX() to at.centerY()
    }

    private fun above(box: Rect) = Ours.windows().firstOrNull { it.kind in SOLID && it.box.contains(box.centerX(), box.centerY()) }

    private fun reachTarget(): String = checkNotNull(Gym.page().target) { "there is nothing to do on this page" }

    /** Waits, closes what is in the way and scrolls, like a careful person. */
    fun reach(id: String): Gym.Thing {
        val end = SystemClock.uptimeMillis() + 60_000
        var tries = 0
        while (SystemClock.uptimeMillis() < end) {
            val page = Gym.quietPage()
            // A short message at the bottom covers the button. It goes away by itself.
            val message = page[MESSAGE_CLOSES]?.box
            page[id]?.takeIf {
                it.enabled && (id == MESSAGE_CLOSES || message == null || it.box.centerY() !in message.top..message.bottom)
            }?.let { return it }
            val popup = page["popup.no"]
            if (id != MESSAGE_CLOSES && message != null) {
                // Nobody swipes at a message that is about to go away.
                tries = 0
            } else if (popup != null) {
                Phone.tap(popup.box.centerX(), popup.box.centerY())
            } else if (page.things.isNotEmpty() && ++tries > 2) {
                // On a small phone most of the screen is keyboard, and a finger on the keys moves no page.
                val x = Phone.size.x / 3
                val low = minOf(Phone.size.y * 3 / 4, Phone.keyboardTop - Phone.size.y / 16)
                Phone.swipe(x, low, x, minOf(Phone.size.y / 3, low * 2 / 5), 500)
            }
            SystemClock.sleep(700)
        }
        error("$id doesn't come")
    }

    private const val AIMS = 4_000L

    /** The button in the short message of the note page. */
    private const val MESSAGE_CLOSES = "snackbar.ok"

    /** Our windows that a finger doesn't go through. */
    private val SOLID = setOf("BubbleView")
}
