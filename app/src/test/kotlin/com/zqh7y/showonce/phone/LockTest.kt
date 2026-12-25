package com.zqh7y.showonce.phone

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Somebody else with the phone in his hand doesn't get in, and its owner isn't asked all the time. */
class LockTest {
    private var now = 1_000_000L
    private val lock = Lock { now }

    @Test
    fun `it is closed until the screen lock was opened`() {
        assertThat(lock.isOpen.value).isFalse()
        lock.arrive()
        assertThat(lock.isOpen.value).isFalse()
        lock.opened()
        assertThat(lock.isOpen.value).isTrue()
    }

    @Test
    fun `whoever is away for a moment isn't asked again`() {
        lock.opened()
        lock.leave()
        now += 59_000
        lock.arrive()
        assertThat(lock.isOpen.value).isTrue()
    }

    @Test
    fun `after more than a minute it is closed`() {
        lock.opened()
        lock.leave()
        now += 61_000
        lock.arrive()
        assertThat(lock.isOpen.value).isFalse()
    }

    @Test
    fun `a task that was started from here may take as long as it wants`() {
        lock.opened()
        lock.works(true)
        lock.leave()
        now += 600_000
        lock.arrive()
        assertThat(lock.isOpen.value).isTrue()
    }

    @Test
    fun `the minute begins when the task is over`() {
        lock.opened()
        lock.works(true)
        lock.leave()
        now += 600_000
        lock.works(false)
        now += 59_000
        lock.arrive()
        assertThat(lock.isOpen.value).isTrue()

        lock.leave()
        lock.works(true)
        now += 600_000
        lock.works(false)
        now += 61_000
        lock.arrive()
        assertThat(lock.isOpen.value).isFalse()
    }

    @Test
    fun `a planned task doesn't open the door for whoever holds the phone`() {
        lock.opened()
        lock.leave()
        now += 3 * 60 * 60_000
        lock.works(true)
        lock.arrive()
        assertThat(lock.isOpen.value).isFalse()
        lock.works(false)
        lock.arrive()
        assertThat(lock.isOpen.value).isFalse()
    }
}
