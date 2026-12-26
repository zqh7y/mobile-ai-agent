package com.zqh7y.showonce.e2e

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.test.runner.AndroidJUnitRunner
import com.zqh7y.showonce.service.Link
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Switches the service off before the app is killed at the end. Otherwise Android thinks that the service crashed, and
 * doesn't start it again before the app is installed anew.
 */
class Runner : AndroidJUnitRunner() {
    override fun onStart() {
        thread(isDaemon = true, name = "standstill", block = ::watch)
        super.onStart()
    }

    /** Android ends an app that doesn't answer a finger for five seconds, and keeps the reason for itself. So it is written down here. */
    private fun watch() {
        val main = Handler(Looper.getMainLooper())
        while (true) {
            val answered = CountDownLatch(1)
            val began = SystemClock.uptimeMillis()
            main.post { answered.countDown() }
            while (!answered.await(LONG, TimeUnit.MILLISECONDS)) {
                val where = Thread.getAllStackTraces().filter { (_, lines) -> lines.isNotEmpty() }.entries.sortedBy { it.key.name != "main" }
                    .joinToString("\n\n") { (t, lines) -> "${t.name} ${t.state}\n" + lines.take(LINES).joinToString("\n") { "  $it" } }
                File(Phone.results, "standstill.txt").appendText("==== ${SystemClock.uptimeMillis() - began} ms at $began\n$where\n\n")
            }
            SystemClock.sleep(PAUSE)
        }
    }

    override fun finish(resultCode: Int, results: Bundle?) {
        // The way through the shell is sometimes closed already.
        runOnMainSync { Link.service.value?.disableSelf() }
        Phone.until(10_000) { Link.service.value == null }
        super.finish(resultCode, results)
    }

    private companion object {
        const val LONG = 1_500L
        const val PAUSE = 200L
        const val LINES = 30
    }
}
