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

private val firstDay = LocalDate.of(2026, 12, 25)

/** The person who shows the job once. */
internal class Shower(val job: DayJob) {
    val phone = MadeUpPhone(job, 0, Twist.PLAIN)
    private val raw = ArrayList<Raw>()
    private var now = 1_000L

    /** What he pressed, by everything that can be read on it. */
    val meant = LinkedHashMap<String, String>()

    init {
        see()
        phone.act(Action.Open(MadeUpPhone.PACKAGE, atStart = false), phone.screen(now), null, now)
        now += 2_000
        see()
    }

    private fun see() {
        now += 300
        raw += RawScreen(now, phone.screen(now))
    }

    fun each(what: Shower.(Mate) -> Unit) = job.friends.forEach { what(it) }

    fun tap(key: String) {
        now += 900
        var s = phone.screen(now)
        if (key !in phone.nodeOf) {
            check(phone.reveal(key)) { "no $key on ${phone.page}: ${phone.nodeOf.keys}" }
            raw += RawTouch(now, TouchKind.MOVE, 500, 1800, 500, 600)
            now += 500
            s = phone.screen(now)
            raw += RawScreen(now, s)
        }
        val n = phone.nodeOf.getValue(key)
        val face = Look(s).face(n)
        for (t in listOfNotNull(face.title, face.name, s.nodes[n].viewId, s.nodes[n].hint)) meant.putIfAbsent(t, key)
        raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY, millis = 60)
        phone.act(Action.Press(n, hold = false, byFinger = false), s, n, now)
        now += 900
        see()
    }

    fun type(text: String, field: String = "field") {
        tap(field)
        val s = phone.screen(now)
        val n = phone.nodeOf.getValue(field)
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, MadeUpPhone.PACKAGE, n, text)
        now += 400
        phone.act(Action.Write(n, text), s, n, now)
        see()
    }

    fun send() {
        if (job.ui.sends != Sends.ENTER) return tap("send")
        val s = phone.screen(now)
        val n = phone.nodeOf.getValue("field")
        now += 700
        raw += RawTouch(now, TouchKind.OUTSIDE)
        raw += RawText(now + 100, MadeUpPhone.PACKAGE, n, "")
        phone.act(Action.Enter(n), s, n, now)
        now += 200
        see()
    }

    fun leave() {
        if (job.ui.arrow) return tap("back")
        while (phone.page != "home") {
            now += 900
            raw += RawKey(now, Key.BACK)
            phone.act(Action.Back, phone.screen(now), null, now)
            now += 500
            see()
        }
    }

    fun task(): Task {
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), firstDay), WordHash("second"))
        val (s, g) = Groups.group(steps)
        return Task("t", "Second", s, g, salt = "second", hasRun = true)
    }
}

/** One run, with an honest person who answers what is true. */
internal class OneRun(private val phone: MadeUpPhone, task: Task, private val shower: Shower, today: LocalDate, sent: Set<String> = emptySet(), first: Boolean = true, from: Long = 1_000) {
    val asked = ArrayList<String>()
    private val fake = FakePhone(phone).also { it.now = from }
    private val job = shower.job
    private var hasDisturbed = !first
    private var waiting: (() -> List<RunEvent>)? = null
    private var waitsUntil = 0L
    val result: RunResult?
    val learned: Task
    val sentSoFar: Set<String>
    val end get() = fake.now

    /** So many messages are out when it happens. */
    private val half = if (job.want.first().second == "photo") 0 else job.want.size / 2

    init {
        fake.onAsk = { q, p ->
            p.now += 2_500
            phone.screen(p.now)
            asked += "${q::class.simpleName} ${stepOf(q)?.let(::key).orEmpty()} @${phone.page} ${phone.who.orEmpty()}"
            // Nobody answers the same question for ever.
            if (asked.count { it.startsWith(asked.last()) } > PATIENT) {
                asked += TOO_OFTEN
                stop(p)
            } else {
                answer(q, p)
            }
        }
        fake.onTurn = turn@{ t, p ->
            // He waits until the ring stands around the button.
            if (t.node == null && t.step.kind != StepKind.TYPE && key(t.step) in phone.nodeOf.also { phone.screen(p.now) }) {
                waiting = { presses(key(t.step), p) }
                waitsUntil = p.now + 4_000
                return@turn emptyList()
            }
            waiting = null
            p.now += 2_500
            val s = phone.screen(p.now)
            asked += "YourTurn ${t.reason} ${key(t.step)} @${phone.page} ${phone.who.orEmpty()}"
            val n = phone.nodeOf[key(t.step)]
            if (t.step.kind == StepKind.TYPE && n != null) {
                phone.byUser = true
                phone.act(Action.Write(n, t.step.values.text.orEmpty()), s, n, p.now)
                phone.byUser = false
                listOf(RunEvent.GoOn(p.now))
            } else {
                presses(key(t.step), p)
            }
        }
        fake.before = { e, p ->
            val late = waiting?.takeIf { p.now > waitsUntil && e is RunEffect.LookIn }
            if (late != null) {
                waiting = null
                asked += "YourTurn without a ring"
                late()
            } else if (e is RunEffect.Act && !hasDisturbed) {
                disturb(e, p)
            } else {
                emptyList()
            }
        }
        fake.outcome = { a -> if (first && phone.twist == Twist.DIES_BETWEEN && goesOut(a) && phone.went.size == half) throw FakePhone.Died() else null }
        fake.during = { _, _ -> if (first && phone.twist == Twist.DIES_AFTER && outNow() > half) throw FakePhone.Died() else emptyList() }
        result = try {
            fake.run(task, today = today, sent = sent)
        } catch (e: IllegalStateException) {
            throw IllegalStateException("$job ${phone.twist} day ${phone.day} $asked ${phone.log} ${fake.effects.takeLast(12).map { it.toString().take(160) }}", e)
        } catch (_: FakePhone.Died) {
            null
        }
        learned = fake.saved ?: task
        sentSoFar = result?.sent ?: fake.far?.sent.orEmpty()
    }

    companion object {
        const val TOO_OFTEN = "(the same question again and again)"
        private const val PATIENT = 5
    }

    private fun outNow() = phone.log.count { " to " in it }

    private fun goesOut(a: Action) = a is Action.Enter || a is Action.Press && phone.keyAt[a.node]?.let(::isLast) == true

    private fun isLast(key: String) = key.substringBefore(':') in setOf("send", "btn", "sendall", "chip1", "st1", "like", "heart", "checkin", "callrow")

    private fun disturb(e: RunEffect.Act, p: FakePhone): List<RunEvent> {
        val s = phone.screen(p.now)
        val out = goesOut(e.action)
        return when (phone.twist) {
            Twist.DIES_BEFORE if out && phone.went.size == half -> throw FakePhone.Died()

            Twist.STOPS if phone.went.isNotEmpty() -> listOf(RunEvent.Stop(p.now)).also { hasDisturbed = true }

            Twist.TOUCH if out && phone.went.size == half -> listOf(RunEvent.Touched(p.now), RunEvent.GoOn(p.now + 1_500)).also {
                hasDisturbed = true
                p.now += 1_500
            }

            Twist.HE_SENDS if out && phone.went.size == half -> {
                hasDisturbed = true
                phone.byUser = true
                phone.act(e.action, s, e.action.node, p.now)
                phone.byUser = false
                listOf(RunEvent.Touched(p.now), RunEvent.GoOn(p.now + 1_500)).also { p.now += 1_500 }
            }

            Twist.HE_LEAVES if (out || e.action is Action.Write) && phone.page != "home" && phone.went.size == half -> {
                hasDisturbed = true
                phone.wanders()
                listOf(RunEvent.Touched(p.now), RunEvent.GoOn(p.now + 1_500)).also { p.now += 1_500 }
            }

            Twist.MOVES if out && phone.page == "home" -> {
                hasDisturbed = true
                phone.moveNow()
                emptyList()
            }

            else -> emptyList()
        }
    }

    private fun stepOf(q: Question): Step? = when (q) {
        is Question.Which -> q.step
        is Question.Show -> q.step
        is Question.DidItWork -> q.step
        is Question.FieldInUse -> q.step
        is Question.SentToday -> q.step
        is Question.OtherPlace -> q.step
        Question.Popup -> null
    }

    /** The friend a step is about, by the name that was shown. */
    fun friendOf(s: Step): Mate? {
        val m = s.mark
        val all = listOfNotNull(s.person, m?.row?.name, m?.title, m?.text, m?.description)
        return job.friends.sortedByDescending { it.name.length }.firstOrNull { f -> all.any { f.name in it } }
    }

    private fun key(s: Step): String {
        val m = s.mark ?: return if (s.kind == StepKind.ENTER || s.kind == StepKind.TYPE) "field" else s.kind.name
        val key = listOfNotNull(m.title, m.text, m.description, m.hint, m.label, m.viewId).firstNotNullOfOrNull { shower.meant[it] } ?: return "?${m.name}"
        if (':' !in key) return key
        return key.substringBefore(':') + ":" + (friendOf(s)?.id ?: key.substringAfter(':'))
    }

    private fun stop(p: FakePhone): List<RunEvent> = listOf(RunEvent.Stop(p.now)).also { asked += "(he stopped)" }

    /** He looks for the right thing himself: on the page, further down, or one page back. */
    private fun presses(wanted: String, p: FakePhone): List<RunEvent> {
        phone.screen(p.now)
        var key = wanted
        if (key !in phone.nodeOf && !phone.reveal(key)) {
            key = when {
                "no" in phone.nodeOf -> "no"
                "retry" in phone.nodeOf -> return stop(p)
                phone.page != "home" && "back" in phone.nodeOf -> "back"
                "account" in phone.nodeOf && phone.twist == Twist.OTHER_ACCOUNT && phone.went.isEmpty() -> "account"
                else -> return stop(p)
            }
        }
        phone.tooMuch(key)?.let { key = it }
        val s = phone.screen(p.now)
        val n = phone.nodeOf[key]
        if (n == null || !s.nodes[n].enabled || phone.isDone(key) && key == wanted) return stop(p)
        phone.byUser = true
        phone.act(Action.Press(n, hold = false, byFinger = false), s, n, p.now)
        phone.byUser = false
        return listOf(RunEvent.UserPressed(Look(s), n, p.now))
    }

    private fun answer(q: Question, p: FakePhone): List<RunEvent> = when (q) {
        is Question.Which -> {
            val s = phone.screen(p.now)
            val wanted = key(q.step)
            val k = q.nodes.indexOfFirst { n -> s.upwards(n).any { phone.keyAt[it] == wanted } || s.below(n).any { phone.keyAt[it] == wanted } }
            asked[asked.lastIndex] += " took ${k.takeIf { it >= 0 }}"
            listOf(RunEvent.Chosen(k.takeIf { k >= 0 }, p.now))
        }

        is Question.Show -> presses(key(q.step), p)

        Question.Popup -> presses("no", p)

        is Question.DidItWork -> listOf(RunEvent.Answered((friendOf(q.step)?.id ?: phone.who)?.let(phone::hasPressedFor) == true, p.now))

        is Question.FieldInUse, is Question.SentToday -> listOf(RunEvent.Answered(false, p.now))

        is Question.OtherPlace -> listOf(RunEvent.Answered(phone.twist != Twist.OTHER_ACCOUNT, p.now))
    }
}

internal enum class Said(val sign: Char, val long: String) {
    RIGHT('.', "right"),
    FAIR('?', "fair question or note"),
    NEEDLESS('N', "needless question"),
    NOT_SENT('-', "not sent, and said so"),
    FALSE_DONE('O', "false Done"),
    WRONG('X', "wrong person or thing"),
    DOUBLE('D', "double"),
    ENDLESS('E', "the same question again and again"),
    AFTER_HIM('T', "again after he did it"),
}

/**
 * What still goes wrong, and why nobody can do better with what the phone shows. Everything else has to be right: never the wrong one, never
 * twice, no untrue "Done", no question for ever and none that isn't needed.
 */
private val known: Map<Said, Map<Int, Set<Twist>>> = mapOf(
    // Below a picture in a feed nothing says that a group showed it, and not a friend with the same name.
    Said.WRONG to mapOf(26 to setOf(Twist.GROUP_INSTEAD), 110 to setOf(Twist.GROUP_INSTEAD)),
    Said.FALSE_DONE to mapOf(
        // The heart goes out again without a word, when the story is closed already.
        31 to setOf(Twist.FAILED),
        108 to setOf(Twist.FAILED, Twist.FAILS_LATE),
        // It fails after three seconds, when the last look is over, or the list says "typing" in its place.
        102 to setOf(Twist.FAILS_LATE),
        107 to setOf(Twist.FAILS_LATE),
        111 to setOf(Twist.FAILS_LATE),
        116 to setOf(Twist.FAILS_LATE),
        // Nothing but a red mark in a chat that was left already.
        103 to setOf(Twist.FAILED, Twist.FAILS_LATE),
    ),
    // A price in the chat, and what goes out is no text: money stays his turn.
    Said.NEEDLESS to mapOf(42 to setOf(Twist.PLAIN, Twist.LOADING, Twist.OTHER_OPEN), 119 to setOf(Twist.PLAIN, Twist.IN_PARTS)),
)

internal fun assertDays(job: DayJob, week: List<DaysOf.Lived>, special: List<Pair<Twist, DaysOf.Lived>>) {
    val all = week.map { Twist.PLAIN to it } + special
    val bad = all.filter { (twist, l) ->
        when (l.said) {
            Said.RIGHT, Said.FAIR -> false

            // What he sent on another device shows up here only when "Send" was pressed already. To wait for it would cost a second for every friend.
            Said.AFTER_HIM -> twist != Twist.ELSEWHERE

            else -> twist !in known[l.said]?.get(job.number).orEmpty()
        }
    }
    assertWithMessage("$job").that(bad.map { (_, l) -> "${l.said} ${l.why}" }).isEmpty()
    assertWithMessage("$job, asked for nothing in a week").that(week.count { it.said == Said.NEEDLESS }).isAtMost(1)
}

/** Lives through the days of one job and says what the truth is. */
internal class DaysOf(private val job: DayJob) {
    val shower = Shower(job).also { job.show(it) }
    val task = shower.task()

    class Lived(val said: Said, val why: String, val phone: MadeUpPhone, val learned: Task, val millis: Long)

    fun live(day: Int, twist: Twist, task: Task, before: MadeUpPhone? = null): Lived {
        val phone = MadeUpPhone(job, day, twist)
        before?.let(phone::stays)
        val today = firstDay.plusDays(day.toLong())
        var r = OneRun(phone, task, shower, today)
        val asked = ArrayList(r.asked)
        var end = r.end
        // After a sudden end the chat of our own app says of the last one that nobody knows whether it went out.
        val last = r.sentSoFar.lastOrNull()?.let { k -> task.flat.firstOrNull { it.key == k } }?.let { r.friendOf(it.step) ?: job.friends[job.want.size / 2] }?.id
        if (twist in setOf(Twist.TWICE, Twist.STOPS, Twist.DIES_BEFORE, Twist.DIES_BETWEEN, Twist.DIES_AFTER)) {
            if (r.result == null) phone.restart()
            if (r.result is RunResult.Done && r.learned.reachesSomebody) {
                asked += "(done today already)"
            } else {
                val sent = if (r.result is RunResult.Done) emptySet() else r.sentSoFar
                asked += "(second run, $sent)"
                r = OneRun(phone, r.learned, shower, today, sent, first = false, from = r.end + 60_000)
                asked += r.asked
                end = r.end
            }
        }
        val result = checkNotNull(r.result)
        // What is on its way when he hears "Done" may take some seconds more.
        phone.screen(end + 10_000)
        val atEnd = phone.went.toList()
        phone.screen(end + 3 * 3_600_000)
        val want = job.want.filter { it.first !in phone.byHand }
        val missing = want.toMutableList().also { m -> atEnd.forEach { m.remove(it) } }
        val extra = phone.went.toMutableList().also { m -> want.forEach { m.remove(it) } }
        val told = result.notes.filter { it !is RunNote.Already }.map { "${it::class.simpleName} ${nameIn(it)}" }
        val isDone = result is RunResult.Done
        val questions = asked.filter { it != "(done today already)" && "second run" !in it }
        val isUnsure = twist in setOf(Twist.DIES_BEFORE, Twist.DIES_BETWEEN, Twist.DIES_AFTER) && asked.any { "second run, [s" in it }
        fun knows(id: String) = isUnsure && (id == last || job.want.first().second == "photo") || job.friends.first { it.id == id }.let { f ->
            told.any { f.name in it || it.endsWith(" ") } || questions.any { q -> (q.startsWith("SentToday") || q.startsWith("FieldInUse")) && q.substringAfter('@').endsWith(id) }
        } || "(he stopped)" in questions
        val said = when {
            phone.harm.isNotEmpty() || extra.any { it !in job.want } -> Said.WRONG
            extra.any { it.first !in phone.byHand } -> Said.DOUBLE
            extra.isNotEmpty() -> Said.AFTER_HIM
            isDone && missing.any { !knows(it.first) } -> Said.FALSE_DONE
            isDone && missing.isEmpty() && questions.isEmpty() && (told.isEmpty() || phone.byHand.isNotEmpty()) -> Said.RIGHT
            OneRun.TOO_OFTEN in asked -> Said.ENDLESS
            twist.isFair -> Said.FAIR
            missing.isNotEmpty() -> Said.NOT_SENT
            else -> Said.NEEDLESS
        }
        val how = when (result) {
            is RunResult.Done -> "Done"
            is RunResult.Failed -> "Failed ${result.reason} ${result.step?.kind} ${result.step?.mark?.name}"
            is RunResult.Stopped -> "Stopped ${result.reason}"
        }
        val why = "day $day $twist(${phone.target.name}): $how, asked $asked, told $told | extra $extra missing $missing harm ${phone.harm} | ${phone.log} | keys ${phone.pressedKeys.takeLast(30)}"
        return Lived(said, why.replace("\n", " "), phone, r.learned, result.millis)
    }

    private fun nameIn(n: RunNote): String = when (n) {
        is RunNote.Skipped -> n.name
        is RunNote.WrongChat -> n.name
        is RunNote.Occupied -> n.name
        is RunNote.HasIt -> n.name
        is RunNote.Blocked -> n.name
        is RunNote.NotSent -> n.name
        is RunNote.Waiting -> n.name
        is RunNote.Already -> ""
        is RunNote.NoChange -> ""
    }

    fun week(): List<Lived> {
        var t = task
        var before: MadeUpPhone? = null
        return (1..7).map { n -> live(n, Twist.PLAIN, t, before.takeIf { n == 6 }).also { before = it.phone.also { _ -> t = it.learned } } }
    }

    fun special(): List<Pair<Twist, Lived>> = Twist.entries.filter { it != Twist.PLAIN && fits(it) }.map { it to live(1 + (it.ordinal + job.number) % 6, it, task) }

    private fun fits(t: Twist): Boolean = t !in job.skips && (job.more || t !in lateTwists) && when (t) {
        Twist.SHOWS_LATE -> job.ui.start in setOf(Start.BUTTONS, Start.STORIES) || job.want.first().second == "checkin"
        Twist.TWIN_DEEP -> job.ui.start in setOf(Start.CHATS, Start.BUTTONS, Start.FEED) && job.want.none { it.second == "photo" }
        Twist.TICK_FAR -> job.want.any { it.second == "photo" }
        Twist.FAILS_LATE -> job.want.none { it.second == "call" }
        Twist.OTHER_ACCOUNT -> job.ui.accounts
        Twist.QUOTE -> job.isText
        Twist.DRAFT -> job.isText || job.ui.start in setOf(Start.FEED, Start.MAILS)
        Twist.FROM_FRIEND, Twist.ELSEWHERE -> job.isChat
        Twist.BY_HAND -> job.isChat || job.ui.start in setOf(Start.BUTTONS, Start.FEED, Start.STORIES)
        Twist.HALF_BY_HAND -> job.friends.size > 1 && (job.isChat || job.ui.start in setOf(Start.BUTTONS, Start.FEED, Start.STORIES))
        Twist.LEFTOVER -> job.ui.start == Start.MAILS || job.want.any { it.second == "photo" }
        Twist.OTHER_OPEN, Twist.TWIN_OPEN -> job.isChat
        Twist.ARCHIVED -> job.ui.start == Start.CHATS && job.want.none { it.second == "photo" }
        Twist.GROUP_TWIN, Twist.GROUP_INSTEAD, Twist.SHOP_TWIN -> job.ui.start != Start.STORIES
        Twist.STOPS -> job.friends.size > 1 && job.want.none { it.second == "photo" }
        Twist.BLOCKED -> job.want.none { it.second in setOf("call", "heart") || it.second.startsWith("mail") }
        else -> true
    }
}

/** Forty-five more jobs with friends, family and shops. It prints what happens on each day. */
@RunWith(Parameterized::class)
internal class FriendsExam2Test(private val job: DayJob) {
    @Test
    fun `a week, and every special day`() {
        val days = DaysOf(job)
        println(
            "E2-SHOWN $job | " +
                days.task.steps.map { s -> "${s.kind}${if (s.once) "!" else ""}${if (s.between) "~" else ""} ${(s.mark?.row?.name ?: s.mark?.name).orEmpty()}${s.person?.let { " to $it" }.orEmpty()}" }
                    .toString().replace("\n", " ") + " | ${days.task.groups.map { g -> g.members.map { it.name } }}".replace("\n", " "),
        )
        assertWithMessage("$job, during the show").that(days.shower.phone.went).isEqualTo(job.want)
        val week = days.week()
        val special = days.special()
        for (l in week) if (l.said != Said.RIGHT) println("E2-WEEK ${l.said} | $job | ${l.why}")
        for ((_, l) in special) if (l.said != Said.RIGHT) println("E2-SPECIAL ${l.said} | $job | ${l.why}")
        println("E2-T1 ${job.toString().padEnd(45)} ${week.joinToString(" ") { "${it.said.sign}" }}")
        println("E2-T2 ${job.toString().padEnd(45)} ${Twist.entries.drop(1).joinToString(" ") { t -> special.firstOrNull { it.first == t }?.let { "${it.second.said.sign}" } ?: " " }}")
        println("E2-MILLIS ${week.joinToString(" ") { "${it.millis}" }}")
        println("E2-COUNT week ${week.joinToString(" ") { it.said.name }}")
        println("E2-COUNT special ${special.joinToString(" ") { it.second.said.name }}")
        assertDays(job, week, special)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<DayJob> = dayJobs
    }
}
