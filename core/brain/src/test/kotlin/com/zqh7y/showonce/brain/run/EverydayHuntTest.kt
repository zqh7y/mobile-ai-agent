package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Dot
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Spot
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** What is different on the days after the show. Day 0 is the show: Friday, 25 December 2026. */
internal class Day(val n: Int) {
    val date: LocalDate = LocalDate.of(2026, 12, 25).plusDays(n.toLong())
    private val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    private val month = date.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val long = "$weekday, $month ${date.dayOfMonth}"
    val short = "${weekday.take(3)} ${date.dayOfMonth}"
    val hello = listOf("Good morning", "Good afternoon", "Good evening")[Math.floorMod(n, 3)]

    /** A number that is another one every day. */
    val many = 12 + n
    val few = n * 3 % 5

    /** Until the app shows its first page. */
    val start = if (n == 4) 5_000L else 300L

    /** Until another page comes. */
    val turn = when (n) {
        4 -> 1_500L
        6 -> 3_200L
        else -> 200L
    }

    /** Until the server has answered. */
    val answer = when (n) {
        3 -> 2_000L
        6 -> 4_500L
        else -> 300L
    }

    /** Something else was opened last in this app. */
    val isOther = n == 3

    /** The app still stands where the run of yesterday ended. */
    val isKept = n == 2 || n == 7

    /** A filter from the last time is still chosen. */
    val isFiltered = n == 5

    /** A line at the bottom, for four seconds. */
    val hasNote = n == 5

    /** A card on the first page. */
    val hasTip = n == 6 || n == 1

    /** New things stand on top of the lists. */
    val hasMore = n in listOf(2, 5, 7)
}

/** A made-up app: pages by name, and what happens when something is pressed. What it does counts at once and is seen later. */
internal class Made(val day: Day, private val kit: Made.() -> Unit) : World() {
    val got = ArrayList<String>()
    val typed = HashMap<String, String>()
    val state = HashMap<String, String>()
    private val pages = LinkedHashMap<String, ScreenBuilder.() -> Unit>()
    private val names = HashMap<String, String>()
    private var onPress: (String, String?) -> Unit = { _, _ -> }
    private var onWay: (Look, List<Pair<Float, Float>>, Long) -> Unit = { _, _, _ -> }
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    var at = "home"
    var isFront = false
    var now = 0L
    var openedAt = -100_000L
    var isRunning = false

    /** Which window the pressed thing was in. */
    var window = 0
    var pressed = -1

    init {
        kit()
    }

    fun page(name: String, title: String = "App", draw: ScreenBuilder.() -> Unit) {
        pages[name] = draw
        names[name] = title
    }

    fun pages(): Set<String> = pages.keys

    fun press(what: (String, String?) -> Unit) {
        onPress = what
    }

    /** A finger that rests for a while and then goes this way. */
    fun carry(what: (Look, List<Pair<Float, Float>>, Long) -> Unit) {
        onWay = what
    }

    fun go(page: String) = after(day.turn) { at = page }

    fun answer(what: () -> Unit) = after(day.answer, what)

    fun after(millis: Long, what: () -> Unit) {
        later += now + millis to what
    }

    operator fun get(key: String): String? = state[key]
    operator fun set(key: String, value: String) {
        state[key] = value
    }

    private fun tick(t: Long) {
        now = t
        while (true) {
            val next = later.filter { it.first <= t }.minByOrNull { it.first } ?: return
            later -= next
            next.second()
        }
    }

    override fun screen(now: Long): Screen {
        tick(now)
        if (!isFront) return screen("com.home") { icon("App") }
        if (now < openedAt + day.start) return screen("com.chat", title = "App") { icon(id = "logo", clickable = false, box = Box(340, 1000, 740, 1400)) }
        return screen("com.chat", title = names[at]) {
            pages.getValue(at)()
            if (at == "other") {
                rows("other", 900, listOf("Spring", "Summer", "Autumn", "Winter").map { listOf("$it in numbers", "All about it") })
            }
            if (at == "home" && day.hasNote && now < openedAt + day.start + 4_000) {
                group(id = "snackbar", box = Box(40, 2050, 1040, 2180)) { text("Everything is up to date", id = "snackbar_text", box = Box(80, 2080, 800, 2150)) }
            }
            if (at == "home" && day.hasTip) {
                group(id = "tip_card", box = Box(40, 1900, 1040, 2040)) {
                    text("New: choose your own colours", id = "tip_text", box = Box(80, 1940, 760, 2000))
                    icon("Dismiss", id = "tip_close", box = Box(920, 1920, 1020, 2020))
                }
            }
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> {
                note("open${if (a.atStart) " anew" else ""}")
                if (!isFront || a.atStart) openedAt = now
                isFront = true
                if (a.atStart) at = "home"
            }

            Action.Home -> isFront = false

            Action.Back -> {
                note("back")
                if (at == "home") isFront = false else at = "home"
            }

            is Action.Carry -> onWay(Look(on), a.way(Look(on)), a.stood ?: 0)

            is Action.SwipeOver -> onWay(Look(on), a.way(on.width, on.height), a.stood ?: 0)

            is Action.Write -> {
                val n = on.nodes[checkNotNull(node)]
                note("write ${a.text}")
                typed[n.viewId.orEmpty().substringAfter('/')] = a.text
            }

            is Action.Press -> {
                val look = Look(on)
                // A finger hits whatever lies on top there.
                val n = if (a.byFinger) on.nodes[checkNotNull(node)].box.let { look.at(it.centerX, it.centerY) } ?: node else checkNotNull(node)
                val button = look.pressable(n) ?: n
                val row = look.rowOf(n)?.second?.let(look::rowName)?.let { on.nodes[it].text ?: on.nodes[it].description }
                val name = look.face(button).let { it.title ?: it.name }.orEmpty()
                window = on.nodes[button].window
                pressed = button
                note("press $name")
                onPress(name, row)
            }

            else -> Unit
        }
    }
}

// ---- Parts of pages ------------------------------------------------------------------------------------------------

internal fun ScreenBuilder.bar(title: String, vararg icons: String) {
    text(title, id = "toolbar_title", box = Box(60, 110, 700, 180))
    icons.forEachIndexed { k, i -> icon(i, id = "action_$k", box = Box(940 - k * 130, 90, 1060 - k * 130, 210)) }
}

internal fun ScreenBuilder.nav(open: String, vararg names: String, badge: Int = 0) {
    horizontal(id = "bottom_nav", box = Box(0, 2220, 1080, 2400)) {
        val w = 1080 / names.size
        names.forEachIndexed { k, t ->
            val says = if (k == 1 && badge > 0) "$badge new" else null
            node(Node(role = Role.TAB, viewId = "com.chat:id/tab_$k", text = t, state = says, clickable = true, selected = t == open, box = Box(k * w, 2220, k * w + w, 2400)))
        }
    }
}

internal fun ScreenBuilder.rows(
    id: String,
    top: Int,
    all: List<List<String>>,
    height: Int = 200,
    clickable: Boolean = true,
    tail: ScreenBuilder.(Int, Int) -> Unit = { _, _ -> },
) {
    list(id = id, box = Box(0, top, 1080, minOf(1880, top + all.size * height))) {
        all.forEachIndexed { k, r ->
            val y = top + k * height
            if (y + height > 1880) return@forEachIndexed
            row(id = "${id}_row", clickable = clickable, box = Box(0, y, 1080, y + height - 10)) {
                r.forEachIndexed { j, t -> text(t, id = "${id}_line$j", box = Box(180, y + 15 + j * 58, 800, y + 68 + j * 58)) }
                tail(k, y)
            }
        }
    }
}

internal fun ScreenBuilder.chips(id: String, top: Int, all: List<String>, chosen: String?, checkable: Boolean = false, width: Int = 250) {
    all.forEachIndexed { k, c ->
        val isIt = c == chosen
        val left = 40 + k % 4 * width
        val y = top + k / 4 * 110
        node(
            Node(
                role = if (checkable) Role.RADIO else Role.BUTTON,
                viewId = "com.chat:id/$id",
                text = c,
                clickable = true,
                checkable = checkable,
                checked = checkable && isIt,
                selected = !checkable && isIt,
                box = Box(left, y, left + width - 20, y + 95),
            ),
        )
    }
}

internal fun ScreenBuilder.big(name: String, id: String = "main_button", top: Int = 1_000) = button(name, id = id, box = Box(60, top, 1020, top + 140))

internal fun ScreenBuilder.line(text: String, id: String, top: Int) = text(text, id = id, box = Box(60, top, 900, top + 64))

// ---- The show, and a person who answers ------------------------------------------------------------------------------

/** Shows a task by hand. */
internal class Hands(private val app: Made) {
    private val raw = ArrayList<Raw>()
    private var now = 1_000L

    private fun see() {
        now += 300
        raw += RawScreen(now, app.screen(now))
    }

    /** @param atOnce the first page is there so quickly that nobody sees the app start */
    fun open(atOnce: Boolean = false) {
        see()
        app.act(Action.Open("com.chat", atStart = false), app.screen(now), null, now)
        if (!atOnce) {
            now += 100
            raw += RawScreen(now, app.screen(now))
        }
        now += 1_000
        see()
    }

    fun tap(name: String, hold: Boolean = false) = touch(name, hold) { l, i -> l.face(i).name == name || l.face(i).title == name }

    /** The button with this name in the row that begins with [row]. */
    fun tapIn(row: String, name: String) = touch(name, false) { l, i ->
        l.face(i).name == name && l.rowOf(i)?.second?.let(l::rowName)?.let { l.screen.nodes[it].text } == row
    }

    fun touch(name: String, hold: Boolean, which: (Look, Int) -> Boolean) {
        now += 1_500
        val s = app.screen(now)
        val look = Look(s)
        val n = s.nodes.indices.firstOrNull { look.visible(it) && s.nodes[it].clickable && which(look, it) } ?: error("no $name on ${app.at}")
        raw += RawTouch(now, if (hold) TouchKind.HOLD else TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
        app.act(Action.Press(n, hold = hold, byFinger = false), s, n, now)
        now += 2_500
        see()
    }

    /** @param taps false when the keyboard is there already, because the page was opened to write */
    fun type(text: String, id: String? = null, taps: Boolean = true, password: Boolean = false) {
        if (taps) touch("field", false) { l, i -> l.screen.nodes[i].let { it.editable && (id == null || it.viewId?.endsWith("/$id") == true) } }
        val s = app.screen(now)
        val field = s.nodes.indexOfFirst { it.editable && (id == null || it.viewId?.endsWith("/$id") == true) }
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, "com.chat", field, text.takeUnless { password }, password)
        now += 400
        app.act(Action.Write(field, text), s, field, now)
        see()
    }

    /** Two quick ones on the same place. */
    fun twice(x: Int, y: Int) {
        now += 1_500
        raw += RawTouch(now, TouchKind.TWICE, x, y, x, y, 300)
        see()
    }

    /** A finger somewhere, whatever lies there. */
    fun place(x: Int, y: Int) {
        now += 1_500
        raw += RawTouch(now, TouchKind.TAP, x, y)
        see()
    }

    fun pull(x: Int, y: Int, toX: Int, toY: Int, millis: Long = 300) {
        now += 1_500
        raw += RawTouch(now, TouchKind.MOVE, x, y, toX, toY, millis)
        see()
    }

    /** The finger rests, goes this way, and the app does with it what it does. */
    fun carry(way: List<Pair<Int, Int>>, stood: Long = 600, millis: Long = 400) {
        now += 1_500
        val (x, y) = way.first()
        val (toX, toY) = way.last()
        raw += RawTouch(now, TouchKind.MOVE, x, y, toX, toY, stood + millis, stood, way.subList(1, way.lastIndex).map { (a, b) -> Dot(a, b) })
        val s = app.screen(now)
        val parts = way.map { (a, b) -> a.toFloat() / s.width to b.toFloat() / s.height }
        val via = parts.subList(1, parts.lastIndex).map { (a, b) -> Spot(a, b) }
        val (from, to) = parts.first() to parts.last()
        app.act(Action.SwipeOver(Swipe.UP, from.first, from.second, to.first, to.second, millis, stood, via), s, null, now)
        now += 2_000
        see()
    }

    /** The app says by itself that another text stands in this field. */
    fun fills(id: String, text: String) {
        raw += RawText(now, "com.chat", app.screen(now).nodes.indexOfFirst { it.editable && it.viewId?.endsWith("/$id") == true }, text)
        see()
    }

    fun back() {
        now += 900
        raw += RawKey(now, Key.BACK)
        app.act(Action.Back, app.screen(now), null, now)
        see()
    }

    fun task(): Task {
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("day"))
        val (s, g) = Groups.group(steps)
        return Task("t", "Day", s, g, salt = "day", hasRun = true)
    }
}

internal fun shown(app: Made, atOnce: Boolean = false, how: Hands.() -> Unit): Task = Hands(app).run {
    open(atOnce)
    how()
    task()
}

/** A run, with somebody who looks at the page and answers the way he meant it. */
internal class Try(val app: Made, task: Task, today: LocalDate? = null, stops: Boolean = false, private val newest: Boolean = false, how: FakePhone.() -> Unit = {}) {
    val asked = ArrayList<String>()
    private val phone = FakePhone(app)
    val result: RunResult
    val learned: Task

    init {
        phone.onAsk = { q, p ->
            asked += when (q) {
                is Question.Which -> "Which ${name(q.step)}"
                is Question.Show -> "Show ${name(q.step)}"
                Question.Popup -> "Popup"
                is Question.DidItWork -> "Did it work, ${name(q.step)}"
                is Question.FieldInUse -> "Field in use"
                is Question.SentToday -> "Sent today"
                is Question.OtherPlace -> "Other place"
            }
            p.now += 2_000
            if (stops) stop(p) else answer(q, p)
        }
        phone.onTurn = { t, p ->
            asked += "Your turn ${t.reason}, ${name(t.step)}"
            p.now += 2_000
            val s = app.screen(p.now)
            val at = t.node?.takeIf { it in s.nodes.indices }
            if (stops) {
                stop(p)
            } else if (t.step.values.text != null) {
                val f = at ?: s.nodes.indexOfFirst { it.editable }
                if (f < 0) stop(p) else listOf(RunEvent.GoOn(p.now)).also { app.act(Action.Write(f, t.step.values.text.orEmpty()), s, f, p.now) }
            } else if (at != null) {
                listOf(his(at, p))
            } else {
                find(t.step, p)?.let { listOf(his(it, p)) } ?: stop(p)
            }
        }
        phone.how()
        result = phone.run(task, today = today)
        learned = phone.saved ?: task
    }

    private fun stop(p: FakePhone): List<RunEvent> = listOf(RunEvent.Stop(p.now)).also { asked += "(stopped)" }

    private fun name(s: Step): String = s.mark?.let { m -> m.row?.name?.takeIf { m.row?.whole == true } ?: m.name ?: m.viewId } ?: s.kind.name

    private fun his(n: Int, p: FakePhone): RunEvent {
        val s = app.screen(p.now)
        app.byUser = true
        app.act(Action.Press(n, hold = false, byFinger = false), s, n, p.now)
        app.byUser = false
        return RunEvent.UserPressed(Look(s), n, p.now)
    }

    private fun find(step: Step, p: FakePhone): Int? {
        val l = Look(app.screen(p.now))
        val names = listOfNotNull(step.mark?.title, step.mark?.text, step.mark?.description, step.mark?.row?.name.takeIf { step.mark?.row?.whole == true })
        // Who wants the newest photo takes the one at the top, and not the one with the same words.
        if (newest && step.mark?.row?.whole == true && names.any { it.any(Char::isDigit) }) {
            val list = l.screen.nodes.indices.firstOrNull { l.screen.nodes[it].role.holdsRows && l.visible(it) }
            return list?.let { l.rows(it).firstOrNull()?.node }
        }
        val all = l.screen.nodes.indices.filter { l.visible(it) && l.screen.nodes[it].clickable }

        // "Start lesson 14" is what he meant with "Start lesson 13".
        fun words(t: String?) = t?.filterNot(Char::isDigit)
        return all.firstOrNull { l.face(it).name in names || l.face(it).title in names } ?: all.firstOrNull { words(l.face(it).name) in names.map(::words) }
    }

    private fun answer(q: Question, p: FakePhone): List<RunEvent> = when (q) {
        is Question.Which -> if (newest) {
            listOf(RunEvent.Chosen(q.nodes.indices.minBy { q.look.screen.nodes[q.nodes[it]].box.top }, p.now))
        } else {
            val names = listOfNotNull(q.step.mark?.title, q.step.mark?.text, q.step.mark?.description, q.step.mark?.row?.name)
            val k = q.nodes.indexOfFirst { q.look.face(it).name in names || q.look.face(it).title in names }
            if (k >= 0 || q.nodes.size == 1) listOf(RunEvent.Chosen(maxOf(k, 0), p.now)) else listOf(RunEvent.Chosen(null, p.now))
        }

        is Question.Show -> find(q.step, p)?.let { listOf(his(it, p)) } ?: stop(p)

        Question.Popup -> {
            val l = Look(app.screen(p.now))
            val close = l.screen.nodes.indices.firstOrNull { l.visible(it) && l.face(it).name in setOf("Later", "Not now", "No thanks", "Dismiss", "Close") }
            close?.let { listOf(his(it, p)) } ?: stop(p)
        }

        is Question.DidItWork -> listOf(RunEvent.Answered(app.got.isNotEmpty() || app.log.any { it.startsWith("press ${name(q.step)}") }, p.now))

        is Question.FieldInUse, is Question.SentToday, is Question.OtherPlace -> listOf(RunEvent.Answered(true, p.now))
    }
}

/**
 * An ordinary task.
 * @param want what has to come out on that day
 * @param fair days on which a question is right, because something really is unclear then
 */
internal class Job(
    val name: String,
    val fair: Set<Int> = emptySet(),
    /** It ends on a page that is there to be looked at. When it is still open, nothing is left to do. */
    val onlyLooks: Boolean = false,
    /** He means the first one in the list, whatever it is called today. */
    val newest: Boolean = false,
    val want: (Day) -> List<String>,
    val show: Hands.() -> Unit,
    val app: Made.() -> Unit,
) {
    override fun toString(): String = name
}

/** Forty-odd ordinary tasks on seven ordinary days. Nothing goes wrong, and nothing is asked that any person would know. */
@RunWith(Parameterized::class)
internal class EverydayHuntTest(private val job: Job) {

    @Test
    fun `seven ordinary days`() {
        var task = shown(Made(Day(0), job.app), how = job.show)
        val signs = StringBuilder()
        val needless = ArrayList<String>()
        val wrong = ArrayList<String>()
        var last = "home"
        var who: String? = null
        println("DAYS ${job.name} | steps ${task.flat.map { f -> "${f.step.kind} ${f.step.mark?.let { it.row?.name ?: it.name } ?: ""}${if (f.step.once) "!" else ""}" }}")
        val millis = ArrayList<Long>()
        for (n in 1..7) {
            val day = Day(n)
            val app = Made(day, job.app)
            if (day.isKept) {
                app.at = last
                who?.let { app["who"] = it }
            }
            if (day.isOther && "other" in app.pages()) app.at = "other"
            val t = Try(app, task, day.date, newest = job.newest)
            millis += t.result.millis
            app.screen(t.result.millis + 100_000)
            val want = job.want(day)
            val isRight = app.got == want && (t.result is RunResult.Done)
            // Only looked at, and it is still there.
            val isThere = day.isKept && job.onlyLooks && app.got.isEmpty() && t.asked.isEmpty()
            val sign = if (isThere) {
                '.'
            } else if (app.got.size > want.size || app.got.any { it !in want }) {
                'X'
            } else if (!isRight && t.asked.isEmpty()) {
                if (t.result is RunResult.Done) 'O' else 'F'
            } else if (t.asked.isNotEmpty()) {
                '?'
            } else {
                '.'
            }
            signs.append(sign)
            if (sign in "XOF") wrong += "day $n: ${app.got} instead of $want, ${app.log}, ${t.result::class.simpleName}"
            if (sign == '?' && n !in job.fair) needless += "day $n: ${t.asked}"
            if (sign != '.') println("DAY  $n $sign asked ${t.asked} | ${app.log} | got ${app.got} | ${t.result::class.simpleName}")
            task = t.learned
            last = app.at
            who = app["who"]
        }
        println("EVERY-MILLIS ${millis.joinToString(" ")}")
        println("TABLE ${job.name.padEnd(34)} ${signs.toList().joinToString(" ")}")
        assertWithMessage("${job.name}, wrong").that(wrong).isEmpty()
        assertWithMessage("${job.name}, asked for nothing").that(needless).isEmpty()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<Job> = everydayJobs
    }
}
