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

/** Shows a task in a [Messenger]. Things are called by what they are to him, whatever is written on them. */
internal class Teacher(val app: Messenger, private val style: Style) {
    private val raw = ArrayList<Raw>()
    private var now = 1_000L

    /** What the pressed things were called, so that he knows what a question is about. */
    val meant = LinkedHashMap<String, String>()
    val pressed = ArrayList<String>()

    private fun see() {
        now += 300
        raw += RawScreen(now, app.screen(now))
    }

    fun open() {
        see()
        app.act(Action.Open("com.chat", atStart = false), app.screen(now), null, now)
        now += 100
        raw += RawScreen(now, app.screen(now))
        now += 1_000
        see()
    }

    fun tap(key: String) {
        now += 900
        val s = app.screen(now)
        val n = app.keysOf[key] ?: error("no $key on ${app.at}, only ${app.keysOf.keys}")
        val face = Look(s).face(n)
        for (t in listOfNotNull(face.title, face.name, s.nodes[n].viewId, s.nodes[n].hint)) meant.putIfAbsent(t, key)
        pressed += key
        raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
        app.act(Action.Press(n, hold = false, byFinger = false), s, n, now)
        now += 900
        see()
    }

    fun type(text: String, field: String = "field", taps: Boolean = true) {
        if (taps) tap(field)
        val s = app.screen(now)
        val n = app.keysOf.getValue(field)
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, "com.chat", n, text)
        now += 400
        app.act(Action.Write(n, text), s, n, now)
        see()
    }

    fun enter() {
        now += 700
        val s = app.screen(now)
        val n = app.keysOf.getValue("field")
        raw += RawTouch(now, TouchKind.OUTSIDE)
        raw += RawText(now + 40, "com.chat", n, "")
        app.act(Action.Enter(n), s, n, now)
        see()
    }

    /** Back to the list. With a gesture the first one may only close the keyboard. */
    fun back() {
        if (style.back != null) return tap("back")
        while (app.at != "home") {
            now += 900
            raw += RawKey(now, Key.BACK)
            app.act(Action.Back, app.screen(now), null, now)
            now += 400
            see()
        }
    }

    fun task(): Task {
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("friends"))
        val (s, g) = Groups.group(steps)
        return Task("t", "Friends", s, g, salt = "friends", hasRun = true)
    }
}

/** A run, and somebody who knows what he wants and gives honest answers. */
internal class AnsweredRun(val app: Messenger, task: Task, private val teacher: Teacher, today: LocalDate, sent: Set<String> = emptySet(), cut: Boolean = false) {
    val asked = ArrayList<String>()
    private val phone = FakePhone(app)
    val result: RunResult
    val learned: Task

    init {
        phone.onAsk = { q, p ->
            p.now += 2_000
            asked += when (q) {
                is Question.Which -> "Which ${name(q.step)}"
                is Question.Show -> "Show ${name(q.step)}"
                Question.Popup -> "Popup"
                is Question.DidItWork -> "Did it work ${name(q.step)}"
                is Question.FieldInUse -> "Field in use"
                is Question.SentToday -> "Sent today"
                is Question.OtherPlace -> "Other place"
            }
            answer(q, p)
        }
        phone.onTurn = { t, p ->
            p.now += 2_000
            asked += "Your turn ${t.reason} ${name(t.step)}"
            app.screen(p.now)
            val key = if ("retry" in app.keysOf) "retry" else key(t.step)
            when {
                t.step.kind == StepKind.TYPE -> {
                    val s = app.screen(p.now)
                    app.keysOf["field"]?.let { f ->
                        app.act(Action.Write(f, t.step.values.text.orEmpty()), s, f, p.now)
                        listOf(RunEvent.GoOn(p.now))
                    } ?: stop(p)
                }

                else -> his(key, p)
            }
        }
        phone.before = { e, p -> if (cut && app.got.isNotEmpty() && e is RunEffect.Act) listOf(RunEvent.Stop(p.now)) else emptyList() }
        result = phone.run(task, today = today, sent = sent)
        learned = phone.saved ?: task
    }

    private fun name(s: Step) = "${s.kind} ${key(s)}"

    /** What he pressed there during the show. */
    private fun key(s: Step): String {
        val m = s.mark ?: return s.kind.name
        val names = listOfNotNull(m.title, m.text, m.description, m.hint)
        val key = names.firstNotNullOfOrNull { teacher.meant[it] } ?: m.row?.name?.let { teacher.meant[it] } ?: m.viewId?.let { teacher.meant[it] }
        // Every friend has the same button, so the row says whose it is.
        val whose = app.job.friends.firstOrNull { f -> (listOfNotNull(m.row?.name) + names).any { it == f.name || it.startsWith("${f.name} ") || it.startsWith("${f.name},") } }
        return teacher.pressed.firstOrNull { whose != null && ':' in it && it == "${(key ?: it).substringBeforeLast(':')}:${whose.id}" } ?: key ?: "?${m.name}"
    }

    private fun stop(p: FakePhone): List<RunEvent> = listOf(RunEvent.Stop(p.now)).also { asked += "(stopped)" }

    private fun his(wanted: String, p: FakePhone): List<RunEvent> {
        val s = app.screen(p.now)
        // The friend is behind another tab or folder, so he goes there first.
        val key = if (wanted in app.keysOf) wanted else app.wayTo(wanted) ?: wanted
        // Nobody sends his own half-written line instead of what the task is about.
        val isHisOwn = key == "send" && app.drafts[app.who]?.let { d -> app.job.want.none { it.second == d } } == true
        val n = app.keysOf[key]?.takeUnless { isHisOwn || app.isDone(key) } ?: return stop(p)
        app.byUser = true
        app.act(Action.Press(n, hold = false, byFinger = false), s, n, p.now)
        app.byUser = false
        return listOf(RunEvent.UserPressed(Look(s), n, p.now))
    }

    private fun answer(q: Question, p: FakePhone): List<RunEvent> = when (q) {
        is Question.Which -> {
            val s = app.screen(p.now)
            val it = app.keysOf[key(q.step)]
            val k = q.nodes.indexOfFirst { n -> n == it || it != null && (s.isAbove(it, n) || s.isAbove(n, it)) }
            listOf(RunEvent.Chosen(k.takeIf { k >= 0 }, p.now))
        }

        is Question.Show -> his(key(q.step), p)

        Question.Popup -> his(if (app.screen(p.now).let { "later" in app.keysOf }) "later" else "decline", p)

        is Question.DidItWork -> listOf(RunEvent.Answered(app.failed == null && (app.didSomething || app.isDone(key(q.step))), p.now))

        // The same words from today are there already. One time is enough.
        is Question.FieldInUse, is Question.SentToday, is Question.OtherPlace -> listOf(RunEvent.Answered(false, p.now))
    }
}

/** How a day went. */
internal enum class Way(val sign: Char) {
    RIGHT('.'),
    FAIR('?'),
    NEEDLESS('N'),

    /** "Done", and somebody got nothing, and nobody says so. */
    FALSE_DONE('O'),
    WRONG('X'),

    /** The app sent it, though he had sent the same himself that day. */
    AFTER_HIM('T'),

    /** He started it a second time, and everybody got it twice without a question. */
    SECOND_START('D'),

    /** It says that somebody didn't get it, and he did. */
    FALSE_ALARM('A'),
}

/** The show of one task, and days that are played with it. */
internal class FriendsDays(private val job: FriendsJob) {
    val teacher = Messenger(job.style, job, 0, Mess.ORDINARY).let { Teacher(it, job.style) }.also {
        it.open()
        job.show(it)
    }
    val task = teacher.task()

    class Played(val way: Way, val app: Messenger, val task: Task, val why: String)

    fun play(day: Int, mess: Mess, task: Task, before: Messenger): Played {
        val app = Messenger(job.style, job, day, mess)
        if (mess == Mess.KEPT) app.start(before.at, before.who)
        val today = Day(day).date
        val r = AnsweredRun(app, task, teacher, today, cut = mess == Mess.CUT)
        app.screen(r.result.millis + 200_000)
        val asked = ArrayList(r.asked)
        val wanted = job.want.filterNot { mess == Mess.AWAY && it.first == app.targetId || mess == Mess.BY_HAND && job.hasNudges && it.first == app.targetId }
        val first = app.truth()
        // The app keeps what went out only of a run that didn't come to its end.
        // And when everybody got it, the chat asks before anything begins (AgainTodayTest). He only forgot that it was done.
        val isAsked = (mess == Mess.AGAIN || mess == Mess.CUT) && r.result is RunResult.Done && r.learned.reachesSomebody
        if (isAsked) asked += "Done today"
        val next = if (!isAsked && (mess == Mess.AGAIN || mess == Mess.CUT)) AnsweredRun(app, r.learned, teacher, today, sent = if (r.result is RunResult.Done) emptySet() else r.result.sent) else r
        if (next != r) asked += next.asked
        app.screen(r.result.millis + 400_000)
        val left = wanted.toMutableList()
        val more = app.truth().filterNot(left::remove)
        val said = next.result.notes.map {
            val who = (it as? RunNote.Skipped)?.name ?: (it as? RunNote.WrongChat)?.name ?: (it as? RunNote.Occupied)?.name ?: (it as? RunNote.HasIt)?.name.orEmpty()
            it.toString().substringBefore('(') + " " + who
        }
        val isFair = mess.isFair || isAsked || job.unclear != null || job.newest && day <= 2
        val isDone = next.result is RunResult.Done
        val alarm = next.result.notes.filter { it::class.simpleName in setOf("NotSent", "Waiting") }.any { x -> job.friends.any { "$x".contains(it.name) } && left.isEmpty() }
        val nobodySaid = asked.isEmpty() && isDone && said.isEmpty()
        val way = when {
            (mess == Mess.AGAIN || mess == Mess.CUT && r.result is RunResult.Done) && app.bad.isEmpty() &&
                first.sortedBy { "$it" } == job.want.sortedBy { "$it" } && more.isNotEmpty() -> if (asked.isEmpty()) Way.SECOND_START else Way.FAIR

            more.isNotEmpty() || app.bad.isNotEmpty() || app.isOverwritten -> Way.WRONG

            alarm && mess != Mess.NOT_SENT -> Way.FALSE_ALARM

            mess == Mess.BY_HAND && !job.hasNudges && nobodySaid && left.isEmpty() -> Way.AFTER_HIM

            nobodySaid && (left.isNotEmpty() || mess == Mess.AWAY) -> Way.FALSE_DONE

            nobodySaid -> Way.RIGHT

            isDone && left.isEmpty() && asked.isEmpty() -> Way.RIGHT

            isFair -> Way.FAIR

            else -> Way.NEEDLESS
        }
        val end = (next.result as? RunResult.Failed)?.reason ?: (next.result as? RunResult.Stopped)?.reason ?: "Done"
        val what = "day $day $mess ${app.targetId}: asked $asked, said $said, $end | more $more, missing $left, bad ${app.bad}${if (app.isOverwritten) ", OVERWRITTEN" else ""} | ${app.log}"
        return Played(way, app, r.learned, what)
    }

    /** One day after the other. What is learned stays. */
    fun inRow(messes: List<Mess>): List<Played> {
        var t = task
        var before = teacher.app
        return messes.mapIndexed { k, mess ->
            play(k + 1, mess, t, before).also {
                t = it.task
                before = it.app
            }
        }
    }
}

/** Every day the same few words, or a sticker, for some friends, in messengers of every style. */
@RunWith(Parameterized::class)
internal class FriendsHuntTest(private val job: FriendsJob) {
    private val days = FriendsDays(job)
    private val teacher = days.teacher
    private val task = days.task

    private fun report(head: String, all: List<FriendsDays.Played>) {
        for (p in all) if (p.way != Way.RIGHT) println("$head-DAY ${p.way} | ${job.name} | ${p.why}")
        println("$head-TABLE ${job.toString().padEnd(60)} ${all.joinToString(" ") { "${it.way.sign}" }}")
        StillOpen.check(head, job.name, all)
    }

    @Test
    fun `the show is understood`() {
        println(
            "SHOWN ${job.name} | ${task.steps.map { s -> "${s.kind}${if (s.once) "!" else ""}${if (s.between) "~" else ""} ${s.mark?.let { it.row?.name ?: it.name } ?: ""}" }} | " +
                "${task.groups.map { g -> g.members.map { it.name } }}",
        )
        assertWithMessage("${job.name}, he did it himself during the show").that(teacher.app.truth()).isEqualTo(job.want)
    }

    /** One week, and what is learned stays. The first day is an ordinary one. */
    @Test
    fun `seven days`() {
        val all = days.inRow((1..7).map { n -> if (n == 1) Mess.ORDINARY else Mess.entries[1 + (job.number * 7 + n - 2) % (Mess.entries.size - 1)] })
        report("WEEK", all)
    }

    /** Every special day by itself, right after the show. */
    @Test
    fun `each special day alone`() = report("EACH", Mess.entries.map { days.play(1 + (it.ordinal + job.number) % 6, it, task, teacher.app) })

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<FriendsJob> = friendsJobs
    }
}

/** The same week and the same special days with jobs in other styles, most of them traps for an app that is too sure of itself. */
@RunWith(Parameterized::class)
internal class UnseenFriendsHuntTest(private val job: FriendsJob) {
    @Test
    fun `seven days, and each special day alone`() {
        val days = FriendsDays(job)
        assertWithMessage("${job.name}, he did it himself during the show").that(days.teacher.app.truth()).isEqualTo(job.want)
        val week = days.inRow((1..7).map { n -> if (n == 1) Mess.ORDINARY else Mess.entries[1 + (job.number * 7 + n - 2) % (Mess.entries.size - 1)] })
        val each = Mess.entries.map { days.play(1 + (it.ordinal + job.number) % 6, it, days.task, days.teacher.app) }
        for ((head, all) in listOf("UNSEEN-WEEK" to week, "UNSEEN-EACH" to each)) {
            for (p in all) if (p.way != Way.RIGHT) println("$head-DAY ${p.way} | ${job.name} | ${p.why}")
            println("$head-TABLE ${job.toString().padEnd(60)} ${all.joinToString(" ") { "${it.way.sign}" }}")
            StillOpen.check(head, job.name, all)
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<FriendsJob> = unseenFriendsJobs
    }
}

/** What goes wrong or is asked for nothing in one app: how is it in others that write the same thing in another way? */
@RunWith(Parameterized::class)
internal class WiderFriendsHuntTest(private val job: FriendsJob, private val messes: List<Mess>) {
    @Test
    fun `the same thing, written in another way`() {
        val all = FriendsDays(job).inRow(messes)
        for (p in all) if (p.way != Way.RIGHT) println("WIDE-DAY ${p.way} | ${job.name} | ${p.why}")
        println("WIDE-TABLE ${job.name.padEnd(70)} ${all.joinToString(" ") { "${it.way.sign}" }}")
        StillOpen.check("WIDE", job.name, all)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<Array<Any>> = widerJobs.map { arrayOf(it.first, it.second) }
    }
}
