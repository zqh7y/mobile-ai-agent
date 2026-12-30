package com.zqh7y.showonce.service.over

/** A finger lies on the bubble. Perhaps it is about to press "Stop", so nothing may be pressed until it is gone. */
interface Hand {
    fun down()

    /** @param chose false when it was next to the words, or when Android took the finger away. */
    fun up(chose: Boolean)
}

/**
 * A word that can be pressed, and what happens then. [acts]: the phone goes on pressing. [spoken] is read aloud in its place, when the
 * word alone doesn't say enough.
 */
class Answer(val word: String, val acts: Boolean = false, val spoken: String? = null, val pressed: () -> Unit)
