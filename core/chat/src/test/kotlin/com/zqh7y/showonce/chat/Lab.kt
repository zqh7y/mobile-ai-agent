package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunMachine
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import java.time.LocalDate

/**
 * A made-up phone with a few small apps. What the user shows here becomes steps the real way, and what a run does really
 * happens here. So a test can ask the only question that counts: who got which message?
 */
class Lab(var people: List<String> = listOf("Anna", "Ben", "Dana", "Mia", "Noa", "Oleg", "Pavel", "Rita", "Sasha", "Tom")) {
    /** Who really got what, in order. */
    val got = ArrayList<Pair<String, String>>()
    var online = false
    var alarm = false
    var mails = listOf("Sale today", "Meeting notes", "Old bill")

    /** The user leaves a chat with the arrow that the app draws, and not with the gesture of the phone. */
    var arrow = false

    /** What stands on the page of the game, over its button. */
    var gameSays = "You have 40 coins"
    var goesOn = 0

    /** Isn't installed any more. */
    var gone: String? = null

    /** The taxi app has no button to go online today. */
    var noShift = false

    /** What the user does when a run needs him. */
    enum class Help {
        /** Presses Stop. */
        STOPS,

        /** Does his part. */
        HELPS,

        /** Isn't there, until the app gives up. */
        AWAY,
    }

    var help = Help.STOPS

    private var app = HOME
    private var chat: String? = null
    private var mail: String? = null
    private val drafts = HashMap<String, String>()
    private var page = 0
    private var now = 1_000L

    /** Whatever is opened next begins on its first page. */
    fun closeAll() {
        chat = null
        mail = null
        app = HOME
    }

    private fun screen(): Screen = when (app) {
        "com.chat" -> chat?.let(::chatPage) ?: listPage()

        "com.taxi" -> screen("com.taxi", title = "Shift") {
            text("Good morning")
            if (!noShift) button(if (online) "Go offline" else "Go online", id = "go")
            button("Pay fees", id = "pay")
        }

        "com.clock" -> screen("com.clock", title = "Alarms") {
            text("Alarms", id = "title")
            switchRow("Early alarm", alarm, id = "alarm")
        }

        "com.mail" -> mail?.let { m ->
            screen("com.mail", title = "Mail") {
                text(m, id = "subject")
                text("Dear reader, this is a longer text about the thing above.", id = "body")
                button("Delete", id = "delete")
            }
        } ?: screen("com.mail", title = "Inbox") {
            text("Inbox", id = "title")
            list(id = "mails") { for (m in mails) row(id = "mail") { text(m, id = "subject_line") } }
        }

        "com.game" -> screen("com.game", title = "Next round") {
            text(gameSays, id = "says")
            button("Continue", id = "go_on")
        }

        else -> screen(HOME) { for (a in apps) icon(a) }
    }

    private fun listPage() = screen("com.chat", title = "Chat") {
        text("Chats", id = "toolbar_title")
        icon("Search", id = "search")
        list(id = "chat_list", rows = people.size, box = Box(0, 320, 1080, 2300)) {
            for (p in people.drop(page * PER_PAGE).take(PER_PAGE)) {
                row(id = "chat_row") {
                    text(p, id = "chat_name")
                    text("Hi there", id = "last_message")
                }
            }
        }
    }

    private fun chatPage(name: String) = screen("com.chat", title = "Chat") {
        icon("Back", id = "up", box = Box(20, 80, 140, 200))
        text(name, id = "contact_name", box = Box(180, 90, 700, 160))
        text("online", id = "status", box = Box(180, 165, 700, 215))
        list(id = "messages", box = Box(0, 320, 1080, 2100)) {
            for ((_, t) in got.filter { it.first == name }.takeLast(5)) row(id = "bubble", clickable = false) { text(t, id = "body") }
        }
        field(hint = "Message", id = "entry", text = drafts[name], box = Box(40, 2180, 900, 2300))
        icon("Send", id = "send", box = Box(920, 2180, 1040, 2300))
    }

    private fun act(a: Action, node: Int?) {
        val on = screen()
        when (a) {
            is Action.Open -> open(a.packageName, a.atStart)

            Action.Home -> app = HOME

            Action.Back -> when {
                app == "com.chat" && chat != null -> chat = null
                app == "com.mail" && mail != null -> mail = null
                else -> app = HOME
            }

            is Action.Scroll -> page = (page + if (a.forward) 1 else -1).coerceIn(0, (people.size - 1).coerceAtLeast(0) / PER_PAGE)

            is Action.Write -> chat?.let { drafts[it] = a.text }

            is Action.Press -> press(on, checkNotNull(node))

            else -> Unit
        }
    }

    private fun open(packageName: String, atStart: Boolean) {
        if (atStart) {
            chat = null
            mail = null
            page = 0
        }
        app = packageName
    }

    private fun press(on: Screen, node: Int) {
        val look = Look(on)
        val name = look.face(look.pressable(node) ?: node).name
        val row = look.rowOf(node)?.second?.let { look.rowName(it) }?.let { on.nodes[it].text }
        when {
            app == HOME -> open("com." + checkNotNull(name).lowercase(), atStart = false)

            app == "com.taxi" && name in setOf("Go online", "Go offline") -> online = !online

            app == "com.game" && name == "Continue" -> goesOn++

            app == "com.clock" -> alarm = !alarm

            app == "com.mail" && mail == null -> mail = row

            app == "com.mail" && name == "Delete" -> {
                mails = mails - checkNotNull(mail)
                mail = null
            }

            app == "com.chat" && chat == null -> chat = row

            app == "com.chat" && on.nodes[node].viewId == "com.chat:id/up" -> chat = null

            app == "com.chat" && on.nodes[node].viewId == "com.chat:id/send" -> send()
        }
    }

    private fun send() {
        val c = chat ?: return
        val text = drafts.remove(c).orEmpty()
        if (text.isBlank()) return
        got += c to text
        // Whoever got the last message is on top, like in every chat app.
        people = listOf(c) + (people - c)
    }

    // ---- The user shows something -----------------------------------------------------------------------------------

    inner class User {
        internal val raw = ArrayList<Raw>()

        internal fun see() {
            now += 300
            raw += RawScreen(now, screen())
        }

        private fun find(name: String): Int? {
            val s = screen()
            val look = Look(s)
            return s.nodes.indices.firstOrNull { look.visible(it) && (s.nodes[it].clickable || s.nodes[it].editable) && look.face(it).name?.startsWith(name) == true }
        }

        val isHome: Boolean get() = app == HOME
        val isInChat: Boolean get() = app == "com.chat" && chat != null
        val isInChats: Boolean get() = app == "com.chat" && chat == null

        /** What can be pressed on this page. */
        fun here(): List<String> {
            val s = screen()
            val look = Look(s)
            return s.nodes.indices.filter { look.visible(it) && s.nodes[it].clickable && !s.nodes[it].editable }.mapNotNull { look.face(it).name }
        }

        fun open(name: String) {
            now += 900
            // The watcher tells about the way home before anybody sees where it led to.
            if (app != HOME) raw += RawKey(now, Key.HOME)
            act(Action.Home, null)
            see()
            now += 600
            open("com." + name.lowercase(), atStart = true)
            see()
        }

        fun tap(name: String) {
            now += 900
            var tries = 0
            while (find(name) == null) {
                check(++tries < 8) { "$name isn't there" }
                // Down to the end, and then up again.
                val down = tries < 4
                raw += if (down) RawTouch(now, TouchKind.MOVE, 500, 1_800, 500, 600, 250) else RawTouch(now, TouchKind.MOVE, 500, 600, 500, 1_800, 250)
                act(Action.Scroll(0, forward = down), null)
                see()
                now += 900
            }
            val s = screen()
            val n = checkNotNull(find(name))
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            act(Action.Press(n, hold = false, byFinger = true), n)
            see()
        }

        fun type(text: String) {
            tap("Message")
            val field = screen().nodes.indexOfFirst { it.editable }
            raw += RawTouch(now + 200, TouchKind.OUTSIDE)
            raw += RawText(now + 400, "com.chat", field, text)
            now += 400
            act(Action.Write(field, text), field)
            see()
        }

        fun send(text: String) {
            type(text)
            tap("Send")
        }

        fun back() {
            if (arrow && isInChat) return tap("Back")
            now += 600
            raw += RawKey(now, Key.BACK)
            act(Action.Back, null)
            see()
        }
    }

    /** @param fromHome false: the user begins on the page that is open. */
    fun show(salt: String = SALT, fromHome: Boolean = true, end: ShowEnd = ShowEnd.DONE, what: User.() -> Unit): Shown {
        if (fromHome) app = HOME
        val user = User()
        user.see()
        user.what()
        val context = ShowContext("com.zqh7y.showonce", setOf(HOME), LocalDate.of(2026, 12, 25), appName = ::nameOf, inMiddle = !fromHome)
        val steps = StepMaker.makeSteps(user.raw, context, WordHash(salt))
        return Shown(if (end == ShowEnd.CANCELLED) emptyList() else steps, end)
    }

    // ---- The app runs something -------------------------------------------------------------------------------------

    /** What the machine did in the last run, in order. */
    val done = ArrayList<Action>()

    /** What the machine asked in the last run. */
    val asked = ArrayList<RunEffect>()

    /** What the machine learned in the last run. */
    var learned: Task? = null

    /** What the service wrote down last in the last run. When the phone dies, this is all that is left of it. */
    var far: SoFar? = null
        private set

    /** So many moments the last run had. */
    var moments = 0
        private set

    /** @param stopBefore something ends the run right before this step is done, usually the user with Stop. */
    fun run(
        request: RunRequest,
        problem: StartProblem? = null,
        reason: StopReason = StopReason.USER,
        stopBefore: (Step) -> Boolean = { false },
    ): RunResult = checkNotNull(run(request, Int.MAX_VALUE, problem, reason, stopBefore))

    /**
     * The same, but after so many moments the phone dies: before everything the machine wants to be done, between the note
     * and the step it is about, or right after a step.
     * @return null when it died before the run was over.
     */
    fun run(
        request: RunRequest,
        most: Int,
        problem: StartProblem? = null,
        reason: StopReason = StopReason.USER,
        stopBefore: (Step) -> Boolean = { false },
    ): RunResult? {
        done.clear()
        asked.clear()
        learned = null
        far = null
        moments = 0
        val machine = RunMachine()
        val queue = ArrayDeque<RunEffect>()
        var look: RunEffect.LookIn? = null

        fun dies() = moments++ >= most
        fun send(e: RunEvent) {
            for (x in machine.on(e)) if (x is RunEffect.LookIn) look = x else queue += x
            // The user pressed it himself.
            if (machine.outCount > (far?.sent ?: request.sent).size) far = machine.soFar(now, now = false)
        }
        send(RunEvent.Start(request.task, now, from = request.from, until = request.until, sent = request.sent))
        repeat(20_000) {
            if (dies()) return null
            val e = queue.removeFirstOrNull() ?: look?.also { look = null } ?: error("nothing to do any more in ${machine.state}")
            if (e is RunEffect.Act && e.step?.let(stopBefore) == true) {
                queue.clear()
                look = null
                send(RunEvent.Stop(now, reason))
                return@repeat
            }
            when (e) {
                is RunEffect.CheckStart -> send(RunEvent.Checked(problem ?: if (request.task.steps.any { it.values.appPackage == gone && gone != null }) StartProblem.NOT_INSTALLED else null))

                is RunEffect.AskTexts -> {
                    // The machine asks for all of them. Whoever goes on in the middle doesn't type the ones before that again.
                    val done = request.task.flat.filterNot { it.step.sometimes }.take(request.until).drop(request.from).map { it.step.id }
                    // What the user types himself he sees when it is his turn.
                    val missing = e.steps.filter { it.step.doer == Doer.APP }.map { it.step.id }.filter { it in done && request.texts[it].isNullOrEmpty() }
                    check(missing.isEmpty()) { "the run began without the texts $missing" }
                    send(RunEvent.Texts(request.texts))
                }

                is RunEffect.Count -> {
                    now += 1_000
                    send(RunEvent.Tick)
                }

                is RunEffect.LookIn -> {
                    now += e.millis + 15
                    send(RunEvent.Looked(Look(screen()), now))
                }

                is RunEffect.Act -> {
                    now += e.ring + 20
                    done += e.action
                    if (e.step?.once == true) far = machine.soFar(now, now = true)
                    if (dies()) return null
                    act(e.action, (e.action as? Action.Press)?.node ?: (e.action as? Action.Write)?.node)
                    if (dies()) return null
                    send(RunEvent.Acted(Outcome.DONE, now))
                }

                is RunEffect.Ask, is RunEffect.YourTurn -> {
                    asked += e
                    when (help) {
                        Help.STOPS -> send(RunEvent.Stop(now))
                        Help.HELPS -> send((e as? RunEffect.YourTurn)?.let(::myTurn) ?: RunEvent.Stop(now))
                        Help.AWAY -> Unit
                    }
                }

                is RunEffect.Save -> learned = e.task

                is RunEffect.Finish -> return e.result

                is RunEffect.Progress, RunEffect.StillLoading, RunEffect.MissedIt, RunEffect.Paused, RunEffect.GoesOn -> Unit
            }
        }
        error("the run never ends")
    }

    /** The user does it himself, on the button with the ring. */
    private fun myTurn(e: RunEffect.YourTurn): RunEvent? {
        val node = e.node ?: return null
        val before = Look(screen())
        now += 2_000
        if (e.step.kind == StepKind.TYPE) {
            act(Action.Write(node, e.step.values.text ?: "by hand"), node)
            return RunEvent.GoOn(now)
        }
        press(before.screen, node)
        return RunEvent.UserPressed(before, node, now)
    }

    /** Another phone that looks the same, where nobody got anything yet. */
    fun twin(): Lab = Lab(people).also {
        it.online = online
        it.alarm = alarm
        it.mails = mails
        it.gone = gone
        it.noShift = noShift
        it.gameSays = gameSays
        it.help = help
    }

    /** The same, with the pages open that are open here, and with everything in the chats that stands there by now. */
    fun copy(): Lab = twin().also {
        it.got += got
        it.app = app
        it.chat = chat
        it.mail = mail
        it.page = page
        it.drafts += drafts
    }

    companion object {
        const val SALT = "lab"
        private const val HOME = "com.home"
        private const val PER_PAGE = 8
        private val apps = listOf("Chat", "Taxi", "Clock", "Mail", "Game")
        private fun nameOf(packageName: String): String = packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}
