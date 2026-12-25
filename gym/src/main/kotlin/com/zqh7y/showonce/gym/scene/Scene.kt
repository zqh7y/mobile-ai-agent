package com.zqh7y.showonce.gym.scene

import androidx.annotation.IdRes
import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Way
import com.zqh7y.showonce.gym.page.Words

/**
 * One screen of the gym: what it knows and what its pages look like right now. A scene knows nothing about kits, and
 * nearly nothing about changes. The functions below are the vocabulary the scenes are written in.
 */
internal abstract class Scene(protected val world: World) {
    /** Changes this scene makes itself, because only it knows what they mean here. */
    open val own: Set<Change> = emptySet()

    protected val facts: Facts get() = world.facts

    abstract fun page(): Page

    /** The target when it is on another page of this scene, and a button here leads to it. */
    open fun elsewhere(): Thing? = null

    /** Leaves an inner page. False when there is none open. */
    open fun back(): Boolean = false

    protected fun has(change: Change): Boolean = world.has(change)

    protected fun say(phrase: Phrase, vararg args: String): Say = world.say(phrase, *args)

    protected fun text(
        phrase: Phrase,
        vararg args: String,
        size: TextSize = TextSize.BODY,
        @IdRes viewId: Int = 0,
        grow: Boolean = false,
        centered: Boolean = false,
    ) = Words(say(phrase, *args), size, viewId, grow, centered)

    protected fun card(vararg parts: Part, key: String = "") = Stack(parts.toList(), key, card = true)

    protected fun across(vararg parts: Part, key: String = "") = Stack(parts.toList(), key, across = true)

    /** A button. Without [press] it opens an inner page with its own words as the title. */
    protected fun button(
        id: String,
        phrase: Phrase,
        @IdRes viewId: Int,
        vararg args: String,
        loud: Loud = Loud.FILLED,
        symbol: Icon = Icon.STAR,
        wide: Boolean = false,
        grow: Boolean = false,
        target: Boolean = false,
        press: (() -> Unit)? = null,
    ): Thing {
        val say = say(phrase, *args)
        return Thing(
            id,
            Kind.BUTTON,
            say,
            symbol = symbol,
            viewId = viewId,
            loud = loud,
            wide = wide,
            grow = grow,
            target = target,
            press = press ?: { world.open(say) },
        )
    }

    /** A button that is only a sign. [phrase] is read out to people who can't see it, if the app thought of them. */
    protected fun icon(
        id: String,
        icon: Icon,
        phrase: Phrase?,
        @IdRes viewId: Int,
        target: Boolean = false,
        press: (() -> Unit)? = null,
    ): Thing {
        val say = phrase?.let { say(it) }
        val action = press ?: say?.let { title -> { world.open(title) } } ?: {}
        return Thing(id, Kind.ICON, description = say, icon = icon, viewId = viewId, target = target, press = action)
    }

    protected fun link(id: String, phrase: Phrase, @IdRes viewId: Int): Thing {
        val say = say(phrase)
        return Thing(id, Kind.LINK, say, viewId = viewId, press = { world.open(say) })
    }

    protected fun row(
        id: String,
        say: Say,
        @IdRes viewId: Int = R.id.row,
        icon: Icon? = null,
        sub: Say? = null,
        side: Say? = null,
        press: (() -> Unit)? = null,
    ) = Thing(
        id,
        Kind.ROW,
        say,
        icon = icon,
        viewId = viewId,
        sub = sub,
        side = side,
        press = press ?: { world.open(say) },
    )

    protected fun field(
        id: String,
        hint: Phrase,
        @IdRes viewId: Int,
        value: String,
        grow: Boolean = false,
        password: Boolean = false,
        type: (String) -> Unit,
    ) = Thing(
        id,
        Kind.FIELD,
        say(hint),
        viewId = viewId,
        value = value,
        grow = grow,
        password = password,
        type = type,
    )

    /** Tabs, at the top or at the bottom edge. */
    protected fun tab(
        id: String,
        say: Say,
        @IdRes viewId: Int,
        open: Boolean,
        icon: Icon? = null,
        press: () -> Unit = {},
    ) =
        Thing(id, Kind.TAB, say, icon = icon, viewId = viewId, on = open, grow = true, press = press)

    /** The bar at the bottom that many apps have. */
    protected fun homeBar(screen: String) = across(
        tab("$screen.bar.home", say(Common.HOME), R.id.nav_home, open = true, Icon.HOME),
        tab("$screen.bar.search", say(Common.SEARCH), R.id.nav_search, open = false, Icon.SEARCH) {
            world.open(say(Common.SEARCH))
        },
        tab("$screen.bar.profile", say(Common.PROFILE), R.id.nav_profile, open = false, Icon.PERSON) {
            world.open(say(Common.PROFILE))
        },
    )

    protected fun backArrow(id: String, press: () -> Unit) =
        icon(id, Icon.BACK, Common.BACK, R.id.toolbar_back, press = press)

    /**
     * A button that says the opposite after it was pressed. That is another button then, because pressing it would undo
     * everything, so it gets another secret id and is not the target any more.
     */
    protected fun toggle(thing: Thing, on: Boolean): Thing = if (!on) {
        thing
    } else {
        thing.copy(
            id = thing.id + OPPOSITE,
            say = thing.say?.copy(way = Way.OPPOSITE),
            description = thing.description?.copy(way = Way.OPPOSITE),
            target = false,
        )
    }

    companion object {
        const val OPPOSITE = ".opposite"
    }
}
