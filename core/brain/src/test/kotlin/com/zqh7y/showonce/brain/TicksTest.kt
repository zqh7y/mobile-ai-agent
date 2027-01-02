package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TicksTest {
    @Test
    fun `a running clock is the same button, another hour is not`() {
        for ((a, b) in listOf("24:53" to "24:52", "Pause 1:00:00" to "Pause 59:59", "Left 00:10" to "Left 00:09", "x" to "x", "0:59" to "1:00")) {
            if (a.count { it == ':' } == b.count { it == ':' }) assertThat(Ticks.isSame(a, b)).isTrue()
        }
        for ((a, b) in listOf("12:30" to "12:45", "Anna 12:30" to "Mark 12:31", "24:53" to null, "5" to "4", "$1:20" to "$1:50", "9:00" to "10:00")) {
            assertThat(Ticks.isSame(a, b)).isFalse()
        }
    }
}
