package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.ShowEnd
import org.junit.After
import org.junit.Test

/** The first show of most people: it begins on the home screen, and the app that is opened wasn't running yet. */
class ColdTest {
    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    @Test
    fun theFirstPressInAnAppThatWasClosed() {
        val failed = ArrayList<String>()
        for (pause in Phone.args.getString("pauses", "0,3000,20000").split(",").map(String::toLong)) {
            for (kit in Phone.args.getString("kits", "views,compose").split(",")) {
                // First home, then the end: whoever ends the app in front makes Android bring the home screen by itself.
                Phone.home()
                Phone.shell("am force-stop com.zqh7y.showonce.gym")
                OurApp.show(fromHome = true)
                Gym.open("go_online", kit, seed = 7)
                val t = checkNotNull(Gym.quietPage()["shift.go"])
                SystemClock.sleep(pause)
                Phone.tap(t.box.centerX(), t.box.centerY())
                Phone.until(10_000) { Gym.truth().any { it.id == "shift.go" } }
                OurApp.seenAfter(SystemClock.elapsedRealtime())
                val task = runCatching { OurApp.done(ends = setOf(ShowEnd.DONE, ShowEnd.END_LOST)) }.getOrElse {
                    if (OurApp.ASKS !in it.message.orEmpty()) throw it
                    println("$kit after $pause ms: ${it.message}")
                    // Without an answer no other show can start.
                    runCatching { OurApp.answerOther() }
                    null
                } ?: continue
                val names = task.steps.map { Sentences.of(it).x }
                val told = OurApp.ordered { it is Order.Missed || it is Order.Which }
                println("$kit after $pause ms: ${OurApp.words(task)}, asked for it: $told")
                // A press that was missed is only fine when the user hears of it.
                if (names != listOf("Gym", "Go online") && !(told && names == listOf("Gym"))) failed += "$kit after $pause ms: $names"
            }
        }
        assertWithMessage("shows that went wrong").that(failed).isEmpty()
    }
}
