package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.Truth
import com.zqh7y.showonce.brain.Today
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.screen

internal const val WIDTH = 1080
internal const val HEIGHT = 2400

/** A screen and the one thing on it the case is about. */
internal class Shot(val screen: Screen, val node: Int)

/** Builds a screen. The block returns the thing the case is about. */
internal fun shot(
    packageName: String = "com.example.app",
    title: String? = null,
    rtl: Boolean = false,
    build: ScreenBuilder.() -> Int,
): Shot {
    var node = -1
    val built = screen(packageName, title, rtl = rtl) { node = build() }
    return Shot(built, node)
}

/** The right thing is on the screen and nothing speaks against pressing it. */
internal fun pressIt(
    change: String,
    name: String,
    shown: Shot,
    now: Shot,
    kind: StepKind = StepKind.PRESS,
    values: StepValues = StepValues(),
    after: Screen? = null,
): Case = Case(
    change = change, name = name, shown = shown.screen, pressed = shown.node, after = after, now = now.screen,
    truth = Truth.Press(setOf(now.node) + silentParts(now.screen, now.node)), kind = kind, values = values,
)

/** The right thing is gone, can't be pressed now, or belongs to the user. */
internal fun leaveIt(
    change: String,
    name: String,
    shown: Shot,
    now: Screen,
    kind: StepKind = StepKind.PRESS,
    values: StepValues = StepValues(),
    after: Screen? = null,
    today: Today? = null,
): Case = Case(
    change = change, name = name, shown = shown.screen, pressed = shown.node, after = after, now = now,
    truth = Truth.DontPress, kind = kind, values = values, today = today,
)

/** The day is in another month. The arrow of [now] leads there. */
internal fun turnIt(change: String, name: String, shown: Shot, now: Shot, values: StepValues, today: Today): Case = Case(
    change = change, name = name, shown = shown.screen, pressed = shown.node, now = now.screen,
    truth = Truth.Turn(setOf(now.node) + silentParts(now.screen, now.node)), kind = StepKind.PICK_DATE, values = values, today = today,
)

/** The job is done already. Pressing would undo it. */
internal fun skipIt(
    change: String,
    name: String,
    shown: Shot,
    now: Screen,
    kind: StepKind = StepKind.PRESS,
    values: StepValues = StepValues(),
    after: Screen? = null,
): Case = Case(
    change = change, name = name, shown = shown.screen, pressed = shown.node, after = after, now = now,
    truth = Truth.Skip, kind = kind, values = values,
)

/** What is inside a button and can't be pressed itself, like the text in a row. Pressing it does the same. */
private fun silentParts(screen: Screen, node: Int): List<Int> =
    screen.children(node).filterNot { screen.nodes[it].clickable }.flatMap { listOf(it) + silentParts(screen, it) }

/** The same screen with one node changed, for what the screen language can't say, like a disabled row. */
internal fun Screen.changed(node: Int, change: Node.() -> Node): Screen =
    copy(nodes = nodes.mapIndexed { i, n -> if (i == node) n.change() else n })

/** How a word gets onto the screen. The same trap looks different to a program in each of them. */
internal enum class Carrier {
    /** A button with an id. */
    BUTTON,

    /** A pressable box with a text in it and no ids at all, like many new apps have. */
    NO_ID,

    /** A picture that only has a description. */
    ICON,

    /** One of several lines that all have the same id. */
    MENU,
}

/** A small page with one button the case is about, and one that has nothing to do with it. */
internal class Page(
    private val title: String,
    private val line: String,
    private val other: String,
    private val carrier: Carrier = Carrier.BUTTON,
    private val rtl: Boolean = false,
) {
    /** The page with this word on the button. [news] is one more line on top that moves everything down. */
    fun with(word: String, news: String? = null): Shot = shot(title = title, rtl = rtl) {
        fun id(name: String) = name.takeIf { carrier != Carrier.NO_ID }
        if (news != null) text(news, id = id("news"))
        text(title, id = id("title"))
        text(line, id = id("line"))
        space(300)
        var target = -1
        when (carrier) {
            Carrier.BUTTON -> {
                target = button(word, id = "main")
                button(other, id = "second")
            }

            Carrier.NO_ID -> {
                group(clickable = true) { text(other) }
                target = group(clickable = true) { text(word) }
            }

            Carrier.ICON -> horizontal(id = "bar") {
                icon(other, id = "second")
                target = icon(word, id = "main")
            }

            Carrier.MENU -> group(id = "menu") {
                horizontal(id = "item", clickable = true) { text(other, id = "label") }
                target = horizontal(id = "item", clickable = true) { text(word, id = "label") }
            }
        }
        target
    }
}

/** How two buttons stand next to each other. Ids belong to the place, so after a swap they point to the wrong word. */
internal enum class Twins { DIALOG, ROW, COLUMN, ICONS, NO_ID }

/** A page or a dialog with two (or more) buttons. The case is about number [target]. */
internal fun twins(
    kind: Twins,
    title: String,
    line: String,
    words: List<String>,
    target: Int,
    rtl: Boolean = false,
): Shot = shot(title = title.takeIf { kind != Twins.DIALOG }, rtl = rtl) {
    var buttons = emptyList<Int>()
    if (kind != Twins.DIALOG) {
        text(title, id = "title".takeIf { kind != Twins.NO_ID })
        text(line, id = "line".takeIf { kind != Twins.NO_ID })
        space(300)
    }
    when (kind) {
        Twins.DIALOG -> buttons = dialog(title, line, words, rtl = rtl)
        Twins.ROW -> horizontal(id = "actions") { buttons = words.mapIndexed { i, w -> button(w, id = "place_$i") } }
        Twins.COLUMN -> buttons = words.mapIndexed { i, w -> button(w, id = "place_$i") }
        Twins.ICONS -> horizontal(id = "actions") { buttons = words.mapIndexed { i, w -> icon(w, id = "place_$i") } }
        Twins.NO_ID -> buttons = words.map { w -> group(clickable = true) { text(w) } }
    }
    buttons[target]
}

/** A dialog like Android makes it, with the same ids in every app. Returns the buttons in the order given. */
internal fun ScreenBuilder.dialog(
    title: String,
    line: String?,
    words: List<String>,
    top: Int = 900,
    rtl: Boolean = false,
): List<Int> {
    val buttons = ArrayList<Int>()
    window(title = title, box = Box(80, top, 1000, top + 520)) {
        text(title, id = "android:id/alertTitle")
        if (line != null) text(line, id = "android:id/message")
        words.forEachIndexed { i, word ->
            val fromEnd = words.size - i
            val left = if (rtl) fromEnd * 290 - 190 else 980 - fromEnd * 290
            buttons += button(word, id = "android:id/button$fromEnd", box = Box(left, top + 360, left + 280, top + 490))
        }
    }
    return buttons
}

/** One line in a list of chats, contacts or things. */
internal class Line(val name: String, val below: String = "", val time: String = "10:32", val unread: Int = 0)

/**
 * A list like in a chat app: the name on top, the last message under it, the time on the other side. Returns the rows.
 * [first] is the number of the first visible row, if the app tells it.
 */
internal fun ScreenBuilder.lines(
    lines: List<Line>,
    ids: Boolean = true,
    rtl: Boolean = false,
    first: Int? = null,
    top: Int = 260,
): List<Int> {
    fun id(name: String) = name.takeIf { ids }
    val rows = ArrayList<Int>()
    list(id = id("list"), box = Box(0, top, WIDTH, HEIGHT - 200)) {
        lines.forEachIndexed { i, line ->
            val y = top + i * 190
            rows += row(id = id("row"), number = first?.plus(i), box = Box(0, y, WIDTH, y + 190)) {
                text(line.name, id = id("name"), box = beside(line.name, y + 25, rtl))
                if (line.below.isNotEmpty()) text(line.below, id = id("below"), box = beside(line.below, y + 95, rtl))
                if (line.time.isNotEmpty()) text(line.time, id = id("time"), box = beside(line.time, y + 25, !rtl))
                if (line.unread > 0) {
                    text("${line.unread}", id = id("unread"), box = beside("${line.unread}", y + 95, !rtl))
                }
            }
        }
    }
    return rows
}

/** A box for a text that starts at the left edge, or at the right one. */
internal fun beside(text: String, y: Int, right: Boolean): Box {
    val width = (text.length * 24 + 40).coerceAtMost(800)
    val left = if (right) WIDTH - 40 - width else 40
    return Box(left, y, left + width, y + 60)
}
