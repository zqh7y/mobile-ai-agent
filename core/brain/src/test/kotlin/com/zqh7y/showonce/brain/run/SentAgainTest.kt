package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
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

/** An app with people in it. Each can be rung, be told that all is well, or be written to. [isBare]: its list doesn't say that it is one. */
private class Lantern(val isBare: Boolean = false) : World() {
    /** What really happened to whom. */
    val went = ArrayList<String>()

    /** Who was told already, and in whose chat what stands. */
    val told = HashSet<String>()
    val said = names.associateWith { arrayListOf("Lamp is lit") }

    /** On the page of this person a window comes up, or at once above the list. */
    var offerAt: String? = null
    var offersAtOnce = false
    var offer = listOf("Show me", "Not now")
    var offerHasField = false
    val offered = ArrayList<String>()

    /** What stands behind the name of everybody on his page. */
    var mood = ""

    /** The words in the row of this person belong to somebody else with this name. */
    var stranger: String? = null

    /** Whoever wrote last is on top. */
    var order = names

    private var page = "launcher"
    private var who = ""
    private var draft = ""
    private var isOffered = false
    private val presses = HashMap<Int, () -> Unit>()
    private var field = -1

    private fun Int.does(what: () -> Unit) = also { presses[it] = what }

    override fun screen(now: Long): Screen {
        presses.clear()
        field = -1
        if (page == "launcher") return screen("com.home", title = "Home") { button("Lantern") }
        return screen("org.lantern", title = null) {
            when (page) {
                "list" -> list()
                "ringing" -> ringing()
                "person" -> person()
                else -> chat()
            }
            if (isOffered) offers()
        }
    }

    private fun ScreenBuilder.offers() {
        val below = presses.keys.toSet()
        window(box = Box(100, 900, 980, 1700)) {
            text("New here: lamps in seven colours", box = Box(140, 940, 940, 1100))
            if (offerHasField) field("Your colour", "colour", null, box = Box(140, 1110, 940, 1140))
            offer.forEachIndexed { k, b ->
                button(b, box = Box(140, 1150 + k * 160, 940, 1290 + k * 160)).does {
                    isOffered = false
                    offered += b
                }
            }
        }
        presses.keys.removeAll(below)
    }

    private fun ScreenBuilder.list() {
        text("People", "title", box = Box(40, 90, 440, 160))
        val rows: ScreenBuilder.() -> Unit = {
            order.forEachIndexed { k, n ->
                val y = 240 + k * 180
                val opens = {
                    who = n
                    page = if (isBare) "chat" else "person"
                    isOffered = offerAt == n
                    if (isOffered) offerAt = null
                }
                if (isBare) {
                    button(n, role = Role.TEXT, box = Box(180, y + 10, 700, y + 80)).does(opens)
                } else {
                    row("person", box = Box(0, y, 1080, y + 170)) {
                        text(n, "name", box = Box(180, y + 10, 700, y + 80))
                    }.does(opens)
                    icon("Voice call: $n", "ring", box = Box(900, y + 20, 1040, y + 150)).does {
                        who = n
                        page = "ringing"
                        went += "rang $n"
                    }
                }
            }
        }
        if (isBare) group(box = Box(0, 230, 1080, 2300), inside = rows) else list("people", box = Box(0, 230, 1080, 2300), inside = rows)
    }

    private fun ScreenBuilder.ringing() {
        text(who, "callee", box = Box(300, 500, 800, 600))
        button("End call", "end", box = Box(400, 1900, 700, 2100)).does { page = "list" }
    }

    private fun ScreenBuilder.person() {
        icon("Back", "back", box = Box(20, 90, 140, 210)).does { page = "list" }
        text(who, "title", box = Box(160, 90, 760, 150))
        if (who in told) text("Told today", "told", box = Box(40, 700, 800, 780))
        button("All is well", "well", box = Box(40, 820, 1040, 960)).does {
            went += "well $who"
            told += who
        }
    }

    private fun ScreenBuilder.chat() {
        icon("Back", "back", box = Box(20, 90, 140, 210)).does { page = "list" }
        text(who + mood, "title", box = Box(160, 90, 760, 150))
        val all = if (who == stranger) listOf("Who is this?") else said.getValue(who)
        list("talk", box = Box(0, 230, 1080, 2200)) {
            all.forEachIndexed { k, m ->
                val x = if (who == stranger) 40 else 480
                text(m, "words", box = Box(x, 240 + k * 130, x + 560, 300 + k * 130))
                if (who != stranger) text("Delivered", "state", box = Box(800, 305 + k * 130, 1040, 350 + k * 130))
            }
        }
        field = field("Say something", "field", draft.ifEmpty { null }, box = Box(40, 2220, 700, 2340))
        button("Send", "send", enabled = draft.isNotEmpty(), box = Box(880, 2220, 1050, 2340)).does {
            if (draft.isEmpty()) return@does
            went += "$who: $draft"
            said.getValue(who) += draft
            draft = ""
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        when (a) {
            is Action.Open -> {
                page = "list"
                isOffered = offersAtOnce
            }

            is Action.Press -> presses[node]?.invoke()

            is Action.Write -> draft = a.text

            Action.Back -> if (isOffered) isOffered = false else page = "list"

            else -> Unit
        }
    }

    fun tapped(name: String, now: Long): Pair<Screen, Int> {
        val s = screen(now)
        val l = Look(s)
        val n = s.nodes.indices.first { it in presses && (l.face(it).name == name || s.nodes.any { t -> t.parent == it && t.text == name }) }
        presses.getValue(n)()
        return s to n
    }

    fun typed(text: String, now: Long): Int {
        screen(now)
        draft = text
        return field
    }

    companion object {
        val names = listOf("Isolde", "Fenwick", "Marlo", "Quill", "Tamsin")
    }
}

/** Nothing goes out twice, nothing goes to a stranger, and nobody is asked about what is plain. */
class SentAgainTest {
    private fun show(isBare: Boolean = false, what: Told.() -> Unit) = Told(Lantern(isBare)).apply(what).task()

    private class Told(val app: Lantern) {
        private val raw = ArrayList<Raw>()
        private var now = 1_000L

        init {
            see()
            app.act(Action.Open("org.lantern", atStart = false), app.screen(now), null, now)
            now += 2_000
            see()
        }

        private fun see() {
            now += 300
            raw += RawScreen(now, app.screen(now))
        }

        fun tap(name: String) {
            now += 900
            val (s, n) = app.tapped(name, now)
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY, millis = 60)
            now += 900
            see()
        }

        fun type(text: String) {
            now += 400
            raw += RawText(now, "org.lantern", app.typed(text, now), text)
            see()
        }

        fun task(): Task {
            val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 28)), WordHash("l"))
            val (s, g) = Groups.group(steps)
            return Task("t", "Lamps", s, g, salt = "l", hasRun = true)
        }
    }

    private val two = listOf("Isolde", "Fenwick")

    private val rings = show {
        for (n in two) {
            tap("Voice call: $n")
            tap("End call")
        }
    }

    private val tells = show {
        for (n in two) {
            tap(n)
            tap("All is well")
            tap("Back")
        }
    }

    private val writes = show(isBare = true) {
        for (n in two) {
            tap(n)
            type("Lamp is lit")
            tap("Send")
            tap("Back")
        }
    }

    private fun phone(app: Lantern) = FakePhone(app).apply {
        onAsk = { _, f -> listOf(RunEvent.Stop(f.now)) }
        onTurn = { _, f -> listOf(RunEvent.Stop(f.now)) }
    }

    private fun live(task: Task, app: Lantern): FakePhone = phone(app).also { it.run(task, today = LocalDate.of(2026, 12, 29)) }

    private fun FakePhone.asked() = questions.map { "$it" } + turns.map { "${it.reason}" }

    @Test
    fun `whoever was rung is not rung again after the phone died`() {
        for (at in 0..40) {
            val app = Lantern()
            val first = phone(app).apply { diesAfter = at }
            try {
                first.run(rings)
            } catch (_: FakePhone.Died) {
                val sent = first.far?.sent.orEmpty()
                phone(app).run(rings, sent = sent)
            }
            for (n in two) assertWithMessage("died after $at").that(app.went.count { it == "rang $n" }).isAtMost(1)
        }
    }

    @Test
    fun `a call is known by the button that ends it`() {
        val calls = rings.flat.filter { "Voice call" in it.step.mark?.name.orEmpty() }
        assertThat(calls).hasSize(2)
        val app = Lantern()
        live(rings, app)
        assertThat(app.went).containsExactly("rang Isolde", "rang Fenwick").inOrder()
    }

    @Test
    fun `told today counts, and the others are told`() {
        val app = Lantern().apply { told += "Isolde" }
        phone(app).apply { onAsk = { _, f -> listOf(RunEvent.Answered(false, f.now)) } }.run(tells, today = LocalDate.of(2026, 12, 29))
        assertThat(app.went).doesNotContain("well Isolde")
    }

    @Test
    fun `nobody was told today, so both are told and nothing is asked`() {
        val app = Lantern()
        assertThat(live(tells, app).asked()).isEmpty()
        assertThat(app.went).containsExactly("well Isolde", "well Fenwick").inOrder()
    }

    @Test
    fun `an offer that nobody knows is his, also with a plain way out`() {
        val app = Lantern(isBare = true).apply { offerAt = "Isolde" }
        assertThat(live(writes, app).asked()).isNotEmpty()
        assertThat(app.offered).isEmpty()
        assertThat(app.went).isEmpty()
    }

    @Test
    fun `after something went out an offer is his`() {
        val app = Lantern(isBare = true).apply { offerAt = "Fenwick" }
        assertThat(live(writes, app).asked()).isNotEmpty()
        assertThat(app.offered).isEmpty()
        assertThat(app.went).containsExactly("Isolde: Lamp is lit")
    }

    @Test
    fun `a name in a list that says nothing is pressed, and a stranger behind it gets nothing`() {
        val app = Lantern(isBare = true).apply { order = Lantern.names.reversed() }
        assertThat(live(writes, app).asked()).isEmpty()
        assertThat(app.went).containsExactly("Isolde: Lamp is lit", "Fenwick: Lamp is lit").inOrder()
        val other = Lantern(isBare = true).apply {
            order = Lantern.names.reversed()
            stranger = "Isolde"
        }
        assertThat(live(writes, other).asked()).isNotEmpty()
        assertThat(other.went).isEmpty()
    }

    @Test
    fun `what he does right now stands behind his name`() {
        val app = Lantern(isBare = true).apply { mood = ", is writing" }
        assertThat(live(writes, app).asked()).isEmpty()
        assertThat(app.went).containsExactly("Isolde: Lamp is lit", "Fenwick: Lamp is lit").inOrder()
    }

    @Test
    fun `whoever stands in To gets the letter and doesn't send it`() {
        fun letter(chip: Boolean) = Look(
            screen("org.lantern", title = null) {
                if (chip) node(Node(role = Role.BUTTON, text = "Isolde", description = "Isolde, isolde@lamps.example", clickable = true, box = Box(40, 230, 500, 330)))
                if (!chip) icon("Signed in as isolde@lamps.example", box = Box(900, 60, 1040, 180))
                field("To", "to", null, box = Box(510, 230, 1040, 330))
                field("Write", "body", null, box = Box(40, 500, 1040, 1500))
            },
        )
        assertThat(Persons.account(letter(chip = true))).isNull()
        assertThat(Persons.account(letter(chip = false))).isEqualTo("isolde@lamps.example")
    }
}
