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
        if (saysOtherwise(t, before, now)) return true
        val (list, row) = before.rowOf(at) ?: return false
        val name = name(before, row) ?: return false
        val rows = before.rows(list).mapNotNull { it.name }
        val left = now.screen.nodes.indices.filter { now.screen.nodes[it].role == nodes[list].role && now.screen.nodes[it].viewId == nodes[list].viewId }
            .flatMap { l -> now.rows(l).mapNotNull { it.name } }
        // The others are still there. So it wasn't the page that moved on.
        return name !in left && rows.count { it != name && it in left } * 2 >= rows.size - 1 && rows.size > 1
    }

    /**
     * A finger went sideways over the big clock, and "Focus" above it became "Break". Nothing on the page moved, only one or two lines say other
     * words now. A number that counts on is no answer.
     */
    private fun saysOtherwise(t: RawTouch, before: Look, now: Look): Boolean {
        val a = before.screen
        val b = now.screen
        val on = before.pressedAt(t.x, t.y)?.takeIf { a.nodes[it].clickable && before.pressedAt(t.toX, t.toY) == it } ?: return false
        if (a.cut || b.cut || now.isLoading || a.nodes.size != b.nodes.size || a.title != b.title || a.upwards(on).any { a.nodes[it].scrollable }) return false
        fun said(n: Node): String = (n.text ?: n.description).orEmpty()
        if (a.nodes.indices.any { i -> a.nodes[i].box.top != b.nodes[i].box.top || a.nodes[i].box.bottom != b.nodes[i].box.bottom }) return false
        val other = a.nodes.indices.filter { i -> before.visible(i) && said(a.nodes[i]).filterNot(Char::isDigit) != said(b.nodes[i]).filterNot(Char::isDigit) }
        fun isWord(n: Node): Boolean = said(n).let { w -> w.any(Char::isLetter) && w.none(Char::isDigit) }
        return other.size in 1..MOST_OTHER && other.all { isWord(a.nodes[it]) && isWord(b.nodes[it]) }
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
        // The bar at the bottom is the same on all pages of an app that has only one window.
        val isSameWindow = windows(before) == windows(now)
        val name = if (isSameWindow) headlineOf(before, node, now, hash) ?: return null else null
        // A page that goes up and down isn't moved by a finger that goes sideways. But without the headline nobody knows which way it goes.
        val isMoving = name == null && around.any { it.scrollable } || around.any { it.scrollable && it.box.height < it.box.width }
        if (isMoving || around.any { it.role == Role.PAGER } || before.screen.isInWeb(node)) return null
        val both = if (isSameWindow) bar(before, now, hash) + setOfNotNull(name) else emptySet()
        // "English", "Polski": what stands in a list is no part of a print, and here it may be all there is.
        val old = (if (isSameWindow) allTexts(before, hash) else before.print(hash).texts) - both
        val new = (if (isSameWindow) allTexts(now, hash) else now.print(hash).texts) - both
        if (old.size < FEW || new.size < FEW || old.any { it in new } || known.any { k -> new.count { it in k } * 2 >= new.size }) return null
        return RawTouch(t.at, TouchKind.TAP, t.x, t.y, t.x, t.y)
    }

    /** "Language" was touched, and now that is the headline of the page. Then it was the button, and no finger that only led back. */
    private fun headlineOf(before: Look, node: Int, now: Look, hash: WordHash): Long? {
        val nodes = before.screen.nodes
        val said = listOfNotNull(nodes[node].text, nodes[node].description) +
            before.screen.below(node).filter(before::visible).flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }
        val name = said.firstOrNull { it.isNotBlank() }?.let(hash::line) ?: return null
        return name.takeIf { it in headlines(now, hash) && it !in headlines(before, hash) }
    }

    private fun allTexts(l: Look, hash: WordHash): Set<Long> =
        l.screen.nodes.filterIndexed { i, _ -> l.visible(i) }.mapNotNullTo(HashSet()) { hash.line(it.text ?: it.description) }

    private fun headlines(l: Look, hash: WordHash): Set<Long> = l.screen.nodes.indices
        .filter { l.visible(it) && l.pressable(it) == null && l.screen.nodes[it].box.bottom * HEADLINE <= l.screen.height }
        .mapNotNullTo(HashSet()) { hash.line(l.screen.nodes[it].text ?: l.screen.nodes[it].description) }

    /** Words at the very same place at the bottom of both pages. */
    private fun bar(before: Look, now: Look, hash: WordHash): Set<Long> {
        fun all(l: Look) = l.screen.nodes.indices.filter { l.visible(it) && l.screen.nodes[it].box.top * BAR >= l.screen.height * (BAR - 1) }
            .mapNotNullTo(HashSet()) { i -> hash.line(l.screen.nodes[i].text ?: l.screen.nodes[i].description)?.let { it to l.screen.nodes[i].box } }
        return all(before).intersect(all(now)).mapTo(HashSet()) { it.first }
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

    /** More lines than these, and it is another page or a list that moved on. */
    private const val MOST_OTHER = 2

    /** The headline stands in the topmost part of the page, and the bar in the lowest. */
    private const val HEADLINE = 5
    private const val BAR = 6

    /** With fewer texts nobody can tell one page from another. */
    private const val FEW = 2
}
