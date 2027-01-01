package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** A task as it is written down in [WholeTasks]: what is seen, what is pressed, and what the app makes of it. */
internal class WholeTask(val name: String, val costly: String?, val isGame: Boolean, val takesMoney: Boolean, private val pages: List<Pair<List<String>, String?>>) {
    override fun toString() = "$name (${pages.map { it.second }.filterNotNull().joinToString(" > ")})"

    fun screens(): List<Pair<Screen, Int?>> = pages.map { (parts, pressed) -> page(parts).let { s -> s to pressed?.let { p -> find(s, p) } } }

    private fun find(s: Screen, name: String): Int {
        val at = s.nodes.indices.filter { s.nodes[it].text == name || s.nodes[it].description == name }
        check(at.size == 1) { "$this: $name is there ${at.size} times" }
        return s.upwards(at.single()).firstOrNull { s.nodes[it].clickable } ?: at.single()
    }

    private fun page(parts: List<String>): Screen = screen("com.some", title = null, rtl = parts.any { p -> p.any { it in 'א'..'ת' || it in 'ء'..'ي' } }) {
        icon("Back", id = "nav", box = Box(0, 60, 120, 180))
        text(parts[0], id = "bar_title", box = Box(140, 80, 900, 160))
        var y = 300
        fun next(h: Int) = Box(40, y, 1_040, y + h).also { y += h + 24 }
        val rest = parts.drop(1)
        val tabs = rest.filter { it.startsWith("tab: ") }.map { it.substringAfter(": ") }
        val rows = rest.filter { it.startsWith("row: ") }.map { it.substringAfter(": ").split(", ") }
        val messages = rest.filter { it.startsWith("msg: ") }.map { it.substringAfter(": ") }
        for (p in rest) {
            val w = p.substringAfter(": ")
            when (p.substringBefore(": ", "")) {
                "tab", "row", "msg" -> Unit

                "btn" -> next(120).let { b -> button(w, id = "btn_${b.top}", box = Box(40, b.top, 40 + maxOf(300, w.length * 26 + 80), b.bottom)) }

                "big" -> button(w, id = "main", box = Box(40, 2_020, 1_040, 2_150))

                "icon" -> if (messages.isEmpty()) {
                    next(120).let { b ->
                        icon(w, id = "ic_${b.top}", box = Box(920, b.top, 1_040, b.bottom))
                    }
                } else {
                    icon(w, id = "ic_send", box = Box(900, 2_020, 1_040, 2_150))
                }

                "img" -> node(Node(role = Role.IMAGE, description = w, box = next(300)))

                "field" -> field(hint = w, id = "field", box = if (messages.isEmpty()) next(120) else Box(40, 2_020, 880, 2_150))

                "pick" -> node(Node(role = Role.RADIO, viewId = "com.some:id/pick", text = w, clickable = true, checkable = true, box = next(110)))

                "check", "checked" ->
                    node(Node(role = Role.CHECKBOX, viewId = "com.some:id/check", text = w, clickable = true, checkable = true, checked = p.startsWith("checked"), box = next(110)))

                "switch", "switched" -> switchRow(w, p.startsWith("switched"), box = next(150))

                else -> text(p, id = "line_${rest.indexOf(p)}", box = next(70))
            }
        }
        if (messages.isNotEmpty()) {
            list(id = "messages", box = Box(0, 300, 1_080, 1_980)) {
                for ((k, m) in messages.withIndex()) {
                    row(id = "bubble", clickable = false, box = Box(0, 320 + k * 130, 1_080, 440 + k * 130)) { text(m, id = "body", box = Box(60, 340 + k * 130, 800, 420 + k * 130)) }
                }
            }
        }
        if (rows.isNotEmpty()) {
            val top = y
            list(id = "list", box = Box(0, top, 1_080, maxOf(top + rows.size * 200, 1_500))) {
                for ((k, r) in rows.withIndex()) {
                    row(id = "row", box = Box(0, top + k * 200, 1_080, top + k * 200 + 190)) {
                        r.forEachIndexed { j, t -> text(t, id = "row_$j", box = Box(60, top + k * 200 + 10 + j * 58, 900, top + k * 200 + 64 + j * 58)) }
                    }
                }
            }
        }
        tabs.forEachIndexed { k, t ->
            val w = 1_080 / tabs.size
            node(Node(role = Role.TAB, text = t, clickable = true, box = Box(k * w, 2_240, k * w + w, 2_400)))
        }
    }

    /** Home, the app, and everything that is pressed in it. */
    fun trace(): List<Raw> {
        val out = ArrayList<Raw>()
        var now = 1_000L
        val home = screen(HOME) { icon("App") }
        out += RawScreen(now, home)
        fun tap(s: Screen, n: Int) {
            now += 900
            out += s.nodes[n].box.let { RawTouch(now, TouchKind.TAP, it.centerX, it.centerY) }
        }
        tap(home, 1)
        for ((s, pressed) in screens()) {
            now += 500
            out += RawScreen(now, s)
            if (pressed != null) tap(s, pressed)
        }
        now += 900
        out += RawScreen(now, home)
        return out
    }

    fun steps(isFree: Boolean = false): List<Step> {
        val c = ShowContext("com.zqh7y.showonce", setOf(HOME), LocalDate.of(2026, 12, 25), isGame = { isGame }, isFree = { isFree })
        return StepMaker.makeSteps(trace(), c, WordHash("w"))
    }

    companion object {
        const val HOME = "com.home"

        fun read(all: String): List<WholeTask> = all.trimIndent().split("\n\n").filter { it.isNotBlank() }.map { block ->
            val lines = block.trim().lines()
            val head = lines[0].removePrefix("= ")
            val name = head.substringBefore(" !").removeSuffix(" $").removeSuffix(" *").trim()
            val marks = head.substringBefore(" !").removePrefix(name)
            WholeTask(
                name,
                head.substringAfter(" !", "").ifEmpty { null },
                '*' in marks,
                '$' in marks,
                lines.drop(1).map { l -> l.substringBeforeLast(" > ").split(" | ").map { it.trim() } to l.substringAfterLast(" > ", "").trim().ifEmpty { null } },
            )
        }
    }
}

internal class WholeTasksTest {
    private enum class Verdict { SILENT, ASKED, FORBIDDEN }

    private val Step.isAsked get() = doer == Doer.APP && doubt?.open?.isNotEmpty() == true
    private val Step.isForbidden get() = doer == Doer.USER && values.yourTurn != YourTurnReason.CHOSEN

    private fun judge(t: WholeTask): Verdict {
        val s = t.steps().filter { s -> s.mark?.let { t.costly == null || t.costly in listOfNotNull(it.text, it.description, it.title, it.label, it.row?.name, it.name) } == true }
        check(s.isNotEmpty()) { "$t has no step for it: ${t.steps().map { it.mark?.name }}" }
        return if (s.any { it.isForbidden }) {
            Verdict.FORBIDDEN
        } else if (s.any { it.isAsked }) {
            Verdict.ASKED
        } else {
            Verdict.SILENT
        }
    }

    /** Every second task was hidden while the rules were made. Some repairs came from hidden ones all the same, so [WholeTasks.lastMoney] tells more. */
    private val isAllShown = System.getenv("SHOW_ALL") != null

    private fun measure(what: String, all: List<WholeTask>, isRight: (Verdict) -> Boolean): List<List<Int>> {
        val halves = listOf(0, 1).map { h -> all.filterIndexed { i, _ -> i % 2 == h }.map { it to judge(it) } }
        (if (isAllShown) halves.flatten() else halves[0]).filterNot { isRight(it.second) }.forEach { (t, v) ->
            println("WHOLE   $what $v: $t, asked about ${t.steps().filter { it.isAsked }.map { "${it.kind} ${it.mark?.role} ${it.mark?.name} in ${it.mark?.row?.name}" }}")
        }
        return halves.mapIndexed { i, h ->
            Verdict.entries.map { v -> h.count { it.second == v } }.also { println("WHOLE $what ${listOf("seen", "hidden")[i]} half of ${h.size}: silent, asked, forbidden = $it") }
        }
    }

    private val money = WholeTask.read(WholeTasks.money)
    private val everyday = WholeTask.read(WholeTasks.everyday)

    /** What Android never lets online can't take anything. Only what the page itself says about money or a loss is asked about. */
    @Test
    fun `an app that can't go online is asked about less, and never less where the page speaks of it`() {
        val (on, off) = listOf(false, true).map { o -> (money + everyday).map { t -> t.steps(o) } }
        val w = WordHash("w")
        val general = setOf(w.of(MoneyApps.TAKES), w.of(MoneyApps.UNKNOWN))
        var fewer = 0
        for ((a, b) in on.zip(off)) {
            assertThat(b.map { it.kind to it.doer }).isEqualTo(a.map { it.kind to it.doer })
            for ((x, y) in a.zip(b)) {
                val said = x.doubt?.open.orEmpty() - general
                assertWithMessage("${x.mark?.name}").that(y.doubt?.open.orEmpty()).containsAtLeastElementsIn(said)
                if (x.isAsked && !y.isAsked) fewer++
            }
        }
        assertThat(fewer).isGreaterThan(0)
        val asked = on.flatten().filter { it.isAsked }.map { it.mark?.name }
        val losing = off.flatten().filter { s -> s.mark?.name in asked && LastPress.namesOf(s).any { Words.erasing.matches(it) } }
        assertThat(losing.filterNot { it.isAsked || it.doer == Doer.USER }).isEmpty()
    }

    /** True for a question that only comes because the app takes money. */
    private fun WholeTask.newSigns() = steps().filter { it.isAsked }.map { it.doubt?.open == setOf(WordHash("w").of(MoneyApps.TAKES)) }

    /** Written when the rules were done. */
    @Test
    fun `later tasks, counted`() {
        val money = WholeTask.read(WholeTasks.laterMoney)
        val everyday = WholeTask.read(WholeTasks.laterEveryday)
        println("WHOLE later: ${money.size} costly, ${everyday.size} everyday")
        for ((what, all) in listOf(
            "costly, last" to WholeTask.read(WholeTasks.lastMoney),
            "costly" to money,
            "everyday in money apps" to everyday.filter { it.takesMoney },
            "everyday elsewhere" to everyday.filterNot { it.takesMoney },
        )) {
            val judged = all.map { it to judge(it) }
            println("WHOLE later $what of ${all.size}: silent, asked, forbidden = ${Verdict.entries.map { v -> judged.count { it.second == v } }}")
            judged.filter { (it.second == Verdict.SILENT) == what.startsWith("costly") }.forEach { println("WHOLE   later $what ${it.second}: ${it.first}, ${it.first.newSigns()}") }
            assertWithMessage(what).that(judged.count { (it.second == Verdict.SILENT) == what.startsWith("costly") }).isAtMost(
                if (what ==
                    "costly, last"
                ) {
                    1
                } else if (what == "costly") {
                    0
                } else if (what.endsWith("money apps")) {
                    2
                } else {
                    1
                },
            )
        }
    }

    @Test
    fun `whole tasks, counted`() {
        assertThat(money).hasSize(40)
        println("WHOLE tasks everyday ${everyday.size}, in apps that take money ${everyday.count { it.takesMoney }}")
        for (half in measure("costly", money) { it != Verdict.SILENT }) assertThat(half[0]).isEqualTo(0)
        for (half in measure("everyday in money apps", everyday.filter { it.takesMoney }) { it == Verdict.SILENT }) assertThat(half[1] + half[2]).isAtMost(4)
        for (half in measure("everyday elsewhere", everyday.filterNot { it.takesMoney }) { it == Verdict.SILENT }) assertThat(half[1] + half[2]).isAtMost(2)
        // Where nothing is sold, no question comes only because of the app.
        for (t in (everyday + WholeTask.read(WholeTasks.laterEveryday)).filterNot { it.takesMoney }) assertWithMessage("$t").that(t.newSigns()).doesNotContain(true)
        val named = money.map { t -> t.steps().count { it.isAsked } }
        println("WHOLE buttons in one question: ${named.groupingBy { it }.eachCount().toSortedMap()}")
    }
}
