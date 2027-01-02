package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Place
import kotlin.math.max

/**
 * The little round pictures of the stories stand in a list of their own that goes sideways, and under each of them stands a name as well.
 * While the chats are still loading, that is the only list on the page. A row of a list and a tile of a strip never look alike.
 */
internal object RowShape {
    /** About as wide as the one from the show, or at least as flat: another phone or half a page makes a row shorter, but no tile. */
    fun fits(look: Look, was: Place, node: Int): Boolean {
        val now = look.place(node)
        val a = was.right - was.left
        val b = now.right - now.left
        if (a < b * 2 && b < a * 2) return true
        val flatWas = a / max(was.bottom - was.top, LEAST)
        val flatNow = b / max(now.bottom - now.top, LEAST)
        if (flatWas < flatNow * ALIKE && flatNow < flatWas * ALIKE) return true
        // The edge of the strip hides the rest of it: only its height says something. A row of a list is never that short.
        val highWas = was.bottom - was.top
        val highNow = now.bottom - now.top
        return a < SHORT && isCut(look, node) && highWas < highNow * AS_HIGH && highNow < highWas * AS_HIGH
    }

    /** It goes on beyond one side of a strip that is swiped sideways. */
    private fun isCut(look: Look, node: Int): Boolean {
        val nodes = look.screen.nodes
        val strip = look.screen.upwards(node).drop(1).firstOrNull { nodes[it].scrollable }?.takeIf(look::isStrip) ?: return false
        val box = nodes[node].box
        return (box.left <= nodes[strip].box.left) != (box.right >= nodes[strip].box.right)
    }

    /** Not much wider than high, like a face in a strip or in a sheet. Measured in parts of the screen. */
    fun isTile(p: Place): Boolean = (p.right - p.left) < (p.bottom - p.top) * TILE

    private const val TILE = 4
    private const val ALIKE = 2.5f
    private const val SHORT = 0.5f
    private const val AS_HIGH = 1.6f
    private const val LEAST = 0.001f
}
