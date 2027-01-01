package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

internal enum class Tabs14 { TOP, BOTTOM, NONE }

/** The one small place where an app says which account is on: the title of the list, the last tab, or the hint in the field of a chat. */
internal enum class Account14 { TITLE, TAB, HINT }

/** When the messages were written: beside each of them, or on a line of its own where a pause was. */
internal enum class Times14 { EACH, PAUSES, NONE }

/** How a messenger builds its pages. Every one of the eight has its own tree. */
internal abstract class Style14(
    val app: String,
    val packageName: String,
    val ids: Boolean,
    val account: Account14,
    val isWide: Boolean = false,
    val isWeb: Boolean = false,
    /** Without words in the field the send button is a microphone. */
    val changesToMic: Boolean = false,
    val tabs: Tabs14 = Tabs14.BOTTOM,
    /** All, favourites, unread: small buttons above the list. */
    val hasChips: Boolean = false,
    val rowHigh: Int = 176,
    /** The camera of the phone itself: "OK", "retry". */
    val usesPhoneCamera: Boolean = false,
    /** The field has the cursor as soon as a chat opens. */
    val opensKeyboard: Boolean = false,
    /** The list says "Opened" or "New message" and never what was written. */
    val hidesWords: Boolean = false,
    /** Only the last message of his says how far it got. */
    val stateOnlyLast: Boolean = false,
    /** A message that is out says nothing more about it. Only "sending" and "not sent" are told. */
    val hidesSent: Boolean = false,
    val namesStickers: Boolean = true,
    /** Camera, stickers and send stand in a row of their own below the field. */
    val toolsBelow: Boolean = false,
    /** The newest message stands first in the tree, though it is the lowest on the glass. */
    val isNewestFirst: Boolean = false,
    /** The button for a new chat floats over the lower corner of the list. */
    val floatsPen: Boolean = false,
    /** The search is a long bar below the title, not a small picture beside it. */
    val hasSearchBar: Boolean = false,
    /** "2 h" in the list instead of the time of the day. */
    val isRelative: Boolean = false,
    val times: Times14 = Times14.EACH,
    /** Who wrote it stands once above all messages that follow each other, not at every message. */
    val headsSenders: Boolean = false,
    /** A button for a video call stands beside the one for a voice call. */
    val hasVideo: Boolean = false,
    /** A row "Archived" stands above the chats on every day. */
    val showsArchive: Boolean = false,
    /** Round faces stand above the list on every day. A press opens a story or a stranger, never a chat. This is how such a face is called. */
    val circles: String? = null,
    /** There is no send button at all, only the key of the keyboard sends. */
    val isEnterOnly: Boolean = false,
    /** A narrow column of groups stands beside the list. */
    val hasRail: Boolean = false,
    /** Where the send button comes later there is a thumb as long as the field is empty. One press sends it. */
    val likes: Boolean = false,
    /** What is older than a day is gone. */
    val vanishes: Boolean = false,
    /** A line "2 unread" stands in a chat above what is new. */
    val marksNew: Boolean = false,
    /** Three dots beside the title. */
    val hasMenu: Boolean = false,
    /** The hint in the field names the one he writes to. */
    val hintNames: Boolean = false,
) {
    open fun idName(name: String): String = name

    protected open fun full(p: Phone14, name: String) = p.id(name)?.let { if (':' in it) it else "$packageName:id/$it" }

    /** How an app says how far a message got. */
    open fun says(p: Phone14, s: State14): String = p.w(s.word)

    open fun ScreenBuilder.frame(p: Phone14, inside: ScreenBuilder.() -> Unit) = inside()

    /** What lies around the messages of a chat. Returns what can be scrolled. */
    open fun ScreenBuilder.messages(p: Phone14, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("messages"), box = box, inside = inside)

    /** What lies around the field and its buttons. */
    open fun ScreenBuilder.foot(p: Phone14, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(p.id("composer"), box = box, inside = inside)
    }

    open fun ScreenBuilder.title(p: Phone14, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("toolbar_title"), box = upper(box))
        sub?.let { text(it, p.id("toolbar_subtitle"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone14, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone14, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), text = label, clickable = true, box = box))

    /** [name]: one of the three or four tabs, [label] is how it is called. */
    open fun ScreenBuilder.tab(p: Phone14, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        node(Node(role = Role.TAB, viewId = full(p, "nav_$name"), text = label, description = if (news > 0) "$label, ${p.say("news", news)}" else null, clickable = true, selected = isOn, box = box))

    /** A small button that stays pressed. */
    open fun ScreenBuilder.chip(p: Phone14, label: String, name: String, isOn: Boolean, box: Box): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "chip_$name"), text = label, clickable = true, selected = isOn, box = box))

    open fun ScreenBuilder.note(p: Phone14, text: String, name: String, box: Box) {
        node(Node(role = Role.TEXT, viewId = full(p, name), text = text, box = box))
    }

    open fun ScreenBuilder.rowList(p: Phone14, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("recycler"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box)

    /** The name above the messages that follow each other. */
    open fun ScreenBuilder.sender(p: Phone14, who: String, at: String, box: Box) = note(p, who, "sender", box)

    open fun ScreenBuilder.writer(p: Phone14, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone14, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "send"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 62)

    protected fun lower(b: Box) = Box(b.left, b.top + 66, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone14, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }
}

/** What stands below the name in a list, with the one who wrote it. */
private fun Row14.line() = listOfNotNull(by, under.ifEmpty { null }).joinToString(": ")

/** A chat, and not an advertisement or a way to another page. */
private val Row14.isPerson get() = key.startsWith("chat:")

/**
 * The messenger everybody has. Views with ids, the row in two lines of their own, a face that is pressed by itself. The row has no "you": a tick with a name stands before
 * his words. In a chat time and tick stand in a small box of their own inside the balloon.
 */
private object Bramblo14 : Style14(
    "Bramblo", "com.bramblo", ids = true, account = Account14.TAB, hasChips = true, rowHigh = 184, changesToMic = true, hasSearchBar = true, hasVideo = true, floatsPen = true,
    showsArchive = true, marksNew = true, hasMenu = true,
) {
    override fun ScreenBuilder.title(p: Phone14, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = button(title, id = p.id(if (isChat) "conversation_name" else "toolbar_logo"), role = Role.TEXT, clickable = isChat, box = upper(box))
        sub?.let { text(it, p.id("conversation_status"), box = lower(box)) }
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box) = group(p.id("chat_row"), clickable = true, box = box) {
        group(p.id("chat_row_photo_frame"), box = part(p, box, 2, 15, 8, 92)) {
            p.photo(icon(p.say("photoof", r.name), p.id("chat_row_photo"), clickable = r.isPerson, box = part(p, box, 2, 15, 8, 92)), r)
        }
        group(p.id("chat_row_first_line"), box = part(p, box, 17, 98, 6, 48)) {
            text(r.name, p.id("chat_row_name"), box = part(p, box, 17, 76, 8, 46))
            r.time?.let { text(it, p.id("chat_row_date"), box = part(p, box, 78, 98, 8, 46)) }
        }
        group(p.id("chat_row_second_line"), box = part(p, box, 17, 98, 50, 94)) {
            r.state?.let { icon(it, p.id("chat_row_tick"), clickable = false, box = part(p, box, 17, 21, 54, 90)) }
            val by = r.by.takeIf { it != p.w("you") }
            text(listOfNotNull(by, r.under.ifEmpty { null }).joinToString(": ").ifEmpty { " " }, p.id("chat_row_preview"), box = part(p, box, if (r.state == null) 17 else 22, 82, 52, 92))
            r.badge?.let { icon(it, p.id("chat_row_mark"), clickable = false, box = part(p, box, 83, 89, 54, 90)) }
            if (r.unread > 0) text("${r.unread}", p.id("chat_row_count"), description = p.say("news", r.unread), box = part(p, box, 90, 98, 54, 90))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box) {
        group(p.id("balloon"), box = box) {
            l.from?.let { text(it, p.id("balloon_author"), box = part(p, box, 2, 60, 0, 24)) }
            l.quote?.let {
                group(p.id("balloon_quote"), clickable = true, box = part(p, box, 2, 98, 0, 28)) {
                    text(if (l.mine) name else you, p.id("balloon_quote_title"), box = part(p, box, 3, 30, 0, 28))
                    text(it, p.id("balloon_quote_text"), box = part(p, box, 32, 97, 0, 28))
                }
            }
            text(l.what, p.id("balloon_text"), box = part(p, box, 2, 98, 30, 68))
            group(p.id("balloon_corner"), box = part(p, box, 60, 98, 70, 100)) {
                text(l.at, p.id("balloon_date"), box = part(p, box, 60, 88, 70, 100))
                state?.let { icon(it, p.id("balloon_tick"), clickable = false, box = part(p, box, 89, 98, 70, 100)) }
            }
        }
    }
}

/**
 * Everything is drawn by hand, so there are no ids and nothing inside a thing: a row is one text of short sentences, a message is one text that ends with "Sent: 9:04 AM".
 * Folders are tabs above the list.
 */
private object Tavro14 : Style14(
    "Tavro", "org.tavro.messenger", ids = false, account = Account14.TITLE, tabs = Tabs14.NONE, hasChips = true, rowHigh = 156, changesToMic = true, floatsPen = true, showsArchive = true,
    hasMenu = true,
) {
    private fun moment(p: Phone14, mine: Boolean, at: String, state: String?) = listOfNotNull(p.say(if (mine) "sentat" else "gotat", at), state).joinToString(", ")

    override fun ScreenBuilder.title(p: Phone14, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = node(Node(description = listOfNotNull(title, sub).joinToString(", "), clickable = isChat, box = box))
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box): Int {
        val isMine = r.state != null || r.by == p.w("you")
        val news = p.say("news", r.unread).takeIf { r.unread > 0 }
        val said = listOfNotNull(r.name, r.badge, news, r.line().ifEmpty { null }, r.time?.let { moment(p, isMine, it, r.state) }).joinToString(". ")
        return node(Node(text = said, clickable = true, longClickable = true, box = box))
    }

    override fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box) {
        val said = listOfNotNull(l.from, l.quote?.let { "${p.w("replyto")} ${if (l.mine) name else you}: $it" }, l.what, moment(p, l.mine, l.at, state))
        node(Node(role = Role.TEXT, text = said.joinToString("\n"), clickable = true, longClickable = true, box = box))
    }

    override fun ScreenBuilder.chip(p: Phone14, label: String, name: String, isOn: Boolean, box: Box) =
        node(Node(role = Role.TAB, text = label, clickable = true, selected = isOn, box = box))
}

/**
 * The app for text messages that is on the phone already. Compose, whose few ids are bare words without a package. A message is a group that reads out as "Dana: words, time"
 * and has the words once more inside. Only the last one of his says below it how far it got. He writes from one of two numbers, and the hint in the field tells which.
 */
private object Postcart14 : Style14(
    "Postcart", "com.postcart.sms", ids = false, account = Account14.HINT, tabs = Tabs14.NONE, rowHigh = 170, usesPhoneCamera = true, stateOnlyLast = true, times = Times14.PAUSES,
    floatsPen = true, hasMenu = true,
) {
    override fun full(p: Phone14, name: String) = name.takeIf { !p.isInPhoneCamera }

    private fun ScreenBuilder.tagged(p: Phone14, text: String, tag: String, box: Box) = node(Node(role = Role.TEXT, viewId = full(p, tag), text = text, box = box))

    override fun ScreenBuilder.title(p: Phone14, title: String, sub: String?, box: Box, isChat: Boolean) {
        tagged(p, title, "top_app_bar_title", upper(box))
        sub?.let { tagged(p, it, "top_app_bar_subtitle", lower(box)) }
    }

    override fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box) = group(clickable = true, box = box) {
        p.photo(icon(null, clickable = r.isPerson, box = part(p, box, 2, 14, 10, 90)), r)
        tagged(p, r.name, "conversation_name", part(p, box, 16, 72, 8, 46))
        tagged(p, r.line().ifEmpty { " " }, "conversation_snippet", part(p, box, 16, 78, 52, 92))
        r.time?.let { tagged(p, it, "conversation_timestamp", part(p, box, 76, 98, 8, 46)) }
        r.badge?.let { icon(it, clickable = false, box = part(p, box, 80, 87, 52, 92)) }
        if (r.unread > 0) icon(p.say("news", r.unread), clickable = false, box = part(p, box, 90, 97, 52, 92))
    }

    override fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box) {
        group(description = "${if (l.mine) you else l.from ?: name}: ${l.what}, ${l.at}", box = part(p, box, 0, 100, 0, 72)) {
            l.quote?.let { tagged(p, it, "reply_snippet", part(p, box, 2, 98, 0, 28)) }
            tagged(p, l.what, "message_text", part(p, box, 2, 98, 30, 70))
        }
        state?.let { tagged(p, it, "message_status", part(p, box, 50, 98, 74, 100)) }
    }

    override fun ScreenBuilder.sendButton(p: Phone14, label: String, box: Box, isOn: Boolean) =
        node(Node(role = Role.BUTTON, viewId = full(p, "send_message_button"), description = p.w("sendsms"), clickable = true, enabled = isOn, box = box))
}

/**
 * Chats of a community for games. React Native without ids. Groups stand in a column beside the list. A message is one thing that reads out as "Dana, words, time", his own
 * ones with his own name, not with "you". Nothing ever says "sent": a message that is on its way says so, and then the word goes away. The hint in the field names her.
 */
private object Guildhall14 : Style14(
    "Guildhall", "gg.guildhall", ids = false, account = Account14.TAB, rowHigh = 150, isNewestFirst = true, hidesSent = true, hasVideo = true, hasRail = true, hintNames = true,
) {
    override fun ScreenBuilder.title(p: Phone14, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = group(role = if (isChat) Role.BUTTON else Role.GROUP, clickable = isChat, box = upper(box)) { text(title, box = upper(box)) }
        sub?.let { text(it, box = lower(box)) }
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box) =
        group(role = Role.BUTTON, clickable = true, description = listOfNotNull(r.name, p.say("news", r.unread).takeIf { r.unread > 0 }, r.badge).joinToString(", "), box = box) {
            icon(null, clickable = false, box = part(p, box, 2, 16, 10, 90))
            text(r.name, box = part(p, box, 18, 74, 8, 46))
            text(r.line().ifEmpty { " " }, box = part(p, box, 18, 82, 52, 92))
            r.time?.let { text(it, box = part(p, box, 76, 98, 8, 46)) }
            if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 92))
        }

    override fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box) {
        val who = if (l.mine) p.signedIn else l.from ?: name
        l.quote?.let { node(Node(description = "${p.w("replyto")} ${if (l.mine) name else p.signedIn}, $it", clickable = true, box = part(p, box, 2, 98, 0, 26))) }
        node(Node(description = listOfNotNull(who, l.what, l.at, state).joinToString(", "), longClickable = true, box = part(p, box, 0, 100, if (l.quote == null) 0 else 28, 100)))
    }

    override fun ScreenBuilder.word(p: Phone14, label: String, name: String, box: Box) =
        group(role = Role.BUTTON, clickable = true, box = box) { text(label, box = part(p, box, 5, 95, 10, 90)) }

    override fun ScreenBuilder.tab(p: Phone14, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        node(Node(role = Role.TAB, description = if (news > 0) "$label, ${p.say("news", news)}" else label, clickable = true, selected = isOn, box = box))
}

/**
 * For meeting people. Flutter: the row itself has no words, two or three things inside have them, and name and words are one of these. The list has no times at all, but tells
 * whose turn it is. New matches stand above the list. Her face stands beside her messages.
 */
private object Amoretta14 : Style14(
    "Amoretta",
    "app.amoretta",
    ids = false,
    account = Account14.TITLE,
    rowHigh = 178,
    stateOnlyLast = true,
    times = Times14.PAUSES,
    circles = "match",
) {
    private fun ScreenBuilder.says(words: String, box: Box, role: Role = Role.GROUP, isOn: Boolean = false, enabled: Boolean = true) =
        node(Node(role = role, description = words, clickable = role == Role.BUTTON || role == Role.TAB, enabled = enabled, selected = isOn, box = box))

    override fun ScreenBuilder.frame(p: Phone14, inside: ScreenBuilder.() -> Unit) {
        group(box = Box(0, 0, 1080, 2400)) { group(box = Box(0, 0, 1080, 2400), inside = inside) }
    }

    override fun ScreenBuilder.title(p: Phone14, title: String, sub: String?, box: Box, isChat: Boolean) {
        says(title, upper(box))
        sub?.let { says(it, lower(box)) }
    }

    override fun ScreenBuilder.note(p: Phone14, text: String, name: String, box: Box) {
        says(text, box)
    }

    override fun ScreenBuilder.sign(p: Phone14, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.word(p: Phone14, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.chip(p: Phone14, label: String, name: String, isOn: Boolean, box: Box) = says(label, box, Role.BUTTON, isOn = isOn)

    override fun ScreenBuilder.tab(p: Phone14, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        says(if (news > 0) "$label\n$news" else label, box, Role.TAB, isOn = isOn)

    override fun ScreenBuilder.sendButton(p: Phone14, label: String, box: Box, isOn: Boolean) = says(label, box, Role.BUTTON, enabled = isOn)

    override fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box) = group(clickable = true, box = box) {
        node(Node(role = Role.IMAGE, description = p.say("photoof", r.name), box = part(p, box, 2, 15, 8, 92)))
        says(listOfNotNull(r.name, r.line().ifEmpty { null }).joinToString("\n"), part(p, box, 17, 74, 8, 92))
        val isHers = r.isPerson && r.under.isNotEmpty() && r.by == null && r.state == null
        (r.badge ?: p.w("yourturn").takeIf { isHers })?.let { says(it, part(p, box, 76, 98, 30, 70)) }
    }

    override fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box) {
        if (!l.mine) node(Node(role = Role.IMAGE, description = l.from ?: name, box = part(p, box, 0, 9, 30, 100)))
        says(listOfNotNull(l.quote?.let { "“$it”" }, l.what).joinToString("\n"), part(p, box, if (l.mine) 2 else 11, 98, 0, 70))
        state?.let { says(it, part(p, box, 50, 98, 74, 100)) }
    }
}

/**
 * For work, on a tablet with two panes. Views with ids. Above every message stand its author and the time, his own ones have his own name. The tools and the send button stand
 * in a row below the field. A dot with a name tells in the list who is there.
 */
private object Deskwell14 : Style14(
    "Deskwell", "com.deskwell.team", ids = true, account = Account14.TITLE, isWide = true, tabs = Tabs14.BOTTOM, hasChips = true, rowHigh = 148, hasVideo = true, toolsBelow = true,
) {
    override fun ScreenBuilder.title(p: Phone14, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = button(title, id = p.id(if (isChat) "channel_header_title" else "list_header_title"), clickable = isChat, box = upper(box))
        sub?.let { text(it, p.id(if (isChat) "channel_header_line" else "list_header_line"), box = lower(box)) }
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box) = group(p.id("dm_cell"), clickable = true, isSelected = r.isOpen, box = box) {
        group(p.id("dm_cell_face"), box = part(p, box, 2, 13, 8, 92)) {
            if (r.name.length % 2 == 0) icon(p.w("online"), p.id("dm_cell_presence"), clickable = false, box = part(p, box, 9, 13, 60, 92))
        }
        text(r.name, p.id("dm_cell_name"), box = part(p, box, 15, 72, 8, 46))
        text(r.line().ifEmpty { " " }, p.id("dm_cell_message"), box = part(p, box, 15, 80, 52, 92))
        r.time?.let { text(it, p.id("dm_cell_time"), box = part(p, box, 76, 98, 8, 46)) }
        r.badge?.let { icon(it, p.id("dm_cell_icon"), clickable = false, box = part(p, box, 82, 88, 52, 92)) }
        if (r.unread > 0) text("${r.unread}", p.id("dm_cell_badge"), box = part(p, box, 90, 98, 52, 92))
    }

    override fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box) {
        group(p.id("msg_block"), box = box) {
            text(if (l.mine) p.signedIn else l.from ?: name, p.id("msg_author"), box = part(p, box, 2, 50, 0, 30))
            text(l.at, p.id("msg_time"), box = part(p, box, 52, 74, 0, 30))
            state?.let { icon(it, p.id("msg_receipt"), clickable = false, box = part(p, box, 88, 98, 0, 30)) }
            l.quote?.let { text("“$it”", p.id("msg_quote"), box = part(p, box, 2, 98, 32, 60)) }
            text(l.what, p.id("msg_body"), box = part(p, box, 2, 98, if (l.quote == null) 32 else 62, 100))
        }
    }
}

/** What a browser puts around a page. */
internal abstract class Web14(app: String, rowHigh: Int, account: Account14, tabs: Tabs14, circles: String?) :
    Style14(
        app, "net.ferrypoint.browser", ids = false, account = account, isWeb = true, tabs = tabs, rowHigh = rowHigh, stateOnlyLast = true, hasSearchBar = true, isRelative = true,
        times = Times14.PAUSES, likes = true, circles = circles,
    ) {
    val site = "www.${app.lowercase()}.example/t"

    override fun ScreenBuilder.frame(p: Phone14, inside: ScreenBuilder.() -> Unit) {
        p.address(this, Box(20, 5, 840, 80))
        group(role = Role.WEB, description = app, box = Box(0, 85, 1080, 2400), inside = inside)
    }
}

/**
 * A big network in the browser of the phone. A row is a link whose words are single pieces: name, words, a dot, how long ago. Above every message stands a line only for
 * those who listen: "You sent", "Dana sent". The send button is called "Press Enter to send", and as long as the field is empty a thumb stands there.
 */
private object Lanternly14 : Web14("Lanternly", rowHigh = 160, account = Account14.HINT, tabs = Tabs14.TOP, circles = "storyof") {
    override fun ScreenBuilder.title(p: Phone14, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = group(role = if (isChat) Role.BUTTON else Role.GROUP, clickable = isChat, box = box) {
            text(title, box = upper(box))
            sub?.let { text(it, box = lower(box)) }
        }
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box) = group(role = Role.BUTTON, clickable = true, box = box) {
        icon(null, clickable = false, box = part(p, box, 2, 14, 10, 90))
        text(r.name, box = part(p, box, 16, 80, 8, 46))
        if (r.unread > 0) text(p.say("news", r.unread), box = part(p, box, 82, 98, 8, 46))
        text(r.line().ifEmpty { " " }, box = part(p, box, 16, 70, 52, 92))
        r.time?.let {
            text("·", box = part(p, box, 71, 73, 52, 92))
            text(it, box = part(p, box, 74, 86, 52, 92))
        }
        r.badge?.let { text(it, box = part(p, box, 87, 98, 52, 92)) }
    }

    override fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text(if (l.mine) p.w("yousent") else p.say("hesent", l.from ?: name), box = part(p, box, 2, 70, 0, 20))
            l.quote?.let { group(clickable = true, box = part(p, box, 2, 98, 20, 40)) { text(it, box = part(p, box, 3, 97, 20, 40)) } }
            text(l.what, box = part(p, box, 2, 98, if (l.quote == null) 22 else 42, 72))
            state?.let { text(it, box = part(p, box, 50, 98, 74, 100)) }
        }
    }

    override fun ScreenBuilder.sendButton(p: Phone14, label: String, box: Box, isOn: Boolean) =
        node(Node(role = Role.BUTTON, description = p.w("sendenter"), clickable = true, enabled = isOn, box = box))
}

/**
 * For pictures that disappear. React Native without ids. A row is one thing that reads out as "Dana, Opened, 2 h, 41 🔥", and a camera stands beside it, not inside. What is older
 * than a day is gone from the chat. Above the messages stands who wrote them, in capitals. Only the key of the keyboard sends, and the stickers have no names.
 */
private object Flaros14 : Style14(
    "Flaros", "com.flaros.camera", ids = false, account = Account14.TAB, rowHigh = 164, hidesWords = true, namesStickers = false, opensKeyboard = true, stateOnlyLast = true, isRelative = true,
    times = Times14.NONE, headsSenders = true, isEnterOnly = true, vanishes = true,
) {
    override fun ScreenBuilder.row(p: Phone14, r: Row14, number: Int, box: Box): Int {
        var n = 0
        group(box = box) {
            val said = listOfNotNull(r.name, r.under.ifEmpty { null }, r.time, r.flames?.let { "$it 🔥" }, r.badge).joinToString(", ")
            n = node(Node(description = said, clickable = true, longClickable = true, box = part(p, box, 0, 84, 0, 100)))
            if (r.isPerson) p.camera(icon(p.w("camera"), box = part(p, box, 86, 98, 15, 85)), r)
        }
        return n
    }

    override fun ScreenBuilder.sender(p: Phone14, who: String, at: String, box: Box) = note(p, who.uppercase(), "sender", box)

    override fun ScreenBuilder.bubble(p: Phone14, l: Line14, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.quote?.let { text(it, box = part(p, box, 4, 98, 0, 28)) }
            text(l.what, box = part(p, box, 4, 98, 30, 68))
        }
        state?.let { text(it, box = part(p, box, 4, 98, 70, 100)) }
    }
}

internal val styles14: List<Style14> = listOf(Bramblo14, Tavro14, Postcart14, Guildhall14, Amoretta14, Deskwell14, Lanternly14, Flaros14)
