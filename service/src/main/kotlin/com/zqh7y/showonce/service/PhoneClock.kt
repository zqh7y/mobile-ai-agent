package com.zqh7y.showonce.service

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import java.time.ZoneId
import java.time.ZonedDateTime

/** The only place in the finished app that asks the phone what time it is. Tests bring their own. */
interface Clock {
    /** Milliseconds since the phone was started. Never jumps. */
    fun running(): Long

    /** The same clock for the time an event of Android carries. */
    fun ofEvent(eventTime: Long): Long

    /** The clock on the wall, in milliseconds. */
    fun wall(): Long

    /** The how-manieth start of the phone this is. */
    fun boot(): Int
    fun here(): ZonedDateTime
}

class PhoneClock(private val context: Context) : Clock {
    override fun running(): Long = SystemClock.elapsedRealtime()
    override fun ofEvent(eventTime: Long): Long = eventTime + SystemClock.elapsedRealtime() - SystemClock.uptimeMillis()
    override fun wall(): Long = System.currentTimeMillis()
    override fun boot(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
    override fun here(): ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
}
