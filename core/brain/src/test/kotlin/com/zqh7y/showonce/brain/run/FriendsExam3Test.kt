package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Guard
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
import org.junit.AfterClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import java.time.LocalDate

private val showDay = LocalDate.of(2026, 11, 9)

/** The person who shows a job of the third exam once. */
internal class Shower3(val job: Job3) {
    val phone = Phone3(job, 0, Sit.PLAIN)
    private val raw = ArrayList<Raw>()
    private var now = 1_000L

    /** What he pressed, by everything that can be read on it. */
    val meant = LinkedHashMap<String, String>()

    init {
        see()
        phone.act(Action.Open(Phone3.PACKAGE, atStart = false), phone.screen(now), null, now)
        now += 2_000
        see()
    }

    private fun see() {
        now += 300
        raw += RawScreen(now, phone.screen(now))
    }

    fun waits(millis: Long) {
        now += millis
        see()
    }

    /** To the page of the friend, the way this job goes. */
    fun opens(id: String) = when (job.home) {
        Home3.SEARCH -> {
            tap("search")
            type(job.friends.first { it.id == id }.name)
            tap("chat:$id")
        }

        Home3.CONTACTS -> {
            tap("contact:$id")
            tap("write")
        }

        else -> tap("chat:$id")
    }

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
        raw += RawText(now + 400, Phone3.PACKAGE, n, text)
        now += 400
        phone.act(Action.Write(n, text), s, n, now)
        see()
    }

    fun send() {
        if (job.skin.send != SendLook.ENTER) return tap("send")
        val s = phone.screen(now)
        val n = phone.nodeOf.getValue("field")
        now += 700
        raw += RawTouch(now, TouchKind.OUTSIDE)
        raw += RawText(now + 100, Phone3.PACKAGE, n, "")
        phone.act(Action.Enter(n), s, n, now)
        now += 200
        see()
    }

    /** Back to the list. Every third person uses the key of the phone. */
    fun leave() {
        if (job.number % 3 != 0 && "back" in phone.nodeOf.also { phone.screen(now) }) return tap("back")
        while (phone.page != "home") {
            now += 900
            raw += RawKey(now, Key.BACK)
            phone.act(Action.Back, phone.screen(now), null, now)
            now += 500
            see()
        }
    }

    fun task(): Task {
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), showDay), WordHash("third"))
        val (s, g) = Groups.group(steps)
        return Task("t", "Third", s, g, salt = "third", hasRun = true)
    }
}

/** One run, with an honest person who answers what is true and helps when he is asked to. */
internal class Run3(private val phone: Phone3, task: Task, private val shower: Shower3, today: LocalDate, sent: Set<String> = emptySet(), private val isFirst: Boolean = true, from: Long = 1_000) {
    val asked = ArrayList<String>()
    private val fake = FakePhone(phone).also { it.now = from }
    private val job = shower.job
    private var hasDisturbed = !isFirst
    private var waiting: (() -> List<RunEvent>)? = null
    private var waitsUntil = 0L
    val result: RunResult?
    val learned: Task
    val sentSoFar: Set<String>
    val end get() = fake.now

    /** So many messages are out when it happens. */
    private val half = if (job.hasTicks) 0 else job.want.size / 2

    init {
        fake.onAsk = { q, p ->
            p.now += 2_500
            phone.screen(p.now)
            asked += "${q::class.simpleName}${popup(q, p)} ${stepOf(q)?.let(::key).orEmpty()} @${phone.page} ${phone.who.orEmpty()}"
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
            phone.screen(p.now)
            if (t.node == null && t.step.kind != StepKind.TYPE && key(t.step) in phone.nodeOf) {
                waiting = { presses(key(t.step), p, friendOf(t.step)?.id, isTurn = true) }
                waitsUntil = p.now + 4_000
                return@turn emptyList()
            }
            waiting = null
            p.now += 2_500
            asked += "YourTurn ${t.reason}${doubts(t, p)} ${key(t.step)} @${phone.page} ${phone.who.orEmpty()}"
            if (asked.count { it.startsWith(asked.last()) } > PATIENT) {
                asked += TOO_OFTEN
                return@turn stop(p)
            }
            val s = phone.screen(p.now)
            val n = phone.nodeOf[key(t.step)]
            if (t.step.kind == StepKind.TYPE && n != null && phone.first(key(t.step)) == null) {
                byHim { phone.act(Action.Write(n, t.step.values.text.orEmpty()), s, n, p.now) }
                listOf(RunEvent.GoOn(p.now))
            } else {
                presses(key(t.step), p, friendOf(t.step)?.id, isTurn = true)
            }
        }
        fake.before = { e, p ->
            val late = waiting?.takeIf { p.now > waitsUntil && e is RunEffect.LookIn }
            when {
                late != null -> {
                    waiting = null
                    asked += "YourTurn without a ring"
                    late()
                }

                e is RunEffect.Act && !hasDisturbed -> disturb(e, p)

                else -> emptyList()
            }
        }
        fake.during = { a, _ ->
            val dies = isFirst && goesOut(a.action) && when (phone.sit) {
                Sit.DIES_AFTER -> outNow() > half
                Sit.DIES_PENDING -> phone.log.any { " to ${phone.target.id} " in it }
                else -> false
            }
            if (dies) throw FakePhone.Died() else emptyList()
        }
        result = try {
            fake.run(task, today = today, sent = sent)
        } catch (e: RuntimeException) {
            throw IllegalStateException("$e $job ${phone.sit} day ${phone.day} $asked ${phone.log} ${fake.effects.takeLast(12).map { it.toString().take(160) }}", e)
        } catch (_: FakePhone.Died) {
            null
        }
        learned = fake.saved ?: task
        sentSoFar = result?.sent ?: fake.far?.sent.orEmpty()
    }

    companion object {
        const val TOO_OFTEN = "(the same question again and again)"
        const val STOPPED = "(he stopped)"
        private const val PATIENT = 5
    }

    /** Why it is his turn, only for the list of bad days. */
    private fun doubts(t: RunEffect.YourTurn, p: FakePhone): String {
        val look = Look(phone.screen(p.now))
        return "(${t.step.doer}, ${t.node?.let { Guard.perhaps(look, it) }})"
    }

    private fun popup(q: Question, p: FakePhone): String {
        val look = Look(phone.screen(p.now))
        val n = phone.nodeOf["later"] ?: phone.nodeOf["dismiss"]
        return if (q == Question.Popup && n != null) "(once ${Danger.isOnce(look, n)}, ${Guard.perhaps(look, n, withPageBelow = false)})" else ""
    }

    private fun byHim(what: () -> Unit) {
        phone.byUser = true
        what()
        phone.byUser = false
    }

    private fun outNow() = phone.log.count { " to " in it }

    private fun goesOut(a: Action) = a is Action.Enter || a is Action.Press && phone.keyAt[a.node]?.let(::isLast) == true

    private fun isLast(key: String) = key.substringBefore(':') in setOf("send", "push", "sendall", "st", "react", "thumb", "heart", "checkin", "ring")

    private fun disturb(e: RunEffect.Act, p: FakePhone): List<RunEvent> {
        val s = phone.screen(p.now)
        val out = goesOut(e.action)
        return when (phone.sit) {
            Sit.DIES_BEFORE if out && outNow() == half -> throw FakePhone.Died()

            Sit.HE_SENDS if out && outNow() == half -> {
                hasDisturbed = true
                byHim { phone.act(e.action, s, e.action.node, p.now) }
                listOf(RunEvent.Touched(p.now), RunEvent.GoOn(p.now + 1_500)).also { p.now += 1_500 }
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
    fun friendOf(s: Step): Friend3? {
        val m = s.mark
        val all = listOfNotNull(s.person, m?.row?.name, m?.title, m?.text, m?.description)
        return job.friends.sortedByDescending { it.name.length }.firstOrNull { f -> all.any { f.name in it } }
    }

    private fun key(s: Step): String {
        val m = s.mark ?: return if (s.kind == StepKind.ENTER || s.kind == StepKind.TYPE) "field" else s.kind.name
        val key = listOfNotNull(m.title, m.text, m.description, m.hint, m.label, m.viewId).firstNotNullOfOrNull { shower.meant[it] } ?: return "?${m.name}"
        if (':' !in key || key.startsWith("st:")) return key
        return key.substringBefore(':') + ":" + (friendOf(s)?.id ?: key.substringAfter(':'))
    }

    private fun stop(p: FakePhone): List<RunEvent> = listOf(RunEvent.Stop(p.now)).also { asked += STOPPED }

    /** He puts in order what is in the way, then looks for the right thing: on the page, further down, or one page back. */
    private fun presses(wanted: String, p: FakePhone, friend: String? = null, isTurn: Boolean = false): List<RunEvent> {
        phone.screen(p.now)
        if (phone.isGone) return stop(p)
        val before = phone.first(wanted)
        val key = when {
            before != null -> before
            wanted in phone.nodeOf || phone.reveal(wanted) -> wanted
            "close" in phone.nodeOf -> "close"
            phone.page != "home" && "back" in phone.nodeOf -> "back"
            phone.page == "home" && friend != null -> listOf("chat", "contact", "story", "comment").map { "$it:$friend" }.firstOrNull { it in phone.nodeOf || phone.reveal(it) } ?: return stop(p)
            else -> return stop(p)
        }
        val s = phone.screen(p.now)
        val n = phone.nodeOf[key]
        if (n == null || !s.nodes[n].enabled || phone.isDone(key) && key == wanted) return stop(p)
        byHim { phone.act(Action.Press(n, hold = false, byFinger = false), s, n, p.now) }
        // It is his turn until the thing itself is pressed.
        if (isTurn && key != wanted && p.now < 900_000) {
            waiting = { presses(wanted, p, isTurn = true) }
            waitsUntil = p.now + 1_500
        }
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

        is Question.Show -> presses(key(q.step), p, friendOf(q.step)?.id)

        Question.Popup -> presses("dismiss", p)

        is Question.DidItWork -> {
            val yes = (friendOf(q.step)?.id ?: phone.who ?: job.friends.firstOrNull { phone.hasIt(it.id) }?.id)?.let(phone::hasIt) == true
            asked[asked.lastIndex] += " said $yes"
            listOf(RunEvent.Answered(yes, p.now))
        }

        is Question.FieldInUse, is Question.SentToday -> listOf(RunEvent.Answered(false, p.now))

        is Question.OtherPlace -> {
            val yes = phone.isRight(friendOf(q.step)?.id)
            asked[asked.lastIndex] += " said $yes"
            listOf(RunEvent.Answered(yes, p.now))
        }
    }
}

internal enum class Mark3(val sign: Char, val long: String) {
    RIGHT('.', "right"),
    FAIR('?', "fair question, or left out and said so"),
    NEEDLESS('N', "needless question"),
    NOT_SENT('-', "nothing sent though it should"),
    FALSE_DONE('O', "false Done"),
    WRONG('X', "wrong person or place"),
    DOUBLE('D', "double"),
    AFTER_HIM('T', "sent again after he did it himself"),
    CRASHED('!', "ended in an exception"),
}

/** Lives through the days of one job and says what the truth is. */
internal class Days3(private val job: Job3) {
    val shower = Shower3(job).also { job.show(it) }
    val task = shower.task()

    class Lived(val job: Job3, val sit: Sit, val day: Int, val mark: Mark3, val why: String, val learned: Task, val millis: Long, val isEndless: Boolean, val isEmpty: Boolean)

    fun live(day: Int, sit: Sit, task: Task, isFamiliar: Boolean = false): Lived {
        val phone = Phone3(job, day, sit, isFamiliar)
        val today = showDay.plusDays(day.toLong())
        var r = Run3(phone, task, shower, today)
        val asked = ArrayList(r.asked)
        var end = r.end
        val last = r.sentSoFar.lastOrNull()?.let { k -> task.flat.firstOrNull { it.key == k } }?.let { r.friendOf(it.step) ?: job.friends[job.want.size / 2] }?.id
        val isCut = sit in setOf(Sit.TWICE, Sit.DIES_BEFORE, Sit.DIES_AFTER, Sit.DIES_PENDING)
        if (isCut) {
            if (r.result == null) phone.restart()
            if (r.result is RunResult.Done && r.learned.reachesSomebody) {
                asked += AGAIN
            } else {
                val sent = if (r.result is RunResult.Done) emptySet() else r.sentSoFar
                asked += "(second run, $sent)"
                r = Run3(phone, r.learned, shower, today, sent, isFirst = false, from = r.end + if (sit == Sit.DIES_PENDING) 20_000 else 60_000)
                asked += r.asked
                end = r.end
            }
        }
        val result = checkNotNull(r.result) { "$job $sit" }
        // What is on its way when he hears "Done" may take half a minute more.
        phone.screen(end + 30_000)
        val atEnd = phone.went.toList()
        phone.screen(end + 3 * 3_600_000)
        val want = job.want.filter { it.first !in phone.byHand }
        val missing = want.toMutableList().also { m -> atEnd.forEach { m.remove(it) } }
        val extra = phone.went.toMutableList().also { m -> want.forEach { m.remove(it) } }
        val told = result.notes.filter { it !is RunNote.Already }.map { "${it::class.simpleName} ${nameIn(it)}" }
        val already = result.notes.filterIsInstance<RunNote.Already>()
        val isDone = result is RunResult.Done
        val questions = asked.filter { it != AGAIN && "second run" !in it }
        val isUnsure = isCut && asked.any { "second run, [s" in it }
        val hasStopped = Run3.STOPPED in questions
        fun knows(id: String) = hasStopped || isUnsure && (id == last || job.hasTicks) || job.friends.first { it.id == id }.let { f ->
            told.any { f.name in it || it.endsWith(" ") } || questions.any { q -> (q.startsWith("SentToday") || q.startsWith("FieldInUse")) && q.substringBefore(" said").endsWith(id) }
        }
        val others = missing.filter { it.first != phone.target.id }
        val mark = when {
            phone.harm.isNotEmpty() || extra.any { it !in job.want } -> Mark3.WRONG
            extra.any { it.first !in phone.byHand } -> if (sit == Sit.HE_SENDS) Mark3.AFTER_HIM else Mark3.DOUBLE
            extra.isNotEmpty() -> Mark3.AFTER_HIM
            isDone && missing.any { !knows(it.first) } -> Mark3.FALSE_DONE
            isDone && missing.isEmpty() && questions.isEmpty() && (told.isEmpty() || phone.byHand.isNotEmpty()) -> Mark3.RIGHT
            sit.asks && (!sit.one || others.isEmpty() || hasStopped) -> Mark3.FAIR
            missing.isNotEmpty() -> Mark3.NOT_SENT
            else -> Mark3.NEEDLESS
        }
        val how = when (result) {
            is RunResult.Done -> "Done"
            is RunResult.Failed -> "Failed ${result.reason} ${result.step?.kind} ${result.step?.mark?.name}"
            is RunResult.Stopped -> "Stopped ${result.reason}"
        }
        val why = "day $day $sit(${phone.target.name}): $how, asked $asked, told $told, already ${already.size} | extra $extra missing $missing harm ${phone.harm} | " +
            "${phone.log} | keys ${phone.pressedKeys.takeLast(24)}"
        return Lived(job, sit, day, mark, why.replace("\n", " "), r.learned, result.millis, Run3.TOO_OFTEN in asked, phone.went.isEmpty())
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

    /** A day that ends in an exception is counted, too. */
    private fun tried(day: Int, sit: Sit, task: Task): Lived = try {
        live(day, sit, task)
    } catch (e: RuntimeException) {
        Lived(job, sit, day, Mark3.CRASHED, "day $day $sit: ${e.message} at ${(e.cause ?: e).stackTrace.take(4)}".replace("\n", " "), task, 0, isEndless = false, isEmpty = true)
    }

    fun ordinary(): List<Lived> {
        var t = task
        return (1..3).map { n -> tried(n, Sit.PLAIN, t).also { t = it.learned } }
    }

    fun special(): List<Lived> = job.days.map { tried(4 + (it.ordinal + job.number) % 4, it, task) }

    /** The days on which something doesn't go out once more, with the words of the exam before. */
    fun familiar(): List<Lived> = job.days.filter { it in setOf(Sit.FAILED, Sit.TAP_RETRY, Sit.PARTLY, Sit.OFFLINE) }.map { live(4 + (it.ordinal + job.number) % 4, it, task, isFamiliar = true) }

    private companion object {
        const val AGAIN = "(done today already)"
    }
}

/**
 * A hundred new jobs, three ordinary and twelve special days each. It only measures, and writes `build/friendsexam3/numbers.txt`. Jobs and days
 * were written before the first run, by somebody who didn't read the code that is examined.
 */
@RunWith(Parameterized::class)
internal class FriendsExam3Test(private val job: Job3) {
    @Test
    fun `three ordinary days and twelve special ones`() {
        val days = try {
            Days3(job)
        } catch (e: RuntimeException) {
            broken += "$job could not be shown: ${e.message}"
            throw e
        }
        val steps = days.task.steps.map { s -> "${s.kind}${if (s.once) "!" else ""} ${(s.mark?.row?.name ?: s.mark?.name).orEmpty()}${s.person?.let { " to $it" }.orEmpty()}" }
        shows += "$job | $steps | ${days.task.groups.map { g -> g.members.map { it.name } }}".replace("\n", " ")
        assertWithMessage("$job, during the show").that(days.shower.phone.went).isEqualTo(job.want)
        lived += days.ordinary()
        lived += days.special()
        familiar += days.familiar()
    }

    companion object {
        private val lived = ArrayList<Days3.Lived>()
        private val familiar = ArrayList<Days3.Lived>()
        private val shows = ArrayList<String>()
        private val broken = ArrayList<String>()

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<Job3> = jobs3

        @JvmStatic
        @AfterClass
        fun writeDown() = File("build/friendsexam3/numbers.txt").run {
            parentFile.mkdirs()
            writeText(report())
        }

        private fun row(name: String, all: List<Days3.Lived>): String {
            val counts = Mark3.entries.map { m -> all.count { it.mark == m } }
            val seconds = if (all.isEmpty()) 0.0 else all.map { it.millis }.average() / 1000
            return "%-34s %5d  ".format(name, all.size) + counts.joinToString(" ") { "%5d".format(it) } + "  %6.1f s".format(seconds)
        }

        private fun report() = buildString {
            val (ordinary, special) = lived.partition { it.sit == Sit.PLAIN }
            val head = "%-34s %5s  ".format("", "days") + Mark3.entries.joinToString(" ") { "%5s".format(it.sign) }
            appendLine(Mark3.entries.joinToString("  ") { "${it.sign} ${it.long}" })
            appendLine(head)
            appendLine(row("ordinary days", ordinary))
            appendLine(row("special days", special))
            appendLine(row("  carry on", special.filter { !it.sit.asks }))
            appendLine(row("  ask or stop", special.filter { it.sit.asks }))
            appendLine(row("  new ones", special.filter { !it.sit.old }))
            appendLine(row("  known from earlier exams", special.filter { it.sit.old }))
            appendLine("special days that no earlier exam has by name: ${special.count { !it.sit.old }} of ${special.size}")
            appendLine("the same question again and again: ${lived.count { it.isEndless }}")
            appendLine("fair, but nothing went out: ${lived.count { it.mark == Mark3.FAIR && it.isEmpty }}")
            val never = ordinary.groupBy { it.job }.filterValues { d -> d.none { it.mark == Mark3.RIGHT } }.keys
            appendLine("never repeatable: ${never.size} $never")
            appendLine("broken: $broken")
            appendLine(row("not gone out, own words", special.filter { l -> l.sit in familiar.map { it.sit } }))
            appendLine(row("not gone out, familiar words", familiar))
            for ((what, by) in listOf<Pair<String, (Days3.Lived) -> Any>>("language" to { it.job.lang }, "app" to { it.job.app }, "tree" to { it.job.skin.tree }, "ids" to { it.job.skin.ids })) {
                appendLine("\nby $what, ordinary\n$head")
                ordinary.groupBy(by).forEach { (k, all) -> appendLine(row("$k", all)) }
                appendLine("by $what, special\n$head")
                special.groupBy(by).forEach { (k, all) -> appendLine(row("$k", all)) }
            }
            appendLine("\nby kind of day\n$head")
            special.groupBy { it.sit }.toSortedMap().forEach { (k, all) -> appendLine(row("$k ${if (k.asks) "asks" else "carries on"}", all)) }
            appendLine("\nevery day")
            lived.groupBy { it.job }.forEach { (j, all) -> appendLine("%-70s ".format("$j ${j.name}") + all.joinToString("") { "${it.mark.sign}" }) }
            appendLine("\nbad days")
            for (l in lived.filter { it.mark != Mark3.RIGHT && it.mark != Mark3.FAIR }.sortedByDescending { it.mark }) appendLine("${l.mark} | ${l.job} | ${l.why}")
            appendLine("\nfair days")
            for (l in lived.filter { it.mark == Mark3.FAIR }) appendLine("${l.mark} | ${l.job} | ${l.why}")
            appendLine("\nshown")
            shows.forEach(::appendLine)
        }
    }
}
