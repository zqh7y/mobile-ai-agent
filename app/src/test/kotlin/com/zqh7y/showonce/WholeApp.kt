package com.zqh7y.showonce

import android.os.SystemClock
import com.zqh7y.showonce.billing.FakeCounter
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.service.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

/** The finished app with all its pages. Only the key, the shop and the clock are ours. */
class WholeApp : App() {
    val counter = FakeCounter()

    override fun make(): AppGraph = AppGraph(this, Store(this, MemorySafe()), clock = Nine).also { it.shop.counter = counter }

    /** The app is started at nine in the morning. Afterwards time goes by as on the phone that Robolectric plays. */
    object Nine : Clock {
        val BEGIN: ZonedDateTime = ZonedDateTime.of(2026, 12, 25, 9, 0, 0, 0, ZoneId.of("Europe/Berlin"))

        override fun running(): Long = SystemClock.elapsedRealtime()
        override fun ofEvent(eventTime: Long): Long = eventTime
        override fun wall(): Long = here().toInstant().toEpochMilli()
        override fun boot(): Int = 1
        override fun here(): ZonedDateTime = BEGIN.plus(Duration.ofMillis(running()))
    }
}
