package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Mark

/** What the makers of an app call its things: `thread_send_message`, `btnNextMonth`. It is the same in every language. */
internal object Ids {
    private val part = Regex("[A-Z]?[a-z]+|[A-Z]+(?![a-z])")

    /** So many ids have to be the same in the other way of writing, before it counts as only that. */
    private const val ENOUGH = 3

    fun words(viewId: String): List<String> = part.findAll(viewId.substringAfterLast('/')).map { it.value.lowercase() }.toList()

    /**
     * A page of an app may be a web page on one day and built by the app itself on another one. Then `chat_list` is written
     * `com.chat:id/chat_list`. Gives the mark with its ids written as on this page, when many of them are here in the other way and none as
     * they were.
     */
    fun asOn(mark: Mark, look: Look, hash: WordHash): Mark {
        val was = mark.screen.ids
        if (was.size < ENOUGH) return mark
        val here = look.idCount.keys
        // Nearly always the first or second one is known already.
        if (here.any { hash.of(it) in was }) return mark
        val known = here.mapNotNull { id -> otherForm(id, mark.packageName)?.let(hash::of)?.takeIf { it in was }?.let { it to id } }.toMap()
        if (known.size < ENOUGH || known.size * 3 < was.size) return mark
        fun now(id: String?): String? = id?.let { otherForm(it, mark.packageName) }?.takeIf { it in here } ?: id
        return mark.copy(
            viewId = now(mark.viewId),
            row = mark.row?.let { it.copy(listId = now(it.listId)) },
            screen = mark.screen.copy(ids = was.mapTo(HashSet()) { h -> known[h]?.let(hash::of) ?: h }),
        )
    }

    /** Null for ids of somebody else, like those of Android itself. */
    private fun otherForm(id: String, packageName: String): String? = when {
        id.startsWith("$packageName:id/") -> id.substringAfter(":id/")
        ':' in id -> null
        else -> "$packageName:id/$id"
    }
}
