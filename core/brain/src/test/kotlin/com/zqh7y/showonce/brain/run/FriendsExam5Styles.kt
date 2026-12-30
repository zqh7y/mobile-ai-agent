package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

/** How a messenger builds its pages. Every one of the seven has its own tree. */
internal abstract class Style5(val app: String, val packageName: String, val ids: Boolean, val isWide: Boolean = false, val isWeb: Boolean = false, val changesToMic: Boolean = false) {
    /** Pages of the web have their tabs above the list, the others at the bottom. */
    val tabsOnTop get() = isWeb

    open fun idOf(name: String) = name

    open fun ScreenBuilder.frame(p: Phone5, inside: ScreenBuilder.() -> Unit) = inside()

    open fun ScreenBuilder.title(p: Phone5, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("heading"), box = Box(box.left, box.top, box.right, box.top + 65))
        sub?.let { text(it, p.id("subheading"), box = Box(box.left, box.top + 68, box.right, box.bottom)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone5, label: String, name: String, box: Box): Int = icon(label, p.id(name), box = box)

    open fun ScreenBuilder.word(p: Phone5, label: String, name: String, box: Box): Int = button(label, p.id(name), box = box)

    open fun ScreenBuilder.tab(p: Phone5, label: String, name: String, isOn: Boolean, box: Box): Int = button(label, p.id("tab_$name"), role = Role.TAB, selected = isOn, box = box)

    open fun ScreenBuilder.note(p: Phone5, text: String, name: String, box: Box) {
        text(text, p.id(name), box = box)
    }

    open fun ScreenBuilder.rowList(p: Phone5, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("rows"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone5, r: Row5, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone5, l: Line5, state: String?, you: String, name: String, box: Box)

    open fun ScreenBuilder.writer(p: Phone5, hint: String, name: String, text: String, box: Box, key: String, isOn: Boolean = true, set: (String) -> Unit) {
        val n = node(
            Node(
                role = Role.FIELD, viewId = p.id(name)?.let { "$packageName:id/$it" }, hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true,
                enabled = isOn, focused = p.isWriting(key), box = box,
            ),
        )
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone5, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = p.id("send")?.let { "$packageName:id/$it" }, description = label, clickable = true, enabled = isOn, box = box))

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone5, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.job.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }
}

/** Android with ids. A row says everything once in its description and once more in its parts, the time stands first in a bubble. */
private object Kestrel5 : Style5("Kestrel", "eu.kestrel.chat", ids = true, changesToMic = true) {
    override fun ScreenBuilder.title(p: Phone5, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = group(p.id("toolbar_who"), clickable = isChat, box = box) {
            text(title, p.id("toolbar_name"), box = Box(box.left + 10, box.top, box.right, box.top + 65))
            sub?.let { text(it, p.id("toolbar_state"), box = Box(box.left + 10, box.top + 68, box.right, box.bottom)) }
        }
        if (isChat) p.on(n, "x:title") {}
    }

    override fun ScreenBuilder.row(p: Phone5, r: Row5, number: Int, box: Box): Int {
        val said = listOfNotNull(r.name, r.badge, r.under, r.time, p.say("unread", r.unread).takeIf { r.unread > 0 }).joinToString(", ")
        return row(p.id("chat_row"), number = number, description = said, box = box) {
            icon(null, p.id("portrait"), clickable = false, box = part(p, box, 2, 14, 10, 90))
            text(r.name, p.id("row_name"), box = part(p, box, 17, 62, 8, 48))
            r.badge?.let { text(it, p.id("row_badge"), box = part(p, box, 64, 78, 8, 48)) }
            r.time?.let { text(it, p.id("row_time"), box = part(p, box, 80, 98, 8, 40)) }
            text(r.under, p.id("row_text"), box = part(p, box, 17, 78, 52, 90))
            if (r.unread > 0) text("${r.unread}", p.id("row_count"), box = part(p, box, 88, 98, 52, 90))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone5, l: Line5, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "msg_out" else "msg_in"), box = box) {
            text(l.at, p.id("msg_time"), box = part(p, box, 2, 16, 0, 45))
            l.from?.let { text(it, p.id("msg_from"), box = part(p, box, 18, 60, 0, 30)) }
            text(l.what, p.id("msg_text"), box = part(p, box, 18, 80, 30, 100))
            state?.let { icon(it, p.id("msg_state"), clickable = false, box = part(p, box, 84, 98, 50, 100)) }
        }
    }
}

/** Compose that melts a row into one node: all lines are one text. No ids at all. */
private object Mosaic5 : Style5("Mosaic", "app.mosaic.talk", ids = false) {
    override fun ScreenBuilder.title(p: Phone5, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(listOfNotNull(title, sub).joinToString("\n"), box = box)
    }

    override fun ScreenBuilder.rowList(p: Phone5, box: Box, inside: ScreenBuilder.() -> Unit) = list(role = Role.GROUP, box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone5, r: Row5, number: Int, box: Box) = button(
        listOfNotNull(r.name, r.badge, r.time, r.under.ifEmpty { null }, "${r.unread}".takeIf { r.unread > 0 }).joinToString("\n"),
        role = Role.GROUP,
        selected = r.isSelected,
        box = box,
    )

    override fun ScreenBuilder.bubble(p: Phone5, l: Line5, state: String?, you: String, name: String, box: Box) {
        text(listOfNotNull(l.from, l.what, listOfNotNull(l.at, state).joinToString(" ")).joinToString("\n"), box = box)
    }
}

/** No text anywhere, whole sentences in the descriptions. The ids are there but say nothing. */
private object Skein5 : Style5("Skein", "com.skeinapp.android", ids = true, changesToMic = true) {
    override fun idOf(name: String) = "v" + Integer.toString(name.hashCode() and 0xFFFFF, 36)

    private fun ScreenBuilder.spoken(p: Phone5, said: String, name: String, box: Box) = icon(said, p.id(name), clickable = false, box = box)

    override fun ScreenBuilder.title(p: Phone5, title: String, sub: String?, box: Box, isChat: Boolean) {
        spoken(p, title, "heading", Box(box.left, box.top, box.right, box.top + 65))
        sub?.let { spoken(p, it, "subheading", Box(box.left, box.top + 68, box.right, box.bottom)) }
    }

    override fun ScreenBuilder.word(p: Phone5, label: String, name: String, box: Box) = icon(label, p.id(name), box = box)

    override fun ScreenBuilder.note(p: Phone5, text: String, name: String, box: Box) {
        spoken(p, text, name, box)
    }

    override fun ScreenBuilder.row(p: Phone5, r: Row5, number: Int, box: Box): Int {
        val said = listOfNotNull(
            p.say("chatwith", r.name),
            r.badge,
            p.say("unread", r.unread).takeIf { r.unread > 0 },
            p.say("said", r.under).takeIf { r.under.isNotEmpty() },
            r.time,
        ).joinToString(", ")
        return button(null, p.id("cell"), description = said, role = Role.GROUP, box = box)
    }

    override fun ScreenBuilder.bubble(p: Phone5, l: Line5, state: String?, you: String, name: String, box: Box) {
        spoken(p, "${if (l.mine) you else l.from ?: name}: ${l.what}, ${listOfNotNull(l.at, state).joinToString(", ")}", "message", box)
    }
}

/** What a browser puts around a page. */
internal abstract class Web5(app: String, isWide: Boolean) : Style5(app, "org.globefox.browser", ids = false, isWide = isWide, isWeb = true) {
    override fun ScreenBuilder.frame(p: Phone5, inside: ScreenBuilder.() -> Unit) {
        val wide = if (isWide) 2180 else 1080
        p.address(this, Box(110, 5, wide - 160, 80))
        group(role = Role.WEB, box = Box(0, 85, wide, 2400), inside = inside)
    }

    override fun ScreenBuilder.sign(p: Phone5, label: String, name: String, box: Box) = button(label, box = box)

    override fun ScreenBuilder.tab(p: Phone5, label: String, name: String, isOn: Boolean, box: Box) = button(label, role = Role.TEXT, selected = isOn, box = box)

    override fun ScreenBuilder.sendButton(p: Phone5, label: String, box: Box, isOn: Boolean) = button(label, enabled = isOn, box = box)
}

/** A messenger inside the browser: a row is one link with all its words, a bubble is loose words. */
private object Fernweb5 : Web5("Fernpost", isWide = false) {
    override fun ScreenBuilder.rowList(p: Phone5, box: Box, inside: ScreenBuilder.() -> Unit) = list(role = Role.GROUP, box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone5, r: Row5, number: Int, box: Box) = group(clickable = true, role = Role.TEXT, box = box) {
        text(r.name, box = part(p, box, 3, 60, 8, 48))
        r.badge?.let { text(it, box = part(p, box, 62, 78, 8, 48)) }
        r.time?.let { text(it, box = part(p, box, 80, 98, 8, 48)) }
        text(r.under, box = part(p, box, 3, 84, 52, 90))
        if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone5, l: Line5, state: String?, you: String, name: String, box: Box) {
        l.from?.let { text(it, box = part(p, box, 0, 50, 0, 30)) }
        text(l.what, box = part(p, box, 0, 70, 32, 100))
        text(l.at, box = part(p, box, 72, 100, 0, 48))
        state?.let { text(it, box = part(p, box, 72, 100, 50, 100)) }
    }
}

/** A tablet with ids: the list and the chat side by side, the number of new messages and the time before the name. */
private object Slate5 : Style5("Slate", "ca.slate.tab", ids = true, isWide = true) {
    override fun ScreenBuilder.row(p: Phone5, r: Row5, number: Int, box: Box) = row(p.id("entry_row"), number = number, box = box) {
        if (r.unread > 0) text("${r.unread}", p.id("entry_new"), box = part(p, box, 2, 9, 20, 80))
        r.time?.let { text(it, p.id("entry_when"), box = part(p, box, 11, 26, 8, 48)) }
        node(Node(role = Role.TEXT, viewId = "$packageName:id/entry_who", text = r.name, selected = r.isSelected, box = part(p, box, 28, 76, 8, 48)))
        r.badge?.let { text(it, p.id("entry_badge"), box = part(p, box, 80, 98, 8, 48)) }
        text(r.under, p.id("entry_line"), box = part(p, box, 28, 98, 52, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone5, l: Line5, state: String?, you: String, name: String, box: Box) {
        group(p.id("post"), box = box) {
            text(listOf(if (l.mine) you else l.from ?: name, l.at).joinToString(" · "), p.id("post_head"), box = part(p, box, 2, 60, 0, 40))
            text(l.what, p.id("post_body"), box = part(p, box, 2, 98, 42, 100))
            state?.let { text(it, p.id("post_state"), box = part(p, box, 62, 98, 0, 40)) }
        }
    }
}

/** Cards in cards without ids: the picture says the name too, and every row has a small camera of its own. */
private object Dovetail5 : Style5("Dovetail", "me.dovetail", ids = false, changesToMic = true) {
    override fun ScreenBuilder.title(p: Phone5, title: String, sub: String?, box: Box, isChat: Boolean) {
        group(box = box) {
            group(box = Box(box.left, box.top, box.right, box.top + 65)) { text(title, box = Box(box.left + 5, box.top + 2, box.right, box.top + 63)) }
            sub?.let { group(box = Box(box.left, box.top + 68, box.right, box.bottom)) { text(it, box = Box(box.left + 5, box.top + 70, box.right, box.bottom)) } }
        }
    }

    override fun ScreenBuilder.row(p: Phone5, r: Row5, number: Int, box: Box): Int {
        var card = 0
        group(box = box) {
            card = group(clickable = true, box = part(p, box, 1, 84, 4, 96)) {
                icon(r.name, clickable = false, box = part(p, box, 3, 14, 15, 85))
                group(box = part(p, box, 16, 83, 6, 94)) {
                    group(box = part(p, box, 16, 83, 6, 48)) {
                        text(r.name, box = part(p, box, 17, 58, 8, 46))
                        r.badge?.let { text(it, box = part(p, box, 60, 70, 8, 46)) }
                        r.time?.let { text(it, box = part(p, box, 71, 83, 8, 46)) }
                    }
                    text(r.under, box = part(p, box, 17, 74, 52, 92))
                    if (r.unread > 0) text("${r.unread}", box = part(p, box, 76, 83, 52, 92))
                }
            }
            if (r.hasCamera) p.rowCamera(icon(p.job.w.getValue("camera"), box = part(p, box, 86, 98, 15, 85)), r)
        }
        return card
    }

    override fun ScreenBuilder.bubble(p: Phone5, l: Line5, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            group(box = part(p, box, 0, 72, 0, 100)) { text(listOfNotNull(l.from, l.what).joinToString("\n"), box = part(p, box, 2, 70, 5, 95)) }
            group(box = part(p, box, 74, 100, 0, 100)) {
                text(l.at, box = part(p, box, 75, 99, 5, 48))
                state?.let { text(it, box = part(p, box, 75, 99, 52, 95)) }
            }
        }
    }
}

/** A messenger in the browser of a tablet: list and chat side by side, only the name is the link. */
private object Quay5 : Web5("Quayside", isWide = true) {
    override fun ScreenBuilder.rowList(p: Phone5, box: Box, inside: ScreenBuilder.() -> Unit) = list(box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone5, r: Row5, number: Int, box: Box): Int {
        var link = 0
        group(box = box) {
            link = button(r.name, role = Role.TEXT, selected = r.isSelected, box = part(p, box, 3, 66, 6, 50))
            text(listOfNotNull(r.badge, r.under).joinToString(" · "), box = part(p, box, 3, 78, 54, 92))
            r.time?.let { text(it, box = part(p, box, 80, 98, 8, 48)) }
            if (r.unread > 0) text(p.say("unread", r.unread), box = part(p, box, 80, 98, 52, 90))
        }
        return link
    }

    override fun ScreenBuilder.bubble(p: Phone5, l: Line5, state: String?, you: String, name: String, box: Box) {
        group(description = "${if (l.mine) you else l.from ?: name} ${l.at}", box = box) {
            text(l.what, box = part(p, box, 2, 98, 0, 58))
            text(listOfNotNull(l.at, state).joinToString(" · "), box = part(p, box, 40, 98, 60, 100))
        }
    }
}

internal val styles5: List<Style5> = listOf(Kestrel5, Mosaic5, Skein5, Fernweb5, Slate5, Dovetail5, Quay5)
