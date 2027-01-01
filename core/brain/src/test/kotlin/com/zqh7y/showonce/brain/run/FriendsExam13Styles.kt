package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

internal enum class Tabs13 { TOP, BOTTOM, NONE }

/** The one small place where an app says which account is on: the title of the list, the last tab, or the hint in the field of a chat. */
internal enum class Account13 { TITLE, TAB, HINT }

/** When the messages were written: beside each of them, or on a line of its own where a pause was. */
internal enum class Times13 { EACH, PAUSES, NONE }

/** How a messenger builds its pages. Every one of the eight has its own tree. */
internal abstract class Style13(
    val app: String,
    val packageName: String,
    val ids: Boolean,
    val account: Account13,
    val isWide: Boolean = false,
    val isWeb: Boolean = false,
    /** Without words in the field the send button is a microphone. */
    val changesToMic: Boolean = false,
    val tabs: Tabs13 = Tabs13.BOTTOM,
    /** All, favourites, unread: small buttons above the list. */
    val hasChips: Boolean = false,
    val rowHigh: Int = 176,
    /** The camera of the phone itself: "OK", "again". */
    val usesPhoneCamera: Boolean = false,
    /** The field has the cursor as soon as a chat opens. */
    val opensKeyboard: Boolean = false,
    /** The list says "Opened" or "New message" and never what was written. */
    val hidesWords: Boolean = false,
    /** Only the last message of his says how far it got. */
    val stateOnlyLast: Boolean = false,
    val namesStickers: Boolean = true,
    /** Camera and stickers stand in a row of their own above the field. */
    val toolsAbove: Boolean = false,
    /** The newest message stands first in the tree, though it is the lowest on the glass. */
    val isNewestFirst: Boolean = false,
    /** The button for a new chat floats over the lower corner of the list. */
    val floatsPen: Boolean = false,
    /** The search is a long bar below the title, not a small picture beside it. */
    val hasSearchBar: Boolean = false,
    /** "2 h" in the list instead of the time of the day. */
    val isRelative: Boolean = false,
    val times: Times13 = Times13.EACH,
    /** Who wrote it stands once above all messages that follow each other, not at every message. */
    val headsSenders: Boolean = false,
    /** A button for a video call stands beside the one for a voice call. */
    val hasVideo: Boolean = false,
    /** A row "Archive" stands above the chats on every day. */
    val showsArchive: Boolean = false,
    /** Round faces with little notes stand above the list on every day. A press opens the note, not the chat. */
    val hasNotes: Boolean = false,
    /** There is no send button at all, only the key of the keyboard sends. */
    val isEnterOnly: Boolean = false,
) {
    open fun idName(name: String): String = name

    protected fun full(p: Phone13, name: String) = p.id(name)?.let { if (':' in it) it else "$packageName:id/$it" }

    /** How an app says how far a message got. */
    open fun says(p: Phone13, s: State13): String = p.w(s.word)

    open fun ScreenBuilder.frame(p: Phone13, inside: ScreenBuilder.() -> Unit) = inside()

    /** What lies around the messages of a chat. Returns what can be scrolled. */
    open fun ScreenBuilder.messages(p: Phone13, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("messages"), box = box, inside = inside)

    /** What lies around the field and its buttons. */
    open fun ScreenBuilder.foot(p: Phone13, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(p.id("composer"), box = box, inside = inside)
    }

    open fun ScreenBuilder.title(p: Phone13, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("toolbar_title"), box = upper(box))
        sub?.let { text(it, p.id("toolbar_subtitle"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone13, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone13, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), text = label, clickable = true, box = box))

    /** [name]: one of the three or four tabs, [label] is how it is called. */
    open fun ScreenBuilder.tab(p: Phone13, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        node(Node(role = Role.TAB, viewId = full(p, "nav_$name"), text = label, description = if (news > 0) "$label, ${p.say("news", news)}" else null, clickable = true, selected = isOn, box = box))

    /** A small button that stays pressed. */
    open fun ScreenBuilder.chip(p: Phone13, label: String, name: String, isOn: Boolean, box: Box): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "chip_$name"), text = label, clickable = true, selected = isOn, box = box))

    open fun ScreenBuilder.note(p: Phone13, text: String, name: String, box: Box) {
        node(Node(role = Role.TEXT, viewId = full(p, name), text = text, box = box))
    }

    open fun ScreenBuilder.rowList(p: Phone13, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("recycler"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box)

    /** The name above the messages that follow each other. */
    open fun ScreenBuilder.sender(p: Phone13, who: String, at: String, box: Box) = note(p, who, "sender", box)

    open fun ScreenBuilder.writer(p: Phone13, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone13, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "send"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 62)

    protected fun lower(b: Box) = Box(b.left, b.top + 66, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone13, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }
}

/** What stands below the name in a list, with the one who wrote it. */
private fun Row13.line() = listOfNotNull(by, under.ifEmpty { null }).joinToString(": ")

/**
 * Views with ids, built like the inbox of a big app for pictures. Its title is the name of the account. Words and time of a row are one text, a small camera stands at
 * the end of each row. Her face stands beside her messages, nothing beside his. "Send" is a word and comes only when something is in the field.
 */
private object Quillo13 : Style13(
    "Quillo", "com.quillo.android", ids = true, account = Account13.TITLE, tabs = Tabs13.NONE, rowHigh = 180, changesToMic = true, hasSearchBar = true, hasVideo = true, isRelative = true,
    stateOnlyLast = true, times = Times13.PAUSES, hasNotes = true,
) {
    override fun idName(name: String) = "direct_$name"

    override fun ScreenBuilder.title(p: Phone13, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = group(p.id("thread_title_container"), clickable = isChat, box = box) {
            text(title, p.id("thread_title"), box = upper(box))
            sub?.let { text(it, p.id("thread_subtitle"), box = lower(box)) }
        }
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box) = group(p.id("row_inbox_container"), clickable = true, box = box) {
        p.photo(icon(null, p.id("row_inbox_avatar"), box = part(p, box, 2, 15, 10, 90)), r)
        text(r.name, p.id("row_inbox_username"), box = part(p, box, 17, 72, 8, 46))
        text(listOfNotNull(r.line().ifEmpty { null }, r.time).joinToString(" · ").ifEmpty { " " }, p.id("row_inbox_digest"), box = part(p, box, 17, 72, 52, 92))
        r.badge?.let { text(it, p.id("row_inbox_label"), box = part(p, box, 73, 84, 52, 92)) }
        if (r.unread > 0) icon(p.say("news", r.unread), p.id("row_inbox_dot"), clickable = false, box = part(p, box, 75, 79, 14, 40))
        if (r.key.startsWith("chat:")) p.camera(icon(p.w("camera"), p.id("row_inbox_camera"), box = part(p, box, 86, 98, 15, 85)), r)
    }

    override fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box) {
        group(p.id("message_content"), box = box) {
            if (!l.mine) icon(p.say("photoof", l.from ?: name), p.id("message_sender_avatar"), clickable = false, box = part(p, box, 0, 9, 30, 100))
            l.quote?.let { text(it, p.id("message_reply_preview"), box = part(p, box, 11, 98, 0, 26)) }
            text(l.what, p.id("message_text"), box = part(p, box, 11, 98, 28, 70))
            state?.let { text(it, p.id("message_status"), box = part(p, box, 50, 98, 72, 100)) }
        }
    }

    override fun ScreenBuilder.sendButton(p: Phone13, label: String, box: Box, isOn: Boolean) =
        node(Node(role = Role.BUTTON, viewId = full(p, "composer_send"), text = label, clickable = true, enabled = isOn, box = box))
}

/** Compose without ids. A row is one single thing that reads out as a sentence and has nothing inside. In a chat words and time lie flat in the list, no group holds them together. */
private object Corvid13 : Style13(
    "Corvid",
    "im.corvid.chat",
    ids = false,
    account = Account13.HINT,
    hasChips = true,
    rowHigh = 162,
    isNewestFirst = true,
    floatsPen = true,
) {
    override fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box) = node(
        Node(
            role = Role.GROUP,
            description = listOfNotNull(r.name, p.say("news", r.unread).takeIf { r.unread > 0 }, r.badge, r.line().ifEmpty { null }, r.state, r.time).joinToString(", "),
            clickable = true,
            longClickable = true,
            box = box,
        ),
    )

    override fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box) {
        l.from?.let { text(it, box = part(p, box, 2, 60, 0, 22)) }
        l.quote?.let { text("↩ $it", box = part(p, box, 2, 98, 0, 26)) }
        text(l.what, box = part(p, box, 2, 98, 28, 66))
        text(listOfNotNull(l.at, state).joinToString(" · "), box = part(p, box, if (l.mine) 40 else 2, if (l.mine) 98 else 60, 70, 100))
    }

    override fun ScreenBuilder.chip(p: Phone13, label: String, name: String, isOn: Boolean, box: Box) =
        group(role = Role.BUTTON, clickable = true, isSelected = isOn, box = box) { text(label, box = part(p, box, 10, 90, 10, 90)) }

    override fun ScreenBuilder.word(p: Phone13, label: String, name: String, box: Box) = group(clickable = true, box = box) { text(label, box = part(p, box, 5, 95, 10, 90)) }
}

/**
 * React Native. The id of a row ends with the number the server gave the chat, so it stays the same wherever the row stands. Behind each row lie two buttons that only
 * a swipe shows. His messages and hers have different ids, each with its time and, if it is his, its state.
 */
private object Pallas13 : Style13(
    "Pallas", "app.pallas", ids = true, account = Account13.TAB, rowHigh = 170, floatsPen = true, hasSearchBar = true, hasVideo = true, showsArchive = true,
) {
    override fun idName(name: String) = name.replace('_', '-')

    override fun ScreenBuilder.title(p: Phone13, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(listOfNotNull(title, sub).joinToString("\n"), p.id(if (isChat) "chat-header" else "screen-header"), box = box)
    }

    override fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box): Int {
        listOf("tomute", "toarchive").forEachIndexed { k, name ->
            node(Node(role = Role.BUTTON, viewId = full(p, "swipe-$name"), description = p.w(name), clickable = true, visible = false, box = part(p, box, 70 + k * 15, 85 + k * 15, 0, 100)))
        }
        return group(p.id("conversation-${Integer.toUnsignedString(r.key.hashCode() * 31, 36)}"), clickable = true, box = box) {
            icon(p.say("photoof", r.name), clickable = false, box = part(p, box, 2, 14, 10, 90))
            text(r.name, box = part(p, box, 16, 70, 8, 46))
            r.time?.let { text(it, box = part(p, box, 78, 98, 8, 46)) }
            text(r.line().ifEmpty { " " }, box = part(p, box, 16, 80, 52, 92))
            r.state?.let { icon(it, clickable = false, box = part(p, box, 72, 77, 8, 46)) }
            r.badge?.let { text(it, box = part(p, box, 81, 90, 52, 92)) }
            if (r.unread > 0) text("${r.unread}", p.id("unread-count"), box = part(p, box, 91, 98, 52, 92))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "message-outgoing" else "message-incoming"), box = box) {
            l.from?.let { text(it, box = part(p, box, 2, 60, 0, 22)) }
            l.quote?.let { group(p.id("message-quote"), box = part(p, box, 2, 98, 0, 26)) { text(it, box = part(p, box, 3, 97, 0, 26)) } }
            text(l.what, p.id("message-text"), box = part(p, box, 2, 98, 28, 66))
            text(l.at, p.id("message-time"), box = part(p, box, 2, 30, 70, 100))
            state?.let { text(it, p.id("message-state"), box = part(p, box, 32, 98, 70, 100)) }
        }
    }

    override fun ScreenBuilder.word(p: Phone13, label: String, name: String, box: Box) =
        group(p.id(name), role = Role.BUTTON, clickable = true, box = box) { text(label, box = part(p, box, 5, 95, 10, 90)) }
}

/**
 * Flutter, where everything that belongs together is melted into one thing: a row, a message and the title are each one description of several lines. A tab says which
 * one of three it is.
 */
private object Marlo13 : Style13(
    "Marlo", "dev.marlo.talk", ids = false, account = Account13.TITLE, tabs = Tabs13.TOP, rowHigh = 174, usesPhoneCamera = true, toolsAbove = true, changesToMic = true,
) {
    private fun ScreenBuilder.says(words: String, box: Box, role: Role = Role.GROUP, isOn: Boolean = false, enabled: Boolean = true) =
        node(Node(role = role, description = words, clickable = role == Role.BUTTON || role == Role.TAB, enabled = enabled, selected = isOn, box = box))

    override fun ScreenBuilder.frame(p: Phone13, inside: ScreenBuilder.() -> Unit) {
        group(box = Box(0, 0, 1080, 2400)) { group(box = Box(0, 0, 1080, 2400)) { group(box = Box(0, 0, 1080, 2400), inside = inside) } }
    }

    override fun ScreenBuilder.title(p: Phone13, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = says(listOfNotNull(title, sub).joinToString("\n"), box, if (isChat) Role.BUTTON else Role.GROUP)
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.note(p: Phone13, text: String, name: String, box: Box) {
        says(text, box)
    }

    override fun ScreenBuilder.sign(p: Phone13, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.word(p: Phone13, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.chip(p: Phone13, label: String, name: String, isOn: Boolean, box: Box) = says(label, box, Role.BUTTON, isOn = isOn)

    override fun ScreenBuilder.tab(p: Phone13, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        says("$label\n${p.say("tabof", 1 + listOf("chats", "updates", "calls").indexOf(name))}", box, Role.TAB, isOn = isOn)

    override fun ScreenBuilder.sendButton(p: Phone13, label: String, box: Box, isOn: Boolean) = says(label, box, Role.BUTTON, enabled = isOn)

    override fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box) =
        says(listOfNotNull(r.name, r.time, r.badge, r.line().ifEmpty { null }, "${r.unread}".takeIf { r.unread > 0 }).joinToString("\n"), box, Role.BUTTON)

    override fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box) {
        says(listOfNotNull(l.from, l.quote?.let { "↩ $it" }, l.what, listOfNotNull(l.at, state).joinToString(" ")).joinToString("\n"), box)
    }
}

/** What a browser puts around a page. */
internal abstract class Web13(
    app: String,
    isWide: Boolean,
    account: Account13,
    tabs: Tabs13,
    rowHigh: Int,
    hasChips: Boolean = false,
    stateOnlyLast: Boolean = false,
    isRelative: Boolean = false,
    hasSearchBar: Boolean = false,
    headsSenders: Boolean = false,
    times: Times13 = Times13.EACH,
) : Style13(
    app, "org.skerry.browser", ids = false, account = account, isWide = isWide, isWeb = true, tabs = tabs, rowHigh = rowHigh, hasChips = hasChips, stateOnlyLast = stateOnlyLast,
    hasSearchBar = hasSearchBar, isRelative = isRelative, headsSenders = headsSenders, times = times,
) {
    val site = "${app.lowercase()}.example/inbox"

    override fun ScreenBuilder.frame(p: Phone13, inside: ScreenBuilder.() -> Unit) {
        val wide = if (p.isWide) 2160 else 1080
        p.address(this, Box(20, 5, wide - 240, 80))
        group(role = Role.WEB, description = if (p.isElsewhere) p.w("weather") else app, box = Box(0, 85, wide, 2400), inside = inside)
    }
}

/**
 * A site on the phone. Over each row lies a link without words that only names the chat; name, words and time stand beside it in the tree and can't be pressed.
 * In a chat her messages have her face, his have a line with time and state.
 */
private object Tidepool13 : Web13("Tidepool", isWide = false, account = Account13.HINT, tabs = Tabs13.BOTTOM, rowHigh = 158) {
    override fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box): Int {
        var n = 0
        group(box = box) {
            n = node(Node(role = Role.BUTTON, description = r.name, clickable = true, box = box))
            icon(null, clickable = false, box = part(p, box, 2, 14, 10, 90))
            group(box = part(p, box, 16, 98, 6, 48)) {
                text(r.name, box = part(p, box, 16, 66, 8, 46))
                r.time?.let { text(it, box = part(p, box, 78, 98, 8, 46)) }
            }
            group(box = part(p, box, 16, 98, 50, 94)) {
                r.state?.let { icon(it, clickable = false, box = part(p, box, 16, 20, 54, 90)) }
                text(r.line().ifEmpty { " " }, box = part(p, box, if (r.state == null) 16 else 21, 78, 52, 92))
                r.badge?.let { text(it, box = part(p, box, 79, 90, 52, 92)) }
                if (r.unread > 0) text("${r.unread}", box = part(p, box, 91, 98, 52, 92))
            }
        }
        return n
    }

    override fun ScreenBuilder.tab(p: Phone13, label: String, name: String, isOn: Boolean, news: Int, box: Box) = group(clickable = true, isSelected = isOn, box = box) {
        icon(null, clickable = false, box = part(p, box, 35, 65, 5, 50))
        text(if (news > 0) "$label ($news)" else label, box = part(p, box, 10, 90, 55, 95))
    }

    override fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            if (!l.mine) icon(l.from ?: name, clickable = false, box = part(p, box, 0, 9, 30, 100))
            group(box = part(p, box, 11, 99, 0, 100)) {
                l.quote?.let { text("“$it”", box = part(p, box, 12, 98, 0, 26)) }
                text(l.what, box = part(p, box, 12, 98, 28, 66))
                text(listOfNotNull(l.at, state).joinToString(", "), box = part(p, box, 40, 98, 70, 100))
            }
        }
    }
}

/** Views with ids on a tablet, two panes. The first letter of a name stands as a text of its own before the name, and the button of the last tab is his account. */
private object Osprey13 : Style13(
    "Osprey",
    "com.osprey.messages",
    ids = true,
    account = Account13.TAB,
    isWide = true,
    rowHigh = 168,
    floatsPen = true,
    hasVideo = true,
) {
    override fun ScreenBuilder.title(p: Phone13, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id(if (isChat) "detail_toolbar_name" else "list_toolbar_name"), box = upper(box)).also { if (isChat) p.head(it) }
        sub?.let { text(it, p.id(if (isChat) "detail_toolbar_line" else "list_toolbar_line"), box = lower(box)) }
    }

    override fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box) = group(p.id("list_item"), clickable = true, isSelected = r.isOpen, box = box) {
        group(p.id("avatar_frame"), box = part(p, box, 2, 14, 10, 90)) { text(r.name.take(1), p.id("avatar_letter"), box = part(p, box, 4, 12, 20, 80)) }
        text(r.name, p.id("item_name"), box = part(p, box, 16, 70, 8, 46))
        r.time?.let { text(it, p.id("item_time"), box = part(p, box, 78, 98, 8, 46)) }
        text(r.line().ifEmpty { " " }, p.id("item_snippet"), box = part(p, box, 16, 78, 52, 92))
        r.state?.let { icon(it, p.id("item_state"), clickable = false, box = part(p, box, 72, 77, 8, 46)) }
        r.badge?.let { icon(it, p.id("item_badge"), clickable = false, box = part(p, box, 80, 87, 52, 92)) }
        if (r.unread > 0) text("${r.unread}", p.id("item_count"), box = part(p, box, 89, 98, 52, 92))
    }

    override fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "bubble_right" else "bubble_left"), box = box) {
            l.from?.let { text(it, p.id("bubble_author"), box = part(p, box, 2, 60, 0, 22)) }
            l.quote?.let { text(it, p.id("bubble_quote"), box = part(p, box, 2, 98, 0, 26)) }
            text(l.what, p.id("bubble_text"), box = part(p, box, 2, 98, 28, 66))
            text(listOfNotNull(l.at, state).joinToString(" · "), p.id("bubble_meta"), box = part(p, box, 30, 98, 70, 100))
        }
    }
}

/** A site on a tablet. A small button with options stands at the end of each row. Who wrote and when is one text above the messages that follow each other. */
private object Larkspur13 : Web13(
    "Larkspur", isWide = true, account = Account13.TITLE, tabs = Tabs13.NONE, rowHigh = 154, hasChips = true, stateOnlyLast = true, hasSearchBar = true, headsSenders = true, times = Times13.NONE,
) {
    override fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box): Int {
        var n = 0
        group(box = box) {
            n = group(clickable = true, isSelected = r.isOpen, box = part(p, box, 1, 88, 2, 98)) {
                text(if (r.unread > 0) "${r.name} (${r.unread})" else r.name, box = part(p, box, 3, 62, 8, 46))
                text(listOfNotNull(r.badge, r.time).joinToString(" · ").ifEmpty { " " }, box = part(p, box, 64, 87, 8, 46))
                text(r.line().ifEmpty { " " }, box = part(p, box, 3, 87, 52, 92))
            }
            if (r.key.startsWith("chat:")) p.options(icon(p.say("options", r.name), box = part(p, box, 89, 98, 20, 80)), r)
        }
        return n
    }

    override fun ScreenBuilder.messages(p: Phone13, box: Box, inside: ScreenBuilder.() -> Unit): Int {
        var n = 0
        group(box = box) { n = list(box = box, inside = inside) }
        return n
    }

    override fun ScreenBuilder.sender(p: Phone13, who: String, at: String, box: Box) {
        text("$who  $at", box = box)
    }

    override fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.quote?.let { group(clickable = true, box = part(p, box, 2, 98, 0, 26)) { text(it, box = part(p, box, 3, 97, 0, 26)) } }
            text(l.what, box = part(p, box, 2, 98, 28, 66))
            state?.let { text(it, box = part(p, box, 40, 98, 70, 100)) }
        }
    }
}

/**
 * For pictures and streaks, without ids. The list never shows what was written; how it stands, how long ago and the streak are one text. There is no send button,
 * only the key of the keyboard sends. The stickers have no names.
 */
private object Zesti13 : Style13(
    "Zesti", "com.zesti.app", ids = false, account = Account13.TAB, rowHigh = 166, hidesWords = true, namesStickers = false, opensKeyboard = true, stateOnlyLast = true, isRelative = true,
    times = Times13.NONE, headsSenders = true, isEnterOnly = true, floatsPen = true,
) {
    override fun ScreenBuilder.row(p: Phone13, r: Row13, number: Int, box: Box) = group(clickable = true, box = box) {
        p.photo(icon(null, box = part(p, box, 2, 13, 10, 90)), r)
        text(r.name, box = part(p, box, 15, 82, 8, 48))
        text(listOfNotNull(r.under.ifEmpty { null }, r.time, r.flames?.let { "$it🔥" } ?: r.badge).joinToString(" · ").ifEmpty { " " }, box = part(p, box, 15, 82, 52, 92))
        if (r.key.startsWith("chat:")) p.camera(icon(p.w("camera"), box = part(p, box, 85, 98, 15, 85)), r)
    }

    override fun ScreenBuilder.bubble(p: Phone13, l: Line13, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.quote?.let { text(it, box = part(p, box, 2, 98, 0, 28)) }
            text(l.what, box = part(p, box, 2, 98, 30, 68))
            state?.let { text(it, box = part(p, box, 2, 98, 70, 100)) }
        }
    }
}

internal val styles13: List<Style13> = listOf(Quillo13, Corvid13, Pallas13, Marlo13, Tidepool13, Osprey13, Larkspur13, Zesti13)
