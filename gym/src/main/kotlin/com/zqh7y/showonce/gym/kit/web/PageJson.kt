package com.zqh7y.showonce.gym.kit.web

import android.content.res.Resources
import com.zqh7y.showonce.gym.kit.GymKit
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Layers
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.page.fill
import com.zqh7y.showonce.gym.page.fills
import com.zqh7y.showonce.gym.page.gapBeside
import com.zqh7y.showonce.gym.page.gapBetween
import com.zqh7y.showonce.gym.page.isProgress
import com.zqh7y.showonce.gym.page.isWide
import com.zqh7y.showonce.gym.page.touchesEdges
import org.json.JSONArray
import org.json.JSONObject

/**
 * Writes pages down for the script. Secret ids don't go into the web page at all, it only gets numbers. All distances
 * are decided here, so that the script doesn't have to know the same rules once more.
 */
internal class PageJson(private val resources: Resources, private val tidy: Boolean) {
    private val names = mutableListOf<String>()
    private val numbers = mutableMapOf<String, Int>()
    private val pagers = mutableMapOf<Int, Pages>()
    private val lists = mutableMapOf<Int, Rows>()

    /** The secret id behind a number, or what lies on top as [GymKit.over] writes it. */
    fun name(number: Int): String? = names.getOrNull(number)

    fun pager(number: Int): Pages? = pagers[number]

    fun list(number: Int): Rows? = lists[number]

    fun look(look: Look): JSONObject {
        val colours = json(
            "page" to css(look.page),
            "ink" to css(look.ink),
            "soft" to css(look.soft),
            "accent" to css(look.accent),
            "on-accent" to css(look.onAccent),
            "card" to css(look.card),
            "line" to css(look.line),
            "scrim" to css(look.scrim),
        )
        return json("tidy" to tidy, "rtl" to look.rtl, "dark" to look.dark, "colours" to colours)
    }

    fun page(page: Page): JSONObject {
        pagers.clear()
        lists.clear()
        return json(
            "place" to number("place:${page.place}"),
            "title" to page.title.text,
            "id" to idOf(page.titleId),
            "start" to page.start?.let { part(it) },
            "actions" to JSONArray(page.actions.map { part(it) }),
            "tabs" to line(page.tabs),
            "fills" to page.body.fill(),
            "body" to column(page.body),
            "bottom" to column(listOfNotNull(page.bottom)),
            "edge" to if (page.bottom == null || page.bottom.touchesEdges()) 0 else Measures.SMALL_GAP,
            "overs" to JSONArray(page.overs.map { over(it) }),
        )
    }

    private fun over(over: Over) = json(
        "n" to number(GymKit.over(over.key)),
        "style" to over.style.name.lowercase(),
        "parts" to column(over.parts),
    )

    private fun column(parts: List<Part>, inCard: Boolean = false) = JSONArray(
        parts.mapIndexed { i, part ->
            part(part)
                .put("top", gapBetween(parts.getOrNull(i - 1), part))
                .put("edge", if (inCard || part.touchesEdges()) 0 else Measures.SIDE)
                .put("wide", part.isWide())
                .put("fills", part.fills())
        },
    )

    private fun line(parts: List<Part>) = JSONArray(
        parts.mapIndexed { i, part ->
            part(part).put("before", gapBeside(parts.getOrNull(i - 1), part)).put("grow", part.grow)
        },
    )

    private fun part(part: Part): JSONObject = when (part) {
        is Words -> json(
            "k" to "words",
            "text" to part.say.text,
            "size" to part.size.name.lowercase(),
            "centered" to part.centered,
            "id" to idOf(part.viewId),
        )

        is Picture -> picture(part)

        is Stack -> json(
            "k" to if (part.across) "line" else "column",
            "card" to part.card,
            "width" to part.width,
            "id" to idOf(part.viewId),
            "parts" to if (part.across) line(part.parts) else column(part.parts, inCard = true),
        )

        is Rows -> list(part)

        is Pages -> {
            val number = number("pages:${part.key}")
            pagers[number] = part
            json(
                "k" to "pages",
                "n" to number,
                "open" to part.open,
                "id" to idOf(part.viewId),
                "pages" to JSONArray(part.pages.map { column(it) }),
            )
        }

        is Layers -> json(
            "k" to "layers",
            "height" to part.height,
            "base" to part(part.base),
            "corners" to JSONArray(
                part.corners.map { (at, inner) ->
                    part(inner).put("at", at.name.lowercase().replace('_', '-'))
                },
            ),
        )

        is Thing -> thing(part)
    }

    private fun picture(picture: Picture) = json(
        "k" to if (picture.isProgress) "progress" else "picture",
        "height" to picture.height,
        "width" to picture.width,
        "share" to picture.share.toDouble(),
        "strong" to picture.strong,
        "label" to picture.description?.text,
        "icon" to picture.icon?.let { icon(it) },
    )

    private fun list(rows: Rows): JSONObject {
        val number = number("rows:${rows.key}")
        lists[number] = rows
        return json(
            "k" to if (rows.across) "shelf" else "list",
            "n" to number,
            "from-end" to rows.fromEnd,
            "id" to idOf(rows.viewId),
            // A line is as wide as the list, everything else keeps its distance.
            "parts" to JSONArray(rows.rows.map { part(it).put("loose", it !is Thing) }),
        )
    }

    private fun thing(thing: Thing): JSONObject = json(
        "k" to thing.kind.name.lowercase(),
        "n" to number(thing.id),
        "text" to thing.say?.text,
        "label" to thing.description?.text,
        "icon" to thing.icon?.let { icon(it) },
        "id" to idOf(thing.viewId),
        "loud" to if (thing.kind == Kind.BUTTON) thing.loud.name.lowercase() else null,
        "sub" to thing.sub?.text,
        "side" to thing.side?.text,
        "ids" to json(
            "title" to idOf(thing.rowIds.title),
            "sub" to idOf(thing.rowIds.sub),
            "side" to idOf(thing.rowIds.side),
        ),
        "end" to thing.end?.let { part(it) },
        "height" to thing.height,
        "off" to !thing.enabled,
        "on" to thing.on,
        "value" to thing.value,
        "password" to thing.password,
        "hold" to (thing.hold != null),
    )

    private fun icon(icon: Icon) = json("path" to icon.data, "mirrors" to icon.mirrors)

    /** Pages that were not made with care have no ids. */
    private fun idOf(viewId: Int): String? =
        if (tidy && viewId != 0) resources.getResourceEntryName(viewId) else null

    private fun number(name: String): Int = numbers.getOrPut(name) {
        names += name
        names.lastIndex
    }

    /** What isn't there is left out. */
    private fun json(vararg fields: Pair<String, Any?>) = JSONObject().apply {
        fields.forEach { (name, value) -> if (value != null && value != false) put(name, value) }
    }

    private fun css(color: Int): String {
        val alpha = (color ushr 24) / 255f
        return "rgba(${color shr 16 and 0xFF}, ${color shr 8 and 0xFF}, ${color and 0xFF}, $alpha)"
    }
}
