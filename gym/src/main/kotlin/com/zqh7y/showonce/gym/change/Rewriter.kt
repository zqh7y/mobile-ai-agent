package com.zqh7y.showonce.gym.change

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Way
import com.zqh7y.showonce.gym.scene.Scene.Companion.OPPOSITE
import com.zqh7y.showonce.gym.scene.World

/**
 * Turns the page of a scene into the same page on another day. The same request always gives the same result.
 *
 * Changes of one thing are made wherever the first target of the screen is, and only there. Other pages of the screen
 * stay as they are: that is the difference between "a button moved" and "another app".
 */
internal class Rewriter(
    private val world: World,
    /** Changes the scene makes itself. */
    private val own: Set<Change>,
    /** The secret id of the first target. */
    private val aim: String?,
) {
    private val filler = Filler(world)
    private val places = Places(world, filler)
    private val hiding = Hiding(world, filler)
    private val ids = Ids(world)
    private var waiting = false
    private var ready = false

    /** In this order. The target goes last, because the others need it to know where to work. */
    private val steps: Map<Change, (Page, Thing) -> Page> = linkedMapOf(
        Change.OPPOSITE_WORDING to ::opposite,
        Change.ICON_INSTEAD_OF_TEXT to ::iconInsteadOfText,
        Change.TEXT_AND_DESCRIPTION_CHANGED to ::described,
        Change.ROW_MISSING to places::rowMissing,
        Change.NEW_ROW_ON_TOP to places::newOnTop,
        Change.TWICE to places::twice,
        Change.OTHER_ORDER to places::otherOrder,
        Change.MOVED to places::moved,
        Change.RESIZED to ::resized,
        Change.DISABLED_FIRST to ::disabledFirst,
        Change.UNDER_KEYBOARD to hiding::underKeyboard,
        Change.SCROLLED_AWAY to hiding::scrolledAway,
        Change.OTHER_TAB to hiding::otherTab,
        Change.TARGET_GONE to { page, thing -> page.replace(thing.id) { null } },
    )

    fun rewrite(page: Page): Page {
        val changed = steps.filterKeys { world.has(it) && it !in own }.values.fold(page) { result, step ->
            result.aimed()?.let { step(result, it) } ?: result
        }
        return ids.rewrite(changed, changed.aimed())
    }

    private fun Page.aimed(): Thing? = things().firstOrNull { (thing, _) -> thing.root == aim }?.first

    /** The button does the opposite now. A scene that has both buttons anyway has already done this. */
    private fun opposite(page: Page, thing: Thing): Page {
        if (thing.id.endsWith(OPPOSITE)) return page
        val title = thing.wording?.copy(way = Way.OPPOSITE)
        // Rows and switches still work, only for somebody else or the other way round.
        val works = thing.kind == Kind.ROW || thing.kind == Kind.SWITCH || title == null
        return page.replace(thing.id) {
            it.copy(
                id = it.id + OPPOSITE,
                say = it.say?.copy(way = Way.OPPOSITE),
                description = it.description?.copy(way = Way.OPPOSITE),
                target = false,
                enabled = it.enabled && it.kind != Kind.DAY,
                press = if (works) it.press else ({ world.open(title) }),
            )
        }
    }

    /** One time out of three nobody thought of people who can't see the sign. A sign turns into words. */
    private fun iconInsteadOfText(page: Page, thing: Thing): Page = page.replace(thing.id) {
        val silent = world.dice(Change.ICON_INSTEAD_OF_TEXT).nextInt(3) == 0
        when {
            it.kind == Kind.ICON && it.description == null -> it.copy(icon = it.symbol)

            it.kind == Kind.ICON -> it.copy(kind = Kind.BUTTON, say = it.description, description = null, icon = null)

            else -> it.copy(
                kind = if (it.kind == Kind.BUTTON) Kind.ICON else it.kind,
                say = null,
                description = it.wording.takeUnless { silent },
                icon = it.icon ?: it.symbol,
                wide = false,
            )
        }
    }

    /** The text is a very different one already. Now the description says yet another thing. */
    private fun described(page: Page, thing: Thing): Page = page.replace(thing.id) {
        if (it.say?.phrase?.has(Way.NEAR) == true) it.copy(description = it.say.copy(way = Way.NEAR)) else it
    }

    private fun resized(page: Page, thing: Thing): Page = page.replace(thing.id) {
        val heights = if (it.kind == Kind.ROW || it.kind == Kind.SWITCH) listOf(92, 108) else listOf(36, 40, 64, 72)
        it.copy(
            tall = (heights - it.height).random(world.dice(Change.RESIZED)),
            wide = if (it.kind == Kind.BUTTON && !it.grow) !it.wide else it.wide,
        )
    }

    /** Grey for one to three seconds after the page has loaded. */
    private fun disabledFirst(page: Page, thing: Thing): Page {
        if (!waiting) {
            waiting = true
            world.later(world.dice(Change.DISABLED_FIRST).nextLong(1_000, 3_000)) {
                ready = true
                world.refresh()
            }
        }
        return page.replace(thing.id) { it.copy(enabled = it.enabled && ready) }
    }
}
