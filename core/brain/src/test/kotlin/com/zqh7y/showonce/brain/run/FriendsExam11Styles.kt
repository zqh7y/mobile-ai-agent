package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

internal enum class Tabs11 { TOP, BOTTOM, NONE }

/** The one small place where an app says which account is on: his own picture, the hint in the field of a chat, or a line under the title of the list. */
internal enum class Account11 { FACE, HINT, HEAD }

/** How a messenger builds its pages. Every one of the eight has its own tree. */
internal abstract class Style11(
    val app: String,
    val packageName: String,
    val ids: Boolean,
    val account: Account11,
    val isWide: Boolean = false,
    val isWeb: Boolean = false,
    /** Without words in the field the send button is a microphone. */
    val changesToMic: Boolean = false,
    val tabs: Tabs11 = Tabs11.BOTTOM,
    /** All, friends, unread: small buttons above the list. */
    val hasChips: Boolean = false,
    val rowHigh: Int = 176,
    /** The camera of the phone itself: "use photo", "again". */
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
) {
    open fun idName(name: String): String = name

    protected fun full(p: Phone11, name: String) = p.id(name)?.let { "$packageName:id/$it" }

    open fun ScreenBuilder.frame(p: Phone11, inside: ScreenBuilder.() -> Unit) = inside()

    /** What lies around the messages of a chat. */
    open fun ScreenBuilder.messages(p: Phone11, box: Box, inside: ScreenBuilder.() -> Unit) {
        list(p.id("talk"), box = box, inside = inside)
    }

    /** What lies around the field and its buttons. */
    open fun ScreenBuilder.foot(p: Phone11, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(p.id("input_bar"), box = box, inside = inside)
    }

    open fun ScreenBuilder.title(p: Phone11, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("head_name"), box = upper(box))
        sub?.let { text(it, p.id("head_line"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone11, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone11, label: String, name: String, box: Box): Int = button(label, p.id(name), box = box)

    open fun ScreenBuilder.tab(p: Phone11, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        node(Node(role = Role.TAB, viewId = full(p, "tab_$name"), text = label, description = if (news > 0) p.say("news", news) else null, clickable = true, selected = isOn, box = box))

    /** A small button that stays pressed. */
    open fun ScreenBuilder.chip(p: Phone11, label: String, name: String, isOn: Boolean, box: Box): Int =
        node(Node(role = Role.TAB, viewId = full(p, "filter_$name"), text = label, clickable = true, selected = isOn, box = box))

    open fun ScreenBuilder.note(p: Phone11, text: String, name: String, box: Box) {
        text(text, p.id(name), box = box)
    }

    open fun ScreenBuilder.rowList(p: Phone11, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("inbox"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box)

    open fun ScreenBuilder.writer(p: Phone11, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone11, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "input_send"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 62)

    protected fun lower(b: Box) = Box(b.left, b.top + 66, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone11, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.job.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }
}

/** What stands below the name in a list, with the one who wrote it. */
private fun Row11.line() = listOfNotNull(by, under.ifEmpty { null }).joinToString(": ")

/** Views with ids. The words of a row lie in a group that can't be pressed, an empty button over the whole row can. The title of a chat opens the facts about her. */
private object Saffron11 : Style11("Saffron", "com.saffron.messenger", ids = true, account = Account11.HINT, changesToMic = true, tabs = Tabs11.BOTTOM, hasChips = true, rowHigh = 182) {
    override fun ScreenBuilder.title(p: Phone11, title: String, sub: String?, box: Box, isChat: Boolean) {
        val n = group(p.id("head_box"), clickable = isChat, box = box) {
            text(title, p.id("head_name"), box = upper(box))
            sub?.let { text(it, p.id("head_line"), box = lower(box)) }
        }
        if (isChat) p.head(n)
    }

    override fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box): Int {
        var button = 0
        group(p.id("dialog_item"), box = box) {
            p.photo(icon(null, p.id("dialog_face"), box = part(p, box, 2, 15, 10, 90)), r)
            group(p.id("dialog_texts"), box = part(p, box, 17, 98, 4, 96)) {
                text(r.name, p.id("dialog_name"), box = part(p, box, 17, 62, 8, 46))
                r.badge?.let { text(it, p.id("dialog_mark"), box = part(p, box, 63, 78, 8, 46)) }
                r.time?.let { text(it, p.id("dialog_when"), box = part(p, box, 80, 98, 8, 46)) }
                text(r.line(), p.id("dialog_last"), box = part(p, box, 17, 84, 52, 92))
                if (r.unread > 0) text("${r.unread}", p.id("dialog_new"), box = part(p, box, 88, 97, 54, 90))
            }
            button =
                node(
                    Node(
                        role = Role.BUTTON,
                        viewId = full(p, "dialog_press"),
                        description = if (r.key.startsWith("chat:")) p.say("openchat", r.name) else r.name,
                        clickable = true,
                        box = part(p, box, 16, 100, 0, 100),
                    ),
                )
        }
        return button
    }

    override fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box) {
        group(p.id("bubble"), box = box) {
            l.from?.let { text(it, p.id("bubble_from"), box = part(p, box, 2, 60, 0, 28)) }
            l.quote?.let { text(it, p.id("bubble_quote"), box = part(p, box, 2, 98, 0, 30)) }
            // Time and state share a line with the words.
            text(l.what, p.id("bubble_text"), box = part(p, box, 2, 66, 32, 100))
            text(l.at, p.id("bubble_when"), box = part(p, box, 67, 84, 60, 100))
            if (l.mine) icon(state, p.id("bubble_ticks"), clickable = false, box = part(p, box, 85, 98, 60, 100))
        }
    }
}

/** What a browser puts around a page. */
internal abstract class Web11(app: String, isWide: Boolean, account: Account11, tabs: Tabs11, rowHigh: Int, hasChips: Boolean = false, opensKeyboard: Boolean = false, stateOnlyLast: Boolean = false) :
    Style11(
        app, "org.heron.browser", ids = false, account = account, isWide = isWide, isWeb = true, tabs = tabs, rowHigh = rowHigh, hasChips = hasChips, opensKeyboard = opensKeyboard,
        stateOnlyLast = stateOnlyLast,
    ) {
    val site = "${app.lowercase()}.example/inbox"

    override fun ScreenBuilder.frame(p: Phone11, inside: ScreenBuilder.() -> Unit) {
        val wide = if (p.isWide) 2160 else 1080
        p.address(this, Box(20, 5, wide - 240, 80))
        group(role = Role.WEB, description = app, box = Box(0, 85, wide, 2400), inside = inside)
    }

    override fun ScreenBuilder.sign(p: Phone11, label: String, name: String, box: Box) = button(label, box = box)

    override fun ScreenBuilder.tab(p: Phone11, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        node(Node(role = Role.BUTTON, text = label, clickable = true, selected = isOn, box = box))
}

/** A site on the phone. A row is a link with a long name for the blind and the same words once more inside; in a message the words come first and one line says who, when and how far. */
private object Quillo11 : Web11("Quillo", isWide = false, account = Account11.HEAD, tabs = Tabs11.TOP, rowHigh = 158, hasChips = true) {
    override fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box) = group(
        clickable = true,
        description = listOfNotNull(r.name, p.say("news", r.unread).takeIf { r.unread > 0 }, r.line().ifEmpty { null }, r.time).joinToString(". "),
        box = box,
    ) {
        text(r.name, box = part(p, box, 4, 60, 6, 48))
        r.time?.let { text(it, box = part(p, box, 78, 97, 6, 48)) }
        text(listOfNotNull(r.line().ifEmpty { null }, r.badge).joinToString(" "), box = part(p, box, 4, 86, 54, 94))
        if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 97, 54, 94))
    }

    override fun ScreenBuilder.messages(p: Phone11, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(box = box) { list(box = box, inside = inside) }
    }

    override fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.quote?.let { text(it, box = part(p, box, 1, 99, 0, 30)) }
            text(l.what, box = part(p, box, 1, 99, 32, 66))
            text(listOfNotNull(if (l.mine) you else l.from ?: name, l.at, state).joinToString(" • "), box = part(p, box, 1, 99, 68, 100))
        }
    }
}

/** Compose. The words of a row are loose texts, how many are new is a picture among them; a message has its time and its state in a description of its own. */
private object Dovetail11 : Style11("Dovetail", "me.dovetail.app", ids = false, account = Account11.FACE, tabs = Tabs11.BOTTOM, rowHigh = 166, toolsAbove = true, isNewestFirst = true) {
    override fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box) = group(clickable = true, box = box) {
        r.time?.let { text(it, box = part(p, box, 80, 98, 8, 46)) }
        text(r.name, box = part(p, box, 5, 60, 8, 46))
        r.badge?.let { text(it, box = part(p, box, 61, 78, 8, 46)) }
        r.by?.let { text(it, box = part(p, box, 5, 22, 52, 92)) }
        if (r.under.isNotEmpty()) text(r.under, box = part(p, box, if (r.by == null) 5 else 23, 88, 52, 92))
        if (r.unread > 0) icon(p.say("news", r.unread), clickable = false, box = part(p, box, 90, 97, 54, 90))
    }

    override fun ScreenBuilder.messages(p: Phone11, box: Box, inside: ScreenBuilder.() -> Unit) {
        list(box = box, inside = inside)
    }

    override fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box) {
        val says = listOfNotNull(if (l.mine) you else l.from ?: name, l.at, state).joinToString(", ")
        node(Node(role = Role.GROUP, text = listOfNotNull(l.quote?.let { "> $it" }, l.what).joinToString("\n"), description = says, box = box))
    }
}

/** A tablet with ids. A row has no text at all, only one sentence for the blind and pictures; a message is a cell with a head line. */
private object Orrery11 : Style11("Orrery", "com.orrery.pad", ids = true, account = Account11.FACE, isWide = true, tabs = Tabs11.TOP, hasChips = true, rowHigh = 190, opensKeyboard = true) {
    override fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box) = group(
        p.id("chat_cell"),
        clickable = true,
        description = listOfNotNull(r.name, r.badge, r.line().ifEmpty { null }, r.state, r.time, p.say("news", r.unread).takeIf { r.unread > 0 }).joinToString("; "),
        box = box,
    ) {
        icon(null, p.id("cell_photo"), clickable = false, box = part(p, box, 2, 16, 10, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box) {
        group(p.id("post"), box = box) {
            text("${if (l.mine) you else l.from ?: name}  ${l.at}", p.id("post_head"), box = part(p, box, 2, 70, 0, 30))
            text(l.what, p.id("post_body"), box = part(p, box, 2, 98, 32, 70))
            l.quote?.let { text(it, p.id("post_answer_to"), box = part(p, box, 2, 60, 72, 100)) }
            state?.let { text(it, p.id("post_state"), box = part(p, box, 62, 98, 72, 100)) }
        }
    }
}

/** Everything is a description, name and time first. A message doesn't say who wrote it: his own stand on the other side and have a state. */
private object Nettle11 : Style11("Nettle", "app.nettle", ids = false, account = Account11.HINT, tabs = Tabs11.TOP, rowHigh = 172, usesPhoneCamera = true, hasChips = true) {
    private fun ScreenBuilder.says(words: String, box: Box, role: Role = Role.TEXT, isOn: Boolean = false, enabled: Boolean = true) =
        node(Node(role = role, description = words, clickable = role != Role.TEXT, enabled = enabled, selected = isOn, box = box))

    override fun ScreenBuilder.frame(p: Phone11, inside: ScreenBuilder.() -> Unit) {
        group(box = Box(0, 0, 1080, 2400), inside = inside)
    }

    override fun ScreenBuilder.title(p: Phone11, title: String, sub: String?, box: Box, isChat: Boolean) {
        says(title, upper(box))
        sub?.let { says(it, lower(box)) }
    }

    override fun ScreenBuilder.note(p: Phone11, text: String, name: String, box: Box) {
        says(text, box)
    }

    override fun ScreenBuilder.sign(p: Phone11, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.word(p: Phone11, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.chip(p: Phone11, label: String, name: String, isOn: Boolean, box: Box) = says(label, box, Role.BUTTON, isOn = isOn)

    override fun ScreenBuilder.tab(p: Phone11, label: String, name: String, isOn: Boolean, news: Int, box: Box) = says("$label\n${if (name == "chats") 1 else 2}/2", box, Role.TAB, isOn = isOn)

    override fun ScreenBuilder.sendButton(p: Phone11, label: String, box: Box, isOn: Boolean) = says(label, box, Role.BUTTON, enabled = isOn)

    override fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box) =
        says(listOfNotNull(r.name, r.time, r.badge, r.line().ifEmpty { null }, "${r.unread}".takeIf { r.unread > 0 }).joinToString("\n"), box, Role.IMAGE)

    override fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box) {
        says(listOfNotNull(l.from, l.quote?.let { "| $it" }, l.what, l.at, state).joinToString("\n"), box)
    }
}

/** For streaks. Its ids mean nothing, the list never shows what was written, a message has no time of its own, and the stickers have no names. */
private object Minnow11 : Style11(
    "Minnow", "com.minnow.daily", ids = true, account = Account11.HEAD, tabs = Tabs11.NONE, rowHigh = 168, hidesWords = true, namesStickers = false, opensKeyboard = true, stateOnlyLast = true,
) {
    override fun idName(name: String) = "v_${Integer.toString(Math.floorMod(name.hashCode() * 7, 9_000) + 36, 36)}"

    override fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box) = group(p.id("m_row"), clickable = true, box = box) {
        text(r.name, p.id("m_name"), box = part(p, box, 14, 64, 8, 48))
        icon(listOfNotNull(r.under.ifEmpty { null }, r.badge).joinToString(", ").ifEmpty { null }, p.id("m_sign"), clickable = false, box = part(p, box, 14, 22, 52, 90))
        r.time?.let { text(it, p.id("m_when"), box = part(p, box, 24, 50, 52, 90)) }
        r.flames?.let { text("$it 🔥", p.id("m_days"), box = part(p, box, 66, 83, 20, 80)) }
        if (r.key.startsWith("chat:")) p.camera(icon(p.w("camera"), p.id("m_shot"), box = part(p, box, 85, 98, 15, 85)), r)
    }

    override fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box) {
        group(p.id("m_msg"), box = box) {
            text(if (l.mine) you else l.from ?: name, p.id("m_who"), box = part(p, box, 0, 50, 0, 32))
            l.quote?.let { text(it, p.id("m_quote"), box = part(p, box, 51, 100, 0, 32)) }
            text(l.what, p.id("m_words"), box = part(p, box, 0, 100, 34, 70))
            state?.let { text(it, p.id("m_state"), box = part(p, box, 0, 100, 72, 100)) }
        }
    }
}

/** A site on a tablet. The whole row is one button with the words in two lines, the messages are articles with a sentence for the blind and the words below. */
private object Lumo11 : Web11("Lumo", isWide = true, account = Account11.HINT, tabs = Tabs11.NONE, rowHigh = 150, stateOnlyLast = true) {
    override fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box) = group(role = Role.BUTTON, clickable = true, box = box) {
        group(box = part(p, box, 2, 98, 6, 48)) {
            text(listOfNotNull(r.name, r.badge).joinToString(" "), box = part(p, box, 3, 76, 8, 46))
            r.time?.let { text(it, box = part(p, box, 78, 98, 8, 46)) }
        }
        text("${r.line()}${if (r.unread > 0) " (${r.unread})" else ""}", box = part(p, box, 3, 97, 52, 92))
    }

    override fun ScreenBuilder.messages(p: Phone11, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(box = box, inside = inside)
    }

    override fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box) {
        group(description = "${if (l.mine) you else l.from ?: name}, ${l.at}", box = box) {
            group(box = part(p, box, 1, 99, 0, 68)) {
                l.quote?.let { text(it, box = part(p, box, 2, 98, 0, 30)) }
                text(l.what, box = part(p, box, 2, 98, 32, 66))
            }
            state?.let { text(it, box = part(p, box, 50, 99, 70, 100)) }
        }
    }
}

/** Views with ids. The send button is a picture without any name, only its id tells; name and time are one text, his own messages and hers have different ids. */
private object Parsnip11 : Style11("Parsnip", "io.parsnip.chat", ids = true, account = Account11.HEAD, tabs = Tabs11.BOTTOM, rowHigh = 174, isNewestFirst = true, toolsAbove = true) {
    override fun ScreenBuilder.sendButton(p: Phone11, label: String, box: Box, isOn: Boolean) =
        node(Node(role = Role.IMAGE, viewId = full(p, "button_send_message"), clickable = true, enabled = isOn, box = box))

    override fun ScreenBuilder.row(p: Phone11, r: Row11, number: Int, box: Box) = group(p.id("entry"), clickable = true, box = box) {
        p.photo(icon(r.name.take(1), p.id("entry_letter"), box = part(p, box, 2, 14, 10, 90)), r)
        text(r.line(), p.id("entry_line"), box = part(p, box, 16, 84, 52, 92))
        text(r.name, p.id("entry_name"), box = part(p, box, 16, 60, 8, 48))
        group(p.id("entry_side"), box = part(p, box, 61, 98, 6, 96)) {
            text(listOfNotNull(r.badge, r.time).joinToString(" "), p.id("entry_side_top"), box = part(p, box, 62, 98, 8, 48))
            if (r.unread > 0) text("${r.unread}", p.id("entry_side_count"), box = part(p, box, 88, 97, 54, 92))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone11, l: Line11, state: String?, you: String, name: String, box: Box) {
        val side = if (l.mine) "out" else "in"
        group(p.id("line_$side"), box = box) {
            l.from?.let { text(it, p.id("line_${side}_name"), box = part(p, box, 2, 50, 0, 30)) }
            l.quote?.let { group(p.id("line_${side}_reply"), box = part(p, box, 2, 98, 0, 32)) { text(it, p.id("line_${side}_reply_text"), box = part(p, box, 4, 96, 2, 30)) } }
            text(l.what, p.id("line_${side}_text"), box = part(p, box, 2, 98, 34, 68))
            text(listOfNotNull(l.at, state).joinToString(", "), p.id("line_${side}_info"), box = part(p, box, 40, 98, 70, 100))
        }
    }
}

internal val styles11: List<Style11> = listOf(Saffron11, Quillo11, Dovetail11, Orrery11, Nettle11, Minnow11, Lumo11, Parsnip11)
