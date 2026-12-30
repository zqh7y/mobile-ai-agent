package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.CalledToday
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.NewLines
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.SentText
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
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/**
 * PLAIN: a list, and the time stands before the name. SPOKEN: everything is drawn and only described. BESIDE: a wide page in a browser, where the
 * chat opens beside the list and only the name in a row can be pressed.
 */
private enum class Drawn { PLAIN, SPOKEN, BESIDE }

/** A made-up app for letters. [line] stands at the top of the list, and what is odd today happens to Runa. */
private class Dunlin(private val build: Drawn, private val odd: String = "", private val line: String = "Harbour", private val title: String = "Letters") : World() {
    class Said(val text: String, val mine: Boolean, val day: String, val at: String, val more: String = "")

    val went = ArrayList<String>()
    private val names = listOf("Joost", "Runa", "Emil", "Sanna", "Tibor", "Liv").filterNot { odd in setOf("gone", "put away") && it == "Runa" }
    private val said = (names + "Runa").associateWith { n ->
        val k = "JRESTL".indexOf(n[0])
        mutableListOf(Said("Tea?", true, "Yesterday", "8:10", "Delivered"), Said("maybe, ${k + 2} of us", false, "Yesterday", "1$k:02"))
    }
    private val drafts = HashMap<String, String>()
    private var page = "launcher"
    private var who: String? = null
    private var strip = odd == "attached"
    private val presses = HashMap<Int, () -> Unit>()

    init {
        if (odd == "edited") said.getValue("Runa") += Said("Tea?", true, "Today", "6:50", "Delivered, reworded")
        if (odd == "read") said.getValue("Runa") += Said("Tea?", true, "Today", "6:50", "Delivered")
    }

    private fun Int.does(what: () -> Unit) = also { presses[it] = what }

    private fun ScreenBuilder.words(t: String, box: Box) {
        if (build == Drawn.SPOKEN) node(Node(role = Role.TEXT, description = t, box = box)) else text(t, box = box)
    }

    override fun screen(now: Long): Screen {
        presses.clear()
        if (page == "launcher") return screen("com.home", title = "Home") { button("Dunlin").does { page = "home" } }
        return screen("org.dunlin", title = null, width = if (build == Drawn.BESIDE) 2000 else 1080) {
            when {
                build == Drawn.BESIDE -> group(role = Role.WEB, box = Box(0, 90, 2000, 2400)) {
                    list(box = Box(0, 260, 900, 2400)) { names.forEachIndexed { k, n -> beside(k, n) } }
                    words(title, Box(40, 100, 400, 170))
                    who?.let { chat(it, 1000) }
                }

                page == "home" -> home()

                page == "away" -> words("Runa", Box(280, 270, 900, 330)).also { button(description = "Runa, put away", box = Box(0, 260, 1080, 450)).does { open("Runa") } }

                else -> chat(who!!, 0)
            }
        }
    }

    private fun ScreenBuilder.beside(k: Int, n: String) {
        val top = 270 + k * 190
        val last = said.getValue(n).last()
        group(box = Box(0, top, 900, top + 180)) {
            button(n, role = Role.TEXT, box = Box(30, top + 10, 30 + n.length * 30, top + 70)).does { open(n) }
            text((if (last.mine) "You: " else "") + last.text, box = Box(30, top + 90, 700, top + 150))
            text(if (last.day == "Today") last.at else last.day, box = Box(720, top + 10, 890, top + 70))
        }
    }

    private fun ScreenBuilder.home() {
        words(title, Box(40, 100, 400, 170))
        words(line, Box(40, 180, 500, 230))
        if (odd == "put away") button("Put away", box = Box(700, 100, 1040, 220)).does { page = "away" }
        list(box = Box(0, 260, 1080, 2300)) {
            names.forEachIndexed { k, n ->
                val top = 270 + k * 190
                val last = said.getValue(n).last()
                val under = (if (last.mine) "You: " else "") + last.text
                val at = if (last.day == "Today") last.at else last.day
                if (build == Drawn.SPOKEN) {
                    button(description = "Letters with $n, last: $under, $at", box = Box(0, top, 1080, top + 180)).does { open(n) }
                } else {
                    row(box = Box(0, top, 1080, top + 180)) {
                        text(at, box = Box(30, top + 10, 250, top + 70))
                        text(n, box = Box(280, top + 10, 900, top + 70))
                        text(under, box = Box(280, top + 90, 900, top + 150))
                    }.does { open(n) }
                }
            }
        }
    }

    private fun open(n: String) {
        page = "chat"
        who = n
    }

    private fun ScreenBuilder.chat(n: String, dx: Int) {
        fun at(l: Int, t: Int, r: Int, b: Int) = Box(dx + l, t, dx + r, b)
        if (build != Drawn.BESIDE) icon("Back", box = at(10, 90, 130, 170)).does { page = "home" }
        words(if (odd == "two lines" && n == "Runa") "$n\nis choosing a hat" else n, at(160, 90, 800, 175))
        list(box = at(0, 260, 1000, 1900)) {
            var y = 270
            var day = ""
            for (s in said.getValue(n)) {
                if (s.day != day) words(s.day, at(430, y, 650, y + 40)).also { y += 50 }
                day = s.day
                val l = if (s.mine) 420 else 30
                val box = at(l, y, l + 560, y + 100)
                val who = if (s.mine) "You" else n
                if (build == Drawn.SPOKEN) words("$who: ${s.text}, ${s.at}, ${s.more}".trimEnd(',', ' '), box) else words("${s.text}\n${s.at} ${s.more}".trim(), box)
                y += 115
            }
        }
        if (strip && n == "Runa") {
            words("One drawing is with it", at(30, 2060, 600, 2120))
            icon("Away with it", box = at(900, 2055, 980, 2125)).does { strip = false }
        }
        field(hint = "Your words", text = drafts[n], box = at(40, 2160, 780, 2280))
        button("Send", box = at(800, 2160, 980, 2280)).does { sends(n) }
    }

    private fun sends(n: String) {
        val what = drafts.remove(n)?.takeIf { it.isNotEmpty() } ?: return
        if (strip && n == "Runa") went += "$n:drawing".also { strip = false }
        said.getValue(n) += Said(what, true, "Today", "7:15", "Delivered")
        went += "$n:$what"
    }

    /** The button to the place where her chat was put is on the page. */
    val hasAway get() = odd == "put away" && page == "home"

    fun tidy() {
        strip = false
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        when (a) {
            is Action.Open -> if (page == "launcher" || a.atStart) page = "home"
            Action.Back -> page = if (page == "chat" && build != Drawn.BESIDE) "home" else "launcher"
            is Action.Press -> presses[node]?.invoke()
            is Action.Write -> who?.let { drafts[it] = a.text }
            is Action.Enter -> who?.let(::sends)
            else -> Unit
        }
    }
}

/** Shows by hand how each of [friends] gets "Tea?", and lives a day with it. */
private class Seventh(private val build: Drawn, private val friends: List<String> = listOf("Joost", "Runa", "Emil"), private val byEnter: Boolean = false, line: String = "Harbour") {
    private val shown = Dunlin(build, line = line)
    private val raw = ArrayList<Raw>()
    private var now = 1_000L

    private fun see() {
        now += 300
        raw += RawScreen(now, shown.screen(now))
    }

    private fun tap(name: String) {
        now += 900
        val s = shown.screen(now)
        val look = Look(s)
        val n = s.nodes.indices.first { i ->
            look.visible(i) && s.nodes[i].clickable &&
                look.face(i).let { f -> f.name?.split(", ")?.first()?.removePrefix("Letters with ") == name || f.title == name || s.below(i).any { s.nodes[it].text == name } }
        }
        raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
        shown.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
        see()
    }

    private fun writes() {
        val s = shown.screen(now)
        val n = s.nodes.indices.first { s.nodes[it].editable }
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, "org.dunlin", n, "Tea?")
        now += 400
        shown.act(Action.Write(n, "Tea?"), s, n, now)
        see()
        if (!byEnter) return tap("Send")
        now += 700
        raw += RawTouch(now, TouchKind.OUTSIDE)
        raw += RawText(now + 100, "org.dunlin", n, "")
        shown.act(Action.Enter(n), shown.screen(now), n, now)
        see()
    }

    val task: Task

    init {
        see()
        shown.act(Action.Open("org.dunlin", atStart = false), shown.screen(now), null, now)
        see()
        for (f in friends) {
            tap(f)
            writes()
            now += 900
            see()
            if (build != Drawn.BESIDE && f != friends.last()) tap("Back")
        }
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("seventh"))
        val (s, g) = Groups.group(steps)
        task = Task("t", "Tea", s, g, salt = "seventh", hasRun = true)
        assertThat(shown.went).isEqualTo(friends.map { "$it:Tea?" })
    }

    inner class Day(val world: Dunlin, val phone: FakePhone, val asked: List<String>) {
        val result get() = checkNotNull(phone.result)
        val told get() = "$build, $result, asked $asked, went ${world.went}"

        fun isRight() {
            assertWithMessage(told).that(world.went).isEqualTo(friends.map { "$it:Tea?" })
            assertWithMessage(told).that(asked).isEmpty()
            assertWithMessage(told).that(result.notes).isEmpty()
            assertWithMessage(told).that(result).isInstanceOf(RunResult.Done::class.java)
        }
    }

    fun live(odd: String = "", line: String = "Harbour", title: String = "Letters", with: Task = task, answers: (Any, FakePhone, Dunlin) -> List<RunEvent>? = { _, _, _ -> null }): Day {
        val w = Dunlin(build, odd, line, title)
        val asked = ArrayList<String>()
        val p = FakePhone(w)
        p.onAsk = { q, phone -> asked.add(q::class.simpleName.orEmpty()).let { answers(q, phone, w) ?: listOf(RunEvent.Stop(phone.now)) } }
        p.onTurn = { t, phone -> asked.add("${t.reason}").let { answers(t, phone, w) ?: listOf(RunEvent.Stop(phone.now)) } }
        p.run(with, today = LocalDate.of(2026, 12, 26))
        return Day(w, p, asked)
    }
}

/** What the fifth exam with friends found, once more with an app of its own. */
class SeventhRoundTest {
    private fun said(q: Boolean, phone: FakePhone) = listOf(RunEvent.Answered(q, phone.now))

    @Test
    fun `nothing is odd`() {
        for (b in Drawn.entries) for (byEnter in listOf(false, true)) Seventh(b, byEnter = byEnter).live().isRight()
    }

    @Test
    fun `only the name in a row of a web page can be pressed, and it opens a chat beside the list`() {
        val t = Seventh(Drawn.BESIDE).task
        val picks = t.flat.map { it.step }.filter { it.mark?.row?.name in listOf("Joost", "Runa", "Emil") }
        assertThat(picks.map { it.kind }.toSet()).containsExactly(StepKind.PICK_IN_LIST)
        assertThat(t.flat.filter { it.step.kind == StepKind.TYPE }.map { it.step.person }).doesNotContain(null)
    }

    @Test
    fun `the chat of the one before stays open, and what belongs to the next one never goes there`() {
        for (b in listOf(Drawn.BESIDE, Drawn.PLAIN)) {
            val d = Seventh(b).live("gone")
            assertWithMessage(d.told).that(d.world.went.filter { it != "Joost:Tea?" && it != "Emil:Tea?" }).isEmpty()
            assertWithMessage(d.told).that(d.world.went.groupingBy { it }.eachCount().values.all { it == 1 }).isTrue()
            assertWithMessage(d.told).that(d.asked.isNotEmpty() || d.result.notes.isNotEmpty()).isTrue()
        }
    }

    @Test
    fun `another account is asked about once, and his yes is remembered`() {
        val s = Seventh(Drawn.PLAIN)
        val no = s.live(line = "Choir")
        assertThat(no.asked).containsExactly("OtherPlace")
        assertThat(no.world.went).isEmpty()
        val yes = s.live(line = "Choir") { _, p, _ -> said(true, p) }
        assertWithMessage(yes.told).that(yes.asked).containsExactly("OtherPlace")
        assertThat(yes.world.went).hasSize(3)
        s.live(line = "Choir", with = checkNotNull(yes.phone.saved)).isRight()
    }

    @Test
    fun `what is another word every day is no other account`() {
        val pairs = listOf(
            "online" to "offline",
            "3 new" to "5 new",
            "Friday" to "Saturday",
            "Good morning" to "Good evening",
            "18 February" to "19 February",
            "The harbour is closed until Monday" to "A new bridge for the old town",
            "Harbour" to "Connecting…",
            "9:05" to "10:12",
        )
        for ((then, today) in pairs) {
            Seventh(Drawn.PLAIN, line = then).live(line = today).let {
                assertWithMessage("$then, $today: ${it.told}").that(it.asked).isEmpty()
                assertThat(it.world.went).hasSize(3)
            }
        }
        assertThat(Seventh(Drawn.PLAIN).live(title = "Post").asked).doesNotContain("OtherPlace")
    }

    @Test
    fun `something new hangs at the field, and the app only describes it`() {
        for (b in listOf(Drawn.PLAIN, Drawn.SPOKEN)) {
            val d = Seventh(b).live("attached")
            assertWithMessage(d.told).that(d.world.went).containsExactly("Joost:Tea?")
            assertWithMessage(d.told).that(d.asked).hasSize(1)
        }
    }

    @Test
    fun `he tidies up, says go on, and is asked because his message still stands in the field`() {
        var turns = 0
        val d = Seventh(Drawn.PLAIN).live("attached") { q, p, w ->
            p.now += 2_000
            when {
                q is Question.DidItWork -> said(false, p)

                q !is RunEffect.YourTurn -> null

                turns++ == 0 -> {
                    w.tidy()
                    listOf(RunEvent.GoOn(p.now))
                }

                else -> listOf(p.user("Send"))
            }
        }
        assertWithMessage(d.told).that(d.asked).contains("DidItWork")
        assertWithMessage(d.told).that(d.world.went).isEqualTo(listOf("Joost:Tea?", "Runa:Tea?", "Emil:Tea?"))
        assertThat(d.result.notes).isEmpty()
    }

    @Test
    fun `the time before a name is no name`() {
        val names = Seventh(Drawn.PLAIN).task.flat.mapNotNull { it.step.mark?.row?.name }
        assertThat(names).containsExactly("Joost", "Runa", "Emil").inOrder()
        val s = screen {
            list(box = Box(0, 200, 1080, 2300)) {
                for ((k, at) in listOf("9:05", "Yesterday", "Tuesday", "18.02", "3").withIndex()) {
                    row(box = Box(0, 200 + k * 200, 1080, 380 + k * 200)) {
                        text(at, box = Box(20, 210 + k * 200, 200, 270 + k * 200))
                        text("Runa", box = Box(240, 210 + k * 200, 500, 270 + k * 200))
                        text("see you at 5:00", box = Box(240, 290 + k * 200, 700, 350 + k * 200))
                        if (at == "3") text("9:12", box = Box(900, 210 + k * 200, 1000, 270 + k * 200))
                    }
                }
            }
        }
        val l = Look(s)
        val list = s.nodes.indexOfFirst { it.role == Role.LIST }
        assertThat(l.rows(list).map { it.name }).containsExactly("Runa", "Runa", "Runa", "Runa", "Runa")
    }

    @Test
    fun `his message of today is known in one sentence and with a word behind it`() {
        for ((b, odd) in listOf(Drawn.SPOKEN to "read", Drawn.SPOKEN to "edited", Drawn.PLAIN to "edited", Drawn.PLAIN to "read")) {
            val d = Seventh(b).live(odd)
            assertWithMessage(d.told).that(d.asked).containsExactly("SentToday")
            assertWithMessage(d.told).that(d.world.went).containsExactly("Joost:Tea?")
        }
    }

    @Test
    fun `what she is doing on the second line of the title is no other name`() {
        Seventh(Drawn.PLAIN).live("two lines").isRight()
        fun chat(title: String) = Look(screen { text(title, box = Box(160, 90, 800, 200)).also { field(box = Box(40, 2160, 780, 2280)) } })
        assertThat(Persons.isOpen(chat("Runa\nis choosing a hat"), "Runa")).isTrue()
        for (t in listOf("Runa\nEmil, Sanna", "Runa Holm\nis choosing a hat")) assertWithMessage(t).that(Persons.isOpen(chat(t), "Runa")).isFalse()
    }

    @Test
    fun `whoever is taken from the results of a search got nothing yet`() {
        val raw = ArrayList<Raw>()
        fun found(typed: String?) = screen("org.dunlin") {
            field(hint = "A name", text = typed, box = Box(40, 100, 900, 200))
            // One result, one text, and what she wrote sounds like a button.
            if (typed != null) button("Runa\nYesterday\ncall you later", box = Box(0, 300, 1080, 480))
        }
        val chat = screen("org.dunlin") {
            text("Runa", box = Box(160, 90, 800, 170))
            field(hint = "Your words", box = Box(40, 2160, 780, 2280))
        }
        raw += RawScreen(1_000, screen("com.home", title = "Home") { button("Dunlin") })
        raw += RawScreen(2_000, found(null))
        raw += RawTouch(2_500, TouchKind.TAP, 100, 150)
        raw += RawText(3_000, "org.dunlin", 1, "Runa")
        raw += RawScreen(3_200, found("Runa"))
        raw += RawTouch(4_000, TouchKind.TAP, 500, 390)
        raw += RawScreen(4_500, chat)
        raw += RawScreen(6_000, chat)
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("seventh"))
        assertThat(steps.map { it.kind }).containsAtLeast(StepKind.TYPE, StepKind.PRESS).inOrder()
        assertThat(steps.filter { it.once || it.person != null }).isEmpty()
    }

    @Test
    fun `what the app writes in front of every name is no part of it`() {
        val s = screen {
            list(box = Box(0, 200, 1080, 2300)) {
                for ((k, n) in listOf("Joost", "Runa", "Emil", "Sanna").withIndex()) {
                    button(description = "Letters with $n, last: Tea?, 9:0$k", box = Box(0, 200 + k * 200, 1080, 380 + k * 200))
                }
            }
        }
        val rows = Look(s).rows(s.nodes.indexOfFirst { it.role == Role.LIST })
        assertThat(rows.map { it.own?.substringBefore(',') }).containsExactly("Joost", "Runa", "Emil", "Sanna").inOrder()
        assertThat(rows.map { r -> CalledToday.nameOf(r, "Runa") }[1]).isEqualTo("Runa")
        assertThat(rows.map { r -> CalledToday.nameOf(r, "Run") }).doesNotContain("Run")
    }

    @Test
    fun `the bar of a browser takes no message in any language, and a message above a field is not its name`() {
        val s = screen {
            field(hint = "Woran denkst du?", text = "dunlin.example", box = Box(20, 80, 900, 180))
            group(role = Role.WEB, box = Box(0, 200, 1080, 2400)) {
                text("see you\n9:05", box = Box(400, 2050, 1000, 2140))
                field(box = Box(40, 2160, 780, 2280))
            }
        }
        val l = Look(s)
        val (bar, field) = s.nodes.indices.filter { s.nodes[it].editable }
        assertThat(SentText.isSearch(l, bar)).isTrue()
        assertThat(SentText.isSearch(l, field)).isFalse()
        assertThat(l.face(field).label).isNull()
    }

    @Test
    fun `whom he looks for is no step to somebody, and a group never begins in the chat of the one before`() {
        val s = Seventh(Drawn.PLAIN)
        for (g in s.task.groups) assertThat(g.members.map { it.name }).containsExactlyElementsIn(listOf("Joost", "Runa", "Emil").takeLast(g.members.size)).inOrder()
        assertThat(s.live().result.notes).isEmpty()
    }

    @Test
    fun `he opens the place where her chat was put, and that place is not her chat`() {
        val d = Seventh(Drawn.PLAIN).live("put away") { q, p, w ->
            p.now += 2_000
            if (q is Question.DidItWork || !w.hasAway) null else listOf(p.user("Put away"))
        }
        // Whatever becomes of her: she gets it or is named, and nobody gets it twice or for her.
        assertWithMessage(d.told).that(d.world.went.filter { it != "Runa:Tea?" }).isEqualTo(listOf("Joost:Tea?", "Emil:Tea?"))
        assertWithMessage(d.told).that(d.world.went.count { "Runa" in it } == 1 || d.result.notes.any { "Runa" in "$it" }).isTrue()
    }

    @Test
    fun `what people wrote stands at an hour, and a line that comes up below does not`() {
        val s = screen {
            for ((k, m) in listOf("tea at my place", "not sent, I think", "and you").withIndex()) {
                text(m, box = Box(40, 400 + k * 200, 700, 460 + k * 200))
                text("9:0$k", box = Box(40, 470 + k * 200, 160, 510 + k * 200))
            }
            text("Not sent", box = Box(300, 1900, 780, 1960))
        }
        val l = Look(s)
        fun at(t: String) = s.nodes.indexOfFirst { it.text == t }
        for (m in listOf("tea at my place", "not sent, I think", "and you")) assertThat(NewLines.isInTalk(l, at(m))).isTrue()
        assertThat(NewLines.isInTalk(l, at("Not sent"))).isFalse()
    }
}
