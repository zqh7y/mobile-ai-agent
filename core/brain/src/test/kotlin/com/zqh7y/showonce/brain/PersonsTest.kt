package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.screen
import org.junit.Test

class PersonsTest {
    private fun chat(vararg title: String, window: String? = null) = Look(
        screen("com.chat", title = window) {
            title.forEachIndexed { i, t -> text(t, box = Box(200, 80 + i * 70, 900, 140 + i * 70)) }
            list(id = "messages", box = Box(0, 300, 1080, 2200)) { row(clickable = false) { text("Say hi to Ben") } }
            field("Message", box = Box(0, 2220, 900, 2380))
        },
    )

    @Test
    fun `the name is in the title`() {
        val right = listOf(
            arrayOf("Anna") to "Anna",
            arrayOf("Anna", "online") to "Anna",
            arrayOf("Anna, last seen today at 10:32") to "Anna",
            arrayOf("Chat with Anna") to "anna",
            arrayOf("Аня, была в сети 5 минут назад") to "Аня",
            arrayOf("Anna (2)") to "Anna",
            arrayOf("Dr. Levi") to "Dr. Levi",
        )
        for ((t, name) in right) assertWithMessage("${t.toList()} is $name").that(Persons.isOpen(chat(*t), name)).isTrue()
        assertWithMessage("window title").that(Persons.isOpen(chat(window = "Anna"), "Anna")).isTrue()
    }

    @Test
    fun `somebody else is somebody else`() {
        val wrong = listOf(
            arrayOf("Anna K") to "Anna",
            arrayOf("Anna, Ben") to "Anna",
            arrayOf("Anna (work)") to "Anna",
            arrayOf("Dana") to "Dan",
            arrayOf("Mama Anna") to "Anna",
            arrayOf("Аня Работа") to "Аня",
            arrayOf("Chats") to "Anna",
            // His name is only in a message, not in the title.
            arrayOf("Anna") to "Ben",
        )
        for ((t, name) in wrong) assertWithMessage("${t.toList()} is not $name").that(Persons.isOpen(chat(*t), name)).isFalse()
    }
}
