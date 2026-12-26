package com.zqh7y.showonce.bench.pages

import com.zqh7y.showonce.model.Role

/** A word in the languages of the made-up pages. [like] are other ways to say it, [after] is what it says after the press. */
class W(val en: String, val ru: String = en, val he: String = en, val like: List<W> = emptyList(), val after: W? = null) {
    fun say(l: Lang): String = when (l) {
        Lang.EN -> en
        Lang.RU -> ru
        Lang.HE -> he
    }
}

enum class Lang { EN, RU, HE }

/** How the page was built. It decides what the accessibility tree looks like. */
enum class Toolkit { CLASSIC, COMPOSE, WEB, FLUTTER }

enum class Flow { DOWN, SIDE }

enum class Pin { NONE, TOP, BOTTOM, FLOAT }

/** One thing on a made-up page. A page is a tree of these, and a change is something done to the tree. */
class El(
    val role: Role = Role.GROUP,
    var word: W? = null,
    /** Text that is never translated: names, numbers. */
    var raw: String? = null,
    var desc: W? = null,
    var hint: W? = null,
    var id: String? = null,
    var press: Boolean = false,
    var hold: Boolean = false,
    var check: Boolean = false,
    var on: Boolean = false,
    var enabled: Boolean = true,
    var selected: Boolean = false,
    var edit: Boolean = false,
    var password: Boolean = false,
    var scroll: Boolean = false,
    /** Only the test knows it: who this thing is, whatever it says and wherever it goes. */
    var secret: String? = null,
    var flow: Flow = Flow.DOWN,
    var pin: Pin = Pin.NONE,
    var fill: Boolean = false,
    var wide: Int = 0,
    var high: Int = 0,
    var pad: Int = 0,
    /** Not part of the page the user came for: an ad, a banner. */
    var foreign: Boolean = false,
    val kids: MutableList<El> = ArrayList(),
) {
    fun all(): Sequence<El> = sequence {
        yield(this@El)
        for (k in kids) yieldAll(k.all())
    }

    fun parentOf(e: El): El? = all().firstOrNull { p -> p.kids.any { it === e } }

    fun find(secret: String): El? = all().firstOrNull { it.secret == secret }

    fun says(l: Lang): String? = raw ?: word?.say(l)

    fun copy(): El = El(
        role, word, raw, desc, hint, id, press, hold, check, on, enabled, selected, edit, password, scroll, secret, flow, pin, fill, wide, high, pad, foreign,
        kids.mapTo(ArrayList()) { it.copy() },
    )

    // ---- Building ---------------------------------------------------------------------------------------------------

    private fun put(e: El): El {
        kids += e
        return e
    }

    fun text(word: W, id: String? = null): El = put(El(Role.TEXT, word = word, id = id))

    fun say(raw: String, id: String? = null): El = put(El(Role.TEXT, raw = raw, id = id))

    fun button(word: W, id: String? = null, secret: String? = null): El =
        put(El(Role.BUTTON, word = word, id = id, press = true, secret = secret, pad = 12))

    fun icon(desc: W? = null, id: String? = null, secret: String? = null, press: Boolean = true): El =
        put(El(Role.IMAGE, desc = desc, id = id, press = press, secret = secret, wide = 48, high = 48))

    fun picture(high: Int = 180): El = put(El(Role.IMAGE, wide = 0, high = high, fill = true))

    fun field(hint: W, id: String? = null, secret: String? = null, password: Boolean = false, raw: String? = null): El =
        put(El(Role.FIELD, hint = hint, raw = raw, id = id, secret = secret, edit = true, password = password, press = true, high = 56, fill = true))

    fun toggle(word: W, on: Boolean, id: String? = null, secret: String? = null): El = row(id, secret) {
        put(El(Role.TEXT, word = word, id = "title", fill = true))
        put(El(Role.SWITCH, check = true, on = on, id = "switch_widget", wide = 52, high = 32))
    }

    fun box(word: W, on: Boolean, id: String? = null, secret: String? = null, role: Role = Role.CHECKBOX): El =
        put(El(role, word = word, id = id, secret = secret, check = true, on = on, press = true, fill = true, high = 48))

    fun side(id: String? = null, make: El.() -> Unit): El = put(El(flow = Flow.SIDE, id = id, fill = true).apply(make))

    fun down(id: String? = null, fill: Boolean = true, make: El.() -> Unit): El = put(El(flow = Flow.DOWN, id = id, fill = fill).apply(make))

    fun row(id: String? = null, secret: String? = null, make: El.() -> Unit): El =
        put(El(flow = Flow.SIDE, id = id, press = secret != null, secret = secret, fill = true, pad = 12).apply(make))

    fun list(id: String? = null, make: El.() -> Unit): El = put(El(Role.LIST, id = id, scroll = true, fill = true).apply(make))

    fun grid(id: String? = null, columns: Int, cells: List<El>): El = put(
        El(Role.GRID, id = id, scroll = true, fill = true).apply {
            for (line in cells.chunked(columns)) kids += El(flow = Flow.SIDE, fill = true, id = GRID_LINE).apply { kids += line }
        },
    )

    fun bar(pin: Pin, id: String? = null, make: El.() -> Unit): El =
        put(El(flow = Flow.SIDE, id = id, pin = pin, fill = true, pad = 8).apply(make))

    fun float(desc: W, id: String? = null, secret: String? = null): El =
        put(El(Role.BUTTON, desc = desc, id = id, press = true, secret = secret, pin = Pin.FLOAT, wide = 56, high = 56))

    companion object {
        /** The lines of a grid exist only for the layout. Android shows the cells directly inside the grid. */
        const val GRID_LINE = "#line"
    }
}

/** A dialog or a sheet on top of a page. [ofSystem]: Android itself put it there, in a window of the system. */
class Dialog(val root: El, val title: W?, val packageName: String?, val sheet: Boolean, val ofSystem: Boolean = false) {
    fun copy(): Dialog = Dialog(root.copy(), title, packageName, sheet, ofSystem)
}

class Page(
    val name: String,
    val packageName: String,
    val title: W?,
    private val back: El,
    var lang: Lang = Lang.EN,
    var toolkit: Toolkit = Toolkit.CLASSIC,
    /** A sheet or dialog that belongs to the page and was open during the show. */
    var dialog: Dialog? = null,
    var wide: Int = 411,
    var high: Int = 914,
    var textScale: Double = 1.0,
    var scrolled: Int = 0,
    var keyboard: Boolean = false,
    var ourBar: Boolean = false,
    var loading: Boolean = false,
    /** Something that came up by itself. */
    var popup: Dialog? = null,
) {
    /** The part the user works with: the sheet if there is one, otherwise the page. */
    val root: El get() = dialog?.root ?: back
    val behind: El get() = back

    fun copy(): Page =
        Page(name, packageName, title, back.copy(), lang, toolkit, dialog?.copy(), wide, high, textScale, scrolled, keyboard, ourBar, loading, popup?.copy())
}
