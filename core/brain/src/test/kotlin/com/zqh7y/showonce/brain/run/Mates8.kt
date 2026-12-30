package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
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

/** How the pages of [Mates8] are built. */
internal class Form8(
    /** In a browser, that has the address above the page. The field moves up with the keyboard, and nothing has an id. */
    val address: String? = null,

    /** The words of a row lie beside the part that takes the press. */
    val isBeside: Boolean = false,

    /** Every friend is looked up by name. */
    val searches: Boolean = false,

    /** The app draws everything itself. What was found is a picture in no list, and every word is only read aloud. */
    val isDrawn: Boolean = false,

    /** "Send" is only there while something is written. Else it is a microphone. */
    val hasMic: Boolean = false,
)

/** A messenger that was made up for [FriendsRound8Test]. [got] is the truth. */
internal class Mates8(private val mates: List<String>, private val form: Form8) : World() {
    class Line(val what: String, val isMine: Boolean, val at: String, val isToday: Boolean, var state: String? = null, var more: String? = null)

    val got = ArrayList<Pair<String, String>>()
    val lines = mates.associateWith { ArrayList<Line>() }.toMutableMap()

    /** Only somebody else is found under this name, among all the people of the app. */
    var stranger: String? = null

    /** What the app writes at a message to this one after a moment, and later on. */
    var says: (String, Long) -> String? = { _, _ -> "Sent" }

    /** The message to him never shows up. */
    var lost: String? = null

    /** A line at the top of every page. */
    var bar: String? = null

    /** What stands below the name, in the same piece of text. */
    var state: String? = null

    /** A line above the messages. WHO in it is the one whose chat it is. */
    var inChat: String? = null

    private var isOpen = false
    private var who: String? = null
    private var isSearching = false
    private var query = ""
    private var draft = ""
    private var hasTray = false
    private val sentAt = HashMap<Line, Long>()

    private fun up() = if (form.address != null && who != null && draft.isNotEmpty()) 700 else 0

    private fun ScreenBuilder.rows(names: List<String>, top: Int) {
        for ((k, n) in names.withIndex()) {
            val box = Box(0, top + k * 180, 1080, top + 170 + k * 180)
            val words: ScreenBuilder.() -> Unit = {
                text(n, box = Box(170, box.top + 20, 700, box.top + 80))
                text(lines[n]?.lastOrNull()?.what ?: "@${n.lowercase()}_77", box = Box(170, box.top + 90, 900, box.top + 150))
            }
            if (form.isBeside) {
                node(Node(role = Role.GROUP, clickable = true, box = box, row = k))
                group(box = Box(10, box.top + 6, 1070, box.bottom - 6), inside = words)
            } else {
                row(box = box, inside = words)
            }
        }
    }

    private fun ScreenBuilder.page() {
        bar?.let { text(it, box = Box(0, 240, 1080, 300)) }
        val w = who
        if (w != null) return chat(w)
        if (!isSearching) {
            text("Mates", box = Box(40, 110, 500, 190))
            icon("Look up", box = Box(920, 100, 1040, 220))
            list(box = Box(0, 320, 1080, 2300)) { rows(mates, 320) }
            return
        }
        icon("Go back", box = Box(10, 100, 130, 220))
        field(hint = "Name", text = query.ifEmpty { null }, box = Box(140, 100, 1040, 220))
        text("Names, numbers, groups", box = Box(40, 235, 700, 285))
        text("At least two letters", box = Box(40, 285, 700, 325))
        val hits = mates.filter { it.startsWith(query) }
        val isStrange = query == stranger
        val heading = if (isStrange) "All people here" else "Your mates"
        if (form.isDrawn && query.isNotEmpty()) {
            node(Node(role = Role.IMAGE, description = heading, box = Box(40, 330, 700, 390)))
            for ((k, n) in hits.withIndex()) {
                val more = if (isStrange) "@${n.lowercase()}_77" else lines.getValue(n).last().what
                node(Node(role = Role.IMAGE, description = "$n\n$more", clickable = true, box = Box(0, 420 + k * 180, 1080, 590 + k * 180)))
            }
            return
        }
        text(heading, box = Box(40, 330, 700, 390))
        list(box = Box(0, 420, 1080, 2300)) { rows(hits, 420) }
    }

    private fun ScreenBuilder.chat(w: String) {
        icon("Go back", box = Box(10, 100, 130, 220))
        text(listOfNotNull(w, state).joinToString("\n"), box = Box(170, 110, 800, 170))
        if (isStranger()) text("You don't know each other yet", box = Box(170, 180, 900, 230))
        inChat?.let { text(it.replace("WHO", w), box = Box(200, 320, 900, 380)) }
        list(box = Box(0, 400, 1080, 1950 - up())) {
            var y = 420
            val all = if (isStranger()) emptyList() else lines.getValue(w)
            for ((k, l) in all.withIndex()) {
                if (l.isToday && all.getOrNull(k - 1)?.isToday != true) {
                    row(clickable = false, box = Box(400, y, 680, y + 50)) { text("Today", box = Box(400, y, 680, y + 50)) }
                    y += 60
                }
                row(clickable = false, box = Box(0, y, 1080, y + 130)) {
                    val left = if (l.isMine) 560 else 20
                    if (l.what.startsWith("[")) {
                        node(Node(role = Role.IMAGE, description = l.what.trim('[', ']'), box = Box(left, y, left + 260, y + 80)))
                    } else {
                        text(l.what, box = Box(left, y, left + 480, y + 60))
                    }
                    text(listOfNotNull(l.at, l.state).joinToString(" "), box = Box(left, y + 85, left + 480, y + 125))
                }
                y += 140
            }
        }
        icon("Stickers", box = Box(20, 2000 - up(), 140, 2120 - up()))
        field(hint = "Write", text = draft.ifEmpty { null }, box = Box(160, 2000 - up(), 880, 2120 - up()))
        icon(if (form.hasMic && draft.isEmpty()) "Microphone" else "Send", box = Box(920, 2000 - up(), 1040, 2120 - up()))
        if (hasTray) {
            icon("Whale", box = Box(40, 2150, 240, 2350))
            icon("Kite", box = Box(260, 2150, 460, 2350))
        }
    }

    private fun isStranger() = who != null && who == stranger && isFromSearch
    private var isFromSearch = false

    override fun screen(now: Long): Screen {
        for ((l, at) in sentAt) l.state = says(lines.entries.first { l in it.value }.key, now - at)
        if (!isOpen) return screen("com.home") { icon("Mates") }
        val a = form.address ?: return screen("com.mates", title = "Mates") { page() }
        return screen("com.browser", title = null) {
            field(hint = a, text = "mates.example", box = Box(120, 5, 900, 85))
            group(role = Role.WEB, box = Box(0, 90, 1080, 2400)) { page() }
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        when (a) {
            is Action.Open -> isOpen = true
            Action.Back -> back()
            is Action.Write -> if (who != null) draft = a.text else query = a.text
            is Action.Press -> press(on, checkNotNull(node), now)
            else -> Unit
        }
    }

    private fun back() {
        when {
            hasTray -> hasTray = false
            who != null -> who = null
            isSearching -> isSearching = false
            else -> isOpen = false
        }
        draft = ""
        query = ""
        if (who == null) isSearching = false
    }

    private fun press(on: Screen, node: Int, now: Long) {
        val name = Look(on).face(node).name
        when {
            name == "Look up" -> isSearching = true

            name == "Go back" -> back()

            name == "Stickers" -> hasTray = true

            name == "Whale" -> {
                hasTray = false
                send("[Whale]", now)
            }

            name == "Send" -> if (draft.isNotEmpty()) send(draft, now).also { draft = "" }

            who == null -> {
                val box = on.nodes[node].box
                who = on.nodes.filter { it.box.centerY in box.top..box.bottom && !it.editable }
                    .firstNotNullOfOrNull { n -> (n.text ?: n.description)?.lines()?.first()?.takeIf { it in mates } } ?: return
                isFromSearch = isSearching
                draft = ""
            }
        }
    }

    private fun send(what: String, now: Long) {
        val w = checkNotNull(who)
        got += (if (isStranger()) "stranger" else w) to what
        if (isStranger() || w == lost) return
        Line(what, isMine = true, at = "9:05", isToday = true).also {
            lines.getValue(w) += it
            sentAt[it] = now
        }
    }

    companion object {
        /** Yesterday he did the same, and everybody answered. */
        fun Mates8.yesterday(vararg what: String) = apply {
            for ((k, all) in lines.values.withIndex()) {
                what.forEach { all += Line(it, isMine = true, at = "9:0$k", isToday = false, state = "Sent") }
                all += Line(listOf("nice one", "same to you", "see you")[k % 3], isMine = false, at = "1$k:12", isToday = false)
            }
        }

        /** Shows it by hand: every friend gets [what]. "[Whale]" is a sticker. */
        fun show(mates: List<String>, form: Form8, vararg what: String): Task {
            val w = Mates8(mates, form).yesterday(*what)
            val raw = ArrayList<Raw>()
            var now = 1_000L
            fun see() {
                now += 1_200
                raw += RawScreen(now, w.screen(now))
            }

            fun tap(isIt: (Screen, Int) -> Boolean) {
                now += 900
                val s = w.screen(now)
                val n = s.nodes.indices.last { isIt(s, it) }
                raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
                w.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
                now += 100
                see()
            }

            fun tap(name: String) = tap { s, i -> s.nodes[i].clickable && s.nodes[i].description == name }
            fun write(text: String) {
                now += 900
                val s = w.screen(now)
                val n = s.nodes.indexOfLast { it.editable }
                raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
                raw += RawTouch(now + 300, TouchKind.OUTSIDE)
                now += 400
                raw += RawText(now, s.packageName, n, text)
                w.act(Action.Write(n, text), s, n, now)
                see()
            }
            see()
            w.act(Action.Open("com.mates", atStart = false), w.screen(now), null, now)
            see()
            for (m in mates) {
                if (form.searches) {
                    tap("Look up")
                    write(m)
                }
                tap { s, i ->
                    s.nodes[i].clickable &&
                        s.nodes.any { t -> (t.text ?: t.description)?.lines()?.first() == m && !t.editable && s.nodes[i].box.let { b -> t.box.centerY in b.top..b.bottom } }
                }
                for (t in what) {
                    if (t.startsWith("[")) {
                        tap("Stickers")
                        tap(t.trim('[', ']'))
                    } else {
                        write(t)
                        tap("Send")
                    }
                }
                now += 700
                raw += RawKey(now, Key.BACK)
                w.act(Action.Back, w.screen(now), null, now)
                see()
            }
            val salt = "mates"
            val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash(salt))
            val (s, g) = Groups.group(steps)
            return Task("m", "Mates", s, g, salt = salt, hasRun = true)
        }
    }
}
