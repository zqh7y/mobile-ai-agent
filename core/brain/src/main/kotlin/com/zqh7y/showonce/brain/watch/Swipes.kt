package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.TouchKind
import kotlin.math.abs

/** Swipes that do something and that no task can repeat, like a row that is pushed away. Then the user hears that it was missed. */
internal object Swipes {
    fun didSomething(t: RawTouch, before: Look, now: Look): Boolean {
        if (before.screen.packageName != now.screen.packageName) return false
        val at = before.at(t.x, t.y) ?: return false
        val nodes = before.screen.nodes
        val slider = before.screen.upwards(at).firstOrNull { nodes[it].role == Role.SLIDER }
        if (slider != null) {
            val old = nodes[slider]
            return now.screen.nodes.any { it.role == Role.SLIDER && it.viewId == old.viewId && it.box == old.box && value(it) != value(old) }
        }
        if (abs(t.toX - t.x) <= abs(t.toY - t.y)) return false
        val (list, row) = before.rowOf(at) ?: return false
        val name = name(before, row) ?: return false
        val rows = before.rows(list).mapNotNull { it.name }
        val left = now.screen.nodes.indices.filter { now.screen.nodes[it].role == nodes[list].role && now.screen.nodes[it].viewId == nodes[list].viewId }
            .flatMap { l -> now.rows(l).mapNotNull { it.name } }
        // The others are still there. So it wasn't the page that moved on.
        return name !in left && rows.count { it != name && it in left } * 2 >= rows.size - 1 && rows.size > 1
    }

    /** A slider that was pulled ends where the finger left it, and a press on that place does the same. */
    fun asPress(t: RawTouch, before: Look): RawTouch? {
        val slider = before.at(t.x, t.y)?.let(before.screen::upwards)?.firstOrNull { before.screen.nodes[it].role == Role.SLIDER } ?: return null
        val box = before.screen.nodes[slider].box
        val x = if (box.width > box.height) t.toX.coerceIn(box.left, box.right - 1) else t.x
        val y = if (box.width > box.height) t.y else t.toY.coerceIn(box.top, box.bottom - 1)
        return RawTouch(t.at, TouchKind.TAP, x, y, x, y).takeIf { before.pressedAt(x, y) == slider }
    }

    /** Another tab of the same page is open. */
    fun turned(before: Look, now: Look, hash: WordHash): Boolean {
        val a = before.openTab(hash)
        val b = now.openTab(hash)
        return a != null && b != null && a != b
    }

    private fun name(l: Look, row: Int): String? = l.rowName(row)?.let { l.screen.nodes[it].text ?: l.screen.nodes[it].description }

    private fun value(n: Node): Pair<String?, String?> = n.text to n.state
}
