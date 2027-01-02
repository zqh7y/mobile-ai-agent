package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Hit
import com.zqh7y.showonce.brain.LockPattern
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.nameOf
import com.zqh7y.showonce.brain.wholeOf
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import kotlin.math.abs

/** What to do with a thing that was found and has to be brought somewhere. */
internal sealed interface Carrying {
    class Go(val action: Action.Carry) : Carrying

    /** It lies there already. */
    data object Done : Carrying

    /** Something on the way belongs to the user alone. */
    class NotByUs(val hit: Hit) : Carrying

    /** What it was put down on isn't there, or nobody can tell which one it is. */
    data object Lost : Carrying

    companion object {
        /** @param held the thing that was found today */
        fun plan(look: Look, step: Step, held: Int, finder: Finder, hash: WordHash): Carrying {
            val v = step.values
            val onto = step.onto?.let { mark ->
                val target = Step("onto", StepKind.HOLD, mark, values = v)
                (finder.find(look, target, hash) as? Answer.Found)?.node ?: return Lost
            }
            val s = look.screen
            val whole = look.wholeOf(held)
            val there = onto?.let(look::wholeOf)
            if (there == whole) return Lost
            if (there != null) {
                // A card that lies in its folder already.
                if (s.isAbove(there, whole)) return Done
                if (s.isAbove(whole, there)) return Lost
                when (side(look, step, whole, there)) {
                    Side.DONE -> return Done
                    Side.OTHER -> return Lost
                    Side.SHOWN -> Unit
                }
            } else if (v.isWide.let { it != null && it != s.width > s.height } || !isFree(look, v, whole)) {
                return Lost
            }
            val from = grip(look, held, step.mark, v.x, v.y)
            val to = onto?.let { grip(look, it, step.onto, v.toX, v.toY) } ?: to(v)
            val action = Action.Carry(held, onto, from, to, v.stood, v.millis)
            val way = action.way(look)
            isHis(look, action)?.let { return NotByUs(it) }
            // Something lies over one of the two at the moment.
            if (way.any { (x, y) -> look.noticeAt(x.toInt(), y.toInt()) != null } || Guard.bar(look, way) != null) return Lost
            return Go(action)
        }

        /** A pull over a drawing that the app never does: the line that opens a lock, or a knob in a bar that nobody knows anything about. */
        fun isOdd(look: Look, way: List<Pair<Float, Float>>): Hit? {
            val at = way.first().let { (x, y) -> look.at(x.toInt(), y.toInt()) } ?: return null
            if (LockPattern.isAsked(look, at)) return Hit(at, Rule.PASSWORD, isSlider = false)
            return Guard.bar(look, way)?.let { Hit(it, Rule.MONEY, isSlider = true) }
        }

        /** What keeps the app from doing this. Money stands on no way, neither at its start nor at its end. */
        fun isHis(look: Look, a: Action.Carry): Hit? {
            for (n in listOfNotNull(a.node, a.onto)) Guard.press(look, n)?.let { return Hit(n, it, isSlider = false) }
            return Guard.finger(look, a.way(look))
        }

        /** The same two things on the page of now. Null when one of them is gone, or something else lies there. */
        fun again(a: Action.Carry, old: Look, now: Look): Action.Carry? {
            val held = SameThing.find(old, a.node, now) ?: return null
            val onto = a.onto?.let { SameThing.find(old, it, now) ?: return null }
            val new = a.copy(node = held, onto = onto)
            if (onto == null && !isFree(now, StepValues(toX = a.to.first, toY = a.to.second), now.wholeOf(held))) return null
            return new.takeIf { isHis(now, it) == null && Guard.bar(now, it.way(now)) == null }
        }

        private enum class Side { SHOWN, DONE, OTHER }

        /**
         * In the show "Milk" went up past "Bread". If it stands above "Bread" today, then right above it is where it was brought to. Anywhere else
         * the same way would bring it to the wrong side.
         */
        private fun side(look: Look, step: Step, held: Int, onto: Int): Side {
            val was = step.mark?.row ?: return Side.SHOWN
            val to = step.onto?.row ?: return Side.SHOWN
            val (list, _) = look.rowOf(held) ?: return Side.SHOWN
            if (was.listId != to.listId || look.rowOf(onto)?.first != list || was.position < 0 || to.position < 0) return Side.SHOWN
            val rows = look.rows(list).filter { it.real }
            val a = rows.indexOfFirst { it.node == held }
            val b = rows.indexOfFirst { it.node == onto }
            if (a < 0 || b < 0 || was.position == to.position) return Side.SHOWN
            return when {
                (was.position < to.position) == (a < b) -> Side.SHOWN
                abs(a - b) == 1 -> Side.DONE
                else -> Side.OTHER
            }
        }

        /** In the show nothing with a name lay at this place. If something does today, it would land in there. */
        private fun isFree(look: Look, v: StepValues, held: Int): Boolean {
            val (x, y) = to(v).let { (x, y) -> (x * look.screen.width).toInt() to (y * look.screen.height).toInt() }
            if (look.noticeAt(x, y) != null) return false
            val at = look.at(x, y) ?: return true
            val n = look.rowOf(at)?.second ?: look.pressable(at) ?: at
            if (n == held || look.screen.isAbove(n, held)) return true
            return look.nameOf(n) == null && !look.screen.nodes[n].editable
        }

        private fun to(v: StepValues): Pair<Float, Float> = (v.toX ?: 0.5f) to (v.toY ?: 0.5f)

        /** Where in the thing the finger was. */
        private fun within(p: Place, x: Float?, y: Float?): Pair<Float, Float>? {
            val width = p.right - p.left
            val height = p.bottom - p.top
            return if (x == null || y == null || width <= 0 || height <= 0) null else (x - p.left) / width to (y - p.top) / height
        }

        /** Never at the very edge: a finger there may hit what lies beside it. */
        private fun grip(look: Look, node: Int, mark: Mark?, x: Float?, y: Float?): Pair<Float, Float> {
            val (atX, atY) = mark?.let { within(it.place, x, y) } ?: (0.5f to 0.5f)
            val boxes = look.screen.nodes
            val own = boxes[node].box
            // He held the whole entry, and today only a part of it says that it can be pressed.
            val box = mark?.let { m -> listOf(own, boxes[look.wholeOf(node)].box).minBy { off(look, it, m.place) } } ?: own
            val there = inside(box, atX.coerceIn(EDGE, 1 - EDGE) to atY.coerceIn(EDGE, 1 - EDGE))
            return if (box == own || own.isEmpty) {
                atX.coerceIn(EDGE, 1 - EDGE) to atY.coerceIn(EDGE, 1 - EDGE)
            } else {
                (there.first - own.left) / own.width to (there.second - own.top) / own.height
            }
        }

        private fun off(look: Look, b: Box, p: Place): Float =
            abs(b.width.toFloat() / look.screen.width - (p.right - p.left)) + abs(b.height.toFloat() / look.screen.height - (p.bottom - p.top))

        private const val EDGE = 0.08f

        internal fun inside(b: Box, at: Pair<Float, Float>): Pair<Float, Float> = b.left + b.width * at.first to b.top + b.height * at.second
    }
}
