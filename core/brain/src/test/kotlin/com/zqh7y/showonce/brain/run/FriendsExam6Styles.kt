package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

/** How a messenger builds its pages. Every one of the nine has its own tree. */
internal abstract class Style6(val app: String, val packageName: String, val ids: Boolean, val isWide: Boolean = false, val isWeb: Boolean = false, val changesToMic: Boolean = false) {
    val tabsOnTop get() = isWeb || isWide

    open fun ScreenBuilder.frame(p: Phone6, inside: ScreenBuilder.() -> Unit) = inside()

    open fun ScreenBuilder.title(p: Phone6, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("title"), box = upper(box))
        sub?.let { text(it, p.id("subtitle"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone6, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone6, label: String, name: String, box: Box): Int = button(label, p.id(name), box = box)

    open fun ScreenBuilder.tab(p: Phone6, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        group(p.id("nav_$name"), clickable = true, description = if (news > 0) "$label, ${p.say("unread", news)}" else label, role = Role.TAB, box = box) {
            text(label, p.id("nav_label"), box = part(p, box, 10, 70, 50, 95))
            if (news > 0) text("$news", p.id("nav_badge"), box = part(p, box, 60, 85, 5, 45))
        }

    open fun ScreenBuilder.note(p: Phone6, text: String, name: String, box: Box) {
        text(text, p.id(name), box = box)
    }

    open fun ScreenBuilder.rowList(p: Phone6, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("items"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box): Int

    /** A grey row that isn't loaded yet. */
    open fun ScreenBuilder.greyRow(p: Phone6, box: Box) {
        group(p.id("shimmer"), box = box) { group(box = part(p, box, 3, 12, 20, 80)) {} }
    }

    abstract fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box)

    open fun ScreenBuilder.writer(p: Phone6, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone6, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "send_btn"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun full(p: Phone6, name: String) = p.id(name)?.let { "$packageName:id/$it" }

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 65)

    protected fun lower(b: Box) = Box(b.left, b.top + 68, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone6, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.job.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }

    protected fun Line6.said() = listOfNotNull(quote?.let { "↪ $it" }, what).joinToString("\n")
}

/** Views with ids. The picture is "Picture of ..." and a button of its own, the time and the state share a node in the bubble. */
private object Pebble6 : Style6("Pebble", "io.pebble.messenger", ids = true, changesToMic = true) {
    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box) = row(p.id("dialog_item"), number = number, box = box) {
        val ring = if (r.hasStory) ", ${p.job.w["newstory"]}" else ""
        icon(p.say("photoof", r.name) + ring, p.id("avatar"), clickable = false, box = part(p, box, 2, 14, 10, 90))
        group(p.id("dialog_body"), box = part(p, box, 16, 99, 5, 95)) {
            text(r.name, p.id("dialog_title"), box = part(p, box, 17, 60, 8, 48))
            r.badge?.let { text(it, p.id("dialog_status"), box = part(p, box, 61, 80, 8, 48)) }
            r.time?.let { text(it, p.id("dialog_date"), box = part(p, box, 82, 98, 8, 40)) }
            text(r.under, p.id("dialog_last"), box = part(p, box, 17, 80, 52, 90))
            if (r.unread > 0) text("${r.unread}", p.id("dialog_new"), box = part(p, box, 88, 98, 52, 90))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        group(p.id("message_root"), box = box) {
            l.from?.let { text(it, p.id("message_author"), box = part(p, box, 3, 60, 0, 30)) }
            text(l.said(), p.id("message_body"), box = part(p, box, 3, 76, 30, 100))
            text(l.at, p.id("message_info"), description = listOfNotNull(l.at, state).joinToString(", "), box = part(p, box, 78, 98, 50, 100))
        }
    }
}

/** Compose without ids: a button is an empty box around a picture, a row has loose texts with the time first. */
private object Larkspur6 : Style6("Larkspur", "app.larkspur", ids = false) {
    override fun ScreenBuilder.sign(p: Phone6, label: String, name: String, box: Box) = group(clickable = true, box = box) { icon(label, clickable = false, box = part(p, box, 20, 80, 20, 80)) }

    override fun ScreenBuilder.sendButton(p: Phone6, label: String, box: Box, isOn: Boolean): Int {
        val n = node(Node(role = Role.BUTTON, clickable = true, enabled = isOn, description = label, box = box))
        return n
    }

    override fun ScreenBuilder.word(p: Phone6, label: String, name: String, box: Box) = group(clickable = true, box = box) { text(label, box = part(p, box, 8, 92, 20, 80)) }

    override fun ScreenBuilder.title(p: Phone6, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = group(clickable = isChat, box = box) {
            text(title, box = upper(box))
            sub?.let { text(it, box = lower(box)) }
        }
        if (isChat) p.on(n, "x:title") {}
    }

    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box) = group(clickable = true, box = box) {
        r.time?.let { text(it, box = part(p, box, 82, 98, 8, 40)) }
        text(r.name, box = part(p, box, 14, 60, 8, 48))
        r.badge?.let { text(it, box = part(p, box, 61, 80, 8, 48)) }
        text(r.under, box = part(p, box, 14, 84, 52, 90))
        if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        l.from?.let { text(it, box = part(p, box, 0, 50, 0, 30)) }
        text(l.said(), box = part(p, box, 0, 74, 32, 100))
        text(listOfNotNull(l.at, state).joinToString(" "), box = part(p, box, 76, 100, 40, 100))
    }
}

/** The row that takes the press has no words at all: it lies as an empty sheet over the texts, which are its neighbours in the tree. */
private object Tandem6 : Style6("Tandem", "com.tandemtalk.mobile", ids = false, changesToMic = true) {
    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box): Int {
        var sheet = 0
        group(box = box) {
            text(r.name, box = part(p, box, 15, 60, 8, 48))
            r.badge?.let { text(it, box = part(p, box, 61, 80, 8, 48)) }
            text(r.under, box = part(p, box, 15, 80, 52, 90))
            r.time?.let { text(it, box = part(p, box, 82, 98, 8, 40)) }
            if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
            sheet = node(Node(role = Role.GROUP, clickable = true, box = box))
        }
        return sheet
    }

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.from?.let { text(it, box = part(p, box, 3, 60, 0, 30)) }
            text(l.said(), box = part(p, box, 3, 97, 30, 72))
            text(l.at, box = part(p, box, 3, 25, 74, 100))
            state?.let { text(it, box = part(p, box, 28, 97, 74, 100)) }
        }
    }
}

/** Flutter: every piece is one node, its words stand in the description, line by line. */
private object Wicket6 : Style6("Wicket", "dev.wicket.wicket_app", ids = false) {
    private fun ScreenBuilder.said(what: String, box: Box, isPressed: Boolean = false, isImage: Boolean = false) =
        node(Node(role = if (isImage) Role.IMAGE else Role.GROUP, description = what, clickable = isPressed, box = box))

    override fun ScreenBuilder.title(p: Phone6, title: String, sub: String?, box: Box, isChat: Boolean) {
        said(listOfNotNull(title, sub).joinToString("\n"), box)
    }

    override fun ScreenBuilder.word(p: Phone6, label: String, name: String, box: Box) = node(Node(role = Role.BUTTON, description = label, clickable = true, box = box))

    override fun ScreenBuilder.tab(p: Phone6, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        node(Node(role = Role.GROUP, description = listOfNotNull("$news".takeIf { news > 0 }, p.say("tabof", label)).joinToString("\n"), clickable = true, selected = isOn, box = box))

    override fun ScreenBuilder.note(p: Phone6, text: String, name: String, box: Box) {
        said(text, box)
    }

    override fun ScreenBuilder.rowList(p: Phone6, box: Box, inside: ScreenBuilder.() -> Unit) = list(role = Role.GROUP, box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box) =
        said(listOfNotNull(r.name, r.badge, r.under.ifEmpty { null }, r.time, "${r.unread}".takeIf { r.unread > 0 }).joinToString("\n"), box, isPressed = true, isImage = true)

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        said(listOfNotNull(l.from, l.said(), l.at, state).joinToString("\n"), box)
    }
}

/** For streaks: the number of the days stands in the row and grows, bubbles have no time, and who wrote it stands above in capitals. */
private object Flare6 : Style6("Flarely", "com.flarely.android", ids = true, changesToMic = true) {
    override fun ScreenBuilder.title(p: Phone6, title: String, sub: String?, box: Box, isChat: Boolean) {
        group(p.id("chat_header"), box = box) {
            text(title, p.id("display_name"), box = upper(box))
            sub?.let { text(it, p.id("presence"), box = lower(box)) }
        }
    }

    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box) = group(p.id("feed_cell"), clickable = true, box = box) {
        text(r.name, p.id("feed_name"), box = part(p, box, 15, 60, 8, 48))
        r.badge?.let { text(it, p.id("feed_mood"), box = part(p, box, 61, 80, 8, 48)) }
        text(listOfNotNull(r.under.ifEmpty { null }, r.time).joinToString(" · "), p.id("feed_info"), box = part(p, box, 15, 80, 52, 90))
        r.flames?.let { text("$it🔥", p.id("feed_streak"), box = part(p, box, 82, 98, 8, 48)) }
        if (r.unread > 0) icon(p.say("unread", r.unread), p.id("feed_dot"), clickable = false, box = part(p, box, 88, 98, 52, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        group(p.id("snap_cell"), box = box) {
            text((if (l.mine) you else l.from ?: name).uppercase(), p.id("snap_who"), box = part(p, box, 3, 50, 0, 34))
            text(l.said(), p.id("snap_text"), box = part(p, box, 3, 97, 36, 100))
            state?.let { text(it, p.id("snap_status"), box = part(p, box, 52, 97, 0, 34)) }
        }
    }
}

/** What a browser puts around a page. */
internal abstract class Web6(app: String, isWide: Boolean) : Style6(app, "com.sailfin.browser", ids = false, isWide = isWide, isWeb = true) {
    val site = "web.${app.lowercase()}.example"

    /** What stands in the empty address bar. */
    open val addressHint get() = "address"

    override fun ScreenBuilder.frame(p: Phone6, inside: ScreenBuilder.() -> Unit) {
        val wide = if (isWide) 2180 else 1080
        p.address(this, Box(110, 5, wide - 160, 80))
        group(role = Role.WEB, description = null, box = Box(0, 85, wide, 2400), inside = inside)
    }

    override fun ScreenBuilder.sign(p: Phone6, label: String, name: String, box: Box) = button(label, box = box)

    override fun ScreenBuilder.tab(p: Phone6, label: String, name: String, isOn: Boolean, news: Int, box: Box) = button(
        if (news >
            0
        ) {
            "$label ($news)"
        } else {
            label
        },
        role = Role.TEXT,
        selected = isOn,
        box = box,
    )

    override fun ScreenBuilder.sendButton(p: Phone6, label: String, box: Box, isOn: Boolean) = button(label, enabled = isOn, box = box)
}

/** A site on the phone: a row is a link with a label for the blind, a bubble is named after who wrote it and when. */
private object Opal6 : Web6("Opaline", isWide = false) {
    override fun ScreenBuilder.rowList(p: Phone6, box: Box, inside: ScreenBuilder.() -> Unit) = list(role = Role.LIST, box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box): Int {
        val label = listOfNotNull(r.name, r.badge, p.say("unread", r.unread).takeIf { r.unread > 0 }).joinToString(", ")
        return group(clickable = true, description = label, role = Role.TEXT, box = box) {
            text(r.name, box = part(p, box, 3, 60, 8, 48))
            r.time?.let { text(it, box = part(p, box, 80, 98, 8, 48)) }
            text(r.under, box = part(p, box, 3, 84, 52, 90))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text("${if (l.mine) you else l.from ?: name}, ${l.at}", box = part(p, box, 2, 60, 0, 40))
            text(l.said(), box = part(p, box, 2, 98, 42, 100))
            state?.let { text(it, box = part(p, box, 62, 98, 0, 40)) }
        }
    }
}

/** A tablet with ids: list and chat side by side in two frames, the marked row says so by its state only. */
private object Palisade6 : Style6("Palisade", "net.palisade.tab", ids = true, isWide = true) {
    /** The words of a row. In every other job they lie inside of what takes the press, else beside it. */
    private fun ScreenBuilder.words(p: Phone6, r: Row6, box: Box) {
        text(r.name, p.id("thread_name"), box = part(p, box, 14, 60, 8, 48))
        r.badge?.let { text(it, p.id("thread_note"), box = part(p, box, 61, 80, 8, 48)) }
        r.time?.let { text(it, p.id("thread_time"), box = part(p, box, 82, 98, 8, 40)) }
        text(r.under, p.id("thread_text"), box = part(p, box, 14, 80, 52, 90))
        if (r.unread > 0) text("${r.unread}", p.id("thread_unread"), box = part(p, box, 88, 98, 52, 90))
    }

    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box): Int {
        if (p.job.number % 2 == 0) return row(p.id("thread"), number = number, box = box) { words(p, r, box) }
        val n = node(Node(role = Role.GROUP, viewId = "$packageName:id/thread", clickable = true, selected = r.isSelected, row = number, box = box))
        group(p.id("thread_words"), box = part(p, box, 1, 99, 4, 96)) { words(p, r, box) }
        return n
    }

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "line_mine" else "line_other"), box = box) {
            text(l.said(), p.id("line_text"), box = part(p, box, 2, 70, 0, 100))
            text(l.at, p.id("line_time"), box = part(p, box, 72, 98, 0, 48))
            state?.let { text(it, p.id("line_state"), box = part(p, box, 72, 98, 50, 100)) }
        }
    }
}

/** A site on a tablet: everything of a row is one piece of text, the name first. */
private object Cobalt6 : Web6("Cobalt", isWide = true) {
    override val addressHint get() = "omnibox"

    override fun ScreenBuilder.rowList(p: Phone6, box: Box, inside: ScreenBuilder.() -> Unit) = list(box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box) = group(clickable = true, box = box) {
        group(box = part(p, box, 2, 98, 6, 50)) {
            text(r.name, box = part(p, box, 3, 60, 6, 50))
            text(listOfNotNull(r.badge, r.time).joinToString(" · "), box = part(p, box, 62, 98, 6, 50))
        }
        text(listOfNotNull("(${r.unread})".takeIf { r.unread > 0 }, r.under).joinToString(" "), box = part(p, box, 3, 98, 54, 92))
    }

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        l.from?.let { text(it, box = part(p, box, 0, 40, 0, 30)) }
        text(l.said(), box = part(p, box, 0, 66, 32, 100))
        text(listOfNotNull(l.at, state).joinToString(" · "), box = part(p, box, 68, 100, 32, 100))
    }
}

/** A tablet with Compose, no ids: a row is one text of several lines, a bubble says in its description who wrote it. */
private object Atrium6 : Style6("Atrium", "chat.atrium.large", ids = false, isWide = true, changesToMic = true) {
    override fun ScreenBuilder.title(p: Phone6, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(listOfNotNull(title, sub).joinToString("\n"), box = box)
    }

    override fun ScreenBuilder.rowList(p: Phone6, box: Box, inside: ScreenBuilder.() -> Unit) = list(role = Role.GROUP, box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone6, r: Row6, number: Int, box: Box) = button(
        listOfNotNull(r.name, r.badge, r.under.ifEmpty { null }, r.time, "${r.unread}".takeIf { r.unread > 0 }).joinToString("\n"),
        role = Role.GROUP,
        selected = r.isSelected,
        box = box,
    )

    override fun ScreenBuilder.bubble(p: Phone6, l: Line6, state: String?, you: String, name: String, box: Box) {
        group(description = listOfNotNull(if (l.mine) you else l.from ?: name, l.at, state).joinToString(", "), box = box) { text(l.said(), box = part(p, box, 3, 97, 5, 95)) }
    }
}

internal val styles6: List<Style6> = listOf(Pebble6, Opal6, Larkspur6, Palisade6, Tandem6, Cobalt6, Wicket6, Flare6, Atrium6)
