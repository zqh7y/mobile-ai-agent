package com.zqh7y.showonce.chat

import com.zqh7y.showonce.chat.parse.Command
import com.zqh7y.showonce.chat.parse.Token
import com.zqh7y.showonce.chat.parse.Which
import com.zqh7y.showonce.chat.parse.acts
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.Task

// Questions of the user about what was done and what will be, and what is said when somebody is thankful, angry or hard to understand.

/** "Is it on?" */
internal fun Talk.isItOn() {
    if (settings.agreedAt == 0L) return home()
    if (!canAct) return askPauseAll()
    goToGeneral()
    say(Text.IS_ON, choices = listOf(choice(Text.SHOW_NEW, Act.Show), choice(Text.ALL_TASKS, Act.Open(Page.TASKS))))
}

/** "Did you send it?" The last run says it. */
internal fun Talk.did(which: Which) {
    val t = lastMeant(which) ?: return say(Text.NOTHING_DONE)
    val last = runs.firstOrNull { it.taskId == t.id }
    go(t.id)
    when {
        last == null -> say(Text.NOT_DONE_YET, Arg.Name(t.name), choices = listOf(choice(Text.RUN, Act.Run(t.id)), choice(Text.WHEN_WORD, Act.AskWhen(t.id))))

        last.how == RunEnd.DONE -> say(Text.LAST_DONE, Arg.Name(t.name), Arg.At(last.start))

        else -> {
            say(Text.LAST_NOT_DONE, Arg.Name(t.name), Arg.At(last.start))
            sayAgain(t)
        }
    }
}

/** "Why did it stop?" That was said already, so it is said once more, with whatever can still be pressed. False when nothing was. */
internal fun Talk.why(which: Which): Boolean {
    val t = lastMeant(which) ?: return false
    val isSaid = lastWords(t).isNotEmpty()
    // "Why didn't it run" has an answer even then, and "why did it stop" has none.
    if (!isSaid && runs.none { it.taskId == t.id } && Token.read(line).none { it.word in didNot }) return false
    go(t.id)
    if (isSaid) sayAgain(t) else did(Which.One(t.id))
    return true
}

private fun Talk.lastMeant(which: Which): Task? = when (which) {
    is Which.One -> task(which.id)
    else -> task(here) ?: task(runs.firstOrNull { task(it.taskId) != null }?.taskId) ?: tasks.singleOrNull()
}

/** How the last run ended, or why there was none. Empty when it went well or nothing of it is in the chat any more. */
private fun Talk.lastWords(t: Task): List<Message> {
    val all = messages.filter { it.chat == t.id }
    val from = all.indexOfLast { it.text in results || it.text in notRun }
    if (from < 0 || all[from].text in well) return emptyList()
    return all.drop(from).takeWhile { it.who == Who.APP && it.at == all[from].at }
}

private fun Talk.sayAgain(t: Task) {
    val same = lastWords(t)
    close { it in same }
    for (m in same) (m.body as? Body.Said)?.let { say(it.words, if (m.isOpen) m.choices else emptyList()) }
}

/** "Continue": what stands under the last run that stopped. Without one there is nothing to go on with, and he is asked. */
internal fun Talk.continues() {
    if (!canAct) return turnOn()
    val open = all(here).lastOrNull { m -> m.asks && m.choices.any { it.word.text in onward } } ?: return task(here)?.let(::about) ?: home()
    press(open, open.choices.indexOfFirst { it.word.text in onward }, typed = true)
}

/** "When does it run?" first gets its answer. Then it can be changed. */
internal fun Talk.tellsWhen(which: Which) {
    if (Token.read(line).none { it.word in asksWhen }) return
    val t = (which as? Which.One)?.let { task(it.id) } ?: unsaid().takeIf { which == Which.Unsaid } ?: return
    talkAbout(t)
    if (plan(t.id)?.on == true) stripes(listOf(t)) else say(Text.NO_TIME, Arg.Name(t.name))
}

/** Only the name was understood. So what can be done with it is offered, and nothing happens. */
internal fun Talk.about(t: Task) {
    talkAbout(t)
    val run = Choice(Words(Text.RUN), Act.Run(t.id), acts = true)
    say(Text.WHAT_WITH, Arg.Name(t.name), choices = listOf(run, choice(Text.WHEN_WORD, Act.AskWhen(t.id)), choice(Text.MORE, Act.Open(Page.TASK, t.id))))
}

/** He is angry about something, and nothing has run that could have gone wrong. */
internal fun Talk.sorry() {
    goToGeneral()
    say(Text.SORRY, choices = listOf(choice(Text.HELP_WORD, Act.Help), choice(Text.REPORT_WORD, Act.Open(Page.REPORT))))
}

/** "Thanks", "bye": that is all he wants. Everybody else who says hello is asked what to do. */
internal fun Talk.greeted() = if (Token.read(line).any { it.word in ends } && tasks.isNotEmpty()) say(Text.GLADLY) else home()

/** "Every 2 hours" was not understood as a command, but it is known why it can't be done. Nothing changes until he presses "When". */
internal fun Talk.onceADay(which: Which) {
    val t = (which as? Which.One)?.let { task(it.id) } ?: unsaid().takeIf { which == Which.Unsaid }
    if (t != null) talkAbout(t)
    say(Text.ONCE_A_DAY, choices = listOfNotNull(t?.let { choice(Text.WHEN_WORD, Act.AskWhen(it.id)) }))
}

/**
 * Several wishes in one line, in this order. Only the last of them may ask something or start something, because nobody could
 * answer two questions. What is left then is said, so that nobody believes it was done.
 */
internal fun Talk.allOf(c: Command.Both, obey: (Command) -> Unit) {
    val (now, later) = c.all.partition(::isDoneAtOnce)
    now.forEach(obey)
    if (later.size > 1) say(Text.ONE_BY_ONE)
    later.firstOrNull()?.let(obey)
}

/** A whole time, for a task that is clear, or a page to look at: it asks nothing. */
private fun Talk.isDoneAtOnce(c: Command): Boolean = when (c) {
    is Command.SetTime -> c.task.isClear(this) && c.wish.minute != null && !c.wish.halfOpen && (c.wish.repeat != null || c.wish.date != null)
    is Command.RemoveTime -> !c.isGuess && c.task.isClear(this)
    is Command.SetLanguage, is Command.SetTheme -> true
    else -> !c.acts
}

private fun Which.isClear(talk: Talk): Boolean = if (this is Which.One) sure && !asks else this == Which.Unsaid && talk.unsaid() != null

/** How a run ended. */
internal val results = Text.entries.filter { it in Text.STOPPED..Text.CUT_SHORT }.toSet() + Text.FINISHED + Text.FINISHED_MINUTES

private val well = setOf(Text.FINISHED, Text.FINISHED_MINUTES)
private val onward = setOf(Text.GO_ON, Text.TRY_AGAIN)
private val asksWhen = setOf("when", "what", "whats", "когда", "сколько", "котором")
private val didNot = setOf("didnt", "not", "hasnt", "wasnt", "doesnt", "isnt", "wont", "не")
private val notRun = setOf(
    Text.MISSED, Text.MISSED_TIME, Text.MISSED_DAY, Text.LOCKED, Text.IN_CALL, Text.SPLIT, Text.BUSY, Text.NOT_INSTALLED, Text.NOT_INSTALLED_NAMELESS,
    Text.CHANGED_APP, Text.CHANGED_APP_NAMELESS,
)
private val ends = setOf(
    "thanks", "thank", "thx", "ty", "thnx", "tysm", "bye", "goodbye", "goodnight", "night", "gn", "cya", "cheers", "great", "nice", "awesome", "perfect",
    "love", "cool", "best", "spasibo", "poka",
    "спасибо", "спс", "спасиб", "пасиб", "пасибо", "благодарю", "пока", "бай", "ночи", "ноки", "снов", "молодец", "молодчина", "умница", "супер", "класс",
    "круто", "отлично", "здорово", "прекрасно", "мерси", "свидания", "встречи", "огонь",
)
