package com.zqh7y.showonce.talk

import com.zqh7y.showonce.chat.Asks
import com.zqh7y.showonce.chat.ChatLine
import com.zqh7y.showonce.chat.Chats
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.GENERAL
import com.zqh7y.showonce.chat.Message
import com.zqh7y.showonce.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * All chats: one for every task, new ones without a task, and the general one. This is what the pages use. There is still only
 * one conversation behind it, see [Talk], and whatever is typed or pressed goes there as before.
 */
class AllChats(scope: CoroutineScope, private val talk: Talk, store: Store, onTop: StateFlow<Boolean>) {
    private val chat = talk.chat.filterNotNull()

    /** The general one first, then the one that was used last. Empty until the file was read. */
    val all: StateFlow<List<ChatLine>> = combine(chat, store.tasks, Chats::all).stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** The one that is open. It also changes by itself: whoever types "run B" in the chat of A is in the chat of B then. */
    val open: StateFlow<String> = chat.map { it.memory.open }.stateIn(scope, SharingStarted.Eagerly, GENERAL)

    /** Something that needs an answer now, and where. */
    val asks: StateFlow<Asks?> = combine(chat, onTop, Chats::asks).stateIn(scope, SharingStarted.Eagerly, null)

    /** What was deleted last, as long as [undo] can bring it back. */
    val deleted: StateFlow<Talk.Undo?> get() = talk.undo

    /** The oldest first. */
    fun messages(id: String): Flow<List<Message>> = chat.map { Chats.messages(it, id) }.distinctUntilChanged()

    fun open(id: String) = talk.tell(Event.OpenedChat(id))

    /** Opens a new one. As long as nothing was said in it, there is only one of these. */
    fun new() = talk.tell(Event.NewChat)

    /** With its task, if it has one. When the name is taken, the app asks in that chat. */
    fun rename(id: String, name: String) = talk.tell(Event.RenamedChat(id, name))

    /** With its task, and without a question, because of [undo]. The general one stays. */
    fun delete(id: String) = talk.tell(Event.DeletedChat(id))

    fun undo() = talk.takeBack()
}
