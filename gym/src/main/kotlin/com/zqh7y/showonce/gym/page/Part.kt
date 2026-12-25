package com.zqh7y.showonce.gym.page

import androidx.annotation.IdRes

/** A piece of a page. Only seven kinds, so that four kits can draw all of them. */
internal sealed interface Part {
    /** Tells apart things that stand next to each other. Never leaves the gym. */
    val key: String

    /** Takes the free width when it stands next to others. */
    val grow: Boolean
}

internal enum class TextSize(val sp: Int, val bold: Boolean) {
    BIG(28, true),
    HEADING(20, true),
    BODY(16, false),
    SMALL(14, false),
}

/** Text that nobody can press. */
internal data class Words(
    val say: Say,
    val size: TextSize = TextSize.BODY,
    @param:IdRes val viewId: Int = 0,
    override val grow: Boolean = false,
    val centered: Boolean = false,
) : Part {
    override val key: String get() = ""
}

/** Things below each other, or next to each other when [across] is true. */
internal data class Stack(
    val parts: List<Part>,
    override val key: String = "",
    val across: Boolean = false,
    val card: Boolean = false,
    @param:IdRes val viewId: Int = 0,
    override val grow: Boolean = false,
    /** Width in dp, for cards in a row that scrolls sideways. Null means as wide as there is room. */
    val width: Int? = null,
) : Part

/** A list that scrolls by itself. */
internal data class Rows(
    override val key: String,
    val rows: List<Part>,
    @param:IdRes val viewId: Int,
    /** Scrolls sideways and is only as high as its rows. */
    val across: Boolean = false,
    /** Starts at its end, like a chat. */
    val fromEnd: Boolean = false,
    /** Called when the end comes into view. */
    val onEnd: (() -> Unit)? = null,
    /** What more rows of this list look like, for changes that need some. */
    val more: ((Int) -> Part)? = null,
) : Part {
    override val grow: Boolean get() = false
}

/** Pages next to each other. A swipe turns them. */
internal data class Pages(override val key: String, val pages: List<List<Part>>, val open: Int, val turn: (Int) -> Unit, @param:IdRes val viewId: Int) : Part {
    override val grow: Boolean get() = false
}

internal enum class Corner { TOP_START, TOP_END, BOTTOM_START, BOTTOM_END }

/** Something big with small things in its corners, like a map with its zoom buttons. */
internal data class Layers(
    val base: Thing,
    val corners: Map<Corner, Part>,
    /** Height in dp. Null means all the room there is. */
    val height: Int? = null,
) : Part {
    override val key: String get() = base.id
    override val grow: Boolean get() = false
}

/** A picture, a grey placeholder or a progress bar. */
internal data class Picture(
    val height: Int,
    val icon: Icon? = null,
    val description: Say? = null,
    /** How much of the width is filled, 0 to 1. */
    val share: Float = 1f,
    val strong: Boolean = false,
    /** Width in dp, for small pictures next to text. Null means as wide as there is room. */
    val width: Int? = null,
) : Part {
    override val key: String get() = ""
    override val grow: Boolean get() = false
}
