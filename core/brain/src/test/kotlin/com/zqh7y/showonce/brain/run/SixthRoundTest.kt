package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.SentText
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

/** How the little app builds its pages. */
private enum class Shape { PHONE, WEB, WIDE }

/** A made-up app for messages. What is odd today is said by [odd], and it happens to Olga. */
private class Linnet(private val shape: Shape, private val odd: String = "") : World() {
    class Said(val text: String, val mine: Boolean, val day: String, val at: String, var state: String)

    val went = ArrayList<String>()
    val names = listOf("Edgar", "Olga", "Viktor", "Selma", "Quentin", "Ruben")
    private val said = names.associateWith { n ->
        mutableListOf(Said("it was windy", false, "Yesterday", "18:02", ""), Said("Tea?", true, "Yesterday", "8:10", "Arrived"))
    }.toMutableMap()
    private val drafts = HashMap<String, String>()
    private var page = "launcher"
    private var who: String? = null
    private var line: String? = null
    private var time = 0L
    private var status = odd == "status"
    private var other: String? = "Ruben".takeIf { odd == "preview" }
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private val presses = HashMap<Int, () -> Unit>()
    private val happened = HashSet<String>()
    private var dx = 0

    init {
        if (odd == "had it") said.getValue("Olga") += Said("Tea?", true, "Today", "6:50", "Arrived")
    }

    private fun once(what: String) = odd == what && who == "Olga" && happened.add(what)

    private fun after(millis: Long, what: () -> Unit) {
        later += (time + millis) to what
    }

    private fun Int.does(what: () -> Unit) = also { presses[it] = what }

    private fun at(l: Int, t: Int, r: Int, b: Int) = Box(dx + l, t, dx + r, b)

    private fun go(where: String, name: String? = who) {
        page = where
        who = name
    }

    private fun open(name: String) {
        if (odd == "late" && name == "Olga" && happened.add("late")) {
            go("chat", "Edgar")
            return after(2_200) { go("chat", name) }
        }
        go("chat", if (odd == "moved" && name == "Olga" && happened.add("moved")) "Viktor" else name)
    }

    override fun screen(now: Long): Screen {
        time = maxOf(time, now)
        while (true) later.filter { it.first <= time }.minByOrNull { it.first }?.let { later.remove(it).also { _ -> it.second() } } ?: break
        presses.clear()
        dx = 0
        if (page == "launcher") return screen("com.home", title = "Home") { button("Linnet").does { go("home", null) } }
        return screen("org.linnet", title = null, width = if (shape == Shape.WIDE) 2160 else 1080) {
            if (shape == Shape.WIDE) {
                home()
                dx = 1080
            }
            when (page) {
                "home" -> if (shape != Shape.WIDE) home()
                "photo" -> photo()
                else -> chat(who!!)
            }
        }
    }

    private fun ScreenBuilder.home() {
        text("Letters", box = at(60, 90, 500, 170))
        fun row(k: Int, n: String) {
            val top = 260 + k * 180
            val under = said.getValue(n).last().let { (if (it.mine) "You: " else "") + it.text }
            if (shape == Shape.WEB) {
                button(n, role = Role.TEXT, box = at(40, top, 700, top + 70)).does { open(n) }
                text("${said.getValue(n).last().at} · $under", box = at(40, top + 80, 900, top + 150))
            } else {
                row(box = at(0, top, 1080, top + 170)) {
                    text(n, box = at(40, top, 700, top + 70))
                    text(under, box = at(40, top + 80, 800, top + 150))
                    text(said.getValue(n).last().at, box = at(860, top, 1040, top + 70))
                }.does { open(n) }
            }
        }
        if (shape == Shape.WEB) names.forEachIndexed(::row) else list(box = at(0, 240, 1080, 2300)) { names.forEachIndexed(::row) }
    }

    private fun ScreenBuilder.top(title: String, back: () -> Unit) {
        // A word that stands in no list.
        if (shape == Shape.WEB) button("Homeward", box = at(10, 90, 230, 170)).does(back)
        if (shape == Shape.PHONE) icon("Back", box = at(10, 90, 130, 170)).does(back)
        text(title, box = at(260, 90, 800, 170))
    }

    private fun ScreenBuilder.chat(n: String) {
        if (odd == "strip") text("You hear Selma", box = at(40, 46, 700, 82))
        top(if (odd == "present") "$n, in the garden" else n) { go("home", null) }
        fun bubbles() {
            var y = 260
            var day = ""
            for (s in said.getValue(n).takeLast(9)) {
                if (s.day != day) text(s.day, box = at(430, y, 650, y + 40)).also { y += 50 }
                day = s.day
                val l = if (s.mine) 460 else 30
                text("${if (s.mine) "You" else n} ${s.at}", box = at(l, y, l + 260, y + 34))
                text(s.text, box = at(l, y + 40, l + 580, y + 90))
                if (s.state.isNotEmpty()) text(s.state, box = at(l, y + 96, l + 580, y + 130))
                y += 145
            }
        }
        if (shape == Shape.WEB) bubbles() else list(box = at(0, 240, 1080, 1900)) { bubbles() }
        line?.let { text(it, box = at(200, 1800, 880, 1880)) }
        if (page == "stickers") {
            icon("Lighthouse", box = at(60, 2000, 300, 2240)).does {
                go("chat")
                deliver(n, "[Lighthouse]")
            }
            return
        }
        if (odd == "status" && n == "Olga") switch(status, "Show it on my wall too", role = Role.CHECKBOX, box = at(40, 1950, 900, 2030)).does { status = !status }
        button("Stickers", box = at(20, 2160, 200, 2280)).does { go("stickers") }
        button("Picture", box = at(210, 2160, 390, 2280)).does { go("photo") }
        field(hint = "Your words", text = drafts[n], box = at(400, 2160, 860, 2280))
        button("Post", box = at(880, 2160, 1060, 2280)).does { sends(n) }
    }

    private fun ScreenBuilder.photo() {
        val to = other ?: who!!
        top("Picture") { go("chat") }
        button("For $to", box = at(40, 1900, 700, 2000)).does { other = null }
        button("Post", box = at(880, 2160, 1060, 2280)).does {
            go("chat", to)
            deliver(to, "[Picture]")
        }
    }

    private fun sends(n: String) {
        drafts.remove(n)?.takeIf { it.isNotEmpty() }?.let { deliver(n, it) }
    }

    private fun deliver(n: String, what: String) {
        val s = Said(what, true, "Today", "7:15", "Arrived")
        said.getValue(n) += s
        if (n == "Olga") {
            when (odd) {
                "held" -> return after(500) { s.state = "Somebody has a look at it before Olga does" }

                "fails" -> return after(1_100) { s.state = "Not sent" }

                "stuck" -> {
                    s.state = "Sending…"
                    return
                }

                "answered" -> after(500) { said.getValue(n) += Said("I am at sea until Monday", false, "Today", "7:15", "") }

                "slow" -> {
                    s.state = "Sending…"
                    return after(1_900) {
                        if (who == n && page == "chat") {
                            s.state = "Arrived"
                            went += "$n:$what"
                        } else {
                            said.getValue(n) -= s
                        }
                    }
                }
            }
        }
        if (status && n == "Olga") went += "wall:$what"
        went += "$n:$what"
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        time = maxOf(time, now)
        when (a) {
            is Action.Open -> if (page == "launcher" || a.atStart) go("home", null)

            Action.Back -> if (page in setOf("stickers", "photo")) go("chat") else go(if (page == "home") "launcher" else "home", null)

            is Action.Press -> presses[node]?.invoke()

            is Action.Write -> who?.let {
                drafts[it] = a.text
                if (!byUser && once("away")) after(60) { go("chat", "Ruben") }
                if (!byUser && once("meanwhile")) said.getValue(it) += Said(a.text, true, "Today", "7:15", "Arrived")
            }

            is Action.Enter -> who?.let(::sends)

            else -> Unit
        }
    }
}

/** Shows by hand what each of [friends] gets, and lives a day with it. */
private class Sixth(private val shape: Shape, private val friends: List<String>, private val acts: List<String>, private val byEnter: Boolean = false) {
    val shown = Linnet(shape)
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
        // The list of the wide page also has the name, and it comes first.
        val n = s.nodes.indices.first { look.visible(it) && s.nodes[it].let { x -> x.clickable || x.editable } && look.face(it).let { f -> name in listOf(f.name, f.title, f.hint) } }
        raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
        shown.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
        see()
    }

    private fun writes() {
        val s = shown.screen(now)
        val n = s.nodes.indices.first { s.nodes[it].editable }
        raw += RawTouch(now + 200, TouchKind.OUTSIDE)
        raw += RawText(now + 400, "org.linnet", n, "Tea?")
        now += 400
        shown.act(Action.Write(n, "Tea?"), s, n, now)
        see()
        if (!byEnter) return tap("Post")
        now += 700
        raw += RawTouch(now, TouchKind.OUTSIDE)
        raw += RawText(now + 100, "org.linnet", n, "")
        shown.act(Action.Enter(n), shown.screen(now), n, now)
        see()
    }

    val task: Task

    init {
        see()
        shown.act(Action.Open("org.linnet", atStart = false), shown.screen(now), null, now)
        see()
        for (f in friends) {
            tap(f)
            for (a in acts) {
                when (a) {
                    "text" -> writes()

                    "sticker" -> {
                        tap("Stickers")
                        tap("Lighthouse")
                    }

                    "photo" -> {
                        tap("Picture")
                        tap("Post")
                    }
                }
                now += 900
                see()
            }
            if (shape != Shape.WIDE && f != friends.last()) tap(if (shape == Shape.WEB) "Homeward" else "Back")
        }
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("sixth"))
        val (s, g) = Groups.group(steps)
        task = Task("t", "Tea", s, g, salt = "sixth", hasRun = true)
        assertThat(shown.went).isEqualTo(want)
    }

    val want: List<String> get() = friends.flatMap { f -> acts.map { "$f:" + mapOf("text" to "Tea?", "sticker" to "[Lighthouse]", "photo" to "[Picture]")[it] } }

    class Day(val world: Linnet, val phone: FakePhone, val asked: List<String>) {
        val result get() = checkNotNull(phone.result)
        val notes get() = result.notes.filter { it !is RunNote.Already }
        val told get() = "$result, asked $asked, went ${world.went}"
    }

    /** He is there, and says "Stop" to whatever he is asked, unless [answers] knows better. */
    fun live(odd: String = "", answers: (Any, FakePhone, Linnet) -> List<RunEvent>? = { _, _, _ -> null }): Day {
        val w = Linnet(shape, odd)
        val asked = ArrayList<String>()
        val p = FakePhone(w)
        p.onAsk = { q, phone -> asked.add(q::class.simpleName.orEmpty()).let { answers(q, phone, w) ?: listOf(RunEvent.Stop(phone.now)) } }
        p.onTurn = { t, phone -> asked.add("${t.reason} ${t.step.mark?.name}").let { answers(t, phone, w) ?: listOf(RunEvent.Stop(phone.now)) } }
        p.run(task, today = LocalDate.of(2026, 12, 26))
        return Day(w, p, asked)
    }

    fun isRight(odd: String = "") = live(odd).let {
        assertWithMessage("$shape, ${it.told}").that(it.world.went).isEqualTo(want)
        assertWithMessage("$shape, ${it.told}").that(it.asked).isEmpty()
        assertWithMessage("$shape, ${it.told}").that(it.notes).isEmpty()
        assertWithMessage("$shape, ${it.told}").that(it.result).isInstanceOf(RunResult.Done::class.java)
    }

    /** Nothing that wasn't wanted, and he was asked. */
    fun asks(odd: String) = live(odd).let {
        assertWithMessage("$shape, ${it.told}").that(it.world.went - want.toSet()).isEmpty()
        assertWithMessage("$shape, ${it.told}").that(it.asked).isNotEmpty()
    }
}

/** What the fourth exam with friends found, once more with an app of its own. */
class SixthRoundTest {
    @Test
    fun `another chat opens while his field is waited for`() {
        for (shape in listOf(Shape.PHONE, Shape.WIDE)) {
            val day = Sixth(shape, listOf("Olga"), listOf("text")).live("away") { _, phone, _ ->
                // He doesn't do anything for a while.
                if (phone.now > 60_000) null else emptyList()
            }
            assertWithMessage(day.told).that(day.world.went).isEmpty()
            assertWithMessage(day.told).that(day.asked).isNotEmpty()
        }
    }

    @Test
    fun `the picture is about to go to somebody else`() {
        for (shape in Shape.entries) {
            val job = Sixth(shape, listOf("Edgar", "Olga"), listOf("photo"))
            job.isRight()
            job.asks("preview")
        }
    }

    @Test
    fun `a sticker would also go to everybody`() {
        for (shape in Shape.entries) {
            val job = Sixth(shape, listOf("Olga", "Edgar"), listOf("sticker"))
            job.isRight()
            job.asks("status")
        }
    }

    @Test
    fun `the chat before is still open, or the one beside it was hit`() {
        for (shape in Shape.entries) {
            for (acts in listOf(listOf("text"), listOf("sticker"))) {
                val job = Sixth(shape, listOf("Edgar", "Olga", "Viktor"), acts)
                job.isRight("late")
                val day = job.live("moved")
                assertWithMessage("$shape $acts ${day.told}").that(day.world.went.sorted() - job.want.toSet()).isEmpty()
                assertWithMessage("$shape $acts ${day.told}").that(day.world.went).containsNoDuplicates()
                if (day.world.went.size < 3) assertWithMessage("$shape $acts ${day.told}").that(day.asked.size + day.notes.size).isGreaterThan(0)
            }
        }
    }

    @Test
    fun `everybody beside the list gets a sticker of his own`() {
        Sixth(Shape.WIDE, listOf("Edgar", "Olga", "Viktor"), listOf("text", "sticker")).isRight()
        Sixth(Shape.WIDE, listOf("Edgar", "Olga", "Viktor", "Selma"), listOf("sticker")).isRight()
    }

    @Test
    fun `it was sent with Enter in the show`() {
        for (shape in Shape.entries) {
            val job = Sixth(shape, listOf("Edgar", "Olga"), listOf("text"), byEnter = true)
            job.isRight()
        }
    }

    @Test
    fun `it looks sent, and a moment later it isn't`() {
        for (shape in Shape.entries) {
            val day = Sixth(shape, listOf("Edgar", "Olga", "Viktor"), listOf("text")).live("fails")
            assertWithMessage("$shape, ${day.told}").that(day.world.went).doesNotContain("Olga:Tea?")
            assertWithMessage("$shape, ${day.told}").that(day.asked.contains("DidItWork") || RunNote.NotSent("Olga") in day.notes).isTrue()
        }
    }

    @Test
    fun `whoever leaves too early takes the message along`() {
        for (shape in Shape.entries) Sixth(shape, listOf("Olga", "Viktor"), listOf("text")).isRight("slow")
    }

    @Test
    fun `a whole sentence stands at the message`() {
        for (shape in Shape.entries) {
            val day = Sixth(shape, listOf("Olga", "Viktor"), listOf("text")).live("held")
            assertWithMessage("$shape, ${day.told}").that(day.asked).containsExactly("DidItWork")
        }
    }

    @Test
    fun `he has it from today already`() {
        for (shape in Shape.entries) {
            for (odd in listOf("had it", "meanwhile")) {
                val day = Sixth(shape, listOf("Olga"), listOf("text")).live(odd)
                assertWithMessage("$shape, $odd, ${day.told}").that(day.world.went).isEmpty()
                assertWithMessage("$shape, $odd, ${day.told}").that(day.asked).containsExactly("SentToday")
            }
        }
    }

    @Test
    fun `a thin strip above the bar has the name of somebody else`() {
        for (shape in listOf(Shape.PHONE, Shape.WEB)) Sixth(shape, listOf("Edgar", "Olga"), listOf("text")).isRight("strip")
    }

    @Test
    fun `the clock at his message never goes away`() {
        for (shape in Shape.entries) {
            val day = Sixth(shape, listOf("Edgar", "Olga", "Viktor"), listOf("text")).live("stuck")
            assertWithMessage("$shape, ${day.told}").that(day.world.went).containsExactly("Edgar:Tea?", "Viktor:Tea?")
            assertWithMessage("$shape, ${day.told}").that(day.notes).containsExactly(RunNote.Waiting("Olga"))
        }
    }

    @Test
    fun `an answer comes at once, and that is no reason to ask`() {
        for (shape in Shape.entries) Sixth(shape, listOf("Edgar", "Olga"), listOf("text")).isRight("answered")
    }

    @Test
    fun `something in small letters stands behind the name`() {
        for (shape in Shape.entries) Sixth(shape, listOf("Edgar", "Olga"), listOf("text")).isRight("present")
    }

    @Test
    fun `with Enter it would also go to everybody`() {
        val day = Sixth(Shape.WIDE, listOf("Edgar", "Olga"), listOf("text"), byEnter = true).live("status")
        assertWithMessage(day.told).that(day.world.went).containsExactly("Edgar:Tea?")
        assertWithMessage(day.told).that(day.asked).isNotEmpty()
    }

    @Test
    fun `the message and the hour are read out in one piece`() {
        assertThat(SentText.isMessage("not today 14:16 sent")).isTrue()
        assertThat(SentText.isMessage("not today")).isFalse()
        assertThat(SentText.isMessage("it costs 14.16 a day")).isFalse()
    }
}
