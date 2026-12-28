package com.zqh7y.showonce.brain

import kotlin.math.abs

/**
 * Who stands in a list, page by page. It is walked through once in a run, and only when nothing else tells whether the one in view is the
 * right one: another person with the same name may stand further down.
 */
class Walk {
    /** @property at the how manieth of the whole list he was when he was seen last. */
    private class Entry(val name: String, val part: String?, var at: Int)

    private val entries = ArrayList<Entry>()

    /** The names on the page before, and where in the list it began. */
    private var last: List<String> = emptyList()
    private var top = 0

    /** Somebody wrote meanwhile, so the places aren't exact any more. */
    private var isMoving = false
    private var part: String? = null
    private var page = 0L

    /** So many pages were turned. */
    var pages = 0
        internal set

    /** Everybody was seen, or as many as anybody looks for. */
    var isOver = false
        internal set

    /** The rows of [list] as they stand there now. The last ones of the page before are the first ones of this one. */
    fun see(look: Look, list: Int) {
        val now = look.signatureOf(list)
        if (now == page && entries.isNotEmpty()) return
        page = now
        val here = look.rows(list).filter { !it.ad && !it.name.isNullOrBlank() }
        val names = here.map { Clean.text(it.name) }
        top += moved(names)
        last = names
        val free = entries.toMutableList()
        for ((k, r) in here.withIndex()) {
            // The headline of this part may have gone out of view.
            SameFriend.partOf(look, list, r.node)?.let { part = Clean.text(it) }
            val at = top + k
            // Whoever has just written jumps to the top, and the others move down a little. Only who stands further down is somebody else.
            val known = free.filter { it.name == names[k] && it.at + (if (isMoving) NEAR else 0) >= at }.minByOrNull { abs(it.at - at) }
            if (known == null) {
                entries += Entry(names[k], part, at)
            } else {
                free -= known
                known.at = at
            }
        }
    }

    /** By how many rows the list was moved. Those who stand on both pages tell it. */
    private fun moved(here: List<String>): Int {
        if (last.isEmpty()) return 0
        val all = here.indices.mapNotNull { k ->
            val was = last.indices.filter { last[it] == here[k] }.singleOrNull()?.takeIf { here.count { it == here[k] } == 1 }
            was?.let { it - k }
        }
        val counts = all.groupingBy { it }.eachCount()
        if (counts.size > 1) isMoving = true
        return counts.maxByOrNull { it.value }?.key ?: last.size
    }

    /**
     * Do two people have this name?
     * @param mayRepeat one friend stands below two headlines here, as the show has proven. Two of them below the same one are two people
     */
    fun isTwice(name: String, mayRepeat: Boolean): Boolean {
        val wanted = Clean.text(name)
        val all = entries.filter { it.name == wanted || CalledToday.isSameButStreak(it.name, wanted) }
        return if (mayRepeat) all.groupingBy { it.part }.eachCount().any { it.value > 1 } else all.size > 1
    }

    /** Was somebody with this name met on the way? */
    fun has(name: String): Boolean = Clean.text(name).let { n -> entries.any { it.name == n || CalledToday.isSameButStreak(it.name, n) } }

    companion object {
        /** Whoever got something yesterday isn't far down. */
        const val MOST_PAGES = 5

        /** So many rows may come in between while the list is looked through. */
        private const val NEAR = 4

        /** Does more of this list follow than can be seen? */
        fun goesOn(look: Look, list: Int): Boolean {
            val n = look.screen.nodes[list]
            val here = look.screen.children(list).filter(look::visible)
            val last = here.maxByOrNull { look.screen.nodes[it].box.bottom }?.let { look.screen.nodes[it].box } ?: return false
            // Empty room below the last row: that was everybody.
            if (last.bottom + last.height / 2 < n.box.bottom) return false
            val all = n.rows
            return n.scrollable && (all == null || all > here.size)
        }
    }
}
