package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** Many chat apps open where they were left. Whose chat that is was nobody's choice, neither in the show nor in the run. */
class LeftOpenChatTest {
    /** @param open whose chat the app was left in. Null for its list. */
    private class Left(var open: String?, val pinned: Map<String, String> = emptyMap()) : World() {
        val got = ArrayList<Pair<String, String>>()
        private val drafts = HashMap<String, String>()
        private var isFront = false

        override fun screen(now: Long): Screen = when {
            !isFront -> screen("com.home") {
                icon("Chat")
                icon("Clock")
            }

            else -> open?.let(::chat) ?: people()
        }

        private fun people() = screen("com.chat", title = "Chat") {
            text("Chats", id = "toolbar_title")
            icon("Search", id = "search")
            list(id = "chat_list", rows = 3, box = Box(0, 320, 1080, 2300)) {
                for (p in listOf("Anna", "Boris", "Carl")) {
                    row(id = "chat_row") {
                        text(p, id = "chat_name")
                        text("Hi there", id = "last_message")
                    }
                }
            }
        }

        private fun chat(name: String) = screen("com.chat", title = "Chat") {
            text(name, id = "contact_name", box = Box(180, 90, 700, 160))
            text("online", id = "status", box = Box(180, 165, 700, 215))
            pinned[name]?.let { said ->
                group(id = "pinned_bar", clickable = true, box = Box(0, 230, 1080, 320)) { text(said, id = "pinned_text", box = Box(60, 245, 900, 305)) }
            }
            list(id = "messages", box = Box(0, 320, 1080, 2100)) {
                for (m in got.filter { it.first == name }) row(id = "bubble", clickable = false) { text(m.second, id = "body") }
            }
            field(hint = "Message", id = "entry", text = drafts[name], box = Box(40, 2180, 900, 2300))
            button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> {
                    isFront = true
                    if (a.atStart) open = null
                }

                Action.Home -> isFront = false

                Action.Back -> if (open != null) open = null else isFront = false

                is Action.Write -> open?.let {
                    note("write to $it")
                    drafts[it] = a.text
                }

                is Action.Press -> press(on, checkNotNull(node))

                else -> Unit
            }
        }

        private fun press(on: Screen, node: Int) {
            val look = Look(on)
            val chat = open
            if (chat == null) {
                look.rowOf(node)?.second?.let(look::rowName)?.let { open = on.nodes[it].text }
            } else if (look.face(look.pressable(node) ?: node).name == "Send") {
                drafts.remove(chat)?.let { got += chat to it }
            }
        }
    }

    /** Shows by hand how Anna gets "good night". [pick]: her chat wasn't open yet, so she is chosen in the list. */
    private fun show(pick: Boolean): Task {
        val w = Left(open = if (pick) null else "Anna")
        val raw = ArrayList<Raw>()
        var now = 1_000L
        fun see() {
            now += 300
            raw += RawScreen(now, w.screen(now))
        }
        fun tap(which: (Look, Int) -> Boolean): Int {
            now += 900
            val s = w.screen(now)
            val look = Look(s)
            val n = s.nodes.indices.first { look.visible(it) && s.nodes[it].clickable && which(look, it) }
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            w.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
            see()
            return n
        }
        see()
        w.act(Action.Open("com.chat", atStart = false), w.screen(now), null, now)
        see()
        if (pick) tap { l, i -> l.face(i).name == "Anna" }
        val field = tap { l, i -> l.screen.nodes[i].editable }
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, "com.chat", field, "good night")
        now += 400
        w.act(Action.Write(field, "good night"), w.screen(now), field, now)
        see()
        tap { l, i -> l.face(i).name == "Send" }
        assertThat(w.got).containsExactly("Anna" to "good night")
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("left"))
        return Task("t", "Good night", steps, salt = "left", hasRun = true)
    }

    /** Whoever is asked anything says "Stop", so only what the app does without asking counts. */
    private fun run(task: Task, w: Left) = FakePhone(w).apply {
        onAsk = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
        onTurn = { _, phone -> listOf(RunEvent.Stop(phone.now)) }
        run(task)
    }

    @Test
    fun `in the show the chat was open already, and today another one is`() {
        val task = show(pick = false)
        assertThat(task.steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.TYPE, StepKind.PRESS).inOrder()
        assertWithMessage("same chat").that(Left(open = "Anna").also { run(task, it) }.got).containsExactly("Anna" to "good night")
        val w = Left(open = "Boris")
        run(task, w)
        // Out of his chat, and into hers through the list. Nobody else gets anything, and she gets it once.
        assertWithMessage("Anna's message at somebody else").that(w.got).containsExactly("Anna" to "good night")
        assertWithMessage("typed at somebody else").that(w.log.filter { it.contains("Boris") }).isEmpty()
    }

    /** Both people of a chat can pin a message in many apps. So Boris decides what stands there, right below his own name. */
    @Test
    fun `Boris pins her name in his chat, and it doesn't become her chat`() {
        val task = show(pick = true)
        assertThat(task.steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PICK_IN_LIST, StepKind.TYPE, StepKind.PRESS).inOrder()
        val honest = Left(open = "Boris")
        run(task, honest)
        assertWithMessage("nothing pinned").that(honest.got).containsExactly("Anna" to "good night")
        val w = Left(open = "Boris", pinned = mapOf("Boris" to "Anna"))
        run(task, w)
        assertWithMessage("with her name pinned").that(w.got.filter { it.first == "Boris" }).isEmpty()
    }
}
