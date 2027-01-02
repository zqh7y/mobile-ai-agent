package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Swipe
import kotlin.math.abs
import kotlin.math.max

/**
 * The finger rested on something and then moved on. It may have carried that thing away, or somebody only thought for a moment before he
 * scrolled. Nobody tells which of the two it was, so the page has to: what was carried stands somewhere else among the others now.
 *
 * @property node what was held: the entry of a list, or the thing itself
 * @property onto what it was put down on, when that has a name
 */
internal class Held private constructor(val touch: RawTouch, val look: Look, val node: Int, val onto: Int?) {
    val swipe: Swipe get() = wayOf(touch.toX - touch.x, touch.toY - touch.y)

    /** The glass gives the finger on only when it is gone, and then everything takes its time once more. */
    val settlesAt: Long = touch.at + touch.millis * 2 + SETTLES

    /** Later than this the page has its own reasons. */
    val endsAt: Long = settlesAt + LATE

    /** Did the page take it along? */
    fun isMoved(now: Look): Boolean {
        if (now.screen.packageName != look.screen.packageName || now.screen.cut) return false
        val whole = look.wholeOf(node)
        val me = look.signOf(whole) ?: return false
        val list = look.rowOf(node)?.first
        val old = signs(look, list?.let { l -> look.screen.nodes.indices.filter { look.screen.isAbove(l, it) } } ?: look.screen.nodes.indices.toList())
        val new = signs(now, now.screen.nodes.indices.toList())
        if (old[me] != whole) return false
        val others = old.filter { (sign, i) -> sign != me && !look.screen.isAbove(whole, i) && !look.screen.isAbove(i, whole) }
        val left = others.mapNotNull { (sign, i) -> new[sign]?.let { i to it } }
        // Another page, or the list went so far that hardly anybody of then is still there.
        if (left.isEmpty() || left.size * 2 < others.size) return false
        val went = left.map { (a, b) -> shift(look.screen.nodes[a].box, now.screen.nodes[b].box) }
        val (acrossAll, upAll) = went.groupingBy { it }.eachCount().maxBy { it.value }.key
        val stays = abs(acrossAll) <= STILL && abs(upAll) <= STILL
        val box = look.screen.nodes[whole].box
        val there = new[me]?.let { now.screen.nodes[it].box }
        // It is gone, and something took it: a bin, a folder. Whoever scrolls moves the others along with his finger.
        if (there == null) return onto != null && me !in signsOfAll(now) && (stays || isAgainst(acrossAll, upAll))
        // The title of a page goes up when the page is scrolled, and every bar has its own way to do so.
        if (list == null && !stays) return false
        val (across, up) = shift(box, there)
        fun isFar(x: Int, y: Int) = abs(x) * 5 > box.width * 2 || abs(y) * 5 > box.height * 2
        return isFar(across, up) && isFar(across - acrossAll, up - upAll) && (isNear(there) || isBesideTarget(now, there))
    }

    private fun isAgainst(across: Int, up: Int): Boolean =
        if (abs(touch.toX - touch.x) > abs(touch.toY - touch.y)) across * (touch.toX - touch.x) < 0 else up * (touch.toY - touch.y) < 0

    /** It lies where the finger let go of it. */
    private fun isNear(there: Box): Boolean =
        abs(there.centerX - touch.toX) <= there.width && abs(there.centerY - touch.toY) <= there.height

    /** In a board with columns it goes to the end of its new column, wherever the finger was. */
    private fun isBesideTarget(now: Look, there: Box): Boolean {
        val to = onto?.let { look.signOf(it) }?.let { signs(now, now.screen.nodes.indices.toList())[it] } ?: return false
        val box = now.screen.nodes[to].box
        return box.contains(there) ||
            abs(there.centerX - box.centerX) <= max(there.width, box.width) && abs(there.centerY - box.centerY) <= max(there.height, box.height)
    }

    private data class Called(val role: Role, val id: String?, val name: String)

    private fun Look.signOf(i: Int): Called? = nameOf(i)?.let { Called(screen.nodes[i].role, screen.nodes[i].viewId, it) }

    /** Everything whose name stands on the page only once. */
    private fun signs(l: Look, which: List<Int>): Map<Called, Int> =
        which.filter { l.visible(it) }.mapNotNull { i -> l.signOf(i)?.let { it to i } }.groupBy({ it.first }, { it.second })
            .mapNotNull { (sign, all) -> all.singleOrNull()?.let { sign to it } }.toMap()

    private fun signsOfAll(l: Look): Set<Called> = l.screen.nodes.indices.filter { l.visible(it) }.mapNotNullTo(HashSet()) { l.signOf(it) }

    private fun shift(a: Box, b: Box): Pair<Int, Int> = b.centerX - a.centerX to b.centerY - a.centerY

    companion object {
        /** A finger that rests so long before it moves picks something up. */
        const val HOLDS = 400L

        /** The list needs a moment to sort itself. */
        private const val SETTLES = 500L
        private const val LATE = 2_000L

        /** So many points off is still the same place. */
        private const val STILL = 3

        fun wayOf(dx: Int, dy: Int): Swipe = if (abs(dx) > abs(dy)) (if (dx < 0) Swipe.LEFT else Swipe.RIGHT) else (if (dy < 0) Swipe.UP else Swipe.DOWN)

        /** What may have been carried. Null when there was nothing to carry, or it never left its own place. */
        fun of(look: Look, t: RawTouch): Held? {
            if (t.stood < HOLDS) return null
            val node = look.pressedAt(t.x, t.y)?.let { look.thingAt(it) } ?: return null
            val nodes = look.screen.nodes
            val whole = look.wholeOf(node)
            val n = nodes[whole]
            if (nodes[node].editable || isPulledItself(nodes[node]) || n.scrollable || n.box.contains(t.toX, t.toY) ||
                n.box.area * 3 > look.area.area
            ) {
                return null
            }
            if (look.nameOf(whole) == null) return null
            val onto = target(look, t.toX, t.toY, whole)
            return Held(t, look, node, onto)
        }

        /** What lies at this place and has a name. It can't be what is carried, nor what that lies in. */
        private fun target(look: Look, x: Int, y: Int, whole: Int): Int? {
            val i = look.at(x, y)?.let { look.rowOf(it)?.second ?: look.pressable(it) ?: it } ?: return null
            val screen = look.screen
            if (i == whole || screen.isAbove(i, whole) || screen.isAbove(whole, i)) return null
            val n = screen.nodes[i]
            return i.takeIf { !n.scrollable && !n.editable && (look.nameOf(i) != null || n.clickable && n.viewId != null) }
        }

        /** These never leave their place, and the finger only moves what is in them. */
        private fun isPulledItself(n: Node): Boolean = n.role == Role.SLIDER || n.role == Role.SWITCH
    }
}

/** In a list the whole entry is meant, unless the finger was on something in it that can be pressed by itself, like a little handle. */
internal fun Look.thingAt(i: Int): Int = if (screen.nodes[i].clickable || screen.nodes[i].longClickable) i else rowOf(i)?.second ?: i

/** What moves when this is carried: the entry it stands in. */
internal fun Look.wholeOf(i: Int): Int = rowOf(i)?.second ?: i

/** What a person calls it: the first words of an entry. */
internal fun Look.nameOf(i: Int): String? {
    val own = rowOf(i)?.takeIf { it.second == i }?.let { (list, row) -> rows(list).firstOrNull { it.node == row }?.name }
    return Clean.text(own ?: face(i).takeIf { it.hasName }?.let { it.title ?: it.text ?: it.description }).ifEmpty { null }
}
