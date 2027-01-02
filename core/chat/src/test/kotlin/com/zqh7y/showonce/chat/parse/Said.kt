package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.TaskName
import com.zqh7y.showonce.chat.TimeWish
import com.zqh7y.showonce.tokens.Repeat
import java.time.ZoneId
import java.time.ZonedDateTime

/** Friday, 25 December 2026, ten in the morning. */
internal val friday: ZonedDateTime = ZonedDateTime.of(2026, 12, 25, 10, 0, 0, 0, ZoneId.of("Asia/Jerusalem"))

/** Tasks in both languages at once, because people mix them. */
internal val tasks = listOf(
    TaskName("t1", "Morning"),
    TaskName("t2", "Work"),
    TaskName("t3", "Streaks"),
    TaskName("t4", "Wolt: go online"),
    TaskName("t5", "Утро"),
    TaskName("t6", "Работа"),
    TaskName("t7", "Серии"),
    TaskName("t8", "Вечерняя смена"),
)

internal fun parser(
    names: List<TaskName> = tasks,
    now: ZonedDateTime = friday,
    hours24: Boolean = true,
    workDays: Set<Int> = setOf(1, 2, 3, 4, 5),
) = Parser(names, now, hours24, workDays)

/** What was understood, short enough for a table. */
internal fun Parser.said(text: String): String = said(parse(text))

private fun Parser.said(c: Command?): String = when (c) {
    null -> "?"
    Command.New -> "new"
    is Command.Run -> "run ${of(c.task)}"
    Command.Again -> "again"
    Command.Tasks -> "tasks"
    is Command.Steps -> "steps ${of(c.task)}"
    is Command.More -> "more ${of(c.task)}"
    is Command.Add -> "add ${of(c.task)}"
    is Command.Rename -> "rename ${of(c.task)} > ${c.name ?: "-"}"
    is Command.Delete -> "delete ${of(c.task)}"
    Command.DeleteEverything -> "delete everything"
    is Command.SetTime -> "time ${of(c.task)} ${of(c.wish)}"
    is Command.Cant -> "can't ${of(c.task)} ${c.what.name.lowercase()}${c.minute?.let { " %d:%02d".format(it / 60, it % 60) }.orEmpty()}"
    is Command.Why -> "why ${of(c.task)}"
    is Command.Did -> "did ${of(c.task)}"
    Command.IsOn -> "on"
    Command.GoOn -> "go on"
    is Command.About -> "about ${of(c.task)}"
    is Command.Both -> c.all.joinToString(" + ") { said(it) }
    Command.Undo -> "undo"
    is Command.RemoveTime -> "no time ${of(c.task)}"
    is Command.AskWhen -> "when ${of(c.task)}"
    is Command.Planned -> "planned ${c.inDays?.let { friday.toLocalDate().plusDays(it.toLong()) } ?: "all"}"
    Command.TokensLeft -> "tokens"
    Command.Plans -> "plans"
    is Command.Open -> "open ${c.page.name.lowercase()}"
    is Command.SetLanguage -> "language ${c.language.name.lowercase()}"
    is Command.SetTheme -> "look ${c.theme.name.lowercase()}"
    Command.Privacy -> "privacy"
    Command.PauseAll -> "pause all"
    Command.TurnOn -> "turn on"
    Command.Report -> "report"
    is Command.Broken -> "broken ${of(c.task)}"
    Command.Help -> "help"
    Command.AreYouAi -> "ai"
    Command.ClearChat -> "clear"
    Command.Greeting -> "greeting"
    Command.Yes -> "yes"
    Command.No -> "no"
    Command.Cancel -> "cancel"
    is Command.Number -> "number ${c.n}"
}

/** A question mark behind the name: not sure. */
private fun Parser.of(w: Which): String = when (w) {
    Which.Unsaid -> "-"
    is Which.One -> names.first { it.id == w.id }.name + if (w.sure) "" else "?"
    is Which.Several -> w.ids.joinToString(" or ") { id -> names.first { it.id == id }.name }
    is Which.Number -> "#${w.n}"
    is Which.Unknown -> "unknown(${w.name})"
}

/** A question mark behind the time: morning or evening? */
private fun of(w: TimeWish): String = listOfNotNull(
    when (w.repeat) {
        Repeat.ONCE -> w.date?.let { "once $it" } ?: "once"
        Repeat.DAILY -> "daily"
        Repeat.DAYS -> w.days.sorted().joinToString(",").ifEmpty { "weekly" }
        null -> if (w.days.isEmpty()) null else "once or weekly ${w.days.sorted().joinToString(",")}"
    },
    w.minute?.let { "%d:%02d".format(it / 60, it % 60) + if (w.halfOpen) "?" else "" },
    w.part?.let { "in the ${it.name.lowercase()}" },
).joinToString(" ")
