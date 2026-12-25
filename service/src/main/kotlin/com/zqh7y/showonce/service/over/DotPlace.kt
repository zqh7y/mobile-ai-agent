package com.zqh7y.showonce.service.over

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowKind
import kotlin.math.abs

/**
 * Something in the app below that a finger may want.
 * @param soft a row, or a page to write on. It is so big that it can still be used with the dot on it.
 */
internal class Wanted(val box: Box, val soft: Boolean)

/** Where the red dot is in nobody's way. Only thinks, moves nothing. */
internal object DotPlace {
    private val buttons = setOf(Role.BUTTON, Role.SWITCH, Role.CHECKBOX, Role.RADIO, Role.FIELD, Role.TAB, Role.SLIDER, Role.PICKER)

    /** Also what can't be pressed right now: "Send" wakes up with the first letter. */
    fun wanted(s: Screen): List<Wanted> = s.nodes.mapIndexedNotNull { i, n ->
        val window = s.windows.getOrNull(n.window)
        val isOther = window?.kind == WindowKind.OURS || window?.kind == WindowKind.KEYBOARD
        if (isOther || !n.visible || n.box.isEmpty || !takesFinger(n)) return@mapIndexedNotNull null
        val below = window != null && s.windows.any {
            (it.kind == WindowKind.APP || it.kind == WindowKind.OTHER) && it.layer > window.layer && it.box.contains(n.box.centerX, n.box.centerY)
        }
        val isHuge = n.box.area * 5 > s.width.toLong() * s.height * 2
        // A whole page that takes presses is no reason to go anywhere: it is everywhere.
        if (below || isHuge && !n.editable) null else Wanted(n.box, soft = isHuge || isRow(s, i))
    }

    private fun takesFinger(n: Node) = n.clickable || n.longClickable || n.checkable || n.editable || n.role == Role.SLIDER || n.role == Role.PICKER

    private fun isRow(s: Screen, i: Int): Boolean {
        val n = s.nodes[i]
        return !n.editable && n.role !in buttons && n.box.width * 5 >= s.width * 3 && s.upwards(i).any { it != i && s.nodes[it].role.holdsRows }
    }

    /** How much it is in the way. Buttons and fields count first, and most of all their middle, where the finger goes. */
    private class Cost(val hard: Int, val soft: Int) {
        val isFree get() = hard == 0 && soft == 0
    }

    private fun cost(at: Box, wanted: List<Wanted>): Cost {
        var hard = 0
        var soft = 0
        for (w in wanted) {
            val part = at.intersect(w.box)?.let { (it.area * 100 / w.box.area).toInt().coerceAtLeast(1) } ?: continue
            if (w.soft) soft += part else hard += part + if (at.contains(w.box.centerX, w.box.centerY)) 100 else 0
        }
        return Cost(hard, soft)
    }

    /**
     * The nearest free place on the same edge, then on the other one, then anywhere between them. When there is none, the
     * one that covers least.
     * @param at it lies completely inside of [room].
     * @param edge how far it stays away from the sides.
     * @param air how far it stays away from other things, if there is room for that.
     * @return [at] when it can stay there, or when moving would help nobody.
     */
    fun of(at: Box, room: Box, wanted: List<Wanted>, edge: Int, air: Int): Box {
        val here = cost(at, wanted)
        if (here.isFree) return at
        val left = minOf(room.left + edge, room.right - at.width)
        val right = maxOf(room.right - at.width - edge, room.left)
        val sides = if (at.centerX < room.centerX) listOf(left, right) else listOf(right, left)
        val lowest = room.bottom - at.height
        val heights = (room.top..lowest step maxOf(1, air / 2)).plus(lowest).sortedBy { abs(it - at.top) }
        val between = (left..right step maxOf(1, air)).sortedBy { abs(it - sides.first()) }
        val places = (sides + between).flatMap { x -> heights.map { y -> Box(x, y, x + at.width, y + at.height) } }
        for (gap in listOf(air, 0)) {
            places.firstOrNull { cost(Box(it.left - gap, it.top - gap, it.right + gap, it.bottom + gap), wanted).isFree }?.let { return it }
        }
        val (best, cost) = places.map { it to cost(it, wanted) }.minWith(compareBy({ it.second.hard }, { it.second.soft }))
        return if (cost.hard < here.hard || cost.hard == here.hard && cost.soft * 2 < here.soft) best else at
    }
}
