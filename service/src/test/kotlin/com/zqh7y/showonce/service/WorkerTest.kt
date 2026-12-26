package com.zqh7y.showonce.service

import android.os.Handler
import android.os.Looper
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class WorkerTest {
    /** Whoever is switched off in the middle of a show has only this moment to hand over what was shown. */
    @Test
    fun `what has to be done now is still done after quit`() {
        val worker = Worker(Handler(Looper.getMainLooper())) { throw it }
        val busy = CountDownLatch(1)
        val done = CountDownLatch(1)
        worker.now { busy.await(5, TimeUnit.SECONDS) }
        worker.now { done.countDown() }
        worker.quit()
        busy.countDown()
        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue()
    }
}
