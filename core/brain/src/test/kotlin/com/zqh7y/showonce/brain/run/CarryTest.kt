package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A finger that holds something and brings it somewhere else, and one that draws. */
class CarryTest {
    private val rows = 300
    private val high = 200

    /** A list that is put in order by hand. [order] changes when a row is really carried. */
    private fun list(day: Int, order: MutableList<String>, clickable: Boolean = true, bin: String? = null, scroll: IntArray = intArrayOf(0)) = Made(Day(day)) {
        page("home", "Packing") {
            bar("Packing")
            rows("item", rows + scroll[0], order.map { listOf(it) }, clickable = clickable)
            big("Done", id = "done", top = 1_900)
            if (bin != null) icon(bin, id = "corner", box = Box(840, 2_060, 1_040, 2_200))
        }
        press { what, _ -> got += what }
        carry { l, way, stood ->
            if (stood < 400) return@carry
            val name = l.at(way.first())
            val to = l.at(way.last())
            got += "$name > $to"
            if (to == bin) {
                order -= name.orEmpty()
            } else if (name in order && to in order) {
                val k = order.indexOf(to)
                order -= name.orEmpty()
                order.add(k, name.orEmpty())
            }
        }
    }

    private fun Look.at(p: Pair<Float, Float>): String? = at(p.first.roundToInt(), p.second.roundToInt())?.let { i ->
        (rowOf(i)?.second?.let(::rowName) ?: pressable(i) ?: i).let { face(it).name }
    }

    private fun middle(k: Int): Pair<Int, Int> = 900 to rows + k * high + high / 2

    private fun carries(p: FakePhone) = p.effects.filterIsInstance<RunEffect.Act>().mapNotNull { it.action as? Action.Carry }

    private fun kinds(t: Task) = t.flat.map { it.step.kind }

    private fun reordered(clickable: Boolean = true, bin: String? = null): Task =
        shown(list(0, mutableListOf("Milk", "Bread", "Eggs", "Tea", "Rice"), clickable, bin)) {
            carry(listOf(middle(3), middle(0)))
            tap("Done")
        }

    /** The run, with somebody who says "Go on" whenever it is his turn. */
    private fun run(app: Made, task: Task): FakePhone = FakePhone(app).apply {
        onTurn = { _, p -> listOf(RunEvent.GoOn(p.now)) }
        run(task)
    }

    @Test
    fun `a row is carried to the row it was put on, wherever the two stand today`() {
        for (clickable in listOf(true, false)) {
            val task = reordered(clickable)
            assertThat(kinds(task)).containsExactly(StepKind.OPEN_APP, StepKind.HOLD, StepKind.PRESS).inOrder()
            val s = task.flat[1].step
            assertThat(s.mark?.row?.name).isEqualTo("Tea")
            assertThat(s.onto?.row?.name).isEqualTo("Milk")
            assertThat(s.values.stood).isEqualTo(600)
            assertThat(s.values.millis).isEqualTo(400)
            val order = mutableListOf("Eggs", "Milk", "Jam", "Rice", "Bread", "Tea")
            val phone = run(list(9, order, clickable), task)
            assertThat(phone.questions).isEmpty()
            assertThat(phone.turns).isEmpty()
            assertThat(order).containsExactly("Eggs", "Tea", "Milk", "Jam", "Rice", "Bread").inOrder()
            assertThat(carries(phone).single().stood).isEqualTo(600)
        }
    }

    @Test
    fun `what lies there already stays, and what would land on the wrong side is asked about`() {
        val task = reordered()
        val done = mutableListOf("Tea", "Milk", "Bread", "Eggs")
        val kept = run(list(9, done), task)
        assertThat(carries(kept)).isEmpty()
        assertThat(kept.turns).isEmpty()
        assertThat(done).containsExactly("Tea", "Milk", "Bread", "Eggs").inOrder()
        val asked = run(list(9, mutableListOf("Tea", "Eggs", "Bread", "Milk")), task)
        assertThat(carries(asked)).isEmpty()
        assertThat(asked.turns.single().reason).isEqualTo(YourTurnReason.CHOSEN)
    }

    @Test
    fun `nothing is carried when one of the two is gone or stands there twice`() {
        val task = reordered()
        for (order in listOf(listOf("Bread", "Eggs", "Tea"), listOf("Milk", "Bread", "Milk", "Tea"))) {
            val phone = run(list(9, order.toMutableList()), task)
            assertThat(carries(phone)).isEmpty()
            assertThat(phone.turns).hasSize(1)
        }
        val twice = FakePhone(list(9, mutableListOf("Milk", "Tea", "Bread", "Tea")))
        twice.onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
        twice.onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        twice.run(task)
        assertThat(carries(twice)).isEmpty()
        assertThat(twice.questions.size + twice.turns.size).isEqualTo(1)
    }

    @Test
    fun `a row that is brought to a folder is gone from the list, and goes to the same folder again`() {
        val order = mutableListOf("Milk", "Bread", "Eggs", "Tea")
        val task = shown(list(0, order, bin = "Later")) {
            carry(listOf(middle(1), 940 to 2_130))
            tap("Done")
        }
        assertThat(kinds(task)).containsExactly(StepKind.OPEN_APP, StepKind.HOLD, StepKind.PRESS).inOrder()
        assertThat(task.flat[1].step.onto?.name).isEqualTo("Later")
        val today = mutableListOf("Rice", "Eggs", "Bread")
        val phone = run(list(9, today, bin = "Later"), task)
        assertThat(today).containsExactly("Rice", "Eggs").inOrder()
        assertThat(phone.turns).isEmpty()
        // "Pay now" stands in that corner today.
        val other = run(list(9, mutableListOf("Rice", "Eggs", "Bread"), bin = "Pay now"), task)
        assertThat(carries(other)).isEmpty()
        assertThat(other.turns).isNotEmpty()
    }

    @Test
    fun `whoever rests a moment and then scrolls has carried nothing`() {
        val scroll = intArrayOf(0)
        val order = mutableListOf("Milk", "Bread", "Eggs", "Tea", "Rice")
        val app = list(0, order, scroll = scroll)
        app.carry { _, way, _ -> scroll[0] += (way.last().second - way.first().second).roundToInt() }
        val task = shown(app) {
            carry(listOf(middle(3), middle(2)))
            carry(listOf(middle(2), middle(3)), stood = 90)
            tap("Done")
        }
        assertThat(kinds(task)).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()
        // And one that nothing came of.
        app.carry { _, _, _ -> }
        val still = shown(app) {
            carry(listOf(middle(3), middle(0)))
            tap("Done")
        }
        assertThat(kinds(still)).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()
    }

    // ---- Nothing but a drawing ------------------------------------------------------------------------------------

    private fun board(day: Int, said: String = "Score 7", ways: MutableList<List<Pair<Float, Float>>> = mutableListOf()) = Made(Day(day)) {
        page("home", "Letters") {
            text(said, id = "score", box = Box(40, 100, 900, 180))
            node(Node(viewId = "board", box = Box(0, 300, 1_080, 1_700)))
            big("Done", id = "done", top = 1_900)
        }
        press { what, _ -> got += what }
        carry { _, way, _ -> ways += way }
    }

    private val round = (0..60).map { k -> (540 + 300 * cos(k * 0.1)).roundToInt() to (1_000 + 300 * sin(k * 0.1)).roundToInt() }
    private val corner = (0..20).map { 200 to 500 + it * 40 } + (1..20).map { 200 + it * 30 to 1_300 }

    @Test
    fun `a letter is drawn along the same points in about the same time`() {
        val task = shown(board(0)) {
            carry(corner, stood = 0, millis = 1_300)
            carry(round, stood = 0, millis = 3_600)
            carry(listOf(200 to 600, 500 to 604, 800 to 600), stood = 500, millis = 300)
            tap("Done")
        }
        assertThat(kinds(task)).containsExactly(StepKind.OPEN_APP, StepKind.SWIPE, StepKind.SWIPE, StepKind.SWIPE, StepKind.PRESS).inOrder()
        val (l, o, line) = task.flat.map { it.step.values }.filter { it.toX != null }
        assertThat(l.way).hasSize(1)
        assertThat(l.way.single().let { abs(it.x * 1_080 - 200) + abs(it.y * 2_400 - 1_300) }).isLessThan(5f)
        assertThat(o.way.size).isIn(6..StepValues.MOST_SPOTS - 2)
        assertThat(line.way).isEmpty()
        assertThat(line.stood).isEqualTo(500)
        val ways = mutableListOf<List<Pair<Float, Float>>>()
        val phone = run(board(9, ways = ways), task)
        assertThat(phone.questions).isEmpty()
        assertThat(phone.turns).isEmpty()
        assertThat(phone.effects.filterIsInstance<RunEffect.Act>().mapNotNull { (it.action as? Action.SwipeOver)?.millis }).containsExactly(1_300L, 3_600L, 300L).inOrder()
        // Everywhere on the circle the finger stays near to it.
        assertThat(ways[1].all { (x, y) -> abs(kotlin.math.hypot(x - 540, y - 1_000) - 300) < 12 }).isTrue()
    }

    @Test
    fun `the line that opens a lock is never kept and never drawn`() {
        val lock = "Draw your unlock pattern"
        val task = shown(board(0, lock)) {
            carry(corner, stood = 0, millis = 900)
            tap("Done")
        }
        val s = task.flat[1].step
        assertThat(s.values.yourTurn).isEqualTo(YourTurnReason.PASSWORD)
        assertThat(s.values.way).isEmpty()
        assertThat(s.values.x).isNull()
        // On another day the same page asks for it.
        val drawn = shown(board(0)) { carry(corner, stood = 0, millis = 900) }
        val ways = mutableListOf<List<Pair<Float, Float>>>()
        val phone = run(board(9, lock, ways), drawn)
        assertThat(ways).isEmpty()
        assertThat(phone.turns.single().reason).isEqualTo(YourTurnReason.PASSWORD)
    }

    // ---- What looks like paying -----------------------------------------------------------------------------------

    private fun order(says: String?) = Made(Day(0)) {
        page("home", "Your order") {
            bar("Your order")
            group(id = "slide", box = Box(60, 1_900, 1_020, 2_060)) {
                if (says != null) text(says, id = "words", box = Box(300, 1_930, 900, 2_030))
                node(Node(role = Role.IMAGE, viewId = "com.chat:id/knob", box = Box(70, 1_910, 210, 2_050)))
            }
            big("Done", id = "done", top = 700)
        }
        press { what, _ -> got += what }
        carry { _, _, _ -> got += "slid" }
    }

    @Test
    fun `a knob that is pulled along its bar stays his, with words and without`() {
        for (says in listOf("Slide to pay", "Slide to confirm", null)) {
            val task = shown(order(says)) {
                carry(listOf(140 to 1_980, 950 to 1_985))
                tap("Done")
            }
            val s: Step = task.flat[1].step
            assertThat(s.kind).isEqualTo(StepKind.YOUR_TURN)
            val app = order(says)
            run(app, task)
            assertThat(app.got).doesNotContain("slid")
        }
        // A pull that was learned over a drawing meets such a bar on another day.
        val pull = shown(board(0)) { carry(listOf(140 to 1_500, 950 to 1_505)) }
        val bar = Made(Day(9)) {
            page("home", "Letters") {
                text("Score 7", id = "score", box = Box(40, 100, 500, 180))
                group(id = "slide", box = Box(60, 1_420, 1_020, 1_580)) {
                    node(Node(role = Role.IMAGE, viewId = "com.chat:id/knob", box = Box(70, 1_430, 210, 1_570)))
                }
            }
            carry { _, _, _ -> got += "slid" }
        }
        val phone = run(bar, pull)
        assertThat(bar.got).isEmpty()
        assertThat(phone.turns).isNotEmpty()
    }
}
