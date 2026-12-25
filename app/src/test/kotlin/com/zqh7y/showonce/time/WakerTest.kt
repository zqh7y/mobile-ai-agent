package com.zqh7y.showonce.time

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.WholeAppTest
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import org.junit.Test
import org.robolectric.Shadows.shadowOf

/** Android forgets every alarm when the phone restarts or the app is updated. The planned time must not get lost with it. */
class WakerTest : WholeAppTest() {
    private val manager: AlarmManager = app.getSystemService(AlarmManager::class.java)
    private val alarms: List<Long> get() = shadowOf(manager).scheduledAlarms.map { it.triggerAtMs }
    private val eight = graph.clock.here().toLocalDate().plusDays(1).atTime(8, 0).atZone(graph.clock.here().zone).toInstant().toEpochMilli()

    private fun forgotten() {
        lives()
        inFile { graph.store.change { keep(TimePlan(morning.id, Repeat.DAILY, minute = 8 * 60, from = graph.clock.wall())) } }
        finger.until("the first alarm") { alarms == listOf(eight) }
        manager.cancel(PendingIntent.getBroadcast(app, 0, Intent(app, Waker::class.java), PendingIntent.FLAG_IMMUTABLE))
        finger.pass(60_000)
        assertThat(alarms).isEmpty()
    }

    /** The way through the manifest, as Android sends it. */
    private fun hears(what: String) {
        forgotten()
        app.sendBroadcast(Intent(what).setPackage(app.packageName))
        finger.pass()
        finger.until("the alarm after $what") { alarms == listOf(eight) }
    }

    @Test
    fun `after a restart of the phone the time is planned again`() = hears(Intent.ACTION_BOOT_COMPLETED)

    @Test
    fun `after an update of the app the time is planned again`() = hears(Intent.ACTION_MY_PACKAGE_REPLACED)

    @Test
    fun `after the clock was set the time is planned again`() = hears(Intent.ACTION_TIME_CHANGED)

    @Test
    fun `after another time zone the time is planned again`() = hears(Intent.ACTION_TIMEZONE_CHANGED)

    @Test
    fun `nobody else can wake it`() {
        val receiver = app.packageManager.getReceiverInfo(ComponentName(app, Waker::class.java), 0)
        assertWithMessage("exported").that(receiver.exported).isFalse()
    }
}
