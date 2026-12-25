package com.zqh7y.showonce.data

import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Where a value is kept: table, row, column. Lengths are written along, so "a" and "bc" is another spot than "ab" and "c". */
internal class Spot(vararg parts: Any) {
    val bytes: ByteArray = parts.joinToString("") { part -> part.toString().let { "${it.length}:$it" } }.encodeToByteArray()
}

/**
 * Closes single values with AES-256 in GCM mode. A closed value is the nonce, then the value that nobody can read, then 16
 * bytes that prove that nothing was changed.
 *
 * The spot is closed in with the value. A value that was moved to another row, column or table doesn't open there.
 */
internal class Seal(private val key: SecretKey) {
    fun close(value: ByteArray, spot: Spot): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        // The cipher makes a new random nonce every time. The safe of the phone doesn't take one from outside.
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(spot.bytes)
        return cipher.iv + cipher.doFinal(value)
    }

    /** Null when the value was changed or moved, or was closed with another key. */
    fun open(closed: ByteArray, spot: Spot): ByteArray? {
        if (closed.size < NONCE_BYTES + PROOF_BYTES) return null
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(PROOF_BYTES * 8, closed, 0, NONCE_BYTES))
        cipher.updateAAD(spot.bytes)
        return try {
            cipher.doFinal(closed, NONCE_BYTES, closed.size - NONCE_BYTES)
        } catch (_: AEADBadTagException) {
            null
        }
    }

    companion object {
        const val AES_GCM = "AES/GCM/NoPadding"
        const val KEY_BYTES = 32
        const val NONCE_BYTES = 12
        const val PROOF_BYTES = 16
    }
}
