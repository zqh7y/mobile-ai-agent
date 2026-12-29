package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WhichNumberTest {
    private val hash = WordHash("n")

    @Test
    fun `the number of a card or a line says which one it is`() {
        for ((a, b) in listOf("SIM 1" to "SIM 2", "Send, SIM 1" to "Send, SIM 2", "Сим-карта 1" to "Сим-карта 2")) assertThat(hash.line(a)).isNotEqualTo(hash.line(b))
        assertThat(hash.line("SIM 1")).isEqualTo(hash.line("sim 1"))
    }

    @Test
    fun `counters and times stay quiet`() {
        for ((a, b) in listOf("Inbox (3)" to "Inbox (12)", "3 new" to "8 new", "Today, 8:15" to "Today, 9:40", "Day 12" to "Day 13")) assertThat(hash.line(a)).isEqualTo(hash.line(b))
    }

    @Test
    fun `an account is known with all its numbers, and in old tasks without them`() {
        assertThat(hash.exactly("anna1@example.com")).isNotEqualTo(hash.exactly("anna2@example.com"))
        assertThat(hash.asBefore("anna1@example.com")).isEqualTo(hash.asBefore("anna2@example.com"))
    }
}
