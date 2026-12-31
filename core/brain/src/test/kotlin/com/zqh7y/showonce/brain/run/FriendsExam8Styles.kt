package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

internal enum class Tabs8 { TOP, BOTTOM, NONE }

/** How a messenger builds its pages. Every one of the ten has its own tree, and none is like one of the exams before. */
internal abstract class Style8(
    val app: String,
    val packageName: String,
    val ids: Boolean,
    val isWide: Boolean = false,
    val isWeb: Boolean = false,
    /** Without words in the field the send button is a microphone. */
    val changesToMic: Boolean = false,
    val tabs: Tabs8 = Tabs8.BOTTOM,
    /** All, people, groups: small buttons above the list. */
    val hasChips: Boolean = false,
    val rowHigh: Int = 176,
    /** The camera of the phone itself: "use picture", "once more". */
    val usesPhoneCamera: Boolean = false,
    /** A sheet asks first: with or without picture. */
    val hasCallSheet: Boolean = false,
    /** The field has the cursor as soon as a chat opens. */
    val opensKeyboard: Boolean = false,
    /** The list says "Delivered" or "New message" and never what was written. */
    val hidesWords: Boolean = false,
    /** Only the last message of his says how far it got. */
    val stateOnlyLast: Boolean = false,
    val namesStickers: Boolean = true,
    /** The search is a wide box above the list and no picture. */
    val hasSearchBox: Boolean = false,
    /** Camera and stickers stand behind the field and not before it. */
    val toolsBehind: Boolean = false,
    /** What a message answers to is a text of its own above it. Whoever draws his messages himself has it all in one. */
    val quotesApart: Boolean = true,
) {
    /** The name of an id in the app. Some shorten them all to the same. */
    open fun idName(name: String): String = name

    protected fun full(p: Phone8, name: String) = p.id(name)?.let { "$packageName:id/$it" }

    open fun ScreenBuilder.frame(p: Phone8, inside: ScreenBuilder.() -> Unit) = inside()

    open fun ScreenBuilder.title(p: Phone8, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("header_title"), box = upper(box))
        sub?.let { text(it, p.id("header_subtitle"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone8, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone8, label: String, name: String, box: Box): Int = button(label, p.id(name), box = box)

    open fun ScreenBuilder.tab(p: Phone8, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        group(p.id("nav_$name"), clickable = true, description = if (news > 0) "$label, ${p.say("unread", news)}" else label, role = Role.TAB, box = box) {
            text(label, p.id("nav_label"), box = part(p, box, 10, 80, 50, 95))
        }

    /** A small button that stays pressed. */
    open fun ScreenBuilder.chip(p: Phone8, label: String, name: String, isOn: Boolean, box: Box): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "pill"), text = label, clickable = true, checkable = true, checked = isOn, box = box))

    open fun ScreenBuilder.note(p: Phone8, text: String, name: String, box: Box) {
        text(text, p.id(name), box = box)
    }

    open fun ScreenBuilder.rowList(p: Phone8, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("rv_items"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box)

    open fun ScreenBuilder.writer(p: Phone8, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone8, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "btn_submit"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 65)

    protected fun lower(b: Box) = Box(b.left, b.top + 68, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone8, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.job.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }

    protected fun Line8.said() = listOfNotNull(head, quote?.let { "« $it »" }, what).joinToString("\n")
}

/** What stands below the name in a list, with the one who wrote it. */
private fun Row8.line() = listOfNotNull(by, under.ifEmpty { null }).joinToString(": ")

/** Views with ids. The picture of a person is a button of its own, a tick beside the words says how far his own message got. */
private object Fennick8 : Style8("Fennick", "com.fennick.im", ids = true, changesToMic = true, hasChips = true, rowHigh = 184) {
    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box) = group(p.id("contact_row"), clickable = true, box = box) {
        p.photo(icon(p.say("picof", r.name), p.id("contact_photo"), box = part(p, box, 2, 15, 10, 90)), r)
        text(r.name, p.id("contact_name"), box = part(p, box, 18, 66, 10, 48))
        r.badge?.let { icon(it, p.id("contact_sign"), clickable = false, box = part(p, box, 67, 76, 10, 44)) }
        r.time?.let { text(it, p.id("contact_date"), box = part(p, box, 78, 98, 10, 44)) }
        r.state?.let { icon(it, p.id("contact_tick"), clickable = false, box = part(p, box, 18, 22, 55, 88)) }
        text(if (r.state != null) r.under else r.line(), p.id("contact_last"), box = part(p, box, if (r.state != null) 23 else 18, 84, 52, 90))
        if (r.unread > 0) text("${r.unread}", p.id("contact_count"), box = part(p, box, 88, 98, 52, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        group(p.id("main_layout"), box = box) {
            l.from?.let { text(it, p.id("group_sender"), box = part(p, box, 3, 60, 0, 30)) }
            text(l.said(), p.id("message_words"), box = part(p, box, 3, 74, 30, 100))
            text(l.at, p.id("message_date"), box = part(p, box, 75, 89, 50, 100))
            state?.let { icon(it, p.id("message_tick"), clickable = false, box = part(p, box, 90, 98, 50, 100)) }
        }
    }
}

/** It draws its rows and messages itself: each one is a single node, in a row that is a sentence for the blind. No ids. */
private object Oriole8 : Style8("Oriole", "org.oriole.talk", ids = false, tabs = Tabs8.BOTTOM, changesToMic = true, rowHigh = 156, toolsBehind = true, quotesApart = false) {
    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box) = node(
        Node(
            role = Role.GROUP,
            description = listOfNotNull(r.name, r.badge, p.say("unread", r.unread).takeIf { r.unread > 0 }, r.line().ifEmpty { null }, r.time, r.state).joinToString(". "),
            clickable = true,
            longClickable = true,
            selected = r.isSelected,
            box = box,
        ),
    )

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        node(Node(role = Role.GROUP, text = listOfNotNull(l.from, l.said(), listOfNotNull(l.at, state).joinToString(", ")).joinToString("\n"), longClickable = true, box = box))
    }
}

/** What a browser puts around a page. */
internal abstract class Web8(app: String, isWide: Boolean, tabs: Tabs8, hasChips: Boolean = false, rowHigh: Int) :
    Style8(app, "net.heronbrowser", ids = false, isWide = isWide, isWeb = true, tabs = tabs, hasChips = hasChips, rowHigh = rowHigh) {
    val site = "web.${app.lowercase()}.example"

    override fun ScreenBuilder.frame(p: Phone8, inside: ScreenBuilder.() -> Unit) {
        val wide = if (p.isWide) 2180 else 1080
        p.address(this, Box(120, 5, wide - 160, 80))
        group(role = Role.WEB, box = Box(0, 85, wide, 2400)) { group(box = Box(0, 85, wide, 2400), inside = inside) }
        p.install(this, Box(0, 2_285, wide, 2_395))
    }

    override fun ScreenBuilder.sign(p: Phone8, label: String, name: String, box: Box) = button(label, box = box)

    override fun ScreenBuilder.tab(p: Phone8, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        group(clickable = true, role = Role.TAB, box = box) { text(if (news > 0) "$label ($news)" else label, box = part(p, box, 5, 95, 10, 90)) }

    override fun ScreenBuilder.chip(p: Phone8, label: String, name: String, isOn: Boolean, box: Box) = button(label, selected = isOn, box = box)

    override fun ScreenBuilder.sendButton(p: Phone8, label: String, box: Box, isOn: Boolean) = button(label, enabled = isOn, box = box)
}

/** A site on the phone: in a row only the name is a link, and each message begins with a line of its own that says who and when. */
private object Pennant8 : Web8("Pennant", isWide = false, tabs = Tabs8.TOP, hasChips = true, rowHigh = 172) {
    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box): Int {
        var link = 0
        group(box = box) {
            icon(null, clickable = false, box = part(p, box, 2, 13, 10, 90))
            link = node(Node(role = Role.TEXT, text = r.name, clickable = true, box = part(p, box, 15, 70, 6, 50)))
            r.time?.let { text(it, box = part(p, box, 80, 98, 8, 44)) }
            text(listOfNotNull(r.badge, r.line().ifEmpty { null }).joinToString(" · "), box = part(p, box, 15, 84, 54, 92))
            if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 54, 92))
        }
        return link
    }

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        text(listOfNotNull(if (l.mine) you else l.from ?: name, l.at, state).joinToString(" · "), box = part(p, box, 0, 100, 0, 36))
        text(l.said(), box = part(p, box, 0, 100, 38, 100))
    }
}

/** A tablet with ids. The row itself is marked, and who wrote last is a text of its own. */
private object Tamarack8 : Style8("Tamarack", "com.tamarack.pad", ids = true, isWide = true, tabs = Tabs8.BOTTOM, hasChips = true, rowHigh = 188) {
    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box): Int {
        var row = 0
        group(p.id("thread_frame"), box = box) {
            row = node(Node(role = Role.GROUP, viewId = full(p, "thread_item"), clickable = true, selected = r.isSelected, box = box))
            text(r.name, p.id("thread_title"), box = part(p, box, 14, 66, 8, 48))
            r.badge?.let { text(it, p.id("thread_tag"), box = part(p, box, 67, 80, 8, 48)) }
            r.time?.let { text(it, p.id("thread_time"), box = part(p, box, 81, 98, 8, 44)) }
            r.by?.let { text(it, p.id("thread_author"), box = part(p, box, 14, 34, 52, 90)) }
            text(r.under, p.id("thread_preview"), box = part(p, box, if (r.by == null) 14 else 35, 86, 52, 90))
            if (r.unread > 0) icon(p.say("unread", r.unread), p.id("thread_dot"), clickable = false, box = part(p, box, 90, 97, 55, 85))
        }
        return row
    }

    override fun ScreenBuilder.rowList(p: Phone8, box: Box, inside: ScreenBuilder.() -> Unit) = list(p.id("thread_list"), box = box, inside = inside)

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "outgoing" else "incoming"), box = box) {
            text(l.said(), p.id("body"), box = part(p, box, 2, 98, 0, 58))
            text(listOfNotNull(l.from, l.at).joinToString(" "), p.id("footer_time"), box = part(p, box, 2, 40, 62, 100))
            state?.let { text(it, p.id("footer_state"), box = part(p, box, 42, 98, 62, 100)) }
        }
    }
}

/** Every id is two letters that mean nothing. When a message was written stands only in its description, and only the last one says how far it got. */
private object Wrenly8 : Style8("Wrenly", "com.wrenly.android", ids = true, tabs = Tabs8.NONE, rowHigh = 180, stateOnlyLast = true, hasSearchBox = true, toolsBehind = true) {
    override fun idName(name: String) = "${'a' + Math.floorMod(name.hashCode(), 26)}${'a' + Math.floorMod(name.hashCode() / 26, 26)}"

    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box) = group(p.id("inbox_row"), clickable = true, box = box) {
        text(r.name, p.id("inbox_name"), box = part(p, box, 16, 70, 10, 48))
        text(listOfNotNull(r.badge, r.line().ifEmpty { null }, r.time).joinToString(" · "), p.id("inbox_digest"), box = part(p, box, 16, 84, 52, 90))
        if (r.unread > 0) icon(p.say("unread", r.unread), p.id("inbox_dot"), clickable = false, box = part(p, box, 92, 96, 40, 60))
    }

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        text(l.said(), p.id("direct_text"), description = "${if (l.mine) you else l.from ?: name}, ${l.at}: ${l.said()}", box = part(p, box, 0, 100, 0, 62))
        state?.let { text(it, p.id("direct_state"), box = part(p, box, 50, 100, 64, 100)) }
    }
}

/** A site on a tablet, built like a table. The first letter of the name stands before it as a picture. */
private object Saltbox8 : Web8("Saltbox", isWide = true, tabs = Tabs8.NONE, rowHigh = 166) {
    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box) = group(clickable = true, box = box) {
        group(box = part(p, box, 1, 13, 6, 94)) { text(r.name.take(1), box = part(p, box, 4, 10, 30, 70)) }
        group(box = part(p, box, 14, 76, 6, 94)) {
            text(r.name, box = part(p, box, 15, 74, 8, 48))
            text(r.line(), box = part(p, box, 15, 74, 54, 92))
        }
        group(box = part(p, box, 77, 99, 6, 94)) {
            text(listOfNotNull(r.time, r.badge).joinToString(" "), box = part(p, box, 78, 98, 8, 48))
            if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 54, 92))
        }
        if (r.isSelected) node(Node(role = Role.GROUP, selected = true, state = "current", box = part(p, box, 0, 1, 0, 100)))
    }

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            group(box = part(p, box, 0, 28, 0, 100)) { text(if (l.mine) you else l.from ?: name, box = part(p, box, 1, 27, 0, 60)) }
            group(box = part(p, box, 29, 78, 0, 100)) { text(l.said(), box = part(p, box, 30, 77, 0, 100)) }
            group(box = part(p, box, 79, 100, 0, 100)) {
                text(l.at, box = part(p, box, 80, 99, 0, 48))
                state?.let { text(it, box = part(p, box, 80, 99, 50, 100)) }
            }
        }
    }
}

/** Like Flutter: there is no text at all, every word is in a description, and a row or a message has one with several lines. */
private object Minnow8 : Style8("Minnow", "app.minnow", ids = false, tabs = Tabs8.BOTTOM, rowHigh = 178, usesPhoneCamera = true, quotesApart = false) {
    private fun ScreenBuilder.says(words: String, box: Box, isButton: Boolean = false, isOn: Boolean = false, enabled: Boolean = true) =
        node(Node(role = if (isButton) Role.BUTTON else Role.GROUP, description = words, clickable = isButton, enabled = enabled, selected = isOn, box = box))

    override fun ScreenBuilder.title(p: Phone8, title: String, sub: String?, box: Box, isChat: Boolean) {
        says(listOfNotNull(title, sub).joinToString("\n"), box)
    }

    override fun ScreenBuilder.note(p: Phone8, text: String, name: String, box: Box) {
        says(text, box)
    }

    override fun ScreenBuilder.sign(p: Phone8, label: String, name: String, box: Box) = says(label, box, isButton = true)

    override fun ScreenBuilder.word(p: Phone8, label: String, name: String, box: Box) = says(label, box, isButton = true)

    override fun ScreenBuilder.tab(p: Phone8, label: String, name: String, isOn: Boolean, news: Int, box: Box) = says(if (news > 0) "$news\n$label" else label, box, isButton = true, isOn = isOn)

    override fun ScreenBuilder.sendButton(p: Phone8, label: String, box: Box, isOn: Boolean) = says(label, box, isButton = true, enabled = isOn)

    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box) =
        node(
            Node(
                role = Role.GROUP,
                description = listOfNotNull(
                    r.name,
                    r.badge,
                    r.line().ifEmpty {
                        null
                    },
                    r.time,
                    "${r.unread}".takeIf { r.unread > 0 },
                ).joinToString("\n"),
                clickable = true,
                box = box,
            ),
        )

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        says(listOfNotNull(l.from, l.said(), l.at, state).joinToString("\n"), box)
    }
}

/** Compose without ids. Whoever presses "call" chooses with or without picture first. The time and the state of a message are one text. */
private object Cobalt8 : Style8("Cobalt", "io.cobalt.messages", ids = false, changesToMic = true, tabs = Tabs8.TOP, rowHigh = 168, hasCallSheet = true) {
    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box) = group(clickable = true, box = box) {
        icon(p.say("picof", r.name), clickable = false, box = part(p, box, 2, 13, 12, 88))
        text(r.name, box = part(p, box, 15, 60, 8, 48))
        r.badge?.let { text(it, box = part(p, box, 61, 78, 8, 48)) }
        text(r.line(), box = part(p, box, 15, 84, 52, 90))
        r.time?.let { text(it, box = part(p, box, 80, 98, 8, 40)) }
        if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.from?.let { text(it, box = part(p, box, 3, 60, 0, 28)) }
            text(l.said(), box = part(p, box, 3, 97, 30, 68))
            text(listOfNotNull(l.at, state).joinToString(" "), box = part(p, box, 50, 97, 70, 100))
        }
    }
}

/** A tablet with Compose, no ids. The title of a chat is a button, and everything he wrote has "You" above it. */
private object Larch8 : Style8("Larch", "me.larch.messenger", ids = false, isWide = true, tabs = Tabs8.TOP, rowHigh = 174, opensKeyboard = true) {
    override fun ScreenBuilder.title(p: Phone8, title: String, sub: String?, box: Box, isChat: Boolean) {
        if (!isChat) {
            text(title, box = upper(box))
            sub?.let { text(it, box = lower(box)) }
            return
        }
        p.on(
            group(clickable = true, box = box) {
                text(title, box = upper(box))
                sub?.let { text(it, box = lower(box)) }
            },
            "x:title",
        ) {}
    }

    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box) = node(Node(role = Role.BUTTON, clickable = true, selected = r.isSelected, box = box)).also {
        group(box = box) {
            group(box = part(p, box, 14, 99, 6, 50)) {
                text(r.name, box = part(p, box, 14, 66, 8, 48))
                text(listOfNotNull(r.badge, r.time).joinToString(" · "), box = part(p, box, 67, 98, 8, 48))
            }
            text(r.line(), box = part(p, box, 14, 86, 54, 92))
            if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 54, 92))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text(if (l.mine) you else l.from ?: name, box = part(p, box, 2, 40, 0, 32))
            text(l.at, box = part(p, box, 42, 60, 0, 32))
            state?.let { text(it, box = part(p, box, 62, 98, 0, 32)) }
            text(l.said(), box = part(p, box, 2, 98, 36, 100))
        }
    }
}

/** For streaks. The list says only that something came or was opened, and at the end of each row there is a button for a picture. The stickers have no names. */
private object Quince8 : Style8("Quince", "com.quince.snaps", ids = true, tabs = Tabs8.BOTTOM, rowHigh = 170, hidesWords = true, namesStickers = false) {
    override fun ScreenBuilder.row(p: Phone8, r: Row8, number: Int, box: Box) = group(p.id("feed_cell"), clickable = true, box = box) {
        text(r.name, p.id("feed_name"), box = part(p, box, 15, 66, 8, 48))
        text(listOfNotNull(r.under.ifEmpty { null }, r.time, r.flames?.let { "$it🔥" }, r.badge).joinToString("  ·  "), p.id("feed_status"), box = part(p, box, 15, 80, 52, 90))
        if (r.key.startsWith("chat:")) p.camera(icon(p.say("camto", r.name), p.id("feed_camera"), box = part(p, box, 85, 98, 20, 80)), r)
    }

    override fun ScreenBuilder.bubble(p: Phone8, l: Line8, state: String?, you: String, name: String, box: Box) {
        group(p.id("chat_message"), box = box) {
            text((if (l.mine) you else l.from ?: name).uppercase(), p.id("chat_sender"), box = part(p, box, 3, 50, 0, 34))
            text(l.said(), p.id("chat_words"), box = part(p, box, 3, 97, 36, 100))
            text(listOfNotNull(l.at, state).joinToString(" "), p.id("chat_when"), box = part(p, box, 52, 97, 0, 34))
        }
    }
}

internal val styles8: List<Style8> = listOf(Fennick8, Oriole8, Pennant8, Tamarack8, Wrenly8, Saltbox8, Minnow8, Cobalt8, Larch8, Quince8)
