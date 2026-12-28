package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Due
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState

/** What happened. */
sealed interface Event {
    /** The app came to the front. */
    data object Opened : Event

    data class Typed(val text: String) : Event

    /** A choice under a message. */
    data class Chose(val message: Long, val choice: Int) : Event

    /** A yellow stripe, in the chat or in the list of all tasks. */
    data class PressedTask(val taskId: String) : Event

    /** A line in a list of steps that asks for one ([Body.Steps.pick]). */
    data class PressedLine(val message: Long, val line: Int) : Event

    /** Monday is 1. */
    data class PressedDay(val message: Long, val day: Int) : Event

    /** A choice on a page. */
    data class Did(val act: Act) : Event

    /** The three dots were pressed, and the app pressed them again. */
    data object Practised : Event

    // The list of chats. A [Back] comes with the answer to whatever deletes something.
    data class OpenedChat(val chat: String) : Event
    data object NewChat : Event

    /** The chat of a task is called like the task, so this renames both. */
    data class RenamedChat(val chat: String, val name: String) : Event

    /** With its task, if it has one. Nobody is asked, because it can be brought back. */
    data class DeletedChat(val chat: String) : Event

    /** Undo. @property typed not with a press on the word, so the chat has to say that it is there again. */
    class TookBack(val back: Back, val typed: Boolean = false) : Event

    /** Nobody can bring it back any more. After a new start of the app, too, if [Memory.deleted] says that something was open. */
    data object DeletedForGood : Event

    /** On the disclosure page. Leaving it in any other way is a no. */
    data class Decided(val agreed: Boolean) : Event

    data object SwitchedOn : Event

    /** Whoever did it. The chat knows if it was asked to. */
    data object SwitchedOff : Event

    /** The user turned it off with the switch in our settings. That is a press on its own word, so nobody asks again. */
    data object TurnedOff : Event

    class ShowEnded(val shown: Shown) : Event

    class RunEnded(val request: RunRequest, val result: RunResult) : Event

    /** What the timetable says right now. */
    data class TimeCame(val start: List<Due>, val ask: List<Due>, val missed: List<Due>) : Event

    /**
     * To [Effect.CountDown] or [Effect.AskTime].
     * @property run false for "Not today".
     * @property counted nobody pressed anything, the countdown is over. That is a yes only as long as its time still stands.
     */
    data class TimeAnswered(val taskIds: List<String>, val run: Boolean, val counted: Boolean = false) : Event

    /**
     * Google Play confirmed it.
     * @property plusRenews somebody has Forever, and Plus still goes on every month.
     */
    data class Bought(val tier: Tier, val plusRenews: Boolean = false) : Event
    data object PaymentPending : Event

    /** Google Play doesn't answer, though the user wanted something from it. */
    data object StoreOff : Event

    /** "I already have a purchase", but there is none. */
    data object NothingBought : Event
    data object PlanEnded : Event

    /**
     * Tasks from a file. The user saw their steps before.
     * @property plans their times, by the ids the tasks have here. They stay switched off: nothing from a file starts by itself.
     */
    data class Loaded(val tasks: List<Task>, val plans: List<TimePlan> = emptyList()) : Event
    data class FileFailed(val why: FileProblem) : Event

    /** @property leftOut so many tasks didn't fit into the file. */
    data class FileSaved(val leftOut: Int = 0) : Event

    /** The phone couldn't write what was changed. It may come again with every try. */
    data object NotSaved : Event

    /**
     * After a start a part of what was saved couldn't be read any more. What is still there is in the [World].
     * @property all nothing is left. The rest doesn't matter then.
     * @property times at least one task doesn't run at its time any more.
     */
    data class Lost(val all: Boolean, val tasks: Int = 0, val times: Boolean = false, val settings: Boolean = false) : Event
}

enum class FileProblem {
    PASSWORD,
    BROKEN,

    /** Made by a newer version of the app. */
    NEWER,
}

/** What the rest of the app has to do now, in this order. */
sealed interface Effect {
    /** Watch the user. Answer with [Event.ShowEnded]. */
    class Show(val request: ShowRequest) : Effect

    /** Answer with [Event.RunEnded]. */
    class Run(val request: RunRequest) : Effect

    /** Save a new or changed task. */
    data class Keep(val task: Task) : Effect

    /** Delete a task and everything that belongs to it, also its chat. A chat without a task is deleted like this, too. */
    data class Forget(val taskId: String) : Effect

    /** Undo [Forget]. */
    data class Bring(val taskId: String) : Effect

    /** Somebody typed "undo". Only the app has the [Back]. Tell [Event.TookBack] right away, before anything else. */
    data object TakeBack : Effect

    /** A task has at most one time, so this replaces an older one. */
    data class SetTime(val plan: TimePlan) : Effect
    data class RemoveTime(val taskId: String) : Effect
    data class Remember(val run: RunRecord) : Effect
    data class SaveTokens(val state: TokenState) : Effect
    data class Open(val page: Page, val taskId: String? = null) : Effect

    /** The chat has something to ask while another app is in front. Give the user a moment to see how the run ended. */
    data object ComeBack : Effect

    /** The bar "“Morning” starts in 10" with "Now" and "Not today". Answer with [Event.TimeAnswered], also when the count is over. */
    data class CountDown(val taskId: String) : Effect

    /** "It's time for “Morning”. Run it?", one question for all of them. On top of other apps, or as a quiet notification. */
    data class AskTime(val taskIds: List<String>) : Effect
    data class Change(val settings: Settings) : Effect

    /** The page of the phone where the service is switched on, as close to our switch as this phone allows. */
    data object OpenAccessibility : Effect
    data object OpenAppInfo : Effect

    /** The service switches itself off. */
    data object SwitchOff : Effect
    data object AskNotifications : Effect

    /** Google Play's own window comes up and asks. Answer with [Event.Bought], [Event.PaymentPending] or [Event.StoreOff]. */
    data class Buy(val tier: Tier) : Effect

    /** Answer with [Event.Bought], [Event.NothingBought] or [Event.StoreOff]. */
    data object Restore : Effect
    data object OpenSubscriptions : Effect
}
