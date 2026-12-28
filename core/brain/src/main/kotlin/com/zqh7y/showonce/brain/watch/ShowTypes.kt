package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.model.Step

/** How a show ended. */
enum class ShowEnd { DONE, END_LOST, CANCELLED, OFF_LIMITS, HIDDEN_SCREEN, DANGER, TOO_LONG, CALL, LOCKED, QUIET, SERVICE_GONE, BROKEN }

class Shown(val steps: List<Step>, val end: ShowEnd)

class ShowRequest(
    /** Of the task these steps will belong to. */
    val salt: String,
    /** Go to the home screen first. Not when something is added in the middle of a task. */
    val fromHome: Boolean = true,
    /** One step is shown again or added in the middle of a task, which has just run up to there. */
    val inMiddle: Boolean = false,
)
