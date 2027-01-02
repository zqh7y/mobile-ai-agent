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

    fun words(raw: CharSequence?): List<Long> = words(Plain(raw))

    internal fun words(text: Plain): List<Long> = Clean.words(text.bare).map { of(it) }

    /** Counters, times and prices don't count. But "SIM 2" isn't "SIM 1": behind such a word the number says which one it is. */
    fun line(raw: CharSequence?): Long? = line(Plain(raw))

    internal fun line(text: Plain): Long? {
        val which = Compare.which(text.clean)?.let { "#$it" }.orEmpty()
        return (text.bare + which).takeIf { it.isNotEmpty() }?.let { of(it) }
    }

    /** A line that only came up for a moment, like "Message sent". It can be told from everything else that is kept beside it. */
    fun passing(raw: CharSequence?): Long? = line(raw)?.let { it and PASSING.inv() or PASSING_SIGN }

    fun isPassing(kept: Long): Boolean = kept and PASSING == PASSING_SIGN

    private companion object {
        const val PASSING = 0xFFFFL shl 48
        const val PASSING_SIGN = 0x5E17L shl 48
    }

    /** With all its numbers: "anna1@example.com" is somebody else than "anna2@example.com". */
    fun exactly(raw: CharSequence?): Long? = Clean.text(raw).takeIf { it.isNotEmpty() }?.let { of(it) }

    /** What was kept for [raw] in tasks from before the numbers counted. */
    fun asBefore(raw: CharSequence?): Long? = Numbers.without(Clean.text(raw)).takeIf { it.isNotEmpty() }?.let { of(it) }
}
