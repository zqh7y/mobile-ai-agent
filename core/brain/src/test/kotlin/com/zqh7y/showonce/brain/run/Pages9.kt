package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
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
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import java.time.LocalDate

/** An app that was made up for [FriendsRound9Test]. Each page says what its things do. [got] is the truth. */
internal abstract class Pages9 : World() {
    val got = ArrayList<String>()
    var page = ""

    /** The page on which the app was left. */
    var wasOn = "home"
    protected var now = 0L
    private val does = HashMap<Int, () -> Unit>()
    private val writes = HashMap<Int, (String) -> Unit>()
    private val keys = HashMap<String, Int>()
    private val later = ArrayList<Pair<Long, () -> Unit>>()

    /** A line at the bottom that goes away again. */
    var toast: String? = null

    protected abstract fun ScreenBuilder.draw()
    protected open fun back() {
        page = "home"
    }

    protected fun Int.on(key: String, press: () -> Unit) = also {
        does[it] = press
        keys[key] = it
    }

    protected fun Int.writes(key: String, write: (String) -> Unit) = also {
        writes[it] = write
        keys[key] = it
    }

    protected fun after(millis: Long, what: () -> Unit) {
        later += now + millis to what
    }

    protected fun says(what: String?) {
        toast = what ?: return
        after(4_000) { if (toast == what) toast = null }
    }

    override fun screen(now: Long): Screen {
        this.now = maxOf(now, this.now)
        while (true) later.remove(later.filter { it.first <= this.now }.minByOrNull { it.first }?.also { it.second() } ?: break)
        does.clear()
        writes.clear()
        keys.clear()
        if (page.isEmpty()) return screen("com.home") { icon("Pals") }
        return screen("com.pals", title = null) {
            draw()
            toast?.let { text(it, box = Box(100, 2050, 980, 2120)) }
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        screen(now)
        when (a) {
            is Action.Open -> page = wasOn
            is Action.Press -> does[node]?.invoke()
            is Action.Write -> writes[node]?.invoke(a.text)
            Action.Back -> if (page == "home") page = "" else back()
            else -> Unit
        }
    }

    fun has(key: String) = screen(now).let { key in keys }

    /** Whoever shows it, by the keys of the things. */
    inner class Hand {
        val raw = ArrayList<Raw>()
        private var at = 1_000L

        fun see(millis: Long = 1_200) {
            at += millis
            raw += RawScreen(at, screen(at))
        }

        fun open() {
            see()
            act(Action.Open("com.pals", atStart = false), screen(at), null, at)
            see()
        }

        fun tap(key: String) {
            at += 900
            val s = screen(at)
            val n = keys.getValue(key)
            raw += RawTouch(at, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            act(Action.Press(n, hold = false, byFinger = true), s, n, at)
            at += 100
            see(400)
            see()
        }

        fun type(key: String, text: String) {
            at += 900
            val s = screen(at)
            val n = keys.getValue(key)
            raw += RawTouch(at, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            raw += RawTouch(at + 300, TouchKind.OUTSIDE)
            at += 400
            raw += RawText(at, s.packageName, n, text)
            act(Action.Write(n, text), s, n, at)
            see()
        }

        fun leave() {
            at += 5_000
            raw += RawKey(at, Key.BACK)
            act(Action.Back, screen(at), null, at)
            see()
        }
    }

    fun shown(how: Hand.() -> Unit): Task {
        val raw = Hand().apply { open() }.apply(how).raw
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("pals"))
        val (s, g) = Groups.group(steps)
        return Task("p", "Pals", s, g, salt = "pals", hasRun = true)
    }
}

/** A picture goes to everybody who is ticked. */
internal class Picture9(
    private val all: List<String>,
    /** The rows say that they are rows. Otherwise each is one box with a tick, in nothing that can be scrolled by name. */
    private val isList: Boolean = true,
    private val button: (Int) -> String = { "Zubri" },
    /** What stands beside the button. */
    private val beside: (List<String>) -> String? = { null },
) : Pages9() {
    val ticked = LinkedHashSet<String>()

    /** What the app says afterwards. */
    var tells: (List<String>) -> String? = { "Zubrit" }
    private var from = 0

    override fun ScreenBuilder.draw() {
        if (page == "home") {
            text("Album", box = Box(40, 110, 500, 190))
            node(Node(role = Role.IMAGE, description = "Beach", box = Box(0, 230, 1080, 1700)))
            icon("Pass on", box = Box(460, 1880, 620, 2040)).on("pass") { page = "who" }
            icon("Turn", box = Box(700, 1880, 860, 2040)).on("turn") {}
            return
        }
        text("Who gets it", box = Box(160, 90, 760, 150))
        val rows: ScreenBuilder.() -> Unit = {
            for ((k, n) in all.drop(from).take(FIT).withIndex()) {
                val b = Box(0, 240 + k * 180, 1080, 410 + k * 180)
                val press = { if (!ticked.remove(n)) ticked += n }
                if (isList) {
                    row(box = b) {
                        text(n, box = Box(190, b.top + 50, 700, b.top + 110))
                        node(Node(role = Role.CHECKBOX, checkable = true, checked = n in ticked, box = Box(940, b.top + 40, 1040, b.top + 130)))
                    }.on(n, press)
                } else {
                    node(Node(role = Role.CHECKBOX, text = n, checkable = true, checked = n in ticked, clickable = true, box = b)).on(n, press)
                }
            }
        }
        if (isList) list(box = Box(0, 230, 1080, 2060), inside = rows) else group(box = Box(0, 230, 1080, 2060), inside = rows)
        if (ticked.isEmpty()) return
        beside(ticked.toList())?.let { text(it, box = Box(40, 2200, 680, 2340)) }
        button(button(ticked.size), box = Box(700, 2200, 1050, 2340)).on("go") {
            got += ticked
            val whom = ticked.toList()
            ticked.clear()
            page = "home"
            after(400) { says(tells(whom)) }
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        super.act(a, on, node, now)
        if (a is Action.Scroll) from = (from + if (a.forward) FIT - 1 else 1 - FIT).coerceIn(0, maxOf(0, all.size - FIT))
    }

    fun shows(vararg who: String): Task = shown {
        tap("pass")
        who.forEach { tap(it) }
        tap("go")
    }

    private companion object {
        const val FIT = 10
    }
}

/** Cards of friends. Each has a button that leads to a page where something can be written to him, and one that does something at once. */
internal class Cards9(
    private val all: List<String>,
    /** Without rows, as in a browser. */
    private val isLoose: Boolean = false,
) : Pages9() {
    /** The word beside a name. */
    val words = HashMap<String, String>()

    /** What the row says below the name, and the page at its top. */
    val lines = HashMap<String, String>()
    var account: String? = null
    private var who = ""
    private var typed = ""

    /** A line about each message. */
    var tells: (String) -> String? = { null }

    private fun say(what: String) {
        got += what
        after(400) { says(tells(what)) }
    }

    override fun ScreenBuilder.draw() {
        if (page == "home") {
            text("Circle", box = Box(40, 90, 440, 160))
            account?.let { button(it, box = Box(460, 80, 740, 200)).on("account") {} }
            val cards: ScreenBuilder.() -> Unit = {
                for ((k, n) in all.withIndex()) {
                    val b = Box(0, 240 + k * 200, 1080, 430 + k * 200)
                    val inside: ScreenBuilder.() -> Unit = {
                        text(n, box = Box(190, b.top + 30, 600, b.top + 90))
                        words[n]?.let { text(it, box = Box(620, b.top + 35, 780, b.top + 85)) }
                        lines[n]?.let { text(it, box = Box(190, b.top + 100, 600, b.top + 150)) }
                    }
                    val open = {
                        page = "one"
                        who = n
                        typed = ""
                    }
                    if (isLoose) group(box = b, inside = inside) else row(box = b, inside = inside).on(n, open)
                    if (isLoose) button("Write $n", box = Box(800, b.top + 30, 1060, b.top + 150)).on(n, open)
                }
            }
            if (isLoose) group(box = Box(0, 230, 1080, 2060), inside = cards) else list(box = Box(0, 230, 1080, 2060), inside = cards)
            return
        }
        icon("Back", box = Box(10, 90, 130, 200)).on("back") { page = "home" }
        if (page == "look") {
            text("Search", box = Box(160, 90, 760, 150))
            field(hint = "Search", text = "od", box = Box(40, 230, 1040, 350))
            list(box = Box(0, 360, 1080, 1500)) { row(box = Box(0, 370, 1080, 520)) { text("Odile", box = Box(190, 390, 700, 450)) } }
            return
        }
        text(who, box = Box(160, 90, 760, 150))
        lines[who]?.let { text(it, box = Box(160, 155, 760, 205)) }
        field(hint = "Say something", text = typed, box = Box(40, 2200, 820, 2340)).writes("field") { typed = it }
        button("Send", enabled = typed.isNotEmpty(), box = Box(850, 2200, 1050, 2340)).on("go") {
            say("$who: $typed")
            typed = ""
            page = "home"
        }
    }

    fun shows(text: String, vararg who: String): Task = shown {
        who.forEach {
            tap(it)
            type("field", text)
            tap("go")
        }
    }
}

/** One button at each name, and nothing opens. */
internal class Zings9(private val all: List<String>) : Pages9() {
    /** For them the press does nothing. */
    var deaf = emptySet<String>()

    /** "Zing" stands there for some, or a sign without words. */
    val signs = HashMap<String, String>()

    /** What stands below a name, as in a list of chats. */
    val lines = HashMap<String, String>()
    var title = "Friends"
    var isLocked = false
    private val done = HashSet<String>()

    override fun ScreenBuilder.draw() {
        if (isLocked) {
            text("Pals", box = Box(300, 500, 700, 580))
            button("Open it", box = Box(240, 1500, 840, 1640)).on("unlock") { isLocked = false }
            return
        }
        text(title, box = Box(40, 90, 640, 160))
        list(box = Box(0, 230, 1080, 2060)) {
            for ((k, n) in all.withIndex()) {
                val b = Box(0, 240 + k * 200, 1080, 430 + k * 200)
                row(box = b, clickable = false) {
                    text(n, box = Box(190, b.top + 30, 600, b.top + 90))
                    if (n in done) lines[n]?.let { text(it, box = Box(190, b.top + 100, 640, b.top + 150)) }
                    if (n in done) signs[n]?.let { node(Node(role = Role.IMAGE, description = it, box = Box(100, b.top + 40, 160, b.top + 100))) }
                    button(if (n in done) "Zinged" else "Zing", box = Box(760, b.top + 30, 1050, b.top + 150)).on(n) {
                        if (n in deaf) return@on
                        got += n
                        done += n
                    }
                }
            }
        }
    }

    fun shows(vararg who: String): Task = shown { who.forEach { tap(it) } }
}
