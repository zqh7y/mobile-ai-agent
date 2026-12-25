package com.zqh7y.showonce.data

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

class SealTest {
    private val seal = seal()
    private val spot = Spot("Step", "task", 3, "content")

    @Test
    fun `what was closed opens again`() {
        val random = Random(1)
        for (size in (0..70) + 5_000 + 300_000) {
            val value = random.nextBytes(size)
            assertThat(seal.open(seal.close(value, spot), spot)).isEqualTo(value)
        }
    }

    @Test
    fun `the same text looks different every time`() {
        val closed = List(200) { seal.close("Call mum".encodeToByteArray(), spot).toList() }
        assertThat(closed.toSet()).hasSize(200)
        assertWithMessage("nonces").that(closed.map { it.take(Seal.NONCE_BYTES) }.toSet()).hasSize(200)
        // Not even one byte stays the same all the time.
        for (i in closed[0].indices) assertThat(closed.map { it[i] }.toSet().size).isGreaterThan(20)
    }

    @Test
    fun `every single changed bit is noticed`() {
        val closed = seal.close("Call mum".encodeToByteArray(), spot)
        for (i in closed.indices) {
            for (bit in 0..7) {
                val changed = closed.copyOf().also { it[i] = (it[i].toInt() xor (1 shl bit)).toByte() }
                assertThat(seal.open(changed, spot)).isNull()
            }
        }
        for (size in closed.indices) assertThat(seal.open(closed.copyOf(size), spot)).isNull()
        assertThat(seal.open(closed + 0, spot)).isNull()
    }

    @Test
    fun `it only opens in its own spot and with its own key`() {
        val closed = seal.close("Call mum".encodeToByteArray(), spot)
        val others = listOf(
            Spot("Member", "task", 3, "content"),
            Spot("Step", "other", 3, "content"),
            Spot("Step", "task", 4, "content"),
            Spot("Step", "task", 3, "reason"),
            Spot("Step", "task", 3),
            Spot(),
            Spot("Ste", "ptask", 3, "content"),
            Spot("Step", "task3", "content"),
        )
        for (o in others) assertThat(seal.open(closed, o)).isNull()
        assertThat(seal().open(closed, spot)).isNull()
        assertThat(seal.open(closed, Spot("Step", "task", 3, "content"))).isNotNull()
    }

    private fun seal() = Seal(SecretKeySpec(Secrets.bytes(Seal.KEY_BYTES), "AES"))
}
