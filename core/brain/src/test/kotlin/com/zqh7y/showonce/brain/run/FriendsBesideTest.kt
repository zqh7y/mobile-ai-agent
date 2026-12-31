package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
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

/** On a tablet the list of friends stays beside the chat. With [waves] there is no chat, only a button in every row. */
private class Quay(val waves: Boolean) : World() {
    val got = ArrayList<Pair<String, String>>()

    /** So long after this chat was opened another one comes up in its place, because he reads on a computer. Once. */
    var follows: String? = null
    var followsAfter = 0L
    var now = 0L
    private var isOpen = false
    private var who: String? = null
    private var openedAt = 0L
    private var draft = ""
    private val lines = names.associateWith { n -> arrayListOf("hello from $n" to false, "lamp is lit" to true) }
    private val presses = HashMap<Int, () -> Unit>()
    private var field = -1

    private fun Int.does(what: () -> Unit) = also { presses[it] = what }

    private fun open(n: String) {
        who = n
        openedAt = now
        draft = ""
    }

    override fun screen(now: Long): Screen {
        this.now = now
        if (who != null && who == follows && now - openedAt >= followsAfter) {
            follows = null
            open(names.last())
        }
        presses.clear()
        field = -1
        if (!isOpen) return screen("com.home", title = "Home") { button("Quay") }
        return screen("org.quay", title = null, width = 2200) {
            text("Quay", box = Box(40, 90, 440, 160))
            list("people", box = Box(0, 230, 1080, 2390)) { names.forEachIndexed { k, n -> friend(k, n) } }
            if (!waves) who?.let { chat(it) } ?: text("Nothing is open", box = Box(1400, 1000, 1900, 1100))
        }
    }

    private fun ScreenBuilder.friend(k: Int, n: String) {
        val y = 240 + k * 200
        if (waves) {
            row(box = Box(0, y, 1080, y + 190), clickable = false) {
                text(n, box = Box(180, y + 20, 700, y + 90))
                button("Wave", box = Box(800, y + 30, 1050, y + 150)).does { got += n to "wave" }
            }
        } else {
            row(box = Box(0, y, 1080, y + 190)) { text(n, box = Box(180, y + 20, 700, y + 90)) }.does { open(n) }
        }
    }

    private fun ScreenBuilder.chat(n: String) {
        text(n, box = Box(1140, 90, 1800, 160))
        list("talk", box = Box(1090, 230, 2190, 2200)) {
            lines.getValue(n).forEachIndexed { k, (t, isMine) ->
                val x = if (isMine) 1600 else 1120
                text(t, box = Box(x, 240 + k * 130, x + 520, 300 + k * 130))
                text("9:0$k", box = Box(x, 305 + k * 130, x + 200, 350 + k * 130))
            }
        }
        field = field("Write here", null, draft.ifEmpty { null }, box = Box(1140, 2220, 1900, 2340))
        button("Send", box = Box(1950, 2220, 2150, 2340)).does {
            if (draft.isEmpty()) return@does
            got += n to draft
            lines.getValue(n) += draft to true
            draft = ""
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        when (a) {
            is Action.Open -> isOpen = true
            is Action.Press -> presses[node]?.invoke()
            is Action.Write -> draft = a.text
            else -> Unit
        }
    }

    fun tapped(name: String, of: String?, now: Long): Pair<Screen, Int> {
        val s = screen(now)
        val l = Look(s)
        val n = s.nodes.indices.first { i ->
            i in presses && (l.face(i).name == name || s.nodes.any { it.parent == i && it.text == name }) &&
                (of == null || l.rowOf(i)?.second?.let { r -> s.below(r).any { s.nodes[it].text == of } } == true)
        }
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

/** What he shows on a wide page, and what went out before the phone died. */
class FriendsBesideTest {
    private fun show(waves: Boolean): Task {
        val app = Quay(waves)
        val raw = ArrayList<Raw>()
        var now = 1_000L
        fun see() {
            now += 300
            raw += RawScreen(now, app.screen(now))
        }
        fun tap(name: String, of: String? = null) {
            now += 900
            val (s, n) = app.tapped(name, of, now)
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY, millis = 60)
            now += 900
            see()
        }
        see()
        app.act(Action.Open("org.quay", atStart = false), app.screen(now), null, now)
        now += 2_000
        see()
        for (n in Quay.names.take(3)) {
            if (waves) {
                tap("Wave", of = n)
            } else {
                tap(n)
                now += 400
                raw += RawText(now, "org.quay", app.typed("good night", now), "good night")
                see()
                tap("Send")
            }
        }
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 28)), WordHash("q"))
        val (s, g) = Groups.group(steps)
        return Task("t", "Quay", s, g, salt = "q", hasRun = true)
    }

    @Test
    fun `a button in a row that went out before the phone died is left out, also when nothing says so`() {
        val task = show(waves = true)
        val out = task.flat.filter { it.step.mark?.name == "Wave" }
        assertThat(out).hasSize(3)
        val app = Quay(waves = true)
        FakePhone(app).run(task, sent = setOf(out[0].key, out[1].key))
        assertThat(app.got).containsExactly("Marlo" to "wave")
    }

    @Test
    fun `his press on her row in the list beside the chat is no message`() {
        val task = show(waves = false)
        val well = Quay(waves = false)
        FakePhone(well).run(task)
        assertThat(well.got.map { it.first }).containsExactly("Isolde", "Fenwick", "Marlo").inOrder()
        for (after in 0L..1_200L step 100) {
            val app = Quay(waves = false).apply {
                follows = "Isolde"
                followsAfter = after
            }
            val phone = FakePhone(app)
            phone.onAsk = { q, p ->
                if (q is Question.Show || q is Question.Which) {
                    val (s, n) = app.tapped("Isolde", null, p.now)
                    listOf(RunEvent.UserPressed(Look(s), n, p.now))
                } else {
                    emptyList()
                }
            }
            phone.onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
            val done = phone.run(task) as? RunResult.Done
            assertThat(app.got.map { it.first }).containsNoDuplicates()
            assertThat(app.got.map { it.first }).doesNotContain("Tamsin")
            val isTold = done == null || done.notes.isNotEmpty()
            assertThat(isTold || app.got.any { it.first == "Isolde" }).isTrue()
        }
    }
}
