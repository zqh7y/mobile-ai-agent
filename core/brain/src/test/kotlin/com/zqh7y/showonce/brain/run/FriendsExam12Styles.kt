package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

internal enum class Tabs12 { TOP, BOTTOM, NONE }

/** The one small place where an app says which account is on: the title of the list, the last tab, or the hint in the field of a chat. */
internal enum class Account12 { TITLE, TAB, HINT }

/** When the messages were written: beside each of them, or on a line of its own where a pause was. */
internal enum class Times12 { EACH, PAUSES, NONE }

/** How a messenger builds its pages. Every one of the eight has its own tree. */
internal abstract class Style12(
    val app: String,
    val packageName: String,
    val ids: Boolean,
    val account: Account12,
    val isWide: Boolean = false,
    val isWeb: Boolean = false,
    /** Without words in the field the send button is a microphone. */
    val changesToMic: Boolean = false,
    val tabs: Tabs12 = Tabs12.BOTTOM,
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
    val times: Times12 = Times12.EACH,
    /** Who wrote it stands once above all messages that follow each other, not at every message. */
    val headsSenders: Boolean = false,
    /** A button for a video call stands beside the one for a voice call. */
    val hasVideo: Boolean = false,
    /** A row "Archived" stands above the chats on every day. */
    val showsArchive: Boolean = false,
) {
    open fun idName(name: String): String = name

    protected fun full(p: Phone12, name: String) = p.id(name)?.let { if (':' in it) it else "$packageName:id/$it" }

    /** How an app says how far a message got. */
    open fun says(p: Phone12, s: State12): String = p.w(s.word)

    open fun ScreenBuilder.frame(p: Phone12, inside: ScreenBuilder.() -> Unit) = inside()

    /** What lies around the messages of a chat. Returns what can be scrolled. */
    open fun ScreenBuilder.messages(p: Phone12, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("messages"), box = box, inside = inside)

    /** What lies around the field and its buttons. */
    open fun ScreenBuilder.foot(p: Phone12, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(p.id("composer"), box = box, inside = inside)
    }

    open fun ScreenBuilder.title(p: Phone12, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("toolbar_title"), box = upper(box))
        sub?.let { text(it, p.id("toolbar_subtitle"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone12, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone12, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), text = label, clickable = true, box = box))

    open fun ScreenBuilder.tab(p: Phone12, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        node(Node(role = Role.TAB, viewId = full(p, "nav_$name"), text = label, description = if (news > 0) "$label, ${p.say("news", news)}" else null, clickable = true, selected = isOn, box = box))

    /** A small button that stays pressed. */
    open fun ScreenBuilder.chip(p: Phone12, label: String, name: String, isOn: Boolean, box: Box): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "chip_$name"), text = label, clickable = true, selected = isOn, box = box))

    open fun ScreenBuilder.note(p: Phone12, text: String, name: String, box: Box) {
        node(Node(role = Role.TEXT, viewId = full(p, name), text = text, box = box))
    }

    open fun ScreenBuilder.rowList(p: Phone12, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("recycler"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box)

    /** The name above the messages that follow each other. */
    open fun ScreenBuilder.sender(p: Phone12, who: String, at: String, box: Box) = note(p, who, "sender", box)

    open fun ScreenBuilder.writer(p: Phone12, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone12, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "send"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 62)

    protected fun lower(b: Box) = Box(b.left, b.top + 66, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone12, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }
}

/** What stands below the name in a list, with the one who wrote it. */
private fun Row12.line() = listOfNotNull(by, under.ifEmpty { null }).joinToString(": ")

/**
 * Views with ids, built like the biggest messenger of the phone. His own last message has a picture of a tick before it in the list instead of "you".
 * The words of a message and a small group with time and ticks stand side by side.
 */
private object Tamber12 : Style12(
    "Tamber", "com.tamber.android", ids = true, account = Account12.TAB, changesToMic = true, hasChips = true, rowHigh = 184, floatsPen = true, hasSearchBar = true, hasVideo = true,
    showsArchive = true,
) {
    override fun ScreenBuilder.title(p: Phone12, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = group(p.id("conversation_contact"), clickable = isChat, box = box) {
            text(title, p.id(if (isChat) "conversation_contact_name" else "toolbar_logo"), box = upper(box))
            sub?.let { text(it, p.id("conversation_contact_status"), box = lower(box)) }
        }
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box) = group(p.id("contact_row_container"), clickable = true, box = box) {
        p.photo(icon(r.name, p.id("contact_photo"), box = part(p, box, 2, 15, 10, 90)), r)
        group(p.id("row_content"), box = part(p, box, 17, 98, 4, 96)) {
            text(r.name, p.id("conversations_row_contact_name"), box = part(p, box, 17, 70, 8, 46))
            r.time?.let { text(it, p.id("conversations_row_date"), box = part(p, box, 78, 98, 8, 46)) }
            val isHis = r.state != null
            if (isHis) icon(r.state, p.id("status"), clickable = false, box = part(p, box, 17, 22, 54, 92))
            val line = if (isHis) r.under else r.line()
            text(line, p.id("single_msg_tv"), box = part(p, box, if (isHis) 23 else 17, 80, 52, 92))
            r.badge?.let { icon(it, p.id("row_badge"), clickable = false, box = part(p, box, 82, 88, 54, 90)) }
            if (r.unread > 0) node(Node(role = Role.TEXT, viewId = full(p, "unread_count"), text = "${r.unread}", description = p.say("news", r.unread), box = part(p, box, 89, 98, 54, 90)))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box) {
        group(p.id("main_layout"), box = box) {
            l.from?.let { text(it, p.id("name_in_group"), box = part(p, box, 2, 60, 0, 22)) }
            l.quote?.let { text(it, p.id("quoted_text"), box = part(p, box, 2, 98, 0, 26)) }
            text(l.what, p.id("message_text"), box = part(p, box, 2, 72, 28, 100))
            group(p.id("date_wrapper"), box = part(p, box, 73, 99, 62, 100)) {
                text(l.at, p.id("date"), box = part(p, box, 73, 88, 64, 100))
                if (l.mine) icon(state, p.id("status"), clickable = false, box = part(p, box, 89, 99, 64, 100))
            }
        }
    }
}

/** What a browser puts around a page. */
internal abstract class Web12(
    app: String,
    isWide: Boolean,
    account: Account12,
    tabs: Tabs12,
    rowHigh: Int,
    hasChips: Boolean = false,
    opensKeyboard: Boolean = false,
    stateOnlyLast: Boolean = false,
    isRelative: Boolean = false,
    times: Times12 = Times12.EACH,
) : Style12(
    app, "net.gannet.browser", ids = false, account = account, isWide = isWide, isWeb = true, tabs = tabs, rowHigh = rowHigh, hasChips = hasChips, opensKeyboard = opensKeyboard,
    stateOnlyLast = stateOnlyLast, hasSearchBar = true, isRelative = isRelative, times = times,
) {
    val site = "www.${app.lowercase()}.example/direct"

    override fun ScreenBuilder.frame(p: Phone12, inside: ScreenBuilder.() -> Unit) {
        val wide = if (p.isWide) 2160 else 1080
        p.address(this, Box(20, 5, wide - 240, 80))
        group(role = Role.WEB, description = if (p.isElsewhere) p.w("weather") else app, box = Box(0, 85, wide, 2400), inside = inside)
    }

    override fun ScreenBuilder.tab(p: Phone12, label: String, name: String, isOn: Boolean, news: Int, box: Box) = group(clickable = true, isSelected = isOn, box = box) {
        text(label, box = part(p, box, 10, 70, 10, 90))
        if (news > 0) text("$news", box = part(p, box, 72, 90, 10, 90))
    }
}

/**
 * A site on the phone. A row is a link with a picture, the name, and one line that joins the words and how long ago it was. In a chat the time stands where a
 * pause was, and before each message a line for the blind says who sent it.
 */
private object Petrel12 : Web12("Petrel", isWide = false, account = Account12.TITLE, tabs = Tabs12.NONE, rowHigh = 156, stateOnlyLast = true, isRelative = true, times = Times12.PAUSES) {
    override fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box) = group(clickable = true, box = box) {
        icon(p.say("photoof", r.name), clickable = false, box = part(p, box, 2, 14, 10, 90))
        group(box = part(p, box, 16, 88, 4, 96)) {
            text(r.name, box = part(p, box, 16, 86, 6, 46))
            text(listOfNotNull(r.line().ifEmpty { null }, r.badge, r.time).joinToString(" · "), box = part(p, box, 16, 86, 54, 94))
        }
        if (r.unread > 0) icon(p.w("unread"), clickable = false, box = part(p, box, 90, 96, 34, 66))
    }

    override fun ScreenBuilder.messages(p: Phone12, box: Box, inside: ScreenBuilder.() -> Unit): Int {
        var n = 0
        group(box = box) { n = node(Node(role = Role.GROUP, scrollable = true, box = box)).also { group(box = box, inside = inside) } }
        return n
    }

    override fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text(if (l.mine) you else l.from ?: name, box = part(p, box, 1, 40, 0, 24))
            l.quote?.let { text(it, box = part(p, box, 41, 99, 0, 24)) }
            group(box = part(p, box, 1, 99, 26, 72)) { text(l.what, box = part(p, box, 2, 98, 28, 70)) }
            state?.let { text(it, box = part(p, box, 60, 99, 74, 100)) }
        }
    }
}

/** Compose without ids. A message reads out as a whole sentence, "You said: …", with state and time behind it, and its words stand once more inside. The newest comes first. */
private object Solen12 : Style12(
    "Solen", "org.solen.texts", ids = false, account = Account12.HINT, tabs = Tabs12.NONE, hasChips = true, rowHigh = 168, isNewestFirst = true, floatsPen = true, hasVideo = true,
) {
    override fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box) = group(clickable = true, box = box) {
        p.photo(icon(p.say("photoof", r.name), box = part(p, box, 2, 14, 10, 90)), r)
        text(r.name, box = part(p, box, 16, 72, 8, 46))
        text(listOfNotNull(r.line().ifEmpty { null }, r.state?.let { "($it)" }).joinToString(" "), box = part(p, box, 16, 84, 52, 92))
        r.time?.let { text(it, box = part(p, box, 78, 98, 8, 46)) }
        listOfNotNull(r.badge, p.w("unread").takeIf { r.unread > 0 }).forEachIndexed { k, s -> icon(s, clickable = false, box = part(p, box, 86 + k * 6, 91 + k * 6, 56, 90)) }
    }

    override fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box) {
        val said = if (l.mine) p.say("yousaid", l.what) else p.say("hesaid", l.from ?: name) + l.what
        group(description = listOfNotNull(said, l.quote?.let { "↩ $it" }, state, l.at).joinToString(" · "), box = box) {
            l.quote?.let { text(it, box = part(p, box, 2, 98, 0, 28)) }
            text(l.what, box = part(p, box, 2, 98, 30, 100))
        }
    }

    override fun ScreenBuilder.word(p: Phone12, label: String, name: String, box: Box) = group(role = Role.BUTTON, clickable = true, box = box) { text(label, box = part(p, box, 5, 95, 10, 90)) }
}

/** A tablet of a team messenger, with ids. Name and time stand once above the messages that follow each other; the list says who wrote, a dot says what is new. */
private object Wharf12 : Style12(
    "Wharf", "com.wharf.teams", ids = true, account = Account12.TAB, isWide = true, rowHigh = 164, headsSenders = true, times = Times12.NONE, stateOnlyLast = true, toolsAbove = true,
    hasSearchBar = true,
) {
    override fun ScreenBuilder.title(p: Phone12, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = node(Node(role = Role.BUTTON, viewId = full(p, if (isChat) "channel_title" else "workspace_title"), text = title, clickable = isChat, box = upper(box)))
        sub?.let { text(it, p.id("channel_subtitle"), box = lower(box)) }
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box) = group(p.id("channel_row"), clickable = true, isSelected = r.isOpen, box = box) {
        if (r.unread > 0) icon(p.say("news", r.unread), p.id("unread_dot"), clickable = false, box = part(p, box, 1, 4, 40, 60))
        text(r.name, p.id("channel_name"), box = part(p, box, 6, 66, 8, 46))
        group(p.id("channel_meta"), box = part(p, box, 67, 98, 6, 48)) {
            r.badge?.let { text(it, p.id("channel_flag"), box = part(p, box, 67, 82, 8, 46)) }
            r.time?.let { text(it, p.id("channel_time"), box = part(p, box, 83, 98, 8, 46)) }
        }
        text(r.line(), p.id("channel_preview"), box = part(p, box, 6, 98, 52, 92))
    }

    override fun ScreenBuilder.sender(p: Phone12, who: String, at: String, box: Box) {
        group(p.id("message_header"), box = box) {
            text(who, p.id("message_header_name"), box = part(p, box, 0, 60, 0, 100))
            text(at, p.id("message_header_time"), box = part(p, box, 62, 100, 0, 100))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box) {
        group(p.id("message_item"), box = box) {
            l.quote?.let { text(it, p.id("message_reply_to"), box = part(p, box, 2, 98, 0, 28)) }
            text(l.what, p.id("message_body"), box = part(p, box, 2, 80, 30, 100))
            state?.let { icon(it, p.id("message_receipt"), clickable = false, box = part(p, box, 82, 98, 40, 100)) }
        }
    }
}

/** Flutter: nothing has a text, all words are descriptions, and each word of a row is a thing of its own. Ticks are signs beside the time: one, two, a clock. */
private object Fennec12 : Style12(
    "Fennec", "chat.fennec.app", ids = false, account = Account12.TITLE, tabs = Tabs12.TOP, hasChips = true, rowHigh = 170, usesPhoneCamera = true, toolsAbove = true, changesToMic = true,
) {
    private fun ScreenBuilder.says(words: String, box: Box, role: Role = Role.TEXT, isOn: Boolean = false, enabled: Boolean = true) =
        node(Node(role = role, description = words, clickable = role != Role.TEXT, enabled = enabled, selected = isOn, box = box))

    override fun says(p: Phone12, s: State12) = when (s) {
        State12.OUT -> "✓"
        State12.ARRIVED, State12.READ -> "✓✓"
        State12.SENDING, State12.QUEUED -> "🕓"
        State12.FAILED -> "⚠ ${p.w("failed")}"
        else -> p.w(s.word)
    }

    override fun ScreenBuilder.frame(p: Phone12, inside: ScreenBuilder.() -> Unit) {
        group(box = Box(0, 0, 1080, 2400)) { group(box = Box(0, 0, 1080, 2400), inside = inside) }
    }

    override fun ScreenBuilder.title(p: Phone12, title: String, sub: String?, box: Box, isChat: Boolean) {
        if (isChat) p.head(says(listOfNotNull(title, sub).joinToString("\n"), box, Role.BUTTON)) else says(title, upper(box)).also { sub?.let { says(it, lower(box)) } }
    }

    override fun ScreenBuilder.note(p: Phone12, text: String, name: String, box: Box) {
        says(text, box)
    }

    override fun ScreenBuilder.sign(p: Phone12, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.word(p: Phone12, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.chip(p: Phone12, label: String, name: String, isOn: Boolean, box: Box) = says(label, box, Role.BUTTON, isOn = isOn)

    override fun ScreenBuilder.tab(p: Phone12, label: String, name: String, isOn: Boolean, news: Int, box: Box) = says(if (news > 0) "$label\n$news" else label, box, Role.TAB, isOn = isOn)

    override fun ScreenBuilder.sendButton(p: Phone12, label: String, box: Box, isOn: Boolean) = says(label, box, Role.BUTTON, enabled = isOn)

    override fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box) = group(role = Role.BUTTON, clickable = true, box = box) {
        says(r.name, part(p, box, 4, 60, 8, 46))
        r.time?.let { says(listOfNotNull(r.state, it).joinToString(" "), part(p, box, 74, 98, 8, 46)) }
        r.badge?.let { says(it, part(p, box, 61, 73, 8, 46)) }
        if (r.under.isNotEmpty()) says(r.line(), part(p, box, 4, 86, 52, 92))
        if (r.unread > 0) says("${r.unread}", part(p, box, 89, 97, 54, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.from?.let { says(it, part(p, box, 2, 50, 0, 26)) }
            l.quote?.let { says(it, part(p, box, 2, 98, 0, 26)) }
            says(l.what, part(p, box, 2, 70, 28, 100))
            says(listOfNotNull(l.at, state).joinToString(" "), part(p, box, 71, 99, 60, 100))
        }
    }
}

/**
 * For streaks and photos. Every id was taken out and reads the same. The list never shows what was written. "ME" or her name stands above the messages that follow
 * each other, and only his last message says how far it got. The stickers have no names.
 */
private object Glint12 : Style12(
    "Glint", "com.glint.snap", ids = true, account = Account12.HINT, rowHigh = 166, hidesWords = true, namesStickers = false, opensKeyboard = true, stateOnlyLast = true, isRelative = true,
    times = Times12.NONE, headsSenders = true,
) {
    override fun idName(name: String) = "$packageName:id/(name removed)"

    override fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box) = group(p.id("row"), clickable = true, box = box) {
        p.photo(icon(null, p.id("face"), box = part(p, box, 2, 13, 10, 90)), r)
        text(r.name, p.id("name"), box = part(p, box, 15, 64, 8, 48))
        group(p.id("second_line"), box = part(p, box, 15, 82, 52, 92)) {
            text(r.under.ifEmpty { " " }, p.id("sign"), box = part(p, box, 15, 50, 52, 92))
            r.time?.let { text(it, p.id("ago"), box = part(p, box, 51, 63, 52, 92)) }
            (r.flames?.let { "$it🔥" } ?: r.badge)?.let { text(it, p.id("streak"), box = part(p, box, 64, 82, 52, 92)) }
        }
        if (r.key.startsWith("chat:")) p.camera(icon(p.w("camera"), p.id("snap"), box = part(p, box, 85, 98, 15, 85)), r)
    }

    override fun ScreenBuilder.sender(p: Phone12, who: String, at: String, box: Box) {
        text(who.uppercase(), p.id("who"), box = box)
    }

    override fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box) {
        group(p.id("message"), box = box) {
            l.quote?.let { text(it, p.id("quote"), box = part(p, box, 2, 98, 0, 28)) }
            text(l.what, p.id("words"), box = part(p, box, 2, 98, 30, 68))
            state?.let { text(it, p.id("state"), box = part(p, box, 2, 98, 70, 100)) }
        }
    }
}

/** A site on a tablet, a table of rows. Only the inner part of a row can be pressed, the cell around it can't. A message names its sender, then words, time and a picture of ticks. */
private object Harbor12 : Web12("Harbor", isWide = true, account = Account12.TITLE, tabs = Tabs12.TOP, rowHigh = 152, hasChips = true) {
    override fun ScreenBuilder.rowList(p: Phone12, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(role = Role.GRID, box = box, inside = inside)

    override fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box): Int {
        var n = 0
        group(box = box) {
            n = group(role = Role.BUTTON, clickable = true, isSelected = r.isOpen, box = part(p, box, 1, 99, 2, 98)) {
                text(r.name, box = part(p, box, 3, 70, 8, 46))
                r.time?.let { text(it, box = part(p, box, 78, 98, 8, 46)) }
                group(box = part(p, box, 3, 98, 50, 94)) {
                    r.state?.let { icon(it, clickable = false, box = part(p, box, 3, 7, 52, 92)) }
                    text(r.line(), box = part(p, box, if (r.state == null) 3 else 8, 78, 52, 92))
                    r.badge?.let { icon(it, clickable = false, box = part(p, box, 80, 86, 52, 92)) }
                    if (r.unread > 0) node(Node(role = Role.TEXT, text = "${r.unread}", description = p.say("news", r.unread), box = part(p, box, 88, 97, 52, 92)))
                }
            }
        }
        return n
    }

    override fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text("${if (l.mine) you else l.from ?: name}:", box = part(p, box, 1, 40, 0, 26))
            l.quote?.let { group(clickable = true, box = part(p, box, 41, 99, 0, 26)) { text(it, box = part(p, box, 42, 98, 0, 26)) } }
            text(l.what, box = part(p, box, 1, 76, 28, 100))
            group(box = part(p, box, 77, 99, 50, 100)) {
                text(l.at, box = part(p, box, 77, 90, 52, 100))
                state?.let { icon(it, clickable = false, box = part(p, box, 91, 99, 52, 100)) }
            }
        }
    }
}

/**
 * React Native. Ids are the names of the tests, and the ones of the rows end with their number in the list. A row reads out as one sentence and has its words once
 * more inside. Times stand where a pause was, the newest message comes first.
 */
private object Nimbo12 : Style12(
    "Nimbo", "io.nimbo", ids = true, account = Account12.TAB, rowHigh = 172, isNewestFirst = true, stateOnlyLast = true, times = Times12.PAUSES, hasSearchBar = true, hasVideo = true,
) {
    override fun idName(name: String) = name.replace('_', '-')

    override fun ScreenBuilder.word(p: Phone12, label: String, name: String, box: Box) =
        group(p.id(name), role = Role.BUTTON, clickable = true, description = label, box = box) { text(label, box = part(p, box, 5, 95, 10, 90)) }

    override fun ScreenBuilder.tab(p: Phone12, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        node(Node(role = Role.BUTTON, viewId = full(p, "tab_$name"), description = if (news > 0) "$label, ${p.say("news", news)}" else label, clickable = true, selected = isOn, box = box))

    override fun ScreenBuilder.row(p: Phone12, r: Row12, number: Int, box: Box) = group(
        p.id("inbox_item_$number"),
        role = Role.BUTTON,
        clickable = true,
        description = listOfNotNull(r.name, r.badge, r.line().ifEmpty { null }, r.time, p.say("news", r.unread).takeIf { r.unread > 0 }).joinToString(", "),
        box = box,
    ) {
        text(r.name, box = part(p, box, 16, 66, 8, 46))
        text(r.line().ifEmpty { " " }, box = part(p, box, 16, 76, 52, 92))
        r.time?.let { text("· $it", box = part(p, box, 78, 98, 52, 92)) }
    }

    override fun ScreenBuilder.bubble(p: Phone12, l: Line12, state: String?, you: String, name: String, box: Box) {
        group(description = "${if (l.mine) you else l.from ?: name}, ${l.what}", box = box) {
            l.quote?.let { text(it, box = part(p, box, 2, 98, 0, 28)) }
            text(l.what, box = part(p, box, 2, 98, 30, 68))
            state?.let { text(it, box = part(p, box, 50, 98, 70, 100)) }
        }
    }
}

internal val styles12: List<Style12> = listOf(Tamber12, Petrel12, Solen12, Wharf12, Fennec12, Glint12, Harbor12, Nimbo12)
