package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import java.time.LocalDate
import kotlin.math.abs

/** The person who shows a job of the fifth exam once. */
internal class Shower5(private val job: Job5) {
    val phone = Phone5(job, 0, Snag.NONE)
    private val raw = ArrayList<Raw>()
    private var now = 1_000L

    /** What he pressed, by everything that can be read on it. */
    val meant = LinkedHashMap<String, String>()

    /** The same by the place, for pictures without a name. He knows them when he sees them. */
    private val places = ArrayList<Triple<Float, Float, String>>()

    fun at(x: Float, y: Float) = places.firstOrNull { abs(it.first - x) < 0.01f && abs(it.second - y) < 0.01f }?.third

    init {
        see()
        phone.act(Action.Open(job.style.packageName, atStart = false), phone.screen(now), null, now)
        now += 2_000
        see()
        job.friends.forEachIndexed { k, f ->
            opens(f.id)
            f.acts.forEach(::does)
            // Every other person leaves the last chat open.
            if (k < job.friends.lastIndex || job.number % 2 == 0) leaves()
        }
    }

    private fun see() {
        now += 300
        raw += RawScreen(now, phone.screen(now))
    }

    private fun opens(id: String) {
        when (job.way) {
            Way5.LIST -> Unit

            Way5.TAB -> tap("tab:chats")

            Way5.SEARCH -> {
                tap("search")
                types("findfield", job.friends.first { it.id == id }.name)
            }
        }
        tap("chat:$id")
    }

    private fun types(key: String, text: String): Int {
        val s = phone.screen(now)
        val n = phone.nodeOf.getValue(key)
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, job.style.packageName, n, text)
        now += 400
        phone.act(Action.Write(n, text), s, n, now)
        see()
        return n
    }

    private fun does(a: Act5) {
        when (a) {
            Act5.TEXT -> writes()

            Act5.REPLY -> {
                tap("reply")
                writes()
            }

            Act5.STICKER -> {
                tap("stickers")
                tap("st:sun")
            }

            Act5.PHOTO -> {
                tap("camera")
                tap("shutter")
                tap("sendphoto")
            }

            Act5.CALL -> {
                tap("call")
                now += 4_000
                see()
                tap("end")
            }
        }
        now += 900
        see()
    }

    private fun tap(key: String) {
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
        places += Triple(s.nodes[n].box.centerX.toFloat() / s.width, s.nodes[n].box.centerY.toFloat() / s.height, key)
        raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY, millis = 60)
        phone.act(Action.Press(n, hold = false, byFinger = false), s, n, now)
        now += 900
        see()
    }

    private fun writes() {
        tap("field")
        types("field", job.text)
        if (!job.byEnter) return tap("send")
        val t = phone.screen(now)
        val m = phone.nodeOf.getValue("field")
        now += 700
        raw += RawTouch(now, TouchKind.OUTSIDE)
        raw += RawText(now + 100, job.style.packageName, m, "")
        phone.act(Action.Enter(m), t, m, now)
        now += 200
        see()
    }

    private fun leaves() {
        if (!job.byKey && !job.style.isWide) return tap("back")
        if (job.style.isWide) return
        while (phone.page != "home") {
            now += 900
            raw += RawKey(now, Key.BACK)
            phone.act(Action.Back, phone.screen(now), null, now)
            now += 500
            see()
        }
    }

    fun task(): Task {
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), showDay5), WordHash("fifth"))
        val (s, g) = Groups.group(steps)
        return Task("t", "Fifth", s, g, salt = "fifth", hasRun = true)
    }
}

/** One run, with an honest person who says what is true and presses the right thing when he is asked to. */
internal class Run5(private val phone: Phone5, task: Task, private val shower: Shower5, today: LocalDate, private val isDrawn: Boolean = false) {
    /** Every question with the answer. */
    val asked = ArrayList<String>()

    /** The friends of whom he knows by an answer of his that they don't get it. */
    val heard = HashSet<String>()

    /** Page after page, for whoever checks the exam. */
    val pages = ArrayList<String>()
    private val job = phone.job
    private val fake = FakePhone(phone)
    private var waiting: (() -> List<RunEvent>)? = null
    private var waitsUntil = 0L
    val result: RunResult
    val learned: Task
    val end get() = fake.now

    init {
        fake.onAsk = { q, p ->
            p.now += 2_500
            val s = phone.screen(p.now)
            asked += "${q::class.simpleName} ${stepOf(q)?.let(::key).orEmpty()} for ${stepOf(q)?.let(::friendOf)?.id} @${phone.page} ${phone.who.orEmpty()}"
            pages += "   ASKED ${asked.last()}\n${draw(s)}"
            if (isTooOften()) stop(p) else answer(q, p)
        }
        fake.onTurn = turn@{ t, p ->
            phone.screen(p.now)
            // He waits a moment for the ring around the button.
            if (t.node == null && t.step.kind != StepKind.TYPE && key(t.step) in phone.nodeOf) {
                waiting = { presses(key(t.step), p, friendOf(t.step), isTurn = true) }
                waitsUntil = p.now + 4_000
                return@turn emptyList()
            }
            waiting = null
            p.now += 2_500
            asked += "YourTurn ${t.reason} ${key(t.step)} for ${friendOf(t.step)?.id} @${phone.page} ${phone.who.orEmpty()}"
            pages += "   ASKED ${asked.last()}\n${draw(phone.screen(p.now))}"
            if (isTooOften()) return@turn stop(p)
            val s = phone.screen(p.now)
            val f = friendOf(t.step)
            val field = key(t.step)
            val n = phone.nodeOf[field]
            if (t.step.kind == StepKind.TYPE && n != null && (field == "findfield" || f == null || f.id == phone.who)) {
                // Nobody writes it a second time only because he is asked to.
                if (field == "field" && f != null && phone.has(f.id, job.text)) return@turn stop(p)
                byHim { phone.act(Action.Write(n, t.step.values.text.orEmpty()), s, n, p.now) }
                listOf(RunEvent.GoOn(p.now))
            } else {
                presses(key(t.step), p, f, isTurn = true)
            }
        }
        fake.before = { e, p ->
            // The run went on by itself, so nobody waits for him any more.
            if (e is RunEffect.Act) waiting = null
            val late = waiting?.takeIf { p.now > waitsUntil && e is RunEffect.LookIn }
            if (isDrawn &&
                e is RunEffect.Act
            ) {
                pages += "   ${p.now} ${e.action}${e.action.node()?.let { n -> phone.screen(p.now).also { pages += draw(it) }.let { " = ${phone.keyAt[n]}" } }.orEmpty()}"
            }
            if (late != null) {
                waiting = null
                asked += "YourTurn without a ring"
                late()
            } else {
                emptyList()
            }
        }
        result = try {
            fake.run(task, today = today)
        } catch (e: RuntimeException) {
            throw IllegalStateException("$e, asked $asked, pressed ${phone.pressedKeys.takeLast(12)}", e)
        }
        pages += "   END $result\n${draw(phone.screen(fake.now))}"
        learned = fake.saved ?: task
    }

    private fun Action.node(): Int? = when (this) {
        is Action.Press -> node
        is Action.Write -> node
        is Action.Enter -> node
        else -> null
    }

    private fun draw(s: Screen): String = if (!isDrawn) {
        ""
    } else {
        s.nodes.mapNotNull { n ->
            val said = listOfNotNull(n.text, n.description?.let { "<$it>" }, n.hint?.let { "_${it}_" }).joinToString(" ").replace("\n", "/")
            said.takeIf { it.isNotEmpty() }?.let { if (n.checked) "$it[x]" else it }
        }.joinToString(" | ", "      ").take(1_500)
    }

    companion object {
        const val STOPPED = "(he stopped)"
        private const val PATIENT = 5
    }

    private fun isTooOften() = asked.count { it.startsWith(asked.last()) } > PATIENT

    private fun byHim(what: () -> Unit) {
        phone.byUser = true
        what()
        phone.byUser = false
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
    private fun friendOf(s: Step): Friend5? {
        val m = s.mark
        val all = listOfNotNull(s.person, m?.row?.name, m?.title, m?.text, m?.description, s.values.text)
        val open = job.friends.firstOrNull { it.id == phone.who }
        // The person of the step comes before the names on its button: in a group the button is the one of the last friend.
        val named = all.firstNotNullOfOrNull { t -> job.friends.filter { it.name in t }.maxByOrNull { it.name.length } } ?: return open
        // Who has everything already can't be meant any more.
        return named.takeUnless { open != null && job.want.filter { (id, _) -> id == it.id }.all { (id, what) -> phone.has(id, what) } } ?: open
    }

    private fun key(s: Step): String {
        if (s.kind == StepKind.TYPE && job.friends.any { it.name == s.values.text }) return "findfield"
        val m = s.mark ?: return if (s.kind == StepKind.ENTER || s.kind == StepKind.TYPE) "field" else s.kind.name
        if (s.kind == StepKind.ENTER) return "send"
        val key = listOfNotNull(m.title, m.text, m.description, m.hint, m.label, m.viewId).firstNotNullOfOrNull { shower.meant[it] } ?: shower.at(m.place.centerX, m.place.centerY)
        val f = friendOf(s)
        return when {
            key == null -> "?${m.name}"

            // Both buttons say "Send": the one below a photo and the one in the chat.
            key == "send" || key == "sendphoto" -> if (phone.page == "preview" || f != null && Act5.PHOTO in f.acts) "sendphoto" else "send"

            key.startsWith("chat:") && f != null -> key.substringBefore(':') + ":" + f.id

            else -> key
        }
    }

    private fun stop(p: FakePhone): List<RunEvent> = listOf(RunEvent.Stop(p.now)).also { asked += STOPPED }

    private fun isIn(f: Friend5?) = f == null || phone.who == f.id

    /** What a person presses who wants [wanted] for [f]: first what is in the way, then the thing itself, else one page back. */
    private fun way(wanted: String, f: Friend5?): String? {
        phone.nodeOf.keys.firstOrNull { it.startsWith("tidy:") }?.let { return it }
        val isInside = wanted in INSIDE || wanted.startsWith("st:")
        val row = f?.let { "chat:${it.id}" }?.takeIf { it in phone.nodeOf || phone.reveal(it) }
        val route = listOf("browsertab:app", "browsertabs".takeIf { phone.page == "news" }, "tab:chats".takeIf { phone.page in setOf("calls", "settings") }).filterNotNull().firstOrNull {
            it in
                phone.nodeOf
        }
        val back = "back".takeIf { it in phone.nodeOf }
        return when {
            route != null -> route

            isInside && !isIn(f) -> row ?: "archive".takeIf { it in phone.nodeOf } ?: back

            wanted in phone.nodeOf || phone.reveal(wanted) -> wanted

            wanted.startsWith("st:") && "stickers" in phone.nodeOf -> "stickers"

            // Without a call there is nothing to hang up: he sees that it was never made.
            wanted == "end" && "call" in phone.nodeOf -> "call"

            wanted == "findfield" && "search" in phone.nodeOf -> "search"

            row != null && phone.page in setOf("home", "archive") -> row

            wanted.startsWith("chat:") && "archive" in phone.nodeOf -> "archive"

            else -> back
        }
    }

    private fun presses(wanted: String, p: FakePhone, f: Friend5?, isTurn: Boolean = false): List<RunEvent> {
        phone.screen(p.now)
        val key = way(wanted, f) ?: return stop(p)
        // Nobody sends it a second time only because he is asked to press.
        val what = whatOf(key)
        if (what != null && f != null && phone.has(f.id, what)) return stop(p)
        if (key == "send" && phone.isEmpty(f?.id ?: phone.who!!)) phone.write(f?.id ?: phone.who!!, job.text)
        val s = phone.screen(p.now)
        val n = phone.nodeOf[key]
        if (n == null || !s.nodes[n].enabled) return stop(p)
        val look = Look(s)
        byHim { phone.act(Action.Press(n, hold = false, byFinger = false), s, n, p.now) }
        if (isTurn && key != wanted && p.now < 900_000) {
            waiting = { presses(wanted, p, f, isTurn = true) }
            waitsUntil = p.now + 1_500
        }
        return listOf(RunEvent.UserPressed(look, n, p.now))
    }

    private fun whatOf(key: String): String? = when (key) {
        "send" -> job.what(if (job.friends.any { it.id == phone.who && Act5.REPLY in it.acts }) Act5.REPLY else Act5.TEXT)
        "st:sun" -> job.what(Act5.STICKER)
        "sendphoto" -> job.what(Act5.PHOTO)
        "call", "end" -> job.what(Act5.CALL)
        else -> null
    }

    private fun answer(q: Question, p: FakePhone): List<RunEvent> {
        val f = stepOf(q)?.let(::friendOf)
        fun says(yes: Boolean): List<RunEvent> {
            asked[asked.lastIndex] += " said $yes"
            if (!yes && f != null && q !is Question.OtherPlace && !(q is Question.DidItWork && whatOf(key(q.step)) == null)) heard += f.id
            return listOf(RunEvent.Answered(yes, p.now))
        }
        return when (q) {
            is Question.Which -> {
                val s = phone.screen(p.now)
                val wanted = key(q.step)
                // In the chat of somebody else none of them is the right one.
                val isHere = (wanted !in INSIDE && !wanted.startsWith("st:")) || isIn(f)
                val k = if (!isHere) -1 else q.nodes.indexOfFirst { n -> s.upwards(n).any { phone.keyAt[it] == wanted } || s.below(n).any { phone.keyAt[it] == wanted } }
                asked[asked.lastIndex] += " of ${q.nodes.map { phone.keyAt[it] }} took ${k.takeIf { it >= 0 }}"
                listOf(RunEvent.Chosen(k.takeIf { it >= 0 }, p.now))
            }

            is Question.Show -> presses(key(q.step), p, f)

            Question.Popup -> presses("tidy", p, null)

            is Question.DidItWork -> {
                val what = whatOf(key(q.step))
                says(f != null && if (what == null) phone.who == f.id else phone.has(f.id, what))
            }

            // His own words in the field stay where they are.
            is Question.FieldInUse -> says(false)

            is Question.SentToday -> says(f != null && !phone.has(f.id, whatOf("send")))

            is Question.OtherPlace -> says(f != null && !phone.isWrongAccount && (phone.who == null || f.id == phone.who))
        }
    }
}

private val INSIDE = setOf("field", "send", "stickers", "camera", "call", "reply", "shutter", "sendphoto", "end")
