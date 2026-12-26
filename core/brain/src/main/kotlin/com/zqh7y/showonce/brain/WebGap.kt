package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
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

private const val GAP_PART = 5L
private val plain = setOf(Role.GROUP, Role.WEB)
