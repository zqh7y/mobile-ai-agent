package com.zqh7y.showonce.phone

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app's own door, for those who want one: the phone's screen lock is asked for before the app shows
 * anything. Whoever leaves for a moment, or for a task that was started from here, isn't asked again.
 * @param clock milliseconds that never jump.
 */
class Lock(private val clock: () -> Long) {
    private val _isOpen = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    /** When the app was last left or last did something, while it was open. */
    private var left: Long? = null
    private var isWorking = false

    fun opened() {
        _isOpen.value = true
        left = null
    }

    /** The app comes to the front. */
    fun arrive() {
        if (!isWorking && isLongAgo()) _isOpen.value = false
        left = null
    }

    private fun isLongAgo(): Boolean = left?.let { clock() - it > SHORT_MILLIS } == true

    fun leave() {
        left = clock()
    }

    fun works(now: Boolean) {
        // Something planned has begun long after the owner went away. Whoever holds the phone now may be somebody else.
        if (now && !isWorking && isLongAgo()) {
            _isOpen.value = false
            left = null
        }
        if (isWorking && !now && left != null) left = clock()
        isWorking = now
    }

    private companion object {
        const val SHORT_MILLIS = 60_000L
    }
}
