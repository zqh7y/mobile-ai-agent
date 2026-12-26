package com.zqh7y.showonce.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import java.time.ZoneId
import java.time.ZonedDateTime

/** Only something to hold on to. The real service needs a phone. */
open class TestService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}

class TestClock(var now: Long = 100_000) : Clock {
    override fun running(): Long = now
    override fun ofEvent(eventTime: Long): Long = eventTime
    override fun wall(): Long = now
    override fun boot(): Int = 1
    override fun here(): ZonedDateTime = ZonedDateTime.of(2026, 12, 25, 8, 0, 0, 0, ZoneId.of("Europe/Riga"))
}
