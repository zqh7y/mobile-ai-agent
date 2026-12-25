package com.zqh7y.showonce.gym.page

import androidx.annotation.IdRes
import com.zqh7y.showonce.gym.R

internal enum class OverStyle {
    /** A window of its own, like most dialogs of classic apps. */
    DIALOG,

    /** In the middle of the same window, the page behind it is dark. */
    CARD,

    /** At the bottom of the same window, the page behind it is dark. */
    SHEET,

    /** A short message at the bottom. The rest of the page still works. */
    MESSAGE,
}

/** Something that lies on top of the page. */
internal data class Over(val key: String, val style: OverStyle, val parts: List<Part>) {
    /** Nothing below it can be pressed. */
    val modal: Boolean get() = style != OverStyle.MESSAGE
}

/**
 * One page as plain data. A scene makes it, the changes rewrite it, a kit draws it. After every press the whole page is
 * made again, and the kit changes only what is different, like a real app would.
 */
internal data class Page(
    /** Only for the log, for example "people" or "chat". */
    val name: String,
    /** Pages with the same place are one page that changes. It keeps its scroll position and what is typed. */
    val place: String = name,
    val title: Say,
    @param:IdRes val titleId: Int = R.id.toolbar_title,
    /** Back or menu, at the start of the title bar. */
    val start: Thing? = null,
    val actions: List<Thing> = emptyList(),
    val tabs: List<Thing> = emptyList(),
    val body: List<Part> = emptyList(),
    /** Sticks to the bottom edge. */
    val bottom: Part? = null,
    val overs: List<Over> = emptyList(),
    /** The keyboard is open from the start and nothing moves out of its way. */
    val keyboard: Boolean = false,
) {
    /** Everything pressable with its layer: 0 is the page, 1 the first thing on top of it. Later means closer. */
    fun things(): List<Pair<Thing, Int>> = buildList {
        val bar = listOfNotNull(start) + actions + tabs
        (bar + body + listOfNotNull(bottom)).forEach { part -> part.things().forEach { add(it to 0) } }
        overs.forEachIndexed { i, over -> over.parts.forEach { part -> part.things().forEach { add(it to i + 1) } } }
    }

    fun target(): Thing? = things().firstOrNull { (thing, _) -> thing.target }?.first
}

/** True when one of these parts takes all the height there is. Otherwise the page scrolls as a whole. */
internal fun List<Part>.fill(): Boolean = any { it.fills() }

internal fun Part.fills(): Boolean = when (this) {
    is Rows -> !across
    is Pages -> true
    is Layers -> height == null
    is Words, is Stack, is Picture, is Thing -> false
}

/** This part and everything pressable inside it, in the order it is drawn. */
internal fun Part.things(): List<Thing> = when (this) {
    is Words, is Picture -> emptyList()
    is Thing -> listOf(this) + listOfNotNull(end)
    is Stack -> parts.flatMap { it.things() }
    is Rows -> rows.flatMap { it.things() }
    is Pages -> pages.flatten().flatMap { it.things() }
    is Layers -> listOf(base) + corners.values.flatMap { it.things() }
}
