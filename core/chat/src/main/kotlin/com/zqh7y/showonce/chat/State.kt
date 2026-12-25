package com.zqh7y.showonce.chat

import com.zqh7y.showonce.tokens.Moment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The whole conversation. Stored after every event, so it goes on where it was when Android ended the app. */
@Serializable
data class Chat(
    /** The oldest first. */
    val messages: List<Message> = emptyList(),
    val memory: Memory = Memory(),
)

/** Everything the chat has to know besides the messages. Only the conversation itself reads and changes it. */
@Serializable
data class Memory(
    /** Numbers are counted and never used twice. */
    val lastMessage: Long = 0,
    /** The newest message somebody can have read. */
    val seen: Long = 0,
    val lastTask: Int = 0,
    /** When the user was here last, or was called here. After half an hour the chat starts fresh. */
    val lastUsed: Long = 0,
    /** The version of the terms the user went on with. */
    val terms: Int = 0,
    val power: Power = Power.NEVER,
    /** Since when it is on, or since Android started the app the last time. */
    val onSince: Long = 0,
    /** What the next typed words are, if they aren't a command. */
    val waiting: Waiting? = null,
    /** The message that asks for them. */
    val question: Long = 0,
    /** The task that was just shown, as long as there are questions about it. */
    val setup: Setup? = null,
    /** What the show or run that is going on is for. */
    val errand: Errand? = null,
    /** When it began. */
    val busySince: Long = 0,
    /** Where the last run ended. For a while that page is still open. */
    val ended: Ended? = null,
    /** Runs that ended too early after something went out, one for each task. */
    val unfinished: List<Unfinished> = emptyList(),
    /** Planned times that have come and aren't answered yet. */
    val due: List<Turn> = emptyList(),
    /** Timed tasks the user said yes to. Each waits until the one before it is done. */
    val queue: List<String> = emptyList(),
    /** Something was said that has to be seen as soon as the last run is over. */
    val owes: Boolean = false,
    /** The task that was talked about last. "Every day at 8" means this one. */
    val topic: String? = null,
    /** Things that are said only once. */
    val told: Set<Text> = emptySet(),
    /** Tasks from a file whose steps were shown before their first run. */
    val warned: Set<String> = emptySet(),
    val askedToNotify: Boolean = false,
    /** When it was said the last time that the phone couldn't write. */
    val notSavedAt: Long = 0,
    /** Plus was bought here. It has to be cancelled when somebody buys Forever as well. */
    val hasPlus: Boolean = false,
)

/** What the chat knows about the switch of the service. */
@Serializable
enum class Power {
    /** The user hasn't agreed yet, or said no. */
    NEVER,

    /** The user agreed and is looking for the switch. */
    WAITING,
    ON,

    /** The user turned everything off. */
    PAUSED,

    /** The phone switched it off. */
    LOST,
}

@Serializable
sealed interface Waiting {
    @Serializable
    @SerialName("name")
    data class NewName(val taskId: String) : Waiting

    @Serializable
    @SerialName("text")
    data class NewText(val taskId: String, val stepId: String) : Waiting

    /** Texts that are asked before a run, one after the other. */
    @Serializable
    @SerialName("run")
    data class RunTexts(val wish: RunWish) : Waiting

    @Serializable
    @SerialName("time")
    data class Time(val taskId: String, val wish: TimeWish) : Waiting
}

/** A run stopped in front of this step. */
@Serializable
data class Ended(val taskId: String, val stepId: String, val at: Long)

/**
 * The time of a task has come.
 * @property day it was planned for (ISO).
 * @property asks it needs a yes first, because it is late or needs a text.
 * @property told when the user was told the last time, with a countdown or a question. 0 is not yet.
 */
@Serializable
data class Turn(val taskId: String, val day: String, val asks: Boolean, val told: Long = 0)

/** A run that is wanted but hasn't begun. */
@Serializable
data class RunWish(
    val taskId: String,
    /** By step id. */
    val texts: Map<String, String> = emptyMap(),
    val from: Int = 0,
    /** What went out in the run before, and must not go out again. */
    val sent: Set<String> = emptySet(),
    /** There was a countdown already. */
    val counted: Boolean = false,
)

/** @property ask ids of the steps with a question that is still open. */
@Serializable
data class Setup(
    val taskId: String,
    val ask: List<Ask> = emptyList(),
    /** False when steps were only added or replaced: then the task has its name already. */
    val isNew: Boolean = true,
)

/** One question about one step. */
@Serializable
data class Ask(val stepId: String, val about: About)

@Serializable
enum class About { DELETE, TEXT, ROW, DATE, SWITCH }

@Serializable
sealed interface Errand {
    /** Something new is shown. */
    @Serializable
    @SerialName("new")
    data class New(val taskId: String, val salt: String) : Errand

    /**
     * New steps for a task that exists: instead of the step [stepId], or behind it.
     * @property stepId null is the end of the task.
     * @property walked the app goes to that place first. So many steps of [com.zqh7y.showonce.model.Task.steps] it does itself.
     * @property there a run ended right there, and the app still shows that page.
     * @property showing it has arrived, and now the user shows.
     */
    @Serializable
    @SerialName("change")
    data class Change(
        val taskId: String,
        val stepId: String?,
        val instead: Boolean,
        val walked: Int = 0,
        val there: Boolean = false,
        val showing: Boolean = false,
    ) : Errand

    /** @property first a try that costs nothing. */
    @Serializable
    @SerialName("run")
    data class Run(val wish: RunWish, val began: Began, val first: Boolean) : Errand
}

/** The moment a run began, for counting tokens. */
@Serializable
data class Began(val clock: Long, val sinceBoot: Long, val boot: Int) {
    constructor(m: Moment) : this(m.clock, m.sinceBoot, m.boot)

    val moment: Moment get() = Moment(clock, sinceBoot, boot)
}

/**
 * A run that ended before its last step.
 * @property wish with everything that went out until now.
 * @property at the step it couldn't do any more, counted as in [com.zqh7y.showonce.brain.run.RunRequest.from].
 */
@Serializable
data class Unfinished(val wish: RunWish, val at: Int, val ended: Long, val day: String)
