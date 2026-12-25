package com.zqh7y.showonce

import com.zqh7y.showonce.chat.Page
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A page, and the task it is about. */
data class Place(val page: Page, val taskId: String? = null) {
    /** The same as a plain text, which Android can keep. */
    val key: String get() = "${page.name}/${taskId.orEmpty()}"
}

/** Which pages lie on top of each other. The chat is always the lowest one. */
class Places {
    private val _stack = MutableStateFlow(listOf(CHAT))
    val stack: StateFlow<List<Place>> = _stack.asStateFlow()
    val now: Place get() = _stack.value.last()

    fun open(page: Page, taskId: String? = null) {
        val to = Place(page, taskId)
        val all = _stack.value
        val at = all.indexOf(to)
        _stack.value = if (at >= 0) all.take(at + 1) else all + to
    }

    /** @return the page that was left, or null in the chat: then the user leaves the app. */
    fun back(): Place? {
        val all = _stack.value
        if (all.size == 1) return null
        _stack.value = all.dropLast(1)
        return all.last()
    }

    fun home() {
        _stack.value = listOf(CHAT)
    }

    /** For the case that Android ends the app while the user is somewhere else. */
    fun save(): ArrayList<String> = _stack.value.drop(1).mapTo(ArrayList()) { it.key }

    fun restore(saved: List<String>) {
        if (_stack.value.size > 1) return
        _stack.value = listOf(CHAT) + saved.mapNotNull { s ->
            Page.entries.firstOrNull {
                it.name == s.substringBefore('/')
            }?.takeIf { it !in ONLY_ONCE }?.let { Place(it, s.substringAfter('/').ifEmpty { null }) }
        }
    }

    private companion object {
        val CHAT = Place(Page.CHAT)

        /** Nobody should agree to something hours after he was asked. And a file is opened again. */
        val ONLY_ONCE = setOf(Page.CHAT, Page.DISCLOSURE, Page.LOAD, Page.SAVE)
    }
}
