package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.CalledToday
import com.zqh7y.showonce.brain.Ids
import com.zqh7y.showonce.brain.Label
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Meaning

/** Does this button begin a call? Then the call that comes next is ours. Every other call ends the run. */
object OwnCall {
    private val meanings = setOf(Meaning.CALL, Meaning.VOICE_CALL, Meaning.VIDEO_CALL)
    private val ids = setOf("call", "dial", "videocall", "voicecall")

    fun begins(look: Look, node: Int): Boolean {
        if (CalledToday.isSpokenChat(look, node)) return false
        val names = look.namesOf(node) + listOfNotNull(look.face(node).label)
        if (names.any { Label(it).reading.meanings.any { m -> m in meanings } }) return true
        return look.screen.nodes[node].viewId?.let(Ids::words).orEmpty().any { it in ids }
    }
}
