package com.zqh7y.showonce.pages

import com.zqh7y.showonce.brain.Say
import com.zqh7y.showonce.brain.StepLine
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.Arg
import com.zqh7y.showonce.chat.Body
import com.zqh7y.showonce.chat.Choice
import com.zqh7y.showonce.chat.Message
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.chat.TaskName
import com.zqh7y.showonce.chat.Text
import com.zqh7y.showonce.chat.Who
import com.zqh7y.showonce.chat.Words
import java.time.LocalDate
import java.time.ZoneId

/** Conversations for the pictures, written by hand. */
internal class Talks(private val ru: Boolean) {
    val today: LocalDate = LocalDate.of(2026, 12, 25)
    private var now = today.atTime(8, 1).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val said = ArrayList<Message>()

    fun later(minutes: Int) = apply { now += minutes * 60_000L }

    fun app(body: Body, vararg choices: Choice, chosen: Int? = null, closed: Boolean = false) = apply {
        said += Message(said.size + 1L, now, Who.APP, body, choices.toList(), chosen, closed)
    }

    fun app(text: Text, vararg choices: Choice, chosen: Int? = null, closed: Boolean = false) = app(Body.Said(Words(text)), *choices, chosen = chosen, closed = closed)

    fun app(words: Words, vararg choices: Choice, chosen: Int? = null, small: Boolean = false) = app(Body.Said(words, small), *choices, chosen = chosen)

    fun me(en: String, ru: String) = apply { said += Message(said.size + 1L, now, Who.USER, Body.Wrote(if (this.ru) ru else en)) }

    fun tasks(n: Int, vararg choices: Choice) = app(Body.Stripes(Samples.tasks(ru).take(n).map { TaskName(it.id, it.name) }), *choices)

    val all: List<Message> get() = said

    companion object {
        fun c(text: Text, vararg args: Arg, acts: Boolean = false) = Choice(Words(text, args.toList()), Act.Nothing, acts)
    }
}

/** All chats that can be told without the rest of the app. */
internal fun talks(ru: Boolean): Map<String, List<Message>> {
    fun t() = Talks(ru)
    fun choice(text: Text, vararg args: Arg, acts: Boolean = false) = Talks.c(text, *args, acts = acts)
    val name = Arg.Name(if (ru) "Утро" else "Morning")
    val lines = listOf(
        StepLine(Say.OPEN, "Wolt Courier"),
        StepLine(Say.PRESS, if (ru) "Начать смену" else "Go online"),
        StepLine(Say.TURN_ON, if (ru) "Уведомления о заказах" else "Order alerts"),
        StepLine(Say.TYPE, if (ru) "Доброе утро, я на линии" else "Good morning, I’m online"),
        StepLine(Say.YOU_PRESS, if (ru) "Оплатить" else "Pay"),
    ).mapIndexed { i, l -> TaskLine.One(i, l) }
    val group = TaskLine.Group(1, "g", listOf("Anna", "Ben", "Mia"), listOf(StepLine(Say.TYPE, if (ru) "привет" else "hi"), StepLine(Say.ENTER)))
    val home = arrayOf(choice(Text.SHOW_NEW), choice(Text.ALL_TASKS))
    val accept = Words(Text.ACCEPT, Arg.Link(Text.TERMS, Page.TERMS), Arg.Link(Text.PRIVACY_POLICY, Page.PRIVACY))
    val fiveHours = 1_798_207_200_000L
    return mapOf(
        "chat-hello" to t().app(Text.HELLO, choice(Text.TRY_IT)).app(accept, small = true).all,
        "chat-empty" to t().app(Text.HOME_EMPTY, choice(Text.SHOW_NEW)).all,
        "chat-home-1" to t().app(Text.HOME).tasks(1, *home).all,
        "chat-home-4" to t().app(Text.HOME).tasks(4, *home).all,
        "chat-long" to t().me("morning", "утро").app(Words(Text.FINISHED, Arg.Count(9))).later(95).me("Morning every day at 8, please", "Утро каждый день в 8, пожалуйста")
            .app(Words(Text.TIME_SET_DAILY, name, Arg.Time(480)), choice(Text.OTHER_DAYS), choice(Text.OK), chosen = 1).later(700)
            .app(Words(Text.STOPPED_AT, Arg.Number(3), Arg.Name(if (ru) "Начать смену" else "Go online")), choice(Text.TRY_AGAIN, acts = true), choice(Text.SHOW_STEP_AGAIN, Arg.Number(3))).all,
        "chat-unknown" to t().me("Do you know what the weather will be like in Haifa on the day after tomorrow?", "А ты знаешь, какая будет погода в Хайфе послезавтра вечером?")
            .app(Text.UNKNOWN, choice(Text.SHOW_NEW), choice(Text.ALL_TASKS), choice(Text.HELP_WORD)).all,
        "chat-waits-for-switch" to t().app(Text.PRACTICE_DONE, closed = true).app(Words(Text.WAIT_FOR_SWITCH, Arg.App), choice(Text.IT_WONT_TURN_ON)).all,
        "chat-restricted" to t().app(Text.RESTRICTED, choice(Text.OPEN_APP_INFO), choice(Text.TRY_AGAIN)).all,
        "chat-protected" to t().app(Text.PROTECTED, choice(Text.PRACTISE)).all,
        "chat-on-first" to t().app(Text.ON_FIRST, choice(Text.IDEA_ALARM), choice(Text.IDEA_MESSAGE), choice(Text.IDEA_HOTSPOT), choice(Text.SHOW_NEW)).all,
        "chat-off" to t().app(Text.SWITCHED_OFF, choice(Text.TURN_ON)).app(Words(Text.KEEP_ON), choice(Text.OPEN_APP_INFO), small = true).all,
        "chat-off-xiaomi" to t().app(Text.SWITCHED_OFF, choice(Text.TURN_ON)).app(Words(Text.KEEP_ON_XIAOMI), choice(Text.OPEN_APP_INFO), small = true).all,
        "chat-off-samsung" to t().app(Text.SWITCHED_OFF, choice(Text.TURN_ON)).app(Words(Text.KEEP_ON_SAMSUNG), small = true).all,
        "chat-off-huawei" to t().app(Text.SWITCHED_OFF, choice(Text.TURN_ON)).app(Words(Text.KEEP_ON_HUAWEI), small = true).all,
        "chat-off-oppo" to t().app(Text.SWITCHED_OFF, choice(Text.TURN_ON)).app(Words(Text.KEEP_ON_OPPO), choice(Text.OPEN_APP_INFO), small = true).all,
        "chat-shown" to t().app(Words(Text.GOT_IT, Arg.Count(5))).app(Body.Steps("t", lines)).app(Words(Text.MONEY, Arg.Name(if (ru) "Оплатить" else "Pay")))
            .app(Words(Text.Q_TEXT, Arg.Name(if (ru) "Доброе утро, я на линии" else "Good morning, I’m online")), choice(Text.SAME_TEXT), choice(Text.ASK_ME)).all,
        "chat-q-list" to t().app(Words(Text.GOT_IT, Arg.Count(2))).app(Body.Steps("t", lines.take(1) + group))
            .app(Words(Text.Q_LIST, Arg.Name("Mom")), choice(Text.ALWAYS, Arg.Name("Mom")), choice(Text.THE_FIRST)).all,
        "chat-q-switch" to t().app(Words(Text.Q_SWITCH_ON, Arg.Name("Wi-Fi")), choice(Text.SWITCH_ON), choice(Text.FLIP)).all,
        "chat-q-date" to t().app(Words(Text.Q_DATE, Arg.Day("2026-12-25"), Arg.Day("2026-12-25")), choice(Text.ALWAYS_DAY, Arg.Day("2026-12-25")), choice(Text.TODAY)).all,
        "chat-q-delete" to t().app(Words(Text.Q_DELETE, Arg.Name(if (ru) "Очистить корзину" else "Empty the bin")), choice(Text.APP_PRESSES), choice(Text.USER_PRESSES)).all,
        "chat-name" to t().app(Words(Text.NAME_IT, Arg.Name(if (ru) "Wolt: начать смену" else "Wolt: go online")), choice(Text.OK), choice(Text.RENAME), chosen = 0)
            .tasks(1).app(Text.TRY_FREE, choice(Text.RUN, acts = true), choice(Text.LATER)).all,
        "chat-which" to t().app(Text.OK_Q, choice(Text.YES), choice(Text.NO), chosen = 1).app(Text.WHICH).app(Body.Steps("t", lines, pick = true)).all,
        "chat-days" to t().app(Text.WHEN, choice(Text.ONCE), choice(Text.EVERY_DAY), choice(Text.PICK_DAYS), chosen = 2).app(Text.WHICH_DAYS)
            .app(Body.WeekDays(setOf(1, 2, 3)), choice(Text.OK)).all,
        "chat-time" to t().app(Text.WHICH_DAYS).app(Body.WeekDays(setOf(1, 3, 5)), choice(Text.OK), chosen = 0).app(Text.WHAT_TIME).me("8:30", "8:30")
            .app(Words(Text.TIME_SET_DAYS, name, Arg.Days(setOf(1, 3, 5)), Arg.Time(510)), choice(Text.OTHER_DAYS)).all,
        "chat-tokens" to t().me("tokens", "токены").app(Body.Strokes(53, 100, fiveHours), choice(Text.OK)).all,
        "chat-out" to t().app(Words(Text.NOT_ENOUGH, name, Arg.Count(14), Arg.Number(8), Arg.At(fiveHours)), choice(Text.WAIT), choice(Text.SEE_PLANS)).all,
        "chat-delete" to t().me("delete morning", "удали утро").app(Words(Text.DELETE_Q, name), choice(Text.DELETE), choice(Text.CANCEL)).all,
    )
}
