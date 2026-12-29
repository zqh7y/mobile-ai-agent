package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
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
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** A little app for messages with words that stand in no list. What happens in it is said by [odd], and it happens to Bram. */
private class Pebble(private val odd: String = "", private val before: Int = 1) : World() {
    private class Said(val who: String, val text: String, var state: String)

    val went = ArrayList<String>()
    private val said = ArrayList<Said>()
    private var page = "launcher"
    private var who = ""
    private var draft = ""
    private var time = 0L
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private var asks: Pair<String, List<String>>? = null
    private var hasBar = odd in setOf("editing", "attached")
    private var line: String? = null
    private val ticked = LinkedHashSet<String>()
    private val presses = HashMap<Int, () -> Unit>()
    private var field = -1
    private val isOdd get() = who == "Bram"

    init {
        repeat(before) { k -> names.forEach { said += Said(it, "Kettle is on", "Got there") } }
        if (odd == "leftover") ticked += "Zelda Moor"
    }

    private fun after(millis: Long, what: () -> Unit) {
        later += (time + millis) to what
    }

    private fun Int.does(what: () -> Unit) = also { presses[it] = what }

    override fun screen(now: Long): Screen {
        time = maxOf(time, now)
        while (true) later.filter { it.first <= time }.minByOrNull { it.first }?.let { later.remove(it).also { _ -> it.second() } } ?: break
        presses.clear()
        field = -1
        if (page == "launcher") return screen("com.home", title = "Home") { button("Pebble") }
        return screen("org.pebble", title = null) {
            when (page) {
                "list" -> list()
                "ticks" -> ticks()
                else -> chat()
            }
            asks?.let { (says, buttons) ->
                window(box = Box(100, 900, 980, 1500)) {
                    text(says, box = Box(140, 940, 940, 1100))
                    buttons.forEachIndexed { k, b ->
                        button(b, box = Box(140, 1150 + k * 160, 940, 1290 + k * 160)).does {
                            asks = null
                            if (b == "Go for it") sends()
                        }
                    }
                }
                presses.keys.retainAll(presses.keys.sorted().takeLast(buttons.size).toSet())
            }
        }
    }

    private fun ScreenBuilder.list() {
        text("Chats", "title", box = Box(40, 90, 440, 160))
        button("Pass it on", "pass", box = Box(700, 90, 1040, 200)).does { page = "ticks" }
        list("rooms", box = Box(0, 230, 1080, 2300)) {
            names.forEachIndexed { k, n ->
                val y = 240 + k * 180
                row("room", box = Box(0, y, 1080, y + 170)) {
                    text(n, "name", box = Box(180, y + 10, 700, y + 80))
                    text(said.last { it.who == n }.text, "last", box = Box(180, y + 90, 700, y + 150))
                    text("8:1$k", "at", box = Box(860, y + 10, 1050, y + 70))
                }.does {
                    who = n
                    page = "chat"
                }
            }
        }
        line?.let { text(it, "line", box = Box(100, 1100, 900, 1200)) }
    }

    private fun ScreenBuilder.ticks() {
        text("Who gets it?", "title", box = Box(40, 90, 640, 160))
        list("all", box = Box(0, 230, 1080, 2000)) {
            names.forEachIndexed { k, n ->
                val y = 240 + k * 180
                row("person", box = Box(0, y, 1080, y + 170)) {
                    text(n, "name", box = Box(180, y + 10, 700, y + 80))
                    checkbox(n in ticked, Box(940, y + 30, 1040, y + 130))
                }.does {
                    if (odd == "limit" && ticked.isNotEmpty() && n !in ticked) {
                        asks = "One at a time, please" to listOf("Fine")
                    } else if (!ticked.add(n)) {
                        ticked.remove(n)
                    }
                }
            }
        }
        if (ticked.isEmpty()) return
        text(ticked.joinToString(", "), "chosen", box = Box(40, 2150, 680, 2280))
        button("Send", "send", box = Box(700, 2150, 1040, 2280)).does {
            ticked.forEach { went += "$it: picture" }
            ticked.clear()
            page = "list"
        }
    }

    private fun ScreenBuilder.checkbox(on: Boolean, box: Box) = node(com.zqh7y.showonce.model.Node(role = Role.CHECKBOX, box = box, checkable = true, checked = on))

    private fun ScreenBuilder.chat() {
        icon("Back", "back", box = Box(20, 90, 140, 210)).does {
            page = "list"
            draft = ""
        }
        text(who, "title", box = Box(160, 90, 760, 150))
        if (odd == "channel" && isOdd) text("1,204 listeners", "sub", box = Box(160, 155, 760, 205))
        list("talk", box = Box(0, 230, 1080, 2000)) {
            var y = 240
            for (m in said.filter { it.who == who }) {
                text(m.text, "words", box = Box(480, y, 1040, y + 60))
                y += 65
                if (m.state == "Did not make it") button(m.state, "state", box = Box(600, y, 1040, y + 50)).does {} else text(m.state, "state", box = Box(600, y, 1040, y + 50))
                y += 60
            }
        }
        if (hasBar && isOdd) {
            text(if (odd == "editing") "You are changing an old one" else "Picture 12", "bar", box = Box(40, 2150, 640, 2200))
            button("Drop it", "drop", box = Box(760, 2145, 1040, 2205)).does { hasBar = false }
        }
        val speaker = if (odd == "speaker" && isOdd) "Bakery" else "Me"
        button("Speaking as: $speaker", "speaker", box = Box(40, 2060, 640, 2130)).does {}
        field = field("Say something", "field", draft.ifEmpty { null }, box = Box(40, 2220, 700, 2340))
        button("SIM ${if (odd == "sim") 2 else 1}", "sim", box = Box(720, 2220, 860, 2340)).does {}
        button("Send", "send", enabled = draft.isNotEmpty(), box = Box(880, 2220, 1050, 2340)).does { if (draft.isNotEmpty()) press() }
    }

    private fun press() {
        if (!isOdd) return sends()
        when (odd) {
            "asks" -> asks = "Shall this go to $who?" to listOf("Leave it", "Go for it")
            "costs" -> asks = "This one takes 3 stamps" to listOf("Leave it")
            else -> sends()
        }
    }

    private fun sends() {
        val m = Said(who, draft, "On the way")
        draft = ""
        if (odd == "lost" && isOdd) return
        said += m
        if (odd == "fails" && isOdd) {
            after(1_200) { m.state = "Did not make it" }
        } else {
            went += "$who: ${m.text}"
            after(300) { m.state = "Got there" }
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        when (a) {
            is Action.Open -> page = "list"
            is Action.Press -> presses[node]?.invoke()
            is Action.Write -> draft = a.text
            Action.Back -> if (asks != null) asks = null else page = "list"
            else -> Unit
        }
    }

    fun tapped(name: String, now: Long): Pair<Screen, Int> {
        val s = screen(now)
        val l = Look(s)
        val n = s.nodes.indices.first { it in presses && l.face(it).name == name }
        presses.getValue(n)()
        return s to n
    }

    fun typed(text: String, now: Long): Int {
        screen(now)
        draft = text
        return field
    }

    fun open() {
        page = "list"
    }

    companion object {
        val names = listOf("Ada", "Bram", "Cleo", "Zelda Moor", "Otto", "Priya")
    }
}

/** Not a word here is known to the app. What a message did is seen by how the page is built. */
class ReallyWentTest {
    private class Told {
        private val phone = Pebble()
        private val raw = ArrayList<Raw>()
        private var now = 1_000L

        init {
            see()
            phone.open()
            now += 2_000
            see()
        }

        private fun see() {
            now += 300
            raw += RawScreen(now, phone.screen(now))
        }

        fun tap(name: String) {
            now += 900
            val (s, n) = phone.tapped(name, now)
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY, millis = 60)
            now += 900
            see()
        }

        fun type(text: String) {
            now += 400
            raw += RawText(now, "org.pebble", phone.typed(text, now), text)
            see()
        }

        fun task(): Task {
            val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), day), WordHash("p"))
            val (s, g) = Groups.group(steps)
            return Task("t", "Kettle", s, g, salt = "p", hasRun = true)
        }
    }

    private val writes = Told().apply {
        for (n in listOf("Ada", "Bram")) {
            tap(n)
            type("Kettle is on")
            tap("Send")
            tap("Back")
        }
    }.task()

    private val passes = Told().apply {
        tap("Pass it on")
        tap("Ada")
        tap("Bram")
        tap("Send")
    }.task()

    private class Lived(val phone: FakePhone, val world: Pebble, val result: RunResult) {
        fun names(who: String) = result.notes.any { who in "$it" }
    }

    /** He answers "no, it didn't go out" and leaves everything else to the app. */
    private fun live(task: Task, odd: String, before: Int = 1, onTurn: FakePhone.() -> List<RunEvent> = { listOf(RunEvent.Stop(now)) }): Lived {
        val w = Pebble(odd, before)
        val p = FakePhone(w)
        p.onAsk = { q, f ->
            f.now += 2_000
            when (q) {
                is Question.DidItWork, is Question.SentToday, is Question.OtherPlace -> listOf(RunEvent.Answered(false, f.now))
                Question.Popup -> listOf(f.user("Fine"))
                else -> listOf(RunEvent.Stop(f.now))
            }
        }
        p.onTurn = { _, f ->
            f.now += 2_000
            f.onTurn()
        }
        return Lived(p, w, p.run(task, today = day))
    }

    private fun Lived.isCalm(vararg went: String) {
        assertThat(phone.questions).isEmpty()
        assertThat(phone.turns).isEmpty()
        assertThat(world.went).containsExactlyElementsIn(went.toList()).inOrder()
        assertThat(result).isInstanceOf(RunResult.Done::class.java)
        assertThat(result.notes).isEmpty()
    }

    /** Bram didn't get anything, and it was never called done in silence. */
    private fun Lived.isHonest() {
        assertThat(world.went.filter { "Bram" in it }).isEmpty()
        assertWithMessage("$result ${phone.questions.size} ${phone.turns.size}").that(names("Bram") || result is RunResult.Stopped).isTrue()
    }

    @Test
    fun `on ordinary days nobody asks`() {
        live(writes, "").isCalm("Ada: Kettle is on", "Bram: Kettle is on")
        live(passes, "").isCalm("Ada: picture", "Bram: picture")
    }

    @Test
    fun `the other SIM card is another sender`() {
        val r = live(writes, "sim")
        assertThat(r.world.went).isEmpty()
        assertThat(r.phone.questions.map { (it as Question.OtherPlace).name }).containsExactly("SIM 2")
    }

    @Test
    fun `the message has to stand in the chat`() = live(writes, "lost").isHonest()

    @Test
    fun `a window that asks something is no message`() {
        for (odd in listOf("asks", "costs")) live(writes, odd).isHonest()
    }

    @Test
    fun `what gets something to press beside it didn't go, in whatever words`() {
        for (before in listOf(1, 2)) {
            val r = live(writes, "fails", before)
            r.isHonest()
            assertThat(r.phone.questions).isEmpty()
            assertThat(r.result.notes).containsExactly(RunNote.NotSent("Bram"))
        }
    }

    @Test
    fun `he says that it didn't go and presses it himself, and it doesn't go again`() {
        val r = live(writes, "costs") { if (turns.size > 3) listOf(RunEvent.Stop(now)) else listOf(runCatching { user("Leave it") }.getOrElse { user("Send") }) }
        r.isHonest()
        assertThat(r.phone.turns.size).isAtMost(2)
    }

    @Test
    fun `whoever couldn't be ticked is named`() {
        val r = live(passes, "limit")
        assertThat(r.world.went).containsExactly("Ada: picture")
        r.isHonest()
    }

    @Test
    fun `an open edit, something attached, another sender or another kind of page is his to look at`() {
        for (odd in listOf("editing", "attached", "speaker", "channel")) {
            val r = live(writes, odd)
            assertWithMessage(odd).that(r.phone.questions.size + r.phone.turns.size + r.result.notes.size).isAtLeast(1)
            r.isHonest()
        }
    }

    @Test
    fun `somebody who is still ticked from the last time gets nothing by our press`() {
        val r = live(passes, "leftover")
        assertThat(r.phone.turns).isNotEmpty()
        r.isHonest()
    }

    private companion object {
        val day: LocalDate = LocalDate.of(2026, 12, 1)
    }
}
