package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class OwnPageTest {
    @Test
    fun `the page about himself is known by a word that means nothing else`() {
        for (w in listOf("Me", "You", "Я", "אני", "Ich")) assertWithMessage(w).that(Welcome.isOwnPage(w)).isTrue()
    }

    @Test
    fun `a friend with a short name has a page of his own`() {
        for (w in listOf("Ben", "Io", "Ja", "Mei", "Youssef", "Me and Ben")) assertWithMessage(w).that(Welcome.isOwnPage(w)).isFalse()
    }
}
