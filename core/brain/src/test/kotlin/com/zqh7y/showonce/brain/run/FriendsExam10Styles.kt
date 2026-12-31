package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

internal enum class Tabs10 { TOP, BOTTOM, NONE }

/** The one small place where an app says which account is on: the send button, a line below the list, or the line under the name in a chat. */
internal enum class Account10 { SEND, FOOT, UNDER_NAME }

/** How a messenger builds its pages. Every one of the eight has its own tree. */
internal abstract class Style10(
    val app: String,
    val packageName: String,
    val ids: Boolean,
    val account: Account10,
    val isWide: Boolean = false,
    val isWeb: Boolean = false,
    /** Without words in the field the send button is a microphone. */
    val changesToMic: Boolean = false,
    val tabs: Tabs10 = Tabs10.BOTTOM,
    /** All, friends, groups: small buttons above the list. */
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

    protected fun full(p: Phone10, name: String) = p.id(name)?.let { "$packageName:id/$it" }

    open fun ScreenBuilder.frame(p: Phone10, inside: ScreenBuilder.() -> Unit) = inside()

    /** What lies around the messages of a chat. */
    open fun ScreenBuilder.messages(p: Phone10, box: Box, inside: ScreenBuilder.() -> Unit) {
        list(p.id("history"), box = box, inside = inside)
    }

    /** What lies around the field and its buttons. */
    open fun ScreenBuilder.foot(p: Phone10, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(p.id("compose_area"), box = box, inside = inside)
    }

    open fun ScreenBuilder.title(p: Phone10, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("toolbar_title"), box = upper(box))
        sub?.let { text(it, p.id("toolbar_subtitle"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone10, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone10, label: String, name: String, box: Box): Int = button(label, p.id(name), box = box)

    open fun ScreenBuilder.tab(p: Phone10, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        node(Node(role = Role.TAB, viewId = full(p, "nav_$name"), description = if (news > 0) "$label, $news" else label, clickable = true, selected = isOn, box = box))

    /** A small button that stays pressed. */
    open fun ScreenBuilder.chip(p: Phone10, label: String, name: String, isOn: Boolean, box: Box): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "chip_$name"), text = label, clickable = true, selected = isOn, box = box))

    open fun ScreenBuilder.note(p: Phone10, text: String, name: String, box: Box) {
        text(text, p.id(name), box = box)
    }

    open fun ScreenBuilder.rowList(p: Phone10, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("conversations"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box)

    open fun ScreenBuilder.writer(p: Phone10, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone10, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "compose_send"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 62)

    protected fun lower(b: Box) = Box(b.left, b.top + 66, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone10, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.job.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }
}

/** What stands below the name in a list, with the one who wrote it. */
private fun Row10.line() = listOfNotNull(by, under.ifEmpty { null }).joinToString(": ")

/** Views with ids. The snippet stands before the name in the tree, name and time share a line, the newest message comes first. */
private object Pollen10 : Style10("Pollen", "app.pollen.chat", ids = true, account = Account10.SEND, tabs = Tabs10.BOTTOM, hasChips = true, rowHigh = 178, isNewestFirst = true) {
    override fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box) = group(p.id("convo"), clickable = true, box = box) {
        text(r.line(), p.id("convo_snippet"), box = part(p, box, 17, 84, 52, 92))
        group(p.id("convo_header"), box = part(p, box, 17, 98, 6, 48)) {
            text(r.name, p.id("convo_title"), box = part(p, box, 17, 64, 8, 46))
            r.badge?.let { text(it, p.id("convo_tag"), box = part(p, box, 65, 81, 8, 46)) }
            r.time?.let { text(it, p.id("convo_date"), box = part(p, box, 82, 98, 8, 46)) }
        }
        p.photo(icon(null, p.id("convo_avatar"), box = part(p, box, 2, 15, 10, 90)), r)
        if (r.unread > 0) text("${r.unread}", p.id("convo_count"), box = part(p, box, 90, 97, 54, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "msg_out" else "msg_in"), box = box) {
            l.quote?.let { group(p.id("msg_quote"), box = part(p, box, 2, 98, 0, 30)) { text(it, p.id("msg_quote_body"), box = part(p, box, 4, 96, 2, 28)) } }
            l.from?.let { text(it, p.id("msg_sender"), box = part(p, box, 2, 60, 0, 28)) }
            text(l.what, p.id("msg_body"), box = part(p, box, 2, 98, 32, 68))
            group(p.id("msg_meta"), box = part(p, box, 40, 98, 70, 100)) {
                text(l.at, p.id("msg_time"), box = part(p, box, 42, 64, 71, 99))
                state?.let { icon(it, p.id("msg_status"), clickable = false, box = part(p, box, 66, 97, 71, 99)) }
            }
        }
    }
}

/** What a browser puts around a page. */
internal abstract class Web10(app: String, isWide: Boolean, account: Account10, tabs: Tabs10, rowHigh: Int, hasChips: Boolean = false, opensKeyboard: Boolean = false, changesToMic: Boolean = false) :
    Style10(
        app, "org.finch.browser", ids = false, account = account, isWide = isWide, isWeb = true, tabs = tabs, rowHigh = rowHigh, hasChips = hasChips, opensKeyboard = opensKeyboard,
        changesToMic = changesToMic,
    ) {
    val site = "web.${app.lowercase()}.example"

    override fun ScreenBuilder.frame(p: Phone10, inside: ScreenBuilder.() -> Unit) {
        val wide = if (p.isWide) 2160 else 1080
        p.address(this, Box(20, 5, wide - 240, 80))
        group(role = Role.WEB, description = app, box = Box(0, 85, wide, 2400)) { group(box = Box(0, 85, wide, 2400), inside = inside) }
    }

    override fun ScreenBuilder.sign(p: Phone10, label: String, name: String, box: Box) = button(label, box = box)

    override fun ScreenBuilder.tab(p: Phone10, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        node(Node(role = Role.TAB, text = if (news > 0) "$label ($news)" else label, clickable = true, selected = isOn, box = box))

    override fun ScreenBuilder.sendButton(p: Phone10, label: String, box: Box, isOn: Boolean) = button(label, enabled = isOn, box = box)
}

/** A site on the phone. The row is a link that holds its words one after the other, the snippet is cut into who and what; a message is words, a separate time and a word for the state. */
private object Kettle10 : Web10("Kettle", isWide = false, account = Account10.UNDER_NAME, tabs = Tabs10.TOP, rowHigh = 164) {
    override fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box) = group(clickable = true, box = box) {
        group(box = part(p, box, 3, 97, 4, 50)) {
            text(r.name, box = part(p, box, 3, 58, 6, 48))
            r.badge?.let { text(it, box = part(p, box, 59, 77, 6, 48)) }
            r.time?.let { text(it, box = part(p, box, 78, 97, 6, 48)) }
        }
        group(box = part(p, box, 3, 97, 52, 96)) {
            r.by?.let { text("$it: ", box = part(p, box, 3, 20, 54, 94)) }
            if (r.under.isNotEmpty()) text(r.under, box = part(p, box, if (r.by == null) 3 else 21, 86, 54, 94))
            if (r.unread > 0) text(p.say("news", r.unread), box = part(p, box, 87, 97, 54, 94))
        }
    }

    override fun ScreenBuilder.messages(p: Phone10, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(box = box, inside = inside)
    }

    override fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text("${if (l.mine) you else l.from ?: name}:", box = part(p, box, 1, 30, 0, 32))
            l.quote?.let { text("“$it”", box = part(p, box, 31, 99, 0, 32)) }
            text(l.what, box = part(p, box, 1, 99, 34, 68))
            text(l.at, box = part(p, box, 1, 30, 70, 100))
            state?.let { text(it, box = part(p, box, 31, 99, 70, 100)) }
        }
    }
}

/** Compose. A row and a message are one text each, joined by commas, and the state is a state of the message. */
private object Umbra10 : Style10("Umbra", "net.umbra.im", ids = false, account = Account10.FOOT, changesToMic = true, tabs = Tabs10.TOP, hasChips = true, rowHigh = 168) {
    override fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box) = node(
        Node(
            role = Role.GROUP,
            text = listOfNotNull(r.name, r.line().ifEmpty { null }, r.state, r.time, r.badge, p.say("news", r.unread).takeIf { r.unread > 0 }).joinToString(", "),
            clickable = true,
            longClickable = true,
            box = box,
        ),
    )

    override fun ScreenBuilder.messages(p: Phone10, box: Box, inside: ScreenBuilder.() -> Unit) {
        list(box = box, inside = inside)
    }

    override fun ScreenBuilder.foot(p: Phone10, box: Box, inside: ScreenBuilder.() -> Unit) = inside()

    override fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box) {
        node(Node(role = Role.TEXT, text = listOfNotNull(if (l.mine) you else l.from ?: name, l.quote?.let { "«$it»" }, l.what, l.at).joinToString(", "), state = state, box = box))
    }
}

/** A tablet with ids. The whole row can be pressed and has the name in its description, the words in it are single views; only the last message of his has a state. */
private object Fathom10 : Style10(
    "Fathom", "com.fathom.tab", ids = true, account = Account10.UNDER_NAME, isWide = true, tabs = Tabs10.NONE, hasChips = true, rowHigh = 186, stateOnlyLast = true, isNewestFirst = true,
) {
    override fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box) = group(p.id("thread"), clickable = true, description = r.name, box = box) {
        text(r.name, p.id("thread_name"), box = part(p, box, 14, 62, 8, 46))
        r.time?.let { text(it, p.id("thread_time"), box = part(p, box, 80, 98, 8, 44)) }
        text(r.line(), p.id("thread_text"), box = part(p, box, 14, 84, 50, 88))
        r.badge?.let { text(it, p.id("thread_tag"), box = part(p, box, 63, 79, 8, 44)) }
        if (r.unread > 0) text("${r.unread}", p.id("thread_unread"), box = part(p, box, 88, 97, 52, 88))
    }

    override fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box) {
        group(p.id("cell"), box = box) {
            text(l.from ?: if (l.mine) you else name, p.id("cell_author"), box = part(p, box, 2, 50, 0, 30))
            text(l.at, p.id("cell_time"), box = part(p, box, 70, 98, 0, 30))
            text(l.what, p.id("cell_text"), box = part(p, box, 2, 98, 32, 66))
            l.quote?.let { text(it, p.id("cell_reply_to"), box = part(p, box, 2, 60, 68, 100)) }
            state?.let { text(it, p.id("cell_state"), box = part(p, box, 61, 98, 68, 100)) }
        }
    }
}

/** Everything is a description with one word below the other, the whole message too. Pictures of the page lie in groups without a name. */
private object Ribbit10 : Style10("Ribbit", "io.ribbit.mobile", ids = false, account = Account10.SEND, tabs = Tabs10.BOTTOM, rowHigh = 170, usesPhoneCamera = true, toolsAbove = true) {
    private fun ScreenBuilder.says(words: String, box: Box, role: Role = Role.GROUP, isOn: Boolean = false, enabled: Boolean = true) =
        node(Node(role = role, description = words, clickable = role != Role.GROUP, enabled = enabled, selected = isOn, box = box))

    override fun ScreenBuilder.frame(p: Phone10, inside: ScreenBuilder.() -> Unit) {
        group(box = Box(0, 0, 1080, 2400)) { group(box = Box(0, 0, 1080, 2400), inside = inside) }
    }

    override fun ScreenBuilder.title(p: Phone10, title: String, sub: String?, box: Box, isChat: Boolean) {
        says(listOfNotNull(title, sub).joinToString("\n"), box)
    }

    override fun ScreenBuilder.note(p: Phone10, text: String, name: String, box: Box) {
        says(text, box)
    }

    override fun ScreenBuilder.sign(p: Phone10, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.word(p: Phone10, label: String, name: String, box: Box) = says(label, box, Role.BUTTON)

    override fun ScreenBuilder.tab(p: Phone10, label: String, name: String, isOn: Boolean, news: Int, box: Box) = says(if (news > 0) "$label\n$news" else label, box, Role.TAB, isOn = isOn)

    override fun ScreenBuilder.sendButton(p: Phone10, label: String, box: Box, isOn: Boolean) = says(label, box, Role.BUTTON, enabled = isOn)

    override fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box) =
        says(listOfNotNull(r.name, r.line().ifEmpty { null }, r.badge, r.time, r.state, "${r.unread}".takeIf { r.unread > 0 }).joinToString("\n"), box, Role.BUTTON)

    override fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box) {
        says(listOfNotNull(if (l.mine) you else l.from ?: name, l.quote?.let { "> $it" }, l.what, l.at, state).joinToString("\n"), box)
    }
}

/** For streaks. Its ids mean nothing, the list never shows what was written, and the stickers have no names. */
private object Tally10 : Style10(
    "Tally", "com.tally.streaks", ids = true, account = Account10.FOOT, tabs = Tabs10.BOTTOM, rowHigh = 162, hidesWords = true, namesStickers = false, opensKeyboard = true,
) {
    override fun idName(name: String) = "a${Integer.toHexString(Math.floorMod(name.hashCode(), 4_000) + 90)}"

    override fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box) = group(p.id("t_row"), clickable = true, box = box) {
        r.flames?.let { text("🔥$it", p.id("t_flames"), box = part(p, box, 66, 82, 10, 90)) }
        text(r.name, p.id("t_name"), box = part(p, box, 4, 64, 8, 48))
        text(listOfNotNull(r.under.ifEmpty { null }, r.time, r.badge).joinToString(" · "), p.id("t_status"), box = part(p, box, 4, 64, 52, 90))
        if (r.key.startsWith("chat:")) p.camera(icon(p.w("camera"), p.id("t_snap"), box = part(p, box, 85, 97, 20, 80)), r)
    }

    override fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box) {
        group(p.id("t_msg"), box = box) {
            text((if (l.mine) you else l.from ?: name).uppercase(), p.id("t_who"), box = part(p, box, 0, 50, 0, 30))
            text(listOfNotNull(l.quote?.let { "| $it" }, l.what).joinToString("\n"), p.id("t_words"), box = part(p, box, 0, 100, 32, 72))
            text(listOfNotNull(state, l.at).joinToString(" · "), p.id("t_foot"), box = part(p, box, 0, 100, 74, 100))
        }
    }
}

/** A site on a tablet, built like a table: a row of three cells, the messages are grouped with a name for the blind. */
private object Gazette10 : Web10("Gazette", isWide = true, account = Account10.FOOT, tabs = Tabs10.TOP, rowHigh = 160, hasChips = true, opensKeyboard = true) {
    override fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box) = group(clickable = true, box = box) {
        group(box = part(p, box, 1, 34, 6, 94)) { text(r.name, box = part(p, box, 2, 33, 10, 90)) }
        group(box = part(p, box, 35, 80, 6, 94)) { text(listOfNotNull(r.badge, r.line().ifEmpty { null }).joinToString(" "), box = part(p, box, 36, 79, 10, 90)) }
        group(box = part(p, box, 81, 99, 6, 94)) { text(listOfNotNull(r.time, "(${r.unread})".takeIf { r.unread > 0 }).joinToString(" "), box = part(p, box, 82, 98, 10, 90)) }
    }

    override fun ScreenBuilder.messages(p: Phone10, box: Box, inside: ScreenBuilder.() -> Unit) {
        group(box = box) { group(box = box, inside = inside) }
    }

    override fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box) {
        group(description = listOfNotNull(if (l.mine) you else l.from ?: name, l.at, state).joinToString(", "), box = box) {
            l.quote?.let { group(box = part(p, box, 1, 99, 0, 34)) { text(it, box = part(p, box, 3, 97, 2, 32)) } }
            text(l.what, box = part(p, box, 1, 99, 36, 98))
        }
    }
}

/** Rows without text: a picture with the name of the person, and one with everything else. Compose, no ids; a message has its foot in a description. */
private object Mica10 : Style10("Mica", "org.mica.talk", ids = false, account = Account10.UNDER_NAME, tabs = Tabs10.NONE, rowHigh = 172, toolsAbove = true, changesToMic = true, isNewestFirst = true) {
    override fun ScreenBuilder.row(p: Phone10, r: Row10, number: Int, box: Box) = group(clickable = true, box = box) {
        icon(r.name, clickable = false, box = part(p, box, 2, 18, 8, 92))
        icon(
            listOfNotNull(
                r.line().ifEmpty {
                    null
                },
                r.badge,
                r.time,
                p.say("news", r.unread).takeIf { r.unread > 0 },
            ).joinToString(" · ").ifEmpty { null },
            clickable = false,
            box = part(p, box, 20, 98, 50, 94),
        )
    }

    override fun ScreenBuilder.bubble(p: Phone10, l: Line10, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.quote?.let { text(it, box = part(p, box, 2, 98, 0, 28)) }
            text(l.what, box = part(p, box, 2, 98, 30, 66))
            icon(listOfNotNull(if (l.mine) you else l.from ?: name, l.at, state).joinToString(" · "), clickable = false, box = part(p, box, 2, 98, 68, 100))
        }
    }
}

internal val styles10: List<Style10> = listOf(Pollen10, Kettle10, Umbra10, Fathom10, Ribbit10, Tally10, Gazette10, Mica10)
