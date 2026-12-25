package com.zqh7y.showonce.gym.page

import androidx.annotation.IdRes
import com.zqh7y.showonce.gym.R

/** What kind of control a thing is. */
internal enum class Kind {
    /** A button with words. */
    BUTTON,

    /** A button that is only a sign. */
    ICON,
    LINK,

    /** A line of a list or a menu. */
    ROW,
    SWITCH,
    CHECK,
    RADIO,
    TAB,
    FIELD,

    /** One day of a calendar. */
    DAY,

    /** A big drawn area, like a map. */
    AREA,
    ;

    /** Is it on or off? */
    val hasState: Boolean get() = this == SWITCH || this == CHECK || this == RADIO
}

/** How loud a button looks. */
internal enum class Loud { FILLED, OUTLINED, QUIET }

/** The view ids inside a row. Every row of a list has the same ones, that's how real lists are. */
internal data class RowIds(
    @param:IdRes val title: Int = R.id.row_title,
    @param:IdRes val sub: Int = R.id.row_text,
    @param:IdRes val side: Int = R.id.row_side,
    @param:IdRes val icon: Int = R.id.row_icon,
    @param:IdRes val switch: Int = R.id.row_switch,
) {
    fun map(change: (Int) -> Int) = RowIds(change(title), change(sub), change(side), change(icon), change(switch))
}

/** Something that can be pressed. */
internal data class Thing(
    /** The secret id. It goes to the log and nowhere else: whoever reads the screen must never find it. */
    val id: String,
    val kind: Kind,
    val say: Say? = null,
    /** What the app tells people who can't see it. */
    val description: Say? = null,
    val icon: Icon? = null,
    /** The sign an update would draw instead of the words. */
    val symbol: Icon = Icon.STAR,
    /** What the app itself calls it. */
    @param:IdRes val viewId: Int = 0,
    val rowIds: RowIds = RowIds(),
    val loud: Loud = Loud.FILLED,
    /** A second line below the words. */
    val sub: Say? = null,
    /** Something short at the end of a row: a time, a price. */
    val side: Say? = null,
    /** Another thing inside this row. */
    val end: Thing? = null,
    /** Height in dp, when it isn't the usual one. */
    val tall: Int? = null,
    val wide: Boolean = false,
    override val grow: Boolean = false,
    val enabled: Boolean = true,
    val on: Boolean = false,
    /** What was typed into a field. */
    val value: String = "",
    val password: Boolean = false,
    /** The one a tester would press. */
    val target: Boolean = false,
    val hold: (() -> Unit)? = null,
    val type: (String) -> Unit = {},
    val press: () -> Unit = {},
) : Part {
    override val key: String get() = id

    /** The text that carries the meaning: the words, or for a number or a bare sign its description. */
    val wording: Say? get() = say?.takeIf { it.phrase.has(Way.NEAR) } ?: description ?: say

    /** Height in dp. The same in all kits, so that they differ in how they are built and not in how they look. */
    val height: Int
        get() = tall ?: when (kind) {
            Kind.BUTTON, Kind.ICON, Kind.LINK, Kind.CHECK, Kind.RADIO, Kind.DAY -> 48
            Kind.TAB, Kind.FIELD -> 56
            Kind.ROW, Kind.SWITCH -> if (sub == null) 56 else 72
            Kind.AREA -> 240
        }
}
