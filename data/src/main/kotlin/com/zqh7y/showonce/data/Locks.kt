package com.zqh7y.showonce.data

import android.security.keystore.KeyPermanentlyInvalidatedException
import kotlinx.coroutines.delay
import javax.crypto.spec.SecretKeySpec

/**
 * Two keys. The values are closed with a random one that lies in the database itself, and that one is closed with the key
 * from the [KeySafe]. A safe in hardware needs milliseconds for every single value, and there are thousands of them at
 * every start. This way it is asked once.
 */
internal class Locks(private val safe: KeySafe) {
    sealed interface Answer {
        class Open(val seal: Seal) : Answer

        /** The key is gone for good, and everything that was closed with it. */
        data object Gone : Answer

        /** The safe doesn't work right now. That says nothing about tomorrow. */
        data object NotNow : Answer
    }

    /** What [closed] needs to be opened next time. */
    class Made(val seal: Seal, val closed: ByteArray)

    /** Two new keys. Null when the safe can't do it. */
    suspend fun make(): Made? = patiently {
        val key = Secrets.bytes(Seal.KEY_BYTES)
        val closed = Seal(safe.make()).close(key, SPOT)
        // Some safes close things they can't open again. Better to find out now than tomorrow, with everything in it.
        val again = safe.find()?.let { Seal(it).open(closed, SPOT) }
        if (key.contentEquals(again)) Made(seal(key), closed) else null
    }

    suspend fun open(closed: ByteArray): Answer {
        var certain = true
        val seal = patiently(orElse = { certain = false }) { safe.find()?.let { Seal(it).open(closed, SPOT) }?.let(::seal) }
        return if (seal != null) {
            Answer.Open(seal)
        } else if (certain) {
            Answer.Gone
        } else {
            Answer.NotNow
        }
    }

    /** Was there ever something that was closed with the key? */
    fun wereUsed(): Boolean = try {
        safe.isMarked()
    } catch (_: Exception) {
        false
    }

    /** From now on a missing file is a loss. When the safe doesn't take the mark today, it is tried again at the next start. */
    fun used() {
        try {
            if (!safe.isMarked()) safe.mark()
        } catch (_: Exception) {
            // Then a loss would look like a first start. Nothing else depends on it.
        }
    }

    fun delete(): Boolean = try {
        safe.delete()
        true
    } catch (_: Exception) {
        false
    }

    /** A safe that is busy, or that was just restarted by Android, often works a moment later. */
    private suspend fun <T : Any> patiently(orElse: () -> Unit = {}, what: () -> T?): T? {
        repeat(TRIES) { n ->
            if (n > 0) delay(PAUSE_MILLIS)
            try {
                what()?.let { return it }
            } catch (_: KeyPermanentlyInvalidatedException) {
                // The safe itself says that this key never works again.
            } catch (_: Exception) {
                orElse()
            }
        }
        return null
    }

    private fun seal(key: ByteArray): Seal = Seal(SecretKeySpec(key, "AES"))

    private companion object {
        val SPOT = Spot("Value", "key", "content")
        const val TRIES = 4
        const val PAUSE_MILLIS = 250L
    }
}
