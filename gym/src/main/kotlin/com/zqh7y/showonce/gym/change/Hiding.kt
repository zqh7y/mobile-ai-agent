package com.zqh7y.showonce.gym.change

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Layers
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.OverStyle
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.holds
import com.zqh7y.showonce.gym.page.rewrite
import com.zqh7y.showonce.gym.scene.World

/** Changes that put the target out of sight: below the edge, into another tab, under the keyboard. */
internal class Hiding(private val world: World, private val filler: Filler) {
    private var tab = 0
    private var typed = ""

    /** So much new stuff above the target that nobody sees it without scrolling. */
    fun scrolledAway(page: Page, thing: Thing): Page {
        val home = page.homeOf(thing) ?: return page
        val cards = List(9) { filler.card(it) }
        return when (home.area) {
            Area.LIST -> home.put(home.parts.with(rowsAbove(home), home.index))

            Area.BODY -> home.put(home.parts.with(cards, home.index))

            Area.OVER -> home.put(home.parts.with(List(20) { filler.line(it) }, 1))

            // The map gets a fixed height, and the page around it scrolls.
            Area.CORNER -> page.copy(body = cards + page.body.map { if (it is Layers) it.copy(height = 320) else it })

            // The bar isn't a bar any more, it comes after everything else.
            Area.BOTTOM -> page.copy(body = page.body.flat() + cards + home.parts, bottom = null)
        }
    }

    private fun rowsAbove(home: Home): List<Part> {
        val count = when {
            home.part is Thing -> 14
            home.list?.across == true -> 4
            else -> 5
        }
        // Number 0 is the new row on top.
        return List(count) { home.list?.more?.invoke(it + 1) ?: filler.card(it) }
    }

    private fun List<Part>.flat() = flatMap { if (it is Rows && !it.across) it.rows else listOf(it) }

    /** The keyboard is open and the app forgot to lift its button. */
    fun underKeyboard(page: Page, thing: Thing): Page {
        val home = page.homeOf(thing) ?: return page
        val low = when (home.area) {
            Area.BOTTOM -> page
            Area.OVER -> page.copy(overs = page.overs.map { if (thing in it) it.copy(style = OverStyle.SHEET) else it })
            else -> home.put(home.parts - home.part).copy(bottom = home.part.flatter())
        }
        val hasField = low.things().any { (other, _) -> other.kind == Kind.FIELD }
        val body = if (hasField) low.body else listOf(filler.field(typed) { typed = it }) + low.body
        return low.copy(body = body, keyboard = true)
    }

    /** Without its big pictures. They would lift the button above the keyboard. */
    private fun Part.flatter(): Part = rewrite { if (it is Picture && it.width == null) null else it } ?: this

    /** Everything went into the second tab. The first one has nothing useful. */
    fun otherTab(page: Page, thing: Thing): Page {
        val screen = world.request.screen
        val tabs = List(2) { i ->
            Thing(
                "$screen.tab.$i",
                Kind.TAB,
                filler.tabName(i),
                viewId = if (i == 0) R.id.tab_tips else R.id.tab_overview,
                grow = true,
                on = tab == i,
            ) { tab = i }
        }
        if (tab == 1) return page.copy(tabs = tabs)
        return page.copy(
            tabs = tabs,
            body = List(4) { filler.card(it) },
            bottom = page.bottom?.takeUnless { it.holds(thing.id) },
            overs = page.overs.filterNot { thing in it },
        )
    }

    private operator fun Over.contains(thing: Thing) = parts.any { it.holds(thing.id) }
}
