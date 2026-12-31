package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

internal enum class Tabs9 { TOP, BOTTOM, NONE }

/** The one small place where an app says which account is on: his own picture above the list, the line under the title there, or the empty field. */
internal enum class Account9 { PICTURE, TITLE, FIELD }

/** How a messenger builds its pages. Every one of the eight has its own tree, and none is like one of the exam before. */
internal abstract class Style9(
    val app: String,
    val packageName: String,
    val ids: Boolean,
    val account: Account9,
    val isWide: Boolean = false,
    val isWeb: Boolean = false,
    /** Without words in the field the send button is a microphone. */
    val changesToMic: Boolean = false,
    val tabs: Tabs9 = Tabs9.BOTTOM,
    /** All, people, groups: small buttons above the list. */
    val hasChips: Boolean = false,
    val rowHigh: Int = 176,
    /** The camera of the phone itself: "use picture", "once more". */
    val usesPhoneCamera: Boolean = false,
    /** The field has the cursor as soon as a chat opens. */
    val opensKeyboard: Boolean = false,
    /** The list says "Seen" or "New" and never what was written. */
    val hidesWords: Boolean = false,
    /** Only the last message of his says how far it got. */
    val stateOnlyLast: Boolean = false,
    val namesStickers: Boolean = true,
    /** Camera and stickers stand in a row of their own above the field. */
    val toolsAbove: Boolean = false,
) {
    /** The name of an id in the app. Some shorten them all to nothing. */
    open fun idName(name: String): String = name

    protected fun full(p: Phone9, name: String) = p.id(name)?.let { "$packageName:id/$it" }

    open fun ScreenBuilder.frame(p: Phone9, inside: ScreenBuilder.() -> Unit) = inside()

    open fun ScreenBuilder.title(p: Phone9, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("bar_name"), box = upper(box))
        sub?.let { text(it, p.id("bar_below"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone9, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone9, label: String, name: String, box: Box): Int = button(label, p.id(name), box = box)

    open fun ScreenBuilder.tab(p: Phone9, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        node(Node(role = Role.TAB, viewId = full(p, "tab_$name"), text = label, description = if (news > 0) "$label, $news" else null, clickable = true, selected = isOn, box = box))

    /** A small button that stays pressed. */
    open fun ScreenBuilder.chip(p: Phone9, label: String, name: String, isOn: Boolean, box: Box): Int =
        node(Node(role = Role.RADIO, viewId = full(p, "folder_$name"), text = label, clickable = true, checkable = true, checked = isOn, box = box))

    open fun ScreenBuilder.note(p: Phone9, text: String, name: String, box: Box) {
        text(text, p.id(name), box = box)
    }

    open fun ScreenBuilder.rowList(p: Phone9, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("chat_rows"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box)

    open fun ScreenBuilder.writer(p: Phone9, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone9, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "words_send"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 62)

    protected fun lower(b: Box) = Box(b.left, b.top + 66, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone9, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.job.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }

    protected fun Line9.said() = listOfNotNull(quote?.let { "> $it" }, what).joinToString("\n")
}

/** What stands below the name in a list, with the one who wrote it. */
private fun Row9.line() = listOfNotNull(by, under.ifEmpty { null }).joinToString(": ")

/** Views with ids, the time first in the tree, the number of new messages on the picture, and a column of two lines. */
private object Tansy9 : Style9("Tansy", "chat.tansy.app", ids = true, account = Account9.PICTURE, changesToMic = true, hasChips = true, rowHigh = 182) {
    override fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box) = group(p.id("row_root"), clickable = true, box = box) {
        r.time?.let { text(it, p.id("row_when"), box = part(p, box, 80, 98, 10, 44)) }
        group(p.id("row_face"), box = part(p, box, 2, 15, 8, 92)) {
            p.photo(icon(null, p.id("row_round"), box = part(p, box, 2, 14, 10, 90)), r)
            if (r.unread > 0) text("${r.unread}", p.id("row_news"), box = part(p, box, 11, 15, 8, 34))
        }
        group(p.id("row_words"), box = part(p, box, 17, 79, 8, 92)) {
            text(r.name, p.id("row_name"), box = part(p, box, 17, 66, 10, 48))
            r.badge?.let { text(it, p.id("row_mark"), box = part(p, box, 67, 79, 10, 46)) }
            text(r.line(), p.id("row_below"), box = part(p, box, 17, 79, 52, 90))
        }
        r.state?.let { icon(it, p.id("row_tick"), clickable = false, box = part(p, box, 92, 97, 56, 86)) }
    }

    override fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box) {
        group(p.id("msg_frame"), box = box) {
            l.from?.let { text(it, p.id("msg_from"), box = part(p, box, 3, 50, 0, 28)) }
            l.quote?.let { text(it, p.id("msg_answers"), box = part(p, box, 51, 97, 0, 28)) }
            text(l.what, p.id("msg_text"), box = part(p, box, 3, 97, 30, 66))
            state?.let { text(it, p.id("msg_state"), box = part(p, box, 3, 60, 68, 100)) }
            text(l.at, p.id("msg_time"), box = part(p, box, 62, 97, 68, 100))
        }
    }
}

/** What a browser puts around a page. */
internal abstract class Web9(app: String, isWide: Boolean, account: Account9, tabs: Tabs9, rowHigh: Int, hasChips: Boolean = false, opensKeyboard: Boolean = false) :
    Style9(app, "com.lapwing.browser", ids = false, account = account, isWide = isWide, isWeb = true, tabs = tabs, rowHigh = rowHigh, hasChips = hasChips, opensKeyboard = opensKeyboard) {
    val site = "${app.lowercase()}.example/inbox"

    override fun ScreenBuilder.frame(p: Phone9, inside: ScreenBuilder.() -> Unit) {
        val wide = if (p.isWide) 2160 else 1080
        p.address(this, Box(20, 5, wide - 240, 80))
        group(role = Role.WEB, box = Box(0, 85, wide, 2400)) { group(box = Box(0, 85, wide, 2400)) { group(box = Box(0, 85, wide, 2400), inside = inside) } }
        p.bar(this, Box(0, 2_285, wide, 2_395))
    }

    override fun ScreenBuilder.sign(p: Phone9, label: String, name: String, box: Box) = button(label, box = box)

    override fun ScreenBuilder.tab(p: Phone9, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        node(Node(role = Role.TAB, text = if (news > 0) "$label · $news" else label, clickable = true, selected = isOn, box = box))

    override fun ScreenBuilder.chip(p: Phone9, label: String, name: String, isOn: Boolean, box: Box) = node(Node(role = Role.BUTTON, text = label, clickable = true, selected = isOn, box = box))

    override fun ScreenBuilder.sendButton(p: Phone9, label: String, box: Box, isOn: Boolean) = button(label, enabled = isOn, box = box)
}

/** A site on the phone. A row is a link with a name for the blind and the single words below it, a message is a paragraph under a line with the time. */
private object Marlowe9 : Web9("Marlowe", isWide = false, account = Account9.FIELD, tabs = Tabs9.TOP, rowHigh = 168) {
    override fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box) =
        group(clickable = true, description = listOfNotNull(r.name, p.say("news", r.unread).takeIf { r.unread > 0 }).joinToString(", "), box = box) {
            text(r.name, box = part(p, box, 4, 60, 8, 48))
            listOfNotNull(r.badge, r.time).forEachIndexed { k, s -> text(s, box = part(p, box, 62 + k * 18, 79 + k * 18, 8, 44)) }
            r.by?.let { text("$it:", box = part(p, box, 4, 22, 54, 92)) }
            if (r.under.isNotEmpty()) text(r.under, box = part(p, box, if (r.by == null) 4 else 23, 88, 54, 92))
            if (r.unread > 0) text("${r.unread}", box = part(p, box, 90, 97, 54, 92))
        }

    override fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box) {
        group(description = "${if (l.mine) you else l.from ?: name}, ${l.at}", box = box) {
            text(l.said(), box = part(p, box, 2, 98, 0, 60))
            text(listOfNotNull(l.at, state).joinToString(" – "), box = part(p, box, 2, 98, 62, 100))
        }
    }
}

/** Compose that puts a whole row or message into one text of several lines. The two buttons beside the title are drawn bigger than they are. */
private object Skua9 : Style9("Skua", "im.skua", ids = false, account = Account9.TITLE, changesToMic = true, tabs = Tabs9.NONE, hasChips = true, rowHigh = 160) {
    override fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box) = node(
        Node(
            role = Role.BUTTON,
            text = listOfNotNull(
                r.name,
                r.badge,
                r.line().ifEmpty {
                    null
                },
                listOfNotNull(r.time, r.state).joinToString(" ").ifEmpty { null },
                "${r.unread}".takeIf { r.unread > 0 },
            ).joinToString("\n"),
            clickable = true,
            longClickable = true,
            box = box,
        ),
    )

    override fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box) {
        node(Node(role = Role.TEXT, text = listOfNotNull(l.from, l.said(), l.at).joinToString("\n"), state = state, longClickable = true, box = box))
    }
}

/** A tablet with ids. The names are in the rows, but the row that can be pressed is a sheet without words that lies over them. */
private object Peregrine9 : Style9(
    "Peregrine", "com.peregrine.messenger", ids = true, account = Account9.TITLE, isWide = true, tabs = Tabs9.NONE, hasChips = true, rowHigh = 190, stateOnlyLast = true,
) {
    override fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box): Int {
        var sheet = 0
        group(p.id("conversation"), box = box) {
            text(r.name, p.id("conversation_name"), box = part(p, box, 15, 64, 8, 46))
            text(r.line(), p.id("conversation_last"), box = part(p, box, 15, 84, 50, 88))
            r.badge?.let { text(it, p.id("conversation_note"), box = part(p, box, 65, 79, 8, 44)) }
            r.time?.let { text(it, p.id("conversation_time"), box = part(p, box, 80, 98, 8, 44)) }
            if (r.unread > 0) text("${r.unread}", p.id("conversation_new"), box = part(p, box, 88, 97, 52, 88))
            sheet = node(Node(role = Role.GROUP, viewId = full(p, "conversation_press"), clickable = true, longClickable = true, selected = r.isOpen, box = box))
        }
        return sheet
    }

    override fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "balloon_right" else "balloon_left"), description = l.at, box = box) {
            l.from?.let { text(it, p.id("balloon_name"), box = part(p, box, 2, 60, 0, 30)) }
            text(l.said(), p.id("balloon_words"), box = part(p, box, 2, 98, 32, 70))
            text(listOfNotNull(l.at, state).joinToString(", "), p.id("balloon_foot"), box = part(p, box, 40, 98, 72, 100))
        }
    }
}

/** Everything is a description, and each message is a sentence. The time stands before the words. */
private object Juniper9 : Style9("Juniper", "io.juniper.go", ids = false, account = Account9.PICTURE, tabs = Tabs9.BOTTOM, rowHigh = 172, usesPhoneCamera = true, toolsAbove = true) {
    private fun ScreenBuilder.says(words: String, box: Box, role: Role = Role.GROUP, isOn: Boolean = false, enabled: Boolean = true) =
        node(Node(role = role, description = words, clickable = role != Role.GROUP, enabled = enabled, selected = isOn, box = box))

    override fun ScreenBuilder.title(p: Phone9, title: String, sub: String?, box: Box, isChat: Boolean) {
        says(title, upper(box))
        sub?.let { says(it, lower(box)) }
    }

    override fun ScreenBuilder.note(p: Phone9, text: String, name: String, box: Box) {
        says(text, box)
    }

    override fun ScreenBuilder.sign(p: Phone9, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.word(p: Phone9, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.tab(p: Phone9, label: String, name: String, isOn: Boolean, news: Int, box: Box) = says(if (news > 0) "$label, $news" else label, box, Role.TAB, isOn = isOn)

    override fun ScreenBuilder.sendButton(p: Phone9, label: String, box: Box, isOn: Boolean) = says(label, box, Role.BUTTON, enabled = isOn)

    override fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box) =
        says(listOfNotNull(r.name, r.time, r.badge, r.line().ifEmpty { null }, r.state, p.say("news", r.unread).takeIf { r.unread > 0 }).joinToString(", "), box, Role.BUTTON)

    override fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box) {
        says(listOfNotNull(if (l.mine) you else l.from ?: name, l.at, l.said(), state).joinToString(", "), box)
    }
}

/** For streaks. Its ids mean nothing, the list never shows what was written, the camera stands before the name, and the stickers have no names. */
private object Dovecote9 : Style9(
    "Dovecote", "com.dovecote.daily", ids = true, account = Account9.PICTURE, tabs = Tabs9.BOTTOM, rowHigh = 166, hidesWords = true, namesStickers = false, toolsAbove = true,
) {
    override fun idName(name: String) = "v${Math.floorMod(name.hashCode(), 900) + 100}"

    override fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box) = group(p.id("daily_row"), clickable = true, box = box) {
        if (r.key.startsWith("chat:")) p.camera(icon(p.w("camera"), p.id("daily_camera"), box = part(p, box, 2, 13, 20, 80)), r)
        text(r.name, p.id("daily_name"), box = part(p, box, 16, 70, 8, 48))
        text(listOfNotNull(r.under.ifEmpty { null }, r.time).joinToString(" "), p.id("daily_status"), box = part(p, box, 16, 70, 52, 90))
        r.flames?.let { text("$it 🔥", p.id("daily_flames"), box = part(p, box, 78, 98, 10, 48)) }
        r.badge?.let { text(it, p.id("daily_badge"), box = part(p, box, 78, 98, 52, 90)) }
    }

    override fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box) {
        text("${if (l.mine) you else l.from ?: name} · ${l.at}", p.id("daily_who"), box = part(p, box, 0, 60, 0, 36))
        text(l.said(), p.id("daily_words"), box = part(p, box, 0, 100, 38, 100))
        state?.let { text(it, p.id("daily_state"), box = part(p, box, 62, 100, 0, 36)) }
    }
}

/** A site on a tablet. Only the name of a row can be pressed, it stands in a cell of its own, and the messages are grouped under who wrote them. */
private object Sorrel9 : Web9("Sorrel", isWide = true, account = Account9.PICTURE, tabs = Tabs9.TOP, rowHigh = 164, hasChips = true, opensKeyboard = true) {
    override fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box): Int {
        var link = 0
        group(box = box) {
            group(box = part(p, box, 1, 70, 4, 50)) { link = node(Node(role = Role.BUTTON, text = r.name, clickable = true, selected = r.isOpen, box = part(p, box, 2, 69, 6, 48))) }
            group(box = part(p, box, 71, 99, 4, 50)) { r.time?.let { text(it, box = part(p, box, 72, 98, 6, 48)) } }
            text(listOfNotNull(r.badge, r.line().ifEmpty { null }).joinToString(" – "), box = part(p, box, 2, 86, 54, 94))
            if (r.unread > 0) text(p.say("news", r.unread), box = part(p, box, 87, 99, 54, 94))
        }
        return link
    }

    override fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text(if (l.mine) you else l.from ?: name, box = part(p, box, 1, 40, 0, 34))
            group(box = part(p, box, 1, 99, 36, 100)) {
                text(l.said(), box = part(p, box, 2, 66, 38, 98))
                text(l.at, box = part(p, box, 68, 82, 38, 98))
                state?.let { text(it, box = part(p, box, 83, 98, 38, 98)) }
            }
        }
    }
}

/** Rows without text: the name of the person is only the description of the picture. Compose, no ids, the words of a message and its foot are separate. */
private object Hexley9 : Style9("Hexley", "net.hexley.talk", ids = false, account = Account9.FIELD, tabs = Tabs9.TOP, rowHigh = 174) {
    override fun ScreenBuilder.row(p: Phone9, r: Row9, number: Int, box: Box) = group(clickable = true, box = box) {
        icon(r.name, clickable = false, box = part(p, box, 2, 40, 8, 92))
        icon(listOfNotNull(r.line().ifEmpty { null }, r.badge, r.state).joinToString(", ").ifEmpty { null }, clickable = false, box = part(p, box, 42, 84, 8, 92))
        icon(listOfNotNull(r.time, p.say("news", r.unread).takeIf { r.unread > 0 }).joinToString(", ").ifEmpty { null }, clickable = false, box = part(p, box, 85, 98, 8, 92))
    }

    override fun ScreenBuilder.bubble(p: Phone9, l: Line9, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            icon(if (l.mine) you else l.from ?: name, clickable = false, box = part(p, box, 0, 10, 0, 100))
            text(l.said(), box = part(p, box, 12, 98, 0, 60))
            text(l.at, box = part(p, box, 12, 40, 62, 100))
            state?.let { icon(it, clickable = false, box = part(p, box, 42, 98, 62, 100)) }
        }
    }
}

internal val styles9: List<Style9> = listOf(Tansy9, Marlowe9, Skua9, Peregrine9, Juniper9, Dovecote9, Sorrel9, Hexley9)
