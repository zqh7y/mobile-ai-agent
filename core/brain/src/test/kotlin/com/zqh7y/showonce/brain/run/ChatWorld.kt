package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import java.time.LocalDate

/** A small chat app with a list of people. It writes down who got which message. That list is the truth. */
class ChatWorld(var people: List<String>) : World() {
    /** Who really got what, in order. */
    val got = ArrayList<Pair<String, String>>()

    /** Where Send was pressed although nothing was written. In a chat that does nothing, but "Order" would order again. */
    val again = ArrayList<String>()

    /** The app needs this long to start, and every page this long to appear. */
    var startMillis = 300L
    var pageMillis = 100L

    /** A window that comes up when this chat is opened. */
    var popupIn: String? = null
    private var popupOpen = false

    /** The first press on Send is lost, like on a slow phone. */
    var loseSend = false

    /** Opening this row shows another person's chat, because the list moved at the last moment. */
    var mixUp: Pair<String, String>? = null
    var drafts = HashMap<String, String>()

    private var app = "com.home"
    private var chat: String? = null
    private var page = 0
    private var readyAt = 0L
    private val perPage = 8

    override fun screen(now: Long): Screen = when {
        app != "com.chat" -> screen("com.home") {
            icon("Chat")
            icon("Clock")
        }

        now < readyAt -> screen("com.chat", title = "Chat") { node(com.zqh7y.showonce.model.Node(role = com.zqh7y.showonce.model.Role.PROGRESS, box = Box(500, 1100, 580, 1180))) }

        chat != null -> chatPage(checkNotNull(chat))

        else -> listPage()
    }

    private fun listPage() = screen("com.chat", title = "Chat") {
        text("Chats", id = "toolbar_title")
        icon("Search", id = "search")
        list(id = "chat_list", rows = people.size, box = Box(0, 320, 1080, 2300)) {
            for (p in people.drop(page * perPage).take(perPage)) {
                row(id = "chat_row") {
                    text(p, id = "chat_name")
                    text("Hi there", id = "last_message")
                }
            }
        }
    }

    private fun chatPage(name: String) = screen("com.chat", title = "Chat") {
        text(name, id = "contact_name", box = Box(180, 90, 700, 160))
        text("online", id = "status", box = Box(180, 165, 700, 215))
        list(id = "messages", box = Box(0, 320, 1080, 2100)) {
            for ((_, t) in got.filter { it.first == name }.takeLast(5)) row(id = "bubble", clickable = false) { text(t, id = "body") }
        }
        field(hint = "Message", id = "entry", text = drafts[name], box = Box(40, 2180, 900, 2300))
        icon("Send", id = "send", box = Box(920, 2180, 1040, 2300))
        if (popupOpen) {
            window(title = "Rate us", box = Box(90, 700, 990, 1500)) {
                text("Do you like this app?")
                button("Rate now", id = "rate")
                button("Later", id = "later")
            }
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        when (a) {
            is Action.Open -> {
                note("open ${a.packageName}")
                if (app != a.packageName || a.atStart) {
                    chat = null
                    page = 0
                    readyAt = now + startMillis
                }
                app = a.packageName
            }

            Action.Home -> app = "com.home"

            Action.Back -> {
                note("back")
                when {
                    popupOpen -> popupOpen = false

                    chat != null -> {
                        chat = null
                        readyAt = now + pageMillis
                    }

                    else -> app = "com.home"
                }
            }

            is Action.Scroll -> page = (page + if (a.forward) 1 else -1).coerceIn(0, (people.size - 1).coerceAtLeast(0) / perPage)

            is Action.Write -> {
                note("write '${a.text}' to $chat")
                chat?.let { drafts[it] = a.text }
            }

            is Action.Press -> press(on, checkNotNull(node), now)

            else -> Unit
        }
    }

    private fun press(on: Screen, node: Int, now: Long) {
        val look = Look(on)
        val name = look.face(look.pressable(node) ?: node).name
        note("press $name")
        when {
            popupOpen -> if (name == "Later" || name == "Rate now") popupOpen = false

            chat != null -> if (on.nodes[node].viewId == "com.chat:id/send") send()

            else -> {
                val row = look.rowOf(node)?.second ?: return
                val person = on.nodes[look.rowName(row) ?: return].text ?: return
                chat = mixUp?.takeIf { it.first == person }?.second?.also { mixUp = null } ?: person
                popupOpen = popupIn == chat
                if (popupOpen) popupIn = null
                readyAt = now + pageMillis
            }
        }
    }

    private fun send() {
        val c = chat ?: return
        if (loseSend) {
            loseSend = false
            return
        }
        val text = drafts[c].orEmpty()
        if (text.isBlank()) {
            again += c
            return
        }
        got += c to text
        drafts.remove(c)
        // Whoever got the last message is on top, like in every chat app.
        people = listOf(c) + (people - c)
    }

    companion object {
        /** Shows the task by hand: open the app, then for every person open the chat, write, send, back. */
        fun show(people: List<String>, to: List<String>, text: String = "keep the streak"): Task {
            val w = ChatWorld(people).apply {
                startMillis = 0
                pageMillis = 0
            }
            val raw = ArrayList<Raw>()
            var now = 1_000L
            fun see() {
                now += 300
                raw += RawScreen(now, w.screen(now))
            }
            fun find(name: String): Int? {
                val s = w.screen(now)
                val look = Look(s)
                return s.nodes.indices.firstOrNull { look.visible(it) && (s.nodes[it].clickable || s.nodes[it].editable) && look.face(it).name?.startsWith(name) == true }
            }
            fun tap(name: String) {
                now += 900
                while (find(name) == null) {
                    raw += RawTouch(now, TouchKind.MOVE, 500, 1_800, 500, 600, 250)
                    w.act(Action.Scroll(0, forward = true), w.screen(now), null, now)
                    see()
                    now += 900
                }
                val s = w.screen(now)
                val n = checkNotNull(find(name))
                raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
                w.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
                see()
            }
            see()
            w.act(Action.Open("com.chat", atStart = false), w.screen(now), null, now)
            see()
            for ((k, p) in to.withIndex()) {
                tap(p)
                tap("Message")
                val s = w.screen(now)
                val field = s.nodes.indexOfFirst { it.editable }
                raw += RawTouch(now + 200, TouchKind.OUTSIDE)
                raw += RawText(now + 400, "com.chat", field, text)
                now += 400
                w.act(Action.Write(field, text), s, field, now)
                see()
                tap("Send")
                if (k < to.lastIndex) {
                    now += 600
                    raw += RawKey(now, Key.BACK)
                    w.act(Action.Back, w.screen(now), null, now)
                    see()
                }
            }
            val salt = "streaks"
            val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash(salt))
            val (s, g) = Groups.group(steps)
            return Task("t", "Streaks", s, g, salt = salt, hasRun = true)
        }
    }
}
