package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Ticks
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.WindowKind

/** The thing under a finger, when the page was read once more. */
object StillThere {
    /**
     * What lies at this place on the [new] page, when it is the very thing that lay there on the [old] one. In a list the same button stands
     * in every row, so the row has to be the same as well.
     */
    fun at(x: Int, y: Int, old: Look, new: Look): Int? {
        // A message that slid in over it would get the finger.
        if (old.screen.packageName != new.screen.packageName || new.noticeAt(x, y) != old.noticeAt(x, y)) return null
        val i = old.pressedAt(x, y) ?: return null
        val k = new.pressedAt(x, y) ?: return null
        val a = old.screen.nodes[i]
        val b = new.screen.nodes[k]
        val name = old.face(i).name
        if (!a.clickable || !b.clickable || !b.box.isAt(a.box) || a.role != b.role || a.viewId != b.viewId) return null
        if (!Ticks.isSame(name, new.face(k).name) || row(old, i) != row(new, k)) return null
        // Two pages of an app can have some nameless thing at the same place.
        return k.takeIf { !name.isNullOrBlank() || !a.viewId.isNullOrBlank() || old.still == new.still }
    }

    private fun row(l: Look, i: Int): String? =
        l.rowOf(i)?.let { (_, row) -> l.rowName(row) }?.let { l.screen.nodes[it].text ?: l.screen.nodes[it].description }
}

/** Knows what moves on a page by itself, like a film, a strip of adverts or a counter that runs. Without it no such page would ever be the same. */
class Stillness {
    private var last: Look? = null
    private var lastAt = 0L

    /** Places that changed while nobody did anything, and how often. */
    private val restless = HashMap<Box, Int>()

    /** @param fingerAt when a finger was on the screen the last time. What changes soon after that is an answer to it. */
    fun seen(l: Look, at: Long, fingerAt: Long) {
        val before = last
        val isAlone = fingerAt + ANSWERS <= lastAt
        last = l
        lastAt = at
        if (before == null) return
        val changed = changed(before, l, alsoClocks = true)
        if (!isSamePlace(before, l) || changed.size * 2 > before.screen.nodes.size + l.screen.nodes.size) {
            restless.clear()
        } else if (isAlone) {
            changed.mapNotNull { (on, i) -> mover(on, i) }.toSet().forEach { restless.merge(it, 1, Int::plus) }
        }
    }

    /** Does the page still show the same, apart from what moves by itself? */
    fun isSame(a: Look, b: Look): Boolean {
        if (a === b) return true
        val places = restless.filterValues { it >= OFTEN }.keys
        return isSamePlace(a, b) && changed(a, b, alsoClocks = false).all { (on, i) -> places.any { it.contains(on.screen.nodes[i].box) } }
    }

    private fun isSamePlace(a: Look, b: Look): Boolean = a.screen.packageName == b.screen.packageName && a.screen.title == b.screen.title &&
        a.screen.windows.count { it.kind in pages } == b.screen.windows.count { it.kind in pages } && (a.screen.keyboard == null) == (b.screen.keyboard == null)

    /** @param alsoClocks a clock in a text counts, too, although it only went on by some seconds */
    private fun changed(a: Look, b: Look, alsoClocks: Boolean): List<Pair<Look, Int>> {
        val old = prints(a)
        val new = prints(b)
        val gone = old.filterKeys { it !in new }
        val came = new.filterKeys { it !in old }
        if (gone.isEmpty() && came.isEmpty()) return emptyList()
        val ticked = HashSet<Print>()
        for (g in gone.keys) {
            val c = came.keys.firstOrNull { !alsoClocks && it !in ticked && it.ticksLike(g) } ?: continue
            ticked += g
            ticked += c
        }
        return gone.filterKeys { it !in ticked }.values.map { a to it } + came.filterKeys { it !in ticked }.values.map { b to it }
    }

    private data class Print(
        val role: Role,
        val id: String?,
        val text: String?,
        val description: String?,
        val state: String?,
        val flags: Int,
        val place: List<Int>,
    ) {
        fun ticksLike(o: Print): Boolean = copy(text = null, description = null) == o.copy(text = null, description = null) &&
            Ticks.isSame(text, o.text) && Ticks.isSame(description, o.description)
    }

    private fun prints(l: Look): Map<Print, Int> =
        l.screen.nodes.indices.filter { l.visible(it) && l.screen.nodes[it].role !in turning }.associateBy { print(l.screen.nodes[it]) }

    private fun print(n: Node) = Print(
        n.role,
        n.viewId,
        n.text,
        n.description,
        n.state,
        (if (n.checked) 1 else 0) + (if (n.selected) 2 else 0) + (if (n.enabled) 4 else 0),
        listOf(n.box.left / 4, n.box.top / 4, n.box.right / 4, n.box.bottom / 4),
    )

    /** What moves together with it. Null when that is so much of the page that nothing would be left to compare. */
    private fun mover(l: Look, i: Int): Box? {
        val nodes = l.screen.nodes
        val strip = l.screen.upwards(i).firstOrNull { nodes[it].scrollable || nodes[it].role == Role.PAGER }
        return listOfNotNull(strip, i).map { nodes[it].box }.firstOrNull { it.area * BIG < l.area.area }
    }

    private companion object {
        /** So long a server may need for its answer to a press. */
        const val ANSWERS = 1_500L
        const val OFTEN = 2
        const val BIG = 3
        val turning = setOf(Role.PROGRESS, Role.METER)
        val pages = setOf(WindowKind.APP, WindowKind.OTHER)
    }
}
