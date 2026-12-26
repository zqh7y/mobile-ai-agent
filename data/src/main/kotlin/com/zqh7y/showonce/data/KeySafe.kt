package com.zqh7y.showonce.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Keeps the one key that everything else depends on. An interface, because the real safe only exists on a phone.
 *
 * Every function may throw whatever it likes. The safes of some makers do that, and nobody can list all the ways.
 */
interface KeySafe {
    /** The key, or null when it is certain that there is none. Then nothing that was closed with it opens again. */
    fun find(): SecretKey?

    /** A new key. An old one is gone after this. */
    fun make(): SecretKey

    /** The key and the mark. */
    fun delete()

    /** Notes that something was really saved with the key. A key alone says nothing: the app can end between making it and saving. */
    fun mark()

    fun isMarked(): Boolean
}

/** The Android Keystore. The key is made in there and never comes out, not even for this app. */
class PhoneKeySafe(private val name: String = "store") : KeySafe {

    override fun find(): SecretKey? {
        key(name)?.let { return it }
        // Older safes also say "no such key" when they only didn't answer. One that can make a key is awake and can be believed.
        make(PROBE)
        safe().deleteEntry(PROBE)
        return key(name)
    }

    override fun make(): SecretKey = make(name)

    override fun delete() {
        safe().deleteEntry(mark)
        safe().deleteEntry(name)
    }

    /** It lies in the safe and not in a file, because it has to outlive the file. */
    private val mark = "$name used"

    override fun mark() {
        make(mark)
    }

    override fun isMarked(): Boolean = safe().containsAlias(mark)

    private fun safe(): KeyStore = KeyStore.getInstance(ANDROID).apply { load(null) }

    private fun key(of: String): SecretKey? = safe().getKey(of, null) as? SecretKey

    /** Not tied to the screen lock: the service needs the names right after the start, and tasks run only on an unlocked phone anyway. */
    private fun make(of: String): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID).run {
        init(
            KeyGenParameterSpec.Builder(of, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(Seal.KEY_BYTES * 8)
                .build(),
        )
        generateKey()
    }

    private companion object {
        const val ANDROID = "AndroidKeyStore"
        const val PROBE = "probe"
    }
}
