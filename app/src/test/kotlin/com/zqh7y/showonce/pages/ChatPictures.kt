package com.zqh7y.showonce.pages

import androidx.test.core.app.ApplicationProvider
import com.zqh7y.showonce.Pictures
import com.zqh7y.showonce.Seen
import com.zqh7y.showonce.chat.Body
import com.zqh7y.showonce.chat.ChatWords
import org.junit.Test

class ChatPictures(private val seen: Seen) : Pictures(seen) {
    @Test
    fun `everything the chat shows`() {
        val ru = seen.lang == "ru"
        val words = ChatWords(ApplicationProvider.getApplicationContext(), hours24 = ru)
        val faces = Samples.tasks(ru).associateBy { it.id }
        val today = Talks(ru).today
        val film = { b: Body.Steps -> Films.of(Samples.work(ru), b.lines) { words.step(it) } }
        for ((name, messages) in talks(ru)) picture(name) { ChatPage(messages, today, words, { faces[it.id] }, film) {} }
        picture("chat-writes") { ChatPage(talks(ru).getValue("chat-home-1"), today, words, { faces[it.id] }, typed = if (ru) "утро каждый день в 8" else "morning every day at 8") {} }
    }

    @Test
    fun `the menu with all chats`() {
        val ru = seen.lang == "ru"
        val words = ChatWords(ApplicationProvider.getApplicationContext(), hours24 = ru)
        val names = Samples.tasks(ru).map { it.name }
        val chats =
            listOf(ChatFace("general", null, null, false)) + names.take(5).mapIndexed { i, n -> ChatFace("t$i", n, if (i < 3) "com.example.courier" else "com.example.clock", true, calls = i == 3) } +
                ChatFace("t9", null, null, false)
        val hands = ChatHands({}, {}, { _, _ -> }, {}, {}, {}, {})
        picture("chat-menu") {
            WithMenu(chats, "t1", names.first(), hands, out = true) { ChatPage(talks(ru).getValue("chat-long"), Talks(ru).today, words, { null }, head = Head(names[1], null, true) {}) {} }
        }
    }
}
