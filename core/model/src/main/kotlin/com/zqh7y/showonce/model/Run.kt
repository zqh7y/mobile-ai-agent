package com.zqh7y.showonce.model

import kotlinx.serialization.Serializable

@Serializable
enum class RunEnd { DONE, STOPPED, FAILED }

/** One run of a task. Kept for 90 days. */
@Serializable
data class RunRecord(
    val taskId: String,
    val start: Long,
    val end: Long,
    val how: RunEnd,
    /** Steps the app did itself. */
    val steps: Int,
    /** What it cost. */
    val tokens: Int,
    /** Why it stopped or failed: the name of the reason, never a text from the screen. */
    val why: String? = null,
)

/**
 * How far a run has come that sends, posts, calls or deletes something. It is written down before each of these steps and
 * deleted when the run told how it ended. So it is only read when the phone or the app died in the middle.
 */
@Serializable
data class SoFar(
    val taskId: String,
    /** The step that was about to happen. */
    val at: Int,
    /** Steps the app did itself until then. */
    val steps: Int,
    val millis: Long,
    /** Keys of everything that went out. Nobody knows whether the last one really did. */
    val sent: Set<String>,
)
