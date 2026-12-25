package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class UnseenSignsTest {
    @Test
    fun `a sign that nobody sees changes no word`() {
        val signs = listOf("\u200B", "\u00AD", "\u034F", "\uFE0F", "\uFE00", "\u180E", "\u17B4", "\uFFF0", "\uDB40\uDC61", "\uDB40\uDD00")
        for (sign in signs) {
            assertWithMessage("U+%s", sign.codePointAt(0).toString(16)).that(Clean.text("P${sign}ay")).isEqualTo("pay")
        }
        for (gap in listOf("\u3164", "\uFFA0", "\u115F", "\u1160")) assertThat(Clean.text("Pay${gap}now")).isEqualTo("pay now")
        assertThat(Clean.text("한국어")).isEqualTo("한국어")
    }
}
