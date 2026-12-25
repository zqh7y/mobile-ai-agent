package com.zqh7y.showonce.gym.change

import com.zqh7y.showonce.gym.page.Corner
import com.zqh7y.showonce.gym.page.Layers
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.holds
import com.zqh7y.showonce.gym.page.rewrite

/** Where on the page the target lives. */
internal enum class Area { LIST, BODY, BOTTOM, OVER, CORNER }

/**
 * The parts among which the target has its place, and a way to put them back when they were changed. Most changes only
 * need to know this much, so they work on every screen.
 */
internal class Home(
    val area: Area,
    val parts: List<Part>,
    val index: Int,
    /** The list around the target, if there is one. */
    val list: Rows? = null,
    val put: (List<Part>) -> Page,
) {
    val part: Part get() = parts[index]

    /** Rows with a lot in them are high. Only the first ones can be seen without scrolling. */
    val lastSeen: Int
        get() = when {
            area != Area.LIST -> parts.lastIndex
            part is Thing -> minOf(parts.lastIndex, 6)
            else -> minOf(parts.lastIndex, 1)
        }
}

internal fun Page.homeOf(thing: Thing): Home? {
    val id = thing.id
    overs.forEachIndexed { i, over ->
        if (over.parts.any { it.holds(id) }) {
            return home(Area.OVER, over.parts, id) { parts ->
                copy(overs = overs.mapIndexed { j, other -> if (i == j) other.copy(parts = parts) else other })
            }
        }
    }
    bottom?.takeIf { it.holds(id) }?.let { bar ->
        val parts = if (bar is Stack) bar.parts else listOf(bar)
        return home(Area.BOTTOM, parts, id) { copy(bottom = Stack(it, across = true)) }
    }
    body.firstNotNullOfOrNull { it.listOf(id) }?.let { list ->
        return home(Area.LIST, list.rows, id, list) { rows ->
            rewrite { if (it is Rows && it.key == list.key) it.copy(rows = rows) else it }
        }
    }
    return corner(id) ?: turned(id) ?: home(Area.BODY, body, id) { copy(body = it) }
}

private fun home(area: Area, parts: List<Part>, id: String, list: Rows? = null, put: (List<Part>) -> Page): Home? =
    parts.indexOfFirst { it.holds(id) }.takeIf { it >= 0 }?.let { Home(area, parts, it, list, put) }

/** The closest list that holds the thing. */
private fun Part.listOf(id: String): Rows? = when {
    !holds(id) -> null
    this is Rows -> rows.firstNotNullOfOrNull { it.listOf(id) } ?: this
    this is Stack -> parts.firstNotNullOfOrNull { it.listOf(id) }
    this is Pages -> pages.flatten().firstNotNullOfOrNull { it.listOf(id) }
    else -> null
}

/** One of the pages that a swipe turns. */
private fun Page.turned(id: String): Home? {
    val pages = body.firstNotNullOfOrNull { it as? Pages } ?: return null
    val at = pages.pages.indexOfFirst { page -> page.any { it.holds(id) } }
    if (at < 0) return null
    return home(Area.BODY, pages.pages[at], id) { parts ->
        val changed = pages.copy(pages = pages.pages.mapIndexed { i, page -> if (i == at) parts else page })
        copy(body = body.map { if (it is Pages) changed else it })
    }
}

/** One of the corners of a map. */
private fun Page.corner(id: String): Home? {
    val layers = body.firstNotNullOfOrNull { it as? Layers } ?: return null
    val (at, part) = layers.corners.entries.firstOrNull { it.value.holds(id) } ?: return null
    val stack = part as? Stack ?: return null
    return home(Area.CORNER, stack.parts, id) { parts -> inCorners { it + (at to stack.copy(parts = parts)) } }
}

internal fun Page.inCorners(change: (Map<Corner, Part>) -> Map<Corner, Part>): Page =
    copy(body = body.map { if (it is Layers) it.copy(corners = change(it.corners)) else it })
