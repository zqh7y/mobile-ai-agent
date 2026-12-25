package com.zqh7y.showonce.gym.page

/** Distances in dp that all kits share, so that the same page looks nearly the same in all of them. */
internal object Measures {
    const val BAR = 56
    const val SIDE = 16
    const val GAP = 12
    const val SMALL_GAP = 8
    const val CARD_CORNER = 12
    const val BUTTON_CORNER = 24
    const val ICON = 24
    const val STROKE = 1
}

/** Goes from one side of the page to the other and has its own distance from the edge. */
internal fun Part.touchesEdges(): Boolean = when (this) {
    is Rows, is Pages -> true
    is Thing -> kind == Kind.ROW || kind == Kind.SWITCH
    is Stack -> parts.all { it is Thing && it.kind == Kind.TAB }
    is Words, is Layers, is Picture -> false
}

/** Takes all the width there is when it stands below others. */
internal fun Part.isWide(): Boolean = when (this) {
    is Words, is Rows, is Pages, is Layers -> true
    is Stack -> width == null
    is Picture -> width == null
    is Thing -> wide || kind !in setOf(Kind.BUTTON, Kind.ICON, Kind.LINK, Kind.DAY)
}

/** The distance in dp between two parts that stand below each other. Lines of a list touch each other. */
internal fun gapBetween(above: Part?, below: Part): Int = when {
    above == null -> 0
    above.touchesEdges() && below.touchesEdges() -> 0
    else -> Measures.GAP
}

/** The distance in dp between two parts next to each other. Tabs and the days of a week share the width evenly. */
internal fun gapBeside(before: Part?, after: Part): Int =
    if (before == null || (before.isCell() && after.isCell())) 0 else Measures.SMALL_GAP

private fun Part.isCell() = grow && (this !is Thing || kind == Kind.TAB || kind == Kind.DAY)

/** A bar that fills up, not a picture. */
internal val Picture.isProgress: Boolean get() = icon == null && strong
