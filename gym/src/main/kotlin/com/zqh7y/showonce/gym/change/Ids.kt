package com.zqh7y.showonce.gym.change

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.page.rewrite
import com.zqh7y.showonce.gym.scene.World

/** Gives the view ids other names, or takes them away. */
internal class Ids(world: World) {
    private enum class How {
        /** Only the target was renamed. */
        TARGET,

        /** Every id is different, like in an app that scrambles its names with every update. */
        ALL,

        /** The old id of the target sits on something else now. Who trusts ids alone presses that. */
        SWAPPED,
    }

    private val renamed = world.has(Change.ID_CHANGED)
    private val removed = world.has(Change.NO_ID)
    private val how = How.entries[world.request.seed.mod(How.entries.size)]
    private val allRemoved = world.request.seed % 2 == 0
    private val dice = world.dice(Change.ID_CHANGED)
    private val goodName = goodNames.random(dice)
    private val shortNames = scrambled.shuffled(dice)
    private val given = mutableMapOf<Int, Int>()
    private var partner: String? = null

    fun rewrite(page: Page, aimed: Thing?): Page = when {
        removed -> if (allRemoved) page.all { 0 } else page.only(aimed, 0)
        !renamed -> page
        how == How.ALL -> page.all { scramble(it) }
        how == How.SWAPPED -> aimed?.let { swap(page, it) } ?: page
        else -> page.only(aimed, goodName)
    }

    private fun Page.only(aimed: Thing?, viewId: Int) =
        if (aimed == null) this else replace(aimed.id) { it.copy(viewId = viewId) }

    private fun scramble(viewId: Int): Int =
        if (viewId == 0) 0 else given.getOrPut(viewId) { shortNames[given.size % shortNames.size] }

    private fun swap(page: Page, aimed: Thing): Page {
        val others = page.things().map { it.first }.filter { it.viewId != 0 && it.viewId != aimed.viewId }
        val other = others.firstOrNull { it.root == partner }
            ?: others.filter { it.kind == aimed.kind }.ifEmpty { others }.randomOrNull(dice)
            ?: return page.only(aimed, goodName)
        partner = other.root
        return page.replace(aimed.id) { it.copy(viewId = other.viewId) }
            .replace(other.id) { it.copy(viewId = aimed.viewId) }
    }

    private fun Page.all(change: (Int) -> Int): Page = rewrite { it.withIds(change) }.copy(titleId = change(titleId))

    private fun Part.withIds(change: (Int) -> Int): Part = when (this) {
        is Words -> copy(viewId = change(viewId))
        is Stack -> copy(viewId = change(viewId))
        is Rows -> copy(viewId = change(viewId))
        is Pages -> copy(viewId = change(viewId))
        is Thing -> copy(viewId = change(viewId), rowIds = rowIds.map(change))
        else -> this
    }

    private companion object {
        val goodNames = listOf(
            R.id.button_primary,
            R.id.main_action,
            R.id.cta_button,
            R.id.action_first,
            R.id.primary_view,
            R.id.item_main,
        )
        val scrambled = listOf(
            R.id.a1b, R.id.a4x, R.id.a7q, R.id.b2e, R.id.b5k, R.id.b9u, R.id.c0d, R.id.c3w, R.id.c8r, R.id.d1h,
            R.id.d6p, R.id.d9z, R.id.e2m, R.id.e4t, R.id.e7v, R.id.f0s, R.id.f3j, R.id.f8n, R.id.g1y, R.id.g5c,
            R.id.g6l, R.id.h2f, R.id.h4o, R.id.h9i, R.id.j0g, R.id.j3e, R.id.j7b, R.id.k1x, R.id.k5d, R.id.k8w,
            R.id.l2q, R.id.l6u, R.id.l9k, R.id.m0r, R.id.m4h, R.id.m7p, R.id.n1z, R.id.n3m, R.id.n8t, R.id.p2v,
            R.id.p5s, R.id.p9j, R.id.q0n, R.id.q4y, R.id.q6c, R.id.r1l, R.id.r3f, R.id.r8o, R.id.s2i, R.id.s7g,
        )
    }
}
