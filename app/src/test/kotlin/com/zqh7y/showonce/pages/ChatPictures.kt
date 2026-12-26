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
}
