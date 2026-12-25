package com.zqh7y.showonce.data

import java.security.SecureRandom

/** The only place where chance comes from. Nobody can guess what is made here. */
object Secrets {
    private val random = SecureRandom()

    fun bytes(count: Int): ByteArray = ByteArray(count).also(random::nextBytes)

    /** A name for a new task that no other task has, on this phone or on any other. */
    fun newId(): String = bytes(ID_BYTES).toHexString()

    /** For the fingerprints of one task. Without it somebody could simply try out all common words. */
    fun newSalt(): String = bytes(ID_BYTES).toHexString()

    private const val ID_BYTES = 16
}
