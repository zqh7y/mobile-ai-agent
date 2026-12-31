package com.zqh7y.showonce.brain

import kotlin.math.abs

/**
 * Who stands in a list, page by page. It is walked through once in a run, and only when nothing else tells whether the one in view is the
 * right one: another person with the same name may stand further down.
 */
class Walk {
    /** @property at the how manieth of the whole list he was when he was seen last. */
    private class Entry(val name: String, val names: List<String>, val part: String?, var at: Int)

    private val entries = ArrayList<Entry>()

    /** Whoever had a mark or a tick already. */
    val marked = LinkedHashSet<String>()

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

    /** Nobody comes after the last one that was seen. */
    var isAtEnd = false
        internal set

    /** Some of them were only seen in passing, before and after a page was opened. The rows may have moved in between. */
    var isInPassing = false
        private set

    /** Something looked odd in the chat of the one in view. Then room for less than a whole row isn't the end of the list. */
    var isDoubted = false
        internal set

    /** Does more of [list] follow? */
    fun goesOnIn(look: Look, list: Int): Boolean = goesOn(look, list, isSure = !isDoubted)

    /** The rows that come by on the way to somebody. */
    fun pass(look: Look, list: Int) {
        see(look, list)
        isInPassing = true
    }

    /** Another one was met far down. Then it isn't enough to look at the first pages. */
    var isThorough = false
        private set

    /** Once more from the start, in one go and as far down as it takes. */
    fun forget() {
        isThorough = true
        entries.clear()
        last = emptyList()
        top = 0
        part = null
        page = 0L
        pages = 0
        isMoving = false
        isOver = false
        isAtEnd = false
        isInPassing = false
    }

    /** The list says how many it has, and so many were seen. */
    fun isAll(look: Look, list: Int): Boolean = look.screen.nodes[list].rows?.let { it <= entries.size } == true

    /** The rows of [list] as they stand there now. The last ones of the page before are the first ones of this one. */
    fun see(look: Look, list: Int) {
        val now = look.signatureOf(list)
        if (now == page && entries.isNotEmpty()) return
        page = now
        val here = look.rows(list).filter { !it.ad && called(it).isNotEmpty() }
        val names = here.map(::called)
        top += moved(names)
        last = names
        val free = entries.toMutableList()
        for ((k, r) in here.withIndex()) {
            // The headline of this part may have gone out of view.
            if ((sequenceOf(r.node) + look.screen.below(r.node)).any { look.screen.nodes[it].checked == true || look.screen.nodes[it].selected }) {
                marked +=
                    r.name ?: names[k]
            }
            SameFriend.partOf(look, list, r.node)?.let { part = Clean.text(it) }
            val at = top + k
            // Whoever has just written jumps to the top, and the others move down a little. Only who stands further down is somebody else.
            val known = free.filter { it.name == names[k] && it.at + (if (isMoving) NEAR else 0) >= at }.minByOrNull { abs(it.at - at) }
            if (known == null) {
                // Of a row that is only read aloud nobody knows where the name ends: "Mum, You: Home safe, 15:39".
                entries += Entry(names[k], if (r.spoken == null) listOf(names[k]) else CalledToday.namesOf(r).map(Clean::text) + names[k], part, at)
            } else {
                free -= known
                known.at = at
            }
        }
    }

    /** Many a row has no name of its own and is only read aloud. What stands at its beginning is the name then. */
    private fun called(r: Row): String = Clean.text(r.name?.ifBlank { null } ?: CalledToday.namesOf(r).minByOrNull { it.length })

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
        val all = entries.filter { it.isCalled(wanted) }
        return if (mayRepeat) all.groupingBy { it.part }.eachCount().any { it.value > 1 } else all.size > 1
    }

    /** Neither the one above this row nor the one below it was met on the way. */
    fun isStrangePlace(look: Look, list: Int, row: Int): Boolean {
        val all = look.rows(list).filter { !it.ad && called(it).isNotEmpty() }
        val k = all.indexOfFirst { it.node == row }
        val beside = listOfNotNull(all.getOrNull(k - 1), all.getOrNull(k + 1)).map(::called)
        return k >= 0 && beside.isNotEmpty() && beside.none(::has)
    }

    /** Was somebody with this name met on the way? */
    fun has(name: String): Boolean = Clean.text(name).let { n -> entries.any { it.isCalled(n) } }

    private fun Entry.isCalled(wanted: String): Boolean = names.any { it == wanted || CalledToday.isSameButStreak(it, wanted) }

    companion object {
        /** Whoever got something yesterday isn't far down. */
        const val MOST_PAGES = 5

        /** So many rows may come in between while the list is looked through. */
        private const val NEAR = 4

        /**
         * Does more of this list follow than can be seen?
         * @param isSure half a row of empty room is enough to say no
         */
        fun goesOn(look: Look, list: Int, isSure: Boolean): Boolean {
            val n = look.screen.nodes[list]
            val here = look.screen.children(list).filter(look::visible)
            val last = here.maxByOrNull { look.screen.nodes[it].box.bottom }?.let { look.screen.nodes[it].box } ?: return false
            // Room for one more row below the last one, and it is empty: that was everybody. Less room may hide a row that didn't fit.
            if (last.bottom + (if (isSure) last.height / 2 else last.height) < n.box.bottom) return false
            val all = n.rows
            return n.scrollable && (all == null || all > here.size)
        }
    }
}
