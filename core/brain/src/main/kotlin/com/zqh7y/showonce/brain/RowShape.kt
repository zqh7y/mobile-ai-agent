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
        return flatWas < flatNow * ALIKE && flatNow < flatWas * ALIKE
    }

    /** Not much wider than high, like a face in a strip or in a sheet. Measured in parts of the screen. */
    fun isTile(p: Place): Boolean = (p.right - p.left) < (p.bottom - p.top) * TILE

    private const val TILE = 4
    private const val ALIKE = 2.5f
    private const val LEAST = 0.001f
}
