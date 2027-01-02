package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doubt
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
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import java.time.LocalDate

/** What is different on a day after the show. Day 0 is the show. Every app has its own luck. */
internal class Weather(val n: Int, private val seed: Int) {
    val date: LocalDate = LocalDate.of(2026, 12, 25).plusDays(n.toLong())

    /** The same number for the same question on the same day. */
    fun luck(what: String, of: Int): Int = if (n == 0) 0 else Math.floorMod((what.hashCode() * 31 + seed) * 7919 + n * 104_729, 9_973) % of

    val turn: Long = when (n) {
        4 -> 1_300
        6 -> 2_600
        else -> 200
    }
    val start: Long = when (n) {
        4 -> 4_500
        2 -> 1_200
        else -> 300
    }

    /** Until what comes from the net is there. */
    val answer: Long = when (n) {
        3 -> 1_800
        6 -> 3_500
        else -> 250
    }
    val many = 12 + n * 3
    val few = n * 3 % 5
    val hello = listOf("Good morning", "Good evening", "Good afternoon")[n % 3]
}

/** One app of the phone. It comes back where it was left, as long as it lives. */
internal class LongApp(val id: String, val name: String, val day: Weather, private val kit: LongApp.() -> Unit) {
    val pkg = "com.$id"
    val got = ArrayList<String>()
    val typed = HashMap<String, String>()
    val state = HashMap<String, String>()
    val stack = ArrayList(listOf("home"))
    private val pages = LinkedHashMap<String, ScreenBuilder.() -> Unit>()
    private val titles = HashMap<String, String>()
    var onPress: (String, String?) -> Unit = { _, _ -> }
    var onEnter: (String) -> Unit = {}
    private val begins = HashMap<String, Int>()
    private val sizes = HashMap<String, Pair<Int, Int>>()

    /** Pages on which somebody may have left the app yesterday. */
    var others: List<List<String>> = emptyList()
    lateinit var phone: LongPhone
    var openedAt = -100_000L
    var isAlive = false

    /** A page has words that come later than its frame. */
    var cameAt = -100_000L
    val at: String get() = stack.last()

    /** What can be said only when all is over, like which lamps are on. */
    var atEnd: () -> List<String> = { emptyList() }
    val isLoading: Boolean get() = phone.now < cameAt + day.answer

    init {
        kit()
    }

    fun page(name: String, title: String = this.name, draw: ScreenBuilder.() -> Unit) {
        pages[name] = draw
        titles[name] = title
    }

    fun press(what: (String, String?) -> Unit) {
        onPress = what
    }

    fun enter(what: (String) -> Unit) {
        onEnter = what
    }

    operator fun get(key: String): String = state[key].orEmpty()
    operator fun set(key: String, value: String) {
        state[key] = value
    }

    /** Another page comes on top of this one. */
    fun go(page: String) = phone.after(day.turn) {
        stack += page
        cameAt = phone.now
    }

    /** Another tab: what lay on top of the one before is gone. */
    fun tab(page: String) = phone.after(day.turn) {
        stack.clear()
        stack += page
        cameAt = phone.now
    }

    /** Whoever goes back once more than needed is out of the app. */
    fun back() = phone.after(day.turn) {
        if (stack.size > 1) {
            stack.removeLast()
        } else if (phone.front == this) {
            phone.front = null
        }
    }

    fun draw(): Screen = screen(pkg, title = titles[at] ?: name) {
        pages.getValue(at)()
        if (phone.keyboard) keyboard()
        phone.over(this@LongApp)?.invoke(this)
    }

    // ---- Parts of pages ---------------------------------------------------------------------------------------------

    fun ScreenBuilder.bar(title: String, back: Boolean = true, vararg icons: String) {
        if (back) icon("Navigate up", id = "up", box = Box(0, 90, 130, 210))
        text(title, id = "bar_title", box = Box(150, 110, 720, 180))
        icons.forEachIndexed { k, i -> icon(i, id = "action_$k", box = Box(940 - k * 130, 90, 1060 - k * 130, 210)) }
    }

    fun ScreenBuilder.tabs(open: String, vararg names: String) = horizontal(id = "tabs", box = Box(0, 2230, 1080, 2400)) {
        val w = 1080 / names.size
        names.forEachIndexed { k, t ->
            node(Node(role = Role.TAB, viewId = "$pkg:id/tab_$k", text = t, clickable = true, selected = t == open, box = Box(k * w, 2230, k * w + w, 2400)))
        }
    }

    /** A list that is longer than the page. */
    fun ScreenBuilder.rows(id: String, top: Int, all: List<List<String>>, bottom: Int = 2200, tail: ScreenBuilder.(Int, Int) -> Unit = { _, _ -> }) {
        val fit = (bottom - top) / ROW
        sizes[id] = fit to all.size
        val first = (begins[id] ?: 0).coerceIn(0, maxOf(0, all.size - fit))
        list(id = id, box = Box(0, top, 1080, bottom)) {
            all.drop(first).take(fit).forEachIndexed { k, r ->
                val y = top + k * ROW
                row(id = "${id}_row", box = Box(0, y, 1080, y + ROW - 10)) {
                    r.forEachIndexed { j, t -> text(t, id = "${id}_line$j", box = Box(170, y + 15 + j * 58, 820, y + 68 + j * 58)) }
                    tail(first + k, y)
                }
            }
        }
    }

    fun ScreenBuilder.line(t: String, top: Int, id: String? = null) = text(t, id = id, box = Box(60, top, minOf(1040, 100 + t.length * 25), top + 62))

    fun ScreenBuilder.big(t: String, top: Int, id: String? = null, enabled: Boolean = true) =
        button(t, id = id, enabled = enabled, box = Box(60, top, 1020, top + 130))

    fun ScreenBuilder.input(hint: String, id: String, top: Int, right: Int = 1020) = field(hint, id = id, text = typed[id], box = Box(60, top, right, top + 130))

    fun ScreenBuilder.circle() = node(Node(role = Role.PROGRESS, box = Box(480, 1100, 600, 1220)))

    fun scroll(viewId: String?, forward: Boolean) {
        val id = viewId.orEmpty().substringAfter('/')
        val (fit, size) = sizes[id] ?: return
        val old = (begins[id] ?: 0).coerceIn(0, maxOf(0, size - fit))
        begins[id] = (old + if (forward) fit - 1 else 1 - fit).coerceIn(0, maxOf(0, size - fit))
    }

    fun toTop() = begins.clear()

    private companion object {
        const val ROW = 190
    }
}

/** A phone with several apps, a home screen, recent apps, and things that come up by themselves. */
internal class LongPhone(val day: Weather, apps: List<LongApp>) : World() {
    val apps = apps.onEach { it.phone = this }
    val got = ArrayList<String>()
    var front: LongApp? = null
    var isShadeOpen = false
    var isRecents = false
    var keyboard = false
    var now = 0L
    private val later = ArrayList<Pair<Long, () -> Unit>>()

    /** What lies over an app until it is closed: the package, and the page on which it comes. */
    class Over(val app: String, val page: String, val closes: Set<String>, val lasts: Long = Long.MAX_VALUE, val draw: ScreenBuilder.() -> Unit) {
        var since = -1L
        var isOver = false
    }
    var over: Over? = null

    /** Somebody was writing here yesterday. */
    val drafts = HashSet<Pair<String, String>>()

    fun app(id: String): LongApp = apps.first { it.id == id }

    fun after(millis: Long, what: () -> Unit) {
        later += now + millis to what
    }

    fun over(app: LongApp): (ScreenBuilder.() -> Unit)? {
        val o = over?.takeIf { it.app == app.id && it.page == app.at && !it.isOver } ?: return null
        if (o.since < 0) o.since = now
        if (now - o.since > o.lasts) o.isOver = true
        return o.draw.takeIf { !o.isOver }
    }

    fun tick(t: Long) {
        now = t
        while (true) {
            val next = later.filter { it.first <= t }.minByOrNull { it.first } ?: return
            later -= next
            next.second()
        }
    }

    override fun screen(now: Long): Screen {
        tick(now)
        if (isShadeOpen) return screen("com.android.systemui", title = "Notification shade") {}
        if (isRecents) return screen("com.home", title = "Recent apps") { apps.forEach { icon(it.name) } }
        val a = front ?: return screen("com.home", title = "Home") { apps.forEach { icon(it.name) } }
        if (now < a.openedAt + day.start) return screen(a.pkg, title = a.name) { icon(id = "logo", clickable = false, box = Box(340, 1000, 740, 1400)) }
        return a.draw()
    }

    fun toFront(id: String, atStart: Boolean = false) {
        val a = apps.first { it.id == id || it.pkg == id }
        if (atStart) loses(a) { true }
        if (!a.isAlive || atStart) {
            a.openedAt = now
            if (atStart) a.stack.apply { clear() }.add("home")
            a.toTop()
        }
        a.isAlive = true
        isShadeOpen = false
        isRecents = false
        keyboard = false
        front = a
    }

    /** What he had begun to write is gone. */
    private fun loses(a: LongApp, which: (String) -> Boolean) = drafts.filter { it.first == a.id && which(it.second) && a.typed[it.second] != null }.forEach {
        got += "lost his text"
        drafts -= it
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        val app = front
        when (a) {
            is Action.Open -> {
                tell("open ${a.packageName}${if (a.atStart) " anew" else ""}")
                toFront(a.packageName, a.atStart)
            }

            Action.Home -> {
                tell("home")
                front = null
                keyboard = false
            }

            Action.HideKeyboard -> keyboard = false

            Action.Back -> {
                tell("back")
                if (keyboard) {
                    keyboard = false
                } else if (app != null) {
                    val dialog = over?.takeIf { it.app == app.id && it.page == app.at && !it.isOver && it.since >= 0 && it.closes.isNotEmpty() }
                    if (dialog != null) {
                        dialog.isOver = true
                    } else if (app.stack.size > 1) {
                        loses(app) { true }
                        app.back()
                    } else {
                        front = app.openedFrom?.also { app.openedFrom = null }
                    }
                }
            }

            is Action.Scroll -> {
                tell("scroll ${a.forward}")
                app?.scroll(on.nodes[a.node].viewId, a.forward)
            }

            is Action.Write -> {
                val id = on.nodes[checkNotNull(node)].viewId.orEmpty().substringAfter('/')
                tell("write ${a.text}")
                if (drafts.any { it == app?.id to id } && app?.typed?.get(id).orEmpty().isNotEmpty() && !byUser) {
                    got += "lost his text"
                    drafts -= app!!.id to id
                }
                app?.typed?.set(id, a.text)
            }

            is Action.Enter -> {
                tell("enter")
                keyboard = false
                app?.onEnter?.invoke(on.nodes[checkNotNull(node)].viewId.orEmpty().substringAfter('/'))
            }

            is Action.Press -> {
                val look = Look(on)
                val n = if (a.byFinger) on.nodes[checkNotNull(node)].box.let { look.at(it.centerX, it.centerY) } ?: node else checkNotNull(node)
                val button = look.pressable(n) ?: n
                if (on.packageName != app?.pkg) return tell("missed the page")
                hit(app, look, button)
                // The second finger meets what stands there by then.
                if (a.twice) {
                    val then = Look(screen(now))
                    on.nodes[button].box.let { then.at(it.centerX, it.centerY) }?.let { then.pressable(it) }?.let { hit(app, then, it) }
                }
            }

            is Action.PressPlace -> tell("place ${a.x} ${a.y}")

            else -> tell("$a")
        }
    }

    private fun tell(what: String) = note("${now / 100 / 10f} $what")

    private fun hit(app: LongApp, look: Look, button: Int) {
        val n = look.screen.nodes[button]
        val row = look.rowOf(button)?.second?.let(look::rowName)?.let { look.screen.nodes[it].text ?: look.screen.nodes[it].description }
        val name = look.face(button).let { it.title ?: it.name }.orEmpty()
        tell("press $name")
        // The page is leaving already, and a second finger does nothing any more.
        if (later.isNotEmpty() && !n.editable) return
        if (n.editable) {
            keyboard = true
            return
        }
        keyboard = false
        val o = over?.takeIf { it.app == app.id && it.page == app.at && !it.isOver && it.since >= 0 }
        if (o != null && name in o.closes) {
            o.isOver = true
            return
        }
        if (name == "Navigate up") return app.back()
        app.onPress(name, row)
    }
}

/** Who pressed a link or "Share" in another app comes back there. */
internal var LongApp.openedFrom: LongApp?
    get() = state["from"]?.let { id -> phone.apps.firstOrNull { it.id == id } }
    set(a) {
        if (a == null) state.remove("from") else state["from"] = a.id
    }

/** Shows a long task by hand, the way people do it. */
internal class LongHands(private val p: LongPhone) {
    private val raw = ArrayList<Raw>()
    private var now = 1_000L

    private fun see(after: Long = 300) {
        now += after
        raw += RawScreen(now, p.screen(now))
    }

    fun begin() = see()

    private fun isApp() = p.front != null

    fun home() {
        now += 1_200
        raw += RawTouch(now, TouchKind.OUTSIDE)
        p.act(Action.Home, p.screen(now), null, now)
        now += 200
        raw += RawKey(now, Key.HOME)
        see(0)
    }

    private fun comes(id: String) {
        now += 900
        raw += RawTouch(now, TouchKind.OUTSIDE)
        p.tick(now)
        p.toFront(id)
        see(100)
        see(1_500)
    }

    /** From the home screen. */
    fun open(id: String) {
        if (isApp()) home()
        comes(id)
    }

    /** From the page with the recent apps. */
    fun recent(id: String) {
        now += 1_200
        raw += RawTouch(now, TouchKind.OUTSIDE)
        raw += RawKey(now + 150, Key.HOME)
        p.isRecents = true
        see()
        comes(id)
    }

    /** With a quick swipe along the bottom edge. Nothing is seen in between, and it looks like "back". */
    fun flick(id: String) {
        now += 1_500
        p.tick(now)
        p.toFront(id)
        now += 300
        raw += RawKey(now, Key.BACK)
        see(0)
        see(600)
    }

    /** A notification in the shade was pressed, and it opens its page. */
    fun notification(id: String, page: String, prepare: LongApp.() -> Unit = {}) {
        now += 1_500
        p.isShadeOpen = true
        see()
        now += 900
        raw += RawTouch(now, TouchKind.OUTSIDE)
        p.tick(now)
        p.toFront(id)
        p.app(id).apply {
            prepare()
            if (at != page) stack += page
        }
        see(1_200)
    }

    fun tap(name: String, wait: Long = 2_200) = touch(name, wait) { l, i -> l.face(i).name == name || l.face(i).title == name }

    fun tapIn(row: String, name: String) = touch(name, 2_200) { l, i ->
        l.face(i).name == name && l.rowOf(i)?.second?.let(l::rowName)?.let { l.screen.nodes[it].text } == row
    }

    private fun touch(name: String, wait: Long, twice: Long = 0, which: (Look, Int) -> Boolean) {
        now += 1_300
        val s = p.screen(now)
        val look = Look(s)
        val n = s.nodes.indices.firstOrNull { look.visible(it) && s.nodes[it].clickable && which(look, it) } ?: error("no $name on ${p.front?.id}/${p.front?.at}")
        val box = s.nodes[n].box
        fun down() {
            raw += RawTouch(now, TouchKind.TAP, box.centerX, box.centerY)
            val there = p.screen(now)
            val k = Look(there).let { l -> l.at(box.centerX, box.centerY)?.let(l::pressable) } ?: return
            p.act(Action.Press(k, hold = false, byFinger = false), there, k, now)
        }
        if (twice < 0) {
            raw += RawTouch(now, TouchKind.TWICE, box.centerX, box.centerY, box.centerX, box.centerY, 200)
            p.act(Action.Press(n, hold = false, byFinger = false, twice = true), s, n, now)
        } else {
            down()
        }
        if (twice > 0) {
            now += twice
            // The page hasn't moved yet, and the finger is down again.
            down()
        }
        see(400)
        see(wait)
    }

    /** By accident, so quickly that it is one double press. */
    fun tapTwice(name: String) = touch(name, 2_000, twice = -1) { l, i -> l.face(i).name == name || l.face(i).title == name }

    /** By accident, a little slower. */
    fun tapAgain(name: String) = touch(name, 2_000, twice = 120) { l, i -> l.face(i).name == name || l.face(i).title == name }

    /** The finger touches a word that does nothing. */
    fun rest(words: String) {
        now += 1_000
        val s = p.screen(now)
        val b = s.nodes.first { it.text == words }.box
        raw += RawTouch(now, TouchKind.TAP, b.centerX, b.centerY)
        see(1_800)
    }

    fun scroll(list: String, forward: Boolean = true) {
        now += 900
        val s = p.screen(now)
        val n = s.nodes.indexOfFirst { it.viewId?.endsWith("/$list") == true }
        raw += if (forward) RawTouch(now, TouchKind.MOVE, 540, 1700, 540, 600, 250) else RawTouch(now, TouchKind.MOVE, 540, 600, 540, 1700, 250)
        p.act(Action.Scroll(n, forward), s, null, now)
        see(700)
    }

    /** He reads. */
    fun read(millis: Long = 6_000) = see(millis)

    /** Letter by letter, perhaps with a mistake that is put right. */
    fun type(text: String, id: String, wrong: String? = null) {
        touch("field", 500) { l, i -> l.screen.nodes[i].let { it.editable && it.viewId?.endsWith("/$id") == true } }
        wrong?.let { put(it, id) }
        wrong?.commonPrefixWith(text)?.takeIf { it.isNotEmpty() }?.let { put(it, id) }
        put(text.take(text.length / 2), id)
        put(text, id)
        see(400)
    }

    private fun put(text: String, id: String) {
        val s = p.screen(now)
        val field = s.nodes.indexOfFirst { it.editable && it.viewId?.endsWith("/$id") == true }
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        now += 400
        raw += RawText(now, s.packageName, field, text)
        p.act(Action.Write(field, text), s, field, now)
        see(200)
    }

    /** The key on the keyboard. */
    fun enter(id: String) {
        now += 700
        val s = p.screen(now)
        val field = s.nodes.indexOfFirst { it.editable && it.viewId?.endsWith("/$id") == true }
        raw += RawTouch(now, TouchKind.OUTSIDE)
        p.act(Action.Enter(field), s, field, now)
        see(400)
        see(1_800)
    }

    /** The gesture at the edge. With the keyboard open it only closes that. */
    fun back() {
        now += 1_000
        raw += RawTouch(now, TouchKind.OUTSIDE)
        val s = p.screen(now)
        p.act(Action.Back, s, null, now)
        now += 400
        if (s.keyboard == null) raw += RawKey(now, Key.BACK)
        see(0)
        see(900)
    }

    fun task(): Task {
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("long"))
        // Right after the show he is asked once whether "Collect" below "30 points" costs something, and he says no.
        val told = steps.map { s -> s.copy(doubt = s.doubt?.let { Doubt(fine = it.fine + it.open, asked = true) }) }
        val (s, g) = Groups.group(told)
        return Task("t", "Long", s, g, salt = "long", hasRun = true)
    }
}

/** What was asked in a run, and a person who answers the way he meant it. */
internal class LongTry(private val p: LongPhone, task: Task) {
    val asked = ArrayList<String>()
    private val phone = FakePhone(p)

    /** Step after step, the way it went. */
    val way: List<Int> get() = phone.effects.filterIsInstance<RunEffect.Progress>().map { it.done }
    val result: RunResult
    val learned: Task

    init {
        phone.onAsk = { q, f ->
            asked += when (q) {
                is Question.Which -> "Which ${name(q.step)}"
                is Question.Show -> "Show ${q.step.kind} ${name(q.step)} ${q.step.values.text.orEmpty()}"
                Question.Popup -> "Popup"
                is Question.DidItWork -> "Did it work, ${name(q.step)}"
                is Question.FieldInUse -> "Field in use"
                is Question.SentToday -> "Sent today"
                is Question.OtherPlace -> "Other place ${q.name}"
            } + " at ${phone.effects.filterIsInstance<RunEffect.Progress>().lastOrNull()?.done} on ${p.front?.id}/${p.front?.at}"
            f.now += 2_000
            answer(q, f)
        }
        phone.onTurn = { t, f ->
            asked += "Your turn ${t.reason}, ${name(t.step)}"
            f.now += 2_000
            val at = t.node?.takeIf { it in p.screen(f.now).nodes.indices } ?: find(t.step, f)
            if (at == null || t.step.values.text != null) stop(f) else listOf(his(at, f))
        }
        result = phone.run(task, today = p.day.date)
        learned = phone.saved ?: task
    }

    private fun stop(f: FakePhone): List<RunEvent> = listOf(RunEvent.Stop(f.now)).also { asked += "(stopped)" }

    private fun his(n: Int, f: FakePhone): RunEvent {
        val s = p.screen(f.now)
        p.byUser = true
        p.act(Action.Press(n, hold = false, byFinger = false), s, n, f.now)
        p.byUser = false
        return RunEvent.UserPressed(Look(s), n, f.now)
    }

    private fun find(step: Step, f: FakePhone): Int? {
        val l = Look(p.screen(f.now))
        val names = listOfNotNull(step.mark?.title, step.mark?.text, step.mark?.description, step.mark?.row?.name.takeIf { step.mark?.row?.whole == true })
        return l.screen.nodes.indices.firstOrNull { l.visible(it) && l.screen.nodes[it].clickable && (l.face(it).name in names || l.face(it).title in names) }
    }

    /** What lies over the page is closed first, whatever he was asked. */
    private fun closer(f: FakePhone): Int? {
        val l = Look(p.screen(f.now))
        val o = p.over?.takeIf { !it.isOver && it.since >= 0 && it.app == p.front?.id && it.page == p.front?.at } ?: return null
        return l.screen.nodes.indices.firstOrNull { l.visible(it) && l.screen.nodes[it].role != Role.TAB && l.face(it).name in o.closes }
    }

    private fun answer(q: Question, f: FakePhone): List<RunEvent> = when (q) {
        is Question.Which -> {
            val names = listOfNotNull(q.step.mark?.title, q.step.mark?.text, q.step.mark?.description, q.step.mark?.row?.name)
            val k = q.nodes.indexOfFirst { q.look.face(it).name in names || q.look.face(it).title in names }
            if (k >= 0) listOf(RunEvent.Chosen(k, f.now)) else stop(f)
        }

        is Question.Show -> (closer(f) ?: find(q.step, f))?.let { listOf(his(it, f)) } ?: stop(f)

        Question.Popup -> closer(f)?.let { listOf(his(it, f)) } ?: stop(f)

        is Question.DidItWork -> listOf(RunEvent.Answered(true, f.now))

        is Question.FieldInUse -> stop(f)

        is Question.SentToday, is Question.OtherPlace -> listOf(RunEvent.Answered(true, f.now))
    }
}

internal fun name(s: Step): String = s.mark?.let { m -> m.row?.name?.takeIf { m.row?.whole == true } ?: m.name ?: m.viewId } ?: s.values.appName ?: s.kind.name

/** A dialog in the middle of the page. */
internal fun ScreenBuilder.question(words: String, vararg buttons: String) = window(WindowKind.APP, box = Box(90, 800, 990, 1400)) {
    text(words, id = "message", box = Box(140, 860, 940, 980))
    buttons.forEachIndexed { k, b -> button(b, id = "choice_$k", box = Box(140 + k * 400, 1220, 520 + k * 400, 1350)) }
}

/** A notification that slides in at the top, like the one of a call. */
internal fun ScreenBuilder.slidesIn(words: String, vararg buttons: String) =
    window(WindowKind.SYSTEM, "com.android.systemui", box = Box(20, 70, 1060, 400)) {
        text(words, box = Box(60, 110, 900, 180))
        buttons.forEachIndexed { k, b -> button(b, box = Box(60 + k * 420, 260, 460 + k * 420, 380)) }
    }
