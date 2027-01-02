package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Spot
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import java.time.LocalDate

/** Why a run can't start. Each one has its own message. */
enum class StartProblem { SERVICE_OFF, LOCKED, IN_CALL, SPLIT_SCREEN, NO_TOKENS, TOO_MANY_TODAY, NOT_INSTALLED, CHANGED_APP, BUSY }

enum class StopReason { USER, SCREEN_OFF, CALL, SERVICE_GONE, NO_PRESS, NO_ANSWER }

enum class FailReason { NOT_FOUND, NOT_OPENED, WRONG_CHAT, DANGER, OFF_LIMITS, HIDDEN, CANT_START, NOBODY }

/** Everything a run needs to know before it begins. */
class RunRequest(
    val task: Task,
    /** Texts that are asked each time, by step id. */
    val texts: Map<String, String> = emptyMap(),
    /** Start at this step instead of the first one. */
    val from: Int = 0,
    /** Stop before this step, because the user wants to show something there. */
    val until: Int = Int.MAX_VALUE,
    /** What already went out in a run that was stopped. */
    val sent: Set<String> = emptySet(),
    /** Counted down already, for example because its time had come. */
    val counted: Boolean = false,
    /** He knows that it went out today already, and wants it once more. */
    val again: Boolean = false,
)

/** Things to tell the user at the end. */
sealed interface RunNote {
    /** Was already on, already online. */
    data class Already(val step: Step) : RunNote

    /** It was pressed and nothing on the page changed, perhaps because it was chosen already. What comes after it was there, so it went on. */
    data class NoChange(val step: Step) : RunNote

    /** This person wasn't in the list. */
    data class Skipped(val name: String) : RunNote

    /** This wasn't the chat with this person, so nothing was sent. */
    data class WrongChat(val name: String) : RunNote

    /** There was already something written in the field for this person. */
    data class Occupied(val name: String) : RunNote

    /** This person got the same today already, from the user himself. */
    data class HasIt(val name: String) : RunNote

    /** Nobody can write in this chat today, because the person is blocked or only some may write there. */
    data class Blocked(val name: String) : RunNote

    /** The app said afterwards that the message for this person didn't go out. */
    data class NotSent(val name: String) : RunNote

    /** The message for this person waits for the network, or the app never said that it is out. It may still go out by itself. */
    data class Waiting(
        val name: String,
        /** The app said something about it that it didn't say in the show, and nobody can tell what that means. */
        val isUnsure: Boolean = false,
    ) : RunNote
}

sealed interface RunResult {
    /** Steps the app did itself. That many tokens it costs, unless the run failed. */
    val steps: Int
    val notes: List<RunNote>
    val millis: Long

    /** Keys of the things that were sent, posted, called or deleted. They must not happen twice. */
    val sent: Set<String>

    data class Done(override val steps: Int, override val notes: List<RunNote>, override val millis: Long, override val sent: Set<String>) : RunResult
    data class Stopped(
        val reason: StopReason,
        val at: Int,
        override val steps: Int,
        override val notes: List<RunNote>,
        override val millis: Long,
        override val sent: Set<String>,
    ) : RunResult
    data class Failed(
        val reason: FailReason,
        val problem: StartProblem?,
        val at: Int,
        val step: Step?,
        override val steps: Int,
        override val notes: List<RunNote>,
        override val millis: Long,
        override val sent: Set<String>,
    ) : RunResult
}

/** What the user is asked in the middle of a run. */
sealed interface Question {
    /** Numbers 1 to 3 on the screen. */
    data class Which(val step: Step, val nodes: List<Int>, val look: Look) : Question

    /** "Then press the right one yourself." */
    data class Show(val step: Step) : Question
    data object Popup : Question

    /** Nothing changed after "Send". Did it go out? Or, with [byUser]: his finger pressed something, and we couldn't see what. */
    data class DidItWork(val step: Step, val byUser: Boolean = false) : Question

    /** There is already text in this field. */
    data class FieldInUse(val step: Step, val node: Int) : Question

    /** The same words from today stand in this chat already. Send them once more? */
    data class SentToday(val step: Step, val node: Int) : Question

    /** [name] stands at the top, and in the show another one stood there: another team or shop with the same people. Go on there? */
    data class OtherPlace(val step: Step, val name: String) : Question
}

sealed interface RunState {
    data object Idle : RunState
    data object Checking : RunState
    data object AskingTexts : RunState
    data class Countdown(val left: Int) : RunState
    data class Finding(val i: Int) : RunState
    data class Pressing(val i: Int) : RunState
    data class Verifying(val i: Int) : RunState
    data class Asking(val i: Int, val question: Question) : RunState
    data class YourTurn(val i: Int, val reason: YourTurnReason, val node: Int?) : RunState
    data class Paused(val resume: RunState) : RunState
}

/** What the service tells the machine. */
sealed interface RunEvent {
    data class Start(
        val task: Task,
        val now: Long,
        val speed: Speed = Speed.NORMAL,
        /** Start at this step instead of the first one. */
        val from: Int = 0,
        /** Stop before this step, because the user wants to show something there. */
        val until: Int = Int.MAX_VALUE,
        /** Things that already went out today. They are left out. */
        val sent: Set<String> = emptySet(),
        val noTouch: Set<String> = emptySet(),
        /** The day where the phone is. One run, one day: it stays the same when midnight comes in between. */
        val today: LocalDate? = null,
        /** He said that everything shall go out once more, so nobody asks him that in each chat. */
        val again: Boolean = false,
        /** Android itself calls this app a game. */
        val isGame: (String) -> Boolean = { false },
    ) : RunEvent
    data class Checked(val problem: StartProblem?) : RunEvent

    /** Texts that are asked each time, by step id. */
    data class Texts(val values: Map<String, String>) : RunEvent
    data object Tick : RunEvent
    data class Looked(val look: Look, val now: Long) : RunEvent

    /** @property why what was different in the last moment, never a word from the screen */
    data class Acted(val how: Outcome, val now: Long, val why: String? = null) : RunEvent

    /** Number 0 to 2, or null for "none of them". */
    data class Chosen(val number: Int?, val now: Long) : RunEvent
    data class UserPressed(val look: Look, val node: Int, val now: Long) : RunEvent

    /** The user pressed something, and nobody knows what. */
    data class Missed(val now: Long) : RunEvent
    data class Answered(val yes: Boolean, val now: Long) : RunEvent

    /** @param onPage false for a finger on our own bar. It can't have pressed anything of the app. */
    data class Touched(val now: Long, val onPage: Boolean = true) : RunEvent
    data class GoOn(val now: Long) : RunEvent
    data class Stop(val now: Long, val reason: StopReason = StopReason.USER) : RunEvent
}

/** How an action ended. */
enum class Outcome {
    DONE,

    /** The button wasn't the same any more in the last moment, or a rule forbids it. Nothing was pressed. */
    CHANGED,

    /** The app didn't take the press. Nothing happened. */
    REFUSED,

    /** Nobody answered in time. The app may still do it, so it counts as done until the page says otherwise. */
    UNSURE,

    /** The user touched the screen at the same time. */
    CANCELLED,

    /** Only a real finger can do it at the moment. Nothing was pressed, and it is the user's turn. */
    HIS,
}

/** The only things a run can do in other apps. */
sealed interface Action {
    data class Open(val packageName: String, val atStart: Boolean) : Action

    /** @property at where in it, from 0 to 1. Only a slider wants to know: one end of it is quiet and the other one loud. */
    data class Press(val node: Int, val hold: Boolean, val byFinger: Boolean, val at: Pair<Float, Float>? = null, val twice: Boolean = false) : Action
    data class Write(val node: Int, val text: String) : Action
    data class Enter(val node: Int) : Action

    /** @property stood so long the finger stays there. Null for a short press. */
    data class PressPlace(val x: Float, val y: Float, val twice: Boolean = false, val stood: Long? = null) : Action {
        fun way(width: Int, height: Int): List<Pair<Float, Float>> = listOf(x * width to y * height)
    }

    /**
     * With [toX] and [toY] it pulls something from one place to another, as in a game. Without them it only throws the page on.
     * @property stood so long the finger rests before it goes
     * @property via where it comes by on its way, for everything that isn't a straight line
     */
    data class SwipeOver(
        val swipe: Swipe,
        val x: Float,
        val y: Float,
        val toX: Float? = null,
        val toY: Float? = null,
        val millis: Long? = null,
        val stood: Long? = null,
        val via: List<Spot> = emptyList(),
    ) : Action {
        /** Where the finger goes: far enough to throw the page, from where it started during the show. */
        fun way(width: Int, height: Int): List<Pair<Float, Float>> {
            if (toX != null && toY != null) return listOf(x * width to y * height) + via.map { it.x * width to it.y * height } + (toX * width to toY * height)
            val atX = (x * width).coerceIn(width * 0.1f, width * 0.9f)
            val atY = (y * height).coerceIn(height * 0.2f, height * 0.8f)
            val from = when (swipe) {
                Swipe.UP -> atX to maxOf(atY, height * 0.7f)
                Swipe.DOWN -> atX to minOf(atY, height * 0.3f)
                Swipe.LEFT -> maxOf(atX, width * 0.8f) to atY
                Swipe.RIGHT -> minOf(atX, width * 0.2f) to atY
            }
            val to = when (swipe) {
                Swipe.UP -> from.first to from.second - height * 0.45f
                Swipe.DOWN -> from.first to from.second + height * 0.45f
                Swipe.LEFT -> from.first - width * 0.6f to from.second
                Swipe.RIGHT -> from.first + width * 0.6f to from.second
            }
            return listOf(from, to)
        }

        /** The same swipe a little further on, in case that something lies on the way that must not be touched. */
        val beside: List<SwipeOver>
            get() = if (toX != null) {
                emptyList()
            } else {
                when (swipe) {
                    Swipe.UP, Swipe.DOWN -> listOf(0.5f, 0.3f, 0.7f, 0.15f, 0.85f).map { copy(x = it) }
                    Swipe.LEFT, Swipe.RIGHT -> listOf(0.5f, 0.35f, 0.65f, 0.25f, 0.75f).map { copy(y = it) }
                }
            }
    }

    /**
     * Holds something until it comes along and brings it somewhere else, without letting go on the way.
     * @property onto what it is put down on. Null when only the place counts
     * @property from where in the thing the finger holds it, from 0 to 1
     * @property to the same in [onto], or on the page
     */
    data class Carry(
        val node: Int,
        val onto: Int?,
        val from: Pair<Float, Float>,
        val to: Pair<Float, Float>,
        val stood: Long? = null,
        val millis: Long? = null,
    ) : Action {
        fun way(look: Look): List<Pair<Float, Float>> {
            val s = look.screen
            val start = Carrying.inside(s.nodes[node].box, from)
            val end = onto?.let { Carrying.inside(s.nodes[it].box, to) } ?: (to.first * s.width to to.second * s.height)
            return listOf(start, end)
        }
    }
    data class Scroll(val node: Int, val forward: Boolean) : Action
    data object Back : Action
    data object Home : Action
    data object HideKeyboard : Action
}

/** What is aimed at. */
val Action.node: Int? get() = when (this) {
    is Action.Press -> node
    is Action.Write -> node
    is Action.Enter -> node
    is Action.Carry -> node
    is Action.Scroll -> node
    else -> null
}

/** Is it aimed at something on the page? Then the page is read once more right before it. */
val Action.isAimed: Boolean
    get() = this is Action.Press || this is Action.Write || this is Action.Enter || this is Action.PressPlace || this is Action.SwipeOver ||
        this is Action.Carry

internal fun Action.on(n: Int?): Action = when {
    n == null -> this
    this is Action.Press -> copy(node = n)
    this is Action.Write -> copy(node = n)
    this is Action.Enter -> copy(node = n)
    this is Action.Carry -> copy(node = n)
    else -> this
}

/** What the machine wants from the service. */
sealed interface RunEffect {
    data object CheckStart : RunEffect
    data class AskTexts(val steps: List<FlatStep>) : RunEffect

    /** Show the number and send a [RunEvent.Tick] a second later. */
    data class Count(val left: Int) : RunEffect

    /** Read the screen after this time and send [RunEvent.Looked]. Replaces a look that is still planned. */
    data class LookIn(val millis: Long) : RunEffect

    /** Show the ring for [ring] milliseconds, check everything once more, do it, send [RunEvent.Acted]. */
    data class Act(val action: Action, val look: Look?, val step: Step?, val ring: Long = 0) : RunEffect
    data class Progress(val done: Int, val total: Int) : RunEffect
    data object StillLoading : RunEffect
    data class Ask(val question: Question) : RunEffect

    /** "I missed that one. Press it again." Only for what can be pressed again without harm. */
    data object MissedIt : RunEffect

    /**
     * Put a ring around the button and wait for the user.
     * @param news the sentence that stands at the button and didn't stand there in the show. Only to be read now, it is never kept.
     */
    data class YourTurn(val step: Step, val reason: YourTurnReason, val node: Int?, val look: Look?, val news: String? = null) : RunEffect
    data object Paused : RunEffect
    data object GoesOn : RunEffect

    /** The task learned something. */
    data class Save(val task: Task) : RunEffect
    data class Finish(val result: RunResult) : RunEffect
}
