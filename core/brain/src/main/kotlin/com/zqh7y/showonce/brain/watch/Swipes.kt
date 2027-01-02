package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Pagers
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.isInWeb
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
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

    /**
     * The finger slid a little and stayed on the button, and many apps take that as a press: another window is open now, and nothing of the
     * old page is left. [known] are the pages from before, because a finger that slides over the page often only leads back.
     */
    fun slipped(t: RawTouch, before: Look, now: Look, known: Collection<Set<Long>>, hash: WordHash): RawTouch? {
        if (t.stood > 0 || before.screen.packageName != now.screen.packageName || now.screen.cut || now.isLoading) return null
        val node = before.pressedAt(t.x, t.y)?.takeIf { before.pressedAt(t.toX, t.toY) == it } ?: return null
        val n = before.screen.nodes[node]
        if (!n.clickable || n.editable || !before.face(node).hasName || n.box.area * SMALL > before.screen.width * before.screen.height) return null
        val around = before.screen.upwards(node).map { before.screen.nodes[it] }
        if (around.any { it.role == Role.PAGER || it.scrollable } || before.screen.isInWeb(node)) return null
        if (windows(before) == windows(now)) return null
        val old = before.print(hash).texts
        val new = now.print(hash).texts
        if (old.size < FEW || new.size < FEW || old.any { it in new } || known.any { k -> new.count { it in k } * 2 >= new.size }) return null
        return RawTouch(t.at, TouchKind.TAP, t.x, t.y, t.x, t.y)
    }

    private fun windows(l: Look) = l.screen.windows.filter { it.kind == WindowKind.APP }.map { it.title to it.box }

    /** Another tab of the same page is open, or another page of a big pager. */
    fun turned(before: Look, now: Look, hash: WordHash): Boolean {
        val a = before.openTab(hash)
        val b = now.openTab(hash)
        return a != null && b != null && a != b || Pagers.turned(before, now)
    }

    private fun name(l: Look, row: Int): String? = l.rowName(row)?.let { l.screen.nodes[it].text ?: l.screen.nodes[it].description }

    private fun value(n: Node): Pair<String?, String?> = n.text to n.state

    /** A button is at most this part of the page. A card or a picture that fills it is pushed aside by a finger like that. */
    private const val SMALL = 6

    /** With fewer texts nobody can tell one page from another. */
    private const val FEW = 2
}
