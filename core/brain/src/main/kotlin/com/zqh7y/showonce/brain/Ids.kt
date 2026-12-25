package com.zqh7y.showonce.brain

/** What the makers of an app call its things: `thread_send_message`, `btnNextMonth`. It is the same in every language. */
internal object Ids {
    private val part = Regex("[A-Z]?[a-z]+|[A-Z]+(?![a-z])")

    fun words(viewId: String): List<String> = part.findAll(viewId.substringAfterLast('/')).map { it.value.lowercase() }.toList()
}
