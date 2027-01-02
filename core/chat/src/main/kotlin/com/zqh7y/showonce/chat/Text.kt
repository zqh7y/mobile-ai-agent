package com.zqh7y.showonce.chat

import com.zqh7y.showonce.chat.Slot.APP
import com.zqh7y.showonce.chat.Slot.COUNT
import com.zqh7y.showonce.chat.Slot.DAY
import com.zqh7y.showonce.chat.Slot.DAYS
import com.zqh7y.showonce.chat.Slot.LINK
import com.zqh7y.showonce.chat.Slot.MOMENT
import com.zqh7y.showonce.chat.Slot.NAME
import com.zqh7y.showonce.chat.Slot.NAMES
import com.zqh7y.showonce.chat.Slot.NUMBER
import com.zqh7y.showonce.chat.Slot.PRICE
import com.zqh7y.showonce.chat.Slot.STEP
import com.zqh7y.showonce.chat.Slot.TIME

/** What goes into a gap of a text. The app writes each of them the way this phone does it. */
enum class Slot {
    /** A name or a text as it is, from the user or from another app. */
    NAME,

    /** "Anna, Ben and Mia" */
    NAMES,

    /** A number that doesn't change the words around it: "step 3". */
    NUMBER,

    /** A number that does: "1 step", "2 steps". At most one in a text, and always the first gap with a number. */
    COUNT,

    /** A time of the day: "8:00" or "8:00 AM". */
    TIME,

    /** A moment. Only the time when it is today, else with the day. */
    MOMENT,
    DAY,

    /** "Mon, Wed and Fri" */
    DAYS,

    /** The way Google Play writes it. */
    PRICE,

    /** A step in plain words. */
    STEP,

    /** The name of this app. */
    APP,

    /** A word inside a sentence that opens a page. */
    LINK,
}

/** Every sentence and every choice the chat can say. The words are in `chat.xml`, in two languages. */
enum class Text(vararg slots: Slot) {
    // ---- First start -------------------------------------------------------------------------------------
    HELLO,
    ACCEPT(LINK, LINK),
    TERMS_CHANGED(LINK),

    /** Some time before they count. */
    TERMS_CHANGE_ON(LINK, DAY),
    TERMS,
    PRIVACY_POLICY,
    TRY_IT,
    PRACTICE_ASK,
    PRACTICE_WATCH,
    PRACTICE_DONE,
    IN_MY_APPS,
    AGAIN,

    // The page Google reads word by word.
    DISCLOSURE_TITLE,
    DISCLOSURE_WHY(APP),
    DISCLOSURE_SHOW,
    DISCLOSURE_REPEAT,
    DISCLOSURE_REST,
    DISCLOSURE_STAYS(APP),
    AGREE,
    NOT_NOW,

    // ---- Switching on and off ---------------------------------------------------------------------------------------
    WAIT_FOR_SWITCH(APP),
    STILL_OFF,
    IT_WONT_TURN_ON,
    WONT_TURN_ON_HELP,
    ON_FIRST,
    IDEA_ALARM,
    IDEA_MESSAGE,
    IDEA_HOTSPOT,
    ON_AGAIN,
    DECLINED,
    TURN_ON,
    PRACTISE,
    RESTRICTED,
    OPEN_APP_INFO,
    PROTECTED,
    WORK_PHONE,
    NEEDS_SWITCH,
    SWITCHED_OFF,
    KEEP_ON,
    KEEP_ON_XIAOMI,
    KEEP_ON_SAMSUNG,
    KEEP_ON_HUAWEI,
    KEEP_ON_OPPO,
    PAUSE_ALL_Q,
    TURN_OFF,
    PAUSED_ALL,

    // ---- Home, help, small talk --------------------------------------------------------------------------
    HOME,
    HOME_EMPTY,
    SHOW_NEW,
    ALL_TASKS,
    MORE,
    YOUR_TASKS(COUNT),
    INPUT_HINT,
    UNKNOWN,
    HELP,
    HELP_EXAMPLES(NAME),
    HELP_WORD,

    /** "Is it on?" */
    IS_ON,

    /** "Thanks", "bye". */
    GLADLY,

    /** Somebody is angry. */
    SORRY,

    /** Two questions at once can't be answered. */
    ONE_BY_ONE,
    NOT_AI,
    PRIVACY,
    READ_ALL,
    CLEAR_Q,
    CLEAR,
    CLEARED,
    LANGUAGE_SET,
    LOOK_SET,
    HERE,
    SETTINGS_WORD,
    SAVE_WORD,
    LOAD_WORD,
    REPORT_WORD,
    REPORT_INTRO,
    YES,
    NO,
    OK,
    CANCEL,

    // ---- Which task? ------------------------------------------------------------------------------------------------

    /** Only the name itself, as a choice. */
    JUST_NAME(NAME),
    WHICH_TASK,

    /** Letters were guessed, and this one sends something. */
    DID_YOU_MEAN(NAME),
    NO_SUCH_TASK(NAME),

    /** Only the name was understood. */
    WHAT_WITH(NAME),

    /** Only once in a run, not "3 times". */
    ONCE_EACH,
    GONE,
    OUTDATED,

    // ---- Showing -----------------------------------------------------------------------------------------
    NOTHING_SEEN,
    NOTHING_KEPT,
    BANK,
    HIDDEN_SCREEN,
    DANGER_APP,
    TOO_LONG(NUMBER),
    CUT_OFF,
    END_LOST,
    NO_SENDING,
    SHOW_BROKE,
    SHOW_REST,
    KEEP_SO_FAR,
    THROW_AWAY,
    CUT_OFF_CHANGE,
    END_LOST_CHANGE,
    OTHER_RULES,

    // ---- After the show ----------------------------------------------------------------------------------
    GOT_IT(COUNT),
    Q_TEXT(NAME),
    SAME_TEXT,
    ASK_ME,
    Q_LIST(NAME),
    ALWAYS(NAME),
    THE_FIRST,
    Q_SWITCH_ON(NAME),
    Q_SWITCH_OFF(NAME),
    SWITCH_ON,
    SWITCH_OFF,
    FLIP,
    Q_DATE(DAY, DAY),
    ALWAYS_DAY(DAY),
    TODAY,
    Q_DELETE(NAME),
    Q_DELETE_NAMELESS,
    APP_PRESSES,
    USER_PRESSES,
    Q_COSTS(NAME),
    Q_COSTS_MANY(NAMES),
    Q_COSTS_NAMELESS,
    Q_COSTS_PLACES(COUNT),
    Q_COSTS_AND_PLACES(NAMES, COUNT),
    COSTS,
    COSTS_NOTHING,
    MONEY(NAME),
    MONEY_NAMELESS,
    NAME_IT(NAME),
    RENAME,
    NEW_NAME,
    NAME_TAKEN(NAME),
    NAME_SET(NAME),
    RENAME_Q(NAME, NAME),
    TRY,
    TRY_FREE,

    /** Whatever it sends, posts, calls or deletes really happens once more. */
    TRY_SENDS,
    RUN,
    LATER,
    OK_Q,
    SAVED,
    WHICH,

    // ---- A run and how it ended -------------------------------------------------------------------
    ASK_TEXT(NAME),
    ASK_TEXT_NAMELESS,

    /** "Stop" may be the text, or it may mean that nothing should be written at all. */
    WRITE_OR_CANCEL(NAME),
    WRITE_IT,
    FINISHED(COUNT),
    FINISHED_MINUTES(COUNT),
    ALREADY_ON(NAME),
    ALREADY_OFF(NAME),
    ALREADY(NAME),
    ALREADY_STEP(NUMBER),
    NO_CHANGE(NAME),
    NO_CHANGE_STEP(NUMBER),
    SKIPPED(NAME),
    SKIPPED_MANY(NAMES),
    WRONG_CHAT(NAMES),
    OCCUPIED(NAMES),

    /** There is no field in that chat today, for example because the person is blocked. */
    CANT_WRITE(NAMES),

    /** The user sent them the same himself today. */
    HAS_IT(NAMES),

    /** The app itself says that it didn't go out. */
    NOT_SENT(NAMES),

    /** The app waits for the network and may send it later by itself. */
    NOT_SENT_YET(NAMES),
    MAYBE_NOT_SENT(NAMES),
    STOPPED(NUMBER),

    /** Before the first step. */
    STOPPED_EARLY,
    STOPPED_SCREEN(NUMBER),
    STOPPED_CALL(NUMBER),
    STOPPED_NO_PRESS(NUMBER),
    STOPPED_NO_ANSWER(NUMBER),
    STOPPED_AT(NUMBER, NAME),
    STOPPED_AT_NAMELESS(NUMBER),
    NOT_OPENED(NAME),
    STOPPED_WRONG_CHAT(NAME),
    STOPPED_DANGER(NUMBER),
    STOPPED_BANK(NUMBER),
    STOPPED_HIDDEN(NUMBER),

    /** Every one of them was left out. */
    NOBODY_GOT_IT,

    /** The app or the phone died in the middle of a run. Whatever had gone out by then is said behind it. */
    CUT_SHORT(NAME),

    /** Right when the app or the phone died, it was being sent to them. Only the user can find out whether they got it. */
    MAYBE_SENT(NAMES),
    MAYBE_SENT_NAMELESS,
    SENT_ALREADY(NAMES),
    SENT_PART,

    /** Whoever begins from the start sends it to them once more. */
    GOT_TODAY(NAMES),
    UNFINISHED(NAME),

    /** The last run of today didn't come to its end, but there is nothing left to do. Shall everybody get it once more? */
    NOTHING_LEFT(NAME),

    /** It went through today. Shall everybody get it once more? */
    DONE_TODAY(NAME),
    DO_AGAIN,
    GO_ON,
    FROM_START,
    TRY_AGAIN,
    SHOW_STEP_AGAIN(NUMBER),
    STEP_WAS_WRONG,

    /** The button the user showed when the app asked during a run. */
    THAT_WAS_WRONG(NAME),
    THAT_WAS_WRONG_NAMELESS,
    UNLEARNED(NAME),
    UNLEARNED_NAMELESS,

    // "Did you send it?"
    LAST_DONE(NAME, MOMENT),
    LAST_NOT_DONE(NAME, MOMENT),
    NOT_DONE_YET(NAME),
    NOTHING_DONE,

    // Why it doesn't even start.
    LOCKED,
    IN_CALL,
    SPLIT,
    NOT_INSTALLED(NAME),
    NOT_INSTALLED_NAMELESS,
    CHANGED_APP(NAME),
    CHANGED_APP_NAMELESS,
    BUSY,
    TOO_MANY_TODAY(NAME, NUMBER),
    NO_STEPS(NAME),
    FROM_FILE,

    // ---- Changing a task --------------------------------------------------------------------------------
    STEPS_OF(NAME),
    CHANGED,
    GO_THERE,
    ONLY_OPEN,
    IT_COUNTS,
    THERE_FAILED(NUMBER),
    ADDED_PERSON(NAME),
    ALREADY_IN(NAME),
    NOTHING_NEW,
    SHOW_THIS_AGAIN,
    ADD_AFTER,

    /** Instead of [ADD_AFTER] for a group of people. */
    ADD_SOMEONE,
    I_DO_THIS,
    YOU_DO_THIS,
    REMOVE,

    /** One person of a group, as a choice. */
    REMOVE_NAME(NAME),
    REMOVE_STEP_Q(STEP),
    REMOVE_PERSON_Q(NAME),
    ONLY_STEP,
    CHANGE_TEXT,
    NEW_TEXT,
    ASK_EACH_TIME,
    DELETE,
    DELETE_Q(NAME),
    DELETED(NAME),

    /** The same, as soon as nothing of it is left. */
    DELETED_NAMELESS,
    BROUGHT_BACK(NAME),
    NOTHING_BACK,

    // ---- Time --------------------------------------------------------------------------------------------
    WHEN,
    WHEN_WORD,
    ONCE,
    EVERY_DAY,
    PICK_DAYS,
    WHICH_DAY,
    TOMORROW,
    WHICH_DAYS,
    WHAT_TIME,

    /** "At 8" on a phone with a 12-hour clock. */
    MORNING_OR_EVENING,
    MORNING,
    EVENING,
    ONCE_OR_WEEKLY(DAYS),
    EVERY_WEEK,
    TIME_SET_DAILY(NAME, TIME),
    TIME_SET_DAYS(NAME, DAYS, TIME),
    TIME_SET_ONCE(NAME, DAY, TIME),
    OTHER_DAYS,
    TIME_OVER,
    TIME_REMOVED(NAME),
    NO_TIME(NAME),
    REMOVE_TIME,
    REMOVE_TIME_Q(NAME),

    /** "Not today" */
    SKIP_DAY(NAME),

    /** "Every other day" */
    EVERY_OTHER_DAY,

    /** "At 8 and at 20" */
    ONCE_A_DAY,
    MISSED_TIME(NAME, TIME),
    MISSED_DAY(NAME, DAY, TIME),

    /** The phone wasn't locked: nobody answered, or the app was off. */
    MISSED(NAME),
    ITS_TIME_TEXTS(NAME),
    PLANNED,
    PLANNED_FOR(DAY),
    NOTHING_PLANNED,
    NOTHING_FOR(DAY),

    // The small note on a yellow stripe: "6 steps, every day 8:00".
    NOTE_STEPS(COUNT),
    NOTE_DAILY(TIME),
    NOTE_DAYS(DAYS, TIME),
    NOTE_ONCE(DAY, TIME),

    // ---- Tokens -------------------------------------------------------------------------------------------
    TOKENS(COUNT, MOMENT),
    TOKENS_FULL(COUNT),
    NO_LIMIT,
    OUT(NUMBER, MOMENT),
    NOT_ENOUGH(NAME, COUNT, NUMBER, MOMENT),
    WAIT,

    // ---- Plans. Said only while Google Play sells them, see [aboutPlans] --------------------------------------------
    SEE_PLANS,
    PLAN_FREE(NUMBER),
    PLAN_PLUS(NUMBER, PRICE),
    PLAN_FOREVER(PRICE),
    PLAN_NOTE,
    PLAN_FAIR(NUMBER),
    PLAN_REFUND,
    GET_PLUS,
    GET_FOREVER,
    RESTORE,
    PENDING,
    STORE_OFF,
    BOUGHT_PLUS(NUMBER),
    BOUGHT_FOREVER,

    /** Somebody with Plus bought Forever, and Google Play would go on taking money for both. */
    PLUS_GOES_ON,
    NOTHING_BOUGHT,
    PLAN_ENDED(NUMBER),

    /** The money went back. The number is what he has now, 100 or 1,000 tokens. */
    FOREVER_ENDED(NUMBER),
    CANCEL_PLUS,
    OPEN_PLAY,

    // ---- Files ------------------------------------------------------------------------------------------
    LOADED(COUNT),

    /** The times of these tasks came along, but nothing from a file starts by itself. */
    TIMES_OFF,
    FILE_PASSWORD,
    FILE_BROKEN,
    FILE_NEWER,
    FILE_SAVED,

    /** So many tasks aren't in the file, because it would have become too big. */
    LEFT_OUT(COUNT),

    // ---- When the phone doesn't keep it ------------------------------------------------------------------------------

    /** It couldn't be written. */
    NOT_SAVED,

    /** It couldn't be read any more after a start: everything, some tasks, some times, or the settings. */
    LOST_ALL,
    LOST_TASKS(COUNT),
    LOST_TIMES,
    LOST_SETTINGS,
    ;

    /** What goes into it, in this order. */
    val slots: List<Slot> = slots.toList()

    /** Has other words for one than for many. */
    val isCounted: Boolean get() = COUNT in slots

    /** Speaks of plans, prices or Plus. Never said while nothing is sold. */
    val aboutPlans: Boolean get() = this in SEE_PLANS..OPEN_PLAY
}
