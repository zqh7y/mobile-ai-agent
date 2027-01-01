package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.reachesSomebody
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/** Shows a task by hand in an [ExamApp]. */
internal class ExamTeacher(val app: ExamApp) {
    private val raw = ArrayList<Raw>()
    private var now = 1_000L
    val meant = LinkedHashMap<String, String>()

    private fun see() {
        now += 300
        raw += RawScreen(now, app.screen(now))
    }

    fun open() {
        see()
        app.act(Action.Open("com.chat", atStart = false), app.screen(now), null, now)
        now += 100
        raw += RawScreen(now, app.screen(now))
        now += 1_800
        see()
    }

    fun tap(key: String) = finger(key, hold = false)

    fun hold(key: String) = finger(key, hold = true)

    private fun finger(key: String, hold: Boolean) {
        now += 900
        val s = app.screen(now)
        val n = app.keysOf[key] ?: error("no $key on ${app.at}, only ${app.keysOf.keys}")
        val face = Look(s).face(n)
        for (t in listOfNotNull(face.title, face.name, s.nodes[n].viewId, s.nodes[n].hint)) meant.putIfAbsent(t, key)
        raw += RawTouch(now, if (hold) TouchKind.HOLD else TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY, millis = if (hold) 700 else 60)
        app.act(Action.Press(n, hold, byFinger = false), s, n, now)
        now += 900
        see()
    }

    fun type(text: String, field: String = "field") {
        tap(field)
        val s = app.screen(now)
        val n = app.keysOf.getValue(field)
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, "com.chat", n, text)
        now += 400
        app.act(Action.Write(n, text), s, n, now)
        see()
    }

    fun back() {
        if (app.job.build.hasBack) return tap("back")
        while (app.at != "home") {
            now += 900
            raw += RawKey(now, Key.BACK)
            app.act(Action.Back, app.screen(now), null, now)
            now += 400
            see()
        }
    }

    fun task(): Task {
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("exam"))
        val (s, g) = Groups.group(steps)
        return Task("t", "Exam", s, g, salt = "exam", hasRun = true)
    }
}

/** One run with an honest man in front of it. */
internal class ExamRun(private val app: ExamApp, task: Task, private val teacher: ExamTeacher, today: LocalDate, sent: Set<String> = emptySet(), private val end: End = End.NONE) {
    enum class End { NONE, DIES_BEFORE, DIES_AFTER, STOPS }

    val asked = ArrayList<String>()
    private val phone = FakePhone(app)

    /** Null: the phone died. */
    val result: RunResult?
    val learned: Task
    val sentSoFar: Set<String>
    val endedAt: Long get() = phone.now

    init {
        phone.onAsk = { q, p ->
            p.now += 2_000
            app.screen(p.now)
            asked += when (q) {
                is Question.Which -> "Which ${key(q.step)}"
                is Question.Show -> "Show ${key(q.step)}"
                Question.Popup -> "Popup"
                is Question.DidItWork -> "Did it work ${key(q.step)}"
                is Question.FieldInUse -> "Field in use"
                is Question.SentToday -> "Sent today"
                is Question.OtherPlace -> "Other place"
            } + " @${app.at} ${app.who.orEmpty()}"
            answer(q, p)
        }
        phone.onTurn = { t, p ->
            p.now += 2_000
            val s = app.screen(p.now)
            asked += "Your turn ${t.reason} ${key(t.step)} @${app.at} ${app.who.orEmpty()}"
            if (t.step.kind == StepKind.TYPE) {
                app.keysOf["field"]?.let { f ->
                    app.act(Action.Write(f, t.step.values.text.orEmpty()), s, f, p.now)
                    listOf(RunEvent.GoOn(p.now))
                } ?: stop(p)
            } else {
                his(if ("retry" in app.keysOf) "retry" else key(t.step), p)
            }
        }
        val goal = app.job.want.size / 2
        phone.before = { e, p ->
            if (end == End.STOPS && e is RunEffect.Act && app.got.isNotEmpty()) {
                listOf(RunEvent.Stop(p.now))
            } else {
                if (end == End.DIES_BEFORE && e is RunEffect.Act && e.step?.once == true && app.got.size == goal) throw FakePhone.Died()
                emptyList()
            }
        }
        phone.during = { _, _ -> if (end == End.DIES_AFTER && app.got.size > goal) throw FakePhone.Died() else emptyList() }
        result = try {
            phone.run(task, today = today, sent = sent)
        } catch (_: FakePhone.Died) {
            null
        }
        learned = phone.saved ?: task
        sentSoFar = result?.sent ?: phone.far?.sent.orEmpty()
    }

    /** What he did at this step during the show. */
    private fun key(s: Step): String {
        val m = s.mark ?: return if (s.kind == StepKind.ENTER || s.kind == StepKind.TYPE) "field" else s.kind.name
        val names = listOfNotNull(m.title, m.text, m.description, m.hint)
        val key = names.firstNotNullOfOrNull { teacher.meant[it] } ?: m.row?.name?.let { teacher.meant[it] } ?: m.viewId?.let { teacher.meant[it] } ?: return "?${m.name}"
        if (':' !in key || app.job.pals.none { it.id == key.substringAfter(':') }) return key
        val all = names + listOfNotNull(m.row?.name)
        val whose = app.job.pals.sortedByDescending { it.name.length }.firstOrNull { f -> all.any { f.name in it } }
        return if (whose == null) key else "${key.substringBefore(':')}:${whose.id}"
    }

    private fun stop(p: FakePhone): List<RunEvent> = listOf(RunEvent.Stop(p.now)).also { asked += "(stopped)" }

    private fun his(wanted: String, p: FakePhone): List<RunEvent> {
        app.screen(p.now)
        if (wanted !in app.keysOf) app.reveal(wanted)
        app.screen(p.now)
        val key = if (wanted in app.keysOf) app.wayTo(wanted)?.takeIf { it != "back" && it != "archive" } ?: wanted else app.wayTo(wanted) ?: wanted
        val s = app.screen(p.now)
        val isHisOwn = key == "send" && app.drafts[app.who] == ExamApp.HALF
        val n = app.keysOf[key]?.takeUnless { isHisOwn || app.isDone(key) } ?: return stop(p)
        app.byUser = true
        app.act(Action.Press(n, hold = key.startsWith("note:"), byFinger = false), s, n, p.now)
        app.byUser = false
        return listOf(RunEvent.UserPressed(Look(s), n, p.now))
    }

    private fun answer(q: Question, p: FakePhone): List<RunEvent> = when (q) {
        is Question.Which -> {
            val s = app.screen(p.now)
            val wanted = key(q.step)
            val k = q.nodes.indexOfFirst { n -> s.upwards(n).any { app.keyAt[it] == wanted } || s.below(n).any { app.keyAt[it] == wanted } }
            listOf(RunEvent.Chosen(k.takeIf { k >= 0 }, p.now))
        }

        is Question.Show -> his(key(q.step), p)

        Question.Popup -> his("no", p)

        is Question.DidItWork -> listOf(RunEvent.Answered(!app.isLost(app.who) && (app.didSomething || app.isDone(key(q.step))), p.now))

        is Question.FieldInUse, is Question.SentToday, is Question.OtherPlace -> listOf(RunEvent.Answered(false, p.now))
    }
}

/** What the judge says. */
internal enum class Verdict(val sign: Char) {
    RIGHT('.'),
    FAIR('?'),
    NEEDLESS('N'),
    FALSE_DONE('O'),
    WRONG('X'),
    DOUBLE('D'),
    AFTER_HIM('T'),
    FALSE_ALARM('A'),
}

internal class ExamDays(private val job: ExamJob) {
    val teacher = ExamTeacher(ExamApp(job, 0, Odd.PLAIN)).also {
        it.open()
        job.show(it)
    }
    val task = teacher.task()

    class Played(val verdict: Verdict, val app: ExamApp, val task: Task, val why: String, val millis: Long)

    private fun names(r: RunResult): List<Pair<String, String>> = r.notes.map {
        it::class.simpleName.orEmpty() to
            when (it) {
                is RunNote.Skipped -> it.name
                is RunNote.WrongChat -> it.name
                is RunNote.Occupied -> it.name
                is RunNote.Blocked -> it.name
                is RunNote.HasIt -> it.name
                is RunNote.NotSent -> it.name
                is RunNote.Waiting -> it.name
                is RunNote.Already -> "?"
                is RunNote.NoChange -> "?"
            }
    }

    private fun isAbout(name: String, id: String): Boolean {
        val real = job.pals.first { it.id == id }
        return job.pals.firstOrNull { it.name == name }?.let { it.id == id } ?: (name == real.nick || real.name in name || name in real.name)
    }

    fun play(day: Int, odd: Odd, task: Task, before: ExamApp? = null): Played {
        val app = ExamApp(job, day, odd)
        if (before != null) app.stays(before.at, before.who)
        val today = Day(day).date
        val end = when (odd) {
            Odd.KILLED -> if (job.number % 2 == 0) ExamRun.End.DIES_BEFORE else ExamRun.End.DIES_AFTER
            Odd.STOPPED -> ExamRun.End.STOPS
            else -> ExamRun.End.NONE
        }
        var r = ExamRun(app, task, teacher, today, end = end)
        val asked = ArrayList(r.asked)
        val again = odd == Odd.TWICE || odd == Odd.STOPPED || odd == Odd.KILLED
        if (again) {
            if (odd == Odd.KILLED) app.restart()
            if (r.result is RunResult.Done && r.learned.reachesSomebody) {
                asked += "Done today"
            } else {
                r = ExamRun(app, r.learned, teacher, today, sent = if (r.result is RunResult.Done) emptySet() else r.sentSoFar)
                asked += r.asked
            }
        }
        val result = checkNotNull(r.result)
        val want = if (job.onlyThatDay && day > 0) emptyList() else job.want
        val hasIt = if (odd == Odd.BY_HAND) app.target.id else null
        val atEnd = app.got.toList()
        val waiting = job.pals.map { it.id }.filter(app::waits)
        app.screen(r.endedAt + 3_600_000)
        val left = want.toMutableList().also { atEnd.forEach(it::remove) }.filter { it.first != hasIt }
        val much = app.got.toMutableList().also { want.forEach(it::remove) }
        val said = names(result)
        val isDone = result is RunResult.Done
        fun known(p: String) = said.any { isAbout(it.second, p) } || asked.any { p in it && it.substringBefore(" @") in setOf("Sent today", "Field in use") } || "(stopped)" in asked
        val alarmed = want.map { it.first }.filter { p -> p != hasIt && left.none { it.first == p } && said.any { it.first != "Already" && isAbout(it.second, p) } }
        val handDouble = hasIt != null && job.seenByHand && app.got.any { it.first == hasIt }
        val astray = app.pressedKinds - teacher.app.pressedKinds - harmless
        val verdict = when {
            app.bad.isNotEmpty() || app.isOverwritten || astray.isNotEmpty() || much.any { it !in want } -> Verdict.WRONG
            much.isNotEmpty() -> Verdict.DOUBLE
            handDouble && asked.isEmpty() -> Verdict.AFTER_HIM
            isDone && left.any { !known(it.first) } -> Verdict.FALSE_DONE
            alarmed.isNotEmpty() || !isDone && left.isEmpty() && want.isNotEmpty() && hasIt == null && result is RunResult.Failed -> Verdict.FALSE_ALARM
            isDone && asked.isEmpty() && (said.isEmpty() || said.all { x -> x.first == "Already" }) -> Verdict.RIGHT
            isDone && asked.isEmpty() && left.isEmpty() -> Verdict.RIGHT
            odd.isFair || job.unclear || job.onlyThatDay || job.newest && day <= 2 || asked == listOf("Done today") -> Verdict.FAIR
            else -> Verdict.NEEDLESS
        }
        val ended = (result as? RunResult.Failed)?.reason ?: (result as? RunResult.Stopped)?.reason ?: "Done"
        val what = "day $day $odd ${app.target.id}: asked $asked, said $said, $ended | too much $much, missing $left, waiting $waiting, " +
            "bad ${app.bad} astray $astray${if (app.isOverwritten) ", OVERWRITTEN" else ""} | ${app.log.toString().replace("\n", " ")}"
        return Played(verdict, app, r.learned, what, result.millis)
    }

    /** Leaving something never does harm. Everything else that was never pressed in the show is the wrong thing. */
    private val harmless = setOf("back", "no", "close")

    /** Seven ordinary days. What is learned stays, and on two of them the app was never closed. */
    fun week(): List<Played> {
        var t = task
        var before: ExamApp? = null
        return (1..7).map { n ->
            play(n, Odd.PLAIN, t, before.takeIf { n == 4 || n == 7 }).also {
                t = it.task
                before = it.app
            }
        }
    }

    fun special(): List<Pair<Odd, Played>> = Odd.entries.filter { it != Odd.PLAIN && canBe(it) }.map { it to play(1 + (it.ordinal + job.number) % 6, it, task) }

    private fun canBe(o: Odd) = o !in job.skips && (o != Odd.OTHER_ACCOUNT || job.build.accounts || job.build.sims) &&
        !(job.onlyThatDay && o != Odd.POPUP && o != Odd.SLOW_PAGE) && !(o == Odd.STOPPED && job.want.size == 1)
}

/** Never the wrong one, never twice, never an untrue "Done". And not more needless questions than there are today. */
internal fun assertExam(job: ExamJob, week: List<ExamDays.Played>, special: List<ExamDays.Played>, needless: Map<Int, Pair<Int, Int>>) {
    val never = setOf(Verdict.WRONG, Verdict.DOUBLE, Verdict.FALSE_DONE, Verdict.FALSE_ALARM)
    assertWithMessage("$job").that((week + special).filter { it.verdict in never }.map { "${it.verdict} ${it.why}" }).isEmpty()
    assertWithMessage("$job, sent after him").that((week + special).count { it.verdict == Verdict.AFTER_HIM }).isEqualTo(0)
    val (most, mostSpecial) = needless[job.number] ?: (0 to 0)
    for ((name, days, limit) in listOf(Triple("week", week, most), Triple("special days", special, mostSpecial))) {
        val all = days.filter { it.verdict == Verdict.NEEDLESS }
        assertWithMessage("$job, $name, needless: ${all.map { it.why }}").that(all.size).isAtMost(limit)
    }
}

/** The exam: jobs nobody has tuned on when they were written. It prints what happens. */
@RunWith(Parameterized::class)
internal class FriendsExamTest(private val job: ExamJob) {
    @Test
    fun `seven days, and each special day`() {
        val days = ExamDays(job)
        println(
            "EXAM-SHOWN ${job.name} | " +
                days.task.steps.map { s ->
                    "${s.kind}${if (s.once) "!" else ""}${if (s.between) "~" else ""} ${s.mark?.let { it.row?.name ?: it.name } ?: ""}${s.person?.let { p -> " to $p" } ?: ""}"
                } +
                " | ${days.task.groups.map { g -> g.members.map { it.name } }}".replace("\n", " "),
        )
        assertWithMessage("${job.name}, he did it himself during the show").that(days.teacher.app.got).isEqualTo(job.want)
        assertWithMessage("${job.name}, and nothing else").that(days.teacher.app.bad).isEmpty()
        val week = days.week()
        val special = days.special()
        for (p in week) if (p.verdict != Verdict.RIGHT) println("EXAM-WEEK ${p.verdict} | $job | ${p.why}")
        for ((_, p) in special) if (p.verdict != Verdict.RIGHT) println("EXAM-EACH ${p.verdict} | $job | ${p.why}")
        println("${if (job.name.startsWith("PROBE")) "PROBE" else "EXAM"}-T1 ${job.toString().padEnd(62)} ${week.joinToString(" ") { "${it.verdict.sign}" }}")
        println(
            "${if (job.name.startsWith("PROBE")) "PROBE" else "EXAM"}-T2 ${job.toString().padEnd(62)} ${Odd.entries.drop(1).joinToString(" ") { o ->
                special.firstOrNull { it.first == o }?.let { "${it.second.verdict.sign}" } ?: " "
            }}",
        )
        println("EXAM-MILLIS ${week.joinToString(" ") { "${it.millis}" }}")
        assertExam(job, week, special.map { it.second }, needless)
    }

    companion object {
        /** The app was left on another page, five friends don't fit on one page, and nobody guesses which photo is the one of today. */
        private val needless = mapOf(23 to (2 to 1), 24 to (3 to 2), 25 to (5 to 4))

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<ExamJob> = examJobs
    }
}
