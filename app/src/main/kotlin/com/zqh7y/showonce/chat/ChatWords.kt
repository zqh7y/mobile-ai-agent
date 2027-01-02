package com.zqh7y.showonce.chat

import android.content.Context
import android.text.format.DateFormat
import androidx.core.text.BidiFormatter
import com.zqh7y.showonce.R
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.look.number
import com.zqh7y.showonce.look.price
import com.zqh7y.showonce.service.words.StepWords
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import com.zqh7y.showonce.service.R as ServiceR

/** A part of a sentence. @property page what it opens when it is pressed. */
data class Piece(val text: String, val page: Page? = null)

/**
 * Turns what the chat means into words: the language of [context], names in quotes, numbers with the right ending, times
 * and days the way this phone writes them.
 */
class ChatWords(private val context: Context, private val hours24: Boolean) {
    private val steps = StepWords(context)
    private val locale = context.resources.configuration.locales[0]
    private val bidi = BidiFormatter.getInstance(locale)

    /** @param on the day it was said. "Tomorrow" in a message of yesterday has to stay what it was. */
    fun say(words: Words, on: LocalDate): String = fill(words, on) { _, link -> plain(link.word) }

    /** A text without gaps. */
    fun say(text: Text): String = plain(text)

    /** The same for sentences with words that open a page. */
    fun pieces(words: Words, on: LocalDate): List<Piece> {
        val links = words.args.filterIsInstance<Arg.Link>()
        if (links.isEmpty()) return listOf(Piece(say(words, on)))
        // A sign that nobody can type stands for a link until the sentence is complete. Every language has its own order.
        val whole = fill(words, on) { i, _ -> "$MARK$i$MARK" }
        return whole.split(MARK).mapIndexedNotNull { i, part ->
            if (i % 2 ==
                0
            ) {
                part.takeIf { it.isNotEmpty() }?.let { Piece(it) }
            } else {
                words.args[part.toInt()].let { Piece(plain((it as Arg.Link).word), it.page) }
            }
        }
    }

    fun number(n: Int): String = locale.number(n)

    /** "8:00" or "8:00 AM". @param minute after midnight. */
    fun time(minute: Int): String = LocalTime.MIDNIGHT.plusMinutes(minute.toLong()).format(clock)

    fun time(millis: Long): String = at(millis).toLocalTime().format(clock)

    /** "today", "tomorrow" or "January 3". */
    fun day(day: LocalDate, on: LocalDate): String = when (ChronoUnit.DAYS.between(on, day)) {
        -1L -> context.getString(R.string.day_yesterday)
        0L -> context.getString(R.string.day_today)
        1L -> context.getString(R.string.day_tomorrow)
        else -> date(day, on)
    }

    fun dayOf(millis: Long): LocalDate = at(millis).toLocalDate()

    /** "Yesterday, 14:20", at the beginning of a line. */
    fun moment(millis: Long, on: LocalDate): String = "${day(dayOf(millis), on).replaceFirstChar { it.titlecase(locale) }}, ${time(millis)}"

    /** "Mon, Wed and Fri", "Mon to Fri". Monday is 1. The week begins where it begins in this country. */
    fun days(days: Set<Int>): String {
        val all = week.filter { it in days }
        val runs = ArrayList<MutableList<Int>>()
        for (d in all) {
            val last = runs.lastOrNull()
            if (last != null && week.indexOf(d) == week.indexOf(last.last()) + 1) last += d else runs += mutableListOf(d)
        }
        return steps.names(
            runs.flatMap { r -> if (r.size >= 3) listOf(context.getString(R.string.days_range, short(r.first()), short(r.last()))) else r.map(::short) },
        )
    }

    /** The days of a week in the order of this country. Monday is 1. */
    val week: List<Int> = WeekFields.of(locale).firstDayOfWeek.let { first -> (0L..6L).map { first.plus(it).value } }

    /** "Mon" */
    fun short(day: Int): String = DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, locale)

    fun step(line: TaskLine, whole: Boolean = false): String = steps.of(line, whole)

    // ---- Inside -----------------------------------------------------------------------------------------------------

    private val clock = DateTimeFormatter.ofPattern(if (hours24) "H:mm" else DateFormat.getBestDateTimePattern(locale, "hma"), locale)

    private fun at(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())

    private fun date(day: LocalDate, on: LocalDate): String =
        day.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (day.year == on.year) "MMMMd" else "yMMMMd"), locale))

    private fun fill(words: Words, on: LocalDate, link: (Int, Arg.Link) -> String): String {
        // A question about a date has to say which one it was, also when that is today.
        val exact = words.text == Text.Q_DATE || words.text == Text.ALWAYS_DAY
        val all = words.args.mapIndexed { i, a ->
            when (a) {
                is Arg.Name -> bidi.unicodeWrap(a.text)

                is Arg.Names -> steps.names(a.all.map(bidi::unicodeWrap))

                is Arg.Number -> number(a.n)

                is Arg.Count -> number(a.n)

                is Arg.Time -> time(a.minute)

                // Tokens are back within hours, so nobody takes it for another day.
                is Arg.At -> time(a.millis)

                is Arg.Day -> LocalDate.parse(a.date).let { if (exact) date(it, on) else day(it, on) }

                is Arg.Days -> days(a.days)

                is Arg.Price -> price(a.text)

                is Arg.OfStep -> steps.of(a.line)

                Arg.App -> context.getString(R.string.app_name)

                is Arg.Link -> link(i, a)
            }
        }
        val count = words.args.firstNotNullOfOrNull { (it as? Arg.Count)?.n }
        val id = words.text.id
        return if (count != null) context.resources.getQuantityString(id, count, *all.toTypedArray()) else context.getString(id, *all.toTypedArray())
    }

    private fun plain(text: Text): String = context.getString(text.id)

    private companion object {
        const val MARK = "\uE000"
    }
}

/** Where the words of a text are. No lookup by name, so a text without words doesn't even compile. */
private val Text.id: Int get() = when (this) {
    Text.HELLO -> R.string.hello
    Text.ACCEPT -> R.string.accept
    Text.TERMS_CHANGED -> R.string.terms_changed
    Text.TERMS_CHANGE_ON -> R.string.terms_change_on
    Text.TERMS -> R.string.terms
    Text.PRIVACY_POLICY -> R.string.privacy_policy
    Text.TRY_IT -> R.string.try_it
    Text.PRACTICE_ASK -> R.string.practice_ask
    Text.PRACTICE_WATCH -> R.string.practice_watch
    Text.PRACTICE_DONE -> R.string.practice_done
    Text.IN_MY_APPS -> R.string.in_my_apps
    Text.AGAIN -> R.string.again
    Text.DISCLOSURE_TITLE -> R.string.disclosure_title
    Text.DISCLOSURE_WHY -> R.string.disclosure_why
    Text.DISCLOSURE_SHOW -> R.string.disclosure_show
    Text.DISCLOSURE_REPEAT -> R.string.disclosure_repeat
    Text.DISCLOSURE_REST -> R.string.disclosure_rest
    Text.DISCLOSURE_STAYS -> R.string.disclosure_stays
    Text.AGREE -> R.string.agree
    Text.NOT_NOW -> R.string.not_now
    Text.WAIT_FOR_SWITCH -> R.string.wait_for_switch
    Text.STILL_OFF -> R.string.still_off
    Text.IT_WONT_TURN_ON -> R.string.it_wont_turn_on
    Text.WONT_TURN_ON_HELP -> R.string.wont_turn_on_help
    Text.ON_FIRST -> R.string.on_first
    Text.IDEA_ALARM -> R.string.idea_alarm
    Text.IDEA_MESSAGE -> R.string.idea_message
    Text.IDEA_HOTSPOT -> R.string.idea_hotspot
    Text.ON_AGAIN -> R.string.on_again
    Text.DECLINED -> R.string.declined
    Text.TURN_ON -> R.string.turn_on
    Text.PRACTISE -> R.string.practise
    Text.RESTRICTED -> R.string.restricted
    Text.OPEN_APP_INFO -> R.string.open_app_info
    Text.PROTECTED -> R.string.protected_phone
    Text.WORK_PHONE -> R.string.work_phone
    Text.NEEDS_SWITCH -> R.string.needs_switch
    Text.SWITCHED_OFF -> R.string.switched_off
    Text.KEEP_ON -> R.string.keep_on
    Text.KEEP_ON_XIAOMI -> R.string.keep_on_xiaomi
    Text.KEEP_ON_SAMSUNG -> R.string.keep_on_samsung
    Text.KEEP_ON_HUAWEI -> R.string.keep_on_huawei
    Text.KEEP_ON_OPPO -> R.string.keep_on_oppo
    Text.PAUSE_ALL_Q -> R.string.pause_all_q
    Text.TURN_OFF -> R.string.turn_off
    Text.PAUSED_ALL -> R.string.paused_all
    Text.HOME -> R.string.home
    Text.HOME_EMPTY -> R.string.home_empty
    Text.SHOW_NEW -> R.string.show_new
    Text.ALL_TASKS -> R.string.all_tasks
    Text.MORE -> R.string.more
    Text.YOUR_TASKS -> R.plurals.your_tasks
    Text.INPUT_HINT -> R.string.input_hint
    Text.UNKNOWN -> R.string.unknown
    Text.HELP -> R.string.help
    Text.HELP_EXAMPLES -> R.string.help_examples
    Text.HELP_WORD -> R.string.help_word
    Text.IS_ON -> R.string.is_on
    Text.GLADLY -> R.string.gladly
    Text.SORRY -> R.string.sorry
    Text.ONE_BY_ONE -> R.string.one_by_one
    Text.NOT_AI -> R.string.not_ai
    Text.PRIVACY -> R.string.privacy
    Text.READ_ALL -> R.string.read_all
    Text.CLEAR_Q -> R.string.clear_q
    Text.CLEAR -> R.string.clear
    Text.CLEARED -> R.string.cleared
    Text.LANGUAGE_SET -> R.string.language_set
    Text.LOOK_SET -> R.string.look_set
    Text.HERE -> R.string.here
    Text.SETTINGS_WORD -> R.string.settings_word
    Text.SAVE_WORD -> R.string.save_word
    Text.LOAD_WORD -> R.string.load_word
    Text.REPORT_WORD -> R.string.report_word
    Text.REPORT_INTRO -> R.string.report_intro
    Text.YES -> ServiceR.string.choice_yes
    Text.NO -> ServiceR.string.choice_no
    Text.OK -> R.string.ok
    Text.CANCEL -> ServiceR.string.choice_cancel
    Text.JUST_NAME -> R.string.just_name
    Text.WHICH_TASK -> R.string.which_task
    Text.DID_YOU_MEAN -> R.string.did_you_mean
    Text.ONCE_EACH -> R.string.once_each
    Text.WRITE_OR_CANCEL -> R.string.write_or_cancel
    Text.WRITE_IT -> R.string.write_it
    Text.BROUGHT_BACK -> R.string.brought_back
    Text.NOTHING_BACK -> R.string.nothing_back
    Text.LAST_DONE -> R.string.last_done
    Text.LAST_NOT_DONE -> R.string.last_not_done
    Text.NOT_DONE_YET -> R.string.not_done_yet
    Text.NOTHING_DONE -> R.string.nothing_done
    Text.NO_SUCH_TASK -> R.string.no_such_task
    Text.WHAT_WITH -> R.string.what_with
    Text.GONE -> R.string.gone
    Text.OUTDATED -> R.string.outdated
    Text.NOTHING_SEEN -> R.string.nothing_seen
    Text.NOTHING_KEPT -> R.string.nothing_kept
    Text.BANK -> R.string.bank
    Text.HIDDEN_SCREEN -> R.string.hidden_screen
    Text.DANGER_APP -> R.string.danger_app
    Text.TOO_LONG -> R.string.too_long
    Text.CUT_OFF -> R.string.cut_off
    Text.END_LOST -> R.string.end_lost
    Text.NO_SENDING -> R.string.no_sending
    Text.SHOW_BROKE -> R.string.show_broke
    Text.SHOW_REST -> R.string.show_rest
    Text.KEEP_SO_FAR -> R.string.keep_so_far
    Text.THROW_AWAY -> R.string.throw_away
    Text.CUT_OFF_CHANGE -> R.string.cut_off_change
    Text.END_LOST_CHANGE -> R.string.end_lost_change
    Text.OTHER_RULES -> R.string.other_rules
    Text.GOT_IT -> R.plurals.got_it
    Text.Q_TEXT -> R.string.q_text
    Text.SAME_TEXT -> R.string.same_text
    Text.ASK_ME -> R.string.ask_me
    Text.Q_LIST -> R.string.q_list
    Text.ALWAYS -> R.string.always
    Text.THE_FIRST -> R.string.the_first
    Text.Q_SWITCH_ON -> R.string.q_switch_on
    Text.Q_SWITCH_OFF -> R.string.q_switch_off
    Text.SWITCH_ON -> R.string.switch_on
    Text.SWITCH_OFF -> R.string.switch_off
    Text.FLIP -> R.string.flip
    Text.Q_DATE -> R.string.q_date
    Text.ALWAYS_DAY -> R.string.always_day
    Text.TODAY -> R.string.today
    Text.Q_DELETE -> R.string.q_delete
    Text.Q_DELETE_NAMELESS -> R.string.q_delete_nameless
    Text.Q_COSTS -> R.string.q_costs
    Text.Q_COSTS_MANY -> R.string.q_costs_many
    Text.Q_COSTS_NAMELESS -> R.string.q_costs_nameless
    Text.Q_COSTS_PLACES -> R.plurals.q_costs_places
    Text.Q_COSTS_AND_PLACES -> R.plurals.q_costs_and_places
    Text.COSTS -> R.string.costs
    Text.COSTS_NOTHING -> R.string.costs_nothing
    Text.APP_PRESSES -> R.string.app_presses
    Text.USER_PRESSES -> R.string.user_presses
    Text.MONEY -> R.string.money
    Text.MONEY_NAMELESS -> R.string.money_nameless
    Text.NAME_IT -> R.string.name_it
    Text.RENAME -> R.string.rename
    Text.NEW_NAME -> R.string.new_name
    Text.NAME_TAKEN -> R.string.name_taken
    Text.NAME_SET -> R.string.name_set
    Text.RENAME_Q -> R.string.rename_q
    Text.TRY -> R.string.try_now
    Text.TRY_FREE -> R.string.try_free
    Text.TRY_SENDS -> R.string.try_sends
    Text.RUN -> ServiceR.string.choice_run
    Text.LATER -> R.string.later
    Text.OK_Q -> R.string.ok_q
    Text.SAVED -> R.string.saved
    Text.WHICH -> R.string.which
    Text.ASK_TEXT -> R.string.ask_text
    Text.ASK_TEXT_NAMELESS -> R.string.ask_text_nameless
    Text.FINISHED -> R.plurals.finished
    Text.FINISHED_MINUTES -> R.plurals.finished_minutes
    Text.ALREADY_ON -> R.string.already_on
    Text.ALREADY_OFF -> R.string.already_off
    Text.ALREADY -> R.string.already
    Text.ALREADY_STEP -> R.string.already_step
    Text.NO_CHANGE -> R.string.no_change
    Text.NO_CHANGE_STEP -> R.string.no_change_step
    Text.SKIPPED -> R.string.skipped
    Text.SKIPPED_MANY -> R.string.skipped_many
    Text.WRONG_CHAT -> R.string.wrong_chat
    Text.OCCUPIED -> R.string.occupied
    Text.CANT_WRITE -> R.string.cant_write
    Text.HAS_IT -> R.string.has_it
    Text.NOT_SENT -> R.string.not_sent
    Text.NOT_SENT_YET -> R.string.not_sent_yet
    Text.MAYBE_NOT_SENT -> R.string.maybe_not_sent
    Text.STOPPED -> R.string.stopped
    Text.STOPPED_EARLY -> R.string.stopped_early
    Text.STOPPED_SCREEN -> R.string.stopped_screen
    Text.STOPPED_CALL -> R.string.stopped_call
    Text.STOPPED_NO_PRESS -> R.string.stopped_no_press
    Text.STOPPED_NO_ANSWER -> R.string.stopped_no_answer
    Text.STOPPED_AT -> R.string.stopped_at
    Text.STOPPED_AT_NAMELESS -> R.string.stopped_at_nameless
    Text.NOT_OPENED -> R.string.not_opened
    Text.STOPPED_WRONG_CHAT -> R.string.stopped_wrong_chat
    Text.STOPPED_DANGER -> R.string.stopped_danger
    Text.STOPPED_BANK -> R.string.stopped_bank
    Text.STOPPED_HIDDEN -> R.string.stopped_hidden
    Text.NOBODY_GOT_IT -> R.string.nobody_got_it
    Text.CUT_SHORT -> R.string.cut_short
    Text.MAYBE_SENT -> R.string.maybe_sent
    Text.MAYBE_SENT_NAMELESS -> R.string.maybe_sent_nameless
    Text.SENT_ALREADY -> R.string.sent_already
    Text.SENT_PART -> R.string.sent_part
    Text.GOT_TODAY -> R.string.got_today
    Text.UNFINISHED -> R.string.unfinished
    Text.NOTHING_LEFT -> R.string.nothing_left
    Text.DONE_TODAY -> R.string.done_today
    Text.DO_AGAIN -> R.string.do_again
    Text.GO_ON -> ServiceR.string.choice_go_on
    Text.FROM_START -> R.string.from_start
    Text.TRY_AGAIN -> R.string.try_again
    Text.SHOW_STEP_AGAIN -> R.string.show_step_again
    Text.STEP_WAS_WRONG -> R.string.step_was_wrong
    Text.THAT_WAS_WRONG -> R.string.that_was_wrong
    Text.THAT_WAS_WRONG_NAMELESS -> R.string.that_was_wrong_nameless
    Text.UNLEARNED -> R.string.unlearned
    Text.UNLEARNED_NAMELESS -> R.string.unlearned_nameless
    Text.LOCKED -> R.string.locked
    Text.IN_CALL -> R.string.in_call
    Text.SPLIT -> R.string.split
    Text.NOT_INSTALLED -> R.string.not_installed
    Text.NOT_INSTALLED_NAMELESS -> R.string.not_installed_nameless
    Text.CHANGED_APP -> R.string.changed_app
    Text.CHANGED_APP_NAMELESS -> R.string.changed_app_nameless
    Text.BUSY -> R.string.busy
    Text.TOO_MANY_TODAY -> R.string.too_many_today
    Text.NO_STEPS -> R.string.no_steps
    Text.FROM_FILE -> R.string.from_file
    Text.STEPS_OF -> R.string.steps_of
    Text.CHANGED -> R.string.changed
    Text.GO_THERE -> R.string.go_there
    Text.ONLY_OPEN -> R.string.only_open
    Text.IT_COUNTS -> R.string.it_counts
    Text.THERE_FAILED -> R.string.there_failed
    Text.ADDED_PERSON -> R.string.added_person
    Text.ALREADY_IN -> R.string.already_in
    Text.NOTHING_NEW -> R.string.nothing_new
    Text.SHOW_THIS_AGAIN -> R.string.show_this_again
    Text.ADD_AFTER -> R.string.add_after
    Text.ADD_SOMEONE -> R.string.add_someone
    Text.I_DO_THIS -> R.string.i_do_this
    Text.YOU_DO_THIS -> R.string.you_do_this
    Text.REMOVE -> R.string.remove
    Text.REMOVE_NAME -> R.string.remove_name
    Text.REMOVE_STEP_Q -> R.string.remove_step_q
    Text.REMOVE_PERSON_Q -> R.string.remove_person_q
    Text.ONLY_STEP -> R.string.only_step
    Text.CHANGE_TEXT -> R.string.change_text
    Text.NEW_TEXT -> R.string.new_text
    Text.ASK_EACH_TIME -> R.string.ask_each_time
    Text.DELETE -> R.string.delete
    Text.DELETE_Q -> R.string.delete_q
    Text.DELETED -> R.string.deleted
    Text.DELETED_NAMELESS -> R.string.deleted_nameless
    Text.WHEN -> R.string.when_q
    Text.WHEN_WORD -> R.string.when_word
    Text.ONCE -> R.string.once
    Text.EVERY_DAY -> R.string.every_day
    Text.PICK_DAYS -> R.string.pick_days
    Text.WHICH_DAY -> R.string.which_day
    Text.TOMORROW -> R.string.tomorrow
    Text.WHICH_DAYS -> R.string.which_days
    Text.WHAT_TIME -> R.string.what_time
    Text.MORNING_OR_EVENING -> R.string.morning_or_evening
    Text.MORNING -> R.string.morning
    Text.EVENING -> R.string.evening
    Text.ONCE_OR_WEEKLY -> R.string.once_or_weekly
    Text.EVERY_WEEK -> R.string.every_week
    Text.TIME_SET_DAILY -> R.string.time_set_daily
    Text.TIME_SET_DAYS -> R.string.time_set_days
    Text.TIME_SET_ONCE -> R.string.time_set_once
    Text.OTHER_DAYS -> R.string.other_days
    Text.TIME_OVER -> R.string.time_over
    Text.TIME_REMOVED -> R.string.time_removed
    Text.NO_TIME -> R.string.no_time
    Text.REMOVE_TIME -> R.string.remove_time
    Text.REMOVE_TIME_Q -> R.string.remove_time_q
    Text.SKIP_DAY -> R.string.skip_day
    Text.EVERY_OTHER_DAY -> R.string.every_other_day
    Text.ONCE_A_DAY -> R.string.once_a_day
    Text.MISSED_TIME -> R.string.missed_time
    Text.MISSED_DAY -> R.string.missed_day
    Text.MISSED -> R.string.missed
    Text.ITS_TIME_TEXTS -> R.string.its_time_texts
    Text.PLANNED -> R.string.planned
    Text.PLANNED_FOR -> R.string.planned_for
    Text.NOTHING_PLANNED -> R.string.nothing_planned
    Text.NOTHING_FOR -> R.string.nothing_for
    Text.NOTE_STEPS -> R.plurals.note_steps
    Text.NOTE_DAILY -> R.string.note_daily
    Text.NOTE_DAYS -> R.string.note_days
    Text.NOTE_ONCE -> R.string.note_once
    Text.TOKENS -> R.plurals.tokens
    Text.TOKENS_FULL -> R.plurals.tokens_full
    Text.NO_LIMIT -> R.string.no_limit
    Text.OUT -> R.string.out
    Text.NOT_ENOUGH -> R.plurals.not_enough
    Text.WAIT -> R.string.wait
    Text.SEE_PLANS -> R.string.see_plans
    Text.PLAN_FREE -> R.string.plan_free
    Text.PLAN_PLUS -> R.string.plan_plus
    Text.PLAN_FOREVER -> R.string.plan_forever
    Text.PLAN_NOTE -> R.string.plan_note
    Text.PLAN_FAIR -> R.string.plan_fair
    Text.PLAN_REFUND -> R.string.plan_refund
    Text.GET_PLUS -> R.string.get_plus
    Text.GET_FOREVER -> R.string.get_forever
    Text.RESTORE -> R.string.restore
    Text.PENDING -> R.string.pending
    Text.STORE_OFF -> R.string.store_off
    Text.BOUGHT_PLUS -> R.string.bought_plus
    Text.BOUGHT_FOREVER -> R.string.bought_forever
    Text.PLUS_GOES_ON -> R.string.plus_goes_on
    Text.NOTHING_BOUGHT -> R.string.nothing_bought
    Text.PLAN_ENDED -> R.string.plan_ended
    Text.FOREVER_ENDED -> R.string.forever_ended
    Text.CANCEL_PLUS -> R.string.cancel_plus
    Text.OPEN_PLAY -> R.string.open_play
    Text.LOADED -> R.plurals.loaded
    Text.TIMES_OFF -> R.string.times_off
    Text.FILE_PASSWORD -> R.string.file_password
    Text.FILE_BROKEN -> R.string.file_broken
    Text.FILE_NEWER -> R.string.file_newer
    Text.FILE_SAVED -> R.string.file_saved
    Text.LEFT_OUT -> R.plurals.left_out
    Text.NOT_SAVED -> R.string.not_saved
    Text.LOST_ALL -> R.string.lost_all
    Text.LOST_TASKS -> R.plurals.lost_tasks
    Text.LOST_TIMES -> R.string.lost_times
    Text.LOST_SETTINGS -> R.string.lost_settings
}
