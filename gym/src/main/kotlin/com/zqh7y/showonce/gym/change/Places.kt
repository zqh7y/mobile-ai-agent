package com.zqh7y.showonce.gym.change

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.page.Corner
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.move
import com.zqh7y.showonce.gym.scene.World
import kotlin.random.Random

/**
 * Changes of what stands where. Every choice is made once and then remembered or made again from the same number, so
 * that nothing jumps when the page is made again after a press.
 */
internal class Places(private val world: World, private val filler: Filler) {
    private var missing: String? = null

    /** Something next to the target isn't there any more, best something above it: then everything moves up. */
    fun rowMissing(page: Page, thing: Thing): Page {
        val home = page.wideHomeOf(thing) ?: return page
        val marks = home.parts.marks()
        val others = marks.filterIndexed { i, mark -> i != home.index && mark.isNamed() }
        val above = others.filter { marks.indexOf(it) < home.index }
        val gone = missing ?: above.ifEmpty { others.take(SEEN) }.ifEmpty { marks - marks.getOrElse(home.index) { "" } }
            .randomOrNull(world.dice(Change.ROW_MISSING))
            .also { missing = it }
        return home.put(home.parts.filterIndexed { i, _ -> marks[i] != gone })
    }

    fun newOnTop(page: Page, thing: Thing): Page {
        val home = page.homeOf(thing) ?: return page
        val row = home.list?.more?.invoke(0)
        return when {
            row != null -> home.put(listOf(row) + home.parts)
            home.area == Area.OVER -> home.put(home.parts.with(filler.button(), home.firstNamed()))
            else -> page.copy(body = listOf(filler.notice(world.dice(Change.NEW_ROW_ON_TOP))) + page.body)
        }
    }

    /** The same thing a second time, before or after the first. */
    fun twice(page: Page, thing: Thing): Page {
        val home = page.homeOf(thing) ?: return page
        val part = home.part
        val whole = home.area == Area.LIST || (part is Stack && part.card)
        // Two calendars would be strange, one more button for the same day isn't.
        val copy = (if (whole) part else thing.asChip()).copied() ?: return page
        if (home.area == Area.BOTTOM) return page.copy(body = page.body + copy)
        return home.put(home.parts.with(copy, home.index + world.dice(Change.TWICE).nextInt(2)))
    }

    private fun Thing.asChip() = when (kind) {
        Kind.DAY -> copy(kind = Kind.BUTTON, say = description, description = null, icon = null)
        else -> copy(grow = false)
    }

    /** Mixes the first rows. Later ones keep their place, because lists get longer while they are read. */
    fun otherOrder(page: Page, thing: Thing): Page {
        val home = page.wideHomeOf(thing) ?: return page
        val marks = home.parts.marks()
        val named = marks.indices.filter { marks[it].isNamed() }.take(MIXED)
        val places = if (named.size > 1) named else marks.indices.toList()
        val dice = world.dice(Change.OTHER_ORDER)
        val salt = dice.nextInt()
        val mixed = places.sortedBy { Random(salt + marks[it].hashCode()).nextInt() }.toMutableList()
        // The target must have another place, and one that can be seen.
        val from = mixed.indexOf(home.index)
        val better = places.indices.filter { places[it] != home.index && places[it] <= home.lastSeen }
        if (from >= 0 && better.isNotEmpty() && from !in better) {
            val to = better.random(dice)
            mixed[from] = mixed[to].also { mixed[to] = mixed[from] }
        }
        // Dice can throw the old order again. That wouldn't be a change.
        if (mixed == places) mixed.add(mixed.removeAt(0))
        val result = home.parts.toMutableList()
        places.forEachIndexed { i, place -> result[place] = home.parts[mixed[i]] }
        return home.put(result)
    }

    fun moved(page: Page, thing: Thing): Page {
        val home = page.homeOf(thing) ?: return page
        val dice = world.dice(Change.MOVED)
        if (home.area == Area.CORNER) {
            val corner = listOf(Corner.TOP_START, Corner.BOTTOM_START).random(dice)
            return home.put(home.parts - home.part).inCorners { it + (corner to home.part) }
        }
        if (home.parts.size == 1) return page.copy(body = listOf(home.part) + page.body, bottom = null)
        val first = if (home.area == Area.OVER) home.firstNamed() else 0
        val free = (first..home.lastSeen) - home.index
        val far = free.filter { it < home.index - 1 || it > home.index + 1 }
        val to = far.ifEmpty { free }.randomOrNull(dice) ?: return page
        return home.put(home.parts.move(home.index, to))
    }

    /** The home, or the whole body when the target stands alone at the bottom edge. */
    private fun Page.wideHomeOf(thing: Thing): Home? {
        val home = homeOf(thing) ?: return null
        return if (home.parts.size > 1) home else Home(Area.BODY, body, -1, null) { copy(body = it) }
    }

    /** In a dialog nothing goes above the question. */
    private fun Home.firstNamed(): Int = parts.marks().indexOfFirst { it.isNamed() }.coerceAtLeast(0)

    private companion object {
        const val MIXED = 8
        const val SEEN = 6
    }
}
