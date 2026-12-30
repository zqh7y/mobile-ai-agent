package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

/** How a messenger builds its pages. Every one of the eight has its own tree. */
internal abstract class Style4(val app: String, val packageName: String, val ids: Boolean, val isWide: Boolean = false, val changesToMic: Boolean = false) {
    open fun ScreenBuilder.frame(p: Phone4, inside: ScreenBuilder.() -> Unit) = inside()

    open fun ScreenBuilder.title(p: Phone4, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("title"), box = Box(box.left, box.top, box.right, box.top + 65))
        sub?.let { text(it, p.id("subtitle"), box = Box(box.left, box.top + 68, box.right, box.bottom)) }
    }

    /** A button that is a picture. [isPlain]: without its name nobody could tell what it is for. */
    open fun ScreenBuilder.sign(p: Phone4, label: String, name: String, box: Box, isPlain: Boolean = false): Int = icon(label, p.id(name), box = box)

    open fun ScreenBuilder.word(p: Phone4, label: String, name: String, box: Box): Int = button(label, p.id(name), box = box)

    open fun ScreenBuilder.note(p: Phone4, text: String, name: String, box: Box) {
        text(text, p.id(name), box = box)
    }

    open fun ScreenBuilder.circle(p: Phone4, name: String, box: Box): Int = icon(name, p.id("favourite"), box = box)

    open fun ScreenBuilder.rowList(p: Phone4, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("list"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit): Int

    abstract fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box)

    open fun ScreenBuilder.writer(p: Phone4, hint: String, name: String, text: String, box: Box, key: String, isOn: Boolean = true, set: (String) -> Unit) {
        val n = node(
            Node(
                role = Role.FIELD, viewId = p.id(name)?.let { "$packageName:id/$it" }, hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true,
                enabled = isOn, focused = p.isWriting, box = box,
            ),
        )
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone4, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = p.id("send")?.let { "$packageName:id/$it" }, description = label, clickable = true, enabled = isOn, box = box))

    /** Something without a text that is only spoken. */
    protected fun ScreenBuilder.spoken(p: Phone4, said: String, name: String, box: Box, clickable: Boolean = false) =
        node(Node(role = Role.GROUP, viewId = p.id(name)?.let { "$packageName:id/$it" }, description = said, box = box, clickable = clickable))

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone4, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.job.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }
}

/** Classic Android: every part has an id, the list counts its rows. The send button takes the place of the microphone. */
private object Larkpost4 : Style4("Larkpost", "net.larkpost.mobile", ids = true, changesToMic = true) {
    override fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit) =
        row(p.id("conversation"), number = number, box = box) {
            icon(null, p.id("face"), clickable = false, box = part(p, box, 2, 14, 10, 90))
            text(r.name, p.id("who"), box = part(p, box, 17, 70, 8, 48))
            text(r.under, p.id("line"), box = part(p, box, 17, 70, 52, 90))
            r.time?.let { text(it, p.id("when"), box = part(p, box, 80, 98, 8, 40)) }
            if (r.unread > 0) text("${r.unread}", p.id("bubble_count"), box = part(p, box, 88, 98, 52, 90))
            button(part(p, box, 72, 98, 45, 95))
        }

    override fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box) {
        group(p.id("bubble"), box = box) {
            l.from?.let { text(it, p.id("author"), box = part(p, box, 2, 40, 0, 30)) }
            text(l.what, p.id("body"), box = part(p, box, 2, 70, 30, 100))
            text(l.at, p.id("clock"), box = part(p, box, 72, 86, 50, 100))
            state?.let { icon(it, p.id("state"), clickable = false, box = part(p, box, 88, 98, 50, 100)) }
        }
    }
}

/** Compose: no ids, the texts of a message are one node, the title is a button. */
private object Tumbo4 : Style4("Tumbo", "chat.tumbo", ids = false) {
    override fun ScreenBuilder.title(p: Phone4, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = group(clickable = isChat, box = box) {
            text(title, box = Box(box.left + 10, box.top, box.right, box.top + 65))
            sub?.let { text(it, box = Box(box.left + 10, box.top + 68, box.right, box.bottom)) }
        }
        if (isChat) p.on(n, "x:title") {}
    }

    override fun ScreenBuilder.rowList(p: Phone4, box: Box, inside: ScreenBuilder.() -> Unit) = node(Node(role = Role.GROUP, box = box, scrollable = true)).also { inside() }

    override fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit) = group(clickable = true, box = box) {
        text(r.name, box = part(p, box, 17, 70, 8, 48))
        r.time?.let { text(it, box = part(p, box, 80, 98, 8, 40)) }
        text(r.under, box = part(p, box, 17, 78, 52, 90))
        if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
        button(part(p, box, 72, 98, 45, 95))
    }

    override fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box) {
        text(listOfNotNull(l.from, l.what, l.at, state).joinToString(" "), box = box)
    }
}

/** Rows and messages without any text: all of it is said in one description. */
private object Quibble4 : Style4("Quibble", "com.quibbleapp", ids = true) {
    override fun ScreenBuilder.title(p: Phone4, title: String, sub: String?, box: Box, isChat: Boolean) {
        spoken(p, listOfNotNull(title, sub).joinToString(", "), "header", box)
    }

    override fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit): Int {
        val said = listOfNotNull(r.name, r.under, r.time, p.job.w.getValue("unread").replace("%", "${r.unread}").takeIf { r.unread > 0 }).joinToString(". ")
        val n = button(null, p.id("cell"), description = said, role = Role.GROUP, box = if (r.button == null) box else part(p, box, 0, 70, 0, 100))
        button(part(p, box, 72, 98, 20, 80))
        return n
    }

    override fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box) {
        spoken(p, listOfNotNull(if (l.mine) you else l.from ?: name, l.what, l.at, state).joinToString(", "), "cell_message", box)
    }
}

/** A page of the web: links, words instead of pictures, and the page scrolls as a whole. */
private object Vesta4 : Style4("Vesta", "org.vesta.web", ids = false) {
    override fun ScreenBuilder.frame(p: Phone4, inside: ScreenBuilder.() -> Unit) {
        node(Node(role = Role.WEB, box = Box(0, 60, 1080, 2400), scrollable = true)).also { p.scrolls(it) }
        inside()
    }

    override fun ScreenBuilder.sign(p: Phone4, label: String, name: String, box: Box, isPlain: Boolean) = button(label, box = box)

    override fun ScreenBuilder.circle(p: Phone4, name: String, box: Box) = button(name, role = Role.TEXT, box = box)

    override fun ScreenBuilder.rowList(p: Phone4, box: Box, inside: ScreenBuilder.() -> Unit) = group(box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit): Int {
        var link = 0
        group(box = box) {
            link = button(r.name, role = Role.TEXT, box = part(p, box, 3, 70, 8, 48))
            text(listOfNotNull(r.time, r.under).joinToString(" · "), box = part(p, box, 3, 70, 52, 90))
            if (r.unread > 0) text("(${r.unread})", box = part(p, box, 88, 98, 52, 90))
            button(part(p, box, 72, 98, 20, 80))
        }
        return link
    }

    override fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box) {
        text("${if (l.mine) you else l.from ?: name} ${l.at}", box = part(p, box, 0, 60, 0, 40))
        text(l.what, box = part(p, box, 0, 100, 42, 100))
        state?.let { text(it, box = part(p, box, 62, 100, 0, 40)) }
    }

    override fun ScreenBuilder.sendButton(p: Phone4, label: String, box: Box, isOn: Boolean) = button(label, enabled = isOn, box = box)
}

/** A tablet: the list and the chat stand side by side. The name of the open chat is marked in the list. */
private object Nordlys4 : Style4("Nordlys", "no.nordlys.tablet", ids = true, isWide = true) {
    override fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit) = row(p.id("thread"), number = number, box = box) {
        node(Node(role = Role.TEXT, viewId = "$packageName:id/thread_name", text = r.name, selected = r.isSelected, box = part(p, box, 5, 70, 8, 48)))
        text(r.under, p.id("thread_text"), box = part(p, box, 5, 70, 52, 90))
        r.time?.let { text(it, p.id("thread_time"), box = part(p, box, 80, 98, 8, 40)) }
        if (r.unread > 0) text("${r.unread}", p.id("thread_new"), box = part(p, box, 88, 98, 52, 90))
        button(part(p, box, 72, 98, 45, 95))
    }

    override fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box) {
        l.from?.let { text(it, p.id("sender"), box = part(p, box, 0, 50, 0, 30)) }
        text(l.what, p.id("content"), box = part(p, box, 0, 65, 32, 100))
        text(listOfNotNull(l.at, state).joinToString(" "), p.id("meta"), box = part(p, box, 66, 100, 50, 100))
    }
}

/** Made with a kit for two systems: everything flat, small pictures without a name, only the send button has an id. */
private object Pebble4 : Style4("Pebble", "io.pebble.talk", ids = false) {
    override fun ScreenBuilder.sign(p: Phone4, label: String, name: String, box: Box, isPlain: Boolean) = when {
        name == "up" -> button("‹", role = Role.TEXT, box = box)
        name.endsWith("_off") -> button("✕", role = Role.TEXT, box = box)
        else -> icon(label.takeIf { isPlain }, box = box)
    }

    override fun ScreenBuilder.circle(p: Phone4, name: String, box: Box) = group(clickable = true, box = box) {
        text(name.take(1), box = part(p, box, 20, 80, 5, 60))
        text(name, box = part(p, box, 0, 100, 65, 100))
    }

    override fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit) = group(clickable = true, box = box) {
        text(r.name.take(1), box = part(p, box, 3, 13, 20, 80))
        r.time?.let { text(it, box = part(p, box, 80, 98, 8, 40)) }
        text(r.name, box = part(p, box, 17, 70, 8, 48))
        text(r.under, box = part(p, box, 17, 70, 52, 90))
        if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
        button(part(p, box, 72, 98, 45, 95))
    }

    override fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text(l.what, box = part(p, box, 2, 68, 10, 100))
            text(listOfNotNull(l.at, state).joinToString(" · "), box = part(p, box, 70, 100, 50, 100))
        }
    }

    override fun ScreenBuilder.sendButton(p: Phone4, label: String, box: Box, isOn: Boolean) =
        node(Node(role = Role.GROUP, viewId = "composer-send", clickable = true, enabled = isOn, box = box))
}

/** One node for each thing, its lines below one another in the description. */
private object Harbor4 : Style4("Harbor", "app.harbor.im", ids = false) {
    override fun ScreenBuilder.title(p: Phone4, title: String, sub: String?, box: Box, isChat: Boolean) {
        spoken(p, listOfNotNull(title, sub).joinToString("\n"), "title", box, clickable = isChat).also { if (isChat) p.on(it, "x:title") {} }
    }

    override fun ScreenBuilder.word(p: Phone4, label: String, name: String, box: Box) = button(null, description = label, box = box)

    override fun ScreenBuilder.note(p: Phone4, text: String, name: String, box: Box) {
        spoken(p, text, name, box)
    }

    override fun ScreenBuilder.rowList(p: Phone4, box: Box, inside: ScreenBuilder.() -> Unit) = node(Node(role = Role.LIST, box = box, scrollable = true)).also { inside() }

    override fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit): Int {
        val said = listOfNotNull(r.name, r.time, r.under, "${r.unread}".takeIf { r.unread > 0 }).joinToString("\n")
        val n = button(null, description = said, role = Role.GROUP, box = if (r.button == null) box else part(p, box, 0, 70, 0, 100))
        button(part(p, box, 72, 98, 20, 80))
        return n
    }

    override fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box) {
        spoken(p, listOfNotNull(l.from, l.what, l.at, state).joinToString("\n"), "message", box)
    }
}

/** Everything behind the first page is a sheet over the list, in a window of its own. The time stands in front of the name. */
private object Ordo4 : Style4("Ordo", "com.ordo.messages", ids = true, changesToMic = true) {
    override fun ScreenBuilder.frame(p: Phone4, inside: ScreenBuilder.() -> Unit) {
        if (p.page == "home") return inside()
        text(p.job.w.getValue("chats"), p.id("title"), box = p.at(150, 10, 780, 60))
        window(box = Box(0, 70, 1080, 2400), inside = inside)
    }

    override fun ScreenBuilder.row(p: Phone4, r: Row4, number: Int, box: Box, button: ScreenBuilder.(Box) -> Unit) = group(p.id("item"), clickable = true, box = box) {
        r.time?.let { text(it, p.id("item_time"), box = part(p, box, 2, 15, 8, 48)) }
        text(r.name, p.id("item_title"), box = part(p, box, 17, 70, 8, 48))
        text(if (r.unread > 0) "(${r.unread}) ${r.under}" else r.under, p.id("item_text"), box = part(p, box, 17, 70, 52, 90))
        button(part(p, box, 72, 98, 45, 95))
    }

    override fun ScreenBuilder.bubble(p: Phone4, l: Line4, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "out" else "in"), box = box) {
            text(listOfNotNull(l.from, l.what).joinToString(": "), p.id("words"), box = part(p, box, 2, 98, 0, 58))
            text(listOfNotNull(l.at, state).joinToString(", "), p.id("words_info"), box = part(p, box, 40, 98, 60, 100))
        }
    }
}

internal val styles4: List<Style4> = listOf(Larkpost4, Tumbo4, Quibble4, Vesta4, Nordlys4, Pebble4, Harbor4, Ordo4)
