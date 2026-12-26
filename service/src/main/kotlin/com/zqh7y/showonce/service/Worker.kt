package com.zqh7y.showonce.service

import android.os.Handler
import android.os.HandlerThread
import android.os.Message
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * One thread for reading, thinking and pressing. The main thread only draws and takes touches, so Stop always works at
 * once, even when another app is stuck.
 */
class Worker(private val main: Handler, private val broken: (RuntimeException) -> Unit) {
    private val thread = HandlerThread("show-once work").apply { start() }
    private val handler = Handler(thread.looper)

    fun now(block: () -> Unit) {
        handler.post { safely(block) }
    }

    /** Does something later. Something planned before under the same [name] is forgotten. */
    fun later(millis: Long, name: String, block: () -> Unit) {
        forget(name)
        val m = Message.obtain(handler) { safely(block) }
        m.obj = name
        handler.sendMessageDelayed(m, millis)
    }

    fun forget(name: String) = handler.removeCallbacksAndMessages(name)

    /** Forgets everything that was planned. */
    fun forgetAll() = handler.removeCallbacksAndMessages(null)

    /** Does something on the main thread and waits for it, at most a moment. */
    fun onMain(block: () -> Unit) {
        val done = CountDownLatch(1)
        main.post {
            try {
                block()
            } finally {
                done.countDown()
            }
        }
        done.await(MAIN_WAIT, TimeUnit.MILLISECONDS)
    }

    /** What was only planned for later is forgotten. What has to be done now is still done: a show that is cut off hands over its steps. */
    fun quit() {
        thread.quitSafely()
    }

    private fun safely(block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            broken(e)
        }
    }

    private companion object {
        const val MAIN_WAIT = 1_000L
    }
}
