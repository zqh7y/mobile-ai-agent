package com.zqh7y.showonce.model

import kotlinx.serialization.Serializable

@Serializable
enum class StepKind {
    OPEN_APP,
    PRESS,
    HOLD,
    SET_SWITCH,
    TYPE,
    ENTER,
    PICK_IN_LIST,
    PICK_DATE,
    SWIPE,
    PRESS_PLACE,
    BACK,
    HOME,
    YOUR_TURN,
}

/** Who does the step. */
@Serializable
enum class Doer { APP, USER }

/** Why a step belongs to the user. */
@Serializable
enum class YourTurnReason { MONEY, PASSWORD, CODE, DELETE_ACCOUNT, SYSTEM_DIALOG, LOCK, EMERGENCY, HEALTH, CHOSEN, KEYBOARD }

@Serializable
enum class Swipe { UP, DOWN, LEFT, RIGHT }

/** A place on the page, 0 to 1. */
@Serializable
data class Spot(val x: Float, val y: Float)

/** What belongs to a step besides the button. Only the fields its kind needs are filled. */
@Serializable
data class StepValues(
    /** OPEN_APP: the app to open. */
    val appPackage: String? = null,
    val appName: String? = null,
    /** TYPE: the text, or null when the user is asked before every run. */
    val text: String? = null,
    val askText: Boolean = false,
    /** TYPE: the field was empty during the show. If there is text in it now, it belongs to the user. */
    val intoEmpty: Boolean = false,
    /** SET_SWITCH: the wanted position. Null means flip it. */
    val switchOn: Boolean? = null,
    /** PICK_IN_LIST: always this name, or whatever is at this position. PRESS: the same for a button in a row, but only when [Step.first] says so. */
    val byPosition: Boolean = false,
    /** PICK_DATE: a fixed date (ISO), or null for "always today". */
    val date: String? = null,
    /** PICK_DATE: how the day was written, for example "25". */
    val dateLabel: String? = null,
    val swipe: Swipe? = null,
    /** PRESS_PLACE and SWIPE: where, 0 to 1. HOLD: the same, when what was held was brought somewhere else. */
    val x: Float? = null,
    val y: Float? = null,
    /**
     * SWIPE: where the finger left the drawing again. Null when it only threw the page on: then any swipe that way will do.
     * HOLD: where it let go of what it held. Null when it stayed where it was.
     */
    val toX: Float? = null,
    val toY: Float? = null,
    /** SWIPE and HOLD: how long the finger took from there to there. */
    val millis: Long? = null,
    /** PRESS_PLACE, and a SWIPE from place to place: the page lay on its side, wider than high. A place means nothing on a page that stands. Null when nobody noted it. */
    val isWide: Boolean? = null,
    /** PRESS and PRESS_PLACE: two short presses, quickly, like for a heart on a film. */
    val twice: Boolean = false,
    val yourTurn: YourTurnReason? = null,
    /** OPEN_APP: the certificate of the app, so that a fake one is noticed. Null when it isn't known yet. */
    val signer: String? = null,
    /** SWIPE and HOLD: so long the finger stood still before it moved on. Null when it moved at once. PRESS_PLACE: so long it was held there. */
    val stood: Long? = null,
    /** SWIPE: where the finger came by between the first place and the last. Empty when it went straight. */
    val way: List<Spot> = emptyList(),
) {
    companion object {
        /** So many places tell any drawing well enough, the first and the last one included. */
        const val MOST_SPOTS = 24
    }
}

/** How long this step took during the show. The app waits three times as long before it asks. */
@Serializable
data class WaitProfile(val shownMillis: Long = 0)

/** What happened right after the press during the show. */
@Serializable
data class Expected(
    val newScreen: Boolean = false,
    /** Anything at all changed on the screen. If not, nothing is expected in a run either. */
    val anyChange: Boolean = false,
    /** Something moved, but no word and no state on the page became another one: a frame around "Week" in place of "Month". */
    val silent: Boolean = false,
    val screen: ScreenPrint? = null,
    val title: Long? = null,
    /** What came on the same page with the press, as hashes. Stands it there already, the page is the way he wants it. */
    val shows: Set<Long> = emptySet(),
    /** What went from the same page with the press. Null when nobody knows, or when a number changed: that says nothing about the next day. */
    val hides: Set<Long>? = null,
)

/** A mark the app learned when the user showed the right button during a run. */
@Serializable
data class LearnedMark(val mark: Mark, val learnedAt: Long, val worked: Int = 0, val lastUsed: Long = 0)

/** When he was asked for one of a list that is called by its day or number, he took the one at the top. */
@Serializable
data class FirstRow(
    /** One for each day, and each time something else. */
    val answers: List<FirstAnswer> = emptyList(),
    /** The newest stands on top. Null as long as nobody knows. */
    val falls: Boolean? = null,
    /** Since then the first one is meant, whatever it is called. 0 as long as it isn't sure. */
    val since: Long = 0,
) {
    companion object {
        /** So many days it takes. */
        const val ENOUGH = 2
    }
}

/**
 * The page spoke of money or of something that goes away for good, and the app can't tell if this button has to do with it. Only the user
 * can. All of these are hashes of the signs on the page, like "price", and never the words of the page themselves.
 */
@Serializable
data class Doubt(
    /** Nobody has said anything about these yet, or he said that he presses it himself. With one of them on the page the app never presses. */
    val open: Set<Long> = emptySet(),
    /**
     * He said that the button neither pays nor deletes. That holds for these signs, and not for a new one. "Looked at during the show" is
     * here, too: then the app itself found nothing.
     */
    val fine: Set<Long> = emptySet(),
    /** He was asked about the open ones. */
    val asked: Boolean = false,
)

/** @param day days since 1970 */
@Serializable
data class FirstAnswer(val day: Long, val name: String)

@Serializable
data class Step(
    val id: String,
    val kind: StepKind,
    val mark: Mark? = null,
    val learned: List<LearnedMark> = emptyList(),
    val values: StepValues = StepValues(),
    val wait: WaitProfile = WaitProfile(),
    val expected: Expected = Expected(),
    val doer: Doer = Doer.APP,
    /** Hears no presses of other apps, only a finger. The app found out during a run. */
    val byFinger: Boolean = false,
    /** Only when the same thing pops up. Otherwise it is skipped. */
    val sometimes: Boolean = false,
    /** Sends, posts, orders, calls or deletes. Never pressed twice. */
    val once: Boolean = false,
    /** Belongs to the group with this id. */
    val group: String? = null,
    /** Only between two people of a group, not after the last one: going back to the list. */
    val between: Boolean = false,
    /** Typed or sent to this person. Only done when the name is in the title of the open chat. */
    val person: String? = null,
    /** When the app learned this step during a run, or 0 when it was shown. */
    val learnedAt: Long = 0,
    /** Learned from his answers during runs. When he said it himself after a show, only [StepValues.byPosition] is set. */
    val first: FirstRow? = null,
    /** Null when the page never said anything that has to be asked about. */
    val doubt: Doubt? = null,
    /** HOLD: what the thing in the finger was put down on. Null when nothing with a name lay there, and then only the place counts. */
    val onto: Mark? = null,
) {
    /** Something was held until it came along, and then it was brought somewhere else. */
    val isCarried: Boolean get() = kind == StepKind.HOLD && values.toX != null && values.toY != null

    companion object {
        const val MAX_LEARNED = 3

        /** As [person]: whoever is in the row that was pressed just before. */
        const val THE_ROW = "*"
    }
}

/** One person (or row) a group of steps is done for. The maps go from the id of a shared step to what differs. */
@Serializable
data class Member(
    val name: String,
    val marks: Map<String, Mark> = emptyMap(),
    val learned: Map<String, List<LearnedMark>> = emptyMap(),
    val texts: Map<String, String> = emptyMap(),
    /** Whose name has to be in the title when the step is done. */
    val people: Map<String, String> = emptyMap(),
)

private fun Member.fill(s: Step): Step = s.copy(
    mark = marks[s.id] ?: s.mark,
    learned = learned[s.id].orEmpty() + s.learned.filter { s.id !in marks },
    values = texts[s.id]?.let { s.values.copy(text = it) } ?: s.values,
    person = people[s.id],
)

/** The same few steps for several people: open Anna, write, send, back, open Ben, write, send, back. */
@Serializable
data class StepGroup(val id: String, val members: List<Member>)

/** One step the way it is really done: for a step of a group, with the row and the text of one person. */
data class FlatStep(val step: Step, val member: Int? = null) {
    /** Unique in a run, also for steps that are done once per person. */
    val key: String get() = if (member == null) step.id else "${step.id}/$member"
}

@Serializable
enum class TaskState { DRAFT, UNTESTED, WORKS }

@Serializable
data class Task(
    val id: String,
    val name: String,
    val steps: List<Step>,
    val groups: List<StepGroup> = emptyList(),
    val state: TaskState = TaskState.DRAFT,
    val created: Long = 0,
    val changed: Long = 0,
    /** Makes the hashes of this task different from every other task and phone. */
    val salt: String = "",
    /** The first run is slow so that the user can follow it. */
    val hasRun: Boolean = false,
    /** Loaded from a file: careful and with a warning the first time. */
    val careful: Boolean = false,
) {
    /** Sends, posts or calls something: three-second countdown first, and at most 50 runs a day. */
    val warnBeforeRun: Boolean get() = steps.any { it.once }

    /** All steps in the order they are done, every person of a group one after the other. */
    val flat: List<FlatStep> get() {
        val out = ArrayList<FlatStep>()
        var i = 0
        while (i < steps.size) {
            val group = steps[i].group?.let { id -> groups.firstOrNull { it.id == id } }
            if (group == null) {
                out += FlatStep(steps[i++])
                continue
            }
            val shared = steps.drop(i).takeWhile { it.group == group.id }
            group.members.forEachIndexed { n, m ->
                for (s in shared) if (!s.between || n < group.members.lastIndex) out += FlatStep(m.fill(s), n)
            }
            i += shared.size
        }
        return out
    }

    companion object {
        const val MAX_STEPS = 80
    }
}
