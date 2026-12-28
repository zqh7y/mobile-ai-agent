package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class CalledTodayTest {
    @Test
    fun `the days of a streak don't belong to the name`() {
        val same = listOf(
            "Anna 🔥45" to "Anna 🔥46",
            "Anna 45🔥" to "Anna 46🔥",
            "Anna, streak 9" to "Anna, streak 10",
            "Anna · 45 days" to "Anna · 46 days",
            "Аня 🔥 99" to "Аня 🔥 100",
            "Аня, серия 5" to "Аня, серия 6",
        )
        for ((was, now) in same) assertWithMessage("$was, $now").that(CalledToday.isSameButStreak(now, was)).isTrue()
    }

    @Test
    fun `a number that says who it is stays in the name`() {
        val others = listOf("Anna 2" to "Anna 3", "Room 12" to "Room 13", "Apartment 7" to "Apartment 8", "Anna (2)" to "Anna (3)", "Квартира 7" to "Квартира 8")
        for ((was, now) in others) {
            assertWithMessage("$was, $now").that(CalledToday.isSameButStreak(now, was)).isFalse()
            // The page behind it is called with the number, too.
            assertWithMessage("$was, $now").that(CalledToday.isSameButNumber(now, was, was)).isFalse()
        }
        assertThat(CalledToday.isSameButStreak("Dana 🔥46", "Anna 🔥45")).isFalse()
    }

    @Test
    fun `the title of the chat can say that the number isn't a part of the name`() {
        assertThat(CalledToday.isSameButNumber("Anna 46", "Anna 45", "Anna")).isTrue()
        assertThat(CalledToday.isSameButNumber("Dana 46", "Anna 45", "Anna")).isFalse()
        assertThat(CalledToday.isSameButNumber("Anna 46", "Anna 45", null)).isFalse()
    }

    @Test
    fun `a row that is only read aloud begins with the name`() {
        assertThat(CalledToday.namesIn("Anna, 2 unread messages, streak 45, See you, 8:15")).contains("Anna")
        assertThat(CalledToday.namesIn("2 unread messages, Anna, See you")).contains("Anna")
        assertThat(CalledToday.namesIn("Chat with Anna, See you")).contains("Anna")
        assertThat(CalledToday.namesIn("Dana, Anna says hello, 8:15")).doesNotContain("Anna says hello")
        assertThat(CalledToday.namesIn("Dana, Anna, 8:15")).doesNotContain("Anna")
    }
}
