package com.zqh7y.showonce.data

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.data.LockedFile.Opened
import org.junit.Test
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlin.random.Random

class LockedFileTest {
    private val password = "correct horse"
    private val contents = "Send the photos to Anna".encodeToByteArray()
    private val file = LockedFile.close(contents, password, rounds = 3)

    private fun open(file: ByteArray, password: String = this.password): String = when (val o = LockedFile.open(file, password)) {
        is Opened.Fine -> "fine: " + o.contents.decodeToString()
        Opened.WrongPassword -> "wrong password"
        Opened.Broken -> "broken"
    }

    /** Whoever changes a file on purpose also corrects the sum at the end. */
    private fun withNewSum(file: ByteArray): ByteArray = file.copyOf(file.size - 32).let { it + MessageDigest.getInstance("SHA-256").digest(it) }

    private fun ByteArray.with(at: Int, value: Byte): ByteArray = copyOf().also { it[at] = value }

    @Test
    fun `what goes in comes out`() {
        val random = Random(1)
        for (size in listOf(0, 1, 15, 16, 17, 1_000, 100_000)) {
            val bytes = random.nextBytes(size)
            val closed = LockedFile.close(bytes, password, rounds = 2)
            assertThat(closed.size).isEqualTo(size + LockedFile.FRAME_BYTES)
            assertThat((LockedFile.open(closed, password) as Opened.Fine).contents).isEqualTo(bytes)
        }
    }

    @Test
    fun `it is closed the strong way when nobody says otherwise`() {
        val strong = LockedFile.close(contents, password)
        assertThat(ByteBuffer.wrap(strong).getInt(9)).isEqualTo(600_000)
        assertThat(open(strong)).isEqualTo("fine: Send the photos to Anna")
        assertThat(open(strong, "wrong horse")).isEqualTo("wrong password")
    }

    @Test
    fun `two files of the same thing have nothing in common`() {
        val other = LockedFile.close(contents, password, rounds = 3)
        val head = LockedFile.MAGIC.size + 1 + 4
        assertThat(file.copyOf(head)).isEqualTo(other.copyOf(head))
        // Chance alone makes one in 256 bytes the same.
        assertThat((head until file.size).count { file[it] == other[it] }).isLessThan(8)
        assertThat(file.decodeToString()).doesNotContain("Anna")
    }

    @Test
    fun `only the right password opens it`() {
        assertThat(open(file)).isEqualTo("fine: Send the photos to Anna")
        for (wrong in listOf("", " ", "Correct horse", "correct horse ", "correct hors", "correct\u00A0horse", "пароль")) {
            assertWithMessage("\"$wrong\"").that(open(file, wrong)).isEqualTo("wrong password")
        }
    }

    @Test
    fun `the same letters written in another way are the same password`() {
        val closed = LockedFile.close(contents, "caf\u00E9 \u05D0\uFB2E 👋", rounds = 3)
        assertThat(open(closed, "cafe\u0301 \u05D0\u05D0\u05B7 👋")).startsWith("fine")
        assertThat(open(closed, "cafe \u05D0\u05D0 👋")).isEqualTo("wrong password")
    }

    @Test
    fun `every changed byte is noticed, and nobody doubts the password`() {
        val random = Random(2)
        for (at in file.indices) {
            for (change in listOf(1, 0x80, random.nextInt(1, 256))) {
                val changed = file.with(at, (file[at].toInt() xor change).toByte())
                assertWithMessage("byte $at").that(open(changed)).isEqualTo("broken")
                assertWithMessage("byte $at").that(open(changed, "wrong horse")).isEqualTo("broken")
            }
        }
    }

    @Test
    fun `every byte that somebody changed on purpose is noticed`() {
        val rounds = 9..12
        for (at in 0 until file.size - 32) {
            val answer = open(withNewSum(file.with(at, (file[at].toInt() xor 1).toByte())))
            // More rounds are another key or too much work. Everything before them isn't a file of ours any more.
            if (at in rounds) {
                assertWithMessage("byte $at").that(answer).isAnyOf("wrong password", "broken")
            } else {
                assertWithMessage("byte $at").that(answer).isEqualTo(if (at < rounds.first) "broken" else "wrong password")
            }
        }
    }

    @Test
    fun `a file that is cut off or too long is broken`() {
        for (length in file.indices) {
            assertWithMessage("$length bytes").that(open(file.copyOf(length))).isEqualTo("broken")
            if (length >= 32) assertWithMessage("$length bytes and a new sum").that(open(withNewSum(file.copyOf(length)))).isAnyOf("wrong password", "broken")
        }
        assertThat(open(file + 0)).isEqualTo("broken")
        assertThat(open(withNewSum(file + ByteArray(5)))).isEqualTo("wrong password")
        assertThat(open(file + file)).isEqualTo("broken")
    }

    @Test(timeout = 60_000)
    fun `a file can't keep the phone busy for hours`() {
        for (rounds in listOf(Int.MAX_VALUE, LockedFile.MOST_ROUNDS + 1, 0, -1, Int.MIN_VALUE)) {
            val greedy = withNewSum(file.copyOf().also { ByteBuffer.wrap(it).putInt(9, rounds) })
            assertWithMessage("$rounds").that(open(greedy)).isEqualTo("broken")
        }
    }

    @Test
    fun `a file from another version isn't opened`() {
        for (version in listOf(0, LockedFile.VERSION + 1, 127, 128, 255)) {
            val other = withNewSum(file.with(8, version.toByte()))
            assertWithMessage("version $version").that(open(other)).isEqualTo("broken")
            assertWithMessage("version $version").that(LockedFile.isNewer(other)).isEqualTo(version > LockedFile.VERSION)
        }
        assertThat(open(withNewSum(file.with(8, LockedFile.VERSION)))).startsWith("fine")
        assertThat(LockedFile.isNewer(file)).isFalse()
    }
}
