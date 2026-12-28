package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role

/**
 * A chat without a button "Send": the messages lie right on the page and only the Enter key sends. Friends write about money all the
 * time, and none of that is what Enter does. A form that sends money asks for a message, too, so everything has to speak for a chat.
 */
internal object Talk {
    fun isIn(look: Look, field: Int): Boolean {
        val nodes = look.screen.nodes
        val f = nodes[field]
        val fields = nodes.indices.filter { nodes[it].editable && nodes[it].window == f.window && look.visible(it) && !SentText.isSearch(look, it) }
        if (fields != listOf(field) || !Persons.isChat(look)) return false
        val asks = look.face(field).let { listOfNotNull(it.hint, it.label, it.description) }.map(Clean::text)
        if (asks.none { Words.message.matches(it) || writes.matches(it) } || asks.any(Words.amounts::matches)) return false
        val page = PageSigns.of(look, field)
        if (page.isForm || page.hasCardFields || page.isSmall) return false
        val isPaying = nodes.indices.any { i ->
            val n = nodes[i]
            n.window == f.window && n.clickable && !n.editable && n.box.bottom > f.box.top && look.visible(i) && isPaying(look, i)
        }
        return !isPaying && page.spoken(f.box.top) >= FEWEST
    }

    /** The words that go with something. */
    fun isNote(names: List<String>): Boolean = names.any(Words.message::matches)

    /** A button that pays, with its name written on it. A small picture for sending money stands beside many chats. */
    private fun isPaying(look: Look, i: Int): Boolean {
        val n = look.screen.nodes[i]
        val isWritten = n.text.usable() != null || look.screen.below(i).any { look.screen.nodes[it].text.usable() != null }
        if (!isWritten || n.role == Role.TAB) return false
        val names = look.namesOf(i).map(Clean::text)
        return Guard.press(look, i) != null || ButtonKind.of(names) != ButtonKind.CALM && names.none(Words.sends::matches)
    }

    private val writes = WordList(
        "write", "type", "say something", "aa", "text", "chat", "напис*", "введите текст", "כתוב*", "כתבו", "הקלד*", "напиш*",
        "schreib*", "escribe*", "écri*", "scrivi*", "escrev*", "napisz*", "yaz*",
    )
    private const val FEWEST = 2
}
