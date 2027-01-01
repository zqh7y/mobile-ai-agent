package com.zqh7y.showonce.data

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.text.Normalizer
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Bytes that only open with a password.
 *
 * | bytes | what |
 * |---|---|
 * | 8 | [MAGIC], the same in every file |
 * | 1 | [VERSION] |
 * | 4 | rounds: how often the password is stirred. Makes every guess slow |
 * | 16 | salt: the same password gives another key in every file |
 * | 12 | nonce |
 * | any | the contents, closed with AES-256 in GCM mode, and 16 bytes that prove that they and everything above are unchanged |
 * | 32 | SHA-256 of all of this |
 *
 * **Wrong password or damaged file?** The cipher can't tell, it only says no. So the sum at the end is looked at first: when it
 * is wrong, the file is damaged, and nobody has to wait or to doubt the password. But everybody can calculate this sum. A file
 * that somebody changed on purpose, with a new sum, looks exactly like a wrong password, and that is what the user is told.
 * Nothing of such a file is ever opened.
 */
internal object LockedFile {
    sealed interface Opened {
        class Fine(val contents: ByteArray) : Opened

        /** Or somebody changed the file on purpose. */
        data object WrongPassword : Opened

        /** Damaged, cut off, from another version, or something else altogether. */
        data object Broken : Opened
    }

    fun close(contents: ByteArray, password: String, rounds: Int = ROUNDS): ByteArray {
        val head = ByteBuffer.allocate(HEAD_BYTES).put(MAGIC).put(VERSION).putInt(rounds)
            .put(Secrets.bytes(SALT_BYTES)).put(Secrets.bytes(Seal.NONCE_BYTES)).array()
        val all = head + cipher(Cipher.ENCRYPT_MODE, head, password).doFinal(contents)
        return all + sum(all, all.size)
    }

    /**
     * Is this the beginning of a file from a later version of the app? What comes behind it may look different there, so nothing
     * else can be said about it. Very rarely it is only damaged, in just this one byte.
     *
     * @param start at least [START_BYTES] of the file
     */
    fun isNewer(start: ByteArray): Boolean =
        start.size >= START_BYTES && start.copyOf(MAGIC.size).contentEquals(MAGIC) && start[MAGIC.size].toUByte() > VERSION.toUByte()

    fun open(file: ByteArray, password: String): Opened {
        val end = file.size - SUM_BYTES
        if (end < HEAD_BYTES + Seal.PROOF_BYTES || !file.copyOf(MAGIC.size).contentEquals(MAGIC) || file[MAGIC.size] !in 1..VERSION) return Opened.Broken
        if (!sum(file, end).contentEquals(file.copyOfRange(end, file.size)) || rounds(file) !in 1..MOST_ROUNDS) return Opened.Broken
        // Android throws at an empty one.
        if (password.isEmpty()) return Opened.WrongPassword
        return try {
            Opened.Fine(cipher(Cipher.DECRYPT_MODE, file, password).doFinal(file, HEAD_BYTES, end - HEAD_BYTES))
        } catch (_: BadPaddingException) {
            // That is what Java calls it when the proof is wrong.
            Opened.WrongPassword
        }
    }

    /** Everything it needs besides the password stands in the head of the file. */
    private fun cipher(mode: Int, file: ByteArray, password: String): Cipher {
        val key = key(password, file.copyOfRange(SALT_AT, SALT_AT + SALT_BYTES), rounds(file))
        return Cipher.getInstance(Seal.AES_GCM).apply {
            init(mode, key, GCMParameterSpec(Seal.PROOF_BYTES * 8, file, SALT_AT + SALT_BYTES, Seal.NONCE_BYTES))
            updateAAD(file, 0, HEAD_BYTES)
        }
    }

    /** One keyboard writes "é" as one letter, another one as "e" and an accent. It has to be the same password. */
    fun key(password: String, salt: ByteArray, rounds: Int): SecretKey {
        val plain = Normalizer.normalize(password, Normalizer.Form.NFC).toCharArray()
        val stirred = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(plain, salt, rounds, Seal.KEY_BYTES * 8))
        return SecretKeySpec(stirred.encoded, "AES")
    }

    private fun rounds(file: ByteArray): Int = ByteBuffer.wrap(file).getInt(START_BYTES)

    private fun sum(file: ByteArray, end: Int): ByteArray = MessageDigest.getInstance("SHA-256").apply { update(file, 0, end) }.digest()

    /** What OWASP's Password Storage Cheat Sheet asks for since 2023, for PBKDF2 with HMAC-SHA-256. */
    const val ROUNDS = 600_000

    /** Five times our own. A harmful file could ask for two billion, and the phone would be busy for hours. */
    const val MOST_ROUNDS = 3_000_000

    /** Goes up with every change, also of the contents. Only so an older app can say that it is too old. */
    const val VERSION: Byte = 2
    val MAGIC = "TASKFILE".encodeToByteArray()
    val START_BYTES = MAGIC.size + 1
    private const val SALT_BYTES = 16
    private const val SUM_BYTES = 32
    private val SALT_AT = START_BYTES + Int.SIZE_BYTES
    private val HEAD_BYTES = SALT_AT + SALT_BYTES + Seal.NONCE_BYTES

    /** How much longer a file is than its contents. */
    val FRAME_BYTES = HEAD_BYTES + Seal.PROOF_BYTES + SUM_BYTES
}
