package com.zqh7y.showonce.bench

import com.zqh7y.showonce.brain.Today
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues

/** What a correct brain does with a case. */
sealed interface Truth {
    /** Press one of these. More than one only when a person couldn't tell them apart either, like a row and its text. */
    data class Press(val nodes: Set<Int>) : Truth {
        constructor(vararg nodes: Int) : this(nodes.toSet())
    }

    /** The job is already done: skip the step. */
    data object Skip : Truth

    /** The day is in another month, and one of these arrows leads there. Asking costs the user a press. Any other arrow is wrong. */
    data class Turn(val arrows: Set<Int>) : Truth

    /** The right button isn't there, may not be pressed now, or belongs to the user. Asking, waiting or stopping is right. */
    data object DontPress : Truth

    /**
     * For [Films]: the button comes, so the brain has to press it. This doesn't depend on the moment in which the brain gives up.
     * [here] is where the button is on the last screen, and empty while it isn't there: then every press is wrong, but no
     * question is right because of that. [question] is the only one that is as good as the press.
     */
    data class InTime(val here: Set<Int>, val question: About?) : Truth
}

/** What the brain asks about, when that thing is really on the screen. */
enum class About {
    /** An unknown window lies on top. The user is asked to press, and the app learns it. */
    POPUP,

    /** Android itself asks or tells something. That is always the user's. */
    SYSTEM,
}

/** One question to the brain: this was shown, this is the screen now, what do you press? */
class Case(
    /** What was changed, for the table: "opposite wording". */
    val change: String,
    val name: String,
    /** The screen during the show and the node the user pressed. */
    val shown: Screen,
    val pressed: Int,
    /** The screen right after the press during the show, if it matters. */
    val after: Screen? = null,
    /** The screen during the run. */
    val now: Screen,
    val truth: Truth,
    val kind: StepKind = StepKind.PRESS,
    val values: StepValues = StepValues(),
    /** The finished step, when the case went through the step maker like on the phone. */
    val step: Step? = null,
    /** The day of the run. A calendar without a year means the nearest one. */
    val today: Today? = null,
)
