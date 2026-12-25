package com.zqh7y.showonce.brain.watch

/**
 * Hands things out in the order they happened, not in the order we hear of them. Android often tells later of a finger
 * than of what the finger did, and reading a page takes time too. So everything waits here for a moment, in case
 * something older is still on its way.
 */
class InOrder<T> {
    private class Waiting<T>(val at: Long, val thing: T)

    private val waiting = ArrayList<Waiting<T>>()

    /** When the oldest thing happened that is still here. */
    val oldest: Long? get() = waiting.firstOrNull()?.at

    fun add(at: Long, thing: T) {
        waiting.add(waiting.indexOfLast { it.at <= at } + 1, Waiting(at, thing))
    }

    /** The oldest thing, if it isn't younger than [at]. */
    fun next(at: Long = Long.MAX_VALUE): T? = if (waiting.isEmpty() || waiting.first().at > at) null else waiting.removeAt(0).thing
}
