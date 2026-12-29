package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class StatesTest {
    @Test
    fun `what somebody does right now is no part of the name`() {
        assertThat(States.cut("Anna, is recording a message…")).isEqualTo("Anna")
        assertThat(States.cut("Anna · last seen at 8:14")).isEqualTo("Anna")
        assertThat(States.cut("Анна, печатает…")).isEqualTo("Анна")
    }

    @Test
    fun `a number behind the name stays`() {
        for (t in listOf("Alex, 31", "Room 4 - 12", "Alex | 8:14", "דנה, 31")) assertWithMessage(t).that(States.cut(t)).isNull()
    }

    @Test
    fun `what stands small behind his name leaves it his`() {
        assertThat(States.isHis("Isolde, is writing", "Isolde")).isTrue()
        assertThat(States.isHis("Isolde, Fenwick", "Isolde")).isFalse()
        assertThat(States.isHis("Isolde Marlo", "Isolde")).isFalse()
        assertThat(States.isHis("Isoldes, is writing", "Isolde")).isFalse()
    }

    @Test
    fun `no title is too odd to be read`() {
        val parts = listOf("", " ", "31", "8:14", "…", "🙂", "Anna", "anna", "דנה", "+972", "(", "\u200f", "É", "ß", "一", "–", "a…", "7€")
        val between = listOf(", ", " · ", "|", " - ", "\n", ";", " ")
        for (a in parts) for (s in between) for (b in parts) for (c in parts) States.cut("$a$s$b$s$c")
    }
}
