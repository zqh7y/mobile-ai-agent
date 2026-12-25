package com.zqh7y.showonce.gym.page

/** A copy in which every part went through [change], from the inside out. Null takes a part away. */
internal fun Part.rewrite(change: (Part) -> Part?): Part? {
    val inner = when (this) {
        is Words, is Picture -> this

        is Thing -> copy(end = end?.rewrite(change) as? Thing)

        is Stack -> copy(parts = parts.rewrite(change)).takeIf { it.parts.isNotEmpty() }

        is Rows -> copy(rows = rows.rewrite(change))

        is Pages -> copy(pages = pages.map { it.rewrite(change) })

        is Layers -> copy(
            base = base.rewrite(change) as? Thing ?: base,
            corners = corners.mapNotNull { (at, part) -> part.rewrite(change)?.let { at to it } }.toMap(),
        )
    }
    return inner?.let(change)
}

internal fun List<Part>.rewrite(change: (Part) -> Part?): List<Part> = mapNotNull { it.rewrite(change) }

internal fun Page.rewrite(change: (Part) -> Part?): Page = copy(
    start = start?.rewrite(change) as? Thing,
    actions = actions.mapNotNull { it.rewrite(change) as? Thing },
    tabs = tabs.mapNotNull { it.rewrite(change) as? Thing },
    body = body.rewrite(change),
    bottom = bottom?.rewrite(change),
    overs = overs.map { it.copy(parts = it.parts.rewrite(change)) },
)

/** Changes only the pressable things. */
internal fun Page.rewriteThings(change: (Thing) -> Thing?): Page = rewrite { if (it is Thing) change(it) else it }

/** Is the thing with this id this part or somewhere inside it? */
internal fun Part.holds(id: String): Boolean = things().any { it.id == id }

/** Takes a part out of a list and puts it back at another place. */
internal fun <T> List<T>.move(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }
