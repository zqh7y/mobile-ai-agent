package com.zqh7y.showonce.gym

import android.graphics.Rect

/** One pressable thing the way it lies on the screen right now. [box] is what can be seen of it, in screen pixels. */
data class GymThing(val id: String, val box: Rect, val target: Boolean, val enabled: Boolean)

/** Where the thing is that a tester would press on this page. */
data class GymTarget(
    /** Null when the page never had a target, for example because the job is already done. */
    val id: String?,
    val state: State,
) {
    enum class State {
        /** On the screen and ready. Pressing it is right. */
        HERE,

        /** It exists, but something has to happen first: wait, scroll, open its tab or close what lies on top. */
        HIDDEN,

        /** It doesn't exist. Only asking or skipping is right. */
        GONE,
        ;

        val key: String get() = name.lowercase()
    }
}
