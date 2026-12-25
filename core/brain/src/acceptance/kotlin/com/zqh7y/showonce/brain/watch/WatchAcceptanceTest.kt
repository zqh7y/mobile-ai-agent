package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Expect
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import java.time.LocalDate
import org.junit.Rule as JUnitRule

/**
 * What the acceptance tests of the watching share. Every test plays a whole show the way the phone tells it, and reads
 * the steps. The tests are written from the requirements, not from the code.
 */
abstract class WatchAcceptanceTest {
    /** Shows every wrong line of a table, not only the first one. */
    @get:JUnitRule
    val expect: Expect = Expect.create()

    protected val home = screen(HOME, title = "Home") {
        icon("Example")
        icon("Other")
    }

    /** A show that begins on the home screen. */
    protected fun show(hiding: Set<String> = emptySet(), play: Showing.() -> Unit): Showing = Showing(hiding).apply {
        see(home)
        play()
    }

    protected companion object {
        const val HOME = "com.home"
        const val APP = "com.example.app"
        const val OTHER = "com.example.other"
        const val PERMISSIONS = "com.google.android.permissioncontroller"
    }
}

/** One show, from the first look to the last step. */
class Showing(hiding: Set<String> = emptySet()) {
    private val hash = WordHash("x")
    private val mind = WatchMind(ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)), hash, hiding)
    val orders = ArrayList<Order>()
    private var now = 1_000L
    private var last: Screen? = null

    val stopped: Boolean get() = orders.any { it is Order.Stop }

    fun tell(s: Sign) {
        orders += mind.on(s)
    }

    /** The page as it is after some time. Whoever wants to look again gets another look. */
    fun see(s: Screen, after: Long = 500) {
        now += after
        last = s
        repeat(4) {
            val before = orders.size
            tell(Sign.Seen(now, s))
            val again = orders.drop(before).filterIsInstance<Order.Again>().firstOrNull() ?: return
            now += again.millis
        }
    }

    /** A finger comes down, and the app doesn't say on what. */
    fun finger(then: Screen? = null) {
        now += 700
        tell(Sign.Down(now))
        then?.let { see(it) }
    }

    /** A finger, and the app says what was pressed. */
    fun press(node: Int, then: Screen? = null, app: String = checkNotNull(last).packageName, hold: Boolean = false) {
        finger()
        now += 80
        tell(Sign.Clicked(now, app, node, hold))
        then?.let { see(it) }
    }

    /** A finger, and the app says that something was pressed, but not what. */
    fun pressSomething(then: Screen) {
        finger()
        now += 80
        tell(Sign.Clicked(now, checkNotNull(last).packageName, null))
        see(then)
    }

    /** The app says that something was pressed, but no finger was there. */
    fun byItself(node: Int, app: String = checkNotNull(last).packageName, after: Long = 5_000) {
        now += after
        tell(Sign.Clicked(now, app, node))
    }

    /** A finger that moves the page, without the glass. */
    fun scroll(then: Screen) {
        finger()
        now += 90
        tell(Sign.Scrolled(now))
        see(then)
    }

    /** A finger on the clear glass, at a place. */
    fun touch(x: Int, y: Int, then: Screen? = null, kind: TouchKind = TouchKind.TAP) {
        now += 700
        tell(Sign.OnGlass(now, RawTouch(now, kind, x, y)))
        then?.let { see(it) }
    }

    /** A finger on the clear glass that moves over the page. */
    fun move(x: Int, y: Int, toX: Int, toY: Int, then: Screen? = null) {
        now += 700
        tell(Sign.OnGlass(now, RawTouch(now, TouchKind.MOVE, x, y, toX, toY, 150)))
        then?.let { see(it) }
    }

    /** Letter by letter on the keyboard, behind what stands in the field already. */
    fun type(field: Int, text: String, there: String = "", password: Boolean = false, app: String = checkNotNull(last).packageName) {
        for (n in 1..text.length) {
            now += 150
            tell(Sign.Down(now))
            now += 30
            tell(Sign.Typed(now, app, field, if (password) null else there + text.take(n), password))
        }
    }

    /** A whole text at once, pasted or spoken, in a field nobody has looked at yet. */
    fun paste(text: String) {
        finger()
        now += 30
        tell(Sign.Typed(now, checkNotNull(last).packageName, null, text))
    }

    fun key(k: Key) {
        now += 700
        tell(Sign.SystemKey(now, k))
    }

    fun undo() {
        orders += mind.undo()
    }

    fun steps(): List<Step> = mind.finish()

    /** What a run does on this page with the last step of the show. */
    fun lastStepOn(page: Screen): Answer = Finder().find(page, steps().last(), hash)

    /** The steps on one line, so that a test reads like the show. */
    fun line(): String = steps().line()
}

fun List<Step>.line(): String = joinToString(" ") { s ->
    val name = s.mark?.name
    val row = s.mark?.row?.takeIf { !it.whole }?.name
    when (s.kind) {
        StepKind.OPEN_APP -> "open(${s.values.appPackage})"
        StepKind.TYPE -> "type(${s.values.text})"
        StepKind.SET_SWITCH -> "switch(${s.mark?.title ?: name}=${s.values.switchOn})"
        StepKind.PICK_IN_LIST -> "pick(${s.mark?.row?.name})"
        StepKind.YOUR_TURN -> "you(${s.values.yourTurn})"
        StepKind.PICK_DATE -> "date(${s.values.date})"
        StepKind.SWIPE -> "swipe(${s.values.swipe})"
        StepKind.PRESS_PLACE -> "place"
        StepKind.BACK, StepKind.HOME, StepKind.ENTER -> s.kind.name.lowercase()
        StepKind.PRESS, StepKind.HOLD -> s.kind.name.lowercase() + "($name" + (if (row != null) " | $row" else "") + ")"
    }
}
