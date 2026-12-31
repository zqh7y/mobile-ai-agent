package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

internal enum class Tabs7 { TOP, BOTTOM, NONE }

/** How a messenger builds its pages. Every one of the ten has its own tree. */
internal abstract class Style7(
    val app: String,
    val packageName: String,
    val ids: Boolean,
    val isWide: Boolean = false,
    val isWeb: Boolean = false,
    /** Without words in the field the send button is a microphone. */
    val changesToMic: Boolean = false,
    val tabs: Tabs7 = Tabs7.BOTTOM,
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
) {
    /** The name of an id in the app. Some shorten them all to the same. */
    open fun idName(name: String): String = name

    protected fun full(p: Phone7, name: String) = p.id(name)?.let { "$packageName:id/$it" }

    open fun ScreenBuilder.frame(p: Phone7, inside: ScreenBuilder.() -> Unit) = inside()

    open fun ScreenBuilder.title(p: Phone7, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, p.id("toolbar_name"), box = upper(box))
        sub?.let { text(it, p.id("toolbar_info"), box = lower(box)) }
    }

    /** A button that is a picture. */
    open fun ScreenBuilder.sign(p: Phone7, label: String, name: String, box: Box): Int = node(Node(role = Role.BUTTON, viewId = full(p, name), description = label, clickable = true, box = box))

    open fun ScreenBuilder.word(p: Phone7, label: String, name: String, box: Box): Int = button(label, p.id(name), box = box)

    open fun ScreenBuilder.tab(p: Phone7, label: String, name: String, isOn: Boolean, news: Int, box: Box): Int =
        group(p.id("tab_$name"), clickable = true, description = if (news > 0) "$label, ${p.say("unread", news)}" else label, role = Role.TAB, box = box) {
            text(label, p.id("tab_label"), box = part(p, box, 10, 80, 50, 95))
        }

    /** A small button that stays pressed. */
    open fun ScreenBuilder.chip(p: Phone7, label: String, name: String, isOn: Boolean, box: Box): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "filter_chip"), text = label, clickable = true, checkable = true, checked = isOn, box = box))

    open fun ScreenBuilder.note(p: Phone7, text: String, name: String, box: Box) {
        text(text, p.id(name), box = box)
    }

    open fun ScreenBuilder.rowList(p: Phone7, box: Box, inside: ScreenBuilder.() -> Unit): Int = list(p.id("recycler"), box = box, inside = inside)

    abstract fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box): Int

    abstract fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box)

    open fun ScreenBuilder.writer(p: Phone7, hint: String, name: String, text: String, box: Box, key: String, set: (String) -> Unit) {
        val n = node(Node(role = Role.FIELD, viewId = full(p, name), hint = hint, text = text.ifEmpty { null }, editable = true, clickable = true, focused = p.isWriting(key), box = box))
        p.writer(n, key, set)
    }

    open fun ScreenBuilder.sendButton(p: Phone7, label: String, box: Box, isOn: Boolean): Int =
        node(Node(role = Role.BUTTON, viewId = full(p, "button_send"), description = label, clickable = true, enabled = isOn, box = box))

    protected fun upper(b: Box) = Box(b.left, b.top, b.right, b.top + 65)

    protected fun lower(b: Box) = Box(b.left, b.top + 68, b.right, b.bottom)

    /** A part of [b], in hundredths, counted from the side where reading begins. */
    protected fun part(p: Phone7, b: Box, from: Int, to: Int, top: Int, bottom: Int): Box {
        fun x(k: Int) = b.width * k / 100
        val (y, z) = b.top + b.height * top / 100 to b.top + b.height * bottom / 100
        return if (p.job.rtl) Box(b.right - x(to), y, b.right - x(from), z) else Box(b.left + x(from), y, b.left + x(to), z)
    }

    protected fun Line7.said() = listOfNotNull(quote?.let { "« $it »" }, what).joinToString("\n")
}

/** Views with ids. The preview comes before the time, the unread count is a text, the state of a message is a picture beside its time. */
private object Marlo7 : Style7("Marlo", "com.marlo.messenger", ids = true, changesToMic = true, hasChips = true, rowHigh = 190) {
    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box) = row(p.id("conversation_row"), number = number, box = box) {
        icon(null, p.id("row_photo"), clickable = false, box = part(p, box, 2, 15, 10, 90))
        text(r.name, p.id("row_name"), box = part(p, box, 18, 70, 10, 48))
        text(r.under, p.id("row_snippet"), box = part(p, box, 18, 82, 52, 90))
        r.time?.let { text(it, p.id("row_when"), box = part(p, box, 78, 98, 10, 44)) }
        r.badge?.let { text(it, p.id("row_flag"), box = part(p, box, 71, 77, 10, 44)) }
        if (r.unread > 0) text("${r.unread}", p.id("row_count"), box = part(p, box, 88, 98, 52, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        group(p.id(if (l.mine) "bubble_out" else "bubble_in"), box = box) {
            l.from?.let { text(it, p.id("bubble_sender"), box = part(p, box, 3, 60, 0, 30)) }
            text(l.said(), p.id("bubble_text"), box = part(p, box, 3, 70, 30, 100))
            text(l.at, p.id("bubble_time"), box = part(p, box, 72, 88, 50, 100))
            state?.let { icon(it, p.id("bubble_tick"), clickable = false, box = part(p, box, 89, 98, 50, 100)) }
        }
    }
}

/** Compose without ids: everything of a row is one sentence for the blind, with commas, and no other text. */
private object Quillet7 : Style7("Quillet", "org.quillet.app", ids = false, tabs = Tabs7.NONE, rowHigh = 200, hasSearchBox = true, toolsBehind = true) {
    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box) = node(
        Node(
            role = Role.GROUP,
            description = listOfNotNull(r.name, r.badge, r.under.ifEmpty { null }, r.time, p.say("unread", r.unread).takeIf { r.unread > 0 }).joinToString(", "),
            clickable = true,
            longClickable = true,
            selected = r.isSelected,
            box = box,
        ),
    )

    override fun ScreenBuilder.title(p: Phone7, title: String, sub: String?, box: Box, isChat: Boolean) {
        text(title, box = upper(box))
        sub?.let { text(it, box = lower(box)) }
    }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text(l.said(), box = part(p, box, 3, 97, 0, 60))
            text(listOfNotNull(l.from ?: you.takeIf { l.mine }, l.at, state).joinToString(" • "), box = part(p, box, 3, 97, 62, 100))
        }
    }
}

/** What a browser puts around a page. */
internal abstract class Web7(app: String, isWide: Boolean, tabs: Tabs7, hasChips: Boolean = false, rowHigh: Int) :
    Style7(app, "org.driftwood.browser", ids = false, isWide = isWide, isWeb = true, tabs = tabs, hasChips = hasChips, rowHigh = rowHigh) {
    val site = "${app.lowercase()}.example/messages"

    override fun ScreenBuilder.frame(p: Phone7, inside: ScreenBuilder.() -> Unit) {
        val wide = if (p.isWide) 2180 else 1080
        p.address(this, Box(20, 5, wide - 160, 80))
        group(role = Role.WEB, box = Box(0, 85, wide, 2400), inside = inside)
        p.translation(this, Box(0, 2_285, wide, 2_395))
    }

    override fun ScreenBuilder.sign(p: Phone7, label: String, name: String, box: Box) = button(label, box = box)

    override fun ScreenBuilder.tab(p: Phone7, label: String, name: String, isOn: Boolean, news: Int, box: Box) =
        button(if (news > 0) "$label $news" else label, role = Role.TEXT, selected = isOn, box = box)

    override fun ScreenBuilder.chip(p: Phone7, label: String, name: String, isOn: Boolean, box: Box) = button(label, role = Role.TAB, selected = isOn, box = box)

    override fun ScreenBuilder.sendButton(p: Phone7, label: String, box: Box, isOn: Boolean) = button(label, enabled = isOn, box = box)

    override fun ScreenBuilder.rowList(p: Phone7, box: Box, inside: ScreenBuilder.() -> Unit) = list(role = Role.LIST, box = box, inside = inside)
}

/** A site on the phone: a row is a link with its texts four groups deep, and above each message a text for the blind says who wrote it. */
private object Tessera7 : Web7("Tessera", isWide = false, tabs = Tabs7.TOP, hasChips = true, rowHigh = 168) {
    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box) = group(clickable = true, role = Role.TEXT, box = box) {
        group(box = part(p, box, 1, 99, 2, 98)) {
            group(box = part(p, box, 14, 99, 4, 96)) {
                group(box = part(p, box, 14, 78, 6, 50)) { text(r.name, box = part(p, box, 14, 76, 8, 48)) }
                group(box = part(p, box, 14, 99, 52, 94)) {
                    text(r.under, box = part(p, box, 14, 70, 54, 92))
                    text(listOfNotNull(r.badge, r.time).joinToString(" "), box = part(p, box, 72, 98, 54, 92))
                }
            }
        }
        if (r.unread > 0) text(p.say("unread", r.unread), box = part(p, box, 79, 98, 8, 48))
    }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        text(if (l.mine) p.job.w.getValue("yousaid") else p.say("shesaid", l.from ?: name), box = part(p, box, 0, 60, 0, 30))
        group(box = part(p, box, 0, 100, 32, 100)) {
            text(l.said(), box = part(p, box, 2, 66, 34, 100))
            text(l.at, box = part(p, box, 68, 82, 34, 100))
            state?.let { text(it, box = part(p, box, 83, 100, 34, 100)) }
        }
    }
}

/** A tablet with ids. The marked row says so in its state, the name of the open chat stands in a bar of its own frame. */
private object Kestrel7 : Style7("Kestrel", "net.kestrel.tablet", ids = true, isWide = true, tabs = Tabs7.BOTTOM, hasChips = true, rowHigh = 180) {
    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box) =
        group(p.id("list_item"), clickable = true, description = null, box = box) {
            group(p.id("item_top"), box = part(p, box, 14, 99, 6, 50)) {
                text(r.name, p.id("item_title"), box = part(p, box, 14, 70, 8, 48))
                r.time?.let { text(it, p.id("item_date"), box = part(p, box, 80, 98, 8, 40)) }
            }
            text(listOfNotNull(r.badge, r.under).joinToString(" · "), p.id("item_summary"), box = part(p, box, 14, 84, 52, 90))
            if (r.isSelected) node(Node(role = Role.GROUP, viewId = full(p, "item_marker"), selected = true, box = part(p, box, 0, 1, 0, 100)))
            if (r.unread > 0) text("${r.unread}", p.id("item_unread"), box = part(p, box, 88, 98, 52, 90))
        }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        group(p.id("msg"), box = box) {
            text(listOfNotNull(if (l.mine) you else l.from ?: name, l.at).joinToString(", "), p.id("msg_head"), box = part(p, box, 2, 70, 0, 38))
            text(l.said(), p.id("msg_text"), box = part(p, box, 2, 98, 40, 100))
            state?.let { text(it, p.id("msg_state"), box = part(p, box, 72, 98, 0, 38)) }
        }
    }
}

/** What takes the press in a row is an empty sheet, and it comes before the texts. No ids. */
private object Bramble7 : Style7("Bramble", "im.bramble", ids = false, changesToMic = true, tabs = Tabs7.TOP, hasCallSheet = true, rowHigh = 164) {
    private fun ScreenBuilder.pieces(p: Phone7, r: Row7, box: Box): Int {
        val sheet = node(Node(role = Role.BUTTON, clickable = true, longClickable = true, box = box))
        text(r.name, box = part(p, box, 15, 68, 8, 48))
        r.time?.let { text(it, box = part(p, box, 80, 98, 8, 40)) }
        r.badge?.let { text(it, box = part(p, box, 69, 79, 8, 48)) }
        text(r.under, box = part(p, box, 15, 84, 52, 90))
        if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
        return sheet
    }

    /** In every other job a row has a frame, else all pieces of all rows lie side by side in the list. */
    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box): Int {
        if (p.job.number % 20 == 4) return pieces(p, r, box)
        var sheet = 0
        group(box = box) { sheet = pieces(p, r, box) }
        return sheet
    }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        l.from?.let { text(it, box = part(p, box, 3, 60, 0, 28)) }
        text(l.said() + "  " + l.at, box = part(p, box, 3, 97, 30, 72))
        state?.let { text(it, box = part(p, box, 50, 97, 74, 100)) }
    }
}

/** A site on a tablet: a message is one group with a sentence for the blind, the time of a row comes before the name. */
private object Harbour7 : Web7("Harbour", isWide = true, tabs = Tabs7.NONE, rowHigh = 172) {
    private fun ScreenBuilder.words(p: Phone7, r: Row7, box: Box) {
        r.time?.let { text(it, box = part(p, box, 80, 98, 8, 44)) }
        group(box = part(p, box, 3, 78, 4, 96)) {
            text(r.name + r.badge?.let { " $it" }.orEmpty(), box = part(p, box, 4, 76, 8, 48))
            text(r.under, box = part(p, box, 4, 76, 52, 90))
        }
        if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
    }

    /** In every other job the link is an empty sheet over the words, else they lie in it. */
    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box): Int {
        if (p.job.number % 20 != 5) return group(clickable = true, box = box) { words(p, r, box) }
        var link = 0
        group(box = box) {
            link = node(Node(role = Role.GROUP, clickable = true, selected = r.isSelected, box = box))
            words(p, r, box)
        }
        return link
    }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        group(description = listOfNotNull(if (l.mine) you else l.from ?: name, l.at, l.said(), state).joinToString(", "), box = box) {
            text(l.said(), box = part(p, box, 2, 98, 4, 60))
            text(listOfNotNull(l.at, state).joinToString(", "), box = part(p, box, 2, 98, 62, 100))
        }
    }
}

/** Like the app for SMS: no tabs, the cursor is in the field at once, and only the last message says how far it got. */
private object Nettle7 :
    Style7("Nettle", "com.nettle.sms", ids = true, tabs = Tabs7.NONE, rowHigh = 210, usesPhoneCamera = true, opensKeyboard = true, stateOnlyLast = true, toolsBehind = true) {
    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box) = row(p.id("swipeable_item"), number = number, box = box) {
        group(p.id("item_content"), box = part(p, box, 14, 99, 2, 98)) {
            text(r.name, p.id("from"), box = part(p, box, 15, 70, 8, 46))
            text(listOfNotNull(r.under, r.time).joinToString(" · "), p.id("subject"), box = part(p, box, 15, 86, 50, 90))
            r.badge?.let { text(it, p.id("from_note"), box = part(p, box, 71, 98, 8, 46)) }
            if (r.unread > 0) icon(p.say("unread", r.unread), p.id("dot"), clickable = false, box = part(p, box, 90, 97, 55, 85))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        group(p.id("message_layout"), box = box) {
            text(l.said(), p.id("message_content"), description = "${if (l.mine) you else l.from ?: name}: ${l.said()}, ${l.at}", box = part(p, box, 2, 98, 0, 62))
            state?.let { text(it, p.id("message_status"), box = part(p, box, 40, 98, 64, 100)) }
        }
    }
}

/** A tablet with Compose, no ids: loose texts beside a pressable area, the marked row says so in words of its state. */
private object Juniper7 : Style7("Juniper", "io.juniper.chat", ids = false, isWide = true, changesToMic = true, tabs = Tabs7.TOP, rowHigh = 186, hasCallSheet = true) {
    override fun ScreenBuilder.sign(p: Phone7, label: String, name: String, box: Box) = group(clickable = true, box = box) { icon(label, clickable = false, box = part(p, box, 20, 80, 20, 80)) }

    override fun ScreenBuilder.word(p: Phone7, label: String, name: String, box: Box) = group(clickable = true, box = box) { text(label, box = part(p, box, 8, 92, 20, 80)) }

    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box) = group(clickable = true, box = box) {
        text(r.name, box = part(p, box, 14, 66, 8, 48))
        if (r.unread > 0) icon(p.say("unread", r.unread), clickable = false, box = part(p, box, 67, 72, 14, 44))
        r.badge?.let { text(it, box = part(p, box, 73, 98, 8, 48)) }
        text(listOfNotNull(r.time, r.under.ifEmpty { null }).joinToString(" – "), box = part(p, box, 14, 98, 52, 90))
    }.also { if (r.isSelected) node(Node(role = Role.GROUP, state = "selected", selected = true, box = part(p, box, 0, 1, 5, 95))) }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            l.from?.let { text(it, box = part(p, box, 2, 50, 0, 28)) }
            text(l.said(), box = part(p, box, 2, 64, 30, 100))
            text(l.at, box = part(p, box, 66, 80, 30, 100))
            state?.let { icon(it, clickable = false, box = part(p, box, 82, 98, 30, 100)) }
        }
    }
}

/** For streaks. Every id is shortened to the same word, the list never says what was written, and the stickers have no names. */
private object Ploverly7 : Style7("Ploverly", "com.ploverly.go", ids = true, tabs = Tabs7.BOTTOM, rowHigh = 176, hidesWords = true, namesStickers = false) {
    override fun idName(name: String) = "obf_name_removed"

    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box) = group(p.id("row"), clickable = true, box = box) {
        text(r.name, p.id("name"), box = part(p, box, 15, 66, 8, 48))
        text(listOfNotNull(r.badge, r.under.ifEmpty { null }, r.time, r.flames?.let { "$it 🔥" }).joinToString(" · "), p.id("info"), box = part(p, box, 15, 98, 52, 90))
    }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        group(p.id("cell"), box = box) {
            text(if (l.mine) you else l.from ?: name, p.id("who"), box = part(p, box, 3, 50, 0, 34))
            text(l.said(), p.id("words"), box = part(p, box, 3, 97, 36, 100))
            text(listOfNotNull(state, l.at).joinToString(" "), p.id("state"), box = part(p, box, 52, 97, 0, 34))
        }
    }
}

/** React Native: a button is a group with a letter of a picture font in it, half of them without a name. Test names stand where ids stand. */
private object Sorrel7 : Style7("Sorrel", "com.sorrelapp", ids = false, tabs = Tabs7.BOTTOM, rowHigh = 170, usesPhoneCamera = true, toolsBehind = true) {
    private val glyphs = listOf("back_btn", "find_btn", "new_chat", "camera_btn", "sticker_btn", "call_btn", "account_btn", "capture", "flip_btn")

    /** What has a name for the blind. The others are only a letter nobody can read. */
    private val named = setOf("back_btn", "sticker_btn", "account_btn", "flip_btn")

    override fun ScreenBuilder.sign(p: Phone7, label: String, name: String, box: Box): Int {
        val k = glyphs.indexOf(name)
        return group(clickable = true, description = label.takeIf { k < 0 || name in named }, box = box) {
            // The pictures of people and stickers are pictures, everything else is a letter.
            if (name in setOf("active_person", "panel_item")) {
                icon(null, clickable = false, box = part(p, box, 25, 75, 20, 80))
            } else {
                text(if (k < 0) "\uE0FF" else "${'\uE100' + k}", box = part(p, box, 25, 75, 20, 80))
            }
        }
    }

    override fun ScreenBuilder.sendButton(p: Phone7, label: String, box: Box, isOn: Boolean) =
        node(Node(role = Role.GROUP, viewId = "send-button", description = label, clickable = true, enabled = isOn, box = box))

    override fun ScreenBuilder.word(p: Phone7, label: String, name: String, box: Box) = group(clickable = true, box = box) { text(label, box = part(p, box, 5, 95, 20, 80)) }

    override fun ScreenBuilder.row(p: Phone7, r: Row7, number: Int, box: Box) = group("chat-row", clickable = true, box = box) {
        group(box = part(p, box, 14, 78, 4, 96)) {
            text(r.name, box = part(p, box, 15, 76, 8, 48))
            text(r.under, box = part(p, box, 15, 76, 52, 90))
        }
        group(box = part(p, box, 79, 99, 4, 96)) {
            text(listOfNotNull(r.badge, r.time).joinToString(" "), box = part(p, box, 80, 98, 8, 48))
            if (r.unread > 0) text("${r.unread}", box = part(p, box, 88, 98, 52, 90))
        }
    }

    override fun ScreenBuilder.bubble(p: Phone7, l: Line7, state: String?, you: String, name: String, box: Box) {
        group(box = box) {
            text(listOfNotNull(l.from, l.said()).joinToString("\n"), box = part(p, box, 2, 98, 0, 60))
            text(l.at, box = part(p, box, 2, 30, 62, 100))
            state?.let { text(it, box = part(p, box, 32, 98, 62, 100)) }
        }
    }
}

internal val styles7: List<Style7> = listOf(Marlo7, Tessera7, Quillet7, Kestrel7, Bramble7, Harbour7, Nettle7, Juniper7, Ploverly7, Sorrel7)
