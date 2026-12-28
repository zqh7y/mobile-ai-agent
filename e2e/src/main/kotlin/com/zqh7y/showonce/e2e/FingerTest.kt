package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.Sign
import org.junit.After
import org.junit.Test

/** The tiny window that notices every finger, wherever it comes down. */
class FingerTest {
    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    @Test
    fun everyFingerIsNoticed() {
        Gym.open("go_online")
        val page = Gym.quietPage()
        val box = checkNotNull(page["shift.go"]).box
        OurApp.show()
        println("our windows were drawn after ${drawn()} ms")
        val began = SystemClock.elapsedRealtime()
        val n = Phone.args.getString("n", "12").toInt()
        val report = StringBuilder()
        var heard = 0
        repeat(n) { i ->
            val at = SystemClock.elapsedRealtime()
            Phone.tap(box.centerX(), box.centerY())
            val ok = Phone.until(4_000) { synchronized(OurApp.signs) { OurApp.signs.any { it is Sign.Down && it.at >= at - 50 } } }
            if (ok) heard++
            report.append("$i after ${at - began} ms: ${if (ok) "heard" else "missed"}\n")
            SystemClock.sleep(700)
        }
        println(report)
        assertWithMessage("$report${OurApp.signsInWords()}").that(heard).isEqualTo(n)
    }

    /**
     * Without a graphics chip the first drawing takes seconds, and Android ends an app that keeps a finger waiting for five. That says
     * nothing about hearing fingers, so it is measured by itself.
     */
    private fun drawn(): Long {
        val from = SystemClock.elapsedRealtime()
        Phone.until(60_000) {
            val asked = SystemClock.elapsedRealtime()
            OurApp.onMain { }
            SystemClock.elapsedRealtime() - asked < 100
        }
        return SystemClock.elapsedRealtime() - from
    }
}
