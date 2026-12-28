package com.zqh7y.showonce.chat

import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.tokens.Moment
import com.zqh7y.showonce.tokens.Tier
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Everything that was ever said, in all chats. Stored after every event, so it goes on where it was when Android ended the app. */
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
    /** When that was, by the clock of the phone. */
    val termsAt: Long = 0,
    val power: Power = Power.NEVER,
    /** Since when it is on, or since Android had ended it and started it again. That the phone itself was off doesn't matter. */
    val onSince: Long = 0,
    /** The start of the phone at which the service was there the last time. */
    val onBoot: Int? = null,
    /** What the next typed words are, if they aren't a command. */
    val waiting: Waiting? = null,
    /** The message that asks for them. */
    val question: Long = 0,
    /** The message whose word led to the practice. "Again" on that page itself is no word of the chat. */
    val practice: Long = 0,
    /** The task that was just shown, as long as there are questions about it. */
    val setup: Setup? = null,
    /** What the show or run that is going on is for. */
    val errand: Errand? = null,
    /** When it began. */
    val begun: Began? = null,
    /** Where the last run ended. For a while that page is still open. */
    val ended: Ended? = null,
    /** Runs of today that didn't come to their end, one for each task. */
    val unfinished: List<Unfinished> = emptyList(),
    /** The last note about a run that is known to be over. On a full phone the app can't throw it away at once. */
    val noted: Noted? = null,
    /** Planned times that have come and aren't answered yet. */
    val due: List<Turn> = emptyList(),
    /** Timed tasks the user said yes to. Each waits until the one before it is done. */
    val queue: List<String> = emptyList(),
    /** Something was said that has to be seen as soon as the last run is over. */
    val owes: Boolean = false,
    /** The task the user ran last. "Again" means this one. Null when something ran by the clock since then. */
    val topic: String? = null,
    /** Things that are said only once. */
    val told: Set<Text> = emptySet(),
    /** Tasks from a file whose steps were shown before their first run. */
    val warned: Set<String> = emptySet(),
    val askedToNotify: Boolean = false,
    /** When it was said the last time that the phone couldn't write. */
    val notSavedAt: Long = 0,
    /** What Google Play has confirmed the last time. When something ends, only this says what it was. */
    val has: Tier = Tier.FREE,
    /** The chat that is open. What is typed belongs to it. */
    val open: String = GENERAL,
    /** By chat, the newest message somebody can have read. Before there were several chats, [seen] said it for all of them. */
    val read: Map<String, Long> = emptyMap(),
    /** Where to find what the user still has to see, see [owes]. */
    val owesIn: String = GENERAL,
    /** What the user calls chats that have no task yet. */
    val names: Map<String, String> = emptyMap(),
    /** What tasks were called before. It may still stand in other chats, and has to go when the task goes. */
    val called: Map<String, Set<String>> = emptyMap(),
    /** This was deleted, and can still be brought back. */
    val deleted: Deleted? = null,
)

/**
 * @property name of its task. It may still stand in other chats.
 * @property before what it was called earlier.
 */
@Serializable
data class Deleted(val chat: String, val name: String?, val before: Set<String> = emptySet())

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

    /** @property doubt a word like "stop" was typed, and now it is asked whether that is the text. */
    @Serializable
    @SerialName("text")
    data class NewText(val taskId: String, val stepId: String, val doubt: String? = null) : Waiting

    /** Texts that are asked before a run, one after the other. */
    @Serializable
    @SerialName("run")
    data class RunTexts(val wish: RunWish, val doubt: String? = null) : Waiting

    @Serializable
    @SerialName("time")
    data class Time(val taskId: String, val wish: TimeWish) : Waiting
}

/**
 * A run stopped in front of this step.
 * @property whom whose chat is open there, null when nobody knows.
 */
@Serializable
data class Ended(val taskId: String, val stepId: String, val at: Long, val whom: String? = null)

/**
 * The time of a task has come.
 * @property day it was planned for (ISO).
 * @property asks it needs a yes first, because it is late, needs a text or was asked about before.
 * @property told when the user was told the last time, with a countdown or a question. 0 is not yet. A countdown comes only once.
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
    /** The user said that everybody gets it once more today. */
    val again: Boolean = false,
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
enum class About { COSTS, DELETE, TEXT, ROW, DATE, SWITCH }

@Serializable
sealed interface Errand {
    /** Something new is shown. @property from the chat in which that began. */
    @Serializable
    @SerialName("new")
    data class New(val taskId: String, val salt: String, val from: String = GENERAL) : Errand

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
    data class Run(val wish: RunWish, val first: Boolean) : Errand
}

/** The moment something began, by the clock and by the time since the phone was started. */
@Serializable
data class Began(val clock: Long, val sinceBoot: Long, val boot: Int) {
    constructor(m: Moment) : this(m.clock, m.sinceBoot, m.boot)

    val moment: Moment get() = Moment(clock, sinceBoot, boot)
}

/**
 * What was written down about a run that is over.
 * @property at when that became clear. After a new start the same note can be news, if the memory is older than the note.
 */
@Serializable
data class Noted(val far: SoFar, val at: Began)

/**
 * A run that ended before its last step, maybe even before anything went out.
 * @property wish with everything that went out until now.
 * @property at the step it couldn't do any more, counted as in [com.zqh7y.showonce.brain.run.RunRequest.from].
 * @property unsure a part of what went out: the phone died right then, so nobody knows whether it really did.
 * @property boot the start of the phone at which that was.
 * @property earlier the ends of the runs that this one has gone on from. If somebody has set the clock back since, their day
 * comes once more.
 */
@Serializable
data class Unfinished(
    val wish: RunWish,
    val at: Int,
    val ended: Long,
    val day: String,
    val unsure: Set<String> = emptySet(),
    val boot: Int? = null,
    val earlier: List<End> = emptyList(),
) {
    val ends: List<End> get() = earlier + End(ended, day, boot)
}

/**
 * When a run ended.
 * @property day by the clock of the phone (ISO).
 * @property boot the start of the phone at which that was.
 */
@Serializable
data class End(val at: Long, val day: String, val boot: Int? = null)
