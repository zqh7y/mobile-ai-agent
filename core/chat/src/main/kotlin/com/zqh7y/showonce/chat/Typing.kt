package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.chat.parse.Command
import com.zqh7y.showonce.chat.parse.Opposites
import com.zqh7y.showonce.chat.parse.Parser
import com.zqh7y.showonce.chat.parse.Which
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.Tokens

// What the user types: an answer, or a short command.

internal fun Talk.typed(text: String) {
    val typed = text.trim()
    if (typed.isEmpty()) return
    line = typed
    val question = all(here).bottom()
    val asked = message(memory.question)
    // Something else was asked since then, and an answer is for the question that stands at the bottom.
    val waiting = memory.waiting.takeIf { asked != null && question()?.id == asked.id }
    add(Who.USER, Body.Wrote(typed))
    wrote = memory.lastMessage
    val parser = Parser(tasks.map { TaskName(it.id, it.name) }, world.now, world.hours24, world.workDays)
    val answer = parser.answer(typed).takeIf { question?.text in questions && !isName(typed, question) }
    // Nobody calls a task "No". He doesn't want another name.
    val keepsName = waiting is Waiting.NewName && parser.answer(typed).let { it == Command.No || it == Command.Cancel }
    if (waiting != null && (isCancel(typed) || keepsName)) {
        if (asked != null && presses(asked, setOf(Text.CANCEL))) return
        stopWaiting()
        return say(Text.OK)
    }
    when (waiting) {
        null -> obey(answer ?: parser.parse(typed), question)

        is Waiting.NewName -> answered { newName(waiting.taskId, typed) }

        is Waiting.NewText -> answered { newText(waiting, typed) }

        is Waiting.RunTexts -> answered { runText(waiting.wish, typed) }

        is Waiting.Time -> if (!isTime(waiting, typed, parser)) {
            val c = answer ?: parser.parse(typed)
            if (c != null) obey(c, question) else setTime(waiting.taskId, waiting.wish)
        }
    }
}

private fun Talk.answered(use: () -> Unit) {
    stopWaiting()
    use()
}

/** Only the word itself. A name or a message can be almost anything. */
private fun isCancel(typed: String): Boolean = typed.lowercase().trim('.', '!', ' ') in setOf("cancel", "отмена")

/** One of the tasks to choose from is called like this. */
private fun isName(typed: String, question: Message?): Boolean =
    question?.choices.orEmpty().any { c -> c.word.text == Text.JUST_NAME && c.word.args.any { it is Arg.Name && Clean.text(it.text) == Clean.text(typed) } }

/** What the app said last, if it can be answered. */
internal fun List<Message>.bottom(): Message? = lastOrNull { it.who == Who.APP && (it.body as? Body.Said)?.small != true }?.takeIf { it.asks }

private fun Talk.obey(c: Command?, question: Message?) {
    if (picks(question, c)) return
    if (c !is Command.Yes && c !is Command.No && c !is Command.Cancel && c !is Command.Number && c != null) stopWaiting()
    when (c) {
        null -> unknown(question)

        Command.New -> startShow()

        is Command.Run -> forTask(c.task) { Act.Run(it) }

        // Under "I didn't see any steps. Again?" it is a yes.
        Command.Again -> if (!presses(question, setOf(if (question?.text == Text.NOTHING_SEEN) Text.YES else Text.TRY_AGAIN))) {
            // What ran by the clock may not even be seen in here.
            val last = runs.firstOrNull { task(it.taskId) != null }?.taskId?.takeIf { task(here) == null && it == memory.topic }
            forTask(last?.let { Which.One(it) } ?: Which.Unsaid) { Act.Run(it) }
        }

        Command.Tasks -> allTasks()

        is Command.Steps -> forTask(c.task) { Act.Steps(it) }

        is Command.More -> forTask(c.task) { Act.Open(Page.TASK, it) }

        is Command.Add -> forTask(c.task) { Act.AddAfter(it) }

        is Command.Rename -> renameCommand(c)

        is Command.Delete -> {
            // The word on the button of the question that stands there.
            val i = question?.choices?.indexOfFirst { it.act is Act.Delete }?.takeIf { it >= 0 && c.task == Which.Unsaid }
            if (question != null && i != null) press(question, i, typed = true) else forTask(c.task) { Act.AskDelete(it) }
        }

        Command.DeleteEverything -> openPage(Page.SETTINGS)

        is Command.SetTime -> forTask(c.task) { Act.SetTime(it, c.wish) }

        is Command.RemoveTime -> forTask(c.task) { Act.RemoveTime(it) }

        is Command.AskWhen -> forTask(c.task) { Act.AskWhen(it) }

        is Command.Planned -> planned(c.inDays)

        Command.TokensLeft -> tokensLeft()

        Command.Plans -> openPage(Page.PLANS)

        is Command.Open -> openPage(c.page)

        is Command.SetLanguage -> {
            goToGeneral()
            settings = settings.copy(language = c.language)
            say(Text.LANGUAGE_SET)
        }

        is Command.SetTheme -> {
            goToGeneral()
            settings = settings.copy(theme = c.theme)
            say(Text.LOOK_SET)
        }

        Command.Privacy -> {
            goToGeneral()
            say(Text.PRIVACY, choices = listOf(choice(Text.READ_ALL, Act.Open(Page.WHAT_I_SEE))))
        }

        Command.PauseAll -> askPauseAll()

        Command.TurnOn -> turnOn()

        Command.Report -> report()

        is Command.Broken -> forTask(c.task) { Act.AskStep(it) }

        Command.Help -> help()

        Command.AreYouAi -> {
            goToGeneral()
            say(Text.NOT_AI)
        }

        Command.ClearChat -> askClear()

        Command.Greeting -> home()

        // "OK" behind something that was only said means that he read it. Nothing starts because of that.
        Command.Yes -> {
            val isAsked = question?.text in questions
            if (!presses(question, yes, mayAct = isAsked)) if (isAsked) unknown(question) else thanks()
        }

        Command.No, Command.Cancel -> declines(question, isLater = c == Command.Cancel)

        is Command.Number -> number(c.n, question)
    }
}

/** He has read what was said. In the chat of a task that is all. */
private fun Talk.thanks() = if (task(here) == null) home() else say(Text.OK)

/** "No" or "later" */
private fun Talk.declines(question: Message?, isLater: Boolean) {
    val step = memory.setup?.ask?.firstOrNull()?.stepId
    when {
        question?.text == Text.NAME_IT -> presses(question, setOf(if (isLater) Text.OK else Text.RENAME))

        presses(question, no) -> Unit

        // The safest answer is in the task already. There is still its name, and the first try.
        question != null && step != null && question.choices.any { (it.act as? Act.Settle)?.stepId == step } -> {
            close { it.id == question.id }
            skipQuestion()
        }

        else -> {
            stopWaiting()
            say(Text.OK)
        }
    }
}

// ---- Which task? ----------------------------------------------------------------------------------------------------

/** Does it with the task that was meant. If that isn't clear, the user picks one. */
private fun Talk.forTask(w: Which, act: (String) -> Act) {
    when (w) {
        is Which.One -> {
            val t = task(w.id) ?: return gone()
            val a = act(t.id)
            // Letters were guessed. Nothing goes out to anybody because of that, and nothing does the opposite of what was typed.
            val isRisky = !w.sure && (a is Act.Run || a is Act.SetTime) && (t.warnBeforeRun || Opposites.differ(line, t.name))
            if (!isRisky) return act(a)
            talkAbout(t)
            say(Text.DID_YOU_MEAN, Arg.Name(t.name), choices = listOf(Choice(Words(Text.YES), a, acts = a is Act.Run), choice(Text.CANCEL, Act.Nothing)))
        }

        is Which.Several -> pick(w.ids.mapNotNull(::task), act)

        is Which.Number -> {
            val id = visible().getOrNull(w.n - 1)
            when {
                id == null -> pick(Likely.now(tasks, runs, world.now), act)
                task(id) == null -> gone()
                else -> act(act(id))
            }
        }

        is Which.Unknown -> {
            if (tasks.isEmpty()) return home()
            say(Text.NO_SUCH_TASK, Arg.Name(w.name), choices = listOf(choice(Text.ALL_TASKS, Act.Open(Page.TASKS)), choice(Text.SHOW_NEW, Act.Show)))
        }

        Which.Unsaid -> {
            val t = unsaid()
            if (t == null) pick(Likely.now(tasks, runs, world.now), act) else act(act(t.id))
        }
    }
}

/** "Which one?" The name alone doesn't mean "run it" then, but whatever was asked about. */
private fun Talk.picks(question: Message?, c: Command?): Boolean {
    val which = (c as? Command.Run)?.task ?: return false
    if (question?.text != Text.WHICH_TASK) return false
    val names = question.choices.filter { it.word.text == Text.JUST_NAME }
    val one = when (which) {
        is Which.One -> names.firstOrNull { which.sure && it.act.task == which.id }
        is Which.Number -> names.getOrNull(which.n - 1)
        is Which.Several, is Which.Unknown, Which.Unsaid -> null
    }
    if (one != null) {
        press(question, question.choices.indexOf(one), typed = true)
    } else {
        close { it.id == question.id }
        forTask(which) { names.first().act.about(it) }
    }
    return true
}

/** The same thing for another task. */
private fun Act.about(id: String): Act = when (this) {
    is Act.Open -> copy(taskId = id)
    is Act.Run -> copy(taskId = id)
    is Act.Steps -> copy(taskId = id)
    is Act.AddAfter -> copy(taskId = id)
    is Act.AskName -> copy(taskId = id)
    is Act.Rename -> copy(taskId = id)
    is Act.AskDelete -> copy(taskId = id)
    is Act.AskWhen -> copy(taskId = id)
    is Act.SetTime -> copy(taskId = id)
    is Act.RemoveTime -> copy(taskId = id)
    is Act.AskStep -> copy(taskId = id)
    else -> this
}

private fun Talk.pick(some: List<Task>, act: (String) -> Act) {
    if (some.isEmpty()) return home()
    val names = some.take(MOST_NAMES).map { t -> choice(Text.JUST_NAME, act(t.id), Arg.Name(t.name)) }
    val all = choice(Text.ALL_TASKS, Act.Open(Page.TASKS)).takeIf { tasks.size > names.size }
    say(Text.WHICH_TASK, choices = names + listOfNotNull(all, choice(Text.CANCEL, Act.Nothing)))
}

/**
 * Ids of the tasks in the order the user sees them. A single name in the chat is no list, and a task that was deleted keeps its
 * line there. So it keeps its number, too. A list in the open chat comes first.
 */
private fun Talk.visible(): List<String> {
    val lists = messages.filter { m -> (m.body as? Body.Stripes)?.tasks.orEmpty().size > 1 }
    val last = lists.lastOrNull { it.chat == here } ?: lists.lastOrNull()
    return (last?.body as? Body.Stripes)?.tasks?.map { it.id } ?: tasks.map { it.id }
}

private fun Talk.renameCommand(c: Command.Rename) {
    val typed = c.name
    val which = c.task
    // Whoever picks the task by hand was asked enough.
    if (typed == null) return forTask(which) { Act.AskName(it) }
    val t = when (which) {
        is Which.One -> task(which.id)
        is Which.Number -> task(visible().getOrNull(which.n - 1))
        Which.Unsaid -> unsaid()
        is Which.Several, is Which.Unknown -> null
    }
    if (t == null) forTask(which) { Act.Rename(it, Naming.tidy(typed)) } else askRename(t, typed)
}

// ---- Yes, no and numbers --------------------------------------------------------------------------------------------

private fun Talk.presses(question: Message?, words: Set<Text>, mayAct: Boolean = true): Boolean {
    val more = when (question?.text) {
        // "Show me the first real one?"
        Text.ON_FIRST, Text.HOME_EMPTY -> Text.SHOW_NEW

        // "Send everything once more?"
        Text.NOTHING_LEFT -> Text.FROM_START

        else -> null
    }
    val all = if (words === yes) words + listOfNotNull(more) else words
    val i = question?.choices?.indexOfFirst { it.word.text in all && (mayAct || !it.acts) } ?: -1
    if (question == null || i < 0) return false
    press(question, i, typed = true)
    return true
}

private fun Talk.number(n: Int, question: Message?) {
    val names = question?.choices.orEmpty().filter { it.word.text == Text.JUST_NAME }
    val steps = (question?.body as? Body.Steps)?.takeIf { it.pick }
    val line = steps?.let { task(it.taskId) }?.takeIf { n in 1..Notes.count(it) }?.let { t ->
        // On the screen the lines are numbered. Only a number that no line has can be one of the steps, as "Stopped at step 8" counts them.
        (n - 1).takeIf { it in steps.lines.indices } ?: steps.lines.indexOfLast { Notes.number(t, it)?.let { first -> first <= n } == true }.takeIf { it >= 0 }
    }
    when {
        question != null && n in 1..names.size -> press(question, question.choices.indexOf(names[n - 1]), typed = true)
        question != null && line != null -> pressedLine(Event.PressedLine(question.id, line))
        else -> unknown(question)
    }
}

/** Says so, and asks the same thing again if something was asked. */
private fun Talk.unknown(question: Message?) {
    val words = (question?.body as? Body.Said)?.words
    if (question == null || words == null || words.text !in questions) {
        val all = choice(Text.ALL_TASKS, Act.Open(Page.TASKS)).takeIf { tasks.isNotEmpty() }
        return say(Text.UNKNOWN, choices = listOfNotNull(choice(Text.SHOW_NEW, Act.Show), all, choice(Text.HELP_WORD, Act.Help)))
    }
    say(Text.UNKNOWN)
    close { it.id == question.id }
    say(words, question.choices)
    if (memory.question == question.id) memory = memory.copy(question = memory.lastMessage)
}

// ---- Things that are only said --------------------------------------------------------------------------------------

private fun Talk.allTasks() {
    if (tasks.isEmpty()) return home()
    goToGeneral()
    say(Text.YOUR_TASKS, Arg.Count(tasks.size))
    manyStripes(tasks)
}

/** Too many to read here are on a page of their own, which has a search. */
internal fun Talk.manyStripes(some: List<Task>) =
    stripes(some.take(MOST_STRIPES), listOfNotNull(choice(Text.ALL_TASKS, Act.Open(Page.TASKS)).takeIf { some.size > MOST_STRIPES }))

internal fun Talk.stepsOf(taskId: String) {
    val t = task(taskId) ?: return gone()
    talkAbout(t)
    say(Text.STEPS_OF, Arg.Name(t.name))
    steps(t, choices = listOf(choice(Text.MORE, Act.Open(Page.TASK, t.id))))
}

internal fun Talk.tokensLeft() {
    goToGeneral()
    val n = Tokens.now(tokens, world.tier, world.moment)
    val left = n.left
    val fullAt = n.fullAt
    when {
        left == null -> say(Text.NO_LIMIT)
        fullAt == null -> say(Text.TOKENS_FULL, Arg.Count(left))
        else -> say(Text.TOKENS, Arg.Count(left), Arg.At(fullAt))
    }
    add(Who.APP, Body.Strokes(left, n.of, fullAt), listOfNotNull(choice(Text.SEE_PLANS, Act.Open(Page.PLANS)).takeIf { world.tier != Tier.FOREVER }))
}

internal fun Talk.help() {
    goToGeneral()
    val both = listOf(choice(Text.SHOW_NEW, Act.Show), choice(Text.ALL_TASKS, Act.Open(Page.TASKS)))
    val example = Likely.now(tasks, runs, world.now, most = 1).singleOrNull()
    say(Text.HELP, choices = if (example == null) both.take(1) else emptyList())
    if (example != null) say(Text.HELP_EXAMPLES, Arg.Name(example.name), choices = both)
}

internal fun Talk.report() {
    goToGeneral()
    say(Text.REPORT_INTRO)
    open(Page.REPORT)
}

internal fun Talk.openPage(page: Page, taskId: String? = null) {
    when {
        // As long as nothing is sold, there is no such page.
        page == Page.PLANS && world.offers == null -> tokensLeft()

        page == Page.TASK && task(taskId) == null -> gone()

        else -> {
            task(taskId)?.let(::go) ?: goToGeneral()
            say(Text.HERE)
            open(page, taskId)
        }
    }
}

/** What "yes" means under a question. One with two ways to go has none of them. */
private val yes = setOf(
    Text.YES, Text.OK, Text.RUN, Text.GO_ON, Text.TRY_AGAIN, Text.TRY_IT, Text.TURN_ON, Text.SAME_TEXT, Text.DELETE, Text.REMOVE, Text.CLEAR, Text.TURN_OFF,
    Text.RENAME,
)
private val no = setOf(Text.NO, Text.CANCEL, Text.LATER, Text.WAIT, Text.ASK_ME)

/** What isn't one of these is only said, and the choices under it are an offer. */
internal val questions = setOf(
    Text.STILL_OFF, Text.ON_FIRST, Text.SWITCHED_OFF, Text.PAUSE_ALL_Q, Text.CLEAR_Q, Text.WHICH_TASK, Text.DID_YOU_MEAN, Text.NOTHING_SEEN, Text.CUT_OFF,
    Text.END_LOST,
    Text.Q_TEXT, Text.Q_LIST, Text.Q_SWITCH_ON, Text.Q_SWITCH_OFF, Text.Q_DATE, Text.Q_DELETE, Text.Q_DELETE_NAMELESS, Text.NAME_IT, Text.RENAME_Q, Text.TRY,
    Text.TRY_FREE, Text.TRY_SENDS, Text.OK_Q, Text.UNFINISHED, Text.NOTHING_LEFT, Text.FROM_FILE, Text.GO_THERE, Text.ONLY_OPEN, Text.IT_COUNTS,
    Text.REMOVE_STEP_Q, Text.REMOVE_PERSON_Q, Text.ONLY_STEP, Text.DELETE_Q, Text.WHEN, Text.WHICH_DAY, Text.WHAT_TIME, Text.MORNING_OR_EVENING,
    Text.ONCE_OR_WEEKLY, Text.TIME_OVER,
)

private const val MOST_NAMES = 6
private const val MOST_STRIPES = 10
