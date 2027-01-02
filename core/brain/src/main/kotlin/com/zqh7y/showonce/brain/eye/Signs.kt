package com.zqh7y.showonce.brain.eye

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Sight
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Little pictures without a name in a line or a grid. Only their place tells one from the other, and when one of them goes or a new one
 * comes, all behind it move up. So the place counts only as long as the others lie where they lay.
 */
internal object Signs {
    /** Where the others of its kind lie, as in [Sight.signs]. Null when it has a name, or when there are too many to say. */
    fun around(look: Look, node: Int): List<Int>? {
        if (!isNameless(look, node)) return null
        val s = look.screen
        val own = s.nodes[node].box
        // What lies in a row or in a card belongs to it. The same signs in the other rows say nothing.
        val isInRow = look.rowOf(node)?.second?.let { it != node } == true || look.card(node) != null
        val all = s.nodes.indices.filter { i ->
            i != node && look.visible(i) && look.pressable(i) == i && !s.nodes[i].editable && !s.isAbove(i, node) && !s.isAbove(node, i) &&
                isBeside(own, s.nodes[i].box, !isInRow && s.nodes[i].role == s.nodes[node].role) && isNameless(look, i)
        }
        if (all.size > MOST) return null
        return all.flatMap { i -> s.nodes[i].box.let { listOf(it.centerX * PARTS / s.width, (it.centerY - own.centerY) * PARTS / s.height) } }
    }

    /** Nothing moved up, and it is as it was: not chosen now when it wasn't then. */
    fun areTheSame(look: Look, node: Int, was: Sight): Boolean =
        look.screen.nodes[node].selected == (was.can and CHOSEN != 0) && haveStayed(look, node, was)

    /** All of them lie where they lay. A new one may have come, but clearly apart from the others. */
    fun haveStayed(look: Look, node: Int, was: Sight): Boolean {
        val before = was.signs?.chunked(2) ?: return false
        val now = around(look, node)?.chunked(2) ?: return false
        val own = listOf(look.screen.nodes[node].box.centerX * PARTS / look.screen.width, 0)
        fun far(a: List<Int>, b: List<Int>) = hypot((a[0] - b[0]).toDouble(), (a[1] - b[1]) * look.screen.height.toDouble() / look.screen.width)
        fun isAt(a: List<Int>, b: List<Int>) = abs(a[0] - b[0]) <= NEAR && abs(a[1] - b[1]) <= NEAR
        if (before.any { b -> now.none { isAt(it, b) } }) return false
        val new = now.filter { a -> before.none { isAt(a, it) } }
        val old = before + listOf(own)
        val step = before.minOfOrNull { far(it, own) } ?: return new.isEmpty()
        return new.all { a -> old.all { far(a, it) > step * APART } }
    }

    private fun isNameless(look: Look, i: Int): Boolean = Clean.text(look.face(i).let { it.text ?: it.description }.orEmpty()).isEmpty()

    /** In one line with it, or in the same column and as big. */
    private fun isBeside(a: Box, b: Box, isSameKind: Boolean): Boolean = b.centerY in a.top..a.bottom || a.centerY in b.top..b.bottom ||
        isSameKind && abs(a.width - b.width) * 5 <= a.width && abs(a.height - b.height) * 5 <= a.height

    private const val MOST = 30
    private const val PARTS = 1000
    private const val NEAR = 15
    private const val APART = 1.5
    private const val CHOSEN = 1 shl 5
}
