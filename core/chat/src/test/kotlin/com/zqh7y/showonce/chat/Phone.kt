package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.StepLine
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.tokens.Moment
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.Timetable
import com.zqh7y.showonce.tokens.TokenState
import com.zqh7y.showonce.tokens.Tokens
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZonedDateTime

/**
 * The rest of the app around the conversation: it keeps what the conversation wants to be kept, shows and runs tasks in
 * the [Lab], and lets the clock go on. After every event it looks at the rules that must never be broken.
 */
class Phone(val lab: Lab = Lab(), var now: ZonedDateTime = ZonedDateTime.parse("2026-12-25T10:00:00+02:00[Europe/Kyiv]")) {
    var chat = Chat()
    var tasks = emptyList<Task>()
    var plans = emptyList<TimePlan>()
    var runs = emptyList<RunRecord>()
    var tokens = TokenState()
    var tier = Tier.FREE
    var offers: Offers? = null
    var on = false
    var blocked: Blocked? = null
    var brand = Brand.OTHER
    var hours24 = true
    var workDays = setOf(1, 2, 3, 4, 5)
    var settings = Settings()
    var mayNotify = false
    var terms = 1

    /** What the app still has to do, in order. */
    val todo = ArrayDeque<Effect>()

    /** Everything it had to do since [quiet]. */
    val did = ArrayList<Effect>()

    /** The page that is open, or null when another app is in front. */
    var page: Page? = Page.CHAT

    /** What the chat said since [quiet], one line for each message. */
    val heard: List<String> get() = chat.messages.filter { it.id > heardUntil }.map { it.line }
    private var heardUntil = 0L
    private var salts = 0
    private var going: Effect? = null
    private var goingSince = now

    /** Everything that happened, to be read when something is wrong. */
    val log = ArrayList<String>()

    /** What went out since a run began at its first step, until everybody got everything. By task. */
    private val rounds = HashMap<String, Round>()

    private class Round(val got: List<Pair<String, String>>, val at: ZonedDateTime)

    /** The user said that everybody gets it again. */
    private val again = HashSet<String>()

    fun world() = World(
        now = now,
        moment = moment,
        salt = "salt${++salts}",
        tasks = tasks,
        plans = plans,
        runs = runs,
        tokens = tokens,
        tier = tier,
        offers = offers,
        on = on,
        blocked = blocked,
        brand = brand,
        hours24 = hours24,
        workDays = workDays,
        settings = settings,
        mayNotify = mayNotify,
        terms = terms,
    )

    private var booted = 1_000_000L
    private var boots = 1
    val moment: Moment get() = now.toInstant().toEpochMilli().let { Moment(it, it - booted, boots) }

    fun task(name: String): Task = tasks.first { it.name == name }

    /** Forgets what was heard and done until now. */
    fun quiet() = apply {
        heardUntil = chat.memory.lastMessage
        did.clear()
    }

    fun later(minutes: Long = 0, seconds: Long = 0, days: Long = 0) = apply { now = now.plusDays(days).plusMinutes(minutes).plusSeconds(seconds) }

    /** On, agreed to, and the first words are over. */
    fun ready() = apply {
        on = true
        settings = settings.copy(agreedAt = 1)
        tell(Event.SwitchedOn)
        quiet()
    }

    /** Writes "hi" to these people. Shown and tried, but on this day nobody got anything yet. */
    fun withMessages(name: String, vararg people: String) = apply {
        tell(Event.Did(Act.Show)).shows {
            open("Chat")
            for (n in people) {
                tap(n)
                send("hi")
                back()
            }
        }
        while (find(Text.OK) == null) presses(if (find(Text.SAME_TEXT) == null) Text.ALWAYS else Text.SAME_TEXT)
        presses(Text.RENAME).types(name).presses(Text.LATER)
        tasks = tasks.map { if (it.name == name) it.copy(hasRun = true, state = TaskState.WORKS) else it }
        rounds.clear()
        lab.got.clear()
        quiet()
    }

    /** A small task that sends nothing, shown and named, but never tried. */
    fun withTask(name: String) = apply {
        tell(Event.Did(Act.Show)).shows {
            open("Taxi")
            tap("Go o")
        }
        presses(Text.RENAME).types(name).presses(Text.LATER)
        quiet()
    }

    // ---- What the user does -----------------------------------------------------------------------------------------

    fun opens() = tell(Event.Opened)

    fun types(text: String) = tell(Event.Typed(text))

    /** The newest choice that is called like this. */
    fun presses(word: Text, name: String? = null) = apply {
        val (m, i) = checkNotNull(find(word, name)) { "nothing to press called $word ${name.orEmpty()} in\n${chat.messages.takeLast(6).joinToString("\n") { it.line }}" }
        tell(Event.Chose(m.id, i))
    }

    fun find(word: Text, name: String? = null): Pair<Message, Int>? = chat.messages.asReversed().filter { it.isOpen }.firstNotNullOfOrNull { m ->
        val i = m.choices.indexOfFirst { it.word.text == word && (name == null || it.word.args == listOf(Arg.Name(name))) }
        if (i < 0) null else m to i
    }

    fun pressesTask(name: String) = tell(Event.PressedTask(task(name).id))

    /** Does what the app is waiting for: shows something. */
    fun shows(end: ShowEnd = ShowEnd.DONE, what: Lab.User.() -> Unit) = apply {
        val request = todo.filterIsInstance<Effect.Show>().single().also { todo -= it }.request
        val id = (chat.memory.errand as? Errand.Change)?.taskId
        val old = tasks.firstOrNull { it.id == id }
        val before = lab.got.size
        val shown = lab.show(request.salt, request.fromHome, end, what)
        val byHand = lab.got.drop(before)
        later(seconds = 20)
        tell(Event.ShowEnded(shown))
        val new = tasks.firstOrNull { it.id == id } ?: return@apply
        // What the user just sent himself counts too, if it is a part of the task now.
        val round = rounds[new.id]
        if (round != null && new != old) goesOut(new, Round(round.got + byHand, round.at))
    }

    /**
     * Lets the app do its run.
     * @param stopBefore something ends it there, usually the user with Stop.
     * @param turn the same run, but it ended in another way.
     */
    fun runs(
        problem: StartProblem? = null,
        reason: StopReason = StopReason.USER,
        turn: (RunResult) -> RunResult = { it },
        stopBefore: (Step) -> Boolean = { false },
    ) = apply {
        val request = todo.filterIsInstance<Effect.Run>().single().also { todo -= it }.request
        val twin = lab.twin()
        val before = lab.got.size
        val mails = lab.mails
        val r = turn(lab.run(request, problem, reason, stopBefore))
        val out = lab.got.drop(before)
        if (request.until != Int.MAX_VALUE) {
            assertWithMessage("went out on the way to a place").that(out).isEmpty()
            assertThat(lab.mails).isEqualTo(mails)
        } else {
            twiceToNobody(request, out, r is RunResult.Done, twin)
        }
        later(seconds = r.millis / 1000 + 1)
        ended(request, r)
    }

    /** The phone is started again. The service comes back as soon as it was unlocked for the first time. */
    fun restarts() = apply {
        booted = now.toInstant().toEpochMilli()
        boots++
        dies()
    }

    /**
     * Android ends the app, and nobody ever hears what became of the run or the show.
     * @param loses a part of what was saved can't be read any more when it starts again.
     */
    fun dies(loses: (() -> Event.Lost)? = null) = apply {
        log += "$now (dies)"
        for (e in todo) {
            if (e !is Effect.Run) continue
            if (e.request.until == Int.MAX_VALUE) lab.run(e.request)
            rounds -= e.request.task.id
        }
        todo.clear()
        going = null
        page = null
        loses?.let { tell(it()) }
        if (on) tell(Event.SwitchedOn)
    }

    /** Whoever got something in a run that ended too early doesn't get it again in the next one of that day. */
    private fun twiceToNobody(request: RunRequest, out: List<Pair<String, String>>, isDone: Boolean, twin: Lab) {
        val t = request.task
        // What counts is the day on which it began.
        val round = rounds[t.id]?.takeIf { t.id !in again && (it.at.toLocalDate() == goingSince.toLocalDate() || it.at.plusHours(3).isAfter(goingSince)) }
        again -= t.id
        val got = round?.got.orEmpty()
        val whole = whole(t, request.texts, twin)
        if (whole != null) {
            for ((who, n) in out.groupingBy { it.first }.eachCount()) {
                val had = got.count { it.first == who }
                assertWithMessage("$who got $had before and $n now, of ${whole[who]} (sent: ${request.sent}, from ${request.from})")
                    .that(n).isAtMost((whole[who] ?: 0).minus(had).coerceAtLeast(0))
            }
        }
        rounds -= t.id
        // The day is the one on which something went out last.
        if (!isDone) goesOut(t, Round(got + out, if (out.isEmpty() && round != null) round.at else now), whole)
    }

    private fun goesOut(t: Task, r: Round, whole: Map<String, Int>? = whole(t, emptyMap(), lab.twin())) {
        val isOver = whole != null && whole.all { (who, n) -> r.got.count { it.first == who } >= n }
        if (r.got.isEmpty() || isOver) rounds -= t.id else rounds[t.id] = r
    }

    /** What everybody gets from a run that goes through. Null when that depends on who is first in the list. */
    private fun whole(t: Task, texts: Map<String, String>, twin: Lab): Map<String, Int>? {
        if (t.steps.any { it.values.byPosition }) return null
        // The chat with somebody can still be open when he isn't in the list any more.
        twin.people += t.people.distinct() - twin.people.toSet()
        twin.help = Lab.Help.HELPS
        val all = t.steps.filter { it.values.askText }.associate { it.id to "asked" }
        val r = twin.run(RunRequest(t, all + texts))
        return if (r is RunResult.Done) twin.got.groupingBy { it.first }.eachCount() else null
    }

    /** By the clock on the wall. */
    fun at(time: String) = apply { now = LocalDateTime.parse(time).atZone(now.zone) }

    /**
     * What is due is found out the real way. The timetable isn't told what ran today: the conversation has marked it in
     * the plans.
     */
    fun looksAtTheClock(phone: PhoneNow = PhoneNow.FREE) = apply {
        val t = Timetable.look(plans, now, phone)
        if (t.start.isNotEmpty() || t.ask.isNotEmpty() || t.missed.isNotEmpty()) tell(Event.TimeCame(t.start, t.ask, t.missed))
    }

    /** To the countdown or to the question whether a task may run now. */
    fun answers(run: Boolean) = apply {
        val ids = when (val e = todo.removeFirstOrNull()) {
            is Effect.CountDown -> listOf(e.taskId)
            is Effect.AskTime -> e.taskIds
            else -> error("nothing was asked")
        }
        tell(Event.TimeAnswered(ids, run))
    }

    fun ended(request: RunRequest, r: RunResult) = apply {
        // Marks are kept before anybody hears how it ended.
        lab.learned?.let { l -> tasks = tasks.map { if (it.id == l.id) it.copy(steps = l.steps, groups = l.groups) else it } }
        lab.learned = null
        tell(Event.RunEnded(request, r))
    }

    // ---- The rest of the app ----------------------------------------------------------------------------------------

    fun tell(e: Event) = apply {
        val before = chat
        val world = world()
        log += "$now ${e.line}"
        val reply = Conversation.on(e, chat, world)
        chat = reply.chat
        chat.messages.filter { it.id > before.memory.lastMessage }.mapTo(log) { "    ${it.line}" }
        reply.effects.filterNot { it is Effect.Keep || it is Effect.SaveTokens || it is Effect.Remember }.mapTo(log) { "    -> ${it.line}" }
        check(e, before, world, reply)
        reply.effects.forEach(::carryOut)
    }

    private fun carryOut(e: Effect) {
        did += e
        when (e) {
            is Effect.Keep -> tasks = if (tasks.any { it.id == e.task.id }) tasks.map { if (it.id == e.task.id) e.task else it } else tasks + e.task

            is Effect.Forget -> {
                tasks = tasks.filter { it.id != e.taskId }
                plans = plans.filter { it.taskId != e.taskId }
                runs = runs.filter { it.taskId != e.taskId }
            }

            is Effect.SetTime -> plans = plans.filter { it.taskId != e.plan.taskId } + e.plan

            is Effect.RemoveTime -> plans = plans.filter { it.taskId != e.taskId }

            is Effect.Remember -> runs = listOf(e.run) + runs

            is Effect.SaveTokens -> tokens = e.state

            is Effect.Change -> settings = e.settings

            is Effect.Open -> page = e.page

            Effect.ComeBack -> page = page ?: Page.CHAT

            is Effect.Show, is Effect.Run -> {
                todo.removeAll { it === going }
                going = e
                goingSince = now
                page = null
                todo += e
            }

            is Effect.CountDown, is Effect.AskTime -> todo += e

            Effect.SwitchOff -> on = false

            else -> Unit
        }
    }

    // ---- Rules that must never be broken ----------------------------------------------------------------------------

    private fun check(e: Event, before: Chat, world: World, reply: Reply) {
        val ids = chat.messages.map { it.id }
        assertWithMessage("numbers of messages after $e").that(ids).isInStrictOrder()
        assertThat(ids.all { it <= chat.memory.lastMessage }).isTrue()
        // Android can end the app at any moment.
        assertThat(Json.decodeFromString<Chat>(Json.encodeToString(chat))).isEqualTo(chat)
        if (e is Event.ShowEnded || e is Event.RunEnded) going = null
        for (a in taken(e, before)) {
            if (a is Act.StartOver) again += a.taskId
            if (a is Act.GoOn) again -= a.taskId
        }
        if (e is Event.Typed && e.text.isNotBlank()) {
            val said = chat.messages.any { it.id > before.memory.lastMessage && it.who == Who.APP }
            assertWithMessage("an answer to $e").that(said || reply.effects.isNotEmpty() || taken(e, before).isNotEmpty()).isTrue()
        }
        for (x in reply.effects) {
            when (x) {
                is Effect.Run -> {
                    mayBegin(world, reply, x)
                    mayRun(world, reply, x.request)
                }

                is Effect.Show -> mayBegin(world, reply, x)

                is Effect.CountDown -> mayComeUp(world, reply, listOf(x.taskId))

                is Effect.AskTime -> mayComeUp(world, reply, x.taskIds)

                is Effect.Forget -> assertWithMessage("$e deletes").that(isYesToDelete(e, before, x.taskId)).isTrue()

                is Effect.Buy, Effect.Restore -> assertWithMessage("nothing is sold").that(world.offers).isNotNull()

                Effect.OpenSubscriptions -> assertWithMessage("nothing is sold").that(world.offers != null || world.tier != Tier.FREE).isTrue()

                is Effect.Open -> if (x.page == Page.PLANS) assertWithMessage("nothing is sold").that(world.offers).isNotNull()

                else -> Unit
            }
        }
        if (world.offers == null) {
            val words = chat.messages.flatMap { m -> listOfNotNull((m.body as? Body.Said)?.words?.text) + m.choices.map { it.word.text } }
            assertWithMessage("words about plans").that(words.filter { it.aboutPlans }).isEmpty()
        }
        val moves = reply.effects.filter { it is Effect.Run || it is Effect.Show || it is Effect.CountDown || it == Effect.ComeBack }
        assertWithMessage("things in front at the same time after $e").that(moves.size).isAtMost(1)
    }

    /** One day, one run. */
    private fun mayComeUp(world: World, reply: Reply, ids: List<String>) {
        assertWithMessage("a time comes up while the app is off").that(world.on).isTrue()
        for (id in ids) {
            val day = reply.chat.memory.due.first { it.taskId == id }.day
            val plan = world.plans.first { it.taskId == id }
            assertWithMessage("$plan").that(plan.on && plan.handled.orEmpty() < day).isTrue()
            if (!world.tasks.first { it.id == id }.warnBeforeRun) continue
            val done = world.runs.filter { it.taskId == id && it.how == RunEnd.DONE }.map { Instant.ofEpochMilli(it.start).atZone(now.zone) }
            // What ran after midnight may have been for the evening before. A time that was set for this one day later on is wanted.
            val today = done.filter { it.toLocalDate().toString() == day && it.hour >= 3 && (plan.repeat != Repeat.ONCE || it.toInstant().toEpochMilli() > plan.from) }
            assertWithMessage("$plan comes up again on $day").that(today).isEmpty()
        }
    }

    private fun mayBegin(world: World, reply: Reply, x: Effect) {
        // Nothing takes an hour. Whatever is older was lost, and doesn't block the app for ever.
        if (goingSince.plusHours(1).isAfter(now)) assertWithMessage("${x.line} while something else is going on").that(going?.line).isNull()
        assertWithMessage("$x while the app is off").that(world.on && world.settings.agreedAt > 0).isTrue()
        assertThat(reply.chat.memory.errand).isNotNull()
    }

    private fun mayRun(world: World, reply: Reply, r: RunRequest) {
        val errand = reply.chat.memory.errand
        val steps = r.task.flat.filterNot { it.step.sometimes }
        if (r.until != Int.MAX_VALUE) {
            val way = steps.subList(r.from, r.until).map { it.step }
            assertWithMessage("on the way to a place").that(way.filter { it.once || it.group != null || it.kind == StepKind.TYPE && it.values.askText }).isEmpty()
            assertThat(errand).isInstanceOf(Errand.Change::class.java)
            return
        }
        val missing = steps.drop(r.from).map { it.step }.filter { it.kind == StepKind.TYPE && it.values.askText && it.doer == Doer.APP && r.texts[it.id].isNullOrBlank() }
        assertWithMessage("texts that nobody was asked for").that(missing).isEmpty()
        assertWithMessage("a task from a file runs without a word").that(!r.task.careful || r.task.id in reply.chat.memory.warned).isTrue()
        val today = world.runs.count { it.taskId == r.task.id && it.steps > 0 && Instant.ofEpochMilli(it.start).atZone(now.zone).toLocalDate() == now.toLocalDate() }
        if (r.task.warnBeforeRun) assertThat(today).isLessThan(Tokens.MOST_RUNS_A_DAY)
        if (!r.task.hasRun) return
        val left = Tokens.now(world.tokens, world.tier, world.moment)
        val need = GoingOn.cost(r.task, RunWish(r.task.id, from = r.from, sent = r.sent))
        assertWithMessage("a run that costs $need of $left").that(left.left == null || need <= left.left!! || left.left == left.of).isTrue()
    }

    /** What the user took, by hand or by typing its word. */
    private fun taken(e: Event, before: Chat): List<Act> = when (e) {
        is Event.Did -> listOf(e.act)

        is Event.Chose, is Event.Typed -> before.messages.filter { it.isOpen }.mapNotNull { m ->
            chat.messages.firstOrNull { it.id == m.id }?.chosen?.let { m.choices[it].act }
        }

        else -> emptyList()
    }

    /** The question stood there, and exactly this one was answered. */
    private fun isYesToDelete(e: Event, before: Chat, taskId: String): Boolean {
        val asked = before.messages.lastOrNull { it.isOpen && it.choices.isNotEmpty() } ?: return false
        val i = asked.choices.indexOfFirst { it.act == Act.Delete(taskId) }
        return when (e) {
            is Event.Chose -> e.message == asked.id && e.choice == i
            is Event.Typed -> i >= 0 && chat.messages.first { it.id == asked.id }.chosen == i
            else -> false
        }
    }
}

private val Event.line: String get() = when (this) {
    is Event.ShowEnded -> "ShowEnded(${shown.end}, ${shown.steps.map { it.kind }})"
    is Event.RunEnded -> "RunEnded($result)"
    is Event.TimeCame -> "TimeCame(${start.map { it.plan.taskId }}, ask ${ask.map { it.plan.taskId }}, missed ${missed.map { it.plan.taskId }})"
    is Event.Loaded -> "Loaded(${tasks.map { it.name }})"
    else -> toString()
}

private val Effect.line: String get() = when (this) {
    is Effect.Show -> "Show(fromHome=${request.fromHome})"
    is Effect.Run -> "Run(${request.task.id}, from ${request.from}, until ${request.until}, sent ${request.sent}, counted ${request.counted})"
    is Effect.Change -> "Change"
    else -> toString()
}

/** A message in one line: "GOT_IT(5)", "OK_Q [YES] [NO]", "> run morning". A yellow choice has a star. */
val Message.line: String get() {
    val what = when (val b = body) {
        is Body.Said -> b.words.line
        is Body.Wrote -> "> ${b.text}"
        is Body.Stripes -> "= " + b.tasks.joinToString(" | ") { it.name }
        is Body.Steps -> (if (b.pick) "pick: " else "steps: ") + b.lines.joinToString(", ") { it.line }
        is Body.Strokes -> "strokes ${b.left}/${b.of}"
        is Body.WeekDays -> "days ${b.days.sorted().joinToString("")}"
    }
    return what + choices.joinToString("") { " [${if (it.acts) "*" else ""}${it.word.line}]" }
}

val Words.line: String get() = if (args.isEmpty()) "$text" else "$text(${args.joinToString(", ") { it.line }})"

private val Arg.line: String get() = when (this) {
    is Arg.Name -> text
    is Arg.Names -> all.joinToString("+")
    is Arg.Number -> "$n"
    is Arg.Count -> "$n"
    is Arg.Time -> "%d:%02d".format(minute / 60, minute % 60)
    is Arg.At -> "at"
    is Arg.Day -> date
    is Arg.Days -> days.sorted().joinToString("")
    is Arg.Price -> text
    is Arg.OfStep -> line.line
    Arg.App -> "app"
    is Arg.Link -> "$word"
}

private val TaskLine.line: String get() = when (this) {
    is TaskLine.One -> step.line
    is TaskLine.Group -> "for ${names.joinToString("+")}: ${steps.joinToString(", ") { it.line }}"
}

private val StepLine.line: String get() = listOfNotNull(say.name.lowercase(), x ?: corner?.name?.lowercase(), row).joinToString(" ")
