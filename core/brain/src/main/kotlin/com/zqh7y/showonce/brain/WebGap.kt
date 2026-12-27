package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen

/**
 * A web page tells its frames first and what is in them a moment later. A big frame with nothing in it is a list whose names
 * are still to come. Or it is a drawing: then it stays like that. Rarely Android never hears of the names, although they are on
 * the screen. Then only opening the app anew helps.
 */
fun Screen.webGap(): Box? {
    if (nodes.none { it.role == Role.WEB }) return null
    val parents = nodes.mapTo(HashSet()) { it.parent }
    return nodes.indices.firstOrNull { i ->
        val n = nodes[i]
        i !in parents && n.visible && !n.clickable && !n.editable && n.text.isNullOrBlank() && n.description.isNullOrBlank() &&
            n.role in plain && n.box.area * GAP_PART > width.toLong() * height && upwards(i).any { nodes[it].role == Role.WEB }
    }?.let { nodes[it].box }
}

/** Is this part of a web page? */
fun Screen.isInWeb(i: Int): Boolean = upwards(i).any { nodes[it].role == Role.WEB }

/** Nothing on it or next to it tells what this is. */
internal val Mark.saysNothing: Boolean
    get() = text.isNullOrBlank() && description.isNullOrBlank() && title.isNullOrBlank() && label.isNullOrBlank() && row?.name == null

/** Is something missing in the middle of a web page, or in one row of a list that the others have? */
fun Screen.webIsIncomplete(): Boolean {
    if (webGap() != null) return true
    if (nodes.none { it.role == Role.WEB }) return false
    val parts = IntArray(nodes.size)
    for (n in nodes) if (n.parent >= 0) parts[n.parent]++
    return nodes.indices.filter { nodes[it].visible && nodes[it].parent >= 0 && upwards(it).any { up -> nodes[up].role == Role.WEB } }
        .groupBy { nodes[it].parent to nodes[it].viewId }.values.any { rows ->
            val usual = rows.groupingBy { parts[it] }.eachCount().maxBy { it.value }
            rows.size >= FEW_ROWS && usual.key > 1 && usual.value * 2 > rows.size && rows.any { parts[it] < usual.key }
        }
}

private const val FEW_ROWS = 4
private const val GAP_PART = 5L
private val plain = setOf(Role.GROUP, Role.WEB)
