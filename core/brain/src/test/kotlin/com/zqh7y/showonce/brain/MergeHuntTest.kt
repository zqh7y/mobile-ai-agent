package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.FakePhone
import com.zqh7y.showonce.brain.run.Question
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.World
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** Two rules about chats and other words on a page meet here, and one must not undo what the other one promises. */
class MergeHuntTest {
    private abstract class App : World() {
        val got = ArrayList<String>()
        var isFront = false
        abstract fun page(): Screen
        abstract fun press(name: String)
        open fun write(text: String) = Unit
        open fun back() = Unit

        override fun screen(now: Long): Screen = if (isFront) page() else screen("com.home") { icon("App") }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> isFront = true

                Action.Home -> isFront = false

                Action.Back -> back()

                is Action.Write -> write(a.text)

                is Action.Press -> {
                    val look = Look(on)
                    val n = checkNotNull(node)
                    val name = look.face(look.pressable(n) ?: n).name.orEmpty()
                    note("press $name")
                    press(name)
                }

                else -> Unit
            }
        }
    }

    /** Shows a task by hand. */
    private class Hand(val app: App) {
        val raw = ArrayList<Raw>()
        var now = 1_000L

        fun see() {
            now += 300
            raw += RawScreen(now, app.screen(now))
        }

        fun tap(name: String) {
            now += 1_500
            val s = app.screen(now)
            val look = Look(s)
            val n = s.nodes.indices.first { look.visible(it) && s.nodes[it].clickable && (look.face(it).name == name || look.face(it).title == name || s.nodes[it].editable && name == "field") }
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            app.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
            now += 4_000
            see()
        }

        fun type(text: String) {
            tap("field")
            val s = app.screen(now)
            val field = s.nodes.indexOfFirst { it.editable }
            raw += RawTouch(now + 200, TouchKind.OUTSIDE)
            raw += RawText(now + 400, "com.chat", field, text)
            now += 400
            app.act(Action.Write(field, text), s, field, now)
            see()
        }

        fun back() {
            now += 900
            raw += RawKey(now, Key.BACK)
            app.act(Action.Back, app.screen(now), null, now)
            see()
        }
    }

    private fun show(app: App, how: Hand.() -> Unit): Task = Hand(app).run {
        see()
        app.act(Action.Open("com.chat", atStart = false), app.screen(now), null, now)
        see()
        how()
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("day"))
        val (s, g) = Groups.group(steps)
        Task("t", "Day", s, g, salt = "day", hasRun = true)
    }

    private fun Task.his(button: String): Task {
        check(steps.any { it.mark?.description == button || it.mark?.text == button }) { "no $button in ${steps.map { it.kind to it.mark?.description }}" }
        return copy(steps = steps.map { if (it.mark?.description == button || it.mark?.text == button) it.copy(doer = Doer.USER, values = it.values.copy(yourTurn = YourTurnReason.CHOSEN)) else it })
    }

    // ---- What he writes in his turn is his (121), also when the ring comes later (122) ------------------------------------

    /** He adds a photo himself every day, and writes a line to it when he likes. The task presses "Send". */
    private class PhotoChat(var folded: Boolean) : App() {
        var draft: String? = null
        var hasPhoto = false

        override fun page() = screen("com.chat", title = "Chat") {
            text("Anna", id = "contact_name", box = Box(180, 90, 700, 160))
            text("Hello there", id = "body", box = Box(40, 500, 700, 570))
            text("How are you", id = "body2", box = Box(40, 700, 700, 770))
            if (hasPhoto) text("1 photo", id = "added", box = Box(40, 1_900, 400, 1_970))
            if (folded) {
                icon("More", id = "more", box = Box(0, 2_180, 120, 2_300))
            } else {
                icon("Camera", id = "camera", box = Box(0, 2_020, 120, 2_140))
                icon("Gallery", id = "gallery", box = Box(140, 2_020, 260, 2_140))
            }
            field(hint = "Message", id = "entry", text = draft, box = Box(260, 2_180, 900, 2_300))
            if (hasPhoto) button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2_180, 1_040, 2_300))
        }

        override fun write(text: String) {
            draft = text
        }

        override fun press(name: String) {
            when (name) {
                "More" -> folded = false

                "Gallery", "Camera" -> hasPhoto = true

                "Send" -> if (hasPhoto) {
                    got += "photo ${draft.orEmpty()}".trim()
                    draft = null
                    hasPhoto = false
                }
            }
        }
    }

    private fun photoDay(folded: Boolean): Pair<PhotoChat, FakePhone> {
        val task = show(PhotoChat(false)) {
            tap("Gallery")
            tap("Send")
        }.his("Gallery")
        val app = PhotoChat(folded)
        val phone = FakePhone(app).apply {
            onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
            onTurn = { t, p ->
                println("MERGE photo folded=$folded turn ${t.step.mark?.description} ring ${t.node}")
                when {
                    t.step.mark?.description != "Gallery" -> listOf(RunEvent.Stop(p.now))

                    // Like a person: he writes his line, unfolds the buttons, and then he sees the ring.
                    t.node == null -> {
                        app.write("With love")
                        listOf(p.user("More"))
                    }

                    else -> {
                        if (!folded) {
                            // Seen once while it is his turn.
                            app.write("With love")
                        }
                        listOf(p.user("Gallery"))
                    }
                }
            }
        }
        phone.run(task)
        println("MERGE photo folded=$folded got ${app.got} result ${phone.result}")
        return app to phone
    }

    @Test
    fun `a line he wrote in his turn goes out, the ring was there from the start`() {
        assertWithMessage("sent").that(photoDay(folded = false).first.got).containsExactly("photo With love")
    }

    @Test
    fun `a line he wrote in his turn goes out, the ring came later`() {
        assertWithMessage("sent").that(photoDay(folded = true).first.got).containsExactly("photo With love")
    }

    // ---- The ring that comes later stands in the chat of the right person --------------------------------------------------

    /** The button that sends is only there while there is a connection, for example. */
    private class Chats(val noSendIn: String?) : App() {
        var open: String? = null
        val drafts = HashMap<String, String>()

        override fun page() = if (open == null) {
            screen("com.chat", title = "Chat") {
                text("Chats", id = "toolbar_title")
                list(id = "chat_list", box = Box(0, 320, 1080, 2300)) { for (p in listOf("Anna", "Boris", "Carl")) row(id = "chat_row") { text(p, id = "chat_name") } }
            }
        } else {
            screen("com.chat", title = "Chat") {
                text(open.orEmpty(), id = "contact_name", box = Box(180, 90, 700, 160))
                field(hint = "Message", id = "entry", text = drafts[open], box = Box(260, 2_180, 900, 2_300))
                if (open != noSendIn) button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2_180, 1_040, 2_300))
            }
        }

        override fun write(text: String) {
            drafts[open.orEmpty()] = text
        }

        override fun back() {
            if (open == null) isFront = false else open = null
        }

        override fun press(name: String) {
            when {
                open == null -> open = listOf("Anna", "Boris", "Carl").firstOrNull { name.startsWith(it) }
                name == "Send" -> drafts.remove(open.orEmpty())?.let { got += "$open: $it" }
            }
        }
    }

    private fun shownChats() = show(Chats(null)) {
        tap("Anna")
        type("Good night")
        tap("Send")
    }.his("Send")

    /** His own message to Boris has nothing to do with the task. */
    @Test
    fun `no ring in somebody else's chat, and his message there isn't Anna's`() {
        val app = Chats(noSendIn = "Anna")
        val rings = ArrayList<String>()
        val phone = FakePhone(app).apply {
            onAsk = { q, p ->
                println("MERGE ring asked $q in ${app.open}")
                listOf(RunEvent.Stop(p.now))
            }
            onTurn = { t, p ->
                println("MERGE ring turn ${t.step.mark?.description} ring ${t.node} in ${app.open}")
                if (t.node == null) {
                    app.back()
                    val e = p.user("Boris")
                    app.write("Call me")
                    listOf(e)
                } else {
                    rings += "${app.open}"
                    listOf(p.user("Send"))
                }
            }
        }
        phone.run(shownChats())
        println("MERGE ring got ${app.got} result ${phone.result}")
        assertWithMessage("ring in the chat of").that(rings).doesNotContain("Boris")
        assertWithMessage("done, though Anna got nothing: ${app.got}").that(phone.result).isNotInstanceOf(RunResult.Done::class.java)
    }

    /** The same with the ring in Anna's chat: he goes to Boris first, and sends something there. */
    @Test
    fun `his message in another chat isn't the one of the task`() {
        val app = Chats(noSendIn = null)
        val phone = FakePhone(app).apply {
            onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
            onTurn = { _, p ->
                app.back()
                val e = p.user("Boris")
                app.write("Call me")
                listOf(e, p.user("Send"))
            }
        }
        phone.run(shownChats())
        println("MERGE other chat got ${app.got} result ${phone.result}")
        assertWithMessage("done, though Anna got nothing: ${app.got}").that(phone.result).isNotInstanceOf(RunResult.Done::class.java)
    }

    // ---- A button shown under other names of the page stops asking (121), also "Done" (122) --------------------------------

    private class WordOfTheDay(val word: String, val means: String, val button: String) : App() {
        override fun page() = screen("com.chat", title = "App") {
            text(word, id = "title", box = Box(60, 120, 1000, 200))
            text(means, id = "text", box = Box(60, 700, 1000, 770))
            icon("Settings", id = "settings", box = Box(60, 800, 180, 920))
            icon("Share a link", id = "link", box = Box(260, 800, 380, 920))
            button(button, id = "main", box = Box(60, 1200, 1000, 1320))
            if (got.isNotEmpty()) text("On it", id = "state", box = Box(60, 1400, 1000, 1470))
        }

        override fun press(name: String) {
            if (name == button) got += name
        }
    }

    private fun questions(button: String): List<Int> {
        val words = listOf(
            "Serene" to "Calm and quiet",
            "Brisk" to "Quick and lively",
            "Lucid" to "Easy to understand",
            "Frugal" to "Not wasting much",
            "Amble" to "To walk slowly",
            "Vivid" to "Bright and clear",
            "Terse" to "Short and rude",
        )
        var t = show(WordOfTheDay("Wistful", "A little sad", button)) { tap(button) }
        return words.map { (w, m) ->
            val phone = FakePhone(WordOfTheDay(w, m, button)).apply {
                onAsk = { q, p -> if (q is Question.Show || q is Question.Which) listOf(p.user(button)) else listOf(RunEvent.Stop(p.now)) }
                onTurn = { _, p -> listOf(p.user(button)) }
            }
            phone.run(t)
            t = phone.saved ?: t
            phone.questions.size + phone.turns.size
        }.also { println("MERGE days $button: $it") }
    }

    @Test
    fun `a button with a name of its own stops asking after a few days`() {
        assertWithMessage("Play").that(questions("Play").drop(4)).containsExactly(0, 0, 0)
    }

    @Test
    fun `Done stops asking after a few days as well`() {
        assertWithMessage("Done").that(questions("Done").drop(4)).containsExactly(0, 0, 0)
    }
}
