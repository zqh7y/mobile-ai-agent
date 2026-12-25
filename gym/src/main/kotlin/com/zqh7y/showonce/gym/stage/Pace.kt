package com.zqh7y.showonce.gym.stage

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.GymRequest

/** How slow the app is today, in milliseconds. */
internal class Pace(request: GymRequest, usual: Long) {
    private val times = when {
        Change.SLOWER_10 in request.changes -> 10
        Change.SLOWER_3 in request.changes -> 3
        else -> 1
    }

    /** Until a page is there. */
    val load: Long = (request.delay ?: usual).let { if (times > 1) maxOf(it, NORMAL) * times else it }

    /** Until a page shows what a press did. */
    val answer: Long = if (times > 1) NORMAL * times else 0

    private companion object {
        /** What a normal app needs for a page. Pages that are there at once can't get slower. */
        const val NORMAL = 400L
    }
}
