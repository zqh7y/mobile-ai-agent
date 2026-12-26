package com.zqh7y.showonce.pages

import com.zqh7y.showonce.brain.Say
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.StepLine
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.look.Beat
import com.zqh7y.showonce.look.Film
import com.zqh7y.showonce.look.SLOTS
import com.zqh7y.showonce.look.Screen
import com.zqh7y.showonce.look.Sign
import com.zqh7y.showonce.look.Spot
import com.zqh7y.showonce.look.Tile
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import kotlin.math.abs

/** Makes the screens of a task from what the app remembers: the pressed things and their places. */
object Films {
    /** @param lines the task as it was told. Null when it has changed since then. @param say a line as a sentence. */
    fun of(t: Task, lines: List<TaskLine>, say: (TaskLine) -> String): Film? = if (lines != Sentences.of(t)) null else of(t, say)

    fun of(t: Task, say: (TaskLine) -> String): Film {
        val making = Making()
        val names = t.steps.filter { it.kind == StepKind.OPEN_APP }.associate { it.values.appPackage to it.values.appName }
        val tiles = Sentences.of(t).mapIndexed { i, line ->
            val number = i + 1
            when (line) {
                is TaskLine.One -> {
                    val s = t.steps[line.index]
                    making.add(s, s.mark, line.step.words(), number, names)
                    Tile(number, sign(s), line.step.words(), s.values.appPackage, say(line), s.isMine)
                }

                is TaskLine.Group -> {
                    val first = t.groups.first { it.id == line.id }.members.first()
                    val people = line.names.joinToString(", ")
                    for (s in t.steps.drop(line.index).takeWhile { it.group == line.id }) {
                        val row = s.kind == StepKind.PICK_IN_LIST
                        making.add(s, first.marks[s.id] ?: s.mark, if (row) people else Sentences.of(s).words(), number, names)
                    }
                    Tile(number, Sign.ROW, people, null, say(line), mine = false)
                }
            }
        }
        return Film(making.screens(), making.beats, tiles)
    }

    private val Step.isMine: Boolean get() = doer == Doer.USER || kind == StepKind.YOUR_TURN

    /** Only what is written on the thing itself. A date or the place on the page is no name. */
    private fun StepLine.words(): String? = x.takeUnless { say == Say.PRESS_NEXT_TO || say == Say.DATE }

    private fun sign(s: Step): Sign = when (s.kind) {
        StepKind.OPEN_APP -> Sign.OPEN

        StepKind.PRESS, StepKind.HOLD, StepKind.YOUR_TURN, StepKind.PICK_DATE -> if (s.mark?.name == null) Sign.PLACE else Sign.PRESS

        StepKind.PRESS_PLACE -> Sign.PLACE

        StepKind.SET_SWITCH -> if (s.values.switchOn == false) Sign.OFF else Sign.ON

        StepKind.TYPE -> Sign.WRITE

        StepKind.ENTER -> Sign.ENTER

        StepKind.PICK_IN_LIST -> Sign.ROW

        StepKind.BACK -> Sign.BACK

        StepKind.HOME -> Sign.HOME

        StepKind.SWIPE -> when (s.values.swipe) {
            Swipe.DOWN -> Sign.DOWN
            Swipe.LEFT -> Sign.LEFT
            Swipe.RIGHT -> Sign.RIGHT
            else -> Sign.UP
        }
    }

    /** Puts one step after the other on screens. */
    private class Making {
        private class Page(val app: String?, val name: String?) {
            val spots = ArrayList<Spot>()
        }

        private val pages = ArrayList<Page>()
        val beats = ArrayList<Beat>()
        private var isOver = true

        fun screens(): List<Screen> = pages.map { Screen(it.app, it.name, it.spots) }

        fun add(s: Step, mark: Mark?, words: String?, number: Int, names: Map<String?, String?>) {
            val app = s.values.appPackage ?: mark?.packageName ?: pages.lastOrNull()?.app
            val sign = sign(s)
            val inTopLine = sign == Sign.OPEN || sign == Sign.BACK || sign == Sign.HOME
            if (isOver || pages.last().app != app || sign == Sign.OPEN && pages.last().spots.isNotEmpty()) pages += Page(app, names[app])
            val left = mark?.place?.left ?: s.values.x ?: 0.5f
            val right = mark?.place?.right ?: s.values.x ?: 0.5f
            val high = mark?.place?.centerY ?: s.values.y ?: 0.5f
            val new = Spot(sign, words, listOf(number), null, left.coerceIn(0f, 1f), right.coerceIn(0f, 1f), s.isMine)
            if (inTopLine) {
                put(new)
            } else {
                val wanted = ((high - TOP) / (1 - TOP) * SLOTS).toInt().coerceIn(0, SLOTS - 1)
                val same = pages.last().spots.indexOfFirst { it.sign == sign && it.words == words && it.left == new.left && it.slot == wanted }
                if (same >= 0) {
                    val old = pages.last().spots[same]
                    pages.last().spots[same] = old.copy(numbers = (old.numbers + number).distinct())
                    beats += Beat(pages.lastIndex, same)
                } else {
                    val slot = free(new, wanted)
                    // More was pressed here than fits. It goes on next to it.
                    if (slot == null) pages += Page(app, names[app])
                    put(new.copy(slot = slot ?: wanted))
                }
            }
            isOver = s.expected.newScreen || sign == Sign.HOME || sign == Sign.BACK
            // Opening an app is a step, but its first page is where it goes on.
            if (sign == Sign.OPEN) isOver = false
        }

        private fun put(s: Spot) {
            pages.last().spots += s
            beats += Beat(pages.lastIndex, pages.last().spots.lastIndex)
        }

        /** The nearest row with room. Narrow things that lie apart share one. */
        private fun free(s: Spot, wanted: Int): Int? = (0 until SLOTS).sortedBy { abs(it - wanted) }.firstOrNull { slot ->
            val there = pages.last().spots.filter { it.slot == slot }
            there.isEmpty() || slot == wanted && s.isNarrow && there.size < 3 && there.all { it.isNarrow && abs(it.middle - s.middle) > APART }
        }

        private val Spot.isNarrow: Boolean get() = right - left < NARROW && sign != Sign.WRITE && sign != Sign.ROW && sign != Sign.ON && sign != Sign.OFF
    }

    /** The bar with the clock and the title of a page. */
    private const val TOP = 0.08f
    private const val NARROW = 0.4f
    private const val APART = 0.24f
}
