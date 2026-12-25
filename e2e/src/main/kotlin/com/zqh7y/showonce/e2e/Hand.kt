package com.zqh7y.showonce.e2e

import android.os.SystemClock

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
        val t = reach(id)
        val x = t.box.centerX()
        val y = t.box.centerY()
        val orders = Rerun.orderCount
        Phone.tap(x, y)
        val isField = '=' in what
        if (!isField) {
            check(Phone.until(15_000) { Gym.truth().any { it.kind == "press" && it.id == id } }) { "the gym didn't notice the finger on $id" }
        } else {
            // The keyboard comes and moves the page.
            SystemClock.sleep(1_500)
            Phone.shell("input text ${what.substringAfter('=').replace(" ", "%s")}")
            check(Phone.until(15_000) { Gym.truth().any { it.kind == "type" && it.id == id } }) { "nothing was written into $id" }
        }
        if (Rerun.isShown) {
            Rerun.seenAfter(SystemClock.elapsedRealtime())
            Rerun.answer(orders, x, y)
        }
        return if (what == TARGET) id else what
    }

    private fun reachTarget(): String = checkNotNull(Gym.page().target) { "there is nothing to do on this page" }

    /** Waits, closes what is in the way and scrolls, like a careful person. */
    fun reach(id: String): Gym.Thing {
        val end = SystemClock.uptimeMillis() + 60_000
        var tries = 0
        while (SystemClock.uptimeMillis() < end) {
            val page = Gym.quietPage()
            page[id]?.takeIf { it.enabled }?.let { return it }
            val popup = page["popup.no"]
            if (popup != null) {
                Phone.tap(popup.box.centerX(), popup.box.centerY())
            } else if (page.things.isNotEmpty() && ++tries > 2) {
                val x = Phone.size.x / 3
                Phone.swipe(x, Phone.size.y * 3 / 4, x, Phone.size.y / 3, 500)
            }
            SystemClock.sleep(700)
        }
        error("$id doesn't come")
    }
}
