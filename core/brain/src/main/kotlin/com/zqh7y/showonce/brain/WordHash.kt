package com.zqh7y.showonce.brain

import java.nio.ByteBuffer
import java.security.MessageDigest

/**
 * Turns words into numbers that can be compared but not read back. Every task has its own salt, so the same word
 * gives another number in another task and on another phone.
 */
class WordHash(salt: String) {
    private val saltBytes = salt.toByteArray()
    private val digest = MessageDigest.getInstance("SHA-256")
    private val known = HashMap<String, Long>()

    @Synchronized
    fun of(word: String): Long = known.getOrPut(word) {
        digest.reset()
        digest.update(saltBytes)
        digest.update(word.toByteArray())
        ByteBuffer.wrap(digest.digest()).long
    }

    fun words(raw: CharSequence?): List<Long> = Clean.words(Numbers.without(Clean.text(raw))).map { of(it) }

    fun line(raw: CharSequence?): Long? = Numbers.without(Clean.text(raw)).takeIf { it.isNotEmpty() }?.let { of(it) }
}
