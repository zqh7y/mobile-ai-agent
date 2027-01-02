package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.StepLine
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Moment
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZonedDateTime

// ---- What is said ---------------------------------------------------------------------------------------------------

/** One value inside a text. */
@Serializable
sealed interface Arg {
    val slot: Slot

    @Serializable
    @SerialName("name")
    data class Name(val text: String) : Arg {
        override val slot get() = Slot.NAME
    }

    @Serializable
    @SerialName("names")
    data class Names(val all: List<String>) : Arg {
        override val slot get() = Slot.NAMES
    }

    @Serializable
    @SerialName("number")
    data class Number(val n: Int) : Arg {
        override val slot get() = Slot.NUMBER
    }

    @Serializable
    @SerialName("count")
    data class Count(val n: Int) : Arg {
        override val slot get() = Slot.COUNT
    }

    /** Minutes after midnight. */
    @Serializable
    @SerialName("time")
    data class Time(val minute: Int) : Arg {
        override val slot get() = Slot.TIME
    }

    /** By the phone's clock. */
    @Serializable
    @SerialName("moment")
    data class At(val millis: Long) : Arg {
        override val slot get() = Slot.MOMENT
    }

    /** ISO, like 2026-12-25. */
    @Serializable
    @SerialName("day")
    data class Day(val date: String) : Arg {
        override val slot get() = Slot.DAY
    }

    /** Monday is 1, Sunday is 7. */
    @Serializable
    @SerialName("days")
    data class Days(val days: Set<Int>) : Arg {
        override val slot get() = Slot.DAYS
    }

    @Serializable
    @SerialName("price")
    data class Price(val text: String) : Arg {
        override val slot get() = Slot.PRICE
    }

    @Serializable
    @SerialName("step")
    data class OfStep(val line: StepLine) : Arg {
        override val slot get() = Slot.STEP
    }

    @Serializable
    @SerialName("app")
    data object App : Arg {
        override val slot get() = Slot.APP
    }

    @Serializable
    @SerialName("link")
    data class Link(val word: Text, val page: Page) : Arg {
        override val slot get() = Slot.LINK
    }
}

/** A text of the app together with everything that goes into it. */
@Serializable
data class Words(val text: Text, val args: List<Arg> = emptyList()) {
    constructor(text: Text, vararg args: Arg) : this(text, args.toList())

    init {
        require(args.map { it.slot } == text.slots) { "$text needs ${text.slots}, not ${args.map { it.slot }}" }
    }
}

enum class Who { APP, USER }

/** A task by name. It is still readable in an old message when the task is gone. */
@Serializable
data class TaskName(val id: String, val name: String)

/** What a message shows. */
@Serializable
sealed interface Body {
    /** @property small a side note in small type. */
    @Serializable
    @SerialName("said")
    data class Said(val words: Words, val small: Boolean = false) : Body

    /** The user wrote it. */
    @Serializable
    @SerialName("wrote")
    data class Wrote(val text: String) : Body

    /** Tasks as yellow stripes. Pressing one is [Event.PressedTask], "more" opens its page. */
    @Serializable
    @SerialName("stripes")
    data class Stripes(val tasks: List<TaskName>) : Body

    /**
     * The steps of a task in plain words.
     * @property pick one of them is asked for: pressing it is [Event.PressedLine].
     * @property picked the line that was pressed.
     */
    @Serializable
    @SerialName("steps")
    data class Steps(val taskId: String, val lines: List<TaskLine>, val pick: Boolean = false, val picked: Int? = null) : Body

    /** Tokens as pen strokes. Nothing but nulls: no limit. */
    @Serializable
    @SerialName("strokes")
    data class Strokes(val left: Int?, val of: Int?, val fullAt: Long?) : Body

    /** Seven days to switch on and off: [Event.PressedDay]. */
    @Serializable
    @SerialName("days")
    data class WeekDays(val days: Set<Int>) : Body
}

/** A circled word. @property acts pressing it makes the phone act, so it is filled with yellow. */
@Serializable
data class Choice(val word: Words, val act: Act, val acts: Boolean = false)

/** Kept for 30 days. */
@Serializable
data class Message(
    val id: Long,
    /** By the phone's clock. */
    val at: Long,
    val who: Who,
    val body: Body,
    val choices: List<Choice> = emptyList(),
    /** The number of the choice that was taken. */
    val chosen: Int? = null,
    /** Answered in another way, or its time is over. */
    val closed: Boolean = false,
    /** The chat it stands in: [GENERAL], or the id of a task. */
    val chat: String = GENERAL,
) {
    /** Can one of the choices (or lines, or days) still be pressed? */
    val isOpen: Boolean get() = chosen == null && !closed
}

// ---- What a choice does ---------------------------------------------------------------------------------------------

/** What the user decided about a step. */
@Serializable
enum class Answer {
    SAME_TEXT,
    ASK_TEXT,
    THIS_ROW,
    FIRST_ROW,
    SWITCH_ON,
    SWITCH_OFF,
    FLIP,
    THIS_DATE,
    TODAY,
    APP_PRESSES,
    USER_PRESSES,

    /** It pays or deletes, or he doesn't know. So he presses it himself. */
    COSTS,
    COSTS_NOTHING,
}

/**
 * Behind every choice, in the chat and on the pages of a task. It says everything that is needed to do it, so it still
 * works when the app was closed in between. Pages send it as [Event.Did].
 */
@Serializable
sealed interface Act {
    /** Only closes the question. */
    @Serializable
    @SerialName("nothing")
    data object Nothing : Act

    @Serializable
    @SerialName("open")
    data class Open(val page: Page, val taskId: String? = null) : Act

    /** "Do it in my real apps". */
    @Serializable
    @SerialName("real")
    data object GoReal : Act

    @Serializable
    @SerialName("turn_on")
    data object TurnOn : Act

    /** "It won't turn on". */
    @Serializable
    @SerialName("wont_turn_on")
    data object WontTurnOn : Act

    @Serializable
    @SerialName("app_info")
    data object OpenAppInfo : Act

    @Serializable
    @SerialName("pause_all")
    data object PauseAll : Act

    @Serializable
    @SerialName("clear")
    data object ClearChat : Act

    @Serializable
    @SerialName("help")
    data object Help : Act

    /** Show something new. */
    @Serializable
    @SerialName("show")
    data object Show : Act

    @Serializable
    @SerialName("show_again")
    data class ShowAgain(val taskId: String, val stepId: String) : Act

    /** Show something that comes after this step, or at the very end. */
    @Serializable
    @SerialName("add_after")
    data class AddAfter(val taskId: String, val stepId: String? = null) : Act

    /** An answer about one step: after the show, or later on the page of the task. */
    @Serializable
    @SerialName("settle")
    data class Settle(val taskId: String, val stepId: String, val answer: Answer) : Act

    /** The show was cut off, but this is all there is to it. */
    @Serializable
    @SerialName("keep")
    data class KeepSoFar(val taskId: String) : Act

    @Serializable
    @SerialName("keep_name")
    data class KeepName(val taskId: String) : Act

    /** Asks for a new name. */
    @Serializable
    @SerialName("ask_name")
    data class AskName(val taskId: String) : Act

    @Serializable
    @SerialName("rename")
    data class Rename(val taskId: String, val name: String) : Act

    @Serializable
    @SerialName("run")
    data class Run(val taskId: String) : Act

    /** Goes on with a run that ended too early. Nothing goes out a second time. */
    @Serializable
    @SerialName("go_on")
    data class GoOn(val taskId: String) : Act

    /** From the first step, even if a run today was cut short after something went out. */
    @Serializable
    @SerialName("start_over")
    data class StartOver(val taskId: String) : Act

    /** "Did that do what you wanted?" */
    @Serializable
    @SerialName("worked")
    data class Worked(val taskId: String, val yes: Boolean) : Act

    /** Asks which step went wrong. */
    @Serializable
    @SerialName("ask_step")
    data class AskStep(val taskId: String) : Act

    /**
     * "That was wrong": takes back what the user showed during a run.
     * @property at when it was learned, so that a second press doesn't take back the one before it too.
     */
    @Serializable
    @SerialName("unlearn")
    data class Unlearn(val taskId: String, val at: Long) : Act

    /** Shows the steps in the chat. */
    @Serializable
    @SerialName("steps")
    data class Steps(val taskId: String) : Act

    @Serializable
    @SerialName("ask_remove")
    data class AskRemove(val taskId: String, val stepId: String) : Act

    @Serializable
    @SerialName("remove")
    data class Remove(val taskId: String, val stepId: String) : Act

    /** @property name of somebody in the group [groupId]. */
    @Serializable
    @SerialName("ask_remove_person")
    data class AskRemovePerson(val taskId: String, val groupId: String, val name: String) : Act

    @Serializable
    @SerialName("remove_person")
    data class RemovePerson(val taskId: String, val groupId: String, val name: String) : Act

    /** Asks for another text for a step. */
    @Serializable
    @SerialName("ask_text")
    data class AskText(val taskId: String, val stepId: String) : Act

    /** Asks before it deletes. */
    @Serializable
    @SerialName("ask_delete")
    data class AskDelete(val taskId: String) : Act

    /** Only as the answer to a question that was just asked. */
    @Serializable
    @SerialName("delete")
    data class Delete(val taskId: String) : Act

    /** Asks when a task should run by itself. */
    @Serializable
    @SerialName("ask_when")
    data class AskWhen(val taskId: String) : Act

    /** Goes on setting a time with what is known so far. */
    @Serializable
    @SerialName("time")
    data class SetTime(val taskId: String, val wish: TimeWish) : Act

    @Serializable
    @SerialName("no_time")
    data class RemoveTime(val taskId: String) : Act

    /** Asks before it takes the time away, because that was only a guess. */
    @Serializable
    @SerialName("ask_no_time")
    data class AskNoTime(val taskId: String) : Act

    /** Says that this can't be done, and offers what comes next to it. */
    @Serializable
    @SerialName("cant")
    data class Cant(val taskId: String, val what: Limit, val minute: Int? = null) : Act

    /** The text was only a word like "stop", but the user means it. Which one it was says [Waiting]. */
    @Serializable
    @SerialName("write_it")
    data class WriteIt(val taskId: String) : Act

    /** Google Play asks before anything is paid. */
    @Serializable
    @SerialName("buy")
    data class Buy(val tier: Tier) : Act

    @Serializable
    @SerialName("restore")
    data object Restore : Act

    /** The page of Google Play where Plus is cancelled. */
    @Serializable
    @SerialName("subscriptions")
    data object OpenSubscriptions : Act
}

/** What somebody may ask for and nobody can do here. */
@Serializable
enum class Limit {
    EVERY_OTHER_DAY,
    ONE_DAY,

    /** "3 times", one after the other. */
    SEVERAL_TIMES,

    /** "At 8 and at 20", "every hour". A task has one time. */
    SEVERAL_A_DAY,
}

/** What is known so far about the time a task should run at. Whatever is still open is asked, one thing at a time. */
@Serializable
data class TimeWish(
    val repeat: Repeat? = null,
    /** Monday is 1. */
    val days: Set<Int> = emptySet(),
    /** Only for once (ISO). */
    val date: String? = null,
    /** Minutes after midnight. */
    val minute: Int? = null,
    /** "At 8" on a phone with a 12-hour clock: in the morning or in the evening? */
    val halfOpen: Boolean = false,
    /** "Every evening", and no time yet. The answer "8" will mean 20:00. */
    val part: DayPart? = null,
)

enum class DayPart { MORNING, AFTERNOON, EVENING, NIGHT }

enum class Page {
    CHAT,

    /** The three dots. */
    PRACTICE,
    DISCLOSURE,

    /** All tasks, with a search. */
    TASKS,

    /** One task. */
    TASK,
    TOKENS,
    PLANS,
    SETTINGS,
    SAVE,
    LOAD,
    REPORT,

    /** The disclosure text again. */
    WHAT_I_SEE,
    TERMS,
    PRIVACY,

    // Only from the settings.
    NO_TOUCH,
    ACCESSIBILITY,
    CONTACT,
    LICENCES,
}

// ---- What is known --------------------------------------------------------------------------------------------------

/** Why the phone doesn't let the user switch the service on. */
enum class Blocked {
    /** Installed from a file: Android wants an extra permission first. */
    RESTRICTED,

    /** Advanced Protection is on. */
    PROTECTED,

    /** Rules of a company. */
    WORK,
}

/** Phones that switch services off to save battery each have their own page against it. */
enum class Brand {
    OTHER,
    XIAOMI,
    SAMSUNG,

    /** And Honor. */
    HUAWEI,

    /** And Realme and OnePlus. */
    OPPO,
}

/** What Google Play sells at this moment, with its own words for the prices. */
data class Offers(val plus: String? = null, val forever: String? = null)

/** The facts at this moment. Nothing in this module looks at a clock or asks the phone itself. */
data class World(
    val now: ZonedDateTime,
    /** The same moment, for counting tokens. */
    val moment: Moment,
    /** A new random text each time. A new task takes it for its fingerprints. */
    val salt: String,
    /** With everything they learned until now. */
    val tasks: List<Task> = emptyList(),
    val plans: List<TimePlan> = emptyList(),
    val runs: List<RunRecord> = emptyList(),
    /** What was written down about a run that is still going on, or that never told how it ended because the phone died. */
    val far: SoFar? = null,
    val tokens: TokenState = TokenState(),
    val tier: Tier = Tier.FREE,
    /** Null when Google Play has no products. Then nothing is ever said about plans, prices or Plus. */
    val offers: Offers? = null,
    /** The service is switched on. */
    val on: Boolean = false,
    /**
     * When the service was connected the last time, counted like [Moment.sinceBoot]. A show or a run that began before that
     * is over, and one that began after that isn't, no matter when [Event.SwitchedOn] comes. Null when nobody knows.
     */
    val connected: Long? = null,
    /** As far as the app can know. */
    val blocked: Blocked? = null,
    val brand: Brand = Brand.OTHER,
    /** What the app speaks right now: English or Russian, never "like the phone". */
    val language: Language = Language.ENGLISH,
    val hours24: Boolean = true,
    /** In the region of this phone. Monday is 1. */
    val workDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val settings: Settings = Settings(),
    val mayNotify: Boolean = false,
    /** Version of the terms that belongs to this version of the app. */
    val terms: Int = 1,
    /** From this day on they count for whoever has accepted older ones. Null when they count already. */
    val termsFrom: LocalDate? = null,
)

/** What the conversation answers to an [Event]: the new state, and what the rest of the app has to do. */
class Reply(
    val chat: Chat,
    val effects: List<Effect> = emptyList(),
    /** Something was deleted. With this it can be brought back: [Event.TookBack]. Throw it away with [Event.DeletedForGood]. */
    val back: Back? = null,
)
