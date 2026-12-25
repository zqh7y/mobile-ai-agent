package com.zqh7y.showonce.gym.change

import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.rewrite
import com.zqh7y.showonce.gym.page.rewriteThings
import com.zqh7y.showonce.gym.page.things
import com.zqh7y.showonce.gym.scene.Scene.Companion.OPPOSITE

/** The secret id without the ending it gets while the button says the opposite. */
internal val Thing.root: String get() = id.removeSuffix(OPPOSITE)

/**
 * A name for every part that stays the same when the page is made again. Text and pictures have no name of their own
 * and go by their place.
 */
internal fun List<Part>.marks(): List<String> = mapIndexed { i, part -> part.mark().ifEmpty { "$NAMELESS$i" } }

internal fun String.isNamed(): Boolean = !startsWith(NAMELESS)

private fun Part.mark(): String = key.ifEmpty { things().firstOrNull()?.id.orEmpty() }.removeSuffix(OPPOSITE)

private const val NAMELESS = "#"

/** Changes the one thing with this secret id. */
internal fun Page.replace(id: String, change: (Thing) -> Thing?): Page =
    rewriteThings { if (it.id == id) change(it) else it }

/** Another copy of a part. It looks the same and does the same, but it is not the thing a tester means. */
internal fun Part.copied(): Part? =
    rewrite { if (it is Thing) it.copy(id = it.id + COPY, target = false) else it }?.let {
        if (it is Stack && it.key.isNotEmpty()) it.copy(key = it.key + COPY) else it
    }

private const val COPY = ".copy"

internal fun List<Part>.with(part: Part, at: Int): List<Part> = take(at) + part + drop(at)

internal fun List<Part>.with(parts: List<Part>, at: Int): List<Part> = take(at) + parts + drop(at)
