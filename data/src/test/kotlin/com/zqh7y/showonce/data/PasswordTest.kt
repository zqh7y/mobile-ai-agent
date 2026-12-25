package com.zqh7y.showonce.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.security.Security
import java.security.spec.InvalidKeySpecException
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** A file from one phone has to open on every other phone. So the way from the password to the key may never change. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PasswordTest {
    /** Everybody here who knows how to do it. Android uses Bouncy Castle, Java on a computer has its own way. */
    private val ways = Security.getProviders("SecretKeyFactory.PBKDF2WithHmacSHA256").orEmpty()

    private fun key(password: String, salt: ByteArray, rounds: Int) = LockedFile.key(password, salt, rounds).encoded

    /** From RFC 7914, chapter 11. Only the first half, because our keys are half as long. */
    @Test
    fun `it is the function everybody else uses, too`() {
        assertThat(key("passwd", "salt".encodeToByteArray(), 1).toHexString()).isEqualTo("55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc")
        assertThat(key("Password", "NaCl".encodeToByteArray(), 80_000).toHexString()).isEqualTo("4ddcd8f60b98be21830cee5ef22701f9641a4418d04c0414aeff08876b34ab56")
    }

    /** Java on a computer makes a key even from nothing. On a phone nobody does, and the file would be called broken. */
    @Test
    fun `an empty password is a wrong one on a phone, too`() {
        val file = LockedFile.close(ByteArray(5), "a", rounds = 1)
        val computer = ways.single { it.name == "SunJCE" }
        val place = Security.getProviders().indexOf(computer) + 1
        Security.removeProvider(computer.name)
        try {
            assertThrows(InvalidKeySpecException::class.java) { key("", ByteArray(16), 1) }
            assertThat(LockedFile.open(file, "")).isEqualTo(LockedFile.Opened.WrongPassword)
        } finally {
            Security.insertProviderAt(computer, place)
        }
    }

    @Test
    fun `everybody makes the same key from every password`() {
        assertThat(ways.map { it.name }).containsAtLeast("BC", "SunJCE")
        val salt = ByteArray(16) { it.toByte() }
        for (password in listOf("a", "correct horse", "пароль", "סיסמה", "密码", "👋🏽", "caf\u00E9", "ß\u0000", "x".repeat(300))) {
            for (way in ways) {
                val its = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256", way).generateSecret(PBEKeySpec(password.toCharArray(), salt, 50, 256)).encoded
                assertWithMessage("$password with ${way.name}").that(key(password, salt, 50)).isEqualTo(its)
            }
        }
    }
}
